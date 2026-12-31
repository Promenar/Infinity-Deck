package com.promenar.infinity.ui.renderer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.annotator.AnnotatorSettings
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import com.promenar.infinity.ui.common.LocalMessageFontFamily
import com.promenar.infinity.ui.common.LocalMessageReading
import com.promenar.infinity.ui.media.MarkdownImageTarget
import com.promenar.infinity.ui.media.classifyMarkdownImageTarget
import com.promenar.infinity.ui.theme.InfinityShapes
import com.promenar.infinity.ui.theme.InfinityTypography
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

internal val TableMinColumnWidth = 56.dp
internal val TableMaxColumnWidth = 280.dp
private val TableCellHorizontalPadding = 12.dp
private val TableCellVerticalPadding = 10.dp

/** 表格的纯文本与原始单元格节点；节点用于渲染单元格内的行内 Markdown。 */
internal data class ParsedTable(
    val headerCells: List<String>,
    val rows: List<List<String>>,
    val source: String = "",
    val headerNodes: List<ASTNode> = emptyList(),
    val rowNodes: List<List<ASTNode>> = emptyList(),
    val alignments: List<TextAlign> = emptyList(),
)

internal fun parseMarkdownTable(content: String, node: ASTNode): ParsedTable? {
    if (node.type != GFMElementTypes.TABLE) return null
    val headerNode = node.children.find { it.type == GFMElementTypes.HEADER } ?: return null
    val headerNodes = headerNode.children.filter { it.type == GFMTokenTypes.CELL }
    if (headerNodes.isEmpty()) return null
    val rowNodes = node.children
        .filter { it.type == GFMElementTypes.ROW }
        .map { row -> row.children.filter { it.type == GFMTokenTypes.CELL } }

    fun text(cell: ASTNode) = content.substring(cell.startOffset, cell.endOffset).trim()
    // 分隔行有独立的 AST 节点。外侧竖线可省略，内部空列保留位置。
    val alignments = node.findChildOfType(GFMTokenTypes.TABLE_SEPARATOR)?.let { separator ->
        text(separator).removePrefix("|").removeSuffix("|").split('|').map { cell ->
            val rule = cell.trim()
            when {
                rule.startsWith(':') && rule.endsWith(':') -> TextAlign.Center
                rule.endsWith(':') -> TextAlign.End
                rule.startsWith(':') -> TextAlign.Start
                else -> TextAlign.Unspecified
            }
        }
    }.orEmpty()
    return ParsedTable(
        headerCells = headerNodes.map(::text),
        rows = rowNodes.map { row -> row.map(::text) },
        source = content,
        headerNodes = headerNodes,
        rowNodes = rowNodes,
        alignments = alignments,
    )
}

/**
 * 每列取最宽单元格的不换行宽度（含左右内边距），限制在 [minimum, maximum] 之间；
 * 超过上限的长单元格在列内换行。[measure] 的行号 -1 表示表头。
 */
internal fun tableColumnWidths(
    table: ParsedTable,
    minimum: Dp = TableMinColumnWidth,
    maximum: Dp = TableMaxColumnWidth,
    measure: (column: Int, row: Int) -> Dp,
): List<Dp> = table.headerCells.indices.map { column ->
    val widest = (listOf(-1) + table.rows.indices).maxOf { row -> measure(column, row) }
    (widest + TableCellHorizontalPadding * 2).coerceIn(minimum, maximum)
}

internal fun TextStyle.tableColumnStyle(alignment: TextAlign, messageReading: Boolean): TextStyle = when {
    !messageReading || alignment == TextAlign.Unspecified -> this
    alignment == TextAlign.End -> copy(textAlign = alignment, fontFeatureSettings = "tnum")
    else -> copy(textAlign = alignment)
}

internal data class TableLayout(
    val header: List<AnnotatedString>,
    val rows: List<List<AnnotatedString>>,
    val columnWidths: List<Dp>,
    val headerStyles: List<TextStyle>,
    val bodyStyles: List<TextStyle>,
) {
    val totalWidth: Dp get() = columnWidths.fold(0.dp) { sum, width -> sum + width }
}

internal data class TableTextStyleMeasureKey(
    val fontSize: TextUnit,
    val fontWeight: FontWeight?,
    val fontStyle: FontStyle?,
    val fontSynthesis: FontSynthesis?,
    val fontFamily: FontFamily?,
    val fontFeatureSettings: String?,
    val letterSpacing: TextUnit,
    val lineHeight: TextUnit,
    val textGeometricTransform: TextGeometricTransform?,
    val localeList: LocaleList?,
    val platformStyle: PlatformTextStyle?,
)

internal fun TextStyle.toTableMeasureKey(): TableTextStyleMeasureKey = TableTextStyleMeasureKey(
    fontSize = fontSize,
    fontWeight = fontWeight,
    fontStyle = fontStyle,
    fontSynthesis = fontSynthesis,
    fontFamily = fontFamily,
    fontFeatureSettings = fontFeatureSettings,
    letterSpacing = letterSpacing,
    lineHeight = lineHeight,
    textGeometricTransform = textGeometricTransform,
    localeList = localeList,
    platformStyle = platformStyle,
)

internal data class TableColumnWidthsCacheKey(
    val sigHigh: Long,
    val sigLow: Long,
    val columnCount: Int,
    val rowCount: Int,
    val alignments: List<TextAlign>,
    val headerStyleKey: TableTextStyleMeasureKey,
    val bodyStyleKey: TableTextStyleMeasureKey,
    val density: Float,
    val fontScale: Float,
    val messageReading: Boolean,
    val minColumnWidth: Dp,
    val maxColumnWidth: Dp,
)

/**
 * 线程安全的进程级有界 LRU 表格列宽测量缓存（默认 256 张表）：
 * 按单元格文本与影响宽度的排版样式指纹、列对齐、表头/正文排版度量（含字号与字族）、密度、字号缩放及列宽上下限键控，
 * 避免嵌套表格二次测量、滚动回收或重组时反复同步调用 `TextMeasurer.measure`。
 */
internal class TableColumnWidthsCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val lock = Any()
    private val entries = object : LinkedHashMap<TableColumnWidthsCacheKey, List<Dp>>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<TableColumnWidthsCacheKey, List<Dp>>?,
        ): Boolean = size > maxEntries
    }

    fun getOrPut(
        key: TableColumnWidthsCacheKey,
        compute: () -> List<Dp>,
    ): List<Dp> {
        synchronized(lock) {
            entries[key]?.let { return it }
        }
        val measured = compute()
        synchronized(lock) {
            entries[key]?.let { return it }
            entries[key] = measured
        }
        return measured
    }

    fun clear() = synchronized(lock) { entries.clear() }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 256
        val shared = TableColumnWidthsCache()
    }
}

internal fun buildTableColumnWidthsCacheKey(
    header: List<AnnotatedString>,
    rows: List<List<AnnotatedString>>,
    alignments: List<TextAlign>,
    headerStyleKey: TableTextStyleMeasureKey,
    bodyStyleKey: TableTextStyleMeasureKey,
    density: Density,
    messageReading: Boolean,
    minColumnWidth: Dp = TableMinColumnWidth,
    maxColumnWidth: Dp = TableMaxColumnWidth,
): TableColumnWidthsCacheKey {
    var h1 = -3750763034362895579L
    var h2 = 0x517cc1b727220a95L
    fun mix(value: Long) {
        h1 = (h1 xor value) * 1099511628211L
        h2 = (h2 * 31L) xor (value + -7046029254386353131L)
    }
    fun mixCell(cell: AnnotatedString) {
        val text = cell.text
        mix(text.length.toLong())
        for (i in text.indices) {
            mix(text[i].code.toLong())
        }
        // 仅混入影响排版宽度的样式跨度（忽略纯色/透明渐显跨度），保证像素恒等且不破坏流式缓存命中。
        for (range in cell.spanStyles) {
            val span = range.item
            val affectsWidth = span.fontSize != TextUnit.Unspecified ||
                span.fontWeight != null ||
                span.fontStyle != null ||
                span.fontSynthesis != null ||
                span.fontFamily != null ||
                span.fontFeatureSettings != null ||
                span.letterSpacing != TextUnit.Unspecified ||
                span.textGeometricTransform != null ||
                span.localeList != null
            if (!affectsWidth) continue
            mix(range.start.toLong())
            mix(range.end.toLong())
            mix(span.fontSize.hashCode().toLong())
            mix((span.fontWeight?.weight ?: -1).toLong())
            mix((span.fontStyle?.hashCode() ?: -1).toLong())
            mix((span.fontSynthesis?.hashCode() ?: -1).toLong())
            mix((span.fontFamily?.hashCode() ?: 0).toLong())
            mix((span.fontFeatureSettings?.hashCode() ?: 0).toLong())
            mix(span.letterSpacing.hashCode().toLong())
            mix((span.textGeometricTransform?.hashCode() ?: 0).toLong())
            mix((span.localeList?.hashCode() ?: 0).toLong())
        }
        mix(0x7FFFFFFFL)
    }
    for (cell in header) mixCell(cell)
    mix(0x55555555L)
    for (row in rows) {
        mix(row.size.toLong())
        for (cell in row) mixCell(cell)
    }
    return TableColumnWidthsCacheKey(
        sigHigh = h1,
        sigLow = h2,
        columnCount = header.size,
        rowCount = rows.size,
        alignments = alignments,
        headerStyleKey = headerStyleKey,
        bodyStyleKey = bodyStyleKey,
        density = density.density,
        fontScale = density.fontScale,
        messageReading = messageReading,
        minColumnWidth = minColumnWidth,
        maxColumnWidth = maxColumnWidth,
    )
}

/** 在组合外按同一套样式测量表格；顶层宽内容宿主与表格组件共用，保证两者宽度一致。 */
internal class TableMeasurer(
    private val settings: AnnotatorSettings,
    private val textMeasurer: TextMeasurer,
    private val density: Density,
    private val headerStyle: TextStyle,
    private val bodyStyle: TextStyle,
    val messageReading: Boolean,
    private val linkStyles: TextLinkStyles? = null,
    private val widthsCache: TableColumnWidthsCache = TableColumnWidthsCache.shared,
) {
    private val headerMeasureKey = headerStyle.toTableMeasureKey()
    private val bodyMeasureKey = bodyStyle.toTableMeasureKey()

    fun layout(table: ParsedTable): TableLayout {
        val header = table.headerCells.indices.map { column ->
            cellText(table, table.headerNodes.getOrNull(column), table.headerCells[column])
        }
        val rows = table.rows.mapIndexed { rowIndex, row ->
            table.headerCells.indices.map { column ->
                cellText(table, table.rowNodes.getOrNull(rowIndex)?.getOrNull(column), row.getOrNull(column).orEmpty())
            }
        }
        // 一列只构造一对样式，宽度测量与实际绘制共用，包括自定义字族与等宽数字。
        fun columnStyles(base: TextStyle) = header.indices.map { column ->
            base.tableColumnStyle(table.alignments.getOrNull(column) ?: TextAlign.Unspecified, messageReading)
        }
        val headerStyles = columnStyles(headerStyle)
        val bodyStyles = columnStyles(bodyStyle)
        val cacheKey = buildTableColumnWidthsCacheKey(
            header = header,
            rows = rows,
            alignments = table.alignments,
            headerStyleKey = headerMeasureKey,
            bodyStyleKey = bodyMeasureKey,
            density = density,
            messageReading = messageReading,
        )
        val widths = widthsCache.getOrPut(cacheKey) {
            tableColumnWidths(table) { column, row ->
                val text = if (row < 0) header[column] else rows[row][column]
                if (text.isEmpty()) {
                    0.dp
                } else {
                    val style = if (row < 0) headerStyles[column] else bodyStyles[column]
                    // 多留 1dp，避免像素取整后不换行宽度恰好差一点而折行。
                    with(density) { textMeasurer.measure(text, style, softWrap = false).size.width.toDp() } + 1.dp
                }
            }
        }
        return TableLayout(header, rows, widths, headerStyles, bodyStyles)
    }

    private fun cellText(table: ParsedTable, node: ASTNode?, fallback: String): AnnotatedString =
        buildTableCellAnnotatedString(
            source = table.source,
            node = node,
            fallback = fallback,
            linkStyles = linkStyles,
        ) { src, nodes ->
            buildAnnotatedString { buildMarkdownAnnotatedString(src, nodes, settings) }
        }
}

/** 将 GFM 表格单元格 AST 转为样式文本，并把单元格内的图片语法转为可点击链接或纯文本降级。 */
internal fun buildTableCellAnnotatedString(
    source: String,
    node: ASTNode?,
    fallback: String,
    linkStyles: TextLinkStyles? = null,
    renderInline: (String, List<ASTNode>) -> AnnotatedString,
): AnnotatedString {
    if (node == null || source.isEmpty()) return AnnotatedString(fallback)
    val built = buildAnnotatedString {
        appendCellChildren(this, source, node.children, linkStyles, renderInline)
    }.withoutInlineContentPlaceholders()
    val start = built.text.indexOfFirst { !it.isWhitespace() }
    if (start < 0) return AnnotatedString("")
    val end = built.text.indexOfLast { !it.isWhitespace() } + 1
    return built.subSequence(start, end)
}

private fun appendCellChildren(
    builder: AnnotatedString.Builder,
    source: String,
    children: List<ASTNode>,
    linkStyles: TextLinkStyles?,
    renderInline: (String, List<ASTNode>) -> AnnotatedString,
) {
    val buffered = mutableListOf<ASTNode>()
    fun flushBuffered() {
        if (buffered.isEmpty()) return
        builder.append(renderInline(source, buffered.toList()).withoutInlineContentPlaceholders())
        buffered.clear()
    }
    for (child in children) {
        if (child.type == MarkdownElementTypes.IMAGE) {
            flushBuffered()
            appendTableImageFallback(builder, source, child, linkStyles)
        } else if (child.containsMarkdownImage()) {
            flushBuffered()
            appendCellChildren(builder, source, child.children, linkStyles, renderInline)
        } else {
            buffered += child
        }
    }
    flushBuffered()
}

private fun appendTableImageFallback(
    builder: AnnotatedString.Builder,
    source: String,
    imageNode: ASTNode,
    linkStyles: TextLinkStyles?,
) {
    val link = imageNode.findChildOfType(MarkdownElementTypes.INLINE_LINK)
    val rawDest = link?.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)?.getUnescapedTextInNode(source)
    val alt = link?.findChildOfType(MarkdownElementTypes.LINK_TEXT)
        ?.getUnescapedTextInNode(source)
        ?.removePrefix("[")
        ?.removeSuffix("]")
        ?.trim()
    val destination = when (val target = rawDest?.let { classifyMarkdownImageTarget(it, emptyList()) }) {
        is MarkdownImageTarget.Remote -> target.url
        is MarkdownImageTarget.Workspace -> target.path
        is MarkdownImageTarget.LegacyGenerated -> target.path
        MarkdownImageTarget.Blocked, null -> null
    }
    val label = alt?.takeIf(String::isNotBlank)
        ?: destination?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        ?: "图片"
    if (destination != null) {
        builder.withLink(LinkAnnotation.Url(url = destination, styles = linkStyles)) { append(label) }
    } else {
        builder.append(label)
    }
}

private fun ASTNode.containsMarkdownImage(): Boolean =
    type == MarkdownElementTypes.IMAGE || children.any { it.containsMarkdownImage() }

@Composable
internal fun rememberTableMeasurer(fontSize: Int): TableMeasurer {
    val settings = annotatorSettings()
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val linkColor = MaterialTheme.colorScheme.primary
    val linkStyles = remember(linkColor) {
        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
    }
    val messageReading = LocalMessageReading.current
    val family = if (messageReading) LocalMessageFontFamily.current else null
    val headerStyle = InfinityTypography.labelMedium.copy(
        fontFamily = family ?: InfinityTypography.labelMedium.fontFamily,
        fontWeight = FontWeight.Medium,
        color = if (messageReading) linkColor else MaterialTheme.colorScheme.onSurface,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.4).sp,
    )
    val bodyStyle = InfinityTypography.bodySmall.copy(
        fontFamily = family ?: InfinityTypography.bodySmall.fontFamily,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.4).sp,
    )
    return remember(settings, textMeasurer, density, headerStyle, bodyStyle, messageReading, linkStyles) {
        TableMeasurer(settings, textMeasurer, density, headerStyle, bodyStyle, messageReading, linkStyles)
    }
}

@Composable
fun InfinityTableWidget(
    model: MarkdownComponentModel,
    modifier: Modifier = Modifier,
    fontSize: Int = 13,
) {
    val table = remember(model.content, model.node.startOffset, model.node.endOffset) {
        parseMarkdownTable(model.content, model.node)
    } ?: return
    val measurer = rememberTableMeasurer(fontSize)
    val layout = remember(table, measurer) { measurer.layout(table) }
    InfinityTableWidget(layout = layout, measurer = measurer, modifier = modifier)
}

/**
 * 仅负责有限宽度内的表格绘制：列宽按内容比例缩放到可用宽度。
 * 横向手势由 Markdown 顶层 AST 宿主注册（宽度取 [TableLayout.totalWidth]），避免在第三方回调内嵌套滚动。
 */
@Composable
internal fun InfinityTableWidget(
    layout: TableLayout,
    measurer: TableMeasurer,
    modifier: Modifier = Modifier,
) {
    val messageReading = measurer.messageReading
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(InfinityShapes.medium)
            .background(if (messageReading) Color.Transparent else colors.surfaceContainerLow),
    ) {
        val total = layout.totalWidth
        val scale = if (total > 0.dp) maxWidth / total else 1f
        val widths = layout.columnWidths.map { it * scale }
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (messageReading) colors.primary.copy(alpha = 0.078f) else colors.surfaceContainer)
                    .height(IntrinsicSize.Max),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                layout.header.forEachIndexed { column, text ->
                    TableCell(text, layout.headerStyles[column], widths[column])
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.outlineVariant.copy(alpha = 0.4f),
            )

            layout.rows.forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            when {
                                messageReading -> colors.onSurface.copy(alpha = if (rowIndex % 2 == 0) 0f else 0.026f)
                                rowIndex % 2 == 0 -> colors.surfaceContainerLowest
                                else -> colors.surfaceContainerLow
                            },
                        )
                        .height(IntrinsicSize.Max),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.forEachIndexed { column, text ->
                        TableCell(text, layout.bodyStyles[column], widths[column])
                    }
                }
                if (rowIndex < layout.rows.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.outlineVariant.copy(alpha = if (messageReading) 0.50f else 0.2f),
                    )
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: AnnotatedString,
    style: TextStyle,
    width: Dp,
) {
    Text(
        text = text,
        style = style,
        modifier = Modifier
            .width(width)
            .padding(horizontal = TableCellHorizontalPadding, vertical = TableCellVerticalPadding),
    )
}

/**
 * 单元格不提供 inlineContent，行内代码内边距等内联内容占位保留会显示成替换字符或多余空白；
 * 按内联内容注解剔除占位，保留其余样式、链接与用户原文中的字符。
 */
internal fun AnnotatedString.withoutInlineContentPlaceholders(): AnnotatedString {
    val source = this
    val placeholders = source.getStringAnnotations(INLINE_CONTENT_ANNOTATION_TAG, 0, source.length).sortedBy { it.start }
    if (placeholders.isEmpty()) return source
    return buildAnnotatedString {
        var cursor = 0
        placeholders.forEach { placeholder ->
            if (placeholder.start > cursor) append(source.subSequence(cursor, placeholder.start))
            cursor = maxOf(cursor, placeholder.end)
        }
        if (cursor < source.length) append(source.subSequence(cursor, source.length))
    }
}

/** 与 Compose foundation `appendInlineContent` 写入的注解标签一致，单元测试经真实 API 校验。 */
private const val INLINE_CONTENT_ANNOTATION_TAG = "androidx.compose.foundation.text.inlineContent"
