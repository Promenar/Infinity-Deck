package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.RecordingDigest
import com.promenar.infinity.recording.contracts.RecordingLibraryEntry
import com.promenar.infinity.recording.contracts.RecordingLibraryGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

internal data class RecordingDocument(val path: String, val hash: String)

// 同一份录音的资料库提交与回写按相同顺序加锁，避免晚到的保存覆盖较新的会话状态。
private val recordingDocumentLocks = Array(64) { Mutex() }

internal fun recordingLibraryDocumentLock(id: String): Mutex =
    recordingDocumentLocks[(id.hashCode() and Int.MAX_VALUE) % recordingDocumentLocks.size]

internal interface RecordingLibraryBackend {
    suspend fun find(id: String): RecordingDocument?
    suspend fun create(id: String, filename: String, content: ByteArray): RecordingDocument
    suspend fun update(id: String, base: RecordingDocument, content: String): RecordingDocument
    suspend fun confirm(id: String)
    suspend fun remove(id: String) = Unit
}

internal class RecordingLibrary(private val openBackend: suspend () -> RecordingLibraryBackend) {
    suspend fun publish(session: RecordingSession, prepare: suspend (base: String?, target: String) -> Unit): RecordingDocument =
        withContext(Dispatchers.IO) {
            val backend = openBackend()
            val content = recordingMarkdown(session)
            val bytes = content.toByteArray()
            val hash = RecordingDigest.sha256Hex(bytes)
            val existing = backend.find(session.id)
            if (existing != null) {
                if (existing.hash == hash) {
                    backend.confirm(session.id)
                    return@withContext existing
                }
                prepare(existing.hash, hash)
                return@withContext backend.update(session.id, existing, content)
            }

            val title = session.title.map { if (it == '/' || it.code == 92 || it.isISOControl()) ' ' else it }
                .joinToString("").trim().take(70).ifBlank { "Recording" }
            val filename = "$title-${session.id.take(8)}.md"
            prepare(null, hash)
            val entry = backend.create(session.id, filename, bytes)
            backend.confirm(session.id)
            entry
        }
}

internal class BackendRecordingLibraryGateway(
    private val openBackend: suspend () -> RecordingLibraryBackend,
) : RecordingLibraryGateway {
    override suspend fun upsert(
        entry: RecordingLibraryEntry,
        content: String,
        onBeforeWrite: suspend (baseHash: String?, targetHash: String) -> Unit,
    ): RecordingLibraryEntry = withContext(Dispatchers.IO) {
        val backend = openBackend()
        val bytes = content.toByteArray()
        val targetHash = RecordingDigest.sha256Hex(bytes)
        val existing = backend.find(entry.sessionId)
        if (existing != null && existing.hash == targetHash) {
            backend.confirm(entry.sessionId)
            return@withContext entry.copy(documentPath = existing.path, contentHash = existing.hash)
        }

        val document = if (existing != null) {
            onBeforeWrite(existing.hash, targetHash)
            backend.update(entry.sessionId, existing, content)
        } else {
            val title = entry.title.map { if (it == '/' || it.code == 92 || it.isISOControl()) ' ' else it }
                .joinToString("").trim().take(70).ifBlank { "Recording" }
            val filename = "$title-${entry.sessionId.take(8)}.md"
            onBeforeWrite(null, targetHash)
            val created = backend.create(entry.sessionId, filename, bytes)
            backend.confirm(entry.sessionId)
            created
        }
        entry.copy(documentPath = document.path, contentHash = document.hash)
    }

    override suspend fun remove(sessionId: String) = withContext(Dispatchers.IO) {
        openBackend().remove(sessionId)
    }

    override suspend fun find(sessionId: String): RecordingLibraryEntry? = withContext(Dispatchers.IO) {
        openBackend().find(sessionId)?.let { doc ->
            RecordingLibraryEntry(
                sessionId = sessionId,
                title = "",
                durationMs = 0L,
                audioRevision = 0L,
                updatedAtEpochMs = 0L,
                documentPath = doc.path,
                contentHash = doc.hash,
            )
        }
    }
}
