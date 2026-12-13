package com.promenar.infinity.data.sync.protocol

import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupLayerStats
import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FilterInputStream
import java.io.EOFException
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

@Serializable
data class SyncScope(
    val layers: Set<BackupLayer>,
    val statistics: Map<BackupLayer, BackupLayerStats>,
    val includesBuiltInProxy: Boolean,
)

@Serializable
internal data class SyncOffer(
    val protocolVersion: Int,
    val packageFormatVersion: Int,
    val mode: String,
    val requiredCapabilities: Set<String>,
    val scope: SyncScope,
    val manifestDigest: String,
    val packageDigest: String,
    val totalBytes: Long,
    val senderName: String,
) {
    fun validate() {
        if (protocolVersion != 1 || packageFormatVersion != 3) throw SyncException(SyncError.UNSUPPORTED_PROTOCOL)
        if (mode != SNAPSHOT_REPLACE) throw SyncException(SyncError.UNSUPPORTED_MODE)
        if (!CAPABILITIES.containsAll(requiredCapabilities)) throw SyncException(SyncError.UNSUPPORTED_CAPABILITY)
        SyncDefaults.requiredSpace(totalBytes)
        if (BackupLayer.CORE !in scope.layers || scope.statistics.keys != scope.layers ||
            scope.statistics.values.any { it.entryCount < 0 || it.sizeBytes !in 0..SyncDefaults.MAX_PACKAGE_BYTES } ||
            scope.includesBuiltInProxy && BackupLayer.SECRETS !in scope.layers ||
            !DIGEST.matches(manifestDigest) || !DIGEST.matches(packageDigest) || senderName != cleanSyncDeviceName(senderName)
        ) throw SyncException(SyncError.INVALID_FRAME)
    }

    companion object {
        const val SNAPSHOT_REPLACE = "snapshot_replace"
        val CAPABILITIES = setOf("chunk_resume_v1", "built_in_proxy_v1")
        private val DIGEST = Regex("[0-9a-f]{64}")
    }
}

internal fun cleanSyncDeviceName(name: String): String =
    name.filterNot { it.isISOControl() || CharCategory.FORMAT == it.category }.trim().take(80).trim()
        .ifBlank { "Infinity Deck 设备" }

@Serializable internal data class PairRequest(val sessionId: String)
@Serializable internal data class ResumeRequest(val sessionId: String, val manifestDigest: String, val confirmedBytes: Long)
@Serializable internal data class ResumeAck(val confirmedBytes: Long)
@Serializable internal data class ChunkAck(val chunkIndex: Int, val confirmedBytes: Long)
@Serializable internal data class RestoreStaged(val manifestDigest: String)
@Serializable private data class ErrorFrame(val code: SyncError)

internal enum class SyncFrame(val id: Int, val maxPayload: Int = 16 * 1024) {
    PAIR(1), PAIR_PROOF(2, 48), PAIR_NONCE(3, 32), OFFER(4), CONFIRM(5, 0), RESUME_TOKEN(6, 32),
    PASSWORD(7, 32), CHUNK(8, SyncDefaults.CHUNK_BYTES + 48), CHUNK_ACK(9), RESUME(10),
    RESUME_PROOF(11, 32), RESUME_ACK(12), RESTORE_STAGED(13), ERROR(14, 256), COMPLETE(15, 0), VERIFYING(16, 0),
}

internal class SyncChunk(val index: Int, val offset: Long, val length: Int, val bytes: ByteArray, val dataOffset: Int) : AutoCloseable {
    override fun close() = bytes.fill(0)
}

internal class SyncWireProtocol(
    private val socket: Socket,
    private val nowMillis: () -> Long,
) {
    private val rawInput = socket.getInputStream()
    private val output = DataOutputStream(socket.getOutputStream())
    private var deadline = Long.MAX_VALUE
    private var readType: SyncFrame? = null
    private val input = DataInputStream(object : FilterInputStream(rawInput) {
        override fun read(): Int {
            setReadTimeout()
            return rawInput.read()
        }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            setReadTimeout()
            return rawInput.read(bytes, offset, length)
        }
    })

    fun readUntil(deadlineMillis: Long) { deadline = deadlineMillis }

    fun watchSilence(watching: () -> Boolean) {
        socket.soTimeout = 250
        while (watching()) {
            try {
                if (rawInput.read() < 0) throw EOFException("同步对端已断开")
                throw SyncException(SyncError.INVALID_FRAME)
            } catch (_: SocketTimeoutException) {
                // 对端继续等待本机完成确认或恢复校验。
            }
        }
    }

    private fun setReadTimeout() {
        val remaining = deadline - nowMillis()
        if (remaining <= 0) throw SocketTimeoutException("同步读取超时")
        val timeout = remaining.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if (socket.soTimeout != timeout) socket.soTimeout = timeout
    }

    fun next(): SyncFrame {
        if (readType != null) invalid()
        val length = input.readInt()
        if (length !in 1..SyncFrame.CHUNK.maxPayload + 1) invalid()
        val tag = input.readUnsignedByte()
        val type = SyncFrame.entries.firstOrNull { it.id == tag } ?: invalid()
        if (length - 1 > type.maxPayload) invalid()
        nextLength = length - 1
        readType = type
        if (type == SyncFrame.ERROR) {
            val code = read<ErrorFrame>(type).code
            throw SyncException(code)
        }
        return type
    }

    private var nextLength = 0

    fun receive(expected: SyncFrame, exactLength: Int? = null): ByteArray {
        if ((readType ?: next()) != expected || exactLength != null && exactLength != nextLength) invalid()
        val payload = ByteArray(nextLength)
        try {
            input.readFully(payload)
            readType = null
            return payload
        } catch (error: Throwable) {
            payload.fill(0)
            throw error
        }
    }

    inline fun <reified T> read(type: SyncFrame): T {
        val bytes = receive(type)
        try {
            return JSON.decodeFromString<T>(bytes.decodeToString(throwOnInvalidSequence = true))
        } catch (_: Exception) { throw SyncException(SyncError.INVALID_FRAME) }
        finally { bytes.fill(0) }
    }

    inline fun <reified T> write(type: SyncFrame, value: T) {
        val bytes = JSON.encodeToString(value).encodeToByteArray()
        try { send(type, bytes) } finally { bytes.fill(0) }
    }

    fun send(type: SyncFrame, payload: ByteArray = EMPTY) = boundedWrite {
        writeHeader(type, payload.size)
        output.write(payload)
        output.flush()
    }

    fun fail(error: SyncError) { runCatching { write(SyncFrame.ERROR, ErrorFrame(error)) } }

    fun sendChunk(index: Int, offset: Long, bytes: ByteArray, length: Int) = boundedWrite {
        if (length !in 1..SyncDefaults.CHUNK_BYTES || length > bytes.size) invalid()
        val sha = MessageDigest.getInstance("SHA-256").apply { update(bytes, 0, length) }.digest()
        writeHeader(SyncFrame.CHUNK, CHUNK_HEADER + length)
        output.writeInt(index)
        output.writeLong(offset)
        output.writeInt(length)
        output.write(sha)
        output.write(bytes, 0, length)
        output.flush()
    }

    fun receiveChunk(): SyncChunk {
        val bytes = receive(SyncFrame.CHUNK)
        try {
            if (bytes.size <= CHUNK_HEADER) invalid()
            val header = ByteBuffer.wrap(bytes)
            val index = header.int
            val offset = header.long
            val length = header.int
            val hash = ByteArray(32).also(header::get)
            if (length != bytes.size - CHUNK_HEADER) invalid()
            val computed = MessageDigest.getInstance("SHA-256").apply { update(bytes, CHUNK_HEADER, length) }.digest()
            if (!MessageDigest.isEqual(hash, computed)) throw SyncException(SyncError.INTEGRITY)
            return SyncChunk(index, offset, length, bytes, CHUNK_HEADER)
        } catch (error: Throwable) {
            bytes.fill(0)
            throw error
        }
    }

    private inline fun boundedWrite(block: () -> Unit) {
        val future = WRITE_TIMEOUTS.schedule({ runCatching { socket.close() } }, 25, TimeUnit.SECONDS)
        try { block() } finally { future.cancel(false) }
    }

    private fun writeHeader(type: SyncFrame, length: Int) {
        if (length !in 0..type.maxPayload) invalid()
        output.writeInt(length + 1)
        output.writeByte(type.id)
    }

    private fun invalid(): Nothing = throw SyncException(SyncError.INVALID_FRAME)

    companion object {
        const val CHUNK_HEADER = 48
        private val EMPTY = ByteArray(0)
        internal val JSON = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        private val WRITE_TIMEOUTS = ScheduledThreadPoolExecutor(2) { work ->
            Thread(work, "infinity-sync-socket").apply { isDaemon = true }
        }.apply { removeOnCancelPolicy = true }
    }
}
