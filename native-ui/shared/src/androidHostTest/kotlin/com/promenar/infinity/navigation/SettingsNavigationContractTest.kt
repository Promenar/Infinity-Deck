package com.promenar.infinity.navigation

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class SettingsNavigationContractTest {
    private val nativeUiRoot = findNativeUiRoot()
    private val navDestinationsSource = resolveSharedSource(nativeUiRoot, "navigation/NavGraph.kt").readText()
    private val navGraphSource = resolveSharedSource(nativeUiRoot, "navigation/NavGraphAndroid.kt").readText()

    @Test
    fun `navigation targets contain provider_list and default_models`() {
        assertThat(navDestinationsSource).contains("const val THEME_CONFIG = \"theme_config\"")
        assertThat(navDestinationsSource).contains("const val PROVIDER_LIST = \"provider_list\"")
        assertThat(navDestinationsSource).contains("const val DEFAULT_MODELS = \"default_models\"")
        assertThat(navDestinationsSource).contains("const val COMFY_HUB = \"comfy_hub\"")
        assertThat(navDestinationsSource).contains("const val PROVIDER_FORM = \"provider_form?providerId={providerId}\"")
        assertThat(navDestinationsSource).contains("const val PROVIDER_MODELS = \"provider_models/{providerId}\"")
        assertThat(navGraphSource).contains("NavDestinations.PROVIDER_LIST")
        assertThat(navGraphSource).contains("NavDestinations.DEFAULT_MODELS")
    }

    @Test
    fun `navigation graph registers provider_list and default_models composables`() {
        assertThat(navGraphSource).contains("composablePage(NavDestinations.PROVIDER_LIST)")
        assertThat(navGraphSource).contains("composablePage(NavDestinations.DEFAULT_MODELS)")
    }

    @Test
    fun `navigation graph wires provider_list destinations properly`() {
        assertThat(navGraphSource).contains("ProviderListScreen(")
        assertThat(navGraphSource).contains("DefaultModelsScreen(")
    }
}
