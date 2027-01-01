package com.promenar.infinity.recording

import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingHotwordCandidate
import com.promenar.infinity.recording.contracts.RecordingHotwordDocumentReader
import com.promenar.infinity.recording.contracts.RecordingHotwordExtractionResult
import com.promenar.infinity.recording.contracts.RecordingHotwordKnowledgeSource
import com.promenar.infinity.recording.contracts.RecordingKnowledgeDocumentSummary
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

internal enum class RecordingLocalModelBadge {
    RECOMMENDED,
    LIGHT,
    IMPORTED,
}

internal data class RecordingLocalModelOption(
    val fileName: String,
    val displayName: String,
    val subtitleSegments: List<String>,
    val badge: RecordingLocalModelBadge? = null,
)

internal data class RecordingScreenState(
    val sessions: List<RecordingSession> = emptyList(),
    val activeId: String? = null,
    val opening: Boolean = false,
    val appending: Boolean = false,
    val lastDiscardedId: String? = null,
    val audioOnly: Boolean = false,
    val partial: String = "",
    val durationMs: Long = 0,
    val organizingId: String? = null,
    val recognizingId: String? = null,
    val recognizeProgress: Float = 0f,
    val speakerAnalysisId: String? = null,
    val speakerProgress: Float = 0f,
    val refiningId: String? = null,
    val failure: Int? = null,
    val ready: Boolean = false,
    val cloudKey: String? = null,
    val cloudLabel: String? = null,
    val preferredCloudModelId: String? = null,
    val cloudFollowingQuickModel: Boolean = true,
    val cloudFellBackToQuickModel: Boolean = false,
    val cloudEffectiveModelName: String? = null,
    val quickCloudModelLabel: String? = null,
    val availableCloudModels: List<ModelSelectionUiModel> = emptyList(),
    val localLabel: String? = null,
    val localModelOptions: List<RecordingLocalModelOption> = emptyList(),
    val preferredLocalModelFileName: String? = null,
    val refineMode: RecordingRefineMode = RecordingRefineMode.AUTO,
    val refineCapability: RecordingRefineCapability = RecordingRefineCapability.STREAMING_ONLY,
    val refineRuntimeDegraded: Boolean = false,
    val organizeRun: RecordingOrganizeRun? = null,
    val organizeUpdatedId: String? = null,
    val organizeCanceledIds: Set<String> = emptySet(),
    val archivePolicy: RecordingArchivePolicy = RecordingArchivePolicy.KEEP_PCM,
    val audioSyncStates: Map<String, RecordingAudioSyncState> = emptyMap(),
    val syncMode: RecordingSyncMode = RecordingSyncMode.TEXT_AND_M4A,
) {
    val localReady get() = localLabel != null
}

internal data class RecordingAudioExportAvailability(
    val wavFile: File?,
    val m4aFile: File?,
    val canExportWav: Boolean,
    val canExportM4a: Boolean,
)

internal interface RecordingCaptureResilienceBridge {
    val captureState: StateFlow<RecordingCaptureState>
    val inputDevices: StateFlow<List<RecordingInputDevice>>
    val selectedInputDeviceId: StateFlow<String?>
    fun selectInputDevice(deviceId: String?)
    fun onCaptureEnded() = Unit
}

internal typealias RecordingDocumentPublisher = suspend (RecordingSession, suspend (String?, String) -> Unit) -> RecordingDocument

internal data class RecordingBatchDeletion(
    val deleted: Set<String> = emptySet(),
    val failed: Set<String> = emptySet(),
    val unavailable: Int = 0,
)

internal interface RecordingWakeLock {
    suspend fun <T> hold(action: suspend () -> T): T
}

internal object NoRecordingWakeLock : RecordingWakeLock {
    override suspend fun <T> hold(action: suspend () -> T): T = action()
}

internal class RecordingControllerPlatform(
    val defaultTitle: (String) -> String,
    val enrollmentTitle: () -> String,
    val assessHardware: () -> RecordingHardwareAssessment,
    val awaitStartup: suspend (Long) -> Boolean = { true },
    val isForeground: () -> Boolean = { true },
    val elapsedRealtime: () -> Long = { System.nanoTime() / 1_000_000L },
    val scheduleCloudRetry: () -> Unit = {},
    val wakeLock: RecordingWakeLock = NoRecordingWakeLock,
)

internal class RecordingController(
    val store: RecordingStore,
    val recommendedModel: RecordingModelInstaller,
    private val model: RecordingModel,
    private val asr: RecordingAsrModelManager,
    private val refine: RecordingRefineModelManager,
    private val speakerModels: RecordingSpeakerModelManager,
    private val hotwordStore: RecordingHotwordStore,
    private val voiceStore: RecordingVoiceStore,
    private val io: CoroutineScope,
    private val decoderFactory: RecordingDecoderFactory,
    private val recordAudio: PlatformRecordingCapture,
    private val publishDocument: RecordingDocumentPublisher,
    private val refinerFactory: RecordingRefinerFactory,
    private val speakerEngine: RecordingSpeakerEngine,
    private val platform: RecordingControllerPlatform,
    private val organizationEnabled: Boolean = true,
    private val recognizeWithWakeLock: suspend (suspend () -> List<RecordingSegment>) -> List<RecordingSegment> =
        { platform.wakeLock.hold(it) },
    private val openLegacyOutput: ((LegacyImageUri) -> OutputStream)? = null,
    private val archiveCoordinator: RecordingAudioArchiveCoordinator? = null,
    private val captureResilience: RecordingCaptureResilienceBridge? = null,
    private val hotwordDocumentReader: RecordingHotwordDocumentReader? = null,
    private val hotwordKnowledgeSource: RecordingHotwordKnowledgeSource? = null,
    private val onLocalSessionChanged: (sessionId: String, deleted: Boolean) -> Unit = { _, _ -> },
    private val listLocalModelOptions: () -> List<RecordingLocalModelOption> = { emptyList() },
    private val readPreferredLocalModel: () -> String? = { null },
    private val writePreferredLocalModel: (String?) -> Unit = {},
    private val listCloudModelOptions: () -> List<ModelSelectionUiModel> = { emptyList() },
    private val resolveCloudRouteInfo: (String?) -> RecordingCloudRouteResolution? = { null },
    private val readQuickCloudModelLabel: (List<ModelSelectionUiModel>) -> String? = { null },
) {
    val captureState: StateFlow<RecordingCaptureState> =
        captureResilience?.captureState ?: MutableStateFlow<RecordingCaptureState>(RecordingCaptureState.Idle).asStateFlow()
    val inputDevices: StateFlow<List<RecordingInputDevice>> =
        captureResilience?.inputDevices ?: MutableStateFlow<List<RecordingInputDevice>>(emptyList()).asStateFlow()
    val selectedInputDeviceId: StateFlow<String?> =
        captureResilience?.selectedInputDeviceId ?: MutableStateFlow<String?>(null).asStateFlow()

    fun selectInputDevice(deviceId: String?) {
        captureResilience?.selectInputDevice(deviceId)
    }

    val asrModel = asr.state
    val asrModelInstalledBytes = asr.spec.installedBytes
    val asrModelDownloadBytes = asr.spec.bytes
    val refineModel = refine.state
    val refineModelDownloadBytes = refine.spec.bytes
    private val refineUse = Mutex()
    private val rtfTracker = RefineRtfTracker()
    private val refinedKeys = mutableMapOf<String, MutableSet<Pair<Long, Long>>>()
    @Volatile private var refineJob: Job? = null
    private val _hotwords = MutableStateFlow<List<RecordingHotword>>(emptyList())
    val hotwords = _hotwords.asStateFlow()
    val speakerModel = speakerModels.state
    private val voicePeopleValue = MutableStateFlow<List<RecordingVoicePerson>>(emptyList())
    val voicePeople = voicePeopleValue.asStateFlow()
    private val speakerUse = Mutex()
    private var speakerJob: Job? = null
    private val speakerAnalysisFailures = mutableMapOf<String, Long>()

    private val recognizerUse = Mutex()
    @Volatile private var recognition: Job? = null
    private val lock = Mutex()
    private val archiveJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val publishing = Mutex()
    private val microphone = Mutex()
    private val command = AtomicReference(CaptureCommand.Continue)
    private val serviceCommands = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val liveDraftSignals = Channel<Unit>(Channel.CONFLATED)
    private val _state = MutableStateFlow(RecordingScreenState())
    val state = _state.asStateFlow()
    private val _livePartial = MutableStateFlow("")
    val livePartial: StateFlow<String> = _livePartial.asStateFlow()
    private val _liveDurationMs = MutableStateFlow(0L)
    val liveDurationMs: StateFlow<Long> = _liveDurationMs.asStateFlow()
    private val _historySessions = MutableStateFlow<List<RecordingSession>>(emptyList())
    val historySessions: StateFlow<List<RecordingSession>> = _historySessions.asStateFlow()
    private val _waveform = MutableStateFlow(RecordingWaveformSamples())
    val waveform = _waveform.asStateFlow()
    private var capture: Job? = null
    private var organize: Job? = null
    private var organizeUpdatedClearJob: Job? = null
    private var quiet = false
    private var cloudJobRunning = false
    private var organizingCloud = false
    private var completingFirstLocalDraft = false
    private var firstLocalDraftAttempted = false
    private val nextAttempt = mutableMapOf<String, Long>()
    private val unfinishedRollbacks = linkedSetOf<String>()
    @Volatile private var cloudInitRefreshPending: Boolean = true
    @Volatile private var lastCloudOptionsRefreshedAtMs: Long = Long.MIN_VALUE
    @Volatile private var cloudRefreshJob: Job? = null

    init {
        io.launch {
            for (action in serviceCommands) action()
        }
        if (organizationEnabled) io.launch {
            for (signal in liveDraftSignals) {
                try {
                    lock.withLock {
                        if (_state.value.activeId != null) scheduleOrganization()
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    InfinityLogger.diagnostic("recording.scheduler_failed", mapOf("cause" to failure.javaClass.simpleName))
                }
            }
        }
        io.launch {
            val restored = try {
                val sessions = store.restore()
                val rollbacks = store.pendingDiscardIds()
                val hardware = runCatching { platform.assessHardware() }.getOrNull()
                val savedRefineMode = runCatching { store.refineMode }.getOrDefault(RecordingRefineMode.AUTO)
                val initialCloud = readCloudModelSnapshot(refreshOptions = true)
                lock.withLock {
                    val hotwordFailure = try {
                        _hotwords.value = hotwordStore.read()
                        null
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        RecordingMessage.HOTWORD_STORAGE.code
                    }
                    voicePeopleValue.value = runCatching { voiceStore.read() }.getOrDefault(emptyList())
                    unfinishedRollbacks.addAll(rollbacks)
                    lastCloudOptionsRefreshedAtMs = platform.elapsedRealtime()
                    cloudInitRefreshPending = false
                    _state.update {
                        it.copy(
                            sessions = sessions,
                            ready = true,
                            failure = hotwordFailure,
                            cloudKey = initialCloud.cloudKey,
                            cloudLabel = initialCloud.cloudLabel,
                            preferredCloudModelId = initialCloud.preferredCloudModelId,
                            cloudFollowingQuickModel = initialCloud.followingQuickModel,
                            cloudFellBackToQuickModel = initialCloud.fellBackToQuickModel,
                            cloudEffectiveModelName = initialCloud.effectiveModelName,
                            quickCloudModelLabel = initialCloud.quickCloudModelLabel,
                            availableCloudModels = initialCloud.availableCloudModels,
                            refineMode = savedRefineMode,
                            refineCapability = hardware?.capability ?: RecordingRefineCapability.STREAMING_ONLY,
                            archivePolicy = runCatching { store.archivePolicy }.getOrDefault(RecordingArchivePolicy.KEEP_PCM),
                            syncMode = runCatching { store.syncMode }.getOrDefault(RecordingSyncMode.TEXT_AND_M4A),
                        )
                    }
                    syncHistorySessions()
                }
                sessions
            } finally {
                cloudInitRefreshPending = false
            }
            restored.filter {
                it.needsDocumentPublication()
            }.forEach { publish(it.id) }
            speakerModel.collect { model ->
                if (model == RecordingAsrModelState.Installed) lock.withLock { scheduleSpeakerAnalysis() }
            }
        }
        io.launch {
            while (true) {
                try {
                    lock.withLock {
                        retryCaptureRollback()
                        if (organizationEnabled) {
                            scheduleSpeakerAnalysis()
                            scheduleOrganization()
                        }
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    InfinityLogger.diagnostic("recording.scheduler_failed", mapOf("cause" to failure.javaClass.simpleName))
                }
                delay(3_000)
            }
        }
    }

    // 与宠物吹气检测共用麦克风；录音优先，等待宠物释放后再打开 AudioRecord。
    suspend fun listenForPet(listen: suspend () -> Unit) = microphone.withLock {
        if (_state.value.activeId == null) listen()
    }

    fun capture(id: String?, onIdle: () -> Unit) {
        serviceCommands.trySend {
            state.first { it.ready }
            // 等待上一版资料文档完成发布，再为续录保存检查点。
            if (id == null) startCapture(id, onIdle)
            else publishing.withLock { startCapture(id, onIdle) }
        }
    }

    private suspend fun startCapture(id: String?, onIdle: () -> Unit) {
        val resumeSnapshot = lock.withLock {
            if (capture?.isActive == true) return
            val previous = _state.value.activeId?.let(::session)
            if (previous != null && (previous.id != id || previous.phase != RecordingPhase.Paused)) return
            val resume = id?.let(::session)
            if (id != null && resume?.canContinue != true) {
                if (_state.value.activeId == null) onIdle()
                return
            }
            if (id != null) cancelArchive(id)
            id?.let(::session)
        }
        // 续录前恢复被归档替换的 PCM。恢复回调需要控制器锁，故在锁外解码。
        val resumeLease = resumeSnapshot?.let {
            synchronized(store.audioLeases) {
                store.audioLeases.acquireReadLease(it.id, it.audio.audioRevision)
            }
        }
        resumeLease.use {
            try {
                if (resumeSnapshot != null && needsPcmRestoration(resumeSnapshot)) restorePcm(resumeSnapshot)
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                report(RecordingMessage.STORAGE_FAILED.code)
                if (_state.value.activeId == null) onIdle()
                return
            } catch (_: LinkageError) {
                report(RecordingMessage.STORAGE_FAILED.code)
                if (_state.value.activeId == null) onIdle()
                return
            }
            lock.withLock {
                if (id != null) cancelArchive(id)
                val resume = id?.let(::session)
                val fromPause = _state.value.activeId == id && id != null
                if (id != null && resume?.canContinue != true) {
                    if (_state.value.activeId == null) onIdle()
                    return@withLock
                }
                val item = (resume ?: store.newSession(
                    platform.defaultTitle(
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())),
                )).copy(phase = RecordingPhase.Recording, lastOrganizeFailure = null)
                try {
                    if (fromPause) save(item) else {
                        store.beginCapture(resume, item)
                        replace(item)
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    report(RecordingMessage.STORAGE_FAILED.code)
                    if (_state.value.activeId == null) onIdle()
                    return@withLock
                }
                recognition?.cancel()
                speakerJob?.cancel()
                if (_state.value.refiningId == item.id) refineJob?.cancel()
                quiet = false
                if (!fromPause) firstLocalDraftAttempted = resume != null
                command.set(CaptureCommand.Continue)
                (_state.value.organizeRun?.sessionId ?: _state.value.organizingId)?.let(::cancelOrganizationFor)
                nextAttempt.remove(item.id)
                if (!fromPause) _waveform.value = RecordingWaveformSamples()
                _livePartial.value = ""
                _liveDurationMs.value = item.durationMs
                _state.value = _state.value.copy(activeId = item.id, opening = true,
                    organizeCanceledIds = _state.value.organizeCanceledIds - item.id,
                    appending = if (fromPause) _state.value.appending else resume != null, lastDiscardedId = null, audioOnly = false, partial = "", durationMs = item.durationMs, failure = null)
                syncHistorySessions()
                capture = io.launch { record(item, onIdle) }
            }
        }
    }

    private suspend fun record(item: RecordingSession, onIdle: () -> Unit) {
        var outcome: RecordingPhase
        val waveform = RecordingWaveformSampler(_waveform.value) { _waveform.value = it }
        rtfTracker.reset()
        _state.value = _state.value.copy(refineRuntimeDegraded = false)
        val initialHotwords = lock.withLock { effective(item) }
        val realtimeQueue = Channel<Pair<Int, RecordingSegment>>(Channel.UNLIMITED)
        val realtimeRefine = if (effectiveRefineStrategy() == RecordingRefineStrategy.REALTIME_AND_DEFERRED &&
            refine.installedDirectory() != null
        ) {
            io.launch { runRealtimeRefineWorker(item.id, initialHotwords, realtimeQueue) }
        } else {
            realtimeQueue.close()
            null
        }
        try {
            val result = microphone.withLock {
                recordAudio(store, item, command::get, { decode ->
                    recognizerUse.withLock {
                        val request = lock.withLock {
                            decoderRequest(item).also { _state.value = _state.value.copy(audioOnly = it.directory == null) }
                        }
                        decoderFactory.create(request).use { decode(it) }
                    }
                }, {
                    lock.withLock { _state.value = _state.value.copy(opening = false) }
                }, waveform) { frame ->
                    var queuedSegment: Pair<Int, RecordingSegment>? = null
                    lock.withLock {
                        val current = requireNotNull(session(item.id))
                        if (frame.checkpoint) {
                            val segment = frame.segment
                            val segments = if (segment != null) {
                                queuedSegment = current.segments.size to segment
                                current.segments + segment
                            } else current.segments
                            save(current.copy(
                                audioBytes = frame.bytes, segments = segments, checkpointText = frame.provisional,
                                audio = capturedAudioMetadata(current, frame.bytes, item.audio.audioRevision),
                            ))
                        }
                        val quietChanged = quiet != frame.quiet
                        // 说话一旦恢复，立即中止正在进行的本地 LLM 整理任务，将全部算力归还给实时语音识别。
                        if (quiet && !frame.quiet && !organizingCloud) cancelOrganizationFor(item.id)
                        quiet = frame.quiet
                        val nextDurationMs = frame.bytes / 32 / 1000 * 1000
                        _livePartial.value = frame.partial
                        _liveDurationMs.value = nextDurationMs
                        // 高频实时听写文本与秒级时长仅推入独立窄流；仅在检查点落盘或跨过续录提醒里程碑时同步至总状态。
                        val crossedReminder = recordingContinueReminderMinutes(nextDurationMs) !=
                            recordingContinueReminderMinutes(_state.value.durationMs)
                        if (frame.checkpoint || crossedReminder) {
                            _state.update {
                                it.copy(partial = frame.partial, durationMs = nextDurationMs)
                            }
                        }
                        if (organizationEnabled && current.liveOrganization && (frame.segment != null || quietChanged)) {
                            liveDraftSignals.trySend(Unit)
                        }
                    }
                    queuedSegment?.let { realtimeQueue.trySend(it) }
                }
            }
            outcome = if (result == CaptureCommand.Pause) RecordingPhase.Paused else RecordingPhase.Finished
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            outcome = RecordingPhase.Interrupted
        } catch (_: LinkageError) {
            outcome = RecordingPhase.Interrupted
        } finally {
            realtimeQueue.close()
            if (realtimeRefine != null) {
                withTimeoutOrNull(2_000) { realtimeRefine.join() }
                realtimeRefine.cancel()
            }
        }
        lock.withLock {
            if (command.get() == CaptureCommand.Discard) {
                completeCaptureDiscard(item.id, onIdle)
                return@withLock
            }
            if (command.get() == CaptureCommand.Finish && outcome == RecordingPhase.Paused) outcome = RecordingPhase.Finished
            val current = requireNotNull(session(item.id))
            val recovered = if (outcome == RecordingPhase.Interrupted) {
                runCatching { store.recover(current) }.getOrDefault(current.copy(phase = outcome))
            } else current.copy(phase = outcome)
            val final = recovered.copy(audio = capturedAudioMetadata(current, recovered.audioBytes, item.audio.audioRevision))
            val saved = try {
                save(final)
                true
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                replace(final)
                report(RecordingMessage.STORAGE_FAILED.code)
                false
            }
            if (outcome == RecordingPhase.Interrupted) report(RecordingMessage.CAPTURE_FAILED.code)
            if (outcome == RecordingPhase.Finished) captureResilience?.onCaptureEnded()
            capture = null
            quiet = true
            _livePartial.value = ""
            _liveDurationMs.value = final.durationMs
            _state.value = _state.value.copy(
                activeId = item.id.takeIf { outcome == RecordingPhase.Paused }, opening = false, partial = "", durationMs = final.durationMs,
            )
            syncHistorySessions()
            if (outcome != RecordingPhase.Paused) {
                cancelOrganizationFor(item.id)
                store.clearCapture(item.id)
                if (saved) notifySavedSession(final)
            }
            val needsDeferredRefine = hasPendingRefinement(final) && outcome in setOf(RecordingPhase.Finished, RecordingPhase.Paused)
            if (needsDeferredRefine) {
                scheduleDeferredRefine(item.id)
            } else if (outcome == RecordingPhase.Finished) {
                nextAttempt.remove(item.id)
                publish(item.id)
                startSpeakerAnalysis(item.id)
                if (saved) scheduleArchive(item.id)
                if (organizationEnabled) scheduleOrganization()
            }
            if (outcome != RecordingPhase.Paused) onIdle()
        }
    }

    fun pause() { command.compareAndSet(CaptureCommand.Continue, CaptureCommand.Pause) }

    fun finish(onIdle: () -> Unit) {
        serviceCommands.trySend {
            lock.withLock {
                if (command.get() == CaptureCommand.Discard) return@withLock
                command.set(CaptureCommand.Finish)
                val current = _state.value.activeId?.let(::session)
                if (current != null) cancelOrganizationFor(current.id)
                if (capture?.isActive == true) return@withLock
                if (current != null) {
                    val finished = current.copy(phase = RecordingPhase.Finished)
                    try {
                        save(finished)
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        report(RecordingMessage.STORAGE_FAILED.code)
                        return@withLock
                    }
                    store.clearCapture(current.id)
                    nextAttempt.remove(current.id)
                    _state.value = _state.value.copy(activeId = null)
                    syncHistorySessions()
                    notifySavedSession(finished)
                    captureResilience?.onCaptureEnded()
                    if (_state.value.refiningId != current.id) {
                        if (hasPendingRefinement(finished)) {
                            scheduleDeferredRefine(current.id)
                        } else {
                            publish(current.id)
                            startSpeakerAnalysis(current.id)
                            scheduleArchive(current.id)
                            if (organizationEnabled) scheduleOrganization()
                        }
                    }
                }
                onIdle()
            }
        }
    }

    fun discardCapture(onIdle: () -> Unit) {
        serviceCommands.trySend {
            lock.withLock {
                val id = _state.value.activeId
                if (id == null) { onIdle(); return@withLock }
                if (command.get() == CaptureCommand.Discard) return@withLock
                if (_state.value.refiningId == id) refineJob?.cancel()
                try {
                    store.markDiscard(id)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    report(RecordingMessage.STORAGE_FAILED.code)
                    return@withLock
                }
                cancelOrganizationFor(id)
                command.set(CaptureCommand.Discard)
                if (capture?.isActive != true) completeCaptureDiscard(id, onIdle)
            }
        }
    }

    // 调用方持有 lock，此时采集线程已关闭 WAV 文件。
    private suspend fun completeCaptureDiscard(id: String, onIdle: () -> Unit) {
        val original = runCatching { store.originalCapture(id) }.getOrNull()
        val restored = try {
            store.rollbackCapture(id)
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            report(RecordingMessage.STORAGE_FAILED.code)
            unfinishedRollbacks.add(id)
            original?.copy(captureRollbackPending = true)
        }
        if (restored != null) replace(restored)
        val current = _state.value
        _livePartial.value = ""
        _liveDurationMs.value = restored?.durationMs ?: 0L
        _state.value = current.copy(
            sessions = if (restored == null) current.sessions.filterNot { it.id == id } else current.sessions,
            activeId = null, lastDiscardedId = id.takeUnless { it in unfinishedRollbacks }, opening = false, appending = false,
            partial = "", durationMs = restored?.durationMs ?: 0,
        )
        syncHistorySessions()
        capture = null
        quiet = true
        command.set(CaptureCommand.Finish)
        captureResilience?.onCaptureEnded()
        if (restored != null) notifySavedSession(restored)
        if (restored?.needsDocumentPublication() == true) publish(id)
        onIdle()
    }

    private suspend fun retryCaptureRollback() {
        val iterator = unfinishedRollbacks.iterator()
        while (iterator.hasNext()) {
            val id = iterator.next()
            val original = try {
                store.rollbackCapture(id)
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                continue
            }
            iterator.remove()
            if (original != null) {
                replace(original)
                notifySavedSession(original)
                if (original.needsDocumentPublication()) publish(id)
            }
            else _state.value = _state.value.copy(sessions = _state.value.sessions.filterNot { it.id == id })
            _state.value = _state.value.copy(lastDiscardedId = id)
            syncHistorySessions()
        }
    }

    fun downloadSpeakerModel() = speakerModels.start()
    fun cancelSpeakerModel() = speakerModels.cancel()

    fun distinguishSpeakers(id: String?, enabled: Boolean) {
        if (enabled && speakerModels.state.value == RecordingAsrModelState.Missing) speakerModels.start()
        if (id == null) store.distinguishSpeakers = enabled
        else io.launch {
            lock.withLock {
                val item = session(id) ?: return@withLock
                cancelOrganizationFor(id)
                if (!enabled && _state.value.speakerAnalysisId == id) speakerJob?.cancel()
                val updated = item.copy(distinguishSpeakers = enabled)
                save(if (enabled && item.speakerAnalyzedBytes != item.audioBytes) updated else updated.forSpeakerOrganization())
                if (enabled) startSpeakerAnalysis(id)
                else publish(id)
                if (organizationEnabled) scheduleOrganization()
            }
        }
    }

    fun analyzeSpeakers(id: String) = io.launch { lock.withLock { startSpeakerAnalysis(id, force = true) } }

    private fun scheduleSpeakerAnalysis() {
        if (speakerModels.state.value != RecordingAsrModelState.Installed || _state.value.activeId != null ||
            speakerJob?.isCompleted == false || _state.value.recognizingId != null) return
        _state.value.sessions.firstOrNull {
            it.distinguishSpeakers && it.audioBytes > 0 && it.speakerAnalyzedBytes != it.audioBytes &&
                speakerAnalysisFailures[it.id] != it.audioBytes &&
                it.phase in setOf(RecordingPhase.Finished, RecordingPhase.Interrupted)
        }?.let { startSpeakerAnalysis(it.id) }
    }

    private fun RecordingSession.forSpeakerOrganization(): RecordingSession =
        if (manualEdit) this else copy(summaryPending = true, draftBatches = emptyList(), summaryProgress = null, lastOrganizeFailure = null)

    @OptIn(DelicateCoroutinesApi::class)
    private fun startSpeakerAnalysis(id: String, force: Boolean = false) {
        val item = session(id) ?: return
        val files = speakerModels.installed() ?: return
        if (item.captureRollbackPending || !item.distinguishSpeakers || item.audioBytes == 0L || _state.value.activeId != null ||
            _state.value.recognizingId != null || speakerJob?.isCompleted == false ||
            (!force && item.speakerAnalyzedBytes == item.audioBytes) ||
            item.phase !in setOf(RecordingPhase.Finished, RecordingPhase.Interrupted)) return
        cancelOrganizationFor(id)
        speakerAnalysisFailures.remove(id)
        _state.value = _state.value.copy(speakerAnalysisId = id, speakerProgress = 0f)
        speakerJob = io.launch(start = CoroutineStart.ATOMIC) {
            var analyzedBytes = item.audioBytes
            try {
                val snapshot = lock.withLock {
                    currentCoroutineContext().ensureActive()
                    cancelArchive(id)
                    session(id) ?: return@launch
                }
                val activeItem = ensurePcmForProcessing(snapshot)
                analyzedBytes = activeItem.audioBytes
                val request = lock.withLock { decoderRequest(activeItem) }
                val people = voicePeopleValue.value
                val (result, refined) = store.audioLeases.acquireReadLease(id, activeItem.audio.audioRevision).use {
                    platform.wakeLock.hold {
                        analyzeSpeakerRecording(activeItem, files, activeItem.segments, request, people) { fraction ->
                            lock.withLock { _state.value = _state.value.copy(speakerProgress = fraction) }
                        }
                    }
                }
                lock.withLock {
                    currentCoroutineContext().ensureActive()
                    val current = session(id) ?: return@withLock
                    if (current.audioBytes != activeItem.audioBytes || current.audio.audioRevision != activeItem.audio.audioRevision ||
                        current.segments != activeItem.segments || current.speakers != activeItem.speakers || !current.distinguishSpeakers ||
                        effective(current) != request.hotwords || voicePeopleValue.value != people) return@withLock
                    val analyzed = current.copy(segments = refined).applySpeakerAnalysis(result)
                    save(analyzed.forSpeakerOrganization())
                    publish(id)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                lock.withLock { speakerAnalysisFailures[id] = analyzedBytes }
                report(RecordingMessage.SPEAKER_ANALYSIS_FAILED.code)
            } catch (_: LinkageError) {
                lock.withLock { speakerAnalysisFailures[id] = analyzedBytes }
                report(RecordingMessage.SPEAKER_ANALYSIS_FAILED.code)
            } finally {
                withContext(NonCancellable) {
                    lock.withLock {
                        _state.value = _state.value.copy(speakerAnalysisId = null, speakerProgress = 0f)
                        scheduleArchive(id)
                        if (organizationEnabled) scheduleOrganization()
                    }
                }
            }
        }
    }

    private suspend fun analyzeSpeakerRecording(
        item: RecordingSession,
        files: RecordingSpeakerModels,
        segments: List<RecordingSegment>,
        request: RecordingDecoderRequest,
        people: List<RecordingVoicePerson>,
        progress: suspend (Float) -> Unit,
    ): Pair<RecordingSpeakerResult, List<RecordingSegment>> {
        val audio = store.audio(item.id)
        val result = speakerUse.withLock {
            speakerEngine.analyze(files, audio, item.durationMs, people) { progress(it * .8f) }
        }
        val preserved = if (item.speakerAssignmentsEdited) segments else segments.map { it.copy(speakerId = null) }
        val needsRefinement = request.directory != null && result.speakers.size > 1 && preserved.isNotEmpty()
        val refined = if (!needsRefinement) preserved else recognizerUse.withLock {
            decoderFactory.create(request).use { refineRecordingSpeakerSegments(audio, preserved, result.turns, it) }
        }
        progress(1f)
        return result to refined
    }

    fun updateSpeaker(id: String, speakerId: Int, name: String, personId: String? = null) {
        editSpeaker(id) { item ->
            val trimmed = name.trim()
            require(trimmed.length <= 50)
            item.copy(speakers = item.speakers.map {
                if (it.id == speakerId) it.copy(name = trimmed, personId = personId, confidence = null) else it
            })
        }
    }

    fun moveSpeaker(id: String, from: Int, to: Int?, segmentStartMs: Long? = null) {
        moveSpeakerAssignments(id, from, to, segmentStartMs?.let(::setOf))
    }

    fun moveSpeakerSegments(id: String, from: Int, to: Int?, segmentStartMsSet: Set<Long>) {
        moveSpeakerAssignments(id, from, to, segmentStartMsSet.toSet())
    }

    private fun moveSpeakerAssignments(id: String, from: Int, to: Int?, segmentStartMsSet: Set<Long>?) {
        editSpeaker(id) { item ->
            if (to != null) item.withSpeakerChange(from, to, segmentStartMsSet)
            else {
                val next = (item.speakers.maxOfOrNull { it.id } ?: -1) + 1
                item.copy(speakers = item.speakers + RecordingSpeaker(next)).withSpeakerChange(from, next, segmentStartMsSet)
            }
        }
    }

    private fun editSpeaker(id: String, transform: (RecordingSession) -> RecordingSession) = io.launch {
        lock.withLock {
            val item = session(id) ?: return@withLock
            try {
                cancelOrganizationFor(id)
                save(transform(item).copy(speakerAssignmentsEdited = true).forSpeakerOrganization())
                publish(id)
                if (organizationEnabled) scheduleOrganization()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                report(RecordingMessage.STORAGE_FAILED.code)
            }
        }
    }

    suspend fun saveVoicePerson(person: RecordingVoicePerson) = lock.withLock {
        val people = voicePeopleValue.value
        val old = people.firstOrNull { it.id == person.id }
        writeVoicePeople(if (old == null) people + person else people.map { if (it.id == person.id) person else it })
        if (old != null && old.name != person.name) syncVoiceName(person.id, person.name)
    }

    suspend fun renameVoicePerson(id: String, name: String) = lock.withLock {
        val people = voicePeopleValue.value
        val person = people.firstOrNull { it.id == id } ?: return@withLock
        if (person.name == name) return@withLock
        writeVoicePeople(people.map { if (it.id == id) it.copy(name = name) else it })
        syncVoiceName(id, name)
    }

    suspend fun removeVoiceSample(id: String, sampleId: String) = lock.withLock {
        val people = voicePeopleValue.value
        val person = people.firstOrNull { it.id == id } ?: return@withLock
        require(person.samples.size > 1)
        writeVoicePeople(people.map {
            if (it.id == id) it.copy(samples = it.samples.filterNot { sample -> sample.id == sampleId }) else it
        })
    }

    suspend fun deleteVoicePerson(id: String) = lock.withLock {
        writeVoicePeople(voicePeopleValue.value.filterNot { it.id == id })
        syncVoiceName(id, null)
    }

    private suspend fun writeVoicePeople(people: List<RecordingVoicePerson>) = withContext(Dispatchers.IO + NonCancellable) {
        voiceStore.write(people)
        voicePeopleValue.value = people
    }

    private suspend fun syncVoiceName(personId: String, name: String?) {
        for (item in _state.value.sessions.filter { item -> item.speakers.any { it.personId == personId } }) {
            cancelOrganizationFor(item.id)
            save(item.copy(speakers = item.speakers.map {
                if (it.personId != personId) it else it.copy(name = name.orEmpty(), personId = personId.takeIf { name != null }, confidence = null)
            }).forSpeakerOrganization())
            publish(item.id)
        }
        if (organizationEnabled) scheduleOrganization()
    }

    suspend fun speakerSample(id: String, speakerId: Int): RecordingVoiceSample = withContext(Dispatchers.IO) {
        val item = lock.withLock { session(id) } ?: error("录音不存在")
        val segment = item.segments.filter { it.speakerId == speakerId }.maxByOrNull { it.endMs - it.startMs }
            ?: error("说话人没有可用音频")
        val files = speakerModels.installed() ?: error("声纹模型未安装")
        // 先取得读租约，再确认 PCM 可读，避免归档在检查与打开之间删除 WAV。
        val lease = synchronized(store.audioLeases) {
            store.audioLeases.acquireReadLease(id, item.audio.audioRevision)
        }
        lease.use {
            val activeItem = ensurePcmForProcessing(item)
            speakerUse.withLock { speakerEngine.sample(files, store.audio(id), segment, activeItem.title) }
        }
    }

    suspend fun enrollVoice(input: FloatArray): RecordingVoiceSample = withContext(Dispatchers.IO) {
        val files = speakerModels.installed() ?: error("声纹模型未安装")
        speakerUse.withLock { speakerEngine.sample(files, input, platform.enrollmentTitle()) }
    }

    suspend fun <T> useVoiceMicrophone(action: suspend () -> T): T = microphone.withLock {
        check(_state.value.activeId == null)
        action()
    }

    fun setMode(id: String?, mode: RecordingMode) {
        if (id == null) store.mode = mode
        else edit(id) { it?.copy(mode = mode, cloudConsent = if (mode == RecordingMode.Auto) it.cloudConsent else null) }
    }

    fun configure(id: String?, mode: RecordingMode, language: RecordingLanguage, live: Boolean, speakers: Boolean) {
        if (id == null) {
            store.mode = mode
            store.outputLanguage = language
            store.liveOrganization = live
            store.distinguishSpeakers = speakers
            if (speakers) downloadSpeakerModel()
            return
        }
        io.launch {
            lock.withLock {
                val item = session(id)?.takeUnless { it.captureRollbackPending } ?: return@withLock
                cancelOrganizationFor(id)
                val changedSpeakers = item.distinguishSpeakers != speakers
                if (changedSpeakers && !speakers && _state.value.speakerAnalysisId == id) speakerJob?.cancel()
                try {
                    val changed = item.copy(mode = mode, outputLanguage = language, liveOrganization = live,
                        distinguishSpeakers = speakers, cloudConsent = item.cloudConsent.takeIf { mode == item.mode },
                        lastOrganizeFailure = null)
                    save(if (changedSpeakers) changed.forSpeakerOrganization() else changed)
                    nextAttempt.remove(id)
                    _state.value = _state.value.copy(organizeCanceledIds = _state.value.organizeCanceledIds - id)
                    if (changedSpeakers && speakers) {
                        if (speakerModels.state.value == RecordingAsrModelState.Missing) speakerModels.start()
                        startSpeakerAnalysis(id)
                    }
                    if (organizationEnabled) scheduleOrganization()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    report(RecordingMessage.STORAGE_FAILED.code)
                }
            }
        }
    }

    fun selectLanguage(id: String, language: RecordingLanguage) = edit(id) { it?.copy(outputLanguage = language) }

    fun allowCloud(id: String, key: String?) = edit(id) { it?.copy(cloudConsent = key) }

    fun updateDraft(id: String, title: String, hotwords: List<String>, useHotwordLibrary: Boolean, editedText: String?) {
        val words = try { RecordingHotwordPolicy.sessionWords(hotwords) } catch (_: IllegalArgumentException) {
            report(RecordingMessage.HOTWORD_INVALID.code)
            return
        }
        edit(id) {
            it?.copy(title = title.trim().take(100).ifBlank { it.title }, hotwords = words, useHotwordLibrary = useHotwordLibrary,
                organizedThrough = if (editedText != null) it.segments.size else it.organizedThrough,
                organized = editedText ?: it.organized, manualEdit = it.manualEdit || editedText != null,
                reprocessThrough = it.reprocessThrough.takeIf { editedText == null },
                reprocessText = it.reprocessText.takeIf { editedText == null }.orEmpty(),
                summaryPending = it.summaryPending && editedText == null)
        }
    }

    fun downloadAsrModel() = asr.start()
    fun cancelAsrModelDownload() = asr.cancel()
    fun downloadRefineModel() = refine.start()
    fun cancelRefineModelDownload() = refine.cancel()
    fun setRefineMode(mode: RecordingRefineMode) {
        store.refineMode = mode
        _state.value = _state.value.copy(
            refineMode = mode,
            refineRuntimeDegraded = if (mode != RecordingRefineMode.AUTO) false else _state.value.refineRuntimeDegraded,
        )
    }

    fun setArchivePolicy(policy: RecordingArchivePolicy) {
        store.archivePolicy = policy
        _state.value = _state.value.copy(archivePolicy = policy)
    }

    fun setSyncMode(mode: RecordingSyncMode) {
        store.syncMode = mode
        _state.update { it.copy(syncMode = mode) }
    }

    /** 刷新本机全部可用于录音整理的本地对话/推理模型列表与当前首选绑定。 */
    fun refreshLocalModelOptions() {
        io.launch {
            val options = runCatching { listLocalModelOptions() }.getOrDefault(emptyList())
            val preferred = runCatching { readPreferredLocalModel() }.getOrNull()
            val local = runCatching { model.local() }.getOrNull()
            _state.update {
                it.copy(
                    localModelOptions = options,
                    preferredLocalModelFileName = preferred,
                    localLabel = local?.modelName ?: it.localLabel,
                )
            }
        }
    }

    /** 设定端侧录音整理首选模型（传 null 表示自动跟随当前本地对话模型）。 */
    fun setPreferredLocalModel(fileName: String?) {
        runCatching { writePreferredLocalModel(fileName) }
        val local = runCatching { model.local() }.getOrNull()
        _state.update {
            it.copy(
                preferredLocalModelFileName = fileName,
                localLabel = local?.modelName,
            )
        }
        refreshLocalModelOptions()
    }

    private data class CloudModelSnapshot(
        val preferredCloudModelId: String?,
        val cloudKey: String?,
        val cloudLabel: String?,
        val followingQuickModel: Boolean,
        val fellBackToQuickModel: Boolean,
        val effectiveModelName: String?,
        val quickCloudModelLabel: String?,
        val availableCloudModels: List<ModelSelectionUiModel>,
    )

    private fun readCloudModelSnapshot(refreshOptions: Boolean): CloudModelSnapshot {
        val preferred = runCatching { store.cloudModelId }.getOrNull()
        val options = if (refreshOptions) {
            runCatching { listCloudModelOptions() }.getOrDefault(emptyList())
        } else {
            _state.value.availableCloudModels
        }
        val resolution = runCatching { resolveCloudRouteInfo(preferred) }.getOrNull()
        val cloud = runCatching { model.cloud() }.getOrNull()
        val quickLabel = runCatching { readQuickCloudModelLabel(options) }.getOrNull()
        val followingQuick = resolution?.followingQuickModel ?: (preferred == null)
        val fellBack = resolution?.fellBackToQuickModel ?: false
        val effectiveName = resolveRecordingEffectiveCloudModelName(
            resolved = resolution?.resolved,
            availableCloudModels = options,
            fallbackLabel = cloud?.label,
        )
        return CloudModelSnapshot(
            preferredCloudModelId = preferred,
            cloudKey = cloud?.key,
            cloudLabel = cloud?.label,
            followingQuickModel = followingQuick,
            fellBackToQuickModel = fellBack,
            effectiveModelName = effectiveName,
            quickCloudModelLabel = quickLabel,
            availableCloudModels = options,
        )
    }

    /** 刷新录音独立云端整理模型状态、可用云端模型列表与全局快速模型信息。 */
    fun refreshCloudModelState(force: Boolean = false) {
        if (!force) {
            // 初始化首轮已正在拉取，或短窗口内刚刚刷新过，跳过设置页 LaunchedEffect 的重复读取。
            if (cloudInitRefreshPending || cloudRefreshJob?.isActive == true) return
            val last = lastCloudOptionsRefreshedAtMs
            val now = platform.elapsedRealtime()
            if (last != Long.MIN_VALUE && (now - last) in 0L until CLOUD_MODEL_REFRESH_COALESCE_MS) return
        }
        cloudRefreshJob = io.launch {
            val snapshot = readCloudModelSnapshot(refreshOptions = true)
            _state.update {
                it.copy(
                    cloudKey = snapshot.cloudKey,
                    cloudLabel = snapshot.cloudLabel,
                    preferredCloudModelId = snapshot.preferredCloudModelId,
                    cloudFollowingQuickModel = snapshot.followingQuickModel,
                    cloudFellBackToQuickModel = snapshot.fellBackToQuickModel,
                    cloudEffectiveModelName = snapshot.effectiveModelName,
                    quickCloudModelLabel = snapshot.quickCloudModelLabel,
                    availableCloudModels = snapshot.availableCloudModels,
                )
            }
            lastCloudOptionsRefreshedAtMs = platform.elapsedRealtime()
        }
    }

    /** 设定录音独立云端整理模型（传 null 或空串表示跟随全局快速模型）。 */
    fun setPreferredCloudModel(modelId: String?) {
        val normalized = modelId?.trim()?.takeIf(String::isNotBlank)
        store.cloudModelId = normalized
        val snapshot = readCloudModelSnapshot(refreshOptions = false)
        _state.update {
            it.copy(
                cloudKey = snapshot.cloudKey,
                cloudLabel = snapshot.cloudLabel,
                preferredCloudModelId = snapshot.preferredCloudModelId,
                cloudFollowingQuickModel = snapshot.followingQuickModel,
                cloudFellBackToQuickModel = snapshot.fellBackToQuickModel,
                cloudEffectiveModelName = snapshot.effectiveModelName,
                quickCloudModelLabel = snapshot.quickCloudModelLabel,
            )
        }
        refreshCloudModelState(force = true)
        io.launch {
            lock.withLock {
                if (organizationEnabled) scheduleOrganization()
            }
        }
    }

    /** 同步后刷新磁盘快照，保留当前采集及待回滚会话的内存状态。 */
    suspend fun reloadFromDisk() {
        state.first { it.ready }
        lock.withLock {
            val diskSessions = withContext(Dispatchers.IO) { store.listSessions() }
            _state.update { current ->
                val preserved = current.sessions.filter {
                    it.id == current.activeId || it.captureRollbackPending
                }
                val preservedIds = preserved.mapTo(mutableSetOf()) { it.id }
                val refreshed = (diskSessions.filterNot { it.id in preservedIds } + preserved)
                    .sortedByDescending { it.createdAt }
                val refreshedIds = refreshed.mapTo(mutableSetOf()) { it.id }
                current.copy(
                    sessions = refreshed,
                    audioSyncStates = current.audioSyncStates.filterKeys { it in refreshedIds },
                )
            }
            syncHistorySessions()
        }
    }

    fun updateAudioSyncStates(states: Map<String, RecordingAudioSyncState>) {
        _state.update { it.copy(audioSyncStates = states.toMap()) }
    }

    // 调用方持有 lock；归档任务等待合并时可响应取消，避免持锁等待形成死锁。
    private suspend fun cancelArchive(id: String, refreshAudio: Boolean = true) {
        val job = archiveJobs.remove(id) ?: return
        job.cancelAndJoin()
        if (refreshAudio) {
            // 归档可能在等待内存合并时被取消，先接纳已经提交的音频表示。
            try {
                store.readSession(id)?.let { mergeAudioRepresentation(it) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                InfinityLogger.diagnostic("recording.archive_failed", mapOf("cause" to failure.javaClass.simpleName))
            } catch (failure: LinkageError) {
                InfinityLogger.diagnostic("recording.archive_failed", mapOf("cause" to failure.javaClass.simpleName))
            }
        }
    }

    // 调用方持有 lock，转写和精修结束后才允许释放源 PCM。
    private fun scheduleArchive(id: String) {
        val coordinator = archiveCoordinator ?: return
        val snapshot = session(id) ?: return
        val current = _state.value
        if (snapshot.phase != RecordingPhase.Finished ||
            snapshot.captureRollbackPending || snapshot.audioBytes <= 0 ||
            current.activeId == id || current.refiningId == id || current.recognizingId == id ||
            current.speakerAnalysisId == id || archiveJobs[id]?.isCompleted == false) return
        val job = io.launch(start = CoroutineStart.LAZY) {
            try {
                val policy = store.archivePolicy
                if (policy == RecordingArchivePolicy.DISABLED) return@launch
                val archived = coordinator.archiveSession(snapshot, policy)
                lock.withLock {
                    if (_state.value.activeId != id && archived.audio.audioRevision == snapshot.audio.audioRevision) {
                        mergeAudioRepresentation(archived)
                    }
                }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                InfinityLogger.diagnostic("recording.archive_failed", mapOf("cause" to failure.javaClass.simpleName))
            } catch (failure: LinkageError) {
                InfinityLogger.diagnostic("recording.archive_failed", mapOf("cause" to failure.javaClass.simpleName))
            }
        }
        archiveJobs[id] = job
        job.invokeOnCompletion { archiveJobs.remove(id, job) }
        job.start()
    }

    private fun needsPcmRestoration(item: RecordingSession): Boolean {
        if (archiveCoordinator == null || item.audioBytes <= 0L) return false
        return item.audio.availability == RecordingAudioAvailability.ARCHIVE_ONLY ||
            store.archiveJournal(item.id).exists() ||
            runCatching { readValidatedWavPcmFrameCount(store.audio(item.id)) * 2L }.getOrNull() != item.audioBytes
    }

    private suspend fun restorePcm(item: RecordingSession): RecordingSession {
        val restored = archiveCoordinator?.ensurePcmAvailable(item) ?: return item
        applyRestoredAudio(restored)
        return item.copy(audioBytes = restored.audioBytes, audio = restored.audio)
    }

    private suspend fun ensurePcmForProcessing(item: RecordingSession): RecordingSession {
        if (!needsPcmRestoration(item)) return item
        // 仅恢复阶段与删除、续录互斥，正常 WAV 识别无需等待文档发布。
        return publishing.withLock {
            val current = lock.withLock { session(item.id) }
            check(current != null && current.audio.audioRevision == item.audio.audioRevision &&
                current.phase != RecordingPhase.Recording && !current.captureRollbackPending)
            restorePcm(item)
        }
    }

    internal suspend fun applyRestoredAudio(restored: RecordingSession) = lock.withLock {
        mergeAudioRepresentation(restored)
    }

    private suspend fun mergeAudioRepresentation(restored: RecordingSession) {
        val current = session(restored.id) ?: return
        if (current.phase == RecordingPhase.Recording || current.captureRollbackPending ||
            current.audio.audioRevision != restored.audio.audioRevision ||
            current.audio.representationRevision > restored.audio.representationRevision) return
        val merged = current.copy(audioBytes = restored.audioBytes, audio = restored.audio)
        if (merged != current) {
            store.write(merged)
            replace(merged)
            notifySavedSession(merged)
        }
    }

    // 每次采集实际改变 PCM 后，旧归档即失效，回滚仍可使用续录检查点保存的原始元数据。
    private fun capturedAudioMetadata(current: RecordingSession, bytes: Long, initialRevision: Long) =
        if (bytes != current.audioBytes && current.audio.audioRevision == initialRevision) {
            current.audio.copy(
                audioRevision = current.audio.audioRevision + 1,
                representationRevision = current.audio.representationRevision + 1,
                availability = RecordingAudioAvailability.PCM_ONLY,
                archive = null,
            )
        } else current.audio

    suspend fun playbackEnvelope(session: RecordingSession, forDisplay: Boolean = false): List<Float> =
        store.playbackEnvelope(session, forDisplay)

    fun playbackEnvelope(id: String, audioBytes: Long): List<Float> = store.playbackEnvelope(id, audioBytes)

    private fun playableWav(session: RecordingSession): File? = store.audio(session.id).takeIf {
        it.isFile && it.length() > RecordingStore.WAV_HEADER_BYTES
    }

    private fun verifiedArchive(session: RecordingSession): File? {
        val archive = session.audio.archive ?: return null
        return store.archiveAudio(session.id).takeIf {
            archive.audioRevision == session.audio.audioRevision &&
                archive.format == RecordingAudioFormat.M4A_AAC_LC && archive.verificationVersion > 0 &&
                archive.encodedBytes > 0 && it.isFile && it.length() == archive.encodedBytes
        }
    }

    fun playableAudioFile(session: RecordingSession): File? = playableWav(session) ?: verifiedArchive(session)

    fun audioExportAvailability(session: RecordingSession): RecordingAudioExportAvailability {
        val wav = playableWav(session)
        val m4a = verifiedArchive(session)
        val canRestore = m4a != null && archiveCoordinator != null
        return RecordingAudioExportAvailability(wav, m4a, wav != null || canRestore, m4a != null)
    }

    fun unknownHotwordCharacters(text: String): List<Char>? = asr.unknownCharacters(text)

    private fun effectiveRefineStrategy(): RecordingRefineStrategy =
        RecordingHardwareAdvisor.resolveStrategy(
            mode = _state.value.refineMode,
            refineModelInstalled = refine.isInstalled(),
            capability = _state.value.refineCapability,
            runtimeDegraded = _state.value.refineRuntimeDegraded,
        )

    private fun hasPendingRefinement(item: RecordingSession): Boolean {
        if (effectiveRefineStrategy() == RecordingRefineStrategy.NONE || item.segments.isEmpty()) return false
        val refined = refinedKeys[item.id].orEmpty()
        return item.segments.any { (it.startMs to it.endMs) !in refined }
    }

    private suspend fun runRealtimeRefineWorker(
        sessionId: String,
        hotwords: List<RecordingHotword>,
        queue: Channel<Pair<Int, RecordingSegment>>,
    ) {
        val directory = refine.installedDirectory() ?: return
        val audio = store.audio(sessionId)
        try {
            refineUse.withLock {
                refinerFactory.create(directory, hotwords).use { refiner ->
                    for ((index, segment) in queue) {
                        currentCoroutineContext().ensureActive()
                        if (effectiveRefineStrategy() != RecordingRefineStrategy.REALTIME_AND_DEFERRED) break
                        val pcm = readRecordingWavSlice(audio, segment.startMs, segment.endMs) ?: continue
                        val startNs = System.nanoTime()
                        val refinedText = runCatching { refiner.refine(pcm) }.getOrNull()
                        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                        val degraded = rtfTracker.record(elapsedMs, segment.endMs - segment.startMs)
                        lock.withLock {
                            if (degraded && _state.value.refineMode == RecordingRefineMode.AUTO) {
                                _state.value = _state.value.copy(refineRuntimeDegraded = true)
                            }
                            if (!refinedText.isNullOrBlank()) {
                                applySingleSegmentRefinement(sessionId, index, segment, refinedText)
                            }
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // 实时精修失败不影响流式录音与原文本落盘。
        }
    }

    private suspend fun applySingleSegmentRefinement(
        sessionId: String,
        index: Int,
        expected: RecordingSegment,
        refinedText: String,
    ) {
        val current = session(sessionId) ?: return
        if (current.captureRollbackPending) return
        val existing = current.segments.getOrNull(index) ?: return
        if (existing.startMs != expected.startMs || existing.endMs != expected.endMs) return
        refinedKeys.getOrPut(sessionId) { mutableSetOf() }.add(expected.startMs to expected.endMs)
        if (existing.text == refinedText) return
        val updatedSegments = current.segments.toMutableList().apply {
            set(index, existing.copy(text = refinedText))
        }
        val rewind = current.draftBatches.takeWhile { it.through <= index }
        val updated = current.copy(
            segments = updatedSegments,
            draftBatches = rewind,
            organizedThrough = minOf(current.organizedThrough, index),
            reprocessThrough = current.reprocessThrough?.coerceAtMost(index),
        )
        runCatching { save(updated) }
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun scheduleDeferredRefine(id: String) {
        refineJob?.cancel()
        _state.value = _state.value.copy(refiningId = id)
        refineJob = io.launch(start = CoroutineStart.ATOMIC) {
            try {
                val directory = refine.installedDirectory()
                val item = lock.withLock { session(id) }
                if (directory != null && item != null && !item.captureRollbackPending) {
                    val snapshot = ensurePcmForProcessing(item)
                    val hotwords = effective(snapshot)
                    val audio = store.audio(id)
                    val alreadyRefined = lock.withLock { refinedKeys[id]?.toSet().orEmpty() }
                    val pendingIndexes = snapshot.segments.withIndex()
                        .filter { (_, seg) -> (seg.startMs to seg.endMs) !in alreadyRefined }
                        .map { it.index }
                    if (pendingIndexes.isNotEmpty()) {
                        val updates = mutableMapOf<Int, String>()
                        store.audioLeases.acquireReadLease(id, snapshot.audio.audioRevision).use {
                            refineUse.withLock {
                                refinerFactory.create(directory, hotwords).use { refiner ->
                                    for (index in pendingIndexes) {
                                        currentCoroutineContext().ensureActive()
                                        val seg = snapshot.segments[index]
                                        val pcm = readRecordingWavSlice(audio, seg.startMs, seg.endMs) ?: continue
                                        val text = runCatching { refiner.refine(pcm) }.getOrNull()
                                        if (!text.isNullOrBlank()) updates[index] = text
                                    }
                                }
                            }
                        }
                        lock.withLock {
                            currentCoroutineContext().ensureActive()
                            val current = session(id)
                            if (current != null && !current.captureRollbackPending &&
                                current.audio.audioRevision == snapshot.audio.audioRevision && current.segments.size == snapshot.segments.size) {
                                val merged = current.segments.toMutableList()
                                val set = refinedKeys.getOrPut(id) { mutableSetOf() }
                                var minChanged = Int.MAX_VALUE
                                for (index in pendingIndexes) {
                                    val orig = snapshot.segments[index]
                                    val cur = merged[index]
                                    if (cur.startMs == orig.startMs && cur.endMs == orig.endMs) {
                                        set.add(orig.startMs to orig.endMs)
                                        val nextText = updates[index]
                                        if (!nextText.isNullOrBlank() && cur.text != nextText) {
                                            merged[index] = cur.copy(text = nextText)
                                            minChanged = minOf(minChanged, index)
                                        }
                                    }
                                }
                                if (minChanged < Int.MAX_VALUE) {
                                    save(current.copy(
                                        segments = merged,
                                        draftBatches = current.draftBatches.takeWhile { it.through <= minChanged },
                                        organizedThrough = minOf(current.organizedThrough, minChanged),
                                        reprocessThrough = current.reprocessThrough?.coerceAtMost(minChanged),
                                    ))
                                }
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // 二遍精修兜底失败时保留流式逐字稿，正常推进后续发布与说话人分析。
            } finally {
                withContext(NonCancellable) {
                    lock.withLock {
                        if (_state.value.refiningId == id) {
                            _state.value = _state.value.copy(refiningId = null)
                        }
                        val latest = session(id)
                        if (latest != null && !latest.captureRollbackPending && latest.phase == RecordingPhase.Finished) {
                            nextAttempt.remove(id)
                            publish(id)
                            startSpeakerAnalysis(id)
                            scheduleArchive(id)
                        }
                        if (organizationEnabled) scheduleOrganization()
                    }
                }
            }
        }
    }

    private fun effective(item: RecordingSession) = effectiveRecordingHotwords(item, _hotwords.value)
    private fun decoderRequest(item: RecordingSession): RecordingDecoderRequest {
        val directory = asr.installedDirectory()
        val vocabulary = asr.tokenCharacters() ?: directory?.resolve("tokens.txt")?.useLines { recordingTokenCharacters(it) }.orEmpty()
        return RecordingDecoderRequest(directory, effective(item), vocabulary)
    }

    /** 在录音的本地写锁内应用已校验的同步资料与内存快照。 */
    internal suspend fun applySyncedLibrary(namespace: String, encoded: String?) = withContext(Dispatchers.IO) {
        lock.withLock {
            when (namespace) {
                "recording_hotwords" -> writeHotwords(encoded?.let(RecordingHotwordPolicy::decode).orEmpty())
                "recording_voiceprints" -> {
                    val people = encoded?.let(RecordingVoiceStore::decode).orEmpty()
                    voiceStore.write(people)
                    voicePeopleValue.value = people
                }
                else -> error("未知录音同步偏好库")
            }
        }
    }

    private suspend fun writeHotwords(entries: List<RecordingHotword>) {
        hotwordStore.write(entries)
        _hotwords.value = entries
    }

    val hasKnowledgeHotwordSource: Boolean get() = hotwordKnowledgeSource != null
    val canReadHotwordFiles: Boolean get() = hotwordDocumentReader != null

    fun hotwordAiTargetLabel(): String? = model.aiExtractionTargetLabel()

    suspend fun readHotwordFileText(file: File, maxChars: Int = 80_000): String =
        checkNotNull(hotwordDocumentReader) { "当前宿主未接入热词文件读取" }.readText(file, maxChars)

    fun extractHotwordsOffline(raw: String, sourceLabel: String? = null): RecordingHotwordExtractionResult =
        RecordingHotwordExtractor.extractOffline(raw, _hotwords.value, sourceLabel)

    suspend fun extractHotwordsWithAi(raw: String, sourceLabel: String? = null): RecordingHotwordExtractionResult =
        withContext(Dispatchers.IO) {
            state.first { it.ready }
            model.extractHotwords(raw, _hotwords.value, sourceLabel)
        }

    suspend fun listKnowledgeDocumentsForHotwords(): List<RecordingKnowledgeDocumentSummary> =
        hotwordKnowledgeSource?.listDocuments().orEmpty()

    suspend fun countKnowledgeGraphEntitiesForHotwords(): Int =
        hotwordKnowledgeSource?.loadGraphEntities().orEmpty().size

    suspend fun loadKnowledgeGraphHotwords(
        documentIds: List<String>? = null,
        sourceLabel: String? = null,
    ): RecordingHotwordExtractionResult {
        state.first { it.ready }
        val candidates = hotwordKnowledgeSource?.loadGraphEntities(documentIds).orEmpty()
        return RecordingHotwordExtractionResult(
            candidates = markExistingGraphHotwords(candidates, _hotwords.value),
            detectedStructuredList = false,
            sourceLabel = sourceLabel,
        )
    }

    suspend fun extractKnowledgeDocumentsHotwords(
        documentIds: List<String>,
        sourceLabel: String? = null,
    ): Pair<String, RecordingHotwordExtractionResult> = withContext(Dispatchers.IO) {
        require(documentIds.isNotEmpty()) { "请先选择资料文档" }
        state.first { it.ready }
        val source = checkNotNull(hotwordKnowledgeSource) { "当前宿主未接入热词资料库" }
        val graph = source.loadGraphEntities(documentIds)
        val rawText = try {
            source.readDocumentsText(documentIds)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (graph.isEmpty()) throw failure
            ""
        }
        val existing = _hotwords.value
        val offline = if (rawText.isNotBlank()) {
            RecordingHotwordExtractor.extractOffline(rawText, existing, sourceLabel)
        } else {
            RecordingHotwordExtractionResult(emptyList(), detectedStructuredList = false, sourceLabel = sourceLabel)
        }
        val graphCandidates = markExistingGraphHotwords(graph, existing)
        val candidates = (graphCandidates + offline.candidates).distinctBy { it.text.trim().lowercase(Locale.ROOT) }
        rawText to offline.copy(
            candidates = candidates,
            detectedLinksOnly = offline.detectedLinksOnly && graphCandidates.isEmpty(),
        )
    }

    private fun markExistingGraphHotwords(
        candidates: List<RecordingHotwordCandidate>,
        existing: List<RecordingHotword>,
    ): List<RecordingHotwordCandidate> {
        val names = existing.mapTo(mutableSetOf()) { it.text.trim().lowercase(Locale.ROOT) }
        return candidates.distinctBy { it.text.trim().lowercase(Locale.ROOT) }.map { candidate ->
            val alreadyExists = candidate.text.trim().lowercase(Locale.ROOT) in names
            candidate.copy(alreadyExists = alreadyExists, selected = candidate.selected && !alreadyExists)
        }
    }

    suspend fun importHotwordCandidates(candidates: List<RecordingHotwordCandidate>): RecordingHotwordImport? =
        withContext(Dispatchers.IO) {
            state.first { it.ready }
            lock.withLock {
                val entries = _hotwords.value.toMutableList()
                val names = entries.mapTo(mutableSetOf()) { it.text.lowercase(Locale.ROOT) }
                var added = 0
                var existing = 0
                var invalid = 0
                for (candidate in candidates) {
                    if (!candidate.selected || candidate.alreadyExists) continue
                    val entry = try {
                        require(candidate.text.none(Char::isISOControl) && candidate.spoken.none(Char::isISOControl))
                        RecordingHotwordPolicy.normalize(
                            RecordingHotword(UUID.randomUUID().toString(), candidate.text, candidate.spoken),
                        )
                    } catch (_: IllegalArgumentException) {
                        invalid++
                        continue
                    }
                    val key = entry.text.lowercase(Locale.ROOT)
                    when {
                        key in names -> existing++
                        entries.size >= RecordingHotwordPolicy.MAX_LIBRARY -> invalid++
                        else -> {
                            entries.add(entry)
                            names.add(key)
                            added++
                        }
                    }
                }
                try {
                    if (added > 0) writeHotwords(entries)
                    RecordingHotwordImport(added, existing, invalid)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    null
                }
            }
        }

    /** 返回可显示的错误，表单只在持久化成功后关闭。 */
    suspend fun saveHotword(entry: RecordingHotword): Int? = withContext(Dispatchers.IO) {
        state.first { it.ready }
        lock.withLock {
            try {
                val clean = RecordingHotwordPolicy.normalize(entry)
                val entries = _hotwords.value.toMutableList()
                val index = entries.indexOfFirst { it.id == clean.id }
                if (index < 0) entries.add(clean) else entries[index] = clean
                writeHotwords(RecordingHotwordPolicy.validate(entries))
                null
            } catch (_: IllegalArgumentException) {
                RecordingMessage.HOTWORD_INVALID.code
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                RecordingMessage.HOTWORD_STORAGE.code
            }
        }
    }

    fun deleteHotword(id: String) = changeHotwords { entries -> entries.filterNot { it.id == id } }
    fun setHotwordEnabled(id: String, enabled: Boolean) = changeHotwords { entries ->
        entries.map { if (it.id == id) it.copy(enabled = enabled) else it }
    }

    private fun changeHotwords(transform: (List<RecordingHotword>) -> List<RecordingHotword>) {
        io.launch {
            state.first { it.ready }
            lock.withLock {
                try { writeHotwords(transform(_hotwords.value)) } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    report(RecordingMessage.HOTWORD_STORAGE.code)
                }
            }
        }
    }

    suspend fun importHotwords(text: String): RecordingHotwordImport? = withContext(Dispatchers.IO) {
        state.first { it.ready }
        lock.withLock {
            val (entries, result) = RecordingHotwordPolicy.import(text, _hotwords.value)
            try {
                if (result.added > 0) writeHotwords(entries)
                result
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                null
            }
        }
    }

    @OptIn(DelicateCoroutinesApi::class)
    fun recognize(id: String, rewriteOrganized: Boolean) {
        io.launch {
            state.first { it.ready }
            lock.withLock {
                val snapshot = session(id) ?: return@withLock
                if (!recordingCanRecognize(snapshot, _state.value.activeId, _state.value.recognizingId) ||
                    capture?.isActive == true || recognition?.isCompleted == false || !asr.isInstalled()) return@withLock
                cancelArchive(id)
                val item = session(id) ?: return@withLock
                cancelOrganizationFor(id)
                if (_state.value.speakerAnalysisId == id) speakerJob?.cancel()
                if (_state.value.refiningId == id) refineJob?.cancel()
                val request = decoderRequest(item)
                val refineDir = refine.installedDirectory().takeIf { _state.value.refineMode != RecordingRefineMode.OFF }
                // 即使刚派发就被取消，也要执行 finally 清除界面上的识别状态。
                recognition = io.launch(start = CoroutineStart.ATOMIC) {
                    try {
                        currentCoroutineContext().ensureActive()
                        val activeItem = ensurePcmForProcessing(item)
                        store.audioLeases.acquireReadLease(id, activeItem.audio.audioRevision).use {
                            val speakerFiles = speakerModels.installed()?.takeIf { activeItem.distinguishSpeakers }
                            val streamShare = when {
                                refineDir != null && speakerFiles != null -> .55f
                                refineDir != null -> .70f
                                speakerFiles != null -> .85f
                                else -> 1f
                            }
                            val refineShare = 0.30f
                            val people = voicePeopleValue.value
                            val streamedSegments = recognizerUse.withLock {
                                recognizeWithWakeLock {
                                    decoderFactory.create(request).use { decoder ->
                                        val audio = store.audio(id)
                                        val recognized = recognizeRecordingWav(audio, decoder) { progress ->
                                            lock.withLock { _state.value = _state.value.copy(recognizeProgress = progress.coerceIn(0f, 1f) * streamShare) }
                                        }
                                        if (refineDir != null || !activeItem.distinguishSpeakers || !activeItem.speakerAssignmentsEdited) recognized
                                        else {
                                            decoder.reset()
                                            val refined = refineRecordingSpeakerSegments(
                                                audio, recognized, activeItem.assignedSpeakerTurns(), decoder, protectAssignments = true,
                                            )
                                            activeItem.copy(segments = refined).preserveSpeakerAssignments(activeItem).segments
                                        }
                                    }
                                }
                            }
                            val segments = if (refineDir == null) {
                                streamedSegments
                            } else {
                                val audio = store.audio(id)
                                val twoPass = refineUse.withLock {
                                    platform.wakeLock.hold {
                                        refinerFactory.create(refineDir, request.hotwords).use { refiner ->
                                            refineRecordingSegments(audio, streamedSegments, refiner) { progress ->
                                                lock.withLock {
                                                    _state.value = _state.value.copy(
                                                        recognizeProgress = (streamShare + progress.coerceIn(0f, 1f) * refineShare).coerceIn(0f, 1f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (!activeItem.distinguishSpeakers || !activeItem.speakerAssignmentsEdited) twoPass
                                else recognizerUse.withLock {
                                    platform.wakeLock.hold {
                                        decoderFactory.create(request).use { decoder ->
                                            val refined = refineRecordingSpeakerSegments(
                                                audio, twoPass, activeItem.assignedSpeakerTurns(), decoder, protectAssignments = true,
                                            )
                                            activeItem.copy(segments = refined).preserveSpeakerAssignments(activeItem).segments
                                        }
                                    }
                                }
                            }
                            val speakerResult = speakerFiles?.let { files ->
                                try {
                                    platform.wakeLock.hold {
                                        analyzeSpeakerRecording(activeItem, files, segments, request, people) { fraction ->
                                            lock.withLock { _state.value = _state.value.copy(recognizeProgress = .85f + fraction * .15f) }
                                        }
                                    }
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    report(RecordingMessage.SPEAKER_ANALYSIS_FAILED.code)
                                    null
                                }
                            }
                            lock.withLock {
                                currentCoroutineContext().ensureActive()
                                val current = session(id) ?: return@withLock
                                if (current.copy(documentId = activeItem.documentId, documentHash = activeItem.documentHash,
                                        pendingDocumentHash = activeItem.pendingDocumentHash) != activeItem ||
                                    effective(current) != request.hotwords) return@withLock
                                val result = speakerResult.takeIf { voicePeopleValue.value == people }
                                val next = recordingRecognitionResult(current, result?.second ?: segments, rewriteOrganized)
                                withContext(NonCancellable) {
                                    save(if (result == null) {
                                        next.preserveSpeakerAssignments(current).copy(
                                            speakerAnalyzedBytes = if (current.distinguishSpeakers) 0 else current.speakerAnalyzedBytes,
                                        )
                                    } else next.applySpeakerAnalysis(result.first))
                                    if (rewriteOrganized) {
                                        _state.value = _state.value.copy(organizeCanceledIds = _state.value.organizeCanceledIds - id)
                                    }
                                }
                                nextAttempt.remove(id)
                                publish(id)
                            }
                        }
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        report(RecordingMessage.RECOGNIZE_FAILED.code)
                    } catch (_: LinkageError) { report(RecordingMessage.RECOGNIZE_FAILED.code) }
                    finally {
                        withContext(NonCancellable) {
                            lock.withLock {
                                _state.value = _state.value.copy(recognizingId = null, recognizeProgress = 0f)
                                if (organizationEnabled) scheduleOrganization()
                            }
                        }
                    }
                }
                _state.value = _state.value.copy(recognizingId = id, recognizeProgress = 0f)
            }
        }
    }

    fun cancelRecognize() { recognition?.cancel() }

    fun retry(id: String, language: RecordingLanguage? = null) = edit(id) {
        it?.copy(outputLanguage = language ?: it.outputLanguage, summaryPending = true,
            reprocessThrough = null, reprocessText = "", summaryProgress = null)
    }

    /** 在持锁处解除旧任务所有权，后续调度可立即接棒。 */
    private fun cancelOrganizationFor(id: String) {
        if (_state.value.organizingId != id && _state.value.organizeRun?.sessionId != id) return
        organize?.cancel()
        organize = null
        organizingCloud = false
        completingFirstLocalDraft = false
        _state.value = _state.value.copy(organizingId = null, organizeRun = null)
    }

    fun cancelOrganize(id: String) {
        io.launch {
            lock.withLock {
                cancelOrganizationFor(id)
                _state.value = _state.value.copy(organizeCanceledIds = _state.value.organizeCanceledIds + id)
                try {
                    session(id)?.takeUnless { it.captureRollbackPending }?.let { save(it.copy(summaryPending = false)) }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    report(RecordingMessage.STORAGE_FAILED.code)
                }
            }
        }
    }

    fun switchToLocalAndRetry(id: String) = edit(id) {
        it?.copy(mode = RecordingMode.Local, cloudConsent = null, lastOrganizeFailure = null, summaryPending = true,
            reprocessThrough = null, reprocessText = "", summaryProgress = null)
    }

    private fun edit(id: String?, transform: (RecordingSession?) -> RecordingSession?) {
        io.launch {
            lock.withLock {
                if (id != null) cancelOrganizationFor(id)
                if (id != null) nextAttempt.remove(id)
                try {
                    transform(id?.let(::session)?.takeUnless { it.captureRollbackPending })?.let { item ->
                        save(item.copy(lastOrganizeFailure = null))
                        _state.value = _state.value.copy(organizeCanceledIds = _state.value.organizeCanceledIds - item.id)
                        if (item.phase == RecordingPhase.Finished || item.phase == RecordingPhase.Interrupted) publish(item.id)
                        if (organizationEnabled) scheduleOrganization()
                    }
                    _state.value = _state.value.copy(failure = null)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    report(RecordingMessage.STORAGE_FAILED.code)
                }
            }
        }
    }

    /** 删除已结束或中断的录音；录音进行中的那一条不删。资料库里已保存的文档不受影响。 */
    fun delete(id: String) {
        io.launch {
            publishing.withLock {
                lock.withLock {
                    val item = session(id) ?: return@withLock
                    if (recordingDeletable(item, _state.value.activeId) && !discard(id)) {
                        report(RecordingMessage.STORAGE_FAILED.code)
                    }
                }
            }
        }
    }

    /** 固定确认时的 ID；持锁重新检查录音状态，再逐条提交删除。 */
    fun deleteBatch(ids: Collection<String>): Deferred<RecordingBatchDeletion> {
        val confirmed = ids.toSet()
        return io.async {
            state.first { it.ready }
            publishing.withLock {
                lock.withLock {
                    val snapshot = _state.value
                    val eligible = snapshot.sessions.filter { it.id in confirmed && recordingDeletable(it, snapshot.activeId) }
                    val deleted = mutableSetOf<String>()
                    val failed = mutableSetOf<String>()
                    for (item in eligible) {
                        currentCoroutineContext().ensureActive()
                        if (discard(item.id)) deleted.add(item.id) else failed.add(item.id)
                    }
                    RecordingBatchDeletion(deleted, failed, confirmed.size - eligible.size)
                }
            }
        }
    }

    /** 用户删除资料文档后，一并删除它对应的录音；正在录的那一条保留，结束后会重新保存到资料库。 */
    fun deleteForDocuments(documentIds: Collection<String>) {
        if (documentIds.isEmpty()) return
        io.launch {
            state.first { it.ready }
            publishing.withLock {
                lock.withLock {
                    recordingsRemovedWithDocuments(_state.value.sessions, documentIds, _state.value.activeId)
                        .forEach { if (!discard(it)) report(RecordingMessage.STORAGE_FAILED.code) }
                }
            }
        }
    }

    // 调用方持有 publishing 与 lock。存储提交失败时保留会话及其后台任务。
    private suspend fun discard(id: String): Boolean = withContext(NonCancellable) {
        try {
            cancelArchive(id, refreshAudio = false)
            store.delete(id)
            cancelOrganizationFor(id)
            if (id == _state.value.recognizingId) recognition?.cancel()
            if (id == _state.value.speakerAnalysisId) speakerJob?.cancel()
            if (id == _state.value.refiningId) refineJob?.cancel()
            nextAttempt.remove(id)
            refinedKeys.remove(id)
            speakerAnalysisFailures.remove(id)
            _state.update {
                it.copy(
                    sessions = it.sessions.filterNot { item -> item.id == id },
                    audioSyncStates = it.audioSyncStates - id,
                )
            }
            syncHistorySessions()
            notifyLocalSessionChanged(id, deleted = true)
            true
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            false
        }
    }

    suspend fun syncFromLibraryDocument(
        id: String,
        markdownContent: String,
        newDocumentHash: String,
        overrideTitle: String? = null,
    ) {
        state.first { it.ready }
        publishing.withLock {
            lock.withLock sync@ {
                val current = session(id)?.takeUnless {
                    it.captureRollbackPending || it.id == _state.value.activeId || it.phase == RecordingPhase.Recording ||
                        it.phase == RecordingPhase.Paused
                } ?: return@sync
                val requestedTitle = overrideTitle?.takeIf(String::isNotBlank)
                val parsed = parseRecordingMarkdown(markdownContent, requestedTitle ?: current.title)
                val title = requestedTitle ?: parsed.title
                if (current.documentHash == newDocumentHash && current.title == title && current.organized == parsed.organized) return@sync
                val updated = current.copy(
                    title = title,
                    organized = parsed.organized,
                    organizedThrough = current.segments.size,
                    manualEdit = true,
                    summaryPending = false,
                    reprocessThrough = null,
                    reprocessText = "",
                    summaryProgress = null,
                    lastOrganizeFailure = null,
                    documentHash = newDocumentHash,
                    pendingDocumentHash = null,
                    organizedSource = current.organizedSource.takeIf { current.organized == parsed.organized },
                )
                save(updated.copy(libraryDocumentSnapshotHash = updated.documentContentHash()))
                cancelOrganizationFor(id)
                nextAttempt.remove(id)
            }
        }
    }

    fun publish(id: String) {
        io.launch {
            recordingLibraryDocumentLock(id).withLock {
                publishLocked(id)
            }
        }
    }

    private suspend fun publishLocked(id: String) {
        publishing.withLock publish@ {
            try {
                val item = lock.withLock { session(id)?.takeUnless { it.captureRollbackPending ||
                    it.phase !in setOf(RecordingPhase.Interrupted, RecordingPhase.Finished) } } ?: return@publish
                if (item.pendingDocumentHash == null && item.libraryDocumentSnapshotHash == item.documentContentHash()) return@publish
                val document = publishDocument(item) { base, target ->
                    lock.withLock {
                        val current = requireNotNull(session(id))
                        save(current.copy(documentHash = base, pendingDocumentHash = target))
                    }
                }
                lock.withLock {
                    val current = session(id) ?: return@withLock
                    save(current.copy(documentId = document.path, documentHash = document.hash, pendingDocumentHash = null,
                        libraryDocumentSnapshotHash = null))
                    if (_state.value.failure == RecordingMessage.PUBLISH_FAILED.code) {
                        _state.value = _state.value.copy(failure = null)
                    }
                }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                report(RecordingMessage.PUBLISH_FAILED.code)
            }
        }
    }

    private fun RecordingSession.documentContentHash() =
        com.promenar.infinity.infra.util.Sha256Utils.hash(recordingMarkdown(this).toByteArray())

    private fun RecordingSession.needsDocumentPublication() = !captureRollbackPending &&
        (pendingDocumentHash != null || (phase == RecordingPhase.Finished ||
            phase == RecordingPhase.Interrupted && (documentHash != null || publishedLanguage != null)) &&
            documentContentHash().let { it != documentHash && it != libraryDocumentSnapshotHash })

    fun exportRaw(id: String, destination: File) = exportRaw(id) { destination.outputStream() }

    internal fun exportLegacyRaw(id: String, destination: LegacyImageUri) =
        exportRaw(id) { requireNotNull(openLegacyOutput).invoke(destination) }

    private fun exportRaw(id: String, openOutput: () -> OutputStream) {
        io.launch {
            val item = lock.withLock { session(id)?.takeUnless { it.captureRollbackPending } } ?: return@launch
            try {
                val output = openOutput()
                output.bufferedWriter(Charsets.UTF_8).use { it.write(recordingRawText(item)) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                report(RecordingMessage.EXPORT_FAILED.code)
            }
        }
    }

    suspend fun retryCloudQueue(): Boolean {
        state.first { it.ready }
        if (!platform.awaitStartup(20_000)) return true
        lock.withLock { cloudJobRunning = true }
        try {
            val complete = withTimeoutOrNull(135_000) {
                while (lock.withLock { hasCloudQueue(model.cloud()?.key) }) {
                    delay(1_000)
                }
                true
            }
            return complete != true
        } finally {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                lock.withLock {
                    cloudJobRunning = false
                    if (organizingCloud && !isForeground() && _state.value.activeId == null) {
                        (_state.value.organizeRun?.sessionId ?: _state.value.organizingId)?.let(::cancelOrganizationFor)
                    }
                }
            }
        }
    }

    private fun hasCloudQueue(key: String?): Boolean = key != null && _state.value.sessions.any {
        it.mode == RecordingMode.Auto && it.cloudConsent == key && it.needsFinalSummary()
    }

    private fun isForeground(): Boolean = platform.isForeground()

    private fun RecordingSession.needsFinalSummary() = !captureRollbackPending && segments.isNotEmpty() &&
        phase in setOf(RecordingPhase.Finished, RecordingPhase.Interrupted) &&
        (summaryPending || (!manualEdit && (organized.isBlank() || organizationCursor < segments.size)))

    private fun scheduleOrganization() {
        val cloudSnapshot = readCloudModelSnapshot(refreshOptions = false)
        val cloud = model.cloud()
        val local = model.local()
        _state.update {
            it.copy(
                cloudKey = cloud?.key,
                cloudLabel = cloud?.label,
                preferredCloudModelId = cloudSnapshot.preferredCloudModelId,
                cloudFollowingQuickModel = cloudSnapshot.followingQuickModel,
                cloudFellBackToQuickModel = cloudSnapshot.fellBackToQuickModel,
                cloudEffectiveModelName = cloudSnapshot.effectiveModelName,
                quickCloudModelLabel = cloudSnapshot.quickCloudModelLabel,
                localLabel = local?.modelName,
            )
        }
        val active = _state.value.activeId
        val foreground = isForeground()
        if (organize?.isCompleted == false) return
        if (command.get() == CaptureCommand.Discard) return
        if (active != null && command.get() == CaptureCommand.Finish) return
        if (active == null && !foreground && !cloudJobRunning) return
        fun route(candidate: RecordingSession) =
            chooseRecordingRoute(candidate.mode, cloud?.key, candidate.cloudConsent, local != null, candidate.fallback)
        val item = _state.value.sessions.firstOrNull { candidate ->
            if (candidate.captureRollbackPending || candidate.id in _state.value.organizeCanceledIds ||
                platform.elapsedRealtime() < (nextAttempt[candidate.id] ?: 0L) ||
                active != null && candidate.id != active || candidate.id == _state.value.recognizingId ||
                candidate.id == _state.value.speakerAnalysisId || candidate.id == _state.value.refiningId) return@firstOrNull false
            val selectedRoute = route(candidate)
            if (active == candidate.id) {
                return@firstOrNull nextLiveRecordingDraft(candidate, selectedRoute, quiet, !firstLocalDraftAttempted) != null
            }
            val ready = candidate.needsFinalSummary() && (!candidate.distinguishSpeakers ||
                speakerModels.state.value != RecordingAsrModelState.Installed ||
                candidate.speakerAnalyzedBytes == candidate.audioBytes || speakerAnalysisFailures[candidate.id] == candidate.audioBytes)
            ready && (selectedRoute == RecordingRoute.Cloud || foreground && selectedRoute == RecordingRoute.Local)
        } ?: return
        val live = active == item.id
        val selectedRoute = route(item)
        val useCloud = selectedRoute == RecordingRoute.Cloud
        val selectedCloud = cloud.takeIf { useCloud }
        val range = if (live) requireNotNull(nextLiveRecordingDraft(item, selectedRoute, quiet, !firstLocalDraftAttempted)) else null
        organizingCloud = useCloud
        // 仅允许首批本地草稿在语音恢复时继续，后续本地批次仍向实时听写让出资源。
        completingFirstLocalDraft = range?.first == 0 && selectedRoute == RecordingRoute.Local && !firstLocalDraftAttempted
        if (completingFirstLocalDraft) firstLocalDraftAttempted = true
        val hotwords = effective(item)
        val started = platform.elapsedRealtime()
        val audioAtStart = maxOf(_liveDurationMs.value, _state.value.durationMs, item.durationMs)
        val glossary = recordingHotwordGlossary(hotwords)
        val fingerprint = if (live) null else item.summaryFingerprint(glossary, selectedCloud?.key ?: local?.modelPath.orEmpty())
        val progress = fingerprint?.let { key -> item.summaryProgress?.takeIf { it.fingerprint == key }
            ?: RecordingSummaryProgress(fingerprint = key) }
        val stage = when {
            live -> "draft"
            requireNotNull(progress).cursor < item.segments.size -> "points"
            progress.overviewCursor < progress.points.size -> "overview"
            else -> "publish"
        }
        val runEngine = parseRecordingOrganizeEngine(useCloud, if (useCloud) selectedCloud?.label else local?.modelName)
            ?: RecordingOrganizeEngine(cloud = useCloud, model = "")
        val pointBatches = if (live) 0 else countRecordingPointBatches(item.segments, useCloud, item.distinguishSpeakers).coerceAtLeast(1)
        val (overviewBatches, completedOverviewBatches) = if (live) {
            0 to 0
        } else {
            countRecordingOverviewBatches(progress?.points.orEmpty(), progress?.overviewCursor ?: 0, useCloud)
        }
        val totalSteps = if (live) 1 else pointBatches + overviewBatches + 1
        val stageEnum = when (stage) {
            "draft" -> RecordingOrganizeStage.LiveDraft
            "points" -> RecordingOrganizeStage.Points
            "overview" -> RecordingOrganizeStage.Overview
            else -> RecordingOrganizeStage.Publish
        }
        val step = when (stageEnum) {
            RecordingOrganizeStage.LiveDraft -> 1
            RecordingOrganizeStage.Points -> (requireNotNull(progress).points.size + 1).coerceAtMost(pointBatches)
            RecordingOrganizeStage.Overview -> pointBatches + completedOverviewBatches + 1
            RecordingOrganizeStage.Publish -> totalSteps
        }
        val startedAt = _state.value.organizeRun?.takeIf {
            it.sessionId == item.id && !live && it.stage != RecordingOrganizeStage.LiveDraft
        }?.startedAtEpochMs ?: System.currentTimeMillis()
        val coveredAudioMs = range?.let { item.segments.getOrNull(it.last)?.endMs } ?: 0L
        val run = RecordingOrganizeRun(item.id, runEngine, stageEnum, step, totalSteps, startedAt,
            coveredAudioMs, if (live) (audioAtStart - coveredAudioMs).coerceAtLeast(0L) else 0L)
        _state.value = _state.value.copy(organizingId = item.id, organizeRun = run)
        lateinit var currentJob: Job
        @OptIn(DelicateCoroutinesApi::class)
        val launched = io.launch(start = CoroutineStart.ATOMIC) {
            currentJob = requireNotNull(currentCoroutineContext()[Job])
            var continueNextStep = false
            try {
                if (range?.first == 0) {
                    InfinityLogger.diagnostic("recording.draft_start", mapOf(
                        "start_audio_ms" to audioAtStart, "segment_end_ms" to item.segments[range.last].endMs,
                        "remote" to useCloud, "segments" to (range.last + 1),
                    ))
                }
                var batch: RecordingSummaryProgress? = null
                var firstOutput = 0L
                val inferenceStarted = platform.elapsedRealtime()
                val stepTimeoutMs = if (live) 30_000L else maxOf(
                    180_000L,
                    com.promenar.infinity.data.remote.ModelRequestTimeouts.socketMillis(
                        com.promenar.infinity.data.remote.ModelTimeoutKind.LLM,
                    ) * 2L,
                )
                val result = withTimeoutOrNull(stepTimeoutMs) {
                    if (range != null) model.organize(item, range, selectedCloud, local?.modelName, glossary) {
                        firstOutput = platform.elapsedRealtime() - inferenceStarted
                    }
                    else if (requireNotNull(progress).cursor < item.segments.size) {
                        batch = model.summarizeBatch(item, progress, selectedCloud, local?.modelName, glossary)
                        ""
                    } else if (progress.overviewCursor < progress.points.size) {
                        batch = model.advanceOverview(item, progress, selectedCloud, local?.modelName)
                        ""
                    } else renderRecordingSummary(item, progress.overview, progress.points, progress.actions)
                } ?: throw java.util.concurrent.TimeoutException()
                val inferenceFinished = platform.elapsedRealtime()
                lock.withLock {
                    currentCoroutineContext().ensureActive()
                    val current = session(item.id) ?: return@withLock
                    if (command.get() == CaptureCommand.Discard || current.mode != item.mode ||
                        current.cloudConsent != item.cloudConsent || current.outputLanguage != item.outputLanguage ||
                        current.distinguishSpeakers != item.distinguishSpeakers || current.speakers != item.speakers ||
                        effective(current) != hotwords) return@withLock
                    if (range != null) {
                        if (command.get() == CaptureCommand.Finish || _state.value.activeId != current.id || !current.liveOrganization ||
                            current.draftCursor != range.first || current.segments.size <= range.last ||
                            range.any { current.segments[it] != item.segments[it] }) return@withLock
                        save(current.copy(draftBatches = current.draftBatches + RecordingDraftBatch(range.first, range.last + 1, result)))
                        InfinityLogger.diagnostic("recording.draft_batch", mapOf(
                            "latency_ms" to (platform.elapsedRealtime() - started),
                            "lag_ms" to (maxOf(_liveDurationMs.value, _state.value.durationMs) - item.segments[range.last].endMs).coerceAtLeast(0),
                            "start_audio_ms" to audioAtStart,
                            "segment_end_ms" to item.segments[range.last].endMs,
                            "first_output_ms" to firstOutput,
                            "inference_ms" to (inferenceFinished - inferenceStarted),
                            "commit_ms" to (platform.elapsedRealtime() - inferenceFinished),
                            "segments" to (range.last - range.first + 1),
                        ))
                    } else {
                        if (current.segments != item.segments || current.phase != item.phase || current.manualEdit != item.manualEdit ||
                            current.organized != item.organized || !current.needsFinalSummary()) return@withLock
                        val step = batch
                        if (step != null) {
                            save(current.copy(summaryProgress = step, lastOrganizeFailure = null))
                            continueNextStep = true
                            return@withLock
                        }
                        val nowEpoch = System.currentTimeMillis()
                        save(current.copy(organized = result, organizedThrough = current.segments.size, manualEdit = false,
                            publishedLanguage = item.outputLanguage, summaryPending = false, summaryProgress = null,
                            reprocessThrough = null, reprocessText = "", draftBatches = emptyList(),
                            organizedSource = RecordingOrganizeSource(useCloud, runEngine.provider, runEngine.model, nowEpoch, item.outputLanguage),
                            lastOrganizeFailure = null))
                        _state.value = _state.value.copy(organizeUpdatedId = current.id,
                            organizeCanceledIds = _state.value.organizeCanceledIds - current.id)
                        organizeUpdatedClearJob?.cancel()
                        organizeUpdatedClearJob = io.launch {
                            delay(6000)
                            lock.withLock {
                                if (_state.value.organizeUpdatedId == current.id) _state.value = _state.value.copy(organizeUpdatedId = null)
                            }
                        }
                        InfinityLogger.diagnostic("recording.summary_ready", mapOf("segments" to current.segments.size,
                            "points" to requireNotNull(progress).points.size, "language" to item.outputLanguage.name))
                        publish(current.id)
                    }
                    if (_state.value.failure == RecordingMessage.ORGANIZE_FAILED.code) _state.value = _state.value.copy(failure = null)
                }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                InfinityLogger.diagnostic("recording.organization_failed", mapOf(
                    "stage" to stage, "cause" to failure.javaClass.simpleName, "remote" to useCloud,
                    "elapsed_ms" to (platform.elapsedRealtime() - started),
                ))
                val kind = when (failure) {
                    is java.util.concurrent.TimeoutException -> RecordingOrganizeErrorKind.Timeout
                    is RecordingOutputLanguageMismatch -> RecordingOrganizeErrorKind.LanguageMismatch
                    is RecordingEmptyOutputException -> RecordingOrganizeErrorKind.EmptyOutput
                    is java.io.IOException -> RecordingOrganizeErrorKind.StorageError
                    else -> RecordingOrganizeErrorKind.ModelError
                }
                lock.withLock {
                    currentCoroutineContext().ensureActive()
                    nextAttempt[item.id] = platform.elapsedRealtime() + if (live) 5_000 else 60_000
                    if (!live) session(item.id)?.takeUnless { it.captureRollbackPending }?.let { current ->
                        val nowEpoch = System.currentTimeMillis()
                        val failed = current.copy(lastOrganizeFailure = RecordingOrganizeFailure(kind, runEngine,
                            nowEpoch, platform.elapsedRealtime() - started, nowEpoch + 60_000L))
                        runCatching { save(failed) }.onFailure { replace(failed) }
                    }
                }
            } finally {
                // 必须在进入 NonCancellable 前读取原任务的取消状态。
                val activeJob = currentCoroutineContext().isActive
                withContext(NonCancellable) {
                    lock.withLock {
                        if (organize === currentJob) {
                            organizingCloud = false
                            completingFirstLocalDraft = false
                            organize = null
                            if (continueNextStep && organizationEnabled && activeJob && currentJob.isActive) scheduleOrganization()
                        }
                        if (organize?.isCompleted != false) {
                            _state.value = _state.value.copy(organizingId = null, organizeRun = null)
                        }
                    }
                }
            }
        }
        organize = launched
    }

    private suspend fun save(item: RecordingSession) {
        store.write(item)
        replace(item)
        notifySavedSession(item)
        if (item.mode == RecordingMode.Auto && item.cloudConsent != null &&
            item.needsFinalSummary()) {
            runCatching { platform.scheduleCloudRetry() }
        }
    }

    private fun notifySavedSession(item: RecordingSession) {
        if (item.id != _state.value.activeId && !item.captureRollbackPending &&
            item.phase in setOf(RecordingPhase.Finished, RecordingPhase.Interrupted)) {
            notifyLocalSessionChanged(item.id, deleted = false)
        }
    }

    private fun notifyLocalSessionChanged(id: String, deleted: Boolean) {
        try {
            onLocalSessionChanged(id, deleted)
        } catch (failure: Exception) {
            InfinityLogger.diagnostic("recording.sync_notification_failed", mapOf("cause" to failure.javaClass.simpleName))
        }
    }

    private fun replace(item: RecordingSession) {
        _state.update { current ->
            val items = current.sessions
            val updated = if (items.any { it.id == item.id }) items.map { if (it.id == item.id) item else it }
            else listOf(item) + items
            current.copy(sessions = updated)
        }
        syncHistorySessions()
    }

    private fun syncHistorySessions(current: RecordingScreenState = _state.value) {
        val activeId = current.activeId
        val next = if (activeId == null) current.sessions else current.sessions.filter { it.id != activeId }
        if (_historySessions.value != next) {
            _historySessions.value = next
        }
    }

    private fun session(id: String) = _state.value.sessions.firstOrNull { it.id == id }

    fun report(message: Int) {
        io.launch { lock.withLock { _state.value = _state.value.copy(failure = message) } }
    }

    /** 失败提示收起后清除这条失败；整理失败保留到下次整理成功，页面据此显示“待整理”。 */
    fun dismissFailure(message: Int) {
        if (message == RecordingMessage.ORGANIZE_FAILED.code) return
        io.launch {
            lock.withLock {
                if (_state.value.failure == message) _state.value = _state.value.copy(failure = null)
            }
        }
    }
}

/** 录音云端模型列表刷新防抖合并窗口（毫秒），消除初始化与设置页首次进入的重复读取。 */
internal const val CLOUD_MODEL_REFRESH_COALESCE_MS = 1_500L
