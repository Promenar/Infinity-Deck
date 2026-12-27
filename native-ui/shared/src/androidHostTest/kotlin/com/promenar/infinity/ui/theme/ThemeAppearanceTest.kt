package com.promenar.infinity.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

class ThemeAppearanceTest {
    @Test
    fun `现有安装默认经典，切换与重载只更改本机风格`() {
        val values = mutableMapOf<String, Any?>(
            "theme_mode" to "system", "theme_color_source" to "dynamic",
            "theme_primary_color" to Color.Red.value.toLong(), "theme_pure_black" to false,
        )
        val editor = mockk<KeyValueEditor>(relaxed = true)
        every { editor.putString(any(), any()) } answers {
            values[firstArg<String>()] = secondArg<String?>()
            editor
        }
        val store = mockk<KeyValueStore> {
            every { all() } answers { values.toMap() }
            every { edit() } returns editor
        }
        val prefs = ThemePreferenceStore(store)
        val original = prefs.state.value
        assertThat(original.appearance).isEqualTo(InfinityAppearance.CLASSIC)
        prefs.setAppearance(InfinityAppearance.SILVER)
        assertThat(prefs.state.value).isEqualTo(original.copy(appearance = InfinityAppearance.SILVER))
        assertThat(ThemePreferenceStore(store).state.value).isEqualTo(prefs.state.value)
        values[ThemePreferenceStore.APPEARANCE_KEY] = "future"
        prefs.onPreferenceKeyChanged(ThemePreferenceStore.APPEARANCE_KEY)
        assertThat(prefs.state.value).isEqualTo(original)
        values[ThemePreferenceStore.APPEARANCE_KEY] = 1
        assertThat(ThemePreferenceStore(store).state.value).isEqualTo(original)
    }

    @Test
    fun `标准云银保留浅色和暗夜原型，纯黑只覆盖暗色基底`() {
        val prefs = InfinityThemePreferences(appearance = InfinityAppearance.SILVER, pureBlack = false)
        val day = desktopInfinityColorScheme(false, prefs)
        val night = desktopInfinityColorScheme(true, prefs)
        assertThat(day.background).isEqualTo(Color(0xFFEFF4FB))
        assertThat(night.background).isEqualTo(Color(0xFF080E17))
        val black = desktopInfinityColorScheme(true, prefs.copy(pureBlack = true))
        assertThat(black.surface).isEqualTo(Color.Black)
        assertThat(black.background).isEqualTo(Color.Black)
        assertThat(black.surfaceContainer).isEqualTo(night.surfaceContainer)
        assertThat(desktopInfinityColorScheme(false, prefs.copy(pureBlack = true)).background).isEqualTo(day.background)
        for (palette in listOf(day, night, black)) {
            val a = palette.onSurfaceVariant.luminance()
            val b = palette.surfaceContainerHighest.luminance()
            assertThat((maxOf(a, b) + .05f) / (minOf(a, b) + .05f)).isAtLeast(4.5f)
        }
    }

    @Test
    fun `自选色和配色算法沿用系统色对，动态色不被默认蓝覆盖`() {
        for (dark in listOf(true, false)) for (style in InfinitySchemeStyle.entries) {
            val prefs = InfinityThemePreferences(primaryColor = Color.Red.value.toLong(), schemeStyle = style, pureBlack = false)
            val classic = desktopInfinityColorScheme(dark, prefs)
            val silver = desktopInfinityColorScheme(dark, prefs.copy(appearance = InfinityAppearance.SILVER))
            assertThat(silver.primary).isEqualTo(classic.primary)
            assertThat(silver.onPrimary).isEqualTo(classic.onPrimary)
            assertThat(silver.background).isNotEqualTo(classic.background)
            val dynamic = classic.withAppearance(
                InfinityThemePreferences(appearance = InfinityAppearance.SILVER, colorSource = InfinityColorSource.DYNAMIC),
                dark,
            )
            assertThat(dynamic.primary).isEqualTo(classic.primary)
            assertThat(dynamic.secondaryContainer).isEqualTo(classic.secondaryContainer)
            assertThat(dynamic.error).isEqualTo(classic.error)
            assertThat(classic.withAppearance(prefs, dark)).isSameInstanceAs(classic)
        }
    }
}
