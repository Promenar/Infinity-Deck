package com.promenar.infinity.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.resolveDisplayLocale
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import org.junit.jupiter.api.Test

class DesignThemeTokensAndContrastTest {

    private fun contrastRatio(a: Color, b: Color): Float {
        val l1 = a.luminance()
        val l2 = b.luminance()
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    @Test
    fun `默认冰蓝种子在三档配色风格与深浅模式下均满足可读对比度`() {
        for (style in InfinitySchemeStyle.entries) {
            for (dark in listOf(true, false)) {
                val scheme = seededColorScheme(InfinityIceBlueSeed, dark = dark, style = style)
                assertThat(contrastRatio(scheme.primary, scheme.onPrimary)).isAtLeast(3.0f)
                assertThat(contrastRatio(scheme.background, scheme.onBackground)).isAtLeast(7.0f)
                assertThat(contrastRatio(scheme.surface, scheme.onSurface)).isAtLeast(7.0f)
                assertThat(contrastRatio(scheme.error, scheme.onError)).isAtLeast(3.5f)
            }
        }
    }

    @Test
    fun `纯黑表面开关仅替换背景与基础表面并保留主色`() {
        val darkBase = seededColorScheme(InfinityIceBlueSeed, dark = true)
        val pureBlack = darkBase.withPureBlackSurface(enabled = true)
        assertThat(pureBlack.background).isEqualTo(InfinityPureBlack)
        assertThat(pureBlack.surface).isEqualTo(InfinityPureBlack)
        assertThat(pureBlack.surfaceDim).isEqualTo(InfinityPureBlack)
        assertThat(pureBlack.primary).isEqualTo(darkBase.primary)

        val untouched = darkBase.withPureBlackSurface(enabled = false)
        assertThat(untouched).isEqualTo(darkBase)
    }

    @Test
    fun `选中指示底色在深浅容器上均叠加主色且前景保持主色`() {
        val dark = InfinityDarkColorScheme
        val light = InfinityLightColorScheme
        assertThat(dark.selectionIndicator()).isNotEqualTo(dark.surfaceContainer)
        assertThat(light.selectionIndicator()).isNotEqualTo(light.surfaceContainer)
        assertThat(dark.onSelectionIndicator).isEqualTo(dark.primary)
        assertThat(light.onSelectionIndicator).isEqualTo(light.primary)
    }

    @Test
    fun `标识符断点与中日韩句尾连写不破坏版本号与单位`() {
        val broken = "com.promenar/v2-5/model_name".breakableIdentifier()
        assertThat(broken).contains("/\u200B")
        assertThat(broken).contains("_\u200Bname")
        assertThat(broken).doesNotContain("2-\u200B5")

        val cjk = "已完成 120 ms 处理，请核对结果。".keepCjkTailTogether()
        assertThat(cjk).contains("120\u00A0ms")
        assertThat(cjk).contains("结\u2060果。")
    }

    @Test
    fun `展示语言解析支持跟随系统、简中缩写与非法标签回退`() {
        val fallback = Locale.US
        assertThat(resolveDisplayLocale("system", fallback)).isEqualTo(fallback)
        assertThat(resolveDisplayLocale("", fallback)).isEqualTo(fallback)
        assertThat(resolveDisplayLocale("zh", fallback)).isEqualTo(Locale.forLanguageTag("zh-CN"))
        assertThat(resolveDisplayLocale("en-GB", fallback)).isEqualTo(Locale.forLanguageTag("en-GB"))
    }

    @Test
    fun `桌面端等宽与符号字体资源在类路径完整可读`() {
        val loader = Thread.currentThread().contextClassLoader
        for (fontPath in listOf(
            "fonts/jetbrains_mono_nl_regular.ttf",
            "fonts/jetbrains_mono_nl_bold.ttf",
            "fonts/infinity_avatar_symbols.ttf",
        )) {
            val bytes = loader.getResourceAsStream(fontPath)?.use { it.readBytes() }
            assertThat(bytes).isNotNull()
            assertThat(bytes!!.size).isGreaterThan(1024)
        }
    }
}
