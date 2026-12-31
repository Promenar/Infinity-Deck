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

    @Test fun `按首个命中归组且组内保持检索排序与同名身份`() {
        val a = QuickItem("a", "读书", "甲", QuickKind.Chat)
        val b = QuickItem("a", "读", "乙", QuickKind.Room)
        val c = QuickItem("c", "读书", "丙", QuickKind.Chat)
        val d = QuickItem("d", "夜读", "丁", QuickKind.Room)
        val matches = groupedCommandMatches(listOf(a, b, c, d), "读")
        assertThat(matches).containsExactly(b, d, a, c).inOrder()
        assertThat(groupedCommandMatches(listOf(a, b), "空白")).isEmpty()
    }

    @Test fun `会话摘要支持跨词查找并截取命中附近的文本`() {
        val item = QuickItem("x", "读书", "甲", QuickKind.Chat, excerpt = "前言".repeat(90) + "\nOffline")
        assertThat(groupedCommandMatches(listOf(item), "读 off")).containsExactly(item)
        assertThat(commandExcerpt(item.excerpt, "读 off")).contains("Offline")
        assertThat(commandExcerpt(item.excerpt, "读 off")).doesNotContain("\n")
    }
}
