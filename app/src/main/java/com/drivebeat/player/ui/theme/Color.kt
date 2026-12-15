package com.drivebeat.player.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * "Night Cabin" palette — muted, low-saturation dark tones so the UI never pulls
 * the driver's eye. Text is off-white (not pure white) to reduce glare at night.
 * Change values here only; screens must use MaterialTheme / DbColors tokens.
 */
object DbColors {
    // Surfaces (charcoal with a slight blue-grey cast)
    val Background = Color(0xFF0F1214)
    val Surface = Color(0xFF15191C)
    val SurfaceHigh = Color(0xFF1C2124)
    val SurfaceHigher = Color(0xFF242A2E)
    val Outline = Color(0xFF2F363B)

    // Text
    val TextPrimary = Color(0xFFDCE1E4)
    val TextSecondary = Color(0xFF929BA2)
    val TextDisabled = Color(0xFF586066)

    // Accent: desaturated sage-teal
    val Accent = Color(0xFF6E9C96)
    val AccentContainer = Color(0xFF223634)
    val OnAccent = Color(0xFF0F1214)
    val OnAccentContainer = Color(0xFFBCD6D2)

    // Status (always paired with icon + text, never colour alone)
    val Online = Color(0xFF7FA28A)
    val Offline = Color(0xFFC0A068)
    val Error = Color(0xFFC27A74)
}

/** Muted hue pairs for generated artwork placeholders (no network artwork needed). */
val ArtworkGradients = listOf(
    Color(0xFF2E4A47) to Color(0xFF1A2624),
    Color(0xFF3E3A52) to Color(0xFF1F1D29),
    Color(0xFF4A3F33) to Color(0xFF26201A),
    Color(0xFF2F3F52) to Color(0xFF1A2230),
    Color(0xFF47354A) to Color(0xFF241B26),
    Color(0xFF3A4A36) to Color(0xFF1E261C),
)
