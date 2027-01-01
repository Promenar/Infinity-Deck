package com.promenar.infinity.ui.common

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.promenar.infinity.ui.common.motion.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled

/** 首页内容可以滚到浮栏后方，末行停稳时须完整可见。 */
val LocalHomeBottomInset = compositionLocalOf { 0.dp }

@Composable
fun HomeSectionLabel(title: String, count: Int? = null, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 41.dp)
            .padding(start = 20.dp, end = 19.dp, top = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = c.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp),
        )
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                count.toString(),
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = c.primary,
                fontFamily = com.promenar.infinity.ui.theme.InfinityMonospace,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

// 状态只跟随当前可见分组。列表滚动本身不驱动重组。
private class LiftCursor(
    val allowOverlay: Boolean,
    private val motionState: State<Boolean>,
) {
    val motion: Boolean get() = motionState.value
    var base by mutableStateOf(Offset.Zero)
    var latestBase: Offset = Offset.Zero
    var hasLatestBase: Boolean = false
    var target by mutableStateOf<Rect?>(null)
    var owner: Any? = null
    var from by mutableStateOf(Rect.Zero)
    val slide = Animatable(1f)
}

private val LocalLift = staticCompositionLocalOf<LiftCursor?> { null }

@Composable
internal fun homeMotionEnabled(): Boolean = LocalLift.current?.motion ?: rememberAnimationsEnabled()

// 选中底面在列表的父层绘制，所有条目文字始终位于它上面。
@Composable
fun FloatingList(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val allowOverlay = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val paused = LocalMotionPaused.current
    val motionState = rememberUpdatedState(allowOverlay && !paused)
    val paneTransitioning = LocalPaneTransitioning.current
    val transitioningState = rememberUpdatedState(paneTransitioning)
    val group = remember(allowOverlay) { LiftCursor(allowOverlay = allowOverlay, motionState = motionState) }
    LaunchedEffect(paneTransitioning, paused, group) {
        if (!paneTransitioning && !paused && group.hasLatestBase && group.base != group.latestBase) {
            group.base = group.latestBase
        }
    }
    val c = MaterialTheme.colorScheme
    val ac = c.primary
    val plate =
        if (c.background.luminance() < .45f) c.surfaceContainer else c.surfaceContainerLowest
    CompositionLocalProvider(LocalLift provides group) {
        Box(
            modifier
                .clipToBounds()
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    group.latestBase = pos
                    group.hasLatestBase = true
                    if (!transitioningState.value) {
                        group.base = pos
                    }
                }
                .drawWithContent {
                    val rect = group.target ?: return@drawWithContent drawContent()
                    val t = group.slide.value
                    val at =
                        if (t == 1f) rect
                        else androidx.compose.ui.geometry.lerp(group.from, rect, t)
                    val origin = at.topLeft - group.base
                    val span = at.size
                    drawSelection(origin, span, c.onSurface, plate, ac)
                    drawContent()
                }
        ) {
            content()
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSelection(
    origin: Offset,
    span: Size,
    ink: Color,
    plate: Color,
    ac: Color,
) {
    val corner = CornerRadius(minOf(15.dp.toPx(), span.height / 2f))
    drawRoundRect(
        ink.copy(.045f),
        origin + Offset(0f, 1.5.dp.toPx()),
        span,
        corner,
    )
    drawRoundRect(
        Brush.linearGradient(
            listOf(lerp(plate, ac, .16f), plate, lerp(plate, ac, .035f)),
            origin,
            origin + Offset(span.width, span.height),
        ),
        origin,
        span,
        corner,
    )
    drawRoundRect(
        ac.copy(.24f),
        origin,
        span,
        corner,
        style = Stroke(.75.dp.toPx()),
    )
    drawRoundRect(
        ac,
        origin + Offset(3.dp.toPx(), span.height * .32f),
        Size(2.5.dp.toPx(), span.height * .36f),
        CornerRadius(2.dp.toPx()),
    )
}

private class LiftPoint {
    var box: Rect? = null
    var latestBox: Rect? = null
    var hasLatestBox: Boolean = false
}

@Composable
fun Modifier.floatingSelection(selected: Boolean): Modifier {
    val group = LocalLift.current ?: return this
    // 静止画面直接在行内绘制，首帧无需等待坐标回调或动画时钟。
    if (!group.allowOverlay) {
        if (!selected) return this
        val c = MaterialTheme.colorScheme
        val plate =
            if (c.background.luminance() < .45f) c.surfaceContainer else c.surfaceContainerLowest
        return drawWithContent {
            drawSelection(Offset.Zero, size, c.onSurface, plate, c.primary)
            drawContent()
        }
    }
    val here = remember { LiftPoint() }
    val enabled by rememberUpdatedState(selected)
    val paused = LocalMotionPaused.current
    val paneTransitioning = LocalPaneTransitioning.current
    val transitioningState = rememberUpdatedState(paneTransitioning)
    DisposableEffect(here, group) {
        onDispose {
            if (group.owner === here) {
                group.target = null
                group.owner = null
            }
        }
    }
    LaunchedEffect(paneTransitioning, paused, selected, group) {
        if (!paneTransitioning && !paused && here.hasLatestBox) {
            here.box = here.latestBox
            if (enabled && (group.owner == null || group.owner === here)) {
                group.owner = here
                group.target = here.latestBox
            }
        }
    }
    LaunchedEffect(selected, group, group.motion) {
        if (selected) {
            val old = group.target
            val dest = here.box
            val start =
                if (old != null)
                    androidx.compose.ui.geometry.lerp(group.from, old, group.slide.value)
                else null
            group.owner = here
            group.target = dest
            if (
                group.motion &&
                    start != null &&
                    dest != null &&
                    kotlin.math.abs(start.top - dest.top) in 1f..(dest.height * 8)
            ) {
                group.from = start
                group.slide.snapTo(0f)
                group.slide.animateTo(1f, tween(255, easing = FastOutSlowInEasing))
            } else group.slide.snapTo(1f)
        } else if (group.owner === here) {
            withFrameNanos {}
            if (group.owner === here && !enabled) {
                group.target = null
                group.owner = null
            }
        }
    }
    return onGloballyPositioned { pt ->
        val rect = Rect(pt.positionInRoot(), pt.size.toSize()).takeUnless { it.isEmpty }
        here.latestBox = rect
        here.hasLatestBox = true
        if (!transitioningState.value) {
            here.box = rect
            if (enabled && (group.owner == null || group.owner === here)) {
                group.owner = here
                group.target = rect
            }
        }
    }
}
