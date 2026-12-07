package com.promenar.infinity.data.files

import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal fun safeTransferRootName(title: String): String =
    title.map { if (it == '/' || it == '\\' || it.isISOControl()) '-' else it }.joinToString("")
        .trim().take(80).takeUnless { it.isEmpty() || it == "." || it == ".." || WorkspaceInternalPaths.isReservedName(it) }
        ?: "工作区"

internal suspend fun validateTransferAncestry(
    source: FileBackendHandle, from: String, target: FileBackendHandle, parent: String, entry: ExternalFolderEntry,
) {
    fun conflict(): Nothing = throw FileOpException(FileOpCode.CONFLICT, "目标位于来源目录内，或来源包含符号链接")
    val sourcePath = source.physicalRoot?.let { transferPath(it, from) }
    val targetPath = target.physicalRoot?.let { transferPath(it, parent) }
    val canonicalTarget = targetPath?.toRealPath()
    if (sourcePath != null) {
        val root = sourcePath.toRealPath()
        if (canonicalTarget?.startsWith(root) == true) conflict()
        for (ancestor in generateSequence(canonicalTarget) { it.parent }) {
            if (Files.isSameFile(root, ancestor)) conflict()
        }
        val context = currentCoroutineContext()
        val targetIdentity = canonicalTarget?.let { Files.readAttributes(it, BasicFileAttributes::class.java).fileKey() }
        val ancestors = hashSetOf<Any>()
        fun validate(path: Path, depth: Int) {
            context.ensureActive()
            if (depth > DefaultFileOperations.MAX_DEPTH) throw FileOpException(FileOpCode.TOO_LARGE, "目录层级超过传输上限")
            val attrs = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (attrs.isSymbolicLink) conflict()
            if (attrs.isDirectory) {
                val identity = attrs.fileKey()
                if (identity != null && (identity == targetIdentity || !ancestors.add(identity))) conflict()
                try {
                    Files.newDirectoryStream(path).use { children ->
                        children.filterNot { WorkspaceInternalPaths.isReservedName(it.fileName.toString()) }
                            .forEach { validate(it, depth + 1) }
                    }
                } finally { if (identity != null) ancestors.remove(identity) }
            }
        }
        validate(sourcePath, 0)
    }
    if (!sharesIdentityNamespace(source, target)) return
    val identity = entry.identity ?: if (source.locationId == target.locationId) return else conflict()
    var ancestor = parent
    while (true) {
        if (target.backend.stat(ancestor)?.identity == identity) conflict()
        if (ancestor == "/") return
        ancestor = parentFilePath(ancestor)
    }
}

private fun transferPath(root: File, relative: String): Path =
    root.toPath().resolve(normalizeFilePath(relative).removePrefix("/"))

/** 只解析系统共享存储提供商已授权目录的物理等价路径，实际读写仍走 SAF。 */
internal fun sharedSafPhysicalRoot(context: Context, source: String): File? = runCatching {
    val uri = Uri.parse(source)
    if (uri.authority != "com.android.externalstorage.documents") return null
    val id = DocumentsContract.getTreeDocumentId(uri)
    val volumeId = id.substringBefore(':')
    val relative = id.substringAfter(':', "")
    val storage = context.getSystemService(StorageManager::class.java)
    val root = storage.storageVolumes.firstOrNull { volume ->
        if (volumeId == "primary") volume.isPrimary else volume.uuid.equals(volumeId, ignoreCase = true)
    }?.directory ?: return null
    val normalized = com.promenar.infinity.domain.storage.ExternalFolderPaths.normalize(relative)
    root.resolve(normalized.removePrefix("/")).takeIf { it.isDirectory }
}.getOrNull()

/** 文档标识只在同一提供商，远端路径只在同一主机上可比较。 */
internal fun sharesIdentityNamespace(source: FileBackendHandle, target: FileBackendHandle): Boolean {
    if (source.locationId == target.locationId || source.roomRoot != null && source.roomRoot == target.roomRoot) return true
    val from = source.mount ?: return false
    val to = target.mount ?: return false
    return when {
        from.sourceType == "saf_tree" && to.sourceType == "saf_tree" ->
            Uri.parse(from.sourceId).authority == Uri.parse(to.sourceId).authority
        from.sourceType == "sftp_remote" && to.sourceType == "sftp_remote" -> {
            val sourceHost = com.promenar.infinity.domain.storage.SftpRemoteMountSpec.decode(from.sourceId)?.hostAlias
            sourceHost != null && sourceHost == com.promenar.infinity.domain.storage.SftpRemoteMountSpec.decode(to.sourceId)?.hostAlias
        }
        else -> false
    }
}
