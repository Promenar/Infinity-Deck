package com.promenar.infinity.ui.files

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_tree_collapse_all
import com.promenar.infinity.resources.desktop_tree_empty_dir
import com.promenar.infinity.resources.fm_item_actions
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.files.state.FileManagerUiState
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 桌面端右侧检视器多位置底线页签条：替代移动端胶囊徽章，右侧可选提供“全部折叠”按钮。 */
@Composable
internal fun DesktopLocationTabBar(
    locations: List<FileLocation>,
    activeLocationId: String?,
    onSelectLocation: (String) -> Unit,
    onCollapseAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth().background(scheme.surfaceContainerLow)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                locations.forEach { location ->
                    val active = location.id == activeLocationId
                    val icon = if (location.kind == FileLocationKind.PROJECT) {
                        Icons.Rounded.Computer
                    } else {
                        Icons.Rounded.Folder
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .infinityPointerHand()
                            .clickable(role = Role.Tab) {
                                if (!active) onSelectLocation(location.id)
                            }
                            .semantics { selected = active }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = location.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (active) scheme.primary else scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (active) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                    .background(scheme.primary),
                            )
                        }
                    }
                }
            }
            if (onCollapseAll != null) {
                val collapseCd = stringResource(Res.string.desktop_tree_collapse_all)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .infinityPointerHand()
                        .clickable(role = Role.Button, onClick = onCollapseAll)
                        .semantics { contentDescription = collapseCd },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UnfoldLess,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.5f))
    }
}

private sealed interface DesktopTreeRow {
    val key: String
    val depth: Int

    data class Entry(
        val item: FileItem,
        override val depth: Int,
        val expanded: Boolean,
        val loading: Boolean,
    ) : DesktopTreeRow {
        override val key: String = "item:${item.ref.locationId}:${item.ref.path}"
    }

    data class EmptyHint(
        val parentPath: String,
        override val depth: Int,
    ) : DesktopTreeRow {
        override val key: String = "empty:$parentPath"
    }
}

/**
 * 桌面端 ADE 风格紧凑小图标可展开树状文件浏览器：
 * - 28dp 紧凑行高、缩进参考线、可旋转展开箭头、按扩展名区分的 15dp 小图标；
 * - 点击目录原地按需展开/折叠子层级，点击文件触发预览（检视器单栏滑入、资料库右侧预览）；
 * - 完整保留右键菜单与溢出操作菜单（重命名/复制/移动/删除/归档/属性/外部打开）。
 */
@Composable
internal fun DesktopFileTree(
    state: FileManagerUiState,
    actions: FileManagerUiActions,
    collapseSignal: Int,
    modifier: Modifier = Modifier,
    emptyContent: @Composable () -> Unit,
    folderHeader: Pair<@Composable (FileFolderHeaderScope) -> Unit, FileFolderHeaderScope>? = null,
) {
    val locationId = state.location?.id ?: return
    val controller = actions.controller
    val scope = rememberCoroutineScope()
    val expandedPaths = remember(locationId, state.path) { mutableStateMapOf<String, Boolean>() }
    val childrenByPath = remember(locationId, state.path) { mutableStateMapOf<String, List<FileItem>>() }
    val loadingPaths = remember(locationId, state.path) { mutableStateMapOf<String, Boolean>() }

    // 响应“全部折叠”信号。
    LaunchedEffect(collapseSignal) {
        if (collapseSignal > 0) {
            expandedPaths.clear()
        }
    }

    // 排序、隐藏文件开关或顶层列表变化时，重刷已展开子目录内容以保持实时一致。
    val refreshSignature = remember(state.items, state.sort, state.showHidden, state.loading) {
        Triple(state.items.map { it.ref.path to it.lastModified }, state.sort, state.showHidden)
    }
    LaunchedEffect(locationId, state.path, refreshSignature) {
        val openKeys = expandedPaths.entries.filter { it.value }.map { it.key }
        for (dirPath in openKeys) {
            try {
                val listed = controller.listChildren(locationId, dirPath)
                if (listed != null) childrenByPath[dirPath] = listed
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 目录可能已被删除，自动收起。
                expandedPaths.remove(dirPath)
                childrenByPath.remove(dirPath)
            }
        }
    }

    fun toggleDirectory(item: FileItem) {
        val dirPath = item.ref.path
        val currentlyOpen = expandedPaths[dirPath] == true
        if (currentlyOpen) {
            expandedPaths[dirPath] = false
            return
        }
        expandedPaths[dirPath] = true
        if (dirPath !in childrenByPath) {
            loadingPaths[dirPath] = true
            scope.launch {
                try {
                    val listed = controller.listChildren(locationId, dirPath)
                    if (listed != null) {
                        childrenByPath[dirPath] = listed
                    } else {
                        // 不支持树状懒加载的控制器回退到直接进入目录。
                        expandedPaths.remove(dirPath)
                        controller.open(item)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    expandedPaths.remove(dirPath)
                } finally {
                    loadingPaths.remove(dirPath)
                }
            }
        }
    }

    val flatRows = remember(
        state.items,
        expandedPaths.toMap(),
        childrenByPath.toMap(),
        loadingPaths.toMap(),
    ) {
        buildList {
            fun appendLevel(items: List<FileItem>, depth: Int) {
                for (item in items) {
                    val isOpen = item.isDirectory && expandedPaths[item.ref.path] == true
                    val isLoading = item.isDirectory && loadingPaths[item.ref.path] == true
                    add(DesktopTreeRow.Entry(item, depth, isOpen, isLoading))
                    if (isOpen && !isLoading) {
                        val children = childrenByPath[item.ref.path]
                        if (children != null) {
                            if (children.isEmpty()) {
                                add(DesktopTreeRow.EmptyHint(item.ref.path, depth + 1))
                            } else {
                                appendLevel(children, depth + 1)
                            }
                        }
                    }
                }
            }
            appendLevel(state.items, 0)
        }
    }

    val highlighted = state.previewItem?.ref
    val bottomPadding = if (actions.host.settingsPage) InfinitySpacing.Large else 72.dp

    LazyColumn(
        modifier = modifier.testTag("fm_desktop_tree"),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp).let {
            PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = bottomPadding)
        },
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        if (folderHeader != null) {
            val (header, headerScope) = folderHeader
            item(key = "desktop-tree-host-header") { header(headerScope) }
        }
        if (state.items.isEmpty()) {
            item(key = "desktop-tree-empty") { emptyContent() }
        }
        items(flatRows, key = { it.key }) { row ->
            when (row) {
                is DesktopTreeRow.EmptyHint -> DesktopTreeEmptyRow(depth = row.depth)
                is DesktopTreeRow.Entry -> DesktopTreeEntryRow(
                    entry = row,
                    highlighted = row.item.ref == highlighted,
                    state = state,
                    actions = actions,
                    onClick = {
                        if (row.item.isDirectory) {
                            toggleDirectory(row.item)
                        } else {
                            controller.showPreview(row.item)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DesktopTreeEmptyRow(depth: Int) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TreeIndentGuides(depth)
        Spacer(Modifier.width(18.dp))
        Text(
            text = stringResource(Res.string.desktop_tree_empty_dir),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DesktopTreeEntryRow(
    entry: DesktopTreeRow.Entry,
    highlighted: Boolean,
    state: FileManagerUiState,
    actions: FileManagerUiActions,
    onClick: () -> Unit,
) {
    val item = entry.item
    val scheme = MaterialTheme.colorScheme
    val kind = fileKindOf(item)
    val (_, iconTint) = fileKindColors(kind)
    val chevronRotation by animateFloatAsState(
        targetValue = if (entry.expanded) 90f else 0f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "tree_chevron_rot",
    )
    var menuOpen by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(7.dp)
    val rowBg = if (highlighted) scheme.primaryContainer.copy(alpha = 0.36f) else scheme.surface.copy(alpha = 0f)
    val rowBorder = if (highlighted) scheme.primary.copy(alpha = 0.42f) else scheme.outlineVariant.copy(alpha = 0f)

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(rowShape)
                .background(rowBg)
                .then(if (highlighted) Modifier.border(0.75.dp, rowBorder, rowShape) else Modifier)
                .infinityContextClickable(
                    onClick = onClick,
                    onLongClick = { menuOpen = true },
                )
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TreeIndentGuides(entry.depth)

            Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                when {
                    entry.loading -> InfinityCircularProgressIndicator(
                        strokeWidth = 1.5.dp,
                        modifier = Modifier.size(11.dp),
                        color = scheme.primary,
                    )
                    item.isDirectory -> Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (entry.expanded) scheme.onSurface else scheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(14.dp)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                }
            }

            Icon(
                imageVector = when {
                    item.isDirectory && entry.expanded -> Icons.Rounded.FolderOpen
                    item.isDirectory -> Icons.Rounded.Folder
                    else -> fileKindIcon(kind)
                },
                contentDescription = null,
                tint = if (item.isDirectory) scheme.primary else iconTint,
                modifier = Modifier.size(15.dp),
            )

            Text(
                text = item.name,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (item.isDirectory) FontWeight.Medium else FontWeight.Normal,
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            if (!item.isDirectory && item.sizeBytes > 0L) {
                Text(
                    text = formatFileSize(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InfinityMonospace,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            val menuCd = stringResource(Res.string.fm_item_actions, item.name)
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .infinityPointerHand()
                    .clickable(role = Role.Button) { menuOpen = true }
                    .semantics { contentDescription = menuCd },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        InfinityDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            minWidth = FileItemMenuWidth,
            maxWidth = FileItemMenuWidth,
        ) {
            FileItemMenu(item, state, actions) { menuOpen = false }
        }
    }
}

@Composable
private fun TreeIndentGuides(depth: Int) {
    if (depth <= 0) return
    val guideColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Row(modifier = Modifier.fillMaxHeight()) {
        repeat(depth) {
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(guideColor),
                )
            }
        }
    }
}
