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
  @Volatile
  private var cachedAudiusHost: String? = null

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
      title = "Solaris Drift",
      artist = "Daybreak Collective",
      album = "Warm Horizon",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
      coverKey = "euphoria",
      durationMs = 354000L,
      genre = "Melodic House",
      moodTag = "Energized",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_06",
      title = "Oceanic Pulse",
      artist = "Tidal Harmonics",
      album = "Deep Blue",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-6.mp3",
      coverKey = "midnight",
      durationMs = 285000L,
      genre = "Chillwave",
      moodTag = "Midnight Chill",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_07",
      title = "Titanium Sprint",
      artist = "Pulse Mechanics",
      album = "Velocity",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-7.mp3",
      coverKey = "studio",
      durationMs = 315000L,
      genre = "Tech House",
      moodTag = "Workout Beast",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_08",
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
      id = "studio_helix_09",
      title = "Velvet Skyline",
      artist = "Nocturne Echo",
      album = "After Hours",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-9.mp3",
      coverKey = "midnight",
      durationMs = 382000L,
      genre = "Future Garage",
      moodTag = "Midnight Chill",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_10",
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
      id = "studio_helix_11",
      title = "Cloudline Study",
      artist = "Mono & Tape",
      album = "Quiet Hours",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-11.mp3",
      coverKey = "chill",
      durationMs = 335000L,
      genre = "Ambient",
      moodTag = "Focus Flow",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_12",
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
      id = "studio_helix_13",
      title = "Warm Ember Strings",
      artist = "Harbor Sessions",
      album = "Acoustic Horizon",
      streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-14.mp3",
      coverKey = "chill",
      durationMs = 296000L,
      genre = "Acoustic Chill",
      moodTag = "Sunset Acoustic",
      sourceType = TrackSourceType.ONLINE,
      isFullTrack = true,
    ),
    Track(
      id = "studio_helix_14",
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

  private fun resolveAudiusHost(): String {
    cachedAudiusHost?.let { return it }
    val fallback = "https://discoveryprovider.audius.co"
    return try {
      val req = Request.Builder()
        .url("https://api.audius.co")
        .header("Accept", "application/json")
        .build()
      okHttpClient.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) {
          val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data")
          val first = data?.optString(0).orEmpty().trimEnd('/')
          if (first.startsWith("https://")) {
            cachedAudiusHost = first
            return first
          }
        }
      }
      fallback
    } catch (_: Exception) {
      fallback
    }
  }

  /**
   * Streams full-length tracks (no 30-second previews) via Audius Discovery API.
   */
  suspend fun searchOnlineCatalog(query: String): Result<List<Track>> = withContext(Dispatchers.IO) {
    try {
      val host = resolveAudiusHost()
      val cleanQuery = query.trim()
      val url = if (cleanQuery.isBlank()) {
        "$host/v1/tracks/trending?time=week&limit=30&app_name=AuraSound"
      } else {
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        "$host/v1/tracks/search?query=$encoded&limit=30&app_name=AuraSound"
      }

      val request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .build()

      okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          cachedAudiusHost = null
          return@withContext Result.failure(IllegalStateException("Online catalog returned HTTP ${response.code}"))
        }
        val raw = response.body?.string().orEmpty()
        val root = JSONObject(raw)
        val results = root.optJSONArray("data") ?: return@withContext Result.success(emptyList())
        val parsed = mutableListOf<Track>()

        for (i in 0 until results.length()) {
          val item = results.optJSONObject(i) ?: continue
          val rawId = item.optString("id", "")
          val title = item.optString("title", "").trim()
          val isStreamable = item.optBoolean("is_streamable", true)
          if (rawId.isBlank() || title.isBlank() || !isStreamable) continue

          val userObj = item.optJSONObject("user")
          val artist = userObj?.optString("name", "").orEmpty().ifBlank { "Independent Artist" }
          val streamUrl = "$host/v1/tracks/$rawId/stream?app_name=AuraSound"
          if (AuraShieldManager.shouldBlockTrack(title, artist, streamUrl)) continue

          val artworkObj = item.optJSONObject("artwork")
          val artworkUrl = artworkObj?.optString("480x480", "").orEmpty()
            .ifBlank { artworkObj?.optString("150x150", "").orEmpty() }
          val durationSec = item.optLong("duration", 180L).coerceAtLeast(30L)
          val genre = item.optString("genre", "Music").ifBlank { "Music" }
          val rawMood = item.optString("mood", "")
          val moodTag = if (rawMood.isNotBlank()) mapMoodTag(rawMood, genre) else inferMoodFromGenre(genre)

          parsed.add(
            Track(
              id = "audius_$rawId",
              title = title,
              artist = artist,
              album = genre,
              streamUrl = streamUrl,
              artworkUrl = artworkUrl,
              coverKey = when (i % 4) {
                0 -> "midnight"
                1 -> "euphoria"
                2 -> "chill"
                else -> "studio"
              },
              durationMs = durationSec * 1000L,
              genre = genre,
              moodTag = moodTag,
              sourceType = TrackSourceType.ONLINE,
              isFullTrack = true,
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

  private fun mapMoodTag(rawMood: String, genre: String): String {
    val m = rawMood.lowercase()
    return when {
      "energetic" in m || "upbeat" in m || "exciting" in m -> "Energized"
      "aggressive" in m || "empowering" in m || "fierce" in m -> "Workout Beast"
      "chill" in m || "melancholy" in m || "romantic" in m || "peaceful" in m -> "Midnight Chill"
      "sentimental" in m || "tender" in m -> "Sunset Acoustic"
      "cool" in m || "easygoing" in m || "sophisticated" in m -> "Focus Flow"
      else -> inferMoodFromGenre(genre)
    }
  }

  private fun inferMoodFromGenre(genre: String): String {
    val g = genre.lowercase()
    return when {
      "hip-hop" in g || "rap" in g || "dance" in g || "electronic" in g || "house" in g || "pop" in g -> "Energized"
      "r&b" in g || "soul" in g || "jazz" in g || "ambient" in g -> "Midnight Chill"
      "acoustic" in g || "folk" in g || "singer" in g || "country" in g -> "Sunset Acoustic"
      "rock" in g || "metal" in g || "drum" in g || "trap" in g -> "Workout Beast"
      else -> "Focus Flow"
    }
  }
}
