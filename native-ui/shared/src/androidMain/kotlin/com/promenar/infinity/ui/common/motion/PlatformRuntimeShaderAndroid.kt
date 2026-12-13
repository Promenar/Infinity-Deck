package com.promenar.infinity.ui.common.motion

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
actual class PlatformRuntimeShader internal constructor(
    private val delegate: RuntimeShader,
) {
    actual fun setFloatUniform(name: String, value: Float) {
        delegate.setFloatUniform(name, value)
    }

    actual fun setFloatUniform(name: String, value1: Float, value2: Float) {
        delegate.setFloatUniform(name, value1, value2)
    }

    actual fun setColorUniform(name: String, color: Color) {
        delegate.setColorUniform(name, color.toArgb())
    }

    actual fun toComposeShaderBrush(): ShaderBrush = ShaderBrush(delegate)
}

actual fun createPlatformRuntimeShader(source: String): PlatformRuntimeShader? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return PlatformRuntimeShader(RuntimeShader(source))
}
