package com.promenar.infinity.voice.mediaimport

import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DesktopExternalAudioDecoderTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun crossPlatformEntrypointDecodesWavViaPureJvmFastPath() = runTest {
        val source = File(tempDir, "desktop_fastpath.wav")
        val target = File(tempDir, "desktop_out.wav")
        writeSyntheticPcm24Wav(
            file = source,
            sampleRateHz = 48_000,
            channels = 2,
            frames = 48_000,
            frequencyHz = 440.0,
            useExtensibleHeader = false,
        )

        val decoder = ExternalAudioDecoder()
        val metadata = decoder.probe(source)
        assertEquals(48_000, metadata.sampleRateHz)
        assertEquals(2, metadata.channelCount)
        assertEquals(1_000L, metadata.durationMs)
        assertFalse(metadata.hasVideoTrack)

        val result = decoder.decodeTo16kMonoWav(source, target)
        assertEquals(16_000L, result.pcmFrames)
        assertEquals(1_000L, result.durationMs)
        val samples = readDecoded16kMonoWavSamples(target)
        assertTrue(normalizedToneEnergyRatio(samples, 16_000, 440.0) > 0.998)
    }

    @Test
    fun mapsStructuredNativeBridgeErrorsAccurately() {
        val dummy = File(tempDir, "video.mp4")
        val cases = mapOf(
            "ERR:NO_AUDIO_TRACK:视频不包含音轨" to ExternalAudioImportError.NO_AUDIO_TRACK,
            "ERR:UNSUPPORTED_FORMAT:不支持的编码" to ExternalAudioImportError.UNSUPPORTED_FORMAT,
            "ERR:CORRUPT_MEDIA:容器索引已损坏" to ExternalAudioImportError.CORRUPT_MEDIA,
            "ERR:CANCELLED:用户取消导入" to ExternalAudioImportError.CANCELLED,
            "ERR:IO_ERROR:磁盘写入失败" to ExternalAudioImportError.IO_ERROR,
        )
        for ((rawMessage, expectedError) in cases) {
            val mapped = MacAudioImportBridge.mapNativeIOException(IOException(rawMessage), dummy)
            assertEquals(expectedError, mapped.error)
            assertFalse(mapped.message.orEmpty().startsWith("ERR:"))
        }
    }

    @Test
    fun macNativeBridgeDecodesAudioAndHandlesCancellationAndCorruptFilesWhenOnAppleSilicon() {
        assumeTrue(MacAudioImportBridge.isAvailable, "仅在 Apple Silicon macOS 且原生库就绪时验证 AVAssetReader JNI")

        val source = File(tempDir, "avfoundation_input.wav")
        val staging = File(tempDir, "avfoundation_output.wav")
        writeSyntheticPcm16WavWithJunkChunk(
            file = source,
            sampleRateHz = 44_100,
            channels = 2,
            frames = 44_100,
            frequencyHz = 440.0,
        )

        val meta = MacAudioImportBridge.probe(source)
        assertEquals(44_100, meta.sampleRateHz)
        assertEquals(2, meta.channelCount)
        assertTrue(kotlin.math.abs(meta.durationMs - 1_000L) <= 25L, "期望时长约 1000ms，实际：${meta.durationMs}")
        assertFalse(meta.hasVideoTrack)

        var progressCalls = 0
        val frames = MacAudioImportBridge.decodeToStagingWav(source, staging) { _, _ ->
            progressCalls++
            false
        }
        assertTrue(progressCalls >= 1)
        assertTrue(frames in 15_900L..16_100L, "AVAssetReader 重采样 1s 音频应接近 16000 帧，实际：$frames")
        val decodedSamples = readDecoded16kMonoWavSamples(staging)
        assertTrue(normalizedToneEnergyRatio(decodedSamples, 16_000, 440.0) > 0.99)

        // 验证主动返回 true 取消时立即中止并映射为 CANCELLED
        val cancelledOut = File(tempDir, "avfoundation_cancelled.wav")
        val cancelErr = assertThrows<ExternalAudioImportException> {
            MacAudioImportBridge.decodeToStagingWav(source, cancelledOut) { _, _ -> true }
        }
        assertEquals(ExternalAudioImportError.CANCELLED, cancelErr.error)

        // 验证损坏的伪造 M4A 文件返回 CORRUPT_MEDIA
        val corruptM4a = File(tempDir, "broken.m4a").apply {
            writeBytes("NOT_AN_ISOBMFF_CONTAINER_PAYLOAD_1234567890".encodeToByteArray())
        }
        val corruptErr = assertThrows<ExternalAudioImportException> {
            MacAudioImportBridge.probe(corruptM4a)
        }
        assertEquals(ExternalAudioImportError.CORRUPT_MEDIA, corruptErr.error)
    }
}
