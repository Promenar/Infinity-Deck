package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.ClassicSurfaces
import com.promenar.infinity.ui.theme.DeckSurfaces
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.ui.common.motion.APPROVAL_MOTION_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.breath
import com.promenar.infinity.ui.common.motion.evenBlink
import com.promenar.infinity.ui.common.motion.motionThrottleDelayMs
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.motion.slowBlink
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** 输入框浮岛的圆角；描边、光晕与外壳共用。等于发送键半径加 [ComposerToolbarInset]，外圈与发送键同心。 */
internal val ComposerIslandCorner = 28.dp

/** 工具行距浮岛左、右、底边的留白。 */
internal val ComposerToolbarInset = 8.dp

/** 光带绕浮岛一圈的时长；描边与光晕共用同一角度，始终同步。 */
internal const val ComposerGlowPeriodSeconds = 2.8f

/**
 * 浮岛材质。
 * 熏黑透视玻璃（[ComposerSurfaceStyle.FROSTED]）：容器透明，由 [ComposerIslandSurface] 先画模糊背景并叠 [frostedTint]
 * （深色沉降为近纯黑熏黑半透，浅色保留纯净冷白磨砂），上沿辅以 1px 受光内高光与轮廓细描边；生成态在玻璃内叠加点阵屏柔光散射。
 * 环境光（[ComposerSurfaceStyle.AMBIENT]）：无模糊省电实底（深色取主题熏黑实底 token，浅色纯白），内部靠点阵柔光与高光区分层次。
 */
internal data class ComposerIslandMaterial(
    val container: Color,
    val border: BorderStroke,
    val topHighlight: Color?,
    /** 工具行胶囊（模型名、推理档位）的填充色，比浮岛底色高一级。 */
    val chip: Color,
    /** 毛玻璃叠在模糊背景上的半透明色；实色材质为 null。 */
    val frostedTint: Color? = null,
)

internal fun resolveComposerIslandMaterial(
    scheme: androidx.compose.material3.ColorScheme,
    dark: Boolean,
    surface: ComposerSurfaceStyle,
    layered: Boolean,
    surfaces: DeckSurfaces = ClassicSurfaces,
): ComposerIslandMaterial {
    fun rim(color: Color, alpha: Float) = BorderStroke(1.dp, color.copy(alpha = alpha))
    if (surface == ComposerSurfaceStyle.FROSTED) {
        return if (dark) {
            ComposerIslandMaterial(
                container = Color.Transparent,
                border = rim(InfinityPureWhite, 0.12f),
                topHighlight = InfinityPureWhite.copy(alpha = 0.14f),
                chip = InfinityPureWhite.copy(alpha = 0.06f),
                frostedTint = surfaces.glassTint.copy(alpha = 0.78f),
            )
        } else {
            ComposerIslandMaterial(
                container = Color.Transparent,
                border = rim(scheme.outlineVariant, 0.45f),
                topHighlight = InfinityPureWhite.copy(alpha = 0.92f),
                chip = scheme.onSurface.copy(alpha = 0.05f),
                frostedTint = surfaces.lightGlassTint.copy(alpha = 0.78f),
            )
        }
    }
    if (layered) {
        return if (dark) {
            ComposerIslandMaterial(
                container = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                topHighlight = scheme.onSurface.copy(alpha = 0.12f),
                chip = scheme.surfaceContainerHighest,
            )
        } else {
            ComposerIslandMaterial(
                container = scheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                topHighlight = null,
                chip = scheme.surfaceContainerLowest,
            )
        }
    }
    return if (dark) {
        ComposerIslandMaterial(
            container = surfaces.solidContainer,
            border = rim(InfinityPureWhite, 0.13f),
            topHighlight = InfinityPureWhite.copy(alpha = 0.14f),
            chip = surfaces.solidChip,
        )
    } else {
        ComposerIslandMaterial(
            container = scheme.surfaceContainerLowest,
            border = rim(scheme.outlineVariant, 0.56f),
            topHighlight = null,
            chip = scheme.surfaceContainerLow,
        )
    }
}

@Composable
internal fun composerIslandMaterial(): ComposerIslandMaterial = resolveComposerIslandMaterial(
    surfaces = LocalDeckSurfaces.current,
    scheme = MaterialTheme.colorScheme,
    dark = MaterialTheme.infinityDomainColors.isDark,
    surface = LocalInfinityMotionStyles.current.surface,
    layered = LocalComposerIslandStyle.current.layered,
)

/** 光带两端颜色：深色直接用主色与第三色；浅色主题的主色偏深，提亮并加饱和后才像“发光”。 */
@Composable
internal fun composerGlowColors(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return if (MaterialTheme.infinityDomainColors.isDark) {
        scheme.primary to scheme.tertiary
    } else {
        vividAccent(scheme.primary) to vividAccent(scheme.tertiary)
    }
}

/** 在 HSV 空间把颜色推到至少 0.75 饱和、0.95 明度，色相不变；灰色保持灰色。 */
internal fun vividAccent(color: Color): Color {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC
    if (delta < 1e-4f) return Color(maxOf(maxC, 0.95f), maxOf(maxC, 0.95f), maxOf(maxC, 0.95f), color.alpha)
    val hue = when (maxC) {
        r -> 60f * (((g - b) / delta).mod(6f))
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    val saturation = max(delta / maxC, 0.75f)
    val value = max(maxC, 0.95f)
    return Color.hsv(hue, saturation, value, color.alpha)
}

/** SweepGradient 的 0° 在 3 点钟方向，光带角度以 12 点钟为 0°，两者相差 90°。 */
internal fun sweepRotationForHead(headDegrees: Float): Float = headDegrees - 90f

internal fun advanceGlowAngle(angle: Float, deltaSeconds: Float, periodSeconds: Float = ComposerGlowPeriodSeconds): Float =
    (angle + deltaSeconds * 360f / periodSeconds).mod(360f)

/**
 * 极光光带头部的角速度（度/秒）：首字前 6 秒一圈；流式时随速率加快，满速约 1.9 秒一圈；其余阶段光带停下。
 * 阶段交叉淡入淡出时按权重混合，光带不会跳位。
 */
internal fun auroraHeadSpeed(motion: GenerationMotion, act: Float): Float =
    motion.weight(GenerationMotionPhase.WAIT) * 60f +
        motion.weight(GenerationMotionPhase.STREAM) * (360f / ComposerGlowPeriodSeconds) * (0.5f + act)

/** 光效的动画状态：只在绘制阶段读取，变化时只重绘不重组。随速率累积的相位与时间一同逐帧推进。 */
@Stable
internal class ComposerGlowState {
    var headDegrees by mutableFloatStateOf(0f)
    var timeSeconds by mutableFloatStateOf(0f)
    val generating = Animatable(0f)
    val error = Animatable(0f)
    /** 当前流式强度 0..1。 */
    var act = 0f
    /** 潮汐呼吸在流式阶段的呼吸相位（圈数）。 */
    var breathPhase = 0f
    /** 底沿数据流的流动时间。 */
    var stripPhase = 0f
    /** 扫光点阵在流式阶段的扫光相位（圈数）。 */
    var sweepPhase = 0f
    /** 扫光点阵流式阶段的强度：[act] 按 [SweepGridSpec.RateExponent] 次方映射。 */
    var sweepLevel = 0f
    /** 扫光点阵写入头的位置（格），平滑追赶已到达 Token 数乘 [SweepGridSpec.CellsPerToken]。 */
    var writeHead = 0f
    /** 输入区在浮岛里的上沿（像素）；运行坞等顶层内容在它之上，灯珠墙类样式只铺到这里以下。 */
    var lightsTop by mutableFloatStateOf(0f)
    /** 浮岛左上角在根布局里的位置（像素）。 */
    var islandOriginInRoot by mutableStateOf(Offset.Zero)
    /** 运行坞点阵屏中心在根布局里的位置（像素）；没有点阵屏时为 [Offset.Unspecified]。 */
    var scopeCenterInRoot by mutableStateOf(Offset.Unspecified)

    /** 运行坞点阵屏中心在浮岛里的位置；没有点阵屏时为 [Offset.Unspecified]。 */
    val scopeCenter: Offset
        get() = scopeCenterInRoot.takeIf { it.isSpecified }?.minus(islandOriginInRoot) ?: Offset.Unspecified

    fun advance(delta: Float, motion: GenerationMotion) {
        timeSeconds += delta
        act = motion.act(timeSeconds)
        sweepLevel = sweepRateLevel(act)
        headDegrees = (headDegrees + delta * auroraHeadSpeed(motion, act)).mod(360f)
        breathPhase += delta * (0.6f + 1.4f * act) / 2.6f
        stripPhase += delta * (0.4f + act)
        sweepPhase += delta * (0.5f + sweepLevel) / 2.4f
        val target = motion.writtenTokens(timeSeconds) * SweepGridSpec.CellsPerToken
        // 新一轮从头累计时直接回到起点；否则按时间常数追上，一批字到达时写入头平滑前进。
        writeHead = if (target < writeHead) target else writeHead + (target - writeHead) * (1 - exp(-delta / SweepGridSpec.HeadEaseSeconds))
    }
}

/** 当前浮岛的光效状态；运行坞点阵屏从这里取生成进度与时钟，并回报自己的位置。浮岛之外为 null。 */
internal val LocalComposerGlow = staticCompositionLocalOf<ComposerGlowState?> { null }

/** 计算浮岛光效独立驱动时的帧间真实休眠毫秒数：审批稳态或预览下限均走 ~30fps 节流，流式/思考/工具保持流畅。 */
internal fun composerGlowThrottleDelayMs(
    motion: GenerationMotion,
    minFrameIntervalNanos: Long = 0L,
): Long {
    val approvalInterval = if (motion.isSteadyApproval()) APPROVAL_MOTION_FRAME_INTERVAL_NANOS else 0L
    return motionThrottleDelayMs(maxOf(minFrameIntervalNanos, approvalInterval))
}

/**
 * 生成中光效淡入并按当前生成阶段（[LocalGenerationMotion]）变化，结束后淡出；进入错误状态时整圈泛红后退去。
 * [generating] 在等待审批时也应为 true，浮岛保持第三色慢闪。系统关闭动画或静态预览时不推进，光带停在右上方。
 * 当外层 [LocalGenerationMotion] 已在驱动时钟时直接复用其单条帧循环，避免与主循环、预览循环并行空转。
 */
@Composable
internal fun rememberComposerGlowState(
    generating: Boolean,
    error: Boolean,
    minFrameIntervalNanos: Long = 0L,
): ComposerGlowState {
    val state = remember { ComposerGlowState().apply { headDegrees = 30f } }
    val motion = LocalGenerationMotion.current
    val animate = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val frameActive = animate && LocalWorkspaceVisible.current && !LocalMotionPaused.current
    LaunchedEffect(generating, frameActive) {
        val target = if (generating) 1f else 0f
        if (frameActive) state.generating.animateTo(target, tween(if (generating) 400 else 600)) else state.generating.snapTo(target)
    }
    val activeError = error && !generating
    var errorPulseConsumed by remember { mutableStateOf(false) }
    LaunchedEffect(activeError, frameActive) {
        if (!activeError) {
            errorPulseConsumed = false
            runComposerErrorGlowEffect(
                errorLevel = state.error,
                activeError = false,
                animate = frameActive,
            )
            return@LaunchedEffect
        }
        if (!frameActive) {
            // 离屏或动效暂停时立即归零并消费本次脉冲，避免切回前台或关闭遮罩时反复重播错误泛红。
            errorPulseConsumed = true
            if (state.error.value != 0f) state.error.snapTo(0f)
            return@LaunchedEffect
        }
        if (!errorPulseConsumed) {
            errorPulseConsumed = true
            runComposerErrorGlowEffect(
                errorLevel = state.error,
                activeError = true,
                animate = true,
            )
        }
    }
    LaunchedEffect(frameActive, motion, minFrameIntervalNanos) {
        if (!frameActive) {
            state.act = motion.act(0.37f)
            state.sweepLevel = sweepRateLevel(state.act)
            return@LaunchedEffect
        }
        // 只在光效可见且工作区位于前台未暂停时推进；外层已有主驱动时挂载单循环回调，否则按阶段节流自驱。
        snapshotFlow { (state.generating.value > 0f || state.error.value > 0f) to motion.isClockDriven }
            .distinctUntilChanged()
            .collectLatest { (visible, externalDriven) ->
                if (!visible) return@collectLatest
                if (externalDriven) {
                    val listener: (Float, GenerationMotion) -> Unit = { dt, m -> state.advance(dt, m) }
                    motion.addStepListener(listener)
                    try {
                        awaitCancellation()
                    } finally {
                        motion.removeStepListener(listener)
                    }
                } else {
                    var last = withInfiniteAnimationFrameNanos { it }
                    while (true) {
                        val throttleMs = composerGlowThrottleDelayMs(motion, minFrameIntervalNanos)
                        if (throttleMs > 0L) delay(throttleMs)
                        withInfiniteAnimationFrameNanos { now ->
                            val elapsed = now - last
                            if (elapsed > 0L) {
                                state.advance((elapsed / 1_000_000_000f).coerceAtMost(0.1f), motion)
                            }
                            last = now
                        }
                    }
                }
            }
    }
    return state
}

/**
 * 驱动浮岛错误红光：进入错误态时拉满并在 2.2 秒内自然淡出；
 * 若在淡出中途用户打字、重试或开启新一轮生成（[activeError] 变为 false），必须平滑回落到 0，
 * 避免旧淡出协程被取消后残留红光长期卡在界面上；关闭动画时立即归零。
 */
internal suspend fun runComposerErrorGlowEffect(
    errorLevel: Animatable<Float, AnimationVector1D>,
    activeError: Boolean,
    animate: Boolean,
) {
    if (!animate) {
        if (errorLevel.value != 0f) errorLevel.snapTo(0f)
        return
    }
    if (activeError) {
        errorLevel.snapTo(1f)
        errorLevel.animateTo(0f, tween(2_200, easing = LinearEasing))
    } else if (errorLevel.value > 0f) {
        errorLevel.animateTo(0f, tween(220, easing = LinearEasing))
    }
}

/**
 * 浮岛外圈光效：按外观设置的样式与当前生成阶段（[LocalGenerationMotion]）绘制，阶段切换时交叉淡入淡出。
 * 极光环行：首字前主色光带 6 秒一圈慢转、光晕减半；流式时转速与亮度随速率增加（Android 13 起光晕用 AGSL）；
 * 工具执行时光带停下、整圈换第三色呼吸；等待审批时整圈第三色慢闪；重试时只剩一圈暗描边等间隔闪。
 * 潮汐呼吸画随各阶段节奏扩散的外圈光晕与渐变描边；灯语样式只留一圈按阶段换色的描边，灯效由 [ComposerIslandLights] 画在浮岛内。
 * 出错时所有样式都整圈泛红。光晕画在浮岛自身边界之外，因此本修饰符须放在裁剪与背景之前。
 * 材质（[ComposerSurfaceStyle]）：毛玻璃整体减弱到 [FrostedGlowScale]；环境光不画任何超出浮岛边界的光晕，
 * 只留贴边描边，柔光、出错的泛色由 [ComposerIslandSurface] 画在浮岛内部。
 */
@Composable
internal fun Modifier.composerIslandGlow(
    state: ComposerGlowState,
    topHighlight: Color?,
    corner: Dp = LocalComposerIslandStyle.current.corner,
): Modifier {
    val (colorA, colorB) = composerGlowColors()
    val style = LocalInfinityMotionStyles.current.composer
    val surface = LocalInfinityMotionStyles.current.surface
    val islandStyle = LocalComposerIslandStyle.current
    val haloScale = islandStyle.outerHaloScale
    val outerHalo = surface != ComposerSurfaceStyle.AMBIENT && haloScale > 0f
    val glowScale = if (surface == ComposerSurfaceStyle.FROSTED) FrostedGlowScale else 1f
    val motion = LocalGenerationMotion.current
    val palette = rememberMotionPalette()
    val errorColor = MaterialTheme.infinityDomainColors.signalDown
    val dark = MaterialTheme.infinityDomainColors.isDark
    val colorMid = remember(colorA, colorB) { com.promenar.infinity.ui.common.hueMidpoint(colorA, colorB) }
    // 静态预览不跑着色器；Android 12 只保留描边；Desktop 使用纯净多平台 Compose 光晕。
    val inspection = LocalInspectionMode.current
    val outlinePaints = remember(inspection) { ComposerOutlinePaints(inspection) }
    val haloRenderer = rememberComposerHaloRenderer(
        colorA = colorA,
        colorB = colorB,
        errorColor = errorColor,
        dark = dark,
        inspection = inspection,
        outerHalo = outerHalo,
    )
    return this.drawWithCache {
        val cornerPx = corner.toPx()
        val strokePx = islandStyle.glowStroke.toPx()
        val reach = 64.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        // 首字前光带收在主色与两色中间色之间，流式时铺满主色到第三色。
        val auroraSweep = ComposerAuroraSweepCache(center, colorA, colorMid, colorB)
        val highlight = topHighlight?.let {
            Brush.verticalGradient(0f to it, 0.4f to Color.Transparent)
        }
        haloRenderer?.updateGeometry(center, size, cornerPx, density)
        onDrawWithContent {
            val generating = state.generating.value * glowScale
            val error = state.error.value * glowScale
            val time = state.timeSeconds
            val aurora = style == ComposerGlowStyle.AURORA
            val wait = motion.weight(GenerationMotionPhase.WAIT)
            val stream = motion.weight(GenerationMotionPhase.STREAM)
            val tool = motion.weight(GenerationMotionPhase.TOOL)
            val approval = motion.weight(GenerationMotionPhase.APPROVAL)
            val retry = motion.weight(GenerationMotionPhase.RETRY)
            // 环行光晕只属于极光环行的首字前与流式；出错泛红所有样式共用。
            val haloGenerating = if (aurora) generating * (wait * 0.5f + stream * (0.7f + 0.3f * state.act)) * haloScale else 0f
            if (haloRenderer != null && (haloGenerating > 0f || error > 0f)) {
                val arcEnd = if (stream + wait > 0f) lerp(colorB, colorMid, wait / (stream + wait)) else colorB
                with(haloRenderer) {
                    drawHalo(
                        state = state,
                        generating = haloGenerating,
                        error = error * haloScale,
                        arcEnd = arcEnd,
                        reach = reach,
                        cornerPx = cornerPx,
                        paints = outlinePaints,
                    )
                }
            }
            val haloGen = generating * haloScale
            if (outerHalo && aurora && generating > 0f) {
                drawHaloRing(haloGen * tool * (0.12f + 0.45f * breath(time, 1.2f)), 12f, 9f, cornerPx, colorB, colorB, outlinePaints)
                drawHaloRing(haloGen * approval * (0.1f + 0.5f * slowBlink(time)), 12f, 9f, cornerPx, palette.approval, palette.approval, outlinePaints)
            }
            if (outerHalo && style == ComposerGlowStyle.BREATHE && generating > 0f) {
                drawBreatheHalo(haloGen, state, motion, cornerPx, palette, colorA, colorB, outlinePaints)
            }
            drawContent()
            if (highlight != null) {
                drawRoundRect(
                    brush = highlight,
                    topLeft = Offset(strokePx / 2, strokePx / 2),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(cornerPx),
                    style = Stroke(1.dp.toPx()),
                )
            }
            if (generating <= 0f) return@onDrawWithContent
            when (style) {
                ComposerGlowStyle.BREATHE -> drawBreatheStroke(generating, state, motion, cornerPx, palette, colorA, colorB, outlinePaints)
                ComposerGlowStyle.AURORA -> {
                    val rotation = sweepRotationForHead(state.headDegrees)
                    for (pass in 0 until 2) {
                        val alpha = if (pass == 0) wait * 0.7f else stream
                        if (alpha <= 0.004f) continue
                        drawRoundRect(
                            brush = auroraSweep.brush(waitPass = pass == 0, rotationDegrees = rotation),
                            topLeft = Offset(strokePx / 2, strokePx / 2),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(cornerPx - strokePx / 2),
                            style = Stroke(strokePx),
                            alpha = generating * alpha,
                        )
                    }
                    drawEdgeStroke(generating * tool * (0.45f + 0.5f * breath(time, 1.2f)), 2f, cornerPx, colorB, colorB, outlinePaints)
                    drawEdgeStroke(generating * approval * (0.35f + 0.65f * slowBlink(time)), 2f, cornerPx, palette.approval, palette.approval, outlinePaints)
                    drawEdgeStroke(generating * retry * (0.12f + 0.3f * evenBlink(time)), 1.4f, cornerPx, colorA, colorA, outlinePaints)
                }
                // 仅材质光不画描边，生成状态只靠浮岛材质与运行坞点阵屏。
                ComposerGlowStyle.MATERIAL_ONLY -> Unit
                else -> drawPhaseBorder(generating, time, motion, cornerPx, palette, outlinePaints)
            }
        }
    }
}

/** 极光环行扫描渐变缓存：Android 复用原生 SweepGradient + Matrix，Desktop 使用纯 Compose 旋转色标。 */
internal expect class ComposerAuroraSweepCache(
    center: Offset,
    colorA: Color,
    colorMid: Color,
    colorB: Color,
) {
    fun brush(waitPass: Boolean, rotationDegrees: Float): Brush
}

/** 浮岛外圈光晕渲染器：Android API 33+ 走原生 AGSL RuntimeShader，Desktop 走纯净多平台 Compose 光晕。 */
internal expect class ComposerHaloRenderer {
    fun updateGeometry(center: Offset, size: Size, cornerPx: Float, density: Float)
    fun DrawScope.drawHalo(
        state: ComposerGlowState,
        generating: Float,
        error: Float,
        arcEnd: Color,
        reach: Float,
        cornerPx: Float,
        paints: ComposerOutlinePaints,
    )
}

@Composable
internal expect fun rememberComposerHaloRenderer(
    colorA: Color,
    colorB: Color,
    errorColor: Color,
    dark: Boolean,
    inspection: Boolean,
    outerHalo: Boolean,
): ComposerHaloRenderer?

/**
 * 光晕着色器：复用跨平台单一事实源 [com.promenar.infinity.ui.common.motion.ComposerHaloAgslSource]，
 * 确保 Android AGSL 与 macOS SkSL 逐字一致。
 */
internal const val ComposerHaloAgsl = com.promenar.infinity.ui.common.motion.ComposerHaloAgslSource
