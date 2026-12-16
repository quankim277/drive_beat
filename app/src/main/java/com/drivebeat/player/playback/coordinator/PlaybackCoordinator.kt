package com.drivebeat.player.playback.coordinator

import com.drivebeat.player.playback.external.ExternalPlayback
import com.drivebeat.player.playback.external.ExternalSessionController
import com.drivebeat.player.playback.local.LocalPlaybackController
import com.drivebeat.player.playback.local.LocalPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

/** [external] is null while DriveBeat's own queue is the active source. */
data class ActivePlayback(val local: LocalPlaybackState = LocalPlaybackState(), val external: ExternalPlayback? = null)

/**
 * Single source of truth for "what is playing", and the place every play/skip/seek button goes through.
 * It never stops one source for another: audio focus already does that.
 */
class PlaybackCoordinator(
    private val local: LocalPlaybackController,
    private val external: ExternalSessionController,
    scope: CoroutineScope,
) {
    private data class Step(val selection: SourceSelection = SourceSelection(), val playback: ActivePlayback = ActivePlayback())

    private val steps = combine(local.state, external.sessions, ::Pair)
        .scan(Step()) { last, (localState, sessions) ->
            val selection = last.selection.next(
                SourceSnapshot(
                    localHasQueue = localState.current != null,
                    localPlaying = localState.isPlaying,
                    external = sessions.map { SourceSnapshot.ExternalSource(it.packageName, it.isPlaying) },
                ),
            )
            val source = selection.active as? PlaybackSource.External
            Step(selection, ActivePlayback(localState, sessions.find { it.packageName == source?.packageName }))
        }

    val state: StateFlow<ActivePlayback> =
        steps.map { it.playback }.stateIn(scope, SharingStarted.Eagerly, ActivePlayback())

    private val app: String? get() = state.value.external?.packageName

    fun togglePlay() = app?.let(external::togglePlay) ?: local.togglePlay()
    fun next() = app?.let(external::next) ?: local.next()
    fun previous() = app?.let(external::previous) ?: local.previous()
    fun seekTo(positionMs: Long) = app?.let { external.seekTo(it, positionMs) } ?: local.seekTo(positionMs)

    /** Opens the app that is playing; false when there is none or it has no screen. */
    fun openSourceApp(): Boolean = app?.let(external::openApp) ?: false
}
