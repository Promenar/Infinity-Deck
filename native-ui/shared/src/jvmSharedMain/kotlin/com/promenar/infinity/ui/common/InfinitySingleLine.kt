package com.promenar.infinity.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityFadeMaskOpaque
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * 单行横滑：内容永不换行、不省略，超出宽度时可横向拖动查看，被裁掉的一侧渐隐。
 * [alignEnd] 为 true 时停在末尾（路径：始终露出当前位置），否则停在开头（标题）。
 * 停靠位置即滚动值 0：停在末尾用反向滚动实现，首帧即在末尾，内容加长时保持停在末尾；
 * 内容未超出宽度时两种方式都从开头排起。内容或可视宽度变化时，以动画回到停靠位置。
 */
@Composable
fun InfinityScrollingLine(
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    fadeWidth: Dp = 24.dp,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.maxValue }.collect {
            if (scroll.value != 0) scroll.animateScrollTo(0)
        }
    }
    Row(
        modifier = modifier
            .edgeFade(scroll, reversed = alignEnd, fadeWidth = fadeWidth)
            .horizontalScroll(scroll, reverseScrolling = alignEnd),
        verticalAlignment = verticalAlignment,
        content = content,
    )
}

/**
 * T1 单行自动跑马灯：用于同屏 ≤ 2 处的强焦点动态长标识状态槽（如当前代理出口、Tailnet 节点、
 * 自定义镜像域名、终端运行中命令）。
 *
 * - 内容未超出宽度时不启动协程、不开离屏遮罩层；
 * - 超出宽度时两侧按已滚出距离 `BlendMode.DstIn` 渐隐，起停留顿后以恒定低速平滑滚动至尾端并回返；
 * - 手指拖动时立即让权给手动横滑，松手停顿后再温和恢复；
 * - 系统开启“移除动画”或处于 Compose 预览/截图环境时静默降级为静态 T2 渐隐横滑（零后台帧循环）。
 */
@Composable
fun InfinityMarqueeLine(
    modifier: Modifier = Modifier,
    fadeWidth: Dp = 24.dp,
    velocity: Dp = 30.dp,
    initialDelayMillis: Long = 1_500L,
    endDelayMillis: Long = 1_500L,
    repeatDelayMillis: Long = 2_500L,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val isDragged by scroll.interactionSource.collectIsDraggedAsState()
    val animate = !LocalInspectionMode.current && rememberAnimationsEnabled()
    LaunchedEffect(scroll.maxValue, animate, isDragged) {
        if (!scroll.overflows) {
            if (scroll.value != 0) scroll.scrollTo(0)
            return@LaunchedEffect
        }
        if (!animate || isDragged) return@LaunchedEffect
        val velocityPxPerSec = with(density) { velocity.toPx() }.coerceAtLeast(1f)
        var firstCycle = true
        while (true) {
            delay(if (firstCycle) initialDelayMillis else repeatDelayMillis)
            firstCycle = false
            val max = scroll.maxValue
            if (max <= 0 || max == Int.MAX_VALUE) break
            val forwardDistance = (max - scroll.value).coerceAtLeast(0)
            if (forwardDistance > 0) {
                val forwardMs = ((forwardDistance / velocityPxPerSec) * 1_000f).roundToInt().coerceAtLeast(600)
                scroll.animateScrollTo(max, tween(durationMillis = forwardMs, easing = LinearEasing))
            }
            delay(endDelayMillis)
            val rewindMs = ((max / (velocityPxPerSec * 2.5f)) * 1_000f).roundToInt().coerceIn(360, 1_200)
            scroll.animateScrollTo(0, tween(durationMillis = rewindMs, easing = FastOutSlowInEasing))
        }
    }
    Row(
        modifier = modifier
            .edgeFade(scroll, reversed = false, fadeWidth = fadeWidth)
            .horizontalScroll(scroll),
        verticalAlignment = verticalAlignment,
        content = content,
    )
}

/** T1 文本快捷封装：单行不折行，溢出时自动平滑跑马灯并在溢出一侧渐隐。 */
@Composable
fun InfinityMarqueeText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    fadeWidth: Dp = 24.dp,
) {
    InfinityMarqueeLine(modifier = modifier, fadeWidth = fadeWidth) {
        Text(
            text = text,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 页头标题：单行横滑，停在开头，超出部分在右侧渐隐。 */
@Composable
fun InfinityHeaderTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    alignEnd: Boolean = false,
    heading: Boolean = true,
) {
    InfinityScrollingLine(modifier = modifier, alignEnd = alignEnd) {
        Text(
            text = text,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = 1,
            softWrap = false,
            modifier = if (heading) Modifier.semantics { heading() } else Modifier,
        )
    }
}

/** 内容超出可视宽度（需要渐隐遮罩）。首次测量前 maxValue 为 Int.MAX_VALUE，视为未超出。 */
private val ScrollState.overflows: Boolean get() = maxValue in 1 until Int.MAX_VALUE

/**
 * 被横向裁掉的一侧按已滚出的距离渐隐；两侧都没有隐藏内容时不绘制遮罩。
 * 只有超出宽度时才开离屏层供遮罩混合，未超出的标题按原样绘制。
 */
private fun Modifier.edgeFade(scroll: ScrollState, reversed: Boolean, fadeWidth: Dp): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (scroll.overflows) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        if (!scroll.overflows) return@drawWithContent
        val width = fadeWidth.toPx().coerceAtMost(size.width / 3f)
        if (width <= 0f) return@drawWithContent
        // 反向滚动时滚动值表示距末尾的距离。
        val startPx = if (reversed) scroll.maxValue - scroll.value else scroll.value
        val endPx = scroll.maxValue - startPx
        val hiddenStart = (startPx / width).coerceIn(0f, 1f)
        val hiddenEnd = (endPx / width).coerceIn(0f, 1f)
        if (hiddenStart > 0f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to InfinityFadeMaskOpaque.copy(alpha = 1f - hiddenStart),
                    1f to InfinityFadeMaskOpaque,
                    startX = 0f,
                    endX = width,
                ),
                size = Size(width, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        if (hiddenEnd > 0f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to InfinityFadeMaskOpaque,
                    1f to InfinityFadeMaskOpaque.copy(alpha = 1f - hiddenEnd),
                    startX = size.width - width,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - width, 0f),
                size = Size(width, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }
