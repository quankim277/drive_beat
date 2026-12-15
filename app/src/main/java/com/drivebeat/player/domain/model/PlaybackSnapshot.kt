package com.drivebeat.player.domain.model

/** What was playing when the app last ran; enough to continue after a reboot or a power cut. */
data class PlaybackSnapshot(
    val trackIds: List<Long>,
    val currentTrackId: Long,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeat: RepeatMode,
)

data class StartPoint(val index: Int, val positionMs: Long)

/**
 * Where to resume once files that disappeared were dropped, leaving [playableIds]. Falls back to the
 * next surviving track of the old queue when the current one is gone.
 */
fun PlaybackSnapshot.startPoint(playableIds: List<Long>): StartPoint {
    if (playableIds.getOrNull(index) == currentTrackId) return StartPoint(index, positionMs)
    playableIds.indexOf(currentTrackId).takeIf { it >= 0 }?.let { return StartPoint(it, positionMs) }
    val playable = playableIds.toSet()
    val next = trackIds.drop(index + 1).firstOrNull { it in playable }
    return StartPoint(if (next == null) 0 else playableIds.indexOf(next), 0)
}
