package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import com.promenar.infinity.data.sync.realtime.transport.LanSockets
import com.promenar.infinity.data.sync.realtime.transport.scopeLocalAddress
import java.io.IOException
import java.net.Inet6Address
import java.net.NetworkInterface
import java.net.Proxy
import java.net.Socket

class DesktopRealtimeTransport internal constructor(
    private val scanPaths: () -> List<LanPath>,
    isPeerOnLink: (LanPath, NumericEndpoint) -> Boolean,
) : TransportProvider, AutoCloseable {
    constructor() : this(::scanDesktopPaths, LanAddressPolicy::isPeerOnLink)

    private val sockets = LanSockets(isPeerOnLink)
    override val paths = sockets.paths

    init {
        refreshPaths()
    }

    /** 从轮询或唤醒回调调用；唤醒时可强制使旧链路失效。 */
    @Synchronized
    fun refreshPaths(force: Boolean = false) {
        sockets.replacePaths(scanPaths(), force)
    }

    override suspend fun listen(path: LanPath, tls: ListenerTls): LanListener = sockets.listen(path, tls)

    override suspend fun dial(path: LanPath, endpoint: NumericEndpoint, trust: DialTrust): SyncLink =
        sockets.dial(path, endpoint, trust) { Socket(Proxy.NO_PROXY) }

    override fun close() = sockets.close()
}

private fun scanDesktopPaths(): List<LanPath> {
    val interfaces = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
    } catch (_: IOException) {
        emptyList()
    }
    return interfaces.flatMap { network ->
        try {
            val name = network.name
            if (LanAddressPolicy.isExcludedInterfaceName(name) || network.index <= 0) return@flatMap emptyList()
            val up = network.isUp
            val loopback = network.isLoopback
            val pointToPoint = network.isPointToPoint
            val virtual = network.isVirtual
            val multicast = network.supportsMulticast()
            val isWifi = name.startsWith("wl") || network.displayName.orEmpty().let {
                it.contains("Wi-Fi", ignoreCase = true) || it.contains("AirPort", ignoreCase = true)
            }
            network.interfaceAddresses.mapNotNull { binding ->
                val address = binding.address ?: return@mapNotNull null
                val scoped = try {
                    scopeLocalAddress(address, network)
                } catch (_: IOException) {
                    return@mapNotNull null
                }
                val prefix = binding.networkPrefixLength.toInt()
                if (!LanAddressPolicy.isEligibleLocalAddress(scoped, name, up, loopback, pointToPoint, virtual,
                        multicast, prefix)
                ) return@mapNotNull null
                LanPath(network.index, name, scoped, prefix, 0, isWifi, scoped is Inet6Address)
            }
        } catch (_: IOException) {
            emptyList()
        }
    }.distinct().sortedWith(compareBy({ it.interfaceIndex }, { it.localAddress.hostAddress }, { it.prefixLength }))
}
