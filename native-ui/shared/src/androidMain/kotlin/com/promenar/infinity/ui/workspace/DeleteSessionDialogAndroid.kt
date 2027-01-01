package com.promenar.infinity.ui.workspace

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.domain.branch.BranchControls
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.domain.workspace.PrivateWorkspaceSummary
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun formatDeleteSessionFileSize(bytes: Long): String =
    Formatter.formatShortFileSize(LocalContext.current, bytes)

/** Android 兼容重载：直接接收 S3 `PrivateWorkspaceSummary` 加载器。 */
@JvmName("DeleteSessionDialogPrivateSummary")
@Composable
fun DeleteSessionDialog(
    sessionId: String,
    loadSummary: (suspend (String) -> PrivateWorkspaceSummary?)?,
    onConfirm: (retentionMode: SessionFileRetentionMode, removeWorktree: Boolean) -> Unit,
    onCancel: () -> Unit,
    loadWorktreeBranch: (suspend (String) -> String?)? = null,
) {
    val adaptedLoadSummary: (suspend (String) -> DeleteSessionFileSummary?)? = loadSummary?.let { loader ->
        { id -> loader(id)?.toDeleteSessionFileSummary() }
    }
    DeleteSessionDialog(
        sessionId = sessionId,
        loadSummary = adaptedLoadSummary,
        onConfirm = onConfirm,
        onCancel = onCancel,
        loadWorktreeBranch = loadWorktreeBranch,
    )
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
        summary = summary?.toDeleteSessionFileSummary(),
        retentionMode = if (keep) SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE else SessionFileRetentionMode.DELETE,
        onRetentionModeChange = { mode -> onKeepChange(mode != SessionFileRetentionMode.DELETE) },
        onConfirm = onConfirm,
        onCancel = onCancel,
        worktreeBranch = worktreeBranch,
        removeWorktree = removeWorktree,
        onRemoveWorktreeChange = onRemoveWorktreeChange,
    )
}

/** 读取会话已绑定的 worktree 分支名；没有绑定时为 null，对话框不显示移除选项。 */
fun worktreeBranchLoader(app: InfinityApplication): suspend (String) -> String? = { id ->
    withContext(Dispatchers.IO) {
        app.database.sessionDao().getById(id)?.takeIf { it.worktreeDirectory != null }?.worktreeBranch
    }
}

/** 删除分支会话前移除它的 worktree：Git 拒绝（例如有未提交改动）时只提示原因，会话照常删除；优先走顶部悬浮胶囊，无宿主时兜底 Toast。 */
suspend fun removeBranchWorktree(
    context: Context,
    controls: BranchControls,
    sessionId: String,
    noticeController: InfinityNoticeController? = null,
) {
    controls.removeWorktree(sessionId).onFailure { failure ->
        val text = context.getString(R.string.delete_session_worktree_failed, failure.message.orEmpty())
        if (noticeController != null) {
            noticeController.show(InfinityNoticeSeverity.WARNING, text, source = InfinityNoticeSource.CHAT)
        } else {
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
    }
}

/** 删除由视图模型完成，主窗口接收提示，避免长生命周期对象持有界面回调。 */
private val keptFileQueue = Channel<String>(Channel.BUFFERED)
internal val keptFileNotices = keptFileQueue.receiveAsFlow()

fun announceKeptFiles(
    context: Context,
    result: SessionDeletionResult,
    noticeController: InfinityNoticeController? = null,
) {
    val kept = result as? SessionDeletionResult.DeletedKeepingFiles ?: return
    val text = if (kept.archivePath != null) {
        context.getString(R.string.delete_session_archived_kb, kept.displayName)
    } else {
        context.getString(R.string.delete_session_promoted_project, kept.displayName)
    }
    if (noticeController != null) {
        noticeController.show(InfinityNoticeSeverity.INFO, text, source = InfinityNoticeSource.CHAT)
    } else {
        keptFileQueue.trySend(text)
    }
}

private fun PrivateWorkspaceSummary.toDeleteSessionFileSummary(): DeleteSessionFileSummary =
    DeleteSessionFileSummary(fileCount = fileCount, totalBytes = totalBytes)
