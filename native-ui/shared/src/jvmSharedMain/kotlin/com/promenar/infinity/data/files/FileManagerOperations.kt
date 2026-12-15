package com.promenar.infinity.data.files

import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.MimeTypes
import com.promenar.infinity.domain.library.PendingStage
import com.promenar.infinity.data.local.db.dao.VectorizationTaskDao
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.rag.DocumentTextEncoding
import com.promenar.infinity.data.rag.VectorizationTask
import com.promenar.infinity.data.rag.FileIndexEvent
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.repository.WorkspaceLifecycleErrorCode
import com.promenar.infinity.data.repository.WorkspaceLifecycleException
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.data.storage.ExternalTreeTransfer
import com.promenar.infinity.data.storage.copyExternalStream
import com.promenar.infinity.data.storage.sftpFolderFailure
import com.promenar.infinity.data.storage.streamHash
import com.promenar.infinity.domain.files.*
import com.promenar.infinity.domain.repository.IFileOperationRepository
import com.promenar.infinity.domain.repository.WriteResult
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.repository.RenameResult
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.workspace.DirectoryFileOpException
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.RemotePreviewCache
import com.promenar.infinity.data.storage.RemotePreviewKey
import com.promenar.infinity.data.storage.REMOTE_AUTO_PREVIEW_MAX_BYTES
import com.promenar.infinity.data.storage.isSftpRemoteSource
import com.promenar.infinity.data.storage.remotePreviewCanRead
import com.promenar.infinity.data.storage.SftpDirectoryBudget
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class FileMutationGuard(
    private val gate: SessionExecutionGate,
    private val busy: suspend (String) -> Boolean,
) {
    suspend fun <T> run(handles: Collection<FileBackendHandle>, action: suspend () -> T): T {
        if (handles.any { !it.writable }) throw FileOpException(FileOpCode.READ_ONLY)
        val ids = handles.flatMap { it.sessionIds }.distinct().sorted()
        suspend fun lock(index: Int): T = if (index == ids.size) action() else gate.withSessionMutation(ids[index]) {
            if (busy(ids[index])) throw FileOpException(FileOpCode.CONFLICT)
            lock(index + 1)
        }
        return lock(0)
    }
}

internal class DefaultFileOperations(
    private val platform: FileManagerPlatform,
    private val resolve: suspend (String) -> FileBackendHandle,
    private val sessions: suspend () -> List<SessionEntity>,
    private val repository: IWorkspaceRepository,
    private val tasks: VectorizationTaskDao,
    private val indexEvents: FileIndexEventSink,
    private val guard: FileMutationGuard,
    private val pendingTargets: () -> List<FileIndexEvent.Changed> = { emptyList() },
    private val database: InfinityDatabase? = null,
    private val liveTasks: () -> List<VectorizationTask> = { emptyList() },
    /** 用户删除存储空间条目成功后回报被删文件的 id（目录含其下全部文件）。 */
    private val onFilesDeleted: (List<String>) -> Unit = {},
    private val remotePreviewCache: RemotePreviewCache? = null,
    private val remoteHostIdentity: suspend (ExternalMount) -> String? = { null },
    private val hasPrivateFiles: suspend (SessionEntity) -> Boolean = { false },
    private val roomWrites: IFileOperationRepository? = null,
) : FileOperations {
    constructor(
        context: LegacyContext,
        resolve: suspend (String) -> FileBackendHandle,
        sessions: suspend () -> List<SessionEntity>,
        repository: IWorkspaceRepository,
        tasks: VectorizationTaskDao,
        indexEvents: FileIndexEventSink,
        guard: FileMutationGuard,
        pendingTargets: () -> List<FileIndexEvent.Changed> = { emptyList() },
        database: InfinityDatabase? = null,
        liveTasks: () -> List<VectorizationTask> = { emptyList() },
        onFilesDeleted: (List<String>) -> Unit = {},
        remotePreviewCache: RemotePreviewCache? = null,
        remoteHostIdentity: suspend (ExternalMount) -> String? = { null },
        hasPrivateFiles: suspend (SessionEntity) -> Boolean = { false },
        roomWrites: IFileOperationRepository? = null,
    ) : this(platformFileManager(context), resolve, sessions, repository, tasks, indexEvents, guard, pendingTargets, database, liveTasks, onFilesDeleted, remotePreviewCache, remoteHostIdentity, hasPrivateFiles, roomWrites)

    override suspend fun list(locationId: String, path: String): List<FileItem> = io {
        val normalized = normalizeFilePath(path)
        if (locationId == "sessions") {
            if (normalized != "/") throw FileOpException(FileOpCode.NOT_FOUND)
            val rows = sessions().filter { session ->
                hasPrivateSessionRoot(session) &&
                    (session.workspaceId == null && session.worktreeDirectory == null || hasPrivateFiles(session))
            }
            val names = sessionFolderNames(rows)
            return@io rows.sortedBy { names[it.id]?.lowercase() }.map { row ->
                FileItem(FileRef("session:${row.id}", "/"), names.getValue(row.id), true, 0, row.updatedAt)
            }
        }
        val handle = resolve(locationId)
        val parent = handle.backend.stat(normalized) ?: throw FileOpException(FileOpCode.NOT_FOUND)
        if (!parent.isDirectory) throw FileOpException(FileOpCode.NOT_FOUND)
        items(handle, handle.backend.list(normalized))
    }

    override suspend fun stat(ref: FileRef): FileItem? = io {
        val path = normalizeFilePath(ref.path)
        if (ref.locationId == "sessions") {
            if (path == "/") return@io FileItem(FileRef("sessions", "/"), "", true, 0, 0)
            return@io null
        }
        val handle = resolve(ref.locationId)
        handle.backend.stat(path)?.let { items(handle, listOf(it)).single() }
    }

    override suspend fun search(locationId: String, query: FileSearchQuery, limit: Int): List<FileSearchHit> = io {
        if (limit <= 0) return@io emptyList()
        val within = normalizeFilePath(query.withinPath ?: "/")
        val needle = query.text
        if (locationId == "sessions") {
            if (within != "/") throw FileOpException(FileOpCode.NOT_FOUND)
            val hits = mutableListOf<FileSearchHit>()
            for (folder in list("sessions", "/")) {
                currentCoroutineContext().ensureActive()
                if (folder.name.contains(needle, ignoreCase = true) && query.types.isEmpty() &&
                    (query.modifiedAfter == null || folder.lastModified > query.modifiedAfter)) hits += FileSearchHit(folder, "/")
                if (hits.size >= limit) break
                hits += search(folder.ref.locationId, query.copy(withinPath = "/"), limit - hits.size)
                if (hits.size >= limit) break
            }
            return@io hits.take(limit)
        }
        val handle = resolve(locationId)
        if (handle.roomRoot != null) {
            val base = within.trimEnd('/') + "/"
            val searchContext = currentCoroutineContext()
            val entries = repository.searchByName(handle.roomRoot, "").first().filter { entry ->
                searchContext.ensureActive()
                val path = entry.materializedPath
                runCatching { normalizeFilePath(path) }.isSuccess && entry.name.contains(needle, ignoreCase = true) &&
                    path.startsWith(base) && path.removePrefix(base).count { it == '/' } < MAX_DEPTH &&
                    (query.modifiedAfter == null || entry.updatedAt > query.modifiedAfter) &&
                    (query.types.isEmpty() || !entry.isDirectory && classifyFile(entry.name, entry.mimeType) in query.types)
            }.take(limit)
            val mapped = items(handle, entries.map { ExternalFolderEntry(it.materializedPath, it.name, it.isDirectory, it.sizeBytes, it.updatedAt, it.hash, it.uuid) })
            return@io mapped.map { FileSearchHit(it, parentFilePath(it.ref.path)) }
        }
        val hits = mutableListOf<FileSearchHit>()
        val remote = handle.mount?.isSftpRemoteSource == true
        var directories = 0
        var examined = 0
        suspend fun visit(path: String, depth: Int) {
            if (depth >= (if (remote) 2 else MAX_DEPTH) || hits.size >= limit) return
            if (remote && (directories >= 32 || examined >= 1000)) return
            val children = if (remote) {
                directories++
                withContext(SftpDirectoryBudget(1000 - examined)) { handle.backend.list(path) }
            } else handle.backend.list(path)
            for (child in children) {
                if (remote && examined++ >= 1000) break
                currentCoroutineContext().ensureActive()
                if (hits.size >= limit) break
                val item = items(handle, listOf(child)).single()
                // 后端若把目录自身列为子项，跳过以免重复遍历。
                if (item.ref.path == normalizeFilePath(path)) continue
                if (item.name.contains(needle, ignoreCase = true) &&
                    (query.modifiedAfter == null || item.lastModified > query.modifiedAfter) &&
                    (query.types.isEmpty() || !item.isDirectory && classifyFile(item.name, item.mimeType) in query.types)) {
                    hits += FileSearchHit(item, path)
                }
                if (item.isDirectory) visit(item.ref.path, depth + 1)
            }
        }
        suspend fun scan() {
            val parent = handle.backend.stat(within) ?: throw FileOpException(FileOpCode.NOT_FOUND)
            if (!parent.isDirectory) throw FileOpException(FileOpCode.NOT_FOUND)
            visit(within, 0)
        }
        if (remote) withTimeoutOrNull(3_000) { scan() } else scan()
        hits
    }

    override suspend fun createFolder(parent: FileRef, name: String): FileItem = io {
        val handle = resolve(parent.locationId)
        val path = joinFilePath(parent.path, name)
        guard.run(listOf(handle)) {
            handle.requireMutablePath(path)
            requireDirectory(handle.backend, parent.path)
            requireAbsent(handle.backend, path)
            handle.backend.createDirectory(path)
            handle.confirmCreated()
            requireNotNull(stat(FileRef(parent.locationId, path)))
        }
    }

    override suspend fun createTextFile(parent: FileRef, name: String, content: String): FileItem = io {
        val handle = resolve(parent.locationId)
        val path = joinFilePath(parent.path, name)
        guard.run(listOf(handle)) {
            handle.requireMutablePath(path)
            requireDirectory(handle.backend, parent.path)
            requireAbsent(handle.backend, path)
            val bytes = content.toByteArray(Charsets.UTF_8)
            handle.backend.writeStream(path, bytes.size.toLong(), true) { it.write(bytes) }
            handle.confirmCreated()
            requireNotNull(stat(FileRef(parent.locationId, path)))
        }
    }

    override suspend fun saveTextFile(ref: FileRef, content: String, expectedSha256: String): FileItem = io {
        val handle = resolve(ref.locationId)
        val path = normalizeFilePath(ref.path)
        guard.run(listOf(handle)) {
            handle.requireMutablePath(path)
            if (expectedSha256.length != 64 || expectedSha256.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) {
                throw FileOpException(FileOpCode.CONFLICT, "保存前需要读取完整文件版本")
            }
            val expected = expectedSha256.lowercase(java.util.Locale.ROOT)
            val current = requireEntry(handle.backend, path)
            if (current.isDirectory || !isTextFile(current.name, mimeFor(current.name))) {
                throw FileOpException(FileOpCode.UNSUPPORTED, "此文件类型不支持文本保存")
            }
            val bytes = content.toByteArray(Charsets.UTF_8)
            if (handle.backend.streamHash(path) != expected) throw FileOpException(FileOpCode.CONFLICT, "文件版本已变化")
            if (handle.roomRoot != null) {
                val row = repository.getByMaterializedPath(handle.roomRoot, path) ?: throw FileOpException(FileOpCode.NOT_FOUND)
                when (checkNotNull(roomWrites).writeFileAtomicExact(handle.roomRoot, row.uuid, content,
                    checkNotNull(handle.roomSession), expected)) {
                    is WriteResult.Success -> Unit
                    is WriteResult.Conflict -> throw FileOpException(FileOpCode.CONFLICT, "文件版本已变化")
                    WriteResult.NotFound -> throw FileOpException(FileOpCode.NOT_FOUND)
                }
            } else handle.backend.write(path, bytes, expected)
            checkNotNull(stat(FileRef(ref.locationId, path)))
        }
    }

    override suspend fun archiveToKnowledge(sources: List<FileRef>, targetSubdirectory: String): FileOpOutcome =
        copy(sources, FileRef("kb", normalizeFilePath(targetSubdirectory)))

    override suspend fun rename(ref: FileRef, newName: String): FileItem = io {
        val handle = resolve(ref.locationId)
        val source = normalizeFilePath(ref.path)
        handle.requireMutablePath(source)
        if (source == "/") throw FileOpException(FileOpCode.INVALID_NAME)
        val destination = joinFilePath(parentFilePath(source), newName)
        guard.run(listOf(handle)) {
            val entry = requireEntry(handle.backend, source)
            if (source != destination) {
                requireAbsent(handle.backend, destination)
                if (handle.roomRoot != null) {
                    val row = repository.getByMaterializedPath(handle.roomRoot, source) ?: throw FileOpException(FileOpCode.NOT_FOUND)
                    publishRename(handle.roomRoot, repository.rename(handle.roomRoot, row.uuid, newName, expectedName = row.name))
                } else handle.backend.move(source, destination)
            }
            requireNotNull(stat(FileRef(ref.locationId, if (source == destination) entry.path else destination)))
        }
    }

    override suspend fun copy(sources: List<FileRef>, targetDirectory: FileRef): FileOpOutcome =
        transfer(sources, targetDirectory, moving = false)

    override suspend fun move(sources: List<FileRef>, targetDirectory: FileRef): FileOpOutcome =
        transfer(sources, targetDirectory, moving = true)

    private suspend fun transfer(sources: List<FileRef>, targetDirectory: FileRef, moving: Boolean): FileOpOutcome = io {
        val success = mutableListOf<FileRef>()
        val failed = mutableListOf<FileOpFailure>()
        for (sourceRef in sources.distinct()) {
            currentCoroutineContext().ensureActive()
            try {
                val source = resolve(sourceRef.locationId)
                val target = resolve(targetDirectory.locationId)
                guard.run(if (moving) listOf(source, target) else listOf(target)) {
                    val from = normalizeFilePath(sourceRef.path)
                    val parent = normalizeFilePath(targetDirectory.path)
                    if (moving) source.requireMutablePath(from)
                    if (from == "/" && !source.allowRootCopy) throw FileOpException(FileOpCode.READ_ONLY, "此位置不支持整根复制")
                    if (moving && from == "/" && source.moveRoot == null) {
                        throw FileOpException(FileOpCode.READ_ONLY, "只有可独占的应用项目可以整根移动")
                    }
                    val entry = requireEntry(source.backend, from)
                    requireDirectory(target.backend, parent)
                    if (entry.isDirectory) validateTransferAncestry(source, from, target, parent, entry)
                    val sourceGuest = linuxGuestPath(sourceRef.locationId, from)
                    val targetGuest = linuxGuestPath(targetDirectory.locationId, parent)
                    if (entry.isDirectory && (sourceRef.locationId == targetDirectory.locationId &&
                            isSameOrChildPath(parent, from) || sourceGuest != null && targetGuest != null &&
                            isSameOrChildPath(targetGuest, sourceGuest))) throw FileOpException(FileOpCode.CONFLICT)
                    val name = if (from == "/") source.rootName ?: entry.name else entry.name
                    var to = joinFilePath(parent, name)
                    target.requireMutablePath(to)
                    if (moving) requireAbsent(target.backend, to)
                    else {
                        var suffix = 2
                        while (target.backend.stat(to) != null) to = joinFilePath(parent, collisionName(name, entry.isDirectory, suffix++))
                    }
                    if (moving && from == "/") {
                        checkNotNull(source.moveRoot).invoke(target, to)
                    } else if (moving && sourceRef.locationId == targetDirectory.locationId && source.roomRoot != null) {
                        val row = repository.getByMaterializedPath(source.roomRoot, from) ?: throw FileOpException(FileOpCode.NOT_FOUND)
                        val parentRow = repository.getByMaterializedPath(source.roomRoot, parent) ?: throw FileOpException(FileOpCode.NOT_FOUND)
                        publishRename(source.roomRoot, repository.relocate(source.roomRoot, row.uuid, parentRow.uuid, row.name,
                            expectedName = row.name, expectedHash = row.hash.takeUnless { row.isDirectory }))
                    } else if (moving && sourceRef.locationId == targetDirectory.locationId) {
                        source.backend.move(from, to)
                    } else if (moving) {
                        val move: suspend (suspend () -> Unit) -> Unit = { beforeCleanup ->
                            moveAndConfirm(source, target) {
                                ExternalTreeTransfer.move(source.backend, from, target.backend, to, beforeSourceCleanup = beforeCleanup)
                            }
                        }
                        if (database == null) move {}
                        else ResourceFileOperations(database).move(sourceRef, FileRef(target.locationId, to), action = move)
                    } else {
                        val forbiddenIdentity = if (sharesIdentityNamespace(source, target)) target.backend.stat(parent)?.identity else null
                        try { copyTree(source.backend, from, target.backend, to, forbiddenIdentity) }
                        finally { withContext(NonCancellable) { target.confirmCreated() } }
                    }
                    success += FileRef(targetDirectory.locationId, to)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { failed += FileOpFailure(sourceRef, mapped(error).code) }
        }
        FileOpOutcome(success, failed)
    }

    private suspend fun moveAndConfirm(source: FileBackendHandle, target: FileBackendHandle, move: suspend () -> Unit) {
        var primaryFailure: Throwable? = null
        try { move() }
        catch (failure: Throwable) { primaryFailure = failure; throw failure }
        finally {
            withContext(NonCancellable) {
                var confirmationFailure: Throwable? = null
                for (handle in listOf(source, target)) {
                    try {
                        if (!handle.confirmCreated()) throw FileOpException(FileOpCode.IO, "文件索引等待重试")
                    }
                    catch (failure: Throwable) {
                        val first = confirmationFailure ?: primaryFailure
                        if (first == null) confirmationFailure = failure else if (first !== failure) first.addSuppressed(failure)
                    }
                }
                confirmationFailure?.let { throw it }
            }
        }
    }

    override suspend fun delete(sources: List<FileRef>): FileOpOutcome = io {
        val succeeded = mutableListOf<FileRef>()
        val failed = mutableListOf<FileOpFailure>()
        for (ref in sources.distinct()) {
            try {
                val handle = resolve(ref.locationId)
                guard.run(listOf(handle)) {
                    val path = normalizeFilePath(ref.path)
                    handle.requireMutablePath(path)
                    if (path == "/") throw FileOpException(FileOpCode.INVALID_NAME)
                    val entry = requireEntry(handle.backend, path)
                    if (handle.roomRoot != null) {
                        val row = repository.getByMaterializedPath(handle.roomRoot, path) ?: throw FileOpException(FileOpCode.NOT_FOUND)
                        if ((entry.identity != null && entry.identity != row.uuid) || entry.isDirectory != row.isDirectory) {
                            throw FileOpException(FileOpCode.CONFLICT)
                        }
                        val removed = if (row.isDirectory) {
                            repository.getSubtree(handle.roomRoot, row.materializedPath).filterNot { it.isDirectory }.map { it.uuid }
                        } else listOf(row.uuid)
                        if (!entry.isDirectory && entry.sha256 != null) {
                            repository.permanentDeleteIfHash(handle.roomRoot, row.uuid, entry.sha256)
                        } else repository.permanentDelete(handle.roomRoot, row.uuid)
                        if (removed.isNotEmpty()) onFilesDeleted(removed)
                    } else handle.backend.delete(path, entry.sha256)
                    succeeded += ref.copy(path = path)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { failed += FileOpFailure(ref, mapped(error).code) }
        }
        FileOpOutcome(succeeded, failed)
    }

    override suspend fun importText(text: String, targetDirectory: FileRef, name: String) = createTextFile(targetDirectory, name, text)

    override suspend fun importUris(uris: List<String>, targetDirectory: FileRef): FileOpOutcome = io {
        val succeeded = mutableListOf<FileRef>()
        val failed = mutableListOf<FileOpFailure>()
        for (raw in uris) {
            val failureRef = targetDirectory.copy(path = normalizeFilePath(targetDirectory.path))
            try {
                val metadata = platform.importMetadata(raw)
                val name = validateFileName(metadata.displayName ?: throw FileOpException(FileOpCode.INVALID_NAME))
                if (metadata.sizeBytes != null && metadata.sizeBytes !in 0..MAX_SINGLE_BYTES) throw FileOpException(FileOpCode.TOO_LARGE)
                val staging = if (metadata.sizeBytes == null) File.createTempFile("file-manager-import-", ".tmp", platform.cacheDir) else null
                try {
                    if (staging != null) platform.openImport(raw).use { input -> staging.outputStream().use { output -> copyImportStream(input, output) } }
                    val size = metadata.sizeBytes ?: requireNotNull(staging).length()
                    val handle = resolve(targetDirectory.locationId)
                    guard.run(listOf(handle)) {
                        var destination = joinFilePath(targetDirectory.path, name)
                        handle.requireMutablePath(destination)
                        requireDirectory(handle.backend, targetDirectory.path)
                        var suffix = 2
                        while (handle.backend.stat(destination) != null) destination = joinFilePath(targetDirectory.path, collisionName(name, false, suffix++))
                        handle.backend.writeStream(destination, size, true) { output ->
                            (staging?.inputStream() ?: platform.openImport(raw)).use { input -> copyExternalStream(input, output) }
                        }
                        handle.confirmCreated()
                        succeeded += FileRef(targetDirectory.locationId, destination)
                    }
                } finally { staging?.delete() }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { failed += FileOpFailure(failureRef, mapped(error).code) }
        }
        FileOpOutcome(succeeded, failed)
    }

    override suspend fun shareUri(ref: FileRef): String = io {
        val handle = resolve(ref.locationId)
        val entry = requireEntry(handle.backend, ref.path)
        if (entry.isDirectory) throw FileOpException(FileOpCode.UNSUPPORTED)
        val mount = handle.mount
        if (mount?.isSftpRemoteSource == true) {
            val remote = remotePreviewContext(mount, ref.path, entry)
            val cached = remote.key?.let { remotePreviewCache?.lookup(it) }
            if (!remotePreviewCanRead(entry.size, cached != null)) throw FileOpException(FileOpCode.TOO_LARGE)
            if (cached == null) fetchRemotePreview(remote.key, handle.backend, ref.path, entry.size)
            return@io remoteShareUri(remote.key, entry.name)
        }
        if (entry.size > MAX_SHARE_BYTES) throw FileOpException(FileOpCode.TOO_LARGE)
        val dir = File(platform.cacheDir, "workspace-media-share")
        if (!dir.exists() && !dir.mkdirs()) throw FileOpException(FileOpCode.IO)
        val file = File.createTempFile("share-", "-" + entry.name.takeLast(160), dir)
        try {
            handle.backend.readStream(ref.path, MAX_SHARE_BYTES) { input -> file.outputStream().use { copyExternalStream(input, it) } }
            platform.share(file)
        } catch (error: Exception) { file.delete(); throw error }
    }

    override suspend fun preview(ref: FileRef, maxTextBytes: Int): FilePreview = io {
        val handle = resolve(ref.locationId)
        val entry = requireEntry(handle.backend, ref.path)
        if (entry.isDirectory) return@io FilePreview.Unsupported
        val mime = mimeFor(entry.name)
        val type = classifyFile(entry.name, mime)
        val mount = handle.mount
        val remote = if (mount?.isSftpRemoteSource == true) remotePreviewContext(mount, ref.path, entry) else null
        val cached = if (remote == null) null else {
            val hit = remote.key?.let { remotePreviewCache?.lookup(it) }
            if (!remotePreviewCanRead(entry.size, hit != null) || remote.key == null) return@io remote.details.copy(mimeType = mime)
            hit ?: fetchRemotePreview(remote.key, handle.backend, ref.path, entry.size)
                ?: return@io remote.details.copy(mimeType = mime)
        }
        suspend fun uri() = if (remote == null) shareUri(ref) else remoteShareUri(remote.key, entry.name)
        suspend fun <T> input(consume: suspend (java.io.InputStream) -> T): T =
            if (cached == null) handle.backend.readStream(ref.path, Long.MAX_VALUE, consume)
            else cached.inputStream().use { consume(it) }
        when {
            entry.name.endsWith(".zip", true) -> if (cached == null) FileManagerArchives.preview(platform.cacheDir, handle.backend, ref.path)
                else FileManagerArchives.previewCached(cached)
            entry.name.endsWith(".pdf", true) || mime == "application/pdf" -> FilePreview.Pdf(uri(), null)
            type == FileTypeFilter.IMAGE -> FilePreview.Image(uri())
            type == FileTypeFilter.AUDIO -> FilePreview.Audio(uri(), null)
            type == FileTypeFilter.VIDEO -> FilePreview.Video(uri(), null)
            isTextFile(entry.name, mime) -> {
                if (maxTextBytes < 0 || maxTextBytes > MAX_PREVIEW_BYTES) throw FileOpException(FileOpCode.TOO_LARGE)
                val encoding = DocumentTextEncoding.detectSuspending { check -> input { check(it) } }
                val bytes = input { readPreviewBytes(it, maxTextBytes + 1) }
                val size = minOf(bytes.size, maxTextBytes)
                val offset = minOf(size, encoding.skip)
                val decoder = encoding.charset.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                val chars = java.nio.CharBuffer.allocate(size.coerceAtLeast(1))
                val result = decoder.decode(java.nio.ByteBuffer.wrap(bytes, offset, size - offset), chars, false)
                if (result.isError) result.throwException()
                chars.flip()
                FilePreview.Text(chars.toString(), bytes.size > maxTextBytes,
                    entry.name.endsWith(".md", true) || entry.name.endsWith(".markdown", true),
                    sha256 = bytes.takeIf { it.size <= maxTextBytes }?.let { com.promenar.infinity.data.storage.externalSha256(it) })
            }
            else -> if (remote != null) remote.details.copy(mimeType = mime, cachedBytes = cached?.length()) else FilePreview.Unsupported
        }
    }

    private data class RemotePreviewContext(val details: FilePreview.RemoteDetails, val key: RemotePreviewKey?)

    private suspend fun remotePreviewContext(mount: ExternalMount, path: String, entry: ExternalFolderEntry): RemotePreviewContext {
        val spec = SftpRemoteMountSpec.decode(mount.sourceId) ?: throw FileOpException(FileOpCode.NOT_FOUND)
        val relative = SftpRemoteMountSpec.canonicalPath(path)
        val full = spec.rootPath.trimEnd('/') + relative
        val details = FilePreview.RemoteDetails(mount.id, spec.hostAlias, full,
            ExternalMountPaths.virtualPath(mount, relative), entry.size, entry.lastModified, null)
        val identity = if (remotePreviewCache == null) null else remoteHostIdentity(mount)
        return RemotePreviewContext(details, identity?.let { RemotePreviewKey(it, full, entry.size, entry.lastModified) })
    }

    private suspend fun fetchRemotePreview(key: RemotePreviewKey?, backend: ExternalFolderBackend, path: String, size: Long): File? {
        if (key == null || size > REMOTE_AUTO_PREVIEW_MAX_BYTES) return null
        return remotePreviewCache?.getOrFetch(key) { output ->
            backend.readStream(path, size) { input -> copyExternalStream(input, output) }
            val current = backend.stat(path)
            if (current?.size != size || current.lastModified != key.modifiedAtMillis) throw FileOpException(FileOpCode.CONFLICT)
        }
    }

    private suspend fun remoteShareUri(key: RemotePreviewKey?, name: String): String {
        val file = key?.let { remotePreviewCache?.shareFile(it) } ?: throw FileOpException(FileOpCode.IO)
        return platform.share(file, name)
    }

    override suspend fun compress(sources: List<FileRef>, targetDirectory: FileRef, archiveName: String): FileItem = io {
        val target = resolve(targetDirectory.locationId)
        val inputs = sources.distinct().map { it to resolve(it.locationId) }
        guard.run(listOf(target)) {
            val path = joinFilePath(targetDirectory.path, archiveName)
            target.requireMutablePath(path)
            requireDirectory(target.backend, targetDirectory.path)
            requireAbsent(target.backend, path)
            FileManagerArchives.compress(platform.cacheDir, inputs, target.backend, path)
            target.confirmCreated()
            requireNotNull(stat(FileRef(targetDirectory.locationId, path)))
        }
    }

    override suspend fun extract(archive: FileRef, targetDirectory: FileRef): FileItem = io {
        val source = resolve(archive.locationId)
        val target = resolve(targetDirectory.locationId)
        guard.run(listOf(target)) {
            requireDirectory(target.backend, targetDirectory.path)
            val entry = requireEntry(source.backend, archive.path)
            val base = (if (entry.name.endsWith(".zip", true)) entry.name.dropLast(4) else entry.name).ifBlank { entry.name }
            var destination = joinFilePath(targetDirectory.path, base)
            target.requireMutablePath(destination)
            var suffix = 2
            while (target.backend.stat(destination) != null) destination = joinFilePath(targetDirectory.path, collisionName(base, true, suffix++))
            try { FileManagerArchives.extract(platform.cacheDir, source.backend, archive.path, target.backend, destination) }
            finally { withContext(NonCancellable) { target.confirmCreated() } }
            requireNotNull(stat(FileRef(targetDirectory.locationId, destination)))
        }
    }

    private suspend fun items(handle: FileBackendHandle, entries: List<ExternalFolderEntry>): List<FileItem> {
        val snapshot = if (handle.locationId == "kb" && handle.roomRoot != null && database != null)
            LibraryRowKnowledge.load(database, handle.roomRoot, liveTasks()) else null
        val rows = snapshot?.rows?.associateBy { it.materializedPath } ?: if (handle.locationId == "kb" && handle.roomRoot != null) entries.mapNotNull {
            repository.getByMaterializedPath(handle.roomRoot, it.path)
        }.associateBy { it.materializedPath } else emptyMap()
        val taskRows = if (snapshot == null && handle.roomRoot != null && rows.isNotEmpty())
            entries.mapNotNull { rows[it.path]?.uuid }.chunked(400).flatMap { tasks.getByWorkspaceFiles(handle.roomRoot, it) } else emptyList()
        val groupedTasks = taskRows.groupBy { it.docId }
        val pending = pendingTargets().filter { it.workspaceRootUuid == handle.roomRoot }.map { it.fileUuid }.toSet()
        return entries.map { entry ->
            val row = rows[entry.path]
            val mime = row?.mimeType ?: mimeFor(entry.name)
            val knowledge = row?.let { snapshot?.enrich(it, knowledgeOf(it, snapshot.tasksFor(it.uuid), it.uuid in pending))
                ?: knowledgeOf(it, groupedTasks[it.uuid].orEmpty(), it.uuid in pending) }
            FileItem(FileRef(handle.locationId, normalizeFilePath(entry.path)), entry.name, entry.isDirectory, entry.size,
                entry.lastModified, mime, childCount = null, knowledge = knowledge)
        }
    }

    private suspend fun publishRename(root: String, result: RenameResult) {
        when (result) {
            is RenameResult.Success -> result.affectedTargets.forEach { target ->
                try { indexEvents.publish(FileIndexEvent.Changed(root, target.fileUuid, target.targetHash, target.targetEpoch)) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { /* 已提交文件变更，待索引协调器补偿。 */ }
            }
            is RenameResult.Conflict -> throw FileOpException(FileOpCode.CONFLICT)
            RenameResult.NotFound -> throw FileOpException(FileOpCode.NOT_FOUND)
        }
    }

    private suspend fun <T> io(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        try { action() } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { throw mapped(error) }
    }

    companion object {
        const val MAX_DEPTH = 32
        const val MAX_SINGLE_BYTES = 256L * 1024 * 1024
        const val MAX_SHARE_BYTES = 256L * 1024 * 1024
        const val MAX_PREVIEW_BYTES = 8 * 1024 * 1024
    }
}

internal suspend fun requireEntry(backend: ExternalFolderBackend, path: String): ExternalFolderEntry =
    backend.stat(normalizeFilePath(path)) ?: throw FileOpException(FileOpCode.NOT_FOUND)
private fun linuxGuestPath(locationId: String, path: String): String? = when (locationId) {
    "linux:home" -> "/root" + path.takeUnless { it == "/" }.orEmpty()
    "linux:root" -> path
    else -> null
}

private fun isSameOrChildPath(path: String, root: String): Boolean =
    path == root || path.startsWith(root.trimEnd('/') + "/")

internal suspend fun requireDirectory(backend: ExternalFolderBackend, path: String) {
    if (!requireEntry(backend, path).isDirectory) throw FileOpException(FileOpCode.NOT_FOUND)
}
internal suspend fun requireAbsent(backend: ExternalFolderBackend, path: String) {
    if (backend.stat(path) != null) throw FileOpException(FileOpCode.NAME_EXISTS)
}

internal fun mimeFor(name: String): String? = MimeTypes.fromFileName(name)
internal fun isTextFile(name: String, mime: String?): Boolean = classifyFile(name, mime) == FileTypeFilter.CODE ||
    mime?.startsWith("text/") == true || name.substringAfterLast('.', "").lowercase() in setOf("txt", "md", "markdown", "csv", "json", "html", "htm", "log")

internal fun knowledgeOf(entry: FileEntry, tasks: List<com.promenar.infinity.data.local.db.entity.VectorizationTaskEntity>, pending: Boolean = false): FileKnowledge {
    val relevant = tasks.filter { it.type in setOf("document", "document_reference") }
    val active = relevant.firstOrNull { it.status !in setOf("failed", "partial", "completed", "interrupted") }
    // 向量已重建、只有图谱未完成的任务记为 partial + kg.* 错误：它属于图谱状态，不算解析失败。
    val failed = relevant.firstOrNull { it.status in setOf("failed", "partial") && !isGraphOnlyIssue(it.status, it.error) }
    val state = when {
        entry.isDirectory -> KnowledgeIndexState.NONE
        active?.status == "pending" -> KnowledgeIndexState.QUEUED
        active != null -> KnowledgeIndexState.INDEXING
        pending -> KnowledgeIndexState.QUEUED
        failed != null -> KnowledgeIndexState.FAILED
        !platformIndexableFile(entry.mimeType, entry.name) -> KnowledgeIndexState.UNSUPPORTED
        entry.vectorizedAt == null && entry.kgExtractedAt == null -> KnowledgeIndexState.NONE
        entry.vectorizedAt != null && entry.updatedAt > entry.vectorizedAt -> KnowledgeIndexState.STALE
        else -> KnowledgeIndexState.INDEXED
    }
    val stage = if (state == KnowledgeIndexState.INDEXING) when (active?.status) {
        "vectorizing" -> PendingStage.VECTORIZING
        "extracting" -> PendingStage.EXTRACTING_GRAPH
        "saving" -> PendingStage.SAVING
        else -> PendingStage.PREPARING
    } else null
    val total = active?.totalChunks?.takeIf { stage == PendingStage.VECTORIZING || stage == PendingStage.EXTRACTING_GRAPH }
    return FileKnowledge(state, documentId = entry.uuid.takeUnless { entry.isDirectory },
        folderId = entry.uuid.takeIf { entry.isDirectory },
        failureReason = failed?.error.takeIf { state == KnowledgeIndexState.FAILED },
        stage = stage, processed = total?.let { active?.lastChunkIndex }, total = total)
}

/** 图谱确认、预算停止或抽取失败：这些任务的向量已经完成。 */
internal fun isGraphOnlyIssue(status: String, error: String?): Boolean = status == "partial" &&
    platformGraphState.isGraphIssue(error)

internal fun mapped(error: Exception): FileOpException {
    if (error is FileOpException) return error
    val failure = if (error is SshFailure) sftpFolderFailure(error) else error
    val code = when (failure) {
        is ExternalFolderException -> when (failure.code) {
            "NAME_EXISTS" -> FileOpCode.NAME_EXISTS
            "INVALID_PATH", "INVALID_ARGUMENT", "INVALID_REMOTE_PATH" -> FileOpCode.INVALID_NAME
            "NOT_FOUND", "NOT_DIRECTORY", "SSH_HOST_MISSING" -> FileOpCode.NOT_FOUND
            "READ_ONLY" -> FileOpCode.READ_ONLY
            "UNAVAILABLE", "MOUNT_CHANGED", "PERMISSION_LOST", "ACCESS_DENIED" -> FileOpCode.PERMISSION_LOST
            "TOO_LARGE" -> FileOpCode.TOO_LARGE
            "NO_SPACE" -> FileOpCode.NO_SPACE
            "UNSUPPORTED" -> FileOpCode.UNSUPPORTED
            "CONFLICT", "RECOVERY_REQUIRED" -> FileOpCode.CONFLICT
            else -> FileOpCode.IO
        }
        is DirectoryFileOpException -> when (failure.code.name) {
            "NAME_INVALID" -> FileOpCode.INVALID_NAME
            "NAME_EXISTS" -> FileOpCode.NAME_EXISTS
            "NOT_FOUND" -> FileOpCode.NOT_FOUND
            "READ_ONLY" -> FileOpCode.READ_ONLY
            "TOO_LARGE" -> FileOpCode.TOO_LARGE
            "WORKSPACE_UNAVAILABLE" -> FileOpCode.PERMISSION_LOST
            "TARGET_INSIDE_SOURCE", "SESSION_BUSY" -> FileOpCode.CONFLICT
            else -> FileOpCode.IO
        }
        is WorkspaceLifecycleException -> if (failure.code == WorkspaceLifecycleErrorCode.TARGET_COLLISION) FileOpCode.NAME_EXISTS else FileOpCode.CONFLICT
        is com.promenar.infinity.startup.StartupIsolationException -> FileOpCode.READ_ONLY
        is SecurityException -> FileOpCode.PERMISSION_LOST
        is UnsupportedOperationException -> FileOpCode.UNSUPPORTED
        is com.promenar.infinity.data.repository.WorkspaceFileTooLargeException -> FileOpCode.TOO_LARGE
        is java.nio.file.FileAlreadyExistsException -> FileOpCode.NAME_EXISTS
        is java.nio.file.FileSystemLoopException -> FileOpCode.CONFLICT
        is com.promenar.infinity.data.session.SessionDeletingException -> FileOpCode.CONFLICT
        is IOException -> if (failure.message?.contains("ENOSPC", true) == true) FileOpCode.NO_SPACE else FileOpCode.IO
        else -> FileOpCode.IO
    }
    val message = (failure as? ExternalFolderException)?.let {
        if (it.code == "RUNTIME_CLOSED") "远程目录当前不可用，请刷新重试" else it.message
    }
    return FileOpException(code, message = message, cause = error)
}

internal suspend fun copyTree(
    source: ExternalFolderBackend, from: String, target: ExternalFolderBackend, to: String,
    forbiddenDirectoryIdentity: String? = null,
) {
    data class Created(val path: String, val receipt: ExternalFolderEntry, val hash: String?)
    data class Snapshot(val path: String, val entry: ExternalFolderEntry, val hash: String?, val children: Set<String>?)
    val created = mutableListOf<Created>()
    val snapshot = mutableListOf<Snapshot>()
    val ancestors = hashSetOf<String>()
    suspend fun scan(path: String, depth: Int) {
        currentCoroutineContext().ensureActive()
        if (depth > DefaultFileOperations.MAX_DEPTH) throw FileOpException(FileOpCode.TOO_LARGE)
        val entry = requireEntry(source, path)
        val directoryIdentity = entry.identity.takeIf { entry.isDirectory }
        if (directoryIdentity != null && (directoryIdentity == forbiddenDirectoryIdentity || !ancestors.add(directoryIdentity))) {
            throw FileOpException(FileOpCode.CONFLICT, "目录复制检测到自祖先或环路")
        }
        val children = if (entry.isDirectory) source.list(path) else emptyList()
        if (children.map { it.name }.toSet().size != children.size) throw FileOpException(FileOpCode.CONFLICT)
        val digest = if (entry.isDirectory) null else source.streamHash(path)
        snapshot += Snapshot(path, entry, digest, if (entry.isDirectory) children.map { it.name }.toSet() else null)
        for (child in children) scan(joinFilePath(path, child.name), depth + 1)
        if (directoryIdentity != null) ancestors.remove(directoryIdentity)
    }
    scan(from, 0)
    source.validateTree(from)
    try {
        for (node in snapshot) {
            currentCoroutineContext().ensureActive()
            val relative = if (node.path == from) "" else node.path.removePrefix(from.trimEnd('/'))
            val destination = to.trimEnd('/') + relative
            if (node.entry.isDirectory) {
                val receipt = target.createDirectory(destination)
                created += Created(destination, receipt, null)
            } else {
                source.readStream(node.path, Long.MAX_VALUE) { input ->
                    target.writeStream(destination, node.entry.size, true) { output ->
                        if (copyExternalStream(input, output) != node.hash) throw FileOpException(FileOpCode.CONFLICT)
                    }.also { receipt -> created += Created(destination, receipt, node.hash) }
                }
                if (target.streamHash(destination) != node.hash) throw FileOpException(FileOpCode.CONFLICT)
            }
        }
        for (node in created) {
            currentCoroutineContext().ensureActive()
            val current = requireEntry(target, node.path)
            if (node.receipt.identity != null && current.identity != node.receipt.identity) throw FileOpException(FileOpCode.CONFLICT)
            if (!current.isDirectory && target.streamHash(node.path) != node.hash) throw FileOpException(FileOpCode.CONFLICT)
            if (current.isDirectory) {
                val expected = created.filter { parentFilePath(it.path) == node.path }.map { it.path.substringAfterLast('/') }.toSet()
                if (target.list(node.path).map { it.name }.toSet() != expected) throw FileOpException(FileOpCode.CONFLICT)
            }
        }
        source.validateTree(from)
        for (node in snapshot) {
            currentCoroutineContext().ensureActive()
            val current = requireEntry(source, node.path)
            if (current.isDirectory != node.entry.isDirectory || current.identity != node.entry.identity ||
                (!current.isDirectory && (current.size != node.entry.size || source.streamHash(node.path) != node.hash)) ||
                (current.isDirectory && source.list(node.path).map { it.name }.toSet() != node.children)) {
                throw FileOpException(FileOpCode.CONFLICT)
            }
        }
    } catch (failure: Exception) {
        withContext(NonCancellable) {
            try {
                for (node in created.asReversed()) {
                    val current = target.stat(node.path) ?: continue
                    if (node.receipt.identity != null && current.identity != node.receipt.identity) throw FileOpException(FileOpCode.CONFLICT)
                    if (current.isDirectory && target.list(node.path).isNotEmpty()) throw FileOpException(FileOpCode.CONFLICT)
                    if (!current.isDirectory && target.streamHash(node.path) != node.hash) throw FileOpException(FileOpCode.CONFLICT)
                    target.deleteForTransfer(node.path, node.receipt, node.hash)
                }
            } catch (cleanup: Exception) {
                val recovery = FileOpException(FileOpCode.CONFLICT, "目标清理未完成，请检查已创建的文件", failure)
                recovery.addSuppressed(cleanup)
                if (failure is kotlinx.coroutines.CancellationException) failure.addSuppressed(recovery) else throw recovery
            }
        }
        throw failure
    }
}

internal fun readPreviewBytes(input: java.io.InputStream, limit: Int): ByteArray {
    val result = java.io.ByteArrayOutputStream(minOf(limit, 8192))
    val buffer = ByteArray(minOf(limit, 8192).coerceAtLeast(1))
    while (result.size() < limit) {
        val count = input.read(buffer, 0, minOf(buffer.size, limit - result.size()))
        if (count < 0) break
        if (count == 0) continue
        result.write(buffer, 0, count)
    }
    return result.toByteArray()
}

private suspend fun copyImportStream(input: java.io.InputStream, output: java.io.OutputStream) {
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer)
        if (count < 0) break
        if (count.toLong() > DefaultFileOperations.MAX_SINGLE_BYTES - total) throw FileOpException(FileOpCode.TOO_LARGE)
        output.write(buffer, 0, count)
        total += count
    }
}
