package com.promenar.infinity.data.sync.realtime.store

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.protocol.DesktopSyncQrCodec
import com.promenar.infinity.data.sync.protocol.SyncEndpoint
import com.promenar.infinity.data.sync.protocol.SyncEndpointType
import com.promenar.infinity.data.sync.protocol.SyncQrPayload
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DialTrust
import com.promenar.infinity.data.sync.realtime.DiscoveryEvent
import com.promenar.infinity.data.sync.realtime.DiscoveryLease
import com.promenar.infinity.data.sync.realtime.DomainApplier
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.LanListener
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.ListenerTls
import com.promenar.infinity.data.sync.realtime.LocalEndpoint
import com.promenar.infinity.data.sync.realtime.LocalMutationBatch
import com.promenar.infinity.data.sync.realtime.MergeResult
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import com.promenar.infinity.data.sync.realtime.PairingId
import com.promenar.infinity.data.sync.realtime.PairingTarget
import com.promenar.infinity.data.sync.realtime.PeerDiscovery
import com.promenar.infinity.data.sync.realtime.PeerFence
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.RealtimeSyncEngine
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncLink
import com.promenar.infinity.data.sync.realtime.SyncPeerNowResult
import com.promenar.infinity.data.sync.realtime.SyncWriteTx
import com.promenar.infinity.data.sync.realtime.TransportProvider
import com.promenar.infinity.data.sync.realtime.TrustEvent
import com.promenar.infinity.data.sync.realtime.VerifiedBaseline
import com.promenar.infinity.data.sync.realtime.cas.CasManifestDomainApplier
import com.promenar.infinity.data.sync.realtime.cas.CasObjectState
import com.promenar.infinity.data.sync.realtime.cas.CasObjectTooLargeException
import com.promenar.infinity.data.sync.realtime.cas.RECORDING_AUDIO_RELATIVE_PATH
import com.promenar.infinity.data.sync.realtime.cas.SmallObjectStore
import com.promenar.infinity.data.sync.realtime.discovery.JmDnsPeerDiscovery
import com.promenar.infinity.data.sync.realtime.discovery.REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.discovery.VOICE_REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.transport.LanSockets
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.data.sync.realtime.trust.RealtimePairingQrPayload
import com.promenar.infinity.data.sync.transport.DesktopLanAddress
import com.promenar.infinity.data.sync.transport.selectDesktopLanAddresses
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.recording.recordingCasOwnerId
import java.io.ByteArrayInputStream
import java.net.InetAddress
import java.net.Proxy
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class RealtimeSyncDatabaseContractAndIsolationDesktopTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `RealtimeSyncDatabase 轻量契约支持默认直通与可插拔 OutboundMutationNormalizer 双向过滤`() = runBlocking {
        val customNormalizer = object : OutboundMutationNormalizer {
            override fun isValidLocalCommit(mutation: Mutation): Boolean =
                !(mutation.domain == SyncDomain.SESSION && mutation.recordKey == "workspace_root_uuid") &&
                    !isExternalWorkspace(mutation)

            override fun isIgnoredLegacyRecord(mutation: Mutation): Boolean =
                mutation.domain == SyncDomain.SESSION && mutation.recordKey == "workspace_root_uuid"

            override fun normalizeAccepted(mutation: Mutation): Mutation? = stripLegacyField(mutation)

            override fun normalizeOutbound(mutation: Mutation): Mutation? =
                if (isExternalWorkspace(mutation)) null else stripLegacyField(mutation)

            override val ignoredBaselineRecordKeys: Set<Pair<SyncDomain, String>> =
                setOf(SyncDomain.SESSION to "workspace_root_uuid")

            override val baselineFilterDomains: Set<SyncDomain> =
                setOf(SyncDomain.WORKSPACE)

            private fun isExternalWorkspace(mutation: Mutation): Boolean =
                mutation.domain == SyncDomain.WORKSPACE &&
                    mutation.payload?.decodeToString()?.contains("\"kind\":\"shared\"") == true

            private fun stripLegacyField(mutation: Mutation): Mutation? {
                if (mutation.domain == SyncDomain.SESSION && mutation.recordKey == "workspace_root_uuid") return null
                val text = mutation.payload?.decodeToString() ?: return mutation
                if (!text.contains(",\"workspaceRootUuid\":\"legacy\"")) return mutation
                return mutation.copy(payload = text.replace(",\"workspaceRootUuid\":\"legacy\"", "").encodeToByteArray())
            }
        }

        BundledSqliteRealtimeSyncDatabase().use { sourceDb ->
            BundledSqliteRealtimeSyncDatabase().use { targetDb ->
                val sourceApplied = ConcurrentHashMap<String, String>()
                val targetApplied = ConcurrentHashMap<String, String>()
                val sourceSecrets = TestSecretStore()
                val targetSecrets = TestSecretStore()
                val sourceTrust = RoomPeerTrustStore(sourceDb, RealtimeIdentityManager(sourceSecrets), { 1_000L }) { true }
                val targetTrust = RoomPeerTrustStore(targetDb, RealtimeIdentityManager(targetSecrets), { 1_000L }) { true }
                val sourceStore = RoomSyncOpLogStore(
                    database = sourceDb,
                    peerTrust = sourceTrust,
                    secretAead = SecretPayloadAead(sourceSecrets),
                    appliers = recordingAndSessionAppliers(sourceApplied),
                    isCurrentConnection = { true },
                    clockMillis = { 1_000L },
                    outboundNormalizer = customNormalizer,
                )
                val targetStore = RoomSyncOpLogStore(
                    database = targetDb,
                    peerTrust = targetTrust,
                    secretAead = SecretPayloadAead(targetSecrets),
                    appliers = recordingAndSessionAppliers(targetApplied),
                    isCurrentConnection = { true },
                    clockMillis = { 1_000L },
                )

                val sourceIdentity = sourceTrust.identity()
                val targetIdentity = targetTrust.identity()
                val sourceFence = activateMutualTrust(sourceTrust, targetIdentity.deviceId, targetIdentity.spkiSha256)
                val targetFence = activateMutualTrust(targetTrust, sourceIdentity.deviceId, sourceIdentity.spkiSha256)

                sourceStore.seedExistingRecords { offset ->
                    if (offset > 0) emptyList() else listOf(
                        Mutation(
                            SyncLane.DATA,
                            SyncDomain.SESSION,
                            "s-legacy",
                            "__meta__",
                            LamportVersion(1, sourceIdentity.deviceId, 1),
                            """{"title":"保留会话","workspaceRootUuid":"legacy"}""".encodeToByteArray(),
                        ),
                        Mutation(
                            SyncLane.DATA,
                            SyncDomain.WORKSPACE,
                            "ws-external",
                            "__meta__",
                            LamportVersion(2, sourceIdentity.deviceId, 2),
                            """{"kind":"shared"}""".encodeToByteArray(),
                        ),
                    )
                }
                targetStore.seedExistingRecords { emptyList() }

                // 注入历史遗留的同步记录以验证 openBaseline 的 ignoredBaselineRecordKeys 与 baselineFilterDomains 过滤。
                sourceDb.runSyncTransaction {
                    sourceDb.realtimeSyncDao().putRecord(
                        SyncRecordEntity(
                            SyncLane.DATA.code, SyncDomain.SESSION.code, "s-legacy", "workspace_root_uuid",
                            3, sourceIdentity.deviceId.value, 3, "\"/host/local\"".encodeToByteArray(),
                        ),
                    )
                    sourceDb.realtimeSyncDao().putRecord(
                        SyncRecordEntity(
                            SyncLane.DATA.code, SyncDomain.WORKSPACE.code, "ws-external", "__meta__",
                            4, sourceIdentity.deviceId.value, 4, """{"kind":"shared"}""".encodeToByteArray(),
                        ),
                    )
                }

                // commitLocal 在自定义 normalizer 下拒绝遗留字段，而正常录音与超过 512KB 的大载荷均正常落盘与分块读取。
                assertThrows<java.io.IOException> {
                    sourceStore.commitLocal(
                        LocalMutationBatch(
                            SyncLane.DATA,
                            SyncDomain.SESSION,
                            listOf(
                                Mutation(
                                    SyncLane.DATA, SyncDomain.SESSION, "s-1", "workspace_root_uuid",
                                    LamportVersion(0, sourceIdentity.deviceId, 0), "\"bad\"".encodeToByteArray(),
                                ),
                            ),
                        ),
                    )
                }

                val largeTranscript = "{\"body\":\"" + "录".repeat(220_000) + "\"}"
                val sessionId = UUID.randomUUID().toString()
                sourceStore.commitLocal(
                    LocalMutationBatch(
                        SyncLane.DATA,
                        SyncDomain.RECORDING,
                        listOf(
                            Mutation(
                                SyncLane.DATA,
                                SyncDomain.RECORDING,
                                sessionId,
                                "__snapshot__",
                                LamportVersion(0, sourceIdentity.deviceId, 0),
                                largeTranscript.encodeToByteArray(),
                            ),
                        ),
                    ),
                )

                sourceStore.openBaseline(sourceFence, SyncLane.DATA).use { baselineSource ->
                    val rawBytes = baselineSource.inputStream.readBytes()
                    val digest = MessageDigest.getInstance("SHA-256").digest(rawBytes)
                    val ack = targetStore.applyBaseline(
                        targetFence,
                        VerifiedBaseline(
                            baselineSource.replicaEpoch,
                            baselineSource.lane,
                            baselineSource.baseSeq,
                            digest,
                            ByteArrayInputStream(rawBytes),
                        ),
                    )
                    sourceStore.recordAck(sourceFence, ack)
                }

                assertThat(targetApplied["${SyncDomain.RECORDING.code}:$sessionId:__snapshot__"]).isEqualTo(largeTranscript)
                assertThat(targetApplied["${SyncDomain.SESSION.code}:s-legacy:__meta__"])
                    .isEqualTo("""{"title":"保留会话"}""")
                assertThat(targetApplied.keys.none { it.contains("workspace_root_uuid") || it.contains("ws-external") }).isTrue()

                // 验证整库恢复后的纪元轮换扩展在泛化 RealtimeSyncDatabase 上工作正常。
                val previousEpoch = checkNotNull(targetDb.realtimeSyncDao().replicaState()).replicaEpoch
                targetDb.runSyncTransaction { targetDb.rotateRealtimeReplicaAfterRestoreInTx() }
                val rotated = checkNotNull(targetDb.realtimeSyncDao().replicaState())
                assertThat(rotated.replicaEpoch).isNotEqualTo(previousEpoch)
                assertThat(rotated.seedState).isEqualTo(RoomSyncOpLogStore.SEED_NOT_STARTED)
            }
        }
    }

    @Test
    fun `SmallObjectStore 在轻量数据库契约上区分普通上限与录音 128MiB 上限并遵循拉取开关`() = runBlocking {
        BundledSqliteRealtimeSyncDatabase().use { db ->
            val casDir = Files.createDirectories(tempDir.resolve("cas"))
            val ownerRoots = Files.createDirectories(tempDir.resolve("owners"))
            var pullAudio = false
            val materializedSessions = mutableListOf<String>()
            val store = SmallObjectStore(
                database = db,
                casRoot = casDir,
                ownerRootResolver = { ownerId -> RealtimeSyncEngine.resolvePrivateOwnerRoot(ownerRoots, ownerId) },
                maxObjectBytes = 1024L,
                recordingMaxObjectBytes = 8192L,
                allowRecordingAudioPull = { pullAudio },
                onRecordingMaterialized = { materializedSessions += it },
            )

            // 普通工作区对象超过 1024B 时立即拒绝，而录音 audio.m4a 在 8192B 内放行。
            val bigPayload = ByteArray(2048) { (it % 127).toByte() }
            val bigFile = tempDir.resolve("sample.m4a").also { Files.write(it, bigPayload) }
            assertThrows<CasObjectTooLargeException> {
                store.ingestLocalFile("workspace-1", "clip.bin", bigFile)
            }

            val recId = UUID.randomUUID().toString()
            val recOwner = recordingCasOwnerId(recId)
            assertThrows<IllegalArgumentException> {
                store.ingestLocalFile(recOwner, "unexpected.txt", bigFile)
            }
            val manifestMutation = store.ingestLocalFile(recOwner, RECORDING_AUDIO_RELATIVE_PATH, bigFile, "audio/mp4")
            assertThat(store.queryRefStatus(recOwner, RECORDING_AUDIO_RELATIVE_PATH)).isEqualTo(CasObjectState.INSTALLED)

            // 接收端先应用 CAS 清单：关闭音频拉取时不会列入缺失队列，开启后正常拉取并物化到目标目录。
            BundledSqliteRealtimeSyncDatabase().use { receiverDb ->
                val receiverCas = Files.createDirectories(tempDir.resolve("receiver-cas"))
                val receiverOwners = Files.createDirectories(tempDir.resolve("receiver-owners"))
                val receiverStore = SmallObjectStore(
                    database = receiverDb,
                    casRoot = receiverCas,
                    ownerRootResolver = { ownerId -> RealtimeSyncEngine.resolvePrivateOwnerRoot(receiverOwners, ownerId) },
                    maxObjectBytes = 1024L,
                    recordingMaxObjectBytes = 8192L,
                    allowRecordingAudioPull = { pullAudio },
                    onRecordingMaterialized = { materializedSessions += it },
                )
                val applier = CasManifestDomainApplier(maxObjectBytes = 1024L, recordingMaxObjectBytes = 8192L)
                val receivedMutation = manifestMutation.copy(
                    version = LamportVersion(1, DeviceId("c".repeat(64)), 1),
                )
                receiverDb.runSyncTransaction {
                    assertThat(applier.merge(RoomSyncWriteTx(receiverDb), receivedMutation)).isEqualTo(MergeResult.MERGED)
                }

                assertThat(receiverStore.listMissingObjects()).isEmpty()
                pullAudio = true
                val missing = receiverStore.listMissingObjects().single()
                checkNotNull(store.openObject(missing.sha256)).use { stream ->
                    receiverStore.installIncomingObject(missing.sha256, missing.byteSize, stream)
                }
                assertThat(materializedSessions).containsExactly(recId)
                val targetAudio = receiverOwners.resolve(recOwner).resolve(RECORDING_AUDIO_RELATIVE_PATH)
                assertThat(Files.readAllBytes(targetAudio)).isEqualTo(bigPayload)
            }
        }
    }

    @Test
    fun `双节点 RealtimeSyncEngine 基于 Voice 专属协议前缀与轻量数据库完成真实 mTLS 配对与单域录音复制`() = runBlocking {
        withTimeout(25_000) {
            val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
            val path = LanPath(1, "lo0", loopback, 8, 1L, isWifi = false, isIpv6LinkLocal = false)

            // 同时校验 Deck 与 Voice 服务类型及二维码协议前缀严格隔离。
            assertThat(REALTIME_SYNC_SERVICE_TYPE).isEqualTo("_infd-sync._tcp.local.")
            assertThat(VOICE_REALTIME_SYNC_SERVICE_TYPE).isEqualTo("_infvoice-sync._tcp.local.")
            assertThat(RealtimePairingQrPayload.PREFIX).isNotEqualTo(RealtimePairingQrPayload.VOICE_PREFIX)

            // 同时校验桌面端二维码矩阵编码与网卡筛选工具可用。
            SyncQrPayload.create(
                ByteArray(32) { 1 },
                ByteArray(16) { 2 },
                listOf(SyncEndpoint(SyncEndpointType.LAN, "192.168.1.5", 19443)),
            ).use { qr ->
                val matrix = DesktopSyncQrCodec.encodeQrMatrix(qr, 128)
                assertThat(matrix.size).isEqualTo(128)
            }
            val lanCandidates = listOf(
                DesktopLanAddress("en0", InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 1, 9)), up = true, loopback = false, prefixLength = 24),
                DesktopLanAddress("lo0", loopback, up = true, loopback = true, prefixLength = 8),
            )
            assertThat(selectDesktopLanAddresses(lanCandidates).map { it.name }).containsExactly("en0")

            LoopbackVoiceNode(tempDir.resolve("voice-a"), octet = 11, name = "Infinity Voice 甲").use { nodeA ->
                LoopbackVoiceNode(tempDir.resolve("voice-b"), octet = 12, name = "Infinity Voice 乙").use { nodeB ->
                    nodeA.engine.start()
                    nodeB.engine.start()

                    // 等待节点乙发布端口后生成 Voice 专属二维码，Deck 解码器必须拒绝该二维码。
                    while (runCatching { nodeB.engine.generatePairingQr() }.isFailure) delay(25)
                    val qr = nodeB.engine.generatePairingQr()
                    assertThat(qr.qrUri).startsWith(RealtimePairingQrPayload.VOICE_PREFIX)
                    assertThat(RealtimePairingQrPayload.decode(qr.qrUri, RealtimePairingQrPayload.PREFIX)).isNull()

                    val pairId = nodeA.engine.beginPairing(PairingTarget.QrUri(qr.qrUri))
                    withTimeout(5_000) {
                        while (nodeA.engine.status.value.activePairing == null ||
                            nodeB.engine.status.value.activePairing == null
                        ) delay(20)
                    }
                    val codeA = checkNotNull(nodeA.engine.status.value.activePairing).securityCode
                    val codeB = checkNotNull(nodeB.engine.status.value.activePairing).securityCode
                    assertThat(codeA).isEqualTo(codeB)

                    val confirmA = async { nodeA.engine.confirmPairing(pairId, accepted = true) }
                    val confirmB = async { nodeB.engine.confirmPairing(pairId, accepted = true) }
                    confirmA.await()
                    confirmB.await()

                    withTimeout(8_000) {
                        while (nodeA.engine.status.value.connectedPeerIds.isEmpty() ||
                            nodeB.engine.status.value.connectedPeerIds.isEmpty()
                        ) delay(30)
                    }

                    // 节点甲发布一条单域录音快照及对应 audio.m4a 小对象，验证节点乙实时收到。
                    val recSessionId = UUID.randomUUID().toString()
                    val recOwnerId = recordingCasOwnerId(recSessionId)
                    val audioBytes = "fake-m4a-voice-audio-stream".encodeToByteArray()
                    val sourceAudio = Files.write(tempDir.resolve("voice.m4a"), audioBytes)
                    nodeA.engine.ingestSmallObject(recOwnerId, RECORDING_AUDIO_RELATIVE_PATH, sourceAudio, "audio/mp4")
                    val snapshotJson = """{"sessionId":"$recSessionId","title":"双端录音测试"}"""
                    nodeA.engine.commitLocalMutations(
                        LocalMutationBatch(
                            SyncLane.DATA,
                            SyncDomain.RECORDING,
                            listOf(
                                Mutation(
                                    SyncLane.DATA,
                                    SyncDomain.RECORDING,
                                    recSessionId,
                                    "__snapshot__",
                                    LamportVersion(0, DeviceId("0".repeat(64)), 0),
                                    snapshotJson.encodeToByteArray(),
                                ),
                            ),
                        ),
                    )

                    withTimeout(8_000) {
                        while (nodeB.recordings[recSessionId] != snapshotJson ||
                            !Files.isRegularFile(nodeB.ownersDir.resolve(recOwnerId).resolve(RECORDING_AUDIO_RELATIVE_PATH))
                        ) delay(30)
                    }
                    assertThat(nodeB.recordings[recSessionId]).isEqualTo(snapshotJson)
                    assertThat(
                        Files.readAllBytes(nodeB.ownersDir.resolve(recOwnerId).resolve(RECORDING_AUDIO_RELATIVE_PATH)),
                    ).isEqualTo(audioBytes)

                    val peerBId = nodeA.engine.status.value.pairedPeers.single().deviceId
                    val syncNow = nodeA.engine.syncPeerNow(peerBId)
                    assertThat(syncNow).isIn(listOf(SyncPeerNowResult.AlignedUpToDate, SyncPeerNowResult.SyncedChanges))
                }
            }
        }
    }

    private fun recordingAndSessionAppliers(sink: MutableMap<String, String>): Map<SyncDomain, DomainApplier> =
        listOf(SyncDomain.RECORDING, SyncDomain.SESSION, SyncDomain.WORKSPACE).associateWith { targetDomain ->
            object : DomainApplier {
                override val domain: SyncDomain = targetDomain
                override fun validate(mutation: Mutation) = Unit
                override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
                    val key = "${mutation.domain.code}:${mutation.entityId}:${mutation.recordKey}"
                    if (mutation.deletedAtMs != null) sink.remove(key)
                    else sink[key] = checkNotNull(mutation.payload).decodeToString()
                    return MergeResult.MERGED
                }
            }
        }

    private suspend fun activateMutualTrust(
        store: RoomPeerTrustStore,
        peerId: DeviceId,
        peerSpki: ByteArray,
    ): PeerFence {
        val pairId = PairingId("pair-${peerId.value.take(8)}")
        val transcript = ByteArray(32) { 7 }
        val expires = 9_000L
        var state = store.transition(peerId, 0L, TrustEvent.StartSas(pairId, peerSpki, transcript, expires, "对端", "Desktop"))
        state = store.transition(peerId, state.trustGeneration, TrustEvent.ConfirmLocal(pairId, peerSpki, transcript, expires, "对端", "Desktop"))
        state = store.transition(peerId, state.trustGeneration, TrustEvent.MarkPrepared(pairId, transcript))
        state = store.transition(peerId, state.trustGeneration, TrustEvent.Activate(pairId))
        assertThat(state.state).isEqualTo(PeerTrustState.ACTIVE)
        return PeerFence(peerId, state.trustGeneration, 1L)
    }
}

private class LoopbackVoiceNode(
    root: Path,
    octet: Int,
    name: String,
) : AutoCloseable {
    val db = BundledSqliteRealtimeSyncDatabase()
    val recordings = ConcurrentHashMap<String, String>()
    val ownersDir: Path = Files.createDirectories(root.resolve("owners"))
    private val prefs = DesktopKeyValueStoreFactory(Files.createDirectories(root.resolve("prefs")).toFile())
    private val secrets = TestSecretStore()
    private val transport = LoopbackTransport(octet)
    private val discovery = NoopLoopbackDiscovery(VOICE_REALTIME_SYNC_SERVICE_TYPE)
    private val recordingApplier = object : DomainApplier {
        override val domain = SyncDomain.RECORDING
        override fun validate(mutation: Mutation) = Unit
        override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
            if (mutation.deletedAtMs != null) recordings.remove(mutation.entityId)
            else recordings[mutation.entityId] = checkNotNull(mutation.payload).decodeToString()
            return MergeResult.MERGED
        }
    }

    val engine = RealtimeSyncEngine(
        database = db,
        preferences = prefs,
        secretStore = secrets,
        transport = transport,
        discovery = discovery,
        casRoot = Files.createDirectories(root.resolve("cas")),
        ownerRootResolver = { ownerId -> RealtimeSyncEngine.resolvePrivateOwnerRoot(ownersDir, ownerId) },
        deviceName = name,
        platform = "macOS",
        appliers = mapOf(SyncDomain.RECORDING to recordingApplier),
        qrUriPrefix = RealtimePairingQrPayload.VOICE_PREFIX,
        defaultDeviceLabel = "Infinity Voice",
        preferenceNamespace = "voice_realtime_sync",
    )

    override fun close() {
        engine.close()
        db.close()
    }
}

private class LoopbackTransport(octet: Int) : TransportProvider, AutoCloseable {
    private val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
    private val sockets = LanSockets { _, endpoint -> endpoint.addressBytes.contentEquals(loopback.address) }
    private val physical = LanPath(
        10,
        "eth-voice-test",
        InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 77, octet.toByte())),
        24,
        0L,
        isWifi = false,
        isIpv6LinkLocal = false,
    )

    init {
        sockets.replacePaths(listOf(physical.copy(localAddress = loopback, prefixLength = 8)))
    }

    private val boundPath = sockets.paths.value.single()
    override val paths: StateFlow<List<LanPath>> =
        MutableStateFlow(listOf(physical.copy(networkGeneration = boundPath.networkGeneration)))

    override suspend fun listen(path: LanPath, tls: ListenerTls): LanListener {
        val listener = sockets.listen(boundPath, tls)
        val publicPath = path
        return object : LanListener by listener {
            override val path: LanPath = publicPath
            override suspend fun accept(): SyncLink = listener.accept().let { link ->
                object : SyncLink by link {
                    override val localPath: LanPath = publicPath
                }
            }
        }
    }

    override suspend fun dial(path: LanPath, endpoint: NumericEndpoint, trust: DialTrust): SyncLink {
        val link = sockets.dial(boundPath, NumericEndpoint(loopback.address, endpoint.port), trust) { Socket(Proxy.NO_PROXY) }
        val publicPath = path
        return object : SyncLink by link {
            override val localPath: LanPath = publicPath
            override val remoteEndpoint: NumericEndpoint = endpoint
        }
    }

    override fun close() = sockets.close()
}

private class NoopLoopbackDiscovery(val serviceType: String) : PeerDiscovery {
    override fun browse(path: LanPath): Flow<DiscoveryEvent> = emptyFlow()

    override suspend fun publish(path: LanPath, endpoint: LocalEndpoint): DiscoveryLease = object : DiscoveryLease {
        override val serviceInstance = "${serviceType.substringBefore('.').trimStart('_')}-loopback"
        override val path = path
        override fun close() = Unit
    }
}

private class TestSecretStore : SecretStore {
    private val entries = ConcurrentHashMap<SecretId, ByteArray>()
    override fun put(id: SecretId, value: ByteArray) { entries[id] = value.copyOf() }
    override fun get(id: SecretId): ByteArray? = entries[id]?.copyOf()
    override fun contains(id: SecretId): Boolean = entries.containsKey(id)
    override fun ids(): Set<SecretId> = entries.keys.toSet()
    override fun remove(id: SecretId) { entries.remove(id)?.fill(0) }
}

/**
 * 基于 `BundledSQLiteDriver` 的零 Room KSP、零 `InfinityDatabase` 轻量级 [RealtimeSyncDatabase] 测试实现，
 * 表结构与 Room v42 同步核心表完全一致，用于直接验证泛化数据库契约的完整性。
 */
internal class BundledSqliteRealtimeSyncDatabase : RealtimeSyncDatabase, AutoCloseable {
    private val connection: SQLiteConnection = BundledSQLiteDriver().open(":memory:")
    private val mutex = Mutex()
    private val pairedPeersFlow = MutableStateFlow<List<SyncPairedPeerEntity>>(emptyList())
    private val replicaChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 64)
    private val daoImpl = SqliteRealtimeSyncDao()

    private class TxOwner : CoroutineContext.Element {
        override val key: CoroutineContext.Key<*> get() = Key
        companion object Key : CoroutineContext.Key<TxOwner>
    }

    init {
        val ddl = listOf(
            "CREATE TABLE IF NOT EXISTS `sync_replica_state` (`id` INTEGER NOT NULL, `replica_epoch` TEXT NOT NULL, `lamport` INTEGER NOT NULL, `writer_seq` INTEGER NOT NULL, `data_seq` INTEGER NOT NULL, `secret_seq` INTEGER NOT NULL, `data_pruned_through` INTEGER NOT NULL, `secret_pruned_through` INTEGER NOT NULL, `secrets_enabled` INTEGER NOT NULL, `policy_epoch` INTEGER NOT NULL, `seed_state` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `sync_paired_peers` (`device_id` TEXT NOT NULL, `spki_sha256` BLOB NOT NULL, `state` INTEGER NOT NULL, `trust_generation` INTEGER NOT NULL, `pair_id` TEXT, `transcript_hash` BLOB, `pair_expires_at_ms` INTEGER, `display_name` TEXT, `platform` TEXT, `sync_secrets_enabled` INTEGER NOT NULL, `updated_at_ms` INTEGER NOT NULL, PRIMARY KEY(`device_id`))",
            "CREATE INDEX IF NOT EXISTS `index_sync_paired_peers_state` ON `sync_paired_peers` (`state`)",
            "CREATE TABLE IF NOT EXISTS `sync_peer_cursors` (`peer_id` TEXT NOT NULL, `lane` INTEGER NOT NULL, `remote_epoch` TEXT, `applied_seq` INTEGER NOT NULL, `local_epoch` TEXT NOT NULL, `acked_seq` INTEGER NOT NULL, `updated_at_ms` INTEGER NOT NULL, PRIMARY KEY(`peer_id`, `lane`))",
            "CREATE INDEX IF NOT EXISTS `index_sync_peer_cursors_lane_acked_seq` ON `sync_peer_cursors` (`lane`, `acked_seq`)",
            "CREATE TABLE IF NOT EXISTS `sync_op_log` (`lane` INTEGER NOT NULL, `seq` INTEGER NOT NULL, `writer_id` TEXT NOT NULL, `writer_seq` INTEGER NOT NULL, `lamport` INTEGER NOT NULL, `domain` INTEGER NOT NULL, `payload` BLOB NOT NULL, `created_at_ms` INTEGER NOT NULL, PRIMARY KEY(`lane`, `seq`))",
            "CREATE INDEX IF NOT EXISTS `index_sync_op_log_lane_created_at_ms_seq` ON `sync_op_log` (`lane`, `created_at_ms`, `seq`)",
            "CREATE TABLE IF NOT EXISTS `sync_records` (`lane` INTEGER NOT NULL, `domain` INTEGER NOT NULL, `entity_id` TEXT NOT NULL, `record_key` TEXT NOT NULL, `lamport` INTEGER NOT NULL, `writer_id` TEXT NOT NULL, `writer_seq` INTEGER NOT NULL, `payload` BLOB NOT NULL, `projection_state` INTEGER NOT NULL, PRIMARY KEY(`lane`, `domain`, `entity_id`, `record_key`))",
            "CREATE INDEX IF NOT EXISTS `index_sync_records_projection_state_lane_domain` ON `sync_records` (`projection_state`, `lane`, `domain`)",
            "CREATE TABLE IF NOT EXISTS `sync_tombstones` (`lane` INTEGER NOT NULL, `domain` INTEGER NOT NULL, `entity_id` TEXT NOT NULL, `record_key` TEXT NOT NULL, `lamport` INTEGER NOT NULL, `writer_id` TEXT NOT NULL, `writer_seq` INTEGER NOT NULL, `deleted_at_ms` INTEGER NOT NULL, PRIMARY KEY(`lane`, `domain`, `entity_id`, `record_key`))",
            "CREATE TABLE IF NOT EXISTS `sync_pending_mutations` (`lane` INTEGER NOT NULL, `domain` INTEGER NOT NULL, `entity_id` TEXT NOT NULL, `record_key` TEXT NOT NULL, `writer_id` TEXT NOT NULL, `writer_seq` INTEGER NOT NULL, `lamport` INTEGER NOT NULL, `dependency_key` TEXT NOT NULL, `payload` BLOB NOT NULL, PRIMARY KEY(`lane`, `domain`, `entity_id`, `record_key`, `writer_id`, `writer_seq`))",
            "CREATE INDEX IF NOT EXISTS `index_sync_pending_mutations_dependency_key` ON `sync_pending_mutations` (`dependency_key`)",
            "CREATE TABLE IF NOT EXISTS `sync_story_commit_nodes` (`commit_id` TEXT NOT NULL, `room_id` TEXT NOT NULL, `logical_turn_id` TEXT NOT NULL, `parent_commit_id` TEXT, PRIMARY KEY(`commit_id`))",
            "CREATE TABLE IF NOT EXISTS `session_local_workspace_bindings` (`session_id` TEXT NOT NULL, `workspace_id` TEXT, `local_path` TEXT NOT NULL, `updated_at_ms` INTEGER NOT NULL, PRIMARY KEY(`session_id`))",
            "CREATE TABLE IF NOT EXISTS `sync_cas_objects` (`sha256` TEXT NOT NULL, `byte_size` INTEGER NOT NULL, `state` INTEGER NOT NULL, PRIMARY KEY(`sha256`))",
            "CREATE TABLE IF NOT EXISTS `sync_cas_refs` (`domain` INTEGER NOT NULL, `owner_id` TEXT NOT NULL, `relative_path` TEXT NOT NULL, `sha256` TEXT NOT NULL, `byte_size` INTEGER NOT NULL, PRIMARY KEY(`domain`, `owner_id`, `relative_path`))",
            "CREATE INDEX IF NOT EXISTS `index_sync_cas_refs_sha256` ON `sync_cas_refs` (`sha256`)",
        )
        ddl.forEach { sql -> connection.prepare(sql).use { it.step() } }
    }

    override fun realtimeSyncDao(): RealtimeSyncDao = daoImpl

    override fun observeReplicaStateChanges(): Flow<Unit> = replicaChanges.asSharedFlow()

    override suspend fun <T> runSyncTransaction(block: suspend () -> T): T {
        if (coroutineContext[TxOwner] != null) return block()
        return mutex.withLock {
            execRaw("BEGIN IMMEDIATE")
            var committed = false
            try {
                val result = withContext(TxOwner()) { block() }
                execRaw("COMMIT")
                committed = true
                refreshFlowsLocked()
                result
            } finally {
                if (!committed) runCatching { execRaw("ROLLBACK") }
            }
        }
    }

    override suspend fun <T> withSyncReadSql(
        sql: String,
        args: Array<out Any?>,
        block: (SyncSqlReadRows) -> T,
    ): T = withConnection {
        connection.prepare(sql).use { statement ->
            statement.bindSyncSqlArguments(args)
            block(DesktopSyncSqlReadRows(statement))
        }
    }

    private suspend fun <T> withConnection(block: () -> T): T =
        if (coroutineContext[TxOwner] != null) block() else mutex.withLock { block() }

    private fun execRaw(sql: String, vararg args: Any?) {
        connection.prepare(sql).use { statement ->
            statement.bindSyncSqlArguments(args)
            statement.step()
        }
    }

    private fun refreshFlowsLocked() {
        pairedPeersFlow.value = queryListLocked("SELECT * FROM sync_paired_peers ORDER BY device_id") { it.toPairedPeer() }
        replicaChanges.tryEmit(Unit)
    }

    private fun <T> queryListLocked(sql: String, vararg args: Any?, mapper: (SQLiteStatement) -> T): List<T> =
        connection.prepare(sql).use { statement ->
            statement.bindSyncSqlArguments(args)
            buildList { while (statement.step()) add(mapper(statement)) }
        }

    override fun close() {
        connection.close()
    }

    private inner class SqliteRealtimeSyncDao : RealtimeSyncDao() {
        override suspend fun replicaState(): SyncReplicaStateEntity? = withConnection {
            queryListLocked("SELECT * FROM sync_replica_state WHERE id = 1") { s ->
                SyncReplicaStateEntity(
                    id = s.getLong(0).toInt(),
                    replicaEpoch = s.getText(1),
                    lamport = s.getLong(2),
                    writerSeq = s.getLong(3),
                    dataSeq = s.getLong(4),
                    secretSeq = s.getLong(5),
                    dataPrunedThrough = s.getLong(6),
                    secretPrunedThrough = s.getLong(7),
                    secretsEnabled = s.getLong(8) != 0L,
                    policyEpoch = s.getLong(9),
                    seedState = s.getLong(10).toInt(),
                )
            }.singleOrNull()
        }

        override suspend fun putReplicaState(state: SyncReplicaStateEntity) = withConnection {
            execRaw(
                """INSERT OR REPLACE INTO sync_replica_state (
                    id, replica_epoch, lamport, writer_seq, data_seq, secret_seq,
                    data_pruned_through, secret_pruned_through, secrets_enabled, policy_epoch, seed_state
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                state.id, state.replicaEpoch, state.lamport, state.writerSeq, state.dataSeq, state.secretSeq,
                state.dataPrunedThrough, state.secretPrunedThrough, state.secretsEnabled, state.policyEpoch, state.seedState,
            )
            replicaChanges.tryEmit(Unit)
            Unit
        }

        override fun observePairedPeers(): Flow<List<SyncPairedPeerEntity>> = pairedPeersFlow

        override suspend fun pairedPeer(deviceId: String): SyncPairedPeerEntity? = withConnection {
            queryListLocked("SELECT * FROM sync_paired_peers WHERE device_id = ?", deviceId) { it.toPairedPeer() }.singleOrNull()
        }

        override suspend fun putPairedPeer(peer: SyncPairedPeerEntity) = withConnection {
            execRaw(
                """INSERT OR REPLACE INTO sync_paired_peers (
                    device_id, spki_sha256, state, trust_generation, pair_id, transcript_hash,
                    pair_expires_at_ms, display_name, platform, sync_secrets_enabled, updated_at_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                peer.deviceId, peer.spkiSha256, peer.state, peer.trustGeneration, peer.pairId, peer.transcriptHash,
                peer.pairExpiresAtMs, peer.displayName, peer.platform, peer.syncSecretsEnabled, peer.updatedAtMs,
            )
            pairedPeersFlow.value = queryListLocked("SELECT * FROM sync_paired_peers ORDER BY device_id") { it.toPairedPeer() }
        }

        override suspend fun cursor(peerId: String, lane: Int): SyncPeerCursorEntity? = withConnection {
            queryListLocked("SELECT * FROM sync_peer_cursors WHERE peer_id = ? AND lane = ?", peerId, lane) { s ->
                SyncPeerCursorEntity(
                    peerId = s.getText(0),
                    lane = s.getLong(1).toInt(),
                    remoteEpoch = if (s.isNull(2)) null else s.getText(2),
                    appliedSeq = s.getLong(3),
                    localEpoch = s.getText(4),
                    ackedSeq = s.getLong(5),
                    updatedAtMs = s.getLong(6),
                )
            }.singleOrNull()
        }

        override suspend fun putCursor(cursor: SyncPeerCursorEntity) = withConnection {
            execRaw(
                """INSERT OR REPLACE INTO sync_peer_cursors (
                    peer_id, lane, remote_epoch, applied_seq, local_epoch, acked_seq, updated_at_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?)""",
                cursor.peerId, cursor.lane, cursor.remoteEpoch, cursor.appliedSeq, cursor.localEpoch, cursor.ackedSeq, cursor.updatedAtMs,
            )
        }

        override suspend fun deleteCursors(peerId: String) = withConnection {
            execRaw("DELETE FROM sync_peer_cursors WHERE peer_id = ?", peerId)
        }

        override suspend fun clearCursors() = withConnection {
            execRaw("DELETE FROM sync_peer_cursors")
        }

        override suspend fun minimumActiveAck(lane: Int, epoch: String, activeState: Int, secretLane: Boolean): Long? = withConnection {
            connection.prepare(
                """SELECT MIN(COALESCE(c.acked_seq, 0)) FROM sync_paired_peers p
                   LEFT JOIN sync_peer_cursors c ON c.peer_id = p.device_id AND c.lane = ? AND c.local_epoch = ?
                   WHERE p.state = ? AND (? = 0 OR p.sync_secrets_enabled = 1)""",
            ).use { s ->
                s.bindSyncSqlArguments(arrayOf(lane, epoch, activeState, secretLane))
                if (s.step() && !s.isNull(0)) s.getLong(0) else null
            }
        }

        override suspend fun appendLog(entry: SyncOpLogEntity) = withConnection {
            execRaw(
                """INSERT INTO sync_op_log (lane, seq, writer_id, writer_seq, lamport, domain, payload, created_at_ms)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                entry.lane, entry.seq, entry.writerId, entry.writerSeq, entry.lamport, entry.domain, entry.payload, entry.createdAtMs,
            )
        }

        override suspend fun pruneLog(lane: Int, through: Long) = withConnection {
            execRaw("DELETE FROM sync_op_log WHERE lane = ? AND seq <= ?", lane, through)
        }

        override suspend fun clearLog() = withConnection {
            execRaw("DELETE FROM sync_op_log")
        }

        override suspend fun putRecord(record: SyncRecordEntity) = withConnection {
            execRaw(
                """INSERT OR REPLACE INTO sync_records (
                    lane, domain, entity_id, record_key, lamport, writer_id, writer_seq, payload, projection_state
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                record.lane, record.domain, record.entityId, record.recordKey, record.lamport,
                record.writerId, record.writerSeq, record.payload, record.projectionState,
            )
        }

        override suspend fun deleteRecord(lane: Int, domain: Int, entity: String, record: String) = withConnection {
            execRaw(
                "DELETE FROM sync_records WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?",
                lane, domain, entity, record,
            )
        }

        override suspend fun clearRecords() = withConnection {
            execRaw("DELETE FROM sync_records")
        }

        override suspend fun markProjected(
            lane: Int, domain: Int, entity: String, record: String, lamport: Long, writerId: String, writerSeq: Long,
        ): Int = withConnection {
            execRaw(
                """UPDATE sync_records SET projection_state = 0 WHERE lane = ? AND domain = ?
                   AND entity_id = ? AND record_key = ? AND lamport = ?
                   AND writer_id = ? AND writer_seq = ? AND projection_state = 1""",
                lane, domain, entity, record, lamport, writerId, writerSeq,
            )
            queryListLocked("SELECT changes()") { it.getLong(0).toInt() }.single()
        }

        override suspend fun putTombstone(tombstone: SyncTombstoneEntity) = withConnection {
            execRaw(
                """INSERT OR REPLACE INTO sync_tombstones (
                    lane, domain, entity_id, record_key, lamport, writer_id, writer_seq, deleted_at_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                tombstone.lane, tombstone.domain, tombstone.entityId, tombstone.recordKey,
                tombstone.lamport, tombstone.writerId, tombstone.writerSeq, tombstone.deletedAtMs,
            )
        }

        override suspend fun deleteTombstone(lane: Int, domain: Int, entity: String, record: String) = withConnection {
            execRaw(
                "DELETE FROM sync_tombstones WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?",
                lane, domain, entity, record,
            )
        }

        override suspend fun hasCasTombstone(lane: Int, domain: Int, ownerId: String, relativePath: String): Boolean = withConnection {
            queryListLocked(
                "SELECT EXISTS(SELECT 1 FROM sync_tombstones WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?)",
                lane, domain, ownerId, relativePath,
            ) { it.getLong(0) != 0L }.single()
        }

        override suspend fun clearTombstones() = withConnection {
            execRaw("DELETE FROM sync_tombstones")
        }

        override suspend fun putPending(mutation: SyncPendingMutationEntity) = withConnection {
            execRaw(
                """INSERT INTO sync_pending_mutations (
                    lane, domain, entity_id, record_key, writer_id, writer_seq, lamport, dependency_key, payload
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(lane, domain, entity_id, record_key, writer_id, writer_seq) DO UPDATE SET
                    lamport = excluded.lamport,
                    dependency_key = excluded.dependency_key,
                    payload = excluded.payload""",
                mutation.lane, mutation.domain, mutation.entityId, mutation.recordKey,
                mutation.writerId, mutation.writerSeq, mutation.lamport, mutation.dependencyKey, mutation.payload,
            )
        }

        override suspend fun pendingIds(key: String, afterRowId: Long, allowSecret: Boolean, dataLane: Int): List<Long> = withConnection {
            queryListLocked(
                """SELECT rowid FROM sync_pending_mutations WHERE dependency_key = ? AND rowid > ?
                   AND (? = 1 OR lane = ?) ORDER BY rowid LIMIT 64""",
                key, afterRowId, allowSecret, dataLane,
            ) { it.getLong(0) }
        }

        override suspend fun deletePending(rowId: Long) = withConnection {
            execRaw("DELETE FROM sync_pending_mutations WHERE rowid = ?", rowId)
        }

        override suspend fun deleteSupersededPending(
            lane: Int, domain: Int, entity: String, record: String, lamport: Long, writerId: String, writerSeq: Long,
        ) = withConnection {
            execRaw(
                """DELETE FROM sync_pending_mutations WHERE lane = ? AND domain = ? AND entity_id = ?
                   AND record_key = ? AND (lamport < ? OR (lamport = ?
                   AND (writer_id < ? OR (writer_id = ? AND writer_seq <= ?))))""",
                lane, domain, entity, record, lamport, lamport, writerId, writerId, writerSeq,
            )
        }

        override suspend fun clearPending() = withConnection {
            execRaw("DELETE FROM sync_pending_mutations")
        }

        override suspend fun storyCommit(commitId: String): SyncStoryCommitNodeEntity? = withConnection {
            queryListLocked("SELECT * FROM sync_story_commit_nodes WHERE commit_id = ?", commitId) { s ->
                SyncStoryCommitNodeEntity(s.getText(0), s.getText(1), s.getText(2), if (s.isNull(3)) null else s.getText(3))
            }.singleOrNull()
        }

        override suspend fun storyCommits(roomId: String, logicalTurnId: String): List<SyncStoryCommitNodeEntity> = withConnection {
            queryListLocked(
                "SELECT * FROM sync_story_commit_nodes WHERE room_id = ? AND logical_turn_id = ? ORDER BY commit_id",
                roomId, logicalTurnId,
            ) { s -> SyncStoryCommitNodeEntity(s.getText(0), s.getText(1), s.getText(2), if (s.isNull(3)) null else s.getText(3)) }
        }

        override suspend fun storyChildren(parentCommitId: String): List<SyncStoryCommitNodeEntity> = withConnection {
            queryListLocked(
                "SELECT * FROM sync_story_commit_nodes WHERE parent_commit_id = ? ORDER BY commit_id",
                parentCommitId,
            ) { s -> SyncStoryCommitNodeEntity(s.getText(0), s.getText(1), s.getText(2), if (s.isNull(3)) null else s.getText(3)) }
        }

        override suspend fun putStoryCommit(node: SyncStoryCommitNodeEntity) = withConnection {
            execRaw(
                "INSERT OR REPLACE INTO sync_story_commit_nodes (commit_id, room_id, logical_turn_id, parent_commit_id) VALUES (?, ?, ?, ?)",
                node.commitId, node.roomId, node.logicalTurnId, node.parentCommitId,
            )
        }

        override suspend fun clearStoryCommits() = withConnection {
            execRaw("DELETE FROM sync_story_commit_nodes")
        }

        override suspend fun workspaceBinding(sessionId: String): SessionLocalWorkspaceBindingEntity? = withConnection {
            queryListLocked("SELECT * FROM session_local_workspace_bindings WHERE session_id = ?", sessionId) { s ->
                SessionLocalWorkspaceBindingEntity(s.getText(0), if (s.isNull(1)) null else s.getText(1), s.getText(2), s.getLong(3))
            }.singleOrNull()
        }

        override suspend fun putWorkspaceBinding(binding: SessionLocalWorkspaceBindingEntity) = withConnection {
            execRaw(
                "INSERT OR REPLACE INTO session_local_workspace_bindings (session_id, workspace_id, local_path, updated_at_ms) VALUES (?, ?, ?, ?)",
                binding.sessionId, binding.workspaceId, binding.localPath, binding.updatedAtMs,
            )
        }

        override suspend fun deleteWorkspaceBinding(sessionId: String) = withConnection {
            execRaw("DELETE FROM session_local_workspace_bindings WHERE session_id = ?", sessionId)
        }

        override suspend fun clearWorkspaceBindings() = withConnection {
            execRaw("DELETE FROM session_local_workspace_bindings")
        }

        override suspend fun casObject(sha256: String): SyncCasObjectEntity? = withConnection {
            queryListLocked("SELECT * FROM sync_cas_objects WHERE sha256 = ?", sha256) { s ->
                SyncCasObjectEntity(s.getText(0), s.getLong(1), s.getLong(2).toInt())
            }.singleOrNull()
        }

        override suspend fun putCasObject(value: SyncCasObjectEntity) = withConnection {
            execRaw("INSERT OR REPLACE INTO sync_cas_objects (sha256, byte_size, state) VALUES (?, ?, ?)", value.sha256, value.byteSize, value.state)
        }

        override suspend fun insertCasObjectIfAbsent(value: SyncCasObjectEntity): Long = withConnection {
            execRaw("INSERT OR IGNORE INTO sync_cas_objects (sha256, byte_size, state) VALUES (?, ?, ?)", value.sha256, value.byteSize, value.state)
            if (queryListLocked("SELECT changes()") { it.getLong(0) }.single() == 0L) -1L
            else queryListLocked("SELECT last_insert_rowid()") { it.getLong(0) }.single()
        }

        override suspend fun casRefs(domain: Int, ownerId: String): List<SyncCasRefEntity> = withConnection {
            queryListLocked(
                "SELECT * FROM sync_cas_refs WHERE domain = ? AND owner_id = ? ORDER BY relative_path",
                domain, ownerId,
            ) { it.toCasRef() }
        }

        override suspend fun casRefsForObject(sha256: String): List<SyncCasRefEntity> = withConnection {
            queryListLocked(
                "SELECT * FROM sync_cas_refs WHERE sha256 = ? ORDER BY domain, owner_id, relative_path",
                sha256,
            ) { it.toCasRef() }
        }

        override suspend fun insertCasRefIfAbsent(ref: SyncCasRefEntity): Long = withConnection {
            execRaw(
                "INSERT OR IGNORE INTO sync_cas_refs (domain, owner_id, relative_path, sha256, byte_size) VALUES (?, ?, ?, ?, ?)",
                ref.domain, ref.ownerId, ref.relativePath, ref.sha256, ref.byteSize,
            )
            if (queryListLocked("SELECT changes()") { it.getLong(0) }.single() == 0L) -1L
            else queryListLocked("SELECT last_insert_rowid()") { it.getLong(0) }.single()
        }

        override suspend fun putCasRef(ref: SyncCasRefEntity) = withConnection {
            execRaw(
                "INSERT OR REPLACE INTO sync_cas_refs (domain, owner_id, relative_path, sha256, byte_size) VALUES (?, ?, ?, ?, ?)",
                ref.domain, ref.ownerId, ref.relativePath, ref.sha256, ref.byteSize,
            )
        }

        override suspend fun deleteCasRef(domain: Int, ownerId: String, relativePath: String) = withConnection {
            execRaw(
                "DELETE FROM sync_cas_refs WHERE domain = ? AND owner_id = ? AND relative_path = ?",
                domain, ownerId, relativePath,
            )
        }

        override suspend fun clearCasRefs() = withConnection {
            execRaw("DELETE FROM sync_cas_refs")
        }

        override suspend fun record(lane: Int, domain: Int, entity: String, key: String): SyncRecordEntity? = withConnection {
            queryListLocked(
                "SELECT * FROM sync_records WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?",
                lane, domain, entity, key,
            ) { it.toRecord() }.singleOrNull()
        }

        override suspend fun pendingProjection(lane: Int, domain: Int): List<SyncRecordEntity> = withConnection {
            queryListLocked(
                "SELECT * FROM sync_records WHERE lane = ? AND domain = ? AND projection_state = 1 ORDER BY entity_id, record_key",
                lane, domain,
            ) { it.toRecord() }
        }

        override suspend fun unshadowedTombstones(lane: Int, domain: Int): List<SyncTombstoneEntity> = withConnection {
            queryListLocked(
                """SELECT t.* FROM sync_tombstones t WHERE t.lane = ? AND t.domain = ?
                   AND NOT EXISTS (SELECT 1 FROM sync_records r WHERE r.lane = t.lane AND r.domain = t.domain
                       AND r.entity_id = t.entity_id AND r.record_key = t.record_key)
                   ORDER BY t.entity_id, t.record_key""",
                lane, domain,
            ) { s ->
                SyncTombstoneEntity(
                    s.getLong(0).toInt(), s.getLong(1).toInt(), s.getText(2), s.getText(3),
                    s.getLong(4), s.getText(5), s.getLong(6), s.getLong(7),
                )
            }
        }

        override suspend fun missingCasObjects(): List<SyncCasObjectEntity> = withConnection {
            queryListLocked("SELECT * FROM sync_cas_objects WHERE state IN (0, 1) ORDER BY sha256") { s ->
                SyncCasObjectEntity(s.getText(0), s.getLong(1), s.getLong(2).toInt())
            }
        }
    }

    private fun SQLiteStatement.toPairedPeer() = SyncPairedPeerEntity(
        deviceId = getText(0),
        spkiSha256 = getBlob(1),
        state = getLong(2).toInt(),
        trustGeneration = getLong(3),
        pairId = if (isNull(4)) null else getText(4),
        transcriptHash = if (isNull(5)) null else getBlob(5),
        pairExpiresAtMs = if (isNull(6)) null else getLong(6),
        displayName = if (isNull(7)) null else getText(7),
        platform = if (isNull(8)) null else getText(8),
        syncSecretsEnabled = getLong(9) != 0L,
        updatedAtMs = getLong(10),
    )

    private fun SQLiteStatement.toCasRef() = SyncCasRefEntity(
        domain = getLong(0).toInt(),
        ownerId = getText(1),
        relativePath = getText(2),
        sha256 = getText(3),
        byteSize = getLong(4),
    )

    private fun SQLiteStatement.toRecord() = SyncRecordEntity(
        lane = getLong(0).toInt(),
        domain = getLong(1).toInt(),
        entityId = getText(2),
        recordKey = getText(3),
        lamport = getLong(4),
        writerId = getText(5),
        writerSeq = getLong(6),
        payload = getBlob(7),
        projectionState = getLong(8).toInt(),
    )
}
