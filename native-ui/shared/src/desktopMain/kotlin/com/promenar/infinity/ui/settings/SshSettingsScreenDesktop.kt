package com.promenar.infinity.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.data.ssh.SshHost
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.ssh.LocalDesktopKeychainSshHost
import com.promenar.infinity.ui.ssh.ProvideDesktopKeychainSshHost
import com.promenar.infinity.ui.ssh.SshTailnetAvailability
import com.promenar.infinity.ui.ssh.SshTailnetCandidate

@Composable
internal actual fun rememberSshSettingsEnvironment(): SshSettingsEnvironment? {
    val host = LocalDesktopKeychainSshHost.current ?: return null
    return remember(host) {
        SshSettingsEnvironment(
            hostStore = host.sshHostStore,
            runtime = host.sshRuntime,
            keychainRepository = host.keychainRepository,
            settingsPrefs = host.settingsPrefs,
        )
    }
}

@Composable
internal actual fun rememberSshPublicKeyCopy(): (String) -> Unit {
    val uiActions = LocalPlatformUiActions.current
    return remember(uiActions) { { publicKey -> uiActions.copyToClipboard(publicKey) } }
}

private object HiddenDesktopSshTailnetEditorBridge : SshTailnetEditorBridge {
    override val initialCandidate: SshTailnetCandidate? = null
    override val availability: SshTailnetAvailability = SshTailnetAvailability.HIDDEN

    @Composable
    override fun PickerSheet(
        show: Boolean,
        onPick: (SshTailnetCandidate) -> Unit,
        onDismiss: () -> Unit,
    ) = Unit
}

/** 桌面端不包含内置 Tailscale，彻底隐藏“从 Tailscale 选择”入口与弹窗。 */
@Composable
internal actual fun rememberSshTailnetEditorBridge(
    existing: SshHost?,
    hosts: List<SshHost>,
    initialPeer: TailnetPeer?,
): SshTailnetEditorBridge = HiddenDesktopSshTailnetEditorBridge

/** 桌面端 SSH 主机设置入口：绑定 [DesktopAppGraph] 与真实 SSH 主机存储、密钥库和运行时。 */
@Composable
fun DesktopSshSettingsScreen(
    graph: DesktopAppGraph,
    onBack: () -> Unit,
    onOpenTerminal: (String) -> Unit,
    leadingContent: (LazyListScope.() -> Unit)? = null,
    onOpenSshKeys: (() -> Unit)? = null,
    sshRuntime: SshRuntime? = null,
    toolLiveOutputStore: ToolLiveOutputStore? = null,
    mountUserPromptHost: Boolean = true,
) {
    ProvideDesktopKeychainSshHost(
        graph = graph,
        sshRuntime = sshRuntime,
        toolLiveOutputStore = toolLiveOutputStore,
        mountUserPromptHost = mountUserPromptHost,
    ) {
        SshSettingsScreen(
            onBack = onBack,
            onOpenTerminal = onOpenTerminal,
            leadingContent = leadingContent,
            onOpenSshKeys = onOpenSshKeys,
        )
    }
}
