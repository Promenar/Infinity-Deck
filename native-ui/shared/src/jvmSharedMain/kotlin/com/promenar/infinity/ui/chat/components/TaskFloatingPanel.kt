package com.promenar.infinity.ui.chat.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible

/** 计划区出现、消失、展开与折叠共用的尺寸动画：无回弹、偏柔和。 */
internal val TaskPanelSizeSpring = spring<IntSize>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

@Composable
fun TaskStatusDot(
    pulsing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val inspecting = LocalInspectionMode.current
    val pulseActive = pulsing &&
        rememberAnimationsEnabled() &&
        !inspecting &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current
    val scaleState = if (pulseActive) {
        val transition = rememberInfiniteTransition(label = "task_status_pulse")
        transition.animateFloat(
            initialValue = 0.82f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(800),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "task_status_scale",
        )
    } else {
        null
    }

    Box(
        modifier = modifier
            .size(12.dp)
            .graphicsLayer {
                val s = scaleState?.value ?: if (pulsing && inspecting) 0.82f else 1f
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(if (pulsing) 10.dp else 9.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = if (pulsing) color else Color.Transparent,
            border = if (pulsing) null else BorderStroke(1.5.dp, color),
            content = {},
        )
    }
}
