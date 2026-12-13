package com.promenar.infinity.data.sync.transport

import com.promenar.infinity.data.sync.protocol.syncNumericAddress
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.TimeUnit

internal class DesktopSyncLanProvider : SyncLanProvider {
    override fun snapshot(): SyncLanSnapshot {
        val interfaces = selectDesktopLanAddresses(localAddresses())
        val addresses = interfaces.map { it.address }
        return SyncLanSnapshot(
            SyncNetworkSummary(
                wifiAvailable = interfaces.any { it.isWifi },
                ethernetAvailable = interfaces.any { !it.isWifi },
                addresses = addresses.mapNotNull { it.hostAddress },
            ),
            addresses,
        )
    }

    override val dialer = SyncNetworkDialer { endpoint, timeout, track ->
        val peer = syncNumericAddress(endpoint.host) as? Inet4Address ?: throw IOException("同步 IPv4 地址无效")
        val locals = selectDesktopLanAddresses(localAddresses(), distinctAddresses = false).filter { it.isOnLink(peer) }
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeout.toLong())
        var lastFailure: IOException? = null
        for (local in locals) {
            val remaining = deadline - System.nanoTime()
            if (remaining <= 0L) break
            try {
                return@SyncNetworkDialer connect(local.address, InetSocketAddress(peer, endpoint.port),
                    TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L).toInt(), track)
            } catch (failure: IOException) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: IOException("无可用的局域网连接")
    }

    private fun connect(local: InetAddress, peer: InetSocketAddress, timeout: Int, track: (Socket) -> Unit): Socket {
        val socket = Socket()
        try {
            track(socket)
            socket.bind(InetSocketAddress(local, 0))
            socket.connect(peer, timeout)
            return socket
        } catch (failure: Throwable) {
            runCatching { socket.close() }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    private fun localAddresses(): List<DesktopLanAddress> = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().flatMap { network ->
            try {
                val up = network.isUp && !network.isPointToPoint
                val loopback = network.isLoopback
                network.interfaceAddresses.mapNotNull { entry ->
                    val address = entry.address ?: return@mapNotNull null
                    DesktopLanAddress(network.name, address, up, loopback, entry.networkPrefixLength.toInt(), network.displayName)
                }
            } catch (_: SocketException) {
                emptyList()
            }
        }
    } catch (_: SocketException) {
        emptyList()
    }
}

internal data class DesktopLanAddress(
    val name: String,
    val address: InetAddress,
    val up: Boolean,
    val loopback: Boolean,
    val prefixLength: Int,
    val displayName: String? = null,
) {
    val isWifi: Boolean get() = name.startsWith("wl") || displayName.orEmpty().let {
        it.contains("Wi-Fi", ignoreCase = true) || it.contains("AirPort", ignoreCase = true)
    }

    fun isOnLink(peer: Inet4Address): Boolean {
        if (address !is Inet4Address || prefixLength !in 1..32) return false
        val mask = -1 shl (32 - prefixLength)
        return (address.ipv4Number() and mask) == (peer.ipv4Number() and mask)
    }
}

internal fun selectDesktopLanAddresses(
    candidates: List<DesktopLanAddress>,
    distinctAddresses: Boolean = true,
): List<DesktopLanAddress> {
    val sorted = candidates.filter { entry ->
        val address = entry.address
        entry.up && !entry.loopback && address is Inet4Address && !address.isAnyLocalAddress &&
            !address.isLoopbackAddress && !address.isLinkLocalAddress && !address.isMulticastAddress
    }.sortedWith(compareBy<DesktopLanAddress>(
        { !physicalMacInterface.matches(it.name) },
        { !it.address.isSiteLocalAddress },
        { it.name },
        { (it.address as Inet4Address).ipv4Number().toUInt() },
    ))
    return if (distinctAddresses) sorted.distinctBy { it.address }.take(8) else sorted
}

private val physicalMacInterface = Regex("en[0-9]+")

private fun Inet4Address.ipv4Number(): Int = address.fold(0) { value, octet -> (value shl 8) or (octet.toInt() and 0xff) }
