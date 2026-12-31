package com.promenar.infinity.ui.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.engine.SyncChannelMode
import com.promenar.infinity.data.sync.engine.SyncConfirmation
import com.promenar.infinity.data.sync.engine.SyncProgress
import com.promenar.infinity.data.sync.engine.SyncRole
import com.promenar.infinity.data.sync.engine.SyncSessionController
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.data.sync.engine.SyncTransferPhase
import com.promenar.infinity.data.sync.engine.SyncUiSnapshot
import com.promenar.infinity.data.sync.realtime.RealtimeSyncCoordinator
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_sync_layer_secrets_desc
import com.promenar.infinity.resources.desktop_sync_layer_secrets_title
import com.promenar.infinity.resources.desktop_sync_ready_restart_desc
import com.promenar.infinity.resources.backup_content_library
import com.promenar.infinity.resources.backup_content_sessions
import com.promenar.infinity.resources.backup_layer_always
import com.promenar.infinity.resources.backup_layer_core
import com.promenar.infinity.resources.backup_layer_files
import com.promenar.infinity.resources.backup_layer_separator
import com.promenar.infinity.resources.sync_action_accept
import com.promenar.infinity.resources.sync_action_back_to_config
import com.promenar.infinity.resources.sync_action_cancel
import com.promenar.infinity.resources.sync_action_cancel_transfer
import com.promenar.infinity.resources.sync_action_generate_qr
import com.promenar.infinity.resources.sync_action_grant_wifi_retry
import com.promenar.infinity.resources.sync_action_refresh
import com.promenar.infinity.resources.sync_action_reject
import com.promenar.infinity.resources.sync_action_restart_now
import com.promenar.infinity.resources.sync_action_retry_hotspot
import com.promenar.infinity.resources.sync_action_switch_hotspot
import com.promenar.infinity.resources.sync_cancelled_desc
import com.promenar.infinity.resources.sync_cancelled_title
import com.promenar.infinity.resources.sync_channel_hotspot
import com.promenar.infinity.resources.sync_channel_lan
import com.promenar.infinity.resources.sync_completed_receiver_desc
import com.promenar.infinity.resources.sync_completed_sender_desc
import com.promenar.infinity.resources.sync_completed_title
import com.promenar.infinity.resources.sync_confirm_available_space
import com.promenar.infinity.resources.sync_confirm_code_label
import com.promenar.infinity.resources.sync_confirm_from_device
import com.promenar.infinity.resources.sync_confirm_includes_proxy_secrets
import com.promenar.infinity.resources.sync_confirm_includes_secrets
import com.promenar.infinity.resources.sync_confirm_receive_title
import com.promenar.infinity.resources.sync_confirm_replace_header
import com.promenar.infinity.resources.sync_confirm_retained_none
import com.promenar.infinity.resources.sync_confirm_retained_prefix
import com.promenar.infinity.resources.sync_confirm_sender_waiting_desc
import com.promenar.infinity.resources.sync_confirm_sender_waiting_title
import com.promenar.infinity.resources.sync_connecting_desc
import com.promenar.infinity.resources.sync_connecting_title
import com.promenar.infinity.resources.sync_connection_footer
import com.promenar.infinity.resources.sync_failed_title
import com.promenar.infinity.resources.sync_layer_core_desc
import com.promenar.infinity.resources.sync_layer_core_title
import com.promenar.infinity.resources.sync_layer_files_desc
import com.promenar.infinity.resources.sync_layer_files_title
import com.promenar.infinity.resources.sync_layer_knowledge_desc
import com.promenar.infinity.resources.sync_layer_knowledge_title
import com.promenar.infinity.resources.sync_layer_recordings_desc
import com.promenar.infinity.resources.sync_layer_recordings_title
import com.promenar.infinity.resources.sync_layer_secrets_desc
import com.promenar.infinity.resources.sync_layer_secrets_title
import com.promenar.infinity.resources.sync_layer_sessions_desc
import com.promenar.infinity.resources.sync_layer_sessions_title
import com.promenar.infinity.resources.sync_network_ethernet_connected
import com.promenar.infinity.resources.sync_network_hotspot_need_permission
import com.promenar.infinity.resources.sync_network_hotspot_ready
import com.promenar.infinity.resources.sync_network_lan_unavailable
import com.promenar.infinity.resources.sync_network_wifi_connected
import com.promenar.infinity.resources.sync_preparing_desc
import com.promenar.infinity.resources.sync_preparing_title
import com.promenar.infinity.resources.sync_qr_content_desc
import com.promenar.infinity.resources.sync_qr_expires_in
import com.promenar.infinity.resources.sync_qr_scan_hint
import com.promenar.infinity.resources.sync_qr_scope_prefix
import com.promenar.infinity.resources.sync_qr_waiting_title
import com.promenar.infinity.resources.sync_ready_restart_desc
import com.promenar.infinity.resources.sync_ready_restart_title
import com.promenar.infinity.resources.sync_role_receive
import com.promenar.infinity.resources.sync_role_send
import com.promenar.infinity.resources.sync_rt_action_qr_pair
import com.promenar.infinity.resources.sync_rt_mode_migration
import com.promenar.infinity.resources.sync_rt_mode_realtime
import com.promenar.infinity.resources.sync_scope_estimate_header
import com.promenar.infinity.resources.sync_scope_estimating
import com.promenar.infinity.resources.sync_scope_footer
import com.promenar.infinity.resources.sync_scope_over_limit_header
import com.promenar.infinity.resources.sync_scope_over_limit_hint
import com.promenar.infinity.resources.sync_section_connection
import com.promenar.infinity.resources.sync_section_scope
import com.promenar.infinity.resources.sync_title
import com.promenar.infinity.resources.sync_transfer_channel_hotspot_tls
import com.promenar.infinity.resources.sync_transfer_channel_lan_tls
import com.promenar.infinity.resources.sync_transfer_chunk_progress
import com.promenar.infinity.resources.sync_transfer_chunk_verified
import com.promenar.infinity.resources.sync_transfer_direction_cd
import com.promenar.infinity.resources.sync_transfer_eta_calculating
import com.promenar.infinity.resources.sync_transfer_eta_minutes
import com.promenar.infinity.resources.sync_transfer_eta_seconds
import com.promenar.infinity.resources.sync_transfer_footer
import com.promenar.infinity.resources.sync_transfer_local_device
import com.promenar.infinity.resources.sync_transfer_metric_confirmed
import com.promenar.infinity.resources.sync_transfer_metric_eta
import com.promenar.infinity.resources.sync_transfer_metric_rate
import com.promenar.infinity.resources.sync_transfer_reconnecting
import com.promenar.infinity.resources.sync_transfer_remote_device
import com.promenar.infinity.resources.sync_transfer_step_1
import com.promenar.infinity.resources.sync_transfer_step_2
import com.promenar.infinity.resources.sync_transfer_step_3
import com.promenar.infinity.resources.sync_transfer_step_4
import com.promenar.infinity.resources.sync_transfer_title
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

/** 跨平台跨设备同步入口：直连局域网实时同步 [RealtimeSyncCoordinator] 与整机迁移 [SyncSessionController]。 */
@Composable
fun CrossDeviceSyncScreen(
    controller: SyncSessionController,
    onNavigateBack: () -> Unit,
    realtimeCoordinator: RealtimeSyncCoordinator? = null,
    scannerContent: (@Composable (invalidCodeHint: Boolean, onQrScanned: (String) -> Unit) -> Unit)? = null,
    onRequestHotspotSend: (() -> Unit)? = null,
) {
    val viewModel: CrossDeviceSyncViewModel = viewModel(
        factory = CrossDeviceSyncViewModel.factory(controller),
    )
    CrossDeviceSyncScreen(
        onNavigateBack = onNavigateBack,
        viewModel = viewModel,
        realtimeCoordinator = realtimeCoordinator,
        scannerContent = scannerContent,
        onRequestHotspotSend = onRequestHotspotSend,
    )
}

@Composable
internal fun CrossDeviceSyncScreen(
    onNavigateBack: () -> Unit,
    viewModel: CrossDeviceSyncViewModel,
    realtimeCoordinator: RealtimeSyncCoordinator? = null,
    scannerContent: (@Composable (invalidCodeHint: Boolean, onQrScanned: (String) -> Unit) -> Unit)? = null,
    onRequestHotspotSend: (() -> Unit)? = null,
) {
    val capabilities = LocalPlatformCapabilities.current
    val snapshot by viewModel.syncState.collectAsState()
    val selectedMode by viewModel.selectedMode.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val invalidScanHint by viewModel.invalidScanHint.collectAsState()
    val supportsHotspot = !capabilities.isDesktop
    val canScanQr = capabilities.supportsCameraCapture && scannerContent != null
    val hasRealtime = realtimeCoordinator != null
    val showRealtimeMode = hasRealtime && snapshot.session == SyncSessionState.Idle && selectedMode == SyncModeTab.REALTIME
    var showQrPairingDialog by remember { mutableStateOf(false) }

    // 仅在无实时同步或用户实际切到整机迁移页签时才触发全库容量估算，避免默认实时同步页签产生额外扫库开销。
    LaunchedEffect(selectedMode, hasRealtime) {
        if (!hasRealtime || selectedMode == SyncModeTab.MIGRATION) {
            viewModel.refreshEstimate()
        }
    }

    val switchToHotspot: () -> Unit = {
        if (onRequestHotspotSend != null) {
            onRequestHotspotSend()
        } else if (supportsHotspot) {
            viewModel.switchToHotspotAndSend()
        }
    }

    val startSendWithSelectedChannel: () -> Unit = {
        if (supportsHotspot && snapshot.channel == SyncChannelMode.HOTSPOT) {
            switchToHotspot()
        } else {
            viewModel.startSender()
        }
    }

    val topTitle = when (snapshot.session) {
        is SyncSessionState.QrReady -> stringResource(Res.string.sync_qr_waiting_title)
        is SyncSessionState.Transfer, is SyncSessionState.Validating -> stringResource(Res.string.sync_transfer_title)
        else -> stringResource(Res.string.sync_title)
    }

    val topBarActions: @Composable () -> Unit = {
        when {
            snapshot.session is SyncSessionState.QrReady -> {
                InfinityButton(
                    text = stringResource(Res.string.sync_action_refresh),
                    onClick = { viewModel.restartSender() },
                    variant = InfinityButtonVariant.Outline,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            showRealtimeMode -> {
                InfinityButton(
                    text = stringResource(Res.string.sync_rt_action_qr_pair),
                    onClick = { showQrPairingDialog = true },
                    variant = InfinityButtonVariant.Outline,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.QrCode2,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("sync_rt_qr_button"),
                )
            }
        }
    }

    InfinitySettingsPageLayout(
        title = topTitle,
        onBack = onNavigateBack,
        actions = { topBarActions() },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (hasRealtime && snapshot.session == SyncSessionState.Idle) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(
                            value = SyncModeTab.REALTIME,
                            label = stringResource(Res.string.sync_rt_mode_realtime),
                            leading = { Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        ),
                        InfinitySegment(
                            value = SyncModeTab.MIGRATION,
                            label = stringResource(Res.string.sync_rt_mode_migration),
                            leading = { Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        ),
                    ),
                    selected = selectedMode,
                    onSelect = viewModel::selectMode,
                    fillWidth = true,
                    modifier = Modifier.testTag("sync_mode_segmented"),
                )
            }

            if (showRealtimeMode && realtimeCoordinator != null) {
                RealtimeLanSyncContent(
                    coordinator = realtimeCoordinator,
                    onOpenQrPairing = { showQrPairingDialog = true },
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            } else {
                CrossDeviceSyncBody(
                    snapshot = snapshot,
                    selectedTab = if (canScanQr) selectedTab else SyncRoleTab.SEND,
                    invalidScanHint = invalidScanHint,
                    supportsCameraScanner = canScanQr,
                    supportsHotspot = supportsHotspot,
                    scannerContent = scannerContent,
                    onSelectTab = viewModel::selectTab,
                    onSelectChannel = viewModel::selectChannel,
                    onToggleLayer = viewModel::toggleLayer,
                    onStartSend = startSendWithSelectedChannel,
                    onSwitchToHotspot = switchToHotspot,
                    onQrScanned = { raw -> viewModel.handleScannedQr(raw) },
                    onConfirmReceive = { viewModel.confirmReceive() },
                    onCancel = { viewModel.cancel() },
                    onDismissResult = {
                        viewModel.dismissTerminalState()
                        viewModel.refreshEstimate()
                    },
                    onRequestWifiPermissionRetry = switchToHotspot,
                    onRequestRestart = { viewModel.requestPendingRestart() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showQrPairingDialog && realtimeCoordinator != null) {
        RealtimeQrPairingDialog(
            coordinator = realtimeCoordinator,
            scannerContent = if (canScanQr) scannerContent else null,
            onDismiss = { showQrPairingDialog = false },
        )
    }
}

@Composable
internal fun CrossDeviceSyncBody(
    snapshot: SyncUiSnapshot,
    selectedTab: SyncRoleTab,
    invalidScanHint: Boolean,
    supportsCameraScanner: Boolean,
    supportsHotspot: Boolean,
    scannerContent: (@Composable (invalidCodeHint: Boolean, onQrScanned: (String) -> Unit) -> Unit)?,
    onSelectTab: (SyncRoleTab) -> Unit,
    onSelectChannel: (SyncChannelMode) -> Unit,
    onToggleLayer: (BackupLayer, Boolean) -> Unit,
    onStartSend: () -> Unit,
    onSwitchToHotspot: () -> Unit,
    onQrScanned: (String) -> Unit,
    onConfirmReceive: () -> Unit,
    onCancel: () -> Unit,
    onDismissResult: () -> Unit,
    onRequestWifiPermissionRetry: () -> Unit,
    onRequestRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (val session = snapshot.session) {
            SyncSessionState.Idle -> SyncIdleContent(
                snapshot = snapshot,
                selectedTab = selectedTab,
                invalidScanHint = invalidScanHint,
                supportsCameraScanner = supportsCameraScanner,
                supportsHotspot = supportsHotspot,
                scannerContent = scannerContent,
                onSelectTab = onSelectTab,
                onSelectChannel = onSelectChannel,
                onToggleLayer = onToggleLayer,
                onStartSend = onStartSend,
                onQrScanned = onQrScanned,
            )
            SyncSessionState.Preparing -> SyncBusyCard(
                title = stringResource(Res.string.sync_preparing_title),
                description = stringResource(Res.string.sync_preparing_desc),
                onCancel = onCancel,
            )
            SyncSessionState.Connecting -> SyncBusyCard(
                title = stringResource(Res.string.sync_connecting_title),
                description = stringResource(Res.string.sync_connecting_desc),
                onCancel = onCancel,
            )
            is SyncSessionState.QrReady -> SyncQrWaitingContent(
                snapshot = snapshot,
                qrReady = session,
                supportsHotspot = supportsHotspot,
                onSwitchToHotspot = onSwitchToHotspot,
                onCancel = onCancel,
            )
            is SyncSessionState.Pairing -> SyncPairingContent(
                role = snapshot.role ?: SyncRole.RECEIVER,
                channel = snapshot.channel,
                confirmation = session.confirmation,
                onConfirmReceive = onConfirmReceive,
                onCancel = onCancel,
            )
            is SyncSessionState.Transfer -> SyncTransferProgressContent(
                role = snapshot.role ?: SyncRole.RECEIVER,
                channel = snapshot.channel,
                session = session,
                progress = session.progress,
                onCancel = onCancel,
            )
            is SyncSessionState.Validating -> SyncTransferProgressContent(
                role = snapshot.role ?: SyncRole.RECEIVER,
                channel = snapshot.channel,
                session = session,
                progress = session.progress,
                onCancel = onCancel,
            )
            SyncSessionState.ReadyToRestart -> SyncTerminalCard(
                icon = Icons.Rounded.RestartAlt,
                iconTint = MaterialTheme.colorScheme.primary,
                title = stringResource(Res.string.sync_ready_restart_title),
                description = stringResource(
                    if (LocalPlatformCapabilities.current.supportsBuiltInProxy) Res.string.sync_ready_restart_desc
                    else Res.string.desktop_sync_ready_restart_desc,
                ),
                primaryText = stringResource(Res.string.sync_action_restart_now),
                primaryIcon = Icons.Rounded.RestartAlt,
                onPrimaryClick = onRequestRestart,
            )
            SyncSessionState.Completed -> SyncTerminalCard(
                icon = Icons.Rounded.CheckCircle,
                iconTint = MaterialTheme.infinityDomainColors.success,
                title = stringResource(Res.string.sync_completed_title),
                description = stringResource(
                    if (snapshot.role == SyncRole.SENDER) Res.string.sync_completed_sender_desc
                    else Res.string.sync_completed_receiver_desc,
                ),
                primaryText = stringResource(Res.string.sync_action_back_to_config),
                onPrimaryClick = onDismissResult,
            )
            SyncSessionState.Cancelled -> SyncTerminalCard(
                icon = Icons.Rounded.Close,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                title = stringResource(Res.string.sync_cancelled_title),
                description = stringResource(Res.string.sync_cancelled_desc),
                primaryText = stringResource(Res.string.sync_action_back_to_config),
                onPrimaryClick = onDismissResult,
            )
            is SyncSessionState.Failed -> SyncFailedCard(
                error = session.code,
                channel = snapshot.channel,
                supportsHotspot = supportsHotspot,
                onGrantWifiAndRetry = onRequestWifiPermissionRetry,
                onRetryHotspot = onSwitchToHotspot,
                onDismiss = onDismissResult,
            )
        }
    }
}

@Composable
private fun SyncIdleContent(
    snapshot: SyncUiSnapshot,
    selectedTab: SyncRoleTab,
    invalidScanHint: Boolean,
    supportsCameraScanner: Boolean,
    supportsHotspot: Boolean,
    scannerContent: (@Composable (invalidCodeHint: Boolean, onQrScanned: (String) -> Unit) -> Unit)?,
    onSelectTab: (SyncRoleTab) -> Unit,
    onSelectChannel: (SyncChannelMode) -> Unit,
    onToggleLayer: (BackupLayer, Boolean) -> Unit,
    onStartSend: () -> Unit,
    onQrScanned: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val haptics = LocalInfinityHaptics.current

    if (supportsCameraScanner && scannerContent != null) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(
                    value = SyncRoleTab.SEND,
                    label = stringResource(Res.string.sync_role_send),
                    leading = { Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                ),
                InfinitySegment(
                    value = SyncRoleTab.RECEIVE,
                    label = stringResource(Res.string.sync_role_receive),
                    leading = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                ),
            ),
            selected = selectedTab,
            onSelect = onSelectTab,
            fillWidth = true,
            modifier = Modifier.testTag("sync_role_segmented"),
        )

        if (selectedTab == SyncRoleTab.RECEIVE) {
            scannerContent(invalidScanHint, onQrScanned)
            return
        }
    }

    val network = snapshot.localNetwork
    val lanAvailable = (network.wifiAvailable || network.ethernetAvailable) && network.addresses.isNotEmpty()
    val effectiveChannel = if (supportsHotspot) snapshot.channel else SyncChannelMode.LAN
    val estimatedTotal = estimatedSelectedSyncBytes(snapshot.layers, snapshot.estimates)
    val overLimit = isSyncEstimateOverLimit(estimatedTotal)

    InfinitySettingsSection(
        title = stringResource(Res.string.sync_section_connection),
        ordinal = 1,
        footer = if (supportsHotspot) stringResource(Res.string.sync_connection_footer) else null,
        bottomSpacing = 0.dp,
    ) {
        if (supportsHotspot) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(
                            value = SyncChannelMode.LAN,
                            label = stringResource(Res.string.sync_channel_lan),
                            leading = { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        ),
                        InfinitySegment(
                            value = SyncChannelMode.HOTSPOT,
                            label = stringResource(Res.string.sync_channel_hotspot),
                            leading = { Icon(Icons.Rounded.WifiTethering, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        ),
                    ),
                    selected = effectiveChannel,
                    onSelect = onSelectChannel,
                    fillWidth = true,
                    compact = true,
                    modifier = Modifier.testTag("sync_channel_segmented"),
                )
            }
            InfinityGroupDivider()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val dotColor = when {
                effectiveChannel == SyncChannelMode.HOTSPOT -> domain.success
                lanAvailable -> domain.success
                else -> domain.warning
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            val statusText = when {
                effectiveChannel == SyncChannelMode.HOTSPOT && network.hotspotPermissionGranted ->
                    stringResource(Res.string.sync_network_hotspot_ready)
                effectiveChannel == SyncChannelMode.HOTSPOT ->
                    stringResource(Res.string.sync_network_hotspot_need_permission)
                network.wifiAvailable && network.addresses.isNotEmpty() ->
                    stringResource(Res.string.sync_network_wifi_connected)
                network.ethernetAvailable && network.addresses.isNotEmpty() ->
                    stringResource(Res.string.sync_network_ethernet_connected)
                else -> stringResource(Res.string.sync_network_lan_unavailable)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (effectiveChannel == SyncChannelMode.LAN && network.addresses.isNotEmpty()) {
                SyncStatusPill(
                    text = network.addresses.first(),
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                    useMonospace = true,
                )
            }
        }
    }

    val trailingHeader = when {
        snapshot.isEstimating && estimatedTotal == null -> stringResource(Res.string.sync_scope_estimating)
        overLimit && estimatedTotal != null -> stringResource(Res.string.sync_scope_over_limit_header, formatCompactBytes(estimatedTotal))
        estimatedTotal != null -> stringResource(Res.string.sync_scope_estimate_header, formatCompactBytes(estimatedTotal))
        else -> null
    }

    InfinitySettingsSection(
        title = stringResource(Res.string.sync_section_scope),
        ordinal = 2,
        trailingHeader = trailingHeader,
        footer = stringResource(if (overLimit) Res.string.sync_scope_over_limit_hint else Res.string.sync_scope_footer),
        bottomSpacing = 0.dp,
    ) {
        ProvideUniformRowHeight(twoLine = true) {
            val supportsBuiltInProxy = LocalPlatformCapabilities.current.supportsBuiltInProxy
            val layerRows = listOf(
                Triple(BackupLayer.CORE, Res.string.sync_layer_core_title, Res.string.sync_layer_core_desc),
                Triple(BackupLayer.KNOWLEDGE, Res.string.sync_layer_knowledge_title, Res.string.sync_layer_knowledge_desc),
                Triple(BackupLayer.SESSIONS, Res.string.sync_layer_sessions_title, Res.string.sync_layer_sessions_desc),
                Triple(BackupLayer.RECORDINGS, Res.string.sync_layer_recordings_title, Res.string.sync_layer_recordings_desc),
                Triple(BackupLayer.WORKSPACE_FILES, Res.string.sync_layer_files_title, Res.string.sync_layer_files_desc),
                Triple(
                    BackupLayer.SECRETS,
                    if (supportsBuiltInProxy) Res.string.sync_layer_secrets_title else Res.string.desktop_sync_layer_secrets_title,
                    if (supportsBuiltInProxy) Res.string.sync_layer_secrets_desc else Res.string.desktop_sync_layer_secrets_desc,
                ),
            )
            layerRows.forEachIndexed { index, (layer, titleRes, descRes) ->
                if (index > 0) InfinityGroupDivider()
                val sizeLabel = snapshot.estimates[layer]
                    ?.takeIf { layer != BackupLayer.SECRETS || it.sizeBytes > 0L }
                    ?.let { formatCompactBytes(it.sizeBytes) }
                val alwaysLabel = if (layer == BackupLayer.CORE) stringResource(Res.string.backup_layer_always) else null
                val segments = listOfNotNull(sizeLabel, alwaysLabel, stringResource(descRes))
                if (layer == BackupLayer.CORE) {
                    InfinitySettingsRowLayout(
                        title = stringResource(titleRes),
                        subtitleSegments = segments,
                        subtitleMaxLines = 1,
                        modifier = Modifier.testTag("sync_layer_core"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(Res.string.backup_layer_always),
                            tint = scheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    val checked = layer in snapshot.layers
                    InfinitySettingsRowLayout(
                        title = stringResource(titleRes),
                        subtitleSegments = segments,
                        subtitleMaxLines = 1,
                        modifier = Modifier
                            .testTag("sync_layer_${layer.name.lowercase()}")
                            .toggleable(value = checked, role = Role.Switch) { next ->
                                haptics.toggle(next)
                                onToggleLayer(layer, next)
                            },
                    ) {
                        Switch(checked = checked, onCheckedChange = null)
                    }
                }
            }
        }
    }

    val canGenerate = !overLimit && (effectiveChannel == SyncChannelMode.HOTSPOT || lanAvailable)
    InfinityButton(
        text = stringResource(Res.string.sync_action_generate_qr),
        onClick = onStartSend,
        enabled = canGenerate,
        variant = InfinityButtonVariant.Primary,
        size = InfinityButtonSize.Large,
        icon = Icons.Rounded.QrCode2,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sync_generate_qr_button"),
    )
}

@Composable
private fun SyncQrWaitingContent(
    snapshot: SyncUiSnapshot,
    qrReady: SyncSessionState.QrReady,
    supportsHotspot: Boolean,
    onSwitchToHotspot: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val qrMatrix = remember(qrReady.uri) { SyncQrGraphics.encodeQrMatrix(qrReady.uri) }
    val estimatedTotal = estimatedSelectedSyncBytes(snapshot.layers, snapshot.estimates)
    val layerNames = selectedSyncLayerNames(snapshot.layers)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SyncStatusPill(
                    text = stringResource(
                        if (snapshot.channel == SyncChannelMode.HOTSPOT) Res.string.sync_channel_hotspot
                        else Res.string.sync_channel_lan,
                    ),
                    containerColor = domain.success.copy(alpha = 0.14f),
                    contentColor = domain.success,
                    icon = if (snapshot.channel == SyncChannelMode.HOTSPOT) Icons.Rounded.WifiTethering else Icons.Rounded.Wifi,
                )
                SyncStatusPill(
                    text = stringResource(Res.string.sync_qr_expires_in, formatSyncCountdown(qrReady.secondsRemaining)),
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                    useMonospace = true,
                )
            }

            // 强制纯白静区，确保深色主题下相机快速对焦解码。
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(InfinityPureWhite)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (qrMatrix != null) {
                    SyncQrCanvas(
                        matrix = qrMatrix,
                        contentDescription = stringResource(Res.string.sync_qr_content_desc),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                InfinityMetaLine(
                    segments = listOfNotNull(
                        stringResource(Res.string.sync_qr_scope_prefix, layerNames),
                        estimatedTotal?.let(::formatCompactBytes),
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(Res.string.sync_qr_scan_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (supportsHotspot && snapshot.channel == SyncChannelMode.LAN) {
            InfinityButton(
                text = stringResource(Res.string.sync_action_switch_hotspot),
                onClick = onSwitchToHotspot,
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Standard,
                icon = Icons.Rounded.WifiTethering,
                modifier = Modifier.weight(1f),
            )
        }
        InfinityButton(
            text = stringResource(Res.string.sync_action_cancel),
            onClick = onCancel,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Standard,
            icon = Icons.Rounded.Close,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SyncPairingContent(
    role: SyncRole,
    channel: SyncChannelMode,
    confirmation: SyncConfirmation,
    onConfirmReceive: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(
                        if (role == SyncRole.RECEIVER) Res.string.sync_confirm_receive_title
                        else Res.string.sync_confirm_sender_waiting_title,
                    ),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (role == SyncRole.RECEIVER) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        InfinityMetaLine(
                            segments = listOf(
                                stringResource(Res.string.sync_confirm_from_device, confirmation.senderName),
                                stringResource(
                                    if (channel == SyncChannelMode.HOTSPOT) Res.string.sync_transfer_channel_hotspot_tls
                                    else Res.string.sync_transfer_channel_lan_tls,
                                ),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(Res.string.sync_confirm_sender_waiting_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHigh)
                    .border(0.6.dp, scheme.primary.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .padding(vertical = 14.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(Res.string.sync_confirm_code_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = confirmation.securityCode,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        letterSpacing = 2.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(Res.string.sync_confirm_replace_header, formatCompactBytes(confirmation.totalBytes)),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BackupLayer.entries.filter { it in confirmation.scope.layers && it != BackupLayer.SECRETS }.forEach { layer ->
                        val sizeText = confirmation.scope.statistics[layer]?.sizeBytes?.let(::formatCompactBytes)
                        val shortName = syncLayerShortName(layer)
                        val label = buildString {
                            append(shortName)
                            if (sizeText != null) {
                                append(' ')
                                append(sizeText)
                            }
                        }
                        SyncStatusPill(
                            text = label,
                            containerColor = scheme.surfaceContainerHigh,
                            contentColor = scheme.onSurface,
                            borderColor = scheme.outlineVariant.copy(alpha = 0.35f),
                        )
                    }
                    if (BackupLayer.SECRETS in confirmation.scope.layers) {
                        SyncStatusPill(
                            text = stringResource(
                                if (confirmation.scope.includesBuiltInProxy) Res.string.sync_confirm_includes_proxy_secrets
                                else Res.string.sync_confirm_includes_secrets,
                            ),
                            containerColor = domain.warning.copy(alpha = 0.16f),
                            contentColor = domain.warning,
                            icon = Icons.Rounded.Shield,
                        )
                    }
                }
                InfinityGroupDivider(startInset = 0.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    val retainedText = if (confirmation.retainedLayers.isEmpty()) {
                        stringResource(Res.string.sync_confirm_retained_none)
                    } else {
                        stringResource(Res.string.sync_confirm_retained_prefix, selectedSyncLayerNames(confirmation.retainedLayers))
                    }
                    val availBytes = confirmation.availableBytes
                    val availText = if (availBytes != null) {
                        stringResource(Res.string.sync_confirm_available_space, formatCompactBytes(availBytes))
                    } else {
                        null
                    }
                    InfinityMetaLine(
                        segments = listOfNotNull(retainedText, availText),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            if (role == SyncRole.RECEIVER) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.sync_action_reject),
                        onClick = onCancel,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Large,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.sync_action_accept),
                        onClick = onConfirmReceive,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Large,
                        icon = Icons.Rounded.Check,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("sync_confirm_receive_button"),
                    )
                }
            } else {
                InfinityButton(
                    text = stringResource(Res.string.sync_action_cancel),
                    onClick = onCancel,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.Close,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SyncTransferProgressContent(
    role: SyncRole,
    channel: SyncChannelMode,
    session: SyncSessionState,
    progress: SyncProgress,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val fraction = if (progress.totalBytes > 0L) {
        (progress.confirmedBytes.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val percent = (fraction * 100f).toInt().coerceIn(0, 100)
    val checklist = transferChecklistStates(session)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    val leftLabel = stringResource(
                        if (role == SyncRole.SENDER) Res.string.sync_transfer_local_device
                        else Res.string.sync_transfer_remote_device,
                    )
                    val rightLabel = stringResource(
                        if (role == SyncRole.SENDER) Res.string.sync_transfer_remote_device
                        else Res.string.sync_transfer_local_device,
                    )
                    Text(
                        text = leftLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(Res.string.sync_transfer_direction_cd),
                        tint = scheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SyncStatusPill(
                    text = stringResource(
                        if (channel == SyncChannelMode.HOTSPOT) Res.string.sync_transfer_channel_hotspot_tls
                        else Res.string.sync_transfer_channel_lan_tls,
                    ),
                    containerColor = domain.success.copy(alpha = 0.14f),
                    contentColor = domain.success,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = InfinityMonospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = scheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    InfinityMetaLine(
                        segments = listOf(
                            stringResource(Res.string.sync_transfer_chunk_progress, progress.currentChunk, progress.totalChunks.coerceAtLeast(1)),
                            stringResource(
                                if (progress.phase == SyncTransferPhase.RECONNECTING) Res.string.sync_transfer_reconnecting
                                else Res.string.sync_transfer_chunk_verified,
                            ),
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                    )
                }
                InfinityLinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SyncMetricColumn(
                    label = stringResource(Res.string.sync_transfer_metric_confirmed),
                    value = formatConfirmedPair(progress.confirmedBytes, progress.totalBytes),
                    modifier = Modifier.weight(1.3f),
                )
                SyncMetricColumn(
                    label = stringResource(Res.string.sync_transfer_metric_rate),
                    value = formatTransferRate(progress.bytesPerSecond),
                    modifier = Modifier.weight(1.0f),
                )
                SyncMetricColumn(
                    label = stringResource(Res.string.sync_transfer_metric_eta),
                    value = formatEtaText(progress.etaSeconds),
                    modifier = Modifier.weight(0.75f),
                )
            }

            InfinityGroupDivider(startInset = 0.dp)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SyncStepRow(stringResource(Res.string.sync_transfer_step_1), checklist[0])
                SyncStepRow(stringResource(Res.string.sync_transfer_step_2), checklist[1])
                SyncStepRow(stringResource(Res.string.sync_transfer_step_3), checklist[2])
                SyncStepRow(stringResource(Res.string.sync_transfer_step_4), checklist[3])
            }
        }
    }

    Text(
        text = stringResource(Res.string.sync_transfer_footer),
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 8.dp),
    )

    InfinityButton(
        text = stringResource(Res.string.sync_action_cancel_transfer),
        onClick = onCancel,
        variant = InfinityButtonVariant.DestructiveSurface,
        size = InfinityButtonSize.Standard,
        icon = Icons.Rounded.Close,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SyncBusyCard(
    title: String,
    description: String,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityCircularProgressIndicator(modifier = Modifier.size(32.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
    }
    InfinityButton(
        text = stringResource(Res.string.sync_action_cancel),
        onClick = onCancel,
        variant = InfinityButtonVariant.Surface,
        size = InfinityButtonSize.Standard,
        icon = Icons.Rounded.Close,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SyncTerminalCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String,
    primaryText: String,
    primaryIcon: ImageVector? = null,
    onPrimaryClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    InfinityButton(
        text = primaryText,
        onClick = onPrimaryClick,
        variant = InfinityButtonVariant.Primary,
        size = InfinityButtonSize.Large,
        icon = primaryIcon,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SyncFailedCard(
    error: SyncError,
    channel: SyncChannelMode,
    supportsHotspot: Boolean,
    onGrantWifiAndRetry: () -> Unit,
    onRetryHotspot: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = scheme.error,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = stringResource(Res.string.sync_failed_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = error.messageZh,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (supportsHotspot && error == SyncError.WIFI_PERMISSION) {
        InfinityButton(
            text = stringResource(Res.string.sync_action_grant_wifi_retry),
            onClick = onGrantWifiAndRetry,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Large,
            icon = Icons.Rounded.WifiTethering,
            modifier = Modifier.fillMaxWidth(),
        )
    } else if (supportsHotspot && error == SyncError.NETWORK && channel == SyncChannelMode.LAN) {
        InfinityButton(
            text = stringResource(Res.string.sync_action_retry_hotspot),
            onClick = onRetryHotspot,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Large,
            icon = Icons.Rounded.WifiTethering,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    InfinityButton(
        text = stringResource(Res.string.sync_action_back_to_config),
        onClick = onDismiss,
        variant = InfinityButtonVariant.Surface,
        size = InfinityButtonSize.Standard,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun SyncStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color = contentColor.copy(alpha = 0.24f),
    icon: ImageVector? = null,
    useMonospace: Boolean = false,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .border(0.6.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = if (useMonospace) InfinityMonospace else MaterialTheme.typography.labelSmall.fontFamily,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SyncMetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SyncStepRow(
    text: String,
    status: SyncStepState,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (status) {
            SyncStepState.DONE -> Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = domain.success,
                modifier = Modifier.size(16.dp),
            )
            SyncStepState.ACTIVE -> Box(
                modifier = Modifier
                    .size(16.dp)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
            )
            SyncStepState.PENDING -> Box(
                modifier = Modifier
                    .size(16.dp)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .border(1.2.dp, scheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (status == SyncStepState.ACTIVE) FontWeight.Medium else FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
            color = when (status) {
                SyncStepState.ACTIVE -> scheme.onSurface
                SyncStepState.DONE -> scheme.onSurfaceVariant
                SyncStepState.PENDING -> scheme.onSurfaceVariant.copy(alpha = 0.65f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun formatEtaText(etaSeconds: Long?): String {
    if (etaSeconds == null || etaSeconds < 0L) return stringResource(Res.string.sync_transfer_eta_calculating)
    val clamped = etaSeconds.coerceAtLeast(1L)
    return if (clamped < 60L) {
        stringResource(Res.string.sync_transfer_eta_seconds, clamped.toInt())
    } else {
        stringResource(Res.string.sync_transfer_eta_minutes, (clamped / 60L).toInt(), (clamped % 60L).toInt())
    }
}

@Composable
private fun syncLayerShortName(layer: BackupLayer): String = stringResource(
    when (layer) {
        BackupLayer.CORE -> Res.string.backup_layer_core
        BackupLayer.KNOWLEDGE -> Res.string.backup_content_library
        BackupLayer.SESSIONS -> Res.string.backup_content_sessions
        BackupLayer.WORKSPACE_FILES -> Res.string.backup_layer_files
        BackupLayer.SECRETS -> Res.string.sync_layer_secrets_title
        BackupLayer.RECORDINGS -> Res.string.sync_layer_recordings_title
    },
)

@Composable
private fun selectedSyncLayerNames(layers: Collection<BackupLayer>): String =
    BackupLayer.entries.filter { it in layers }.map { syncLayerShortName(it) }
        .joinToString(stringResource(Res.string.backup_layer_separator))
