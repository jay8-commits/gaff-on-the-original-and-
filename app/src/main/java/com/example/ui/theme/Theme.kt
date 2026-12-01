package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AuraDarkColorScheme =
  darkColorScheme(
    primary = AuraEmerald,
    onPrimary = Color(0xFF06150B),
    primaryContainer = DeepEmeraldContainer,
    onPrimaryContainer = AuraEmerald,
    secondary = LuminousViolet,
    onSecondary = Color(0xFF130B29),
    secondaryContainer = DeepVioletContainer,
    onSecondaryContainer = Color(0xFFEAE3FF),
    tertiary = WarmAmber,
    onTertiary = Color(0xFF1E1302),
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceBright,
    outline = OutlineSubtle,
    error = CoralAlert,
    onError = Color(0xFF1E0409),
  )

@Composable
fun AuraSoundTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = AuraDarkColorScheme,
    typography = AuraTypography,
    content = content,
  )
}
