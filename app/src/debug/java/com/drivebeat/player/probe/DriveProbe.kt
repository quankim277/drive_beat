package com.drivebeat.player.probe

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.drivebeat.player.DriveBeatApp
import com.drivebeat.player.data.drive.DriveClient
import com.drivebeat.player.data.drive.DriveException
import com.drivebeat.player.data.drive.DriveFolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/**
 * Phase 7a Drive sync, driven from adb before the real screens exist (see tools/drive-probe.ps1):
 * `adb shell am broadcast -n com.drivebeat.player/.probe.DriveProbe --es do key|folders|use|sync|status|reset [--es id <folderId>]`
 * Output: `adb logcat -s DBDrive`. Debug builds only; it logs folder and file names.
 */
class DriveProbe : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as DriveBeatApp).container
        val config = container.driveConfig
        val sync = container.driveSync
        val what = intent.getStringExtra("do")
        val id = intent.getStringExtra("id")
        scope.launch {
            try {
                when (what) {
                    // tools/drive-probe.ps1 copies the key here with run-as; it is moved into no_backup at once.
                    "key" -> {
                        val staged = File(context.filesDir, "drive-key-import.json")
                        val email = try { config.importKey(staged.readText()) } finally { staged.delete() }
                        log("key ok: $email")
                    }
                    "folders" -> {
                        val client = DriveClient(config.loadKey() ?: return@launch log("no key"))
                        val folders = client.sharedFolders()
                        log("shared folders: ${folders.size}")
                        folders.forEach { log("  ${it.id}  ${it.name}") }
                    }
                    "use" -> {
                        val client = DriveClient(config.loadKey() ?: return@launch log("no key"))
                        val folder: DriveFolder = client.folder(id ?: return@launch log("missing --es id"))
                        config.setFolder(folder)
                        log("folder set: ${folder.name}")
                    }
                    "sync" -> {
                        val started = System.currentTimeMillis()
                        val result = sync.run()
                        log("sync ${System.currentTimeMillis() - started} ms: $result")
                        status(sync.dir)
                    }
                    "status" -> {
                        log("key=${config.hasKey()} folder=${config.currentFolder()?.name} last=${sync.status.first().last}")
                        status(sync.dir)
                    }
                    "reset" -> {
                        sync.removeAll()
                        config.disconnect()
                        log("reset done")
                    }
                    else -> log("unknown do=$what")
                }
            } catch (e: DriveException) {
                log("failed: ${e.message}")
            } catch (e: Exception) {
                log("failed: $e")
            } finally {
                log("end")
            }
        }
    }

    private fun status(dir: File) {
        val files = dir.listFiles().orEmpty()
        val parts = files.filter { it.name.endsWith(".part") }
        log("on disk: ${files.size - parts.size} files ${files.sumOf { it.length() } / 1024} KB, ${parts.size} partial")
    }

    private fun log(msg: String) {
        Log.i(TAG, msg)
    }

    private companion object {
        const val TAG = "DBDrive"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
