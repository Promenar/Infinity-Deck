package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CommandSearchTest {
    @Test fun `空输入限制历史数量但查询匹配全部会话及面板`() {
        val chats = (1..64).map { n ->
            QuickItem("chat:$n", "旅行日记 $n", if (n == 61) "写作助手" else "助手", QuickKind.Chat)
        }
        val files = QuickItem("panel:files", "文件", "当前会话", QuickKind.Panel, "files")
        val items = chats + files
        assertThat(searchCommands(items, "   ")).containsExactlyElementsIn(chats.take(4) + files).inOrder()
        assertThat(searchCommands(items, "旅行日记")).hasSize(64)
        assertThat(searchCommands(items, "写作   61")).containsExactly(chats[60])
        assertThat(searchCommands(items, "FILES")).containsExactly(files)
    }

    @Test fun `筛选后按标识定位且方向键可循环`() {
        val room = QuickItem("room", "沿江", "剧场", QuickKind.Room)
        val chat = QuickItem("chat", "沿江而行", "作者", QuickKind.Chat)
        val matches = searchCommands(listOf(chat, room), "沿江")
        assertThat(selectedCommandIndex(matches, room.id)).isEqualTo(0)
        assertThat(selectedCommandIndex(matches, chat.id)).isEqualTo(1)
        assertThat(nextCommandIndex(0, -1, matches.size)).isEqualTo(1)
        assertThat(nextCommandIndex(1, 1, matches.size)).isEqualTo(0)
        assertThat(nextCommandIndex(0, 1, 0)).isEqualTo(-1)
    }

    @Test fun `数字快捷键在面板停用后仍指向原功能`() {
        assertThat(shortcutPanel(3)).isEqualTo("canvas")
        assertThat(shortcutPanel(6)).isEqualTo("terminal")
        assertThat(shortcutPanel(-1)).isNull()
        assertThat(shortcutPanel(7)).isNull()
    }
}
