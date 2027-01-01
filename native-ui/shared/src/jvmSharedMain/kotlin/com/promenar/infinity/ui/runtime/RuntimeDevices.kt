package com.promenar.infinity.ui.runtime

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.*
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DEVICE_SYNC_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

internal val LocalRuntimeDevices = staticCompositionLocalOf<RealtimeSyncCoordinator?> { null }

@Composable
internal expect fun RuntimeDevicesScanner(invalid: Boolean, onScanned: (String) -> Unit)

@Composable
internal fun runtimeDevicesSummary(): String {
    val coordinator = LocalRuntimeDevices.current ?: return "未观测"
    val status by coordinator.status.collectAsState()
    return remember(status) { status.devicesSummary() }
}

@Composable
internal fun RuntimeDevicesPage(active: Boolean = true, onSettings: () -> Unit = {}) {
    val coordinator = LocalRuntimeDevices.current
    if (coordinator == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("同步服务暂不可用", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    key(coordinator) { RuntimeDevicesContent(coordinator, active, onSettings) }
}

@Composable
private fun RuntimeDevicesContent(coordinator: RealtimeSyncCoordinator, active: Boolean, onSettings: () -> Unit) {
    val status by coordinator.status.collectAsState()
    val scope = rememberCoroutineScope()
    val notices = LocalInfinityNoticeController.current
    val feedback = remember { mutableStateMapOf<DeviceId, RealtimePeerManualFeedback>() }
    val jobs = remember { mutableMapOf<DeviceId, Job>() }
    var changing by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf<DiscoveryEvent.Discovered?>(null) }
    var qr by remember { mutableStateOf(false) }
    val motion = rememberAnimationsEnabled()
    val available = active && !changing && pairing == null && status.activePairing == null
    val peers = remember(status) { status.constellation() }
    val paired = remember(status) { status.pairedPeers.associateBy { it.deviceId } }
    val busy = status.syncingPeerIds.isNotEmpty() || feedback.values.any { it == RealtimePeerManualFeedback.Checking }

    LaunchedEffect(status.activePairing, status.enabled) {
        if (status.activePairing != null || !status.enabled) qr = false
    }
    LaunchedEffect(status.connectedPeerIds, status.enabled, paired.keys) {
        feedback.keys.toList().forEach { id ->
            if (!status.enabled || id !in paired) {
                jobs.remove(id)?.cancel()
                feedback.remove(id)
            } else if (id in status.connectedPeerIds &&
                (feedback[id] is RealtimePeerManualFeedback.Offline || feedback[id] is RealtimePeerManualFeedback.Reconnecting)
            ) feedback.remove(id)
        }
    }

    fun change(block: suspend () -> Unit) {
        if (!available || changing) return
        changing = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notices?.show(InfinityNoticeSeverity.ERROR, "同步设置未更新", source = com.promenar.infinity.ui.common.InfinityNoticeSource.SYNC)
            } finally {
                changing = false
            }
        }
    }
    fun sync(id: DeviceId) {
        if (!available || id !in coordinator.status.value.syncTargets() ||
            feedback[id] == RealtimePeerManualFeedback.Checking) return
        jobs.remove(id)?.cancel()
        jobs[id] = scope.launch {
            executeManualPeerSync(coordinator, id) { value ->
                if (value == null) feedback.remove(id) else feedback[id] = value
            }
        }
    }
    fun pair(peer: DiscoveryEvent.Discovered) {
        val current = coordinator.status.value
        if (!available || pairing != null || !current.enabled || current.activePairing != null ||
            peer !in current.nearbyPeers) return
        pairing = peer
        scope.launch {
            try {
                // 正式核对码与同步范围均由两端根部的 RealtimePairingDialogHost 确认。
                coordinator.beginPairing(PairingTarget.DiscoveredPeer(peer.serviceInstance, peer.path))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notices?.show(InfinityNoticeSeverity.ERROR, "配对未完成", source = com.promenar.infinity.ui.common.InfinityNoticeSource.SYNC)
            } finally {
                pairing = null
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize().testTag("runtime-devices"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp)) {
        item("constellation") {
            CompositionLocalProvider(LocalMotionPaused provides
                (LocalMotionPaused.current || !active || !motion || qr || status.activePairing != null || peers.isEmpty())) {
                SyncConstellation(status)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (peers.isEmpty()) "设备同步" else "已配对设备", Modifier.weight(1f),
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                val hint = when {
                    !status.enabled -> "已暂停"
                    status.activePairing != null -> "待核对"
                    status.lastGlobalError != null -> "同步异常"
                    status.activeLanSummary.isNullOrBlank() -> "无局域网"
                    else -> "局域网"
                }
                Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                InfinityIconButton(Icons.Rounded.QrCode2, "扫码配对", { qr = true },
                    size = InfinityIconButtonSize.Compact, enabled = available && status.enabled)
                InfinityIconButton(Icons.Rounded.Settings, "跨设备同步设置", onSettings,
                    size = InfinityIconButtonSize.Compact, enabled = available)
            }
        }
        itemsIndexed(peers, key = { _, peer -> peer.id.value }) { i, point ->
            if (i > 0) DeviceDivider()
            val peer = paired.getValue(point.id)
            val paused = point.activity == LinkActivity.Paused
            val checking = feedback[point.id] == RealtimePeerManualFeedback.Checking
            DeviceLine(peer, point.activity, status, feedback[point.id],
                enabled = available && status.enabled && !checking && point.id !in status.syncingPeerIds,
                onAction = {
                    if (paused) change {
                        val current = coordinator.status.value
                        if (current.enabled && current.pairedPeers.any {
                            it.deviceId == peer.deviceId && it.state == PeerTrustState.PAUSED &&
                                it.trustGeneration == peer.trustGeneration
                        }) coordinator.setPeerPaused(peer.deviceId, false)
                    } else sync(peer.deviceId)
                })
        }
        item("controls") {
            val enabled = status.enabled
            val targets = status.syncTargets()
            InfinityPillRow(Modifier.fillMaxWidth().padding(top = 8.dp), spacing = 9.dp) {
                InfinityButton(if (enabled) "暂停同步" else "恢复同步", {
                    change { if (coordinator.status.value.enabled == enabled) coordinator.setEnabled(!enabled) }
                }, variant = if (enabled) InfinityButtonVariant.Outline else InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact, enabled = available,
                    icon = if (enabled) Icons.Rounded.Pause else Icons.Rounded.PlayArrow)
                if (peers.isNotEmpty()) {
                    InfinityButton(if (busy) "同步中" else "立即同步", { targets.forEach(::sync) },
                        variant = InfinityButtonVariant.AccentSurface, size = InfinityButtonSize.Compact,
                        enabled = available && !busy && targets.isNotEmpty(), icon = Icons.Rounded.Sync)
                }
            }
        }
        if (status.enabled && status.nearbyPeers.isNotEmpty()) {
            item("nearby") {
                Text("附近的设备", Modifier.padding(top = 16.dp, bottom = 5.dp), fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            }
            itemsIndexed(status.nearbyPeers) { i, nearby ->
                if (i > 0) DeviceDivider()
                Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Devices, null, Modifier.size(34.dp).padding(6.dp), MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        val tag = nearby.serviceInstance.removePrefix("infd-").take(8).uppercase()
                        Text("设备 $tag", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(nearby.endpoints.firstOrNull()?.let(::formatRealtimeEndpoint) ?: nearby.path.interfaceName,
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    InfinityButton(if (pairing == nearby) "配对中" else "配对", { pair(nearby) },
                        variant = InfinityButtonVariant.AccentSurface, size = InfinityButtonSize.Compact,
                        enabled = available, icon = Icons.Rounded.AddLink)
                }
            }
        } else if (peers.isEmpty() && status.enabled) {
            item("empty") {
                Box(Modifier.fillMaxWidth().heightIn(min = 90.dp), contentAlignment = Alignment.Center) {
                    Text("暂未发现附近的设备", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
            }
        }
    }
    if (qr && status.enabled && status.activePairing == null) {
        RealtimeQrPairingDialog(coordinator, scannerContent = { invalid, scanned ->
            RuntimeDevicesScanner(invalid, scanned)
        }, onDismiss = { qr = false })
    }
}

@Composable
private fun DeviceDivider() {
    HorizontalDivider(Modifier.padding(start = 44.dp), thickness = .65.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(.55f))
}

@Composable
private fun DeviceLine(
    peer: PeerTrust,
    activity: LinkActivity,
    status: RealtimeSyncStatus,
    feedback: RealtimePeerManualFeedback?,
    enabled: Boolean,
    onAction: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val paused = activity == LinkActivity.Paused
    val label = when {
        paused || !status.enabled -> "已暂停"
        activity.send && activity.receive -> "双向传输"
        activity.send -> "发送中"
        activity.receive -> "接收中"
        peer.deviceId in status.syncingPeerIds -> "同步中"
        feedback == RealtimePeerManualFeedback.Checking -> "核对中"
        feedback == RealtimePeerManualFeedback.SyncedChanges -> "已同步"
        feedback == RealtimePeerManualFeedback.AlignedUpToDate -> "已是最新"
        feedback == RealtimePeerManualFeedback.Reconnecting -> "重连中"
        feedback is RealtimePeerManualFeedback.Failed -> "同步失败"
        feedback is RealtimePeerManualFeedback.Offline -> "离线"
        activity.connected -> "已连接"
        else -> "离线"
    }
    val tint = when {
        feedback is RealtimePeerManualFeedback.Failed -> MaterialTheme.infinityDomainColors.warning
        activity.send || activity.receive || peer.deviceId in status.syncingPeerIds -> c.primary
        activity.connected -> MaterialTheme.infinityDomainColors.success
        else -> c.onSurfaceVariant
    }
    val title = realtimePeerDisplayTitle(peer)
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).background(tint.copy(.085f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center) {
            Icon(realtimeSyncPeerIcon(peer.platform), null, Modifier.size(19.dp), tint)
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 6.dp)) {
            Text(title, fontSize = 14.sp, lineHeight = 20.sp, color = c.onSurface, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            val last = status.lastSyncedAtByPeer[peer.deviceId]
            val time = remember(last) {
                last?.let { DEVICE_SYNC_TIME_FORMATTER.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) }
            }
            InfinityMetaLine(listOfNotNull(peer.platform, time?.let { "上次同步 $it" }), color = c.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp), maxLines = 1)
        }
        if (activity.send != activity.receive) {
            Icon(if (activity.send) Icons.Rounded.NorthEast else Icons.Rounded.SouthWest, null, Modifier.size(14.dp), tint)
            Spacer(Modifier.width(3.dp))
        }
        Crossfade(label, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            animationSpec = tween(if (rememberAnimationsEnabled()) 155 else 0), label = "设备状态") { text ->
            Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        InfinityIconButton(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Sync,
            if (paused) "恢复 $title 的同步" else "立即同步 $title", onAction,
            size = InfinityIconButtonSize.Compact, enabled = enabled)
    }
}
