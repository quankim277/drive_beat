package com.drivebeat.player.core.format

import java.util.Locale

/** Formats a duration as m:ss, or h:mm:ss when >= 1 hour. Negative values clamp to 0. */
fun formatDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L)) / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.ROOT, "%d:%02d", m, s)
}
