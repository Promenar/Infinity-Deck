package com.promenar.infinity.data.sync.realtime.discovery

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.sync.realtime.DiscoveryEvent
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.LocalEndpoint
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.InetAddress
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

class JmDnsPeerDiscoveryParameterizationTest {
    private val localAddress: InetAddress = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 10, 8))
    private val wifiPath = LanPath(
        interfaceIndex = 4,
        interfaceName = "wlan0",
        localAddress = localAddress,
        prefixLength = 24,
        networkGeneration = 1L,
        isWifi = true,
        isIpv6LinkLocal = false,
    )

    @Test
    fun `默认构造与尾随锁回调均保持原有 Infinity Deck 服务类型与锁标签`() {
        runBlocking {
            val paths = MutableStateFlow(listOf(wifiPath))
            JmDnsPeerDiscovery(paths).use { defaultDiscovery ->
                assertThat(defaultDiscovery.serviceType).isEqualTo("_infd-sync._tcp.local.")
                assertThat(defaultDiscovery.serviceType).isEqualTo(REALTIME_SYNC_SERVICE_TYPE)
            }

            val lockTags = mutableListOf<String>()
            val dns = mockk<JmDNS>(relaxed = true)
            val registered = slot<ServiceInfo>()
            every { dns.inetAddress } returns localAddress
            every { dns.registerService(capture(registered)) } just Runs

            val trailingLambdaDiscovery = JmDnsPeerDiscovery(paths) { tag ->
                lockTags += tag
                AutoCloseable {}
            }
            trailingLambdaDiscovery.use {
                assertThat(it.serviceType).isEqualTo(REALTIME_SYNC_SERVICE_TYPE)
            }

            JmDnsPeerDiscovery(
                paths = paths,
                serviceType = REALTIME_SYNC_SERVICE_TYPE,
                acquireMulticastLock = { tag ->
                    lockTags += tag
                    AutoCloseable {}
                },
                createJmDns = { _, _ -> dns },
            ).use { discovery ->
                discovery.publish(wifiPath, LocalEndpoint(localAddress, 34777)).use { lease ->
                    assertThat(lease.serviceInstance).matches("infd-[0-9a-f]{8}")
                    assertThat(registered.captured.type).isEqualTo("_infd-sync._tcp.local.")
                    assertThat(lockTags).containsExactly("infd-sync")
                }
            }
        }
    }

    @Test
    fun `自定义 serviceType 贯穿注册浏览解析与注销并物理隔离异构服务事件`() {
        runBlocking {
            val voiceServiceType = VOICE_REALTIME_SYNC_SERVICE_TYPE
            assertThat(voiceServiceType).isEqualTo("_infvoice-sync._tcp.local.")
            val paths = MutableStateFlow(listOf(wifiPath))
            val lockTags = mutableListOf<String>()
            val dns = mockk<JmDNS>(relaxed = true)
            val registered = slot<ServiceInfo>()
            val listenerSlot = slot<ServiceListener>()
            val addedTypes = mutableListOf<String>()
            val removedTypes = mutableListOf<String>()
            val requestedInfos = mutableListOf<Pair<String, String>>()

            every { dns.inetAddress } returns localAddress
            every { dns.registerService(capture(registered)) } just Runs
            every { dns.addServiceListener(any(), capture(listenerSlot)) } answers {
                addedTypes += firstArg<String>()
            }
            every { dns.removeServiceListener(any(), any()) } answers {
                removedTypes += firstArg<String>()
            }
            every { dns.requestServiceInfo(any<String>(), any<String>(), any<Boolean>()) } answers {
                requestedInfos += firstArg<String>() to secondArg<String>()
            }

            JmDnsPeerDiscovery(
                paths = paths,
                serviceType = voiceServiceType,
                acquireMulticastLock = { tag ->
                    lockTags += tag
                    AutoCloseable {}
                },
                createJmDns = { _, _ -> dns },
            ).use { discovery ->
                assertThat(discovery.serviceType).isEqualTo(voiceServiceType)

                val lease = discovery.publish(wifiPath, LocalEndpoint(localAddress, 35888))
                assertThat(registered.captured.type).isEqualTo(voiceServiceType)
                assertThat(lease.serviceInstance).matches("infvoice-[0-9a-f]{8}")
                assertThat(lockTags).containsExactly("infvoice-sync")

                val discoveredDeferred = CompletableDeferred<DiscoveryEvent.Discovered>()
                val lostDeferred = CompletableDeferred<DiscoveryEvent.Lost>()
                val receivedEvents = mutableListOf<DiscoveryEvent>()
                val browseJob = async(start = CoroutineStart.UNDISPATCHED) {
                    discovery.browse(wifiPath).collect { event ->
                        receivedEvents += event
                        when (event) {
                            is DiscoveryEvent.Discovered -> if (!discoveredDeferred.isCompleted) discoveredDeferred.complete(event)
                            is DiscoveryEvent.Lost -> if (!lostDeferred.isCompleted) lostDeferred.complete(event)
                        }
                    }
                }

                withTimeout(5_000) {
                    while (!listenerSlot.isCaptured) kotlinx.coroutines.delay(10)
                }
                assertThat(addedTypes).containsExactly(voiceServiceType)
                val listener = listenerSlot.captured

                // 异构服务（Infinity Deck 默认类型）不得触发解析或流入发现队列。
                val foreignAdded = fakeServiceEvent(dns, REALTIME_SYNC_SERVICE_TYPE, "infd-foreign-peer")
                listener.serviceAdded(foreignAdded)
                val foreignResolved = fakeServiceEvent(
                    dns = dns,
                    type = REALTIME_SYNC_SERVICE_TYPE,
                    name = "infd-foreign-peer",
                    info = fakeServiceInfo(REALTIME_SYNC_SERVICE_TYPE, "192.168.10.19", 34778),
                )
                listener.serviceResolved(foreignResolved)
                assertThat(requestedInfos).isEmpty()
                assertThat(receivedEvents).isEmpty()

                // 同构服务（Infinity Voice 类型）正常发起解析并产出发现事件。
                listener.serviceAdded(fakeServiceEvent(dns, voiceServiceType, "infvoice-peer-01"))
                assertThat(requestedInfos).containsExactly(voiceServiceType to "infvoice-peer-01")

                listener.serviceResolved(
                    fakeServiceEvent(
                        dns = dns,
                        type = voiceServiceType,
                        name = "infvoice-peer-01",
                        info = fakeServiceInfo(voiceServiceType, "192.168.10.22", 35889),
                    ),
                )
                val discovered = withTimeout(5_000) { discoveredDeferred.await() }
                assertThat(discovered.serviceInstance).isEqualTo("infvoice-peer-01")
                assertThat(discovered.endpoints).containsExactly(
                    NumericEndpoint(byteArrayOf(192.toByte(), 168.toByte(), 10, 22), 35889),
                )

                // 同名但异构 serviceType 的离线广播不得误删当前已发现在线节点。
                listener.serviceRemoved(fakeServiceEvent(dns, REALTIME_SYNC_SERVICE_TYPE, "infvoice-peer-01"))
                assertThat(lostDeferred.isCompleted).isFalse()

                // 同构离线广播正常产出 Lost 事件。
                listener.serviceRemoved(fakeServiceEvent(dns, voiceServiceType, "infvoice-peer-01"))
                val lost = withTimeout(5_000) { lostDeferred.await() }
                assertThat(lost.serviceInstance).isEqualTo("infvoice-peer-01")

                browseJob.cancel()
                browseJob.join()
                lease.close()
            }

            assertThat(removedTypes).contains(voiceServiceType)
            assertThat(removedTypes).doesNotContain(REALTIME_SYNC_SERVICE_TYPE)
        }
    }

    @Test
    fun `Deck 发现器同样忽略 Voice 广播确保双向严格隔离`() {
        runBlocking {
            val paths = MutableStateFlow(listOf(wifiPath))
            val dns = mockk<JmDNS>(relaxed = true)
            val listenerSlot = slot<ServiceListener>()
            val requestedInfos = mutableListOf<Pair<String, String>>()
            every { dns.inetAddress } returns localAddress
            every { dns.addServiceListener(any(), capture(listenerSlot)) } just Runs
            every { dns.removeServiceListener(any(), any()) } just Runs
            every { dns.requestServiceInfo(any<String>(), any<String>(), any<Boolean>()) } answers {
                requestedInfos += firstArg<String>() to secondArg<String>()
            }

            JmDnsPeerDiscovery(
                paths = paths,
                serviceType = REALTIME_SYNC_SERVICE_TYPE,
                acquireMulticastLock = null,
                createJmDns = { _, _ -> dns },
            ).use { deckDiscovery ->
                val receivedEvents = mutableListOf<DiscoveryEvent>()
                val browseJob = async(start = CoroutineStart.UNDISPATCHED) {
                    deckDiscovery.browse(wifiPath).collect { receivedEvents += it }
                }
                withTimeout(5_000) {
                    while (!listenerSlot.isCaptured) kotlinx.coroutines.delay(10)
                }
                val listener = listenerSlot.captured
                listener.serviceAdded(fakeServiceEvent(dns, VOICE_REALTIME_SYNC_SERVICE_TYPE, "infvoice-peer-99"))
                listener.serviceResolved(
                    fakeServiceEvent(
                        dns = dns,
                        type = VOICE_REALTIME_SYNC_SERVICE_TYPE,
                        name = "infvoice-peer-99",
                        info = fakeServiceInfo(VOICE_REALTIME_SYNC_SERVICE_TYPE, "192.168.10.30", 35999),
                    ),
                )
                assertThat(requestedInfos).isEmpty()
                assertThat(receivedEvents).isEmpty()
                browseJob.cancel()
                browseJob.join()
            }
        }
    }

    @Test
    fun `空白 serviceType 在构造时立即拒绝`() {
        val paths = MutableStateFlow(listOf(wifiPath))
        assertThrows(IllegalArgumentException::class.java) {
            JmDnsPeerDiscovery(paths = paths, serviceType = "   ")
        }
    }

    private fun fakeServiceEvent(
        dns: JmDNS,
        type: String,
        name: String,
        info: ServiceInfo? = null,
    ): ServiceEvent = mockk {
        every { this@mockk.dns } returns dns
        every { this@mockk.type } returns type
        every { this@mockk.name } returns name
        every { this@mockk.info } returns info
    }

    private fun fakeServiceInfo(type: String, host: String, port: Int): ServiceInfo = mockk {
        every { this@mockk.type } returns type
        every { getPropertyString("pv") } returns "1"
        every { hostAddresses } returns arrayOf(host)
        every { this@mockk.port } returns port
    }
}
