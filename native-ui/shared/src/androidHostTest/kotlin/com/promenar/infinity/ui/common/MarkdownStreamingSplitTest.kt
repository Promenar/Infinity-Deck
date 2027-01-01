package com.promenar.infinity.ui.common

import org.intellij.markdown.MarkdownElementTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MarkdownStreamingSplitTest {

    @Test
    fun `顶层空行切分稳定前缀并在尾部增长时保持前缀完全不变`() {
        val base = "第一段正文。\n\n## 二级标题\n\n正在流式吐出的段落"
        val grown = "$base，继续追加更多字符。"

        val split1 = splitStreamingMarkdownPrefix(base)
        val split2 = splitStreamingMarkdownPrefix(grown)

        assertNotNull(split1)
        assertNotNull(split2)
        assertEquals("第一段正文。\n\n## 二级标题", split1!!.prefix)
        assertEquals("\n\n", split1.separator)
        assertEquals("正在流式吐出的段落", split1.suffix)
        assertEquals(split1.prefix, split2!!.prefix)
        assertEquals(split1.suffixStartOffset, split2.suffixStartOffset)
        assertEquals("正在流式吐出的段落，继续追加更多字符。", split2.suffix)
    }

    @Test
    fun `围栏代码块内部空行绝不切分 闭合后恢复切分`() {
        val insideBacktickFence = "```kotlin\nval a = 1\n\nval b = 2\n```"
        assertNull(splitStreamingMarkdownPrefix(insideBacktickFence))

        val insideTildeFence = "~~~python\nx = 1\n\ny = 2\n~~~"
        assertNull(splitStreamingMarkdownPrefix(insideTildeFence))

        val nestedFence = "````markdown\n```kotlin\nval a = 1\n```\n\n仍在四反引号围栏内\n````"
        assertNull(splitStreamingMarkdownPrefix(nestedFence))

        val afterClosedFence = "```kotlin\nval a = 1\n\nval b = 2\n```\n\n后续普通段落"
        val split = splitStreamingMarkdownPrefix(afterClosedFence)
        assertNotNull(split)
        assertEquals("```kotlin\nval a = 1\n\nval b = 2\n```", split!!.prefix)
        assertEquals("后续普通段落", split.suffix)
    }

    @Test
    fun `块级公式内部空行不切分 行内代码中的定界符不误拦截`() {
        val insideDollarMath = "$$\na = 1\n\nb = 2\n$$"
        assertNull(splitStreamingMarkdownPrefix(insideDollarMath))

        val insideBracketMath = "\\[\na = 1\n\nb = 2\n\\]"
        assertNull(splitStreamingMarkdownPrefix(insideBracketMath))

        val inlineCodeDelimiter = "这里讨论 `\\[` 与 `$$` 写法。\n\n下一段正文"
        val split = splitStreamingMarkdownPrefix(inlineCodeDelimiter)
        assertNotNull(split)
        assertEquals("这里讨论 `\\[` 与 `$$` 写法。", split!!.prefix)
        assertEquals("下一段正文", split.suffix)
    }

    @Test
    fun `严防 CommonMark 松散列表 同类标记或缩进续行与半截标记均不切分`() {
        assertNull(splitStreamingMarkdownPrefix("- 第一项\n\n- 第二项"))
        assertNull(splitStreamingMarkdownPrefix("- 第一项\n\n  同项续段"))
        assertNull(splitStreamingMarkdownPrefix("- 第一项\n\n-"))
        assertNull(splitStreamingMarkdownPrefix("1. 第一项\n\n2. 第二项"))
        assertNull(splitStreamingMarkdownPrefix("1. 第一项\n\n2"))
        assertNull(splitStreamingMarkdownPrefix("1. 第一项\n\n2."))
        assertNull(splitStreamingMarkdownPrefix("1) 第一项\n\n2) 第二项"))
        assertNull(splitStreamingMarkdownPrefix("- 第一项\n\n  缩进续段\n\n- 第二项"))
    }

    @Test
    fun `列表被非同类列表或顶层普通段落明确终结后允许切分`() {
        val closedByParagraph = "- 第一项\n- 第二项\n\n普通总结段落"
        val splitPara = splitStreamingMarkdownPrefix(closedByParagraph)
        assertNotNull(splitPara)
        assertEquals("- 第一项\n- 第二项", splitPara!!.prefix)
        assertEquals("普通总结段落", splitPara.suffix)

        val closedByDifferentBullet = "- 第一项\n\n* 另一组列表"
        val splitBullet = splitStreamingMarkdownPrefix(closedByDifferentBullet)
        assertNotNull(splitBullet)
        assertEquals("- 第一项", splitBullet!!.prefix)
        assertEquals("* 另一组列表", splitBullet.suffix)

        val closedByDifferentOrdered = "1. 第一项\n\n2) 另一组编号"
        val splitOrdered = splitStreamingMarkdownPrefix(closedByDifferentOrdered)
        assertNotNull(splitOrdered)
        assertEquals("1. 第一项", splitOrdered!!.prefix)
        assertEquals("2) 另一组编号", splitOrdered.suffix)
    }

    @Test
    fun `引用块 表格与缩进代码块延续时不切分 终结后允许切分`() {
        assertNull(splitStreamingMarkdownPrefix("> 引用一\n\n> 引用二"))
        assertNull(splitStreamingMarkdownPrefix("| A | B |\n| --- | --- |\n| 1 | 2 |\n\n| 3 | 4 |"))
        assertNull(splitStreamingMarkdownPrefix("    code line 1\n\n    code line 2"))

        val closedQuote = "> 引用一\n\n正常正文"
        val split = splitStreamingMarkdownPrefix(closedQuote)
        assertNotNull(split)
        assertEquals("> 引用一", split!!.prefix)
        assertEquals("正常正文", split.suffix)
    }

    @Test
    fun `全文含引用链接或脚注定义时整段放弃切分`() {
        val withLinkRef = "参见 [文档][doc]。\n\n正文第二段。\n\n[doc]: https://example.com"
        assertNull(splitStreamingMarkdownPrefix(withLinkRef))

        val withFootnote = "说明[^1]。\n\n正文第二段。\n\n[^1]: 脚注内容"
        assertNull(splitStreamingMarkdownPrefix(withFootnote))

        // 末尾刚出现未闭合的 `[` 行可能是流式中的引用定义起点，保守不切分。
        val pendingRefStart = "参见 [文档][doc]。\n\n[doc"
        assertNull(splitStreamingMarkdownPrefix(pendingRefStart))
    }

    @Test
    fun `前后缀衔接间距严格复用 markdownReadingGap 而非固定 16dp`() {
        val headingToPara = streamingSplitSeamGap(
            prefixLastSegment = ContentSegment.Markdown("## 标题"),
            suffixFirstSegment = ContentSegment.Markdown("正文"),
            prefixLastBlockType = lastMarkdownBlockType("## 标题"),
            suffixFirstBlockType = firstMarkdownBlockType("正文"),
            compactSpacing = false,
            message = false,
        )
        assertEquals(
            markdownReadingGap(MarkdownElementTypes.ATX_2, MarkdownElementTypes.PARAGRAPH, compact = false, message = false),
            headingToPara,
        )
        assertEquals(10f, headingToPara.value, 0.001f)

        val paraToHeading = streamingSplitSeamGap(
            prefixLastSegment = ContentSegment.Markdown("前段"),
            suffixFirstSegment = ContentSegment.Markdown("## 标题"),
            prefixLastBlockType = lastMarkdownBlockType("前段"),
            suffixFirstBlockType = firstMarkdownBlockType("## 标题"),
            compactSpacing = false,
            message = true,
        )
        assertEquals(
            markdownReadingGap(MarkdownElementTypes.PARAGRAPH, MarkdownElementTypes.ATX_2, compact = false, message = true),
            paraToHeading,
        )

        val listToPara = streamingSplitSeamGap(
            prefixLastSegment = ContentSegment.Markdown("- 列表项"),
            suffixFirstSegment = ContentSegment.Markdown("正文"),
            prefixLastBlockType = lastMarkdownBlockType("- 列表项"),
            suffixFirstBlockType = firstMarkdownBlockType("正文"),
            compactSpacing = false,
            message = false,
        )
        assertEquals(7f, listToPara.value, 0.001f)
    }

    @Test
    fun `流式切片的 reveal 精确映射前后缀 sourceOffset 与渐显区间`() {
        val full = "## 标题\n\n**加粗"
        val split = splitStreamingMarkdownPrefix(full)!!
        val rawReveal = StreamRevealFrame(
            text = full,
            nowNanos = 100L,
            recentRanges = listOf(StreamRevealRange(split.suffixStartOffset + 2, full.length, 90L)),
            sourceText = full,
        )

        val prefixSlice = rawReveal.sliceForRange(0, split.prefix)
        assertEquals(split.prefix, prefixSlice.text)
        assertEquals(emptyList<StreamRevealRange>(), prefixSlice.recentRanges)

        val suffixPrepared = prepareReadingContent(split.suffix, streaming = true, message = false)
        val suffixSlice = rawReveal.sliceForRange(split.suffixStartOffset, split.suffix)
        val suffixRevealed = suffixPrepared.reveal(suffixSlice)
        assertEquals("**加粗**", suffixRevealed.text)
        assertEquals(1, suffixRevealed.recentRanges.size)
        assertEquals(2, suffixRevealed.recentRanges.single().start)
        assertEquals(4, suffixRevealed.recentRanges.single().end)
    }
}
