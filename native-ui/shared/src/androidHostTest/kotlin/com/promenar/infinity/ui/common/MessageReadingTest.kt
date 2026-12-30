package com.promenar.infinity.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.promenar.infinity.ui.renderer.infinityMarkdownBodyStyle
import com.promenar.infinity.ui.renderer.infinityMarkdownHeadingStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessageReadingTest {
    @Test
    fun `正文与各级标题保留自选字族并按会话字号缩放`() {
        for (size in listOf(10, 15, 18)) {
            val body = infinityMarkdownBodyStyle(size).messageBodyStyle(size, FontFamily.Serif)
            assertEquals(FontFamily.Serif, body.fontFamily)
            assertEquals(size * 1.025f, body.fontSize.value, 0.001f)
            assertEquals(body.fontSize.value * 1.66f, body.lineHeight.value, 0.001f)
            for (level in 1..6) {
                val base = infinityMarkdownHeadingStyle(level, size)
                val heading = base.messageHeadingStyle(size, level, FontFamily.Serif)
                assertEquals(FontFamily.Serif, heading.fontFamily)
                val ratio = when (level) { 1 -> 1.43f; 2 -> 1.2f; else -> 1.06f }
                assertEquals(size * ratio, heading.fontSize.value, 0.001f)
                assertEquals(size * ratio * 1.4f, heading.lineHeight.value, 0.001f)
                assertEquals(base.fontFamily, base.messageHeadingStyle(size, level, null).fontFamily)
            }
        }
    }

    @Test
    fun `新字光影随放出年龄衰减且不影响其它文档`() {
        val first = readingRevealRange(4, 6, 0L, message = true, accent = Color.Blue)
        assertEquals(0.544f, first.alpha, 0.001f)
        assertEquals(1f, first.tint, 0.001f)
        assertEquals(6.4f, first.shadow?.blurRadius ?: 0f, 0.001f)
        val half = readingRevealRange(4, 6, StreamRevealFadeNanos / 2, message = true, accent = Color.Blue)
        assertEquals(0.7071f, half.tint, 0.001f)
        val end = readingRevealRange(4, 6, StreamRevealFadeNanos, message = true, accent = Color.Blue)
        assertNull(end.shadow)
        assertEquals(1f, end.alpha, 0.001f)
        assertEquals(0f, end.tint, 0.001f)
        val plain = readingRevealRange(4, 6, 0L, message = false, accent = Color.Blue)
        assertEquals(0.2f, plain.alpha, 0.001f)
        assertNull(plain.shadow)
    }

    @Test
    fun `只暂缓未成形的结构而保留普通代码与链接正文`() {
        assertEquals("前文\n\n", stableMessagePrefix("前文\n\n| 地点 | 人数 |\n| ---"))
        assertEquals("前文\n", stableMessagePrefix("前文\n```echarts\n{}"))
        assertEquals("前文\n", stableMessagePrefix("前文\n![图片](workspace:/"))
        assertEquals("`a[b`", stableMessagePrefix("`a[b`"))
        val code = "```kt\nval x = a[3"
        assertEquals(code, stableMessagePrefix(code))
        val complete = "[站点](https://example.org)"
        assertEquals(complete, stableMessagePrefix(complete))
    }

    @Test
    fun `逐字输入表格保持可见前缀单调增长`() {
        val source = "说明\n\n| 名称 | 数量 |\n|:---|---:|\n| 甲 | 2 |\n| 乙 | 3 |\n"
        var previous = ""
        for (i in 1..source.length) {
            val visible = stableMessagePrefix(source.take(i))
            org.junit.Assert.assertTrue("回撤位置 $i", visible.startsWith(previous))
            previous = visible
        }
        assertEquals(source, previous)
    }

    @Test
    fun `编辑代码保留正在输入的媒体地址和未闭合图表`() {
        val code = "```kt\nval a = 1\n```\n\n"
        for (suffix in listOf("![图片](workspace:/", "```echarts\n{")) {
            val raw = code + suffix
            val prepared = prepareReadingContent(raw, streaming = true, message = true)
            assertEquals(raw, prepared.source)
            assertEquals(code.replace("1", "2") + suffix, replaceCodeInMarkdown(prepared.source, "kt", "val a = 1", "val a = 2"))
            assertEquals(prepareMarkdownForRendering(code, true), prepared.text)
            assertEquals(prepareMarkdownForRendering(raw, false), prepareReadingContent(raw, false, true).text)
        }
    }

    @Test
    fun `大字下宽表预留完整引号宽度`() {
        assertEquals(48f, messageNestedInset(15, 1f).value, 0.001f)
        assertEquals(52.4f, messageNestedInset(18, 2f).value, 0.001f)
    }
}
