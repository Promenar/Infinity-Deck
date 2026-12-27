package com.promenar.infinity.data.sync.realtime

import androidx.test.core.app.ApplicationProvider
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import com.promenar.infinity.data.story.storage.StoryTurnCommitEntity
import com.promenar.infinity.data.sync.realtime.domain.RealtimeSyncDomainRegistry
import com.promenar.infinity.data.sync.realtime.domain.ToolIntentKind
import com.promenar.infinity.data.sync.realtime.domain.ToolLedgerIntent
import com.promenar.infinity.data.sync.realtime.domain.ToolLedgerIntentClaimer
import com.promenar.infinity.data.sync.realtime.domain.ToolLedgerKey
import com.promenar.infinity.data.sync.realtime.domain.syncJson
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.store.SyncPairedPeerEntity
import com.promenar.infinity.data.sync.realtime.store.SyncPeerCursorEntity
import com.promenar.infinity.data.sync.realtime.transport.LanSockets
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.platform.KeyValueStoreFactory
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.Proxy
import java.net.Socket
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RealtimeSyncCoordinatorEndToEndTest {
    @Test
    fun `发现配对后双向复制历史与增量并处理分支答复策略文件和撤销`(): Unit = runBlocking {
        val bus = DiscoveryBus()
        Node(11, bus).use { a ->
            Node(12, bus).use { b ->
                val historicalContent = "历史内容".repeat(12_000)
                a.writeConversation("甲历史", historicalContent)
                b.writeConversation("乙历史", "乙端播种")
                a.createStory()
                val seeded = async(start = CoroutineStart.UNDISPATCHED) {
                    b.coordinator.remoteAppliedDomains.firstWithTimeout { SyncDomain.MESSAGE in it }
                }
                a.coordinator.start()
                b.coordinator.start()

                val found = a.coordinator.status.firstWithTimeout { it.nearbyPeers.isNotEmpty() }.nearbyPeers.single()
                confirmBoth(a, b, PairingTarget.DiscoveredPeer(found.serviceInstance, found.path))
                awaitConnected(a, b)
                eventually {
                    b.database.messageDao().getById("甲历史-消息")?.content == historicalContent &&
                        a.database.messageDao().getById("乙历史-消息")?.content == "乙端播种" &&
                        a.diagnostics.any { it["action"] == "基准" && it["lane"] == "DATA" } &&
                        b.diagnostics.any { it["action"] == "基准" && it["lane"] == "DATA" }
                }
                assertTrue(SyncDomain.MESSAGE in seeded.await())

                a.preferences.open("infinity_settings").edit(commit = true) { putString("language", "zh-CN") }
                b.preferences.open("infinity_provider").edit(commit = true) { putBoolean("use_built_in_proxy", true) }
                a.writeConversation("甲增量", "甲端已提交")
                b.writeConversation("乙增量", "乙端已提交")
                a.secrets.put(SecretCatalog.tavilyApiKey, byteArrayOf(5, 4, 3))
                b.secrets.put(SecretCatalog.embeddingApiKey, byteArrayOf(7, 6))
                eventually {
                    a.preferences.open("infinity_provider").getBoolean("use_built_in_proxy") &&
                        b.preferences.open("infinity_settings").getString("language") == "zh-CN" &&
                        a.database.agentDao().getById("乙增量-助手") != null &&
                        b.database.agentDao().getById("甲增量-助手") != null &&
                        a.database.sessionDao().getById("乙增量") != null &&
                        b.database.sessionDao().getById("甲增量") != null &&
                        a.database.messageDao().getById("乙增量-消息")?.content == "乙端已提交" &&
                        b.database.messageDao().getById("甲增量-消息")?.content == "甲端已提交" &&
                        a.secrets.get(SecretCatalog.embeddingApiKey)?.contentEquals(byteArrayOf(7, 6)) == true &&
                        b.secrets.get(SecretCatalog.tavilyApiKey)?.contentEquals(byteArrayOf(5, 4, 3)) == true
                }

                val aId = a.device()
                val bId = b.device()
                eventually { b.database.storyArtifactDao().getTurnCommit("剧场", "父回合") != null }
                a.coordinator.setPeerPaused(bId, true)
                eventually { a.coordinator.status.value.connectedPeerIds.isEmpty() && b.coordinator.status.value.connectedPeerIds.isEmpty() }
                for (node in listOf(a, b)) {
                    assertTrue(node.coordinator.status.value.sendingPeerIds.isEmpty())
                    assertTrue(node.coordinator.status.value.receivingPeerIds.isEmpty())
                }
                a.writeStoryTurn("左分支", "父回合", "{\"分支\":\"左\"}", 30)
                b.writeStoryTurn("右分支", "父回合", "{\"分支\":\"右\"}", 31)
                a.coordinator.setPeerPaused(bId, false)
                awaitConnected(a, b)
                for (node in listOf(a, b)) {
                    eventually {
                        node.database.realtimeSyncDao().storyCommits("剧场", "父回合").map { it.commitId }.toSet() ==
                            setOf("左分支", "右分支") &&
                            node.database.storyArtifactDao().getStateVersion("剧场", "左分支")?.snapshotJson == "{\"分支\":\"左\"}" &&
                            node.database.storyArtifactDao().getStateVersion("剧场", "右分支")?.snapshotJson == "{\"分支\":\"右\"}"
                    }
                }
                assertAnswerRoundTrip(a, b)

                val previousConnection = a.transport.liveReplication().single()
                a.coordinator.setPeerSecretsEnabled(bId, false)
                a.secrets.put(SecretCatalog.tavilyApiKey, byteArrayOf(8, 9))
                a.writeConversation("凭据禁用期", "普通消息继续传输")
                eventually { b.database.messageDao().getById("凭据禁用期-消息") != null }
                assertArrayEquals(byteArrayOf(5, 4, 3), b.secrets.get(SecretCatalog.tavilyApiKey))
                assertFalse(previousConnection.closed.get())
                a.coordinator.setPeerSecretsEnabled(bId, true)
                eventually { b.secrets.get(SecretCatalog.tavilyApiKey)?.contentEquals(byteArrayOf(8, 9)) == true }
                assertFalse(previousConnection.closed.get())
                b.coordinator.setSecretsEnabled(false)
                a.secrets.put(SecretCatalog.tavilyApiKey, byteArrayOf(9, 8))
                a.writeConversation("全局凭据禁用期", "普通消息继续传输")
                eventually { b.database.messageDao().getById("全局凭据禁用期-消息") != null }
                assertArrayEquals(byteArrayOf(8, 9), b.secrets.get(SecretCatalog.tavilyApiKey))
                assertFalse(previousConnection.closed.get())
                b.coordinator.setSecretsEnabled(true)
                eventually { b.secrets.get(SecretCatalog.tavilyApiKey)?.contentEquals(byteArrayOf(9, 8)) == true }

                val content = ByteArray(150_000) { (it % 251).toByte() }
                val source = Files.write(a.root.resolve("本机小对象"), content)
                a.coordinator.ingestSmallObject("甲增量", "目录/示例.bin", source)
                val installed = b.root.resolve("workspaces/甲增量/目录/示例.bin")
                eventually { Files.isRegularFile(installed) }
                assertArrayEquals(content, Files.readAllBytes(installed))

                a.coordinator.setEnabled(false)
                eventually { b.coordinator.status.value.connectedPeerIds.isEmpty() }
                a.coordinator.start()
                assertFalse(a.coordinator.status.value.enabled)
                a.coordinator.setEnabled(true)
                awaitConnected(a, b)
                a.coordinator.syncPeerNow(bId)
                val old = a.transport.liveReplication().single()
                val trustGeneration = checkNotNull(a.trust.find(bId)).trustGeneration
                a.coordinator.revokePeer(bId)
                eventually {
                    a.coordinator.status.value.connectedPeerIds.isEmpty() &&
                        b.coordinator.status.value.connectedPeerIds.isEmpty() &&
                        b.trust.find(aId)?.state == PeerTrustState.REVOKED
                }
                assertTrue(old.closed.get())
                assertTrue(runCatching { old.outputStream.write(1); old.outputStream.flush() }.isFailure)
                expectSyncFailure<IllegalStateException> {
                    a.database.runInDatabaseTransaction {
                        RoomPeerTrustStore(a.database, a.identity, isCurrentConnection = { true })
                            .requireValidFenceInTx(PeerFence(bId, trustGeneration, old.connectionGeneration))
                    }
                }
                assertNotNull(b.database.messageDao().getById("甲增量-消息"))
                assertArrayEquals(content, Files.readAllBytes(installed))
                val diagnosticFields = setOf(
                    "action", "peerPrefix", "lane", "outcome", "lanInterface", "errorCode", "appliedSeq", "pairedCount", "nearbyCount",
                )
                assertTrue((a.diagnostics + b.diagnostics).all { event -> event.keys.all(diagnosticFields::contains) })
            }
        }
    }

    @Test
    fun `无发现广播时二维码配对仍建立复制且另一身份无法再次认领`(): Unit = runBlocking {
        val bus = DiscoveryBus(browseEnabled = false)
        Node(21, bus).use { issuer ->
            Node(22, bus).use { scanner ->
                Node(23, bus).use { another ->
                    issuer.coordinator.start()
                    scanner.coordinator.start()
                    another.coordinator.start()
                    val qr = withTimeout(10_000) {
                        var generated: GeneratedPairingQr? = null
                        while (generated == null) {
                            generated = runCatching { issuer.coordinator.generatePairingQr() }.getOrNull()
                            if (generated == null) delay(20)
                        }
                        generated
                    }
                    assertTrue(qr.qrUri.startsWith("infinitydeck://realtime-pair/v1/"))
                    assertEquals("192.168.77.21", qr.displayEndpoint.substringBefore(':'))
                    assertFalse(qr.toString().contains(qr.qrUri))
                    confirmBoth(scanner, issuer, PairingTarget.QrUri(qr.qrUri))
                    awaitConnected(scanner, issuer)
                    expectSyncFailure<IOException> {
                        withTimeout(10_000) { another.coordinator.beginPairing(PairingTarget.QrUri(qr.qrUri)) }
                    }
                    assertNull(issuer.coordinator.status.value.activePairing)
                    assertNull(another.trust.find(issuer.device())?.takeIf { it.state == PeerTrustState.ACTIVE })
                    assertTrue(issuer.diagnostics.none { entry -> entry.values.any { it.contains(qr.qrUri) } })
                }
            }
        }
    }

    @Test
    fun `手动同步区分禁用未配对暂停和离线设备`(): Unit = runBlocking {
        Node(11, DiscoveryBus()).use { node ->
            val peer = DeviceId("a".repeat(64))
            node.coordinator.start()
            assertEquals(SyncPeerNowResult.Failed("未找到已配对设备"), node.coordinator.syncPeerNow(peer))
            RoomPeerTrustStore(node.database, node.identity, { 100L }).activateTestPeer(peer)
            assertEquals(SyncPeerNowResult.Offline("无连接"), node.coordinator.syncPeerNow(peer))
            assertEquals("无连接", node.coordinator.status.value.lastErrorByPeer[peer])
            node.coordinator.setPeerPaused(peer, true)
            assertEquals(SyncPeerNowResult.Paused, node.coordinator.syncPeerNow(peer))
            node.coordinator.setEnabled(false)
            assertEquals(SyncPeerNowResult.Disabled, node.coordinator.syncPeerNow(peer))
        }
    }

    @Test
    fun `探活唤醒对端捕获并在半开超时后重拨`(): Unit = runBlocking {
        val bus = DiscoveryBus()
        Node(11, bus).use { a ->
            Node(12, bus).use { b ->
                a.coordinator.start()
                b.coordinator.start()
                val found = a.coordinator.status.firstWithTimeout { it.nearbyPeers.isNotEmpty() }.nearbyPeers.single()
                confirmBoth(a, b, PairingTarget.DiscoveredPeer(found.serviceInstance, found.path))
                awaitConnected(a, b)
                val bId = b.device()
                eventually {
                    listOf(a, b).all { node ->
                        setOf("DATA", "SECRET").all { lane ->
                            node.diagnostics.any { it["action"] == "确认" && it["lane"] == lane }
                        }
                    }
                }
                delay(1_800)
                assertEquals(SyncPeerNowResult.AlignedUpToDate, a.coordinator.syncPeerNow(bId))
                delay(450)
                val aId = a.device()
                val received = async(start = CoroutineStart.UNDISPATCHED) {
                    a.coordinator.status.firstWithTimeout { bId in it.receivingPeerIds }
                }
                val sent = async(start = CoroutineStart.UNDISPATCHED) {
                    b.coordinator.status.firstWithTimeout { aId in it.sendingPeerIds }
                }
                val applied = async(start = CoroutineStart.UNDISPATCHED) {
                    a.coordinator.remoteAppliedDomains.firstWithTimeout { SyncDomain.CREDENTIALS in it }
                }
                // 静默写入绕开本地监听，只有对端探活触发的捕获能及时发现它。
                b.secrets.putSilently(SecretCatalog.tavilyApiKey, byteArrayOf(5, 4, 3))
                assertEquals(SyncPeerNowResult.SyncedChanges, a.coordinator.syncPeerNow(bId))
                assertEquals(setOf(aId), sent.await().sendingPeerIds)
                assertEquals(setOf(bId), received.await().receivingPeerIds)
                assertTrue(SyncDomain.CREDENTIALS in applied.await())
                assertArrayEquals(byteArrayOf(5, 4, 3), a.secrets.get(SecretCatalog.tavilyApiKey))

                val old = a.transport.liveReplication().single()
                b.transport.liveReplication().single().suppressWrites.set(true)
                assertEquals(SyncPeerNowResult.Reconnecting, a.coordinator.syncPeerNow(bId))
                assertTrue(old.closed.get())
                awaitConnected(a, b)
                assertTrue(a.transport.liveReplication().single() !== old)
            }
        }
    }

    @Test
    fun `离线对端多次重试仅记录首次失败且上线后清除错误`(): Unit = runBlocking {
        val bus = DiscoveryBus()
        Node(51, bus).use { a ->
            Node(52, bus).use { b ->
                a.coordinator.start()
                b.coordinator.start()
                val found = a.coordinator.status.firstWithTimeout { it.nearbyPeers.isNotEmpty() }.nearbyPeers.single()
                confirmBoth(a, b, PairingTarget.DiscoveredPeer(found.serviceInstance, found.path))
                awaitConnected(a, b)
                val peer = b.device()
                val initialFailures = a.diagnostics.count { it["errorCode"] == "SYNC_CONNECT_FAILED" }
                b.coordinator.setEnabled(false)
                eventually { peer !in a.coordinator.status.value.connectedPeerIds }
                val initialAttempts = a.transport.dialAttempts.get()
                eventually { a.transport.dialAttempts.get() >= initialAttempts + 3 }
                eventually { a.coordinator.status.value.lastErrorByPeer[peer] == "SYNC_CONNECT_FAILED" }
                assertEquals(initialFailures + 1, a.diagnostics.count { it["errorCode"] == "SYNC_CONNECT_FAILED" })
                b.coordinator.setEnabled(true)
                awaitConnected(a, b)
                assertNull(a.coordinator.status.value.lastErrorByPeer[peer])
            }
        }
    }

    private suspend fun confirmBoth(a: Node, b: Node, target: PairingTarget) {
        val pair = withTimeout(10_000) { a.coordinator.beginPairing(target) }
        val left = checkNotNull(a.coordinator.status.firstWithTimeout { it.activePairing != null }.activePairing)
        val right = checkNotNull(b.coordinator.status.firstWithTimeout { it.activePairing != null }.activePairing)
        assertTrue(Regex("[0-9]{3} [0-9]{3}").matches(left.securityCode))
        assertEquals(left.securityCode, right.securityCode)
        assertEquals(pair, left.pairId)
        assertEquals(pair, right.pairId)
        a.coordinator.confirmPairing(pair, true, syncSecretsEnabled = true)
        assertFalse(a.coordinator.status.value.pairedPeers.any { it.state == PeerTrustState.ACTIVE })
        b.coordinator.confirmPairing(pair, true)
    }

    private suspend fun awaitConnected(a: Node, b: Node) {
        val aId = a.device()
        val bId = b.device()
        eventually {
            a.coordinator.status.value.connectedPeerIds == setOf(bId) &&
                b.coordinator.status.value.connectedPeerIds == setOf(aId) &&
                a.transport.liveReplication().size == 1 && b.transport.liveReplication().size == 1
        }
    }

    private suspend fun assertAnswerRoundTrip(a: Node, b: Node) {
        val session = "甲增量"
        val assistant = "提问消息"
        val call = "问答卡"
        val entity = ToolLedgerKey.encode(session, assistant, call)
        a.database.runInDatabaseTransaction {
            a.database.messageDao().insert(MessageEntity(assistant, session, "assistant", "请选择", createdAt = 40))
            a.database.toolExecutionLedgerDao().insert(ToolExecutionLedgerEntity(
                session, assistant, call, "ask_user", "问答", "参数", "定义", false, ToolLedgerStatus.WAITING_INPUT,
                createdAt = 40, updatedAt = 40,
            ))
        }
        eventually { b.database.toolExecutionLedgerDao().get(session, assistant, call)?.status == ToolLedgerStatus.WAITING_INPUT }
        val responder = b.device()
        val owner = a.device()
        val answer = ToolLedgerIntent("异端答复", 0, responder.value, ToolIntentKind.ANSWER, "{\"选项\":\"甲\"}", 42)
        b.commit(Mutation(SyncLane.DATA, SyncDomain.TOOL_LEDGER, entity, "intent:${answer.intentId}",
            LamportVersion(0, responder, 0), syncJson.encodeToString(answer).encodeToByteArray()))
        eventually {
            a.database.realtimeSyncDao().record(SyncLane.DATA.code, SyncDomain.TOOL_LEDGER.code, entity, "intent:${answer.intentId}") != null
        }
        b.database.runInDatabaseTransaction {
            assertNull(ToolLedgerIntentClaimer.claimNextIntentInTx(b.database, responder, session, assistant, call))
        }
        a.database.runInDatabaseTransaction {
            val claim = checkNotNull(ToolLedgerIntentClaimer.claimNextIntentInTx(a.database, owner, session, assistant, call))
            assertEquals(answer, claim.intent)
            a.commit(claim.stateMutation)
            assertNull(ToolLedgerIntentClaimer.claimNextIntentInTx(a.database, owner, session, assistant, call))
        }
        eventually { b.database.toolExecutionLedgerDao().get(session, assistant, call)?.status == ToolLedgerStatus.INPUT_ANSWERED }
    }

    @Test
    fun `重启后离线设备从游标与偏好恢复上次同步时间且未同步新设备保持待首次同步`(): Unit = runBlocking {
        val bus = DiscoveryBus()
        Node(31, bus).use { node ->
            val dao = node.database.realtimeSyncDao()
            val syncedPeer = DeviceId("a1".repeat(32))
            val prefPeer = DeviceId("b2".repeat(32))
            val neverSyncedPeer = DeviceId("c3".repeat(32))
            val cursorAt = 1_798_242_867_785L
            val prefNewerAt = 1_798_249_000_000L

            listOf(syncedPeer, prefPeer, neverSyncedPeer).forEachIndexed { idx, id ->
                dao.putPairedPeer(
                    SyncPairedPeerEntity(
                        deviceId = id.value,
                        spkiSha256 = ByteArray(32) { (idx + 1).toByte() },
                        state = PeerTrustState.ACTIVE.code,
                        trustGeneration = 1,
                        pairId = null,
                        transcriptHash = null,
                        pairExpiresAtMs = null,
                        displayName = "设备-$idx",
                        platform = "Android",
                        syncSecretsEnabled = true,
                        updatedAtMs = 1_797_000_000_000L,
                    ),
                )
            }
            dao.putCursor(
                SyncPeerCursorEntity(
                    peerId = syncedPeer.value,
                    lane = SyncLane.DATA.code,
                    remoteEpoch = "epoch-r1",
                    appliedSeq = 18_205,
                    localEpoch = "epoch-l1",
                    ackedSeq = 32_035,
                    updatedAtMs = cursorAt,
                ),
            )
            dao.putCursor(
                SyncPeerCursorEntity(
                    peerId = prefPeer.value,
                    lane = SyncLane.DATA.code,
                    remoteEpoch = "epoch-r2",
                    appliedSeq = 10,
                    localEpoch = "epoch-l1",
                    ackedSeq = 10,
                    updatedAtMs = cursorAt,
                ),
            )
            // 仅有一条零进度的游标不算已完成过同步。
            dao.putCursor(
                SyncPeerCursorEntity(
                    peerId = neverSyncedPeer.value,
                    lane = SyncLane.DATA.code,
                    remoteEpoch = null,
                    appliedSeq = 0,
                    localEpoch = "epoch-l1",
                    ackedSeq = 0,
                    updatedAtMs = cursorAt,
                ),
            )
            node.preferences.open("realtime_sync").edit(commit = true) {
                putLong("last_synced_${prefPeer.value}", prefNewerAt)
            }

            // 模拟应用重启：所有对端均离线。
            node.coordinator.start()
            eventually { node.coordinator.status.value.pairedPeers.size == 3 }

            val restored = node.coordinator.status.value.lastSyncedAtByPeer
            assertEquals(cursorAt, restored[syncedPeer])
            assertEquals(prefNewerAt, restored[prefPeer])
            assertNull(restored[neverSyncedPeer])

            // 撤销配对后应同步清除历史同步时间与持久化键。
            node.coordinator.revokePeer(prefPeer)
            assertNull(node.coordinator.status.value.lastSyncedAtByPeer[prefPeer])
            assertEquals(0L, node.preferences.open("realtime_sync").getLong("last_synced_${prefPeer.value}", 0L))
        }
        // 总开关关闭状态下冷启同样应恢复已配对设备的上次同步时间，不误报待首次同步。
        Node(32, bus).use { node ->
            val dao = node.database.realtimeSyncDao()
            val offlinePeer = DeviceId("d4".repeat(32))
            val cursorAt = 1_798_214_448_878L
            dao.putPairedPeer(
                SyncPairedPeerEntity(
                    deviceId = offlinePeer.value,
                    spkiSha256 = ByteArray(32) { 4 },
                    state = PeerTrustState.ACTIVE.code,
                    trustGeneration = 1,
                    pairId = null,
                    transcriptHash = null,
                    pairExpiresAtMs = null,
                    displayName = "离线关闭态设备",
                    platform = "Android",
                    syncSecretsEnabled = true,
                    updatedAtMs = 1_797_000_000_000L,
                ),
            )
            dao.putCursor(
                SyncPeerCursorEntity(
                    peerId = offlinePeer.value,
                    lane = SyncLane.DATA.code,
                    remoteEpoch = "epoch-r4",
                    appliedSeq = 26_064,
                    localEpoch = "epoch-l4",
                    ackedSeq = 30_103,
                    updatedAtMs = cursorAt,
                ),
            )
            node.preferences.open("realtime_sync").edit(commit = true) { putBoolean("enabled", false) }
            node.coordinator.start()
            assertEquals(cursorAt, node.coordinator.status.value.lastSyncedAtByPeer[offlinePeer])
        }
    }

    private suspend fun <T> Flow<T>.firstWithTimeout(predicate: (T) -> Boolean): T =
        withTimeout(10_000) { first { predicate(it) } }

    private suspend fun eventually(condition: suspend () -> Boolean) {
        withTimeout(12_000) { while (!condition()) delay(20) }
    }

    private class Node(octet: Int, bus: DiscoveryBus) : AutoCloseable {
        val database = realtimeTestDatabase()
        val root = Files.createTempDirectory("realtime-e2e-")
        val transport = LoopbackTransport(octet)
        val secrets = ObservableTestSecrets()
        val identity = RealtimeIdentityManager(secrets)
        val trust = RoomPeerTrustStore(database, identity)
        val preferences: KeyValueStoreFactory = object : KeyValueStoreFactory {
            private val factory = AndroidKeyValueStoreFactory(ApplicationProvider.getApplicationContext())
            private val prefix = UUID.randomUUID().toString()
            override fun open(name: String) = factory.open("$prefix-$name")
        }
        private val localStore = RealtimeSyncDomainRegistry(database, preferences, secrets).createOpLogStore(trust, { false })
        val diagnostics = CopyOnWriteArrayList<Map<String, String>>()
        val coordinator = DefaultRealtimeSyncCoordinator(
            database, preferences, secrets, transport, bus.forNode(octet), root.resolve("cas"),
            { resolvePrivateRealtimeOwnerRoot(root.resolve("workspaces"), it) }, "设备$octet", "测试",
            onDiagnosticEvent = { event, fields -> if (event == "realtime_sync.event") diagnostics.add(fields) },
        )

        suspend fun device() = identity.loadOrCreate().deviceId

        suspend fun writeConversation(session: String, content: String) = database.runInDatabaseTransaction {
            val agent = "$session-助手"
            database.agentDao().insert(AgentEntity(agent, "助手 $session", createdAt = 1))
            database.sessionDao().insert(SessionEntity(session, agent, title = session, createdAt = 2, updatedAt = 2))
            database.messageDao().insert(MessageEntity("$session-消息", session, "user", content, createdAt = 3))
        }

        suspend fun createStory() {
            database.storyRoomDao().createRoom(
                SessionEntity("剧场", "__theater__", createdAt = 1, updatedAt = 1),
                StoryRoomEntity("剧场", playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
                    schedulingMode = "MANUAL", createdAt = 1, updatedAt = 1),
            )
            writeStoryTurn("父回合", null, "{}", 20)
        }

        suspend fun writeStoryTurn(id: String, parent: String?, board: String, at: Long) =
            database.runInDatabaseTransaction {
                database.storyRoomDao().insertMessage(MessageEntity(
                    id, "剧场", "user", id, parentMessageId = parent, storyAuthorKind = "PLAYER", createdAt = at,
                ))
                database.storyArtifactDao().insertTurnCommit(StoryTurnCommitEntity(id, "剧场", createdAt = at))
                database.storyArtifactDao().insertStateVersion(StoryStateBoardVersionEntity("状态-$id", "剧场", id, "TURN", board, at))
            }

        suspend fun commit(mutation: Mutation) =
            localStore.commitLocal(LocalMutationBatch(mutation.lane, mutation.domain, listOf(mutation)))

        override fun close() {
            try {
                coordinator.close()
            } finally {
                database.close()
                root.toFile().deleteRecursively()
            }
        }
    }

    private class ObservableTestSecrets(private val backing: MemoryRealtimeSecrets = MemoryRealtimeSecrets()) : SecretStore by backing {
        private val listeners = CopyOnWriteArrayList<(SecretId) -> Unit>()
        fun putSilently(id: SecretId, value: ByteArray) = backing.put(id, value)

        override fun put(id: SecretId, value: ByteArray) {
            backing.put(id, value)
            listeners.forEach { it(id) }
        }

        override fun observeChanges(listener: (SecretId) -> Unit): AutoCloseable {
            listeners.add(listener)
            return AutoCloseable { listeners.remove(listener) }
        }
    }

    /** 服务使用隔离的数值地址，实际握手及流量由系统回环套接字承载。 */
    private class LoopbackTransport(octet: Int) : TransportProvider, AutoCloseable {
        private val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        private val sockets = LanSockets { _, endpoint -> endpoint.addressBytes.contentEquals(loopback.address) }
        private val physical = LanPath(10, "eth-test", InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 77, octet.toByte())),
            24, 0, false, false)
        private val links = CopyOnWriteArrayList<TrackedLink>()
        val dialAttempts = java.util.concurrent.atomic.AtomicInteger()

        init { sockets.replacePaths(listOf(physical.copy(localAddress = loopback, prefixLength = 8))) }

        private val boundPath = sockets.paths.value.single()
        override val paths = MutableStateFlow(listOf(physical.copy(networkGeneration = boundPath.networkGeneration)))

        fun liveReplication(): List<TrackedLink> = links.filter { it.purpose == LinkPurpose.REPLICATION && !it.closed.get() }

        override suspend fun listen(path: LanPath, tls: ListenerTls): LanListener {
            val listener = sockets.listen(boundPath, tls)
            val publicPath = path
            return object : LanListener by listener {
                override val path = publicPath
                override suspend fun accept(): SyncLink = listener.accept().let { link -> wrap(link, path, link.remoteEndpoint) }
            }
        }

        override suspend fun dial(path: LanPath, endpoint: NumericEndpoint, trust: DialTrust): SyncLink {
            dialAttempts.incrementAndGet()
            val link = sockets.dial(boundPath, NumericEndpoint(loopback.address, endpoint.port), trust) { Socket(Proxy.NO_PROXY) }
            return wrap(link, path, endpoint)
        }

        private fun wrap(link: SyncLink, path: LanPath, endpoint: NumericEndpoint): SyncLink =
            TrackedLink(link, path, endpoint).also { links.add(it) }

        override fun close() = sockets.close()
    }

    private class TrackedLink(
        private val link: SyncLink,
        override val localPath: LanPath,
        override val remoteEndpoint: NumericEndpoint,
    ) : SyncLink by link {
        val closed = AtomicBoolean()
        val suppressWrites = AtomicBoolean()
        override val outputStream = object : OutputStream() {
            override fun write(value: Int) {
                if (!suppressWrites.get()) link.outputStream.write(value)
            }

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                if (!suppressWrites.get()) link.outputStream.write(bytes, offset, length)
            }

            override fun flush() {
                if (!suppressWrites.get()) link.outputStream.flush()
            }
        }

        override fun close() {
            if (closed.compareAndSet(false, true)) link.close()
        }
    }

    private class DiscoveryBus(private val browseEnabled: Boolean = true) {
        private val published = MutableStateFlow<Map<String, Pair<Int, LocalEndpoint>>>(emptyMap())

        fun forNode(node: Int): PeerDiscovery = object : PeerDiscovery {
            override suspend fun publish(path: LanPath, endpoint: LocalEndpoint): DiscoveryLease {
                val name = UUID.randomUUID().toString()
                published.update { it + (name to (node to endpoint)) }
                val publishedPath = path
                return object : DiscoveryLease {
                    override val serviceInstance = name
                    override val path = publishedPath
                    override fun close() { published.update { it - name } }
                }
            }

            override fun browse(path: LanPath): Flow<DiscoveryEvent> =
                flow {
                    if (!browseEnabled) awaitCancellation()
                    var previous = emptySet<String>()
                    published.collect { entries ->
                        val present = entries.filterValues { it.first != node }
                        for (name in previous - present.keys) emit(DiscoveryEvent.Lost(name, path))
                        for ((name, lease) in present) {
                            if (name !in previous) {
                                val endpoint = lease.second
                                emit(DiscoveryEvent.Discovered(name, listOf(NumericEndpoint(endpoint.address.address, endpoint.port)),
                                    endpoint.protocolVersion, path))
                            }
                        }
                        previous = present.keys
                    }
                }
        }
    }
}
