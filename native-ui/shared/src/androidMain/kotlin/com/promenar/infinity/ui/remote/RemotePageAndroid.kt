package com.promenar.infinity.ui.remote

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.ui.settings.NetworkAccessSettingsScreen
import com.promenar.infinity.ui.settings.TailscaleSettingsScreen

@Composable
internal actual fun rememberRemoteTailscaleAttention(): Boolean {
    val app = LocalContext.current.applicationContext as InfinityApplication
    val tailscale by app.tailnetManager.state.collectAsState()
    return tailscaleNeedsAttention(tailscale.phase)
}

@Composable
internal actual fun rememberRemoteToolLiveOutput(): ToolLiveOutputStore? {
    val app = LocalContext.current.applicationContext as InfinityApplication
    return app.toolLiveOutputStore
}

@Composable
internal actual fun RemotePlatformOnlySegment(
    segment: RemoteSegment,
    onImportPeer: (TailnetPeer) -> Unit,
    onSelectTailscale: () -> Unit,
    onOpenBuiltInProxy: (() -> Unit)?,
) {
    when (segment) {
        RemoteSegment.TAILSCALE -> TailscaleSettingsScreen(
            onBack = {},
            onAddSshHost = onImportPeer,
        )
        RemoteSegment.NETWORK -> NetworkAccessSettingsScreen(
            onBack = {},
            onOpenTailscale = onSelectTailscale,
            onOpenBuiltInProxy = onOpenBuiltInProxy,
        )
        else -> Unit
    }
}
