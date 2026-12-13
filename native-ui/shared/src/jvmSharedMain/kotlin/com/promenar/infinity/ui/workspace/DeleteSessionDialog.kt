package com.promenar.infinity.ui.workspace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_dialog_delete_session_msg
import com.promenar.infinity.resources.chat_dialog_delete_session_title
import com.promenar.infinity.resources.delete_session_files
import com.promenar.infinity.resources.delete_session_option_archive_kb_meta_1
import com.promenar.infinity.resources.delete_session_option_archive_kb_meta_2
import com.promenar.infinity.resources.delete_session_option_archive_kb_title
import com.promenar.infinity.resources.delete_session_option_drop_meta_1
import com.promenar.infinity.resources.delete_session_option_drop_meta_2
import com.promenar.infinity.resources.delete_session_option_drop_title
import com.promenar.infinity.resources.delete_session_option_promote_project_meta_1
import com.promenar.infinity.resources.delete_session_option_promote_project_meta_2
import com.promenar.infinity.resources.delete_session_option_promote_project_title
import com.promenar.infinity.resources.delete_session_remove_worktree
import com.promenar.infinity.resources.delete_session_remove_worktree_detail
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.ui.common.InfinityChoiceOptionCard
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityConfirmDialogCard
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 会话专用空间的现有文件规模（跨端视图摘要，解耦尚未上浮的 domain.workspace.PrivateWorkspaceSummary）。 */
data class DeleteSessionFileSummary(val fileCount: Int, val totalBytes: Long)

/**
 * 删除会话确认框。会话私有空间里有文件时提供清晰三选一：
 * 默认「归档进知识库」（自动备份 + AI 全域可搜）、或「转为项目空间」（保留原目录结构、可直连新对话）、或「一并删除文件」；
 * [loadSummary] 未返回前默认归档保护，后端在空间为空时直接删除。
 */
@Composable
fun DeleteSessionDialog(
    sessionId: String,
    loadSummary: (suspend (String) -> DeleteSessionFileSummary?)?,
    onConfirm: (retentionMode: SessionFileRetentionMode, removeWorktree: Boolean) -> Unit,
    onCancel: () -> Unit,
    /** 分支会话绑定的 worktree 分支名；有绑定时对话框询问是否一并移除。 */
    loadWorktreeBranch: (suspend (String) -> String?)? = null,
) {
    var summary by remember(sessionId) { mutableStateOf<DeleteSessionFileSummary?>(null) }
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
    InfinityConfirmDialog(
        title = stringResource(Res.string.chat_dialog_delete_session_title),
        message = if (summary == null) stringResource(Res.string.chat_dialog_delete_session_msg) else "",
        messageSegments = deleteSessionSummarySegments(summary),
        confirmText = stringResource(Res.string.shared_btn_delete),
        onConfirm = { onConfirm(retentionMode, removeWorktree && worktreeBranch != null) },
        onCancel = onCancel,
        isDestructive = true,
        confirmButtonModifier = Modifier.testTag("delete_session_confirm"),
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

@Composable
internal fun DeleteSessionDialogContent(
    summary: DeleteSessionFileSummary?,
    retentionMode: SessionFileRetentionMode,
    onRetentionModeChange: (SessionFileRetentionMode) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    /** 分支会话绑定的 worktree 分支名；为空时不显示移除选项。 */
    worktreeBranch: String? = null,
    removeWorktree: Boolean = false,
    onRemoveWorktreeChange: (Boolean) -> Unit = {},
) {
    InfinityConfirmDialogCard(
        title = stringResource(Res.string.chat_dialog_delete_session_title),
        message = if (summary == null) stringResource(Res.string.chat_dialog_delete_session_msg) else "",
        messageSegments = deleteSessionSummarySegments(summary),
        confirmText = stringResource(Res.string.shared_btn_delete),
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
internal expect fun formatDeleteSessionFileSize(bytes: Long): String

@Composable
private fun deleteSessionSummarySegments(
    summary: DeleteSessionFileSummary?,
): List<String>? = summary?.let {
    listOf(
        pluralStringResource(Res.plurals.delete_session_files, it.fileCount, it.fileCount),
        formatDeleteSessionFileSize(it.totalBytes),
    )
}

@Composable
private fun DeleteSessionDialogBody(
    summary: DeleteSessionFileSummary?,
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
            InfinityChoiceOptionCard(
                selected = retentionMode == SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE,
                icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                title = stringResource(Res.string.delete_session_option_archive_kb_title),
                subtitleSegments = listOf(
                    stringResource(Res.string.delete_session_option_archive_kb_meta_1),
                    stringResource(Res.string.delete_session_option_archive_kb_meta_2),
                ),
                destructive = false,
                onClick = { onRetentionModeChange(SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE) },
                tag = "delete_session_keep",
            )
            InfinityChoiceOptionCard(
                selected = retentionMode == SessionFileRetentionMode.PROMOTE_TO_PROJECT,
                icon = Icons.Rounded.FolderSpecial,
                title = stringResource(Res.string.delete_session_option_promote_project_title),
                subtitleSegments = listOf(
                    stringResource(Res.string.delete_session_option_promote_project_meta_1),
                    stringResource(Res.string.delete_session_option_promote_project_meta_2),
                ),
                destructive = false,
                onClick = { onRetentionModeChange(SessionFileRetentionMode.PROMOTE_TO_PROJECT) },
                tag = "delete_session_promote_project",
            )
            InfinityChoiceOptionCard(
                selected = retentionMode == SessionFileRetentionMode.DELETE,
                icon = Icons.Rounded.DeleteOutline,
                title = stringResource(Res.string.delete_session_option_drop_title),
                subtitleSegments = listOf(
                    stringResource(Res.string.delete_session_option_drop_meta_1),
                    stringResource(Res.string.delete_session_option_drop_meta_2),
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
                Text(stringResource(Res.string.delete_session_remove_worktree, worktreeBranch), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(Res.string.delete_session_remove_worktree_detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
