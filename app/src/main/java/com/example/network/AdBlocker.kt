package com.example.network

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import coil.Coil
import coil.ImageLoader
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

private val Context.auraShieldDataStore by preferencesDataStore(name = "aurashield_prefs")

data class AdBlockerState(
  val enabled: Boolean = true,
  val blockedCount: Int = 0,
  val recentBlockedHosts: List<String> = emptyList(),
  val customKeywords: Set<String> = emptySet(),
  val protectedDomainsCount: Int = AdBlockerEngine.DEFAULT_BLOCKED_DOMAINS.size,
)

data class BlockCheckResult(
  val blocked: Boolean,
  val matchedRule: String? = null,
  val host: String = "",
)

/**
 * Pure Kotlin matching engine for ad networks, audio ad insertion endpoints (VAST/VMAP/DAI),
 * and telemetry trackers. Tested on JVM without Android Context.
 */
object AdBlockerEngine {
  val DEFAULT_BLOCKED_DOMAINS: Set<String> = setOf(
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "pagead2.googlesyndication.com",
    "adservice.google.com",
    "google-analytics.com",
    "googletagmanager.com",
    "adswizz.com",
    "tritondigital.com",
    "ads.spotify.com",
    "adeventtracker.spotify.com",
    "moatads.com",
    "scorecardresearch.com",
    "criteo.com",
    "pubmatic.com",
    "rubiconproject.com",
    "appnexus.com",
    "adnxs.com",
    "amazon-adsystem.com",
    "taboola.com",
    "outbrain.com",
    "adsafeprotected.com",
    "adsrvr.org",
    "branch.io",
    "adjust.com",
    "appsflyer.com",
    "mopub.com",
    "unityads.unity3d.com",
    "applovin.com",
    "ironsrc.com",
    "chartboost.com",
    "vungle.com",
    "inmobi.com",
    "flurry.com",
    "quantserve.com",
  )

  val DEFAULT_BLOCKED_URL_PATTERNS: List<String> = listOf(
    "/vast",
    "/vmap",
    "/preroll",
    "/midroll",
    "/postroll",
    "/ad_break",
    "/adbreak",
    "/adserver",
    "sponsored_audio",
    "ad_unit=",
    "adtag=",
    "audio-ad",
  )

  private val SPONSORED_METADATA_TOKENS: List<String> = listOf(
    "[ad]",
    "(ad)",
    "sponsored message",
    "advertisement",
    "promo spot",
  )

  fun evaluateUrl(
    url: String,
    enabled: Boolean,
    customKeywords: Set<String> = emptySet(),
  ): BlockCheckResult {
    if (!enabled || url.isBlank()) return BlockCheckResult(blocked = false)

    val parsedHost = try {
      URI(url).host?.lowercase().orEmpty()
    } catch (_: Exception) {
      ""
    }
    val lowerUrl = url.lowercase()

    if (parsedHost.isNotBlank()) {
      for (domain in DEFAULT_BLOCKED_DOMAINS) {
        if (parsedHost == domain || parsedHost.endsWith(".$domain")) {
          return BlockCheckResult(blocked = true, matchedRule = domain, host = parsedHost)
        }
      }
    }

    for (pattern in DEFAULT_BLOCKED_URL_PATTERNS) {
      if (lowerUrl.contains(pattern)) {
        return BlockCheckResult(
          blocked = true,
          matchedRule = pattern,
          host = parsedHost.ifBlank { pattern },
        )
      }
    }

    for (keyword in customKeywords) {
      val clean = keyword.trim().lowercase()
      if (clean.length >= 2 && lowerUrl.contains(clean)) {
        return BlockCheckResult(
          blocked = true,
          matchedRule = "custom:$clean",
          host = parsedHost.ifBlank { clean },
        )
      }
    }

    return BlockCheckResult(blocked = false, host = parsedHost)
  }

  fun isSponsoredTrack(
    title: String,
    artist: String,
    streamUrl: String,
    enabled: Boolean,
    customKeywords: Set<String> = emptySet(),
  ): Boolean {
    if (!enabled) return false
    if (evaluateUrl(streamUrl, enabled = true, customKeywords = customKeywords).blocked) {
      return true
    }
    val combined = "${title.lowercase()} ${artist.lowercase()}"
    if (SPONSORED_METADATA_TOKENS.any { combined.contains(it) }) {
      return true
    }
    return customKeywords.any { kw ->
      val clean = kw.trim().lowercase()
      clean.length >= 2 && combined.contains(clean)
    }
  }
}

object AuraShieldManager {
  private val KEY_ENABLED = booleanPreferencesKey("ad_blocker_enabled")
  private val KEY_BLOCKED_COUNT = intPreferencesKey("ad_blocker_count")
  private val KEY_CUSTOM_KEYWORDS = stringSetPreferencesKey("ad_blocker_custom_keywords")

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile
  private var appContext: Context? = null

  @Volatile
  private var coilInstalled = false

  private val _state = MutableStateFlow(AdBlockerState())
  val state: StateFlow<AdBlockerState> = _state.asStateFlow()

  private val shieldInterceptor = Interceptor { chain ->
    val request = chain.request()
    val current = _state.value
    val url = request.url.toString()
    val result = AdBlockerEngine.evaluateUrl(
      url = url,
      enabled = current.enabled,
      customKeywords = current.customKeywords,
    )
    if (result.blocked) {
      recordBlockedEvent(result.host.ifBlank { result.matchedRule ?: "ad-tracker" })
      return@Interceptor Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(403)
        .message("Blocked by AuraShield Ad Blocker")
        .body("".toResponseBody("text/plain".toMediaType()))
        .build()
    }
    chain.proceed(request)
  }

  val sharedOkHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .addInterceptor(shieldInterceptor)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .build()
  }

  fun init(context: Context) {
    val ctx = context.applicationContext
    val firstInit = appContext == null
    appContext = ctx
    if (!coilInstalled) {
      coilInstalled = true
      Coil.setImageLoader {
        ImageLoader.Builder(ctx)
          .okHttpClient(sharedOkHttpClient)
          .crossfade(true)
          .build()
      }
    }
    if (firstInit) {
      scope.launch {
        try {
          val prefs = ctx.auraShieldDataStore.data.first()
          _state.update {
            it.copy(
              enabled = prefs[KEY_ENABLED] ?: true,
              blockedCount = prefs[KEY_BLOCKED_COUNT] ?: 0,
              customKeywords = prefs[KEY_CUSTOM_KEYWORDS] ?: emptySet(),
            )
          }
        } catch (_: Exception) {
        }
      }
    }
  }

  fun shouldBlockUrl(url: String): Boolean {
    val current = _state.value
    val result = AdBlockerEngine.evaluateUrl(
      url = url,
      enabled = current.enabled,
      customKeywords = current.customKeywords,
    )
    if (result.blocked) {
      recordBlockedEvent(result.host.ifBlank { result.matchedRule ?: "ad-stream" })
    }
    return result.blocked
  }

  fun shouldBlockTrack(title: String, artist: String, streamUrl: String): Boolean {
    val current = _state.value
    val blocked = AdBlockerEngine.isSponsoredTrack(
      title = title,
      artist = artist,
      streamUrl = streamUrl,
      enabled = current.enabled,
      customKeywords = current.customKeywords,
    )
    if (blocked) {
      recordBlockedEvent(title.ifBlank { streamUrl })
    }
    return blocked
  }

  fun setEnabled(enabled: Boolean) {
    _state.update { it.copy(enabled = enabled) }
    persistState()
  }

  fun toggleEnabled() {
    setEnabled(!_state.value.enabled)
  }

  fun addCustomKeyword(keyword: String) {
    val clean = keyword.trim().lowercase()
    if (clean.length < 2) return
    _state.update { it.copy(customKeywords = it.customKeywords + clean) }
    persistState()
  }

  fun removeCustomKeyword(keyword: String) {
    _state.update { it.copy(customKeywords = it.customKeywords - keyword) }
    persistState()
  }

  fun resetStats() {
    _state.update { it.copy(blockedCount = 0, recentBlockedHosts = emptyList()) }
    persistState()
  }

  private fun recordBlockedEvent(label: String) {
    _state.update { current ->
      val updatedRecent = (listOf(label) + current.recentBlockedHosts).distinct().take(10)
      current.copy(
        blockedCount = current.blockedCount + 1,
        recentBlockedHosts = updatedRecent,
      )
    }
    persistState()
  }

  private fun persistState() {
    val ctx = appContext ?: return
    val snapshot = _state.value
    scope.launch {
      try {
        ctx.auraShieldDataStore.edit { prefs ->
          prefs[KEY_ENABLED] = snapshot.enabled
          prefs[KEY_BLOCKED_COUNT] = snapshot.blockedCount
          prefs[KEY_CUSTOM_KEYWORDS] = snapshot.customKeywords
        }
      } catch (_: Exception) {
      }
    }
  }
}
