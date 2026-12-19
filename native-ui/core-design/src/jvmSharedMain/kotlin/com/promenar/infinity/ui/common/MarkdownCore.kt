package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.compose.Markdown
import com.mikepenz.markdown.compose.components.MarkdownComponent
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownCodeFence
import com.mikepenz.markdown.compose.elements.MarkdownTable
import com.mikepenz.markdown.compose.elements.MarkdownText as MarkdownElementText
import com.mikepenz.markdown.compose.extendedspans.ExtendedSpans
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import com.mikepenz.markdown.model.markdownDimens
import com.mikepenz.markdown.model.markdownExtendedSpans
import com.mikepenz.markdown.model.markdownInlineContent
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.model.rememberMarkdownState
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import com.promenar.infinity.design.resources.Res
import com.promenar.infinity.design.resources.code_block_copied
import com.promenar.infinity.design.resources.code_block_copy
import com.promenar.infinity.design.resources.code_block_plain_text
import com.promenar.infinity.design.resources.markdown_cd_heading
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.ui.theme.InfinityInputLineBreak
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityReadingLineBreak
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.BoldHighlight
import dev.snipme.highlights.model.ColorHighlight
import dev.snipme.highlights.model.SyntaxLanguage
import dev.snipme.highlights.model.SyntaxTheme
import dev.snipme.highlights.model.SyntaxThemes
import java.net.URI
import kotlinx.coroutines.delay
import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.jetbrains.compose.resources.stringResource

/**
 * Markdown 文本分段模型：将标准 GFM 正文与可选富块（公式、Mermaid、ECharts、PlantUML）解耦。
 * `:core-design` 的 [MarkdownCore] 默认对富块提供零 WebView 纯 Compose 卡片降级，
 * `:shared` 可通过 [MarkdownCoreRichBlockSlot] 接入完整 32 个富媒体渲染器。
 */
sealed class ContentSegment {
    data class Markdown(val content: String) : ContentSegment()
    data class Latex(val content: String) : ContentSegment()
    data class InlineLatex(val content: String) : ContentSegment()
    data class Mermaid(val content: String) : ContentSegment()
    data class ECharts(val content: String) : ContentSegment()
    data class PlantUml(val content: String) : ContentSegment()
}

data class PositionedContentSegment(
    val segment: ContentSegment,
    val start: Int,
    val end: Int,
) {
    val firstTextOffset: Int =
        (segment as? ContentSegment.Markdown)?.content?.indexOfFirst { !it.isWhitespace() } ?: -1
}

/** 可选富块插槽：由宿主（如 Deck 聊天渲染层）按需处理非标准 GFM 富块或自定义表格。 */
interface MarkdownCoreRichBlockSlot {
    @Composable
    fun RenderSegment(segment: ContentSegment, fontSize: Int, modifier: Modifier = Modifier)

    @Composable
    fun RenderTable(model: MarkdownComponentModel, fontSize: Int, modifier: Modifier = Modifier) {
        MarkdownCoreDefaultTable(model = model, modifier = modifier)
    }
}

val LocalMarkdownCoreRichBlockSlot = staticCompositionLocalOf<MarkdownCoreRichBlockSlot?> { null }

const val INLINE_CODE_PADDING_ID = "infinity-inline-code-padding"
const val INLINE_CODE_PADDING_ALTERNATE_TEXT = "\u00A0"
const val InlineCodeScale = 0.9f
const val InlineCodeVerticalInset = 0.2f
const val ReadingBodyEmphasisDark = 0.85f

val markdownCodeIndent = Regex("^(?: {4}| {0,3}\\t)")

private val SAFE_EXTERNAL_URI_SCHEMES = setOf("http", "https", "mailto")
private val RECORDING_SEEK_PREFIX = "recording://seek/"
private val GFM_ALERT_REGEX = Regex("""^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*""", RegexOption.IGNORE_CASE)

/**
 * 安全解析录音时间码跳转链接 `recording://seek/<ms>`（允许可选查询后缀 `?`）。
 * 仅接受非负十进制整数毫秒值，拒绝负数、路径段注入、非数字或溢出输入。
 */
fun parseRecordingSeekMs(uri: String): Long? {
    val trimmed = uri.trim()
    if (!trimmed.startsWith(RECORDING_SEEK_PREFIX, ignoreCase = true)) return null
    val rawDigits = trimmed.substring(RECORDING_SEEK_PREFIX.length)
        .substringBefore('?')
        .substringBefore('#')
    if (rawDigits.isEmpty() || rawDigits.any { !it.isDigit() }) return null
    return rawDigits.toLongOrNull()?.takeIf { it >= 0L }
}

/** 校验 Markdown 外部链接是否属于安全协议（仅放行 `http`、`https`、`mailto`，阻断 `javascript:` / `file:` / `data:`）。 */
fun isSafeExternalMarkdownUri(uri: String): Boolean {
    val trimmed = uri.trim()
    if (trimmed.isEmpty()) return false
    val scheme = runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull() ?: return false
    return scheme in SAFE_EXTERNAL_URI_SCHEMES
}

/**
 * 构建支持 `recording://seek/<ms>` 时间码点击与外部安全协议过滤的 [UriHandler]。
 */
fun createMarkdownSafeUriHandler(
    baseUriHandler: UriHandler,
    onRecordingSeek: ((Long) -> Unit)? = null,
    validSeekOffsetsMs: Set<Long> = emptySet(),
    onCustomUri: ((String) -> Boolean)? = null,
): UriHandler = object : UriHandler {
    override fun openUri(uri: String) {
        val seekMs = parseRecordingSeekMs(uri)
        if (seekMs != null) {
            if (onRecordingSeek != null && (validSeekOffsetsMs.isEmpty() || seekMs in validSeekOffsetsMs)) {
                onRecordingSeek(seekMs)
            }
            return
        }
        if (onCustomUri?.invoke(uri) == true) return
        if (isSafeExternalMarkdownUri(uri)) {
            runCatching { baseUriHandler.openUri(uri.trim()) }
        }
    }
}

/** 默认正文颜色：深色主题下将 onSurface 向背景混合至 85% 减轻光渗，浅色主题保持原色。 */
fun readingBodyColor(onSurface: Color, background: Color): Color =
    if (background.luminance() >= 0.5f) onSurface else lerp(background, onSurface, ReadingBodyEmphasisDark)

/** 行内代码底色：深色下用 10% 前景色柔和叠加，浅色沿用容器色。 */
fun inlineCodeBackground(colors: ColorScheme): Color =
    if (colors.background.luminance() >= 0.5f) colors.surfaceContainerHigh else colors.onSurface.copy(alpha = 0.10f)

fun readingInkLineText(text: AnnotatedString, start: Int, end: Int): String {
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

fun stripBlockQuoteMarkers(text: String): String =
    text.lineSequence()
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

fun splitRichSegments(text: String): List<ContentSegment> =
    splitPositionedRichSegments(text).map { it.segment }

fun splitPositionedRichSegments(text: String): List<PositionedContentSegment> {
    val blockPattern = Regex(
        """(?s)```(mermaid|echarts|plantuml)\s*\n(.*?)\n```""",
        RegexOption.IGNORE_CASE,
    )
    val latexPattern = Regex("""\$\$(.+?)\$\$""", RegexOption.DOT_MATCHES_ALL)
    val inlineLatexPattern = Regex("""(?<![\\\$])\$(?!\$)(?!\s)([^\$\n]+?)(?<!\s)(?<!\\)\$(?!\$)(?!\d)""")
    val literalRanges = if ('$' in text) markdownMathLiteralRanges(text) else emptyList()

    data class RichSpan(val start: Int, val end: Int, val segment: ContentSegment)

    val spans = mutableListOf<RichSpan>()
    for (m in blockPattern.findAll(text)) {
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
    for (m in latexPattern.findAllOutside(text, literalRanges)) {
        if (spans.none { it.start <= m.range.first && m.range.last < it.end }) {
            spans.add(RichSpan(m.range.first, m.range.last + 1, ContentSegment.Latex(m.groupValues[1].trim())))
        }
    }
    for (m in inlineLatexPattern.findAllOutside(text, literalRanges)) {
        if (spans.none { it.start <= m.range.first && m.range.last < it.end }) {
            spans.add(RichSpan(m.range.first, m.range.last + 1, ContentSegment.InlineLatex(m.groupValues[1].trim())))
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

private val bracketBlockLatex = Regex("""\\\[(.*?)\\]""", RegexOption.DOT_MATCHES_ALL)
private val parenInlineLatex = Regex("""\\\((.*?)\\\)""")

/** 将 `\[...\]`、`\(...\)` 归一为美元定界符；代码与链接中的同形字符保持原文。 */
fun normalizeLatexDelimiters(text: String): String {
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

fun safeTrimIndent(text: String): String {
    if (text.lines().any { markdownCodeIndent.containsMatchIn(it) && it.trimStart().isNotEmpty() }) {
        return text
    }
    return text.trimIndent()
}

private val streamingPartialFence = Regex("`{1,2}")

fun sanitizeStreamingMarkdown(text: String): String {
    var result = text
    val fenceCount = Regex("""(?m)^```""").findAll(result).count()
    if (fenceCount % 2 != 0) {
        val lastLine = result.substringAfterLast('\n')
        result += when {
            streamingPartialFence.matches(lastLine) -> "`".repeat(3 - lastLine.length)
            result.endsWith("\n") -> "```"
            else -> "\n```"
        }
    }
    val literalRanges = if ('$' in result) markdownMathLiteralRanges(result) else emptyList()
    val inlineMathCount = Regex("""(?<!\$)\$(?!\$)""").findAllOutside(result, literalRanges).size
    if (inlineMathCount % 2 != 0 && result.endsWith("$")) {
        result = result.dropLast(1)
    }
    val blockMathMarkers = Regex("""\$\$""").findAllOutside(result, literalRanges)
    if (blockMathMarkers.size % 2 != 0) {
        result = result.substring(0, blockMathMarkers.last().range.first)
    }
    val emphasisScan = Regex("""```[\s\S]*?```|`[^`]*`""").replace(result, "")
    val boldMarkerCount = Regex("""(?<!\*)\*\*(?!\*)""").findAll(emphasisScan).count()
    if (boldMarkerCount % 2 != 0) {
        result += "**"
    }
    return result
}

private val boldMarkerPattern = Regex("""(?<!\*)\*\*(?!\*)""")
private val bareUrlPattern = Regex("""(?i)\b(?:https?://|ftp://|www\.)[^\s<>\u0000]+""")
private val emphasizedLineStartPattern = Regex("""[ \t]*(?:(?:[-+*>]|\d{1,2}[.)])[ \t]+)*[*_]{1,3}""")

fun prepareMarkdownForRendering(text: String, isStreaming: Boolean = false): String {
    val normalized = normalizeLatexDelimiters(text)
    val raw = if (isStreaming) sanitizeStreamingMarkdown(normalized) else normalized
    return collapseMarkdownBlankLines(repairCompressedMarkdownBoundaries(safeTrimIndent(raw)))
}

fun repairCompressedMarkdownBoundaries(text: String): String {
    if (text.isBlank()) return text
    val protectedMap = mutableMapOf<String, String>()
    var counter = 0

    fun protect(pattern: Regex, input: String): String =
        pattern.replace(input) { match ->
            val key = "\u0000MD${counter++}\u0000"
            protectedMap[key] = match.value
            key
        }

    val protectedTypes = setOf(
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
    val protectedNodes = mutableListOf<ASTNode>()
    fun collectProtectedNodes(node: ASTNode) {
        if (node.type in protectedTypes) {
            protectedNodes += node
        } else {
            node.children.forEach(::collectProtectedNodes)
        }
    }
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
    processed = protect(Regex("""\$\$[\s\S]*?\$\$|\$[^\$\n]+\$"""), processed)

    processed = processed.replace(Regex("""[ \t]+---(?=#{1,6}(?!#))""")) { "\n\n---\n\n" }
    processed = processed.replace(Regex("""(?m)(^|[^\S\n])\*\*(?=\d{1,2}\.(?!\d)[^\s])""")) { match ->
        val lineStart = processed.lastIndexOf('\n', match.range.first) + 1
        val lineEnd = processed.indexOf('\n', match.range.last).let { if (it < 0) processed.length else it }
        val boldMarkers = boldMarkerPattern.findAll(processed.substring(lineStart, lineEnd)).count()
        if (boldMarkers % 2 == 0) match.value else match.groupValues[1]
    }

    fun inTableRow(index: Int): Boolean =
        processed.substring(processed.lastIndexOf('\n', index - 1) + 1, index).trimStart().startsWith('|')

    processed = processed.replace(Regex("""(?m)(^|(?<=[^\nA-Za-z0-9#]))[ \t]*(#{1,6})(?!#)[ \t]*([^\s#])""")) { match ->
        if (inTableRow(match.range.first)) return@replace match.value
        val needsBreak = match.range.first > 0 && processed[match.range.first - 1] != '\n'
        val prefix = if (needsBreak) "\n\n" else ""
        "$prefix${match.groupValues[2]} ${match.groupValues[3]}"
    }

    processed = processed.replace(Regex("""(?m)(^|(?<=[^\nA-Za-z0-9.]))[ \t]*(\d{1,2})\.(?!\d)[ \t]*([^\s])""")) { match ->
        val linePrefix = processed.substring(processed.lastIndexOf('\n', match.range.first - 1) + 1, match.range.first)
        if (emphasizedLineStartPattern.matches(linePrefix) || inTableRow(match.range.first)) return@replace match.value
        val needsBreak = match.range.first > 0 && processed[match.range.first - 1] != '\n'
        val prefix = if (needsBreak) "\n" else ""
        "$prefix${match.groupValues[2]}. ${match.groupValues[3]}"
    }

    val compressedBulletList = Regex("""(?m)^([^:：\r\n]+[:：])[ \t]+([-*+])[ \t]+\S[^\r\n]*""")
    val bulletMarker = Regex("""(?<!\S)([-*+])[ \t]+(?=\S)""")
    processed = processed.replace(compressedBulletList) { list ->
        val line = list.value
        val prefix = list.groupValues[1]
        val body = line.substring(prefix.length).trimStart(' ', '\t')
        val markers = bulletMarker.findAll(body).toList()
        if (markers.size < 2 || markers.any { it.groupValues[1] != list.groupValues[2] }) {
            return@replace line
        }
        val items = markers.mapIndexed { index, marker ->
            val end = markers.getOrNull(index + 1)?.range?.first ?: body.length
            body.substring(marker.range.last + 1, end).trimEnd(' ', '\t')
        }
        if (items.any { it.isEmpty() || it.first().isDigit() || it.matches(Regex("""[\d.]+|[A-Za-z]""")) }) {
            return@replace line
        }
        prefix + items.joinToString(separator = "\n", prefix = "\n") { "${list.groupValues[2]} $it" }
    }

    processed = processed.replace(
        Regex("""```(javascript|js|typescript|ts|kotlin|java|python|swift|go|rust|json|html|css)(?=(function|fun|class|const|let|var|import|def|public|private|val|return|\{|\[))"""),
    ) { match -> "```${match.groupValues[1]}\n" }

    processed = processed.replace(Regex("""(#{1,6} [^|\n]+)(\|)""")) { match ->
        "${match.groupValues[1]}\n${match.groupValues[2]}"
    }
    if (processed.contains(Regex("""\|\|[-:\s]*\|""")) || processed.contains(Regex("""\|\|[^|\n]+\|"""))) {
        processed = processed.replace("||", "|\n|")
        processed = processed.lines().joinToString("\n") { line ->
            if (line.startsWith("|") && line.count { it == '|' } >= 2 && !line.endsWith("|")) "$line|" else line
        }
    }

    processed = processed.replace(Regex("""(?m)(?<![\n<>=-])[ \t]*(>)[ \t]*([^\s])""")) { match ->
        if (inTableRow(match.range.first)) return@replace match.value
        val prefix = if (match.range.first > 0) "\n" else ""
        "$prefix> ${match.groupValues[2]}"
    }

    processed = protect(bareUrlPattern, processed)
    processed = bridgeCjkEmphasisDelimiters(processed)

    for ((key, value) in protectedMap.entries.toList().asReversed()) {
        processed = processed.replace(key, value)
    }
    return processed
}

fun slugify(text: String): String =
    text.trim()
        .replace(Regex("\\s+"), "-")
        .replace(Regex("[^\\p{L}\\p{N}-]"), "")
        .lowercase()
        .replace(Regex("-+"), "-")
        .trim('-')
        .takeIf { it.isNotEmpty() } ?: "heading"

@Composable
fun markdownCoreColors(textColor: Color = MaterialTheme.colorScheme.onSurface): MarkdownColors = markdownColor(
    text = textColor,
    codeBackground = MaterialTheme.colorScheme.surfaceContainerLow,
    inlineCodeBackground = inlineCodeBackground(MaterialTheme.colorScheme),
    dividerColor = MaterialTheme.colorScheme.outlineVariant,
    tableBackground = MaterialTheme.colorScheme.surfaceContainer,
)

@Composable
fun markdownCoreTypography(
    baseFontSize: Int = 15,
    fontStyle: FontStyle? = null,
    headingColor: Color = Color.Unspecified,
): MarkdownTypography {
    val body = InfinityTypography.bodyMedium.copy(
        fontSize = baseFontSize.sp,
        lineHeight = (baseFontSize * 1.6).sp,
        letterSpacing = 0.01.em,
        fontStyle = fontStyle,
        lineBreak = InfinityReadingLineBreak,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    fun heading(level: Int): TextStyle {
        val multiplier = when (level) {
            1 -> 1.35
            2 -> 1.2
            3 -> 1.1
            else -> 1.0
        }
        val size = (baseFontSize * multiplier).sp
        return InfinityTypography.titleMedium.copy(
            fontSize = size,
            fontWeight = FontWeight.SemiBold,
            lineHeight = (size.value * 1.35).sp,
            fontStyle = fontStyle,
            color = headingColor,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
        )
    }
    val code = InfinityTypography.bodySmall.copy(
        fontSize = 13.sp,
        fontFamily = InfinityMonospace,
        lineHeight = 20.sp,
        fontStyle = fontStyle,
        lineBreak = InfinityInputLineBreak,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    return markdownTypography(
        h1 = heading(1),
        h2 = heading(2),
        h3 = heading(3),
        h4 = heading(4),
        h5 = heading(5),
        h6 = heading(6),
        text = body,
        code = code,
        inlineCode = body.copy(fontFamily = InfinityMonospace),
        paragraph = body,
        ordered = body,
        bullet = body,
        list = body,
        quote = body,
    )
}

fun markdownCoreSyntaxTheme(isDark: Boolean): SyntaxTheme = SyntaxThemes.atom(isDark)

/**
 * 轻量纯 Compose GFM 渲染组件（零 WebView、零 32 个聊天业务渲染器耦合）：
 * - 原生支持标题、列表、粗斜体（含 CJK 标点交界修复）、GFM 表格、代码块语法高亮与复制、引用与 GFM 提示块；
 * - 原生支持录音时间码点击链接 `recording://seek/<ms>`（通过 [onRecordingSeek] 与 [validRecordingSeekMs] 安全校验）及外部安全协议过滤；
 * - 预留可选 [richBlockRenderer]（默认读取 [LocalMarkdownCoreRichBlockSlot]），供宿主按需挂载富媒体块。
 */
@Composable
fun MarkdownCore(
    markdown: String,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
    fontSize: Int = 15,
    overrideColor: Color? = null,
    fontStyle: FontStyle? = null,
    compactSpacing: Boolean = false,
    onRecordingSeek: ((Long) -> Unit)? = null,
    validRecordingSeekMs: Set<Long> = emptySet(),
    onCustomUri: ((String) -> Boolean)? = null,
    richBlockRenderer: MarkdownCoreRichBlockSlot? = LocalMarkdownCoreRichBlockSlot.current,
) {
    val processed = remember(markdown, isStreaming) {
        prepareMarkdownForRendering(markdown, isStreaming)
    }
    val segments = remember(processed) { splitRichSegments(processed) }
    val currentStyle = LocalTextStyle.current
    val inheritedColor = overrideColor ?: currentStyle.color.takeUnless { it == Color.Unspecified }
    val scheme = MaterialTheme.colorScheme
    val headingColor = inheritedColor ?: scheme.onSurface
    val effectiveColor = inheritedColor ?: readingBodyColor(scheme.onSurface, scheme.background)
    val baseUriHandler = LocalUriHandler.current
    val safeUriHandler = remember(baseUriHandler, onRecordingSeek, validRecordingSeekMs, onCustomUri) {
        createMarkdownSafeUriHandler(
            baseUriHandler = baseUriHandler,
            onRecordingSeek = onRecordingSeek,
            validSeekOffsetsMs = validRecordingSeekMs,
            onCustomUri = onCustomUri,
        )
    }
    val typography = markdownCoreTypography(baseFontSize = fontSize, fontStyle = fontStyle, headingColor = headingColor)

    CompositionLocalProvider(
        LocalTextStyle provides typography.text.copy(color = effectiveColor),
        LocalContentColor provides effectiveColor,
        LocalUriHandler provides safeUriHandler,
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compactSpacing) 4.dp else 12.dp),
        ) {
            segments.forEach { segment ->
                when (segment) {
                    is ContentSegment.Markdown -> {
                        if (segment.content.isNotBlank()) {
                            MarkdownCoreChunk(
                                content = segment.content,
                                fontSize = fontSize,
                                textColor = effectiveColor,
                                typography = typography,
                                compactSpacing = compactSpacing,
                                richBlockRenderer = richBlockRenderer,
                            )
                        }
                    }
                    else -> {
                        if (richBlockRenderer != null) {
                            richBlockRenderer.RenderSegment(segment = segment, fontSize = fontSize, modifier = Modifier.fillMaxWidth())
                        } else {
                            MarkdownCoreRichFallbackCard(segment = segment, fontSize = fontSize)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownCoreChunk(
    content: String,
    fontSize: Int,
    textColor: Color,
    typography: MarkdownTypography,
    compactSpacing: Boolean,
    richBlockRenderer: MarkdownCoreRichBlockSlot?,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val highlightsBuilder = remember(isDark) {
        Highlights.Builder().theme(markdownCoreSyntaxTheme(isDark))
    }
    val density = LocalDensity.current
    val inlinePadding = with(density) { 4.dp.toSp() }
    val inlineCorner = with(density) { 4.dp.toSp() }
    val inlineCodePaddingContent = remember(inlinePadding) {
        mapOf(INLINE_CODE_PADDING_ID to InlineTextContent(Placeholder(inlinePadding, 1.sp, PlaceholderVerticalAlign.Center)) {})
    }
    val inlineCodeStyle = typography.inlineCode.toSpanStyle().copy(
        fontSize = (fontSize * InlineCodeScale).sp,
        background = inlineCodeBackground(MaterialTheme.colorScheme),
        color = textColor,
    )
    val annotator = remember(inlineCodeStyle) { markdownCoreAnnotator(inlineCodeStyle) }
    val parsedState by rememberMarkdownState(
        content = content,
        retainState = true,
        immediate = content.length <= 12_000,
    ).state.collectAsState()

    val components = remember(fontSize, compactSpacing, highlightsBuilder, richBlockRenderer) {
        markdownComponents(
            heading1 = coreHeadingComponent { it.typography.h1 },
            heading2 = coreHeadingComponent { it.typography.h2 },
            heading3 = coreHeadingComponent { it.typography.h3 },
            heading4 = coreHeadingComponent { it.typography.h4 },
            heading5 = coreHeadingComponent { it.typography.h5 },
            heading6 = coreHeadingComponent { it.typography.h6 },
            setextHeading1 = coreHeadingComponent { it.typography.h1 },
            setextHeading2 = coreHeadingComponent { it.typography.h2 },
            blockQuote = { model ->
                val stripped = stripBlockQuoteMarkers(model.node.getUnescapedTextInNode(model.content))
                if (GFM_ALERT_REGEX.containsMatchIn(stripped)) {
                    MarkdownCoreGfmAlertCard(quoteContent = stripped, fontSize = fontSize)
                } else {
                    MarkdownCoreBlockQuote(model = model)
                }
            },
            table = { model ->
                if (richBlockRenderer != null) {
                    richBlockRenderer.RenderTable(model = model, fontSize = fontSize, modifier = Modifier.fillMaxWidth())
                } else {
                    MarkdownCoreDefaultTable(model = model, modifier = Modifier.fillMaxWidth())
                }
            },
            codeFence = { model ->
                MarkdownCodeFence(
                    content = model.content,
                    node = model.node,
                    style = model.typography.code,
                ) { code, language, style ->
                    MarkdownCoreCodeBlock(
                        code = code,
                        language = language,
                        style = style,
                        highlightsBuilder = highlightsBuilder,
                    )
                }
            },
            codeBlock = { model ->
                MarkdownCodeBlock(
                    content = model.content,
                    node = model.node,
                    style = model.typography.code,
                ) { code, language, style ->
                    MarkdownCoreCodeBlock(
                        code = code,
                        language = language,
                        style = style,
                        highlightsBuilder = highlightsBuilder,
                    )
                }
            },
            horizontalRule = {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = if (compactSpacing) 3.dp else 10.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
            },
        )
    }

    Markdown(
        state = parsedState,
        colors = markdownCoreColors(textColor = textColor),
        typography = typography,
        annotator = annotator,
        extendedSpans = markdownExtendedSpans {
            remember(inlineCorner, fontSize) {
                val inset = (fontSize * InlineCodeVerticalInset).sp
                ExtendedSpans(InlineCodeSpanPainter(cornerRadius = inlineCorner, topMargin = inset, bottomMargin = inset))
            }
        },
        inlineContent = markdownInlineContent(inlineCodePaddingContent),
        dimens = markdownDimens(blockQuoteThickness = 3.dp, codeBackgroundCornerSize = 12.dp),
        padding = markdownPadding(
            block = if (compactSpacing) 4.dp else 8.dp,
            list = 2.dp,
            listItemTop = if (compactSpacing) 1.dp else 4.dp,
            listItemBottom = if (compactSpacing) 1.dp else 4.dp,
            listIndent = 16.dp,
            codeBlock = PaddingValues(0.dp),
        ),
        components = components,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun markdownCoreAnnotator(inlineCodeStyle: SpanStyle): MarkdownAnnotator =
    markdownAnnotator(config = markdownAnnotatorConfig(eolAsNewLine = true)) { source, node ->
        when {
            node.type == MarkdownElementTypes.CODE_SPAN -> {
                pushStyle(inlineCodeStyle)
                appendInlineContent(INLINE_CODE_PADDING_ID, INLINE_CODE_PADDING_ALTERNATE_TEXT)
                node.children.drop(1).dropLast(1).forEach { child ->
                    append(child.getUnescapedTextInNode(source))
                }
                appendInlineContent(INLINE_CODE_PADDING_ID, INLINE_CODE_PADDING_ALTERNATE_TEXT)
                pop()
                true
            }
            node.type == GFMElementTypes.INLINE_MATH -> {
                fun appendLiteral(child: ASTNode) {
                    if (child.children.isEmpty()) {
                        append(child.getUnescapedTextInNode(source))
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

private fun coreHeadingComponent(
    selectStyle: (MarkdownComponentModel) -> TextStyle,
): MarkdownComponent = { model ->
    val headingText = model.node.getUnescapedTextInNode(model.content).trimStart('#', ' ')
    val headingDescription = stringResource(Res.string.markdown_cd_heading, headingText)
    MarkdownElementText(
        content = model.content,
        node = model.node,
        style = selectStyle(model),
        modifier = Modifier.semantics {
            heading()
            contentDescription = headingDescription
        },
    )
}

@Composable
fun MarkdownCoreDefaultTable(
    model: MarkdownComponentModel,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val minWidth = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(scrollState, length = 20.dp)
                .horizontalScroll(scrollState),
        ) {
            Box(modifier = Modifier.width(minWidth)) {
                MarkdownTable(
                    content = model.content,
                    node = model.node,
                    style = model.typography.table,
                )
            }
        }
    }
}

@Composable
private fun MarkdownCoreBlockQuote(model: MarkdownComponentModel) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Small)
            .background(scheme.surfaceContainerLow.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(20.dp)
                .clip(InfinityShapeTokens.Capsule)
                .background(scheme.primary.copy(alpha = 0.65f)),
        )
        MarkdownElementText(
            content = model.content,
            node = model.node,
            style = model.typography.quote,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MarkdownCoreGfmAlertCard(
    quoteContent: String,
    fontSize: Int,
    modifier: Modifier = Modifier,
) {
    val match = GFM_ALERT_REGEX.find(quoteContent) ?: return
    val kind = match.groupValues[1].uppercase()
    val body = quoteContent.substring(match.range.last + 1).trim()
    val domain = MaterialTheme.infinityDomainColors
    val (accent, icon) = when (kind) {
        "NOTE" -> domain.info to Icons.Rounded.Info
        "TIP" -> domain.success to Icons.Rounded.Lightbulb
        "IMPORTANT" -> MaterialTheme.colorScheme.primary to Icons.Rounded.PriorityHigh
        "WARNING" -> domain.warning to Icons.Rounded.Warning
        else -> MaterialTheme.colorScheme.error to Icons.Rounded.ErrorOutline
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Small)
            .background(accent.copy(alpha = 0.08f))
            .border(0.5.dp, accent.copy(alpha = 0.24f), InfinityShapeTokens.Small)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                text = kind,
                style = InfinityTypography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (fontSize - 1).sp,
                ),
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (body.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = InfinityTypography.bodyMedium.copy(
                    fontSize = fontSize.sp,
                    lineBreak = InfinityReadingLineBreak,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun MarkdownCoreCodeBlock(
    code: String,
    language: String?,
    style: TextStyle,
    highlightsBuilder: Highlights.Builder,
) {
    val scheme = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val platformUiActions = LocalPlatformUiActions.current
    val haptics = LocalInfinityHaptics.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600L)
            copied = false
        }
    }
    val highlighted = remember(code, language, highlightsBuilder) {
        runCatching {
            val syntax = language?.let(SyntaxLanguage::getByName)
            val builder = highlightsBuilder.code(code)
            if (syntax != null) builder.language(syntax)
            val highlights = builder.build().getHighlights()
            buildAnnotatedString {
                append(code)
                highlights.forEach { h ->
                    val span = when (h) {
                        is ColorHighlight -> SpanStyle(color = Color(h.rgb).copy(alpha = 1f))
                        is BoldHighlight -> SpanStyle(fontWeight = FontWeight.Bold)
                    }
                    addStyle(span, h.location.start, h.location.end)
                }
            }
        }.getOrElse { AnnotatedString(code) }
    }
    val langLabel = language?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(Res.string.code_block_plain_text)
    val copyDesc = stringResource(if (copied) Res.string.code_block_copied else Res.string.code_block_copy)
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(scheme.surfaceContainerLow)
            .border(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f), InfinityShapeTokens.Medium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = langLabel,
                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f),
            )
            InfinityIconButton(
                icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = copyDesc,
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
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(scrollState, length = 20.dp)
                .horizontalScroll(scrollState)
                .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
        ) {
            Text(
                text = highlighted,
                style = style,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun MarkdownCoreRichFallbackCard(
    segment: ContentSegment,
    fontSize: Int,
) {
    val scheme = MaterialTheme.colorScheme
    if (segment is ContentSegment.InlineLatex) {
        Text(
            text = segment.content,
            style = InfinityTypography.bodyMedium.copy(
                fontSize = fontSize.sp,
                fontFamily = InfinityMonospace,
                lineBreak = InfinityInputLineBreak,
            ),
            color = scheme.onSurface,
            modifier = Modifier
                .clip(InfinityShapeTokens.XSmall)
                .background(inlineCodeBackground(scheme))
                .padding(horizontal = 5.dp, vertical = 2.dp),
        )
        return
    }
    val (badge, body) = when (segment) {
        is ContentSegment.Latex -> "LaTeX" to segment.content
        is ContentSegment.Mermaid -> "Mermaid" to segment.content
        is ContentSegment.ECharts -> "ECharts" to segment.content
        is ContentSegment.PlantUml -> "PlantUML" to segment.content
        is ContentSegment.InlineLatex, is ContentSegment.Markdown -> return
    }
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(scheme.surfaceContainerLow)
            .border(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f), InfinityShapeTokens.Medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = badge,
            style = InfinityTypography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(scrollState, length = 20.dp)
                .horizontalScroll(scrollState),
        ) {
            Text(
                text = body,
                style = InfinityTypography.bodySmall.copy(
                    fontFamily = InfinityMonospace,
                    lineBreak = InfinityInputLineBreak,
                ),
                color = scheme.onSurface,
                softWrap = false,
            )
        }
    }
}
