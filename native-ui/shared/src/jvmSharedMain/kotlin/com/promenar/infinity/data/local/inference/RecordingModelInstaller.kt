package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.catalog.LOCAL_LLAMA_ENGINE_BUILD
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.selectPreferredRecordingRecommendation
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.PlatformPaths
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 推荐 GGUF 的下载由应用持有，引导、设置和折叠切换共享同一下载任务。 */
internal class RecordingModelInstaller(
    private val modelsDir: File,
    preferences: KeyValueStore,
    private val downloader: ModelDownloader,
    private val scope: CoroutineScope,
    // 保留旧调用默认的均衡档选择，平台调用者可传入设备实际总内存。
    private val totalRamBytes: () -> Long = { 7_000_000_000L },
    private val recommendations: () -> List<LocalModelRecommendation> = { ModelCatalogRuntime.localRecommendations },
) {
    constructor(
        paths: PlatformPaths,
        preferences: KeyValueStore,
        downloader: ModelDownloader,
        scope: CoroutineScope,
        totalRamBytes: () -> Long = { 7_000_000_000L },
        recommendations: () -> List<LocalModelRecommendation> = { ModelCatalogRuntime.localRecommendations },
    ) : this(File(paths.filesDir, "models"), preferences, downloader, scope, totalRamBytes, recommendations)

    val revisions = LocalModelRevisionStore(modelsDir, preferences)
    private val stateValue = MutableStateFlow<ModelDownloader.DownloadState?>(null)
    val state = stateValue.asStateFlow()
    private val downloadsValue = MutableStateFlow<Map<String, ModelDownloader.DownloadState>>(emptyMap())
    val downloadsState: StateFlow<Map<String, ModelDownloader.DownloadState>> = downloadsValue.asStateFlow()

    private data class ActiveDownload(
        val recommendation: LocalModelRecommendation,
        val downloader: ModelDownloader,
        val job: Job,
    )

    private val jobs = mutableMapOf<String, ActiveDownload>()
    private var legacyStateId: String? = null

    private fun recordingRecommendations(): List<LocalModelRecommendation> =
        recommendations().filter {
            LocalModelPurpose.RECORDING_ORGANIZE in it.purposes && it.minEngineBuild <= LOCAL_LLAMA_ENGINE_BUILD
        }.ifEmpty { listOf(RecordingModelPackage.recommendation) }

    private fun preferredRecordingModel(): LocalModelRecommendation =
        selectPreferredRecordingRecommendation(recordingRecommendations(), totalRamBytes())
            ?: RecordingModelPackage.recommendation

    val manifest: LocalModelRecommendation
        @Synchronized get() = legacyStateId?.let { jobs[it]?.recommendation }
            ?: installedRecordingModel(recordingRecommendations())
            ?: preferredRecordingModel()

    fun installed(recommendation: LocalModelRecommendation): Boolean {
        val file = File(modelsDir, recommendation.filename)
        return file.name == recommendation.filename && file.isFile && file.length() == recommendation.bytes
    }

    fun installedRecordingModel(recommendations: List<LocalModelRecommendation>): LocalModelRecommendation? =
        selectPreferredRecordingRecommendation(recommendations.filter(::installed), totalRamBytes())
            ?: RecordingModelPackage.legacyRecommendation.takeIf(::installed)

    fun installed(): Boolean = installedRecordingModel(recordingRecommendations()) != null

    @Synchronized fun start() {
        if (installed() || jobs.values.any { LocalModelPurpose.RECORDING_ORGANIZE in it.recommendation.purposes }) return
        start(preferredRecordingModel())
    }

    @Synchronized fun start(recommendation: LocalModelRecommendation) {
        require(recommendation.minEngineBuild <= LOCAL_LLAMA_ENGINE_BUILD) { "模型需要更新的本地推理引擎" }
        val filename = recommendation.filename
        require(filename == File(filename).name && filename.endsWith(".gguf", ignoreCase = true) && '\\' !in filename) {
            "模型文件名非法"
        }
        val id = recommendation.id
        if (installed(recommendation) || jobs.containsKey(id) ||
            jobs.values.any { it.recommendation.filename.equals(filename, ignoreCase = true) }) return
        val progress = File(modelsDir, "$filename.part").length().coerceAtMost(recommendation.bytes)
        val initial = ModelDownloader.DownloadState(
            recommendation.url, filename, totalBytes = recommendation.bytes,
            downloadedBytes = progress, isDownloading = true,
        )
        val taskDownloader = downloader.forIndependentDownload()
        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            val result = taskDownloader.downloadWithFallback(
                listOf(recommendation.url) + recommendation.fallbackUrls,
                filename, recommendation.sha256, recommendation.bytes,
            ) { fraction ->
                updateState(id) { it.copy(downloadedBytes = (fraction * recommendation.bytes).toLong()) }
            }
            updateState(id) {
                it.copy(
                    downloadedBytes = if (result.isSuccess) recommendation.bytes else
                        File(modelsDir, "$filename.part").length().coerceAtMost(recommendation.bytes),
                    isComplete = result.isSuccess,
                    error = result.exceptionOrNull()?.takeUnless { error -> error is CancellationException }?.message,
                )
            }
        }
        jobs[id] = ActiveDownload(recommendation, taskDownloader, job)
        if (LocalModelPurpose.RECORDING_ORGANIZE in recommendation.purposes) legacyStateId = id
        downloadsValue.value = downloadsValue.value + (id to initial)
        if (legacyStateId == id) stateValue.value = initial
        job.invokeOnCompletion { error ->
            synchronized(this) {
                updateState(id) {
                    it.copy(
                        isDownloading = false,
                        downloadedBytes = if (it.isComplete) it.totalBytes else
                            File(modelsDir, "$filename.part").length().coerceAtMost(recommendation.bytes),
                        error = error?.takeUnless { cause -> cause is CancellationException }?.message ?: it.error,
                    )
                }
                jobs.remove(id)
            }
        }
        job.start()
    }

    @Synchronized private fun updateState(
        id: String,
        transform: (ModelDownloader.DownloadState) -> ModelDownloader.DownloadState,
    ) {
        val previous = downloadsValue.value[id] ?: return
        val next = transform(previous)
        downloadsValue.value = downloadsValue.value + (id to next)
        if (legacyStateId == id) stateValue.value = next
    }

    @Synchronized fun pause(recommendationId: String? = null) {
        val active = if (recommendationId != null) {
            jobs[recommendationId]
        } else {
            legacyStateId?.let { jobs[it] }
                ?: jobs.values.firstOrNull { LocalModelPurpose.RECORDING_ORGANIZE in it.recommendation.purposes }
        }
        active?.job?.cancel()
        active?.downloader?.cancel()
    }
}
