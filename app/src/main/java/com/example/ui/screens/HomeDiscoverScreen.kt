package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioDspState
import com.example.model.SyncedDynamicPlaylist
import com.example.model.Track
import com.example.model.UiState
import com.example.network.AdBlockerState
import com.example.ui.components.AnimatedSpectrumBars
import com.example.ui.components.AuraCoverArtwork
import com.example.ui.components.formatDurationMs
import com.example.ui.viewmodel.SyncStatusUi

@Composable
fun HomeDiscoverScreen(
  tracks: List<Track>,
  currentTrackId: String?,
  isPlaying: Boolean,
  offlineOnlyMode: Boolean,
  activeMood: String,
  searchQuery: String,
  onlineSearchState: UiState<List<Track>>,
  playlistsState: UiState<List<SyncedDynamicPlaylist>>,
  dspState: AudioDspState,
  adBlockerState: AdBlockerState,
  downloadingIds: Set<String>,
  syncStatus: SyncStatusUi,
  onToggleOfflineOnly: () -> Unit,
  onToggleAdBlocker: () -> Unit,
  onSelectMood: (String) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onExecuteOnlineSearch: (String) -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onPlayPlaylist: (SyncedDynamicPlaylist) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onDownloadOffline: (Track) -> Unit,
  onAddTrackToPlaylist: (SyncedDynamicPlaylist, Track) -> Unit,
  onOpenSoundStudio: () -> Unit,
  onOpenMoodDj: () -> Unit,
) {
  val moods = listOf("All", "Energized", "Midnight Chill", "Focus Flow", "Workout Beast", "Sunset Acoustic")
  var trackForPlaylistDialog by remember { mutableStateOf<Track?>(null) }

  val filteredTracks = remember(tracks, activeMood, searchQuery) {
    tracks.filter { track ->
      val moodMatch = activeMood == "All" || track.moodTag.equals(activeMood, ignoreCase = true)
      val q = searchQuery.trim()
      val queryMatch = q.isBlank() ||
        track.title.contains(q, ignoreCase = true) ||
        track.artist.contains(q, ignoreCase = true) ||
        track.genre.contains(q, ignoreCase = true)
      moodMatch && queryMatch
    }
  }

  val playlists = (playlistsState as? UiState.Success)?.data ?: emptyList()

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "AuraSound",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CloudDone,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (syncStatus.isSyncing) "Syncing..." else syncStatus.lastSyncLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Surface(
          color = if (offlineOnlyMode) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onToggleOfflineOnly)
            .testTag("offline_mode_toggle"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = if (offlineOnlyMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
              contentDescription = null,
              tint = if (offlineOnlyMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = if (offlineOnlyMode) "Offline Only" else "Online + Offline",
              style = MaterialTheme.typography.labelMedium,
              color = if (offlineOnlyMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    // AuraShield Ad Blocker & Background Audio Status Strip
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = if (adBlockerState.enabled) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggleAdBlocker)
            .testTag("discover_ad_blocker_chip"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = "AuraShield Ad Blocker",
              tint = if (adBlockerState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = if (adBlockerState.enabled) {
                if (adBlockerState.blockedCount > 0) "Ad Blocker ON (${adBlockerState.blockedCount})" else "Ad-Free Shield ON"
              } else {
                "Ad Blocker OFF"
              },
              style = MaterialTheme.typography.labelMedium,
              color = if (adBlockerState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(14.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "Background Play Ready",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Search Bar
    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text("Search songs, artists, or browse online...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (searchQuery.isNotBlank()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
            if (!offlineOnlyMode) {
              TextButton(
                onClick = { onExecuteOnlineSearch(searchQuery) },
                modifier = Modifier.testTag("search_online_button"),
              ) {
                Text("Online")
              }
            }
          }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
          if (!offlineOnlyMode) onExecuteOnlineSearch(searchQuery)
        }),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
          focusedBorderColor = MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("discover_search_input"),
      )
    }

    // Hero Studio & AI Quick Hub
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(148.dp)
          .clip(RoundedCornerShape(22.dp))
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_hero_studio),
          contentDescription = "Sound DSP & AI Studio",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.horizontalGradient(
                colors = listOf(Color(0xE6090B12), Color(0x88090B12))
              )
            )
            .padding(16.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(
                text = "DSP: ${dspState.eqPresetName}",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
              )
              Text(
                text = "Volume Boost +%.1f dB • Crossfade ${dspState.crossfadeSeconds}s".format(dspState.loudnessBoostMb / 100f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(onClick = onOpenSoundStudio)
                  .testTag("hero_open_studio"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                  Text("EQ & Boost", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                }
              }
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(onClick = onOpenMoodDj)
                  .testTag("hero_open_mood_dj"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                  Text("AI Mood DJ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
              }
            }
          }
        }
      }
    }

    // Dynamic Playlists Carousel
    if (playlists.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Dynamic Cloud Playlists",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(playlists, key = { it.id }) { pl ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                  .width(156.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .clickable { onPlayPlaylist(pl) },
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  AuraCoverArtwork(
                    artworkUrl = "",
                    coverKey = pl.coverKey,
                    contentDescription = pl.name,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(110.dp),
                    cornerRadius = 12.dp,
                  )
                  Text(
                    text = pl.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${pl.trackIds.size} tracks • ${pl.mood}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Mood Filter Chips
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(moods) { mood ->
          val selected = mood == activeMood
          FilterChip(
            selected = selected,
            onClick = { onSelectMood(mood) },
            label = { Text(mood) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.primary,
            ),
          )
        }
      }
    }

    // Online loading state
    if (onlineSearchState is UiState.Loading && !offlineOnlyMode) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Discovering online tracks...", style = MaterialTheme.typography.bodyMedium)
        }
      }
    }

    // Tracks Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (offlineOnlyMode) "Offline Vault (${filteredTracks.size})" else "For You & Online Discovery (${filteredTracks.size})",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (dspState.loudnessBoostMb > 0) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
            Text(
              text = "+%.1fdB".format(dspState.loudnessBoostMb / 100f),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }
      }
    }

    if (filteredTracks.isEmpty()) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
            Text("No matching tracks", style = MaterialTheme.typography.titleMedium)
            Text(
              text = if (offlineOnlyMode) "Download songs online or import audio from your device in Library." else "Try searching another artist or clearing your mood filter.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filteredTracks, key = { it.id }) { track ->
        val isActive = track.id == currentTrackId
        val isDownloading = track.id in downloadingIds
        Surface(
          color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onPlayTrack(track, filteredTracks) }
            .testTag("track_card_${track.id}"),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AuraCoverArtwork(
              artworkUrl = track.artworkUrl,
              coverKey = track.coverKey,
              contentDescription = track.title,
              modifier = Modifier.size(56.dp),
              cornerRadius = 12.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = track.title,
                  style = MaterialTheme.typography.titleMedium,
                  color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (isActive) {
                  AnimatedSpectrumBars(isPlaying = isPlaying, barCount = 3, maxHeight = 14.dp)
                }
              }
              Text(
                text = "${track.artist} • ${track.genre}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = formatDurationMs(track.durationMs),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (track.downloadedOffline) {
                  Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                    Text(
                      text = "OFFLINE",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                  }
                } else if (!track.isFullTrack) {
                  Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(6.dp)) {
                    Text(
                      text = "PREVIEW",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                  }
                }
              }
            }

            if (!track.downloadedOffline && track.streamUrl.isNotBlank()) {
              IconButton(
                onClick = { onDownloadOffline(track) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                if (isDownloading) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                  Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Save offline",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            } else if (track.downloadedOffline) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Offline ready",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp).size(20.dp),
              )
            }

            IconButton(
              onClick = { onToggleFavorite(track) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = if (track.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (track.favorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            if (playlists.isNotEmpty()) {
              IconButton(
                onClick = { trackForPlaylistDialog = track },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlaylistAdd,
                  contentDescription = "Add to playlist",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }

  trackForPlaylistDialog?.let { selectedTrack ->
    AlertDialog(
      onDismissRequest = { trackForPlaylistDialog = null },
      title = { Text("Add '${selectedTrack.title}' to playlist") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          playlists.forEach { playlist ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onAddTrackToPlaylist(playlist, selectedTrack)
                  trackForPlaylistDialog = null
                },
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(playlist.name, style = MaterialTheme.typography.titleMedium)
                Text("${playlist.trackIds.size} songs", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { trackForPlaylistDialog = null }) {
          Text("Cancel")
        }
      },
    )
  }
}
