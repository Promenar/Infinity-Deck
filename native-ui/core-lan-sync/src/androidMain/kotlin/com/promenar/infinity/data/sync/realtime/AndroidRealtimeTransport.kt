package com.promenar.infinity.data.sync.realtime

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import com.promenar.infinity.data.sync.realtime.transport.LanSockets
import com.promenar.infinity.data.sync.realtime.transport.scopeLocalAddress
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.Inet6Address
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicBoolean

class AndroidRealtimeTransport(context: Context) : TransportProvider, AutoCloseable {
    private val application = context.applicationContext
    private val connectivity = checkNotNull(application.getSystemService(ConnectivityManager::class.java)) {
        "系统网络管理服务不可用"
    }
    private val sockets = LanSockets()
    override val paths = sockets.paths
    private val scope = CoroutineScope(Dispatchers.IO)
    private val refreshes = Channel<Unit>(Channel.CONFLATED)
    private val lock = Any()
    private var closed = false
    private var topologyDirty = false
    private val observed = mutableMapOf<Network, ObservedNetwork>()
    private var routes = emptyMap<LanPath, Network>()

    private data class ObservedNetwork(
        var capabilities: NetworkCapabilities? = null,
        var links: LinkProperties? = null,
    )

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            synchronized(lock) {
                if (closed) return
                observed.getOrPut(network) { ObservedNetwork() }
            }
            refreshes.trySend(Unit)
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            synchronized(lock) {
                observed[network]?.capabilities = capabilities
            }
            refreshes.trySend(Unit)
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            synchronized(lock) {
                val entry = observed[network] ?: return
                topologyDirty = topologyDirty || entry.links != linkProperties && network in routes.values
                entry.links = linkProperties
            }
            refreshes.trySend(Unit)
        }

        override fun onLost(network: Network) {
            synchronized(lock) {
                if (observed.remove(network) == null) return
                topologyDirty = topologyDirty || network in routes.values
            }
            refreshes.trySend(Unit)
        }
    }

    init {
        val request = NetworkRequest.Builder().clearCapabilities()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        connectivity.registerNetworkCallback(request, callback)
        scope.launch {
            for (signal in refreshes) refreshPaths()
        }
    }

    private fun refreshPaths() {
        synchronized(lock) {
            if (closed) return
            val candidates = buildMap {
                for ((network, entry) in observed.entries.sortedBy { it.key.networkHandle }) {
                    val capabilities = entry.capabilities ?: continue
                    if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
                    val wifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    if (!wifi && !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) continue
                    val links = entry.links ?: continue
                    for (path in getPaths(links, wifi)) putIfAbsent(path, network)
                }
            }
            val force = topologyDirty || candidates != routes
            topologyDirty = false
            routes = candidates
            sockets.replacePaths(candidates.keys.sortedWith(
                compareBy({ it.interfaceIndex }, { it.localAddress.hostAddress }, { it.prefixLength }),
            ), force)
        }
    }

    private fun getPaths(links: LinkProperties, wifi: Boolean): List<LanPath> {
        val name = links.interfaceName ?: return emptyList()
        if (LanAddressPolicy.isExcludedInterfaceName(name)) return emptyList()
        return try {
            val network = NetworkInterface.getByName(name) ?: return emptyList()
            if (network.index <= 0) return emptyList()
            val up = network.isUp
            val loopback = network.isLoopback
            val pointToPoint = network.isPointToPoint
            val virtual = network.isVirtual
            val multicast = network.supportsMulticast()
            links.linkAddresses.mapNotNull { binding ->
                val address = try {
                    scopeLocalAddress(binding.address, network)
                } catch (_: IOException) {
                    return@mapNotNull null
                }
                val prefix = binding.prefixLength
                if (!LanAddressPolicy.isEligibleLocalAddress(address, name, up, loopback, pointToPoint, virtual,
                        multicast, prefix)
                ) return@mapNotNull null
                LanPath(network.index, name, address, prefix, 0, wifi, address is Inet6Address)
            }
        } catch (_: IOException) {
            emptyList()
        }
    }

    fun acquireMulticastLock(tag: String): AutoCloseable {
        return try {
            val wifi = application.getSystemService(WifiManager::class.java)
                ?: return AutoCloseable { }
            val multicast = wifi.createMulticastLock(tag)
            multicast.setReferenceCounted(false)
            multicast.acquire()
            val released = AtomicBoolean()
            AutoCloseable {
                if (released.compareAndSet(false, true)) {
                    try {
                        if (multicast.isHeld) multicast.release()
                    } catch (error: RuntimeException) {
                        InfinityLogger.logError(LOG_TAG, error)
                    }
                }
            }
        } catch (error: RuntimeException) {
            InfinityLogger.logError(LOG_TAG, error)
            AutoCloseable { }
        }
    }

    override suspend fun listen(path: LanPath, tls: ListenerTls): LanListener = sockets.listen(path, tls)

    override suspend fun dial(path: LanPath, endpoint: NumericEndpoint, trust: DialTrust): SyncLink =
        sockets.dial(path, endpoint, trust) {
            val network = synchronized(lock) {
                routes[path.copy(networkGeneration = 0)]?.takeIf { it in observed && path in paths.value }
            } ?: throw IOException("物理网络代次已失效")
            network.socketFactory.createSocket()
        }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            observed.clear()
            routes = emptyMap()
        }
        refreshes.close()
        scope.cancel()
        sockets.close()
        connectivity.unregisterNetworkCallback(callback)
    }

    private companion object {
        const val LOG_TAG = "RealtimeSync"
    }
}
