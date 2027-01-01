package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import com.promenar.infinity.resources.common_cd_collapse
import com.promenar.infinity.resources.common_cd_expand
import com.promenar.infinity.ui.theme.InfinityMotion
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.LocalBulletListHandler
import com.mikepenz.markdown.compose.LocalImageTransformer
import com.mikepenz.markdown.compose.LocalMarkdownA11yLabels
import com.mikepenz.markdown.compose.LocalMarkdownAnnotator
import com.mikepenz.markdown.compose.LocalMarkdownComponents
import com.mikepenz.markdown.compose.LocalMarkdownExtendedSpans
import com.mikepenz.markdown.compose.LocalMarkdownPadding
import com.mikepenz.markdown.compose.LocalMarkdownTypography
import com.mikepenz.markdown.compose.LocalOrderedListHandler
import com.mikepenz.markdown.compose.Markdown
import com.mikepenz.markdown.compose.MarkdownElement
import com.mikepenz.markdown.compose.components.MarkdownComponent
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.compose.components.MarkdownComponents
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownCodeFence
import com.mikepenz.markdown.compose.elements.MarkdownListItems
import com.mikepenz.markdown.compose.elements.MarkdownText as MarkdownElementText
import com.mikepenz.markdown.compose.elements.listDepth
import com.mikepenz.markdown.compose.extendedspans.ExtendedSpans
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownPadding
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.State as MarkdownRenderState
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import com.mikepenz.markdown.model.markdownDimens
import com.mikepenz.markdown.model.markdownExtendedSpans
import com.mikepenz.markdown.model.markdownInlineContent
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.model.rememberMarkdownState
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.platform.PlatformWebHost
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_cd_heading
import com.promenar.infinity.resources.code_block_copied
import com.promenar.infinity.resources.code_block_copy
import com.promenar.infinity.resources.code_block_description
import com.promenar.infinity.resources.code_block_edit
import com.promenar.infinity.resources.code_block_export_png
import com.promenar.infinity.resources.code_block_full_screen
import com.promenar.infinity.resources.code_block_plain_text
import com.promenar.infinity.resources.code_block_save
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.delay
import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.LeafASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.MarkdownParser
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 已测量的 Markdown 表格句柄；用于外层宽内容宿主计算横向滚动宽度。 */
interface MarkdownMeasuredTable {
    val totalWidth: Dp
}

/** 跨端表格测量与渲染适配器。 */
interface MarkdownTableMeasureAdapter {
    fun measureTable(content: String, node: ASTNode): MarkdownMeasuredTable?
    fun nestedTableMinimumWidth(content: String, root: ASTNode, chromePerLevel: Dp = 48.dp): Dp?
    @Composable fun RenderMeasuredTable(table: MarkdownMeasuredTable, modifier: Modifier = Modifier)
}

/**
 * 跨端 Markdown 富块渲染槽位：承接 Mermaid / LaTeX / ECharts / PlantUML / HTML 产物 / GFM 提示块 / 表格 / 灯箱。
 * Android 默认绑定既有 `ui/renderer` 实现，桌面端默认经 `PlatformWebHost` 降级，Wave 2 U5 上浮后统一替换。
 */
interface MarkdownRichBlockRenderer {
    @Composable
    fun markdownColors(textColor: Color): MarkdownColors

    @Composable
    fun markdownTypography(
        baseFontSize: Int,
        fontStyle: FontStyle? = null,
        headingColor: Color = Color.Unspecified,
    ): MarkdownTypography

    fun syntaxTheme(isDark: Boolean): dev.snipme.highlights.model.SyntaxTheme

    fun isRenderableHtml(language: String?, code: String): Boolean = false

    @Composable
    fun HtmlArtifactPreview(
        code: String,
        language: String?,
        fontSize: Int,
        onHandleReady: (Any?) -> Unit,
        modifier: Modifier = Modifier,
    ) = Unit

    @Composable
    fun HtmlArtifactFullscreen(
        code: String,
        fontSize: Int,
        onDismiss: () -> Unit,
    ) = Unit

    @Composable
    fun rememberHtmlArtifactExporter(): ((Any?) -> Unit)? = null

    @Composable
    fun LatexBlock(latex: String, fontSize: Int, modifier: Modifier = Modifier)

    @Composable
    fun InlineLatexSpan(latex: String, fontSize: Int, modifier: Modifier = Modifier)

    @Composable
    fun MermaidBlock(code: String, fontSize: Int, modifier: Modifier = Modifier)

    @Composable
    fun EChartsBlock(optionJson: String, fontSize: Int, modifier: Modifier = Modifier)

    @Composable
    fun PlantUmlBlock(code: String, fontSize: Int, modifier: Modifier = Modifier)

    fun isGfmAlert(strippedQuote: String): Boolean = false

    @Composable
    fun GfmAlertBlock(quoteContent: String, fontSize: Int, modifier: Modifier = Modifier)

    @Composable
    fun ImageLightbox(imageUrl: String, onDismiss: () -> Unit)

    @Composable
    fun rememberTableMeasureAdapter(fontSize: Int): MarkdownTableMeasureAdapter

    @Composable
    fun TableBlock(model: MarkdownComponentModel, fontSize: Int, modifier: Modifier = Modifier)
}

internal expect fun defaultMarkdownRichBlockRenderer(): MarkdownRichBlockRenderer

val LocalMarkdownRichBlockRenderer = staticCompositionLocalOf<MarkdownRichBlockRenderer> {
    defaultMarkdownRichBlockRenderer()
}

/** 可选 WebHost 槽位：桌面端提供时用于富 HTML / 图表块降级预览。 */
val LocalMarkdownWebHost = staticCompositionLocalOf<PlatformWebHost?> { null }

internal data class PlatformInkBounds(val top: Int, val bottom: Int, val isEmpty: Boolean)

internal interface PlatformInkMeasurer {
    fun measureBounds(text: String): PlatformInkBounds
}

@Composable
internal expect fun rememberPlatformInkMeasurer(style: TextStyle): PlatformInkMeasurer

private fun ASTNode.findLinkDestination(): ASTNode? {
    children.forEach { child ->
        if (child.type == MarkdownElementTypes.LINK_DESTINATION) return child
        child.findLinkDestination()?.let { return it }
    }
    return null
}

internal sealed class ContentSegment {
    data class Markdown(val content: String) : ContentSegment()
    data class Latex(val content: String) : ContentSegment()
    data class InlineLatex(val content: String) : ContentSegment()
    data class Mermaid(val content: String) : ContentSegment()
    data class ECharts(val content: String) : ContentSegment()
    data class PlantUml(val content: String) : ContentSegment()
}

/** 仅接管 AST 已确认是“单个 CODE_SPAN 子节点”的顶层段落，不自行重写 CommonMark 分隔符规则。 */
internal fun standaloneInlineCode(node: ASTNode, content: String): String? {
    if (node.type != MarkdownElementTypes.PARAGRAPH) return null
    val codeSpan = node.children.singleOrNull()
        ?.takeIf { it.type == MarkdownElementTypes.CODE_SPAN }
        ?: return null
    val opening = codeSpan.children.firstOrNull()
        ?.takeIf { it.type == MarkdownTokenTypes.BACKTICK }
        ?: return null
    val closing = codeSpan.children.lastOrNull()
        ?.takeIf { it.type == MarkdownTokenTypes.BACKTICK }
        ?: return null
    if (opening.endOffset > closing.startOffset) return null

    val rawCode = content.substring(opening.endOffset, closing.startOffset)
        .replace("\r\n", " ")
        .replace('\r', ' ')
        .replace('\n', ' ')
    return if (
        rawCode.length >= 2 &&
        rawCode.first() == ' ' &&
        rawCode.last() == ' ' &&
        rawCode.any { it != ' ' }
    ) {
        rawCode.substring(1, rawCode.lastIndex)
    } else {
        rawCode
    }
}

internal fun widestLogicalLineWidthPx(
    text: String,
    measureLine: (String) -> Int,
): Int = text.lineSequence().maxOfOrNull(measureLine) ?: 0

internal fun ASTNode.containsWideTableDescendant(): Boolean =
    type == GFMElementTypes.TABLE || children.any(ASTNode::containsWideTableDescendant)

internal fun ASTNode.containsWideContentDescendant(): Boolean =
    type == GFMElementTypes.TABLE || type == MarkdownElementTypes.CODE_FENCE || type == MarkdownElementTypes.CODE_BLOCK ||
        children.any(ASTNode::containsWideContentDescendant)

private fun nestedCodeSizingSample(content: String, root: ASTNode, skipMediaGroups: Boolean): Pair<String, Dp> {
    val samples = mutableListOf<String>()
    var maxDepth = 0
    fun visit(node: ASTNode, depth: Int) {
        // 渲染为媒体矩阵或查看器的围栏块不参与代码宽度估算，不为它撑出横向滚动。
        if (skipMediaGroups && isMarkdownMediaGroupFence(node, content)) return
        if (node.type == MarkdownElementTypes.CODE_FENCE || node.type == MarkdownElementTypes.CODE_BLOCK) {
            samples += content.substring(node.startOffset, node.endOffset)
            maxDepth = maxOf(maxDepth, depth)
            return
        }
        val nextDepth = depth + if (node.type == MarkdownElementTypes.BLOCK_QUOTE || node.type in readingListTypes) 1 else 0
        node.children.forEach { visit(it, nextDepth) }
    }
    visit(root, 0)
    return samples.joinToString("\n") to if (samples.isEmpty()) 0.dp else (32 + maxDepth * 48).dp
}

private fun nestedTableMinimumWidth(
    content: String,
    root: ASTNode,
    tableAdapter: MarkdownTableMeasureAdapter,
    chromePerLevel: Dp = 48.dp,
): Dp? = tableAdapter.nestedTableMinimumWidth(content, root, chromePerLevel)

internal fun stripBlockQuoteMarkers(text: String): String {
    return text.lineSequence()
        .map { line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith(">")) {
                trimmed.removePrefix(">").let { if (it.startsWith(" ")) it.drop(1) else it }
            } else {
                line
            }
        }
        .joinToString("\n")
        .trim()
}

internal data class PositionedContentSegment(val segment: ContentSegment, val start: Int, val end: Int) {
    val firstTextOffset = (segment as? ContentSegment.Markdown)?.content?.indexOfFirst { !it.isWhitespace() } ?: -1
}

internal data class CachedPreparedReading(
    val prepared: PreparedMarkdownContent,
    val segments: List<PositionedContentSegment>,
)

/**
 * 线程安全的进程级有界 LRU 缓存（默认 256 条，单条上限 32K 字符，总字符上限 2M）：
 * 仅缓存非流式态下 [prepareReadingContent] 与富媒体分段的结果，避免切回已访问会话或滚动复用时
 * 在主线程反复执行多轮边界修复正则与首棵 GFM AST 解析。
 */
internal class PreparedReadingContentCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxEntryChars: Int = DEFAULT_MAX_ENTRY_CHARS,
    private val maxTotalChars: Int = DEFAULT_MAX_TOTAL_CHARS,
    private val builder: (String, Boolean) -> CachedPreparedReading = { markdown, isMessageReading ->
        val prepared = prepareReadingContent(markdown, streaming = false, message = isMessageReading)
        CachedPreparedReading(prepared, splitPositionedRichSegments(prepared.text))
    },
) {
    private data class CacheKey(val markdown: String, val isMessageReading: Boolean)

    private val lock = Any()
    private var totalChars: Int = 0
    private val entries = LinkedHashMap<CacheKey, CachedPreparedReading>(64, 0.75f, true)

    fun getOrPrepare(
        markdown: String,
        isStreaming: Boolean,
        isMessageReading: Boolean,
    ): CachedPreparedReading {
        if (isStreaming || markdown.length > maxEntryChars) {
            val prepared = prepareReadingContent(markdown, streaming = isStreaming, message = isMessageReading)
            return CachedPreparedReading(prepared, splitPositionedRichSegments(prepared.text))
        }
        val key = CacheKey(markdown, isMessageReading)
        synchronized(lock) {
            entries[key]?.let { return it }
        }
        val computed = builder(markdown, isMessageReading)
        synchronized(lock) {
            entries[key]?.let { return it }
            entries[key] = computed
            totalChars += markdown.length
            trimLocked()
        }
        return computed
    }

    private fun trimLocked() {
        val iterator = entries.entries.iterator()
        while ((entries.size > maxEntries || totalChars > maxTotalChars) && iterator.hasNext()) {
            val eldest = iterator.next()
            totalChars = (totalChars - eldest.key.markdown.length).coerceAtLeast(0)
            iterator.remove()
        }
    }

    fun clear() = synchronized(lock) {
        entries.clear()
        totalChars = 0
    }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 256
        const val DEFAULT_MAX_ENTRY_CHARS = 32 * 1024
        const val DEFAULT_MAX_TOTAL_CHARS = 2 * 1024 * 1024
        val shared = PreparedReadingContentCache()
    }
}

/**
 * 线程安全的进程级有界 LRU 缓存（默认 256 条，单条上限 32K 字符，总字符上限 2M）：
 * 复用非流式态下 `rememberMarkdownState` 产出的 [MarkdownRenderState.Success]（含 GFM AST 与引用链接表），
 * 避免滚动回收与切回已访问会话时重复构建渲染层 AST。
 */
internal class ParsedMarkdownStateCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxEntryChars: Int = DEFAULT_MAX_ENTRY_CHARS,
    private val maxTotalChars: Int = DEFAULT_MAX_TOTAL_CHARS,
) {
    private val lock = Any()
    private var totalChars: Int = 0
    private val entries = LinkedHashMap<String, MarkdownRenderState.Success>(64, 0.75f, true)

    fun get(content: String): MarkdownRenderState.Success? {
        if (content.length > maxEntryChars) return null
        return synchronized(lock) { entries[content] }
    }

    fun put(content: String, state: MarkdownRenderState.Success) {
        if (content.length > maxEntryChars || state.content != content) return
        synchronized(lock) {
            val previous = entries.put(content, state)
            if (previous == null) {
                totalChars += content.length
                trimLocked()
            }
        }
    }

    private fun trimLocked() {
        val iterator = entries.entries.iterator()
        while ((entries.size > maxEntries || totalChars > maxTotalChars) && iterator.hasNext()) {
            val eldest = iterator.next()
            totalChars = (totalChars - eldest.key.length).coerceAtLeast(0)
            iterator.remove()
        }
    }

    fun clear() = synchronized(lock) {
        entries.clear()
        totalChars = 0
    }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 256
        const val DEFAULT_MAX_ENTRY_CHARS = 32 * 1024
        const val DEFAULT_MAX_TOTAL_CHARS = 2 * 1024 * 1024
        val shared = ParsedMarkdownStateCache()
    }
}

private val richBlockPattern = Regex(
    """(?s)```(mermaid|echarts|plantuml)\s*\n(.*?)\n```""",
    RegexOption.IGNORE_CASE,
)
private val blockLatexPattern = Regex("""\$\$(.+?)\$\$""", RegexOption.DOT_MATCHES_ALL)
// 闭合 `$` 后紧跟数字时视为货币金额（如 `$5/$10`），沿用 Pandoc 的 tex_math_dollars 约定。
private val inlineLatexPattern = Regex("""(?<![\\\$])\$(?!\$)(?!\s)([^\$\n]+?)(?<!\s)(?<!\\)\$(?!\$)(?!\d)""")

internal fun splitRichSegments(text: String): List<ContentSegment> = splitPositionedRichSegments(text).map { it.segment }

private fun splitPositionedRichSegments(text: String): List<PositionedContentSegment> {
    // 行内代码、代码块与链接中的 `$` 是字面量，公式候选不得与其重叠。
    val literalRanges = if ('$' in text) markdownMathLiteralRanges(text) else emptyList()

    data class RichSpan(val start: Int, val end: Int, val segment: ContentSegment)

    val spans = mutableListOf<RichSpan>()

    if ("```" in text) {
        for (m in richBlockPattern.findAll(text)) {
            val type = m.groupValues[1].lowercase()
            val content = m.groupValues[2].trim()
            val seg = when (type) {
                "mermaid" -> ContentSegment.Mermaid(content)
                "echarts" -> ContentSegment.ECharts(content)
                "plantuml" -> ContentSegment.PlantUml(content)
                else -> continue
            }
            spans.add(RichSpan(m.range.first, m.range.last + 1, seg))
        }
    }

    if ('$' in text) {
        if ("$$" in text) {
            for (m in blockLatexPattern.findAllOutside(text, literalRanges)) {
                if (spans.none { it.start <= m.range.first && m.range.last < it.end }) {
                    spans.add(RichSpan(m.range.first, m.range.last + 1,
                        ContentSegment.Latex(m.groupValues[1].trim())))
                }
            }
        }

        for (m in inlineLatexPattern.findAllOutside(text, literalRanges)) {
            if (spans.none { it.start <= m.range.first && m.range.last < it.end }) {
                spans.add(RichSpan(m.range.first, m.range.last + 1,
                    ContentSegment.InlineLatex(m.groupValues[1].trim())))
            }
        }
    }

    if (spans.isEmpty()) return listOf(PositionedContentSegment(ContentSegment.Markdown(text), 0, text.length))

    spans.sortBy { it.start }

    val result = mutableListOf<PositionedContentSegment>()
    var cursor = 0
    for (span in spans) {
        if (span.start > cursor) {
            result.add(PositionedContentSegment(ContentSegment.Markdown(text.substring(cursor, span.start)), cursor, span.start))
        }
        result.add(PositionedContentSegment(span.segment, span.start, span.end))
        cursor = span.end
    }
    if (cursor < text.length) {
        result.add(PositionedContentSegment(ContentSegment.Markdown(text.substring(cursor)), cursor, text.length))
    }
    return result
}

internal fun replaceCodeInMarkdown(
    markdown: String,
    language: String?,
    oldCode: String,
    newCode: String
): String {
    val lang = language ?: ""
    val oldFence = "```$lang\n$oldCode\n```"
    val newFence = "```$lang\n$newCode\n```"
    val idx = markdown.indexOf(oldFence)
    if (idx >= 0) {
        return markdown.substring(0, idx) + newFence + markdown.substring(idx + oldFence.length)
    }
    val oldFenceAlt = "```${lang.trim()}\n$oldCode\n```"
    val idxAlt = markdown.indexOf(oldFenceAlt)
    if (idxAlt >= 0) {
        return markdown.substring(0, idxAlt) + newFence + markdown.substring(idxAlt + oldFenceAlt.length)
    }
    return markdown
}

internal data class StreamingMarkdownSplit(
    val prefix: String,
    val separator: String,
    val suffix: String,
) {
    val suffixStartOffset: Int get() = prefix.length + separator.length
}

private enum class StreamingListMarkerKind {
    DASH,
    STAR,
    PLUS,
    ORDERED_DOT,
    ORDERED_PAREN,
}

private val referenceOrFootnoteDefinitionPattern = Regex("""(?m)^ {0,3}\[\^?[^\]\r\n]+\]:""")
private val streamingOpenFencePattern = Regex("""^ {0,3}(`{3,}|~{3,})(.*)$""")
private val streamingOrderedListPattern = Regex("""^ {0,3}\d{1,9}([.)])(?:[ \t]+|$)""")
private val streamingOrderedPrefixPattern = Regex("""^ {0,3}\d{1,9}([.)])?$""")
private val streamingUnorderedListPattern = Regex("""^ {0,3}([-*+])(?:[ \t]+|$)""")
private val streamingHtmlOpenTagPattern = Regex("""(?i)^ {0,3}<(pre|script|style|textarea)(?:[\s>]|$)""")
private val streamingHtmlCloseTagPattern = Regex("""(?i)</(pre|script|style|textarea)>""")
private val streamingUnclosedBracketLinePattern = Regex("""^ {0,3}\[\^?[^\]\r\n]*$""")

private fun detectListMarker(line: String): StreamingListMarkerKind? {
    streamingUnorderedListPattern.find(line)?.let { match ->
        // 排除水平分割线 `---` / `***` 误判为无序列表。
        val trimmed = line.trim()
        if (trimmed.length >= 3 && trimmed.all { it == trimmed[0] || it == ' ' || it == '\t' }) return null
        return when (match.groupValues[1]) {
            "-" -> StreamingListMarkerKind.DASH
            "*" -> StreamingListMarkerKind.STAR
            "+" -> StreamingListMarkerKind.PLUS
            else -> null
        }
    }
    streamingOrderedListPattern.find(line)?.let { match ->
        return if (match.groupValues[1] == ".") StreamingListMarkerKind.ORDERED_DOT else StreamingListMarkerKind.ORDERED_PAREN
    }
    return null
}

private fun couldContinueListInCommonMark(line: String, activeKind: StreamingListMarkerKind): Boolean {
    if (line.isEmpty()) return true
    if (line[0] == ' ' || line[0] == '\t') return true
    val direct = detectListMarker(line)
    if (direct == activeKind) return true
    // 流式尾部可能刚吐出下一项的半截标记（如 `-`、`2`、`2.`），保守等待下一字符确认。
    return when (activeKind) {
        StreamingListMarkerKind.DASH -> line == "-"
        StreamingListMarkerKind.STAR -> line == "*"
        StreamingListMarkerKind.PLUS -> line == "+"
        StreamingListMarkerKind.ORDERED_DOT -> {
            val m = streamingOrderedPrefixPattern.matchEntire(line)
            m != null && (m.groupValues[1].isEmpty() || m.groupValues[1] == ".")
        }
        StreamingListMarkerKind.ORDERED_PAREN -> {
            val m = streamingOrderedPrefixPattern.matchEntire(line)
            m != null && (m.groupValues[1].isEmpty() || m.groupValues[1] == ")")
        }
    }
}

private fun countUnescapedDoubleDollarsOutsideCode(line: String): Int {
    var count = 0
    var i = 0
    var inInlineCode = false
    while (i < line.length) {
        val ch = line[i]
        if (ch == '\\' && i + 1 < line.length) {
            i += 2
            continue
        }
        if (ch == '`') {
            inInlineCode = !inInlineCode
            i++
            continue
        }
        if (!inInlineCode && ch == '$' && i + 1 < line.length && line[i + 1] == '$') {
            count++
            i += 2
            continue
        }
        i++
    }
    return count
}

private fun hasBracketMathDelimiterOutsideCode(line: String, delimiter: String): Int {
    var i = 0
    var inInlineCode = false
    while (i < line.length) {
        val ch = line[i]
        if (ch == '`') {
            inInlineCode = !inInlineCode
            i++
            continue
        }
        if (!inInlineCode && line.startsWith(delimiter, i)) {
            // 排除双反斜杠转义（如 `\\[`）。
            var backslashes = 0
            var k = i - 1
            while (k >= 0 && line[k] == '\\') {
                backslashes++
                k--
            }
            if (backslashes % 2 == 0) return i
        }
        i++
    }
    return -1
}

private fun lineOpensBracketMath(line: String): Boolean {
    val openIdx = hasBracketMathDelimiterOutsideCode(line, "\\[")
    if (openIdx < 0) return false
    val closeIdx = hasBracketMathDelimiterOutsideCode(line.substring(openIdx + 2), "\\]")
    return closeIdx < 0
}

private fun lineClosesBracketMath(line: String): Boolean =
    hasBracketMathDelimiterOutsideCode(line, "\\]") >= 0

/**
 * 流式态严格边界块级前缀冻结切分器：
 * - 全文包含 `[id]:` 或 `[^id]:` 引用/脚注定义时直接放弃切分，保持全文解析；
 * - 仅在顶层空行切分，避开围栏代码、`$$`/`\[...\]`、表格、缩进代码块、引用块、HTML 块与列表内部；
 * - 针对 CommonMark 松散列表：仅当后缀首行既非缩进续行、也非同类列表标记（含流式半截标记）时才允许在列表后的空行切分；
 * - 返回最后一个满足全部安全条件的切分点，使前缀在后续流式追加中严格不可变并命中 LRU 缓存。
 */
internal fun splitStreamingMarkdownPrefix(markdown: String): StreamingMarkdownSplit? {
    if (markdown.length < 3 || '\n' !in markdown) return null
    if (referenceOrFootnoteDefinitionPattern.containsMatchIn(markdown)) return null

    data class LineSpan(val start: Int, val end: Int, val nextLineStart: Int) {
        val text: String get() = markdown.substring(start, end)
        val isBlank: Boolean get() {
            for (i in start until end) {
                val c = markdown[i]
                if (c != ' ' && c != '\t' && c != '\r') return false
            }
            return true
        }
    }

    val lines = ArrayList<LineSpan>(32)
    var pos = 0
    while (pos < markdown.length) {
        val nl = markdown.indexOf('\n', pos)
        if (nl < 0) {
            lines.add(LineSpan(pos, markdown.length, markdown.length))
            break
        }
        val contentEnd = if (nl > pos && markdown[nl - 1] == '\r') nl - 1 else nl
        lines.add(LineSpan(pos, contentEnd, nl + 1))
        pos = nl + 1
    }
    if (lines.size < 3) return null

    // 首非空行带前导缩进时放弃切分，确保 safeTrimIndent 与未切分行为 100% 一致。
    val firstNonBlank = lines.firstOrNull { !it.isBlank } ?: return null
    val firstChar = markdown[firstNonBlank.start]
    if (firstChar == ' ' || firstChar == '\t') return null

    var openFenceChar: Char = '\u0000'
    var openFenceLen = 0
    var inBlockMath = false
    var inBracketMath = false
    var inHtmlComment = false
    var inHtmlRawBlock = false
    var activeListMarker: StreamingListMarkerKind? = null
    var lastBlockWasBlockquote = false
    var lastBlockWasTable = false
    var lastBlockWasIndentedCode = false
    var hasNonBlankBefore = false

    var bestPrefixEnd = -1
    var bestSuffixStart = -1

    var i = 0
    while (i < lines.size) {
        val span = lines[i]
        val line = span.text

        if (span.isBlank) {
            val blankStart = if (i > 0) lines[i - 1].end else 0
            var j = i
            while (j < lines.size && lines[j].isBlank) j++
            if (j < lines.size && hasNonBlankBefore) {
                val nextLine = lines[j].text
                val nextTrimStart = nextLine.trimStart(' ', '\t')
                val nextStartsWithWhitespace = nextLine.isNotEmpty() && (nextLine[0] == ' ' || nextLine[0] == '\t')
                val listBlocksSplit = activeListMarker != null && couldContinueListInCommonMark(nextLine, activeListMarker)
                val quoteBlocksSplit = lastBlockWasBlockquote && (nextTrimStart.startsWith(">") || nextStartsWithWhitespace)
                val tableBlocksSplit = lastBlockWasTable && (nextTrimStart.startsWith("|") || nextStartsWithWhitespace)
                val indentedBlocksSplit = lastBlockWasIndentedCode && nextStartsWithWhitespace
                val potentialRefDefStart = streamingUnclosedBracketLinePattern.matches(nextLine)

                val safeContainer = openFenceLen == 0 &&
                    !inBlockMath &&
                    !inBracketMath &&
                    !inHtmlComment &&
                    !inHtmlRawBlock

                if (safeContainer &&
                    !listBlocksSplit &&
                    !quoteBlocksSplit &&
                    !tableBlocksSplit &&
                    !indentedBlocksSplit &&
                    !nextStartsWithWhitespace &&
                    !potentialRefDefStart
                ) {
                    bestPrefixEnd = blankStart
                    bestSuffixStart = lines[j].start
                }

                // 若后续非空行明确结束先前的列表/引用/表格/缩进代码块，则清理对应延续态。
                if (safeContainer) {
                    if (!listBlocksSplit) activeListMarker = null
                    if (!quoteBlocksSplit) lastBlockWasBlockquote = false
                    if (!tableBlocksSplit) lastBlockWasTable = false
                    if (!indentedBlocksSplit) lastBlockWasIndentedCode = false
                }
            }
            i = j
            continue
        }

        hasNonBlankBefore = true

        if (openFenceLen > 0) {
            val trimmedStart = line.trimStart(' ')
            val leadingSpaces = line.length - trimmedStart.length
            if (leadingSpaces <= 3 && trimmedStart.length >= openFenceLen) {
                var run = 0
                while (run < trimmedStart.length && trimmedStart[run] == openFenceChar) run++
                if (run >= openFenceLen && trimmedStart.substring(run).all { it == ' ' || it == '\t' }) {
                    openFenceLen = 0
                    openFenceChar = '\u0000'
                }
            }
            i++
            continue
        }

        if (inHtmlComment) {
            if ("-->" in line) inHtmlComment = false
            i++
            continue
        }
        if (inHtmlRawBlock) {
            if (streamingHtmlCloseTagPattern.containsMatchIn(line)) inHtmlRawBlock = false
            i++
            continue
        }

        if (inBlockMath) {
            if (countUnescapedDoubleDollarsOutsideCode(line) % 2 != 0) {
                inBlockMath = false
            }
            i++
            continue
        }
        if (inBracketMath) {
            if (lineClosesBracketMath(line)) inBracketMath = false
            i++
            continue
        }

        val isIndentedCodeLine = activeListMarker == null && markdownCodeIndent.containsMatchIn(line)
        if (isIndentedCodeLine) {
            lastBlockWasIndentedCode = true
            lastBlockWasBlockquote = false
            lastBlockWasTable = false
            i++
            continue
        }
        lastBlockWasIndentedCode = false

        val fenceMatch = streamingOpenFencePattern.matchEntire(line)
        if (fenceMatch != null) {
            val fenceToken = fenceMatch.groupValues[1]
            val info = fenceMatch.groupValues[2]
            if (fenceToken[0] != '`' || '`' !in info) {
                openFenceChar = fenceToken[0]
                openFenceLen = fenceToken.length
                activeListMarker = null
                lastBlockWasBlockquote = false
                lastBlockWasTable = false
                i++
                continue
            }
        }

        if (countUnescapedDoubleDollarsOutsideCode(line) % 2 != 0) {
            inBlockMath = true
            activeListMarker = null
            lastBlockWasBlockquote = false
            lastBlockWasTable = false
            i++
            continue
        }
        if (lineOpensBracketMath(line)) {
            inBracketMath = true
            activeListMarker = null
            lastBlockWasBlockquote = false
            lastBlockWasTable = false
            i++
            continue
        }

        val trimmedStart = line.trimStart(' ', '\t')
        if (trimmedStart.startsWith("<!--") && "-->" !in trimmedStart) {
            inHtmlComment = true
            i++
            continue
        }
        if (streamingHtmlOpenTagPattern.containsMatchIn(line) && !streamingHtmlCloseTagPattern.containsMatchIn(line)) {
            inHtmlRawBlock = true
            i++
            continue
        }

        val listMarker = detectListMarker(line)
        if (listMarker != null) {
            activeListMarker = listMarker
            lastBlockWasBlockquote = false
            lastBlockWasTable = false
        } else if (trimmedStart.startsWith(">")) {
            activeListMarker = null
            lastBlockWasBlockquote = true
            lastBlockWasTable = false
        } else if (trimmedStart.startsWith("|")) {
            activeListMarker = null
            lastBlockWasBlockquote = false
            lastBlockWasTable = true
        } else if (activeListMarker != null && (line[0] == ' ' || line[0] == '\t')) {
            // 仍在当前列表项缩进续行内，维持 activeListMarker。
            lastBlockWasBlockquote = false
            lastBlockWasTable = false
        } else {
            lastBlockWasBlockquote = false
            lastBlockWasTable = false
        }

        i++
    }

    if (bestPrefixEnd <= 0 || bestSuffixStart <= bestPrefixEnd || bestSuffixStart >= markdown.length) {
        return null
    }
    return StreamingMarkdownSplit(
        prefix = markdown.substring(0, bestPrefixEnd),
        separator = markdown.substring(bestPrefixEnd, bestSuffixStart),
        suffix = markdown.substring(bestSuffixStart),
    )
}

internal fun StreamRevealFrame.sliceForRange(
    rangeStart: Int,
    sliceSource: String,
): StreamRevealFrame {
    val localVisibleEnd = (text.length - rangeStart).coerceIn(0, sliceSource.length)
    val localRanges = if (recentRanges.isEmpty()) {
        emptyList()
    } else {
        recentRanges.mapNotNull { r ->
            val s = (r.start - rangeStart).coerceIn(0, localVisibleEnd)
            val e = (r.end - rangeStart).coerceIn(0, localVisibleEnd)
            if (s < e) StreamRevealRange(s, e, r.revealedAtNanos) else null
        }
    }
    val localText = if (localVisibleEnd == sliceSource.length) sliceSource else sliceSource.substring(0, localVisibleEnd)
    return StreamRevealFrame(localText, nowNanos, localRanges, sourceText = sliceSource)
}

internal fun firstMarkdownBlockType(content: String, parsed: MarkdownRenderState.Success? = null): IElementType? {
    val root = parsed?.node ?: MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(content)
    return root.children.firstOrNull {
        it.type != MarkdownTokenTypes.EOL &&
            it.type != MarkdownTokenTypes.WHITE_SPACE &&
            it.type != MarkdownElementTypes.LINK_DEFINITION
    }?.type
}

internal fun lastMarkdownBlockType(content: String, parsed: MarkdownRenderState.Success? = null): IElementType? {
    val root = parsed?.node ?: MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(content)
    return root.children.lastOrNull {
        it.type != MarkdownTokenTypes.EOL &&
            it.type != MarkdownTokenTypes.WHITE_SPACE &&
            it.type != MarkdownElementTypes.LINK_DEFINITION
    }?.type
}

internal fun streamingSplitSeamGap(
    prefixLastSegment: ContentSegment,
    suffixFirstSegment: ContentSegment,
    prefixLastBlockType: IElementType?,
    suffixFirstBlockType: IElementType?,
    compactSpacing: Boolean,
    message: Boolean,
): Dp {
    if (prefixLastSegment is ContentSegment.Markdown &&
        suffixFirstSegment is ContentSegment.Markdown &&
        prefixLastBlockType != null &&
        suffixFirstBlockType != null
    ) {
        return markdownReadingGap(prefixLastBlockType, suffixFirstBlockType, compactSpacing, message)
    }
    return if (compactSpacing) 4.dp else 16.dp
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
    showCursor: Boolean = true,
    fontSize: Int = 15,
    overrideColor: androidx.compose.ui.graphics.Color? = null,
    onContentChange: ((String) -> Unit)? = null,
    fontStyle: androidx.compose.ui.text.font.FontStyle? = null,
    compactSpacing: Boolean = false
) {
    val message = LocalMessageReading.current
    val streamSplit = remember(markdown, isStreaming) {
        if (isStreaming) splitStreamingMarkdownPrefix(markdown) else null
    }
    // 放出器始终比较原始累计文本；临时闭合、空白修复与前缀冻结只影响解析视图和来源映射。
    val rawReveal = rememberSmoothStreamContent(content = markdown, isStreaming = isStreaming)

    val currentStyle = LocalTextStyle.current
    val inheritedColor = overrideColor ?: currentStyle.color.takeUnless { it == Color.Unspecified }
    val colors = MaterialTheme.colorScheme
    // 深色下默认正文降到约 85% 亮度，减轻深底近白字的光渗；标题保持原亮度，形成亮度层次。
    val headingColor = inheritedColor ?: colors.onSurface
    val effectiveColor = inheritedColor ?: readingBodyColor(colors.onSurface, colors.background)
    val richRenderer = LocalMarkdownRichBlockRenderer.current
    val baseMarkdownTypography = richRenderer.markdownTypography(fontSize)
    val m3Typography = MaterialTheme.typography.copy(
        bodyMedium = baseMarkdownTypography.text.copy(color = effectiveColor, fontStyle = fontStyle),
        headlineLarge = baseMarkdownTypography.h1.copy(color = headingColor, fontStyle = fontStyle),
        headlineMedium = baseMarkdownTypography.h2.copy(color = headingColor, fontStyle = fontStyle),
        headlineSmall = baseMarkdownTypography.h3.copy(color = headingColor, fontStyle = fontStyle),
        titleLarge = baseMarkdownTypography.h1.copy(color = headingColor, fontStyle = fontStyle),
        titleMedium = baseMarkdownTypography.h2.copy(color = headingColor, fontStyle = fontStyle),
        titleSmall = baseMarkdownTypography.h3.copy(color = headingColor, fontStyle = fontStyle),
        bodySmall = baseMarkdownTypography.code.copy(color = effectiveColor, fontStyle = fontStyle),
        labelSmall = InfinityTypography.labelSmall.copy(
            fontSize = 11.sp,
            color = effectiveColor.copy(alpha = 0.7f),
            fontStyle = fontStyle,
        ),
    )

    // 正文内工作区链接点开媒体查看器；未提供工作区环境时链接保持原处理。
    val mediaSlot = LocalMarkdownMediaSlot.current
    val hasWorkspaceMedia = mediaSlot.isWorkspaceMediaAvailable()
    val baseUriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var openedWorkspaceLink by remember { mutableStateOf<String?>(null) }
    val uriHandler = remember(baseUriHandler, hasWorkspaceMedia) {
        if (!hasWorkspaceMedia) baseUriHandler else WorkspaceLinkUriHandler(baseUriHandler) { openedWorkspaceLink = it }
    }
    openedWorkspaceLink?.let { path ->
        mediaSlot.MediaViewer(path = path, onDismiss = { openedWorkspaceLink = null })
    }

    MaterialTheme(typography = m3Typography) {
        CompositionLocalProvider(
            LocalTextStyle provides m3Typography.bodyMedium,
            androidx.compose.material3.LocalContentColor provides effectiveColor,
            LocalImageTransformer provides InfinityMarkdownImageTransformer,
            androidx.compose.ui.platform.LocalUriHandler provides uriHandler,
        ) {
            Column(
                modifier = modifier.fillMaxWidth(),
            ) {
                if (streamSplit != null) {
                    val prefixEntry = remember(streamSplit.prefix, message) {
                        PreparedReadingContentCache.shared.getOrPrepare(
                            streamSplit.prefix,
                            isStreaming = false,
                            isMessageReading = message,
                        )
                    }
                    val suffixEntry = remember(streamSplit.suffix, message) {
                        PreparedReadingContentCache.shared.getOrPrepare(
                            streamSplit.suffix,
                            isStreaming = true,
                            isMessageReading = message,
                        )
                    }
                    val prefixFullySettled = rawReveal.text.length >= streamSplit.prefix.length &&
                        rawReveal.recentRanges.none { it.start < streamSplit.prefix.length }
                    val prefixReveal = remember(
                        prefixEntry.prepared,
                        prefixFullySettled,
                        if (prefixFullySettled) null else rawReveal,
                    ) {
                        if (prefixFullySettled) {
                            StreamRevealFrame(
                                prefixEntry.prepared.text,
                                0L,
                                emptyList(),
                                sourceText = prefixEntry.prepared.text,
                            )
                        } else {
                            prefixEntry.prepared.reveal(rawReveal.sliceForRange(0, streamSplit.prefix))
                        }
                    }
                    val visiblePrefixSegments = prefixEntry.segments.filter { positioned ->
                        when (positioned.segment) {
                            is ContentSegment.Markdown -> positioned.firstTextOffset >= 0 &&
                                prefixReveal.text.length > positioned.start + positioned.firstTextOffset
                            else -> prefixReveal.text.length >= positioned.end
                        }
                    }
                    val suffixReveal = remember(suffixEntry.prepared, rawReveal, streamSplit.suffixStartOffset) {
                        suffixEntry.prepared.reveal(rawReveal.sliceForRange(streamSplit.suffixStartOffset, streamSplit.suffix))
                    }
                    val visibleSuffixSegments = suffixEntry.segments.filter { positioned ->
                        when (positioned.segment) {
                            is ContentSegment.Markdown -> positioned.firstTextOffset >= 0 &&
                                suffixReveal.text.length > positioned.start + positioned.firstTextOffset
                            else -> suffixReveal.text.length >= positioned.end
                        }
                    }

                    for ((index, positioned) in visiblePrefixSegments.withIndex()) {
                        if (index > 0) Spacer(Modifier.height(if (compactSpacing) 4.dp else 16.dp))
                        when (val segment = positioned.segment) {
                            is ContentSegment.Markdown -> MarkdownSafe(
                                content = segment.content,
                                visibleLength = (prefixReveal.text.length - positioned.start).coerceIn(0, segment.content.length),
                                reveal = if (prefixFullySettled) null else prefixReveal.takeIf { positioned == visiblePrefixSegments.lastOrNull() },
                                sourceOffset = positioned.start,
                                streaming = false,
                                highlightStreaming = false,
                                fontSize = fontSize,
                                markdown = markdown,
                                onContentChange = onContentChange,
                                textColor = effectiveColor,
                                headingColor = headingColor,
                                fontStyle = fontStyle,
                                compactSpacing = compactSpacing,
                            )
                            is ContentSegment.Latex -> richRenderer.LatexBlock(latex = segment.content, fontSize = fontSize)
                            is ContentSegment.InlineLatex -> richRenderer.InlineLatexSpan(latex = segment.content, fontSize = fontSize)
                            is ContentSegment.Mermaid -> richRenderer.MermaidBlock(code = segment.content, fontSize = fontSize)
                            is ContentSegment.ECharts -> richRenderer.EChartsBlock(optionJson = segment.content, fontSize = fontSize)
                            is ContentSegment.PlantUml -> richRenderer.PlantUmlBlock(code = segment.content, fontSize = fontSize)
                        }
                    }

                    if (visiblePrefixSegments.isNotEmpty() && visibleSuffixSegments.isNotEmpty()) {
                        val prefixLastSeg = visiblePrefixSegments.last().segment
                        val suffixFirstSeg = visibleSuffixSegments.first().segment
                        val prefixLastBlockType = if (prefixLastSeg is ContentSegment.Markdown) {
                            remember(prefixLastSeg.content) {
                                lastMarkdownBlockType(
                                    prefixLastSeg.content,
                                    ParsedMarkdownStateCache.shared.get(prefixLastSeg.content),
                                )
                            }
                        } else null
                        val suffixFirstBlockType = if (suffixFirstSeg is ContentSegment.Markdown) {
                            remember(suffixFirstSeg.content) {
                                firstMarkdownBlockType(suffixFirstSeg.content)
                            }
                        } else null
                        Spacer(
                            Modifier.height(
                                streamingSplitSeamGap(
                                    prefixLastSegment = prefixLastSeg,
                                    suffixFirstSegment = suffixFirstSeg,
                                    prefixLastBlockType = prefixLastBlockType,
                                    suffixFirstBlockType = suffixFirstBlockType,
                                    compactSpacing = compactSpacing,
                                    message = message,
                                ),
                            ),
                        )
                    }

                    for ((index, positioned) in visibleSuffixSegments.withIndex()) {
                        if (index > 0) Spacer(Modifier.height(if (compactSpacing) 4.dp else 16.dp))
                        when (val segment = positioned.segment) {
                            is ContentSegment.Markdown -> MarkdownSafe(
                                content = segment.content,
                                visibleLength = (suffixReveal.text.length - positioned.start).coerceIn(0, segment.content.length),
                                reveal = suffixReveal.takeIf { positioned == visibleSuffixSegments.lastOrNull() },
                                sourceOffset = positioned.start,
                                streaming = true,
                                highlightStreaming = isStreaming || rawReveal.text != markdown,
                                fontSize = fontSize,
                                markdown = markdown,
                                onContentChange = onContentChange,
                                textColor = effectiveColor,
                                headingColor = headingColor,
                                fontStyle = fontStyle,
                                compactSpacing = compactSpacing,
                            )
                            is ContentSegment.Latex -> richRenderer.LatexBlock(latex = segment.content, fontSize = fontSize)
                            is ContentSegment.InlineLatex -> richRenderer.InlineLatexSpan(latex = segment.content, fontSize = fontSize)
                            is ContentSegment.Mermaid -> richRenderer.MermaidBlock(code = segment.content, fontSize = fontSize)
                            is ContentSegment.ECharts -> richRenderer.EChartsBlock(optionJson = segment.content, fontSize = fontSize)
                            is ContentSegment.PlantUml -> richRenderer.PlantUmlBlock(code = segment.content, fontSize = fontSize)
                        }
                    }
                } else {
                    val preparedEntry = remember(markdown, isStreaming, message) {
                        PreparedReadingContentCache.shared.getOrPrepare(markdown, isStreaming, message)
                    }
                    val prepared = preparedEntry.prepared
                    val reveal = remember(prepared, rawReveal) { prepared.reveal(rawReveal) }
                    // 只在上游文本变化时划分富媒体片段，帧更新只改变可见终点。
                    val mergedSegments = preparedEntry.segments
                    val visibleSegments = mergedSegments.filter { positioned ->
                        when (positioned.segment) {
                            is ContentSegment.Markdown -> positioned.firstTextOffset >= 0 && reveal.text.length > positioned.start + positioned.firstTextOffset
                            else -> reveal.text.length >= positioned.end
                        }
                    }
                    for ((index, positioned) in visibleSegments.withIndex()) {
                        if (index > 0) Spacer(Modifier.height(if (compactSpacing) 4.dp else 16.dp))
                        when (val segment = positioned.segment) {
                            is ContentSegment.Markdown -> MarkdownSafe(
                                content = segment.content,
                                visibleLength = (reveal.text.length - positioned.start).coerceIn(0, segment.content.length),
                                reveal = reveal.takeIf { positioned == visibleSegments.lastOrNull() },
                                sourceOffset = positioned.start,
                                streaming = isStreaming,
                                highlightStreaming = isStreaming || rawReveal.text != markdown,
                                fontSize = fontSize,
                                markdown = prepared.source,
                                onContentChange = onContentChange,
                                textColor = effectiveColor,
                                headingColor = headingColor,
                                fontStyle = fontStyle,
                                compactSpacing = compactSpacing,
                            )
                            is ContentSegment.Latex -> richRenderer.LatexBlock(latex = segment.content, fontSize = fontSize)
                            is ContentSegment.InlineLatex -> richRenderer.InlineLatexSpan(latex = segment.content, fontSize = fontSize)
                            is ContentSegment.Mermaid -> richRenderer.MermaidBlock(code = segment.content, fontSize = fontSize)
                            is ContentSegment.ECharts -> richRenderer.EChartsBlock(optionJson = segment.content, fontSize = fontSize)
                            is ContentSegment.PlantUml -> richRenderer.PlantUmlBlock(code = segment.content, fontSize = fontSize)
                        }
                    }
                }

                if (isStreaming && showCursor) {
                    GenerationDots(Modifier.padding(start = 2.dp, top = 6.dp), dotSize = 5.dp, gap = 4.dp, lift = 3.dp)
                }
            }
        }
    }
}

internal const val INLINE_CODE_PADDING_ID = "infinity-inline-code-padding"

/** 行内代码相对正文的字号比例。 */
internal const val InlineCodeScale = 0.9f

/** 行内代码底块上下各收进的距离，单位为正文字号。 */
internal const val InlineCodeVerticalInset = 0.2f

/** 深色下默认正文相对 onSurface 的亮度比例。 */
internal const val ReadingBodyEmphasisDark = 0.85f

/** 默认正文颜色：深色主题下把 onSurface 向背景混合，得到不透明的较暗前景色；浅色主题保持不变。 */
internal fun readingBodyColor(onSurface: Color, background: Color): Color =
    if (background.luminance() >= 0.5f) onSurface else androidx.compose.ui.graphics.lerp(background, onSurface, ReadingBodyEmphasisDark)

/** 行内代码底色：深色下用很淡的前景色叠加，浅色沿用容器色。 */
internal fun inlineCodeBackground(colors: androidx.compose.material3.ColorScheme): Color =
    if (colors.background.luminance() >= 0.5f) colors.surfaceContainerHigh else colors.onSurface.copy(alpha = 0.10f)

/**
 * 行内代码内边距占位的替代文本。默认的 U+FFFD 会进入无障碍文本被读屏念成替换字符；
 * 不换行空格只被当作空白，且与 U+FFFD 一样不在占位与代码之间产生断行机会。
 */
internal const val INLINE_CODE_PADDING_ALTERNATE_TEXT = "\u00A0"
private val revealLiteralTypes = setOf(
    MarkdownTokenTypes.TEXT, MarkdownTokenTypes.SINGLE_QUOTE, MarkdownTokenTypes.DOUBLE_QUOTE,
    MarkdownTokenTypes.LPAREN, MarkdownTokenTypes.RPAREN, MarkdownTokenTypes.LBRACKET, MarkdownTokenTypes.RBRACKET,
    MarkdownTokenTypes.LT, MarkdownTokenTypes.GT, MarkdownTokenTypes.COLON, MarkdownTokenTypes.EXCLAMATION_MARK,
    MarkdownTokenTypes.BACKTICK, GFMTokenTypes.DOLLAR,
)

private val readingHeadingTypes = setOf(
    MarkdownElementTypes.ATX_1, MarkdownElementTypes.ATX_2, MarkdownElementTypes.ATX_3,
    MarkdownElementTypes.ATX_4, MarkdownElementTypes.ATX_5, MarkdownElementTypes.ATX_6,
    MarkdownElementTypes.SETEXT_1, MarkdownElementTypes.SETEXT_2,
)
private val readingListTypes = setOf(MarkdownElementTypes.ORDERED_LIST, MarkdownElementTypes.UNORDERED_LIST)
private val readingMediaTypes = setOf(MarkdownElementTypes.CODE_FENCE, MarkdownElementTypes.CODE_BLOCK, MarkdownElementTypes.BLOCK_QUOTE, GFMElementTypes.TABLE)

internal fun markdownReadingGap(
    previous: IElementType,
    next: IElementType,
    compact: Boolean = false,
    message: Boolean = false,
): Dp {
    if (compact) return 4.dp
    val gap = when {
        next in readingHeadingTypes -> 24
        previous in readingMediaTypes || next in readingMediaTypes -> 16
        previous in readingListTypes || next in readingListTypes -> 12
        previous in readingHeadingTypes -> 10
        else -> 16
    }
    // 列表每项上下各有 5dp；边界扣除首末项已有的内边距。
    val spacing = (gap - (if (previous in readingListTypes) 5 else 0) - (if (next in readingListTypes) 5 else 0)).dp
    return when {
        !message -> spacing
        next in readingHeadingTypes -> spacing * 1.09f
        else -> spacing * 0.98f
    }
}

private val referenceLinkTypes = setOf(MarkdownElementTypes.SHORT_REFERENCE_LINK, MarkdownElementTypes.FULL_REFERENCE_LINK)

/** 保留已解析节点，只有跨越可见终点的分支建立轻量视图，不重新运行 MarkdownParser。 */
internal fun visibleMarkdownNode(node: ASTNode, end: Int): ASTNode {
    if (node.endOffset <= end) return node
    // 渲染库按“首尾为方括号”截取引用标签，截断后会越界；未放完的引用链接按已放出的纯文本显示。
    if (node.type in referenceLinkTypes) return LeafASTNode(MarkdownTokenTypes.TEXT, node.startOffset, end)
    return object : ASTNode {
        override val type = node.type
        override val startOffset = node.startOffset.coerceAtMost(end)
        override val endOffset = node.endOffset.coerceAtMost(end)
        override val parent = node.parent
        override val children: List<ASTNode> by lazy {
            val visible = node.children.filter {
                val needsCompleteNode = it.type == MarkdownElementTypes.IMAGE ||
                    (type == MarkdownElementTypes.INLINE_LINK && it.type == MarkdownElementTypes.LINK_DESTINATION)
                it.startOffset < end && (!needsCompleteNode || it.endOffset <= end)
            }.map { visibleMarkdownNode(it, end) }
            when {
                type == MarkdownElementTypes.CODE_FENCE && visible.lastOrNull()?.type != MarkdownTokenTypes.CODE_FENCE_END ->
                    visible + LeafASTNode(MarkdownTokenTypes.CODE_FENCE_END, endOffset, endOffset)
                type == MarkdownElementTypes.CODE_SPAN && visible.lastOrNull()?.type != MarkdownTokenTypes.BACKTICK ->
                    visible + LeafASTNode(MarkdownTokenTypes.BACKTICK, endOffset, endOffset)
                type == MarkdownElementTypes.LINK_TEXT && visible.lastOrNull()?.type != MarkdownTokenTypes.RBRACKET ->
                    visible + LeafASTNode(MarkdownTokenTypes.RBRACKET, endOffset, endOffset)
                else -> visible
            }
        }
    }
}

/** 新字区间的显示样式：[alpha] 为不透明度系数，[tint] 为混入强调色的比例。 */
internal data class ReadingRevealRange(
    val start: Int,
    val end: Int,
    val alpha: Float,
    val tint: Float = 0f,
    val shadow: Shadow? = null,
)

internal fun readingRevealRange(
    start: Int,
    end: Int,
    age: Long,
    message: Boolean,
    accent: Color,
): ReadingRevealRange {
    val alpha = streamRevealAlpha(age)
    val tint = streamRevealTint(age)
    if (!message) return ReadingRevealRange(start, end, alpha, tint)
    val light = kotlin.math.sqrt(tint)
    val shadow = if (light > 0.04f) {
        Shadow(color = accent.copy(alpha = 0.58f * light), blurRadius = 2.4f + 4f * light)
    } else null
    return ReadingRevealRange(start, end, 0.43f + 0.57f * alpha, light, shadow)
}
internal data class ReadingMarkdownAnnotators(val base: MarkdownAnnotator, val tail: MarkdownAnnotator)

@Composable
internal fun rememberReadingMarkdownAnnotators(
    inlineCodeStyle: SpanStyle,
    textColor: Color,
    sourceOffset: Int,
    reveal: StreamRevealFrame?,
    accent: Color = textColor,
): ReadingMarkdownAnnotators {
    val message = LocalMessageReading.current
    val ranges = reveal?.recentRanges?.map {
        val age = reveal.nowNanos - it.revealedAtNanos
        readingRevealRange(it.start, it.end, age, message, accent)
    }.orEmpty()
    val base = remember(inlineCodeStyle, textColor) { readingMarkdownAnnotator(inlineCodeStyle, textColor, emptyList(), 0) }
    val tail = remember(base, ranges, sourceOffset, accent) {
        if (ranges.isEmpty()) base else readingMarkdownAnnotator(inlineCodeStyle, textColor, ranges, sourceOffset, accent)
    }
    return ReadingMarkdownAnnotators(base, tail)
}

internal fun readingMarkdownAnnotator(
    inlineCodeStyle: SpanStyle,
    textColor: Color,
    ranges: List<ReadingRevealRange>,
    sourceOffset: Int,
    accent: Color = textColor,
): MarkdownAnnotator = markdownAnnotator(config = markdownAnnotatorConfig(eolAsNewLine = true)) { source, node ->
    when {
        node.type == MarkdownElementTypes.CODE_SPAN -> {
            pushStyle(inlineCodeStyle)
            appendInlineContent(INLINE_CODE_PADDING_ID, INLINE_CODE_PADDING_ALTERNATE_TEXT)
            node.children.drop(1).dropLast(1).forEach { child -> appendRevealedLeaf(source, child, ranges, sourceOffset, textColor, accent) }
            appendInlineContent(INLINE_CODE_PADDING_ID, INLINE_CODE_PADDING_ALTERNATE_TEXT)
            pop()
            true
        }
        node.children.isEmpty() && node.type in revealLiteralTypes -> {
            appendRevealedLeaf(source, node, ranges, sourceOffset, textColor, accent)
            true
        }
        // 真正的公式已在分段时拆为 InlineLatex；GFM 仍会把 `$5 and $` 等货币片段解析为行内数学节点，
        // 渲染库对该节点不输出任何文字，这里按原文逐个叶子显示。
        node.type == GFMElementTypes.INLINE_MATH -> {
            fun appendLiteral(child: ASTNode) {
                if (child.children.isEmpty()) {
                    appendRevealedLeaf(source, child, ranges, sourceOffset, textColor, accent)
                } else {
                    child.children.forEach(::appendLiteral)
                }
            }
            node.children.forEach(::appendLiteral)
            true
        }
        else -> false
    }
}

private fun AnnotatedString.Builder.appendRevealedLeaf(
    source: String,
    node: ASTNode,
    ranges: List<ReadingRevealRange>,
    sourceOffset: Int,
    textColor: Color,
    accent: Color,
) {
    val start = length
    val text = node.getUnescapedTextInNode(source)
    append(text)
    ranges.forEach { range ->
        val overlapStart = maxOf(node.startOffset, range.start - sourceOffset)
        val overlapEnd = minOf(node.endOffset, range.end - sourceOffset)
        if (overlapStart < overlapEnd) {
            fun renderedOffset(offset: Int): Int = if (text.length == node.endOffset - node.startOffset) {
                offset - node.startOffset
            } else {
                LeafASTNode(node.type, node.startOffset, offset).getUnescapedTextInNode(source).length.coerceIn(0, text.length)
            }
            val from = start + renderedOffset(overlapStart)
            val to = start + renderedOffset(overlapEnd)
            if (from < to) {
                val color = lerp(textColor, accent.copy(alpha = textColor.alpha), range.tint)
                addStyle(SpanStyle(color = color.copy(alpha = color.alpha * range.alpha), shadow = range.shadow), from, to)
            }
        }
    }
}

internal data class ReadingInkInsets(val top: Int, val bottom: Int)

internal fun readingInkInsets(height: Int, firstInkTop: Float, lastInkBottom: Float): ReadingInkInsets {
    val top = kotlin.math.floor(firstInkTop).toInt().coerceIn(0, height)
    val bottom = (height - kotlin.math.ceil(lastInkBottom).toInt()).coerceIn(0, height - top)
    return ReadingInkInsets(top, bottom)
}

internal fun readingInkLineText(text: AnnotatedString, start: Int, end: Int): String {
    val placeholders = text.getStringAnnotations(start, end)
        .filter { it.item == INLINE_CODE_PADDING_ID }
        .sortedBy { it.start }
    if (placeholders.isEmpty()) return text.text.substring(start, end)
    return buildString {
        var cursor = start
        placeholders.forEach { placeholder ->
            val from = placeholder.start.coerceIn(start, end)
            val to = placeholder.end.coerceIn(start, end)
            if (from > cursor) append(text.text, cursor, from)
            cursor = maxOf(cursor, to)
        }
        if (cursor < end) append(text.text, cursor, end)
    }
}

private data class ReadingTextEdges(val modifier: Modifier, val onTextLayout: (TextLayoutResult) -> Unit)

/** 代码墨迹参照：含大写、升部、降部、竖线与括号，覆盖等宽字体常见代码行的上下外沿。 */
private const val CODE_INK_REFERENCE = "Hgjpqy|[](){}"

/**
 * 代码正文的上下裁切只由首末基线和字体参照外沿决定，不读取首末行实际文字。
 * 行高固定时可见高度等于基线跨度加常量：流式追加字符不改变高度，每多一行只增加一个行高。
 */
internal fun stableCodeInkInsets(
    height: Int,
    firstBaseline: Int,
    lastBaseline: Int,
    referenceInkTop: Int,
    referenceInkBottom: Int,
): ReadingInkInsets = readingInkInsets(
    height = height,
    firstInkTop = (firstBaseline + referenceInkTop).toFloat(),
    lastInkBottom = (lastBaseline + referenceInkBottom).toFloat(),
)

/** 代码正文的稳定裁切：参照外沿只随字体与字号变化，不随流式文字逐字变化。 */
@Composable
private fun rememberStableCodeEdges(style: TextStyle): Modifier {
    val inkMeasurer = rememberPlatformInkMeasurer(style)
    return remember(inkMeasurer) {
        val reference = inkMeasurer.measureBounds(CODE_INK_REFERENCE)
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val first = placeable[FirstBaseline]
            val last = placeable[LastBaseline]
            val specified = first != androidx.compose.ui.layout.AlignmentLine.Unspecified &&
                last != androidx.compose.ui.layout.AlignmentLine.Unspecified
            val insets = if (specified && !reference.isEmpty) {
                stableCodeInkInsets(placeable.height, first, last, reference.top, reference.bottom)
            } else ReadingInkInsets(0, 0)
            val baselines: Map<androidx.compose.ui.layout.AlignmentLine, Int> = if (specified) {
                mapOf(FirstBaseline to first - insets.top, LastBaseline to last - insets.top)
            } else emptyMap()
            layout(placeable.width, placeable.height - insets.top - insets.bottom, baselines) {
                placeable.placeRelative(0, -insets.top)
            }
        }
    }
}

@Composable
private fun rememberReadingTextEdges(style: TextStyle): ReadingTextEdges {
    val density = LocalDensity.current
    val insets = remember(style, density.density, density.fontScale) { mutableStateOf(ReadingInkInsets(0, 0)) }
    val inkMeasurer = rememberPlatformInkMeasurer(style)
    return remember(inkMeasurer, insets) {
        ReadingTextEdges(
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val top = insets.value.top.coerceAtMost(placeable.height)
                val bottom = insets.value.bottom.coerceAtMost(placeable.height - top)
                val baselines = mutableMapOf<androidx.compose.ui.layout.AlignmentLine, Int>()
                for (line in listOf(FirstBaseline, LastBaseline)) {
                    val value = placeable[line]
                    if (value != androidx.compose.ui.layout.AlignmentLine.Unspecified) baselines[line] = value - top
                }
                layout(placeable.width, placeable.height - top - bottom, baselines) { placeable.placeRelative(0, -top) }
            },
            onTextLayout = { result ->
                if (result.lineCount > 0) {
                    val text = result.layoutInput.text
                    fun bounds(line: Int): PlatformInkBounds {
                        val value = readingInkLineText(text, result.getLineStart(line), result.getLineEnd(line, visibleEnd = true))
                        return inkMeasurer.measureBounds(value)
                    }
                    val first = bounds(0)
                    val last = bounds(result.lineCount - 1)
                    if (!first.isEmpty && !last.isEmpty) {
                        insets.value = readingInkInsets(result.size.height, result.firstBaseline + first.top, result.lastBaseline + last.bottom)
                    }
                }
            },
        )
    }
}

@Composable
private fun ReadingMarkdownText(
    content: String,
    node: ASTNode,
    style: TextStyle,
    modifier: Modifier = Modifier,
    contentChildType: IElementType? = null,
) {
    val settings = annotatorSettings()
    val childNode = contentChildType?.let { node.findChildOfType(it) } ?: node
    val sliceStart = childNode.startOffset.coerceIn(0, content.length)
    val sliceEnd = childNode.endOffset.coerceIn(sliceStart, content.length)
    val blockSlice = content.substring(sliceStart, sliceEnd)
    val styled = remember(blockSlice, sliceStart, sliceEnd, childNode.type, settings, style) {
        buildAnnotatedString {
            pushStyle(style.toSpanStyle())
            buildMarkdownAnnotatedString(content, childNode, settings)
            pop()
        }
    }
    val edges = rememberReadingTextEdges(style)
    val hasImage = remember(blockSlice, sliceStart, sliceEnd, node.type) {
        fun containsImage(current: ASTNode): Boolean = current.type == MarkdownElementTypes.IMAGE || current.children.any(::containsImage)
        containsImage(node)
    }
    MarkdownElementText(
        content = styled,
        node = node,
        modifier = modifier.then(if (hasImage) Modifier else edges.modifier),
        style = style,
        onTextLayout = if (hasImage) null else { result, _ -> edges.onTextLayout(result) },
        sourceContent = content,
        extendedSpans = LocalMarkdownExtendedSpans.current.extendedSpans?.invoke(),
    )
}

@Composable
private fun ReadingMarkdownList(model: MarkdownComponentModel, ordered: Boolean) {
    val orderedHandler = LocalOrderedListHandler.current
    val bulletHandler = LocalBulletListHandler.current
    val depth = model.listDepth
    val style = if (ordered) model.typography.ordered else model.typography.bullet
    val padding = LocalMarkdownPadding.current
    val unindented = remember(padding) {
        if (padding.listIndent == 0.dp) padding else object : MarkdownPadding by padding {
            override val listIndent = 0.dp
        }
    }
    CompositionLocalProvider(LocalMarkdownPadding provides unindented) {
        // 嵌套列表借用末项底部留白补齐父子间距；只移动位置，不增加测量高度。
        Box(Modifier.offset(y = if (depth > 0) padding.listItemBottom else 0.dp)) {
            MarkdownListItems(
                content = model.content,
                node = model.node,
                depth = depth,
                markerModifier = { Modifier.widthIn(min = 16.dp).alignByBaseline() },
                listModifier = { Modifier.alignByBaseline() },
            ) { index, listNumber, child ->
                val marker = if (ordered) {
                    orderedHandler.transform(MarkdownTokenTypes.LIST_NUMBER, child?.getUnescapedTextInNode(model.content), index, listNumber, depth)
                } else {
                    bulletHandler.transform(MarkdownTokenTypes.LIST_BULLET, child?.getUnescapedTextInNode(model.content), index, listNumber, depth)
                }
                val edges = rememberReadingTextEdges(style)
                val markerStyle = if (LocalMessageReading.current) style.copy(color = MaterialTheme.colorScheme.primary) else style
                Text(marker.trimEnd(), modifier = edges.modifier, style = markerStyle, onTextLayout = edges.onTextLayout)
            }
        }
    }
}

@Composable
private fun ReadingBlockQuote(model: MarkdownComponentModel, compactSpacing: Boolean, fontSize: Int) {
    val message = LocalMessageReading.current
    val color = MaterialTheme.colorScheme.outlineVariant
    val description = LocalMarkdownA11yLabels.current.blockquote
    val components = LocalMarkdownComponents.current
    val blocks = model.node.children.filter { it.type != MarkdownTokenTypes.EOL && it.type != MarkdownTokenTypes.BLOCK_QUOTE && it.type != MarkdownTokenTypes.WHITE_SPACE }
    Box(Modifier.fillMaxWidth().semantics { contentDescription = description }) {
        if (!message) Box(Modifier.matchParentSize()) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(color))
        }
        val quote = if (message) Modifier.messageQuote(fontSize) else Modifier.padding(start = 15.dp)
        Column(Modifier.fillMaxWidth().then(quote)) {
            blocks.forEachIndexed { index, node ->
                if (index > 0) Spacer(Modifier.height(markdownReadingGap(blocks[index - 1].type, node.type, compactSpacing, message)))
                MarkdownElement(node, components, model.content, includeSpacer = false)
            }
        }
    }
}

@Composable
private fun ReadingCodeBlock(
    code: String,
    language: String?,
    fontSize: Int,
    onCodeChange: ((String) -> Unit)?,
    codeContent: @Composable () -> Unit,
) {
    val haptics = LocalInfinityHaptics.current
    val platformUiActions = LocalPlatformUiActions.current
    val clipboard = LocalClipboardManager.current
    val richRenderer = LocalMarkdownRichBlockRenderer.current
    val htmlExporter = richRenderer.rememberHtmlArtifactExporter()
    var expanded by remember { mutableStateOf(true) }
    var editing by remember { mutableStateOf(false) }
    var editedCode by remember(code) { mutableStateOf(code) }
    var copied by remember { mutableStateOf(false) }
    var htmlHandle by remember { mutableStateOf<Any?>(null) }
    var fullScreen by remember { mutableStateOf(false) }
    val isRenderableHtml = remember(language, code, richRenderer) { richRenderer.isRenderableHtml(language, code) }
    val languageName = language?.takeIf(String::isNotBlank) ?: stringResource(Res.string.code_block_plain_text)
    val copyDescription = stringResource(if (copied) Res.string.code_block_copied else Res.string.code_block_copy)
    val editDescription = stringResource(if (editing) Res.string.code_block_save else Res.string.code_block_edit)
    val fullScreenDescription = stringResource(Res.string.code_block_full_screen)
    val exportDescription = stringResource(Res.string.code_block_export_png)
    val lineCount = remember(code) { code.lineSequence().count() }
    val blockDescription = pluralStringResource(Res.plurals.code_block_description, lineCount, languageName, lineCount)
    LaunchedEffect(copied) { if (copied) { delay(2000); copied = false } }
    val message = LocalMessageReading.current
    val surface = if (message) Modifier.messageCodeSurface() else {
        Modifier.clip(InfinityShapeTokens.Medium).background(MaterialTheme.colorScheme.surfaceContainerLow)
    }
    Column(
        Modifier.fillMaxWidth().then(surface)
            .semantics { contentDescription = blockDescription },
    ) {
        val band = if (message) Modifier.height(40.dp).messageCodeHeader() else Modifier.height(36.dp)
        Box(Modifier.fillMaxWidth().then(band).testTag("CHAT_MARKDOWN_CODE_HEADER")) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.Center).wrapContentHeight(unbounded = true).height(48.dp).padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityIconButton(
                icon = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = stringResource(if (expanded) Res.string.common_cd_collapse else Res.string.common_cd_expand),
                onClick = { expanded = !expanded },
                size = InfinityIconButtonSize.Compact,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
            Text(
                languageName, Modifier.weight(1f),
                style = if (message) InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace) else InfinityTypography.labelSmall,
                color = if (message) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!editing && isRenderableHtml) {
                InfinityIconButton(
                    icon = Icons.Rounded.Fullscreen,
                    contentDescription = fullScreenDescription,
                    onClick = { fullScreen = true },
                    size = InfinityIconButtonSize.Compact,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
                if (htmlExporter != null) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Download,
                        contentDescription = exportDescription,
                        onClick = { htmlHandle?.let(htmlExporter) },
                        size = InfinityIconButtonSize.Compact,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            if (onCodeChange != null) {
                InfinityIconButton(
                    icon = if (editing) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = editDescription,
                    onClick = {
                        if (editing) onCodeChange(editedCode)
                        editing = !editing
                        expanded = true
                    },
                    size = InfinityIconButtonSize.Compact,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
            }
            InfinityIconButton(
                icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = copyDescription,
                onClick = {
                    if (platformUiActions !== NoopPlatformUiActions) {
                        platformUiActions.copyToClipboard(code)
                    } else {
                        clipboard.setText(AnnotatedString(code))
                    }
                    copied = true
                    haptics.perform(InfinityHapticEvent.CONFIRM)
                },
                size = InfinityIconButtonSize.Compact,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
        }
        }
        AnimatedVisibility(visible = expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
            Column(Modifier.fillMaxWidth()) {
                if (editing) {
                    InfinityTextField(
                        value = editedCode,
                        onValueChange = { editedCode = it },
                        textStyle = LocalMarkdownTypography.current.code.forInput(),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(top = if (message) 11.dp else 4.dp, bottom = 12.dp, end = 8.dp)
                            .testTag("CHAT_MARKDOWN_CODE_BODY"),
                    ) {
                        if (lineCount > 1) {
                            val style = LocalMarkdownTypography.current.code
                            androidx.compose.foundation.text.selection.DisableSelection {
                                Text(
                                    remember(lineCount) { (1..lineCount).joinToString("\n") },
                                    style = style.copy(textAlign = androidx.compose.ui.text.style.TextAlign.End),
                                    modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(.045f))
                                        .padding(horizontal = 8.dp).then(rememberStableCodeEdges(style)),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    softWrap = false,
                                )
                            }
                        }
                        Box(Modifier.weight(1f).padding(start = if (lineCount > 1) 6.dp else 16.dp)) { codeContent() }
                    }
                }
                if (!editing && isRenderableHtml) {
                    richRenderer.HtmlArtifactPreview(
                        code = code,
                        language = language,
                        fontSize = fontSize,
                        onHandleReady = { htmlHandle = it },
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
        }
    }
    if (fullScreen) richRenderer.HtmlArtifactFullscreen(code = code, fontSize = fontSize, onDismiss = { fullScreen = false })
}

/** 第一方宿主负责横向滚动，代码正文只绘制文字，墨迹两侧由容器内边距保护。 */
@Composable
private fun ReadingHighlightedCode(
    code: String,
    language: String?,
    style: TextStyle,
    highlightsBuilder: dev.snipme.highlights.Highlights.Builder,
    streaming: Boolean,
) {
    val inspection = androidx.compose.ui.platform.LocalInspectionMode.current
    fun highlight(source: String): AnnotatedString = synchronized(highlightsBuilder) {
        val syntax = language?.let(dev.snipme.highlights.model.SyntaxLanguage::getByName)
        val builder = highlightsBuilder.code(source)
        if (syntax != null) builder.language(syntax)
        val highlights = builder.build().getHighlights()
        buildAnnotatedString {
            append(source)
            highlights.forEach { highlight ->
                val span = when (highlight) {
                    is dev.snipme.highlights.model.ColorHighlight -> SpanStyle(color = Color(highlight.rgb).copy(alpha = 1f))
                    is dev.snipme.highlights.model.BoldHighlight -> SpanStyle(fontWeight = FontWeight.Bold)
                }
                addStyle(span, highlight.location.start, highlight.location.end)
            }
        }
    }
    val highlighted = if (inspection) {
        remember(code, language, highlightsBuilder) { highlight(code) }
    } else {
        val currentRequest = rememberUpdatedState(CodeHighlightRequest(code, streaming))
        val result by androidx.compose.runtime.produceState<AnnotatedString?>(null, language, highlightsBuilder) {
            collectCodeHighlights(
                requests = androidx.compose.runtime.snapshotFlow { currentRequest.value },
                nowMillis = { System.nanoTime() / 1_000_000L },
                highlight = { source -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { highlight(source) } },
                onHighlighted = { value = it },
            )
        }
        result
    }
    val visibleCode = remember(code, highlighted) { highlightedCodeWithUnstyledTail(code, highlighted) }
    // 代码正文按字体参照外沿固定裁切：按首末行实际墨迹裁切时，流式中末行有无降部、竖线会让高度逐字伸缩几像素。
    val edges = rememberStableCodeEdges(style)
    Text(visibleCode, style = style, softWrap = false, modifier = edges.testTag("CHAT_MARKDOWN_CODE_TEXT"))
}

internal val markdownCodeIndent = Regex("^(?: {4}| {0,3}\\t)")

internal fun safeTrimIndent(text: String): String {
    if (text.lines().any { markdownCodeIndent.containsMatchIn(it) && it.trimStart().isNotEmpty() }) {
        return text
    }
    return text.trimIndent()
}

internal fun prepareMarkdownForRendering(text: String, isStreaming: Boolean = false): String {
    val normalized = normalizeLatexDelimiters(text)
    val raw = if (isStreaming) sanitizeStreamingMarkdown(normalized) else normalized
    return collapseMarkdownBlankLines(repairCompressedMarkdownBoundaries(safeTrimIndent(raw)))
}

private val protectedAstNodeTypes = setOf(
    MarkdownElementTypes.CODE_FENCE,
    MarkdownElementTypes.CODE_BLOCK,
    MarkdownElementTypes.CODE_SPAN,
    MarkdownElementTypes.INLINE_LINK,
    MarkdownElementTypes.FULL_REFERENCE_LINK,
    MarkdownElementTypes.SHORT_REFERENCE_LINK,
    MarkdownElementTypes.LINK_DEFINITION,
    MarkdownElementTypes.AUTOLINK,
    MarkdownElementTypes.IMAGE,
)
private val protectedFormulaPattern = Regex("""\$\$[\s\S]*?\$\$|\$[^\$\n]+\$""")
private val compressedHrBeforeHeadingPattern = Regex("""[ \t]+---(?=#{1,6}(?!#))""")
private val danglingBoldBeforeNumberedPattern = Regex("""(?m)(^|[^\S\n])\*\*(?=\d{1,2}\.(?!\d)[^\s])""")
private val compressedHeadingPattern = Regex("""(?m)(^|(?<=[^\nA-Za-z0-9#]))[ \t]*(#{1,6})(?!#)[ \t]*([^\s#])""")
private val compressedOrderedListPattern = Regex("""(?m)(^|(?<=[^\nA-Za-z0-9.]))[ \t]*(\d{1,2})\.(?!\d)[ \t]*([^\s])""")
private val compressedBulletListPattern = Regex("""(?m)^([^:：\r\n]+[:：])[ \t]+([-*+])[ \t]+\S[^\r\n]*""")
private val bulletMarkerPattern = Regex("""(?<!\S)([-*+])[ \t]+(?=\S)""")
private val trivialBulletItemPattern = Regex("""[\d.]+|[A-Za-z]""")
private val compressedCodeFencePattern = Regex("""```(javascript|js|typescript|ts|kotlin|java|python|swift|go|rust|json|html|css)(?=(function|fun|class|const|let|var|import|def|public|private|val|return|\{|\[))""")
private val compressedHeadingTablePattern = Regex("""(#{1,6} [^|\n]+)(\|)""")
private val compressedTableDividerPattern = Regex("""\|\|[-:\s]*\|""")
private val compressedTableRowPattern = Regex("""\|\|[^|\n]+\|""")
private val compressedBlockquotePattern = Regex("""(?m)(?<![\n<>=-])[ \t]*(>)[ \t]*([^\s])""")

internal fun repairCompressedMarkdownBoundaries(text: String): String {
    if (text.isBlank()) return text

    val protectedMap = mutableMapOf<String, String>()
    var counter = 0

    fun protect(pattern: Regex, input: String): String =
        pattern.replace(input) { match ->
            val key = "\u0000MD${counter++}\u0000"
            protectedMap[key] = match.value
            key
        }

    val protectedNodes = mutableListOf<ASTNode>()
    fun collectProtectedNodes(node: ASTNode) {
        if (node.type in protectedAstNodeTypes) {
            protectedNodes += node
        } else {
            node.children.forEach(::collectProtectedNodes)
        }
    }

    // 由解析器确定边界，保护多反引号、围栏、缩进代码和带嵌套括号的链接。
    val hasProtectedSyntax = text.any { it == '`' || it == '~' || it == '[' || it == '<' } ||
        text.lineSequence().any { markdownCodeIndent.containsMatchIn(it) }
    if (hasProtectedSyntax) {
        collectProtectedNodes(MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(text))
    }
    var processed = StringBuilder(text).apply {
        protectedNodes.asReversed().forEach { node ->
            val key = "\u0000MD${counter++}\u0000"
            protectedMap[key] = text.substring(node.startOffset, node.endOffset)
            replace(node.startOffset, node.endOffset, key)
        }
    }.toString()
    // 公式作为整体保护，避免后续边界修复改变公式内部的 Markdown 字符。
    if ('$' in processed) {
        processed = protect(protectedFormulaPattern, processed)
    }

    if ("---" in processed) {
        processed = processed.replace(compressedHrBeforeHeadingPattern) {
            "\n\n---\n\n"
        }
    }

    // 只移除本行未配对的 `**`；`**3.标题**` 这类成对加粗属于正常强调。代码与链接已替换为占位符，不参与计数。
    if ("**" in processed) {
        processed = processed.replace(danglingBoldBeforeNumberedPattern) { match ->
            val lineStart = processed.lastIndexOf('\n', match.range.first) + 1
            val lineEnd = processed.indexOf('\n', match.range.last).let { if (it < 0) processed.length else it }
            val boldMarkers = boldMarkerPattern.findAll(processed.substring(lineStart, lineEnd)).count()
            if (boldMarkers % 2 == 0) match.value else match.groupValues[1]
        }
    }

    // 以竖线开头的行是表格行：单元格里的 `#`、编号和 `>` 是内容，拆行会破坏整张表格。
    fun inTableRow(index: Int): Boolean =
        processed.substring(processed.lastIndexOf('\n', index - 1) + 1, index).trimStart().startsWith('|')

    if ('#' in processed) {
        processed = processed.replace(compressedHeadingPattern) { match ->
            if (inTableRow(match.range.first)) return@replace match.value
            val needsBreak = match.range.first > 0 && processed[match.range.first - 1] != '\n'
            val prefix = if (needsBreak) "\n\n" else ""
            "$prefix${match.groupValues[2]} ${match.groupValues[3]}"
        }
    }

    if ('.' in processed) {
        processed = processed.replace(compressedOrderedListPattern) { match ->
            // 编号前只有行首强调标记（可带列表或引用前缀）时是加粗的编号标题，拆行会让强调标记裸露。
            val linePrefix = processed.substring(processed.lastIndexOf('\n', match.range.first - 1) + 1, match.range.first)
            if (emphasizedLineStartPattern.matches(linePrefix) || inTableRow(match.range.first)) return@replace match.value
            val needsBreak = match.range.first > 0 && processed[match.range.first - 1] != '\n'
            val prefix = if (needsBreak) "\n" else ""
            "$prefix${match.groupValues[2]}. ${match.groupValues[3]}"
        }
    }

    // 冒号后至少两个同类标记才提供压缩列表的结构证据；普通句、算式和已有列表保持原文。
    if (':' in processed || '：' in processed) {
        processed = processed.replace(compressedBulletListPattern) { list ->
            val line = list.value
            val prefix = list.groupValues[1]
            val body = line.substring(prefix.length).trimStart(' ', '\t')
            val markers = bulletMarkerPattern.findAll(body).toList()
            if (markers.size < 2 || markers.any { it.groupValues[1] != list.groupValues[2] }) {
                return@replace line
            }
            val items = markers.mapIndexed { index, marker ->
                val end = markers.getOrNull(index + 1)?.range?.first ?: body.length
                body.substring(marker.range.last + 1, end).trimEnd(' ', '\t')
            }
            if (items.any { it.isEmpty() || it.first().isDigit() || trivialBulletItemPattern.matches(it) }) {
                return@replace line
            }
            prefix + items.joinToString(separator = "\n", prefix = "\n") { "${list.groupValues[2]} $it" }
        }
    }

    if ("```" in processed) {
        processed = processed.replace(compressedCodeFencePattern) { match ->
            "```${match.groupValues[1]}\n"
        }
    }

    if ('|' in processed) {
        if ('#' in processed) {
            processed = processed.replace(compressedHeadingTablePattern) { match ->
                "${match.groupValues[1]}\n${match.groupValues[2]}"
            }
        }
        if ("||" in processed && (compressedTableDividerPattern.containsMatchIn(processed) || compressedTableRowPattern.containsMatchIn(processed))) {
            processed = processed.replace("||", "|\n|")
            processed = processed.lines().joinToString("\n") { line ->
                if (line.startsWith("|") && line.count { it == '|' } >= 2 && !line.endsWith("|")) {
                    "$line|"
                } else {
                    line
                }
            }
        }
    }

    if ('>' in processed) {
        processed = processed.replace(compressedBlockquotePattern) { match ->
            if (inTableRow(match.range.first)) return@replace match.value
            val prefix = if (match.range.first > 0) "\n" else ""
            "$prefix> ${match.groupValues[2]}"
        }
    }

    // 中日韩标点与星号定界符的交界修复；裸网址中的星号是字面量，先整体保护。
    if (
        processed.contains("http", ignoreCase = true) ||
        processed.contains("ftp", ignoreCase = true) ||
        processed.contains("www.", ignoreCase = true)
    ) {
        processed = protect(bareUrlPattern, processed)
    }
    processed = bridgeCjkEmphasisDelimiters(processed)

    for ((key, value) in protectedMap.entries.toList().asReversed()) {
        processed = processed.replace(key, value)
    }

    return processed
}

private val boldMarkerPattern = Regex("""(?<!\*)\*\*(?!\*)""")
private val bareUrlPattern = Regex("""(?i)\b(?:https?://|ftp://|www\.)[^\s<>\u0000]+""")
private val emphasizedLineStartPattern = Regex("""[ \t]*(?:(?:[-+*>]|\d{1,2}[.)])[ \t]+)*[*_]{1,3}""")

/** 同步解析的片段长度上限；更长的历史片段仍在后台解析。 */
private const val SYNC_MARKDOWN_PARSE_MAX_CHARS = 12_000

@Composable
private fun MarkdownSafe(
    content: String,
    visibleLength: Int = content.length,
    reveal: StreamRevealFrame? = null,
    sourceOffset: Int = 0,
    streaming: Boolean = false,
    highlightStreaming: Boolean = streaming,
    fontSize: Int,
    markdown: String,
    onContentChange: ((String) -> Unit)?,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    headingColor: Color = textColor,
    fontStyle: androidx.compose.ui.text.font.FontStyle? = null,
    compactSpacing: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var renderError by remember(content) { mutableStateOf(false) }
    // 使用 rememberUpdatedState 避免回调变化导致 components 重建
    val message = LocalMessageReading.current
    val currentMarkdown = rememberUpdatedState(markdown)
    val currentOnContentChange = rememberUpdatedState(onContentChange)
    val currentStreaming = rememberUpdatedState(highlightStreaming)

    if (renderError) {
        Text(
            text = content.take(visibleLength),
            modifier = modifier.fillMaxWidth(),
            style = LocalTextStyle.current
        )
        return
    }

    val richRenderer = LocalMarkdownRichBlockRenderer.current
    val mediaSlot = LocalMarkdownMediaSlot.current
    val hasWorkspaceMedia = mediaSlot.isWorkspaceMediaAvailable()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val highlightsBuilder = remember(isDark, richRenderer) {
        dev.snipme.highlights.Highlights.Builder().theme(richRenderer.syntaxTheme(isDark))
    }

    val components = remember(fontSize, fontStyle, highlightsBuilder, compactSpacing, richRenderer, mediaSlot) {
        markdownComponents(
            paragraph = { model -> ReadingMarkdownText(model.content, model.node, model.typography.paragraph) },
            orderedList = { model -> ReadingMarkdownList(model, ordered = true) },
            unorderedList = { model -> ReadingMarkdownList(model, ordered = false) },
            heading1 = anchoredHeading({ it.typography.h1 }, MarkdownTokenTypes.ATX_CONTENT, compactSpacing),
            heading2 = anchoredHeading({ it.typography.h2 }, MarkdownTokenTypes.ATX_CONTENT, compactSpacing),
            heading3 = anchoredHeading({ it.typography.h3 }, MarkdownTokenTypes.ATX_CONTENT, compactSpacing),
            heading4 = anchoredHeading({ it.typography.h4 }, MarkdownTokenTypes.ATX_CONTENT, compactSpacing),
            heading5 = anchoredHeading({ it.typography.h5 }, MarkdownTokenTypes.ATX_CONTENT, compactSpacing),
            heading6 = anchoredHeading({ it.typography.h6 }, MarkdownTokenTypes.ATX_CONTENT, compactSpacing),
            setextHeading1 = anchoredHeading({ it.typography.h1 }, MarkdownTokenTypes.SETEXT_CONTENT, compactSpacing),
            setextHeading2 = anchoredHeading({ it.typography.h2 }, MarkdownTokenTypes.SETEXT_CONTENT, compactSpacing),
            blockQuote = { model ->
                val rawText = model.node.getUnescapedTextInNode(model.content)
                val stripped = stripBlockQuoteMarkers(rawText)
                if (richRenderer.isGfmAlert(stripped)) {
                    richRenderer.GfmAlertBlock(
                        quoteContent = stripped,
                        fontSize = fontSize,
                    )
                } else {
                    ReadingBlockQuote(model, compactSpacing, fontSize)
                }
            },
            image = { model ->
                val link = model.node.findLinkDestination()
                    ?.getUnescapedTextInNode(model.content)

                val imageTarget = link?.let { classifyMarkdownImageUrl(it, rememberLegacyGeneratedRoots()) }
                if (imageTarget is MarkdownClassifiedImageTarget.Workspace) {
                    // 渲染库把段落内的工作区图片提升为块级元素后交到这里，按媒体类别绘制卡片。
                    mediaSlot.MediaReference(
                        path = imageTarget.path,
                        alt = model.node.findChildOfType(MarkdownElementTypes.INLINE_LINK)
                            ?.findChildOfType(MarkdownElementTypes.LINK_TEXT)
                            ?.getUnescapedTextInNode(model.content)
                            ?.removePrefix("[")?.removeSuffix("]")?.trim(),
                    )
                } else if (link != null && imageTarget != MarkdownClassifiedImageTarget.Blocked) {
                    var showLightbox by remember(link) { mutableStateOf(false) }
                    val imageData = LocalImageTransformer.current.transform(link)
                    if (imageData != null) {
                        val press = remember { MutableInteractionSource() }
                        Image(
                            painter = imageData.painter,
                            contentDescription = imageData.contentDescription,
                            // 图片本身没有容器，按下时整体变暗，不在图上叠圆角状态层。
                            modifier = Modifier
                                .fillMaxWidth()
                                .dimOnPress(press)
                                .clickable(interactionSource = press, indication = null) { showLightbox = true },
                            alignment = imageData.alignment,
                            contentScale = imageData.contentScale,
                            alpha = imageData.alpha,
                            colorFilter = imageData.colorFilter,
                        )
                        if (showLightbox) {
                            richRenderer.ImageLightbox(
                                imageUrl = link,
                                onDismiss = { showLightbox = false },
                            )
                        }
                    }
                }
            },
            table = { model ->
                richRenderer.TableBlock(
                    model = model,
                    fontSize = fontSize,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            codeFence = { model ->
                // 列表、引用块内的媒体围栏块同样按 Agent 选择的排版渲染。
                val mediaGroup = rememberMarkdownMediaGroup(model.node, model.content)
                if (mediaGroup != null) MarkdownMediaGroupBlock(mediaGroup) else MarkdownCodeFence(
                    content = model.content,
                    node = model.node,
                    style = model.typography.code,
                ) { code, language, style ->
                    ReadingCodeBlock(
                        code = code,
                        language = language,
                        fontSize = fontSize,
                        onCodeChange = if (currentOnContentChange.value != null) {
                            { newCode ->
                                currentOnContentChange.value?.invoke(
                                    replaceCodeInMarkdown(currentMarkdown.value, language, code, newCode)
                                )
                            }
                        } else null
                    ) {
                        ReadingHighlightedCode(
                            code = code,
                            language = language,
                            style = style,
                            highlightsBuilder = highlightsBuilder,
                            streaming = currentStreaming.value,
                        )
                    }
                }
            },
            codeBlock = { model ->
                MarkdownCodeBlock(
                    content = model.content,
                    node = model.node,
                    style = model.typography.code,
                ) { code, language, style ->
                    ReadingCodeBlock(
                        code = code,
                        language = language,
                        fontSize = fontSize,
                        onCodeChange = if (currentOnContentChange.value != null) {
                            { newCode ->
                                currentOnContentChange.value?.invoke(
                                    replaceCodeInMarkdown(currentMarkdown.value, language, code, newCode)
                                )
                            }
                        } else null
                    ) {
                        ReadingHighlightedCode(
                            code = code,
                            language = language,
                            style = style,
                            highlightsBuilder = highlightsBuilder,
                            streaming = currentStreaming.value,
                        )
                    }
                }
            },
            horizontalRule = { _ ->
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = if (compactSpacing) 3.dp else 12.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            },
            custom = { type, model ->
                when (type) {
                    MarkdownElementTypes.HTML_BLOCK -> {
                        MarkdownElementText(
                            content = model.content,
                            node = model.node,
                            style = model.typography.text
                        )
                    }
                }
            }
        )
    }

    val cachedParsedState = remember(content, streaming) {
        if (streaming) null else ParsedMarkdownStateCache.shared.get(content)
    }
    val parsedState: MarkdownRenderState = if (cachedParsedState != null) {
        cachedParsedState
    } else {
        // 历史消息同步解析：异步解析会先以空正文布局，解析完成后条目增高，把已滚到底部的尾消息挤出视口。
        // 流式片段与超长片段仍在后台解析，避免逐帧或单帧阻塞主线程。
        val parseImmediately = !streaming && content.length <= SYNC_MARKDOWN_PARSE_MAX_CHARS
        val liveState by rememberMarkdownState(
            content = content,
            retainState = true,
            immediate = parseImmediately,
        ).state.collectAsState()
        val currentLiveState = liveState
        remember(content, streaming, currentLiveState) {
            if (!streaming && currentLiveState is MarkdownRenderState.Success && currentLiveState.content == content) {
                ParsedMarkdownStateCache.shared.put(content, currentLiveState)
            }
            currentLiveState
        }
    }
    val compatiblePrefix = remember(parsedState, content) {
        (parsedState as? MarkdownRenderState.Success)?.content?.commonPrefixWith(content)?.length ?: 0
    }
    val visibleState = remember(parsedState, visibleLength, compatiblePrefix) {
        val success = parsedState as? MarkdownRenderState.Success
        if (success == null) parsedState else success.copy(node = visibleMarkdownNode(success.node, minOf(visibleLength, compatiblePrefix)))
    }
    val density = LocalDensity.current
    val inlinePadding = with(density) { 4.dp.toSp() }
    val inlineCorner = with(density) { 4.dp.toSp() }
    val inlineCodePaddingContent = remember(inlinePadding) {
        mapOf(INLINE_CODE_PADDING_ID to InlineTextContent(Placeholder(inlinePadding, 1.sp, PlaceholderVerticalAlign.Center)) {})
    }
    val resolvedTypography = richRenderer.markdownTypography(fontSize, fontStyle = fontStyle, headingColor = headingColor)
    // 行内代码缩到正文的 0.9 倍，深色下底色减淡，避免满屏底块连成一片。
    val inlineCodeStyle = resolvedTypography.inlineCode.toSpanStyle().copy(
        fontSize = (fontSize * InlineCodeScale).sp,
        background = if (message) MaterialTheme.colorScheme.primary.copy(alpha = 0.108f) else inlineCodeBackground(MaterialTheme.colorScheme),
        color = textColor,
    )
    val annotators = rememberReadingMarkdownAnnotators(inlineCodeStyle, textColor, sourceOffset, reveal, MaterialTheme.colorScheme.primary)
    val legacyRoots = rememberLegacyGeneratedRoots()
    val nestedInset = if (message) messageNestedInset(fontSize, density.fontScale) else 48.dp

    Markdown(
        state = visibleState,
        // 正文由流式放出器逐字显现。再次缓动文本容器尺寸会切掉末字及换行后的笔画。
        animations = if (message) com.mikepenz.markdown.model.markdownAnimations { this }
            else com.mikepenz.markdown.model.markdownAnimations(),
        annotator = annotators.base,
        imageTransformer = InfinityMarkdownImageTransformer,
        extendedSpans = markdownExtendedSpans {
            remember(inlineCorner, fontSize) {
                // 底块上下各收进约 0.2 个正文字号，相邻两行的底块之间留出间隙。
                val inset = (fontSize * InlineCodeVerticalInset).sp
                ExtendedSpans(InlineCodeSpanPainter(cornerRadius = inlineCorner, topMargin = inset, bottomMargin = inset))
            }
        },
        inlineContent = markdownInlineContent(inlineCodePaddingContent),
        dimens = markdownDimens(blockQuoteThickness = 3.dp, codeBackgroundCornerSize = 12.dp),
        padding = markdownPadding(
            block = 0.dp,
            list = 0.dp,
            listItemTop = if (compactSpacing) 1.dp else 5.dp,
            listItemBottom = if (compactSpacing) 1.dp else 5.dp,
            listIndent = 16.dp,
            codeBlock = PaddingValues(0.dp),
            blockQuote = PaddingValues(0.dp),
            blockQuoteText = PaddingValues(0.dp),
            blockQuoteBar = PaddingValues.Absolute(0.dp),
        ),
        colors = richRenderer.markdownColors(textColor = textColor),
        typography = resolvedTypography,
        components = components,
        modifier = modifier.fillMaxWidth(),
        success = { state, resolvedComponents, successModifier ->
            Column(modifier = successModifier) {
                val renderContent = state.content
                val tableAdapter = richRenderer.rememberTableMeasureAdapter(fontSize)
                val blocks = state.node.children.filter { it.type != MarkdownTokenTypes.EOL && it.type != MarkdownTokenTypes.WHITE_SPACE && it.type != MarkdownElementTypes.LINK_DEFINITION }
                blocks.forEachIndexed { index, node ->
                    if (index > 0) Spacer(Modifier.height(markdownReadingGap(blocks[index - 1].type, node.type, compactSpacing, message)))
                    key(node.startOffset, node.type) {
                        val containsWideContent = remember(node) { node.containsWideContentDescendant() }
                        val mediaGroup = if (node.type == MarkdownElementTypes.CODE_FENCE) rememberMarkdownMediaGroup(node, renderContent) else null
                        // 历史定稿块始终接收稳定的 annotators.base；仅实际覆盖 reveal.recentRanges 的活跃尾块接收 annotators.tail。
                        val blockHasRevealRanges = index == blocks.lastIndex && reveal != null && reveal.recentRanges.any { range ->
                            maxOf(node.startOffset, range.start - sourceOffset) < minOf(node.endOffset, range.end - sourceOffset)
                        }
                        CompositionLocalProvider(LocalMarkdownAnnotator provides if (blockHasRevealRanges) annotators.tail else annotators.base) {
                        when {
                            node.type == GFMElementTypes.TABLE -> {
                                val tableLayout = remember(renderContent, node.startOffset, node.endOffset, tableAdapter) {
                                    tableAdapter.measureTable(renderContent, node)
                                }
                                if (tableLayout == null) {
                                    MarkdownElement(node, resolvedComponents, renderContent)
                                } else {
                                    WideContentHost(
                                        text = "",
                                        textStyle = LocalMarkdownTypography.current.text,
                                        horizontalChrome = 0.dp,
                                        minimumContentWidth = tableLayout.totalWidth,
                                    ) {
                                        tableAdapter.RenderMeasuredTable(
                                            table = tableLayout,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }

                            containsWideContent && node.type != MarkdownElementTypes.CODE_FENCE && node.type != MarkdownElementTypes.CODE_BLOCK -> {
                                val minimumWidth = remember(
                                    renderContent,
                                    node.startOffset,
                                    node.endOffset,
                                    tableAdapter,
                                    nestedInset,
                                ) {
                                    nestedTableMinimumWidth(renderContent, node, tableAdapter, nestedInset)
                                }
                                val (codeSample, codeChrome) = remember(renderContent, node, hasWorkspaceMedia) {
                                    nestedCodeSizingSample(renderContent, node, skipMediaGroups = hasWorkspaceMedia)
                                }
                                if (minimumWidth == null && codeSample.isEmpty()) {
                                    MarkdownElement(node, resolvedComponents, renderContent)
                                } else {
                                    WideAwareContainer(
                                        node = node,
                                        components = resolvedComponents,
                                        content = renderContent,
                                        minimumWidth = minimumWidth ?: 0.dp,
                                        codeSample = codeSample,
                                        codeChrome = codeChrome,
                                    )
                                }
                            }

                            node.type == MarkdownElementTypes.PARAGRAPH -> {
                                // 独立的工作区媒体链接一次呈现，避免流式放出时先闪过半个文件名。
                                val whole = if (message && hasWorkspaceMedia && index == blocks.lastIndex) {
                                    (parsedState as? MarkdownRenderState.Success)?.node?.children?.lastOrNull()
                                } else null
                                val source = whole?.takeIf {
                                    it.type == node.type && it.startOffset == node.startOffset && it.endOffset <= compatiblePrefix
                                } ?: node
                                val mediaReferences = if (!hasWorkspaceMedia) null else remember(renderContent, source, legacyRoots) {
                                    markdownMediaOnlyReferences(source, renderContent, legacyRoots)
                                }
                                val standaloneCode = if (mediaReferences == null) standaloneInlineCode(node, renderContent) else null
                                if (mediaReferences != null) {
                                    MarkdownMediaBlock(mediaReferences)
                                } else if (standaloneCode == null) {
                                    MarkdownElement(node, resolvedComponents, renderContent)
                                } else {
                                    val codeStyle = LocalMarkdownTypography.current.inlineCode.copy(
                                        color = textColor,
                                        fontFamily = InfinityMonospace,
                                    )
                                    WideContentHost(
                                        text = standaloneCode,
                                        textStyle = codeStyle,
                                        horizontalChrome = 8.dp,
                                    ) {
                                        Text(
                                            text = standaloneCode,
                                            modifier = Modifier
                                                .background(
                                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    InfinityShapeTokens.XSmall,
                                                )
                                                .padding(horizontal = 4.dp),
                                            style = codeStyle,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }

                            mediaGroup != null -> MarkdownMediaGroupBlock(mediaGroup)

                            node.type == MarkdownElementTypes.CODE_FENCE -> MarkdownCodeFence(
                                content = renderContent,
                                node = node,
                                style = LocalMarkdownTypography.current.code,
                            ) { code, language, style ->
                                ReadingCodeBlock(
                                    code = code,
                                    language = language,
                                    fontSize = fontSize,
                                    onCodeChange = if (currentOnContentChange.value != null) {
                                        { newCode ->
                                            currentOnContentChange.value?.invoke(
                                                replaceCodeInMarkdown(
                                                    currentMarkdown.value,
                                                    language,
                                                    code,
                                                    newCode,
                                                ),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                ) {
                                    WideContentHost(
                                        text = code,
                                        textStyle = style,
                                        horizontalChrome = 4.dp,
                                    ) {
                                        ReadingHighlightedCode(
                                            code = code,
                                            language = language,
                                            style = style,
                                            highlightsBuilder = highlightsBuilder,
                                            streaming = highlightStreaming,
                                        )
                                    }
                                }
                            }

                            node.type == MarkdownElementTypes.CODE_BLOCK -> MarkdownCodeBlock(
                                content = renderContent,
                                node = node,
                                style = LocalMarkdownTypography.current.code,
                            ) { code, language, style ->
                                ReadingCodeBlock(
                                    code = code,
                                    language = language,
                                    fontSize = fontSize,
                                    onCodeChange = if (currentOnContentChange.value != null) {
                                        { newCode ->
                                            currentOnContentChange.value?.invoke(
                                                replaceCodeInMarkdown(
                                                    currentMarkdown.value,
                                                    language,
                                                    code,
                                                    newCode,
                                                ),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                ) {
                                    WideContentHost(
                                        text = code,
                                        textStyle = style,
                                        horizontalChrome = 4.dp,
                                    ) {
                                        ReadingHighlightedCode(
                                            code = code,
                                            language = language,
                                            style = style,
                                            highlightsBuilder = highlightsBuilder,
                                            streaming = highlightStreaming,
                                        )
                                    }
                                }
                            }

                            else -> MarkdownElement(node, resolvedComponents, renderContent)
                        }
                        }
                    }
                }
            }
        },
    )
}

/**
 * 为含任意深度 GFM 表格的完整容器提供第一方外层横向视口；容器正文仍交给官方 renderer，
 * 因而引用条、列表标记、缩进、遍历语义与普通 Markdown 路径保持一致。
 */
@Composable
private fun WideAwareContainer(
    node: ASTNode,
    components: MarkdownComponents,
    content: String,
    minimumWidth: androidx.compose.ui.unit.Dp,
    codeSample: String = "",
    codeChrome: Dp = 0.dp,
) {
    WideContentHost(
        text = codeSample,
        textStyle = LocalMarkdownTypography.current.code,
        horizontalChrome = codeChrome,
        minimumContentWidth = minimumWidth,
    ) {
        MarkdownElement(node, components, content)
    }
}

/**
 * 横向手势只在第一方顶层宿主注册；内部宽内容始终获得有限的显式宽度，避免向第三方组件回调传播无限约束。
 */
@Composable
private fun WideContentHost(
    text: String,
    textStyle: TextStyle,
    horizontalChrome: androidx.compose.ui.unit.Dp,
    minimumContentWidth: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val viewportWidth = maxWidth
        val lineWidths = remember(textStyle, density.density, density.fontScale, textMeasurer) { LogicalLineWidthCache() }
        val measuredTextWidthPx = remember(text, lineWidths) {
            lineWidths.widestLogicalLineWidthPx(text) { line ->
                textMeasurer.measure(
                    text = AnnotatedString(line),
                    style = textStyle,
                    softWrap = false,
                ).size.width
            }
        }
        val contentWidth = remember(
            measuredTextWidthPx,
            horizontalChrome,
            minimumContentWidth,
            density.density,
        ) {
            with(density) {
                maxOf(measuredTextWidthPx.toDp() + horizontalChrome, minimumContentWidth)
            }
        }
        val targetWidth = maxOf(viewportWidth, contentWidth)
        val overflows = contentWidth > viewportWidth
        val scrollState = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (overflows) Modifier.horizontalFadingEdges(scrollState, length = 24.dp) else Modifier)
                .horizontalScroll(scrollState)
                .testTag(UiTags.MARKDOWN_WIDE_CONTENT),
        ) {
            Box(modifier = Modifier.width(targetWidth)) {
                content()
            }
        }
    }
}

private val bracketBlockLatex = Regex("""\\\[(.*?)\\]""", RegexOption.DOT_MATCHES_ALL)
private val parenInlineLatex = Regex("""\\\((.*?)\\\)""")

/** 把 `\[...\]`、`\(...\)` 归一为美元定界符；代码与链接中的同形字符保持原文。 */
internal fun normalizeLatexDelimiters(text: String): String {
    var result = text
    if ("\\[" in result) {
        result = bracketBlockLatex.replaceOutside(result, markdownMathLiteralRanges(result)) {
            "$$\n${it.groupValues[1].trim()}\n$$"
        }
    }
    if ("\\(" in result) {
        result = parenInlineLatex.replaceOutside(result, markdownMathLiteralRanges(result)) {
            "$${it.groupValues[1].trim()}$"
        }
    }
    return result
}

private val streamingPartialFence = Regex("`{1,2}")
private val fenceLineStartPattern = Regex("""(?m)^```""")
private val singleDollarPattern = Regex("""(?<!\$)\$(?!\$)""")
private val doubleDollarPattern = Regex("""\$\$""")
private val inlineAndFenceCodePattern = Regex("""```[\s\S]*?```|`[^`]*`""")
private val slugWhitespacePattern = Regex("\\s+")
private val slugNonWordPattern = Regex("[^\\p{L}\\p{N}-]")
private val slugMultiDashPattern = Regex("-+")

internal fun sanitizeStreamingMarkdown(text: String): String {
    var result = text

    // Handle code block fences
    if ("```" in result) {
        val fenceCount = fenceLineStartPattern.findAll(result).count()
        if (fenceCount % 2 != 0) {
            val lastLine = result.substringAfterLast('\n')
            result += when {
                // 闭合围栏只到达一两个反引号时就地补全，避免它先作为代码行出现、围栏到齐后又消失，代码块先涨后缩。
                streamingPartialFence.matches(lastLine) -> "`".repeat(3 - lastLine.length)
                result.endsWith("\n") -> "```"
                else -> "\n```"
            }
        }
    }

    // 只统计代码与链接之外的美元符号，避免 `echo $$` 之类的字面量被当作未闭合公式截断后文。
    // 下方只删除尾部字符，已求出的区间在剩余文本中仍然有效。
    if ('$' in result) {
        val literalRanges = markdownMathLiteralRanges(result)

        // Handle inline math $...$
        val inlineMathCount = singleDollarPattern.findAllOutside(result, literalRanges).size
        if (inlineMathCount % 2 != 0) {
            if (result.endsWith("$")) {
                result = result.dropLast(1)
            }
        }

        // Handle block math $$...$$
        if ("$$" in result) {
            val blockMathMarkers = doubleDollarPattern.findAllOutside(result, literalRanges)
            if (blockMathMarkers.size % 2 != 0) {
                result = result.substring(0, blockMathMarkers.last().range.first)
            }
        }
    }

    // Handle streaming bold spans such as "**预" before the closing marker arrives.
    if ("**" in result) {
        val emphasisScan = if ('`' in result) inlineAndFenceCodePattern.replace(result, "") else result
        val boldMarkerCount = boldMarkerPattern.findAll(emphasisScan).count()
        if (boldMarkerCount % 2 != 0) {
            result += "**"
        }
    }

    return result
}


internal fun slugify(text: String): String {
    return text.trim()
        .replace(slugWhitespacePattern, "-")
        .replace(slugNonWordPattern, "")
        .lowercase()
        .replace(slugMultiDashPattern, "-")
        .trim('-')
        .takeIf { it.isNotEmpty() } ?: "heading"
}

private fun anchoredHeading(
    getStyle: (MarkdownComponentModel) -> TextStyle,
    contentChildType: IElementType,
    compactSpacing: Boolean,
): MarkdownComponent = { model ->
    val headingText = model.node.getUnescapedTextInNode(model.content)
    val slug = slugify(headingText)
    val headingDescription = stringResource(Res.string.chat_cd_heading, headingText)
    val major = when (model.node.type) {
        MarkdownElementTypes.ATX_1, MarkdownElementTypes.SETEXT_1,
        MarkdownElementTypes.ATX_2, MarkdownElementTypes.SETEXT_2 -> true
        else -> false
    }
    ReadingMarkdownText(
        content = model.content,
        node = model.node,
        style = getStyle(model),
        contentChildType = contentChildType,
        modifier = Modifier
            .messageHeadingRule(major)
            .testTag("heading-$slug")
            .semantics {
                heading()
                contentDescription = headingDescription
            }
    )
}
