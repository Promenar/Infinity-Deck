package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.brand_wordmark
import com.promenar.infinity.ui.common.motion.LedBatch
import com.promenar.infinity.ui.common.motion.MobiusProjector
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.beadLevel
import com.promenar.infinity.ui.common.motion.motionHash
import com.promenar.infinity.ui.common.motion.pow14
import com.promenar.infinity.ui.common.motion.rememberMotionClock
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import org.jetbrains.compose.resources.stringResource

/** 灯珠变形在两帧之间保留的状态。 */
private class LedMorphScene(particleScale: Float) {
    val filaments = LedMorphFilaments(mobiusLedColumns(particleScale))
    val gesture = EmptyChatGesture()
    val projector = MobiusProjector()
    val point = FloatArray(3)
    val beads = LedBatch(levels = 8, glowFrom = 4)
    val layerPaint = Paint()
    var lastTime = Float.NaN
    /** 数据光带的时钟。 */
    var bandClock = 0f
    /** 时间轴时钟（秒），见 [LedMorphTimeline]。 */
    var clock = 0f
    var layout: LedMorphBeads? = null

    fun advance(time: Float): Float {
        val delta = if (lastTime.isNaN()) 0f else (time - lastTime).coerceIn(0f, 0.1f)
        lastTime = time
        return delta
    }
}

/** 字标与莫比乌斯环稳态慢扫光目标帧间隔（~30fps，规避 120Hz 全窗空转提交）。 */
internal const val LED_MORPH_STEADY_FRAME_INTERVAL_NANOS = 33_333_333L

/** 粒子飞行变形、聚回及手势拖拽交互阶段目标帧间隔（~60fps，保持变形丝滑无损）。 */
internal const val LED_MORPH_TRANSITION_FRAME_INTERVAL_NANOS = 16_666_667L

/** 按灯珠变形时间轴阶段解析目标帧间隔：WORD/RING 30fps，MORPH/GATHER 或交互拖拽 60fps，并尊重调用方下限。 */
internal fun ledMorphFrameIntervalNanos(
    clockSeconds: Float,
    minFrameIntervalNanos: Long = 0L,
    interacting: Boolean = false,
): Long {
    val stageInterval = if (interacting) {
        LED_MORPH_TRANSITION_FRAME_INTERVAL_NANOS
    } else {
        when (LedMorphTimeline.stageAt(clockSeconds)) {
            LedMorphTimeline.Stage.WORD,
            LedMorphTimeline.Stage.RING -> LED_MORPH_STEADY_FRAME_INTERVAL_NANOS
            LedMorphTimeline.Stage.MORPH,
            LedMorphTimeline.Stage.GATHER -> LED_MORPH_TRANSITION_FRAME_INTERVAL_NANOS
        }
    }
    return maxOf(stageInterval, minFrameIntervalNanos)
}

/**
 * 灯珠变形字标：品牌字标与灯珠莫比乌斯 ∞ 环之间往复变形，空会话与首次引导共用这一个实现。
 * 时间轴见 [LedMorphTimeline]，灯珠数与排布与灯珠环一致（[mobiusLedColumns] 列 × [MobiusLedLanes] 道）；颜色跟随主题色。
 * [pointer] 非空时点按跳到下一段、环阶段拖动转视角；[dispersed] 时整体压暗。系统关闭动画或静态预览时停在字标。
 * [particleScale] 缩减灯珠数，设置页的小预览用。纯装饰，不进入无障碍树。
 */
@Composable
internal fun LedMorphWordmark(
    modifier: Modifier = Modifier,
    dispersed: Boolean = false,
    pointer: WordmarkPointer? = null,
    centerFraction: Float = WordmarkCenterFraction,
    particleScale: Float = 1f,
    minWordBase: Float = 0.2f,
    minRingBase: Float = 0.07f,
    ringDepthPower: Boolean = false,
    minFrameIntervalNanos: Long = 0L,
    adaptiveFrameRate: Boolean = true,
) {
    val wordmark = stringResource(Res.string.brand_wordmark)
    val density = LocalDensity.current.density
    val inspecting = LocalInspectionMode.current
    val animate = rememberAnimationsEnabled() && !inspecting
    val palette = rememberMotionPalette()
    val scene = remember(particleScale) { LedMorphScene(particleScale) }
    var inViewport by remember { mutableStateOf(true) }
    val clock = rememberMotionClock(
        running = animate && inViewport,
        minFrameIntervalNanos = minFrameIntervalNanos,
        frameIntervalNanos = if (adaptiveFrameRate) {
            { clockTime ->
                val timelineClock = if (scene.lastTime.isNaN()) clockTime else scene.clock
                val interacting = pointer != null && !pointer.root[0].isNaN()
                ledMorphFrameIntervalNanos(timelineClock, minFrameIntervalNanos, interacting)
            }
        } else {
            null
        },
    )
    val dim by animateFloatAsState(if (dispersed) 0.3f else 1f, tween(500), label = "led_morph_dim")

    BoxWithConstraints(
        modifier.then(
            if (!inspecting) Modifier.onGloballyPositioned { inViewport = !it.boundsInWindow().isEmpty } else Modifier,
        ),
    ) {
        val heightPx = constraints.maxHeight.toFloat()
        val centerY = heightPx * centerFraction
        val mask = rememberWordmarkMask(true, wordmark, constraints.maxWidth.toFloat(), heightPx, centerY, density)
        val origin = remember { floatArrayOf(0f, 0f) }
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}.trackCanvasOrigin(origin)) {
            // 静止时停在 1.3 秒，画面固定；时间轴时钟不走，停在字标。
            val time = if (animate) clock.time else 1.3f
            val delta = if (animate) scene.advance(time) else 0f
            val px = pointer?.root?.get(0)?.let { (it - origin[0]) / density } ?: Float.NaN
            val py = pointer?.root?.get(1)?.let { (it - origin[1]) / density } ?: Float.NaN
            val tapped = scene.gesture.update(px, py, time, delta)
            if (mask == null) return@Canvas
            if (dim >= 0.999f) {
                // 全不透明稳态直接绘制到目标画布，避免每帧分配全屏离屏 FBO 与 Vulkan 显存。
                drawLedMorph(scene, mask, centerY, time, delta, tapped, palette, particleScale, minWordBase, minRingBase, ringDepthPower)
            } else {
                drawIntoCanvas { canvas ->
                    scene.layerPaint.alpha = dim.coerceIn(0f, 1f)
                    canvas.saveLayer(Rect(0f, 0f, size.width, size.height), scene.layerPaint)
                    drawLedMorph(scene, mask, centerY, time, delta, tapped, palette, particleScale, minWordBase, minRingBase, ringDepthPower)
                    canvas.restore()
                }
            }
        }
    }
}

/**
 * 灯珠变形：字标与灯珠环之间往复变形（时间轴见 [LedMorphTimeline]），两种形态共用同一组细沙粒。
 * 灯珠数、环上排布与亮度规则都和灯珠环一致；字标形态是撒在字形内的近似蓝噪声星尘，数据光带从左往右扫过。
 * 两种形态按横向位置一一配对、错开出发，飞行途中带少量旋涡偏移与零星闪光。
 * 点按跳到下一形态；环阶段拖动转视角。
 */
private fun DrawScope.drawLedMorph(
    scene: LedMorphScene,
    mask: WordmarkMask,
    centerY: Float,
    t: Float,
    delta: Float,
    tapped: Boolean,
    palette: MotionPalette,
    particleScale: Float,
    minWordBase: Float = 0.2f,
    minRingBase: Float = 0.07f,
    ringDepthPower: Boolean = false,
) {
    val k = density
    val columns = mobiusLedColumns(particleScale)
    val previous = scene.layout
    val beads = previous?.takeIf { it.mask === mask && it.width == size.width && it.count == columns * MobiusLedLanes }
        ?: buildLedMorphBeads(mask, size.width, k, columns, mobiusRadius(size.width, size.height)).also { scene.layout = it }
    if (tapped) scene.clock = LedMorphTimeline.skip(scene.clock)
    scene.clock += delta
    scene.bandClock += delta
    val clock = scene.clock
    val progress = LedMorphTimeline.progress(clock)
    val gathering = LedMorphTimeline.stageAt(clock) == LedMorphTimeline.Stage.GATHER
    val view = mobiusView(scene.projector, scene.gesture, centerY, t)
    val offsetY = centerY - mask.centerY
    val flashSlot = floor(t * 18)
    val wordBandPhase = scene.bandClock * 2.2f
    val cosWordBand = cos(wordBandPhase)
    val sinWordBand = sin(wordBandPhase)
    val ringBandPhase = scene.bandClock * 1.6f
    val cosRingBand = cos(ringBandPhase)
    val sinRingBand = sin(ringBandPhase)
    val swirlPhase = t * 0.8f
    val cosSwirl = cos(swirlPhase)
    val sinSwirl = sin(swirlPhase)
    val halfWidth = view.halfWidth
    val p = scene.point
    scene.beads.reset()
    for (i in 0 until beads.count) {
        val id = beads.id[i]
        val e = LedMorphTimeline.beadProgress(progress, gathering, beads.rank[i])
        val wx = beads.wordX[i]
        val wy = beads.wordY[i] + offsetY
        var x = wx
        var y = wy
        var level = 0f
        var bead = 0f
        if (e < 1f) {
            val dw = beads.dw[i]
            val bandWave = beads.sinWordBand[i] * cosWordBand - beads.cosWordBand[i] * sinWordBand
            val band = pow14(0.5f + 0.5f * bandWave)
            level = beadLevel(id, t, band, minWordBase) * (0.6f + 0.4f * dw)
            bead = (0.7f + 0.8f * dw) * k
        }
        val fly = if (e > 0f && e < 1f) sin(PI.toFloat() * e) else 0f
        if (e > 0f) {
            val su = beads.sinU[i]
            val cu = beads.cosU[i]
            view.projectPrecomputed(
                sinU = su,
                cosU = cu,
                sinHalfU = beads.sinHalfU[i],
                cosHalfU = beads.cosHalfU[i],
                unitTx = beads.unitTx[i],
                unitTy = beads.unitTy[i],
                v = beads.ringV[i] * halfWidth,
                out = p,
                spread = 0.6f,
            )
            if (fly > 0f) {
                val swirl = fly * 14f * k
                val cosA = beads.cosAngle[i] * cosSwirl - beads.sinAngle[i] * sinSwirl
                val sinA = beads.sinAngle[i] * cosSwirl + beads.cosAngle[i] * sinSwirl
                x = wx + (p[0] - wx) * e + cosA * swirl
                y = wy + (p[1] - wy) * e + sinA * swirl
            } else {
                x = p[0]
                y = p[1]
            }
            val sin2U = 2f * su * cu
            val cos2U = cu * cu - su * su
            val band = pow14(0.5f + 0.5f * (sin2U * cosRingBand - cos2U * sinRingBand))
            val depth = p[2].coerceIn(0f, 1f)
            val depthShade = if (ringDepthPower) 0.20f + 0.80f * depth * depth else 0.35f + 0.65f * depth
            val ringLevel = beadLevel(id, t, band, minRingBase) * depthShade
            val ringBead = (0.8f + 0.9f * depth) * k
            level += (ringLevel - level) * e
            bead += (ringBead - bead) * e
        }
        if (fly > 0.05f && motionHash(id.toFloat(), flashSlot) > 0.82f) level = maxOf(level, 0.55f * fly)
        val depth = if (e > 0f) p[2].coerceIn(0f, 1f) else 0f
        val amplitude = scene.filaments.sample(id, x, y, e, depth, level, fly)
        level = (level + amplitude).coerceAtMost(1f)
        bead *= 1.04f + amplitude * .48f
        scene.beads.dot(if (level > 0.5f && beads.amber[i]) 1 else 0, level, x, y, bead, bead * 1.8f)
    }
    scene.filaments.under(this, palette, t, scene.bandClock, ring = progress > 0f, reset = previous !== beads || tapped)
    flushLedBeads(scene.beads, palette)
    scene.filaments.over(this, palette, t)
}
