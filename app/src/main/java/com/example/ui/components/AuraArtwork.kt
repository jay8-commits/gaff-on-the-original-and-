package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R

@DrawableRes
fun drawableForCoverKey(coverKey: String): Int {
  return when (coverKey.lowercase()) {
    "midnight" -> R.drawable.img_cover_midnight
    "euphoria" -> R.drawable.img_cover_euphoria
    "chill" -> R.drawable.img_cover_chill
    else -> R.drawable.img_hero_studio
  }
}

@Composable
fun AuraCoverArtwork(
  artworkUrl: String,
  coverKey: String,
  contentDescription: String,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 14.dp,
) {
  val fallbackRes = drawableForCoverKey(coverKey)
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(cornerRadius))
      .background(MaterialTheme.colorScheme.surfaceContainerHigh),
  ) {
    if (artworkUrl.isNotBlank()) {
      SubcomposeAsyncImage(
        model = artworkUrl,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
        error = {
          Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        },
        loading = {
          Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        },
      )
    } else {
      Image(
        painter = painterResource(id = fallbackRes),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@Composable
fun AnimatedSpectrumBars(
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
  barCount: Int = 5,
  maxHeight: Dp = 22.dp,
) {
  val transition = rememberInfiniteTransition(label = "spectrum")
  val phases = List(barCount) { idx ->
    val anim by transition.animateFloat(
      initialValue = 0.25f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 360 + (idx * 95), easing = LinearEasing),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "bar_$idx",
    )
    if (isPlaying) anim else 0.22f
  }

  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    phases.forEach { frac ->
      Box(
        modifier = Modifier
          .width(3.5.dp)
          .height(maxHeight * frac)
          .clip(RoundedCornerShape(2.dp))
          .background(
            Brush.verticalGradient(
              colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.secondary,
              )
            )
          )
      )
    }
  }
}

fun formatDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return "%d:%02d".format(mins, secs)
}
