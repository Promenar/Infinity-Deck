package com.promenar.infinity.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.agent.shouldShowAgentInDirectory
import com.promenar.infinity.data.agent.theaterAssistantDirectorySessionCount
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.repository.AgentRepository
import com.promenar.infinity.domain.avatar.AgentAvatarCodec
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.model.AgentField
import com.promenar.infinity.domain.usecase.AgentCreationType
import com.promenar.infinity.domain.usecase.CreateAgentUseCase
import com.promenar.infinity.domain.usecase.DeleteAgentUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AgentHubViewModel(
    private val agentRepository: AgentRepository,
    private val createAgentUseCase: CreateAgentUseCase,
    private val defaultAgents: List<Agent>,
    private val deleteAgentUseCase: DeleteAgentUseCase? = null,
    /** 订阅主目录的会话变化，供按需激活的内置智能体显隐。 */
    directorySessions: Flow<List<SessionEntity>> = flowOf(emptyList()),
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _dbAgents = MutableStateFlow<List<Agent>>(emptyList())

    val agents: StateFlow<List<Agent>> = combine(
        _dbAgents,
        directorySessions.map { it.theaterAssistantDirectorySessionCount() }.distinctUntilChanged(),
    ) { list, sessionCount ->
        list.filter { shouldShowAgentInDirectory(it.id, sessionCount) }
            .sortedWith(compareByDescending<Agent> { it.isPinned }.thenByDescending { it.createdAt })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    init {
        viewModelScope.launch {
            var seeded = false
            agentRepository.observeAll().collect { saved ->
                if (!seeded && defaultAgents.isNotEmpty() && saved.all { PresetAgents.isHiddenUntilActive(it.id) }) {
                    seeded = true
                    defaultAgents.forEach { agentRepository.create(it) }
                    _dbAgents.value = saved + defaultAgents
                } else {
                    _dbAgents.value = saved
                }
            }
        }
    }

    fun createAgent(
        name: String,
        type: AgentCreationType,
        model: String,
        systemPrompt: String,
        icon: String = AgentAvatarCodec.NEW_AGENT_DEFAULT,
        color: String? = null,
    ) {
        viewModelScope.launch {
            val agent = createAgentUseCase(name, "", model, systemPrompt, icon = icon, color = color, type = type)
            _dbAgents.update { agents ->
                if (agents.any { it.id == agent.id }) agents else agents + agent
            }
        }
    }

    private var releaseSessionCloser: (() -> Unit)? = null

    fun bindSessionCloser(close: (Set<String>) -> Unit) {
        releaseSessionCloser?.invoke()
        releaseSessionCloser = deleteAgentUseCase?.registerSessionCloser(close)
    }

    override fun onCleared() {
        releaseSessionCloser?.invoke()
        super.onCleared()
    }

    fun deleteAgent(agentId: String) {
        if (PresetAgents.isUndeletable(agentId)) return
        viewModelScope.launch {
            if (deleteAgentUseCase != null) deleteAgentUseCase.invoke(agentId) else agentRepository.delete(agentId)
            _dbAgents.update { it.filter { a -> a.id != agentId } }
        }
    }

    fun togglePin(agentId: String) {
        viewModelScope.launch {
            val current = _dbAgents.value.find { it.id == agentId } ?: return@launch
            val updated = current.copy(isPinned = !current.isPinned)
            // 只写置顶一列，不用列表里的旧副本覆盖智能体或编辑页刚写入的字段。
            agentRepository.updateFields(agentId, setOf(AgentField.IS_PINNED), updated)
            _dbAgents.update { list ->
                list.map { a -> if (a.id == agentId) updated else a }
            }
        }
    }

    companion object {
        fun provideFactory(
            agentRepository: AgentRepository,
            createAgentUseCase: CreateAgentUseCase,
            defaultAgents: List<Agent>,
            deleteAgentUseCase: DeleteAgentUseCase? = null,
            directorySessions: Flow<List<SessionEntity>> = flowOf(emptyList()),
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AgentHubViewModel(
                    agentRepository = agentRepository,
                    createAgentUseCase = createAgentUseCase,
                    defaultAgents = defaultAgents,
                    deleteAgentUseCase = deleteAgentUseCase,
                    directorySessions = directorySessions,
                )
            }
        }
    }
}
