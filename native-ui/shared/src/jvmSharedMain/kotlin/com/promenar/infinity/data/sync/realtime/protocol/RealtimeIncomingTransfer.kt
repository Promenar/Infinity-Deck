package com.promenar.infinity.data.sync.realtime.protocol

import com.promenar.infinity.data.sync.realtime.store.checkSyncWire
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal const val MAX_INCOMING_BASELINE_BYTES = 8L * 1024 * 1024 * 1024

/** 临时文件在关闭时删除。凭据基准只以独立的一次性密钥加密写入磁盘。 */
internal class RealtimeIncomingTransfer(
    directory: Path,
    private val limit: Long,
    secret: Boolean = false,
) : AutoCloseable {
    private val key = if (secret) ByteArray(32).also(SecureRandom()::nextBytes) else null
    private val file = try {
        Files.createDirectories(directory)
        FileChannel.open(
            directory.resolve("incoming-${UUID.randomUUID()}"),
            StandardOpenOption.CREATE_NEW,
            StandardOpenOption.READ,
            StandardOpenOption.WRITE,
            StandardOpenOption.DELETE_ON_CLOSE,
        )
    } catch (failure: Throwable) {
        key?.fill(0)
        throw failure
    }
    private val output = DataOutputStream(Channels.newOutputStream(file))
    private val digest = MessageDigest.getInstance("SHA-256")
    private var size = 0L
    private var chunks = 0L
    private var finished = false

    fun append(bytes: ByteArray) {
        checkSyncWire(!finished && bytes.size in 1..SYNC_CHUNK_BYTES && bytes.size <= limit - size, "复制文件超限")
        if (key == null) {
            output.write(bytes)
        } else {
            val encrypted = cipher(Cipher.ENCRYPT_MODE, key, chunks).doFinal(bytes)
            try {
                output.writeInt(encrypted.size)
                output.write(encrypted)
            } finally {
                encrypted.fill(0)
            }
        }
        digest.update(bytes)
        size += bytes.size
        chunks++
    }

    fun verifiedInput(expectedDigest: ByteArray, expectedSize: Long? = null): InputStream {
        checkSyncWire(!finished && (expectedSize == null || expectedSize == size), "复制文件长度不匹配")
        checkSyncWire(MessageDigest.isEqual(expectedDigest, digest.digest()), "复制文件摘要不匹配")
        finished = true
        output.flush()
        file.position(0)
        val input = Channels.newInputStream(file)
        return if (key == null) input else SecretChunksInput(DataInputStream(input), key, chunks)
    }

    override fun close() {
        try {
            file.close()
        } finally {
            key?.fill(0)
        }
    }
}

private class SecretChunksInput(
    private val input: DataInputStream,
    private val key: ByteArray,
    private val count: Long,
) : InputStream() {
    private var chunk = 0L
    private var bytes = ByteArray(0)
    private var offset = 0

    private fun load(): Boolean {
        if (offset < bytes.size) return true
        bytes.fill(0)
        if (chunk == count) return false
        val size = input.readInt()
        checkSyncWire(size in 17..SYNC_CHUNK_BYTES + 16, "临时凭据分片长度无效")
        val encrypted = ByteArray(size)
        try {
            input.readFully(encrypted)
            bytes = cipher(Cipher.DECRYPT_MODE, key, chunk).doFinal(encrypted)
            offset = 0
            chunk++
        } finally {
            encrypted.fill(0)
        }
        return true
    }

    override fun read(): Int = if (load()) (bytes[offset++].toInt() and 0xff) else -1

    override fun read(destination: ByteArray, start: Int, length: Int): Int {
        if (length == 0) return 0
        if (!load()) return -1
        val copied = minOf(length, bytes.size - offset)
        bytes.copyInto(destination, start, offset, offset + copied)
        offset += copied
        return copied
    }

    override fun close() {
        bytes.fill(0)
        input.close()
    }
}

private fun cipher(mode: Int, key: ByteArray, chunk: Long): Cipher =
    Cipher.getInstance("AES/GCM/NoPadding").apply {
        val nonce = ByteBuffer.allocate(12).putInt(0).putLong(chunk).array()
        init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
    }
