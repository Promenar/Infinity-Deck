package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChatTurnDirectoryTest {
    private val turns = listOf(
        DirectoryTurn("a", "Alpha?", emptyList()),
        DirectoryTurn("b", "提问", listOf("首条", "长文".repeat(5000) + "aLPHa alpha")),
        DirectoryTurn("c", "Alpha", listOf("alpha", "Alpha")),
        DirectoryTurn("d", "没有命中", listOf("alp", "ha")),
    )

    @Test fun `按轮次去重且定位首个命中的回答，不跨回答拼词`() {
        val matches = searchDirectoryTurns(turns, "  ALPHA  ")
        assertThat(matches.map { it.index }).containsExactly(0, 1, 2).inOrder()
        assertThat(matches.map { it.answerIndex }).containsExactly(-1, 1, 0).inOrder()
        assertThat(matches[1].answerOffset).isEqualTo(10000)
        assertThat(matches[2].questionOffset).isEqualTo(0)
        assertThat(searchDirectoryTurns(turns, "   ")).isEmpty()
        assertThat(searchDirectoryTurns(turns, "缺失")).isEmpty()
    }

    @Test fun `截取长文保留命中内容且首尾不截断代理对`() {
        val pair = "\uD840\uDC00"
        val source = "开头" + pair + "字".repeat(10) + "CODE" + "字".repeat(254) + pair + "尾"
        val preview = directoryExcerpt(source, source.indexOf("CODE"))
        assertThat(preview).startsWith("…" + pair)
        assertThat(preview).contains("CODE")
        assertThat(preview).endsWith("…")
        assertThat(preview[preview.lastIndex - 1].isHighSurrogate()).isFalse()
        assertThat(directoryExcerpt("字".repeat(269) + pair, -1)).isEqualTo("字".repeat(269) + "…")
    }

    @Test fun `高亮按原文大小写和字面量匹配且不重叠`() {
        assertThat(directoryHighlightRanges("a.*A.*", "A.*")).containsExactly(0..2, 3..5).inOrder()
        assertThat(directoryHighlightRanges("aaaaa", "aa")).containsExactly(0..1, 2..3).inOrder()
        assertThat(directoryHighlightRanges("正文", " ")).isEmpty()
    }

    @Test fun `待处理项允许无归属并按显示轮号精确搜索`() {
        val item = DirectoryPending("p", "Review", -1)
        assertThat(item.matchesDirectoryQuery("review")).isTrue()
        assertThat(item.matchesDirectoryQuery("0")).isFalse()
        assertThat(item.copy(turnIndex = 9).matchesDirectoryQuery("10")).isTrue()
        assertThat(item.copy(turnIndex = 9).matchesDirectoryQuery("1")).isFalse()
    }

    @Test fun `命中上下跳转从无选中状态进入且首尾相接`() {
        val hits = searchDirectoryTurns(turns, "alpha")
        assertThat(hits.directoryStep(3, 1)).isEqualTo(0)
        assertThat(hits.directoryStep(3, -1)).isEqualTo(2)
        assertThat(hits.directoryStep(0, -1)).isEqualTo(2)
        assertThat(hits.directoryStep(2, 1)).isEqualTo(0)
        assertThat(hits.directoryStep(0, 1)).isEqualTo(1)
        assertThat(emptyList<DirectoryHit>().directoryStep(0, 1)).isNull()
    }
}
