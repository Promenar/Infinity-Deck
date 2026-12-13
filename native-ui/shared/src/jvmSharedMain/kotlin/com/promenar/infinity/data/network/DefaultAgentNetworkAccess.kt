package com.promenar.infinity.data.network

import com.promenar.infinity.domain.network.AgentNetworkAccess
import com.promenar.infinity.domain.network.AgentNetworkPolicy
import com.promenar.infinity.domain.network.AgentNetworkSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class DefaultAgentNetworkAccess(
    override val snapshot: StateFlow<AgentNetworkSnapshot> = MutableStateFlow(
        AgentNetworkSnapshot(tailnetAvailable = false, tailnetEnabled = false, tailnetRunning = false, rows = AgentNetworkPolicy.rows),
    ),
) : AgentNetworkAccess
