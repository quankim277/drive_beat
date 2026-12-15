package com.drivebeat.player.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.drivebeat.player.data.mock.MockData
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.domain.model.PlayerSource
import com.drivebeat.player.domain.model.RepeatMode
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.domain.model.Track
import com.drivebeat.player.feature.player.NowPlayingUi

/**
 * Phase 1 UI-only state holder driving every screen with mock data.
 * Phase 2+ replaces this with ViewModels backed by PlaybackCoordinator + repositories.
 */
@Stable
class AppState {
    var connectivity by mutableStateOf(Connectivity.ONLINE)
    /** Simulated origin of the current track (set from Settings > Simulation). */
    var source by mutableStateOf(PlayerSource.LOCAL)
    var mode by mutableStateOf(PlaybackMode.SMART)
        private set
    var autoplayOnBoot by mutableStateOf(false)
    var overlayEnabled by mutableStateOf(true)
    var overlayCollapseSec by mutableIntStateOf(7)

    var isPlaying by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(RepeatMode.OFF)
    var current: Track by mutableStateOf(MockData.tracks.first())
        private set
    var positionMs by mutableLongStateOf(72_000L)
    val favorites = mutableStateListOf(2L, 4L, 7L)

    val nowPlaying: NowPlayingUi
        get() = external?.let { e ->
            NowPlayingUi(
                title = e.title, artist = e.artist, sourceType = SourceType.EXTERNAL, sourceApp = e.appName,
                isPlaying = isPlaying, positionMs = positionMs.coerceAtMost(e.durationMs), durationMs = e.durationMs,
                canPrevious = e.canPrevious, canNext = true, canSeek = e.canSeek,
                canShuffleRepeat = false, isFavorite = false, artworkSeed = e.title.hashCode(),
            )
        } ?: NowPlayingUi(
            title = current.title, artist = current.artist, sourceType = current.sourceType, sourceApp = null,
            isPlaying = isPlaying, positionMs = positionMs.coerceAtMost(current.durationMs),
            durationMs = current.durationMs, canPrevious = true, canNext = true, canSeek = true,
            canShuffleRepeat = true, shuffle = shuffle, repeat = repeat,
            isFavorite = current.id in favorites, artworkSeed = current.id.toInt(),
            isOfflineReady = current.isOfflineReady,
        )

    private val external: MockData.ExternalNowPlaying?
        get() = when (source) {
            PlayerSource.LOCAL -> null
            PlayerSource.YOUTUBE -> MockData.externalYouTube
            PlayerSource.ZING -> MockData.externalZing
        }

    fun selectMode(m: PlaybackMode) {
        mode = m
        if (m == PlaybackMode.OFFLINE_ONLY) source = PlayerSource.LOCAL
    }

    fun play(track: Track) {
        source = PlayerSource.LOCAL
        current = track
        positionMs = 0
        isPlaying = true
    }

    fun togglePlay() { isPlaying = !isPlaying }

    fun skip(delta: Int) {
        if (source != PlayerSource.LOCAL) { positionMs = 0; return }
        val list = MockData.tracks
        val idx = (list.indexOf(current) + delta + list.size) % list.size
        current = list[idx]
        positionMs = 0
    }

    fun seekTo(ms: Long) { positionMs = ms }

    /** Called once per second while playing (mock progress). */
    fun tick() {
        val duration = nowPlaying.durationMs
        positionMs += 1000
        if (positionMs >= duration) {
            if (repeat == RepeatMode.ONE) positionMs = 0 else skip(+1)
        }
    }

    fun toggleFavorite() {
        if (source != PlayerSource.LOCAL) return
        if (!favorites.remove(current.id)) favorites.add(current.id)
    }

    fun cycleRepeat() {
        repeat = when (repeat) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }
}
