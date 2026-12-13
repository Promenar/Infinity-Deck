package com.promenar.infinity.navigation

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class ReleaseNavigationDeadRouteContractTest {

    @Test
    fun `发布导航图不保留无法进入的占位路由`() {
        val nativeUiRoot = findNativeUiRoot()
        val source = resolveSharedSource(nativeUiRoot, "navigation/NavGraph.kt").readText() + "\n" +
            resolveSharedSource(nativeUiRoot, "navigation/NavGraphAndroid.kt").readText()

        assertThat(source).doesNotContain("SESSION_SETTINGS_SHEET")
        assertThat(source).doesNotContain("WORKSPACE_SHEET")
        assertThat(source).doesNotContain("session_settings_sheet/{sessionId}")
        assertThat(source).doesNotContain("workspace_sheet/{sessionId}")
        assertThat(source).doesNotContain("PlaceholderScreen")
        assertThat(source).doesNotContain("SESSION_SETTINGS")
        assertThat(source).doesNotContain("SEARCH_CONFIG")
        assertThat(source).doesNotContain("DEVELOPER_PANEL")
        assertThat(source).doesNotContain("SessionSettingsScreen")
        assertThat(source).doesNotContain("SearchConfigScreen")
        assertThat(source).doesNotContain("DeveloperScreen")
    }
}
