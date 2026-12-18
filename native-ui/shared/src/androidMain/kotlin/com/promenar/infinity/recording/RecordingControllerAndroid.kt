package com.promenar.infinity.recording

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.protocol.LocalProtocol
import com.promenar.infinity.recording.host.InfinityRecordingLogger
import com.promenar.infinity.recording.host.InfinityRecordingTextProcessingGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal typealias RecordingAudioCapture = suspend (
    Context, RecordingStore, RecordingSession, () -> CaptureCommand, WithRecordingDecoder,
    suspend () -> Unit, RecordingWaveformSampler, suspend (CaptureFrame) -> Unit,
) -> CaptureCommand
internal fun RecordingController(
    app: InfinityApplication,
    io: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    decoderFactory: RecordingDecoderFactory = RecordingDecoderFactory { createRecordingDecoder(it, app.assets) },
    recordAudio: RecordingAudioCapture = ::captureRecording,
    organizationEnabled: Boolean = true,
    publishDocument: RecordingDocumentPublisher = { item, prepare -> RecordingLibrary(app).publish(item, prepare) },
    recognizeWithWakeLock: suspend (suspend () -> List<RecordingSegment>) -> List<RecordingSegment> =
        { withRecordingRecognitionWakeLock(app, it) },
    refinerFactory: RecordingRefinerFactory = RecordingRefinerFactory { dir, hotwords ->
        createSenseVoiceRefiner(dir, hotwords)
    },
): RecordingController = RecordingController(
    store = RecordingStore(app),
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
        recordAudio(app, store, item, command, decoder, started, waveform, frame)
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
)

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
    ),
    defaultSpeakerName = { app.getString(R.string.recording_speaker_default, it) },
    logger = InfinityRecordingLogger,
)

internal fun RecordingController.exportRaw(id: String, destination: Uri) = exportLegacyRaw(id, destination)

internal fun Context.recordingController() = (applicationContext as InfinityApplication).recordings
