package com.promenar.infinity.voice.sync

import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DomainApplier
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.MergeResult
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncWriteTx
import com.promenar.infinity.data.sync.realtime.cas.CasManifestDomainApplier
import com.promenar.infinity.data.sync.realtime.cas.CasOwnerObjectPolicy
import com.promenar.infinity.data.sync.realtime.cas.RECORDING_AUDIO_RELATIVE_PATH
import com.promenar.infinity.data.sync.realtime.cas.SmallObjectStore
import com.promenar.infinity.data.sync.realtime.store.OutboundMutationNormalizer
import com.promenar.infinity.data.sync.realtime.store.RealtimeSyncDatabase
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.recording.RECORDING_MAX_OBJECT_BYTES
import com.promenar.infinity.recording.RecordingAudioSyncState
import com.promenar.infinity.recording.RecordingHotwordPolicy
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingSyncMode
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.contracts.RecordingArchiveInfo
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.decodeRecordingSession
import com.promenar.infinity.recording.parseRecordingCasSessionId
import com.promenar.infinity.recording.recordingCasOwnerId
import com.promenar.infinity.recording.resolveRecordingAudioSyncState
import com.promenar.infinity.recording.validSessionId
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 与 `:shared` `RecordingSyncSnapshotPayload` 线格式兼容的录音会话单域同步快照载荷。
 */
@Serializable
public data class VoiceRecordingSnapshotPayload(
    val schemaVersion: Long = CURRENT_SCHEMA_VERSION,
    val transcriptJson: String,
    val envelopeJson: String? = null,
    val audioSha256: String? = null,
    val audioByteSize: Long? = null,
    val updatedAtMs: Long,
) {
    public companion object {
        public const val CURRENT_SCHEMA_VERSION: Long = 1L
    }
}

/** 本地录音会话变更编码计划（含会话快照变更与可选的 `audio.m4a` CAS 入库/墓碑操作）。 */
public data class LocalRecordingPublishPlan(
    val sessionMutation: Mutation,
    val audioM4aFile: Path? = null,
    val casOwnerId: String? = null,
    val casDeleteMutation: Mutation? = null,
)

/** 远端记录与墓碑投影至本地文件仓库后的结果摘要。 */
public data class VoiceRecordingProjectionReport(
    val touchedSessionIds: Set<String>,
    val deletedSessionIds: Set<String>,
    val hotwordsUpdated: Boolean,
    val hotwordsEncoded: String?,
    val voiceprintsUpdated: Boolean,
    val voiceprintsEncoded: String?,
    val audioSyncStates: Map<String, RecordingAudioSyncState>,
) {
    public val hasChanges: Boolean
        get() = touchedSessionIds.isNotEmpty() || deletedSessionIds.isNotEmpty() ||
            hotwordsUpdated || voiceprintsUpdated
}

/**
 * Infinity Voice 严格单域 CAS 所有者策略：
 * 仅允许 `recording:<uuid>` 所有者且相对路径必须为 `audio.m4a`，拒绝任何聊天/工作区/剧场对象。
 */
public object VoiceSingleDomainCasPolicy : CasOwnerObjectPolicy {
    override fun maxBytesForOwner(
        ownerId: String,
        defaultMaxObjectBytes: Long,
        recordingMaxObjectBytes: Long,
    ): Long {
        requireNotNull(parseRecordingCasSessionId(ownerId)) {
            "Infinity Voice 仅允许录音会话 CAS 所有者，拒绝：$ownerId"
        }
        return recordingMaxObjectBytes
    }

    override fun validateOwnerAndPath(ownerId: String, relativePath: String) {
        val sessionId = parseRecordingCasSessionId(ownerId)
            ?: throw IllegalArgumentException("Infinity Voice 仅允许录音会话 CAS 所有者，拒绝：$ownerId")
        require(validSessionId(sessionId)) { "录音 CAS 会话标识须为规范 UUID" }
        require(relativePath == RECORDING_AUDIO_RELATIVE_PATH) {
            "Infinity Voice 录音 CAS 仅允许 $RECORDING_AUDIO_RELATIVE_PATH，拒绝：$relativePath"
        }
    }
}

/**
 * Infinity Voice 单域出站/入站变更过滤器：
 * 严格放行 `SyncDomain.RECORDING` 与 `recording:<uuid>/audio.m4a` 的 `SyncDomain.CAS_MANIFEST`，
 * 任何其它 Deck 多域变更在本地提交、基准导入或出站复制阶段一律拒绝。
 */
public object VoiceSingleDomainNormalizer : OutboundMutationNormalizer {
    override fun isValidLocalCommit(mutation: Mutation): Boolean = isAllowedVoiceMutation(mutation)

    override fun normalizeAccepted(mutation: Mutation): Mutation? =
        mutation.takeIf(::isAllowedVoiceMutation)

    override fun normalizeOutbound(mutation: Mutation): Mutation? =
        mutation.takeIf(::isAllowedVoiceMutation)

    public fun isAllowedVoiceMutation(mutation: Mutation): Boolean = when (mutation.domain) {
        SyncDomain.RECORDING -> true
        SyncDomain.CAS_MANIFEST ->
            mutation.lane == SyncLane.DATA &&
                parseRecordingCasSessionId(mutation.entityId) != null &&
                mutation.recordKey == RECORDING_AUDIO_RELATIVE_PATH
        else -> false
    }
}

/** 对所有非录音领域显式失败关闭的守卫应用器，阻断任何越界远端变更落库。 */
internal class VoiceRejectingDomainApplier(
    override val domain: SyncDomain,
) : DomainApplier {
    override fun validate(mutation: Mutation) {
        throw IllegalArgumentException("Infinity Voice 仅支持单域 RECORDING 同步，拒绝非录音域变更：$domain")
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        return MergeResult.IDEMPOTENT_NOOP
    }
}

/** 构建覆盖全部 [SyncDomain] 的单域安全应用器表（非录音领域全部注册失败关闭守卫）。 */
public fun buildVoiceSingleDomainAppliers(
    recordingApplier: VoiceRecordingDomainApplier,
    casOwnerPolicy: CasOwnerObjectPolicy = VoiceSingleDomainCasPolicy,
): Map<SyncDomain, DomainApplier> = buildMap {
    for (domain in SyncDomain.entries) {
        when (domain) {
            SyncDomain.RECORDING -> put(domain, recordingApplier)
            SyncDomain.CAS_MANIFEST -> put(domain, CasManifestDomainApplier(ownerPolicy = casOwnerPolicy))
            else -> put(domain, VoiceRejectingDomainApplier(domain))
        }
    }
}

/**
 * Infinity Voice 单域 `SyncDomain.RECORDING` 应用器与本地文件仓库（`RecordingStore` /
 * `RecordingHotwordStore` / `RecordingVoiceStore`）双向快照编解码与投影器。
 *
 * 记录键约定：
 * - `<sessionUuid>` + `recordKey = "snapshot"`（`SyncLane.DATA`）：录音会话元数据、转写分段、整理摘要与波形包络；
 * - `"voice_library"` + `recordKey = "hotwords"`（`SyncLane.DATA`）：独立版热词库；
 * - `"voice_library"` + `recordKey = "voiceprints"`（`SyncLane.SECRET`）：声纹库（落库经 `SecretPayloadAead` 加密）。
 */
public class VoiceRecordingDomainApplier(
    private val recordingStore: RecordingStore,
    private val hotwordStore: RecordingHotwordStore,
    private val voiceStore: RecordingVoiceStore,
    private val tombstoneWatermarkStore: KeyValueStore? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : DomainApplier {

    override val domain: SyncDomain = SyncDomain.RECORDING

    private val projectionMutex = Mutex()
    private val inMemoryTombstoneWatermarks = HashMap<String, String>()

    override fun validate(mutation: Mutation) {
        require(mutation.domain == SyncDomain.RECORDING) {
            "仅允许 SyncDomain.RECORDING 变更，实际为：${mutation.domain}"
        }
        require((mutation.deletedAtMs == null) == (mutation.payload != null)) {
            "录音同步变更的删除时间与载荷状态不一致"
        }
        when {
            validSessionId(mutation.entityId) -> {
                require(mutation.lane == SyncLane.DATA) { "录音会话快照必须走 DATA 通道" }
                require(mutation.recordKey == RECORDING_SNAPSHOT_KEY) {
                    "录音会话同步记录键无效：${mutation.recordKey}"
                }
                if (mutation.deletedAtMs == null) {
                    val decoded = decodeSnapshotPayload(checkNotNull(mutation.payload))
                    validateSnapshotPayload(mutation.entityId, decoded)
                }
            }
            mutation.entityId == VOICE_LIBRARY_ENTITY_ID && mutation.recordKey == HOTWORDS_RECORD_KEY -> {
                require(mutation.lane == SyncLane.DATA) { "热词库同步必须走 DATA 通道" }
                if (mutation.deletedAtMs == null) {
                    val text = checkNotNull(mutation.payload).decodeToString(throwOnInvalidSequence = true)
                    RecordingHotwordPolicy.decode(text)
                }
            }
            mutation.entityId == VOICE_LIBRARY_ENTITY_ID && mutation.recordKey == VOICEPRINTS_RECORD_KEY -> {
                require(mutation.lane == SyncLane.SECRET) { "声纹库同步必须走加密 SECRET 通道" }
                if (mutation.deletedAtMs == null) {
                    val text = checkNotNull(mutation.payload).decodeToString(throwOnInvalidSequence = true)
                    RecordingVoiceStore.decode(text)
                }
            }
            else -> throw IllegalArgumentException(
                "不支持的录音同步实体或记录键：${mutation.entityId}/${mutation.recordKey}",
            )
        }
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        // RoomSyncOpLogStore 在同一事务内持久化权威 sync_records / sync_tombstones（projection_state = 1），
        // 事务提交后由 projectPendingToStores 原子投影至文件系统，避免在 SQLite 事务内执行阻塞磁盘文件替换。
        return MergeResult.MERGED
    }

    /** 将本地指定录音会话的当前磁盘状态编码为单域同步变更计划；正在录制中的会话暂不发布。 */
    public suspend fun encodeLocalSessionPublishPlan(
        sessionId: String,
        deleted: Boolean,
        syncMode: RecordingSyncMode = recordingStore.syncMode,
    ): LocalRecordingPublishPlan? = withContext(Dispatchers.IO) {
        require(validSessionId(sessionId)) { "录音会话标识须为规范 UUID：$sessionId" }
        if (!deleted && recordingStore.isCapturing(sessionId)) return@withContext null

        val casOwnerId = recordingCasOwnerId(sessionId)
        val session = if (deleted) null else runCatching { recordingStore.readSession(sessionId) }.getOrNull()
        if (deleted || session == null) {
            val now = clockMillis()
            return@withContext LocalRecordingPublishPlan(
                sessionMutation = Mutation(
                    lane = SyncLane.DATA,
                    domain = SyncDomain.RECORDING,
                    entityId = sessionId,
                    recordKey = RECORDING_SNAPSHOT_KEY,
                    version = ZERO_VERSION,
                    payload = null,
                    deletedAtMs = now,
                ),
                casOwnerId = casOwnerId,
                casDeleteMutation = Mutation(
                    lane = SyncLane.DATA,
                    domain = SyncDomain.CAS_MANIFEST,
                    entityId = casOwnerId,
                    recordKey = RECORDING_AUDIO_RELATIVE_PATH,
                    version = ZERO_VERSION,
                    payload = null,
                    deletedAtMs = now,
                ),
            )
        }

        if (session.phase == RecordingPhase.Recording) return@withContext null

        val m4aFile = recordingStore.archiveAudio(sessionId)
        val validM4a = m4aFile.takeIf { file ->
            file.isFile && !Files.isSymbolicLink(file.toPath()) &&
                file.length() in 1L..RECORDING_MAX_OBJECT_BYTES
        }
        val includeAudio = syncMode == RecordingSyncMode.TEXT_AND_M4A && validM4a != null
        val audioSha256 = if (includeAudio) Sha256Utils.hashFile(checkNotNull(validM4a)) else null
        val audioByteSize = if (includeAudio) checkNotNull(validM4a).length() else null

        val portableSession = sanitizeForPortableSnapshot(
            session = session,
            m4aFile = if (includeAudio) validM4a else null,
            m4aBytes = audioByteSize,
            m4aSha256 = audioSha256,
        )
        val envelopeFile = recordingStore.envelopeFile(sessionId)
        val envelopeJson = envelopeFile.takeIf { it.isFile && it.length() <= MAX_ENVELOPE_BYTES }
            ?.let { runCatching { it.readText() }.getOrNull() }

        val updatedAtMs = maxOf(
            session.organizedSource?.completedAt ?: 0L,
            session.createdAt,
            clockMillis(),
        )
        val snapshotPayload = VoiceRecordingSnapshotPayload(
            schemaVersion = VoiceRecordingSnapshotPayload.CURRENT_SCHEMA_VERSION,
            transcriptJson = snapshotJson.encodeToString(portableSession),
            envelopeJson = envelopeJson,
            audioSha256 = audioSha256,
            audioByteSize = audioByteSize,
            updatedAtMs = updatedAtMs,
        )
        val encoded = snapshotJson.encodeToString(snapshotPayload).encodeToByteArray()

        LocalRecordingPublishPlan(
            sessionMutation = Mutation(
                lane = SyncLane.DATA,
                domain = SyncDomain.RECORDING,
                entityId = sessionId,
                recordKey = RECORDING_SNAPSHOT_KEY,
                version = ZERO_VERSION,
                payload = encoded,
            ),
            audioM4aFile = if (includeAudio) validM4a?.toPath() else null,
            casOwnerId = casOwnerId,
        )
    }

    /** 将本机热词库编码为单域同步变更。 */
    public suspend fun encodeLocalHotwordsMutation(): Mutation = withContext(Dispatchers.IO) {
        val entries = hotwordStore.read()
        val encoded = RecordingHotwordPolicy.encode(entries).encodeToByteArray()
        Mutation(
            lane = SyncLane.DATA,
            domain = SyncDomain.RECORDING,
            entityId = VOICE_LIBRARY_ENTITY_ID,
            recordKey = HOTWORDS_RECORD_KEY,
            version = ZERO_VERSION,
            payload = encoded,
        )
    }

    /** 将本机声纹库编码为加密通道（`SyncLane.SECRET`）单域同步变更。 */
    public suspend fun encodeLocalVoiceprintsMutation(): Mutation = withContext(Dispatchers.IO) {
        val people = voiceStore.read()
        val encoded = RecordingVoiceStore.encode(people).encodeToByteArray()
        Mutation(
            lane = SyncLane.SECRET,
            domain = SyncDomain.RECORDING,
            entityId = VOICE_LIBRARY_ENTITY_ID,
            recordKey = VOICEPRINTS_RECORD_KEY,
            version = ZERO_VERSION,
            payload = encoded,
        )
    }

    /**
     * 首次建库或恢复纪元轮换后，将本机既有已完成录音会话、热词库、声纹库与 `audio.m4a` 播种进同步日志仓库。
     */
    public suspend fun collectSeedMutations(
        localDeviceId: DeviceId,
        smallObjectStore: SmallObjectStore,
        syncMode: RecordingSyncMode,
    ): List<Mutation> = withContext(Dispatchers.IO) {
        val mutations = mutableListOf<Mutation>()
        var seq = 1L
        fun nextVersion(): LamportVersion = LamportVersion(seq, localDeviceId, seq).also { seq += 1L }

        val sessions = recordingStore.listSessions()
            .filter { it.phase != RecordingPhase.Recording && !recordingStore.isCapturing(it.id) }
            .sortedBy { it.id }

        for (session in sessions) {
            val plan = encodeLocalSessionPublishPlan(
                sessionId = session.id,
                deleted = false,
                syncMode = syncMode,
            ) ?: continue
            val m4aPath = plan.audioM4aFile
            val ownerId = plan.casOwnerId
            if (m4aPath != null && ownerId != null) {
                val casManifest = smallObjectStore.ingestLocalFile(
                    ownerId = ownerId,
                    relativePath = RECORDING_AUDIO_RELATIVE_PATH,
                    sourceFile = m4aPath,
                    mimeType = RECORDING_M4A_MIME,
                )
                mutations += casManifest.copy(version = nextVersion())
            }
            mutations += plan.sessionMutation.copy(version = nextVersion())
        }

        val hotwords = runCatching { hotwordStore.read() }.getOrDefault(emptyList())
        if (hotwords.isNotEmpty()) {
            mutations += encodeLocalHotwordsMutation().copy(version = nextVersion())
        }

        val voiceprints = runCatching { voiceStore.read() }.getOrDefault(emptyList())
        if (voiceprints.isNotEmpty()) {
            mutations += encodeLocalVoiceprintsMutation().copy(version = nextVersion())
        }

        mutations
    }

    /**
     * 将同步数据库中尚未投影的 `SyncDomain.RECORDING` 权威记录与墓碑原子应用到本地文件存储，
     * 并刷新每个录音会话的音频就绪状态（`READY` / `SYNCING` / `TEXT_ONLY`）。
     */
    public suspend fun projectPendingToStores(
        database: RealtimeSyncDatabase,
        syncMode: RecordingSyncMode,
    ): VoiceRecordingProjectionReport = projectionMutex.withLock {
        withContext(Dispatchers.IO) {
            val dao = database.realtimeSyncDao()
            val touchedSessions = linkedSetOf<String>()
            val deletedSessions = linkedSetOf<String>()
            var hotwordsUpdated = false
            var hotwordsEncoded: String? = null
            var voiceprintsUpdated = false
            var voiceprintsEncoded: String? = null

            val pendingRecords = dao.pendingProjection(SyncLane.DATA.code, SyncDomain.RECORDING.code) +
                dao.pendingProjection(SyncLane.SECRET.code, SyncDomain.RECORDING.code)

            for (record in pendingRecords) {
                when {
                    validSessionId(record.entityId) && record.recordKey == RECORDING_SNAPSHOT_KEY -> {
                        if (!recordingStore.isCapturing(record.entityId)) {
                            val payload = decodeSnapshotPayload(record.payload)
                            validateSnapshotPayload(record.entityId, payload)
                            val incoming = decodeRecordingSession(payload.transcriptJson)
                            val mergedSession = reconcileIncomingAudioMetadata(incoming, payload)
                            recordingStore.upsertSessionSnapshot(mergedSession, payload.envelopeJson)
                            touchedSessions += record.entityId
                            dao.markProjected(
                                lane = record.lane,
                                domain = record.domain,
                                entity = record.entityId,
                                record = record.recordKey,
                                lamport = record.lamport,
                                writerId = record.writerId,
                                writerSeq = record.writerSeq,
                            )
                        }
                    }
                    record.entityId == VOICE_LIBRARY_ENTITY_ID && record.recordKey == HOTWORDS_RECORD_KEY -> {
                        val raw = record.payload.decodeToString(throwOnInvalidSequence = true)
                        val validated = RecordingHotwordPolicy.decode(raw)
                        hotwordStore.write(validated)
                        hotwordsUpdated = true
                        hotwordsEncoded = RecordingHotwordPolicy.encode(validated)
                        dao.markProjected(
                            lane = record.lane,
                            domain = record.domain,
                            entity = record.entityId,
                            record = record.recordKey,
                            lamport = record.lamport,
                            writerId = record.writerId,
                            writerSeq = record.writerSeq,
                        )
                    }
                    record.entityId == VOICE_LIBRARY_ENTITY_ID && record.recordKey == VOICEPRINTS_RECORD_KEY -> {
                        val raw = decryptOrDecodeSecretRecordPayload(database, record)
                        if (raw != null) {
                            val validated = RecordingVoiceStore.decode(raw)
                            voiceStore.write(validated)
                            voiceprintsUpdated = true
                            voiceprintsEncoded = RecordingVoiceStore.encode(validated)
                            dao.markProjected(
                                lane = record.lane,
                                domain = record.domain,
                                entity = record.entityId,
                                record = record.recordKey,
                                lamport = record.lamport,
                                writerId = record.writerId,
                                writerSeq = record.writerSeq,
                            )
                        }
                    }
                }
            }

            val tombstones = dao.unshadowedTombstones(SyncLane.DATA.code, SyncDomain.RECORDING.code) +
                dao.unshadowedTombstones(SyncLane.SECRET.code, SyncDomain.RECORDING.code)
            for (tombstone in tombstones) {
                val watermarkKey = "${tombstone.lane}:${tombstone.entityId}:${tombstone.recordKey}"
                val versionToken = "${tombstone.lamport}:${tombstone.writerId}:${tombstone.writerSeq}"
                if (readTombstoneWatermark(watermarkKey) == versionToken) continue

                when {
                    validSessionId(tombstone.entityId) && tombstone.recordKey == RECORDING_SNAPSHOT_KEY -> {
                        if (!recordingStore.isCapturing(tombstone.entityId)) {
                            val existed = recordingStore.readSession(tombstone.entityId) != null ||
                                recordingStore.hasPlayableAudio(tombstone.entityId)
                            recordingStore.removeSessionIfIdle(tombstone.entityId)
                            writeTombstoneWatermark(watermarkKey, versionToken)
                            if (existed) {
                                deletedSessions += tombstone.entityId
                            }
                        }
                    }
                    tombstone.entityId == VOICE_LIBRARY_ENTITY_ID && tombstone.recordKey == HOTWORDS_RECORD_KEY -> {
                        hotwordStore.write(emptyList())
                        hotwordsUpdated = true
                        hotwordsEncoded = RecordingHotwordPolicy.encode(emptyList())
                        writeTombstoneWatermark(watermarkKey, versionToken)
                    }
                    tombstone.entityId == VOICE_LIBRARY_ENTITY_ID && tombstone.recordKey == VOICEPRINTS_RECORD_KEY -> {
                        voiceStore.write(emptyList())
                        voiceprintsUpdated = true
                        voiceprintsEncoded = RecordingVoiceStore.encode(emptyList())
                        writeTombstoneWatermark(watermarkKey, versionToken)
                    }
                }
            }

            val audioSyncStates = computeAudioSyncStates(database = database, syncMode = syncMode)
            VoiceRecordingProjectionReport(
                touchedSessionIds = touchedSessions,
                deletedSessionIds = deletedSessions,
                hotwordsUpdated = hotwordsUpdated,
                hotwordsEncoded = hotwordsEncoded,
                voiceprintsUpdated = voiceprintsUpdated,
                voiceprintsEncoded = voiceprintsEncoded,
                audioSyncStates = audioSyncStates,
            )
        }
    }

    /**
     * 当 `SmallObjectStore` 完成远端 `audio.m4a` 物化落盘后，刷新对应会话的 `RecordingAudioAvailability`
     * 并重新计算全量会话音频同步状态。
     */
    public suspend fun onRecordingAudioMaterialized(
        database: RealtimeSyncDatabase,
        sessionId: String,
        syncMode: RecordingSyncMode,
    ): Map<String, RecordingAudioSyncState> = projectionMutex.withLock {
        withContext(Dispatchers.IO) {
            if (validSessionId(sessionId) && !recordingStore.isCapturing(sessionId)) {
                val existing = runCatching { recordingStore.readSession(sessionId) }.getOrNull()
                val m4a = recordingStore.archiveAudio(sessionId)
                if (existing != null && m4a.isFile && m4a.length() > 0L) {
                    val wav = recordingStore.audio(sessionId)
                    val hasWav = wav.isFile && wav.length() > RecordingStore.WAV_HEADER_BYTES
                    val nextAvailability = if (hasWav) {
                        RecordingAudioAvailability.PCM_AND_ARCHIVE
                    } else {
                        RecordingAudioAvailability.ARCHIVE_ONLY
                    }
                    val archiveSha = existing.audio.archive?.sha256
                        ?.takeIf { SHA256_HEX_REGEX.matches(it) }
                        ?: Sha256Utils.hashFile(m4a)
                    val archiveInfo = existing.audio.archive ?: RecordingArchiveInfo(
                        format = RecordingAudioFormat.M4A_AAC_LC,
                        audioRevision = existing.audio.audioRevision,
                        pcmFrameCount = existing.audioBytes / 2L,
                        encodedBytes = m4a.length(),
                        sha256 = archiveSha,
                        createdAtEpochMs = clockMillis(),
                        targetBitrate = DEFAULT_M4A_BITRATE_BPS,
                        verificationVersion = 1,
                    )
                    val updated = existing.copy(
                        audio = existing.audio.copy(
                            availability = nextAvailability,
                            archive = archiveInfo.copy(encodedBytes = m4a.length(), sha256 = archiveSha),
                        ),
                    )
                    val envelopeFile = recordingStore.envelopeFile(sessionId)
                    val existingEnvelope = envelopeFile.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }
                    recordingStore.upsertSessionSnapshot(updated, existingEnvelope)
                }
            }
            computeAudioSyncStates(database = database, syncMode = syncMode)
        }
    }

    /** 计算所有本地录音会话的音频同步就绪状态。 */
    public suspend fun computeAudioSyncStates(
        database: RealtimeSyncDatabase,
        syncMode: RecordingSyncMode,
    ): Map<String, RecordingAudioSyncState> = withContext(Dispatchers.IO) {
        val dao = database.realtimeSyncDao()
        val sessions = recordingStore.listSessions()
        buildMap {
            for (session in sessions) {
                val hasLocalAudio = recordingStore.hasPlayableAudio(session.id)
                val record = dao.record(
                    lane = SyncLane.DATA.code,
                    domain = SyncDomain.RECORDING.code,
                    entity = session.id,
                    key = RECORDING_SNAPSHOT_KEY,
                )
                val snapshotExpectsM4a = record?.payload
                    ?.let { runCatching { decodeSnapshotPayload(it) }.getOrNull() }
                    ?.let { it.audioSha256 != null && (it.audioByteSize ?: 0L) > 0L } == true
                val casRefs = dao.casRefs(SyncDomain.CAS_MANIFEST.code, recordingCasOwnerId(session.id))
                val expectsM4a = snapshotExpectsM4a || casRefs.any { it.relativePath == RECORDING_AUDIO_RELATIVE_PATH }
                put(
                    session.id,
                    resolveRecordingAudioSyncState(
                        syncMode = syncMode,
                        hasLocalAudio = hasLocalAudio,
                        expectsM4a = expectsM4a,
                    ),
                )
            }
        }
    }

    internal var secretRecordDecoder: ((SyncRecordEntitySnapshot) -> String?)? = null

    internal data class SyncRecordEntitySnapshot(
        val lane: Int,
        val domain: Int,
        val entityId: String,
        val recordKey: String,
        val lamport: Long,
        val writerId: String,
        val writerSeq: Long,
        val payload: ByteArray,
    )

    private fun decryptOrDecodeSecretRecordPayload(
        database: RealtimeSyncDatabase,
        record: com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity,
    ): String? {
        val decoder = secretRecordDecoder
        if (decoder != null) {
            return decoder(
                SyncRecordEntitySnapshot(
                    lane = record.lane,
                    domain = record.domain,
                    entityId = record.entityId,
                    recordKey = record.recordKey,
                    lamport = record.lamport,
                    writerId = record.writerId,
                    writerSeq = record.writerSeq,
                    payload = record.payload,
                ),
            )
        }
        return runCatching { record.payload.decodeToString(throwOnInvalidSequence = true) }.getOrNull()
    }

    private fun reconcileIncomingAudioMetadata(
        incoming: RecordingSession,
        payload: VoiceRecordingSnapshotPayload,
    ): RecordingSession {
        val wav = recordingStore.audio(incoming.id)
        val m4a = recordingStore.archiveAudio(incoming.id)
        val hasLocalWav = wav.isFile && wav.length() > RecordingStore.WAV_HEADER_BYTES
        val hasLocalM4a = m4a.isFile && m4a.length() > 0L &&
            (payload.audioByteSize == null || m4a.length() == payload.audioByteSize)

        val resolvedAvailability = when {
            hasLocalWav && hasLocalM4a -> RecordingAudioAvailability.PCM_AND_ARCHIVE
            hasLocalWav -> RecordingAudioAvailability.PCM_ONLY
            hasLocalM4a -> RecordingAudioAvailability.ARCHIVE_ONLY
            payload.audioByteSize != null -> RecordingAudioAvailability.ARCHIVE_ONLY
            else -> RecordingAudioAvailability.PCM_ONLY
        }
        val archiveInfo = when {
            hasLocalM4a -> incoming.audio.archive ?: RecordingArchiveInfo(
                format = RecordingAudioFormat.M4A_AAC_LC,
                audioRevision = incoming.audio.audioRevision,
                pcmFrameCount = incoming.audioBytes / 2L,
                encodedBytes = m4a.length(),
                sha256 = payload.audioSha256 ?: Sha256Utils.hashFile(m4a),
                createdAtEpochMs = payload.updatedAtMs,
                targetBitrate = DEFAULT_M4A_BITRATE_BPS,
                verificationVersion = 1,
            )
            payload.audioByteSize != null -> incoming.audio.archive
            else -> null
        }
        return sanitizeForPortableSnapshot(
            session = incoming,
            m4aFile = if (hasLocalM4a) m4a else null,
            m4aBytes = if (hasLocalM4a) m4a.length() else payload.audioByteSize,
            m4aSha256 = payload.audioSha256,
        ).copy(
            audio = incoming.audio.copy(
                availability = resolvedAvailability,
                archive = archiveInfo,
            ),
        )
    }

    private fun sanitizeForPortableSnapshot(
        session: RecordingSession,
        m4aFile: File?,
        m4aBytes: Long?,
        m4aSha256: String?,
    ): RecordingSession {
        val archiveInfo = if (m4aFile != null && m4aBytes != null && m4aBytes > 0L) {
            val resolvedSha = m4aSha256 ?: session.audio.archive?.sha256 ?: Sha256Utils.hashFile(m4aFile)
            (session.audio.archive ?: RecordingArchiveInfo(
                format = RecordingAudioFormat.M4A_AAC_LC,
                audioRevision = session.audio.audioRevision,
                pcmFrameCount = session.audioBytes / 2L,
                encodedBytes = m4aBytes,
                sha256 = resolvedSha,
                createdAtEpochMs = clockMillis(),
                targetBitrate = DEFAULT_M4A_BITRATE_BPS,
                verificationVersion = 1,
            )).copy(encodedBytes = m4aBytes, sha256 = resolvedSha)
        } else {
            null
        }
        val portableAvailability = if (archiveInfo != null) {
            RecordingAudioAvailability.ARCHIVE_ONLY
        } else {
            RecordingAudioAvailability.PCM_ONLY
        }
        return session.copy(
            phase = if (session.phase == RecordingPhase.Recording) RecordingPhase.Interrupted else session.phase,
            documentId = null,
            documentHash = null,
            pendingDocumentHash = null,
            libraryDocumentSnapshotHash = null,
            captureRollbackPending = false,
            summaryPending = false,
            summaryProgress = null,
            reprocessThrough = null,
            reprocessText = "",
            audio = session.audio.copy(
                availability = portableAvailability,
                archive = archiveInfo,
            ),
        )
    }

    public fun decodeSnapshotPayload(raw: ByteArray): VoiceRecordingSnapshotPayload {
        val text = raw.decodeToString(throwOnInvalidSequence = true)
        return snapshotJson.decodeFromString<VoiceRecordingSnapshotPayload>(text)
    }

    private fun validateSnapshotPayload(entityId: String, payload: VoiceRecordingSnapshotPayload) {
        require(payload.schemaVersion == VoiceRecordingSnapshotPayload.CURRENT_SCHEMA_VERSION) {
            "不支持的录音同步快照 schemaVersion：${payload.schemaVersion}"
        }
        require((payload.audioSha256 == null) == (payload.audioByteSize == null)) {
            "录音同步快照的音频哈希与字节大小必须同时存在或同时为空"
        }
        if (payload.audioSha256 != null) {
            require(SHA256_HEX_REGEX.matches(payload.audioSha256)) {
                "录音同步快照的 audioSha256 格式无效"
            }
            val size = checkNotNull(payload.audioByteSize)
            require(size in 1L..RECORDING_MAX_OBJECT_BYTES) {
                "录音同步快照的 audioByteSize 超出合法范围：$size"
            }
        }
        val session = decodeRecordingSession(payload.transcriptJson)
        require(session.id == entityId) {
            "录音同步快照内的会话标识（${session.id}）与实体标识（$entityId）不一致"
        }
        require(session.phase != RecordingPhase.Recording) {
            "正在录制中的会话不允许进入跨设备同步快照"
        }
    }

    private fun readTombstoneWatermark(key: String): String? =
        tombstoneWatermarkStore?.getString(key, null) ?: synchronized(inMemoryTombstoneWatermarks) {
            inMemoryTombstoneWatermarks[key]
        }

    private fun writeTombstoneWatermark(key: String, token: String) {
        if (tombstoneWatermarkStore != null) {
            tombstoneWatermarkStore.edit(commit = true) { putString(key, token) }
        } else {
            synchronized(inMemoryTombstoneWatermarks) {
                inMemoryTombstoneWatermarks[key] = token
            }
        }
    }

    public companion object {
        public const val RECORDING_SNAPSHOT_KEY: String = "snapshot"
        public const val VOICE_LIBRARY_ENTITY_ID: String = "voice_library"
        public const val HOTWORDS_RECORD_KEY: String = "hotwords"
        public const val VOICEPRINTS_RECORD_KEY: String = "voiceprints"
        public const val RECORDING_M4A_MIME: String = "audio/mp4"

        private const val MAX_ENVELOPE_BYTES = 512L * 1024L
        private const val DEFAULT_M4A_BITRATE_BPS = 48_000
        private val SHA256_HEX_REGEX = Regex("[0-9a-f]{64}")
        private val ZERO_VERSION = LamportVersion(0L, DeviceId("0".repeat(64)), 0L)
        private val snapshotJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
