package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AudioDspState
import com.example.model.EqPresetDefinition
import com.example.model.SyncedDynamicPlaylist
import com.example.model.SyncedEqPreset
import com.example.model.SyncedTrack
import com.example.model.SyncedUserAudioProfile
import com.example.model.Track
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
  private val db: FirebaseFirestore?,
  private val auth: FirebaseAuth? = if (db != null) Firebase.auth else null,
) {
  constructor(context: Context) : this(
    try {
      val appCtx = context.applicationContext
      if (com.google.firebase.FirebaseApp.getApps(appCtx).isNotEmpty()) {
        FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
      } else {
        null
      }
    } catch (_: Exception) {
      null
    }
  )

  private fun requireDb(): FirebaseFirestore {
    return db ?: throw IllegalStateException("Cloud sync unavailable: add google-services.json.")
  }

  private fun requireUserId(): String {
    return auth?.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun sanitizeDocId(raw: String): String {
    val clean = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
    return clean.ifBlank { "item_${System.currentTimeMillis()}" }
  }

  fun observeUserProfile(userId: String): Flow<SyncedUserAudioProfile?> = flow {
    val firestore = db
    if (firestore == null || userId.isBlank()) {
      emit(null)
      return@flow
    }
    val path = "users/$userId"
    emitAll(
      firestore.collection("users").document(userId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              SyncedUserAudioProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth?.currentUser?.uid == userId) {
            handleFirestoreError(toLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeSyncedTracks(userId: String): Flow<List<SyncedTrack>> = flow {
    val firestore = db
    if (firestore == null || userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "users/$userId/tracks"
    emitAll(
      firestore.collection("users").document(userId).collection("tracks")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SyncedTrack::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth?.currentUser?.uid == userId) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeDynamicPlaylists(userId: String): Flow<List<SyncedDynamicPlaylist>> = flow {
    val firestore = db
    if (firestore == null || userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "users/$userId/playlists"
    emitAll(
      firestore.collection("users").document(userId).collection("playlists")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SyncedDynamicPlaylist::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth?.currentUser?.uid == userId) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeEqPresets(userId: String): Flow<List<SyncedEqPreset>> = flow {
    val firestore = db
    if (firestore == null || userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "users/$userId/eq_presets"
    emitAll(
      firestore.collection("users").document(userId).collection("eq_presets")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SyncedEqPreset::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth?.currentUser?.uid == userId) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun ensureUserProfileExists(
    userId: String,
    displayName: String,
    dspState: AudioDspState,
    offlineOnlyMode: Boolean,
  ): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val docRef = requireDb().collection("users").document(uid)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        val profile = SyncedUserAudioProfile(
          userId = uid,
          displayName = displayName,
          eqPresetName = dspState.eqPresetName,
          bandGainsMb = dspState.bandGainsMb.map { it.toLong() },
          loudnessBoostMb = dspState.loudnessBoostMb.toLong(),
          bassBoostStrength = dspState.bassBoostStrength.toLong(),
          spatializerStrength = dspState.spatializerStrength.toLong(),
          crossfadeSeconds = dspState.crossfadeSeconds.toLong(),
          aiEnhanceReason = dspState.aiEnhanceReason,
          offlineOnlyMode = offlineOnlyMode,
        )
        docRef.set(profile.toCreateMap(uid)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun syncDspAndPlayback(
    userId: String,
    dspState: AudioDspState,
    activeMood: String,
    lastTrack: Track?,
    lastPositionMs: Long,
    offlineOnlyMode: Boolean,
  ): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val docRef = requireDb().collection("users").document(uid)
      val updates = mutableMapOf<String, Any>(
        "eqPresetName" to dspState.eqPresetName.ifBlank { "Aura Hi-Fi" }.take(60),
        "bandGainsMb" to dspState.bandGainsMb.take(10).map { it.toLong() }.ifEmpty { listOf(0L, 0L, 0L, 0L, 0L) },
        "loudnessBoostMb" to dspState.loudnessBoostMb.coerceIn(0, 1500).toLong(),
        "bassBoostStrength" to dspState.bassBoostStrength.coerceIn(0, 1000).toLong(),
        "spatializerStrength" to dspState.spatializerStrength.coerceIn(0, 1000).toLong(),
        "crossfadeSeconds" to dspState.crossfadeSeconds.coerceIn(0, 12).toLong(),
        "aiEnhanceReason" to dspState.aiEnhanceReason.take(500),
        "activeMood" to activeMood.take(60),
        "lastPositionMs" to lastPositionMs.coerceAtLeast(0L),
        "offlineOnlyMode" to offlineOnlyMode,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (lastTrack != null) {
        updates["lastTrackId"] = lastTrack.id.take(128)
        updates["lastTrackTitle"] = lastTrack.title.take(150)
        updates["lastTrackArtist"] = lastTrack.artist.take(150)
      }
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun upsertSyncedTrack(userId: String, track: Track, favorite: Boolean): Result<Unit> {
    val docId = sanitizeDocId(track.id)
    val docPath = "users/$userId/tracks/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val docRef = requireDb().collection("users").document(uid).collection("tracks").document(docId)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        val synced = SyncedTrack(
          userId = uid,
          title = track.title,
          artist = track.artist,
          album = track.album,
          streamUrl = track.streamUrl,
          artworkUrl = track.artworkUrl,
          durationMs = track.durationMs,
          genre = track.genre,
          moodTag = track.moodTag,
          favorite = favorite,
          sourceType = track.sourceType.name,
        )
        docRef.set(synced.toCreateMap(uid)).await()
      } else {
        docRef.update(
          mapOf(
            "favorite" to favorite,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun saveDynamicPlaylist(
    userId: String,
    playlistId: String?,
    name: String,
    description: String,
    mood: String,
    aiGenerated: Boolean,
    coverKey: String,
    trackIds: List<String>,
    recommendedEqPreset: String,
  ): Result<String> {
    val docId = sanitizeDocId(playlistId ?: "pl_${System.currentTimeMillis()}")
    val docPath = "users/$userId/playlists/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val docRef = requireDb().collection("users").document(uid).collection("playlists").document(docId)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        val playlist = SyncedDynamicPlaylist(
          userId = uid,
          name = name,
          description = description,
          mood = mood,
          aiGenerated = aiGenerated,
          coverKey = coverKey,
          trackIds = trackIds,
          recommendedEqPreset = recommendedEqPreset,
        )
        docRef.set(playlist.toCreateMap(uid)).await()
      } else {
        docRef.update(
          mapOf(
            "name" to name.ifBlank { "Dynamic Mix" }.take(100),
            "description" to description.take(300),
            "mood" to mood.take(60),
            "aiGenerated" to aiGenerated,
            "coverKey" to coverKey.ifBlank { "midnight" }.take(60),
            "trackIds" to trackIds.take(100).map { it.take(128) },
            "recommendedEqPreset" to recommendedEqPreset.take(60),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(docId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun saveEqPreset(userId: String, preset: EqPresetDefinition): Result<Unit> {
    val docId = sanitizeDocId(preset.id.ifBlank { "eq_${System.currentTimeMillis()}" })
    val docPath = "users/$userId/eq_presets/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val docRef = requireDb().collection("users").document(uid).collection("eq_presets").document(docId)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        val model = SyncedEqPreset(
          userId = uid,
          name = preset.name,
          description = preset.description,
          bandGainsMb = preset.bandGainsMb.map { it.toLong() },
          loudnessBoostMb = preset.loudnessBoostMb.toLong(),
          bassBoostStrength = preset.bassBoostStrength.toLong(),
          spatializerStrength = preset.spatializerStrength.toLong(),
          aiTuned = preset.aiTuned,
        )
        docRef.set(model.toCreateMap(uid)).await()
      } else {
        docRef.update(
          mapOf(
            "name" to preset.name.ifBlank { "Custom EQ" }.take(60),
            "description" to preset.description.take(300),
            "bandGainsMb" to preset.bandGainsMb.take(10).map { it.toLong() },
            "loudnessBoostMb" to preset.loudnessBoostMb.coerceIn(0, 1500).toLong(),
            "bassBoostStrength" to preset.bassBoostStrength.coerceIn(0, 1000).toLong(),
            "spatializerStrength" to preset.spatializerStrength.coerceIn(0, 1000).toLong(),
            "aiTuned" to preset.aiTuned,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deletePlaylist(userId: String, playlistId: String): Result<Unit> {
    val docId = sanitizeDocId(playlistId)
    val docPath = "users/$userId/playlists/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      requireDb().collection("users").document(uid).collection("playlists").document(docId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteEqPreset(userId: String, presetId: String): Result<Unit> {
    val docId = sanitizeDocId(presetId)
    val docPath = "users/$userId/eq_presets/$docId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      requireDb().collection("users").document(uid).collection("eq_presets").document(docId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
