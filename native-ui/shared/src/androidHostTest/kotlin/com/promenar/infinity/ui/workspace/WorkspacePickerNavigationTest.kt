package com.promenar.infinity.ui.workspace

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.FolderCrumb
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import java.io.File
import org.junit.Test

/** 选择器面包屑与单行位置文本：深层目录保留当前目录可见，点击面包屑回到对应层级。 */
class WorkspacePickerNavigationTest {
    private val volume = File("/storage/emulated/0")
    private val deep = WorkspacePickerPage.Shared(volume, File(volume, "Documents/Projects/thesis"))

    @Test fun `共享卷下的路径段逐级转为面包屑`() {
        val crumbs = deep.crumbs({ "共享存储" }, "项目")
        assertThat(crumbs.map { it.name }).containsExactly("共享存储", "Documents", "Projects", "thesis").inOrder()
        assertThat(crumbs.last().id).isEqualTo("/storage/emulated/0/Documents/Projects/thesis")
        assertThat(WorkspacePickerPage.Projects.crumbs({ "" }, "项目").map { it.name }).containsExactly("项目")
    }

    @Test fun `深层面包屑折叠为首级、省略号与当前目录，省略号指向上一级`() {
        val shown = deep.crumbs({ "共享存储" }, "项目").collapsedForDisplay()
        assertThat(shown.map { it.name }).containsExactly("共享存储", "…", "thesis").inOrder()
        assertThat(deep.navigateToCrumb(shown[1].id)).isEqualTo(deep.copy(path = File(volume, "Documents/Projects")))
        val shallow = listOf(FolderCrumb("a", "a"), FolderCrumb("b", "b"), FolderCrumb("c", "c"))
        assertThat(shallow.collapsedForDisplay()).isEqualTo(shallow)
    }

    @Test fun `点击面包屑回到对应层级，根级与卷外路径不越界`() {
        assertThat(deep.navigateToCrumb(null)).isEqualTo(WorkspacePickerPage.Home)
        assertThat(deep.navigateToCrumb(volume.path)).isEqualTo(deep.copy(path = volume))
        assertThat(deep.navigateToCrumb("/data/user/0")).isEqualTo(deep)
        assertThat(WorkspacePickerPage.Projects.navigateToCrumb("projects")).isEqualTo(WorkspacePickerPage.Projects)
        assertThat(deep.parent()).isEqualTo(deep.copy(path = File(volume, "Documents/Projects")))
        assertThat(deep.copy(path = volume).parent()).isEqualTo(WorkspacePickerPage.Home)
    }

    @Test fun `深层共享路径只保留最后两级`() {
        assertThat(compactSharedPath("/storage/emulated/0/Documents/Projects/thesis/system")).isEqualTo("…/thesis/system")
        assertThat(compactSharedPath("/storage/emulated/0")).isEqualTo("/storage/emulated/0")
    }

    @Test fun `Linux 目录按路径段转为面包屑、层级与返回落点`() {
        val root = WorkspacePickerPage.Linux(null)
        val home = WorkspacePickerPage.Linux("/home")
        val code = WorkspacePickerPage.Linux("/home/alice/code")
        assertThat(root.depth).isEqualTo(1)
        assertThat(home.depth).isEqualTo(2)
        assertThat(code.depth).isEqualTo(4)

        val crumbs = code.crumbs({ "" }, "项目", "Linux")
        assertThat(crumbs.map { it.name }).containsExactly("Linux", "home", "alice", "code").inOrder()
        assertThat(code.navigateToCrumb(crumbs[0].id)).isEqualTo(root)
        assertThat(code.navigateToCrumb(crumbs[2].id)).isEqualTo(WorkspacePickerPage.Linux("/home/alice"))
        assertThat(code.navigateToCrumb(null)).isEqualTo(WorkspacePickerPage.Home)

        // 起点目录的上一级回到起点列表，不进入不可选的 `/`。
        assertThat(code.parent()).isEqualTo(WorkspacePickerPage.Linux("/home/alice"))
        assertThat(home.parent()).isEqualTo(root)
        assertThat(root.parent()).isEqualTo(WorkspacePickerPage.Home)
    }

    @Test fun `归档入口仅纳入保留项目并保留原名和顺序`() {
        fun entry(id: String, location: String, kind: String = WorkspaceEntity.KIND_PROJECT) =
            WorkspaceEntity(id, kind, "标题-$id", location, 1L)
        val ordinary = entry("p", "session-demo")
        val first = entry("a", "session-20261126-0951")
        val last = entry("b", "session-20261126-0951-2")
        val local = entry("disk", "/Documents/session-20261126", WorkspaceEntity.KIND_SHARED)
        val state = WorkspacePickerUiState(registered = listOf(first, ordinary, local, last), currentWorkspaceId = "b")
        assertThat(state.archives).containsExactly(first, last).inOrder()
        assertThat(state.projects).containsExactly(ordinary)
        assertThat(state.currentArchive?.displayName).isEqualTo("标题-b")
        assertThat(state.copy(registered = listOf(ordinary)).archives).isEmpty()
        assertThat(state.copy(sharedOnly = true).archives).isEmpty()
        val folders = listOf(first.location, ordinary.location, "session-20261024-0809").map { WorkspacePickerFolder(it, File(it)) }
        val projects = state.copy(page = WorkspacePickerPage.Projects, folders = folders)
        assertThat(projects.visibleFolders).containsExactly(folders[1], folders[2]).inOrder()
        assertThat(projects.copy(page = deep).visibleFolders).containsExactlyElementsIn(folders).inOrder()
    }

    @Test fun `归档页返回选择器首页且只允许选择未锁定的目录`() {
        val page = WorkspacePickerPage.Archived
        assertThat(page.depth).isEqualTo(1)
        assertThat(page.parent()).isEqualTo(WorkspacePickerPage.Home)
        assertThat(page.navigateToCrumb(null)).isEqualTo(WorkspacePickerPage.Home)
        assertThat(page.crumbs({ "" }, "共享", "Linux", "归档工作区").single().name).isEqualTo("归档工作区")
        val state = WorkspacePickerUiState(page = page, switchLocked = true)
        assertThat(state.pickable()).isFalse()
        assertThat(state.pickable(selected = true)).isTrue()
        assertThat(state.copy(busy = true).pickable(selected = true)).isFalse()
    }
}
