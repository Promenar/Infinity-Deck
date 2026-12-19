package com.promenar.infinity.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** 透明点击区只改变内容明度，手势、热区和无障碍语义仍由原来的 clickable 持有。 */
internal data class InfinityContentIndication(
    val desktop: Boolean,
    val animate: Boolean,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        ContentPressNode(interactionSource, desktop, animate)
}

private class ContentPressNode(
    private val source: InteractionSource,
    private val desktop: Boolean,
    private val animate: Boolean,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private val opacity = Animatable(1f)
    private var focused by mutableStateOf(false)
    private var paint: Paint? = null

    override fun onAttach() {
        coroutineScope.launch {
            opacity.snapTo(1f)
            focused = false
            val active = mutableSetOf<Interaction>()
            var target = 1f
            source.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press, is HoverInteraction.Enter, is FocusInteraction.Focus -> active.add(event)
                    is PressInteraction.Release -> active.remove(event.press)
                    is PressInteraction.Cancel -> active.remove(event.press)
                    is HoverInteraction.Exit -> active.remove(event.enter)
                    is FocusInteraction.Unfocus -> active.remove(event.focus)
                    else -> return@collect
                }
                focused = active.any { it is FocusInteraction.Focus }
                val next = when {
                    active.any { it is PressInteraction.Press } -> 0.5f
                    active.any { it is HoverInteraction.Enter } -> 0.8f
                    else -> 1f
                }
                if (target == next) return@collect
                target = next
                val duration = when {
                    !animate || (desktop && next < 1f) -> 0
                    desktop || next == 0.5f -> 60
                    else -> 140
                }
                launch {
                    // 滚动区的短点可能同帧发出按下和释放。只给真实点击补反馈，滚动取消不闪动。
                    if (duration > 0 && event is PressInteraction.Release && opacity.value > 0.8f) {
                        opacity.snapTo(0.8f)
                    }
                    if (duration == 0) opacity.snapTo(next) else opacity.animateTo(next, tween(duration))
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val alpha = opacity.value
        if (alpha >= 1f) {
            drawContent()
        } else {
            // 只在实际交互时合成前景，透明留白保持原样，空闲列表不分配离屏层。
            val layer = paint ?: Paint().also { paint = it }
            layer.alpha = alpha
            drawContext.canvas.withSaveLayer(Rect(Offset.Zero, size), layer) { drawContent() }
        }
        if (focused) {
            val radius = indicationCornerRadius(size, IndicationMaxCorner.toPx())
            drawRoundRect(
                color = currentValueOf(LocalContentColor).copy(alpha = 0.65f),
                cornerRadius = CornerRadius(radius),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}
