package com.drivebeat.player.playback.external

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.drivebeat.player.core.format.cleanTag
import com.drivebeat.player.service.MediaListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Watches and controls the media sessions of other apps. Needs Notification Access, which the user
 * can grant or revoke at any time: call [refreshAccess] whenever that may have happened.
 * Main thread only.
 */
class ExternalSessionController(private val context: Context) {
    private class Tracked(val controller: MediaController, val callback: MediaController.Callback) {
        /** Kept while the app reports an empty title, which happens between two tracks. */
        var metadata: MediaMetadata? = null
        var state: PlaybackState? = null
            set(value) {
                field = value
                gap.onState(value?.state ?: PlaybackState.STATE_NONE, SystemClock.elapsedRealtime())
            }
        val gap = TrackGap()
    }

    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(context, MediaListenerService::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val appNames = HashMap<String, String>()

    /** In system order: the app that played last comes first. */
    private val tracked = LinkedHashMap<MediaSession.Token, Tracked>()
    private var listening = false
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { onSessions(it.orEmpty()) }

    private val _sessions = MutableStateFlow<List<ExternalPlayback>>(emptyList())
    /** At most one entry per app. */
    val sessions: StateFlow<List<ExternalPlayback>> = _sessions.asStateFlow()

    private val _hasAccess = MutableStateFlow(false)
    val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

    fun refreshAccess() {
        try {
            val active = manager.getActiveSessions(component)
            if (!listening) {
                manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
                listening = true
            }
            _hasAccess.value = true
            onSessions(active)
        } catch (_: SecurityException) {
            if (listening) manager.removeOnActiveSessionsChangedListener(sessionsListener)
            listening = false
            _hasAccess.value = false
            onSessions(emptyList())
        }
    }

    fun togglePlay(packageName: String) = command(packageName) { entry, playback ->
        val controls = entry.controller.transportControls
        when {
            !playback.canPlayPause -> Unit
            playback.isPlaying -> controls.pause()
            else -> controls.play()
        }
    }

    fun next(packageName: String) = command(packageName) { entry, playback ->
        if (playback.canNext) entry.controller.transportControls.skipToNext()
    }

    fun previous(packageName: String) = command(packageName) { entry, playback ->
        if (playback.canPrevious) entry.controller.transportControls.skipToPrevious()
    }

    fun seekTo(packageName: String, positionMs: Long) = command(packageName) { entry, playback ->
        if (playback.canSeek) entry.controller.transportControls.seekTo(positionMs)
    }

    /** False when the app has no screen to open. */
    fun openApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    private fun command(packageName: String, block: (Tracked, ExternalPlayback) -> Unit) {
        val (entry, playback) = playbacks().find { it.second.packageName == packageName } ?: return
        runCatching { block(entry, playback) }.onFailure { Log.w(TAG, "Command refused by $packageName", it) }
    }

    private fun onSessions(controllers: List<MediaController>) {
        val others = controllers.filter { it.packageName != context.packageName }
        val old = LinkedHashMap(tracked)
        tracked.clear()
        others.forEach { tracked[it.sessionToken] = old.remove(it.sessionToken) ?: track(it) }
        old.values.forEach { it.controller.unregisterCallback(it.callback) }
        publish()
    }

    private fun track(controller: MediaController): Tracked {
        lateinit var entry: Tracked
        val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) {
                if (metadata?.title() != null) entry.metadata = metadata
                publish()
            }

            override fun onPlaybackStateChanged(state: PlaybackState?) {
                entry.state = state
                publish()
            }

            override fun onSessionDestroyed() {
                tracked.remove(controller.sessionToken)
                publish()
            }
        }
        entry = Tracked(controller, callback)
        entry.metadata = controller.metadata
        entry.state = controller.playbackState
        controller.registerCallback(callback, handler)
        return entry
    }

    private val publishLater = Runnable(::publish)

    private fun publish() {
        _sessions.value = playbacks().map { it.second }
        // No callback comes when a gap turns out to be the end, so look again by then.
        handler.removeCallbacks(publishLater)
        val now = SystemClock.elapsedRealtime()
        if (tracked.values.any { it.gap.isOpen(now) }) handler.postDelayed(publishLater, TrackGap.MAX_MS)
    }

    /** One session per app, preferring the one that plays: some apps keep several. */
    private fun playbacks(): List<Pair<Tracked, ExternalPlayback>> =
        tracked.values.mapNotNull { entry -> entry.toPlayback()?.let { entry to it } }
            .sortedByDescending { it.second.isPlaying }
            .distinctBy { it.second.packageName }

    private fun Tracked.toPlayback(): ExternalPlayback? {
        val state = state ?: return null
        val now = SystemClock.elapsedRealtime()
        if (!gap.isShown(now)) return null
        val metadata = metadata ?: return null
        val title = metadata.title() ?: return null
        return ExternalPlayback(
            packageName = controller.packageName,
            appName = appName(controller.packageName),
            title = title,
            artist = metadata.text(MediaMetadata.METADATA_KEY_ARTIST) ?: metadata.text(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            album = metadata.text(MediaMetadata.METADATA_KEY_ALBUM),
            durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),
            artwork = ArtKeys.firstNotNullOfOrNull(metadata::getBitmap),
            mediaId = metadata.text(MediaMetadata.METADATA_KEY_MEDIA_ID),
            mediaUrl = metadata.text(MediaMetadata.METADATA_KEY_MEDIA_URI),
            isPlaying = gap.isPlaying(now),
            actions = state.actions,
            // While buffering the clock stands still.
            position = PositionReport(
                state.position, state.lastPositionUpdateTime,
                if (state.state == PlaybackState.STATE_PLAYING) state.playbackSpeed else 0f,
            ),
        )
    }

    private fun appName(packageName: String) = appNames.getOrPut(packageName) {
        runCatching {
            val packages = context.packageManager
            packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
    }

    private fun MediaMetadata.title() = text(MediaMetadata.METADATA_KEY_TITLE) ?: text(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
    private fun MediaMetadata.text(key: String) = cleanTag(getText(key)?.toString())

    private companion object {
        const val TAG = "ExternalSessions"
        val ArtKeys = listOf(
            MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON,
        )
    }
}
