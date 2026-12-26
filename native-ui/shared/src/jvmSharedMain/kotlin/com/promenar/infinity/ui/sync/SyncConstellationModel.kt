package com.promenar.infinity.ui.sync

import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus

/** 只投影本机已认证的邻接关系。多个对端同时在线不能证明它们互连。 */
internal enum class LinkActivity(val connected: Boolean, val send: Boolean = false, val receive: Boolean = false) {
    Offline(false), Paused(false), Online(true), Sending(true, send = true), Receiving(true, receive = true), Both(true, true, true),
}

internal data class ConstellationPeer(
    val id: DeviceId, val name: String, val desktop: Boolean, val activity: LinkActivity,
)

internal fun String?.isSyncComputer(): Boolean {
    val label = orEmpty().lowercase()
    return listOf("mac", "desktop", "linux", "win").any { it in label }
}

internal fun RealtimeSyncStatus.constellation(): List<ConstellationPeer> = pairedPeers.asSequence()
    .filter { it.state == PeerTrustState.ACTIVE || it.state == PeerTrustState.PAUSED }
    .distinctBy { it.deviceId }
    .sortedBy { it.deviceId }
    .map { peer ->
        val id = peer.deviceId
        val activity = when {
            peer.state == PeerTrustState.PAUSED -> LinkActivity.Paused
            !enabled || activeLanSummary.isNullOrBlank() || id !in connectedPeerIds -> LinkActivity.Offline
            id in sendingPeerIds && id in receivingPeerIds -> LinkActivity.Both
            id in sendingPeerIds -> LinkActivity.Sending
            id in receivingPeerIds -> LinkActivity.Receiving
            else -> LinkActivity.Online
        }
        ConstellationPeer(id, realtimePeerDisplayTitle(peer), peer.platform.isSyncComputer(), activity)
    }.toList()

internal fun nextConstellationPage(page: Int, step: Int, pages: Int) = (page + step).coerceIn(0, pages - 1)

internal data class DevicePose(val x: Float, val y: Float, val scale: Float, val desktop: Boolean)

/** 星渡的三维模型投影按视口限幅，为每个设备留出独立的名字和点击区。 */
internal fun constellationLayout(width: Float, height: Float, computers: List<Boolean>): List<DevicePose> {
    val slots = when (computers.size) {
        1 -> listOf(Triple(.5f, .43f, .383f))
        2 -> listOf(Triple(.194f, .426f, .35f), Triple(.806f, .426f, .35f))
        3 -> listOf(Triple(.204f, .43f, .29f), Triple(.772f, .198f, .191f), Triple(.772f, .700f, .191f))
        else -> listOf(Triple(.183f, .437f, .229f), Triple(.831f, .437f, .189f), Triple(.556f, .16f, .161f), Triple(.556f, .711f, .149f))
    }
    return computers.mapIndexed { index, desktop ->
        val (x, y, s) = slots[index]
        val widthLimit = when (computers.size) {
            1 -> .287f
            2 -> if (desktop) .179f else .21f
            else -> if (desktop) .153f else .183f
        }
        DevicePose(x * width, y * height, minOf(s * height, width * widthLimit), desktop)
    }
}
