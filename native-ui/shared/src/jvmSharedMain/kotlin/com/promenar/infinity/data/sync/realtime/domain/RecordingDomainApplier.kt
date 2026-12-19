package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DomainApplier
import com.promenar.infinity.data.sync.realtime.MergeResult
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.RecordingRemoteSyncBridge
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncWriteTx
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.recording.RECORDING_MAX_OBJECT_BYTES
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.decodeRecordingSession
import com.promenar.infinity.recording.validSessionId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val RECORDING_SNAPSHOT_KEY = "snapshot"
internal const val RECORDING_PAYLOAD_SCHEMA_VERSION = 1L
private val recordingSha256Pattern = Regex("[0-9a-f]{64}")

internal data class RecordingSyncSnapshotPayload(
    val schemaVersion: Long = RECORDING_PAYLOAD_SCHEMA_VERSION,
    val transcriptJson: String,
    val envelopeJson: String?,
    val audioSha256: String?,
    val audioByteSize: Long?,
    val updatedAtMs: Long,
) {
    fun encode(): JsonObject = buildJsonObject {
        put("schemaVersion", schemaVersion)
        put("transcriptJson", transcriptJson)
        if (envelopeJson != null) put("envelopeJson", envelopeJson) else put("envelopeJson", JsonNull)
        if (audioSha256 != null) put("audioSha256", audioSha256) else put("audioSha256", JsonNull)
        if (audioByteSize != null) put("audioByteSize", audioByteSize) else put("audioByteSize", JsonNull)
        put("updatedAtMs", updatedAtMs)
    }

    fun decodeSession(): RecordingSession = decodeRecordingSession(transcriptJson)

    companion object {
        fun parse(mutation: Mutation): RecordingSyncSnapshotPayload {
            val obj = mutation.json().objectValue()
            obj.requireKeys(
                "schemaVersion",
                "transcriptJson",
                "envelopeJson",
                "audioSha256",
                "audioByteSize",
                "updatedAtMs",
            )
            val schemaVersion = obj["schemaVersion"].integerValue()
            require(schemaVersion == RECORDING_PAYLOAD_SCHEMA_VERSION) { "录音同步载荷版本不受支持" }
            val transcriptJson = obj["transcriptJson"].requiredText()
            val session = runCatching { decodeRecordingSession(transcriptJson) }
                .getOrElse { throw IllegalArgumentException("录音同步会话数据无效", it) }
            require(session.id == mutation.entityId) { "录音同步会话标识不匹配" }
            require(session.phase != RecordingPhase.Recording) { "录制中的会话不得直接同步" }
            val envelopeJson = obj["envelopeJson"].textValue()
            val audioSha256 = obj["audioSha256"].textValue()
            val audioByteSize = obj["audioByteSize"]?.takeUnless { it is JsonNull }?.integerValue()
            if (audioSha256 != null) {
                require(recordingSha256Pattern.matches(audioSha256)) { "录音音频摘要格式无效" }
                require(audioByteSize != null && audioByteSize in 1L..RECORDING_MAX_OBJECT_BYTES) {
                    "录音音频大小超出允许范围"
                }
            } else {
                require(audioByteSize == null) { "缺少音频摘要时不得携带音频大小" }
            }
            val updatedAtMs = obj["updatedAtMs"].integerValue()
            require(updatedAtMs >= 0L) { "录音同步时间戳无效" }
            return RecordingSyncSnapshotPayload(
                schemaVersion = schemaVersion,
                transcriptJson = transcriptJson,
                envelopeJson = envelopeJson,
                audioSha256 = audioSha256,
                audioByteSize = audioByteSize,
                updatedAtMs = updatedAtMs,
            )
        }
    }
}

class RecordingDomainApplier : DomainApplier {
    override val domain = SyncDomain.RECORDING

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        require(validSessionId(mutation.entityId)) { "录音会话标识须为规范 UUID" }
        require(mutation.recordKey == RECORDING_SNAPSHOT_KEY) { "录音同步记录键无效" }
        if (mutation.deletedAtMs == null) {
            RecordingSyncSnapshotPayload.parse(mutation)
        }
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        return MergeResult.MERGED
    }
}

internal class RecordingProjector(
    private val database: InfinityDatabase,
    private val preferences: KeyValueStoreFactory,
) {
    @Volatile
    internal var liveReload: RecordingRemoteSyncBridge? = null

    suspend fun projectPending() = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock { projectInScope() }
    }

    internal suspend fun projectInScope() {
        val bridge = liveReload ?: return
        if (!bridge.isProjectionEnabled()) return
        val dao = database.realtimeSyncDao()
        val domain = SyncDomain.RECORDING
        val lane = SyncLane.DATA
        val deletions = ProjectionDeletions(database, preferences)
        var changed = false
        while (true) {
            val pending = dao.pendingProjection(lane.code, domain.code)
            val tombstones = deletions.pending(lane, domain)
            if (pending.isEmpty() && tombstones.isEmpty()) break

            for (record in pending) {
                val mutation = record.mutation(domain, lane)
                RecordingDomainApplier().validate(mutation)
                val payload = RecordingSyncSnapshotPayload.parse(mutation)
                bridge.applyRemoteSnapshot(payload.decodeSession(), payload.envelopeJson)
                changed = true
            }
            for (tombstone in tombstones) {
                if (validSessionId(tombstone.entityId)) {
                    bridge.applyRemoteDeletion(tombstone.entityId)
                    changed = true
                }
            }
            database.markProjected(pending)
            for (tombstone in tombstones) deletions.mark(tombstone)
        }
        if (changed) {
            bridge.notifyProjected()
        }
    }
}

internal fun newRecordingSnapshotMutation(
    device: DeviceId,
    sessionId: String,
    payload: RecordingSyncSnapshotPayload,
): Mutation = newMutation(device, SyncDomain.RECORDING, sessionId, RECORDING_SNAPSHOT_KEY, payload.encode())
