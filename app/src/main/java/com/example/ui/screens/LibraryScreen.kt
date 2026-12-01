package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SyncedDynamicPlaylist
import com.example.model.Track
import com.example.model.UiState
import com.example.network.AdBlockerState
import com.example.ui.components.AuraCoverArtwork
import com.example.ui.components.CleanTrackRow
import com.example.ui.components.TrackActionsBottomSheet
import com.example.ui.viewmodel.SyncStatusUi

private enum class LibraryFilter(val label: String) {
  ALL("All"),
  PLAYLISTS("Playlists"),
  OFFLINE("Offline"),
  LIKED("Liked"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
  userDisplayName: String,
  userEmail: String,
  syncStatus: SyncStatusUi,
  adBlockerState: AdBlockerState,
  notificationPermissionGranted: Boolean,
  currentTrackId: String?,
  isPlaying: Boolean,
  downloadingIds: Set<String>,
  offlineTracks: List<Track>,
  allTracks: List<Track>,
  playlistsState: UiState<List<SyncedDynamicPlaylist>>,
  onSyncNow: () -> Unit,
  onSignOut: () -> Unit,
  onToggleAdBlocker: () -> Unit,
  onAddAdBlockKeyword: (String) -> Unit,
  onRemoveAdBlockKeyword: (String) -> Unit,
  onResetAdBlockerStats: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onImportLocalAudio: (Uri) -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onDownloadOffline: (Track) -> Unit,
  onRemoveOfflineTrack: (String) -> Unit,
  onAddTrackToPlaylist: (SyncedDynamicPlaylist, Track) -> Unit,
  onPlayPlaylist: (SyncedDynamicPlaylist) -> Unit,
  onDeletePlaylist: (String) -> Unit,
  onCreatePlaylist: (String, String) -> Unit,
) {
  val audioPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
    onResult = { uri ->
      if (uri != null) {
        onImportLocalAudio(uri)
      }
    },
  )

  var selectedFilter by remember { mutableStateOf(LibraryFilter.ALL) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  var showSettingsSheet by remember { mutableStateOf(false) }
  var trackForMenuSheet by remember { mutableStateOf<Track?>(null) }
  var trackForPlaylistDialog by remember { mutableStateOf<Track?>(null) }
  var playlistForMenuSheet by remember { mutableStateOf<SyncedDynamicPlaylist?>(null) }

  val playlists = (playlistsState as? UiState.Success)?.data ?: emptyList()
  val favoriteTracks = remember(allTracks) { allTracks.filter { it.favorite } }
  val displayName = userDisplayName.ifBlank { "AuraSound Listener" }
  val initialLetter = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            Color(0xFF141824),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background,
          )
        )
      )
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Clean Spotify-style Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(
                    listOf(
                      MaterialTheme.colorScheme.primary,
                      MaterialTheme.colorScheme.secondary,
                    )
                  )
                ),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = initialLetter,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }

            Column {
              Text(
                text = "Your Library",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = buildString {
                  append(playlists.size)
                  append(" playlists • ")
                  append(offlineTracks.size)
                  append(" offline")
                  if (adBlockerState.enabled) {
                    append(" • Shield On")
                  }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { showCreatePlaylistDialog = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("create_playlist_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Create playlist",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }
            IconButton(
              onClick = { showSettingsSheet = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("library_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Audio Shield & Sync Settings",
                tint = if (adBlockerState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
              )
            }
          }
        }
      }

      // Clean Borderless Filter Chips
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(LibraryFilter.entries) { filter ->
            val selected = filter == selectedFilter
            FilterChip(
              selected = selected,
              onClick = { selectedFilter = filter },
              label = { Text(filter.label) },
              shape = RoundedCornerShape(20.dp),
              border = null,
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
            )
          }
        }
      }

      // Clean Local Audio Import Row
      if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.OFFLINE) {
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .clickable { audioPickerLauncher.launch(arrayOf("audio/*")) }
              .testTag("import_local_audio_button"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.FolderOpen,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Import Local Audio",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Add MP3, FLAC, M4A or WAV from device",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Playlists Section
      if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.PLAYLISTS) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Playlists",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "${playlists.size}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (playlists.isEmpty()) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No playlists yet. Tap + above to create one or generate a custom mix in AI Mood DJ.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(playlists, key = { "pl_${it.id}" }) { pl ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onPlayPlaylist(pl) }
                .padding(horizontal = 6.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              AuraCoverArtwork(
                artworkUrl = "",
                coverKey = pl.coverKey,
                contentDescription = pl.name,
                modifier = Modifier.size(56.dp),
                cornerRadius = 12.dp,
              )
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = pl.name,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${pl.trackIds.size} tracks • ${pl.mood}${if (pl.aiGenerated) " • AI Mix" else ""}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = { playlistForMenuSheet = pl },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = Icons.Rounded.MoreVert,
                  contentDescription = "Playlist options",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Offline Downloads Section
      if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.OFFLINE) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Offline Vault",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "${offlineTracks.size} tracks",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (offlineTracks.isEmpty()) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AudioFile,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "No offline tracks yet. Import local files above or download any song from Discover.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(offlineTracks, key = { "offline_${it.id}" }) { track ->
            CleanTrackRow(
              track = track,
              isActive = track.id == currentTrackId,
              isPlaying = isPlaying,
              isDownloading = track.id in downloadingIds,
              onClick = { onPlayTrack(track, offlineTracks) },
              onOpenMenu = { trackForMenuSheet = track },
            )
          }
        }
      }

      // Liked Songs Section
      if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.LIKED) {
        if (favoriteTracks.isNotEmpty() || selectedFilter == LibraryFilter.LIKED) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Liked Songs",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "${favoriteTracks.size} tracks",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (favoriteTracks.isEmpty() && selectedFilter == LibraryFilter.LIKED) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "Tap the menu on any song and choose Add to Liked Songs to save your favorites here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else if (favoriteTracks.isNotEmpty()) {
          items(favoriteTracks, key = { "fav_${it.id}" }) { track ->
            CleanTrackRow(
              track = track,
              isActive = track.id == currentTrackId,
              isPlaying = isPlaying,
              isDownloading = track.id in downloadingIds,
              onClick = { onPlayTrack(track, favoriteTracks) },
              onOpenMenu = { trackForMenuSheet = track },
            )
          }
        }
      }
    }
  }

  // Track Menu Sheet
  val menuTrack = trackForMenuSheet
  if (menuTrack != null) {
    val activeQueue = when {
      menuTrack in offlineTracks && selectedFilter == LibraryFilter.OFFLINE -> offlineTracks
      menuTrack in favoriteTracks && selectedFilter == LibraryFilter.LIKED -> favoriteTracks
      else -> allTracks
    }
    TrackActionsBottomSheet(
      track = menuTrack,
      hasPlaylists = playlists.isNotEmpty(),
      onDismiss = { trackForMenuSheet = null },
      onToggleFavorite = { onToggleFavorite(menuTrack) },
      onDownloadOffline = { onDownloadOffline(menuTrack) },
      onRemoveOffline = if (menuTrack.downloadedOffline) {
        { onRemoveOfflineTrack(menuTrack.id) }
      } else {
        null
      },
      onAddToPlaylist = {
        if (activeQueue.isNotEmpty()) {
          trackForPlaylistDialog = menuTrack
        }
      },
    )
  }

  // Playlist Options Sheet
  val selectedPlaylist = playlistForMenuSheet
  if (selectedPlaylist != null) {
    ModalBottomSheet(
      onDismissRequest = { playlistForMenuSheet = null },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(bottom = 10.dp),
        ) {
          AuraCoverArtwork(
            artworkUrl = "",
            coverKey = selectedPlaylist.coverKey,
            contentDescription = selectedPlaylist.name,
            modifier = Modifier.size(48.dp),
            cornerRadius = 10.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(selectedPlaylist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              text = "${selectedPlaylist.trackIds.size} tracks • ${selectedPlaylist.mood}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
              onPlayPlaylist(selectedPlaylist)
              playlistForMenuSheet = null
            }
            .padding(horizontal = 8.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("Play Playlist", style = MaterialTheme.typography.titleMedium)
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
              onDeletePlaylist(selectedPlaylist.id)
              playlistForMenuSheet = null
            }
            .padding(horizontal = 8.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
          Text("Delete Playlist", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        }
      }
    }
  }

  // Add Track to Playlist Dialog
  val playlistTargetTrack = trackForPlaylistDialog
  if (playlistTargetTrack != null) {
    AlertDialog(
      onDismissRequest = { trackForPlaylistDialog = null },
      title = { Text("Add to Playlist") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          playlists.forEach { pl ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onAddTrackToPlaylist(pl, playlistTargetTrack)
                  trackForPlaylistDialog = null
                },
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(pl.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${pl.trackIds.size} tracks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { trackForPlaylistDialog = null }) {
          Text("Close")
        }
      },
    )
  }

  // Create Playlist Dialog
  if (showCreatePlaylistDialog) {
    var name by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showCreatePlaylistDialog = false },
      title = { Text("Create Playlist") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Playlist Name") },
            singleLine = true,
          )
          OutlinedTextField(
            value = mood,
            onValueChange = { mood = it },
            label = { Text("Mood Tag") },
            singleLine = true,
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onCreatePlaylist(name, mood)
            showCreatePlaylistDialog = false
          },
        ) {
          Text("Create")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreatePlaylistDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  // Settings & AuraShield Sheet
  if (showSettingsSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keywordInput by remember { mutableStateOf("") }
    ModalBottomSheet(
      onDismissRequest = { showSettingsSheet = false },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = "Audio Shield & Account",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )

        // Account & Cross-Device Sync
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                  Text(displayName, style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = userEmail.ifBlank { "Cross-device sync ready" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              Text(
                text = if (syncStatus.isSyncing) "Syncing..." else "Synced",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = onSyncNow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("sync_now_button"),
              ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sync Now")
              }
              OutlinedButton(
                onClick = {
                  showSettingsSheet = false
                  onSignOut()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("sign_out_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sign Out")
              }
            }
          }
        }

        // AuraShield Ad & Tracker Blocker
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Shield,
                  contentDescription = null,
                  tint = if (adBlockerState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column {
                  Text("AuraShield Ad Blocker", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = if (adBlockerState.enabled) {
                      "${adBlockerState.protectedDomainsCount} ad/tracker domains blocked"
                    } else {
                      "Ad shield paused"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(
                checked = adBlockerState.enabled,
                onCheckedChange = { onToggleAdBlocker() },
                modifier = Modifier.testTag("ad_blocker_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Blocked requests: ${adBlockerState.blockedCount}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              if (adBlockerState.blockedCount > 0) {
                TextButton(onClick = onResetAdBlockerStats) {
                  Text("Reset")
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = keywordInput,
                onValueChange = { keywordInput = it },
                label = { Text("Block domain or keyword") },
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("ad_blocker_keyword_input"),
              )
              Button(
                onClick = {
                  if (keywordInput.isNotBlank()) {
                    onAddAdBlockKeyword(keywordInput)
                    keywordInput = ""
                  }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("ad_blocker_add_keyword"),
              ) {
                Text("Block")
              }
            }

            if (adBlockerState.customKeywords.isNotEmpty()) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                adBlockerState.customKeywords.forEach { kw ->
                  InputChip(
                    selected = true,
                    onClick = { onRemoveAdBlockKeyword(kw) },
                    label = { Text(kw) },
                    trailingIcon = {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove $kw",
                        modifier = Modifier.size(16.dp),
                      )
                    },
                  )
                }
              }
            }
          }
        }

        // Background Playback & Lock-screen Controls
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Background & Lock-Screen Playback",
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Text(
              text = "Music keeps playing outside the app and stays ready in your notification shade even when paused.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!notificationPermissionGranted) {
              OutlinedButton(
                onClick = onRequestNotificationPermission,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("enable_media_notifications_button"),
              ) {
                Text("Enable Media Notification")
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}
