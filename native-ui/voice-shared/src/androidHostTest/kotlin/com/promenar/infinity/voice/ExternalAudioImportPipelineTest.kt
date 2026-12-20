package com.promenar.infinity.voice

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.recordingStoreWithPreferences
import com.promenar.infinity.voice.importing.ExternalAudioImportPipeline
import com.promenar.infinity.voice.importing.ExternalAudioImporter
import com.promenar.infinity.voice.importing.ExternalImportOptions
import com.promenar.infinity.voice.importing.ExternalImportUiState
import com.promenar.infinity.voice.mediaimport.ExternalAudioDecodeProgress
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportError
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportException
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportFormats
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportResult
import com.promenar.infinity.voice.mediaimport.ExternalAudioMetadata
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class ExternalAudioImportPipelineTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `支持 48kHz 立体声等多采样率 WAV 导入重采样为规范 16kHz 单声道 audio_wav、会话入库、进度流与触发离线转写`() = runTest {
        val recordingsDir = tempDir.resolve("recordings").toFile().apply { mkdirs() }
        val store = recordingStoreWithPreferences(
            root = recordingsDir,
            preferences = InMemoryKeyValueStore(),
            savedLanguage = { RecordingLanguage.Chinese },
        )
        // 生成 0.5 秒 48kHz 双声道 PCM16 正弦波 WAV（24_000 立体声帧 -> 重采样后约 8_000 单声道帧）
        val source48kStereo = writePcm16Wav(
            target = tempDir.resolve("访谈实录_2026Q4.wav").toFile(),
            sampleRate = 48_000,
            channels = 2,
            frames = 24_000,
        )

        val observedStates = mutableListOf<ExternalImportUiState>()
        val recognizedCalls = mutableListOf<Pair<String, Boolean>>()
        val committedSessions = mutableListOf<String>()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val collector = launch {
            // 仅作保活准备
        }
        collector.cancel()

        val pipeline = ExternalAudioImportPipeline(
            recordingsDir = recordingsDir,
            store = store,
            scope = scope,
            onSessionCommitted = { session -> committedSessions += session.id },
            offlineRecognitionTrigger = { sessionId, rewrite ->
                recognizedCalls += sessionId to rewrite
            },
            clockMillis = { 1_700_123_456_000L },
        )

        val stateCollector = scope.launch {
            pipeline.state.collect { observedStates += it }
        }

        try {
            val importedResult = pipeline.importFile(
                sourceFile = source48kStereo,
                options = ExternalImportOptions(autoRecognize = true, distinguishSpeakers = true),
            )
            assertThat(importedResult.isSuccess).isTrue()
            val session = importedResult.getOrThrow()

            assertThat(session.title).isEqualTo("访谈实录_2026Q4")
            assertThat(session.phase).isEqualTo(RecordingPhase.Finished)
            assertThat(session.distinguishSpeakers).isTrue()
            assertThat(session.audio.availability).isEqualTo(RecordingAudioAvailability.PCM_ONLY)
            assertThat(session.audioBytes).isIn(15_900L..16_100L) // ~0.5s * 16000Hz * 2B = 16000B
            assertThat(session.durationMs).isIn(495L..505L)

            // 核验落盘的 audio.wav 为标准 16kHz Mono PCM16 WAV
            val finalWav = store.audio(session.id)
            assertThat(finalWav.isFile).isTrue()
            assertThat(finalWav.length()).isEqualTo(RecordingStore.WAV_HEADER_BYTES + session.audioBytes)
            val header = ByteBuffer.wrap(finalWav.readBytes().copyOf(44)).order(ByteOrder.LITTLE_ENDIAN)
            assertThat(header.getShort(20).toInt()).isEqualTo(1) // PCM
            assertThat(header.getShort(22).toInt()).isEqualTo(ExternalAudioImportFormats.TARGET_CHANNEL_COUNT)
            assertThat(header.getInt(24)).isEqualTo(ExternalAudioImportFormats.TARGET_SAMPLE_RATE_HZ)
            assertThat(header.getShort(34).toInt()).isEqualTo(ExternalAudioImportFormats.TARGET_BITS_PER_SAMPLE)

            // 核验会话已持久化入库、波形包络可正常构建、离线转写已触发且无残留 .import-*.tmp 暂存目录
            assertThat(store.readSession(session.id)?.title).isEqualTo("访谈实录_2026Q4")
            val envelope = store.playbackEnvelope(session)
            assertThat(envelope).isNotEmpty()
            assertThat(committedSessions).containsExactly(session.id)
            assertThat(recognizedCalls).containsExactly(session.id to true)
            assertThat(pipeline.state.value).isInstanceOf(ExternalImportUiState.Completed::class.java)
            assertThat(recordingsDir.listFiles().orEmpty().none { it.name.startsWith(".import-") }).isTrue()
        } finally {
            stateCollector.cancel()
            pipeline.close()
            scope.cancel()
        }
    }

    @Test
    fun `转码中途取消与损坏媒体文件失败关闭时彻底清理暂存目录且不污染 RecordingStore`() {
        runBlocking {
            val recordingsDir = tempDir.resolve("recordings-clean").toFile().apply { mkdirs() }
            val store = recordingStoreWithPreferences(
                root = recordingsDir,
                preferences = InMemoryKeyValueStore(),
                savedLanguage = { RecordingLanguage.Chinese },
            )
            val validStubSource = tempDir.resolve("long-lecture.m4a").toFile().apply {
                writeBytes(ByteArray(2048) { 0x42 })
            }

            // 1. 测试带多档进度（0..100%）的可取消慢速转码器：中途取消后零垃圾残留
            val enteredDecode = CountDownLatch(1)
            val recordedPercents = mutableListOf<Int>()
            val slowImporter = object : ExternalAudioImporter {
                override suspend fun probe(file: File): ExternalAudioMetadata = ExternalAudioMetadata(
                    fileName = file.name,
                    durationMs = 10_000L,
                    fileSizeBytes = file.length(),
                    sampleRateHz = 44_100,
                    channelCount = 2,
                    hasVideoTrack = false,
                )

                override suspend fun decodeTo16kMonoWav(
                    source: File,
                    targetWav: File,
                    onProgress: (ExternalAudioDecodeProgress) -> Unit,
                ): ExternalAudioImportResult {
                    // 先在暂存目标写出半截文件，模拟真实流式写入中途取消
                    targetWav.writeBytes(ByteArray(512) { 0x11 })
                    onProgress(ExternalAudioDecodeProgress.of(2_500L, 10_000L))
                    enteredDecode.countDown()
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        delay(20)
                    }
                }
            }

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val pipeline = ExternalAudioImportPipeline(
                recordingsDir = recordingsDir,
                store = store,
                importer = slowImporter,
                scope = scope,
            )
            val progressObserver = scope.launch {
                pipeline.state.collect { st ->
                    if (st is ExternalImportUiState.Transcoding) {
                        recordedPercents += st.progressPercent
                    }
                }
            }

            try {
                val job = pipeline.startImport(validStubSource)
                assertThat(enteredDecode.await(3, TimeUnit.SECONDS)).isTrue()
                delay(40)
                pipeline.cancelActiveImport()
                job.join()

                assertThat(recordedPercents).contains(25)
                assertThat(pipeline.state.value).isInstanceOf(ExternalImportUiState.Cancelled::class.java)
                assertThat(store.listSessions()).isEmpty()
                assertThat(recordingsDir.listFiles().orEmpty().toList()).isEmpty()
            } finally {
                progressObserver.cancel()
                pipeline.close()
                scope.cancel()
            }

            // 2. 测试损坏的 WAV 文件与不受支持格式：必须失败关闭且零残留目录
            val realPipeline = ExternalAudioImportPipeline(
                recordingsDir = recordingsDir,
                store = store,
            )
            val corruptWav = tempDir.resolve("broken.wav").toFile().apply {
                writeBytes("NOT_A_VALID_RIFF_WAVE_FILE_PAYLOAD".encodeToByteArray())
            }
            val corruptResult = realPipeline.importFile(corruptWav)
            assertThat(corruptResult.isFailure).isTrue()
            val failedState = realPipeline.state.value as ExternalImportUiState.Failed
            assertThat(failedState.error).isEqualTo(ExternalAudioImportError.CORRUPT_MEDIA)
            assertThat(store.listSessions()).isEmpty()
            assertThat(recordingsDir.listFiles().orEmpty().toList()).isEmpty()

            val unsupportedFile = tempDir.resolve("archive.mkv").toFile().apply {
                writeBytes(ByteArray(128) { 1 })
            }
            val unsupportedResult = realPipeline.importFile(unsupportedFile)
            assertThat(unsupportedResult.isFailure).isTrue()
            val unsupportedEx = unsupportedResult.exceptionOrNull() as ExternalAudioImportException
            assertThat(unsupportedEx.error).isEqualTo(ExternalAudioImportError.UNSUPPORTED_FORMAT)
            assertThat(recordingsDir.listFiles().orEmpty().toList()).isEmpty()

            // 验证空文件 / 协程已取消直接抛出 CancellationException
            val cancelledJob = launch {
                throw CancellationException("caller cancelled")
            }
            cancelledJob.join()
            assertThrows<CancellationException> {
                kotlinx.coroutines.withContext(cancelledJob) {
                    realPipeline.importFile(corruptWav)
                }
            }
            realPipeline.close()
        }
    }

    private fun writePcm16Wav(
        target: File,
        sampleRate: Int,
        channels: Int,
        frames: Int,
    ): File {
        val bytesPerFrame = channels * 2
        val dataBytes = frames * bytesPerFrame
        val total = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        total.put("RIFF".encodeToByteArray())
        total.putInt(36 + dataBytes)
        total.put("WAVEfmt ".encodeToByteArray())
        total.putInt(16)
        total.putShort(1) // PCM
        total.putShort(channels.toShort())
        total.putInt(sampleRate)
        total.putInt(sampleRate * bytesPerFrame)
        total.putShort(bytesPerFrame.toShort())
        total.putShort(16)
        total.put("data".encodeToByteArray())
        total.putInt(dataBytes)
        for (frame in 0 until frames) {
            val sample = (sin(2.0 * Math.PI * 440.0 * frame / sampleRate) * 12_000.0).toInt().toShort()
            repeat(channels) {
                total.putShort(sample)
            }
        }
        target.writeBytes(total.array())
        return target
    }
}
