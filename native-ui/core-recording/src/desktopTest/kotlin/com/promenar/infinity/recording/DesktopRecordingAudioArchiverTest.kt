package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@EnabledOnOs(OS.MAC)
class DesktopRecordingAudioArchiverTest {
    @TempDir
    lateinit var root: File

    @Test
    fun roundTripM4aInUnicodeDirectory() = runBlocking {
        assumeTrue(System.getProperty("os.arch") in setOf("aarch64", "arm64"))
        val directory = File(root, "中文录音归档").apply { mkdirs() }
        val source = File(directory, "原始录音.wav")
        val archive = File(directory, "归档录音.m4a")
        val decoded = File(directory, "恢复录音.wav")
        val sampleRate = 16_000
        val frames = sampleRate * 2
        writeSineWav(source, frames)

        val archiver = DesktopRecordingAudioArchiver()
        assertTrue(archiver.isAvailable)
        val result = archiver.encodeWavToM4a(source, archive)
        assertTrue(archive.isFile)
        assertTrue(archive.length() > 0 && archive.length() < source.length() * 0.4)
        assertEquals(48_000, result.targetBitrate)
        assertEquals(frames.toLong(), result.pcmFrameCount)
        assertEquals(archive.length(), result.encodedBytes)
        assertEquals(computeRecordingArchiveSha256(archive), result.sha256)
        val probe = archiver.verifyM4a(archive, frames.toLong())
        assertEquals(sampleRate, probe.sampleRate)
        assertEquals(1, probe.channelCount)
        verifyArchiveFrameTolerance(frames.toLong(), probe.estimatedFrameCount)

        val decodedFrames = archiver.decodeM4aToWav(archive, decoded)
        assertEquals(decodedFrames, readValidatedWavPcmFrameCount(decoded))
        verifyArchiveFrameTolerance(frames.toLong(), decodedFrames)
        val bytes = ByteBuffer.wrap(decoded.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("fmt ", bytes.array().decodeToString(12, 16))
        assertEquals("data", bytes.array().decodeToString(36, 40))
        assertEquals(decodedFrames * 2L + 36L, bytes.getInt(4).toLong())
        assertEquals(16, bytes.getInt(16))
        assertEquals(1, bytes.getShort(20).toInt())
        assertEquals(1, bytes.getShort(22).toInt())
        assertEquals(sampleRate, bytes.getInt(24))
        assertEquals(sampleRate * 2, bytes.getInt(28))
        assertEquals(2, bytes.getShort(32).toInt())
        assertEquals(16, bytes.getShort(34).toInt())
        assertEquals(decodedFrames * 2L, bytes.getInt(40).toLong())
        bytes.position(RecordingStore.WAV_HEADER_BYTES.toInt())
        var squaredSum = 0.0
        while (bytes.remaining() >= 2) {
            val sample = bytes.short.toDouble()
            squaredSum += sample * sample
        }
        val rms = sqrt(squaredSum / decodedFrames)
        assertTrue(rms > 1_000.0, "解码后音频应保留明显的正弦波能量，实际 RMS=$rms")
    }

    @Test
    fun archiveCoordinatorKeepsLeasedPcmAndRestoresOnDemand() = runBlocking {
        assumeTrue(System.getProperty("os.arch") in setOf("aarch64", "arm64"))
        var writes = 0
        val store = RecordingStore(File(root, "中文录音事务"), beforeWrite = { writes++ })
        val original = store.newSession("正弦波").copy(phase = RecordingPhase.Finished, audioBytes = 64_000)
        val id = original.id
        val wav = store.audio(id)
        wav.parentFile!!.mkdirs()
        writeSineWav(wav, 32_000)
        store.write(original)
        val coordinator = RecordingAudioArchiveCoordinator(store, DesktopRecordingAudioArchiver())
        val replace = RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION
        val journal = RecordingArchiveJournal(
            sessionId = id,
            audioRevision = original.audio.audioRevision,
            phase = RecordingArchiveJournalPhase.ENCODING,
            policy = replace,
            stagingFileName = store.archiveStaging(id).name,
            startedAtEpochMs = 1L,
        )

        store.writeArchiveJournal(id, journal)
        store.archiveStaging(id).writeText("未完成编码")
        val beforeReconcile = writes
        assertEquals(original, store.restore().single())
        assertEquals(beforeReconcile, writes)
        assertFalse(store.archiveStaging(id).exists())
        assertFalse(store.archiveJournal(id).exists())

        val kept = store.openWavAudioReader(id).use {
            coordinator.archiveSession(original, replace).also {
                assertTrue(wav.isFile)
                assertEquals(RecordingAudioAvailability.PCM_AND_ARCHIVE, it.audio.availability)
            }
        }
        val info = checkNotNull(kept.audio.archive)
        assertTrue(store.envelopeFile(id).isFile)
        store.write(original)
        store.writeArchiveJournal(id, journal.copy(phase = RecordingArchiveJournalPhase.VERIFIED, archiveInfo = info))
        assertEquals(kept, store.restore().single())

        // 模拟释放意图已持久化、但源 PCM 尚未删除时进程退出。
        store.write(kept.copy(audio = kept.audio.copy(
            availability = RecordingAudioAvailability.ARCHIVE_ONLY,
            representationRevision = kept.audio.representationRevision + 1,
        )))
        store.writeArchiveJournal(id, journal.copy(
            phase = RecordingArchiveJournalPhase.RELEASING_PCM,
            stagingFileName = null,
            archiveInfo = info,
        ))
        val recovered = store.restore().single()
        assertTrue(wav.isFile)
        assertEquals(RecordingAudioAvailability.PCM_AND_ARCHIVE, recovered.audio.availability)
        assertFalse(store.archiveJournal(id).exists())

        val released = coordinator.archiveSession(recovered, replace)
        assertEquals(RecordingAudioAvailability.ARCHIVE_ONLY, released.audio.availability)
        assertEquals(info, released.audio.archive)
        assertFalse(wav.exists())
        val afterRelease = writes
        assertEquals(released, store.restore().single())
        assertEquals(afterRelease, writes)

        var restored: RecordingSession? = null
        val provider = coordinator.asResolvingAudioSourceProvider(
            loadSession = { released.takeIf { session -> session.id == it } },
            onSessionRestored = { restored = it },
        )
        provider.open(RecordingAudioRef(id, released.audio.audioRevision)).use { reader ->
            assertEquals(checkNotNull(restored).audioBytes / 2L, reader.descriptor.totalFrames)
            verifyArchiveFrameTolerance(info.pcmFrameCount, reader.descriptor.totalFrames)
            assertTrue(reader.read(ShortArray(1024)) > 0)
        }
        val restoredSession = checkNotNull(restored)
        assertEquals(RecordingAudioAvailability.PCM_AND_ARCHIVE, restoredSession.audio.availability)
        assertTrue(restoredSession.audio.restoredFromLossyArchive)
        assertEquals(released.audio.representationRevision + 1, restoredSession.audio.representationRevision)
        assertFalse(store.restoreStaging(id).exists())
        assertFalse(store.archiveJournal(id).exists())

        // 模拟恢复文件已原子替换、但元数据尚未提交时进程退出。
        store.write(released)
        store.writeArchiveJournal(id, journal.copy(
            phase = RecordingArchiveJournalPhase.RESTORING_PCM,
            stagingFileName = store.restoreStaging(id).name,
            archiveInfo = info,
        ))
        assertEquals(restoredSession, store.restore().single())
        assertFalse(store.archiveJournal(id).exists())
    }

    private fun writeSineWav(target: File, frames: Int) {
        val pcm = ByteBuffer.allocate(frames * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) { index ->
            pcm.putShort((12_000 * sin(2 * PI * 440 * index / 16_000)).toInt().toShort())
        }
        RandomAccessFile(target, "rw").use { wav ->
            RecordingStore.updateWavHeader(wav, pcm.capacity().toLong())
            wav.seek(RecordingStore.WAV_HEADER_BYTES)
            wav.write(pcm.array())
        }
    }
}
