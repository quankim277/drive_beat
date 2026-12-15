package com.drivebeat.player.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drivebeat.player.core.network.ConnectivityMonitor
import com.drivebeat.player.data.repository.LibraryRepository
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.domain.model.Track
import com.drivebeat.player.playback.local.LocalPlaybackController
import com.drivebeat.player.playback.local.LocalPlaybackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val playback: LocalPlaybackController,
    private val library: LibraryRepository,
    connectivityMonitor: ConnectivityMonitor,
) : ViewModel() {
    private val whileVisible = SharingStarted.WhileSubscribed(5_000)

    val queue: StateFlow<LocalPlaybackState> = playback.state
    val failedTracks = playback.failedTracks

    val connectivity: StateFlow<Connectivity> =
        connectivityMonitor.state.stateIn(viewModelScope, whileVisible, Connectivity.OFFLINE)

    private val position = flow {
        while (true) {
            emit(playback.positionMs)
            delay(500)
        }
    }

    val nowPlaying: StateFlow<NowPlayingUi?> =
        combine(playback.state, library.tracks, position) { state, tracks, positionMs ->
            state.current?.let { item -> state.toUi(tracks.find { it.id == item.trackId }, positionMs) }
        }.stateIn(viewModelScope, whileVisible, null)

    init {
        playback.connect()
    }

    /** Resumes the queue, or starts the whole library when nothing is queued yet. */
    fun playPause(onLibraryEmpty: () -> Unit) {
        if (playback.state.value.current != null) return playback.togglePlay()
        viewModelScope.launch {
            val tracks = library.tracks.first()
            if (tracks.isEmpty()) onLibraryEmpty() else play(tracks, 0)
        }
    }

    fun play(tracks: List<Track>, index: Int) = playback.play(tracks.map { it.id }, index)
    fun next() = playback.next()
    fun previous() = playback.previous()
    fun seekTo(ms: Long) = playback.seekTo(ms)
    fun toggleShuffle() = playback.toggleShuffle()
    fun cycleRepeat() = playback.cycleRepeat()
    fun playQueueItem(index: Int) = playback.playQueueItem(index)
    fun removeQueueItem(index: Int) = playback.removeQueueItem(index)

    fun toggleFavorite() {
        val id = playback.state.value.current?.trackId ?: return
        viewModelScope.launch { library.toggleFavorite(id) }
    }
}

private fun LocalPlaybackState.toUi(track: Track?, positionMs: Long): NowPlayingUi {
    val item = checkNotNull(current)
    return NowPlayingUi(
        title = track?.title ?: item.title,
        artist = track?.artist ?: item.artist,
        sourceType = SourceType.LOCAL,
        sourceApp = null,
        isPlaying = isPlaying,
        positionMs = if (durationMs > 0) positionMs.coerceAtMost(durationMs) else positionMs,
        durationMs = durationMs,
        canPrevious = true,
        canNext = hasNext,
        canSeek = durationMs > 0,
        canShuffleRepeat = true,
        shuffle = shuffle,
        repeat = repeat,
        isFavorite = track?.isFavorite == true,
        artworkSeed = item.trackId.toInt(),
        artworkUri = track?.localUri,
        isOfflineReady = track != null,
    )
}
