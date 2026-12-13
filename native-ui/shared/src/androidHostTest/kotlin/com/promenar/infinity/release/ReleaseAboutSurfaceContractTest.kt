package com.promenar.infinity.release

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class ReleaseAboutSurfaceContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    @Test
    fun `发行版关于入口保持纯标题且不进入开发者面板`() {
        val settings = source("ui/hub/UserSettingsHomeScreen.kt") + "\n" +
            source("ui/hub/UserSettingsHomeScreenAndroid.kt")
        val navGraph = source("navigation/NavGraph.kt") + "\n" +
            source("navigation/NavGraphAndroid.kt")

        assertThat(settings).contains("Res.string.settings_about_infinity")
        assertThat(settings).doesNotContain("R.string.settings_version, state.versionName")
        assertThat(settings).doesNotContain("Res.string.settings_version, state.versionName")
        assertThat(settings).doesNotContain("onNavigateToSecondary(\"developer_panel\")")
        assertThat(navGraph).doesNotContain("DEVELOPER_PANEL")
    }

    private fun source(relative: String): String =
        resolveSharedSource(nativeUiRoot, relative).readText()
}
