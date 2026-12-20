package com.promenar.infinity.data.sync.realtime.discovery

import com.promenar.infinity.data.sync.realtime.DesktopRealtimeTransport
import com.promenar.infinity.data.sync.realtime.DiscoveryEvent
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.LocalEndpoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.InetAddress
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo

class JmDnsPeerDiscoveryIsolationDesktopTest {
    @Test
    fun `桌面端 JmDnsPeerDiscovery 默认保持 Deck 服务类型且支持注入 Voice 服务类型`() {
        val local = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        val paths = MutableStateFlow(
            listOf(LanPath(1, "lo0", local, 8, 1L, isWifi = false, isIpv6LinkLocal = false)),
        )
        JmDnsPeerDiscovery(paths).use { deck ->
            assertEquals("_infd-sync._tcp.local.", deck.serviceType)
            assertEquals(REALTIME_SYNC_SERVICE_TYPE, deck.serviceType)
        }
        JmDnsPeerDiscovery(paths, serviceType = VOICE_REALTIME_SYNC_SERVICE_TYPE).use { voice ->
            assertEquals("_infvoice-sync._tcp.local.", voice.serviceType)
        }
        assertThrows<IllegalArgumentException> {
            JmDnsPeerDiscovery(paths, serviceType = "")
        }
    }

    @Test
    fun `同网并存时自定义 Voice 服务类型仅发现同类型节点且忽略 Deck 广播`() = runTest {
        withContext(Dispatchers.IO) {
            withTimeout(25_000) {
                val selected = DesktopRealtimeTransport().use {
                    it.paths.value.firstOrNull { path -> !path.isIpv6LinkLocal }
                }
                assumeTrue(selected != null)
                val path = checkNotNull(selected)
                val paths = MutableStateFlow(listOf(path))
                val voiceType = VOICE_REALTIME_SYNC_SERVICE_TYPE

                JmDnsPeerDiscovery(paths, serviceType = voiceType).use { voiceDiscovery ->
                    JmDNS.create(path.localAddress, "infvoice-test-observer").use { observer ->
                        voiceDiscovery.publish(path, LocalEndpoint(path.localAddress, 35977)).use { voiceLease ->
                            assertTrue(Regex("infvoice-[0-9a-f]{8}").matches(voiceLease.serviceInstance))

                            val deckExternal = ServiceInfo.create(
                                REALTIME_SYNC_SERVICE_TYPE,
                                "infd-coexisting-peer",
                                35978,
                                0,
                                0,
                                buildServiceTxt(1),
                            )
                            val voiceExternal = ServiceInfo.create(
                                voiceType,
                                "infvoice-coexisting-peer",
                                35979,
                                0,
                                0,
                                buildServiceTxt(1),
                            )
                            val discoveredNames = mutableListOf<String>()
                            val matchedVoice = CompletableDeferred<DiscoveryEvent.Discovered>()
                            val browseJob = async(start = CoroutineStart.UNDISPATCHED) {
                                voiceDiscovery.browse(path).collect { event ->
                                    if (event is DiscoveryEvent.Discovered) {
                                        synchronized(discoveredNames) { discoveredNames += event.serviceInstance }
                                        if (event.serviceInstance == voiceExternal.name) {
                                            matchedVoice.complete(event)
                                        }
                                    }
                                }
                            }
                            try {
                                observer.registerService(deckExternal)
                                observer.registerService(voiceExternal)
                                val found = withTimeout(10_000) { matchedVoice.await() }
                                assertEquals(35979, found.endpoints.single().port)
                                synchronized(discoveredNames) {
                                    assertFalse(deckExternal.name in discoveredNames)
                                    assertFalse(voiceLease.serviceInstance in discoveredNames)
                                }
                            } finally {
                                browseJob.cancel()
                                runCatching { observer.unregisterService(voiceExternal) }
                                runCatching { observer.unregisterService(deckExternal) }
                            }
                        }
                    }
                }
            }
        }
    }
}
