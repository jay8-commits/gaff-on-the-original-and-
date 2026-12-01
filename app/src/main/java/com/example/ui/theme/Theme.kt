package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AuraDarkColorScheme =
  darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = LuminousViolet,
    onSecondary = Color.White,
    secondaryContainer = DeepVioletContainer,
    onSecondaryContainer = Color(0xFFE7DAFF),
    tertiary = WarmAmber,
    onTertiary = ObsidianVoid,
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
    onError = ObsidianVoid,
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
