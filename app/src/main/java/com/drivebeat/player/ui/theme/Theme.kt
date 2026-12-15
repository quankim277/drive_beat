package com.drivebeat.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NightCabinScheme = darkColorScheme(
    primary = DbColors.Accent,
    onPrimary = DbColors.OnAccent,
    primaryContainer = DbColors.AccentContainer,
    onPrimaryContainer = DbColors.OnAccentContainer,
    secondary = DbColors.TextSecondary,
    onSecondary = DbColors.Background,
    secondaryContainer = DbColors.SurfaceHigher,
    onSecondaryContainer = DbColors.TextPrimary,
    tertiary = DbColors.Offline,
    background = DbColors.Background,
    onBackground = DbColors.TextPrimary,
    surface = DbColors.Surface,
    onSurface = DbColors.TextPrimary,
    surfaceVariant = DbColors.SurfaceHigh,
    onSurfaceVariant = DbColors.TextSecondary,
    surfaceContainerLowest = DbColors.Background,
    surfaceContainerLow = DbColors.Surface,
    surfaceContainer = DbColors.Surface,
    surfaceContainerHigh = DbColors.SurfaceHigh,
    surfaceContainerHighest = DbColors.SurfaceHigher,
    outline = DbColors.Outline,
    outlineVariant = DbColors.Outline,
    error = DbColors.Error,
    onError = DbColors.Background,
)

/** DriveBeat is dark-only (automotive). No dynamic colour. */
@Composable
fun DriveBeatTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NightCabinScheme,
        typography = Typography,
        content = content,
    )
}
