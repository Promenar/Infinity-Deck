package com.promenar.infinity.ui.hub

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import org.junit.jupiter.api.Test

class AgentProfileTest {
    private val model = ModelSelectionUiModel(
        selectionId = "a:shared",
        remoteModelId = "shared",
        displayName = "测试模型",
        providerName = "提供商",
        contextTokens = 128000,
        workload = ModelWorkload.GENERATIVE_TEXT,
        capabilityStates = mapOf(
            ModelCapability.REASONING to SupportState.UNSUPPORTED,
            ModelCapability.VISION_INPUT to SupportState.UNKNOWN,
            ModelCapability.TOOL_CALLING to SupportState.SUPPORTED,
        ),
        chatEndpointCompatible = SupportState.UNKNOWN,
    )

    @Test
    fun `只显示明确支持的能力且不通过负载类型推断对话`() {
        assertThat(model.agentCapabilities()).containsExactly(ModelCapability.TOOL_CALLING)
        assertThat(model.copy(chatEndpointCompatible = SupportState.SUPPORTED).agentCapabilities())
            .containsExactly(ModelCapability.CHAT_ENDPOINT, ModelCapability.TOOL_CALLING).inOrder()
    }

    @Test
    fun `同名远端模型需要唯一归属以免串用容量和能力`() {
        val other = model.copy(selectionId = "b:shared", contextTokens = 0)
        assertThat(listOf(model, other).agentProfileModel("b:shared")).isEqualTo(other)
        assertThat(listOf(model, other).agentProfileModel("shared")).isNull()
        assertThat(listOf(model).agentProfileModel("shared")).isEqualTo(model)
        assertThat(listOf(model).agentProfileModel(" ")).isNull()
    }
}
