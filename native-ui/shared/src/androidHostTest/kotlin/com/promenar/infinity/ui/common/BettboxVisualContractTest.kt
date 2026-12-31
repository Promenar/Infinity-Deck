package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class BettboxVisualContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    private fun common(fileName: String): String =
        resolveSharedSource(nativeUiRoot, "ui/common/$fileName").readText()

    private fun ui(fileName: String): String =
        resolveSharedSource(nativeUiRoot, "ui/$fileName").readText()

    @Test
    fun `设置分组应使用 Bettbox 式 surfaceContainer 圆角连续列表`() {
        val section = common("InfinitySettingsSection.kt")
        val group = common("BettboxListGroup.kt")

        assertThat(section).contains("BettboxListGroup(")
        assertThat(group).contains("MaterialTheme.colorScheme.surfaceContainerLow")
        assertThat(group).contains("RoundedCornerShape(20.dp)")
        assertThat(section).contains("groupHorizontalPadding")
        assertThat(section).contains("InfinitySpacing.SectionGap")
    }

    @Test
    fun `设置行应共享紧凑布局与二十 dp 图标令牌`() {
        val item = common("InfinitySettingsItem.kt")

        assertThat(item).contains("InfinitySettingsRowLayout(")
        assertThat(item).doesNotContain("ListItem(")
        assertThat(item).contains("InfinitySpacing.RowIconSize")
        assertThat(item).contains("InfinitySpacing.RowIconGap")
    }

    @Test
    fun `浮屿的光学底面仅在当前首页开启并与文字分层绘制`() {
        val frame = ui("MainTabScaffold.kt")
        val tabs = ui("IslandNavigation.kt")
        assertThat(frame).contains("showPlate && LocalInfinityMotionStyles.current.surface == ComposerSurfaceStyle.FROSTED")
        assertThat(frame).contains(".backdropSource(source)")
        assertThat(tabs).contains("platformRuntimeShaderEffect(")
        assertThat(tabs).contains("platformBlurEffect(")
        assertThat(tabs).contains("Role.Tab")
        assertThat(tabs).contains("awaitEachGesture")
        assertThat(tabs).contains("rememberAnimationsEnabled()")
    }
}
