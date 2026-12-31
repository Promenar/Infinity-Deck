package com.promenar.infinity.ui.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import org.junit.jupiter.api.Test

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class ChatTurnMeterPointerTest {
    private val jumps = mutableListOf<Int>()
    private var opened = 0
    private var time = 0L

    private fun meter(desktop: Boolean = true, check: ImageComposeScene.() -> Unit) {
        val lengths = List(1001) { 10 }
        ImageComposeScene(280, 638, Density(1f)) {
            CompositionLocalProvider(
                LocalPlatformCapabilities provides PlatformCapabilities(isDesktop = desktop),
                LocalDesktopReduceMotion provides true,
            ) {
                InfinityTheme(darkTheme = true) {
                    ChatTurnMeter(lengths, 70, emptySet(), { "turn-$it" }, { jumps.add(it) }, { opened++ })
                }
            }
        }.use {
            it.frames()
            it.check()
        }
    }

    private fun ImageComposeScene.frames() {
        repeat(4) {
            time += 16L
            render(time * 1_000_000L).close()
        }
    }

    private fun ImageComposeScene.send(
        kind: PointerEventType, y: Int, shift: Boolean = false, x: Int = 8, touch: Boolean = false,
    ) {
        sendPointerEvent(
            kind, Offset(x.toFloat(), y.toFloat()), timeMillis = time,
            type = if (touch) PointerType.Touch else PointerType.Mouse,
            keyboardModifiers = PointerKeyboardModifiers(isShiftPressed = shift),
        )
        frames()
    }

    private fun ImageComposeScene.nodes(): List<SemanticsNode> = buildList {
        fun visit(node: SemanticsNode) {
            add(node)
            node.children.forEach(::visit)
        }
        semanticsOwners.forEach { visit(it.rootSemanticsNode) }
    }

    private fun ImageComposeScene.preview(): String? = nodes().flatMap {
        it.config.getOrNull(SemanticsProperties.Text).orEmpty()
    }.firstOrNull { it.text.startsWith("turn-") }?.text

    private fun ImageComposeScene.reading() =
        nodes().firstNotNullOf { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) }.current

    @Test fun 悬浮移动预览并保留阅读指针且移出关闭() = meter {
        send(PointerEventType.Move, 139)
        assertThat(preview()).isEqualTo("turn-200")
        send(PointerEventType.Move, 439)
        assertThat(preview()).isEqualTo("turn-700")
        assertThat(reading()).isEqualTo(70f)
        send(PointerEventType.Move, 439, x = 60)
        assertThat(preview()).isNull()
        assertThat(jumps).isEmpty()
    }

    @Test fun 鼠标停顿后仍按绝对位置预览且释放只跳一次() = meter {
        send(PointerEventType.Press, 139)
        Thread.sleep(460)
        send(PointerEventType.Move, 439)
        assertThat(preview()).isEqualTo("turn-700")
        assertThat(reading()).isEqualTo(70f)
        assertThat(jumps).isEmpty()
        send(PointerEventType.Release, 439)
        assertThat(jumps).containsExactly(700)
    }

    @Test fun 按住Shift只按固定步长微调并能反向() = meter {
        send(PointerEventType.Press, 139, shift = true)
        send(PointerEventType.Move, 289, shift = true)
        assertThat(preview()).isEqualTo("turn-210")
        send(PointerEventType.Move, 109, shift = true)
        assertThat(preview()).isEqualTo("turn-198")
        send(PointerEventType.Release, 109, shift = true)
        assertThat(jumps).containsExactly(198)
    }

    @Test fun 中途按住Shift从当前预览接续且松开恢复绝对位置() = meter {
        send(PointerEventType.Press, 139)
        send(PointerEventType.Move, 289)
        send(PointerEventType.Move, 304, shift = true)
        assertThat(preview()).isEqualTo("turn-451")
        send(PointerEventType.Move, 439)
        assertThat(preview()).isEqualTo("turn-700")
        send(PointerEventType.Release, 439)
        assertThat(jumps).containsExactly(700)
    }

    @Test fun 横向拖出取消后单击仍然直达() = meter {
        send(PointerEventType.Press, 139)
        send(PointerEventType.Move, 289, x = 180)
        send(PointerEventType.Release, 289, x = 180)
        assertThat(preview()).isNull()
        assertThat(jumps).isEmpty()
        send(PointerEventType.Press, 19)
        send(PointerEventType.Release, 19)
        assertThat(jumps).containsExactly(0)
    }

    @Test fun 手机轻点打开目录且长按保留原有加速() = meter(desktop = false) {
        send(PointerEventType.Press, 139, touch = true)
        send(PointerEventType.Release, 139, touch = true)
        assertThat(opened).isEqualTo(1)
        send(PointerEventType.Press, 139, touch = true)
        Thread.sleep(460)
        send(PointerEventType.Move, 289, touch = true)
        send(PointerEventType.Release, 289, touch = true)
        assertThat(jumps).containsExactly(214)
    }
}
