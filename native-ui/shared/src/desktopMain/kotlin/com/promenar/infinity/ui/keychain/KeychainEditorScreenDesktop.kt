package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.ui.ssh.ProvideDesktopKeychainSshHost

/** 桌面端钥匙串编辑页入口：自动挂载 [ProvideDesktopKeychainSshHost] 并复用完整 [KeychainEditorScreen]。 */
@Composable
fun DesktopKeychainEditorScreen(
    graph: DesktopAppGraph,
    ref: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    sshRuntime: SshRuntime? = null,
) {
    ProvideDesktopKeychainSshHost(graph = graph, sshRuntime = sshRuntime) {
        KeychainEditorScreen(
            ref = ref,
            onBack = onBack,
            onSaved = onSaved,
        )
    }
}
