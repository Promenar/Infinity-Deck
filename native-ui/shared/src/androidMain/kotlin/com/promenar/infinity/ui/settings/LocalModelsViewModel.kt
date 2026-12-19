package com.promenar.infinity.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.inference.*
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.findRecommendationByFilename
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.remote.protocol.LocalProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.StreamChunk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.promenar.infinity.R
import kotlinx.coroutines.launch
import java.io.File

class LocalModelsViewModel internal constructor(
    application: Application,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    constructor(application: Application) : this(application, Dispatchers.IO)

    private val app = application as InfinityApplication
    private val appContext = app.applicationContext
    private val prefs = appContext.getSharedPreferences("infinity_settings", 0)

    private val engine: LocalInferenceEngine = app.localInferenceEngine
    private val storageManager: ModelStorageManager = ModelStorageManager(appContext)
    private val installer = app.recordings.recommendedModel
    private val revisions = LocalModelRevisionStore(appContext)
    private val slotStore = LocalModelSlotStore(appContext)
    private val overrideStore = app.localModelOverrideStore
    private val edits = Mutex()
    private var testJob: Job? = null
    private val _pinnedRevision = MutableStateFlow(revisions.read())
    internal val pinnedRevision = _pinnedRevision.asStateFlow()
    private val _savedSlotPaths = MutableStateFlow(slotStore.readAllSlotPaths())
    internal val savedSlotPaths = _savedSlotPaths.asStateFlow()
    private val _modelError = MutableStateFlow<Int?>(null)
    internal val modelError = _modelError.asStateFlow()

    val overrides: StateFlow<Map<String, LocalModelOverride>> = overrideStore.overrides
    val preferredRecordingModel: StateFlow<String?> = overrideStore.preferredRecordingModel
    val recommendations: StateFlow<List<LocalModelRecommendation>> = ModelCatalogRuntime.localRecommendationsFlow
    val downloadsState: StateFlow<Map<String, ModelDownloader.DownloadState>> = installer.downloadsState
    val projectorDownloadsState: StateFlow<Map<String, ModelDownloader.DownloadState>> = installer.projectorDownloadsState
    private val _isRefreshingCatalog = MutableStateFlow(false)
    val isRefreshingCatalog: StateFlow<Boolean> = _isRefreshingCatalog.asStateFlow()
    private val _testState = MutableStateFlow<LocalModelTestState?>(null)
    internal val testState: StateFlow<LocalModelTestState?> = _testState.asStateFlow()


    val mainSlot: StateFlow<SlotState> = engine.mainSlot
    val embeddingSlot: StateFlow<SlotState> = engine.embeddingSlot
    val rerankSlot: StateFlow<SlotState> = engine.rerankSlot

    val gpuAvailable: Boolean = false

    private val _isEngineEnabled = MutableStateFlow(
        prefs.getBoolean("local_models_enabled", false)
    )
    val isEngineEnabled: StateFlow<Boolean> = _isEngineEnabled.asStateFlow()
    private val mutableAutoLoadOnStartup = MutableStateFlow(slotStore.readAutoLoadOnStartup())
    val autoLoadOnStartup: StateFlow<Boolean> = mutableAutoLoadOnStartup.asStateFlow()

    private val mutableIdleUnloadTimeout = MutableStateFlow(slotStore.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_ANDROID))
    val idleUnloadTimeout: StateFlow<LocalIdleUnloadTimeout> = mutableIdleUnloadTimeout.asStateFlow()

    private val _availableModels = MutableStateFlow<List<StoredModel>>(emptyList())
    val availableModels: StateFlow<List<StoredModel>> = _availableModels.asStateFlow()

    private val _modelsLoaded = MutableStateFlow(false)
    val modelsLoaded: StateFlow<Boolean> = _modelsLoaded.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _importError = MutableStateFlow<String?>(null)
    val importError: StateFlow<String?> = _importError.asStateFlow()

    val downloadState: StateFlow<ModelDownloader.DownloadState?> = installer.state

    init {
        refreshModelList()
        viewModelScope.launch {
            installer.state.collect { download ->
                if (download?.isComplete == true) refreshModelList()
                if (download?.error != null) _modelError.value = R.string.local_models_download_failed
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
                    refreshModelList()
                }
                if (downloads.values.any { it.error != null }) {
                    _modelError.value = R.string.local_models_download_failed
                }
            }
        }
        viewModelScope.launch {
            installer.projectorDownloadsState.collect { downloads ->
                if (downloads.values.any { it.isComplete }) {
                    app.localModelStorage.notifyChanged()
                    refreshModelList()
                    syncLoadedMainProjector()
                }
                if (downloads.values.any { it.error != null }) {
                    _modelError.value = R.string.local_models_download_failed
                }
            }
        }
    }

    fun refreshModelList() {
        viewModelScope.launch {
            _availableModels.value = storageManager.listModels()
            _modelsLoaded.value = true
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            if (_isImporting.value) return@launch
            _isImporting.value = true
            _modelError.value = null
            try {
                storageManager.importModel(uri)
                    .onSuccess { refreshModelList() }
                    .onFailure { _modelError.value = R.string.local_models_import_failed }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun deleteModel(filePath: String) {
        viewModelScope.launch {
            edits.withLock {
                if (revisions.read()?.path == filePath) return@withLock
                listOf(SlotType.MAIN to mainSlot, SlotType.EMBEDDING to embeddingSlot, SlotType.RERANK to rerankSlot)
                    .filter { it.second.value.modelPath == filePath }
                    .forEach { engine.unloadModel(it.first) }
                storageManager.deleteModel(filePath).onSuccess {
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
            _modelError.value = R.string.local_models_locked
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
                _modelError.value = R.string.local_models_load_failed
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

    internal fun installRecordingModel() {
        _modelError.value = null
        installer.start()
    }

    internal fun downloadRecommendation(recommendation: LocalModelRecommendation) {
        _modelError.value = null
        installer.start(recommendation)
    }

    internal fun cancelRecommendationDownload(recommendationId: String) {
        installer.pause(recommendationId)
    }

    internal fun downloadProjector(recommendation: LocalModelRecommendation) {
        _modelError.value = null
        val ov = overrideStore.get(recommendation.filename)
        if (ov?.mmprojFileName == LocalModelOverride.MMPROJ_DISABLED) {
            overrideStore.setMmprojFileName(recommendation.filename, null)
            app.localModelStorage.notifyChanged()
            refreshModelList()
            syncLoadedMainProjector()
        }
        if (!installer.installedProjector(recommendation)) {
            installer.startProjector(recommendation)
        }
    }

    internal fun cancelProjectorDownload(mmprojFilename: String) {
        installer.pauseProjector(mmprojFilename)
    }

    internal fun importProjectorForModel(model: StoredModel, uri: Uri) {
        viewModelScope.launch {
            if (_isImporting.value) return@launch
            _isImporting.value = true
            _modelError.value = null
            try {
                storageManager.importProjector(uri)
                    .onSuccess { projector ->
                        overrideStore.setMmprojFileName(model.fileName, projector.fileName)
                        app.localModelStorage.notifyChanged()
                        refreshModelList()
                        if (mainSlot.value.isLoaded && mainSlot.value.modelPath == model.filePath) {
                            engine.syncMainProjector(projector.filePath)
                        }
                    }
                    .onFailure { _modelError.value = R.string.local_models_projector_import_failed }
            } finally {
                _isImporting.value = false
            }
        }
    }

    internal fun removeProjectorForModel(model: StoredModel) {
        viewModelScope.launch {
            edits.withLock {
                val boundPath = model.mmprojPath
                val boundName = model.mmprojFileName
                val sharedByOther = !boundName.isNullOrBlank() && _availableModels.value.any { other ->
                    other.fileName != model.fileName && other.mmprojFileName.equals(boundName, ignoreCase = true)
                }
                overrideStore.setMmprojFileName(model.fileName, LocalModelOverride.MMPROJ_DISABLED)
                if (mainSlot.value.isLoaded && mainSlot.value.modelPath == model.filePath) {
                    engine.syncMainProjector(null)
                }
                if (!boundPath.isNullOrBlank() && !sharedByOther) {
                    storageManager.deleteProjector(boundPath)
                } else {
                    app.localModelStorage.notifyChanged()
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
                val latest = mainSlot.value
                val path = latest.modelPath ?: return@withLock
                if (!latest.isLoaded) return@withLock
                val resolved = withContext(ioDispatcher) {
                    storageManager.listModelsSnapshot().firstOrNull { it.filePath == path }?.mmprojPath
                }
                if (resolved != latest.mmprojPath) {
                    engine.syncMainProjector(resolved)
                }
            }
        }
    }

    internal fun isRecommendationInstalled(recommendation: LocalModelRecommendation): Boolean =
        installer.installed(recommendation)

    fun refreshCatalog() {
        if (_isRefreshingCatalog.value) return
        viewModelScope.launch(ioDispatcher) {
            _isRefreshingCatalog.value = true
            try {
                runCatching { app.modelCatalogUpdater.refresh(force = true) }
            } finally {
                _isRefreshingCatalog.value = false
            }
        }
    }

    fun setModelEnabled(fileName: String, enabled: Boolean) {
        overrideStore.setEnabled(fileName, enabled)
    }

    fun updateModelOverride(override: LocalModelOverride) {
        overrideStore.upsert(override)
    }

    fun setPreferredRecordingModel(fileName: String?) {
        overrideStore.setPreferredRecordingModel(fileName)
    }

    internal fun testLocalModel(stored: StoredModel) {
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
                    loadedSlot = mainSlot.value,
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
                            localReasoning = mainSlot.value.localReasoning,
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

    internal fun toggleRevision(path: String) {
        viewModelScope.launch {
            edits.withLock {
                _modelError.value = null
                try {
                    val current = revisions.read()
                    if (current?.path == path) {
                        revisions.unpin()
                        _pinnedRevision.value = null
                    } else if (current != null) {
                        _modelError.value = R.string.local_models_locked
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
                    _modelError.value = R.string.local_models_pin_failed
                }
            }
        }
    }

    fun cancelDownload() {
        installer.pause()
    }

    fun setAutoLoadOnStartup(enabled: Boolean) {
        slotStore.writeAutoLoadOnStartup(enabled)
        mutableAutoLoadOnStartup.value = enabled
    }

    fun setIdleUnloadTimeout(timeout: LocalIdleUnloadTimeout) {
        slotStore.writeIdleUnloadTimeout(timeout)
        mutableIdleUnloadTimeout.value = timeout
        engine.setIdleUnloadTimeoutMillis(timeout.timeoutMillis)
    }

    fun setEngineEnabled(enabled: Boolean) {
        _isEngineEnabled.value = enabled
        prefs.edit().putBoolean("local_models_enabled", enabled).apply()
        if (enabled && !autoLoadOnStartup.value) return
        viewModelScope.launch {
            edits.withLock {
                if (_isEngineEnabled.value != enabled) return@withLock
                if (!enabled) {
                    // 关闭总开关只卸载内存模型，保留已保存路径。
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

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
            bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
            bytes >= 1_000 -> "%.1f KB".format(bytes / 1_000.0)
            else -> "$bytes B"
        }
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LocalModelsViewModel(application) as T
                }
            }
    }
}
