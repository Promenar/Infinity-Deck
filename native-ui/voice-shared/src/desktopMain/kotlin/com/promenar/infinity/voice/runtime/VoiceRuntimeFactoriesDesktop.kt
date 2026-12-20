package com.promenar.infinity.voice.runtime

import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.createDesktopLocalInferenceEngine
import com.promenar.infinity.data.model.catalog.LocalModelPlatform
import com.promenar.infinity.data.model.catalog.LocalModelRecommendationLoader
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.DesktopRealtimeTransport
import com.promenar.infinity.data.sync.realtime.PeerDiscovery
import com.promenar.infinity.data.sync.realtime.TransportProvider
import com.promenar.infinity.desktop.MacKeychainSecretStore
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformCapabilitiesRegistry
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.platform.voicePlatformCapabilities
import com.promenar.infinity.recording.DesktopAudioCaptureSource
import com.promenar.infinity.recording.DesktopRecordingAudioArchiver
import com.promenar.infinity.recording.DesktopSherpaAsrEngine
import com.promenar.infinity.recording.DesktopSherpaSpeakerEngine
import com.promenar.infinity.recording.EmptyRecordingDecoder
import com.promenar.infinity.recording.RecordingAsrModelManager
import com.promenar.infinity.recording.RecordingAudioArchiveCoordinator
import com.promenar.infinity.recording.RecordingAudioSource
import com.promenar.infinity.recording.RecordingController
import com.promenar.infinity.recording.RecordingControllerPlatform
import com.promenar.infinity.recording.RecordingDecoderFactory
import com.promenar.infinity.recording.RecordingHardwareAdvisor
import com.promenar.infinity.recording.RecordingHotwordPolicy
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingLibrary
import com.promenar.infinity.recording.RecordingModel
import com.promenar.infinity.recording.RecordingRefineModelManager
import com.promenar.infinity.recording.RecordingRefinerFactory
import com.promenar.infinity.recording.RecordingSpeakerModelManager
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.createDesktopRecordingExporter
import com.promenar.infinity.recording.desktopRecordingHardwareMetrics
import com.promenar.infinity.recording.host.InfinityRecordingLogger
import com.promenar.infinity.recording.host.InfinityRecordingModelAssetGateway
import com.promenar.infinity.recording.host.RecordingAsrHttpDownload
import com.promenar.infinity.recording.host.RecordingRefineHttpDownload
import com.promenar.infinity.recording.host.RecordingSpeakerHttpDownload
import com.promenar.infinity.recording.recordingCaptureFrom
import com.promenar.infinity.utils.AtomicFileOps
import com.promenar.infinity.voice.ai.StandaloneRecordingTextProcessingGateway
import com.promenar.infinity.voice.ai.VoiceLocalModelSelector
import com.promenar.infinity.voice.ai.createVoiceByokStore
import com.promenar.infinity.voice.ai.createVoiceLocalModelStorage
import com.promenar.infinity.voice.backup.VoiceBackupManager
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.brand.VoiceOnboardingStore
import com.promenar.infinity.voice.brand.VoiceStorageConventions
import com.promenar.infinity.voice.brand.createVoiceDesktopPlatformPaths
import com.promenar.infinity.voice.brand.voiceSyncCasDir
import com.promenar.infinity.voice.brand.voiceSyncDatabaseFile
import com.promenar.infinity.voice.hotword.StandaloneHotwordSourceGateway
import com.promenar.infinity.voice.importing.ExternalAudioImportPipeline
import com.promenar.infinity.voice.importing.ExternalAudioImporter
import com.promenar.infinity.voice.importing.PlatformExternalAudioImporter
import com.promenar.infinity.voice.importing.recordVoiceImportedSessionId
import com.promenar.infinity.voice.models.VoiceModelCenterController
import com.promenar.infinity.voice.sync.VoiceSyncCoordinator
import com.promenar.infinity.voice.sync.VoiceSyncDatabase
import com.promenar.infinity.voice.sync.createDesktopVoiceSyncDatabase
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * 一键构建 Infinity Voice macOS Desktop 端完整运行时装配图：
 * - 默认存储于 `~/Library/{Application Support,Logs,Caches}/InfinityVoice`，与 Infinity Deck 完全物理隔离；
 * - 密钥存储隔离至 `com.promenar.infinity.voice.secrets` Keychain 服务；
 * - 配备支持 `MD / TXT / HTML / PDF / PNG / WAV / M4A` 全部 7 种格式的 [createDesktopRecordingExporter]。
 */
public fun createDesktopVoiceRuntimeGraph(
    brand: VoiceBrandConfig = VoiceBrandConfig.fromSystemProperties(),
    paths: PlatformPaths = createVoiceDesktopPlatformPaths(),
    preferences: KeyValueStoreFactory = DesktopKeyValueStoreFactory(
        File(paths.filesDir, "preferences").apply { mkdirs() },
    ),
    secrets: SecretStore = MacKeychainSecretStore(
        indexFile = File(
            paths.noBackupFilesDir.apply { mkdirs() },
            VoiceStorageConventions.DESKTOP_SECRETS_INDEX_FILE_NAME,
        ),
        service = VoiceStorageConventions.DESKTOP_KEYCHAIN_SERVICE,
    ),
    assets: PlatformAssets = DesktopPlatformAssets(),
    syncDatabase: VoiceSyncDatabase = createDesktopVoiceSyncDatabase(
        dbFile = paths.voiceSyncDatabaseFile(),
    ),
    transport: TransportProvider? = null,
    discovery: PeerDiscovery? = null,
    captureSource: () -> RecordingAudioSource = { DesktopAudioCaptureSource() },
    localInferenceEngineFactory: () -> LocalInferenceEngine? = { createDesktopLocalInferenceEngine() },
    importer: ExternalAudioImporter = PlatformExternalAudioImporter(),
    deviceName: String = resolveDesktopDeviceName(brand.displayName),
    ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
): VoiceRuntimeGraph {
    PlatformCapabilitiesRegistry.register { voicePlatformCapabilities() }
    LocalModelRecommendationLoader.initializeBundled(assets)

    val modelsDir = File(paths.filesDir, "models").apply { mkdirs() }
    val asrRootDir = File(paths.filesDir, "asr-models").apply { mkdirs() }
    val speakerRootDir = File(paths.filesDir, "speaker-models/v1").apply { mkdirs() }
    val recordingsDir = paths.recordingsDir.canonicalFile.apply { mkdirs() }

    val onboardingStore = VoiceOnboardingStore(preferences)
    val byokStore = createVoiceByokStore(preferences = preferences, secrets = secrets)
    val localModelStorage = createVoiceLocalModelStorage(modelsDir)
    val totalRamProvider: () -> Long = {
        desktopRecordingHardwareMetrics().totalRamBytes.takeIf { it > 0L } ?: 16_000_000_000L
    }
    val localModelSelector = VoiceLocalModelSelector(
        storage = localModelStorage,
        preferencesFactory = preferences,
        platform = LocalModelPlatform.DESKTOP,
        totalRamBytes = totalRamProvider,
        recommendationsProvider = { LocalModelRecommendationLoader.current(assets) },
    )

    val lazyEngine = LazyLocalInferenceHolder(localInferenceEngineFactory)
    val textGateway = StandaloneRecordingTextProcessingGateway(
        byokStore = byokStore,
        localModelSelector = localModelSelector,
        localInferenceEngineProvider = lazyEngine::getOrCreate,
    )
    val hotwordReader = StandaloneHotwordSourceGateway()

    val store = RecordingStore(paths, preferences.open("recording_defaults"))
    val hotwordStore = RecordingHotwordStore(File(recordingsDir, RecordingHotwordStore.FILE_NAME))
    val voiceStore = RecordingVoiceStore(File(recordingsDir, RecordingVoiceStore.FILE_NAME))

    val modelDownloader = ModelDownloader(modelsDir)
    val llmInstaller = RecordingModelInstaller(
        modelsDir = modelsDir,
        preferences = preferences.open("voice_local_model_revision"),
        downloader = modelDownloader,
        scope = ioScope,
        totalRamBytes = totalRamProvider,
        recommendations = { LocalModelRecommendationLoader.current(assets) },
    )
    val asrManager = RecordingAsrModelManager(
        root = asrRootDir,
        scope = ioScope,
        download = RecordingAsrHttpDownload(ModelDownloader(modelsDir)),
        asset = assets::open,
    )
    val refineManager = RecordingRefineModelManager(
        root = asrRootDir,
        scope = ioScope,
        download = RecordingRefineHttpDownload(ModelDownloader(modelsDir)),
    )
    val speakerManager = RecordingSpeakerModelManager(
        root = speakerRootDir,
        scope = ioScope,
        download = RecordingSpeakerHttpDownload(ModelDownloader(modelsDir)),
        logger = InfinityRecordingLogger,
    )
    val modelAssetGateway = InfinityRecordingModelAssetGateway(
        asr = asrManager,
        refine = refineManager,
        speaker = speakerManager,
        recommendedLlm = llmInstaller,
        recommendedLlmDir = modelsDir,
        logger = InfinityRecordingLogger,
    )

    val controllerRef = AtomicReference<RecordingController?>(null)
    val syncRef = AtomicReference<VoiceSyncCoordinator?>(null)

    val modelCenter = VoiceModelCenterController(
        asrRootDir = asrRootDir,
        speakerRootDir = speakerRootDir,
        asrManager = asrManager,
        refineManager = refineManager,
        speakerManager = speakerManager,
        llmInstaller = llmInstaller,
        localModelStorage = localModelStorage,
        localModelSelector = localModelSelector,
        assetGateway = modelAssetGateway,
        localInferenceEngineProvider = lazyEngine::getOrCreate,
        onLocalModelsMutated = { controllerRef.get()?.refreshLocalModelOptions() },
        scope = ioScope,
    )

    val audioArchiver = DesktopRecordingAudioArchiver()
    val archiveCoordinator = RecordingAudioArchiveCoordinator(store, audioArchiver)
    val exporter = createDesktopRecordingExporter(
        paths = paths,
        store = store,
        assets = assets,
        archiver = audioArchiver,
        archiveCoordinator = archiveCoordinator,
        loadSession = { sessionId ->
            controllerRef.get()?.state?.value?.sessions?.firstOrNull { it.id == sessionId }
                ?: store.readSession(sessionId)
        },
        onSessionRestored = { restored -> controllerRef.get()?.applyRestoredAudio(restored) },
    )

    val vadAsset = VoiceDesktopSileroVadAsset(
        target = File(paths.cacheDir, "recording-model-assets/silero_vad.onnx"),
        assets = assets,
    )
    val library = RecordingLibrary { VoiceFileRecordingLibraryBackend(File(paths.filesDir, "recording-documents")) }

    val controller = RecordingController(
        store = store,
        recommendedModel = llmInstaller,
        model = RecordingModel(
            gateway = textGateway,
            defaultSpeakerName = { index -> "说话人 $index" },
            logger = InfinityRecordingLogger,
            recommendations = { LocalModelRecommendationLoader.current(assets) },
        ),
        asr = asrManager,
        refine = refineManager,
        speakerModels = speakerManager,
        hotwordStore = hotwordStore,
        voiceStore = voiceStore,
        io = ioScope,
        decoderFactory = RecordingDecoderFactory { request ->
            val directory = request.directory
            if (directory == null) {
                EmptyRecordingDecoder
            } else {
                DesktopSherpaAsrEngine.createDecoder(
                    directory,
                    vadAsset.file(),
                    request.hotwords,
                    RecordingHardwareAdvisor.recommendedAsrThreads(),
                )
            }
        },
        recordAudio = recordingCaptureFrom(captureSource),
        publishDocument = library::publish,
        refinerFactory = RecordingRefinerFactory { dir, words ->
            DesktopSherpaAsrEngine.createRefiner(dir, words)
        },
        speakerEngine = DesktopSherpaSpeakerEngine,
        platform = RecordingControllerPlatform(
            defaultTitle = { ts -> "录音 $ts" },
            enrollmentTitle = { "录入声纹" },
            assessHardware = { RecordingHardwareAdvisor.assess(desktopRecordingHardwareMetrics()) },
        ),
        archiveCoordinator = archiveCoordinator,
        hotwordDocumentReader = hotwordReader,
        hotwordKnowledgeSource = null,
        onLocalSessionChanged = { sessionId, deleted ->
            syncRef.get()?.publishLocalRecordingChangedAsync(sessionId = sessionId, deleted = deleted)
        },
        listLocalModelOptions = localModelSelector::listOptions,
        readPreferredLocalModel = localModelSelector::preferredFileName,
        writePreferredLocalModel = localModelSelector::setPreferredFileName,
        logger = InfinityRecordingLogger,
    )
    controllerRef.set(controller)

    val ownedDesktopTransport = if (transport == null) DesktopRealtimeTransport() else null
    val resolvedTransport = transport ?: checkNotNull(ownedDesktopTransport)

    val syncCoordinator = VoiceSyncCoordinator(
        database = syncDatabase,
        preferences = preferences,
        secretStore = secrets,
        recordingStore = store,
        hotwordStore = hotwordStore,
        voiceStore = voiceStore,
        transport = resolvedTransport,
        brand = brand,
        casRoot = paths.voiceSyncCasDir().toPath(),
        deviceName = deviceName,
        platform = "macOS",
        discovery = discovery,
        archiveCoordinator = archiveCoordinator,
        onProjectionApplied = { report ->
            if (report.hotwordsUpdated) {
                controller.applySyncedLibrary("recording_hotwords", report.hotwordsEncoded)
            }
            if (report.voiceprintsUpdated) {
                controller.applySyncedLibrary("recording_voiceprints", report.voiceprintsEncoded)
            }
            if (report.touchedSessionIds.isNotEmpty() || report.deletedSessionIds.isNotEmpty()) {
                controller.reloadFromDisk()
            }
            controller.updateAudioSyncStates(report.audioSyncStates)
        },
        onAudioStatesChanged = controller::updateAudioSyncStates,
        refreshPaths = ownedDesktopTransport?.let { desktopTransport -> desktopTransport::refreshPaths },
    )
    syncRef.set(syncCoordinator)

    val importPipeline = ExternalAudioImportPipeline(
        recordingsDir = recordingsDir,
        store = store,
        importer = importer,
        scope = ioScope,
        controllerProvider = controllerRef::get,
        onSessionCommitted = { importedSession ->
            runCatching { recordVoiceImportedSessionId(preferences, importedSession.id) }
            syncCoordinator.publishLocalRecordingChangedAsync(sessionId = importedSession.id, deleted = false)
        },
    )

    val backupManager = VoiceBackupManager(
        recordingsDir = recordingsDir,
        recordingStore = store,
        hotwordStore = hotwordStore,
        voiceStore = voiceStore,
        byokStore = byokStore,
        onboardingStore = onboardingStore,
        workParentDir = paths.cacheDir,
        localModelSelector = localModelSelector,
        brand = brand,
        onAfterRestoreOrImport = {
            controller.applySyncedLibrary(
                "recording_hotwords",
                RecordingHotwordPolicy.encode(hotwordStore.read()),
            )
            controller.applySyncedLibrary(
                "recording_voiceprints",
                RecordingVoiceStore.encode(voiceStore.read()),
            )
            controller.refreshLocalModelOptions()
            controller.reloadFromDisk()
            runCatching { syncCoordinator.rotateReplicaAfterRestore() }
        },
    )

    return VoiceRuntimeGraph(
        brand = brand,
        paths = paths,
        preferences = preferences,
        secrets = secrets,
        assets = assets,
        store = store,
        hotwordStore = hotwordStore,
        voiceStore = voiceStore,
        byokStore = byokStore,
        localModelStorage = localModelStorage,
        localModelSelector = localModelSelector,
        textGateway = textGateway,
        hotwordReader = hotwordReader,
        modelCenter = modelCenter,
        archiveCoordinator = archiveCoordinator,
        exporter = exporter,
        controller = controller,
        importPipeline = importPipeline,
        syncDatabase = syncDatabase,
        syncCoordinator = syncCoordinator,
        backupManager = backupManager,
        onboardingStore = onboardingStore,
        runtimeScope = ioScope,
        localInferenceEngineCloser = lazyEngine::closeIfCreated,
    )
}

private fun resolveDesktopDeviceName(fallback: String): String =
    runCatching { InetAddress.getLocalHost().hostName?.trim()?.removeSuffix(".local") }
        .getOrNull()
        ?.takeIf(String::isNotBlank)
        ?: fallback

private class VoiceDesktopSileroVadAsset(
    private val target: File,
    private val assets: PlatformAssets,
) {
    @Synchronized
    fun file(): File {
        if (Files.isRegularFile(target.toPath(), NOFOLLOW_LINKS) && Sha256Utils.hashFile(target) == SILERO_VAD_SHA256) {
            return target
        }
        val bytes = assets.open("asr/silero_vad.onnx").use { it.readBytes() }
        check(Sha256Utils.hash(bytes) == SILERO_VAD_SHA256) { "内置录音 VAD 模型 SHA-256 校验失败" }
        AtomicFileOps.writeBytesAtomically(target, bytes)
        return target
    }

    private companion object {
        const val SILERO_VAD_SHA256 = "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6"
    }
}
