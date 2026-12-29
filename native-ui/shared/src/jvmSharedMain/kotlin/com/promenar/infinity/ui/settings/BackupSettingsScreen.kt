package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.backup.BackupFailureReason
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.remote.webdav.RemoteBackup
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.backup_config_webdav
import com.promenar.infinity.resources.backup_content_title
import com.promenar.infinity.resources.backup_error_cleanup
import com.promenar.infinity.resources.backup_error_configuration_missing
import com.promenar.infinity.resources.backup_error_connection
import com.promenar.infinity.resources.backup_error_document_create
import com.promenar.infinity.resources.backup_error_document_open
import com.promenar.infinity.resources.backup_error_export
import com.promenar.infinity.resources.backup_error_password_required
import com.promenar.infinity.resources.backup_error_reason_capacity
import com.promenar.infinity.resources.backup_error_reason_skill_content
import com.promenar.infinity.resources.backup_error_reason_workspace_mismatch
import com.promenar.infinity.resources.backup_error_remote_list
import com.promenar.infinity.resources.backup_error_restart
import com.promenar.infinity.resources.backup_error_restore
import com.promenar.infinity.resources.backup_error_stale_selection
import com.promenar.infinity.resources.backup_error_upload
import com.promenar.infinity.resources.backup_export_title
import com.promenar.infinity.resources.backup_exporting
import com.promenar.infinity.resources.backup_import_title
import com.promenar.infinity.resources.backup_importing
import com.promenar.infinity.resources.backup_password_confirm_hint
import com.promenar.infinity.resources.backup_password_confirm_label
import com.promenar.infinity.resources.backup_password_export_title
import com.promenar.infinity.resources.backup_password_hint
import com.promenar.infinity.resources.backup_password_label
import com.promenar.infinity.resources.backup_password_mismatch
import com.promenar.infinity.resources.backup_password_remote_restore_title
import com.promenar.infinity.resources.backup_password_restore_title
import com.promenar.infinity.resources.backup_password_upload_title
import com.promenar.infinity.resources.backup_remote_empty
import com.promenar.infinity.resources.backup_remote_refresh
import com.promenar.infinity.resources.backup_reset_webdav_security
import com.promenar.infinity.resources.backup_restore_cloud
import com.promenar.infinity.resources.backup_restore_password_optional
import com.promenar.infinity.resources.backup_save_config
import com.promenar.infinity.resources.backup_section_local
import com.promenar.infinity.resources.backup_section_webdav
import com.promenar.infinity.resources.backup_status_cancelling
import com.promenar.infinity.resources.backup_status_config_reset
import com.promenar.infinity.resources.backup_status_config_saved
import com.promenar.infinity.resources.backup_status_connection_success
import com.promenar.infinity.resources.backup_status_export_success
import com.promenar.infinity.resources.backup_status_initializing
import com.promenar.infinity.resources.backup_status_listing
import com.promenar.infinity.resources.backup_status_password_cleared
import com.promenar.infinity.resources.backup_status_remote_listed
import com.promenar.infinity.resources.backup_status_restarting
import com.promenar.infinity.resources.backup_status_saving_config
import com.promenar.infinity.resources.backup_status_staging_restore
import com.promenar.infinity.resources.backup_status_success_cleanup_warning
import com.promenar.infinity.resources.backup_status_testing
import com.promenar.infinity.resources.backup_status_upload_success
import com.promenar.infinity.resources.backup_status_uploading
import com.promenar.infinity.resources.backup_test_connection
import com.promenar.infinity.resources.backup_title
import com.promenar.infinity.resources.backup_upload_cloud
import com.promenar.infinity.resources.backup_webdav_config_title
import com.promenar.infinity.resources.backup_webdav_configured
import com.promenar.infinity.resources.backup_webdav_incomplete
import com.promenar.infinity.resources.backup_webdav_manual
import com.promenar.infinity.resources.backup_webdav_not_configured
import com.promenar.infinity.resources.backup_webdav_pass_label
import com.promenar.infinity.resources.backup_webdav_url_hint
import com.promenar.infinity.resources.backup_webdav_url_label
import com.promenar.infinity.resources.backup_webdav_user_hint
import com.promenar.infinity.resources.backup_webdav_user_label
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_btn_confirm
import com.promenar.infinity.resources.settings_batch1_backup_options
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.SecretField
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.UnavailableReasons
import com.promenar.infinity.ui.common.cleartextUrlHelp
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.rememberLastNonNull
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import org.jetbrains.compose.resources.stringResource

internal interface BackupDocumentSource {
    fun openInputStream(): InputStream?
}

internal interface BackupDocumentHandler {
    fun launchExport(suggestedName: String)
    fun launchImport()
}

@Composable
internal expect fun rememberPlatformBackupDocumentHandler(
    onExportTarget: (openStream: () -> OutputStream?) -> Unit,
    onExportCancelled: () -> Unit,
    onImportSource: (BackupDocumentSource) -> Unit,
): BackupDocumentHandler

/** 跨平台备份与 WebDAV 设置入口：Android 走 SAF 文档选择，Desktop 经 [com.promenar.infinity.platform.LocalPlatformUiActions] 读写 `.idbk`。 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun BackupSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: BackupViewModel,
) {
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.operation) {
        if (uiState.operation != BackupOperation.Idle) {
            listState.animateScrollToItem(0)
        }
    }
    // 进入页面后首次空闲时在后台估算各层大小；估算失败不自动重试，避免反复扫描。
    LaunchedEffect(uiState.canExecute) {
        if (uiState.canExecute && uiState.layerEstimates.isEmpty() && !uiState.estimating && !uiState.estimateFailed) viewModel.refreshEstimates()
    }
    val exportSummary = uiState.exportSummary
    if (exportSummary != null) {
        BackupExportResultSheet(exportSummary, viewModel::dismissExportSummary)
    }

    var showWebdavSheet by remember { mutableStateOf(false) }
    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var showUploadPasswordDialog by remember { mutableStateOf(false) }
    var showRestorePasswordDialog by remember { mutableStateOf(false) }
    var restoreRemote by remember { mutableStateOf(false) }
    var pendingRestoreSource by remember { mutableStateOf<BackupDocumentSource?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var passwordConfirmation by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }

    var tempWebdavUrl by remember(uiState.webdavUrl) { mutableStateOf(uiState.webdavUrl) }
    var tempWebdavUser by remember(uiState.webdavUser) { mutableStateOf(uiState.webdavUser) }
    var tempWebdavPass by remember { mutableStateOf("") }

    fun clearPasswords() {
        backupPassword = ""
        passwordConfirmation = ""
        restorePassword = ""
        tempWebdavPass = ""
    }
    DisposableEffect(Unit) { onDispose { clearPasswords() } }

    val documentHandler = rememberPlatformBackupDocumentHandler(
        onExportTarget = { openStream ->
            var output: OutputStream? = null
            var handedOff = false
            try {
                output = openStream()
                if (output == null) {
                    viewModel.reportDocumentError(BackupErrorCode.DOCUMENT_CREATE_FAILED)
                } else {
                    handedOff = true
                    viewModel.export(
                        output,
                        backupPassword.takeIf { uiState.encryptBackup || uiState.includeKeys }?.toCharArray(),
                        passwordConfirmation.takeIf { uiState.encryptBackup || uiState.includeKeys }?.toCharArray(),
                    )
                }
            } catch (_: SecurityException) {
                viewModel.reportDocumentError(BackupErrorCode.DOCUMENT_CREATE_FAILED)
            } catch (_: IOException) {
                viewModel.reportDocumentError(BackupErrorCode.DOCUMENT_CREATE_FAILED)
            } finally {
                if (!handedOff) runCatching { output?.close() }
                clearPasswords()
            }
        },
        onExportCancelled = { clearPasswords() },
        onImportSource = { source ->
            pendingRestoreSource = source
            restoreRemote = false
            showRestorePasswordDialog = true
        },
    )

    val suggestedBackupName: () -> String = {
        val extension = if (isDesktop) "idbk" else "iwb"
        "infinity_backup_${System.currentTimeMillis()}.$extension"
    }
    val onExportClick = {
        if (uiState.encryptBackup || uiState.includeKeys) showExportPasswordDialog = true
        else documentHandler.launchExport(suggestedBackupName())
    }
    val onImportClick = { documentHandler.launchImport() }

    BackupSettingsScreenContent(
        uiState = uiState,
        listState = listState,
        onNavigateBack = onNavigateBack,
        actions = BackupScreenActions(
            onCancelOperation = viewModel::cancelOperation,
            onIncludeKeysChange = viewModel::setIncludeKeys,
            onEncryptBackupChange = viewModel::setEncryptBackup,
            onLayerChange = { layer, selected -> viewModel.setLayerSelected(layer, selected) },
            onExport = onExportClick,
            onImport = onImportClick,
            onWebDavEnabledChange = viewModel::setWebdavEnabled,
            onUpload = {
                if (uiState.encryptBackup || uiState.includeKeys) showUploadPasswordDialog = true
                else viewModel.upload(null, null)
            },
            onRefreshRemote = viewModel::listRemote,
            onSelectRemote = viewModel::selectRemote,
            onRestoreRemote = { restoreRemote = true; showRestorePasswordDialog = true },
            onConfigureWebDav = { showWebdavSheet = true },
        ),
    )

    if (showWebdavSheet) {
        InfinityModalSheet(
            onDismissRequest = {
                tempWebdavPass = ""
                showWebdavSheet = false
            },
            height = InfinitySheetHeight.Large,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .safeDrawingPadding()
                    .padding(24.dp)
                    .padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(Res.string.backup_webdav_config_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                val urlHint = cleartextUrlHelp(tempWebdavUrl)
                InfinityTextField(
                    textStyle = LocalTextStyle.current.forInput(),
                    value = tempWebdavUrl,
                    onValueChange = { tempWebdavUrl = it },
                    label = { Text(stringResource(Res.string.backup_webdav_url_label)) },
                    placeholder = { Text(stringResource(Res.string.backup_webdav_url_hint)) },
                    supportingText = if (urlHint != null) ({ Text(urlHint) }) else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                InfinityTextField(
                    textStyle = LocalTextStyle.current.forInput(),
                    value = tempWebdavUser,
                    onValueChange = { tempWebdavUser = it },
                    label = { Text(stringResource(Res.string.backup_webdav_user_label)) },
                    placeholder = { Text(stringResource(Res.string.backup_webdav_user_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(Res.string.backup_webdav_pass_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecretField(
                    value = tempWebdavPass,
                    onValueChange = { tempWebdavPass = it },
                    hasStoredSecret = uiState.hasWebDavPassword,
                    onRevealRequest = viewModel::revealWebDavPassword,
                    onClear = {
                        tempWebdavPass = ""
                        viewModel.deleteWebDavPassword()
                    },
                )

                InfinityPillRow(Modifier.fillMaxWidth()) {
                    InfinityPillButton(
                        text = stringResource(Res.string.backup_test_connection),
                        onClick = {
                            val accepted = viewModel.saveAndTestWebDavConfig(
                                tempWebdavUrl,
                                tempWebdavUser,
                                tempWebdavPass.takeIf { it.isNotEmpty() }?.toCharArray(),
                            )
                            if (accepted) tempWebdavPass = ""
                        },
                        enabled = uiState.canExecute,
                        icon = Icons.Rounded.Link,
                    )
                    InfinityPillButton(
                        text = stringResource(Res.string.backup_save_config),
                        onClick = {
                            val accepted = viewModel.saveWebDavConfig(
                                tempWebdavUrl,
                                tempWebdavUser,
                                tempWebdavPass.takeIf { it.isNotEmpty() }?.toCharArray(),
                            )
                            if (accepted) tempWebdavPass = ""
                        },
                        enabled = uiState.canExecute,
                        icon = Icons.Rounded.CloudSync,
                        tone = InfinityPillTone.PRIMARY,
                    )
                }

                val webDavOpText = backupOperationText(uiState.operation)
                val lastWebDavOpText = rememberLastNonNull(webDavOpText)
                AnimatedVisibility(
                    visible = webDavOpText != null,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (lastWebDavOpText != null) {
                        Text(
                            text = lastWebDavOpText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (uiState.operation is BackupOperation.Blocked ||
                                uiState.operation is BackupOperation.Error
                            ) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val blockedCode = (uiState.operation as? BackupOperation.Blocked)?.code
                AnimatedVisibility(
                    visible = blockedCode == BackupErrorCode.CONNECTION_FAILED ||
                        blockedCode == BackupErrorCode.CONFIGURATION_MISSING,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    InfinitySettingsItem(
                        icon = Icons.Rounded.DeleteForever,
                        title = stringResource(Res.string.backup_reset_webdav_security),
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = { tempWebdavPass = ""; viewModel.resetWebDavAuth() },
                    )
                }
            }
        }
    }

    if (showExportPasswordDialog) {
        BackupPasswordDialog(
            title = stringResource(Res.string.backup_password_export_title),
            password = backupPassword,
            passwordConfirmation = passwordConfirmation,
            requireConfirmation = true,
            onPasswordChange = { backupPassword = it },
            onConfirmationChange = { passwordConfirmation = it },
            onDismiss = { showExportPasswordDialog = false; clearPasswords() },
            onConfirm = {
                showExportPasswordDialog = false
                documentHandler.launchExport(suggestedBackupName())
            },
        )
    }
    if (showUploadPasswordDialog) {
        BackupPasswordDialog(
            title = stringResource(Res.string.backup_password_upload_title),
            password = backupPassword,
            passwordConfirmation = passwordConfirmation,
            requireConfirmation = true,
            onPasswordChange = { backupPassword = it },
            onConfirmationChange = { passwordConfirmation = it },
            onDismiss = { showUploadPasswordDialog = false; clearPasswords() },
            onConfirm = {
                showUploadPasswordDialog = false
                viewModel.upload(backupPassword.toCharArray(), passwordConfirmation.toCharArray())
                clearPasswords()
            },
        )
    }
    if (showRestorePasswordDialog) {
        BackupPasswordDialog(
            title = stringResource(if (restoreRemote) Res.string.backup_password_remote_restore_title else Res.string.backup_password_restore_title),
            password = restorePassword,
            passwordConfirmation = "",
            requireConfirmation = false,
            onPasswordChange = { restorePassword = it },
            onConfirmationChange = {},
            onDismiss = {
                showRestorePasswordDialog = false
                pendingRestoreSource = null
                clearPasswords()
            },
            onConfirm = {
                showRestorePasswordDialog = false
                if (restoreRemote) {
                    viewModel.restoreSelectedRemote(restorePassword.takeIf(String::isNotEmpty)?.toCharArray())
                } else {
                    val source = pendingRestoreSource
                    if (source != null) {
                        var input: InputStream? = null
                        var handedOff = false
                        try {
                            input = source.openInputStream()
                            if (input == null) {
                                viewModel.reportDocumentError(BackupErrorCode.DOCUMENT_OPEN_FAILED)
                            } else {
                                handedOff = true
                                viewModel.restoreLocal(input, restorePassword.takeIf(String::isNotEmpty)?.toCharArray())
                            }
                        } catch (_: SecurityException) {
                            viewModel.reportDocumentError(BackupErrorCode.DOCUMENT_OPEN_FAILED)
                        } catch (_: IOException) {
                            viewModel.reportDocumentError(BackupErrorCode.DOCUMENT_OPEN_FAILED)
                        } finally {
                            if (!handedOff) runCatching { input?.close() }
                        }
                    }
                }
                pendingRestoreSource = null
                clearPasswords()
            },
        )
    }
}

internal data class BackupScreenActions(
    val onCancelOperation: () -> Unit = {},
    val onIncludeKeysChange: (Boolean) -> Unit = {},
    val onEncryptBackupChange: (Boolean) -> Unit = {},
    val onLayerChange: (BackupLayer, Boolean) -> Unit = { _, _ -> },
    val onExport: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onWebDavEnabledChange: (Boolean) -> Unit = {},
    val onUpload: () -> Unit = {},
    val onRefreshRemote: () -> Unit = {},
    val onSelectRemote: (RemoteBackup) -> Unit = {},
    val onRestoreRemote: () -> Unit = {},
    val onConfigureWebDav: () -> Unit = {},
)

@Composable
internal fun BackupSettingsScreenContent(
    uiState: BackupUiState,
    actions: BackupScreenActions = BackupScreenActions(),
    onNavigateBack: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
) {
    var contentExpanded by remember { mutableStateOf(true) }
    InfinitySettingsPageLayout(title = stringResource(Res.string.backup_title), onBack = onNavigateBack) { paddingValues ->
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth(), contentPadding = paddingValues) {
            item(key = "operation_status") {
                val operationText = backupOperationText(uiState.operation)
                val lastOperationText = rememberLastNonNull(operationText)
                AnimatedVisibility(
                    visible = operationText != null,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (lastOperationText != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(InfinityMotion.contentSizeSpec())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = lastOperationText,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(UiTags.BACKUP_OPERATION_STATUS),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.operation is BackupOperation.Error || uiState.operation is BackupOperation.Blocked)
                                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            AnimatedVisibility(
                                visible = uiState.operation.isCancellable,
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                InfinityPillButton(
                                    text = stringResource(Res.string.common_btn_cancel),
                                    onClick = actions.onCancelOperation,
                                    compact = true,
                                )
                            }
                        }
                    }
                }
            }
            item {
                InfinitySettingsSection(
                    ordinal = 1,
                    title = stringResource(Res.string.settings_batch1_backup_options),
                    footer = backupLayersFooter(uiState),
                ) {
                    InfinitySettingsItem(
                        title = stringResource(Res.string.backup_content_title),
                        subtitle = backupLayerSummary(uiState),
                        onClick = { contentExpanded = !contentExpanded },
                        trailingContent = {
                            Icon(if (contentExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                        },
                    )
                    AnimatedVisibility(
                        visible = contentExpanded,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec())) {
                            BackupLayerToggles(
                                state = uiState,
                                onLayerChange = actions.onLayerChange,
                                onIncludeKeysChange = actions.onIncludeKeysChange,
                                onEncryptBackupChange = actions.onEncryptBackupChange,
                            )
                        }
                    }
                }
            }
            item {
                InfinitySettingsSection(
                    ordinal = 2,
                    title = stringResource(Res.string.backup_section_local),
                ) {
                    ExportButton(
                        icon = Icons.Rounded.Download,
                        title = stringResource(Res.string.backup_export_title),
                        subtitle = if (uiState.isExporting) stringResource(Res.string.backup_exporting) else null,
                        modifier = Modifier.fillMaxWidth().testTag(UiTags.BACKUP_EXPORT),
                        enabled = uiState.canExecute,
                        onClick = actions.onExport,
                    )
                    ExportButton(
                        icon = Icons.Rounded.Upload,
                        title = stringResource(Res.string.backup_import_title),
                        subtitle = if (uiState.isImporting) stringResource(Res.string.backup_importing) else null,
                        modifier = Modifier.fillMaxWidth().testTag(UiTags.BACKUP_IMPORT),
                        enabled = uiState.canExecute,
                        onClick = actions.onImport,
                    )
                }
            }
            item {
                val webDavOffRes = UnavailableReasons.webDavActionsResource(uiState.webdavEnabled)
                val webDavOffReason = if (webDavOffRes != null) stringResource(webDavOffRes) else null
                InfinitySettingsSection(
                    ordinal = 3,
                    title = stringResource(Res.string.backup_section_webdav),
                    footer = webDavOffReason,
                ) {
                    SettingsToggle(
                        icon = Icons.Rounded.CloudSync,
                        title = stringResource(Res.string.backup_webdav_manual),
                        description = stringResource(
                            when (uiState.webDavReadiness) {
                                WebDavReadiness.Disabled -> Res.string.backup_webdav_not_configured
                                WebDavReadiness.Incomplete -> Res.string.backup_webdav_incomplete
                                WebDavReadiness.Ready -> Res.string.backup_webdav_configured
                            },
                        ),
                        checked = uiState.webdavEnabled,
                        onCheckedChange = actions.onWebDavEnabledChange,
                    )
                    val webDavReady = uiState.webdavEnabled && uiState.canExecute && uiState.webDavReadiness == WebDavReadiness.Ready
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Upload,
                        title = stringResource(Res.string.backup_upload_cloud),
                        onClick = actions.onUpload,
                        enabled = webDavReady,
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Refresh,
                        title = stringResource(Res.string.backup_remote_refresh),
                        onClick = actions.onRefreshRemote,
                        enabled = webDavReady,
                    )
                    AnimatedVisibility(
                        visible = uiState.webdavEnabled,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        val remotePhase = when {
                            uiState.operation is BackupOperation.ListingRemote -> 0
                            uiState.remoteBackups.isEmpty() -> 1
                            else -> 2
                        }
                        AnimatedContent(
                            targetState = remotePhase,
                            transitionSpec = { InfinityMotion.fadeThrough() },
                            label = "backup_webdav_remotes",
                        ) { phase ->
                            Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec())) {
                                when (phase) {
                                    0 -> Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                        InfinityCircularProgressIndicator(modifier = Modifier.size(20.dp))
                                    }
                                    1 -> InfinitySettingsItem(
                                        icon = Icons.Rounded.CloudOff,
                                        title = stringResource(Res.string.backup_remote_empty),
                                        onClick = actions.onRefreshRemote,
                                        enabled = uiState.canExecute && uiState.webDavReadiness == WebDavReadiness.Ready,
                                    )
                                    else -> uiState.remoteBackups.forEach { remote ->
                                        val selected = uiState.selectedRemote == remote
                                        val remoteMeta = buildList {
                                            if (remote.sizeBytes >= 0) add(formatBackupBytes(remote.sizeBytes))
                                            if (remote.lastModifiedEpochMillis > 0) add(formatRemoteBackupTime(remote.lastModifiedEpochMillis))
                                        }.takeIf { it.isNotEmpty() }
                                        InfinitySettingsItem(
                                            icon = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.CloudSync,
                                            title = remote.fileName,
                                            subtitleSegments = remoteMeta,
                                            onClick = { actions.onSelectRemote(remote) },
                                            enabled = uiState.canExecute,
                                            modifier = Modifier.semantics { this.selected = selected },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val restoreReason = UnavailableReasons.webDavActionsResource(uiState.webdavEnabled)
                        ?: UnavailableReasons.cloudRestoreResource(uiState.selectedRemote != null)
                    val restoreSubtitleRes = if (uiState.webdavEnabled) {
                        UnavailableReasons.cloudRestoreResource(uiState.selectedRemote != null)
                    } else {
                        null
                    }
                    val restoreSubtitle = if (restoreSubtitleRes != null) stringResource(restoreSubtitleRes) else null
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Restore,
                        title = stringResource(Res.string.backup_restore_cloud),
                        subtitle = restoreSubtitle,
                        enabled = restoreReason == null && uiState.canExecute,
                        onClick = actions.onRestoreRemote,
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Link,
                        title = stringResource(Res.string.backup_config_webdav),
                        enabled = uiState.canExecute,
                        onClick = actions.onConfigureWebDav,
                        showChevron = true,
                    )
                }
            }
        }
    }
}

/** 设置页与引导恢复面板共用的操作状态与错误文案。 */
@Composable
internal fun backupOperationText(operation: BackupOperation): String? = when (operation) {
    BackupOperation.Idle -> null
    BackupOperation.Initializing -> stringResource(Res.string.backup_status_initializing)
    BackupOperation.SavingConfig -> stringResource(Res.string.backup_status_saving_config)
    BackupOperation.Testing -> stringResource(Res.string.backup_status_testing)
    BackupOperation.ListingRemote -> stringResource(Res.string.backup_status_listing)
    BackupOperation.Exporting -> stringResource(Res.string.backup_exporting)
    BackupOperation.Uploading -> stringResource(Res.string.backup_status_uploading)
    BackupOperation.StagingRestore -> stringResource(Res.string.backup_status_staging_restore)
    BackupOperation.CancellingRestore -> stringResource(Res.string.backup_status_cancelling)
    BackupOperation.Restarting -> stringResource(Res.string.backup_status_restarting)
    is BackupOperation.Success -> if (operation.cleanupWarning) {
        stringResource(Res.string.backup_status_success_cleanup_warning)
    } else when (operation.code) {
        BackupSuccessCode.REMOTE_LISTED -> stringResource(Res.string.backup_status_remote_listed, operation.itemCount)
        BackupSuccessCode.CONFIG_SAVED -> stringResource(Res.string.backup_status_config_saved)
        BackupSuccessCode.PASSWORD_CLEARED -> stringResource(Res.string.backup_status_password_cleared)
        BackupSuccessCode.CONFIG_RESET -> stringResource(Res.string.backup_status_config_reset)
        BackupSuccessCode.CONNECTION_TESTED -> stringResource(Res.string.backup_status_connection_success)
        BackupSuccessCode.EXPORTED -> stringResource(Res.string.backup_status_export_success)
        BackupSuccessCode.UPLOADED -> stringResource(Res.string.backup_status_upload_success)
    }
    is BackupOperation.Blocked -> backupErrorText(operation.code)
    is BackupOperation.Error -> {
        val reason = operation.reason
        if (reason != null) backupFailureReasonText(reason) else backupErrorText(operation.code)
    }
}

@Composable
private fun backupFailureReasonText(reason: BackupFailureReason): String = stringResource(
    when (reason) {
        BackupFailureReason.CAPACITY_EXCEEDED -> Res.string.backup_error_reason_capacity
        BackupFailureReason.WORKSPACE_FILE_MISMATCH -> Res.string.backup_error_reason_workspace_mismatch
        BackupFailureReason.SKILL_CONTENT_UNSUPPORTED -> Res.string.backup_error_reason_skill_content
    },
)

@Composable
private fun backupErrorText(code: BackupErrorCode): String = stringResource(
    when (code) {
        BackupErrorCode.PASSWORD_REQUIRED -> Res.string.backup_error_password_required
        BackupErrorCode.PASSWORD_MISMATCH -> Res.string.backup_password_mismatch
        BackupErrorCode.CONFIGURATION_MISSING -> Res.string.backup_error_configuration_missing
        BackupErrorCode.CONNECTION_FAILED -> Res.string.backup_error_connection
        BackupErrorCode.REMOTE_LIST_FAILED -> Res.string.backup_error_remote_list
        BackupErrorCode.STALE_SELECTION -> Res.string.backup_error_stale_selection
        BackupErrorCode.EXPORT_FAILED -> Res.string.backup_error_export
        BackupErrorCode.UPLOAD_FAILED -> Res.string.backup_error_upload
        BackupErrorCode.RESTORE_FAILED -> Res.string.backup_error_restore
        BackupErrorCode.RESTART_FAILED -> Res.string.backup_error_restart
        BackupErrorCode.RESTORE_CLEANUP_FAILED -> Res.string.backup_error_cleanup
        BackupErrorCode.DOCUMENT_CREATE_FAILED -> Res.string.backup_error_document_create
        BackupErrorCode.DOCUMENT_OPEN_FAILED -> Res.string.backup_error_document_open
    },
)

@Composable
internal fun BackupPasswordDialog(
    title: String,
    password: String,
    passwordConfirmation: String,
    requireConfirmation: Boolean,
    onPasswordChange: (String) -> Unit,
    onConfirmationChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val mismatch = requireConfirmation && passwordConfirmation.isNotEmpty() && password != passwordConfirmation
    val valid = !requireConfirmation || (password.isNotEmpty() && password == passwordConfirmation)
    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = "",
        confirmText = stringResource(Res.string.common_btn_confirm),
        cancelText = stringResource(Res.string.common_btn_cancel),
        onConfirm = onConfirm,
        onCancel = onDismiss,
        confirmEnabled = valid,
        confirmButtonModifier = Modifier.height(48.dp),
        cancelButtonModifier = Modifier.height(48.dp),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.backup_password_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SecretField(
                    value = password,
                    onValueChange = onPasswordChange,
                    hasStoredSecret = false,
                    onRevealRequest = { null },
                    onClear = { onPasswordChange("") },
                    placeholder = stringResource(Res.string.backup_password_hint),
                )
                if (requireConfirmation) {
                    Text(stringResource(Res.string.backup_password_confirm_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SecretField(
                        value = passwordConfirmation,
                        onValueChange = onConfirmationChange,
                        hasStoredSecret = false,
                        onRevealRequest = { null },
                        onClear = { onConfirmationChange("") },
                        placeholder = stringResource(Res.string.backup_password_confirm_hint),
                    )
                    if (mismatch) Text(stringResource(Res.string.backup_password_mismatch), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(stringResource(Res.string.backup_restore_password_optional), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
    )
}

internal fun shouldStackBackupActions(fontScale: Float): Boolean = fontScale >= 1.5f

@Composable
private fun formatRemoteBackupTime(millis: Long): String =
    PlatformFormatters.formatDateTime(millis, locale = rememberAppDisplayLocale())

@Composable
private fun ExportButton(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    InfinitySettingsItem(
        title = title,
        subtitle = subtitle,
        icon = icon,
        modifier = modifier,
        enabled = enabled,
        onClick = onClick,
        showChevron = true,
    )
}
