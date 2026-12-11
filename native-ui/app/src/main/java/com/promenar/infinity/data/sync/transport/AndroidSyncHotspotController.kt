package com.promenar.infinity.data.sync.transport

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.SoftApConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Handler
import android.os.Looper
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import com.promenar.infinity.data.sync.protocol.SyncEndpoint
import com.promenar.infinity.data.sync.protocol.SyncHotspotCredentials
import com.promenar.infinity.data.sync.protocol.SyncHotspotSecurity
import com.promenar.infinity.data.sync.protocol.syncNumericAddress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.io.IOException

@SuppressLint("MissingPermission")
internal class AndroidSyncHotspotController(context: Context) : SyncHotspotController {
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val lock = Any()
    private val closed = AtomicBoolean(false)
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val hosted = CompletableDeferred<WifiManager.LocalOnlyHotspotReservation>()
    private val joined = CompletableDeferred<Unit>()
    private val selectedNetwork = AtomicReference<Network>()

    @Suppress("DEPRECATION")
    override suspend fun host(): SyncHostedHotspot {
        val before = interfaceAddresses().toSet()
        try {
            wifi.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(value: WifiManager.LocalOnlyHotspotReservation) {
                    synchronized(lock) {
                        if (closed.get()) value.close()
                        else {
                            reservation = value
                            hosted.complete(value)
                        }
                    }
                }
                override fun onStopped() { hosted.completeExceptionally(SyncException(SyncError.HOTSPOT)) }
                override fun onFailed(reason: Int) { hosted.completeExceptionally(SyncException(SyncError.HOTSPOT)) }
            }, Handler(Looper.getMainLooper()))
        } catch (_: SecurityException) { throw SyncException(SyncError.WIFI_PERMISSION) }
        val ready = withTimeoutOrNull(25_000) { hosted.await() } ?: throw SyncException(SyncError.HOTSPOT)
        val config = ready.softApConfiguration
        val security = when (config.securityType) {
            SoftApConfiguration.SECURITY_TYPE_WPA2_PSK, SoftApConfiguration.SECURITY_TYPE_WPA3_SAE_TRANSITION -> SyncHotspotSecurity.WPA2
            SoftApConfiguration.SECURITY_TYPE_WPA3_SAE -> SyncHotspotSecurity.WPA3
            else -> throw SyncException(SyncError.HOTSPOT)
        }
        val credentials = SyncHotspotCredentials(
            config.ssid ?: throw SyncException(SyncError.HOTSPOT),
            config.passphrase ?: throw SyncException(SyncError.HOTSPOT), security,
        )
        val addresses = withTimeoutOrNull(6_000) { waitForAddresses(before) }
            ?: throw SyncException(SyncError.HOTSPOT)
        return SyncHostedHotspot(credentials, addresses)
    }

    override suspend fun join(credentials: SyncHotspotCredentials): SyncNetworkDialer {
        val specifier = WifiNetworkSpecifier.Builder().setSsid(credentials.ssid).apply {
            when (credentials.security) {
                SyncHotspotSecurity.WPA2 -> setWpa2Passphrase(credentials.passphrase)
                SyncHotspotSecurity.WPA3 -> setWpa3Passphrase(credentials.passphrase)
            }
        }.build()
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(specifier).build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!closed.get()) selectedNetwork.set(network)
            }
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                if (network == selectedNetwork.get() && linkProperties.linkAddresses.any { it.address is Inet4Address }) {
                    joined.complete(Unit)
                }
            }
            override fun onLost(network: Network) { selectedNetwork.compareAndSet(network, null) }
            override fun onUnavailable() { joined.completeExceptionally(SyncException(SyncError.HOTSPOT)) }
        }
        synchronized(lock) {
            if (closed.get()) throw SyncException(SyncError.CANCELLED)
            try {
                connectivity.requestNetwork(request, callback, 30_000)
                networkCallback = callback
            } catch (_: SecurityException) { throw SyncException(SyncError.WIFI_PERMISSION) }
        }
        withTimeoutOrNull(32_000) { joined.await() } ?: throw SyncException(SyncError.HOTSPOT)
        return object : SyncNetworkDialer {
            override fun endpoints(advertised: List<SyncEndpoint>): List<SyncEndpoint> {
                val network = selectedNetwork.get() ?: return advertised
                val links = connectivity.getLinkProperties(network) ?: return advertised
                val gateways = (listOfNotNull(links.dhcpServerAddress) + links.routes.mapNotNull { it.gateway })
                    .filterIsInstance<Inet4Address>()
                    .filter { links.isOnLink(it) && it.hostAddress?.let(::syncNumericAddress) != null }.distinct()
                return (advertised + gateways.flatMap { gateway ->
                    advertised.map { it.copy(host = gateway.hostAddress!!) }
                }).distinct().take(16)
            }

            override fun connect(endpoint: SyncEndpoint, timeoutMillis: Int, track: (java.net.Socket) -> Unit): java.net.Socket {
                val address = syncNumericAddress(endpoint.host) ?: throw SyncException(SyncError.INVALID_QR)
                val network = selectedNetwork.get() ?: throw IOException("热点连接不可用")
                if (connectivity.getLinkProperties(network)?.isOnLink(address) != true) throw IOException("热点地址不可达")
                return network.connectSyncSocket(address, endpoint.port, timeoutMillis, track)
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        synchronized(lock) {
            reservation?.let { runCatching { it.close() } }
            reservation = null
            networkCallback?.let { runCatching { connectivity.unregisterNetworkCallback(it) } }
            networkCallback = null
            selectedNetwork.set(null)
            hosted.cancel()
            joined.cancel()
        }
    }

    private suspend fun waitForAddresses(before: Set<InetAddress>): List<InetAddress> {
        while (true) {
            val addresses = interfaceAddresses().filterNot { it in before }.take(8)
            if (addresses.isNotEmpty()) return addresses
            delay(200)
        }
    }

    private fun interfaceAddresses(): List<InetAddress> =
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && WIFI_INTERFACE.matches(it.name) }
            .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }.distinct()

    companion object {
        private val WIFI_INTERFACE = Regex("(?:ap|wlan|swlan|softap|wifi).+")
    }
}
