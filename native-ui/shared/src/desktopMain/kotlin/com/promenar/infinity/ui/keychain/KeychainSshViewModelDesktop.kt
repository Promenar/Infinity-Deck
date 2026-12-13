package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.keychain.sshKeyDeployment
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.ui.ssh.LocalDesktopKeychainSshHost

internal actual fun platformKeychainSshViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面宿主请使用 KeychainSshViewModel.factory(graph, sshRuntime) 或 ProvideDesktopKeychainSshHost 装配")

/** Desktop 装配工厂：直接对接 [DesktopAppGraph] 的钥匙串库、SSH 主机库与用户提示代理。 */
fun KeychainSshViewModel.Companion.factory(
    graph: DesktopAppGraph,
    sshRuntime: SshRuntime,
): ViewModelProvider.Factory = factory(
    repository = graph.keychainRepository,
    hostStore = graph.sshHostStore,
    deployment = { sshKeyDeployment(graph.sshHostStore, sshRuntime, graph.wave2S2.sshPrompts) },
)

@Composable
internal actual fun rememberKeychainSshViewModelFactory(): ViewModelProvider.Factory? {
    val host = LocalDesktopKeychainSshHost.current ?: return null
    return remember(host) {
        KeychainSshViewModel.factory(host.keychainRepository, host.sshHostStore) {
            sshKeyDeployment(host.sshHostStore, host.sshRuntime, host.sshUserPrompts)
        }
    }
}
