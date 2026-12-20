package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.cas.CasManifestDomainApplier
import com.promenar.infinity.data.sync.realtime.cas.CasOwnerObjectPolicy
import com.promenar.infinity.data.sync.realtime.cas.SmallObjectStore
import com.promenar.infinity.data.sync.realtime.protocol.RealtimeReplicationSession
import com.promenar.infinity.data.sync.realtime.protocol.RealtimeWireProtocol
import com.promenar.infinity.data.sync.realtime.protocol.WireCursor
import com.promenar.infinity.data.sync.realtime.protocol.WireFrame
import com.promenar.infinity.data.sync.realtime.protocol.WirePolicy
import com.promenar.infinity.data.sync.realtime.protocol.wipe
import com.promenar.infinity.data.sync.realtime.store.OutboundMutationNormalizer
import com.promenar.infinity.data.sync.realtime.store.RealtimeSyncDatabase
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.SecretPayloadAead
import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import com.promenar.infinity.data.sync.realtime.transport.PAIRING_WINDOW_MS
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.data.sync.realtime.transport.closeQuietly
import com.promenar.infinity.data.sync.realtime.transport.compareUnsignedBytes
import com.promenar.infinity.data.sync.realtime.transport.unscopedAddress
import com.promenar.infinity.data.sync.realtime.trust.PairingProtocol
import com.promenar.infinity.data.sync.realtime.trust.PairingQrTokenRegistry
import com.promenar.infinity.data.sync.realtime.trust.RealtimePairingQrPayload
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.recording.RecordingSyncMode
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 宿主向通用实时同步引擎挂载的可选业务生命周期钩子（播种、投影包装与本机增量捕获）。
 * 单域轻量宿主（如 Infinity Voice）可仅实现播种与投影回调，无需依赖 Deck 多域注册表。
 */
interface RealtimeSyncLifecycleHooks {
    suspend fun onSeedAndInitialize(store: RoomSyncOpLogStore, localDeviceId: DeviceId) {
        store.seedExistingRecords { emptyList() }
    }

    fun wrapStoreWithProjection(store: RoomSyncOpLogStore): SyncOpLogStore = store

    fun startLocalCapture(scope: CoroutineScope, store: RoomSyncOpLogStore, localDeviceId: DeviceId, onFailure: () -> Unit) = Unit

    suspend fun stopLocalCapture() = Unit

    suspend fun captureLocalChangesOnce(store: RoomSyncOpLogStore, localDeviceId: DeviceId) = Unit

    fun requestImmediateCapture() = Unit

    object Noop : RealtimeSyncLifecycleHooks
}

/**
 * 零 `InfinityDatabase` 耦合的可复用局域网实时同步连接、配对与复制编排引擎基座。
 *
 * 通过 [RealtimeSyncDatabase]、参数化 [PeerDiscovery]（如 `_infd-sync._tcp.local.` / `_infvoice-sync._tcp.local.`）
 * 与可插拔 [DomainApplier] 集合同时支持多域与单域（Infinity Voice 录音同步）场景。
 */
class RealtimeSyncEngine(
    private val database: RealtimeSyncDatabase,
    preferences: KeyValueStoreFactory,
    secretStore: SecretStore,
    private val transport: TransportProvider,
    private val discovery: PeerDiscovery,
    casRoot: Path,
    ownerRootResolver: (ownerId: String) -> Path?,
    deviceName: String,
    platform: String,
    appliers: Map<SyncDomain, DomainApplier> = emptyMap(),
    private val outboundNormalizer: OutboundMutationNormalizer = OutboundMutationNormalizer.PassThrough,
    private val lifecycleHooks: RealtimeSyncLifecycleHooks = RealtimeSyncLifecycleHooks.Noop,
    private val qrUriPrefix: String = RealtimePairingQrPayload.PREFIX,
    defaultDeviceLabel: String = "Infinity",
    preferenceNamespace: String = "realtime_sync",
    casOwnerPolicy: CasOwnerObjectPolicy = CasOwnerObjectPolicy.Default,
    allowRecordingAudioPull: () -> Boolean = { true },
    onRecordingMaterialized: (suspend (sessionId: String) -> Unit)? = null,
    private val onRecordingSyncModeUpdated: (suspend (RecordingSyncMode) -> Unit)? = null,
    initialRecordingSyncMode: RecordingSyncMode = RecordingSyncMode.TEXT_AND_M4A,
    private val onDiagnosticEvent: ((event: String, details: Map<String, String>) -> Unit)? = null,
    private val refreshPaths: ((force: Boolean) -> Unit)? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val canStart: () -> Boolean = { true },
) : RealtimeSyncCoordinator {
    private val deviceLabel = deviceName.trim().take(128).trimEnd { Character.isHighSurrogate(it) }.ifBlank { defaultDeviceLabel }
    private val platformLabel = platform.trim().take(48).trimEnd { Character.isHighSurrogate(it) }.ifBlank { "未知平台" }
    private val localPreferences = preferences.open(preferenceNamespace)
    private val identityManager = RealtimeIdentityManager(secretStore, clockMillis)
    private val secretAead = SecretPayloadAead(secretStore)
    private val registeredAppliers: Map<SyncDomain, DomainApplier> =
        if (SyncDomain.CAS_MANIFEST in appliers) appliers
        else appliers + (SyncDomain.CAS_MANIFEST to CasManifestDomainApplier(ownerPolicy = casOwnerPolicy))

    val smallObjectStore = SmallObjectStore(
        database = database,
        casRoot = casRoot,
        ownerRootResolver = ownerRootResolver,
        allowRecordingAudioPull = allowRecordingAudioPull,
        onRecordingMaterialized = onRecordingMaterialized,
        ownerPolicy = casOwnerPolicy,
    )

    private val incomingDirectory = casRoot.resolve("incoming")
    private val random = SecureRandom()
    private val lifecycle = Mutex()
    private val closed = AtomicBoolean()
    @Volatile private var running: Runtime? = null

    private val _status = MutableStateFlow(
        RealtimeSyncStatus(
            enabled = localPreferences.getBoolean("enabled", true),
            localDeviceName = deviceLabel,
            localPlatform = platformLabel,
            activeLanSummary = null,
            pairedPeers = emptyList(),
            nearbyPeers = emptyList(),
            activePairing = null,
            syncingPeerIds = emptySet(),
            recordingSyncMode = initialRecordingSyncMode,
        ),
    )
    override val status: StateFlow<RealtimeSyncStatus> = _status.asStateFlow()

    private val _remoteAppliedDomains = MutableSharedFlow<Set<SyncDomain>>(extraBufferCapacity = 64)
    override val remoteAppliedDomains: Flow<Set<SyncDomain>> = _remoteAppliedDomains.asSharedFlow()

    override suspend fun start() = onIo { lifecycle.withLock { startLocked() } }

    override suspend fun stop() = onIo { lifecycle.withLock { stopLocked() } }

    override suspend fun setEnabled(enabled: Boolean) = onIo {
        lifecycle.withLock {
            check(!closed.get()) { "实时同步协调器已关闭" }
            localPreferences.edit(commit = true) { putBoolean("enabled", enabled) }
            _status.update { it.copy(enabled = enabled) }
            if (enabled) startLocked() else stopLocked()
        }
    }

    override suspend fun setRecordingSyncMode(mode: RecordingSyncMode) = onIo {
        _status.update { it.copy(recordingSyncMode = mode) }
        onRecordingSyncModeUpdated?.invoke(mode)
        if (mode == RecordingSyncMode.TEXT_AND_M4A) {
            smallObjectStore.materializeInstalledRefs()
        }
        val active = running
        if (active != null) {
            active.gate.withLock { active.links.values.forEach { it.signal() } }
        }
    }

    /** 提交单批本地领域变更并立即唤醒所有在线对端推送增量。 */
    suspend fun commitLocalMutations(batch: LocalMutationBatch): CommitReceipt = onIo {
        val active = requireRuntime()
        active.gate.withLock {
            active.rawStore.commitLocal(batch).also {
                active.links.values.forEach { session -> session.signal() }
            }
        }
    }

    /** 将本地小对象纳入 CAS 与操作日志同一事务并唤醒对端。 */
    suspend fun ingestSmallObject(
        ownerId: String,
        relativePath: String,
        sourceFile: Path,
        mimeType: String? = null,
    ): CommitReceipt = onIo {
        lifecycle.withLock {
            val active = requireRuntime()
            active.gate.withLock {
                database.runSyncTransaction {
                    val manifest = smallObjectStore.ingestLocalFile(ownerId, relativePath, sourceFile, mimeType)
                    active.rawStore.commitLocal(LocalMutationBatch(SyncLane.DATA, SyncDomain.CAS_MANIFEST, listOf(manifest)))
                }.also {
                    active.links.values.forEach { session -> session.signal() }
                }
            }
        }
    }

    /** 若引擎处于运行态，在复制门锁保护下访问本机设备标识、操作日志存储及会话唤醒器。 */
    suspend fun <T> withRunningStoreOrNull(
        block: suspend (localDeviceId: DeviceId, store: RoomSyncOpLogStore, signalPeers: () -> Unit) -> T,
    ): T? = onIo {
        val active = running ?: return@onIo null
        active.gate.withLock {
            block(active.identity.deviceId, active.rawStore) {
                active.links.values.forEach { it.signal() }
            }
        }
    }

    private suspend fun startLocked() {
        check(!closed.get()) { "实时同步协调器已关闭" }
        if (running != null || !canStart()) return
        val enabled = localPreferences.getBoolean("enabled", true)
        val globalPolicy = database.realtimeSyncDao().replicaState()?.secretsEnabled ?: true
        _status.update { it.copy(enabled = enabled, globalSecretsEnabled = globalPolicy, lastGlobalError = null) }
        if (!enabled) {
            val peers = RoomPeerTrustStore(database, identityManager, clockMillis).peers.first()
            _status.update { it.copy(pairedPeers = peers.filter { peer -> peer.state in displayedTrust }) }
            return
        }
        try {
            val active = Runtime(identityManager.loadOrCreate())
            try {
                active.rawStore.ensureInitialized()
                lifecycleHooks.onSeedAndInitialize(active.rawStore, active.identity.deviceId)
                smallObjectStore.materializeInstalledRefs()
                val peers = active.trust.peers.first()
                if (!canStart()) {
                    withContext(NonCancellable) { active.shutdown() }
                    return
                }
                running = active
                active.updatePeers(peers)
                active.startWorkers()
            } catch (failure: Throwable) {
                running = null
                withContext(NonCancellable) { active.shutdown() }
                throw failure
            }
            emit("启动", paired = status.value.pairedPeers.size)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            reportGlobal("启动失败", "SYNC_START_FAILED")
            throw IOException("实时同步初始化失败")
        }
    }

    private suspend fun stopLocked() {
        val active = running ?: return
        withContext(NonCancellable) {
            active.shutdown()
            running = null
            _status.update {
                it.copy(
                    activeLanSummary = null,
                    nearbyPeers = emptyList(),
                    activePairing = null,
                    syncingPeerIds = emptySet(),
                    connectedPeerIds = emptySet(),
                )
            }
            emit("停止")
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runBlocking(Dispatchers.IO) {
            lifecycle.withLock {
                try {
                    stopLocked()
                } finally {
                    (discovery as? AutoCloseable)?.closeQuietly()
                    (transport as? AutoCloseable)?.closeQuietly()
                }
            }
        }
    }

    override suspend fun refreshNetworkPaths(force: Boolean) {
        onIo {
            refreshPaths?.invoke(force)
            if (force && refreshPaths == null) running?.networkRevision?.update { it + 1 }
        }
    }

    override suspend fun setSecretsEnabled(enabled: Boolean) = onIo {
        lifecycle.withLock {
            val active = running
            withContext(NonCancellable) {
                if (active == null) {
                    RoomPeerTrustStore(database, identityManager, clockMillis).setGlobalSecretsEnabled(enabled)
                } else {
                    active.gate.withLock {
                        active.trust.setGlobalSecretsEnabled(enabled)
                        for (session in active.links.values) {
                            val peer = active.trust.find(session.fence.deviceId) ?: continue
                            active.updatePolicy(session, peer, enabled)
                        }
                    }
                }
                _status.update { it.copy(globalSecretsEnabled = enabled) }
            }
            if (enabled && active != null) {
                active.scope.launch {
                    try {
                        lifecycleHooks.captureLocalChangesOnce(active.rawStore, active.identity.deviceId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        reportGlobal("本机变更捕获失败", "SYNC_CAPTURE_FAILED")
                    }
                }
            }
            emit("全局凭据策略", lane = SyncLane.SECRET, outcome = if (enabled) "开启" else "关闭")
        }
    }

    override suspend fun setPeerSecretsEnabled(deviceId: DeviceId, enabled: Boolean) = onIo {
        lifecycle.withLock {
            val active = running
            val trust = active?.trust ?: RoomPeerTrustStore(database, identityManager, clockMillis)
            suspend fun change() {
                val peer = requireNotNull(trust.find(deviceId)) { "对端信任记录不存在" }
                check(peer.state in displayedTrust) { "对端尚未激活" }
                if (peer.syncSecretsEnabled == enabled) return
                val saved = trust.transition(deviceId, peer.trustGeneration, TrustEvent.SetPeerSecretsEnabled(enabled))
                if (active != null) {
                    active.links[deviceId]?.let { active.updatePolicy(it, saved, status.value.globalSecretsEnabled) }
                    active.replaceKnownPeer(saved)
                }
                updatePairedStatus(saved)
                emit("对端凭据策略", deviceId, SyncLane.SECRET, if (enabled) "开启" else "关闭")
            }
            withContext(NonCancellable) {
                if (active == null) change() else active.gate.withLock { change() }
            }
        }
    }

    override suspend fun setPeerPaused(deviceId: DeviceId, paused: Boolean) = onIo {
        lifecycle.withLock {
            val active = running
            val trust = active?.trust ?: RoomPeerTrustStore(database, identityManager, clockMillis)
            suspend fun change() {
                val peer = requireNotNull(trust.find(deviceId)) { "对端信任记录不存在" }
                val desired = if (paused) PeerTrustState.PAUSED else PeerTrustState.ACTIVE
                if (peer.state == desired) return
                val saved = trust.transition(deviceId, peer.trustGeneration, if (paused) TrustEvent.Pause else TrustEvent.Resume)
                active?.replaceKnownPeer(saved)
                if (paused) active?.detach(deviceId)?.close() else active?.wakeDial(deviceId)
                updatePairedStatus(saved)
                emit(if (paused) "暂停对端" else "恢复对端", deviceId)
            }
            withContext(NonCancellable) {
                if (active == null) change() else active.gate.withLock { change() }
            }
        }
    }

    override suspend fun revokePeer(deviceId: DeviceId) = onIo {
        lifecycle.withLock {
            withContext(NonCancellable) {
                val active = running
                if (active != null) active.revoke(deviceId, notify = true)
                else {
                    val trust = RoomPeerTrustStore(database, identityManager, clockMillis)
                    val peer = trust.find(deviceId)
                    if (peer != null && peer.state != PeerTrustState.REVOKED) {
                        updatePairedStatus(trust.transition(deviceId, peer.trustGeneration, TrustEvent.Revoke))
                    }
                    forgetEndpoint(deviceId)
                    emit("撤销", deviceId)
                }
            }
        }
    }

    override suspend fun syncPeerNow(deviceId: DeviceId): SyncPeerNowResult = onIo {
        if (!status.value.enabled) return@onIo SyncPeerNowResult.Disabled
        val active = running
        try {
            val trust = active?.trust ?: RoomPeerTrustStore(database, identityManager, clockMillis)
            val peer = trust.find(deviceId) ?: return@onIo SyncPeerNowResult.Failed("未找到已配对设备")
            when (peer.state) {
                PeerTrustState.PAUSED -> return@onIo SyncPeerNowResult.Paused
                PeerTrustState.ACTIVE -> Unit
                else -> return@onIo SyncPeerNowResult.Failed("该设备尚未激活同步")
            }
            if (active == null) return@onIo noteOffline(deviceId)

            val existing = active.links[deviceId]
            val beforeCapture = existing?.activitySnapshot()
            lifecycleHooks.captureLocalChangesOnce(active.rawStore, active.identity.deviceId)
            val session = active.links[deviceId] ?: run {
                active.wakeDial(deviceId)
                withTimeoutOrNull(MANUAL_CONNECT_TIMEOUT_MS) {
                    var connected = active.links[deviceId]
                    while (connected == null && running === active && status.value.enabled) {
                        delay(MANUAL_POLL_MS)
                        connected = active.links[deviceId]
                    }
                    connected
                } ?: active.links[deviceId]
            }
            if (session == null) {
                if (!status.value.enabled) return@onIo SyncPeerNowResult.Disabled
                return@onIo noteOffline(deviceId)
            }

            val before = beforeCapture?.takeIf { existing === session } ?: session.activitySnapshot()
            if (!active.beginManualSync(deviceId, session)) return@onIo SyncPeerNowResult.Reconnecting
            try {
                session.signal()
                val alive = session.probePeer()
                if (!alive) {
                    active.gate.withLock {
                        if (active.links[deviceId] === session) active.detach(deviceId)?.close()
                        active.wakeDial(deviceId)
                    }
                    emit("复制链路中断", deviceId, error = "SYNC_LINK_FAILED")
                    return@onIo SyncPeerNowResult.Reconnecting
                }

                withTimeoutOrNull(MANUAL_SETTLE_TIMEOUT_MS) {
                    delay(MANUAL_CAPTURE_WINDOW_MS)
                    while (session.hasReplicationInFlight()) delay(MANUAL_POLL_MS)
                }
                val after = session.activitySnapshot()
                if (!status.value.enabled) return@onIo SyncPeerNowResult.Disabled
                if (active.links[deviceId] !== session) return@onIo SyncPeerNowResult.Reconnecting
                notePeerSynced(deviceId)
                if (after != before) SyncPeerNowResult.SyncedChanges else SyncPeerNowResult.AlignedUpToDate
            } finally {
                active.endManualSync(deviceId, session)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            val message = "手动同步失败"
            _status.update { it.copy(lastErrorByPeer = it.lastErrorByPeer + (deviceId to message)) }
            SyncPeerNowResult.Failed(message)
        }
    }

    override suspend fun generatePairingQr(): GeneratedPairingQr = onIo {
        val active = requireRuntime()
        active.gate.withLock {
            val endpoints = active.advertised.entries.sortedBy { it.key.interfaceIndex }.map { (path, port) ->
                NumericEndpoint(path.localAddress.address, port)
            }.distinct().take(8)
            check(endpoints.isNotEmpty()) { "当前没有可用于二维码配对的局域网地址" }
            val expiresAt = clockMillis() + PAIRING_WINDOW_MS
            active.tokens.issue(active.identity.spkiSha256, endpoints).use { payload ->
                val endpoint = endpoints.first()
                val host = unscopedAddress(endpoint.addressBytes).hostAddress
                val display = if (endpoint.addressBytes.size == 16) "[$host]:${endpoint.port}" else "$host:${endpoint.port}"
                GeneratedPairingQr(payload.encode(qrUriPrefix), display, expiresAt)
            }
        }
    }

    override suspend fun beginPairing(target: PairingTarget): PairingId = onIo {
        val active = requireRuntime()
        val ready = CompletableDeferred<PairingId>()
        val job = active.scope.launch {
            try {
                when (target) {
                    is PairingTarget.DiscoveredPeer -> {
                        val event = active.nearby[target.path to target.serviceInstance]
                            ?: throw IOException("附近设备已离开局域网")
                        active.initiatePairing(event.endpoints.map { Candidate(event.path, it) }, null, ready)
                    }
                    is PairingTarget.QrUri -> {
                        val payload = RealtimePairingQrPayload.decode(target.uri, qrUriPrefix)
                            ?: throw IOException("配对二维码无效")
                        payload.use {
                            val candidates = transport.paths.value.flatMap { path ->
                                payload.endpointsFor(path).map { Candidate(path, it) }
                            }
                            active.initiatePairing(candidates, payload, ready)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                ready.cancel(cancelled)
                throw cancelled
            } catch (_: Exception) {
                ready.completeExceptionally(IOException("无法建立或完成配对"))
            }
        }
        job.invokeOnCompletion { ready.cancel() }
        try {
            ready.await()
        } catch (cancelled: CancellationException) {
            job.cancel()
            throw cancelled
        }
    }

    override suspend fun confirmPairing(id: PairingId, accepted: Boolean, syncSecretsEnabled: Boolean?) = onIo {
        val pending = checkNotNull(requireRuntime().pending) { "配对确认已失效" }
        check(pending.challenge.pairId == id && pending.challenge.expiresAtMs > clockMillis()) { "配对确认已失效" }
        check(pending.decision.complete(Decision(accepted, syncSecretsEnabled))) { "配对已经确认" }
    }

    private data class Candidate(val path: LanPath, val endpoint: NumericEndpoint)
    private data class Decision(val accepted: Boolean, val syncSecretsEnabled: Boolean?)
    private class Pending(val challenge: PairingChallenge, val decision: CompletableDeferred<Decision> = CompletableDeferred())
    private class DialWorker(val wake: Channel<Unit> = Channel(Channel.CONFLATED))

    private inner class Runtime(val identity: DeviceIdentityHandle) {
        private val job = SupervisorJob()
        private val failureHandler = CoroutineExceptionHandler { _, _ -> reportGlobal("运行失败", "SYNC_RUNTIME_FAILED") }
        val scope = CoroutineScope(job + Dispatchers.IO + failureHandler)
        val gate = Mutex()
        val networkRevision = MutableStateFlow(0L)
        val links = ConcurrentHashMap<DeviceId, RealtimeReplicationSession>()
        private val manualSyncs = mutableMapOf<RealtimeReplicationSession, Int>()
        val nearby = ConcurrentHashMap<Pair<LanPath, String>, DiscoveryEvent.Discovered>()
        val advertised = ConcurrentHashMap<LanPath, Int>()
        private val peers = ConcurrentHashMap<DeviceId, PeerTrust>()
        private val peerHosts = ConcurrentHashMap<DeviceId, String>()
        private val dials = ConcurrentHashMap<DeviceId, DialWorker>()
        private val pairingPeers = ConcurrentHashMap.newKeySet<DeviceId>()
        private val options = ConcurrentHashMap<PairingId, Boolean>()
        private val dialSlots = Semaphore(4)
        private val pairingSlots = Semaphore(4)
        private val stopping = AtomicBoolean()
        @Volatile var pending: Pending? = null
            private set
        val tokens = PairingQrTokenRegistry(clockMillis)
        private val isCurrent: (PeerFence) -> Boolean = { !stopping.get() && links[it.deviceId]?.fence == it }
        val trust = RoomPeerTrustStore(database, identityManager, clockMillis, isCurrent)
        val rawStore = RoomSyncOpLogStore(
            database = database,
            peerTrust = trust,
            secretAead = secretAead,
            appliers = registeredAppliers,
            isCurrentConnection = isCurrent,
            clockMillis = clockMillis,
            outboundNormalizer = outboundNormalizer,
        )
        private val store = lifecycleHooks.wrapStoreWithProjection(rawStore)
        private val verifier = PeerTrustVerifier { id, fingerprint ->
            val peer = peers[id]
            !stopping.get() && id !in pairingPeers && peer != null && peer.state == PeerTrustState.ACTIVE &&
                MessageDigest.isEqual(peer.spkiSha256, fingerprint)
        }
        private val pairing = PairingProtocol(object : PeerTrustStore by trust {
            override suspend fun transition(deviceId: DeviceId, expectedGeneration: Long, event: TrustEvent): PeerTrust =
                gate.withLock {
                    val option = if (event is TrustEvent.Activate) options[event.pairId] else null
                    if (option == null) trust.transition(deviceId, expectedGeneration, event)
                    else database.runSyncTransaction {
                        val active = trust.transition(deviceId, expectedGeneration, event)
                        if (active.syncSecretsEnabled == option) active else
                            trust.transition(deviceId, active.trustGeneration, TrustEvent.SetPeerSecretsEnabled(option))
                    }
                }
        }, tokens, clockMillis)

        fun startWorkers() {
            lifecycleHooks.startLocalCapture(scope, rawStore, identity.deviceId) {
                reportGlobal("本机变更捕获失败", "SYNC_CAPTURE_FAILED")
            }
            scope.launch { trust.peers.collect { rows -> gate.withLock { updatePeers(rows) } } }
            scope.launch {
                database.observeReplicaStateChanges().map {
                    database.realtimeSyncDao().replicaState()?.let { Triple(it.replicaEpoch, it.dataSeq, it.secretSeq) }
                }.distinctUntilChanged().collect { links.values.forEach { it.signal() } }
            }
            scope.launch {
                combine(transport.paths, networkRevision) { paths, _ -> paths }.collectLatest { paths ->
                    runNetwork(paths)
                }
            }
            scope.launch {
                while (isActive) {
                    delay(5_000)
                    links.values.forEach { it.signal() }
                    tokens.cleanExpired()
                    try {
                        for (lane in SyncLane.entries) rawStore.compactLog(lane, 2_048)
                        cleanExpiredPairing()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        reportGlobal("同步维护失败", "SYNC_MAINTENANCE_FAILED")
                    }
                }
            }
        }

        private suspend fun cleanExpiredPairing() = gate.withLock {
            for (peer in peers.values) {
                if (peer.state in pendingTrust && peer.deviceId !in pairingPeers &&
                    (peer.pairExpiresAtMs ?: Long.MAX_VALUE) <= clockMillis()
                ) {
                    val latest = trust.find(peer.deviceId)
                    val id = latest?.pairId
                    if (latest?.trustGeneration == peer.trustGeneration && id != null) {
                        replaceKnownPeer(trust.transition(peer.deviceId, peer.trustGeneration, TrustEvent.ClearExpiredPending(id)))
                    }
                }
            }
        }

        suspend fun shutdown() {
            stopping.set(true)
            val previous = links.values.toList()
            links.clear()
            previous.forEach { it.close() }
            job.cancel()
            lifecycleHooks.stopLocalCapture()
            job.join()
            tokens.close()
        }

        fun updatePeers(rows: List<PeerTrust>) {
            if (stopping.get()) return
            val ids = rows.mapTo(hashSetOf()) { it.deviceId }
            (peers.keys - ids).forEach { id ->
                peers.remove(id)
                dials.remove(id)?.wake?.close()
                detach(id)?.close()
            }
            rows.forEach(::replaceKnownPeer)
            _status.update { value ->
                value.copy(
                    pairedPeers = peers.values.filter { it.state in displayedTrust }.sortedBy { it.deviceId },
                    nearbyPeers = visibleNearbyPeers(),
                )
            }
        }

        fun visibleNearbyPeers(): List<DiscoveryEvent.Discovered> {
            val activePeers = peers.values.filter { it.state in displayedTrust }
            val all = nearby.values.sortedBy { it.serviceInstance }
            if (activePeers.isEmpty() || all.isEmpty()) return all
            val knownEndpoints = activePeers.mapNotNull { rememberedEndpointPair(it.deviceId) }.toSet()
            val localHosts = transport.paths.value.mapTo(hashSetOf()) { it.localAddress.hostAddress.orEmpty().substringBefore('%') }
            val knownRemoteHosts = activePeers.mapNotNull { peer ->
                (peerHosts[peer.deviceId] ?: rememberedEndpointPair(peer.deviceId)?.first)
                    ?.takeIf { it.isNotEmpty() && it !in localHosts }
            }.toSet()
            if (knownEndpoints.isEmpty() && knownRemoteHosts.isEmpty()) return all
            return all.filterNot { discovered ->
                discovered.endpoints.any { ep ->
                    val host = unscopedAddress(ep.addressBytes).hostAddress
                    (host to ep.port) in knownEndpoints || host in knownRemoteHosts
                }
            }
        }

        fun replaceKnownPeer(peer: PeerTrust) {
            val previous = peers[peer.deviceId]
            if (previous != null && previous.trustGeneration > peer.trustGeneration) return
            peers[peer.deviceId] = peer
            if (peer.state == PeerTrustState.ACTIVE) {
                if (peer.deviceId !in pairingPeers && peer.deviceId != identity.deviceId) {
                    ensureDialWorker(peer.deviceId)
                    if (previous?.state != PeerTrustState.ACTIVE) wakeDial(peer.deviceId)
                }
            } else {
                detach(peer.deviceId)?.close()
                dials.remove(peer.deviceId)?.wake?.close()
            }
        }

        fun detach(id: DeviceId): RealtimeReplicationSession? = synchronized(manualSyncs) {
            val previous = links.remove(id)
            if (previous != null) _status.update {
                it.copy(connectedPeerIds = it.connectedPeerIds - id, syncingPeerIds = it.syncingPeerIds - id)
            }
            previous
        }

        fun beginManualSync(id: DeviceId, session: RealtimeReplicationSession): Boolean = synchronized(manualSyncs) {
            if (links[id] !== session) return@synchronized false
            manualSyncs[session] = (manualSyncs[session] ?: 0) + 1
            noteSyncing(id, true)
            true
        }

        fun endManualSync(id: DeviceId, session: RealtimeReplicationSession) = synchronized(manualSyncs) {
            val count = manualSyncs.getValue(session)
            if (count > 1) {
                manualSyncs[session] = count - 1
            } else {
                manualSyncs.remove(session)
                if (links[id] === session) noteSyncing(id, false)
            }
        }

        private fun noteLinkSyncing(id: DeviceId, link: SyncLink, syncing: Boolean) = synchronized(manualSyncs) {
            val session = links[id]
            if (session?.link === link) noteSyncing(id, syncing || session in manualSyncs)
        }

        fun wakeDial(id: DeviceId) { dials[id]?.wake?.trySend(Unit) }

        private fun ensureDialWorker(id: DeviceId) {
            if (stopping.get()) return
            val worker = DialWorker()
            if (dials.putIfAbsent(id, worker) != null) return
            scope.launch {
                try {
                    dialLoop(id, worker)
                } finally {
                    dials.remove(id, worker)
                }
            }
        }

        private suspend fun dialLoop(id: DeviceId, worker: DialWorker) {
            var attempt = 0
            while (currentCoroutineContext().isActive && dials[id] === worker) {
                val peer = peers[id] ?: return
                if (peer.state != PeerTrustState.ACTIVE) return
                if (links.containsKey(id) || id in pairingPeers) {
                    if (worker.wake.receiveCatching().isClosed) return
                    attempt = 0
                    continue
                }
                val candidates = candidates(id)
                if (candidates.isEmpty()) {
                    if (worker.wake.receiveCatching().isClosed) return
                    attempt = 0
                    continue
                }
                val link = dialSlots.withPermit {
                    dialFirst(candidates, DialTrust(identity, LinkPurpose.REPLICATION, peer.spkiSha256, verifier))
                }
                if (link != null) {
                    try {
                        replicate(link, outbound = true)
                        attempt = 0
                    } finally {
                        link.closeQuietly()
                    }
                } else if (!links.containsKey(id) && peers[id]?.state == PeerTrustState.ACTIVE) {
                    reportPeer(id, "建链失败", "SYNC_CONNECT_FAILED")
                }
                val wait = LanAddressPolicy.reconnectDelayMillis(attempt, Random.nextDouble())
                val immediate = withTimeoutOrNull(wait) { worker.wake.receiveCatching().isSuccess }
                if (immediate == false) return
                attempt = if (immediate == true) 0 else (attempt + 1).coerceAtMost(6)
            }
        }

        private fun candidates(id: DeviceId): List<Candidate> = buildList {
            val paths = transport.paths.value
            for (path in paths) rememberedEndpoint(id, path)?.let { add(Candidate(path, it)) }
            for (event in nearby.values.sortedBy { it.serviceInstance }) {
                if (event.path in paths) event.endpoints.forEach { add(Candidate(event.path, it)) }
            }
        }.distinct().take(32)

        private suspend fun dialFirst(candidates: List<Candidate>, config: DialTrust): SyncLink? {
            for ((path, endpoint) in candidates) {
                if (stopping.get() || path !in transport.paths.value || !LanAddressPolicy.isPeerOnLink(path, endpoint)) continue
                try {
                    return transport.dial(path, endpoint, config)
                } catch (_: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // 其余同网段端点仍可提供同一钉扎身份。
                }
            }
            return null
        }

        private suspend fun runNetwork(paths: List<LanPath>): Unit = supervisorScope {
            val best = paths.sortedWith(compareBy<LanPath>({ it.interfaceIndex }, { it.isIpv6LinkLocal }, { it.localAddress.hostAddress }))
                .distinctBy { it.interfaceIndex }
            val summary = best.joinToString(" / ") { path ->
                val ip = path.localAddress.hostAddress.orEmpty().substringBefore('%')
                if (ip.isNotEmpty()) "${path.interfaceName} · $ip" else path.interfaceName
            }.ifEmpty { null }
            _status.update { it.copy(activeLanSummary = summary) }
            try {
                for (path in best) launch { listen(path) }
                for (path in paths) launch { browse(path) }
                dials.values.forEach { it.wake.trySend(Unit) }
                awaitCancellation()
            } finally {
                withContext(NonCancellable) {
                    gate.withLock {
                        for (session in links.values.toList()) detach(session.fence.deviceId)?.close()
                        nearby.clear()
                        _status.update { it.copy(nearbyPeers = emptyList()) }
                    }
                }
            }
        }

        private suspend fun listen(path: LanPath) = supervisorScope {
            val tls = ListenerTls(identity, LinkPurpose.PAIRING, verifier, LinkPurpose.entries.toSet())
            while (isActive) {
                try {
                    transport.listen(path, tls).use { listener ->
                        discovery.publish(path, LocalEndpoint(path.localAddress, listener.boundPort)).use {
                            advertised[path] = listener.boundPort
                            emit("发布局域网服务", lan = path)
                            try {
                                while (isActive) {
                                    val link = try {
                                        listener.accept()
                                    } catch (_: TimeoutCancellationException) {
                                        currentCoroutineContext().ensureActive()
                                        continue
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        if (path !in transport.paths.value) return@supervisorScope
                                        delay(100)
                                        continue
                                    }
                                    launch(start = CoroutineStart.UNDISPATCHED) {
                                        try {
                                            if (link.purpose == LinkPurpose.PAIRING) runPairing(link) {
                                                pairing.runResponder(link, deviceLabel, platformLabel, onSasReady = it)
                                            } else replicate(link, outbound = false)
                                        } finally {
                                            link.closeQuietly()
                                        }
                                    }
                                }
                            } finally {
                                advertised.remove(path, listener.boundPort)
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    reportGlobal("局域网服务发布失败", "SYNC_PUBLISH_FAILED", path)
                    delay(1_000)
                }
            }
        }

        private suspend fun browse(path: LanPath) {
            while (currentCoroutineContext().isActive) {
                try {
                    discovery.browse(path).collect { event ->
                        val changed = when (event) {
                            is DiscoveryEvent.Discovered -> {
                                val endpoints = event.endpoints.filter { LanAddressPolicy.isPeerOnLink(path, it) }.distinct()
                                if (event.protocolVersion != 1 || endpoints.isEmpty() || event.path != path) return@collect
                                val saved = event.copy(endpoints = endpoints)
                                val key = path to event.serviceInstance
                                if (nearby.size >= 256 && !nearby.containsKey(key)) return@collect
                                nearby.put(key, saved) != saved
                            }
                            is DiscoveryEvent.Lost -> nearby.remove(path to event.serviceInstance) != null
                        }
                        if (changed) {
                            val found = visibleNearbyPeers()
                            _status.update { it.copy(nearbyPeers = found) }
                            emit("发现变化", lan = path, nearby = found.size)
                            dials.values.forEach { it.wake.trySend(Unit) }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    reportGlobal("局域网服务发现失败", "SYNC_DISCOVERY_FAILED", path)
                }
                delay(1_000)
            }
        }

        suspend fun initiatePairing(
            candidates: List<Candidate>,
            payload: RealtimePairingQrPayload?,
            ready: CompletableDeferred<PairingId>,
        ) {
            val link = dialFirst(candidates, DialTrust(identity, LinkPurpose.PAIRING, payload?.spkiSha256))
                ?: throw IOException("附近设备不可达")
            try {
                val saved = trust.find(link.peerDeviceId)
                val resume = saved != null && saved.state in pendingTrust && (saved.pairExpiresAtMs ?: 0L) > clockMillis()
                val id = if (resume) checkNotNull(saved?.pairId) { "配对恢复标识缺失" } else PairingId(UUID.randomUUID().toString())
                runPairing(link, ready) { onSasReady ->
                    pairing.runInitiator(link, id, deviceLabel, platformLabel, payload, resume = resume, onSasReady = onSasReady)
                } ?: throw IOException("配对未激活")
                ready.complete(id)
            } finally {
                link.closeQuietly()
            }
        }

        private suspend fun runPairing(
            link: SyncLink,
            ready: CompletableDeferred<PairingId>? = null,
            exchange: suspend (suspend (PairingChallenge) -> Boolean) -> PeerTrust,
        ): PeerTrust? {
            val id = link.peerDeviceId
            if (!pairingSlots.tryAcquire()) return null
            if (!pairingPeers.add(id)) {
                pairingSlots.release()
                return null
            }
            var localChallenge: PairingChallenge? = null
            var result: PeerTrust? = null
            try {
                result = exchange { challenge ->
                    val prompt = Pending(challenge)
                    val reserved = gate.withLock {
                        if (pending != null) false else {
                            localChallenge = challenge
                            pending = prompt
                            _status.update { it.copy(activePairing = challenge) }
                            true
                        }
                    }
                    if (!reserved) return@exchange false
                    emit("等待配对确认", id)
                    ready?.complete(challenge.pairId)
                    val decision = prompt.decision.await()
                    decision.syncSecretsEnabled?.let { options[challenge.pairId] = it }
                    decision.accepted
                }
                emit("配对激活", id)
                return result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                reportPeer(id, "配对失败", "SYNC_PAIRING_FAILED")
                return null
            } finally {
                link.closeQuietly()
                pairingSlots.release()
                withContext(NonCancellable) {
                    gate.withLock {
                        localChallenge?.let { challenge ->
                            options.remove(challenge.pairId)
                            if (pending?.challenge?.pairId == challenge.pairId) {
                                pending = null
                                _status.update { it.copy(activePairing = null) }
                            }
                        }
                        pairingPeers.remove(id)
                        val paired = result
                        if (paired != null && !stopping.get()) {
                            notePeerHost(id, link.remoteEndpoint)
                            if (ready != null) rememberEndpoint(id, link.remoteEndpoint)
                            replaceKnownPeer(paired)
                            _status.update { it.copy(nearbyPeers = visibleNearbyPeers()) }
                            wakeDial(id)
                        }
                    }
                }
            }
        }

        private suspend fun makeHello(peer: PeerTrust, nonce: ByteArray): WireFrame.Hello =
            database.runSyncTransaction {
                val dao = database.realtimeSyncDao()
                val replica = checkNotNull(dao.replicaState()) { "本机同步副本尚未初始化" }
                suspend fun cursor(lane: SyncLane, seq: Long, pruned: Long): WireCursor {
                    val previous = dao.cursor(peer.deviceId.value, lane.code)?.takeIf { it.localEpoch == replica.replicaEpoch }
                    return WireCursor(replica.replicaEpoch, seq, pruned, previous?.remoteEpoch, previous?.appliedSeq ?: 0)
                }
                WireFrame.Hello(
                    deviceLabel,
                    platformLabel,
                    nonce,
                    cursor(SyncLane.DATA, replica.dataSeq, replica.dataPrunedThrough),
                    cursor(SyncLane.SECRET, replica.secretSeq, replica.secretPrunedThrough),
                    WirePolicy(replica.secretsEnabled && peer.syncSecretsEnabled, replica.policyEpoch),
                )
            }

        private suspend fun replicate(link: SyncLink, outbound: Boolean) {
            val id = link.peerDeviceId
            var session: RealtimeReplicationSession? = null
            try {
                if (!verifier.isActiveTrusted(id, link.peerSpkiSha256)) return
                val wire = RealtimeWireProtocol(link)
                val nonce = ByteArray(32).also(random::nextBytes)
                val local = makeHello(trust.find(id) ?: return, nonce)
                val remote = withTimeoutOrNull(5_000) {
                    wire.write(local)
                    val frame = wire.read()
                    if (frame !is WireFrame.Hello) {
                        frame.wipe()
                        throw IOException("复制链路缺少握手帧")
                    }
                    frame
                } ?: throw IOException("复制握手超时")
                val current = gate.withLock {
                    if (stopping.get() || link.localPath !in transport.paths.value || !verifier.isActiveTrusted(id, link.peerSpkiSha256)) return
                    val peer = trust.find(id) ?: return
                    if (peer.state != PeerTrustState.ACTIVE) return
                    val ordering = if (outbound) nonce + remote.nonce else remote.nonce + nonce
                    val previous = links[id]
                    if (previous != null && !prefer(id, outbound, ordering, previous)) return
                    val fence = PeerFence(id, peer.trustGeneration, link.connectionGeneration)
                    val created = RealtimeReplicationSession(
                        link, outbound, ordering, wire, fence, local, remote, database, store, smallObjectStore,
                        incomingDirectory, gate, isCurrent,
                        onReceipt = { action, ack -> if (links[id]?.link === link) noteReceipt(id, action, ack) },
                        onSyncing = { syncing -> noteLinkSyncing(id, link, syncing) },
                        onRevoked = { withContext(NonCancellable) { revoke(id, notify = false, expectedLink = link) } },
                        onPingReceived = { lifecycleHooks.requestImmediateCapture() },
                        onRemoteApplied = { domains -> if (domains.isNotEmpty()) _remoteAppliedDomains.tryEmit(domains) },
                    )
                    val replica = checkNotNull(database.realtimeSyncDao().replicaState()) { "本机同步副本尚未初始化" }
                    val enabled = replica.secretsEnabled && peer.syncSecretsEnabled
                    if (enabled != local.policy.enabled || replica.policyEpoch != local.policy.epoch) {
                        created.updateLocalPolicy(peer.trustGeneration, WirePolicy(enabled, maxOf(replica.policyEpoch, local.policy.epoch + 1)))
                    }
                    if (stopping.get()) return
                    synchronized(manualSyncs) {
                        links[id] = created
                        _status.update {
                            it.copy(
                                connectedPeerIds = it.connectedPeerIds + id,
                                syncingPeerIds = it.syncingPeerIds - id,
                                lastErrorByPeer = it.lastErrorByPeer - id,
                            )
                        }
                    }
                    previous?.close()
                    created
                }
                session = current
                notePeerHost(id, link.remoteEndpoint)
                if (outbound) rememberEndpoint(id, link.remoteEndpoint)
                _status.update { it.copy(nearbyPeers = visibleNearbyPeers()) }
                emit("复制链路已建立", id, lan = link.localPath)
                current.run()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (!stopping.get() && (session == null || links[id] === session) && peers[id]?.state == PeerTrustState.ACTIVE) {
                    reportPeer(id, "复制链路中断", "SYNC_LINK_FAILED")
                }
            } finally {
                withContext(NonCancellable) {
                    gate.withLock {
                        if (session != null && links[id] === session) detach(id)
                    }
                    link.closeQuietly()
                    if (!outbound) wakeDial(id)
                }
            }
        }

        private fun prefer(id: DeviceId, outbound: Boolean, order: ByteArray, previous: RealtimeReplicationSession): Boolean =
            if (outbound == previous.outbound) compareUnsignedBytes(order, previous.nonceOrder) < 0
            else outbound == LanAddressPolicy.shouldKeepLocalDial(identity.deviceId, id)

        fun updatePolicy(session: RealtimeReplicationSession, peer: PeerTrust, global: Boolean) {
            session.updateLocalPolicy(peer.trustGeneration, WirePolicy(global && peer.syncSecretsEnabled, session.nextPolicyEpoch()))
        }

        suspend fun revoke(id: DeviceId, notify: Boolean, expectedLink: SyncLink? = null) {
            val session = gate.withLock {
                if (expectedLink != null && links[id]?.link !== expectedLink) return
                val peer = trust.find(id) ?: return
                if (peer.state == PeerTrustState.REVOKED) return
                val saved = trust.transition(id, peer.trustGeneration, TrustEvent.Revoke)
                val retired = detach(id)
                replaceKnownPeer(saved)
                updatePairedStatus(saved)
                retired
            }
            withContext(NonCancellable) {
                try {
                    if (notify) session?.notifyRevoked()
                } catch (_: Exception) {
                    emit("撤销通知未送达", id, error = "SYNC_REVOKE_NOTIFY_FAILED")
                } finally {
                    session?.close()
                }
                forgetEndpoint(id)
                peerHosts.remove(id)
                _status.update { it.copy(nearbyPeers = visibleNearbyPeers()) }
                emit(if (notify) "撤销" else "收到撤销", id)
            }
        }

        private fun notePeerHost(id: DeviceId, endpoint: NumericEndpoint) {
            val addr = unscopedAddress(endpoint.addressBytes)
            if (!addr.isLoopbackAddress) {
                addr.hostAddress?.takeIf { it.isNotEmpty() }?.let { peerHosts[id] = it }
            }
        }
    }

    private fun rememberedEndpointPair(id: DeviceId): Pair<String, Int>? {
        val saved = localPreferences.getString("endpoint_${id.value}") ?: return null
        val host = saved.substringBeforeLast('|').takeIf { it.isNotEmpty() } ?: return null
        val port = saved.substringAfterLast('|').toIntOrNull() ?: return null
        return host to port
    }

    private fun rememberedEndpoint(id: DeviceId, path: LanPath): NumericEndpoint? {
        val saved = localPreferences.getString("endpoint_${id.value}") ?: return null
        val host = saved.substringBeforeLast('|')
        val port = saved.substringAfterLast('|').toIntOrNull() ?: return null
        return LanAddressPolicy.parseNumericEndpoint(host, port, path.interfaceName.takeIf { ':' in host })
            ?.takeIf { LanAddressPolicy.isPeerOnLink(path, it) }
    }

    private fun rememberEndpoint(id: DeviceId, endpoint: NumericEndpoint) {
        val host = unscopedAddress(endpoint.addressBytes).hostAddress
        runCatching { localPreferences.edit(commit = true) { putString("endpoint_${id.value}", "$host|${endpoint.port}") } }
    }

    private fun forgetEndpoint(id: DeviceId) {
        runCatching { localPreferences.edit(commit = true) { remove("endpoint_${id.value}") } }
    }

    private fun requireRuntime() = checkNotNull(running) { "局域网实时同步尚未启动" }

    private fun updatePairedStatus(peer: PeerTrust) {
        _status.update { current ->
            val peers = current.pairedPeers.filterNot { it.deviceId == peer.deviceId }
            current.copy(pairedPeers = if (peer.state in displayedTrust) peers + peer else peers)
        }
    }

    private fun noteOffline(id: DeviceId): SyncPeerNowResult.Offline {
        val message = "无连接"
        _status.update { it.copy(lastErrorByPeer = it.lastErrorByPeer + (id to message)) }
        return SyncPeerNowResult.Offline(message)
    }

    private fun notePeerSynced(id: DeviceId) {
        val syncedAt = clockMillis()
        _status.update {
            it.copy(
                lastSyncedAtByPeer = it.lastSyncedAtByPeer + (id to syncedAt),
                lastErrorByPeer = it.lastErrorByPeer - id,
            )
        }
    }

    private fun noteReceipt(id: DeviceId, action: String, ack: DurableAck) {
        notePeerSynced(id)
        emit(action, id, ack.lane, appliedSeq = ack.appliedSeq)
    }

    private fun noteSyncing(id: DeviceId, syncing: Boolean) {
        _status.update { it.copy(syncingPeerIds = if (syncing) it.syncingPeerIds + id else it.syncingPeerIds - id) }
    }

    private fun reportPeer(id: DeviceId, action: String, code: String) {
        _status.update { it.copy(lastErrorByPeer = it.lastErrorByPeer + (id to code)) }
        emit(action, id, error = code)
    }

    private fun reportGlobal(action: String, code: String, lan: LanPath? = null) {
        _status.update { it.copy(lastGlobalError = code) }
        emit(action, lan = lan, error = code)
    }

    private fun emit(
        action: String,
        peer: DeviceId? = null,
        lane: SyncLane? = null,
        outcome: String? = null,
        lan: LanPath? = null,
        error: String? = null,
        appliedSeq: Long? = null,
        paired: Int? = null,
        nearby: Int? = null,
    ) {
        val callback = onDiagnosticEvent ?: return
        runCatching {
            callback("realtime_sync.event", buildMap {
                put("action", action)
                peer?.let { put("peerPrefix", it.value.take(8)) }
                lane?.let { put("lane", it.name) }
                put("outcome", outcome ?: if (error == null) "成功" else "失败")
                lan?.interfaceName?.takeIf { interfaceNamePattern.matches(it) }?.let { put("lanInterface", it) }
                error?.let { put("errorCode", it) }
                appliedSeq?.let { put("appliedSeq", it.toString()) }
                paired?.let { put("pairedCount", it.toString()) }
                nearby?.let { put("nearbyCount", it.toString()) }
            })
        }
    }

    private suspend fun <T> onIo(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    companion object {
        private const val MANUAL_CONNECT_TIMEOUT_MS = 2_500L
        private const val MANUAL_POLL_MS = 150L
        private const val MANUAL_CAPTURE_WINDOW_MS = 300L
        private const val MANUAL_SETTLE_TIMEOUT_MS = 1_500L
        private val displayedTrust = setOf(PeerTrustState.ACTIVE, PeerTrustState.PAUSED)
        private val pendingTrust = setOf(PeerTrustState.SAS_PENDING, PeerTrustState.LOCAL_CONFIRMED, PeerTrustState.PREPARED)
        private val interfaceNamePattern = Regex("[A-Za-z0-9._-]{1,64}")

        /** 仅在宿主的私有工作区根下安全创建单层所有者目录（拒绝符号链接）。 */
        fun resolvePrivateOwnerRoot(base: Path, ownerId: String): Path? {
            com.promenar.infinity.data.sync.realtime.cas.CasPathPolicy.validateOwner(ownerId)
            Files.createDirectories(base)
            if (!Files.isDirectory(base, NOFOLLOW_LINKS)) return null
            val root = base.resolve(ownerId)
            try {
                Files.createDirectory(root)
            } catch (_: FileAlreadyExistsException) {
                // 已存在时仍须确认当前路径确实是私有目录。
            }
            return root.takeIf { Files.isDirectory(it, NOFOLLOW_LINKS) }
        }
    }
}
