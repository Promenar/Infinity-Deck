package com.promenar.infinity.desktop

import com.promenar.infinity.data.generation.ResolvedRemoteMount
import com.promenar.infinity.data.knowledge.KnowledgeAccessTarget
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.entity.ExternalMountEntity
import com.promenar.infinity.data.local.db.entity.ExternalSnapshotEntity
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.FileIndexEvent
import com.promenar.infinity.data.rag.RetrievalScopeResolver
import com.promenar.infinity.data.repository.WorkspaceTextContentPolicy
import com.promenar.infinity.data.repository.WorkspaceTextOperation
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.session.verifyPlatformSessionWorkspaceIdentity
import com.promenar.infinity.data.ssh.SftpRuntimeMountTransport
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.SftpExternalFolderBackend
import com.promenar.infinity.data.storage.externalSnapshotMime
import com.promenar.infinity.data.storage.externalStreamHash
import com.promenar.infinity.data.storage.isKnowledgeBaseSource
import com.promenar.infinity.data.storage.requireWritable
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.repository.RenameResult
import com.promenar.infinity.domain.repository.WriteResult
import com.promenar.infinity.domain.storage.*
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.LOCAL_RECORDING_MIME
import com.promenar.infinity.recording.recordingLibraryDocumentLock
import com.promenar.infinity.startup.StartupIsolationException
import com.promenar.infinity.startup.StartupWriteBarrier
import com.promenar.infinity.ui.chat.manager.skills.BuiltinWorkspaceVersionSnapshots
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeWorkspaceMounts
import com.promenar.infinity.ui.chat.manager.skills.PrivateWorkspaceTransferBackend
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URLConnection
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 从当前会话已登记的挂载构建访问后端，每次操作再次核验别名与身份。 */
internal class DesktopS2Mounts(
    private val graph: DesktopAppGraph,
    private val ssh: SshRuntime,
    private val workspace: DesktopS2WorkspaceRepository,
    private val executionGate: SessionExecutionGate,
    private val knowledgeBaseAllowed: suspend (String, String) -> Boolean,
) : ExternalWorkspaceAccess, KnowledgeWorkspaceMounts {
    // 资料库和工具共用挂载元数据写锁，审批复核期间不能移除或替换挂载。
    internal val mountMutex = Mutex()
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
        if (ExternalFolderPaths.normalize(path) == "/mnt") return FileEntry(
            uuid = ExternalMountPaths.ROOT_UUID, parentUuid = null, name = "mnt", hash = "", isDirectory = true,
            physicalRootPath = "", materializedPath = "/mnt", createdAt = 0, updatedAt = 0,
        )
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
        val target = target(sessionId, path)
        val files = target.files
        val receipt = if (files is KnowledgeBackend) {
            files.writeDocument(target.path, bytes, expectedSha256, createOnly, recordingEdit = !createOnly)
        } else {
            if (target.mount.readOnly) fail("READ_ONLY", "挂载为只读")
            files.write(target.path, bytes, expectedSha256, createOnly)
        }
        return target.entry(receipt)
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
                if (source.mount.id != destination.mount.id) fail("UNSUPPORTED", "移动目标必须属于同一挂载")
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

    private suspend fun attach(alias: String, session: String, type: String, source: String, readOnly: Boolean): ExternalMount =
        withContext(Dispatchers.IO) { mountMutex.withLock {
            require(alias.matches(Regex("[\\p{L}\\p{N}_-]{1,64}"))) { "挂载别名无效" }
            require(graph.database.sessionDao().getById(session) != null) { "会话不存在" }
            val mount = ExternalMount(UUID.randomUUID().toString(), alias, type, source, session,
                System.currentTimeMillis(), readOnly = readOnly)
            checkAlias(mount, visible(session))
            dao.insert(mount.entity())
            mount
        } }

    override suspend fun addKnowledgeBase(alias: String, sessionId: String, rootUuid: String): ExternalMount =
        withKnowledgeMountWrite(sessionId) {
            knowledgeBaseRoot(rootUuid)
            requireKnowledgeAccess(sessionId, rootUuid)
            val current = visible(sessionId)
            val matching = current.filter { it.isKnowledgeBaseSource && it.sourceId == rootUuid }
            if (matching.size > 1) fail("CONFLICT", "知识库存在重复挂载")
            matching.singleOrNull()?.let {
                if (!it.readOnly || it.sourceType != ExternalMountPaths.KNOWLEDGE_BASE_SOURCE) {
                    fail("CONFLICT", "已有知识库授权，请通过授权流程变更档位")
                }
                return@withKnowledgeMountWrite it
            }
            val mount = newMount(alias, sessionId, ExternalMountPaths.KNOWLEDGE_BASE_SOURCE, rootUuid, true)
            checkAlias(mount, current)
            StartupWriteBarrier.requireWritable(sessionId = sessionId)
            graph.wave4SysSync.requireWritable()
            dao.insert(mount.entity())
            mount
        }

    /** 在挂载写锁内复核全部批准目标，Room 事务保证整批提交或回滚。 */
    internal suspend fun grantKnowledgeBaseAccess(sessionId: String, targets: List<KnowledgeAccessTarget>): List<ExternalMount> =
        withKnowledgeMountWrite(sessionId) {
            val current = visible(sessionId)
            val pending = current.toMutableList()
            if (targets.map { it.rootUuid }.distinct().size != targets.size) approvalChanged()
            val changes = targets.map { target ->
                knowledgeBaseRoot(target.rootUuid)
                requireKnowledgeAccess(sessionId, target.rootUuid)
                val matching = current.filter { it.isKnowledgeBaseSource && it.sourceId == target.rootUuid }
                val existing = matching.singleOrNull()
                if (matching.size > 1 || (existing != null) != target.alreadyMounted ||
                    existing?.id != target.mountedId || existing?.sourceType != target.mountedSourceType ||
                    existing?.readOnly != target.mountedReadOnly ||
                    existing?.let { it.alias != target.alias || it.sessionId != sessionId } == true ||
                    target.path != "/mnt/${target.alias}"
                ) approvalChanged()
                val source = if (target.readOnly) ExternalMountPaths.KNOWLEDGE_BASE_SOURCE else ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE
                val mount = (existing ?: newMount(target.alias, sessionId, source, target.rootUuid, target.readOnly))
                    .copy(sourceType = source, readOnly = target.readOnly, unavailableReason = null)
                if (mount.alias != target.alias || pending.any { ExternalMountPaths.conflicts(mount, it) }) approvalChanged()
                if (existing != null) pending.remove(existing)
                pending.add(mount)
                existing to mount
            }
            changes.forEach { (_, mount) -> requireKnowledgeAccess(sessionId, mount.sourceId) }
            StartupWriteBarrier.requireWritable(sessionId = sessionId)
            graph.wave4SysSync.requireWritable()
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) {
                graph.database.runInDatabaseTransaction {
                    if (!graph.database.sessionDao().existsById(sessionId) || visible(sessionId) != current) approvalChanged()
                    for ((existing, mount) in changes) {
                        if (existing == mount) continue
                        if (existing == null) dao.insert(mount.entity()) else dao.update(mount.entity())
                    }
                    changes.map { it.second }
                }
            }
        }

    private suspend fun <T> withKnowledgeMountWrite(sessionId: String, action: suspend () -> T): T = withContext(Dispatchers.IO) {
        requireSession(sessionId)
        executionGate.withNewSessionAdmission(sessionId) {
            mountMutex.withLock {
                requireSession(sessionId)
                action()
            }
        }
    }

    private suspend fun requireSession(sessionId: String) {
        if (sessionId.isBlank() || ExternalMountPaths.isLibraryScope(sessionId)) fail("INVALID_SESSION", "挂载必须属于会话")
        if (!graph.database.sessionDao().existsById(sessionId)) fail("NOT_FOUND", "会话不存在")
    }

    private fun newMount(alias: String, sessionId: String, type: String, source: String, readOnly: Boolean) =
        ExternalMount(UUID.randomUUID().toString(), ExternalMountPaths.validateAlias(alias), type, source, sessionId,
            System.currentTimeMillis(), readOnly = readOnly)

    private fun checkAlias(mount: ExternalMount, existing: List<ExternalMount>) {
        if (existing.any { ExternalMountPaths.conflicts(mount, it) }) fail("ALIAS_CONFLICT", "挂载别名已存在")
    }

    private fun approvalChanged(): Nothing = fail("APPROVAL_TARGET_CHANGED", "知识库挂载已变化，请重新申请授权")

    override suspend fun remove(mountId: String) = mountMutex.withLock { dao.delete(mountId) }
    override suspend fun deleteSessionMounts(sessionId: String) {
        if (sessionId.isBlank() || ExternalMountPaths.isLibraryScope(sessionId)) return
        mountMutex.withLock { visible(sessionId).forEach { dao.delete(it.id) } }
    }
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

    private suspend fun resolveMount(session: String, raw: String): Pair<ExternalMount, String> {
        val path = ExternalFolderPaths.normalize(raw)
        val parsed = ExternalMountPaths.parse(path)
        val mount = if (parsed == null) workspaceMount(session) else visible(session).singleOrNull { it.alias == parsed.first }
        if (mount == null) throw ExternalFolderException("NOT_FOUND", "会话中没有该挂载")
        if (mount.unavailableReason != null) throw ExternalFolderException("UNAVAILABLE", mount.unavailableReason)
        val pinned = currentCoroutineContext()[ExternalMountOperationBindings]?.mountIds
        if (!pinned.isNullOrEmpty() && pinned[mount.alias] != mount.id) throw ExternalFolderException("CONFLICT", "批准的挂载身份已改变")
        return mount to (parsed?.second ?: path)
    }

    private suspend fun target(session: String, raw: String, writing: Boolean = false): Target {
        val (mount, path) = resolveMount(session, raw)
        if (writing && !mount.isKnowledgeBaseSource && mount.readOnly) fail("READ_ONLY", "挂载为只读")
        val files = when (mount.sourceType) {
            ExternalMountPaths.KNOWLEDGE_BASE_SOURCE, ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE ->
                knowledgeBackend(session, mount, path, writing)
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
        return Target(mount, path, files)
    }

    private suspend fun requireKnowledgeAccess(sessionId: String, rootUuid: String) {
        requireSession(sessionId)
        if (!knowledgeBaseAllowed(sessionId, rootUuid)) fail("ACCESS_DENIED", "当前会话的资料范围不允许访问该知识库挂载")
    }

    private suspend fun knowledgeBaseRoot(rootUuid: String): File = withContext(Dispatchers.IO) {
        // 与 RoomKnowledgeCatalog.roots() 使用相同的系统会话根身份。
        val registered = graph.database.withReadSql(
            "SELECT 1 FROM sessions WHERE agent_id = ? AND workspace_root_uuid = ? AND workspace_root_uuid != '' LIMIT 1",
            arrayOf(RetrievalScopeResolver.KNOWLEDGE_BASE_AGENT_ID, rootUuid),
        ) { it.step() }
        val root = workspace.getByUuid(rootUuid, rootUuid)
        if (!registered || root == null || root.uuid != rootUuid || root.workspaceRootUuid != rootUuid ||
            root.parentUuid != null || !root.isDirectory || root.inRecycleBin || root.materializedPath != "/" ||
            root.physicalRootPath.isBlank()
        ) fail("UNAVAILABLE", "知识库工作区根身份无效")
        try {
            DesktopWorkspaceAccess.root(root.physicalRootPath).also {
                verifyPlatformSessionWorkspaceIdentity(it.toPath(), root.hash)
            }
        } catch (_: java.io.IOException) {
            fail("UNAVAILABLE", "知识库工作区根路径不可用")
        } catch (_: IllegalStateException) {
            fail("UNAVAILABLE", "知识库工作区根身份已变化")
        } catch (_: SecurityException) {
            fail("UNAVAILABLE", "知识库工作区根身份不可用")
        } catch (_: UnsupportedOperationException) {
            fail("UNAVAILABLE", "知识库工作区根身份不可用")
        }
    }

    private suspend fun knowledgeEntry(mount: ExternalMount, path: String): FileEntry? =
        workspace.getByMaterializedPath(mount.sourceId, path)?.takeIf {
            it.workspaceRootUuid == mount.sourceId && it.materializedPath == path && !it.inRecycleBin
        }

    private suspend fun recordingEntry(mount: ExternalMount, path: String): FileEntry? =
        if (path.endsWith(".md", ignoreCase = true)) knowledgeEntry(mount, path)?.takeIf {
            !it.isDirectory && it.mimeType == LOCAL_RECORDING_MIME
        } else null

    private suspend fun recordingsIn(mount: ExternalMount, parentPath: String): List<FileEntry> {
        val parent = knowledgeEntry(mount, parentPath)?.takeIf { it.isDirectory } ?: return emptyList()
        return workspace.observeChildren(mount.sourceId, parent.uuid).first().filter {
            it.workspaceRootUuid == mount.sourceId && it.parentUuid == parent.uuid && !it.inRecycleBin &&
                !it.isDirectory && it.mimeType == LOCAL_RECORDING_MIME
        }
    }

    private fun FileEntry.audioName() = (if (name.endsWith(".md", ignoreCase = true)) name.dropLast(3) else name) + ".wav"

    private suspend fun recordingForAudio(mount: ExternalMount, path: String): FileEntry? {
        if (!path.endsWith(".wav", ignoreCase = true)) return null
        val name = path.substringAfterLast('/')
        return recordingsIn(mount, path.substringBeforeLast('/').ifEmpty { "/" }).firstOrNull { it.audioName().equals(name, ignoreCase = true) }
    }

    private fun recordingAudio(entry: FileEntry): File? {
        // 录音目录只接受真实会话 UUID，避免把同步文档 ID 当成任意本地路径。
        if (runCatching { UUID.fromString(entry.uuid).toString() }.getOrNull() != entry.uuid) return null
        val file = graph.recordingRuntime.recordingStore.audio(entry.uuid)
        val parent = file.parentFile ?: return null
        return file.takeIf {
            runCatching { DesktopWorkspaceAccess.root(parent.path) }.isSuccess &&
                java.nio.file.Files.isRegularFile(it.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)
        }
    }

    private suspend fun checkKnowledgeMutation(session: String, mount: ExternalMount, path: String, recordingEdit: Boolean): Boolean {
        if (!mount.isKnowledgeBaseSource) fail("INVALID_PATH", "目标不是知识库挂载")
        requireKnowledgeAccess(session, mount.sourceId)
        val root = knowledgeBaseRoot(mount.sourceId)
        if (recordingForAudio(mount, path) != null) fail("READ_ONLY", "录音原始音频为只读")
        val recording = recordingEdit && recordingEntry(mount, path) != null
        if (!recording) mount.requireWritable()
        StartupWriteBarrier.requireWritable(sessionId = session, rootId = mount.sourceId, path = root.path)
        StartupWriteBarrier.requireWritable(sessionId = session, path = File(root, path.trimStart('/')).canonicalPath)
        graph.wave4SysSync.requireWritable()
        return recording
    }

    override suspend fun requireKnowledgeMutation(sessionId: String, path: String, recordingEdit: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val (mount, relative) = resolveMount(sessionId, path)
            checkKnowledgeMutation(sessionId, mount, relative, recordingEdit)
        }

    override suspend fun isKnowledgePathWritable(sessionId: String, path: String): Boolean = try {
        requireKnowledgeMutation(sessionId, path, recordingEdit = true)
        true
    } catch (failure: ExternalFolderException) {
        if (failure.code !in setOf("READ_ONLY", "ACCESS_DENIED")) throw failure
        false
    } catch (_: StartupIsolationException) {
        false
    }

    override suspend fun moveKnowledgeDocument(sessionId: String, source: String, target: String, expectedHash: String?) {
        val from = this.target(sessionId, source, writing = true)
        val to = this.target(sessionId, target, writing = true)
        if (from.mount.id != to.mount.id) fail("UNSUPPORTED", "资料库文档移动必须在同一知识库内")
        val backend = from.files as? KnowledgeBackend ?: fail("INVALID_PATH", "目标不是知识库挂载")
        backend.moveExact(from.path, to.path, expectedHash)
    }

    /** 资料库文件浏览器和会话工具使用相同的根及访问范围核验。 */
    internal suspend fun knowledgeBackend(session: String, mount: ExternalMount, path: String, writing: Boolean): ExternalFolderBackend =
        withContext(Dispatchers.IO) {
            requireKnowledgeAccess(session, mount.sourceId)
            val root = knowledgeBaseRoot(mount.sourceId)
            if (writing) checkKnowledgeMutation(session, mount, path, recordingEdit = false)
            val transfer = PrivateWorkspaceTransferBackend(workspace, mount.sourceId, graph.indexEvents)
            val reader = if (mount.sourceType == ExternalMountPaths.KNOWLEDGE_BASE_SOURCE) DesktopExternalFolderBackend(root) else transfer
            KnowledgeBackend(session, mount, transfer, ReadOnlyExternalFolderBackend(reader))
        }

    /** 私有工作区传输后端负责新建和读取，已有文档通过版本仓储写入与受管文件移动。 */
    private inner class KnowledgeBackend(
        private val session: String,
        private val mount: ExternalMount,
        private val transfer: PrivateWorkspaceTransferBackend,
        private val reader: ExternalFolderBackend,
    ) : ExternalFolderBackend by reader {
        private suspend fun audioSource(path: String): File? {
            if (!path.endsWith(".wav", ignoreCase = true) || reader.stat(path) != null) return null
            return recordingForAudio(mount, path)?.let(::recordingAudio)
        }

        override suspend fun stat(path: String): ExternalFolderEntry? = withContext(Dispatchers.IO) {
            val relative = ExternalFolderPaths.normalize(path)
            reader.stat(relative)?.let { return@withContext it }
            val audio = audioSource(relative) ?: return@withContext null
            DesktopExternalFolderBackend(audio.parentFile!!).stat("/${audio.name}")
                ?.copy(path = relative, name = relative.substringAfterLast('/'))
        }

        override suspend fun list(path: String): List<ExternalFolderEntry> = withContext(Dispatchers.IO) {
            val relative = ExternalFolderPaths.normalize(path)
            val physical = reader.list(relative)
            val names = physical.mapTo(mutableSetOf()) { it.name }
            val audio = recordingsIn(mount, relative).mapNotNull { entry ->
                val file = recordingAudio(entry) ?: return@mapNotNull null
                val name = entry.audioName()
                if (!names.add(name)) return@mapNotNull null
                ExternalFolderEntry(relative.trimEnd('/') + "/$name", name, false, file.length(), file.lastModified())
            }
            physical + audio
        }

        override suspend fun read(path: String, maxBytes: Long): ByteArray = withContext(Dispatchers.IO) {
            val audio = audioSource(path) ?: return@withContext reader.read(path, maxBytes)
            DesktopExternalFolderBackend(audio.parentFile!!).read("/${audio.name}", maxBytes)
        }

        override suspend fun <T> readStream(path: String, maxBytes: Long, consume: suspend (InputStream) -> T): T = withContext(Dispatchers.IO) {
            val audio = audioSource(path) ?: return@withContext reader.readStream(path, maxBytes, consume)
            DesktopExternalFolderBackend(audio.parentFile!!).readStream("/${audio.name}", maxBytes, consume)
        }

        private suspend fun <T> mutate(path: String, recordingEdit: Boolean = false, action: suspend (String) -> T): T =
            withContext(Dispatchers.IO) {
                executionGate.withSessionWorkspaceAdmission(session, mount.sourceId) {
                    mountMutex.withLock {
                        val relative = ExternalFolderPaths.normalize(path)
                        if (relative == "/") fail("INVALID_PATH", "不能变更知识库根目录")
                        if (dao.get(mount.id)?.mount() != mount) approvalChanged()
                        checkKnowledgeMutation(session, mount, relative, recordingEdit)
                        action(relative)
                    }
                }
            }

        override suspend fun write(path: String, content: ByteArray, expectedSha256: String?, createOnly: Boolean) =
            writeDocument(path, content, expectedSha256, createOnly, recordingEdit = false)

        suspend fun writeDocument(path: String, bytes: ByteArray, expected: String?, createOnly: Boolean, recordingEdit: Boolean): ExternalFolderEntry =
            mutate(path, recordingEdit) { relative ->
                val current = knowledgeEntry(mount, relative)
                if (current?.isDirectory == true) fail("IS_DIRECTORY", "目标是目录")
                WorkspaceTextContentPolicy().validate(relative.substringAfterLast('/'), current?.mimeType, bytes, WorkspaceTextOperation.WRITE)
                if (createOnly) {
                    if (current != null) fail("CONFLICT", "目标已存在")
                    currentCoroutineContext().ensureActive()
                    return@mutate withContext(NonCancellable) {
                        transfer.write(relative, bytes, expected, true).also { transfer.confirmCreated() }
                    }
                }
                val entry = current ?: fail("NOT_FOUND", "资料库文档不存在")
                val hash = expected ?: fail("MISSING_VERSION", "资料库文档写入必须提供 expectedHash")
                val text = bytes.decodeToString(throwOnInvalidSequence = true)
                val isRecording = recordingEntry(mount, relative) != null
                if (isRecording && !recordingEdit) fail("READ_ONLY", "录音整理稿须通过版本化编辑入口")
                suspend fun save(): ExternalFolderEntry {
                    checkKnowledgeMutation(session, mount, relative, recordingEdit)
                    val latest = knowledgeEntry(mount, relative)
                    if (latest == null || latest.uuid != entry.uuid || latest.physicalRootPath != knowledgeBaseRoot(mount.sourceId).path) {
                        fail("CONFLICT", "目标已移动或替换")
                    }
                    return when (val result = graph.fileOperationRepository.writeFileAtomicExact(mount.sourceId, entry.uuid, text, session, hash)) {
                        is WriteResult.Success -> {
                            if (isRecording) graph.recordingRuntime.controller.syncFromLibraryDocument(entry.uuid, text, result.newHash)
                            if (!result.indexQueued) fail("INDEX_PENDING", "资料库文档已保存，索引等待重试。sha256: ${result.newHash}")
                            versions.remember(BuiltinWorkspaceVersionSnapshots.Key(mount.id, relative, result.newHash), bytes, versions.generation())
                            ExternalFolderEntry(relative, entry.name, false, bytes.size.toLong(), result.targetEpoch ?: entry.updatedAt, result.newHash, entry.uuid)
                        }
                        is WriteResult.Conflict -> fail("CONFLICT", result.message)
                        WriteResult.NotFound -> fail("NOT_FOUND", "资料库文档不存在")
                    }
                }
                if (isRecording) recordingLibraryDocumentLock(entry.uuid).withLock {
                    currentCoroutineContext().ensureActive()
                    withContext(NonCancellable) { save() }
                } else save()
            }

        override suspend fun writeStream(path: String, expectedSize: Long, createOnly: Boolean, produce: suspend (OutputStream) -> Unit) =
            mutate(path) { relative ->
                transfer.writeStream(relative, expectedSize, createOnly, produce).also { withContext(NonCancellable) { transfer.confirmCreated() } }
            }

        override suspend fun createDirectory(path: String) = mutate(path) { relative ->
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) { transfer.createDirectory(relative).also { transfer.confirmCreated() } }
        }

        override suspend fun delete(path: String, expectedSha256: String?): Unit = mutate(path) { relative ->
            val entry = knowledgeEntry(mount, relative) ?: fail("NOT_FOUND", "删除目标不存在")
            if (entry.isDirectory && expectedSha256 != null) fail("INVALID_ARGUMENT", "目录删除不支持文件 SHA-256 条件")
            val subtree = if (entry.isDirectory) workspace.getSubtree(mount.sourceId, relative, false) else listOf(entry)
            val recordings = subtree.filter { it.mimeType == LOCAL_RECORDING_MIME && !it.isDirectory }.map { it.uuid }
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) {
                transfer.delete(relative, expectedSha256 ?: entry.hash.takeIf { recordings.contains(entry.uuid) })
                val removed = recordings.filter { workspace.getByUuid(mount.sourceId, it) == null }
                if (removed.isNotEmpty()) graph.recordingRuntime.controller.deleteForDocuments(removed)
            }
        }

        override suspend fun move(sourcePath: String, targetPath: String) = moveExact(sourcePath, targetPath, null)

        suspend fun moveExact(sourcePath: String, targetPath: String, expected: String?): Unit = mutate(sourcePath) { source ->
            val target = ExternalFolderPaths.normalize(targetPath)
            if (target == "/" || target.startsWith("$source/")) fail("INVALID_PATH", "移动目标无效")
            checkKnowledgeMutation(session, mount, target, recordingEdit = false)
            val entry = knowledgeEntry(mount, source) ?: fail("NOT_FOUND", "来源条目不存在")
            if (entry.isDirectory && expected != null) fail("INVALID_ARGUMENT", "目录移动不支持文件 SHA-256 条件")
            if (source == target) {
                if (expected != null && entry.hash != expected) fail("CONFLICT", "来源版本已变化")
                return@mutate
            }
            if (recordingEntry(mount, source) != null && !target.endsWith(".md", ignoreCase = true)) fail("INVALID_PATH", "录音整理稿须保留 .md 扩展名")
            val parent = knowledgeEntry(mount, target.substringBeforeLast('/').ifEmpty { "/" })
                ?.takeIf { it.isDirectory } ?: fail("NOT_DIRECTORY", "目标父目录不存在")
            if (knowledgeEntry(mount, target) != null) fail("CONFLICT", "目标已存在")
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) {
                when (val result = workspace.relocate(mount.sourceId, entry.uuid, parent.uuid, target.substringAfterLast('/'), entry.name, expected)) {
                    is RenameResult.Success -> result.affectedTargets.forEach { item ->
                        graph.indexEvents.publish(FileIndexEvent.Changed(mount.sourceId, item.fileUuid, item.targetHash, item.targetEpoch))
                    }
                    is RenameResult.Conflict -> fail("CONFLICT", "来源名称或版本已变化")
                    RenameResult.NotFound -> fail("NOT_FOUND", "来源条目不存在")
                }
            }
        }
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
    private fun ExternalMount.entity() = ExternalMountEntity(id, alias, sourceType, sourceId, sessionId, readOnly, createdAt, unavailableReason)
    private fun fail(code: String, message: String): Nothing = throw ExternalFolderException(code, message)
    private fun unsupported(message: String): Nothing = fail("UNSUPPORTED", message)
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
