package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.backup.BackupSqlType
import com.promenar.infinity.data.local.db.DatabaseReadRows
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.MergeResult
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.SyncWriteTx
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.RoomSyncWriteTx
import com.promenar.infinity.data.sync.realtime.store.SyncPendingMutationEntity
import com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity
import com.promenar.infinity.data.sync.realtime.store.readMutationBody
import com.promenar.infinity.data.sync.realtime.store.writeMutationBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlinx.serialization.json.*

internal const val ENTITY_DELETE = "__entity__"
internal const val ENTITY_META = "__meta__"
internal const val PAGE_SIZE = 128
internal const val LARGE_PAYLOAD_PAGE_SIZE = 16
internal val syncJson = Json { encodeDefaults = true }

internal val SyncWriteTx.database: InfinityDatabase get() = (this as RoomSyncWriteTx).database as InfinityDatabase

internal fun Mutation.requireDomain(domain: SyncDomain, lane: SyncLane = SyncLane.DATA) {
    require(this.domain == domain && this.lane == lane && entityId.isNotBlank() && recordKey.isNotBlank() &&
        (deletedAtMs == null) == (payload != null)) { "同步领域、记录键或载荷无效" }
}

internal fun Mutation.json(): JsonElement = parseSyncJson(checkNotNull(payload) { "缺少同步记录载荷" })
internal fun parseSyncJson(payload: ByteArray): JsonElement =
    runCatching { syncJson.parseToJsonElement(payload.decodeToString(throwOnInvalidSequence = true)) }
        .getOrElse { throw IllegalArgumentException("同步载荷不是有效的 JSON") }

internal fun JsonElement.objectValue(): JsonObject =
    this as? JsonObject ?: throw IllegalArgumentException("同步载荷须为 JSON 对象")

internal fun JsonElement?.textValue(): String? = if (this == null || this == JsonNull) null else
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: throw IllegalArgumentException("同步字段须为文本")

internal fun JsonElement?.requiredText(): String =
    requireNotNull(textValue()) { "缺少同步文本字段" }

internal fun JsonElement?.integerValue(): Long =
    (this as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
        ?: throw IllegalArgumentException("同步字段须为整数")

internal fun JsonObject.requireKeys(vararg fields: String) {
    require(keys == fields.toSet()) { "同步对象字段不符合约定" }
}

internal fun JsonElement.encodePayload(): ByteArray = toString().encodeToByteArray()

internal fun portablePath(path: String): Boolean =
    path.length in 1..1024 && path.none { it == '\\' || it == ':' || it == '\u0000' } &&
        path.split('/').none { it.isEmpty() || it == "." || it == ".." }

internal fun requirePortablePath(path: String?) {
    require(path.isNullOrEmpty() || portablePath(path)) { "同步路径须为可移植相对路径" }
}

internal fun safeWorkspaceId(id: String): Boolean =
    id.length in 1..128 && id.all { it.isLetterOrDigit() || it in "_-." } && ".." !in id && id != "."

internal fun recordDependency(domain: SyncDomain, id: String, key: String) =
    RoomSyncOpLogStore.dependencyKey(domain, id, key)

internal fun SyncRecordEntity.mutation(domain: SyncDomain, lane: SyncLane) =
    Mutation(lane, domain, entityId, recordKey, LamportVersion(lamport, DeviceId(writerId), writerSeq), payload)

internal fun newMutation(
    device: DeviceId, domain: SyncDomain, entity: String, key: String,
    payload: JsonElement, dependency: String? = null,
) = Mutation(SyncLane.DATA, domain, entity, key, LamportVersion(0, device, 0), payload.encodePayload(), dependencyKey = dependency)

internal suspend fun InfinityDatabase.exists(sql: String, vararg args: Any?) =
    withReadSql(sql, args) { it.step() }

internal suspend fun InfinityDatabase.blockedByEntityDeletion(mutation: Mutation): Boolean =
    hasSyncTombstone(mutation.domain, mutation.entityId, ENTITY_DELETE)

internal suspend fun InfinityDatabase.hasSyncTombstone(domain: SyncDomain, entity: String, key: String): Boolean =
    exists("SELECT 1 FROM sync_tombstones WHERE lane = ? AND domain = ? AND entity_id = ? AND record_key = ?",
        SyncLane.DATA.code, domain.code, entity, key)

internal suspend fun InfinityDatabase.dropEntityFields(mutation: Mutation) {
    // 业务实体删除封存其稳定标识，同名新实体由业务生成新标识。
    discardSyncProjection(mutation.domain, mutation.entityId)
}

internal suspend fun InfinityDatabase.discardSyncProjection(domain: SyncDomain, entity: String, key: String? = null) {
    val where = if (key == null) "" else " AND record_key = ?"
    val identity = arrayOf<Any?>(SyncLane.DATA.code, domain.code, entity)
    val args = if (key == null) identity else identity + key
    executeBoundSql(
        "DELETE FROM sync_records WHERE lane = ? AND domain = ? AND entity_id = ?$where", args,
    )
    executeBoundSql("DELETE FROM sync_pending_mutations WHERE lane = ? AND domain = ? AND entity_id = ?$where", args)
}

internal suspend fun InfinityDatabase.discardLedgerProjections(session: String, assistant: String? = null) {
    val keys = withReadSql(
        """SELECT assistant_message_id, tool_call_id FROM tool_execution_ledger
           WHERE session_id = ? AND (? IS NULL OR assistant_message_id = ?)""", arrayOf(session, assistant, assistant),
    ) { rows -> buildList { while (rows.step()) add(ToolLedgerKey.encode(session, rows.getString(0), rows.getString(1))) } }
    for (key in keys) discardSyncProjection(SyncDomain.TOOL_LEDGER, key)
}

/** 基准记录没有依赖键，多父节点也可能乱序到达。重新登记当前缺失的父节点。 */
internal suspend fun InfinityDatabase.awaitDependency(mutation: Mutation, dependency: String): MergeResult {
    if (mutation.dependencyKey == dependency) return MergeResult.DEFERRED_PENDING_DEPENDENCY
    check(mutation.lane == SyncLane.DATA) { "仅普通记录可以重新登记依赖" }
    val bytes = ByteArrayOutputStream().also { buffer ->
        DataOutputStream(buffer).use { it.writeMutationBody(mutation.copy(dependencyKey = dependency)) }
    }.toByteArray()
    val v = mutation.version
    val key = arrayOf(mutation.lane.code, mutation.domain.code, mutation.entityId, mutation.recordKey, v.writerId.value, v.writerSeq)
    val where = "lane = ? AND domain = ? AND entity_id = ? AND record_key = ? AND writer_id = ? AND writer_seq = ?"
    if (exists("SELECT 1 FROM sync_pending_mutations WHERE $where", *key)) {
        // 复制器会清理旧的唤醒行号，新行号保留改挂后的同一版本。
        executeBoundSql(
            """UPDATE sync_pending_mutations SET rowid = (SELECT MAX(rowid) + 1 FROM sync_pending_mutations),
               dependency_key = ?, payload = ? WHERE $where""",
            arrayOf<Any?>(dependency, bytes, *key),
        )
    } else {
        realtimeSyncDao().putPending(SyncPendingMutationEntity(
            mutation.lane.code, mutation.domain.code, mutation.entityId, mutation.recordKey,
            v.writerId.value, v.writerSeq, v.lamport, dependency, bytes,
        ))
    }
    return MergeResult.IDEMPOTENT_NOOP
}

/** 同一条剧场消息可以从普通消息帧或回合包到达。把等待另一入口的记录移到当前入口。 */
internal suspend fun InfinityDatabase.retargetDependencies(old: String, current: String) {
    val dao = realtimeSyncDao()
    var after = 0L
    while (true) {
        val ids = dao.pendingIds(old, after, false, SyncLane.DATA.code)
        if (ids.isEmpty()) return
        for (id in ids) {
            after = id
            val encoded = withReadSql("SELECT payload FROM sync_pending_mutations WHERE rowid = ?", arrayOf(id)) {
                if (it.step()) it.getBlob(0) else null
            } ?: continue
            val header = Mutation(SyncLane.DATA, SyncDomain.MESSAGE, "", "", LamportVersion(0, DeviceId("0".repeat(64)), 0), null)
            val mutation = DataInputStream(ByteArrayInputStream(encoded)).use { it.readMutationBody(header) }
            val replacement = ByteArrayOutputStream().also { buffer ->
                DataOutputStream(buffer).use { it.writeMutationBody(mutation.copy(dependencyKey = current)) }
            }.toByteArray()
            executeBoundSql(
                "UPDATE sync_pending_mutations SET dependency_key = ?, payload = ? WHERE rowid = ?",
                arrayOf(current, replacement, id),
            )
        }
    }
}

internal fun DatabaseReadRows.jsonCell(index: Int): JsonElement = when (columnType(index)) {
    BackupSqlType.NULL -> JsonNull
    BackupSqlType.INTEGER -> JsonPrimitive(getLong(index))
    BackupSqlType.FLOAT -> JsonPrimitive(getDouble(index))
    BackupSqlType.STRING -> JsonPrimitive(getString(index))
    BackupSqlType.BLOB -> error("普通同步记录不支持二进制列")
}

internal enum class FieldType { TEXT, INTEGER, REAL, BOOLEAN }

/** 列名来自固定的业务白名单。载荷使用属性名，字段记录使用实际列名。 */
internal data class SyncField(
    val column: String,
    val type: FieldType,
    val nullable: Boolean = false,
    val name: String = column.split('_').let { parts ->
        parts.first() + parts.drop(1).joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }
    },
) {
    fun bind(value: JsonElement): Any? {
        if (value == JsonNull) {
            require(nullable) { "同步必填字段为空" }
            return null
        }
        return when (type) {
            FieldType.TEXT -> value.requiredText()
            FieldType.INTEGER -> value.integerValue()
            FieldType.REAL -> (value as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
                ?.takeIf { it.isFinite() } ?: throw IllegalArgumentException("同步字段须为有限数值")
            FieldType.BOOLEAN -> (value as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
                ?.let { if (it) 1 else 0 } ?: throw IllegalArgumentException("同步字段须为布尔值")
        }
    }

    fun read(row: DatabaseReadRows, index: Int): JsonElement =
        if (type == FieldType.BOOLEAN && !row.isNull(index)) JsonPrimitive(row.getInt(index) != 0)
        else row.jsonCell(index)
}

internal fun fields(spec: String): List<SyncField> = spec.trim().split(Regex("\\s+")).map { token ->
    val (column, kind) = token.split(':')
    val type = when (kind.first()) {
        's' -> FieldType.TEXT
        'i' -> FieldType.INTEGER
        'r' -> FieldType.REAL
        'b' -> FieldType.BOOLEAN
        else -> error("未知的同步列类型")
    }
    SyncField(column, type, kind.endsWith('?'))
}

internal class SyncTable(val name: String, val keys: List<String>, val fields: List<SyncField>) {
    private val byName = fields.associateBy { it.name }
    private val select = fields.joinToString(",") { it.column }
    private val where = keys.joinToString(" AND ") { "$it = ?" }

    fun validate(values: JsonObject, complete: Boolean = true) {
        require(values.keys.all(byName::containsKey) && (!complete || values.keys == byName.keys)) {
            "同步列不符合业务表白名单"
        }
        values.forEach { (name, value) -> byName.getValue(name).bind(value) }
    }

    suspend fun read(database: InfinityDatabase, vararg ids: String): JsonObject? =
        database.withReadSql("SELECT $select FROM $name WHERE $where", ids) { row ->
            if (row.step()) readRow(row) else null
        }

    suspend fun page(database: InfinityDatabase, after: Long, limit: Int = PAGE_SIZE): List<Pair<Long, JsonObject>> =
        database.withReadSql("SELECT rowid, $select FROM $name WHERE rowid > ? ORDER BY rowid LIMIT ?", arrayOf(after, limit)) { row ->
            buildList { while (row.step()) add(row.getLong(0) to readRow(row, 1)) }
        }

    suspend fun related(database: InfinityDatabase, column: String, id: String): List<JsonObject> {
        check(fields.any { it.column == column }) { "关联查询列不在白名单中" }
        return database.withReadSql("SELECT $select FROM $name WHERE $column = ? ORDER BY ${keys.joinToString(",")}", arrayOf(id)) { row ->
            buildList { while (row.step()) add(readRow(row)) }
        }
    }

    private fun readRow(row: DatabaseReadRows, offset: Int = 0) = JsonObject(
        fields.mapIndexed { index, field -> field.name to field.read(row, index + offset) }.toMap(),
    )

    suspend fun upsert(database: InfinityDatabase, values: JsonObject, immutable: Boolean = false) {
        validate(values, complete = false)
        require(keys.all { key -> fields.any { it.column == key && it.name in values } }) { "同步记录缺少主键" }
        val entries = fields.filter { it.name in values }
        val columns = entries.joinToString(",") { it.column }
        val arguments = entries.map { it.bind(values.getValue(it.name)) }.toTypedArray()
        val updates = entries.filterNot { it.column in keys }.joinToString(",") { "${it.column} = excluded.${it.column}" }
        val conflict = if (immutable) "ON CONFLICT DO NOTHING"
            else "ON CONFLICT (${keys.joinToString(",")}) DO " + if (updates.isEmpty()) "NOTHING" else "UPDATE SET $updates"
        database.executeBoundSql(
            "INSERT INTO $name ($columns) VALUES (${entries.joinToString(",") { "?" }}) $conflict",
            arguments,
        )
    }

    suspend fun delete(database: InfinityDatabase, vararg ids: String) =
        database.executeBoundSql("DELETE FROM $name WHERE $where", ids)
}

internal fun JsonObject.withValue(name: String, value: JsonElement): JsonObject = JsonObject(this + (name to value))
internal fun JsonObject.without(vararg names: String): JsonObject = JsonObject(this - names.toSet())
