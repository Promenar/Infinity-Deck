package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.ui.ssh.LocalDesktopKeychainSshHost

internal actual fun platformKeychainViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面宿主请使用 KeychainViewModel.factory(graph) 或 ProvideDesktopKeychainSshHost 装配")

/** Desktop 装配工厂：直接绑定 [DesktopAppGraph.keychainRepository]。 */
fun KeychainViewModel.Companion.factory(graph: DesktopAppGraph): ViewModelProvider.Factory =
    factory(graph.keychainRepository)

@Composable
internal actual fun rememberKeychainViewModelFactory(): ViewModelProvider.Factory? {
    val host = LocalDesktopKeychainSshHost.current ?: return null
    return remember(host) { KeychainViewModel.factory(host.keychainRepository) }
}
