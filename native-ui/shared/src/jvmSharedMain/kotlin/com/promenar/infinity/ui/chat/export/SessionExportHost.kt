package com.promenar.infinity.ui.chat.export

import androidx.compose.runtime.Composable
import com.promenar.infinity.ui.common.SnackbarType

/** 面板与 `/export <格式>` 在同一个 ViewModel 存储里按会话共用同一实例。 */
@Composable
expect fun rememberSessionExportViewModel(sessionId: String): SessionExportViewModel

/**
 * 导出面板及其系统交互：“另存为”/选文件夹、分享面板与结果提示。
 * 始终放在聊天页里，面板关闭时也负责 `/export <格式>` 的保存流程。
 */
@Composable
expect fun SessionExportHost(
    viewModel: SessionExportViewModel,
    show: Boolean,
    sessionTitle: String,
    messageCount: Int,
    onDismiss: () -> Unit,
    showFeedback: (String, SnackbarType) -> Unit,
)

/** 多个文件的分享类型：同一 MIME 用它本身，同属一个大类时用该大类的通配类型，否则用任意类型。 */
internal fun sessionExportShareMimeType(mimeTypes: List<String>): String {
    val distinct = mimeTypes.distinct()
    distinct.singleOrNull()?.let { return it }
    return distinct.map { it.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" } ?: "*/*"
}
