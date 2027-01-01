package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.sync.realtime.*
import org.junit.Assert.*
import org.junit.Test

class RuntimeDevicesTest {
    private val id = DeviceId("a".repeat(64))
    private val peer = PeerTrust(id, ByteArray(32), PeerTrustState.ACTIVE, 0, null, null, null, "A", "macOS", false, 0)
    private val ready = RealtimeSyncStatus(true, "B", "Android", "局域网", listOf(peer),
        emptyList(), null, emptySet(), connectedPeerIds = setOf(id))

    @Test fun trafficRequiresAnActiveConnectedDevice() {
        assertEquals("1 台连接", ready.devicesSummary())
        val busy = ready.copy(sendingPeerIds = setOf(id), receivingPeerIds = setOf(id))
        assertEquals("双向传输", busy.devicesSummary())
        assertEquals("已暂停", busy.copy(enabled = false).devicesSummary())
        assertEquals("未配对", busy.copy(pairedPeers = emptyList()).devicesSummary())
        assertEquals("未连接", busy.copy(activeLanSummary = null).devicesSummary())
        assertEquals("已暂停", busy.copy(pairedPeers = listOf(peer.copy(state = PeerTrustState.PAUSED))).devicesSummary())
        assertEquals("同步中", ready.copy(syncingPeerIds = setOf(id)).devicesSummary())
    }

    @Test fun syncNowSkipsPausedOfflineTrustRecordsAndDuplicates() {
        val paused = peer.copy(deviceId = DeviceId("b".repeat(64)), state = PeerTrustState.PAUSED)
        // 曾配对的离线设备可主动重连，已暂停或已有同步中的设备不重复唤醒。
        val state = ready.copy(pairedPeers = listOf(peer, paused, peer), connectedPeerIds = emptySet())
        assertEquals(listOf(id), state.syncTargets())
        assertTrue(state.copy(enabled = false).syncTargets().isEmpty())
        assertTrue(state.copy(syncingPeerIds = setOf(id)).syncTargets().isEmpty())
    }
}
