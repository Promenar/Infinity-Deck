package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 契约测试：锁定全站统一悬浮菜单组件规范与各页面使用契约。
 * 1. InfinityDropdownMenu 必须满足 经纬同心圆角、图标轴、明暗主题与宽度规范；
 * 2. 设置、智能体与对话页面统一使用 InfinityDropdownMenu。
 */
class InfinityDropdownMenuContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun commonSource(name: String): String =
        resolveSharedSource(nativeUiRoot, "ui/common/$name.kt").readText()

    private fun screenSource(subpath: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$subpath.kt").readText()

    @Test
    fun `下拉菜单和右键菜单共用经纬同心圆角与图标轴，保留专用菜单的黑曜石配色`() {
        val source = commonSource("InfinityDropdownMenu")
        assertThat(source).contains("limits.maxHeightPx")
        val desktop = nativeUiRoot.resolve("shared/src/desktopMain/kotlin/com/promenar/infinity/ui/common/DesktopTextContextMenuProvider.kt").readText()
        assertThat(desktop).contains("limits.maxHeightPx")
        assertThat(desktop).contains("bringIntoView()")
        assertThat(source).contains("MenuCornerRadius = 10.dp")
        assertThat(source).contains("MenuInnerPadding = 5.dp")
        assertThat(source).contains("RoundedCornerShape(MenuCornerRadius - MenuInnerPadding)")
        assertThat(source).contains("MenuAxis = 37.dp")
        assertThat(source).contains("if (dark && !scheme.isPureBlack) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest")
        assertThat(source).contains("LocalDeckSurfaces.current.menuContainer")
        assertThat(source).contains("minWidth: Dp = 212.dp")
        assertThat(source).contains("MenuMaxWidth = 316.dp")
        assertThat(source).contains("MenuItemMinHeight = 48.dp")
        assertThat(source).contains("DesktopMenuItemMinHeight = 35.dp")
        assertThat(source).contains("Popup(")
    }

    @Test
    fun `长按菜单关闭时按住点不随 expanded 重算，退场停在原位`() {
        val menu = commonSource("InfinityDropdownMenu").substringAfter("fun InfinityDropdownMenu(")
        assertThat(menu).contains("openPoint.resolve(expanded, touch?.windowPoint)")
        assertThat(menu).doesNotContain("takeIf { expanded }")
    }

    @Test
    fun `设置与对话页面全部收敛至 InfinityDropdownMenu`() {
        val providerList = screenSource("settings/ProviderListScreen")
        val providerModels = screenSource("settings/ProviderModelsScreen")
        val agentHub = screenSource("hub/AgentHubScreen")
        val pipelineBubble = screenSource("chat/PipelineBubble")
        val chatScreen = screenSource("chat/ChatScreen")

        assertThat(providerList).contains("InfinityDropdownMenu(")
        assertThat(providerModels).contains("InfinityDropdownMenu(")
        assertThat(agentHub).contains("InfinityDropdownMenu(")
        assertThat(pipelineBubble).contains("InfinityDropdownMenu(")
        assertThat(chatScreen).contains("InfinityDropdownMenu(")
    }
}
