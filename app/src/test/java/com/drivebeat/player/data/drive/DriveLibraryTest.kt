package com.drivebeat.player.data.drive

import com.drivebeat.player.data.database.TrackOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveLibraryTest {
    private fun file(id: String, name: String, folder: String = "root", path: String = "", size: Long = 100) =
        DriveFileEntity(id, name, folder, path, "m$id", size, "$id.mp3", "Title $id", "Artist", null, 1000)

    private val uri = { f: DriveFileEntity -> "file:///drive/${f.localName}" }
    /** Pretends every Drive track was stored with an id made from its Drive id. */
    private val ids = { f: DriveFileEntity -> f.driveId.removePrefix("d").toLong() }

    @Test fun `downloaded files become drive tracks with their tags`() {
        val lib = driveLibrary(listOf(file("d1", "a.mp3")), uri, emptyMap())
        val track = lib.tracks.single()
        assertEquals("file:///drive/d1.mp3", track.mediaUri)
        assertEquals("Title d1", track.title)
        assertEquals("a.mp3", track.fileName)
        assertEquals(TrackOrigin.DRIVE, track.origin)
    }

    @Test fun `each sub-folder is a playlist in file-name order`() {
        val files = listOf(
            file("d1", "10 - C.mp3", "pop", "Nhạc trẻ"),
            file("d2", "2 - B.mp3", "pop", "Nhạc trẻ"),
            file("d3", "x.mp3", "bolero", "Bolero / Xưa"),
            file("d4", "root.mp3"),
        )
        val playlists = driveLibrary(files, uri, emptyMap()).playlists(ids).sortedBy { it.name }
        assertEquals(listOf("Bolero / Xưa", "Nhạc trẻ"), playlists.map { it.name })
        assertEquals(listOf(2L, 1L), playlists[1].trackIds)
        assertEquals("pop", playlists[1].driveFolderId)
    }

    @Test fun `a file already in the library is reused, not added twice`() {
        val files = listOf(file("d1", "same.mp3", "pop", "Pop", size = 5), file("d2", "new.mp3", "pop", "Pop"))
        val lib = driveLibrary(files, uri, existing = mapOf(("same.mp3" to 5L) to 77L))
        assertEquals(listOf("new.mp3"), lib.tracks.map { it.fileName })
        assertEquals(listOf(2L, 77L), lib.playlists(ids).single().trackIds)
    }

    @Test fun `folders without playable tracks give no playlist`() {
        val lib = driveLibrary(listOf(file("d1", "a.mp3", "pop", "Pop")), uri, emptyMap())
        assertTrue(lib.playlists { null }.isEmpty())
    }

    @Test fun `identical copies in one folder are listed once`() {
        val files = listOf(file("d1", "a.mp3", "pop", "Pop", size = 5), file("d2", "a.mp3", "pop", "Pop", size = 5))
        val lib = driveLibrary(files, uri, existing = mapOf(("a.mp3" to 5L) to 9L))
        assertEquals(listOf(9L), lib.playlists(ids).single().trackIds)
    }
}
