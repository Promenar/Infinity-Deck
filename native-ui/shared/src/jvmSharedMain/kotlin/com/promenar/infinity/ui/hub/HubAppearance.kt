package com.promenar.infinity.ui.hub

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.homeMotionEnabled
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.isSilver

internal val HubPortraitSize = 32.dp
internal val HubAgentInset = 12.dp
private val HubChildInset = HubAgentInset + HubPortraitSize
internal val HubRowShape = RoundedCornerShape(15.dp)

/** 与上下文点击共用交互源，缩放只影响行内容，选中底面仍在父层。 */
@Composable
internal fun Modifier.hubInteraction(source: MutableInteractionSource): Modifier {
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val amount =
        animateFloatAsState(
            targetValue =
                when {
                    pressed -> 1f
                    hovered || focused -> .54f
                    else -> 0f
                },
            animationSpec = if (homeMotionEnabled()) tween(130) else snap(),
            label = "hub_row_interaction",
        )
    val accent = MaterialTheme.colorScheme.primary
    return graphicsLayer {
        scaleX = 1f - .008f * amount.value
        scaleY = scaleX
        shape = HubRowShape
        clip = true
    }
        .drawWithContent {
            if (amount.value > 0f) drawRect(accent.copy(alpha = .095f * amount.value))
            drawContent()
        }
}

/** 分段绘制头像轴线，长目录滚动时只绘制可见行。 */
internal fun Modifier.hubChildGuide(color: Color): Modifier = drawWithContent {
    val x = (HubAgentInset + HubPortraitSize / 2).toPx()
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
    drawContent()
}
    .padding(start = HubChildInset)

/** 装饰头像外缘，保留照片、生成头像和用户配置的身份色。 */
@Composable
internal fun HubPortrait(content: @Composable () -> Unit) {
    if (!MaterialTheme.isSilver) {
        content()
        return
    }
    val stroke = if (MaterialTheme.infinityDomainColors.isDark) .32f else .75f
    val edge = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.size(HubPortraitSize)
            .shadow(
                2.dp,
                CircleShape,
                clip = false,
                ambientColor = edge.copy(alpha = .14f),
                spotColor = edge.copy(alpha = .19f),
            )
            .drawWithCache {
                val line = 1.dp.toPx()
                val sheen =
                    Brush.linearGradient(
                        listOf(
                            InfinityPureWhite.copy(alpha = stroke),
                            Color.Transparent,
                            edge.copy(alpha = .14f),
                        ),
                        start = Offset(size.width * .18f, 0f),
                        end = Offset(size.width * .63f, size.height),
                    )
                onDrawWithContent {
                    drawContent()
                    drawCircle(
                        sheen,
                        radius = size.minDimension / 2 - line / 2,
                        style = Stroke(line),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
