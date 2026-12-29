package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationCapabilities
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.ui.chat.components.ResourceExplorerWorkspaceMode
import org.junit.Test

class GitResourcePathTest {
    private val workspace = FileLocation("workspace:a", FileLocationKind.PROJECT, "项目", FileLocationCapabilities(true, true, false))
    private val privateSpace = workspace.copy(id = "session:s", kind = FileLocationKind.SESSION_WORKSPACE)
    private val directory = ResourceExplorerWorkspaceMode.Directory("a", "目录", "local")

    @Test fun `仓库只匹配当前绑定位置和完整路径`() {
        val locations = listOf(privateSpace, workspace)
        val id = repositoryLocationId("s", directory, locations)
        assertThat(id).isEqualTo("workspace:a")
        assertThat(repositoryLocationId("s", ResourceExplorerWorkspaceMode.Private, locations)).isEqualTo("session:s")
        assertThat(repositoryLocationId("s", directory, listOf(privateSpace))).isNull()
        assertThat(repositoryLocationId("s", directory, listOf(workspace.copy(accessLost = true)))).isNull()
        assertThat(repositoryLocationId("s", directory, listOf(workspace.copy(kind = FileLocationKind.BRANCH_WORKTREE)))).isEqualTo(id)
        assertThat(repositoryLocationId("s", ResourceExplorerWorkspaceMode.Resolving, locations)).isNull()
        assertThat(repositoryFileRef(id, "a/base.md")).isEqualTo(FileRef("workspace:a", "/a/base.md"))
        assertThat(repositoryFileRef(id, "b/base.md")).isNotEqualTo(repositoryFileRef(id, "a/base.md"))
    }

    @Test fun `拒绝无授权位置及越界路径`() {
        assertThat(repositoryFileRef(null, "a")).isNull()
        listOf("", "..", "../a", "a/../b", "/mnt/x", "./a", "a//b", "a/").forEach {
            assertThat(repositoryFileRef(workspace.id, it)).isNull()
        }
    }
}
