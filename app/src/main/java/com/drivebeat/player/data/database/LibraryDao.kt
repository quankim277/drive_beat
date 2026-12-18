package com.drivebeat.player.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.drivebeat.player.data.drive.FolderPlaylist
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

    /** Every stored row of [origin], available or not. */
    @Query("SELECT * FROM track WHERE origin = :origin")
    abstract suspend fun allOfOrigin(origin: TrackOrigin): List<TrackEntity>

    @Query("SELECT mediaUri FROM track WHERE id = :id")
    abstract suspend fun uriOf(id: Long): String?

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
        SELECT p.id, p.name, COUNT(t.id) AS trackCount, p.driveFolderId FROM playlist p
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

    /** Playlists mirrored from Drive cannot be deleted here; the sync removes them. */
    @Query("DELETE FROM playlist WHERE id = :id AND driveFolderId IS NULL")
    abstract suspend fun deletePlaylist(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_track WHERE playlistId = :playlistId")
    protected abstract suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertPlaylistTrack(item: PlaylistTrackEntity)

    @Query("SELECT COUNT(*) FROM playlist WHERE id = :id AND driveFolderId IS NULL")
    protected abstract suspend fun isEditable(id: Long): Int

    /** No-op when the track is already in the playlist, or the playlist comes from Drive. */
    @Transaction
    open suspend fun addToPlaylist(playlistId: Long, trackId: Long) {
        if (isEditable(playlistId) == 0) return
        insertPlaylistTrack(PlaylistTrackEntity(playlistId, trackId, nextPosition(playlistId)))
    }

    @Query(
        """
        DELETE FROM playlist_track WHERE playlistId = :playlistId AND trackId = :trackId
        AND playlistId IN (SELECT id FROM playlist WHERE driveFolderId IS NULL)
        """,
    )
    abstract suspend fun removeFromPlaylist(playlistId: Long, trackId: Long)

    @Query("SELECT * FROM playlist WHERE driveFolderId IS NOT NULL")
    protected abstract suspend fun drivePlaylists(): List<PlaylistEntity>

    @Query("SELECT trackId FROM playlist_track WHERE playlistId = :playlistId ORDER BY position")
    protected abstract suspend fun playlistTrackIds(playlistId: Long): List<Long>

    @Query("UPDATE playlist SET name = :name WHERE id = :id")
    protected abstract suspend fun renamePlaylist(id: Long, name: String)

    @Query("DELETE FROM playlist_track WHERE playlistId = :playlistId")
    protected abstract suspend fun clearPlaylist(playlistId: Long)

    @Insert
    protected abstract suspend fun insertPlaylistTracks(items: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist WHERE id IN (:ids)")
    protected abstract suspend fun deletePlaylists(ids: List<Long>)

    /** Makes the Drive playlists match [wanted]; untouched playlists are not rewritten. */
    @Transaction
    open suspend fun syncDrivePlaylists(wanted: List<FolderPlaylist>) {
        val current = drivePlaylists().associateBy { it.driveFolderId }
        for (p in wanted) {
            val old = current[p.driveFolderId]
            val id = old?.id ?: insertPlaylist(PlaylistEntity(name = p.name, driveFolderId = p.driveFolderId))
            if (old != null && old.name != p.name) renamePlaylist(id, p.name)
            if (old == null || playlistTrackIds(id) != p.trackIds) {
                clearPlaylist(id)
                insertPlaylistTracks(p.trackIds.mapIndexed { i, trackId -> PlaylistTrackEntity(id, trackId, i) })
            }
        }
        val keep = wanted.mapTo(HashSet()) { it.driveFolderId }
        val gone = current.values.filter { it.driveFolderId !in keep }.map { it.id }
        if (gone.isNotEmpty()) deletePlaylists(gone)
    }
}
