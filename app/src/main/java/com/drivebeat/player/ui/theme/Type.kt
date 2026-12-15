package com.drivebeat.player.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Sized for a 7" 800x480 @178dpi screen read at arm's length: body text >= 15sp.
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

val Typography = Typography(
    headlineMedium = style(28, 34, FontWeight.SemiBold),
    headlineSmall = style(24, 30, FontWeight.SemiBold),
    titleLarge = style(21, 27, FontWeight.Medium),
    titleMedium = style(18, 24, FontWeight.Medium),
    titleSmall = style(16, 21, FontWeight.Medium),
    bodyLarge = style(18, 24),
    bodyMedium = style(16, 21),
    bodySmall = style(14, 19),
    labelLarge = style(16, 20, FontWeight.Medium),
    labelMedium = style(14, 18, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium),
)
