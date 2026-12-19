package com.promenar.infinity.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference

class ThemeSettingsInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    object TestTags {
        const val MODE_SYSTEM = "theme_mode_system"
        const val MODE_LIGHT = "theme_mode_light"
        const val MODE_DARK = "theme_mode_dark"
        const val DYNAMIC_COLOR_SWITCH = "theme_dynamic_color_switch"
    }

    @Test
    fun themeScreenContent_rendersModesAndTriggersCallbacks() {
        val selectedMode = AtomicReference<InfinityThemeMode?>(null)
        val selectedSource = AtomicReference<InfinityColorSource?>(null)

        composeRule.setContent {
            ThemeScreenContent(
                state = ThemeUiState(
                    preferences = InfinityThemePreferences(
                        mode = InfinityThemeMode.DARK,
                        colorSource = InfinityColorSource.INFINITY
                    ),
                    dynamicColorAvailable = true
                ),
                onModeSelect = { selectedMode.set(it) },
                onColorSourceSelect = { selectedSource.set(it) },
                onNavigateBack = {}
            )
        }

        // 模式入口打开轻量下拉选单，触发行保持 48dp 触控热区，各菜单项保持 44dp 行高与选中语义。
        composeRule.onNodeWithTag("theme_mode_picker")
            .assertExists()
            .assert(hasClickAction())
            .assertHeightIsAtLeast(48.dp)
        listOf(
            TestTags.MODE_SYSTEM to InfinityThemeMode.SYSTEM,
            TestTags.MODE_LIGHT to InfinityThemeMode.LIGHT,
            TestTags.MODE_DARK to InfinityThemeMode.DARK
        ).forEach { (tag, mode) ->
            composeRule.onNodeWithTag("theme_mode_picker").performClick()
            composeRule.onNodeWithTag(tag)
                .assertExists()
                .assert(hasClickAction())
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(44.dp)
                .performClick()
            assertThat(selectedMode.getAndSet(null)).isEqualTo(mode)
        }

        composeRule.onNodeWithTag("theme_mode_picker").performClick()
        composeRule.onNodeWithTag(TestTags.MODE_DARK).assertIsSelected()
        composeRule.onNodeWithTag(TestTags.MODE_SYSTEM).assertIsNotSelected()
        composeRule.onNodeWithTag(TestTags.MODE_DARK).performClick()

        // 验证动态取色开关存在，且可以点击
        composeRule.onNodeWithTag(TestTags.DYNAMIC_COLOR_SWITCH)
            .assertExists()
            .assert(hasClickAction())
            .assertIsOff()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        // 原始状态为 INFINITY，点击后应该触发切换到 DYNAMIC
        assertThat(selectedSource.getAndSet(null)).isEqualTo(InfinityColorSource.DYNAMIC)
    }

    @Test
    fun themeScreenContent_dynamicColorUnavailable_disablesSwitchButKeepsTouchTarget() {
        val selectedSource = AtomicReference<InfinityColorSource?>(null)

        composeRule.setContent {
            ThemeScreenContent(
                state = ThemeUiState(
                    preferences = InfinityThemePreferences(
                        mode = InfinityThemeMode.DARK,
                        colorSource = InfinityColorSource.DYNAMIC
                    ),
                    dynamicColorAvailable = false
                ),
                onModeSelect = {},
                onColorSourceSelect = { selectedSource.set(it) },
                onNavigateBack = {}
            )
        }

        // 验证不可用时，动态颜色开关为禁用状态，但仍保持 48dp 触摸无障碍目标
        composeRule.onNodeWithTag(TestTags.DYNAMIC_COLOR_SWITCH)
            .assertExists()
            .assertIsNotEnabled()
            .assertIsOff()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun themeScreenContent_rendersCorrectlyAt2xFontScale() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                ThemeScreenContent(
                    state = ThemeUiState(
                        preferences = InfinityThemePreferences(
                            mode = InfinityThemeMode.SYSTEM,
                            colorSource = InfinityColorSource.DYNAMIC
                        ),
                        dynamicColorAvailable = true
                    ),
                    onModeSelect = {},
                    onColorSourceSelect = {},
                    onNavigateBack = {}
                )
            }
        }

        // 在 2.0x 字号下，验证主要元素和模式仍然正常显示并且无障碍语义可查询
        composeRule.onNodeWithTag("theme_mode_picker").performClick()
        composeRule.onNodeWithTag(TestTags.MODE_SYSTEM).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.MODE_LIGHT).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.MODE_DARK).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.MODE_SYSTEM).performClick()
        composeRule.onNodeWithTag(TestTags.DYNAMIC_COLOR_SWITCH).assertIsDisplayed()
    }
}
