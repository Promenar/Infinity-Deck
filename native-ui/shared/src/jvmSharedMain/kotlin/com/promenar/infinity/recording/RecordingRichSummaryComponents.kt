package com.promenar.infinity.recording

import com.promenar.infinity.ui.theme.infinityDomainColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_cancel
import com.promenar.infinity.resources.recording_editor_mode_edit
import com.promenar.infinity.resources.recording_editor_mode_preview
import com.promenar.infinity.resources.recording_export_audio_avail_both
import com.promenar.infinity.resources.recording_export_audio_avail_m4a_only
import com.promenar.infinity.resources.recording_export_audio_avail_none
import com.promenar.infinity.resources.recording_export_audio_avail_wav_only
import com.promenar.infinity.resources.recording_export_audio_m4a
import com.promenar.infinity.resources.recording_export_audio_restore_note
import com.promenar.infinity.resources.recording_export_audio_section
import com.promenar.infinity.resources.recording_export_audio_share_m4a
import com.promenar.infinity.resources.recording_export_audio_share_wav
import com.promenar.infinity.resources.recording_export_audio_unavailable_note
import com.promenar.infinity.resources.recording_export_audio_wav
import com.promenar.infinity.resources.recording_export_estimate_pages
import com.promenar.infinity.resources.recording_export_estimate_pdf_label
import com.promenar.infinity.resources.recording_export_estimate_png_label
import com.promenar.infinity.resources.recording_export_estimate_png_min_width
import com.promenar.infinity.resources.recording_export_scope_both
import com.promenar.infinity.resources.recording_export_scope_organized
import com.promenar.infinity.resources.recording_export_scope_raw
import com.promenar.infinity.resources.recording_export_section_scope
import com.promenar.infinity.resources.recording_export_sheet_title
import com.promenar.infinity.resources.recording_export_subtitle
import com.promenar.infinity.resources.recording_preview_sample_echarts
import com.promenar.infinity.resources.recording_preview_sample_latex
import com.promenar.infinity.resources.recording_preview_sample_mermaid
import com.promenar.infinity.resources.recording_rich_diagram_preview
import com.promenar.infinity.resources.recording_rich_preview_empty
import com.promenar.infinity.resources.recording_save
import com.promenar.infinity.resources.session_export_cancel
import com.promenar.infinity.resources.session_export_estimate_files
import com.promenar.infinity.resources.session_export_estimate_loading
import com.promenar.infinity.resources.session_export_estimate_size
import com.promenar.infinity.resources.session_export_estimate_title
import com.promenar.infinity.resources.session_export_estimate_unavailable
import com.promenar.infinity.resources.session_export_format_html
import com.promenar.infinity.resources.session_export_format_markdown
import com.promenar.infinity.resources.session_export_format_pdf
import com.promenar.infinity.resources.session_export_format_png
import com.promenar.infinity.resources.session_export_format_txt
import com.promenar.infinity.resources.session_export_running
import com.promenar.infinity.resources.session_export_save
import com.promenar.infinity.resources.session_export_section_format
import com.promenar.infinity.resources.session_export_share
import com.promenar.infinity.ui.common.ContentSegment
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityPopoverSpec
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.normalizeLatexDelimiters
import com.promenar.infinity.ui.common.splitRichSegments
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import java.net.URI
import kotlin.math.max
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val DefaultRecordingExportFormats = listOf(
    SessionExportFormat.PNG,
    SessionExportFormat.PDF,
    SessionExportFormat.MARKDOWN,
    SessionExportFormat.HTML,
    SessionExportFormat.TXT,
)

/** 长整理稿拆分到 LazyColumn 子项时的目标块大小（字符数）。 */
internal const val RECORDING_CHUNK_TARGET_CHARS = 1_200

/** `RecordingOrganizedList` 外层 `LazyColumn` 的基础项间距（dp）。 */
internal const val RECORDING_ORGANIZED_LAZY_BASE_GAP_DP = 10

internal enum class RecordingBlockKind {
    HEADING,
    MEDIA,
    LIST,
    PARAGRAPH,
}

internal sealed interface RecordingBodyBlock {
    data class MarkdownChunk(
        val markdown: String,
        /** 该块与前一块之间的精确阅读间距（dp）；首块为 0，与单块 `MarkdownText` 的 `markdownReadingGap` 完全一致。 */
        val topGapDp: Int = 0,
    ) : RecordingBodyBlock
}

/** 与 `MarkdownText` 中 `markdownReadingGap(..., compact = false, message = false)` 完全一致的块间距计算。 */
internal fun recordingBlockGapDp(
    previous: RecordingBlockKind,
    next: RecordingBlockKind,
): Int {
    val gap = when {
        next == RecordingBlockKind.HEADING -> 24
        previous == RecordingBlockKind.MEDIA || next == RecordingBlockKind.MEDIA -> 16
        previous == RecordingBlockKind.LIST || next == RecordingBlockKind.LIST -> 12
        previous == RecordingBlockKind.HEADING -> 10
        else -> 16
    }
    val listDeduction = (if (previous == RecordingBlockKind.LIST) 5 else 0) +
        (if (next == RecordingBlockKind.LIST) 5 else 0)
    return gap - listDeduction
}

private data class ParsedTopLevelBlock(
    val text: String,
    val kind: RecordingBlockKind,
)

private val recordingAtxHeadingPattern = Regex("""^ {0,3}#{1,6}(?:[ \t]+.*|[ \t]*)$""")
private val recordingSetextUnderlinePattern = Regex("""^ {0,3}(?:=+|-+)[ \t]*$""")
private val recordingTableSeparatorPattern = Regex("""^ {0,3}\|?(?:[ \t]*:?-+:?[ \t]*\|)+[ \t]*:?-+:?[ \t]*\|?[ \t]*$|^ {0,3}\|(?:[ \t]*:?-+:?[ \t]*\|)+[ \t]*$""")
private val recordingUnorderedListPattern = Regex("""^ {0,3}[-*+][ \t]+\S.*$|^ {0,3}[-*+][ \t]*$""")
private val recordingOrderedListPattern = Regex("""^ {0,3}\d{1,9}[.)][ \t]+\S.*$|^ {0,3}\d{1,9}[.)][ \t]*$""")
private val recordingLinkReferenceDefPattern = Regex("""^ {0,3}\[[^\]\n]+\]:[ \t]*\S""")
private val recordingHorizontalRulePattern = Regex("""^ {0,3}(?:(?:\*[ \t]*){3,}|(?:-[ \t]*){3,}|(?:_[ \t]*){3,})$""")

private data class RecordingFenceOpen(val marker: Char, val length: Int)

private fun openingRecordingFence(line: String): RecordingFenceOpen? {
    val trimmed = line.trimStart(' ')
    if (line.length - trimmed.length > 3) return null
    val marker = trimmed.firstOrNull()?.takeIf { it == '`' || it == '~' } ?: return null
    val run = trimmed.takeWhile { it == marker }.length
    if (run < 3) return null
    // 反引号围栏的 info string 不能再包含反引号（CommonMark 规则，否则是行内代码段）。
    if (marker == '`' && trimmed.substring(run).contains('`')) return null
    return RecordingFenceOpen(marker, run)
}

private fun isClosingRecordingFence(open: RecordingFenceOpen, line: String): Boolean {
    val trimmed = line.trimStart(' ')
    if (line.length - trimmed.length > 3) return false
    if (trimmed.firstOrNull() != open.marker) return false
    val run = trimmed.takeWhile { it == open.marker }.length
    return run >= open.length && trimmed.substring(run).isBlank()
}

private fun isRecordingBlockMathOpen(line: String): Boolean {
    val trimmed = line.trim()
    return trimmed.startsWith("$$")
}

private fun isSingleLineRecordingBlockMath(line: String): Boolean {
    val trimmed = line.trim()
    return trimmed.length >= 4 && trimmed.startsWith("$$") && trimmed.endsWith("$$")
}

private fun isRecordingTableStart(lines: List<String>, index: Int): Boolean {
    if (index + 1 >= lines.size) return false
    val header = lines[index]
    val separator = lines[index + 1]
    return header.contains('|') && recordingTableSeparatorPattern.matches(separator)
}

private fun isRecordingQuoteLine(line: String): Boolean {
    val trimmed = line.trimStart(' ')
    return line.length - trimmed.length <= 3 && trimmed.startsWith('>')
}

private fun isRecordingListStart(line: String): Boolean =
    !recordingHorizontalRulePattern.matches(line) &&
        (recordingUnorderedListPattern.matches(line) || recordingOrderedListPattern.matches(line))

private fun isRecordingIndentedCodeLine(line: String): Boolean =
    line.isNotBlank() && (line.startsWith("    ") || line.startsWith('\t'))

private fun hasTopLevelReferenceLinkDefinition(lines: List<String>): Boolean {
    var openFence: RecordingFenceOpen? = null
    for (line in lines) {
        if (openFence != null) {
            if (isClosingRecordingFence(openFence, line)) openFence = null
            continue
        }
        val opened = openingRecordingFence(line)
        if (opened != null) {
            openFence = opened
            continue
        }
        if (recordingLinkReferenceDefPattern.containsMatchIn(line)) return true
    }
    return false
}

private fun parseTopLevelRecordingBlocks(markdown: String): List<ParsedTopLevelBlock> {
    val lines = markdown.split('\n')
    val blocks = mutableListOf<ParsedTopLevelBlock>()
    var index = 0
    while (index < lines.size) {
        if (lines[index].isBlank()) {
            index++
            continue
        }
        val line = lines[index]

        // 1. 围栏代码块（含 mermaid / echarts / plantuml 等富块），整块保护不拆碎。
        val fence = openingRecordingFence(line)
        if (fence != null) {
            val start = index
            index++
            while (index < lines.size) {
                if (isClosingRecordingFence(fence, lines[index])) {
                    index++
                    break
                }
                index++
            }
            blocks += ParsedTopLevelBlock(lines.subList(start, index).joinToString("\n"), RecordingBlockKind.MEDIA)
            continue
        }

        // 2. 块级数学公式 `$$...$$`，整块保护不拆碎。
        if (isRecordingBlockMathOpen(line)) {
            val start = index
            index++
            if (!isSingleLineRecordingBlockMath(line)) {
                while (index < lines.size) {
                    val current = lines[index].trim()
                    index++
                    if (current == "$$" || current.endsWith("$$")) break
                }
            }
            blocks += ParsedTopLevelBlock(lines.subList(start, index).joinToString("\n"), RecordingBlockKind.MEDIA)
            continue
        }

        // 3. ATX 标题。
        if (recordingAtxHeadingPattern.matches(line)) {
            blocks += ParsedTopLevelBlock(line, RecordingBlockKind.HEADING)
            index++
            continue
        }

        // 4. GFM 表格（表头 + 分隔行 + 连续数据行），整表保护不拆碎。
        if (isRecordingTableStart(lines, index)) {
            val start = index
            index += 2
            while (index < lines.size) {
                val candidate = lines[index]
                if (candidate.isBlank() ||
                    !candidate.contains('|') ||
                    openingRecordingFence(candidate) != null ||
                    recordingAtxHeadingPattern.matches(candidate) ||
                    isRecordingQuoteLine(candidate)
                ) {
                    break
                }
                index++
            }
            blocks += ParsedTopLevelBlock(lines.subList(start, index).joinToString("\n"), RecordingBlockKind.MEDIA)
            continue
        }

        // 5. 引用块。
        if (isRecordingQuoteLine(line)) {
            val start = index
            index++
            while (index < lines.size) {
                val candidate = lines[index]
                if (candidate.isBlank()) break
                if (!isRecordingQuoteLine(candidate) &&
                    (openingRecordingFence(candidate) != null ||
                        recordingAtxHeadingPattern.matches(candidate) ||
                        isRecordingTableStart(lines, index) ||
                        isRecordingListStart(candidate))
                ) {
                    break
                }
                index++
            }
            blocks += ParsedTopLevelBlock(lines.subList(start, index).joinToString("\n"), RecordingBlockKind.MEDIA)
            continue
        }

        // 6. 列表（含宽松列表项间的空行与缩进续行），避免拆断有序列表编号。
        if (isRecordingListStart(line)) {
            val start = index
            val isOrdered = recordingOrderedListPattern.matches(line)
            index++
            while (index < lines.size) {
                val candidate = lines[index]
                if (candidate.isBlank()) {
                    var lookAhead = index + 1
                    while (lookAhead < lines.size && lines[lookAhead].isBlank()) lookAhead++
                    if (lookAhead >= lines.size) break
                    val nextLine = lines[lookAhead]
                    val sameList = if (isOrdered) {
                        recordingOrderedListPattern.matches(nextLine)
                    } else {
                        recordingUnorderedListPattern.matches(nextLine)
                    }
                    val indentedContinuation = nextLine.startsWith("  ") || nextLine.startsWith('\t')
                    if (sameList || indentedContinuation) {
                        index = lookAhead
                        continue
                    }
                    break
                }
                if (openingRecordingFence(candidate) != null ||
                    recordingAtxHeadingPattern.matches(candidate) ||
                    isRecordingTableStart(lines, index) ||
                    isRecordingQuoteLine(candidate)
                ) {
                    break
                }
                index++
            }
            blocks += ParsedTopLevelBlock(lines.subList(start, index).joinToString("\n"), RecordingBlockKind.LIST)
            continue
        }

        // 7. 缩进代码块。
        if (isRecordingIndentedCodeLine(line)) {
            val start = index
            index++
            while (index < lines.size) {
                val candidate = lines[index]
                if (candidate.isBlank()) {
                    var lookAhead = index + 1
                    while (lookAhead < lines.size && lines[lookAhead].isBlank()) lookAhead++
                    if (lookAhead < lines.size && isRecordingIndentedCodeLine(lines[lookAhead])) {
                        index = lookAhead
                        continue
                    }
                    break
                }
                if (!isRecordingIndentedCodeLine(candidate)) break
                index++
            }
            blocks += ParsedTopLevelBlock(lines.subList(start, index).joinToString("\n"), RecordingBlockKind.MEDIA)
            continue
        }

        // 8. 分隔线。
        if (recordingHorizontalRulePattern.matches(line)) {
            blocks += ParsedTopLevelBlock(line, RecordingBlockKind.PARAGRAPH)
            index++
            continue
        }

        // 9. 普通段落（兼容 Setext 标题下划线）。
        val start = index
        index++
        var isSetextHeading = false
        while (index < lines.size) {
            val candidate = lines[index]
            if (candidate.isBlank()) break
            if (recordingSetextUnderlinePattern.matches(candidate)) {
                index++
                isSetextHeading = true
                break
            }
            if (openingRecordingFence(candidate) != null ||
                isRecordingBlockMathOpen(candidate) ||
                recordingAtxHeadingPattern.matches(candidate) ||
                isRecordingTableStart(lines, index) ||
                isRecordingQuoteLine(candidate) ||
                isRecordingListStart(candidate) ||
                recordingHorizontalRulePattern.matches(candidate)
            ) {
                break
            }
            index++
        }
        blocks += ParsedTopLevelBlock(
            text = lines.subList(start, index).joinToString("\n"),
            kind = if (isSetextHeading) RecordingBlockKind.HEADING else RecordingBlockKind.PARAGRAPH,
        )
    }
    return blocks
}

/**
 * 净化整理稿中历史残留的孤立时间戳链接行，并按顶级 Markdown 块切分为适合 `LazyColumn` 懒加载的片段：
 * - 完整保护围栏代码块（含 Mermaid/ECharts/PlantUML）、块级公式 `$$...$$`、GFM 表格、引用块与列表不被拆碎；
 * - 仅在满足 `LazyColumn` 间距下限的安全边界切分（标题前或超阈值后的段落/媒体块前），并记录精确 [topGapDp] 以保证与单块渲染像素一致；
 * - 短整理稿与单标题文档保持单块，零额外拆分开销。
 */
internal fun splitRecordingBodyBlocks(
    markdown: String,
    chunkTargetChars: Int = RECORDING_CHUNK_TARGET_CHARS,
): List<RecordingBodyBlock> {
    val sanitized = normalizeLeadingRecordingSummaryHeading(stripStandaloneRecordingSeekLines(markdown))
    if (sanitized.isBlank()) return emptyList()
    val normalized = sanitized.replace("\r\n", "\n").replace('\r', '\n')
    val rawLines = normalized.split('\n')
    if (hasTopLevelReferenceLinkDefinition(rawLines)) {
        return listOf(RecordingBodyBlock.MarkdownChunk(sanitized))
    }
    val topBlocks = parseTopLevelRecordingBlocks(normalized)
    if (topBlocks.size <= 1) {
        return listOf(RecordingBodyBlock.MarkdownChunk(sanitized))
    }

    val chunks = mutableListOf<RecordingBodyBlock.MarkdownChunk>()
    val currentText = StringBuilder()
    var currentChunkTopGap = 0
    var lastBlockKind: RecordingBlockKind? = null

    fun flushCurrent() {
        if (currentText.isEmpty()) return
        chunks += RecordingBodyBlock.MarkdownChunk(
            markdown = currentText.toString(),
            topGapDp = currentChunkTopGap,
        )
        currentText.setLength(0)
    }

    for (block in topBlocks) {
        val prevKind = lastBlockKind
        if (prevKind != null) {
            val gapDp = recordingBlockGapDp(prevKind, block.kind)
            // 不在标题后直接切分（避免孤立标题），且只在间距 >= LazyColumn 基础间距的安全边界切分。
            val canSplitHere = prevKind != RecordingBlockKind.HEADING &&
                gapDp >= RECORDING_ORGANIZED_LAZY_BASE_GAP_DP
            val shouldSplitHere = canSplitHere && (
                block.kind == RecordingBlockKind.HEADING ||
                    currentText.length >= chunkTargetChars ||
                    (block.kind == RecordingBlockKind.MEDIA && currentText.length >= chunkTargetChars / 2)
                )
            if (shouldSplitHere) {
                flushCurrent()
                currentChunkTopGap = gapDp
            }
        }
        if (currentText.isNotEmpty()) currentText.append("\n\n")
        currentText.append(block.text)
        lastBlockKind = block.kind
    }
    flushCurrent()
    return if (chunks.size <= 1) {
        listOf(RecordingBodyBlock.MarkdownChunk(sanitized))
    } else {
        chunks
    }
}

private fun parseRecordingSeekMs(uri: String): Long? {
    if (!uri.startsWith("recording://seek/", ignoreCase = true)) return null
    return uri.substringAfter("recording://seek/").substringBefore('?').toLongOrNull()
}

@Composable
internal fun rememberRecordingSeekUriHandler(
    validSegmentStarts: Set<Long>,
    onPlayAtMs: (Long) -> Unit,
): UriHandler {
    val baseUriHandler = LocalUriHandler.current
    return remember(baseUriHandler, validSegmentStarts, onPlayAtMs) {
        object : UriHandler {
            override fun openUri(uri: String) {
                val seekMs = parseRecordingSeekMs(uri)
                if (seekMs != null) {
                    if (validSegmentStarts.isEmpty() || seekMs in validSegmentStarts) {
                        onPlayAtMs(seekMs)
                    }
                    return
                }
                val scheme = runCatching { URI(uri).scheme?.lowercase() }.getOrNull()
                if (scheme == "http" || scheme == "https" || scheme == "mailto") {
                    runCatching { baseUriHandler.openUri(uri) }
                }
            }
        }
    }
}

/** 渲染单个已切分的录音整理稿块，供 `LazyColumn` 懒加载与内联预览共用。 */
@Composable
internal fun RecordingRichSummaryBlock(
    block: RecordingBodyBlock,
    seekUriHandler: UriHandler,
    alpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val inspecting = LocalInspectionMode.current
    val alphaModifier = if (alpha < 0.999f) Modifier.graphicsLayer { this.alpha = alpha } else Modifier
    CompositionLocalProvider(LocalUriHandler provides seekUriHandler) {
        Column(modifier = modifier.fillMaxWidth().then(alphaModifier)) {
            RecordingRichSummaryBlockContent(block = block, inspecting = inspecting)
        }
    }
}

@Composable
private fun RecordingRichSummaryBlockContent(
    block: RecordingBodyBlock,
    inspecting: Boolean,
) {
    when (block) {
        is RecordingBodyBlock.MarkdownChunk -> {
            if (!inspecting) {
                MarkdownText(
                    markdown = block.markdown,
                    fontSize = 15,
                    compactSpacing = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                InspectionRichMarkdownChunk(block.markdown)
            }
        }
    }
}

/**
 * 录音整理稿富格式渲染正文：
 * - 运行态直接使用 [MarkdownText] 承载 GFM 表格、ECharts、Mermaid、KaTeX 与时间戳链接；
 * - 预览及截图测试环境自动将图表与公式降级为纯 Compose 矢量卡片。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordingRichSummaryBody(
    markdown: String,
    validSegmentStarts: Set<Long>,
    onPlayAtMs: (Long) -> Unit,
    alpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val inspecting = LocalInspectionMode.current
    val seekUriHandler = rememberRecordingSeekUriHandler(validSegmentStarts, onPlayAtMs)
    val blocks = remember(markdown) { splitRecordingBodyBlocks(markdown) }
    val alphaModifier = if (alpha < 0.999f) Modifier.graphicsLayer { this.alpha = alpha } else Modifier

    CompositionLocalProvider(LocalUriHandler provides seekUriHandler) {
        Column(
            modifier = modifier.fillMaxWidth().then(alphaModifier),
        ) {
            blocks.forEachIndexed { index, block ->
                if (index > 0 && block is RecordingBodyBlock.MarkdownChunk && block.topGapDp > 0) {
                    Spacer(Modifier.height(block.topGapDp.dp))
                }
                RecordingRichSummaryBlockContent(block = block, inspecting = inspecting)
            }
        }
    }
}

@Composable
private fun InspectionRichMarkdownChunk(markdown: String) {
    val segments = remember(markdown) { splitRichSegments(normalizeLatexDelimiters(markdown)) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        segments.forEach { segment ->
            when (segment) {
                is ContentSegment.Markdown -> {
                    if (segment.content.isNotBlank()) {
                        MarkdownText(
                            markdown = segment.content,
                            fontSize = 15,
                            compactSpacing = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                is ContentSegment.ECharts -> RecordingEChartsPreviewCard(segment.content)
                is ContentSegment.Mermaid -> RecordingMermaidPreviewCard(segment.content)
                is ContentSegment.Latex -> RecordingLatexPreviewCard(segment.content)
                is ContentSegment.InlineLatex -> RecordingInlineLatexPreview(segment.content)
                is ContentSegment.PlantUml -> RecordingDiagramFallbackCard(
                    icon = Icons.Rounded.Schema,
                    badge = "PlantUML",
                    title = stringResource(Res.string.recording_rich_diagram_preview),
                    source = segment.content,
                )
            }
        }
    }
}

@Composable
private fun RecordingRichCardShell(
    icon: ImageVector,
    badge: String,
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = badge,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = InfinityTypography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = badge,
                        style = InfinityTypography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun RecordingEChartsPreviewCard(json: String) {
    val parsed = remember(json) { parsePreviewECharts(json) }
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    RecordingRichCardShell(
        icon = Icons.Rounded.BarChart,
        badge = "ECharts",
        title = parsed.title ?: stringResource(Res.string.recording_preview_sample_echarts),
    ) {
        val values = parsed.values.ifEmpty { listOf(42f, 78f, 64f, 92f) }
        val labels = if (parsed.labels.size == values.size) parsed.labels else values.indices.map { "T${it + 1}" }
        val maxVal = max(1f, values.maxOrNull() ?: 100f)

        Canvas(Modifier.fillMaxWidth().height(112.dp)) {
            val leftPad = 8.dp.toPx()
            val rightPad = 8.dp.toPx()
            val topPad = 8.dp.toPx()
            val bottomPad = 6.dp.toPx()
            val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            repeat(3) { idx ->
                val y = topPad + plotH * (idx / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + plotW, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (idx < 2) dash else null,
                )
            }
            val slotW = plotW / values.size
            val barW = (slotW * 0.46f).coerceIn(10.dp.toPx(), 34.dp.toPx())
            values.forEachIndexed { idx, value ->
                val ratio = (value / maxVal).coerceIn(0.08f, 1f)
                val barH = plotH * ratio
                val x = leftPad + slotW * idx + (slotW - barW) / 2f
                val y = topPad + (plotH - barH)
                drawRoundRect(
                    color = if (idx % 2 == 0) primary else tertiary,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            labels.forEachIndexed { idx, label ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        style = InfinityTypography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = values.getOrNull(idx)?.let {
                            if (it % 1f == 0f) it.toInt().toString() else String.format("%.1f", it)
                        }.orEmpty(),
                        style = InfinityTypography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingMermaidPreviewCard(code: String) {
    val nodes = remember(code) { parsePreviewMermaidNodes(code) }
    RecordingRichCardShell(
        icon = Icons.Rounded.AccountTree,
        badge = "Mermaid",
        title = stringResource(Res.string.recording_preview_sample_mermaid),
    ) {
        val scroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(scroll)
                .horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            nodes.forEachIndexed { idx, nodeLabel ->
                Surface(
                    shape = InfinityShapeTokens.Chip,
                    color = if (idx == 0) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Text(
                        text = nodeLabel,
                        style = InfinityTypography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                if (idx < nodes.lastIndex) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingLatexPreviewCard(formula: String) {
    RecordingRichCardShell(
        icon = Icons.Rounded.Functions,
        badge = "KaTeX",
        title = stringResource(Res.string.recording_preview_sample_latex),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Chip,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Text(
                text = formatLatexPreviewText(formula),
                style = InfinityTypography.bodyLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun RecordingInlineLatexPreview(formula: String) {
    Surface(
        shape = InfinityShapeTokens.Small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Text(
            text = formatLatexPreviewText(formula),
            style = InfinityTypography.bodyMedium.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun RecordingDiagramFallbackCard(
    icon: ImageVector,
    badge: String,
    title: String,
    source: String,
) {
    RecordingRichCardShell(icon = icon, badge = badge, title = title) {
        Text(
            text = source.trim(),
            style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class PreviewEChartsModel(
    val title: String?,
    val labels: List<String>,
    val values: List<Float>,
)

private fun parsePreviewECharts(json: String): PreviewEChartsModel {
    val title = Regex(""""title"\s*:\s*\{[^}]*?"text"\s*:\s*"([^"]+)"""")
        .find(json)?.groupValues?.getOrNull(1)
    val labelsRaw = Regex(""""data"\s*:\s*\[\s*((?:"[^"]*"\s*,?\s*)+)\]""")
        .find(json)?.groupValues?.getOrNull(1).orEmpty()
    val labels = Regex(""""([^"]+)"""").findAll(labelsRaw).map { it.groupValues[1] }.take(6).toList()
    val numsRaw = Regex(""""data"\s*:\s*\[\s*((?:\d+(?:\.\d+)?\s*,?\s*)+)\]""")
        .find(json)?.groupValues?.getOrNull(1).orEmpty()
    val values = Regex("""\d+(?:\.\d+)?""").findAll(numsRaw).mapNotNull { it.value.toFloatOrNull() }.take(6).toList()
    return PreviewEChartsModel(title = title, labels = labels, values = values)
}

private fun parsePreviewMermaidNodes(code: String): List<String> {
    val labelById = linkedMapOf<String, String>()
    Regex("""([A-Za-z0-9_]+)\[([^\]]+)\]""").findAll(code).forEach { match ->
        labelById.putIfAbsent(match.groupValues[1], match.groupValues[2].trim())
    }
    val orderedIds = linkedSetOf<String>()
    val edgeRegex = Regex("""([A-Za-z0-9_]+)(?:\[[^\]]+\])?\s*(?:-->|---|\-.->|==>)\s*([A-Za-z0-9_]+)(?:\[[^\]]+\])?""")
    edgeRegex.findAll(code).forEach { match ->
        orderedIds += match.groupValues[1]
        orderedIds += match.groupValues[2]
    }
    val labels = orderedIds.map { id -> labelById[id] ?: id }
    return if (labels.isNotEmpty()) labels.take(5) else listOf("转写", "分析", "富格式输出")
}

private fun formatLatexPreviewText(formula: String): String = formula.trim()
    .replace("""\approx""", "≈")
    .replace("""\times""", "×")
    .replace("""\cdot""", "·")
    .replace("""\rightarrow""", "→")
    .replace("""\le""", "≤")
    .replace("""\ge""", "≥")
    .replace(Regex("""\\frac\{([^}]+)\}\{([^}]+)\}"""), "($1)/($2)")
    .replace(Regex("""\\text\{([^}]+)\}"""), "$1")
    .replace(Regex("""\\mathrm\{([^}]+)\}"""), "$1")

private enum class RecordingEditorTab { EDIT, PREVIEW }

/**
 * 带「编辑 / 预览」双模式切换的内联整理稿编辑器。
 */
@Composable
internal fun RecordingRichInlineEditor(
    draft: String,
    onDraftChange: (String) -> Unit,
    validSegmentStarts: Set<Long>,
    onPlayAtMs: (Long) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    initialPreviewMode: Boolean = false,
    fillHeight: Boolean = false,
) {
    var tab by rememberSaveable {
        mutableStateOf(if (initialPreviewMode) RecordingEditorTab.PREVIEW else RecordingEditorTab.EDIT)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(
                    value = RecordingEditorTab.EDIT,
                    label = stringResource(Res.string.recording_editor_mode_edit),
                ),
                InfinitySegment(
                    value = RecordingEditorTab.PREVIEW,
                    label = stringResource(Res.string.recording_editor_mode_preview),
                ),
            ),
            selected = tab,
            onSelect = { tab = it },
            fillWidth = true,
            compact = true,
        )

        val contentBoxModifier = if (fillHeight) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth()

        if (tab == RecordingEditorTab.EDIT) {
            InfinityTextField(
                value = draft,
                onValueChange = onDraftChange,
                textStyle = InfinityTypography.bodyMedium.copy(fontFamily = InfinityMonospace).forInput(),
                minLines = 6,
                maxLines = if (fillHeight) Int.MAX_VALUE else 14,
                shape = InfinityShapeTokens.Large,
                modifier = contentBoxModifier,
            )
        } else {
            Surface(
                shape = InfinityShapeTokens.Large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = contentBoxModifier,
            ) {
                if (draft.isBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(Res.string.recording_rich_preview_empty),
                            style = InfinityTypography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val previewModifier = if (fillHeight) {
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp)
                    } else {
                        Modifier.padding(14.dp)
                    }
                    RecordingRichSummaryBody(
                        markdown = draft,
                        validSegmentStarts = validSegmentStarts,
                        onPlayAtMs = onPlayAtMs,
                        modifier = previewModifier,
                    )
                }
            }
        }

        InfinityPillRow(
            modifier = Modifier.fillMaxWidth(),
            spacing = InfinitySpacing.Small,
            stackedSpacing = InfinitySpacing.XSmall,
        ) {
            InfinityPillButton(
                text = stringResource(Res.string.recording_cancel),
                onClick = onCancel,
                tone = InfinityPillTone.NEUTRAL,
            )
            InfinityPillButton(
                text = stringResource(Res.string.recording_save),
                onClick = onSave,
                enabled = draft.isNotBlank(),
                tone = InfinityPillTone.PRIMARY,
                icon = Icons.Rounded.Check,
            )
        }
    }
}

/** 录音文档导出弹窗状态。 */
internal data class RecordingExportSheetState(
    val visible: Boolean = false,
    val sessionTitle: String = "",
    val durationLabel: String = "",
    val segmentCount: Int = 0,
    val hasOrganized: Boolean = true,
    val hasRaw: Boolean = true,
    val format: SessionExportFormat = SessionExportFormat.PNG,
    val scope: RecordingExportScope = RecordingExportScope.ORGANIZED_AND_RAW,
    val estimate: SessionExportEstimate? = null,
    val estimating: Boolean = false,
    val exporting: Boolean = false,
    val error: String? = null,
    val exportingLabel: String? = null,
)

/** 录音导出面板中音频导出区的可用状态（WAV / M4A 对称入口）。 */
internal data class RecordingAudioExportState(
    val canExportWav: Boolean = false,
    val canExportM4a: Boolean = false,
    val wavBytes: Long = 0L,
    val m4aBytes: Long = 0L,
    val archiveOnly: Boolean = false,
)

internal fun recordingAudioExportState(
    session: RecordingSession,
    availability: RecordingAudioExportAvailability,
): RecordingAudioExportState = RecordingAudioExportState(
    canExportWav = availability.canExportWav && !session.captureRollbackPending,
    canExportM4a = availability.canExportM4a && !session.captureRollbackPending,
    wavBytes = availability.wavFile?.length()
        ?: if (session.audioBytes > 0L) RecordingStore.WAV_HEADER_BYTES + session.audioBytes else 0L,
    m4aBytes = availability.m4aFile?.length() ?: session.audio.archive?.encodedBytes ?: 0L,
    archiveOnly = availability.wavFile == null && availability.m4aFile != null,
)

@Composable
internal fun RecordingExportSheet(
    state: RecordingExportSheetState,
    onDismiss: () -> Unit,
    onFormatChange: (SessionExportFormat) -> Unit,
    onScopeChange: (RecordingExportScope) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onCancelExport: () -> Unit,
    popover: InfinityPopoverSpec? = null,
    availableFormats: List<SessionExportFormat> = DefaultRecordingExportFormats,
    saveLabel: String? = null,
    shareLabel: String? = null,
    shareIcon: ImageVector = Icons.Rounded.Share,
    showShareAction: Boolean = true,
    extraActionLabel: String? = null,
    extraActionIcon: ImageVector? = null,
    onExtraAction: (() -> Unit)? = null,
    audioExport: RecordingAudioExportState? = null,
    onExportAudioSave: ((RecordingExportFormat) -> Unit)? = null,
    onExportAudioShare: ((RecordingExportFormat) -> Unit)? = null,
) {
    InfinityBottomSheet(
        show = state.visible,
        onDismiss = onDismiss,
        title = stringResource(Res.string.recording_export_sheet_title),
        height = InfinitySheetHeight.Content,
        scrollContent = false,
        dragGesturesEnabled = !state.exporting,
        dismissEnabled = !state.exporting,
        popover = popover,
    ) {
        RecordingExportSheetContent(
            state = state,
            onFormatChange = onFormatChange,
            onScopeChange = onScopeChange,
            onSave = onSave,
            onShare = onShare,
            onCancelExport = onCancelExport,
            availableFormats = availableFormats,
            saveLabel = saveLabel,
            shareLabel = shareLabel,
            shareIcon = shareIcon,
            showShareAction = showShareAction,
            extraActionLabel = extraActionLabel,
            extraActionIcon = extraActionIcon,
            onExtraAction = onExtraAction,
            audioExport = audioExport,
            onExportAudioSave = onExportAudioSave,
            onExportAudioShare = onExportAudioShare,
        )
    }
}

@Composable
internal fun RecordingExportSheetContent(
    state: RecordingExportSheetState,
    onFormatChange: (SessionExportFormat) -> Unit,
    onScopeChange: (RecordingExportScope) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onCancelExport: () -> Unit,
    modifier: Modifier = Modifier,
    availableFormats: List<SessionExportFormat> = DefaultRecordingExportFormats,
    saveLabel: String? = null,
    shareLabel: String? = null,
    shareIcon: ImageVector = Icons.Rounded.Share,
    showShareAction: Boolean = true,
    extraActionLabel: String? = null,
    extraActionIcon: ImageVector? = null,
    onExtraAction: (() -> Unit)? = null,
    audioExport: RecordingAudioExportState? = null,
    onExportAudioSave: ((RecordingExportFormat) -> Unit)? = null,
    onExportAudioShare: ((RecordingExportFormat) -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
    ) {
        if (state.sessionTitle.isNotBlank()) {
            Text(
                text = stringResource(
                    Res.string.recording_export_subtitle,
                    state.sessionTitle,
                    state.durationLabel.ifBlank { "00:00" },
                    state.segmentCount,
                ),
                style = InfinityTypography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        ExportSectionCard(title = stringResource(Res.string.session_export_section_format)) {
            InfinitySegmentedControl(
                segments = availableFormats.map { fmt ->
                    InfinitySegment(value = fmt, label = recordingExportFormatShortLabel(fmt))
                },
                selected = state.format,
                onSelect = onFormatChange,
                enabled = !state.exporting,
                fillWidth = true,
                compact = true,
            )
        }

        ExportSectionCard(title = stringResource(Res.string.recording_export_section_scope)) {
            InfinitySegmentedControl(
                segments = RecordingExportScope.entries.map { scope ->
                    val enabledScope = when (scope) {
                        RecordingExportScope.ORGANIZED_ONLY -> state.hasOrganized
                        RecordingExportScope.ORGANIZED_AND_RAW -> state.hasOrganized && state.hasRaw
                        RecordingExportScope.RAW_ONLY -> state.hasRaw
                    }
                    InfinitySegment(
                        value = scope,
                        label = recordingExportScopeLabel(scope),
                        clickable = enabledScope,
                    )
                },
                selected = state.scope,
                onSelect = onScopeChange,
                enabled = !state.exporting,
                fillWidth = true,
                compact = true,
            )
        }

        RecordingExportEstimateBox(state = state)

        val errorMessage = state.error
        if (errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(InfinityShapeTokens.Field)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = errorMessage,
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        if (audioExport != null && onExportAudioSave != null) {
            RecordingAudioExportCard(
                audio = audioExport,
                exporting = state.exporting,
                onSave = onExportAudioSave,
                onShare = onExportAudioShare,
            )
        } else if (!state.exporting && extraActionLabel != null && onExtraAction != null) {
            InfinityButton(
                text = extraActionLabel,
                onClick = onExtraAction,
                variant = InfinityButtonVariant.Surface,
                icon = extraActionIcon,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        RecordingExportFooterActions(
            exporting = state.exporting,
            format = state.format,
            exportingLabel = state.exportingLabel,
            enabled = state.hasOrganized || state.hasRaw,
            saveLabel = saveLabel,
            shareLabel = shareLabel,
            shareIcon = shareIcon,
            showShareAction = showShareAction,
            onSave = onSave,
            onShare = onShare,
            onCancel = onCancelExport,
        )
    }
}

@Composable
private fun RecordingAudioExportCard(
    audio: RecordingAudioExportState,
    exporting: Boolean,
    onSave: (RecordingExportFormat) -> Unit,
    onShare: ((RecordingExportFormat) -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val badgeText: String
    val badgeColor: androidx.compose.ui.graphics.Color
    val badgeBg: androidx.compose.ui.graphics.Color
    val badgeBorder: androidx.compose.ui.graphics.Color
    when {
        audio.canExportWav && audio.canExportM4a && !audio.archiveOnly -> {
            badgeText = stringResource(Res.string.recording_export_audio_avail_both)
            badgeColor = domain.success
            badgeBg = domain.success.copy(alpha = 0.12f)
            badgeBorder = domain.success.copy(alpha = 0.30f)
        }
        audio.archiveOnly && audio.canExportM4a -> {
            badgeText = stringResource(Res.string.recording_export_audio_avail_m4a_only)
            badgeColor = scheme.primary
            badgeBg = scheme.primary.copy(alpha = 0.12f)
            badgeBorder = scheme.primary.copy(alpha = 0.30f)
        }
        audio.canExportWav -> {
            badgeText = stringResource(Res.string.recording_export_audio_avail_wav_only)
            badgeColor = domain.success
            badgeBg = domain.success.copy(alpha = 0.12f)
            badgeBorder = domain.success.copy(alpha = 0.30f)
        }
        else -> {
            badgeText = stringResource(Res.string.recording_export_audio_avail_none)
            badgeColor = scheme.onSurfaceVariant
            badgeBg = scheme.surfaceContainerHigh
            badgeBorder = scheme.outlineVariant
        }
    }
    val m4aSize = if (audio.canExportM4a && audio.m4aBytes > 0L) formatRecordingShortFileSize(audio.m4aBytes) else null
    val wavSize = if (audio.canExportWav && audio.wavBytes > 0L) formatRecordingShortFileSize(audio.wavBytes) else null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, scheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                SettingsSectionHeader(
                    title = stringResource(Res.string.recording_export_audio_section),
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = InfinityShapeTokens.Capsule,
                    color = badgeBg,
                    border = BorderStroke(0.75.dp, badgeBorder),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Medium,
                        color = badgeColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                RecordingAudioFormatButton(
                    label = stringResource(Res.string.recording_export_audio_m4a),
                    sizeText = m4aSize,
                    enabled = audio.canExportM4a && !exporting,
                    onClick = { onSave(RecordingExportFormat.M4A) },
                    modifier = Modifier.weight(1f),
                )
                RecordingAudioFormatButton(
                    label = stringResource(Res.string.recording_export_audio_wav),
                    sizeText = wavSize,
                    enabled = audio.canExportWav && !exporting,
                    onClick = { onSave(RecordingExportFormat.WAV) },
                    modifier = Modifier.weight(1f),
                )
            }

            if (onShare != null && (audio.canExportM4a || audio.canExportWav)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    if (audio.canExportM4a) {
                        InfinityButton(
                            text = stringResource(Res.string.recording_export_audio_share_m4a),
                            onClick = { onShare(RecordingExportFormat.M4A) },
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Share,
                            enabled = !exporting,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (audio.canExportWav) {
                        InfinityButton(
                            text = stringResource(Res.string.recording_export_audio_share_wav),
                            onClick = { onShare(RecordingExportFormat.WAV) },
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Share,
                            enabled = !exporting,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (audio.archiveOnly && audio.canExportWav) {
                Text(
                    text = stringResource(Res.string.recording_export_audio_restore_note),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else if (!audio.canExportWav && !audio.canExportM4a) {
                Text(
                    text = stringResource(Res.string.recording_export_audio_unavailable_note),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecordingAudioFormatButton(
    label: String,
    sizeText: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InfinityButton(
        onClick = onClick,
        modifier = modifier,
        variant = InfinityButtonVariant.Surface,
        size = InfinityButtonSize.Compact,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.FileDownload,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (sizeText != null) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = sizeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InfinityMonospace,
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@Composable
private fun ExportSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            SettingsSectionHeader(title = title)
            content()
        }
    }
}

@Composable
private fun RecordingExportEstimateBox(state: RecordingExportSheetState) {
    val segments: List<String> = when {
        state.estimating -> listOf(stringResource(Res.string.session_export_estimate_loading))
        state.estimate == null -> listOf(stringResource(Res.string.session_export_estimate_unavailable))
        else -> {
            val approxBytes = state.estimate.approxBytes
            val sizeText = formatRecordingShortFileSize(approxBytes)
            when (state.format) {
                SessionExportFormat.PNG -> listOf(
                    stringResource(Res.string.recording_export_estimate_png_label),
                    stringResource(Res.string.recording_export_estimate_png_min_width, EXPORT_BASE_WIDTH_PX),
                    stringResource(Res.string.session_export_estimate_size, sizeText),
                )
                SessionExportFormat.PDF -> {
                    val pages = (state.estimate.approxPages ?: 1).coerceAtLeast(1)
                    listOf(
                        stringResource(Res.string.recording_export_estimate_pdf_label),
                        pluralStringResource(Res.plurals.recording_export_estimate_pages, pages, pages),
                        stringResource(Res.string.session_export_estimate_size, sizeText),
                    )
                }
                else -> listOf(
                    pluralStringResource(
                        Res.plurals.session_export_estimate_files,
                        state.estimate.primaryFileCount,
                        state.estimate.primaryFileCount,
                        state.format.extension,
                    ),
                    stringResource(Res.string.session_export_estimate_size, sizeText),
                )
            }
        }
    }.map(String::keepCjkTailTogether)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(Res.string.session_export_estimate_title),
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            InfinityMetaLine(
                segments = segments,
                style = InfinityTypography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RecordingExportFooterActions(
    exporting: Boolean,
    format: SessionExportFormat,
    exportingLabel: String?,
    enabled: Boolean,
    saveLabel: String?,
    shareLabel: String?,
    shareIcon: ImageVector,
    showShareAction: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onCancel: () -> Unit,
) {
    if (exporting) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            InfinityCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(
                    Res.string.session_export_running,
                    exportingLabel ?: recordingExportFormatLongLabel(format),
                ),
                style = InfinityTypography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = stringResource(Res.string.session_export_cancel),
                onClick = onCancel,
                variant = InfinityButtonVariant.Outline,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Close,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            InfinityButton(
                text = saveLabel ?: stringResource(Res.string.session_export_save),
                onClick = onSave,
                variant = if (showShareAction) InfinityButtonVariant.Outline else InfinityButtonVariant.Primary,
                icon = Icons.Rounded.FolderOpen,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            if (showShareAction) {
                InfinityButton(
                    text = shareLabel ?: stringResource(Res.string.session_export_share),
                    onClick = onShare,
                    variant = InfinityButtonVariant.Primary,
                    icon = shareIcon,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun recordingExportFormatShortLabel(format: SessionExportFormat): String = when (format) {
    SessionExportFormat.PNG -> "PNG"
    SessionExportFormat.PDF -> "PDF"
    SessionExportFormat.MARKDOWN -> "MD"
    SessionExportFormat.HTML -> "HTML"
    SessionExportFormat.TXT -> "TXT"
}

@Composable
private fun recordingExportFormatLongLabel(format: SessionExportFormat): String = stringResource(
    when (format) {
        SessionExportFormat.MARKDOWN -> Res.string.session_export_format_markdown
        SessionExportFormat.TXT -> Res.string.session_export_format_txt
        SessionExportFormat.HTML -> Res.string.session_export_format_html
        SessionExportFormat.PDF -> Res.string.session_export_format_pdf
        SessionExportFormat.PNG -> Res.string.session_export_format_png
    },
)

@Composable
private fun recordingExportScopeLabel(scope: RecordingExportScope): String = stringResource(
    when (scope) {
        RecordingExportScope.ORGANIZED_ONLY -> Res.string.recording_export_scope_organized
        RecordingExportScope.ORGANIZED_AND_RAW -> Res.string.recording_export_scope_both
        RecordingExportScope.RAW_ONLY -> Res.string.recording_export_scope_raw
    },
)

private const val EXPORT_BASE_WIDTH_PX = 1440
