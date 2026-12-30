package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import org.junit.Test

class SpectrumModelIndexTest {
    private val tools = ModelCapability.TOOL_CALLING
    private val vision = ModelCapability.VISION_INPUT
    private val labels = SpectrumLabels(
        types = mapOf("chat" to "对话", "reasoning" to "推理", "image" to "生图"),
        features = mapOf(tools to "工具", vision to "视觉", ModelCapability.REASONING to "推理"),
        unknownContext = "上下文未知",
        unknownFeatures = "能力未知",
        noFeatures = "无扩展能力",
        separator = "、",
    )

    private fun model(
        id: String,
        tokens: Int? = null,
        states: Map<ModelCapability, SupportState> = emptyMap(),
        provider: String = "a",
    ) = ModelSelectionUiModel(
        selectionId = id,
        remoteModelId = "remote",
        displayName = "Nova",
        providerName = "云端",
        providerId = provider,
        contextTokens = tokens,
        workload = ModelWorkload.GENERATIVE_TEXT,
        capabilityStates = states,
        chatEndpointCompatible = SupportState.SUPPORTED,
    )

    private fun index(vararg models: ModelSelectionUiModel) =
        SpectrumModelIndex(models.toList(), labels) { it.providerName }

    @Test
    fun contextOrderIsStableAndFilteringKeepsTheFullScale() {
        val catalog = index(
            model("zero", 0), model("one", 1024), model("none"), model("two", 1024),
            model("large", 8192), model("negative", -2),
        )
        assertThat(catalog.rows.map { it.model.selectionId })
            .containsExactly("large", "one", "two", "zero", "none", "negative").inOrder()
        assertThat(catalog.filter("1k").map { it.model.selectionId }).containsExactly("one", "two").inOrder()
        assertThat(catalog.upperBound).isEqualTo(8192)
        val unknown = catalog.filter("上下文未知")
        assertThat(unknown.map { it.model.selectionId }).containsExactly("zero", "none", "negative").inOrder()
        assertThat(unknown.mapNotNull { it.context }).isEmpty()
        assertThat(index(model("zero", 0), model("negative", -1)).upperBound).isEqualTo(0)
        assertThat(index().upperBound).isEqualTo(0)
    }

    @Test
    fun searchesAllTermsAndIntersectsOnlyConfirmedFeatures() {
        val both = model("pick", 32768, mapOf(
            tools to SupportState.SUPPORTED,
            vision to SupportState.SUPPORTED,
            ModelCapability.REASONING to SupportState.SUPPORTED,
        ))
        val partial = model("partial", states = mapOf(tools to SupportState.SUPPORTED, vision to SupportState.UNKNOWN))
        val catalog = index(both, partial, model("other"))
        assertThat(catalog.filter("  unknown-model  ")).isEmpty()
        assertThat(catalog.filter("  nOVa  云端\tREMOTE 对话  工具 推理 32K", setOf(tools, vision)).single().model)
            .isEqualTo(both)
        assertThat(catalog.filter("pICk vision_input").single().model).isEqualTo(both)
        assertThat(catalog.filter("partial", setOf(vision))).isEmpty()
        assertThat(catalog.filter("能力未知").single().model.selectionId).isEqualTo("other")
        assertThat(index(partial).available).containsExactly(tools)
    }

    @Test
    fun unsupportedRequiresExplicitNegativeEvidenceForEveryFeature() {
        val allOff = labels.features.keys.associateWith { SupportState.UNSUPPORTED }
        val catalog = index(model("off", states = allOff), model("missing", states = allOff - tools))
        assertThat(catalog.available).isEmpty()
        assertThat(catalog.filter("无扩展能力").single().model.selectionId).isEqualTo("off")
        assertThat(catalog.filter("能力未知").single().model.selectionId).isEqualTo("missing")
    }

    @Test
    fun providerAndSelectionCollisionsStayDistinctAfterFiltering() {
        val catalog = index(model("first"), model("second"), model("third", provider = "west"))
        assertThat(catalog.providers).containsExactly("云端 / a", "云端 / west")
        assertThat(catalog.filter("first").single().id).isEqualTo("first / remote")
        assertThat(catalog.filter("second").single().id).isEqualTo("second / remote")
        assertThat(catalog.filter("west").single().id).isEqualTo("remote")
        assertThat(catalog.filter("", origin = "云端 / west").single().model.selectionId).isEqualTo("third")
    }

    @Test
    fun modelPurposeLimitsTheCatalogBeforeBuildingTheScale() {
        val image = model("image", 8192).copy(workload = ModelWorkload.IMAGE_GENERATION)
        val models = listOf(model("chat", 65536), image)
        val catalog = index(*models.filter { it.matchesModelPickerFilter("cloud_image") }.toTypedArray())
        assertThat(catalog.upperBound).isEqualTo(8192)
        assertThat(catalog.filter("生图").single().model).isEqualTo(image)
    }
}
