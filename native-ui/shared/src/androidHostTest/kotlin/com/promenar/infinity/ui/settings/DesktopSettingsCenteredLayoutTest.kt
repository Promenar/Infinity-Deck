package com.promenar.infinity.ui.settings

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.settingsCenteredExtraHorizontalPadding
import com.promenar.infinity.ui.common.settingsDetailInsets
import com.promenar.infinity.ui.common.sequenceRailWidth
import com.promenar.infinity.ui.common.sectionTitleOffset
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/** 设置详情栏、专用页面及移动端边界单元测试与契约回归。 */
class DesktopSettingsCenteredLayoutTest {
    private val nativeUiRoot = findNativeUiRoot()

    @Test
    fun `大屏桌面设置正文按可用空间舒展，左右留白与题签随窗口变化`() {
        val max = InfinitySpacing.SettingsMaxWidth
        val pane = settingsDetailInsets(1322.dp, max, desktopRoot = true)
        assertThat(pane.start.value).isWithin(.01f).of(96.8f)
        assertThat(pane.end.value).isWithin(.01f).of(153.2f)
        assertThat(sequenceRailWidth(1040.dp, 1f, true)).isEqualTo(204.dp)
        assertThat(sequenceRailWidth(640.dp, 1f, true)).isEqualTo(152.dp)
        assertThat(sequenceRailWidth(800.dp, 1.25f, true)).isEqualTo(190.dp)
        assertThat(sequenceRailWidth(799.dp, 1.25f, true)).isEqualTo(0.dp)
        var previous = 0f
        for (width in 440..3200) {
            val insets = settingsDetailInsets(width.dp, max, desktopRoot = true)
            val span = width - insets.start.value - insets.end.value - 32
            assertThat(insets.start.value).isAtLeast(0f)
            assertThat(insets.end.value).isAtLeast(insets.start.value)
            assertThat(span).isAtMost(1080.01f)
            assertThat(span).isAtLeast(previous - .001f)
            if (width > 440) assertThat(span - previous).isAtMost(1.001f)
            previous = span
        }
    }

    @Test
    fun `专用宽度不参与舒展，非桌面根页保持对称边距`() {
        for (limit in listOf(Dp.Unspecified, 1160.dp)) {
            val desktop = settingsDetailInsets(1556.dp, limit, true)
            val normal = settingsDetailInsets(1556.dp, limit, false)
            assertThat(desktop).isEqualTo(normal)
            assertThat(desktop.start).isEqualTo(settingsCenteredExtraHorizontalPadding(1556.dp, limit))
        }
        val mobile = settingsDetailInsets(1322.dp, InfinitySpacing.SettingsMaxWidth, false)
        assertThat(mobile.start).isEqualTo(255.dp)
        assertThat(mobile.end).isEqualTo(255.dp)
    }

    @Test
    fun `滚动跟随从顶栏下缘开始，题签不越过当前分组`() {
        assertThat(sectionTitleOffset(80f, 64f, 500, 80)).isEqualTo(0)
        assertThat(sectionTitleOffset(-32f, 64f, 500, 80)).isEqualTo(96)
        assertThat(sectionTitleOffset(-500f, 64f, 500, 80)).isEqualTo(420)
        assertThat(sectionTitleOffset(-8f, 64f, 70, 80)).isEqualTo(0)
    }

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
    fun `非桌面根页保留原有对称阅读宽度`() {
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
