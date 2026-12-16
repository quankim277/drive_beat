package com.drivebeat.player.feature.player

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drivebeat.player.AppContainer
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.domain.model.Track
import com.drivebeat.player.domain.model.songKey
import com.drivebeat.player.playback.coordinator.ActivePlayback
import com.drivebeat.player.playback.external.ExternalPlayback
import com.drivebeat.player.playback.local.LocalPlaybackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlayerViewModel(private val container: AppContainer) : ViewModel() {
    private val coordinator = container.coordinator
    private val playback = container.localPlayback
    private val library = container.library
    private val savedTracks = container.savedTracks
    private val whileVisible = SharingStarted.WhileSubscribed(5_000)

    val queue: StateFlow<LocalPlaybackState> = playback.state
    val failedTracks = playback.failedTracks
    val resumeOffer = container.resume.offer

    val connectivity: StateFlow<Connectivity> =
        container.connectivity.state.stateIn(viewModelScope, whileVisible, Connectivity.OFFLINE)

    val mode: StateFlow<PlaybackMode> =
        coordinator.state.map { it.mode }.stateIn(viewModelScope, whileVisible, coordinator.state.value.mode)

    private val ticks = flow {
        while (true) {
            emit(Unit)
            delay(500)
        }
    }

    val nowPlaying: StateFlow<NowPlayingUi?> =
        combine(coordinator.state, library.tracks, savedTracks.savedKeys, ticks) { state, tracks, savedKeys, _ ->
            state.toUi(tracks, savedKeys, playback.positionMs)
        }.stateIn(viewModelScope, whileVisible, null)

    init {
        playback.connect()
    }

    /** Controls whatever is shown. With no app to control it resumes the queue; with nothing queued, the last one or the whole library. */
    fun playPause(onLibraryEmpty: () -> Unit) {
        val state = coordinator.state.value
        if (!state.isEmpty) return coordinator.togglePlay()
        viewModelScope.launch {
            if (library.tracks.first().isEmpty()) onLibraryEmpty() else playback.resume()
        }
    }

    fun play(tracks: List<Track>, index: Int) = playback.play(tracks.map { it.id }, index)
    fun next() = coordinator.next()
    fun previous() = coordinator.previous()
    fun seekTo(ms: Long) = coordinator.seekTo(ms)
    fun playLocal() = coordinator.playLocal()
    fun acceptResume() = container.resume.accept()
    fun openSourceApp() = coordinator.openSourceApp()
    fun toggleShuffle() = playback.toggleShuffle()
    fun cycleRepeat() = playback.cycleRepeat()
    fun playQueueItem(index: Int) = playback.playQueueItem(index)
    fun removeQueueItem(index: Int) = playback.removeQueueItem(index)

    fun toggleFavorite() {
        val id = playback.state.value.current?.trackId ?: return
        viewModelScope.launch { library.toggleFavorite(id) }
    }

    /** Saves the song another app is playing, or removes it again. */
    fun toggleSaved() {
        val playing = coordinator.state.value.external ?: return
        viewModelScope.launch { savedTracks.toggle(playing) }
    }
}

/** Null when there is nothing to show. [localPositionMs] is only used for DriveBeat's own queue. */
internal fun ActivePlayback.toUi(tracks: List<Track>, savedKeys: Set<String>, localPositionMs: Long): NowPlayingUi? =
    external?.toUi(
        isSaved = songKey(external.title, external.artist) in savedKeys,
        suggestLocal = suggestLocal && tracks.isNotEmpty(),
    )
        ?: local?.current?.let { item -> local.toUi(tracks.find { it.id == item.trackId }, localPositionMs) }

private fun ExternalPlayback.toUi(isSaved: Boolean, suggestLocal: Boolean) = NowPlayingUi(
    title = title,
    // Apps send the artist a moment after the title: leave the line empty instead of flashing "unknown".
    artist = artist.orEmpty(),
    sourceType = SourceType.EXTERNAL,
    sourceApp = appName,
    isPlaying = isPlaying,
    positionMs = position.at(SystemClock.elapsedRealtime(), isPlaying, durationMs),
    durationMs = durationMs,
    canPlayPause = canPlayPause,
    canPrevious = canPrevious,
    canNext = canNext,
    canSeek = canSeek,
    canShuffleRepeat = false,
    isFavorite = false,
    isSaved = isSaved,
    suggestLocal = suggestLocal,
    artworkSeed = title.hashCode(),
    artwork = artwork,
)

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
