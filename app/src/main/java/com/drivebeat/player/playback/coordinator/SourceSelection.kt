package com.drivebeat.player.playback.coordinator

import com.drivebeat.player.domain.model.PlaybackMode

/** A place music can come from: DriveBeat's own queue, or another app. */
sealed interface PlaybackSource {
    data object Local : PlaybackSource
    data class External(val packageName: String) : PlaybackSource
}

/** Everything that can be controlled right now. [external] is in system order, most recent first. */
data class SourceSnapshot(
    val localHasQueue: Boolean,
    val localPlaying: Boolean,
    val external: List<ExternalSource> = emptyList(),
    val mode: PlaybackMode = PlaybackMode.SMART,
    val online: Boolean = true,
) {
    data class ExternalSource(val packageName: String, val isPlaying: Boolean)

    val playing: List<PlaybackSource>
        get() = external.filter { it.isPlaying }.map { PlaybackSource.External(it.packageName) } +
            listOfNotNull(PlaybackSource.Local.takeIf { localPlaying })

    fun has(source: PlaybackSource) = when (source) {
        PlaybackSource.Local -> localHasQueue
        is PlaybackSource.External -> external.any { it.packageName == source.packageName }
    }
}

/**
 * Which source the player shows and its buttons control.
 * [active] is null when there is nothing to show, which only happens in EXTERNAL_CONTROL mode.
 * [lastPlayed] is remembered so that pausing never makes the screen jump to a different source.
 */
data class SourceSelection(
    val active: PlaybackSource? = null,
    val lastPlayed: PlaybackSource? = null,
    val playing: List<PlaybackSource> = emptyList(),
    val mode: PlaybackMode = PlaybackMode.SMART,
)

/**
 * 1. A source that just started playing wins; otherwise one that is still playing.
 * 2. Nothing plays: the source that played last, as long as it still exists.
 * 3. Nothing has played yet: a paused app comes before DriveBeat's own queue, or after it without Internet.
 *
 * OFFLINE_ONLY leaves other apps out. EXTERNAL_CONTROL leaves the own queue out, unless the user
 * starts it from the library. Changing the mode forgets what played last.
 * Only decides what is shown; it never starts or stops anything.
 */
fun SourceSelection.next(now: SourceSnapshot): SourceSelection {
    val before = if (now.mode == mode) this else SourceSelection(playing = playing)
    val seen = if (now.mode == PlaybackMode.OFFLINE_ONLY) now.copy(external = emptyList()) else now
    val nowPlaying = seen.playing
    val audible = (nowPlaying - before.playing.toSet()).firstOrNull()
        ?: before.active?.takeIf { it in nowPlaying }
        ?: nowPlaying.firstOrNull()
    val next = audible ?: before.lastPlayed?.takeIf(seen::has) ?: before.idleSource(seen)
    return SourceSelection(next, audible ?: before.lastPlayed, nowPlaying, now.mode)
}

private fun SourceSelection.idleSource(now: SourceSnapshot): PlaybackSource? {
    val app = active?.takeIf { it is PlaybackSource.External && now.has(it) }
        ?: now.external.firstOrNull()?.let { PlaybackSource.External(it.packageName) }
    return when {
        now.mode == PlaybackMode.EXTERNAL_CONTROL -> app
        !now.online && now.localHasQueue -> PlaybackSource.Local
        else -> app ?: PlaybackSource.Local
    }
}
