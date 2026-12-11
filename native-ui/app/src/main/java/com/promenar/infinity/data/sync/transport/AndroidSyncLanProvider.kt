package com.promenar.infinity.data.sync.transport

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import com.promenar.infinity.data.sync.protocol.syncNumericAddress
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress

@Suppress("DEPRECATION")
internal class AndroidSyncLanProvider(private val context: Context) : SyncLanProvider {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private data class Lan(val network: Network, val capabilities: NetworkCapabilities, val properties: LinkProperties)

    private fun networks(): List<Lan> = (listOfNotNull(connectivity.activeNetwork) + connectivity.allNetworks).distinct()
        .mapNotNull { network ->
            val caps = connectivity.getNetworkCapabilities(network) ?: return@mapNotNull null
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            ) return@mapNotNull null
            val links = connectivity.getLinkProperties(network) ?: return@mapNotNull null
            Lan(network, caps, links)
        }

    override fun snapshot(): SyncLanSnapshot {
        val networks = networks()
        val addresses = networks.flatMap { it.properties.linkAddresses }.map { it.address }
            .filter { !it.isLoopbackAddress && it.hostAddress?.let(::syncNumericAddress) != null }
            .distinct().sortedBy { it.address.size }.take(8)
        return SyncLanSnapshot(
            SyncNetworkSummary(
                wifiAvailable = networks.any { it.capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) },
                ethernetAvailable = networks.any { it.capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) },
                addresses = addresses.mapNotNull { it.hostAddress },
                hotspotPermissionGranted = context.checkSelfPermission(hotspotPermission()) == PackageManager.PERMISSION_GRANTED,
            ),
            addresses,
        )
    }

    override val dialer = SyncNetworkDialer { endpoint, timeout, track ->
        val address = syncNumericAddress(endpoint.host) ?: throw IOException("同步地址无效")
        var failure: IOException? = null
        for (lan in networks().filter { it.properties.isOnLink(address) }) {
            try {
                return@SyncNetworkDialer lan.network.connectSyncSocket(address, endpoint.port, timeout, track)
            } catch (error: IOException) {
                failure = error
            }
        }
        throw failure ?: IOException("无可用的局域网连接")
    }

    companion object {
        fun hotspotPermission(): String = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES
            else Manifest.permission.ACCESS_FINE_LOCATION
    }
}

internal fun LinkProperties.isOnLink(address: InetAddress): Boolean =
    routes.any { !it.hasGateway() && it.destination.prefixLength > 0 && it.destination.contains(address) }

internal fun Network.connectSyncSocket(
    address: InetAddress,
    port: Int,
    timeout: Int,
    track: (java.net.Socket) -> Unit,
): java.net.Socket {
    val socket = socketFactory.createSocket()
    try {
        track(socket)
        socket.connect(InetSocketAddress(address, port), timeout)
        return socket
    } catch (error: Throwable) {
        socket.close()
        throw error
    }
}
