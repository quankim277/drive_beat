package com.drivebeat.player.playback.external

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalPlaybackTest {
    private fun playback(actions: Long, isPlaying: Boolean = true, durationMs: Long = 200_000) = ExternalPlayback(
        "app", "App", "Title", null, null, durationMs, null, null, null, isPlaying, actions, PositionReport(0, 0, 1f),
    )

    /** Action masks measured on the box. */
    @Test fun `YouTube has no previous button`() {
        val youTube = playback(8615)
        assertFalse(youTube.canPrevious)
        assertTrue(youTube.canNext && youTube.canSeek && youTube.canPlayPause)
        assertTrue(playback(8615, isPlaying = false).canPlayPause)
    }

    @Test fun `Zing supports everything`() {
        val zing = playback(823)
        assertTrue(zing.canPrevious && zing.canNext && zing.canSeek && zing.canPlayPause)
    }

    @Test fun `no actions means no buttons`() {
        val none = playback(0)
        assertFalse(none.canPrevious || none.canNext || none.canSeek || none.canPlayPause)
    }

    @Test fun `streams without a length cannot be sought`() = assertFalse(playback(8615, durationMs = 0).canSeek)

    @Test fun `position moves only while playing`() {
        val report = PositionReport(10_000, reportedAt = 1_000, speed = 1f)
        assertEquals(15_000, report.at(6_000, isPlaying = true, durationMs = 200_000))
        assertEquals(10_000, report.at(6_000, isPlaying = false, durationMs = 200_000))
        assertEquals(12_000, report.at(6_000, isPlaying = true, durationMs = 12_000))
    }

    @Test fun `unknown position is zero`() = assertEquals(0, PositionReport(-1, 0, 1f).at(9_000, true, 0))
}
