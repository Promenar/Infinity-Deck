package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.ui.ssh.ProvideDesktopKeychainSshHost

/** 桌面端钥匙串条目详情入口：自动挂载 [ProvideDesktopKeychainSshHost] 并复用完整 [KeychainEntryScreen]。 */
@Composable
fun DesktopKeychainEntryScreen(
    graph: DesktopAppGraph,
    ref: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenSettings: (KeychainSettingsLink) -> Unit,
    sshRuntime: SshRuntime? = null,
) {
    ProvideDesktopKeychainSshHost(graph = graph, sshRuntime = sshRuntime) {
        KeychainEntryScreen(
            ref = ref,
            onBack = onBack,
            onEdit = onEdit,
            onOpenSettings = onOpenSettings,
        )
    }
}
