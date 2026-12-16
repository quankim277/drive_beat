package com.drivebeat.player.data.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedTrackDaoTest {
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, DriveBeatDatabase::class.java,
    ).build()
    private val dao = db.savedTrackDao()

    @After fun close() = db.close()

    private fun song(key: String) = SavedTrackEntity(0, key, key, null, null, 0, "app", "App", null, null, 1)

    @Test fun aSongIsSavedOnce() = runBlocking {
        dao.insert(song("a"))
        dao.insert(song("a"))
        assertEquals(1, dao.observe().first().size)
        assertEquals(1, dao.deleteByKey("a"))
        assertEquals(0, dao.deleteByKey("a"))
    }

    @Test fun linkComesBackWithItsFile() = runBlocking {
        val file = TrackEntity(0, "content://a", "a", null, null, 1000, "a.mp3", 10, TrackOrigin.MEDIA_STORE)
        db.libraryDao().sync(TrackOrigin.MEDIA_STORE, listOf(file))
        val trackId = db.libraryDao().availableTracks().single().id
        dao.insert(song("a"))
        dao.link(dao.observe().first().single().saved.id, trackId)
        assertEquals(trackId, dao.observe().first().single().playableTrackId)

        db.libraryDao().sync(TrackOrigin.MEDIA_STORE, emptyList())
        assertNull(dao.observe().first().single().playableTrackId)

        db.libraryDao().sync(TrackOrigin.MEDIA_STORE, listOf(file))
        assertEquals(trackId, dao.observe().first().single().playableTrackId)
    }
}
