package com.drivebeat.player.feature.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drivebeat.player.core.format.searchKey
import com.drivebeat.player.core.permissions.AudioPermission
import com.drivebeat.player.data.repository.LibraryRepository
import com.drivebeat.player.domain.model.Playlist
import com.drivebeat.player.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTab { SONGS, PLAYLISTS, FAVORITES }

data class LibraryUi(
    val tab: LibraryTab = LibraryTab.SONGS,
    val query: String = "",
    /** Songs of the current tab, or of [openPlaylist], after search. */
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val openPlaylist: Playlist? = null,
    val permissionGranted: Boolean = true,
    val scanning: Boolean = false,
)

private data class Filter(
    val tab: LibraryTab = LibraryTab.SONGS,
    val query: String = "",
    val openPlaylistId: Long? = null,
    val permissionGranted: Boolean = true,
    val scanning: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val library: LibraryRepository,
    private val permission: AudioPermission,
) : ViewModel() {
    val permissionName: String get() = permission.name

    private val filter = MutableStateFlow(Filter(permissionGranted = permission.isGranted()))
    private val openTracks = filter.map { it.openPlaylistId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else library.playlistTracks(id) }

    val ui: StateFlow<LibraryUi> =
        combine(filter, library.tracks, library.playlists, openTracks) { f, tracks, playlists, playlistTracks ->
            val open = playlists.find { it.id == f.openPlaylistId }
            val key = searchKey(f.query.trim())
            val base = when {
                open != null -> playlistTracks
                f.tab == LibraryTab.FAVORITES -> tracks.filter { it.isFavorite }
                else -> tracks
            }
            LibraryUi(
                tab = f.tab,
                query = f.query,
                tracks = if (key.isEmpty()) base else base.filter { key in searchKey("${it.title} ${it.artist.orEmpty()}") },
                playlists = if (key.isEmpty()) playlists else playlists.filter { key in searchKey(it.name) },
                openPlaylist = open,
                permissionGranted = f.permissionGranted,
                scanning = f.scanning,
            )
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUi(scanning = true))

    /** Called whenever the app comes to the foreground: picks up new files and permission changes. */
    fun refresh() = scan { library.rescan() }

    fun importFolder(tree: Uri) = scan { library.importFolder(tree) }

    private fun scan(work: suspend () -> Unit) {
        viewModelScope.launch {
            filter.update { it.copy(scanning = true, permissionGranted = permission.isGranted()) }
            try {
                work()
            } finally {
                filter.update { it.copy(scanning = false) }
            }
        }
    }

    fun search(query: String) = filter.update { it.copy(query = query) }
    fun selectTab(tab: LibraryTab) = filter.update { it.copy(tab = tab, openPlaylistId = null) }
    fun openPlaylist(id: Long) = filter.update { it.copy(openPlaylistId = id, query = "") }
    fun closePlaylist() = filter.update { it.copy(openPlaylistId = null) }

    fun deletePlaylist(id: Long) {
        closePlaylist()
        viewModelScope.launch { library.deletePlaylist(id) }
    }

    /** Creates a playlist and puts [firstTrackId] in it when given. */
    fun createPlaylist(name: String, firstTrackId: Long? = null) {
        viewModelScope.launch {
            val id = library.createPlaylist(name.trim())
            if (firstTrackId != null) library.addToPlaylist(id, firstTrackId)
        }
    }

    fun addToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { library.addToPlaylist(playlistId, trackId) }
    }

    fun removeFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { library.removeFromPlaylist(playlistId, trackId) }
    }
}
