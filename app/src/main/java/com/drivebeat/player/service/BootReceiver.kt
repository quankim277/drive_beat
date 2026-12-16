package com.drivebeat.player.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import com.drivebeat.player.DriveBeatApp
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.feature.overlay.OverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** After a reboot: brings back the floating bubble, and the music when the user turned autoplay on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val container = (context.applicationContext as DriveBeatApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val settings = container.settings.settings.first()
                if (settings.overlayEnabled) OverlayService.start(context)
                // This broadcast can arrive minutes after boot: never talk over music already started elsewhere.
                val busy = context.getSystemService(AudioManager::class.java).isMusicActive
                if (!busy && settings.autoplayOnBoot && settings.mode != PlaybackMode.EXTERNAL_CONTROL) {
                    container.localPlayback.resume()
                    // Stay alive until the foreground service has taken over.
                    withTimeoutOrNull(8_000) { container.localPlayback.state.first { it.isPlaying } }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
