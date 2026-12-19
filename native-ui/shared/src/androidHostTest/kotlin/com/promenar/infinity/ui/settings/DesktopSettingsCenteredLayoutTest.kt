package com.promenar.infinity.ui.settings

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.settingsCenteredExtraHorizontalPadding
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/** 桌面设置页居中共享骨架（780dp 阅读柱 + 紧凑侧栏保留品牌动画与头像）单元测试与契约回归。 */
class DesktopSettingsCenteredLayoutTest {
    private val nativeUiRoot = findNativeUiRoot()

    @Test
    fun `窄屏与移动端下居中额外边距为零保持像素级零变化`() {
        assertThat(settingsCenteredExtraHorizontalPadding(360.dp, InfinitySpacing.SettingsMaxWidth))
            .isEqualTo(0.dp)
        assertThat(settingsCenteredExtraHorizontalPadding(411.dp, InfinitySpacing.SettingsMaxWidth))
            .isEqualTo(0.dp)
        assertThat(settingsCenteredExtraHorizontalPadding(780.dp, InfinitySpacing.SettingsMaxWidth))
            .isEqualTo(0.dp)
        // 临界值 780 + 16 * 2 = 812dp 仍为 0dp
        assertThat(settingsCenteredExtraHorizontalPadding(812.dp, InfinitySpacing.SettingsMaxWidth))
            .isEqualTo(0.dp)
    }

    @Test
    fun `宽屏桌面下动态折算对称外边距使正文卡片稳定收敛为 780dp`() {
        // 1440dp 窗口去除 64dp 导航轨与 272dp 左目录后右栏 1104dp
        val extra1440 = settingsCenteredExtraHorizontalPadding(1104.dp, InfinitySpacing.SettingsMaxWidth)
        assertThat(extra1440).isEqualTo(146.dp)
        assertThat(1104.dp - (extra1440 + InfinitySpacing.ScreenHorizontal) * 2)
            .isEqualTo(InfinitySpacing.SettingsMaxWidth)

        // 1892dp 超宽窗口右栏 1556dp
        val extra1892 = settingsCenteredExtraHorizontalPadding(1556.dp, InfinitySpacing.SettingsMaxWidth)
        assertThat(extra1892).isEqualTo(372.dp)
        assertThat(1556.dp - (extra1892 + InfinitySpacing.ScreenHorizontal) * 2)
            .isEqualTo(InfinitySpacing.SettingsMaxWidth)
    }

    @Test
    fun `全画布设置页传入 Unspecified 时关闭居中收束`() {
        assertThat(settingsCenteredExtraHorizontalPadding(2560.dp, Dp.Unspecified))
            .isEqualTo(0.dp)
        val kgSource = resolveSharedSource(nativeUiRoot, "ui/rag/KnowledgeGraphScreen.kt").readText()
        val wallpaperSource = resolveSharedSource(nativeUiRoot, "ui/settings/WallpaperSettingsScreen.kt").readText()
        assertThat(kgSource).contains("maxContentWidth = Dp.Unspecified")
        assertThat(wallpaperSource).contains("maxContentWidth = Dp.Unspecified")
    }

    @Test
    fun `桌面设置双栏保留品牌动画与头像同时开启紧凑侧栏`() {
        val twoPaneSource = resolveSharedSource(nativeUiRoot, "ui/settings/SettingsTwoPane.kt").readText()
        val homeSource = resolveSharedSource(nativeUiRoot, "ui/hub/UserSettingsHomeScreen.kt").readText()
        assertThat(twoPaneSource).contains("DesktopSettingsListPaneWidth = 272.dp")
        assertThat(twoPaneSource).contains("LocalSettingsMasterSidebarCompact provides isDesktop")
        assertThat(homeSource).contains("UserProfileHeader(")
        assertThat(homeSource).contains("LedMorphWordmark(")
        assertThat(homeSource).contains("LocalSettingsMasterSidebarCompact.current")
    }
}
