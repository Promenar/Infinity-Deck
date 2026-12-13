package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.git.remote.GitHubDeviceLogin
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.ui.ssh.LocalDesktopKeychainSshHost

internal actual fun platformGitCredentialSettingsViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面宿主请使用 GitCredentialSettingsViewModel.factory(graph) 或 ProvideDesktopKeychainSshHost 装配")

/** Desktop 装配工厂：直接对接 [DesktopAppGraph.secretStore] 支撑的 [SecretGitCredentialStore]。 */
fun GitCredentialSettingsViewModel.Companion.factory(
    graph: DesktopAppGraph,
    githubLogin: GitHubDeviceLogin? = null,
): ViewModelProvider.Factory = factory(
    store = { SecretGitCredentialStore(graph.secretStore) },
    githubLogin = githubLogin,
)

@Composable
internal actual fun rememberGitCredentialSettingsViewModelFactory(): ViewModelProvider.Factory? {
    val host = LocalDesktopKeychainSshHost.current ?: return null
    return remember(host) {
        GitCredentialSettingsViewModel.factory(
            store = { host.gitCredentialStore },
            githubLogin = host.gitHubDeviceLogin,
        )
    }
}
