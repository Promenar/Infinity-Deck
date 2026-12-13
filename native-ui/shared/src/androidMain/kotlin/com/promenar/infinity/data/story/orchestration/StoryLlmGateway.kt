package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.generation.ChatProviderRouteGate
import com.promenar.infinity.data.generation.ChatRoutePreparation
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.remote.StreamConfig
import com.promenar.infinity.data.remote.middleware.StreamTextParams
import com.promenar.infinity.data.remote.protocol.*
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.tailnet.TailnetConnectGate
import com.promenar.infinity.data.tailnet.TailnetConnectResult
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationFailureCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*

data class StoryLlmRequest(
    val sessionId: String,
    val modelId: String?,
    val messages: List<ProtocolMessage>,
    val tools: List<ProtocolTool> = emptyList(),
    val samplingJson: String? = null,
    val maxOutputTokens: Int? = null,
    internal val beforeDispatch: suspend () -> Unit = {},
)

data class StoryRouterCandidate(val participantId: String, val displayName: String)

data class StoryRouterRequest(
    val publicMessages: List<ProtocolMessage>,
    val candidates: List<StoryRouterCandidate>,
    val modelId: String? = null,
)

sealed interface StoryLlmEvent {
    data class ModelResolved(val modelId: String) : StoryLlmEvent
    data class TextDelta(val text: String) : StoryLlmEvent
    data class ThinkingDelta(val text: String) : StoryLlmEvent
    data class ToolCall(val call: ProtocolToolCall) : StoryLlmEvent
    data class Tokens(val usage: ProtocolUsage) : StoryLlmEvent
    data class ReasoningState(val state: ReasoningReplay) : StoryLlmEvent
    data object Completed : StoryLlmEvent
    data class Error(
        val message: String,
        val protocolViolation: Boolean = false,
        val failureCode: GenerationFailureCode? = null,
        val retryable: Boolean = false,
        val retryAfterSeconds: Int? = null,
    ) : StoryLlmEvent
}

interface StoryLlmGateway {
    suspend fun resolveModelId(modelId: String?): String? = modelId
    fun modelContextLength(modelId: String?): Int? = null
    suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent>
    suspend fun selectNextSpeaker(request: StoryRouterRequest): String?
}

private val chatCandidateModelTypes = setOf("chat", "reasoning", "unknown")

internal fun resolveStoryDefaultChatModelId(
    legacyModelId: String?,
    summaryModelId: String?,
    mainConfiguredModelId: () -> String?,
    providerModels: List<ModelInfo>,
    isRoutable: (String) -> Boolean,
): String? = resolveStoryDefaultChatModelId(
    null, legacyModelId, summaryModelId, mainConfiguredModelId, providerModels, isRoutable,
)

internal fun resolveStoryDefaultChatModelId(
    theaterDefaultModelId: String? = null,
    legacyModelId: String?,
    summaryModelId: String?,
    mainConfiguredModelId: () -> String?,
    providerModels: List<ModelInfo>,
    isRoutable: (String) -> Boolean,
): String? {
    fun canRoute(id: String) = id.isNotBlank() && isRoutable(id)

    return theaterDefaultModelId?.takeIf(::canRoute)
        ?: legacyModelId?.takeIf(::canRoute)
        ?: summaryModelId?.takeIf(::canRoute)
        ?: mainConfiguredModelId()?.takeIf(::canRoute)
        ?: providerModels.asSequence()
            // 保留未分类的自定义模型，已标记的专用类型即使没有媒体配置也不参与回退。
            .filter { it.enabled && it.type.lowercase() in chatCandidateModelTypes && it.effectiveMediaSettings() == null }
            .map { it.id }
            .firstOrNull(::canRoute)
}

class RoutedStoryLlmGateway internal constructor(
    private val routeGate: ChatProviderRouteGate,
    private val defaultModelId: suspend () -> String?,
    private val localProviderFactory: suspend (String) -> LlmProvider,
    private val tailnetGate: TailnetConnectGate,
    private val routerTimeoutMillis: Long = 2_500,
    private val contextLength: (String) -> Int? = { null },
) : StoryLlmGateway {
    override suspend fun resolveModelId(modelId: String?): String? =
        modelId?.takeIf(String::isNotBlank) ?: defaultModelId()?.takeIf(String::isNotBlank)

    override fun modelContextLength(modelId: String?): Int? = modelId?.let(contextLength)

    override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow {
        val model = resolveModelId(request.modelId)
            ?: throw StoryModelFailure("未配置可用聊天模型，请先在设置中启用聊天模型或为角色指定专属模型")
        val route = when (val prepared = routeGate.prepare(model) { Unit }) {
            is ChatRoutePreparation.Success -> prepared.route
            is ChatRoutePreparation.Failure -> throw StoryModelFailure("剧场模型路由不可用，请检查角色或默认模型配置")
        }
        val remoteId = checkNotNull(route.remoteModelId)
        if (tailnetGate.await(route.endpointHost) is TailnetConnectResult.Unavailable) {
            throw StoryModelFailure("剧场模型网络不可用，请检查网络连接或内置网络状态")
        }
        emit(StoryLlmEvent.ModelResolved(route.modelId ?: model))
        val sampling = request.samplingJson?.let { Json.parseToJsonElement(it).jsonObject }.orEmpty()
        fun number(key: String) = (sampling[key] as? JsonPrimitive)?.doubleOrNull?.takeIf(Double::isFinite)
        fun integer(key: String) = (sampling[key] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }
        val prompt = PromptRequest(
            messages = request.messages, model = remoteId,
            temperature = number("temperature"), topP = number("topP"),
            maxTokens = request.maxOutputTokens ?: integer("maxTokens"),
            frequencyPenalty = number("frequencyPenalty"), presencePenalty = number("presencePenalty"),
            topK = integer("topK"), repetitionPenalty = number("repetitionPenalty"),
            reasoningEffort = (sampling["reasoningEffort"] as? JsonPrimitive)?.contentOrNull?.let { value ->
                ReasoningEffort.entries.firstOrNull { it.name.equals(value, ignoreCase = true) || it.wireName == value }
            },
            tools = request.tools.takeIf { route.supportsToolCalls && it.isNotEmpty() },
        )
        val local = if (route.useLocalProvider) localProviderFactory(remoteId) else null
        val tools = prompt.tools.orEmpty().associateBy { it.function.name }
        val calls = linkedMapOf<String, ProtocolToolCall>()
        var completion: StreamChunk.Completed? = null
        try {
            // 路由与网络等待结束后再校验，避免等待期间失效的工具回执进入协议请求。
            request.beforeDispatch()
            currentCoroutineContext().ensureActive()
            val chunks = local?.sendPrompt(prompt) ?: checkNotNull(route.client).sendStream(
                StreamTextParams(
                    messages = prompt.messages, model = prompt.model, temperature = prompt.temperature,
                    topP = prompt.topP, maxOutputTokens = prompt.maxTokens, frequencyPenalty = prompt.frequencyPenalty,
                    presencePenalty = prompt.presencePenalty, topK = prompt.topK, repetitionPenalty = prompt.repetitionPenalty,
                    reasoningEffort = prompt.reasoningEffort, abortSignal = currentCoroutineContext().job,
                ),
                StreamConfig(tools = tools, sessionId = request.sessionId.takeIf(String::isNotEmpty)),
            )
            chunks.collect { chunk ->
                streamCheck(completion == null) { "剧场模型返回了重复终态" }
                when (chunk) {
                    is StreamChunk.TextDelta -> {
                        if (chunk.content.isNotEmpty()) emit(StoryLlmEvent.TextDelta(chunk.content))
                        chunk.reasoning?.let { emit(StoryLlmEvent.ThinkingDelta(it)) }
                    }
                    is StreamChunk.Thinking -> emit(StoryLlmEvent.ThinkingDelta(chunk.content))
                    is StreamChunk.ToolCallDelta -> {
                        streamCheck(chunk.id.isNotBlank()) { "剧场工具调用缺少标识" }
                        val previous = calls[chunk.id]
                        val arguments = previous?.arguments.orEmpty() + chunk.arguments
                        streamCheck(chunk.id.length <= 256 && arguments.length <= STORY_MAX_TOOL_ARGUMENTS) { "剧场工具调用超限" }
                        calls[chunk.id] = ProtocolToolCall(chunk.id, chunk.name.ifBlank { previous?.name.orEmpty() }, arguments)
                        streamCheck(calls.size <= STORY_MAX_TOOLS_PER_ROUND) { "剧场工具调用超限" }
                    }
                    is StreamChunk.Usage -> emit(StoryLlmEvent.Tokens(chunk.usage))
                    is StreamChunk.ReasoningState -> emit(StoryLlmEvent.ReasoningState(chunk.replay))
                    is StreamChunk.Error -> throw StoryProtocolFailure(chunk.code, chunk.retryable, chunk.retryAfterSeconds)
                    is StreamChunk.Completed -> completion = chunk
                    is StreamChunk.Citations, is StreamChunk.ToolCallLifecycle -> Unit
                }
            }
        } catch (cancelled: CancellationException) {
            local?.cancel()
            throw cancelled
        }
        val terminal = completion ?: throw StoryStreamContractFailure("剧场模型流缺少完成事件")
        streamCheck(terminal.completedToolCallIds.toSet() == calls.keys &&
            terminal.completedToolCallIds.size == calls.size &&
            (terminal.reason == CompletionReason.TOOL_CALLS) == calls.isNotEmpty()) { "剧场模型终态与工具调用不一致" }
        terminal.completedToolCallIds.forEach { emit(StoryLlmEvent.ToolCall(calls.getValue(it))) }
        emit(StoryLlmEvent.Completed)
    }.catch { failure ->
        if (failure is CancellationException || failure is StoryModelFailure || failure !is Exception) throw failure
        val protocol = failure as? StoryProtocolFailure
        val code = protocol?.code ?: when (failure) {
            is java.net.SocketTimeoutException -> GenerationFailureCode.TIMEOUT
            is java.io.IOException -> GenerationFailureCode.NETWORK
            else -> null
        }
        emit(StoryLlmEvent.Error(
            storyStreamFailureMessage(code),
            protocolViolation = failure is StoryStreamContractFailure,
            failureCode = code,
            retryable = protocol?.retryable ?: false,
            retryAfterSeconds = protocol?.retryAfterSeconds,
        ))
    }.flowOn(Dispatchers.IO)

    override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = withTimeoutOrNull(routerTimeoutMillis) {
        val candidates = JsonArray(request.candidates.map {
            buildJsonObject {
                put("id", it.participantId)
                put("name", it.displayName)
            }
        })
        val instruction = ProtocolMessage("system", "从候选角色中选择下一位最适合发言的人。只输出候选 id。候选：$candidates")
        val text = StringBuilder()
        var completed = false
        try {
            stream(StoryLlmRequest("", request.modelId, listOf(instruction) + request.publicMessages, maxOutputTokens = 64)).collect {
                when (it) {
                    is StoryLlmEvent.TextDelta -> if (text.length < 128) text.append(it.text.take(128))
                    StoryLlmEvent.Completed -> completed = true
                    else -> Unit
                }
            }
        } catch (_: StoryModelFailure) {
            return@withTimeoutOrNull null
        }
        text.toString().trim().takeIf { id -> completed && request.candidates.any { it.participantId == id } }
    }
}

internal const val STORY_MAX_TOOLS_PER_ROUND = 8
internal const val STORY_MAX_TOOL_ARGUMENTS = 32_768
internal open class StoryModelFailure(
    message: String, val failureCode: GenerationFailureCode? = null,
) : IllegalStateException(message)
internal class StoryTransportFailure(val event: StoryLlmEvent.Error) : StoryModelFailure(event.message, event.failureCode)
internal class StoryToolRoundLimit : StoryModelFailure("剧场工具轮次超限")
internal class StoryStreamContractFailure(message: String) : IllegalStateException(message)
internal inline fun streamCheck(valid: Boolean, message: () -> String) {
    if (!valid) throw StoryStreamContractFailure(message())
}
private class StoryProtocolFailure(
    val code: GenerationFailureCode, val retryable: Boolean, val retryAfterSeconds: Int?,
) : IllegalStateException()

internal fun storyStreamFailureMessage(code: GenerationFailureCode?): String = when (code) {
    GenerationFailureCode.NETWORK -> "剧场模型连接中断，请检查网络"
    GenerationFailureCode.TIMEOUT -> "剧场模型响应超时"
    GenerationFailureCode.RATE_LIMIT -> "剧场模型请求过于频繁"
    GenerationFailureCode.AUTH -> "剧场模型鉴权失败，请检查模型配置"
    GenerationFailureCode.QUOTA -> "剧场模型服务额度不足"
    GenerationFailureCode.INVALID_REQUEST -> "剧场模型拒绝了当前请求，请检查模型配置"
    GenerationFailureCode.CONTENT_FILTERED -> "剧场模型内容过滤已中止生成"
    GenerationFailureCode.CONTEXT_LIMIT -> "剧场模型上下文超限，请先压缩前情"
    GenerationFailureCode.OUTPUT_LIMIT -> "剧场模型输出达到长度上限"
    GenerationFailureCode.SERVER -> "剧场模型服务暂时异常"
    else -> "剧场模型生成未完成"
}
