package com.promenar.infinity.ui.git

import androidx.compose.runtime.Immutable
import com.promenar.infinity.data.git.GitChangeGroup
import com.promenar.infinity.data.git.GitChangeKind
import com.promenar.infinity.data.git.GitFileChange
import com.promenar.infinity.data.git.GitInspectResult
import com.promenar.infinity.data.git.GitPaths
import com.promenar.infinity.data.git.GitStatus
import com.promenar.infinity.data.git.GitStatusSnapshot

/** 仅保留一次跳转需要的身份信息。宿主按会话与工作区隔离这些引用。 */
@Immutable
@ConsistentCopyVisibility
data class GitChangeRef internal constructor(
    val group: GitChangeGroup,
    val change: GitFileChange,
    private val repositoryName: String?,
    private val branch: String?,
    private val head: String?,
) {
    val path: String get() = change.path
    val mark: String get() = change.kind.mark(group == GitChangeGroup.UNTRACKED)

    /** 允许刷新行数，但不将旧请求转给另一条同名变更。 */
    internal fun resolve(status: GitStatus): GitFileChange? {
        if (repositoryName != status.repositoryName || branch != status.branch || head != status.head) return null
        return status.currentChange(group, change)
    }
}

internal fun GitChangeKind.mark(untracked: Boolean): String = if (untracked) "?" else when (this) {
    GitChangeKind.ADDED -> "A"
    GitChangeKind.MODIFIED -> "M"
    GitChangeKind.DELETED -> "D"
    GitChangeKind.RENAMED -> "R"
}

/** 使用完整仓库相对路径。工作区变更覆盖同名的索引变更，含暂存删除后原地重建的文件。 */
fun gitChangeRefs(snapshot: GitStatusSnapshot?): Map<String, GitChangeRef> {
    val status = (snapshot?.result as? GitInspectResult.Success)?.value ?: return emptyMap()
    return buildMap {
        for (group in listOf(GitChangeGroup.STAGED, GitChangeGroup.UNSTAGED, GitChangeGroup.UNTRACKED)) {
            for (change in status.group(group).entries) {
                if (!change.hasSafePaths()) continue
                put(change.path, GitChangeRef(group, change, status.repositoryName, status.branch, status.head))
            }
        }
    }
}

private fun GitFileChange.hasSafePaths(): Boolean =
    GitPaths.isSafe(path) && (oldPath == null || GitPaths.isSafe(oldPath))

private fun GitStatus.currentChange(group: GitChangeGroup, change: GitFileChange): GitFileChange? =
    this.group(group).entries.firstOrNull {
        it.path == change.path && it.kind == change.kind && it.oldPath == change.oldPath && it.hasSafePaths()
    }

/** 历史提交和删除项没有可保证存在的工作区目标。 */
internal fun GitPanelUiState.locatableChangePath(): String? {
    val item = detail as? GitPanelDetail.Change ?: return null
    if (item.change.kind == GitChangeKind.DELETED) return null
    val current = (status as? GitLoad.Ready)?.value ?: return null
    val path = current.currentChange(item.group, item.change)?.path ?: return null
    if (item.group == GitChangeGroup.STAGED) {
        val missing = current.unstaged.entries.any {
            (it.path == path && it.kind == GitChangeKind.DELETED) || (it.oldPath == path && it.kind == GitChangeKind.RENAMED)
        }
        if (missing) return null
    }
    return path
}
