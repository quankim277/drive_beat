package com.drivebeat.player.playback.coordinator

import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.playback.external.ExternalPlayback
import com.drivebeat.player.playback.external.ExternalSessionController
import com.drivebeat.player.playback.local.LocalPlaybackController
import com.drivebeat.player.playback.local.LocalPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

/** What the player shows: [external] if set, else [local] if set, else nothing. */
data class ActivePlayback(
    val external: ExternalPlayback? = null,
    /** Set only while DriveBeat's own queue is the active source and has a track. */
    val local: LocalPlaybackState? = null,
    val mode: PlaybackMode = PlaybackMode.SMART,
    /** The app shown has lost its Internet: the user may want to continue with local music. */
    val suggestLocal: Boolean = false,
) {
    val isEmpty get() = external == null && local == null
}

/**
 * Single source of truth for "what is playing", and the place every play/skip/seek button goes through.
 * It never stops one source for another (audio focus already does that) and never starts one by
 * itself: losing or regaining the network only changes what is offered.
 */
class PlaybackCoordinator(
    private val local: LocalPlaybackController,
    private val external: ExternalSessionController,
    connectivity: Flow<Connectivity>,
    mode: Flow<PlaybackMode>,
    scope: CoroutineScope,
) {
    private data class Step(val selection: SourceSelection = SourceSelection(), val playback: ActivePlayback = ActivePlayback())

    private class Input(
        val local: LocalPlaybackState,
        val sessions: List<ExternalPlayback>,
        val online: Boolean,
        val mode: PlaybackMode,
    )

    private val online = connectivity.map { it == Connectivity.ONLINE }.distinctUntilChanged()

    private val steps = combine(local.state, external.sessions, online, mode.distinctUntilChanged(), ::Input)
        .scan(Step()) { last, now ->
            val selection = last.selection.next(
                SourceSnapshot(
                    localHasQueue = now.local.current != null,
                    localPlaying = now.local.isPlaying,
                    external = now.sessions.map { SourceSnapshot.ExternalSource(it.packageName, it.isPlaying) },
                    mode = now.mode,
                    online = now.online,
                ),
            )
            val source = selection.active
            val app = (source as? PlaybackSource.External)?.let { s -> now.sessions.find { it.packageName == s.packageName } }
            val playback = ActivePlayback(
                external = app,
                local = now.local.takeIf { source == PlaybackSource.Local && it.current != null },
                mode = now.mode,
                suggestLocal = app != null && !now.online && now.mode == PlaybackMode.SMART,
            )
            Step(selection, playback)
        }

    val state: StateFlow<ActivePlayback> =
        steps.map { it.playback }.stateIn(scope, SharingStarted.Eagerly, ActivePlayback())

    private val app: String? get() = state.value.external?.packageName

    fun togglePlay() = app?.let(external::togglePlay) ?: local.togglePlay()
    fun next() = app?.let(external::next) ?: local.next()
    fun previous() = app?.let(external::previous) ?: local.previous()
    fun seekTo(positionMs: Long) = app?.let { external.seekTo(it, positionMs) } ?: local.seekTo(positionMs)

    /** Continues DriveBeat's own queue, or the library when it is empty; audio focus then pauses the other app. */
    fun playLocal() = local.resume()

    /** Opens the app that is playing; false when there is none or it has no screen. */
    fun openSourceApp(): Boolean = app?.let(external::openApp) ?: false
}
