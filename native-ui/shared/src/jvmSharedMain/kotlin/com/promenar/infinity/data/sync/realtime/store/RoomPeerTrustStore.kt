package com.promenar.infinity.data.sync.realtime.store

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.PairingId
import com.promenar.infinity.data.sync.realtime.PeerFence
import com.promenar.infinity.data.sync.realtime.PeerTrust
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.PeerTrustStore
import com.promenar.infinity.data.sync.realtime.TrustEvent
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException

class SyncPolicyBlockedException : IOException("对端或本机已关闭凭据同步")

class RoomPeerTrustStore(
    private val database: InfinityDatabase,
    private val identityManager: RealtimeIdentityManager,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val isCurrentConnection: (PeerFence) -> Boolean = { false },
) : PeerTrustStore {
    private val dao = database.realtimeSyncDao()
    override val peers: Flow<List<PeerTrust>> = dao.observePairedPeers().map { rows -> rows.map { it.toPeerTrust() } }

    override suspend fun identity() = identityManager.loadOrCreate()

    override suspend fun find(deviceId: DeviceId): PeerTrust? = dao.pairedPeer(deviceId.value)?.toPeerTrust()

    override suspend fun transition(deviceId: DeviceId, expectedGeneration: Long, event: TrustEvent): PeerTrust =
        database.runInDatabaseTransaction {
            val current = dao.pairedPeer(deviceId.value)
            check((current?.trustGeneration ?: 0L) == expectedGeneration) { "对端信任代次冲突" }
            val now = clockMillis()
            val updated = when (event) {
                is TrustEvent.StartSas -> {
                    check(current == null || current.state == PeerTrustState.DISCOVERED.code ||
                        current.state == PeerTrustState.REVOKED.code) { "当前状态不能开始配对" }
                    check(event.expiresAtMs > now) { "配对窗口已过期" }
                    require(event.peerSpki.size == 32 && event.transcriptHash.size == 32) { "配对摘要长度无效" }
                    SyncPairedPeerEntity(
                        deviceId.value, event.peerSpki.copyOf(), PeerTrustState.SAS_PENDING.code, expectedGeneration,
                        event.pairId.value, event.transcriptHash.copyOf(), event.expiresAtMs, event.displayName,
                        event.platform, updatedAtMs = now,
                    )
                }
                else -> applyEvent(checkNotNull(current) { "对端信任记录不存在" }, event, now)
            }.copy(trustGeneration = nextSyncCounter(expectedGeneration), updatedAtMs = now)
            dao.putPairedPeer(updated)
            if (event == TrustEvent.Revoke) dao.deleteCursors(deviceId.value)
            updated.toPeerTrust()
        }

    private fun applyEvent(row: SyncPairedPeerEntity, event: TrustEvent, now: Long): SyncPairedPeerEntity =
        when (event) {
            is TrustEvent.StartSas -> error("开始配对事件必须先建立候选")
            is TrustEvent.ConfirmLocal -> {
                requirePair(row, PeerTrustState.SAS_PENDING, event.pairId, now)
                check(row.spkiSha256.contentEquals(event.peerSpki) &&
                    row.transcriptHash.contentEquals(event.transcriptHash) &&
                    row.pairExpiresAtMs == event.expiresAtMs) { "配对确认与候选不一致" }
                row.copy(state = PeerTrustState.LOCAL_CONFIRMED.code, displayName = event.displayName, platform = event.platform)
            }
            is TrustEvent.MarkPrepared -> {
                requirePair(row, PeerTrustState.LOCAL_CONFIRMED, event.pairId, now)
                check(row.transcriptHash.contentEquals(event.transcriptHash)) { "配对准备摘要不一致" }
                row.copy(state = PeerTrustState.PREPARED.code)
            }
            is TrustEvent.Activate -> {
                requirePair(row, PeerTrustState.PREPARED, event.pairId, now)
                row.copy(state = PeerTrustState.ACTIVE.code)
            }
            TrustEvent.Pause -> {
                check(row.state == PeerTrustState.ACTIVE.code) { "只可暂停活跃对端" }
                row.copy(state = PeerTrustState.PAUSED.code)
            }
            TrustEvent.Resume -> {
                check(row.state == PeerTrustState.PAUSED.code) { "只可恢复已暂停对端" }
                row.copy(state = PeerTrustState.ACTIVE.code)
            }
            TrustEvent.Revoke -> row.withoutReplayData(PeerTrustState.REVOKED.code)
            is TrustEvent.UpdateMetadata -> row.copy(displayName = event.displayName, platform = event.platform)
            is TrustEvent.SetPeerSecretsEnabled -> row.copy(syncSecretsEnabled = event.enabled)
            is TrustEvent.ClearExpiredPending -> {
                check(row.pairId == event.pairId.value) { "待清理配对标识不匹配" }
                val state = when (row.state) {
                    PeerTrustState.SAS_PENDING.code, PeerTrustState.LOCAL_CONFIRMED.code, PeerTrustState.PREPARED.code ->
                        PeerTrustState.DISCOVERED.code
                    else -> row.state
                }
                row.withoutReplayData(state)
            }
        }

    private fun requirePair(row: SyncPairedPeerEntity, state: PeerTrustState, pairId: PairingId, now: Long) {
        check(row.state == state.code && row.pairId == pairId.value && (row.pairExpiresAtMs ?: 0L) > now) {
            "配对状态、标识或有效期不匹配"
        }
    }

    /** 调用方持有当前 Room 事务，并在提交或交出快照前复核连接代次。 */
    suspend fun requireValidFenceInTx(fence: PeerFence, requireSecretsLane: Boolean = false): PeerTrust =
        requireValidFenceInTx(fence, requireSecretsLane, isCurrentConnection)

    internal suspend fun requireValidFenceInTx(
        fence: PeerFence,
        requireSecretsLane: Boolean,
        currentConnection: (PeerFence) -> Boolean,
    ): PeerTrust {
        val peer = dao.pairedPeer(fence.deviceId.value)
        check(peer != null && peer.state == PeerTrustState.ACTIVE.code && peer.trustGeneration == fence.trustGeneration &&
            currentConnection(fence)) { "对端信任或连接代次已失效" }
        if (requireSecretsLane && (!peer.syncSecretsEnabled || dao.replicaState()?.secretsEnabled != true)) {
            throw SyncPolicyBlockedException()
        }
        return peer.toPeerTrust()
    }

    suspend fun setGlobalSecretsEnabled(enabled: Boolean) {
        database.runInDatabaseTransaction {
            val state = dao.ensureReplicaStateInTx()
            if (state.secretsEnabled != enabled) {
                dao.putReplicaState(state.copy(secretsEnabled = enabled, policyEpoch = nextSyncCounter(state.policyEpoch)))
            }
        }
    }

    private fun SyncPairedPeerEntity.withoutReplayData(nextState: Int) =
        copy(state = nextState, pairId = null, transcriptHash = null, pairExpiresAtMs = null)

    private fun SyncPairedPeerEntity.toPeerTrust() = PeerTrust(
        DeviceId(deviceId), spkiSha256.copyOf(), PeerTrustState.entries.first { it.code == state }, trustGeneration,
        pairId?.let(::PairingId), transcriptHash?.copyOf(), pairExpiresAtMs, displayName, platform, syncSecretsEnabled,
        updatedAtMs,
    )
}
