package com.promenar.infinity.voice.sync

import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.DeltaBatch
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DurableAck
import com.promenar.infinity.data.sync.realtime.GeneratedPairingQr
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.LocalMutationBatch
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.PairingId
import com.promenar.infinity.data.sync.realtime.PairingTarget
import com.promenar.infinity.data.sync.realtime.PeerDiscovery
import com.promenar.infinity.data.sync.realtime.PeerFence
import com.promenar.infinity.data.sync.realtime.RealtimeSyncCoordinator
import com.promenar.infinity.data.sync.realtime.RealtimeSyncEngine
import com.promenar.infinity.data.sync.realtime.RealtimeSyncLifecycleHooks
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncOpLogStore
import com.promenar.infinity.data.sync.realtime.SyncPeerNowResult
import com.promenar.infinity.data.sync.realtime.TransportProvider
import com.promenar.infinity.data.sync.realtime.VerifiedBaseline
import com.promenar.infinity.data.sync.realtime.cas.RECORDING_AUDIO_RELATIVE_PATH
import com.promenar.infinity.data.sync.realtime.discovery.JmDnsPeerDiscovery
import com.promenar.infinity.data.sync.realtime.discovery.REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.discovery.VOICE_REALTIME_SYNC_SERVICE_TYPE
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.SecretPayloadAead
import com.promenar.infinity.data.sync.realtime.store.rotateRealtimeReplicaAfterRestoreInTx
import com.promenar.infinity.data.sync.realtime.trust.RealtimePairingQrPayload
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.recording.RecordingAudioArchiveCoordinator
import com.promenar.infinity.recording.RecordingAudioSyncState
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingSyncMode
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.parseRecordingCasSessionId
import com.promenar.infinity.recording.validSessionId
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.brand.VoiceStorageConventions
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Infinity Voice 单域（仅 `SyncDomain.RECORDING` + `recording:<uuid>/audio.m4a`）实时局域网同步协调器。
 *
 * 硬隔离契约：
 * - mDNS 服务类型强制使用 `VOICE_REALTIME_SYNC_SERVICE_TYPE`（`_infvoice-sync._tcp.local.`），禁止混用 Deck 服务类型；
 * - 二维码配对前缀强制使用 `RealtimePairingQrPayload.VOICE_PREFIX`（`infinityvoice://realtime-pair/v1/`），显式拒绝 Deck 二维码；
 * - 偏好命名空间固定为 `"voice_realtime_sync"`，默认设备标签为 `brand.displayName`（`"Infinity Voice"`）；
 * - 非录音领域变更在本地提交、基准交换与增量应用三处统一失败关闭。
 */
public class VoiceSyncCoordinator(
    private val database: VoiceSyncDatabase,
    private val preferences: KeyValueStoreFactory,
    private val secretStore: SecretStore,
    private val recordingStore: RecordingStore,
    private val hotwordStore: RecordingHotwordStore,
    private val voiceStore: RecordingVoiceStore,
    private val transport: TransportProvider,
    private val brand: VoiceBrandConfig = VoiceBrandConfig.Default,
    private val casRoot: Path,
    deviceName: String = brand.displayName,
    platform: String,
    discovery: PeerDiscovery? = null,
    acquireMulticastLock: ((String) -> AutoCloseable)? = null,
    private val archiveCoordinator: RecordingAudioArchiveCoordinator? = null,
    private val onProjectionApplied: (suspend (VoiceRecordingProjectionReport) -> Unit)? = null,
    private val onAudioStatesChanged: ((Map<String, RecordingAudioSyncState>) -> Unit)? = null,
    private val refreshPaths: ((force: Boolean) -> Unit)? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : RealtimeSyncCoordinator {

    init {
        require(brand.mdnsServiceType != REALTIME_SYNC_SERVICE_TYPE) {
            "Infinity Voice 严禁使用 Infinity Deck 的 mDNS 服务类型：$REALTIME_SYNC_SERVICE_TYPE"
        }
        require(brand.pairingQrPrefix != RealtimePairingQrPayload.PREFIX) {
            "Infinity Voice 严禁使用 Infinity Deck 的二维码协议前缀：${RealtimePairingQrPayload.PREFIX}"
        }
        Files.createDirectories(casRoot)
    }

    private val asyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secretAead = SecretPayloadAead(secretStore)

    public val domainApplier: VoiceRecordingDomainApplier = VoiceRecordingDomainApplier(
        recordingStore = recordingStore,
        hotwordStore = hotwordStore,
        voiceStore = voiceStore,
        tombstoneWatermarkStore = preferences.open(TOMBSTONE_WATERMARK_NAMESPACE),
        clockMillis = clockMillis,
    ).also { applier ->
        applier.secretRecordDecoder = { record ->
            decryptSecretRecordBody(record)
        }
    }

    private val _audioSyncStates = MutableStateFlow<Map<String, RecordingAudioSyncState>>(emptyMap())
    public val audioSyncStates: StateFlow<Map<String, RecordingAudioSyncState>> = _audioSyncStates.asStateFlow()

    private val resolvedDiscovery: PeerDiscovery = discovery ?: JmDnsPeerDiscovery(
        paths = transport.paths,
        serviceType = brand.mdnsServiceType,
        acquireMulticastLock = acquireMulticastLock,
    )

    private val lifecycleHooks = object : RealtimeSyncLifecycleHooks {
        override suspend fun onSeedAndInitialize(store: RoomSyncOpLogStore, localDeviceId: DeviceId) {
            var cachedBatch: List<Mutation>? = null
            store.seedExistingRecords { offset ->
                if (offset > 0L) {
                    emptyList()
                } else {
                    val computed = cachedBatch ?: domainApplier.collectSeedMutations(
                        localDeviceId = localDeviceId,
                        smallObjectStore = engine.smallObjectStore,
                        syncMode = recordingStore.syncMode,
                    ).also { cachedBatch = it }
                    computed
                }
            }
            projectAndDispatch()
        }

        override fun wrapStoreWithProjection(store: RoomSyncOpLogStore): SyncOpLogStore =
            ProjectingSyncOpLogStore(delegate = store)
    }

    public val engine: RealtimeSyncEngine = RealtimeSyncEngine(
        database = database,
        preferences = preferences,
        secretStore = secretStore,
        transport = transport,
        discovery = resolvedDiscovery,
        casRoot = casRoot,
        ownerRootResolver = ::resolveRecordingOwnerRoot,
        deviceName = deviceName,
        platform = platform,
        appliers = buildVoiceSingleDomainAppliers(domainApplier, VoiceSingleDomainCasPolicy),
        outboundNormalizer = VoiceSingleDomainNormalizer,
        lifecycleHooks = lifecycleHooks,
        qrUriPrefix = brand.pairingQrPrefix,
        defaultDeviceLabel = brand.displayName,
        preferenceNamespace = VoiceStorageConventions.SYNC_PREFERENCE_NAMESPACE,
        casOwnerPolicy = VoiceSingleDomainCasPolicy,
        allowRecordingAudioPull = { recordingStore.syncMode == RecordingSyncMode.TEXT_AND_M4A },
        onRecordingMaterialized = ::handleRecordingAudioMaterialized,
        onRecordingSyncModeUpdated = { mode ->
            recordingStore.syncMode = mode
            refreshAudioSyncStates()
        },
        initialRecordingSyncMode = recordingStore.syncMode,
        refreshPaths = refreshPaths,
        clockMillis = clockMillis,
    )

    override val status: StateFlow<RealtimeSyncStatus>
        get() = engine.status

    override val remoteAppliedDomains: Flow<Set<SyncDomain>>
        get() = engine.remoteAppliedDomains

    override suspend fun start() {
        engine.start()
        refreshAudioSyncStates()
    }

    override suspend fun stop() {
        engine.stop()
    }

    override suspend fun setEnabled(enabled: Boolean) {
        engine.setEnabled(enabled)
    }

    override suspend fun refreshNetworkPaths(force: Boolean) {
        engine.refreshNetworkPaths(force)
    }

    override suspend fun setSecretsEnabled(enabled: Boolean) {
        engine.setSecretsEnabled(enabled)
    }

    override suspend fun setPeerSecretsEnabled(deviceId: DeviceId, enabled: Boolean) {
        engine.setPeerSecretsEnabled(deviceId, enabled)
    }

    override suspend fun setRecordingSyncMode(mode: RecordingSyncMode) {
        recordingStore.syncMode = mode
        engine.setRecordingSyncMode(mode)
        if (mode == RecordingSyncMode.TEXT_AND_M4A) {
            publishAllExistingAudioArchives()
        }
        refreshAudioSyncStates()
    }

    override suspend fun generatePairingQr(): GeneratedPairingQr =
        engine.generatePairingQr()

    override suspend fun beginPairing(target: PairingTarget): PairingId {
        if (target is PairingTarget.QrUri) {
            val trimmed = target.uri.trim()
            require(!trimmed.startsWith(RealtimePairingQrPayload.PREFIX, ignoreCase = true)) {
                "检测到 Infinity Deck 配对二维码；Infinity Voice 仅支持 ${brand.pairingQrPrefix} 独立配对码"
            }
            require(trimmed.startsWith(brand.pairingQrPrefix)) {
                "不支持的配对二维码协议前缀，请使用 ${brand.displayName} 生成的配对二维码"
            }
            requireNotNull(RealtimePairingQrPayload.decode(trimmed, brand.pairingQrPrefix)) {
                "配对二维码格式无效或已损坏"
            }
        }
        return engine.beginPairing(target)
    }

    override suspend fun confirmPairing(
        id: PairingId,
        accepted: Boolean,
        syncSecretsEnabled: Boolean?,
    ) {
        engine.confirmPairing(id = id, accepted = accepted, syncSecretsEnabled = syncSecretsEnabled)
    }

    override suspend fun setPeerPaused(deviceId: DeviceId, paused: Boolean) {
        engine.setPeerPaused(deviceId, paused)
    }

    override suspend fun revokePeer(deviceId: DeviceId) {
        engine.revokePeer(deviceId)
    }

    override suspend fun syncPeerNow(deviceId: DeviceId): SyncPeerNowResult {
        val result = engine.syncPeerNow(deviceId)
        projectAndDispatch()
        return result
    }

    /**
     * 通知同步引擎指定本地录音会话已创建、更新或删除：
     * - 当同步模式为 `OFF` 或引擎未处于运行态时静默跳过（下次启动或手动同步会通过播种/增量对齐）；
     * - 当同步模式为 `TEXT_AND_M4A` 且本地已完成录音尚未生成 `audio.m4a` 时，按需调用 [archiveCoordinator] 生成 M4A 后一并推送 CAS。
     */
    public suspend fun notifyLocalRecordingChanged(
        sessionId: String,
        deleted: Boolean = false,
    ) {
        if (!validSessionId(sessionId)) return
        val mode = recordingStore.syncMode
        if (mode == RecordingSyncMode.OFF) return

        val archiver = archiveCoordinator
        if (!deleted && mode == RecordingSyncMode.TEXT_AND_M4A && archiver != null) {
            val session = runCatching { recordingStore.readSession(sessionId) }.getOrNull()
            val m4a = recordingStore.archiveAudio(sessionId)
            if (session != null && session.phase != RecordingPhase.Recording &&
                !recordingStore.isCapturing(sessionId) && !m4a.isFile &&
                recordingStore.audio(sessionId).let { it.isFile && it.length() > RecordingStore.WAV_HEADER_BYTES }
            ) {
                runCatching { archiver.archiveSession(session, RecordingArchivePolicy.KEEP_PCM) }
            }
        }

        val plan = domainApplier.encodeLocalSessionPublishPlan(
            sessionId = sessionId,
            deleted = deleted,
            syncMode = mode,
        ) ?: return

        val m4aPath = plan.audioM4aFile
        val ownerId = plan.casOwnerId
        if (m4aPath != null && ownerId != null) {
            runCatching {
                engine.ingestSmallObject(
                    ownerId = ownerId,
                    relativePath = RECORDING_AUDIO_RELATIVE_PATH,
                    sourceFile = m4aPath,
                    mimeType = VoiceRecordingDomainApplier.RECORDING_M4A_MIME,
                )
            }
        }

        engine.withRunningStoreOrNull { _, rawStore, signalPeers ->
            val casDelete = plan.casDeleteMutation
            if (casDelete != null) {
                rawStore.commitLocal(
                    LocalMutationBatch(
                        lane = SyncLane.DATA,
                        domain = SyncDomain.CAS_MANIFEST,
                        mutations = listOf(casDelete),
                    ),
                )
            }
            rawStore.commitLocal(
                LocalMutationBatch(
                    lane = SyncLane.DATA,
                    domain = SyncDomain.RECORDING,
                    mutations = listOf(plan.sessionMutation),
                ),
            )
            signalPeers()
        }
        refreshAudioSyncStates()
    }

    /** 供 `RecordingController.onLocalSessionChanged` 非挂起回调直接触发增量同步发布。 */
    public fun publishLocalRecordingChangedAsync(sessionId: String, deleted: Boolean = false) {
        asyncScope.launch {
            try {
                notifyLocalRecordingChanged(sessionId = sessionId, deleted = deleted)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 引擎未启动或瞬时 IO 异常不阻断本地录音主路径。
            }
        }
    }

    /** 通知同步引擎本机热词库已更新。 */
    public suspend fun notifyLocalHotwordsChanged() {
        if (recordingStore.syncMode == RecordingSyncMode.OFF) return
        val mutation = domainApplier.encodeLocalHotwordsMutation()
        engine.withRunningStoreOrNull { _, rawStore, signalPeers ->
            rawStore.commitLocal(
                LocalMutationBatch(
                    lane = SyncLane.DATA,
                    domain = SyncDomain.RECORDING,
                    mutations = listOf(mutation),
                ),
            )
            signalPeers()
        }
    }

    /** 通知同步引擎本机声纹库已更新（走 `SyncLane.SECRET` 加密通道）。 */
    public suspend fun notifyLocalVoiceprintsChanged() {
        if (recordingStore.syncMode == RecordingSyncMode.OFF) return
        val mutation = domainApplier.encodeLocalVoiceprintsMutation()
        engine.withRunningStoreOrNull { _, rawStore, signalPeers ->
            if (!status.value.globalSecretsEnabled) return@withRunningStoreOrNull
            rawStore.commitLocal(
                LocalMutationBatch(
                    lane = SyncLane.SECRET,
                    domain = SyncDomain.RECORDING,
                    mutations = listOf(mutation),
                ),
            )
            signalPeers()
        }
    }

    /** 备份恢复或 `.iwb` 导入合并完成后轮换副本纪元并重新播种，确保连接对端自动重新对齐全量基准。 */
    public suspend fun rotateReplicaAfterRestore() {
        val wasEnabled = status.value.enabled
        stop()
        database.runSyncTransaction {
            database.rotateRealtimeReplicaAfterRestoreInTx()
        }
        if (wasEnabled) {
            start()
        }
    }

    override fun close() {
        asyncScope.cancel()
        engine.close()
    }

    private fun resolveRecordingOwnerRoot(ownerId: String): Path? {
        val sessionId = parseRecordingCasSessionId(ownerId) ?: return null
        if (!validSessionId(sessionId)) return null
        return recordingStore.sessionDirectoryForSync(sessionId)
    }

    private suspend fun handleRecordingAudioMaterialized(sessionId: String) {
        val states = domainApplier.onRecordingAudioMaterialized(
            database = database,
            sessionId = sessionId,
            syncMode = recordingStore.syncMode,
        )
        _audioSyncStates.value = states
        onAudioStatesChanged?.invoke(states)
        onProjectionApplied?.invoke(
            VoiceRecordingProjectionReport(
                touchedSessionIds = setOf(sessionId),
                deletedSessionIds = emptySet(),
                hotwordsUpdated = false,
                hotwordsEncoded = null,
                voiceprintsUpdated = false,
                voiceprintsEncoded = null,
                audioSyncStates = states,
            ),
        )
    }

    private suspend fun publishAllExistingAudioArchives() {
        for (session in recordingStore.listSessions()) {
            if (session.phase != RecordingPhase.Recording &&
                !recordingStore.isCapturing(session.id) &&
                recordingStore.archiveAudio(session.id).isFile
            ) {
                runCatching { notifyLocalRecordingChanged(sessionId = session.id, deleted = false) }
            }
        }
    }

    private suspend fun refreshAudioSyncStates() {
        val states = domainApplier.computeAudioSyncStates(
            database = database,
            syncMode = recordingStore.syncMode,
        )
        _audioSyncStates.value = states
        onAudioStatesChanged?.invoke(states)
    }

    private suspend fun projectAndDispatch() {
        val report = domainApplier.projectPendingToStores(
            database = database,
            syncMode = recordingStore.syncMode,
        )
        _audioSyncStates.value = report.audioSyncStates
        onAudioStatesChanged?.invoke(report.audioSyncStates)
        if (report.hasChanges) {
            onProjectionApplied?.invoke(report)
        }
    }

    private fun decryptSecretRecordBody(
        record: VoiceRecordingDomainApplier.SyncRecordEntitySnapshot,
    ): String? {
        if (record.lane != SyncLane.SECRET.code) {
            return runCatching { record.payload.decodeToString(throwOnInvalidSequence = true) }.getOrNull()
        }
        val resolvedDomain = SyncDomain.entries.firstOrNull { it.code == record.domain } ?: return null
        val header = Mutation(
            lane = SyncLane.SECRET,
            domain = resolvedDomain,
            entityId = record.entityId,
            recordKey = record.recordKey,
            version = LamportVersion(record.lamport, DeviceId(record.writerId), record.writerSeq),
            payload = ByteArray(0),
        )
        val plain = runCatching { secretAead.decrypt(header, record.payload) }.getOrNull() ?: return null
        return try {
            plain.decodeToString(throwOnInvalidSequence = true)
        } finally {
            plain.fill(0)
        }
    }

    private inner class ProjectingSyncOpLogStore(
        private val delegate: RoomSyncOpLogStore,
    ) : SyncOpLogStore by delegate {
        override suspend fun applyDelta(peer: PeerFence, batch: DeltaBatch): DurableAck {
            val ack = delegate.applyDelta(peer, batch)
            projectAndDispatch()
            return ack
        }

        override suspend fun applyBaseline(peer: PeerFence, baseline: VerifiedBaseline): DurableAck {
            val ack = delegate.applyBaseline(peer, baseline)
            projectAndDispatch()
            return ack
        }
    }

    public companion object {
        public const val DEFAULT_MDNS_SERVICE_TYPE: String = VOICE_REALTIME_SYNC_SERVICE_TYPE
        public const val DEFAULT_PAIRING_QR_PREFIX: String = RealtimePairingQrPayload.VOICE_PREFIX
        private const val TOMBSTONE_WATERMARK_NAMESPACE = "voice_sync_projected_tombstones"
    }
}
