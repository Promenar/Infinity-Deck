package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.RecordingArchiveInfo
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class RecordingArchiveCoordinatorTest {
    @TempDir
    lateinit var root: File

    private lateinit var store: RecordingStore
    private lateinit var archiver: FakeRecordingAudioArchiver
    private lateinit var coordinator: RecordingAudioArchiveCoordinator
    private var metadataWrites = 0
    private val samples = ShortArray(3_203) { (it * 73 - 32_768).toShort() }
    private val archiveTime = 1_800_000_000_000L

    @BeforeEach
    fun setUp() {
        metadataWrites = 0
        store = RecordingStore(root, beforeWrite = { metadataWrites++ })
        archiver = FakeRecordingAudioArchiver()
        coordinator = RecordingAudioArchiveCoordinator(store, archiver, clock = { archiveTime })
    }

    @Test
    fun defaultPolicyKeepsPcmAndDoesNotEncodeSameRevisionTwice() = runBlocking<Unit> {
        val original = createSession()
        val id = original.id
        val wavBytes = store.audio(id).readBytes()
        assertEquals(RecordingArchivePolicy.KEEP_PCM, store.archivePolicy)

        val archived = coordinator.archiveSession(original)
        assertEquals(
            original.copy(audio = original.audio.copy(
                availability = RecordingAudioAvailability.PCM_AND_ARCHIVE,
                archive = expectedArchiveInfo(original),
                representationRevision = original.audio.representationRevision + 1,
            )),
            archived,
        )
        assertEquals(archived, store.readSession(id))
        assertTrue(store.archiveAudio(id).isFile)
        assertTrue(store.envelopeFile(id).isFile)
        assertArrayEquals(wavBytes, store.audio(id).readBytes())
        assertEquals(1, archiver.encodeCalls)
        assertEquals(listOf("audio.m4a.part"), archiver.verifiedFiles)
        assertTrue(requireNotNull(archived.audio.archive).sha256.matches(Regex("[0-9a-f]{64}")))
        assertEnvelopeCached(archived)
        assertTransactionFilesCleared(id)

        val files = snapshotFiles(id)
        val writes = metadataWrites
        // 使用归档前的会话再次请求，仍须依据磁盘上的同一音频修订版本复用归档。
        assertEquals(archived, coordinator.archiveSession(original))
        assertEquals(1, archiver.encodeCalls)
        assertEquals(archived, store.readSession(id))
        assertEquals(writes, metadataWrites)
        assertEquals(files, snapshotFiles(id))
    }

    @Test
    fun disabledPolicyIsNoOp() = runBlocking<Unit> {
        store.archivePolicy = RecordingArchivePolicy.DISABLED
        assertArchiveNoOp(createSession())
    }

    @Test
    fun unsupportedArchiverIsNoOp() = runBlocking<Unit> {
        val unsupported = RecordingAudioArchiveCoordinator(store, UnsupportedRecordingAudioArchiver)
        assertArchiveNoOp(createSession(), unsupported)
    }

    @Test
    fun recordingSessionIsNoOp() = runBlocking<Unit> {
        assertArchiveNoOp(createSession(phase = RecordingPhase.Recording))
    }

    @Test
    fun emptyRecordingIsNoOp() = runBlocking<Unit> {
        assertArchiveNoOp(createSession(pcm = ShortArray(0)))
    }

    @Test
    fun explicitReadLeaseDefersPcmRelease() = runBlocking<Unit> {
        val session = createSession()
        assertLeaseProtectsPcm(
            session,
            store.audioLeases.acquireReadLease(session.id, session.audio.audioRevision),
        )
    }

    @Test
    fun openWavReaderDefersPcmRelease() = runBlocking<Unit> {
        val session = createSession()
        assertLeaseProtectsPcm(session, store.openWavAudioReader(session.id, session.audio.audioRevision))
    }

    @Test
    fun encodingFailureLeavesOriginalPcmAndMetadataIntact() = runBlocking<Unit> {
        archiver.failEncode = true
        assertArchiveFailurePreservesOriginal("模拟编码失败")
        assertTrue(archiver.verifiedFiles.isEmpty())
    }

    @Test
    fun verificationFailureLeavesOriginalPcmAndMetadataIntact() = runBlocking<Unit> {
        archiver.failVerify = true
        assertArchiveFailurePreservesOriginal("模拟校验失败")
        assertEquals(listOf("audio.m4a.part"), archiver.verifiedFiles)
    }

    @Test
    fun ensurePcmAvailableRestoresArchiveOnlySession() = runBlocking<Unit> {
        val released = archiveOnly(createSession())

        val restored = coordinator.ensurePcmAvailable(released)

        assertRestoredPcm(released, restored)
        store.openWavAudioReader(restored.id, restored.audio.audioRevision).use { reader ->
            val actual = ShortArray(samples.size)
            assertEquals(samples.size, reader.read(actual))
            assertArrayEquals(samples, actual)
        }
        assertEquals(restored, coordinator.ensurePcmAvailable(restored))
        assertEquals(1, archiver.decodeCalls)
    }

    @Test
    fun resolvingSourceProviderRestoresArchiveOnOpen() = runBlocking<Unit> {
        val released = archiveOnly(createSession())
        val restoredSessions = mutableListOf<RecordingSession>()
        val provider = coordinator.asResolvingAudioSourceProvider(
            loadSession = { store.readSession(it) },
            onSessionRestored = { restoredSessions.add(it) },
        )
        val ref = RecordingAudioRef(released.id, released.audio.audioRevision)

        provider.open(ref).use { reader ->
            assertEquals(ref, reader.descriptor.ref)
            assertEquals(samples.size.toLong(), reader.descriptor.totalFrames)
            val actual = ShortArray(samples.size)
            assertEquals(samples.size, reader.read(actual))
            assertArrayEquals(samples, actual)
            assertEquals(0, reader.read(ShortArray(1)))
        }

        assertRestoredPcm(released, restoredSessions.single())
        assertFalse(store.audioLeases.hasActiveReadLeases(released.id))
    }

    @Test
    fun tamperedArchiveWithSameLengthIsRejectedBeforeDecoding() = runBlocking<Unit> {
        val released = archiveOnly(createSession())
        val id = released.id
        val archive = store.archiveAudio(id)
        val info = requireNotNull(released.audio.archive)
        archive.writeBytes(archive.readBytes().apply { this[0] = (this[0].toInt() xor 1).toByte() })
        assertEquals(info.encodedBytes, archive.length())
        assertNotEquals(info.sha256, computeRecordingArchiveSha256(archive))
        val files = snapshotFiles(id)
        val writes = metadataWrites

        assertThrows<IllegalStateException> { runBlocking { coordinator.ensurePcmAvailable(released) } }

        assertEquals(0, archiver.decodeCalls)
        assertEquals(released, store.readSession(id))
        assertEquals(writes, metadataWrites)
        assertEquals(files, snapshotFiles(id))
        assertFalse(store.audio(id).exists())
        assertTransactionFilesCleared(id)
    }

    @Test
    fun restoreEncodingJournalCleansStagingWithoutMetadataWrites() = runBlocking<Unit> {
        val original = createSession()
        val id = original.id
        val files = snapshotFiles(id)
        store.archiveStaging(id).writeText("未完成的归档")
        writeJournal(original, RecordingArchiveJournalPhase.ENCODING, stagingFileName = store.archiveStaging(id).name)

        assertRestore(original, expectedWrites = 0)

        assertEquals(files, snapshotFiles(id))
    }

    @Test
    fun restoreVerifiedJournalCommitsArchiveMetadata() = runBlocking<Unit> {
        val original = createSession()
        val id = original.id
        val wavBytes = store.audio(id).readBytes()
        val info = writeVerifiedArchive(original)
        writeJournal(original, RecordingArchiveJournalPhase.VERIFIED, info, store.archiveStaging(id).name)
        val expected = withArchive(original, RecordingAudioAvailability.PCM_AND_ARCHIVE, info)

        assertRestore(expected, expectedWrites = 1)

        assertArrayEquals(wavBytes, store.audio(id).readBytes())
        assertEquals(info.sha256, computeRecordingArchiveSha256(store.archiveAudio(id)))
    }

    @Test
    fun restoreReleasingPcmJournalKeepsWavWhenDeletionHasNotHappened() = runBlocking<Unit> {
        val original = createSession()
        val id = original.id
        val wavBytes = store.audio(id).readBytes()
        val info = writeVerifiedArchive(original)
        val archived = withArchive(original, RecordingAudioAvailability.PCM_AND_ARCHIVE, info)
        val released = withArchive(archived, RecordingAudioAvailability.ARCHIVE_ONLY, info)
        // 模拟已提交释放后的元数据，但尚未来得及删除源 WAV。
        writeJournal(archived, RecordingArchiveJournalPhase.RELEASING_PCM, info)
        store.write(released)
        val expected = withArchive(released, RecordingAudioAvailability.PCM_AND_ARCHIVE, info)

        assertRestore(expected, expectedWrites = 1)

        assertArrayEquals(wavBytes, store.audio(id).readBytes())
        assertEquals(info.sha256, computeRecordingArchiveSha256(store.archiveAudio(id)))
    }

    @Test
    fun restoreRestoringPcmJournalCommitsAlreadyReplacedWav() = runBlocking<Unit> {
        val original = createSession()
        val id = original.id
        val wavBytes = store.audio(id).readBytes()
        val released = archiveOnly(original)
        val info = requireNotNull(released.audio.archive)
        val staging = store.restoreStaging(id)
        writeJournal(released, RecordingArchiveJournalPhase.RESTORING_PCM, info, staging.name)
        archiver.decodeM4aToWav(store.archiveAudio(id), staging)
        // 模拟恢复 WAV 已经替换到正式路径，元数据尚未提交时崩溃。
        assertTrue(staging.renameTo(store.audio(id)))
        val expected = withArchive(released, RecordingAudioAvailability.PCM_AND_ARCHIVE, info)
            .let { it.copy(audio = it.audio.copy(restoredFromLossyArchive = true)) }

        assertRestore(expected, expectedWrites = 1)

        assertArrayEquals(wavBytes, store.audio(id).readBytes())
        assertEquals(info.sha256, computeRecordingArchiveSha256(store.archiveAudio(id)))
    }

    @Test
    fun restoreWithoutJournalAlignsMissingWavToArchiveOnly() = runBlocking<Unit> {
        val original = createSession()
        val archived = coordinator.archiveSession(original)
        val id = archived.id
        val info = requireNotNull(archived.audio.archive)
        assertFalse(store.archiveJournal(id).exists())
        assertTrue(store.audio(id).delete())
        val expected = withArchive(archived, RecordingAudioAvailability.ARCHIVE_ONLY, info)

        assertRestore(expected, expectedWrites = 1)

        assertFalse(store.audio(id).exists())
        assertEquals(info.sha256, computeRecordingArchiveSha256(store.archiveAudio(id)))
        assertEnvelopeCached(expected)
    }

    private suspend fun createSession(
        phase: RecordingPhase = RecordingPhase.Finished,
        pcm: ShortArray = samples,
    ): RecordingSession {
        val base = store.newSession("归档测试录音")
        val session = base.copy(
            phase = phase,
            audioBytes = pcm.size * 2L,
            organized = "已有整理稿",
            audio = base.audio.copy(audioRevision = 7L, representationRevision = 3L),
        )
        writeTestRecordingWav(store.audio(session.id), pcm)
        store.write(session)
        return session
    }

    private fun expectedArchiveInfo(session: RecordingSession): RecordingArchiveInfo {
        val archive = store.archiveAudio(session.id)
        return RecordingArchiveInfo(
            format = RecordingAudioFormat.M4A_AAC_LC,
            audioRevision = session.audio.audioRevision,
            pcmFrameCount = session.audioBytes / 2L,
            encodedBytes = archive.length(),
            sha256 = computeRecordingArchiveSha256(archive),
            createdAtEpochMs = archiveTime,
            targetBitrate = 48_000,
            verificationVersion = 1,
        )
    }

    private fun withArchive(
        session: RecordingSession,
        availability: RecordingAudioAvailability,
        info: RecordingArchiveInfo,
    ): RecordingSession = session.copy(audio = session.audio.copy(
        availability = availability,
        archive = info,
        representationRevision = session.audio.representationRevision + 1,
    ))

    private fun snapshotFiles(id: String): Map<String, List<Byte>> =
        store.audio(id).parentFile!!.listFiles()!!.associate { it.name to it.readBytes().toList() }

    private fun metadataFile(id: String): File = File(store.audio(id).parentFile, "transcript.json")

    private fun assertTransactionFilesCleared(id: String) {
        assertFalse(store.archiveStaging(id).exists())
        assertFalse(store.restoreStaging(id).exists())
        assertFalse(store.archiveJournal(id).exists())
    }

    private suspend fun assertArchiveNoOp(
        session: RecordingSession,
        subject: RecordingAudioArchiveCoordinator = coordinator,
    ) {
        val files = snapshotFiles(session.id)
        val writes = metadataWrites
        assertEquals(session, subject.archiveSession(session))
        assertEquals(session, store.readSession(session.id))
        assertEquals(writes, metadataWrites)
        assertEquals(files, snapshotFiles(session.id))
        assertEquals(0, archiver.encodeCalls)
        assertTrue(archiver.verifiedFiles.isEmpty())
        assertEquals(0, archiver.decodeCalls)
    }

    private suspend fun assertEnvelopeCached(session: RecordingSession) {
        val file = store.envelopeFile(session.id)
        val before = file.readBytes()
        val cache = Json.decodeFromString<RecordingEnvelopeCacheData>(file.readText())
        assertEquals(session.audio.audioRevision, cache.audioRevision)
        assertEquals(session.audioBytes / 2L, cache.frameCount)
        assertEquals(RecordingEnvelopeCacheData.CURRENT_SCHEMA_VERSION, cache.schemaVersion)
        assertEquals(RecordingEnvelopeCacheData.CURRENT_ALGORITHM_VERSION, cache.algorithmVersion)
        assertEquals(96, cache.barCount)
        assertEquals(cache.barCount, cache.peakValues.size)
        assertTrue(cache.peakValues.any { it > 0f })
        assertEquals(cache.peakValues, store.playbackEnvelope(session))
        assertArrayEquals(before, file.readBytes())
    }

    private suspend fun assertLeaseProtectsPcm(session: RecordingSession, lease: AutoCloseable) {
        val id = session.id
        val policy = RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION
        val wavBytes = store.audio(id).readBytes()
        val archived = lease.use {
            assertTrue(store.audioLeases.hasActiveReadLeases(id))
            val result = coordinator.archiveSession(session, policy)
            assertEquals(withArchive(session, RecordingAudioAvailability.PCM_AND_ARCHIVE, expectedArchiveInfo(session)), result)
            assertEquals(result, store.readSession(id))
            assertArrayEquals(wavBytes, store.audio(id).readBytes())
            assertEquals(1, archiver.encodeCalls)
            assertEquals(listOf("audio.m4a.part"), archiver.verifiedFiles)
            assertEnvelopeCached(result)
            result
        }

        assertFalse(store.audioLeases.hasActiveReadLeases(id))
        val envelopeBytes = store.envelopeFile(id).readBytes()
        val info = requireNotNull(archived.audio.archive)
        val released = coordinator.archiveSession(archived, policy)
        assertEquals(withArchive(archived, RecordingAudioAvailability.ARCHIVE_ONLY, info), released)
        assertEquals(released, store.readSession(id))
        assertFalse(store.audio(id).exists())
        assertEquals(1, archiver.encodeCalls)
        assertEquals(listOf("audio.m4a.part", "audio.m4a"), archiver.verifiedFiles)
        assertEnvelopeCached(released)
        assertArrayEquals(envelopeBytes, store.envelopeFile(id).readBytes())
        assertEquals(0, archiver.decodeCalls)
        assertTransactionFilesCleared(id)
    }

    private suspend fun assertArchiveFailurePreservesOriginal(message: String) {
        val original = createSession()
        val id = original.id
        val wavBytes = store.audio(id).readBytes()
        val metadataBytes = metadataFile(id).readBytes()
        val writes = metadataWrites

        val failure = assertThrows<IllegalStateException> {
            runBlocking { coordinator.archiveSession(original, RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION) }
        }

        assertEquals(message, failure.message)
        assertEquals(1, archiver.encodeCalls)
        assertEquals(original, store.readSession(id))
        assertEquals(writes, metadataWrites)
        assertArrayEquals(metadataBytes, metadataFile(id).readBytes())
        assertArrayEquals(wavBytes, store.audio(id).readBytes())
        assertFalse(store.archiveAudio(id).exists())
        assertFalse(store.archiveStaging(id).exists())
        assertFalse(store.restoreStaging(id).exists())
        assertEquals(0, archiver.decodeCalls)
    }

    private suspend fun archiveOnly(session: RecordingSession): RecordingSession {
        val released = coordinator.archiveSession(session, RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION)
        assertEquals(RecordingAudioAvailability.ARCHIVE_ONLY, released.audio.availability)
        assertEquals(released, store.readSession(session.id))
        assertFalse(store.audio(session.id).exists())
        assertTransactionFilesCleared(session.id)
        return released
    }

    private fun assertRestoredPcm(released: RecordingSession, restored: RecordingSession) {
        val info = requireNotNull(released.audio.archive)
        val expected = withArchive(released, RecordingAudioAvailability.PCM_AND_ARCHIVE, info)
            .let { it.copy(audio = it.audio.copy(restoredFromLossyArchive = true)) }
        assertEquals(expected, restored)
        assertEquals(restored, store.readSession(released.id))
        assertEquals(samples.size.toLong(), readValidatedWavPcmFrameCount(store.audio(released.id)))
        assertEquals(info.sha256, computeRecordingArchiveSha256(store.archiveAudio(released.id)))
        assertEquals(1, archiver.encodeCalls)
        assertEquals(1, archiver.decodeCalls)
        assertTransactionFilesCleared(released.id)
    }

    private suspend fun writeVerifiedArchive(session: RecordingSession): RecordingArchiveInfo {
        val archive = store.archiveAudio(session.id)
        val encoded = archiver.encodeWavToM4a(store.audio(session.id), archive)
        archiver.verifyM4a(archive, encoded.pcmFrameCount)
        return expectedArchiveInfo(session)
    }

    private fun writeJournal(
        session: RecordingSession,
        phase: RecordingArchiveJournalPhase,
        info: RecordingArchiveInfo? = null,
        stagingFileName: String? = null,
    ) {
        store.writeArchiveJournal(session.id, RecordingArchiveJournal(
            sessionId = session.id,
            audioRevision = session.audio.audioRevision,
            phase = phase,
            policy = RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION,
            stagingFileName = stagingFileName,
            archiveInfo = info,
            startedAtEpochMs = archiveTime,
        ))
    }

    private suspend fun assertRestore(expected: RecordingSession, expectedWrites: Int) {
        var writes = 0
        val reopened = RecordingStore(root, beforeWrite = { writes++ })
        assertEquals(expected, reopened.restore().single())
        assertEquals(expected, reopened.readSession(expected.id))
        assertEquals(expectedWrites, writes)
        assertTransactionFilesCleared(expected.id)
        val files = snapshotFiles(expected.id)
        assertEquals(expected, reopened.restore().single())
        assertEquals(expectedWrites, writes)
        assertEquals(files, snapshotFiles(expected.id))
    }

    private class FakeRecordingAudioArchiver : RecordingAudioArchiver {
        override val isAvailable = true
        var failEncode = false
        var failVerify = false
        var encodeCalls = 0
            private set
        var decodeCalls = 0
            private set
        val verifiedFiles = mutableListOf<String>()

        override suspend fun encodeWavToM4a(
            sourceWav: File,
            targetM4a: File,
            options: RecordingArchiveEncodeOptions,
        ): RecordingArchiveEncodeResult {
            encodeCalls++
            val frames = readValidatedWavPcmFrameCount(sourceWav)
            // 直接保存 PCM16 小端字节，模拟可逆的 M4A 负载且无需平台编解码器。
            targetM4a.writeBytes(sourceWav.readBytes().copyOfRange(
                RecordingStore.WAV_HEADER_BYTES.toInt(), sourceWav.length().toInt(),
            ))
            check(!failEncode) { "模拟编码失败" }
            return RecordingArchiveEncodeResult(
                encodedBytes = targetM4a.length(),
                sha256 = computeRecordingArchiveSha256(targetM4a),
                pcmFrameCount = frames,
                targetBitrate = options.targetBitrate,
            )
        }

        override suspend fun verifyM4a(
            m4aFile: File,
            expectedPcmFrameCount: Long,
            expectedFormat: RecordingAudioFormatSpec,
        ): RecordingArchiveProbeResult {
            verifiedFiles.add(m4aFile.name)
            check(!failVerify) { "模拟校验失败" }
            check(m4aFile.isFile && m4aFile.length() == expectedPcmFrameCount * 2L)
            return RecordingArchiveProbeResult(
                durationMs = expectedPcmFrameCount * 1_000L / expectedFormat.sampleRate,
                sampleRate = expectedFormat.sampleRate,
                channelCount = expectedFormat.channelCount,
                estimatedFrameCount = expectedPcmFrameCount,
            )
        }

        override suspend fun decodeM4aToWav(
            sourceM4a: File,
            targetWav: File,
            expectedFormat: RecordingAudioFormatSpec,
        ): Long {
            decodeCalls++
            val bytes = sourceM4a.readBytes()
            check(bytes.size % 2 == 0)
            val pcm = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val decoded = ShortArray(bytes.size / 2) { pcm.getShort() }
            writeTestRecordingWav(targetWav, decoded)
            return decoded.size.toLong()
        }
    }
}
