package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SyncedDynamicPlaylist
import com.example.model.Track
import com.example.model.UiState
import com.example.network.AdBlockerState
import com.example.ui.components.AuraCoverArtwork
import com.example.ui.components.formatDurationMs
import com.example.ui.viewmodel.SyncStatusUi

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
  userDisplayName: String,
  userEmail: String,
  syncStatus: SyncStatusUi,
  adBlockerState: AdBlockerState,
  notificationPermissionGranted: Boolean,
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
  onRemoveOfflineTrack: (String) -> Unit,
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

  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  val playlists = (playlistsState as? UiState.Success)?.data ?: emptyList()
  val favoriteTracks = remember(allTracks) { allTracks.filter { it.favorite } }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Text(
        text = "Library & Cloud Sync",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    // Cross-Device Sync Account Card
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column {
                Text(
                  text = userDisplayName.ifBlank { "AuraSound Listener" },
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = userEmail.ifBlank { "Cross-device sync enabled" },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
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
              Text("Sync Devices")
            }
            OutlinedButton(
              onClick = onSignOut,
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
    }

    // AuraShield Ad & Tracker Blocker + Background Persistence Card
    item {
      var keywordInput by remember { mutableStateOf("") }
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(
            1.dp,
            if (adBlockerState.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
            RoundedCornerShape(20.dp),
          ),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    "Zero ads • ${adBlockerState.protectedDomainsCount} ad/tracker domains + audio ads blocked"
                  } else {
                    "Shield paused"
                  },
                  style = MaterialTheme.typography.bodyMedium,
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
                Text("Reset Stats")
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

          if (adBlockerState.recentBlockedHosts.isNotEmpty()) {
            Text(
              text = "Recently blocked: ${adBlockerState.recentBlockedHosts.take(4).joinToString(", ")}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          // Background Playback & Lock-screen Controls status
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                  text = "Spotify-Style Background Playback",
                  style = MaterialTheme.typography.titleSmall,
                )
              }
              Text(
                text = "Playback continues when you leave the app or lock the screen, and stays ready on your notification controls even when paused.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (!notificationPermissionGranted) {
                OutlinedButton(
                  onClick = onRequestNotificationPermission,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.testTag("enable_media_notifications_button"),
                ) {
                  Text("Enable Lock-Screen Media Notification")
                }
              }
            }
          }
        }
      }
    }

    // Offline Vault & Local Device Audio Import
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("Offline Vault (${offlineTracks.size})", style = MaterialTheme.typography.titleLarge)
              Text(
                text = "Downloaded songs & imported MP3/FLAC/M4A files",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Button(
            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("import_local_audio_button"),
          ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Import Audio File from Device")
          }

          if (offlineTracks.isEmpty()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(vertical = 6.dp),
            ) {
              Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                text = "No offline files yet. Tap Import above or download any online track.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            offlineTracks.forEach { track ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onPlayTrack(track, offlineTracks) }
                  .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                AuraCoverArtwork(
                  artworkUrl = track.artworkUrl,
                  coverKey = track.coverKey,
                  contentDescription = track.title,
                  modifier = Modifier.size(46.dp),
                  cornerRadius = 10.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("${track.artist} • ${formatDurationMs(track.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                IconButton(
                  onClick = { onRemoveOfflineTrack(track.id) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove offline file", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }
      }
    }

    // Dynamic & Cloud Playlists
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Synced Playlists (${playlists.size})", style = MaterialTheme.typography.titleLarge)
        TextButton(
          onClick = { showCreatePlaylistDialog = true },
          modifier = Modifier.testTag("create_playlist_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("New Playlist")
        }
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
            text = "Create a custom playlist or let AI Mood DJ generate a dynamic mix synced to all your devices.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(playlists, key = { it.id }) { pl ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onPlayPlaylist(pl) },
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AuraCoverArtwork(
              artworkUrl = "",
              coverKey = pl.coverKey,
              contentDescription = pl.name,
              modifier = Modifier.size(52.dp),
              cornerRadius = 12.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(pl.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(
                text = "${pl.trackIds.size} tracks • ${pl.mood}${if (pl.aiGenerated) " • AI Mix" else ""}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
            IconButton(onClick = { onPlayPlaylist(pl) }, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = "Play playlist", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { onDeletePlaylist(pl.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }

    // Liked Tracks Section
    if (favoriteTracks.isNotEmpty()) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.error)
          Text("Liked Tracks (${favoriteTracks.size})", style = MaterialTheme.typography.titleLarge)
        }
      }
      items(favoriteTracks, key = { "fav_${it.id}" }) { track ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onPlayTrack(track, favoriteTracks) },
        ) {
          Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AuraCoverArtwork(
              artworkUrl = track.artworkUrl,
              coverKey = track.coverKey,
              contentDescription = track.title,
              modifier = Modifier.size(46.dp),
              cornerRadius = 10.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }

  if (showCreatePlaylistDialog) {
    var name by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showCreatePlaylistDialog = false },
      title = { Text("Create Synced Playlist") },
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
}
