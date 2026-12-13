package com.promenar.infinity.ui.document.external

import androidx.compose.runtime.Composable
import java.io.OutputStream

/**
 * 外部文档“另存为”平台启动器：
 * - Android 端使用 SAF `ActivityResultContracts.CreateDocument`；
 * - 桌面端使用 `LocalPlatformUiActions.saveFile` 系统保存对话框。
 */
@Composable
internal expect fun rememberExternalDocumentSaveAsAction(
    onTarget: ((() -> OutputStream?) -> Unit),
): (suggestedName: String) -> Unit
