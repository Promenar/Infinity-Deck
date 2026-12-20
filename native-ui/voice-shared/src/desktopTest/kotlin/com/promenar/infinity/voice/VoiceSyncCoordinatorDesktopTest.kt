package com.promenar.infinity.voice

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DialTrust
import com.promenar.infinity.data.sync.realtime.DiscoveryEvent
import com.promenar.infinity.data.sync.realtime.DiscoveryLease
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.LanListener
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.ListenerTls
import com.promenar.infinity.data.sync.realtime.LocalEndpoint
import com.promenar.infinity.data.sync.realtime.LocalMutationBatch
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import com.promenar.infinity.data.sync.realtime.PairingTarget
import com.promenar.infinity.data.sync.realtime.PeerDiscovery
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncLink
import com.promenar.infinity.data.sync.realtime.SyncPeerNowResult
import com.promenar.infinity.data.sync.realtime.TransportProvider
import com.promenar.infinity.data.sync.realtime.discovery.REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.discovery.VOICE_REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.transport.LanSockets
import com.promenar.infinity.data.sync.realtime.trust.RealtimePairingQrPayload
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.recording.RecordingAudioSyncState
import com.promenar.infinity.recording.RecordingHotword
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingOrganizeSource
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSegment
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingSyncMode
import com.promenar.infinity.recording.RecordingVoicePerson
import com.promenar.infinity.recording.RecordingVoiceSample
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.contracts.RecordingArchiveInfo
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioMetadata
import com.promenar.infinity.recording.recordingStoreWithPreferences
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.brand.createVoiceDesktopPlatformPaths
import com.promenar.infinity.voice.runtime.createDesktopVoiceRuntimeGraph
import com.promenar.infinity.voice.sync.VoiceSyncCoordinator
import com.promenar.infinity.voice.sync.createDesktopVoiceSyncDatabase
import com.promenar.infinity.voice.sync.createInMemoryDesktopVoiceSyncDatabase
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class VoiceSyncCoordinatorDesktopTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `真实双节点 Room VoiceSyncDatabase 与 VoiceSyncCoordinator 验证协议隔离、拒绝 Deck 二维码与非录音域、完成 mTLS 配对及录音加 M4A 实时复制`() =
        runBlocking {
            withTimeout(30_000) {
                // 1. 核验 Voice 与 Deck 服务发现类型及二维码前缀严格物理隔离
                assertThat(VoiceBrandConfig.Default.mdnsServiceType).isEqualTo(VOICE_REALTIME_SYNC_SERVICE_TYPE)
                assertThat(VOICE_REALTIME_SYNC_SERVICE_TYPE).isEqualTo("_infvoice-sync._tcp.local.")
                assertThat(VOICE_REALTIME_SYNC_SERVICE_TYPE).isNotEqualTo(REALTIME_SYNC_SERVICE_TYPE)
                assertThat(VoiceBrandConfig.Default.pairingQrPrefix).isEqualTo(RealtimePairingQrPayload.VOICE_PREFIX)
                assertThat(RealtimePairingQrPayload.VOICE_PREFIX).isEqualTo("infinityvoice://realtime-pair/v1/")
                assertThat(RealtimePairingQrPayload.VOICE_PREFIX).isNotEqualTo(RealtimePairingQrPayload.PREFIX)

                // 试图将 Deck 服务类型或二维码前缀混入 VoiceSyncCoordinator 必须在构造期立即拒绝
                val guardDb = createInMemoryDesktopVoiceSyncDatabase()
                try {
                    val guardRoot = Files.createDirectories(tempDir.resolve("guard"))
                    val guardPrefs = DesktopKeyValueStoreFactory(guardRoot.resolve("prefs").toFile().apply { mkdirs() })
                    val guardStore = recordingStoreWithPreferences(
                        guardRoot.resolve("rec").toFile().apply { mkdirs() },
                        guardPrefs.open("rec_defaults"),
                    )
                    Rfc1918LoopbackTransport(octet = 99).use { guardTransport ->
                        assertThrows<IllegalArgumentException> {
                            VoiceSyncCoordinator(
                                database = guardDb,
                                preferences = guardPrefs,
                                secretStore = MemorySecretStore(),
                                recordingStore = guardStore,
                                hotwordStore = RecordingHotwordStore(guardRoot.resolve("hw.json").toFile()),
                                voiceStore = RecordingVoiceStore(guardRoot.resolve("vp.json").toFile()),
                                transport = guardTransport,
                                brand = VoiceBrandConfig(mdnsServiceType = REALTIME_SYNC_SERVICE_TYPE),
                                casRoot = guardRoot.resolve("cas"),
                                platform = "macOS",
                                discovery = RecordingServiceTypeDiscovery(REALTIME_SYNC_SERVICE_TYPE),
                            )
                        }
                    }
                } finally {
                    guardDb.close()
                }

                // 2. 启动双节点真实 Room VoiceSyncDatabase（文件库 + 内存库各一）与 RFC1918 192.168.77.<octet>/24 映射传输层
                VoiceLoopbackPeerNode(
                    root = tempDir.resolve("node-alpha"),
                    octet = 21,
                    deviceName = "Infinity Voice MacBook",
                    useFileDatabase = true,
                ).use { nodeA ->
                    VoiceLoopbackPeerNode(
                        root = tempDir.resolve("node-beta"),
                        octet = 22,
                        deviceName = "Infinity Voice Pixel",
                        useFileDatabase = false,
                    ).use { nodeB ->
                        // 播种验证：节点甲在同步启动前已有一条历史录音，配对后应自动基准同步至节点乙
                        val seededId = UUID.randomUUID().toString()
                        val seededM4a = "seeded-aac-m4a-payload-alpha".encodeToByteArray()
                        nodeA.writeCompletedRecording(
                            sessionId = seededId,
                            title = "启动前既有历史录音",
                            transcriptLine = "第一条离线录制内容",
                            m4aBytes = seededM4a,
                        )
                        nodeA.hotwordStore.write(
                            listOf(RecordingHotword(id = "hw-seed", text = "Infinity Voice", spoken = "无界语音")),
                        )

                        nodeA.coordinator.start()
                        nodeB.coordinator.start()

                        withTimeout(3_000) {
                            while (!nodeA.discovery.publishedServiceTypes.contains(VOICE_REALTIME_SYNC_SERVICE_TYPE) ||
                                !nodeB.discovery.publishedServiceTypes.contains(VOICE_REALTIME_SYNC_SERVICE_TYPE)
                            ) {
                                delay(20)
                            }
                        }
                        assertThat(nodeA.discovery.publishedServiceTypes).contains(VOICE_REALTIME_SYNC_SERVICE_TYPE)
                        assertThat(nodeB.discovery.publishedServiceTypes).contains(VOICE_REALTIME_SYNC_SERVICE_TYPE)

                        while (runCatching { nodeB.coordinator.generatePairingQr() }.isFailure) {
                            delay(25)
                        }
                        val voiceQr = nodeB.coordinator.generatePairingQr()
                        assertThat(voiceQr.qrUri).startsWith("infinityvoice://realtime-pair/v1/")
                        // Deck 解码器必须拒绝 Voice 二维码；Voice 协调器也必须明确拒绝 Deck 二维码！
                        assertThat(RealtimePairingQrPayload.decode(voiceQr.qrUri, RealtimePairingQrPayload.PREFIX)).isNull()
                        val deckQrUri = voiceQr.qrUri.replaceFirst(
                            RealtimePairingQrPayload.VOICE_PREFIX,
                            RealtimePairingQrPayload.PREFIX,
                        )
                        val rejectDeckQr = assertThrows<IllegalArgumentException> {
                            nodeA.coordinator.beginPairing(PairingTarget.QrUri(deckQrUri))
                        }
                        assertThat(rejectDeckQr.message).contains("Infinity Deck")

                        // 3. 执行真实 mTLS SAS 安全码配对
                        val pairId = nodeA.coordinator.beginPairing(PairingTarget.QrUri(voiceQr.qrUri))
                        withTimeout(6_000) {
                            while (nodeA.coordinator.status.value.activePairing == null ||
                                nodeB.coordinator.status.value.activePairing == null
                            ) {
                                delay(20)
                            }
                        }
                        val sasA = checkNotNull(nodeA.coordinator.status.value.activePairing).securityCode
                        val sasB = checkNotNull(nodeB.coordinator.status.value.activePairing).securityCode
                        assertThat(sasA).isEqualTo(sasB)

                        val confirmA = async { nodeA.coordinator.confirmPairing(pairId, accepted = true) }
                        val confirmB = async { nodeB.coordinator.confirmPairing(pairId, accepted = true) }
                        confirmA.await()
                        confirmB.await()

                        withTimeout(8_000) {
                            while (nodeA.coordinator.status.value.connectedPeerIds.isEmpty() ||
                                nodeB.coordinator.status.value.connectedPeerIds.isEmpty()
                            ) {
                                delay(25)
                            }
                        }

                        // 4. 验证非录音领域变更与非录音 CAS 对象被严格拒绝（单域隔离）
                        assertThrows<IOException> {
                            nodeA.coordinator.engine.commitLocalMutations(
                                LocalMutationBatch(
                                    lane = SyncLane.DATA,
                                    domain = SyncDomain.SESSION,
                                    mutations = listOf(
                                        Mutation(
                                            lane = SyncLane.DATA,
                                            domain = SyncDomain.SESSION,
                                            entityId = "deck-chat-session",
                                            recordKey = "__meta__",
                                            version = LamportVersion(0L, DeviceId("0".repeat(64)), 0L),
                                            payload = """{"title":"forbidden"}""".encodeToByteArray(),
                                        ),
                                    ),
                                ),
                            )
                        }
                        val illegalCasFile = Files.write(tempDir.resolve("bad.bin"), byteArrayOf(1, 2, 3))
                        assertThrows<IllegalArgumentException> {
                            nodeA.coordinator.engine.ingestSmallObject(
                                ownerId = "workspace-1",
                                relativePath = "notes.md",
                                sourceFile = illegalCasFile,
                            )
                        }

                        // 5. 等待播种的历史录音、M4A 与热词自动同步至节点乙
                        withTimeout(8_000) {
                            while (nodeB.recordingStore.readSession(seededId) == null ||
                                !nodeB.recordingStore.archiveAudio(seededId).isFile ||
                                nodeB.hotwordStore.read().isEmpty()
                            ) {
                                delay(30)
                            }
                        }
                        assertThat(nodeB.recordingStore.readSession(seededId)?.title).isEqualTo("启动前既有历史录音")
                        assertThat(nodeB.recordingStore.archiveAudio(seededId).readBytes()).isEqualTo(seededM4a)
                        assertThat(nodeB.hotwordStore.read().map { it.text }).containsExactly("Infinity Voice")

                        // 6. 节点甲新增一条实时完成的录音会话 + audio.m4a + 加密通道声纹，调用 notifyLocalRecordingChanged 实时复制到节点乙
                        val liveId = UUID.randomUUID().toString()
                        val liveM4a = "realtime-voice-m4a-aac-frames-2026".encodeToByteArray()
                        nodeA.writeCompletedRecording(
                            sessionId = liveId,
                            title = "产品周会实时同步测试",
                            transcriptLine = "确认单域录音同步与 M4A CAS 物化通过",
                            m4aBytes = liveM4a,
                        )
                        nodeA.voiceStore.write(
                            listOf(
                                RecordingVoicePerson(
                                    id = "vp-1",
                                    name = "主持人周工",
                                    samples = listOf(
                                        RecordingVoiceSample(
                                            id = "sample-1",
                                            source = "录入",
                                            durationMs = 2_800L,
                                            createdAt = 1_700_000_000_000L,
                                            embedding = List(192) { 0.05f },
                                        ),
                                    ),
                                ),
                            ),
                        )
                        nodeA.coordinator.notifyLocalRecordingChanged(sessionId = liveId, deleted = false)
                        nodeA.coordinator.notifyLocalVoiceprintsChanged()

                        withTimeout(8_000) {
                            while (nodeB.recordingStore.readSession(liveId) == null ||
                                !nodeB.recordingStore.archiveAudio(liveId).isFile ||
                                nodeB.voiceStore.read().isEmpty()
                            ) {
                                delay(30)
                            }
                        }

                        val replicatedSession = checkNotNull(nodeB.recordingStore.readSession(liveId))
                        assertThat(replicatedSession.title).isEqualTo("产品周会实时同步测试")
                        assertThat(replicatedSession.segments.single().text)
                            .isEqualTo("确认单域录音同步与 M4A CAS 物化通过")
                        assertThat(replicatedSession.audio.availability).isEqualTo(RecordingAudioAvailability.ARCHIVE_ONLY)
                        assertThat(nodeB.recordingStore.archiveAudio(liveId).readBytes()).isEqualTo(liveM4a)
                        assertThat(nodeB.coordinator.audioSyncStates.value[liveId]).isEqualTo(RecordingAudioSyncState.READY)
                        assertThat(nodeB.voiceStore.read().map { it.name }).containsExactly("主持人周工")

                        // 7. 验证节点乙切换为 TEXT_ONLY 同步模式时，新录音仅同步文字快照而不拉取 M4A
                        nodeB.coordinator.setRecordingSyncMode(RecordingSyncMode.TEXT_ONLY)
                        val textOnlyId = UUID.randomUUID().toString()
                        nodeA.writeCompletedRecording(
                            sessionId = textOnlyId,
                            title = "仅文字模式录音",
                            transcriptLine = "省流量仅同步转写稿",
                            m4aBytes = "m4a-should-not-pull-in-text-only".encodeToByteArray(),
                        )
                        nodeA.coordinator.notifyLocalRecordingChanged(sessionId = textOnlyId, deleted = false)

                        withTimeout(8_000) {
                            while (nodeB.recordingStore.readSession(textOnlyId) == null) {
                                delay(30)
                            }
                        }
                        delay(150)
                        assertThat(nodeB.recordingStore.readSession(textOnlyId)?.title).isEqualTo("仅文字模式录音")
                        assertThat(nodeB.recordingStore.archiveAudio(textOnlyId).exists()).isFalse()
                        assertThat(nodeB.coordinator.audioSyncStates.value[textOnlyId])
                            .isEqualTo(RecordingAudioSyncState.TEXT_ONLY)

                        // 8. 验证删除墓碑实时同步与手动立即同步
                        nodeA.recordingStore.delete(liveId)
                        nodeA.coordinator.notifyLocalRecordingChanged(sessionId = liveId, deleted = true)
                        withTimeout(8_000) {
                            while (nodeB.recordingStore.readSession(liveId) != null) {
                                delay(30)
                            }
                        }
                        val peerBDeviceId = nodeA.coordinator.status.value.pairedPeers.single().deviceId
                        val syncResult = nodeA.coordinator.syncPeerNow(peerBDeviceId)
                        assertThat(syncResult).isIn(
                            listOf(SyncPeerNowResult.AlignedUpToDate, SyncPeerNowResult.SyncedChanges),
                        )
                    }
                }
            }
        }

    @Test
    fun `createDesktopVoiceRuntimeGraph 使用独立 InfinityVoice 目录一键装配完整零 UI 运行时图`() = runBlocking {
        val isolatedHome = tempDir.resolve("fake-home").toFile().apply { mkdirs() }
        val paths = createVoiceDesktopPlatformPaths(homeDir = isolatedHome)
        assertThat(paths.filesDir.absolutePath).contains("InfinityVoice")
        assertThat(paths.filesDir.absolutePath).doesNotContain("Infinity Deck")

        Rfc1918LoopbackTransport(octet = 55).use { loopbackTransport ->
            createDesktopVoiceRuntimeGraph(
                paths = paths,
                secrets = MemorySecretStore(),
                syncDatabase = createInMemoryDesktopVoiceSyncDatabase(),
                transport = loopbackTransport,
                discovery = RecordingServiceTypeDiscovery(VOICE_REALTIME_SYNC_SERVICE_TYPE),
                localInferenceEngineFactory = { null },
            ).use { graph ->
                assertThat(graph.brand.displayName).isEqualTo("Infinity Voice")
                assertThat(graph.brand.applicationId).isEqualTo("com.promenar.infinity.voice")
                assertThat(graph.brand.openUri).isEqualTo("infinityvoice://recording")
                assertThat(graph.onboardingStore.current().completed).isFalse()
                assertThat(graph.modelCenter.state.value.cards).hasSize(4)
            }
        }
    }
}

private class VoiceLoopbackPeerNode(
    root: Path,
    octet: Int,
    deviceName: String,
    useFileDatabase: Boolean,
) : AutoCloseable {
    private val nodeRoot = Files.createDirectories(root)
    val recordingsDir = nodeRoot.resolve("recordings").toFile().apply { mkdirs() }
    private val prefsDir = nodeRoot.resolve("prefs").toFile().apply { mkdirs() }
    val preferences = DesktopKeyValueStoreFactory(prefsDir)
    val secrets = MemorySecretStore()
    val database = if (useFileDatabase) {
        createDesktopVoiceSyncDatabase(nodeRoot.resolve("db/voice_sync.db").toFile())
    } else {
        createInMemoryDesktopVoiceSyncDatabase()
    }
    val recordingStore: RecordingStore = recordingStoreWithPreferences(
        root = recordingsDir,
        preferences = preferences.open("recording_defaults"),
        savedLanguage = { RecordingLanguage.Chinese },
    )
    val hotwordStore = RecordingHotwordStore(nodeRoot.resolve(RecordingHotwordStore.FILE_NAME).toFile())
    val voiceStore = RecordingVoiceStore(nodeRoot.resolve(RecordingVoiceStore.FILE_NAME).toFile())
    val transport = Rfc1918LoopbackTransport(octet = octet)
    val discovery = RecordingServiceTypeDiscovery(VOICE_REALTIME_SYNC_SERVICE_TYPE)
    val projections = CopyOnWriteArrayList<Set<String>>()

    val coordinator = VoiceSyncCoordinator(
        database = database,
        preferences = preferences,
        secretStore = secrets,
        recordingStore = recordingStore,
        hotwordStore = hotwordStore,
        voiceStore = voiceStore,
        transport = transport,
        brand = VoiceBrandConfig.Default,
        casRoot = nodeRoot.resolve("cas"),
        deviceName = deviceName,
        platform = "macOS",
        discovery = discovery,
        onProjectionApplied = { report -> projections += report.touchedSessionIds },
    )

    suspend fun writeCompletedRecording(
        sessionId: String,
        title: String,
        transcriptLine: String,
        m4aBytes: ByteArray,
    ) {
        val dir = recordingsDir.resolve(sessionId).apply { mkdirs() }
        val m4aFile = dir.resolve("audio.m4a").apply { writeBytes(m4aBytes) }
        val session = RecordingSession(
            id = sessionId,
            createdAt = 1_700_000_100_000L,
            title = title,
            phase = RecordingPhase.Finished,
            audioBytes = 32_000L,
            segments = listOf(RecordingSegment(0L, 1_000L, transcriptLine)),
            organized = "## $title\n- $transcriptLine",
            organizedSource = RecordingOrganizeSource(
                cloud = false,
                model = "Qwen3-1.7B.gguf",
                completedAt = 1_700_000_200_000L,
            ),
            audio = RecordingAudioMetadata(
                audioRevision = 1L,
                representationRevision = 1L,
                availability = RecordingAudioAvailability.ARCHIVE_ONLY,
                archive = RecordingArchiveInfo(
                    format = RecordingAudioFormat.M4A_AAC_LC,
                    audioRevision = 1L,
                    pcmFrameCount = 16_000L,
                    encodedBytes = m4aFile.length(),
                    sha256 = Sha256Utils.hash(m4aBytes),
                    createdAtEpochMs = 1_700_000_200_000L,
                    targetBitrate = 48_000,
                    verificationVersion = 1,
                ),
            ),
        )
        recordingStore.write(session)
    }

    override fun close() {
        coordinator.close()
        transport.close()
        database.close()
    }
}

/**
 * 将 RFC1918 私有局域网地址 `192.168.77.<octet>/24` 映射至本机 `127.0.0.1` 套接字，
 * 满足 `LanAddressPolicy` 对非回环局域网路径的校验（绝不把 `127.0.0.1` 直接暴露为 [LanPath]）。
 */
private class Rfc1918LoopbackTransport(octet: Int) : TransportProvider, AutoCloseable {
    private val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
    private val sockets = LanSockets { _, endpoint -> endpoint.addressBytes.contentEquals(loopback.address) }
    private val virtualLanPath = LanPath(
        interfaceIndex = 10,
        interfaceName = "en-voice-test",
        localAddress = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 77, octet.toByte())),
        prefixLength = 24,
        networkGeneration = 0L,
        isWifi = true,
        isIpv6LinkLocal = false,
    )

    init {
        sockets.replacePaths(listOf(virtualLanPath.copy(localAddress = loopback, prefixLength = 8)))
    }

    private val boundLoopbackPath = sockets.paths.value.single()
    override val paths: StateFlow<List<LanPath>> = MutableStateFlow(
        listOf(virtualLanPath.copy(networkGeneration = boundLoopbackPath.networkGeneration)),
    )

    override suspend fun listen(path: LanPath, tls: ListenerTls): LanListener {
        val raw = sockets.listen(boundLoopbackPath, tls)
        val exposedPath = path
        return object : LanListener by raw {
            override val path: LanPath = exposedPath
            override suspend fun accept(): SyncLink = raw.accept().let { link ->
                object : SyncLink by link {
                    override val localPath: LanPath = exposedPath
                }
            }
        }
    }

    override suspend fun dial(path: LanPath, endpoint: NumericEndpoint, trust: DialTrust): SyncLink {
        val raw = sockets.dial(
            boundLoopbackPath,
            NumericEndpoint(loopback.address, endpoint.port),
            trust,
        ) { Socket(Proxy.NO_PROXY) }
        val exposedPath = path
        return object : SyncLink by raw {
            override val localPath: LanPath = exposedPath
            override val remoteEndpoint: NumericEndpoint = endpoint
        }
    }

    override fun close() {
        sockets.close()
    }
}

private class RecordingServiceTypeDiscovery(val serviceType: String) : PeerDiscovery {
    val publishedServiceTypes = CopyOnWriteArrayList<String>()

    override fun browse(path: LanPath): Flow<DiscoveryEvent> = emptyFlow()

    override suspend fun publish(path: LanPath, endpoint: LocalEndpoint): DiscoveryLease {
        publishedServiceTypes += serviceType
        return object : DiscoveryLease {
            override val serviceInstance: String = "${serviceType.substringBefore('.').trimStart('_')}-test"
            override val path: LanPath = path
            override fun close() = Unit
        }
    }
}

private class MemorySecretStore : SecretStore {
    private val map = ConcurrentHashMap<SecretId, ByteArray>()
    override fun put(id: SecretId, value: ByteArray) { map[id] = value.copyOf() }
    override fun get(id: SecretId): ByteArray? = map[id]?.copyOf()
    override fun contains(id: SecretId): Boolean = map.containsKey(id)
    override fun ids(): Set<SecretId> = map.keys.toSet()
    override fun remove(id: SecretId) { map.remove(id)?.fill(0) }
}
