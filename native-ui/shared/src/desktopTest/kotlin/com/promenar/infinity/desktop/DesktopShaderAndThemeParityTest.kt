package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.motion.ComposerHaloAgslSource
import com.promenar.infinity.ui.common.motion.RoundedRingHaloAgslSource
import com.promenar.infinity.ui.common.motion.createPlatformRuntimeShader
import com.promenar.infinity.ui.theme.InfinityDarkColorScheme
import com.promenar.infinity.ui.theme.InfinityElevation
import com.promenar.infinity.ui.theme.InfinityLightColorScheme
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapes
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.selectionIndicator
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.Test

/** 验证设计系统令牌与两段核心 AGSL/SkSL 着色器在 macOS Desktop Skiko 上无损编译与真实光栅渲染。 */
class DesktopShaderAndThemeParityTest {

    @Test
    fun `设计系统核心令牌在桌面 JVM 直接复用且与 Android 同源`() {
        assertThat(InfinityDarkColorScheme.primary).isNotEqualTo(InfinityLightColorScheme.primary)
        assertThat(InfinityDarkColorScheme.background).isNotEqualTo(InfinityLightColorScheme.background)
        assertThat(InfinityShapes.medium).isNotNull()
        assertThat(InfinitySpacing.Medium.value).isEqualTo(12f)
        assertThat(InfinityElevation.Level1.value).isEqualTo(1f)
        assertThat(InfinityMotion.DurationMedium).isEqualTo(300)
        assertThat(InfinityThemePreferences().textScale).isGreaterThan(0f)
        assertThat(InfinityDarkColorScheme.selectionIndicator().alpha).isGreaterThan(0f)
    }

    @Test
    fun `ComposerHaloAgsl 在 macOS Skia 原样编译并输出可见光晕像素`() {
        val shader = requireNotNull(createPlatformRuntimeShader(ComposerHaloAgslSource))
        shader.setFloatUniform("center", 128f, 128f)
        shader.setFloatUniform("halfSize", 64f, 28f)
        shader.setFloatUniform("radius", 18f)
        shader.setFloatUniform("density", 2f)
        shader.setFloatUniform("time", 1.25f)
        shader.setFloatUniform("gen", 1.0f)
        shader.setFloatUniform("err", 0.0f)
        shader.setFloatUniform("head", 0.4f)
        shader.setFloatUniform("lightMode", 0.0f)
        shader.setColorUniform("colorA", InfinityDarkColorScheme.primary)
        shader.setColorUniform("colorB", InfinityDarkColorScheme.tertiary)
        shader.setColorUniform("colorErr", InfinityDarkColorScheme.error)

        assertThat(shader.toComposeShaderBrush()).isNotNull()
        val nonZeroAlphaPixels = renderAndCountVisiblePixels(shader.makeSkiaShader(), width = 256, height = 256)
        assertThat(nonZeroAlphaPixels).isGreaterThan(1000)
    }

    @Test
    fun `RoundedRingHaloAgsl 在 macOS Skia 原样编译并输出可见环带光圈像素`() {
        val shader = requireNotNull(createPlatformRuntimeShader(RoundedRingHaloAgslSource))
        shader.setFloatUniform("boxSize", 220f, 96f)
        shader.setFloatUniform("radius", 20f)
        shader.setFloatUniform("halfStroke", 2.0f)
        shader.setFloatUniform("invS2", 0.14f)
        shader.setFloatUniform("ringAlpha", 0.9f)
        shader.setColorUniform("colorA", InfinityDarkColorScheme.primary)
        shader.setColorUniform("colorB", InfinityDarkColorScheme.secondary)

        assertThat(shader.toComposeShaderBrush()).isNotNull()
        val nonZeroAlphaPixels = renderAndCountVisiblePixels(shader.makeSkiaShader(), width = 220, height = 96)
        assertThat(nonZeroAlphaPixels).isGreaterThan(1000)
    }

    private fun renderAndCountVisiblePixels(
        skiaShader: org.jetbrains.skia.Shader,
        width: Int,
        height: Int,
    ): Int {
        val surface = Surface.makeRasterN32Premul(width, height)
        try {
            val canvas = surface.canvas
            canvas.clear(0x00000000)
            val paint = Paint().apply { shader = skiaShader }
            try {
                canvas.drawRect(Rect.makeWH(width.toFloat(), height.toFloat()), paint)
            } finally {
                paint.close()
            }
            val bitmap = Bitmap()
            bitmap.allocPixels(ImageInfo(width, height, ColorType.N32, ColorAlphaType.PREMUL))
            assertThat(surface.readPixels(bitmap, 0, 0)).isTrue()
            var count = 0
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val alpha = (bitmap.getColor(x, y) ushr 24) and 0xFF
                    if (alpha > 8) count++
                }
            }
            bitmap.close()
            return count
        } finally {
            surface.close()
        }
    }
}
