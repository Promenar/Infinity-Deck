package com.promenar.infinity.ui.runtime

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.motion.rememberMotionClock
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastPositive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 首页、窄屏会话顶栏和导航轨共用入口。只订阅活动摘要，不在此采样或订阅监测曲线。 */
@Composable
fun RuntimeEntry(modifier: Modifier = Modifier, enabled: Boolean = true) {
    val state = LocalRuntimeEntry.current ?: return
    val colors = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val active = state.active
    val pending = state.attention
    val count = if (pending > 0) pending else active
    val running = active > 0
    val motion = state.foreground && !LocalInspectionMode.current && !LocalDesktopReduceMotion.current && rememberAnimationsEnabled()
    val base = if (state.open || running) colors.primary else colors.onSurfaceVariant
    val badge = when {
        state.failure -> colors.error
        pending > 0 -> domain.warning
        else -> colors.primary
    }
    val foreground = when {
        state.failure -> colors.onError
        pending > 0 -> domain.onWarning
        else -> colors.onPrimary
    }
    val ink by animateColorAsState(base, tween(if (motion) 180 else 0), label = "运行中心入口色")
    val tint by animateColorAsState(badge, tween(if (motion) 180 else 0), label = "运行中心角标色")
    val number = rememberLastPositive(count)
    val description = if (Locale.current.language == "zh") {
        "运行中心，进行中 $active 项，重要未读 $pending 条"
    } else {
        "Runtime center, $active running, $pending need attention"
    }
    Box(modifier.size(44.dp).runtimeHover(state.hover), contentAlignment = Alignment.Center) {
        InfinityIconButton(
            onClick = state.onClick,
            enabled = enabled,
            contentDescription = description,
            modifier = Modifier.fillMaxSize().testTag("runtime_center_entry").semantics { selected = state.open },
        ) {
            Box(
                Modifier.size(36.dp).background(ink.copy(alpha = if (state.open) .11f else 0f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                RuntimeEntryGlyph(ink, motion && running && enabled && !state.open)
            }
        }
        Box(Modifier.size(44.dp), contentAlignment = Alignment.TopEnd) {
            androidx.compose.animation.AnimatedVisibility(
                visible = count > 0,
                modifier = Modifier.padding(top = 1.dp, end = 1.dp),
                enter = fadeIn(tween(if (motion) 145 else 0)) + scaleIn(tween(if (motion) 195 else 0), .78f),
                exit = fadeOut(tween(if (motion) 125 else 0)) + scaleOut(tween(if (motion) 125 else 0), .82f),
            ) {
                Box(
                    Modifier.clearAndSetSemantics { }.border(1.5.dp, colors.surface, CircleShape)
                        .background(tint, CircleShape).heightIn(min = 17.dp).widthIn(min = 17.dp)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (number > 99) "99+" else number.toString(),
                        color = foreground, fontFamily = InfinityMonospace, fontWeight = FontWeight.Bold,
                        fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun RuntimeEntryGlyph(ink: Color, moving: Boolean) {
    var visible by remember { mutableStateOf(false) }
    // 按流弦的三秒周期单向旋转。时钟只在独立绘制层读取，切后台、离屏和空闲时停帧。
    val clock = rememberMotionClock(running = moving && visible, minFrameIntervalNanos = 33_333_333L)
    Canvas(
        Modifier.size(30.dp).onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }
            .graphicsLayer(),
    ) {
        drawRuntimeRibbon(ink, size.minDimension / 30f, clock.time)
    }
}

private val runtimePulse = listOf(Offset(10f, 15f), Offset(13f, 15f), Offset(15f, 11.6f), Offset(17f, 18f), Offset(19.5f, 15f))

private fun DrawScope.drawRuntimeRibbon(ink: Color, u: Float, t: Float) {
    val r = 10.2f * u
    val head = (t % 3f) * 120f + 72f
    repeat(3) {
        val angle = head + it * 120f
        drawArc(
            ink, angle - 83f, 83f, false, center - Offset(r, r), Size(r * 2f, r * 2f),
            alpha = .98f - it * .19f, style = Stroke(1.88f * u, cap = StrokeCap.Round),
        )
        val rad = angle * PI.toFloat() / 180f
        drawCircle(ink, (1.9f - it * .18f) * u, center + Offset(cos(rad), sin(rad)) * r)
    }
    val points = runtimePulse
    for (i in 1 until points.size) drawLine(ink, points[i - 1] * u, points[i] * u, 1.6f * u, StrokeCap.Round)
}
