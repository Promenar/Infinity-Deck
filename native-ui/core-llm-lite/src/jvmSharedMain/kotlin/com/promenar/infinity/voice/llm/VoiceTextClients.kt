package com.promenar.infinity.voice.llm

import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources

/**
 * 独立录音应用统一纯文本流式客户端契约（零 Compose、零 Room、零多模态/工具调用包袱）。
 */
public interface VoiceTextClient {
    public val protocol: VoiceByokProtocol

    /**
     * 发起纯文本 SSE 流式请求：
     * - 思考块在客户端侧实时剥离，[VoiceTextChunk.Delta] 仅包含可见正文；
     * - 收集协程取消时立即调用底层 OkHttp Call / EventSource `cancel()` 释放套接字。
     */
    public fun streamText(request: VoiceTextRequest): Flow<VoiceTextChunk>

    /** 收集完整正文并在遇到首个非空白正文分片时触发 [onFirstDelta]；若收到错误分片则抛出 [VoiceTextException]。 */
    public suspend fun completeText(
        request: VoiceTextRequest,
        onFirstDelta: () -> Unit = {},
    ): String {
        val builder = StringBuilder()
        var firstNotified = false
        var completed = false
        streamText(request).collect { chunk ->
            when (chunk) {
                is VoiceTextChunk.Delta -> {
                    if (!firstNotified && chunk.text.isNotBlank()) {
                        firstNotified = true
                        onFirstDelta()
                    }
                    builder.append(chunk.text)
                }
                is VoiceTextChunk.Completed -> {
                    completed = true
                }
                is VoiceTextChunk.Error -> throw VoiceTextException(chunk)
            }
        }
        if (!completed) {
            throw VoiceTextException(
                VoiceTextChunk.Error(
                    code = VoiceErrorCode.PROTOCOL_ERROR,
                    message = "流式响应未正常结束",
                    retryable = true,
                ),
            )
        }
        return LocalTextPromptFormatter.stripThinking(builder.toString())
    }

    /** 零推理成本连接探活并拉取可用模型列表。 */
    public suspend fun probe(): VoiceProbeResult

    /** 拉取远端模型标识列表；探测失败时抛出 [VoiceTextException]。 */
    public suspend fun listModels(): List<String> = when (val result = probe()) {
        is VoiceProbeResult.Success -> result.models
        is VoiceProbeResult.Failure -> throw VoiceTextException(
            VoiceTextChunk.Error(
                code = result.code,
                message = result.message,
                retryable = VoiceErrorClassifier.isRetryable(result.code),
                retryAfterSeconds = result.retryAfterSeconds,
                httpStatus = result.httpStatus,
            ),
        )
    }
}

/** 极简 BYOK 文本客户端工厂与进程级共享连接池入口。 */
public object VoiceTextClients {
    public val sharedHttpClient: OkHttpClient by lazy { defaultHttpClient() }

    public fun defaultHttpClient(
        timeouts: VoiceHttpTimeouts = VoiceHttpTimeouts(),
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(timeouts.connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeouts.readTimeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(timeouts.writeTimeoutMs, TimeUnit.MILLISECONDS)
        .callTimeout(timeouts.streamCallTimeoutMs, TimeUnit.MILLISECONDS)
        .build()

    public fun create(
        config: VoiceByokConfig,
        apiKey: String,
        httpClient: OkHttpClient = sharedHttpClient,
        timeouts: VoiceHttpTimeouts = VoiceHttpTimeouts(),
    ): VoiceTextClient = when (config.protocol) {
        VoiceByokProtocol.OPENAI_COMPAT -> OpenAiCompatTextClient(
            baseUrl = config.effectiveBaseUrl(),
            apiKey = apiKey,
            defaultModelId = config.effectiveModelId(),
            httpClient = httpClient,
            timeouts = timeouts,
        )
        VoiceByokProtocol.ANTHROPIC -> AnthropicTextClient(
            baseUrl = config.effectiveBaseUrl(),
            apiKey = apiKey,
            defaultModelId = config.effectiveModelId(),
            httpClient = httpClient,
            timeouts = timeouts,
        )
        VoiceByokProtocol.GEMINI -> GeminiTextClient(
            baseUrl = config.effectiveBaseUrl(),
            apiKey = apiKey,
            defaultModelId = config.effectiveModelId(),
            httpClient = httpClient,
            timeouts = timeouts,
        )
    }

    public fun create(
        target: VoiceResolvedByokTarget,
        httpClient: OkHttpClient = sharedHttpClient,
        timeouts: VoiceHttpTimeouts = VoiceHttpTimeouts(),
    ): VoiceTextClient = create(
        config = target.config,
        apiKey = target.apiKey,
        httpClient = httpClient,
        timeouts = timeouts,
    )
}

/**
 * OpenAI Chat Completions 兼容流式客户端（覆盖 DeepSeek、通义千问、智谱、Kimi、MiniMax、OpenAI 及自定义网关）。
 * - 推理端点：`POST .../chat/completions`（SSE）
 * - 探活端点：`GET .../models`
 */
public class OpenAiCompatTextClient(
    private val baseUrl: String,
    private val apiKey: String,
    private val defaultModelId: String = "",
    httpClient: OkHttpClient = VoiceTextClients.sharedHttpClient,
    timeouts: VoiceHttpTimeouts = VoiceHttpTimeouts(),
) : VoiceTextClient {

    override val protocol: VoiceByokProtocol = VoiceByokProtocol.OPENAI_COMPAT

    private val transport = OkHttpSseTransport(httpClient, timeouts, apiKey)

    override fun streamText(request: VoiceTextRequest): Flow<VoiceTextChunk> {
        val modelId = request.modelId.trim().ifEmpty { defaultModelId.trim() }
        return transport.streamSse(
            modelId = modelId,
            buildHttpRequest = {
                val url = VoiceEndpointResolver.resolveOpenAiCompatChatUrl(baseUrl)
                val bodyJson = buildRequestBody(request, modelId)
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${apiKey.trim()}")
                    .applySseHeaders()
                    .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            },
            createHandler = { OpenAiSseEventHandler(transport.json, apiKey) },
        )
    }

    override suspend fun probe(): VoiceProbeResult = transport.executeModelsProbe(
        isGemini = false,
        buildHttpRequest = {
            val url = VoiceEndpointResolver.resolveOpenAiCompatModelsUrl(baseUrl)
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .header("Accept", "application/json")
                .get()
                .build()
        },
    )

    internal fun buildRequestBody(request: VoiceTextRequest, modelId: String): String = buildJsonObject {
        put("model", modelId)
        put("stream", true)
        put(
            "messages",
            buildJsonArray {
                if (request.systemInstruction.isNotBlank()) {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", request.systemInstruction)
                        },
                    )
                }
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("content", request.userPrompt)
                    },
                )
            },
        )
        request.maxTokens?.takeIf { it > 0 }?.let { put("max_tokens", it) }
        applyOpenAiCompatReasoning(baseUrl, modelId, request.reasoningEffort)
    }.toString()

    private class OpenAiSseEventHandler(
        private val json: Json,
        private val apiKey: String,
    ) : SseProtocolEventHandler {
        private val stripper = StreamingThinkingStripper()
        private var finishReason: String? = null

        override fun onEvent(eventType: String?, data: String, emit: (VoiceTextChunk) -> Unit): Boolean {
            val trimmed = data.trim()
            if (trimmed.isEmpty()) return false
            if (trimmed == "[DONE]") {
                val tail = stripper.finish()
                if (tail.isNotEmpty()) emit(VoiceTextChunk.Delta(tail))
                emit(VoiceTextChunk.Completed(finishReason ?: "stop"))
                return true
            }

            val chunkObj = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
                ?: run {
                    emit(
                        VoiceTextChunk.Error(
                            code = VoiceErrorCode.PROTOCOL_ERROR,
                            message = "OpenAI 兼容流式 JSON 分片格式无效",
                            retryable = false,
                        ),
                    )
                    return true
                }

            val errorElement = chunkObj["error"]?.takeUnless { it is JsonNull }
            if (errorElement != null) {
                emit(
                    VoiceErrorClassifier.classifyStreamPayloadError(
                        errorObject = errorElement as? JsonObject,
                        fallbackBody = trimmed,
                        apiKey = apiKey,
                        json = json,
                    ),
                )
                return true
            }

            val choice = (chunkObj["choices"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return false
            val delta = choice["delta"] as? JsonObject
            val rawText = (
                delta?.stringOrNull("content")
                    ?: (choice["message"] as? JsonObject)?.stringOrNull("content")
                ).orEmpty()

            // delta.reasoning_content / delta.reasoning 不进入正文；delta.content 内嵌 <think> 实时剥离。
            if (rawText.isNotEmpty()) {
                val clean = stripper.feed(rawText)
                if (clean.isNotEmpty()) {
                    emit(VoiceTextChunk.Delta(clean))
                }
            }

            val reason = choice.stringOrNull("finish_reason")?.takeIf { it.isNotBlank() }
            if (reason != null) {
                if (reason == "content_filter") {
                    emit(
                        VoiceTextChunk.Error(
                            code = VoiceErrorCode.INVALID_REQUEST,
                            message = "输出触发服务商内容安全过滤",
                            retryable = false,
                        ),
                    )
                    return true
                }
                finishReason = reason
            }
            return false
        }

        override fun onStreamClosedWithoutTerminal(emit: (VoiceTextChunk) -> Unit) {
            val tail = stripper.finish()
            val reason = finishReason
            if (reason != null) {
                if (tail.isNotEmpty()) emit(VoiceTextChunk.Delta(tail))
                emit(VoiceTextChunk.Completed(reason))
            } else {
                emit(
                    VoiceTextChunk.Error(
                        code = VoiceErrorCode.PROTOCOL_ERROR,
                        message = "OpenAI 兼容流式响应在收到 [DONE] 前中断",
                        retryable = true,
                    ),
                )
            }
        }
    }
}

/**
 * Anthropic Messages 流式客户端（`/v1/messages` SSE `content_block_delta`，支持 `thinking` 块与剥离）。
 * - 推理端点：`POST .../v1/messages`
 * - 探活端点：`GET .../v1/models?limit=100`
 */
public class AnthropicTextClient(
    private val baseUrl: String = VoiceByokPreset.CLAUDE.defaultBaseUrl,
    private val apiKey: String,
    private val defaultModelId: String = VoiceByokPreset.CLAUDE.defaultModelId,
    private val anthropicVersion: String = DEFAULT_ANTHROPIC_VERSION,
    httpClient: OkHttpClient = VoiceTextClients.sharedHttpClient,
    timeouts: VoiceHttpTimeouts = VoiceHttpTimeouts(),
) : VoiceTextClient {

    override val protocol: VoiceByokProtocol = VoiceByokProtocol.ANTHROPIC

    private val transport = OkHttpSseTransport(httpClient, timeouts, apiKey)

    override fun streamText(request: VoiceTextRequest): Flow<VoiceTextChunk> {
        val modelId = request.modelId.trim().ifEmpty { defaultModelId.trim() }
        return transport.streamSse(
            modelId = modelId,
            buildHttpRequest = {
                val url = VoiceEndpointResolver.resolveAnthropicMessagesUrl(baseUrl)
                val bodyJson = buildRequestBody(request, modelId)
                Request.Builder()
                    .url(url)
                    .header("x-api-key", apiKey.trim())
                    .header("anthropic-version", anthropicVersion)
                    .applySseHeaders()
                    .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            },
            createHandler = { AnthropicSseEventHandler(transport.json, apiKey) },
        )
    }

    override suspend fun probe(): VoiceProbeResult = transport.executeModelsProbe(
        isGemini = false,
        buildHttpRequest = {
            val url = VoiceEndpointResolver.resolveAnthropicModelsUrl(baseUrl)
            Request.Builder()
                .url(url)
                .header("x-api-key", apiKey.trim())
                .header("anthropic-version", anthropicVersion)
                .header("Accept", "application/json")
                .get()
                .build()
        },
    )

    internal fun buildRequestBody(request: VoiceTextRequest, modelId: String): String {
        val lowerModel = modelId.lowercase()
        val isClaude5 = CLAUDE_5_REGEX.containsMatchIn(lowerModel)
        val isClaude4Adaptive = CLAUDE_4_ADAPTIVE_REGEX.containsMatchIn(lowerModel)

        val thinkingObject: JsonObject?
        val outputConfigObject: JsonObject?
        var budgetTokens = 0

        when (request.reasoningEffort) {
            VoiceReasoningEffort.LOW -> {
                if (isClaude5 || isClaude4Adaptive) {
                    thinkingObject = buildJsonObject {
                        put("type", "adaptive")
                        put("display", "summarized")
                    }
                    outputConfigObject = buildJsonObject {
                        put("effort", "low")
                    }
                } else {
                    budgetTokens = ANTHROPIC_LOW_THINKING_BUDGET
                    thinkingObject = buildJsonObject {
                        put("type", "enabled")
                        put("budget_tokens", budgetTokens)
                    }
                    outputConfigObject = null
                }
            }
            VoiceReasoningEffort.NONE -> {
                thinkingObject = if (lowerModel.contains("claude-haiku-5-5") || lowerModel.contains("claude-haiku-5.5")) {
                    buildJsonObject { put("type", "disabled") }
                } else {
                    null
                }
                outputConfigObject = null
            }
        }

        val requestedMax = request.maxTokens?.takeIf { it > 0 } ?: DEFAULT_ANTHROPIC_MAX_TOKENS
        val effectiveMaxTokens = if (budgetTokens > 0 && requestedMax <= budgetTokens) {
            requestedMax + budgetTokens
        } else {
            requestedMax
        }

        return buildJsonObject {
            put("model", modelId)
            put("max_tokens", effectiveMaxTokens)
            put("stream", true)
            if (request.systemInstruction.isNotBlank()) {
                put("system", request.systemInstruction)
            }
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", request.userPrompt)
                        },
                    )
                },
            )
            thinkingObject?.let { put("thinking", it) }
            outputConfigObject?.let { put("output_config", it) }
        }.toString()
    }

    private class AnthropicSseEventHandler(
        private val json: Json,
        private val apiKey: String,
    ) : SseProtocolEventHandler {
        private val stripper = StreamingThinkingStripper()
        private var stopReason: String? = null

        override fun onEvent(eventType: String?, data: String, emit: (VoiceTextChunk) -> Unit): Boolean {
            val trimmed = data.trim()
            if (trimmed.isEmpty()) return false
            val eventObj = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
                ?: run {
                    emit(
                        VoiceTextChunk.Error(
                            code = VoiceErrorCode.PROTOCOL_ERROR,
                            message = "Anthropic 流式 JSON 事件格式无效",
                            retryable = false,
                        ),
                    )
                    return true
                }

            val resolvedType = eventObj.stringOrNull("type") ?: eventType.orEmpty()
            when (resolvedType) {
                "content_block_start" -> {
                    val block = eventObj["content_block"] as? JsonObject ?: return false
                    if (block.stringOrNull("type") == "text") {
                        val initialText = block.stringOrNull("text").orEmpty()
                        if (initialText.isNotEmpty()) {
                            val clean = stripper.feed(initialText)
                            if (clean.isNotEmpty()) emit(VoiceTextChunk.Delta(clean))
                        }
                    }
                }
                "content_block_delta" -> {
                    val delta = eventObj["delta"] as? JsonObject ?: return false
                    when (delta.stringOrNull("type")) {
                        "text_delta" -> {
                            val text = delta.stringOrNull("text").orEmpty()
                            if (text.isNotEmpty()) {
                                val clean = stripper.feed(text)
                                if (clean.isNotEmpty()) emit(VoiceTextChunk.Delta(clean))
                            }
                        }
                        "thinking_delta", "signature_delta" -> Unit
                    }
                }
                "message_delta" -> {
                    val reason = (eventObj["delta"] as? JsonObject)?.stringOrNull("stop_reason")
                    if (!reason.isNullOrBlank()) {
                        if (reason == "refusal") {
                            emit(
                                VoiceTextChunk.Error(
                                    code = VoiceErrorCode.INVALID_REQUEST,
                                    message = "Anthropic 模型安全策略拒绝输出",
                                    retryable = false,
                                ),
                            )
                            return true
                        }
                        stopReason = reason
                    }
                }
                "message_stop" -> {
                    val tail = stripper.finish()
                    if (tail.isNotEmpty()) emit(VoiceTextChunk.Delta(tail))
                    emit(VoiceTextChunk.Completed(stopReason ?: "end_turn"))
                    return true
                }
                "error" -> {
                    emit(
                        VoiceErrorClassifier.classifyStreamPayloadError(
                            errorObject = eventObj["error"] as? JsonObject,
                            fallbackBody = trimmed,
                            apiKey = apiKey,
                            json = json,
                        ),
                    )
                    return true
                }
                "ping", "message_start", "content_block_stop" -> Unit
            }
            return false
        }

        override fun onStreamClosedWithoutTerminal(emit: (VoiceTextChunk) -> Unit) {
            emit(
                VoiceTextChunk.Error(
                    code = VoiceErrorCode.PROTOCOL_ERROR,
                    message = "Anthropic 流式响应未收到 message_stop",
                    retryable = true,
                ),
            )
        }
    }

    public companion object {
        public const val DEFAULT_ANTHROPIC_VERSION: String = "2023-06-01"
        private const val DEFAULT_ANTHROPIC_MAX_TOKENS = 4_096
        private const val ANTHROPIC_LOW_THINKING_BUDGET = 1_024

        private val CLAUDE_5_REGEX = Regex("""(^|[/.:])claude-(?:opus|sonnet|haiku|fable|mythos)[-.]5(?:\b|[-.@])""")
        private val CLAUDE_4_ADAPTIVE_REGEX = Regex("""(^|[/.:])claude-(?:opus|sonnet)[-.]4[-.][6-9](?:\b|[-.@])""")
    }
}

/**
 * Google Gemini 流式客户端（`streamGenerateContent?alt=sse`，支持 `thinkingConfig`，密钥仅走 `x-goog-api-key` 请求头）。
 * - 推理端点：`POST .../{version}/models/{model}:streamGenerateContent?alt=sse`
 * - 探活端点：`GET .../{version}/models?pageSize=100`
 */
public class GeminiTextClient(
    private val baseUrl: String = VoiceByokPreset.GEMINI.defaultBaseUrl,
    private val apiKey: String,
    private val defaultModelId: String = VoiceByokPreset.GEMINI.defaultModelId,
    httpClient: OkHttpClient = VoiceTextClients.sharedHttpClient,
    timeouts: VoiceHttpTimeouts = VoiceHttpTimeouts(),
) : VoiceTextClient {

    override val protocol: VoiceByokProtocol = VoiceByokProtocol.GEMINI

    private val transport = OkHttpSseTransport(httpClient, timeouts, apiKey)

    override fun streamText(request: VoiceTextRequest): Flow<VoiceTextChunk> {
        val modelId = request.modelId.trim().ifEmpty { defaultModelId.trim() }
        return transport.streamSse(
            modelId = modelId,
            buildHttpRequest = {
                val url = VoiceEndpointResolver.resolveGeminiStreamUrl(baseUrl, modelId)
                val bodyJson = buildRequestBody(request, modelId)
                Request.Builder()
                    .url(url)
                    .header(API_KEY_HEADER, apiKey.trim())
                    .applySseHeaders()
                    .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            },
            createHandler = { GeminiSseEventHandler(transport.json, apiKey) },
        )
    }

    override suspend fun probe(): VoiceProbeResult = transport.executeModelsProbe(
        isGemini = true,
        buildHttpRequest = {
            val url = VoiceEndpointResolver.resolveGeminiModelsUrl(baseUrl)
            Request.Builder()
                .url(url)
                .header(API_KEY_HEADER, apiKey.trim())
                .header("Accept", "application/json")
                .get()
                .build()
        },
    )

    internal fun buildRequestBody(request: VoiceTextRequest, modelId: String): String {
        val normalizedModel = modelId.trim().removePrefix("models/").lowercase()
        val thinkingConfig = buildGeminiThinkingConfig(normalizedModel, request.reasoningEffort)

        return buildJsonObject {
            if (request.systemInstruction.isNotBlank()) {
                putJsonObject("systemInstruction") {
                    put(
                        "parts",
                        buildJsonArray {
                            add(buildJsonObject { put("text", request.systemInstruction) })
                        },
                    )
                }
            }
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", request.userPrompt) })
                                },
                            )
                        },
                    )
                },
            )
            putJsonObject("generationConfig") {
                request.maxTokens?.takeIf { it > 0 }?.let { put("maxOutputTokens", it) }
                thinkingConfig?.let { put("thinkingConfig", it) }
            }
        }.toString()
    }

    private fun buildGeminiThinkingConfig(
        lowerModel: String,
        effort: VoiceReasoningEffort,
    ): JsonObject? {
        val isGemini3OrNewer = lowerModel.startsWith("gemini-3") || lowerModel.startsWith("gemini-4")
        return when (effort) {
            VoiceReasoningEffort.LOW -> buildJsonObject {
                if (isGemini3OrNewer) {
                    put("thinkingLevel", "low")
                } else {
                    put("thinkingBudget", GEMINI_LOW_THINKING_BUDGET)
                }
            }
            VoiceReasoningEffort.NONE -> {
                if (lowerModel.startsWith("gemini-2.5-pro")) {
                    // Gemini 2.5 Pro 官方接口不允许将 thinkingBudget 设为 0。
                    null
                } else {
                    buildJsonObject { put("thinkingBudget", 0) }
                }
            }
        }
    }

    private class GeminiSseEventHandler(
        private val json: Json,
        private val apiKey: String,
    ) : SseProtocolEventHandler {
        private val stripper = StreamingThinkingStripper()
        private var finishReason: String? = null

        override fun onEvent(eventType: String?, data: String, emit: (VoiceTextChunk) -> Unit): Boolean {
            val trimmed = data.trim()
            if (trimmed.isEmpty() || trimmed == "[DONE]") return false

            val chunkObj = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
                ?: run {
                    emit(
                        VoiceTextChunk.Error(
                            code = VoiceErrorCode.PROTOCOL_ERROR,
                            message = "Gemini 流式 JSON 分片格式无效",
                            retryable = false,
                        ),
                    )
                    return true
                }

            val errObj = chunkObj["error"]?.takeUnless { it is JsonNull }
            if (errObj != null) {
                emit(
                    VoiceErrorClassifier.classifyStreamPayloadError(
                        errorObject = errObj as? JsonObject,
                        fallbackBody = trimmed,
                        apiKey = apiKey,
                        json = json,
                    ),
                )
                return true
            }

            val blockReason = (chunkObj["promptFeedback"] as? JsonObject)?.stringOrNull("blockReason")
            if (!blockReason.isNullOrBlank()) {
                emit(
                    VoiceTextChunk.Error(
                        code = VoiceErrorCode.INVALID_REQUEST,
                        message = "Gemini 请求被安全策略拦截：$blockReason",
                        retryable = false,
                    ),
                )
                return true
            }

            val candidate = (chunkObj["candidates"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return false
            val parts = (candidate["content"] as? JsonObject)?.get("parts") as? JsonArray
            if (parts != null) {
                for (element in parts) {
                    val part = element as? JsonObject ?: continue
                    if (part.isGeminiThoughtPart()) continue
                    val text = part.stringOrNull("text").orEmpty()
                    if (text.isNotEmpty()) {
                        val clean = stripper.feed(text)
                        if (clean.isNotEmpty()) emit(VoiceTextChunk.Delta(clean))
                    }
                }
            }

            val reason = candidate.stringOrNull("finishReason")?.takeIf { it.isNotBlank() }
            if (reason != null) {
                if (reason in GEMINI_BLOCKED_FINISH_REASONS) {
                    emit(
                        VoiceTextChunk.Error(
                            code = VoiceErrorCode.INVALID_REQUEST,
                            message = "Gemini 输出被安全策略终止：$reason",
                            retryable = false,
                        ),
                    )
                    return true
                }
                finishReason = reason
            }
            return false
        }

        override fun onStreamClosedWithoutTerminal(emit: (VoiceTextChunk) -> Unit) {
            val tail = stripper.finish()
            val reason = finishReason
            if (reason != null) {
                if (tail.isNotEmpty()) emit(VoiceTextChunk.Delta(tail))
                emit(VoiceTextChunk.Completed(reason))
            } else {
                emit(
                    VoiceTextChunk.Error(
                        code = VoiceErrorCode.PROTOCOL_ERROR,
                        message = "Gemini 流式响应在收到 finishReason 前中断",
                        retryable = true,
                    ),
                )
            }
        }

        private fun JsonObject.isGeminiThoughtPart(): Boolean {
            val primitive = this["thought"] as? JsonPrimitive ?: return false
            return primitive.booleanOrNull ?: (primitive.contentOrNull?.equals("true", ignoreCase = true) == true)
        }
    }

    public companion object {
        public const val API_KEY_HEADER: String = "x-goog-api-key"
        private const val GEMINI_LOW_THINKING_BUDGET = 1_024
        private val GEMINI_BLOCKED_FINISH_REASONS = setOf(
            "SAFETY",
            "RECITATION",
            "BLOCKLIST",
            "PROHIBITED_CONTENT",
            "SPII",
        )
    }
}

private interface SseProtocolEventHandler {
    /** 返回 true 表示已发出终态分片（Completed 或 Error），底层流应立即收敛关闭。 */
    fun onEvent(eventType: String?, data: String, emit: (VoiceTextChunk) -> Unit): Boolean
    fun onStreamClosedWithoutTerminal(emit: (VoiceTextChunk) -> Unit)
}

/**
 * 内部共享的 OkHttp + `okhttp-sse` 流式传输与探活执行器。
 */
private class OkHttpSseTransport(
    baseClient: OkHttpClient,
    timeouts: VoiceHttpTimeouts,
    private val apiKey: String,
) {
    val json: Json = Json { ignoreUnknownKeys = true }

    private val streamBaseClient: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(timeouts.connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeouts.readTimeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(timeouts.writeTimeoutMs, TimeUnit.MILLISECONDS)
        .callTimeout(timeouts.streamCallTimeoutMs, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .apply { interceptors().add(0, MissingSseContentTypeNormalizer) }
        .build()

    private val probeClient: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(timeouts.connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeouts.probeReadTimeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(timeouts.writeTimeoutMs, TimeUnit.MILLISECONDS)
        .callTimeout(timeouts.probeCallTimeoutMs, TimeUnit.MILLISECONDS)
        .build()

    fun streamSse(
        modelId: String,
        buildHttpRequest: () -> Request,
        createHandler: () -> SseProtocolEventHandler,
    ): Flow<VoiceTextChunk> = callbackFlow {
        if (apiKey.isBlank()) {
            trySend(
                VoiceTextChunk.Error(
                    code = VoiceErrorCode.UNAUTHORIZED,
                    message = "未配置 API Key",
                    retryable = false,
                ),
            )
            close()
            return@callbackFlow
        }
        if (modelId.isBlank()) {
            trySend(
                VoiceTextChunk.Error(
                    code = VoiceErrorCode.INVALID_REQUEST,
                    message = "未指定模型标识",
                    retryable = false,
                ),
            )
            close()
            return@callbackFlow
        }

        val httpRequest = try {
            buildHttpRequest()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (invalid: Throwable) {
            trySend(VoiceErrorClassifier.classifyThrowable(invalid, apiKey))
            close()
            return@callbackFlow
        }

        val terminated = AtomicBoolean(false)
        val cancelledByCollector = AtomicBoolean(false)
        val activeResponse = java.util.concurrent.atomic.AtomicReference<Response?>(null)
        val handler = createHandler()
        val perCallStreamClient = streamBaseClient.newBuilder()
            .apply {
                interceptors().add(0, Interceptor { chain ->
                    chain.proceed(chain.request()).also { res ->
                        activeResponse.set(res)
                        if (cancelledByCollector.get()) {
                            runCatching { res.close() }
                        }
                    }
                })
            }
            .build()

        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (terminated.get() || cancelledByCollector.get() || !isActive) return
                var emittedTerminal = false
                val shouldFinish = try {
                    handler.onEvent(type, data) { chunk ->
                        if (chunk is VoiceTextChunk.Completed || chunk is VoiceTextChunk.Error) {
                            if (terminated.compareAndSet(false, true)) {
                                emittedTerminal = true
                                trySend(chunk)
                            }
                        } else if (!terminated.get()) {
                            trySend(chunk)
                        }
                    }
                } catch (err: Throwable) {
                    if (terminated.compareAndSet(false, true)) {
                        emittedTerminal = true
                        trySend(VoiceErrorClassifier.classifyThrowable(err, apiKey))
                    }
                    true
                }
                if (shouldFinish || emittedTerminal) {
                    terminated.set(true)
                    close()
                }
            }

            override fun onClosed(eventSource: EventSource) {
                if (cancelledByCollector.get() || !isActive) {
                    close()
                    return
                }
                if (terminated.compareAndSet(false, true)) {
                    handler.onStreamClosedWithoutTerminal { chunk ->
                        trySend(chunk)
                    }
                    close()
                }
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                if (cancelledByCollector.get() || !isActive) {
                    close()
                    return
                }
                if (!terminated.compareAndSet(false, true)) return

                val errorChunk = when {
                    response != null && !response.isSuccessful -> {
                        val errorBody = readBoundedBody(response, MAX_ERROR_BODY_BYTES)
                        VoiceErrorClassifier.classifyHttpResponse(
                            statusCode = response.code,
                            rawBody = errorBody,
                            retryAfterHeader = response.header("Retry-After"),
                            apiKey = apiKey,
                            json = json,
                        )
                    }
                    response != null && response.isSuccessful && t is IllegalStateException &&
                        t.message?.startsWith("Invalid content-type:") == true -> {
                        val contentType = response.header("Content-Type").orEmpty()
                        val isHtml = contentType.contains("text/html", ignoreCase = true)
                        VoiceTextChunk.Error(
                            code = if (isHtml) VoiceErrorCode.SERVER_ERROR else VoiceErrorCode.PROTOCOL_ERROR,
                            message = if (isHtml) {
                                "服务端返回了 HTML 错误页而非 SSE 事件流"
                            } else {
                                "服务端返回了非 SSE 响应类型（$contentType）"
                            },
                            retryable = isHtml,
                            httpStatus = response.code,
                        )
                    }
                    t != null -> VoiceErrorClassifier.classifyThrowable(t, apiKey)
                    else -> VoiceTextChunk.Error(
                        code = VoiceErrorCode.NETWORK_ERROR,
                        message = "流式连接意外终止",
                        retryable = true,
                    )
                }
                trySend(errorChunk)
                close()
            }
        }

        val eventSource = EventSources.createFactory(perCallStreamClient).newEventSource(httpRequest, listener)
        awaitClose {
            cancelledByCollector.set(true)
            eventSource.cancel()
            runCatching { activeResponse.getAndSet(null)?.close() }
        }
    }.buffer(Channel.UNLIMITED)

    suspend fun executeModelsProbe(
        isGemini: Boolean,
        buildHttpRequest: () -> Request,
    ): VoiceProbeResult {
        if (apiKey.isBlank()) {
            return VoiceProbeResult.Failure(
                code = VoiceErrorCode.UNAUTHORIZED,
                message = "未配置 API Key",
            )
        }
        val httpRequest = try {
            buildHttpRequest()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (invalid: Throwable) {
            val classified = VoiceErrorClassifier.classifyThrowable(invalid, apiKey)
            return VoiceProbeResult.Failure(
                code = classified.code,
                message = classified.message,
            )
        }

        val mark = TimeSource.Monotonic.markNow()
        val call = probeClient.newCall(httpRequest)
        val response = try {
            call.awaitResponse()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ioError: Throwable) {
            val classified = VoiceErrorClassifier.classifyThrowable(ioError, apiKey)
            return VoiceProbeResult.Failure(
                code = classified.code,
                message = classified.message,
            )
        }

        return response.use { res ->
            val latencyMs = mark.elapsedNow().inWholeMilliseconds.coerceAtLeast(0L)
            if (!res.isSuccessful) {
                val errorBody = readBoundedBody(res, MAX_ERROR_BODY_BYTES)
                val classified = VoiceErrorClassifier.classifyHttpResponse(
                    statusCode = res.code,
                    rawBody = errorBody,
                    retryAfterHeader = res.header("Retry-After"),
                    apiKey = apiKey,
                    json = json,
                )
                return@use VoiceProbeResult.Failure(
                    code = classified.code,
                    message = classified.message,
                    httpStatus = classified.httpStatus,
                    retryAfterSeconds = classified.retryAfterSeconds,
                )
            }

            val contentType = res.header("Content-Type").orEmpty()
            if (contentType.contains("text/html", ignoreCase = true)) {
                return@use VoiceProbeResult.Failure(
                    code = VoiceErrorCode.PROTOCOL_ERROR,
                    message = "探活端点返回了 HTML 页面而非模型列表 JSON",
                    httpStatus = res.code,
                )
            }

            val body = readBoundedBody(res, MAX_MODELS_BODY_BYTES)
            val models = VoiceModelsEnvelopeParser.parseModelIds(body, json, isGemini = isGemini)
                ?: return@use VoiceProbeResult.Failure(
                    code = VoiceErrorCode.PROTOCOL_ERROR,
                    message = "探活响应不符合模型列表 JSON 结构",
                    httpStatus = res.code,
                )
            VoiceProbeResult.Success(models = models, latencyMs = latencyMs)
        }
    }

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation {
            cancel()
        }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isActive) return
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (!cont.isActive) {
                    response.close()
                    return
                }
                cont.resume(response)
            }
        })
    }

    private fun readBoundedBody(response: Response, maxBytes: Long): String {
        val body = response.body ?: return ""
        return runCatching {
            val source = body.source()
            source.request(maxBytes)
            val snapshot = source.buffer.clone()
            val toRead = minOf(snapshot.size, maxBytes)
            snapshot.readUtf8(toRead)
        }.getOrDefault("")
    }

    /**
     * 部分兼容网关或测试桩在 200 流式响应中省略了 `Content-Type` 头；
     * 仅在响应头与 Body 均未声明媒体类型时补齐 `text/event-stream`，保留 `text/html` 与 `application/json` 的错误检测。
     */
    private object MissingSseContentTypeNormalizer : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val response = chain.proceed(request)
            if (!response.isSuccessful) return response
            if (!request.header("Accept").orEmpty().contains("text/event-stream", ignoreCase = true)) {
                return response
            }
            val body = response.body ?: return response
            if (body.contentType() != null || !response.header("Content-Type").isNullOrBlank()) {
                return response
            }
            val wrappedBody = object : ResponseBody() {
                override fun contentType() = EVENT_STREAM_MEDIA_TYPE
                override fun contentLength() = body.contentLength()
                override fun source() = body.source()
            }
            return response.newBuilder()
                .header("Content-Type", "text/event-stream")
                .body(wrappedBody)
                .build()
        }
    }

    companion object {
        private const val MAX_ERROR_BODY_BYTES = 32L * 1024L
        private const val MAX_MODELS_BODY_BYTES = 2L * 1024L * 1024L
    }
}

private fun Request.Builder.applySseHeaders(): Request.Builder = this
    .header("Accept", "text/event-stream")
    .header("Accept-Encoding", "identity")
    .header("Cache-Control", "no-cache")

private fun JsonObjectBuilder.applyOpenAiCompatReasoning(
    baseUrl: String,
    modelId: String,
    effort: VoiceReasoningEffort,
) {
    val host = runCatching { URI(baseUrl.trim()).host?.lowercase()?.trimEnd('.') }.getOrNull().orEmpty()
    val lowerModel = modelId.trim().lowercase().substringAfterLast('/')

    val isDashScope = host == "dashscope.aliyuncs.com" || host == "dashscope-intl.aliyuncs.com"
    val isDashScopeHybridQwen = isDashScope &&
        !lowerModel.startsWith("qwen3.8") &&
        !NON_THINKING_QWEN_REGEX.containsMatchIn(lowerModel) &&
        (lowerModel.startsWith("qwen3") || lowerModel.startsWith("qwen-plus") || lowerModel.startsWith("qwen-flash"))

    if (isDashScopeHybridQwen) {
        put("enable_thinking", effort != VoiceReasoningEffort.NONE)
        return
    }

    val isThinkingTypeVendor = host.endsWith("deepseek.com") ||
        host.endsWith("bigmodel.cn") ||
        host.endsWith("z.ai") ||
        host.endsWith("minimax.cn") ||
        host.endsWith("minimax.io") ||
        host.endsWith("minimaxi.com") ||
        host.endsWith("moonshot.cn") ||
        host.endsWith("moonshot.ai")

    if (isThinkingTypeVendor && VENDOR_THINKING_TYPE_MODEL_REGEX.containsMatchIn(lowerModel)) {
        val mandatoryThinking = lowerModel.startsWith("glm-5.3") || lowerModel.startsWith("minimax-m3.1")
        if (effort == VoiceReasoningEffort.LOW) {
            put("thinking", buildJsonObject { put("type", "enabled") })
            if (VENDOR_TIERED_EFFORT_MODEL_REGEX.containsMatchIn(lowerModel)) {
                put("reasoning_effort", "low")
            }
        } else if (!mandatoryThinking) {
            put("thinking", buildJsonObject { put("type", "disabled") })
        }
        return
    }

    val isLegacyNonReasoningOnOfficialHost =
        (host.endsWith("deepseek.com") && (lowerModel.startsWith("deepseek-chat") || lowerModel.startsWith("deepseek-reasoner"))) ||
            ((host.endsWith("openai.com") || host.endsWith("openai.azure.com")) && OPENAI_NON_REASONING_REGEX.containsMatchIn(lowerModel)) ||
            ((host.endsWith("moonshot.cn") || host.endsWith("moonshot.ai")) && lowerModel.startsWith("moonshot-v1"))

    if (isLegacyNonReasoningOnOfficialHost) {
        return
    }

    when (effort) {
        VoiceReasoningEffort.LOW -> put("reasoning_effort", "low")
        VoiceReasoningEffort.NONE -> {
            if (DEFAULT_THINKING_EFFORT_DISABLEABLE_REGEX.containsMatchIn(lowerModel)) {
                put("reasoning_effort", "none")
            }
        }
    }
}

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val EVENT_STREAM_MEDIA_TYPE = "text/event-stream; charset=utf-8".toMediaType()

private val NON_THINKING_QWEN_REGEX = Regex("""-(?:thinking|instruct|coder)(?:\b|[-_])""")
private val VENDOR_THINKING_TYPE_MODEL_REGEX =
    Regex("""^(?:deepseek-(?:v4|flash)|glm-5(?:\.[1-9])?|minimax-m3(?:\.1)?|kimi-k2\.6)(?:\b|[-_])""")
private val VENDOR_TIERED_EFFORT_MODEL_REGEX =
    Regex("""^(?:deepseek-(?:v4|flash)|glm-5\.[23]|minimax-m3\.1)(?:\b|[-_])""")
private val OPENAI_NON_REASONING_REGEX =
    Regex("""^(?:gpt-3\.5|gpt-4(?:\.1|o|-turbo|$)|gpt-[0-9.]+(?:-[a-z]+)?-chat)""")
private val DEFAULT_THINKING_EFFORT_DISABLEABLE_REGEX =
    Regex("""^(?:gpt-5\.[456]|gpt-6-luna|qwen3\.8)""")
