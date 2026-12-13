package com.promenar.infinity.ui.chat

import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb

internal actual class ComposerAuroraSweepCache actual constructor(
    private val center: Offset,
    private val colorA: Color,
    colorMid: Color,
    colorB: Color,
) {
    private fun sweepOf(end: Color) = SweepGradient(
        center.x,
        center.y,
        intArrayOf(
            colorA.copy(alpha = 0f).toArgb(),
            colorA.toArgb(),
            end.toArgb(),
            end.copy(alpha = 0f).toArgb(),
            end.copy(alpha = 0f).toArgb(),
        ),
        floatArrayOf(0f, 70f / 360f, 130f / 360f, 190f / 360f, 1f),
    )

    private val streamSweep = sweepOf(colorB)
    private val waitSweep = sweepOf(colorMid)
    private val sweepMatrix = Matrix()
    private val streamBrush = ShaderBrush(streamSweep)
    private val waitBrush = ShaderBrush(waitSweep)

    actual fun brush(waitPass: Boolean, rotationDegrees: Float): Brush {
        sweepMatrix.setRotate(rotationDegrees, center.x, center.y)
        val sweep = if (waitPass) waitSweep else streamSweep
        sweep.setLocalMatrix(sweepMatrix)
        return if (waitPass) waitBrush else streamBrush
    }
}

internal actual class ComposerHaloRenderer(
    private val shader: Shader,
) {
    private val brush = ShaderBrush(shader)

    actual fun updateGeometry(center: Offset, size: Size, cornerPx: Float, density: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val runtime = shader as RuntimeShader
        runtime.setFloatUniform("center", center.x, center.y)
        runtime.setFloatUniform("halfSize", size.width / 2f, size.height / 2f)
        runtime.setFloatUniform("radius", cornerPx)
        runtime.setFloatUniform("density", density)
    }

    actual fun DrawScope.drawHalo(
        state: ComposerGlowState,
        generating: Float,
        error: Float,
        arcEnd: Color,
        reach: Float,
        cornerPx: Float,
        paints: ComposerOutlinePaints,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val runtime = shader as RuntimeShader
        runtime.setColorUniform("colorB", arcEnd.toArgb())
        runtime.setFloatUniform("time", state.timeSeconds)
        runtime.setFloatUniform("gen", generating)
        runtime.setFloatUniform("err", error)
        runtime.setFloatUniform("head", Math.toRadians(state.headDegrees.toDouble()).toFloat())
        drawRect(brush, topLeft = Offset(-reach, -reach), size = Size(size.width + reach * 2, size.height + reach * 2))
    }
}

@Composable
internal actual fun rememberComposerHaloRenderer(
    colorA: Color,
    colorB: Color,
    errorColor: Color,
    dark: Boolean,
    inspection: Boolean,
    outerHalo: Boolean,
): ComposerHaloRenderer? = remember(colorA, colorB, errorColor, dark, inspection, outerHalo) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !inspection && outerHalo) {
        ComposerHaloRenderer(composerHaloShader(colorA, colorB, errorColor, dark))
    } else {
        null
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun composerHaloShader(
    colorA: Color,
    colorB: Color,
    errorColor: Color,
    dark: Boolean,
): Shader = RuntimeShader(ComposerHaloAgsl).apply {
    setFloatUniform("lightMode", if (dark) 0f else 1f)
    setColorUniform("colorA", colorA.toArgb())
    setColorUniform("colorB", colorB.toArgb())
    setColorUniform("colorErr", errorColor.toArgb())
}
