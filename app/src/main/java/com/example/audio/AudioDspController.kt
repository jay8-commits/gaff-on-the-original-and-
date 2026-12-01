package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.example.model.AudioDspState

private const val TAG = "AudioDspController"

class AudioDspController {
  private var equalizer: Equalizer? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var bassBoost: BassBoost? = null
  private var virtualizer: Virtualizer? = null
  private var currentSessionId: Int = 0

  private var latestState: AudioDspState = AudioDspState()

  fun attachToSession(audioSessionId: Int): AudioDspState {
    if (audioSessionId <= 0) return latestState
    if (audioSessionId == currentSessionId && equalizer != null) {
      applyDspState(latestState)
      return latestState
    }

    releaseEffects()
    currentSessionId = audioSessionId

    var hardwareEqReady = false
    var minLevel = latestState.minBandLevelMb
    var maxLevel = latestState.maxBandLevelMb
    var centerFreqs = latestState.bandCenterFreqsHz

    try {
      equalizer = Equalizer(0, audioSessionId).apply {
        enabled = true
        val bandCount = numberOfBands.toInt().coerceAtLeast(1)
        val range = bandLevelRange
        minLevel = range[0].toInt()
        maxLevel = range[1].toInt()
        centerFreqs = (0 until minOf(bandCount, 5)).map { idx ->
          (getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
        }
        hardwareEqReady = true
      }
    } catch (e: Exception) {
      Log.w(TAG, "Hardware Equalizer unavailable on session $audioSessionId: ${e.message}")
      equalizer = null
    }

    try {
      loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
        enabled = true
      }
    } catch (e: Exception) {
      Log.w(TAG, "LoudnessEnhancer unavailable on session $audioSessionId: ${e.message}")
      loudnessEnhancer = null
    }

    try {
      bassBoost = BassBoost(0, audioSessionId).apply {
        enabled = true
      }
    } catch (e: Exception) {
      Log.w(TAG, "BassBoost unavailable on session $audioSessionId: ${e.message}")
      bassBoost = null
    }

    try {
      virtualizer = Virtualizer(0, audioSessionId).apply {
        enabled = true
      }
    } catch (e: Exception) {
      Log.w(TAG, "Virtualizer unavailable on session $audioSessionId: ${e.message}")
      virtualizer = null
    }

    latestState = latestState.copy(
      minBandLevelMb = minLevel,
      maxBandLevelMb = maxLevel,
      bandCenterFreqsHz = centerFreqs,
      hardwareEqActive = hardwareEqReady,
    )
    applyDspState(latestState)
    return latestState
  }

  fun applyDspState(state: AudioDspState): AudioDspState {
    latestState = state
    val eq = equalizer
    if (eq != null) {
      try {
        eq.enabled = true
        val bandCount = eq.numberOfBands.toInt()
        for (i in 0 until minOf(bandCount, state.bandGainsMb.size)) {
          val clamped = state.bandGainsMb[i]
            .coerceIn(state.minBandLevelMb, state.maxBandLevelMb)
            .toShort()
          eq.setBandLevel(i.toShort(), clamped)
        }
      } catch (e: Exception) {
        Log.w(TAG, "Failed applying EQ bands: ${e.message}")
      }
    }

    try {
      loudnessEnhancer?.let { enhancer ->
        val gain = state.loudnessBoostMb.coerceIn(0, 1500)
        enhancer.enabled = gain > 0
        enhancer.setTargetGain(gain)
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed applying LoudnessEnhancer: ${e.message}")
    }

    try {
      bassBoost?.let { boost ->
        if (boost.strengthSupported) {
          val strength = state.bassBoostStrength.coerceIn(0, 1000).toShort()
          boost.enabled = strength > 0
          boost.setStrength(strength)
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed applying BassBoost: ${e.message}")
    }

    try {
      virtualizer?.let { virt ->
        if (virt.strengthSupported) {
          val strength = state.spatializerStrength.coerceIn(0, 1000).toShort()
          virt.enabled = strength > 0
          virt.setStrength(strength)
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed applying Virtualizer: ${e.message}")
    }

    return latestState
  }

  fun releaseEffects() {
    try { equalizer?.release() } catch (_: Exception) {}
    try { loudnessEnhancer?.release() } catch (_: Exception) {}
    try { bassBoost?.release() } catch (_: Exception) {}
    try { virtualizer?.release() } catch (_: Exception) {}
    equalizer = null
    loudnessEnhancer = null
    bassBoost = null
    virtualizer = null
    currentSessionId = 0
  }
}
