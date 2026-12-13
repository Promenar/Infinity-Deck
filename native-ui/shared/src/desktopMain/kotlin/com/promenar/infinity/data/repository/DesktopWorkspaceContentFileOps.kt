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
import java.nio.file.SecureDirectoryStream
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributeView
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest

internal actual fun defaultWorkspaceContentFileOps(): WorkspaceContentFileOps = DesktopWorkspaceContentFileOps()

/** 桌面内容仓储使用 POSIX 文件和目录句柄，替换记录由数据库中的内容哈希裁决。 */
internal class DesktopWorkspaceContentFileOps : WorkspaceContentFileOps {
    override fun readLimited(root: Path, relative: List<String>, maxBytes: Long): ByteArray =
        readStreamLimited(root, relative, maxBytes) { it.readBytes() }

    override fun <T> readStreamLimited(root: Path, relative: List<String>, maxBytes: Long, consume: (InputStream) -> T): T =
        withParent(root, relative) { parent, name ->
            require(maxBytes >= 0)
            requireRegularFile(parent, name)
            parent.newByteChannel(name, readOptions).use { channel ->
                if (channel.size() > maxBytes) throw WorkspaceContentTooLargeException(maxBytes)
                consume(BoundedInput(Channels.newInputStream(channel), maxBytes))
            }
        }

    override fun createFile(root: Path, relative: List<String>, bytes: ByteArray) =
        withParent(root, relative) { parent, name -> writeNew(parent, name) { writeBytes(it, bytes) } }

    override fun ensureDirectory(root: Path, relative: List<String>) {
        withParent(root, relative) { parent, name ->
            if (attributes(parent, name)?.isDirectory == true) return@withParent
            val absoluteParent = pathBelow(root, relative.dropLast(1))
            val identity = parent.getFileAttributeView(BasicFileAttributeView::class.java).readAttributes().fileKey()
            verifyDirectory(absoluteParent, identity)
            try {
                Files.createDirectory(absoluteParent.resolve(name), privateDirectory)
            } catch (_: FileAlreadyExistsException) {
                // 并发创建后仍按已打开的父目录核验子项。
            }
            verifyDirectory(absoluteParent, identity)
            require(attributes(parent, name)?.isDirectory == true) { "工作区目录不存在或经过符号链接" }
        }
    }

    override fun replaceFile(root: Path, relative: List<String>, bytes: ByteArray): WorkspaceContentRollback {
        val (temporary, backup) = replacementNames(relative)
        withParent(root, relative) { parent, name ->
            requireRegularFile(parent, name)
            writeNew(parent, temporary) { writeBytes(it, bytes) }
            try {
                writeNew(parent, backup) { output ->
                    parent.newByteChannel(name, readOptions).use { source ->
                        val buffer = ByteBuffer.allocate(16 * 1024)
                        while (source.read(buffer) > 0) {
                            buffer.flip()
                            while (buffer.hasRemaining()) output.write(buffer)
                            buffer.clear()
                        }
                    }
                }
                parent.move(temporary, parent, name)
            } catch (failure: Throwable) {
                runCatching { deleteIfPresent(parent, temporary) }.exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        }
        return object : WorkspaceContentRollback {
            private var completed = false

            @Synchronized
            override fun commit() {
                if (completed) return
                withParent(root, relative) { parent, _ -> deleteIfPresent(parent, backup) }
                completed = true
            }

            @Synchronized
            override fun rollback() {
                if (completed) return
                withParent(root, relative) { parent, name ->
                    requireRegularFile(parent, backup)
                    parent.move(backup, parent, name)
                }
                completed = true
            }
        }
    }

    override fun reconcileFile(root: Path, relative: List<String>, expectedHash: String) {
        val (temporary, backup) = replacementNames(relative)
        withParent(root, relative) { parent, name ->
            val temporaryExists = attributes(parent, temporary) != null
            val backupExists = attributes(parent, backup) != null
            if (!temporaryExists && !backupExists) return@withParent
            when {
                hash(parent, name) == expectedHash -> deleteIfPresent(parent, backup)
                backupExists && hash(parent, backup) == expectedHash -> parent.move(backup, parent, name)
                else -> error("工作区文件无法按数据库哈希恢复")
            }
            deleteIfPresent(parent, temporary)
        }
    }

    override fun delete(root: Path, source: List<String>) =
        withParent(root, source) { parent, name -> parent.deleteFile(name) }

    private fun replacementNames(relative: List<String>): Pair<Path, Path> {
        val token = Sha256Utils.hash(relative.last().toByteArray()).take(24)
        return Path.of(".infinity-write-$token") to Path.of(".infinity-previous-$token")
    }

    private fun hash(parent: SecureDirectoryStream<Path>, name: Path): String? {
        if (attributes(parent, name) == null) return null
        requireRegularFile(parent, name)
        val digest = MessageDigest.getInstance("SHA-256")
        parent.newByteChannel(name, readOptions).use { channel ->
            val buffer = ByteBuffer.allocate(16 * 1024)
            while (channel.read(buffer) > 0) {
                buffer.flip()
                digest.update(buffer)
                buffer.clear()
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun writeNew(parent: SecureDirectoryStream<Path>, name: Path, write: (SeekableByteChannel) -> Unit) {
        val channel = parent.newByteChannel(name, writeOptions, privateFile)
        try {
            channel.use {
                write(it)
                (it as FileChannel).force(true)
            }
        } catch (failure: Throwable) {
            runCatching { deleteIfPresent(parent, name) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    private fun writeBytes(channel: SeekableByteChannel, bytes: ByteArray) {
        val buffer = ByteBuffer.wrap(bytes)
        while (buffer.hasRemaining()) channel.write(buffer)
    }

    private fun attributes(parent: SecureDirectoryStream<Path>, name: Path): BasicFileAttributes? = try {
        parent.getFileAttributeView(name, BasicFileAttributeView::class.java, NOFOLLOW_LINKS).readAttributes()
    } catch (_: NoSuchFileException) {
        null
    }

    private fun requireRegularFile(parent: SecureDirectoryStream<Path>, name: Path) {
        val entry = attributes(parent, name) ?: throw NoSuchFileException(name.toString())
        if (!entry.isRegularFile) throw SecurityException("工作区只允许访问普通文件")
    }

    private fun deleteIfPresent(parent: SecureDirectoryStream<Path>, name: Path) {
        try {
            parent.deleteFile(name)
        } catch (_: NoSuchFileException) {
        }
    }

    private fun verifyDirectory(path: Path, expected: Any?) {
        val attributes = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (expected == null || !attributes.isDirectory || attributes.fileKey() != expected) {
            throw SecurityException("工作区父目录在操作中发生变化")
        }
    }

    private fun pathBelow(root: Path, relative: List<String>): Path {
        require(root.isAbsolute && root == root.normalize()) { "工作区根目录必须是规范绝对路径" }
        return relative.fold(root) { path, part ->
            require(part.isNotEmpty() && part != "." && part != ".." && '/' !in part && '\\' !in part && part.none(Char::isISOControl)) {
                "无效的工作区路径段"
            }
            path.resolve(part)
        }
    }

    private fun <T> withParent(root: Path, relative: List<String>, action: (SecureDirectoryStream<Path>, Path) -> T): T {
        require(relative.isNotEmpty()) { "工作区路径不能为空" }
        val target = pathBelow(root, relative)
        val absoluteParent = target.parent
        val providerStream = Files.newDirectoryStream(absoluteParent.root)
        if (providerStream !is SecureDirectoryStream<*>) {
            providerStream.close()
            throw UnsupportedOperationException("当前文件系统不提供安全目录句柄")
        }
        @Suppress("UNCHECKED_CAST")
        var parent = providerStream as SecureDirectoryStream<Path>
        try {
            for (segment in absoluteParent) {
                val next = parent.newDirectoryStream(segment, NOFOLLOW_LINKS)
                try {
                    parent.close()
                } catch (failure: Throwable) {
                    runCatching { next.close() }.exceptionOrNull()?.let(failure::addSuppressed)
                    throw failure
                }
                parent = next
            }
            return action(parent, target.fileName)
        } finally {
            parent.close()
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
