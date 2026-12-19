package com.promenar.infinity.voice.mediaimport

import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class AndroidExternalAudioDecoderHostTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun androidCrossPlatformEntrypointUsesPureJvmWavFastPathAndRejectsInvalidInputs() = runTest {
        val source = File(tempDir, "android_fastpath_44k.wav")
        val target = File(tempDir, "android_out_16k.wav")
        writeSyntheticPcm16WavWithJunkChunk(
            file = source,
            sampleRateHz = 44_100,
            channels = 2,
            frames = 44_100,
            frequencyHz = 440.0,
        )

        val decoder = ExternalAudioDecoder()
        val metadata = decoder.probe(source)
        assertEquals(44_100, metadata.sampleRateHz)
        assertEquals(2, metadata.channelCount)
        assertEquals(1_000L, metadata.durationMs)
        assertFalse(metadata.hasVideoTrack)

        val result = decoder.decodeTo16kMonoWav(source, target)
        assertEquals(16_000L, result.pcmFrames)
        assertEquals(1_000L, result.durationMs)
        val samples = readDecoded16kMonoWavSamples(target)
        assertTrue(normalizedToneEnergyRatio(samples, 16_000, 440.0) > 0.995)

        val unsupportedFile = File(tempDir, "bad.mkv").apply { writeBytes(ByteArray(32) { 7 }) }
        val unsupportedErr = assertThrows<ExternalAudioImportException> {
            decoder.probe(unsupportedFile)
        }
        assertEquals(ExternalAudioImportError.UNSUPPORTED_FORMAT, unsupportedErr.error)

        val missingErr = assertThrows<ExternalAudioImportException> {
            decoder.decodeTo16kMonoWav(File(tempDir, "missing.mp3"), File(tempDir, "out.wav"))
        }
        assertEquals(ExternalAudioImportError.IO_ERROR, missingErr.error)
    }
}
