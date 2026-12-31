package com.promenar.infinity.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.platformBlurEffect
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_progress_running
import com.promenar.infinity.resources.motion_preview_backdrop
import com.promenar.infinity.resources.motion_preview_placeholder
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.MOTION_PREVIEW_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.common.motion.breath
import com.promenar.infinity.ui.common.motion.clamp01
import com.promenar.infinity.ui.common.motion.evenBlink
import com.promenar.infinity.ui.common.motion.fract
import com.promenar.infinity.ui.common.motion.heartbeat
import com.promenar.infinity.ui.common.motion.motionThrottleDelayMs
import com.promenar.infinity.ui.common.motion.pingPong
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.motion.slowBlink
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val STATIC_PREVIEW_TIME_SECONDS = 0.65f
private val PREVIEW_CORNER_RADIUS = 24.dp

/** 判定桌面端浮岛流光预览是否应申请动画帧；仅在前台可见、视口内、未暂停且允许动效时运行，杜绝后台与滚出视口空转。 */
internal fun shouldRunMotionComposerPreview(
    generating: Boolean,
    animationsEnabled: Boolean,
    reduceMotion: Boolean,
    workspaceVisible: Boolean,
    motionPaused: Boolean,
    viewportVisible: Boolean = true,
): Boolean = generating && animationsEnabled && !reduceMotion && workspaceVisible && !motionPaused && viewportVisible

/**
 * 桌面端浮岛样式预览：纯跨端 Compose 实现，为 6 种流光样式提供实时动画与独立视觉特征，
 * 响应 `rememberAnimationsEnabled()` / `LocalDesktopReduceMotion` / `LocalWorkspaceVisible` / `LocalMotionPaused` 及视口可见性，
 * 并在毛玻璃材质下反映光效浸润开关。动画时钟仅在 `Canvas` 绘制期读取，杜绝组合阶段逐帧重组。
 */
@Composable
internal actual fun MotionComposerPreview(
    style: ComposerGlowStyle,
    generating: Boolean,
    showRunDockScope: Boolean,
) {
    val styles = LocalInfinityMotionStyles.current.copy(
        composer = style,
        runDockScope = showRunDockScope && LocalInfinityMotionStyles.current.runDockScope,
    )
    var viewportVisible by remember { mutableStateOf(true) }
    val shouldAnimate = shouldRunMotionComposerPreview(
        generating = generating,
        animationsEnabled = rememberAnimationsEnabled(),
        reduceMotion = LocalDesktopReduceMotion.current,
        workspaceVisible = LocalWorkspaceVisible.current,
        motionPaused = LocalMotionPaused.current,
        viewportVisible = viewportVisible,
    )
    val palette = rememberMotionPalette()
    val scheme = MaterialTheme.colorScheme
    val frosted = styles.surface == ComposerSurfaceStyle.FROSTED
    val infiltration = frosted && styles.glassLightInfiltration
    val motion = LocalGenerationMotion.current
    val phase = motion.displayed ?: GenerationMotionPhase.STREAM
    val phaseState = rememberUpdatedState(phase)
    val targetAccent = palette.phaseAccent(phase)
    val accentState = if (shouldAnimate) {
        animateColorAsState(
            targetValue = targetAccent,
            animationSpec = tween(InfinityMotion.DurationMedium, easing = LinearEasing),
            label = "输入框预览阶段光色",
        )
    } else {
        rememberUpdatedState(targetAccent)
    }

    // 动画时钟状态仅传入 Canvas 绘制期读取，禁止在组合阶段解包，彻底消除 120Hz 全量重组。
    val timeState = remember(style, generating, shouldAnimate) {
        mutableFloatStateOf(STATIC_PREVIEW_TIME_SECONDS)
    }
    val externalDriven = motion.isClockDriven
    LaunchedEffect(style, shouldAnimate, motion, externalDriven) {
        if (!shouldAnimate) {
            timeState.floatValue = STATIC_PREVIEW_TIME_SECONDS
            return@LaunchedEffect
        }
        if (externalDriven) {
            // 复用外层 30fps 演示时钟单条循环，不再额外起第二条协程。
            val listener: (Float, GenerationMotion) -> Unit = { dt, _ ->
                timeState.floatValue += dt
            }
            motion.addStepListener(listener)
            try {
                awaitCancellation()
            } finally {
                motion.removeStepListener(listener)
            }
        } else {
            val delayMs = motionThrottleDelayMs(MOTION_PREVIEW_FRAME_INTERVAL_NANOS)
            var last = withInfiniteAnimationFrameNanos { it }
            while (true) {
                if (delayMs > 0L) delay(delayMs)
                withInfiniteAnimationFrameNanos { now ->
                    val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    if (dt > 0f) timeState.floatValue += dt
                    last = now
                }
            }
        }
    }

    val containerColor = when {
        !frosted -> scheme.surfaceContainerHigh
        infiltration -> scheme.surfaceContainerHigh.copy(alpha = 0.66f)
        else -> scheme.surfaceContainerHigh.copy(alpha = 0.76f)
    }
    val quietBorder = BorderStroke(
        width = 1.dp,
        color = if (infiltration) palette.a.copy(alpha = 0.34f) else scheme.outlineVariant.copy(alpha = 0.65f),
    )

    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .onGloballyPositioned { viewportVisible = !it.boundsInWindow().isEmpty },
    ) {
        Text(
            text = stringResource(Res.string.motion_preview_backdrop),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            modifier = Modifier
                .matchParentSize()
                .then(if (frosted) Modifier.platformBlurEffect(if (infiltration) 8.dp else 6.dp) else Modifier)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        )
        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 18.dp)) {
            if (generating && style != ComposerGlowStyle.MATERIAL_ONLY) {
                Canvas(Modifier.matchParentSize()) {
                    val timeSeconds = timeState.floatValue
                    drawOuterStyleHalo(
                        style = style,
                        timeSeconds = timeSeconds,
                        breatheIntensity = rememberPhaseBreath(phaseState.value, timeSeconds),
                        palette = palette,
                        accent = accentState.value,
                    )
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(PREVIEW_CORNER_RADIUS),
                color = containerColor,
                border = quietBorder,
            ) {
                Box {
                    // 浮岛材质与浸润层：毛玻璃开启光效浸润时沿顶缘与角隅透入柔和折光，关闭时仅保留干净冷玻璃面。
                    Canvas(Modifier.matchParentSize()) {
                        val timeSeconds = timeState.floatValue
                        drawSurfaceInfiltration(
                            frosted = frosted,
                            infiltration = infiltration,
                            generating = generating,
                            style = style,
                            timeSeconds = timeSeconds,
                            breatheIntensity = rememberPhaseBreath(phaseState.value, timeSeconds),
                            palette = palette,
                            accent = accentState.value,
                        )
                    }
                    Column {
                        if (styles.runDockScope) {
                            Row(
                                Modifier.fillMaxWidth().height(44.dp).padding(start = 16.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(Res.string.chat_progress_running),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                CompositionLocalProvider(LocalMotionPaused provides (LocalMotionPaused.current || !viewportVisible)) {
                                    GenerationDots(style = styles.indicator)
                                }
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                        }
                        Box(Modifier.fillMaxWidth().height(88.dp)) {
                            if (generating && style != ComposerGlowStyle.MATERIAL_ONLY) {
                                Canvas(Modifier.matchParentSize()) {
                                    val timeSeconds = timeState.floatValue
                                    drawInnerStyleLights(
                                        style = style,
                                        timeSeconds = timeSeconds,
                                        breatheIntensity = rememberPhaseBreath(phaseState.value, timeSeconds),
                                        palette = palette,
                                        accent = accentState.value,
                                    )
                                }
                            }
                            Text(
                                text = stringResource(Res.string.motion_preview_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, top = 14.dp),
                            )
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 10.dp, bottom = 10.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(scheme.onSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(scheme.surface))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun rememberPhaseBreath(phase: GenerationMotionPhase, timeSeconds: Float): Float = when (phase) {
    GenerationMotionPhase.WAIT -> breath(timeSeconds, 3.6f) * 0.78f
    GenerationMotionPhase.STREAM -> breath(timeSeconds, 2.0f)
    GenerationMotionPhase.TOOL -> min(1f, heartbeat(timeSeconds))
    GenerationMotionPhase.APPROVAL -> slowBlink(timeSeconds) * 0.88f
    GenerationMotionPhase.RETRY -> 0.40f * evenBlink(timeSeconds)
}

private fun sampleCyclicPalette(colors: List<Color>, position: Float): Color {
    val u = fract(position) * colors.size
    val idx = u.toInt().coerceIn(0, colors.lastIndex)
    val next = (idx + 1) % colors.size
    return lerp(colors[idx], colors[next], u - idx)
}

private fun DrawScope.drawOuterStyleHalo(
    style: ComposerGlowStyle,
    timeSeconds: Float,
    breatheIntensity: Float,
    palette: MotionPalette,
    accent: Color,
) {
    if (size.width <= 1f || size.height <= 1f) return
    val corner = PREVIEW_CORNER_RADIUS.toPx()
    when (style) {
        ComposerGlowStyle.AURORA -> {
            // 极光流光：静止圆角外框上用相位连续滚动的环向色带模拟多色光谱流转。
            val phase = fract(timeSeconds * 0.22f)
            val ringColors = listOf(palette.a, palette.mid, accent, palette.hot)
            val sweepColors = List(9) { idx -> sampleCyclicPalette(ringColors, idx / 8f - phase) }
            val sweep = Brush.sweepGradient(colors = sweepColors, center = center)
            drawRoundRect(
                brush = sweep,
                topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                cornerRadius = CornerRadius(corner + 3.dp.toPx()),
                alpha = 0.34f,
                style = Stroke(width = 6.dp.toPx()),
            )
            drawRoundRect(
                brush = sweep,
                cornerRadius = CornerRadius(corner),
                alpha = 0.92f,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        ComposerGlowStyle.BREATHE -> {
            // 潮汐呼吸：均匀外环随阶段节奏起伏缩放，无旋转色带。
            val spread = (2f + 4.5f * breatheIntensity).dp.toPx()
            val haloAlpha = 0.14f + 0.30f * breatheIntensity
            val borderAlpha = 0.35f + 0.55f * breatheIntensity
            val gradient = Brush.linearGradient(listOf(palette.a, accent))
            drawRoundRect(
                brush = gradient,
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + spread * 2f, size.height + spread * 2f),
                cornerRadius = CornerRadius(corner + spread),
                alpha = haloAlpha,
                style = Stroke(width = (3f + 3f * breatheIntensity).dp.toPx()),
            )
            drawRoundRect(
                brush = gradient,
                cornerRadius = CornerRadius(corner),
                alpha = borderAlpha,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        ComposerGlowStyle.MESH -> {
            // 多极流体网格：三极交错漂移的柔和边晕。
            val drift = sin(timeSeconds * 1.4f) * size.width * 0.12f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(palette.a.copy(alpha = 0.45f), palette.mid.copy(alpha = 0.55f), accent.copy(alpha = 0.45f)),
                    startX = drift,
                    endX = size.width + drift,
                ),
                cornerRadius = CornerRadius(corner),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        ComposerGlowStyle.BOTTOM_STRIP -> {
            // 底边灯带：底部向外渗出一道定向柔光，顶侧保持克制。
            val focusX = size.width * (0.16f + 0.68f * pingPong(timeSeconds * 0.42f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.36f), palette.a.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(focusX, size.height),
                    radius = size.width * 0.42f,
                ),
                radius = size.width * 0.42f,
                center = Offset(focusX, size.height),
            )
        }

        ComposerGlowStyle.SWEEP_GRID -> {
            val scanAlpha = 0.25f + 0.35f * breath(timeSeconds, 1.8f)
            drawRoundRect(
                color = palette.a.copy(alpha = scanAlpha),
                cornerRadius = CornerRadius(corner),
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }

        ComposerGlowStyle.MATERIAL_ONLY -> Unit
    }
}

private fun DrawScope.drawSurfaceInfiltration(
    frosted: Boolean,
    infiltration: Boolean,
    generating: Boolean,
    style: ComposerGlowStyle,
    timeSeconds: Float,
    breatheIntensity: Float,
    palette: MotionPalette,
    accent: Color,
) {
    if (size.width <= 1f || size.height <= 1f) return
    val corner = PREVIEW_CORNER_RADIUS.toPx()
    if (frosted) {
        if (infiltration) {
            // 厚玻璃光效浸润：顶缘高光折射 + 左上/右下玻璃内漫散射，开/关对比清晰可辨。
            val shimmerX = size.width * (0.20f + 0.60f * pingPong(timeSeconds * 0.28f))
            val boost = if (generating) 1f else 0.65f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(palette.a.copy(alpha = 0.24f * boost), palette.mid.copy(alpha = 0.08f * boost), Color.Transparent),
                    center = Offset(shimmerX, 0f),
                    radius = size.width * 0.72f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.18f * boost), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.92f),
                    radius = size.width * 0.58f,
                ),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.hot.copy(alpha = 0.42f * boost),
                        palette.a.copy(alpha = 0.14f * boost),
                        Color.Transparent,
                    ),
                ),
                cornerRadius = CornerRadius(corner),
                style = Stroke(width = 1.4.dp.toPx()),
            )
        } else {
            // 关闭浸润：仅保留中性顶缘高光，无彩色玻璃光渗入。
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.outline.copy(alpha = 0.35f), Color.Transparent),
                ),
                cornerRadius = CornerRadius(corner),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    } else if (generating && style != ComposerGlowStyle.MATERIAL_ONLY) {
        // 环境光材质：生成中内部保留温和漫射底光。
        val alpha = 0.06f + 0.07f * breatheIntensity
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(palette.a.copy(alpha = alpha), Color.Transparent),
            ),
        )
    }
}

private fun DrawScope.drawInnerStyleLights(
    style: ComposerGlowStyle,
    timeSeconds: Float,
    breatheIntensity: Float,
    palette: MotionPalette,
    accent: Color,
) {
    if (size.width <= 1f || size.height <= 1f) return
    when (style) {
        ComposerGlowStyle.AURORA -> {
            // 极光：顶部弧形流光带横向漂移。
            val x = size.width * (0.18f + 0.64f * pingPong(timeSeconds * 0.35f))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(palette.a.copy(alpha = 0.22f), palette.mid.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(x, size.height * 0.10f),
                    radius = size.width * 0.62f,
                ),
            )
        }

        ComposerGlowStyle.BREATHE -> {
            // 潮汐呼吸：整块画布随呼吸脉冲轻柔明暗起伏。
            val alpha = 0.04f + 0.16f * breatheIntensity
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(palette.a.copy(alpha = alpha), accent.copy(alpha = alpha * 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.92f),
                    radius = size.width * 0.78f,
                ),
            )
        }

        ComposerGlowStyle.MESH -> {
            // 多极流体网格：三个不同相位与轨道的彩色光团在浮岛内缓慢游走交融。
            val p1 = Offset(
                x = size.width * (0.24f + 0.22f * cos(timeSeconds * 1.15f)),
                y = size.height * (0.35f + 0.28f * sin(timeSeconds * 0.85f)),
            )
            val p2 = Offset(
                x = size.width * (0.72f + 0.20f * sin(timeSeconds * 0.95f)),
                y = size.height * (0.62f + 0.25f * cos(timeSeconds * 1.25f)),
            )
            val p3 = Offset(
                x = size.width * (0.48f + 0.28f * cos(timeSeconds * 0.72f + 1.8f)),
                y = size.height * (0.76f + 0.18f * sin(timeSeconds * 1.10f + 0.9f)),
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(palette.a.copy(alpha = 0.30f), Color.Transparent), p1, size.width * 0.44f),
                radius = size.width * 0.44f,
                center = p1,
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent), p2, size.width * 0.42f),
                radius = size.width * 0.42f,
                center = p2,
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(palette.mid.copy(alpha = 0.24f), Color.Transparent), p3, size.width * 0.38f),
                radius = size.width * 0.38f,
                center = p3,
            )
        }

        ComposerGlowStyle.BOTTOM_STRIP -> {
            // 底边灯带：底部高亮度细灯条 + 往返游走的高光亮芯与向上溢光。
            val stripHeight = 3.5.dp.toPx()
            val headX = size.width * (0.12f + 0.76f * pingPong(timeSeconds * 0.55f))
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, palette.a.copy(alpha = 0.18f), accent.copy(alpha = 0.30f)),
                    startY = size.height * 0.58f,
                    endY = size.height,
                ),
            )
            drawRect(
                brush = Brush.horizontalGradient(listOf(palette.a.copy(alpha = 0.45f), palette.mid, accent.copy(alpha = 0.45f))),
                topLeft = Offset(0f, size.height - stripHeight),
                size = Size(size.width, stripHeight),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.hot, accent.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(headX, size.height - stripHeight * 0.5f),
                    radius = 28.dp.toPx(),
                ),
                radius = 28.dp.toPx(),
                center = Offset(headX, size.height - stripHeight * 0.5f),
            )
        }

        ComposerGlowStyle.SWEEP_GRID -> {
            // 扫描网格：矩阵点阵配合左→右行进的高亮扫描波前。
            val cell = 12.dp.toPx()
            val waveX = size.width * (-0.18f + 1.36f * fract(timeSeconds * 0.48f))
            val sigma = (size.width * 0.16f).coerceAtLeast(18f)
            var x = cell * 0.5f
            while (x < size.width) {
                val dx = (x - waveX) / sigma
                val energy = clamp01(exp(-dx * dx))
                drawLine(
                    color = palette.a.copy(alpha = 0.06f + 0.22f * energy),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f,
                )
                var y = cell * 0.5f
                while (y < size.height) {
                    if (energy > 0.08f) {
                        drawCircle(
                            color = if (energy > 0.65f) palette.hot.copy(alpha = 0.85f * energy) else accent.copy(alpha = 0.55f * energy),
                            radius = (1.1f + 1.2f * energy).dp.toPx(),
                            center = Offset(x, y),
                        )
                    }
                    y += cell
                }
                x += cell
            }
            var y = cell * 0.5f
            while (y < size.height) {
                drawLine(
                    color = palette.a.copy(alpha = 0.06f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f,
                )
                y += cell
            }
        }

        ComposerGlowStyle.MATERIAL_ONLY -> Unit
    }
}
