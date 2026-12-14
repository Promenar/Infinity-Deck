package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.backup.BackupPreferencePolicy
import com.promenar.infinity.data.backup.PreferenceValueType
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.store.RealtimeSyncDao
import com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity
import com.promenar.infinity.data.sync.realtime.store.SyncTombstoneEntity
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStoreFactory
import java.util.Base64
import java.util.WeakHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

internal val preferenceStores = mapOf(
    "provider" to "infinity_provider",
    "settings" to "infinity_settings",
    "rag" to "rag_settings",
    "search" to "infinity_search",
    "ui" to "infinity_prefs",
    "backup" to "infinity_backup_settings",
    "recording_hotwords" to "recording_hotwords",
    "recording_voiceprints" to "recording_voiceprints",
)

internal fun allowedPreference(namespace: String, key: String) =
    namespace in preferenceStores && namespace == BackupPreferencePolicy.normalizeNamespace(namespace) &&
        BackupPreferencePolicy.isAllowed(namespace, key) && !BackupPreferencePolicy.isRetired(namespace, key) &&
        !BackupPreferencePolicy.isKnownDeniedNormalized(namespace, BackupPreferencePolicy.normalize(key))

internal fun preferencePayload(value: Any?): ByteArray? {
    val (type, encoded) = when (value) {
        is String -> PreferenceValueType.STRING to JsonPrimitive(value)
        is Int -> PreferenceValueType.INT to JsonPrimitive(value)
        is Long -> PreferenceValueType.LONG to JsonPrimitive(value)
        is Float -> if (value.isFinite()) PreferenceValueType.FLOAT to JsonPrimitive(value) else return null
        is Boolean -> PreferenceValueType.BOOLEAN to JsonPrimitive(value)
        is Set<*> -> PreferenceValueType.STRING_SET to JsonArray(value.map { it as? String ?: return null }.sorted().map(::JsonPrimitive))
        else -> return null
    }
    return JsonObject(mapOf("type" to JsonPrimitive(type.name), "value" to encoded)).encodePayload()
}

private data class PreferenceValue(val type: PreferenceValueType, val value: Any) {
    fun put(editor: KeyValueEditor, key: String) {
        when (type) {
            PreferenceValueType.STRING -> editor.putString(key, value as String)
            PreferenceValueType.INT -> editor.putInt(key, value as Int)
            PreferenceValueType.LONG -> editor.putLong(key, value as Long)
            PreferenceValueType.FLOAT -> editor.putFloat(key, value as Float)
            PreferenceValueType.BOOLEAN -> editor.putBoolean(key, value as Boolean)
            PreferenceValueType.STRING_SET -> {
                @Suppress("UNCHECKED_CAST")
                editor.putStringSet(key, value as Set<String>)
            }
        }
    }
}

private fun Mutation.preference(): PreferenceValue {
    val obj = json().objectValue()
    obj.requireKeys("type", "value")
    val type = PreferenceValueType.entries.firstOrNull { it.name == obj["type"].textValue() }
        ?: throw IllegalArgumentException("未知的同步偏好类型")
    val value = obj.getValue("value")
    val primitive = (value as? JsonPrimitive)?.takeUnless { it.isString }
    val decoded = when (type) {
        PreferenceValueType.STRING -> value.textValue()
        PreferenceValueType.INT -> primitive?.intOrNull
        PreferenceValueType.LONG -> primitive?.longOrNull
        PreferenceValueType.FLOAT -> primitive?.floatOrNull?.takeIf { it.isFinite() }
        PreferenceValueType.BOOLEAN -> primitive?.booleanOrNull
        PreferenceValueType.STRING_SET -> (value as? JsonArray)?.map { it.requiredText() }?.toSet()
    }
    require(decoded != null) { "同步偏好的值与类型不匹配" }
    val expected = BackupPreferencePolicy.sessionHeaderType(entityId, recordKey)
    require(expected == null || expected == type) { "会话标题偏好类型不符" }
    return PreferenceValue(type, decoded)
}

internal fun canonicalPreferencePayload(mutation: Mutation): ByteArray? = preferencePayload(mutation.preference().value)

class SettingsDomainApplier : DomainApplier {
    override val domain = SyncDomain.SETTINGS

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        require(allowedPreference(mutation.entityId, mutation.recordKey)) { "偏好键不允许同步" }
        if (mutation.deletedAtMs == null) mutation.preference()
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        return MergeResult.MERGED
    }
}

/** 同一数据库的回放与本机扫描共享投影锁。 */
internal class ProjectionScope {
    val mutex = Mutex()
    val deletions = mutableMapOf<String, String>()
}

private val projectionScopes = WeakHashMap<InfinityDatabase, ProjectionScope>()

internal fun InfinityDatabase.projectionScope(): ProjectionScope =
    synchronized(projectionScopes) { projectionScopes.getOrPut(this) { ProjectionScope() } }

internal suspend fun RealtimeSyncDao.isCurrent(record: SyncRecordEntity): Boolean =
    this.record(record.lane, record.domain, record.entityId, record.recordKey) == record

internal suspend fun InfinityDatabase.markProjected(record: SyncRecordEntity): Int = runInDatabaseTransaction {
    realtimeSyncDao().markProjected(
        record.lane, record.domain, record.entityId, record.recordKey, record.lamport, record.writerId, record.writerSeq,
    )
}

internal class ProjectionDeletions(
    private val database: InfinityDatabase,
    private val preferences: KeyValueStoreFactory?,
) {
    private fun key(lane: Int, domain: Int, entity: String, record: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString("$lane:$domain:${entity.length}:$entity$record".encodeToByteArray())

    suspend fun mark(tombstone: SyncTombstoneEntity) {
        val epoch = database.realtimeSyncDao().replicaState()?.replicaEpoch.orEmpty()
        val key = key(tombstone.lane, tombstone.domain, tombstone.entityId, tombstone.recordKey)
        val stamp = "$epoch:${tombstone.lamport}:${tombstone.writerId}:${tombstone.writerSeq}"
        if (database.projectionScope().deletions[key] == stamp) return
        preferences?.open("realtime_sync_projection")?.edit(commit = true) { putString(key, stamp) }
        database.projectionScope().deletions[key] = stamp
    }

    suspend fun apply(lane: SyncLane, domain: SyncDomain, remove: (SyncTombstoneEntity) -> Unit) {
        val dao = database.realtimeSyncDao()
        val epoch = dao.replicaState()?.replicaEpoch.orEmpty()
        val store = preferences?.open("realtime_sync_projection")
        for (tombstone in dao.unshadowedTombstones(lane.code, domain.code)) {
            val key = key(tombstone.lane, tombstone.domain, tombstone.entityId, tombstone.recordKey)
            val stamp = "$epoch:${tombstone.lamport}:${tombstone.writerId}:${tombstone.writerSeq}"
            if (database.projectionScope().deletions[key] == stamp || store?.getString(key) == stamp) continue
            if (dao.record(tombstone.lane, tombstone.domain, tombstone.entityId, tombstone.recordKey) != null) continue
            remove(tombstone)
            mark(tombstone)
        }
    }
}

class SettingsProjector(
    private val database: InfinityDatabase,
    private val preferences: KeyValueStoreFactory,
    private val onBeforeMarkProjected: (Mutation) -> Unit = {},
) {
    suspend fun projectPending() = withContext(Dispatchers.IO) {
        database.projectionScope().mutex.withLock { projectInScope() }
    }

    internal suspend fun projectInScope() {
        val dao = database.realtimeSyncDao()
        val domain = SyncDomain.SETTINGS
        val lane = SyncLane.DATA
        while (true) {
            val pending = dao.pendingProjection(lane.code, domain.code)
            if (pending.isEmpty()) break
            for (record in pending) {
                if (!dao.isCurrent(record)) continue
                val mutation = record.mutation(domain, lane)
                SettingsDomainApplier().validate(mutation)
                val store = preferences.open(preferenceStores.getValue(record.entityId))
                val value = mutation.preference()
                store.edit(commit = true) { value.put(this, record.recordKey) }
                onBeforeMarkProjected(mutation)
                database.markProjected(record)
            }
        }
        ProjectionDeletions(database, preferences).apply(lane, domain) { row ->
            if (allowedPreference(row.entityId, row.recordKey)) {
                val store = preferences.open(preferenceStores.getValue(row.entityId))
                if (store.contains(row.recordKey)) store.edit(commit = true) { remove(row.recordKey) }
            }
        }
    }
}
