package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.discovery.JmDnsPeerDiscovery
import com.promenar.infinity.data.sync.realtime.discovery.REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.discovery.buildServiceTxt
import com.promenar.infinity.data.sync.realtime.discovery.resolveServiceEndpoints
import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.data.sync.realtime.transport.socketIo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

class DesktopRealtimeTransportAndDiscoveryTest {
    @Test
    fun `桌面传输绑定源地址且忽略系统代理并在网卡代次更新时断链`() = runTest {
        withContext(Dispatchers.Default) {
            withTimeout(15_000) {
                val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
                val network = NetworkInterface.getByInetAddress(loopback)
                val path = LanPath(network.index, network.name, loopback, 8, 0, false, false)
                val server = identity()
                val client = identity()
                val proxyRequests = AtomicInteger()
                val previous = ProxySelector.getDefault()
                ProxySelector.setDefault(object : ProxySelector() {
                    override fun select(uri: URI?): List<Proxy> {
                        proxyRequests.incrementAndGet()
                        return listOf(Proxy.NO_PROXY)
                    }
                    override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: java.io.IOException?) = Unit
                })
                try {
                    DesktopRealtimeTransport({ listOf(path) }) { current, peer ->
                        current.localAddress.address.contentEquals(peer.addressBytes)
                    }.use { transport ->
                        val current = transport.paths.value.single()
                        val verifier = PeerTrustVerifier { id, spki ->
                            id == client.deviceId && spki.contentEquals(client.spkiSha256)
                        }
                        transport.listen(current, ListenerTls(server, LinkPurpose.REPLICATION, verifier)).use { listener ->
                            coroutineScope {
                                val incoming = async { listener.accept() }
                                val dial = DialTrust(client, LinkPurpose.REPLICATION, server.spkiSha256,
                                    PeerTrustVerifier { id, spki ->
                                        id == server.deviceId && spki.contentEquals(server.spkiSha256)
                                    })
                                val target = NumericEndpoint(loopback.address, listener.boundPort)
                                transport.dial(current, target, dial).use { outgoing ->
                                    incoming.await().use { accepted ->
                                        assertEquals(0, proxyRequests.get())
                                        assertEquals("TLSv1.3", accepted.tlsProtocol)
                                        assertEquals(client.deviceId, accepted.peerDeviceId)
                                        assertEquals(server.deviceId, outgoing.peerDeviceId)
                                        assertTrue(accepted.connectionGeneration != outgoing.connectionGeneration)
                                        socketIo(outgoing::close) {
                                            outgoing.outputStream.write(91)
                                            outgoing.outputStream.flush()
                                        }
                                        socketIo(accepted::close) { assertEquals(91, accepted.inputStream.read()) }
                                        transport.refreshPaths(force = true)
                                        assertTrue(transport.paths.value.single().networkGeneration > current.networkGeneration)
                                        assertTrue(runCatching { transport.dial(current, target, dial).close() }.isFailure)
                                        val read = runCatching { socketIo(outgoing::close) { outgoing.inputStream.read() } }
                                        assertTrue(read.isFailure || read.getOrNull() == -1)
                                        assertTrue(runCatching { listener.accept().close() }.isFailure)
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    ProxySelector.setDefault(previous)
                }
            }
        }
    }

    @Test
    fun `数值地址过滤和发布 TXT 只使用协议版本`() {
        val local = checkNotNull(LanAddressPolicy.parseNumericEndpoint("192.168.10.8", 443)).toInetAddress()
        val path = LanPath(4, "en0", local, 24, 1, true, false)
        assertEquals("_infd-sync._tcp.local.", REALTIME_SYNC_SERVICE_TYPE)
        assertEquals(mapOf("pv" to "1"), buildServiceTxt(1))
        val endpoints = resolveServiceEndpoints(path,
            listOf("192.168.10.7", "198.19.0.2", "192.168.2.7", "device.local.", "192.168.10.7"), 4747)
        assertEquals(listOf(LanAddressPolicy.parseNumericEndpoint("192.168.10.7", 4747)), endpoints)
    }

    @Test
    fun `真实 JmDNS 发布脱敏实例并在代次更新时注销服务与浏览`() = runTest {
        withContext(Dispatchers.IO) {
            withTimeout(25_000) {
                val selected = DesktopRealtimeTransport().use { it.paths.value.firstOrNull { path -> !path.isIpv6LinkLocal } }
                assumeNotNull(selected)
                val path = checkNotNull(selected).copy(isWifi = true)
                val paths = MutableStateFlow(listOf(path))
                val locks = AtomicInteger()
                JmDnsPeerDiscovery(paths) {
                    locks.incrementAndGet()
                    AutoCloseable { locks.decrementAndGet() }
                }.use { discovery ->
                    JmDNS.create(path.localAddress, "infd-test-observer").use { observer ->
                        val resolvedPublished = CompletableDeferred<ServiceInfo>()
                        val observerListener = object : ServiceListener {
                            override fun serviceAdded(event: ServiceEvent) {
                                event.dns.requestServiceInfo(event.type, event.name, false)
                            }
                            override fun serviceRemoved(event: ServiceEvent) = Unit
                            override fun serviceResolved(event: ServiceEvent) {
                                val resolvedInfo = event.info ?: return
                                if (resolvedInfo.port == 34777 && resolvedInfo.propertyNames.hasMoreElements() && !resolvedPublished.isCompleted) {
                                    resolvedPublished.complete(resolvedInfo)
                                }
                            }
                        }
                        observer.addServiceListener(REALTIME_SYNC_SERVICE_TYPE, observerListener)
                        discovery.publish(path, LocalEndpoint(path.localAddress, 34777)).use { lease ->
                            assertTrue(Regex("infd-[0-9a-f]{8}").matches(lease.serviceInstance))
                            val info = withTimeout(8_000L) { resolvedPublished.await() }
                            assertEquals(lease.serviceInstance, info.name)
                            assertEquals(REALTIME_SYNC_SERVICE_TYPE, info.type)
                            assertEquals(34777, info.port)
                            assertEquals(listOf("pv"), info.propertyNames.toList())
                            assertEquals("1", info.getPropertyString("pv"))
                            assertTrue(info.server.startsWith("infd-host-"))
                            coroutineScope {
                                val external = ServiceInfo.create(REALTIME_SYNC_SERVICE_TYPE,
                                    "infd-test-peer", 34778, 0, 0, buildServiceTxt(1))
                                observer.registerService(external)
                                val seen = CompletableDeferred<DiscoveryEvent.Discovered>()
                                val subscription = async(start = CoroutineStart.UNDISPATCHED) {
                                    discovery.browse(path).collect { event ->
                                        if (event is DiscoveryEvent.Discovered) {
                                            assertNotEquals(lease.serviceInstance, event.serviceInstance)
                                            if (event.serviceInstance == external.name) seen.complete(event)
                                        }
                                    }
                                }
                                try {
                                    val found = withTimeout(8_000) { seen.await() }
                                    assertEquals(listOf(NumericEndpoint(path.localAddress.address, 34778)), found.endpoints)
                                    assertEquals(1, found.protocolVersion)
                                    assertEquals(path, found.path)
                                    assertEquals(1, locks.get())
                                    paths.value = listOf(path.copy(networkGeneration = path.networkGeneration + 1))
                                    subscription.await()
                                } finally {
                                    observer.unregisterService(external)
                                }
                            }
                        }
                    }
                }
                assertEquals(0, locks.get())
            }
        }
    }

    private suspend fun identity(): DeviceIdentityHandle = RealtimeIdentityManager(object : SecretStore {
        private val entries = mutableMapOf<SecretId, ByteArray>()
        override fun put(id: SecretId, value: ByteArray) { entries[id] = value.copyOf() }
        override fun get(id: SecretId): ByteArray? = entries[id]?.copyOf()
        override fun contains(id: SecretId): Boolean = id in entries
        override fun remove(id: SecretId) { entries.remove(id)?.fill(0) }
    }).loadOrCreate()
}
