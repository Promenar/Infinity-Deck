package com.promenar.infinity.data.remote.protocol

import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.params.ModelReasoningControlMode
import com.promenar.infinity.data.model.params.ModelReasoningWireMode
import com.promenar.infinity.data.model.params.ProviderReasoningMetadata
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ReasoningWireDialectTest {
    private fun request(model: String, effort: ReasoningEffort? = ReasoningEffort.NONE) =
        PromptRequest(listOf(ProtocolMessage("user", "你好")), model = model, reasoningEffort = effort)

    private suspend fun payload(request: PromptRequest, protocol: (HttpClient) -> LlmProtocol): JsonObject {
        var body: ByteArray? = null
        val client = HttpClient(MockEngine {
            body = it.body.toByteArray()
            val path = it.url.toString().substringBefore('?')
            val response = when {
                path.endsWith("/responses") -> """{"status":"completed","output_text":"ok"}"""
                path.endsWith("/messages") -> """{"stop_reason":"end_turn","content":[{"type":"text","text":"ok"}]}"""
                path.endsWith(":generateContent") -> """{"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":"ok"}]}}]}"""
                else -> """{"choices":[{"finish_reason":"stop","message":{"content":"ok"}}]}"""
            }
            respond(response, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        })
        try {
            assertEquals("ok", protocol(client).sendPromptSync(request.copy(stream = false)).content)
        } finally {
            client.close()
        }
        return Json.parseToJsonElement(checkNotNull(body).decodeToString()).jsonObject
    }

    private fun JsonObject.read(vararg path: String): String? =
        path.fold(this as JsonElement?) { value, key -> (value as? JsonObject)?.get(key) }
            ?.jsonPrimitive?.content

    @Test
    fun `Chat Completions 和兼容协议输出各端点实际字段`() = runTest {
        val gemma = "gemma-4-12b-it"
        val templated = payload(request(gemma)) { OpenAIProtocol("https://gateway.test/v1", "test", gemma, it) }
        assertEquals("false", templated.read("chat_template_kwargs", "enable_thinking"))

        val qwen = "qwen4-30b"
        val endpoints = mapOf(
            "http://localhost:11434/v1" to ("think" to "false"),
            "https://dashscope.aliyuncs.com/compatible-mode/v1" to ("enable_thinking" to "false"),
            "https://openrouter.ai/api/v1" to ("reasoning_effort" to "none"),
        )
        for ((endpoint, field) in endpoints) {
            val sent = payload(request(qwen)) {
                GenericOpenAICompatProtocol(endpoint, "test", qwen, ProtocolType.Generic_OpenAI_Compat, it)
            }
            assertEquals(field.second, sent.read(field.first))
            assertEquals(setOf(field.first), sent.keys.intersect(setOf("think", "enable_thinking", "reasoning_effort", "chat_template_kwargs")))
        }
        val override = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE, ModelReasoningWireMode.THINKING_TYPE)
        val forced = payload(request("renamed", ReasoningEffort.LOW)) {
            GenericOpenAICompatProtocol("https://gateway.test/v1", "test", "renamed", ProtocolType.Generic_OpenAI_Compat, it,
                modelReasoningConfig = override)
        }
        assertEquals("enabled", forced.read("thinking", "type"))
        assertFalse("reasoning_effort" in forced)
    }

    @Test
    fun `Responses Anthropic 和 Gemini 采用覆写与服务声明`() = runTest {
        val off = ModelReasoningConfig(ModelReasoningControlMode.NONE)
        val toggleEffort = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE, ModelReasoningWireMode.REASONING_EFFORT)
        val responses = payload(request("renamed", ReasoningEffort.HIGH)) {
            OpenAIResponsesProtocol("https://api.openai.com", "test", "renamed", it, modelReasoningConfig = toggleEffort)
        }
        assertEquals("high", responses.read("reasoning", "effort"))
        val anthropic = payload(request("claude-sonnet-5").copy(reasoning = true)) {
            AnthropicProtocol("https://api.anthropic.com", "test", "claude-sonnet-5", httpClient = it, modelReasoningConfig = off)
        }
        assertFalse("thinking" in anthropic)
        val on = payload(request("renamed", ReasoningEffort.HIGH)) {
            AnthropicProtocol("https://api.anthropic.com", "test", "renamed", httpClient = it,
                modelReasoningConfig = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE))
        }
        assertEquals("enabled", on.read("thinking", "type"))
        val gemini = payload(request("renamed", ReasoningEffort.HIGH)) {
            GeminiProtocol("https://generativelanguage.googleapis.com", "test", "renamed", it,
                providerReasoning = ProviderReasoningMetadata(supportedEfforts = listOf("low", "medium")))
        }
        assertEquals("medium", gemini.read("generationConfig", "thinkingConfig", "thinkingLevel"))
    }

    @Test
    fun `models 保留结构化声明和推理参数标志`() {
        val models = GenericModelsEnvelopeParser.parseDescriptors("""
            {"data":[
              {"id":"alias","reasoning":{"supported":true,"mandatory":false,"default_enabled":true,"default_effort":"high","supported_efforts":["low","high"]},"supported_parameters":["temperature","include_reasoning"]},
              {"id":"flags","supported_parameters":["reasoning_effort"]},
              {"id":"plain","supported_parameters":["temperature"]},
              {"id":"disabled","reasoning":false}
            ]}
        """.trimIndent())!!
        assertEquals(ProviderReasoningMetadata(true, false, true, "high", listOf("low", "high"), true),
            models[0].metadata.reasoningMetadata)
        assertEquals(true, models[1].metadata.reasoningMetadata?.acceptsReasoningParam)
        assertNull(models[2].metadata.reasoningMetadata)
        assertEquals(false, models[3].metadata.reasoningMetadata?.supported)
        assertNull(GenericModelsEnvelopeParser.parseDescriptors("""[{"id":"bad","reasoning":{"supported_efforts":[]}}]"""))
    }

    @Test
    fun `路由会给自建协议工厂注入模型覆写但不会序列化配置`() = runTest {
        val endpoint = "https://gateway.test/v1"
        val type = ProtocolType.Generic_OpenAI_Compat
        val model = ModelInfo("别名", "gateway::renamed", "", true, providerId = "gateway", remoteModelId = "renamed",
            reasoningConfig = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE, ModelReasoningWireMode.OLLAMA_THINK))
        val router = DefaultProviderRequestRouter(
            modelResolver = { id -> model.takeIf { it.id == id } },
            providerResolver = { id -> ProviderListItem(id = id, protocolType = type, baseUrl = endpoint) },
            configResolver = { ProviderConfig(protocolType = type, baseUrl = endpoint, apiKey = "test", model = "renamed") },
        )
        val route = router.resolve(model.id) as ProviderResolution.Success
        val sent = payload(request("renamed")) { client ->
            router.createProtocol(route.value) {
                GenericOpenAICompatProtocol(endpoint, "test", "renamed", type, client)
            }
        }
        assertEquals("false", sent.read("think"))
        assertTrue(sent.keys.intersect(setOf("modelReasoningConfig", "providerReasoning", "localReasoning")).isEmpty())
        assertFalse(Json.encodeToString(request("renamed").copy(modelReasoningConfig = model.reasoningConfig))
            .contains("modelReasoningConfig"))
    }
}
