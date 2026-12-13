package com.promenar.infinity.ui.workspace

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.network.AgentNetworkSnapshot
import com.promenar.infinity.ui.linux.LocalLinuxNavigation
import com.promenar.infinity.ui.settings.NetworkAccessRows
import com.promenar.infinity.ui.settings.NetworkRunMode

internal fun SessionRunMode.toNetworkRunMode(): NetworkRunMode = when (this) {
    SessionRunMode.LINUX -> NetworkRunMode.LINUX
    SessionRunMode.BUILTIN -> NetworkRunMode.BUILTIN
}

@Composable
internal actual fun rememberPlatformAgentReachViewModelFactory(sessionId: String): ViewModelProvider.Factory? {
    val application = LocalContext.current.applicationContext as? Application ?: return null
    return remember(application, sessionId) {
        AgentReachViewModel.factory(application, sessionId)
    }
}

@Composable
internal actual fun rememberPlatformOpenLinuxAction(): (() -> Unit)? {
    val navigation = LocalLinuxNavigation.current ?: return null
    return remember(navigation) { { navigation.openEnvironment() } }
}

internal actual fun platformHasDefaultNetworkAccessTable(): Boolean = true

@Composable
internal actual fun PlatformDefaultNetworkAccessTable(network: AgentNetworkSnapshot, mode: SessionRunMode) {
    NetworkAccessRows(network, runMode = mode.toNetworkRunMode())
}
