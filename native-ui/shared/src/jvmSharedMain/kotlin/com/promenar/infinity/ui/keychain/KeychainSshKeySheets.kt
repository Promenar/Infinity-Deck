package com.promenar.infinity.ui.keychain

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.ssh.SshAuthType
import com.promenar.infinity.data.ssh.SshHost
import com.promenar.infinity.domain.keychain.DeployStage
import com.promenar.infinity.domain.keychain.KeychainCategory
import com.promenar.infinity.domain.keychain.KeychainItem
import com.promenar.infinity.domain.keychain.SshKeyType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.keychain_field_name
import com.promenar.infinity.resources.keychain_save
import com.promenar.infinity.resources.keychain_ssh_deploy_done
import com.promenar.infinity.resources.keychain_ssh_deploy_drop
import com.promenar.infinity.resources.keychain_ssh_deploy_finish
import com.promenar.infinity.resources.keychain_ssh_deploy_no_hosts
import com.promenar.infinity.resources.keychain_ssh_deploy_partial
import com.promenar.infinity.resources.keychain_ssh_deploy_password
import com.promenar.infinity.resources.keychain_ssh_deploy_run
import com.promenar.infinity.resources.keychain_ssh_deploy_running
import com.promenar.infinity.resources.keychain_ssh_deploy_switch
import com.promenar.infinity.resources.keychain_ssh_deploy_switched
import com.promenar.infinity.resources.keychain_ssh_deploy_switched_dropped
import com.promenar.infinity.resources.keychain_ssh_deploy_target
import com.promenar.infinity.resources.keychain_ssh_deploy_via_current_key
import com.promenar.infinity.resources.keychain_ssh_deploy_via_input
import com.promenar.infinity.resources.keychain_ssh_deploy_via_key
import com.promenar.infinity.resources.keychain_ssh_deploy_via_saved
import com.promenar.infinity.resources.keychain_ssh_export_button
import com.promenar.infinity.resources.keychain_ssh_export_format
import com.promenar.infinity.resources.keychain_ssh_export_keep
import com.promenar.infinity.resources.keychain_ssh_export_new
import com.promenar.infinity.resources.keychain_ssh_export_passphrase
import com.promenar.infinity.resources.keychain_ssh_export_requires
import com.promenar.infinity.resources.keychain_ssh_generate
import com.promenar.infinity.resources.keychain_ssh_import
import com.promenar.infinity.resources.keychain_ssh_import_clipboard
import com.promenar.infinity.resources.keychain_ssh_import_clipboard_note
import com.promenar.infinity.resources.keychain_ssh_import_file
import com.promenar.infinity.resources.keychain_ssh_import_formats
import com.promenar.infinity.resources.keychain_ssh_new_passphrase
import com.promenar.infinity.resources.keychain_ssh_passphrase
import com.promenar.infinity.resources.keychain_ssh_passphrase_empty_hint
import com.promenar.infinity.resources.keychain_ssh_passphrase_mismatch
import com.promenar.infinity.resources.keychain_ssh_passphrase_optional
import com.promenar.infinity.resources.keychain_ssh_passphrase_rule
import com.promenar.infinity.resources.keychain_ssh_pick_generate
import com.promenar.infinity.resources.keychain_ssh_pick_import
import com.promenar.infinity.resources.keychain_ssh_pick_new
import com.promenar.infinity.resources.keychain_ssh_repeat
import com.promenar.infinity.resources.keychain_ssh_stage_completed
import com.promenar.infinity.resources.keychain_ssh_stage_connecting
import com.promenar.infinity.resources.keychain_ssh_stage_verifying
import com.promenar.infinity.resources.keychain_ssh_stage_waiting
import com.promenar.infinity.resources.keychain_ssh_stage_writing
import com.promenar.infinity.resources.keychain_ssh_sub_hosts
import com.promenar.infinity.resources.keychain_ssh_sub_unused
import com.promenar.infinity.resources.keychain_ssh_type_ed25519
import com.promenar.infinity.resources.keychain_ssh_type_rsa
import com.promenar.infinity.resources.keychain_sub_passphrase
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.SecretKeyboardOptions
import com.promenar.infinity.ui.common.SecretTextInput
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.excludeFromAutofill
import com.promenar.infinity.ui.ssh.sshErrorText
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// ── 通用 ──

@Composable
internal fun KeychainSheetField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    tag: String,
    secret: Boolean = false,
    error: String? = null,
    supporting: String? = null,
    enabled: Boolean = true,
) {
    val supportingMessage = error ?: supporting
    val field = @Composable {
        InfinityTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            enabled = enabled,
            isError = error != null,
            supportingText = if (supportingMessage != null) {
                { Text(supportingMessage) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth().testTag(tag).then(if (secret) Modifier.excludeFromAutofill() else Modifier),
            textStyle = MaterialTheme.typography.bodyLarge.forInput(),
            shape = MaterialTheme.shapes.medium,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (secret) SecretKeyboardOptions else KeyboardOptions(autoCorrectEnabled = false),
        )
    }
    if (secret) SecretTextInput(field) else field()
}

@Composable
private fun KeychainSheetButtons(
    confirmText: String,
    confirmEnabled: Boolean,
    busy: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityPillButton(
            text = stringResource(Res.string.common_cancel),
            onClick = onCancel,
            enabled = !busy,
            modifier = Modifier.weight(1f),
        )
        // 提交中保持主按钮视觉不灰置，并在点击回调内拦截重复触发
        InfinityButton(
            onClick = { if (!busy) onConfirm() },
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Large,
            enabled = confirmEnabled || busy,
            modifier = Modifier
                .weight(1f)
                .testTag(confirmTag),
        ) {
            val contentColor = LocalContentColor.current
            AnimatedVisibility(
                visible = busy,
                enter = expandHorizontally(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
                exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfinityCircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = contentColor,
                        trackColor = contentColor.copy(alpha = 0.28f),
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
            Text(
                text = confirmText,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun KeychainSheetError(code: String?) {
    val lastCode = rememberLastNonNull(code)
    AnimatedVisibility(
        visible = code != null,
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) {
        if (lastCode != null) {
            Text(
                if (lastCode.startsWith(KEYCHAIN_TEXT_ERROR)) lastCode.removePrefix(KEYCHAIN_TEXT_ERROR) else sshErrorText(lastCode),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("keychain_sheet_error"),
            )
        }
    }
}

/** 错误区直接显示文字时加此前缀，其余视为 SSH 错误码。 */
internal const val KEYCHAIN_TEXT_ERROR = "text:"

/** 密钥类型的显示名：ssh-ed25519 → Ed25519。 */
internal fun keychainKeyTypeLabel(keyType: String?): String? = when (keyType) {
    null -> null
    "ssh-ed25519" -> "Ed25519"
    "ssh-rsa" -> "RSA"
    "ecdsa-sha2-nistp256" -> "ECDSA P-256"
    "ecdsa-sha2-nistp384" -> "ECDSA P-384"
    "ecdsa-sha2-nistp521" -> "ECDSA P-521"
    else -> keyType
}

/** 使用 [entryRef] 这把密钥登录的主机。 */
internal fun hostsUsingKey(hosts: List<SshHost>, entryRef: String): List<SshHost> =
    hosts.filter { it.authType == SshAuthType.KEY && it.keyEntryId == entryRef }

@Composable
internal fun sshKeySubtitleSegments(item: KeychainItem, hostCount: Int): List<String> = listOfNotNull(
    keychainKeyTypeLabel(item.keyType),
    if (hostCount > 0) pluralStringResource(Res.plurals.keychain_ssh_sub_hosts, hostCount, hostCount)
    else stringResource(Res.string.keychain_ssh_sub_unused),
    stringResource(Res.string.keychain_sub_passphrase).takeIf { item.hasPassphrase },
)

// ── 生成 ──

internal data class SshKeyGenerateForm(val name: String = "", val type: SshKeyType = SshKeyType.ED25519, val passphrase: String = "")

@Composable
internal fun SshKeyGenerateContent(
    form: SshKeyGenerateForm,
    busy: Boolean,
    error: String?,
    onChange: (SshKeyGenerateForm) -> Unit,
    onCancel: () -> Unit,
    onGenerate: () -> Unit,
) {
    Column(
        modifier = Modifier.animateContentSize(InfinityMotion.contentSizeSpec()),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        KeychainSheetField(form.name, { onChange(form.copy(name = it)) }, stringResource(Res.string.keychain_field_name), "ssh_gen_name", enabled = !busy)
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(SshKeyType.ED25519, stringResource(Res.string.keychain_ssh_type_ed25519)),
                InfinitySegment(SshKeyType.RSA_4096, stringResource(Res.string.keychain_ssh_type_rsa)),
            ),
            selected = form.type,
            onSelect = { onChange(form.copy(type = it)) },
            enabled = !busy,
            fillWidth = true,
        )
        KeychainSheetField(
            form.passphrase, { onChange(form.copy(passphrase = it)) },
            stringResource(Res.string.keychain_ssh_passphrase_optional), "ssh_gen_passphrase", secret = true, enabled = !busy,
        )
        KeychainSheetError(error)
        KeychainSheetButtons(
            confirmText = stringResource(Res.string.keychain_ssh_generate),
            confirmEnabled = form.name.isNotBlank(),
            busy = busy,
            onCancel = onCancel,
            onConfirm = onGenerate,
            confirmTag = "ssh_gen_confirm",
        )
    }
}

// ── 导入 ──

internal enum class SshKeyImportSource { FILE, CLIPBOARD }

internal data class SshKeyImportForm(
    val source: SshKeyImportSource? = null,
    val fileName: String? = null,
    val name: String = "",
    val passphrase: String = "",
)

@Composable
internal fun SshKeyImportContent(
    form: SshKeyImportForm,
    busy: Boolean,
    error: String?,
    onPickFile: () -> Unit,
    onPickClipboard: () -> Unit,
    onChange: (SshKeyImportForm) -> Unit,
    onCancel: () -> Unit,
    onImport: () -> Unit,
) {
    AnimatedContent(
        targetState = form.source == null,
        transitionSpec = { InfinityMotion.fadeThrough() },
        label = "ssh_import_stage",
    ) { picking ->
        if (picking) {
            Column(
                modifier = Modifier.animateContentSize(InfinityMotion.contentSizeSpec()),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Text(
                    stringResource(Res.string.keychain_ssh_import_formats),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InfinitySettingsItem(
                    icon = Icons.Rounded.UploadFile,
                    title = stringResource(Res.string.keychain_ssh_import_file),
                    onClick = onPickFile,
                    enabled = !busy,
                    modifier = Modifier.testTag("ssh_import_file"),
                )
                InfinitySettingsItem(
                    icon = Icons.Rounded.ContentPaste,
                    title = stringResource(Res.string.keychain_ssh_import_clipboard),
                    subtitle = stringResource(Res.string.keychain_ssh_import_clipboard_note),
                    onClick = onPickClipboard,
                    enabled = !busy,
                    modifier = Modifier.testTag("ssh_import_clipboard"),
                )
                KeychainSheetError(error)
                InfinityPillRow(Modifier.fillMaxWidth()) {
                    InfinityPillButton(text = stringResource(Res.string.common_cancel), onClick = onCancel, enabled = !busy)
                }
            }
        } else {
            Column(
                modifier = Modifier.animateContentSize(InfinityMotion.contentSizeSpec()),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (form.source == SshKeyImportSource.FILE) Icons.Rounded.UploadFile else Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        form.fileName ?: stringResource(Res.string.keychain_ssh_import_clipboard_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                KeychainSheetField(form.name, { onChange(form.copy(name = it)) }, stringResource(Res.string.keychain_field_name), "ssh_import_name", enabled = !busy)
                KeychainSheetField(
                    form.passphrase, { onChange(form.copy(passphrase = it)) },
                    stringResource(Res.string.keychain_ssh_passphrase), "ssh_import_passphrase", secret = true, enabled = !busy,
                )
                KeychainSheetError(error)
                KeychainSheetButtons(
                    confirmText = stringResource(Res.string.keychain_ssh_import),
                    confirmEnabled = form.name.isNotBlank(),
                    busy = busy,
                    onCancel = onCancel,
                    onConfirm = onImport,
                    confirmTag = "ssh_import_confirm",
                )
            }
        }
    }
}

// ── 导出 ──

internal enum class SshExportMode { KEEP, NEW }

internal data class SshKeyExportForm(val mode: SshExportMode = SshExportMode.KEEP, val passphrase: String = "", val repeat: String = "") {
    fun needsNew(item: KeychainItem) = !item.hasPassphrase || mode == SshExportMode.NEW
    fun canExport(item: KeychainItem) = !needsNew(item) || (passphrase.length >= 8 && passphrase == repeat)
}

@Composable
internal fun SshKeyExportContent(
    item: KeychainItem,
    form: SshKeyExportForm,
    busy: Boolean,
    error: String?,
    onChange: (SshKeyExportForm) -> Unit,
    onCancel: () -> Unit,
    onExport: () -> Unit,
) {
    Column(
        modifier = Modifier.animateContentSize(InfinityMotion.contentSizeSpec()),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Text(
            stringResource(Res.string.keychain_ssh_export_format),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (item.hasPassphrase) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(SshExportMode.KEEP, stringResource(Res.string.keychain_ssh_export_keep)),
                    InfinitySegment(SshExportMode.NEW, stringResource(Res.string.keychain_ssh_export_new)),
                ),
                selected = form.mode,
                onSelect = { onChange(form.copy(mode = it)) },
                enabled = !busy,
                fillWidth = true,
            )
        } else {
            Text(
                stringResource(Res.string.keychain_ssh_export_requires),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.infinityDomainColors.warning,
            )
        }
        AnimatedVisibility(
            visible = form.needsNew(item),
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
                val short = form.passphrase.isNotEmpty() && form.passphrase.length < 8
                val mismatch = form.repeat.isNotEmpty() && form.repeat != form.passphrase
                KeychainSheetField(
                    form.passphrase, { onChange(form.copy(passphrase = it)) },
                    stringResource(Res.string.keychain_ssh_export_passphrase), "ssh_export_passphrase", secret = true,
                    supporting = stringResource(Res.string.keychain_ssh_passphrase_rule).takeIf { !short },
                    error = stringResource(Res.string.keychain_ssh_passphrase_rule).takeIf { short },
                    enabled = !busy,
                )
                KeychainSheetField(
                    form.repeat, { onChange(form.copy(repeat = it)) },
                    stringResource(Res.string.keychain_ssh_repeat), "ssh_export_repeat", secret = true,
                    error = stringResource(Res.string.keychain_ssh_passphrase_mismatch).takeIf { mismatch },
                    enabled = !busy,
                )
            }
        }
        KeychainSheetError(error)
        KeychainSheetButtons(
            confirmText = stringResource(Res.string.keychain_ssh_export_button),
            confirmEnabled = form.canExport(item),
            busy = busy,
            onCancel = onCancel,
            onConfirm = onExport,
            confirmTag = "ssh_export_confirm",
        )
    }
}

// ── 修改口令 ──

internal data class SshKeyPassphraseForm(val passphrase: String = "", val repeat: String = "") {
    val canSave: Boolean get() = passphrase == repeat
}

@Composable
internal fun SshKeyPassphraseContent(
    form: SshKeyPassphraseForm,
    busy: Boolean,
    error: String?,
    onChange: (SshKeyPassphraseForm) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier.animateContentSize(InfinityMotion.contentSizeSpec()),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        KeychainSheetField(
            form.passphrase, { onChange(form.copy(passphrase = it)) },
            stringResource(Res.string.keychain_ssh_new_passphrase), "ssh_pass_new", secret = true,
            supporting = stringResource(Res.string.keychain_ssh_passphrase_empty_hint), enabled = !busy,
        )
        KeychainSheetField(
            form.repeat, { onChange(form.copy(repeat = it)) },
            stringResource(Res.string.keychain_ssh_repeat), "ssh_pass_repeat", secret = true,
            error = stringResource(Res.string.keychain_ssh_passphrase_mismatch).takeIf { form.repeat.isNotEmpty() && !form.canSave },
            enabled = !busy,
        )
        KeychainSheetError(error)
        KeychainSheetButtons(
            confirmText = stringResource(Res.string.keychain_save),
            confirmEnabled = form.canSave,
            busy = busy,
            onCancel = onCancel,
            onConfirm = onSave,
            confirmTag = "ssh_pass_save",
        )
    }
}

// ── 重命名 ──

@Composable
internal fun SshKeyRenameContent(
    name: String,
    busy: Boolean,
    error: String?,
    onChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier.animateContentSize(InfinityMotion.contentSizeSpec()),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        KeychainSheetField(name, onChange, stringResource(Res.string.keychain_field_name), "ssh_rename_name", enabled = !busy)
        KeychainSheetError(error)
        KeychainSheetButtons(
            confirmText = stringResource(Res.string.keychain_save),
            confirmEnabled = name.isNotBlank(),
            busy = busy,
            onCancel = onCancel,
            onConfirm = onSave,
            confirmTag = "ssh_rename_save",
        )
    }
}

// ── 部署 ──

internal enum class SshDeployLoginKind { CURRENT_KEY, STORED_PASSWORD, INPUT_PASSWORD }

internal data class SshDeployCandidate(val host: SshHost, val kind: SshDeployLoginKind, val currentKeyName: String?)

/** 可以部署的主机：排除已在用这把密钥的主机。 */
internal fun sshDeployCandidates(entryRef: String, hosts: List<SshHost>, items: List<KeychainItem>): List<SshDeployCandidate> {
    val savedPasswords = items.filter { it.category == KeychainCategory.SSH_PASSWORD }.mapTo(mutableSetOf()) { it.ref }
    val keyNames = items.filter { it.category == KeychainCategory.SSH_KEY }.associate { it.ref to it.name }
    return hosts.filterNot { it.authType == SshAuthType.KEY && it.keyEntryId == entryRef }.map { host ->
        when {
            host.authType == SshAuthType.KEY -> SshDeployCandidate(host, SshDeployLoginKind.CURRENT_KEY, host.keyEntryId?.let(keyNames::get))
            "ssh-password:${host.id}" in savedPasswords -> SshDeployCandidate(host, SshDeployLoginKind.STORED_PASSWORD, null)
            else -> SshDeployCandidate(host, SshDeployLoginKind.INPUT_PASSWORD, null)
        }
    }
}

internal data class SshDeployForm(
    val selected: Set<String> = emptySet(),
    val passwords: Map<String, String> = emptyMap(),
    val switchToKey: Boolean = true,
    val dropPassword: Boolean = true,
) {
    fun canRun(candidates: List<SshDeployCandidate>): Boolean = selected.isNotEmpty() && candidates.all { candidate ->
        candidate.host.id !in selected || candidate.kind != SshDeployLoginKind.INPUT_PASSWORD || passwords[candidate.host.id].orEmpty().isNotEmpty()
    }
}

@Composable
internal fun SshDeployContent(
    candidates: List<SshDeployCandidate>,
    form: SshDeployForm,
    run: SshDeployRun?,
    onChange: (SshDeployForm) -> Unit,
    onCancel: () -> Unit,
    onRun: () -> Unit,
    onFinish: () -> Unit,
) {
    val lastRun = rememberLastNonNull(run)
    AnimatedContent(
        targetState = run != null,
        transitionSpec = { InfinityMotion.fadeThrough() },
        label = "ssh_deploy_stage",
    ) { running ->
        if (running && lastRun != null) {
            SshDeployProgress(lastRun, onFinish)
        } else {
            Column(
                modifier = Modifier.animateContentSize(InfinityMotion.contentSizeSpec()),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                Text(
                    stringResource(Res.string.keychain_ssh_deploy_target),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = com.promenar.infinity.ui.theme.InfinityMonospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (candidates.isEmpty()) {
                    Text(
                        stringResource(Res.string.keychain_ssh_deploy_no_hosts),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = InfinitySpacing.Large),
                    )
                }
                candidates.forEach { candidate ->
                    val id = candidate.host.id
                    val checked = id in form.selected
                    val deploySubtitle = when (candidate.kind) {
                        SshDeployLoginKind.CURRENT_KEY -> {
                            val currentKeyName = candidate.currentKeyName
                            if (currentKeyName != null) {
                                stringResource(Res.string.keychain_ssh_deploy_via_key, currentKeyName)
                            } else {
                                stringResource(Res.string.keychain_ssh_deploy_via_current_key)
                            }
                        }
                        SshDeployLoginKind.STORED_PASSWORD -> stringResource(Res.string.keychain_ssh_deploy_via_saved)
                        SshDeployLoginKind.INPUT_PASSWORD -> stringResource(Res.string.keychain_ssh_deploy_via_input)
                    }
                    InfinitySettingsItem(
                        title = candidate.host.alias,
                        subtitle = deploySubtitle,
                        onClick = {
                            onChange(form.copy(selected = if (checked) form.selected - id else form.selected + id))
                        },
                        leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                        horizontalPadding = 0.dp,
                        modifier = Modifier.testTag("ssh_deploy_host_${candidate.host.alias}"),
                    )
                    AnimatedVisibility(
                        visible = checked && candidate.kind == SshDeployLoginKind.INPUT_PASSWORD,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        KeychainSheetField(
                            form.passwords[id].orEmpty(),
                            { onChange(form.copy(passwords = form.passwords + (id to it))) },
                            stringResource(Res.string.keychain_ssh_deploy_password, candidate.host.alias),
                            "ssh_deploy_password_${candidate.host.alias}",
                            secret = true,
                        )
                    }
                }
                if (candidates.isNotEmpty()) {
                    SettingsToggle(
                        title = stringResource(Res.string.keychain_ssh_deploy_switch),
                        checked = form.switchToKey,
                        onCheckedChange = { onChange(form.copy(switchToKey = it)) },
                        modifier = Modifier.testTag("ssh_deploy_switch"),
                    )
                    AnimatedVisibility(
                        visible = form.switchToKey,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        SettingsToggle(
                            title = stringResource(Res.string.keychain_ssh_deploy_drop),
                            checked = form.dropPassword,
                            onCheckedChange = { onChange(form.copy(dropPassword = it)) },
                            modifier = Modifier.testTag("ssh_deploy_drop"),
                        )
                    }
                }
                KeychainSheetButtons(
                    confirmText = pluralStringResource(Res.plurals.keychain_ssh_deploy_run, form.selected.size, form.selected.size),
                    confirmEnabled = form.canRun(candidates),
                    busy = false,
                    onCancel = onCancel,
                    onConfirm = onRun,
                    confirmTag = "ssh_deploy_run",
                )
            }
        }
    }
}

@Composable
private fun SshDeployProgress(run: SshDeployRun, onFinish: () -> Unit) {
    val failed = run.hosts.any { it.stage == DeployStage.FAILED }
    Text(
        stringResource(
            when {
                !run.finished -> Res.string.keychain_ssh_deploy_running
                failed -> Res.string.keychain_ssh_deploy_partial
                else -> Res.string.keychain_ssh_deploy_done
            },
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = if (run.finished && failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("ssh_deploy_status"),
    )
    run.hosts.forEach { host ->
        InfinitySettingsRowLayout(
            title = host.alias,
            subtitle = when (host.stage) {
                null -> stringResource(Res.string.keychain_ssh_stage_waiting)
                DeployStage.CONNECTING -> stringResource(Res.string.keychain_ssh_stage_connecting)
                DeployStage.WRITING_AUTHORIZED_KEYS -> stringResource(Res.string.keychain_ssh_stage_writing)
                DeployStage.VERIFYING_KEY -> stringResource(Res.string.keychain_ssh_stage_verifying)
                DeployStage.COMPLETED -> stringResource(Res.string.keychain_ssh_stage_completed)
                DeployStage.FAILED -> sshErrorText(host.errorCode ?: "DEPLOY_FAILED")
            },
            subtitleMaxLines = 2, // wrap-check: allow T4-SSH公钥部署错误详情
            horizontalPadding = 0.dp,
            leadingContent = {
                when (host.stage) {
                    DeployStage.COMPLETED -> Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.infinityDomainColors.success)
                    DeployStage.FAILED -> Icon(Icons.Rounded.Error, null, tint = MaterialTheme.colorScheme.error)
                    null -> Icon(Icons.Rounded.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> InfinityCircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            },
            modifier = Modifier.testTag("ssh_deploy_progress_${host.alias}"),
        )
    }
    if (run.finished && run.options.switchToKey && run.succeeded.isNotEmpty()) {
        Text(
            stringResource(if (run.options.deleteStoredPassword) Res.string.keychain_ssh_deploy_switched_dropped else Res.string.keychain_ssh_deploy_switched),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    InfinityPillRow(Modifier.fillMaxWidth()) {
        InfinityPillButton(
            text = stringResource(Res.string.keychain_ssh_deploy_finish),
            onClick = onFinish,
            enabled = run.finished,
            tone = InfinityPillTone.PRIMARY,
            modifier = Modifier.testTag("ssh_deploy_finish"),
        )
    }
}

// ── 主机选钥 ──

@Composable
internal fun SshKeyPickerContent(
    keys: List<KeychainItem>,
    hosts: List<SshHost>,
    selected: String?,
    onPick: (KeychainItem) -> Unit,
    onGenerate: () -> Unit,
    onImport: () -> Unit,
) {
    Column {
        keys.forEach { key ->
            InfinitySettingsItem(
                title = key.name,
                subtitleSegments = sshKeySubtitleSegments(key, hostsUsingKey(hosts, key.ref).size),
                onClick = { onPick(key) },
                leadingContent = { RadioButton(selected = key.ref == selected, onClick = null) },
                horizontalPadding = 0.dp,
                modifier = Modifier.testTag("ssh_key_pick_${key.ref}"),
            )
        }
        Text(
            stringResource(Res.string.keychain_ssh_pick_new),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = InfinitySpacing.Large, bottom = InfinitySpacing.Small),
        )
        InfinitySettingsItem(
            icon = Icons.Rounded.VpnKey,
            title = stringResource(Res.string.keychain_ssh_pick_generate),
            onClick = onGenerate,
            horizontalPadding = 0.dp,
            modifier = Modifier.testTag("ssh_key_pick_generate"),
        )
        InfinitySettingsItem(
            icon = Icons.Rounded.UploadFile,
            title = stringResource(Res.string.keychain_ssh_pick_import),
            onClick = onImport,
            horizontalPadding = 0.dp,
            modifier = Modifier.testTag("ssh_key_pick_import"),
        )
    }
}

/** 主机行图标：部署面板与密钥页的主机列表共用。 */
internal val SshHostIcon = Icons.Rounded.Terminal
