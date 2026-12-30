package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class ChatE2eSeamContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    @Test
    fun `提供商切换E2E具有真实控件锚点和Coordinator注入边界`() {
        val screen = resolveSharedSource(nativeUiRoot, "ui/chat/ChatScreen.kt").readText()
        val settings = resolveSharedSource(nativeUiRoot, "ui/chat/SessionSettingsSheet.kt").readText()
        val route = resolveSharedSource(nativeUiRoot, "ui/chat/ChatRoute.kt").readText()
        val routeAndroid = resolveSharedSource(nativeUiRoot, "ui/chat/ChatRouteAndroid.kt").readText()

        assertThat(screen).contains("UiTags.CHAT_OPTIONS")
        assertThat(screen).contains("UiTags.CHAT_SESSION_SETTINGS")
        assertThat(screen).contains("UiTags.CHAT_INPUT")
        assertThat(settings).contains("SpectrumModelList(")
        val list = resolveSharedSource(nativeUiRoot, "ui/common/SpectrumModelList.kt").readText()
        assertThat(list).contains("UiTags.CHAT_MODEL_LIST")
        assertThat(list).contains("UiTags.chatModelOption(model.selectionId)")
        assertThat(routeAndroid).contains("fun withGenerationCoordinator(")
        assertThat(routeAndroid).contains("generationCoordinatorOverride = generationCoordinator")
        assertThat(route).doesNotContain("Registry")
        assertThat(routeAndroid).doesNotContain("Registry")
    }

    @Test
    fun `动态模型锚点保留完整稳定ID`() {
        assertThat(UiTags.chatModelOption("provider-a::model/x"))
            .isEqualTo("chat_model_option:provider-a::model/x")
    }
}
