package com.drivebeat.player.service

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import com.drivebeat.player.DriveBeatApp
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.feature.overlay.OverlayService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Brings DriveBeat back after a reboot. Two things trigger it: the notification listener, which the
 * system binds about 30 s after power-on, and BOOT_COMPLETED, which this box only delivers after 2 minutes.
 */
object StartupRestore {
    /** Later than this the process was restarted for another reason, such as an app update. */
    private const val BOOT_WINDOW_MS = 10 * 60_000L

    /** Call on the main thread. */
    suspend fun run(context: Context) {
        val container = (context.applicationContext as DriveBeatApp).container
        // Starts remembering what other apps play, even with the bubble turned off.
        container.resume
        val settings = container.settings.settings.first()
        if (settings.overlayEnabled) OverlayService.start(context)

        if (SystemClock.elapsedRealtime() > BOOT_WINDOW_MS) return
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        // Music starts at most once per boot, whichever trigger comes first.
        if (!container.settings.claimBoot(boot)) return
        // Never talk over music already started elsewhere.
        val busy = context.getSystemService(AudioManager::class.java).isMusicActive
        if (busy || !settings.autoplayOnBoot || settings.mode == PlaybackMode.EXTERNAL_CONTROL) return
        container.localPlayback.resume()
        // Stay alive until the foreground service has taken over.
        withTimeoutOrNull(8_000) { container.localPlayback.state.first { it.isPlaying } }
    }
}
