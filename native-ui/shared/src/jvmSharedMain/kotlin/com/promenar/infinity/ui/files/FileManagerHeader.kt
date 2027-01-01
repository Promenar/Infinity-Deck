package com.promenar.infinity.ui.files

import com.promenar.infinity.ui.common.floatingBatchSurface
import com.promenar.infinity.ui.common.sequenceFilterSurface
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityScrollingLine
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileTypeFilter
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_storage_local_folder
import com.promenar.infinity.resources.explorer_action_archive_kb
import com.promenar.infinity.resources.explorer_action_copy_root
import com.promenar.infinity.resources.explorer_action_move_root
import com.promenar.infinity.resources.fm_back
import com.promenar.infinity.resources.fm_close
import com.promenar.infinity.resources.fm_compress
import com.promenar.infinity.resources.fm_copy_to
import com.promenar.infinity.resources.fm_delete
import com.promenar.infinity.resources.fm_details
import com.promenar.infinity.resources.fm_extract
import com.promenar.infinity.resources.fm_folder_details
import com.promenar.infinity.resources.fm_free_space
import com.promenar.infinity.resources.fm_git_changes
import com.promenar.infinity.resources.fm_git_clean
import com.promenar.infinity.resources.fm_git_view
import com.promenar.infinity.resources.fm_hide_hidden
import com.promenar.infinity.resources.fm_import
import com.promenar.infinity.resources.fm_locations_title
import com.promenar.infinity.resources.fm_modified_any
import com.promenar.infinity.resources.fm_modified_day
import com.promenar.infinity.resources.fm_modified_month
import com.promenar.infinity.resources.fm_modified_week
import com.promenar.infinity.resources.fm_more
import com.promenar.infinity.resources.fm_move_to
import com.promenar.infinity.resources.fm_new_folder
import com.promenar.infinity.resources.fm_new_text_file
import com.promenar.infinity.resources.fm_open
import com.promenar.infinity.resources.fm_open_with
import com.promenar.infinity.resources.fm_pin
import com.promenar.infinity.resources.fm_rename
import com.promenar.infinity.resources.fm_search
import com.promenar.infinity.resources.fm_search_clear
import com.promenar.infinity.resources.fm_search_close
import com.promenar.infinity.resources.fm_search_modified
import com.promenar.infinity.resources.fm_search_placeholder
import com.promenar.infinity.resources.fm_search_scope_folder
import com.promenar.infinity.resources.fm_search_scope_location
import com.promenar.infinity.resources.fm_search_type
import com.promenar.infinity.resources.fm_search_type_clear
import com.promenar.infinity.resources.fm_search_type_count
import com.promenar.infinity.resources.fm_select
import com.promenar.infinity.resources.fm_select_all
import com.promenar.infinity.resources.fm_selected_count
import com.promenar.infinity.resources.fm_selection_close
import com.promenar.infinity.resources.fm_share
import com.promenar.infinity.resources.fm_show_hidden
import com.promenar.infinity.resources.fm_source_external_folder
import com.promenar.infinity.resources.fm_source_external_folder_readonly
import com.promenar.infinity.resources.fm_source_linux_home
import com.promenar.infinity.resources.fm_source_local_folder
import com.promenar.infinity.resources.fm_source_local_workspace
import com.promenar.infinity.resources.fm_source_project_workspace
import com.promenar.infinity.resources.fm_source_retained_workspace
import com.promenar.infinity.resources.fm_source_sftp_remote
import com.promenar.infinity.resources.fm_source_sftp_remote_readonly
import com.promenar.infinity.resources.fm_source_shared_storage
import com.promenar.infinity.resources.fm_source_storage
import com.promenar.infinity.resources.fm_source_worktree
import com.promenar.infinity.resources.fm_switch_location
import com.promenar.infinity.resources.fm_unpin
import com.promenar.infinity.resources.fm_view_grid
import com.promenar.infinity.resources.fm_view_list
import com.promenar.infinity.resources.sheet_tool_user_skills
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityPaneHeaderTitle
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.InspectorPanelHeaderHeight
import com.promenar.infinity.ui.common.InspectorPanelTopGap
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.LocalInfinitySettingsPaneRoot
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.common.pressFeedback
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.resolveInfinityButtonSpec
import com.promenar.infinity.ui.files.state.FileManagerUiState
import com.promenar.infinity.ui.files.state.FileSearchState
import com.promenar.infinity.ui.files.state.FileTransferMode
import com.promenar.infinity.ui.files.state.FileViewMode
import com.promenar.infinity.ui.hub.HubExpandButton
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * 资源管理器页头：浏览、选择模式上下文栏与搜索三种形态，同一时刻只显示一种。
 * 浏览页头最多 4 个图标（左侧按钮、搜索、更多），新功能只加菜单项。
 */

private val HeaderMinHeight = 64.dp
private val MenuIconSize = 20.dp

private enum class FileTopBarMode {
    BROWSE,
    SEARCH,
    SELECTION,
}

@Composable
internal fun FileManagerTopBar(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier = Modifier) {
    val mode = when {
        state.selecting -> FileTopBarMode.SELECTION
        state.search != null -> FileTopBarMode.SEARCH
        else -> FileTopBarMode.BROWSE
    }
    val lastSearch = rememberLastNonNull(state.search)
    AnimatedContent(
        targetState = mode,
        transitionSpec = { InfinityMotion.fadeThrough() },
        modifier = modifier,
        label = "fm_top_bar",
    ) { currentMode ->
        when (currentMode) {
            FileTopBarMode.SELECTION -> FileSelectionBar(state, actions, Modifier)
            FileTopBarMode.SEARCH -> if (lastSearch != null) FileSearchBar(state, lastSearch, actions, Modifier)
            FileTopBarMode.BROWSE -> FileBrowseBar(state, actions, Modifier)
        }
    }
}

/** 页头左侧按钮；展开 / 还原沿用对话页的 [HubExpandButton]。 */
@Composable
internal fun FileManagerLeadingButton(leading: FileManagerLeading) {
    when (leading) {
        is FileManagerLeading.Expand -> HubExpandButton(expanded = false, onClick = leading.onExpand)
        is FileManagerLeading.Restore -> HubExpandButton(expanded = true, onClick = leading.onRestore)
        is FileManagerLeading.Close -> InfinityIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = stringResource(Res.string.fm_close),
            onClick = leading.onClose,
            modifier = Modifier.testTag(UiTags.FM_LEADING),
        )
        is FileManagerLeading.Leave -> InfinityIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(Res.string.fm_back),
            onClick = leading.onLeave,
            modifier = Modifier.testTag(UiTags.FM_LEADING),
        )
        FileManagerLeading.None -> Spacer(Modifier.width(InfinitySpacing.Small))
    }
}

@Composable
private fun FileBrowseBar(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier) {
    val host = actions.host
    if (host.settingsPage) {
        FileSettingsBrowseBar(state, actions, modifier)
        return
    }
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val hasLeading = host.leading != FileManagerLeading.None
    val desktopHeaderGitBranch = if (isDesktop && !inInspector) state.location?.gitLabel() else null
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (inInspector) Modifier
                        .padding(top = InspectorPanelTopGap)
                        .heightIn(min = InspectorPanelHeaderHeight)
                        .padding(
                            start = if (hasLeading) InfinitySpacing.XSmall else InfinitySpacing.ScreenHorizontal,
                            end = InfinitySpacing.XSmall,
                        )
                    else Modifier
                        .heightIn(min = HeaderMinHeight)
                        .padding(horizontal = InfinitySpacing.XSmall, vertical = InfinitySpacing.XSmall),
                )
                .testTag(UiTags.FM_HEADER),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!inInspector || hasLeading) {
                FileManagerLeadingButton(host.leading)
            }
            val badgeInMeta = shouldPlaceFolderBadgeInTitleMeta(
                badge = host.folderBadge,
                isInnerScreen = host.leading.isInnerScreen,
                inInspector = inInspector,
                hasHeaderActions = host.headerActions != null,
            )
            FileHeaderTitle(
                state = state,
                actions = actions,
                modifier = Modifier.weight(1f),
                inInspector = inInspector,
                badgeInMeta = badgeInMeta,
            )
            // 仅在外屏无额外宿主页头按钮且标签可点（如知识图谱短计数）时放横向短胶囊；其余收进标题下信息行，防止窄屏挤压重叠。
            val inlineBadge = host.folderBadge?.takeUnless { badgeInMeta }
            if (inlineBadge != null) {
                HostBadge(inlineBadge)
            }
            if (desktopHeaderGitBranch != null) {
                DesktopHeaderGitPill(
                    branch = desktopHeaderGitBranch,
                    changes = state.location?.gitChangeCount,
                    onOpenGit = host.onOpenGit,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            val currentLoc = state.location
            if (currentLoc?.capabilities?.supportsRootToggle == true) {
                LinuxRootToggleControl(
                    locationId = currentLoc.id,
                    onSelectLocation = { target -> actions.controller.openLocation(target, "/") },
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            host.headerActions?.invoke(this)
            InfinityIconButton(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(Res.string.fm_search),
                onClick = actions.controller::startSearch,
                modifier = Modifier.testTag(UiTags.FM_SEARCH),
            )
            if (host.workspaceTree && state.location != null && state.writable()) FileCreateButton(actions)
            var open by remember { mutableStateOf(false) }
            Box {
                InfinityIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.fm_more),
                    onClick = { open = true },
                    modifier = Modifier.testTag(UiTags.FM_MORE),
                )
                InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    FolderMoreMenu(state, actions) { open = false }
                }
            }
        }
        if (inInspector) {
            val chrome = LocalFrostedChromeMaterial.current
            HorizontalDivider(
                color = chrome?.edgeDivider?.let { it.copy(alpha = it.alpha * 0.7f) }
                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        }
    }
}

/**
 * 设置次级页形态的浏览页头（[FileManagerHostSpec.settingsPage]）：与设置子页同一顶栏，
 * 返回 · 当前文件夹名 · 搜索 · 新建 · 更多。子文件夹里返回先回上一级；右列根层且在根目录时不画返回。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileSettingsBrowseBar(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier) {
    val host = actions.host
    val controller = actions.controller
    val leave = (host.leading as? FileManagerLeading.Leave)?.onLeave
    val scheme = MaterialTheme.colorScheme
    TopAppBar(
        title = {
            AnimatedContent(
                targetState = host.title ?: state.currentFolderTitle(),
                transitionSpec = { InfinityMotion.fadeThrough() },
                label = "fm_settings_title",
            ) { text ->
                InfinityHeaderTitle(
                    text = text,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.fillMaxWidth().testTag(UiTags.FM_TITLE),
                )
            }
        },
        navigationIcon = {
            when {
                state.canGoUp -> InfinityBackButton(onClick = controller::goUp, modifier = Modifier.testTag(UiTags.FM_LEADING))
                leave != null && !LocalInfinitySettingsPaneRoot.current ->
                    InfinityBackButton(onClick = leave, modifier = Modifier.testTag(UiTags.FM_LEADING))
            }
        },
        actions = {
            InfinityIconButton(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(Res.string.fm_search),
                onClick = controller::startSearch,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.testTag(UiTags.FM_SEARCH),
            )
            if (state.location != null && state.writable()) FileCreateButton(actions)
            var open by remember { mutableStateOf(false) }
            Box {
                InfinityIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.fm_more),
                    onClick = { open = true },
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.testTag(UiTags.FM_MORE),
                )
                InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    FolderMoreMenu(state, actions) { open = false }
                }
            }
        },
        // 宿主页面已处理系统栏内边距。
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = scheme.onBackground,
            navigationIconContentColor = scheme.onSurfaceVariant,
            actionIconContentColor = scheme.onSurfaceVariant,
        ),
        modifier = modifier.testTag(UiTags.FM_HEADER),
    )
}

/**
 * 页头的 Git 副标题所指的分支：桌面端资料库宽顶栏使用独立右侧胶囊 [DesktopHeaderGitPill]，
 * 其余场景（移动端与桌面端检视器）统一并入 B 档双行轻页头，根目录不再额外重复展示 Git 状态条。
 */
@Composable
internal fun FileManagerUiState.gitHeaderBranch(
    host: FileManagerHostSpec,
    inInspector: Boolean = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector,
    isDesktop: Boolean = LocalPlatformCapabilities.current.isDesktop,
): String? {
    if (isDesktop && !inInspector) return null
    return location?.gitLabel()
}

/** 桌面端资料库宽顶栏右侧轻量化 Git 状态胶囊：Flat Precision 精密微边，可选点击打开 Git 面板。 */
@Composable
private fun DesktopHeaderGitPill(
    branch: String,
    changes: Int?,
    onOpenGit: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.72f)),
        modifier = modifier
            .height(28.dp)
            .clip(CircleShape)
            .then(
                if (onOpenGit != null) {
                    Modifier
                        .infinityPointerHand()
                        .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.fm_git_view), onClick = onOpenGit)
                } else {
                    Modifier
                },
            )
            .testTag(UiTags.FM_GIT_STRIP),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                Icons.Rounded.AccountTree,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = branch,
                style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp),
            )
            if (changes != null) {
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.outline,
                    maxLines = 1,
                    softWrap = false, // wrap-check: allow 桌面端资料库页头 Git 状态胶囊分隔符
                )
                Text(
                    text = if (changes > 0) {
                        pluralStringResource(Res.plurals.fm_git_changes, changes, changes)
                    } else {
                        stringResource(Res.string.fm_git_clean)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (changes > 0) domain.onWarningContainer else scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onOpenGit != null) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/** 非 Git 普通文件夹在检视器双行页头第二行展示的目录来源/属性标签。 */
internal fun plainFolderSubtitleResource(
    location: FileLocation,
    isDesktop: Boolean = false,
): StringResource = when (location.storageKind) {
    FileLocationStorageKind.EXTERNAL_MOUNT ->
        if (location.capabilities.writable) Res.string.fm_source_external_folder
        else Res.string.fm_source_external_folder_readonly
    FileLocationStorageKind.SFTP_REMOTE ->
        if (location.capabilities.writable) Res.string.fm_source_sftp_remote
        else Res.string.fm_source_sftp_remote_readonly
    FileLocationStorageKind.SHARED_STORAGE ->
        if (isDesktop) Res.string.desktop_storage_local_folder else Res.string.fm_source_shared_storage
    FileLocationStorageKind.APP_PROJECT -> Res.string.fm_source_project_workspace
    FileLocationStorageKind.RETAINED_SESSION -> Res.string.fm_source_retained_workspace
    FileLocationStorageKind.BRANCH_WORKTREE -> Res.string.fm_source_worktree
    FileLocationStorageKind.LINUX_HOME -> Res.string.fm_source_linux_home
    FileLocationStorageKind.USER_SKILLS -> Res.string.sheet_tool_user_skills
    FileLocationStorageKind.BUILTIN -> when (location.kind) {
        FileLocationKind.KNOWLEDGE_BASE -> Res.string.fm_source_storage
        else -> Res.string.fm_source_local_workspace
    }
}

/** B 档双行轻页头的 Git 元信息行：分支树图标 + 等宽分支名 + 改动计数（暖琥珀）或干净态 + 可选跳转箭头。 */
@Composable
private fun ExplorerGitMetaRow(branch: String, changes: Int?, showChevron: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            Icons.Rounded.AccountTree,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = branch,
            style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace),
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false, // wrap-check: allow 共享页头信息行固定单行横滑
        )
        if (changes != null) {
            Text(
                text = "·",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.outline,
                maxLines = 1,
                softWrap = false, // wrap-check: allow 共享页头信息行分隔符
            )
            Text(
                text = if (changes > 0) {
                    pluralStringResource(Res.plurals.fm_git_changes, changes, changes)
                } else {
                    stringResource(Res.string.fm_git_clean)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (changes > 0) domain.onWarningContainer else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false, // wrap-check: allow 共享页头信息行固定单行横滑
            )
        }
        if (showChevron) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/** 决定页头小标签是收进标题下方信息行，还是以横向短胶囊放在外屏操作区前。 */
internal fun shouldPlaceFolderBadgeInTitleMeta(
    badge: FileHeaderBadge?,
    isInnerScreen: Boolean,
    inInspector: Boolean,
    hasHeaderActions: Boolean,
): Boolean = badge != null && (isInnerScreen || inInspector || badge.onClick == null || hasHeaderActions)

/** 位置快切菜单去重：同时存在 Linux 主目录与根目录时仅保留「Linux」，根目录由页头 ~ | / 原地切换。 */
internal fun quickSwitchLocations(locations: List<FileLocation>): List<FileLocation> {
    val hasLinuxHome = locations.any { it.id == LINUX_HOME_LOCATION_ID }
    return if (hasLinuxHome) {
        locations.filterNot { it.id == LINUX_ROOT_LOCATION_ID }
    } else {
        locations
    }
}

/** 判断快切菜单项是否对应当前所在位置（浏览 Linux 根目录时同步高亮「Linux」）。 */
internal fun isQuickSwitchLocationSelected(
    candidateId: String,
    currentLocationId: String?,
): Boolean = candidateId == currentLocationId ||
    (candidateId == LINUX_HOME_LOCATION_ID && currentLocationId == LINUX_ROOT_LOCATION_ID)

@Composable
private fun FileHeaderTitle(
    state: FileManagerUiState,
    actions: FileManagerUiActions,
    modifier: Modifier,
    inInspector: Boolean = false,
    badgeInMeta: Boolean = false,
) {
    val host = actions.host
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val gitBranch = state.gitHeaderBranch(host, inInspector = inInspector, isDesktop = isDesktop)
    val onOpenGit = host.onOpenGit
    val hasGitHeader = gitBranch != null
    val title = if (inInspector || hasGitHeader) {
        host.title ?: state.location?.title?.takeIf { it.isNotBlank() } ?: state.currentFolderTitle()
    } else {
        host.title ?: state.currentFolderTitle()
    }
    val menuLocations = quickSwitchLocations(state.locations)
    val switchable = host.allowLocationSwitch && menuLocations.size > 1
    val locationTitle = state.location?.title.orEmpty()
    val freeBytes = state.location?.freeBytes
    val currentLocation = state.location
    val switchableRootInlineTitle = switchable && !hasGitHeader && title == locationTitle
    val plainInspectorSubtitle = if ((inInspector || switchableRootInlineTitle) && !hasGitHeader && currentLocation != null) {
        val sourceLabel = stringResource(
            plainFolderSubtitleResource(currentLocation, isDesktop = isDesktop),
        )
        when {
            sourceLabel != title -> sourceLabel
            freeBytes != null -> stringResource(Res.string.fm_free_space, formatFileSize(freeBytes))
            else -> stringResource(Res.string.fm_source_local_folder)
        }
    } else {
        null
    }
    val subtitle = when {
        plainInspectorSubtitle != null -> plainInspectorSubtitle
        switchable -> locationTitle
        state.path != "/" -> null
        freeBytes != null -> stringResource(Res.string.fm_free_space, formatFileSize(freeBytes))
        else -> null
    }
    var open by remember { mutableStateOf(false) }
    val inner = host.leading.isInnerScreen || inInspector || hasGitHeader || switchableRootInlineTitle
    val usePaneMetaTitle = inner || (badgeInMeta && !hasGitHeader)
    val badge = host.folderBadge?.takeIf { badgeInMeta && !hasGitHeader }
    val badgeClick = badge?.onClick
    // 标题保持整行热区，悬停和按压只改变内容明度，避免绘制贯穿整个页头的遮罩。
    val titlePress = remember { MutableInteractionSource() }
    val gitPress = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    Box(modifier) {
        if (switchable && hasGitHeader) {
            // 多位置 + Git 仓库：上行切位置，下行展示 Git（有 onOpenGit 时可点跳转），维持标准 B 档 56dp 高度与零卡片外观。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                    .padding(horizontal = if (inInspector) 0.dp else InfinitySpacing.Small),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 32.dp)
                        .clip(InfinityShapeTokens.Small)
                        .dimOnPress(titlePress).clickable(interactionSource = titlePress, indication = null, role = Role.Button, onClickLabel = stringResource(Res.string.fm_switch_location)) { open = true }
                        .testTag(UiTags.FM_TITLE),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .then(
                            if (onOpenGit != null) {
                                Modifier.dimOnPress(gitPress).clickable(interactionSource = gitPress, indication = null, role = Role.Button, onClickLabel = stringResource(Res.string.fm_git_view), onClick = onOpenGit)
                            } else {
                                Modifier
                            },
                        )
                        .testTag(UiTags.FM_GIT_STRIP),
                ) {
                    ExplorerGitMetaRow(gitBranch, state.location?.gitChangeCount, showChevron = onOpenGit != null)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                    .clip(InfinityShapeTokens.Chip)
                    .then(
                        when {
                            hasGitHeader && onOpenGit != null -> Modifier
                                .dimOnPress(gitPress).clickable(interactionSource = gitPress, indication = null, role = Role.Button, onClickLabel = stringResource(Res.string.fm_git_view), onClick = onOpenGit)
                                .testTag(UiTags.FM_GIT_STRIP)
                            hasGitHeader -> Modifier
                                .testTag(UiTags.FM_GIT_STRIP)
                            switchable -> Modifier
                                .dimOnPress(titlePress).clickable(interactionSource = titlePress, indication = null, role = Role.Button, onClickLabel = stringResource(Res.string.fm_switch_location)) { open = true }
                            badgeClick != null -> Modifier
                                .dimOnPress(titlePress).clickable(interactionSource = titlePress, indication = null, role = Role.Button, onClickLabel = badge.onClickLabel, onClick = badgeClick)
                            else -> Modifier
                        },
                    )
                    .padding(horizontal = if (inInspector) 0.dp else InfinitySpacing.Small)
                    .then(if (!hasGitHeader) Modifier.testTag(UiTags.FM_TITLE) else Modifier),
                verticalArrangement = Arrangement.Center,
            ) {
                if (usePaneMetaTitle) {
                    when {
                        hasGitHeader -> {
                            InfinityPaneHeaderTitle(
                                title = title,
                                modifier = Modifier.fillMaxWidth(),
                                meta = { ExplorerGitMetaRow(gitBranch, state.location?.gitChangeCount, showChevron = onOpenGit != null) },
                            )
                        }
                        switchable && (inInspector || switchableRootInlineTitle) -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    Icons.Rounded.ArrowDropDown,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            val secondaryLine = badge?.description ?: subtitle
                            if (secondaryLine != null) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = secondaryLine,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        else -> {
                            val metaText = badge?.description ?: subtitle
                            AnimatedContent(targetState = title to metaText, transitionSpec = { InfinityMotion.fadeThrough() }, label = "fm_title") { (text, meta) ->
                                val headerMeta: (@Composable RowScope.() -> Unit)? = if (meta != null) {
                                    {
                                        val badgeIcon = badge?.icon
                                        if (badgeIcon != null) {
                                            Icon(badgeIcon, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = meta,
                                            color = if (switchable) scheme.primary else scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false, // wrap-check: allow 共享页头信息行固定单行横滑
                                            modifier = Modifier.testTag(UiTags.FM_HOST_BADGE),
                                        )
                                        if (switchable) {
                                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                } else {
                                    null
                                }
                                InfinityPaneHeaderTitle(
                                    title = text,
                                    modifier = Modifier.fillMaxWidth(),
                                    meta = headerMeta,
                                )
                            }
                        }
                    }
                } else AnimatedContent(targetState = title, transitionSpec = { InfinityMotion.fadeThrough() }, label = "fm_title") { text ->
                    InfinityHeaderTitle(
                        text = text,
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (subtitle != null && !usePaneMetaTitle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (switchable) scheme.primary else scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (switchable) {
                            Icon(
                                Icons.Rounded.ArrowDropDown,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            InfinityMenuHeader(host.locationSwitchHeader ?: stringResource(Res.string.fm_locations_title))
            menuLocations.forEach { location ->
                val selected = isQuickSwitchLocationSelected(location.id, state.location?.id)
                InfinityMenuItem(
                    text = { Text(location.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(locationKindIcon(location.kind), contentDescription = null, modifier = Modifier.size(MenuIconSize)) },
                    selected = selected,
                    onClick = {
                        open = false
                        if (!selected) actions.controller.openLocation(location.id)
                    },
                    modifier = Modifier.testTag(UiTags.fmLocation(location.id)),
                )
            }
        }
    }
}

/** 宿主的页头小标签：图标 + 短文字，可点时是按钮；触控区不小于最小触控尺寸。 */
@Composable
private fun HostBadge(badge: FileHeaderBadge) {
    val onClick = badge.onClick
    val spec = if (onClick != null) {
        resolveInfinityButtonSpec(InfinityButtonVariant.Surface, enabled = true)
    } else {
        null
    }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .then(
                if (onClick != null) {
                    Modifier
                        .infinityPointerHand()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = badge.onClickLabel,
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) { contentDescription = badge.description }
            .testTag(UiTags.FM_HOST_BADGE),
        contentAlignment = Alignment.Center,
    ) {
        val pillModifier = if (spec != null) {
            Modifier
                .clip(InfinityShapeTokens.Large)
                .drawWithCache {
                    val bgBrush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
                    onDrawBehind { drawRect(brush = bgBrush) }
                }
                .obsidianTopGlint(spec.topGlint, cornerRadius = 16.dp, strokeWidth = spec.topGlintWidth)
                .then(
                    if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                        Modifier.border(spec.borderWidth, spec.borderColor, InfinityShapeTokens.Large)
                    } else {
                        Modifier
                    },
                )
                .pressFeedback(interaction, InfinityShapeTokens.Large)
        } else {
            Modifier
                .clip(InfinityShapeTokens.Large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        }
        Row(
            modifier = pillModifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val badgeIcon = badge.icon
            if (badgeIcon != null) {
                Icon(badgeIcon, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
            }
            Text(
                text = badge.text,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = spec?.content ?: MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** 页头“更多”：新建、导入、选择、视图、隐藏文件、固定、文件夹详情与宿主的文件夹动作。 */
@Composable
private fun ColumnScope.FolderMoreMenu(state: FileManagerUiState, actions: FileManagerUiActions, dismiss: () -> Unit) {
    val controller = actions.controller
    val writable = state.writable()
    // 设置次级页形态的新建在页头“＋”里，这里不再重复。
    if (writable && !actions.host.settingsPage) {
        MenuAction(Icons.Rounded.CreateNewFolder, Res.string.fm_new_folder, UiTags.FM_MENU_NEW_FOLDER) {
            dismiss()
            actions.openDialog(FileManagerDialog.NewFolder)
        }
        MenuAction(Icons.AutoMirrored.Rounded.NoteAdd, Res.string.fm_new_text_file, UiTags.FM_MENU_NEW_FILE) {
            dismiss()
            actions.openDialog(FileManagerDialog.NewTextFile)
        }
        val importAction = actions.importFromDevice
        if (importAction != null) {
            MenuAction(Icons.Rounded.UploadFile, Res.string.fm_import, UiTags.FM_MENU_IMPORT) {
                dismiss()
                importAction()
            }
        }
        InfinityMenuDivider()
    }
    if (state.canSelectEntries) InfinityMenuItem(
        text = { Text(stringResource(Res.string.fm_select)) },
        leadingIcon = { Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(MenuIconSize)) },
        enabled = state.items.isNotEmpty(),
        onClick = {
            dismiss()
            val first = state.items.firstOrNull { !it.isDirectory } ?: state.items.firstOrNull()
            if (first != null) controller.toggleSelection(first)
        },
        modifier = Modifier.testTag(UiTags.FM_MENU_SELECT),
    )
    val grid = state.viewMode == FileViewMode.GRID
    MenuAction(
        if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
        if (grid) Res.string.fm_view_list else Res.string.fm_view_grid,
        UiTags.FM_MENU_VIEW,
    ) {
        dismiss()
        controller.setViewMode(if (grid) FileViewMode.LIST else FileViewMode.GRID)
    }
    MenuAction(
        if (state.showHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
        if (state.showHidden) Res.string.fm_hide_hidden else Res.string.fm_show_hidden,
        UiTags.FM_MENU_HIDDEN,
    ) {
        dismiss()
        controller.toggleShowHidden()
    }
    InfinityMenuDivider()
    val showPinAction = shouldShowPinAction(actions.host.showPin, state)
    if (showPinAction) {
        MenuAction(Icons.Rounded.PushPin, if (state.pinned) Res.string.fm_unpin else Res.string.fm_pin, UiTags.FM_MENU_PIN) {
            dismiss()
            controller.togglePinCurrentFolder()
        }
    }
    val currentLoc = state.location
    val atRoot = state.path.trimEnd('/').isEmpty()
    if (currentLoc != null && currentLoc.id != "kb" && currentLoc.id != SESSIONS_LOCATION_ID &&
        currentLoc.capabilities.supportsArchiveToKnowledge
    ) {
        MenuAction(Icons.AutoMirrored.Rounded.LibraryBooks, Res.string.explorer_action_archive_kb, "fm_menu_archive_kb") {
            dismiss()
            controller.archiveCurrentFolderToKnowledge()
        }
    }
    if (atRoot && currentLoc != null && currentLoc.id != "kb" &&
        currentLoc.id != SESSIONS_LOCATION_ID && currentLoc.id != LINUX_ROOT_LOCATION_ID
    ) {
        MenuAction(Icons.Rounded.ContentCopy, Res.string.explorer_action_copy_root, "fm_menu_copy_root") {
            dismiss()
            controller.openRootTransferPicker(FileTransferMode.COPY)
        }
        if (currentLoc.storageKind == FileLocationStorageKind.APP_PROJECT ||
            currentLoc.storageKind == FileLocationStorageKind.RETAINED_SESSION
        ) {
            MenuAction(Icons.AutoMirrored.Rounded.DriveFileMove, Res.string.explorer_action_move_root, "fm_menu_move_root") {
                dismiss()
                controller.openRootTransferPicker(FileTransferMode.MOVE)
            }
        }
    }
    MenuAction(Icons.Rounded.Info, Res.string.fm_folder_details, UiTags.FM_MENU_FOLDER_DETAILS) {
        dismiss()
        actions.openDialog(FileManagerDialog.FolderDetails)
    }
    val locationId = state.location?.id
    if (locationId != null) {
        var destructiveSeparated = false
        actions.host.folderActions.forEach { action ->
            if (action.destructive && !destructiveSeparated) {
                InfinityMenuDivider()
                destructiveSeparated = true
            }
            InfinityMenuItem(
                text = { Text(action.label) },
                leadingIcon = { Icon(action.icon, contentDescription = null, modifier = Modifier.size(MenuIconSize)) },
                destructive = action.destructive,
                onClick = {
                    dismiss()
                    action.onInvoke(locationId, state.path)
                },
                modifier = Modifier.testTag(UiTags.fmHostAction(action.id)),
            )
        }
    }
}

/** 支持固定任意合法位置的根目录与子目录（排除「会话空间」汇总根，但保留已有旧固定用于取消固定）。 */
internal fun shouldShowPinAction(hostShowPin: Boolean, state: FileManagerUiState): Boolean {
    if (!hostShowPin) return false
    if (state.pinned) return true
    val locationId = state.location?.id ?: return false
    val isRoot = state.path.trimEnd('/').isEmpty()
    return !isRoot || locationId != SESSIONS_LOCATION_ID
}

@Composable
internal fun MenuAction(
    icon: ImageVector,
    label: StringResource,
    tag: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    InfinityMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(MenuIconSize)) },
        enabled = enabled,
        destructive = destructive,
        onClick = onClick,
        modifier = Modifier.testTag(tag),
    )
}

/** 行尾 ⋮ 与预览页 ⋮ 共用的条目菜单。 */
@Composable
internal fun ColumnScope.FileItemMenu(item: FileItem, state: FileManagerUiState, actions: FileManagerUiActions, dismiss: () -> Unit) {
    val controller = actions.controller
    val writable = state.writable()
    // 会话工作区汇总根的条目是整个会话目录：只能打开或看详情，复制、移动与宿主动作都不适用。
    val sessionEntry = state.location?.id == SESSIONS_LOCATION_ID
    InfinityMenuHeader(item.name)
    if (item.isDirectory) {
        MenuAction(Icons.Rounded.FolderOpen, Res.string.fm_open, UiTags.FM_ITEM_OPEN) {
            dismiss()
            controller.open(item)
        }
    } else {
        MenuAction(Icons.AutoMirrored.Rounded.OpenInNew, Res.string.fm_open_with, UiTags.FM_ITEM_OPEN) {
            dismiss()
            actions.openWith(item)
        }
    }
    if (writable) {
        MenuAction(Icons.Rounded.DriveFileRenameOutline, Res.string.fm_rename, UiTags.FM_ITEM_RENAME) {
            dismiss()
            actions.openDialog(FileManagerDialog.Rename(item))
        }
    }
    if (!sessionEntry) {
        MenuAction(Icons.Rounded.ContentCopy, Res.string.fm_copy_to, UiTags.FM_ITEM_COPY) {
            dismiss()
            controller.openTargetPicker(FileTransferMode.COPY, listOf(item))
        }
    }
    if (writable) {
        MenuAction(Icons.AutoMirrored.Rounded.DriveFileMove, Res.string.fm_move_to, UiTags.FM_ITEM_MOVE) {
            dismiss()
            controller.openTargetPicker(FileTransferMode.MOVE, listOf(item))
        }
    }
    if (!sessionEntry && state.location?.capabilities?.supportsArchiveToKnowledge == true && state.location.id != "kb") {
        MenuAction(Icons.AutoMirrored.Rounded.LibraryBooks, Res.string.explorer_action_archive_kb, "fm_item_archive_kb") {
            dismiss()
            controller.archiveToKnowledge(listOf(item))
        }
    }
    if (!item.isDirectory) {
        MenuAction(Icons.Rounded.Share, Res.string.fm_share, UiTags.FM_ITEM_SHARE) {
            dismiss()
            actions.share(listOf(item))
        }
    }
    if (!sessionEntry) actions.host.actionsFor(listOf(item)).forEach { action ->
        InfinityMenuItem(
            text = { Text(action.label) },
            leadingIcon = { Icon(action.icon, contentDescription = null, modifier = Modifier.size(MenuIconSize)) },
            onClick = {
                dismiss()
                action.onInvoke(listOf(item))
            },
            modifier = Modifier.testTag(UiTags.fmHostAction(action.id)),
        )
    }
    if (item.isZip() && writable && state.location?.capabilities?.archive != false) {
        MenuAction(Icons.Rounded.FolderZip, Res.string.fm_extract, UiTags.FM_ITEM_EXTRACT) {
            dismiss()
            controller.extract(item)
        }
    }
    MenuAction(Icons.Rounded.Info, Res.string.fm_details, UiTags.FM_ITEM_DETAILS) {
        dismiss()
        actions.openDialog(FileManagerDialog.Details(listOf(item)))
    }
    if (state.deletable()) {
        InfinityMenuDivider()
        MenuAction(Icons.Rounded.DeleteOutline, Res.string.fm_delete, UiTags.FM_ITEM_DELETE, destructive = true) {
            dismiss()
            actions.openDialog(FileManagerDialog.Delete(listOf(item), fromSelection = false))
        }
    }
}

/** 按可用宽度收纳次要动作，窄栏仍能读到已选数量，所有操作沿用同一权限和回调。 */
@Composable
private fun FileSelectionBar(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier) {
    val controller = actions.controller
    val selected = remember(state.items, state.selection) { state.selectedItems() }
    val scheme = MaterialTheme.colorScheme
    val count = state.selection.size
    val canShare = selected.any { !it.isDirectory }
    val share: () -> Unit = { actions.share(selected.filterNot { it.isDirectory }) }
    val move = { controller.openTargetPicker(FileTransferMode.MOVE) }
    val copy = { controller.openTargetPicker(FileTransferMode.COPY) }
    BoxWithConstraints(
        modifier.fillMaxWidth().padding(8.dp)
            .floatingBatchSurface()
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .padding(horizontal = InfinitySpacing.XSmall)
            .testTag(UiTags.FM_SELECTION_BAR),
        contentAlignment = Alignment.CenterStart,
    ) {
        // 关闭、更多和删除保留固定热区，剩余宽度优先给复制和移动。
        val reserved = if (state.deletable()) 3 else 2
        val labelWidth = 86.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val available = maxWidth - labelWidth - InfinitySpacing.MinimumTouchTarget * reserved
        val showCopy = available >= InfinitySpacing.MinimumTouchTarget
        val showMove = state.writable() && available >= InfinitySpacing.MinimumTouchTarget * 2
        val showShare = available >= InfinitySpacing.MinimumTouchTarget * (if (state.writable()) 3 else 2)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            InfinityIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(Res.string.fm_selection_close),
                onClick = controller::clearSelection,
                size = InfinityIconButtonSize.Compact,
                modifier = Modifier.testTag(UiTags.FM_SELECTION_CLOSE),
            )
            InfinityScrollingLine(
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                fadeWidth = 10.dp,
            ) {
                Text(
                    text = pluralStringResource(Res.plurals.fm_selected_count, count, count),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (showCopy) {
                InfinityIconButton(
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(Res.string.fm_copy_to),
                    onClick = copy,
                    size = InfinityIconButtonSize.Compact,
                    modifier = Modifier.testTag(UiTags.FM_SELECTION_COPY),
                )
            }
            if (showMove) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                    contentDescription = stringResource(Res.string.fm_move_to),
                    onClick = move,
                    size = InfinityIconButtonSize.Compact,
                    modifier = Modifier.testTag(UiTags.FM_SELECTION_MOVE),
                )
            }
            if (showShare) {
                InfinityIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = stringResource(Res.string.fm_share),
                    onClick = share,
                    enabled = canShare,
                    size = InfinityIconButtonSize.Compact,
                    modifier = Modifier.testTag(UiTags.FM_SELECTION_SHARE),
                )
            }
            if (state.deletable()) {
                InfinityIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(Res.string.fm_delete),
                    onClick = { actions.openDialog(FileManagerDialog.Delete(selected, fromSelection = true)) },
                    tint = scheme.error,
                    size = InfinityIconButtonSize.Compact,
                    modifier = Modifier.testTag(UiTags.FM_SELECTION_DELETE),
                )
            }
            var open by remember { mutableStateOf(false) }
            Box {
                InfinityIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.fm_more),
                    onClick = { open = true },
                    size = InfinityIconButtonSize.Compact,
                    modifier = Modifier.testTag(UiTags.FM_SELECTION_MORE),
                )
                InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    if (!showCopy) {
                        MenuAction(Icons.Rounded.ContentCopy, Res.string.fm_copy_to, UiTags.FM_SELECTION_COPY) {
                            open = false
                            copy()
                        }
                    }
                    if (!showMove && state.writable()) {
                        MenuAction(Icons.AutoMirrored.Rounded.DriveFileMove, Res.string.fm_move_to, UiTags.FM_SELECTION_MOVE) {
                            open = false
                            move()
                        }
                    }
                    if (!showShare) {
                        MenuAction(Icons.Rounded.Share, Res.string.fm_share, UiTags.FM_SELECTION_SHARE, enabled = canShare) {
                            open = false
                            share()
                        }
                        InfinityMenuDivider()
                    }
                    SelectionMoreMenu(state, selected, actions) { open = false }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SelectionMoreMenu(
    state: FileManagerUiState,
    selected: List<FileItem>,
    actions: FileManagerUiActions,
    dismiss: () -> Unit,
) {
    val controller = actions.controller
    val writable = state.writable()
    MenuAction(Icons.Rounded.SelectAll, Res.string.fm_select_all, UiTags.FM_SELECTION_ALL) {
        dismiss()
        controller.selectAll()
    }
    if (writable) {
        MenuAction(Icons.Rounded.DriveFileRenameOutline, Res.string.fm_rename, UiTags.FM_ITEM_RENAME, enabled = selected.size == 1) {
            dismiss()
            selected.singleOrNull()?.let { actions.openDialog(FileManagerDialog.Rename(it)) }
        }
        if (state.location?.capabilities?.archive != false) {
            MenuAction(Icons.Rounded.FolderZip, Res.string.fm_compress, UiTags.FM_SELECTION_COMPRESS) {
                dismiss()
                actions.openDialog(FileManagerDialog.Compress(selected, fromSelection = true))
            }
        }
    }
    if (state.location?.capabilities?.supportsArchiveToKnowledge == true && state.location.id != "kb") {
        MenuAction(Icons.AutoMirrored.Rounded.LibraryBooks, Res.string.explorer_action_archive_kb, "fm_selection_archive_kb") {
            dismiss()
            controller.archiveToKnowledge(selected)
        }
    }
    actions.host.actionsFor(selected).forEach { action ->
        InfinityMenuItem(
            text = { Text(action.label) },
            leadingIcon = { Icon(action.icon, contentDescription = null, modifier = Modifier.size(MenuIconSize)) },
            onClick = {
                dismiss()
                action.onInvoke(selected)
            },
            modifier = Modifier.testTag(UiTags.fmHostAction(action.id)),
        )
    }
    MenuAction(Icons.Rounded.Info, Res.string.fm_details, UiTags.FM_ITEM_DETAILS) {
        dismiss()
        actions.openDialog(FileManagerDialog.Details(selected))
    }
}

/** 搜索页头：返回 + 自动聚焦的输入框，下方是范围、类型与修改时间筛选。 */
@Composable
private fun FileSearchBar(state: FileManagerUiState, search: FileSearchState, actions: FileManagerUiActions, modifier: Modifier) {
    val controller = actions.controller
    var text by rememberSaveable { mutableStateOf(search.text) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Column(modifier.fillMaxWidth().testTag(UiTags.FM_SEARCH_BAR)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HeaderMinHeight)
                .padding(horizontal = InfinitySpacing.XSmall, vertical = InfinitySpacing.XSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(Res.string.fm_search_close),
                onClick = controller::closeSearch,
                modifier = Modifier.testTag(UiTags.FM_SEARCH_CLOSE),
            )
            Surface(
                shape = InfinityShapeTokens.XLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).padding(end = InfinitySpacing.XSmall),
            ) {
                Row(
                    modifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).padding(start = InfinitySpacing.Medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(InfinitySpacing.Small))
                    val placeholder = stringResource(Res.string.fm_search_placeholder, state.location?.title.orEmpty())
                    BasicTextField(
                        value = text,
                        onValueChange = { value ->
                            text = value
                            controller.updateSearch { it.copy(text = value) }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface).forInput(),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .testTag(UiTags.FM_SEARCH_FIELD),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (text.isEmpty()) {
                                    Text(
                                        text = placeholder,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Box(
                        modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = text.isNotEmpty(),
                            enter = fadeIn(tween(InfinityMotion.DurationShort)),
                            exit = fadeOut(tween(InfinityMotion.DurationShort)),
                        ) {
                            InfinityIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.fm_search_clear),
                                onClick = {
                                    text = ""
                                    controller.updateSearch { it.copy(text = "") }
                                },
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = state.search != null,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            FileSearchFilters(search, actions)
        }
    }
}

/** 修改时间筛选档位：不限、24 小时内、7 天内、30 天内。 */
private val ModifiedBuckets = listOf(
    Res.string.fm_modified_any to null,
    Res.string.fm_modified_day to 1,
    Res.string.fm_modified_week to 7,
    Res.string.fm_modified_month to 30,
)

@Composable
private fun FileSearchFilters(search: FileSearchState, actions: FileManagerUiActions) {
    val controller = actions.controller
    var scopeOpen by remember { mutableStateOf(false) }
    var typeOpen by remember { mutableStateOf(false) }
    var timeOpen by remember { mutableStateOf(false) }
    var bucket by rememberSaveable { mutableIntStateOf(0) }
    val activeBucket = if (search.modifiedAfter == null) 0 else bucket.coerceIn(1, ModifiedBuckets.lastIndex)
    // 范围、类型、修改时间各是一个下拉标签，单行排列，放不下时整行横向滚动。
    InfinityTagScrollRow(
        modifier = Modifier.padding(horizontal = InfinitySpacing.Small).sequenceFilterSurface(),
        spacing = InfinitySpacing.Small,
        contentPadding = PaddingValues(horizontal = InfinitySpacing.Small),
    ) {
        Box {
            InfinityFilterChip(
                selected = search.withinCurrentFolder,
                onClick = { scopeOpen = true },
                label = {
                    Text(
                        stringResource(if (search.withinCurrentFolder) Res.string.fm_search_scope_folder else Res.string.fm_search_scope_location),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag(UiTags.FM_SEARCH_SCOPE),
            )
            InfinityDropdownMenu(expanded = scopeOpen, onDismissRequest = { scopeOpen = false }) {
                listOf(
                    Triple(false, Res.string.fm_search_scope_location, UiTags.FM_SEARCH_SCOPE_ALL),
                    Triple(true, Res.string.fm_search_scope_folder, UiTags.FM_SEARCH_SCOPE_FOLDER),
                ).forEach { (withinFolder, label, tag) ->
                    InfinityMenuItem(
                        text = { Text(stringResource(label)) },
                        selected = search.withinCurrentFolder == withinFolder,
                        onClick = {
                            scopeOpen = false
                            controller.updateSearch { it.copy(withinCurrentFolder = withinFolder) }
                        },
                        modifier = Modifier.testTag(tag),
                    )
                }
            }
        }
        Box {
            InfinityFilterChip(
                selected = search.types.isNotEmpty(),
                onClick = { typeOpen = true },
                label = {
                    Text(
                        text = if (search.types.isEmpty()) {
                            stringResource(Res.string.fm_search_type)
                        } else {
                            stringResource(Res.string.fm_search_type_count, search.types.size)
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag(UiTags.FM_SEARCH_TYPE),
            )
            InfinityDropdownMenu(expanded = typeOpen, onDismissRequest = { typeOpen = false }) {
                FileTypeFilter.entries.forEach { filter ->
                    InfinityMenuItem(
                        text = { Text(stringResource(typeFilterLabelResource(filter))) },
                        selected = filter in search.types,
                        onClick = {
                            controller.updateSearch {
                                it.copy(types = if (filter in it.types) it.types - filter else it.types + filter)
                            }
                        },
                    )
                }
                if (search.types.isNotEmpty()) {
                    InfinityMenuDivider()
                    InfinityMenuItem(
                        text = { Text(stringResource(Res.string.fm_search_type_clear)) },
                        onClick = {
                            typeOpen = false
                            controller.updateSearch { it.copy(types = emptySet()) }
                        },
                    )
                }
            }
        }
        Box {
            InfinityFilterChip(
                selected = activeBucket != 0,
                onClick = { timeOpen = true },
                label = {
                    Text(
                        text = stringResource(if (activeBucket == 0) Res.string.fm_search_modified else ModifiedBuckets[activeBucket].first),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag(UiTags.FM_SEARCH_MODIFIED),
            )
            InfinityDropdownMenu(expanded = timeOpen, onDismissRequest = { timeOpen = false }) {
                ModifiedBuckets.forEachIndexed { index, (label, days) ->
                    InfinityMenuItem(
                        text = { Text(stringResource(label)) },
                        selected = index == activeBucket,
                        onClick = {
                            timeOpen = false
                            bucket = index
                            val after = days?.let { System.currentTimeMillis() - it * DayMillis }
                            controller.updateSearch { it.copy(modifiedAfter = after) }
                        },
                    )
                }
            }
        }
    }
}

private const val DayMillis = 24L * 60 * 60 * 1000

internal fun FileManagerUiState.writable(): Boolean = location?.capabilities?.writable ?: true

/** 只有可写且支持删除的位置才提供删除操作。 */
internal fun FileManagerUiState.deletable(): Boolean =
    writable() && (location?.capabilities?.deletable ?: true)

internal fun FileManagerUiState.selectedItems(): List<FileItem> = items.filter { it.ref.path in selection }
