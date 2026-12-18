package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingArchiveInfo
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.concurrent.ConcurrentHashMap

@Serializable
internal enum class RecordingArchiveJournalPhase { ENCODING, VERIFIED, RELEASING_PCM, RESTORING_PCM }

@Serializable
internal data class RecordingArchiveJournal(
    val sessionId: String,
    val audioRevision: Long,
    val phase: RecordingArchiveJournalPhase,
    val policy: RecordingArchivePolicy,
    val stagingFileName: String? = null,
    val archiveInfo: RecordingArchiveInfo? = null,
    val startedAtEpochMs: Long,
)

internal class RecordingAudioArchiveCoordinator(
    private val store: RecordingStore,
    private val archiver: RecordingAudioArchiver,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val sessionLocks = ConcurrentHashMap<String, Mutex>()

    private fun lockFor(id: String): Mutex = sessionLocks.computeIfAbsent(id) { Mutex() }

    suspend fun archiveSession(
        session: RecordingSession,
        policy: RecordingArchivePolicy = store.archivePolicy,
    ): RecordingSession = withContext(Dispatchers.IO) {
        if (policy == RecordingArchivePolicy.DISABLED || !archiver.isAvailable || !session.canArchiveAudio()) {
            return@withContext session
        }
        lockFor(session.id).withLock {
            var current = store.readSession(session.id) ?: session
            if (current.audio.audioRevision != session.audio.audioRevision || !current.canArchiveAudio()) {
                return@withLock current
            }
            current = reconcileRecordingArchiveOnRestore(store, current)
            val id = current.id
            val wav = store.audio(id)
            val archive = store.archiveAudio(id)
            val staging = store.archiveStaging(id)
            var journal = RecordingArchiveJournal(
                sessionId = id,
                audioRevision = current.audio.audioRevision,
                phase = RecordingArchiveJournalPhase.ENCODING,
                policy = policy,
                startedAtEpochMs = clock(),
            )
            try {
                val existing = current.audio.archive?.takeIf {
                    it.sha256.isNotEmpty() && matchesArchive(archive, current, it)
                }
                val pcmFrames = validWavFrames(wav, current.audioBytes / 2L)
                val info = if (existing != null) {
                    if (pcmFrames == null) {
                        return@withLock if (policy == RecordingArchivePolicy.KEEP_PCM) {
                            ensurePcmAvailableLocked(current)
                        } else current
                    }
                    existing
                } else {
                    checkNotNull(pcmFrames) { "录音 WAV 无效，无法归档" }
                    cacheEnvelope(current)
                    journal = journal.copy(stagingFileName = staging.name)
                    store.writeArchiveJournal(id, journal)
                    val encoded = archiver.encodeWavToM4a(wav, staging)
                    check(encoded.pcmFrameCount == pcmFrames)
                    check(staging.isFile && staging.length() > 0L && staging.length() == encoded.encodedBytes)
                    check(encoded.sha256.isNotEmpty() && computeRecordingArchiveSha256(staging) == encoded.sha256)
                    archiver.verifyM4a(staging, pcmFrames)
                    check(validWavFrames(wav, pcmFrames) != null) { "归档期间录音 PCM 长度发生变化" }
                    val verified = RecordingArchiveInfo(
                        format = RecordingAudioFormat.M4A_AAC_LC,
                        audioRevision = current.audio.audioRevision,
                        pcmFrameCount = pcmFrames,
                        encodedBytes = encoded.encodedBytes,
                        sha256 = encoded.sha256,
                        createdAtEpochMs = clock(),
                        targetBitrate = encoded.targetBitrate,
                        verificationVersion = encoded.verificationVersion,
                    )
                    currentCoroutineContext().ensureActive()
                    replaceArchiveStaging(staging, archive)
                    journal = journal.copy(phase = RecordingArchiveJournalPhase.VERIFIED, archiveInfo = verified)
                    store.writeArchiveJournal(id, journal)
                    current = current.copy(audio = current.audio.copy(
                        availability = RecordingAudioAvailability.PCM_AND_ARCHIVE,
                        archive = verified,
                        representationRevision = current.audio.representationRevision + 1,
                    ))
                    store.write(current)
                    verified
                }

                if (policy == RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION &&
                    !store.audioLeases.hasActiveReadLeases(id)
                ) {
                    // 原始波形在释放 PCM 前必须已经持久化。
                    if (existing != null) cacheEnvelope(current)
                    check(matchesArchive(archive, current, info) && info.sha256.isNotEmpty())
                    archiver.verifyM4a(archive, info.pcmFrameCount)
                    if (!store.audioLeases.hasActiveReadLeases(id)) {
                        store.writeArchiveJournal(id, journal.copy(
                            phase = RecordingArchiveJournalPhase.RELEASING_PCM,
                            stagingFileName = null,
                            archiveInfo = info,
                        ))
                        val released = current.withAudioRepresentation(RecordingAudioAvailability.ARCHIVE_ONLY, info)
                        store.write(released)
                        currentCoroutineContext().ensureActive()
                        // 与普通 WAV 读取器的打开操作互斥，防止元数据写入期间产生的新租约丢失。
                        val deleted = synchronized(store.audioLeases) {
                            if (store.audioLeases.hasActiveReadLeases(id)) false
                            else {
                                check(!wav.exists() || wav.delete()) { "无法释放录音 PCM 文件" }
                                true
                            }
                        }
                        if (deleted) {
                            current = released
                        } else {
                            current = released.withAudioRepresentation(RecordingAudioAvailability.PCM_AND_ARCHIVE, info)
                            store.write(current)
                        }
                    }
                }
                store.clearArchiveJournal(id)
                current
            } finally {
                staging.delete()
            }
        }
    }

    suspend fun ensurePcmAvailable(session: RecordingSession): RecordingSession = withContext(Dispatchers.IO) {
        lockFor(session.id).withLock { ensurePcmAvailableLocked(session) }
    }

    private suspend fun ensurePcmAvailableLocked(session: RecordingSession): RecordingSession {
        var current = store.readSession(session.id) ?: session
        check(current.audio.audioRevision == session.audio.audioRevision) { "录音音频修订版本已变化" }
        if (recoverLegacyRecordingFile(store.archiveJournal(current.id)).exists()) {
            current = reconcileRecordingArchiveOnRestore(store, current)
        }
        val id = current.id
        val wav = store.audio(id)
        val archive = store.archiveAudio(id)
        val info = current.audio.archive
        val existingFrames = validWavFrames(wav, current.audioBytes / 2L)
        if (existingFrames != null) {
            val validArchive = info?.takeIf { matchesArchive(archive, current, it) }
            val availability = if (validArchive == null) {
                RecordingAudioAvailability.PCM_ONLY
            } else {
                RecordingAudioAvailability.PCM_AND_ARCHIVE
            }
            val aligned = current.withAudioRepresentation(availability, validArchive)
            if (aligned != current) store.write(aligned)
            return aligned
        }

        check(archiver.isAvailable) { "当前平台不支持录音归档解码" }
        check(archive.isFile && archive.length() > 0L) { "录音 M4A 归档不存在或为空" }
        check(info == null || matchesArchive(archive, current, info)) { "录音 M4A 归档校验失败" }
        val expectedFrames = info?.pcmFrameCount ?: current.audioBytes / 2L
        val encodedBytes = archive.length()
        val sha256 = info?.sha256?.takeIf { it.isNotEmpty() } ?: computeRecordingArchiveSha256(archive)
        val staging = store.restoreStaging(id)
        val journal = RecordingArchiveJournal(
            sessionId = id,
            audioRevision = current.audio.audioRevision,
            phase = RecordingArchiveJournalPhase.RESTORING_PCM,
            policy = store.archivePolicy,
            stagingFileName = staging.name,
            archiveInfo = info,
            startedAtEpochMs = clock(),
        )
        try {
            store.writeArchiveJournal(id, journal)
            val decodedFrames = archiver.decodeM4aToWav(archive, staging)
            verifyArchiveFrameTolerance(expectedFrames, decodedFrames)
            check(validWavFrames(staging, decodedFrames) != null) { "恢复的录音 WAV 文件无效" }
            check(archive.length() == encodedBytes && computeRecordingArchiveSha256(archive) == sha256) {
                "解码期间录音归档内容发生变化"
            }
            // 缺少归档信息时，完整解码并验证帧数后再补齐可验证的归档元数据。
            val verifiedInfo = info?.copy(sha256 = sha256) ?: RecordingArchiveInfo(
                format = RecordingAudioFormat.M4A_AAC_LC,
                audioRevision = current.audio.audioRevision,
                pcmFrameCount = expectedFrames,
                encodedBytes = encodedBytes,
                sha256 = sha256,
                createdAtEpochMs = archive.lastModified(),
                targetBitrate = RecordingArchiveEncodeOptions.DEFAULT_AAC_BITRATE,
                verificationVersion = RecordingArchiveEncodeOptions.VERIFICATION_VERSION,
            )
            if (verifiedInfo != info) store.writeArchiveJournal(id, journal.copy(archiveInfo = verifiedInfo))
            currentCoroutineContext().ensureActive()
            replaceArchiveStaging(staging, wav)
            val restored = current.copy(
                audioBytes = decodedFrames * 2L,
                audio = current.audio.copy(
                    availability = RecordingAudioAvailability.PCM_AND_ARCHIVE,
                    archive = verifiedInfo,
                    restoredFromLossyArchive = true,
                    representationRevision = current.audio.representationRevision + 1,
                ),
            )
            store.write(restored)
            store.clearArchiveJournal(id)
            return restored
        } finally {
            staging.delete()
        }
    }

    fun asResolvingAudioSourceProvider(
        loadSession: suspend (String) -> RecordingSession?,
        onSessionRestored: suspend (RecordingSession) -> Unit = {},
    ): RecordingAudioSourceProvider {
        val wavProvider = store.asWavAudioSourceProvider()
        return object : RecordingAudioSourceProvider {
            override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader =
                lockFor(ref.sessionId).withLock {
                    require(ref.trackId == RecordingAudioRef.DEFAULT_TRACK_ID)
                    if (withContext(Dispatchers.IO) { !store.audio(ref.sessionId).isFile }) {
                        val session = loadSession(ref.sessionId)
                        if (session != null && session.audio.archive != null) {
                            require(session.audio.audioRevision == ref.audioRevision)
                            val restored = withContext(Dispatchers.IO) { ensurePcmAvailableLocked(session) }
                            onSessionRestored(restored)
                        }
                    }
                    wavProvider.open(ref, range)
                }
        }
    }

    private suspend fun cacheEnvelope(session: RecordingSession) {
        val peaks = store.playbackEnvelope(session)
        val cached = Json.decodeFromString<RecordingEnvelopeCacheData>(store.envelopeFile(session.id).readText())
        check(cached.audioRevision == session.audio.audioRevision &&
            cached.frameCount == session.audioBytes / 2L &&
            cached.schemaVersion == RecordingEnvelopeCacheData.CURRENT_SCHEMA_VERSION &&
            cached.algorithmVersion == RecordingEnvelopeCacheData.CURRENT_ALGORITHM_VERSION &&
            cached.barCount == peaks.size && cached.peakValues == peaks
        ) { "录音波形缓存未能持久化" }
    }
}

/** 启动时以已提交的文件和校验信息恢复表示状态，保留仍然存在的源 PCM。 */
internal suspend fun reconcileRecordingArchiveOnRestore(
    store: RecordingStore,
    session: RecordingSession,
): RecordingSession = withContext(Dispatchers.IO) {
    if (session.captureRollbackPending ||
        (session.phase != RecordingPhase.Finished && session.phase != RecordingPhase.Interrupted)
    ) return@withContext session

    val id = session.id
    val journal = runCatching { store.readArchiveJournal(id) }.getOrNull()
        ?.takeIf { it.audioRevision == session.audio.audioRevision }
    val archive = store.archiveAudio(id)
    val journalInfo = when (journal?.phase) {
        RecordingArchiveJournalPhase.VERIFIED,
        RecordingArchiveJournalPhase.RELEASING_PCM,
        RecordingArchiveJournalPhase.RESTORING_PCM -> journal?.archiveInfo
        RecordingArchiveJournalPhase.ENCODING, null -> null
    }
    // 仅接纳当前音频版本且已落盘、摘要一致的归档。
    val info = journalInfo?.takeIf { it.sha256.isNotEmpty() && matchesArchive(archive, session, it) }
        ?: session.audio.archive?.takeIf { matchesArchive(archive, session, it) }
    val restoring = journal?.phase == RecordingArchiveJournalPhase.RESTORING_PCM
    val expectedFrames = if (restoring) info?.pcmFrameCount ?: session.audioBytes / 2L else session.audioBytes / 2L
    val frames = validWavFrames(store.audio(id), expectedFrames, allowArchiveTolerance = restoring)
    val reconciled = when {
        frames != null -> session.withAudioRepresentation(
            if (info != null) RecordingAudioAvailability.PCM_AND_ARCHIVE else RecordingAudioAvailability.PCM_ONLY,
            info,
            audioBytes = frames * 2L,
            restoredFromLossyArchive = session.audio.restoredFromLossyArchive || restoring,
        )
        info != null -> session.withAudioRepresentation(RecordingAudioAvailability.ARCHIVE_ONLY, info)
        // 两种有效表示均缺失时保留原始元数据，便于后续诊断或找回文件。
        else -> session
    }
    store.archiveStaging(id).delete()
    store.restoreStaging(id).delete()
    if (reconciled != session) store.write(reconciled)
    store.clearArchiveJournal(id)
    reconciled
}

private fun RecordingSession.canArchiveAudio(): Boolean =
    (phase == RecordingPhase.Finished || phase == RecordingPhase.Interrupted) &&
        !captureRollbackPending && audioBytes > 0L

private fun RecordingSession.withAudioRepresentation(
    availability: RecordingAudioAvailability,
    archive: RecordingArchiveInfo?,
    audioBytes: Long = this.audioBytes,
    restoredFromLossyArchive: Boolean = audio.restoredFromLossyArchive,
): RecordingSession {
    val updated = audio.copy(
        availability = availability,
        archive = archive,
        restoredFromLossyArchive = restoredFromLossyArchive,
    )
    if (this.audioBytes == audioBytes && updated == audio) return this
    return copy(audioBytes = audioBytes, audio = updated.copy(representationRevision = audio.representationRevision + 1))
}

private fun matchesArchive(file: File, session: RecordingSession, info: RecordingArchiveInfo): Boolean =
    runCatching {
        val currentFrames = session.audioBytes / 2L
        val framesMatch = if (session.audio.restoredFromLossyArchive) {
            verifyArchiveFrameTolerance(info.pcmFrameCount, currentFrames)
            true
        } else {
            info.pcmFrameCount == currentFrames
        }
        info.audioRevision == session.audio.audioRevision &&
            info.format == RecordingAudioFormat.M4A_AAC_LC && info.pcmFrameCount > 0L && framesMatch &&
            file.isFile && file.length() > 0L && file.length() == info.encodedBytes &&
            (info.sha256.isEmpty() || computeRecordingArchiveSha256(file) == info.sha256)
    }.getOrDefault(false)

private fun validWavFrames(file: File, expectedFrames: Long, allowArchiveTolerance: Boolean = false): Long? =
    runCatching {
        val frames = readValidatedWavPcmFrameCount(file)
        if (allowArchiveTolerance) verifyArchiveFrameTolerance(expectedFrames, frames)
        else check(frames == expectedFrames)
        RandomAccessFile(file, "r").use { wav ->
            val header = ByteArray(RecordingStore.WAV_HEADER_BYTES.toInt())
            wav.readFully(header)
            val fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            check(header.decodeToString(12, 16) == "fmt " && header.decodeToString(36, 40) == "data" &&
                fields.getInt(16) == 16 && fields.getShort(20).toInt() == 1 &&
                fields.getShort(22).toInt() == 1 && fields.getInt(24) == RecordingStore.SAMPLE_RATE &&
                fields.getInt(28) == RecordingStore.SAMPLE_RATE * 2 &&
                fields.getShort(32).toInt() == 2 && fields.getShort(34).toInt() == 16 &&
                Integer.toUnsignedLong(fields.getInt(40)) == frames * 2L &&
                Integer.toUnsignedLong(fields.getInt(4)) == frames * 2L + 36L)
        }
        frames
    }.getOrNull()

private fun replaceArchiveStaging(staging: File, target: File) {
    // 两个路径位于同一会话目录，原子替换失败时交由事务恢复处理。
    RandomAccessFile(staging, "rw").use { it.fd.sync() }
    Files.move(staging.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
}
