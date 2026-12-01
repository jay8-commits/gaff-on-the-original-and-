package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Search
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
import com.example.ui.components.AuraCoverArtwork
import com.example.ui.components.CleanTrackRow
import com.example.ui.components.TrackActionsBottomSheet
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
  var trackForMenuSheet by remember { mutableStateOf<Track?>(null) }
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
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // Minimal Luxury Header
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
            Text(
              text = if (offlineOnlyMode) "Offline Listening" else "Full-Length Hi-Fi • Ad-Free",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Surface(
            color = if (offlineOnlyMode) {
              MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
            } else {
              MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(24.dp))
              .clickable(onClick = onToggleOfflineOnly)
              .testTag("offline_mode_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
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
                text = if (offlineOnlyMode) "Offline" else "Online",
                style = MaterialTheme.typography.labelLarge,
                color = if (offlineOnlyMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      // Clean Search Pill (auto-searches online as user types)
      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text("Search full songs, artists, or genres...") },
          leadingIcon = {
            Icon(
              Icons.Rounded.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          trailingIcon = {
            if (searchQuery.isNotBlank()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = {
            if (!offlineOnlyMode) onExecuteOnlineSearch(searchQuery)
          }),
          shape = RoundedCornerShape(28.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            unfocusedBorderColor = Color.Transparent,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("discover_search_input"),
        )
      }

      // Sleek Compact Sound Studio Card (single clean tap target)
      item {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenSoundStudio)
            .testTag("hero_open_studio"),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_hero_studio),
            contentDescription = "Sound DSP Studio",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.horizontalGradient(
                  colors = listOf(Color(0xE60A0B0F), Color(0x990A0B0F))
                )
              )
              .padding(horizontal = 18.dp, vertical = 14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxSize(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(
                    imageVector = Icons.Rounded.Equalizer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = dspState.eqPresetName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                  )
                }
                Text(
                  text = "Boost +%.1f dB • ${dspState.crossfadeSeconds}s Crossfade".format(dspState.loudnessBoostMb / 100f),
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color(0xFFD0D6E2),
                )
              }
              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open Sound Studio",
                tint = Color.White,
              )
            }
          }
        }
      }

      // Dynamic Playlists Carousel (clean album tiles)
      if (playlists.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Made For You",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
              TextButton(
                onClick = onOpenMoodDj,
                modifier = Modifier.testTag("hero_open_mood_dj"),
              ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("AI Mix")
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              items(playlists, key = { it.id }) { pl ->
                Column(
                  modifier = Modifier
                    .width(136.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onPlayPlaylist(pl) },
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  AuraCoverArtwork(
                    artworkUrl = "",
                    coverKey = pl.coverKey,
                    contentDescription = pl.name,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(136.dp),
                    cornerRadius = 14.dp,
                  )
                  Text(
                    text = pl.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${pl.trackIds.size} songs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }

      // Clean Mood Pills
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(moods) { mood ->
            val selected = mood == activeMood
            FilterChip(
              selected = selected,
              onClick = { onSelectMood(mood) },
              label = { Text(mood) },
              border = null,
              shape = RoundedCornerShape(20.dp),
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
            )
          }
        }
      }

      if (onlineSearchState is UiState.Loading && !offlineOnlyMode) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Loading full-length songs...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }

      // Songs Section Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (offlineOnlyMode) "Offline Vault (${filteredTracks.size})" else "All Songs (${filteredTracks.size})",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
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
              Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
              Text("No matching songs", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (offlineOnlyMode) "Import audio from your phone or download tracks online." else "Try clearing your filter or searching another song.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(filteredTracks, key = { it.id }) { track ->
          CleanTrackRow(
            track = track,
            isActive = track.id == currentTrackId,
            isPlaying = isPlaying,
            isDownloading = track.id in downloadingIds,
            onClick = { onPlayTrack(track, filteredTracks) },
            onOpenMenu = { trackForMenuSheet = track },
            modifier = Modifier.testTag("track_card_${track.id}"),
          )
        }
      }
    }
  }

  trackForMenuSheet?.let { selected ->
    TrackActionsBottomSheet(
      track = selected,
      hasPlaylists = playlists.isNotEmpty(),
      onDismiss = { trackForMenuSheet = null },
      onToggleFavorite = { onToggleFavorite(selected) },
      onDownloadOffline = { onDownloadOffline(selected) },
      onAddToPlaylist = { trackForPlaylistDialog = selected },
    )
  }

  trackForPlaylistDialog?.let { selectedTrack ->
    AlertDialog(
      onDismissRequest = { trackForPlaylistDialog = null },
      title = { Text("Add to Playlist") },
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
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(playlist.name, style = MaterialTheme.typography.titleMedium)
                Text("${playlist.trackIds.size} songs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
