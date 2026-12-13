package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.R
import com.promenar.infinity.ui.common.status.ResolvedStatus
import com.promenar.infinity.ui.common.status.UiStatusNotice

/** Android 兼容扩展：供现有单元测试与尚未迁移的 Android 调用方解析 R.string 资源 ID。 */
fun ResourceExplorerNotice.template(notice: UiStatusNotice): ResolvedStatus? = when (notice.code) {
    ResourceExplorerNotice.CODE_WORKSPACE_LOAD_FAILED -> ResolvedStatus(R.string.resource_explorer_error_workspace_load_failed)
    ResourceExplorerNotice.CODE_WORKSPACE_NOT_READY -> ResolvedStatus(R.string.resource_explorer_error_workspace_not_ready)
    else -> null
}
