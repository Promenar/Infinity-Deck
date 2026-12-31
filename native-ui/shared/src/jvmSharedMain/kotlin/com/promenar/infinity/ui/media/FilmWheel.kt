package com.promenar.infinity.ui.media

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import com.promenar.infinity.ui.common.horizontalWheelScrollDeltaPx

// 复用正式版滚轮换算。只接管命中且确实发生横移的鼠标事件，触摸仍由 LazyRow 处理。
internal fun Modifier.railWheel(enabled: Boolean, state: LazyListState): Modifier {
    if (!enabled) return this
    return pointerInput(state) {
        val step = 64f * density
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll || event.changes.any { it.isConsumed }) continue
                val delta = event.changes.fold(Offset.Zero) { sum, change -> sum + change.scrollDelta }
                val amount = horizontalWheelScrollDeltaPx(delta, step)
                if (amount != 0f && state.dispatchRawDelta(amount) != 0f) event.changes.forEach { it.consume() }
            }
        }
    }
}
