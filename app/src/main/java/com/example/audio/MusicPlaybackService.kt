package com.example.audio

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.model.RepeatMode
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

class MusicPlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null
  private var sessionPlayer: AuraSessionPlayerAdapter? = null
  private var dualPlayer: DualCrossfadePlayer? = null

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    val engine = PlaybackEngineHolder.getOrCreatePlayer(applicationContext)
    dualPlayer = engine

    val adapter = AuraSessionPlayerAdapter(engine)
    sessionPlayer = adapter
    engine.onSessionStateChanged = { adapter.notifyEngineChanged() }

    val launchIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val sessionActivityPendingIntent = PendingIntent.getActivity(
      this,
      0,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    mediaSession = MediaSession.Builder(this, adapter)
      .setSessionActivity(sessionActivityPendingIntent)
      .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    // Spotify-style persistence: keep service & MediaStyle notification alive both while
    // playing AND when paused with an active track so the user can resume from lock screen/shade.
    val hasActiveTrack = dualPlayer?.state?.value?.currentTrack != null
    if (!hasActiveTrack) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    dualPlayer?.onSessionStateChanged = null
    mediaSession?.release()
    mediaSession = null
    sessionPlayer = null
    super.onDestroy()
  }
}

@UnstableApi
private class AuraSessionPlayerAdapter(
  private val dualPlayer: DualCrossfadePlayer,
) : SimpleBasePlayer(Looper.getMainLooper()) {

  private val mainHandler = Handler(Looper.getMainLooper())

  private val supportedCommands = Player.Commands.Builder()
    .addAll(
      Player.COMMAND_PLAY_PAUSE,
      Player.COMMAND_PREPARE,
      Player.COMMAND_STOP,
      Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
      Player.COMMAND_SEEK_TO_MEDIA_ITEM,
      Player.COMMAND_SEEK_TO_NEXT,
      Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
      Player.COMMAND_SEEK_TO_PREVIOUS,
      Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
      Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
      Player.COMMAND_GET_MEDIA_ITEMS_METADATA,
      Player.COMMAND_GET_TIMELINE,
      Player.COMMAND_GET_METADATA,
      Player.COMMAND_SET_SHUFFLE_MODE,
      Player.COMMAND_SET_REPEAT_MODE,
    )
    .build()

  fun notifyEngineChanged() {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      invalidateState()
    } else {
      mainHandler.post { invalidateState() }
    }
  }

  override fun getState(): State {
    val pb = dualPlayer.state.value
    val queue = pb.queue

    val repeat = when (pb.repeatMode) {
      RepeatMode.ONE -> Player.REPEAT_MODE_ONE
      RepeatMode.ALL -> Player.REPEAT_MODE_ALL
      RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    }

    if (queue.isEmpty()) {
      return State.Builder()
        .setAvailableCommands(supportedCommands)
        .setPlaybackState(Player.STATE_IDLE)
        .setPlayWhenReady(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        .setCurrentMediaItemIndex(C.INDEX_UNSET)
        .setContentPositionMs(0L)
        .setShuffleModeEnabled(pb.shuffleEnabled)
        .setRepeatMode(repeat)
        .build()
    }

    val safeIndex = pb.currentIndex.coerceIn(0, queue.lastIndex)
    val items = queue.mapIndexed { index, track ->
      val durMs = if (index == safeIndex && pb.durationMs > 0L) pb.durationMs else track.durationMs
      val durUs = if (durMs > 0L) durMs * 1000L else C.TIME_UNSET
      MediaItemData.Builder("${track.id}_$index")
        .setMediaItem(dualPlayer.buildMediaItem(track))
        .setMediaMetadata(dualPlayer.buildMediaMetadata(track))
        .setDurationUs(durUs)
        .setIsSeekable(durUs != C.TIME_UNSET)
        .build()
    }

    return State.Builder()
      .setAvailableCommands(supportedCommands)
      .setPlaylist(items)
      .setCurrentMediaItemIndex(safeIndex)
      .setPlaybackState(dualPlayer.activePlaybackState())
      .setPlayWhenReady(dualPlayer.playWhenReadyFlag(), Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
      .setContentPositionMs { dualPlayer.currentPositionMs() }
      .setShuffleModeEnabled(pb.shuffleEnabled)
      .setRepeatMode(repeat)
      .build()
  }

  override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
    dualPlayer.setPlayWhenReady(playWhenReady)
    return immediateVoidFuture()
  }

  override fun handlePrepare(): ListenableFuture<*> {
    dualPlayer.prepareCurrent()
    return immediateVoidFuture()
  }

  override fun handleStop(): ListenableFuture<*> {
    dualPlayer.stopPlayback()
    return immediateVoidFuture()
  }

  override fun handleSeek(
    mediaItemIndex: Int,
    positionMs: Long,
    @Player.Command seekCommand: Int,
  ): ListenableFuture<*> {
    when (seekCommand) {
      Player.COMMAND_SEEK_TO_NEXT,
      Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> dualPlayer.next(manualTrigger = true)
      Player.COMMAND_SEEK_TO_PREVIOUS,
      Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> dualPlayer.previous()
      else -> {
        val currentIdx = dualPlayer.state.value.currentIndex
        val targetPos = if (positionMs == C.TIME_UNSET) 0L else positionMs.coerceAtLeast(0L)
        if (mediaItemIndex != C.INDEX_UNSET && mediaItemIndex != currentIdx) {
          dualPlayer.seekToQueueIndex(mediaItemIndex, targetPos)
        } else {
          dualPlayer.seekTo(targetPos)
        }
      }
    }
    return immediateVoidFuture()
  }

  override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean): ListenableFuture<*> {
    dualPlayer.setShuffleEnabled(shuffleModeEnabled)
    return immediateVoidFuture()
  }

  override fun handleSetRepeatMode(repeatMode: Int): ListenableFuture<*> {
    dualPlayer.setRepeatModeFromSession(repeatMode)
    return immediateVoidFuture()
  }

  private fun immediateVoidFuture(): ListenableFuture<Any?> = object : ListenableFuture<Any?> {
    override fun cancel(mayInterruptIfRunning: Boolean): Boolean = false
    override fun isCancelled(): Boolean = false
    override fun isDone(): Boolean = true
    override fun get(): Any? = null
    override fun get(timeout: Long, unit: TimeUnit): Any? = null
    override fun addListener(listener: Runnable, executor: Executor) {
      executor.execute(listener)
    }
  }
}
