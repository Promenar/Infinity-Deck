package com.promenar.infinity.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.backup.BackupDegradedReference
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupRestoreResult
import com.promenar.infinity.data.backup.BackupResultSummary
import com.promenar.infinity.data.backup.BackupSkippedItem
import com.promenar.infinity.platform.formatPlatformShortFileSize
import com.promenar.infinity.resources.Res
import com.promenar.infinity.ui.common.LocalCompactSequence
import com.promenar.infinity.resources.backup_selected_count
import com.promenar.infinity.resources.backup_short_knowledge
import com.promenar.infinity.resources.backup_short_sessions
import com.promenar.infinity.resources.backup_short_recordings
import com.promenar.infinity.resources.backup_short_files
import com.promenar.infinity.resources.backup_content_keys
import com.promenar.infinity.resources.backup_content_library
import com.promenar.infinity.resources.backup_content_sessions
import com.promenar.infinity.resources.backup_degraded_artifact_workspace
import com.promenar.infinity.resources.backup_degraded_citation_document
import com.promenar.infinity.resources.backup_degraded_citation_source
import com.promenar.infinity.resources.backup_degraded_directory_workspace
import com.promenar.infinity.resources.backup_degraded_document_tag
import com.promenar.infinity.resources.backup_degraded_knowledge_document
import com.promenar.infinity.resources.backup_degraded_session_agent
import com.promenar.infinity.resources.backup_degraded_session_workspace
import com.promenar.infinity.resources.backup_encrypt_package
import com.promenar.infinity.resources.backup_encrypt_required
import com.promenar.infinity.resources.backup_export_result_skipped
import com.promenar.infinity.resources.backup_export_result_title
import com.promenar.infinity.resources.backup_layer_always
import com.promenar.infinity.resources.backup_layer_core
import com.promenar.infinity.resources.backup_layer_core_desc
import com.promenar.infinity.resources.backup_layer_estimate_failed
import com.promenar.infinity.resources.backup_layer_estimating
import com.promenar.infinity.resources.backup_layer_files
import com.promenar.infinity.resources.backup_layer_files_desc
import com.promenar.infinity.resources.backup_layer_keys_desc
import com.promenar.infinity.resources.backup_layer_knowledge_desc
import com.promenar.infinity.resources.backup_layer_recordings
import com.promenar.infinity.resources.backup_layer_recordings_desc
import com.promenar.infinity.resources.backup_layer_separator
import com.promenar.infinity.resources.backup_layer_sessions_desc
import com.promenar.infinity.resources.backup_layer_size
import com.promenar.infinity.resources.backup_layer_summary
import com.promenar.infinity.resources.backup_layers_footer
import com.promenar.infinity.resources.backup_restore_result_attention
import com.promenar.infinity.resources.backup_restore_result_layers
import com.promenar.infinity.resources.backup_restore_result_title
import com.promenar.infinity.resources.backup_result_done
import com.promenar.infinity.resources.backup_skip_reason_avatar
import com.promenar.infinity.resources.backup_skip_reason_file
import com.promenar.infinity.resources.onboarding_restore_result_fill_keys
import com.promenar.infinity.resources.onboarding_restore_result_keys_missing
import com.promenar.infinity.resources.onboarding_restore_result_later
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.skills.SkillRestoreNoticeContent
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 层的显示名：资料、会话与密钥沿用原备份内容文案。 */
@Composable
internal fun backupLayerName(layer: BackupLayer): String = stringResource(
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
internal fun backupLayerNames(layers: Collection<BackupLayer>): String =
    BackupLayer.entries.filter { it in layers }.map { backupLayerName(it) }
        .joinToString(stringResource(Res.string.backup_layer_separator))

@Composable
internal fun formatBackupBytes(bytes: Long): String = formatPlatformShortFileSize(bytes)

/** 已选层的预计总大小；还没有估算结果时返回 null。密钥层体积很小且估算需要读取密钥，不计入。 */
internal fun selectedEstimateBytes(state: BackupUiState): Long? =
    state.layerEstimates.takeIf { it.isNotEmpty() }
        ?.filterKeys { it in state.selectedLayers && it != BackupLayer.SECRETS }
        ?.values?.sumOf { it.sizeBytes }

/** 收起时的副标题：“核心、资料、会话 · 约 47.4 MB”；没有估算时只列层名。 */
@Composable
internal fun backupLayerSummary(state: BackupUiState): String {
    val names = if (LocalCompactSequence.current) {
        stringResource(Res.string.backup_selected_count, state.selectedLayers.size)
    } else backupLayerNames(state.selectedLayers)
    val estimate = selectedEstimateBytes(state)
    return if (estimate != null) {
        stringResource(Res.string.backup_layer_summary, names, formatBackupBytes(estimate))
    } else {
        names
    }
}

/** 层的单行分段副标题：先展示预计大小与“始终包含”元信息，再展示内容说明，确保首屏可见体量并保持严格单行等高。 */
@Composable
private fun layerDescriptionSegments(state: BackupUiState, layer: BackupLayer, description: String): List<String> {
    val layerEstimate = state.layerEstimates[layer]
    val size = when {
        layer == BackupLayer.SECRETS -> null
        state.estimating -> stringResource(Res.string.backup_layer_estimating)
        state.estimateFailed -> stringResource(Res.string.backup_layer_estimate_failed)
        layerEstimate != null -> stringResource(Res.string.backup_layer_size, formatBackupBytes(layerEstimate.sizeBytes))
        else -> null
    }
    val always = if (layer == BackupLayer.CORE) stringResource(Res.string.backup_layer_always) else null
    if (!LocalCompactSequence.current) return listOfNotNull(size, always, description)
    val compact = when (layer) {
        BackupLayer.CORE -> always
        BackupLayer.KNOWLEDGE -> stringResource(Res.string.backup_short_knowledge)
        BackupLayer.SESSIONS -> stringResource(Res.string.backup_short_sessions)
        BackupLayer.RECORDINGS -> stringResource(Res.string.backup_short_recordings)
        BackupLayer.WORKSPACE_FILES -> stringResource(Res.string.backup_short_files)
        BackupLayer.SECRETS -> description
    }
    return listOfNotNull(size, compact)
}

/** “备份内容”卡片展开后的分层开关。核心层常开不可关；密钥开启时加密锁定为开。 */
@Composable
internal fun ColumnScope.BackupLayerToggles(
    state: BackupUiState,
    onLayerChange: (BackupLayer, Boolean) -> Unit,
    onIncludeKeysChange: (Boolean) -> Unit,
    onEncryptBackupChange: (Boolean) -> Unit,
) {
    val rows = listOf(
        BackupLayer.CORE to Res.string.backup_layer_core_desc,
        BackupLayer.KNOWLEDGE to Res.string.backup_layer_knowledge_desc,
        BackupLayer.SESSIONS to Res.string.backup_layer_sessions_desc,
        BackupLayer.RECORDINGS to Res.string.backup_layer_recordings_desc,
        BackupLayer.WORKSPACE_FILES to Res.string.backup_layer_files_desc,
    )
    val haptics = LocalInfinityHaptics.current
    // 统一锁定 64dp 等高单行，避免“加密备份包”在未勾选密钥时无副标题导致行高塌陷。
    ProvideUniformRowHeight(twoLine = true) {
        Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec())) {
            rows.forEach { (layer, description) ->
                val tag = Modifier.testTag("backup_layer_${layer.name.lowercase()}")
                val segments = layerDescriptionSegments(state, layer, stringResource(description))
                if (layer == BackupLayer.CORE) {
                    // 核心层不可取消：用锁形图标代替灰显开关，灰显开关在深色下像是关闭状态。
                    InfinitySettingsRowLayout(
                        title = backupLayerName(layer),
                        subtitleSegments = segments,
                        subtitleMaxLines = 1,
                        modifier = tag,
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = stringResource(Res.string.backup_layer_always),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    val checked = layer in state.selectedLayers
                    InfinitySettingsRowLayout(
                        title = backupLayerName(layer),
                        subtitleSegments = segments,
                        subtitleMaxLines = 1,
                        modifier = tag.toggleable(value = checked, role = Role.Switch) {
                            haptics.toggle(it)
                            onLayerChange(layer, it)
                        },
                    ) {
                        Switch(checked = checked, onCheckedChange = null)
                    }
                }
            }
        }
        SettingsToggle(
            title = stringResource(Res.string.backup_content_keys),
            description = stringResource(Res.string.backup_layer_keys_desc),
            checked = state.keysChecked,
            onCheckedChange = onIncludeKeysChange,
            descriptionMaxLines = 1,
        )
        BackupEncryptionRow(state, onEncryptBackupChange)
    }
}

/** 分区页脚：简短说明恢复范围（总大小已在收起行副标题展示）。 */
@Composable
internal fun backupLayersFooter(state: BackupUiState): String =
    stringResource(Res.string.backup_layers_footer)

@Composable
private fun skipReasonText(reason: String): String = when (reason) {
    BackupSkippedItem.REASON_FILE_UNAVAILABLE -> stringResource(Res.string.backup_skip_reason_file)
    BackupSkippedItem.REASON_AVATAR_DANGLING -> stringResource(Res.string.backup_skip_reason_avatar)
    else -> reason
}

@Composable
private fun degradedText(reference: BackupDegradedReference): String {
    val plural = when (reference.category) {
        "session_agent_unavailable" -> Res.plurals.backup_degraded_session_agent
        "directory_workspace_unavailable" -> Res.plurals.backup_degraded_directory_workspace
        "session_workspace_unavailable" -> Res.plurals.backup_degraded_session_workspace
        "artifact_workspace_unavailable" -> Res.plurals.backup_degraded_artifact_workspace
        "knowledge_document_unavailable" -> Res.plurals.backup_degraded_knowledge_document
        "document_tag_file_unavailable" -> Res.plurals.backup_degraded_document_tag
        "legacy_citation_source_changed" -> Res.plurals.backup_degraded_citation_source
        "citation_document_unavailable" -> Res.plurals.backup_degraded_citation_document
        else -> null
    }
    return if (plural != null) {
        pluralStringResource(plural, reference.count, reference.count)
    } else {
        "${reference.category}: ${reference.count}"
    }
}

@Composable
private fun SkippedItems(items: List<BackupSkippedItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { item ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(backupLayerName(item.layer), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(skipReasonText(item.reason), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** 导出或上传成功后的结果面板：各层大小，以及没有备份的项目和原因。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupExportResultSheet(summary: BackupResultSummary, onDismiss: () -> Unit) {
    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Content) {
        BackupExportResultContent(summary, onDismiss, Modifier.navigationBarsPadding())
    }
}

@Composable
internal fun BackupExportResultContent(summary: BackupResultSummary, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp).padding(bottom = 24.dp)
            .testTag("backup_export_result"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(Res.string.backup_export_result_title), style = MaterialTheme.typography.titleLarge)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BackupLayer.entries.filter { it in summary.layers }.forEach { layer ->
                Row {
                    Text(backupLayerName(layer), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        formatBackupBytes(summary.layers.getValue(layer).sizeBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (summary.skipped.isNotEmpty()) {
            Text(
                pluralStringResource(Res.plurals.backup_export_result_skipped, summary.skipped.size, summary.skipped.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error,
            )
            SelectionContainer { SkippedItems(summary.skipped) }
        }
        InfinityPillButton(
            text = stringResource(Res.string.backup_result_done),
            onClick = onDismiss,
            tone = InfinityPillTone.PRIMARY,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 重启恢复后首次进入应用时弹出：替换了哪些层，以及需要用户处理的降级引用、跳过项与技能仓库。 */
@Composable
fun BackupRestoreResultDialog(result: BackupRestoreResult, onDismiss: () -> Unit, onFillKeys: (() -> Unit)? = null) {
    val summary = result.summary
    val skills = result.skills?.takeIf { it.skippedGitRepositories.isNotEmpty() || it.skippedSymbolicLinks > 0 }
    val keysMissing = restoreResultMissingKeys(summary)
    val fillKeys = onFillKeys?.takeIf { keysMissing }
    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.backup_restore_result_title),
        message = "",
        confirmText = stringResource(if (fillKeys != null) Res.string.onboarding_restore_result_fill_keys else Res.string.backup_result_done),
        cancelText = if (fillKeys != null) stringResource(Res.string.onboarding_restore_result_later) else null,
        onConfirm = {
            onDismiss()
            fillKeys?.invoke()
        },
        onCancel = onDismiss,
        content = {
            SelectionContainer {
                Column(
                    Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()).testTag("backup_restore_result"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (summary.layers.isNotEmpty()) {
                        Text(stringResource(Res.string.backup_restore_result_layers, backupLayerNames(summary.layers.keys)))
                    }
                    if (summary.degraded.isNotEmpty() || summary.skipped.isNotEmpty()) {
                        Text(stringResource(Res.string.backup_restore_result_attention), style = MaterialTheme.typography.titleSmall)
                        summary.degraded.filter { it.count > 0 }.forEach { Text(degradedText(it), style = MaterialTheme.typography.bodyMedium) }
                        if (summary.skipped.isNotEmpty()) SkippedItems(summary.skipped)
                    }
                    if (keysMissing) {
                        Text(
                            stringResource(Res.string.onboarding_restore_result_keys_missing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.infinityDomainColors.warning,
                        )
                    }
                    if (skills != null) SkillRestoreNoticeContent(skills)
                }
            }
        },
    )
}

/** 分层备份没有密钥层时，恢复只保留本机已有的密钥，结果弹窗需要提示重新填写。旧版不分层的包不判断。 */
internal fun restoreResultMissingKeys(summary: BackupResultSummary): Boolean =
    summary.layers.isNotEmpty() && BackupLayer.SECRETS !in summary.layers
