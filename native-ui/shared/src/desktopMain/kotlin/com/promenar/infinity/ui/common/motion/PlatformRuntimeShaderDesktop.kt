package com.promenar.infinity.ui.common.motion

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader as SkiaShader

actual class PlatformRuntimeShader internal constructor(
    private val builder: RuntimeShaderBuilder,
) {
    actual fun setFloatUniform(name: String, value: Float) {
        builder.uniform(name, value)
    }

    actual fun setFloatUniform(name: String, value1: Float, value2: Float) {
        builder.uniform(name, value1, value2)
    }

    actual fun setColorUniform(name: String, color: Color) {
        builder.uniform(name, color.red, color.green, color.blue, color.alpha)
    }

    internal fun makeSkiaShader(): SkiaShader = builder.makeShader()

    actual fun toComposeShaderBrush(): ShaderBrush = ShaderBrush(makeSkiaShader().asComposeShader())
}

actual fun createPlatformRuntimeShader(source: String): PlatformRuntimeShader? {
    val effect = RuntimeEffect.makeForShader(source)
    return PlatformRuntimeShader(RuntimeShaderBuilder(effect))
}
