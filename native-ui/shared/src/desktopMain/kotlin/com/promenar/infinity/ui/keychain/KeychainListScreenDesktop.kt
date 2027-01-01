package com.promenar.infinity.ui.keychain

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.keychain.KeychainCategory
import com.promenar.infinity.domain.keychain.KeychainItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.ssh.LocalDesktopKeychainSshHost
import com.promenar.infinity.ui.ssh.ProvideDesktopKeychainSshHost
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Composable
internal actual fun rememberKeychainPlatformFeedback(): ((String) -> Unit)? {
    val notice = LocalInfinityNoticeController.current ?: return null
    return remember(notice) {
        { message -> notice.show(InfinityNoticeSeverity.SUCCESS, message, source = InfinityNoticeSource.KEYCHAIN) }
    }
}

@Composable
internal actual fun rememberKeychainCount(): Int? {
    val host = LocalDesktopKeychainSshHost.current ?: return null
    val items by remember(host) {
        host.keychainRepository.entries().map<List<KeychainItem>, List<KeychainItem>?> { it }.catch { emit(null) }
    }.collectAsState(initial = null)
    return items?.size
}

/** 桌面端钥匙串列表入口：自动挂载 [ProvideDesktopKeychainSshHost] 并复用完整 [KeychainScreen]。 */
@Composable
fun DesktopKeychainScreen(
    graph: DesktopAppGraph,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onNewEntry: () -> Unit,
    initialFilter: KeychainCategory? = null,
    lockedFilter: KeychainCategory? = null,
    sshRuntime: SshRuntime? = null,
) {
    ProvideDesktopKeychainSshHost(graph = graph, sshRuntime = sshRuntime) {
        KeychainScreen(
            initialFilter = initialFilter,
            onBack = onBack,
            onOpenEntry = onOpenEntry,
            onNewEntry = onNewEntry,
            lockedFilter = lockedFilter,
        )
    }
}
