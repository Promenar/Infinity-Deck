package com.promenar.infinity.recording

import com.promenar.infinity.infra.util.Sha256Utils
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
}

internal class RecordingLibrary(private val openBackend: suspend () -> RecordingLibraryBackend) {
    suspend fun publish(session: RecordingSession, prepare: suspend (base: String?, target: String) -> Unit): RecordingDocument =
        withContext(Dispatchers.IO) {
            val backend = openBackend()
            val content = recordingMarkdown(session)
            val bytes = content.toByteArray()
            val hash = Sha256Utils.hash(bytes)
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
