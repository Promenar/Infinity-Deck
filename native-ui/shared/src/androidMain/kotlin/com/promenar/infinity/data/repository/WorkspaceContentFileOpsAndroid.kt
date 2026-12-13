package com.promenar.infinity.data.repository

import com.promenar.infinity.data.local.db.dao.FileEntryDao
import com.promenar.infinity.data.local.db.dao.FileVersionDao
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.FileVersionEntity
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.session.SessionExecutionGate
import java.io.InputStream
import java.nio.file.Path

internal actual fun defaultWorkspaceContentFileOps(): WorkspaceContentFileOps =
    AndroidWorkspaceContentFileOps(SecureWorkspaceFileOps())

@Suppress("FunctionName")
fun FileOperationRepository(
    dao: FileEntryDao,
    versionDao: FileVersionDao,
    fileOps: WorkspaceFileOps,
    versionCommitter: (suspend (FileVersionEntity, FileEntry) -> Unit)? = null,
    indexEventSink: FileIndexEventSink = FileIndexEventSink.None,
    clock: () -> Long = System::currentTimeMillis,
    executionGate: SessionExecutionGate? = null,
    textPolicy: WorkspaceTextContentPolicy = WorkspaceTextContentPolicy(),
    identityBaselines: WorkspaceIdentityBaselineStore? = null,
): FileOperationRepository = FileOperationRepository(
    dao, versionDao, AndroidWorkspaceContentFileOps(fileOps), versionCommitter, indexEventSink,
    clock, executionGate, textPolicy, identityBaselines,
)

internal class AndroidWorkspaceContentFileOps(private val files: WorkspaceFileOps) : WorkspaceContentFileOps {
    override fun readLimited(root: Path, relative: List<String>, maxBytes: Long): ByteArray =
        translateLimit { files.readLimited(root, relative, maxBytes) }

    override fun <T> readStreamLimited(root: Path, relative: List<String>, maxBytes: Long, consume: (InputStream) -> T): T =
        translateLimit { files.readStreamLimited(root, relative, maxBytes, consume) }

    override fun createFile(root: Path, relative: List<String>, bytes: ByteArray) = files.createFile(root, relative, bytes)

    override fun ensureDirectory(root: Path, relative: List<String>) = files.ensureDirectory(root, relative)

    override fun replaceFile(root: Path, relative: List<String>, bytes: ByteArray): WorkspaceContentRollback {
        val replacement = files.replaceFile(root, relative, bytes)
        return object : WorkspaceContentRollback {
            override fun commit() = replacement.commit()
            override fun rollback() = replacement.rollback()
        }
    }

    override fun reconcileFile(root: Path, relative: List<String>, expectedHash: String) =
        files.reconcileFile(root, relative, expectedHash)

    override fun delete(root: Path, source: List<String>) = files.delete(root, source)

    private inline fun <T> translateLimit(read: () -> T): T = try {
        read()
    } catch (failure: WorkspaceFileTooLargeException) {
        throw WorkspaceContentTooLargeException(failure.limitBytes).apply { initCause(failure) }
    }
}
