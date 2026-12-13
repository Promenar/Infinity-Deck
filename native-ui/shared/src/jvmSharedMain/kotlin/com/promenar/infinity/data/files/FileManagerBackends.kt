package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalMount
import java.io.InputStream
import java.io.OutputStream
import java.io.File
import com.promenar.infinity.startup.StartupWriteBarrier

internal data class FileBackendHandle(
    val locationId: String,
    val backend: ExternalFolderBackend,
    val sessionIds: List<String>,
    val writable: Boolean,
    val roomRoot: String? = null,
    val roomSession: String? = null,
    val roomBackend: TransferWorkspaceBackend? = null,
    val mount: ExternalMount? = null,
    val requireMutablePath: (String) -> Unit = {},
    val physicalRoot: File? = null,
    val rootName: String? = null,
    val allowRootCopy: Boolean = true,
    val moveRoot: (suspend (FileBackendHandle, String) -> Unit)? = null,
) {
    suspend fun confirmCreated(): Boolean = roomBackend?.confirmCreated() ?: true
}

/** Linux 主目录与文件工具共享 rootfs；删除尝试后使相关进程内基准失效。 */
internal class LinuxHomeVersionCleanupBackend(
    private val delegate: ExternalFolderBackend,
    private val guestRoot: String = "/root",
    private val forget: (String) -> Unit,
) : ExternalFolderBackend by delegate {
    override suspend fun delete(path: String, expectedSha256: String?) {
        val guestPath = guestRoot + normalizeFilePath(path)
        try { delegate.delete(path, expectedSha256) } finally { forget(guestPath) }
    }
    override suspend fun deleteForTransfer(path: String, expected: ExternalFolderEntry, expectedSha256: String?) {
        val guestPath = guestRoot + normalizeFilePath(path)
        try { delegate.deleteForTransfer(path, expected, expectedSha256) } finally { forget(guestPath) }
    }
}

/** 把会话挂载的虚拟前缀收敛为位置内路径，同时固定挂载身份。 */
internal class MountedBackend(private val base: ExternalFolderBackend, private val mount: ExternalMount) : ExternalFolderBackend {
    private fun path(path: String) = ExternalMountPaths.virtualPath(mount, normalizeFilePath(path))
    private fun item(entry: ExternalFolderEntry, path: String) = entry.copy(path = normalizeFilePath(path))
    override suspend fun stat(path: String) = base.stat(path(path))?.let { item(it, path) }
    override suspend fun list(path: String) = base.list(path(path)).map { item(it, joinFilePath(path, it.name)) }
    override suspend fun read(path: String, maxBytes: Long) = base.read(path(path), maxBytes)
    override suspend fun <T> readStream(path: String, maxBytes: Long, consume: suspend (InputStream) -> T): T =
        base.readStream(path(path), maxBytes, consume)
    override suspend fun write(path: String, content: ByteArray, expectedSha256: String?, createOnly: Boolean) =
        item(base.write(path(path), content, expectedSha256, createOnly), path)
    override suspend fun writeStream(path: String, expectedSize: Long, createOnly: Boolean, produce: suspend (OutputStream) -> Unit) =
        item(base.writeStream(path(path), expectedSize, createOnly, produce), path)
    override suspend fun availableBytes(path: String) = base.availableBytes(path(path))
    override suspend fun createDirectory(path: String) = item(base.createDirectory(path(path)), path)
    override suspend fun delete(path: String, expectedSha256: String?) = base.delete(path(path), expectedSha256)
    override suspend fun deleteForTransfer(path: String, expected: ExternalFolderEntry, expectedSha256: String?) =
        base.deleteForTransfer(path(path), expected.copy(path = path(path)), expectedSha256)
    override suspend fun copy(sourcePath: String, targetPath: String) = base.copy(path(sourcePath), path(targetPath))
    override suspend fun move(sourcePath: String, targetPath: String) = base.move(path(sourcePath), path(targetPath))
    override suspend fun validateTree(path: String) = base.validateTree(path(path))
}

/** 未绑定会话的目录也按物理范围检查启动隔离；每个写原语再次核验。 */
internal class StartupFileBackend(
    private val delegate: ExternalFolderBackend,
    private val sessions: List<String>,
    private val physicalRoot: suspend () -> File,
) : ExternalFolderBackend by delegate {
    private suspend fun <T> writing(paths: List<String>, action: suspend () -> T): T {
        val root = physicalRoot().canonicalFile
        val owners: List<String?> = if (sessions.isEmpty()) listOf(null) else sessions
        for (owner in owners) {
            StartupWriteBarrier.requireWritable(sessionId = owner, path = root.path)
            for (path in paths) {
                val relative = normalizeFilePath(path).removePrefix("/")
                StartupWriteBarrier.requireWritable(sessionId = owner, path = File(root, relative).canonicalPath)
            }
        }
        return action()
    }

    override suspend fun write(path: String, content: ByteArray, expectedSha256: String?, createOnly: Boolean) =
        writing(listOf(path)) { delegate.write(path, content, expectedSha256, createOnly) }
    override suspend fun writeStream(path: String, expectedSize: Long, createOnly: Boolean, produce: suspend (OutputStream) -> Unit) =
        writing(listOf(path)) { delegate.writeStream(path, expectedSize, createOnly, produce) }
    override suspend fun createDirectory(path: String) = writing(listOf(path)) { delegate.createDirectory(path) }
    override suspend fun delete(path: String, expectedSha256: String?) = writing(listOf(path)) { delegate.delete(path, expectedSha256) }
    override suspend fun deleteForTransfer(path: String, expected: ExternalFolderEntry, expectedSha256: String?) =
        writing(listOf(path)) { delegate.deleteForTransfer(path, expected, expectedSha256) }
    override suspend fun move(sourcePath: String, targetPath: String) =
        writing(listOf(sourcePath, targetPath)) { delegate.move(sourcePath, targetPath) }
    override suspend fun copy(sourcePath: String, targetPath: String) =
        writing(listOf(targetPath)) { delegate.copy(sourcePath, targetPath) }
}
