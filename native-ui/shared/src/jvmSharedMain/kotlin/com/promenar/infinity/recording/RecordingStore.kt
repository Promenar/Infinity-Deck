package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.contracts.RecordingAudioLeaseManager
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import com.promenar.infinity.utils.AtomicFileOps.writeBytesAtomically
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

internal interface RecordingDefaults {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun getBoolean(key: String, fallback: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun language(): RecordingLanguage
}

private class InMemoryRecordingDefaults : RecordingDefaults {
    private val values = java.util.concurrent.ConcurrentHashMap<String, Any>()
    override fun getString(key: String): String? = values[key] as? String
    override fun putString(key: String, value: String) { values[key] = value }
    override fun getBoolean(key: String, fallback: Boolean): Boolean = values[key] as? Boolean ?: fallback
    override fun putBoolean(key: String, value: Boolean) { values[key] = value }
    override fun language(): RecordingLanguage = RecordingLanguage.fromLocale(java.util.Locale.getDefault().toLanguageTag())
}

internal class RecordingStore(
    private val rootDir: File,
    private val beforeWrite: () -> Unit = {},
    private val prefs: RecordingDefaults = InMemoryRecordingDefaults(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val captureMutation = Mutex()

    val audioLeases = RecordingAudioLeaseManager()
    val envelopeRepository = RecordingEnvelopeRepository()
    @Volatile internal var restoreGate: (suspend () -> Unit)? = null

    var archivePolicy: RecordingArchivePolicy
        get() = RecordingArchivePolicy.entries.firstOrNull { it.name == prefs.getString("archive_policy") }
            ?: RecordingArchivePolicy.KEEP_PCM
        set(value) { prefs.putString("archive_policy", value.name) }

    var syncMode: RecordingSyncMode
        get() = RecordingSyncMode.entries.firstOrNull { it.name == prefs.getString("recording_sync_mode") }
            ?: RecordingSyncMode.TEXT_AND_M4A
        set(value) { prefs.putString("recording_sync_mode", value.name) }

    var mode: RecordingMode
        get() = RecordingMode.entries.firstOrNull { it.name == prefs.getString("mode") } ?: RecordingMode.Auto
        set(value) { prefs.putString("mode", value.name) }

    var fallback: Boolean
        get() = prefs.getBoolean("fallback", true)
        set(value) { prefs.putBoolean("fallback", value) }

    var distinguishSpeakers: Boolean
        get() = prefs.getBoolean("distinguish_speakers", false)
        set(value) { prefs.putBoolean("distinguish_speakers", value) }

    var outputLanguage: RecordingLanguage
        get() = RecordingLanguage.entries.firstOrNull { it.name == prefs.getString("summary_language") }
            ?: prefs.language()
        set(value) { prefs.putString("summary_language", value.name) }

    var liveOrganization: Boolean
        get() = prefs.getBoolean("live_organization", true)
        set(value) { prefs.putBoolean("live_organization", value) }

    var refineMode: RecordingRefineMode
        get() = RecordingRefineMode.entries.firstOrNull { it.name == prefs.getString("refine_mode") }
            ?: RecordingRefineMode.AUTO
        set(value) { prefs.putString("refine_mode", value.name) }

    var cloudModelId: String?
        get() = prefs.getString("cloud_model_id")?.trim()?.takeIf(String::isNotBlank)
        set(value) { prefs.putString("cloud_model_id", value?.trim().orEmpty()) }

    fun newSession(title: String) = RecordingSession(
        id = UUID.randomUUID().toString(),
        createdAt = System.currentTimeMillis(),
        title = title,
        mode = mode,
        fallback = fallback,
        distinguishSpeakers = distinguishSpeakers,
        outputLanguage = outputLanguage,
        liveOrganization = liveOrganization,
    )

    @Serializable
    private data class CaptureJournal(val original: RecordingSession?, val discarding: Boolean = false)

    private fun journal(id: String) = File(File(rootDir, id), "capture.json")

    private fun hasCaptureJournal(id: String): Boolean {
        val file = journal(id)
        return File(file.path + ".bak").exists() || file.exists()
    }

    private fun readJournal(id: String): CaptureJournal? {
        val file = recoverLegacyRecordingFile(journal(id))
        if (!file.exists()) return null
        return json.decodeFromString<CaptureJournal>(file.readText())
            .also { check(it.original == null || it.original.id == id) }
    }

    suspend fun beginCapture(original: RecordingSession?, active: RecordingSession) = withContext(Dispatchers.IO) {
        require(validSessionId(active.id) && (original == null || original.id == active.id))
        captureMutation.withLock {
            check(readJournal(active.id)?.discarding != true)
            writeAtomic(journal(active.id), json.encodeToString(CaptureJournal(original)))
            write(active)
        }
    }

    suspend fun markDiscard(id: String) = withContext(Dispatchers.IO) {
        require(validSessionId(id))
        val previous = requireNotNull(readJournal(id))
        writeAtomic(journal(id), json.encodeToString(previous.copy(discarding = true)))
    }

    suspend fun pendingDiscardIds(): List<String> = withContext(Dispatchers.IO) {
        rootDir.listFiles().orEmpty().asSequence().filter { it.isDirectory && validSessionId(it.name) }
            .map { it.name }.filter { runCatching { readJournal(it)?.discarding == true }.getOrDefault(false) }.toList()
    }

    suspend fun originalCapture(id: String): RecordingSession? = withContext(Dispatchers.IO) { readJournal(id)?.original }

    suspend fun clearCapture(id: String) = withContext(Dispatchers.IO) { deleteRecordingAtomicFile(journal(id)) }

    suspend fun rollbackCapture(id: String): RecordingSession? = withContext(Dispatchers.IO) {
        require(validSessionId(id))
        val saved = requireNotNull(readJournal(id)).also { check(it.discarding) }
        val original = saved.original
        envelopeRepository.evict(id)
        deleteRecordingAtomicFile(envelopeFile(id))
        clearArchiveJournal(id)
        archiveStaging(id).delete()
        restoreStaging(id).delete()
        if (original == null) {
            // 在目录删除完成前保留事务文件，重启时继续清理。
            val directory = audio(id).parentFile!!
            check(!audio(id).exists() || audio(id).delete())
            deleteRecordingAtomicFile(metadata(id))
            clearCapture(id)
            directory.delete()
        } else {
            RandomAccessFile(audio(id), "rw").use { file ->
                if (original.audioBytes > 0) check(file.length() >= WAV_HEADER_BYTES + original.audioBytes)
                file.setLength(WAV_HEADER_BYTES + original.audioBytes)
                updateWavHeader(file, original.audioBytes)
                file.fd.sync()
            }
            write(original)
            clearCapture(id)
        }
        original
    }

    private fun metadata(id: String) = File(File(rootDir, id), "transcript.json")

    internal fun readSession(id: String): RecordingSession? {
        require(validSessionId(id))
        val file = recoverLegacyRecordingFile(metadata(id))
        if (!file.exists()) return null
        return decodeRecordingSession(file.readText()).also { check(it.id == id) }
    }

    /** 读取已提交的会话元数据，不执行启动时的录音恢复。 */
    fun listSessions(): List<RecordingSession> =
        rootDir.listFiles().orEmpty().asSequence()
            .filter { it.isDirectory && validSessionId(it.name) }
            .mapNotNull { runCatching { readSession(it.name) }.getOrNull() }
            .sortedByDescending { it.createdAt }
            .toList()

    suspend fun upsertSessionSnapshot(session: RecordingSession, envelopeJson: String?) = withContext(Dispatchers.IO) {
        require(validSessionId(session.id))
        captureMutation.withLock {
            if (hasCaptureJournal(session.id)) return@withLock
            val transcriptJson = json.encodeToString(session)
            beforeWrite()
            envelopeRepository.evict(session.id)
            val envelope = envelopeFile(session.id)
            if (envelopeJson != null) writeAtomic(envelope, envelopeJson)
            else deleteRecordingAtomicFile(envelope)
            writeAtomic(metadata(session.id), transcriptJson)
        }
    }

    suspend fun removeSessionIfIdle(sessionId: String) = withContext(Dispatchers.IO) {
        require(validSessionId(sessionId))
        captureMutation.withLock {
            if (hasCaptureJournal(sessionId)) return@withLock
            delete(sessionId)
        }
    }

    suspend fun write(session: RecordingSession) = withContext(Dispatchers.IO) {
        require(validSessionId(session.id))
        beforeWrite()
        writeAtomic(metadata(session.id), json.encodeToString(session))
    }

    private fun writeAtomic(file: File, value: String) {
        writeBytesAtomically(recoverLegacyRecordingFile(file), value.encodeToByteArray())
    }

    suspend fun restore(): List<RecordingSession> = withContext(Dispatchers.IO) {
        restoreGate?.invoke()
        rootDir.listFiles().orEmpty().filter { it.isDirectory }.mapNotNull { dir ->
            if (dir.name.startsWith(DELETED_PREFIX) && validSessionId(dir.name.removePrefix(DELETED_PREFIX))) {
                dir.deleteRecursively()
                return@mapNotNull null
            }
            if (!validSessionId(dir.name)) return@mapNotNull null
            val pending = runCatching { readJournal(dir.name) }.getOrNull()
            if (pending?.discarding == true) {
                val rolledBack = try {
                    rollbackCapture(dir.name)
                } catch (failure: Exception) {
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                    pending.original?.copy(captureRollbackPending = true)
                }
                return@mapNotNull rolledBack?.let { restoreArchiveRepresentation(it) }
            }
            var migration = false
            val session = try {
                val text = recoverLegacyRecordingFile(metadata(dir.name)).readText()
                migration = "glossary" in json.parseToJsonElement(text).jsonObject
                decodeRecordingSession(text)
                    .takeIf { it.id == dir.name && validSessionId(it.id) }
            } catch (_: Exception) {
                null
            } ?: return@mapNotNull null
            if (migration) {
                try { write(session) } catch (failure: Exception) {
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                }
            }
            if (pending != null) clearCapture(session.id)
            if (session.phase == RecordingPhase.Finished || session.phase == RecordingPhase.Interrupted) {
                restoreArchiveRepresentation(session)
            } else {
                val recovered = runCatching { recover(session) }
                    .getOrDefault(session.copy(phase = RecordingPhase.Interrupted))
                try {
                    write(recovered)
                } catch (failure: Exception) {
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                }
                recovered
            }
        }.sortedByDescending { it.createdAt }
    }

    private suspend fun restoreArchiveRepresentation(session: RecordingSession): RecordingSession =
        try {
            reconcileRecordingArchiveOnRestore(this, session)
        } catch (failure: Exception) {
            if (failure is kotlinx.coroutines.CancellationException) throw failure
            session
        }

    /** 原子移出可见目录后再清理内容。若清理中断，恢复时继续清理。 */
    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        require(validSessionId(id))
        envelopeRepository.evict(id)
        val directory = File(rootDir, id)
        val deleted = File(rootDir, "$DELETED_PREFIX$id")
        if (directory.exists()) {
            check(!deleted.exists() && directory.renameTo(deleted))
        }
        if (deleted.isDirectory) deleted.deleteRecursively()
        Unit
    }

    fun recover(session: RecordingSession): RecordingSession {
        val wav = audio(session.id)
        val bytes = if (wav.exists()) {
            RandomAccessFile(wav, "rw").use { file ->
                val count = (file.length() - WAV_HEADER_BYTES).coerceAtLeast(0) and -2L
                updateWavHeader(file, count)
                count
            }
        } else 0
        return recoverRecordingTranscript(session, bytes)
    }

    fun audio(id: String) = File(File(rootDir, id), "audio.wav")

    fun archiveAudio(id: String) = File(File(rootDir, id), "audio.m4a")

    fun sessionDirectoryForSync(id: String): java.nio.file.Path {
        require(validSessionId(id))
        return File(rootDir, id).also { it.mkdirs() }.toPath()
    }

    fun hasPlayableAudio(id: String): Boolean {
        if (!validSessionId(id)) return false
        val wav = audio(id)
        if (wav.isFile && wav.length() > WAV_HEADER_BYTES) return true
        val m4a = archiveAudio(id)
        return m4a.isFile && m4a.length() > 0L
    }

    fun isCapturing(id: String): Boolean = validSessionId(id) && hasCaptureJournal(id)

    fun archiveJournal(id: String) = File(File(rootDir, id), "archive.json")

    internal fun archiveStaging(id: String) = File(File(rootDir, id), "audio.m4a.part")

    internal fun restoreStaging(id: String) = File(File(rootDir, id), "audio.wav.restore")

    internal fun writeArchiveJournal(id: String, journal: RecordingArchiveJournal) {
        require(validSessionId(id) && journal.sessionId == id)
        writeAtomic(archiveJournal(id), json.encodeToString(journal))
    }

    internal fun readArchiveJournal(id: String): RecordingArchiveJournal? {
        require(validSessionId(id))
        val file = recoverLegacyRecordingFile(archiveJournal(id))
        if (!file.exists()) return null
        return json.decodeFromString<RecordingArchiveJournal>(file.readText()).also { check(it.sessionId == id) }
    }

    internal fun clearArchiveJournal(id: String) {
        require(validSessionId(id))
        deleteRecordingAtomicFile(archiveJournal(id))
    }

    fun envelopeFile(id: String) = File(File(rootDir, id), "envelope.json")

    fun openWavAudioReader(
        id: String,
        audioRevision: Long = 0L,
        range: AudioFrameRange? = null,
    ): RecordingAudioSourceReader {
        require(validSessionId(id))
        val ref = RecordingAudioRef(id, audioRevision)
        return synchronized(audioLeases) {
            WavRecordingAudioReader.open(audio(id), ref, range, audioLeases.acquireReadLease(id, audioRevision))
        }
    }

    fun asWavAudioSourceProvider(): RecordingAudioSourceProvider = object : RecordingAudioSourceProvider {
        override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader {
            require(ref.trackId == RecordingAudioRef.DEFAULT_TRACK_ID)
            var opened: RecordingAudioSourceReader? = null
            try {
                return withContext(Dispatchers.IO) {
                    openWavAudioReader(ref.sessionId, ref.audioRevision, range).also { opened = it }
                }
            } catch (failure: Throwable) {
                // 协程切换回调用方时若已取消，打开成功的读取器也必须释放。
                runCatching { opened?.close() }.onFailure(failure::addSuppressed)
                throw failure
            }
        }
    }

    suspend fun playbackEnvelope(session: RecordingSession, forDisplay: Boolean = false): List<Float> {
        require(validSessionId(session.id))
        return envelopeRepository.loadOrBuild(
            envelopeFile(session.id),
            RecordingAudioRef(session.id, session.audio.audioRevision),
            session.audioBytes / 2L,
            asWavAudioSourceProvider(),
            forDisplay = forDisplay && audio(session.id).isFile,
        )
    }

    fun playbackEnvelope(id: String, audioBytes: Long): List<Float> {
        val sampleCount = audioBytes / 2
        if (sampleCount == 0L) return emptyList()
        val bars = sampleCount.coerceAtMost(96L).toInt()
        // 每柱读取一小段 PCM，内存和读取量不随录音时长增长。
        val buffer = ByteArray(640)
        return RandomAccessFile(audio(id), "r").use { file ->
            List(bars) { index ->
                val start = sampleCount * index / bars
                val end = sampleCount * (index + 1) / bars
                val count = minOf(buffer.size / 2L, end - start).toInt()
                file.seek(WAV_HEADER_BYTES + (start + (end - start - count) / 2) * 2)
                file.readFully(buffer, 0, count * 2)
                var peak = 0
                repeat(count) { sample ->
                    val low = buffer[2 * sample].toInt() and 0xff
                    val high = buffer[2 * sample + 1].toInt() shl 8
                    peak = maxOf(peak, kotlin.math.abs(high or low))
                }
                (peak / 16_384f).coerceAtMost(1f)
            }
        }
    }

    companion object {
        const val WAV_HEADER_BYTES = 44L
        const val SAMPLE_RATE = RecordingCapturePolicy.SAMPLE_RATE
        const val MAX_AUDIO_BYTES = 2_000_000_000L

        fun updateWavHeader(file: RandomAccessFile, size: Long) = updateRecordingWavHeader(file, size)
    }
}

private const val DELETED_PREFIX = ".deleted-"

// 旧版 Android AtomicFile 的备份优先于主文件，未提交的 .new 文件可以清理。
internal fun recoverLegacyRecordingFile(file: File): File {
    val backup = File(file.path + ".bak")
    if (backup.exists()) {
        Files.move(backup.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
    if (file.exists()) File(file.path + ".new").delete()
    return file
}

private fun deleteRecordingAtomicFile(file: File) {
    file.delete()
    File(file.path + ".bak").delete()
    File(file.path + ".new").delete()
}
