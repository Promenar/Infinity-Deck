package com.promenar.infinity.voice.runtime

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import com.promenar.infinity.core.recording.R
import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.readAndroidTotalRamBytes
import com.promenar.infinity.data.model.catalog.LocalModelPlatform
import com.promenar.infinity.data.model.catalog.LocalModelRecommendationLoader
import com.promenar.infinity.data.security.AndroidKeystoreSecretStore
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.AndroidRealtimeTransport
import com.promenar.infinity.data.sync.realtime.PeerDiscovery
import com.promenar.infinity.data.sync.realtime.TransportProvider
import com.promenar.infinity.doctext.PdfTextExtractor
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.platform.AndroidPlatformAssets
import com.promenar.infinity.platform.AndroidPlatformLifecycleBridge
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformCapabilitiesRegistry
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.platform.voicePlatformCapabilities
import com.promenar.infinity.recording.AndroidRecordingAudioArchiver
import com.promenar.infinity.recording.AndroidRecordingCaptureRegistry
import com.promenar.infinity.recording.AndroidRecordingCaptureRuntime
import com.promenar.infinity.recording.AndroidRecordingDocumentExportRenderer
import com.promenar.infinity.recording.RecordingAndroidHostBridge
import com.promenar.infinity.recording.RecordingAndroidHostRegistry
import com.promenar.infinity.recording.RecordingAsrModelManager
import com.promenar.infinity.recording.RecordingAudioArchiveCoordinator
import com.promenar.infinity.recording.RecordingCaptureResilienceBridge
import com.promenar.infinity.recording.RecordingCaptureState
import com.promenar.infinity.recording.RecordingController
import com.promenar.infinity.recording.RecordingControllerPlatform
import com.promenar.infinity.recording.RecordingDecoderFactory
import com.promenar.infinity.recording.RecordingExporter
import com.promenar.infinity.recording.RecordingHardwareAdvisor
import com.promenar.infinity.recording.readRecordingHardwareMetrics
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingLibrary
import com.promenar.infinity.recording.RecordingModel
import com.promenar.infinity.recording.RecordingRefineModelManager
import com.promenar.infinity.recording.RecordingRefinerFactory
import com.promenar.infinity.recording.RecordingRetryService
import com.promenar.infinity.recording.RecordingSpeakerAnalysisAndroid
import com.promenar.infinity.recording.RecordingSpeakerModelManager
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.RecordingWakeLock
import com.promenar.infinity.recording.captureRecordingWithRuntime
import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import com.promenar.infinity.recording.contracts.RecordingBrandConfig
import com.promenar.infinity.recording.createRecordingDecoder
import com.promenar.infinity.recording.createSenseVoiceRefiner
import com.promenar.infinity.recording.host.InfinityRecordingBinaryDownloadGateway
import com.promenar.infinity.recording.host.InfinityRecordingLogger
import com.promenar.infinity.recording.host.InfinityRecordingModelAssetGateway
import com.promenar.infinity.recording.host.RecordingAsrHttpDownload
import com.promenar.infinity.recording.host.RecordingRefineHttpDownload
import com.promenar.infinity.recording.host.RecordingSpeakerHttpDownload
import com.promenar.infinity.recording.recordingStoreWithPreferences
import com.promenar.infinity.recording.withRecordingRecognitionWakeLock
import com.promenar.infinity.util.LocaleHelper
import com.promenar.infinity.voice.ai.StandaloneRecordingTextProcessingGateway
import com.promenar.infinity.voice.ai.VoiceLocalModelSelector
import com.promenar.infinity.voice.ai.createVoiceByokStore
import com.promenar.infinity.voice.ai.createVoiceLocalModelStorage
import com.promenar.infinity.voice.backup.VoiceBackupManager
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.brand.VoiceOnboardingStore
import com.promenar.infinity.voice.brand.VoiceStorageConventions
import com.promenar.infinity.voice.brand.createVoiceAndroidPlatformPaths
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
import com.promenar.infinity.voice.sync.createAndroidVoiceSyncDatabase
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 一键构建 Infinity Voice Android 端完整运行时装配图，
 * 并自动向 [RecordingAndroidHostRegistry] 注册宿主品牌桥接（支持前台服务、磁贴、深链与云端重试调度）。
 */
public fun createAndroidVoiceRuntimeGraph(
    context: Context,
    brand: VoiceBrandConfig = VoiceBrandConfig.fromSystemProperties(),
    paths: PlatformPaths = createVoiceAndroidPlatformPaths(context),
    preferences: KeyValueStoreFactory = AndroidKeyValueStoreFactory(context.applicationContext),
    secrets: SecretStore = AndroidKeystoreSecretStore(
        context = context.applicationContext,
        preferencesName = VoiceStorageConventions.ANDROID_SECRET_PREFERENCES_NAME,
        keyAlias = VoiceStorageConventions.ANDROID_SECRET_KEY_ALIAS,
    ),
    assets: PlatformAssets = AndroidPlatformAssets(context.applicationContext),
    syncDatabase: VoiceSyncDatabase = createAndroidVoiceSyncDatabase(
        context = context.applicationContext,
        dbFile = paths.voiceSyncDatabaseFile(),
    ),
    transport: TransportProvider? = null,
    discovery: PeerDiscovery? = null,
    localInferenceEngineFactory: () -> LocalInferenceEngine? = { LocalInferenceEngine(context.applicationContext) },
    importer: ExternalAudioImporter = PlatformExternalAudioImporter(),
    registerAndroidHostBridge: Boolean = true,
    launchIntentFactory: ((Context, Boolean) -> Intent)? = null,
    deviceName: String = Build.MODEL?.trim()?.takeIf(String::isNotEmpty) ?: brand.displayName,
    ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
): VoiceRuntimeGraph {
    val appContext = context.applicationContext
    PlatformCapabilitiesRegistry.register { voicePlatformCapabilities() }
    runCatching { PdfTextExtractor.initialize(appContext) }
    LocalModelRecommendationLoader.initializeBundled(assets)

    val modelsDir = File(paths.filesDir, "models").apply { mkdirs() }
    val asrRootDir = File(paths.filesDir, "asr-models").apply { mkdirs() }
    val speakerRootDir = File(paths.filesDir, "speaker-models/v1").apply { mkdirs() }
    val recordingsDir = paths.recordingsDir.canonicalFile.apply { mkdirs() }

    val onboardingStore = VoiceOnboardingStore(preferences)
    val byokStore = createVoiceByokStore(preferences = preferences, secrets = secrets)
    val localModelStorage = createVoiceLocalModelStorage(modelsDir)
    val localModelSelector = VoiceLocalModelSelector(
        storage = localModelStorage,
        preferencesFactory = preferences,
        platform = LocalModelPlatform.ANDROID,
        totalRamBytes = { readAndroidTotalRamBytes(appContext) },
        recommendationsProvider = { LocalModelRecommendationLoader.current(assets) },
    )

    val lazyEngine = LazyLocalInferenceHolder(localInferenceEngineFactory)
    val textGateway = StandaloneRecordingTextProcessingGateway(
        byokStore = byokStore,
        localModelSelector = localModelSelector,
        localInferenceEngineProvider = lazyEngine::getOrCreate,
    )
    val hotwordReader = StandaloneHotwordSourceGateway()

    val store = recordingStoreWithPreferences(
        root = recordingsDir,
        preferences = preferences.open("recording_defaults"),
        savedLanguage = { RecordingLanguage.fromLocale(LocaleHelper.getSavedLanguage(appContext)) },
    )
    val hotwordStore = RecordingHotwordStore(File(paths.filesDir, RecordingHotwordStore.FILE_NAME))
    val voiceStore = RecordingVoiceStore(File(paths.noBackupFilesDir, RecordingVoiceStore.FILE_NAME))

    val modelDownloader = ModelDownloader(modelsDir)
    val downloadGateway = InfinityRecordingBinaryDownloadGateway(modelDownloader)
    val llmInstaller = RecordingModelInstaller(
        modelsDir = modelsDir,
        preferences = preferences.open("voice_local_model_revision"),
        downloader = modelDownloader,
        scope = ioScope,
        totalRamBytes = { readAndroidTotalRamBytes(appContext) },
        recommendations = { LocalModelRecommendationLoader.current(assets) },
    )
    val asrManager = RecordingAsrModelManager(
        root = asrRootDir,
        scope = ioScope,
        download = RecordingAsrHttpDownload(downloadGateway),
        asset = assets::open,
    )
    val refineManager = RecordingRefineModelManager(
        root = asrRootDir,
        scope = ioScope,
        download = RecordingRefineHttpDownload(downloadGateway),
    )
    val speakerManager = RecordingSpeakerModelManager(
        root = speakerRootDir,
        scope = ioScope,
        download = RecordingSpeakerHttpDownload(downloadGateway),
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

    val audioArchiver = AndroidRecordingAudioArchiver()
    val archiveCoordinator = RecordingAudioArchiveCoordinator(store, audioArchiver)
    val exporter = RecordingExporter(
        cacheDir = { paths.cacheDir },
        documentRenderer = AndroidRecordingDocumentExportRenderer(appContext),
        audioSourceProvider = object : RecordingAudioSourceProvider {
            override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader =
                archiveCoordinator.asResolvingAudioSourceProvider(
                    loadSession = { id ->
                        controllerRef.get()?.state?.value?.sessions?.firstOrNull { it.id == id }
                            ?: store.readSession(id)
                    },
                    onSessionRestored = { restored -> controllerRef.get()?.applyRestoredAudio(restored) },
                ).open(ref, range)
        },
        audioArchiveLocator = VerifiedVoiceArchiveLocator(store),
        m4aEncoder = ArchiverBackedM4aStreamEncoder(cacheDir = { paths.cacheDir }, archiver = audioArchiver),
    )

    val lifecycleBridge = runCatching {
        AndroidPlatformLifecycleBridge(
            context = appContext,
            notificationChannelId = "infinity_voice_platform",
            notificationChannelName = brand.displayName,
        )
    }.getOrNull()

    val captureRuntime = runCatching { AndroidRecordingCaptureRegistry.forContext(appContext) }.getOrNull()
    val captureResilience = captureRuntime?.let { VoiceAndroidCaptureResilienceBridge(it, ioScope) }
    val library = RecordingLibrary { VoiceFileRecordingLibraryBackend(File(paths.filesDir, "recording-documents")) }

    val controller = RecordingController(
        store = store,
        recommendedModel = llmInstaller,
        model = RecordingModel(
            gateway = textGateway,
            defaultSpeakerName = { index ->
                runCatching { appContext.getString(R.string.recording_speaker_default, index) }
                    .getOrDefault("说话人 $index")
            },
            logger = InfinityRecordingLogger,
            recommendations = { LocalModelRecommendationLoader.current(assets) },
        ),
        asr = asrManager,
        refine = refineManager,
        speakerModels = speakerManager,
        hotwordStore = hotwordStore,
        voiceStore = voiceStore,
        io = ioScope,
        decoderFactory = RecordingDecoderFactory { request -> createRecordingDecoder(request, appContext.assets) },
        recordAudio = { recStore, session, command, decoder, started, waveform, frame ->
            captureRecordingWithRuntime(
                context = appContext,
                store = recStore,
                session = session,
                command = command,
                withDecoder = decoder,
                onCaptureStarted = started,
                waveform = waveform,
                runtime = captureRuntime ?: AndroidRecordingCaptureRegistry.forContext(appContext),
                preferredDeviceId = captureResilience?.selectedInputDeviceId?.value,
                onFrame = frame,
            )
        },
        publishDocument = library::publish,
        refinerFactory = RecordingRefinerFactory { dir, words -> createSenseVoiceRefiner(dir, words) },
        speakerEngine = RecordingSpeakerAnalysisAndroid,
        platform = RecordingControllerPlatform(
            defaultTitle = { ts ->
                runCatching { appContext.getString(R.string.recording_default_title, ts) }
                    .getOrDefault("录音 $ts")
            },
            enrollmentTitle = {
                runCatching { appContext.getString(R.string.recording_voice_enroll) }
                    .getOrDefault("录入声纹")
            },
            assessHardware = { RecordingHardwareAdvisor.assess(readRecordingHardwareMetrics(appContext)) },
            isForeground = { lifecycleBridge?.isForeground?.value ?: true },
            elapsedRealtime = SystemClock::elapsedRealtime,
            scheduleCloudRetry = { runCatching { RecordingRetryService.ensureScheduled(appContext) } },
            wakeLock = object : RecordingWakeLock {
                override suspend fun <T> hold(action: suspend () -> T): T =
                    withRecordingRecognitionWakeLock(appContext, action)
            },
        ),
        openLegacyOutput = { destination ->
            requireNotNull(appContext.contentResolver.openOutputStream(Uri.parse(destination), "wt"))
        },
        archiveCoordinator = archiveCoordinator,
        captureResilience = captureResilience,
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

    val ownedAndroidTransport = if (transport == null) AndroidRealtimeTransport(appContext) else null
    val resolvedTransport = transport ?: checkNotNull(ownedAndroidTransport)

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
        platform = "Android",
        discovery = discovery,
        acquireMulticastLock = ownedAndroidTransport?.let { androidTransport -> androidTransport::acquireMulticastLock },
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
                com.promenar.infinity.recording.RecordingHotwordPolicy.encode(hotwordStore.read()),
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

    if (registerAndroidHostBridge) {
        RecordingAndroidHostRegistry.register(
            object : RecordingAndroidHostBridge {
                override val brandConfig: RecordingBrandConfig = brand.toRecordingBrandConfig()

                override fun controller(context: Context): RecordingController = controller

                override fun createLaunchIntent(context: Context, autoStart: Boolean): Intent {
                    if (launchIntentFactory != null) {
                        return launchIntentFactory.invoke(context, autoStart)
                    }
                    val baseIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                        ?: Intent(brand.openAction, Uri.parse(brand.openUri)).setPackage(context.packageName)
                    return baseIntent.apply {
                        if (autoStart) {
                            action = "recording.start"
                            putExtra(EXTRA_AUTO_START_RECORDING, true)
                        }
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                }
            },
        )
    }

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
        platformExtrasCloser = { lifecycleBridge?.close() },
    )
}

public const val EXTRA_AUTO_START_RECORDING: String = "com.promenar.infinity.voice.extra.AUTO_START_RECORDING"

private class VoiceAndroidCaptureResilienceBridge(
    private val runtime: AndroidRecordingCaptureRuntime,
    private val io: CoroutineScope,
) : RecordingCaptureResilienceBridge {
    override val captureState = runtime.state
    override val inputDevices = runtime.inputRouter.devices
    private val selected = MutableStateFlow(runtime.inputRouter.activeDevice.value?.id)
    override val selectedInputDeviceId = selected.asStateFlow()

    override fun selectInputDevice(deviceId: String?) {
        io.launch(start = CoroutineStart.UNDISPATCHED) {
            if (deviceId == null) {
                runtime.inputRouter.clearSelection()
                selected.value = null
            } else if (runtime.inputRouter.select(deviceId)) {
                selected.value = deviceId
            }
        }
    }

    override fun onCaptureEnded() {
        when (runtime.state.value) {
            is RecordingCaptureState.Paused, is RecordingCaptureState.Failed -> {
                runtime.stateMachine.beginStop()
                runtime.stateMachine.beginFinalizing()
                runtime.stateMachine.completeFinalizing()
            }
            else -> Unit
        }
    }
}
