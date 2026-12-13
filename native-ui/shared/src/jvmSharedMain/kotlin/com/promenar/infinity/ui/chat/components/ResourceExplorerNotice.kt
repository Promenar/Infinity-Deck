package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.resource_explorer_error_workspace_load_failed
import com.promenar.infinity.resources.resource_explorer_error_workspace_not_ready
import com.promenar.infinity.ui.common.status.NoticeSeverity
import com.promenar.infinity.ui.common.status.UiStatusNotice
import org.jetbrains.compose.resources.StringResource

/** 跨端资源管理器提示模板：展示层据 [resource] 与 [args] 还原本地化文案。 */
data class ResolvedExplorerNotice(
    val resource: StringResource,
    val args: List<Any> = emptyList(),
)

/**
 * 资源管理器加载错误的结构化状态码（F-5）。稳定、不随 locale 变化。
 * 展示文案由 [resourceTemplate] 映射到 Compose Multiplatform stringResource；底层异常文本仅进入 [UiStatusNotice.technical]。
 */
object ResourceExplorerNotice {
    const val CODE_WORKSPACE_LOAD_FAILED = "resource_explorer.workspace_load_failed"
    const val CODE_WORKSPACE_NOT_READY = "resource_explorer.workspace_not_ready"

    fun workspaceLoadFailed(technical: String?): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Error,
        code = CODE_WORKSPACE_LOAD_FAILED,
        technical = technical,
    )

    fun workspaceNotReady(): UiStatusNotice = UiStatusNotice(
        severity = NoticeSeverity.Error,
        code = CODE_WORKSPACE_NOT_READY,
    )

    /**
     * 纯函数：将 [notice] 映射到跨端展示用的 StringResource 模板。
     * 未知 code 返回 null，调用方须显示安全通用文案，不得泄漏 code/裸串。
     */
    fun resourceTemplate(notice: UiStatusNotice): ResolvedExplorerNotice? = when (notice.code) {
        CODE_WORKSPACE_LOAD_FAILED -> ResolvedExplorerNotice(Res.string.resource_explorer_error_workspace_load_failed)
        CODE_WORKSPACE_NOT_READY -> ResolvedExplorerNotice(Res.string.resource_explorer_error_workspace_not_ready)
        else -> null
    }
}
