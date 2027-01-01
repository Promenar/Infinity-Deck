package com.promenar.infinity.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible

enum class LoadingSize(val dotSize: Dp, val spacing: Dp) {
    SMALL(6.dp, 4.dp),
    MEDIUM(10.dp, 8.dp),
    LARGE(16.dp, 8.dp)
}

@Composable
fun InfinityLoadingIndicator(
    size: LoadingSize = LoadingSize.MEDIUM,
    modifier: Modifier = Modifier,
) {
    val animate = rememberAnimationsEnabled() &&
        !LocalInspectionMode.current &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current

    if (!animate) {
        Row(modifier = modifier) {
            Dot(size.dotSize, { 1f }, { 0.55f })
            Spacer(modifier = Modifier.width(size.spacing))
            Dot(size.dotSize, { 1f }, { 0.8f })
            Spacer(modifier = Modifier.width(size.spacing))
            Dot(size.dotSize, { 1f }, { 1f })
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "dots")

    val scale1 = transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 0, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale1",
    )
    val alpha1 = transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 0, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha1",
    )

    val scale2 = transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale2",
    )
    val alpha2 = transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha2",
    )

    val scale3 = transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale3",
    )
    val alpha3 = transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha3",
    )

    Row(modifier = modifier) {
        Dot(size.dotSize, { scale1.value }, { alpha1.value })
        Spacer(modifier = Modifier.width(size.spacing))
        Dot(size.dotSize, { scale2.value }, { alpha2.value })
        Spacer(modifier = Modifier.width(size.spacing))
        Dot(size.dotSize, { scale3.value }, { alpha3.value })
    }
}

@Composable
private fun Dot(dotSize: Dp, scale: () -> Float, alpha: () -> Float) {
    Box(
        modifier = Modifier
            .size(dotSize)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
                this.alpha = alpha()
            }
            .background(MaterialTheme.colorScheme.primary, CircleShape),
    )
}
