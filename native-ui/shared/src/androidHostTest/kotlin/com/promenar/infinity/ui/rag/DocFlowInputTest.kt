package com.promenar.infinity.ui.rag

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DocFlowInputTest {
    @Test
    fun `逻辑行接受三种行尾和末尾空行，偏移按 UTF16 计`() {
        val lines = DocSourceLines("𠀀海\r\n甲\r乙\n")
        assertThat(lines.starts.asList()).containsExactly(0, 5, 7, 9).inOrder()
        assertThat((0..9).map { lines.lineAt(it) })
            .containsExactly(0, 0, 0, 0, 0, 1, 1, 2, 2, 3).inOrder()
        assertThat(DocSourceLines("").starts.asList()).containsExactly(0)
        assertThat(DocSourceLines("A".repeat(16_384)).starts.asList()).containsExactly(0)
    }

    @Test
    fun `一段双向选区可跨越多个逻辑行边界且保留按下端`() {
        val text = List(2_000) { "甲$it" }.joinToString("\n")
        val lines = DocSourceLines(text)
        val origin = lines.starts[94]
        val input = TextFieldValue(text, TextRange(origin, lines.starts[100]))
        val extended = input.dragDocSelection(lines.starts[152])
        assertThat(extended.selection.start).isEqualTo(origin)
        assertThat(extended.selection.end).isEqualTo(lines.starts[152])
        val reverse = extended.dragDocSelection(lines.starts[32])
        assertThat(reverse.selection.start).isEqualTo(origin)
        assertThat(reverse.selection.end).isEqualTo(lines.starts[32])
        assertThat(reverse.text).isEqualTo(text)
        assertThat(reverse.dragDocSelection(-1).selection.end).isEqualTo(0)
        assertThat(reverse.dragDocSelection(text.length + 1).selection.end).isEqualTo(text.length)
    }

    @Test
    fun `边缘继续拖动不能覆盖输入法组合区，不能切开代理对`() {
        val input = TextFieldValue("前𠀀后", TextRange(0, 1))
        assertThat(input.dragDocSelection(2).selection.end).isNotEqualTo(2)
        val composing = input.copy(composition = TextRange(1, 3))
        assertThat(composing.dragDocSelection(4)).isSameInstanceAs(composing)
    }

    @Test
    fun `滚动速度只在视口边缘产生并对越界距离限幅`() {
        assertThat(docSelectionVelocity(100f, 400f, 32f)).isEqualTo(0f)
        assertThat(docSelectionVelocity(399f, 400f, 32f)).isGreaterThan(0f)
        assertThat(docSelectionVelocity(1f, 400f, 32f)).isLessThan(0f)
        assertThat(docSelectionVelocity(-90f, 400f, 32f)).isEqualTo(-1f)
        assertThat(docSelectionVelocity(900f, 400f, 32f)).isEqualTo(1f)
    }
}
