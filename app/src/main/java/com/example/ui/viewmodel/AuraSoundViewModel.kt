package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.DualCrossfadePlayer
import com.example.audio.PlaybackState
import com.example.data.local.OfflineTrackRepository
import com.example.data.remote.AiAudioRepository
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.OnlineMusicRepository
import com.example.model.AiMoodSuggestion
import com.example.model.AudioDspState
import com.example.model.EqPresetDefinition
import com.example.model.SyncedDynamicPlaylist
import com.example.model.SyncedEqPreset
import com.example.model.SyncedTrack
import com.example.model.SyncedUserAudioProfile
import com.example.model.Track
import com.example.model.TrackSourceType
import com.example.model.UiState
import com.example.network.AdBlockerState
import com.example.network.AuraShieldManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AuraSoundVM"

data class SyncStatusUi(
  val isSyncing: Boolean = false,
  val lastSyncLabel: String = "Synced across devices",
  val syncError: String? = null,
)

class AuraSoundViewModel(
  private val currentUserId: String,
  private val userDisplayName: String,
  private val player: DualCrossfadePlayer,
  private val firestoreRepo: FirestoreSyncRepository,
  private val offlineRepo: OfflineTrackRepository,
  private val onlineRepo: OnlineMusicRepository,
  private val aiRepo: AiAudioRepository,
) : ViewModel() {

  val playbackState: StateFlow<PlaybackState> = player.state
  val dspState: StateFlow<AudioDspState> = player.dspState
  val adBlockerState: StateFlow<AdBlockerState> = AuraShieldManager.state

  private val _offlineOnlyMode = MutableStateFlow(false)
  val offlineOnlyMode: StateFlow<Boolean> = _offlineOnlyMode.asStateFlow()

  private val _activeMood = MutableStateFlow("All")
  val activeMood: StateFlow<String> = _activeMood.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _onlineSearchResults = MutableStateFlow<UiState<List<Track>>>(UiState.Idle)
  val onlineSearchResults: StateFlow<UiState<List<Track>>> = _onlineSearchResults.asStateFlow()

  private val _aiEnhanceState = MutableStateFlow<UiState<String>>(UiState.Idle)
  val aiEnhanceState: StateFlow<UiState<String>> = _aiEnhanceState.asStateFlow()

  private val _aiMoodState = MutableStateFlow<UiState<AiMoodSuggestion>>(UiState.Idle)
  val aiMoodState: StateFlow<UiState<AiMoodSuggestion>> = _aiMoodState.asStateFlow()

  private val _downloadingTrackIds = MutableStateFlow<Set<String>>(emptySet())
  val downloadingTrackIds: StateFlow<Set<String>> = _downloadingTrackIds.asStateFlow()

  private val _syncStatus = MutableStateFlow(SyncStatusUi())
  val syncStatus: StateFlow<SyncStatusUi> = _syncStatus.asStateFlow()

  private val _bannerMessage = MutableStateFlow<String?>(null)
  val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

  private val curatedStudioTracks: List<Track> = onlineRepo.getCuratedStudioCatalog()

  val builtInPresets: List<EqPresetDefinition> = listOf(
    EqPresetDefinition(
      id = "builtin_aura_hifi",
      name = "Aura Hi-Fi",
      description = "Signature warm sub-bass & sparkling vocal clarity",
      bandGainsMb = listOf(250, 100, 0, 180, 320),
      loudnessBoostMb = 350,
      bassBoostStrength = 350,
      spatializerStrength = 250,
    ),
    EqPresetDefinition(
      id = "builtin_max_loudness",
      name = "Max Loudness+",
      description = "High-output punch pushing beyond system volume limits",
      bandGainsMb = listOf(450, 250, 200, 350, 450),
      loudnessBoostMb = 1200,
      bassBoostStrength = 650,
      spatializerStrength = 350,
    ),
    EqPresetDefinition(
      id = "builtin_sub_bass",
      name = "Sub-Bass Club",
      description = "Deep 60Hz rumble and tight electronic kick",
      bandGainsMb = listOf(800, 400, -100, 150, 300),
      loudnessBoostMb = 700,
      bassBoostStrength = 850,
      spatializerStrength = 450,
    ),
    EqPresetDefinition(
      id = "builtin_vocal_air",
      name = "Vocal Clarity",
      description = "Crystal-clear mids & highs for OPM, ballads & acoustic",
      bandGainsMb = listOf(-100, 50, 400, 500, 350),
      loudnessBoostMb = 300,
      bassBoostStrength = 150,
      spatializerStrength = 300,
    ),
    EqPresetDefinition(
      id = "builtin_flat",
      name = "Studio Flat",
      description = "Pure uncolored reference response",
      bandGainsMb = listOf(0, 0, 0, 0, 0),
      loudnessBoostMb = 0,
      bassBoostStrength = 0,
      spatializerStrength = 0,
    ),
  )

  private val syncedProfileState: StateFlow<UiState<SyncedUserAudioProfile?>> =
    firestoreRepo.observeUserProfile(currentUserId)
      .map<SyncedUserAudioProfile?, UiState<SyncedUserAudioProfile?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing user profile", rootError)
        emit(UiState.Error(rootError.message ?: "Cloud profile sync error"))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val syncedTracksState: StateFlow<UiState<List<SyncedTrack>>> =
    firestoreRepo.observeSyncedTracks(currentUserId)
      .map<List<SyncedTrack>, UiState<List<SyncedTrack>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(UiState.Error(rootError.message ?: "Failed to sync tracks"))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val syncedPlaylistsState: StateFlow<UiState<List<SyncedDynamicPlaylist>>> =
    firestoreRepo.observeDynamicPlaylists(currentUserId)
      .map<List<SyncedDynamicPlaylist>, UiState<List<SyncedDynamicPlaylist>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(UiState.Error(rootError.message ?: "Failed to sync playlists"))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val syncedEqPresetsState: StateFlow<UiState<List<SyncedEqPreset>>> =
    firestoreRepo.observeEqPresets(currentUserId)
      .map<List<SyncedEqPreset>, UiState<List<SyncedEqPreset>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(UiState.Error(rootError.message ?: "Failed to sync EQ presets"))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val offlineTracks: StateFlow<List<Track>> =
    offlineRepo.observeOfflineTracks()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val catalogTracks: StateFlow<List<Track>> = combine(
    offlineTracks,
    onlineSearchResults,
    syncedTracksState,
    offlineOnlyMode,
  ) { offline, onlineState, syncedState, isOfflineOnly ->
    val offlineById = offline.associateBy { it.id }
    val favoriteIds = (syncedState as? UiState.Success)?.data
      ?.filter { it.favorite }
      ?.map { it.id }
      ?.toSet()
      ?: emptySet()

    val onlineSearchList = (onlineState as? UiState.Success)?.data ?: emptyList()
    val syncedRemoteTracks = (syncedState as? UiState.Success)?.data
      ?.filter { it.streamUrl.isNotBlank() }
      ?.map { st ->
        Track(
          id = st.id,
          title = st.title,
          artist = st.artist,
          album = st.album,
          streamUrl = st.streamUrl,
          artworkUrl = st.artworkUrl,
          durationMs = st.durationMs,
          genre = st.genre,
          moodTag = st.moodTag,
          sourceType = if (st.sourceType == "LOCAL") TrackSourceType.LOCAL else TrackSourceType.ONLINE,
          favorite = st.favorite,
        )
      }
      ?: emptyList()

    val combined = if (isOfflineOnly) {
      offline
    } else {
      val mergedMap = linkedMapOf<String, Track>()
      (offline + onlineSearchList + curatedStudioTracks + syncedRemoteTracks).forEach { track ->
        val existing = mergedMap[track.id]
        val offlineMatch = offlineById[track.id]
        val resolved = (existing ?: track).copy(
          localFilePath = offlineMatch?.localFilePath ?: existing?.localFilePath ?: track.localFilePath,
          downloadedOffline = offlineMatch != null || track.downloadedOffline,
          favorite = (track.id in favoriteIds) || track.favorite,
        )
        mergedMap[track.id] = resolved
      }
      mergedMap.values.toList()
    }

    combined.map { it.copy(favorite = (it.id in favoriteIds) || it.favorite) }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), curatedStudioTracks)

  private var dspSyncDebounceJob: Job? = null
  private var searchDebounceJob: Job? = null
  private var initialProfileHydrated = false

  init {
    viewModelScope.launch {
      firestoreRepo.ensureUserProfileExists(
        userId = currentUserId,
        displayName = userDisplayName,
        dspState = player.dspState.value,
        offlineOnlyMode = _offlineOnlyMode.value,
      )
    }
    observeCloudProfileHydration()
    loadTrendingOnlineTracks("")
  }

  private fun observeCloudProfileHydration() {
    viewModelScope.launch {
      syncedProfileState.collect { state ->
        if (state is UiState.Success && state.data != null) {
          val profile = state.data
          if (!initialProfileHydrated) {
            initialProfileHydrated = true
            _offlineOnlyMode.value = profile.offlineOnlyMode
            // Keep default "All" mood on startup so all catalog tracks remain visible.
            val syncedDsp = player.dspState.value.copy(
              eqPresetName = profile.eqPresetName.ifBlank { "Aura Hi-Fi" },
              bandGainsMb = profile.bandGainsMb.map { it.toInt() }.take(5).ifEmpty { listOf(250, 100, 0, 180, 320) },
              loudnessBoostMb = profile.loudnessBoostMb.toInt().coerceIn(0, 1500),
              bassBoostStrength = profile.bassBoostStrength.toInt().coerceIn(0, 1000),
              spatializerStrength = profile.spatializerStrength.toInt().coerceIn(0, 1000),
              crossfadeSeconds = profile.crossfadeSeconds.toInt().coerceIn(0, 12),
              aiEnhanceReason = profile.aiEnhanceReason.ifBlank { player.dspState.value.aiEnhanceReason },
            )
            player.updateDsp(syncedDsp)
          }
        }
      }
    }
  }

  fun dismissBanner() {
    _bannerMessage.value = null
  }

  fun toggleOfflineOnlyMode() {
    val next = !_offlineOnlyMode.value
    _offlineOnlyMode.value = next
    scheduleCloudSync()
  }

  fun toggleAdBlocker() {
    AuraShieldManager.toggleEnabled()
    val enabled = AuraShieldManager.state.value.enabled
    _bannerMessage.value = if (enabled) {
      "AuraShield Ad Blocker ON — ad streams & trackers blocked"
    } else {
      "AuraShield Ad Blocker paused"
    }
  }

  fun addAdBlockKeyword(keyword: String) {
    AuraShieldManager.addCustomKeyword(keyword)
  }

  fun removeAdBlockKeyword(keyword: String) {
    AuraShieldManager.removeCustomKeyword(keyword)
  }

  fun resetAdBlockerStats() {
    AuraShieldManager.resetStats()
  }

  fun setMoodFilter(mood: String) {
    _activeMood.value = mood
    scheduleCloudSync()
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
    if (_offlineOnlyMode.value) return
    searchDebounceJob?.cancel()
    val trimmed = query.trim()
    searchDebounceJob = viewModelScope.launch {
      delay(550L)
      if (trimmed.length >= 2 || trimmed.isEmpty()) {
        loadTrendingOnlineTracks(trimmed)
      }
    }
  }

  fun loadTrendingOnlineTracks(query: String) {
    if (_offlineOnlyMode.value) return
    viewModelScope.launch {
      _onlineSearchResults.value = UiState.Loading
      onlineRepo.searchOnlineCatalog(query)
        .onSuccess { tracks ->
          _onlineSearchResults.value = UiState.Success(tracks)
        }
        .onFailure { error ->
          _onlineSearchResults.value = UiState.Error(error.localizedMessage ?: "Online catalog unreachable")
        }
    }
  }

  fun playTrackFromList(track: Track, listContext: List<Track> = catalogTracks.value) {
    val playableList = if (listContext.any { it.id == track.id }) listContext else listOf(track) + listContext
    val index = playableList.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    player.playQueue(playableList, index)
    scheduleCloudSync()
  }

  fun playPlaylist(playlist: SyncedDynamicPlaylist) {
    val allMap = catalogTracks.value.associateBy { it.id }
    val tracks = playlist.trackIds.mapNotNull { allMap[it] }
    if (tracks.isEmpty()) {
      _bannerMessage.value = "No playable tracks found in '${playlist.name}'."
      return
    }
    player.playQueue(tracks, 0)
    val matchingPreset = builtInPresets.firstOrNull {
      it.name.equals(playlist.recommendedEqPreset, ignoreCase = true)
    }
    if (matchingPreset != null) {
      applyPreset(matchingPreset)
    }
    _bannerMessage.value = "Playing '${playlist.name}' (${tracks.size} tracks) with crossfade"
  }

  fun togglePlayPause() = player.togglePlayPause()
  fun seekTo(posMs: Long) = player.seekTo(posMs)
  fun nextTrack() = player.next(manualTrigger = true)
  fun previousTrack() = player.previous()
  fun toggleShuffle() = player.toggleShuffle()
  fun cycleRepeatMode() = player.cycleRepeatMode()

  fun updateEqBand(bandIndex: Int, gainMb: Int) {
    val current = player.dspState.value
    val updatedBands = current.bandGainsMb.toMutableList()
    if (bandIndex in updatedBands.indices) {
      updatedBands[bandIndex] = gainMb.coerceIn(current.minBandLevelMb, current.maxBandLevelMb)
      player.updateDsp(
        current.copy(
          eqPresetName = "Custom Studio",
          bandGainsMb = updatedBands,
        )
      )
      scheduleCloudSync()
    }
  }

  fun updateLoudnessBoost(gainMb: Int) {
    val current = player.dspState.value
    player.updateDsp(current.copy(loudnessBoostMb = gainMb.coerceIn(0, 1500)))
    scheduleCloudSync()
  }

  fun updateBassBoost(strength: Int) {
    val current = player.dspState.value
    player.updateDsp(current.copy(bassBoostStrength = strength.coerceIn(0, 1000)))
    scheduleCloudSync()
  }

  fun updateSpatializer(strength: Int) {
    val current = player.dspState.value
    player.updateDsp(current.copy(spatializerStrength = strength.coerceIn(0, 1000)))
    scheduleCloudSync()
  }

  fun updateCrossfadeSeconds(seconds: Int) {
    val current = player.dspState.value
    player.updateDsp(current.copy(crossfadeSeconds = seconds.coerceIn(0, 12)))
    scheduleCloudSync()
  }

  fun applyPreset(preset: EqPresetDefinition) {
    val current = player.dspState.value
    player.updateDsp(
      current.copy(
        eqPresetName = preset.name,
        bandGainsMb = preset.bandGainsMb,
        loudnessBoostMb = preset.loudnessBoostMb,
        bassBoostStrength = preset.bassBoostStrength,
        spatializerStrength = preset.spatializerStrength,
        aiEnhanceReason = preset.description,
      )
    )
    scheduleCloudSync()
  }

  fun saveCurrentPresetToCloud(name: String, description: String) {
    val cleanName = name.trim().ifBlank { "Custom Preset" }
    val current = player.dspState.value
    viewModelScope.launch {
      val preset = EqPresetDefinition(
        id = "eq_${System.currentTimeMillis()}",
        name = cleanName,
        description = description.ifBlank { "Saved user EQ & volume boost curve" },
        bandGainsMb = current.bandGainsMb,
        loudnessBoostMb = current.loudnessBoostMb,
        bassBoostStrength = current.bassBoostStrength,
        spatializerStrength = current.spatializerStrength,
        aiTuned = false,
      )
      firestoreRepo.saveEqPreset(currentUserId, preset)
        .onSuccess {
          player.updateDsp(current.copy(eqPresetName = cleanName))
          _bannerMessage.value = "EQ preset '$cleanName' synced to cloud."
        }
        .onFailure { err ->
          _bannerMessage.value = err.localizedMessage ?: "Failed to save preset"
        }
    }
  }

  fun deleteCloudEqPreset(presetId: String) {
    viewModelScope.launch {
      firestoreRepo.deleteEqPreset(currentUserId, presetId)
    }
  }

  fun enhanceSoundWithAi(outputDevice: String, userGoal: String) {
    viewModelScope.launch {
      _aiEnhanceState.value = UiState.Loading
      val currentTrack = playbackState.value.currentTrack
      val currentDsp = player.dspState.value
      aiRepo.enhanceAudioForTrack(
        track = currentTrack,
        outputDevice = outputDevice,
        userGoal = userGoal,
        currentLoudnessMb = currentDsp.loudnessBoostMb,
      ).onSuccess { result ->
        val updated = currentDsp.copy(
          eqPresetName = result.presetName,
          bandGainsMb = result.bandGainsMb,
          loudnessBoostMb = result.loudnessBoostMb,
          bassBoostStrength = result.bassBoostStrength,
          spatializerStrength = result.spatializerStrength,
          crossfadeSeconds = result.crossfadeSeconds,
          aiEnhanceReason = result.reason,
        )
        player.updateDsp(updated)
        _aiEnhanceState.value = UiState.Success(result.reason)
        scheduleCloudSync()
      }.onFailure { err ->
        _aiEnhanceState.value = UiState.Error(err.localizedMessage ?: "AI Sound Enhance failed.")
      }
    }
  }

  fun generateAiMoodPlaylist(moodPrompt: String) {
    val cleanMood = moodPrompt.trim().ifBlank { "Midnight Chill electronic flow" }
    viewModelScope.launch {
      _aiMoodState.value = UiState.Loading
      val available = catalogTracks.value
      aiRepo.generateMoodPlaylist(cleanMood, available)
        .onSuccess { suggestion ->
          _aiMoodState.value = UiState.Success(suggestion)
        }
        .onFailure { err ->
          _aiMoodState.value = UiState.Error(err.localizedMessage ?: "AI Mood DJ failed.")
        }
    }
  }

  fun saveAndPlayAiSuggestion(suggestion: AiMoodSuggestion) {
    viewModelScope.launch {
      val result = firestoreRepo.saveDynamicPlaylist(
        userId = currentUserId,
        playlistId = "ai_pl_${System.currentTimeMillis()}",
        name = suggestion.playlistTitle,
        description = suggestion.description,
        mood = suggestion.moodLabel,
        aiGenerated = true,
        coverKey = suggestion.coverKey,
        trackIds = suggestion.trackIds,
        recommendedEqPreset = suggestion.recommendedEqPreset,
      )
      result.onSuccess {
        val allMap = catalogTracks.value.associateBy { it.id }
        val tracks = suggestion.trackIds.mapNotNull { allMap[it] }
        if (tracks.isNotEmpty()) {
          player.playQueue(tracks, 0)
        }
        _bannerMessage.value = "Saved & synced '${suggestion.playlistTitle}' to all devices!"
      }.onFailure { err ->
        _bannerMessage.value = err.localizedMessage ?: "Failed to save AI playlist"
      }
    }
  }

  fun createCustomPlaylist(name: String, mood: String, initialTrack: Track?) {
    val cleanName = name.trim().ifBlank { "My Aura Mix" }
    viewModelScope.launch {
      val ids = if (initialTrack != null) listOf(initialTrack.id) else emptyList()
      if (initialTrack != null) {
        firestoreRepo.upsertSyncedTrack(currentUserId, initialTrack, initialTrack.favorite)
      }
      firestoreRepo.saveDynamicPlaylist(
        userId = currentUserId,
        playlistId = "pl_${System.currentTimeMillis()}",
        name = cleanName,
        description = "Custom cross-device dynamic playlist",
        mood = mood.ifBlank { "Personal" },
        aiGenerated = false,
        coverKey = "studio",
        trackIds = ids,
        recommendedEqPreset = player.dspState.value.eqPresetName,
      ).onSuccess {
        _bannerMessage.value = "Playlist '$cleanName' synced to cloud."
      }.onFailure { err ->
        _bannerMessage.value = err.localizedMessage ?: "Failed to create playlist"
      }
    }
  }

  fun addTrackToPlaylist(playlist: SyncedDynamicPlaylist, track: Track) {
    viewModelScope.launch {
      firestoreRepo.upsertSyncedTrack(currentUserId, track, track.favorite)
      val updatedIds = (playlist.trackIds + track.id).distinct().take(100)
      firestoreRepo.saveDynamicPlaylist(
        userId = currentUserId,
        playlistId = playlist.id,
        name = playlist.name,
        description = playlist.description,
        mood = playlist.mood,
        aiGenerated = playlist.aiGenerated,
        coverKey = playlist.coverKey,
        trackIds = updatedIds,
        recommendedEqPreset = playlist.recommendedEqPreset,
      ).onSuccess {
        _bannerMessage.value = "Added '${track.title}' to ${playlist.name}"
      }
    }
  }

  fun deletePlaylist(playlistId: String) {
    viewModelScope.launch {
      firestoreRepo.deletePlaylist(currentUserId, playlistId)
    }
  }

  fun toggleFavorite(track: Track) {
    val nextFav = !track.favorite
    viewModelScope.launch {
      firestoreRepo.upsertSyncedTrack(currentUserId, track, nextFav)
        .onFailure { err ->
          _bannerMessage.value = err.localizedMessage ?: "Failed to sync favorite"
        }
    }
  }

  fun downloadTrackOffline(track: Track) {
    if (track.id in _downloadingTrackIds.value) return
    viewModelScope.launch {
      _downloadingTrackIds.update { it + track.id }
      offlineRepo.downloadTrackForOffline(track)
        .onSuccess {
          firestoreRepo.upsertSyncedTrack(currentUserId, track, track.favorite)
          _bannerMessage.value = "Saved '${track.title}' for offline playback!"
        }
        .onFailure { err ->
          _bannerMessage.value = err.localizedMessage ?: "Offline download failed"
        }
      _downloadingTrackIds.update { it - track.id }
    }
  }

  fun removeOfflineTrack(trackId: String) {
    viewModelScope.launch {
      offlineRepo.removeOfflineTrack(trackId)
      _bannerMessage.value = "Removed offline copy from device"
    }
  }

  fun importLocalAudio(uri: Uri) {
    viewModelScope.launch {
      offlineRepo.importLocalAudioUri(uri)
        .onSuccess { imported ->
          firestoreRepo.upsertSyncedTrack(currentUserId, imported, favorite = false)
          _bannerMessage.value = "Imported '${imported.title}' to Offline Vault"
        }
        .onFailure { err ->
          _bannerMessage.value = err.localizedMessage ?: "Failed to import audio file"
        }
    }
  }

  fun syncNow() {
    viewModelScope.launch {
      performCloudSync()
    }
  }

  private fun scheduleCloudSync() {
    dspSyncDebounceJob?.cancel()
    dspSyncDebounceJob = viewModelScope.launch {
      delay(650L)
      performCloudSync()
    }
  }

  private suspend fun performCloudSync() {
    _syncStatus.update { it.copy(isSyncing = true, syncError = null) }
    val pb = playbackState.value
    val result = firestoreRepo.syncDspAndPlayback(
      userId = currentUserId,
      dspState = player.dspState.value,
      activeMood = _activeMood.value,
      lastTrack = pb.currentTrack,
      lastPositionMs = pb.positionMs,
      offlineOnlyMode = _offlineOnlyMode.value,
    )
    result.onSuccess {
      _syncStatus.update {
        it.copy(
          isSyncing = false,
          lastSyncLabel = "All devices synced",
          syncError = null,
        )
      }
    }.onFailure { err ->
      _syncStatus.update {
        it.copy(
          isSyncing = false,
          syncError = err.localizedMessage ?: "Sync paused (offline)",
        )
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    dspSyncDebounceJob?.cancel()
    // Do NOT release DualCrossfadePlayer here: PlaybackEngineHolder & MusicPlaybackService keep
    // music playing (and paused notification alive) when the user exits the app.
  }
}
