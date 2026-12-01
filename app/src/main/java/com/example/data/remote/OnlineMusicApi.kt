package com.example.data.remote

import android.util.Log
import com.example.model.Track
import com.example.model.TrackSourceType
import com.example.network.AuraShieldManager
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

private const val TAG = "OnlineMusicApi"

class OnlineMusicRepository(
  private val okHttpClient: OkHttpClient = AuraShieldManager.sharedOkHttpClient,
) {
  fun getCuratedStudioCatalog(): List<Track> = listOf(
    Track(
      id = "studio_helix_01",
      title = "Neon Horizon Drive",
      artist = "AuraSound Studio",
      album = "Midnight Telemetry",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
      coverKey = "midnight",
      durationMs = 372000L,
      genre = "Synthwave",
      moodTag = "Midnight Chill",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_02",
      title = "Sub-Bass Euphoria",
      artist = "Kinetix Audio",
      album = "Prism Pulse",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
      coverKey = "euphoria",
      durationMs = 425000L,
      genre = "Electronic",
      moodTag = "Energized",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_03",
      title = "Velvet Focus Flow",
      artist = "Lofi Architecture",
      album = "Deep Work Sessions",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
      coverKey = "chill",
      durationMs = 344000L,
      genre = "Lo-Fi Beats",
      moodTag = "Focus Flow",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_04",
      title = "Overdrive Arena",
      artist = "Apex Frequency",
      album = "High Voltage",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
      coverKey = "studio",
      durationMs = 302000L,
      genre = "Electro House",
      moodTag = "Workout Beast",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_05",
      title = "Golden Hour Vinyl",
      artist = "Manila Sunset",
      album = "Analog Dreams",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
      coverKey = "chill",
      durationMs = 319000L,
      genre = "Chillout",
      moodTag = "Sunset Acoustic",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_06",
      title = "Cybernetic Rain",
      artist = "Vespera DSP",
      album = "Nocturne 2099",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-10.mp3",
      coverKey = "midnight",
      durationMs = 328000L,
      genre = "Ambient Techno",
      moodTag = "Midnight Chill",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_07",
      title = "Prism Resonance",
      artist = "Solstice Waves",
      album = "Chromatic",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-13.mp3",
      coverKey = "euphoria",
      durationMs = 340000L,
      genre = "Progressive",
      moodTag = "Energized",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_08",
      title = "Deep Spatial Drift",
      artist = "Obsidian Harmonics",
      album = "Zero Gravity",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-16.mp3",
      coverKey = "studio",
      durationMs = 349000L,
      genre = "Downtempo",
      moodTag = "Focus Flow",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
  )

  suspend fun searchOnlineCatalog(query: String): Result<List<Track>> = withContext(Dispatchers.IO) {
    try {
      val cleanQuery = query.trim().ifBlank { "opm hits chill electronic" }
      val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
      val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=25"
      val request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .build()

      okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          return@withContext Result.failure(IllegalStateException("Online catalog returned HTTP ${response.code}"))
        }
        val raw = response.body?.string().orEmpty()
        val root = JSONObject(raw)
        val results = root.optJSONArray("results") ?: return@withContext Result.success(emptyList())
        val parsed = mutableListOf<Track>()
        for (i in 0 until results.length()) {
          val item = results.optJSONObject(i) ?: continue
          val previewUrl = item.optString("previewUrl", "")
          val title = item.optString("trackName", "")
          if (previewUrl.isBlank() || title.isBlank()) continue
          val artist = item.optString("artistName", "Unknown Artist")
          if (AuraShieldManager.shouldBlockTrack(title, artist, previewUrl)) continue
          val trackId = "itunes_${item.optLong("trackId", i.toLong())}"
          val album = item.optString("collectionName", "Single")
          val artwork = item.optString("artworkUrl100", "").replace("100x100bb", "600x600bb")
          val duration = item.optLong("trackTimeMillis", 30000L)
          val genre = item.optString("primaryGenreName", "Pop")
          val mood = inferMoodFromGenre(genre)
          parsed.add(
            Track(
              id = trackId,
              title = title,
              artist = artist,
              album = album,
              streamUrl = previewUrl,
              artworkUrl = artwork,
              coverKey = when (i % 4) {
                0 -> "midnight"
                1 -> "euphoria"
                2 -> "chill"
                else -> "studio"
              },
              durationMs = duration,
              genre = genre,
              moodTag = mood,
              sourceType = TrackSourceType.ONLINE,
              isFullTrack = false,
            )
          )
        }
        Result.success(parsed)
      }
    } catch (e: Exception) {
      Log.e(TAG, "Online search failed", e)
      Result.failure(e)
    }
  }

  private fun inferMoodFromGenre(genre: String): String {
    val g = genre.lowercase()
    return when {
      "hip-hop" in g || "rap" in g || "dance" in g || "electronic" in g -> "Energized"
      "r&b" in g || "soul" in g || "jazz" in g -> "Midnight Chill"
      "acoustic" in g || "folk" in g || "singer" in g -> "Sunset Acoustic"
      "rock" in g || "metal" in g -> "Workout Beast"
      else -> "Focus Flow"
    }
  }
}
