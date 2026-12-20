package com.promenar.infinity.data.sync.realtime.store

import androidx.room.RoomDatabase
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

/**
 * 实时同步存储层所需的最小只读 SQL 行游标抽象。
 * 行读取器仅在单次 `withSyncReadSql` 回调内有效，不得跨出回调持有。
 */
interface SyncSqlReadRows {
    fun step(): Boolean
    fun isNull(index: Int): Boolean
    fun getInt(index: Int): Int
    fun getLong(index: Int): Long
    fun getNullableString(index: Int): String?
    fun getString(index: Int): String = checkNotNull(getNullableString(index)) { "数据库必填文本列为空" }
    fun getBlob(index: Int): ByteArray
}

/**
 * 轻量化局域网实时同步数据库契约。
 *
 * - Infinity Deck 侧：`InfinityDatabase` 直接实现本接口，复用现有 Room v42 表结构（零 Schema 漂移）。
 * - Infinity Voice 侧：独立精简版 `VoiceSyncDatabase` 仅需注册 `RealtimeSyncEntities.kt` 中的同步实体
 *   （9 张通用同步核心表 + `RealtimeSyncDao` 引用的 2 张零外键辅助表，共 11 个轻量实体，零 Deck 业务表）并实现本接口。
 */
interface RealtimeSyncDatabase {
    fun realtimeSyncDao(): RealtimeSyncDao

    /** 在同一数据库写事务中执行同步状态变迁；协程取消时须回滚并释放写连接。 */
    suspend fun <T> runSyncTransaction(block: suspend () -> T): T

    /** 在当前事务快照或只读连接上执行参数化查询。 */
    suspend fun <T> withSyncReadSql(
        sql: String,
        args: Array<out Any?> = emptyArray(),
        block: (SyncSqlReadRows) -> T,
    ): T

    /** 订阅 `sync_replica_state` 表变更，以在本地提交后自动唤醒在线复制会话。 */
    fun observeReplicaStateChanges(): Flow<Unit> = emptyFlow()
}

/**
 * 可插拔的同步变更规范化与历史遗留记录过滤契约。
 *
 * - 默认实现 [PassThrough] 完全直通，无任何业务域特殊分支（供 Infinity Voice 等单域宿主直接使用）。
 * - Infinity Deck 在 `:shared` 侧注入遗留会话私有根（`workspace_root_uuid`）与本机外部工作区过滤实现。
 */
interface OutboundMutationNormalizer {
    /** 校验本机新提交的变更是否允许进入操作日志。 */
    fun isValidLocalCommit(mutation: Mutation): Boolean = true

    /** 识别仅需校验格式但不再落盘合并的历史废弃字段变更。 */
    fun isIgnoredLegacyRecord(mutation: Mutation): Boolean = false

    /** 在领域合并与胜出记录落盘前剥离载荷中的历史冗余字段；返回 `null` 表示丢弃。 */
    fun normalizeAccepted(mutation: Mutation): Mutation? = mutation

    /** 在播种、增量出站与基准快照出站前过滤不可跨端移植的记录并规范化载荷；返回 `null` 表示不出站。 */
    fun normalizeOutbound(mutation: Mutation): Mutation? = mutation

    /** 生成 DATA 流基准快照时直接按 `(domain, recordKey)` 排除的静态记录键集合。 */
    val ignoredBaselineRecordKeys: Set<Pair<SyncDomain, String>>
        get() = emptySet()

    /** 生成 DATA 流基准快照（`RECORDS` / `PENDING` 分段）时需按解码后内容做预扫描过滤的领域集合。 */
    val baselineFilterDomains: Set<SyncDomain>
        get() = emptySet()

    object PassThrough : OutboundMutationNormalizer
}

/** 供任意 `RoomDatabase` 子类一键实现 [RealtimeSyncDatabase.runSyncTransaction] 的跨平台事务桥接。 */
expect suspend fun <T> RoomDatabase.runRealtimeSyncTransaction(block: suspend () -> T): T

/** 供任意 `RoomDatabase` 子类一键实现 [RealtimeSyncDatabase.withSyncReadSql] 的跨平台只读 SQL 桥接。 */
expect suspend fun <T> RoomDatabase.withRealtimeSyncReadSql(
    sql: String,
    args: Array<out Any?> = emptyArray(),
    block: (SyncSqlReadRows) -> T,
): T

/** 供任意 `RoomDatabase` 子类订阅 `sync_replica_state` 表失效通知。 */
fun RoomDatabase.observeRealtimeReplicaStateChanges(): Flow<Unit> =
    invalidationTracker.createFlow("sync_replica_state").map { }
