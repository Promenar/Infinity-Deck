package com.promenar.infinity.data.sync.realtime.store

import com.promenar.infinity.data.local.db.DatabaseReadRows
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.BaselineSource
import com.promenar.infinity.data.sync.realtime.CommitReceipt
import com.promenar.infinity.data.sync.realtime.DeltaBatch
import com.promenar.infinity.data.sync.realtime.DeltaEntry
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DomainApplier
import com.promenar.infinity.data.sync.realtime.DurableAck
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.LocalMutationBatch
import com.promenar.infinity.data.sync.realtime.MergeResult
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.PeerFence
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.ReplicationState
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncOpLogStore
import com.promenar.infinity.data.sync.realtime.SyncWriteTx
import com.promenar.infinity.data.sync.realtime.VerifiedBaseline
import com.promenar.infinity.data.sync.realtime.domain.LEGACY_SESSION_ROOT_COLUMN
import com.promenar.infinity.data.sync.realtime.domain.committedMessagePresent
import com.promenar.infinity.data.sync.realtime.domain.isLegacyExternalWorkspace
import com.promenar.infinity.data.sync.realtime.domain.toPortableOutbound
import com.promenar.infinity.data.sync.realtime.domain.withoutLegacySessionRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class BaselineRequiredException : IOException("复制游标需要重新交换全量基准")
class DeltaGapException(val expectedNext: Long) : IOException("增量序号有缺口，预期序号为 $expectedNext")

/** 领域应用器只在当前复制事务内使用该数据库。 */
class RoomSyncWriteTx internal constructor(val database: InfinityDatabase) : SyncWriteTx

class RoomSyncOpLogStore(
    private val database: InfinityDatabase,
    private val peerTrust: RoomPeerTrustStore,
    private val secretAead: SecretPayloadAead,
    private val appliers: Map<SyncDomain, DomainApplier>,
    private val isCurrentConnection: (PeerFence) -> Boolean,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : SyncOpLogStore {
    private val dao = database.realtimeSyncDao()

    init {
        require(appliers.all { (domain, applier) -> domain == applier.domain }) { "领域应用器注册不匹配" }
    }

    suspend fun ensureInitialized(): SyncReplicaStateEntity =
        database.runInDatabaseTransaction { dao.ensureReplicaStateInTx() }

    /**
     * 数据源按稳定顺序分页，返回空批次表示扫描完成。中断后可以从头读取，已持久化版本会幂等跳过。
     * 数据源在事务外读取，捕获的纪元防止恢复前的批次写入恢复后的副本。
     */
    suspend fun seedExistingRecords(batchProvider: suspend (offset: Long) -> List<Mutation>) {
        val initial = ensureInitialized()
        if (initial.seedState == SEED_READY) return
        var offset = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val batch = batchProvider(offset)
            if (runSeedingBatch(initial.replicaEpoch, batch)) return
            offset += batch.size
        }
    }

    /** 空批次将当前纪元标记为就绪。 */
    suspend fun runSeedingBatch(replicaEpoch: String, batch: List<Mutation>): Boolean {
        val localId = if (batch.isEmpty()) null else peerTrust.identity().deviceId
        return database.runInDatabaseTransaction {
            var state = dao.ensureReplicaStateInTx()
            if (state.replicaEpoch != replicaEpoch) throw BaselineRequiredException()
            if (state.seedState == SEED_READY) return@runInDatabaseTransaction true
            for (mutation in batch) {
                validateMutation(mutation)
                state = state.observe(mutation.version)
                if (mutation.version.writerId == localId) {
                    state = state.copy(writerSeq = maxOf(state.writerSeq, mutation.version.writerSeq))
                }
                val portable = mutation.toPortableOutbound() ?: continue
                if (wins(portable)) persistWinner(portable, PROJECTED)
            }
            dao.putReplicaState(state.copy(seedState = if (batch.isEmpty()) SEED_READY else SEED_IN_PROGRESS))
            batch.isEmpty()
        }
    }

    suspend fun rotateReplicaEpoch(): String =
        database.runInDatabaseTransaction { dao.rotateReplicaEpochInTx() }

    override suspend fun commitLocal(batch: LocalMutationBatch): CommitReceipt {
        checkSyncWire(batch.mutations.isNotEmpty() &&
            batch.mutations.size <= MAX_FRAME_MUTATIONS && batch.mutations.all {
                it.lane == batch.lane && it.domain == batch.domain &&
                    (it.domain != SyncDomain.SESSION || it.recordKey != LEGACY_SESSION_ROOT_COLUMN) &&
                    !it.isLegacyExternalWorkspace()
            }, "本机同步批次的流、领域或条目数无效")
        val writer = peerTrust.identity().deviceId
        return database.runInDatabaseTransaction {
            val merge = MergeSession(requireReadyInTx())
            val assigned = batch.mutations.map { mutation ->
                val version = LamportVersion(
                    nextSyncCounter(merge.replica.lamport), writer, nextSyncCounter(merge.replica.writerSeq),
                )
                merge.replica = merge.replica.copy(lamport = version.lamport, writerSeq = version.writerSeq)
                mutation.copy(version = version).also { merge.accept(it, local = true) }
            }
            val seq = merge.append(assigned)
            merge.wakePending(allowSecret = true)
            dao.putReplicaState(merge.replica)
            CommitReceipt(merge.replica.replicaEpoch, batch.lane, seq, assigned.last().version)
        }
    }

    override suspend fun state(peer: PeerFence, lane: SyncLane): ReplicationState =
        database.runInDatabaseTransaction {
            val replica = requireReadyInTx()
            requireFence(peer, lane)
            val cursor = cursor(peer, lane, replica)
            ReplicationState(
                lane, replica.replicaEpoch, replica.lastSeq(lane), replica.prunedThrough(lane), cursor.remoteEpoch,
                cursor.appliedSeq, cursor.ackedSeq, replica.policyEpoch, enabled = true,
            )
        }

    override suspend fun readDelta(peer: PeerFence, lane: SyncLane, afterSeq: Long, maxBytes: Int): DeltaBatch {
        require(afterSeq >= 0 && maxBytes > 0) { "增量读取的游标或预算无效" }
        val entries = mutableListOf<DeltaEntry>()
        try {
            return database.runInDatabaseTransaction {
                val replica = requireReadyInTx()
                requireFence(peer, lane)
                if (afterSeq < replica.prunedThrough(lane) || afterSeq > replica.lastSeq(lane)) {
                    throw BaselineRequiredException()
                }
                var last = afterSeq
                var bytes = 0L
                while (last < replica.lastSeq(lane)) {
                    val row = database.withReadSql(
                        "SELECT rowid, seq, length(payload) FROM sync_op_log WHERE lane = ? AND seq > ? ORDER BY seq LIMIT 1",
                        arrayOf(lane.code, last),
                    ) { data ->
                        if (data.step()) LogPointer(data.getLong(0), data.getLong(1), data.getInt(2)) else null
                    } ?: throw BaselineRequiredException()
                    if (row.seq != nextSyncCounter(last)) throw BaselineRequiredException()
                    if (entries.isNotEmpty() && bytes + row.size > maxBytes) break
                    val encoded = database.readSyncBlob("sync_op_log", row.id, row.size, MAX_FRAME_BYTES)
                    val portable = decodeLog(lane, encoded).mapNotNull { it.toPortableOutbound() }
                    // 协议要求每帧至少一条变更。用同一纪元的基准跨过整个旧帧。
                    if (portable.isEmpty()) throw BaselineRequiredException()
                    entries.add(DeltaEntry(row.seq, portable))
                    last = row.seq
                    bytes += row.size
                }
                requireFence(peer, lane)
                DeltaBatch(replica.replicaEpoch, lane, entries.toList())
            }
        } catch (failure: Throwable) {
            if (lane == SyncLane.SECRET) entries.forEach { entry -> entry.mutations.forEach { it.payload?.fill(0) } }
            throw failure
        }
    }

    override suspend fun openBaseline(peer: PeerFence, lane: SyncLane): BaselineSource {
        var temporary: EncryptedBaselineFile? = null
        try {
            return withContext(Dispatchers.IO) {
                database.runInDatabaseTransaction {
                    val replica = requireReadyInTx()
                    requireFence(peer, lane)
                    val snapshot = EncryptedBaselineFile().also { temporary = it }
                    val header = BaselineCodec.Header(lane, replica.replicaEpoch, replica.lastSeq(lane))
                    val sections = baselineSections(lane)
                    val excludedBySection = sections.associateWith { section -> excludedBaselineWorkspaceRowIds(section, lane) }
                    val counts = sections.associateWith { section -> sectionCount(section, lane, excludedBySection.getValue(section).size) }
                    BaselineCodec.write(snapshot, header, counts) { section, wire ->
                        writeBaselineSection(wire, section, lane, excludedBySection.getValue(section))
                    }
                    val input = snapshot.openInput()
                    requireFence(peer, lane)
                    SnapshotSource(header, input)
                }
            }
        } catch (failure: Throwable) {
            runCatching { temporary?.close() }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    override suspend fun applyDelta(peer: PeerFence, batch: DeltaBatch): DurableAck =
        database.runInDatabaseTransaction {
            val replica = requireReadyInTx()
            val allowSecret = requireFence(peer, batch.lane) && replica.secretsEnabled
            checkSyncWire(batch.replicaEpoch.isNotEmpty(), "增量副本纪元无效")
            var cursor = cursor(peer, batch.lane, replica)
            if (cursor.remoteEpoch != null && cursor.remoteEpoch != batch.replicaEpoch) throw BaselineRequiredException()
            val merge = MergeSession(replica)
            for (entry in batch.entries) {
                checkSyncWire(entry.seq > 0, "增量帧序号无效")
                if (entry.seq <= cursor.appliedSeq) continue
                val expected = nextSyncCounter(cursor.appliedSeq)
                if (entry.seq != expected) throw DeltaGapException(expected)
                requireFrame(entry.mutations, batch.lane)
                val merged = entry.mutations.filter { merge.accept(it) == MergeResult.MERGED }
                if (merged.isNotEmpty()) merge.append(merged)
                merge.wakePending(allowSecret)
                cursor = cursor.copy(appliedSeq = entry.seq)
            }
            if (batch.lane == SyncLane.DATA) merge.retrySatisfiedMessageDependencies(allowSecret)
            dao.putCursor(cursor.copy(remoteEpoch = batch.replicaEpoch, updatedAtMs = clockMillis()))
            merge.finish(peer, batch.lane)
            DurableAck(batch.replicaEpoch, batch.lane, cursor.appliedSeq)
        }

    override suspend fun applyBaseline(peer: PeerFence, baseline: VerifiedBaseline): DurableAck =
        database.runInDatabaseTransaction {
            val replica = requireReadyInTx()
            val allowSecret = requireFence(peer, baseline.lane) && replica.secretsEnabled
            val cursor = cursor(peer, baseline.lane, replica)
            val merge = MergeSession(replica)
            val sameEpoch = cursor.remoteEpoch == baseline.replicaEpoch
            val apply = !sameEpoch || baseline.baseSeq >= cursor.appliedSeq
            BaselineCodec.read(
                baseline,
                onMutation = { mutation ->
                    if (apply) {
                        if (merge.accept(mutation) == MergeResult.MERGED) merge.append(listOf(mutation))
                        merge.wakePending(allowSecret)
                    }
                },
                onCasRef = { ref -> if (apply) mergeCasRef(ref) },
            )
            if (baseline.lane == SyncLane.DATA) merge.retrySatisfiedMessageDependencies(allowSecret)
            val appliedSeq = if (sameEpoch) maxOf(cursor.appliedSeq, baseline.baseSeq) else baseline.baseSeq
            dao.putCursor(cursor.copy(remoteEpoch = baseline.replicaEpoch, appliedSeq = appliedSeq, updatedAtMs = clockMillis()))
            merge.finish(peer, baseline.lane)
            DurableAck(baseline.replicaEpoch, baseline.lane, baseline.baseSeq)
        }

    override suspend fun recordAck(peer: PeerFence, ack: DurableAck) {
        database.runInDatabaseTransaction {
            val replica = requireReadyInTx()
            requireFence(peer, ack.lane)
            if (ack.replicaEpoch != replica.replicaEpoch) throw BaselineRequiredException()
            checkSyncWire(ack.appliedSeq in 0..replica.lastSeq(ack.lane), "对端确认序号超出已提交日志")
            val cursor = cursor(peer, ack.lane, replica)
            if (ack.appliedSeq > cursor.ackedSeq) {
                dao.putCursor(cursor.copy(ackedSeq = ack.appliedSeq, updatedAtMs = clockMillis()))
            }
            requireFence(peer, ack.lane)
        }
    }

    suspend fun compactLog(lane: SyncLane, maxRetainedEntries: Int): Long {
        require(maxRetainedEntries >= 0) { "日志保留条数无效" }
        return database.runInDatabaseTransaction {
            val replica = requireReadyInTx()
            val last = replica.lastSeq(lane)
            val acknowledged = if (lane == SyncLane.SECRET && !replica.secretsEnabled) null else {
                dao.minimumActiveAck(lane.code, replica.replicaEpoch, PeerTrustState.ACTIVE.code, lane == SyncLane.SECRET)
            }
            // 暂停的对端通过基准追赶。活跃对端仍可按其持久游标继续增量读取。
            val target = (acknowledged ?: (last - maxRetainedEntries).coerceAtLeast(0)).coerceAtMost(last)
            val previous = replica.prunedThrough(lane)
            if (target <= previous) return@runInDatabaseTransaction previous
            dao.pruneLog(lane.code, target)
            dao.putReplicaState(
                if (lane == SyncLane.DATA) replica.copy(dataPrunedThrough = target) else replica.copy(secretPrunedThrough = target),
            )
            target
        }
    }

    private inner class MergeSession(var replica: SyncReplicaStateEntity) {
        private val tx = RoomSyncWriteTx(database)
        private val changedKeys = ArrayDeque<String>()
        private var handledSecrets = false

        suspend fun finish(peer: PeerFence, lane: SyncLane) {
            val current = requireReadyInTx()
            if (current.replicaEpoch != replica.replicaEpoch) throw BaselineRequiredException()
            if (handledSecrets && current.policyEpoch != replica.policyEpoch) throw SyncPolicyBlockedException()
            dao.putReplicaState(replica.copy(secretsEnabled = current.secretsEnabled, policyEpoch = current.policyEpoch))
            requireFence(peer, if (handledSecrets) SyncLane.SECRET else lane)
        }

        suspend fun accept(mutation: Mutation, local: Boolean = false): MergeResult {
            currentCoroutineContext().ensureActive()
            validateMutation(mutation)
            handledSecrets = handledSecrets || mutation.lane == SyncLane.SECRET
            replica = replica.observe(mutation.version)
            val applier = appliers[mutation.domain]
            if (mutation.domain == SyncDomain.SESSION && mutation.recordKey == LEGACY_SESSION_ROOT_COLUMN) {
                applier?.validate(mutation)
                return MergeResult.IDEMPOTENT_NOOP
            }
            if (!wins(mutation)) return MergeResult.IDEMPOTENT_NOOP
            applier?.validate(mutation)
            val portable = checkNotNull(mutation.withoutLegacySessionRoot())
            when (applier?.merge(tx, portable) ?: MergeResult.MERGED) {
                MergeResult.DEFERRED_PENDING_DEPENDENCY -> {
                    persistPending(portable)
                    return MergeResult.DEFERRED_PENDING_DEPENDENCY
                }
                MergeResult.IDEMPOTENT_NOOP -> if (!local) return MergeResult.IDEMPOTENT_NOOP
                MergeResult.MERGED -> Unit
            }
            persistWinner(portable, if (local) PROJECTED else PENDING_PROJECTION)
            changedKeys.addLast(dependencyKey(mutation.domain, mutation.entityId, mutation.recordKey))
            return MergeResult.MERGED
        }

        /** 兼容旧端孤儿及通过其他入口已落地、但未发出依赖唤醒的父消息。每次数据应用最多扫描一次。 */
        suspend fun retrySatisfiedMessageDependencies(allowSecret: Boolean) {
            val keys = database.withReadSql(
                """SELECT DISTINCT dependency_key FROM sync_pending_mutations
                   WHERE lane = ? AND (dependency_key LIKE ? OR dependency_key LIKE ?)""",
                arrayOf(SyncLane.DATA.code, "${SyncDomain.MESSAGE.code}:%", "${SyncDomain.STORY_TURN.code}:%"),
            ) { rows -> buildList { while (rows.step()) add(rows.getString(0)) } }
            for (key in keys) {
                val parts = key.split(':', limit = 3)
                if (parts.size != 3) continue
                val length = parts[1].toIntOrNull() ?: continue
                val tail = parts[2]
                if (length !in 1 until tail.length) continue
                val session = tail.substring(0, length)
                val record = tail.substring(length)
                val message = if (parts[0] == SyncDomain.STORY_TURN.code.toString()) {
                    if (!record.startsWith("commit:")) continue
                    record.removePrefix("commit:")
                } else record
                if (database.committedMessagePresent(session, message)) changedKeys.addLast(key)
            }
            wakePending(allowSecret)
        }

        suspend fun wakePending(allowSecret: Boolean) {
            while (changedKeys.isNotEmpty()) {
                val key = changedKeys.removeFirst()
                var afterRowId = 0L
                while (true) {
                    val ids = dao.pendingIds(key, afterRowId, allowSecret, SyncLane.DATA.code)
                    if (ids.isEmpty()) break
                    for (id in ids) {
                        afterRowId = id
                        val pending = readPending(id) ?: continue
                        try {
                            // 仍缺依赖时更新原暂存行，保留分页锚点。
                            when (accept(pending)) {
                                MergeResult.MERGED -> append(listOf(pending))
                                MergeResult.IDEMPOTENT_NOOP -> dao.deletePending(id)
                                MergeResult.DEFERRED_PENDING_DEPENDENCY -> Unit
                            }
                        } finally {
                            if (pending.lane == SyncLane.SECRET) pending.payload?.fill(0)
                        }
                    }
                }
            }
        }

        suspend fun append(mutations: List<Mutation>): Long {
            val portable = mutations.mapNotNull { it.toPortableOutbound() }
            val lane = mutations.first().lane
            requireFrame(portable, lane)
            val first = portable.first()
            val seq = nextSyncCounter(replica.lastSeq(lane))
            dao.appendLog(SyncOpLogEntity(
                lane.code, seq, first.version.writerId.value, first.version.writerSeq, first.version.lamport,
                first.domain.code, encodeLog(portable), clockMillis(),
            ))
            replica = if (lane == SyncLane.DATA) replica.copy(dataSeq = seq) else replica.copy(secretSeq = seq)
            return seq
        }
    }

    private suspend fun wins(mutation: Mutation): Boolean {
        val key = arrayOf(mutation.lane.code, mutation.domain.code, mutation.entityId, mutation.recordKey)
        val highest = database.withReadSql(
            """SELECT lamport, writer_id, writer_seq FROM sync_records
                WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?
                UNION ALL SELECT lamport, writer_id, writer_seq FROM sync_tombstones
                WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?
                ORDER BY lamport DESC, writer_id DESC, writer_seq DESC LIMIT 1""".trimIndent(),
            key + key,
        ) { data -> if (data.step()) data.versionAt(0) else null }
        return highest == null || mutation.version > highest
    }

    private suspend fun persistWinner(mutation: Mutation, projection: Int) {
        val lane = mutation.lane.code
        val domain = mutation.domain.code
        val entity = mutation.entityId
        val key = mutation.recordKey
        val version = mutation.version
        val deletedAt = mutation.deletedAtMs
        if (deletedAt == null) {
            val plain = checkNotNull(mutation.payload) { "同步记录缺少载荷" }
            val value = if (mutation.lane == SyncLane.SECRET) secretAead.encrypt(mutation, plain) else plain
            dao.putRecord(SyncRecordEntity(
                lane, domain, entity, key, version.lamport, version.writerId.value, version.writerSeq, value, projection,
            ))
            dao.deleteTombstone(lane, domain, entity, key)
        } else {
            dao.putTombstone(SyncTombstoneEntity(
                lane, domain, entity, key, version.lamport, version.writerId.value, version.writerSeq, deletedAt,
            ))
            dao.deleteRecord(lane, domain, entity, key)
        }
        dao.deleteSupersededPending(lane, domain, entity, key, version.lamport, version.writerId.value, version.writerSeq)
    }

    private suspend fun persistPending(mutation: Mutation) {
        val dependency = checkNotNull(mutation.dependencyKey) { "缺依赖的同步变更须提供依赖键" }
        val version = mutation.version
        dao.putPending(SyncPendingMutationEntity(
            mutation.lane.code, mutation.domain.code, mutation.entityId, mutation.recordKey, version.writerId.value,
            version.writerSeq, version.lamport, dependency, encodeBody(mutation),
        ))
    }

    private suspend fun readPending(id: Long): Mutation? {
        val pointer = database.withReadSql(
            """SELECT lane, domain, entity_id, record_key, lamport, writer_id, writer_seq,
                dependency_key, length(payload) FROM sync_pending_mutations WHERE rowid = ?""".trimIndent(),
            arrayOf(id),
        ) { row ->
            if (!row.step()) null else {
                MutationPointer(row.mutationAt(readLane(row.getInt(0)), offset = 1).copy(dependencyKey = row.getString(7)), row.getInt(8))
            }
        } ?: return null
        return decodePending(pointer.mutation, database.readSyncBlob("sync_pending_mutations", id, pointer.size, MAX_STORED_BODY_BYTES))
    }

    private suspend fun mergeCasRef(ref: SyncCasRefEntity) {
        // 基准中的文件引用补足缺项。现有引用由其领域变更决定，基准附件没有独立业务版本。
        if (dao.hasCasTombstone(SyncLane.DATA.code, ref.domain, ref.ownerId, ref.relativePath)) return
        if (dao.insertCasRefIfAbsent(ref) != -1L) {
            val previous = dao.casObject(ref.sha256)
            checkSyncWire(previous == null || previous.byteSize == ref.byteSize, "相同文件摘要对应不同大小")
            dao.insertCasObjectIfAbsent(SyncCasObjectEntity(ref.sha256, ref.byteSize))
        }
    }

    private suspend fun requireReadyInTx(): SyncReplicaStateEntity =
        checkNotNull(dao.replicaState()?.takeIf { it.seedState == SEED_READY }) { "实时同步尚未完成播种" }

    private suspend fun requireFence(peer: PeerFence, lane: SyncLane): Boolean =
        peerTrust.requireValidFenceInTx(peer, lane == SyncLane.SECRET, isCurrentConnection).syncSecretsEnabled

    private suspend fun cursor(peer: PeerFence, lane: SyncLane, replica: SyncReplicaStateEntity): SyncPeerCursorEntity {
        val stored = dao.cursor(peer.deviceId.value, lane.code)
        return when {
            stored == null -> SyncPeerCursorEntity(
                peer.deviceId.value, lane.code, localEpoch = replica.replicaEpoch, updatedAtMs = clockMillis(),
            )
            stored.localEpoch == replica.replicaEpoch -> stored
            else -> stored.copy(localEpoch = replica.replicaEpoch, ackedSeq = 0)
        }
    }

    private fun requireFrame(mutations: List<Mutation>, lane: SyncLane) {
        val domain = mutations.firstOrNull()?.domain
        checkSyncWire(mutations.size in 1..MAX_FRAME_MUTATIONS && mutations.all { it.lane == lane && it.domain == domain } &&
            mutations.sumOf { (it.payload?.size ?: 0).toLong() } <= MAX_FRAME_BYTES,
            "同步日志帧的流、领域或载荷大小无效")
    }

    private fun validateMutation(mutation: Mutation) {
        val version = mutation.version
        checkSyncWire(version.lamport in 0 until Long.MAX_VALUE && version.writerSeq in 0 until Long.MAX_VALUE &&
            (mutation.deletedAtMs == null) == (mutation.payload != null) &&
            (mutation.deletedAtMs ?: 0) >= 0 && (mutation.payload?.size ?: 0) <= MAX_SYNC_PAYLOAD_BYTES &&
            (mutation.domain != SyncDomain.CREDENTIALS || mutation.lane == SyncLane.SECRET) &&
            mutation.dependencyKey?.isEmpty() != true,
            "同步变更的版本、删除时间或载荷无效")
    }

    private fun encodeBody(mutation: Mutation): ByteArray {
        val secret = mutation.lane == SyncLane.SECRET
        return WipingBuffer(MAX_STORED_BODY_BYTES).use { buffer ->
            DataOutputStream(buffer).writeMutationBody(mutation)
            val plain = buffer.copyBytes()
            if (!secret) plain else try {
                secretAead.encrypt(mutation, plain)
            } finally {
                plain.fill(0)
            }
        }
    }

    private fun decodePending(header: Mutation, encoded: ByteArray): Mutation {
        val mutation = decodeBody(header, encoded)
        if (mutation.dependencyKey != header.dependencyKey) {
            if (header.lane == SyncLane.SECRET) mutation.payload?.fill(0)
            throw IOException("暂存变更的依赖键与载荷不匹配")
        }
        return mutation
    }

    private fun decodeBody(header: Mutation, encoded: ByteArray): Mutation {
        val secret = header.lane == SyncLane.SECRET
        val plain = if (secret) secretAead.decrypt(header, encoded) else encoded
        try {
            val input = DataInputStream(ByteArrayInputStream(plain))
            val mutation = input.readMutationBody(header)
            if (input.read() != -1) {
                if (secret) mutation.payload?.fill(0)
                throw IOException("暂存或日志载荷包含多余字节")
            }
            return mutation
        } finally {
            if (secret) plain.fill(0)
        }
    }

    private fun encodeLog(mutations: List<Mutation>): ByteArray =
        WipingBuffer(MAX_FRAME_BYTES).use { buffer ->
            val wire = DataOutputStream(buffer)
            wire.writeInt(mutations.size)
            for (mutation in mutations) {
                wire.writeInt(mutation.domain.code)
                wire.writeSyncText(mutation.entityId)
                wire.writeSyncText(mutation.recordKey)
                wire.writeSyncVersion(mutation.version)
                wire.writeSyncBytes(encodeBody(mutation), MAX_STORED_BODY_BYTES)
            }
            buffer.copyBytes()
        }

    private fun decodeLog(lane: SyncLane, encoded: ByteArray): List<Mutation> {
        val input = DataInputStream(ByteArrayInputStream(encoded))
        val count = input.readInt()
        checkSyncWire(count in 1..MAX_FRAME_MUTATIONS, "同步日志帧条目数无效")
        val mutations = ArrayList<Mutation>(count)
        try {
            repeat(count) {
                val header = Mutation(
                    lane, readDomain(input.readInt()), input.readSyncText(), input.readSyncText(), input.readSyncVersion(), null,
                )
                mutations.add(decodeBody(header, input.readSyncBytes(MAX_STORED_BODY_BYTES)))
            }
            checkSyncWire(input.read() == -1, "同步日志帧包含多余字节")
            requireFrame(mutations, lane)
            return mutations
        } catch (failure: Throwable) {
            if (lane == SyncLane.SECRET) mutations.forEach { it.payload?.fill(0) }
            throw failure
        }
    }

    private fun portableBaselineFilter(lane: SyncLane) =
        if (lane == SyncLane.DATA) " AND NOT (domain = ${SyncDomain.SESSION.code} AND record_key = '$LEGACY_SESSION_ROOT_COLUMN')"
        else ""

    private suspend fun excludedBaselineWorkspaceRowIds(section: BaselineCodec.Section, lane: SyncLane): Set<Long> {
        if (lane != SyncLane.DATA) return emptySet()
        if (section != BaselineCodec.Section.RECORDS && section != BaselineCodec.Section.PENDING) return emptySet()
        val rows = database.withReadSql(
            "SELECT rowid, ${section.columns} FROM ${section.table} WHERE lane = ? AND domain = ? ORDER BY rowid",
            arrayOf(lane.code, SyncDomain.WORKSPACE.code),
        ) { reader ->
            buildList {
                while (reader.step()) {
                    val rowId = reader.getLong(0)
                    val header = reader.mutationAt(lane, offset = 1)
                    val pointer = when (section) {
                        BaselineCodec.Section.RECORDS -> MutationPointer(header, reader.getInt(7))
                        BaselineCodec.Section.PENDING -> MutationPointer(header.copy(dependencyKey = reader.getString(8)), reader.getInt(7))
                        else -> continue
                    }
                    add(rowId to pointer)
                }
            }
        }
        if (rows.isEmpty()) return emptySet()
        val excluded = hashSetOf<Long>()
        for ((rowId, pointer) in rows) {
            if (baselineMutation(section, rowId, pointer).isLegacyExternalWorkspace()) excluded += rowId
        }
        return excluded
    }

    private suspend fun sectionCount(section: BaselineCodec.Section, lane: SyncLane, excludedCount: Int = 0): Int {
        val cas = section == BaselineCodec.Section.CAS_REFS
        val filter = if (cas) "" else " WHERE lane = ?${portableBaselineFilter(lane)}"
        val args = if (cas) emptyArray() else arrayOf(lane.code)
        return database.withReadSql("SELECT COUNT(*) FROM ${section.table}$filter", args) { row ->
            check(row.step()) { "缺少基准分段计数" }
            val count = (row.getLong(0) - excludedCount).coerceAtLeast(0L)
            checkSyncWire(count in 0..BaselineCodec.MAX_ENTRIES.toLong(), "基准分段条目数超限")
            count.toInt()
        }
    }

    private suspend fun writeBaselineSection(
        output: DataOutputStream,
        section: BaselineCodec.Section,
        lane: SyncLane,
        excludedRowIds: Set<Long> = emptySet(),
    ) {
        val cas = section == BaselineCodec.Section.CAS_REFS
        var lastId = Long.MIN_VALUE
        while (true) {
            currentCoroutineContext().ensureActive()
            val args: Array<out Any> = if (cas) arrayOf(lastId) else arrayOf(lastId, lane.code)
            val filter = if (cas) "" else " AND lane = ?${portableBaselineFilter(lane)}"
            val rows = database.withReadSql(
                "SELECT rowid, ${section.columns} FROM ${section.table} WHERE rowid > ?$filter ORDER BY rowid LIMIT 64", args,
            ) { reader ->
                buildList {
                    while (reader.step()) {
                        val rowId = reader.getLong(0)
                        if (cas) {
                            add(BaselineRow(rowId, cas = SyncCasRefEntity(
                                reader.getInt(1), reader.getString(2), reader.getString(3), reader.getString(4), reader.getLong(5),
                            )))
                        } else {
                            val header = reader.mutationAt(lane, offset = 1)
                            val pointer = when (section) {
                                BaselineCodec.Section.RECORDS -> MutationPointer(header, reader.getInt(7))
                                BaselineCodec.Section.TOMBSTONES -> MutationPointer(header.copy(deletedAtMs = reader.getLong(7)), 0)
                                BaselineCodec.Section.PENDING -> MutationPointer(header.copy(dependencyKey = reader.getString(8)), reader.getInt(7))
                                BaselineCodec.Section.CAS_REFS -> error("基准分段无效")
                            }
                            add(BaselineRow(rowId, mutation = pointer))
                        }
                    }
                }
            }
            if (rows.isEmpty()) break
            for (row in rows) {
                if (row.id in excludedRowIds) continue
                val ref = row.cas
                if (ref != null) {
                    BaselineCodec.writeCasRef(output, ref)
                } else {
                    val pointer = checkNotNull(row.mutation) { "基准记录指针为空" }
                    val mutation = baselineMutation(section, row.id, pointer)
                    try {
                        BaselineCodec.writeMutation(output, section, checkNotNull(mutation.toPortableOutbound()))
                    } finally {
                        if (lane == SyncLane.SECRET) mutation.payload?.fill(0)
                    }
                }
            }
            lastId = rows.last().id
        }
    }

    private suspend fun baselineMutation(section: BaselineCodec.Section, id: Long, pointer: MutationPointer): Mutation {
        val header = pointer.mutation
        if (section == BaselineCodec.Section.TOMBSTONES) return header
        val encoded = database.readSyncBlob(section.table, id, pointer.size, MAX_STORED_BODY_BYTES)
        if (section == BaselineCodec.Section.PENDING) return decodePending(header, encoded)
        return header.copy(payload = if (header.lane == SyncLane.SECRET) secretAead.decrypt(header, encoded) else encoded)
    }

    private data class LogPointer(val id: Long, val seq: Long, val size: Int)
    private data class MutationPointer(val mutation: Mutation, val size: Int)
    private data class BaselineRow(val id: Long, val mutation: MutationPointer? = null, val cas: SyncCasRefEntity? = null)

    companion object {
        const val PROJECTED = 0
        const val PENDING_PROJECTION = 1
        const val SEED_NOT_STARTED = 0
        const val SEED_IN_PROGRESS = 1
        const val SEED_READY = 2

        /** 领域应用器和持久层共用无歧义的依赖键编码。 */
        fun dependencyKey(domain: SyncDomain, entityId: String, recordKey: String): String =
            "${domain.code}:${entityId.length}:$entityId$recordKey"

        private const val MAX_FRAME_MUTATIONS = 4096
        private const val MAX_FRAME_BYTES = 64 * 1024 * 1024
        private const val MAX_STORED_BODY_BYTES = MAX_SYNC_PAYLOAD_BYTES + 128 * 1024
    }
}

/** Android 游标窗口容不下上限 16 MiB 的单条载荷，按小块读取同一事务中的 BLOB。 */
internal suspend fun InfinityDatabase.readSyncBlob(table: String, id: Long, size: Int, limit: Int): ByteArray {
    checkSyncWire(size in 0..limit, "本机同步载荷大小超限")
    val value = ByteArray(size)
    var offset = 0
    try {
        while (offset < size) {
            val count = minOf(size - offset, 512 * 1024)
            withReadSql(
                "SELECT substr(payload, ?, ?) FROM $table WHERE rowid = ?", arrayOf(offset + 1, count, id),
            ) { row ->
                checkSyncWire(row.step(), "本机同步载荷行不存在")
                val chunk = row.getBlob(0)
                try {
                    checkSyncWire(chunk.size == count, "本机同步载荷长度不一致")
                    chunk.copyInto(value, offset)
                } finally {
                    chunk.fill(0)
                }
            }
            offset += count
        }
        return value
    } catch (failure: Throwable) {
        value.fill(0)
        throw failure
    }
}

internal fun nextSyncCounter(counter: Long): Long {
    check(counter in 0 until Long.MAX_VALUE - 1) { "实时同步计数器已达上限" }
    return counter + 1
}

internal suspend fun RealtimeSyncDao.ensureReplicaStateInTx(): SyncReplicaStateEntity =
    replicaState() ?: SyncReplicaStateEntity(replicaEpoch = UUID.randomUUID().toString()).also { putReplicaState(it) }

private suspend fun RealtimeSyncDao.rotateReplicaEpochInTx(): String {
    val state = ensureReplicaStateInTx()
    val epoch = UUID.randomUUID().toString()
    clearReplicationHistory()
    putReplicaState(state.copy(
        replicaEpoch = epoch, dataSeq = 0, secretSeq = 0, dataPrunedThrough = 0, secretPrunedThrough = 0,
        seedState = RoomSyncOpLogStore.SEED_NOT_STARTED,
    ))
    return epoch
}

/** 整库替换提交前清除旧业务投影，保留本机配对、策略和单调版本计数。 */
internal suspend fun InfinityDatabase.rotateRealtimeReplicaAfterRestoreInTx() {
    val dao = realtimeSyncDao()
    dao.clearRecords()
    dao.clearTombstones()
    dao.clearPending()
    dao.clearStoryCommits()
    dao.clearCasRefs()
    dao.clearWorkspaceBindings()
    dao.rotateReplicaEpochInTx()
}

private fun SyncReplicaStateEntity.observe(version: LamportVersion) = copy(lamport = maxOf(lamport, version.lamport))
private fun SyncReplicaStateEntity.lastSeq(lane: SyncLane) = if (lane == SyncLane.DATA) dataSeq else secretSeq
private fun SyncReplicaStateEntity.prunedThrough(lane: SyncLane) =
    if (lane == SyncLane.DATA) dataPrunedThrough else secretPrunedThrough

private fun DatabaseReadRows.versionAt(offset: Int) =
    LamportVersion(getLong(offset), DeviceId(getString(offset + 1)), getLong(offset + 2))

private fun DatabaseReadRows.mutationAt(lane: SyncLane, offset: Int) =
    Mutation(lane, readDomain(getInt(offset)), getString(offset + 1), getString(offset + 2), versionAt(offset + 3), null)

private fun baselineSections(lane: SyncLane) =
    if (lane == SyncLane.DATA) BaselineCodec.Section.entries else BaselineCodec.Section.entries.dropLast(1)

private val BaselineCodec.Section.table: String
    get() = when (this) {
        BaselineCodec.Section.RECORDS -> "sync_records"
        BaselineCodec.Section.TOMBSTONES -> "sync_tombstones"
        BaselineCodec.Section.PENDING -> "sync_pending_mutations"
        BaselineCodec.Section.CAS_REFS -> "sync_cas_refs"
    }

private val BaselineCodec.Section.columns: String
    get() = when (this) {
        BaselineCodec.Section.RECORDS -> "domain, entity_id, record_key, lamport, writer_id, writer_seq, length(payload)"
        BaselineCodec.Section.TOMBSTONES -> "domain, entity_id, record_key, lamport, writer_id, writer_seq, deleted_at_ms"
        BaselineCodec.Section.PENDING -> "domain, entity_id, record_key, lamport, writer_id, writer_seq, length(payload), dependency_key"
        BaselineCodec.Section.CAS_REFS -> "domain, owner_id, relative_path, sha256, byte_size"
    }

private class SnapshotSource(header: BaselineCodec.Header, override val inputStream: InputStream) : BaselineSource {
    override val replicaEpoch = header.replicaEpoch
    override val lane = header.lane
    override val baseSeq = header.baseSeq
    override fun close() = inputStream.close()
}

/** 逐页认证加密临时基准，整个快照只保留固定大小的明文页和一次性内存密钥。 */
private class EncryptedBaselineFile : OutputStream() {
    private val key = ByteArray(32).also(SecureRandom()::nextBytes)
    private val file = try {
        Files.createTempFile("infinity-sync-baseline-", ".tmp")
    } catch (failure: Throwable) {
        key.fill(0)
        throw failure
    }
    private val output = try {
        DataOutputStream(BufferedOutputStream(Files.newOutputStream(file)))
    } catch (failure: Throwable) {
        key.fill(0)
        runCatching { Files.deleteIfExists(file) }.exceptionOrNull()?.let(failure::addSuppressed)
        throw failure
    }
    private val page = ByteArray(PAGE_BYTES)
    private var length = 0
    private var nextPageIndex = 0L
    private var input: DataInputStream? = null
    private var closed = false

    override fun write(value: Int) {
        checkWritable()
        page[length++] = value.toByte()
        if (length == page.size) writePage()
    }

    override fun write(source: ByteArray, offset: Int, length: Int) {
        checkWritable()
        var consumed = 0
        while (consumed < length) {
            val count = minOf(page.size - this.length, length - consumed)
            source.copyInto(page, this.length, offset + consumed, offset + consumed + count)
            consumed += count
            this.length += count
            if (this.length == page.size) writePage()
        }
    }

    private fun checkWritable() {
        checkSyncWire(input == null && !closed, "基准文件已封存或关闭")
    }

    private fun writePage() {
        try {
            val cipher = cipher(Cipher.ENCRYPT_MODE, nextPageIndex++)
            val encrypted = cipher.doFinal(page, 0, length)
            output.writeInt(encrypted.size)
            output.write(encrypted)
        } finally {
            page.fill(0)
            length = 0
        }
    }

    fun openInput(): InputStream {
        checkWritable()
        if (length != 0) writePage()
        // 认证空页用于区分正常结束和临时文件截断。
        writePage()
        output.close()
        val reader = DataInputStream(BufferedInputStream(Files.newInputStream(file)))
        input = reader
        return object : InputStream() {
            private var readPage = 0L
            private var offset = 0
            private var finished = false

            private fun loadPage(): Boolean {
                if (closed || finished) return false
                if (offset < length) return true
                page.fill(0)
                val cipher = cipher(Cipher.DECRYPT_MODE, readPage++)
                val encrypted = reader.readSyncBytes(PAGE_BYTES + TAG_BYTES)
                val plaintext = cipher.doFinal(encrypted)
                try {
                    plaintext.copyInto(page)
                    length = plaintext.size
                } finally {
                    plaintext.fill(0)
                }
                offset = 0
                if (length != 0) return true
                checkSyncWire(reader.read() == -1, "基准临时文件结束页后存在多余数据")
                finished = true
                return false
            }

            override fun read(): Int = synchronized(this@EncryptedBaselineFile) {
                if (!loadPage()) -1 else page[offset++].toInt() and 0xff
            }

            override fun read(target: ByteArray, start: Int, length: Int): Int = synchronized(this@EncryptedBaselineFile) {
                require(start >= 0 && length >= 0 && start <= target.size - length) { "基准流读取范围无效" }
                if (length == 0) return@synchronized 0
                if (!loadPage()) return@synchronized -1
                val count = minOf(length, this@EncryptedBaselineFile.length - offset)
                page.copyInto(target, start, offset, offset + count)
                offset += count
                count
            }

            override fun close() = this@EncryptedBaselineFile.close()
        }
    }

    private fun cipher(mode: Int, pageIndex: Long): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            val iv = ByteBuffer.allocate(12).putInt(0).putLong(pageIndex).array()
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BYTES * 8, iv))
        }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        key.fill(0)
        page.fill(0)
        try {
            input?.close() ?: output.close()
        } finally {
            Files.deleteIfExists(file)
        }
    }

    private companion object {
        const val PAGE_BYTES = 64 * 1024
        const val TAG_BYTES = 16
    }
}

/** 日志帧和临时密钥载荷使用可擦除的分块缓冲。 */
private class WipingBuffer(private val limit: Int) : OutputStream() {
    private val chunks = ArrayList<ByteArray>()
    private var size = 0
    private var closed = false

    override fun write(value: Int) {
        requireCapacity(1)
        nextChunk()[size % CHUNK_BYTES] = value.toByte()
        size++
    }

    override fun write(source: ByteArray, offset: Int, length: Int) {
        requireCapacity(length)
        var written = 0
        while (written < length) {
            val start = size % CHUNK_BYTES
            val count = minOf(length - written, CHUNK_BYTES - start)
            source.copyInto(nextChunk(), start, offset + written, offset + written + count)
            written += count
            size += count
        }
    }

    private fun nextChunk(): ByteArray {
        if (size % CHUNK_BYTES == 0) chunks.add(ByteArray(CHUNK_BYTES))
        return chunks.last()
    }

    private fun requireCapacity(additional: Int) {
        checkSyncWire(!closed && additional in 0..(limit - size), "同步缓冲区已关闭或超出内存上限")
    }

    fun copyBytes(): ByteArray {
        val result = ByteArray(size)
        chunks.forEachIndexed { index, chunk ->
            val offset = index * CHUNK_BYTES
            chunk.copyInto(result, offset, endIndex = minOf(CHUNK_BYTES, size - offset))
        }
        return result
    }

    @Synchronized
    override fun close() {
        chunks.forEach { it.fill(0) }
        chunks.clear()
        closed = true
    }

    private companion object {
        const val CHUNK_BYTES = 8 * 1024
    }
}
