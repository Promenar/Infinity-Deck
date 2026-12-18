package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingArchiveInfo
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import com.promenar.infinity.recording.contracts.RecordingAudioLeaseManager
import com.promenar.infinity.recording.contracts.RecordingAudioMetadata
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.FileNotFoundException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

class RecordingAudioContractsAndReaderTest {
    @TempDir
    lateinit var root: File

    @Test
    fun legacySessionDefaultsAndNewMetadataRoundTrip() {
        val old = """{"id":"legacy","createdAt":1,"title":"录音","audioBytes":32001}"""
        val session = decodeRecordingSession(old)
        assertEquals(RecordingAudioMetadata(), session.audio)
        assertEquals(32_001L, session.audioBytes)
        assertEquals(1_000L, session.durationMs)
        val updated = session.copy(audio = RecordingAudioMetadata(
            audioRevision = 2,
            representationRevision = 3,
            availability = RecordingAudioAvailability.PCM_AND_ARCHIVE,
            archive = RecordingArchiveInfo(RecordingAudioFormat.M4A_AAC_LC, 2, 16_000, 1_234, "a".repeat(64), 10, 64_000, 1),
            restoredFromLossyArchive = true,
        ))
        assertEquals(updated, decodeRecordingSession(Json.encodeToString(updated)))
        assertEquals(session.durationMs, updated.durationMs)
        assertEquals(2, RecordingAudioFormatSpec().bytesPerFrame)
        assertEquals(4, RecordingAudioFormatSpec(channelCount = 2).bytesPerFrame)
        assertEquals("microphone", RecordingAudioRef("legacy").trackId)
    }

    @Test
    fun frameRangeRejectsNegativeAndOverflowingCoordinates() {
        assertEquals(7L, AudioFrameRange(3, 4).endFrame)
        assertEquals(Long.MAX_VALUE, AudioFrameRange(Long.MAX_VALUE - 1, 1).endFrame)
        assertEquals(Long.MAX_VALUE, AudioFrameRange(Long.MAX_VALUE, 0).endFrame)
        assertThrows<IllegalArgumentException> { AudioFrameRange(-1, 1) }
        assertThrows<IllegalArgumentException> { AudioFrameRange(0, -1) }
        assertThrows<IllegalArgumentException> { AudioFrameRange(Long.MAX_VALUE, 1) }
    }

    @Test
    fun readsEntireTrackAcrossBufferBoundariesAndInSmallBlocks() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val session = store.newSession("录音")
        val samples = ShortArray(20_003) { (it * 73 - 32_768).toShort() }
        writeTestRecordingWav(store.audio(session.id), samples)
        val ref = RecordingAudioRef(session.id, 7)
        store.asWavAudioSourceProvider().open(ref).use { reader ->
            assertEquals(ref, reader.descriptor.ref)
            assertEquals(RecordingAudioFormatSpec(), reader.descriptor.format)
            assertEquals(samples.size.toLong(), reader.descriptor.totalFrames)
            val all = ShortArray(samples.size)
            assertEquals(samples.size, reader.read(all))
            assertArrayEquals(samples, all)
            assertEquals(samples.size.toLong(), reader.positionFrames)
            assertEquals(0, reader.read(ShortArray(1)))
            reader.seekTo(8193L)
            val middle = ShortArray(137)
            assertEquals(middle.size, reader.read(middle))
            assertArrayEquals(samples.copyOfRange(8193, 8193 + middle.size), middle)
            reader.seekTo(0)
            val blocks = ShortArray(samples.size)
            var offset = 0
            while (offset < blocks.size) {
                val count = minOf(257, blocks.size - offset)
                assertEquals(count, reader.read(blocks, offset, count))
                offset += count
            }
            assertArrayEquals(samples, blocks)
        }
        assertFalse(store.audioLeases.hasActiveReadLeases(session.id))
    }

    @Test
    fun subrangeUsesAbsoluteSeekAndStopsAtItsEnd() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val id = store.newSession("录音").id
        val samples = shortArrayOf(Short.MIN_VALUE, -257, -1, 0, 256, Short.MAX_VALUE)
        writeTestRecordingWav(store.audio(id), samples)
        val reader = store.openWavAudioReader(id, 9, AudioFrameRange(1, 4))
        try {
            assertEquals(6L, reader.descriptor.totalFrames)
            assertEquals(1L, reader.positionFrames)
            val buffer = ShortArray(6) { 42 }
            assertEquals(4, reader.read(buffer, 1, 5))
            assertArrayEquals(shortArrayOf(42, -257, -1, 0, 256, 42), buffer)
            assertEquals(5L, reader.positionFrames)
            assertEquals(0, reader.read(buffer))
            reader.seekTo(3)
            assertEquals(3L, reader.positionFrames)
            assertEquals(0, reader.read(buffer, buffer.size, 0))
            assertEquals(2, reader.read(buffer))
            assertArrayEquals(shortArrayOf(0, 256, -1, 0, 256, 42), buffer)
            reader.seekTo(5)
            assertEquals(0, reader.read(buffer))
            assertEquals(1, store.audioLeases.activeReadLeaseCount(id))
        } finally {
            reader.close()
            reader.close()
        }
        assertEquals(0, store.audioLeases.activeReadLeaseCount(id))
        store.openWavAudioReader(id, range = AudioFrameRange(6, 0)).use {
            assertEquals(6L, it.positionFrames)
            assertEquals(0, it.read(ShortArray(1)))
        }
    }

    @Test
    fun invalidRangesAndReadArgumentsDoNotLeakLeases() {
        val store = RecordingStore(root)
        val id = store.newSession("录音").id
        assertThrows<FileNotFoundException> { store.openWavAudioReader(id) }
        assertEquals(0, store.audioLeases.activeReadLeaseCount(id))
        writeTestRecordingWav(store.audio(id), shortArrayOf(1, 2, 3))
        assertThrows<IllegalArgumentException> { store.openWavAudioReader(id, range = AudioFrameRange(2, 2)) }
        assertThrows<IllegalArgumentException> { store.openWavAudioReader(id, range = AudioFrameRange(Long.MAX_VALUE, 0)) }
        assertEquals(0, store.audioLeases.activeReadLeaseCount(id))
        store.openWavAudioReader(id, range = AudioFrameRange(1, 1)).use { reader ->
            assertThrows<IllegalArgumentException> { runBlocking { reader.seekTo(-1) } }
            assertThrows<IllegalArgumentException> { runBlocking { reader.seekTo(0) } }
            assertThrows<IllegalArgumentException> { runBlocking { reader.seekTo(3) } }
            assertThrows<IllegalArgumentException> { runBlocking { reader.read(ShortArray(2), -1, 1) } }
            assertThrows<IllegalArgumentException> { runBlocking { reader.read(ShortArray(2), 0, -1) } }
            assertThrows<IllegalArgumentException> { runBlocking { reader.read(ShortArray(2), 1, Int.MAX_VALUE) } }
            assertThrows<IllegalArgumentException> { runBlocking { reader.read(ShortArray(2), 3, 0) } }
            assertEquals(1L, reader.positionFrames)
        }
        assertFalse(store.audioLeases.hasActiveReadLeases(id))
    }

    @Test
    fun emptyWavAndTruncatedHeaderHandleLeaseLifetime() = runBlocking<Unit> {
        val store = RecordingStore(root)
        val id = store.newSession("录音").id
        writeTestRecordingWav(store.audio(id), ShortArray(0))
        store.openWavAudioReader(id).use { reader ->
            assertEquals(0L, reader.descriptor.totalFrames)
            assertEquals(0L, reader.positionFrames)
            reader.seekTo(0)
            assertEquals(0, reader.read(ShortArray(1)))
        }
        store.audio(id).writeBytes(ByteArray(43))
        assertThrows<IllegalArgumentException> { store.openWavAudioReader(id) }
        assertFalse(store.audioLeases.hasActiveReadLeases(id))
    }

    @Test
    fun concurrentLeasesCountAllRevisionsAndCloseIdempotently() = runBlocking<Unit> {
        val manager = RecordingAudioLeaseManager()
        val other = manager.acquireReadLease("other", 0)
        val leases = withContext(Dispatchers.Default) {
            List(64) { revision -> async { manager.acquireReadLease("session", revision.toLong()) } }.awaitAll()
        }
        assertTrue(manager.hasActiveReadLeases("session"))
        assertEquals(64, manager.activeReadLeaseCount("session"))
        withContext(Dispatchers.Default) {
            (leases.take(32) + leases.take(32)).map { lease -> async { lease.close() } }.awaitAll()
        }
        assertEquals(32, manager.activeReadLeaseCount("session"))
        withContext(Dispatchers.Default) {
            leases.map { lease -> async { lease.close() } }.awaitAll()
        }
        assertFalse(manager.hasActiveReadLeases("session"))
        assertEquals(1, manager.activeReadLeaseCount("other"))
        other.close()
        other.close()
        assertEquals(0, manager.activeReadLeaseCount("other"))
    }

    @Test
    fun archivePathsAndPolicyDefaults() {
        val store = RecordingStore(root)
        val id = store.newSession("录音").id
        assertEquals(File(root, "$id/audio.m4a"), store.archiveAudio(id))
        assertEquals(File(root, "$id/archive.json"), store.archiveJournal(id))
        assertEquals(File(root, "$id/envelope.json"), store.envelopeFile(id))
        assertEquals(RecordingArchivePolicy.KEEP_PCM, store.archivePolicy)
        store.archivePolicy = RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION
        assertEquals(RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION, store.archivePolicy)
    }
}

internal fun writeTestRecordingWav(path: File, samples: ShortArray) {
    path.parentFile!!.mkdirs()
    val pcm = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    samples.forEach { pcm.putShort(it) }
    RandomAccessFile(path, "rw").use { file ->
        file.setLength(RecordingStore.WAV_HEADER_BYTES + samples.size * 2L)
        RecordingStore.updateWavHeader(file, samples.size * 2L)
        file.seek(RecordingStore.WAV_HEADER_BYTES)
        file.write(pcm.array())
    }
}
