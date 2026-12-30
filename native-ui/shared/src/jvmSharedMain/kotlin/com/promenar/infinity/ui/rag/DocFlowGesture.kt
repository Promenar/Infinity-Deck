package com.promenar.infinity.ui.rag

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** 选区与正文始终共享同一套 UTF-16 坐标。 */
internal fun TextFieldValue.dragDocSelection(offset: Int): TextFieldValue {
    if (composition != null) return this
    var end = offset.coerceIn(0, text.length)
    if (end in 1 until text.length && text[end].isLowSurrogate() && text[end - 1].isHighSurrogate()) {
        end += if (end > selection.start) 1 else -1
    }
    return copy(selection = TextRange(selection.start, end))
}

internal fun docSelectionVelocity(y: Float, height: Float, edge: Float): Float {
    val zone = minOf(height / 3f, edge)
    if (zone <= 0f) return 0f
    return when {
        y < zone -> (y / zone - 1f).coerceAtLeast(-1f)
        y > height - zone -> ((y - height + zone) / zone).coerceAtMost(1f)
        else -> 0f
    }
}

internal class DocSourceViewport {
    var layout by mutableStateOf<TextLayoutResult?>(null)
    var selecting = false
}

/**
 * 原生输入框负责命中、选词、手柄和剪贴板。仅在指针持续停靠视口边缘时补充滚动，
 * 观察初始阶段而不消费指针，避免夺走普通触摸滚动或改变系统长按手势。
 */
internal fun Modifier.docSelectionScroll(
    d: DocFlowState,
    scroll: ScrollState,
    viewport: DocSourceViewport,
): Modifier = pointerInput(d, scroll, viewport) {
    coroutineScope {
        val edge = 32.dp.toPx()
        val speed = 720.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val mouse = down.type == PointerType.Mouse
            if (mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
            var position = down.position
            var velocity = 0f
            var carried: Job? = null
            var movedBeforeLongPress = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.singleOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    position = change.position
                    if ((position - down.position).getDistance() > viewConfiguration.touchSlop &&
                        change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                    ) movedBeforeLongPress = true
                    if (!mouse && movedBeforeLongPress) break
                    val longPressed = change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                    if (d.value.selection.collapsed || (!mouse && !longPressed)) continue
                    viewport.selecting = true
                    velocity = docSelectionVelocity(position.y, size.height.toFloat(), edge)
                    if (velocity == 0f) {
                        carried?.cancel()
                        carried = null
                    } else if (carried?.isActive != true) {
                        carried = launch {
                            var last = withFrameNanos { it }
                            while (velocity != 0f && d.value.composition == null) {
                                val now = withFrameNanos { it }
                                val delta = velocity * speed * (now - last).coerceIn(0L, 32_000_000L) / 1e9f
                                last = now
                                val layout = viewport.layout ?: break
                                if (layout.layoutInput.text.text != d.raw || scroll.scrollBy(delta) == 0f) break
                                val point = Offset(
                                    position.x.coerceIn(0f, size.width.toFloat()),
                                    scroll.value + position.y.coerceIn(0f, size.height.toFloat()),
                                )
                                val next = d.value.dragDocSelection(layout.getOffsetForPosition(point))
                                if (next.selection != d.value.selection) d.update(next)
                            }
                        }
                    }
                }
            } finally {
                carried?.cancel()
                viewport.selecting = false
            }
        }
    }
}
