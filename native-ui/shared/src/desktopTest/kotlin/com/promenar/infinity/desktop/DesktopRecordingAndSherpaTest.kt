package com.promenar.infinity.desktop

import com.promenar.infinity.recording.CaptureCommand
import com.promenar.infinity.recording.DesktopAudioCaptureSource
import com.promenar.infinity.recording.DesktopSherpaRuntime
import com.promenar.infinity.recording.RecordingAudioSource
import com.promenar.infinity.recording.RecordingDecoder
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingRecognition
import com.promenar.infinity.recording.RecordingSegment
import com.promenar.infinity.recording.RecordingSpeaker
import com.promenar.infinity.recording.RecordingSpeechBoundary
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingVoicePerson
import com.promenar.infinity.recording.RecordingVoiceSample
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.RecordingWaveformSampler
import com.promenar.infinity.recording.RecordingWaveformSamples
import com.promenar.infinity.recording.recordPcmAudio
import com.promenar.infinity.recording.recordingCosine
import com.promenar.infinity.recording.sanitizeSenseVoiceOutput
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopRecordingAndSherpaTest {
    @TempDir lateinit var directory: Path

    @Test
    @EnabledOnOs(OS.MAC)
    fun `加载 macOS arm64 原生库并构造 Sherpa Java 配置`() {
        assumeTrue(System.getProperty("os.arch") in setOf("aarch64", "arm64"))
        val runtime = DesktopSherpaRuntime.verifyNativeBindings()
        assertEquals("osx-aarch64", runtime.platform)
        assertEquals(listOf("libonnxruntime.dylib", "libsherpa-onnx-jni.dylib"), runtime.nativeLibraries)
    }

    @Test
    fun `麦克风枚举可在没有输入设备时执行`() {
        DesktopAudioCaptureSource.listInputDevices()
    }

    @Test
    fun `合成录音穿过语音边界 波形 WAV 与持久化`() = runBlocking<Unit> {
        val root = directory.toFile()
        val store = RecordingStore(root.resolve("recordings"))
        val active = store.newSession("合成录音")
        store.beginCapture(null, active)

        val hotwords = listOf(RecordingHotword("infinity", "Infinity Deck", "无限牌组"))
        val hotwordFile = root.resolve(RecordingHotwordStore.FILE_NAME)
        RecordingHotwordStore(hotwordFile).write(hotwords)
        val restoredHotwords = RecordingHotwordStore(hotwordFile).read()
        assertEquals(hotwords, restoredHotwords)

        // 短语段（< 4s）需超过约 2.0s 静音才触发自适应端点切段：0.2s 语音 + 2.3s 静音 = 40,000 样本。
        val pcm = ShortArray(40_000) { index ->
            if (index >= 3_200) 0 else (2_048 * sin(2 * PI * 440 * index / 16_000)).toInt().toShort()
        }
        val source = SyntheticSource(pcm)
        val decoder = SyntheticDecoder(restoredHotwords)
        val segments = mutableListOf<RecordingSegment>()
        var waveform = RecordingWaveformSamples()
        var audioBytes = 0L
        val wav = store.audio(active.id)
        RandomAccessFile(wav, "rw").use { file ->
            assertEquals(CaptureCommand.Finish, recordPcmAudio(
                source = source,
                file = file,
                initialBytes = 0,
                maxBytes = pcm.size * 2L,
                command = { CaptureCommand.Continue },
                withDecoder = { run -> run(decoder) },
                waveform = RecordingWaveformSampler(waveform) { waveform = it },
            ) { frame ->
                audioBytes = frame.bytes
                frame.segment?.let(segments::add)
            })
        }
        assertTrue(source.stopped)
        assertTrue(decoder.sawOnset && decoder.sawEndpoint)
        assertEquals(pcm.size * 2L, audioBytes)
        assertEquals(25L, waveform.sequence)
        assertTrue(waveform.levels.first() > 0 && waveform.levels.last() == 0f)
        assertEquals(listOf("Infinity Deck"), segments.map { it.text })
        assertWav(wav.readBytes(), pcm.size * 2)
        assertTrue(store.playbackEnvelope(active.id, audioBytes).any { it > 0 })

        val voiceFile = root.resolve(RecordingVoiceStore.FILE_NAME)
        val voice = RecordingVoicePerson(name = "录音者", samples = listOf(
            RecordingVoiceSample(source = active.title, durationMs = 1_200, embedding = List(192) { 0.1f }),
        ))
        RecordingVoiceStore(voiceFile).write(listOf(voice))
        val restoredVoice = RecordingVoiceStore(voiceFile).read().single()
        assertEquals(voice, restoredVoice)
        assertEquals(1f, recordingCosine(voice.samples.single().embedding, restoredVoice.samples.single().embedding))
        val finished = active.copy(
            phase = RecordingPhase.Finished,
            audioBytes = audioBytes,
            segments = segments.map { it.copy(speakerId = 0) },
            speakers = listOf(RecordingSpeaker(0, restoredVoice.name, restoredVoice.id, 1f)),
        )
        store.write(finished)
        store.clearCapture(active.id)
        assertEquals(finished, RecordingStore(root.resolve("recordings")).restore().single())
    }

    @Test
    fun `旧版 Android 原子文件优先恢复备份`() = runBlocking<Unit> {
        val root = directory.toFile()
        val store = RecordingStore(root.resolve("recordings"))
        val recording = store.newSession("历史录音").copy(phase = RecordingPhase.Finished)
        store.write(recording)
        val transcript = store.audio(recording.id).resolveSibling("transcript.json")
        val voiceFile = root.resolve(RecordingVoiceStore.FILE_NAME)
        val voice = RecordingVoicePerson(name = "历史声纹")
        RecordingVoiceStore(voiceFile).write(listOf(voice))
        for (file in listOf(transcript, voiceFile)) {
            Files.move(file.toPath(), file.resolveSibling(file.name + ".bak").toPath())
            file.writeText("损坏的主文件")
            file.resolveSibling(file.name + ".new").writeText("未提交数据")
        }

        assertEquals(recording, store.restore().single())
        assertEquals(voice, RecordingVoiceStore(voiceFile).read().single())
        assertTrue(listOf(transcript, voiceFile).all {
            !it.resolveSibling(it.name + ".bak").exists() && !it.resolveSibling(it.name + ".new").exists()
        })
    }

    @Test
    fun `SenseVoice 清除控制标签并替换热词`() {
        val hotwords = listOf(RecordingHotword("infinity", "Infinity Deck", "无限牌组"))
        assertEquals("Infinity Deck", sanitizeSenseVoiceOutput("<|zh|><|Speech|>无限牌组<|itn|>", hotwords))
        assertNull(sanitizeSenseVoiceOutput("<|zh|>  <|Speech|>", hotwords))
    }

    private fun assertWav(wav: ByteArray, audioBytes: Int) {
        val header = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", wav.decodeToString(0, 4))
        assertEquals(audioBytes + 36, header.getInt(4))
        assertEquals("WAVEfmt ", wav.decodeToString(8, 16))
        assertEquals(1, header.getShort(20).toInt())
        assertEquals(1, header.getShort(22).toInt())
        assertEquals(16_000, header.getInt(24))
        assertEquals(32_000, header.getInt(28))
        assertEquals(16, header.getShort(34).toInt())
        assertEquals("data", wav.decodeToString(36, 40))
        assertEquals(audioBytes, header.getInt(40))
        assertEquals(audioBytes + 44, wav.size)
    }

    private class SyntheticSource(private val samples: ShortArray) : RecordingAudioSource {
        private var position = 0
        var stopped = false
            private set

        override fun start() = Unit

        override fun read(buffer: ShortArray): Int {
            val end = minOf(samples.size, position + buffer.size)
            samples.copyInto(buffer, 0, position, end)
            return (end - position).also { position = end }
        }

        override fun stop() { stopped = true }
    }

    private class SyntheticDecoder(private val hotwords: List<RecordingHotword>) : RecordingDecoder {
        private val boundary = RecordingSpeechBoundary { samples -> if (samples.any { abs(it) > 0.02f }) 1f else 0f }
        private var heardTone = false
        var sawOnset = false
            private set
        var sawEndpoint = false
            private set

        override fun speechWindow(pcm: ShortArray) = boundary.accept(pcm).also {
            if (it.onset != null) sawOnset = true
            if (it.end != null) sawEndpoint = true
        }

        override fun accept(pcm: ShortArray): RecordingRecognition {
            heardTone = heardTone || pcm.any { it.toInt() != 0 }
            return RecordingRecognition(finish())
        }

        override fun reset() { heardTone = false }

        override fun finish(): String =
            if (heardTone) sanitizeSenseVoiceOutput("<|zh|>无限牌组", hotwords).orEmpty() else ""
    }
}
