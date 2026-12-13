package com.promenar.infinity.data.git

import com.promenar.infinity.platform.defaultPlatformCapabilities
import java.nio.channels.FileChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes

/** 仓库相对路径的校验：以 `/` 分隔，不允许空片段、`.`、`..`、反斜杠、NUL，也不进入 `.git`。 */
object GitPaths {
    fun segments(path: String): List<String> {
        if (path.isEmpty() || path.startsWith('/') || '\\' in path || '\u0000' in path) throw GitUnsafePathException(path)
        val parts = path.split('/')
        if (parts.any { it.isEmpty() || it == "." || it == ".." } || parts.any { it.equals(".git", ignoreCase = true) }) {
            throw GitUnsafePathException(path)
        }
        return parts
    }

    fun isSafe(path: String): Boolean = runCatching { segments(path) }.isSuccess
}

class GitUnsafePathException(val path: String, message: String = "路径无效或越出工作区：$path") : IOException(message)

/** 按目录读取工作区一侧的文件内容（未暂存与未跟踪差异的新侧）。 */
fun interface GitWorkTreeReader {
    /** 文件不存在或不是普通文件时返回 [GitFileContent.Absent]；路径不安全时抛出 [GitUnsafePathException]。 */
    suspend fun read(root: File, path: String): GitFileContent
}

/** Android 优先使用打开的目录描述符，macOS 逐段校验目录身份并以 NOFOLLOW_LINKS 打开文件。 */
class NioGitWorkTreeReader(
    private val maxBytes: Int = GitInspectLimits.MAX_CONTENT_BYTES,
    private val pathFallback: Boolean = defaultPlatformCapabilities().isDesktop,
) : GitWorkTreeReader {
    override suspend fun read(root: File, path: String): GitFileContent = withContext(Dispatchers.IO) { readBlocking(root, path) }

    fun readBlocking(root: File, path: String): GitFileContent {
        val segments = GitPaths.segments(path)
        val rootPath = root.toPath()
        val expected = try {
            Files.readAttributes(rootPath, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: NoSuchFileException) {
            throw IOException("工作区根目录不存在")
        }
        if (expected.isSymbolicLink || !expected.isDirectory) throw GitUnsafePathException(path, "工作区根目录无效")
        readDescriptorGitWorkTree(rootPath, segments, path, expected, ::readChannel) {
            symlinkContent(rootPath, segments)
        }?.let { return it }
        if (!pathFallback) throw IOException("当前文件系统不支持描述符相对访问，拒绝按路径读取")
        val realRoot = rootPath.toRealPath()
        if (lstat(realRoot)?.fileKey() != expected.fileKey()) throw GitUnsafePathException(path, "工作区根目录已变化")
        return readByPath(realRoot, segments, path)
    }

    private fun readByPath(root: Path, segments: List<String>, path: String): GitFileContent {
        var current = root
        val ancestors = linkedMapOf(root to (lstat(root)?.fileKey() ?: throw GitUnsafePathException(path)))
        fun verifyAncestors() {
            for ((directory, key) in ancestors) {
                val state = lstat(directory)
                if (state?.isDirectory != true || state.isSymbolicLink || state.fileKey() != key) {
                    throw GitUnsafePathException(path, "工作区目录在读取期间被替换")
                }
            }
        }
        for (segment in segments.dropLast(1)) {
            current = current.resolve(segment)
            val state = lstat(current) ?: return GitFileContent.Absent
            if (state.isSymbolicLink) throw GitUnsafePathException(path, "路径经过符号链接：$path")
            if (!state.isDirectory) return GitFileContent.Absent
            ancestors[current] = state.fileKey() ?: throw GitUnsafePathException(path)
        }
        val target = current.resolve(segments.last())
        val state = lstat(target) ?: return GitFileContent.Absent
        return when {
            state.isSymbolicLink -> {
                verifyAncestors()
                symlinkContent(root, segments).also {
                    verifyAncestors()
                    if (lstat(target)?.fileKey() != state.fileKey()) throw GitUnsafePathException(path)
                }
            }
            !state.isRegularFile -> GitFileContent.Absent
            else -> {
                val channel = try {
                    verifyAncestors()
                    FileChannel.open(target, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)
                } catch (_: NoSuchFileException) {
                    return GitFileContent.Absent
                }
                channel.use {
                    verifyAncestors()
                    if (lstat(target)?.fileKey() != state.fileKey()) throw GitUnsafePathException(path, "文件在读取期间被替换")
                    readChannel(channel).also {
                        verifyAncestors()
                        if (lstat(target)?.fileKey() != state.fileKey()) throw GitUnsafePathException(path)
                    }
                }
            }
        }
    }

    private fun lstat(path: Path): BasicFileAttributes? = try {
        Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    } catch (_: NoSuchFileException) {
        null
    }

    /** 超限文件只读取前 [GitInspectLimits.BINARY_SNIFF_BYTES] 字节判断二进制。 */
    private fun readChannel(channel: SeekableByteChannel): GitFileContent {
        val size = channel.size()
        val limit = if (size > maxBytes) GitInspectLimits.BINARY_SNIFF_BYTES.toLong() else maxBytes.toLong() + 1
        val output = ByteArrayOutputStream(minOf(size, limit).toInt().coerceAtLeast(0))
        val buffer = ByteBuffer.allocate(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (total < limit) {
            buffer.clear()
            buffer.limit(minOf(buffer.capacity().toLong(), limit - total).toInt())
            val count = channel.read(buffer)
            if (count < 0) break
            output.write(buffer.array(), 0, count)
            total += count
        }
        val bytes = output.toByteArray()
        // 读取期间文件可能增长：以实际读到的字节数判断是否超限。
        val truncated = size > maxBytes || bytes.size > maxBytes
        return content(bytes, size = if (truncated) maxOf(size, bytes.size.toLong()) else bytes.size.toLong(), truncated = truncated)
    }

    private fun symlinkContent(root: Path, segments: List<String>): GitFileContent {
        val target = Files.readSymbolicLink(segments.fold(root) { current, part -> current.resolve(part) })
        val bytes = target.toString().toByteArray(Charsets.UTF_8)
        return content(bytes, bytes.size.toLong(), truncated = bytes.size > maxBytes).copy(symlink = true)
    }

    private fun content(bytes: ByteArray, size: Long, truncated: Boolean): GitFileContent {
        val sniff = minOf(bytes.size, GitInspectLimits.BINARY_SNIFF_BYTES)
        val binary = (0 until sniff).any { bytes[it] == 0.toByte() }
        return GitFileContent(
            exists = true,
            binary = binary,
            truncated = truncated,
            size = size,
            text = if (binary || truncated) null else bytes.toString(Charsets.UTF_8),
        )
    }
}

internal expect fun readDescriptorGitWorkTree(
    rootPath: Path,
    segments: List<String>,
    path: String,
    expected: BasicFileAttributes,
    readChannel: (SeekableByteChannel) -> GitFileContent,
    readLink: () -> GitFileContent,
): GitFileContent?
