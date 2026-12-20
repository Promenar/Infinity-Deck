package com.promenar.infinity.voice.ai

import com.promenar.infinity.data.local.inference.GenerateConfig
import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.LocalModelProjectorOverride
import com.promenar.infinity.data.local.inference.LocalModelStorage
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel
import com.promenar.infinity.data.model.catalog.LocalModelPlatform
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelRecommendationLoader
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.model.catalog.filterRecommendationsByPurpose
import com.promenar.infinity.data.model.catalog.selectPreferredRecordingRecommendation
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.recording.RecordingEmptyOutputException
import com.promenar.infinity.recording.RecordingLocalModelBadge
import com.promenar.infinity.recording.RecordingLocalModelOption
import com.promenar.infinity.recording.cleanRecordingModelOutput
import com.promenar.infinity.recording.contracts.RecordingCloudTarget
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.contracts.RecordingTextProcessingGateway
import com.promenar.infinity.recording.contracts.RecordingTextReasoningEffort
import com.promenar.infinity.recording.contracts.RecordingTextRequest
import com.promenar.infinity.recording.contracts.RecordingTextResult
import com.promenar.infinity.recording.contracts.RecordingTextTask
import com.promenar.infinity.voice.brand.VoiceStorageConventions
import com.promenar.infinity.voice.llm.LocalTextPromptFormatter
import com.promenar.infinity.voice.llm.StreamingThinkingStripper
import com.promenar.infinity.voice.llm.VoiceByokStore
import com.promenar.infinity.voice.llm.VoiceErrorCode
import com.promenar.infinity.voice.llm.VoiceHttpTimeouts
import com.promenar.infinity.voice.llm.VoiceKeyValuePort
import com.promenar.infinity.voice.llm.VoiceReasoningEffort
import com.promenar.infinity.voice.llm.VoiceResolvedByokTarget
import com.promenar.infinity.voice.llm.VoiceSecretPort
import com.promenar.infinity.voice.llm.VoiceTextChunk
import com.promenar.infinity.voice.llm.VoiceTextClient
import com.promenar.infinity.voice.llm.VoiceTextClients
import com.promenar.infinity.voice.llm.VoiceTextException
import com.promenar.infinity.voice.llm.VoiceTextRequest
import java.io.File
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient

/** 将 `:core-platform` 的 [KeyValueStore] 桥接为 `:core-llm-lite` 的非敏感配置存储端口。 */
public class KeyValueStoreVoicePort(
    private val store: KeyValueStore,
) : VoiceKeyValuePort {
    override fun getString(key: String): String? = store.getString(key, null)

    override fun putString(key: String, value: String) {
        store.edit(commit = true) { putString(key, value) }
    }

    override fun remove(key: String) {
        store.edit(commit = true) { remove(key) }
    }
}

/** 将 `:core-platform` 的 [SecretStore]（Android Keystore / macOS Keychain）桥接为 `:core-llm-lite` 的加密凭证端口。 */
public class SecretStoreVoicePort(
    private val secrets: SecretStore,
) : VoiceSecretPort {
    override fun getSecret(key: String): String? {
        val raw = secrets.get(SecretId(key)) ?: return null
        return try {
            raw.decodeToString()
        } finally {
            raw.fill(0)
        }
    }

    override fun putSecret(key: String, value: String) {
        val bytes = value.encodeToByteArray()
        try {
            secrets.put(SecretId(key), bytes)
        } finally {
            bytes.fill(0)
        }
    }

    override fun removeSecret(key: String) {
        secrets.remove(SecretId(key))
    }

    override fun containsSecret(key: String): Boolean = secrets.contains(SecretId(key))
}

/** 构建与 Deck 命名空间完全隔离的 Infinity Voice 云端 BYOK 仓库。 */
public fun createVoiceByokStore(
    preferences: KeyValueStoreFactory,
    secrets: SecretStore,
    preferenceNamespace: String = "voice_byok",
): VoiceByokStore = VoiceByokStore(
    keyValuePort = KeyValueStoreVoicePort(preferences.open(preferenceNamespace)),
    secretPort = SecretStoreVoicePort(secrets),
)

/**
 * 构建显式禁用视觉投影器（`mmproj`）自动配对的独立版 [LocalModelStorage]。
 */
public fun createVoiceLocalModelStorage(modelsDir: File): LocalModelStorage = LocalModelStorage(
    modelsDir = modelsDir,
    overridesReader = { emptyMap() },
    mmprojFileNameProvider = { null },
)

/** 独立版文本整理路由决策快照。 */
public sealed interface VoiceTextRoute {
    public data class Cloud(val target: RecordingCloudTarget) : VoiceTextRoute
    public data class Local(val target: RecordingLocalTarget) : VoiceTextRoute
    public data object Unavailable : VoiceTextRoute
}

/**
 * Infinity Voice 本地摘要模型选择器（零 Deck `LocalModelOverrideStore` 依赖）：
 * - 基于 [LocalModelStorage] + [LocalModelRecommendationLoader] + `KeyValueStore("voice_local_models")`；
 * - 严格仅暴露 [LocalModelPurpose.RECORDING_ORGANIZE] 用途推荐项，并强制抹除 `mmproj` 视觉投影字段；
 * - 过滤掉向量（Embedding）、重排（Rerank）与纯视觉投影器 GGUF 文件。
 */
public class VoiceLocalModelSelector(
    private val storage: LocalModelStorage,
    private val preferences: KeyValueStore,
    private val platform: LocalModelPlatform? = null,
    private val totalRamBytes: () -> Long = { DEFAULT_TOTAL_RAM_BYTES },
    private val recommendationsProvider: () -> List<LocalModelRecommendation> = { LocalModelRecommendationLoader.current() },
) {
    public constructor(
        storage: LocalModelStorage,
        preferencesFactory: KeyValueStoreFactory,
        platform: LocalModelPlatform? = null,
        totalRamBytes: () -> Long = { DEFAULT_TOTAL_RAM_BYTES },
        recommendationsProvider: () -> List<LocalModelRecommendation> = { LocalModelRecommendationLoader.current() },
    ) : this(
        storage = storage,
        preferences = preferencesFactory.open(VoiceStorageConventions.LOCAL_MODEL_PREFERENCE_NAMESPACE),
        platform = platform,
        totalRamBytes = totalRamBytes,
        recommendationsProvider = recommendationsProvider,
    )

    private val _preferredFileName = MutableStateFlow(readPreferredFileName())
    public val preferredFileNameFlow: StateFlow<String?> = _preferredFileName.asStateFlow()

    private val _localEnabled = MutableStateFlow(preferences.getBoolean(KEY_LOCAL_ENABLED, true))
    public val localEnabledFlow: StateFlow<Boolean> = _localEnabled.asStateFlow()

    public fun preferredFileName(): String? = _preferredFileName.value

    public fun setPreferredFileName(fileName: String?) {
        val normalized = fileName?.trim()?.takeIf(String::isNotEmpty)
        preferences.edit(commit = true) {
            if (normalized == null) remove(KEY_PREFERRED_FILE_NAME)
            else putString(KEY_PREFERRED_FILE_NAME, normalized)
        }
        _preferredFileName.value = normalized
    }

    public fun isLocalEnabled(): Boolean = _localEnabled.value

    public fun setLocalEnabled(enabled: Boolean) {
        preferences.edit(commit = true) { putBoolean(KEY_LOCAL_ENABLED, enabled) }
        _localEnabled.value = enabled
    }

    /** 返回仅含 [LocalModelPurpose.RECORDING_ORGANIZE] 用途且已剥离 `mmproj` 的推荐模型列表。 */
    public fun recordingRecommendations(): List<LocalModelRecommendation> =
        filterRecommendationsByPurpose(
            recommendations = recommendationsProvider(),
            purpose = LocalModelPurpose.RECORDING_ORGANIZE,
            platform = platform,
        ).map { it.copy(mmproj = null) }

    /** 返回本机已安装的纯文本生成式 GGUF 模型（强制剥离一切 `mmproj` 配对信息）。 */
    public fun installedTextModels(): List<StoredModel> =
        storage.listModelsSnapshot(
            overrides = DISABLE_ALL_MMPROJ_MAP,
            recommendedProjectorLookup = { null },
        )
            .filter(::isGenerativeTextModel)
            .map {
                it.copy(
                    mmprojPath = null,
                    mmprojFileName = null,
                    mmprojSizeBytes = 0L,
                )
            }

    /** 构建供录音设置页与控制器消费的可选本地整理模型列表。 */
    public fun listOptions(): List<RecordingLocalModelOption> {
        val installedByLowerName = installedTextModels().associateBy { it.fileName.lowercase() }
        if (installedByLowerName.isEmpty()) return emptyList()

        val recs = recordingRecommendations()
        val matchedLowerNames = mutableSetOf<String>()
        val recommendedOptions = recs.mapNotNull { rec ->
            val stored = installedByLowerName[rec.filename.lowercase()] ?: return@mapNotNull null
            matchedLowerNames += stored.fileName.lowercase()
            val badge = when {
                rec.tier == LocalModelTier.LIGHT -> RecordingLocalModelBadge.LIGHT
                else -> RecordingLocalModelBadge.RECOMMENDED
            }
            RecordingLocalModelOption(
                fileName = stored.fileName,
                displayName = rec.displayName,
                subtitleSegments = buildList {
                    add(rec.quantization)
                    add(PlatformFormatters.formatFileSize(stored.sizeBytes))
                },
                badge = badge,
            )
        }

        val importedOptions = installedTextModels()
            .filter { it.fileName.lowercase() !in matchedLowerNames }
            .map { stored ->
                RecordingLocalModelOption(
                    fileName = stored.fileName,
                    displayName = stored.modelName.ifBlank { stored.fileName.removeSuffix(".gguf") },
                    subtitleSegments = buildList {
                        if (stored.quantization.isNotBlank()) add(stored.quantization)
                        add(PlatformFormatters.formatFileSize(stored.sizeBytes))
                    },
                    badge = RecordingLocalModelBadge.IMPORTED,
                )
            }

        return recommendedOptions + importedOptions
    }

    /**
     * 解析当前生效的本地 GGUF 推理目标：
     * 1. 若调用方显式指定 [explicitFileName]，精确或忽略大小写匹配该文件；
     * 2. 若本地推理开关关闭且未显式指定文件名，返回 `null`；
     * 3. 优先命中用户选定的 [preferredFileName]；
     * 4. 其次按设备总内存从已安装的 [LocalModelPurpose.RECORDING_ORGANIZE] 推荐模型中自动择优；
     * 5. 最后回退至最近导入的本机生成式 GGUF 模型。
     */
    public fun resolveTarget(explicitFileName: String? = null): RecordingLocalTarget? {
        if (explicitFileName == null && !_localEnabled.value) return null
        val installed = installedTextModels()
        if (installed.isEmpty()) return null

        val requested = explicitFileName?.trim()?.takeIf(String::isNotEmpty)
        if (requested != null) {
            val hit = installed.findByFileOrModelName(requested) ?: return null
            return RecordingLocalTarget(modelName = hit.fileName, modelPath = hit.filePath)
        }

        val preferred = _preferredFileName.value
        if (preferred != null) {
            installed.findByFileOrModelName(preferred)?.let { hit ->
                return RecordingLocalTarget(modelName = hit.fileName, modelPath = hit.filePath)
            }
        }

        val installedNames = installed.map { it.fileName.lowercase() }.toSet()
        val installedRecs = recordingRecommendations().filter { it.filename.lowercase() in installedNames }
        val autoRecommended = selectPreferredRecordingRecommendation(installedRecs, totalRamBytes())
        if (autoRecommended != null) {
            installed.firstOrNull { it.fileName.equals(autoRecommended.filename, ignoreCase = true) }?.let { hit ->
                return RecordingLocalTarget(modelName = hit.fileName, modelPath = hit.filePath)
            }
        }

        val fallback = installed.first()
        return RecordingLocalTarget(modelName = fallback.fileName, modelPath = fallback.filePath)
    }

    private fun List<StoredModel>.findByFileOrModelName(query: String): StoredModel? {
        val clean = query.substringAfterLast('/').substringAfterLast('\\').trim()
        return firstOrNull { it.fileName == clean }
            ?: firstOrNull { it.fileName.equals(clean, ignoreCase = true) }
            ?: firstOrNull { it.modelName.equals(clean, ignoreCase = true) }
    }

    private fun isGenerativeTextModel(model: StoredModel): Boolean {
        if (!model.format.equals("GGUF", ignoreCase = true)) return false
        val pooling = model.poolingType
        if (pooling != null && pooling > 0) return false
        val lowerName = model.fileName.lowercase()
        val lowerArch = model.architecture.lowercase()
        if (lowerName.startsWith("mmproj") || "mmproj" in lowerName || "projector" in lowerName) return false
        if ("embed" in lowerName || "rerank" in lowerName || "bge-" in lowerName) return false
        if ("bert" in lowerArch && "gpt" !in lowerArch && "qwen" !in lowerArch) return false
        return true
    }

    private fun readPreferredFileName(): String? =
        preferences.getString(KEY_PREFERRED_FILE_NAME, null)?.trim()?.takeIf(String::isNotEmpty)

    private object DisabledProjectorMap : Map<String, LocalModelProjectorOverride> by emptyMap() {
        private val disabled = object : LocalModelProjectorOverride {
            override val mmprojFileName: String = LocalModelStorage.MMPROJ_DISABLED
        }

        override fun get(key: String): LocalModelProjectorOverride = disabled
        override fun containsKey(key: String): Boolean = true
    }

    public companion object {
        public const val KEY_PREFERRED_FILE_NAME: String = "preferred_local_model_filename"
        public const val KEY_LOCAL_ENABLED: String = "local_summary_enabled"
        private const val DEFAULT_TOTAL_RAM_BYTES = 7_000_000_000L
        private val DISABLE_ALL_MMPROJ_MAP: Map<String, LocalModelProjectorOverride> = DisabledProjectorMap
    }
}

/**
 * Infinity Voice 独立版录音文本整理网关（零 `:shared` 依赖）：
 * - **云端 BYOK 路径**：读取 [VoiceByokStore] 当前启用配置与加密凭证，通过 `:core-llm-lite`
 *   纯文本 SSE 客户端（OpenAI 兼容 / Anthropic / Gemini）执行流式整理、摘要、标题与热词提取；
 * - **本地端侧路径**：基于 `:core-local-llm` [LocalInferenceEngine] + `:core-llm-lite`
 *   [LocalTextPromptFormatter]（ChatML / Gemma 4 / Llama 3）与 [StreamingThinkingStripper]，
 *   **强制 `mmprojPath = null`（零视觉投影器加载）**。
 */
public class StandaloneRecordingTextProcessingGateway(
    private val byokStore: VoiceByokStore,
    private val localModelSelector: VoiceLocalModelSelector,
    private val localInferenceEngineProvider: () -> LocalInferenceEngine? = { null },
    private val httpClient: OkHttpClient = VoiceTextClients.sharedHttpClient,
    private val timeouts: VoiceHttpTimeouts = VoiceHttpTimeouts(),
    private val clientFactory: (VoiceResolvedByokTarget) -> VoiceTextClient = { target ->
        VoiceTextClients.create(target = target, httpClient = httpClient, timeouts = timeouts)
    },
    private val liveStepTimeoutMs: Long = DEFAULT_LIVE_STEP_TIMEOUT_MS,
    private val offlineStepTimeoutMs: Long = DEFAULT_OFFLINE_STEP_TIMEOUT_MS,
    private val defaultLocalMaxTokens: Int = DEFAULT_LOCAL_MAX_TOKENS,
    private val onDeltaObserver: ((sessionId: String, task: RecordingTextTask, delta: String) -> Unit)? = null,
) : RecordingTextProcessingGateway {

    override fun stepTimeoutMs(live: Boolean): Long =
        if (live) liveStepTimeoutMs else offlineStepTimeoutMs

    override fun currentCloudTarget(): RecordingCloudTarget? {
        val resolved = byokStore.resolveActiveTarget() ?: return null
        val config = resolved.config
        val modelId = config.effectiveModelId()
        return RecordingCloudTarget(
            key = "${config.preset.presetId}:${config.protocol.name}:${config.effectiveBaseUrl()}:$modelId",
            label = "${config.preset.displayName} · $modelId",
            modelId = modelId,
        )
    }

    override fun currentLocalTarget(): RecordingLocalTarget? =
        localModelSelector.resolveTarget()

    /**
     * 解析当前自动路由优先级：当云端 BYOK 已启用且配置/密钥完整时优先走云端，否则回退至可用本地 GGUF 模型。
     */
    public fun resolvePreferredRoute(): VoiceTextRoute {
        currentCloudTarget()?.let { return VoiceTextRoute.Cloud(it) }
        currentLocalTarget()?.let { return VoiceTextRoute.Local(it) }
        return VoiceTextRoute.Unavailable
    }

    override suspend fun process(
        request: RecordingTextRequest,
        onFirstOutput: () -> Unit,
    ): RecordingTextResult = processStreaming(
        request = request,
        onFirstOutput = onFirstOutput,
        onDelta = { delta ->
            onDeltaObserver?.invoke(request.sessionId, request.task, delta)
        },
    )

    /**
     * 执行流式录音文本处理并通过 [onDelta] 逐片推送已剥离思考标签的可见正文增量。
     */
    public suspend fun processStreaming(
        request: RecordingTextRequest,
        onFirstOutput: () -> Unit = {},
        onDelta: (String) -> Unit = {},
    ): RecordingTextResult {
        currentCoroutineContext().ensureActive()
        return when {
            request.cloudTarget != null -> processCloud(request, onFirstOutput, onDelta)
            request.localModelName != null -> processLocal(request, onFirstOutput, onDelta)
            else -> when (resolvePreferredRoute()) {
                is VoiceTextRoute.Cloud -> processCloud(request, onFirstOutput, onDelta)
                is VoiceTextRoute.Local -> processLocal(request, onFirstOutput, onDelta)
                VoiceTextRoute.Unavailable ->
                    throw IllegalStateException("未配置可用的云端 BYOK 模型或已安装的本地离线摘要模型")
            }
        }
    }

    private suspend fun processCloud(
        request: RecordingTextRequest,
        onFirstOutput: () -> Unit,
        onDelta: (String) -> Unit,
    ): RecordingTextResult {
        val resolved = byokStore.resolveActiveTarget()
            ?: throw IllegalStateException("云端 BYOK 未启用或缺少有效的 API Key")
        val requestedModelId = request.cloudTarget?.modelId?.trim()?.takeIf(String::isNotEmpty)
            ?: resolved.config.effectiveModelId()
        val client = clientFactory(resolved)
        val textRequest = VoiceTextRequest(
            systemInstruction = request.systemInstruction,
            userPrompt = request.input,
            maxTokens = request.maxTokens,
            reasoningEffort = request.reasoningEffort.toVoiceReasoningEffort(),
            modelId = requestedModelId,
        )

        val rawBuilder = StringBuilder()
        var firstOutputNotified = false
        var streamCompleted = false
        val timeoutMs = timeouts.streamCallTimeoutMs.takeIf { it > 0L } ?: offlineStepTimeoutMs

        try {
            withTimeout(timeoutMs) {
                client.streamText(textRequest).collect { chunk ->
                    currentCoroutineContext().ensureActive()
                    when (chunk) {
                        is VoiceTextChunk.Delta -> {
                            if (chunk.text.isNotEmpty()) {
                                if (!firstOutputNotified && chunk.text.isNotBlank()) {
                                    firstOutputNotified = true
                                    onFirstOutput()
                                }
                                rawBuilder.append(chunk.text)
                                onDelta(chunk.text)
                            }
                        }
                        is VoiceTextChunk.Completed -> {
                            streamCompleted = true
                        }
                        is VoiceTextChunk.Error -> throw VoiceTextException(chunk)
                    }
                }
            }
        } catch (timeout: TimeoutCancellationException) {
            if (!currentCoroutineContext().isActive) throw timeout
            throw TimeoutException("云端文本整理超时（${timeoutMs}ms）").initCause(timeout)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (voiceError: VoiceTextException) {
            if (voiceError.error.code == VoiceErrorCode.TIMEOUT) {
                throw TimeoutException(voiceError.error.message).initCause(voiceError)
            }
            throw voiceError
        }

        if (!streamCompleted) {
            throw VoiceTextException(
                VoiceTextChunk.Error(
                    code = VoiceErrorCode.PROTOCOL_ERROR,
                    message = "云端流式响应未正常结束",
                    retryable = true,
                ),
            )
        }

        val cleaned = cleanFinalOutput(rawBuilder.toString())
        if (cleaned.isBlank()) {
            throw RecordingEmptyOutputException()
        }
        val finalText = mergeAssistantPrefix(request.assistantPrefix, cleaned)
        return RecordingTextResult(
            text = finalText,
            modelId = "${resolved.config.preset.displayName} · $requestedModelId",
            transcriptRevision = request.transcriptRevision,
        )
    }

    private suspend fun processLocal(
        request: RecordingTextRequest,
        onFirstOutput: () -> Unit,
        onDelta: (String) -> Unit,
    ): RecordingTextResult {
        val target = localModelSelector.resolveTarget(request.localModelName)
            ?: throw IllegalStateException("未找到可用的本地 GGUF 整理模型")
        val engine = localInferenceEngineProvider()
            ?: throw IllegalStateException("本地推理引擎不可用")

        // 强制切断一切视觉投影器（mmproj）按需解析与加载路径，确保纯文本零多模态内存开销。
        engine.onDemandProjectorPathResolver = { null }
        val textOnlyLoadConfig = engine.defaultLoadConfig(SlotType.MAIN).copy(mmprojPath = null)
        engine.ensureMainModelLoaded(target.modelPath, textOnlyLoadConfig).getOrElse { cause ->
            throw IllegalStateException("加载本地整理模型失败：${target.modelName}", cause)
        }

        val mainSlot = engine.mainSlot.value
        val enableThinking = request.reasoningEffort != RecordingTextReasoningEffort.NONE
        val prompt = LocalTextPromptFormatter.format(
            systemInstruction = request.systemInstruction,
            userPrompt = request.input,
            modelName = target.modelName,
            ggufChatTemplate = mainSlot.chatTemplate,
            enableThinking = enableThinking,
            assistantPrefix = request.assistantPrefix,
        )

        val stripper = StreamingThinkingStripper()
        val rawTokens = StringBuilder()
        val strippedTokens = StringBuilder()
        var firstOutputNotified = false
        val generateConfig = GenerateConfig(
            maxTokens = (request.maxTokens ?: defaultLocalMaxTokens).coerceAtLeast(1),
            temperature = 0.0f,
        )

        try {
            withTimeout(offlineStepTimeoutMs) {
                engine.generate(prompt = prompt, config = generateConfig, images = emptyList()).collect { token ->
                    currentCoroutineContext().ensureActive()
                    if (token.isNotEmpty()) {
                        rawTokens.append(token)
                        val visible = stripper.feed(token)
                        if (visible.isNotEmpty()) {
                            if (!firstOutputNotified && visible.isNotBlank()) {
                                firstOutputNotified = true
                                onFirstOutput()
                            }
                            strippedTokens.append(visible)
                            onDelta(visible)
                        }
                    }
                }
                val wasUnclosedThinking = stripper.isInsideThinking
                val tail = stripper.finish()
                if (!wasUnclosedThinking && tail.isNotEmpty()) {
                    if (!firstOutputNotified && tail.isNotBlank()) {
                        firstOutputNotified = true
                        onFirstOutput()
                    }
                    strippedTokens.append(tail)
                    onDelta(tail)
                }
            }
        } catch (timeout: TimeoutCancellationException) {
            if (!currentCoroutineContext().isActive) throw timeout
            throw TimeoutException("本地文本整理超时（${offlineStepTimeoutMs}ms）").initCause(timeout)
        } catch (cancelled: CancellationException) {
            throw cancelled
        }

        val cleaned = cleanFinalOutput(rawTokens.toString()).ifBlank {
            cleanFinalOutput(strippedTokens.toString())
        }
        if (cleaned.isBlank()) {
            throw RecordingEmptyOutputException()
        }
        val finalText = mergeAssistantPrefix(request.assistantPrefix, cleaned)
        return RecordingTextResult(
            text = finalText,
            modelId = target.modelName,
            transcriptRevision = request.transcriptRevision,
        )
    }

    private fun cleanFinalOutput(raw: String): String {
        val stripped = LocalTextPromptFormatter.stripThinking(raw)
        if (stripped.isBlank()) return ""
        return cleanRecordingModelOutput(stripped).trim()
    }

    private fun mergeAssistantPrefix(prefix: String, body: String): String {
        if (prefix.isEmpty()) return body
        return if (body.startsWith(prefix)) body else prefix + body
    }

    private fun RecordingTextReasoningEffort.toVoiceReasoningEffort(): VoiceReasoningEffort = when (this) {
        RecordingTextReasoningEffort.NONE -> VoiceReasoningEffort.NONE
        RecordingTextReasoningEffort.LOW -> VoiceReasoningEffort.LOW
    }

    public companion object {
        public const val DEFAULT_LIVE_STEP_TIMEOUT_MS: Long = 30_000L
        public const val DEFAULT_OFFLINE_STEP_TIMEOUT_MS: Long = 240_000L
        public const val DEFAULT_LOCAL_MAX_TOKENS: Int = 512
    }
}
