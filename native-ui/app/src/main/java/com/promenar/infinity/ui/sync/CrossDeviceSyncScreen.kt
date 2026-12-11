package com.promenar.infinity.ui.sync

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.R
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.engine.SyncChannelMode
import com.promenar.infinity.data.sync.engine.SyncConfirmation
import com.promenar.infinity.data.sync.engine.SyncProgress
import com.promenar.infinity.data.sync.engine.SyncRole
import com.promenar.infinity.data.sync.engine.SyncSessionState
import com.promenar.infinity.data.sync.engine.SyncTransferPhase
import com.promenar.infinity.data.sync.engine.SyncUiSnapshot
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

@Composable
fun CrossDeviceSyncScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: CrossDeviceSyncViewModel = viewModel(
        factory = CrossDeviceSyncViewModel.factory(context.applicationContext as Application),
    )
    CrossDeviceSyncScreen(onNavigateBack = onNavigateBack, viewModel = viewModel)
}

@Composable
internal fun CrossDeviceSyncScreen(
    onNavigateBack: () -> Unit,
    viewModel: CrossDeviceSyncViewModel,
) {
    val context = LocalContext.current
    val snapshot by viewModel.syncState.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val invalidScanHint by viewModel.invalidScanHint.collectAsState()

    val hotspotPermission = remember(viewModel) { viewModel.hotspotPermission() }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var pendingHotspotStart by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        cameraGranted = granted
    }
    val hotspotPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.refreshEstimate()
        val granted = results[hotspotPermission] == true
        if (granted && pendingHotspotStart) {
            pendingHotspotStart = false
            viewModel.switchToHotspotAndSend()
        } else {
            pendingHotspotStart = false
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshEstimate()
    }

    fun launchHotspotOrRequestPermission() {
        val granted = ContextCompat.checkSelfPermission(context, hotspotPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.switchToHotspotAndSend()
        } else {
            pendingHotspotStart = true
            val permissions = if (hotspotPermission == Manifest.permission.ACCESS_FINE_LOCATION) {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            } else {
                arrayOf(hotspotPermission)
            }
            hotspotPermissionLauncher.launch(permissions)
        }
    }

    fun startSendWithSelectedChannel() {
        if (snapshot.channel == SyncChannelMode.HOTSPOT) {
            launchHotspotOrRequestPermission()
        } else {
            viewModel.startSender()
        }
    }

    val topTitle = when (snapshot.session) {
        is SyncSessionState.QrReady -> stringResource(R.string.sync_qr_waiting_title)
        is SyncSessionState.Transfer, is SyncSessionState.Validating -> stringResource(R.string.sync_transfer_title)
        else -> stringResource(R.string.sync_title)
    }

    val topBarActions: @Composable () -> Unit = {
        if (snapshot.session is SyncSessionState.QrReady) {
            InfinityButton(
                text = stringResource(R.string.sync_action_refresh),
                onClick = { viewModel.restartSender() },
                variant = InfinityButtonVariant.Outline,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Refresh,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }

    InfinitySettingsPageLayout(
        title = topTitle,
        onBack = onNavigateBack,
        actions = { topBarActions() },
    ) { innerPadding ->
        CrossDeviceSyncBody(
            snapshot = snapshot,
            selectedTab = selectedTab,
            cameraGranted = cameraGranted,
            invalidScanHint = invalidScanHint,
            onSelectTab = viewModel::selectTab,
            onSelectChannel = viewModel::selectChannel,
            onToggleLayer = viewModel::toggleLayer,
            onStartSend = ::startSendWithSelectedChannel,
            onSwitchToHotspot = ::launchHotspotOrRequestPermission,
            onRequestCameraPermission = { cameraLauncher.launch(Manifest.permission.CAMERA) },
            onQrScanned = { raw -> viewModel.handleScannedQr(raw) },
            onConfirmReceive = { viewModel.confirmReceive() },
            onCancel = { viewModel.cancel() },
            onDismissResult = {
                viewModel.dismissTerminalState()
                viewModel.refreshEstimate()
            },
            onRequestWifiPermissionRetry = ::launchHotspotOrRequestPermission,
            onRequestRestart = { viewModel.requestPendingRestart() },
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding),
        )
    }
}

@Composable
internal fun CrossDeviceSyncBody(
    snapshot: SyncUiSnapshot,
    selectedTab: SyncRoleTab,
    cameraGranted: Boolean,
    invalidScanHint: Boolean,
    onSelectTab: (SyncRoleTab) -> Unit,
    onSelectChannel: (SyncChannelMode) -> Unit,
    onToggleLayer: (BackupLayer, Boolean) -> Unit,
    onStartSend: () -> Unit,
    onSwitchToHotspot: () -> Unit,
    onRequestCameraPermission: () -> Unit,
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
                cameraGranted = cameraGranted,
                invalidScanHint = invalidScanHint,
                onSelectTab = onSelectTab,
                onSelectChannel = onSelectChannel,
                onToggleLayer = onToggleLayer,
                onStartSend = onStartSend,
                onRequestCameraPermission = onRequestCameraPermission,
                onQrScanned = onQrScanned,
            )
            SyncSessionState.Preparing -> SyncBusyCard(
                title = stringResource(R.string.sync_preparing_title),
                description = stringResource(R.string.sync_preparing_desc),
                onCancel = onCancel,
            )
            SyncSessionState.Connecting -> SyncBusyCard(
                title = stringResource(R.string.sync_connecting_title),
                description = stringResource(R.string.sync_connecting_desc),
                onCancel = onCancel,
            )
            is SyncSessionState.QrReady -> SyncQrWaitingContent(
                snapshot = snapshot,
                qrReady = session,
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
                title = stringResource(R.string.sync_ready_restart_title),
                description = stringResource(R.string.sync_ready_restart_desc),
                primaryText = stringResource(R.string.sync_action_restart_now),
                primaryIcon = Icons.Rounded.RestartAlt,
                onPrimaryClick = onRequestRestart,
            )
            SyncSessionState.Completed -> SyncTerminalCard(
                icon = Icons.Rounded.CheckCircle,
                iconTint = MaterialTheme.infinityDomainColors.success,
                title = stringResource(R.string.sync_completed_title),
                description = stringResource(
                    if (snapshot.role == SyncRole.SENDER) R.string.sync_completed_sender_desc
                    else R.string.sync_completed_receiver_desc,
                ),
                primaryText = stringResource(R.string.sync_action_back_to_config),
                onPrimaryClick = onDismissResult,
            )
            SyncSessionState.Cancelled -> SyncTerminalCard(
                icon = Icons.Rounded.Close,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                title = stringResource(R.string.sync_cancelled_title),
                description = stringResource(R.string.sync_cancelled_desc),
                primaryText = stringResource(R.string.sync_action_back_to_config),
                onPrimaryClick = onDismissResult,
            )
            is SyncSessionState.Failed -> SyncFailedCard(
                error = session.code,
                channel = snapshot.channel,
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
    cameraGranted: Boolean,
    invalidScanHint: Boolean,
    onSelectTab: (SyncRoleTab) -> Unit,
    onSelectChannel: (SyncChannelMode) -> Unit,
    onToggleLayer: (BackupLayer, Boolean) -> Unit,
    onStartSend: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onQrScanned: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val haptics = LocalInfinityHaptics.current

    InfinitySegmentedControl(
        segments = listOf(
            InfinitySegment(
                value = SyncRoleTab.SEND,
                label = stringResource(R.string.sync_role_send),
                leading = { Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp)) },
            ),
            InfinitySegment(
                value = SyncRoleTab.RECEIVE,
                label = stringResource(R.string.sync_role_receive),
                leading = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
            ),
        ),
        selected = selectedTab,
        onSelect = onSelectTab,
        fillWidth = true,
        modifier = Modifier.testTag("sync_role_segmented"),
    )

    if (selectedTab == SyncRoleTab.RECEIVE) {
        SyncQrScannerCard(
            cameraGranted = cameraGranted,
            invalidCodeHint = invalidScanHint,
            onRequestCameraPermission = onRequestCameraPermission,
            onQrScanned = onQrScanned,
        )
        return
    }

    val network = snapshot.localNetwork
    val lanAvailable = (network.wifiAvailable || network.ethernetAvailable) && network.addresses.isNotEmpty()
    val estimatedTotal = estimatedSelectedSyncBytes(snapshot.layers, snapshot.estimates)
    val overLimit = isSyncEstimateOverLimit(estimatedTotal)

    InfinitySettingsSection(
        title = stringResource(R.string.sync_section_connection),
        footer = stringResource(R.string.sync_connection_footer),
        bottomSpacing = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(
                        value = SyncChannelMode.LAN,
                        label = stringResource(R.string.sync_channel_lan),
                        leading = { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    ),
                    InfinitySegment(
                        value = SyncChannelMode.HOTSPOT,
                        label = stringResource(R.string.sync_channel_hotspot),
                        leading = { Icon(Icons.Rounded.WifiTethering, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    ),
                ),
                selected = snapshot.channel,
                onSelect = onSelectChannel,
                fillWidth = true,
                compact = true,
                modifier = Modifier.testTag("sync_channel_segmented"),
            )
        }
        InfinityGroupDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val dotColor = when {
                snapshot.channel == SyncChannelMode.HOTSPOT -> domain.success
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
                snapshot.channel == SyncChannelMode.HOTSPOT && network.hotspotPermissionGranted ->
                    stringResource(R.string.sync_network_hotspot_ready)
                snapshot.channel == SyncChannelMode.HOTSPOT ->
                    stringResource(R.string.sync_network_hotspot_need_permission)
                network.wifiAvailable && network.addresses.isNotEmpty() ->
                    stringResource(R.string.sync_network_wifi_connected)
                network.ethernetAvailable && network.addresses.isNotEmpty() ->
                    stringResource(R.string.sync_network_ethernet_connected)
                else -> stringResource(R.string.sync_network_lan_unavailable)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (snapshot.channel == SyncChannelMode.LAN && network.addresses.isNotEmpty()) {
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
        snapshot.isEstimating && estimatedTotal == null -> stringResource(R.string.sync_scope_estimating)
        overLimit && estimatedTotal != null -> stringResource(R.string.sync_scope_over_limit_header, formatCompactBytes(estimatedTotal))
        estimatedTotal != null -> stringResource(R.string.sync_scope_estimate_header, formatCompactBytes(estimatedTotal))
        else -> null
    }

    InfinitySettingsSection(
        title = stringResource(R.string.sync_section_scope),
        trailingHeader = trailingHeader,
        footer = stringResource(if (overLimit) R.string.sync_scope_over_limit_hint else R.string.sync_scope_footer),
        bottomSpacing = 0.dp,
    ) {
        ProvideUniformRowHeight(twoLine = true) {
            val layerRows = listOf(
                Triple(BackupLayer.CORE, R.string.sync_layer_core_title, R.string.sync_layer_core_desc),
                Triple(BackupLayer.KNOWLEDGE, R.string.sync_layer_knowledge_title, R.string.sync_layer_knowledge_desc),
                Triple(BackupLayer.SESSIONS, R.string.sync_layer_sessions_title, R.string.sync_layer_sessions_desc),
                Triple(BackupLayer.WORKSPACE_FILES, R.string.sync_layer_files_title, R.string.sync_layer_files_desc),
                Triple(BackupLayer.SECRETS, R.string.sync_layer_secrets_title, R.string.sync_layer_secrets_desc),
            )
            layerRows.forEachIndexed { index, (layer, titleRes, descRes) ->
                if (index > 0) InfinityGroupDivider()
                val sizeLabel = snapshot.estimates[layer]
                    ?.takeIf { layer != BackupLayer.SECRETS || it.sizeBytes > 0L }
                    ?.let { formatCompactBytes(it.sizeBytes) }
                val alwaysLabel = if (layer == BackupLayer.CORE) stringResource(R.string.backup_layer_always) else null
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
                            contentDescription = stringResource(R.string.backup_layer_always),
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

    val canGenerate = !overLimit && (snapshot.channel == SyncChannelMode.HOTSPOT || lanAvailable)
    InfinityButton(
        text = stringResource(R.string.sync_action_generate_qr),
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
    onSwitchToHotspot: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val bitmap = remember(qrReady.uri) { SyncQrGraphics.renderQrBitmap(qrReady.uri) }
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
                        if (snapshot.channel == SyncChannelMode.HOTSPOT) R.string.sync_channel_hotspot
                        else R.string.sync_channel_lan,
                    ),
                    containerColor = domain.success.copy(alpha = 0.14f),
                    contentColor = domain.success,
                    icon = if (snapshot.channel == SyncChannelMode.HOTSPOT) Icons.Rounded.WifiTethering else Icons.Rounded.Wifi,
                )
                SyncStatusPill(
                    text = stringResource(R.string.sync_qr_expires_in, formatSyncCountdown(qrReady.secondsRemaining)),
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
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.sync_qr_content_desc),
                        filterQuality = FilterQuality.None,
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
                        stringResource(R.string.sync_qr_scope_prefix, layerNames),
                        estimatedTotal?.let(::formatCompactBytes),
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.sync_qr_scan_hint),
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
        if (snapshot.channel == SyncChannelMode.LAN) {
            InfinityButton(
                text = stringResource(R.string.sync_action_switch_hotspot),
                onClick = onSwitchToHotspot,
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Standard,
                icon = Icons.Rounded.WifiTethering,
                modifier = Modifier.weight(1f),
            )
        }
        InfinityButton(
            text = stringResource(R.string.sync_action_cancel),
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
                        if (role == SyncRole.RECEIVER) R.string.sync_confirm_receive_title
                        else R.string.sync_confirm_sender_waiting_title,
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
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        InfinityMetaLine(
                            segments = listOf(
                                stringResource(R.string.sync_confirm_from_device, confirmation.senderName),
                                stringResource(
                                    if (channel == SyncChannelMode.HOTSPOT) R.string.sync_transfer_channel_hotspot_tls
                                    else R.string.sync_transfer_channel_lan_tls,
                                ),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.sync_confirm_sender_waiting_desc),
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
                    text = stringResource(R.string.sync_confirm_code_label),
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
                    text = stringResource(R.string.sync_confirm_replace_header, formatCompactBytes(confirmation.totalBytes)),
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
                        val label = buildString {
                            append(syncLayerShortName(layer))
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
                                if (confirmation.scope.includesBuiltInProxy) R.string.sync_confirm_includes_proxy_secrets
                                else R.string.sync_confirm_includes_secrets,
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
                        stringResource(R.string.sync_confirm_retained_none)
                    } else {
                        stringResource(R.string.sync_confirm_retained_prefix, selectedSyncLayerNames(confirmation.retainedLayers))
                    }
                    InfinityMetaLine(
                        segments = listOfNotNull(
                            retainedText,
                            confirmation.availableBytes?.let {
                                stringResource(R.string.sync_confirm_available_space, formatCompactBytes(it))
                            },
                        ),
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
                        text = stringResource(R.string.sync_action_reject),
                        onClick = onCancel,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Large,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = stringResource(R.string.sync_action_accept),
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
                    text = stringResource(R.string.sync_action_cancel),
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
                        if (role == SyncRole.SENDER) R.string.sync_transfer_local_device
                        else R.string.sync_transfer_remote_device,
                    )
                    val rightLabel = stringResource(
                        if (role == SyncRole.SENDER) R.string.sync_transfer_remote_device
                        else R.string.sync_transfer_local_device,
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
                        contentDescription = stringResource(R.string.sync_transfer_direction_cd),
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
                        if (channel == SyncChannelMode.HOTSPOT) R.string.sync_transfer_channel_hotspot_tls
                        else R.string.sync_transfer_channel_lan_tls,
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
                            stringResource(R.string.sync_transfer_chunk_progress, progress.currentChunk, progress.totalChunks.coerceAtLeast(1)),
                            stringResource(
                                if (progress.phase == SyncTransferPhase.RECONNECTING) R.string.sync_transfer_reconnecting
                                else R.string.sync_transfer_chunk_verified,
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
                    label = stringResource(R.string.sync_transfer_metric_confirmed),
                    value = formatConfirmedPair(progress.confirmedBytes, progress.totalBytes),
                    modifier = Modifier.weight(1.3f),
                )
                SyncMetricColumn(
                    label = stringResource(R.string.sync_transfer_metric_rate),
                    value = formatTransferRate(progress.bytesPerSecond),
                    modifier = Modifier.weight(1.0f),
                )
                SyncMetricColumn(
                    label = stringResource(R.string.sync_transfer_metric_eta),
                    value = formatEtaText(progress.etaSeconds),
                    modifier = Modifier.weight(0.75f),
                )
            }

            InfinityGroupDivider(startInset = 0.dp)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SyncStepRow(stringResource(R.string.sync_transfer_step_1), checklist[0])
                SyncStepRow(stringResource(R.string.sync_transfer_step_2), checklist[1])
                SyncStepRow(stringResource(R.string.sync_transfer_step_3), checklist[2])
                SyncStepRow(stringResource(R.string.sync_transfer_step_4), checklist[3])
            }
        }
    }

    Text(
        text = stringResource(R.string.sync_transfer_footer),
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 8.dp),
    )

    InfinityButton(
        text = stringResource(R.string.sync_action_cancel_transfer),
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
        text = stringResource(R.string.sync_action_cancel),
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
                text = stringResource(R.string.sync_failed_title),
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

    if (error == SyncError.WIFI_PERMISSION) {
        InfinityButton(
            text = stringResource(R.string.sync_action_grant_wifi_retry),
            onClick = onGrantWifiAndRetry,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Large,
            icon = Icons.Rounded.WifiTethering,
            modifier = Modifier.fillMaxWidth(),
        )
    } else if (error == SyncError.NETWORK && channel == SyncChannelMode.LAN) {
        InfinityButton(
            text = stringResource(R.string.sync_action_retry_hotspot),
            onClick = onRetryHotspot,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Large,
            icon = Icons.Rounded.WifiTethering,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    InfinityButton(
        text = stringResource(R.string.sync_action_back_to_config),
        onClick = onDismiss,
        variant = InfinityButtonVariant.Surface,
        size = InfinityButtonSize.Standard,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SyncStatusPill(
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
    if (etaSeconds == null || etaSeconds < 0L) return stringResource(R.string.sync_transfer_eta_calculating)
    val clamped = etaSeconds.coerceAtLeast(1L)
    return if (clamped < 60L) {
        stringResource(R.string.sync_transfer_eta_seconds, clamped.toInt())
    } else {
        stringResource(R.string.sync_transfer_eta_minutes, (clamped / 60L).toInt(), (clamped % 60L).toInt())
    }
}

@Composable
private fun syncLayerShortName(layer: BackupLayer): String = stringResource(
    when (layer) {
        BackupLayer.CORE -> R.string.backup_layer_core
        BackupLayer.KNOWLEDGE -> R.string.backup_content_library
        BackupLayer.SESSIONS -> R.string.backup_content_sessions
        BackupLayer.WORKSPACE_FILES -> R.string.backup_layer_files
        BackupLayer.SECRETS -> R.string.sync_layer_secrets_title
    },
)

@Composable
private fun selectedSyncLayerNames(layers: Collection<BackupLayer>): String =
    BackupLayer.entries.filter { it in layers }.map { syncLayerShortName(it) }
        .joinToString(stringResource(R.string.backup_layer_separator))
