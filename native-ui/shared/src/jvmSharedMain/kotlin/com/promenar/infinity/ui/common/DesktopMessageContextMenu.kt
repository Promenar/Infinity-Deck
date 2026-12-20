package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/** 桌面端正文选区右键菜单中可附加的自定义额外动作项（如剧场书签、世界状态结算等）。 */
internal data class DesktopExtraContextAction(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * 桌面端正文右键上下文菜单动作集合：
 * - 划词有选区时，在「引用 / 复制 / 全选」下方分组追加整条消息操作；
 * - 未划词直接右键时，隐藏无效选区项，首位展示「引用回复 / 复制全文 / 全选」及完整消息操作。
 * Android 触屏端由底部操作行与长按菜单承载，不追加进系统选字工具条。
 */
internal data class DesktopMessageContextMenuActions(
    val onQuoteFullMessage: (() -> Unit)? = null,
    val onCopyFullText: (() -> Unit)? = null,
    val onReadAloud: (() -> Unit)? = null,
    val readAloudLabel: String? = null,
    val readAloudActive: Boolean = false,
    val onEdit: (() -> Unit)? = null,
    val onRegenerate: (() -> Unit)? = null,
    val regenerateLabel: String? = null,
    val onBranch: (() -> Unit)? = null,
    val onCopyAllProcess: (() -> Unit)? = null,
    val extraActions: List<DesktopExtraContextAction> = emptyList(),
    val onDelete: (() -> Unit)? = null,
)

/** 为桌面端可选择正文区域附加整条消息右键菜单项；Android 端透传无副作用。 */
@Composable
internal expect fun Modifier.desktopMessageContextMenu(
    actions: DesktopMessageContextMenuActions?,
): Modifier

/**
 * 为桌面端可编辑输入框右键菜单接管「粘贴」动作，使其与 `⌘V` 行为完全一致：
 * - 支持直接读取系统剪贴板文本（含外部应用的 `text/plain` 字符流）与剪贴板图片/截图文件；
 * - 即使右键弹窗打开导致焦点切换，也按右键前的光标与选区原位插入文本；
 * - Android 端透传无副作用。
 */
@Composable
internal expect fun Modifier.desktopEditablePasteContextMenu(
    enabled: Boolean = true,
    allowImages: Boolean = false,
    onPasteImages: ((List<com.promenar.infinity.ui.chat.PlatformChatUri>) -> Unit)? = null,
    onPasteText: (String) -> Unit,
): Modifier
