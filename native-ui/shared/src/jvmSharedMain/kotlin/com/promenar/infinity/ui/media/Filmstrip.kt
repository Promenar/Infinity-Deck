package com.promenar.infinity.ui.media

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities

internal fun filmStart(count: Int) = if (count <= 1) 0 else Int.MAX_VALUE / 2 / count * count

internal fun nearestFilmCell(first: Int, page: Int, count: Int): Int {
    val forward = (page.toLong() - first % count + count) % count
    val next = first + forward
    val previous = next - count
    return if (next >= Int.MAX_VALUE || previous >= 0 && forward > count / 2) previous.toInt() else next.toInt()
}

internal fun filmWidthFactor(value: Float) =
    if (value.isFinite() && value > 0f) value.coerceIn(.76f, 1.65f) else 1.5f

/** 只持有当前画带的可见坐标。查看器和列表之间传递真实序号，不复制媒体数据。 */
class FilmstripState internal constructor(private val count: Int) {
    internal var list: LazyListState? = null
    internal val cells = mutableMapOf<Int, LayoutCoordinates>()

    internal fun origin(index: Int): Rect? = cells.asSequence()
        .filter { (slot, coordinates) -> coordinates.isAttached && slot % count == index }
        .map { it.value.boundsInWindow() }
        .filterNot { it.isEmpty }
        .maxByOrNull { it.width * it.height }

    internal suspend fun reveal(index: Int) {
        val row = list ?: return
        if (index !in 0 until count) return
        val layout = row.layoutInfo
        if (layout.totalItemsCount <= count) return
        val visible = layout.visibleItemsInfo
        if (visible.any { it.index % count == index && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset }) return
        val first = row.firstVisibleItemIndex
        val target = nearestFilmCell(first, index, count)
        val width = visible.firstOrNull { it.index % count == index }?.size ?: visible.firstOrNull()?.size ?: return
        row.scrollToItem(target, -((layout.viewportEndOffset - width) / 2).coerceAtLeast(0))
    }
}

@Composable
internal fun rememberFilmstripState(count: Int) = remember(count) { FilmstripState(count) }

@Composable
internal fun Filmstrip(
    count: Int,
    modifier: Modifier = Modifier,
    state: FilmstripState = rememberFilmstripState(count),
    aspectRatio: (Int) -> Float = { 1.5f },
    content: @Composable (index: Int, cell: Modifier) -> Unit,
) {
    if (count <= 0) return
    val desktop = LocalPlatformCapabilities.current.isDesktop
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val height = (maxWidth * .345f).coerceIn(102.dp, if (maxWidth < 440.dp) 130.dp else 148.dp)
        val gap = 5.dp
        // 确认超宽即停止测量，无需遍历或解码整个图组。
        var total = 0.dp
        for (i in 0 until count) {
            if (i > 0) total += gap
            total += height * filmWidthFactor(aspectRatio(i))
            if (total > maxWidth) break
        }
        val loop = count > 1 && total > maxWidth
        // 复用同一 LazyListState，避免比例解析后 loop 切换导致整条画带销毁重建。
        val row = remember(state) { LazyListState(if (loop) filmStart(count) else 0) }
        var previousLoop by remember(state) { mutableStateOf(loop) }
        LaunchedEffect(state, loop, count) {
            if (loop != previousLoop) {
                val itemIndex = row.firstVisibleItemIndex % count
                val itemOffset = row.firstVisibleItemScrollOffset
                previousLoop = loop
                val target = if (loop) filmStart(count) + itemIndex else itemIndex.coerceIn(0, count - 1)
                row.scrollToItem(target, itemOffset)
            }
        }
        DisposableEffect(state, row) {
            state.list = row
            onDispose { if (state.list === row) state.list = null }
        }
        LazyRow(
            Modifier.fillMaxWidth().height(height).railWheel(loop && desktop, row),
            state = row, horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(
                count = if (loop) Int.MAX_VALUE else count,
                key = { slot -> slot },
                contentType = { "filmstrip_cell" },
            ) { slot ->
                val i = slot % count
                val width = (height * filmWidthFactor(aspectRatio(i))).coerceAtMost(maxWidth)
                DisposableEffect(state, slot) { onDispose { state.cells.remove(slot) } }
                content(i, Modifier.width(width).fillMaxHeight().onGloballyPositioned { state.cells[slot] = it })
            }
        }
    }
}
