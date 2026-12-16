package com.drivebeat.player.playback.external

import com.drivebeat.player.domain.model.PlaybackMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResumeOfferTest {
    private val song = LastHeard("youtube", "YouTube", "Bùa Yêu", "Bích Phương")

    private fun offer(
        last: LastHeard? = song, linked: Long? = null, mode: PlaybackMode = PlaybackMode.SMART, online: Boolean = true, seen: Boolean = false,
    ) = resumeOffer(last, linked, mode, online, seen)

    @Test fun `offers the app once online`() {
        assertNull(offer(online = false))
        assertEquals(ResumeOffer(song), offer())
    }

    @Test fun `a linked file needs no network`() = assertEquals(ResumeOffer(song, linkedTrackId = 7), offer(linked = 7, online = false))

    @Test fun `external control never offers a local file`() {
        assertNull(offer(linked = 7, mode = PlaybackMode.EXTERNAL_CONTROL, online = false))
        assertEquals(ResumeOffer(song), offer(linked = 7, mode = PlaybackMode.EXTERNAL_CONTROL))
    }

    @Test fun `nothing to offer`() {
        assertNull(offer(last = null))
        assertNull(offer(seen = true))
        assertNull(offer(linked = 7, seen = true))
        assertNull(offer(mode = PlaybackMode.OFFLINE_ONLY))
    }
}
