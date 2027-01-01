package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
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
import com.promenar.infinity.ui.common.motion.rememberOcclusionVisibility
import com.promenar.infinity.ui.common.motion.trackOcclusionVisibility
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** 灯珠变形在两帧之间保留的状态。 */
internal class LedMorphScene(particleScale: Float) {
    val filaments = LedMorphFilaments(mobiusLedColumns(particleScale))
    val gesture = EmptyChatGesture()
    val projector = MobiusProjector()
    val point = FloatArray(3)
    val beads = LedBatch(levels = 8, glowFrom = 4)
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
    val occlusionVisibility = rememberOcclusionVisibility()
    val clock = rememberMotionClock(
        running = animate && occlusionVisibility.visible,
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
    val dimState = animateFloatAsState(if (dispersed) 0.3f else 1f, tween(500), label = "led_morph_dim")
    val columns = mobiusLedColumns(particleScale)

    BoxWithConstraints(
        modifier.then(
            if (!inspecting) Modifier.trackOcclusionVisibility(occlusionVisibility) else Modifier,
        ),
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val centerY = heightPx * centerFraction
        // 字标光栅化与 1,190 颗蓝噪声灯珠配对合并在同一次 Dispatchers.Default 协程离线完成，消除设置首进主线程尖刺。
        val precomputedBeads = rememberLedMorphBeads(wordmark, widthPx, heightPx, centerY, density, columns)
        val origin = remember { floatArrayOf(0f, 0f) }
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = dimState.value.coerceIn(0f, 1f) }
                .clearAndSetSemantics {}
                .trackCanvasOrigin(origin),
        ) {
            // 静止时停在 1.3 秒，画面固定；时间轴时钟不走，停在字标。
            val time = if (animate) clock.time else 1.3f
            val delta = if (animate) scene.advance(time) else 0f
            val px = pointer?.root?.get(0)?.let { (it - origin[0]) / density } ?: Float.NaN
            val py = pointer?.root?.get(1)?.let { (it - origin[1]) / density } ?: Float.NaN
            val tapped = scene.gesture.update(px, py, time, delta)
            val beads = precomputedBeads ?: return@Canvas
            drawLedMorph(
                scene = scene,
                precomputedBeads = beads,
                centerY = centerY,
                t = time,
                delta = delta,
                tapped = tapped,
                palette = palette,
                particleScale = particleScale,
                minWordBase = minWordBase,
                minRingBase = minRingBase,
                ringDepthPower = ringDepthPower,
                useGpuBatch = !inspecting,
            )
        }
    }
}

/**
 * 离线合并生成字标栅格与灯珠布局：只按宽度与列数重建，键盘弹起改变高度时在绘制阶段整体平移；
 * 静态预览同步生成，确保截图基线首帧即有确定内容；运行期统一在 [Dispatchers.Default] 完成。
 */
@Composable
private fun rememberLedMorphBeads(
    wordmark: String,
    widthPx: Float,
    heightPx: Float,
    centerY: Float,
    density: Float,
    columns: Int,
): LedMorphBeads? {
    val inspection = LocalInspectionMode.current
    val holder = remember { mutableStateOf<LedMorphBeads?>(null) }
    val builtHeightPx = remember { mutableStateOf(0f) }
    val heightValid = heightPx > 0f
    // 仅当高度由 0 转为有效、或相对已构建高度显著增大（如竖向展开动画/桌面拉高）时重建；键盘收窄不触发重建。
    val heightExpansionEpoch = remember { mutableStateOf(0) }
    if (heightValid && builtHeightPx.value > 0f && heightPx > builtHeightPx.value * 1.15f) {
        builtHeightPx.value = heightPx
        heightExpansionEpoch.value += 1
    }
    if (inspection && widthPx > 0f && heightPx > 0f) {
        val current = holder.value
        if (current == null || current.width != widthPx || current.count != columns * MobiusLedLanes) {
            val mask = rasterizeWordmark(wordmark, widthPx, heightPx, centerY, density)
            holder.value = buildLedMorphBeads(mask, widthPx, density, columns, mobiusRadius(widthPx, heightPx))
            builtHeightPx.value = heightPx
        }
    }
    LaunchedEffect(wordmark, widthPx, heightValid, heightExpansionEpoch.value, density, columns) {
        if (inspection || widthPx <= 0f || heightPx <= 0f) return@LaunchedEffect
        val targetHeight = heightPx
        val built = withContext(Dispatchers.Default) {
            val mask = rasterizeWordmark(wordmark, widthPx, targetHeight, centerY, density)
            buildLedMorphBeads(mask, widthPx, density, columns, mobiusRadius(widthPx, targetHeight))
        }
        builtHeightPx.value = targetHeight
        holder.value = built
    }
    return holder.value
}

/**
 * 灯珠变形：字标与灯珠环之间往复变形（时间轴见 [LedMorphTimeline]），两种形态共用同一组细沙粒。
 * 灯珠数、环上排布与亮度规则都和灯珠环一致；字标形态是撒在字形内的近似蓝噪声星尘，数据光带从左往右扫过。
 * 两种形态按横向位置一一配对、错开出发，飞行途中带少量旋涡偏移与零星闪光。
 * 点按跳到下一形态；环阶段拖动转视角。
 */
internal fun DrawScope.drawLedMorph(
    scene: LedMorphScene,
    precomputedBeads: LedMorphBeads,
    centerY: Float,
    t: Float,
    delta: Float,
    tapped: Boolean,
    palette: MotionPalette,
    particleScale: Float,
    minWordBase: Float = 0.2f,
    minRingBase: Float = 0.07f,
    ringDepthPower: Boolean = false,
    useGpuBatch: Boolean = true,
) {
    val k = density
    val columns = mobiusLedColumns(particleScale)
    val previous = scene.layout
    val beads = if (precomputedBeads.width == size.width && precomputedBeads.count == columns * MobiusLedLanes) {
        precomputedBeads
    } else {
        previous?.takeIf { it.mask === precomputedBeads.mask && it.width == size.width && it.count == columns * MobiusLedLanes }
            ?: buildLedMorphBeads(precomputedBeads.mask, size.width, k, columns, mobiusRadius(size.width, size.height))
    }
    scene.layout = beads
    val mask = beads.mask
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
    scene.filaments.under(
        g = this,
        palette = palette,
        time = t,
        band = scene.bandClock,
        ring = progress > 0f,
        reset = previous !== beads || tapped,
        useGpuBatch = useGpuBatch,
    )
    scene.beads.useGpuBatch = useGpuBatch
    flushLedBeads(scene.beads, palette)
    scene.filaments.over(this, palette, t, useGpuBatch = useGpuBatch)
}
