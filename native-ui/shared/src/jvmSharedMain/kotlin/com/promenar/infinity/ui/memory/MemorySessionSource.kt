package com.promenar.infinity.ui.memory

import com.promenar.infinity.data.agent.AgentMemoryPolicy
import com.promenar.infinity.data.generation.BuiltinToolPreferences
import com.promenar.infinity.data.local.db.Converters
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.SINGLE_SESSION_PREDICATE
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.memory.LongTermMemory
import com.promenar.infinity.data.memory.LongTermMemoryAccess
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.memory.RoomLongTermMemoryAccess
import com.promenar.infinity.data.model.ActiveMemoryMode
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.data.model.json
import com.promenar.infinity.platform.KeyValueStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** 关闭时不注入；启用后 canRead 区分按需读取和限额正文。 */
data class MemoryVisibility(val enabled: Boolean, val owner: String?, val canRead: Boolean)

private val denied = MemoryVisibility(false, null, false)

data class MemorySession(
    val id: String,
    val title: String,
    val agent: String,
    val visibility: MemoryVisibility = denied,
) {
    val isolated: Boolean get() = visibility.owner == id
}

data class MemoryTurn(val author: String, val text: String, val original: Boolean)

/** 目录仅投影范围与权限所需列。查看具体会话时再通过实际记忆访问入口复核。 */
class MemorySessionSource(
    private val database: InfinityDatabase,
    private val settings: KeyValueStore,
    private val access: LongTermMemoryAccess = RoomLongTermMemoryAccess(database, settings),
) {
    fun observeSessions(): Flow<List<MemorySession>> = combine(
        database.invalidationTracker.createFlow("sessions", "agents"),
        settings.observeKeys().filter {
            it == null || it == LongTermMemoryPreferences.KEY ||
                it == BuiltinToolPreferences.ENABLED_KEY || it == BuiltinToolPreferences.KNOWN_KEY
        }.onStart { emit(null) },
    ) { _, _ ->
        safely(emptyList()) { directory() }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    suspend fun resolve(id: String): MemoryVisibility = withContext(Dispatchers.IO) {
        safely(denied) {
            val snapshot = directory(id).singleOrNull()?.visibility ?: return@safely denied
            if (!snapshot.enabled) return@safely snapshot
            if (!access.isEnabled(id) || access.ownerForSession(id) != snapshot.owner) {
                return@safely snapshot.copy(enabled = false, canRead = false)
            }
            snapshot
        }
    }

    private suspend fun directory(id: String? = null): List<MemorySession> {
        val enabled = LongTermMemoryPreferences.isEnabled(settings)
        val canRead = enabled && BuiltinToolPreferences.isEnabled(settings, "memory_read")
        val query = if (id == null) DIRECTORY + " ORDER BY s.updated_at DESC, s.id" else DIRECTORY + " AND s.id = ?"
        val args = if (id == null) emptyArray<String>() else arrayOf(id)
        return database.withReadSql(query, args) { rows ->
            val defaults = mutableMapOf<String, ActiveMemoryMode>()
            buildList {
                while (rows.step()) {
                    val sessionId = rows.getString(0)
                    if (sessionId.isBlank()) continue
                    try {
                        val tools = rows.getNullableString(3)?.let { json.decodeFromString(SessionOptions.serializer(), it) }
                            ?.toolsEnabled ?: SessionOptions().toolsEnabled
                        // 与 RetrievalScopeResolver 同序，目录不逐条遍历资料库和知识图谱。
                        val mode = rows.getNullableString(4)?.let { json.decodeFromString(RagOptions.serializer(), it) }
                            ?.activeMemoryMode ?: defaults.getOrPut(rows.getString(5)) {
                                (Converters.toRetrievalConfig(rows.getNullableString(6))?.memoryPolicy
                                    ?: AgentMemoryPolicy()).activeMemoryDefault
                            }
                        val owner = sessionId.takeIf { mode == ActiveMemoryMode.ISOLATED }
                        add(MemorySession(sessionId, rows.getString(1), rows.getString(2),
                            MemoryVisibility(enabled && tools, owner, canRead && tools)))
                    } catch (_: IllegalArgumentException) {
                        // 配置损坏的会话不能按共享处理，也不影响其他会话。
                    }
                }
            }
        }
    }

    /** 管理页回溯以原始来源为准，转移归属不会改写来源。缺少锚点时不猜测原话。 */
    suspend fun trace(memory: LongTermMemory): List<MemoryTurn> = withContext(Dispatchers.IO) {
        val session = memory.sourceSessionId?.takeIf(String::isNotBlank) ?: return@withContext emptyList()
        val anchor = memory.sourceMessageId?.takeIf(String::isNotBlank) ?: return@withContext emptyList()
        safely(emptyList()) {
            database.withReadSql(TRACE, arrayOf(memory.id, session, anchor)) { rows ->
                buildList {
                    while (rows.step()) {
                        val author = if (rows.getString(1) == "user") "你" else rows.getNullableString(3)
                            ?.takeIf(String::isNotBlank) ?: "智能体"
                        add(MemoryTurn(author, rows.getString(2), rows.getString(0) == anchor))
                    }
                }.takeIf { turns -> turns.any { it.original && it.text.isNotBlank() } }.orEmpty()
            }
        }
    }

    private inline fun <T> safely(fallback: T, read: () -> T): T = try {
        read()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // 错误可能含私有内容；撤销本次展示，不记录正文。
        fallback
    }

    private companion object {
        const val DIRECTORY = """
            SELECT s.id, s.title, a.name, s.options, s.rag_options, s.agent_id, a.retrieval_config
            FROM sessions s JOIN agents a ON a.id = s.agent_id
            WHERE $SINGLE_SESSION_PREDICATE
        """

        // 不读取工具参数、回执、推理或附件。相同毫秒用 rowid 定序，与聊天历史一致。
        const val SPEECH = """
            m.role IN ('user', 'assistant') AND COALESCE(m.name, '') = ''
            AND m.visible_to_json IS NULL AND m.story_participant_id IS NULL AND m.is_error = 0
            AND length(trim(m.content)) > 0
        """
        const val TRACE = """
            WITH anchor AS (
                SELECT m.id, m.session_id, m.created_at, m.rowid AS seq, a.name AS agent
                FROM long_term_memories l JOIN sessions s ON s.id = l.source_session_id
                JOIN messages m ON m.session_id = s.id AND m.id = l.source_message_id
                LEFT JOIN agents a ON a.id = l.source_agent_id
                WHERE l.id = ? AND s.id = ? AND m.id = ? AND $SINGLE_SESSION_PREDICATE AND $SPEECH
            )
            SELECT m.id, m.role, m.content, x.agent FROM anchor x JOIN messages m
              ON m.session_id = x.session_id AND m.rowid IN (
                x.seq,
                (SELECT m.rowid FROM messages m
                 WHERE m.session_id = x.session_id AND (m.created_at, m.rowid) < (x.created_at, x.seq) AND $SPEECH
                 ORDER BY m.created_at DESC, +m.rowid DESC LIMIT 1),
                (SELECT m.rowid FROM messages m
                 WHERE m.session_id = x.session_id AND (m.created_at, m.rowid) > (x.created_at, x.seq) AND $SPEECH
                 ORDER BY m.created_at ASC, +m.rowid ASC LIMIT 1)
              )
            ORDER BY m.created_at, m.rowid
        """
    }
}
