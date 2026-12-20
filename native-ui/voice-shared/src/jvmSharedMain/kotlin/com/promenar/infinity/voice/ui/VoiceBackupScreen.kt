@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.voice.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.backup.voice.VoiceBackupError
import com.promenar.infinity.data.backup.voice.VoiceBackupException
import com.promenar.infinity.data.backup.voice.VoiceBackupOrigin
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SecretKeyboardOptions
import com.promenar.infinity.ui.common.SecretTextInput
import com.promenar.infinity.ui.common.excludeFromAutofill
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.voice.backup.VoiceBackupPreview
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_backup_badge_encrypted
import com.promenar.infinity.voice.resources.voice_backup_confirm_password_label
import com.promenar.infinity.voice.resources.voice_backup_confirm_password_placeholder
import com.promenar.infinity.voice.resources.voice_backup_export_cancelled_notice
import com.promenar.infinity.voice.resources.voice_backup_export_confirm_btn
import com.promenar.infinity.voice.resources.voice_backup_export_dialog_message
import com.promenar.infinity.voice.resources.voice_backup_export_dialog_title
import com.promenar.infinity.voice.resources.voice_backup_export_failed_notice
import com.promenar.infinity.voice.resources.voice_backup_export_subtitle
import com.promenar.infinity.voice.resources.voice_backup_export_success_notice
import com.promenar.infinity.voice.resources.voice_backup_export_title
import com.promenar.infinity.voice.resources.voice_backup_exporting_status
import com.promenar.infinity.voice.resources.voice_backup_import_confirm_btn
import com.promenar.infinity.voice.resources.voice_backup_import_subtitle
import com.promenar.infinity.voice.resources.voice_backup_import_title
import com.promenar.infinity.voice.resources.voice_backup_last_export_title
import com.promenar.infinity.voice.resources.voice_backup_password_error_empty
import com.promenar.infinity.voice.resources.voice_backup_password_error_mismatch
import com.promenar.infinity.voice.resources.voice_backup_password_error_short
import com.promenar.infinity.voice.resources.voice_backup_password_hide_cd
import com.promenar.infinity.voice.resources.voice_backup_password_label
import com.promenar.infinity.voice.resources.voice_backup_password_placeholder
import com.promenar.infinity.voice.resources.voice_backup_password_show_cd
import com.promenar.infinity.voice.resources.voice_backup_preview_count_items
import com.promenar.infinity.voice.resources.voice_backup_preview_count_people
import com.promenar.infinity.voice.resources.voice_backup_preview_hotwords_label
import com.promenar.infinity.voice.resources.voice_backup_preview_ivb_message
import com.promenar.infinity.voice.resources.voice_backup_preview_ivb_title
import com.promenar.infinity.voice.resources.voice_backup_preview_iwb_message
import com.promenar.infinity.voice.resources.voice_backup_preview_iwb_title
import com.promenar.infinity.voice.resources.voice_backup_preview_recordings_label
import com.promenar.infinity.voice.resources.voice_backup_preview_recordings_new
import com.promenar.infinity.voice.resources.voice_backup_preview_recordings_skip
import com.promenar.infinity.voice.resources.voice_backup_preview_recordings_total
import com.promenar.infinity.voice.resources.voice_backup_preview_recordings_update
import com.promenar.infinity.voice.resources.voice_backup_preview_voiceprints_label
import com.promenar.infinity.voice.resources.voice_backup_restore_confirm_btn
import com.promenar.infinity.voice.resources.voice_backup_restore_failed_notice
import com.promenar.infinity.voice.resources.voice_backup_restore_success_notice
import com.promenar.infinity.voice.resources.voice_backup_restoring_status
import com.promenar.infinity.voice.resources.voice_backup_section_title
import com.promenar.infinity.voice.resources.voice_backup_unlock_confirm_btn
import com.promenar.infinity.voice.resources.voice_backup_unlock_dialog_message
import com.promenar.infinity.voice.resources.voice_backup_unlock_dialog_title
import com.promenar.infinity.voice.resources.voice_backup_unlocking_status
import com.promenar.infinity.voice.resources.voice_backup_unsupported_file_notice
import com.promenar.infinity.voice.resources.voice_backup_wrong_password_notice
import com.promenar.infinity.voice.resources.voice_common_cancel
import com.promenar.infinity.voice.resources.voice_settings_local_backup_title
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val BACKUP_UI_PREFS_NAMESPACE = "voice_backup_ui"
private const val KEY_LAST_EXPORT_EPOCH_MS = "last_export_epoch_ms"
private const val KEY_LAST_EXPORT_BYTES = "last_export_bytes"

private data class VoiceLastBackupRecord(
    val epochMs: Long,
    val sizeBytes: Long,
)

private data class PendingArchiveImport(
    val file: File,
    val displayName: String,
    val kind: VoiceBackupArchiveKind,
)

private class WipeablePasswordHolder(private var chars: CharArray?) {
    fun copyChars(): CharArray? = chars?.copyOf()

    fun wipe() {
        chars?.fill('\u0000')
        chars = null
    }
}

/**
 * 本地加密备份与跨应用迁移正式页（纯本地 `.ivb` 备份与 `.iwb` 单向迁移，零局域网同步 UI）：
 * - 导出加密备份（`.ivb`）：强口令加密，明确涵盖录音、热词与声纹库，导出后通过系统保存对话框落盘；
 * - 恢复备份或导入 Infinity Deck 数据（`.ivb` / `.iwb`）：自动按扩展名路由，支持无密直读或口令解锁，
 *   以 `tnum` 预览录音条数、热词数与声纹人数后安全合并并刷新主列表。
 */
@Composable
internal fun VoiceBackupScreen(
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val noticeController = LocalInfinityNoticeController.current
    val backupPrefs = remember(runtime.preferences) {
        runtime.preferences.open(BACKUP_UI_PREFS_NAMESPACE)
    }

    var lastBackup by remember(backupPrefs) {
        mutableStateOf(readLastBackupRecord(backupPrefs))
    }

    // 导出加密备份弹窗状态
    var showExportDialog by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var exportConfirmPassword by remember { mutableStateOf("") }
    var exportPasswordVisible by remember { mutableStateOf(false) }
    var exportErrorMessage by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }

    // 恢复 / 导入状态机
    var pendingImport by remember { mutableStateOf<PendingArchiveImport?>(null) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var unlockPassword by remember { mutableStateOf("") }
    var unlockPasswordVisible by remember { mutableStateOf(false) }
    var unlockErrorMessage by remember { mutableStateOf<String?>(null) }
    var verifyingArchive by remember { mutableStateOf(false) }
    var activePreview by remember { mutableStateOf<VoiceBackupPreview?>(null) }
    var verifiedPasswordHolder by remember { mutableStateOf<WipeablePasswordHolder?>(null) }
    var restoring by remember { mutableStateOf(false) }

    fun clearImportFlow(cleanupFile: Boolean = true) {
        val currentImport = pendingImport
        verifiedPasswordHolder?.wipe()
        verifiedPasswordHolder = null
        activePreview = null
        showUnlockDialog = false
        unlockPassword = ""
        unlockPasswordVisible = false
        unlockErrorMessage = null
        verifyingArchive = false
        restoring = false
        pendingImport = null
        if (cleanupFile && currentImport != null) {
            cleanupTempFileIfInsideCache(
                file = currentImport.file,
                cacheRoot = runtime.paths.cacheDir,
            )
        }
    }

    fun closeExportDialog() {
        showExportDialog = false
        exportPassword = ""
        exportConfirmPassword = ""
        exportPasswordVisible = false
        exportErrorMessage = null
        exporting = false
    }

    DisposableEffect(Unit) {
        onDispose {
            verifiedPasswordHolder?.wipe()
            pendingImport?.let { current ->
                cleanupTempFileIfInsideCache(current.file, runtime.paths.cacheDir)
            }
        }
    }

    BackHandler(enabled = true, onBack = onBack)

    fun runPreviewAttempt(
        target: PendingArchiveImport,
        passwordChars: CharArray?,
        fromUnlockDialog: Boolean,
    ) {
        verifyingArchive = true
        unlockErrorMessage = null
        scope.launch {
            val workingChars = passwordChars?.copyOf()
            try {
                val preview = withContext(Dispatchers.IO) {
                    when (target.kind) {
                        VoiceBackupArchiveKind.VOICE_IVB ->
                            runtime.backupManager.previewIvbFile(target.file, workingChars)
                        VoiceBackupArchiveKind.DECK_IWB ->
                            runtime.backupManager.previewDeckIwbFile(target.file, workingChars)
                    }
                }
                verifiedPasswordHolder?.wipe()
                verifiedPasswordHolder = WipeablePasswordHolder(workingChars?.copyOf())
                showUnlockDialog = false
                unlockPassword = ""
                unlockPasswordVisible = false
                unlockErrorMessage = null
                activePreview = preview
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (backupError: VoiceBackupException) {
                when (backupError.error) {
                    VoiceBackupError.PASSWORD_REQUIRED -> {
                        showUnlockDialog = true
                        unlockErrorMessage = if (fromUnlockDialog) {
                            getString(Res.string.voice_backup_password_error_empty)
                        } else {
                            null
                        }
                    }
                    VoiceBackupError.WRONG_PASSWORD_OR_TAMPERED -> {
                        if (fromUnlockDialog) {
                            showUnlockDialog = true
                            unlockErrorMessage = getString(Res.string.voice_backup_wrong_password_notice)
                        } else {
                            noticeController?.show(
                                severity = InfinityNoticeSeverity.ERROR,
                                message = backupError.message?.takeIf(String::isNotBlank)
                                    ?: getString(Res.string.voice_backup_wrong_password_notice),
                            )
                            clearImportFlow(cleanupFile = true)
                        }
                    }
                    else -> {
                        noticeController?.show(
                            severity = InfinityNoticeSeverity.ERROR,
                            message = backupError.message?.takeIf(String::isNotBlank)
                                ?: getString(Res.string.voice_backup_restore_failed_notice),
                        )
                        clearImportFlow(cleanupFile = true)
                    }
                }
            } catch (_: Throwable) {
                noticeController?.show(
                    severity = InfinityNoticeSeverity.ERROR,
                    message = getString(Res.string.voice_backup_restore_failed_notice),
                )
                clearImportFlow(cleanupFile = true)
            } finally {
                workingChars?.fill('\u0000')
                passwordChars?.fill('\u0000')
                verifyingArchive = false
            }
        }
    }

    fun startPickBackupArchive() {
        if (exporting || verifyingArchive || restoring) return
        platformHost.onPickBackupArchiveFile { pickedFile, displayName ->
            val resolvedName = sanitizeVoiceLeafFileName(
                displayName?.takeIf(String::isNotBlank) ?: pickedFile.name,
            )
            val kind = resolveVoiceBackupArchiveKind(resolvedName)
                ?: resolveVoiceBackupArchiveKind(pickedFile.name)
            if (kind == null) {
                cleanupTempFileIfInsideCache(pickedFile, runtime.paths.cacheDir)
                scope.launch {
                    noticeController?.show(
                        severity = InfinityNoticeSeverity.ERROR,
                        message = getString(Res.string.voice_backup_unsupported_file_notice),
                    )
                }
                return@onPickBackupArchiveFile
            }
            clearImportFlow(cleanupFile = true)
            val target = PendingArchiveImport(
                file = pickedFile,
                displayName = resolvedName.ifEmpty { pickedFile.name },
                kind = kind,
            )
            pendingImport = target
            runPreviewAttempt(
                target = target,
                passwordChars = null,
                fromUnlockDialog = false,
            )
        }
    }

    fun performExportWithPassword() {
        if (exporting) return
        val validationError = validateExportBackupPassword(exportPassword, exportConfirmPassword)
        if (validationError != null) {
            scope.launch {
                exportErrorMessage = when (validationError) {
                    VoiceBackupPasswordError.EMPTY -> getString(Res.string.voice_backup_password_error_empty)
                    VoiceBackupPasswordError.TOO_SHORT -> getString(Res.string.voice_backup_password_error_short)
                    VoiceBackupPasswordError.MISMATCH -> getString(Res.string.voice_backup_password_error_mismatch)
                }
            }
            return
        }

        val passwordChars = exportPassword.toCharArray()
        exportErrorMessage = null
        exporting = true
        scope.launch {
            val exportDir = File(runtime.paths.cacheDir, "voice-backup-export").apply { mkdirs() }
            val stagedFile = File(exportDir, "export-${UUID.randomUUID()}.ivb")
            var handedOffToHost = false
            try {
                val result = withContext(Dispatchers.IO) {
                    runtime.backupManager.exportIvbToFile(
                        targetFile = stagedFile,
                        password = passwordChars,
                    )
                }
                val nowMs = System.currentTimeMillis()
                val suggestedName = buildSuggestedVoiceBackupFileName(nowMs)
                val exportedBytes = stagedFile.length().takeIf { it > 0L } ?: result.totalBytes
                closeExportDialog()
                handedOffToHost = true
                platformHost.onSaveBackupArchive(stagedFile, suggestedName) { saved ->
                    runCatching { stagedFile.delete() }
                    scope.launch {
                        if (saved) {
                            saveLastBackupRecord(backupPrefs, epochMs = nowMs, sizeBytes = exportedBytes)
                            lastBackup = VoiceLastBackupRecord(epochMs = nowMs, sizeBytes = exportedBytes)
                            noticeController?.show(
                                severity = InfinityNoticeSeverity.SUCCESS,
                                message = getString(Res.string.voice_backup_export_success_notice),
                            )
                        } else {
                            noticeController?.show(
                                severity = InfinityNoticeSeverity.INFO,
                                message = getString(Res.string.voice_backup_export_cancelled_notice),
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: VoiceBackupException) {
                val message = error.message?.takeIf(String::isNotBlank)
                    ?: getString(Res.string.voice_backup_export_failed_notice)
                exportErrorMessage = message
                noticeController?.show(severity = InfinityNoticeSeverity.ERROR, message = message)
            } catch (_: Throwable) {
                val message = getString(Res.string.voice_backup_export_failed_notice)
                exportErrorMessage = message
                noticeController?.show(severity = InfinityNoticeSeverity.ERROR, message = message)
            } finally {
                passwordChars.fill('\u0000')
                if (!handedOffToHost) {
                    runCatching { stagedFile.delete() }
                    exporting = false
                }
            }
        }
    }

    fun confirmMergeImport() {
        val target = pendingImport ?: return
        if (restoring) return
        restoring = true
        scope.launch {
            val passwordChars = verifiedPasswordHolder?.copyChars()
            try {
                val report = withContext(Dispatchers.IO) {
                    when (target.kind) {
                        VoiceBackupArchiveKind.VOICE_IVB ->
                            runtime.backupManager.restoreIvbFile(target.file, passwordChars)
                        VoiceBackupArchiveKind.DECK_IWB ->
                            runtime.backupManager.importDeckIwbFile(target.file, passwordChars)
                    }
                }
                runtime.controller.reloadFromDisk()
                noticeController?.show(
                    severity = InfinityNoticeSeverity.SUCCESS,
                    message = getString(
                        Res.string.voice_backup_restore_success_notice,
                        report.importedNewSessions,
                        report.updatedExistingSessions,
                    ),
                )
                clearImportFlow(cleanupFile = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: VoiceBackupException) {
                noticeController?.show(
                    severity = InfinityNoticeSeverity.ERROR,
                    message = error.message?.takeIf(String::isNotBlank)
                        ?: getString(Res.string.voice_backup_restore_failed_notice),
                )
                restoring = false
            } catch (_: Throwable) {
                noticeController?.show(
                    severity = InfinityNoticeSeverity.ERROR,
                    message = getString(Res.string.voice_backup_restore_failed_notice),
                )
                restoring = false
            } finally {
                passwordChars?.fill('\u0000')
            }
        }
    }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.voice_settings_local_backup_title),
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProvideUniformRowHeight(twoLine = true) {
                InfinitySettingsSection(
                    title = stringResource(Res.string.voice_backup_section_title),
                    bottomSpacing = 0.dp,
                ) {
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Lock,
                        title = stringResource(Res.string.voice_backup_export_title),
                        subtitle = stringResource(Res.string.voice_backup_export_subtitle),
                        showChevron = true,
                        enabled = !exporting && !verifyingArchive && !restoring,
                        onClick = {
                            exportPassword = ""
                            exportConfirmPassword = ""
                            exportPasswordVisible = false
                            exportErrorMessage = null
                            showExportDialog = true
                        },
                    )
                    InfinityGroupDivider()
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Restore,
                        title = stringResource(Res.string.voice_backup_import_title),
                        subtitle = stringResource(Res.string.voice_backup_import_subtitle),
                        showChevron = true,
                        enabled = !exporting && !verifyingArchive && !restoring,
                        onClick = ::startPickBackupArchive,
                    )

                    val record = lastBackup
                    if (record != null) {
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            icon = Icons.Rounded.History,
                            title = stringResource(Res.string.voice_backup_last_export_title),
                            onClick = {},
                            enabled = false,
                            subtitleContent = {
                                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                    InfinityMetaLine(
                                        segments = listOf(
                                            formatVoiceBackupTimestamp(record.epochMs),
                                            formatVoiceByteSize(record.sizeBytes),
                                        ),
                                        style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            },
                            trailingContent = {
                                VoiceStatusBadge(
                                    label = stringResource(Res.string.voice_backup_badge_encrypted),
                                    tone = VoiceStatusTone.NEUTRAL,
                                )
                            },
                        )
                    }
                }
            }

            if (verifyingArchive && !showUnlockDialog) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.voice_backup_unlocking_status),
                        style = InfinityTypography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    // 导出加密备份口令设置弹窗
    if (showExportDialog) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.voice_backup_export_dialog_title),
            message = stringResource(Res.string.voice_backup_export_dialog_message),
            icon = Icons.Rounded.Lock,
            confirmText = stringResource(Res.string.voice_backup_export_confirm_btn),
            cancelText = stringResource(Res.string.voice_common_cancel),
            confirmEnabled = !exporting && exportPassword.isNotEmpty() && exportConfirmPassword.isNotEmpty(),
            cancelEnabled = !exporting,
            onCancel = {
                if (!exporting) closeExportDialog()
            },
            onConfirm = ::performExportWithPassword,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BackupPassphraseInputField(
                    value = exportPassword,
                    onValueChange = {
                        exportPassword = it
                        exportErrorMessage = null
                    },
                    label = stringResource(Res.string.voice_backup_password_label),
                    placeholder = stringResource(Res.string.voice_backup_password_placeholder),
                    visible = exportPasswordVisible,
                    onToggleVisible = { exportPasswordVisible = !exportPasswordVisible },
                    enabled = !exporting,
                    isError = exportErrorMessage != null,
                )
                BackupPassphraseInputField(
                    value = exportConfirmPassword,
                    onValueChange = {
                        exportConfirmPassword = it
                        exportErrorMessage = null
                    },
                    label = stringResource(Res.string.voice_backup_confirm_password_label),
                    placeholder = stringResource(Res.string.voice_backup_confirm_password_placeholder),
                    visible = exportPasswordVisible,
                    onToggleVisible = { exportPasswordVisible = !exportPasswordVisible },
                    enabled = !exporting,
                    isError = exportErrorMessage != null,
                )
                val err = exportErrorMessage
                if (err != null) {
                    Text(
                        text = err,
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (exporting) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_backup_exporting_status),
                            style = InfinityTypography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    // 解锁加密归档口令输入弹窗
    if (showUnlockDialog && pendingImport != null) {
        val target = pendingImport!!
        InfinityConfirmDialog(
            title = stringResource(Res.string.voice_backup_unlock_dialog_title),
            message = stringResource(Res.string.voice_backup_unlock_dialog_message),
            icon = Icons.Rounded.Lock,
            confirmText = stringResource(Res.string.voice_backup_unlock_confirm_btn),
            cancelText = stringResource(Res.string.voice_common_cancel),
            confirmEnabled = !verifyingArchive && unlockPassword.isNotEmpty(),
            cancelEnabled = !verifyingArchive,
            onCancel = {
                if (!verifyingArchive) clearImportFlow(cleanupFile = true)
            },
            onConfirm = {
                if (verifyingArchive) return@InfinityConfirmDialog
                val err = validateRestoreBackupPassword(unlockPassword)
                if (err != null) {
                    scope.launch {
                        unlockErrorMessage = getString(Res.string.voice_backup_password_error_empty)
                    }
                    return@InfinityConfirmDialog
                }
                runPreviewAttempt(
                    target = target,
                    passwordChars = unlockPassword.toCharArray(),
                    fromUnlockDialog = true,
                )
            },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BackupPassphraseInputField(
                    value = unlockPassword,
                    onValueChange = {
                        unlockPassword = it
                        unlockErrorMessage = null
                    },
                    label = stringResource(Res.string.voice_backup_password_label),
                    placeholder = stringResource(Res.string.voice_backup_password_placeholder),
                    visible = unlockPasswordVisible,
                    onToggleVisible = { unlockPasswordVisible = !unlockPasswordVisible },
                    enabled = !verifyingArchive,
                    isError = unlockErrorMessage != null,
                )
                val err = unlockErrorMessage
                if (err != null) {
                    Text(
                        text = err,
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (verifyingArchive) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_backup_unlocking_status),
                            style = InfinityTypography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    // 预览确认弹层（tnum 展示录音、热词与声纹统计；.iwb 自动注明仅提取录音/热词/声纹）
    val preview = activePreview
    if (preview != null && pendingImport != null) {
        val isDeckImport = preview.origin == VoiceBackupOrigin.DECK_IWB
        InfinityConfirmDialog(
            title = stringResource(
                if (isDeckImport) {
                    Res.string.voice_backup_preview_iwb_title
                } else {
                    Res.string.voice_backup_preview_ivb_title
                },
            ),
            message = stringResource(
                if (isDeckImport) {
                    Res.string.voice_backup_preview_iwb_message
                } else {
                    Res.string.voice_backup_preview_ivb_message
                },
            ),
            icon = Icons.Rounded.Restore,
            confirmText = stringResource(
                if (isDeckImport) {
                    Res.string.voice_backup_import_confirm_btn
                } else {
                    Res.string.voice_backup_restore_confirm_btn
                },
            ),
            cancelText = stringResource(Res.string.voice_common_cancel),
            confirmEnabled = !restoring,
            cancelEnabled = !restoring,
            onCancel = {
                if (!restoring) clearImportFlow(cleanupFile = true)
            },
            onConfirm = ::confirmMergeImport,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BackupPreviewSummaryCard(preview = preview)
                if (restoring) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_backup_restoring_status),
                            style = InfinityTypography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupPassphraseInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    enabled: Boolean,
    isError: Boolean,
) {
    SecretTextInput {
        InfinityTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .excludeFromAutofill(),
            enabled = enabled,
            singleLine = true,
            isError = isError,
            textStyle = InfinityTypography.bodyMedium.forInput(),
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = SecretKeyboardOptions,
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            placeholder = {
                Text(
                    text = placeholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = {
                InfinityIconButton(
                    icon = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = stringResource(
                        if (visible) {
                            Res.string.voice_backup_password_hide_cd
                        } else {
                            Res.string.voice_backup_password_show_cd
                        },
                    ),
                    onClick = onToggleVisible,
                    enabled = enabled,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
            },
            compact = true,
        )
    }
}

@Composable
private fun BackupPreviewSummaryCard(preview: VoiceBackupPreview) {
    val scheme = MaterialTheme.colorScheme
    val detailSegments = buildList {
        add(stringResource(Res.string.voice_backup_preview_recordings_new, preview.newSessionIds.size))
        if (preview.updatableSessionIds.isNotEmpty()) {
            add(stringResource(Res.string.voice_backup_preview_recordings_update, preview.updatableSessionIds.size))
        }
        if (preview.skippedNewerOrCapturingLocalSessionIds.isNotEmpty()) {
            add(
                stringResource(
                    Res.string.voice_backup_preview_recordings_skip,
                    preview.skippedNewerOrCapturingLocalSessionIds.size,
                ),
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BackupPreviewStatRow(
                label = stringResource(Res.string.voice_backup_preview_recordings_label),
                value = stringResource(
                    Res.string.voice_backup_preview_recordings_total,
                    preview.totalRecordingSessionsInArchive,
                ),
            )
            InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = detailSegments,
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))
            BackupPreviewStatRow(
                label = stringResource(Res.string.voice_backup_preview_hotwords_label),
                value = stringResource(Res.string.voice_backup_preview_count_items, preview.hotwordCount),
            )
            HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))
            BackupPreviewStatRow(
                label = stringResource(Res.string.voice_backup_preview_voiceprints_label),
                value = stringResource(Res.string.voice_backup_preview_count_people, preview.voiceprintPersonCount),
            )
        }
    }
}

@Composable
private fun BackupPreviewStatRow(
    label: String,
    value: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = InfinityTypography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = InfinityTypography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun readLastBackupRecord(store: KeyValueStore): VoiceLastBackupRecord? {
    val epoch = store.getLong(KEY_LAST_EXPORT_EPOCH_MS, 0L)
    val bytes = store.getLong(KEY_LAST_EXPORT_BYTES, 0L)
    return if (epoch > 0L && bytes > 0L) {
        VoiceLastBackupRecord(epochMs = epoch, sizeBytes = bytes)
    } else {
        null
    }
}

private fun saveLastBackupRecord(store: KeyValueStore, epochMs: Long, sizeBytes: Long) {
    store.edit(commit = true) {
        putLong(KEY_LAST_EXPORT_EPOCH_MS, epochMs)
        putLong(KEY_LAST_EXPORT_BYTES, sizeBytes)
    }
}
