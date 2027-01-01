package com.promenar.infinity.ui.rag

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Canvas
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.doc_editor_chars
import com.promenar.infinity.resources.doc_editor_content_input_description
import com.promenar.infinity.resources.doc_editor_editing
import com.promenar.infinity.resources.doc_editor_typing_placeholder
import com.promenar.infinity.resources.doc_flow_source_hide
import com.promenar.infinity.resources.doc_flow_source_number
import com.promenar.infinity.resources.doc_flow_source_show
import com.promenar.infinity.resources.doc_flow_source_unsaved
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** 与正文统计共用 CR、LF、CRLF 分行口径，软换行不产生新编号。 */
internal class DocSourceLines(text: String) {
    val starts: IntArray

    init {
        var offsets = IntArray(64)
        var count = 1
        for (i in text.indices) {
            val ch = text[i]
            if (ch == '\n' || (ch == '\r' && text.getOrNull(i + 1) != '\n')) {
                if (count == offsets.size) offsets = offsets.copyOf(count * 2)
                offsets[count++] = i + 1
            }
        }
        starts = offsets.copyOf(count)
    }

    fun lineAt(offset: Int): Int =
        starts.binarySearch(offset.coerceAtLeast(0)).let { if (it < 0) -it - 2 else it }
}

private val markup = Regex("""(?m)^#{1,6} .+$|^>.*$|`[^`\r\n]+`|\*\*[^*\r\n]+\*\*|!\[[^\]\r\n]*]\([^\)\r\n]*\)|^[ \t]*[-+] """)

private fun isLineStart(text: String, index: Int): Boolean {
    if (index <= 0) return true
    val prev = text[index - 1]
    if (prev == '\n') return true
    return prev == '\r' && (index >= text.length || text[index] != '\n')
}

/**
 * 源码语法高亮转换：所有正则分支均严格单行匹配，按未变更前后缀整行增量复用 [SpanStyle]，
 * 仅对中间发生修改的少数行重跑正则，消除大文档逐键全文扫描与重复样式分配。
 */
private class IncrementalSourceVisualTransformation(
    primary: Color,
    muted: Color,
    private val query: String,
) : VisualTransformation {
    private val quoteStyle = SpanStyle(color = muted, fontWeight = FontWeight.Normal)
    private val accentStyle = SpanStyle(color = primary, fontWeight = FontWeight.Normal)
    private val strongAccentStyle = SpanStyle(color = primary, fontWeight = FontWeight.SemiBold)
    private val queryStyle = SpanStyle(background = primary.copy(alpha = .17f))

    private var lastInput: AnnotatedString? = null
    private var lastTransformed: TransformedText? = null
    private var lastText: String = ""
    private var lastMarkupSpans: List<AnnotatedString.Range<SpanStyle>> = emptyList()

    override fun filter(text: AnnotatedString): TransformedText {
        val cached = lastTransformed
        if (cached != null && lastInput == text) return cached
        val raw = text.text
        val spans = if (raw == lastText && lastInput != null) {
            lastMarkupSpans
        } else {
            updateMarkupSpans(raw).also {
                lastText = raw
                lastMarkupSpans = it
            }
        }
        val styled = buildAnnotatedString {
            append(text)
            for (i in spans.indices) {
                val range = spans[i]
                addStyle(range.item, range.start, range.end)
            }
            if (query.isNotBlank()) {
                var hit = raw.indexOf(query, ignoreCase = true)
                while (hit >= 0) {
                    addStyle(queryStyle, hit, hit + query.length)
                    hit = raw.indexOf(query, hit + query.length, ignoreCase = true)
                }
            }
        }
        return TransformedText(styled, OffsetMapping.Identity).also {
            lastInput = text
            lastTransformed = it
        }
    }

    private fun styleForLead(lead: Char): SpanStyle = when (lead) {
        '>' -> quoteStyle
        '#', '*' -> strongAccentStyle
        else -> accentStyle
    }

    private fun scanRange(raw: String, start: Int, end: Int, out: MutableList<AnnotatedString.Range<SpanStyle>>) {
        if (start >= end) return
        val slice = if (start == 0 && end == raw.length) raw else raw.substring(start, end)
        markup.findAll(slice).forEach { match ->
            val matchStart = start + match.range.first
            val matchEnd = start + match.range.last + 1
            out.add(AnnotatedString.Range(styleForLead(raw[matchStart]), matchStart, matchEnd))
        }
    }

    private fun updateMarkupSpans(raw: String): List<AnnotatedString.Range<SpanStyle>> {
        if (lastInput == null || lastText.isEmpty() || raw.isEmpty()) {
            return buildList { scanRange(raw, 0, raw.length, this) }
        }
        val prev = lastText
        val minLen = minOf(prev.length, raw.length)
        var commonPrefix = 0
        while (commonPrefix < minLen && prev[commonPrefix] == raw[commonPrefix]) commonPrefix++
        var prefixEnd = commonPrefix
        while (prefixEnd > 0 && !(isLineStart(raw, prefixEnd) && isLineStart(prev, prefixEnd))) {
            prefixEnd--
        }

        val maxSuffix = minOf(prev.length - prefixEnd, raw.length - prefixEnd)
        var commonSuffix = 0
        while (commonSuffix < maxSuffix && prev[prev.length - 1 - commonSuffix] == raw[raw.length - 1 - commonSuffix]) {
            commonSuffix++
        }
        var oldSuffixStart = prev.length - commonSuffix
        var newSuffixStart = raw.length - commonSuffix
        if (oldSuffixStart < prev.length) {
            while (oldSuffixStart < prev.length && !(isLineStart(prev, oldSuffixStart) && isLineStart(raw, newSuffixStart))) {
                oldSuffixStart++
                newSuffixStart++
            }
        }
        if (prefixEnd == 0 && newSuffixStart >= raw.length) {
            return buildList { scanRange(raw, 0, raw.length, this) }
        }

        val delta = raw.length - prev.length
        val oldSpans = lastMarkupSpans
        return buildList(oldSpans.size + 8) {
            // 复用未变更前缀行样式
            for (i in oldSpans.indices) {
                val span = oldSpans[i]
                if (span.end <= prefixEnd) add(span) else break
            }
            // 仅重扫变更的中间行区间
            scanRange(raw, prefixEnd, newSuffixStart, this)
            // 复用并平移未变更后缀行样式
            if (oldSuffixStart < prev.length && oldSpans.isNotEmpty()) {
                var lo = 0
                var hi = oldSpans.size
                while (lo < hi) {
                    val mid = (lo + hi) ushr 1
                    if (oldSpans[mid].start < oldSuffixStart) lo = mid + 1 else hi = mid
                }
                for (i in lo until oldSpans.size) {
                    val span = oldSpans[i]
                    add(AnnotatedString.Range(span.item, span.start + delta, span.end + delta))
                }
            }
        }
    }
}

private fun sourceFilter(primary: Color, muted: Color, query: String): VisualTransformation =
    IncrementalSourceVisualTransformation(primary, muted, query)

@Composable
private fun EditorBar(d: DocFlowState, row: Int) {
    val c = MaterialTheme.colorScheme
    val ink by animateColorAsState(if (d.numbers) c.primary else c.onSurfaceVariant, tween(ms), label = "行号开关")
    val fill by animateColorAsState(
        if (d.numbers) c.primary.copy(alpha = .105f) else c.surfaceContainer,
        tween(ms), label = "行号底色",
    )
    val action = stringResource(if (d.numbers) Res.string.doc_flow_source_hide else Res.string.doc_flow_source_show)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .then(if (d.info) Modifier else Modifier.testTag(UiTags.DOC_EDITOR_STATUS)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.EditNote, null, Modifier.size(19.dp), c.primary)
        Label(
            stringResource(if (d.dirty) Res.string.doc_flow_source_unsaved else Res.string.doc_editor_editing),
            Modifier.padding(start = 5.dp).weight(1f), 13, true, c.primary,
        )
        if (d.scale <= 115 || (d.form > 0 && d.mode != 2)) {
            Label(stringResource(Res.string.doc_editor_chars, d.raw.length), Modifier.padding(end = 12.dp), 12)
        }
        Row(
            Modifier.clip(CircleShape).background(fill)
                .toggleable(value = d.numbers, role = Role.Switch) { d.numbers = it }
                .semantics { contentDescription = action }
                .heightIn(min = 36.dp).padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.FormatListNumbered, null, Modifier.size(16.dp), ink)
            Label(stringResource(Res.string.doc_flow_source_number, row), Modifier.padding(start = 6.dp), 12, true, ink)
        }
    }
    HorizontalDivider(color = c.outlineVariant.copy(alpha = .75f))
}

@Composable
internal fun Editor(d: DocFlowState, split: Boolean) {
    val c = MaterialTheme.colorScheme
    val lines = remember(d.raw) { DocSourceLines(d.raw) }
    val query = if (d.searching) d.search else ""
    val filter = remember(c.primary, c.onSurfaceVariant, query) { sourceFilter(c.primary, c.onSurfaceVariant, query) }
    val big = d.form > 0 && !split
    val px = if (big) 17 else 16
    val edge = if (big) 34.dp else if (d.numbers) 13.dp else 20.dp
    val style = MaterialTheme.typography.bodyLarge.copy(
        color = c.onSurface, fontSize = px.sp, lineHeight = (px + 12).sp,
    )
    val ruler = MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp, fontFamily = InfinityMonospace, fontWeight = FontWeight.Medium, letterSpacing = 0.sp,
    )
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 256)
    val digits = maxOf(2, lines.starts.size.toString().length)
    val gutter = remember(d.numbers, digits, ruler, density, measurer) {
        if (!d.numbers) 0.dp else with(density) {
            measurer.measure("0".repeat(digits), style = ruler).size.width.toDp() + 21.dp
        }
    }
    val cursor = lines.lineAt(d.value.selection.end)
    val inputDescription = stringResource(Res.string.doc_editor_content_input_description)
    val viewport = remember(d) { DocSourceViewport() }
    val scroll = remember(d) { ScrollState(0) }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxSize().background(if (split) c.surfaceContainerLow.copy(alpha = .72f) else Color.Transparent),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 790.dp).fillMaxSize().padding(horizontal = edge)) {
            if (!d.tight) EditorBar(d, cursor + 1)
            val bottom = if (d.tight) 0.dp else 82.dp
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().padding(top = if (d.tight) 0.dp else 12.dp, bottom = bottom),
            ) {
                val height = constraints.maxHeight
                val width = constraints.maxWidth
                val minHeight = maxHeight
                val mode = if (split) 2 else 1
                // 只在显式跳转或换栏时同步位置。输入、拖选及输入法组合不触发重新锚定。
                LaunchedEffect(d.request, d.readerMoved, width, gutter, density, split) {
                    if (d.mode != mode) return@LaunchedEffect
                    val text = snapshotFlow { viewport.layout }.first { it != null } ?: return@LaunchedEffect
                    val offset = d.point.coerceIn(0, text.layoutInput.text.length)
                    scroll.scrollTo(text.getLineTop(text.getLineForOffset(offset)).roundToInt())
                }
                LaunchedEffect(d.editingFocus) {
                    if (d.editingFocus > 0 && !d.searching && d.mode == mode) focus.requestFocus()
                }
                LaunchedEffect(scroll, mode) {
                    snapshotFlow { scroll.value to scroll.isScrollInProgress }.collect { (top, moving) ->
                        if (moving && !viewport.selecting && d.mode == mode && d.value.selection.collapsed) {
                            val text = viewport.layout ?: return@collect
                            d.locate(text.getLineStart(text.getLineForVerticalPosition(top + 1f)))
                        }
                    }
                }
                LaunchedEffect(d.value.selection, d.raw, focused, height) {
                    if (!focused || d.mode != mode || !d.value.selection.collapsed || height <= 0) return@LaunchedEffect
                    val result = snapshotFlow { viewport.layout }.first { it?.layoutInput?.text?.text == d.raw }
                        ?: return@LaunchedEffect
                    val caret = result.getCursorRect(d.value.selection.end)
                    when {
                        caret.top < scroll.value -> scroll.scrollTo(caret.top.roundToInt())
                        caret.bottom > scroll.value + height -> scroll.scrollTo((caret.bottom - height).roundToInt())
                    }
                }
                Box(Modifier.fillMaxSize().clipToBounds()) {
                    Canvas(Modifier.matchParentSize()) {
                        if (!d.numbers) return@Canvas
                        val layout = viewport.layout ?: return@Canvas
                        if (layout.layoutInput.text.length != d.raw.length) return@Canvas
                        val top = scroll.value.toFloat()
                        val axis = gutter.toPx() - 10.dp.toPx()
                        drawLine(c.outlineVariant.copy(alpha = .60f), Offset(axis, 0f), Offset(axis, size.height), 1.dp.toPx())
                        val first = layout.getLineStart(layout.getLineForVerticalPosition(top))
                        for (k in lines.lineAt(first) until lines.starts.size) {
                            val line = layout.getLineForOffset(lines.starts[k])
                            val y = layout.getLineTop(line) - top
                            if (y > size.height) break
                            val lit = k == cursor
                            if (lit) {
                                val next = if (k == lines.starts.lastIndex) layout.size.height - top else
                                    layout.getLineTop(layout.getLineForOffset(lines.starts[k + 1])) - top
                                drawRect(c.primary.copy(alpha = .030f), Offset(axis, y), Size(size.width - axis, next - y))
                                drawLine(c.primary, Offset(axis, y + 3.dp.toPx()), Offset(axis, next - 3.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                            }
                            if (layout.getLineBottom(line) < top) continue
                            val label = measurer.measure((k + 1).toString(), style = ruler)
                            drawText(
                                label, color = if (lit) c.primary else c.onSurfaceVariant.copy(alpha = .66f),
                                topLeft = Offset(axis - 7.dp.toPx() - label.size.width, layout.getLineBaseline(line) - top - label.firstBaseline),
                            )
                        }
                    }
                    Box(
                        Modifier.fillMaxSize().padding(start = gutter)
                            .docSelectionScroll(d, scroll, viewport).verticalScroll(scroll),
                    ) {
                        BasicTextField(
                            value = d.value,
                            onValueChange = d::update,
                            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight).focusRequester(focus)
                                .onFocusChanged { focused = it.isFocused }
                                .testTag(UiTags.DOC_EDITOR_INPUT).semantics { contentDescription = inputDescription },
                            textStyle = style.forInput(), visualTransformation = filter, cursorBrush = SolidColor(c.primary),
                            onTextLayout = { viewport.layout = it },
                            decorationBox = { inner ->
                                Box {
                                    if (d.raw.isEmpty()) Text(stringResource(Res.string.doc_editor_typing_placeholder), color = c.onSurfaceVariant)
                                    inner()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
