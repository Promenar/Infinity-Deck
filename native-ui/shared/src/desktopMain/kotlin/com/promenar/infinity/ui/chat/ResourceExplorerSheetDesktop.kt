package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationCapabilities
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.files.FileOpFailure
import com.promenar.infinity.domain.files.FileOpOutcome
import com.promenar.infinity.domain.files.FileOperations
import com.promenar.infinity.domain.files.FilePreview
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.FileSearchHit
import com.promenar.infinity.domain.files.FileSearchQuery
import com.promenar.infinity.domain.files.PinnedFolderStore
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.MimeTypes
import com.promenar.infinity.ui.chat.components.ResourceExplorerViewModel
import com.promenar.infinity.ui.chat.components.ResourceExplorerWorkspaceAccess
import com.promenar.infinity.ui.library.DesktopLibraryRuntime
import com.promenar.infinity.ui.library.LocalDesktopLibraryRuntime
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal val LocalDesktopResourceExplorerGraph = staticCompositionLocalOf<DesktopAppGraph?> { null }

@Composable
internal actual fun rememberPlatformResourceExplorerViewModel(sessionId: String): ResourceExplorerViewModel {
    val graph = LocalDesktopResourceExplorerGraph.current
    return viewModel(
        key = "desktop-resource-explorer-vm:$sessionId",
        factory = remember(graph) {
            viewModelFactory {
                initializer {
                    val active = requireNotNull(graph) { "未注入桌面端 DesktopAppGraph" }
                    ResourceExplorerViewModel(
                        workspaceRepo = active.indexedWorkspace,
                        workspaceAccess = object : ResourceExplorerWorkspaceAccess {
                            override suspend fun resolve(sessionId: String) = active.resolveS2Workspace(sessionId)
                        },
                    )
                }
            }
        },
    )
}

@Composable
internal actual fun rememberPlatformResourceExplorerServices(sessionId: String): ResourceExplorerPlatformServices {
    val sharedRuntime = LocalDesktopLibraryRuntime.current
    val graph = LocalDesktopResourceExplorerGraph.current
    return remember(sharedRuntime, graph, sessionId) {
        resolveDesktopResourceExplorerServices(sharedRuntime, graph, sessionId)
    }
}

/** 优先复用全局注入的同源 [DesktopLibraryRuntime] 服务，孤立预览或旧单测回退会话局部文件服务。 */
internal fun resolveDesktopResourceExplorerServices(
    sharedRuntime: DesktopLibraryRuntime?,
    graph: DesktopAppGraph?,
    sessionId: String,
): ResourceExplorerPlatformServices {
    val runtime = sharedRuntime?.takeIf { graph == null || it.graph === graph }
    return if (runtime != null) {
        ResourceExplorerPlatformServices(
            fileManagerServices = runtime.fileManagerServices,
            externalFolderManager = runtime.externalFolderManager,
        )
    } else {
        ResourceExplorerPlatformServices(
            fileManagerServices = DesktopSessionFileManagerServices(graph, sessionId),
            externalFolderManager = null,
        )
    }
}

/** 桌面端会话资源管理器：直连 [DesktopAppGraph] 对应的真实工作区目录，支持浏览、搜索、预览与常规文件操作。 */
internal class DesktopSessionFileManagerServices(
    private val graph: DesktopAppGraph?,
    private val ownerSessionId: String,
) : FileManagerServices {
    private val pinned = MutableStateFlow<List<FileRef>>(emptyList())

    override val locations: com.promenar.infinity.domain.files.FileLocationsSource =
        object : com.promenar.infinity.domain.files.FileLocationsSource {
            override fun observeLibraryLocations(): Flow<List<FileLocation>> = flowOf(emptyList())
            override fun observeLinuxHome(): Flow<FileLocation?> = flowOf(null)
            override fun observeSessionLocations(sessionId: String): Flow<List<FileLocation>> {
                val active = graph?.takeIf { sessionId == ownerSessionId } ?: return flowOf(emptyList())
                return active.observeWorkspaceChanges()
                    .map { resolveLocations(active, sessionId).map { it.location } }
                    .distinctUntilChanged()
            }
        }

    override val operations: FileOperations = object : FileOperations {
        private suspend fun rootOf(locationId: String): File {
            val active = graph ?: throw FileOpException(FileOpCode.UNSUPPORTED, "未注入桌面应用图")
            return resolveLocations(active, ownerSessionId).firstOrNull { it.location.id == locationId }?.root
                ?: throw FileOpException(FileOpCode.NOT_FOUND, "会话工作区不可用")
        }

        private fun resolveWithin(root: File, relativePath: String): File {
            val canonicalRoot = root.canonicalFile
            val trimmed = relativePath.trim().trim('/')
            val target = if (trimmed.isEmpty()) canonicalRoot else File(canonicalRoot, trimmed).canonicalFile
            if (!target.toPath().startsWith(canonicalRoot.toPath())) {
                throw FileOpException(FileOpCode.INVALID_NAME, "路径越出工作区边界")
            }
            return target
        }

        private fun relativePath(root: File, file: File): String {
            val fromRoot = root.canonicalFile.toPath().relativize(file.canonicalFile.toPath()).toString().replace('\\', '/')
            return if (fromRoot.isBlank()) "/" else "/$fromRoot"
        }

        private fun toFileItem(locationId: String, root: File, file: File): FileItem = FileItem(
            ref = FileRef(locationId, relativePath(root, file)),
            name = file.name,
            isDirectory = file.isDirectory,
            sizeBytes = if (file.isFile) file.length() else 0L,
            lastModified = file.lastModified(),
            mimeType = if (file.isDirectory) null else MimeTypes.fromFileName(file.name),
            childCount = if (file.isDirectory) file.listFiles()?.size else null,
        )

        override suspend fun list(locationId: String, path: String): List<FileItem> = withContext(Dispatchers.IO) {
            val root = rootOf(locationId)
            val dir = resolveWithin(root, path)
            if (!dir.isDirectory) throw FileOpException(FileOpCode.NOT_FOUND)
            dir.listFiles().orEmpty().map { toFileItem(locationId, root, it) }
        }

        override suspend fun stat(ref: FileRef): FileItem? = withContext(Dispatchers.IO) {
            val root = rootOf(ref.locationId)
            val file = resolveWithin(root, ref.path)
            if (!file.exists()) null else toFileItem(ref.locationId, root, file)
        }

        override suspend fun search(locationId: String, query: FileSearchQuery, limit: Int): List<FileSearchHit> =
            withContext(Dispatchers.IO) {
                val root = rootOf(locationId)
                val base = resolveWithin(root, query.withinPath ?: "/")
                if (!base.isDirectory) return@withContext emptyList()
                val needle = query.text.trim()
                val hits = mutableListOf<FileSearchHit>()
                base.walkTopDown().forEach { file ->
                    if (hits.size >= limit) return@forEach
                    if (file == base) return@forEach
                    if (needle.isNotEmpty() && !file.name.contains(needle, ignoreCase = true)) return@forEach
                    val after = query.modifiedAfter
                    if (after != null && file.lastModified() < after) return@forEach
                    val item = toFileItem(locationId, root, file)
                    val parent = file.parentFile?.let { relativePath(root, it) } ?: "/"
                    hits += FileSearchHit(item, parent)
                }
                hits
            }

        override suspend fun createFolder(parent: FileRef, name: String): FileItem = withContext(Dispatchers.IO) {
            val clean = validateSingleSegmentName(name)
            val root = rootOf(parent.locationId)
            val dir = File(resolveWithin(root, parent.path), clean)
            if (!dir.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())) {
                throw FileOpException(FileOpCode.INVALID_NAME)
            }
            if (dir.exists()) throw FileOpException(FileOpCode.NAME_EXISTS)
            if (!dir.mkdirs()) throw FileOpException(FileOpCode.IO)
            toFileItem(parent.locationId, root, dir)
        }

        override suspend fun createTextFile(parent: FileRef, name: String, content: String): FileItem = withContext(Dispatchers.IO) {
            val clean = validateSingleSegmentName(name)
            val root = rootOf(parent.locationId)
            val file = File(resolveWithin(root, parent.path), clean)
            if (!file.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())) {
                throw FileOpException(FileOpCode.INVALID_NAME)
            }
            if (file.exists()) throw FileOpException(FileOpCode.NAME_EXISTS)
            file.writeText(content, Charsets.UTF_8)
            toFileItem(parent.locationId, root, file)
        }

        override suspend fun saveTextFile(ref: FileRef, content: String, expectedSha256: String): FileItem =
            withContext(Dispatchers.IO) {
                val root = rootOf(ref.locationId)
                val file = resolveWithin(root, ref.path)
                if (!file.isFile) throw FileOpException(FileOpCode.NOT_FOUND)
                val currentHash = computeStreamingSha256(file)
                if (expectedSha256.isNotBlank() && currentHash != expectedSha256) throw FileOpException(FileOpCode.CONFLICT)
                file.writeText(content, Charsets.UTF_8)
                toFileItem(ref.locationId, root, file)
            }

        override suspend fun rename(ref: FileRef, newName: String): FileItem = withContext(Dispatchers.IO) {
            val clean = validateSingleSegmentName(newName)
            val root = rootOf(ref.locationId)
            val rootCanonical = root.canonicalFile
            val source = resolveWithin(root, ref.path)
            if (source == rootCanonical) throw FileOpException(FileOpCode.READ_ONLY)
            val parentDir = source.parentFile ?: throw FileOpException(FileOpCode.READ_ONLY)
            val target = File(parentDir, clean)
            if (!target.canonicalFile.toPath().startsWith(rootCanonical.toPath())) {
                throw FileOpException(FileOpCode.INVALID_NAME)
            }
            if (target.exists()) throw FileOpException(FileOpCode.NAME_EXISTS)
            if (!source.renameTo(target)) throw FileOpException(FileOpCode.IO)
            toFileItem(ref.locationId, root, target)
        }

        override suspend fun copy(sources: List<FileRef>, targetDirectory: FileRef): FileOpOutcome = withContext(Dispatchers.IO) {
            val targetRoot = rootOf(targetDirectory.locationId)
            val targetDir = resolveWithin(targetRoot, targetDirectory.path)
            val targetDirPath = targetDir.canonicalFile.toPath()
            val succeeded = mutableListOf<FileRef>()
            val failed = mutableListOf<FileOpFailure>()
            sources.forEach { srcRef ->
                runCatching {
                    val srcRoot = rootOf(srcRef.locationId)
                    val src = resolveWithin(srcRoot, srcRef.path)
                    if (src.isDirectory && targetDirPath.startsWith(src.canonicalFile.toPath())) {
                        throw FileOpException(FileOpCode.INVALID_NAME, "不能复制到源目录内部")
                    }
                    val dst = uniqueSibling(targetDir, src.name)
                    if (!src.copyRecursively(dst, overwrite = false)) throw FileOpException(FileOpCode.IO)
                    succeeded += FileRef(targetDirectory.locationId, relativePath(targetRoot, dst))
                }.onFailure { err ->
                    failed += FileOpFailure(srcRef, (err as? FileOpException)?.code ?: FileOpCode.IO)
                }
            }
            FileOpOutcome(succeeded, failed)
        }

        override suspend fun move(sources: List<FileRef>, targetDirectory: FileRef): FileOpOutcome = withContext(Dispatchers.IO) {
            val targetRoot = rootOf(targetDirectory.locationId)
            val targetDir = resolveWithin(targetRoot, targetDirectory.path)
            val targetDirPath = targetDir.canonicalFile.toPath()
            val succeeded = mutableListOf<FileRef>()
            val failed = mutableListOf<FileOpFailure>()
            sources.forEach { srcRef ->
                runCatching {
                    val srcRoot = rootOf(srcRef.locationId)
                    val srcRootCanonical = srcRoot.canonicalFile
                    val src = resolveWithin(srcRoot, srcRef.path)
                    if (src == srcRootCanonical) throw FileOpException(FileOpCode.READ_ONLY)
                    if (src.isDirectory && targetDirPath.startsWith(src.canonicalFile.toPath())) {
                        throw FileOpException(FileOpCode.INVALID_NAME, "不能移动到源目录内部")
                    }
                    val dst = File(targetDir, src.name)
                    if (dst.canonicalFile == src.canonicalFile) {
                        succeeded += FileRef(targetDirectory.locationId, relativePath(targetRoot, dst))
                        return@runCatching
                    }
                    if (dst.exists()) throw FileOpException(FileOpCode.NAME_EXISTS)
                    if (!src.renameTo(dst)) {
                        if (!src.copyRecursively(dst, overwrite = false)) throw FileOpException(FileOpCode.IO)
                        src.deleteRecursively()
                    }
                    succeeded += FileRef(targetDirectory.locationId, relativePath(targetRoot, dst))
                }.onFailure { err ->
                    val code = (err as? FileOpException)?.code ?: FileOpCode.IO
                    failed += FileOpFailure(srcRef, code)
                }
            }
            FileOpOutcome(succeeded, failed)
        }

        override suspend fun delete(sources: List<FileRef>): FileOpOutcome = withContext(Dispatchers.IO) {
            val succeeded = mutableListOf<FileRef>()
            val failed = mutableListOf<FileOpFailure>()
            sources.forEach { ref ->
                runCatching {
                    val root = rootOf(ref.locationId)
                    val target = resolveWithin(root, ref.path)
                    if (target == root.canonicalFile) throw FileOpException(FileOpCode.READ_ONLY)
                    if (!target.deleteRecursively()) throw FileOpException(FileOpCode.IO)
                    succeeded += ref
                }.onFailure { err ->
                    failed += FileOpFailure(ref, (err as? FileOpException)?.code ?: FileOpCode.IO)
                }
            }
            FileOpOutcome(succeeded, failed)
        }

        override suspend fun compress(sources: List<FileRef>, targetDirectory: FileRef, archiveName: String): FileItem =
            withContext(Dispatchers.IO) {
                val safeArchiveBase = validateSingleSegmentName(archiveName)
                val targetRoot = rootOf(targetDirectory.locationId)
                val targetDir = resolveWithin(targetRoot, targetDirectory.path)
                val name = if (safeArchiveBase.endsWith(".zip", ignoreCase = true)) safeArchiveBase else "$safeArchiveBase.zip"
                val out = uniqueSibling(targetDir, name)
                val outCanonical = out.canonicalFile
                if (!outCanonical.toPath().startsWith(targetRoot.canonicalFile.toPath())) {
                    throw FileOpException(FileOpCode.INVALID_NAME)
                }
                ZipOutputStream(out.outputStream().buffered()).use { zip ->
                    sources.forEach { srcRef ->
                        val src = resolveWithin(rootOf(srcRef.locationId), srcRef.path)
                        val base = src.parentFile ?: src
                        src.walkTopDown().filter { it.isFile && it.canonicalFile != outCanonical }.forEach { file ->
                            val entryName = base.toPath().relativize(file.toPath()).toString().replace('\\', '/')
                            zip.putNextEntry(ZipEntry(entryName))
                            file.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
                toFileItem(targetDirectory.locationId, targetRoot, out)
            }

        override suspend fun extract(archive: FileRef, targetDirectory: FileRef): FileItem = withContext(Dispatchers.IO) {
            val src = resolveWithin(rootOf(archive.locationId), archive.path)
            val targetRoot = rootOf(targetDirectory.locationId)
            val outDir = uniqueSibling(resolveWithin(targetRoot, targetDirectory.path), src.nameWithoutExtension)
            outDir.mkdirs()
            val outCanonical = outDir.canonicalFile.toPath()
            var entryCount = 0
            var totalBytes = 0L
            val buffer = ByteArray(16 * 1024)
            try {
                ZipFile(src).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        entryCount++
                        if (entryCount > MAX_ZIP_EXTRACT_ENTRIES) {
                            throw FileOpException(FileOpCode.TOO_LARGE, "压缩包条目数量超出安全上限")
                        }
                        val dest = File(outDir, entry.name).canonicalFile
                        val destPath = dest.toPath()
                        if (!destPath.startsWith(outCanonical) || (!entry.isDirectory && destPath == outCanonical)) {
                            continue
                        }
                        if (entry.isDirectory) {
                            dest.mkdirs()
                        } else {
                            dest.parentFile?.mkdirs()
                            zip.getInputStream(entry).use { input ->
                                dest.outputStream().buffered().use { out ->
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read < 0) break
                                        totalBytes += read
                                        if (totalBytes > MAX_ZIP_EXTRACT_BYTES) {
                                            throw FileOpException(FileOpCode.TOO_LARGE, "解压总大小超出安全上限")
                                        }
                                        out.write(buffer, 0, read)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (error: Throwable) {
                runCatching { outDir.deleteRecursively() }
                throw error
            }
            toFileItem(targetDirectory.locationId, targetRoot, outDir)
        }

        override suspend fun importUris(uris: List<String>, targetDirectory: FileRef): FileOpOutcome = withContext(Dispatchers.IO) {
            val targetRoot = rootOf(targetDirectory.locationId)
            val targetDir = resolveWithin(targetRoot, targetDirectory.path)
            val succeeded = mutableListOf<FileRef>()
            val failed = mutableListOf<FileOpFailure>()
            uris.forEach { raw ->
                runCatching {
                    val src = resolveDesktopChatFile(raw) ?: throw FileOpException(FileOpCode.INVALID_NAME)
                    if (!src.isFile) throw FileOpException(FileOpCode.NOT_FOUND)
                    val safeName = validateSingleSegmentName(src.name)
                    val dst = uniqueSibling(targetDir, safeName)
                    src.copyTo(dst, overwrite = false)
                    succeeded += FileRef(targetDirectory.locationId, relativePath(targetRoot, dst))
                }.onFailure { err ->
                    failed += FileOpFailure(FileRef(targetDirectory.locationId, raw), (err as? FileOpException)?.code ?: FileOpCode.IO)
                }
            }
            FileOpOutcome(succeeded, failed)
        }

        override suspend fun importText(text: String, targetDirectory: FileRef, name: String): FileItem =
            createTextFile(targetDirectory, name, text)

        override suspend fun preview(ref: FileRef, maxTextBytes: Int): FilePreview = withContext(Dispatchers.IO) {
            val file = resolveWithin(rootOf(ref.locationId), ref.path)
            if (!file.isFile) return@withContext FilePreview.Unsupported
            val mime = MimeTypes.fromFileName(file.name).orEmpty()
            when {
                mime.startsWith("image/") -> FilePreview.Image(file.toURI().toString())
                mime.startsWith("audio/") -> FilePreview.Audio(file.toURI().toString(), null)
                mime.startsWith("video/") -> FilePreview.Video(file.toURI().toString(), null)
                mime == "application/pdf" -> FilePreview.Pdf(file.toURI().toString(), null)
                file.extension.equals("zip", ignoreCase = true) -> runCatching {
                    ZipFile(file).use { zip ->
                        val all = zip.entries().toList().map { it.name }
                        FilePreview.Archive(all.take(100), all.size)
                    }
                }.getOrDefault(FilePreview.Unsupported)
                else -> {
                    val bytes = file.inputStream().use { it.readNBytes(maxTextBytes + 1) }
                    val truncated = bytes.size > maxTextBytes
                    val slice = if (truncated) bytes.copyOf(maxTextBytes) else bytes
                    val text = slice.toString(Charsets.UTF_8)
                    val sha = if (truncated) null else Sha256Utils.hash(slice)
                    FilePreview.Text(
                        content = text,
                        truncated = truncated,
                        markdown = file.extension.lowercase() in setOf("md", "markdown"),
                        sha256 = sha,
                    )
                }
            }
        }

        override suspend fun shareUri(ref: FileRef): String = withContext(Dispatchers.IO) {
            resolveWithin(rootOf(ref.locationId), ref.path).toURI().toString()
        }
    }

    override val pins: PinnedFolderStore = object : PinnedFolderStore {
        override fun observePins(): Flow<List<FileRef>> = pinned
        override suspend fun pin(ref: FileRef): Boolean {
            if (ref in pinned.value || pinned.value.size >= PinnedFolderStore.MAX_PINS) return false
            pinned.value = pinned.value + ref
            return true
        }
        override suspend fun unpin(ref: FileRef) {
            pinned.value = pinned.value - ref
        }
    }

    /** 松手后重新从会话解析目录，拒绝过期的工作区和越界路径。 */
    internal suspend fun resolveDraftFile(ref: FileRef): Pair<File, File?>? = withContext(Dispatchers.IO) {
        val active = graph ?: return@withContext null
        val locations = resolveLocations(active, ownerSessionId)
        val root = locations.firstOrNull { it.location.id == ref.locationId }?.root ?: return@withContext null
        val workspace = locations.firstOrNull { !it.location.isSecondarySessionPrivate }?.root
        draftFileInRoot(root, ref.path)?.let { it to workspace }
    }

    private data class ResolvedLocation(val location: FileLocation, val root: File)

    private suspend fun resolveLocations(active: DesktopAppGraph, sessionId: String): List<ResolvedLocation> =
        withContext(Dispatchers.IO) {
            val session = active.database.sessionDao().getById(sessionId) ?: return@withContext emptyList()
            val workspace = active.resolveS2Workspace(sessionId)
            val current = workspace as? SessionWorkspace.Directory
            val privateRoot = if (workspace == SessionWorkspace.Private || session.workspaceRootUuid != null) {
                try {
                    File(active.ensurePrivateRoot(sessionId).physicalRootPath)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            } else null
            buildList {
                if (current != null) {
                    val identity = Sha256Utils.hash(current.workspace.id + "\u0000" + current.root.path)
                    val branch = session.worktreeDirectory != null
                    add(location(
                        sessionId, "desktop-workspace:$identity", current.root, current.workspace.displayName,
                        if (branch) FileLocationKind.BRANCH_WORKTREE else FileLocationKind.PROJECT, secondary = false,
                        workspace = current.workspace.takeUnless { branch },
                    ))
                }
                if (privateRoot != null) {
                    val secondary = workspace != SessionWorkspace.Private
                    val id = if (secondary) {
                        val scope = current?.root?.path ?: (workspace as? SessionWorkspace.Unavailable)?.workspaceId.orEmpty()
                        "desktop-private:${Sha256Utils.hash(sessionId + "\u0000" + scope)}"
                    } else "desktop-session:$sessionId"
                    add(location(sessionId, id, privateRoot, session.title, FileLocationKind.SESSION_WORKSPACE, secondary))
                }
            }
        }

    private fun location(
        sessionId: String,
        id: String,
        root: File,
        title: String,
        kind: FileLocationKind,
        secondary: Boolean,
        workspace: WorkspaceEntity? = null,
    ) = ResolvedLocation(
        FileLocation(
            id = id, kind = kind, title = title, sessionId = sessionId,
            displayPath = root.absolutePath, builtinExecutionPath = root.absolutePath,
            workspaceId = workspace?.id,
            storageKind = when {
                kind == FileLocationKind.BRANCH_WORKTREE -> FileLocationStorageKind.BRANCH_WORKTREE
                workspace?.kind == WorkspaceEntity.KIND_SHARED -> FileLocationStorageKind.SHARED_STORAGE
                workspace != null -> FileLocationStorageKind.APP_PROJECT
                else -> FileLocationStorageKind.BUILTIN
            },
            isSecondarySessionPrivate = secondary,
            capabilities = FileLocationCapabilities(
                writable = true, deletable = true, archive = true, editable = true,
                git = !secondary, terminal = !secondary,
            ),
        ),
        root,
    )

    private fun uniqueSibling(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").takeIf { '.' in name && it.isNotEmpty() }
        var n = 2
        while (candidate.exists()) {
            candidate = File(dir, if (ext != null) "$base ($n).$ext" else "$base ($n)")
            n++
        }
        return candidate
    }

    private fun computeStreamingSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun validateSingleSegmentName(raw: String): String {
        val clean = raw.trim()
        if (
            clean.isEmpty() ||
            clean == "." ||
            clean == ".." ||
            '/' in clean ||
            '\\' in clean ||
            clean.any { it.code < 0x20 || it.code == 0x7F }
        ) {
            throw FileOpException(FileOpCode.INVALID_NAME)
        }
        return clean
    }

    companion object {
        private const val MAX_ZIP_EXTRACT_ENTRIES = 10_000
        private const val MAX_ZIP_EXTRACT_BYTES = 512L * 1024L * 1024L
    }
}
