package com.drivebeat.player.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSnapshotTest {
    private val snapshot = PlaybackSnapshot(
        trackIds = listOf(10, 11, 12, 13), currentTrackId = 12, index = 2, positionMs = 42_000,
        shuffle = false, repeat = RepeatMode.OFF,
    )

    @Test fun `resumes at the same place`() =
        assertEquals(StartPoint(2, 42_000), snapshot.startPoint(listOf(10, 11, 12, 13)))

    @Test fun `index shifts when earlier files are gone`() =
        assertEquals(StartPoint(1, 42_000), snapshot.startPoint(listOf(10, 12, 13)))

    @Test fun `current file gone moves on to the next one`() =
        assertEquals(StartPoint(2, 0), snapshot.startPoint(listOf(10, 11, 13)))

    @Test fun `last file gone starts the queue over`() =
        assertEquals(StartPoint(0, 0), snapshot.copy(currentTrackId = 13, index = 3).startPoint(listOf(10, 11, 12)))
}
