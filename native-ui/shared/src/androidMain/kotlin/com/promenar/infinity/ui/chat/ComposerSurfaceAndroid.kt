package com.promenar.infinity.ui.chat

import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.clamp01
import kotlin.math.roundToInt

internal actual fun Modifier.composerAmbientWash(
    state: ComposerGlowState,
    frosted: Boolean,
    palette: MotionPalette,
    motion: GenerationMotion,
    errorColor: Color,
    peak: Float,
): Modifier = drawWithCache {
    val rx = (size.width * 0.78f).coerceAtLeast(1f)
    val ry = maxOf(size.height * 0.95f, 56.dp.toPx())
    fun gradient(color: Color) = RadialGradient(0f, 0f, rx, color.toArgb(), color.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
    val shaders = arrayOf(gradient(palette.a), gradient(palette.b), gradient(palette.approval), gradient(errorColor))
    val rimPad = 16.dp.toPx()
    val rimHeight = 1.5.dp.toPx()
    fun rimGradient(color: Color): Shader {
        val edge = Color.Transparent.toArgb()
        val peakCol = color.toArgb()
        return LinearGradient(
            rimPad,
            0f,
            (size.width - rimPad).coerceAtLeast(rimPad + 1f),
            0f,
            intArrayOf(edge, edge, peakCol, edge),
            floatArrayOf(0f, 0.25f, 0.75f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    val rimShaders = if (frosted) {
        arrayOf(rimGradient(palette.a), rimGradient(palette.b), rimGradient(palette.approval), rimGradient(errorColor))
    } else {
        null
    }
    val local = Matrix()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    onDrawBehind {
        val gen = state.generating.value
        val error = state.error.value
        if (gen <= 0f && error <= 0f) return@onDrawBehind
        val anchor = composerWashAnchor(state.scopeCenter, size.width, size.height, density)
        local.setScale(1f, ry / rx)
        local.postTranslate(anchor.x, anchor.y)
        shaders.forEach { it.setLocalMatrix(local) }
        val time = state.timeSeconds
        fun wash(index: Int, alpha: Float) {
            if (alpha <= 0.004f) return
            paint.shader = shaders[index]
            paint.alpha = (255 * clamp01(alpha)).roundToInt()
            drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
            if (rimShaders != null && size.width > rimPad * 2f) {
                paint.shader = rimShaders[index]
                paint.alpha = (255 * clamp01(alpha * 1.45f)).roundToInt()
                drawIntoCanvas { it.nativeCanvas.drawRect(rimPad, 0f, size.width - rimPad, rimHeight, paint) }
            }
        }
        if (gen > 0f) for (phase in GenerationMotionPhase.entries) {
            val weight = motion.weight(phase)
            if (weight <= 0.004f) continue
            wash(washColorIndex(phase), peak * gen * weight * washLevel(phase, time, state.act))
        }
        wash(3, peak * 1.3f * error)
    }
}
