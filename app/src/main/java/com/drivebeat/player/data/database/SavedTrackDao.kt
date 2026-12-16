package com.drivebeat.player.data.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Bookmark of a song heard in another app: text only, never audio. */
@Entity(tableName = "saved_track", indices = [Index("songKey", unique = true)])
data class SavedTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Same title and artist give the same key, so a song is saved once even when heard in two apps. */
    val songKey: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val sourcePackage: String,
    val sourceApp: String,
    val sourceMediaId: String?,
    val sourceUrl: String?,
    val savedAt: Long,
    /** File chosen by the user. Kept when the file is temporarily missing (USB unplugged). */
    val linkedTrackId: Long? = null,
)

/** [playableTrackId] is the linked file, or null while that file is missing. */
data class SavedTrackRow(@Embedded val saved: SavedTrackEntity, val playableTrackId: Long?)

@Dao
interface SavedTrackDao {
    @Query(
        """
        SELECT s.*, t.id AS playableTrackId FROM saved_track s
        LEFT JOIN track t ON t.id = s.linkedTrackId AND t.available = 1
        ORDER BY s.savedAt DESC
        """,
    )
    fun observe(): Flow<List<SavedTrackRow>>

    /** Does nothing when the song is already saved. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(track: SavedTrackEntity): Long

    @Query("DELETE FROM saved_track WHERE songKey = :songKey")
    suspend fun deleteByKey(songKey: String): Int

    @Query("DELETE FROM saved_track WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE saved_track SET linkedTrackId = :trackId WHERE id = :id")
    suspend fun link(id: Long, trackId: Long?)
}
