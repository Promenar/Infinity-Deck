package com.promenar.infinity.recording.host

import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.remote.ModelRequestTimeouts
import com.promenar.infinity.data.remote.ModelTimeoutKind
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.recording.RecordingEmptyOutputException
import com.promenar.infinity.recording.contracts.RecordingCloudTarget
import com.promenar.infinity.recording.contracts.RecordingDigest
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.contracts.RecordingLogger
import com.promenar.infinity.recording.contracts.RecordingTextProcessingGateway
import com.promenar.infinity.recording.contracts.RecordingTextRequest
import com.promenar.infinity.recording.contracts.RecordingTextResult
import com.promenar.infinity.recording.contracts.RecordingTextTask
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeoutException

internal class InfinityRecordingTextProcessingGateway(
    private val cloudRoute: () -> ResolvedProviderModel?,
    private val localModel: () -> SlotState?,
    private val cloudProtocol: (ResolvedProviderModel) -> LlmProtocol,
    private val localProtocol: (model: String, assistantPrefix: String) -> LlmProtocol,
    private val logger: RecordingLogger = InfinityRecordingLogger,
    private val localTargetResolver: (() -> RecordingLocalTarget?)? = null,
) : RecordingTextProcessingGateway {
    private val cloudRoutes = ConcurrentHashMap<String, ResolvedProviderModel>()

    fun registerCloudRoute(key: String, route: ResolvedProviderModel) {
        cloudRoutes[key] = route
    }

    override fun currentCloudTarget(): RecordingCloudTarget? {
        val route = cloudRoute() ?: return null
        if (route.config.protocolType == ProtocolType.Local) return null
        val key = RecordingDigest.sha256Hex(
            listOf(
                route.providerId,
                route.remoteModelId,
                route.config.protocolType.persistedId,
                route.config.baseUrl,
                route.config.projectId,
                route.config.location,
            ).joinToString("\u0000"),
        )
        registerCloudRoute(key, route)
        return RecordingCloudTarget(key, "${route.providerName} · ${route.remoteModelId}", route.remoteModelId)
    }

    override fun currentLocalTarget(): RecordingLocalTarget? =
        localTargetResolver?.invoke()
            ?: localModel()?.let { RecordingLocalTarget(it.modelName, it.modelPath.orEmpty()) }

    override fun stepTimeoutMs(live: Boolean): Long = if (live) 30_000L else maxOf(
        180_000L,
        ModelRequestTimeouts.socketMillis(ModelTimeoutKind.LLM) * 2L,
    )

    override suspend fun process(
        request: RecordingTextRequest,
        onFirstOutput: () -> Unit,
    ): RecordingTextResult {
        val operation = when (request.task) {
            RecordingTextTask.TRANSCRIPT_REFINEMENT,
            RecordingTextTask.MEETING_SUMMARY,
            RecordingTextTask.CONTENT_ORGANIZATION -> "整理"
            RecordingTextTask.HOTWORD_EXTRACTION -> "热词提取"
        }
        val route = request.cloudTarget?.let { target ->
            cloudRoutes[target.key] ?: run {
                currentCloudTarget()
                checkNotNull(cloudRoutes[target.key]) { "云端${operation}模型路由已变更" }
            }
        }
        val modelId = route?.remoteModelId ?: requireNotNull(request.localModelName)
        val protocol = if (route != null) cloudProtocol(route) else localProtocol(modelId, request.assistantPrefix)
        val prompt = PromptRequest(
            model = modelId,
            messages = listOf(
                ProtocolMessage("system", request.systemInstruction),
                ProtocolMessage("user", request.input),
            ),
            stream = true,
            maxTokens = request.maxTokens,
            reasoningEffort = if (route != null) ReasoningEffort.LOW else ReasoningEffort.NONE,
            sessionId = request.sessionId,
        )
        val result = StringBuilder()
        var finished = false
        var firstOutput = false
        protocol.sendPrompt(prompt).collect { chunk ->
            when (chunk) {
                is StreamChunk.TextDelta -> {
                    if (!firstOutput && chunk.content.isNotBlank()) {
                        firstOutput = true
                        onFirstOutput()
                    }
                    result.append(chunk.content)
                }
                is StreamChunk.Error -> {
                    logger.warn("recording.model_error", mapOf(
                        "code" to chunk.code.name,
                        "retryable" to chunk.retryable.toString(),
                        "retry_after_s" to chunk.retryAfterSeconds.toString(),
                        "remote" to (route != null).toString(),
                        "chars" to result.length.toString(),
                    ))
                    if (chunk.code == GenerationFailureCode.TIMEOUT) {
                        throw TimeoutException("${operation}请求超时")
                    }
                    error("${operation}请求失败: ${chunk.code.name}")
                }
                is StreamChunk.Completed -> finished = chunk.reason == CompletionReason.END_TURN
                else -> Unit
            }
        }
        val text = result.toString().substringAfter("</think>").trim()
        check(finished)
        if (text.isBlank() || text.startsWith("<think>")) throw RecordingEmptyOutputException()
        return RecordingTextResult(text, modelId, request.transcriptRevision)
    }
}
