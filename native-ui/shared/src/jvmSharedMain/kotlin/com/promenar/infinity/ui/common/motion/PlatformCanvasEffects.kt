package com.promenar.infinity.ui.common.motion

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader

/** 从非预乘 ARGB 像素数组创建跨平台不可变位图（Android 走 Bitmap，Desktop 走 Skia Bitmap）。 */
internal expect fun createArgbImageBitmap(width: Int, height: Int, pixels: IntArray): ImageBitmap

/** 绘制预卷积高斯光晕精灵：Android 复用原生无抖动 `drawBitmap(null, RectF)` 保持逐像素无损，Desktop 走 `Canvas.drawImage`。 */
internal expect fun Canvas.drawGaussianSpriteHalo(
    sprite: GaussianSprite,
    cx: Float,
    cy: Float,
    layerAlpha: Float,
    dark: Boolean,
    fallbackPaint: Paint,
)

/** 构建毛玻璃背景模糊与饱和度增强滤镜（Android 走 RenderEffect 链，Desktop 走 Skia ImageFilter 链）。 */
internal expect fun createFrostedRenderEffect(radiusPx: Float, saturation: Float): RenderEffect

/** 构建受椭圆径向梯度遮罩的重复磨砂微颗粒着色器（DST_IN 混合）。 */
internal expect fun createAmbientGrainMaskedShader(
    grain: ImageBitmap,
    color: Color,
    ox: Float,
    oy: Float,
    rx: Float,
    ry: Float,
): Shader?

/** 按 dp 栅格光栅化品牌字标透明度通道（0..255），供粒子与灯珠字标离线采样。 */
internal expect fun rasterizeWordmarkAlpha(
    wordmark: String,
    width: Int,
    height: Int,
    centerYDp: Float,
    maxTextSizeDp: Float,
    fitTextSize: (measure: (Float) -> Float, maxWidth: Float, maxSize: Float) -> Float,
): ByteArray
