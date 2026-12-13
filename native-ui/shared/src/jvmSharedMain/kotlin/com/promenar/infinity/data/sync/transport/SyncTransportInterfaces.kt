package com.promenar.infinity.data.sync.transport

import com.promenar.infinity.data.sync.protocol.SyncEndpoint
import com.promenar.infinity.data.sync.protocol.SyncHotspotCredentials
import java.net.InetAddress
import java.net.Socket

data class SyncNetworkSummary(
    val wifiAvailable: Boolean = false,
    val ethernetAvailable: Boolean = false,
    val addresses: List<String> = emptyList(),
    val hotspotPermissionGranted: Boolean = false,
)

internal data class SyncLanSnapshot(val summary: SyncNetworkSummary, val addresses: List<InetAddress>)

internal interface SyncLanProvider {
    fun snapshot(): SyncLanSnapshot
    val dialer: SyncNetworkDialer
}

internal interface SyncHotspotController : AutoCloseable {
    suspend fun host(): SyncHostedHotspot
    suspend fun join(credentials: SyncHotspotCredentials): SyncNetworkDialer
}

internal class SyncHostedHotspot(val credentials: SyncHotspotCredentials, val addresses: List<InetAddress>)

internal fun interface SyncNetworkDialer {
    fun connect(endpoint: SyncEndpoint, timeoutMillis: Int, track: (Socket) -> Unit): Socket
    fun endpoints(advertised: List<SyncEndpoint>): List<SyncEndpoint> = advertised
}

internal fun interface SyncHotspotFactory {
    fun create(): SyncHotspotController
}
