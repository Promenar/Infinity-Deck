package com.promenar.infinity.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/*
 * “打开方式”“分享”“从设备导入”与剪贴板的跨平台抽象：
 * Android 端沿用 SAF/FileProvider/Intent，桌面端接入原生文件选择器、系统默认应用与访达定位。
 */

@Stable
internal interface FileManagerPlatformBridge {
    val importFromDevice: (() -> Unit)?
    suspend fun openWith(uri: String, mimeType: String?, chooserTitle: String): Boolean
    suspend fun share(uris: List<Pair<String, String?>>, chooserTitle: String): Boolean
    fun readClipboardText(): String?
    fun copyText(text: String)
}

@Composable
internal expect fun rememberFileManagerPlatformBridge(
    onImportUris: (List<String>) -> Unit,
): FileManagerPlatformBridge
