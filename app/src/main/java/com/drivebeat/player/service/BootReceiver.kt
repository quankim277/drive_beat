package com.drivebeat.player.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Restores DriveBeat after a reboot when Notification Access is off; otherwise [MediaListenerService] was faster. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                StartupRestore.run(context)
            } finally {
                pending.finish()
            }
        }
    }
}
