package com.drivebeat.player.feature.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drivebeat.player.data.repository.LibraryRepository
import com.drivebeat.player.data.repository.SavedTrackRepository
import com.drivebeat.player.domain.model.SavedTrack
import com.drivebeat.player.domain.model.Track
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [tracks] is the whole local library, for picking the file that belongs to a saved song. */
data class SavedUi(val saved: List<SavedTrack> = emptyList(), val tracks: List<Track> = emptyList(), val loading: Boolean = false) {
    /** Saved songs that have a file, in list order. */
    val playable: List<Track>
        get() {
            val byId = tracks.associateBy { it.id }
            return saved.mapNotNull { byId[it.linkedTrackId] }.distinct()
        }
}

class SavedViewModel(private val repository: SavedTrackRepository, library: LibraryRepository) : ViewModel() {
    val ui: StateFlow<SavedUi> = combine(repository.saved, library.tracks) { saved, tracks -> SavedUi(saved, tracks) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavedUi(loading = true))

    fun link(id: Long, trackId: Long?) { viewModelScope.launch { repository.link(id, trackId) } }
    fun delete(id: Long) { viewModelScope.launch { repository.delete(id) } }
}
