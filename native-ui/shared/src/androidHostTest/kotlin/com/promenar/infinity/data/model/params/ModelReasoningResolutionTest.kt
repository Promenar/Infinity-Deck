package com.promenar.infinity.data.model.params

import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.ui.chat.chatReasoningControl
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ModelReasoningResolutionTest {
    private val compat = ProtocolType.Generic_OpenAI_Compat
    private val local = ProtocolType.Local

    @Test
    fun `混合思考家族按端点选择线格式`() {
        val models = listOf("google/gemma-4-31b-it-uncensored", "Qwen4-30B-A3B", "Qwen3-8B", "qwen3.6-plus")
        val endpoints = mapOf(
            "http://10.0.0.2:3010/v1" to ReasoningDialect.CHAT_TEMPLATE_ENABLE_THINKING,
            "https://vllm.example/v1" to ReasoningDialect.CHAT_TEMPLATE_ENABLE_THINKING,
            "http://127.0.0.1:11434/v1" to ReasoningDialect.OLLAMA_THINK,
            "http://ollama.lan/v1" to ReasoningDialect.OLLAMA_THINK,
            "https://openrouter.ai/api/v1" to ReasoningDialect.EFFORT,
        )
        for (model in models) {
            for ((endpoint, dialect) in endpoints) {
                val support = requireNotNull(resolveModelParameterProfile(compat, model, endpoint).reasoning)
                assertEquals(dialect, support.dialect, "$model / $endpoint")
                assertTrue(support.isToggleOnly && support.canDisable)
            }
            assertEquals(ReasoningDialect.LOCAL_TEMPLATE, resolveModelParameterProfile(local, model).reasoning?.dialect)
        }
        for (model in models.drop(1) + listOf("qwen-plus", "qwen-flash")) {
            for (host in listOf("dashscope.aliyuncs.com", "dashscope-intl.aliyuncs.com")) {
                assertEquals(ReasoningDialect.ENABLE_THINKING,
                    resolveModelParameterProfile(compat, model, "https://$host/compatible-mode/v1").reasoning?.dialect)
            }
        }
        assertEquals(ReasoningDialect.ENABLE_THINKING, resolveModelParameterProfile(compat, "qwen3.6-plus").reasoning?.dialect)
        assertEquals(ReasoningDialect.CHAT_TEMPLATE_ENABLE_THINKING, resolveModelParameterProfile(compat, "qwen4-30b").reasoning?.dialect)
        assertEquals(ReasoningDialect.GEMINI_BUDGET, resolveModelParameterProfile(ProtocolType.Google_Gemini, models.first()).reasoning?.dialect)
        assertFalse(resolveModelParameterProfile(local, models.first()).thinksByDefault)
        for (variant in listOf("thinking", "instruct", "coder")) {
            assertNull(resolveModelParameterProfile(compat, "qwen4-30b-$variant").reasoning)
            assertNull(resolveModelParameterProfile(local, "qwen4-30b-$variant").reasoning)
        }
        for (model in listOf("glm-4.5-air", "glm-5.2", "deepseek-v4-flash")) {
            assertEquals(ReasoningDialect.LOCAL_TEMPLATE, resolveModelParameterProfile(local, model).reasoning?.dialect)
        }
    }

    @Test
    fun `覆写 服务声明 模板 家族和未知兜底依次生效`() {
        val denied = ProviderReasoningMetadata(supported = false)
        val enabled = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE, defaultEnabled = false, canDisable = false)
        val fixed = LocalReasoningProfile(null, true, LocalReasoningTemplateKind.THINK_TAG)
        assertNull(resolveModelParameterProfile(compat, "gemma-4-12b-it", providerReasoning = denied).reasoning)
        val forced = resolveModelParameterProfile(compat, "gemma-4-12b-it",
            modelReasoningConfig = enabled, providerReasoning = denied)
        assertTrue(forced.reasoning!!.canDisable)
        assertFalse(forced.thinksByDefault)
        val introspected = resolveModelParameterProfile(local, "gemma-4-12b-it", localReasoning = fixed)
        assertNull(introspected.reasoning)
        assertTrue(introspected.thinksByDefault)
        val disabled = resolveModelParameterProfile(local, "gemma-4-12b-it",
            modelReasoningConfig = ModelReasoningConfig(ModelReasoningControlMode.NONE), localReasoning = fixed)
        assertFalse(disabled.thinksByDefault)
        assertNull(disabled.reasoning)
        assertNull(resolveModelParameterProfile(compat, "alias").reasoning)
        val declared = resolveModelParameterProfile(compat, "alias", "https://openrouter.ai/api/v1",
            providerReasoning = ProviderReasoningMetadata(acceptsReasoningParam = true, defaultEnabled = false))
        assertEquals(ReasoningDialect.EFFORT, declared.reasoning?.dialect)
        assertFalse(declared.thinksByDefault)
        val levels = resolveModelParameterProfile(compat, "alias", providerReasoning = ProviderReasoningMetadata(
            mandatory = true, defaultEffort = "high", supportedEfforts = listOf("high", "none", "low", "high", "bad"),
        )).reasoning!!
        assertEquals(listOf(ReasoningEffort.LOW, ReasoningEffort.HIGH), levels.levels)
        assertEquals(ReasoningEffort.HIGH, levels.defaultEffort)
        assertNull(levels.effective(ReasoningEffort.NONE))
        val override = resolveModelParameterProfile(compat, "alias", modelReasoningConfig =
            ModelReasoningConfig(ModelReasoningControlMode.LEVELS, levels = listOf("bad"))).reasoning!!
        assertEquals(listOf(ReasoningEffort.LOW, ReasoningEffort.MEDIUM, ReasoningEffort.HIGH), override.levels)
        assertEquals(ReasoningEffort.MEDIUM, override.defaultEffort)
        assertNull(resolveModelParameterProfile(ProtocolType.OpenAI_Responses, "alias", modelReasoningConfig =
            enabled.copy(wireMode = ModelReasoningWireMode.OLLAMA_THINK)).reasoning)
    }

    @Test
    fun `多档位覆写和服务声明为布尔方言家族选择强度字段`() {
        val endpoint = "https://vllm.example/v1"
        val levels = listOf("low", "medium", "high")
        val config = ModelReasoningConfig(ModelReasoningControlMode.LEVELS, ModelReasoningWireMode.AUTO, levels)
        for (model in listOf("gemma-4-31b-it-uncensored", "qwen4-35b-a3b")) {
            val support = requireNotNull(resolveModelParameterProfile(compat, model, endpoint, config).reasoning)
            assertEquals(ReasoningDialect.EFFORT, support.dialect, model)
            assertEquals(ReasoningEffort.LOW, support.effective(ReasoningEffort.LOW), model)
        }

        val declared = ProviderReasoningMetadata(supportedEfforts = levels)
        val endpoints = listOf(
            "gemma-4-31b-it-uncensored" to endpoint,
            "qwen3-8b" to endpoint,
            "qwen3-8b" to "https://dashscope.aliyuncs.com/compatible-mode/v1",
            "gemma-4-31b-it-uncensored" to "http://127.0.0.1:11434/v1",
        )
        for ((model, baseUrl) in endpoints) {
            val support = requireNotNull(resolveModelParameterProfile(compat, model, baseUrl, providerReasoning = declared).reasoning)
            assertEquals(ReasoningDialect.EFFORT, support.dialect, "$model / $baseUrl")
            assertEquals(listOf(ReasoningEffort.LOW, ReasoningEffort.MEDIUM, ReasoningEffort.HIGH), support.levels)
        }
    }

    @Test
    fun `多档位覆写和服务声明保留协议支持的厂商方言`() {
        val levels = listOf("low", "medium", "high")
        val config = ModelReasoningConfig(ModelReasoningControlMode.LEVELS, levels = levels)
        val declared = ProviderReasoningMetadata(supportedEfforts = levels)
        val cases = listOf(
            Triple(ProtocolType.Google_Gemini, "gemini-2.5-pro", ReasoningDialect.GEMINI_BUDGET),
            Triple(ProtocolType.Google_Gemini, "gemini-3-pro-preview", ReasoningDialect.GEMINI_LEVEL),
            Triple(ProtocolType.Google_VertexAI, "gemini-2.5-pro", ReasoningDialect.GEMINI_BUDGET),
            Triple(ProtocolType.Zhipu_GLM, "glm-5.2", ReasoningDialect.THINKING_TYPE),
            Triple(ProtocolType.Doubao_ByteDance, "deepseek-v4-flash", ReasoningDialect.THINKING_TYPE),
            Triple(ProtocolType.Anthropic_Messages, "claude-3-7-sonnet-20250219", ReasoningDialect.CLAUDE),
        )
        for ((protocol, model, dialect) in cases) {
            val label = "$model / $protocol"
            val overridden = resolveModelParameterProfile(protocol, model, "", modelReasoningConfig = config)
            val advertised = resolveModelParameterProfile(protocol, model, "", providerReasoning = declared)
            assertEquals(dialect, overridden.reasoning?.dialect, label)
            assertEquals(dialect, advertised.reasoning?.dialect, label)
        }
        assertEquals(ReasoningDialect.LOCAL_TEMPLATE,
            resolveModelParameterProfile(local, "gemma-4-31b-it-uncensored", modelReasoningConfig = config).reasoning?.dialect)
    }

    @Test
    fun `自动摘要覆盖可调 固定 未知与不支持`() {
        fun summary(id: String, marked: Boolean = false, metadata: ProviderReasoningMetadata? = null) =
            describeAutoReasoning(compat, id, null, marked, metadata, null)
        assertEquals(AutoReasoningSummaryKind.TOGGLE_ON, summary("gemma-4-e2b-it").kind)
        assertEquals(AutoReasoningSummaryKind.TOGGLE_OFF, summary("qwen-plus").kind)
        val multi = summary("alias", metadata = ProviderReasoningMetadata(supportedEfforts = listOf("low", "high")))
        assertEquals(AutoReasoningSummaryKind.LEVELS, multi.kind)
        assertEquals(2, multi.levelCount)
        assertEquals(ReasoningEffort.LOW, multi.defaultEffort)
        assertEquals(ReasoningDialect.EFFORT, multi.resolvedDialect)
        assertTrue(multi.canDisable)
        assertEquals(AutoReasoningSummaryKind.FIXED_ON, summary("alias",
            metadata = ProviderReasoningMetadata(mandatory = true)).kind)
        assertEquals(AutoReasoningSummaryKind.UNKNOWN_REASONING_MODEL, summary("alias", true).kind)
        assertEquals(AutoReasoningSummaryKind.UNSUPPORTED, summary("alias").kind)
        assertEquals(AutoReasoningSummaryKind.UNSUPPORTED, summary("alias", true, ProviderReasoningMetadata(supported = false)).kind)
    }

    @Test
    fun `会话控件采用本地自省和用户覆写`() {
        val provider = ProviderListItem(id = "local", name = "本地", protocolType = local, baseUrl = "", model = "rename.gguf")
        val profile = LocalReasoningProfile(ReasoningSupport(ReasoningDialect.LOCAL_TEMPLATE, emptyList(), true, ReasoningEffort.NONE), false)
        val model = ModelInfo("本地模型", "local::rename.gguf", "", true,
            providerId = provider.id, remoteModelId = "rename.gguf", localReasoning = profile)
        fun control(item: ModelInfo, effort: String? = null) =
            chatReasoningControl(item.id, listOf(provider), listOf(item), effort, null)
        assertEquals(ReasoningEffort.HIGH, control(model)?.toggled())
        assertTrue(control(model, "high")!!.isThinking)
        assertNull(control(model, "high")!!.toggled())
        assertNull(control(model.copy(reasoningConfig = ModelReasoningConfig(ModelReasoningControlMode.NONE))))
    }

    @Test
    fun `配置编解码容忍新增键及损坏数据`() {
        val config = ModelReasoningConfig(ModelReasoningControlMode.LEVELS, levels = listOf("high", "low"))
        assertEquals(config, decodeModelReasoningConfig(encodeModelReasoningConfig(config).dropLast(1) + ""","future":1}"""))
        assertNull(decodeModelReasoningConfig("{"))
        val metadata = ProviderReasoningMetadata(acceptsReasoningParam = true, defaultEnabled = false)
        assertEquals(metadata, decodeProviderReasoningMetadata(encodeProviderReasoningMetadata(metadata)))
        assertNull(decodeProviderReasoningMetadata("""{"supported":42}"""))
    }
}
