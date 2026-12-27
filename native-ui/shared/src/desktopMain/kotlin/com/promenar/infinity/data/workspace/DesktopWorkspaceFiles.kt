package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.canvas.CanvasWorkspaceFiles
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.media.DesktopMediaMetadataReader
import com.promenar.infinity.data.media.MediaLocalAccess
import com.promenar.infinity.data.media.MediaTypeSniffer
import com.promenar.infinity.data.production.Production
import com.promenar.infinity.data.production.ProductionManifestCodec
import com.promenar.infinity.data.production.ProductionRuntimeFiles
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.copyExternalStream
import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import com.promenar.infinity.data.storage.externalStreamHash
import com.promenar.infinity.domain.media.*
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.startup.StartupWriteBarrier
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.time.LocalDate
import java.util.WeakHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 桌面会话共用已登记的本机工作区，挂载按当前会话与入口别名重新核验。 */
internal class DesktopWorkspaceFiles(
    private val database: InfinityDatabase,
    private val directories: SessionWorkspaceResolver,
    private val caches: File,
    private val sessionDirectory: suspend (String) -> SessionWorkspace = directories::resolve,
) : ProductionRuntimeFiles, WorkspaceMediaResolver, WorkspaceMediaStore, CanvasWorkspaceFiles {
    private data class Target(
        val root: File,
        val path: String,
        val readOnly: Boolean,
        val mountId: String?,
        val virtualPath: String = path,
    )
    private data class Binding(val session: String, val target: Target, val receipt: ExternalFolderEntry)
    private val sources = WeakHashMap<MediaResolution.Available, Binding>()
    private val local = MediaLocalAccess(defaultRealPathFileSystem())

    private suspend fun target(session: String, raw: String, mediaRead: Boolean = false): Target {
        val candidate = if (mediaRead) stripBenignRelativePrefix(raw) else raw
        val path = ExternalFolderPaths.normalize(candidate)
        val row = database.sessionDao().getById(session) ?: fail("NOT_FOUND", "会话不存在")
        if (mediaRead) {
            SessionPrivateWorkspacePaths.relative(path)?.let { relative ->
                val root = row.workspaceRootUuid?.let { database.fileEntryDao().getActiveByUuid(it, it) }
                    ?: fail("UNAVAILABLE", "会话私有工作区不可用")
                return Target(DesktopWorkspaceAccess.root(root.physicalRootPath), relative, true, root.uuid, virtualPath = path)
            }
        }
        val mountPath = ExternalMountPaths.parse(path)
        if (mountPath != null) {
            val (alias, relative) = mountPath
            val mount = database.externalMountDao().visible(session).singleOrNull { it.alias == alias }
                ?: fail("NOT_FOUND", "当前会话未登记该挂载")
            if (mount.unavailableReason != null) fail("UNAVAILABLE", "目录挂载不可用")
            val root = when (mount.sourceType) {
                "real_path" -> DesktopWorkspaceAccess.root(mount.sourceId)
                ExternalMountPaths.WORKSPACE_SOURCE -> directory(directories.resolveWorkspace(mount.sourceId))
                else -> fail("UNSUPPORTED", "桌面未提供此挂载来源")
            }
            return Target(root, relative, mount.readOnly, mount.id, virtualPath = path)
        }
        val resolved = sessionDirectory(session)
        val privateRootUuid = row.workspaceRootUuid
        if (mediaRead && resolved is SessionWorkspace.Private && row.workspacePath == null && privateRootUuid != null) {
            val privateRoot = database.fileEntryDao().getActiveByUuid(privateRootUuid, privateRootUuid)
                ?: fail("UNAVAILABLE", "会话私有工作区不可用")
            val rootFile = DesktopWorkspaceAccess.root(privateRoot.physicalRootPath)
            val resolvedPath = unwrapContainedRealPath(rootFile, path)
            return Target(rootFile, resolvedPath, true, privateRoot.uuid)
        }
        val root = if (resolved is SessionWorkspace.Private && row.workspacePath != null) {
            DesktopWorkspaceAccess.root(row.workspacePath)
        } else directory(resolved)
        val resolvedPath = if (mediaRead) unwrapContainedRealPath(root, path) else path
        return Target(root, resolvedPath, false, row.workspaceId)
    }

    /** 媒体读取兼容 `./media/...` 相对写法；含 `..` 或中间 `.` 仍交由 [ExternalFolderPaths.normalize] 严格拦截。 */
    private fun stripBenignRelativePrefix(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("./")) return raw
        var stripped = trimmed
        while (stripped.startsWith("./")) {
            stripped = stripped.removePrefix("./")
        }
        return stripped.ifEmpty { raw }
    }

    /** 当桌面模型在正文中输出位于当前会话工作区根内的真实绝对路径时，折叠为工作区内虚拟路径（越界路径永不放行）。 */
    private fun unwrapContainedRealPath(root: File, normalizedPath: String): String {
        val rootPrefix = root.canonicalPath.trimEnd('/') + "/"
        if (!normalizedPath.startsWith(rootPrefix)) return normalizedPath
        val relative = normalizedPath.removePrefix(rootPrefix)
        return if (relative.isEmpty()) normalizedPath else ExternalFolderPaths.normalize(relative)
    }

    private fun directory(resolved: SessionWorkspace): File = when (resolved) {
        is SessionWorkspace.Directory -> resolved.root
        is SessionWorkspace.Unavailable -> fail("UNAVAILABLE", resolved.reason)
        SessionWorkspace.Private -> fail("UNAVAILABLE", "会话缺少已登记工作区")
    }

    private fun Target.backend() = DesktopExternalFolderBackend(root)
    private suspend fun Target.requireWritable(sessionId: String) {
        if (readOnly) fail("READ_ONLY", "工作区挂载为只读")
        StartupWriteBarrier.requireWritable(sessionId = sessionId, path = root.path)
        StartupWriteBarrier.requireWritable(sessionId = sessionId, path = root.resolve(path.trimStart('/')).path)
    }

    override suspend fun read(sessionId: String, path: String): ByteArray? = read(sessionId, path, 16 * 1024 * 1024)
    override suspend fun read(sessionId: String, path: String, maxBytes: Int): ByteArray? = withContext(Dispatchers.IO) {
        val target = target(sessionId, path)
        val backend = target.backend()
        if (backend.stat(target.path) == null) null else backend.read(target.path, maxBytes.toLong())
    }

    override suspend fun exists(sessionId: String, path: String): Boolean = withContext(Dispatchers.IO) {
        val target = target(sessionId, path)
        target.backend().stat(target.path) != null
    }

    override suspend fun lastModified(sessionId: String, path: String): Long? = withContext(Dispatchers.IO) {
        val target = target(sessionId, path)
        target.backend().stat(target.path)?.lastModified
    }

    override suspend fun write(sessionId: String, path: String, html: String, expectedHash: String?) =
        write(sessionId, path, html.encodeToByteArray(), expectedHash)

    override suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?) {
        withContext(Dispatchers.IO) {
            val target = target(sessionId, path)
            target.requireWritable(sessionId)
            val backend = target.backend()
            ensureParents(backend, target.path)
            backend.write(target.path, bytes, expectedSha256, createOnly = expectedSha256 == null)
        }
    }

    override suspend fun findManifestPaths(sessionId: String): List<String> = withContext(Dispatchers.IO) {
        val target = target(sessionId, "/")
        val backend = target.backend()
        buildList {
            if (backend.stat("/production.json")?.isDirectory == false) add("production.json")
            if (backend.stat("/productions")?.isDirectory == true) {
                backend.list("/productions").filter { it.isDirectory }.take(256).forEach {
                    val file = it.path + "/production.json"
                    if (backend.stat(file)?.isDirectory == false) add(file.trimStart('/'))
                }
            }
        }
    }

    override suspend fun listProductionMedia(sessionId: String, production: Production): List<String> = withContext(Dispatchers.IO) {
        val base = target(sessionId, production.rootPath)
        val backend = base.backend()
        val source = backend.stat(base.path) ?: return@withContext emptyList()
        buildList {
            suspend fun visit(entry: ExternalFolderEntry, depth: Int) {
                if (depth > 12 || size >= 4096) return
                if (entry.isDirectory) {
                    for (child in backend.list(entry.path)) visit(child, depth + 1)
                } else if (MediaTypeSniffer.sniff(byteArrayOf(), entry.name).kind != MediaKind.FILE) {
                    add(production.rootPath.trimEnd('/') + entry.path.removePrefix(base.path))
                }
            }
            visit(source, 0)
        }
    }

    override suspend fun isImageOrVideo(sessionId: String, path: String): Boolean =
        (resolve(sessionId, productionPath(sessionId, path)) as? MediaResolution.Available)?.ref?.kind in
            setOf(MediaKind.IMAGE, MediaKind.VIDEO)

    override suspend fun productionPath(sessionId: String, path: String): String {
        ProductionManifestCodec.validatePath(path)
        return "/$path"
    }

    override suspend fun resolve(sessionId: String, path: String): MediaResolution = withContext(Dispatchers.IO) {
        try {
            val target = target(sessionId, path, mediaRead = true)
            val backend = target.backend()
            val entry = backend.stat(target.path)
                ?: return@withContext MediaResolution.Unavailable(path, MediaUnavailableReason.NOT_FOUND)
            if (entry.isDirectory) return@withContext MediaResolution.Unavailable(path, MediaUnavailableReason.IS_DIRECTORY)
            val source = MediaSource.LocalFile(local.file(target.root, target.path))
            val header = backend.readStream(target.path, Long.MAX_VALUE) { it.readNBytes(4096) }
            val type = MediaTypeSniffer.sniff(header, entry.name)
            val metadata = DesktopMediaMetadataReader.read(type.kind, source) { local.open(target.root, target.path) }
            val result = MediaResolution.Available(MediaRef(target.virtualPath, type.mimeType, type.kind,
                entry.size, entry.sha256, metadata.width, metadata.height, metadata.durationMs), source)
            synchronized(sources) { sources[result] = Binding(sessionId, target, entry) }
            result
        } catch (cancelled: CancellationException) { throw cancelled }
          catch (error: ExternalFolderException) {
            MediaResolution.Unavailable(path, when (error.code) {
                "INVALID_PATH" -> MediaUnavailableReason.INVALID_PATH
                "NOT_FOUND" -> MediaUnavailableReason.NOT_FOUND
                else -> MediaUnavailableReason.UNREADABLE
            })
        } catch (_: Exception) { MediaResolution.Unavailable(path, MediaUnavailableReason.UNREADABLE) }
    }

    override suspend fun open(resolution: MediaResolution.Available): InputStream = withContext(Dispatchers.IO) {
        val binding = synchronized(sources) { sources[resolution] }
            ?: fail("CONFLICT", "请重新解析当前会话媒体")
        val target = target(binding.session, resolution.ref.path, mediaRead = true)
        val current = target.backend().stat(target.path)
        if (target != binding.target || current != binding.receipt) fail("CONFLICT", "媒体来源已变化")
        val stream = local.open(target.root, target.path)
        try {
            if (stream.state().objectId != current?.identity) fail("CONFLICT", "媒体文件身份已变化")
            stream
        } catch (failure: Throwable) {
            stream.close()
            throw failure
        }
    }

    override suspend fun canSave(sessionId: String): Boolean = withContext(Dispatchers.IO) {
        try { !target(sessionId, "/").readOnly }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { false }
    }

    override suspend fun save(
        sessionId: String, payload: MediaPayload, origin: MediaOrigin, mimeTypeHint: String?,
        suggestedName: String?, targetPath: String?,
    ): MediaRef = withContext(Dispatchers.IO) {
        val initial = target(sessionId, targetPath ?: "/")
        initial.requireWritable(sessionId)
        val staged = Files.createTempFile(caches.toPath(), "workspace-media-", ".tmp").toFile()
        try {
            val input = when (payload) {
                is MediaPayload.Bytes -> payload.bytes.inputStream()
                is MediaPayload.Stream -> payload.open()
            }
            val hash = input.use { source ->
                val bounded = object : java.io.FilterInputStream(source) {
                    private var length = 0L
                    override fun read(b: ByteArray, off: Int, len: Int): Int =
                        super.read(b, off, len).also {
                            if (it > 0) length += it
                            if (length > MAX_WORKSPACE_MEDIA_BYTES) fail("TOO_LARGE", "媒体超过工作区保存上限")
                        }
                }
                staged.outputStream().use { copyExternalStream(bounded, it) }
            }
            val type = MediaTypeSniffer.forStorage(staged.inputStream().use { it.readNBytes(4096) }, mimeTypeHint, suggestedName)
            val extension = MediaTypeSniffer.extension(type.mimeType, suggestedName)
            val path = targetPath ?: "/media/${LocalDate.now()}/${origin.prefix}-${hash.take(12)}.$extension"
            val destination = target(sessionId, path)
            destination.requireWritable(sessionId)
            if (destination.root != initial.root || destination.mountId != initial.mountId) fail("CONFLICT", "媒体保存范围已变化")
            val backend = destination.backend()
            ensureParents(backend, destination.path)
            val previous = backend.stat(destination.path)
            if (targetPath == null && previous?.size == staged.length()) {
                val digest = backend.readStream(destination.path, MAX_WORKSPACE_MEDIA_BYTES,
                    ::externalStreamHash)
                if (digest != hash) fail("CONFLICT", "媒体文件已被其它内容占用")
            } else {
                backend.writeStream(destination.path, staged.length()) { output ->
                    staged.inputStream().use { copyExternalStream(it, output) }
                }
            }
            val metadata = DesktopMediaMetadataReader.read(type.kind, MediaSource.LocalFile(staged), staged::inputStream)
            MediaRef(ExternalFolderPaths.normalize(path), type.mimeType, type.kind, staged.length(), hash,
                metadata.width, metadata.height, metadata.durationMs)
        } finally { staged.delete() }
    }

    private suspend fun ensureParents(backend: DesktopExternalFolderBackend, path: String) {
        var parent = ""
        for (part in path.trim('/').split('/').dropLast(1)) {
            parent += "/$part"
            val current = backend.stat(parent)
            if (current == null) {
                try { backend.createDirectory(parent) }
                catch (error: ExternalFolderException) {
                    if (error.code != "CONFLICT" || backend.stat(parent)?.isDirectory != true) throw error
                }
            } else if (!current.isDirectory) fail("INVALID_PATH", "文件父路径不是目录")
        }
    }

    private fun fail(code: String, detail: String): Nothing = throw ExternalFolderException(code, detail)
}
