package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.recording.*
import com.promenar.infinity.recording.contracts.RecordingAudioArchiveLocator
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingHotwordKnowledgeSource
import com.promenar.infinity.recording.contracts.RecordingLibraryGateway
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.contracts.RecordingModelAssetGateway
import com.promenar.infinity.recording.contracts.RecordingTextProcessingGateway
import com.promenar.infinity.recording.host.InfinityRecordingLogger
import com.promenar.infinity.recording.host.InfinityRecordingHotwordDocumentReader
import com.promenar.infinity.recording.host.InfinityRecordingModelAssetGateway
import com.promenar.infinity.recording.host.InfinityRecordingTextProcessingGateway
import com.promenar.infinity.recording.host.RecordingAsrHttpDownload
import com.promenar.infinity.recording.host.RecordingRefineHttpDownload
import com.promenar.infinity.recording.host.RecordingSpeakerHttpDownload
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin

internal class DesktopRecordingRuntime(
    paths: PlatformPaths,
    preferences: KeyValueStoreFactory,
    assets: PlatformAssets,
    val player: RecordingAudioPlayer = DesktopAudioPlaybackPlayer(),
    captureSource: () -> RecordingAudioSource = { DesktopAudioCaptureSource() },
    libraryBackend: RecordingLibraryBackend = DesktopRecordingLibraryBackend(paths.filesDir.resolve("recording-library")),
    cloudRoute: () -> ResolvedProviderModel? = { null },
    cloudProtocol: (ResolvedProviderModel) -> LlmProtocol = { error("未配置录音整理协议") },
    localModel: () -> SlotState? = { null },
    localProtocol: (String, String) -> LlmProtocol = { _, _ -> error("未配置本地录音整理协议") },
    hotwordKnowledgeSource: RecordingHotwordKnowledgeSource? = null,
    onLocalSessionChanged: (sessionId: String, deleted: Boolean) -> Unit = { _, _ -> },
    listLocalModelOptions: () -> List<RecordingLocalModelOption> = { emptyList() },
    readPreferredLocalModel: () -> String? = { null },
    writePreferredLocalModel: (String?) -> Unit = {},
    localTargetResolver: () -> RecordingLocalTarget? = { null },
    resolveCloudModel: ((String?) -> RecordingCloudRouteResolution)? = null,
    listCloudModelOptions: () -> List<ModelSelectionUiModel> = { emptyList() },
    readQuickCloudModelLabel: (List<ModelSelectionUiModel>) -> String? = { null },
    restoreGate: (suspend () -> Unit)? = null,
) : AutoCloseable {
    private val libraryFiles = DesktopRecordingLibraryFiles(paths)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val models = paths.filesDir.resolve("models")
    val modelInstaller = RecordingModelInstaller(paths, preferences.open("local_model_revision"), ModelDownloader(models), scope)
    val asrInstaller = RecordingAsrModelManager(
        paths.filesDir.resolve("asr-models"), scope, RecordingAsrHttpDownload(ModelDownloader(models)), assets::open,
    )
    val refineInstaller = RecordingRefineModelManager(
        paths.filesDir.resolve("asr-models"), scope, RecordingRefineHttpDownload(ModelDownloader(models)),
    )
    val speakerInstaller = RecordingSpeakerModelManager(
        paths.filesDir.resolve("speaker-models/v1"), scope, RecordingSpeakerHttpDownload(ModelDownloader(models)),
        logger = InfinityRecordingLogger,
    )
    internal val recordingStore = RecordingStore(paths, preferences.open("recording_defaults")).also {
        it.restoreGate = restoreGate
    }
    val textProcessingGateway: RecordingTextProcessingGateway = InfinityRecordingTextProcessingGateway(
        cloudRoute = {
            resolveCloudModel?.invoke(recordingStore.cloudModelId)?.resolved ?: cloudRoute()
        },
        localModel = localModel,
        cloudProtocol = cloudProtocol,
        localProtocol = localProtocol,
        logger = InfinityRecordingLogger,
        localTargetResolver = localTargetResolver,
    )
    val modelAssetGateway: RecordingModelAssetGateway = InfinityRecordingModelAssetGateway(
        asrInstaller, refineInstaller, speakerInstaller, modelInstaller, models, InfinityRecordingLogger,
    )
    val libraryGateway: RecordingLibraryGateway = BackendRecordingLibraryGateway { libraryBackend }
    val library = RecordingLibrary { libraryBackend }
    val archiveCoordinator = RecordingAudioArchiveCoordinator(recordingStore, DesktopRecordingAudioArchiver())
    val exporter = RecordingExporter(
        cacheDir = { paths.cacheDir },
        audioSourceProvider = archiveCoordinator.asResolvingAudioSourceProvider(
            loadSession = { sessionId ->
                controller.state.value.sessions.firstOrNull { it.id == sessionId } ?: recordingStore.readSession(sessionId)
            },
            onSessionRestored = { controller.applyRestoredAudio(it) },
        ),
        audioArchiveLocator = object : RecordingAudioArchiveLocator {
            override fun verifiedArchiveFile(sessionId: String, audioRevision: Long): File? = runCatching {
                if (UUID.fromString(sessionId).toString() != sessionId) return@runCatching null
                val file = recordingStore.archiveAudio(sessionId)
                if (file.canonicalFile != file.absoluteFile || !Files.isRegularFile(file.toPath(), NOFOLLOW_LINKS)) {
                    return@runCatching null
                }
                // 读取已保存的会话元数据，核对归档修订号。
                val metadata = file.resolveSibling("transcript.json").toPath()
                if (!Files.isRegularFile(metadata, NOFOLLOW_LINKS)) return@runCatching null
                val session = Files.newInputStream(metadata, NOFOLLOW_LINKS).bufferedReader().use {
                    decodeRecordingSession(it.readText())
                }
                val archive = session.audio.archive ?: return@runCatching null
                file.takeIf {
                    session.id == sessionId && session.audio.audioRevision == audioRevision &&
                        archive.audioRevision == audioRevision && archive.format == RecordingAudioFormat.M4A_AAC_LC &&
                        archive.verificationVersion > 0 && archive.encodedBytes > 0 && file.length() == archive.encodedBytes
                }
            }.getOrNull()
        },
    )
    private val vad = DesktopRecordingVadAsset(paths.cacheDir.resolve("recording-model-assets/silero_vad.onnx"), assets)
    val controller: RecordingController = RecordingController(
        store = recordingStore,
        recommendedModel = modelInstaller,
        model = RecordingModel(textProcessingGateway, { "说话人 $it" }, InfinityRecordingLogger),
        asr = asrInstaller,
        refine = refineInstaller,
        speakerModels = speakerInstaller,
        hotwordStore = RecordingHotwordStore(libraryFiles.hotwords),
        voiceStore = RecordingVoiceStore(libraryFiles.voiceprints),
        io = scope,
        decoderFactory = RecordingDecoderFactory { request ->
            val directory = request.directory
            if (directory == null) EmptyRecordingDecoder
            else DesktopSherpaAsrEngine.createDecoder(
                directory, vad.file(), request.hotwords, RecordingHardwareAdvisor.recommendedAsrThreads(),
            )
        },
        recordAudio = recordingCaptureFrom(captureSource),
        publishDocument = library::publish,
        refinerFactory = RecordingRefinerFactory { dir, words -> DesktopSherpaAsrEngine.createRefiner(dir, words) },
        speakerEngine = DesktopSherpaSpeakerEngine,
        platform = RecordingControllerPlatform(
            defaultTitle = { "录音 $it" },
            enrollmentTitle = { "录入声纹" },
            assessHardware = { RecordingHardwareAdvisor.assess(desktopRecordingHardwareMetrics()) },
        ),
        archiveCoordinator = archiveCoordinator,
        hotwordDocumentReader = InfinityRecordingHotwordDocumentReader(),
        hotwordKnowledgeSource = hotwordKnowledgeSource,
        onLocalSessionChanged = onLocalSessionChanged,
        listLocalModelOptions = listLocalModelOptions,
        readPreferredLocalModel = readPreferredLocalModel,
        writePreferredLocalModel = writePreferredLocalModel,
        listCloudModelOptions = listCloudModelOptions,
        resolveCloudRouteInfo = { preferred -> resolveCloudModel?.invoke(preferred) },
        readQuickCloudModelLabel = readQuickCloudModelLabel,
    )

    suspend fun shutdown() {
        try {
            scope.coroutineContext[Job]?.cancelAndJoin()
        } finally {
            player.close()
        }
    }

    override fun close() {
        scope.cancel()
        player.close()
    }
}

/** 桌面录音控制器、同步投影和备份事务共用的资料文件。 */
internal class DesktopRecordingLibraryFiles(private val paths: PlatformPaths) {
    val hotwords = paths.recordingsDir.resolve(RecordingHotwordStore.FILE_NAME)
    val voiceprints = paths.recordingsDir.resolve(RecordingVoiceStore.FILE_NAME)

    /** 在恢复事务读写这些文件前导入旧位置。保留原文件和完成标记，避免恢复删除后重新导入。 */
    fun importLegacyBackupFiles() = synchronized(importLock) {
        val marker = paths.noBackupFilesDir.resolve("recording-library-import-v1")
        if (marker.exists()) return@synchronized
        val oldHotwords = paths.filesDir.resolve(RecordingHotwordStore.FILE_NAME)
        val oldVoiceprints = paths.noBackupFilesDir.resolve(RecordingVoiceStore.FILE_NAME)
        val oldVoiceBackup = oldVoiceprints.resolveSibling("${oldVoiceprints.name}.bak")
        if (listOf(oldHotwords, oldVoiceprints, oldVoiceBackup).none { Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS) }) {
            return@synchronized
        }
        importIfAbsent(oldHotwords, hotwords)
        if (!Files.exists(voiceprints.resolveSibling("${voiceprints.name}.bak").toPath(), NOFOLLOW_LINKS)) {
            val source = oldVoiceBackup.takeIf { Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS) } ?: oldVoiceprints
            importIfAbsent(source, voiceprints)
        }
        AtomicFileOps.writeBytesAtomically(marker, byteArrayOf())
    }

    private fun importIfAbsent(source: File, target: File) {
        if (Files.isRegularFile(source.toPath(), NOFOLLOW_LINKS) && !Files.exists(target.toPath(), NOFOLLOW_LINKS)) {
            AtomicFileOps.writeAtomically(target) { output ->
                Files.newInputStream(source.toPath(), NOFOLLOW_LINKS).use { it.copyTo(output) }
            }
        }
    }

    private companion object {
        val importLock = Any()
    }
}

/** 默认资料库落在应用私有目录。应用图可传入统一资料库实现。 */
internal class DesktopRecordingLibraryBackend(private val root: File) : RecordingLibraryBackend {
    override suspend fun find(id: String): RecordingDocument? = readDocument(document(id))

    override suspend fun create(id: String, filename: String, content: ByteArray): RecordingDocument =
        synchronized(writeLock) {
            val target = document(id)
            check(!Files.exists(target.toPath(), NOFOLLOW_LINKS)) { "资料文档已存在" }
            AtomicFileOps.writeBytesAtomically(target, content)
            RecordingDocument(target.absolutePath, Sha256Utils.hash(content))
        }

    override suspend fun update(id: String, base: RecordingDocument, content: String): RecordingDocument =
        synchronized(writeLock) {
            val target = document(id)
            check(readDocument(target) == base) { "资料文档版本冲突" }
            AtomicFileOps.writeTextAtomically(target, content)
            RecordingDocument(target.absolutePath, Sha256Utils.hash(content))
        }

    override suspend fun confirm(id: String) = Unit

    override suspend fun remove(id: String) {
        synchronized(writeLock) {
            Files.deleteIfExists(document(id).toPath())
        }
    }

    private fun document(id: String): File {
        require(UUID.fromString(id).toString() == id) { "无效的录音标识" }
        return root.resolve("$id.md")
    }

    private fun readDocument(target: File): RecordingDocument? =
        if (Files.isRegularFile(target.toPath(), NOFOLLOW_LINKS)) {
            RecordingDocument(target.absolutePath, Sha256Utils.hashFile(target))
        } else null

    private companion object {
        val writeLock = Any()
    }
}

private class DesktopRecordingVadAsset(private val target: File, private val assets: PlatformAssets) {
    @Synchronized
    fun file(): File {
        val digest = "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6"
        if (Files.isRegularFile(target.toPath(), NOFOLLOW_LINKS) && Sha256Utils.hashFile(target) == digest) return target
        val bytes = assets.open("asr/silero_vad.onnx").use { it.readBytes() }
        check(Sha256Utils.hash(bytes) == digest) { "内置录音 VAD 模型校验失败" }
        AtomicFileOps.writeBytesAtomically(target, bytes)
        return target
    }
}
