package com.promenar.infinity.ui.memory

import androidx.lifecycle.ViewModel
import com.promenar.infinity.data.library.DefaultLibraryKnowledgeSource
import com.promenar.infinity.data.memory.LongTermMemoryFailure
import com.promenar.infinity.data.memory.LongTermMemoryException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.flowOf
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.local.db.dao.AgentDao
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.memory.LongTermMemory
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.memory.LongTermMemoryRepository
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.LegacyPreferences
import com.promenar.infinity.platform.asKeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 管理页列表中的一条记忆：附带来源助手名，供副标题显示。 */
data class LongTermMemoryListItem(val memory: LongTermMemory, val agentName: String?)

/** 编辑面板的来源说明：助手名与会话标题都可能已被删除。 */
data class LongTermMemorySourceLabel(val agentName: String?, val sessionTitle: String?)

/** 管理页的一次性提示；删除带撤销所需的旧值。 */
sealed interface LongTermMemoryNotice {
    data class Deleted(val memory: LongTermMemory) : LongTermMemoryNotice
    data class SaveFailed(val message: String) : LongTermMemoryNotice
}

class LongTermMemoryViewModel(
    private val repository: LongTermMemoryRepository,
    agentDao: AgentDao,
    private val sessionDao: SessionDao,
    private val settings: KeyValueStore,
    private val source: MemorySessionSource? = null,
) : ViewModel() {
    constructor(
        repository: LongTermMemoryRepository,
        agentDao: AgentDao,
        sessionDao: SessionDao,
        settings: LegacyPreferences,
    ) : this(
        repository = repository,
        agentDao = agentDao,
        sessionDao = sessionDao,
        settings = settings.asKeyValueStore(LongTermMemoryPreferences.PREFERENCES_NAME),
    )

    val enabled: StateFlow<Boolean> = settings.observeKeys()
        .filter { it == null || it == LongTermMemoryPreferences.KEY }
        .onStart { emit(null) }
        .map { LongTermMemoryPreferences.isEnabled(settings) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LongTermMemoryPreferences.isEnabled(settings))

    internal val directory = (source?.observeSessions() ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    internal fun createDesk(chinese: Boolean): Desk = Desk(
        jobs = viewModelScope,
        chinese = chinese,
        enable = { setEnabled(true) },
        resolve = { id -> source?.resolve(id) ?: MemoryVisibility(false, null, false) },
        loadTrace = { record -> source?.trace(record).orEmpty() },
        write = { before, after ->
            // 归属变化时重新核验目标，防止已被移除或已改为共享的会话成为隐形存放点。
            for (record in after) {
                val owner = record.ownerSessionId ?: continue
                if (before.none { it.id == record.id && it.ownerSessionId == owner } &&
                    source?.resolve(owner)?.owner != owner) {
                    throw LongTermMemoryException(LongTermMemoryFailure.CONFLICT)
                }
            }
            repository.manage(before, after)
        },
        // 撤销恢复原快照。原会话失效时保留隔离归属，不转为全局或阻塞整批。
        rollbackMove = repository::manage,
        restore = { records ->
            withContext(Dispatchers.IO) {
                val key = DefaultLibraryKnowledgeSource.READ_IDS
                val previous = settings.getStringSet(key).orEmpty()
                val restored = repository.restoreManaged(records)
                val next = previous.mapTo(mutableSetOf()) { restored[it] ?: it }
                if (previous != next) settings.edit().putStringSet(key, next).apply()
                restored
            }
        },
        read = { ids, mark ->
            withContext(Dispatchers.IO) {
                val key = DefaultLibraryKnowledgeSource.READ_IDS
                val previous = settings.getStringSet(key).orEmpty()
                val saved = repository.getAll().mapTo(mutableSetOf()) { it.id }
                val next = if (mark) previous + ids else previous - ids
                settings.edit().putStringSet(key, next.intersect(saved)).apply()
            }
        },
    )

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val agentNames = agentDao.observeAll().map { agents -> agents.associate { it.id to it.name } }

    val items: StateFlow<List<LongTermMemoryListItem>> =
        combine(repository.observeAll(), agentNames) { memories, names ->
            memories.map { LongTermMemoryListItem(it, it.sourceAgentId?.let(names::get)) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _notice = MutableStateFlow<LongTermMemoryNotice?>(null)
    val notice: StateFlow<LongTermMemoryNotice?> = _notice.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        LongTermMemoryPreferences.setEnabled(settings, enabled)
    }

    fun setQuery(query: String) {
        _query.value = query
    }

    suspend fun sourceLabel(memory: LongTermMemory, agentName: String?): LongTermMemorySourceLabel {
        val sourceSessionId = memory.sourceSessionId
        val sessionTitle = if (sourceSessionId != null) sessionDao.getById(sourceSessionId)?.title else null
        return LongTermMemorySourceLabel(agentName, sessionTitle)
    }

    /** 保存成功返回 true；校验或冲突失败时给出提示，面板保持打开。 */
    suspend fun save(memory: LongTermMemory, kind: LongTermMemoryKind, title: String, content: String): Boolean =
        runCatching { repository.save(kind, title, content, id = memory.id) }
            .onFailure { _notice.value = LongTermMemoryNotice.SaveFailed(it.message.orEmpty()) }
            .isSuccess

    fun delete(memory: LongTermMemory) {
        viewModelScope.launch {
            repository.delete(memory.id)?.let { _notice.value = LongTermMemoryNotice.Deleted(it) }
        }
    }

    fun undoDelete(memory: LongTermMemory) {
        viewModelScope.launch { repository.restore(memory) }
    }

    fun consumeNotice() {
        _notice.value = null
    }

    companion object {
        fun factory(
            repository: LongTermMemoryRepository,
            agentDao: AgentDao,
            sessionDao: SessionDao,
            settings: KeyValueStore,
            source: MemorySessionSource? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LongTermMemoryViewModel(
                    repository = repository,
                    agentDao = agentDao,
                    sessionDao = sessionDao,
                    settings = settings,
                    source = source,
                )
            }
        }

        fun factory(
            repository: LongTermMemoryRepository,
            agentDao: AgentDao,
            sessionDao: SessionDao,
            preferences: KeyValueStoreFactory,
            source: MemorySessionSource? = null,
        ): ViewModelProvider.Factory = factory(
            repository = repository,
            agentDao = agentDao,
            sessionDao = sessionDao,
            settings = preferences.open(LongTermMemoryPreferences.PREFERENCES_NAME),
            source = source,
        )

        fun factory(application: LegacyApplication): ViewModelProvider.Factory =
            legacyLongTermMemoryViewModelFactory(application)
    }
}

internal expect fun legacyLongTermMemoryViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory

/** 按搜索词过滤并按类型分组，组内保持仓库给出的最近更新优先顺序。 */
internal fun groupLongTermMemories(
    items: List<LongTermMemoryListItem>,
    query: String,
): List<Pair<LongTermMemoryKind, List<LongTermMemoryListItem>>> {
    val needle = query.trim()
    val visible = if (needle.isEmpty()) items else items.filter {
        it.memory.title.contains(needle, ignoreCase = true) || it.memory.content.contains(needle, ignoreCase = true)
    }
    return LongTermMemoryKind.entries.mapNotNull { kind ->
        visible.filter { it.memory.kind == kind }.takeIf { it.isNotEmpty() }?.let { kind to it }
    }
}
