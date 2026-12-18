package com.promenar.infinity.recording

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File

class RecordingAudioArchiverContractTest {
    @TempDir
    lateinit var root: File

    @Test
    fun encodeOptionsDefaultToRecordingFormat() {
        val options = RecordingArchiveEncodeOptions()
        assertEquals(48_000, options.targetBitrate)
        assertEquals(16_000, options.sampleRate)
        assertEquals(1, options.channelCount)
        assertEquals(1, RecordingArchiveEncodeOptions.VERIFICATION_VERSION)
        assertEquals(2, RecordingArchiveEncodeOptions(channelCount = 2).channelCount)
        assertEquals(1, RecordingArchiveEncodeResult(1L, "hash", 1L, 48_000).verificationVersion)
    }

    @Test
    fun encodeOptionsRejectInvalidParameters() {
        assertThrows<IllegalArgumentException> { RecordingArchiveEncodeOptions(targetBitrate = 0) }
        assertThrows<IllegalArgumentException> { RecordingArchiveEncodeOptions(targetBitrate = -1) }
        assertThrows<IllegalArgumentException> { RecordingArchiveEncodeOptions(sampleRate = 0) }
        assertThrows<IllegalArgumentException> { RecordingArchiveEncodeOptions(sampleRate = -1) }
        assertThrows<IllegalArgumentException> { RecordingArchiveEncodeOptions(channelCount = 0) }
        assertThrows<IllegalArgumentException> { RecordingArchiveEncodeOptions(channelCount = 3) }
    }

    @Test
    fun frameToleranceAcceptsEmptyAndInclusiveBoundaries() {
        verifyArchiveFrameTolerance(0L, 0L)
        verifyArchiveFrameTolerance(16_000L, 8_000L)
        verifyArchiveFrameTolerance(16_000L, 24_000L)
        verifyArchiveFrameTolerance(8_192L, 4_096L, sampleRate = 8_000)
        verifyArchiveFrameTolerance(48_000L, 72_000L, sampleRate = 48_000)
    }

    @Test
    fun frameToleranceRejectsMissingUnexpectedAndOutOfRangeFrames() {
        assertThrows<IllegalStateException> { verifyArchiveFrameTolerance(0L, 1L) }
        assertThrows<IllegalStateException> { verifyArchiveFrameTolerance(1L, 0L) }
        assertThrows<IllegalStateException> { verifyArchiveFrameTolerance(16_000L, 7_999L) }
        assertThrows<IllegalStateException> { verifyArchiveFrameTolerance(16_000L, 24_001L) }
        assertThrows<IllegalStateException> { verifyArchiveFrameTolerance(8_192L, 4_095L, sampleRate = 8_000) }
        assertThrows<IllegalStateException> { verifyArchiveFrameTolerance(-1L, 0L) }
        assertThrows<IllegalStateException> { verifyArchiveFrameTolerance(0L, -1L) }
    }

    @Test
    fun readsFrameCountFromValidRecordingWav() {
        val wav = File(root, "audio.wav")
        writeTestRecordingWav(wav, shortArrayOf(Short.MIN_VALUE, 0, Short.MAX_VALUE))
        assertEquals(3L, readValidatedWavPcmFrameCount(wav))
        writeTestRecordingWav(wav, ShortArray(0))
        assertEquals(0L, readValidatedWavPcmFrameCount(wav))
    }

    @Test
    fun rejectsInvalidWavFiles() {
        val wav = File(root, "audio.wav")
        assertThrows<IllegalArgumentException> { readValidatedWavPcmFrameCount(wav) }
        wav.writeBytes(ByteArray(43))
        assertThrows<IllegalArgumentException> { readValidatedWavPcmFrameCount(wav) }
        wav.writeBytes(ByteArray(44))
        assertThrows<IllegalArgumentException> { readValidatedWavPcmFrameCount(wav) }
        writeTestRecordingWav(wav, shortArrayOf(1))
        val wrongWave = wav.readBytes().apply { this[8] = 'X'.code.toByte() }
        wav.writeBytes(wrongWave)
        assertThrows<IllegalArgumentException> { readValidatedWavPcmFrameCount(wav) }
        writeTestRecordingWav(wav, shortArrayOf(1))
        wav.appendBytes(byteArrayOf(0))
        assertThrows<IllegalArgumentException> { readValidatedWavPcmFrameCount(wav) }
    }

    @Test
    fun archiveHashIsDeterministicAndContentDependent() {
        val archive = File(root, "audio.m4a").apply { writeText("abc") }
        val hash = computeRecordingArchiveSha256(archive)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash)
        assertEquals(hash, computeRecordingArchiveSha256(archive))
        archive.appendText("d")
        assertNotEquals(hash, computeRecordingArchiveSha256(archive))
    }

    @Test
    fun unsupportedArchiverRejectsAllOperations() {
        val archiver: RecordingAudioArchiver = UnsupportedRecordingAudioArchiver
        val wav = File(root, "audio.wav")
        val archive = File(root, "audio.m4a")
        assertFalse(archiver.isAvailable)
        val encode = assertThrows<UnsupportedOperationException> {
            runBlocking { archiver.encodeWavToM4a(wav, archive) }
        }
        val verify = assertThrows<UnsupportedOperationException> {
            runBlocking { archiver.verifyM4a(archive, 1L) }
        }
        val decode = assertThrows<UnsupportedOperationException> {
            runBlocking { archiver.decodeM4aToWav(archive, wav) }
        }
        listOf(encode, verify, decode).forEach {
            assertEquals("当前平台不支持 M4A 音频归档", it.message)
        }
        assertFalse(wav.exists())
        assertFalse(archive.exists())
    }
}
