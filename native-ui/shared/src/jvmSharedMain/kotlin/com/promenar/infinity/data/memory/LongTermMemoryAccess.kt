package com.promenar.infinity.data.memory

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LegacyPreferences
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.toDomain
import com.promenar.infinity.data.model.ActiveMemoryMode
import com.promenar.infinity.data.rag.RetrievalScopeResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LongTermMemoryPreferences {
    const val PREFERENCES_NAME = "infinity_settings"
    const val KEY = "long_term_memory_enabled"
    val TOOL_IDS: Set<String> = setOf("memory_save", "memory_forget", "memory_read")
    fun isEnabled(settings: LegacyPreferences): Boolean = isEnabled(settings.asKeyValueStore(PREFERENCES_NAME))
    fun setEnabled(settings: LegacyPreferences, enabled: Boolean) =
        setEnabled(settings.asKeyValueStore(PREFERENCES_NAME), enabled)

    fun isEnabled(settings: KeyValueStore): Boolean = settings.getBoolean(KEY, true)
    fun setEnabled(settings: KeyValueStore, enabled: Boolean) { settings.edit().putBoolean(KEY, enabled).apply() }
}

interface LongTermMemoryAccess : com.promenar.infinity.domain.ports.LongTermMemoryPort

/** 工具续轮与真正执行前都读取当前助手隐私设置，不复用旧的可见性快照。 */
class RoomLongTermMemoryAccess(
    private val database: InfinityDatabase,
    private val settings: KeyValueStore,
    private val liveSession: (String) -> Session? = { null },
) : LongTermMemoryAccess {
    constructor(
        database: InfinityDatabase,
        settings: LegacyPreferences,
        liveSession: (String) -> Session? = { null },
    ) : this(database, settings.asKeyValueStore(LongTermMemoryPreferences.PREFERENCES_NAME), liveSession)

    override suspend fun isEnabled(session: Session): Boolean {
        val current = liveSession(session.id) ?: session
        return session.options.toolsEnabled && current.options.toolsEnabled && LongTermMemoryPreferences.isEnabled(settings)
    }
    override suspend fun isEnabled(sessionId: String): Boolean = withContext(Dispatchers.IO) {
        val session = liveSession(sessionId) ?: database.sessionDao().getById(sessionId)?.toDomain()
        session != null && isEnabled(session)
    }
    override suspend fun ownerForSession(sessionId: String): String? {
        val session = liveSession(sessionId) ?: database.sessionDao().getById(sessionId)?.toDomain()
            ?: throw IllegalArgumentException("会话不存在")
        val scope = RetrievalScopeResolver(database).resolve(sessionId, session.ragOptions ?: com.promenar.infinity.data.model.RagOptions())
        return if (scope.activeMemoryMode == ActiveMemoryMode.ISOLATED) sessionId else null
    }
}
