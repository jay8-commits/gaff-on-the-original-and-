package com.example

import com.example.data.remote.OnlineMusicRepository
import com.example.model.SyncedUserAudioProfile
import com.example.model.Track
import com.example.network.AdBlockerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun curatedCatalog_containsFullLengthSongsAndDefaultMoodIsAll() {
    val catalog = OnlineMusicRepository().getCuratedStudioCatalog()
    assertTrue("Expected > 10 catalog tracks", catalog.size > 10)
    assertTrue("All catalog tracks must be full length", catalog.all { it.isFullTrack && it.durationMs > 60_000L })
    assertEquals("All", SyncedUserAudioProfile().activeMood)
  }

  @Test
  fun profileToCreateMap_clampsLoudnessAndCrossfadeBounds() {
    val profile = SyncedUserAudioProfile(
      userId = "uid_123",
      eqPresetName = "Turbo",
      loudnessBoostMb = 9000L,
      bassBoostStrength = 2500L,
      spatializerStrength = -50L,
      crossfadeSeconds = 30L,
      lastPositionMs = -10L,
    )
    val map = profile.toCreateMap("uid_123")
    assertEquals(1500L, map["loudnessBoostMb"])
    assertEquals(1000L, map["bassBoostStrength"])
    assertEquals(0L, map["spatializerStrength"])
    assertEquals(12L, map["crossfadeSeconds"])
    assertEquals(0L, map["lastPositionMs"])
    assertFalse("Map must not include @DocumentId 'id'", map.containsKey("id"))
  }

  @Test
  fun trackPlayableUri_prefersLocalFileOverRemoteStream() {
    val track = Track(
      id = "t1",
      title = "Neon",
      artist = "Aura",
      album = "Single",
      streamUrl = "https://example.com/song.mp3",
      localFilePath = "/data/user/0/com.example/files/offline_tracks/t1.mp3",
      downloadedOffline = true,
    )
    assertTrue(track.playableUri.startsWith("/data/"))
  }

  @Test
  fun adBlockerEngine_blocksAdDomainsAndAudioAdPaths_andAllowsCleanMusic() {
    assertTrue(
      AdBlockerEngine.evaluateUrl("https://pubads.g.doubleclick.net/gampad/ads", enabled = true).blocked
    )
    assertTrue(
      AdBlockerEngine.evaluateUrl("https://cdn.adswizz.com/stream/audio.mp3", enabled = true).blocked
    )
    assertTrue(
      AdBlockerEngine.evaluateUrl("https://audio.example.com/vast/preroll?id=12", enabled = true).blocked
    )
    assertFalse(
      AdBlockerEngine.evaluateUrl("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3", enabled = true).blocked
    )
    assertFalse(
      AdBlockerEngine.evaluateUrl("https://pubads.g.doubleclick.net/gampad/ads", enabled = false).blocked
    )
  }

  @Test
  fun adBlockerEngine_filtersSponsoredTracksAndCustomKeywords() {
    assertTrue(
      AdBlockerEngine.isSponsoredTrack(
        title = "Sponsored Message - Upgrade Now",
        artist = "Promo",
        streamUrl = "https://cdn.example.com/spot.mp3",
        enabled = true,
      )
    )
    assertTrue(
      AdBlockerEngine.evaluateUrl(
        url = "https://stream.myhost.com/promo-banner.mp3",
        enabled = true,
        customKeywords = setOf("promo-banner"),
      ).blocked
    )
    assertFalse(
      AdBlockerEngine.isSponsoredTrack(
        title = "Neon Horizon Drive",
        artist = "AuraSound Studio",
        streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
        enabled = true,
      )
    )
  }
}
