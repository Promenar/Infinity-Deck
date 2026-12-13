package com.promenar.infinity.data.repository

import com.promenar.infinity.infra.util.Sha256Utils
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.channels.SeekableByteChannel
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.OpenOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest

internal actual fun defaultWorkspaceContentFileOps(): WorkspaceContentFileOps = DesktopWorkspaceContentFileOps()

/** 桌面内容仓储使用 POSIX 无跟随（NOFOLLOW_LINKS）校验与原子替换，兼容 macOS APFS/OpenJDK。 */
internal class DesktopWorkspaceContentFileOps : WorkspaceContentFileOps {
    override fun readLimited(root: Path, relative: List<String>, maxBytes: Long): ByteArray =
        readStreamLimited(root, relative, maxBytes) { it.readBytes() }

    override fun <T> readStreamLimited(root: Path, relative: List<String>, maxBytes: Long, consume: (InputStream) -> T): T {
        require(maxBytes >= 0)
        val (parent, name) = resolveParentNoFollow(root, relative)
        val target = parent.resolve(name)
        requireRegularFile(target)
        FileChannel.open(target, readOptions).use { channel ->
            if (channel.size() > maxBytes) throw WorkspaceContentTooLargeException(maxBytes)
            return consume(BoundedInput(Channels.newInputStream(channel), maxBytes))
        }
    }

    override fun createFile(root: Path, relative: List<String>, bytes: ByteArray) {
        val (parent, name) = resolveParentNoFollow(root, relative)
        writeNew(parent.resolve(name)) { writeBytes(it, bytes) }
    }

    override fun ensureDirectory(root: Path, relative: List<String>) {
        val (parent, name) = resolveParentNoFollow(root, relative)
        val target = parent.resolve(name)
        val existing = attributesOrNull(target)
        if (existing != null) {
            if (!existing.isDirectory || existing.isSymbolicLink) {
                throw SecurityException("工作区目录不存在或经过符号链接")
            }
            return
        }
        try {
            Files.createDirectory(target, privateDirectory)
        } catch (_: FileAlreadyExistsException) {
            // 并发创建后仍核验目标类型与非符号链接。
        }
        val created = attributesOrNull(target)
        if (created == null || !created.isDirectory || created.isSymbolicLink) {
            throw SecurityException("工作区目录不存在或经过符号链接")
        }
    }

    override fun replaceFile(root: Path, relative: List<String>, bytes: ByteArray): WorkspaceContentRollback {
        val (temporaryName, backupName) = replacementNames(relative)
        val (parent, name) = resolveParentNoFollow(root, relative)
        val target = parent.resolve(name)
        val temporary = parent.resolve(temporaryName)
        val backup = parent.resolve(backupName)
        requireRegularFile(target)
        writeNew(temporary) { writeBytes(it, bytes) }
        try {
            writeNew(backup) { output ->
                FileChannel.open(target, readOptions).use { source ->
                    val buffer = ByteBuffer.allocate(16 * 1024)
                    while (source.read(buffer) > 0) {
                        buffer.flip()
                        while (buffer.hasRemaining()) output.write(buffer)
                        buffer.clear()
                    }
                }
            }
            atomicMove(temporary, target)
        } catch (failure: Throwable) {
            runCatching { Files.deleteIfExists(temporary) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
        return object : WorkspaceContentRollback {
            private var completed = false

            @Synchronized
            override fun commit() {
                if (completed) return
                val (currentParent, _) = resolveParentNoFollow(root, relative)
                Files.deleteIfExists(currentParent.resolve(backupName))
                completed = true
            }

            @Synchronized
            override fun rollback() {
                if (completed) return
                val (currentParent, currentName) = resolveParentNoFollow(root, relative)
                val currentBackup = currentParent.resolve(backupName)
                requireRegularFile(currentBackup)
                atomicMove(currentBackup, currentParent.resolve(currentName))
                completed = true
            }
        }
    }

    override fun reconcileFile(root: Path, relative: List<String>, expectedHash: String) {
        val (temporaryName, backupName) = replacementNames(relative)
        val (parent, name) = resolveParentNoFollow(root, relative)
        val target = parent.resolve(name)
        val temporary = parent.resolve(temporaryName)
        val backup = parent.resolve(backupName)
        val temporaryExists = attributesOrNull(temporary) != null
        val backupExists = attributesOrNull(backup) != null
        if (!temporaryExists && !backupExists) return
        when {
            hash(target) == expectedHash -> Files.deleteIfExists(backup)
            backupExists && hash(backup) == expectedHash -> atomicMove(backup, target)
            else -> error("工作区文件无法按数据库哈希恢复")
        }
        Files.deleteIfExists(temporary)
    }

    override fun delete(root: Path, source: List<String>) {
        val (parent, name) = resolveParentNoFollow(root, source)
        val target = parent.resolve(name)
        requireRegularFile(target)
        Files.delete(target)
    }

    private fun replacementNames(relative: List<String>): Pair<String, String> {
        val token = Sha256Utils.hash(relative.last().toByteArray()).take(24)
        return ".infinity-write-$token" to ".infinity-previous-$token"
    }

    private fun hash(path: Path): String? {
        if (attributesOrNull(path) == null) return null
        requireRegularFile(path)
        val digest = MessageDigest.getInstance("SHA-256")
        FileChannel.open(path, readOptions).use { channel ->
            val buffer = ByteBuffer.allocate(16 * 1024)
            while (channel.read(buffer) > 0) {
                buffer.flip()
                digest.update(buffer)
                buffer.clear()
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun writeNew(path: Path, write: (SeekableByteChannel) -> Unit) {
        val channel = FileChannel.open(path, writeOptions, privateFile)
        try {
            channel.use {
                write(it)
                it.force(true)
            }
        } catch (failure: Throwable) {
            runCatching { Files.deleteIfExists(path) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    private fun writeBytes(channel: SeekableByteChannel, bytes: ByteArray) {
        val buffer = ByteBuffer.wrap(bytes)
        while (buffer.hasRemaining()) channel.write(buffer)
    }

    private fun atomicMove(source: Path, target: Path) {
        try {
            Files.move(source, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: UnsupportedOperationException) {
            Files.move(source, target, REPLACE_EXISTING)
        }
    }

    private fun attributesOrNull(path: Path): BasicFileAttributes? = try {
        Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
    } catch (_: NoSuchFileException) {
        null
    }

    private fun requireRegularFile(path: Path) {
        val entry = attributesOrNull(path) ?: throw NoSuchFileException(path.toString())
        if (entry.isSymbolicLink || !entry.isRegularFile) {
            throw SecurityException("工作区只允许访问普通文件")
        }
    }

    private fun resolveParentNoFollow(root: Path, relative: List<String>): Pair<Path, String> {
        require(relative.isNotEmpty()) { "工作区路径不能为空" }
        require(root.isAbsolute && root == root.normalize()) { "工作区根目录必须是规范绝对路径" }
        val rootAttrs = attributesOrNull(root)
        if (rootAttrs == null || rootAttrs.isSymbolicLink || !rootAttrs.isDirectory) {
            throw SecurityException("工作区根目录不存在或经过符号链接")
        }
        var current = root
        val parentSegments = relative.dropLast(1)
        for (part in parentSegments) {
            validateSegment(part)
            current = current.resolve(part)
            val attrs = attributesOrNull(current)
            if (attrs == null || attrs.isSymbolicLink || !attrs.isDirectory) {
                throw SecurityException("工作区父目录不存在或经过符号链接")
            }
        }
        val leaf = relative.last()
        validateSegment(leaf)
        return current to leaf
    }

    private fun validateSegment(part: String) {
        require(part.isNotEmpty() && part != "." && part != ".." && '/' !in part && '\\' !in part && part.none(Char::isISOControl)) {
            "无效的工作区路径段"
        }
    }

    private class BoundedInput(input: InputStream, private val limit: Long) : FilterInputStream(input) {
        private var count = 0L

        override fun read(): Int = super.read().also { if (it >= 0) record(1) }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            super.read(buffer, offset, length).also { if (it > 0) record(it.toLong()) }

        override fun skip(length: Long): Long = super.skip(length).also(::record)

        private fun record(bytes: Long) {
            if (bytes > limit - count) throw WorkspaceContentTooLargeException(limit)
            count += bytes
        }
    }

    private companion object {
        val readOptions = setOf<OpenOption>(READ, NOFOLLOW_LINKS)
        val writeOptions = setOf<OpenOption>(WRITE, CREATE_NEW, NOFOLLOW_LINKS)
        val privateDirectory = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"))
        val privateFile = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))
    }
}
