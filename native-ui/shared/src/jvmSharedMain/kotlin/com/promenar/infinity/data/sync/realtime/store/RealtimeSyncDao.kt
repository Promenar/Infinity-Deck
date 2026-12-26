package com.promenar.infinity.data.sync.realtime.store

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** 聚合每台已同步对端在全部同步通道上的最近落盘游标更新时间（只读投影，零表结构变更）。 */
data class SyncPeerLastSyncedRow(
    @ColumnInfo(name = "peer_id") val peerId: String,
    @ColumnInfo(name = "last_synced_at_ms") val lastSyncedAtMs: Long,
)

@Dao
abstract class RealtimeSyncDao {
    @Query("SELECT * FROM sync_replica_state WHERE id = 1")
    abstract suspend fun replicaState(): SyncReplicaStateEntity?

    @Upsert
    abstract suspend fun putReplicaState(state: SyncReplicaStateEntity)

    @Query("SELECT * FROM sync_paired_peers ORDER BY device_id")
    abstract fun observePairedPeers(): Flow<List<SyncPairedPeerEntity>>

    @Query("SELECT * FROM sync_paired_peers WHERE device_id = :deviceId")
    abstract suspend fun pairedPeer(deviceId: String): SyncPairedPeerEntity?

    @Upsert
    abstract suspend fun putPairedPeer(peer: SyncPairedPeerEntity)

    @Query("SELECT * FROM sync_peer_cursors WHERE peer_id = :peerId AND lane = :lane")
    abstract suspend fun cursor(peerId: String, lane: Int): SyncPeerCursorEntity?

    @Upsert
    abstract suspend fun putCursor(cursor: SyncPeerCursorEntity)

    @Query("DELETE FROM sync_peer_cursors WHERE peer_id = :peerId")
    abstract suspend fun deleteCursors(peerId: String)

    @Query("DELETE FROM sync_peer_cursors")
    abstract suspend fun clearCursors()

    @Query(
        """SELECT peer_id, MAX(updated_at_ms) AS last_synced_at_ms
            FROM sync_peer_cursors
            WHERE (applied_seq > 0 OR acked_seq > 0) AND updated_at_ms > 0
            GROUP BY peer_id""",
    )
    abstract suspend fun lastSyncedAtByPeer(): List<SyncPeerLastSyncedRow>

    @Query(
        """SELECT MIN(COALESCE(c.acked_seq, 0)) FROM sync_paired_peers p
            LEFT JOIN sync_peer_cursors c ON c.peer_id = p.device_id AND c.lane = :lane AND c.local_epoch = :epoch
            WHERE p.state = :activeState AND (:secretLane = 0 OR p.sync_secrets_enabled = 1)""",
    )
    abstract suspend fun minimumActiveAck(lane: Int, epoch: String, activeState: Int, secretLane: Boolean): Long?

    @Insert
    abstract suspend fun appendLog(entry: SyncOpLogEntity)

    @Query("DELETE FROM sync_op_log WHERE lane = :lane AND seq <= :through")
    abstract suspend fun pruneLog(lane: Int, through: Long)

    @Query("DELETE FROM sync_op_log")
    abstract suspend fun clearLog()

    @Upsert
    abstract suspend fun putRecord(record: SyncRecordEntity)

    @Query("DELETE FROM sync_records WHERE lane = :lane AND domain = :domain AND entity_id = :entity AND record_key = :record")
    abstract suspend fun deleteRecord(lane: Int, domain: Int, entity: String, record: String)

    @Query("DELETE FROM sync_records")
    abstract suspend fun clearRecords()

    @Query(
        """UPDATE sync_records SET projection_state = 0 WHERE lane = :lane AND domain = :domain
            AND entity_id = :entity AND record_key = :record AND lamport = :lamport
            AND writer_id = :writerId AND writer_seq = :writerSeq AND projection_state = 1""",
    )
    abstract suspend fun markProjected(
        lane: Int, domain: Int, entity: String, record: String, lamport: Long, writerId: String, writerSeq: Long,
    ): Int

    @Upsert
    abstract suspend fun putTombstone(tombstone: SyncTombstoneEntity)

    @Query("DELETE FROM sync_tombstones WHERE lane = :lane AND domain = :domain AND entity_id = :entity AND record_key = :record")
    abstract suspend fun deleteTombstone(lane: Int, domain: Int, entity: String, record: String)

    @Query(
        """SELECT EXISTS(SELECT 1 FROM sync_tombstones WHERE lane = :lane AND domain = :domain
            AND entity_id = :ownerId AND record_key = :relativePath)""",
    )
    abstract suspend fun hasCasTombstone(lane: Int, domain: Int, ownerId: String, relativePath: String): Boolean

    @Query("DELETE FROM sync_tombstones")
    abstract suspend fun clearTombstones()

    @Upsert
    abstract suspend fun putPending(mutation: SyncPendingMutationEntity)

    @Query(
        """SELECT rowid FROM sync_pending_mutations WHERE dependency_key = :key AND rowid > :afterRowId
            AND (:allowSecret = 1 OR lane = :dataLane) ORDER BY rowid LIMIT 64""",
    )
    abstract suspend fun pendingIds(key: String, afterRowId: Long, allowSecret: Boolean, dataLane: Int): List<Long>

    @Query("DELETE FROM sync_pending_mutations WHERE rowid = :rowId")
    abstract suspend fun deletePending(rowId: Long)

    @Query(
        """DELETE FROM sync_pending_mutations WHERE lane = :lane AND domain = :domain AND entity_id = :entity
            AND record_key = :record AND (lamport < :lamport OR (lamport = :lamport
            AND (writer_id < :writerId OR (writer_id = :writerId AND writer_seq <= :writerSeq))))""",
    )
    abstract suspend fun deleteSupersededPending(
        lane: Int, domain: Int, entity: String, record: String, lamport: Long, writerId: String, writerSeq: Long,
    )

    @Query("DELETE FROM sync_pending_mutations")
    abstract suspend fun clearPending()

    @Query("SELECT * FROM sync_story_commit_nodes WHERE commit_id = :commitId")
    abstract suspend fun storyCommit(commitId: String): SyncStoryCommitNodeEntity?

    @Query("SELECT * FROM sync_story_commit_nodes WHERE room_id = :roomId AND logical_turn_id = :logicalTurnId ORDER BY commit_id")
    abstract suspend fun storyCommits(roomId: String, logicalTurnId: String): List<SyncStoryCommitNodeEntity>

    @Query("SELECT * FROM sync_story_commit_nodes WHERE parent_commit_id = :parentCommitId ORDER BY commit_id")
    abstract suspend fun storyChildren(parentCommitId: String): List<SyncStoryCommitNodeEntity>

    @Upsert
    abstract suspend fun putStoryCommit(node: SyncStoryCommitNodeEntity)

    @Query("DELETE FROM sync_story_commit_nodes")
    abstract suspend fun clearStoryCommits()

    @Query("SELECT * FROM session_local_workspace_bindings WHERE session_id = :sessionId")
    abstract suspend fun workspaceBinding(sessionId: String): SessionLocalWorkspaceBindingEntity?

    @Upsert
    abstract suspend fun putWorkspaceBinding(binding: SessionLocalWorkspaceBindingEntity)

    @Query("DELETE FROM session_local_workspace_bindings WHERE session_id = :sessionId")
    abstract suspend fun deleteWorkspaceBinding(sessionId: String)

    @Query("DELETE FROM session_local_workspace_bindings")
    abstract suspend fun clearWorkspaceBindings()

    @Query("SELECT * FROM sync_cas_objects WHERE sha256 = :sha256")
    abstract suspend fun casObject(sha256: String): SyncCasObjectEntity?

    @Upsert
    abstract suspend fun putCasObject(value: SyncCasObjectEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertCasObjectIfAbsent(value: SyncCasObjectEntity): Long

    @Query("SELECT * FROM sync_cas_refs WHERE domain = :domain AND owner_id = :ownerId ORDER BY relative_path")
    abstract suspend fun casRefs(domain: Int, ownerId: String): List<SyncCasRefEntity>

    @Query("SELECT * FROM sync_cas_refs WHERE sha256 = :sha256 ORDER BY domain, owner_id, relative_path")
    abstract suspend fun casRefsForObject(sha256: String): List<SyncCasRefEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertCasRefIfAbsent(ref: SyncCasRefEntity): Long

    @Upsert
    abstract suspend fun putCasRef(ref: SyncCasRefEntity)

    @Query("DELETE FROM sync_cas_refs WHERE domain = :domain AND owner_id = :ownerId AND relative_path = :relativePath")
    abstract suspend fun deleteCasRef(domain: Int, ownerId: String, relativePath: String)

    @Query("DELETE FROM sync_cas_refs")
    abstract suspend fun clearCasRefs()

    @Transaction
    open suspend fun clearReplicationHistory() {
        clearLog()
        clearCursors()
    }

    @Query("SELECT * FROM sync_records WHERE lane = :lane AND domain = :domain AND entity_id = :entity AND record_key = :key")
    abstract suspend fun record(lane: Int, domain: Int, entity: String, key: String): SyncRecordEntity?

    @Query("SELECT * FROM sync_records WHERE lane = :lane AND domain = :domain AND projection_state = 1 ORDER BY entity_id, record_key")
    abstract suspend fun pendingProjection(lane: Int, domain: Int): List<SyncRecordEntity>

    @Query("""SELECT t.* FROM sync_tombstones t WHERE t.lane = :lane AND t.domain = :domain
        AND NOT EXISTS (SELECT 1 FROM sync_records r WHERE r.lane = t.lane AND r.domain = t.domain
            AND r.entity_id = t.entity_id AND r.record_key = t.record_key) ORDER BY t.entity_id, t.record_key""")
    abstract suspend fun unshadowedTombstones(lane: Int, domain: Int): List<SyncTombstoneEntity>

    @Query("SELECT * FROM sync_cas_objects WHERE state IN (0, 1) ORDER BY sha256")
    abstract suspend fun missingCasObjects(): List<SyncCasObjectEntity>
}
