package com.promenar.infinity.recording

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import com.promenar.infinity.recording.contracts.RecordingLogger
import com.promenar.infinity.recording.host.InfinityRecordingLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.RandomAccessFile

internal class AndroidRecordingCaptureRuntime(context: Context) {
    val stateMachine = RecordingCaptureStateMachine()
    val healthMonitor = RecordingCaptureHealthMonitor(clockMs = SystemClock::elapsedRealtime)
    val inputRouter = AndroidRecordingInputRouter(context)

    val state = stateMachine.state
    val health = healthMonitor.snapshot
    val interruptions = stateMachine.interruptions
    val router: RecordingInputRouter = inputRouter
}

internal object AndroidRecordingCaptureRegistry {
    private var runtime: AndroidRecordingCaptureRuntime? = null

    @Synchronized
    fun forContext(context: Context): AndroidRecordingCaptureRuntime =
        runtime ?: AndroidRecordingCaptureRuntime(context.applicationContext).also { runtime = it }
}

internal suspend fun captureRecording(
    context: Context,
    store: RecordingStore,
    session: RecordingSession,
    command: () -> CaptureCommand,
    withDecoder: WithRecordingDecoder,
    onCaptureStarted: suspend () -> Unit,
    waveform: RecordingWaveformSampler,
    onFrame: suspend (CaptureFrame) -> Unit,
): CaptureCommand = captureRecordingWithRuntime(
    context, store, session, command, withDecoder, onCaptureStarted, waveform,
    runtime = AndroidRecordingCaptureRegistry.forContext(context),
    preferredDeviceId = null,
    onFrame = onFrame,
)

internal suspend fun captureRecordingWithRuntime(
    context: Context,
    store: RecordingStore,
    session: RecordingSession,
    command: () -> CaptureCommand,
    withDecoder: WithRecordingDecoder,
    onCaptureStarted: suspend () -> Unit,
    waveform: RecordingWaveformSampler,
    runtime: AndroidRecordingCaptureRuntime = AndroidRecordingCaptureRegistry.forContext(context),
    preferredDeviceId: String? = null,
    onFrame: suspend (CaptureFrame) -> Unit,
): CaptureCommand = captureRecordingWithRuntime(
    context, store, session, command, withDecoder, onCaptureStarted, waveform,
    runtime, preferredDeviceId, InfinityRecordingLogger, onFrame,
)

@SuppressLint("MissingPermission", "WakelockTimeout")
internal suspend fun captureRecordingWithRuntime(
    context: Context,
    store: RecordingStore,
    session: RecordingSession,
    command: () -> CaptureCommand,
    withDecoder: WithRecordingDecoder,
    onCaptureStarted: suspend () -> Unit,
    waveform: RecordingWaveformSampler,
    runtime: AndroidRecordingCaptureRuntime = AndroidRecordingCaptureRegistry.forContext(context),
    preferredDeviceId: String? = null,
    logger: RecordingLogger,
    onFrame: suspend (CaptureFrame) -> Unit,
): CaptureCommand = withContext(Dispatchers.IO) {
    val stateMachine = runtime.stateMachine
    val healthMonitor = runtime.healthMonitor

    try {
        if (stateMachine.state.value is RecordingCaptureState.Paused) {
            stateMachine.beginUserResume()
        } else {
            stateMachine.beginStart()
        }
        if (stateMachine.state.value != RecordingCaptureState.Starting) {
            stateMachine.beginStop()
            stateMachine.beginFinalizing()
            stateMachine.completeFinalizing()
            stateMachine.beginStart()
        }
        healthMonitor.reset()

        val rate = RecordingStore.SAMPLE_RATE
        val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(minimum > 0)
        val recorder = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            .setAudioFormat(AudioFormat.Builder()
                .setSampleRate(rate)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build())
            .setBufferSizeInBytes(maxOf(minimum * 2, rate * 2 * RecordingCapturePolicy.RECORDER_BUFFER_SECONDS))
            .build()

        val captureLock = Any()
        var acceptingEvents = true
        var reading = false
        var wakeLock: PowerManager.WakeLock? = null
        var routeLease: CaptureRouteLease? = null
        var interruptCoordinator: AndroidAudioInterruptCoordinator? = null
        var stallCheck: Job? = null

        val source = object : RecordingAudioSource {
            override fun start(): Unit = synchronized(captureLock) {
                if (stateMachine.latchedPauseReason != null) return@synchronized
                val lease = checkNotNull(routeLease)
                recorder.startRecording()
                check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                if (!lease.verifyPostStart(recorder)) {
                    stateMachine.requestPause(CapturePauseReason.INPUT_ROUTE_CHANGED)
                    stop()
                    return@synchronized
                }
                stateMachine.markRecording(lease.routedDevice, session.audioBytes / 2L)
                healthMonitor.markStarted()
                reading = true
            }

            override fun read(buffer: ShortArray): Int =
                recorder.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)

            override fun stop(): Unit = synchronized(captureLock) {
                reading = false
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
            }
        }

        fun handleEvent(event: RecordingAudioSystemEvent): Unit = synchronized(captureLock) {
            if (acceptingEvents && stateMachine.onSystemEvent(event) != null) {
                // 停止录音以解除阻塞读取，回调线程与采集线程共享停止操作。
                runCatching { source.stop() }
            }
        }

        val result = try {
            check(recorder.state == AudioRecord.STATE_INITIALIZED)
            val coordinator = AndroidAudioInterruptCoordinator(
                context = context,
                ownsAudioMode = { synchronized(captureLock) { routeLease?.ownsAudioMode == true } },
                onEvent = ::handleEvent,
                onClientSilencedChanged = { silenced ->
                    synchronized(captureLock) {
                        if (acceptingEvents) healthMonitor.setClientSilenced(silenced)
                    }
                },
            ).also { interruptCoordinator = it }
            coordinator.registerBeforeStart(recorder)

            // 绑定时路由器会清空当前设备，先保留用户选择以识别准备失败。
            val requestedDeviceId = preferredDeviceId ?: runtime.inputRouter.activeDevice.value?.id
            val lease = synchronized(captureLock) {
                runtime.inputRouter.bindForCapture(recorder, preferredDeviceId, ::handleEvent)
                    .also { routeLease = it }
            }
            if (!lease.awaitReady()) {
                val reason = if (requestedDeviceId != null &&
                    runtime.inputRouter.devices.value.none { it.id == requestedDeviceId }
                ) {
                    CapturePauseReason.INPUT_DEVICE_DISCONNECTED
                } else {
                    CapturePauseReason.INPUT_ROUTE_CHANGED
                }
                stateMachine.requestPause(reason)
                CaptureCommand.Pause
            } else {
                val lock = context.getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "${context.packageName}:recording")
                    .also { wakeLock = it }
                RandomAccessFile(store.audio(session.id), "rw").use { file ->
                    lock.acquire()
                    stallCheck = launch {
                        while (isActive) {
                            delay(1_000L)
                            synchronized(captureLock) {
                                // 采集结束后的识别积压不计为读取阻塞。
                                if (reading && healthMonitor.checkReadStall() != null) {
                                    handleEvent(RecordingAudioSystemEvent.ReadStalled)
                                }
                            }
                        }
                    }
                    recordPcmAudio(source, file, session.audioBytes, RecordingStore.MAX_AUDIO_BYTES,
                        command = command,
                        withDecoder = withDecoder,
                        onCaptureStarted = {
                            if (stateMachine.latchedPauseReason == null) onCaptureStarted()
                        },
                        waveform = waveform,
                        // 提升优先级失败不影响录音。
                        onReaderStart = { runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) } },
                        onBacklog = { backlog ->
                            logger.diagnostic("recording.capture_backlog", mapOf(
                                "max_backlog_ms" to backlog.maxQueuedMs,
                                "duration_ms" to backlog.durationMs,
                            ))
                        },
                        externalPauseReason = { stateMachine.latchedPauseReason },
                        onAudioBlock = { block, count ->
                            stateMachine.addCapturedFrames(count.toLong())
                            if (healthMonitor.onAudioBlock(block, count) is CaptureHealthEvent.AllZeroDetected) {
                                logger.diagnostic("recording.capture_all_zero", mapOf(
                                    "zero_frames" to healthMonitor.snapshot.value.consecutiveZeroFrames,
                                    "zero_ms" to healthMonitor.snapshot.value.zeroStreakDurationMs,
                                ))
                            }
                        },
                        onReadError = { code ->
                            if (code == AudioRecord.ERROR_DEAD_OBJECT || code == AudioRecord.ERROR_INVALID_OPERATION ||
                                code == AudioRecord.ERROR_BAD_VALUE
                            ) stateMachine.onSystemEvent(RecordingAudioSystemEvent.ReadError(code)) else null
                        },
                        onStorageError = { stateMachine.onSystemEvent(RecordingAudioSystemEvent.StorageExhausted) },
                        onFrame = onFrame,
                    )
                }
            }
        } finally {
            withContext(NonCancellable) {
                stallCheck?.cancelAndJoin()
                synchronized(captureLock) { acceptingEvents = false }
                try {
                    wakeLock?.let { if (it.isHeld) it.release() }
                } finally {
                    try {
                        recorder.release()
                    } finally {
                        try {
                            routeLease?.close()
                        } finally {
                            interruptCoordinator?.close()
                        }
                    }
                }
            }
        }

        if (result == CaptureCommand.Pause) {
            stateMachine.requestPause(CapturePauseReason.USER_REQUEST)
            stateMachine.completePause()
        } else {
            stateMachine.beginStop()
            stateMachine.beginFinalizing()
            stateMachine.completeFinalizing()
        }
        result
    } catch (error: Throwable) {
        stateMachine.markFailed("capture_failed", recoverable = true)
        throw error
    }
}
