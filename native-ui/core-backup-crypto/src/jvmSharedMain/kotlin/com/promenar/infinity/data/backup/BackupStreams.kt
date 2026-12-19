package com.promenar.infinity.data.backup

import java.io.InputStream
import java.io.OutputStream
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.READ
import java.security.MessageDigest

public sealed class BackupBlob {
    public abstract val size: Long
    public abstract fun open(): InputStream

    public class File(public val path: Path) : BackupBlob() {
        override val size: Long get() = Files.size(path)

        override fun open(): InputStream {
            BackupPathGuards.rejectSymlinkAncestors(path)
            if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw BackupValidationException("暂存内容不是普通文件")
            return Files.newInputStream(path, NOFOLLOW_LINKS)
        }
    }

    public class Bytes(public val bytes: ByteArray) : BackupBlob() {
        override val size: Long get() = bytes.size.toLong()
        override fun open(): InputStream = bytes.inputStream()
    }

    public class Slice(public val path: Path, public val offset: Long, override val size: Long) : BackupBlob() {
        init {
            require(offset >= 0 && size >= 0)
        }

        override fun open(): InputStream {
            val pool = BackupSlicePool(path)
            try {
                return pool.open(this)
            } catch (error: Throwable) {
                try {
                    pool.close()
                } catch (closeError: Throwable) {
                    error.addSuppressed(closeError)
                }
                throw error
            }
        }
    }
}

/** 同一暂存池共享只读句柄。切片须顺序读完，再由暂存池统一关闭句柄。 */
public class BackupSlicePool(public val path: Path) : AutoCloseable {
    private val channel: FileChannel
    private val input: InputStream

    init {
        val absolute = path.toAbsolutePath()
        BackupPathGuards.rejectSymlinkAncestors(absolute)
        if (!Files.isRegularFile(absolute, NOFOLLOW_LINKS)) throw BackupValidationException("暂存内容不是普通文件")
        channel = FileChannel.open(absolute, READ, NOFOLLOW_LINKS)
        input = Channels.newInputStream(channel)
    }

    public fun open(slice: BackupBlob.Slice): InputStream {
        require(slice.path == path)
        val fileSize = channel.size()
        if (slice.offset > fileSize || slice.size > fileSize - slice.offset) {
            throw BackupValidationException("暂存切片超出文件范围")
        }
        channel.position(slice.offset)
        return BackupStreams.limited(input, slice.size)
    }

    override fun close(): Unit = input.close()
}

public data class BackupSourceEntry(
    val path: String,
    val layer: BackupLayer,
    val blob: BackupBlob,
    val expectedSha256: String? = null,
)

public object BackupStreams {
    public const val BUFFER_BYTES: Int = 64 * 1024
    private const val HEX_DIGITS = "0123456789abcdef"

    // ZIP 中央目录、清单与分块认证的传输余量独立于解压内容预算。
    public const val MAX_WIRE_BYTES: Long = BackupPackageLimits.MAX_TOTAL_BYTES + 8L * 1024 * 1024

    public fun copy(
        input: InputStream,
        output: OutputStream,
        limit: Long,
        digest: MessageDigest? = null,
        buffer: ByteArray? = null,
    ): Long {
        val bytes = buffer ?: ByteArray(minOf(BUFFER_BYTES.toLong(), maxOf(limit, 1L)).toInt())
        require(bytes.isNotEmpty())
        var total = 0L
        try {
            while (true) {
                if (Thread.currentThread().isInterrupted) throw java.util.concurrent.CancellationException()
                val count = input.read(bytes)
                if (count < 0) break
                if (count == 0) continue
                if (count > limit - total) {
                    throw BackupValidationException("备份内容超过容量上限", reason = BackupFailureReason.CAPACITY_EXCEEDED)
                }
                output.write(bytes, 0, count)
                digest?.update(bytes, 0, count)
                total += count
            }
            return total
        } finally {
            if (buffer == null) bytes.fill(0)
        }
    }

    public data class CopiedBlob(val blob: BackupBlob.File, val sha256: String)

    public fun stableCopy(source: Path, target: Path, expectedSize: Long, hook: (Path) -> Unit = {}): BackupBlob.File =
        stableCopyWithDigest(source, target, expectedSize, hook).blob

    public fun stableCopyWithDigest(source: Path, target: Path, expectedSize: Long, hook: (Path) -> Unit = {}): CopiedBlob {
        if (expectedSize < 0 || expectedSize > BackupPackageLimits.MAX_ENTRY_BYTES) {
            throw BackupValidationException("文件超过128MiB单项上限", reason = BackupFailureReason.CAPACITY_EXCEEDED)
        }
        BackupPathGuards.rejectSymlinkAncestors(source)
        val before = Files.readAttributes(source, java.nio.file.attribute.BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (!before.isRegularFile || before.isSymbolicLink || before.size() != expectedSize) {
            throw BackupValidationException("源文件属性与登记不一致", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
        }
        try {
            requireSpace(target.parent, expectedSize)
            val hasher = MessageDigest.getInstance("SHA-256")
            val size = Files.newInputStream(source, NOFOLLOW_LINKS).use { input ->
                Files.newOutputStream(target).use { copy(input, it, expectedSize, hasher) }
            }
            hook(source)
            BackupPathGuards.rejectSymlinkAncestors(source)
            val after = Files.readAttributes(source, java.nio.file.attribute.BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            val sha256 = hex(hasher.digest())
            if (size != expectedSize || before.fileKey() != after.fileKey() || before.size() != after.size() ||
                before.lastModifiedTime() != after.lastModifiedTime() || sha256 != digest(BackupBlob.File(source))
            ) {
                throw BackupValidationException("源文件在读取期间发生变化", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
            }
            BackupPathGuards.rejectSymlinkAncestors(source)
            val final = Files.readAttributes(source, java.nio.file.attribute.BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (after.fileKey() != final.fileKey() || after.size() != final.size() || after.lastModifiedTime() != final.lastModifiedTime()) {
                throw BackupValidationException("文件复核期间发生变化", reason = BackupFailureReason.WORKSPACE_FILE_MISMATCH)
            }
            return CopiedBlob(BackupBlob.File(target), sha256)
        } catch (error: Throwable) {
            Files.deleteIfExists(target)
            throw error
        }
    }

    public fun digest(blob: BackupBlob): String {
        val digest = MessageDigest.getInstance("SHA-256")
        blob.open().use { copy(it, DISCARD, BackupPackageLimits.MAX_TOTAL_BYTES, digest) }
        return hex(digest.digest())
    }

    public fun hex(bytes: ByteArray): String {
        val result = CharArray(bytes.size * 2)
        for (index in bytes.indices) {
            val value = bytes[index].toInt() and 0xff
            result[index * 2] = HEX_DIGITS[value ushr 4]
            result[index * 2 + 1] = HEX_DIGITS[value and 0x0f]
        }
        return String(result)
    }

    public fun requireSpace(path: Path, bytes: Long, available: () -> Long = { path.toFile().usableSpace }) {
        if (bytes < 0 || available() < bytes) {
            throw BackupValidationException(
                "可用存储空间不足",
                reason = BackupFailureReason.CAPACITY_EXCEEDED,
                detail = BackupFailureDetail.INSUFFICIENT_STORAGE,
            )
        }
    }

    public fun cleanCache(path: Path) {
        BackupPathGuards.rejectSymlinkAncestors(path)
        if (!Files.exists(path, NOFOLLOW_LINKS)) return
        val root = BackupPathGuards.requireTrustedDirectory(path)
        Files.newDirectoryStream(root).use { entries -> entries.forEach(::deleteTree) }
    }

    public fun limited(input: InputStream, length: Long): InputStream = object : InputStream() {
        private var remaining = length

        override fun read(): Int {
            if (remaining == 0L) return -1
            val value = input.read()
            if (value < 0) throw java.io.EOFException("限长内容读取被截断")
            remaining--
            return value
        }

        override fun read(bytes: ByteArray, offset: Int, count: Int): Int {
            if (offset < 0 || count < 0 || count > bytes.size - offset) throw IndexOutOfBoundsException()
            if (count == 0) return 0
            if (remaining == 0L) return -1
            val size = input.read(bytes, offset, minOf(count.toLong(), remaining).toInt())
            if (size < 0) throw java.io.EOFException("限长内容读取被截断")
            remaining -= size
            return size
        }

        override fun available(): Int = minOf(remaining, input.available().toLong()).toInt()

        override fun close() = input.close()
    }

    public fun deleteTree(path: Path) {
        if (!Files.exists(path, NOFOLLOW_LINKS)) return
        Files.walkFileTree(path, object : java.nio.file.SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: java.nio.file.attribute.BasicFileAttributes): java.nio.file.FileVisitResult {
                Files.delete(file)
                return java.nio.file.FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, error: java.io.IOException?): java.nio.file.FileVisitResult {
                if (error != null) throw error
                Files.delete(dir)
                return java.nio.file.FileVisitResult.CONTINUE
            }
        })
    }

    public val DISCARD: OutputStream = object : OutputStream() {
        override fun write(value: Int) = Unit
        override fun write(bytes: ByteArray, offset: Int, length: Int) = Unit
    }
}

private val utf8MalformedUnitSize = "\uD800".toByteArray(Charsets.UTF_8).size

/** 按本机 UTF-8 编码器规则计算字符串的编码字节数，不分配中间数组。 */
public fun utf8Size(text: String): Long {
    var size = 0L
    var index = 0
    while (index < text.length) {
        val char = text[index++]
        size += when {
            char.code < 0x80 -> 1
            char.code < 0x800 -> 2
            char.isHighSurrogate() && index < text.length && text[index].isLowSurrogate() -> {
                index++
                4
            }
            // 孤立代理项沿用本机 UTF-8 编码器的替换规则。
            char.isSurrogate() -> utf8MalformedUnitSize
            else -> 3
        }
    }
    return size
}
