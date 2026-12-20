package com.promenar.infinity.voice.sync

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import com.promenar.infinity.data.sync.realtime.store.RealtimeSyncDao
import com.promenar.infinity.data.sync.realtime.store.RealtimeSyncDatabase
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import com.promenar.infinity.data.sync.realtime.store.SyncCasObjectEntity
import com.promenar.infinity.data.sync.realtime.store.SyncCasRefEntity
import com.promenar.infinity.data.sync.realtime.store.SyncOpLogEntity
import com.promenar.infinity.data.sync.realtime.store.SyncPairedPeerEntity
import com.promenar.infinity.data.sync.realtime.store.SyncPeerCursorEntity
import com.promenar.infinity.data.sync.realtime.store.SyncPendingMutationEntity
import com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity
import com.promenar.infinity.data.sync.realtime.store.SyncReplicaStateEntity
import com.promenar.infinity.data.sync.realtime.store.SyncSqlReadRows
import com.promenar.infinity.data.sync.realtime.store.SyncStoryCommitNodeEntity
import com.promenar.infinity.data.sync.realtime.store.SyncTombstoneEntity
import com.promenar.infinity.data.sync.realtime.store.observeRealtimeReplicaStateChanges
import com.promenar.infinity.data.sync.realtime.store.runRealtimeSyncTransaction
import com.promenar.infinity.data.sync.realtime.store.withRealtimeSyncReadSql
import kotlinx.coroutines.flow.Flow

/**
 * Infinity Voice 独立单域录音同步轻量 Room 数据库（零 Deck 业务表）。
 *
 * `RealtimeSyncDao` 包含 9 张通用同步核心表与 2 张零外键标量辅助表的静态 SQL，
 * Room KSP 编译期校验统一挂载这 11 个轻量实体；业务层仅放行 `SyncDomain.RECORDING`
 * 与 `recording:<uuid>/audio.m4a` 的 `SyncDomain.CAS_MANIFEST`。
 */
@Database(
    entities = [
        SyncReplicaStateEntity::class,
        SyncPairedPeerEntity::class,
        SyncPeerCursorEntity::class,
        SyncOpLogEntity::class,
        SyncRecordEntity::class,
        SyncTombstoneEntity::class,
        SyncPendingMutationEntity::class,
        SyncStoryCommitNodeEntity::class,
        SessionLocalWorkspaceBindingEntity::class,
        SyncCasObjectEntity::class,
        SyncCasRefEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(VoiceSyncDatabaseConstructor::class)
public abstract class VoiceSyncDatabase : RoomDatabase(), RealtimeSyncDatabase {
    public abstract override fun realtimeSyncDao(): RealtimeSyncDao

    override suspend fun <T> runSyncTransaction(block: suspend () -> T): T =
        runRealtimeSyncTransaction(block)

    override suspend fun <T> withSyncReadSql(
        sql: String,
        args: Array<out Any?>,
        block: (SyncSqlReadRows) -> T,
    ): T = withRealtimeSyncReadSql(sql, args, block)

    override fun observeReplicaStateChanges(): Flow<Unit> =
        observeRealtimeReplicaStateChanges()
}

@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
public expect object VoiceSyncDatabaseConstructor : RoomDatabaseConstructor<VoiceSyncDatabase> {
    override fun initialize(): VoiceSyncDatabase
}
