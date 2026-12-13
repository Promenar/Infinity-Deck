package com.promenar.infinity.ui.remote

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.ui.chat.LocalToolLiveOutput
import com.promenar.infinity.ui.ssh.LocalDesktopKeychainSshHost
import com.promenar.infinity.ui.ssh.ProvideDesktopKeychainSshHost

@Composable
internal actual fun rememberRemoteTailscaleAttention(): Boolean = false

@Composable
internal actual fun rememberRemoteToolLiveOutput(): ToolLiveOutputStore? =
    LocalToolLiveOutput.current ?: LocalDesktopKeychainSshHost.current?.toolLiveOutputStore

@Composable
internal actual fun RemotePlatformOnlySegment(
    segment: RemoteSegment,
    onImportPeer: (TailnetPeer) -> Unit,
    onSelectTailscale: () -> Unit,
    onOpenBuiltInProxy: (() -> Unit)?,
) = Unit

/** 桌面端远程面板入口：隐藏内置 Tailscale/Android 网络页签，完整复用 SSH 主机、终端与 Git 凭据管理。 */
@Composable
fun DesktopRemotePage(
    graph: DesktopAppGraph,
    sessionId: String,
    onBack: (() -> Unit)? = null,
    onOpenSettings: ((RemoteSettingsLink) -> Unit)? = null,
    onOpenBackgroundJobs: (() -> Unit)? = null,
    sshRuntime: SshRuntime? = null,
    toolLiveOutputStore: ToolLiveOutputStore? = null,
) {
    DesktopRemotePageWithUsage(
        graph = graph,
        sessionId = sessionId,
        usage = RemoteAgentUsage(),
        onBack = onBack,
        onOpenSettings = onOpenSettings,
        onOpenBackgroundJobs = onOpenBackgroundJobs,
        sshRuntime = sshRuntime,
        toolLiveOutputStore = toolLiveOutputStore,
    )
}

@Composable
internal fun DesktopRemotePageWithUsage(
    graph: DesktopAppGraph,
    sessionId: String,
    usage: RemoteAgentUsage,
    onBack: (() -> Unit)? = null,
    onOpenSettings: ((RemoteSettingsLink) -> Unit)? = null,
    onOpenBackgroundJobs: (() -> Unit)? = null,
    sshRuntime: SshRuntime? = null,
    toolLiveOutputStore: ToolLiveOutputStore? = null,
) {
    ProvideDesktopKeychainSshHost(
        graph = graph,
        sshRuntime = sshRuntime,
        toolLiveOutputStore = toolLiveOutputStore,
    ) {
        RemotePage(
            sessionId = sessionId,
            usage = usage,
            linuxMode = false,
            onBack = onBack,
            onOpenSettings = onOpenSettings,
            onOpenBackgroundJobs = onOpenBackgroundJobs,
        )
    }
}
