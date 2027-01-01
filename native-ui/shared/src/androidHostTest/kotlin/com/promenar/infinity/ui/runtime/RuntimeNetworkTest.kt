package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.proxy.*
import com.promenar.infinity.data.tailnet.*
import org.junit.Assert.*
import org.junit.Test

class RuntimeNetworkTest {
    @Test fun peerProbeRequiresLiveAddressAndActiveService() {
        val ready = TailnetPeer("A", online = true, ips = listOf("100.64.0.1"))
        val state = TailnetState(TailnetPhase.RUNNING, peers = listOf(
            ready.copy(online = false), ready.copy(ips = listOf("")), ready,
        ))
        assertEquals(listOf(ready), state.probePeers())
        assertTrue(state.copy(phase = TailnetPhase.STARTING).probePeers().isEmpty())
        assertEquals("直连 0 ms", TailnetPingResult(TailnetPaths.DIRECT, latencyMs = 0.0).probeLabel())
        assertEquals("探测超时", TailnetPingResult(timedOut = true).probeLabel())
        assertEquals("探测失败", TailnetPingResult(error = "内部错误详情").probeLabel())
    }

    @Test fun proxyDoesNotInferAnActiveNodeFromSettings() {
        val n = ProxyNodeItem("id", "节点", "test", "test.invalid", 1)
        val p = BuiltInProxyState(BuiltInProxyPhase.RUNNING, enabled = true, nodes = listOf(n))
        assertNull(p.probeNode())
        assertNull(p.copy(activeNode = n.id, nodes = listOf(n.copy(enabled = false))).probeNode())
        assertEquals(n, p.copy(activeNode = n.id).probeNode())
        assertEquals("测速失败", ProxyLatencyResult("other", true, 45L).probeLabel(n.id))
        assertEquals("45 ms", ProxyLatencyResult(n.id, true, 45L).probeLabel(n.id))
    }

    @Test fun probeGateRejectsRapidAndOverlappingRequests() {
        val gate = RuntimeProbeGate()
        assertTrue(gate.begin(0))
        assertFalse(gate.begin(10_000))
        gate.release()
        assertFalse(gate.begin(999))
        assertTrue(gate.begin(1_000))
    }
}
