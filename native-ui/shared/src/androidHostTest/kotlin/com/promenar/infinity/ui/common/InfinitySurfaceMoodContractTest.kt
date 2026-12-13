package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class InfinitySurfaceMoodContractTest {
    private val uiDir = listOf(
        File("src/androidMain/kotlin/com/promenar/infinity/ui"),
        File("shared/src/androidMain/kotlin/com/promenar/infinity/ui"),
        File("native-ui/shared/src/androidMain/kotlin/com/promenar/infinity/ui"),
    ).first { it.isDirectory }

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
            val src = File(uiDir, rel).readText()
            assertThat(src).contains("LocalInfinitySurfaceMood.current")
        }

        val chatRoute = File(uiDir, "chat/ChatRoute.kt").readText()
        val chatScreen = File(uiDir, "chat/ChatScreen.kt").readText()
        assertThat(chatRoute).contains("LocalInfinitySurfaceMood provides")
        assertThat(chatScreen).contains("LocalInfinitySurfaceMood provides")

        val themeScreen = File(uiDir, "settings/ThemeScreen.kt").readText()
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
            val src = File(uiDir, rel).readText()
            assertThat(src).doesNotContain("Brush.verticalGradient")
            assertThat(src).doesNotContain(".obsidianTopGlint(")
        }
    }
}
