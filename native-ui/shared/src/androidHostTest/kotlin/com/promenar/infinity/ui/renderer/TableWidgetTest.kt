package com.promenar.infinity.ui.renderer

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.INLINE_CODE_PADDING_ALTERNATE_TEXT
import com.promenar.infinity.ui.common.INLINE_CODE_PADDING_ID
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.jupiter.api.Test

class TableWidgetTest {
    @Test
    fun `parses header and body cell semantics from the GFM table AST`() {
        val markdown = """
            | Model | Context | Status |
            |---|---:|:---:|
            | DeepSeek V4 | 64K | Ready |
            | MiniMax M3 | 128K | Preview |
        """.trimIndent()
        val tableNode = MarkdownParser(GFMFlavourDescriptor())
            .buildMarkdownTreeFromString(markdown)
            .children
            .single { it.type == GFMElementTypes.TABLE }

        val table = parseMarkdownTable(markdown, tableNode)

        assertThat(table).isNotNull()
        assertThat(table!!.headerCells).containsExactly("Model", "Context", "Status").inOrder()
        assertThat(table.rows).containsExactly(
            listOf("DeepSeek V4", "64K", "Ready"),
            listOf("MiniMax M3", "128K", "Preview"),
        ).inOrder()
        assertThat(table.headerNodes).hasSize(3)
        assertThat(table.rowNodes.map { it.size }).containsExactly(3, 3)
    }

    @Test
    fun `column widths follow the widest cell and stay within bounds`() {
        val table = ParsedTable(
            headerCells = listOf("ID", "说明", "长文本"),
            rows = listOf(
                listOf("1", "短", "x".repeat(200)),
                listOf("22", "稍长一些的说明", ""),
            ),
        )
        // 假定每个字符 8dp，便于验证取最宽单元格、加 24dp 内边距并夹在上下限之间。
        val widths = tableColumnWidths(table) { column, row ->
            val text = if (row < 0) table.headerCells[column] else table.rows[row][column]
            (text.length * 8).dp
        }

        assertThat(widths[0]).isEqualTo(TableMinColumnWidth)
        assertThat(widths[1]).isEqualTo((7 * 8 + 24).dp)
        assertThat(widths[2]).isEqualTo(TableMaxColumnWidth)
    }

    @Test
    fun `rejects non table AST nodes`() {
        val markdown = "ordinary paragraph"
        val paragraph = MarkdownParser(GFMFlavourDescriptor())
            .buildMarkdownTreeFromString(markdown)
            .children
            .single()

        assertThat(parseMarkdownTable(markdown, paragraph)).isNull()
    }

    @Test
    fun `inline content placeholders are removed while styles stay on the remaining text`() {
        val styled = buildAnnotatedString {
            append("支持 ")
            appendInlineContent(INLINE_CODE_PADDING_ID, INLINE_CODE_PADDING_ALTERNATE_TEXT)
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("tool_call") }
            appendInlineContent("library-placeholder")
            append(" 原文\uFFFD")
        }

        val cleaned = styled.withoutInlineContentPlaceholders()

        assertThat(cleaned.text).isEqualTo("支持 tool_call 原文\uFFFD")
        val bold = cleaned.spanStyles.single()
        assertThat(cleaned.text.substring(bold.start, bold.end)).isEqualTo("tool_call")
    }

    @Test
    fun `table cell converts workspace and remote images to clickable links and blocks unsafe schemes`() {
        val markdown = """
            | 段 1 | 远程 | 拦截 |
            |---|---|---|
            | ![红苹果](/workspace/media/2026-11-22/apple.png) | ![](https://example.com/pic.png) | ![非法](file:///etc/passwd) |
        """.trimIndent()
        val tableNode = MarkdownParser(GFMFlavourDescriptor())
            .buildMarkdownTreeFromString(markdown)
            .children
            .single { it.type == GFMElementTypes.TABLE }
        val table = parseMarkdownTable(markdown, tableNode)!!
        val rowNodes = table.rowNodes.single()

        fun renderCell(col: Int) = buildTableCellAnnotatedString(
            source = table.source,
            node = rowNodes[col],
            fallback = table.rows.single()[col],
        ) { src, nodes ->
            AnnotatedString(nodes.joinToString("") { src.substring(it.startOffset, it.endOffset) })
        }

        val c0 = renderCell(0)
        assertThat(c0.text).isEqualTo("红苹果")
        val link0 = c0.getLinkAnnotations(0, c0.length).single().item as LinkAnnotation.Url
        assertThat(link0.url).isEqualTo("/workspace/media/2026-11-22/apple.png")

        val c1 = renderCell(1)
        assertThat(c1.text).isEqualTo("pic.png")
        val link1 = c1.getLinkAnnotations(0, c1.length).single().item as LinkAnnotation.Url
        assertThat(link1.url).isEqualTo("https://example.com/pic.png")

        val c2 = renderCell(2)
        assertThat(c2.text).isEqualTo("非法")
        assertThat(c2.getLinkAnnotations(0, c2.length)).isEmpty()
    }

    @Test
    fun `TableColumnWidthsCache 命中复用列宽并在字号字族密度或宽度样式变化时区分缓存键`() {
        val cache = TableColumnWidthsCache(maxEntries = 2)
        val header = listOf(AnnotatedString("列A"), AnnotatedString("列B"))
        val rows = listOf(listOf(AnnotatedString("值1"), AnnotatedString("值2")))
        val baseHeader = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
        val baseBody = baseHeader
        val density1 = androidx.compose.ui.unit.Density(density = 2f, fontScale = 1f)
        val density2 = androidx.compose.ui.unit.Density(density = 3f, fontScale = 1f)

        val key1 = buildTableColumnWidthsCacheKey(
            header = header,
            rows = rows,
            alignments = emptyList(),
            headerStyleKey = baseHeader.toTableMeasureKey(),
            bodyStyleKey = baseBody.toTableMeasureKey(),
            density = density1,
            messageReading = true,
        )
        // 纯色/透明 SpanStyle 不改变文本宽度，与原键保持一致。
        val coloredRows = listOf(
            listOf(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = androidx.compose.ui.graphics.Color.Red)) { append("值1") }
                },
                AnnotatedString("值2"),
            ),
        )
        val keyColored = buildTableColumnWidthsCacheKey(
            header = header,
            rows = coloredRows,
            alignments = emptyList(),
            headerStyleKey = baseHeader.toTableMeasureKey(),
            bodyStyleKey = baseBody.toTableMeasureKey(),
            density = density1,
            messageReading = true,
        )
        assertThat(keyColored).isEqualTo(key1)

        // 加粗样式、密度或字族变化必须产生独立缓存键。
        val boldRows = listOf(
            listOf(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("值1") }
                },
                AnnotatedString("值2"),
            ),
        )
        val keyBold = buildTableColumnWidthsCacheKey(
            header = header,
            rows = boldRows,
            alignments = emptyList(),
            headerStyleKey = baseHeader.toTableMeasureKey(),
            bodyStyleKey = baseBody.toTableMeasureKey(),
            density = density1,
            messageReading = true,
        )
        val keyDensity = buildTableColumnWidthsCacheKey(
            header = header,
            rows = rows,
            alignments = emptyList(),
            headerStyleKey = baseHeader.toTableMeasureKey(),
            bodyStyleKey = baseBody.toTableMeasureKey(),
            density = density2,
            messageReading = true,
        )
        val keyMono = buildTableColumnWidthsCacheKey(
            header = header,
            rows = rows,
            alignments = emptyList(),
            headerStyleKey = baseHeader.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace).toTableMeasureKey(),
            bodyStyleKey = baseBody.toTableMeasureKey(),
            density = density1,
            messageReading = true,
        )
        assertThat(keyBold).isNotEqualTo(key1)
        assertThat(keyDensity).isNotEqualTo(key1)
        assertThat(keyMono).isNotEqualTo(key1)

        val computeCalls = java.util.concurrent.atomic.AtomicInteger(0)
        val first = cache.getOrPut(key1) {
            computeCalls.incrementAndGet()
            listOf(80.dp, 120.dp)
        }
        val second = cache.getOrPut(keyColored) {
            computeCalls.incrementAndGet()
            listOf(99.dp, 99.dp)
        }
        assertThat(second).isSameInstanceAs(first)
        assertThat(computeCalls.get()).isEqualTo(1)

        cache.getOrPut(keyBold) { listOf(90.dp, 120.dp) }
        cache.getOrPut(keyDensity) { listOf(84.dp, 124.dp) }
        assertThat(cache.size()).isEqualTo(2)
    }
}
