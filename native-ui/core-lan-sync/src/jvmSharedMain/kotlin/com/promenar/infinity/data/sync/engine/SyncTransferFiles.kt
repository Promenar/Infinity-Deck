package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.data.backup.BackupBlob
import com.promenar.infinity.data.backup.BackupPathGuards
import com.promenar.infinity.data.backup.BackupStreams
import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import com.promenar.infinity.data.sync.protocol.SyncChunk
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ensureActive

class SyncTransferFiles(private val directory: Path, private val total: Long) {
    val file: Path = directory.resolve("receive.iwb")
    private val checkpoint = directory.resolve("confirmed")
    private val nextCheckpoint = directory.resolve("confirmed-next")

    fun confirmed(): Long {
        if (!Files.exists(checkpoint)) return 0
        if (Files.size(checkpoint) != Long.SIZE_BYTES.toLong()) throw SyncException(SyncError.INTEGRITY)
        val result = ByteBuffer.wrap(Files.readAllBytes(checkpoint)).long
        if (!isChunkBoundary(result, total) || Files.size(file) < result) throw SyncException(SyncError.INTEGRITY)
        return result
    }

    fun accept(chunk: SyncChunk, confirmed: Long): Long {
        val expectedOffset = chunk.index.toLong() * SyncDefaults.CHUNK_BYTES
        if (chunk.index < 0 || chunk.offset != expectedOffset || chunk.offset !in 0 until total ||
            chunk.offset > confirmed || chunk.length != chunkLength(chunk.offset, total)
        ) throw SyncException(SyncError.INVALID_FRAME)
        val content = ByteBuffer.wrap(chunk.bytes, chunk.dataOffset, chunk.length)
        if (chunk.offset < confirmed) {
            if (chunk.offset + chunk.length > confirmed) throw SyncException(SyncError.INTEGRITY)
            FileChannel.open(file, READ).use { channel ->
                channel.position(chunk.offset)
                val buffer = ByteBuffer.allocate(minOf(chunk.length, 64 * 1024))
                try {
                    while (content.hasRemaining()) {
                        buffer.clear().limit(minOf(content.remaining(), buffer.capacity()))
                        while (buffer.hasRemaining()) if (channel.read(buffer) < 0) throw SyncException(SyncError.INTEGRITY)
                        buffer.flip()
                        while (buffer.hasRemaining()) if (buffer.get() != content.get()) throw SyncException(SyncError.INTEGRITY)
                    }
                } finally { buffer.array().fill(0) }
            }
            return confirmed
        }

        FileChannel.open(file, CREATE, WRITE).use { channel ->
            channel.position(chunk.offset)
            while (content.hasRemaining()) channel.write(content)
            channel.force(true)
        }
        val next = chunk.offset + chunk.length
        FileChannel.open(nextCheckpoint, CREATE, TRUNCATE_EXISTING, WRITE).use { channel ->
            val bytes = ByteBuffer.allocate(Long.SIZE_BYTES).putLong(next)
            bytes.flip()
            while (bytes.hasRemaining()) channel.write(bytes)
            channel.force(true)
        }
        Files.move(nextCheckpoint, checkpoint, ATOMIC_MOVE, REPLACE_EXISTING)
        return next
    }

    companion object {
        fun createDirectory(root: Path): Path {
            BackupPathGuards.rejectSymlinkAncestors(root)
            Files.createDirectories(root)
            BackupPathGuards.requireTrustedDirectory(root)
            return Files.createTempDirectory(root, "session-")
        }

        fun cleanOrphans(root: Path) {
            BackupPathGuards.rejectSymlinkAncestors(root)
            if (!Files.exists(root)) return
            val trusted = BackupPathGuards.requireTrustedDirectory(root)
            Files.newDirectoryStream(trusted, "session-*").use { paths -> paths.forEach(BackupStreams::deleteTree) }
        }

        fun digest(file: Path, expected: Long, job: CoroutineContext): String {
            if (Files.size(file) != expected) throw SyncException(SyncError.INTEGRITY)
            val hash = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var remaining = expected
            try {
                BackupBlob.File(file).open().use { input ->
                    while (remaining > 0) {
                        job.ensureActive()
                        val read = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                        if (read < 0) throw SyncException(SyncError.INTEGRITY)
                        hash.update(buffer, 0, read)
                        remaining -= read
                    }
                    if (input.read() != -1) throw SyncException(SyncError.INTEGRITY)
                }
                return BackupStreams.hex(hash.digest())
            } finally { buffer.fill(0) }
        }
    }
}

fun chunkLength(offset: Long, total: Long): Int = minOf(SyncDefaults.CHUNK_BYTES.toLong(), total - offset).toInt()
fun isChunkBoundary(offset: Long, total: Long): Boolean =
    offset in 0..total && (offset == total || offset % SyncDefaults.CHUNK_BYTES == 0L)

inline fun <T> syncFileOperation(block: () -> T): T = try { block() }
catch (error: SyncException) { throw error }
catch (_: IOException) { throw SyncException(SyncError.STORAGE) }
