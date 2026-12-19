package com.promenar.infinity.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.platform.formatPlatformShortFileSize
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.backup_content_keys
import com.promenar.infinity.resources.backup_content_library
import com.promenar.infinity.resources.backup_content_sessions
import com.promenar.infinity.resources.backup_error_cleanup
import com.promenar.infinity.resources.backup_error_configuration_missing
import com.promenar.infinity.resources.backup_error_connection
import com.promenar.infinity.resources.backup_error_document_open
import com.promenar.infinity.resources.backup_error_password_required
import com.promenar.infinity.resources.backup_error_reason_capacity
import com.promenar.infinity.resources.backup_error_reason_skill_content
import com.promenar.infinity.resources.backup_error_reason_workspace_mismatch
import com.promenar.infinity.resources.backup_error_remote_list
import com.promenar.infinity.resources.backup_error_restart
import com.promenar.infinity.resources.backup_error_restore
import com.promenar.infinity.resources.backup_error_stale_selection
import com.promenar.infinity.resources.backup_layer_core
import com.promenar.infinity.resources.backup_layer_files
import com.promenar.infinity.resources.backup_layer_recordings
import com.promenar.infinity.resources.backup_password_hint
import com.promenar.infinity.resources.backup_password_label
import com.promenar.infinity.resources.backup_password_mismatch
import com.promenar.infinity.resources.backup_restore_password_optional
import com.promenar.infinity.resources.backup_status_cancelling
import com.promenar.infinity.resources.backup_status_config_saved
import com.promenar.infinity.resources.backup_status_initializing
import com.promenar.infinity.resources.backup_status_listing
import com.promenar.infinity.resources.backup_status_remote_listed
import com.promenar.infinity.resources.backup_status_restarting
import com.promenar.infinity.resources.backup_status_saving_config
import com.promenar.infinity.resources.backup_status_staging_restore
import com.promenar.infinity.resources.backup_webdav_pass_label
import com.promenar.infinity.resources.backup_webdav_url_hint
import com.promenar.infinity.resources.backup_webdav_url_label
import com.promenar.infinity.resources.backup_webdav_user_label
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.onboarding_restore_back
import com.promenar.infinity.resources.onboarding_restore_cancel_restore
import com.promenar.infinity.resources.onboarding_restore_change
import com.promenar.infinity.resources.onboarding_restore_confirm
import com.promenar.infinity.resources.onboarding_restore_confirm_title
import com.promenar.infinity.resources.onboarding_restore_encrypted_hint
import com.promenar.infinity.resources.onboarding_restore_entry_subtitle
import com.promenar.infinity.resources.onboarding_restore_entry_title
import com.promenar.infinity.resources.onboarding_restore_keys_missing
import com.promenar.infinity.resources.onboarding_restore_meta_version
import com.promenar.infinity.resources.onboarding_restore_progress_note
import com.promenar.infinity.resources.onboarding_restore_progress_title
import com.promenar.infinity.resources.onboarding_restore_reading
import com.promenar.infinity.resources.onboarding_restore_retry_restart
import com.promenar.infinity.resources.onboarding_restore_sheet_desc
import com.promenar.infinity.resources.onboarding_restore_sheet_title
import com.promenar.infinity.resources.onboarding_restore_source_file
import com.promenar.infinity.resources.onboarding_restore_source_file_desc
import com.promenar.infinity.resources.onboarding_restore_source_webdav
import com.promenar.infinity.resources.onboarding_restore_source_webdav_desc
import com.promenar.infinity.resources.onboarding_restore_unknown_hint
import com.promenar.infinity.resources.onboarding_restore_webdav_backups
import com.promenar.infinity.resources.onboarding_restore_webdav_empty
import com.promenar.infinity.resources.onboarding_restore_webdav_list
import com.promenar.infinity.resources.settings_cross_device_sync
import com.promenar.infinity.resources.sync_action_accept
import com.promenar.infinity.resources.sync_action_cancel
import com.promenar.infinity.resources.sync_channel_lan
import com.promenar.infinity.resources.sync_confirm_code_label
import com.promenar.infinity.resources.sync_confirm_receive_title
import com.promenar.infinity.resources.sync_confirm_sender_waiting_desc
import com.promenar.infinity.resources.sync_failed_title
import com.promenar.infinity.resources.sync_qr_content_desc
import com.promenar.infinity.resources.sync_scanner_hint
import com.promenar.infinity.resources.sync_title
import com.promenar.infinity.ui.common.CompactOutlinedTextField
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.SecretField
import com.promenar.infinity.ui.common.cleartextUrlHelp
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

/** 恢复面板的页面；恢复进行中时无论停在哪一页都显示进度。 */
enum class OnboardingRestorePage { SOURCES, WEBDAV, LAN_SYNC, CONFIRM }

/** 恢复面板的跨端界面状态。 */
data class OnboardingRestoreSheetState(
    val page: OnboardingRestorePage = OnboardingRestorePage.SOURCES,
    val selected: OnboardingRestorePackage? = null,
    /** 正在读取本机文件的包头。 */
    val inspecting: Boolean = false,
    val status: OnboardingRestoreStatus = OnboardingRestoreStatus.Idle,
    val canExecute: Boolean = true,
    val capabilities: OnboardingRestoreCapabilities = OnboardingRestoreCapabilities(),
    val webdavUrl: String = "",
    val webdavUser: String = "",
    val hasWebDavPassword: Boolean = false,
    val remoteBackups: List<OnboardingRemoteBackupItem> = emptyList(),
    val remoteListed: Boolean = false,
)

class OnboardingRestoreSheetActions(
    val onPickFile: () -> Unit = {},
    val onOpenWebDav: () -> Unit = {},
    val onOpenLanSync: () -> Unit = {},
    val onListRemote: (url: String, user: String, password: String) -> Unit = { _, _, _ -> },
    val onRevealWebDavPassword: suspend () -> CharArray? = { null },
    val onSelectRemote: (OnboardingRemoteBackupItem) -> Unit = {},
    val onStartLanSync: (pairingPayload: String) -> Unit = {},
    val onConfirmLanSecurityCode: (code: String) -> Unit = {},
    val onBackToSources: () -> Unit = {},
    val onRestore: (password: String) -> Unit = {},
    val onCancelOperation: () -> Unit = {},
    val onRetryRestart: () -> Unit = {},
    val onCancelRestore: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

internal object OnboardingRestoreTags {
    const val ENTRY = "onboarding_restore_entry"
    const val SHEET = "onboarding_restore_sheet"
    const val SOURCE_FILE = "onboarding_restore_source_file"
    const val SOURCE_WEBDAV = "onboarding_restore_source_webdav"
    const val SOURCE_LAN_SYNC = "onboarding_restore_source_lan_sync"
    const val WEBDAV_URL = "onboarding_restore_webdav_url"
    const val WEBDAV_USER = "onboarding_restore_webdav_user"
    const val WEBDAV_PASSWORD = "onboarding_restore_webdav_password"
    const val WEBDAV_LIST = "onboarding_restore_webdav_list"
    const val LAN_SYNC_PAYLOAD = "onboarding_restore_lan_sync_payload"
    const val LAN_SYNC_CONNECT = "onboarding_restore_lan_sync_connect"
    const val LAN_SYNC_CODE = "onboarding_restore_lan_sync_code"
    const val REMOTE_PREFIX = "onboarding_restore_remote_"
    const val PASSWORD = "onboarding_restore_password"
    const val CONFIRM = "onboarding_restore_confirm"
    const val STATUS = "onboarding_restore_status"
}

/** 第一个配置步骤标题下方的“从备份恢复”入口：图标、标题、副标题与右侧箭头。 */
@Composable
internal fun OnboardingRestoreEntry(onClick: () -> Unit, enabled: Boolean = true) {
    OnboardingSheetOption(
        icon = { Icon(Icons.Rounded.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
        title = stringResource(Res.string.onboarding_restore_entry_title),
        subtitle = stringResource(Res.string.onboarding_restore_entry_subtitle),
        onClick = onClick,
        enabled = enabled,
        chevron = true,
        color = onboardingCardColor,
        border = BorderStroke(1.dp, onboardingLineColor),
        modifier = Modifier.testTag(OnboardingRestoreTags.ENTRY),
    )
}

/** 从备份恢复的底部面板；恢复进行中拦截下滑与返回关闭。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnboardingRestoreSheet(state: OnboardingRestoreSheetState, actions: OnboardingRestoreSheetActions) {
    val locked by rememberUpdatedState(state.status.isRestoreInFlight)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !locked },
    )
    InfinityModalSheet(
        onDismissRequest = { if (!locked) actions.onDismiss() },
        height = InfinitySheetHeight.Content,
        sheetState = sheetState,
        modifier = Modifier.testTag(OnboardingRestoreTags.SHEET),
    ) {
        OnboardingRestoreSheetContent(state, actions)
    }
}

@Composable
internal fun OnboardingRestoreSheetContent(
    state: OnboardingRestoreSheetState,
    actions: OnboardingRestoreSheetActions,
    timeText: @Composable (Long) -> String = { restoreTimeText(it) },
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = InfinitySpacing.XLarge)
            .padding(bottom = InfinitySpacing.XLarge),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when {
            state.status.isRestoreInFlight -> ProgressPage(state.status, actions)
            state.page == OnboardingRestorePage.WEBDAV -> WebDavPage(state, actions, timeText)
            state.page == OnboardingRestorePage.LAN_SYNC -> LanSyncPage(state, actions)
            state.page == OnboardingRestorePage.CONFIRM && state.selected != null -> ConfirmPage(state, state.selected, actions, timeText)
            else -> SourcesPage(state, actions)
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun SheetLead(text: String) {
    Text(text, style = OnboardingType.body(), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SourcesPage(state: OnboardingRestoreSheetState, actions: OnboardingRestoreSheetActions) {
    SheetTitle(stringResource(Res.string.onboarding_restore_sheet_title))
    SheetLead(stringResource(Res.string.onboarding_restore_sheet_desc))
    if (state.capabilities.supportsLocalFile) {
        OnboardingSheetOption(
            icon = { Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
            title = stringResource(Res.string.onboarding_restore_source_file),
            subtitle = state.capabilities.localFileHintOverride ?: stringResource(Res.string.onboarding_restore_source_file_desc),
            onClick = actions.onPickFile,
            enabled = state.canExecute && !state.inspecting,
            modifier = Modifier.testTag(OnboardingRestoreTags.SOURCE_FILE),
        )
    }
    if (state.capabilities.supportsWebDav) {
        OnboardingSheetOption(
            icon = { Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
            title = stringResource(Res.string.onboarding_restore_source_webdav),
            subtitle = stringResource(Res.string.onboarding_restore_source_webdav_desc),
            onClick = actions.onOpenWebDav,
            enabled = !state.inspecting,
            modifier = Modifier.testTag(OnboardingRestoreTags.SOURCE_WEBDAV),
        )
    }
    if (state.capabilities.supportsLanSync) {
        OnboardingSheetOption(
            icon = { Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
            title = stringResource(Res.string.settings_cross_device_sync),
            subtitle = stringResource(Res.string.sync_channel_lan),
            onClick = actions.onOpenLanSync,
            enabled = state.canExecute && !state.inspecting,
            modifier = Modifier.testTag(OnboardingRestoreTags.SOURCE_LAN_SYNC),
        )
    }
    if (state.inspecting) {
        StatusText(stringResource(Res.string.onboarding_restore_reading), error = false)
    } else if (state.status.isFailure) {
        onboardingRestoreStatusText(state.status)?.let { StatusText(it, error = true) }
    }
    InfinityButton(
        text = stringResource(Res.string.common_btn_cancel),
        onClick = actions.onDismiss,
        variant = InfinityButtonVariant.Surface,
        size = InfinityButtonSize.Standard,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** 平台可选注入的局域网扫码组件槽位（桌面端注入前置摄像头/图片/剪贴板扫码卡，替换默认手填文本框）。 */
val LocalOnboardingLanSyncScanner = staticCompositionLocalOf<(@Composable (enabled: Boolean, invalidHint: Boolean, onQrScanned: (String) -> Unit) -> Unit)?> { null }

@Composable
private fun LanSyncPage(state: OnboardingRestoreSheetState, actions: OnboardingRestoreSheetActions) {
    val platformScanner = LocalOnboardingLanSyncScanner.current
    if (platformScanner != null) {
        SheetTitle(stringResource(Res.string.sync_title))
        SheetLead(stringResource(Res.string.sync_scanner_hint))
        platformScanner(state.canExecute, state.status.isFailure) { payload ->
            actions.onStartLanSync(payload.trim())
        }
        if (state.status.isFailure) {
            onboardingRestoreStatusText(state.status)?.let { StatusText(it, error = true) }
        }
        InfinityButton(
            text = stringResource(Res.string.onboarding_restore_back),
            onClick = actions.onBackToSources,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Standard,
        )
        return
    }

    // 局域网配对载荷只留在内存，离开面板即清空。
    var pairingPayload by remember { mutableStateOf("") }
    DisposableEffect(Unit) { onDispose { pairingPayload = "" } }

    SheetTitle(stringResource(Res.string.sync_title))
    SheetLead(stringResource(Res.string.sync_scanner_hint))
    CompactOutlinedTextField(
        value = pairingPayload,
        onValueChange = { pairingPayload = it },
        label = stringResource(Res.string.sync_qr_content_desc),
        enabled = state.canExecute,
        modifier = Modifier.fillMaxWidth().testTag(OnboardingRestoreTags.LAN_SYNC_PAYLOAD),
    )
    if (state.status.isFailure) {
        onboardingRestoreStatusText(state.status)?.let { StatusText(it, error = true) }
    }
    InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
        InfinityButton(
            text = stringResource(Res.string.onboarding_restore_back),
            onClick = actions.onBackToSources,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Standard,
        )
        InfinityButton(
            text = stringResource(Res.string.sync_action_accept),
            onClick = {
                val payload = pairingPayload.trim()
                pairingPayload = ""
                actions.onStartLanSync(payload)
            },
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Standard,
            enabled = pairingPayload.isNotBlank() && state.canExecute,
            modifier = Modifier.testTag(OnboardingRestoreTags.LAN_SYNC_CONNECT),
        )
    }
}

@Composable
private fun WebDavPage(
    state: OnboardingRestoreSheetState,
    actions: OnboardingRestoreSheetActions,
    timeText: @Composable (Long) -> String,
) {
    var url by rememberSaveable(state.webdavUrl) { mutableStateOf(state.webdavUrl) }
    var user by rememberSaveable(state.webdavUser) { mutableStateOf(state.webdavUser) }
    // WebDAV 密码只留在内存，离开面板即清空。
    var password by remember { mutableStateOf("") }
    DisposableEffect(Unit) { onDispose { password = "" } }
    val busy = state.status is OnboardingRestoreStatus.SavingConfig || state.status is OnboardingRestoreStatus.ListingRemote
    val ready = url.isNotBlank() && user.isNotBlank() && (password.isNotEmpty() || state.hasWebDavPassword)

    SheetTitle(stringResource(Res.string.onboarding_restore_source_webdav))
    CompactOutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = stringResource(Res.string.backup_webdav_url_label),
        placeholder = stringResource(Res.string.backup_webdav_url_hint),
        supportingText = cleartextUrlHelp(url),
        enabled = !busy,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().testTag(OnboardingRestoreTags.WEBDAV_URL),
    )
    CompactOutlinedTextField(
        value = user,
        onValueChange = { user = it },
        label = stringResource(Res.string.backup_webdav_user_label),
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().testTag(OnboardingRestoreTags.WEBDAV_USER),
    )
    SecretField(
        value = password,
        onValueChange = { password = it },
        hasStoredSecret = state.hasWebDavPassword,
        onRevealRequest = actions.onRevealWebDavPassword,
        onClear = { password = "" },
        label = stringResource(Res.string.backup_webdav_pass_label),
        compact = true,
        modifier = Modifier.fillMaxWidth().testTag(OnboardingRestoreTags.WEBDAV_PASSWORD),
    )
    InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
        InfinityButton(
            text = stringResource(Res.string.onboarding_restore_back),
            onClick = actions.onBackToSources,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Standard,
        )
        InfinityButton(
            text = stringResource(Res.string.onboarding_restore_webdav_list),
            onClick = {
                actions.onListRemote(url.trim(), user.trim(), password)
                password = ""
            },
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Standard,
            enabled = ready && !busy && state.canExecute,
            modifier = Modifier.testTag(OnboardingRestoreTags.WEBDAV_LIST),
        )
    }
    onboardingRestoreStatusText(state.status)?.let { StatusText(it, error = state.status.isFailure) }
    if (state.remoteListed) {
        Text(stringResource(Res.string.onboarding_restore_webdav_backups), style = OnboardingType.eyebrow(), color = onboardingFaintText)
        if (state.remoteBackups.isEmpty()) {
            Text(stringResource(Res.string.onboarding_restore_webdav_empty), style = OnboardingType.caption(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.remoteBackups.forEach { remote ->
            val remoteTimeText = if (remote.lastModifiedEpochMillis > 0) timeText(remote.lastModifiedEpochMillis) else null
            val remoteSizeText = if (remote.sizeBytes >= 0) formatPlatformShortFileSize(remote.sizeBytes) else null
            OnboardingSheetOption(
                icon = { Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
                title = remote.fileName,
                subtitle = "",
                singleLineTitle = true,
                meta = listOfNotNull(
                    remoteTimeText,
                    remoteSizeText,
                ),
                onClick = { actions.onSelectRemote(remote) },
                enabled = state.canExecute,
                modifier = Modifier.testTag(OnboardingRestoreTags.REMOTE_PREFIX + remote.fileName),
            )
        }
    }
}

@Composable
private fun ConfirmPage(
    state: OnboardingRestoreSheetState,
    selected: OnboardingRestorePackage,
    actions: OnboardingRestoreSheetActions,
    timeText: @Composable (Long) -> String,
) {
    // 备份密码只留在内存，不进入可持久化的界面保存状态。
    var password by remember(selected) { mutableStateOf("") }
    DisposableEffect(selected) { onDispose { password = "" } }
    val peek = selected.peek
    val warning = MaterialTheme.infinityDomainColors.warning

    SheetTitle(stringResource(Res.string.onboarding_restore_confirm_title))
    Surface(
        shape = RoundedCornerShape(OnboardingDimens.CardRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(selected.name, style = OnboardingType.rowTitle(), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
            }
            val confirmTime = peek.createdAt ?: selected.modifiedAt
            val confirmTimeText = if (confirmTime != null) timeText(confirmTime) else null
            val confirmSizeBytes = selected.sizeBytes?.takeIf { it >= 0 }
            val confirmSizeText = if (confirmSizeBytes != null) formatPlatformShortFileSize(confirmSizeBytes) else null
            val confirmVersionText = if (peek.appVersion != null) stringResource(Res.string.onboarding_restore_meta_version, peek.appVersion) else null
            val meta = listOfNotNull(
                confirmTimeText,
                confirmSizeText,
                confirmVersionText,
            )
            if (meta.isNotEmpty()) {
                InfinityMetaLine(segments = meta, style = OnboardingType.rowSubtitle(), color = onboardingFaintText)
            }
            peek.layers?.let { layers ->
                InfinityTagScrollRow(spacing = 6.dp) {
                    BackupLayer.entries.filter { it in layers }.forEach { LayerChip(onboardingBackupLayerName(it), included = true) }
                    if (BackupLayer.SECRETS !in layers) LayerChip(stringResource(Res.string.onboarding_restore_keys_missing), included = false)
                }
            }
            when {
                peek.encrypted == true -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = warning, modifier = Modifier.size(14.dp))
                    Text(stringResource(Res.string.onboarding_restore_encrypted_hint), style = OnboardingType.caption(), color = warning)
                }
                peek.encrypted == null -> Text(
                    stringResource(Res.string.onboarding_restore_unknown_hint),
                    style = OnboardingType.caption(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (peek.needsPassword) {
        SecretField(
            value = password,
            onValueChange = { password = it },
            hasStoredSecret = false,
            onRevealRequest = { null },
            onClear = { password = "" },
            label = stringResource(Res.string.backup_password_label),
            placeholder = stringResource(Res.string.backup_password_hint),
            supportingText = if (peek.passwordOptional) stringResource(Res.string.backup_restore_password_optional) else null,
            compact = true,
            modifier = Modifier.fillMaxWidth().testTag(OnboardingRestoreTags.PASSWORD),
        )
    }
    if (state.status.isFailure) {
        onboardingRestoreStatusText(state.status)?.let { StatusText(it, error = true) }
    }
    InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
        InfinityButton(
            text = stringResource(Res.string.onboarding_restore_change),
            onClick = actions.onBackToSources,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Standard,
        )
        InfinityButton(
            text = stringResource(Res.string.onboarding_restore_confirm),
            onClick = {
                actions.onRestore(password)
                password = ""
            },
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Standard,
            enabled = state.canExecute && (peek.encrypted != true || password.isNotEmpty()),
            modifier = Modifier.testTag(OnboardingRestoreTags.CONFIRM),
        )
    }
}

@Composable
private fun ProgressPage(status: OnboardingRestoreStatus, actions: OnboardingRestoreSheetActions) {
    if (status is OnboardingRestoreStatus.AwaitingLanSecurityCode) {
        var code by remember { mutableStateOf("") }
        SheetTitle(stringResource(Res.string.sync_confirm_receive_title))
        SheetLead(status.detailMessage ?: stringResource(Res.string.sync_confirm_sender_waiting_desc))
        status.expectedCodeHint?.takeIf(String::isNotBlank)?.let { hint ->
            Surface(
                shape = RoundedCornerShape(OnboardingDimens.CardRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = InfinityMonospace,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        CompactOutlinedTextField(
            value = code,
            onValueChange = { input -> code = input.filter(Char::isDigit).take(6) },
            label = stringResource(Res.string.sync_confirm_code_label),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag(OnboardingRestoreTags.LAN_SYNC_CODE),
        )
        InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
            InfinityButton(
                text = stringResource(Res.string.sync_action_cancel),
                onClick = actions.onCancelOperation,
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Standard,
            )
            InfinityButton(
                text = stringResource(Res.string.sync_action_accept),
                onClick = { actions.onConfirmLanSecurityCode(code) },
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Standard,
                enabled = code.length == 6,
            )
        }
        return
    }

    SheetTitle(stringResource(Res.string.onboarding_restore_progress_title))
    if (!status.isRestoreBlocked) {
        val label = stringResource(Res.string.onboarding_restore_progress_title)
        val fraction = (status as? OnboardingRestoreStatus.Restoring)?.progressFraction
        val bar = Modifier.fillMaxWidth().semantics { contentDescription = label }
        if (fraction != null) {
            InfinityLinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = bar)
        } else {
            InfinityLinearProgressIndicator(modifier = bar)
        }
    }
    onboardingRestoreStatusText(status)?.let { StatusText(it, error = status.isRestoreBlocked) }
    SheetLead(stringResource(Res.string.onboarding_restore_progress_note))
    when {
        status is OnboardingRestoreStatus.Blocked && status.kind == OnboardingRestoreErrorKind.RESTART_FAILED -> {
            InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
                InfinityButton(
                    text = stringResource(Res.string.onboarding_restore_cancel_restore),
                    onClick = actions.onCancelRestore,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                )
                InfinityButton(
                    text = stringResource(Res.string.onboarding_restore_retry_restart),
                    onClick = actions.onRetryRestart,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                )
            }
        }
        status.isCancellable -> InfinityButton(
            text = stringResource(Res.string.common_btn_cancel),
            onClick = actions.onCancelOperation,
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Standard,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun onboardingBackupLayerName(layer: BackupLayer): String = stringResource(
    when (layer) {
        BackupLayer.CORE -> Res.string.backup_layer_core
        BackupLayer.KNOWLEDGE -> Res.string.backup_content_library
        BackupLayer.SESSIONS -> Res.string.backup_content_sessions
        BackupLayer.WORKSPACE_FILES -> Res.string.backup_layer_files
        BackupLayer.SECRETS -> Res.string.backup_content_keys
        BackupLayer.RECORDINGS -> Res.string.backup_layer_recordings
    },
)

@Composable
private fun onboardingRestoreStatusText(status: OnboardingRestoreStatus): String? = when (status) {
    OnboardingRestoreStatus.Idle, OnboardingRestoreStatus.Completed -> null
    OnboardingRestoreStatus.Initializing -> stringResource(Res.string.backup_status_initializing)
    OnboardingRestoreStatus.SavingConfig -> stringResource(Res.string.backup_status_saving_config)
    OnboardingRestoreStatus.ListingRemote -> stringResource(Res.string.backup_status_listing)
    is OnboardingRestoreStatus.RemoteListed -> stringResource(Res.string.backup_status_remote_listed, status.itemCount)
    OnboardingRestoreStatus.ConfigSaved -> stringResource(Res.string.backup_status_config_saved)
    is OnboardingRestoreStatus.Restoring -> status.detailMessage ?: stringResource(Res.string.backup_status_staging_restore)
    OnboardingRestoreStatus.CancellingRestore -> stringResource(Res.string.backup_status_cancelling)
    OnboardingRestoreStatus.Restarting -> stringResource(Res.string.backup_status_restarting)
    is OnboardingRestoreStatus.AwaitingLanSecurityCode ->
        status.detailMessage ?: stringResource(Res.string.sync_confirm_sender_waiting_desc)
    is OnboardingRestoreStatus.Blocked -> status.message ?: onboardingRestoreErrorText(status.kind)
    is OnboardingRestoreStatus.Error -> status.message ?: onboardingRestoreErrorText(status.kind)
}

@Composable
private fun onboardingRestoreErrorText(kind: OnboardingRestoreErrorKind): String = stringResource(
    when (kind) {
        OnboardingRestoreErrorKind.PASSWORD_REQUIRED -> Res.string.backup_error_password_required
        OnboardingRestoreErrorKind.PASSWORD_MISMATCH -> Res.string.backup_password_mismatch
        OnboardingRestoreErrorKind.CONFIGURATION_MISSING -> Res.string.backup_error_configuration_missing
        OnboardingRestoreErrorKind.CONNECTION_FAILED -> Res.string.backup_error_connection
        OnboardingRestoreErrorKind.REMOTE_LIST_FAILED -> Res.string.backup_error_remote_list
        OnboardingRestoreErrorKind.STALE_SELECTION -> Res.string.backup_error_stale_selection
        OnboardingRestoreErrorKind.RESTORE_FAILED -> Res.string.backup_error_restore
        OnboardingRestoreErrorKind.RESTART_FAILED -> Res.string.backup_error_restart
        OnboardingRestoreErrorKind.RESTORE_CLEANUP_FAILED -> Res.string.backup_error_cleanup
        OnboardingRestoreErrorKind.DOCUMENT_OPEN_FAILED -> Res.string.backup_error_document_open
        OnboardingRestoreErrorKind.CAPACITY_EXCEEDED -> Res.string.backup_error_reason_capacity
        OnboardingRestoreErrorKind.WORKSPACE_FILE_MISMATCH -> Res.string.backup_error_reason_workspace_mismatch
        OnboardingRestoreErrorKind.SKILL_CONTENT_UNSUPPORTED -> Res.string.backup_error_reason_skill_content
        OnboardingRestoreErrorKind.LAN_SYNC_FAILED -> Res.string.sync_failed_title
    },
)

@Composable
private fun StatusText(text: String, error: Boolean) {
    Text(
        text,
        style = OnboardingType.caption(),
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(OnboardingRestoreTags.STATUS)
            .semantics { liveRegion = if (error) LiveRegionMode.Assertive else LiveRegionMode.Polite },
    )
}

@Composable
private fun LayerChip(text: String, included: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (included) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (included) MaterialTheme.colorScheme.onPrimaryContainer else onboardingFaintText,
        border = if (included) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(text, style = OnboardingType.caption(), maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
    }
}

/** 面板与入口共用的选项行：图标块、主副文字，可选右侧箭头。 */
@Composable
private fun OnboardingSheetOption(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meta: List<String> = emptyList(),
    singleLineTitle: Boolean = false,
    enabled: Boolean = true,
    chevron: Boolean = false,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    border: BorderStroke? = null,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(OnboardingDimens.CardRadius),
        color = color,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = border,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.heightIn(min = OnboardingDimens.RowMinHeight).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OnboardingIconTile { icon() }
            Column(Modifier.weight(1f)) {
                if (singleLineTitle) {
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        Text(title, style = OnboardingType.rowTitle(), maxLines = 1, softWrap = false)
                    }
                } else {
                    Text(title, style = OnboardingType.rowTitle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, style = OnboardingType.rowSubtitle(), color = onboardingFaintText)
                }
                if (meta.isNotEmpty()) {
                    if (singleLineTitle) {
                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                            InfinityMetaLine(meta, style = OnboardingType.rowSubtitle(), color = onboardingFaintText, maxLines = 1)
                        }
                    } else {
                        InfinityMetaLine(meta, style = OnboardingType.rowSubtitle(), color = onboardingFaintText)
                    }
                }
            }
            if (chevron) {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun restoreTimeText(millis: Long): String =
    PlatformFormatters.formatDateTime(millis, rememberAppDisplayLocale())
