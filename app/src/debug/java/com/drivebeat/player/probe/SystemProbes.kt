package com.drivebeat.player.probe

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** P7: default-network state, distinguishing "connected" from "internet validated". */
class NetworkProbe(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val _state = MutableStateFlow("unknown")
    val state: StateFlow<String> = _state.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = ProbeLog.log("P7", "default network available")
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = set(describe(caps))
        override fun onLost(network: Network) = set("NO NETWORK")
    }

    private fun set(s: String) {
        if (s == _state.value) return
        _state.value = s
        ProbeLog.log("P7", "network: $s")
    }

    fun start() {
        cm.registerDefaultNetworkCallback(callback)
        if (cm.activeNetwork == null) set("NO NETWORK")
    }

    fun stop() {
        runCatching { cm.unregisterNetworkCallback(callback) }
    }

    private fun describe(c: NetworkCapabilities): String {
        val transports = buildList {
            if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("WIFI")
            if (c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("CELLULAR")
            if (c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("ETHERNET")
            if (c.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add("BLUETOOTH")
            if (c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
        }.joinToString("+").ifEmpty { "OTHER" }
        val internet = c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val captive = c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        val metered = !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return "$transports · internet=$internet · ${if (validated) "VALIDATED" else "NOT validated"}" +
            (if (captive) " · CAPTIVE" else "") + (if (metered) " · metered" else "")
    }
}

/** P6: storage volumes, MediaStore visibility and SAF persistable permissions. */
object StorageProbe {
    fun logVolumes(context: Context) {
        val sm = context.getSystemService(StorageManager::class.java)
        sm.storageVolumes.forEach { v ->
            val msName = if (Build.VERSION.SDK_INT >= 30) v.mediaStoreVolumeName else "?"
            ProbeLog.log(
                "P6",
                "volume '${v.getDescription(context)}' state=${v.state} removable=${v.isRemovable} " +
                    "primary=${v.isPrimary} emulated=${v.isEmulated} mediaStore=$msName",
            )
        }
        val names = if (Build.VERSION.SDK_INT >= 29) MediaStore.getExternalVolumeNames(context) else setOf("external")
        names.forEach { name ->
            val uri = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(name)
            else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val count = runCatching {
                context.contentResolver.query(uri, arrayOf(MediaStore.Audio.Media._ID), null, null, null)
                    ?.use { it.count } ?: -1
            }.getOrElse { -2 }
            ProbeLog.log("P6", "MediaStore audio on '$name': $count items (readAudio=${PermissionSnapshot.read(context).readAudio})")
        }
    }

    fun onTreePicked(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.onFailure { ProbeLog.log("P6", "takePersistableUriPermission failed: ${it.message}") }
        ProbeLog.log("P6", "SAF tree picked: authority=${uri.authority} ${describeTree(context, uri)}")
    }

    fun logPersisted(context: Context) {
        val perms = context.contentResolver.persistedUriPermissions
        if (perms.isEmpty()) ProbeLog.log("P6", "no persisted URI permissions")
        perms.forEach { p ->
            ProbeLog.log("P6", "persisted: authority=${p.uri.authority} read=${p.isReadPermission} ${describeTree(context, p.uri)}")
        }
    }

    private fun describeTree(context: Context, tree: Uri): String = runCatching {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        context.contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)
            ?.use { c ->
                var audio = 0
                while (c.moveToNext()) if (c.getString(0)?.startsWith("audio/") == true) audio++
                "readable: children=${c.count} audioFiles=$audio"
            } ?: "query returned null"
    }.getOrElse { "NOT readable: ${it.javaClass.simpleName}" }
}

data class PermissionSnapshot(
    val overlay: Boolean,
    val notificationAccess: Boolean,
    val postNotifications: Boolean,
    val readAudio: Boolean,
) {
    val summary: String
        get() = "overlay=${yn(overlay)}  notifAccess=${yn(notificationAccess)}  " +
            "postNotif=${yn(postNotifications)}  readAudio=${yn(readAudio)}"

    private fun yn(b: Boolean) = if (b) "YES" else "no"

    companion object {
        fun read(c: Context): PermissionSnapshot {
            fun granted(p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED
            return PermissionSnapshot(
                overlay = Settings.canDrawOverlays(c),
                notificationAccess = NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName),
                postNotifications = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS),
                readAudio = if (Build.VERSION.SDK_INT >= 33) granted(Manifest.permission.READ_MEDIA_AUDIO)
                else granted(Manifest.permission.READ_EXTERNAL_STORAGE),
            )
        }
    }
}

/** P5: is BOOT_COMPLETED delivered, how long after boot, and can we start an FGS from it? */
class ProbeBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ProbeLog.init(context)
        ProbeLog.log("P5", "${intent.action} received, ${SystemClock.elapsedRealtime() / 1000}s after boot")
        if (ProbePrefs.overlayOnBoot(context)) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, OverlayProbeService::class.java))
            }.onSuccess { ProbeLog.log("P5", "overlay service start requested from boot") }
                .onFailure { ProbeLog.log("P5", "overlay start from boot FAILED: ${it.javaClass.simpleName}: ${it.message}") }
        }
    }
}
