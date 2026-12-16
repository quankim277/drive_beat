package com.drivebeat.player.playback.external

import android.graphics.Bitmap
import android.media.session.PlaybackState

/** What another app (YouTube, Zing MP3...) says about its playback. Never includes audio or a file. */
data class ExternalPlayback(
    val packageName: String,
    val appName: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val artwork: Bitmap?,
    val mediaId: String?,
    val mediaUrl: String?,
    val isPlaying: Boolean,
    /** Bit mask of PlaybackState.ACTION_*: the only commands this session accepts. */
    val actions: Long,
    val position: PositionReport,
) {
    val canPlayPause get() = supports(PlaybackState.ACTION_PLAY_PAUSE) ||
        supports(if (isPlaying) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY)
    val canPrevious get() = supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS)
    val canNext get() = supports(PlaybackState.ACTION_SKIP_TO_NEXT)
    val canSeek get() = durationMs > 0 && supports(PlaybackState.ACTION_SEEK_TO)

    private fun supports(action: Long) = actions and action != 0L
}

/** Sessions report their position only now and then; in between it has to be calculated. */
data class PositionReport(val positionMs: Long, val reportedAt: Long, val speed: Float) {
    /** [now] and [reportedAt] are SystemClock.elapsedRealtime values. */
    fun at(now: Long, isPlaying: Boolean, durationMs: Long): Long {
        val moved = if (isPlaying && reportedAt > 0) ((now - reportedAt) * speed).toLong() else 0L
        val position = (positionMs + moved).coerceAtLeast(0)
        return if (durationMs > 0) position.coerceAtMost(durationMs) else position
    }
}

/** Between two tracks apps report buffering or skipping; showing "paused" for that moment would flicker. */
fun isPlayingState(state: Int): Boolean = when (state) {
    PlaybackState.STATE_PLAYING,
    PlaybackState.STATE_BUFFERING,
    PlaybackState.STATE_CONNECTING,
    PlaybackState.STATE_FAST_FORWARDING,
    PlaybackState.STATE_REWINDING,
    PlaybackState.STATE_SKIPPING_TO_NEXT,
    PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
    PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
    -> true
    else -> false
}

/**
 * Bridges the gap between two tracks. YouTube reports STOPPED and then NONE for about two seconds on
 * every skip, longer on a slow network; taken literally, that looks like the app was closed.
 * Times are SystemClock.elapsedRealtime values.
 */
class TrackGap {
    private var state = PlaybackState.STATE_NONE
    private var gapSince: Long? = null
    private var wasPlaying = false
    private var wasShown = false

    fun onState(newState: Int, now: Long) {
        state = newState
        if (newState == PlaybackState.STATE_STOPPED || newState == PlaybackState.STATE_NONE) {
            if (gapSince == null) gapSince = now
        } else {
            gapSince = null
            wasPlaying = isPlayingState(newState)
        }
        if (newState != PlaybackState.STATE_NONE) wasShown = true
    }

    fun isOpen(now: Long) = gapSince?.let { now - it < MAX_MS } == true

    /** False once the app really has nothing to play. */
    fun isShown(now: Long) = state != PlaybackState.STATE_NONE || (wasShown && isOpen(now))

    fun isPlaying(now: Long) = isPlayingState(state) || (wasPlaying && isOpen(now))

    companion object {
        const val MAX_MS = 10_000L
    }
}
