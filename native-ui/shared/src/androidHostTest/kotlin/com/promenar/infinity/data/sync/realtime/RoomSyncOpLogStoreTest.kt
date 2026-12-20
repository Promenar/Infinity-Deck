package com.promenar.infinity.data.sync.realtime

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.sync.realtime.domain.SessionDomainApplier
import com.promenar.infinity.data.sync.realtime.domain.WorkspaceDomainApplier
import com.promenar.infinity.data.sync.realtime.store.BaselineCodec
import com.promenar.infinity.data.sync.realtime.store.BaselineRequiredException
import com.promenar.infinity.data.sync.realtime.store.DeltaGapException
import com.promenar.infinity.data.sync.realtime.domain.DeckOutboundMutationNormalizer
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.RoomSyncWriteTx
import com.promenar.infinity.data.sync.realtime.store.SecretPayloadAead
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import com.promenar.infinity.data.sync.realtime.store.SyncCasRefEntity
import com.promenar.infinity.data.sync.realtime.store.SyncPolicyBlockedException
import com.promenar.infinity.data.sync.realtime.store.SyncOpLogEntity
import com.promenar.infinity.data.sync.realtime.store.SyncPendingMutationEntity
import com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity
import com.promenar.infinity.data.sync.realtime.store.rotateRealtimeReplicaAfterRestoreInTx
import com.promenar.infinity.data.sync.realtime.store.writeMutationBody
import com.promenar.infinity.data.sync.realtime.store.writeSyncBytes
import com.promenar.infinity.data.sync.realtime.store.writeSyncText
import com.promenar.infinity.data.sync.realtime.store.writeSyncVersion
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RoomSyncOpLogStoreTest {
    @Test
    fun `历史根帧回退到过滤基准并连续确认后续增量`(): Unit = runBlocking {
        Fixture(SessionDomainApplier()).use { source ->
            Fixture(SessionDomainApplier()).use { target ->
                source.ready()
                target.ready()
                val meta = mutation("legacy", 1,
                    """{"agentId":"agent","createdAt":1,"workspaceRootUuid":"only-on-source"}""")
                    .copy(recordKey = "__meta__")
                val root = mutation("legacy", 2, """"only-on-source"""").copy(
                    recordKey = "workspace_root_uuid",
                    dependencyKey = RoomSyncOpLogStore.dependencyKey(SyncDomain.SESSION, "legacy", "__meta__"),
                )
                val dao = source.database.realtimeSyncDao()
                source.database.runInDatabaseTransaction {
                    for (record in listOf(meta, root)) {
                        dao.putRecord(SyncRecordEntity(record.lane.code, record.domain.code, record.entityId,
                            record.recordKey, record.version.lamport, record.version.writerId.value,
                            record.version.writerSeq, checkNotNull(record.payload)))
                    }
                    val pending = root.copy(
                        entityId = "pending",
                        dependencyKey = RoomSyncOpLogStore.dependencyKey(SyncDomain.SESSION, "pending", "__meta__"),
                    )
                    dao.putPending(SyncPendingMutationEntity(pending.lane.code, pending.domain.code, pending.entityId,
                        pending.recordKey, pending.version.writerId.value, pending.version.writerSeq, pending.version.lamport,
                        checkNotNull(pending.dependencyKey), legacyBody(pending)))
                    dao.appendLog(legacyFrame(1, listOf(meta, root)))
                    dao.appendLog(legacyFrame(2, listOf(root)))
                    dao.putReplicaState(checkNotNull(dao.replicaState()).copy(dataSeq = 2, lamport = 2))
                }

                val mixed = source.store.readDelta(source.fence, SyncLane.DATA, 0, 1)
                val remaining = mixed.entries.single().mutations.single()
                assertThat(remaining.recordKey).isEqualTo("__meta__")
                assertThat(remaining.payload!!.decodeToString()).doesNotContain("workspaceRootUuid")
                assertThat(target.store.applyDelta(target.fence, mixed).appliedSeq).isEqualTo(1L)
                expectSyncFailure<BaselineRequiredException> {
                    source.store.readDelta(source.fence, SyncLane.DATA, 1, 100_000)
                }

                source.store.openBaseline(source.fence, SyncLane.DATA).use { wire ->
                    val baseline = baselineFrom(wire)
                    val mutations = mutableListOf<Mutation>()
                    BaselineCodec.read(baseline, onMutation = { mutations.add(it); Unit }, onCasRef = {})
                    assertThat(mutations.map { it.recordKey }).containsExactly("__meta__")
                    assertThat(mutations.single().payload!!.decodeToString()).doesNotContain("workspaceRootUuid")
                }
                source.store.openBaseline(source.fence, SyncLane.DATA).use { wire ->
                    val ack = target.store.applyBaseline(target.fence, baselineFrom(wire))
                    assertThat(ack.appliedSeq).isEqualTo(2L)
                    source.store.recordAck(source.fence, ack)
                }
                assertThat(target.database.sessionDao().getById("legacy")?.workspaceRootUuid).isNull()
                assertThat(target.count("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
                assertThat(source.store.state(source.fence, SyncLane.DATA).ackedSeq).isEqualTo(2L)

                source.commit(meta.copy(entityId = "next", payload = """{"agentId":"agent","createdAt":2}""".encodeToByteArray()))
                val next = source.store.readDelta(source.fence, SyncLane.DATA, 2, 100_000)
                assertThat(next.entries.single().seq).isEqualTo(3L)
                val nextAck = target.store.applyDelta(target.fence, next)
                assertThat(nextAck.appliedSeq).isEqualTo(3L)
                source.store.recordAck(source.fence, nextAck)
                assertThat(source.store.state(source.fence, SyncLane.DATA).ackedSeq).isEqualTo(3L)

                // 丢弃本机历史待依赖的根字段，同时保留其依赖事件的业务效果。
                source.apply(1, meta.copy(entityId = "pending", version = meta.version.copy(lamport = 10)))
                assertThat(source.database.sessionDao().getById("pending")).isNotNull()
                assertThat(source.database.sessionDao().getById("pending")?.workspaceRootUuid).isNull()
                assertThat(source.count("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
            }
        }
    }

    @Test
    fun `旧外部工作区记录与增量帧对外传输时被剥离且保留受管项目`(): Unit = runBlocking {
        Fixture(WorkspaceDomainApplier()).use { source ->
            Fixture(WorkspaceDomainApplier()).use { target ->
                source.ready()
                target.ready()
                val sourceDevice = source.trust.identity().deviceId
                val portable = Mutation(
                    SyncLane.DATA, SyncDomain.WORKSPACE, "proj-1", "meta", LamportVersion(1, sourceDevice, 1),
                    """{"workspaceId":"proj-1","kind":"project","displayName":"受管项目","createdAt":1,"portableLocation":"demo"}""".encodeToByteArray(),
                )
                val legacyShared = Mutation(
                    SyncLane.DATA, SyncDomain.WORKSPACE, "shared-1", "meta", LamportVersion(2, sourceDevice, 2),
                    """{"workspaceId":"shared-1","kind":"shared","displayName":"本机目录","createdAt":1,"portableLocation":null}""".encodeToByteArray(),
                )
                val dao = source.database.realtimeSyncDao()
                source.database.runInDatabaseTransaction {
                    for (record in listOf(portable, legacyShared)) {
                        dao.putRecord(SyncRecordEntity(
                            record.lane.code, record.domain.code, record.entityId, record.recordKey,
                            record.version.lamport, record.version.writerId.value, record.version.writerSeq,
                            checkNotNull(record.payload),
                        ))
                    }
                    dao.appendLog(legacyFrame(1, listOf(portable, legacyShared)))
                    dao.appendLog(legacyFrame(2, listOf(legacyShared)))
                    dao.putReplicaState(checkNotNull(dao.replicaState()).copy(dataSeq = 2, lamport = 2))
                }

                val mixed = source.store.readDelta(source.fence, SyncLane.DATA, 0, 1)
                assertThat(mixed.entries.single().mutations.map { it.entityId }).containsExactly("proj-1")
                expectSyncFailure<BaselineRequiredException> {
                    source.store.readDelta(source.fence, SyncLane.DATA, 1, 100_000)
                }
                source.store.openBaseline(source.fence, SyncLane.DATA).use { wire ->
                    val mutations = mutableListOf<Mutation>()
                    BaselineCodec.read(baselineFrom(wire), onMutation = { mutations.add(it); Unit }, onCasRef = {})
                    assertThat(mutations.map { it.entityId }).containsExactly("proj-1")
                }
                source.store.openBaseline(source.fence, SyncLane.DATA).use { wire ->
                    val ack = target.store.applyBaseline(target.fence, baselineFrom(wire))
                    assertThat(ack.appliedSeq).isEqualTo(2L)
                }
                assertThat(target.database.workspaceDao().getById("proj-1")?.location).isEqualTo("demo")
                assertThat(target.database.workspaceDao().getById("shared-1")).isNull()
            }
        }
    }

    @Test
    fun `播种中断可重扫且保留已播种较新版本`(): Unit = runBlocking {
        Fixture().use { f ->
            f.connect()
            val initial = f.store.ensureInitialized()
            val newer = mutation("已有", 3, "新版本")
            expectSyncFailure<IOException> {
                f.store.seedExistingRecords { offset ->
                    if (offset == 0L) listOf(newer) else throw IOException("模拟播种中断")
                }
            }
            assertThat(f.store.ensureInitialized().seedState).isEqualTo(RoomSyncOpLogStore.SEED_IN_PROGRESS)
            expectSyncFailure<IllegalStateException> { f.store.state(f.fence, SyncLane.DATA) }
            expectSyncFailure<IllegalStateException> { f.commit(newer) }
            f.store.seedExistingRecords { offset ->
                if (offset == 0L) listOf(newer.copy(version = newer.version.copy(lamport = 2), payload = "旧版本".encodeToByteArray()),
                    mutation("新增", 4, "补齐")) else emptyList()
            }
            assertThat(f.store.ensureInitialized().replicaEpoch).isEqualTo(initial.replicaEpoch)
            assertThat(f.record("已有")).isEqualTo("新版本")
            assertThat(f.record("新增")).isEqualTo("补齐")
            assertThat(f.store.state(f.fence, SyncLane.DATA).lastLocalSeq).isEqualTo(0L)
            assertThat(f.commit(mutation("本机", 0)).version.lamport).isEqualTo(5L)
        }
    }

    @Test
    fun `两流独立计数且凭据记录日志和暂存均为密文`(): Unit = runBlocking {
        val plaintext = "用于检查密文的测试字节"
        val secret = mutation("凭据", 0, plaintext, lane = SyncLane.SECRET)
        val dependent = secret.copy(entityId = "暂存", dependencyKey = "等待依赖", version = secret.version.copy(lamport = 6))
        Fixture(applier(SyncDomain.CREDENTIALS) { _, m ->
            if (m.dependencyKey == null) MergeResult.MERGED else MergeResult.DEFERRED_PENDING_DEPENDENCY
        }).use { f ->
            f.ready()
            assertThat(f.commit(mutation("普通", 0)).seq).isEqualTo(1L)
            val receipt = f.commit(secret)
            assertThat(receipt.seq).isEqualTo(1L)
            assertThat(f.commit(mutation("普通二", 0)).seq).isEqualTo(2L)
            val pendingAck = f.apply(1, dependent)
            assertThat(pendingAck.appliedSeq).isEqualTo(1L)
            for (table in listOf("sync_records", "sync_op_log", "sync_pending_mutations")) {
                val bytes = f.blob("SELECT payload FROM $table WHERE lane = 2")
                assertThat(bytes.decodeToString()).doesNotContain(plaintext)
                assertThat(bytes.size).isGreaterThan(plaintext.encodeToByteArray().size)
            }
            val keyId = SecretId("realtime_sync_aead_wrap_key_v1")
            assertThat(f.secrets.contains(keyId)).isTrue()
            assertThat(SecretCatalog.isBackupEligible(keyId, emptyList())).isFalse()
            val delta = f.store.readDelta(f.fence, SyncLane.SECRET, 0, 1)
            assertThat(delta.entries.single().mutations.single().payload?.decodeToString()).isEqualTo(plaintext)
            assertThat(f.store.state(f.fence, SyncLane.DATA).lastLocalSeq).isEqualTo(2L)
            assertThat(f.store.state(f.fence, SyncLane.SECRET).lastLocalSeq).isEqualTo(1L)
            val wrapped = f.blob("SELECT payload FROM sync_records WHERE lane = 2")
            val assigned = secret.copy(version = receipt.version)
            expectSyncFailure<GeneralSecurityException> { f.aead.decrypt(assigned.copy(recordKey = "篡改"), wrapped) }
            wrapped[wrapped.lastIndex] = (wrapped.last().toInt() xor 1).toByte()
            expectSyncFailure<GeneralSecurityException> { f.aead.decrypt(assigned, wrapped) }
        }
    }

    @Test
    fun `同一事件逆序到达依旧收敛且墓碑防止旧记录复活`(): Unit = runBlocking {
        Fixture().use { left ->
            Fixture().use { right ->
                left.ready()
                right.ready()
                val earlier = mutation("记录", 5, "旧记录", writer = DeviceId("1".repeat(64)))
                val newer = mutation("记录", 5, "胜出记录", writer = DeviceId("2".repeat(64)))
                left.apply(1, earlier)
                left.apply(2, newer)
                right.apply(1, newer)
                right.apply(2, earlier)
                assertThat(left.record("记录")).isEqualTo("胜出记录")
                assertThat(right.record("记录")).isEqualTo("胜出记录")
                assertThat(right.store.state(right.fence, SyncLane.DATA).lastLocalSeq).isEqualTo(1L)
                val deleted = newer.copy(version = newer.version.copy(writerSeq = 6), payload = null, deletedAtMs = 8)
                left.apply(3, deleted)
                left.apply(4, newer)
                assertThat(left.record("记录")).isNull()
                assertThat(left.count("SELECT COUNT(*) FROM sync_tombstones")).isEqualTo(1)
                assertThat(left.store.state(left.fence, SyncLane.DATA).lastLocalSeq).isEqualTo(3L)
                assertThat(left.commit(mutation("其他", 0)).version.lamport).isEqualTo(6L)
            }
        }
    }

    @Test
    fun `缺依赖持久暂存并由依赖唤醒且记录投影状态`(): Unit = runBlocking {
        val key = RoomSyncOpLogStore.dependencyKey(SyncDomain.SESSION, "根", "字段")
        Fixture(applier(SyncDomain.MESSAGE) { tx, m ->
            assertThat((tx as RoomSyncWriteTx).database.realtimeSyncDao()).isNotNull()
            if (m.dependencyKey != null && record(tx.database as InfinityDatabase, "根") == null) MergeResult.DEFERRED_PENDING_DEPENDENCY
            else MergeResult.MERGED
        }).use { f ->
            f.ready()
            val child = mutation("子", 2, "后继", domain = SyncDomain.MESSAGE).copy(dependencyKey = key)
            assertThat(f.apply(1, child).appliedSeq).isEqualTo(1L)
            assertThat(f.count("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(1)
            assertThat(f.count("SELECT COUNT(*) FROM sync_op_log")).isEqualTo(0)
            f.apply(2, mutation("根", 1, "前驱"))
            assertThat(f.record("子")).isEqualTo("后继")
            assertThat(f.count("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
            val forwarded = f.store.readDelta(f.fence, SyncLane.DATA, 0, 100_000)
            assertThat(forwarded.entries.map { it.mutations.single().entityId }).containsExactly("根", "子").inOrder()
            assertThat(forwarded.entries.last().mutations.single().version).isEqualTo(child.version)
            assertThat(f.count("SELECT projection_state FROM sync_records WHERE entity_id = '子'"))
                .isEqualTo(RoomSyncOpLogStore.PENDING_PROJECTION)
        }
    }

    @Test
    fun `重复帧幂等且缺口回滚已处理前缀和领域写入`(): Unit = runBlocking {
        Fixture(applier(SyncDomain.SESSION) { tx, m ->
            (tx as RoomSyncWriteTx).database.realtimeSyncDao().putWorkspaceBinding(
                SessionLocalWorkspaceBindingEntity(m.entityId, null, "测试绑定", 100),
            )
            MergeResult.MERGED
        }).use { f ->
            f.ready()
            val first = DeltaEntry(1, listOf(mutation("第一条", 1)))
            val gap = DeltaEntry(3, listOf(mutation("第三条", 3)))
            val error = expectSyncFailure<DeltaGapException> {
                f.store.applyDelta(f.fence, DeltaBatch("远端纪元", SyncLane.DATA, listOf(first, gap)))
            }
            assertThat(error.expectedNext).isEqualTo(2L)
            assertThat(f.record("第一条")).isNull()
            assertThat(f.database.realtimeSyncDao().workspaceBinding("第一条")).isNull()
            assertThat(f.store.state(f.fence, SyncLane.DATA).appliedSeq).isEqualTo(0L)
            f.apply(1, first.mutations.single())
            f.apply(1, first.mutations.single())
            assertThat(f.store.state(f.fence, SyncLane.DATA).lastLocalSeq).isEqualTo(1L)
            expectSyncFailure<BaselineRequiredException> {
                f.store.applyDelta(f.fence, DeltaBatch("新远端纪元", SyncLane.DATA, listOf(first)))
            }
            assertThat(f.store.state(f.fence, SyncLane.DATA).remoteEpoch).isEqualTo("远端纪元")
        }
    }

    @Test
    fun `日志裁剪保留活跃游标并使落后的暂停对端回退到基准`(): Unit = runBlocking {
        Fixture().use { f ->
            f.ready()
            val receipts = (1..4).map { f.commit(mutation("记录$it", 0)) }
            f.store.recordAck(f.fence, DurableAck(receipts.first().replicaEpoch, SyncLane.DATA, 2))
            f.store.recordAck(f.fence, DurableAck(receipts.first().replicaEpoch, SyncLane.DATA, 1))
            assertThat(f.store.compactLog(SyncLane.DATA, 1)).isEqualTo(2L)
            assertThat(f.store.state(f.fence, SyncLane.DATA).ackedSeq).isEqualTo(2L)
            expectSyncFailure<BaselineRequiredException> { f.store.readDelta(f.fence, SyncLane.DATA, 1, 1000) }
            val paused = f.trust.transition(f.fence.deviceId, f.fence.trustGeneration, TrustEvent.Pause)
            assertThat(f.store.compactLog(SyncLane.DATA, 1)).isEqualTo(3L)
            val resumed = f.trust.transition(paused.deviceId, paused.trustGeneration, TrustEvent.Resume)
            f.fence = f.fence.copy(trustGeneration = resumed.trustGeneration)
            assertThat(f.store.state(f.fence, SyncLane.DATA).prunedThrough).isEqualTo(3L)
            assertThat(f.store.readDelta(f.fence, SyncLane.DATA, 3, 1).entries.single().seq).isEqualTo(4L)
            f.store.openBaseline(f.fence, SyncLane.DATA).use { baseline -> assertThat(baseline.baseSeq).isEqualTo(4L) }
        }
    }

    @Test
    fun `整库恢复钩子轮换纪元并清理旧投影，失效批次无法完成播种`(): Unit = runBlocking {
        Fixture().use { f ->
            f.ready()
            f.apply(1, mutation("旧端", 7))
            val old = f.commit(mutation("旧本机", 0))
            f.database.realtimeSyncDao().putWorkspaceBinding(SessionLocalWorkspaceBindingEntity("旧本机", null, "测试目录", 1))
            f.database.runInDatabaseTransaction { f.database.rotateRealtimeReplicaAfterRestoreInTx() }
            val state = f.store.ensureInitialized()
            assertThat(state.replicaEpoch).isNotEqualTo(old.replicaEpoch)
            assertThat(state.lamport).isEqualTo(old.version.lamport)
            assertThat(state.writerSeq).isEqualTo(old.version.writerSeq)
            assertThat(state.seedState).isEqualTo(RoomSyncOpLogStore.SEED_NOT_STARTED)
            assertThat(f.count("SELECT COUNT(*) FROM sync_op_log")).isEqualTo(0)
            assertThat(f.count("SELECT COUNT(*) FROM sync_peer_cursors")).isEqualTo(0)
            assertThat(f.count("SELECT COUNT(*) FROM sync_records")).isEqualTo(0)
            assertThat(f.database.realtimeSyncDao().workspaceBinding("旧本机")).isNull()
            assertThat(f.trust.find(f.fence.deviceId)?.state).isEqualTo(PeerTrustState.ACTIVE)
            expectSyncFailure<BaselineRequiredException> { f.store.runSeedingBatch(old.replicaEpoch, emptyList()) }
            f.store.seedExistingRecords { emptyList() }
            assertThat(f.commit(mutation("恢复后", 0)).seq).isEqualTo(1L)
            assertThat(f.store.rotateReplicaEpoch()).isNotEqualTo(state.replicaEpoch)
        }
    }

    @Test
    fun `基准固定快照且接收端保留更高本机版本随后衔接增量`(): Unit = runBlocking {
        Fixture().use { sender ->
            Fixture().use { receiver ->
                sender.ready()
                receiver.ready()
                sender.commit(mutation("共同", 0, "发送端"))
                sender.database.realtimeSyncDao().putCasRef(
                    SyncCasRefEntity(SyncDomain.CAS_MANIFEST.code, "目录", "资料.txt", "b".repeat(64), 10),
                )
                sender.store.openBaseline(sender.fence, SyncLane.DATA).use { source ->
                    sender.commit(mutation("快照后", 0, "后续写入"))
                    receiver.commit(mutation("共同", 0, "本机初版"))
                    receiver.commit(mutation("共同", 0, "本机新版"))
                    val incoming = baselineFrom(source)
                    val ack = receiver.store.applyBaseline(receiver.fence, incoming)
                    assertThat(ack.appliedSeq).isEqualTo(1L)
                    assertThat(receiver.record("共同")).isEqualTo("本机新版")
                    assertThat(receiver.record("快照后")).isNull()
                    assertThat(receiver.database.realtimeSyncDao().casObject("b".repeat(64))?.state).isEqualTo(0)
                    val delta = sender.store.readDelta(sender.fence, SyncLane.DATA, ack.appliedSeq, 100_000)
                    receiver.store.applyDelta(receiver.fence, delta)
                    assertThat(receiver.record("快照后")).isEqualTo("后续写入")
                }
            }
        }
    }

    @Test
    fun `基准传输摘要或长度错误回滚记录与确认，完整基准可重试`(): Unit = runBlocking {
        Fixture().use { sender ->
            Fixture().use { receiver ->
                sender.ready()
                receiver.ready()
                sender.commit(mutation("基准记录", 0))
                sender.store.openBaseline(sender.fence, SyncLane.DATA).use { source ->
                    val incoming = baselineFrom(source)
                    val bytes = incoming.inputStream.readBytes()
                    expectSyncFailure<IOException> {
                        receiver.store.applyBaseline(receiver.fence, incoming.copy(sha256 = ByteArray(32), inputStream = ByteArrayInputStream(bytes)))
                    }
                    expectSyncFailure<IOException> {
                        receiver.store.applyBaseline(receiver.fence, incoming.copy(inputStream = ByteArrayInputStream(bytes.copyOf(bytes.size - 1))))
                    }
                    assertThat(receiver.record("基准记录")).isNull()
                    assertThat(receiver.store.state(receiver.fence, SyncLane.DATA).appliedSeq).isEqualTo(0L)
                    val ack = receiver.store.applyBaseline(receiver.fence, incoming.copy(inputStream = ByteArrayInputStream(bytes)))
                    assertThat(ack.appliedSeq).isEqualTo(1L)
                    assertThat(receiver.record("基准记录")).isNotNull()
                }
            }
        }
    }

    @Test
    fun `凭据基准分块越过游标窗口并在接收端重新包装`(): Unit = runBlocking {
        Fixture().use { sender ->
            Fixture().use { receiver ->
                sender.ready()
                receiver.ready()
                val payload = ByteArray(3 * 1024 * 1024) { (it % 251).toByte() }
                sender.commit(mutation("大凭据", 0, lane = SyncLane.SECRET).copy(payload = payload))
                sender.store.openBaseline(sender.fence, SyncLane.SECRET).use { source ->
                    val baseline = baselineFrom(source)
                    assertThat(receiver.store.applyBaseline(receiver.fence, baseline).appliedSeq).isEqualTo(1L)
                }
                val copy = receiver.store.readDelta(receiver.fence, SyncLane.SECRET, 0, 1)
                    .entries.single().mutations.single().payload
                assertThat(copy.contentEquals(payload)).isTrue()
                assertThat(receiver.secrets.contains(SecretId("realtime_sync_aead_wrap_key_v1"))).isTrue()
            }
        }
    }

    @Test
    fun `凭据开关和在途连接代次变化阻止提交与确认`(): Unit = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        Fixture(applier(SyncDomain.CREDENTIALS) { _, _ ->
            entered.complete(Unit)
            release.await()
            MergeResult.MERGED
        }).use { f ->
            f.ready()
            val secret = mutation("在途", 8, lane = SyncLane.SECRET)
            val applying = async { expectSyncFailure<IllegalStateException> { f.apply(1, secret) } }
            entered.await()
            f.connection.incrementAndGet()
            release.complete(Unit)
            applying.await()
            f.fence = f.fence.copy(connectionGeneration = f.connection.get())
            assertThat(f.store.state(f.fence, SyncLane.SECRET).appliedSeq).isEqualTo(0L)
            assertThat(f.count("SELECT COUNT(*) FROM sync_records WHERE lane = 2")).isEqualTo(0)
            f.trust.setGlobalSecretsEnabled(false)
            expectSyncFailure<SyncPolicyBlockedException> { f.apply(1, secret) }
            expectSyncFailure<SyncPolicyBlockedException> { f.store.readDelta(f.fence, SyncLane.SECRET, 0, 100) }
            expectSyncFailure<SyncPolicyBlockedException> { f.store.openBaseline(f.fence, SyncLane.SECRET).close() }
            assertThat(f.store.state(f.fence, SyncLane.DATA).enabled).isTrue()
            f.trust.setGlobalSecretsEnabled(true)
            val disabled = f.trust.transition(f.fence.deviceId, f.fence.trustGeneration, TrustEvent.SetPeerSecretsEnabled(false))
            f.fence = f.fence.copy(trustGeneration = disabled.trustGeneration)
            expectSyncFailure<SyncPolicyBlockedException> { f.apply(1, secret) }
            val active = f.trust.transition(f.fence.deviceId, f.fence.trustGeneration, TrustEvent.SetPeerSecretsEnabled(true))
            f.fence = f.fence.copy(trustGeneration = active.trustGeneration)
            assertThat(f.apply(1, secret).appliedSeq).isEqualTo(1L)
        }
    }

    private class Fixture(vararg appliers: DomainApplier) : AutoCloseable {
        val database = realtimeTestDatabase()
        val connection = AtomicLong(1)
        val secrets = MemoryRealtimeSecrets()
        val aead = SecretPayloadAead(secrets)
        private val current: (PeerFence) -> Boolean = { it.connectionGeneration == connection.get() }
        val trust = RoomPeerTrustStore(database, RealtimeIdentityManager(secrets), { 100L }, current)
        val store = RoomSyncOpLogStore(
            database = database,
            peerTrust = trust,
            secretAead = aead,
            appliers = appliers.associateBy { it.domain },
            isCurrentConnection = current,
            clockMillis = { 100L },
            outboundNormalizer = DeckOutboundMutationNormalizer,
        )
        lateinit var fence: PeerFence

        suspend fun connect() {
            val peer = trust.activateTestPeer(DeviceId("a".repeat(64)))
            fence = PeerFence(peer.deviceId, peer.trustGeneration, connection.get())
        }

        suspend fun ready() {
            connect()
            store.seedExistingRecords { emptyList() }
        }

        suspend fun commit(mutation: Mutation) = store.commitLocal(LocalMutationBatch(mutation.lane, mutation.domain, listOf(mutation)))
        suspend fun apply(seq: Long, mutation: Mutation) =
            store.applyDelta(fence, DeltaBatch("远端纪元", mutation.lane, listOf(DeltaEntry(seq, listOf(mutation)))))

        suspend fun record(id: String) = database.runInDatabaseTransaction { record(database, id) }
        fun count(sql: String) = database.openHelper.readableDatabase.query(sql).use {
            check(it.moveToFirst()) { "测试查询缺少结果" }
            it.getInt(0)
        }

        fun blob(sql: String): ByteArray = database.openHelper.readableDatabase.query(sql).use {
            check(it.moveToFirst()) { "测试查询缺少密文记录" }
            it.getBlob(0)
        }

        override fun close() = database.close()
    }

    private companion object {
        fun legacyBody(mutation: Mutation): ByteArray = ByteArrayOutputStream().let { bytes ->
            DataOutputStream(bytes).use { it.writeMutationBody(mutation) }
            bytes.toByteArray()
        }

        fun legacyFrame(seq: Long, mutations: List<Mutation>): SyncOpLogEntity {
            val first = mutations.first()
            val bytes = ByteArrayOutputStream()
            DataOutputStream(bytes).use { wire ->
                wire.writeInt(mutations.size)
                for (mutation in mutations) {
                    wire.writeInt(mutation.domain.code)
                    wire.writeSyncText(mutation.entityId)
                    wire.writeSyncText(mutation.recordKey)
                    wire.writeSyncVersion(mutation.version)
                    wire.writeSyncBytes(legacyBody(mutation), 100_000)
                }
            }
            return SyncOpLogEntity(first.lane.code, seq, first.version.writerId.value, first.version.writerSeq,
                first.version.lamport, first.domain.code, bytes.toByteArray(), 100)
        }

        fun mutation(
            id: String,
            lamport: Long,
            payload: String = "测试载荷",
            lane: SyncLane = SyncLane.DATA,
            domain: SyncDomain = if (lane == SyncLane.DATA) SyncDomain.SESSION else SyncDomain.CREDENTIALS,
            writer: DeviceId = DeviceId("e".repeat(64)),
        ) = Mutation(lane, domain, id, "字段", LamportVersion(lamport, writer, lamport), payload.encodeToByteArray())

        suspend fun record(database: InfinityDatabase, id: String): String? = database.withReadSql(
            "SELECT payload FROM sync_records WHERE lane = 1 AND entity_id = ?", arrayOf(id),
        ) { row -> if (row.step()) row.getBlob(0).decodeToString() else null }

        fun applier(domain: SyncDomain, body: suspend (SyncWriteTx, Mutation) -> MergeResult) = object : DomainApplier {
            override val domain = domain
            override fun validate(mutation: Mutation) = Unit
            override suspend fun merge(tx: SyncWriteTx, mutation: Mutation) = body(tx, mutation)
        }

        fun baselineFrom(source: BaselineSource): VerifiedBaseline {
            val bytes = source.inputStream.readBytes()
            return VerifiedBaseline(
                source.replicaEpoch, source.lane, source.baseSeq,
                MessageDigest.getInstance("SHA-256").digest(bytes), ByteArrayInputStream(bytes),
            )
        }
    }
}
