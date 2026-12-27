package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.navigation.NavDestinations
import org.junit.jupiter.api.Test

class SettingsTwoPaneRootSelectionTest {

    @Test
    fun `右列实际栈底与目标根路由不同时必须执行整栈替换而非空操作回退`() {
        // 典型回归：后台保活设置页实际停留在跨设备同步，外部深链跳至录音整理设置。
        assertThat(
            resolveSettingsPaneRootAction(
                targetRoute = NavDestinations.RECORDING_SETTINGS,
                actualPaneRootRoute = NavDestinations.CROSS_DEVICE_SYNC,
                actualCurrentRoute = NavDestinations.CROSS_DEVICE_SYNC,
            ),
        ).isEqualTo(SettingsPaneRootAction.REPLACE_ROOT)

        // 右列尚无记录的栈底条目时同样强制替换导航，避免静默跳过。
        assertThat(
            resolveSettingsPaneRootAction(
                targetRoute = NavDestinations.RECORDING_SETTINGS,
                actualPaneRootRoute = null,
                actualCurrentRoute = null,
            ),
        ).isEqualTo(SettingsPaneRootAction.REPLACE_ROOT)
    }

    @Test
    fun `右列已在目标根页时无操作，位于其下级子页时弹回该根页`() {
        assertThat(
            resolveSettingsPaneRootAction(
                targetRoute = NavDestinations.RECORDING_SETTINGS,
                actualPaneRootRoute = NavDestinations.RECORDING_SETTINGS,
                actualCurrentRoute = NavDestinations.RECORDING_SETTINGS,
            ),
        ).isEqualTo(SettingsPaneRootAction.NO_OP)

        assertThat(
            resolveSettingsPaneRootAction(
                targetRoute = NavDestinations.PROVIDER_LIST,
                actualPaneRootRoute = NavDestinations.PROVIDER_LIST,
                actualCurrentRoute = NavDestinations.providerModels("p1"),
            ),
        ).isEqualTo(SettingsPaneRootAction.POP_TO_ROOT)
    }
}
