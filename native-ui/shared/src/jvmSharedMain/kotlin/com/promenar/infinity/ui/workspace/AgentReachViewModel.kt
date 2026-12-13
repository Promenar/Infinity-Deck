package com.promenar.infinity.ui.workspace

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.network.AgentNetworkSnapshot
import com.promenar.infinity.domain.storage.ExternalMount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 跨端可达范围 ViewModel 工厂注入点；桌面端由主壳注入，Android 端未显式提供时走默认宿主工厂。 */
internal val LocalAgentReachViewModelFactory = staticCompositionLocalOf<((sessionId: String) -> ViewModelProvider.Factory)?> { null }

/** 汇总会话 Agent 可达范围所需的现有数据源；每次打开面板重新解析工作区与平台执行后端状态。 */
internal class AgentReachViewModel(
    private val resolveWorkspace: suspend () -> SessionWorkspace,
    mounts: Flow<List<ExternalMount>>,
    sshHostCount: Flow<Int>,
    network: Flow<AgentNetworkSnapshot>,
    private val pythonAvailable: () -> Boolean,
    private val termuxEnabled: () -> Boolean,
    private val termuxAvailability: suspend () -> ReachTermuxAvailability?,
    private val sideload: Boolean,
    runModeFlow: Flow<SessionRunMode?> = flowOf(null),
) : ViewModel() {
    private val workspace = MutableStateFlow<SessionWorkspaceUi>(SessionWorkspaceUi.Loading)
    private val termux = MutableStateFlow<ReachTermuxAvailability?>(null)
    private val backendInputs = combine(
        sshHostCount.map<Int, Int?> { it }.onStart { emit(null) },
        termux,
    ) { hosts, availability ->
        reachBackends(pythonAvailable(), termuxEnabled(), availability, hosts)
    }

    val state: StateFlow<AgentReachState> = combine(
        workspace,
        mounts.map(::reachMounts).onStart { emit(emptyList()) },
        backendInputs,
        network.map<AgentNetworkSnapshot, AgentNetworkSnapshot?> { it }.onStart { emit(null) },
    ) { workspace, mounts, backends, network ->
        AgentReachState(
            workspace = workspace,
            mounts = mounts,
            backends = backends,
            network = network,
            sideload = sideload,
        )
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgentReachState(sideload = sideload))

    /** 会话保存的运行模式，网络可达范围据此灰显不生效的行；尚未选择时为 null。 */
    val runMode: StateFlow<SessionRunMode?> = runModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun refresh() {
        viewModelScope.launch {
            workspace.value = try {
                withContext(Dispatchers.IO) { resolveWorkspace() }.toReachWorkspaceUi()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                SessionWorkspaceUi.Unavailable("", null, null, null, "")
            }
        }
        viewModelScope.launch {
            termux.value = if (termuxEnabled()) {
                runCatching { withContext(Dispatchers.IO) { termuxAvailability() } }.getOrNull()
            } else {
                null
            }
        }
    }

    companion object {
        fun factory(
            resolveWorkspace: suspend () -> SessionWorkspace,
            mounts: Flow<List<ExternalMount>>,
            sshHostCount: Flow<Int>,
            network: Flow<AgentNetworkSnapshot>,
            pythonAvailable: () -> Boolean,
            termuxEnabled: () -> Boolean = { false },
            termuxAvailability: suspend () -> ReachTermuxAvailability? = { null },
            sideload: Boolean = true,
            runModeFlow: Flow<SessionRunMode?> = flowOf(null),
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AgentReachViewModel(
                    resolveWorkspace = resolveWorkspace,
                    mounts = mounts,
                    sshHostCount = sshHostCount,
                    network = network,
                    pythonAvailable = pythonAvailable,
                    termuxEnabled = termuxEnabled,
                    termuxAvailability = termuxAvailability,
                    sideload = sideload,
                    runModeFlow = runModeFlow,
                )
            }
        }
    }
}

private fun SessionWorkspace.toReachWorkspaceUi(): SessionWorkspaceUi = when (this) {
    SessionWorkspace.Private -> SessionWorkspaceUi.Private
    is SessionWorkspace.Directory -> SessionWorkspaceUi.Directory(
        workspace.id,
        workspace.displayName,
        workspace.kind,
        workspace.location,
    )
    is SessionWorkspace.Unavailable -> SessionWorkspaceUi.Unavailable(
        workspaceId,
        workspace?.displayName,
        workspace?.kind,
        workspace?.location,
        reason,
    )
}
