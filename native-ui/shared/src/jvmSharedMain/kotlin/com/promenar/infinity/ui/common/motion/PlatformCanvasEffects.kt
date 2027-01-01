package com.promenar.infinity.ui.common.motion

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader

/** 从非预乘 ARGB 像素数组创建跨平台不可变位图（Android 走 Bitmap，Desktop 走 Skia Bitmap）。 */
internal expect fun createArgbImageBitmap(width: Int, height: Int, pixels: IntArray): ImageBitmap

/**
 * 不可变精灵图集纹理句柄：持有平台位图与预构建的线性滤波着色器（Android `BitmapShader` / Desktop `SamplingMode.LINEAR`），
 * 供 `drawTexturedQuadVertices` 零每帧分配复用。
 */
internal expect class PlatformAtlasTexture {
    val width: Int
    val height: Int
}

/** 从非预乘 ARGB 像素数组构建不可变精灵图集纹理。 */
internal expect fun createPlatformAtlasTexture(width: Int, height: Int, pixels: IntArray): PlatformAtlasTexture

/** 是否处于 Android Layoutlib 静态预览/截图渲染器（该环境下静态单帧走参考绘制确保截图基线零波动）。 */
internal expect fun isInspectionFallbackRenderer(): Boolean

/**
 * 单次 GPU `drawVertices(TRIANGLES)` 提交带图集纹理的三角形网格（顶点色 `MODULATE` 调制，`paint.alpha` 恒定 255）。
 * - [vertexCount] 为实际有效顶点数；
 * - [tierVertexCount] 为只读索引池 [indices] 所引用的最大顶点上界（Desktop Skiko 用于将尾部未用顶点清零为退化零面积三角形）；
 * - [indexCount] 为实际有效索引数（Android 原生切片用）。
 */
internal expect fun Canvas.drawTexturedQuadVertices(
    atlas: PlatformAtlasTexture,
    vertexCount: Int,
    tierVertexCount: Int,
    positions: FloatArray,
    texCoords: FloatArray,
    colors: IntArray,
    indices: ShortArray,
    indexCount: Int,
    additive: Boolean,
)

/**
 * 单次 GPU `drawVertices(TRIANGLES)` 提交无纹理纯顶点色三角形网格（解析 AA 羽化丝线、拖尾、星芒与灯芯矩形）。
 */
internal expect fun Canvas.drawColoredTrianglesVertices(
    vertexCount: Int,
    tierVertexCount: Int,
    positions: FloatArray,
    colors: IntArray,
    indices: ShortArray,
    indexCount: Int,
    additive: Boolean,
)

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
