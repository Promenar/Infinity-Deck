package com.promenar.infinity.data.media

import com.promenar.infinity.data.storage.BoundRealPathDirectory
import com.promenar.infinity.data.storage.BoundRealPathRead
import com.promenar.infinity.data.storage.RealPathFileSystem
import com.promenar.infinity.domain.storage.ExternalFolderException
import java.io.File
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.FilterInputStream
import java.util.concurrent.atomic.AtomicBoolean

/** 复用目录后端的逐段 fd 绑定；打开文件后不再沿原绝对路径重新寻址。 */
internal class MediaLocalAccess(private val fileSystem: RealPathFileSystem) {
    fun file(root: File, relative: String): File {
        val base = root.absoluteFile.toPath().normalize()
        val target = base.resolve(relative.trimStart('/')).normalize()
        if (!target.startsWith(base) || root.canonicalFile.toPath() != base || !target.toFile().canonicalFile.toPath().startsWith(base)) {
            throw ExternalFolderException("INVALID_PATH", "媒体路径越出工作区或经过符号链接")
        }
        return target.toFile()
    }

    fun open(
        root: File, relative: String, expectedRootKey: String? = null, expectedRevision: String? = null,
    ): MediaFileStream {
        val target = file(root, relative)
        val opened = mutableListOf<BoundRealPathDirectory>()
        try {
            var directory = fileSystem.openFileSystemRoot().also(opened::add)
            val parent = target.toPath().parent
            val rootPath = root.absoluteFile.toPath().normalize()
            val rootObjectId = expectedRootKey?.let(::androidObjectId)
            for ((index, component) in parent.withIndex()) {
                directory = directory.openDirectory(component.toString()).also(opened::add)
                if (expectedRootKey != null && index + 1 == rootPath.nameCount) {
                    val actual = directory.state().objectId
                    if (actual != expectedRootKey && actual != rootObjectId) {
                        throw SecurityException("媒体文件所属工作区根已被替换")
                    }
                }
            }
            val name = target.name
            val state = directory.stat(name) ?: throw ExternalFolderException("NOT_FOUND", "媒体文件不存在")
            if (state.isSymbolicLink) throw ExternalFolderException("INVALID_PATH", "不允许通过符号链接读取媒体")
            if (!state.isRegularFile) throw ExternalFolderException("UNAVAILABLE", "媒体来源必须是普通文件")
            val source = directory.openRead(name)
            try {
                val openedState = source.state()
                if (!openedState.isRegularFile) throw ExternalFolderException("UNAVAILABLE", "媒体来源必须是普通文件")
                if (expectedRootKey != null && (openedState.objectId != state.objectId ||
                        expectedRevision != null && openedState.revision != expectedRevision)) {
                    throw ExternalFolderException("CONFLICT", "媒体文件已变化，请重新解析路径")
                }
                return MediaFileStream(source, expectedRevision)
            } catch (failure: Throwable) {
                source.close()
                throw failure
            }
        } finally {
            opened.asReversed().forEach { it.close() }
        }
    }

    // Android 的目录 fd 使用十进制设备号与 inode，NIO fileKey 使用十六进制设备号。
    private fun androidObjectId(fileKey: String): String? {
        val match = Regex("\\(dev=([0-9a-fA-F]+),ino=([0-9]+)\\)").matchEntire(fileKey) ?: return null
        val (device, inode) = match.destructured
        return "${device.toULongOrNull(16) ?: return null}:$inode"
    }
}

internal class MediaFileStream(
    private val source: BoundRealPathRead,
    private val expectedRevision: String? = null,
) : FilterInputStream(source.input) {
    private val closed = AtomicBoolean()
    fun state() = source.state()
    val descriptor: FileDescriptor? get() = (source.input as? FileInputStream)?.fd

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try {
            if (expectedRevision != null && state().revision != expectedRevision) {
                throw ExternalFolderException("CONFLICT", "媒体文件在读取期间发生变化，请重新解析路径")
            }
        } finally { source.close() }
    }
}
