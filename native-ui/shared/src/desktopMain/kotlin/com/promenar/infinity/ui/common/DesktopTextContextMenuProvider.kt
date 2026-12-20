package com.promenar.infinity.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuRepresentation
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuComponent
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSeparator
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ForkRight
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_action_branch
import com.promenar.infinity.resources.chat_action_delete
import com.promenar.infinity.resources.chat_action_edit
import com.promenar.infinity.resources.chat_action_read_aloud
import com.promenar.infinity.resources.chat_action_regenerate
import com.promenar.infinity.resources.desktop_ctx_copy
import com.promenar.infinity.resources.desktop_ctx_copy_full
import com.promenar.infinity.resources.desktop_ctx_cut
import com.promenar.infinity.resources.desktop_ctx_paste
import com.promenar.infinity.resources.desktop_ctx_quote_reply
import com.promenar.infinity.resources.desktop_ctx_select_all
import com.promenar.infinity.resources.turn_collapse_copy_all_process
import com.promenar.infinity.desktop.dragdrop.DesktopTransferableExtractor
import com.promenar.infinity.ui.chat.PlatformChatUri
import com.promenar.infinity.ui.chat.readPlatformClipboardImages
import com.promenar.infinity.ui.chat.quote.QuoteMenuItemKey
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 桌面端正文右键菜单强类型动作键，避免依赖文本匹配。 */
internal sealed interface DesktopContextMenuActionKey {
    data object QuoteFullMessage : DesktopContextMenuActionKey
    data object CopyFullText : DesktopContextMenuActionKey
    data class ReadAloud(val active: Boolean) : DesktopContextMenuActionKey
    data object Edit : DesktopContextMenuActionKey
    data object Regenerate : DesktopContextMenuActionKey
    data object Branch : DesktopContextMenuActionKey
    data object CopyAllProcess : DesktopContextMenuActionKey
    data class Extra(val id: String, val icon: ImageVector?, val destructive: Boolean) : DesktopContextMenuActionKey
    data object Delete : DesktopContextMenuActionKey
    data class OverridePaste(val allowImages: Boolean) : DesktopContextMenuActionKey
}

/** 桌面端标准文本菜单的多语言文案集合（确保与 App 内切换语言实时一致）。 */
internal data class DesktopStandardContextLabels(
    val cut: String,
    val copy: String,
    val paste: String,
    val selectAll: String,
)

/** 从 Compose Foundation `TextContextMenuComponent` 抽取出的公开结构化菜单项模型。 */
internal data class DesktopRawContextMenuItem(
    val key: Any,
    val label: String,
    val enabled: Boolean,
    val onClick: (TextContextMenuSession) -> Unit,
)

/** 经过分类、去重与分组排序后的最终菜单渲染节点。 */
internal sealed interface ResolvedDesktopContextEntry {
    data object Divider : ResolvedDesktopContextEntry
    data class Action(
        val key: Any,
        val label: String,
        val icon: ImageVector?,
        val shortcut: String?,
        val enabled: Boolean,
        val accentIcon: Boolean,
        val destructive: Boolean,
        val onClick: () -> Unit,
    ) : ResolvedDesktopContextEntry
}

/**
 * 从 Compose Desktop 内部菜单项类型安全提取公开属性（跳过分隔线）。
 * Compose 1.12.2 的 `TextContextMenuItemWithComposableLeadingIcon` 在 Kotlin 元数据中为 internal，
 * 但其 `getLabel` / `getEnabled` / `getOnClick` 为 public JVM 方法。
 */
@Suppress("UNCHECKED_CAST")
internal fun TextContextMenuComponent.toDesktopRawItem(): DesktopRawContextMenuItem? {
    if (this is TextContextMenuSeparator) return null
    return runCatching {
        val cls = javaClass
        val label = cls.getMethod("getLabel").invoke(this) as? String ?: return null
        val enabled = runCatching { cls.getMethod("getEnabled").invoke(this) as? Boolean }.getOrNull() ?: true
        val onClick = cls.getMethod("getOnClick").invoke(this) as? (TextContextMenuSession) -> Unit ?: return null
        DesktopRawContextMenuItem(
            key = key,
            label = label,
            enabled = enabled,
            onClick = onClick,
        )
    }.getOrNull()
}

/**
 * 开启 Compose Foundation 1.12.2 桌面端新文本上下文菜单管线。
 * 默认在 Skiko/Desktop 为 `false`，开启后所有 `SelectionContainer`、`QuotableSelectionContainer`
 * 与 `BasicTextField` / `OutlinedTextField` 均走 `appendTextContextMenuComponents` 与主题化
 * `LocalTextContextMenuDropdownProvider`，彻底消除默认白色原生菜单并激活划词引用。
 */
@OptIn(ExperimentalFoundationApi::class)
fun enableDesktopNewTextContextMenu() {
    ComposeFoundationFlags.isNewContextMenuEnabled = true
}

/** 当前 JVM 是否运行在 macOS 上（用于决定菜单右侧显示 `⌘` 还是 `Ctrl+` 快捷键）。 */
internal fun isDesktopMacOs(osName: String = System.getProperty("os.name").orEmpty()): Boolean =
    osName.contains("mac", ignoreCase = true)

internal fun desktopShortcutLabel(letter: String, isMacOs: Boolean = isDesktopMacOs()): String =
    if (isMacOs) "⌘$letter" else "Ctrl+$letter"

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal actual fun Modifier.desktopMessageContextMenu(
    actions: DesktopMessageContextMenuActions?,
): Modifier {
    if (actions == null) return this
    val quoteReplyLabel = stringResource(Res.string.desktop_ctx_quote_reply)
    val copyFullLabel = stringResource(Res.string.desktop_ctx_copy_full)
    val defaultReadAloudLabel = stringResource(Res.string.chat_action_read_aloud)
    val editLabel = stringResource(Res.string.chat_action_edit)
    val defaultRegenerateLabel = stringResource(Res.string.chat_action_regenerate)
    val branchLabel = stringResource(Res.string.chat_action_branch)
    val copyProcessLabel = stringResource(Res.string.turn_collapse_copy_all_process)
    val deleteLabel = stringResource(Res.string.chat_action_delete)
    return this.appendTextContextMenuComponents {
        actions.onQuoteFullMessage?.let { handler ->
            item(key = DesktopContextMenuActionKey.QuoteFullMessage, label = quoteReplyLabel) {
                handler()
                close()
            }
        }
        actions.onCopyFullText?.let { handler ->
            item(key = DesktopContextMenuActionKey.CopyFullText, label = copyFullLabel) {
                handler()
                close()
            }
        }
        actions.onReadAloud?.let { handler ->
            item(
                key = DesktopContextMenuActionKey.ReadAloud(actions.readAloudActive),
                label = actions.readAloudLabel ?: defaultReadAloudLabel,
            ) {
                handler()
                close()
            }
        }
        actions.onEdit?.let { handler ->
            item(key = DesktopContextMenuActionKey.Edit, label = editLabel) {
                handler()
                close()
            }
        }
        actions.onRegenerate?.let { handler ->
            item(
                key = DesktopContextMenuActionKey.Regenerate,
                label = actions.regenerateLabel ?: defaultRegenerateLabel,
            ) {
                handler()
                close()
            }
        }
        actions.onBranch?.let { handler ->
            item(key = DesktopContextMenuActionKey.Branch, label = branchLabel) {
                handler()
                close()
            }
        }
        actions.onCopyAllProcess?.let { handler ->
            item(key = DesktopContextMenuActionKey.CopyAllProcess, label = copyProcessLabel) {
                handler()
                close()
            }
        }
        actions.extraActions.forEach { extra ->
            item(
                key = DesktopContextMenuActionKey.Extra(extra.id, extra.icon, extra.destructive),
                label = extra.label,
            ) {
                extra.onClick()
                close()
            }
        }
        actions.onDelete?.let { handler ->
            item(key = DesktopContextMenuActionKey.Delete, label = deleteLabel) {
                handler()
                close()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal actual fun Modifier.desktopEditablePasteContextMenu(
    enabled: Boolean,
    allowImages: Boolean,
    onPasteImages: ((List<PlatformChatUri>) -> Unit)?,
    onPasteText: (String) -> Unit,
): Modifier {
    if (!enabled) return this
    val pasteLabel = stringResource(Res.string.desktop_ctx_paste)
    val latestAllowImages by androidx.compose.runtime.rememberUpdatedState(allowImages && onPasteImages != null)
    val latestOnPasteImages by androidx.compose.runtime.rememberUpdatedState(onPasteImages)
    val latestOnPasteText by androidx.compose.runtime.rememberUpdatedState(onPasteText)
    return this.appendTextContextMenuComponents {
        item(key = DesktopContextMenuActionKey.OverridePaste(allowImages = latestAllowImages), label = pasteLabel) {
            if (latestAllowImages) {
                val pastedImages = readPlatformClipboardImages()
                if (pastedImages.isNotEmpty()) {
                    latestOnPasteImages?.invoke(pastedImages)
                    close()
                    return@item
                }
            }
            val pastedText = DesktopTransferableExtractor.readClipboardPlainText()
            if (!pastedText.isNullOrEmpty()) {
                latestOnPasteText(pastedText)
            }
            close()
        }
    }
}

/** 公开 API 实现的桌面文本上下文菜单 Provider，管理当前打开会话生命周期与互斥打开。 */
private class DesktopThemedTextContextMenuProvider : TextContextMenuProvider {
    private val mutatorMutex = MutatorMutex()
    var activeSession: ActiveContextMenuSession? by mutableStateOf(null)
        private set

    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
        val localSession = ActiveContextMenuSession(dataProvider)
        mutatorMutex.mutate {
            try {
                activeSession = localSession
                localSession.awaitClosed()
            } finally {
                if (activeSession === localSession) {
                    activeSession = null
                }
            }
        }
    }

    fun cancel() {
        activeSession?.close()
    }

    class ActiveContextMenuSession(
        val dataProvider: TextContextMenuDataProvider,
    ) : TextContextMenuSession {
        private val closeChannel = Channel<Unit>(Channel.CONFLATED)

        override fun close() {
            closeChannel.trySend(Unit)
        }

        suspend fun awaitClosed() {
            closeChannel.receive()
        }
    }
}

/**
 * 桌面端全站统一右键上下文菜单根宿主：
 * 1. 启用 Compose Foundation 新文本上下文菜单管线，让全站 `QuotableSelectionContainer` 与输入框进入主题化路径；
 * 2. 提供主题化 `LocalTextContextMenuDropdownProvider`；
 * 3. 同时提供同款主题化 `LocalContextMenuRepresentation` 作为旧版 `ContextMenuArea` 的零白框兜底。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideDesktopTextContextMenu(
    content: @Composable () -> Unit,
) {
    enableDesktopNewTextContextMenu()
    val dropdownProvider = remember { DesktopThemedTextContextMenuProvider() }
    val legacyRepresentation = remember { InfinityDesktopContextMenuRepresentation() }
    var hostCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }

    DisposableEffect(dropdownProvider) {
        onDispose { dropdownProvider.cancel() }
    }

    CompositionLocalProvider(
        LocalContextMenuRepresentation provides legacyRepresentation,
        LocalTextContextMenuDropdownProvider provides dropdownProvider,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { hostCoordinates = it },
        ) {
            content()
            val session = dropdownProvider.activeSession
            val coords = hostCoordinates
            if (session != null && coords != null && coords.isAttached) {
                DesktopThemedTextContextMenuPopup(
                    session = session,
                    dataProvider = session.dataProvider,
                    anchorLayoutCoordinates = { coords },
                )
            }
        }
    }
}

/**
 * 纯函数：把收集到的桌面右键菜单项归一化为有序、分组、带图标和快捷键的桌面端菜单渲染列表。
 */
internal fun resolveDesktopTextContextMenuEntries(
    rawItems: List<DesktopRawContextMenuItem>,
    standardLabels: DesktopStandardContextLabels,
    isMacOs: Boolean = isDesktopMacOs(),
    onInvoke: (DesktopRawContextMenuItem) -> Unit,
): List<ResolvedDesktopContextEntry> {
    if (rawItems.isEmpty()) return emptyList()

    val isEditableField = rawItems.any {
        it.key == TextContextMenuKeys.CutKey ||
            it.key == TextContextMenuKeys.PasteKey ||
            it.key is DesktopContextMenuActionKey.OverridePaste
    }
    val copyItem = rawItems.firstOrNull { it.key == TextContextMenuKeys.CopyKey }
    val hasTextSelection = copyItem?.enabled == true
    val hasMessageActions = rawItems.any { it.key is DesktopContextMenuActionKey }

    fun toStandardAction(item: DesktopRawContextMenuItem): ResolvedDesktopContextEntry.Action {
        val (label, icon, shortcut, accent, destructive) = when (val key = item.key) {
            TextContextMenuKeys.CutKey -> EntryVisual(
                standardLabels.cut, Icons.Rounded.ContentCut, desktopShortcutLabel("X", isMacOs), false, false,
            )
            TextContextMenuKeys.CopyKey -> EntryVisual(
                standardLabels.copy, Icons.Rounded.ContentCopy, desktopShortcutLabel("C", isMacOs), false, false,
            )
            TextContextMenuKeys.PasteKey,
            is DesktopContextMenuActionKey.OverridePaste -> EntryVisual(
                standardLabels.paste, Icons.Rounded.ContentPaste, desktopShortcutLabel("V", isMacOs), false, false,
            )
            TextContextMenuKeys.SelectAllKey -> EntryVisual(
                standardLabels.selectAll, Icons.Rounded.SelectAll, desktopShortcutLabel("A", isMacOs), false, false,
            )
            QuoteMenuItemKey -> EntryVisual(
                item.label, Icons.Rounded.FormatQuote, null, true, false,
            )
            DesktopContextMenuActionKey.QuoteFullMessage -> EntryVisual(
                item.label, Icons.Rounded.FormatQuote, null, true, false,
            )
            DesktopContextMenuActionKey.CopyFullText -> EntryVisual(
                item.label, Icons.Rounded.ContentCopy, null, false, false,
            )
            is DesktopContextMenuActionKey.ReadAloud -> EntryVisual(
                item.label,
                if (key.active) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                null,
                key.active,
                false,
            )
            DesktopContextMenuActionKey.Edit -> EntryVisual(
                item.label, Icons.Rounded.Edit, null, false, false,
            )
            DesktopContextMenuActionKey.Regenerate -> EntryVisual(
                item.label, Icons.Rounded.Refresh, null, false, false,
            )
            DesktopContextMenuActionKey.Branch -> EntryVisual(
                item.label, Icons.Rounded.ForkRight, null, false, false,
            )
            DesktopContextMenuActionKey.CopyAllProcess -> EntryVisual(
                item.label, Icons.Rounded.ContentCopy, null, false, false,
            )
            is DesktopContextMenuActionKey.Extra -> EntryVisual(
                item.label, key.icon, null, false, key.destructive,
            )
            DesktopContextMenuActionKey.Delete -> EntryVisual(
                item.label, Icons.Rounded.DeleteOutline, null, false, true,
            )
            else -> EntryVisual(item.label, null, null, false, false)
        }
        return ResolvedDesktopContextEntry.Action(
            key = item.key,
            label = label,
            icon = icon,
            shortcut = shortcut,
            enabled = item.enabled,
            accentIcon = accent,
            destructive = destructive,
            onClick = { onInvoke(item) },
        )
    }

    val byKey = LinkedHashMap<Any, DesktopRawContextMenuItem>()
    for (item in rawItems) {
        byKey.putIfAbsent(item.key, item)
    }

    val groups = mutableListOf<List<ResolvedDesktopContextEntry.Action>>()
    val consumedKeys = mutableSetOf<Any>()

    if (isEditableField) {
        // 输入框菜单：剪切 / 复制 / 粘贴 | 全选 | 其它自定义项。
        // 挂载了 [OverridePaste] 时直接顶替内置 PasteKey（保留原位与快捷键），避免出现双「粘贴」项。
        val overridePaste = rawItems.firstOrNull { it.key is DesktopContextMenuActionKey.OverridePaste }
        val builtInPaste = byKey[TextContextMenuKeys.PasteKey]
        val effectivePaste = if (overridePaste != null) {
            consumedKeys += TextContextMenuKeys.PasteKey
            overridePaste.copy(enabled = overridePaste.enabled || (builtInPaste?.enabled == true))
        } else {
            builtInPaste
        }
        val clipboardGroup = listOfNotNull(
            byKey[TextContextMenuKeys.CutKey],
            byKey[TextContextMenuKeys.CopyKey],
            effectivePaste,
        ).map {
            consumedKeys += it.key
            toStandardAction(it)
        }
        if (clipboardGroup.isNotEmpty()) groups += clipboardGroup

        val selectGroup = listOfNotNull(byKey[TextContextMenuKeys.SelectAllKey]).map {
            consumedKeys += it.key
            toStandardAction(it)
        }
        if (selectGroup.isNotEmpty()) groups += selectGroup

        val extras = rawItems
            .filter { it.key !in consumedKeys && it.key != QuoteMenuItemKey }
            .map {
                consumedKeys += it.key
                toStandardAction(it)
            }
        if (extras.isNotEmpty()) groups += extras
    } else if (hasMessageActions) {
        if (hasTextSelection) {
            // 有选区：引用（首位） / 复制 ⌘C / 全选 ⌘A | 复制全文 / 朗读 / 编辑 / 重新生成 / 分支 / 复制过程 / 扩展 | 删除
            val selectionGroup = listOfNotNull(
                byKey[QuoteMenuItemKey],
                byKey[TextContextMenuKeys.CopyKey],
                byKey[TextContextMenuKeys.SelectAllKey],
            ).map {
                consumedKeys += it.key
                toStandardAction(it)
            }
            if (selectionGroup.isNotEmpty()) groups += selectionGroup

            // 已有划词「引用」时不再重复展示「引用回复」。
            consumedKeys += DesktopContextMenuActionKey.QuoteFullMessage

            val messageGroup = collectMessageActionsGroup(rawItems, consumedKeys, includeCopyFull = true, ::toStandardAction)
            if (messageGroup.isNotEmpty()) groups += messageGroup
        } else {
            // 无选区：隐藏禁用态选区复制与划词引用，直接以整条消息操作为主菜单
            consumedKeys += QuoteMenuItemKey
            consumedKeys += TextContextMenuKeys.CopyKey

            val primaryGroup = listOfNotNull(
                byKey[DesktopContextMenuActionKey.QuoteFullMessage],
                byKey[DesktopContextMenuActionKey.CopyFullText],
                byKey[TextContextMenuKeys.SelectAllKey],
            ).map {
                consumedKeys += it.key
                toStandardAction(it)
            }
            if (primaryGroup.isNotEmpty()) groups += primaryGroup

            val messageGroup = collectMessageActionsGroup(rawItems, consumedKeys, includeCopyFull = false, ::toStandardAction)
            if (messageGroup.isNotEmpty()) groups += messageGroup
        }

        val destructiveGroup = rawItems
            .filter {
                it.key !in consumedKeys &&
                    (it.key == DesktopContextMenuActionKey.Delete || (it.key as? DesktopContextMenuActionKey.Extra)?.destructive == true)
            }
            .map {
                consumedKeys += it.key
                toStandardAction(it)
            }
        if (destructiveGroup.isNotEmpty()) groups += destructiveGroup
    } else {
        // 通用只读文本选区（文档 / 代码块 / 日志 / 逐字稿）：有选区时首位展示引用（若所在容器支持）+ 复制 + 全选
        val primaryGroup = buildList {
            if (hasTextSelection) {
                byKey[QuoteMenuItemKey]?.let { add(it) }
            }
            byKey[TextContextMenuKeys.CopyKey]?.let { add(it) }
            byKey[TextContextMenuKeys.SelectAllKey]?.let { add(it) }
        }.map {
            consumedKeys += it.key
            toStandardAction(it)
        }
        if (primaryGroup.isNotEmpty()) groups += primaryGroup

        val extras = rawItems
            .filter { it.key !in consumedKeys && it.key != QuoteMenuItemKey }
            .map {
                consumedKeys += it.key
                toStandardAction(it)
            }
        if (extras.isNotEmpty()) groups += extras
    }

    return buildList {
        groups.forEachIndexed { index, group ->
            if (index > 0) add(ResolvedDesktopContextEntry.Divider)
            addAll(group)
        }
    }
}

private fun collectMessageActionsGroup(
    rawItems: List<DesktopRawContextMenuItem>,
    consumedKeys: MutableSet<Any>,
    includeCopyFull: Boolean,
    mapper: (DesktopRawContextMenuItem) -> ResolvedDesktopContextEntry.Action,
): List<ResolvedDesktopContextEntry.Action> {
    val ordered = mutableListOf<DesktopRawContextMenuItem>()
    fun take(predicate: (Any) -> Boolean) {
        rawItems.forEach { item ->
            if (item.key !in consumedKeys && predicate(item.key)) {
                consumedKeys += item.key
                ordered += item
            }
        }
    }
    if (includeCopyFull) take { it == DesktopContextMenuActionKey.CopyFullText }
    take { it is DesktopContextMenuActionKey.ReadAloud }
    take { it == DesktopContextMenuActionKey.Edit }
    take { it == DesktopContextMenuActionKey.Regenerate }
    take { it == DesktopContextMenuActionKey.Branch }
    take { it == DesktopContextMenuActionKey.CopyAllProcess }
    take { it is DesktopContextMenuActionKey.Extra && !it.destructive }
    return ordered.map(mapper)
}

private data class EntryVisual(
    val label: String,
    val icon: ImageVector?,
    val shortcut: String?,
    val accentIcon: Boolean,
    val destructive: Boolean,
)

@Composable
private fun DesktopThemedTextContextMenuPopup(
    session: TextContextMenuSession,
    dataProvider: TextContextMenuDataProvider,
    anchorLayoutCoordinates: () -> LayoutCoordinates,
) {
    val standardLabels = DesktopStandardContextLabels(
        cut = stringResource(Res.string.desktop_ctx_cut),
        copy = stringResource(Res.string.desktop_ctx_copy),
        paste = stringResource(Res.string.desktop_ctx_paste),
        selectAll = stringResource(Res.string.desktop_ctx_select_all),
    )
    val data by remember(dataProvider) { derivedStateOf { dataProvider.data() } }
    // 右键菜单弹出瞬间实时探查系统剪贴板，避免 Compose 内部 `hasAvailableTextToPaste` 未同步或遇到图片/非 stringFlavor 时误灰置「粘贴」。
    val liveClipboardCanPasteText = remember(session) {
        DesktopTransferableExtractor.hasClipboardText()
    }
    val liveClipboardCanPasteAny = remember(session) {
        liveClipboardCanPasteText || DesktopTransferableExtractor.hasClipboardImages()
    }
    val entries = remember(data, standardLabels, liveClipboardCanPasteText, liveClipboardCanPasteAny) {
        val rawItems = data.components.mapNotNull { it.toDesktopRawItem() }.map { raw ->
            when (val key = raw.key) {
                is DesktopContextMenuActionKey.OverridePaste -> raw.copy(
                    enabled = if (key.allowImages) liveClipboardCanPasteAny else liveClipboardCanPasteText,
                )
                TextContextMenuKeys.PasteKey -> if (!raw.enabled && liveClipboardCanPasteText) raw.copy(enabled = true) else raw
                else -> raw
            }
        }
        resolveDesktopTextContextMenuEntries(
            rawItems = rawItems,
            standardLabels = standardLabels,
            onInvoke = { item -> item.onClick(session) },
        )
    }
    if (entries.isEmpty()) {
        LaunchedEffect(session) { session.close() }
        return
    }
    val cursorWindowPoint = remember(dataProvider, anchorLayoutCoordinates) {
        runCatching {
            val coords = anchorLayoutCoordinates()
            if (!coords.isAttached) return@runCatching null
            val localPos = dataProvider.position(coords)
            val windowPos = coords.localToWindow(localPos)
            IntOffset(windowPos.x.roundToInt(), windowPos.y.roundToInt())
        }.getOrNull()
    }
    DesktopThemedContextMenuPopupSurface(
        entries = entries,
        cursorWindowPoint = cursorWindowPoint,
        onDismiss = { session.close() },
    )
}

/** 兜底旧版 `ContextMenuArea` 的主题化渲染器，杜绝任何漏网白色默认菜单。 */
internal class InfinityDesktopContextMenuRepresentation : ContextMenuRepresentation {
    @Composable
    override fun Representation(state: ContextMenuState, items: () -> List<ContextMenuItem>) {
        val status = state.status as? ContextMenuState.Status.Open ?: return
        val rawItems = remember(status, items) { items() }
        if (rawItems.isEmpty()) return
        val cn = Locale.current.language == "zh"
        val isMac = isDesktopMacOs()
        val entries = remember(rawItems, cn, isMac) {
            rawItems.mapIndexed { idx, item ->
                val (label, icon, shortcut) = classifyLegacyContextMenuItem(item.label, cn, isMac)
                ResolvedDesktopContextEntry.Action(
                    key = "legacy:$idx:${item.label}",
                    label = label,
                    icon = icon,
                    shortcut = shortcut,
                    enabled = true,
                    accentIcon = false,
                    destructive = false,
                    onClick = {
                        state.status = ContextMenuState.Status.Closed
                        item.onClick()
                    },
                )
            }
        }
        val cursorPoint = IntOffset(status.rect.left.roundToInt(), status.rect.top.roundToInt())
        DesktopThemedContextMenuPopupSurface(
            entries = entries,
            cursorWindowPoint = cursorPoint,
            onDismiss = { state.status = ContextMenuState.Status.Closed },
        )
    }
}

private fun classifyLegacyContextMenuItem(
    rawLabel: String,
    cn: Boolean,
    isMac: Boolean,
): Triple<String, ImageVector?, String?> = when (rawLabel.trim().lowercase()) {
    "cut", "剪切" -> Triple(if (cn) "剪切" else "Cut", Icons.Rounded.ContentCut, desktopShortcutLabel("X", isMac))
    "copy", "复制" -> Triple(if (cn) "复制" else "Copy", Icons.Rounded.ContentCopy, desktopShortcutLabel("C", isMac))
    "paste", "粘贴" -> Triple(if (cn) "粘贴" else "Paste", Icons.Rounded.ContentPaste, desktopShortcutLabel("V", isMac))
    "select all", "全选" -> Triple(if (cn) "全选" else "Select All", Icons.Rounded.SelectAll, desktopShortcutLabel("A", isMac))
    else -> Triple(rawLabel, null, null)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DesktopThemedContextMenuPopupSurface(
    entries: List<ResolvedDesktopContextEntry>,
    cursorWindowPoint: IntOffset?,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val haloPx = remember(density) { InfinityPopupHaloPx.from(density) }
    val bounds = rememberInfinityPopoverBounds()
    val limits = InfinityMenuLimits(
        marginPx = bounds.marginPx,
        topLimitPx = bounds.topLimitPx,
        bottomLimitPx = bounds.bottomLimitPx,
        gapPx = with(density) { InfinitySpacing.XSmall.roundToPx() },
    )
    var anchorRight by remember { mutableStateOf(false) }
    var anchorBottom by remember { mutableStateOf(false) }
    val provider = remember(limits, cursorWindowPoint, haloPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val cardSize = IntSize(
                    width = (popupContentSize.width - haloPx.horizontal).coerceAtLeast(0),
                    height = (popupContentSize.height - haloPx.vertical).coerceAtLeast(0),
                )
                val placement = infinityMenuPlacement(
                    anchor = anchorBounds,
                    touch = cursorWindowPoint,
                    menu = cardSize,
                    window = windowSize,
                    limits = limits,
                    ltr = layoutDirection == LayoutDirection.Ltr,
                )
                anchorRight = placement.originX == 1f
                anchorBottom = placement.originY == 1f
                val leftHaloPx = if (layoutDirection == LayoutDirection.Ltr) haloPx.start else haloPx.end
                return IntOffset(placement.offset.x - leftHaloPx, placement.offset.y - haloPx.top)
            }
        }
    }

    val reduced = LocalDesktopReduceMotion.current
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    val scale = remember { Animatable(if (reduced) 1f else 0.96f) }
    LaunchedEffect(reduced) {
        if (reduced) {
            alpha.snapTo(1f)
            scale.snapTo(1f)
        } else {
            coroutineScope {
                launch { alpha.animateTo(1f, tween(80, easing = LinearOutSlowInEasing)) }
                launch { scale.animateTo(1f, tween(90, easing = InfinityMotion.EmphasizedDecelerate)) }
            }
        }
    }

    val enabledIndices = remember(entries) {
        entries.mapIndexedNotNull { idx, entry ->
            if (entry is ResolvedDesktopContextEntry.Action && entry.enabled) idx else null
        }
    }
    var highlightedEntryIndex by remember(entries) { mutableIntStateOf(-1) }
    val focusRequester = remember { FocusRequester() }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
        val scheme = MaterialTheme.colorScheme
        val colors = infinityMenuColors()
        val dark = scheme.surface.luminance() < 0.5f
        val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
        val shape = RoundedCornerShape(14.dp)
        val hoverBg = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.06f)
        val destructiveHoverBg = scheme.error.copy(alpha = if (dark) 0.14f else 0.10f)

        Box(
            modifier = Modifier
                .graphicsLayer {
                    this.alpha = alpha.value
                    scaleX = scale.value
                    scaleY = scale.value
                    transformOrigin = resolvePopupHaloTransformOrigin(
                        size = size,
                        density = density,
                        anchorRight = anchorRight,
                        anchorBottom = anchorBottom,
                    )
                }
                .padding(InfinityPopupHaloPadding),
        ) {
            Surface(
                shape = shape,
                color = colors.container,
                contentColor = scheme.onSurface,
                border = BorderStroke(if (dark && obsidian) 0.75.dp else 0.5.dp, colors.edge),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.Escape -> {
                                onDismiss()
                                true
                            }
                            Key.DirectionDown -> {
                                if (enabledIndices.isNotEmpty()) {
                                    val pos = enabledIndices.indexOf(highlightedEntryIndex)
                                    highlightedEntryIndex = enabledIndices[(pos + 1).mod(enabledIndices.size)]
                                }
                                true
                            }
                            Key.DirectionUp -> {
                                if (enabledIndices.isNotEmpty()) {
                                    val pos = enabledIndices.indexOf(highlightedEntryIndex)
                                    highlightedEntryIndex = if (pos <= 0) enabledIndices.last() else enabledIndices[pos - 1]
                                }
                                true
                            }
                            Key.Enter, Key.NumPadEnter -> {
                                val target = entries.getOrNull(highlightedEntryIndex) as? ResolvedDesktopContextEntry.Action
                                if (target != null && target.enabled) {
                                    target.onClick()
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                    }
                    .infinityPopupDropShadow(shape = shape, dark = dark, obsidian = obsidian)
                    .testTag(DESKTOP_TEXT_CONTEXT_MENU_TAG),
            ) {
                Column(
                    modifier = Modifier
                        .drawWithContent {
                            drawContent()
                            if (colors.highlight.alpha > 0f) {
                                val stroke = 0.5.dp.toPx()
                                val inset = 14.dp.toPx()
                                drawLine(
                                    color = colors.highlight,
                                    start = Offset(inset, stroke / 2f),
                                    end = Offset(size.width - inset, stroke / 2f),
                                    strokeWidth = stroke,
                                )
                            }
                        }
                        .width(IntrinsicSize.Max)
                        .widthIn(min = 198.dp, max = 256.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                ) {
                    entries.forEachIndexed { index, entry ->
                        when (entry) {
                            ResolvedDesktopContextEntry.Divider -> InfinityMenuDivider()
                            is ResolvedDesktopContextEntry.Action -> {
                                val isHighlighted = entry.enabled && highlightedEntryIndex == index
                                val textColor = when {
                                    !entry.enabled -> scheme.onSurface.copy(alpha = 0.36f)
                                    entry.destructive -> scheme.error
                                    else -> scheme.onSurface
                                }
                                val iconTint = when {
                                    !entry.enabled -> scheme.onSurface.copy(alpha = 0.36f)
                                    entry.destructive -> scheme.error
                                    entry.accentIcon -> scheme.primary
                                    else -> scheme.onSurfaceVariant
                                }
                                val rowBg = when {
                                    !isHighlighted -> Color.Transparent
                                    entry.destructive -> destructiveHoverBg
                                    else -> hoverBg
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(rowBg)
                                        .onPointerEvent(PointerEventType.Enter) {
                                            if (entry.enabled) highlightedEntryIndex = index
                                        }
                                        .onPointerEvent(PointerEventType.Exit) {
                                            if (highlightedEntryIndex == index) highlightedEntryIndex = -1
                                        }
                                        .infinityPointerHand(entry.enabled)
                                        .clickable(
                                            enabled = entry.enabled,
                                            role = Role.Button,
                                            onClick = entry.onClick,
                                        )
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (entry.icon != null) {
                                        Icon(
                                            imageVector = entry.icon,
                                            contentDescription = null,
                                            tint = iconTint,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                    Text(
                                        text = entry.label,
                                        style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp),
                                        color = textColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!entry.shortcut.isNullOrBlank()) {
                                        Text(
                                            text = entry.shortcut,
                                            style = InfinityTypography.labelSmall.copy(fontSize = 11.5.sp),
                                            color = if (entry.enabled) {
                                                scheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            } else {
                                                scheme.onSurface.copy(alpha = 0.28f)
                                            },
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal const val DESKTOP_TEXT_CONTEXT_MENU_TAG = "desktop_text_context_menu"
