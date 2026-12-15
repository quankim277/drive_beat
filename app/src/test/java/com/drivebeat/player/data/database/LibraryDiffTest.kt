package com.drivebeat.player.data.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryDiffTest {
    private fun track(uri: String, id: Long = 0, title: String = uri) =
        TrackEntity(id, uri, title, null, null, 1000, "$uri.mp3", 10, TrackOrigin.MEDIA_STORE)

    @Test fun `new files are inserted`() {
        val changes = diffLibrary(emptyList(), listOf(track("a"), track("b")))
        assertEquals(listOf("a", "b"), changes.insert.map { it.mediaUri })
        assertTrue(changes.update.isEmpty())
    }

    @Test fun `unchanged files are left alone`() {
        val changes = diffLibrary(listOf(track("a", 1).copy(favorite = true)), listOf(track("a")))
        assertTrue(changes.insert.isEmpty() && changes.update.isEmpty())
    }

    @Test fun `retagged file keeps id and favourite`() {
        val changes = diffLibrary(listOf(track("a", 7).copy(favorite = true)), listOf(track("a", title = "new")))
        val updated = changes.update.single()
        assertEquals(7, updated.id)
        assertEquals("new", updated.title)
        assertTrue(updated.favorite)
    }

    @Test fun `missing file becomes unavailable and returns intact`() {
        val stored = track("usb", 3).copy(favorite = true)
        val gone = diffLibrary(listOf(stored), emptyList()).update.single()
        assertFalse(gone.available)
        val back = diffLibrary(listOf(gone), listOf(track("usb"))).update.single()
        assertEquals(stored, back)
    }
}
