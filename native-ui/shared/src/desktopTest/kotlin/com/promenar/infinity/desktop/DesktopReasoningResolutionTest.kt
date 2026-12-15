package com.promenar.infinity.desktop

import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.params.ModelReasoningControlMode
import com.promenar.infinity.data.model.params.ModelReasoningWireMode
import com.promenar.infinity.data.model.params.ProviderReasoningMetadata
import com.promenar.infinity.data.model.params.ReasoningDialect
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.model.params.encodeModelReasoningConfig
import com.promenar.infinity.data.model.params.encodeProviderReasoningMetadata
import com.promenar.infinity.data.model.params.resolveModelParameterProfile
import com.promenar.infinity.data.remote.protocol.GenericOpenAICompatProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.sync.realtime.SettingsRemoteSyncBridge
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.ui.chat.chatReasoningControl
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopReasoningResolutionTest {
    @TempDir lateinit var directory: File

    @Test
    fun `桌面自托管多档位覆写和服务声明写出实际强度字段`() = runBlocking<Unit> {
        val protocol = ProtocolType.Generic_OpenAI_Compat
        val endpoint = "https://vllm.example/v1"
        val levels = listOf("low", "medium", "high")
        val config = ModelReasoningConfig(ModelReasoningControlMode.LEVELS, ModelReasoningWireMode.AUTO, levels)
        val metadata = ProviderReasoningMetadata(supportedEfforts = levels)
        val cases = listOf(
            Triple("gemma-4-31b-it-uncensored", config, null),
            Triple("qwen4-35b-a3b", config, null),
            Triple("gemma-4-31b-it-uncensored", null, metadata),
            Triple("qwen3-8b", null, metadata),
        )
        val requestBodies = mutableListOf<JsonObject>()
        val client = HttpClient(MockEngine { request ->
            requestBodies += Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
            respond(
                """{"choices":[{"finish_reason":"stop","message":{"content":"ok"}}]}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        })
        try {
            for ((model, overrideConfig, declared) in cases) {
                val profile = resolveModelParameterProfile(protocol, model, endpoint, overrideConfig, declared)
                assertEquals(ReasoningDialect.EFFORT, profile.reasoning?.dialect, model)
                val transport = GenericOpenAICompatProtocol(endpoint, "test", model, protocol, client,
                    modelReasoningConfig = overrideConfig, providerReasoning = declared)
                val request = PromptRequest(listOf(ProtocolMessage("user", "你好")), model = model,
                    reasoningEffort = ReasoningEffort.LOW, stream = false)
                assertEquals("ok", transport.sendPromptSync(request).content, model)
                val body = requestBodies.single()
                assertEquals("low", body["reasoning_effort"]?.jsonPrimitive?.content, model)
                assertTrue(body.keys.intersect(setOf("chat_template_kwargs", "enable_thinking", "think")).isEmpty(), model)
                requestBodies.clear()
            }
        } finally {
            client.close()
        }
    }

    @Test
    fun `桌面模型目录和会话控件消费实时同步后的模型设置`() = runBlocking<Unit> {
        val stores = DesktopKeyValueStoreFactory(directory)
        val manager = ProviderManager.create(stores, InMemoryEphemeralSecretStore())
        val gemma = "gemma-4-26b-a4b-it"
        val qwen = "qwen4-30b"
        manager.updateMainProvider(ProtocolType.Generic_OpenAI_Compat, "http://127.0.0.1:11434/v1",
            CredentialUpdate.Replace("test"), gemma)
        manager.syncModelMetadata("default", "测试", gemma)
        manager.syncModelMetadata("default", "测试", qwen)
        fun control(model: String) = chatReasoningControl(
            "default::$model", manager.providers.value, manager.providerModels.value, null, null,
        )
        assertEquals(ReasoningDialect.OLLAMA_THINK, control(gemma)?.support?.dialect)
        assertEquals(ReasoningEffort.NONE, control(qwen)?.toggled())

        val bridge = SettingsRemoteSyncBridge(manager)
        val prefs = stores.open("infinity_settings")
        val qwenKey = "model_info_default::${qwen}_reasoning_config"
        val gemmaKey = "model_info_default::${gemma}_provider_reasoning"
        val config = ModelReasoningConfig(ModelReasoningControlMode.TOGGLE, ModelReasoningWireMode.ENABLE_THINKING, defaultEnabled = false)
        bridge.applySettings(mapOf("settings" to setOf(qwenKey, gemmaKey)), write = {
            assertTrue(prefs.edit().putString(qwenKey, encodeModelReasoningConfig(config))
                .putString(gemmaKey, encodeProviderReasoningMetadata(ProviderReasoningMetadata(mandatory = true))).commit())
        }, readRecordingLibrary = { null })
        assertEquals(ReasoningDialect.ENABLE_THINKING, control(qwen)?.support?.dialect)
        assertEquals(ReasoningEffort.HIGH, control(qwen)?.toggled())
        assertNull(control(gemma))
        bridge.applySettings(mapOf("settings" to setOf(qwenKey, gemmaKey)), write = {
            assertTrue(prefs.edit().remove(qwenKey).remove(gemmaKey).commit())
        }, readRecordingLibrary = { null })
        assertEquals(ReasoningDialect.OLLAMA_THINK, control(qwen)?.support?.dialect)
        assertEquals(ReasoningDialect.OLLAMA_THINK, control(gemma)?.support?.dialect)
    }
}
