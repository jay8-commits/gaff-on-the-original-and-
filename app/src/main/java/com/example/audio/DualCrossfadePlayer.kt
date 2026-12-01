package com.example.audio

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.model.AudioDspState
import com.example.model.RepeatMode
import com.example.model.Track
import com.example.network.AuraShieldManager
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "DualCrossfadePlayer"

data class PlaybackState(
  val currentTrack: Track? = null,
  val queue: List<Track> = emptyList(),
  val currentIndex: Int = -1,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatMode = RepeatMode.ALL,
  val isCrossfading: Boolean = false,
  val crossfadeProgress: Float = 0f,
  val audioSessionId: Int = 0,
  val playbackError: String? = null,
)

class DualCrossfadePlayer(
  context: Context,
  private val dspController: AudioDspController,
  private val onPlaybackEngaged: (() -> Unit)? = null,
) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile
  var onSessionStateChanged: (() -> Unit)? = null

  private val audioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
    .build()

  private val playerA = ExoPlayer.Builder(appContext)
    .setAudioAttributes(audioAttributes, true)
    .setHandleAudioBecomingNoisy(true)
    .build()

  private val playerB = ExoPlayer.Builder(appContext)
    .setAudioAttributes(audioAttributes, false)
    .setHandleAudioBecomingNoisy(true)
    .build()

  private var activeIsA = true
  private var crossfadeSeconds = 5
  private var crossfadeJob: Job? = null
  private var progressJob: Job? = null
  private var autoCrossfadeTriggeredForIndex = -1

  private val _state = MutableStateFlow(PlaybackState())
  val state: StateFlow<PlaybackState> = _state.asStateFlow()

  private val _dspState = MutableStateFlow(AudioDspState())
  val dspState: StateFlow<AudioDspState> = _dspState.asStateFlow()

  private val activePlayer: ExoPlayer
    get() = if (activeIsA) playerA else playerB

  private val standbyPlayer: ExoPlayer
    get() = if (activeIsA) playerB else playerA

  private val listenerA = createPlayerListener(isPlayerA = true)
  private val listenerB = createPlayerListener(isPlayerA = false)

  init {
    playerA.addListener(listenerA)
    playerB.addListener(listenerB)
    attachDspToActivePlayer()
    startProgressTicker()
  }

  private fun notifySessionChanged() {
    onSessionStateChanged?.invoke()
  }

  private fun createPlayerListener(isPlayerA: Boolean): Player.Listener {
    return object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlayerA == activeIsA) {
          _state.update { it.copy(isPlaying = isPlaying) }
          notifySessionChanged()
        }
      }

      override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (isPlayerA == activeIsA) {
          notifySessionChanged()
        }
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        if (isPlayerA != activeIsA) return
        val buffering = playbackState == Player.STATE_BUFFERING
        _state.update { it.copy(isBuffering = buffering) }
        if (playbackState == Player.STATE_READY) {
          attachDspToActivePlayer()
          val dur = activePlayer.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
          _state.update { it.copy(durationMs = dur, playbackError = null) }
        } else if (playbackState == Player.STATE_ENDED) {
          if (crossfadeJob?.isActive != true) {
            handleTrackEnded()
          }
        }
        notifySessionChanged()
      }

      override fun onAudioSessionIdChanged(audioSessionId: Int) {
        if (isPlayerA == activeIsA) {
          attachDspToActivePlayer()
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        if (isPlayerA == activeIsA) {
          Log.e(TAG, "ExoPlayer error on active player", error)
          _state.update {
            it.copy(
              isPlaying = false,
              isBuffering = false,
              playbackError = error.localizedMessage ?: "Audio stream unavailable.",
            )
          }
          notifySessionChanged()
        }
      }
    }
  }

  fun currentPositionMs(): Long = activePlayer.currentPosition.coerceAtLeast(0L)

  fun playWhenReadyFlag(): Boolean {
    return if (_state.value.isCrossfading) true else activePlayer.playWhenReady
  }

  fun activePlaybackState(): Int {
    val current = _state.value
    if (current.currentTrack == null) return Player.STATE_IDLE
    if (current.isCrossfading) return Player.STATE_READY
    val exoState = activePlayer.playbackState
    return if (exoState == Player.STATE_IDLE) Player.STATE_READY else exoState
  }

  fun playQueue(tracks: List<Track>, startIndex: Int = 0, startPositionMs: Long = 0L) {
    if (tracks.isEmpty()) return
    val safeTracks = tracks.filterNot { track ->
      AuraShieldManager.shouldBlockTrack(track.title, track.artist, track.streamUrl)
    }
    if (safeTracks.isEmpty()) {
      _state.update { it.copy(playbackError = "Blocked ad/sponsored stream via AuraShield.") }
      notifySessionChanged()
      return
    }
    val requestedTrack = tracks.getOrNull(startIndex)
    val idx = requestedTrack?.let { req -> safeTracks.indexOfFirst { it.id == req.id } }
      ?.takeIf { it >= 0 }
      ?: startIndex.coerceIn(0, safeTracks.lastIndex)

    crossfadeJob?.cancel()
    standbyPlayer.stop()
    standbyPlayer.volume = 0f
    autoCrossfadeTriggeredForIndex = -1

    val track = safeTracks[idx]
    _state.update {
      it.copy(
        queue = safeTracks,
        currentIndex = idx,
        currentTrack = track,
        isCrossfading = false,
        crossfadeProgress = 0f,
        playbackError = null,
      )
    }
    onPlaybackEngaged?.invoke()
    prepareAndPlay(activePlayer, track, volume = 1f, startPosMs = startPositionMs)
    attachDspToActivePlayer()
    notifySessionChanged()
  }

  fun playSingleTrack(track: Track) {
    if (AuraShieldManager.shouldBlockTrack(track.title, track.artist, track.streamUrl)) {
      _state.update { it.copy(playbackError = "AuraShield blocked ad/tracker stream.") }
      return
    }
    val currentQueue = _state.value.queue
    val existingIndex = currentQueue.indexOfFirst { it.id == track.id }
    if (existingIndex >= 0) {
      playQueue(currentQueue, existingIndex)
    } else {
      val updatedQueue = listOf(track) + currentQueue
      playQueue(updatedQueue, 0)
    }
  }

  fun setPlayWhenReady(playWhenReady: Boolean) {
    val currentTrack = _state.value.currentTrack
    if (playWhenReady) {
      onPlaybackEngaged?.invoke()
      if (activePlayer.playbackState == Player.STATE_IDLE && currentTrack != null) {
        prepareAndPlay(activePlayer, currentTrack, volume = 1f, startPosMs = _state.value.positionMs)
      } else {
        activePlayer.play()
      }
    } else {
      crossfadeJob?.cancel()
      standbyPlayer.pause()
      standbyPlayer.stop()
      standbyPlayer.volume = 0f
      activePlayer.volume = 1f
      activePlayer.pause()
      _state.update { it.copy(isPlaying = false, isCrossfading = false, crossfadeProgress = 0f) }
    }
    notifySessionChanged()
  }

  fun togglePlayPause() {
    setPlayWhenReady(!activePlayer.isPlaying)
  }

  fun seekTo(positionMs: Long) {
    val clamped = positionMs.coerceAtLeast(0L)
    activePlayer.seekTo(clamped)
    _state.update { it.copy(positionMs = clamped) }
    notifySessionChanged()
  }

  fun seekToQueueIndex(index: Int, positionMs: Long = 0L) {
    val current = _state.value
    if (index !in current.queue.indices) return
    if (index == current.currentIndex) {
      seekTo(positionMs)
    } else {
      playQueue(current.queue, index, startPositionMs = positionMs.coerceAtLeast(0L))
    }
  }

  fun prepareCurrent() {
    val currentTrack = _state.value.currentTrack ?: return
    if (activePlayer.playbackState == Player.STATE_IDLE) {
      val uri = resolvePlayableUri(currentTrack) ?: return
      activePlayer.setMediaItem(buildMediaItem(currentTrack, uri))
      activePlayer.prepare()
      notifySessionChanged()
    }
  }

  fun stopPlayback() {
    crossfadeJob?.cancel()
    standbyPlayer.stop()
    activePlayer.pause()
    activePlayer.seekTo(0L)
    _state.update { it.copy(isPlaying = false, positionMs = 0L, isCrossfading = false) }
    notifySessionChanged()
  }

  fun next(manualTrigger: Boolean = true) {
    val current = _state.value
    if (current.queue.isEmpty()) return
    val nextIndex = computeNextIndex(current)
    if (nextIndex < 0) return

    if (crossfadeSeconds > 0 && current.isPlaying && current.queue.size > 1) {
      startCrossfadeTo(nextIndex)
    } else {
      playQueue(current.queue, nextIndex)
    }
  }

  fun previous() {
    val current = _state.value
    if (current.queue.isEmpty()) return
    if (activePlayer.currentPosition > 3500L) {
      seekTo(0L)
      return
    }
    val prevIndex = if (current.currentIndex > 0) current.currentIndex - 1 else current.queue.lastIndex
    playQueue(current.queue, prevIndex)
  }

  fun setShuffleEnabled(enabled: Boolean) {
    _state.update { it.copy(shuffleEnabled = enabled) }
    notifySessionChanged()
  }

  fun toggleShuffle() {
    setShuffleEnabled(!_state.value.shuffleEnabled)
  }

  fun setRepeatModeFromSession(@Player.RepeatMode playerRepeatMode: Int) {
    val mapped = when (playerRepeatMode) {
      Player.REPEAT_MODE_ONE -> RepeatMode.ONE
      Player.REPEAT_MODE_ALL -> RepeatMode.ALL
      else -> RepeatMode.OFF
    }
    _state.update { it.copy(repeatMode = mapped) }
    notifySessionChanged()
  }

  fun cycleRepeatMode() {
    _state.update { state ->
      val next = when (state.repeatMode) {
        RepeatMode.OFF -> RepeatMode.ALL
        RepeatMode.ALL -> RepeatMode.ONE
        RepeatMode.ONE -> RepeatMode.OFF
      }
      state.copy(repeatMode = next)
    }
    notifySessionChanged()
  }

  fun updateDsp(newDspState: AudioDspState) {
    crossfadeSeconds = newDspState.crossfadeSeconds.coerceIn(0, 12)
    val applied = dspController.applyDspState(newDspState)
    _dspState.value = applied
  }

  fun buildMediaItem(track: Track, resolvedUri: Uri? = resolvePlayableUri(track)): MediaItem {
    val builder = MediaItem.Builder()
      .setMediaId(track.id)
      .setMediaMetadata(buildMediaMetadata(track))
    if (resolvedUri != null) {
      builder.setUri(resolvedUri)
    }
    return builder.build()
  }

  fun buildMediaMetadata(track: Track): MediaMetadata {
    val artUri = if (track.artworkUrl.isNotBlank() && !AuraShieldManager.shouldBlockUrl(track.artworkUrl)) {
      Uri.parse(track.artworkUrl)
    } else {
      val resId = when (track.coverKey.lowercase()) {
        "midnight" -> R.drawable.img_cover_midnight
        "euphoria" -> R.drawable.img_cover_euphoria
        "chill" -> R.drawable.img_cover_chill
        else -> R.drawable.img_hero_studio
      }
      Uri.Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(appContext.packageName)
        .appendPath(resId.toString())
        .build()
    }

    return MediaMetadata.Builder()
      .setTitle(track.title)
      .setArtist(track.artist)
      .setAlbumTitle(track.album)
      .setArtworkUri(artUri)
      .build()
  }

  private fun resolvePlayableUri(track: Track): Uri? {
    val uriString = track.playableUri
    if (uriString.isBlank()) return null
    return if (uriString.startsWith("/")) Uri.fromFile(File(uriString)) else Uri.parse(uriString)
  }

  private fun computeNextIndex(current: PlaybackState): Int {
    if (current.queue.isEmpty()) return -1
    if (current.repeatMode == RepeatMode.ONE && current.currentIndex >= 0) {
      return current.currentIndex
    }
    if (current.shuffleEnabled && current.queue.size > 1) {
      val candidates = current.queue.indices.filter { it != current.currentIndex }
      return candidates.random()
    }
    val next = current.currentIndex + 1
    return when {
      next <= current.queue.lastIndex -> next
      current.repeatMode == RepeatMode.ALL -> 0
      else -> -1
    }
  }

  private fun handleTrackEnded() {
    val current = _state.value
    val nextIndex = computeNextIndex(current)
    if (nextIndex >= 0) {
      playQueue(current.queue, nextIndex)
    } else {
      _state.update { it.copy(isPlaying = false, positionMs = 0L) }
      notifySessionChanged()
    }
  }

  private fun startCrossfadeTo(targetIndex: Int) {
    val queue = _state.value.queue
    if (targetIndex !in queue.indices) return
    val nextTrack = queue[targetIndex]
    val fadeMs = (crossfadeSeconds.coerceIn(1, 12) * 1000L)

    crossfadeJob?.cancel()
    val outgoing = activePlayer
    val incoming = standbyPlayer

    prepareAndPlay(incoming, nextTrack, volume = 0f)

    crossfadeJob = scope.launch {
      _state.update {
        it.copy(
          isCrossfading = true,
          crossfadeProgress = 0f,
          currentIndex = targetIndex,
          currentTrack = nextTrack,
        )
      }
      notifySessionChanged()
      val steps = 30
      val stepDelay = (fadeMs / steps).coerceAtLeast(30L)
      for (step in 1..steps) {
        val t = step.toFloat() / steps.toFloat()
        val outVol = cos(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
        val inVol = sin(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
        outgoing.volume = outVol
        incoming.volume = inVol
        _state.update { it.copy(crossfadeProgress = t) }
        delay(stepDelay)
      }
      outgoing.pause()
      outgoing.stop()
      outgoing.volume = 0f
      outgoing.setAudioAttributes(audioAttributes, false)
      incoming.volume = 1f
      incoming.setAudioAttributes(audioAttributes, true)
      activeIsA = !activeIsA
      autoCrossfadeTriggeredForIndex = -1
      attachDspToActivePlayer()
      _state.update {
        it.copy(
          isCrossfading = false,
          crossfadeProgress = 0f,
          isPlaying = incoming.isPlaying,
        )
      }
      notifySessionChanged()
    }
  }

  private fun prepareAndPlay(player: ExoPlayer, track: Track, volume: Float, startPosMs: Long = 0L) {
    val uri = resolvePlayableUri(track)
    if (uri == null) {
      _state.update { it.copy(playbackError = "No playable audio URI for ${track.title}") }
      notifySessionChanged()
      return
    }
    if (AuraShieldManager.shouldBlockUrl(uri.toString())) {
      _state.update { it.copy(playbackError = "Blocked ad/tracker stream for ${track.title}") }
      notifySessionChanged()
      return
    }
    val mediaItem = buildMediaItem(track, uri)
    player.volume = volume
    player.setMediaItem(mediaItem)
    player.prepare()
    if (startPosMs > 0L) {
      player.seekTo(startPosMs)
    }
    player.play()
  }

  private fun attachDspToActivePlayer() {
    val sessionId = activePlayer.audioSessionId
    if (sessionId > 0) {
      val updated = dspController.attachToSession(sessionId)
      _dspState.value = updated
      _state.update { it.copy(audioSessionId = sessionId) }
    }
  }

  private fun startProgressTicker() {
    progressJob?.cancel()
    progressJob = scope.launch {
      while (true) {
        val current = _state.value
        val player = activePlayer
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it > 0 } ?: current.currentTrack?.durationMs ?: 0L
        _state.update {
          it.copy(
            positionMs = pos,
            durationMs = dur,
            isPlaying = player.isPlaying,
          )
        }

        if (crossfadeSeconds > 0 &&
          player.isPlaying &&
          dur > (crossfadeSeconds * 1000L + 2000L) &&
          current.queue.size > 1 &&
          crossfadeJob?.isActive != true &&
          autoCrossfadeTriggeredForIndex != current.currentIndex
        ) {
          val remainingMs = dur - pos
          if (remainingMs in 1..(crossfadeSeconds * 1000L)) {
            val nextIdx = computeNextIndex(current)
            if (nextIdx >= 0 && nextIdx != current.currentIndex) {
              autoCrossfadeTriggeredForIndex = current.currentIndex
              startCrossfadeTo(nextIdx)
            }
          }
        }
        delay(250L)
      }
    }
  }

  fun release() {
    progressJob?.cancel()
    crossfadeJob?.cancel()
    playerA.removeListener(listenerA)
    playerB.removeListener(listenerB)
    playerA.release()
    playerB.release()
    dspController.releaseEffects()
  }
}
