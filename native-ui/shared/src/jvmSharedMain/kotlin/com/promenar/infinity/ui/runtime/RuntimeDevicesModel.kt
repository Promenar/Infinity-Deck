package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.ui.sync.constellation

/** 星渡与设备列表以同一组已验证的对端为准，不能从同步中推断流量方向。 */
internal fun RealtimeSyncStatus.devicesSummary(): String {
    if (activePairing != null) return "待核对"
    if (!enabled) return "已暂停"
    val peers = constellation()
    if (peers.isEmpty()) return if (nearbyPeers.isEmpty()) "未配对" else "待配对"
    if (peers.all { it.activity == com.promenar.infinity.ui.sync.LinkActivity.Paused }) return "已暂停"
    val connected = peers.filter { it.activity.connected }
    val send = connected.any { it.activity.send }
    val receive = connected.any { it.activity.receive }
    return when {
        send && receive -> "双向传输"
        send -> "发送中"
        receive -> "接收中"
        connected.any { it.id in syncingPeerIds } -> "同步中"
        connected.isEmpty() -> "未连接"
        else -> "${connected.size} 台连接"
    }
}

internal fun RealtimeSyncStatus.syncTargets(): List<DeviceId> =
    if (!enabled || activePairing != null) emptyList()
    else pairedPeers.filter { it.state == PeerTrustState.ACTIVE && it.deviceId !in syncingPeerIds }
        .map { it.deviceId }.distinct()
