package com.promenar.infinity.ui.hub

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import org.junit.Test

class AddAgentModelDisplayTest {

    private val sampleModels = listOf(
        ModelSelectionUiModel(
            selectionId = "extra_dba45b12-5897-4d17-9208-0123456789ab",
            remoteModelId = "deepseek-v4.1-flash",
            displayName = "DeepSeek V4.1 Flash",
            providerName = "DeepSeek 直连",
            contextTokens = 128_000,
            workload = ModelWorkload.GENERATIVE_TEXT,
            capabilityStates = emptyMap(),
            chatEndpointCompatible = SupportState.SUPPORTED,
            providerId = "extra_dba45b12-5897-4d17-9208-0123456789ab",
        ),
    )

    @Test
    fun `命中已解析模型时返回可读展示名与提供商副标题而非原始 UUID`() {
        val result = resolveAddAgentModelDisplay(
            modelId = "extra_dba45b12-5897-4d17-9208-0123456789ab",
            resolvedModels = sampleModels,
        )
        assertThat(result).isNotNull()
        assertThat(result!!.displayName).isEqualTo("DeepSeek V4.1 Flash")
        assertThat(result.providerName).isEqualTo("DeepSeek 直连")
        assertThat(result.brandModelId).isEqualTo("deepseek-v4.1-flash")
    }

    @Test
    fun `未命中列表且传入裸 extra UUID 时返回 null 回退到选择模型占位`() {
        val result = resolveAddAgentModelDisplay(
            modelId = "extra_dba45b12-5897-4d17-9208-ffffffffffff",
            resolvedModels = emptyList(),
        )
        assertThat(result).isNull()
    }

    @Test
    fun `复合前缀 extra_uuid 冒号模型标识在列表未加载时剥离不透明前缀`() {
        val result = resolveAddAgentModelDisplay(
            modelId = "extra_dba45b12-5897-4d17-9208-ffffffffffff:gemini-3.5-flash-lite",
            resolvedModels = emptyList(),
        )
        assertThat(result?.displayName).isEqualTo("gemini-3.5-flash-lite")
    }

    @Test
    fun `选择器回调带回的可读名称在列表未命中时优先保留`() {
        val result = resolveAddAgentModelDisplay(
            modelId = "extra_dba45b12-5897-4d17-9208-ffffffffffff",
            resolvedModels = emptyList(),
            selectedDisplayName = "Gemini 3.5 Flash Lite",
        )
        assertThat(result?.displayName).isEqualTo("Gemini 3.5 Flash Lite")
    }
}
