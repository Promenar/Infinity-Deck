package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.inference.inferenceLedger
import com.promenar.infinity.data.model.params.LocalReasoningProfile

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

enum class SlotType { MAIN, EMBEDDING, RERANK }

data class SlotState(
    val modelPath: String? = null,
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val loadProgress: Float = 0f,
    val backendType: BackendType = BackendType.LLAMA_CPU,
    val modelName: String = "",
    val modelSize: String = "",
    val quantization: String = "",
    val contextSize: Int = 0,
    val requestedContextSize: Int = 0,
    val error: String? = null,
    val architecture: String = "",
    val chatTemplate: String? = null,
    val localReasoning: LocalReasoningProfile? = null,
    val mmprojPath: String? = null,
    val supportsVision: Boolean = false,
)

class LocalInferenceEngine internal constructor(
    private val mainBackend: InferenceBackend,
    private val embeddingBackend: InferenceBackend,
    private val rerankBackend: InferenceBackend,
    private val ioDispatcher: CoroutineDispatcher = LocalInferenceDispatcher.dispatcher,
    private val defaultMainContextSize: Int = 8192,
    private val defaultUseGpu: Boolean = false,
    initialIdleUnloadTimeoutMillis: Long? = null,
) {
    // 保留原有构造函数及其默认参数的 JVM 签名。
    internal constructor(
        mainBackend: InferenceBackend,
        embeddingBackend: InferenceBackend,
        rerankBackend: InferenceBackend,
        ioDispatcher: CoroutineDispatcher = LocalInferenceDispatcher.dispatcher,
        defaultMainContextSize: Int = 8192,
        defaultUseGpu: Boolean = false,
    ) : this(
        mainBackend, embeddingBackend, rerankBackend, ioDispatcher, defaultMainContextSize, defaultUseGpu,
        initialIdleUnloadTimeoutMillis = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val operationMutex = Mutex()
    private val monitor = LocalInferenceMonitor()

    /** 仅在排队、持锁、首字和结束等边界发布。 */
    val runtime: StateFlow<LocalInferenceRuntime> = monitor.state

    /** 图表可见时按采样周期读取当前累计 Token，无需额外轮询任务。 */
    fun runtimeSnapshot(): LocalInferenceRuntime = monitor.snapshot()

    private val lifecycleGuard = Any()
    private var isReleased = false
    private var activeOperation: Job? = null

    private class SlotActivity {
        var generation = 0L
        var busy = false
        var idleJob: Job? = null
    }

    private class ReleasedEngineException : IllegalStateException("Local inference engine is released")

    private val slotActivities = SlotType.entries.associateWith { SlotActivity() }
    private val _idleUnloadTimeoutMillis = MutableStateFlow(initialIdleUnloadTimeoutMillis?.takeIf { it > 0L })
    val idleUnloadTimeoutMillis: StateFlow<Long?> = _idleUnloadTimeoutMillis.asStateFlow()

    private val _mainSlot = MutableStateFlow(SlotState())
    val mainSlot: StateFlow<SlotState> = _mainSlot.asStateFlow()

    private val _embeddingSlot = MutableStateFlow(SlotState())
    val embeddingSlot: StateFlow<SlotState> = _embeddingSlot.asStateFlow()
    private val embeddingGeneration = java.util.concurrent.atomic.AtomicLong(0)
    val embeddingModelGeneration: Long get() = embeddingGeneration.get()

    private val _rerankSlot = MutableStateFlow(SlotState())
    val rerankSlot: StateFlow<SlotState> = _rerankSlot.asStateFlow()

    var onStateChanged: (() -> Unit)? = null
    @Volatile var onDemandModelPathResolver: ((String) -> String?)? = null
    @Volatile var onDemandProjectorPathResolver: ((String) -> String?)? = null
    @Volatile internal var mainHardwareProfile: LocalHardwareSnapshot? = null
    @Volatile var onDemandContextOverrideResolver: ((String) -> Int?)? = null

    private fun resolveMainConfig(modelPath: String, config: LoadConfig): LoadConfig {
        val hardware = mainHardwareProfile ?: return config
        val supported = runCatching { GgufParser.parse(modelPath).contextLength }.getOrDefault(0)
        val requested = onDemandContextOverrideResolver?.invoke(java.io.File(modelPath).name)
            ?.takeIf { it > 0 } ?: config.contextSize
        return config.copy(contextSize = hardware.resolveContextSize(requested, supported))
    }

    fun setIdleUnloadTimeoutMillis(timeoutMillis: Long?) {
        synchronized(lifecycleGuard) {
            _idleUnloadTimeoutMillis.value = timeoutMillis?.takeIf { it > 0L }
            SlotType.entries.forEach { slot ->
                cancelIdleUnloadLocked(slot)
                scheduleIdleUnloadLocked(slot)
            }
        }
    }

    fun defaultLoadConfig(slot: SlotType): LoadConfig = LoadConfig(
        contextSize = if (slot == SlotType.MAIN) defaultMainContextSize else 2048,
        useGpu = defaultUseGpu,
    )

    suspend fun ensureMainModelLoaded(
        modelPath: String,
        config: LoadConfig = defaultLoadConfig(SlotType.MAIN),
    ): Result<Unit> = withContext(ioDispatcher) {
        withEngineLock(SlotType.MAIN) { ensureMainModelLoadedLocked(modelPath, config) }
    }

    private suspend fun ensureMainModelLoadedLocked(modelPath: String, config: LoadConfig): Result<Unit> {
        val current = _mainSlot.value
        val effective = resolveMainConfig(modelPath, config)
        if (!current.isLoaded || current.modelPath != modelPath ||
            current.requestedContextSize != effective.contextSize) {
            // 同一模型重新加载时释放旧 KV 与权重，避免两个大上下文同时驻留。
            if (current.isLoaded && current.modelPath == modelPath) unloadSlotLocked(SlotType.MAIN)
            return loadModelLocked(SlotType.MAIN, modelPath, effective, mainConfigResolved = true)
        }
        val resolver = onDemandProjectorPathResolver
        val expected = config.mmprojPath ?: if (resolver != null) {
            resolver(java.io.File(modelPath).name)
        } else current.mmprojPath
        return syncMainProjectorLocked(expected).map { Unit }
    }

    suspend fun ensureMainModelLoadedByName(modelName: String): Result<Unit> = withContext(ioDispatcher) {
        withEngineLock(SlotType.MAIN) { ensureMainModelLoadedByNameLocked(modelName) }
    }

    suspend fun ensureMainContextSize(modelName: String): Int = withContext(ioDispatcher) {
        withEngineLock(SlotType.MAIN) {
            ensureMainModelLoadedByNameLocked(modelName).getOrThrow()
            check(_mainSlot.value.contextSize > 0) { "主模型上下文容量不可用" }
            _mainSlot.value.contextSize
        }
    }

    private suspend fun ensureMainModelLoadedByNameLocked(modelName: String): Result<Unit> {
        val targetName = modelName.substringAfter("::").trim()
        val current = _mainSlot.value
        val baseConfig = defaultLoadConfig(SlotType.MAIN)
        if (current.isLoaded && (targetName.isBlank() || current.modelName.equals(targetName, ignoreCase = true))) {
            val path = current.modelPath ?: return Result.failure(IllegalStateException("主模型路径不可用"))
            val overrideContext = onDemandContextOverrideResolver?.invoke(current.modelName)?.takeIf { it > 0 }
            val config = if (mainHardwareProfile == null && overrideContext == null && current.requestedContextSize > 0) {
                baseConfig.copy(contextSize = current.requestedContextSize)
            } else baseConfig
            return ensureMainModelLoadedLocked(path, config)
        }
        val resolvedPath = targetName.takeIf(String::isNotBlank)?.let { onDemandModelPathResolver?.invoke(it) }
        if (resolvedPath != null) {
            return ensureMainModelLoadedLocked(resolvedPath, baseConfig)
        }
        if (current.isLoaded && onDemandModelPathResolver == null) return Result.success(Unit)
        return Result.failure(IllegalStateException("未找到可加载的本地模型：$targetName"))
    }

    suspend fun loadModel(
        slot: SlotType,
        modelPath: String,
        config: LoadConfig = defaultLoadConfig(slot),
    ): Result<Unit> = withContext(ioDispatcher) {
        withEngineLock(slot, LocalOperationKind.LOAD) { loadModelLocked(slot, modelPath, config) }
    }

    private suspend fun loadModelLocked(
        slot: SlotType,
        modelPath: String,
        config: LoadConfig,
        mainConfigResolved: Boolean = false,
    ): Result<Unit> {
        val resolvedConfig = if (slot == SlotType.MAIN && !mainConfigResolved) resolveMainConfig(modelPath, config) else config
        val fileName = java.io.File(modelPath).name
        val effectiveConfig = if (slot == SlotType.MAIN && resolvedConfig.mmprojPath == null) {
            resolvedConfig.copy(mmprojPath = onDemandProjectorPathResolver?.invoke(fileName))
        } else resolvedConfig
        // native 模型分配与槽位接管必须成对完成，取消在资源交接后传播。
        return withContext(NonCancellable) {
            val (stateField, backend) = slotResources(slot)
            if (slot == SlotType.EMBEDDING) embeddingGeneration.incrementAndGet()

            stateField.value = stateField.value.copy(
                isLoading = true,
                loadProgress = 0f,
                error = null,
            )

            val sizeBytes = java.io.File(modelPath).length()
            stateField.value = stateField.value.copy(loadProgress = 0.3f)

            backend.loadModel(modelPath, effectiveConfig).also { result ->
                result.onSuccess {
                    val effectiveCtx = backend.contextSize.takeIf { it > 0 } ?: effectiveConfig.contextSize
                    val metadata = runCatching { GgufParser.parse(modelPath) }.getOrNull()
                    val localReasoning = LocalChatTemplateReasoningDetector.detect(
                        metadata?.chatTemplate, metadata?.architecture.orEmpty(),
                        listOfNotNull(metadata?.modelName, fileName).joinToString(" "),
                    )
                    stateField.value = SlotState(
                        modelPath = modelPath,
                        isLoaded = true,
                        isLoading = false,
                        loadProgress = 1f,
                        backendType = backend.backendType,
                        modelName = fileName,
                        modelSize = formatFileSize(sizeBytes),
                        quantization = detectQuantization(fileName),
                        contextSize = effectiveCtx,
                        requestedContextSize = effectiveConfig.contextSize,
                        architecture = metadata?.architecture.orEmpty(),
                        chatTemplate = metadata?.chatTemplate,
                        localReasoning = localReasoning,
                        mmprojPath = backend.mmprojPath,
                        supportsVision = backend.supportsVision,
                    )
                    onStateChanged?.invoke()
                }.onFailure { e ->
                    stateField.value = stateField.value.copy(
                        isLoading = false,
                        isLoaded = backend.isLoaded,
                        error = e.message,
                        mmprojPath = backend.mmprojPath,
                        supportsVision = backend.supportsVision,
                    )
                }
            }
        }
    }

    /** 同步已加载主模型的投影器，成功时返回当前视觉能力状态。 */
    suspend fun syncMainProjector(mmprojPath: String?): Result<Boolean> = withContext(ioDispatcher) {
        withEngineLock(SlotType.MAIN) { syncMainProjectorLocked(mmprojPath) }
    }

    private suspend fun syncMainProjectorLocked(mmprojPath: String?): Result<Boolean> = withContext(NonCancellable) {
        val current = _mainSlot.value
        if (!current.isLoaded || !mainBackend.isLoaded) {
            return@withContext Result.failure(IllegalStateException("主模型尚未加载"))
        }
        val expected = mmprojPath?.takeIf(String::isNotBlank)
        if (current.mmprojPath == expected && current.supportsVision == (expected != null)) {
            return@withContext Result.success(current.supportsVision)
        }
        // 切换失败时也同步真实后端状态，避免旧投影器继续冒充新配对。
        val unload = if (mainBackend.mmprojPath != null || mainBackend.supportsVision) {
            mainBackend.unloadProjector()
        } else Result.success(Unit)
        val result = unload.fold(
            onSuccess = { if (expected == null) Result.success(false) else mainBackend.loadProjector(expected) },
            onFailure = { Result.failure(it) },
        )
        _mainSlot.value = current.copy(
            mmprojPath = mainBackend.mmprojPath,
            supportsVision = mainBackend.supportsVision,
            error = result.exceptionOrNull()?.message,
        )
        onStateChanged?.invoke()
        result.map { mainBackend.supportsVision }
    }

    suspend fun unloadModel(slot: SlotType): Unit = withContext(ioDispatcher) {
        withEngineLock(slot, LocalOperationKind.UNLOAD) {
            unloadSlotLocked(slot)
            onStateChanged?.invoke()
        }
    }

    /** 当场检查空闲并预约锁，避免卸载请求排到下一轮生成或模型切换之后。 */
    suspend fun unloadIfIdle(slot: SlotType): Boolean {
        val state = slotResources(slot).first
        val expected = state.value
        if (!expected.isLoaded || expected.isLoading || !operationMutex.tryLock()) return false
        try {
            if (state.value !== expected || runtime.value.waiting.isNotEmpty()) return false
            val request = monitor.operation(slot, LocalOperationKind.UNLOAD)
            return withContext(ioDispatcher) {
                runLocked(request, slot) {
                    unloadSlotLocked(slot)
                    onStateChanged?.invoke()
                    true
                }
            }
        } catch (_: ReleasedEngineException) {
            return false
        } finally {
            operationMutex.unlock()
        }
    }

    fun generate(
        prompt: String,
        config: GenerateConfig = GenerateConfig(),
        images: List<ByteArray> = emptyList(),
    ): Flow<String> = generateInternal(prompt, config, images, null)

    fun generateWithUsage(
        prompt: String,
        config: GenerateConfig,
        images: List<ByteArray>,
        onUsage: (LocalGenerationUsage) -> Unit,
        modelName: String? = null,
    ): Flow<String> = generateInternal(prompt, config, images, onUsage, modelName)

    private fun generateInternal(
        prompt: String,
        config: GenerateConfig,
        images: List<ByteArray>,
        onUsage: ((LocalGenerationUsage) -> Unit)?,
        modelName: String? = null,
    ): Flow<String> = flow {
        withEngineLock(SlotType.MAIN, LocalOperationKind.GENERATE) {
            val progress = monitor.currentProgress()
            progress.attempt = inferenceLedger.start(modelName ?: mainSlot.value.modelName, local = true)
            if (modelName != null) ensureMainModelLoadedByNameLocked(modelName).getOrThrow()
            check(mainBackend.isLoaded) { "No model loaded in main slot" }
            // collect 返回前保留锁；结构化取消会等待正在执行的 JNI 调用及其收尾退出。
            if (onUsage == null && images.isNotEmpty()) {
                check(mainBackend.supportsVision) { "主模型视觉编码器尚未加载" }
            }
            val usage = onUsage?.let { callback ->
                { result: LocalGenerationUsage ->
                    progress.receipt(result.promptTokens, result.completionTokens)
                    callback(result)
                }
            }
            var firstText = true
            mainBackend.generateMeasured(prompt, config, images, usage, progress).collect { text ->
                if (firstText && text.isNotEmpty()) {
                    firstText = false
                    monitor.firstText()
                }
                emit(text)
            }
        }
    }.flowOn(ioDispatcher)

    suspend fun embed(text: String): Result<FloatArray> = withContext(ioDispatcher) {
        withEngineLock(SlotType.EMBEDDING, LocalOperationKind.EMBED) {
            if (!embeddingBackend.isLoaded)
                return@withEngineLock Result.failure(IllegalStateException("No embedding model loaded"))
            embeddingBackend.embed(text)
        }
    }

    suspend fun embedBatch(texts: List<String>): Result<List<FloatArray>> = withContext(ioDispatcher) {
        withEngineLock(SlotType.EMBEDDING, LocalOperationKind.EMBED) {
            if (!embeddingBackend.isLoaded)
                return@withEngineLock Result.failure(IllegalStateException("No embedding model loaded"))
            val results = mutableListOf<FloatArray>()
            for (text in texts) {
                embeddingBackend.embed(text).fold(
                    onSuccess = { results.add(it) },
                    onFailure = { return@withEngineLock Result.failure(it) }
                )
            }
            Result.success(results)
        }
    }

    suspend fun rerank(
        query: String,
        documents: List<String>,
        topN: Int = 5
    ): Result<List<Pair<Int, Float>>> = withContext(ioDispatcher) {
        withEngineLock(SlotType.RERANK, LocalOperationKind.RERANK) {
            if (!rerankBackend.isLoaded)
                return@withEngineLock Result.failure(IllegalStateException("No reranker model loaded"))

            val queryEmb = rerankBackend.embed(query)
                .getOrElse { return@withEngineLock Result.failure(it) }

            val scored = documents.mapIndexed { idx, doc ->
                val docEmb = rerankBackend.embed(doc)
                    .getOrElse { return@withEngineLock Result.failure(it) }
                Pair(idx, cosineSimilarity(queryEmb, docEmb))
            }.sortedByDescending { it.second }.take(topN)

            Result.success(scored)
        }
    }

    private fun slotResources(slot: SlotType) = when (slot) {
        SlotType.MAIN -> _mainSlot to mainBackend
        SlotType.EMBEDDING -> _embeddingSlot to embeddingBackend
        SlotType.RERANK -> _rerankSlot to rerankBackend
    }

    private fun unloadSlotLocked(slot: SlotType) {
        val (stateField, backend) = slotResources(slot)
        if (slot == SlotType.EMBEDDING) embeddingGeneration.incrementAndGet()
        backend.release()
        stateField.value = SlotState()
    }

    // 活动状态、版本与计时任务统一在 lifecycleGuard 内读写。
    private fun cancelIdleUnloadLocked(slot: SlotType) {
        val activity = slotActivities.getValue(slot)
        activity.generation++
        val job = activity.idleJob
        activity.idleJob = null
        job?.cancel()
    }

    private fun scheduleIdleUnloadLocked(slot: SlotType) {
        val timeoutMillis = _idleUnloadTimeoutMillis.value ?: return
        val activity = slotActivities.getValue(slot)
        val (stateField, _) = slotResources(slot)
        if (isReleased || activity.busy || !stateField.value.isLoaded) return
        val generation = activity.generation
        // 创建任务时立即开始计时，恢复执行仍使用推理分发器。
        activity.idleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                delay(timeoutMillis)
                withEngineLock(slot, LocalOperationKind.UNLOAD, idleTimer = true) {
                    val shouldUnload = synchronized(lifecycleGuard) {
                        if (isReleased || activity.busy || activity.generation != generation ||
                            _idleUnloadTimeoutMillis.value == null || !stateField.value.isLoaded
                        ) {
                            false
                        } else {
                            // 到期任务取得槽位的释放权，释放期间阻止新的空闲计时任务。
                            activity.idleJob = null
                            activity.generation++
                            activity.busy = true
                            true
                        }
                    }
                    if (shouldUnload) {
                        try {
                            unloadSlotLocked(slot)
                            onStateChanged?.invoke()
                        } finally {
                            synchronized(lifecycleGuard) {
                                activity.busy = false
                                scheduleIdleUnloadLocked(slot)
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                // 活动、偏好变更或引擎关闭均可取消等待中的计时任务。
            } catch (_: ReleasedEngineException) {
                // 引擎可能在任务等待互斥锁期间已关闭。
            }
        }
    }

    private suspend fun <T> withEngineLock(
        slot: SlotType,
        kind: LocalOperationKind = LocalOperationKind.PREPARE,
        idleTimer: Boolean = false,
        block: suspend () -> T,
    ): T {
        synchronized(lifecycleGuard) { if (isReleased) throw ReleasedEngineException() }
        val request = monitor.operation(slot, kind)
        if (!operationMutex.tryLock()) {
            monitor.enqueue(request)
            try {
                operationMutex.lock()
            } catch (e: Throwable) {
                monitor.dequeue(request)
                throw e
            }
        }
        try {
            // 超时任务要先核对自己的槽位版本，不能在持锁时取消自身。
            return runLocked(request, slot.takeUnless { idleTimer }, block)
        } finally {
            operationMutex.unlock()
        }
    }

    private suspend fun <T> runLocked(
        request: LocalInferenceOperation,
        activeSlot: SlotType?,
        block: suspend () -> T,
    ): T {
        monitor.acquired(request)
        var error: Throwable? = null
        try {
            return coroutineScope {
                currentCoroutineContext().ensureActive()
                val operation = currentCoroutineContext().job
                synchronized(lifecycleGuard) {
                    if (isReleased) throw ReleasedEngineException()
                    activeOperation = operation
                    if (activeSlot != null) {
                        // 持锁入口覆盖整个槽位操作，包括内部加载与投影器同步。
                        cancelIdleUnloadLocked(activeSlot)
                        slotActivities.getValue(activeSlot).busy = true
                    }
                }
                try {
                    block()
                } finally {
                    synchronized(lifecycleGuard) {
                        if (activeSlot != null) {
                            slotActivities.getValue(activeSlot).busy = false
                            scheduleIdleUnloadLocked(activeSlot)
                        }
                        activeOperation = null
                    }
                }
            }
        } catch (e: Throwable) {
            error = e
            throw e
        } finally {
            monitor.released(error)
        }
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        return if (normA == 0f || normB == 0f) 0f else dot / (sqrt(normA) * sqrt(normB))
    }

    fun release() {
        val operation = synchronized(lifecycleGuard) {
            if (isReleased) return
            isReleased = true
            SlotType.entries.forEach(::cancelIdleUnloadLocked)
            activeOperation
        }
        operation?.cancel(CancellationException("Local inference engine is released"))
        // 不阻塞调用线程；资源释放仍需等持锁操作完全退出。
        scope.launch {
            try {
                operationMutex.withLock {
                    mainBackend.release()
                    embeddingGeneration.incrementAndGet()
                    embeddingBackend.release()
                    rerankBackend.release()
                    _mainSlot.value = SlotState()
                    _embeddingSlot.value = SlotState()
                    _rerankSlot.value = SlotState()
                    onStateChanged?.invoke()
                }
            } finally {
                scope.cancel()
            }
        }
    }

    private fun formatFileSize(bytes: Long): String {
        return when {
            bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
            bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
            else -> "$bytes B"
        }
    }

    private fun detectQuantization(fileName: String): String {
        val patterns = listOf(
            "Q8_0", "Q6_K", "Q5_K_M", "Q5_K_S", "Q4_K_M", "Q4_K_S",
            "Q3_K_M", "Q2_K", "F16", "F32"
        )
        return patterns.find { fileName.contains(it, ignoreCase = true) } ?: "Unknown"
    }
}
