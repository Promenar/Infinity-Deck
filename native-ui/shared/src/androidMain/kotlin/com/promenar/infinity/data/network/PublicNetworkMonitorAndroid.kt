package com.promenar.infinity.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 跟随系统默认网络回调更新 [status]；进程内常驻，回调开销只有网络变化时的一次计算。 */
class PublicNetworkMonitor(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val mutableStatus = MutableStateFlow(currentStatus())
    val status: StateFlow<PublicNetworkStatus> = mutableStatus.asStateFlow()

    init {
        connectivity?.let { manager ->
            runCatching {
                manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                        mutableStatus.value = publicNetworkStatusOf(networkCapabilities.toNetworkView())
                    }

                    override fun onLost(network: Network) {
                        mutableStatus.value = currentStatus()
                    }
                })
            }
        }
    }

    private fun currentStatus(): PublicNetworkStatus {
        val manager = connectivity ?: return PublicNetworkStatus.OFFLINE
        val capabilities = runCatching { manager.getNetworkCapabilities(manager.activeNetwork) }.getOrNull()
        return publicNetworkStatusOf(capabilities?.toNetworkView())
    }
}

private fun NetworkCapabilities.toNetworkView() = NetworkCapabilitiesView(
    internet = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
    validated = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
    captivePortal = hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
)
