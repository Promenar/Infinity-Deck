package com.promenar.infinity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.motion.LedBatch
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.rememberMotionClock
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.motion.rememberOcclusionVisibility
import com.promenar.infinity.ui.common.motion.trackOcclusionVisibility
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import kotlin.math.*
import kotlin.random.Random

internal enum class PageStateKind { Empty, NoResults, Loading, Error, Offline }

internal enum class PageStateScene(internal val seed: Int) {
    Files(2), Providers(3), Skills(4), Theater(5),
}

/**
 * 星隙仅用于没有可读正文的内容区。正文仍可用时，宿主继续就地呈现局部进度或错误。
 * 独立窗格可滚动，惰性列表内只占内容高度并由父项滚动。图形触摸不消费事件或执行业务动作。
 */
@Composable
internal fun InfinityPageState(
    scene: PageStateScene,
    kind: PageStateKind,
    title: String,
    modifier: Modifier = Modifier,
    detail: String = "",
    compact: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val animated = !LocalDesktopReduceMotion.current && !LocalInspectionMode.current &&
        rememberAnimationsEnabled() && LocalWorkspaceVisible.current && !LocalMotionPaused.current
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val label = remember(title) { title.keepCjkTailTogether() }
    val sub = remember(detail) { detail.keepCjkTailTogether() }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val bounded = constraints.hasBoundedHeight
        val short = compact || maxHeight < 258.dp
        val sideBySide = short && maxWidth >= 474.dp
        val maxArt = when {
            short -> 108.dp
            maxWidth < 600.dp -> 210.dp
            maxWidth < 960.dp -> 248.dp
            else -> 268.dp
        }
        val artHeight = minOf(
            maxArt, maxWidth * (if (sideBySide) .245f else .61f),
            if (bounded) (maxHeight * if (sideBySide) .7f else .43f).coerceAtLeast(44.dp) else maxArt,
        )
        val visibility = rememberOcclusionVisibility()
        val art: @Composable () -> Unit = {
            Box(
                Modifier.size(artHeight * 1.65f, artHeight).clipToBounds()
                    .trackOcclusionVisibility(visibility),
                contentAlignment = Alignment.Center,
            ) {
                key(scene, kind) { StarGap(scene, kind, animated && visibility.visible) }
            }
        }
        val smallType = short || maxWidth < 300.dp || LocalDensity.current.fontScale > 1.25f
        val copy: @Composable () -> Unit = {
            val align = if (sideBySide) TextAlign.Start else TextAlign.Center
            Column(
                Modifier.widthIn(max = if (sideBySide) 302.dp else 400.dp),
                horizontalAlignment = if (sideBySide) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                Text(
                    label, style = if (smallType) type.titleMedium else type.headlineMedium,
                    color = scheme.onSurface, textAlign = align,
                )
                if (sub.isNotBlank()) {
                    Spacer(Modifier.height(if (short) 3.dp else 6.dp))
                    Text(sub, style = type.bodyMedium, color = scheme.onSurfaceVariant, textAlign = align)
                }
                if (action != null) {
                    Spacer(Modifier.height(if (short) 10.dp else 20.dp))
                    action()
                }
            }
        }
        val body = if (bounded) {
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
        } else Modifier.fillMaxWidth()
        Box(
            body.padding(horizontal = 16.dp, vertical = if (short) 6.dp else 16.dp)
                .semantics {
                    liveRegion = if (kind == PageStateKind.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite
                    if (kind == PageStateKind.Loading) progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                },
            contentAlignment = Alignment.Center,
        ) {
            if (sideBySide) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    art()
                    Spacer(Modifier.width(14.dp))
                    copy()
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    art()
                    Spacer(Modifier.height(if (short) 4.dp else 8.dp))
                    copy()
                }
            }
        }
    }
}

private data class StarGapLens(
    val accent: Color, val secondary: Color, val hot: Color,
    val pin: Color, val dark: Boolean,
)

@Composable
private fun StarGap(scene: PageStateScene, phase: PageStateKind, active: Boolean) {
    val theme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val lamps = rememberMotionPalette()
    val accent = when (phase) {
        PageStateKind.Error -> if (lamps.dark) domain.ragError else theme.error
        PageStateKind.Offline -> lerp(theme.onSurfaceVariant, theme.primary, .32f)
        else -> theme.primary
    }
    val lens = StarGapLens(
        accent, lerp(accent, lamps.b, if (phase == PageStateKind.Error || phase == PageStateKind.Offline) .24f else .65f),
        if (lamps.dark) lerp(accent, InfinityPureWhite, .78f) else lerp(accent, theme.onSurface, .38f),
        if (phase == PageStateKind.Error) accent else domain.warning, lamps.dark,
    )
    val loading = phase == PageStateKind.Loading
    val inspecting = LocalInspectionMode.current
    val clock = if (loading) rememberMotionClock(running = active, minFrameIntervalNanos = 33_333_333L) else null
    val ring = remember(scene, phase, inspecting) { StarGapRing(scene.seed, phase, useGpuBatch = !inspecting) }
    val pressure = remember { Animatable(0f) }
    var taps by remember { mutableIntStateOf(0) }
    var down by remember { mutableStateOf(false) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(active, down, taps) {
        when {
            !active -> {
                pressure.snapTo(0f)
                taps = 0
            }
            down -> pressure.animateTo(1f, tween(190, easing = FastOutSlowInEasing))
            taps > 0 -> {
                // 极短轻点也保留折射行程，松手后只余一次衰减。
                if (pressure.value < .52f) pressure.animateTo(.52f, tween(95))
                pressure.animateTo(0f, tween(740, easing = FastOutSlowInEasing))
            }
        }
    }
    Canvas(
        Modifier.fillMaxSize().graphicsLayer()
            .pointerInput(active) {
                if (!active) return@pointerInput
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val touch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed }
                            if (touch != null && !down) taps++
                            down = touch != null
                            if (touch != null) {
                                finger = Offset(
                                    (touch.position.x * 2 / size.width.coerceAtLeast(1) - 1).coerceIn(-1f, 1f),
                                    (touch.position.y * 2 / size.height.coerceAtLeast(1) - 1).coerceIn(-1f, 1f),
                                )
                            }
                        }
                    }
                } finally {
                    down = false
                }
            },
    ) {
        val unit = min(size.width / 316f, size.height / 192f)
        if (unit <= 0f) return@Canvas
        val press = pressure.value
        val offset = finger * press
        val t = clock?.time ?: 0f
        withTransform({
            translate(center.x, center.y)
            scale(unit, unit, Offset.Zero)
        }) {
            ring.draw(this, lens, t, press, offset)
        }
    }
}

private fun Color.starAlpha(a: Float) = copy(alpha = a.coerceIn(0f, 1f))

private fun originGlowBrush(radius: Float, tone: Color, alpha: Float): Brush = Brush.radialGradient(
    0f to tone.starAlpha(alpha),
    .32f to tone.starAlpha(alpha * .39f),
    .7f to tone.starAlpha(alpha * .065f),
    1f to tone.starAlpha(0f),
    center = Offset.Zero,
    radius = radius,
)

/** 2048 档线性插值 sin/cos 查表（最大误差 < 1.2e-6，300dp 下 < 0.0001px），消除每帧 10,200 次 libm 三角函数调用。 */
private object StarGapTrigLut {
    private const val SIZE = 2048
    private const val MASK = SIZE - 1
    private const val INV_TAU_SCALE = SIZE / (2f * PI.toFloat())
    private val sinTable = FloatArray(SIZE + 1) { i -> sin(i * (2.0 * PI / SIZE)).toFloat() }
    private val cosTable = FloatArray(SIZE + 1) { i -> cos(i * (2.0 * PI / SIZE)).toFloat() }

    fun fillSinCos(angle: Float, outSin: FloatArray, outCos: FloatArray, index: Int) {
        val scaled = angle * INV_TAU_SCALE
        val base = floor(scaled).toInt()
        val frac = scaled - base
        val idx = base and MASK
        val s0 = sinTable[idx]
        val c0 = cosTable[idx]
        outSin[index] = s0 + (sinTable[idx + 1] - s0) * frac
        outCos[index] = c0 + (cosTable[idx + 1] - c0) * frac
    }
}

/** 按 (lens, phase) 复用的渐变画刷与描边缓存，星隙 Loading 每帧零 Brush/Shader 分配。 */
private class StarGapBrushCache(
    val lens: StarGapLens,
    val phase: PageStateKind,
    val sphereRadius: Float,
    skyX: FloatArray,
    skyY: FloatArray,
    skyIntensity: FloatArray,
) {
    val flare: Float = if (phase == PageStateKind.Offline) .52f else 1f
    val light: Color = lerp(lens.accent, InfinityPureWhite, .81f)
    val sky: Color = if (lens.dark) lens.hot else lens.accent
    val stars: List<Color> = listOf(lens.accent, lens.secondary, if (lens.dark) lens.hot else lens.pin)
    // 145 颗背景星中仅 9 颗（i % 18 == 0）有柔光且亮度恒定，按原坐标一次性预建渐变，静态帧零矩阵平移零浮点漂移。
    val skyGlowBrushes: Array<Brush> = Array((skyIntensity.size + 17) / 18) { slot ->
        val idx = slot * 18
        val a = skyIntensity[idx]
        Brush.radialGradient(
            0f to lens.accent.starAlpha(a),
            .32f to lens.accent.starAlpha(a * .39f),
            .7f to lens.accent.starAlpha(a * .065f),
            1f to lens.accent.starAlpha(0f),
            center = Offset(skyX[idx], skyY[idx]),
            radius = 3.9f,
        )
    }
    val centerGlowBrush: Brush = originGlowBrush(92f, lens.accent, if (lens.dark) .43f else .24f)
    val focusOuterGlowBrush: Brush = originGlowBrush(44f, lens.accent, .68f * flare)
    val focusInnerGlow22Brush: Brush = originGlowBrush(22f, lens.accent, .77f * flare)
    val focusCoreGlow8Brush: Brush = originGlowBrush(8f, light, .95f * flare)
    val satelliteGlowBrush: Brush = originGlowBrush(9f, lens.pin, .55f)
    val spikeLongBrush: Brush = Brush.linearGradient(
        listOf(light.starAlpha(0f), light.starAlpha(.83f * flare), light.starAlpha(0f)),
        Offset(-27f, 0f),
        Offset(27f, 0f),
    )
    val spikeShortBrush: Brush = Brush.linearGradient(
        listOf(light.starAlpha(0f), light.starAlpha(.83f * flare), light.starAlpha(0f)),
        Offset(-8f, 0f),
        Offset(8f, 0f),
    )
    val orbitThinStroke = Stroke(.55f)
    val orbitMainStroke = Stroke(1f)
    val sphereRimStroke = Stroke(1.26f)

    private val shade = lerp(InfinityPureBlack, lens.accent, if (lens.dark) .06f else .29f)
    private var cachedSphereTheta = Float.NaN
    private var cachedSphereFill: Brush? = null
    private var cachedSphereRim: Brush? = null
    private var cachedOrbitPress = Float.NaN
    private val orbitBrushes = arrayOfNulls<Brush>(14)
    private val orbitMainColors = listOf(lens.accent.starAlpha(.08f), sky.starAlpha(.61f), lens.secondary.starAlpha(.16f))
    private val orbitSubColors = listOf(lens.accent.starAlpha(.08f), sky.starAlpha(.26f), lens.secondary.starAlpha(.16f))

    private var cachedFocusTheta = Float.NaN
    private var cachedFocusOuter: Brush? = null
    private var cachedFocusInner22: Brush? = null
    private var cachedFocusCore8: Brush? = null
    private var cachedFocusSpikeLong: Brush? = null
    private var cachedFocusSpikeShort: Brush? = null

    fun focusBrushesAt(theta: Float, focus: Offset): Array<Brush> {
        val outer = cachedFocusOuter
        val inner22 = cachedFocusInner22
        val core8 = cachedFocusCore8
        val spikeL = cachedFocusSpikeLong
        val spikeS = cachedFocusSpikeShort
        if (outer != null && inner22 != null && core8 != null && spikeL != null && spikeS != null &&
            abs(theta - cachedFocusTheta) <= 1e-4f
        ) {
            return arrayOf(outer, inner22, core8, spikeL, spikeS)
        }
        fun atFocus(r: Float, tone: Color, a: Float) = Brush.radialGradient(
            0f to tone.starAlpha(a),
            .32f to tone.starAlpha(a * .39f),
            .7f to tone.starAlpha(a * .065f),
            1f to tone.starAlpha(0f),
            center = focus,
            radius = r,
        )
        val nOuter = atFocus(44f, lens.accent, .68f * flare)
        val nInner = atFocus(22f, lens.accent, .77f * flare)
        val nCore = atFocus(8f, light, .95f * flare)
        val nSpikeL = Brush.linearGradient(
            listOf(light.starAlpha(0f), light.starAlpha(.83f * flare), light.starAlpha(0f)),
            focus - Offset(27f, 0f),
            focus + Offset(27f, 0f),
        )
        val nSpikeS = Brush.linearGradient(
            listOf(light.starAlpha(0f), light.starAlpha(.83f * flare), light.starAlpha(0f)),
            focus - Offset(8f, 0f),
            focus + Offset(8f, 0f),
        )
        cachedFocusTheta = theta
        cachedFocusOuter = nOuter
        cachedFocusInner22 = nInner
        cachedFocusCore8 = nCore
        cachedFocusSpikeLong = nSpikeL
        cachedFocusSpikeShort = nSpikeS
        return arrayOf(nOuter, nInner, nCore, nSpikeL, nSpikeS)
    }

    fun sphereBrushesFor(theta: Float, focus: Offset): Pair<Brush, Brush> {
        val fill = cachedSphereFill
        val rim = cachedSphereRim
        if (fill != null && rim != null && abs(theta - cachedSphereTheta) <= 1e-4f) {
            return fill to rim
        }
        val opposite = -focus * .17f
        val nextFill = Brush.radialGradient(
            0f to shade,
            .65f to lerp(shade, lens.secondary, .055f),
            .88f to lerp(shade, lens.accent, .16f),
            .96f to lerp(shade, lens.accent, .43f * flare),
            1f to lerp(shade, light, .91f * flare),
            center = opposite,
            radius = sphereRadius * 1.17f,
        )
        val nextRim = Brush.radialGradient(
            0f to light.starAlpha(flare),
            .26f to lens.accent.starAlpha(.95f * flare),
            .74f to lens.secondary.starAlpha(.16f),
            1f to lens.accent.starAlpha(.31f),
            center = focus,
            radius = 2f * sphereRadius,
        )
        cachedSphereTheta = theta
        cachedSphereFill = nextFill
        cachedSphereRim = nextRim
        return nextFill to nextRim
    }

    private var cachedSatellitePos = Offset.Unspecified
    private var cachedSatelliteVis = Float.NaN
    private var cachedSatelliteStaticBrush: Brush? = null

    fun satelliteBrushAt(pos: Offset, visibility: Float): Brush {
        val existing = cachedSatelliteStaticBrush
        if (existing != null && cachedSatellitePos == pos && cachedSatelliteVis == visibility) {
            return existing
        }
        val a = .55f * visibility
        return Brush.radialGradient(
            0f to lens.pin.starAlpha(a),
            .32f to lens.pin.starAlpha(a * .39f),
            .7f to lens.pin.starAlpha(a * .065f),
            1f to lens.pin.starAlpha(0f),
            center = pos,
            radius = 9f,
        ).also {
            cachedSatellitePos = pos
            cachedSatelliteVis = visibility
            cachedSatelliteStaticBrush = it
        }
    }

    fun orbitBrushesFor(press: Float): Array<Brush?> {
        if (abs(press - cachedOrbitPress) > 0.001f || cachedOrbitPress.isNaN()) {
            cachedOrbitPress = press
            for (i in 0..13) {
                val a = (if (i < 7) 65f + i * 4.1f else 90f + (i - 7) * 2.9f) + press * 3f
                val colors = if (i == 7) orbitMainColors else orbitSubColors
                orbitBrushes[i] = Brush.linearGradient(colors, Offset(-a, 0f), Offset(a, 0f))
            }
        }
        return orbitBrushes
    }
}

/**
 * 星隙。把一束窄亮的尘环投到球体前后，真实遮挡远半环，光源沿切线照亮球缘。
 * 各轨带预存相位、三角表与渐变画刷，Loading 逐帧渲染与拖曳零 Brush 分配、零冗余三角调用。
 */
private class StarGapRing(
    scene: Int,
    private val phase: PageStateKind,
    useGpuBatch: Boolean = true,
) {
    private val random = Random(82019 + scene * 73)
    private val count = 5100
    private val skyCount = 145
    private val haloCount = 1250
    private val sphereRadius = if (phase == PageStateKind.NoResults) 41f else 49f
    private val radii = FloatArray(count)
    private val angles = FloatArray(count)
    private val lifts = FloatArray(count)
    private val powers = FloatArray(count)
    private val ratios = FloatArray(count)
    private val orbitalSpeeds = FloatArray(count)
    private val baseSines = FloatArray(count)
    private val baseCosines = FloatArray(count)
    private val phaseSines = FloatArray(count)
    private val phaseCosines = FloatArray(count)
    private val skyX = FloatArray(skyCount)
    private val skyY = FloatArray(skyCount)
    private val skyRadius = FloatArray(skyCount)
    private val skyIntensity = FloatArray(skyCount)
    private val haloCosU = FloatArray(haloCount)
    private val haloSinU = FloatArray(haloCount)
    private val haloDist = FloatArray(haloCount)
    private val haloIntensity = FloatArray(haloCount)
    private val dust = LedBatch(levels = 10, glowFrom = 8, colors = 3, useGpuBatch = useGpuBatch)
    private var brushCache: StarGapBrushCache? = null
    private val slant = when (phase) {
        PageStateKind.NoResults -> 21f
        PageStateKind.Error -> -23f
        PageStateKind.Offline -> 6f
        else -> -11f
    } + (scene - 3) * .84f
    private val inclination = when (phase) {
        PageStateKind.Empty -> .225f
        PageStateKind.NoResults -> .4f
        PageStateKind.Loading -> .315f
        PageStateKind.Error -> .175f
        else -> .115f
    }

    init {
        for (i in 0 until count) {
            val band = i % 10
            val spread = when (band) {
                0, 1 -> 21f
                2, 3, 4 -> 8f
                else -> 2.65f
            }
            val orbit = when (band) {
                0, 1 -> 96f
                2, 3, 4 -> 84f
                5 -> 68f
                6 -> 111f
                else -> 92f
            }
            radii[i] = orbit + spread * (random.nextFloat() + random.nextFloat() - 1f) * 1.9f
            ratios[i] = 90f / radii[i]
            orbitalSpeeds[i] = ratios[i] * sqrt(ratios[i])
            angles[i] = random.nextFloat() * 6.2831855f
            baseSines[i] = sin(angles[i])
            baseCosines[i] = cos(angles[i])
            lifts[i] = spread * (random.nextFloat() + random.nextFloat() - 1f) * .52f
            val power = random.nextFloat()
            powers[i] = .08f + power * power * .72f + if (i % 36 == 0) .37f else 0f
        }
        for (i in 0 until skyCount) {
            val sx = (angles[i] / 3.1415927f - 1f) * 152f
            val sy = (angles[i + 180] / 3.1415927f - 1f) * 89f
            val softness = 1f - max(abs(sx) / 152f, abs(sy) / 89f)
            skyX[i] = sx
            skyY[i] = sy
            skyRadius[i] = .31f + powers[i] * .72f
            skyIntensity[i] = (powers[i] * sqrt(softness.coerceIn(0f, 1f))).coerceIn(0f, 1f)
        }
        for (i in 0 until haloCount) {
            val u = angles[i] - 3.1415927f
            val cu = cos(u)
            val su = sin(u)
            val edge = powers[i] * powers[i]
            haloCosU[i] = cu
            haloSinU[i] = su
            haloDist[i] = sphereRadius + (.45f - edge) * (if (i % 4 == 0) 12f else 4.6f)
            haloIntensity[i] = (.53f + .47f * cu) * (.18f + powers[i + 139])
        }
    }

    private fun resolveBrushCache(p: StarGapLens): StarGapBrushCache {
        val current = brushCache
        if (current != null && current.lens == p) return current
        return StarGapBrushCache(p, phase, sphereRadius, skyX, skyY, skyIntensity).also { brushCache = it }
    }

    fun draw(scope: DrawScope, p: StarGapLens, t: Float, press: Float, tilt: Offset) = with(scope) {
        val cache = resolveBrushCache(p)
        val open = (inclination + tilt.y * .16f + press * .07f).coerceIn(.08f, .58f)
        val radius = sphereRadius
        val light = cache.light
        val stars = cache.stars
        val rot = slant + tilt.x * 10f
        val sky = cache.sky
        val flare = cache.flare
        val hasTilt = tilt != Offset.Zero
        for (i in 0 until skyCount) {
            val parallax = 2f + powers[i] * 5f
            val dx = tilt.x * parallax
            val dy = tilt.y * parallax
            val px = skyX[i] + dx
            val py = skyY[i] + dy
            val intensity = skyIntensity[i]
            if (i % 18 == 0 && intensity > 0f) {
                if (hasTilt) {
                    withTransform({ translate(dx, dy) }) {
                        drawCircle(cache.skyGlowBrushes[i / 18], 3.9f, Offset(skyX[i], skyY[i]))
                    }
                } else {
                    drawCircle(cache.skyGlowBrushes[i / 18], 3.9f, Offset(px, py))
                }
            }
            drawCircle(sky.starAlpha(intensity), skyRadius[i], Offset(px, py))
        }
        withTransform({
            translate(tilt.x * 5f, tilt.y * 4f)
            rotate(rot, Offset.Zero)
        }) {
            drawCircle(cache.centerGlowBrush, 92f, Offset.Zero)
            // 静态帧直接复用预计算 sin/cos；Loading/交互帧经 2048 档插值表一次性求值供前后半环共用。
            val sines: FloatArray
            val cosines: FloatArray
            if (t == 0f && press == 0f) {
                sines = baseSines
                cosines = baseCosines
            } else {
                val tScale = t * .69f
                val pScale = press * .18f
                for (i in 0 until count) {
                    val az = angles[i] + tScale * orbitalSpeeds[i] + pScale * ratios[i]
                    StarGapTrigLut.fillSinCos(az, phaseSines, phaseCosines, i)
                }
                sines = phaseSines
                cosines = phaseCosines
            }
            val orbitBrushes = cache.orbitBrushesFor(press)
            fun orbit(front: Boolean) {
                val start = if (front) 0f else 180f
                val trim = when (phase) {
                    PageStateKind.Error -> 14f
                    PageStateKind.Offline -> 29f
                    else -> 0f
                }
                for (i in 0..13) {
                    val a = (if (i < 7) 65f + i * 4.1f else 90f + (i - 7) * 2.9f) + press * 3f
                    val b = a * open
                    val stroke = if (i == 7) cache.orbitMainStroke else cache.orbitThinStroke
                    drawArc(
                        orbitBrushes[i]!!,
                        start + trim,
                        180f - 2 * trim,
                        false,
                        Offset(-a, -b),
                        Size(2f * a, 2f * b),
                        style = stroke,
                    )
                }
                dust.reset()
                for (i in 0 until count) {
                    val v = sines[i]
                    if (front != (v >= 0f)) continue
                    if (phase == PageStateKind.Offline && abs(v) < .49f || phase == PageStateKind.Error && abs(v) < .24f) continue
                    val radius3d = radii[i] + press * 3f
                    val x = cosines[i] * radius3d
                    val z = v * radius3d
                    val point = .69f + powers[i] * .48f + v * .13f
                    val y = z * open + lifts[i] * (1f + press * .48f)
                    val tone = if (i % 43 == 0) 2 else if (i % 4 == 0) 1 else 0
                    val power = powers[i] * (if (front) 1f else .86f)
                    dust.dot(tone, power, x, y, point, point * 3.7f)
                }
                drawIntoCanvas { dust.draw(it, stars, p.dark, blur = 1.68f, whitenFrom = 7, glowAlpha = .53f) }
            }
            orbit(false)
            val theta = when (phase) {
                PageStateKind.Empty -> -2.23f
                PageStateKind.NoResults -> -.85f
                PageStateKind.Loading -> -1.6f + t * 1.84f
                PageStateKind.Error -> -.46f
                else -> -2.41f
            } + tilt.x * .92f + press * .21f
            val cosTheta = cos(theta)
            val sinTheta = sin(theta)
            val thetaDeg = theta * 57.29578f
            val focus = Offset(cosTheta * radius, sinTheta * radius)
            val staticPose = t == 0f && press == 0f && tilt == Offset.Zero
            val focusBrushes = if (staticPose) cache.focusBrushesAt(theta, focus) else null
            if (focusBrushes != null) {
                drawCircle(focusBrushes[0], 44f, focus)
            } else {
                withTransform({ translate(focus.x, focus.y) }) {
                    drawCircle(cache.focusOuterGlowBrush, 44f, Offset.Zero)
                }
            }
            val (sphereFillBrush, sphereRimBrush) = cache.sphereBrushesFor(theta, focus)
            drawCircle(sphereFillBrush, radius, Offset.Zero)
            drawCircle(sphereRimBrush, radius, Offset.Zero, style = cache.sphereRimStroke)
            // 微粒贴合向光半球：静态帧直接走精确角，动画帧走预计算 (cos u, sin u) 与旋转矩阵零三角调用。
            dust.reset()
            if (staticPose) {
                for (i in 0 until haloCount) {
                    val a = theta + (angles[i] - 3.1415927f)
                    val dist = haloDist[i]
                    dust.dot(if (i % 5 == 0) 1 else 0, haloIntensity[i] * flare, cos(a) * dist, sin(a) * dist, .75f, 2.6f)
                }
            } else {
                for (i in 0 until haloCount) {
                    val cu = haloCosU[i]
                    val su = haloSinU[i]
                    val dist = haloDist[i]
                    val x = (cosTheta * cu - sinTheta * su) * dist
                    val y = (sinTheta * cu + cosTheta * su) * dist
                    dust.dot(if (i % 5 == 0) 1 else 0, haloIntensity[i] * flare, x, y, .75f, 2.6f)
                }
            }
            drawIntoCanvas { dust.draw(it, stars, p.dark, blur = 1.15f, whitenFrom = 7, glowAlpha = .27f) }
            orbit(true)
            if (focusBrushes != null) {
                rotate(thetaDeg + 90f, focus) {
                    drawCircle(focusBrushes[1], 22f, focus)
                    drawCircle(focusBrushes[2], 8f, focus)
                    for (i in 0..2) {
                        val span = if (i == 0) 27f else 8f
                        val spikeBrush = if (i == 0) focusBrushes[3] else focusBrushes[4]
                        rotate(60f * i, focus) {
                            drawLine(spikeBrush, focus - Offset(span, 0f), focus + Offset(span, 0f), .8f)
                        }
                    }
                    drawCircle(InfinityPureWhite.starAlpha(flare), 1.62f, focus)
                }
            } else {
                withTransform({
                    translate(focus.x, focus.y)
                    rotate(thetaDeg + 90f, Offset.Zero)
                }) {
                    if (press > 0.001f) {
                        val glowScale = (22f + press * 7f) / 22f
                        withTransform({ scale(glowScale, glowScale, Offset.Zero) }) {
                            drawCircle(cache.focusInnerGlow22Brush, 22f, Offset.Zero)
                        }
                    } else {
                        drawCircle(cache.focusInnerGlow22Brush, 22f, Offset.Zero)
                    }
                    drawCircle(cache.focusCoreGlow8Brush, 8f, Offset.Zero)
                    for (i in 0..2) {
                        val span = if (i == 0) 27f else 8f
                        val spikeBrush = if (i == 0) cache.spikeLongBrush else cache.spikeShortBrush
                        rotate(60f * i, Offset.Zero) {
                            drawLine(spikeBrush, Offset(-span, 0f), Offset(span, 0f), .8f)
                        }
                    }
                    drawCircle(InfinityPureWhite.starAlpha(flare), 1.62f, Offset.Zero)
                }
            }
            // 星伴沿自身轨道掠过，轨迹只传达运动方向，不映射完成量。
            val satellite = Offset(cos(theta + 2.6f) * 118f, sin(theta + 2.6f) * (open + .075f) * 118f)
            val visibility = if (satellite.y > 0f) 1f else ((satellite.getDistance() - radius) / 6f).coerceIn(0f, 1f)
            if (visibility > 0f) {
                if (staticPose) {
                    drawCircle(cache.satelliteBrushAt(satellite, visibility), 9f, satellite)
                } else {
                    withTransform({ translate(satellite.x, satellite.y) }) {
                        drawCircle(cache.satelliteGlowBrush, 9f, Offset.Zero, alpha = visibility)
                    }
                }
                drawCircle(p.pin.starAlpha(visibility), 1.93f, satellite)
                drawCircle(light.starAlpha(visibility), .77f, satellite - Offset(.44f, .56f))
            }
        }
    }
}
