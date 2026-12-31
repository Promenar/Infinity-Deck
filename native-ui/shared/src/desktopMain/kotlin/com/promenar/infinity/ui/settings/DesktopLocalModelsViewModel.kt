package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.local.inference.LocalHardwareProfile
import com.promenar.infinity.data.local.inference.LocalHardwareSnapshot
import com.promenar.infinity.data.local.inference.LocalIdleUnloadTimeout
import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.LocalModelRevision
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel
import com.promenar.infinity.data.local.inference.buildLocalModelInfo
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.findRecommendationByFilename
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.remote.protocol.LocalProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.local_models_download_failed
import com.promenar.infinity.resources.local_models_import_failed
import com.promenar.infinity.resources.local_models_load_failed
import com.promenar.infinity.resources.local_models_locked
import com.promenar.infinity.resources.local_models_pin_failed
import com.promenar.infinity.resources.local_models_projector_import_failed
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource

/** macOS 桌面端本地推理模型管理状态机：支持单文件与多分片 GGUF 导入、Metal GPU 槽位管理、热更新推荐目录与一键本地测速。 */
internal class DesktopLocalModelsViewModel(
    private val graph: DesktopAppGraph,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val prefs = graph.preferences.open("infinity_settings")
    private val storage = graph.localModelStorage
    private val installer = graph.recordingRuntime.modelInstaller
    private val revisions = graph.localModelRevisionStore
    private val slotStore = graph.localModelSlotStore
    private val overrideStore = graph.localModelOverrideStore
    private val engine get() = graph.localInferenceEngine
    private val edits = Mutex()
    private var testJob: Job? = null

    @Volatile private var detectedHardware = LocalHardwareSnapshot(
        supportsGpuOffload = LocalHardwareProfile.isAppleSiliconMac(), isDesktop = true,
    )
    val hardwareProfile: LocalHardwareSnapshot get() = detectedHardware

    private val _gpuAvailable = MutableStateFlow(hardwareProfile.supportsGpuOffload)
    val gpuAvailable: StateFlow<Boolean> = _gpuAvailable.asStateFlow()

    private val _pinnedRevision = MutableStateFlow<LocalModelRevision?>(revisions.read())
    val pinnedRevision: StateFlow<LocalModelRevision?> = _pinnedRevision.asStateFlow()

    private val _savedSlotPaths = MutableStateFlow(slotStore.readAllSlotPaths())
    val savedSlotPaths: StateFlow<Map<SlotType, String>> = _savedSlotPaths.asStateFlow()

    private val _modelError = MutableStateFlow<StringResource?>(null)
    val modelError: StateFlow<StringResource?> = _modelError.asStateFlow()

    val overrides: StateFlow<Map<String, LocalModelOverride>> = overrideStore.overrides
    val preferredRecordingModel: StateFlow<String?> = overrideStore.preferredRecordingModel
    val recommendations: StateFlow<List<LocalModelRecommendation>> = ModelCatalogRuntime.localRecommendationsFlow
    val downloadsState: StateFlow<Map<String, ModelDownloader.DownloadState>> = installer.downloadsState
    val projectorDownloadsState: StateFlow<Map<String, ModelDownloader.DownloadState>> = installer.projectorDownloadsState
    val downloadState: StateFlow<ModelDownloader.DownloadState?> = installer.state

    private val _isRefreshingCatalog = MutableStateFlow(false)
    val isRefreshingCatalog: StateFlow<Boolean> = _isRefreshingCatalog.asStateFlow()

    private val _testState = MutableStateFlow<LocalModelTestState?>(null)
    val testState: StateFlow<LocalModelTestState?> = _testState.asStateFlow()

    private val _mainSlot = MutableStateFlow(SlotState())
    val mainSlot: StateFlow<SlotState> = _mainSlot.asStateFlow()
    private val _embeddingSlot = MutableStateFlow(SlotState())
    val embeddingSlot: StateFlow<SlotState> = _embeddingSlot.asStateFlow()
    private val _rerankSlot = MutableStateFlow(SlotState())
    val rerankSlot: StateFlow<SlotState> = _rerankSlot.asStateFlow()

    private val _isEngineEnabled = MutableStateFlow(prefs.getBoolean(KEY_LOCAL_MODELS_ENABLED, false))
    val isEngineEnabled: StateFlow<Boolean> = _isEngineEnabled.asStateFlow()

    private val _autoLoadOnStartup = MutableStateFlow(slotStore.readAutoLoadOnStartup())
    val autoLoadOnStartup: StateFlow<Boolean> = _autoLoadOnStartup.asStateFlow()

    private val _idleUnloadTimeout = MutableStateFlow(slotStore.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_DESKTOP))
    val idleUnloadTimeout: StateFlow<LocalIdleUnloadTimeout> = _idleUnloadTimeout.asStateFlow()

    private val _availableModels = MutableStateFlow<List<StoredModel>>(emptyList())
    val availableModels: StateFlow<List<StoredModel>> = _availableModels.asStateFlow()

    private val _modelsLoaded = MutableStateFlow(false)
    val modelsLoaded: StateFlow<Boolean> = _modelsLoaded.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    init {
        viewModelScope.launch(ioDispatcher) {
            detectedHardware = LocalHardwareProfile.current()
            _gpuAvailable.value = detectedHardware.supportsGpuOffload
            val initializedEngine = engine
            _mainSlot.value = initializedEngine.mainSlot.value
            _embeddingSlot.value = initializedEngine.embeddingSlot.value
            _rerankSlot.value = initializedEngine.rerankSlot.value
            refreshModelList()
            launch { initializedEngine.mainSlot.collect { _mainSlot.value = it } }
            launch { initializedEngine.embeddingSlot.collect { _embeddingSlot.value = it } }
            launch { initializedEngine.rerankSlot.collect { _rerankSlot.value = it } }
        }
        viewModelScope.launch {
            prefs.observeKeys().collect { key ->
                if (key == null || key == KEY_LOCAL_MODELS_ENABLED) {
                    _isEngineEnabled.value = prefs.getBoolean(KEY_LOCAL_MODELS_ENABLED, false)
                }
            }
        }
        viewModelScope.launch {
            installer.state.collect { download ->
                if (download?.isComplete == true) {
                    storage.notifyChanged()
                    refreshModelList()
                }
                if (download?.error != null) _modelError.value = Res.string.local_models_download_failed
            }
        }
        viewModelScope.launch {
            installer.downloadsState.collect { downloads ->
                if (downloads.values.any { it.isComplete }) {
                    val catalog = recommendations.value
                    downloads.values.filter { it.isComplete }.forEach { done ->
                        findRecommendationByFilename(catalog, done.fileName)?.let { rec ->
                            overrideStore.seedIfAbsent(
                                rec.filename,
                                LocalModelOverride(
                                    fileName = rec.filename,
                                    displayName = rec.displayName,
                                    type = rec.defaults.type,
                                    contextLength = rec.defaults.contextTokens,
                                    maxOutputTokens = rec.defaults.outputTokens,
                                    capabilities = rec.defaults.capabilities,
                                    enabled = true,
                                    catalogId = rec.id,
                                ),
                            )
                        }
                    }
                    storage.notifyChanged()
                    refreshModelList()
                }
                if (downloads.values.any { it.error != null }) {
                    _modelError.value = Res.string.local_models_download_failed
                }
            }
        }
        viewModelScope.launch {
            installer.projectorDownloadsState.collect { downloads ->
                if (downloads.values.any { it.isComplete }) {
                    storage.notifyChanged()
                    refreshModelList()
                    syncLoadedMainProjector()
                }
                if (downloads.values.any { it.error != null }) {
                    _modelError.value = Res.string.local_models_download_failed
                }
            }
        }
    }

    fun refreshModelList() {
        viewModelScope.launch {
            _availableModels.value = withContext(ioDispatcher) { storage.listModels() }
            _modelsLoaded.value = true
            runCatching { graph.recordingRuntime.controller.refreshLocalModelOptions() }
        }
    }

    fun importModels(files: List<File>) {
        if (files.isEmpty()) return
        viewModelScope.launch {
            if (_isImporting.value) return@launch
            _isImporting.value = true
            _modelError.value = null
            try {
                withContext(ioDispatcher) { storage.importFiles(files) }
                    .onSuccess { refreshModelList() }
                    .onFailure { _modelError.value = Res.string.local_models_import_failed }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun deleteModel(filePath: String) {
        viewModelScope.launch {
            edits.withLock {
                if (revisions.read()?.path == filePath) return@withLock
                listOf(SlotType.MAIN to engine.mainSlot, SlotType.EMBEDDING to engine.embeddingSlot, SlotType.RERANK to engine.rerankSlot)
                    .filter { it.second.value.modelPath == filePath }
                    .forEach { engine.unloadModel(it.first) }
                withContext(ioDispatcher) { storage.deleteModel(filePath) }.onSuccess {
                    overrideStore.remove(File(filePath).name)
                    slotStore.clearModelPath(filePath)
                    _savedSlotPaths.value = slotStore.readAllSlotPaths()
                    refreshModelList()
                }
            }
        }
    }

    fun loadModel(slot: SlotType, modelPath: String) {
        viewModelScope.launch {
            edits.withLock { loadModelLocked(slot, modelPath) }
        }
    }

    private suspend fun loadModelLocked(slot: SlotType, modelPath: String, restoring: Boolean = false) {
        if (!_isEngineEnabled.value) return
        val pin = revisions.read().takeIf { slot == SlotType.MAIN }
        if (pin != null && (pin.path != modelPath || !revisions.verify(pin))) {
            _modelError.value = Res.string.local_models_locked
            return
        }
        if (!_isEngineEnabled.value || (restoring && !autoLoadOnStartup.value)) return
        _modelError.value = null
        engine.loadModel(slot, modelPath)
            .onSuccess {
                slotStore.saveSlotPath(slot, modelPath)
                _savedSlotPaths.value = slotStore.readAllSlotPaths()
            }
            .onFailure { failure ->
                if (failure is CancellationException) throw failure
                _modelError.value = Res.string.local_models_load_failed
            }
    }

    fun unloadModel(slot: SlotType) {
        viewModelScope.launch {
            edits.withLock {
                engine.unloadModel(slot)
                slotStore.clearSlot(slot)
                _savedSlotPaths.value = slotStore.readAllSlotPaths()
            }
        }
    }

    fun installRecordingModel() {
        _modelError.value = null
        installer.start()
    }

    fun cancelDownload() {
        installer.pause()
    }

    fun downloadRecommendation(recommendation: LocalModelRecommendation) {
        _modelError.value = null
        installer.start(recommendation)
    }

    fun cancelRecommendationDownload(recommendationId: String) {
        installer.pause(recommendationId)
    }

    fun downloadProjector(recommendation: LocalModelRecommendation) {
        _modelError.value = null
        val ov = overrideStore.get(recommendation.filename)
        if (ov?.mmprojFileName == LocalModelOverride.MMPROJ_DISABLED) {
            overrideStore.setMmprojFileName(recommendation.filename, null)
            storage.notifyChanged()
            refreshModelList()
            syncLoadedMainProjector()
        }
        if (!installer.installedProjector(recommendation)) {
            installer.startProjector(recommendation)
        }
    }

    fun cancelProjectorDownload(mmprojFilename: String) {
        installer.pauseProjector(mmprojFilename)
    }

    fun importProjectorForModel(model: StoredModel, sourceFile: File) {
        viewModelScope.launch {
            if (_isImporting.value) return@launch
            _isImporting.value = true
            _modelError.value = null
            try {
                withContext(ioDispatcher) { storage.importProjectorFile(sourceFile) }
                    .onSuccess { projector ->
                        overrideStore.setMmprojFileName(model.fileName, projector.fileName)
                        storage.notifyChanged()
                        refreshModelList()
                        if (engine.mainSlot.value.isLoaded && engine.mainSlot.value.modelPath == model.filePath) {
                            engine.syncMainProjector(projector.filePath)
                        }
                    }
                    .onFailure { _modelError.value = Res.string.local_models_projector_import_failed }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun removeProjectorForModel(model: StoredModel) {
        viewModelScope.launch {
            edits.withLock {
                val boundPath = model.mmprojPath
                val boundName = model.mmprojFileName
                val sharedByOther = !boundName.isNullOrBlank() && _availableModels.value.any { other ->
                    other.fileName != model.fileName && other.mmprojFileName.equals(boundName, ignoreCase = true)
                }
                overrideStore.setMmprojFileName(model.fileName, LocalModelOverride.MMPROJ_DISABLED)
                if (engine.mainSlot.value.isLoaded && engine.mainSlot.value.modelPath == model.filePath) {
                    engine.syncMainProjector(null)
                }
                if (!boundPath.isNullOrBlank() && !sharedByOther) {
                    withContext(ioDispatcher) { storage.deleteProjector(boundPath) }
                } else {
                    storage.notifyChanged()
                }
                refreshModelList()
            }
        }
    }

    private fun syncLoadedMainProjector() {
        val current = mainSlot.value
        if (!current.isLoaded || current.modelPath.isNullOrBlank()) return
        viewModelScope.launch {
            edits.withLock {
                val latest = engine.mainSlot.value
                val path = latest.modelPath ?: return@withLock
                if (!latest.isLoaded) return@withLock
                val resolved = withContext(ioDispatcher) {
                    storage.listModelsSnapshot().firstOrNull { it.filePath == path }?.mmprojPath
                }
                if (resolved != latest.mmprojPath) {
                    engine.syncMainProjector(resolved)
                }
            }
        }
    }

    fun refreshCatalog() {
        if (_isRefreshingCatalog.value) return
        viewModelScope.launch(ioDispatcher) {
            _isRefreshingCatalog.value = true
            try {
                runCatching { graph.modelCatalogUpdater.refresh(force = true) }
            } finally {
                _isRefreshingCatalog.value = false
            }
        }
    }

    fun setModelEnabled(fileName: String, enabled: Boolean) {
        overrideStore.setEnabled(fileName, enabled)
        runCatching { graph.recordingRuntime.controller.refreshLocalModelOptions() }
    }

    fun updateModelOverride(override: LocalModelOverride) {
        overrideStore.upsert(override)
        runCatching { graph.recordingRuntime.controller.refreshLocalModelOptions() }
    }

    fun setPreferredRecordingModel(fileName: String?) {
        overrideStore.setPreferredRecordingModel(fileName)
        runCatching { graph.recordingRuntime.controller.refreshLocalModelOptions() }
    }

    fun testLocalModel(stored: StoredModel) {
        testJob?.cancel()
        val fileName = stored.fileName
        testJob = viewModelScope.launch(ioDispatcher) {
            _testState.value = LocalModelTestState(fileName = fileName, running = true)
            val startedAt = System.currentTimeMillis()
            try {
                val ov = overrideStore.get(fileName)
                val info = buildLocalModelInfo(
                    stored = stored,
                    override = ov,
                    loadedSlot = engine.mainSlot.value,
                    localInferenceAvailable = true,
                    localModelsEnabled = true,
                )
                when (info.type) {
                    "embedding" -> {
                        engine.loadModel(SlotType.EMBEDDING, stored.filePath).getOrThrow()
                        val vec = engine.embed("hello").getOrThrow()
                        val elapsed = System.currentTimeMillis() - startedAt
                        _testState.value = LocalModelTestState(
                            fileName = fileName,
                            running = false,
                            success = true,
                            latencyMs = elapsed,
                            message = "${vec.size}D (${elapsed}ms)",
                        )
                    }
                    "rerank" -> {
                        engine.loadModel(SlotType.RERANK, stored.filePath).getOrThrow()
                        val scores = engine.rerank("hello", listOf("hello world", "unrelated")).getOrThrow()
                        val elapsed = System.currentTimeMillis() - startedAt
                        _testState.value = LocalModelTestState(
                            fileName = fileName,
                            running = false,
                            success = true,
                            latencyMs = elapsed,
                            message = "${scores.size} 条 (${elapsed}ms)",
                        )
                    }
                    else -> {
                        engine.ensureMainModelLoaded(stored.filePath).getOrThrow()
                        val protocol = LocalProtocol(
                            engine = engine,
                            modelName = fileName,
                            localReasoning = engine.mainSlot.value.localReasoning,
                            modelReasoningConfig = ov?.reasoningConfig,
                        )
                        val reply = StringBuilder()
                        protocol.sendPrompt(
                            PromptRequest(
                                model = fileName,
                                messages = listOf(ProtocolMessage("user", "Reply with OK.")),
                                stream = true,
                                maxTokens = 16,
                                reasoningEffort = ReasoningEffort.NONE,
                            ),
                        ).collect { chunk ->
                            if (chunk is StreamChunk.TextDelta) reply.append(chunk.content)
                        }
                        val elapsed = System.currentTimeMillis() - startedAt
                        val preview = reply.toString().trim().take(48)
                        _testState.value = LocalModelTestState(
                            fileName = fileName,
                            running = false,
                            success = true,
                            latencyMs = elapsed,
                            message = if (preview.isNotEmpty()) "$preview (${elapsed}ms)" else "${elapsed}ms",
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                _testState.value = null
                throw cancelled
            } catch (error: Exception) {
                _testState.value = LocalModelTestState(
                    fileName = fileName,
                    running = false,
                    success = false,
                    message = error.message ?: "测试失败",
                )
            }
        }
    }

    fun cancelTestLocalModel() {
        testJob?.cancel()
        testJob = null
        _testState.value = null
    }

    fun clearTestState() {
        _testState.value = null
    }

    fun toggleRevision(path: String) {
        viewModelScope.launch {
            edits.withLock {
                _modelError.value = null
                try {
                    val current = revisions.read()
                    if (current?.path == path) {
                        revisions.unpin()
                        _pinnedRevision.value = null
                    } else if (current != null) {
                        _modelError.value = Res.string.local_models_locked
                    } else {
                        val pin = revisions.pin(path)
                        _pinnedRevision.value = pin
                        if (_isEngineEnabled.value && engine.mainSlot.value.modelPath != path) {
                            engine.loadModel(SlotType.MAIN, path).getOrThrow()
                        }
                        slotStore.saveSlotPath(SlotType.MAIN, path)
                        _savedSlotPaths.value = slotStore.readAllSlotPaths()
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    _modelError.value = Res.string.local_models_pin_failed
                }
            }
        }
    }

    fun setAutoLoadOnStartup(enabled: Boolean) {
        slotStore.writeAutoLoadOnStartup(enabled)
        _autoLoadOnStartup.value = enabled
    }

    fun setIdleUnloadTimeout(timeout: LocalIdleUnloadTimeout) {
        slotStore.writeIdleUnloadTimeout(timeout)
        _idleUnloadTimeout.value = timeout
        engine.setIdleUnloadTimeoutMillis(timeout.timeoutMillis)
    }

    fun setEngineEnabled(enabled: Boolean) {
        _isEngineEnabled.value = enabled
        prefs.edit().putBoolean(KEY_LOCAL_MODELS_ENABLED, enabled).apply()
        if (enabled && !autoLoadOnStartup.value) return
        viewModelScope.launch {
            edits.withLock {
                if (_isEngineEnabled.value != enabled) return@withLock
                if (!enabled) {
                    SlotType.entries.forEach { engine.unloadModel(it) }
                    return@withLock
                }
                val toRestore = withContext(ioDispatcher) {
                    slotStore.readRestorableSlotPaths(
                        localModelsEnabled = true,
                        pinnedMainPath = revisions.read()?.path,
                        autoLoadOnStartup = autoLoadOnStartup.value,
                        fileExists = { File(it).isFile },
                    )
                }
                for ((slot, path) in toRestore) {
                    if (!_isEngineEnabled.value || !autoLoadOnStartup.value) break
                    val current = when (slot) {
                        SlotType.MAIN -> mainSlot.value
                        SlotType.EMBEDDING -> embeddingSlot.value
                        SlotType.RERANK -> rerankSlot.value
                    }
                    if (!current.isLoaded && !current.isLoading) loadModelLocked(slot, path, restoring = true)
                }
            }
        }
    }

    fun formatFileSize(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> "%.2f GB".format(bytes / 1_000_000_000.0)
        bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
        bytes >= 1_000 -> "%.1f KB".format(bytes / 1_000.0)
        else -> "$bytes B"
    }

    companion object {
        const val KEY_LOCAL_MODELS_ENABLED = "local_models_enabled"

        fun factory(graph: DesktopAppGraph): ViewModelProvider.Factory = viewModelFactory {
            initializer { DesktopLocalModelsViewModel(graph) }
        }
    }
}
