package com.promenar.infinity.recording

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class RecordingCaptureResilienceTest {
    private class FakeClock(var nowMs: Long = 0L) {
        fun now(): Long = nowMs
    }

    private fun recordingMachine(device: RecordingInputDevice? = null): RecordingCaptureStateMachine =
        RecordingCaptureStateMachine().apply {
            assertTrue(beginStart())
            markRecording(device)
            assertTrue(state.value is RecordingCaptureState.Recording)
        }

    @Test
    fun legalTransitionsLatchFirstPauseReasonAndCloseInterruptionOnUserResume() {
        val clock = FakeClock(1_000L)
        val machine = RecordingCaptureStateMachine(clock::now)
        val device = RecordingInputDevice("bluetooth", "蓝牙麦克风", RecordingInputDeviceKind.BLUETOOTH)
        val reason = CapturePauseReason.SYSTEM_INTERRUPTION

        assertEquals(RecordingCaptureState.Idle, machine.state.value)
        assertNull(machine.latchedPauseReason)
        assertTrue(machine.interruptions.value.isEmpty())
        assertFalse(machine.beginUserResume())
        assertTrue(machine.beginStart())
        assertEquals(RecordingCaptureState.Starting, machine.state.value)
        assertFalse(machine.beginStart())
        machine.markRecording(device)
        assertEquals(
            RecordingCaptureState.Recording(device.id, device.label, device.kind),
            machine.state.value,
        )

        clock.nowMs = 2_000L
        assertEquals(reason, machine.onSystemEvent(RecordingAudioSystemEvent.InterruptionStarted))
        assertEquals(RecordingCaptureState.Pausing(reason), machine.state.value)
        val interruption = CaptureInterruptionRecord(reason, startedAtEpochMs = 2_000L)
        assertEquals(listOf(interruption), machine.interruptions.value)

        clock.nowMs = 2_100L
        assertEquals(reason, machine.onSystemEvent(RecordingAudioSystemEvent.ReadError(-6)))
        assertEquals(reason, machine.latchedPauseReason)
        assertEquals(RecordingCaptureState.Pausing(reason), machine.state.value)
        clock.nowMs = 2_200L
        machine.onSystemEvent(RecordingAudioSystemEvent.InputDisconnected(device.id))
        assertEquals(reason, machine.latchedPauseReason)
        assertEquals(RecordingCaptureState.Pausing(reason), machine.state.value)
        assertEquals(listOf(interruption), machine.interruptions.value)
        assertFalse(machine.beginUserResume())

        clock.nowMs = 2_300L
        machine.completePause()
        assertEquals(RecordingCaptureState.Paused(reason), machine.state.value)
        assertEquals(listOf(interruption), machine.interruptions.value)
        assertFalse(machine.beginStart())

        clock.nowMs = 3_000L
        assertTrue(machine.beginUserResume())
        assertEquals(RecordingCaptureState.Starting, machine.state.value)
        assertNull(machine.latchedPauseReason)
        assertEquals(listOf(interruption.copy(endedAtEpochMs = 3_000L)), machine.interruptions.value)
    }

    private fun assertExplicitResumeRequired(
        pauseEvent: RecordingAudioSystemEvent,
        reason: CapturePauseReason,
    ) {
        val machine = recordingMachine()
        assertEquals(reason, machine.onSystemEvent(pauseEvent))
        assertEquals(RecordingCaptureState.Pausing(reason), machine.state.value)
        machine.completePause(canResumeNow = false)
        assertEquals(RecordingCaptureState.Paused(reason, canResumeNow = false), machine.state.value)
        assertFalse(machine.beginUserResume())

        val paused = RecordingCaptureState.Paused(reason, requiresUserResume = true, canResumeNow = true)
        for (event in listOf(
            RecordingAudioSystemEvent.PlaybackFocusGained,
            RecordingAudioSystemEvent.InputUnsilenced,
            RecordingAudioSystemEvent.InterruptionEnded,
        )) {
            assertNull(machine.onSystemEvent(event))
            assertEquals(paused, machine.state.value)
            assertEquals(reason, machine.latchedPauseReason)
            assertNull(machine.interruptions.value.single().endedAtEpochMs)
        }
        assertFalse(machine.beginStart())
        assertTrue(machine.beginUserResume())
        assertEquals(RecordingCaptureState.Starting, machine.state.value)
        assertNull(machine.latchedPauseReason)
        assertNotNull(machine.interruptions.value.single().endedAtEpochMs)
    }

    @Test
    fun regainedPlaybackFocusNeverResumesRecordingAutomatically() {
        assertExplicitResumeRequired(
            RecordingAudioSystemEvent.PlaybackFocusLost,
            CapturePauseReason.AUDIO_FOCUS_LOST,
        )
    }

    @Test
    fun unsilencedInputNeverResumesRecordingAutomatically() {
        assertExplicitResumeRequired(
            RecordingAudioSystemEvent.InputSilenced,
            CapturePauseReason.CAPTURE_SILENCED,
        )
    }

    @Test
    fun endedSystemInterruptionNeverResumesRecordingAutomatically() {
        assertExplicitResumeRequired(
            RecordingAudioSystemEvent.InterruptionStarted,
            CapturePauseReason.SYSTEM_INTERRUPTION,
        )
    }

    private fun assertExternalInputDisconnectPauses(kind: RecordingInputDeviceKind) {
        val device = RecordingInputDevice("external", "外接麦克风", kind)
        val machine = recordingMachine(device)
        val reason = CapturePauseReason.INPUT_DEVICE_DISCONNECTED

        assertEquals(reason, machine.onSystemEvent(RecordingAudioSystemEvent.InputDisconnected(device.id)))
        assertEquals(RecordingCaptureState.Pausing(reason), machine.state.value)
        assertEquals(reason, machine.latchedPauseReason)
    }

    private fun assertBuiltinFallbackPauses(kind: RecordingInputDeviceKind) {
        val device = RecordingInputDevice("external", "外接麦克风", kind)
        val machine = recordingMachine(device)
        val reason = CapturePauseReason.INPUT_ROUTE_CHANGED

        assertEquals(reason, machine.onSystemEvent(RecordingAudioSystemEvent.InputRouteChanged(
            previousDeviceId = device.id,
            currentDeviceId = "builtin",
            currentKind = RecordingInputDeviceKind.BUILTIN_MIC,
        )))
        assertEquals(RecordingCaptureState.Pausing(reason), machine.state.value)
        assertEquals(reason, machine.latchedPauseReason)
    }

    @Test
    fun bluetoothDisconnectPausesCapture() {
        assertExternalInputDisconnectPauses(RecordingInputDeviceKind.BLUETOOTH)
    }

    @Test
    fun usbMicrophoneDisconnectPausesCapture() {
        assertExternalInputDisconnectPauses(RecordingInputDeviceKind.USB_MIC)
    }

    @Test
    fun bluetoothFallbackToBuiltinMicrophonePausesCapture() {
        assertBuiltinFallbackPauses(RecordingInputDeviceKind.BLUETOOTH)
    }

    @Test
    fun usbFallbackToBuiltinMicrophonePausesCapture() {
        assertBuiltinFallbackPauses(RecordingInputDeviceKind.USB_MIC)
    }

    @Test
    fun unrelatedInputDisconnectDoesNotPauseBuiltinMicrophone() {
        val device = RecordingInputDevice("builtin", "内置麦克风", RecordingInputDeviceKind.BUILTIN_MIC)
        val machine = recordingMachine(device)
        val recording = machine.state.value

        assertNull(machine.onSystemEvent(RecordingAudioSystemEvent.InputDisconnected("other")))
        assertEquals(recording, machine.state.value)
        assertNull(machine.latchedPauseReason)
        assertTrue(machine.interruptions.value.isEmpty())
    }

    @Test
    fun fiveSecondsOfAllZeroSamplesWarnOnceAndLowNonzeroSamplesClearWarning() {
        val clock = FakeClock()
        val monitor = RecordingCaptureHealthMonitor(clockMs = clock::now)
        val zeros = ShortArray(640)
        monitor.markStarted()
        assertNull(monitor.onAudioBlock(zeros, zeros.size))
        assertFalse(monitor.snapshot.value.allZeroWarning)

        // 稀疏输入验证阈值取决于真实单调时间，而非累计样本数。
        clock.nowMs = 4_999L
        assertNull(monitor.onAudioBlock(zeros, zeros.size))
        assertEquals(4_999L, monitor.snapshot.value.zeroStreakDurationMs)
        assertEquals(1_280L, monitor.snapshot.value.consecutiveZeroFrames)
        assertFalse(monitor.snapshot.value.allZeroWarning)

        clock.nowMs = 5_000L
        val event = monitor.onAudioBlock(zeros, zeros.size)
        assertTrue(event is CaptureHealthEvent.AllZeroDetected)
        assertEquals(CaptureHealthEvent.AllZeroDetected(monitor.snapshot.value), event)
        assertEquals(5_000L, monitor.snapshot.value.zeroStreakDurationMs)
        assertTrue(monitor.snapshot.value.allZeroWarning)

        clock.nowMs = 5_040L
        assertNull(monitor.onAudioBlock(zeros, zeros.size))
        assertTrue(monitor.snapshot.value.allZeroWarning)
        assertEquals(2_560L, monitor.snapshot.value.consecutiveZeroFrames)

        clock.nowMs = 5_080L
        val quietNoise = ShortArray(640) { if (it % 2 == 0) 1 else -1 }
        assertNull(monitor.onAudioBlock(quietNoise, quietNoise.size))
        val snapshot = monitor.snapshot.value
        assertEquals(0L, snapshot.consecutiveZeroFrames)
        assertEquals(0L, snapshot.zeroStreakDurationMs)
        assertFalse(snapshot.allZeroWarning)
        assertTrue(snapshot.rmsDbfs.isFinite())
        assertTrue(snapshot.rmsDbfs < 0f)
        assertEquals(-90.309f, snapshot.rmsDbfs, 0.001f)
    }

    @Test
    fun readStallWarnsAtFiveSecondsAndClearsOnSuccessfulRead() {
        val clock = FakeClock(100L)
        val monitor = RecordingCaptureHealthMonitor(clockMs = clock::now)
        assertNull(monitor.checkReadStall())
        monitor.markStarted()
        assertEquals(100L, monitor.snapshot.value.lastSuccessfulReadAtMs)

        clock.nowMs = 5_099L
        assertNull(monitor.checkReadStall())
        assertFalse(monitor.snapshot.value.readStalled)

        clock.nowMs = 5_100L
        val event = monitor.checkReadStall()
        assertNotNull(event)
        assertEquals(CaptureHealthEvent.ReadStallDetected(monitor.snapshot.value), event)
        assertTrue(monitor.snapshot.value.readStalled)
        assertNull(monitor.checkReadStall())

        clock.nowMs = 5_140L
        val samples = ShortArray(640) { 1 }
        assertNull(monitor.onAudioBlock(samples, samples.size))
        assertFalse(monitor.snapshot.value.readStalled)
        assertEquals(5_140L, monitor.snapshot.value.lastSuccessfulReadAtMs)
        assertEquals(640L, monitor.snapshot.value.framesRead)
        assertNull(monitor.checkReadStall())
    }

    // 第一块落盘后，第二次读取可返回错误码，或阻塞直到收到停止信号。
    private class Source(
        private val firstBlock: ShortArray,
        private val errorCode: Int? = null,
    ) : RecordingAudioSource {
        val secondReadEntered = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        var readCalls = 0
            private set

        override fun start() = Unit

        override fun read(buffer: ShortArray): Int {
            return when (++readCalls) {
                1 -> {
                    firstBlock.copyInto(buffer)
                    firstBlock.size
                }
                2 -> {
                    secondReadEntered.countDown()
                    errorCode ?: run {
                        check(stopped.await(2, TimeUnit.SECONDS)) { "音源未收到停止信号" }
                        0
                    }
                }
                else -> error("暂停后仍然读取音源")
            }
        }

        override fun stop() {
            stopped.countDown()
        }
    }

    private class Decoder(private val endpoint: Boolean = false) : RecordingDecoder {
        val samples = mutableListOf<Short>()
        var finishCalls = 0
            private set

        override fun speechWindow(pcm: ShortArray): RecordingSpeechWindow =
            if (endpoint) RecordingSpeechWindow(end = pcm.size) else RecordingSpeechWindow.None

        override fun accept(pcm: ShortArray): RecordingRecognition {
            samples.addAll(pcm.toList())
            return RecordingRecognition("识别结果")
        }

        override fun reset() = Unit

        override fun finish(): String {
            finishCalls++
            return "尾段"
        }
    }

    // 初始空 WAV 头正常写入，首个含 PCM 数据的检查点模拟一次存储耗尽。
    private class StorageFailingFile(path: File) : RandomAccessFile(path, "rw") {
        val storageError = IOException("ENOSPC: No space left on device")
        private val failOnce = AtomicBoolean(true)

        override fun write(bytes: ByteArray) {
            if (bytes.size == 44 && ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getInt(40) > 0 &&
                failOnce.compareAndSet(true, false)
            ) {
                throw storageError
            }
            super.write(bytes)
        }
    }

    private suspend fun withWav(block: suspend (RandomAccessFile) -> Unit) {
        val path = File.createTempFile("recording-resilience-", ".wav")
        try {
            RandomAccessFile(path, "rw").use { block(it) }
        } finally {
            path.delete()
        }
    }

    private fun pcmBlock() = ShortArray(640) { if (it % 2 == 0) (1_000 + it).toShort() else (-1_000 - it).toShort() }

    private fun assertWav(file: RandomAccessFile, samples: ShortArray) {
        assertEquals(44L + samples.size * 2L, file.length())
        file.seek(0)
        val bytes = ByteArray(file.length().toInt()).also(file::readFully)
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals(bytes.size - 8, header.getInt(4))
        assertEquals("WAVEfmt ", String(bytes, 8, 8, Charsets.US_ASCII))
        assertEquals(16, header.getInt(16))
        assertEquals(1, header.getShort(20).toInt())
        assertEquals(1, header.getShort(22).toInt())
        assertEquals(16_000, header.getInt(24))
        assertEquals(32_000, header.getInt(28))
        assertEquals(2, header.getShort(32).toInt())
        assertEquals(16, header.getShort(34).toInt())
        assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))
        assertEquals(samples.size * 2, header.getInt(40))
        assertArrayEquals(samples, ShortArray(samples.size) { header.getShort(44 + it * 2) })
    }

    @Test(timeout = 10_000)
    fun externalInterruptionStopsBlockedReadAndDrainsWrittenPcm() = runBlocking {
        withWav { file ->
            val machine = recordingMachine()
            val block = pcmBlock()
            val source = Source(block)
            val decoder = Decoder()
            val frames = mutableListOf<CaptureFrame>()

            val result = recordPcmAudio(
                source = source,
                file = file,
                initialBytes = 0,
                maxBytes = 10_000,
                command = { CaptureCommand.Continue },
                withDecoder = { decode ->
                    assertTrue(source.secondReadEntered.await(2, TimeUnit.SECONDS))
                    assertEquals(CapturePauseReason.SYSTEM_INTERRUPTION, machine.onSystemEvent(
                        RecordingAudioSystemEvent.InterruptionStarted,
                    ))
                    source.stop()
                    decode(decoder)
                },
                externalPauseReason = { machine.latchedPauseReason },
                onReadError = { code -> throw AssertionError("外部中断不应报告读取错误：$code") },
                onFrame = { frames += it },
            )

            assertEquals(CaptureCommand.Pause, result)
            assertEquals(CapturePauseReason.SYSTEM_INTERRUPTION, machine.latchedPauseReason)
            assertEquals(RecordingCaptureState.Pausing(CapturePauseReason.SYSTEM_INTERRUPTION), machine.state.value)
            assertEquals(2, source.readCalls)
            assertEquals(0L, source.stopped.count)
            assertEquals(1, decoder.finishCalls)
            assertEquals(block.toList(), decoder.samples)
            assertEquals(block.size * 2L, frames.last().bytes)
            assertTrue(frames.last().checkpoint)
            assertWav(file, block)
        }
    }

    @Test(timeout = 10_000)
    fun deadObjectReadErrorMapsToRecoverablePauseAndPreservesPcm() = runBlocking {
        withWav { file ->
            val block = pcmBlock()
            val source = Source(block, errorCode = -6)
            val decoder = Decoder()
            val readErrors = mutableListOf<Int>()

            val result = recordPcmAudio(
                source = source,
                file = file,
                initialBytes = 0,
                maxBytes = 10_000,
                command = { CaptureCommand.Continue },
                withDecoder = { decode -> decode(decoder) },
                onReadError = { code ->
                    readErrors.add(code)
                    CapturePauseReason.CAPTURE_FAILURE
                },
                onFrame = {},
            )

            assertEquals(listOf(-6), readErrors)
            assertEquals(CaptureCommand.Pause, result)
            assertEquals(2, source.readCalls)
            assertEquals(0L, source.stopped.count)
            assertEquals(1, decoder.finishCalls)
            assertEquals(block.toList(), decoder.samples)
            assertWav(file, block)
        }
    }

    @Test(timeout = 10_000)
    fun enospcAtCheckpointLatchesStorageFullAndPreservesWrittenPcm() = runBlocking {
        val path = File.createTempFile("recording-resilience-enospc-", ".wav")
        try {
            StorageFailingFile(path).use { file ->
                val machine = recordingMachine()
                val block = pcmBlock()
                val source = Source(block)
                val decoder = Decoder(endpoint = true)
                val storageErrors = mutableListOf<Throwable>()
                val frames = mutableListOf<CaptureFrame>()

                val result = recordPcmAudio(
                    source = source,
                    file = file,
                    initialBytes = 0,
                    maxBytes = 10_000,
                    command = { CaptureCommand.Continue },
                    withDecoder = { decode ->
                        // 确保第二次读取已阻塞，首块落盘后的检查点负责停止采集。
                        assertTrue(source.secondReadEntered.await(2, TimeUnit.SECONDS))
                        decode(decoder)
                    },
                    externalPauseReason = { machine.latchedPauseReason },
                    onReadError = { code -> throw AssertionError("存储暂停不应报告读取错误：$code") },
                    onStorageError = { error ->
                        storageErrors.add(error)
                        assertEquals(CapturePauseReason.STORAGE_FULL, machine.onSystemEvent(
                            RecordingAudioSystemEvent.StorageExhausted,
                        ))
                    },
                    onFrame = { frames += it },
                )

                assertEquals(listOf(file.storageError), storageErrors)
                assertEquals(CaptureCommand.Pause, result)
                assertEquals(CapturePauseReason.STORAGE_FULL, machine.latchedPauseReason)
                assertEquals(RecordingCaptureState.Pausing(CapturePauseReason.STORAGE_FULL), machine.state.value)
                assertEquals(2, source.readCalls)
                assertEquals(0L, source.stopped.count)
                assertEquals(2, decoder.finishCalls)
                assertEquals(block.toList(), decoder.samples)
                assertEquals(block.size * 2L, frames.last().bytes)
                assertTrue(frames.last().checkpoint)
                assertWav(file, block)
                machine.completePause()
                assertEquals(RecordingCaptureState.Paused(CapturePauseReason.STORAGE_FULL), machine.state.value)
            }
        } finally {
            path.delete()
        }
    }
}
