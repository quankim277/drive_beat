package com.drivebeat.player.playback.coordinator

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
 * [lastPlayed] is remembered so that pausing never makes the screen jump to a different source.
 */
data class SourceSelection(
    val active: PlaybackSource = PlaybackSource.Local,
    val lastPlayed: PlaybackSource? = null,
    val playing: List<PlaybackSource> = emptyList(),
)

/**
 * 1. A source that just started playing wins; otherwise one that is still playing.
 * 2. Nothing plays: the source that played last, as long as it still exists.
 * 3. Nothing has played yet: a paused app comes before DriveBeat's own queue.
 * Only decides what is shown; it never starts or stops anything.
 */
fun SourceSelection.next(now: SourceSnapshot): SourceSelection {
    val nowPlaying = now.playing
    val audible = (nowPlaying - playing.toSet()).firstOrNull()
        ?: active.takeIf { it in nowPlaying }
        ?: nowPlaying.firstOrNull()
    val next = audible
        ?: lastPlayed?.takeIf(now::has)
        ?: active.takeIf { it is PlaybackSource.External && now.has(it) }
        ?: now.external.firstOrNull()?.let { PlaybackSource.External(it.packageName) }
        ?: PlaybackSource.Local
    return SourceSelection(next, audible ?: lastPlayed, nowPlaying)
}
