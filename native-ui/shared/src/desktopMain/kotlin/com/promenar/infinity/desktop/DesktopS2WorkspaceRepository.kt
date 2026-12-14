package com.promenar.infinity.desktop

import com.promenar.infinity.data.backup.DesktopRestoreFileOps
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.FileIndexEvent
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.repository.WorkspaceMutationCoordinator
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.repository.RenameResult
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** 将桌面安全目录 I/O 对接共享文件工具和 Room 文件版本仓储。 */
internal class DesktopS2WorkspaceRepository(
    private val database: InfinityDatabase,
    private val ensureRoot: suspend (String) -> FileEntry,
    private val indexEvents: FileIndexEventSink,
    private val deleteIndexedEntries: suspend (String, List<String>) -> Unit,
    private val requireWritable: () -> Unit,
    private val executionGate: SessionExecutionGate,
) : IWorkspaceRepository {
    private val dao = database.fileEntryDao()

    override suspend fun ensureSessionRoot(sessionId: String) = ensureRoot(sessionId)
    override suspend fun ensureSessionRoot(sessionId: String, physicalRootPath: String) =
        ensureRoot(sessionId).also { require(File(it.physicalRootPath).canonicalPath == File(physicalRootPath).canonicalPath) }

    override fun observeRoots(workspaceRootUuid: String) = dao.observeRoots(workspaceRootUuid)
    override fun observeChildren(workspaceRootUuid: String, parentUuid: String) = dao.observeChildren(workspaceRootUuid, parentUuid)
    override suspend fun getByUuid(workspaceRootUuid: String, uuid: String) = dao.getActiveByUuid(workspaceRootUuid, uuid)
    override suspend fun getByMaterializedPath(workspaceRootUuid: String, materializedPath: String) =
        dao.getActiveByMaterializedPath(workspaceRootUuid, ExternalFolderPaths.normalize(materializedPath))
    override suspend fun getSubtree(workspaceRootUuid: String, materializedPathPrefix: String, inRecycleBin: Boolean) =
        dao.getSubtree(workspaceRootUuid, materializedPathPrefix, inRecycleBin)
    override fun searchByName(workspaceRootUuid: String, query: String) = dao.searchByName(workspaceRootUuid, query)

    override suspend fun createFileInWorkspace(
        workspaceRootUuid: String, uuid: String, name: String, content: String, parentUuid: String?, materializedPath: String,
    ): FileEntry {
        val bytes = content.toByteArray(Charsets.UTF_8)
        return create(workspaceRootUuid, uuid, name, parentUuid, materializedPath, "text/plain", bytes.size.toLong(), false) {
            it.write(bytes)
        }
    }

    override suspend fun createFileInWorkspaceStreaming(
        workspaceRootUuid: String, uuid: String, name: String, mimeType: String, parentUuid: String?,
        materializedPath: String, maxBytes: Long, writer: (OutputStream) -> Unit,
    ): FileEntry = create(workspaceRootUuid, uuid, name, parentUuid, materializedPath, mimeType, maxBytes, false, writer)

    override suspend fun createDirectoryInWorkspace(
        workspaceRootUuid: String, uuid: String, name: String, parentUuid: String?, materializedPath: String,
    ): FileEntry = create(workspaceRootUuid, uuid, name, parentUuid, materializedPath, null, 0, true) {}

    private suspend fun create(
        rootId: String, id: String, name: String, parentId: String?, path: String, mime: String?,
        bytes: Long, directory: Boolean, writer: (OutputStream) -> Unit,
    ): FileEntry = mutate(rootId) { root, backend ->
        val parent = requireDirectory(rootId, parentId ?: rootId)
        val target = childPath(parent, name)
        require(ExternalFolderPaths.normalize(path) == target) { "创建目标与父目录不一致" }
        if (dao.getAnyStateByMaterializedPathForLifecycle(rootId, target) != null) {
            throw ExternalFolderException("CONFLICT", "工作区条目已存在")
        }
        val stat = if (directory) backend.createDirectory(target)
        else backend.writeStream(target, bytes, createOnly = true) { writer(it) }
        val hash = if (directory) PersistentFileIdentity.read(File(root.physicalRootPath, target.trimStart('/')).toPath())
        else stat.sha256 ?: Sha256Utils.hashFile(File(root.physicalRootPath, target.trimStart('/')))
        val entry = FileEntry(
            uuid = id, workspaceRootUuid = rootId, parentUuid = parent.uuid, name = name,
            hash = hash, mimeType = mime, sizeBytes = stat.size, isDirectory = directory,
            physicalRootPath = root.physicalRootPath, materializedPath = target,
            createdAt = System.currentTimeMillis(), updatedAt = stat.lastModified,
        )
        try {
            withContext(NonCancellable) { dao.insertAbort(entry) }
        } catch (failure: Throwable) {
            try {
                withContext(NonCancellable) { backend.deleteForTransfer(target, stat, stat.sha256) }
            } catch (rollback: Exception) {
                failure.addSuppressed(rollback)
            }
            throw failure
        }
        entry
    }.also { entry ->
        if (DocumentReferenceExtractor.supports(entry)) {
            try {
                indexEvents.publish(FileIndexEvent.Changed(rootId, id, entry.hash, entry.updatedAt.coerceAtLeast(1)))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                InfinityLogger.logError("DesktopWorkspace.IndexCreatedFile", failure)
            }
        }
    }

    override suspend fun permanentDelete(workspaceRootUuid: String, uuid: String) =
        remove(workspaceRootUuid, uuid, null)

    override suspend fun permanentDeleteIfHash(workspaceRootUuid: String, uuid: String, expectedSha256: String) =
        remove(workspaceRootUuid, uuid, expectedSha256)

    override suspend fun permanentDeleteEmptyDirectory(workspaceRootUuid: String, uuid: String) =
        remove(workspaceRootUuid, uuid, null, emptyDirectoryOnly = true)

    private suspend fun remove(rootId: String, id: String, expected: String?, emptyDirectoryOnly: Boolean = false) = mutate(rootId) { root, backend ->
        val entry = dao.getActiveByUuid(rootId, id) ?: return@mutate
        require(id != rootId) { "不能删除工作区根目录" }
        val source = entry.materializedPath
        val stat = backend.stat(source) ?: throw ExternalFolderException("NOT_FOUND", "工作区条目不存在")
        val ids = dao.getSubtree(rootId, source, false).map { it.uuid }.plus(id).distinct()
        val parent = File(root.physicalRootPath, source.substringBeforeLast('/').trimStart('/')).toPath()
        val sourceName = source.substringAfterLast('/')
        val stagedName = ".infinity-delete-" + UUID.randomUUID()
        val staging = parent.resolve(stagedName)
        withContext(NonCancellable) {
            backend.validateTree(source)
            DesktopRestoreFileOps.createTransactionRoot(parent, stagedName)
            val stagingKey = PersistentFileIdentity.read(staging)
            val stagedFile = staging.resolve(sourceName)
            val stagedBackend = DesktopExternalFolderBackend(staging.toFile())
            val stagedPath = "/$sourceName"
            try {
                DesktopRestoreFileOps.moveTreeBetween(parent, sourceName, staging, sourceName)
                val staged = stagedBackend.stat(stagedPath)
                if (staged == null || staged.identity != stat.identity) {
                    throw ExternalFolderException("CONFLICT", "工作区条目身份已变化")
                }
                if (emptyDirectoryOnly && (!staged.isDirectory || stagedBackend.list(stagedPath).isNotEmpty())) {
                    throw ExternalFolderException("CONFLICT", "目录已被修改或仍有子项")
                }
                if (expected != null) {
                    if (staged.isDirectory || !stagedBackend.digest(stagedPath).equals(expected, ignoreCase = true)) {
                        throw ExternalFolderException("CONFLICT", "工作区内容版本已变化")
                    }
                }
                deleteIndexedEntries(rootId, ids)
            } catch (failure: Throwable) {
                runCatching {
                    if (Files.exists(stagedFile, NOFOLLOW_LINKS)) {
                        DesktopRestoreFileOps.moveTreeBetween(staging, sourceName, parent, sourceName)
                    }
                    DesktopRestoreFileOps.deleteTree(parent, stagedName, stagingKey, marker = null, expectedInventory = emptySet())
                }.onFailure(failure::addSuppressed)
                throw failure
            }
            try {
                if (emptyDirectoryOnly) stagedBackend.deleteForTransfer(stagedPath, stat, expected)
                else stagedBackend.delete(stagedPath, expected)
                DesktopRestoreFileOps.deleteTree(parent, stagedName, stagingKey, marker = null, expectedInventory = emptySet())
            } catch (failure: Exception) {
                InfinityLogger.logError("DesktopWorkspace.RemoveStaging", failure)
            }
        }
    }

    override suspend fun rollbackCreatedEntry(workspaceRootUuid: String, uuid: String) = permanentDelete(workspaceRootUuid, uuid)
    override suspend fun confirmCreatedEntry(workspaceRootUuid: String, uuid: String) = Unit

    override suspend fun updateParent(workspaceRootUuid: String, uuid: String, newParentUuid: String) {
        val source = requireNotNull(dao.getActiveByUuid(workspaceRootUuid, uuid))
        check(relocate(workspaceRootUuid, uuid, newParentUuid, source.name, source.name, null) is RenameResult.Success)
    }

    override suspend fun rename(workspaceRootUuid: String, uuid: String, newName: String, expectedName: String?): RenameResult {
        val source = dao.getActiveByUuid(workspaceRootUuid, uuid) ?: return RenameResult.NotFound
        val parent = source.parentUuid ?: throw IllegalArgumentException("不能改名工作区根目录")
        return relocate(workspaceRootUuid, uuid, parent, newName, expectedName, null)
    }

    override suspend fun relocate(
        workspaceRootUuid: String, uuid: String, newParentUuid: String, newName: String,
        expectedName: String?, expectedHash: String?,
    ): RenameResult = mutate(workspaceRootUuid) { _, backend ->
        val source = dao.getActiveByUuid(workspaceRootUuid, uuid) ?: return@mutate RenameResult.NotFound
        require(uuid != workspaceRootUuid) { "不能移动工作区根目录" }
        if (expectedName != null && expectedName != source.name) return@mutate RenameResult.Conflict(expectedName, source.name)
        if (expectedHash != null && expectedHash != source.hash) return@mutate RenameResult.Conflict(expectedHash, source.hash)
        val path = childPath(requireDirectory(workspaceRootUuid, newParentUuid), newName)
        val old = source.materializedPath
        if (path == old) return@mutate RenameResult.Success(source.name, source.hash, source.updatedAt, false)
        require(!path.startsWith("$old/")) { "目标位于源目录内" }
        val descendants = dao.getSubtree(workspaceRootUuid, old, false).filter { it.uuid != uuid }
        backend.move(old, path)
        try {
            withContext(NonCancellable) {
                dao.updateAll(listOf(source.copy(parentUuid = newParentUuid, name = newName, materializedPath = path)) +
                    descendants.map { it.copy(materializedPath = path + it.materializedPath.removePrefix(old)) })
            }
        } catch (failure: Throwable) {
            try { withContext(NonCancellable) { backend.move(path, old) } } catch (rollback: Exception) { failure.addSuppressed(rollback) }
            throw failure
        }
        RenameResult.Success(newName, source.hash, source.updatedAt, true)
    }

    override suspend fun getNextSeqForDate(dateKey: String) = database.workspaceSeqDao().getNextSeqForDate(dateKey)
    override suspend fun resetAllRAGStatus(workspaceRootUuid: String) = dao.resetAllRAGStatus(workspaceRootUuid)

    private suspend fun DesktopExternalFolderBackend.digest(path: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        readStream(path, Long.MAX_VALUE) { input ->
            DigestInputStream(input, digest).transferTo(OutputStream.nullOutputStream())
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun requireDirectory(root: String, id: String): FileEntry =
        checkNotNull(dao.getActiveByUuid(root, id)?.takeIf { it.isDirectory }) { "父目录不存在" }

    private fun childPath(parent: FileEntry, name: String): String {
        require(name.isNotBlank() && name !in setOf(".", "..") && '/' !in name && '\\' !in name && '\u0000' !in name)
        return parent.materializedPath.trimEnd('/') + "/" + name
    }

    private suspend fun <T> mutate(rootId: String, action: suspend (FileEntry, DesktopExternalFolderBackend) -> T): T =
        withContext(Dispatchers.IO) {
            executionGate.withWorkspaceAdmission(rootId) {
                val root = requireDirectory(rootId, rootId)
                val path = File(root.physicalRootPath).toPath()
                WorkspaceMutationCoordinator.withIndexedMutation(path, root.hash) {
                    requireWritable()
                    action(root, DesktopExternalFolderBackend(path.toFile()))
                }
            }
        }
}
