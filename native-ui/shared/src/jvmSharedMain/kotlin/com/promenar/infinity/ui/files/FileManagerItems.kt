package com.promenar.infinity.ui.files

import com.promenar.infinity.ui.common.FloatingBatchMark
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.files.FileCollectionTag
import com.promenar.infinity.domain.files.FileGraphState
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileKnowledge
import com.promenar.infinity.domain.files.FileSort
import com.promenar.infinity.domain.files.FileSortKey
import com.promenar.infinity.domain.files.KnowledgeIndexState
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.fm_deselect_item
import com.promenar.infinity.resources.fm_item_actions
import com.promenar.infinity.resources.fm_item_count
import com.promenar.infinity.resources.fm_select_item
import com.promenar.infinity.resources.fm_sort_ascending
import com.promenar.infinity.resources.fm_sort_descending
import com.promenar.infinity.resources.fm_sort_folders_first
import com.promenar.infinity.resources.fm_sort_title
import com.promenar.infinity.resources.fm_up_level
import com.promenar.infinity.ui.common.FileIdentityDetails
import com.promenar.infinity.ui.common.FileIdentityTitle
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.IndexingIndicator
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.chat.LocalConversationExtras
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.files.state.FileCrumb
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * 资源管理器的条目级部件：类型徽标、资料状态徽标、面包屑、排序按钮、列表行、网格格子与“..”上一级。
 */

private val RowShape = InfinityShapeTokens.Large
private val TileShape = InfinityShapeTokens.Large

/** 文件类型徽标：文件夹为图标，文件为扩展名缩写，没有扩展名时退回类别图标。 */
@Composable
internal fun FileTypeBadge(item: FileItem, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val kind = fileKindOf(item)
    val (container, content) = fileKindColors(kind)
    val label = fileBadgeLabel(item)
    Box(
        modifier = modifier
            .size(size)
            .background(container, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        if (label.isEmpty() || kind == FileKind.FOLDER) {
            Icon(fileKindIcon(kind), contentDescription = null, tint = content, modifier = Modifier.size(size * 0.5f))
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.SemiBold),
                color = content,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** “..”与文件夹共用的文件夹徽标。 */
@Composable
private fun FolderBadge(size: Dp = 40.dp) {
    val (container, content) = fileKindColors(FileKind.FOLDER)
    Box(
        modifier = Modifier.size(size).background(container, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Folder, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.5f))
    }
}

/**
 * 类型徽标配色：字形用类型主色，底色是同色的浅色调，深浅主题下都不压过文件名。
 * 归档与其它类型没有专属色，用中性容器。
 */
@Composable
internal fun fileKindColors(kind: FileKind): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val d = MaterialTheme.infinityDomainColors
    val accent = when (kind) {
        FileKind.FOLDER -> c.primary
        FileKind.PDF -> c.error
        FileKind.DOCUMENT, FileKind.TEXT -> c.secondary
        FileKind.CODE -> d.success
        FileKind.IMAGE -> c.tertiary
        FileKind.AUDIO -> d.warning
        FileKind.VIDEO -> d.info
        FileKind.ARCHIVE, FileKind.OTHER -> return c.surfaceContainerHighest to c.onSurfaceVariant
    }
    return accent.copy(alpha = FileKindToneAlpha) to accent
}

private const val FileKindToneAlpha = 0.16f

/** 资料状态徽标：只对解析失败、排队中、已改动待重建与索引中显示；排队与索引中用资料首页同款索引指示代替圆点。 */
@Composable
internal fun KnowledgeBadge(knowledge: FileKnowledge?, modifier: Modifier = Modifier) {
    val state = knowledge?.state ?: return
    val label = knowledgeBadgeLabelResource(state) ?: return
    val color = knowledgeStateColor(state)
    Row(
        modifier = modifier.padding(horizontal = InfinitySpacing.XSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val motion = knowledge.indexMotionState()
        if (motion != null) IndexingIndicator(motion) else Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 行尾状态位：索引需要留意时显示索引徽标，否则显示图谱状态（已抽取为图谱图标，其余为短语）。 */
@Composable
internal fun FileStatusBadge(knowledge: FileKnowledge?, modifier: Modifier = Modifier) {
    when (val status = knowledge?.rowStatus()) {
        null -> Unit
        is FileRowStatus.Index -> KnowledgeBadge(knowledge, modifier)
        is FileRowStatus.Graph -> GraphStatusBadge(status.state, modifier)
    }
}

@Composable
private fun GraphStatusBadge(state: FileGraphState, modifier: Modifier = Modifier) {
    val label = graphStatusLabelResource(state) ?: return
    if (state == FileGraphState.EXTRACTED) {
        Icon(
            Icons.Rounded.Hub,
            contentDescription = stringResource(label),
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = modifier.padding(horizontal = InfinitySpacing.XSmall).size(18.dp),
        )
    } else {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.infinityDomainColors.warning,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.padding(horizontal = InfinitySpacing.XSmall),
        )
    }
}

/** 文档归属与所在文件夹不同时跟在文件名后的合集标签。 */
@Composable
internal fun FileCollectionTagChip(tag: FileCollectionTag, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.widthIn(max = 132.dp),
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = tag.labelText(),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

@Composable
internal fun knowledgeStateColor(state: KnowledgeIndexState): Color = when (state) {
    KnowledgeIndexState.FAILED -> MaterialTheme.colorScheme.error
    KnowledgeIndexState.QUEUED -> MaterialTheme.infinityDomainColors.info
    KnowledgeIndexState.STALE -> MaterialTheme.infinityDomainColors.warning
    KnowledgeIndexState.INDEXING -> MaterialTheme.colorScheme.primary
    KnowledgeIndexState.INDEXED -> MaterialTheme.infinityDomainColors.success
    KnowledgeIndexState.NONE, KnowledgeIndexState.UNSUPPORTED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * 面包屑：逐级可点，始终单行。层级深、放不下时停在末级（当前目录），开头一侧渐隐，可横向拖动查看完整路径；
 * 进入下一级时自动滑到末尾。[crumbs] 含根目录，最后一级为当前目录，不可点。
 */
@Composable
internal fun FileBreadcrumbs(
    crumbs: List<FileCrumb>,
    onGo: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = UiTags.FM_CRUMB,
) {
    if (crumbs.isEmpty()) return
    val current = crumbs.last()
    InfinityScrollingLine(modifier = modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget), alignEnd = true) {
        crumbs.dropLast(1).forEach { crumb ->
            CrumbLink(crumb, onGo, tagPrefix)
            CrumbSeparator()
        }
        Box(Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            Text(
                text = current.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun CrumbLink(crumb: FileCrumb, onGo: (String) -> Unit, tagPrefix: String) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(InfinityShapeTokens.Small)
            .clickable(role = Role.Button) { onGo(crumb.path) }
            .padding(horizontal = 4.dp)
            .testTag("$tagPrefix:${crumb.path}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = crumb.title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CrumbSeparator() {
    Box(Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget), contentAlignment = Alignment.Center) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** 面包屑行右侧的排序按钮：显示当前排序键与方向，点开菜单切换。 */
@Composable
internal fun FileSortButton(
    sort: FileSort,
    onKey: (FileSortKey) -> Unit,
    onToggleDirection: () -> Unit,
    onToggleFoldersFirst: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val keyLabel = stringResource(sortKeyLabelResource(sort.key))
    val directionLabel = stringResource(if (sort.ascending) Res.string.fm_sort_ascending else Res.string.fm_sort_descending)
    Box(modifier) {
        Row(
            modifier = Modifier
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .clip(InfinityShapeTokens.Medium)
                .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.fm_sort_title)) { open = true }
                .padding(horizontal = 8.dp)
                .semantics(mergeDescendants = true) {}
                .testTag(UiTags.FM_SORT),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                keyLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                if (sort.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                contentDescription = directionLabel,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
        InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            InfinityMenuHeader(stringResource(Res.string.fm_sort_title))
            FileSortKey.entries.forEach { key ->
                InfinityMenuItem(
                    text = { Text(stringResource(sortKeyLabelResource(key))) },
                    selected = sort.key == key,
                    onClick = {
                        open = false
                        if (sort.key != key) onKey(key)
                    },
                )
            }
            InfinityMenuDivider()
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.fm_sort_ascending)) },
                selected = sort.ascending,
                onClick = { if (!sort.ascending) onToggleDirection() },
            )
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.fm_sort_descending)) },
                selected = !sort.ascending,
                onClick = { if (sort.ascending) onToggleDirection() },
            )
            InfinityMenuDivider()
            InfinityMenuItem(
                text = { Text(stringResource(Res.string.fm_sort_folders_first)) },
                selected = sort.foldersFirst,
                onClick = onToggleFoldersFirst,
            )
        }
    }
}

/**
 * 条目元信息：文件为“大小 · 时间”，文件夹为“N 项 · 时间”（子项数未知时只显示时间）。
 * 存储空间文件夹有合集进度时，时间换成“作品 · 已抽取 n/m”。
 */
@Composable
internal fun fileMetaSegments(item: FileItem): List<String> {
    val time = formatFileListTime(item.lastModified, LocalFileTimeNow.current ?: System.currentTimeMillis())
    val collection = item.knowledge?.folderCollection?.takeIf { item.isDirectory }
    if (collection != null) {
        val count = item.childCount
        val head = if (count != null) listOf(pluralStringResource(Res.plurals.fm_item_count, count, count)) else emptyList()
        return head + collection.metaSegmentTexts()
    }
    return if (item.isDirectory) {
        val count = item.childCount
        if (count != null) {
            listOf(pluralStringResource(Res.plurals.fm_item_count, count, count), time)
        } else {
            listOf(time)
        }
    } else {
        listOf(formatFileSize(item.sizeBytes), time)
    }
}

/**
 * 列表行：类型徽标 + 名称 + 元信息 + 资料状态 + 行尾 ⋮。
 * 点行打开；长按或点行首徽标进入选择模式；选择模式下行首换成复选框，点行切换选中，不显示 ⋮。
 * [location] 非 null 时（搜索结果）副文字改为所在路径。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FileRow(
    item: FileItem,
    highlighted: Boolean,
    selecting: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    onToggleSelection: (() -> Unit)?,
    modifier: Modifier = Modifier,
    location: String? = null,
    treeRow: WorkspaceTreeRow? = null,
    treeWidthDp: Int = 0,
    itemStatus: (@Composable (FileItem) -> Unit)? = null,
    menu: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = when {
            checked -> scheme.primary.copy(alpha = .115f)
            highlighted -> scheme.surfaceContainerHighest
            else -> Color.Transparent
        },
        animationSpec = tween(if (LocalDesktopReduceMotion.current) 0 else InfinityMotion.DurationShort),
        label = "fm_row_bg",
    )
    val dragTools = (LocalConversationExtras.current as? com.promenar.infinity.ui.chat.TouchConversationTools)
        ?.takeIf { com.promenar.infinity.ui.common.LocalInfinityInspectorLayout.current }
    val toggleLabel = stringResource(if (checked) Res.string.fm_deselect_item else Res.string.fm_select_item, item.name)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.Small)
            .clip(RowShape)
            .background(background)
            .then(onToggleSelection?.let { dragTools?.dragHandle(item, it) }
                ?: if (selecting) Modifier else LocalConversationExtras.current?.fileSource(item) ?: Modifier)
            .infinityContextClickable(
                onClick = { if (selecting && onToggleSelection != null) onToggleSelection() else onClick() },
                onLongClick = if (location == null && dragTools == null) onToggleSelection else null,
                onLongClickLabel = if (onToggleSelection != null && location == null && dragTools == null) toggleLabel else null,
            )
            .semantics { if (selecting) selected = checked }
            .heightIn(min = if (treeRow == null) InfinitySpacing.RowTwoLineHeight else InfinitySpacing.MinimumTouchTarget)
            .padding(start = 4.dp, end = 4.dp)
            .testTag(UiTags.fmRow(item.ref.path)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (treeRow != null) {
            WorkspaceTreeLabel(treeRow, treeWidthDp, selecting, checked, toggleLabel, onToggleSelection)
        } else {
            StandardFileLabel(item, location, selecting, checked, toggleLabel, onToggleSelection)
        }
        if (!selecting) itemStatus?.invoke(item)
        if (treeRow == null) FileStatusAction(item)
        if (menu != null) {
            RowMenuButton(item, enabled = !selecting, menu = menu)
        } else {
            Spacer(Modifier.width(InfinitySpacing.Small))
        }
    }
}

@Composable
private fun RowScope.StandardFileLabel(
    item: FileItem,
    location: String?,
    selecting: Boolean,
    checked: Boolean,
    toggleLabel: String,
    onToggleSelection: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(InfinitySpacing.MinimumTouchTarget)
            .clip(CircleShape)
            .then(
                if (location == null && onToggleSelection != null) {
                    Modifier.clickable(role = Role.Checkbox, onClickLabel = toggleLabel, onClick = onToggleSelection)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = selecting,
            animationSpec = tween(if (LocalDesktopReduceMotion.current) 0 else InfinityMotion.DurationShort),
            label = "fm_row_leading",
        ) { inSelection ->
            if (inSelection) {
                FloatingBatchMark(checked)
            } else {
                FileTypeBadge(item)
            }
        }
    }
    Spacer(Modifier.width(InfinitySpacing.Small))
    Column(Modifier.weight(1f).padding(vertical = InfinitySpacing.Small), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FileIdentityTitle(
            name = item.name, style = MaterialTheme.typography.bodyLarge,
            color = if (checked) scheme.primary else scheme.onSurface, modifier = Modifier.fillMaxWidth(),
        )
        if (location != null) {
            InfinityScrollingLine(Modifier.fillMaxWidth(), alignEnd = true) {
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = fileMetaSegments(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
    Spacer(Modifier.width(InfinitySpacing.Small))
}

@Composable
private fun RowMenuButton(item: FileItem, enabled: Boolean, menu: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) open = false
    }
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "fm_row_menu_alpha",
    )
    Box {
        InfinityIconButton(
            icon = Icons.Rounded.MoreVert,
            contentDescription = stringResource(Res.string.fm_item_actions, item.name),
            onClick = { open = true },
            enabled = enabled,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alpha(alpha).testTag(UiTags.fmRowMenu(item.ref.path)),
        )
        InfinityDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            minWidth = FileItemMenuWidth,
            maxWidth = FileItemMenuWidth,
        ) {
            menu { open = false }
        }
    }
}

/** 列表第一行“..”：上一级 · 父文件夹名。 */
@Composable
internal fun FileUpRow(parentTitle: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val alpha by animateFloatAsState(if (enabled) 1f else DisabledUpEntryAlpha, label = "fm_up_alpha")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.Small)
            .graphicsLayer { this.alpha = alpha }
            .clip(RowShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = stringResource(Res.string.fm_up_level), onClick = onClick)
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = 4.dp)
            .testTag(UiTags.FM_UP_ROW),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(InfinitySpacing.MinimumTouchTarget), contentAlignment = Alignment.Center) { FolderBadge() }
        Spacer(Modifier.width(InfinitySpacing.Small))
        Column(Modifier.weight(1f).padding(vertical = InfinitySpacing.Small), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "..",
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = InfinityMonospace),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = listOf(stringResource(Res.string.fm_up_level), parentTitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 网格格子：徽标在上，固定双行名称与 20dp 底槽，与上级入口保持三列严格等高。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FileTile(
    item: FileItem,
    highlighted: Boolean,
    selecting: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    onToggleSelection: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tileBackground by animateColorAsState(
        targetValue = when {
            checked -> scheme.primary.copy(alpha = .115f).compositeOver(scheme.surfaceContainerLow)
            highlighted -> scheme.surfaceContainerHighest
            else -> scheme.surfaceContainerLow
        },
        animationSpec = tween(if (LocalDesktopReduceMotion.current) 0 else InfinityMotion.DurationShort),
        label = "fm_tile_bg",
    )
    val dragTools = (LocalConversationExtras.current as? com.promenar.infinity.ui.chat.TouchConversationTools)
        ?.takeIf { com.promenar.infinity.ui.common.LocalInfinityInspectorLayout.current }
    val toggleLabel = stringResource(if (checked) Res.string.fm_deselect_item else Res.string.fm_select_item, item.name)
    Column(
        modifier = modifier
            .clip(TileShape)
            .background(tileBackground)
            .then(onToggleSelection?.let { dragTools?.dragHandle(item, it) }
                ?: if (selecting) Modifier else LocalConversationExtras.current?.fileSource(item) ?: Modifier)
            .infinityContextClickable(
                onClick = { if (selecting && onToggleSelection != null) onToggleSelection() else onClick() },
                onLongClick = if (dragTools == null) onToggleSelection else null,
                onLongClickLabel = if (onToggleSelection != null && dragTools == null) toggleLabel else null,
            )
            .semantics { if (selecting) selected = checked }
            .padding(horizontal = InfinitySpacing.Small, vertical = InfinitySpacing.Medium)
            .testTag(UiTags.fmRow(item.ref.path)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            val duration = if (LocalDesktopReduceMotion.current) 0 else InfinityMotion.DurationShort
            FileTypeBadge(item, size = 48.dp)
            androidx.compose.animation.AnimatedVisibility(
                visible = selecting,
                enter = scaleIn(tween(duration), initialScale = 0.8f) + fadeIn(tween(duration)),
                exit = scaleOut(tween(duration), targetScale = 0.8f) + fadeOut(tween(duration)),
            ) {
                FloatingBatchMark(checked, Modifier.background(scheme.surface, CircleShape))
            }
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodySmall,
            color = if (checked) scheme.primary else scheme.onSurface,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        val tag = item.knowledge?.collectionTag
        val hasStatus = item.knowledge?.rowStatus() != null
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                tag != null && hasStatus -> Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FileCollectionTagChip(tag, modifier = Modifier.weight(1f, fill = false))
                    FileStatusBadge(item.knowledge)
                }
                tag != null -> FileCollectionTagChip(tag)
                hasStatus -> FileStatusBadge(item.knowledge)
            }
        }
    }
}

/** 网格第一格“..”：固定双行名与 20dp 空底槽，与同排文件格子保持完全等高。 */
@Composable
internal fun FileUpTile(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val alpha by animateFloatAsState(if (enabled) 1f else DisabledUpEntryAlpha, label = "fm_up_alpha")
    Column(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(TileShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(interactionSource = null, indication = InfinityIndication, enabled = enabled, role = Role.Button, onClickLabel = stringResource(Res.string.fm_up_level), onClick = onClick)
            .padding(horizontal = InfinitySpacing.Small, vertical = InfinitySpacing.Medium)
            .testTag(UiTags.FM_UP_ROW),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        FolderBadge(size = 48.dp)
        Text(
            text = "..",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
    }
}

/** 条目菜单固定宽度：不随文件名长短变化，文件与文件夹一致；过长的名称在表头省略。 */
internal val FileItemMenuWidth = 248.dp

/** 多选时“..”保留占位但不可点，以减淡表示。 */
private const val DisabledUpEntryAlpha = 0.38f

/** 状态、失败原因与合集归属归入同一个入口，正常与多选状态共用名称列。 */
@Composable
private fun FileStatusAction(item: FileItem) {
    val info = item.knowledge ?: return
    val state = info.rowStatus()
    val resource = when (state) {
        is FileRowStatus.Index -> knowledgeBadgeLabelResource(state.state)
        is FileRowStatus.Graph -> graphStatusLabelResource(state.state)
        null -> null
    }
    val details = listOfNotNull(
        resource?.let { stringResource(it) }, info.failureReason, info.collectionTag?.labelText(),
    ).filter { it.isNotBlank() }.joinToString("\n")
    if (details.isEmpty()) return
    var opened by remember(item.ref) { mutableStateOf(false) }
    val motion = info.indexMotionState()
    val color = when (state) {
        is FileRowStatus.Index -> knowledgeStateColor(state.state)
        is FileRowStatus.Graph -> if (state.state == FileGraphState.EXTRACTED) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.infinityDomainColors.warning
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val icon = when (state) {
        is FileRowStatus.Graph -> Icons.Rounded.Hub
        is FileRowStatus.Index -> if (state.state == KnowledgeIndexState.STALE) Icons.Rounded.Update else Icons.Rounded.ErrorOutline
        null -> Icons.Rounded.Bookmarks
    }
    Box {
        FileIdentityDetails(opened, { opened = false }, item.name, details)
        InfinityIconButton(
            onClick = { opened = true }, size = InfinityIconButtonSize.Compact,
            modifier = Modifier.size(40.dp), contentDescription = "${item.name}, $details",
        ) {
            if (motion != null) IndexingIndicator(motion)
            else Icon(icon, null, Modifier.size(19.dp), tint = color)
        }
    }
}
