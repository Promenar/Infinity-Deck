package com.promenar.infinity.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.LocalLabSandbox
import org.junit.jupiter.api.Test

class DesktopLabStripTest {
    @Test fun `未拖动时居中且鼠标拖动不触发图标`() = checkDrag(PointerType.Mouse)
    @Test fun `触控在长按后拖动且松开不打开面板`() = checkDrag(PointerType.Touch)

    private fun checkDrag(pointer: PointerType) {
        var clicks = 0
        var top = -1f
        val room = mutableFloatStateOf(600f)
        ImageComposeScene(width = 200, height = 900, density = Density(1f)) {
            CompositionLocalProvider(LocalLabSandbox provides true) {
                Box(Modifier.height((room.floatValue + 200).dp).fillMaxWidth()) {
                    Box(Modifier.align(Alignment.BottomEnd).inspectorStripDrag(room.floatValue)
                        .size(48.dp, 200.dp).onGloballyPositioned { top = it.positionInRoot().y }
                        .clickable { clicks++ })
                }
            }
        }.use { scene ->
            var clock = 0L
            fun frame() { clock += 20; scene.render(clock * 1_000_000L).close() }
            fun send(kind: PointerEventType, y: Int) {
                scene.sendPointerEvent(kind, Offset(180f, y.toFloat()), timeMillis = clock, type = pointer)
                frame()
            }
            frame()
            assertThat(top).isEqualTo(300f)
            send(PointerEventType.Press, 400)
            if (pointer == PointerType.Touch) {
                // 等真实指针超时任务触发长按，同时让 Compose 按帧处理事件。
                repeat(40) { Thread.sleep(20); frame() }
            }
            send(PointerEventType.Move, 340)
            send(PointerEventType.Move, 250)
            send(PointerEventType.Release, 250)
            assertThat(top).isWithin(1f).of(150f)
            assertThat(clicks).isEqualTo(0)
            room.floatValue = 400f
            frame()
            assertThat(top).isWithin(1f).of(100f)
            send(PointerEventType.Press, 190)
            send(PointerEventType.Release, 190)
            assertThat(clicks).isEqualTo(1)
        }
    }
}
