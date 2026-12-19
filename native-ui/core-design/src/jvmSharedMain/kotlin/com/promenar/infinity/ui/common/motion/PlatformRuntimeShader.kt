package com.promenar.infinity.ui.common.motion

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush

/**
 * 跨平台运行时着色器抽象：Android（API 33+）委托 `android.graphics.RuntimeShader`，
 * macOS/Desktop 委托 Skia `RuntimeEffect` + `RuntimeShaderBuilder`，两端执行同一份 AGSL/SkSL 源码。
 */
expect class PlatformRuntimeShader {
    fun setFloatUniform(name: String, value: Float)
    fun setFloatUniform(name: String, value1: Float, value2: Float)
    fun setColorUniform(name: String, color: Color)
    fun toComposeShaderBrush(): ShaderBrush
}

/** 构造跨平台运行时着色器；平台不支持运行时着色器（如 Android API 31–32）时返回 null。 */
expect fun createPlatformRuntimeShader(source: String): PlatformRuntimeShader?
