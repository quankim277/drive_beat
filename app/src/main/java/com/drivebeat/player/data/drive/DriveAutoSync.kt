package com.drivebeat.player.data.drive

import android.content.Context
import android.net.ConnectivityManager
import com.drivebeat.player.domain.model.Connectivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Runs [DriveSync] on its own while the network is up, at most every [AUTO_SYNC_INTERVAL_MS]. */
class DriveAutoSync(
    context: Context,
    private val config: DriveConfig,
    private val sync: DriveSync,
    private val connectivity: Flow<Connectivity>,
    private val scope: CoroutineScope,
) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start() {
        scope.launch {
            combine(connectivity, config.autoMode, config.folder) { net, mode, folder -> Triple(net, mode, folder != null) }
                .distinctUntilChanged()
                .collectLatest { (net, mode, configured) ->
                    if (net != Connectivity.ONLINE || !configured) return@collectLatest
                    // A hotspot that just connected often drops again within seconds.
                    delay(STABLE_NETWORK_MS)
                    while (true) {
                        val metered = runCatching { manager.isActiveNetworkMetered }.getOrDefault(true)
                        if (shouldAutoSync(mode, metered, sync.status.value, System.currentTimeMillis())) sync.start()
                        delay(CHECK_EVERY_MS)
                    }
                }
        }
    }

    private companion object {
        const val STABLE_NETWORK_MS = 10_000L
        const val CHECK_EVERY_MS = 5 * 60_000L
    }
}

const val AUTO_SYNC_INTERVAL_MS = 30 * 60_000L

/** Pure rule behind [DriveAutoSync]; the caller has already checked that the network is validated. */
fun shouldAutoSync(mode: DriveAutoMode, metered: Boolean, status: SyncStatus, nowMs: Long): Boolean {
    if (status.running) return false
    when (mode) {
        DriveAutoMode.OFF -> return false
        DriveAutoMode.UNMETERED -> if (metered) return false
        DriveAutoMode.ALWAYS -> Unit
    }
    val last = status.last?.finishedAtMs ?: return true
    // The box clock can jump backwards after power-on: treat that as due too.
    return nowMs - last >= AUTO_SYNC_INTERVAL_MS || nowMs < last
}
