package com.promenar.infinity.ui.renderer

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.google.common.truth.Truth.assertThat
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.jupiter.api.Test

class MessageTableAlignmentTest {
    @Test
    fun `按每个表格自身的分隔行解析显式对齐和默认列`() {
        val source = """
            | 名称 | 金额 | 状态 | 编号 |
            | :--- | ---: | :---: | --- |
            | 甲 | 1.2 | 通过 | 123 |

            下表不带外侧竖线。

            金额 | 名称 | 状态
            ---: | --- | :---:
            3.40 | 乙 | 待核
        """.trimIndent()
        val tables = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(source)
            .children.filter { it.type == GFMElementTypes.TABLE }
            .map { requireNotNull(parseMarkdownTable(source, it)) }
        assertThat(tables).hasSize(2)
        assertThat(tables.first().alignments)
            .containsExactly(TextAlign.Start, TextAlign.End, TextAlign.Center, TextAlign.Unspecified).inOrder()
        assertThat(tables.last().alignments)
            .containsExactly(TextAlign.End, TextAlign.Unspecified, TextAlign.Center).inOrder()
    }

    @Test
    fun `仅会话右对齐列使用等宽数字且保留字体`() {
        val base = TextStyle(fontFamily = FontFamily.Serif)
        val numeric = base.tableColumnStyle(TextAlign.End, messageReading = true)
        assertThat(numeric.textAlign).isEqualTo(TextAlign.End)
        assertThat(numeric.fontFeatureSettings).isEqualTo("tnum")
        assertThat(numeric.fontFamily).isEqualTo(FontFamily.Serif)
        assertThat(base.tableColumnStyle(TextAlign.Center, messageReading = true))
            .isEqualTo(base.copy(textAlign = TextAlign.Center))
        assertThat(base.tableColumnStyle(TextAlign.Unspecified, messageReading = true)).isSameInstanceAs(base)
        assertThat(base.tableColumnStyle(TextAlign.End, messageReading = false)).isSameInstanceAs(base)
    }
}
