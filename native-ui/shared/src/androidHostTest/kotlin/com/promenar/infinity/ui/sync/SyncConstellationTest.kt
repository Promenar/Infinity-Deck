package com.promenar.infinity.ui.sync

import com.promenar.infinity.data.sync.realtime.*
import org.junit.Assert.*
import org.junit.Test

class SyncConstellationTest {
    private fun peer(n: Int, state: PeerTrustState = PeerTrustState.ACTIVE) = PeerTrust(
        DeviceId(n.toString(16).padStart(64, '0')), ByteArray(32), state, 1, null, null, null,
        "设备$n", if (n == 1) "macOS" else "Android", updatedAtMs = 0,
    )
    private val peers = listOf(peer(1), peer(2), peer(3, PeerTrustState.PAUSED), peer(4, PeerTrustState.REVOKED))
    private val ids = peers.map { it.deviceId }.toSet()
    private val base = RealtimeSyncStatus(
        true, "本机", "Android", "LAN", peers, emptyList(), null,
        syncingPeerIds = ids, connectedPeerIds = ids,
    )

    @Test fun checksAndDiscoveryCannotInventPayloadsOrPeerLinks() {
        val graph = base.constellation()
        assertEquals(3, graph.size)
        assertEquals(listOf(LinkActivity.Online, LinkActivity.Online, LinkActivity.Paused), graph.map { it.activity })
        assertTrue(graph.first().desktop)
        assertFalse(graph.last().desktop)
        assertTrue(base.copy(pairedPeers = emptyList()).constellation().isEmpty())
    }

    @Test fun directionsRequireBothTrustAndAnActiveLocalConnection() {
        val active = base.copy(sendingPeerIds = ids, receivingPeerIds = setOf(peers[1].deviceId))
        assertEquals(listOf(LinkActivity.Sending, LinkActivity.Both, LinkActivity.Paused), active.constellation().map { it.activity })
        assertEquals(LinkActivity.Receiving, active.copy(sendingPeerIds = emptySet()).constellation()[1].activity)
        for (stopped in listOf(active.copy(connectedPeerIds = emptySet()), active.copy(activeLanSummary = null), active.copy(enabled = false))) {
            assertFalse(stopped.constellation().any { it.activity.connected })
        }
    }

    @Test fun repeatedPageActionsStayInsideTheRoster() {
        var page = 1
        repeat(3) { page = nextConstellationPage(page, -1, 3) }
        assertEquals(0, page)
        repeat(4) { page = nextConstellationPage(page, 1, 3) }
        assertEquals(2, page)
    }

    @Test fun pagesKeepDeviceIdentityWhenActivityChanges() {
        val roster = (1..8).map { peer(it) }
        val many = base.copy(pairedPeers = roster + roster.first())
        val graph = many.constellation()
        assertEquals(8, graph.size)
        assertEquals(graph.map { it.id }, many.copy(pairedPeers = roster.reversed(), sendingPeerIds = ids).constellation().map { it.id })
        assertEquals(8, graph.chunked(3).flatten().distinctBy { it.id }.size)
        for (n in 0..3) for (width in listOf(216f, 286f, 665f, 1000f)) {
            val positions = constellationLayout(width, 240f, listOf(true) + List(n) { false })
            assertEquals(n + 1, positions.size)
            for (p in positions) {
                assertTrue(p.x > 0 && p.x < width && p.scale > 0)
                assertTrue(p.y > 0 && p.y + p.scale + 22 < 240)
            }
        }
    }
}
