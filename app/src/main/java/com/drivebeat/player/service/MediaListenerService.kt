package com.drivebeat.player.service

import android.service.notification.NotificationListenerService
import com.drivebeat.player.DriveBeatApp

/**
 * Android only shows the media sessions of other apps to notification listeners, so this has to exist.
 * It never looks at notifications; the manifest also asks the system not to deliver any.
 */
class MediaListenerService : NotificationListenerService() {
    private val sessions get() = (application as DriveBeatApp).container.externalSessions

    override fun onListenerConnected() = sessions.refreshAccess()
    override fun onListenerDisconnected() = sessions.refreshAccess()
}
