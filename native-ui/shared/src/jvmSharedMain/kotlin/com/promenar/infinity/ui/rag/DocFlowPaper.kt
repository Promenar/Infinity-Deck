package com.promenar.infinity.ui.rag

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.doc_flow_read_library
import com.promenar.infinity.resources.doc_flow_read_meta
import com.promenar.infinity.resources.doc_flow_read_time
import com.promenar.infinity.resources.doc_flow_read_sections
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.resources.doc_flow_read_top
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.MessageMarkdownText
import com.promenar.infinity.ui.testing.UiTags
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

@Composable
internal fun LinearIndicator(d: DocFlowState) {
    val palette = scheme
    val progress by animateFloatAsState(d.position, tween(ms), label = "阅读位置")
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
        drawRect(palette.outlineVariant.copy(.45f))
        drawRect(palette.primary, size = Size(size.width * progress, size.height))
    }
}

@Composable
private fun DocumentHeading(d: DocFlowState, wide: Boolean) {
    val palette = scheme
    val size = if (wide) 33 else 26
    Column(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(24.dp, 18.dp)) {
                for (i in 0..4) for (j in 0..2) {
                    drawCircle(
                        palette.primary.copy((1f - i * .15f) * (1f - j * .14f)),
                        1.45.dp.toPx(),
                        Offset((2 + i * 4).dp.toPx(), (5 + j * 4).dp.toPx()),
                    )
                }
            }
            Label(stringResource(Res.string.doc_flow_read_library), Modifier.padding(start = 6.dp), 12, true, palette.primary)
        }
        if (d.doc.title.isNotBlank()) {
            Text(
                d.doc.title,
                Modifier.padding(top = 9.dp).semantics { heading() },
                color = palette.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = size.sp,
                lineHeight = (size + 11).sp,
                letterSpacing = .25.sp,
            )
        }
        val minutes = ((d.count + 359) / 360).coerceAtLeast(1)
        InfinityMetaLine(
            segments = listOfNotNull(
                stringResource(Res.string.doc_flow_read_meta, d.count),
                if (d.heads.isEmpty()) null else stringResource(Res.string.doc_flow_read_sections, d.heads.size),
                stringResource(Res.string.doc_flow_read_time, minutes),
            ),
            modifier = Modifier.padding(top = 9.dp),
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = palette.onSurfaceVariant,
        )
    }
}

// 含行内样式、链接等语法的标题也交给正式解析器，避免把 Markdown 标记显示成正文。
private val richHeading = Regex("""[*_`\[\\~<$&]""")

@Composable
private fun DocumentPart(d: DocFlowState, part: DocFlowPart, wide: Boolean) {
    val size = if (wide) 17 else 16
    val palette = scheme
    val selected by remember(part, d) {
        derivedStateOf { d.point in part.start..(part.start + part.raw.length) }
    }
    val matched = d.searching && d.search.isNotEmpty() && part.raw.contains(d.search, true)
    val moment = remember(part) { Animatable(0f) }
    val duration = ms
    LaunchedEffect(selected, d.pulse) {
        if (d.pulse > 0 && selected && !d.lens.tracking && duration > 0) {
            moment.snapTo(.12f)
            moment.animateTo(0f, tween(780))
        } else {
            moment.snapTo(0f)
        }
    }
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.matchParentSize()) {
            val alpha = when {
                matched && selected -> .16f
                matched -> .065f
                else -> moment.value
            }
            if (alpha > 0f) drawRoundRect(palette.primary.copy(alpha), cornerRadius = CornerRadius(10.dp.toPx()))
        }
        Column(Modifier.fillMaxWidth()) {
            if (d.markdown && part.level > 0 && !richHeading.containsMatchIn(part.title)) {
                val font = if (part.level > 2) 17 else if (wide) 22 else 20
                Text(
                    part.title,
                    Modifier.padding(top = 15.dp).semantics { heading() },
                    color = palette.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = font.sp,
                    lineHeight = (font + 11).sp,
                    letterSpacing = .25.sp,
                )
                Spacer(Modifier.height(7.dp))
                Spacer(Modifier.width(35.dp).height(2.dp).background(palette.primary, CircleShape))
                Spacer(Modifier.height(11.dp))
            } else {
                if (d.markdown) {
                    MessageMarkdownText(markdown = part.raw, fontSize = size)
                } else {
                    Text(part.raw, color = palette.onSurface, fontSize = size.sp, lineHeight = (size + 11).sp)
                }
                Spacer(Modifier.height(15.dp))
            }
        }
    }
}

internal fun readerOffset(part: DocFlowPart?, pixels: Int, height: Int): Int {
    if (part == null) return 0
    val length = part.raw.length
    val local = (pixels.toDouble() * length / height.coerceAtLeast(1)).toInt()
    return part.start + local.coerceIn(0, (length - 1).coerceAtLeast(0))
}

private fun Modifier.readerTap(d: DocFlowState, state: LazyListState) = pointerInput(d, state) {
    var lastTap = -1000L
    var lastPosition = Offset.Zero
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
            if (event.changes.size != 1 || (pointer.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            if (pointer.pressed) continue
            if (pointer.isConsumed || pointer.uptimeMillis - down.uptimeMillis > 300L) break
            val position = down.position
            val item = state.layoutInfo.visibleItemsInfo.firstOrNull {
                position.y >= it.offset && position.y < it.offset + it.size
            } ?: break
            val part = d.chunks.getOrNull(item.index - 1) ?: break
            if (part.raw.startsWith("![") || d.searching || d.titleEdit) break
            if (pointer.uptimeMillis - lastTap in 35..320 &&
                (position - lastPosition).getDistance() < 25.dp.toPx()
            ) {
                if (!d.readOnly) {
                    d.jump(part.start)
                    if (d.mode == 0) d.switch(1)
                    d.editingFocus++
                }
                lastTap = -1000L
            } else {
                if (d.mode == 0 && (d.autoHide || d.compact)) d.compact = !d.compact
                lastTap = pointer.uptimeMillis
                lastPosition = position
            }
            break
        }
    }
}

@Composable
internal fun Reader(d: DocFlowState, split: Boolean) {
    val wide = d.form == 2 || (d.form == 1 && !split)
    val edge = if (wide) 34.dp else 20.dp
    val widthKey = d.form * 10000 + d.scale * 10 + (if (split) 1 else 0) + (if (d.hideRail) 2 else 0)
    fun restore() = d.preserve && d.restorePoint == d.point && d.restoreWidth == widthKey
    fun index() = when {
        restore() -> d.restoreIndex.coerceIn(0, d.chunks.size)
        d.point == 0 -> 0
        else -> 1 + d.anchorPart
    }
    val state = rememberLazyListState(
        initialFirstVisibleItemIndex = index(),
        initialFirstVisibleItemScrollOffset = if (restore()) d.restoreOffset else 0,
    )
    val threshold = with(LocalDensity.current) { 36.dp.toPx() }
    val bottom = with(LocalDensity.current) { 116.dp.roundToPx() }
    val mode = if (split) 2 else 0
    LaunchedEffect(d.request, widthKey, if (split) d.anchorPart else -1) {
        if (!state.isScrollInProgress && d.mode == mode) {
            val wanted = index()
            val inView = state.layoutInfo.visibleItemsInfo.any {
                it.index == wanted && it.offset >= 0 && it.offset + it.size < state.layoutInfo.viewportEndOffset - bottom
            }
            if (!split || !inView || restore()) {
                state.requestScrollToItem(wanted, if (restore()) d.restoreOffset else 0)
            }
        }
    }
    LaunchedEffect(state, widthKey, threshold) {
        var lastIndex = state.firstVisibleItemIndex
        var previous = state.firstVisibleItemScrollOffset
        var distance = 0
        snapshotFlow {
            Triple(state.isScrollInProgress, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
        }.collect { (active, i, offset) ->
            val delta = when {
                lastIndex == i -> offset - previous
                i > lastIndex -> threshold.toInt() + 1
                else -> -threshold.toInt() - 1
            }
            lastIndex = i
            previous = offset
            if (active && d.mode == mode && !d.lens.tracking && state.isScrollInProgress) {
                val part = d.chunks.getOrNull(i - 1)
                if (!split && !d.searching && d.autoHide && !d.outline && !d.more) {
                    distance = if ((delta > 0) != (distance > 0)) delta else distance + delta
                    if (!state.canScrollForward || !state.canScrollBackward || distance < -threshold * .55f) {
                        d.compact = false
                    } else if (distance > threshold) {
                        d.compact = true
                    }
                }
                val height = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 1
                val old = d.anchorPart
                d.locate(readerOffset(part, offset, height))
                if (!state.canScrollForward && state.canScrollBackward) d.position = 1f
                d.restoreIndex = i
                d.restoreOffset = offset
                d.restoreWidth = widthKey
                d.restorePoint = d.point
                d.preserve = true
                if (split && old != d.anchorPart) d.readerMoved++
            }
        }
    }
    Box(Modifier.fillMaxSize().testTag(UiTags.DOC_EDITOR_PREVIEW), contentAlignment = Alignment.TopCenter) {
        SelectionContainer {
            LazyColumn(
                Modifier.widthIn(max = 790.dp).fillMaxSize().readerTap(d, state),
                state = state,
                contentPadding = PaddingValues(start = edge, end = edge, bottom = 118.dp),
            ) {
                item(key = "doc_heading", contentType = "doc_heading") { DocumentHeading(d, wide) }
                items(
                    items = d.chunks,
                    key = { it.start },
                    contentType = { if (d.markdown && it.level > 0) "doc_heading_part" else "doc_body_part" },
                ) { DocumentPart(d, it, wide) }
                item(key = "doc_footer", contentType = "doc_footer") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                        InfinityButton(
                            stringResource(Res.string.doc_flow_read_top),
                            { d.jump(0) },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.VerticalAlignTop,
                        )
                    }
                }
            }
        }
    }
}
