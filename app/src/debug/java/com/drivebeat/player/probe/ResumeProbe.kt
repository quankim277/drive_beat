package com.drivebeat.player.probe

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaDescription
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Bundle
import android.service.media.MediaBrowserService
import android.util.Log
import android.view.KeyEvent
import com.drivebeat.player.service.MediaListenerService

/**
 * Can a music app that is not running be told to continue? Driven from adb:
 * `adb shell am broadcast -n com.drivebeat.player/.probe.ResumeProbe --es do dump|key|browse|play --es to <package/class>`
 * Output: `adb logcat -s DBResume`.
 */
class ResumeProbe : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val target = intent.getStringExtra("to")?.let(ComponentName::unflattenFromString)
        when (val what = intent.getStringExtra("do")) {
            "dump" -> dump(app)
            "key" -> sendPlayKey(app, target ?: return)
            "browse", "play" -> connect(app, target ?: return, play = what == "play", recent = !intent.getBooleanExtra("full", false))
        }
    }

    private fun dump(context: Context) {
        context.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(context, MediaListenerService::class.java))
            .filter { it.packageName != context.packageName }
            .forEach { log(describe(it)) }
    }

    private fun sendPlayKey(context: Context, receiver: ComponentName) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val key = Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(receiver).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY))
            runCatching { context.sendBroadcast(key) }.onFailure { log("key refused: $it") }
        }
        log("key sent to ${receiver.flattenToShortString()}")
    }

    private fun connect(context: Context, service: ComponentName, play: Boolean, recent: Boolean) {
        lateinit var browser: MediaBrowser
        val hints = if (recent) Bundle().apply { putBoolean(MediaBrowserService.BrowserRoot.EXTRA_RECENT, true) } else null
        browser = MediaBrowser(context, service, object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() {
                log("connected root=${browser.root} extras=${browser.extras?.keySet()}")
                val controller = MediaController(context, browser.sessionToken)
                log("right after connect: " + describe(controller))
                browser.subscribe(browser.root, object : MediaBrowser.SubscriptionCallback() {
                    override fun onChildrenLoaded(parentId: String, children: MutableList<MediaBrowser.MediaItem>) {
                        log("children=${children.size}: " + children.take(4).joinToString { "${text(it.description)} playable=${it.isPlayable}" })
                    }
                    override fun onError(parentId: String) = log("children error")
                })
                if (play) {
                    controller.transportControls.play()
                    log("play() sent")
                }
            }
            override fun onConnectionFailed() = log("connection refused by ${service.packageName}")
            override fun onConnectionSuspended() = log("connection suspended")
        }, hints).apply { connect() }
    }

    private fun text(d: MediaDescription) = "[id=${d.mediaId} title=${d.title} uri=${d.mediaUri}]"

    @Suppress("DEPRECATION")
    private fun describe(c: MediaController): String {
        val metadata = c.metadata
        val keys = metadata?.keySet().orEmpty().sorted().joinToString { key ->
            val value = runCatching { metadata?.getString(key) }.getOrNull() ?: runCatching { metadata?.getLong(key) }.getOrNull()
            "${key.substringAfterLast('.')}=${value.toString().take(120)}"
        }
        val state = c.playbackState
        val extras = c.extras?.let { b -> b.keySet().joinToString { "$it=${b.get(it).toString().take(80)}" } }
        val stateExtras = state?.extras?.let { b -> b.keySet().joinToString { "$it=${b.get(it).toString().take(80)}" } }
        return "${c.packageName} state=${state?.state} pos=${state?.position} actions=${state?.actions} {$keys} " +
            "queue=${c.queue?.size} ${c.queue?.take(2)?.joinToString { text(it.description) }} extras={$extras} stateExtras={$stateExtras}"
    }

    private fun log(line: String) = line.chunked(3500).forEach { Log.i("DBResume", it) }
}
