package com.promenar.infinity.ui.sync

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DiscoveryEvent
import com.promenar.infinity.data.sync.realtime.GeneratedPairingQr
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import com.promenar.infinity.data.sync.realtime.PairingTarget
import com.promenar.infinity.data.sync.realtime.PeerTrust
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.RealtimeSyncCoordinator
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.data.sync.realtime.SyncPeerNowResult
import com.promenar.infinity.recording.RecordingSyncMode
import com.promenar.infinity.data.sync.realtime.transport.unscopedAddress
import com.promenar.infinity.data.sync.realtime.trust.RealtimePairingQrPayload
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.sync_action_refresh
import com.promenar.infinity.resources.sync_recording_mode_off
import com.promenar.infinity.resources.sync_recording_mode_off_desc
import com.promenar.infinity.resources.sync_recording_mode_text_and_m4a
import com.promenar.infinity.resources.sync_recording_mode_text_and_m4a_desc
import com.promenar.infinity.resources.sync_recording_mode_text_only
import com.promenar.infinity.resources.sync_recording_mode_text_only_desc
import com.promenar.infinity.resources.sync_recording_mode_title
import com.promenar.infinity.resources.sync_qr_content_desc
import com.promenar.infinity.resources.sync_qr_expires_in
import com.promenar.infinity.resources.sync_rt_action_qr_pair
import com.promenar.infinity.resources.sync_rt_error_banner_prefix
import com.promenar.infinity.resources.sync_rt_error_pair_failed
import com.promenar.infinity.resources.sync_rt_global_secrets_desc
import com.promenar.infinity.resources.sync_rt_global_secrets_title
import com.promenar.infinity.resources.sync_rt_local_device_prefix
import com.promenar.infinity.resources.sync_rt_master_switch_cd
import com.promenar.infinity.resources.sync_rt_physical_lan_tag
import com.promenar.infinity.resources.sync_rt_nearby_action_pair
import com.promenar.infinity.resources.sync_rt_nearby_device_title
import com.promenar.infinity.resources.sync_rt_nearby_disabled_desc
import com.promenar.infinity.resources.sync_rt_nearby_empty_desc
import com.promenar.infinity.resources.sync_rt_nearby_empty_title
import com.promenar.infinity.resources.sync_rt_nearby_pairing_busy
import com.promenar.infinity.resources.sync_rt_paired_empty_desc
import com.promenar.infinity.resources.sync_rt_paired_empty_title
import com.promenar.infinity.resources.sync_rt_peer_action_pause
import com.promenar.infinity.resources.sync_rt_peer_action_resume
import com.promenar.infinity.resources.sync_rt_peer_action_sync_now
import com.promenar.infinity.resources.sync_rt_peer_action_unpair
import com.promenar.infinity.resources.sync_rt_peer_btn_checking
import com.promenar.infinity.resources.sync_rt_peer_btn_reconnecting
import com.promenar.infinity.resources.sync_rt_peer_btn_retry
import com.promenar.infinity.resources.sync_rt_peer_checking
import com.promenar.infinity.resources.sync_rt_peer_feedback_failed
import com.promenar.infinity.resources.sync_rt_peer_feedback_offline
import com.promenar.infinity.resources.sync_rt_peer_feedback_reconnecting
import com.promenar.infinity.resources.sync_rt_peer_feedback_synced
import com.promenar.infinity.resources.sync_rt_peer_feedback_uptodate
import com.promenar.infinity.resources.sync_rt_peer_reconnecting
import com.promenar.infinity.resources.sync_rt_peer_last_days
import com.promenar.infinity.resources.sync_rt_peer_last_hours
import com.promenar.infinity.resources.sync_rt_peer_last_just_now
import com.promenar.infinity.resources.sync_rt_peer_last_minutes
import com.promenar.infinity.resources.sync_rt_peer_last_never
import com.promenar.infinity.resources.sync_rt_peer_secrets_desc
import com.promenar.infinity.resources.sync_rt_peer_secrets_title
import com.promenar.infinity.resources.sync_rt_peer_status_offline
import com.promenar.infinity.resources.sync_rt_peer_status_online
import com.promenar.infinity.resources.sync_rt_peer_status_paused
import com.promenar.infinity.resources.sync_rt_peer_status_syncing
import com.promenar.infinity.resources.sync_rt_peer_syncing_detail
import com.promenar.infinity.resources.sync_rt_qr_close
import com.promenar.infinity.resources.sync_rt_qr_dialog_title
import com.promenar.infinity.resources.sync_rt_qr_generate_failed
import com.promenar.infinity.resources.sync_rt_qr_invalid_code
import com.promenar.infinity.resources.sync_rt_qr_show_hint
import com.promenar.infinity.resources.sync_rt_qr_tab_scan
import com.promenar.infinity.resources.sync_rt_qr_tab_show
import com.promenar.infinity.resources.sync_rt_sas_code_label
import com.promenar.infinity.resources.sync_rt_sas_confirm
import com.promenar.infinity.resources.sync_rt_sas_desc
import com.promenar.infinity.resources.sync_rt_sas_expires_in
import com.promenar.infinity.resources.sync_rt_sas_secrets_desc
import com.promenar.infinity.resources.sync_rt_sas_secrets_title
import com.promenar.infinity.resources.sync_rt_sas_title
import com.promenar.infinity.resources.sync_rt_section_nearby
import com.promenar.infinity.resources.sync_rt_section_nearby_hint
import com.promenar.infinity.resources.sync_rt_section_paired
import com.promenar.infinity.resources.sync_rt_section_paired_hint
import com.promenar.infinity.resources.sync_rt_status_disabled
import com.promenar.infinity.resources.sync_rt_status_enabled
import com.promenar.infinity.resources.sync_rt_status_no_lan
import com.promenar.infinity.resources.sync_rt_unpair_cancel
import com.promenar.infinity.resources.sync_rt_unpair_confirm
import com.promenar.infinity.resources.sync_rt_unpair_desc
import com.promenar.infinity.resources.sync_rt_unpair_title
import com.promenar.infinity.resources.sync_rt_workspace_note_desc
import com.promenar.infinity.resources.sync_rt_workspace_note_title
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 已配对设备的展示状态分类（供移动端详情页与桌面端悬浮监控窗复用）。 */
enum class RealtimePeerVisualState {
    SYNCING,
    ONLINE,
    PAUSED,
    OFFLINE,
}

/** 桌面端左下角同步图标状态点映射。 */
enum class RealtimeRailIndicatorState {
    OFF,
    SYNCING,
    NEARBY,
    ONLINE,
    IDLE,
}

/** 按对端信任状态、实时连链与同步标志计算统一视觉状态。 */
fun resolveRealtimePeerVisualState(
    peer: PeerTrust,
    status: RealtimeSyncStatus,
): RealtimePeerVisualState = when {
    peer.state == PeerTrustState.PAUSED -> RealtimePeerVisualState.PAUSED
    !status.enabled -> RealtimePeerVisualState.OFFLINE
    peer.deviceId in status.syncingPeerIds -> RealtimePeerVisualState.SYNCING
    peer.deviceId in status.connectedPeerIds -> RealtimePeerVisualState.ONLINE
    else -> RealtimePeerVisualState.OFFLINE
}

/** 按当前整体状态推导桌面导航轨状态点颜色与动效语义。 */
fun resolveRealtimeRailIndicatorState(status: RealtimeSyncStatus): RealtimeRailIndicatorState = when {
    !status.enabled || status.activeLanSummary == null -> RealtimeRailIndicatorState.OFF
    status.syncingPeerIds.isNotEmpty() -> RealtimeRailIndicatorState.SYNCING
    status.nearbyPeers.isNotEmpty() -> RealtimeRailIndicatorState.NEARBY
    status.connectedPeerIds.isNotEmpty() -> RealtimeRailIndicatorState.ONLINE
    else -> RealtimeRailIndicatorState.IDLE
}

/** 格式化数值端点供 UI 展示（IPv4 为 host:port，IPv6 为 [host]:port）。 */
fun formatRealtimeEndpoint(endpoint: NumericEndpoint): String {
    val host = unscopedAddress(endpoint.addressBytes).hostAddress.orEmpty()
    return if (endpoint.addressBytes.size == 16) "[$host]:${endpoint.port}" else "$host:${endpoint.port}"
}

/** 依据对端平台文案选择合适的矢量设备图标（零 Emoji）。 */
fun realtimeSyncPeerIcon(platform: String?): ImageVector {
    return if (platform.isSyncComputer()) {
        Icons.Rounded.LaptopMac
    } else {
        Icons.Rounded.PhoneAndroid
    }
}

/** 计算已配对设备的可读名称，缺失时降级为短设备标识。 */
fun realtimePeerDisplayTitle(peer: PeerTrust): String =
    peer.displayName?.takeIf { it.isNotBlank() } ?: peer.deviceId.value.take(8)

/** 解析实时同步二维码文本是否合法（不暴露明文令牌）。 */
fun isValidRealtimePairingQr(rawText: String): Boolean =
    runCatching { RealtimePairingQrPayload.decode(rawText)?.use { true } ?: false }.getOrDefault(false)

/** 上次对齐距今时间的纯逻辑分档，便于双端复用与边界单测。 */
sealed interface RealtimeLastSyncedBucket {
    data object Syncing : RealtimeLastSyncedBucket
    data object Never : RealtimeLastSyncedBucket
    data object JustNow : RealtimeLastSyncedBucket
    data class Minutes(val count: Int) : RealtimeLastSyncedBucket
    data class Hours(val count: Int) : RealtimeLastSyncedBucket
    data class Days(val count: Int) : RealtimeLastSyncedBucket
}

fun resolveRealtimeLastSyncedBucket(
    lastSyncedAtMs: Long?,
    nowMs: Long,
    isSyncing: Boolean,
): RealtimeLastSyncedBucket {
    if (isSyncing) return RealtimeLastSyncedBucket.Syncing
    if (lastSyncedAtMs == null || lastSyncedAtMs <= 0L) return RealtimeLastSyncedBucket.Never
    val elapsedSec = ((nowMs - lastSyncedAtMs) / 1_000L).coerceAtLeast(0L)
    return when {
        elapsedSec < 60L -> RealtimeLastSyncedBucket.JustNow
        elapsedSec < 3_600L -> RealtimeLastSyncedBucket.Minutes((elapsedSec / 60L).toInt().coerceAtLeast(1))
        elapsedSec < 86_400L -> RealtimeLastSyncedBucket.Hours((elapsedSec / 3_600L).toInt().coerceAtLeast(1))
        else -> RealtimeLastSyncedBucket.Days((elapsedSec / 86_400L).toInt().coerceAtLeast(1))
    }
}

/** 格式化上次对齐距今时间（供移动端与桌面悬浮窗复用）。 */
@Composable
fun formatRealtimeLastSyncedText(
    lastSyncedAtMs: Long?,
    nowMs: Long,
    isSyncing: Boolean,
): String = when (val bucket = resolveRealtimeLastSyncedBucket(lastSyncedAtMs, nowMs, isSyncing)) {
    RealtimeLastSyncedBucket.Syncing -> stringResource(Res.string.sync_rt_peer_syncing_detail)
    RealtimeLastSyncedBucket.Never -> stringResource(Res.string.sync_rt_peer_last_never)
    RealtimeLastSyncedBucket.JustNow -> stringResource(Res.string.sync_rt_peer_last_just_now)
    is RealtimeLastSyncedBucket.Minutes -> stringResource(Res.string.sync_rt_peer_last_minutes, bucket.count)
    is RealtimeLastSyncedBucket.Hours -> stringResource(Res.string.sync_rt_peer_last_hours, bucket.count)
    is RealtimeLastSyncedBucket.Days -> stringResource(Res.string.sync_rt_peer_last_days, bucket.count)
}

/** 手动点击「同步」的行内原地反馈状态（零高度变化，绝不展开外挂通知条）。 */
sealed interface RealtimePeerManualFeedback {
    data object Checking : RealtimePeerManualFeedback
    data object AlignedUpToDate : RealtimePeerManualFeedback
    data object SyncedChanges : RealtimePeerManualFeedback
    data object Reconnecting : RealtimePeerManualFeedback
    data class Offline(val reason: String? = null) : RealtimePeerManualFeedback
    data class Failed(val reason: String? = null) : RealtimePeerManualFeedback
}

/** 驱动单设备的手动同步请求，保证至少 260ms 核对态防闪屏并在 2.6s 后自动收拢成功反馈。 */
suspend fun executeManualPeerSync(
    coordinator: RealtimeSyncCoordinator,
    deviceId: DeviceId,
    onFeedback: (RealtimePeerManualFeedback?) -> Unit,
) {
    onFeedback(RealtimePeerManualFeedback.Checking)
    val startedAt = System.currentTimeMillis()
    val result = runCatching { coordinator.syncPeerNow(deviceId) }
        .getOrElse { SyncPeerNowResult.Failed(it.message.orEmpty()) }
    val elapsed = System.currentTimeMillis() - startedAt
    if (elapsed < 260L) delay(260L - elapsed)
    val feedback = when (result) {
        SyncPeerNowResult.AlignedUpToDate -> RealtimePeerManualFeedback.AlignedUpToDate
        SyncPeerNowResult.SyncedChanges -> RealtimePeerManualFeedback.SyncedChanges
        SyncPeerNowResult.Reconnecting -> RealtimePeerManualFeedback.Reconnecting
        is SyncPeerNowResult.Offline -> RealtimePeerManualFeedback.Offline(result.reason)
        SyncPeerNowResult.Paused, SyncPeerNowResult.Disabled -> null
        is SyncPeerNowResult.Failed -> RealtimePeerManualFeedback.Failed(result.message)
    }
    onFeedback(feedback)
    if (feedback is RealtimePeerManualFeedback.AlignedUpToDate ||
        feedback is RealtimePeerManualFeedback.SyncedChanges
    ) {
        delay(2_600L)
        onFeedback(null)
    }
}

/** 局域网实时同步主视图（Android 与 macOS 共享，1:1 对齐已确认原型）。 */
@Composable
internal fun RealtimeLanSyncContent(
    coordinator: RealtimeSyncCoordinator,
    onOpenQrPairing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status by coordinator.status.collectAsState()
    val scope = rememberCoroutineScope()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pairingInstance by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var pendingUnpairPeer by remember { mutableStateOf<PeerTrust?>(null) }
    var manualFeedbackByPeer by remember { mutableStateOf<Map<DeviceId, RealtimePeerManualFeedback>>(emptyMap()) }
    val syncJobs = remember { mutableMapOf<DeviceId, kotlinx.coroutines.Job>() }

    LaunchedEffect(status.connectedPeerIds, status.lastSyncedAtByPeer) {
        manualFeedbackByPeer = manualFeedbackByPeer.filterNot { (id, fb) ->
            id in status.connectedPeerIds && (fb is RealtimePeerManualFeedback.Offline || fb is RealtimePeerManualFeedback.Reconnecting)
        }
    }

    LaunchedEffect(status.lastSyncedAtByPeer, status.connectedPeerIds) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    LaunchedEffect(status.activePairing) {
        if (status.activePairing != null) {
            pairingInstance = null
            actionError = null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RealtimeStatusBannerCard(
            status = status,
            onToggleEnabled = { enabled ->
                actionError = null
                scope.launch {
                    runCatching { coordinator.setEnabled(enabled) }
                        .onFailure { actionError = it.message }
                }
            },
            onToggleGlobalSecrets = { enabled ->
                actionError = null
                scope.launch {
                    runCatching { coordinator.setSecretsEnabled(enabled) }
                        .onFailure { actionError = it.message }
                }
            },
            onSelectRecordingSyncMode = { mode ->
                actionError = null
                scope.launch {
                    runCatching { coordinator.setRecordingSyncMode(mode) }
                        .onFailure { actionError = it.message }
                }
            },
        )

        val bannerError = actionError ?: status.lastGlobalError
        if (bannerError != null) {
            RealtimeInlineErrorBanner(message = bannerError)
        }

        RealtimeSectionHeader(
            title = stringResource(Res.string.sync_rt_section_paired, status.pairedPeers.size),
            hint = stringResource(Res.string.sync_rt_section_paired_hint),
        )

        if (status.pairedPeers.isEmpty()) {
            RealtimeEmptyCard(
                icon = Icons.Rounded.Devices,
                title = stringResource(Res.string.sync_rt_paired_empty_title),
                description = stringResource(Res.string.sync_rt_paired_empty_desc),
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                status.pairedPeers.forEach { peer ->
                    RealtimePairedPeerCard(
                        peer = peer,
                        status = status,
                        nowMs = nowMs,
                        manualFeedback = manualFeedbackByPeer[peer.deviceId],
                        onSyncNow = {
                            actionError = null
                            syncJobs[peer.deviceId]?.cancel()
                            syncJobs[peer.deviceId] = scope.launch {
                                executeManualPeerSync(coordinator, peer.deviceId) { fb ->
                                    manualFeedbackByPeer = if (fb == null) {
                                        manualFeedbackByPeer - peer.deviceId
                                    } else {
                                        manualFeedbackByPeer + (peer.deviceId to fb)
                                    }
                                    nowMs = System.currentTimeMillis()
                                }
                            }
                        },
                        onSetPaused = { paused ->
                            actionError = null
                            scope.launch {
                                runCatching { coordinator.setPeerPaused(peer.deviceId, paused) }
                                    .onFailure { actionError = it.message }
                            }
                        },
                        onToggleSecrets = { enabled ->
                            actionError = null
                            scope.launch {
                                runCatching { coordinator.setPeerSecretsEnabled(peer.deviceId, enabled) }
                                    .onFailure { actionError = it.message }
                            }
                        },
                        onRequestUnpair = { pendingUnpairPeer = peer },
                    )
                }
            }
        }

        RealtimeSectionHeader(
            title = stringResource(Res.string.sync_rt_section_nearby, status.nearbyPeers.size),
            hint = stringResource(Res.string.sync_rt_section_nearby_hint),
        )

        if (!status.enabled) {
            RealtimeEmptyCard(
                icon = Icons.Rounded.WifiOff,
                title = stringResource(Res.string.sync_rt_status_disabled),
                description = stringResource(Res.string.sync_rt_nearby_disabled_desc),
            )
        } else if (status.nearbyPeers.isEmpty()) {
            RealtimeEmptyCard(
                icon = Icons.Rounded.Wifi,
                title = stringResource(Res.string.sync_rt_nearby_empty_title),
                description = stringResource(Res.string.sync_rt_nearby_empty_desc),
                actionText = stringResource(Res.string.sync_rt_action_qr_pair),
                actionIcon = Icons.Rounded.QrCode2,
                onAction = onOpenQrPairing,
            )
        } else {
            val pairFailedText = stringResource(Res.string.sync_rt_error_pair_failed)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                status.nearbyPeers.forEach { discovered ->
                    RealtimeNearbyPeerCard(
                        discovered = discovered,
                        busy = pairingInstance == discovered.serviceInstance,
                        onPair = {
                            actionError = null
                            pairingInstance = discovered.serviceInstance
                            scope.launch {
                                runCatching {
                                    coordinator.beginPairing(
                                        PairingTarget.DiscoveredPeer(discovered.serviceInstance, discovered.path),
                                    )
                                }.onFailure {
                                    actionError = pairFailedText
                                }
                                if (pairingInstance == discovered.serviceInstance) {
                                    pairingInstance = null
                                }
                            }
                        },
                    )
                }
            }
        }

        RealtimeWorkspaceIsolationNoteCard()
    }

    pendingUnpairPeer?.let { target ->
        RealtimeUnpairConfirmDialog(
            peerName = realtimePeerDisplayTitle(target),
            onConfirm = {
                pendingUnpairPeer = null
                actionError = null
                scope.launch {
                    runCatching { coordinator.revokePeer(target.deviceId) }
                        .onFailure { actionError = it.message }
                }
            },
            onDismiss = { pendingUnpairPeer = null },
        )
    }
}

@Composable
internal fun RealtimeStatusBannerCard(
    status: RealtimeSyncStatus,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleGlobalSecrets: (Boolean) -> Unit,
    onSelectRecordingSyncMode: (RecordingSyncMode) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val hasLan = !status.activeLanSummary.isNullOrBlank()
    val dotColor = when {
        !status.enabled -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
        !hasLan -> domain.warning
        status.syncingPeerIds.isNotEmpty() -> scheme.primary
        else -> domain.success
    }
    val iconTint = when {
        !status.enabled -> scheme.onSurfaceVariant
        !hasLan -> domain.warning
        else -> domain.success
    }
    val title = when {
        !status.enabled -> stringResource(Res.string.sync_rt_status_disabled)
        !hasLan -> stringResource(Res.string.sync_rt_status_no_lan)
        else -> stringResource(Res.string.sync_rt_status_enabled)
    }
    val masterSwitchCd = stringResource(Res.string.sync_rt_master_switch_cd)
    val globalSecretsTitle = stringResource(Res.string.sync_rt_global_secrets_title)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f), InfinityShapeTokens.Large)
            .testTag("sync_rt_status_card"),
        shape = InfinityShapeTokens.Large,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconTint.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (status.enabled && hasLan) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        RealtimeStatusDot(
                            color = dotColor,
                            pulsing = status.enabled && status.syncingPeerIds.isNotEmpty(),
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinityMetaLine(
                        segments = listOf(
                            stringResource(Res.string.sync_rt_local_device_prefix, status.localDeviceName),
                            stringResource(Res.string.sync_rt_physical_lan_tag),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Switch(
                    checked = status.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier
                        .semantics { contentDescription = masterSwitchCd }
                        .testTag("sync_rt_master_switch"),
                )
            }

            SyncConstellation(status)

            status.activeLanSummary?.takeIf { it.isNotBlank() }?.let { lanSummary ->
                SyncStatusPill(
                    text = lanSummary,
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    borderColor = scheme.outlineVariant.copy(alpha = 0.65f),
                    useMonospace = true,
                )
            }

            InfinityGroupDivider(startInset = 0.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = globalSecretsTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(Res.string.sync_rt_global_secrets_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = status.globalSecretsEnabled,
                    onCheckedChange = onToggleGlobalSecrets,
                    enabled = status.enabled,
                    modifier = Modifier
                        .semantics { contentDescription = globalSecretsTitle }
                        .testTag("sync_rt_global_secrets_switch"),
                )
            }

            InfinityGroupDivider(startInset = 0.dp)

            var recordingModeMenuOpen by remember { mutableStateOf(false) }
            LaunchedEffect(status.enabled) {
                if (!status.enabled) recordingModeMenuOpen = false
            }
            val recordingModeLabel = when (status.recordingSyncMode) {
                RecordingSyncMode.TEXT_AND_M4A -> stringResource(Res.string.sync_recording_mode_text_and_m4a)
                RecordingSyncMode.TEXT_ONLY -> stringResource(Res.string.sync_recording_mode_text_only)
                RecordingSyncMode.OFF -> stringResource(Res.string.sync_recording_mode_off)
            }
            // 副标题动态反映当前已选录音同步模式的简短说明，保持单行等高稳定。
            val recordingModeDesc = when (status.recordingSyncMode) {
                RecordingSyncMode.TEXT_AND_M4A -> stringResource(Res.string.sync_recording_mode_text_and_m4a_desc)
                RecordingSyncMode.TEXT_ONLY -> stringResource(Res.string.sync_recording_mode_text_only_desc)
                RecordingSyncMode.OFF -> stringResource(Res.string.sync_recording_mode_off_desc)
            }
            val recordingModeTitle = stringResource(Res.string.sync_recording_mode_title)
            val recordingMenuActive = recordingModeMenuOpen && status.enabled
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .infinityMenuHost(active = recordingMenuActive)
                    .semantics { stateDescription = recordingModeLabel }
                    .clickable(enabled = status.enabled, role = Role.Button, onClick = { recordingModeMenuOpen = true })
                    .infinityPointerHand(status.enabled)
                    .padding(vertical = 2.dp)
                    .testTag("sync_rt_recording_mode_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (status.enabled) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = recordingModeTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (status.enabled) scheme.onSurface else scheme.onSurface.copy(alpha = 0.45f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = recordingModeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant.copy(alpha = if (status.enabled) 1f else 0.45f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 3 项闭合枚举贴合行尾展开轻量下拉选单，移动端与桌面端交互一致。
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = recordingModeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (status.enabled && status.recordingSyncMode != RecordingSyncMode.OFF) {
                                scheme.primary
                            } else {
                                scheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = if (status.enabled) 1f else 0.45f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    InfinityDropdownMenu(
                        expanded = recordingMenuActive,
                        onDismissRequest = { recordingModeMenuOpen = false },
                        alignToAnchorEnd = true,
                    ) {
                        val options = listOf(
                            Triple(
                                RecordingSyncMode.TEXT_AND_M4A,
                                Icons.Rounded.Mic,
                                Res.string.sync_recording_mode_text_and_m4a,
                            ),
                            Triple(
                                RecordingSyncMode.TEXT_ONLY,
                                Icons.Rounded.Description,
                                Res.string.sync_recording_mode_text_only,
                            ),
                            Triple(
                                RecordingSyncMode.OFF,
                                Icons.Rounded.Block,
                                Res.string.sync_recording_mode_off,
                            ),
                        )
                        options.forEach { (mode, icon, labelRes) ->
                            InfinityMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = {
                                    Text(
                                        text = stringResource(labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                selected = status.recordingSyncMode == mode,
                                modifier = Modifier.testTag("sync_rt_recording_mode_${mode.name.lowercase()}"),
                                onClick = {
                                    recordingModeMenuOpen = false
                                    onSelectRecordingSyncMode(mode)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RealtimeSectionHeader(
    title: String,
    hint: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RealtimePairedPeerCard(
    peer: PeerTrust,
    status: RealtimeSyncStatus,
    nowMs: Long,
    manualFeedback: RealtimePeerManualFeedback? = null,
    onSyncNow: () -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onToggleSecrets: (Boolean) -> Unit,
    onRequestUnpair: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val visualState = resolveRealtimePeerVisualState(peer, status)
    val displayTitle = realtimePeerDisplayTitle(peer)
    val platformLabel = peer.platform?.takeIf { it.isNotBlank() }.orEmpty()
    val lastSyncedText = formatRealtimeLastSyncedText(
        lastSyncedAtMs = status.lastSyncedAtByPeer[peer.deviceId],
        nowMs = nowMs,
        isSyncing = visualState == RealtimePeerVisualState.SYNCING,
    )
    val inlineFeedbackText = when (manualFeedback) {
        RealtimePeerManualFeedback.Checking -> stringResource(Res.string.sync_rt_peer_checking)
        RealtimePeerManualFeedback.AlignedUpToDate -> stringResource(Res.string.sync_rt_peer_feedback_uptodate)
        RealtimePeerManualFeedback.SyncedChanges -> stringResource(Res.string.sync_rt_peer_feedback_synced)
        RealtimePeerManualFeedback.Reconnecting -> stringResource(Res.string.sync_rt_peer_feedback_reconnecting)
        is RealtimePeerManualFeedback.Offline -> stringResource(Res.string.sync_rt_peer_feedback_offline)
        is RealtimePeerManualFeedback.Failed -> stringResource(Res.string.sync_rt_peer_feedback_failed)
        null -> null
    }
    val metaSegments = when (manualFeedback) {
        RealtimePeerManualFeedback.Checking -> listOfNotNull(
            platformLabel.takeIf { it.isNotEmpty() },
            inlineFeedbackText,
        )
        RealtimePeerManualFeedback.Reconnecting -> listOfNotNull(
            stringResource(Res.string.sync_rt_peer_reconnecting),
            inlineFeedbackText,
        )
        is RealtimePeerManualFeedback.Offline, is RealtimePeerManualFeedback.Failed -> listOfNotNull(
            platformLabel.takeIf { it.isNotEmpty() },
            inlineFeedbackText,
        )
        RealtimePeerManualFeedback.AlignedUpToDate, RealtimePeerManualFeedback.SyncedChanges -> listOfNotNull(
            platformLabel.takeIf { it.isNotEmpty() },
            lastSyncedText,
            inlineFeedbackText,
        )
        null -> listOfNotNull(
            platformLabel.takeIf { it.isNotEmpty() },
            lastSyncedText,
            status.lastErrorByPeer[peer.deviceId],
        )
    }
    val metaColor = when (manualFeedback) {
        RealtimePeerManualFeedback.Checking -> scheme.primary
        RealtimePeerManualFeedback.AlignedUpToDate, RealtimePeerManualFeedback.SyncedChanges -> domain.success
        RealtimePeerManualFeedback.Reconnecting -> domain.warning
        is RealtimePeerManualFeedback.Offline, is RealtimePeerManualFeedback.Failed -> scheme.error
        null -> scheme.onSurfaceVariant
    }
    val cardBorderColor = when (manualFeedback) {
        RealtimePeerManualFeedback.AlignedUpToDate, RealtimePeerManualFeedback.SyncedChanges -> domain.success.copy(alpha = 0.45f)
        RealtimePeerManualFeedback.Reconnecting -> domain.warning.copy(alpha = 0.45f)
        is RealtimePeerManualFeedback.Offline, is RealtimePeerManualFeedback.Failed -> scheme.error.copy(alpha = 0.45f)
        else -> scheme.outlineVariant.copy(alpha = 0.55f)
    }
    val (badgeLabel, badgeContainer, badgeContent) = when (visualState) {
        RealtimePeerVisualState.ONLINE -> Triple(
            stringResource(Res.string.sync_rt_peer_status_online),
            domain.success.copy(alpha = 0.14f),
            domain.success,
        )
        RealtimePeerVisualState.SYNCING -> Triple(
            stringResource(Res.string.sync_rt_peer_status_syncing),
            scheme.primary.copy(alpha = 0.14f),
            scheme.primary,
        )
        RealtimePeerVisualState.PAUSED -> Triple(
            stringResource(Res.string.sync_rt_peer_status_paused),
            domain.warning.copy(alpha = 0.14f),
            domain.warning,
        )
        RealtimePeerVisualState.OFFLINE -> Triple(
            stringResource(Res.string.sync_rt_peer_status_offline),
            scheme.surfaceContainerHigh,
            scheme.onSurfaceVariant,
        )
    }
    val secretsTitle = stringResource(Res.string.sync_rt_peer_secrets_title)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, cardBorderColor, InfinityShapeTokens.Large)
            .testTag("sync_rt_peer_${peer.deviceId.value.take(8)}"),
        shape = InfinityShapeTokens.Large,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(scheme.surfaceContainerHigh)
                        .border(0.6.dp, scheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = realtimeSyncPeerIcon(peer.platform),
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        SyncStatusPill(
                            text = badgeLabel,
                            containerColor = badgeContainer,
                            contentColor = badgeContent,
                        )
                    }
                    InfinityMetaLine(
                        segments = metaSegments,
                        style = MaterialTheme.typography.bodySmall,
                        color = metaColor,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (peer.state == PeerTrustState.PAUSED) {
                    InfinityButton(
                        text = stringResource(Res.string.sync_rt_peer_action_resume),
                        onClick = { onSetPaused(false) },
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.PlayArrow,
                        enabled = status.enabled,
                    )
                } else {
                    val syncButtonText = when (manualFeedback) {
                        RealtimePeerManualFeedback.Checking -> stringResource(Res.string.sync_rt_peer_btn_checking)
                        RealtimePeerManualFeedback.Reconnecting -> stringResource(Res.string.sync_rt_peer_btn_reconnecting)
                        is RealtimePeerManualFeedback.Offline, is RealtimePeerManualFeedback.Failed ->
                            stringResource(Res.string.sync_rt_peer_btn_retry)
                        else -> stringResource(Res.string.sync_rt_peer_action_sync_now)
                    }
                    val syncBusy = visualState == RealtimePeerVisualState.SYNCING ||
                        manualFeedback == RealtimePeerManualFeedback.Checking ||
                        manualFeedback == RealtimePeerManualFeedback.Reconnecting
                    InfinityButton(
                        text = syncButtonText,
                        onClick = onSyncNow,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Sync,
                        enabled = status.enabled && !syncBusy,
                    )
                    InfinityButton(
                        text = stringResource(Res.string.sync_rt_peer_action_pause),
                        onClick = { onSetPaused(true) },
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Pause,
                        enabled = status.enabled,
                    )
                }
                Spacer(Modifier.weight(1f))
                InfinityButton(
                    text = stringResource(Res.string.sync_rt_peer_action_unpair),
                    onClick = onRequestUnpair,
                    variant = InfinityButtonVariant.DestructiveSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.LinkOff,
                )
            }

            InfinityGroupDivider(startInset = 0.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = if (peer.syncSecretsEnabled && status.globalSecretsEnabled) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = secretsTitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(Res.string.sync_rt_peer_secrets_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = peer.syncSecretsEnabled,
                    onCheckedChange = onToggleSecrets,
                    enabled = status.enabled && status.globalSecretsEnabled,
                    modifier = Modifier.semantics { contentDescription = "$displayTitle $secretsTitle" },
                )
            }
        }
    }
}

@Composable
private fun RealtimeNearbyPeerCard(
    discovered: DiscoveryEvent.Discovered,
    busy: Boolean,
    onPair: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val primaryEndpoint = discovered.endpoints.firstOrNull()?.let(::formatRealtimeEndpoint).orEmpty()
    val shortTag = discovered.serviceInstance.removePrefix("infd-").take(8).uppercase()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, domain.warning.copy(alpha = 0.35f), InfinityShapeTokens.Large)
            .testTag("sync_rt_nearby_${discovered.serviceInstance}"),
        shape = InfinityShapeTokens.Large,
        colors = CardDefaults.cardColors(containerColor = domain.warning.copy(alpha = 0.08f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(scheme.surfaceContainerLow)
                    .border(0.6.dp, domain.warning.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Devices,
                    contentDescription = null,
                    tint = domain.warning,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(Res.string.sync_rt_nearby_device_title, shortTag),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = primaryEndpoint.ifEmpty { discovered.path.interfaceName },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityButton(
                text = stringResource(if (busy) Res.string.sync_rt_nearby_pairing_busy else Res.string.sync_rt_nearby_action_pair),
                onClick = onPair,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                icon = if (busy) null else Icons.Rounded.Link,
                enabled = !busy,
            )
        }
    }
}

@Composable
private fun RealtimeEmptyCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionText: String? = null,
    actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f), InfinityShapeTokens.Large),
        shape = InfinityShapeTokens.Large,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (actionText != null && onAction != null) {
                InfinityButton(
                    text = actionText,
                    onClick = onAction,
                    variant = InfinityButtonVariant.Outline,
                    size = InfinityButtonSize.Compact,
                    icon = actionIcon,
                )
            }
        }
    }
}

@Composable
private fun RealtimeWorkspaceIsolationNoteCard() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, domain.warning.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = domain.warning.copy(alpha = 0.08f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = domain.warning,
                modifier = Modifier.size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(Res.string.sync_rt_workspace_note_title),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = domain.warning,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.sync_rt_workspace_note_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RealtimeInlineErrorBanner(message: String) {
    InfinityStatusStrip(
        kind = InfinityStatusKind.Error,
        message = stringResource(Res.string.sync_rt_error_banner_prefix, message),
    )
}

@Composable
internal fun RealtimeStatusDot(
    color: Color,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalDesktopReduceMotion.current
    val animate = pulsing &&
        !reduce &&
        !LocalInspectionMode.current &&
        rememberAnimationsEnabled() &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current
    val alphaState = if (animate) {
        val transition = rememberInfiniteTransition(label = "realtime_sync_dot_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "realtime_sync_dot_alpha",
        )
    } else {
        null
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .graphicsLayer { alpha = alphaState?.value ?: 1f }
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * 全局 6 位安全核对码（SAS）双向配对确认宿主：
 * 挂载在 Android [com.promenar.infinity.MainActivity] 与 macOS `DesktopAppRoot` 顶层，
 * 确保任意页面收到同局域网配对请求时均能即时弹出双向核对确认框。
 */
@Composable
fun RealtimePairingDialogHost(coordinator: RealtimeSyncCoordinator) {
    val status by coordinator.status.collectAsState()
    val challenge = status.activePairing ?: return
    val scope = rememberCoroutineScope()
    var syncSecrets by remember(challenge.pairId) { mutableStateOf(status.globalSecretsEnabled) }
    var submitting by remember(challenge.pairId) { mutableStateOf(false) }
    var secondsLeft by remember(challenge.pairId) {
        mutableIntStateOf(((challenge.expiresAtMs - System.currentTimeMillis()) / 1_000L).toInt().coerceAtLeast(0))
    }

    LaunchedEffect(challenge.pairId, challenge.expiresAtMs) {
        while (true) {
            val remaining = ((challenge.expiresAtMs - System.currentTimeMillis()) / 1_000L).toInt().coerceAtLeast(0)
            secondsLeft = remaining
            if (remaining <= 0) break
            delay(1_000L)
        }
    }

    val scheme = MaterialTheme.colorScheme
    val secretsTitle = stringResource(Res.string.sync_rt_sas_secrets_title)

    InfinityConfirmDialog(
        title = stringResource(Res.string.sync_rt_sas_title),
        message = stringResource(Res.string.sync_rt_sas_desc, challenge.displayName, challenge.platform),
        confirmText = stringResource(Res.string.sync_rt_sas_confirm),
        cancelText = stringResource(Res.string.common_btn_cancel),
        icon = Icons.Rounded.Shield,
        confirmEnabled = !submitting && secondsLeft > 0,
        cancelEnabled = !submitting,
        onConfirm = {
            submitting = true
            scope.launch {
                runCatching { coordinator.confirmPairing(challenge.pairId, accepted = true, syncSecretsEnabled = syncSecrets) }
            }
        },
        onCancel = {
            submitting = true
            scope.launch {
                runCatching { coordinator.confirmPairing(challenge.pairId, accepted = false) }
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHigh)
                    .border(1.dp, scheme.primary.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.sync_rt_sas_code_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = challenge.securityCode,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.sync_rt_sas_expires_in, formatSyncCountdown(secondsLeft)),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = secretsTitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(Res.string.sync_rt_sas_secrets_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = syncSecrets,
                    onCheckedChange = { syncSecrets = it },
                    enabled = !submitting,
                    modifier = Modifier.semantics { contentDescription = secretsTitle },
                )
            }
        }
    }
}

private enum class RealtimeQrTab { SHOW, SCAN }

/** 局域网实时同步二维码兜底配对弹窗（支持出示配对码与复用跨端相机/图片扫码）。 */
@Composable
fun RealtimeQrPairingDialog(
    coordinator: RealtimeSyncCoordinator,
    scannerContent: (@Composable (invalidCodeHint: Boolean, onQrScanned: (String) -> Unit) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    var selectedTab by remember { mutableStateOf(RealtimeQrTab.SHOW) }
    var generatedQr by remember { mutableStateOf<GeneratedPairingQr?>(null) }
    var generating by remember { mutableStateOf(true) }
    var generateFailed by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var invalidQrHint by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var dialing by remember { mutableStateOf(false) }
    val pairFailedText = stringResource(Res.string.sync_rt_error_pair_failed)

    LaunchedEffect(refreshNonce) {
        generating = true
        generateFailed = false
        val result = runCatching { coordinator.generatePairingQr() }.getOrNull()
        generatedQr = result
        generateFailed = result == null
        generating = false
    }

    LaunchedEffect(generatedQr) {
        val qr = generatedQr ?: return@LaunchedEffect
        while (true) {
            val remaining = ((qr.expiresAtMs - System.currentTimeMillis()) / 1_000L).toInt().coerceAtLeast(0)
            secondsLeft = remaining
            if (remaining <= 0) break
            delay(1_000L)
        }
    }

    InfinityConfirmDialog(
        title = stringResource(Res.string.sync_rt_qr_dialog_title),
        message = "",
        confirmText = stringResource(Res.string.sync_rt_qr_close),
        cancelText = null,
        icon = Icons.Rounded.QrCode2,
        onConfirm = onDismiss,
        onCancel = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (scannerContent != null) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(
                            value = RealtimeQrTab.SHOW,
                            label = stringResource(Res.string.sync_rt_qr_tab_show),
                            leading = { Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        ),
                        InfinitySegment(
                            value = RealtimeQrTab.SCAN,
                            label = stringResource(Res.string.sync_rt_qr_tab_scan),
                            leading = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        ),
                    ),
                    selected = selectedTab,
                    onSelect = {
                        selectedTab = it
                        invalidQrHint = false
                        scanError = null
                    },
                    fillWidth = true,
                )
            }

            if (selectedTab == RealtimeQrTab.SCAN && scannerContent != null) {
                if (dialing) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfinityCircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                } else {
                    scannerContent(invalidQrHint) { raw ->
                        if (dialing) return@scannerContent
                        if (!isValidRealtimePairingQr(raw)) {
                            invalidQrHint = true
                            return@scannerContent
                        }
                        invalidQrHint = false
                        scanError = null
                        dialing = true
                        scope.launch {
                            val ok = runCatching { coordinator.beginPairing(PairingTarget.QrUri(raw)) }.isSuccess
                            dialing = false
                            if (ok) {
                                onDismiss()
                            } else {
                                scanError = pairFailedText
                            }
                        }
                    }
                }
                if (invalidQrHint) {
                    Text(
                        text = stringResource(Res.string.sync_rt_qr_invalid_code),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                scanError?.let { err ->
                    RealtimeInlineErrorBanner(message = err)
                }
            } else {
                when {
                    generating -> {
                        Box(
                            modifier = Modifier
                                .size(196.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            InfinityCircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                    generateFailed || generatedQr == null -> {
                        Text(
                            text = stringResource(Res.string.sync_rt_qr_generate_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        InfinityButton(
                            text = stringResource(Res.string.sync_action_refresh),
                            onClick = { refreshNonce += 1 },
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Refresh,
                        )
                    }
                    else -> {
                        val qr = generatedQr!!
                        val matrix = remember(qr.qrUri) { SyncQrGraphics.encodeQrMatrix(qr.qrUri) }
                        if (matrix != null) {
                            Box(
                                modifier = Modifier
                                    .size(204.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(InfinityPureWhite)
                                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                SyncQrCanvas(
                                    matrix = matrix,
                                    contentDescription = stringResource(Res.string.sync_qr_content_desc),
                                    modifier = Modifier.size(180.dp),
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SyncStatusPill(
                                text = qr.displayEndpoint,
                                containerColor = scheme.surfaceContainerHigh,
                                contentColor = scheme.onSurfaceVariant,
                                useMonospace = true,
                            )
                            SyncStatusPill(
                                text = stringResource(Res.string.sync_qr_expires_in, formatSyncCountdown(secondsLeft)),
                                containerColor = scheme.primary.copy(alpha = 0.12f),
                                contentColor = scheme.primary,
                                useMonospace = true,
                            )
                        }
                        Text(
                            text = stringResource(Res.string.sync_rt_qr_show_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        InfinityButton(
                            text = stringResource(Res.string.sync_action_refresh),
                            onClick = { refreshNonce += 1 },
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Refresh,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RealtimeUnpairConfirmDialog(
    peerName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    InfinityConfirmDialog(
        title = stringResource(Res.string.sync_rt_unpair_title),
        message = stringResource(Res.string.sync_rt_unpair_desc, peerName),
        confirmText = stringResource(Res.string.sync_rt_unpair_confirm),
        cancelText = stringResource(Res.string.sync_rt_unpair_cancel),
        isDestructive = true,
        onConfirm = onConfirm,
        onCancel = onDismiss,
    )
}
