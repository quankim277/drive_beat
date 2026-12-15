package com.drivebeat.player.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LibraryDao {
    @Query("SELECT * FROM track WHERE available = 1")
    abstract fun observeTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM track WHERE available = 1")
    abstract suspend fun availableTracks(): List<TrackEntity>

    @Query("SELECT * FROM track WHERE origin = :origin")
    protected abstract suspend fun tracksByOrigin(origin: TrackOrigin): List<TrackEntity>

    @Insert
    protected abstract suspend fun insertTracks(tracks: List<TrackEntity>)

    @Update
    protected abstract suspend fun updateTracks(tracks: List<TrackEntity>)

    @Query("UPDATE track SET favorite = NOT favorite WHERE id = :id")
    abstract suspend fun toggleFavorite(id: Long)

    /** Makes the stored rows of [origin] match [scanned], keeping ids, favourites and playlists. */
    @Transaction
    open suspend fun sync(origin: TrackOrigin, scanned: List<TrackEntity>) {
        val changes = diffLibrary(tracksByOrigin(origin), scanned)
        insertTracks(changes.insert)
        updateTracks(changes.update)
    }

    @Query(
        """
        SELECT p.id, p.name, COUNT(t.id) AS trackCount FROM playlist p
        LEFT JOIN playlist_track pt ON pt.playlistId = p.id
        LEFT JOIN track t ON t.id = pt.trackId AND t.available = 1
        GROUP BY p.id ORDER BY p.name COLLATE NOCASE
        """,
    )
    abstract fun observePlaylists(): Flow<List<PlaylistWithCount>>

    @Query(
        """
        SELECT t.* FROM track t JOIN playlist_track pt ON pt.trackId = t.id
        WHERE pt.playlistId = :playlistId AND t.available = 1 ORDER BY pt.position
        """,
    )
    abstract fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Insert
    abstract suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlist WHERE id = :id")
    abstract suspend fun deletePlaylist(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_track WHERE playlistId = :playlistId")
    protected abstract suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertPlaylistTrack(item: PlaylistTrackEntity)

    /** No-op when the track is already in the playlist. */
    @Transaction
    open suspend fun addToPlaylist(playlistId: Long, trackId: Long) {
        insertPlaylistTrack(PlaylistTrackEntity(playlistId, trackId, nextPosition(playlistId)))
    }

    @Query("DELETE FROM playlist_track WHERE playlistId = :playlistId AND trackId = :trackId")
    abstract suspend fun removeFromPlaylist(playlistId: Long, trackId: Long)
}
