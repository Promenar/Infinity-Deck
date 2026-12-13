package com.promenar.infinity.platform

import androidx.compose.runtime.staticCompositionLocalOf

data class PickedFile(val pathOrUri: String, val displayName: String, val mimeType: String?, val sizeBytes: Long?)

interface PlatformUiActions {
    fun copyToClipboard(text: String)
    fun readClipboardText(): String?
    fun openExternalUrl(url: String): Boolean
    fun revealInFileManager(path: String): Boolean
    /** 同步选择契约：Android 调用方须在 IO 调度器运行，系统界面由桥接器切回主线程。 */
    fun pickFiles(mimeTypes: List<String> = emptyList(), allowMultiple: Boolean = false): List<PickedFile>
    fun pickDirectory(initialPath: String? = null): String?
    fun saveFile(suggestedName: String, mimeType: String? = null): String?
    fun shareText(text: String, title: String? = null): Boolean
}
object NoopPlatformUiActions : PlatformUiActions {
    override fun copyToClipboard(text: String) = Unit
    override fun readClipboardText(): String? = null
    override fun openExternalUrl(url: String) = false
    override fun revealInFileManager(path: String) = false
    override fun pickFiles(mimeTypes: List<String>, allowMultiple: Boolean) = emptyList<PickedFile>()
    override fun pickDirectory(initialPath: String?): String? = null
    override fun saveFile(suggestedName: String, mimeType: String?): String? = null
    override fun shareText(text: String, title: String?) = false
}
val LocalPlatformUiActions = staticCompositionLocalOf<PlatformUiActions> { NoopPlatformUiActions }
