package com.drivebeat.player

import com.drivebeat.player.core.format.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test fun zero() = assertEquals("0:00", formatDuration(0))
    @Test fun negativeClamps() = assertEquals("0:00", formatDuration(-5_000))
    @Test fun minutes() = assertEquals("3:34", formatDuration(214_000))
    @Test fun truncatesMillis() = assertEquals("0:59", formatDuration(59_999))
    @Test fun hours() = assertEquals("1:01:05", formatDuration(3_665_000))
}
