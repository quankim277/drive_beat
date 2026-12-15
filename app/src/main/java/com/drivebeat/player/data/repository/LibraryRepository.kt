package com.drivebeat.player.data.repository

import android.net.Uri
import com.drivebeat.player.core.format.searchKey
import com.drivebeat.player.core.permissions.AudioPermission
import com.drivebeat.player.data.database.LibraryDao
import com.drivebeat.player.data.database.PlaylistEntity
import com.drivebeat.player.data.database.TrackEntity
import com.drivebeat.player.data.database.TrackOrigin
import com.drivebeat.player.data.source.FolderScanner
import com.drivebeat.player.data.source.MediaStoreScanner
import com.drivebeat.player.domain.model.Playlist
import com.drivebeat.player.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LibraryRepository(
    private val dao: LibraryDao,
    private val mediaStore: MediaStoreScanner,
    private val folders: FolderScanner,
    private val permission: AudioPermission,
) {
    private val scanLock = Mutex()

    /** Sorted by title, ignoring accents. */
    val tracks: Flow<List<Track>> = dao.observeTracks()
        .map { rows -> rows.map { it.toTrack() }.sortedBy { searchKey(it.title) } }
        .flowOn(Dispatchers.Default)

    val playlists: Flow<List<Playlist>> =
        dao.observePlaylists().map { list -> list.map { Playlist(it.id, it.name, it.trackCount) } }

    fun playlistTracks(id: Long): Flow<List<Track>> =
        dao.observePlaylistTracks(id).map { rows -> rows.map { it.toTrack() } }

    /** Playable tracks for [ids], in the same order; unknown or missing ids are dropped. */
    suspend fun resolve(ids: List<Long>): List<Track> {
        val byId = dao.availableTracks().associateBy { it.id }
        return ids.mapNotNull { byId[it]?.toTrack() }
    }

    /** Re-reads MediaStore (when allowed) and every imported folder. */
    suspend fun rescan() = withContext(Dispatchers.IO) {
        scanLock.withLock {
            if (permission.isGranted()) {
                val stored = dao.availableTracks().associateBy { it.mediaUri }
                mediaStore.scan(stored)?.let { dao.sync(TrackOrigin.MEDIA_STORE, it) }
            }
            val current = dao.availableTracks()
            val indexed = current.filter { it.origin == TrackOrigin.MEDIA_STORE }.mapTo(HashSet()) { it.fileName to it.sizeBytes }
            val known = current.filter { it.origin == TrackOrigin.FOLDER }.associateBy { it.mediaUri }
            dao.sync(TrackOrigin.FOLDER, folders.scanAll(known) { name, size -> (name to size) in indexed })
        }
    }

    suspend fun importFolder(tree: Uri) {
        folders.persist(tree)
        rescan()
    }

    suspend fun toggleFavorite(id: Long) = dao.toggleFavorite(id)
    suspend fun createPlaylist(name: String): Long = dao.insertPlaylist(PlaylistEntity(name = name))
    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)
    suspend fun addToPlaylist(playlistId: Long, trackId: Long) = dao.addToPlaylist(playlistId, trackId)
    suspend fun removeFromPlaylist(playlistId: Long, trackId: Long) = dao.removeFromPlaylist(playlistId, trackId)
}

private fun TrackEntity.toTrack() = Track(
    id = id, title = title, artist = artist, album = album, durationMs = durationMs,
    localUri = mediaUri, isFavorite = favorite,
)
