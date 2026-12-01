package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

private const val TAG = "PlaybackEngineHolder"

/**
 * Application-scoped audio engine holder so playback, crossfade, DSP effects, and
 * MediaSession state persist seamlessly across Activity restarts, screen off, and backgrounding.
 */
object PlaybackEngineHolder {
  @Volatile
  private var dspController: AudioDspController? = null

  @Volatile
  private var crossfadePlayer: DualCrossfadePlayer? = null

  @Volatile
  private var controllerFuture: ListenableFuture<MediaController>? = null

  fun getOrCreatePlayer(context: Context): DualCrossfadePlayer {
    crossfadePlayer?.let { return it }
    synchronized(this) {
      crossfadePlayer?.let { return it }
      val appCtx = context.applicationContext
      val dsp = dspController ?: AudioDspController().also { dspController = it }
      val player = DualCrossfadePlayer(
        context = appCtx,
        dspController = dsp,
        onPlaybackEngaged = { ensureServiceConnected(appCtx) },
      )
      crossfadePlayer = player
      return player
    }
  }

  fun ensureServiceConnected(context: Context) {
    val appCtx = context.applicationContext
    try {
      appCtx.startService(Intent(appCtx, MusicPlaybackService::class.java))
    } catch (e: Exception) {
      Log.w(TAG, "Deferred startService (background restriction or already bound): ${e.message}")
    }

    if (controllerFuture == null) {
      synchronized(this) {
        if (controllerFuture == null) {
          val token = SessionToken(appCtx, ComponentName(appCtx, MusicPlaybackService::class.java))
          val future = MediaController.Builder(appCtx, token).buildAsync()
          controllerFuture = future
          future.addListener(
            {
              try {
                future.get()
              } catch (e: Exception) {
                Log.w(TAG, "MediaController connection error: ${e.message}")
                controllerFuture = null
              }
            },
            { runnable -> runnable.run() },
          )
        }
      }
    }
  }
}
