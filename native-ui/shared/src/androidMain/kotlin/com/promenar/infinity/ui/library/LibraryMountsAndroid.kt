package com.promenar.infinity.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication

/** Android 兼容入口：自动从 [InfinityApplication] 读取外部文件夹管理器。 */
@Composable
internal fun LibraryMountsSheet(onDismiss: () -> Unit) {
    val app = LocalContext.current.applicationContext as InfinityApplication
    LibraryMountsSheet(
        manager = app.externalFolderManager,
        onDismiss = onDismiss,
    )
}
