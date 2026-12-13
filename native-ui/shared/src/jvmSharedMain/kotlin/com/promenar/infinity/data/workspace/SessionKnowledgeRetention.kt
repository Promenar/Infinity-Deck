package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.files.platformIndexableFile
import com.promenar.infinity.data.local.db.isInPlatformDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.files.ResourceFileOperations
import com.promenar.infinity.data.files.copyTree
import com.promenar.infinity.data.files.safeTransferRootName
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.FileIndexEvent
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.repository.WorkspaceMutationCoordinator
import com.promenar.infinity.data.session.SessionDeletionTarget
import com.promenar.infinity.data.storage.platformExternalFolderBackend
import com.promenar.infinity.data.storage.RealPathFileSystem
import com.promenar.infinity.data.storage.BoundRealPathDirectory
import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import com.promenar.infinity.data.storage.externalSnapshotMime
import com.promenar.infinity.data.storage.streamHash
import com.promenar.infinity.domain.files.DefaultResourceUriCodec
import com.promenar.infinity.domain.files.FileRef
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.time.Clock
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 暂存目录与知识库同卷。仅在删除事务内改名并发布对应的 Room 文件树。 */
internal class SessionKnowledgeRetention(
    private val database: InfinityDatabase,
    private val ensureKnowledgeRoot: suspend () -> FileEntry,
    private val verifyRoot: (Path, String) -> Unit,
    private val indexEvents: FileIndexEventSink,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val fileSystem: RealPathFileSystem = defaultRealPathFileSystem(),
) {
    @Serializable
    private data class Receipt(
        val rootId: String, val rootHash: String, val directoryId: String? = null, val identity: String? = null,
    )
    private data class Operation(val id: String, val phase: String, val path: String, val receipt: Receipt)

    private val operations = ResourceFileOperations(database)
    private fun backend(path: Path) = platformExternalFolderBackend(path.toFile(), fileSystem)

    suspend fun prepare(target: SessionDeletionTarget, title: String): RetainedSessionWorkspace? {
        verifyRoot(target.physicalRoot, target.rootIdentity)
        val source = backend(target.physicalRoot)
        source.validateTree("/")
        if (source.list("/").isEmpty()) return null
        val root = ensureKnowledgeRoot()
        val rootPath = rootPath(root)
        val now = clock.millis().coerceAtLeast(1)
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(clock.zone).format(clock.instant())
        val label = "归档会话-${safeTransferRootName(title).take(44)}-$stamp-${UUID.randomUUID().toString().take(8)}"
        val path = "/$label"
        val prepared = Receipt(root.uuid, root.hash)
        val id = operations.begin(TYPE, FileRef("session:${target.sessionId}", "/"), FileRef("kb", path), target.sessionId,
            payload = Json.encodeToString(prepared))
        val staging = stagePath(rootPath, id)
        val payload = staging.resolve(PAYLOAD)
        var receipt: Receipt? = null
        val destination = rootPath.resolve(label)
        suspend fun discard(): Boolean {
            if (operations.isCommitted(id)) return false
            val expected = receipt?.identity
            if (expected != null && Files.exists(destination, NOFOLLOW_LINKS)) {
                check(PersistentFileIdentity.read(destination) == expected) { "归档目标身份已变化" }
                removeOwnedTree(destination)
            }
            removeOwnedTree(staging)
            return true
        }
        try {
            Files.createDirectory(staging)
            copyTree(source, "/", backend(staging), "/$PAYLOAD")
            val rows = entries(root, backend(staging), "/$PAYLOAD", path, now)
            val proof = prepared.copy(directoryId = rows.first().uuid, identity = PersistentFileIdentity.read(payload))
            receipt = proof
            operations.phase(id, "staged", Json.encodeToString(proof))
            return RetainedSessionWorkspace(
                workspaceId = root.uuid, displayName = label, archivePath = path,
                rollback = {
                    if (discard()) operations.finish(id)
                },
                aroundCommit = { commit ->
                    WorkspaceMutationCoordinator.withIndexedMutation(rootPath, root.hash) {
                        try {
                            commit()
                        } catch (failure: Throwable) {
                            withContext(NonCancellable) {
                                runCatching { discard() }.exceptionOrNull()?.let(failure::addSuppressed)
                            }
                            throw failure
                        }
                    }
                },
                register = {
                    check(database.isInPlatformDatabaseTransaction()) { "知识库归档须与会话删除在同一个 Room 事务提交" }
                    verifyRoot(rootPath, root.hash)
                    check(!Files.exists(destination, NOFOLLOW_LINKS)) { "会话归档目标已存在" }
                    check(PersistentFileIdentity.read(payload) == proof.identity) { "归档暂存身份已变化" }
                    moveIntoKnowledge(rootPath, staging.fileName.toString(), label)
                    syncDirectory(rootPath)
                    syncDirectory(staging)
                    database.fileEntryDao().insertAllAbort(rows)
                    operations.phase(id, "committed")
                },
                afterCommit = {
                    removeOwnedTree(staging)
                    // 事务标记保留到索引请求接收，重启后可以重复投递。
                    try { publish(Operation(id, "committed", path, proof)) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { }
                },
            )
        } catch (failure: Throwable) {
            runCatching {
                if (discard()) operations.finish(id)
            }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    /** 启动时先撤销未发布的物理归档，再启动普通工作区协调。 */
    suspend fun recoverPhysical() {
        for (op in pending()) {
            val root = database.fileEntryDao().getActiveByUuid(op.receipt.rootId, op.receipt.rootId)
            if (root == null || root.hash != op.receipt.rootHash) {
                if (op.phase == "committed") continue
                error("归档日志引用的知识库根身份已变化或缺失")
            }
            val rootPath = rootPath(root)
            val stage = stagePath(rootPath, op.id)
            if (op.phase != "committed" && op.receipt.identity != null) {
                val final = rootPath.resolve(op.path.removePrefix("/"))
                if (Files.exists(final, NOFOLLOW_LINKS)) {
                    check(PersistentFileIdentity.read(final) == op.receipt.identity) { "会话归档恢复遇到不同身份的目录" }
                    removeOwnedTree(final)
                }
            }
            removeOwnedTree(stage)
            if (op.phase != "committed") operations.finish(op.id)
        }
    }

    suspend fun resumeIndexing() {
        var failure: Exception? = null
        for (op in pending().filter { it.phase == "committed" }) {
            try { publish(op) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                val first = failure
                if (first == null) failure = error else if (first !== error) first.addSuppressed(error)
            }
        }
        failure?.let { throw it }
    }

    private suspend fun publish(op: Operation) {
        val receipt = op.receipt
        val dao = database.fileEntryDao()
        val root = dao.getActiveByUuid(receipt.rootId, receipt.rootId)
        check(root?.hash == receipt.rootHash) { "归档索引日志引用的知识库根身份已变化" }
        val directory = dao.getActiveByUuid(receipt.rootId, checkNotNull(receipt.directoryId))
        if (directory != null) {
            val rows = dao.getAllStatesByWorkspaceRootForCleanup(receipt.rootId)
            val children = rows.groupBy(FileEntry::parentUuid)
            suspend fun visit(parent: FileEntry) {
                for (row in children[parent.uuid].orEmpty().filterNot(FileEntry::inRecycleBin)) {
                    if (row.isDirectory) visit(row)
                    else if (platformIndexableFile(row.mimeType, row.name)) {
                        indexEvents.publish(FileIndexEvent.Changed(receipt.rootId, row.uuid, row.hash, row.updatedAt.coerceAtLeast(1)))
                    }
                }
            }
            visit(directory)
        }
        operations.finish(op.id)
    }

    private suspend fun pending(): List<Operation> = database.runInDatabaseTransaction {
        database.withReadSql("""SELECT operation_id, phase, target_uri, payload_json
            FROM resource_file_ops WHERE op_type = ?""", arrayOf(TYPE)) { cursor ->
            buildList {
                while (cursor.step()) {
                    val path = DefaultResourceUriCodec.parse(cursor.getString(2)).path.displayPath
                    check(path.startsWith("/归档会话-") && path.count { it == '/' } == 1) { "会话归档日志目标无效" }
                    add(Operation(cursor.getString(0), cursor.getString(1), path, Json.decodeFromString(cursor.getString(3))))
                }
            }
        }
    }

    private suspend fun entries(
        root: FileEntry, staging: com.promenar.infinity.domain.storage.ExternalFolderBackend,
        stagedPath: String, finalPath: String, now: Long,
    ): List<FileEntry> {
        val rows = mutableListOf<FileEntry>()
        suspend fun scan(from: String, to: String, parent: String) {
            val entry = checkNotNull(staging.stat(from)) { "归档暂存条目已变化" }
            val name = to.substringAfterLast('/')
            val id = UUID.randomUUID().toString()
            rows += FileEntry(uuid = id, workspaceRootUuid = root.uuid, parentUuid = parent, name = name,
                hash = if (entry.isDirectory) "" else staging.streamHash(from), sizeBytes = entry.size,
                mimeType = if (entry.isDirectory) null else externalSnapshotMime(name), isDirectory = entry.isDirectory,
                physicalRootPath = root.physicalRootPath, materializedPath = to, createdAt = now, updatedAt = now)
            if (entry.isDirectory) for (child in staging.list(from)) scan(child.path, "$to/${child.name}", id)
        }
        scan(stagedPath, finalPath, root.uuid)
        return rows
    }

    private fun moveIntoKnowledge(rootPath: Path, stageName: String, destination: String) {
        val opened = mutableListOf<BoundRealPathDirectory>()
        try {
            var root = fileSystem.openFileSystemRoot().also { opened += it }
            for (part in rootPath) root = root.openDirectory(part.toString()).also { opened += it }
            root.openDirectory(stageName).use { stage -> stage.moveNew(PAYLOAD, root, destination) }
        } finally { opened.asReversed().forEach { it.close() } }
    }

    private fun rootPath(root: FileEntry): Path =
        java.io.File(root.physicalRootPath).canonicalFile.toPath().also { verifyRoot(it, root.hash) }

    private fun stagePath(root: Path, id: String): Path {
        check(UUID.fromString(id).toString() == id) { "归档操作标识无效" }
        return root.resolve(".infinity-archive-$id")
    }

    private fun removeOwnedTree(path: Path) {
        if (Files.exists(path, NOFOLLOW_LINKS)) {
            check(!Files.isSymbolicLink(path)) { "归档目录身份无效" }
            Files.walk(path).use { nodes -> nodes.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
        }
    }

    private fun syncDirectory(path: Path) {
        java.nio.channels.FileChannel.open(path, java.nio.file.StandardOpenOption.READ).use { it.force(true) }
    }

    private companion object {
        const val TYPE = "session_archive"
        const val PAYLOAD = "payload"
    }
}
