package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.motion.APPROVAL_MOTION_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.MOTION_PREVIEW_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.common.motion.motionThrottleDelayMs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Test

class ComposerIslandGlowTest {
    @Test
    fun `浅色主题的光效颜色提亮提纯但不改色相`() {
        // 浅色主题的 primary 偏深偏灰，直接用在白底上发闷。
        val muted = Color(0xFF4A5C8A)
        val vivid = vividAccent(muted)

        // 颜色按 8 位通道存储，留出量化误差。
        assertThat(saturation(vivid)).isAtLeast(0.74f)
        assertThat(value(vivid)).isAtLeast(0.94f)
        assertThat(hue(vivid)).isWithin(1f).of(hue(muted))
        assertThat(vivid.alpha).isEqualTo(muted.alpha)
    }

    @Test
    fun `已经鲜艳的颜色保持原样`() {
        val vivid = Color(1f, 0.1f, 0.4f)
        val result = vividAccent(vivid)

        assertThat(result.red).isWithin(1e-3f).of(vivid.red)
        assertThat(result.green).isWithin(1e-3f).of(vivid.green)
        assertThat(result.blue).isWithin(1e-3f).of(vivid.blue)
    }

    @Test
    fun `灰色不会被染上色相`() {
        val result = vividAccent(Color(0.4f, 0.4f, 0.4f))

        assertThat(result.red).isEqualTo(result.green)
        assertThat(result.green).isEqualTo(result.blue)
    }

    @Test
    fun `扫描渐变的旋转让光带头部对齐十二点钟起算的角度`() {
        // SweepGradient 的 0° 在三点钟，光带角度以十二点钟为 0°。
        assertThat(sweepRotationForHead(90f)).isEqualTo(0f)
        assertThat(sweepRotationForHead(0f)).isEqualTo(-90f)
    }

    @Test
    fun `光带按周期匀速绕行并在一圈后回到起点`() {
        assertThat(advanceGlowAngle(0f, ComposerGlowPeriodSeconds / 4f)).isWithin(1e-3f).of(90f)
        assertThat(advanceGlowAngle(350f, ComposerGlowPeriodSeconds / 36f)).isWithin(1e-3f).of(0f)
        assertThat(advanceGlowAngle(30f, ComposerGlowPeriodSeconds * 3f)).isWithin(1e-2f).of(30f)
        assertThat(advanceGlowAngle(10f, 0f)).isEqualTo(10f)
    }

    @Test
    fun `极光光带首字前慢转，流式时随速率加快，工具执行与审批时停下`() {
        fun speedIn(phase: GenerationMotionPhase, act: Float): Float {
            val motion = GenerationMotion(GenerationMotion.Source.LIVE)
            motion.update(phase, retry = null, outputTokens = 0, animate = false)
            // 流式阶段要有正文到达才按流式显示。
            motion.update(phase, retry = null, outputTokens = 1, animate = false)
            return auroraHeadSpeed(motion, act)
        }
        assertThat(speedIn(GenerationMotionPhase.WAIT, 1f)).isWithin(1e-3f).of(60f)
        assertThat(speedIn(GenerationMotionPhase.STREAM, 0f)).isWithin(1e-2f).of(360f / ComposerGlowPeriodSeconds / 2)
        assertThat(speedIn(GenerationMotionPhase.STREAM, 1f)).isGreaterThan(speedIn(GenerationMotionPhase.STREAM, 0.3f))
        assertThat(speedIn(GenerationMotionPhase.TOOL, 1f)).isEqualTo(0f)
        assertThat(speedIn(GenerationMotionPhase.APPROVAL, 1f)).isEqualTo(0f)
    }

    @Test
    fun `浮岛光效在审批稳态与预览模式走 30fps 真实节流，流式与工具保持不降频`() {
        val motion = GenerationMotion(GenerationMotion.Source.LIVE)
        motion.update(GenerationMotionPhase.STREAM, retry = null, outputTokens = 8, animate = false)
        assertThat(composerGlowThrottleDelayMs(motion)).isEqualTo(0L)
        assertThat(composerGlowThrottleDelayMs(motion, MOTION_PREVIEW_FRAME_INTERVAL_NANOS))
            .isEqualTo(motionThrottleDelayMs(MOTION_PREVIEW_FRAME_INTERVAL_NANOS))

        motion.update(GenerationMotionPhase.APPROVAL, retry = null, outputTokens = 8, animate = false)
        assertThat(composerGlowThrottleDelayMs(motion))
            .isEqualTo(motionThrottleDelayMs(APPROVAL_MOTION_FRAME_INTERVAL_NANOS))
    }

    @Test
    fun `错误红光淡出中途被打断并解除错误态时会平滑归零不滞留`() = runTest {
        var nowNanos = 0L
        val clock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                nowNanos += 16_000_000L
                return onFrame(nowNanos)
            }
        }
        withContext(clock) {
            val errorLevel = Animatable(0f)
            // 模拟错误触发拉满到 1.0，并在 2.2s 淡出进行中（残留约 0.85）被新一轮生成或打字取消。
            errorLevel.snapTo(0.85f)
            runComposerErrorGlowEffect(errorLevel, activeError = false, animate = true)
            assertThat(errorLevel.value).isEqualTo(0f)

            // 模拟动画中途切换为减少动态效果：立即归零。
            errorLevel.snapTo(0.6f)
            runComposerErrorGlowEffect(errorLevel, activeError = true, animate = false)
            assertThat(errorLevel.value).isEqualTo(0f)

            // 模拟正常进入错误态并走完 2.2s 自然淡出，最终归零。
            val job = launch { runComposerErrorGlowEffect(errorLevel, activeError = true, animate = true) }
            job.join()
            assertThat(errorLevel.value).isEqualTo(0f)
        }
    }

    private fun value(color: Color) = max(color.red, max(color.green, color.blue))

    private fun saturation(color: Color): Float {
        val maxC = value(color)
        return if (maxC == 0f) 0f else (maxC - min(color.red, min(color.green, color.blue))) / maxC
    }

    private fun hue(color: Color): Float {
        val hsv = FloatArray(3)
        java.awt.Color.RGBtoHSB(
            (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt(), hsv,
        )
        return hsv[0] * 360f
    }
}
