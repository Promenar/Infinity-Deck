package com.promenar.infinity.recording

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.domain.repository.WriteResult
import com.promenar.infinity.recording.contracts.RecordingLibraryGateway
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private fun openAndroidLibraryBackend(app: InfinityApplication): suspend () -> RecordingLibraryBackend = {
    check(withTimeoutOrNull(15_000) { app.startupState.first { it == BackupStartupState.Ready } } != null)
    val root = app.globalKnowledgeWorkspaceProvisioner.ensureRoot()
    val repository = app.workspaceRepository
    object : RecordingLibraryBackend {
        override suspend fun find(id: String): RecordingDocument? = repository.getByUuid(root.uuid, id)?.let {
            RecordingDocument(it.materializedPath, it.hash)
        }

        override suspend fun create(id: String, filename: String, content: ByteArray): RecordingDocument {
            val entry = repository.createFileInWorkspaceStreaming(
                workspaceRootUuid = root.uuid,
                uuid = id,
                name = filename,
                mimeType = LOCAL_RECORDING_MIME,
                parentUuid = root.uuid,
                materializedPath = "/$filename",
                maxBytes = content.size.toLong(),
                writer = { it.write(content) },
            )
            return RecordingDocument(entry.materializedPath, entry.hash)
        }

        override suspend fun update(id: String, base: RecordingDocument, content: String): RecordingDocument {
            val result = app.fileOperationRepository.writeFileAtomicExact(root.uuid, id, content, "recording", base.hash)
            check(result is WriteResult.Success) { "资料文档版本冲突" }
            return RecordingDocument(base.path, result.newHash)
        }

        override suspend fun confirm(id: String) {
            repository.confirmCreatedEntry(root.uuid, id)
        }

        override suspend fun remove(id: String) {
            if (repository.getByUuid(root.uuid, id) != null) {
                repository.permanentDelete(root.uuid, id)
            }
        }
    }
}

internal fun RecordingLibrary(app: InfinityApplication): RecordingLibrary =
    RecordingLibrary(openAndroidLibraryBackend(app))

internal fun AndroidRecordingLibraryGateway(app: InfinityApplication): RecordingLibraryGateway =
    BackendRecordingLibraryGateway(openAndroidLibraryBackend(app))
