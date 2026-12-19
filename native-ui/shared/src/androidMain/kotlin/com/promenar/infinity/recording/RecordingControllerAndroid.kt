package com.promenar.infinity.recording

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.local.inference.ModelStorageManager
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.buildLocalModelInfo
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.findRecommendationByFilename
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.protocol.LocalProtocol
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.host.InfinityRecordingHotwordDocumentReader
import com.promenar.infinity.recording.host.InfinityRecordingHotwordKnowledgeSource
import com.promenar.infinity.recording.host.InfinityRecordingLogger
import com.promenar.infinity.recording.host.InfinityRecordingTextProcessingGateway
import com.promenar.infinity.ui.settings.supportsAssignment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal typealias RecordingAudioCapture = suspend (
    Context, RecordingStore, RecordingSession, () -> CaptureCommand, WithRecordingDecoder,
    suspend () -> Unit, RecordingWaveformSampler, suspend (CaptureFrame) -> Unit,
) -> CaptureCommand

private val defaultAndroidCapture: RecordingAudioCapture = ::captureRecording

internal class AndroidRecordingCaptureResilienceBridge(
    private val runtime: AndroidRecordingCaptureRuntime,
    private val io: CoroutineScope,
) : RecordingCaptureResilienceBridge {
    override val captureState = runtime.state
    override val inputDevices = runtime.inputRouter.devices
    private val selected = MutableStateFlow(runtime.inputRouter.activeDevice.value?.id)
    override val selectedInputDeviceId = selected.asStateFlow()

    override fun selectInputDevice(deviceId: String?) {
        // 路由选择当前为同步操作，立即提交选择，避免随后开始采集时使用旧设备。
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

internal fun RecordingController(
    app: InfinityApplication,
    io: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    decoderFactory: RecordingDecoderFactory = RecordingDecoderFactory { createRecordingDecoder(it, app.assets) },
    recordAudio: RecordingAudioCapture = defaultAndroidCapture,
    organizationEnabled: Boolean = true,
    publishDocument: RecordingDocumentPublisher = { item, prepare -> RecordingLibrary(app).publish(item, prepare) },
    recognizeWithWakeLock: suspend (suspend () -> List<RecordingSegment>) -> List<RecordingSegment> =
        { withRecordingRecognitionWakeLock(app, it) },
    refinerFactory: RecordingRefinerFactory = RecordingRefinerFactory { dir, hotwords ->
        createSenseVoiceRefiner(dir, hotwords)
    },
    archiveCoordinator: RecordingAudioArchiveCoordinator? = null,
    captureResilience: RecordingCaptureResilienceBridge? = null,
    store: RecordingStore = RecordingStore(app),
): RecordingController {
    val captureRuntime = runCatching { AndroidRecordingCaptureRegistry.forContext(app) }.getOrNull()
    val resolvedResilience = captureResilience ?: captureRuntime?.let { AndroidRecordingCaptureResilienceBridge(it, io) }
    return RecordingController(
        store = store,
        recommendedModel = RecordingModelInstaller(app, io),
        model = RecordingModel(app),
        asr = RecordingAsrModelManager(app, io),
        refine = RecordingRefineModelManager(app, io),
        speakerModels = RecordingSpeakerModelManager(app, io),
        hotwordStore = RecordingHotwordStore(app.filesDir.resolve(RecordingHotwordStore.FILE_NAME)),
        voiceStore = RecordingVoiceStore(app.noBackupFilesDir.resolve(RecordingVoiceStore.FILE_NAME)),
        io = io,
        decoderFactory = decoderFactory,
        recordAudio = { store, item, command, decoder, started, waveform, frame ->
            if (recordAudio === defaultAndroidCapture && captureRuntime != null) {
                captureRecordingWithRuntime(
                    app, store, item, command, decoder, started, waveform,
                    runtime = captureRuntime,
                    preferredDeviceId = resolvedResilience?.selectedInputDeviceId?.value,
                    onFrame = frame,
                )
            } else {
                recordAudio(app, store, item, command, decoder, started, waveform, frame)
            }
        },
        publishDocument = publishDocument,
        refinerFactory = refinerFactory,
        speakerEngine = RecordingSpeakerAnalysisAndroid,
        platform = RecordingControllerPlatform(
            defaultTitle = { app.getString(R.string.recording_default_title, it) },
            enrollmentTitle = { app.getString(R.string.recording_voice_enroll) },
            assessHardware = { RecordingHardwareAdvisor.assess(app) },
            awaitStartup = { timeout ->
                withTimeoutOrNull(timeout) { app.startupState.first { it == BackupStartupState.Ready } } != null
            },
            isForeground = { ProcessLifecycleOwner.get().lifecycle.currentStateFlow.value.isAtLeast(Lifecycle.State.STARTED) },
            elapsedRealtime = SystemClock::elapsedRealtime,
            scheduleCloudRetry = { RecordingRetryService.ensureScheduled(app) },
            wakeLock = object : RecordingWakeLock {
                override suspend fun <T> hold(action: suspend () -> T): T = withRecordingRecognitionWakeLock(app, action)
            },
        ),
        organizationEnabled = organizationEnabled,
        recognizeWithWakeLock = recognizeWithWakeLock,
        openLegacyOutput = { destination -> requireNotNull(app.contentResolver.openOutputStream(destination, "wt")) },
        archiveCoordinator = archiveCoordinator ?: RecordingAudioArchiveCoordinator(store, AndroidRecordingAudioArchiver()),
        captureResilience = resolvedResilience,
        hotwordDocumentReader = InfinityRecordingHotwordDocumentReader(),
        hotwordKnowledgeSource = InfinityRecordingHotwordKnowledgeSource(
            fileDao = { app.database.fileEntryDao() },
            kgNodeDao = { app.database.kgNodeDao() },
            ensureRoot = {
                app.startupState.first { it == BackupStartupState.Ready }
                app.globalKnowledgeWorkspaceProvisioner.ensureRoot()
            },
            cacheDirectory = { app.cacheDir },
        ),
        onLocalSessionChanged = { sessionId, deleted -> app.publishLocalRecordingChange(sessionId, deleted) },
        listLocalModelOptions = { listAndroidRecordingLocalModelOptions(app) },
        readPreferredLocalModel = { runCatching { app.localModelOverrideStore.preferredRecordingModel.value }.getOrNull() },
        writePreferredLocalModel = { fileName ->
            runCatching { app.localModelOverrideStore.setPreferredRecordingModel(fileName) }
        },
    )
}

internal fun listAndroidRecordingLocalModelOptions(app: InfinityApplication): List<RecordingLocalModelOption> {
    if (!runCatching { app.localInferenceRuntimeGate.isAvailable }.getOrDefault(false)) return emptyList()
    val overrides = runCatching { app.localModelOverrideStore.overrides.value }.getOrDefault(emptyMap())
    val mainSlot = runCatching { app.localInferenceEngine.mainSlot.value }.getOrNull()
    val catalog = ModelCatalogRuntime.localRecommendations
    val stored = runCatching { ModelStorageManager(app).listModelsSnapshot() }.getOrDefault(emptyList())
    return stored.mapNotNull { model ->
        val ov = overrides[model.fileName]
        if (!model.supportsAssignment(SlotType.MAIN, ov)) return@mapNotNull null
        val info = buildLocalModelInfo(
            stored = model,
            override = ov,
            loadedSlot = mainSlot,
            localInferenceAvailable = true,
            localModelsEnabled = true,
        )
        if (info.providerMetadata?.workload != ModelWorkload.GENERATIVE_TEXT) return@mapNotNull null
        val rec = findRecommendationByFilename(catalog, model.fileName)
        val badge = when {
            rec != null && (LocalModelPurpose.CHAT in rec.purposes || LocalModelPurpose.RECORDING_ORGANIZE in rec.purposes) ->
                if (rec.tier == LocalModelTier.BALANCED) RecordingLocalModelBadge.RECOMMENDED else RecordingLocalModelBadge.LIGHT
            else -> RecordingLocalModelBadge.IMPORTED
        }
        val subtitleSegments = buildList {
            add(PlatformFormatters.formatFileSize(model.sizeBytes))
            model.quantization.takeIf { it.isNotBlank() && it != "Unknown" }?.let(::add)
            add(if (info.type == "reasoning") "对话 / 推理" else "对话")
        }
        RecordingLocalModelOption(
            fileName = model.fileName,
            displayName = info.name,
            subtitleSegments = subtitleSegments,
            badge = badge,
        )
    }
}

internal fun resolveAndroidRecordingLocalTarget(app: InfinityApplication): RecordingLocalTarget? {
    if (!app.localInferenceRuntimeGate.isAvailable) return null
    val enabled = app.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
        .getBoolean("local_models_enabled", false)
    if (!enabled) return null
    val mainSlot = app.localInferenceEngine.mainSlot.value
    val overrides = app.localModelOverrideStore.overrides.value
    val stored = runCatching { ModelStorageManager(app).listModelsSnapshot() }.getOrDefault(emptyList())
    val chatCandidates = stored.filter { model ->
        val ov = overrides[model.fileName]
        model.supportsAssignment(SlotType.MAIN, ov) && (ov?.enabled ?: true) &&
            buildLocalModelInfo(model, ov, mainSlot, localInferenceAvailable = true, localModelsEnabled = true)
                .providerMetadata?.workload == ModelWorkload.GENERATIVE_TEXT
    }
    val preferredName = app.localModelOverrideStore.preferredRecordingModel.value
    if (!preferredName.isNullOrBlank()) {
        chatCandidates.firstOrNull { it.fileName.equals(preferredName, ignoreCase = true) }?.let {
            return RecordingLocalTarget(it.fileName, it.filePath)
        }
    }
    if (mainSlot.isLoaded && mainSlot.modelName.isNotBlank()) {
        return RecordingLocalTarget(mainSlot.modelName, mainSlot.modelPath.orEmpty())
    }
    return chatCandidates.firstOrNull()?.let { RecordingLocalTarget(it.fileName, it.filePath) }
}

internal fun RecordingModel(app: InfinityApplication): RecordingModel = RecordingModel(
    gateway = InfinityRecordingTextProcessingGateway(
        cloudRoute = {
            ProviderManager.getInstance().summaryModelId.value.takeIf(String::isNotBlank)?.let { id ->
                (app.providerRequestRouter.resolve(id) as? ProviderResolution.Success)?.value
            }
        },
        localModel = {
            if (app.localInferenceRuntimeGate.isAvailable &&
                app.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE).getBoolean("local_models_enabled", false)
            ) app.localInferenceEngine.mainSlot.value.takeIf { it.isLoaded } else null
        },
        cloudProtocol = { app.createRoutedModelProtocol(it) },
        localProtocol = { name, prefix -> LocalProtocol(app.localInferenceEngine, name, assistantPrefix = prefix) },
        logger = InfinityRecordingLogger,
        localTargetResolver = { resolveAndroidRecordingLocalTarget(app) },
    ),
    defaultSpeakerName = { app.getString(R.string.recording_speaker_default, it) },
    logger = InfinityRecordingLogger,
)

internal fun RecordingController.exportRaw(id: String, destination: Uri) = exportLegacyRaw(id, destination)

internal fun Context.recordingController() = (applicationContext as InfinityApplication).recordings
