package com.drivebeat.player.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.drivebeat.player.domain.model.Connectivity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/** Default-network state. ONLINE needs VALIDATED: a hotspot without Internet reports NO_INTERNET. */
class ConnectivityMonitor(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    val state: Flow<Connectivity> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.toConnectivity())
            }

            override fun onLost(network: Network) {
                trySend(Connectivity.OFFLINE)
            }
        }
        trySend(manager.getNetworkCapabilities(manager.activeNetwork)?.toConnectivity() ?: Connectivity.OFFLINE)
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.conflate().distinctUntilChanged()

    private fun NetworkCapabilities.toConnectivity() =
        if (hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) Connectivity.ONLINE else Connectivity.NO_INTERNET
}
