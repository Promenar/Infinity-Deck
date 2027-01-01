package com.promenar.infinity.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.promenar.infinity.ui.theme.InfinityTheme
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class RecordingVoiceprintRenderTest {
    @Test
    fun `回放首尾完整保留圆头并与指针同轴`() {
        val progress = mutableFloatStateOf(0f)
        ImageComposeScene(300, 96, density = Density(2f)) {
            InfinityTheme(darkTheme = true) {
                RecordingVoiceprint(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                    spans = listOf(RecordingWaveformSpeakerSpan(0f, 1f, 2)),
                    levels = List(512) { .65f },
                    fraction = progress.floatValue,
                    scrubbing = true,
                )
            }
        }.use { scene ->
            for (edge in 0..1) {
                progress.floatValue = edge.toFloat()
                val bytes = scene.render(edge * 200_000_000L).use { frame ->
                    checkNotNull(frame.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
                }
                val image = ImageIO.read(ByteArrayInputStream(bytes))
                fun lit(y: Int) = (0 until 300).filter { x -> (image.getRGB(x, y) shr 8 and 255) > 150 }
                val cap = lit(8)
                val stem = lit(16)
                assertTrue(cap.size in 12..15 && stem.size in 2..4)
                assertTrue(kotlin.math.abs(cap.average() - stem.average()) < 1.0)
                assertTrue(if (edge == 0) cap.last() < 16 else cap.first() >= 284)
            }
        }
    }

    @Test
    fun `拖动时预览渐入并在松手提交后渐隐`() {
        val item = RecordingSession(
            id = "preview", title = "录音", createdAt = 0, audioBytes = 640_000,
            phase = RecordingPhase.Finished, segments = listOf(RecordingSegment(0, 20_000, "听写片段")),
        )
        val samples = MutableStateFlow(RecordingWaveformSamples())
        var commits = 0
        ImageComposeScene(1120, 720, density = Density(1f)) {
            InfinityTheme(darkTheme = true) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    RecordingPageContent(
                        state = RecordingScreenState(sessions = listOf(item), ready = true), current = item,
                        organized = false, route = RecordingRoute.Local, waveform = samples,
                        onSeekFinished = { commits++ },
                    )
                }
            }
        }.use { scene ->
            // 只测浮层内部一条横带，避开波形、窗口阴影及文字本身的像素差异。
            fun band(ms: Long): Double {
                val bytes = scene.render(ms * 1_000_000L).use { image ->
                    checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
                }
                val image = ImageIO.read(ByteArrayInputStream(bytes))
                return image.getRGB(450, 150, 180, 32, null, 0, 180).map { it and 255 }.average()
            }
            band(0)
            val start = band(300)
            fun transition(type: PointerEventType, time: Long): List<Double> {
                scene.sendPointerEvent(type, Offset(540f, 96f), timeMillis = time)
                return (0..10).map { band(time + it * 30L) }
            }
            val enter = transition(PointerEventType.Press, 400)
            val exit = transition(PointerEventType.Release, 800)
            val end = enter.last()
            val lo = minOf(start, end)
            val hi = maxOf(start, end)
            assertTrue(commits == 1 && (hi - lo) > 5.0) {
                "commits=$commits start=$start end=$end enter=$enter exit=$exit"
            }
            assertTrue(enter.any { it in (lo + 1.5)..(hi - 1.5) })
            assertTrue(exit.any { it in (lo + 1.5)..(hi - 1.5) })
            assertTrue(kotlin.math.abs(exit.last() - start) < 2.0)
        }
    }

    @Test
    fun `深浅主题回放的发言人分色和播放头均可辨`() {
        for (dark in listOf(true, false)) {
            val progress = mutableFloatStateOf(.2f)
            val spans = listOf(
                RecordingWaveformSpeakerSpan(0f, .4f, 0),
                RecordingWaveformSpeakerSpan(.5f, 1f, 1),
            )
            ImageComposeScene(720, 96, density = Density(2f)) {
                InfinityTheme(darkTheme = dark) {
                    RecordingVoiceprint(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                        spans,
                        levels = List(96) { if (it in 39..46) 0f else .25f + it % 7 * .1f },
                        fraction = progress.floatValue,
                        playing = true,
                    )
                }
            }.use { scene ->
                fun pixels(t: Long): IntArray {
                    val bytes = scene.render(t).use { image ->
                        checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
                    }
                    return ImageIO.read(ByteArrayInputStream(bytes)).getRGB(0, 0, 720, 96, null, 0, 720)
                }
                pixels(0L)
                val a = pixels(20_000_000)
                val b = pixels(400_000_000)
                assertTrue(a.indices.count { a[it] != b[it] } > 80)
                assertTrue(a.toSet().size > 48)
                assertTrue((20..250).count { x -> (a[93 * 720 + x] and 255) > ((a[93 * 720 + x] shr 16) and 255) } > 200)
                assertTrue((410..670).count { x -> (a[93 * 720 + x] and 255) < ((a[93 * 720 + x] shr 16) and 255) } > 200)
                progress.floatValue = .7f
                val next = pixels(500_000_000)
                assertTrue((4..76).count { y -> next[y * 720 + 504] != b[y * 720 + 504] } > 60)
            }
        }
    }
}
