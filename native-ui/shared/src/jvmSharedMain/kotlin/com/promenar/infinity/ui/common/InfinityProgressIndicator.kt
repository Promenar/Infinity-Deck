package com.promenar.infinity.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.ui.theme.infinityDomainColors

internal fun normalizeProgressFraction(raw: Float): Float =
    if (raw.isNaN()) 0f else raw.coerceIn(0f, 1f)

/**
 * Infinity Deck 全站统一确定进度条（黑曜石全胶囊凹槽 + 主色水平微光渐变填充）。
 *
 * - 单层自绘，不依赖子元素 `fillMaxHeight()`，兼容显式 `.height(3.dp)` 或无高度约束父布局（默认 `6.dp`）；
 * - 零实时模糊，保留无障碍 `progressSemantics`。
 */
@Composable
fun InfinityLinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val resolvedTrack = if (trackColor == Color.Unspecified) {
        if (dark) LocalDeckSurfaces.current.solidChip else scheme.surfaceContainerHigh
    } else {
        trackColor
    }
    val borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.45f)
    val clamped = normalizeProgressFraction(progress())
    val startColor = color.copy(alpha = 0.78f)
    val endColor = if (dark) lerp(color, InfinityPureWhite, 0.28f) else color

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 24.dp, minHeight = 6.dp)
            .progressSemantics(clamped)
            .clip(CircleShape)
            .background(resolvedTrack)
            .border(0.5.dp, borderColor, CircleShape)
            .drawWithCache {
                onDrawBehind {
                    if (clamped > 0f && size.width > 0f && size.height > 0f) {
                        val fillWidth = (size.width * clamped).coerceAtLeast(size.height.coerceAtMost(size.width))
                        val radius = size.height / 2f
                        val brush = Brush.horizontalGradient(
                            colors = listOf(startColor, endColor),
                            startX = 0f,
                            endX = fillWidth,
                        )
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset.Zero,
                            size = Size(fillWidth, size.height),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                    }
                }
            },
    )
}

/** 不确定态线性微光扫光进度条；关闭系统动画或静态预览时呈现稳态柔和光段。 */
@Composable
fun InfinityLinearProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val resolvedTrack = if (trackColor == Color.Unspecified) {
        if (dark) LocalDeckSurfaces.current.solidChip else scheme.surfaceContainerHigh
    } else {
        trackColor
    }
    val borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.45f)
    val animate = rememberAnimationsEnabled() &&
        !LocalInspectionMode.current &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current
    val phaseState = if (animate) {
        val transition = rememberInfiniteTransition(label = "infinityLinearProgress")
        transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "infinityLinearProgressPhase",
        )
    } else {
        null
    }
    val brightColor = if (dark) lerp(color, InfinityPureWhite, 0.30f) else color

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 24.dp, minHeight = 6.dp)
            .progressSemantics()
            .graphicsLayer()
            .clip(CircleShape)
            .background(resolvedTrack)
            .border(0.5.dp, borderColor, CircleShape)
            .drawWithCache {
                val segmentW = size.width * 0.42f
                val brush = Brush.horizontalGradient(
                    0f to color.copy(alpha = 0f),
                    0.32f to color.copy(alpha = 0.85f),
                    0.68f to brightColor,
                    1f to color.copy(alpha = 0f),
                    startX = 0f,
                    endX = segmentW,
                )
                val cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                onDrawBehind {
                    val phase = phaseState?.value ?: 0.48f
                    val left = (phase * size.width) - segmentW / 2f
                    translate(left = left) {
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset.Zero,
                            size = Size(segmentW, size.height),
                            cornerRadius = cornerRadius,
                        )
                    }
                }
            },
    )
}

/**
 * Infinity Deck 全站统一圆环加载指示器（低对比底轨 + 圆端微光弧）。
 *
 * 默认尺寸 `24.dp`、线宽 `2.4.dp`；自动兼容调用方显式 `.size(16.dp)` 与 `strokeWidth = 2.dp`。
 */
@Composable
fun InfinityCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 2.4.dp,
    trackColor: Color = Color.Unspecified,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    val resolvedTrack = if (trackColor == Color.Unspecified) {
        color.copy(alpha = if (dark) 0.18f else 0.16f)
    } else {
        trackColor
    }
    val animate = rememberAnimationsEnabled() &&
        !LocalInspectionMode.current &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current
    val rotationState = if (animate) {
        val transition = rememberInfiniteTransition(label = "infinityCircularProgress")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 960, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "infinityCircularProgressAngle",
        )
    } else {
        null
    }

    Canvas(
        modifier = modifier
            .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
            .progressSemantics(),
    ) {
        val rotation = rotationState?.value ?: -60f
        val strokePx = strokeWidth.toPx()
        val diameter = (size.minDimension - strokePx).coerceAtLeast(1f)
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        drawArc(
            color = resolvedTrack,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        drawArc(
            color = color,
            startAngle = rotation - 90f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

/** 确定进度圆环指示器重载。 */
@Composable
fun InfinityCircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 2.4.dp,
    trackColor: Color = Color.Unspecified,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    val resolvedTrack = if (trackColor == Color.Unspecified) {
        color.copy(alpha = if (dark) 0.18f else 0.16f)
    } else {
        trackColor
    }
    val clamped = normalizeProgressFraction(progress())

    Canvas(
        modifier = modifier
            .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
            .progressSemantics(clamped),
    ) {
        val strokePx = strokeWidth.toPx()
        val diameter = (size.minDimension - strokePx).coerceAtLeast(1f)
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        drawArc(
            color = resolvedTrack,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        if (clamped > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = clamped * 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}
