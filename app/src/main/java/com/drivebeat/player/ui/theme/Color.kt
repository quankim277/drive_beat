package com.drivebeat.player.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Palette from the Stitch design system ("DriveBeat Automotive"): near-black slate surfaces with
 * lime for playback/selection and cyan for online + external sessions. The bright accents are kept
 * to small controls; large areas always stay dark.
 * Change values here only; screens must use MaterialTheme / DbColors tokens.
 */
object DbColors {
    // Surfaces
    val Background = Color(0xFF0B0F14)
    val SurfaceLow = Color(0xFF10151C)
    val Surface = Color(0xFF161C24)
    val SurfaceHigh = Color(0xFF1E2530)
    val SurfaceHighest = Color(0xFF2B3139)
    val Outline = Color(0xFF414750)
    val OutlineVariant = Color(0xFF2B3139)

    // Text
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextDisabled = Color(0xFF595F68)

    // Volt Lime: play, progress, selection, offline-ready
    val Lime = Color(0xFFC6FF00)
    val OnLime = Color(0xFF151F00)
    val LimeContainer = Color(0xFF273500)
    val OnLimeContainer = Color(0xFFD9FF78)

    // Cyan Pulse: online, external sessions, download available
    val Cyan = Color(0xFF22D3EE)
    val OnCyan = Color(0xFF001F25)
    val CyanContainer = Color(0xFF00363E)
    val OnCyanContainer = Color(0xFFA2EEFF)

    val Error = Color(0xFFFF5449)
    val OnError = Color(0xFF410002)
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
