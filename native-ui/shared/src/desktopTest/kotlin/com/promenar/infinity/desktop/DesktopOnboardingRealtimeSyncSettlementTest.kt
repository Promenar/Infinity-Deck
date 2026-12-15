package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.sync.realtime.DeltaBatch
import com.promenar.infinity.data.sync.realtime.DeltaEntry
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.PairingId
import com.promenar.infinity.data.sync.realtime.PeerFence
import com.promenar.infinity.data.sync.realtime.SettingsRemoteSyncBridge
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.TrustEvent
import com.promenar.infinity.data.sync.realtime.domain.RealtimeSyncDomainRegistry
import com.promenar.infinity.data.sync.realtime.domain.preferencePayload
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.onboarding.OnboardingState
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import java.io.File
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopOnboardingRealtimeSyncSettlementTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun `远端提供商投影落盘并发出同步域后推进桌面引导`() = runBlocking<Unit> {
        assertRemoteSettingsSettlement(
            namespace = "provider",
            key = "protocol_id",
            value = ProtocolType.OpenAI_ChatCompletions.persistedId,
            expectedStep = OnboardingStep.COMPLETED,
        )
    }

    @Test
    fun `已配对的空设备仅同步普通设置时保留桌面引导`() = runBlocking<Unit> {
        assertRemoteSettingsSettlement(
            namespace = "settings",
            key = "user_name",
            value = "测试用户",
            expectedStep = OnboardingStep.PROVIDER,
        )
    }

    private suspend fun assertRemoteSettingsSettlement(
        namespace: String,
        key: String,
        value: String,
        expectedStep: OnboardingStep,
    ) = withTimeout(10_000) {
        val preferences = DesktopKeyValueStoreFactory(directory.resolve("prefs"))
        val secrets = InMemoryEphemeralSecretStore()
        val store = OnboardingStateStore(preferences)
        assertTrue(store.selectLanguage("en"))
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val database = handle.database
            ProviderManager.create(preferences, secrets).use { providers ->
                val registry = RealtimeSyncDomainRegistry(database, preferences, secrets)
                registry.attachSettingsRemoteSyncBridge(SettingsRemoteSyncBridge(providers))
                val trust = RoomPeerTrustStore(database, RealtimeIdentityManager(secrets), { 100L }) { true }
                val fence = activatePeer(trust)
                val raw = registry.createOpLogStore(trust, { it == fence }) { 100L }
                registry.seeder(raw, trust.identity().deviceId).seedExistingRecords()
                val receiving = registry.withProjection(raw)
                val mutation = Mutation(
                    SyncLane.DATA, SyncDomain.SETTINGS, namespace, key,
                    LamportVersion(500, fence.deviceId, 500), preferencePayload(value),
                )
                val remoteAppliedDomains = flow {
                    receiving.applyDelta(
                        fence, DeltaBatch("desktop-test", SyncLane.DATA, listOf(DeltaEntry(1, listOf(mutation)))),
                    )
                    assertEquals(value, preferences.open("infinity_$namespace").getString(key, null))
                    emit(emptySet<SyncDomain>())
                    assertEquals(OnboardingStep.PROVIDER, store.state.value.step)
                    emit(setOf(SyncDomain.SETTINGS))
                }

                collectDesktopOnboardingRealtimeSync(remoteAppliedDomains, store, database, providers)

                val expected = OnboardingState(step = expectedStep, languageCode = "en")
                assertEquals(expected, store.state.value)
                assertEquals(expected, OnboardingStateStore(preferences).state.value)
            }
        }
    }

    private suspend fun activatePeer(trust: RoomPeerTrustStore): PeerFence {
        val peer = DeviceId("a".repeat(64))
        val pairing = PairingId("desktop-test-pairing")
        val spki = ByteArray(32) { 7 }
        val transcript = ByteArray(32) { 9 }
        val pending = trust.transition(peer, 0, TrustEvent.StartSas(pairing, spki, transcript, 1000, "测试对端", "桌面"))
        val confirmed = trust.transition(
            peer, pending.trustGeneration, TrustEvent.ConfirmLocal(pairing, spki, transcript, 1000, "测试对端", "桌面"),
        )
        val prepared = trust.transition(peer, confirmed.trustGeneration, TrustEvent.MarkPrepared(pairing, transcript))
        val active = trust.transition(peer, prepared.trustGeneration, TrustEvent.Activate(pairing))
        return PeerFence(peer, active.trustGeneration, 1)
    }
}
