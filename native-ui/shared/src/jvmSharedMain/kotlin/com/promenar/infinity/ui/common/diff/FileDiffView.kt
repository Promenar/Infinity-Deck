package com.promenar.infinity.ui.common.diff

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.resources.diff_reader_before
import com.promenar.infinity.resources.diff_reader_after
import com.promenar.infinity.resources.diff_reader_fold
import com.promenar.infinity.resources.diff_reader_omission
import com.promenar.infinity.resources.common_cd_collapse
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.file_diff_added_lines_a11y
import com.promenar.infinity.resources.file_diff_approximate_counts
import com.promenar.infinity.resources.file_diff_binary
import com.promenar.infinity.resources.file_diff_complex_summary
import com.promenar.infinity.resources.file_diff_counts_a11y
import com.promenar.infinity.resources.file_diff_expand_action
import com.promenar.infinity.resources.file_diff_expand_unchanged
import com.promenar.infinity.resources.file_diff_large_summary
import com.promenar.infinity.resources.file_diff_line_added_a11y
import com.promenar.infinity.resources.file_diff_line_blank_a11y
import com.promenar.infinity.resources.file_diff_line_context_a11y
import com.promenar.infinity.resources.file_diff_line_no_newline_a11y
import com.promenar.infinity.resources.file_diff_line_removed_a11y
import com.promenar.infinity.resources.file_diff_no_changes
import com.promenar.infinity.resources.file_diff_no_newline_marker
import com.promenar.infinity.resources.file_diff_omitted_unchanged
import com.promenar.infinity.resources.file_diff_omitted_unknown
import com.promenar.infinity.resources.file_diff_pair_a11y
import com.promenar.infinity.resources.file_diff_removed_lines_a11y
import com.promenar.infinity.resources.file_diff_switch_to_side_by_side
import com.promenar.infinity.resources.file_diff_switch_to_unified
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIdentifierText
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors

/** 差异视图模式：统一视图逐行交替显示删除与新增；并排视图左旧右新。 */
enum class FileDiffViewMode { UNIFIED, SIDE_BY_SIDE }

object FileDiffViewDefaults {
    /** 内部视口的默认最大高度；放进可滚动父容器时必须保持有限值。 */
    val MaxViewportHeight: Dp = 480.dp

    /** 组件宽度低于此值时默认统一视图，否则默认并排视图。 */
    val SideBySideMinWidth: Dp = 600.dp
}

/**
 * 由新旧全文直接渲染差异。模型在组合中同步计算（受 [FileDiffLimits] 的行数、字节与回溯表规模上限约束）；
 * 输入可能接近上限时，应在 `Dispatchers.Default` 上调用 [FileDiffModel.fromTexts] 后改用模型重载。
 */
@Composable
fun FileDiffView(
    oldText: String,
    newText: String,
    modifier: Modifier = Modifier,
    fileName: String? = null,
    isBinary: Boolean = false,
    changeKind: FileChangeKind? = null,
    initialMode: FileDiffViewMode? = null,
    maxViewportHeight: Dp = FileDiffViewDefaults.MaxViewportHeight,
) {
    val model = remember(oldText, newText, fileName, isBinary, changeKind) {
        FileDiffModel.fromTexts(oldText, newText, fileName, isBinary, changeKind)
    }
    FileDiffView(model, modifier, initialMode, maxViewportHeight)
}

/**
 * 可复用的文件差异视图：头部显示文件名与 `+N −M` 汇总；正文支持统一 / 并排两种视图、
 * 新旧行号、增删着色加 `+` / `−` 标记、未变更区段折叠展开，以及二进制与大文件降级。
 *
 * 滚动结构：正文是组件自有的单一视口——外层 `Box` 先以 `heightIn(max = maxViewportHeight)` 限高，
 * 再挂唯一一个横向 `Modifier.scrollable`；其内与视口等宽的 `LazyColumn` 负责纵向滚动与按需组合。
 * 横向滚动只平移代码列（各行代码文本按自然宽度测量、裁剪在单元格内并在放置阶段偏移），行号与标记栏固定，
 * 并排视图左右两侧同步平移且始终各占一半宽度。行内容回调中不叠加任何 `horizontalScroll` / `verticalScroll`，
 * 组件宽度始终等于父容器给定宽度，长行不会撑宽页面。超过 [DIFF_MAX_DISPLAY_CHARS] 的单行截断显示。
 *
 * 在可滚动父容器（聊天消息列表 `LazyColumn`、`verticalScroll` 页面等）中使用时：
 * - [maxViewportHeight] 必须是有限值（默认 480dp），否则内部 `LazyColumn` 会在无限高度约束下测量而崩溃；
 * - 视口内容可滚动时，纵向手势先由视口消费，到达边界后再交给父列表；
 * - 只有在父容器给出有界高度的全屏面板中，才可传 `Dp.Infinity` 并用 [modifier] 约束高度；
 * - 父容器的宽度必须有界，不要把组件放进 `horizontalScroll` 或 `LazyRow` 等横向无界容器。
 *
 * @param model 由 [FileDiffModel.fromTexts] 或 [FileDiffModel.fromDiffLines] 构建的数据模型。
 * @param initialMode 初始视图模式；为空时按宽度自动选择（低于 [FileDiffViewDefaults.SideBySideMinWidth] 用统一视图）。
 *   用户在头部切换后以用户选择为准。
 * @param maxViewportHeight 正文视口的最大高度，内容较少时按内容高度收缩。
 */
@Composable
fun FileDiffView(
    model: FileDiffModel,
    modifier: Modifier = Modifier,
    initialMode: FileDiffViewMode? = null,
    maxViewportHeight: Dp = FileDiffViewDefaults.MaxViewportHeight,
    showFileName: Boolean = true,
    targetLine: Int? = null,
    showHeader: Boolean = true,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val viewportWidth = maxWidth
        val autoMode = if (viewportWidth < FileDiffViewDefaults.SideBySideMinWidth) {
            FileDiffViewMode.UNIFIED
        } else {
            FileDiffViewMode.SIDE_BY_SIDE
        }
        var chosenMode by rememberSaveable(initialMode, showHeader) { mutableStateOf(initialMode) }
        val mode = chosenMode ?: autoMode
        val content = model.content
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(.73f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(.46f)),
        ) {
            Column {
                if (showHeader) FileDiffHeader(
                    model = if (showFileName) model else model.copy(fileName = null),
                    mode = mode,
                    showModeToggle = content is FileDiffContent.Lines && content.lines.isNotEmpty(),
                    onToggleMode = {
                        chosenMode = if (mode == FileDiffViewMode.UNIFIED) {
                            FileDiffViewMode.SIDE_BY_SIDE
                        } else {
                            FileDiffViewMode.UNIFIED
                        }
                    },
                )
                if (showHeader) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(.46f))
                when (content) {
                    FileDiffContent.Binary -> DiffMessage(stringResource(Res.string.file_diff_binary))
                    is FileDiffContent.Summary -> DiffMessage(summaryMessage(model, content.reason))
                    is FileDiffContent.Lines -> if (content.lines.isEmpty()) {
                        DiffMessage(stringResource(Res.string.file_diff_no_changes))
                    } else {
                        key(content, targetLine) {
                            DiffViewport(content, mode, viewportWidth, maxViewportHeight, targetLine)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileDiffHeader(
    model: FileDiffModel,
    mode: FileDiffViewMode,
    showModeToggle: Boolean,
    onToggleMode: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(
                start = InfinitySpacing.Medium,
                end = if (showModeToggle) InfinitySpacing.XSmall else InfinitySpacing.Medium,
                top = InfinitySpacing.XSmall,
                bottom = InfinitySpacing.XSmall,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        if (model.fileName != null) {
            InfinityScrollingLine(modifier = Modifier.weight(1f), alignEnd = true) {
                InfinityIdentifierText(
                    text = model.fileName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
        DiffCounts(model, if (model.fileName == null) Modifier.weight(1f) else Modifier)
        if (showModeToggle) {
            DiffCopyButton { (model.content as FileDiffContent.Lines).patchText() }
            val toSideBySide = mode == FileDiffViewMode.UNIFIED
            InfinityIconButton(
                icon = if (toSideBySide) Icons.Rounded.VerticalSplit else Icons.Rounded.ViewStream,
                contentDescription = stringResource(
                    if (toSideBySide) Res.string.file_diff_switch_to_side_by_side else Res.string.file_diff_switch_to_unified,
                ),
                onClick = onToggleMode,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
            )
        }
    }
}

/** 头部 `+N −M` 汇总：颜色之外以符号区分，读屏读出“新增 N 行，删除 M 行”。 */
@Composable
private fun DiffCounts(model: FileDiffModel, modifier: Modifier) {
    val added = model.headerAdded
    val removed = model.headerRemoved
    if (added == null && removed == null) return
    val addedColor = MaterialTheme.infinityDomainColors.success
    val removedColor = MaterialTheme.colorScheme.error
    val parts = listOfNotNull(
        added?.let { pluralStringResource(Res.plurals.file_diff_added_lines_a11y, it, it) },
        removed?.let { pluralStringResource(Res.plurals.file_diff_removed_lines_a11y, it, it) },
    )
    val joined = if (parts.size == 2) stringResource(Res.string.file_diff_counts_a11y, parts[0], parts[1]) else parts.first()
    val description = if (model.stats?.isApproximate == true) {
        stringResource(Res.string.file_diff_approximate_counts, joined)
    } else {
        joined
    }
    Text(
        text = buildAnnotatedString {
            if (added != null) withStyle(SpanStyle(color = addedColor)) { append("+$added") }
            if (added != null && removed != null) append(" ")
            if (removed != null) withStyle(SpanStyle(color = removedColor)) { append("−$removed") }
        },
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = InfinityMonospace),
        softWrap = false,
        maxLines = 1,
    )
}

@Composable
private fun summaryMessage(model: FileDiffModel, reason: FileDiffSummaryReason): String {
    val counts = model.countsLabel.orEmpty()
    val shownCounts = if (model.stats?.isApproximate == true) {
        stringResource(Res.string.file_diff_approximate_counts, counts)
    } else {
        counts
    }
    return when (reason) {
        FileDiffSummaryReason.LARGE_FILE -> stringResource(Res.string.file_diff_large_summary, shownCounts)
        FileDiffSummaryReason.TOO_COMPLEX -> stringResource(Res.string.file_diff_complex_summary, shownCounts)
    }
}

@Composable
private fun DiffMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(InfinitySpacing.Large),
    )
}

/** 行号栏、标记栏与代码列内容的测量宽度；全部按当前字体与字号测量，大字号下同步放大。 */
@Immutable
private data class DiffMetrics(
    val numberWidth: Dp,
    val markerWidth: Dp,
    val unifiedCodeWidth: Dp,
    val sideCodeWidth: Dp,
)

private val DiffNumberPadding = 4.dp
private val DiffCodePadding = 8.dp
private val DiffDividerWidth = 1.dp

@Composable
private fun rememberDiffMetrics(lines: List<NumberedDiffLine>, codeStyle: TextStyle): DiffMetrics {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(lines, codeStyle, density, measurer) {
        fun width(text: String): Dp = with(density) {
            measurer.measure(text, codeStyle, softWrap = false, maxLines = 1).size.width.toDp()
        }
        fun codeWidth(candidates: List<String>): Dp =
            (candidates.maxOfOrNull { width(it) } ?: 0.dp) + DiffCodePadding
        val maxNumber = lines.maxOf { maxOf(it.oldLineNumber ?: 0, it.newLineNumber ?: 0) }
        val digits = maxOf(2, maxNumber.toString().length)
        DiffMetrics(
            numberWidth = width("0".repeat(digits)) + DiffNumberPadding * 2,
            markerWidth = maxOf(width("+"), width("−")) + DiffNumberPadding,
            unifiedCodeWidth = codeWidth(widestDisplayCandidates(lines)),
            sideCodeWidth = maxOf(
                codeWidth(widestDisplayCandidates(lines.filter { it.kind != DiffLineKind.ADDED })),
                codeWidth(widestDisplayCandidates(lines.filter { it.kind != DiffLineKind.REMOVED })),
            ),
        )
    }
}

/**
 * 正文视口：限高的 `Box` 上挂唯一的横向 `scrollable`，内部 `LazyColumn` 与视口等宽并负责纵向滚动。
 * 横向滚动只平移代码列（行号与标记栏固定），并排视图左右两侧同步平移；偏移量在放置阶段读取，滚动时不触发行重组。
 */
@Composable
private fun DiffViewport(
    content: FileDiffContent.Lines,
    mode: FileDiffViewMode,
    viewportWidth: Dp,
    maxViewportHeight: Dp,
    targetLine: Int?,
    slice: DiffSlice? = null,
) {
    val compact = slice != null
    val split = mode == FileDiffViewMode.SIDE_BY_SIDE
    val small = compact || (split && viewportWidth < FileDiffViewDefaults.SideBySideMinWidth)
    val codeStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = InfinityMonospace,
        fontSize = if (small) 11.5.sp else 12.sp,
        lineHeight = if (small) 19.5.sp else 20.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
        lineBreak = LineBreak.Simple,
    )
    val metrics = rememberDiffMetrics(content.lines, codeStyle)
    val colors = fileDiffColors()
    val folds = remember(content) { content.segments.indices.filter { content.segments[it] is DiffSegment.Folded }.toSet() }
    var expanded by remember(content, targetLine) {
        mutableStateOf(folds.filterTo(mutableSetOf()) { i ->
            targetLine != null && content.segments[i].lines.any { it.newLineNumber == targetLine }
        }.toSet())
    }
    val pairedSegments = remember(content, mode) {
        if (split) content.segments.map { pairSideBySide(it.lines) } else null
    }
    val items = remember(content, pairedSegments, expanded) {
        buildDiffItems(content.segments, pairedSegments, expanded)
    }
    val jumps = remember(items) { items.changeStarts() }
    var selected by remember(content, targetLine) {
        mutableStateOf(content.lines.firstOrNull { targetLine != null && it.newLineNumber == targetLine }
            ?: content.lines.firstOrNull { it.kind != DiffLineKind.CONTEXT })
    }
    val focus = remember(items, selected) {
        items.indexOfFirst { selected != null && (it.anchor === selected || (it is DiffListItem.Paired && it.row.old === selected)) }
            .takeIf { it >= 0 } ?: jumps.firstOrNull() ?: 0
    }
    val rail = if (compact) 0.dp else 14.dp
    val doubleNumbers = !compact && !split && viewportWidth >= 520.dp
    val codeViewportWidth = (viewportWidth - rail - if (split) DiffDividerWidth else 0.dp) /
        (if (split) 2 else 1) - metrics.numberWidth * (if (doubleNumbers) 2 else 1) - metrics.markerWidth
    val codeContentWidth = if (split) metrics.sideCodeWidth else metrics.unifiedCodeWidth
    val maxScroll = with(LocalDensity.current) {
        if (codeViewportWidth.value.isFinite()) (codeContentWidth - codeViewportWidth).toPx().coerceAtLeast(0f) else 0f
    }
    val currentMaxScroll by rememberUpdatedState(maxScroll)
    var scrollPx by remember { mutableFloatStateOf(0f) }
    val scrollableState = rememberScrollableState { delta ->
        val current = scrollPx.coerceAtMost(currentMaxScroll)
        val target = (current - delta).coerceIn(0f, currentMaxScroll)
        scrollPx = target
        current - target
    }
    val codeOffset: () -> Int = remember { { -scrollPx.coerceAtMost(currentMaxScroll).roundToInt() } }
    val pan = Modifier.fillMaxWidth().scrollable(scrollableState, Orientation.Horizontal, enabled = maxScroll > 0f)
    if (slice != null) {
        Column(pan.padding(bottom = 6.dp)) {
            @Composable
            fun omission(n: Int?) {
                if (n != 0) Text(
                    if (n == null) stringResource(Res.string.file_diff_omitted_unknown)
                    else stringResource(Res.string.diff_reader_omission, n),
                    Modifier.padding(start = metrics.numberWidth + metrics.markerWidth),
                    style = MaterialTheme.typography.labelSmall, color = colors.number, maxLines = 1, softWrap = false,
                )
            }
            omission(slice.before)
            slice.lines.forEach { line ->
                UnifiedDiffRow(line, metrics, colors, codeStyle, codeOffset, false, selected === line) { selected = line }
            }
            omission(slice.after)
        }
        return
    }
    val state = key(mode) { rememberLazyListState((focus - 2).coerceAtLeast(0)) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().heightIn(max = maxViewportHeight)) {
        if (split) Row(Modifier.fillMaxWidth().background(colors.fold).padding(vertical = 5.dp)) {
            for (id in listOf(Res.string.diff_reader_before, Res.string.diff_reader_after)) {
                Text(stringResource(id), Modifier.weight(1f).padding(start = 12.dp),
                    color = colors.number, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            }
        }
        Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
            LazyColumn(
                state = state,
                modifier = pan.padding(end = rail),
                contentPadding = PaddingValues(vertical = InfinitySpacing.XSmall),
            ) {
                items(items, key = { it.key }, contentType = { it.contentType }) { item ->
                    when (item) {
                        is DiffListItem.Unified -> UnifiedDiffRow(item.line, metrics, colors, codeStyle, codeOffset,
                            doubleNumbers, item === items[focus]) { selected = item.line }
                        is DiffListItem.Paired -> SideBySideDiffRow(item.row, metrics, colors, codeStyle, codeOffset,
                            item === items[focus]) { selected = item.anchor }
                        is DiffListItem.Fold -> FoldedDiffRow(
                            hiddenCount = item.hiddenCount,
                            colors = colors,
                            expanded = item.segmentIndex in expanded,
                            onExpand = {
                                expanded = if (item.segmentIndex in expanded) expanded - item.segmentIndex else expanded + item.segmentIndex
                            },
                        )
                        is DiffListItem.Omitted -> OmittedDiffRow(item.lineCount, colors)
                    }
                }
            }
            Box(Modifier.matchParentSize()) {
                DiffRail(items.size, jumps, state, Modifier.align(Alignment.CenterEnd).width(rail).fillMaxHeight())
            }
        }
        val anchor = items.getOrNull(focus)?.anchor
        val total = remember(content, anchor?.newLineNumber == null) {
            if (!content.hasCompleteSource) null
            else content.lines.maxOfOrNull { if (anchor?.newLineNumber == null) it.oldLineNumber ?: 0 else it.newLineNumber ?: 0 }
        }
        val number = items.getOrNull(focus)?.lineNumber
        DiffNavigation(
            position = if (number == null) "" else if (total == null) "$number" else "$number / $total",
            jumps = jumps, focus = focus, canFold = folds.isNotEmpty(), expanded = expanded.isNotEmpty(),
            toggle = { expanded = if (expanded.isEmpty()) folds else emptySet() },
            jump = { index ->
                selected = items[index].anchor
                scope.launch { state.animateScrollToItem((index - 2).coerceAtLeast(0)) }
            },
        )
    }
}

@Composable
internal fun DiffSliceBody(slice: DiffSlice) {
    val content = remember(slice) { FileDiffContent.Lines(slice.lines, listOf(DiffSegment.Shown(slice.lines))) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        DiffViewport(content, FileDiffViewMode.UNIFIED, maxWidth, Dp.Infinity, null, slice)
    }
}

@Composable
private fun UnifiedDiffRow(
    line: NumberedDiffLine,
    metrics: DiffMetrics,
    colors: FileDiffColors,
    codeStyle: TextStyle,
    codeOffset: () -> Int,
    doubleNumbers: Boolean,
    focused: Boolean,
    onFocus: () -> Unit,
) {
    val palette = colors.paletteFor(line.kind)
    val description = lineDescription(line)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(palette.background)
            .drawWithContent {
                if (focused) {
                    drawRect(colors.context.marker.copy(.055f))
                    drawLine(colors.context.marker.copy(.55f), Offset(0f, size.height), Offset(size.width, size.height), 1f)
                }
                drawContent()
            }
            .clickable(onClick = onFocus)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        if (doubleNumbers) LineNumberCell(line.oldLineNumber, metrics.numberWidth, palette, colors, codeStyle)
        LineNumberCell(if (doubleNumbers) line.newLineNumber else line.newLineNumber ?: line.oldLineNumber,
            metrics.numberWidth, palette, colors, codeStyle)
        DiffLineBody(line, metrics, palette, colors, codeStyle, codeOffset, Modifier.weight(1f))
    }
}

@Composable
private fun SideBySideDiffRow(
    row: SideBySideRow,
    metrics: DiffMetrics,
    colors: FileDiffColors,
    codeStyle: TextStyle,
    codeOffset: () -> Int,
    focused: Boolean,
    onFocus: () -> Unit,
) {
    val oldDescription = row.old?.let { lineDescription(it) }
    val newDescription = row.new?.let { lineDescription(it) }
    val description = when {
        row.old === row.new || newDescription == null -> oldDescription.orEmpty()
        oldDescription == null -> newDescription
        else -> stringResource(Res.string.file_diff_pair_a11y, oldDescription, newDescription)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .drawWithContent {
                if (focused) {
                    drawRect(colors.context.marker.copy(.055f))
                    drawLine(colors.context.marker.copy(.55f), Offset(0f, size.height), Offset(size.width, size.height), 1f)
                }
                drawContent()
            }
            .clickable(onClick = onFocus)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        SideCell(row.old, row.old?.oldLineNumber, metrics, colors, codeStyle, codeOffset, Modifier.weight(1f))
        Box(
            Modifier
                .width(DiffDividerWidth)
                .fillMaxHeight()
                .background(colors.divider),
        )
        SideCell(row.new, row.new?.newLineNumber, metrics, colors, codeStyle, codeOffset, Modifier.weight(1f))
    }
}

@Composable
private fun SideCell(
    line: NumberedDiffLine?,
    number: Int?,
    metrics: DiffMetrics,
    colors: FileDiffColors,
    codeStyle: TextStyle,
    codeOffset: () -> Int,
    modifier: Modifier,
) {
    if (line == null) {
        Box(modifier.fillMaxHeight().background(colors.emptySide))
        return
    }
    val palette = colors.paletteFor(line.kind)
    Row(modifier.fillMaxHeight().background(palette.background)) {
        LineNumberCell(number, metrics.numberWidth, palette, colors, codeStyle)
        DiffLineBody(line, metrics, palette, colors, codeStyle, codeOffset, Modifier.weight(1f))
    }
}

/**
 * 标记栏 + 代码列；缺少末尾换行的行在代码下方追加 Git 风格提示。
 * 代码列按内容自然宽度测量（不受单元格宽度约束），裁剪在单元格内并按 [codeOffset] 平移。
 */
@Composable
private fun DiffLineBody(
    line: NumberedDiffLine,
    metrics: DiffMetrics,
    palette: DiffLinePalette,
    colors: FileDiffColors,
    codeStyle: TextStyle,
    codeOffset: () -> Int,
    modifier: Modifier,
) {
    Row(modifier) {
        Text(
            text = when (line.kind) {
                DiffLineKind.ADDED -> "+"
                DiffLineKind.REMOVED -> "−"
                DiffLineKind.CONTEXT -> " "
            },
            style = codeStyle.copy(textAlign = TextAlign.Center),
            color = palette.marker,
            softWrap = false,
            maxLines = 1,
            modifier = Modifier.width(metrics.markerWidth).fillMaxHeight().background(palette.gutter),
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clipToBounds(),
        ) {
            Column(
                Modifier
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .offset { IntOffset(codeOffset(), 0) }
                    .padding(end = DiffCodePadding),
            ) {
                val domain = MaterialTheme.infinityDomainColors
                val code = remember(line.content, domain) { highlightDiffSource(diffDisplayText(line.content), domain) }
                Text(
                    text = code,
                    style = codeStyle,
                    color = colors.code,
                    softWrap = false,
                    maxLines = 1,
                )
                if (line.missingFinalNewline) {
                    Text(
                        text = stringResource(Res.string.file_diff_no_newline_marker),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.number,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LineNumberCell(
    number: Int?,
    width: Dp,
    palette: DiffLinePalette,
    colors: FileDiffColors,
    codeStyle: TextStyle,
) {
    Text(
        text = number?.toString().orEmpty(),
        style = codeStyle.copy(textAlign = TextAlign.End),
        color = if (palette == colors.context) colors.number else palette.marker,
        softWrap = false,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(palette.gutter)
            .drawWithContent {
                if (palette != colors.context && number != null) {
                    drawRect(palette.marker.copy(.65f), size = Size(1.6.dp.toPx(), size.height))
                }
                if (number != null && number % 5 == 0) {
                    drawLine(palette.marker.copy(.54f), Offset(0f, size.height / 2), Offset(4.dp.toPx(), size.height / 2), 1.dp.toPx())
                }
                drawContent()
            }
            .padding(horizontal = DiffNumberPadding),
    )
}

/** 折叠区段：整行可点，读屏按“展开 N 行未变更内容”按钮朗读。 */
@Composable
private fun FoldedDiffRow(
    hiddenCount: Int,
    colors: FileDiffColors,
    expanded: Boolean,
    onExpand: () -> Unit,
) {
    val label = if (expanded) stringResource(Res.string.diff_reader_fold, hiddenCount)
    else pluralStringResource(Res.plurals.file_diff_expand_unchanged, hiddenCount, hiddenCount)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .background(colors.fold)
            .clickable(
                onClickLabel = stringResource(if (expanded) Res.string.common_cd_collapse else Res.string.file_diff_expand_action),
                role = Role.Button,
                onClick = onExpand,
            )
            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.XSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Icon(
            imageVector = if (expanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1, softWrap = false,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.weight(.3f).height(1.dp).background(MaterialTheme.colorScheme.primary.copy(.13f)))
    }
}

/** 未保存内容的折叠区段：与折叠行同样的底色，但不可点击，说明这些未变更行没有随记录保存。 */
@Composable
private fun OmittedDiffRow(lineCount: Int?, colors: FileDiffColors) {
    val label = if (lineCount != null) {
        pluralStringResource(Res.plurals.file_diff_omitted_unchanged, lineCount, lineCount)
    } else {
        stringResource(Res.string.file_diff_omitted_unknown)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .background(colors.fold)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.XSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Icon(
            imageVector = Icons.Rounded.MoreHoriz,
            contentDescription = null,
            tint = colors.number,
            modifier = Modifier.size(InfinitySpacing.RowIconSize),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.number,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun lineDescription(line: NumberedDiffLine): String {
    val text = diffDisplayText(line.content).ifBlank { stringResource(Res.string.file_diff_line_blank_a11y) }
    val base = when (line.kind) {
        DiffLineKind.ADDED -> stringResource(Res.string.file_diff_line_added_a11y, line.newLineNumber ?: 0, text)
        DiffLineKind.REMOVED -> stringResource(Res.string.file_diff_line_removed_a11y, line.oldLineNumber ?: 0, text)
        DiffLineKind.CONTEXT -> stringResource(Res.string.file_diff_line_context_a11y, line.newLineNumber ?: 0, text)
    }
    return if (line.missingFinalNewline) stringResource(Res.string.file_diff_line_no_newline_a11y, base) else base
}

/** 单类差异行的配色：整行底色、行号栏底色与 `+` / `−` 标记色。 */
@Immutable
private data class DiffLinePalette(
    val background: Color,
    val gutter: Color,
    val marker: Color,
)

@Immutable
private data class FileDiffColors(
    val context: DiffLinePalette,
    val added: DiffLinePalette,
    val removed: DiffLinePalette,
    val emptySide: Color,
    val fold: Color,
    val divider: Color,
    val number: Color,
    val code: Color,
) {
    fun paletteFor(kind: DiffLineKind): DiffLinePalette = when (kind) {
        DiffLineKind.CONTEXT -> context
        DiffLineKind.ADDED -> added
        DiffLineKind.REMOVED -> removed
    }
}

/**
 * 以主题成功色与错误色轻染行底和行号栏。
 */
@Composable
@ReadOnlyComposable
private fun fileDiffColors(): FileDiffColors {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    return FileDiffColors(
        context = DiffLinePalette(
            background = Color.Transparent,
            gutter = scheme.primary.copy(.045f),
            marker = scheme.primary,
        ),
        added = DiffLinePalette(
            background = domain.success.copy(alpha = .095f),
            gutter = domain.success.copy(alpha = .045f),
            marker = domain.success,
        ),
        removed = DiffLinePalette(
            background = scheme.error.copy(alpha = .095f),
            gutter = scheme.error.copy(alpha = .045f),
            marker = scheme.error,
        ),
        emptySide = scheme.surfaceContainer,
        fold = scheme.primary.copy(.055f),
        divider = scheme.outlineVariant,
        number = scheme.onSurfaceVariant,
        code = scheme.onSurface,
    )
}
