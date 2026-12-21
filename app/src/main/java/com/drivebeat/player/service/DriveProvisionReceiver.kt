package com.drivebeat.player.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Base64
import android.util.Log
import com.drivebeat.player.DriveBeatApp
import com.drivebeat.player.data.drive.DriveClient
import com.drivebeat.player.data.drive.DriveError
import com.drivebeat.player.data.drive.DriveException
import com.drivebeat.player.data.drive.DriveFolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives the Drive key (and optionally the folder) from the laptop at deploy time, so nothing
 * has to be picked on the box and the key never touches shared storage. Sent by tools/deploy.ps1:
 * `am broadcast -n com.drivebeat.player/.service.DriveProvisionReceiver --es key_b64 <base64 JSON> [--es folder <id>]`
 *
 * Only adb can send it: the manifest requires android.permission.DUMP, which no installed app holds.
 * The reply (result data) and the log never contain the key; they name only the outcome.
 */
class DriveProvisionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as DriveBeatApp).container
        val config = container.driveConfig
        val keyB64 = intent.getStringExtra(EXTRA_KEY)
        val folderId = intent.getStringExtra(EXTRA_FOLDER)?.trim()?.takeIf { it.isNotEmpty() }
        val pending = goAsync()
        scope.launch {
            val reply = try {
                if (keyB64 != null) {
                    val json = String(Base64.decode(keyB64, Base64.DEFAULT), Charsets.UTF_8)
                    config.importKey(json)
                }
                val key = config.loadKey() ?: throw DriveException(DriveError.NOT_SET_UP)
                var folderNote = "folder unchanged"
                if (folderId != null) {
                    // Without network the name is filled in by the first sync.
                    val folder = runCatching { DriveClient(key).folder(folderId) }
                        .getOrElse { e -> if (e is DriveException && e.error != DriveError.NETWORK) throw e else DriveFolder(folderId, "") }
                    val changed = config.currentFolder()?.id != folder.id
                    config.setFolder(folder)
                    if (changed) container.driveSync.forgetLast()
                    folderNote = if (folder.name.isEmpty()) "folder set, name after first sync" else "folder set"
                }
                if (config.currentFolder() != null) container.driveSync.start()
                "ok: key for ${key.clientEmail}; $folderNote"
            } catch (e: DriveException) {
                "error: ${e.error}"
            } catch (e: IllegalArgumentException) {
                "error: key is not valid base64"
            }
            Log.i(TAG, reply)
            pending.resultData = reply
            pending.finish()
        }
    }

    private companion object {
        const val TAG = "DBDrive"
        const val EXTRA_KEY = "key_b64"
        const val EXTRA_FOLDER = "folder"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
