package com.promenar.infinity.desktop

import com.promenar.infinity.data.generation.ResolvedRemoteMount
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.ExternalMountEntity
import com.promenar.infinity.data.local.db.entity.ExternalSnapshotEntity
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.ssh.SftpRuntimeMountTransport
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.SftpExternalFolderBackend
import com.promenar.infinity.data.storage.externalSnapshotMime
import com.promenar.infinity.data.storage.externalStreamHash
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.*
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.ui.chat.manager.skills.BuiltinWorkspaceVersionSnapshots
import java.io.InputStream
import java.io.OutputStream
import java.net.URLConnection
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** 从当前会话已登记的挂载构建访问后端，每次操作再次核验别名与身份。 */
internal class DesktopS2Mounts(
    private val graph: DesktopAppGraph,
    private val ssh: SshRuntime,
    private val workspace: DesktopS2WorkspaceRepository,
) : ExternalWorkspaceAccess {
    private val dao = graph.database.externalMountDao()
    private val snapshots = DesktopMountSnapshots(graph.database, workspace)
    private val versions = BuiltinWorkspaceVersionSnapshots(4 * 1024 * 1024)
    private data class Target(val mount: ExternalMount, val path: String, val files: ExternalFolderBackend)

    override fun observeMounts(sessionId: String) = dao.observeVisible(sessionId).map { rows -> rows.map { it.mount() } }
    override suspend fun visible(sessionId: String) = dao.visible(sessionId).map { it.mount() }
    override suspend fun resolveUuid(sessionId: String, uuid: String) =
        ExternalMountPaths.uuidPath(uuid, visible(sessionId) + listOfNotNull(workspaceMount(sessionId)))

    override suspend fun workspaceMount(sessionId: String): ExternalMount? = when (val resolved = graph.resolveS2Workspace(sessionId)) {
        is SessionWorkspace.Directory -> ExternalMount(
            ExternalMountPaths.workspaceMountId(resolved.workspace.id), ExternalMountPaths.WORKSPACE_ALIAS,
            ExternalMountPaths.WORKSPACE_SOURCE, resolved.workspace.id, sessionId, 0L,
        )
        is SessionWorkspace.Unavailable -> ExternalMount(
            ExternalMountPaths.workspaceMountId(resolved.workspaceId), ExternalMountPaths.WORKSPACE_ALIAS,
            ExternalMountPaths.WORKSPACE_SOURCE, resolved.workspaceId, sessionId, 0L, resolved.reason,
        )
        SessionWorkspace.Private -> null
    }

    override suspend fun entry(sessionId: String, path: String): FileEntry? {
        val target = target(sessionId, path)
        val stat = target.files.stat(target.path) ?: return null
        return target.entry(stat)
    }

    override suspend fun list(sessionId: String, virtualPath: String): List<ExternalFolderEntry> {
        if (virtualPath == "/mnt") return visible(sessionId).map { ExternalFolderEntry("/mnt/${it.alias}", it.alias, true, 0, it.createdAt) }
        val target = target(sessionId, virtualPath)
        return target.files.list(target.path).map { it.copy(path = ExternalMountPaths.virtualPath(target.mount, it.path)) }
    }

    override suspend fun read(sessionId: String, virtualPath: String, maxBytes: Long): ByteArray {
        val target = target(sessionId, virtualPath)
        val generation = versions.generation()
        val bytes = target.files.read(target.path, maxBytes)
        versions.remember(BuiltinWorkspaceVersionSnapshots.Key(target.mount.id, target.path, Sha256Utils.hash(bytes)), bytes, generation)
        return bytes
    }

    override suspend fun <T> readStream(sessionId: String, virtualPath: String, maxBytes: Long, consume: suspend (InputStream) -> T): T {
        val target = target(sessionId, virtualPath)
        return target.files.readStream(target.path, maxBytes, consume)
    }

    override suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?, createOnly: Boolean): FileEntry {
        val target = target(sessionId, path, true)
        return target.entry(target.files.write(target.path, bytes, expectedSha256, createOnly))
    }

    override suspend fun createDirectory(sessionId: String, path: String): FileEntry {
        val target = target(sessionId, path, true)
        return target.entry(target.files.createDirectory(target.path))
    }

    override suspend fun delete(sessionId: String, path: String, expectedSha256: String?) {
        val target = target(sessionId, path, true)
        target.files.delete(target.path, expectedSha256)
    }

    override suspend fun version(sessionId: String, path: String, hash: String): ByteArray? {
        val target = target(sessionId, path)
        return versions.get(BuiltinWorkspaceVersionSnapshots.Key(target.mount.id, target.path, hash))
    }

    override fun backend(sessionId: String, mountIds: Map<String, String>): ExternalFolderBackend =
        object : ExternalFolderBackend {
            private suspend fun <T> bound(block: suspend () -> T): T = withContext(ExternalMountOperationBindings(mountIds)) { block() }
            override suspend fun stat(path: String) = bound {
                val target = target(sessionId, path)
                target.files.stat(target.path)?.copy(path = path)
            }
            override suspend fun list(path: String) = bound { list(sessionId, path) }
            override suspend fun read(path: String, maxBytes: Long) = bound { read(sessionId, path, maxBytes) }
            override suspend fun <T> readStream(path: String, maxBytes: Long, consume: suspend (InputStream) -> T): T =
                bound { readStream(sessionId, path, maxBytes, consume) }
            override suspend fun write(path: String, content: ByteArray, expectedSha256: String?, createOnly: Boolean) = bound {
                val target = target(sessionId, path, true)
                target.files.write(target.path, content, expectedSha256, createOnly).copy(path = path)
            }
            override suspend fun writeStream(path: String, expectedSize: Long, createOnly: Boolean, produce: suspend (OutputStream) -> Unit) = bound {
                val target = target(sessionId, path, true)
                target.files.writeStream(target.path, expectedSize, createOnly, produce).copy(path = path)
            }
            override suspend fun createDirectory(path: String) = bound {
                val target = target(sessionId, path, true)
                target.files.createDirectory(target.path).copy(path = path)
            }
            override suspend fun delete(path: String, expectedSha256: String?) = bound { delete(sessionId, path, expectedSha256) }
            override suspend fun move(sourcePath: String, targetPath: String) = bound {
                val source = target(sessionId, sourcePath, true)
                val destination = target(sessionId, targetPath, true)
                require(source.mount.id == destination.mount.id) { "移动目标必须属于同一挂载" }
                source.files.move(source.path, destination.path)
            }
        }

    override suspend fun addSaf(alias: String, sessionId: String, treeUri: String, grantFlags: Int): ExternalMount =
        unsupported("SAF 仅在 Android 使用")
    override suspend fun reauthorize(mountId: String, treeUri: String, grantFlags: Int) {
        unsupported("SAF 仅在 Android 使用")
    }

    override suspend fun addRealPath(alias: String, sessionId: String, source: String): ExternalMount =
        attach(alias, sessionId, "real_path", DesktopWorkspaceAccess.root(source).path, false)

    override suspend fun addSftpRemote(alias: String, sessionId: String, spec: SftpRemoteMountSpec, readOnly: Boolean): ExternalMount =
        attach(alias, sessionId, ExternalMountPaths.SFTP_REMOTE_SOURCE, SftpRemoteMountSpec.encode(spec.normalized()), readOnly)

    private suspend fun attach(alias: String, session: String, type: String, source: String, readOnly: Boolean): ExternalMount {
        require(alias.matches(Regex("[\\p{L}\\p{N}_-]{1,64}"))) { "挂载别名无效" }
        require(graph.database.sessionDao().getById(session) != null) { "会话不存在" }
        val row = ExternalMountEntity(UUID.randomUUID().toString(), alias, type, source, session, readOnly, System.currentTimeMillis())
        dao.insert(row)
        return row.mount()
    }

    override suspend fun remove(mountId: String) = dao.delete(mountId)
    override suspend fun deleteSessionMounts(sessionId: String) { visible(sessionId).forEach { remove(it.id) } }
    override suspend fun refresh(sessionId: String) { visible(sessionId) }

    override suspend fun importSnapshot(sessionId: String, workspaceRootUuid: String, virtualPath: String): String {
        val claimed = workspace.ensureSessionRoot(sessionId)
        require(claimed.uuid == workspaceRootUuid)
        val source = target(sessionId, virtualPath)
        return snapshots.create(
            source.mount, source.path, source.files, claimed.uuid, 4L * 1024 * 1024,
            // 会话目录的虚拟挂载没有可供快照外键引用的挂载记录。
            trackSource = source.mount.sourceType != ExternalMountPaths.WORKSPACE_SOURCE,
        )
    }

    override suspend fun snapshotChanged(sessionId: String, virtualPath: String): Boolean {
        val source = target(sessionId, virtualPath)
        return snapshots.changed(source.mount, source.path, source.files)
    }

    internal fun remoteBackend(sessionId: String, binding: ResolvedRemoteMount): SftpExternalFolderBackend =
        SftpExternalFolderBackend(binding.mount, binding.spec, graph.paths.cachesDir.resolve("sftp-staging")) {
            val host = ssh.hostSnapshot(binding.spec.hostAlias)
            if (host.executionIdentity() != binding.identity) {
                throw ExternalFolderException("HOST_AUTHORIZATION_CHANGED", "SSH 主机绑定已变化")
            }
            SftpRuntimeMountTransport(ssh, "agent:$sessionId", binding.spec.hostAlias, host)
        }

    private suspend fun target(session: String, raw: String, writing: Boolean = false): Target {
        val path = ExternalFolderPaths.normalize(raw)
        val parsed = ExternalMountPaths.parse(path)
        val mount = if (parsed == null) workspaceMount(session) else visible(session).singleOrNull { it.alias == parsed.first }
        if (mount == null) throw ExternalFolderException("NOT_FOUND", "会话中没有该挂载")
        if (mount.unavailableReason != null) throw ExternalFolderException("UNAVAILABLE", mount.unavailableReason)
        val pinned = currentCoroutineContext()[ExternalMountOperationBindings]?.mountIds
        if (!pinned.isNullOrEmpty() && pinned[mount.alias] != mount.id) throw ExternalFolderException("CONFLICT", "批准的挂载身份已改变")
        if (writing && mount.readOnly) throw ExternalFolderException("READ_ONLY", "挂载为只读")
        val files = when (mount.sourceType) {
            "real_path" -> DesktopExternalFolderBackend(DesktopWorkspaceAccess.root(mount.sourceId))
            ExternalMountPaths.WORKSPACE_SOURCE -> {
                val resolved = graph.resolveS2Workspace(session) as? SessionWorkspace.Directory
                    ?: throw ExternalFolderException("UNAVAILABLE", "当前工作区不可用")
                graph.sessionWorkspaceResolver.backend(resolved)
            }
            ExternalMountPaths.SFTP_REMOTE_SOURCE -> {
                val spec = SftpRemoteMountSpec.decode(mount.sourceId)
                    ?: throw ExternalFolderException("INVALID_MOUNT_SPEC", "远程挂载配置无效")
                val host = ssh.hostSnapshot(spec.hostAlias)
                SftpExternalFolderBackend(mount, spec, graph.paths.cachesDir.resolve("sftp-staging")) {
                    SftpRuntimeMountTransport(ssh, "agent:$session", spec.hostAlias, host)
                }
            }
            else -> unsupported("当前桌面制品未开放此挂载来源")
        }
        return Target(mount, parsed?.second ?: path, files)
    }

    private fun Target.entry(stat: ExternalFolderEntry): FileEntry = FileEntry(
        uuid = ExternalMountPaths.uuid(mount, path),
        parentUuid = path.takeUnless { it == "/" }?.substringBeforeLast('/')?.ifEmpty { "/" }?.let { ExternalMountPaths.uuid(mount, it) },
        name = if (path == "/" && mount.alias.isNotEmpty()) mount.alias else stat.name,
        hash = stat.sha256.orEmpty(), isDirectory = stat.isDirectory, sizeBytes = stat.size,
        physicalRootPath = "", materializedPath = ExternalMountPaths.virtualPath(mount, path),
        createdAt = stat.lastModified, updatedAt = stat.lastModified,
    )

    private fun ExternalMountEntity.mount() = ExternalMount(id, alias, sourceType, sourceId, scopeKey, createdAt, unavailableReason, readOnly)
    private fun unsupported(message: String): Nothing = throw ExternalFolderException("UNSUPPORTED", message)
}

/** 后端工具与资料库共用工作区快照写入和来源校验。 */
internal class DesktopMountSnapshots(
    database: InfinityDatabase,
    private val workspace: IWorkspaceRepository,
) {
    private val dao = database.externalMountDao()

    suspend fun create(
        mount: ExternalMount,
        sourcePath: String,
        source: ExternalFolderBackend,
        rootUuid: String,
        maxBytes: Long,
        trackSource: Boolean = true,
    ): String = withContext(Dispatchers.IO) {
        val stat = source.stat(sourcePath) ?: throw ExternalFolderException("NOT_FOUND", "源文件不存在")
        if (stat.isDirectory) throw ExternalFolderException("INVALID_PATH", "仅支持导入单个文件快照")
        val bytes = source.readStream(sourcePath, maxBytes) { it.readBytes() }
        val hash = Sha256Utils.hash(bytes)
        val verified = source.stat(sourcePath)
        if (verified != stat || bytes.size.toLong() != stat.size ||
            (!stat.sha256.isNullOrEmpty() && !stat.sha256.equals(hash, ignoreCase = true))
        ) {
            throw ExternalFolderException("CONFLICT", "读取期间源文件发生变化，请重试")
        }

        val originalName = stat.name.ifBlank { sourcePath.substringAfterLast('/') }
        val fileUuid = UUID.randomUUID().toString()
        val prefix = "${Sha256Utils.hash(mount.id).take(8)}-$fileUuid"
        val candidate = "$prefix-$originalName"
        val name = if (candidate.encodeToByteArray().size <= 255) candidate else {
            val extension = originalName.substringAfterLast('.', "")
            if (extension.length in 1..16) "$prefix.$extension" else prefix
        }
        val mimeType = externalSnapshotMime(originalName).let { byName ->
            if (byName == "application/octet-stream") URLConnection.guessContentTypeFromStream(bytes.inputStream()) ?: byName
            else byName
        }

        currentCoroutineContext().ensureActive()
        // 一旦开始写入，完成条目与回执发布或回滚，避免取消留下无法追踪的文件。
        withContext(NonCancellable) {
            val entry = workspace.createFileInWorkspaceStreaming(
                rootUuid, fileUuid, name, mimeType, rootUuid, "/$name", bytes.size.toLong(),
            ) { output -> output.write(bytes) }
            try {
                workspace.confirmCreatedEntry(rootUuid, entry.uuid)
                if (trackSource) {
                    dao.putSnapshot(
                        ExternalSnapshotEntity(
                            mount.id, sourcePath, rootUuid, entry.uuid, stat.lastModified, hash, System.currentTimeMillis(),
                        ),
                    )
                }
            } catch (failure: Exception) {
                runCatching { workspace.rollbackCreatedEntry(rootUuid, entry.uuid) }.onFailure(failure::addSuppressed)
                throw failure
            }
            entry.uuid
        }
    }

    suspend fun changed(mount: ExternalMount, sourcePath: String, source: ExternalFolderBackend): Boolean =
        withContext(Dispatchers.IO) {
            val latest = dao.snapshots(mount.id, sourcePath).maxByOrNull { it.importedAt } ?: return@withContext false
            try {
                val stat = source.stat(sourcePath) ?: return@withContext true
                if (stat.isDirectory || stat.lastModified != latest.sourceModified) return@withContext true
                val entry = workspace.getByUuid(latest.workspaceRootUuid, latest.fileUuid)
                // 回执存储摘要，原始大小可从仍对应此摘要的工作区条目取得。
                if (entry != null && entry.hash == latest.contentHash && entry.sizeBytes != stat.size) return@withContext true
                source.readStream(sourcePath, stat.size, ::externalStreamHash) != latest.contentHash
            } catch (failure: ExternalFolderException) {
                when (failure.code) {
                    "NOT_FOUND", "NOT_DIRECTORY", "TOO_LARGE", "CONFLICT", "IS_DIRECTORY" -> true
                    else -> throw failure
                }
            }
        }
}
