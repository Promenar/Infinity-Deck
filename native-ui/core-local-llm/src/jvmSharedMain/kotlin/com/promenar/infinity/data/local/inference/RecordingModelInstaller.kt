package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.catalog.LOCAL_LLAMA_ENGINE_BUILD
import com.promenar.infinity.data.model.catalog.LocalModelProjectorSpec
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelRecommendationLoader
import com.promenar.infinity.data.model.catalog.filterRecommendationsByPurpose
import com.promenar.infinity.data.model.catalog.selectPreferredRecordingRecommendation
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.PlatformPaths
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 推荐 GGUF 的跨端下载与安装协调器（Infinity Deck 与 Infinity Voice 共享）。
 *
 * - 支持按 [LocalModelPurpose.RECORDING_ORGANIZE] 过滤录音推荐模型清单；
 * - [start]`(recommendation, includeProjector = false)` 与无参 [start]`()` 保证只下载纯文本主模型 GGUF，
 *   绝不请求或写入任何视觉投影器（`mmproj`）文件，适配纯文本推理包与独立录音应用。
 */
class RecordingModelInstaller(
    private val modelsDir: File,
    preferences: KeyValueStore,
    private val downloader: ModelDownloader,
    private val scope: CoroutineScope,
    // 保留旧调用默认的均衡档选择，平台调用者可传入设备实际总内存。
    private val totalRamBytes: () -> Long = { 7_000_000_000L },
    private val recommendations: () -> List<LocalModelRecommendation> = { LocalModelRecommendationLoader.current() },
) {
    constructor(
        paths: PlatformPaths,
        preferences: KeyValueStore,
        downloader: ModelDownloader,
        scope: CoroutineScope,
        totalRamBytes: () -> Long = { 7_000_000_000L },
        recommendations: () -> List<LocalModelRecommendation> = { LocalModelRecommendationLoader.current() },
    ) : this(File(paths.filesDir, "models"), preferences, downloader, scope, totalRamBytes, recommendations)

    val revisions = LocalModelRevisionStore(modelsDir, preferences)
    private val stateValue = MutableStateFlow<ModelDownloader.DownloadState?>(null)
    val state = stateValue.asStateFlow()
    private val downloadsValue = MutableStateFlow<Map<String, ModelDownloader.DownloadState>>(emptyMap())
    val downloadsState: StateFlow<Map<String, ModelDownloader.DownloadState>> = downloadsValue.asStateFlow()
    private val projectorDownloadsValue = MutableStateFlow<Map<String, ModelDownloader.DownloadState>>(emptyMap())
    val projectorDownloadsState: StateFlow<Map<String, ModelDownloader.DownloadState>> = projectorDownloadsValue.asStateFlow()

    private data class ActiveDownload(
        val recommendation: LocalModelRecommendation,
        val downloader: ModelDownloader,
        val job: Job,
        var projector: ActiveProjectorDownload? = null,
    )

    private data class ActiveProjectorDownload(
        val spec: LocalModelProjectorSpec,
        val downloader: ModelDownloader,
        val job: Job,
        val completion: CompletableDeferred<Result<StoredModel>>,
        val filenames: MutableSet<String> = mutableSetOf(spec.filename),
    )

    private val jobs = mutableMapOf<String, ActiveDownload>()
    private val projectorJobs = mutableMapOf<String, ActiveProjectorDownload>()
    private val projectorFilenamePattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]*\\.gguf")
    private var legacyStateId: String? = null

    /** 返回当前目录中兼容引擎版本且具备 [LocalModelPurpose.RECORDING_ORGANIZE] 用途的推荐列表。 */
    fun recordingRecommendations(): List<LocalModelRecommendation> =
        filterRecommendationsByPurpose(recommendations(), LocalModelPurpose.RECORDING_ORGANIZE)
            .ifEmpty { listOf(RecordingModelPackage.recommendation) }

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

    fun installedProjector(recommendation: LocalModelRecommendation): Boolean =
        recommendation.mmproj?.let(::installedProjectorFile) == true

    fun installedComplete(recommendation: LocalModelRecommendation): Boolean =
        installed(recommendation) && (recommendation.mmproj == null || installedProjector(recommendation))

    private fun installedProjectorFile(projector: LocalModelProjectorSpec): Boolean =
        projectorFilenamePattern.matches(projector.filename) &&
            File(modelsDir, projector.filename).let { it.isFile && it.length() == projector.bytes }

    fun installedRecordingModel(recommendations: List<LocalModelRecommendation>): LocalModelRecommendation? =
        selectPreferredRecordingRecommendation(recommendations.filter(::installed), totalRamBytes())
            ?: RecordingModelPackage.legacyRecommendation.takeIf(::installed)

    fun installed(): Boolean = installedRecordingModel(recordingRecommendations()) != null

    @Synchronized fun start() {
        if (installed() || jobs.values.any { LocalModelPurpose.RECORDING_ORGANIZE in it.recommendation.purposes }) return
        start(preferredRecordingModel(), includeProjector = false)
    }

    @JvmOverloads
    @Synchronized fun start(recommendation: LocalModelRecommendation, includeProjector: Boolean = true) {
        require(recommendation.minEngineBuild <= LOCAL_LLAMA_ENGINE_BUILD) { "模型需要更新的本地推理引擎" }
        val filename = recommendation.filename
        require(filename == File(filename).name && filename.endsWith(".gguf", ignoreCase = true) && '\\' !in filename) {
            "模型文件名非法"
        }
        val id = recommendation.id
        // includeProjector = false 时强制置空 projector，无论主模型是否已落盘都绝不触发 mmproj 校验或下载。
        val projector = if (includeProjector) {
            recommendation.mmproj?.takeUnless(::installedProjectorFile)
        } else {
            null
        }
        if (projector != null) validateProjector(recommendation, projector)
        if (jobs.containsKey(id) ||
            jobs.values.any { it.recommendation.filename.equals(filename, ignoreCase = true) }
        ) return
        if (installed(recommendation)) {
            if (projector != null) startProjector(recommendation)
            return
        }
        val totalBytes = recommendation.bytes + (projector?.bytes ?: 0L)
        val initial = ModelDownloader.DownloadState(
            recommendation.url, filename, totalBytes = totalBytes,
            downloadedBytes = partialBytes(filename, recommendation.bytes), isDownloading = true,
        )
        val taskDownloader = downloader.forIndependentDownload()
        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            try {
                taskDownloader.downloadWithFallback(
                    listOf(recommendation.url) + recommendation.fallbackUrls,
                    filename, recommendation.sha256, recommendation.bytes,
                ) { fraction ->
                    updateState(id) { it.copy(downloadedBytes = progressBytes(fraction, recommendation.bytes)) }
                }.getOrThrow()
                updateState(id) { it.copy(downloadedBytes = recommendation.bytes) }
                if (projector != null) {
                    val context = currentCoroutineContext()
                    val activeProjector = synchronized(this@RecordingModelInstaller) {
                        context.ensureActive()
                        if (installedProjectorFile(projector)) null else {
                            getOrStartProjector(projector).also { active ->
                                jobs.getValue(id).projector = active
                                updateState(id) {
                                    it.copy(
                                        downloadedBytes = recommendation.bytes +
                                            projectorDownloadsValue.value.getValue(projector.filename).downloadedBytes,
                                    )
                                }
                            }
                        }
                    }
                    if (activeProjector != null) {
                        try {
                            activeProjector.completion.await().getOrThrow()
                        } catch (cancelled: CancellationException) {
                            // 等待共享任务完成清理，之后才允许重新补装。
                            withContext(NonCancellable) { activeProjector.completion.join() }
                            throw cancelled
                        }
                    }
                }
                updateState(id) { it.copy(downloadedBytes = totalBytes, isComplete = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                updateState(id) { it.copy(error = error.message ?: "模型下载失败") }
            }
        }
        jobs[id] = ActiveDownload(recommendation, taskDownloader, job)
        if (LocalModelPurpose.RECORDING_ORGANIZE in recommendation.purposes) legacyStateId = id
        downloadsValue.value = downloadsValue.value + (id to initial)
        if (legacyStateId == id) stateValue.value = initial
        job.invokeOnCompletion { error ->
            synchronized(this) {
                jobs.remove(id)
                updateState(id) {
                    val downloaded = if (installed(recommendation)) {
                        recommendation.bytes + (projector?.let { spec ->
                            if (installedProjectorFile(spec)) spec.bytes
                            else partialBytes(spec.filename, spec.bytes)
                        } ?: 0L)
                    } else partialBytes(filename, recommendation.bytes)
                    it.copy(
                        isDownloading = false,
                        downloadedBytes = if (it.isComplete) it.totalBytes else downloaded,
                        error = error?.takeUnless { cause -> cause is CancellationException }?.message ?: it.error,
                    )
                }
            }
        }
        job.start()
    }

    private fun validateProjector(recommendation: LocalModelRecommendation, projector: LocalModelProjectorSpec) {
        require(
            projectorFilenamePattern.matches(projector.filename) &&
                !projector.filename.equals(recommendation.filename, ignoreCase = true),
        ) { "视觉编码器文件名非法" }
        require(projector.bytes > 0 && projector.bytes <= Long.MAX_VALUE - recommendation.bytes) {
            "视觉编码器文件大小非法"
        }
    }

    @Synchronized fun startProjector(recommendation: LocalModelRecommendation) {
        val projector = recommendation.mmproj ?: return
        validateProjector(recommendation, projector)
        if (!installedProjectorFile(projector)) getOrStartProjector(projector)
    }

    // 调用者持有安装器锁，共享任务的注册、订阅与取消使用同一把锁。
    private fun getOrStartProjector(projector: LocalModelProjectorSpec): ActiveProjectorDownload {
        val key = projector.filename.lowercase()
        projectorJobs[key]?.let { active ->
            require(active.spec.bytes == projector.bytes && active.spec.sha256 == projector.sha256) {
                "共享视觉编码器文件元数据不一致"
            }
            active.filenames.add(projector.filename)
            val state = projectorDownloadsValue.value.getValue(active.spec.filename)
            projectorDownloadsValue.value = projectorDownloadsValue.value +
                (projector.filename to state.copy(fileName = projector.filename))
            return active
        }
        val taskDownloader = downloader.forIndependentDownload()
        val completion = CompletableDeferred<Result<StoredModel>>()
        var result: Result<StoredModel>? = null
        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            result = try {
                taskDownloader.downloadWithFallback(
                    listOf(projector.url) + projector.fallbackUrls,
                    projector.filename, projector.sha256, projector.bytes,
                ) { fraction ->
                    updateProjectorState(key) { it.copy(downloadedBytes = progressBytes(fraction, projector.bytes)) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
        val active = ActiveProjectorDownload(projector, taskDownloader, job, completion)
        active.filenames.addAll(projectorDownloadsValue.value.keys.filter { it.equals(projector.filename, ignoreCase = true) })
        projectorJobs[key] = active
        val initial = ModelDownloader.DownloadState(
            projector.url, projector.filename, totalBytes = projector.bytes,
            downloadedBytes = partialBytes(projector.filename, projector.bytes), isDownloading = true,
        )
        projectorDownloadsValue.value = projectorDownloadsValue.value +
            active.filenames.associateWith { initial.copy(fileName = it) }
        job.invokeOnCompletion { error ->
            val outcome = if (error != null) Result.failure(error) else checkNotNull(result)
            synchronized(this) {
                projectorJobs.remove(key)
                updateProjectorState(active) {
                    it.copy(
                        isDownloading = false,
                        isComplete = outcome.isSuccess,
                        downloadedBytes = if (installedProjectorFile(projector)) projector.bytes
                        else partialBytes(projector.filename, projector.bytes),
                        error = outcome.exceptionOrNull()?.takeUnless { cause -> cause is CancellationException }
                            ?.let { cause -> cause.message ?: "视觉编码器下载失败" },
                    )
                }
            }
            completion.complete(outcome)
        }
        job.start()
        return active
    }

    @Synchronized private fun updateProjectorState(
        key: String,
        transform: (ModelDownloader.DownloadState) -> ModelDownloader.DownloadState,
    ) {
        val active = projectorJobs[key] ?: return
        updateProjectorState(active, transform)
    }

    private fun updateProjectorState(
        active: ActiveProjectorDownload,
        transform: (ModelDownloader.DownloadState) -> ModelDownloader.DownloadState,
    ) {
        val previous = projectorDownloadsValue.value.getValue(active.spec.filename)
        val next = transform(previous)
        projectorDownloadsValue.value = projectorDownloadsValue.value +
            active.filenames.associateWith { next.copy(fileName = it) }
        jobs.values.filter { it.projector === active }.forEach { download ->
            updateState(download.recommendation.id) {
                it.copy(downloadedBytes = download.recommendation.bytes + next.downloadedBytes)
            }
        }
    }

    @Synchronized fun pauseProjector(mmprojFilename: String) {
        projectorJobs[mmprojFilename.lowercase()]?.let { active ->
            active.job.cancel()
            active.downloader.cancel()
        }
    }

    private fun partialBytes(filename: String, total: Long): Long =
        File(modelsDir, "$filename.part").length().coerceAtMost(total)

    private fun progressBytes(fraction: Float, total: Long): Long =
        (fraction * total).toLong().coerceIn(0L, total)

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
        if (active != null) {
            active.job.cancel()
            active.downloader.cancel()
            active.projector?.let {
                it.job.cancel()
                it.downloader.cancel()
            }
        }
    }
}
