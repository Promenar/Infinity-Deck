package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.params.SamplingParam
import com.promenar.infinity.ui.common.params.SamplingParamLayout
import org.junit.Test

class SpectrumSessionTest {
    @Test
    fun `切换会话或模型不能沿用上一次窗口估算`() {
        val session = Session(id = "s1", agentId = "a", modelId = "p::m")
        val estimate = ChatViewModel.TokenIndicatorState(
            used = 1024, max = 4096, capacityKnown = true,
            estimatedSessionId = session.id, estimatedModelId = session.modelId,
        )
        assertThat(estimate.forSession(session)).isEqualTo(estimate)
        assertThat(estimate.forSession(session.copy(id = "s2"))).isNull()
        assertThat(estimate.forSession(session.copy(modelId = "q::m"))).isNull()
        assertThat(estimate.forSession(null)).isNull()
    }

    @Test
    fun `容量未知或无效时不画用量和阈值刻度`() {
        assertThat(sessionUsageRatio(2048, 128000, capacityKnown = false)).isNull()
        assertThat(sessionUsageRatio(2048, 0, capacityKnown = true)).isNull()
        assertThat(sessionUsageRatio(-1, 4096, capacityKnown = true)).isNull()
    }

    @Test
    fun `真实窗口允许恰为128K且超限时只截断刻度`() {
        assertThat(sessionUsageRatio(64000, 128000, capacityKnown = true)).isEqualTo(.5f)
        assertThat(sessionUsageRatio(0, 4096, capacityKnown = true)).isEqualTo(0f)
        assertThat(sessionUsageRatio(9000, 4096, capacityKnown = true)).isEqualTo(1f)
    }

    @Test
    fun `按模型分组且不适用参数只出现一次`() {
        val layout = SamplingParamLayout(
            visible = listOf(SamplingParam.TEMPERATURE, SamplingParam.TOP_K, SamplingParam.MAX_TOKENS),
            notApplicable = listOf(SamplingParam.FREQUENCY_PENALTY),
        )
        val groups = sessionParamGroups(layout)
        assertThat(groups.size).isEqualTo(2)
        assertThat(groups.flatMap { it.visible }).containsExactlyElementsIn(layout.visible).inOrder()
        assertThat(groups.first().notApplicable).isEmpty()
        assertThat(groups.last().notApplicable).isEqualTo(layout.notApplicable)
    }

    @Test
    fun `只有一类参数时不造空组`() {
        for (params in listOf(listOf(SamplingParam.TOP_P), listOf(SamplingParam.MAX_TOKENS), emptyList())) {
            val layout = SamplingParamLayout(params, listOf(SamplingParam.REPETITION_PENALTY))
            assertThat(sessionParamGroups(layout)).containsExactly(layout)
        }
    }
}
