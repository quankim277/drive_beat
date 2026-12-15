package com.drivebeat.player.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.drivebeat.player.R

/**
 * Commissioner (OFL, bundled for offline use). It also replaces the design's Red Hat Display,
 * which has no Vietnamese glyphs.
 */
private val Commissioner = FontFamily(
    Font(R.font.commissioner_regular, FontWeight.Normal),
    Font(R.font.commissioner_medium, FontWeight.Medium),
    Font(R.font.commissioner_semibold, FontWeight.SemiBold),
    Font(R.font.commissioner_bold, FontWeight.Bold),
)

// Sized for a 7" 800x480 @178dpi screen read at arm's length.
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Commissioner, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

val Typography = Typography(
    headlineMedium = style(28, 34, FontWeight.Bold),
    headlineSmall = style(26, 32, FontWeight.Bold),
    titleLarge = style(21, 27, FontWeight.SemiBold),
    titleMedium = style(18, 24, FontWeight.SemiBold),
    titleSmall = style(16, 21, FontWeight.SemiBold),
    bodyLarge = style(17, 23, FontWeight.Medium),
    bodyMedium = style(16, 21),
    bodySmall = style(14, 19),
    labelLarge = style(15, 19, FontWeight.SemiBold),
    labelMedium = style(14, 18, FontWeight.SemiBold),
    labelSmall = style(12, 16, FontWeight.SemiBold),
)

/** Timestamps: fixed-width digits so the text does not jitter every second. */
val TimeTextStyle = style(14, 18, FontWeight.Medium).copy(fontFeatureSettings = "tnum")
