package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.audio.PlaybackEngineHolder
import com.example.data.local.AuraSoundDatabase
import com.example.data.local.OfflineTrackRepository
import com.example.data.remote.AiAudioRepository
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.OnlineMusicRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.isFirebaseConfigured
import com.example.firebase.signOut
import com.example.network.AuraShieldManager
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NowPlayingSheet
import com.example.ui.screens.AiMoodDjScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDiscoverScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SoundStudioScreen
import com.example.ui.theme.AuraSoundTheme
import com.example.ui.viewmodel.AuraSoundViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

const val ROUTE_DISCOVER = "discover"
const val ROUTE_STUDIO = "sound_studio"
const val ROUTE_MOOD_DJ = "ai_mood_dj"
const val ROUTE_LIBRARY = "library"

private data class NavDestination(
  val route: String,
  val label: String,
  val icon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Mandatory App Check initialization with launch intent BEFORE Compose UI or ViewModels
    configureAppCheck(this, intent)
    AuraShieldManager.init(applicationContext)
    enableEdgeToEdge()

    setContent {
      AuraSoundTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          AuraSoundRoot()
        }
      }
    }
  }
}

@Composable
fun AuraSoundRoot() {
  val context = LocalContext.current
  val firebaseConfigured = remember(context) { isFirebaseConfigured(context) }

  if (!firebaseConfigured) {
    key("local_device_user") {
      AuthenticatedAuraSoundApp(
        currentUserId = "local_device_user",
        userDisplayName = "Local Studio",
        userEmail = "Local Audio Mode (add google-services.json for Cloud Sync)",
        firebaseConfigured = false,
      )
    }
    return
  }

  val auth = remember { Firebase.auth }
  var currentUser by remember { mutableStateOf(auth.currentUser) }

  DisposableEffect(auth) {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      currentUser = firebaseAuth.currentUser
    }
    auth.addAuthStateListener(listener)
    onDispose { auth.removeAuthStateListener(listener) }
  }

  val observedUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = currentUser)
  val activeUser = observedUser ?: currentUser

  if (activeUser == null) {
    AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
  } else {
    val uid = activeUser.uid
    val displayName = activeUser.displayName.orEmpty()
    val email = activeUser.email.orEmpty()

    key(uid) {
      AuthenticatedAuraSoundApp(
        currentUserId = uid,
        userDisplayName = displayName,
        userEmail = email,
        firebaseConfigured = true,
      )
    }
  }
}

@Composable
private fun AuthenticatedAuraSoundApp(
  currentUserId: String,
  userDisplayName: String,
  userEmail: String,
  firebaseConfigured: Boolean,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) {
    runCatching { CredentialManager.create(context) }.getOrNull()
  }

  var notificationGranted by remember {
    mutableStateOf(
      Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
    onResult = { granted -> notificationGranted = granted },
  )
  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val viewModel: AuraSoundViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val offlineDao = AuraSoundDatabase.getInstance(app).offlineTrackDao()
        val crossfadePlayer = PlaybackEngineHolder.getOrCreatePlayer(app)

        AuraSoundViewModel(
          currentUserId = currentUserId,
          userDisplayName = userDisplayName,
          player = crossfadePlayer,
          firestoreRepo = FirestoreSyncRepository(app),
          offlineRepo = OfflineTrackRepository(app, offlineDao),
          onlineRepo = OnlineMusicRepository(),
          aiRepo = AiAudioRepository(),
        )
      }
    },
  )

  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val dspState by viewModel.dspState.collectAsStateWithLifecycle()
  val adBlockerState by viewModel.adBlockerState.collectAsStateWithLifecycle()
  val offlineOnlyMode by viewModel.offlineOnlyMode.collectAsStateWithLifecycle()
  val activeMood by viewModel.activeMood.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val onlineSearchState by viewModel.onlineSearchResults.collectAsStateWithLifecycle()
  val catalogTracks by viewModel.catalogTracks.collectAsStateWithLifecycle()
  val offlineTracks by viewModel.offlineTracks.collectAsStateWithLifecycle()
  val playlistsState by viewModel.syncedPlaylistsState.collectAsStateWithLifecycle()
  val eqPresetsState by viewModel.syncedEqPresetsState.collectAsStateWithLifecycle()
  val aiEnhanceState by viewModel.aiEnhanceState.collectAsStateWithLifecycle()
  val aiMoodState by viewModel.aiMoodState.collectAsStateWithLifecycle()
  val downloadingIds by viewModel.downloadingTrackIds.collectAsStateWithLifecycle()
  val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
  val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

  LaunchedEffect(playbackState.currentTrack?.id) {
    if (playbackState.currentTrack != null) {
      PlaybackEngineHolder.ensureServiceConnected(context)
    }
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DISCOVER
  var showNowPlayingSheet by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(bannerMessage) {
    val msg = bannerMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.dismissBanner()
    }
  }

  val destinations = remember {
    listOf(
      NavDestination(ROUTE_DISCOVER, "Discover", Icons.Rounded.Explore, "nav_discover"),
      NavDestination(ROUTE_STUDIO, "Sound DSP", Icons.Rounded.Equalizer, "nav_studio"),
      NavDestination(ROUTE_MOOD_DJ, "AI Mood DJ", Icons.Rounded.AutoAwesome, "nav_mood_dj"),
      NavDestination(ROUTE_LIBRARY, "Library", Icons.Rounded.LibraryMusic, "nav_library"),
    )
  }

  val navigateToRoute: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(ROUTE_DISCOVER) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 700.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        Column {
          if (playbackState.currentTrack != null) {
            MiniPlayerBar(
              playbackState = playbackState,
              dspState = dspState,
              onExpand = { showNowPlayingSheet = true },
              onTogglePlayPause = viewModel::togglePlayPause,
              onNext = viewModel::nextTrack,
            )
          }
          if (!useNavigationRail) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 0.dp,
              modifier = Modifier.navigationBarsPadding(),
            ) {
              destinations.forEach { dest ->
                NavigationBarItem(
                  selected = currentRoute == dest.route,
                  onClick = { navigateToRoute(dest.route) },
                  icon = { Icon(dest.icon, contentDescription = dest.label) },
                  label = { Text(dest.label) },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                  modifier = Modifier.testTag(dest.testTag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            destinations.forEach { dest ->
              NavigationRailItem(
                selected = currentRoute == dest.route,
                onClick = { navigateToRoute(dest.route) },
                icon = { Icon(dest.icon, contentDescription = dest.label) },
                label = { Text(dest.label) },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        }

        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          NavHost(
            navController = navController,
            startDestination = ROUTE_DISCOVER,
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = 840.dp),
          ) {
            composable(ROUTE_DISCOVER) {
              HomeDiscoverScreen(
                tracks = catalogTracks,
                currentTrackId = playbackState.currentTrack?.id,
                isPlaying = playbackState.isPlaying,
                offlineOnlyMode = offlineOnlyMode,
                activeMood = activeMood,
                searchQuery = searchQuery,
                onlineSearchState = onlineSearchState,
                playlistsState = playlistsState,
                dspState = dspState,
                adBlockerState = adBlockerState,
                downloadingIds = downloadingIds,
                syncStatus = syncStatus,
                onToggleOfflineOnly = viewModel::toggleOfflineOnlyMode,
                onToggleAdBlocker = viewModel::toggleAdBlocker,
                onSelectMood = viewModel::setMoodFilter,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onExecuteOnlineSearch = viewModel::loadTrendingOnlineTracks,
                onPlayTrack = viewModel::playTrackFromList,
                onPlayPlaylist = viewModel::playPlaylist,
                onToggleFavorite = viewModel::toggleFavorite,
                onDownloadOffline = viewModel::downloadTrackOffline,
                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                onOpenSoundStudio = { navigateToRoute(ROUTE_STUDIO) },
                onOpenMoodDj = { navigateToRoute(ROUTE_MOOD_DJ) },
              )
            }

            composable(ROUTE_STUDIO) {
              SoundStudioScreen(
                currentTrack = playbackState.currentTrack,
                dspState = dspState,
                builtInPresets = viewModel.builtInPresets,
                cloudPresetsState = eqPresetsState,
                aiEnhanceState = aiEnhanceState,
                onUpdateLoudnessBoost = viewModel::updateLoudnessBoost,
                onUpdateEqBand = viewModel::updateEqBand,
                onUpdateBassBoost = viewModel::updateBassBoost,
                onUpdateSpatializer = viewModel::updateSpatializer,
                onUpdateCrossfade = viewModel::updateCrossfadeSeconds,
                onApplyPreset = viewModel::applyPreset,
                onSavePresetToCloud = viewModel::saveCurrentPresetToCloud,
                onDeleteCloudPreset = viewModel::deleteCloudEqPreset,
                onEnhanceWithAi = viewModel::enhanceSoundWithAi,
              )
            }

            composable(ROUTE_MOOD_DJ) {
              AiMoodDjScreen(
                catalogTracks = catalogTracks,
                aiMoodState = aiMoodState,
                onGenerateMoodPlaylist = viewModel::generateAiMoodPlaylist,
                onSaveAndPlaySuggestion = viewModel::saveAndPlayAiSuggestion,
              )
            }

            composable(ROUTE_LIBRARY) {
              LibraryScreen(
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                syncStatus = syncStatus,
                adBlockerState = adBlockerState,
                notificationPermissionGranted = notificationGranted,
                currentTrackId = playbackState.currentTrack?.id,
                isPlaying = playbackState.isPlaying,
                downloadingIds = downloadingIds,
                offlineTracks = offlineTracks,
                allTracks = catalogTracks,
                playlistsState = playlistsState,
                onSyncNow = viewModel::syncNow,
                onSignOut = {
                  if (firebaseConfigured) {
                    signOut(credentialManager = credentialManager, scope = scope)
                  }
                },
                onToggleAdBlocker = viewModel::toggleAdBlocker,
                onAddAdBlockKeyword = viewModel::addAdBlockKeyword,
                onRemoveAdBlockKeyword = viewModel::removeAdBlockKeyword,
                onResetAdBlockerStats = viewModel::resetAdBlockerStats,
                onRequestNotificationPermission = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                },
                onImportLocalAudio = viewModel::importLocalAudio,
                onPlayTrack = viewModel::playTrackFromList,
                onToggleFavorite = viewModel::toggleFavorite,
                onDownloadOffline = viewModel::downloadTrackOffline,
                onRemoveOfflineTrack = viewModel::removeOfflineTrack,
                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                onPlayPlaylist = viewModel::playPlaylist,
                onDeletePlaylist = viewModel::deletePlaylist,
                onCreatePlaylist = { name, mood -> viewModel.createCustomPlaylist(name, mood, null) },
              )
            }
          }
        }
      }
    }
  }

  if (showNowPlayingSheet && playbackState.currentTrack != null) {
    NowPlayingSheet(
      playbackState = playbackState,
      dspState = dspState,
      downloadingIds = downloadingIds,
      onDismiss = { showNowPlayingSheet = false },
      onTogglePlayPause = viewModel::togglePlayPause,
      onSeekTo = viewModel::seekTo,
      onNext = viewModel::nextTrack,
      onPrevious = viewModel::previousTrack,
      onToggleShuffle = viewModel::toggleShuffle,
      onCycleRepeat = viewModel::cycleRepeatMode,
      onToggleFavorite = viewModel::toggleFavorite,
      onDownloadOffline = viewModel::downloadTrackOffline,
      onOpenSoundStudio = { navigateToRoute(ROUTE_STUDIO) },
      onPlayQueueItem = { track -> viewModel.playTrackFromList(track, playbackState.queue) },
    )
  }
}
