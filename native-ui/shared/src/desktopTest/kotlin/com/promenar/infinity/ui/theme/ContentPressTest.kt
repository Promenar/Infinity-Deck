package com.promenar.infinity.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilities
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat
import org.junit.jupiter.api.Test

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class ContentPressTest {
    @Test fun `鼠标悬停与移出只影响前景`() = checkContent(PointerType.Mouse)
    @Test fun `触摸空白热区仍能点击且不铺灰底`() = checkContent(PointerType.Touch)

    @Test fun `同帧按下抬起仍有短促反馈并自动恢复`() = checkContent(PointerType.Touch, quick = true)

    private fun checkContent(pointer: PointerType, quick: Boolean = false) {
        var clicks = 0
        val desktop = pointer == PointerType.Mouse
        ImageComposeScene(180, 60, Density(1f)) {
            CompositionLocalProvider(
                LocalPlatformCapabilities provides PlatformCapabilities(isDesktop = desktop),
                LocalDesktopReduceMotion provides !quick,
            ) {
                InfinityTheme(darkTheme = true) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        Box(Modifier.fillMaxSize().background(Color.Black).clickable { clicks++ }) {
                            Box(Modifier.align(Alignment.CenterStart).size(20.dp).background(Color.White))
                        }
                    }
                }
            }
        }.use { scene ->
            var time = 0L
            fun sample(frames: Int = 16): Pair<Int, Int> {
                repeat(frames) { time += 32; scene.render(time * 1_000_000L).close() }
                return scene.render(time * 1_000_000L).use { image ->
                    image.encodeToData(EncodedImageFormat.PNG)!!.use { data ->
                        val frame = ImageIO.read(ByteArrayInputStream(data.bytes))
                        (frame.getRGB(10, 30) and 255) to (frame.getRGB(90, 30) and 255)
                    }
                }
            }
            fun send(kind: PointerEventType) =
                scene.sendPointerEvent(kind, Offset(90f, 30f), timeMillis = time, type = pointer)
            val idle = sample()
            if (desktop) {
                send(PointerEventType.Move)
                val hover = sample()
                assertThat(hover.second).isEqualTo(idle.second)
                assertThat(hover.first).isLessThan(idle.first)
            }
            send(PointerEventType.Press)
            if (quick) send(PointerEventType.Release)
            val down = sample(if (quick) 1 else 16)
            assertThat(down.second).isEqualTo(idle.second)
            assertThat(down.first).isLessThan(idle.first)
            if (!quick) send(PointerEventType.Release)
            if (desktop) send(PointerEventType.Exit)
            assertThat(sample()).isEqualTo(idle)
            assertThat(clicks).isEqualTo(1)
        }
    }
}
