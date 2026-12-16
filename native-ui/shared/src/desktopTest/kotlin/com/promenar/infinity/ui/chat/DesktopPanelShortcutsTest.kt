package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DesktopPanelShortcutsTest {
    @Test fun `切换会话和旧页面退场不会误用或清除新页面的面板操作`() {
        val actions = DesktopPanelShortcuts()
        val file = DesktopPanelShortcut("file", "文件", InspectorTerminalIcon, "files")
        var opened = ""
        val old = actions.register("a", listOf(file)) { opened = "old" }
        val fresh = actions.register("a", listOf(file)) { opened = "a" }
        val b = actions.register("b", listOf(file.copy(id = "git"))) { opened = "b" }
        old()
        assertThat(actions.open(null, "file")).isFalse()
        assertThat(actions.open("b", "file")).isFalse()
        assertThat(actions.open("a", "file")).isTrue()
        assertThat(opened).isEqualTo("a")
        assertThat(actions.open("b", "git")).isTrue()
        assertThat(opened).isEqualTo("b")
        fresh()
        b()
        assertThat(actions.panelsFor("a")).isEmpty()
        assertThat(actions.open("b","git")).isFalse()
    }
}
