package com.promenar.infinity.ui.workspace

import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.R
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.domain.workspace.PrivateWorkspaceSummary
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityConfirmDialogCard
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.CancellationException

/**
 * 删除会话确认框。会话私有空间里有文件时提供清晰三选一：
 * 默认「归档进知识库」（自动备份 + AI 全域可搜）、或「转为项目空间」（保留原目录结构、可直连新对话）、或「一并删除文件」；
 * [loadSummary] 未返回前默认归档保护，后端在空间为空时直接删除。
 */
@Composable
fun DeleteSessionDialog(
    sessionId: String,
    loadSummary: (suspend (String) -> PrivateWorkspaceSummary?)?,
    onConfirm: (retentionMode: SessionFileRetentionMode, removeWorktree: Boolean) -> Unit,
    onCancel: () -> Unit,
    /** 分支会话绑定的 worktree 分支名；有绑定时对话框询问是否一并移除。 */
    loadWorktreeBranch: (suspend (String) -> String?)? = null,
) {
    var summary by remember(sessionId) { mutableStateOf<PrivateWorkspaceSummary?>(null) }
    var worktreeBranch by remember(sessionId) { mutableStateOf<String?>(null) }
    var retentionMode by rememberSaveable(sessionId) { mutableStateOf(SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE) }
    var removeWorktree by rememberSaveable(sessionId) { mutableStateOf(false) }
    LaunchedEffect(sessionId, loadSummary) {
        summary = try {
            loadSummary?.invoke(sessionId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    LaunchedEffect(sessionId, loadWorktreeBranch) {
        worktreeBranch = try {
            loadWorktreeBranch?.invoke(sessionId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    val context = LocalContext.current
    InfinityConfirmDialog(
        title = stringResource(R.string.chat_dialog_delete_session_title),
        message = if (summary == null) stringResource(R.string.chat_dialog_delete_session_msg) else "",
        messageSegments = deleteSessionSummarySegments(context, summary),
        confirmText = stringResource(R.string.shared_btn_delete),
        onConfirm = { onConfirm(retentionMode, removeWorktree && worktreeBranch != null) },
        onCancel = onCancel,
        isDestructive = true,
        confirmButtonModifier = Modifier.testTag("delete_session_confirm"),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 360.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DeleteSessionDialogBody(
            summary = summary,
            retentionMode = retentionMode,
            onRetentionModeChange = { retentionMode = it },
            worktreeBranch = worktreeBranch,
            removeWorktree = removeWorktree,
            onRemoveWorktreeChange = { removeWorktree = it },
        )
    }
}

/** 读取会话已绑定的 worktree 分支名；没有绑定时为 null，对话框不显示移除选项。 */
fun worktreeBranchLoader(app: com.promenar.infinity.InfinityApplication): suspend (String) -> String? = { id ->
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        app.database.sessionDao().getById(id)?.takeIf { it.worktreeDirectory != null }?.worktreeBranch
    }
}

/** 删除分支会话前移除它的 worktree：Git 拒绝（例如有未提交改动）时只提示原因，会话照常删除。 */
suspend fun removeBranchWorktree(context: Context, controls: com.promenar.infinity.domain.branch.BranchControls, sessionId: String) {
    controls.removeWorktree(sessionId).onFailure { failure ->
        Toast.makeText(context, context.getString(R.string.delete_session_worktree_failed, failure.message.orEmpty()), Toast.LENGTH_LONG).show()
    }
}

/** 保留了文件时提示归档或转正位置；会话页删除后会立即返回，因此用 Toast 而不是页内提示。 */
fun announceKeptFiles(context: Context, result: SessionDeletionResult) {
    val kept = result as? SessionDeletionResult.DeletedKeepingFiles ?: return
    val text = if (kept.archivePath != null) {
        context.getString(R.string.delete_session_archived_kb, kept.displayName)
    } else {
        context.getString(R.string.delete_session_promoted_project, kept.displayName)
    }
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
}

/** 兼容旧调用与既有截图基线签名。 */
@Composable
internal fun DeleteSessionDialogContent(
    summary: PrivateWorkspaceSummary?,
    keep: Boolean,
    onKeepChange: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    worktreeBranch: String? = null,
    removeWorktree: Boolean = false,
    onRemoveWorktreeChange: (Boolean) -> Unit = {},
) {
    DeleteSessionDialogContent(
        summary = summary,
        retentionMode = if (keep) SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE else SessionFileRetentionMode.DELETE,
        onRetentionModeChange = { mode -> onKeepChange(mode != SessionFileRetentionMode.DELETE) },
        onConfirm = onConfirm,
        onCancel = onCancel,
        worktreeBranch = worktreeBranch,
        removeWorktree = removeWorktree,
        onRemoveWorktreeChange = onRemoveWorktreeChange,
    )
}

@Composable
internal fun DeleteSessionDialogContent(
    summary: PrivateWorkspaceSummary?,
    retentionMode: SessionFileRetentionMode,
    onRetentionModeChange: (SessionFileRetentionMode) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    /** 分支会话绑定的 worktree 分支名；为空时不显示移除选项。 */
    worktreeBranch: String? = null,
    removeWorktree: Boolean = false,
    onRemoveWorktreeChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    InfinityConfirmDialogCard(
        title = stringResource(R.string.chat_dialog_delete_session_title),
        message = if (summary == null) stringResource(R.string.chat_dialog_delete_session_msg) else "",
        messageSegments = deleteSessionSummarySegments(context, summary),
        confirmText = stringResource(R.string.shared_btn_delete),
        onConfirm = onConfirm,
        onCancel = onCancel,
        isDestructive = true,
        confirmButtonModifier = Modifier.testTag("delete_session_confirm"),
    ) {
        DeleteSessionDialogBody(
            summary = summary,
            retentionMode = retentionMode,
            onRetentionModeChange = onRetentionModeChange,
            worktreeBranch = worktreeBranch,
            removeWorktree = removeWorktree,
            onRemoveWorktreeChange = onRemoveWorktreeChange,
        )
    }
}

@Composable
private fun deleteSessionSummarySegments(
    context: Context,
    summary: PrivateWorkspaceSummary?,
): List<String>? = summary?.let {
    listOf(
        pluralStringResource(R.plurals.delete_session_files, it.fileCount, it.fileCount),
        Formatter.formatShortFileSize(context, it.totalBytes),
    )
}

@Composable
private fun DeleteSessionDialogBody(
    summary: PrivateWorkspaceSummary?,
    retentionMode: SessionFileRetentionMode,
    onRetentionModeChange: (SessionFileRetentionMode) -> Unit,
    worktreeBranch: String?,
    removeWorktree: Boolean,
    onRemoveWorktreeChange: (Boolean) -> Unit,
) {
    AnimatedVisibility(visible = summary != null, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RetentionOptionCard(
                selected = retentionMode == SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE,
                icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                title = stringResource(R.string.delete_session_option_archive_kb_title),
                descriptionSegments = listOf(
                    stringResource(R.string.delete_session_option_archive_kb_meta_1),
                    stringResource(R.string.delete_session_option_archive_kb_meta_2),
                ),
                destructive = false,
                onClick = { onRetentionModeChange(SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE) },
                tag = "delete_session_keep",
            )
            RetentionOptionCard(
                selected = retentionMode == SessionFileRetentionMode.PROMOTE_TO_PROJECT,
                icon = Icons.Rounded.FolderSpecial,
                title = stringResource(R.string.delete_session_option_promote_project_title),
                descriptionSegments = listOf(
                    stringResource(R.string.delete_session_option_promote_project_meta_1),
                    stringResource(R.string.delete_session_option_promote_project_meta_2),
                ),
                destructive = false,
                onClick = { onRetentionModeChange(SessionFileRetentionMode.PROMOTE_TO_PROJECT) },
                tag = "delete_session_promote_project",
            )
            RetentionOptionCard(
                selected = retentionMode == SessionFileRetentionMode.DELETE,
                icon = Icons.Rounded.DeleteOutline,
                title = stringResource(R.string.delete_session_option_drop_title),
                descriptionSegments = listOf(
                    stringResource(R.string.delete_session_option_drop_meta_1),
                    stringResource(R.string.delete_session_option_drop_meta_2),
                ),
                destructive = true,
                onClick = { onRetentionModeChange(SessionFileRetentionMode.DELETE) },
                tag = "delete_session_drop",
            )
        }
    }
    if (worktreeBranch != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .toggleable(value = removeWorktree, onValueChange = onRemoveWorktreeChange, role = Role.Checkbox)
                .testTag("delete_session_remove_worktree"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = removeWorktree, onCheckedChange = null)
            Spacer(Modifier.size(InfinitySpacing.Small))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.delete_session_remove_worktree, worktreeBranch), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.delete_session_remove_worktree_detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RetentionOptionCard(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    descriptionSegments: List<String>,
    destructive: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = if (destructive) scheme.error else scheme.primary
    val containerColor = when {
        selected && destructive -> scheme.errorContainer.copy(alpha = 0.28f)
        selected -> scheme.primaryContainer.copy(alpha = 0.28f)
        else -> scheme.surfaceContainerLow
    }
    val borderColor = if (selected) accent else scheme.outlineVariant.copy(alpha = 0.6f)
    Surface(
        shape = InfinityShapeTokens.Field,
        color = containerColor,
        border = BorderStroke(if (selected) 1.dp else 0.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected || destructive) accent else scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (destructive && selected) scheme.error else scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        segments = descriptionSegments,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) accent else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
