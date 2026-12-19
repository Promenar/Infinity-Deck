package com.promenar.infinity.desktop.service

import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.remote.protocol.*
import com.promenar.infinity.data.story.orchestration.*
import com.promenar.infinity.domain.generation.CompletionReason
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class DesktopLlmMessage(val role: String, val content: String, val reasoning: String? = null,
    val toolCallId: String? = null, val toolCalls: List<DesktopLlmToolCall> = emptyList())
@Serializable
data class DesktopLlmToolCall(val id: String, val name: String, val arguments: String)
data class DesktopLlmTool(val name: String, val description: String, val parameters: String)
data class DesktopCompletionRequest(val modelId: String? = null, val messages: List<DesktopLlmMessage>,
    val tools: List<DesktopLlmTool> = emptyList(), val sessionId: String? = null, val maxTokens: Int? = null)
sealed interface DesktopCompletionEvent {
    data class Text(val text: String) : DesktopCompletionEvent
    data class Thinking(val text: String) : DesktopCompletionEvent
    data class ToolCall(val call: DesktopLlmToolCall) : DesktopCompletionEvent
    data class Usage(val inputTokens: Int, val outputTokens: Int, val cacheReadTokens: Int?) : DesktopCompletionEvent
    data class Completed(val modelId: String) : DesktopCompletionEvent
}

class DesktopLlmRouter internal constructor(
    private val providers: DesktopProviderStore, private val usage: DesktopUsageStore,
    private val protocolFactory: ((DesktopProviderDraft, DesktopModelEntry, String) -> LlmProtocol)? = null,
    private val localEngine: (() -> LocalInferenceEngine?)? = null,
    private val localModels: () -> List<ModelInfo> = { LocalSessionModelBridge.currentVisibleLocalModels() },
) {
    init { providers.connectionTester = ::testConnection }

    internal fun resolve(modelId: String?): Pair<DesktopProviderDraft, DesktopModelEntry> {
        val snapshot = providers.state.value
        val id = modelId ?: snapshot.defaultModelId
        if (LocalSessionModelBridge.isRuntimeLocalModelId(id)) {
            checkNotNull(localEngine?.invoke()) { "本地推理未启用" }
            val local = localModels().firstOrNull { it.id == id && it.enabled }
                ?: error("未找到可用本地聊天模型")
            val model = DesktopModelEntry(
                id = local.id,
                remoteId = local.remoteModelId,
                displayName = local.name,
                type = local.type,
                contextLength = local.contextLength,
                customPricing = DesktopModelPricing(0.0, 0.0, 0.0),
            )
            return DesktopProviderDraft(
                id = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID,
                name = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_NAME,
                baseUrl = "",
                models = listOf(model),
            ) to model
        }
        return snapshot.providers.asSequence().filter { it.enabled }.flatMap { provider ->
            provider.models.asSequence().filter { it.enabled && it.type.lowercase() in setOf("chat", "reasoning") }
                .map { provider to it }
        }.firstOrNull { id == null || it.second.id == id } ?: error("未配置可用聊天模型，请先添加并启用模型")
    }

    private suspend fun protocol(provider: DesktopProviderDraft, model: DesktopModelEntry): LlmProtocol {
        if (LocalSessionModelBridge.isRuntimeLocalModelId(model.id)) {
            val engine = checkNotNull(localEngine?.invoke()) { "本地推理未启用" }
            val local = localModels().firstOrNull { it.id == model.id && it.enabled }
                ?: error("未找到可用本地聊天模型")
            return LocalProtocol(
                engine, local.remoteModelId,
                localReasoning = local.localReasoning, modelReasoningConfig = local.reasoningConfig,
            )
        }
        val key = providers.readApiKey(provider.id).orEmpty()
        protocolFactory?.let { return it(provider, model, key) }
        return when (provider.protocolType) {
            DesktopProtocolType.OPENAI_COMPATIBLE -> if (java.net.URI(provider.baseUrl).host == "api.openai.com")
                OpenAIProtocol(provider.baseUrl, key, model.remoteId, useBuiltInProxy = false, providerId = provider.id)
                else GenericOpenAICompatProtocol(provider.baseUrl, key, model.remoteId, useBuiltInProxy = false, providerId = provider.id)
            DesktopProtocolType.OPENAI_RESPONSES -> OpenAIResponsesProtocol(provider.baseUrl, key, model.remoteId, useBuiltInProxy = false, providerId = provider.id)
            DesktopProtocolType.ANTHROPIC -> AnthropicProtocol(provider.baseUrl, key, model.remoteId, useBuiltInProxy = false, providerId = provider.id)
            DesktopProtocolType.GEMINI -> GeminiProtocol(provider.baseUrl, key, model.remoteId, useBuiltInProxy = false, providerId = provider.id)
        }
    }

    fun streamCompletion(request: DesktopCompletionRequest): Flow<DesktopCompletionEvent> = flow {
        val (_, model) = resolve(request.modelId)
        streamProtocol(model.id, PromptRequest(request.messages.map { message ->
            ProtocolMessage(message.role, message.content, reasoning = message.reasoning, toolCallId = message.toolCallId,
                toolCalls = message.toolCalls.map { ProtocolToolCall(it.id, it.name, it.arguments) }.takeIf { it.isNotEmpty() })
        }, model.remoteId, tools = request.tools.map { ProtocolTool(function = ProtocolToolFunction(it.name, it.description, it.parameters)) },
            sessionId = request.sessionId, maxTokens = request.maxTokens)).collect { event ->
            when (event) {
                is StoryLlmEvent.TextDelta -> emit(DesktopCompletionEvent.Text(event.text))
                is StoryLlmEvent.ThinkingDelta -> emit(DesktopCompletionEvent.Thinking(event.text))
                is StoryLlmEvent.ToolCall -> emit(DesktopCompletionEvent.ToolCall(DesktopLlmToolCall(event.call.id, event.call.name, event.call.arguments)))
                is StoryLlmEvent.Tokens -> emit(DesktopCompletionEvent.Usage(event.usage.input, event.usage.output, event.usage.cacheReadInput))
                StoryLlmEvent.Completed -> emit(DesktopCompletionEvent.Completed(model.id))
                is StoryLlmEvent.Error -> error(event.message)
                else -> Unit
            }
        }
    }.flowOn(Dispatchers.IO)

    internal fun streamProtocol(modelId: String?, request: PromptRequest): Flow<StoryLlmEvent> = flow {
        val (provider, model) = resolve(modelId)
        val client = protocol(provider, model)
        val calls = linkedMapOf<Int, ProtocolToolCall>()
        var terminal: StreamChunk.Completed? = null
        var tokens: ProtocolUsage? = null
        emit(StoryLlmEvent.ModelResolved(model.id))
        try {
            client.sendPrompt(request.copy(model = model.remoteId)).collect { chunk ->
                check(terminal == null) { "模型在完成后继续返回数据" }
                when (chunk) {
                    is StreamChunk.TextDelta -> { emit(StoryLlmEvent.TextDelta(chunk.content)); chunk.reasoning?.let { emit(StoryLlmEvent.ThinkingDelta(it)) } }
                    is StreamChunk.Thinking -> emit(StoryLlmEvent.ThinkingDelta(chunk.content))
                    is StreamChunk.ToolCallDelta -> {
                        val old = calls[chunk.index]
                        val call = ProtocolToolCall(chunk.id.ifBlank { old?.id.orEmpty() }, chunk.name.ifBlank { old?.name.orEmpty() }, old?.arguments.orEmpty() + chunk.arguments)
                        require(call.arguments.length <= 65_536 && calls.size <= 32) { "工具调用超限" }
                        calls[chunk.index] = call
                    }
                    is StreamChunk.Usage -> { tokens = chunk.usage; emit(StoryLlmEvent.Tokens(chunk.usage)) }
                    is StreamChunk.ReasoningState -> emit(StoryLlmEvent.ReasoningState(chunk.replay))
                    is StreamChunk.Error -> error("模型调用失败（${chunk.code.name}），请检查提供商配置与网络")
                    is StreamChunk.Completed -> terminal = chunk
                    else -> Unit
                }
            }
            val completed = checkNotNull(terminal) { "模型连接提前结束，未收到完成事件" }
            check(completed.completedToolCallIds.toSet() == calls.values.map { it.id }.toSet() &&
                completed.completedToolCallIds.size == calls.size && (completed.reason == CompletionReason.TOOL_CALLS) == calls.isNotEmpty()) { "工具调用与模型完成事件不一致" }
            completed.completedToolCallIds.forEach { id -> emit(StoryLlmEvent.ToolCall(calls.values.single { it.id == id })) }
            emit(StoryLlmEvent.Completed)
        } finally {
            client.cancel()
            withContext(NonCancellable + Dispatchers.IO) { tokens?.let { usage.record(provider, model, it.input, it.output, it.cacheReadInput) } }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun testConnection(providerId: String): DesktopConnectionTestResult = withContext(Dispatchers.IO) {
        val provider = providers.state.value.providers.firstOrNull { it.id == providerId } ?: return@withContext DesktopConnectionTestResult(false, errorCode = "NOT_FOUND", errorMessage = "提供商不存在")
        val model = provider.models.firstOrNull { it.enabled } ?: DesktopModelEntry("probe", "probe")
        val client = protocol(provider, model)
        val start = System.nanoTime()
        try {
            client.listModels()
            DesktopConnectionTestResult(true, (System.nanoTime() - start) / 1_000_000)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { DesktopConnectionTestResult(false, errorCode = "CONNECTION_FAILED", errorMessage = "连接失败，请检查密钥、接口地址和网络") }
        finally { client.cancel() }
    }
}

internal class DesktopStoryLlmGateway(private val router: DesktopLlmRouter, private val settings: DesktopSettingsStore) : StoryLlmGateway {
    override suspend fun resolveModelId(modelId: String?): String? =
        runCatching { router.resolve(modelId ?: settings.state.value.theaterDefaultChatModelId).second.id }.getOrNull()
            ?: modelId?.takeIf(String::isNotBlank)
            ?: settings.state.value.theaterDefaultChatModelId?.takeIf(String::isNotBlank)
    override fun modelContextLength(modelId: String?): Int? = runCatching { router.resolve(modelId).second.contextLength }.getOrNull()
    override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow {
        request.beforeDispatch()
        val sampling = request.samplingJson?.let { desktopJson.parseToJsonElement(it).jsonObject }.orEmpty()
        emitAll(router.streamProtocol(resolveModelId(request.modelId), PromptRequest(request.messages, "",
            tools = request.tools, maxTokens = request.maxOutputTokens,
            temperature = (sampling["temperature"] as? JsonPrimitive)?.doubleOrNull,
            topP = (sampling["topP"] as? JsonPrimitive)?.doubleOrNull, sessionId = request.sessionId)))
    }
    override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = withTimeoutOrNull(5_000) {
        val output = StringBuilder()
        val candidates = request.candidates.joinToString { "${it.participantId}：${it.displayName}" }
        stream(StoryLlmRequest("", request.modelId, listOf(ProtocolMessage("system", "选择下一位发言角色，只输出一个候选标识。候选：$candidates")) + request.publicMessages, maxOutputTokens = 64)).collect {
            if (it is StoryLlmEvent.TextDelta) output.append(it.text.take(256))
        }
        output.toString().trim().takeIf { id -> request.candidates.any { it.participantId == id } }
    }
}
