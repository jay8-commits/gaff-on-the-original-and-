package com.example.data.local

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.model.Track
import com.example.model.TrackSourceType
import com.example.network.AuraShieldManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private const val TAG = "OfflineTrackRepo"

class OfflineTrackRepository(
  private val context: Context,
  private val dao: OfflineTrackDao,
  private val okHttpClient: OkHttpClient = AuraShieldManager.sharedOkHttpClient,
) {
  private val offlineDir: File
    get() = File(context.filesDir, "offline_tracks").apply { mkdirs() }

  fun observeOfflineTracks(): Flow<List<Track>> {
    return dao.observeAllOfflineTracks().map { entities ->
      entities.map { entity ->
        Track(
          id = entity.id,
          title = entity.title,
          artist = entity.artist,
          album = entity.album,
          streamUrl = entity.remoteStreamUrl,
          localFilePath = entity.localFilePath,
          artworkUrl = entity.artworkUrl,
          coverKey = entity.coverKey,
          durationMs = entity.durationMs,
          genre = entity.genre,
          moodTag = entity.moodTag,
          sourceType = if (entity.isImportedLocal) TrackSourceType.LOCAL else TrackSourceType.ONLINE,
          downloadedOffline = true,
          isFullTrack = true,
        )
      }
    }
  }

  suspend fun downloadTrackForOffline(track: Track): Result<Track> = withContext(Dispatchers.IO) {
    try {
      val url = track.streamUrl
      if (url.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Track has no downloadable stream URL."))
      }
      val safeId = track.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
      val ext = if (url.contains(".m4a", ignoreCase = true)) "m4a" else "mp3"
      val outFile = File(offlineDir, "$safeId.$ext")

      val request = Request.Builder().url(url).build()
      okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          throw IllegalStateException("Download failed with HTTP ${response.code}")
        }
        val body = response.body ?: throw IllegalStateException("Empty audio response body")
        outFile.outputStream().use { output ->
          body.byteStream().copyTo(output)
        }
      }

      val entity = OfflineTrackEntity(
        id = safeId,
        title = track.title,
        artist = track.artist,
        album = track.album,
        localFilePath = outFile.absolutePath,
        remoteStreamUrl = track.streamUrl,
        artworkUrl = track.artworkUrl,
        coverKey = track.coverKey,
        durationMs = track.durationMs,
        genre = track.genre,
        moodTag = track.moodTag,
        isImportedLocal = false,
      )
      dao.upsertTrack(entity)

      Result.success(
        track.copy(
          id = safeId,
          localFilePath = outFile.absolutePath,
          downloadedOffline = true,
        )
      )
    } catch (e: Exception) {
      Log.e(TAG, "Failed to download offline track", e)
      Result.failure(e)
    }
  }

  suspend fun importLocalAudioUri(uri: Uri): Result<Track> = withContext(Dispatchers.IO) {
    try {
      try {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      } catch (e: SecurityException) {
        Log.w(TAG, "Persistable URI permission unavailable; copying audio locally instead", e)
      }

      val displayName = resolveDisplayName(uri) ?: "Imported Audio"
      val safeId = "local_${System.currentTimeMillis()}_${displayName.hashCode().toUInt()}"
      val localFile = File(offlineDir, "$safeId.audio")

      context.contentResolver.openInputStream(uri)?.use { input ->
        localFile.outputStream().use { output ->
          input.copyTo(output)
        }
      } ?: throw IllegalStateException("Could not open selected audio file.")

      val retriever = MediaMetadataRetriever()
      var title = displayName.substringBeforeLast('.')
      var artist = "Local Device"
      var album = "Offline Vault"
      var durationMs = 0L

      try {
        retriever.setDataSource(localFile.absolutePath)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
          ?.takeIf { it.isNotBlank() }?.let { title = it }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
          ?.takeIf { it.isNotBlank() }?.let { artist = it }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
          ?.takeIf { it.isNotBlank() }?.let { album = it }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull()?.let { durationMs = it }
      } catch (e: Exception) {
        Log.w(TAG, "Metadata extraction partial failure", e)
      } finally {
        retriever.release()
      }

      val entity = OfflineTrackEntity(
        id = safeId,
        title = title,
        artist = artist,
        album = album,
        localFilePath = localFile.absolutePath,
        remoteStreamUrl = "",
        artworkUrl = "",
        coverKey = "chill",
        durationMs = durationMs,
        genre = "Local Audio",
        moodTag = "Personal",
        isImportedLocal = true,
      )
      dao.upsertTrack(entity)

      Result.success(
        Track(
          id = safeId,
          title = title,
          artist = artist,
          album = album,
          streamUrl = "",
          localFilePath = localFile.absolutePath,
          coverKey = "chill",
          durationMs = durationMs,
          genre = "Local Audio",
          moodTag = "Personal",
          sourceType = TrackSourceType.LOCAL,
          downloadedOffline = true,
          isFullTrack = true,
        )
      )
    } catch (e: Exception) {
      Log.e(TAG, "Failed to import local audio file", e)
      Result.failure(e)
    }
  }

  suspend fun removeOfflineTrack(trackId: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      offlineDir.listFiles()?.filter { it.nameWithoutExtension == trackId }?.forEach { it.delete() }
      dao.deleteById(trackId)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to remove offline track", e)
      Result.failure(e)
    }
  }

  private fun resolveDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0) return cursor.getString(index)
      }
    }
    return uri.lastPathSegment
  }
}
