package com.promenar.infinity.data.sync.realtime.store

import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.VerifiedBaseline
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.MessageDigest

internal object BaselineCodec {
    private const val MAGIC = 0x49464442
    private const val VERSION = 1
    private const val END_MARKER = 0x454E4421
    internal const val MAX_ENTRIES = 1_000_000

    enum class Section { RECORDS, TOMBSTONES, PENDING, CAS_REFS }

    data class Header(val lane: SyncLane, val replicaEpoch: String, val baseSeq: Long)

    suspend fun write(
        output: OutputStream,
        header: Header,
        sizes: Map<Section, Int>,
        writeSection: suspend (Section, DataOutputStream) -> Unit,
    ): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val wire = DataOutputStream(DigestOutputStream(output, digest))
        checkSyncWire(header.replicaEpoch.isNotEmpty() && header.baseSeq >= 0, "基准头部无效")
        val sections = sections(header.lane)
        checkSyncWire(sections.sumOf { sizes.getValue(it).toLong() } in 0..MAX_ENTRIES.toLong(), "基准条目总数超限")
        wire.writeInt(MAGIC)
        wire.writeByte(VERSION)
        wire.writeInt(header.lane.code)
        wire.writeSyncText(header.replicaEpoch)
        wire.writeLong(header.baseSeq)
        for (section in sections) {
            val count = sizes.getValue(section)
            checkSyncWire(count in 0..MAX_ENTRIES, "基准分段条目数超限")
            wire.writeInt(count)
            writeSection(section, wire)
        }
        wire.writeInt(END_MARKER)
        wire.flush()
        return digest.digest()
    }

    /** 回调在调用方的事务中执行，解析或摘要失败时整体回滚。 */
    suspend fun read(
        baseline: VerifiedBaseline,
        onMutation: suspend (Mutation) -> Unit,
        onCasRef: suspend (SyncCasRefEntity) -> Unit,
    ) {
        checkSyncWire(baseline.sha256.size == 32, "基准 SHA-256 长度无效")
        val digest = MessageDigest.getInstance("SHA-256")
        val wire = DataInputStream(DigestInputStream(baseline.inputStream, digest))
        checkSyncWire(wire.readInt() == MAGIC && wire.readUnsignedByte() == VERSION, "基准格式无效")
        val lane = readLane(wire.readInt())
        val epoch = wire.readSyncText()
        val seq = wire.readLong()
        checkSyncWire(epoch.isNotEmpty() && seq >= 0 && lane == baseline.lane &&
            epoch == baseline.replicaEpoch && seq == baseline.baseSeq, "基准头部与传输元数据不匹配")
        var remaining = MAX_ENTRIES
        for (section in sections(lane)) {
            val size = wire.readInt()
            checkSyncWire(size in 0..remaining, "基准条目数超限")
            remaining -= size
            repeat(size) {
                currentCoroutineContext().ensureActive()
                if (section == Section.CAS_REFS) {
                    onCasRef(readCasRef(wire))
                } else {
                    val mutation = readMutation(wire, lane, section)
                    try {
                        onMutation(mutation)
                    } finally {
                        if (lane == SyncLane.SECRET) mutation.payload?.fill(0)
                    }
                }
            }
        }
        checkSyncWire(wire.readInt() == END_MARKER && wire.read() == -1, "基准结束标记或流长度无效")
        checkSyncWire(MessageDigest.isEqual(digest.digest(), baseline.sha256), "基准 SHA-256 校验失败")
    }

    private fun sections(lane: SyncLane) = if (lane == SyncLane.DATA) Section.entries else Section.entries.dropLast(1)

    fun writeMutation(wire: DataOutputStream, section: Section, mutation: Mutation) {
        wire.writeInt(mutation.domain.code)
        wire.writeSyncText(mutation.entityId)
        wire.writeSyncText(mutation.recordKey)
        val version = mutation.version
        if (section == Section.PENDING) {
            wire.writeSyncText(version.writerId.value)
            wire.writeLong(version.writerSeq)
            wire.writeLong(version.lamport)
            wire.writeSyncText(checkNotNull(mutation.dependencyKey) { "待依赖变更缺少依赖键" })
            wire.writeMutationBody(mutation, includeDependency = false)
        } else {
            wire.writeLong(version.lamport)
            wire.writeSyncText(version.writerId.value)
            wire.writeLong(version.writerSeq)
            when (section) {
                Section.RECORDS -> wire.writeSyncPayload(checkNotNull(mutation.payload) { "同步记录缺少载荷" })
                Section.TOMBSTONES -> wire.writeLong(checkNotNull(mutation.deletedAtMs) { "墓碑缺少删除时间" })
                else -> error("基准变更分段无效")
            }
        }
    }

    private fun readMutation(wire: DataInputStream, lane: SyncLane, section: Section): Mutation {
        val domain = readDomain(wire.readInt())
        val entity = wire.readSyncText()
        val key = wire.readSyncText()
        if (section == Section.PENDING) {
            val writer = wire.readWriter()
            val writerSeq = wire.readLong()
            val version = LamportVersion(wire.readLong(), writer, writerSeq)
            val dependency = wire.readSyncText()
            return wire.readMutationBody(Mutation(lane, domain, entity, key, version, null, dependencyKey = dependency), false)
        }
        val version = wire.readSyncVersion()
        return when (section) {
            Section.RECORDS -> Mutation(lane, domain, entity, key, version, wire.readSyncPayload())
            Section.TOMBSTONES -> Mutation(lane, domain, entity, key, version, null, deletedAtMs = wire.readLong())
            else -> throw IOException("基准变更分段无效")
        }
    }

    fun writeCasRef(wire: DataOutputStream, ref: SyncCasRefEntity) {
        validateCasRef(ref)
        wire.writeInt(ref.domain)
        wire.writeSyncText(ref.ownerId)
        wire.writeSyncText(ref.relativePath)
        wire.writeSyncText(ref.sha256)
        wire.writeLong(ref.byteSize)
    }

    private fun readCasRef(wire: DataInputStream) = SyncCasRefEntity(
        wire.readInt(), wire.readSyncText(), wire.readSyncText(), wire.readSyncText(), wire.readLong(),
    ).also(::validateCasRef)

    private fun validateCasRef(ref: SyncCasRefEntity) {
        readDomain(ref.domain)
        checkSyncWire(ref.byteSize >= 0 && ref.ownerId.isNotEmpty() &&
            ref.sha256.length == 64 && ref.sha256.all { it in '0'..'9' || it in 'a'..'f' } &&
            ref.relativePath.split('/').none { it.isEmpty() || it == "." || it == ".." } &&
            ref.relativePath.none { it == '\\' || it == ':' || it.code < 32 }, "基准文件引用无效")
    }
}

internal const val MAX_SYNC_PAYLOAD_BYTES = 16 * 1024 * 1024
private const val MAX_SYNC_TEXT_BYTES = 64 * 1024

internal fun checkSyncWire(condition: Boolean, message: String) {
    if (!condition) throw IOException(message)
}

internal fun readLane(code: Int): SyncLane =
    SyncLane.entries.firstOrNull { it.code == code } ?: throw IOException("同步流类型无效")

internal fun readDomain(code: Int): SyncDomain =
    SyncDomain.entries.firstOrNull { it.code == code } ?: throw IOException("同步领域类型无效")

internal fun DataOutputStream.writeSyncText(value: String) {
    checkSyncWire(value.length <= MAX_SYNC_TEXT_BYTES, "同步文本字段长度无效")
    val encoded = Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(value))
    checkSyncWire(encoded.remaining() <= MAX_SYNC_TEXT_BYTES, "同步文本字段长度无效")
    val bytes = ByteArray(encoded.remaining())
    encoded.get(bytes)
    writeSyncBytes(bytes, MAX_SYNC_TEXT_BYTES)
}

internal fun DataInputStream.readSyncText(): String =
    Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(readSyncBytes(MAX_SYNC_TEXT_BYTES))).toString()

internal fun DataOutputStream.writeSyncVersion(version: LamportVersion) {
    writeLong(version.lamport)
    writeSyncText(version.writerId.value)
    writeLong(version.writerSeq)
}

internal fun DataInputStream.readSyncVersion(): LamportVersion = LamportVersion(readLong(), readWriter(), readLong())

private fun DataInputStream.readWriter(): DeviceId = try {
    DeviceId(readSyncText())
} catch (failure: IllegalArgumentException) {
    throw IOException("同步记录作者标识无效", failure)
}

internal fun DataInputStream.readSyncBytes(limit: Int): ByteArray {
    val size = readInt()
    checkSyncWire(size in 0..limit, "同步载荷长度无效")
    return ByteArray(size).also { bytes ->
        try {
            readFully(bytes)
        } catch (failure: Throwable) {
            bytes.fill(0)
            throw failure
        }
    }
}

internal fun DataOutputStream.writeSyncBytes(bytes: ByteArray, limit: Int) {
    checkSyncWire(bytes.size <= limit, "同步载荷超限")
    writeInt(bytes.size)
    write(bytes)
}

private fun DataInputStream.readSyncPayload() = readSyncBytes(MAX_SYNC_PAYLOAD_BYTES)
private fun DataOutputStream.writeSyncPayload(bytes: ByteArray) = writeSyncBytes(bytes, MAX_SYNC_PAYLOAD_BYTES)

internal fun DataOutputStream.writeMutationBody(mutation: Mutation, includeDependency: Boolean = true) {
    if (includeDependency) {
        writeByte(if (mutation.dependencyKey == null) 0 else 1)
        mutation.dependencyKey?.let { writeSyncText(it) }
    }
    val deletedAt = mutation.deletedAtMs
    if (deletedAt == null) {
        writeByte(0)
        writeSyncPayload(checkNotNull(mutation.payload) { "同步变更缺少载荷" })
    } else {
        writeByte(1)
        writeLong(deletedAt)
    }
}

internal fun DataInputStream.readMutationBody(header: Mutation, includeDependency: Boolean = true): Mutation {
    val dependency = if (!includeDependency) header.dependencyKey else when (readUnsignedByte()) {
        0 -> null
        1 -> readSyncText()
        else -> throw IOException("变更依赖标记无效")
    }
    return when (readUnsignedByte()) {
        0 -> header.copy(payload = readSyncPayload(), dependencyKey = dependency)
        1 -> header.copy(deletedAtMs = readLong(), dependencyKey = dependency)
        else -> throw IOException("同步变更载荷类型无效")
    }
}
