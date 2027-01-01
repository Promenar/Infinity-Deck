package com.promenar.infinity.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DiscoveryEvent
import com.promenar.infinity.data.sync.realtime.PairingTarget
import com.promenar.infinity.data.sync.realtime.PeerTrust
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.RealtimeSyncCoordinator
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.sync_rt_action_qr_pair
import com.promenar.infinity.resources.sync_rt_master_switch_cd
import com.promenar.infinity.resources.sync_rt_nearby_action_pair_short
import com.promenar.infinity.resources.sync_rt_nearby_device_title
import com.promenar.infinity.resources.sync_rt_nearby_pairing_busy
import com.promenar.infinity.resources.sync_rt_peer_action_resume
import com.promenar.infinity.resources.sync_rt_peer_action_sync_short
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
import com.promenar.infinity.resources.sync_rt_peer_status_offline
import com.promenar.infinity.resources.sync_rt_peer_status_online
import com.promenar.infinity.resources.sync_rt_peer_status_paused
import com.promenar.infinity.resources.sync_rt_peer_status_syncing
import com.promenar.infinity.ui.sync.RealtimePeerManualFeedback
import com.promenar.infinity.ui.sync.executeManualPeerSync
import com.promenar.infinity.resources.sync_rt_pop_nearby_label
import com.promenar.infinity.resources.sync_rt_pop_nearby_tag
import com.promenar.infinity.resources.sync_rt_pop_open_settings
import com.promenar.infinity.resources.sync_rt_pop_paired_label
import com.promenar.infinity.resources.sync_rt_pop_summary_empty_paired
import com.promenar.infinity.resources.sync_rt_pop_summary_idle
import com.promenar.infinity.resources.sync_rt_pop_summary_live_tag
import com.promenar.infinity.resources.sync_rt_pop_summary_nearby_count
import com.promenar.infinity.resources.sync_rt_pop_summary_off
import com.promenar.infinity.resources.sync_rt_pop_summary_online
import com.promenar.infinity.resources.sync_rt_pop_summary_syncing
import com.promenar.infinity.resources.sync_rt_pop_summary_wait_tag
import com.promenar.infinity.resources.sync_rt_pop_title
import com.promenar.infinity.resources.sync_rt_rail_cd
import com.promenar.infinity.resources.sync_rt_section_paired_hint
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPopupHaloPadding
import com.promenar.infinity.ui.common.infinityPopupDropShadow
import com.promenar.infinity.ui.common.motion.isMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.RealtimePeerVisualState
import com.promenar.infinity.ui.sync.RealtimeRailIndicatorState
import com.promenar.infinity.ui.sync.formatRealtimeEndpoint
import com.promenar.infinity.ui.sync.formatRealtimeLastSyncedText
import com.promenar.infinity.ui.sync.realtimePeerDisplayTitle
import com.promenar.infinity.ui.sync.realtimeSyncPeerIcon
import com.promenar.infinity.ui.sync.resolveRealtimePeerVisualState
import com.promenar.infinity.ui.sync.resolveRealtimeRailIndicatorState
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * 桌面端左下角导航轨「实时同步状态与悬停监控触发按钮」（严格对齐已确认原型 v1.1）：
 * - 34dp 圆角图标按钮，置于「录音」与「深浅外观切换」之间；
 * - 同步中平滑旋转图标（尊重减少动态效果）；右上角叠加 10dp 实时状态点（绿在线 / 蓝脉冲同步 / 琥珀附近发现 / 灰暂停）；
 * - 光标悬停弹出精简实时监控浮窗，点击直达完整跨设备同步设置页。
 */
@Composable
internal fun DesktopRailSyncButton(
    status: RealtimeSyncStatus,
    active: Boolean,
    popoverOpen: Boolean,
    railSurfaceColor: Color,
    onHoverChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val reduce = LocalDesktopReduceMotion.current
    val motionActive = !reduce &&
        !LocalInspectionMode.current &&
        rememberAnimationsEnabled() &&
        LocalWorkspaceVisible.current &&
        !isMotionPaused()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()

    LaunchedEffect(hovered) {
        onHoverChanged(hovered)
    }

    val indicator = resolveRealtimeRailIndicatorState(status)
    val isSyncing = indicator == RealtimeRailIndicatorState.SYNCING
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduce) 0.94f else 1f,
        animationSpec = tween(durationMillis = if (reduce) 0 else if (pressed) 60 else 150),
        label = "desktopRailSyncPressScale",
    )
    val syncTransition = if (isSyncing && motionActive) {
        rememberInfiniteTransition(label = "desktop_rail_sync")
    } else {
        null
    }
    val rotationState = syncTransition?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "desktop_rail_sync_angle",
    )
    val dotAlphaState = syncTransition?.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "desktop_rail_dot_alpha",
    )

    val shape = RoundedCornerShape(10.dp)
    val highlighted = active || hovered || popoverOpen
    val bg = when {
        active -> scheme.primary.copy(alpha = 0.18f)
        popoverOpen || hovered -> scheme.surfaceContainerHighest
        else -> scheme.surfaceContainerHigh
    }
    val borderColor = if (highlighted) scheme.primary.copy(alpha = 0.42f) else scheme.outlineVariant.copy(alpha = 0.75f)
    val iconTint = if (highlighted) scheme.primary else scheme.onSurfaceVariant
    val dotColor = when (indicator) {
        RealtimeRailIndicatorState.ONLINE -> domain.success
        RealtimeRailIndicatorState.SYNCING -> scheme.primary
        RealtimeRailIndicatorState.NEARBY -> domain.warning
        RealtimeRailIndicatorState.IDLE -> scheme.primary.copy(alpha = 0.65f)
        RealtimeRailIndicatorState.OFF -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    val cd = stringResource(Res.string.sync_rt_rail_cd)

    Box(
        modifier = modifier
            .size(34.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { contentDescription = cd }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .testTag("desktop_rail_sync_button"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(shape)
                .background(bg)
                .border(1.dp, borderColor, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = rotationState?.value ?: 0f },
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 2.dp, y = (-2).dp)
                .size(10.dp)
                .graphicsLayer { alpha = dotAlphaState?.value ?: 1f }
                .clip(CircleShape)
                .background(railSurfaceColor)
                .padding(1.5.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
    }
}

/**
 * 桌面端左下角实时同步悬停监控浮窗（1:1 对齐原型 v1.1）：
 * - 固定宽 332dp，采用全站统一双层 2D 阴影 [infinityPopupDropShadow] + 呼吸区 [InfinityPopupHaloPadding]，零边缘硬裁切；
 * - 左侧内置 16dp 透明悬停桥，光标从左下角导航轨移入浮窗丝滑无闪烁；
 * - 支持快捷总开关、已配对设备实时状态与一键同步/恢复、附近 mDNS 设备一键配对、扫码配对与完整同步设置入口。
 */
@Composable
internal fun DesktopRailSyncMonitorPopover(
    visible: Boolean,
    coordinator: RealtimeSyncCoordinator,
    darkTheme: Boolean,
    obsidian: Boolean,
    onHoverChanged: (Boolean) -> Unit,
    onOpenQrPairing: () -> Unit,
    onOpenFullSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalDesktopReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    LaunchedEffect(hovered) {
        onHoverChanged(hovered)
    }

    val enter = if (reduce) {
        EnterTransition.None
    } else {
        fadeIn(tween(150)) + scaleIn(
            initialScale = 0.97f,
            transformOrigin = TransformOrigin(0f, 1f),
            animationSpec = tween(160),
        )
    }
    val exit = if (reduce) {
        ExitTransition.None
    } else {
        fadeOut(tween(120)) + scaleOut(
            targetScale = 0.97f,
            transformOrigin = TransformOrigin(0f, 1f),
            animationSpec = tween(120),
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = enter,
        exit = exit,
        modifier = modifier,
    ) {
        val status by coordinator.status.collectAsState()
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        val scope = rememberCoroutineScope()
        var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var pairingInstance by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(visible, status.lastSyncedAtByPeer, status.connectedPeerIds) {
            if (!visible) return@LaunchedEffect
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(30_000L)
            }
        }

        LaunchedEffect(status.activePairing) {
            if (status.activePairing != null) {
                pairingInstance = null
            }
        }

        val shape = RoundedCornerShape(16.dp)
        val indicator = resolveRealtimeRailIndicatorState(status)
        val masterDotColor = when (indicator) {
            RealtimeRailIndicatorState.ONLINE -> domain.success
            RealtimeRailIndicatorState.SYNCING -> scheme.primary
            RealtimeRailIndicatorState.NEARBY -> domain.warning
            RealtimeRailIndicatorState.IDLE -> scheme.primary.copy(alpha = 0.7f)
            RealtimeRailIndicatorState.OFF -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
        }
        val subtitleSegments = listOfNotNull(
            status.localDeviceName.takeIf { it.isNotBlank() },
            status.activeLanSummary?.takeIf { it.isNotBlank() },
        )
        val summarySegments = when {
            !status.enabled -> listOf(stringResource(Res.string.sync_rt_pop_summary_off))
            status.syncingPeerIds.isNotEmpty() -> listOf(
                stringResource(Res.string.sync_rt_pop_summary_syncing, status.syncingPeerIds.size),
            )
            status.connectedPeerIds.isNotEmpty() -> listOf(
                stringResource(
                    Res.string.sync_rt_pop_summary_online,
                    status.connectedPeerIds.size,
                    status.pairedPeers.size.coerceAtLeast(status.connectedPeerIds.size),
                ),
                stringResource(Res.string.sync_rt_pop_summary_live_tag),
            )
            status.pairedPeers.isNotEmpty() -> listOf(
                stringResource(Res.string.sync_rt_pop_summary_idle, status.pairedPeers.size),
                stringResource(Res.string.sync_rt_pop_summary_wait_tag),
            )
            else -> listOf(
                stringResource(Res.string.sync_rt_pop_summary_empty_paired),
                stringResource(Res.string.sync_rt_pop_summary_nearby_count, status.nearbyPeers.size),
            )
        }
        val masterSwitchCd = stringResource(Res.string.sync_rt_master_switch_cd)
        val cardClickBlocker = remember { MutableInteractionSource() }
        var manualFeedbackByPeer by remember { mutableStateOf<Map<DeviceId, RealtimePeerManualFeedback>>(emptyMap()) }
        val syncJobs = remember { mutableMapOf<DeviceId, kotlinx.coroutines.Job>() }
        LaunchedEffect(status.connectedPeerIds, status.lastSyncedAtByPeer) {
            manualFeedbackByPeer = manualFeedbackByPeer.filterNot { (id, fb) ->
                id in status.connectedPeerIds &&
                    (fb is RealtimePeerManualFeedback.Offline || fb is RealtimePeerManualFeedback.Reconnecting)
            }
        }
        val containerColor = when {
            darkTheme && obsidian -> scheme.surfaceContainerLow
            darkTheme -> scheme.surfaceContainer
            else -> scheme.surfaceContainerLowest
        }
        val popoverBorderColor = when {
            darkTheme && obsidian -> Color.White.copy(alpha = 0.13f)
            darkTheme -> scheme.outlineVariant.copy(alpha = 0.50f)
            else -> scheme.outlineVariant.copy(alpha = 0.55f)
        }

        Box(
            modifier = Modifier
                .hoverable(interaction)
                .padding(InfinityPopupHaloPadding),
        ) {
            Column(
                modifier = Modifier
                    .width(332.dp)
                    .infinityPopupDropShadow(shape = shape, dark = darkTheme, obsidian = obsidian)
                    .clip(shape)
                    .background(containerColor)
                    .border(1.dp, popoverBorderColor, shape)
                    .clickable(
                        interactionSource = cardClickBlocker,
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 14.dp, vertical = 13.dp)
                    .testTag("desktop_rail_sync_popover"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(masterDotColor),
                            )
                            DesktopOneLine(
                                text = stringResource(Res.string.sync_rt_pop_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        InfinityMetaLine(
                            segments = subtitleSegments,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = status.enabled,
                        onCheckedChange = { enabled ->
                            scope.launch { runCatching { coordinator.setEnabled(enabled) } }
                        },
                        modifier = Modifier
                            .scale(0.84f)
                            .semantics { contentDescription = masterSwitchCd },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.surfaceContainerHigh)
                        .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    InfinityMetaLine(
                        segments = summarySegments,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }

                if (status.pairedPeers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DesktopOneLine(
                            text = stringResource(Res.string.sync_rt_pop_paired_label, status.pairedPeers.size),
                            color = scheme.primary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        DesktopOneLine(
                            text = stringResource(Res.string.sync_rt_section_paired_hint),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 172.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        status.pairedPeers.forEach { peer ->
                            PopoverPairedDeviceRow(
                                peer = peer,
                                status = status,
                                nowMs = nowMs,
                                manualFeedback = manualFeedbackByPeer[peer.deviceId],
                                onSyncNow = {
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
                                onResume = {
                                    scope.launch { runCatching { coordinator.setPeerPaused(peer.deviceId, false) } }
                                },
                            )
                        }
                    }
                }

                if (status.enabled && status.nearbyPeers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DesktopOneLine(
                            text = stringResource(Res.string.sync_rt_pop_nearby_label, status.nearbyPeers.size),
                            color = domain.warning,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        DesktopOneLine(
                            text = stringResource(Res.string.sync_rt_pop_nearby_tag),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 116.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        status.nearbyPeers.forEach { discovered ->
                            PopoverNearbyDeviceRow(
                                discovered = discovered,
                                busy = pairingInstance == discovered.serviceInstance,
                                onPair = {
                                    pairingInstance = discovered.serviceInstance
                                    scope.launch {
                                        runCatching {
                                            coordinator.beginPairing(
                                                PairingTarget.DiscoveredPeer(discovered.serviceInstance, discovered.path),
                                            )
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

                DesktopHairline()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.sync_rt_action_qr_pair),
                        onClick = onOpenQrPairing,
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.QrCode2,
                    )
                    InfinityButton(
                        text = stringResource(Res.string.sync_rt_pop_open_settings),
                        onClick = onOpenFullSettings,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    )
                }
            }
        }
    }
}

@Composable
private fun PopoverPairedDeviceRow(
    peer: PeerTrust,
    status: RealtimeSyncStatus,
    nowMs: Long,
    manualFeedback: RealtimePeerManualFeedback? = null,
    onSyncNow: () -> Unit,
    onResume: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val visualState = resolveRealtimePeerVisualState(peer, status)
    val stateText = when (visualState) {
        RealtimePeerVisualState.ONLINE -> stringResource(Res.string.sync_rt_peer_status_online)
        RealtimePeerVisualState.SYNCING -> stringResource(Res.string.sync_rt_peer_status_syncing)
        RealtimePeerVisualState.PAUSED -> stringResource(Res.string.sync_rt_peer_status_paused)
        RealtimePeerVisualState.OFFLINE -> stringResource(Res.string.sync_rt_peer_status_offline)
    }
    val baseStateColor = when (visualState) {
        RealtimePeerVisualState.ONLINE -> domain.success
        RealtimePeerVisualState.SYNCING -> scheme.primary
        RealtimePeerVisualState.PAUSED -> domain.warning
        RealtimePeerVisualState.OFFLINE -> scheme.onSurfaceVariant
    }
    val lastText = formatRealtimeLastSyncedText(
        lastSyncedAtMs = status.lastSyncedAtByPeer[peer.deviceId],
        nowMs = nowMs,
        isSyncing = visualState == RealtimePeerVisualState.SYNCING,
    )
    // 严格遵守视觉宪法零高度抖动铁律：所有一次性同步反馈原地复用设备行副标与行描边，不增删外挂条。
    val (metaSegments, metaColor, rowBackground, rowBorder) = when (manualFeedback) {
        RealtimePeerManualFeedback.Checking -> Quadruple(
            listOf(stringResource(Res.string.sync_rt_peer_checking)),
            scheme.primary,
            scheme.surfaceContainer,
            scheme.primary.copy(alpha = 0.42f),
        )
        RealtimePeerManualFeedback.AlignedUpToDate -> Quadruple(
            listOf(stateText, lastText, stringResource(Res.string.sync_rt_peer_feedback_uptodate)),
            domain.success,
            domain.success.copy(alpha = 0.08f),
            domain.success.copy(alpha = 0.44f),
        )
        RealtimePeerManualFeedback.SyncedChanges -> Quadruple(
            listOf(stateText, lastText, stringResource(Res.string.sync_rt_peer_feedback_synced)),
            domain.success,
            domain.success.copy(alpha = 0.08f),
            domain.success.copy(alpha = 0.44f),
        )
        RealtimePeerManualFeedback.Reconnecting -> Quadruple(
            listOf(
                stringResource(Res.string.sync_rt_peer_reconnecting),
                stringResource(Res.string.sync_rt_peer_feedback_reconnecting),
            ),
            domain.warning,
            domain.warning.copy(alpha = 0.09f),
            domain.warning.copy(alpha = 0.42f),
        )
        is RealtimePeerManualFeedback.Offline -> Quadruple(
            listOf(stringResource(Res.string.sync_rt_peer_feedback_offline)),
            scheme.error,
            scheme.error.copy(alpha = 0.08f),
            scheme.error.copy(alpha = 0.42f),
        )
        is RealtimePeerManualFeedback.Failed -> Quadruple(
            listOf(stringResource(Res.string.sync_rt_peer_feedback_failed)),
            scheme.error,
            scheme.error.copy(alpha = 0.08f),
            scheme.error.copy(alpha = 0.42f),
        )
        null -> Quadruple(
            listOf(stateText, lastText),
            baseStateColor,
            scheme.surfaceContainer,
            scheme.outlineVariant.copy(alpha = 0.55f),
        )
    }
    val shape = RoundedCornerShape(11.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBackground)
            .border(0.75.dp, rowBorder, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(scheme.surfaceContainerHigh)
                .border(0.6.dp, scheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = realtimeSyncPeerIcon(peer.platform),
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                DesktopOneLine(
                    text = realtimePeerDisplayTitle(peer),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (peer.syncSecretsEnabled && status.globalSecretsEnabled) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            InfinityMetaLine(
                segments = metaSegments,
                color = metaColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
        if (peer.state == PeerTrustState.PAUSED) {
            InfinityButton(
                text = stringResource(Res.string.sync_rt_peer_action_resume),
                onClick = onResume,
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
                enabled = status.enabled,
            )
        } else {
            val actionText = when (manualFeedback) {
                RealtimePeerManualFeedback.Checking -> stringResource(Res.string.sync_rt_peer_btn_checking)
                RealtimePeerManualFeedback.Reconnecting -> stringResource(Res.string.sync_rt_peer_btn_reconnecting)
                is RealtimePeerManualFeedback.Offline, is RealtimePeerManualFeedback.Failed ->
                    stringResource(Res.string.sync_rt_peer_btn_retry)
                else -> stringResource(Res.string.sync_rt_peer_action_sync_short)
            }
            val actionBusy = visualState == RealtimePeerVisualState.SYNCING ||
                manualFeedback == RealtimePeerManualFeedback.Checking ||
                manualFeedback == RealtimePeerManualFeedback.Reconnecting
            InfinityButton(
                text = actionText,
                onClick = onSyncNow,
                variant = InfinityButtonVariant.Outline,
                size = InfinityButtonSize.Compact,
                enabled = status.enabled && !actionBusy,
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun PopoverNearbyDeviceRow(
    discovered: DiscoveryEvent.Discovered,
    busy: Boolean,
    onPair: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val shape = RoundedCornerShape(11.dp)
    val shortTag = discovered.serviceInstance.removePrefix("infd-").take(8).uppercase()
    val endpointText = discovered.endpoints.firstOrNull()?.let(::formatRealtimeEndpoint).orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(domain.warning.copy(alpha = 0.11f))
            .border(0.75.dp, domain.warning.copy(alpha = 0.34f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(scheme.surfaceContainerLow)
                .border(0.6.dp, domain.warning.copy(alpha = 0.34f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Devices,
                contentDescription = null,
                tint = domain.warning,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            DesktopOneLine(
                text = stringResource(Res.string.sync_rt_nearby_device_title, shortTag),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            DesktopMono(
                text = endpointText,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        InfinityButton(
            text = stringResource(if (busy) Res.string.sync_rt_nearby_pairing_busy else Res.string.sync_rt_nearby_action_pair_short),
            onClick = onPair,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Compact,
            enabled = !busy,
        )
    }
}
