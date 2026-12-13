package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Test

class BettboxVisualContractTest {
    private fun common(fileName: String): String = Files.readAllBytes(
        Path.of("shared/src/androidMain/kotlin/com/promenar/infinity/ui/common/$fileName"),
    ).toString(Charsets.UTF_8)

    private fun ui(fileName: String): String = Files.readAllBytes(
        Path.of("shared/src/androidMain/kotlin/com/promenar/infinity/ui/$fileName"),
    ).toString(Charsets.UTF_8)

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
    fun `底栏应使用 Bettbox 式静态选中容器而非水滴形变`() {
        val navigation = ui("MainTabScaffold.kt")

        assertThat(navigation).contains("RoundedCornerShape(36.dp)")
        assertThat(navigation).contains("MaterialTheme.colorScheme.surfaceContainer")
        assertThat(navigation).contains("MaterialTheme.colorScheme.selectionIndicator()")
        assertThat(navigation).contains("MaterialTheme.colorScheme.onSelectionIndicator")
        assertThat(navigation).contains("tween(durationMillis = 250)")
        assertThat(navigation).doesNotContain("fluidNavigationIndicatorScale")
    }

    @Test
    fun `底栏标签的触摸波纹应先裁切为胶囊再建立可选择交互`() {
        val navigation = ui("MainTabScaffold.kt")
        val tabSurface = navigation.substringAfter("AppTab.entries.forEach { tab ->")
            .substringAfter("Surface(")
            .substringBefore(".semantics { contentDescription = label }")

        assertThat(tabSurface).contains(".clip(CircleShape)")
        assertThat(tabSurface.indexOf(".clip(CircleShape)"))
            .isLessThan(tabSurface.indexOf(".selectable("))
    }
}
