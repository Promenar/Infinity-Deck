package com.promenar.infinity.data.sync.realtime.protocol

import com.promenar.infinity.data.sync.realtime.DeltaBatch
import com.promenar.infinity.data.sync.realtime.DeltaEntry
import com.promenar.infinity.data.sync.realtime.DurableAck
import com.promenar.infinity.data.sync.realtime.LinkPurpose
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncLink
import com.promenar.infinity.data.sync.realtime.store.checkSyncWire
import com.promenar.infinity.data.sync.realtime.store.readDomain
import com.promenar.infinity.data.sync.realtime.store.readLane
import com.promenar.infinity.data.sync.realtime.store.readMutationBody
import com.promenar.infinity.data.sync.realtime.store.readSyncText
import com.promenar.infinity.data.sync.realtime.store.readSyncVersion
import com.promenar.infinity.data.sync.realtime.store.writeMutationBody
import com.promenar.infinity.data.sync.realtime.store.writeSyncText
import com.promenar.infinity.data.sync.realtime.store.writeSyncVersion
import com.promenar.infinity.data.sync.realtime.transport.DEAD_LINK_TIMEOUT_MS
import com.promenar.infinity.data.sync.realtime.transport.IDLE_PING_INTERVAL_MS
import com.promenar.infinity.data.sync.realtime.transport.closeQuietly
import com.promenar.infinity.data.sync.realtime.transport.socketIo
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val SYNC_CHUNK_BYTES = 64 * 1024
private const val MAX_DELTA_BYTES = 64 * 1024 * 1024 + SYNC_CHUNK_BYTES
const val MAX_DELTA_ENTRIES = 4096
private const val MAX_DELTA_MUTATIONS = 4096
private const val HELLO_NONCE_BYTES = 32

data class WireCursor(
    val localEpoch: String,
    val lastLocalSeq: Long,
    val prunedThrough: Long,
    val remoteEpoch: String?,
    val appliedSeq: Long,
) {
    fun needsBaseline(epoch: String?, seq: Long): Boolean =
        epoch != localEpoch || seq !in prunedThrough..lastLocalSeq
}

data class WirePolicy(val enabled: Boolean, val epoch: Long)

/** 控制帧与流帧由同一写锁排序，策略代次使切换前的在途凭据帧失效。 */
data class WireLane(val lane: SyncLane, val senderPolicy: Long = 0, val receiverPolicy: Long = 0)

sealed interface WireFrame {
    data class Hello(
        val displayName: String,
        val platform: String,
        val nonce: ByteArray,
        val data: WireCursor,
        val secret: WireCursor,
        val policy: WirePolicy,
    ) : WireFrame {
        operator fun get(lane: SyncLane) = if (lane == SyncLane.DATA) data else secret
    }

    sealed interface LaneFrame : WireFrame { val route: WireLane }
    data class Delta(override val route: WireLane, val batch: DeltaBatch) : LaneFrame
    data class Ack(override val route: WireLane, val ack: DurableAck) : LaneFrame
    data class BaselineRequest(override val route: WireLane) : LaneFrame
    data class BaselineBegin(override val route: WireLane, val epoch: String, val seq: Long) : LaneFrame
    data class BaselineChunk(override val route: WireLane, val bytes: ByteArray) : LaneFrame
    data class BaselineEnd(override val route: WireLane, val sha256: ByteArray) : LaneFrame
    data class CasGet(val hash: String, val size: Long) : WireFrame
    data class CasDataBegin(val hash: String, val size: Long) : WireFrame
    data class CasDataChunk(val bytes: ByteArray) : WireFrame
    data class CasDataEnd(val sha256: ByteArray) : WireFrame
    data class CasNotFound(val hash: String) : WireFrame
    data class PolicyUpdate(val policy: WirePolicy) : WireFrame
    data object Ping : WireFrame
    data object Pong : WireFrame
    data object Revoke : WireFrame
}

fun DeltaBatch.wipeSecrets() {
    if (lane == SyncLane.SECRET) entries.forEach { entry -> entry.mutations.forEach { it.payload?.fill(0) } }
}

private enum class FrameType(val code: Int, val maxSize: Int) {
    HELLO(1, 4096),
    DELTA(2, MAX_DELTA_BYTES),
    ACK(3, 256),
    BASELINE_REQUEST(4, 20),
    BASELINE_BEGIN(5, 256),
    BASELINE_CHUNK(6, SYNC_CHUNK_BYTES + 20),
    BASELINE_END(7, 52),
    CAS_GET(8, 76),
    CAS_DATA_BEGIN(9, 76),
    CAS_DATA_CHUNK(10, SYNC_CHUNK_BYTES),
    CAS_DATA_END(11, 32),
    CAS_NOT_FOUND(12, 68),
    PING(13, 0),
    PONG(14, 0),
    REVOKE(15, 0),
    POLICY_UPDATE(16, 9),
}

/** 只接收经过双向身份校验的复制链路。一个协程读取，多个发送方共享写锁。 */
class RealtimeWireProtocol(private val link: SyncLink) {
    init {
        require(link.purpose == LinkPurpose.REPLICATION && link.tlsProtocol == "TLSv1.3") {
            "复制帧需要已认证的 TLS 1.3 复制链路"
        }
    }

    private val input = DataInputStream(link.inputStream)
    private val sendBuffer = WipingOutput(link.outputStream)
    private val output = DataOutputStream(sendBuffer)
    private val writeLock = Mutex()
    @Volatile private var lastRead = System.nanoTime()
    @Volatile private var lastWrite = lastRead

    suspend fun write(frame: WireFrame, permitted: () -> Boolean = { true }): Boolean = writeLock.withLock {
        if (!permitted()) return@withLock false
        val type = frame.type()
        val size = SizeCounter(type.maxSize).also { DataOutputStream(it).encode(frame) }.size
        socketIo({ link.closeQuietly() }) {
            if (!permitted()) return@socketIo false
            try {
                output.writeByte(type.code)
                output.writeInt(size)
                output.encode(frame)
                output.flush()
                lastWrite = System.nanoTime()
                true
            } finally {
                sendBuffer.clear()
            }
        }
    }

    suspend fun read(): WireFrame {
        // 在切换协程上下文时也保有擦除所有权，覆盖 IO 返回后被取消的情形。
        var pending: WireFrame? = null
        try {
            return socketIo({ link.closeQuietly() }) {
                val code = input.readUnsignedByte()
                val type = FrameType.entries.firstOrNull { it.code == code } ?: throw IOException("复制帧类型无效")
                val size = input.readInt()
                checkSyncWire(size in 0..type.maxSize, "复制帧长度超限")
                val body = FrameInput(input, size)
                DataInputStream(body).decode(type, body).also {
                    pending = it
                    checkSyncWire(body.remaining == 0, "复制帧包含多余字节")
                    lastRead = System.nanoTime()
                }
            }
        } catch (failure: Throwable) {
            pending?.wipe()
            throw failure
        }
    }

    suspend fun heartbeat() {
        while (true) {
            delay(1_000)
            if (elapsedMs(lastWrite) >= IDLE_PING_INTERVAL_MS) write(WireFrame.Ping)
        }
    }

    suspend fun watchdog() {
        while (true) {
            delay(1_000)
            if (elapsedMs(lastRead) >= DEAD_LINK_TIMEOUT_MS) {
                link.closeQuietly()
                throw IOException("复制链路心跳超时")
            }
        }
    }

    private fun elapsedMs(since: Long) = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - since)
}

fun WireFrame.wipe() {
    when (this) {
        is WireFrame.Delta -> batch.wipeSecrets()
        is WireFrame.BaselineChunk -> bytes.fill(0)
        is WireFrame.CasDataChunk -> bytes.fill(0)
        else -> Unit
    }
}

private fun WireFrame.type() = when (this) {
    is WireFrame.Hello -> FrameType.HELLO
    is WireFrame.Delta -> FrameType.DELTA
    is WireFrame.Ack -> FrameType.ACK
    is WireFrame.BaselineRequest -> FrameType.BASELINE_REQUEST
    is WireFrame.BaselineBegin -> FrameType.BASELINE_BEGIN
    is WireFrame.BaselineChunk -> FrameType.BASELINE_CHUNK
    is WireFrame.BaselineEnd -> FrameType.BASELINE_END
    is WireFrame.CasGet -> FrameType.CAS_GET
    is WireFrame.CasDataBegin -> FrameType.CAS_DATA_BEGIN
    is WireFrame.CasDataChunk -> FrameType.CAS_DATA_CHUNK
    is WireFrame.CasDataEnd -> FrameType.CAS_DATA_END
    is WireFrame.CasNotFound -> FrameType.CAS_NOT_FOUND
    is WireFrame.PolicyUpdate -> FrameType.POLICY_UPDATE
    WireFrame.Ping -> FrameType.PING
    WireFrame.Pong -> FrameType.PONG
    WireFrame.Revoke -> FrameType.REVOKE
}

private fun DataOutputStream.encode(frame: WireFrame) {
    if (frame is WireFrame.LaneFrame) with(frame.route) {
        writeInt(lane.code)
        writeLong(senderPolicy)
        writeLong(receiverPolicy)
    }
    when (frame) {
        is WireFrame.Hello -> {
            writeByte(1)
            writeSyncText(frame.displayName)
            writeSyncText(frame.platform)
            write(frame.nonce)
            cursor(frame.data)
            cursor(frame.secret)
            policy(frame.policy)
        }
        is WireFrame.Delta -> {
            writeSyncText(frame.batch.replicaEpoch)
            writeInt(frame.batch.entries.size)
            for (entry in frame.batch.entries) {
                writeLong(entry.seq)
                writeInt(entry.mutations.size)
                for (mutation in entry.mutations) {
                    writeInt(mutation.domain.code)
                    writeSyncText(mutation.entityId)
                    writeSyncText(mutation.recordKey)
                    writeSyncVersion(mutation.version)
                    writeMutationBody(mutation)
                }
            }
        }
        is WireFrame.Ack -> position(frame.ack.replicaEpoch, frame.ack.appliedSeq)
        is WireFrame.BaselineBegin -> position(frame.epoch, frame.seq)
        is WireFrame.BaselineChunk -> write(frame.bytes)
        is WireFrame.BaselineEnd -> write(frame.sha256)
        is WireFrame.CasGet -> position(frame.hash, frame.size)
        is WireFrame.CasDataBegin -> position(frame.hash, frame.size)
        is WireFrame.CasDataChunk -> write(frame.bytes)
        is WireFrame.CasDataEnd -> write(frame.sha256)
        is WireFrame.CasNotFound -> writeSyncText(frame.hash)
        is WireFrame.PolicyUpdate -> policy(frame.policy)
        is WireFrame.BaselineRequest, WireFrame.Ping, WireFrame.Pong, WireFrame.Revoke -> Unit
    }
}

private fun DataInputStream.decode(type: FrameType, body: FrameInput): WireFrame = when (type) {
    FrameType.HELLO -> {
        checkSyncWire(readUnsignedByte() == 1, "复制协议版本不受支持")
        val name = readSyncText()
        val platform = readSyncText()
        checkSyncWire(name.isNotBlank() && platform.isNotBlank(), "设备描述无效")
        WireFrame.Hello(name, platform, fixedBytes(HELLO_NONCE_BYTES), cursor(), cursor(), policy())
    }
    FrameType.DELTA -> route().let { WireFrame.Delta(it, delta(it.lane)) }
    FrameType.ACK -> route().let { WireFrame.Ack(it, DurableAck(epoch(), it.lane, sequence())) }
    FrameType.BASELINE_REQUEST -> WireFrame.BaselineRequest(route())
    FrameType.BASELINE_BEGIN -> WireFrame.BaselineBegin(route(), epoch(), sequence())
    FrameType.BASELINE_CHUNK -> WireFrame.BaselineChunk(route(), chunk(body.remaining))
    FrameType.BASELINE_END -> WireFrame.BaselineEnd(route(), fixedBytes(32))
    FrameType.CAS_GET -> WireFrame.CasGet(hash(), sequence())
    FrameType.CAS_DATA_BEGIN -> WireFrame.CasDataBegin(hash(), sequence())
    FrameType.CAS_DATA_CHUNK -> WireFrame.CasDataChunk(chunk(body.remaining))
    FrameType.CAS_DATA_END -> WireFrame.CasDataEnd(fixedBytes(32))
    FrameType.CAS_NOT_FOUND -> WireFrame.CasNotFound(hash())
    FrameType.POLICY_UPDATE -> WireFrame.PolicyUpdate(policy())
    FrameType.PING -> WireFrame.Ping
    FrameType.PONG -> WireFrame.Pong
    FrameType.REVOKE -> WireFrame.Revoke
}

private fun DataInputStream.delta(lane: SyncLane): DeltaBatch {
    val epoch = epoch()
    val entries = mutableListOf<DeltaEntry>()
    var previous = 0L
    try {
        val count = readInt()
        checkSyncWire(count in 1..MAX_DELTA_ENTRIES, "增量条目数无效")
        repeat(count) {
            val seq = sequence()
            checkSyncWire(seq > 0 && (previous == 0L || seq - 1 == previous), "增量序号不连续")
            previous = seq
            val mutations = mutableListOf<Mutation>()
            val size = readInt()
            checkSyncWire(size in 1..MAX_DELTA_MUTATIONS, "增量变更数无效")
            entries.add(DeltaEntry(seq, mutations))
            repeat(size) {
                val header = Mutation(lane, readDomain(readInt()), readSyncText(), readSyncText(), readSyncVersion(), null)
                mutations.add(readMutationBody(header))
            }
        }
        return DeltaBatch(epoch, lane, entries)
    } catch (failure: Throwable) {
        DeltaBatch(epoch, lane, entries).wipeSecrets()
        throw failure
    }
}

private fun DataOutputStream.position(epoch: String, seq: Long) {
    writeSyncText(epoch)
    writeLong(seq)
}

private fun DataOutputStream.cursor(cursor: WireCursor) {
    position(cursor.localEpoch, cursor.lastLocalSeq)
    writeLong(cursor.prunedThrough)
    position(cursor.remoteEpoch.orEmpty(), cursor.appliedSeq)
}

private fun DataInputStream.cursor(): WireCursor {
    val localEpoch = epoch()
    val last = sequence()
    val pruned = sequence()
    val remote = readSyncText().ifEmpty { null }
    val applied = sequence()
    checkSyncWire(pruned <= last && (remote != null || applied == 0L) && (remote?.length ?: 0) <= 128, "复制游标无效")
    return WireCursor(localEpoch, last, pruned, remote, applied)
}

private fun DataOutputStream.policy(policy: WirePolicy) {
    writeByte(if (policy.enabled) 1 else 0)
    writeLong(policy.epoch)
}

private fun DataInputStream.policy(): WirePolicy {
    val flag = readUnsignedByte()
    val epoch = sequence()
    checkSyncWire(flag in 0..1 && epoch > 0, "凭据同步策略无效")
    return WirePolicy(flag == 1, epoch)
}

private fun DataInputStream.route(): WireLane {
    val lane = readLane(readInt())
    val sender = sequence()
    val receiver = sequence()
    checkSyncWire(
        if (lane == SyncLane.DATA) sender == 0L && receiver == 0L else sender > 0 && receiver > 0,
        "同步流的策略代次无效",
    )
    return WireLane(lane, sender, receiver)
}

private fun DataInputStream.epoch() = readSyncText().also {
    checkSyncWire(it.length in 1..128, "副本纪元无效")
}

private fun DataInputStream.sequence() = readLong().also { checkSyncWire(it >= 0, "序号或长度无效") }

private fun DataInputStream.hash() = readSyncText().also {
    checkSyncWire(it.length == 64 && it.all { char -> char in '0'..'9' || char in 'a'..'f' }, "小对象摘要无效")
}

private fun DataInputStream.chunk(size: Int): ByteArray {
    checkSyncWire(size in 1..SYNC_CHUNK_BYTES, "复制分片长度无效")
    return fixedBytes(size)
}

private fun DataInputStream.fixedBytes(size: Int) = ByteArray(size).also {
    try {
        readFully(it)
    } catch (failure: Throwable) {
        it.fill(0)
        throw failure
    }
}

private class SizeCounter(private val limit: Int) : OutputStream() {
    var size = 0
        private set

    override fun write(value: Int) = add(1)
    override fun write(bytes: ByteArray, offset: Int, length: Int) = add(length)

    private fun add(length: Int) {
        checkSyncWire(length <= limit - size, "复制帧长度超限")
        size += length
    }
}

/** 合并短字段的写入，刷出时擦除暂存的 TLS 明文。 */
private class WipingOutput(private val destination: OutputStream) : OutputStream() {
    private val buffer = ByteArray(SYNC_CHUNK_BYTES)
    private var size = 0

    override fun write(value: Int) {
        if (size == buffer.size) flushBuffer()
        buffer[size++] = value.toByte()
    }

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        if (length > buffer.size - size) flushBuffer()
        if (length >= buffer.size) {
            destination.write(bytes, offset, length)
        } else {
            bytes.copyInto(buffer, size, offset, offset + length)
            size += length
        }
    }

    override fun flush() {
        flushBuffer()
        destination.flush()
    }

    fun clear() {
        buffer.fill(0, toIndex = size)
        size = 0
    }

    private fun flushBuffer() {
        if (size == 0) return
        try {
            destination.write(buffer, 0, size)
        } finally {
            clear()
        }
    }
}

private class FrameInput(private val source: InputStream, size: Int) : InputStream() {
    var remaining = size
        private set

    override fun read(): Int {
        if (remaining == 0) return -1
        return source.read().also { if (it >= 0) remaining-- }
    }

    override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0) return -1
        return source.read(bytes, offset, minOf(length, remaining)).also { if (it > 0) remaining -= it }
    }
}
