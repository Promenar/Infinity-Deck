package com.promenar.infinity.data.sync.realtime.store

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sync_replica_state",
)
data class SyncReplicaStateEntity(
    @PrimaryKey
    val id: Int = 1,
    @ColumnInfo(name = "replica_epoch")
    val replicaEpoch: String,
    val lamport: Long = 0,
    @ColumnInfo(name = "writer_seq")
    val writerSeq: Long = 0,
    @ColumnInfo(name = "data_seq")
    val dataSeq: Long = 0,
    @ColumnInfo(name = "secret_seq")
    val secretSeq: Long = 0,
    @ColumnInfo(name = "data_pruned_through")
    val dataPrunedThrough: Long = 0,
    @ColumnInfo(name = "secret_pruned_through")
    val secretPrunedThrough: Long = 0,
    @ColumnInfo(name = "secrets_enabled")
    val secretsEnabled: Boolean = true,
    @ColumnInfo(name = "policy_epoch")
    val policyEpoch: Long = 1,
    @ColumnInfo(name = "seed_state")
    val seedState: Int = 0,
)

@Entity(
    tableName = "sync_paired_peers",
    indices = [Index(value = ["state"])],
)
data class SyncPairedPeerEntity(
    @PrimaryKey
    @ColumnInfo(name = "device_id")
    val deviceId: String,
    @ColumnInfo(name = "spki_sha256")
    val spkiSha256: ByteArray,
    val state: Int,
    @ColumnInfo(name = "trust_generation")
    val trustGeneration: Long,
    @ColumnInfo(name = "pair_id")
    val pairId: String?,
    @ColumnInfo(name = "transcript_hash")
    val transcriptHash: ByteArray?,
    @ColumnInfo(name = "pair_expires_at_ms")
    val pairExpiresAtMs: Long?,
    @ColumnInfo(name = "display_name")
    val displayName: String?,
    val platform: String?,
    @ColumnInfo(name = "sync_secrets_enabled")
    val syncSecretsEnabled: Boolean = true,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long,
) {
    override fun equals(other: Any?): Boolean =
        other is SyncPairedPeerEntity &&
            deviceId == other.deviceId &&
            spkiSha256.contentEquals(other.spkiSha256) &&
            state == other.state &&
            trustGeneration == other.trustGeneration &&
            pairId == other.pairId &&
            transcriptHash.contentEquals(other.transcriptHash) &&
            pairExpiresAtMs == other.pairExpiresAtMs &&
            displayName == other.displayName &&
            platform == other.platform &&
            syncSecretsEnabled == other.syncSecretsEnabled &&
            updatedAtMs == other.updatedAtMs

    override fun hashCode(): Int {
        var result = deviceId.hashCode()
        result = 31 * result + spkiSha256.contentHashCode()
        result = 31 * result + state.hashCode()
        result = 31 * result + trustGeneration.hashCode()
        result = 31 * result + pairId.hashCode()
        result = 31 * result + transcriptHash.contentHashCode()
        result = 31 * result + pairExpiresAtMs.hashCode()
        result = 31 * result + displayName.hashCode()
        result = 31 * result + platform.hashCode()
        result = 31 * result + syncSecretsEnabled.hashCode()
        result = 31 * result + updatedAtMs.hashCode()
        return result
    }
}

@Entity(
    tableName = "sync_peer_cursors",
    primaryKeys = ["peer_id", "lane"],
    indices = [Index(value = ["lane", "acked_seq"])],
)
data class SyncPeerCursorEntity(
    @ColumnInfo(name = "peer_id")
    val peerId: String,
    val lane: Int,
    @ColumnInfo(name = "remote_epoch")
    val remoteEpoch: String? = null,
    @ColumnInfo(name = "applied_seq")
    val appliedSeq: Long = 0,
    @ColumnInfo(name = "local_epoch")
    val localEpoch: String,
    @ColumnInfo(name = "acked_seq")
    val ackedSeq: Long = 0,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long,
)

@Entity(
    tableName = "sync_op_log",
    primaryKeys = ["lane", "seq"],
    indices = [Index(value = ["lane", "created_at_ms", "seq"])],
)
data class SyncOpLogEntity(
    val lane: Int,
    val seq: Long,
    @ColumnInfo(name = "writer_id")
    val writerId: String,
    @ColumnInfo(name = "writer_seq")
    val writerSeq: Long,
    val lamport: Long,
    val domain: Int,
    val payload: ByteArray,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
) {
    override fun equals(other: Any?): Boolean =
        other is SyncOpLogEntity &&
            lane == other.lane &&
            seq == other.seq &&
            writerId == other.writerId &&
            writerSeq == other.writerSeq &&
            lamport == other.lamport &&
            domain == other.domain &&
            payload.contentEquals(other.payload) &&
            createdAtMs == other.createdAtMs

    override fun hashCode(): Int {
        var result = lane.hashCode()
        result = 31 * result + seq.hashCode()
        result = 31 * result + writerId.hashCode()
        result = 31 * result + writerSeq.hashCode()
        result = 31 * result + lamport.hashCode()
        result = 31 * result + domain.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + createdAtMs.hashCode()
        return result
    }
}

@Entity(
    tableName = "sync_records",
    primaryKeys = ["lane", "domain", "entity_id", "record_key"],
    indices = [Index(value = ["projection_state", "lane", "domain"])],
)
data class SyncRecordEntity(
    val lane: Int,
    val domain: Int,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "record_key")
    val recordKey: String,
    val lamport: Long,
    @ColumnInfo(name = "writer_id")
    val writerId: String,
    @ColumnInfo(name = "writer_seq")
    val writerSeq: Long,
    val payload: ByteArray,
    @ColumnInfo(name = "projection_state")
    val projectionState: Int = 0,
) {
    override fun equals(other: Any?): Boolean =
        other is SyncRecordEntity &&
            lane == other.lane &&
            domain == other.domain &&
            entityId == other.entityId &&
            recordKey == other.recordKey &&
            lamport == other.lamport &&
            writerId == other.writerId &&
            writerSeq == other.writerSeq &&
            payload.contentEquals(other.payload) &&
            projectionState == other.projectionState

    override fun hashCode(): Int {
        var result = lane.hashCode()
        result = 31 * result + domain.hashCode()
        result = 31 * result + entityId.hashCode()
        result = 31 * result + recordKey.hashCode()
        result = 31 * result + lamport.hashCode()
        result = 31 * result + writerId.hashCode()
        result = 31 * result + writerSeq.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + projectionState.hashCode()
        return result
    }
}

@Entity(
    tableName = "sync_tombstones",
    primaryKeys = ["lane", "domain", "entity_id", "record_key"],
)
data class SyncTombstoneEntity(
    val lane: Int,
    val domain: Int,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "record_key")
    val recordKey: String,
    val lamport: Long,
    @ColumnInfo(name = "writer_id")
    val writerId: String,
    @ColumnInfo(name = "writer_seq")
    val writerSeq: Long,
    @ColumnInfo(name = "deleted_at_ms")
    val deletedAtMs: Long,
)

@Entity(
    tableName = "sync_pending_mutations",
    primaryKeys = ["lane", "domain", "entity_id", "record_key", "writer_id", "writer_seq"],
    indices = [Index(value = ["dependency_key"])],
)
data class SyncPendingMutationEntity(
    val lane: Int,
    val domain: Int,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "record_key")
    val recordKey: String,
    @ColumnInfo(name = "writer_id")
    val writerId: String,
    @ColumnInfo(name = "writer_seq")
    val writerSeq: Long,
    val lamport: Long,
    @ColumnInfo(name = "dependency_key")
    val dependencyKey: String,
    val payload: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is SyncPendingMutationEntity &&
            lane == other.lane &&
            domain == other.domain &&
            entityId == other.entityId &&
            recordKey == other.recordKey &&
            writerId == other.writerId &&
            writerSeq == other.writerSeq &&
            lamport == other.lamport &&
            dependencyKey == other.dependencyKey &&
            payload.contentEquals(other.payload)

    override fun hashCode(): Int {
        var result = lane.hashCode()
        result = 31 * result + domain.hashCode()
        result = 31 * result + entityId.hashCode()
        result = 31 * result + recordKey.hashCode()
        result = 31 * result + writerId.hashCode()
        result = 31 * result + writerSeq.hashCode()
        result = 31 * result + lamport.hashCode()
        result = 31 * result + dependencyKey.hashCode()
        result = 31 * result + payload.contentHashCode()
        return result
    }
}

@Entity(
    tableName = "sync_story_commit_nodes",
    indices = [Index(value = ["room_id", "logical_turn_id"]), Index(value = ["parent_commit_id"])],
)
data class SyncStoryCommitNodeEntity(
    @PrimaryKey
    @ColumnInfo(name = "commit_id")
    val commitId: String,
    @ColumnInfo(name = "room_id")
    val roomId: String,
    @ColumnInfo(name = "logical_turn_id")
    val logicalTurnId: String,
    @ColumnInfo(name = "parent_commit_id")
    val parentCommitId: String?,
)

@Entity(
    tableName = "session_local_workspace_bindings",
)
data class SessionLocalWorkspaceBindingEntity(
    @PrimaryKey
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "workspace_id")
    val workspaceId: String?,
    @ColumnInfo(name = "local_path")
    val localPath: String,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long,
)

@Entity(
    tableName = "sync_cas_objects",
)
data class SyncCasObjectEntity(
    @PrimaryKey
    val sha256: String,
    @ColumnInfo(name = "byte_size")
    val byteSize: Long,
    val state: Int = 0,
)

@Entity(
    tableName = "sync_cas_refs",
    primaryKeys = ["domain", "owner_id", "relative_path"],
    indices = [Index(value = ["sha256"])],
)
data class SyncCasRefEntity(
    val domain: Int,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "relative_path")
    val relativePath: String,
    val sha256: String,
    @ColumnInfo(name = "byte_size")
    val byteSize: Long,
)
