package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.StreamConfig
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.middleware.StreamTextParams
import com.promenar.infinity.data.remote.parser.ErrorNormalizer
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbe
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeFailure
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult
import com.promenar.infinity.domain.generation.GenerationFailureCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

internal fun isMediaVerificationModel(model: ModelInfo?): Boolean {
    if (model == null) return false
    return model.type.lowercase() in setOf("video", "audio", "speech", "music", "realtime", "image") ||
        model.effectiveMediaSettings() != null
}

sealed interface ModelTestState {
    data object Idle : ModelTestState
    data object Testing : ModelTestState
    data class Success(
        val latencyMs: Long,
        val isMediaVerify: Boolean = false,
    ) : ModelTestState {
        init {
            require(latencyMs >= 0)
        }
    }
    data class Error(
        val code: GenerationFailureCode,
        val retryAfterSeconds: Int? = null,
    ) : ModelTestState {
        override fun toString(): String = buildString {
            append("ModelTestState.Error(code=")
            append(code)
            retryAfterSeconds?.takeIf { it > 0 }?.let {
                append(", retryAfterSeconds=")
                append(it)
            }
            append(')')
        }
    }
}

/**
 * 模型连通性探测的进程内协调器。实际请求始终通过 [ProviderRequestRouter]
 * 与 [com.promenar.infinity.data.remote.UnifiedLlmClient]，不另建旁路协议客户端。
 */
internal class ProviderModelTestCoordinator(
    private val router: ProviderRequestRouter,
    private val scope: CoroutineScope,
    private val timeoutMillis: Long = 15_000,
    private val nowNanos: () -> Long = System::nanoTime,
    private val beforeJobStartForTest: (String) -> Unit = {},
    private val onProviderVerified: (String) -> Unit = {},
    private val resolveModel: (String) -> ModelInfo? = { null },
    private val probeProviderConnection: suspend (UnifiedProviderConfig) -> ProviderConnectionProbeResult = { config ->
        ProviderConnectionProbe.processScoped.probe(config)
    },
) {
    private val _states = MutableStateFlow<Map<String, ModelTestState>>(emptyMap())
    val states: StateFlow<Map<String, ModelTestState>> = _states.asStateFlow()
    private val jobs = mutableMapOf<String, Job>()
    private val generations = mutableMapOf<String, Long>()
    private val jobsLock = Any()

    fun test(modelId: String) {
        val job: Job
        val generation: Long
        synchronized(jobsLock) {
            if (jobs[modelId] != null) return
            generation = (generations[modelId] ?: 0L) + 1
            generations[modelId] = generation
            _states.value = _states.value + (modelId to ModelTestState.Testing)
            job = scope.launch(start = CoroutineStart.LAZY) {
                try {
                    val startedAt = nowNanos()
                    val outcome = withTimeout(timeoutMillis) { probe(modelId) }
                    val terminal = when (outcome) {
                        is ProbeOutcome.Success -> ModelTestState.Success(
                            latencyMs = ((outcome.receivedAtNanos - startedAt) / 1_000_000L).coerceAtLeast(0),
                            isMediaVerify = outcome.isMediaVerify,
                        )
                        is ProbeOutcome.Failed -> outcome.error
                    }
                    if (setState(modelId, terminal, generation) && outcome is ProbeOutcome.Success) {
                        onProviderVerified(outcome.providerId)
                    }
                } catch (_: TimeoutCancellationException) {
                    setState(modelId, ModelTestState.Error(GenerationFailureCode.TIMEOUT), generation)
                } catch (cancelled: CancellationException) {
                    setState(modelId, ModelTestState.Idle, generation)
                    throw cancelled
                } catch (error: Exception) {
                    val normalized = ErrorNormalizer.normalize(error)
                    setState(modelId, ModelTestState.Error(normalized.toFailure().code), generation)
                }
            }.also { jobs[modelId] = it }
        }
        job.invokeOnCompletion {
            synchronized(jobsLock) {
                if (jobs[modelId] === job) jobs.remove(modelId)
            }
        }
        beforeJobStartForTest(modelId)
        job.start()
    }

    fun cancel(modelId: String) {
        val job: Job?
        synchronized(jobsLock) {
            job = jobs.remove(modelId)
            generations[modelId] = (generations[modelId] ?: 0L) + 1
            _states.value = _states.value + (modelId to ModelTestState.Idle)
        }
        job?.cancel()
    }

    private fun setState(modelId: String, state: ModelTestState, generation: Long): Boolean {
        synchronized(jobsLock) {
            if (generations[modelId] != generation) return false
            _states.value = _states.value + (modelId to state)
            return true
        }
    }

    private suspend fun probe(modelId: String): ProbeOutcome {
        // 模型级生成能力测试：与 ProviderConnectionProbe 的零推理成本连接探测严格分离，允许在不启用模型开关的情况下先行测速。
        val resolved = when (val resolution = router.resolve(modelId, allowDisabledModel = true)) {
            is ProviderResolution.Success -> resolution.value
            is ProviderResolution.Failure -> return ProbeOutcome.Failed(
                ModelTestState.Error(
                    code = when (resolution.reason) {
                        com.promenar.infinity.data.remote.ProviderResolutionError.API_KEY_MISSING,
                        com.promenar.infinity.data.remote.ProviderResolutionError.VERTEX_CREDENTIAL_INVALID,
                        -> GenerationFailureCode.AUTH
                        else -> GenerationFailureCode.INVALID_REQUEST
                    },
                ),
            )
        }
        // 视频/音频/图像等媒体模型仅验证提供商连接与配置，绝不发对话推理或触发按次计费生成。
        if (isMediaVerificationModel(resolveModel(modelId))) {
            return probeMediaModel(resolved)
        }
        // 不传输出上限：首包即取消，上限反而会让隐藏推理的模型在可见输出前被截断，或被只认 max_completion_tokens 的接口拒绝。
        return router.createClient(resolved).sendStream(
            params = StreamTextParams(
                messages = listOf(ProtocolMessage(role = "user", content = "Reply OK.")),
                model = resolved.remoteModelId,
                streamTimeout = timeoutMillis,
            ),
            config = StreamConfig(sessionId = "model-probe:${resolved.modelId}"),
        ).mapNotNull { chunk ->
            when (chunk) {
                is StreamChunk.Error -> ProbeOutcome.Failed(ModelTestState.Error(chunk.code, chunk.retryAfterSeconds))
                is StreamChunk.TextDelta -> if (chunk.content.isNotEmpty()) ProbeOutcome.Success(nowNanos(), resolved.providerId) else null
                is StreamChunk.Thinking -> if (chunk.content.isNotEmpty()) ProbeOutcome.Success(nowNanos(), resolved.providerId) else null
                is StreamChunk.Completed -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.UNKNOWN))
                else -> null
            }
        }.firstOrNull() ?: ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.UNKNOWN))
    }

    private suspend fun probeMediaModel(resolved: ResolvedProviderModel): ProbeOutcome =
        when (val result = probeProviderConnection(resolved.config)) {
            ProviderConnectionProbeResult.Success,
            ProviderConnectionProbeResult.Unsupported,
            -> ProbeOutcome.Success(nowNanos(), resolved.providerId, isMediaVerify = true)
            is ProviderConnectionProbeResult.Failure -> when (result.reason) {
                ProviderConnectionProbeFailure.CREDENTIALS_MISSING,
                ProviderConnectionProbeFailure.CREDENTIALS_INVALID,
                -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.AUTH))
                ProviderConnectionProbeFailure.AUTHENTICATION_REJECTED -> when (result.statusCode) {
                    401, 403 -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.AUTH))
                    402 -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.QUOTA))
                    429 -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.RATE_LIMIT))
                    // 部分媒体平台（如方舟/MiniMax 媒体子端点）不提供 /models，收到 404/405 且未鉴权拒签说明连通可达。
                    404, 405 -> ProbeOutcome.Success(nowNanos(), resolved.providerId, isMediaVerify = true)
                    in 500..599 -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.SERVER))
                    else -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.INVALID_REQUEST))
                }
                ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE ->
                    ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.NETWORK))
                ProviderConnectionProbeFailure.ENDPOINT_INVALID,
                ProviderConnectionProbeFailure.RESPONSE_INVALID,
                -> ProbeOutcome.Failed(ModelTestState.Error(GenerationFailureCode.INVALID_REQUEST))
            }
        }

    private sealed interface ProbeOutcome {
        data class Success(
            val receivedAtNanos: Long,
            val providerId: String,
            val isMediaVerify: Boolean = false,
        ) : ProbeOutcome
        data class Failed(val error: ModelTestState.Error) : ProbeOutcome
    }
}
