package com.promenar.infinity.ui.screensaver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.promenar.infinity.ui.chat.WordmarkStardust
import com.promenar.infinity.ui.chat.easeInOutCubic
import com.promenar.infinity.ui.chat.flushLedBeads
import com.promenar.infinity.ui.chat.horizontalOrder
import com.promenar.infinity.ui.chat.pairByHorizontalOrder
import com.promenar.infinity.ui.chat.rasterizeWordmark
import com.promenar.infinity.ui.chat.sampleWordmarkStardust
import com.promenar.infinity.ui.common.motion.LedBatch
import com.promenar.infinity.ui.common.motion.Tau
import com.promenar.infinity.ui.common.motion.beadLevel
import com.promenar.infinity.ui.common.motion.clamp01
import com.promenar.infinity.ui.common.motion.motionHash
import com.promenar.infinity.ui.common.motion.rememberMotionClock
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ClockMorphSeconds = 1.35f
private const val ClockMorphStagger = 0.45f

private class StardustClockLayout(
    val text: String,
    val widthPx: Float,
    val count: Int,
    val xPx: FloatArray,
    val yPx: FloatArray,
    val sinWordBand: FloatArray,
    val cosWordBand: FloatArray,
    val rank: FloatArray,
    val dw: FloatArray,
    val sinAngle: FloatArray,
    val cosAngle: FloatArray,
    val amber: BooleanArray,
)

private class StardustClockScene {
    val beads = LedBatch(levels = 8, glowFrom = 4)
    var current: StardustClockLayout? = null
    var previous: StardustClockLayout? = null
    var pairToPrevious: IntArray? = null
    var morphElapsed: Float = ClockMorphSeconds
    var lastTime: Float = Float.NaN

    fun advance(time: Float): Float {
        val delta = if (lastTime.isNaN()) 0f else (time - lastTime).coerceIn(0f, 0.1f)
        lastTime = time
        return delta
    }

    fun transitionTo(next: StardustClockLayout, animate: Boolean) {
        val old = current
        if (old != null && old.text != next.text && old.count == next.count && animate) {
            previous = old
            pairToPrevious = pairByHorizontalOrder(next.xPx, old.xPx)
            morphElapsed = 0f
        } else {
            previous = null
            pairToPrevious = null
            morphElapsed = ClockMorphSeconds
        }
        current = next
    }
}

private fun buildClockLayout(
    text: String,
    widthPx: Float,
    heightPx: Float,
    density: Float,
    maxTextSizeDp: Float,
    beadCount: Int,
): StardustClockLayout {
    val mask = rasterizeWordmark(
        wordmark = text,
        widthPx = widthPx,
        heightPx = heightPx,
        centerY = heightPx * 0.5f,
        density = density,
        maxTextSizeDp = maxTextSizeDp,
    )
    val dust: WordmarkStardust = sampleWordmarkStardust(mask, beadCount, seed = 23)
    val count = dust.x.size
    val xPx = FloatArray(count) { dust.x[it] * density }
    val yPx = FloatArray(count) { dust.y[it] * density }
    val order = horizontalOrder(xPx)
    val last = (count - 1).coerceAtLeast(1)
    val rank = FloatArray(count) { order[it].toFloat() / last }
    val dw = FloatArray(count) { motionHash(it.toFloat(), 5.3f) }
    val sinAngle = FloatArray(count)
    val cosAngle = FloatArray(count)
    val sinWordBand = FloatArray(count)
    val cosWordBand = FloatArray(count)
    val amber = BooleanArray(count) { motionHash(it.toFloat(), 4.4f) < 0.05f }
    for (i in 0 until count) {
        val a = motionHash(i.toFloat(), 7.1f) * Tau
        sinAngle[i] = sin(a)
        cosAngle[i] = cos(a)
        val bandPhase = dust.x[i] * 0.042f
        sinWordBand[i] = sin(bandPhase)
        cosWordBand[i] = cos(bandPhase)
    }
    return StardustClockLayout(
        text = text,
        widthPx = widthPx,
        count = count,
        xPx = xPx,
        yPx = yPx,
        sinWordBand = sinWordBand,
        cosWordBand = cosWordBand,
        rank = rank,
        dw = dw,
        sinAngle = sinAngle,
        cosAngle = cosAngle,
        amber = amber,
    )
}

private fun pow6(x: Float): Float {
    val x2 = x * x
    val x3 = x2 * x
    return x3 * x3
}

/**
 * 与品牌字标 [com.promenar.infinity.ui.chat.LedMorphWordmark] 100% 同源的星尘点阵时钟：
 * - 数字与冒号以蓝噪声微粒星尘构成，彻底消除大面积实心常亮像素以保护 OLED 面板；
 * - 每次分钟跳变时，所有星尘微粒按横向错峰起飞，经轻柔旋涡轨迹重组为新时间；
 * - 光带缓慢扫过并保持清晰底亮，细笔画 1 与冒号 : 在暗屏远视下仍一眼可辨。
 */
@Composable
internal fun StardustLedClock(
    timeText: String,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    minFrameIntervalNanos: Long = 33_333_333L,
    staticPhase: Float = 2.1f,
) {
    val density = LocalDensity.current.density
    val inspection = LocalInspectionMode.current
    val animate = rememberAnimationsEnabled() && !inspection
    val palette = rememberMotionPalette()
    val clock = rememberMotionClock(running = animate, minFrameIntervalNanos = minFrameIntervalNanos)
    val scene = remember { StardustClockScene() }
    val maxTextSizeDp = if (wide) 60f else 54f
    val beadCount = if (wide) 860 else 760

    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        var layoutState by remember { mutableStateOf<StardustClockLayout?>(null) }

        if (inspection && (layoutState == null || layoutState?.text != timeText || layoutState?.widthPx != widthPx)) {
            val built = buildClockLayout(timeText, widthPx, heightPx, density, maxTextSizeDp, beadCount)
            layoutState = built
            scene.transitionTo(built, animate = false)
        }

        LaunchedEffect(timeText, widthPx, heightPx, density, maxTextSizeDp, beadCount, animate) {
            if (inspection) return@LaunchedEffect
            val built = withContext(Dispatchers.Default) {
                buildClockLayout(timeText, widthPx, heightPx, density, maxTextSizeDp, beadCount)
            }
            layoutState = built
            scene.transitionTo(built, animate = animate)
        }

        Canvas(Modifier.fillMaxSize().graphicsLayer().clearAndSetSemantics {}) {
            val target = scene.current ?: layoutState ?: return@Canvas
            val k = this.density
            val t = if (animate) clock.time else staticPhase
            val delta = if (animate) scene.advance(t) else 0f
            if (animate && scene.morphElapsed < ClockMorphSeconds) {
                scene.morphElapsed = (scene.morphElapsed + delta).coerceAtMost(ClockMorphSeconds)
                if (scene.morphElapsed >= ClockMorphSeconds) {
                    scene.previous = null
                    scene.pairToPrevious = null
                }
            }
            val prev = scene.previous
            val pairs = scene.pairToPrevious
            val morphing = prev != null && pairs != null && scene.morphElapsed < ClockMorphSeconds
            val overallProgress = if (morphing) (scene.morphElapsed / ClockMorphSeconds).coerceIn(0f, 1f) else 1f
            val bandPhase = if (animate) t * 1.15f else staticPhase
            val cosBand = cos(bandPhase)
            val sinBand = sin(bandPhase)
            val swirlPhase = t * 0.9f
            val cosSwirl = cos(swirlPhase)
            val sinSwirl = sin(swirlPhase)
            val flashSlot = floor(t * 16f)

            scene.beads.reset()
            for (i in 0 until target.count) {
                var x = target.xPx[i]
                var y = target.yPx[i]
                var fly = 0f
                if (morphing && prev != null && pairs != null) {
                    val delay = ClockMorphStagger * target.rank[i]
                    val e = easeInOutCubic(clamp01(overallProgress * (1f + ClockMorphStagger) - delay))
                    if (e < 1f) {
                        val pi = pairs[i]
                        val sx = prev.xPx[pi]
                        val sy = prev.yPx[pi]
                        fly = if (e > 0f) sin(PI.toFloat() * e) else 0f
                        val swirl = fly * 11f * k
                        val cosA = target.cosAngle[i] * cosSwirl - target.sinAngle[i] * sinSwirl
                        val sinA = target.sinAngle[i] * cosSwirl + target.cosAngle[i] * sinSwirl
                        x = sx + (x - sx) * e + cosA * swirl
                        y = sy + (y - sy) * e + sinA * swirl
                    }
                }
                val dw = target.dw[i]
                val bandWave = target.sinWordBand[i] * cosBand - target.cosWordBand[i] * sinBand
                val band = pow6(0.5f + 0.5f * bandWave) * 0.62f
                var level = beadLevel(i, t, band, 0.42f) * (0.78f + 0.22f * dw)
                if (fly > 0.05f && motionHash(i.toFloat(), flashSlot) > 0.80f) {
                    level = maxOf(level, 0.68f * fly)
                }
                val bead = (0.78f + 0.72f * dw) * k
                val isAmber = level > 0.62f && target.amber[i]
                scene.beads.dot(if (isAmber) 1 else 0, level, x, y, bead, bead * 1.7f)
            }
            scene.beads.useGpuBatch = !inspection
            flushLedBeads(scene.beads, palette)
        }
    }
}
