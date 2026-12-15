package com.drivebeat.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DriveBeatScheme = darkColorScheme(
    primary = DbColors.Lime,
    onPrimary = DbColors.OnLime,
    primaryContainer = DbColors.LimeContainer,
    onPrimaryContainer = DbColors.OnLimeContainer,
    secondary = DbColors.Cyan,
    onSecondary = DbColors.OnCyan,
    secondaryContainer = DbColors.CyanContainer,
    onSecondaryContainer = DbColors.OnCyanContainer,
    tertiary = DbColors.TextSecondary,
    background = DbColors.Background,
    onBackground = DbColors.TextPrimary,
    surface = DbColors.Surface,
    onSurface = DbColors.TextPrimary,
    surfaceVariant = DbColors.SurfaceHigh,
    onSurfaceVariant = DbColors.TextSecondary,
    surfaceContainerLowest = DbColors.Background,
    surfaceContainerLow = DbColors.SurfaceLow,
    surfaceContainer = DbColors.Surface,
    surfaceContainerHigh = DbColors.SurfaceHigh,
    surfaceContainerHighest = DbColors.SurfaceHighest,
    outline = DbColors.Outline,
    outlineVariant = DbColors.OutlineVariant,
    error = DbColors.Error,
    onError = DbColors.OnError,
)

/** DriveBeat is dark-only (automotive). No dynamic colour. */
@Composable
fun DriveBeatTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DriveBeatScheme,
        typography = Typography,
        content = content,
    )
}
