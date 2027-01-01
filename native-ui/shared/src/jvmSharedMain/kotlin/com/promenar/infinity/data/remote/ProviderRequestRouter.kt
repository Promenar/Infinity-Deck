package com.promenar.infinity.data.remote

import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.PromptResponse
import com.promenar.infinity.data.remote.protocol.ProtocolFactory
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.StreamChunk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach

data class ResolvedProviderModel(
    val modelId: String,
    val remoteModelId: String,
    val providerId: String,
    val providerName: String,
    val config: UnifiedProviderConfig,
)

enum class ProviderResolutionError {
    MODEL_NOT_FOUND,
    MODEL_DISABLED,
    PROVIDER_ID_MISSING,
    PROVIDER_NOT_FOUND,
    PROVIDER_DISABLED,
    API_KEY_MISSING,
    BASE_URL_INVALID,
    MODEL_PROVIDER_MISMATCH,
    PROTOCOL_MISMATCH,
    PROTOCOL_UNSUPPORTED,
    LOCAL_INFERENCE_UNAVAILABLE,
    VERTEX_CREDENTIAL_INVALID,
}

sealed interface ProviderResolution {
    data class Success(val value: ResolvedProviderModel) : ProviderResolution
    data class Failure(
        val reason: ProviderResolutionError,
        val modelId: String,
        val providerId: String? = null,
    ) : ProviderResolution {
        override fun toString(): String = "ProviderResolution.Failure(reason=$reason)"
    }
}

interface ProviderRequestRouter {
    fun resolve(modelId: String): ProviderResolution

    /** 允许模型测速等诊断入口在保留正式对话拦截语义的前提下，解析已停用模型的传输配置。 */
    fun resolve(modelId: String, allowDisabledModel: Boolean): ProviderResolution = resolve(modelId)

    fun createClient(resolved: ResolvedProviderModel): UnifiedLlmClient

    /** 返回统一包裹会话头自动解析的 [LlmProtocol]；所有非聊天工具流的模型推理均经此出口。 */
    fun createProtocol(
        resolved: ResolvedProviderModel,
        defaultSessionId: String? = null,
        rawProtocolFactory: (ResolvedProviderModel) -> LlmProtocol = { route ->
            val config = route.config
            ProtocolFactory.create(
                type = config.protocolType,
                baseUrl = config.baseUrl,
                apiKey = config.apiKey,
                model = route.remoteModelId,
                serviceAccountJson = config.serviceAccountJson,
                projectId = config.projectId,
                location = config.location,
                useBuiltInProxy = config.useBuiltInProxy,
                providerId = route.providerId,
                modelReasoningConfig = config.modelReasoningConfig,
                providerReasoning = config.providerReasoning,
                localReasoning = config.localReasoning,
            )
        },
    ): LlmProtocol = if (resolved.config.protocolType == ProtocolType.Local) {
        val protocol = rawProtocolFactory(resolved)
        val config = resolved.config
        if (config.modelReasoningConfig == null && config.localReasoning == null) protocol
        else object : LlmProtocol by protocol {
            override suspend fun sendPrompt(request: PromptRequest): Flow<StreamChunk> =
                protocol.sendPrompt(request.withModelReasoning(config))

            override suspend fun sendPromptSync(request: PromptRequest): PromptResponse =
                protocol.sendPromptSync(request.withModelReasoning(config))
        }
    } else {
        SessionHeaderRoutedProtocol(rawProtocolFactory(resolved), resolved, this, defaultSessionId)
    }

    suspend fun sessionHeaders(resolved: ResolvedProviderModel, sessionId: String?): SessionRequestHeaders? = null
}

/** 将模型路由参数传给由调用方自行构造协议的路径。 */
internal fun PromptRequest.withModelReasoning(config: UnifiedProviderConfig): PromptRequest {
    if (model.isNotBlank() && config.defaultModel.isNotBlank() && model != config.defaultModel) return this
    if (config.modelReasoningConfig == null && config.providerReasoning == null && config.localReasoning == null) return this
    return copy(
        modelReasoningConfig = config.modelReasoningConfig ?: modelReasoningConfig,
        providerReasoning = config.providerReasoning ?: providerReasoning,
        localReasoning = config.localReasoning ?: localReasoning,
    )
}

/**
 * 统一路由协议装饰器：各业务方仅传入 `sessionId`（或作用域默认值），由路由层按提供商与模型配置
 * 自动决定是否注入会话请求头与客户端 `User-Agent`。
 */
internal class SessionHeaderRoutedProtocol(
    private val delegate: LlmProtocol,
    private val resolved: ResolvedProviderModel,
    private val router: ProviderRequestRouter,
    private val defaultSessionId: String? = null,
) : LlmProtocol by delegate {
    private suspend fun PromptRequest.withResolvedSessionHeaders(): PromptRequest {
        if (sessionHeaders != null) return this
        val effectiveSessionId = sessionId?.takeIf(String::isNotBlank)
            ?: defaultSessionId?.takeIf(String::isNotBlank)
            ?: return this
        val resolvedHeaders = router.sessionHeaders(resolved, effectiveSessionId)
        return copy(sessionId = effectiveSessionId, sessionHeaders = resolvedHeaders)
    }

    override suspend fun sendPrompt(request: PromptRequest): Flow<StreamChunk> = flow {
        val diagnostic = request.diagnostic()
        diagnostic.record {
            val source = delegate.sendPrompt(request.withObservedRoute(diagnostic))
                .flowOn(diagnostic.transportContext())
                .onEach { chunk ->
                    diagnostic.observeFirstToken(chunk)
                    diagnostic.observeTerminal(chunk)
                }
            emitAll(source)
            diagnostic.observeStreamEnd()
        }
    }

    override suspend fun sendPromptSync(request: PromptRequest): PromptResponse {
        val diagnostic = request.diagnostic()
        return diagnostic.record {
            val routed = request.withObservedRoute(diagnostic)
            withContext(diagnostic.transportContext()) { delegate.sendPromptSync(routed) }
        }
    }

    private fun PromptRequest.diagnostic() = LlmRequestDiagnostic(
        sessionId?.takeIf(String::isNotBlank) ?: defaultSessionId?.takeIf(String::isNotBlank),
        resolved.providerId,
        resolved.modelId.takeIf { model == resolved.remoteModelId } ?: model,
    )

    private suspend fun PromptRequest.withObservedRoute(diagnostic: LlmRequestDiagnostic): PromptRequest =
        withResolvedSessionHeaders().withModelReasoning(resolved.config).also { routed ->
            diagnostic.route(resolved.config.protocolType, routed.sessionHeaders?.name)
        }
}

fun stableModelId(providerId: String, remoteModelId: String): String =
    "$providerId::$remoteModelId"
