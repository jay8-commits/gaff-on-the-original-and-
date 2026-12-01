package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Track

@Composable
fun CleanTrackRow(
  track: Track,
  isActive: Boolean,
  isPlaying: Boolean,
  isDownloading: Boolean,
  onClick: () -> Unit,
  onOpenMenu: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(
        if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else Color.Transparent
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(modifier = Modifier.size(52.dp)) {
      AuraCoverArtwork(
        artworkUrl = track.artworkUrl,
        coverKey = track.coverKey,
        contentDescription = track.title,
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 10.dp,
      )
      if (isActive) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x99000000)),
          contentAlignment = Alignment.Center,
        ) {
          AnimatedSpectrumBars(isPlaying = isPlaying, barCount = 3, maxHeight = 16.dp)
        }
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = track.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (track.downloadedOffline) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = "Saved offline",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp),
          )
        }
        Text(
          text = "${track.artist} • ${formatDurationMs(track.durationMs)}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (isDownloading) {
      CircularProgressIndicator(
        modifier = Modifier
          .padding(horizontal = 12.dp)
          .size(18.dp),
        strokeWidth = 2.dp,
      )
    } else {
      IconButton(
        onClick = onOpenMenu,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("track_more_${track.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.MoreVert,
          contentDescription = "More options",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsBottomSheet(
  track: Track,
  hasPlaylists: Boolean,
  onDismiss: () -> Unit,
  onToggleFavorite: () -> Unit,
  onDownloadOffline: () -> Unit,
  onRemoveOffline: (() -> Unit)? = null,
  onAddToPlaylist: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AuraCoverArtwork(
          artworkUrl = track.artworkUrl,
          coverKey = track.coverKey,
          contentDescription = track.title,
          modifier = Modifier.size(52.dp),
          cornerRadius = 10.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${track.artist} • ${track.genre}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

      SheetMenuActionRow(
        icon = if (track.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        iconTint = if (track.favorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        label = if (track.favorite) "Remove from Liked Songs" else "Add to Liked Songs",
        onClick = {
          onToggleFavorite()
          onDismiss()
        },
      )

      if (track.downloadedOffline && onRemoveOffline != null) {
        SheetMenuActionRow(
          icon = Icons.Rounded.DeleteOutline,
          iconTint = MaterialTheme.colorScheme.onSurface,
          label = "Remove Offline Download",
          onClick = {
            onRemoveOffline()
            onDismiss()
          },
        )
      } else if (!track.downloadedOffline && track.streamUrl.isNotBlank()) {
        SheetMenuActionRow(
          icon = Icons.Rounded.Download,
          iconTint = MaterialTheme.colorScheme.primary,
          label = "Download for Offline Listening",
          onClick = {
            onDownloadOffline()
            onDismiss()
          },
        )
      }

      if (hasPlaylists) {
        SheetMenuActionRow(
          icon = Icons.Rounded.PlaylistAdd,
          iconTint = MaterialTheme.colorScheme.onSurface,
          label = "Add to Playlist",
          onClick = {
            onDismiss()
            onAddToPlaylist()
          },
        )
      }
    }
  }
}

@Composable
private fun SheetMenuActionRow(
  icon: ImageVector,
  iconTint: Color,
  label: String,
  onClick: () -> Unit,
) {
  Surface(
    color = Color.Transparent,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
