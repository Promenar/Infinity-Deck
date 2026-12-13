package com.promenar.infinity.ui.workspace

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.network.AgentNetworkSnapshot

@Composable
internal actual fun rememberPlatformAgentReachViewModelFactory(sessionId: String): ViewModelProvider.Factory? = null

@Composable
internal actual fun rememberPlatformOpenLinuxAction(): (() -> Unit)? = null

internal actual fun platformHasDefaultNetworkAccessTable(): Boolean = false

@Composable
internal actual fun PlatformDefaultNetworkAccessTable(network: AgentNetworkSnapshot, mode: SessionRunMode) = Unit
