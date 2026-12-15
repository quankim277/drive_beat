package com.drivebeat.player.data.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryDaoTest {
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, DriveBeatDatabase::class.java,
    ).build()
    private val dao = db.libraryDao()

    @After fun close() = db.close()

    private fun file(name: String) =
        TrackEntity(0, "content://$name", name, null, null, 1000, "$name.mp3", 10, TrackOrigin.MEDIA_STORE)

    @Test fun favouritesAndPlaylistsSurviveAMissingDrive() = runBlocking {
        dao.sync(TrackOrigin.MEDIA_STORE, listOf(file("a"), file("b")))
        val a = dao.availableTracks().first { it.title == "a" }
        dao.toggleFavorite(a.id)
        val playlist = dao.insertPlaylist(PlaylistEntity(name = "p"))
        dao.addToPlaylist(playlist, a.id)

        dao.sync(TrackOrigin.MEDIA_STORE, listOf(file("b")))
        assertEquals(listOf("b"), dao.availableTracks().map { it.title })
        assertEquals(0, dao.observePlaylists().first().single().trackCount)

        dao.sync(TrackOrigin.MEDIA_STORE, listOf(file("a"), file("b")))
        val restored = dao.observePlaylistTracks(playlist).first().single()
        assertEquals(a.id, restored.id)
        assertTrue(restored.favorite)
    }

    @Test fun playlistKeepsOrderAndIgnoresDuplicates() = runBlocking {
        dao.sync(TrackOrigin.MEDIA_STORE, listOf(file("a"), file("b"), file("c")))
        val ids = dao.availableTracks().associate { it.title to it.id }
        val playlist = dao.insertPlaylist(PlaylistEntity(name = "p"))
        listOf("c", "a", "c", "b").forEach { dao.addToPlaylist(playlist, ids.getValue(it)) }
        assertEquals(listOf("c", "a", "b"), dao.observePlaylistTracks(playlist).first().map { it.title })
        dao.removeFromPlaylist(playlist, ids.getValue("a"))
        assertEquals(listOf("c", "b"), dao.observePlaylistTracks(playlist).first().map { it.title })
    }
}
