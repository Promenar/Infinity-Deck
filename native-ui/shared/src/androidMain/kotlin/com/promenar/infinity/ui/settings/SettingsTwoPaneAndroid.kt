package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import com.promenar.infinity.navigation.SettingsNavigator
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.hub.UserSettingsHomeScreen

/** Android 双栏设置兼容重载：默认以 Android [UserSettingsHomeScreen] 作为左栏目录。 */
@Composable
internal fun SettingsTwoPane(
    state: MainTabsState,
    onNavigateToSecondary: (String) -> Unit,
    paneGraph: NavGraphBuilder.(SettingsNavigator) -> Unit,
) {
    SettingsTwoPane(
        state = state,
        onNavigateToSecondary = onNavigateToSecondary,
        paneGraph = paneGraph,
        homeContent = { openSecondary, selectedRoute ->
            UserSettingsHomeScreen(
                onNavigateToSecondary = openSecondary,
                selectedRoute = selectedRoute,
            )
        },
    )
}
