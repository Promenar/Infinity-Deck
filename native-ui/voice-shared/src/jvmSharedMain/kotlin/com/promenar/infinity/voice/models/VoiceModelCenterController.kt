package com.promenar.infinity.voice.models

import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.LocalModelStorage
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.recording.RecordingAsrModelManager
import com.promenar.infinity.recording.RecordingAsrModelState
import com.promenar.infinity.recording.RecordingRefineModelManager
import com.promenar.infinity.recording.RecordingSpeakerModelManager
import com.promenar.infinity.recording.contracts.RecordingModelAssetGateway
import com.promenar.infinity.recording.contracts.RecordingModelAssetState
import com.promenar.infinity.recording.contracts.RecordingModelKeys
import com.promenar.infinity.voice.ai.VoiceLocalModelSelector
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Infinity Voice 统一离线模型中心 4 卡标识。 */
public enum class VoiceModelCardId {
    /** 1. 实时语音转写（X-ASR 流式 Zipformer） */
    REALTIME_ASR,

    /** 2. 离线高精度精修（SenseVoice-Small 二遍精修） */
    OFFLINE_REFINE,

    /** 3. 说话人分离与声纹提取（Pyannote + CAM++） */
    SPEAKER_DIARIZATION,

    /** 4. 本地 AI 摘要与纪要整理（GGUF，强制 `includeProjector = false`） */
    LOCAL_SUMMARY_LLM,
}

/** 离线模型中心单张卡片的聚合状态快照。 */
public data class VoiceModelCardState(
    val id: VoiceModelCardId,
    val title: String,
    val modelIdentifier: String,
    val assetState: RecordingModelAssetState,
    val installedBytes: Long,
    val expectedBytes: Long,
    val canDownload: Boolean,
    val canPause: Boolean,
    val canDelete: Boolean,
) {
    public val isInstalled: Boolean
        get() = assetState is RecordingModelAssetState.Installed

    public val isDownloading: Boolean
        get() = assetState is RecordingModelAssetState.Downloading ||
            assetState is RecordingModelAssetState.Installing
}

/** 第 4 卡（本地 AI 摘要模型）下的单个推荐或已导入 GGUF 候选条目状态。 */
public data class VoiceLocalLlmCandidateState(
    val id: String,
    val displayName: String,
    val fileName: String,
    val quantization: String,
    val expectedBytes: Long,
    val installedBytes: Long,
    val isRecommended: Boolean,
    val isInstalled: Boolean,
    val isSelectedDefault: Boolean,
    val assetState: RecordingModelAssetState,
)

/** Infinity Voice 统一离线模型中心全量聚合状态。 */
public data class VoiceModelCenterState(
    val realtimeAsr: VoiceModelCardState,
    val offlineRefine: VoiceModelCardState,
    val speakerDiarization: VoiceModelCardState,
    val localSummaryLlm: VoiceModelCardState,
    val localLlmCandidates: List<VoiceLocalLlmCandidateState>,
    val selectedLocalLlmFileName: String?,
    val totalInstalledBytes: Long,
) {
    public val cards: List<VoiceModelCardState>
        get() = listOf(realtimeAsr, offlineRefine, speakerDiarization, localSummaryLlm)

    public fun card(id: VoiceModelCardId): VoiceModelCardState = when (id) {
        VoiceModelCardId.REALTIME_ASR -> realtimeAsr
        VoiceModelCardId.OFFLINE_REFINE -> offlineRefine
        VoiceModelCardId.SPEAKER_DIARIZATION -> speakerDiarization
        VoiceModelCardId.LOCAL_SUMMARY_LLM -> localSummaryLlm
    }
}

/**
 * Infinity Voice 统一离线模型中心 4 卡状态与生命周期控制器：
 * - 实时聚合 X-ASR、SenseVoice、Speaker Diarization 与本地 AI 摘要 GGUF 四类离线资产状态；
 * - 本地 AI 摘要模型严格过滤 [LocalModelPurpose.RECORDING_ORGANIZE]，在下载与体积统计中强制 `includeProjector = false`（零 `mmproj`）；
 * - 提供统一的下载、暂停、安全卸载删除、切换默认本地摘要模型及总磁盘占用统计。
 */
public class VoiceModelCenterController(
    private val asrRootDir: File,
    private val speakerRootDir: File,
    private val asrManager: RecordingAsrModelManager,
    private val refineManager: RecordingRefineModelManager,
    private val speakerManager: RecordingSpeakerModelManager,
    private val llmInstaller: RecordingModelInstaller,
    private val localModelStorage: LocalModelStorage,
    private val localModelSelector: VoiceLocalModelSelector,
    private val assetGateway: RecordingModelAssetGateway? = null,
    private val localInferenceEngineProvider: () -> LocalInferenceEngine? = { null },
    private val onLocalModelsMutated: (() -> Unit)? = null,
    scope: CoroutineScope? = null,
) : AutoCloseable {

    private val ownedScope: CoroutineScope? = if (scope == null) {
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
    } else {
        null
    }
    private val activeScope: CoroutineScope = scope ?: checkNotNull(ownedScope)

    private val refreshTick = MutableStateFlow(0L)
    private val _state = MutableStateFlow(buildSnapshot())
    public val state: StateFlow<VoiceModelCenterState> = _state.asStateFlow()

    init {
        activeScope.launch {
            combine(
                combine(asrManager.state, refineManager.state, speakerManager.state, ::Triple),
                combine(
                    llmInstaller.downloadsState,
                    localModelStorage.changeVersion,
                    localModelSelector.preferredFileNameFlow,
                    ::Triple,
                ),
                refreshTick,
            ) { _, _, _ ->
                buildSnapshot()
            }.collect { next ->
                _state.value = next
            }
        }
    }

    /** 主动重新扫描磁盘文件大小与安装状态。 */
    public fun refresh() {
        refreshTick.value += 1L
        _state.value = buildSnapshot()
    }

    /**
     * 启动指定离线模型卡片下载；
     * 对于 [VoiceModelCardId.LOCAL_SUMMARY_LLM]，强制传入 `includeProjector = false` 并剥离 `mmproj` 元数据，
     * 绝不触发任何视觉投影器文件下载。
     */
    public fun download(cardId: VoiceModelCardId, recommendationId: String? = null) {
        when (cardId) {
            VoiceModelCardId.REALTIME_ASR -> asrManager.start()
            VoiceModelCardId.OFFLINE_REFINE -> refineManager.start()
            VoiceModelCardId.SPEAKER_DIARIZATION -> speakerManager.start()
            VoiceModelCardId.LOCAL_SUMMARY_LLM -> {
                val recs = localModelSelector.recordingRecommendations()
                val target = if (recommendationId != null) {
                    recs.firstOrNull {
                        it.id.equals(recommendationId, ignoreCase = true) ||
                            it.filename.equals(recommendationId, ignoreCase = true)
                    } ?: throw IllegalArgumentException("未找到属于录音整理用途的推荐模型：$recommendationId")
                } else {
                    selectTargetRecommendation(recs)
                }
                if (target != null) {
                    llmInstaller.start(target.copy(mmproj = null), includeProjector = false)
                } else {
                    llmInstaller.start()
                }
            }
        }
        refresh()
    }

    /** 暂停指定离线模型卡片的进行中下载。 */
    public fun pause(cardId: VoiceModelCardId, recommendationId: String? = null) {
        when (cardId) {
            VoiceModelCardId.REALTIME_ASR -> asrManager.cancel()
            VoiceModelCardId.OFFLINE_REFINE -> refineManager.cancel()
            VoiceModelCardId.SPEAKER_DIARIZATION -> speakerManager.cancel()
            VoiceModelCardId.LOCAL_SUMMARY_LLM -> llmInstaller.pause(recommendationId)
        }
        refresh()
    }

    /**
     * 删除指定离线模型卡片的已安装文件（若正在被活跃识别/推理租约占用则拒绝删除并返回失败）。
     * 对于 [VoiceModelCardId.LOCAL_SUMMARY_LLM]，可通过 [fileNameOrRecommendationId] 指定具体 GGUF，未指定时删除当前选中模型。
     */
    public suspend fun delete(
        cardId: VoiceModelCardId,
        fileNameOrRecommendationId: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            when (cardId) {
                VoiceModelCardId.REALTIME_ASR -> {
                    val key = RecordingModelKeys.asrStreaming(asrManager.spec.version)
                    check(assetGateway?.isLeased(key) != true) { "实时语音转写模型正在使用中，请先停止当前转写" }
                    asrManager.cancel()
                    File(asrRootDir, asrManager.spec.version).deleteRecursively()
                    File(asrRootDir, ".download/${asrManager.spec.archiveName}").delete()
                    File(asrRootDir, ".download/${asrManager.spec.archiveName}.part").delete()
                }
                VoiceModelCardId.OFFLINE_REFINE -> {
                    val key = RecordingModelKeys.refineSenseVoice(refineManager.spec.version)
                    check(assetGateway?.isLeased(key) != true) { "离线高精度精修模型正在使用中，请稍后删除" }
                    refineManager.cancel()
                    File(asrRootDir, refineManager.spec.version).deleteRecursively()
                    File(asrRootDir, ".download/${refineManager.spec.version}").deleteRecursively()
                }
                VoiceModelCardId.SPEAKER_DIARIZATION -> {
                    val key = RecordingModelKeys.speakerDiarization("current")
                    check(assetGateway?.isLeased(key) != true) { "说话人分离模型正在分析音频，请稍后删除" }
                    speakerManager.cancel()
                    File(speakerRootDir, speakerManager.spec.segmentation.name).delete()
                    File(speakerRootDir, speakerManager.spec.embedding.name).delete()
                    File(speakerRootDir, ".download").deleteRecursively()
                }
                VoiceModelCardId.LOCAL_SUMMARY_LLM -> {
                    deleteLocalSummaryLlm(fileNameOrRecommendationId)
                }
            }
            localModelStorage.notifyChanged()
            onLocalModelsMutated?.invoke()
            refresh()
        }
    }

    /** 切换当前默认本地 AI 摘要 GGUF 模型文件名（传 `null` 恢复按硬件内存自动择优）。 */
    public fun selectDefaultLocalLlm(fileName: String?) {
        localModelSelector.setPreferredFileName(fileName)
        onLocalModelsMutated?.invoke()
        refresh()
    }

    override fun close() {
        ownedScope?.cancel()
    }

    private suspend fun deleteLocalSummaryLlm(fileNameOrRecommendationId: String?) {
        val recs = localModelSelector.recordingRecommendations()
        val matchedRec = fileNameOrRecommendationId?.let { query ->
            recs.firstOrNull {
                it.id.equals(query, ignoreCase = true) || it.filename.equals(query, ignoreCase = true)
            }
        }
        llmInstaller.pause(matchedRec?.id)

        val targetFileName = matchedRec?.filename
            ?: fileNameOrRecommendationId?.trim()?.takeIf(String::isNotEmpty)
            ?: localModelSelector.resolveTarget()?.modelName
            ?: return

        val engine = localInferenceEngineProvider()
        val loadedPath = engine?.mainSlot?.value?.modelPath
        if (loadedPath != null && File(loadedPath).name.equals(targetFileName, ignoreCase = true)) {
            engine.unloadModel(SlotType.MAIN)
        }

        val stored = localModelSelector.installedTextModels()
            .firstOrNull { it.fileName.equals(targetFileName, ignoreCase = true) }
        if (stored != null) {
            for (shardPath in stored.shardPaths) {
                File(shardPath).delete()
            }
        } else {
            File(localModelStorage.modelsDir, File(targetFileName).name).delete()
        }
        File(localModelStorage.modelsDir, "${File(targetFileName).name}.part").delete()

        if (localModelSelector.preferredFileName()?.equals(targetFileName, ignoreCase = true) == true) {
            localModelSelector.setPreferredFileName(null)
        }
    }

    private fun buildSnapshot(): VoiceModelCenterState {
        // 1. 实时语音转写（X-ASR）
        val asrDiskInstalled = asrManager.isInstalled()
        val asrAssetState = reconcileManagerState(asrManager.state.value, asrDiskInstalled)
        val asrInstalledBytes = if (asrDiskInstalled) {
            sumRegularFilesBytes(File(asrRootDir, asrManager.spec.version))
        } else {
            0L
        }
        val asrCard = VoiceModelCardState(
            id = VoiceModelCardId.REALTIME_ASR,
            title = TITLE_REALTIME_ASR,
            modelIdentifier = asrManager.spec.version,
            assetState = asrAssetState,
            installedBytes = asrInstalledBytes,
            expectedBytes = asrManager.spec.installedBytes,
            canDownload = !asrDiskInstalled && asrAssetState !is RecordingModelAssetState.Downloading &&
                asrAssetState !is RecordingModelAssetState.Installing,
            canPause = asrAssetState is RecordingModelAssetState.Downloading,
            canDelete = asrDiskInstalled,
        )

        // 2. 离线高精度精修（SenseVoice）
        val refineDiskInstalled = refineManager.isInstalled()
        val refineAssetState = reconcileManagerState(refineManager.state.value, refineDiskInstalled)
        val refineInstalledBytes = if (refineDiskInstalled) {
            sumRegularFilesBytes(File(asrRootDir, refineManager.spec.version))
        } else {
            0L
        }
        val refineCard = VoiceModelCardState(
            id = VoiceModelCardId.OFFLINE_REFINE,
            title = TITLE_OFFLINE_REFINE,
            modelIdentifier = refineManager.spec.version,
            assetState = refineAssetState,
            installedBytes = refineInstalledBytes,
            expectedBytes = refineManager.spec.bytes,
            canDownload = !refineDiskInstalled && refineAssetState !is RecordingModelAssetState.Downloading &&
                refineAssetState !is RecordingModelAssetState.Installing,
            canPause = refineAssetState is RecordingModelAssetState.Downloading,
            canDelete = refineDiskInstalled,
        )

        // 3. 说话人分离与声纹（Speaker Diarization）
        val speakerInstalledModels = speakerManager.installed()
        val speakerDiskInstalled = speakerInstalledModels != null
        val speakerAssetState = reconcileManagerState(speakerManager.state.value, speakerDiskInstalled)
        val speakerInstalledBytes = if (speakerInstalledModels != null) {
            speakerInstalledModels.segmentation.length() + speakerInstalledModels.embedding.length()
        } else {
            0L
        }
        val speakerCard = VoiceModelCardState(
            id = VoiceModelCardId.SPEAKER_DIARIZATION,
            title = TITLE_SPEAKER_DIARIZATION,
            modelIdentifier = "${speakerManager.spec.segmentation.name}+${speakerManager.spec.embedding.name}",
            assetState = speakerAssetState,
            installedBytes = speakerInstalledBytes,
            expectedBytes = speakerManager.spec.installedBytes,
            canDownload = !speakerDiskInstalled && speakerAssetState !is RecordingModelAssetState.Downloading &&
                speakerAssetState !is RecordingModelAssetState.Installing,
            canPause = speakerAssetState is RecordingModelAssetState.Downloading,
            canDelete = speakerDiskInstalled,
        )

        // 4. 本地 AI 摘要模型（仅 RECORDING_ORGANIZE 推荐项 + 已导入纯文本 GGUF，严格零 mmproj）
        val recs = localModelSelector.recordingRecommendations()
        val installedModels = localModelSelector.installedTextModels()
        val installedByLowerName = installedModels.associateBy { it.fileName.lowercase() }
        val resolvedTargetName = localModelSelector.resolveTarget(
            explicitFileName = localModelSelector.preferredFileName(),
        )?.modelName ?: localModelSelector.resolveTarget()?.modelName
        val downloadsMap = llmInstaller.downloadsState.value

        val recommendedLowerNames = mutableSetOf<String>()
        val recommendedCandidates = recs.map { rec ->
            recommendedLowerNames += rec.filename.lowercase()
            val stored = installedByLowerName[rec.filename.lowercase()]
            val isInstalled = stored != null && stored.sizeBytes == rec.bytes
            val dlState = downloadsMap[rec.id]
            val assetState = mapLlmDownloadState(isInstalled = isInstalled, expectedBytes = rec.bytes, download = dlState)
            VoiceLocalLlmCandidateState(
                id = rec.id,
                displayName = rec.displayName,
                fileName = rec.filename,
                quantization = rec.quantization,
                expectedBytes = rec.bytes,
                installedBytes = if (isInstalled) stored!!.sizeBytes else 0L,
                isRecommended = true,
                isInstalled = isInstalled,
                isSelectedDefault = resolvedTargetName?.equals(rec.filename, ignoreCase = true) == true,
                assetState = assetState,
            )
        }

        val importedCandidates = installedModels
            .filter { it.fileName.lowercase() !in recommendedLowerNames }
            .map { stored ->
                VoiceLocalLlmCandidateState(
                    id = stored.id,
                    displayName = stored.modelName.ifBlank { stored.fileName.removeSuffix(".gguf") },
                    fileName = stored.fileName,
                    quantization = stored.quantization,
                    expectedBytes = stored.sizeBytes,
                    installedBytes = stored.sizeBytes,
                    isRecommended = false,
                    isInstalled = true,
                    isSelectedDefault = resolvedTargetName?.equals(stored.fileName, ignoreCase = true) == true,
                    assetState = RecordingModelAssetState.Installed,
                )
            }

        val allLlmCandidates = recommendedCandidates + importedCandidates
        val totalLlmInstalledBytes = installedModels.sumOf { it.sizeBytes }

        val activeLlmCandidate = allLlmCandidates.firstOrNull { it.assetState is RecordingModelAssetState.Downloading }
            ?: allLlmCandidates.firstOrNull { it.isSelectedDefault }
            ?: selectTargetRecommendation(recs)?.let { primary ->
                allLlmCandidates.firstOrNull { it.id == primary.id }
            }
            ?: allLlmCandidates.firstOrNull()

        val llmCardState = activeLlmCandidate?.assetState
            ?: if (installedModels.isNotEmpty()) RecordingModelAssetState.Installed else RecordingModelAssetState.Missing
        val llmExpectedBytes = activeLlmCandidate?.expectedBytes ?: llmInstaller.manifest.bytes
        val llmIdentifier = activeLlmCandidate?.fileName ?: llmInstaller.manifest.filename

        val llmCard = VoiceModelCardState(
            id = VoiceModelCardId.LOCAL_SUMMARY_LLM,
            title = TITLE_LOCAL_SUMMARY_LLM,
            modelIdentifier = llmIdentifier,
            assetState = llmCardState,
            installedBytes = totalLlmInstalledBytes,
            expectedBytes = llmExpectedBytes,
            canDownload = llmCardState !is RecordingModelAssetState.Downloading &&
                (activeLlmCandidate == null || !activeLlmCandidate.isInstalled),
            canPause = llmCardState is RecordingModelAssetState.Downloading,
            canDelete = installedModels.isNotEmpty(),
        )

        val totalDiskBytes = asrInstalledBytes + refineInstalledBytes + speakerInstalledBytes + totalLlmInstalledBytes
        return VoiceModelCenterState(
            realtimeAsr = asrCard,
            offlineRefine = refineCard,
            speakerDiarization = speakerCard,
            localSummaryLlm = llmCard,
            localLlmCandidates = allLlmCandidates,
            selectedLocalLlmFileName = resolvedTargetName,
            totalInstalledBytes = totalDiskBytes,
        )
    }

    private fun selectTargetRecommendation(
        recs: List<LocalModelRecommendation>,
    ): LocalModelRecommendation? {
        if (recs.isEmpty()) return null
        val preferredName = localModelSelector.preferredFileName()
        if (preferredName != null) {
            recs.firstOrNull { it.filename.equals(preferredName, ignoreCase = true) }?.let { return it }
        }
        val manifestName = llmInstaller.manifest.filename
        return recs.firstOrNull { it.filename.equals(manifestName, ignoreCase = true) } ?: recs.first()
    }

    private fun reconcileManagerState(
        raw: RecordingAsrModelState,
        diskInstalled: Boolean,
    ): RecordingModelAssetState = when (raw) {
        is RecordingAsrModelState.Downloading ->
            RecordingModelAssetState.Downloading(raw.downloadedBytes, raw.totalBytes)
        RecordingAsrModelState.Installing -> RecordingModelAssetState.Installing
        is RecordingAsrModelState.Failed ->
            if (diskInstalled) RecordingModelAssetState.Installed
            else RecordingModelAssetState.Failed(messageCode = raw.message)
        RecordingAsrModelState.Installed ->
            if (diskInstalled) RecordingModelAssetState.Installed else RecordingModelAssetState.Missing
        RecordingAsrModelState.Missing ->
            if (diskInstalled) RecordingModelAssetState.Installed else RecordingModelAssetState.Missing
    }

    private fun mapLlmDownloadState(
        isInstalled: Boolean,
        expectedBytes: Long,
        download: ModelDownloader.DownloadState?,
    ): RecordingModelAssetState = when {
        download?.isDownloading == true -> RecordingModelAssetState.Downloading(
            downloadedBytes = download.downloadedBytes.coerceAtMost(expectedBytes),
            totalBytes = expectedBytes,
        )
        isInstalled -> RecordingModelAssetState.Installed
        download?.error != null -> RecordingModelAssetState.Failed(
            messageCode = -1,
            reason = download.error,
        )
        else -> RecordingModelAssetState.Missing
    }

    private fun sumRegularFilesBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    public companion object {
        public const val TITLE_REALTIME_ASR: String = "实时语音转写（X-ASR）"
        public const val TITLE_OFFLINE_REFINE: String = "离线高精度精修（SenseVoice）"
        public const val TITLE_SPEAKER_DIARIZATION: String = "说话人分离与声纹"
        public const val TITLE_LOCAL_SUMMARY_LLM: String = "本地 AI 摘要模型"
    }
}
