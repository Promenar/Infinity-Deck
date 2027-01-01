package com.promenar.infinity.data.storage

import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.AccessDeniedException
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** APFS 目录后端。访问逐级固定对象身份，文件句柄以 NOFOLLOW_LINKS 打开。 */
class DesktopExternalFolderBackend(
    root: File,
    private val available: () -> Boolean = { true },
) : ExternalFolderBackend {
    private val root = root.toPath().toAbsolutePath().normalize()
    private val writes = writeLocks[(this.root.hashCode() and Int.MAX_VALUE) % writeLocks.size]
    private val rootIdentity by lazy {
        val initial = attributes(this.root) ?: fail("UNAVAILABLE", "挂载根不存在")
        if (!initial.isDirectory || initial.isSymbolicLink) fail("INVALID_PATH", "挂载根必须为真实目录")
        identity(initial)
    }

    override suspend fun stat(path: String): ExternalFolderEntry? = io {
        val checked = locate(path) ?: return@io null
        checked.verify()
        checked.entry()
    }

    override suspend fun list(path: String): List<ExternalFolderEntry> = io {
        val directory = requirePath(path).requireDirectory()
        val entries = Files.newDirectoryStream(directory.path).use { stream ->
            directory.verify()
            stream.mapNotNull { child ->
                val name = child.fileName.toString()
                if (WorkspaceInternalPaths.isReservedName(name)) return@mapNotNull null
                val attrs = attributes(child) ?: return@mapNotNull null
                if (attrs.isSymbolicLink || !attrs.isRegularFile && !attrs.isDirectory) return@mapNotNull null
                entry(child, attrs)
            }.sortedBy { it.name }
        }
        directory.verify()
        entries
    }

    override suspend fun read(path: String, maxBytes: Long): ByteArray {
        val limit = maxBytes.coerceAtMost(Int.MAX_VALUE.toLong() - 8)
        return readStream(path, limit) { it.readBytes() }
    }

    override suspend fun <T> readStream(path: String, maxBytes: Long, consume: suspend (InputStream) -> T): T = io {
        val checked = requirePath(path).requireFile()
        if (maxBytes < 0 || checked.attributes.size() > maxBytes) tooLarge()
        FileChannel.open(checked.path, READ, NOFOLLOW_LINKS).use { channel ->
            checked.verify(version = true)
            if (channel.size() > maxBytes) tooLarge()
            val input = LimitedInput(Channels.newInputStream(channel), maxBytes)
            consume(input).also { checked.verify(version = true) }
        }
    }

    override suspend fun write(
        path: String, content: ByteArray, expectedSha256: String?, createOnly: Boolean,
    ): ExternalFolderEntry = mutate {
        publish(path, content.size.toLong(), expectedSha256, createOnly) { it.write(content) }
    }

    override suspend fun writeStream(
        path: String, expectedSize: Long, createOnly: Boolean, produce: suspend (OutputStream) -> Unit,
    ): ExternalFolderEntry = mutate {
        if (!createOnly) fail("UNSUPPORTED", "流式传输只允许新建文件")
        publish(path, expectedSize, null, true, produce = produce)
    }

    internal suspend fun writeBoundStream(
        path: String, expectedSize: Long, expected: ExternalFolderEntry?,
        beforeCommit: (String) -> Unit, committed: (String) -> Unit,
        produce: (OutputStream) -> Unit,
    ): ExternalFolderEntry = mutate {
        val current = locate(path)?.requireFile()?.entry()
        if (current != expected) conflict()
        publish(path, expectedSize, null, expected == null, beforeCommit, committed) { produce(it) }
    }

    override suspend fun availableBytes(path: String): Long = io {
        val checked = requirePath(path).requireDirectory()
        Files.getFileStore(checked.path).usableSpace.also { checked.verify() }
    }

    override suspend fun createDirectory(path: String): ExternalFolderEntry = mutate {
        val (parent, target) = mutationTarget(path)
        parent.verify()
        Files.createDirectory(target)
        requirePath(path).requireDirectory().entry()
    }

    override suspend fun delete(path: String, expectedSha256: String?) = mutate {
        val checked = requireMutationPath(path)
        if (expectedSha256 != null) verifyDigest(checked, expectedSha256)
        validateTree(checked.virtualPath)
        removeTree(checked, 0)
    }

    override suspend fun deleteForTransfer(path: String, expected: ExternalFolderEntry, expectedSha256: String?) = mutate {
        val checked = requireMutationPath(path)
        val actual = checked.entry()
        if (actual.identity != expected.identity || actual.isDirectory != expected.isDirectory ||
            !actual.isDirectory && (actual.size != expected.size || actual.lastModified != expected.lastModified)) conflict()
        if (!actual.isDirectory) verifyDigest(checked, expectedSha256 ?: conflict())
        checked.verify(version = !actual.isDirectory)
        Files.delete(checked.path)
    }

    override suspend fun validateTree(path: String) = io { visitTree(requirePath(path), 0) }

    override suspend fun copy(sourcePath: String, targetPath: String) {
        validateTree(sourcePath)
        val target = ExternalFolderPaths.normalize(targetPath)
        val source = ExternalFolderPaths.normalize(sourcePath)
        if (target == source || target.startsWith(source.trimEnd('/') + "/")) conflict()
        ExternalStreamingMove.move(this, source, this, target, null, {}, removeSource = false)
    }

    override suspend fun move(sourcePath: String, targetPath: String) {
        validateTree(sourcePath)
        val source = ExternalFolderPaths.normalize(sourcePath)
        val target = ExternalFolderPaths.normalize(targetPath)
        if (target == source || target.startsWith(source.trimEnd('/') + "/")) conflict()
        ExternalTreeTransfer.move(this, source, this, target)
    }

    private suspend fun publish(
        raw: String, size: Long, digest: String?, createOnly: Boolean,
        beforeCommit: (String) -> Unit = {}, committed: (String) -> Unit = {},
        produce: suspend (OutputStream) -> Unit,
    ): ExternalFolderEntry {
        if (size < 0) tooLarge()
        val (parent, target) = mutationTarget(raw)
        val previous = locate(raw)?.requireFile()
        if (previous != null && createOnly) conflict()
        if (digest != null) verifyDigest(previous ?: conflict(), digest)
        val staged = parent.path.resolve(".infinity-write-${UUID.randomUUID()}")
        parent.verify()
        var stagedKey: Any? = null
        try {
            val sha256 = FileChannel.open(staged, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { channel ->
                parent.verify()
                stagedKey = attributes(staged)?.let(::identity) ?: conflict()
                val hash = produceExternalStream(Channels.newOutputStream(channel), size, produce)
                channel.force(true)
                hash
            }
            currentCoroutineContext().ensureActive()
            parent.verify()
            if (attributes(staged)?.let(::identity) != stagedKey) conflict()
            beforeCommit(sha256)
            if (previous == null) {
                // 硬链接发布与目标不存在的检查由文件系统原子完成。
                Files.createLink(target, staged)
            } else {
                previous.verify(version = true)
                if (digest != null) verifyDigest(previous, digest)
                previous.verify(version = true)
                Files.move(staged, target, ATOMIC_MOVE, REPLACE_EXISTING)
            }
            committed(sha256)
            return requirePath(raw).requireFile().entry().copy(sha256 = sha256)
        } finally {
            if (stagedKey != null) runCatching {
                parent.verify()
                if (attributes(staged)?.let(::identity) == stagedKey) Files.delete(staged)
            }
        }
    }

    private suspend fun verifyDigest(checked: Checked, expected: String) {
        val digest = MessageDigest.getInstance("SHA-256")
        readStream(checked.virtualPath, Long.MAX_VALUE) { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        if (!digest.externalHex().equals(expected, ignoreCase = true)) conflict()
        checked.verify(version = true)
    }

    private suspend fun visitTree(checked: Checked, depth: Int) {
        currentCoroutineContext().ensureActive()
        if (depth > MAX_DEPTH) tooLarge()
        checked.verify()
        if (checked.attributes.isDirectory) {
            children(checked, skipRootReserved = checked.virtualPath == "/").forEach { visitTree(it, depth + 1) }
            checked.verify()
        }
    }

    private suspend fun removeTree(checked: Checked, depth: Int) {
        currentCoroutineContext().ensureActive()
        if (depth > MAX_DEPTH) tooLarge()
        checked.verify()
        if (checked.attributes.isDirectory) children(checked).forEach { removeTree(it, depth + 1) }
        checked.verify(version = !checked.attributes.isDirectory)
        Files.delete(checked.path)
    }

    private fun children(parent: Checked, skipRootReserved: Boolean = false): List<Checked> = Files.newDirectoryStream(parent.path).use { stream ->
        parent.verify()
        stream.mapNotNull { child ->
            val name = child.fileName.toString()
            if (skipRootReserved && WorkspaceInternalPaths.isReservedName(name)) return@mapNotNull null
            ExternalFolderPaths.validateName(name)
            requirePath(parent.virtualPath.trimEnd('/') + "/" + name)
        }
    }

    private fun mutationTarget(raw: String): Pair<Checked, Path> {
        val path = ExternalFolderPaths.normalize(raw)
        if (path == "/") fail("INVALID_PATH", "不能修改挂载根")
        val parent = requirePath(path.substringBeforeLast('/').ifEmpty { "/" }).requireDirectory()
        return parent to parent.path.resolve(path.substringAfterLast('/'))
    }

    private fun requireMutationPath(raw: String): Checked {
        mutationTarget(raw)
        return requirePath(raw)
    }

    private fun requirePath(raw: String): Checked = locate(raw) ?: fail("NOT_FOUND", "文件或目录不存在")

    private fun locate(raw: String): Checked? {
        val virtual = ExternalFolderPaths.normalize(raw)
        val absolute = root.resolve(virtual.trimStart('/'))
        val chain = linkedMapOf<Path, BasicFileAttributes>()
        var current = requireNotNull(absolute.root)
        val rootAttributes = attributes(current) ?: fail("UNAVAILABLE", "挂载不可用")
        chain[current] = rootAttributes
        for (part in absolute) {
            if (!chain.getValue(current).isDirectory) fail("INVALID_PATH", "路径段必须为目录")
            current = current.resolve(part)
            val attrs = attributes(current) ?: return null
            if (attrs.isSymbolicLink || !attrs.isDirectory && !attrs.isRegularFile) {
                fail("INVALID_PATH", "路径经过符号链接或非普通文件")
            }
            val key = identity(attrs)
            if (current == root && key != rootIdentity) conflict()
            chain[current] = attrs
        }
        return Checked(virtual, absolute, chain)
    }

    private inner class Checked(
        val virtualPath: String,
        val path: Path,
        private val chain: Map<Path, BasicFileAttributes>,
    ) {
        val attributes get() = chain.getValue(path)
        fun requireDirectory(): Checked = apply {
            if (!attributes.isDirectory) fail("INVALID_PATH", "路径不是目录")
        }
        fun requireFile(): Checked = apply {
            if (!attributes.isRegularFile) fail("INVALID_PATH", "路径不是普通文件")
        }
        fun entry() = this@DesktopExternalFolderBackend.entry(path, attributes)
        fun verify(version: Boolean = false) {
            for ((component, before) in chain) {
                val after = Companion.attributes(component) ?: conflict()
                if (after.isSymbolicLink || identity(after) != identity(before) ||
                    version && component == path && (after.size() != before.size() ||
                        after.lastModifiedTime() != before.lastModifiedTime())) conflict()
            }
        }
    }

    private fun entry(path: Path, attrs: BasicFileAttributes): ExternalFolderEntry {
        val relative = root.relativize(path).joinToString("/", prefix = "/")
        return ExternalFolderEntry(relative, path.fileName?.toString().orEmpty(), attrs.isDirectory,
            if (attrs.isDirectory) 0 else attrs.size(), attrs.lastModifiedTime().toMillis(), identity = identity(attrs).toString())
    }

    private suspend fun <T> mutate(action: suspend () -> T): T = io { writes.withLock { action() } }

    private suspend fun <T> io(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        if (!available()) fail("UNAVAILABLE", "挂载不可用")
        try { action() }
        catch (_: AccessDeniedException) { fail("UNAVAILABLE", "目录访问被拒绝") }
        catch (_: NoSuchFileException) { fail("NOT_FOUND", "文件或目录不存在") }
        catch (_: FileAlreadyExistsException) { conflict() }
        catch (_: DirectoryNotEmptyException) { conflict() }
    }

    private class LimitedInput(input: InputStream, private var remaining: Long) : FilterInputStream(input) {
        override fun read(): Int {
            val value = super.read()
            if (value >= 0 && remaining-- == 0L) tooLarge()
            return value
        }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            val bound = if (remaining == Long.MAX_VALUE) length else minOf(length.toLong(), remaining + 1).toInt()
            val count = super.read(bytes, offset, bound)
            if (count > remaining) tooLarge()
            if (count > 0) remaining -= count
            return count
        }
        override fun skip(n: Long): Long = 0
        override fun markSupported(): Boolean = false
    }

    private companion object {
        const val MAX_DEPTH = 32
        val writeLocks = Array(64) { Mutex() }
        fun attributes(path: Path): BasicFileAttributes? =
            try { Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS) }
            catch (_: NoSuchFileException) { null }
        fun identity(attributes: BasicFileAttributes): Any =
            attributes.fileKey() ?: fail("UNAVAILABLE", "存储未提供文件身份")
        fun conflict(): Nothing = fail("CONFLICT", "文件或目录已发生变化")
        fun tooLarge(): Nothing = fail("TOO_LARGE", "文件或目录超过处理上限")
        fun fail(code: String, detail: String): Nothing = throw ExternalFolderException(code, detail)
    }
}
