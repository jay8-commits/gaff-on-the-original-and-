package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
  data object Idle : UiState<Nothing>
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

enum class TrackSourceType {
  ONLINE,
  LOCAL,
}

enum class RepeatMode {
  OFF,
  ALL,
  ONE,
}

data class Track(
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val streamUrl: String,
  val localFilePath: String? = null,
  val artworkUrl: String = "",
  val coverKey: String = "studio",
  val durationMs: Long = 0L,
  val genre: String = "Electronic",
  val moodTag: String = "Focus",
  val sourceType: TrackSourceType = TrackSourceType.ONLINE,
  val favorite: Boolean = false,
  val downloadedOffline: Boolean = false,
  val isFullTrack: Boolean = true,
) {
  val playableUri: String
    get() = localFilePath?.takeIf { it.isNotBlank() } ?: streamUrl
}

data class EqPresetDefinition(
  val id: String,
  val name: String,
  val description: String,
  val bandGainsMb: List<Int>,
  val loudnessBoostMb: Int,
  val bassBoostStrength: Int,
  val spatializerStrength: Int,
  val aiTuned: Boolean = false,
)

data class AudioDspState(
  val eqPresetName: String = "Aura Hi-Fi",
  val bandGainsMb: List<Int> = listOf(250, 100, 0, 180, 320),
  val bandCenterFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
  val minBandLevelMb: Int = -1500,
  val maxBandLevelMb: Int = 1500,
  val loudnessBoostMb: Int = 350,
  val bassBoostStrength: Int = 350,
  val spatializerStrength: Int = 250,
  val crossfadeSeconds: Int = 5,
  val aiEnhanceReason: String = "Balanced sub-bass punch and airy vocal clarity tuned for modern hi-fi playback.",
  val hardwareEqActive: Boolean = false,
)

data class AiMoodSuggestion(
  val playlistTitle: String,
  val description: String,
  val moodLabel: String,
  val coverKey: String,
  val recommendedEqPreset: String,
  val trackIds: List<String>,
  val reasoning: String,
)

data class AiSoundEnhanceResult(
  val presetName: String,
  val bandGainsMb: List<Int>,
  val loudnessBoostMb: Int,
  val bassBoostStrength: Int,
  val spatializerStrength: Int,
  val crossfadeSeconds: Int,
  val reason: String,
)

@Keep
@IgnoreExtraProperties
data class SyncedUserAudioProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val eqPresetName: String = "Aura Hi-Fi",
  val bandGainsMb: List<Long> = listOf(250L, 100L, 0L, 180L, 320L),
  val loudnessBoostMb: Long = 350L,
  val bassBoostStrength: Long = 350L,
  val spatializerStrength: Long = 250L,
  val crossfadeSeconds: Long = 5L,
  val aiEnhanceReason: String = "",
  val activeMood: String = "Midnight Chill",
  val lastTrackId: String = "",
  val lastTrackTitle: String = "",
  val lastTrackArtist: String = "",
  val lastPositionMs: Long = 0L,
  val offlineOnlyMode: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(uid: String): Map<String, Any> {
    return mapOf(
      "userId" to uid,
      "displayName" to displayName.take(80),
      "eqPresetName" to eqPresetName.ifBlank { "Aura Hi-Fi" }.take(60),
      "bandGainsMb" to bandGainsMb.take(10).ifEmpty { listOf(0L, 0L, 0L, 0L, 0L) },
      "loudnessBoostMb" to loudnessBoostMb.coerceIn(0L, 1500L),
      "bassBoostStrength" to bassBoostStrength.coerceIn(0L, 1000L),
      "spatializerStrength" to spatializerStrength.coerceIn(0L, 1000L),
      "crossfadeSeconds" to crossfadeSeconds.coerceIn(0L, 12L),
      "aiEnhanceReason" to aiEnhanceReason.take(500),
      "activeMood" to activeMood.take(60),
      "lastTrackId" to lastTrackId.take(128),
      "lastTrackTitle" to lastTrackTitle.take(150),
      "lastTrackArtist" to lastTrackArtist.take(150),
      "lastPositionMs" to lastPositionMs.coerceAtLeast(0L),
      "offlineOnlyMode" to offlineOnlyMode,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class SyncedTrack(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val artist: String = "",
  val album: String = "",
  val streamUrl: String = "",
  val artworkUrl: String = "",
  val durationMs: Long = 0L,
  val genre: String = "",
  val moodTag: String = "",
  val favorite: Boolean = false,
  val sourceType: String = TrackSourceType.ONLINE.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(uid: String): Map<String, Any> {
    val validSource = if (sourceType == TrackSourceType.LOCAL.name) "LOCAL" else "ONLINE"
    return mapOf(
      "userId" to uid,
      "title" to title.ifBlank { "Untitled Track" }.take(150),
      "artist" to artist.ifBlank { "Unknown Artist" }.take(150),
      "album" to album.take(150),
      "streamUrl" to streamUrl.take(1000),
      "artworkUrl" to artworkUrl.take(1000),
      "durationMs" to durationMs.coerceAtLeast(0L),
      "genre" to genre.take(60),
      "moodTag" to moodTag.take(60),
      "favorite" to favorite,
      "sourceType" to validSource,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class SyncedDynamicPlaylist(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val description: String = "",
  val mood: String = "",
  val aiGenerated: Boolean = false,
  val coverKey: String = "midnight",
  val trackIds: List<String> = emptyList(),
  val recommendedEqPreset: String = "Aura Hi-Fi",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(uid: String): Map<String, Any> {
    return mapOf(
      "userId" to uid,
      "name" to name.ifBlank { "Dynamic Mix" }.take(100),
      "description" to description.take(300),
      "mood" to mood.take(60),
      "aiGenerated" to aiGenerated,
      "coverKey" to coverKey.ifBlank { "midnight" }.take(60),
      "trackIds" to trackIds.take(100).map { it.take(128) },
      "recommendedEqPreset" to recommendedEqPreset.take(60),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class SyncedEqPreset(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val description: String = "",
  val bandGainsMb: List<Long> = listOf(0L, 0L, 0L, 0L, 0L),
  val loudnessBoostMb: Long = 0L,
  val bassBoostStrength: Long = 0L,
  val spatializerStrength: Long = 0L,
  val aiTuned: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(uid: String): Map<String, Any> {
    return mapOf(
      "userId" to uid,
      "name" to name.ifBlank { "Custom EQ" }.take(60),
      "description" to description.take(300),
      "bandGainsMb" to bandGainsMb.take(10).ifEmpty { listOf(0L, 0L, 0L, 0L, 0L) },
      "loudnessBoostMb" to loudnessBoostMb.coerceIn(0L, 1500L),
      "bassBoostStrength" to bassBoostStrength.coerceIn(0L, 1000L),
      "spatializerStrength" to spatializerStrength.coerceIn(0L, 1000L),
      "aiTuned" to aiTuned,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }
}
