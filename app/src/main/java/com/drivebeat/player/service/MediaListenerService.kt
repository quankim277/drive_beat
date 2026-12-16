package com.drivebeat.player.service

import android.service.notification.NotificationListenerService
import com.drivebeat.player.DriveBeatApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android only shows the media sessions of other apps to notification listeners, so this has to exist.
 * It never looks at notifications; the manifest also asks the system not to deliver any.
 * The system binds it early after a reboot and again after a crash, so it also brings DriveBeat back.
 */
class MediaListenerService : NotificationListenerService() {
    private val sessions get() = (application as DriveBeatApp).container.externalSessions

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onListenerConnected() {
        sessions.refreshAccess()
        scope.launch { StartupRestore.run(this@MediaListenerService) }
    }

    override fun onListenerDisconnected() = sessions.refreshAccess()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
