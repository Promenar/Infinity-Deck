package com.promenar.infinity.data.sync.realtime

import androidx.test.core.app.ApplicationProvider
import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.store.SyncPeerCursorEntity
import com.promenar.infinity.data.sync.realtime.store.SyncPolicyBlockedException
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RoomPeerTrustStoreTest {
    private val database = realtimeTestDatabase()
    private val device = DeviceId("a".repeat(64))
    private var now = 100L
    private var connection = 1L
    private val store = RoomPeerTrustStore(database, RealtimeIdentityManager(MemoryRealtimeSecrets()), { now }) {
        it.connectionGeneration == connection
    }

    @After
    fun close() = database.close()

    @Test
    fun `完整状态机校验代次与摘要并保留激活重放信息`(): Unit = runBlocking {
        val pending = store.transition(device, 0, testSas)
        assertThat(pending.state).isEqualTo(PeerTrustState.SAS_PENDING)
        expectSyncFailure<IllegalStateException> { store.transition(device, 0, TrustEvent.Revoke) }
        expectSyncFailure<IllegalStateException> { store.transition(device, pending.trustGeneration, TrustEvent.Activate(testSas.pairId)) }
        expectSyncFailure<IllegalStateException> {
            store.transition(device, pending.trustGeneration, testConfirm.copy(transcriptHash = ByteArray(32)))
        }
        val confirmed = store.transition(device, pending.trustGeneration, testConfirm)
        assertThat(confirmed.state).isEqualTo(PeerTrustState.LOCAL_CONFIRMED)
        val prepared = store.transition(device, confirmed.trustGeneration, TrustEvent.MarkPrepared(testSas.pairId, testSas.transcriptHash))
        assertThat(prepared.state).isEqualTo(PeerTrustState.PREPARED)
        val active = store.transition(device, prepared.trustGeneration, TrustEvent.Activate(testSas.pairId))
        val observed = store.peers.first().single()
        assertThat(observed.state).isEqualTo(PeerTrustState.ACTIVE)
        assertThat(observed.pairId).isEqualTo(testSas.pairId)
        assertThat(observed.spkiSha256.contentEquals(testSas.peerSpki)).isTrue()
        assertThat(observed.transcriptHash.contentEquals(testSas.transcriptHash)).isTrue()
        assertThat(observed.pairExpiresAtMs).isEqualTo(testSas.expiresAtMs)
        val updated = store.transition(device, active.trustGeneration, TrustEvent.UpdateMetadata("新名称", "macOS"))
        assertThat(updated.displayName).isEqualTo("新名称")
        assertThat(updated.platform).isEqualTo("macOS")
        now = testSas.expiresAtMs
        val cleared = store.transition(device, updated.trustGeneration, TrustEvent.ClearExpiredPending(testSas.pairId))
        assertThat(cleared.state).isEqualTo(PeerTrustState.ACTIVE)
        assertThat(cleared.pairId).isNull()
        assertThat(cleared.transcriptHash).isNull()
        assertThat(cleared.pairExpiresAtMs).isNull()
        assertThat(cleared.spkiSha256.contentEquals(testSas.peerSpki)).isTrue()
    }

    @Test
    fun `暂停恢复撤销隔离旧连接且仅撤销清理游标`(): Unit = runBlocking {
        val active = store.activateTestPeer(device)
        val cursor = SyncPeerCursorEntity(device.value, SyncLane.DATA.code, localEpoch = "本纪元", ackedSeq = 3, updatedAtMs = now)
        database.realtimeSyncDao().putCursor(cursor)
        val fence = PeerFence(device, active.trustGeneration, connection)
        assertThat(valid(fence).state).isEqualTo(PeerTrustState.ACTIVE)
        val paused = store.transition(device, active.trustGeneration, TrustEvent.Pause)
        assertThat(paused.trustGeneration).isGreaterThan(active.trustGeneration)
        expectSyncFailure<IllegalStateException> { valid(fence) }
        now = testSas.expiresAtMs
        val cleared = store.transition(device, paused.trustGeneration, TrustEvent.ClearExpiredPending(testSas.pairId))
        assertThat(cleared.state).isEqualTo(PeerTrustState.PAUSED)
        assertThat(database.realtimeSyncDao().cursor(device.value, SyncLane.DATA.code)).isEqualTo(cursor)
        val resumed = store.transition(device, cleared.trustGeneration, TrustEvent.Resume)
        assertThat(resumed.trustGeneration).isGreaterThan(cleared.trustGeneration)
        expectSyncFailure<IllegalStateException> { valid(fence.copy(trustGeneration = resumed.trustGeneration, connectionGeneration = 0)) }
        assertThat(valid(fence.copy(trustGeneration = resumed.trustGeneration)).state).isEqualTo(PeerTrustState.ACTIVE)
        val revoked = store.transition(device, resumed.trustGeneration, TrustEvent.Revoke)
        assertThat(revoked.trustGeneration).isGreaterThan(resumed.trustGeneration)
        assertThat(database.realtimeSyncDao().cursor(device.value, SyncLane.DATA.code)).isNull()
        expectSyncFailure<IllegalStateException> { valid(fence.copy(trustGeneration = revoked.trustGeneration)) }
    }

    @Test
    fun `凭据流要求本机和对端同时开启并推进策略代次`(): Unit = runBlocking {
        val active = store.activateTestPeer(device)
        val fence = PeerFence(device, active.trustGeneration, connection)
        store.setGlobalSecretsEnabled(true)
        assertThat(valid(fence, true).syncSecretsEnabled).isTrue()
        val initial = checkNotNull(database.realtimeSyncDao().replicaState())
        store.setGlobalSecretsEnabled(false)
        assertThat(database.realtimeSyncDao().replicaState()?.policyEpoch).isEqualTo(initial.policyEpoch + 1)
        expectSyncFailure<SyncPolicyBlockedException> { valid(fence, true) }
        assertThat(valid(fence).state).isEqualTo(PeerTrustState.ACTIVE)
        val disabledPeer = store.transition(device, active.trustGeneration, TrustEvent.SetPeerSecretsEnabled(false))
        val next = fence.copy(trustGeneration = disabledPeer.trustGeneration)
        store.setGlobalSecretsEnabled(true)
        expectSyncFailure<SyncPolicyBlockedException> { valid(next, true) }
        assertThat(valid(next).syncSecretsEnabled).isFalse()
        val enabledPeer = store.transition(device, disabledPeer.trustGeneration, TrustEvent.SetPeerSecretsEnabled(true))
        assertThat(valid(next.copy(trustGeneration = enabledPeer.trustGeneration), true).syncSecretsEnabled).isTrue()
    }

    @Test
    fun `过期候选回到发现状态且可以重新配对`(): Unit = runBlocking {
        val pending = store.transition(device, 0, testSas)
        now = testSas.expiresAtMs
        expectSyncFailure<IllegalStateException> { store.transition(device, pending.trustGeneration, testConfirm) }
        val cleared = store.transition(device, pending.trustGeneration, TrustEvent.ClearExpiredPending(testSas.pairId))
        assertThat(cleared.state).isEqualTo(PeerTrustState.DISCOVERED)
        assertThat(cleared.pairId).isNull()
        val restarted = store.transition(device, cleared.trustGeneration, testSas.copy(expiresAtMs = now + 100))
        assertThat(restarted.state).isEqualTo(PeerTrustState.SAS_PENDING)
    }

    private suspend fun valid(fence: PeerFence, secret: Boolean = false) =
        database.runInDatabaseTransaction { store.requireValidFenceInTx(fence, secret) }
}

internal fun realtimeTestDatabase() = Room.inMemoryDatabaseBuilder(
    ApplicationProvider.getApplicationContext(), InfinityDatabase::class.java,
).allowMainThreadQueries().build()

private val testSas = TrustEvent.StartSas(PairingId("测试配对"), ByteArray(32) { 7 }, ByteArray(32) { 9 }, 1000, "测试对端", "Android")
private val testConfirm = TrustEvent.ConfirmLocal(testSas.pairId, testSas.peerSpki, testSas.transcriptHash, 1000, "测试对端", "Android")

internal suspend fun RoomPeerTrustStore.activateTestPeer(device: DeviceId): PeerTrust {
    val pending = transition(device, 0, testSas)
    val confirmed = transition(device, pending.trustGeneration, testConfirm)
    val prepared = transition(device, confirmed.trustGeneration, TrustEvent.MarkPrepared(testSas.pairId, testSas.transcriptHash))
    return transition(device, prepared.trustGeneration, TrustEvent.Activate(testSas.pairId))
}

internal suspend inline fun <reified T : Throwable> expectSyncFailure(noinline action: suspend () -> Unit): T {
    val failure = runCatching { action() }.exceptionOrNull()
    if (failure is T) return failure
    throw AssertionError("预期异常类型 ${T::class.simpleName}，实际为 $failure", failure)
}
