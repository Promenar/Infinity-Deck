package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DesktopWorkbenchResizeTest {
    @Test fun `目录向右拖动增加宽度且不超过上限`() = checkDrag(true, 252, 60, 312, 150, 344)
    @Test fun `检视器向右拖动减少宽度且不小于下限`() = checkDrag(false, 376, 30, 346, 140, 320)

    private fun checkDrag(start: Boolean, initial: Int, dx: Int, interim: Int, dx2: Int, final: Int) {
        val width = mutableStateOf(initial.dp)
        val origin = if (start) initial else 1440 - initial
        var ended = 0.dp
        ImageComposeScene(width = 2880, height = 720, density = Density(2f)) {
            Box(Modifier.fillMaxSize()) {
                InfinityInspectorResizeHandle(
                    currentWidth = width.value,
                    windowWidth = 1440.dp,
                    onDragStart = {},
                    onWidthChange = { width.value = it },
                    onDragEnd = { ended = it },
                    onReset = { width.value = initial.dp },
                    modifier = Modifier.offset(x = (if (start) width.value else 1440.dp - width.value) - 5.dp),
                    startPane = start,
                )
            }
        }.use { scene ->
            var time = 0L
            fun event(type: PointerEventType, delta: Int) {
                time += 16
                scene.sendPointerEvent(type, Offset(2f * (origin + delta), 360f), timeMillis = time, type = PointerType.Mouse)
                scene.render(time * 1_000_000).close()
            }
            scene.render(0L).close()
            event(PointerEventType.Press, 0)
            event(PointerEventType.Move, dx)
            assertThat(width.value).isEqualTo(interim.dp)
            event(PointerEventType.Move, dx2)
            event(PointerEventType.Release, dx2)
            assertThat(ended).isEqualTo(final.dp)
            val adjusted = if (start) final - initial else initial - final
            time += 500
            event(PointerEventType.Press, adjusted)
            event(PointerEventType.Release, adjusted)
            // 两次点击间隔落在 Compose 的双击时限内。
            time += 90
            event(PointerEventType.Press, adjusted)
            event(PointerEventType.Release, adjusted)
            assertThat(width.value).isEqualTo(initial.dp)
        }
    }
}
