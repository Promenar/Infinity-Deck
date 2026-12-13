package com.promenar.infinity.ui.theme

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class BettboxThemeContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun source(fileName: String): String = resolveSharedSource(nativeUiRoot, "ui/theme/$fileName").readText()

    @Test
    fun `外观偏好应持久化主题种子色纯黑和全局字号`() {
        val preferences = source("InfinityThemePreferences.kt")
        val store = source("ThemePreferenceStore.kt")

        assertThat(preferences).contains("val primaryColor: Long?")
        assertThat(preferences).contains("val pureBlack: Boolean")
        assertThat(preferences).contains("val textScaleEnabled: Boolean")
        assertThat(preferences).contains("val textScale: Float")
        assertThat(store).contains("fun setPrimaryColor(")
        assertThat(store).contains("fun setPureBlack(")
        assertThat(store).contains("fun setTextScale(")
    }

    @Test
    fun `应用主题应消费种子色纯黑和全局字号`() {
        val theme = source("Theme.kt")

        assertThat(theme).contains("seededColorScheme(")
        assertThat(theme).contains("preferences?.pureBlack")
        assertThat(theme).contains("preferences?.textScaleEnabled")
        assertThat(theme).contains("LocalDensity")
    }
}
