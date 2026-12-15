package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.backup.BackupPreferencePolicy
import com.promenar.infinity.data.backup.PreferenceValueType
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.sync.realtime.*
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
        if (mutation.deletedAtMs == null) {
            val value = mutation.preference()
            when (mutation.entityId) {
                "recording_hotwords" -> com.promenar.infinity.recording.RecordingHotwordPolicy.decode(
                    value.value as? String ?: throw IllegalArgumentException("录音热词配置类型不符"),
                )
                "recording_voiceprints" -> com.promenar.infinity.recording.RecordingVoiceStore.decode(
                    value.value as? String ?: throw IllegalArgumentException("录音声纹配置类型不符"),
                )
            }
        }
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

internal suspend fun InfinityDatabase.markProjected(records: List<SyncRecordEntity>) {
    if (records.isEmpty()) return
    runInDatabaseTransaction {
        val dao = realtimeSyncDao()
        for (record in records) {
            dao.markProjected(
                record.lane, record.domain, record.entityId, record.recordKey, record.lamport, record.writerId, record.writerSeq,
            )
        }
    }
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

    suspend fun pending(lane: SyncLane, domain: SyncDomain): List<SyncTombstoneEntity> {
        val dao = database.realtimeSyncDao()
        val epoch = dao.replicaState()?.replicaEpoch.orEmpty()
        val store = preferences?.open("realtime_sync_projection")
        return dao.unshadowedTombstones(lane.code, domain.code).filter { tombstone ->
            val key = key(tombstone.lane, tombstone.domain, tombstone.entityId, tombstone.recordKey)
            val stamp = "$epoch:${tombstone.lamport}:${tombstone.writerId}:${tombstone.writerSeq}"
            database.projectionScope().deletions[key] != stamp && store?.getString(key) != stamp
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

    internal var liveReload: SettingsRemoteSyncBridge? = null

    internal suspend fun projectInScope() {
        val dao = database.realtimeSyncDao()
        val domain = SyncDomain.SETTINGS
        val lane = SyncLane.DATA
        val deletions = ProjectionDeletions(database, preferences)
        while (true) {
            val pending = dao.pendingProjection(lane.code, domain.code)
            val tombstones = deletions.pending(lane, domain)
            if (pending.isEmpty() && tombstones.isEmpty()) return

            val values = pending.groupBy { it.entityId }.mapValues { (_, records) ->
                records.associate { record ->
                    val mutation = record.mutation(domain, lane)
                    SettingsDomainApplier().validate(mutation)
                    record.recordKey to mutation.preference()
                }
            }
            val removals = tombstones.filter { allowedPreference(it.entityId, it.recordKey) }.groupBy { it.entityId }
            val namespaces = values.keys + removals.keys
            val write = {
                for (namespace in namespaces) {
                    val store = preferences.open(preferenceStores.getValue(namespace))
                    val editor = store.edit()
                    values[namespace].orEmpty().forEach { (key, value) -> value.put(editor, key) }
                    removals[namespace].orEmpty().forEach { editor.remove(it.recordKey) }
                    check(editor.commit()) { "同步偏好保存失败" }
                }
            }
            val bridge = liveReload
            if (bridge == null) write() else bridge.applySettings(
                namespaces.associateWith { namespace ->
                    values[namespace].orEmpty().keys + removals[namespace].orEmpty().map { it.recordKey }
                },
                write,
            ) { namespace -> preferences.open(preferenceStores.getValue(namespace)).getString("library") }

            // JVM 写入锁已释放。Room 按版本确认，交错到达的更新由下一轮重放。
            for (record in pending) {
                onBeforeMarkProjected(record.mutation(domain, lane))
            }
            database.markProjected(pending)
            for (tombstone in tombstones) deletions.mark(tombstone)
        }
    }
}
