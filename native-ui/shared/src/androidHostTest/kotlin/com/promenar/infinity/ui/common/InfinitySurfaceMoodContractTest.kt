package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class InfinitySurfaceMoodContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun uiSource(relativePath: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$relativePath").readText()

    @Test
    fun `所有非会话共享浮层与输入框均响应 LocalInfinitySurfaceMood，且仅会话入口提供 Obsidian`() {
        val consumers = listOf(
            "common/InfinityBottomSheet.kt",
            "common/InfinityConfirmDialog.kt",
            "common/InfinityPopover.kt",
            "common/InfinityDropdownMenu.kt",
            "common/InfinityTextField.kt",
        )
        consumers.forEach { rel ->
            val src = uiSource(rel)
            assertThat(src).contains("LocalInfinitySurfaceMood.current")
        }

        val chatRoute = uiSource("chat/ChatRoute.kt")
        val chatScreen = uiSource("chat/ChatScreen.kt")
        assertThat(chatRoute).contains("LocalInfinitySurfaceMood provides")
        assertThat(chatScreen).contains("LocalInfinitySurfaceMood provides")

        val themeScreen = uiSource("settings/ThemeScreen.kt")
        assertThat(themeScreen).contains("theme_haptics_switch")
        assertThat(themeScreen).doesNotContain("theme_rich_haptics_switch")
        assertThat(themeScreen).doesNotContain("theme_streaming_haptics_switch")
        assertThat(themeScreen).doesNotContain("theme_status_haptics_switch")
    }

    @Test
    fun `全站按钮与芯片原语采用精密微边扁平，禁止纵向拟物渐变与顶缘高光弧`() {
        val flatPrimitives = listOf(
            "common/InfinityButtons.kt",
            "common/InfinityChip.kt",
            "common/InfinitySegmented.kt",
            "common/InfinityTabHeader.kt",
        )
        flatPrimitives.forEach { rel ->
            val src = uiSource(rel)
            assertThat(src).doesNotContain("Brush.verticalGradient")
            assertThat(src).doesNotContain(".obsidianTopGlint(")
        }
    }
}
