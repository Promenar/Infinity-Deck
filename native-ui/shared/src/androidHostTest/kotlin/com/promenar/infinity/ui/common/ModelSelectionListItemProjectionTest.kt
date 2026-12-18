package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import org.junit.Test

class ModelSelectionListItemProjectionTest {
    @Test
    fun `未知工作负载即使支持推理也保持未分类且不参与聊天选择`() {
        val model = ModelSelectionUiModel(
            selectionId = "default::future-reasoning-model",
            remoteModelId = "future-reasoning-model",
            displayName = "未分类模型",
            providerName = "测试提供商",
            contextTokens = null,
            workload = ModelWorkload.UNKNOWN,
            capabilityStates = mapOf(ModelCapability.REASONING to SupportState.SUPPORTED),
            chatEndpointCompatible = SupportState.UNKNOWN,
        )

        assertThat(model.normalizedTypeKey()).isEqualTo("unknown")
        assertThat(model.isChatSelectionCandidate()).isFalse()
    }
}
