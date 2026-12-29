package com.promenar.infinity.ui.git

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.git.GitChangeGroup
import com.promenar.infinity.data.git.GitChangeKind
import com.promenar.infinity.data.git.GitChangeList
import com.promenar.infinity.data.git.GitFileChange
import com.promenar.infinity.data.git.GitInspectError
import com.promenar.infinity.data.git.GitInspectResult
import com.promenar.infinity.data.git.GitStatus
import com.promenar.infinity.data.git.GitStatusSnapshot
import org.junit.Test

class GitResourceChangesTest {
    private val renamed = GitFileChange("src/新.kt", GitChangeKind.RENAMED, oldPath = "src/旧.kt")
    private val added = GitFileChange("docs/新.kt", GitChangeKind.ADDED)
    private val removed = GitFileChange("docs/old", GitChangeKind.DELETED)
    private val modified = GitFileChange("test/新.kt", GitChangeKind.MODIFIED)
    private val untracked = GitFileChange("新.kt", GitChangeKind.ADDED)
    private val status = GitStatus(
        branch = "main", detached = false, head = "abc", unborn = false, repositoryName = "app",
        staged = GitChangeList(listOf(renamed, added, removed)),
        unstaged = GitChangeList(listOf(modified)),
        untracked = GitChangeList(listOf(untracked)),
    )

    private fun refs(value: GitStatus) =
        gitChangeRefs(GitStatusSnapshot(GitInspectResult.Success(value), readAtMillis = 1, refreshing = false))

    @Test fun `同名文件按完整路径区分且重命名仅标记新路径`() {
        assertThat(refs(status).mapValues { it.value.mark }).containsExactly(
            "src/新.kt", "R", "docs/新.kt", "A", "docs/old", "D", "test/新.kt", "M", "新.kt", "?",
        )
    }

    @Test fun `同一路径优先工作区差异且重新创建的文件显示未跟踪`() {
        val changed = status.copy(
            unstaged = GitChangeList(listOf(modified.copy(path = added.path))),
            untracked = GitChangeList(listOf(untracked.copy(path = removed.path))),
        )
        assertThat(refs(changed).getValue(added.path).group).isEqualTo(GitChangeGroup.UNSTAGED)
        assertThat(refs(changed).getValue(removed.path).group).isEqualTo(GitChangeGroup.UNTRACKED)
    }

    @Test fun `无仓库或不安全的相对路径不生成跳转`() {
        assertThat(gitChangeRefs(null)).isEmpty()
        assertThat(gitChangeRefs(GitStatusSnapshot(GitInspectResult.Failure(GitInspectError.NotRepository), 1, false))).isEmpty()
        val invalid = listOf("/src/a", "a/../b", ".git/HEAD", "a//b").map { added.copy(path = it) }
        val changes = refs(status.copy(staged = GitChangeList(invalid + renamed.copy(oldPath = "../old"))))
        assertThat(changes.keys).containsExactly(modified.path, untracked.path)
    }

    @Test fun `差异请求复核仓库分支与变更身份并采用当前行数`() {
        val ref = refs(status).getValue(renamed.path)
        assertThat(ref.resolve(status.copy(repositoryName = "other"))).isNull()
        assertThat(ref.resolve(status.copy(branch = "topic"))).isNull()
        assertThat(ref.resolve(status.copy(head = "def"))).isNull()
        assertThat(ref.resolve(status.copy(staged = GitChangeList.Empty))).isNull()
        assertThat(ref.resolve(status.copy(staged = GitChangeList(listOf(renamed.copy(oldPath = "else")))))).isNull()
        val updated = renamed.copy(addedLines = 2)
        assertThat(ref.resolve(status.copy(staged = GitChangeList(listOf(updated))))).isEqualTo(updated)
    }

    @Test fun `仅能定位仍在工作区的变更且定位重命名新路径`() {
        val state = GitPanelUiState(
            status = GitLoad.Ready(status),
            detail = GitPanelDetail.Change(GitChangeGroup.STAGED, renamed, GitLoad.Loading),
        )
        assertThat(state.locatableChangePath()).isEqualTo(renamed.path)
        assertThat(state.copy(detail = GitPanelDetail.Change(GitChangeGroup.STAGED, removed, GitLoad.Loading)).locatableChangePath()).isNull()
        assertThat(state.copy(status = GitLoad.Ready(status.copy(staged = GitChangeList.Empty))).locatableChangePath()).isNull()
        val deleted = status.copy(unstaged = GitChangeList(listOf(removed.copy(path = renamed.path))))
        assertThat(state.copy(status = GitLoad.Ready(deleted)).locatableChangePath()).isNull()
    }
}
