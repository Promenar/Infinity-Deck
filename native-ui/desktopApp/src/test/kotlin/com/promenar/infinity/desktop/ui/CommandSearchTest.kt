package com.promenar.infinity.desktop.ui

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.QuickItem
import com.promenar.infinity.ui.common.QuickKind
import com.promenar.infinity.ui.common.nextCommandIndex
import com.promenar.infinity.ui.common.searchCommands
import com.promenar.infinity.ui.common.selectedCommandIndex
import org.junit.jupiter.api.Test

class CommandSearchTest {
    private val recent = (1..40).map { n ->
        QuickItem("chat:$n", "旅行手记 $n", if (n == 39) "视觉设计" else "策划", QuickKind.Chat)
    }

    @Test fun `按助手和标题跨字段查询时可以命中第五条之后的历史`() {
        assertThat(searchCommands(recent, "  视觉   39 ").map { it.id }).containsExactly("chat:39")
        assertThat(searchCommands(recent, "旅行手记").size).isEqualTo(40)
    }

    @Test fun `查询能找到旧房间和英文面板别名并把精确标题排前`() {
        val room = QuickItem("room:1", "远行", "", QuickKind.Room)
        val panel = QuickItem("panel:terminal", "终端", "", QuickKind.Panel, "Terminal")
        val all = recent + room + panel + room.copy(id = "room:2", title = "远行笔记")
        assertThat(searchCommands(all, "远行").map { it.id }).containsExactly("room:1", "room:2").inOrder()
        assertThat(searchCommands(all, "TeRmiNal").single().id).isEqualTo(panel.id)
        assertThat(searchCommands(all, "找不到的内容")).isEmpty()
    }

    @Test fun `空输入限制最近项目但保留面板和命令及不同标识的同名会话`() {
        val panels = (1..7).map { QuickItem("panel:$it", "面板 $it", "", QuickKind.Panel) }
        val command = QuickItem("new","新建","⌘N",QuickKind.Action)
        assertThat(searchCommands(recent + panels + command, " ").map { it.id })
            .containsExactlyElementsIn((recent.take(4) + panels + command).map { it.id }).inOrder()
        val same = recent.take(2).map { it.copy(title = "改版") }
        assertThat(searchCommands(same, "改版")).containsExactlyElementsIn(same).inOrder()
    }

    @Test fun `方向键循环无结果不越界且列表更新后重新核对选中标识`() {
        assertThat(nextCommandIndex(0, -1, 3)).isEqualTo(2)
        assertThat(nextCommandIndex(2, 1, 3)).isEqualTo(0)
        assertThat(nextCommandIndex(0, 1, 0)).isEqualTo(-1)
        assertThat(selectedCommandIndex(recent.reversed(), "chat:39")).isEqualTo(1)
        assertThat(selectedCommandIndex(recent, "deleted")).isEqualTo(0)
        assertThat(selectedCommandIndex(emptyList(), "deleted")).isEqualTo(-1)
    }
}
