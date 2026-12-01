package com.example.data.remote

import android.util.Log
import com.example.model.AiMoodSuggestion
import com.example.model.AiSoundEnhanceResult
import com.example.model.Track
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiAudioRepo"
private const val AI_TIMEOUT_MS = 60_000L

class AiAudioRepository {

  private val enhanceSchema = Schema.obj(
    properties = mapOf(
      "presetName" to Schema.string(description = "Short 2-3 word name for this tuned sound profile"),
      "bandGainsMb" to Schema.array(
        items = Schema.integer(description = "Gain in millibels from -1500 to 1500"),
        description = "Exactly 5 equalizer band gains in millibels: [60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz]",
      ),
      "loudnessBoostMb" to Schema.integer(description = "Loudness enhancer gain above max system volume in millibels (0 to 1500)"),
      "bassBoostStrength" to Schema.integer(description = "Bass boost strength from 0 to 1000"),
      "spatializerStrength" to Schema.integer(description = "3D spatializer/virtualizer strength from 0 to 1000"),
      "crossfadeSeconds" to Schema.integer(description = "Recommended crossfade duration in seconds from 0 to 12"),
      "reason" to Schema.string(description = "Concise 1-2 sentence explanation of how these settings enhance sound quality"),
    )
  )

  private val moodPlaylistSchema = Schema.obj(
    properties = mapOf(
      "playlistTitle" to Schema.string(description = "Catchy dynamic playlist title matching the user's mood"),
      "description" to Schema.string(description = "Short vibrant description of the playlist vibe"),
      "moodLabel" to Schema.string(description = "Short 1-2 word mood label"),
      "coverKey" to Schema.enumeration(
        values = listOf("midnight", "euphoria", "chill", "studio"),
        description = "Best matching artwork theme",
      ),
      "recommendedEqPreset" to Schema.string(description = "Recommended EQ profile name for this mood"),
      "trackIds" to Schema.array(
        items = Schema.string(description = "Exact track ID from the provided catalog"),
        description = "Ordered list of 3 to 8 track IDs from the provided catalog",
      ),
      "reasoning" to Schema.string(description = "1-2 sentence explanation of why these songs fit the mood"),
    )
  )

  private val soundEnhanceModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.8-flash",
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = enhanceSchema
      },
    )
  }

  private val moodDjModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.8-flash",
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = moodPlaylistSchema
      },
    )
  }

  suspend fun enhanceAudioForTrack(
    track: Track?,
    outputDevice: String,
    userGoal: String,
    currentLoudnessMb: Int,
  ): Result<AiSoundEnhanceResult> {
    return try {
      val trackContext = if (track != null) {
        "Track: '${track.title}' by ${track.artist}, Genre: ${track.genre}, Mood: ${track.moodTag}."
      } else {
        "No active track selected; optimize general hi-fi music playback."
      }
      val prompt = """
        You are an expert mastering audio engineer inside AuraSound music player.
        $trackContext
        Playback output device: $outputDevice.
        User sound goal: ${userGoal.ifBlank { "Enhance clarity, punchy bass, and fuller loudness without harsh distortion" }}.
        Current extra loudness boost: $currentLoudnessMb mB (range 0..1500 mB).
        Provide an optimal 5-band equalizer curve (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz in millibels -1500..1500),
        loudnessBoostMb (0..1500), bassBoostStrength (0..1000), spatializerStrength (0..1000),
        crossfadeSeconds (0..12), a short presetName, and a helpful reason.
      """.trimIndent()

      val response = withTimeout(AI_TIMEOUT_MS) {
        soundEnhanceModel.generateContent(prompt)
      }
      val jsonText = response.text ?: throw IllegalStateException("AI returned an empty response.")
      val json = JSONObject(jsonText)
      val bandsArray = json.getJSONArray("bandGainsMb")
      val rawBands = (0 until bandsArray.length()).map { idx ->
        bandsArray.optInt(idx, 0).coerceIn(-1500, 1500)
      }
      val paddedBands = (0 until 5).map { idx -> rawBands.getOrElse(idx) { 0 } }

      Result.success(
        AiSoundEnhanceResult(
          presetName = json.optString("presetName", "AI Master").take(60),
          bandGainsMb = paddedBands,
          loudnessBoostMb = json.optInt("loudnessBoostMb", 450).coerceIn(0, 1500),
          bassBoostStrength = json.optInt("bassBoostStrength", 400).coerceIn(0, 1000),
          spatializerStrength = json.optInt("spatializerStrength", 350).coerceIn(0, 1000),
          crossfadeSeconds = json.optInt("crossfadeSeconds", 5).coerceIn(0, 12),
          reason = json.optString("reason", "Tuned for balanced warmth and crystal-clear highs."),
        )
      )
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "AI sound enhance timed out", e)
      Result.failure(IllegalStateException("AI Sound Enhance timed out. Please check your connection and try again."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "AI sound enhance failed", e)
      Result.failure(e)
    }
  }

  suspend fun generateMoodPlaylist(
    moodPrompt: String,
    catalogTracks: List<Track>,
  ): Result<AiMoodSuggestion> {
    return try {
      require(catalogTracks.isNotEmpty()) { "No tracks available in library to curate a playlist." }
      val catalogSummary = catalogTracks.take(40).joinToString("\n") { t ->
        "- id=${t.id} | title=${t.title} | artist=${t.artist} | genre=${t.genre} | mood=${t.moodTag} | offline=${t.downloadedOffline}"
      }
      val prompt = """
        You are AuraSound's AI Mood DJ. The user may write in English or Tagalog/Taglish.
        User mood or activity request: "$moodPrompt"
        Available tracks in user's catalog:
        $catalogSummary

        Select 3 to 8 track IDs strictly from the list above that best fit the mood and flow well together with crossfade.
        Return a creative playlistTitle, description, moodLabel, coverKey (midnight/euphoria/chill/studio),
        recommendedEqPreset, trackIds, and reasoning.
      """.trimIndent()

      val response = withTimeout(AI_TIMEOUT_MS) {
        moodDjModel.generateContent(prompt)
      }
      val jsonText = response.text ?: throw IllegalStateException("AI Mood DJ returned an empty response.")
      val json = JSONObject(jsonText)
      val idsJson = json.getJSONArray("trackIds")
      val validIdSet = catalogTracks.map { it.id }.toSet()
      val selectedIds = (0 until idsJson.length())
        .map { idsJson.optString(it) }
        .filter { it in validIdSet }
        .distinct()
        .ifEmpty { catalogTracks.take(4).map { it.id } }

      Result.success(
        AiMoodSuggestion(
          playlistTitle = json.optString("playlistTitle", "Aura Mood Mix").take(100),
          description = json.optString("description", "Dynamic AI mix tailored for your current vibe.").take(300),
          moodLabel = json.optString("moodLabel", moodPrompt.take(30)).take(60),
          coverKey = json.optString("coverKey", "midnight"),
          recommendedEqPreset = json.optString("recommendedEqPreset", "Aura Hi-Fi").take(60),
          trackIds = selectedIds,
          reasoning = json.optString("reasoning", "Selected tracks with matching tempo and atmosphere."),
        )
      )
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "AI mood playlist timed out", e)
      Result.failure(IllegalStateException("AI Mood DJ timed out. Please try again."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "AI mood playlist failed", e)
      Result.failure(e)
    }
  }
}
