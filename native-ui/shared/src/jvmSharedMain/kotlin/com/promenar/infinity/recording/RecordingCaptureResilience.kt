package com.promenar.infinity.recording

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log10

internal enum class CapturePauseReason {
    USER_REQUEST,
    AUDIO_FOCUS_LOST,
    SYSTEM_INTERRUPTION,
    INPUT_DEVICE_DISCONNECTED,
    INPUT_ROUTE_CHANGED,
    CAPTURE_SILENCED,
    CAPTURE_FAILURE,
    STORAGE_FULL,
}

internal enum class RecordingInputDeviceKind {
    BUILTIN_MIC,
    WIRED_HEADSET,
    USB_MIC,
    BLUETOOTH,
    OTHER,
}

internal data class RecordingInputDevice(
    val id: String,
    val label: String,
    val kind: RecordingInputDeviceKind,
    val supportsCommunicationRouting: Boolean = false,
)

internal interface RecordingInputRouter {
    val devices: StateFlow<List<RecordingInputDevice>>
    val activeDevice: StateFlow<RecordingInputDevice?>
    suspend fun select(deviceId: String): Boolean
    suspend fun clearSelection()
}

internal sealed interface RecordingCaptureState {
    data object Idle : RecordingCaptureState
    data object Starting : RecordingCaptureState
    data class Recording(
        val inputDeviceId: String?,
        val inputDeviceLabel: String? = null,
        val inputDeviceKind: RecordingInputDeviceKind = RecordingInputDeviceKind.BUILTIN_MIC,
        val capturedFrames: Long = 0L,
    ) : RecordingCaptureState
    data class Pausing(val reason: CapturePauseReason) : RecordingCaptureState
    data class Paused(
        val reason: CapturePauseReason,
        val requiresUserResume: Boolean = true,
        val canResumeNow: Boolean = true,
    ) : RecordingCaptureState
    data object Stopping : RecordingCaptureState
    data object Finalizing : RecordingCaptureState
    data class Failed(
        val code: String,
        val recoverable: Boolean,
        val pauseReason: CapturePauseReason? = null,
    ) : RecordingCaptureState
}

internal sealed interface RecordingAudioSystemEvent {
    data object PlaybackFocusLost : RecordingAudioSystemEvent
    data object PlaybackFocusGained : RecordingAudioSystemEvent
    data object InputSilenced : RecordingAudioSystemEvent
    data object InputUnsilenced : RecordingAudioSystemEvent
    data class InputDisconnected(val deviceId: String?) : RecordingAudioSystemEvent
    data class InputRouteChanged(
        val previousDeviceId: String?,
        val currentDeviceId: String?,
        val currentKind: RecordingInputDeviceKind?,
    ) : RecordingAudioSystemEvent
    data object InterruptionStarted : RecordingAudioSystemEvent
    data object InterruptionEnded : RecordingAudioSystemEvent
    data class ReadError(val code: Int) : RecordingAudioSystemEvent
    data object StorageExhausted : RecordingAudioSystemEvent
    data object ReadStalled : RecordingAudioSystemEvent
}

internal data class CaptureHealthSnapshot(
    val framesRead: Long = 0L,
    val consecutiveZeroFrames: Long = 0L,
    val zeroStreakDurationMs: Long = 0L,
    val lastSuccessfulReadAtMs: Long = 0L,
    val rmsDbfs: Float = -96f,
    val clientSilenced: Boolean = false,
    val allZeroWarning: Boolean = false,
    val readStalled: Boolean = false,
)

internal sealed interface CaptureHealthEvent {
    data class AllZeroDetected(val snapshot: CaptureHealthSnapshot) : CaptureHealthEvent
    data class ReadStallDetected(val snapshot: CaptureHealthSnapshot) : CaptureHealthEvent
}

internal data class CaptureInterruptionRecord(
    val reason: CapturePauseReason,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
)

internal class RecordingCaptureStateMachine(
    private val wallClockMs: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private val stateValue = MutableStateFlow<RecordingCaptureState>(RecordingCaptureState.Idle)
    private val interruptionsValue = MutableStateFlow<List<CaptureInterruptionRecord>>(emptyList())
    private var pauseReason: CapturePauseReason? = null

    val state: StateFlow<RecordingCaptureState> = stateValue.asStateFlow()
    val interruptions: StateFlow<List<CaptureInterruptionRecord>> = interruptionsValue.asStateFlow()
    val latchedPauseReason: CapturePauseReason?
        get() = synchronized(lock) { pauseReason }

    private fun closeInterruption() {
        val records = interruptionsValue.value
        val last = records.lastOrNull() ?: return
        if (last.endedAtEpochMs == null) {
            interruptionsValue.value = records.dropLast(1) + last.copy(endedAtEpochMs = wallClockMs())
        }
    }

    fun beginStart(): Boolean = synchronized(lock) {
        when (val current = stateValue.value) {
            RecordingCaptureState.Idle -> interruptionsValue.value = emptyList()
            is RecordingCaptureState.Failed -> {
                if (!current.recoverable) return@synchronized false
                closeInterruption()
            }
            else -> return@synchronized false
        }
        pauseReason = null
        stateValue.value = RecordingCaptureState.Starting
        true
    }

    fun beginUserResume(): Boolean = synchronized(lock) {
        val current = stateValue.value
        if (current !is RecordingCaptureState.Paused || !current.canResumeNow) return@synchronized false
        closeInterruption()
        pauseReason = null
        stateValue.value = RecordingCaptureState.Starting
        true
    }

    fun markRecording(device: RecordingInputDevice?, initialFrames: Long = 0L): Unit = synchronized(lock) {
        if (stateValue.value == RecordingCaptureState.Starting) {
            stateValue.value = RecordingCaptureState.Recording(
                inputDeviceId = device?.id,
                inputDeviceLabel = device?.label,
                inputDeviceKind = device?.kind ?: RecordingInputDeviceKind.BUILTIN_MIC,
                capturedFrames = initialFrames,
            )
        }
    }

    fun addCapturedFrames(frames: Long): Unit = synchronized(lock) {
        val current = stateValue.value
        if (current is RecordingCaptureState.Recording && frames > 0L) {
            stateValue.value = current.copy(capturedFrames = current.capturedFrames + frames)
        }
    }

    fun requestPause(reason: CapturePauseReason): CapturePauseReason? = synchronized(lock) {
        when (stateValue.value) {
            RecordingCaptureState.Starting, is RecordingCaptureState.Recording -> {
                pauseReason = reason
                interruptionsValue.value += CaptureInterruptionRecord(reason, wallClockMs())
                stateValue.value = RecordingCaptureState.Pausing(reason)
                reason
            }
            is RecordingCaptureState.Pausing -> pauseReason
            else -> null
        }
    }

    fun completePause(canResumeNow: Boolean = true): Unit = synchronized(lock) {
        val current = stateValue.value
        if (current is RecordingCaptureState.Pausing) {
            stateValue.value = RecordingCaptureState.Paused(current.reason, canResumeNow = canResumeNow)
        }
    }

    fun beginStop() = synchronized(lock) {
        when (stateValue.value) {
            RecordingCaptureState.Idle, RecordingCaptureState.Stopping, RecordingCaptureState.Finalizing -> Unit
            else -> {
                closeInterruption()
                stateValue.value = RecordingCaptureState.Stopping
            }
        }
    }

    fun beginFinalizing(): Unit = synchronized(lock) {
        if (stateValue.value == RecordingCaptureState.Stopping) {
            stateValue.value = RecordingCaptureState.Finalizing
        }
    }

    fun completeFinalizing(): Unit = synchronized(lock) {
        if (stateValue.value == RecordingCaptureState.Finalizing) {
            pauseReason = null
            stateValue.value = RecordingCaptureState.Idle
        }
    }

    fun markFailed(code: String, recoverable: Boolean, pauseReason: CapturePauseReason? = null) = synchronized(lock) {
        val reason = this.pauseReason ?: pauseReason
        this.pauseReason = reason
        stateValue.value = RecordingCaptureState.Failed(code, recoverable, reason)
    }

    fun onSystemEvent(event: RecordingAudioSystemEvent): CapturePauseReason? = synchronized(lock) {
        val current = stateValue.value
        if (current is RecordingCaptureState.Paused) {
            when (event) {
                RecordingAudioSystemEvent.PlaybackFocusGained,
                RecordingAudioSystemEvent.InputUnsilenced,
                RecordingAudioSystemEvent.InterruptionEnded ->
                    stateValue.value = current.copy(requiresUserResume = true, canResumeNow = true)
                else -> Unit
            }
            return@synchronized null
        }
        val reason = when (event) {
            RecordingAudioSystemEvent.PlaybackFocusLost -> CapturePauseReason.AUDIO_FOCUS_LOST
            RecordingAudioSystemEvent.InputSilenced -> CapturePauseReason.CAPTURE_SILENCED
            RecordingAudioSystemEvent.InterruptionStarted -> CapturePauseReason.SYSTEM_INTERRUPTION
            is RecordingAudioSystemEvent.ReadError, RecordingAudioSystemEvent.ReadStalled -> CapturePauseReason.CAPTURE_FAILURE
            RecordingAudioSystemEvent.StorageExhausted -> CapturePauseReason.STORAGE_FULL
            is RecordingAudioSystemEvent.InputDisconnected ->
                CapturePauseReason.INPUT_DEVICE_DISCONNECTED.takeIf {
                    current is RecordingCaptureState.Recording &&
                        (event.deviceId == null || event.deviceId == current.inputDeviceId)
                }
            is RecordingAudioSystemEvent.InputRouteChanged ->
                CapturePauseReason.INPUT_ROUTE_CHANGED.takeIf {
                    current is RecordingCaptureState.Recording &&
                        current.inputDeviceKind != RecordingInputDeviceKind.BUILTIN_MIC &&
                        event.currentDeviceId != current.inputDeviceId
                }
            RecordingAudioSystemEvent.PlaybackFocusGained,
            RecordingAudioSystemEvent.InputUnsilenced,
            RecordingAudioSystemEvent.InterruptionEnded -> null
        }
        reason?.let(::requestPause)
    }
}

internal class RecordingCaptureHealthMonitor(
    private val sampleRate: Int = RecordingCapturePolicy.SAMPLE_RATE,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val zeroDurationThresholdMs: Long = 5_000L,
    private val readStallThresholdMs: Long = 5_000L,
) {
    init {
        require(sampleRate > 0)
    }

    private val lock = Any()
    private val snapshotValue = MutableStateFlow(CaptureHealthSnapshot())
    private var started = false
    private var zeroStreakStartMs: Long? = null

    val snapshot: StateFlow<CaptureHealthSnapshot> = snapshotValue.asStateFlow()

    fun reset() = synchronized(lock) {
        started = false
        zeroStreakStartMs = null
        snapshotValue.value = CaptureHealthSnapshot()
    }

    fun markStarted() = synchronized(lock) {
        started = true
        snapshotValue.value = snapshotValue.value.copy(lastSuccessfulReadAtMs = clockMs(), readStalled = false)
    }

    fun setClientSilenced(silenced: Boolean) = synchronized(lock) {
        snapshotValue.value = snapshotValue.value.copy(clientSilenced = silenced)
    }

    fun onAudioBlock(samples: ShortArray, count: Int): CaptureHealthEvent? = synchronized(lock) {
        if (count <= 0) return@synchronized null
        require(count <= samples.size)
        val now = clockMs()
        started = true
        var energy = 0.0
        for (index in 0 until count) {
            val normalized = samples[index] / 32768.0
            energy += normalized * normalized
        }
        val allZero = energy == 0.0
        val current = snapshotValue.value
        // 通过实际单调时间判断全零持续时长，低幅度非零样本立即结束全零区间。
        zeroStreakStartMs = if (allZero) zeroStreakStartMs ?: now else null
        val zeroDuration = zeroStreakStartMs?.let { now - it } ?: 0L
        val warning = allZero && zeroDuration >= zeroDurationThresholdMs
        val updated = current.copy(
            framesRead = current.framesRead + count,
            consecutiveZeroFrames = if (allZero) current.consecutiveZeroFrames + count else 0L,
            zeroStreakDurationMs = zeroDuration,
            lastSuccessfulReadAtMs = now,
            rmsDbfs = if (allZero) -96f else (10.0 * log10(energy / count)).toFloat(),
            allZeroWarning = warning,
            readStalled = false,
        )
        snapshotValue.value = updated
        if (warning && !current.allZeroWarning) CaptureHealthEvent.AllZeroDetected(updated) else null
    }

    fun checkReadStall(): CaptureHealthEvent.ReadStallDetected? = synchronized(lock) {
        val current = snapshotValue.value
        if (!started || current.readStalled || clockMs() - current.lastSuccessfulReadAtMs < readStallThresholdMs) {
            return@synchronized null
        }
        val updated = current.copy(readStalled = true)
        snapshotValue.value = updated
        CaptureHealthEvent.ReadStallDetected(updated)
    }
}
