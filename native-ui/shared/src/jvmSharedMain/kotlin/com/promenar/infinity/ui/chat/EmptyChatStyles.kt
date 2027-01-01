package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.brand_wordmark
import com.promenar.infinity.ui.common.motion.LedBatch
import com.promenar.infinity.ui.common.motion.MobiusProjector
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.QuadList
import com.promenar.infinity.ui.common.motion.Tau
import com.promenar.infinity.ui.common.motion.beadLevel
import com.promenar.infinity.ui.common.motion.burstAmount
import com.promenar.infinity.ui.common.motion.fibonacciSphere
import com.promenar.infinity.ui.common.motion.mobiusUnitTangent
import com.promenar.infinity.ui.common.motion.motionHash
import com.promenar.infinity.ui.common.motion.pow14
import com.promenar.infinity.ui.common.motion.rememberMotionClock
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.motion.rememberOcclusionVisibility
import com.promenar.infinity.ui.common.motion.trackOcclusionVisibility
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.EmptyChatStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** 莫比乌斯带的半径（像素）：横向占宽度的 80%，矮屏按高度收小。 */
internal fun mobiusRadius(widthPx: Float, heightPx: Float): Float = min(widthPx * 0.4f, heightPx * 0.55f)

/** 灯珠星球的半径（像素）。 */
internal fun globeRadius(widthPx: Float, heightPx: Float): Float = min(widthPx * 0.27f, heightPx * 0.16f)

/** 图形中心到提示语顶边的距离（dp）：字标留 56dp，莫比乌斯带与球体按各自尺寸往下让。 */
internal fun emptyChatPromptGapDp(style: EmptyChatStyle, widthDp: Float, heightDp: Float): Float = when (style) {
    EmptyChatStyle.FLOW, EmptyChatStyle.LED_WORDMARK -> 56f
    EmptyChatStyle.MOBIUS, EmptyChatStyle.MOBIUS_LED, EmptyChatStyle.MORPH, EmptyChatStyle.LED_MORPH -> mobiusRadius(widthDp, heightDp) * 0.62f + 20f
    EmptyChatStyle.LED_GLOBE -> globeRadius(widthDp, heightDp) + 24f
}

/** 一种空会话场景在两帧之间保留的状态。 */
private class EmptyChatScene(val style: EmptyChatStyle) {
    val gesture = EmptyChatGesture()
    val projector = MobiusProjector()
    val point = FloatArray(3)
    var lastTime = Float.NaN
    var burstTime = -100f
    /** 数据光带的时钟：点按散开时加速。 */
    var bandClock = 0f
    var flow: MobiusFlowParticles? = null
    var dust: FloatArray? = null
    var morph: MorphParticles? = null
    var morphMask: WordmarkMask? = null
    val ripples = ArrayList<FloatArray>()
    val sphere: FloatArray by lazy { fibonacciSphere(GlobeBeads) }
    val beads = LedBatch(levels = 8, glowFrom = 4)
    val buckets = Array(15) { QuadList() }
    val tangent = FloatArray(2)
    val fill = Paint().apply {
        isAntiAlias = true
        style = PaintingStyle.Fill
    }
    val layerPaint = Paint()

    /** 返回距上一帧的秒数；首帧为 0。 */
    fun advance(time: Float): Float {
        val delta = if (lastTime.isNaN()) 0f else (time - lastTime).coerceIn(0f, 0.1f)
        lastTime = time
        return delta
    }
}

private const val FlowParticles = 2000
private const val MorphParticleCount = 1100
private const val GlobeBeads = 700
private const val DustCount = 70
internal const val EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS = 33_333_333L
internal const val EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS = 16_666_667L

/** 按样式、交互态与变形阶段解析 30/60fps 帧间隔：稳态慢扫光 30fps，流动粒子/变形/手势交互 60fps，小预览固定 30fps。 */
internal fun emptyChatStyleFrameIntervalNanos(
    style: EmptyChatStyle,
    interacting: Boolean,
    burstActive: Boolean,
    morphTransitioning: Boolean,
    isPreviewScale: Boolean,
): Long = when {
    isPreviewScale -> EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS
    interacting || burstActive || morphTransitioning -> EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS
    style == EmptyChatStyle.MOBIUS -> EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS
    else -> EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS
}

/**
 * 灯语与莫比乌斯类空会话动画：灯珠字标、粒子流环、灯珠环、字标变形、灯珠星球与灯珠变形（交给 [LedMorphWordmark]）。颜色都跟随主题色。
 * 手指按住拖动转视角（字标除外），点按触发散开、波纹或跳到下一段变形；开始输入后整体压暗。
 * [particleScale] 缩减粒子数量，设置页的小预览用。纯装饰，不进入无障碍树。
 */
@Composable
internal fun LedEmptyChat(
    style: EmptyChatStyle,
    dispersed: Boolean,
    modifier: Modifier = Modifier,
    pointer: WordmarkPointer? = null,
    centerFraction: Float = WordmarkCenterFraction,
    particleScale: Float = 1f,
) {
    if (style == EmptyChatStyle.LED_MORPH) {
        LedMorphWordmark(modifier, dispersed, pointer, centerFraction, particleScale)
        return
    }
    val wordmark = stringResource(Res.string.brand_wordmark)
    val density = LocalDensity.current.density
    val inspection = LocalInspectionMode.current
    val animate = rememberAnimationsEnabled() && !inspection
    val palette = rememberMotionPalette()
    val scene = remember(style, particleScale) { EmptyChatScene(style) }
    val visibility = rememberOcclusionVisibility()
    val clock = rememberMotionClock(
        running = animate && visibility.visible,
        frameIntervalNanos = { clockTime ->
            val interacting = pointer != null && !pointer.root[0].isNaN()
            val burstActive = (clockTime - scene.burstTime) in 0f..1.8f || scene.ripples.isNotEmpty()
            val morphTransitioning = style == EmptyChatStyle.MORPH &&
                (scene.morph?.progress?.let { it > 0.001f && it < 0.999f } == true)
            emptyChatStyleFrameIntervalNanos(
                style = style,
                interacting = interacting,
                burstActive = burstActive,
                morphTransitioning = morphTransitioning,
                isPreviewScale = particleScale < 0.99f,
            )
        },
    )
    val dimState = animateFloatAsState(if (dispersed) 0.3f else 1f, tween(500), label = "empty_scene_dim")
    val needsMask = style == EmptyChatStyle.LED_WORDMARK || style == EmptyChatStyle.MORPH

    BoxWithConstraints(modifier.trackOcclusionVisibility(visibility)) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val centerY = heightPx * centerFraction
        val mask = rememberWordmarkMask(needsMask, wordmark, widthPx, heightPx, centerY, density)
        val origin = remember { floatArrayOf(0f, 0f) }
        Canvas(Modifier.fillMaxSize().graphicsLayer().clearAndSetSemantics {}.trackCanvasOrigin(origin)) {
            // 静止时停在 1.3 秒，画面固定。
            val time = if (animate) clock.time else 1.3f
            val delta = if (animate) scene.advance(time) else 0f
            val px = pointer?.root?.get(0)?.let { (it - origin[0]) / density } ?: Float.NaN
            val py = pointer?.root?.get(1)?.let { (it - origin[1]) / density } ?: Float.NaN
            val tapped = scene.gesture.update(px, py, time, delta)
            fun drawCurrentStyle() {
                when (style) {
                    EmptyChatStyle.LED_WORDMARK -> if (mask != null) drawLedWordmark(scene, mask, centerY, time, delta, tapped, palette)
                    EmptyChatStyle.MOBIUS -> drawMobiusFlow(scene, centerY, time, delta, tapped, palette, particleScale)
                    EmptyChatStyle.MOBIUS_LED -> drawMobiusLed(scene, centerY, time, delta, tapped, palette, particleScale)
                    EmptyChatStyle.MORPH -> if (mask != null) drawMorph(scene, mask, centerY, time, delta, tapped, palette, particleScale)
                    EmptyChatStyle.LED_GLOBE -> drawLedGlobe(scene, centerY, time, delta, tapped, palette, particleScale)
                    EmptyChatStyle.LED_MORPH, EmptyChatStyle.FLOW -> Unit
                }
            }
            val dim = dimState.value
            if (dim >= 0.999f) {
                // 全不透明稳态跳过离屏 saveLayerAlpha，避免每帧分配全屏离屏 FBO。
                drawCurrentStyle()
            } else {
                drawIntoCanvas { canvas ->
                    scene.layerPaint.alpha = dim.coerceIn(0f, 1f)
                    canvas.saveLayer(Rect(0f, 0f, size.width, size.height), scene.layerPaint)
                    drawCurrentStyle()
                    canvas.restore()
                }
            }
        }
    }
}

/**
 * 字标栅格：只按宽度重建，高度随键盘变化时绘制阶段整体平移；[enabled] 为 false 时不生成。
 * 静态预览同步生成，截图才有确定内容；运行时放到后台线程。
 */
@Composable
internal fun rememberWordmarkMask(enabled: Boolean, wordmark: String, widthPx: Float, heightPx: Float, centerY: Float, density: Float): WordmarkMask? {
    val inspection = LocalInspectionMode.current
    val maskHolder = remember { mutableStateOf<WordmarkMask?>(null) }
    if (enabled && inspection && maskHolder.value == null) {
        maskHolder.value = rasterizeWordmark(wordmark, widthPx, heightPx, centerY, density)
    }
    LaunchedEffect(enabled, wordmark, widthPx, density) {
        if (!enabled || inspection) return@LaunchedEffect
        maskHolder.value = withContext(Dispatchers.Default) { rasterizeWordmark(wordmark, widthPx, heightPx, centerY, density) }
    }
    return maskHolder.value
}

/** 记录画布在根坐标系里的左上角，用来把 [WordmarkPointer] 的根坐标换算到画布内。 */
internal fun Modifier.trackCanvasOrigin(origin: FloatArray): Modifier = onGloballyPositioned { coordinates ->
    val position = coordinates.positionInRoot()
    origin[0] = position.x
    origin[1] = position.y
}

/** 莫比乌斯带的视角：缓慢摇摆，叠加手势转动与点按散开。 */
internal fun DrawScope.mobiusView(projector: MobiusProjector, gesture: EmptyChatGesture, centerY: Float, time: Float, burst: Float = 0f): MobiusProjector =
    projector.configure(
        radius = mobiusRadius(size.width, size.height),
        cx = size.width / 2,
        cy = centerY,
        yaw = 0.22f * sin(time * 0.3f) + gesture.rotY,
        pitch = 0.78f + gesture.rotX,
        burst = burst,
    )

private fun DrawScope.mobiusView(scene: EmptyChatScene, centerY: Float, time: Float): MobiusProjector =
    mobiusView(scene.projector, scene.gesture, centerY, time, burstAmount(time - scene.burstTime))

/** 把一帧攒下的灯珠按主题色画出来。 */
internal fun DrawScope.flushLedBeads(beads: LedBatch, palette: MotionPalette) {
    drawIntoCanvas { beads.draw(it, palette.leds, palette.dark, blur = 2.5f * density, whitenFrom = 6, glowAlpha = 0.7f) }
}

private fun DrawScope.flushBeads(scene: EmptyChatScene, palette: MotionPalette) = flushLedBeads(scene.beads, palette)

/** 灯珠字标：字标排成灯珠点阵，笔画常亮打底；数据光带从左往右缓缓扫过，光带里的灯珠按 ACT 节奏闪。点按从指尖发出一圈波纹。 */
private fun DrawScope.drawLedWordmark(scene: EmptyChatScene, mask: WordmarkMask, centerY: Float, t: Float, delta: Float, tapped: Boolean, palette: MotionPalette) {
    val k = density
    val pitch = 4.2f * k
    val offsetY = centerY - mask.centerY
    if (tapped) scene.ripples += floatArrayOf(t, scene.gesture.tapX * k, scene.gesture.tapY * k)
    scene.ripples.removeAll { t - it[0] >= 1.6f || t < it[0] }
    scene.bandClock += delta
    val cols = (size.width / pitch).toInt()
    val rows = (size.height / pitch).toInt()
    val ox = (size.width - cols * pitch) / 2 + pitch / 2
    val oy = (size.height - rows * pitch) / 2 + pitch / 2
    val bead = pitch * 0.56f
    scene.beads.reset()
    for (r in 0 until rows) for (c in 0 until cols) {
        val x = ox + c * pitch
        val y = oy + r * pitch
        if (mask.at(x / k, (y - offsetY) / k) <= 100) continue
        val id = r * cols + c
        val band = pow14(0.5f + 0.5f * sin(c * 0.2f - scene.bandClock * 2.2f))
        var level = beadLevel(id, t, band, 0.32f)
        for (ripple in scene.ripples) {
            val radius = (t - ripple[0]) * 260 * k
            if (abs(hypot(x - ripple[1], y - ripple[2]) - radius) < pitch * 1.4f) level = maxOf(level, 1 - (t - ripple[0]) / 1.6f)
        }
        scene.beads.dot(if (level > 0.5f && motionHash(id.toFloat(), 4.4f) < 0.05f) 1 else 0, level, x, y, bead, bead * 1.8f)
    }
    flushBeads(scene, palette)
}

/** 粒子流环：两千颗粒子铺满带面顺着 ∞ 流动，按纵深分桶批量绘制；空中有少量缓缓上升的微尘。 */
private fun DrawScope.drawMobiusFlow(scene: EmptyChatScene, centerY: Float, t: Float, delta: Float, tapped: Boolean, palette: MotionPalette, particleScale: Float) {
    val k = density
    val count = (FlowParticles * particleScale).toInt().coerceAtLeast(200)
    val flow = scene.flow ?: MobiusFlowParticles(count).also { scene.flow = it }
    if (tapped) scene.burstTime = t
    flow.step(delta)
    val view = mobiusView(scene, centerY, t)
    val p = scene.point
    val depthBands = 5
    scene.buckets.forEach { it.clear() }
    for (i in 0 until flow.count) {
        view.project(flow.u[i], flow.v[i] * view.halfWidth, p, flow.spread[i])
        val di = min(depthBands - 1, (p[2] * depthBands).toInt())
        val ci = min(2, ((cos(flow.u[i]) + 1) / 2 * 3).toInt())
        val half = (0.5f + 0.9f * p[2] + if (flow.edge[i]) 0.35f else 0f) * k * 0.5f
        scene.buckets[ci * depthBands + di].add(p[0] - half, p[1] - half, p[0] + half, p[1] + half)
    }
    val colors = listOf(palette.a, palette.mid, palette.b)
    drawIntoCanvas { canvas ->
        val paint = scene.fill
        paint.blendMode = if (palette.dark) BlendMode.Plus else BlendMode.SrcOver
        for (idx in 0 until 15) {
            val bucket = scene.buckets[idx]
            if (bucket.isEmpty) continue
            val di = idx % depthBands
            paint.color = colors[idx / depthBands].copy(alpha = 0.22f + 0.78f * (di + 0.5f) / depthBands)
            bucket.drawRects(canvas, paint)
        }
        val dust = scene.dust ?: FloatArray(DustCount * 3).also { array ->
            val random = Random(17)
            for (i in 0 until DustCount) {
                array[i * 3] = random.nextFloat() * size.width
                array[i * 3 + 1] = random.nextFloat() * size.height
                array[i * 3 + 2] = random.nextFloat() * Tau
            }
            scene.dust = array
        }
        paint.blendMode = BlendMode.SrcOver
        for (i in 0 until DustCount) {
            dust[i * 3 + 1] -= delta * 4 * k
            if (dust[i * 3 + 1] < -4 * k) dust[i * 3 + 1] = size.height + 4 * k
            val twinkle = 0.4f + 0.6f * sin(t * 1.3f + dust[i * 3 + 2])
            paint.color = palette.muted.copy(alpha = (0.35f * (0.2f + 0.4f * twinkle)).coerceIn(0f, 1f))
            canvas.drawRect(dust[i * 3], dust[i * 3 + 1], dust[i * 3] + 1.2f * k, dust[i * 3 + 1] + 1.2f * k, paint)
        }
    }
}

/** 灯珠环：带面上固定排着 7 列灯珠，平时暗着；两段数据光带沿 ∞ 缓缓流过，光带里的灯珠按 ACT 节奏乱闪，零星有琥珀灯。 */
private fun DrawScope.drawMobiusLed(scene: EmptyChatScene, centerY: Float, t: Float, delta: Float, tapped: Boolean, palette: MotionPalette, particleScale: Float) {
    val k = density
    if (tapped) scene.burstTime = t
    val view = mobiusView(scene, centerY, t)
    scene.bandClock += delta * (1 + 3 * view.burst)
    val columns = mobiusLedColumns(particleScale)
    val lanes = MobiusLedLanes
    val p = scene.point
    val tangent = scene.tangent
    val halfWidth = view.halfWidth
    val bandPhase = scene.bandClock * 1.6f
    val cosBand = cos(bandPhase)
    val sinBand = sin(bandPhase)
    scene.beads.reset()
    for (i in 0 until columns) {
        val u = mobiusLedU(i, columns)
        val su = sin(u)
        val cu = cos(u)
        val sa = sin(u * 0.5f)
        val ca = cos(u * 0.5f)
        mobiusUnitTangent(su, cu, tangent)
        val unitTx = tangent[0]
        val unitTy = tangent[1]
        val sin2U = 2f * su * cu
        val cos2U = cu * cu - su * su
        val band = pow14(0.5f + 0.5f * (sin2U * cosBand - cos2U * sinBand))
        for (j in 0 until lanes) {
            val v = mobiusLedV(j) * halfWidth
            val id = i * lanes + j
            view.projectPrecomputed(su, cu, sa, ca, unitTx, unitTy, v, p, 0.6f)
            val level = beadLevel(id, t, band)
            val s = (0.8f + 0.9f * p[2]) * k
            scene.beads.dot(if (level > 0.5f && motionHash(id.toFloat(), 4.4f) < 0.06f) 1 else 0, level * (0.35f + 0.65f * p[2]), p[0], p[1], s, s * 1.8f)
        }
    }
    flushBeads(scene, palette)
}

/**
 * 字标变形：粒子先拼出字标，停留几秒后从左到右依次飞散，在空中扭成 ∞ 形莫比乌斯带流动一阵，再聚回字标，循环往复。
 * 点按立即切到下一形态。
 */
private fun DrawScope.drawMorph(scene: EmptyChatScene, mask: WordmarkMask, centerY: Float, t: Float, delta: Float, tapped: Boolean, palette: MotionPalette, particleScale: Float) {
    val k = density
    val count = (MorphParticleCount * particleScale).toInt().coerceAtLeast(200)
    if (scene.morph == null || scene.morphMask !== mask) {
        val targets = sampleWordmarkTargets(mask.alpha, mask.width, mask.height, 2, count, seed = 7)
        for (i in targets.indices) targets[i] *= k
        scene.morph = MorphParticles(targets, count, size.width)
        scene.morphMask = mask
    }
    val morph = scene.morph ?: return
    if (tapped) morph.skip()
    morph.step(delta)
    val offsetY = centerY - mask.centerY
    val view = scene.projector.configure(
        radius = mobiusRadius(size.width, size.height),
        cx = size.width / 2,
        cy = centerY,
        yaw = 0.22f * sin(t * 0.3f) + scene.gesture.rotY,
        pitch = 0.78f + scene.gesture.rotX,
    )
    val p = scene.point
    val levels = 5
    scene.buckets.forEach { it.clear() }
    for (i in 0 until morph.count) {
        view.project(morph.u[i], morph.v[i] * view.halfWidth, p)
        val e = morph.particleProgress(i)
        val swirl = sin(PI.toFloat() * e) * 16 * k
        val angle = morph.angle[i] + t * 0.8f
        val wx = morph.wordX[i]
        val wy = morph.wordY[i] + offsetY
        val x = wx + (p[0] - wx) * e + cos(angle) * swirl
        val y = wy + (p[1] - wy) * e + sin(angle) * swirl
        val alpha = 0.95f * (1 - e) + (0.25f + 0.75f * p[2]) * e
        val half = (1.1f * (1 - e) + (0.5f + 0.9f * p[2]) * e) * k * 0.5f
        scene.buckets[morph.hue[i] * levels + min(levels - 1, (alpha * levels).toInt())].add(x - half, y - half, x + half, y + half)
    }
    drawIntoCanvas { canvas ->
        val paint = scene.fill
        paint.blendMode = if (palette.dark) BlendMode.Plus else BlendMode.SrcOver
        for (idx in 0 until levels * 2) {
            val bucket = scene.buckets[idx]
            if (bucket.isEmpty) continue
            paint.color = (if (idx < levels) palette.a else palette.b).copy(alpha = (idx % levels + 0.5f) / levels)
            bucket.drawRects(canvas, paint)
        }
    }
}

/**
 * 灯珠星球：七百颗灯珠排成一颗缓缓自转的球，像一整面机柜灯墙卷成了球；两条数据环带沿经纬方向扫过，
 * 环带里的灯珠按 ACT 节奏闪，背面的灯珠压暗。点按让环带加速一阵。
 */
private fun DrawScope.drawLedGlobe(scene: EmptyChatScene, centerY: Float, t: Float, delta: Float, tapped: Boolean, palette: MotionPalette, particleScale: Float) {
    val k = density
    if (tapped) scene.burstTime = t
    scene.bandClock += delta * (1 + 3 * burstAmount(t - scene.burstTime))
    val radius = globeRadius(size.width, size.height)
    val cx = size.width / 2
    val yaw = t * 0.18f + scene.gesture.rotY
    val tilt = 0.35f + scene.gesture.rotX
    val cosYaw = cos(yaw)
    val sinYaw = sin(yaw)
    val cosTilt = cos(tilt)
    val sinTilt = sin(tilt)
    val n1y = cos(0.4f)
    val n1z = sin(0.4f)
    val l2 = hypot(hypot(cos(1.1f), 0.3f), sin(1.1f))
    val n2x = cos(1.1f) / l2
    val n2y = 0.3f / l2
    val n2z = sin(1.1f) / l2
    val points = scene.sphere
    val count = (GlobeBeads * particleScale).toInt().coerceIn(120, GlobeBeads)
    val stride = GlobeBeads.toFloat() / count
    scene.beads.reset()
    for (n in 0 until count) {
        val i = (n * stride).toInt()
        val x = points[i * 3]
        val y = points[i * 3 + 1]
        val z = points[i * 3 + 2]
        val d1 = y * n1y + z * n1z
        val d2 = x * n2x + y * n2y + z * n2z
        val u1 = d1 / 0.13f
        val u2 = d2 / 0.13f
        val w1 = 0.5f + 0.5f * sin(2 * atan2(z, x) - scene.bandClock * 2)
        val w2 = 0.5f + 0.5f * sin(2 * atan2(y, x) + scene.bandClock * 1.7f)
        val b1 = exp(-u1 * u1) * w1 * w1 * w1
        val b2 = exp(-u2 * u2) * w2 * w2 * w2
        val level = beadLevel(i, t, maxOf(b1, b2), 0.16f)
        val x1 = x * cosYaw + z * sinYaw
        val z1 = -x * sinYaw + z * cosYaw
        val y1 = y * cosTilt - z1 * sinTilt
        val depth = (y * sinTilt + z1 * cosTilt + 1) / 2
        val s = (0.8f + 1.1f * depth) * k
        scene.beads.dot(if (level > 0.5f && motionHash(i.toFloat(), 4.4f) < 0.06f) 1 else 0, level * (0.25f + 0.75f * depth), cx + x1 * radius, centerY - y1 * radius, s, s * 1.8f)
    }
    flushBeads(scene, palette)
}
