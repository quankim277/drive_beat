package com.drivebeat.player.playback.coordinator

import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.playback.coordinator.SourceSnapshot.ExternalSource
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceSelectionTest {
    private val youTube = PlaybackSource.External("youtube")
    private val zing = PlaybackSource.External("zing")

    private fun snapshot(local: Boolean = false, queue: Boolean = true, vararg apps: Pair<String, Boolean>) =
        SourceSnapshot(queue, local, apps.map { (name, playing) -> ExternalSource(name, playing) })

    /** Source shown after each snapshot in turn. */
    private fun run(vararg steps: SourceSnapshot): PlaybackSource? =
        steps.fold(SourceSelection()) { selection, step -> selection.next(step) }.active

    @Test fun `only the local queue`() = assertEquals(PlaybackSource.Local, run(snapshot()))

    @Test fun `nothing at all is local`() = assertEquals(PlaybackSource.Local, run(snapshot(queue = false)))

    @Test fun `playing app is shown over a paused queue`() =
        assertEquals(youTube, run(snapshot(), snapshot(apps = arrayOf("youtube" to true))))

    @Test fun `paused app comes before a queue that has not played`() =
        assertEquals(youTube, run(snapshot(), snapshot(apps = arrayOf("youtube" to false))))

    @Test fun `pausing the queue does not jump to a paused app`() = assertEquals(
        PlaybackSource.Local,
        run(snapshot(local = true, apps = arrayOf("youtube" to false)), snapshot(apps = arrayOf("youtube" to false))),
    )

    @Test fun `pausing an app keeps showing it`() =
        assertEquals(youTube, run(snapshot(apps = arrayOf("youtube" to true)), snapshot(apps = arrayOf("youtube" to false))))

    @Test fun `whatever started last wins while both play`() {
        val queue = snapshot(local = true)
        val app = snapshot(apps = arrayOf("youtube" to true))
        val both = snapshot(local = true, apps = arrayOf("youtube" to true))
        assertEquals(youTube, run(queue, both))
        assertEquals(PlaybackSource.Local, run(app, both))
        assertEquals(PlaybackSource.Local, run(app, both, both))
    }

    @Test fun `switching between two apps`() = assertEquals(
        zing,
        run(
            snapshot(apps = arrayOf("youtube" to true, "zing" to false)),
            snapshot(apps = arrayOf("zing" to true, "youtube" to false)),
            // The system may reorder sessions at any time.
            snapshot(apps = arrayOf("youtube" to false, "zing" to false)),
        ),
    )

    @Test fun `closed app falls back to the queue without touching playback`() =
        assertEquals(PlaybackSource.Local, run(snapshot(apps = arrayOf("youtube" to true)), snapshot()))

    @Test fun `emptied queue falls back to a paused app`() = assertEquals(
        youTube,
        run(snapshot(local = true), snapshot(queue = false, apps = arrayOf("youtube" to false))),
    )

    // Without Internet

    private val offline = { s: SourceSnapshot -> s.copy(online = false) }

    @Test fun `offline the own queue comes before a paused app`() =
        assertEquals(PlaybackSource.Local, run(offline(snapshot(apps = arrayOf("youtube" to false)))))

    @Test fun `offline with no queue still shows the app`() =
        assertEquals(youTube, run(offline(snapshot(queue = false, apps = arrayOf("youtube" to false)))))

    @Test fun `losing the network keeps the app on screen, playing or stalled`() {
        val playing = snapshot(apps = arrayOf("youtube" to true))
        val stalled = snapshot(apps = arrayOf("youtube" to false))
        assertEquals(youTube, run(playing, offline(playing)))
        assertEquals(youTube, run(playing, offline(playing), offline(stalled)))
    }

    @Test fun `network coming back does not interrupt the queue`() {
        val queue = snapshot(local = true, apps = arrayOf("youtube" to false))
        assertEquals(PlaybackSource.Local, run(offline(queue), queue))
        assertEquals(PlaybackSource.Local, run(offline(queue), queue, snapshot(apps = arrayOf("youtube" to false))))
    }

    // Modes

    private val offlineOnly = { s: SourceSnapshot -> s.copy(mode = PlaybackMode.OFFLINE_ONLY) }
    private val externalOnly = { s: SourceSnapshot -> s.copy(mode = PlaybackMode.EXTERNAL_CONTROL) }

    @Test fun `offline only ignores other apps`() {
        assertEquals(PlaybackSource.Local, run(offlineOnly(snapshot(apps = arrayOf("youtube" to true)))))
        assertEquals(PlaybackSource.Local, run(offlineOnly(snapshot(queue = false, apps = arrayOf("youtube" to true)))))
    }

    @Test fun `external control shows apps, or nothing`() {
        assertEquals(null, run(externalOnly(snapshot())))
        assertEquals(youTube, run(externalOnly(snapshot(apps = arrayOf("youtube" to false)))))
        assertEquals(youTube, run(offline(externalOnly(snapshot(apps = arrayOf("youtube" to false))))))
    }

    @Test fun `external control still shows a song started from the library`() =
        assertEquals(PlaybackSource.Local, run(externalOnly(snapshot(local = true)), externalOnly(snapshot())))

    @Test fun `changing the mode takes effect at once`() {
        val bothPaused = snapshot(apps = arrayOf("youtube" to false))
        assertEquals(youTube, run(snapshot(local = true), bothPaused, externalOnly(bothPaused)))
        assertEquals(PlaybackSource.Local, run(snapshot(apps = arrayOf("youtube" to true)), offlineOnly(bothPaused)))
        assertEquals(PlaybackSource.Local, run(snapshot(local = true), externalOnly(snapshot(local = true))))
    }
}
