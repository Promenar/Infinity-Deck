package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/** 工作区状态与切换放在会话标题下方的状态行，文件页只负责浏览文件。 */
class WorkspaceStatusLineContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun source(relativePath: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$relativePath").readText()

    @Test
    fun `顶栏状态行显示工作区并打开工作区选择器`() {
        val screen = source("chat/ChatScreen.kt")
        assertThat(screen).contains("UiTags.CHAT_WORKSPACE_LINE")
        assertThat(screen).contains("onWorkspaceStatus")
        val route = source("chat/ChatRoute.kt")
        assertThat(route).contains("AgentReachSheet(")
        assertThat(route).contains("AgentReachSheetBody(")
        assertThat(route).contains("WorkspacePickerSheet(")
        assertThat(route).contains("reachPageContent = {")
        assertThat(route).contains("if (showAgentReach && !pickingWorkspace)")
        val openStatus = route.substringAfter("onOpenWorkspaceStatus = {").substringBefore("},")
        assertThat(openStatus).contains("pickingWorkspace = true")
        assertThat(openStatus).doesNotContain("showAgentReach")
        assertThat(route).contains("pickingWorkspace = false")
        assertThat(route).contains("onOpenReach = onOpenAgentReach")
    }

    @Test
    fun `文件页不再有顶部工作区栏`() {
        val explorer = source("chat/ResourceExplorerSheet.kt") + "\n" + source("chat/ResourceExplorerSheetAndroid.kt")
        assertThat(explorer).doesNotContain("SessionWorkspaceBar")
        assertThat(explorer).doesNotContain("WorkspacePickerSheet(")
        assertThat(explorer).doesNotContain("AgentReachSheet(")
    }

    @Test
    fun `切换只在选择器中进行，可达范围面板不再提供切换`() {
        val reach = source("workspace/AgentReachSheet.kt")
        assertThat(reach).doesNotContain("workspaceSwitch")
        val picker = source("workspace/WorkspacePicker.kt")
        assertThat(picker).contains("WorkspaceSessionBar(")
    }
}
