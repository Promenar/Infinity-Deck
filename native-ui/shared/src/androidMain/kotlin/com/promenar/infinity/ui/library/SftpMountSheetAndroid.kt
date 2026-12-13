package com.promenar.infinity.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.storage.ExternalMount

/** Android 兼容入口：自动从 [InfinityApplication] 读取 SSH 主机存储与挂载管理器。 */
@Composable
internal fun SftpMountSheet(
    editingMount: ExternalMount? = null,
    existingAliases: Collection<String> = emptyList(),
    onOpenSshSettings: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as InfinityApplication
    SftpMountSheet(
        sshHostStore = app.sshHostStore,
        externalFolderManager = app.externalFolderManager,
        editingMount = editingMount,
        existingAliases = existingAliases,
        onOpenSshSettings = onOpenSshSettings,
        onRemove = onRemove,
        onDismiss = onDismiss,
    )
}
