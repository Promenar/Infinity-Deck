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
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
        var visible by remember { mutableStateOf(false) }
        val art: @Composable () -> Unit = {
            Box(
                Modifier.size(artHeight * 1.65f, artHeight).clipToBounds()
                    .onGloballyPositioned { visible = !it.boundsInWindow().isEmpty },
                contentAlignment = Alignment.Center,
            ) {
                key(scene, kind) { StarGap(scene, kind, animated && visible) }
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
    val clock = if (loading) rememberMotionClock(running = active, minFrameIntervalNanos = 33_333_333L) else null
    val ring = remember(scene, phase) { StarGapRing(scene.seed, phase) }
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

private fun DrawScope.starGlow(center: Offset, radius: Float, tone: Color, alpha: Float) {
    drawCircle(
        Brush.radialGradient(
            0f to tone.starAlpha(alpha), .32f to tone.starAlpha(alpha * .39f),
            .7f to tone.starAlpha(alpha * .065f), 1f to tone.starAlpha(0f), center = center, radius = radius,
        ),
        radius, center,
    )
}

/**
 * 星隙。把一束窄亮的尘环投到球体前后，真实遮挡远半环，光源沿切线照亮球缘。
 * 各轨带预存相位和半径，拖曳只改变法线、星芒位置与少量近景视差，不重撒粒子。
 */
private class StarGapRing(scene: Int, private val phase: PageStateKind) {
    private val random = Random(82019 + scene * 73)
    private val count = 5100
    private val radii = FloatArray(count)
    private val angles = FloatArray(count)
    private val lifts = FloatArray(count)
    private val powers = FloatArray(count)
    private val ratios = FloatArray(count)
    private val orbitalSpeeds = FloatArray(count)
    private val phaseSines = FloatArray(count)
    private val phaseCosines = FloatArray(count)
    private val dust = LedBatch(levels = 10, glowFrom = 8, colors = 3)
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
            lifts[i] = spread * (random.nextFloat() + random.nextFloat() - 1f) * .52f
            val power = random.nextFloat()
            powers[i] = .08f + power * power * .72f + if (i % 36 == 0) .37f else 0f
        }
    }

    fun draw(scope: DrawScope, p: StarGapLens, t: Float, press: Float, tilt: Offset) = with(scope) {
        val open = (inclination + tilt.y * .16f + press * .07f).coerceIn(.08f, .58f)
        val radius = if (phase == PageStateKind.NoResults) 41f else 49f
        val shade = lerp(InfinityPureBlack, p.accent, if (p.dark) .06f else .29f)
        val light = lerp(p.accent, InfinityPureWhite, .81f)
        val stars = listOf(p.accent, p.secondary, if (p.dark) p.hot else p.pin)
        val rot = slant + tilt.x * 10f
        val sky = if (p.dark) p.hot else p.accent
        for (i in 0 until 145) {
            val sx = (angles[i] / 3.1415927f - 1f) * 152f
            val sy = (angles[i + 180] / 3.1415927f - 1f) * 89f
            val pos = Offset(sx, sy) + tilt * (2f + powers[i] * 5f)
            val softness = 1f - max(abs(sx) / 152f, abs(sy) / 89f)
            val intensity = powers[i] * sqrt(softness.coerceIn(0f, 1f))
            if (i % 18 == 0) starGlow(pos, 3.9f, p.accent, intensity)
            drawCircle(sky.starAlpha(intensity), .31f + powers[i] * .72f, pos)
        }
        withTransform({
            translate(tilt.x * 5f, tilt.y * 4f)
            rotate(rot, Offset.Zero)
        }) {
            starGlow(Offset.Zero, 92f, p.accent, if (p.dark) .43f else .24f)
            // 前后半环共用投影，静态帧和触摸帧均复用粒子缓冲。
            for (i in 0 until count) {
                val az = angles[i] + t * .69f * orbitalSpeeds[i] + press * ratios[i] * .18f
                phaseSines[i] = sin(az)
                phaseCosines[i] = cos(az)
            }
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
                    val width = if (i == 7) 1f else .55f
                    drawArc(
                        Brush.linearGradient(
                            listOf(p.accent.starAlpha(.08f), sky.starAlpha(if (i == 7) .61f else .26f), p.secondary.starAlpha(.16f)),
                            Offset(-a, 0f), Offset(a, 0f),
                        ), start + trim, 180f - 2 * trim, false,
                        Offset(-a, -b), Size(2f * a, 2f * b), style = Stroke(width),
                    )
                }
                dust.reset()
                for (i in 0 until count) {
                    val v = phaseSines[i]
                    if (front != (v >= 0f)) continue
                    if (phase == PageStateKind.Offline && abs(v) < .49f || phase == PageStateKind.Error && abs(v) < .24f) continue
                    val radius3d = radii[i] + press * 3f
                    val x = phaseCosines[i] * radius3d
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
            val axis = Offset(cos(theta), sin(theta))
            val focus = axis * radius
            val opposite = -focus * .17f
            val flare = if (phase == PageStateKind.Offline) .52f else 1f
            starGlow(focus, 44f, p.accent, .68f * flare)
            drawCircle(
                Brush.radialGradient(
                    0f to shade, .65f to lerp(shade, p.secondary, .055f),
                    .88f to lerp(shade, p.accent, .16f),
                    .96f to lerp(shade, p.accent, .43f * flare),
                    1f to lerp(shade, light, .91f * flare),
                    center = opposite, radius = radius * 1.17f,
                ), radius, Offset.Zero,
            )
            drawCircle(
                Brush.radialGradient(
                    0f to light.starAlpha(flare), .26f to p.accent.starAlpha(.95f * flare),
                    .74f to p.secondary.starAlpha(.16f), 1f to p.accent.starAlpha(.31f),
                    center = focus, radius = 2f * radius,
                ),
                radius, Offset.Zero, style = Stroke(1.26f),
            )
            // 微粒贴合向光半球，明暗交界逐渐散开。
            dust.reset()
            for (i in 0 until 1250) {
                val u = angles[i] - 3.1415927f
                val a = theta + u
                val edge = powers[i] * powers[i]
                val dist = radius + (.45f - edge) * (if (i % 4 == 0) 12f else 4.6f)
                val intensity = (.53f + .47f * cos(u)) * (.18f + powers[i + 139])
                dust.dot(if (i % 5 == 0) 1 else 0, intensity * flare, cos(a) * dist, sin(a) * dist, .75f, 2.6f)
            }
            drawIntoCanvas { dust.draw(it, stars, p.dark, blur = 1.15f, whitenFrom = 7, glowAlpha = .27f) }
            orbit(true)
            rotate(theta * 57.29578f + 90f, focus) {
                starGlow(focus, 22f + press * 7f, p.accent, .77f * flare)
                starGlow(focus, 8f, light, .95f * flare)
                for (i in 0..2) {
                    val span = if (i == 0) 27f else 8f
                    rotate(60f * i, focus) {
                        val start = focus - Offset(span, 0f)
                        val end = focus + Offset(span, 0f)
                        drawLine(
                            Brush.linearGradient(listOf(light.starAlpha(0f), light.starAlpha(.83f * flare), light.starAlpha(0f)), start, end),
                            start, end, .8f,
                        )
                    }
                }
                drawCircle(InfinityPureWhite.starAlpha(flare), 1.62f, focus)
            }
            // 星伴沿自身轨道掠过，轨迹只传达运动方向，不映射完成量。
            val satellite = Offset(cos(theta + 2.6f) * 118f, sin(theta + 2.6f) * (open + .075f) * 118f)
            val visibility = if (satellite.y > 0f) 1f else ((satellite.getDistance() - radius) / 6f).coerceIn(0f, 1f)
            if (visibility > 0f) {
                starGlow(satellite, 9f, p.pin, .55f * visibility)
                drawCircle(p.pin.starAlpha(visibility), 1.93f, satellite)
                drawCircle(light.starAlpha(visibility), .77f, satellite - Offset(.44f, .56f))
            }
        }
    }
}
