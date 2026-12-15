package com.drivebeat.player.probe

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Only exists so the user can grant Notification Access; required by getActiveSessions(). */
class ProbeNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        ProbeLog.init(this)
        ProbeLog.log("P2", "NotificationListener connected")
    }

    override fun onListenerDisconnected() {
        ProbeLog.log("P2", "NotificationListener disconnected")
    }
}

/** P2: observe and control other apps' media sessions (YouTube ReVanced, Zing MP3, ...). */
class SessionsProbe(private val context: Context) {

    data class Info(
        val token: MediaSession.Token,
        val pkg: String,
        val state: Int?,
        val actions: Long,
        val positionMs: Long,
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationMs: Long,
        val artSize: String?,
        val hasArtUri: Boolean,
    )

    private class Tracked(val controller: MediaController, val callback: MediaController.Callback) {
        var lastState: Int? = null
        var lastTitle: String? = null
    }

    private val msm = context.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(context, ProbeNotificationListener::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val tracked = LinkedHashMap<MediaSession.Token, Tracked>()
    private var order: List<MediaSession.Token> = emptyList()
    private var listening = false

    private val _sessions = MutableStateFlow<List<Info>>(emptyList())
    val sessions: StateFlow<List<Info>> = _sessions.asStateFlow()
    private val _granted = MutableStateFlow(false)
    val granted: StateFlow<Boolean> = _granted.asStateFlow()

    private val activeListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        onSessions(list.orEmpty())
    }

    fun start() {
        if (listening) {
            refresh(); return
        }
        try {
            msm.addOnActiveSessionsChangedListener(activeListener, component, handler)
            listening = true
            _granted.value = true
            ProbeLog.log("P2", "active-session listener registered")
            onSessions(msm.getActiveSessions(component))
        } catch (e: SecurityException) {
            _granted.value = false
            ProbeLog.log("P2", "no Notification Access (${e.javaClass.simpleName})")
        }
    }

    fun stop() {
        if (listening) msm.removeOnActiveSessionsChangedListener(activeListener)
        listening = false
        tracked.values.forEach { it.controller.unregisterCallback(it.callback) }
        tracked.clear()
    }

    private fun onSessions(list: List<MediaController>) {
        val tokens = list.map { it.sessionToken }
        tracked.keys.filter { it !in tokens }.forEach { token ->
            tracked.remove(token)?.let {
                it.controller.unregisterCallback(it.callback)
                ProbeLog.log("P2", "session removed ${it.controller.packageName}")
            }
        }
        list.forEach { c ->
            if (c.sessionToken in tracked) return@forEach
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = onChanged(c.sessionToken)
                override fun onMetadataChanged(metadata: MediaMetadata?) = onChanged(c.sessionToken)
                override fun onSessionDestroyed() {
                    ProbeLog.log("P2", "session destroyed ${c.packageName}")
                    refresh()
                }
            }
            c.registerCallback(cb, handler)
            tracked[c.sessionToken] = Tracked(c, cb)
            ProbeLog.log("P2", "session added ${c.packageName}: ${c.toInfo().summary()}")
        }
        order = tokens
        refresh()
    }

    private fun onChanged(token: MediaSession.Token) {
        val t = tracked[token] ?: return
        val info = t.controller.toInfo()
        if (info.state != t.lastState) {
            ProbeLog.log("P2", "${info.pkg} state ${stateName(t.lastState)} -> ${stateName(info.state)}")
            t.lastState = info.state
        }
        if (info.title != t.lastTitle) {
            ProbeLog.log("P2", "${info.pkg} now: ${info.title} — ${info.artist} (art=${info.artSize ?: "none"})")
            t.lastTitle = info.title
        }
        refresh()
    }

    fun refresh() {
        _sessions.value = order.mapNotNull { tracked[it]?.controller?.toInfo() }
    }

    fun prev(token: MediaSession.Token) = command(token, "skipToPrevious") { it.skipToPrevious() }
    fun next(token: MediaSession.Token) = command(token, "skipToNext") { it.skipToNext() }
    fun playPause(token: MediaSession.Token) {
        val playing = tracked[token]?.controller?.playbackState?.state == PlaybackState.STATE_PLAYING
        if (playing) command(token, "pause") { it.pause() } else command(token, "play") { it.play() }
    }

    private fun command(token: MediaSession.Token, name: String, block: (MediaController.TransportControls) -> Unit) {
        val c = tracked[token]?.controller ?: return
        ProbeLog.log("P2", "-> ${c.packageName}.$name()")
        runCatching { block(c.transportControls) }
            .onFailure { ProbeLog.log("P2", "command failed: ${it.javaClass.simpleName}: ${it.message}") }
    }

    fun logDetails(token: MediaSession.Token) {
        val c = tracked[token]?.controller ?: return
        val md = c.metadata
        val keys = md?.keySet()?.sorted()?.joinToString(",") ?: "null"
        val custom = c.playbackState?.customActions?.joinToString(",") { it.name.toString() } ?: "-"
        val pi = c.playbackInfo
        ProbeLog.log(
            "P2",
            "DETAILS ${c.packageName} tag=${if (Build.VERSION.SDK_INT >= 30) c.tag else "?"} flags=${c.flags} rating=${c.ratingType} " +
                "metadataKeys=[$keys] customActions=[$custom] queue=${c.queue?.size ?: 0} " +
                "playbackType=${pi?.playbackType} vol=${pi?.currentVolume}/${pi?.maxVolume} " +
                "extras=${c.extras?.keySet()?.joinToString(",") ?: "-"}",
        )
    }

    private fun MediaController.toInfo(): Info {
        val md = metadata
        val art: Bitmap? = md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val artUri = listOf(
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
        ).any { !md?.getString(it).isNullOrEmpty() }
        val ps = playbackState
        return Info(
            token = sessionToken,
            pkg = packageName,
            state = ps?.state,
            actions = ps?.actions ?: 0L,
            positionMs = ps?.position ?: 0L,
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE),
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM),
            durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            artSize = art?.let { "${it.width}x${it.height}" },
            hasArtUri = artUri,
        )
    }

    private fun Info.summary() =
        "${stateName(state)} '$title' — '$artist' album='$album' dur=${durationMs / 1000}s " +
            "art=${artSize ?: "none"} artUri=$hasArtUri actions=[${actionNames(actions)}]"
}
