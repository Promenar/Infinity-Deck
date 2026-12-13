package com.promenar.infinity.data.files

import com.promenar.infinity.data.linux.LinuxFilePaths
import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import com.promenar.infinity.data.storage.RealPathExternalFolderBackend
import com.promenar.infinity.data.storage.RealPathFileSystem
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** 只读视图锚定 rootfs，写操作以其下独立的 root 目录句柄为边界。 */
internal class LinuxRootfsExternalFolderBackend(
    rootfs: File,
    available: () -> Boolean = { true },
    fileSystem: RealPathFileSystem = defaultRealPathFileSystem(),
) : ExternalFolderBackend {
    private val reader = RealPathExternalFolderBackend(
        rootfs, BLOCKED.mapTo(mutableSetOf()) { rootfs.toPath().resolve(it.removePrefix("/")) },
        available, fileSystem, migrateTemporariesOnAccess = false, forbiddenName = LinuxFilePaths::isLink2SymlinkName,
    )
    private val writer = RealPathExternalFolderBackend(
        rootfs.resolve("root"), emptySet(), available, fileSystem,
        migrateTemporariesOnAccess = false, forbiddenName = LinuxFilePaths::isLink2SymlinkName,
    )

    override suspend fun stat(path: String) = reader.stat(readPath(path))
    override suspend fun list(path: String) = reader.list(readPath(path))
    override suspend fun read(path: String, maxBytes: Long) = reader.read(readPath(path), maxBytes)
    override suspend fun <T> readStream(path: String, maxBytes: Long, consume: suspend (InputStream) -> T): T =
        reader.readStream(readPath(path), maxBytes, consume)
    override suspend fun availableBytes(path: String) = reader.availableBytes(readPath(path))

    override suspend fun validateTree(path: String) {
        val source = readPath(path)
        if (source == "/") throw FileOpException(FileOpCode.PERMISSION_LOST, "不能复制整个 Linux 根文件系统")
        reader.validateTree(source)
    }

    override suspend fun write(path: String, content: ByteArray, expectedSha256: String?, createOnly: Boolean) =
        writer.write(writePath(path), content, expectedSha256, createOnly).inRootfs()

    override suspend fun writeStream(path: String, expectedSize: Long, createOnly: Boolean, produce: suspend (OutputStream) -> Unit) =
        writer.writeStream(writePath(path), expectedSize, createOnly, produce).inRootfs()

    override suspend fun createDirectory(path: String) = writer.createDirectory(writePath(path)).inRootfs()

    override suspend fun delete(path: String, expectedSha256: String?) = writer.delete(writePath(path), expectedSha256)

    override suspend fun deleteForTransfer(path: String, expected: ExternalFolderEntry, expectedSha256: String?) {
        val relative = writePath(path)
        writer.deleteForTransfer(relative, expected.copy(path = relative), expectedSha256)
    }

    override suspend fun move(sourcePath: String, targetPath: String) = writer.move(writePath(sourcePath), writePath(targetPath))

    override suspend fun copy(sourcePath: String, targetPath: String) {
        val source = readPath(sourcePath)
        val target = writePath(targetPath)
        if (source == "/root") throw FileOpException(FileOpCode.CONFLICT, "不能将目录复制到其子目录")
        if (source.startsWith("/root/")) {
            writer.copy(writePath(source), target)
        } else {
            if (source == "/") validateTree(source)
            copyTree(reader, source, writer, target)
        }
    }

    fun requireMutablePath(path: String) { writePath(path) }

    private fun ExternalFolderEntry.inRootfs() = copy(path = "/root$path")

    private companion object {
        val BLOCKED = setOf("/proc", "/sys", "/dev", "/run")

        fun readPath(path: String): String = normalizeFilePath(path).also { normalized ->
            val first = "/" + normalized.removePrefix("/").substringBefore('/')
            if (BLOCKED.any { it.equals(first, ignoreCase = true) }) {
                throw FileOpException(FileOpCode.PERMISSION_LOST, "禁止访问 Linux 伪文件系统目录")
            }
        }

        fun writePath(path: String): String = readPath(path).let {
            if (!it.startsWith("/root/")) throw FileOpException(FileOpCode.READ_ONLY, "仅 Linux 主目录中的普通文件和子目录可修改")
            it.removePrefix("/root")
        }
    }
}
