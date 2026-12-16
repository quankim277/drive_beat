package com.drivebeat.player.playback.external

import com.drivebeat.player.domain.model.PlaybackMode

/** The last song heard in another app. */
data class LastHeard(val packageName: String, val appName: String, val title: String, val artist: String?)

/** Suggests going on with what another app was playing before the box was switched off. */
data class ResumeOffer(
    val song: LastHeard,
    /** The user linked this song to a file on the device: no app and no Internet needed. */
    val linkedTrackId: Long? = null,
)

/**
 * Null when there is nothing to suggest. Apps can only be opened, not resumed in the background, so this
 * stays a suggestion the driver may ignore.
 * [online] must have been stable for a while; [otherAppSeen] means a music app is already there to control.
 */
fun resumeOffer(
    last: LastHeard?,
    linkedTrackId: Long?,
    mode: PlaybackMode,
    online: Boolean,
    otherAppSeen: Boolean,
): ResumeOffer? = when {
    last == null || otherAppSeen || mode == PlaybackMode.OFFLINE_ONLY -> null
    linkedTrackId != null && mode == PlaybackMode.SMART -> ResumeOffer(last, linkedTrackId)
    online -> ResumeOffer(last)
    else -> null
}
