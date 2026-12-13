package com.promenar.infinity.data.files

import com.promenar.infinity.data.rag.FileIndexEvent
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.session.verifyPlatformSessionWorkspaceIdentity
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.storage.produceExternalStream
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.platform.MimeTypes
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

internal actual fun platformTransferWorkspaceBackend(
    workspace: IWorkspaceRepository,
    root: String,
    events: FileIndexEventSink,
): TransferWorkspaceBackend = DesktopRoomTransferBackend(workspace, root, events)

private class DesktopRoomTransferBackend(
    private val workspace: IWorkspaceRepository,
    private val root: String,
    private val events: FileIndexEventSink,
) : TransferWorkspaceBackend {
    private val created = linkedSetOf<String>()
    private suspend fun find(path: String) = workspace.getByMaterializedPath(root, ExternalFolderPaths.normalize(path))
    private suspend fun requireEntry(path: String) = find(path) ?: fail("NOT_FOUND", "文件或目录不存在")
    private fun com.promenar.infinity.data.local.db.entity.FileEntry.receipt() =
        ExternalFolderEntry(materializedPath, name, isDirectory, sizeBytes, updatedAt, hash, uuid)

    override suspend fun stat(path: String) = find(path)?.receipt()
    override suspend fun list(path: String): List<ExternalFolderEntry> {
        val directory = requireEntry(path)
        if (!directory.isDirectory) fail("INVALID_PATH", "目标不是目录")
        return workspace.observeChildren(root, directory.uuid).first().filterNot { com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.isReservedName(it.name) }.map { it.receipt() }
    }

    private suspend fun disk(): DesktopExternalFolderBackend = withContext(Dispatchers.IO) {
        val record = workspace.getByUuid(root, root) ?: fail("NOT_FOUND", "工作区不存在")
        val directory = File(record.physicalRootPath)
        verifyPlatformSessionWorkspaceIdentity(directory.toPath(), record.hash)
        DesktopExternalFolderBackend(directory)
    }

    override suspend fun read(path: String, maxBytes: Long): ByteArray =
        readStream(path, maxBytes.coerceAtMost(Int.MAX_VALUE - 8L)) { it.readBytes() }

    override suspend fun <T> readStream(path: String, maxBytes: Long, consume: suspend (InputStream) -> T): T {
        if (requireEntry(path).isDirectory) fail("INVALID_PATH", "目标不是普通文件")
        return disk().readStream(path, maxBytes, consume)
    }

    override suspend fun availableBytes(path: String): Long = disk().availableBytes(path)

    override suspend fun write(path: String, content: ByteArray, expectedSha256: String?, createOnly: Boolean) =
        writeStream(path, content.size.toLong(), createOnly) { it.write(content) }

    override suspend fun writeStream(
        path: String, expectedSize: Long, createOnly: Boolean, produce: suspend (OutputStream) -> Unit,
    ): ExternalFolderEntry {
        if (!createOnly) fail("UNSUPPORTED", "私有工作区流式传输只允许新建")
        val normalized = ExternalFolderPaths.normalize(path)
        val name = normalized.substringAfterLast('/')
        ExternalFolderPaths.validateName(name)
        val parent = requireEntry(normalized.substringBeforeLast('/').ifEmpty { "/" })
        if (!parent.isDirectory || find(normalized) != null) fail("CONFLICT", "目标父目录或文件状态已变化")
        val context = currentCoroutineContext().minusKey(ContinuationInterceptor)
        val receipt = workspace.createFileInWorkspaceStreaming(root, UUID.randomUUID().toString(), name,
            MimeTypes.fromFileName(name) ?: "application/octet-stream", parent.uuid, normalized, expectedSize.coerceAtLeast(1)) { output ->
            runBlocking(context) { produceExternalStream(output, expectedSize, produce) }
        }
        created.add(receipt.uuid)
        return receipt.receipt()
    }

    override suspend fun createDirectory(path: String): ExternalFolderEntry {
        val normalized = ExternalFolderPaths.normalize(path)
        val name = normalized.substringAfterLast('/')
        ExternalFolderPaths.validateName(name)
        val parent = requireEntry(normalized.substringBeforeLast('/').ifEmpty { "/" })
        val entry = workspace.createDirectoryInWorkspace(root, UUID.randomUUID().toString(), name, parent.uuid, normalized)
        created.add(entry.uuid)
        return entry.receipt()
    }

    override suspend fun delete(path: String, expectedSha256: String?) {
        val entry = find(path) ?: return
        if (entry.uuid == root) fail("INVALID_PATH", "不能删除工作区根")
        when {
            expectedSha256 != null -> workspace.permanentDeleteIfHash(root, entry.uuid, expectedSha256)
            entry.uuid in created && !entry.isDirectory -> workspace.rollbackCreatedEntry(root, entry.uuid)
            else -> workspace.permanentDelete(root, entry.uuid)
        }
        created.remove(entry.uuid)
    }

    override suspend fun deleteForTransfer(path: String, expected: ExternalFolderEntry, expectedSha256: String?) {
        val entry = requireEntry(path)
        if (entry.uuid == root || entry.uuid != expected.identity || entry.isDirectory != expected.isDirectory) {
            fail("CONFLICT", "来源身份已变化")
        }
        if (entry.isDirectory) workspace.permanentDeleteEmptyDirectory(root, entry.uuid)
        else workspace.permanentDeleteIfHash(root, entry.uuid, requireNotNull(expectedSha256))
        created.remove(entry.uuid)
    }

    override suspend fun confirmCreated(): Boolean {
        var indexed = true
        for (uuid in created.toList()) {
            workspace.confirmCreatedEntry(root, uuid)
            val entry = workspace.getByUuid(root, uuid)
            if (entry != null && !entry.isDirectory && platformIndexableFile(entry.mimeType, entry.name)) {
                try { events.publish(FileIndexEvent.Changed(root, uuid, entry.hash, entry.updatedAt.coerceAtLeast(1))) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { indexed = false }
            }
            created.remove(uuid)
        }
        return indexed
    }

    private fun fail(code: String, detail: String): Nothing = throw ExternalFolderException(code, detail)
}
