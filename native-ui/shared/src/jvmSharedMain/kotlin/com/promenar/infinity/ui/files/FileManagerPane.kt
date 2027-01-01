@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.files

import com.promenar.infinity.ui.common.sequenceFilterSurface
import com.promenar.infinity.ui.common.FilterActionDivider
import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.dragdrop.classifyDesktopLibraryDrop
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_drop_library_imported
import com.promenar.infinity.resources.desktop_drop_library_hint
import com.promenar.infinity.resources.desktop_drop_library_title
import com.promenar.infinity.resources.desktop_drop_library_truncated
import com.promenar.infinity.resources.desktop_drop_notice_unsupported
import com.promenar.infinity.resources.desktop_drop_pill_files
import com.promenar.infinity.resources.desktop_drop_pill_folders
import com.promenar.infinity.resources.fm_clipboard_empty
import com.promenar.infinity.resources.fm_empty_folder
import com.promenar.infinity.resources.fm_empty_sessions
import com.promenar.infinity.resources.fm_fab
import com.promenar.infinity.resources.fm_file_count
import com.promenar.infinity.resources.fm_folder_count
import com.promenar.infinity.resources.fm_import
import com.promenar.infinity.resources.fm_import_short
import com.promenar.infinity.resources.fm_kind_share
import com.promenar.infinity.resources.fm_location_unavailable
import com.promenar.infinity.resources.fm_new_file
import com.promenar.infinity.resources.fm_new_folder
import com.promenar.infinity.resources.fm_no_app
import com.promenar.infinity.resources.fm_notice_failed
import com.promenar.infinity.resources.fm_open_with
import com.promenar.infinity.resources.fm_paste_as_file
import com.promenar.infinity.resources.fm_paste_default_name
import com.promenar.infinity.resources.fm_retry
import com.promenar.infinity.resources.fm_search_empty
import com.promenar.infinity.resources.fm_search_hint
import com.promenar.infinity.resources.fm_share
import com.promenar.infinity.resources.fm_share_failed
import androidx.compose.material.icons.rounded.Refresh
import com.promenar.infinity.resources.fm_search_close
import com.promenar.infinity.resources.shared_loading
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityPageState
import com.promenar.infinity.ui.common.PageStateKind
import com.promenar.infinity.ui.common.PageStateScene
import com.promenar.infinity.ui.theme.rememberLastNonNull
import com.promenar.infinity.ui.common.FolderStatusMessage
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFloatingActionButton
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.DesktopDropOverlay
import com.promenar.infinity.ui.common.DesktopDropOverlayPill
import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.RegisterDesktopDropTarget
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.files.state.FileManagerController
import com.promenar.infinity.ui.files.state.FileManagerNotice
import com.promenar.infinity.ui.files.state.FileManagerUiState
import com.promenar.infinity.ui.files.state.FileSearchState
import com.promenar.infinity.ui.files.state.FileViewMode
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.hierarchicalTransition
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * 全站统一资源管理器。组件只看自身宽度：小于 560dp 单列（点文件在组件内推入预览页），
 * 不小于 560dp 双栏（左列表、右预览）。会话宿主可在列表中展开目录。
 * 状态与动作全部经 FileManagerController，本文件只持有菜单、对话框与 Snackbar 等纯界面状态。
 */

/** 双栏布局的最小组件宽度。 */
val FileManagerDualPaneMinWidth = 560.dp
private val ListMinWidth = 280.dp
private val ListMaxWidth = 340.dp
private const val ListWidthFraction = 0.44f
private val FabClearance = 96.dp

/** 列表底部留白：有悬浮按钮时让出它的位置，设置次级页形态没有悬浮按钮。 */
private fun FileManagerHostSpec.listBottomPadding() = if (settingsPage || workspaceTree) InfinitySpacing.XLarge else FabClearance

/** 组件内部各部件共用的动作入口：控制器、宿主声明与平台系统动作。 */
@Stable
internal class FileManagerUiActions(
    val controller: FileManagerController,
    val host: FileManagerHostSpec,
    val tree: WorkspaceTreeState?,
    val selectTreeChild: (FileItem) -> Unit,
    val openDialog: (FileManagerDialog) -> Unit,
    val openWith: (FileItem) -> Unit,
    val share: (List<FileItem>) -> Unit,
    val importFromDevice: (() -> Unit)?,
    val pasteClipboard: () -> Unit,
)

/**
 * 资源管理器组件。宿主只提供 [controller] 与 [host]，组件按自身宽度在单列与双栏之间切换。
 *
 * ```
 * FileManagerPane(
 *     controller = viewModel.files,
 *     host = FileManagerHostSpec(
 *         leading = FileManagerLeading.Expand(onExpand = state::toggleLibraryExpanded),
 *         hostActions = listOf(addToLibraryAction),
 *         showPin = true,
 *     ),
 * )
 * ```
 */
@Composable
fun FileManagerPane(
    controller: FileManagerController,
    host: FileManagerHostSpec,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val noticeController = LocalInfinityNoticeController.current
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<FileManagerDialog?>(null) }
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    var desktopDropPreview by remember { mutableStateOf<DesktopDropPreview?>(null) }

    val showNotice: (String, InfinityNoticeSeverity) -> Unit = remember(noticeController, scope, snackbar) {
        { text, severity ->
            if (noticeController != null) {
                noticeController.show(severity, text, source = InfinityNoticeSource.FILES)
            } else {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(text)
                }
            }
        }
    }

    val platformBridge = rememberFileManagerPlatformBridge(onImportUris = controller::importUris)

    val tree = if (host.workspaceTree) remember(controller, state.location?.id, state.path) { WorkspaceTreeState() } else null
    val actions = remember(controller, host, platformBridge, showNotice, scope, tree) {
        suspend fun uriOf(item: FileItem): String? = try {
            controller.shareUri(item)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: FileOpException) {
            showNotice(
                getString(
                    Res.string.fm_notice_failed,
                    getString(Res.string.fm_kind_share),
                    getString(opCodeReasonResource(failure.code)),
                ),
                InfinityNoticeSeverity.ERROR,
            )
            null
        } catch (_: Exception) {
            showNotice(getString(Res.string.fm_share_failed), InfinityNoticeSeverity.ERROR)
            null
        }
        FileManagerUiActions(
            controller = controller,
            host = host,
            tree = tree,
            selectTreeChild = { item -> scope.launch { controller.selectTreeItem(item) } },
            openDialog = { dialog = it },
            openWith = { item ->
                scope.launch {
                    val uri = uriOf(item) ?: return@launch
                    val opened = platformBridge.openWith(uri, item.mimeType, getString(Res.string.fm_open_with))
                    if (!opened) {
                        showNotice(getString(Res.string.fm_no_app), InfinityNoticeSeverity.WARNING)
                    }
                }
            },
            share = { items ->
                scope.launch {
                    val uris = buildList {
                        for (item in items) {
                            if (!item.isDirectory) {
                                val uri = uriOf(item)
                                if (uri != null) add(uri to item.mimeType)
                            }
                        }
                    }
                    if (uris.isNotEmpty() && !platformBridge.share(uris, getString(Res.string.fm_share))) {
                        showNotice(getString(Res.string.fm_no_app), InfinityNoticeSeverity.WARNING)
                    }
                }
            },
            importFromDevice = platformBridge.importFromDevice,
            pasteClipboard = {
                scope.launch {
                    val text = platformBridge.readClipboardText()
                    if (text.isNullOrBlank()) {
                        showNotice(getString(Res.string.fm_clipboard_empty), InfinityNoticeSeverity.INFO)
                    } else {
                        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT))
                        dialog = FileManagerDialog.PasteAsFile(text, getString(Res.string.fm_paste_default_name, stamp))
                    }
                }
            },
        )
    }

    val notice = state.notice
    LaunchedEffect(notice, showNotice) {
        if (notice != null) {
            val text = fileNoticeText(notice)
            val severity = when (notice) {
                is FileManagerNotice.Done -> InfinityNoticeSeverity.SUCCESS
                is FileManagerNotice.Failed -> if (notice.total > 1 && notice.failedCount < notice.total) {
                    InfinityNoticeSeverity.WARNING
                } else {
                    InfinityNoticeSeverity.ERROR
                }
            }
            controller.consumeNotice()
            showNotice(text, severity)
        }
    }

    RegisterDesktopDropTarget(
        enabled = !inInspector &&
            state.location?.capabilities?.writable == true &&
            state.targetPicker == null &&
            dialog == null,
        priority = 10,
        onDragChanged = { desktopDropPreview = it },
        onDrop = { droppedFiles ->
            scope.launch {
                val plan = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    classifyDesktopLibraryDrop(droppedFiles)
                }
                if (plan.importableFiles.isEmpty()) {
                    showNotice(getString(Res.string.desktop_drop_notice_unsupported), InfinityNoticeSeverity.WARNING)
                    return@launch
                }
                controller.importUris(plan.importableFiles.map { it.toURI().toString() })
                if (plan.truncatedCount > 0) {
                    showNotice(
                        getString(Res.string.desktop_drop_library_truncated, plan.importableFiles.size, plan.truncatedCount),
                        InfinityNoticeSeverity.WARNING,
                    )
                } else {
                    showNotice(
                        getString(Res.string.desktop_drop_library_imported, plan.importableFiles.size),
                        InfinityNoticeSeverity.SUCCESS,
                    )
                }
            }
            true
        },
    )

    BoxWithConstraints(modifier.fillMaxSize().testTag(UiTags.FM_ROOT)) {
        val dual = !inInspector && maxWidth >= FileManagerDualPaneMinWidth
        val compactPreview = !dual && state.compactPreviewItem() != null

        BackHandler(
            enabled = state.targetPicker == null &&
                (state.selecting || state.search != null || compactPreview || (host.backNavigatesUp && state.canGoUp)),
        ) {
            when {
                state.selecting -> controller.clearSelection()
                state.search != null -> controller.closeSearch()
                compactPreview -> controller.closePreview()
                else -> controller.goUp()
            }
        }

        when {
            // 退出中的一页保留自己的状态快照：关闭预览时预览页不会先变成加载态，打开预览时列表也不会被清空。
            !dual -> AnimatedContent(
                targetState = state,
                contentKey = { it.compactPreviewItem() != null },
                transitionSpec = { hierarchicalTransition { if (it.compactPreviewItem() != null) 1 else 0 } },
                modifier = Modifier.fillMaxSize(),
                label = "fm_compact_preview",
            ) { page ->
                val item = page.compactPreviewItem()
                if (item != null) {
                    FileCompactPreviewPage(item, page, actions, Modifier.fillMaxSize())
                } else {
                    Column(Modifier.fillMaxSize()) {
                        FileManagerTopBar(page, actions)
                        FileListColumn(page, actions, Modifier.fillMaxWidth().weight(1f))
                    }
                }
            }
            else -> {
                val listWidth = (maxWidth * ListWidthFraction).coerceIn(ListMinWidth, ListMaxWidth)
                Column(Modifier.fillMaxSize()) {
                    FileManagerTopBar(state, actions)
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        FileListColumn(state, actions, Modifier.width(listWidth).fillMaxHeight())
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        FilePreviewPane(state, actions, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }

        if (noticeController == null) {
            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Large),
            )
        }

        val folderLabel = state.crumbs.lastOrNull()?.title?.takeIf { it.isNotBlank() }
            ?: state.location?.title.orEmpty()
        val libraryPreviewFiles = desktopDropPreview?.files.orEmpty()
        val previewDirCount = libraryPreviewFiles.count { it.isDirectory }
        val previewFileCount = libraryPreviewFiles.size - previewDirCount
        val libraryDropPills = buildList {
            if (previewFileCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.Description, stringResource(Res.string.desktop_drop_pill_files, previewFileCount), accent = true))
            }
            if (previewDirCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.Folder, stringResource(Res.string.desktop_drop_pill_folders, previewDirCount)))
            }
        }
        DesktopDropOverlay(
            visible = desktopDropPreview != null,
            icon = Icons.Rounded.UploadFile,
            title = stringResource(Res.string.desktop_drop_library_title, folderLabel),
            subtitle = stringResource(Res.string.desktop_drop_library_hint),
            pills = libraryDropPills,
        )
    }

    val targetPicker = state.targetPicker
    if (targetPicker != null) {
        FileTargetPickerSheet(targetPicker, state.locations, actions)
    }
    FileManagerDialogHost(dialog, state, actions, onDismiss = { dialog = null })
}

/** 列表列：根目录计数 / 子目录面包屑 + 排序、列表或网格，右下角 ＋。 */
@Composable
private fun FileListColumn(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier) {
    val controller = actions.controller
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val showDesktopLocationTabs = isDesktop && inInspector && state.search == null && state.locations.size > 1
    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = showDesktopLocationTabs,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                DesktopLocationTabBar(
                    locations = state.locations,
                    activeLocationId = state.location?.id,
                    onSelectLocation = { locationId -> controller.openLocation(locationId, "/") },
                    onCollapseAll = null,
                )
            }
            AnimatedVisibility(
                visible = state.search == null,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.Small)
                        .sequenceFilterSurface()
                        .padding(start = InfinitySpacing.XSmall, end = InfinitySpacing.XSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.path == "/") {
                        FolderCountLine(state, Modifier.weight(1f))
                    } else {
                        FileBreadcrumbs(crumbs = state.fullCrumbs(), onGo = controller::goTo, modifier = Modifier.weight(1f))
                    }
                    FilterActionDivider()
                    FileSortButton(
                        sort = state.sort,
                        onKey = controller::setSortKey,
                        onToggleDirection = controller::toggleSortDirection,
                        onToggleFoldersFirst = controller::toggleFoldersFirst,
                    )
                }
            }
            AnimatedContent(
                targetState = rememberSettledListing(state),
                contentKey = { it.listingKey() },
                transitionSpec = {
                    if (initialState.search != null || targetState.search != null ||
                        !sameHierarchy(initialState, targetState)
                    ) {
                        InfinityMotion.fadeThrough()
                    } else {
                        hierarchicalTransition { it.crumbs.size }
                    }
                },
                // 共享轴只滑动一小段，裁在列表区内，双栏时不压到分隔线与预览。
                modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds(),
                label = "fm_folder",
            ) { page ->
                FileListBody(page, actions, Modifier.fillMaxSize())
            }
        }
        AnimatedVisibility(
            visible = !actions.host.settingsPage && !actions.host.workspaceTree && !state.selecting && state.search == null && state.location != null && state.writable(),
            enter = scaleIn(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate), initialScale = 0.8f) +
                fadeIn(tween(InfinityMotion.DurationMedium)),
            exit = scaleOut(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate), targetScale = 0.8f) +
                fadeOut(tween(InfinityMotion.DurationShort)),
            modifier = Modifier.align(Alignment.BottomEnd).padding(InfinitySpacing.Large),
        ) {
            FileManagerFab(actions, Modifier)
        }
    }
}

/** 根目录信息行：标题已是位置名，根目录改用文件夹与文件计数，避免重复位置名；首次读取时留空。 */
@Composable
private fun FolderCountLine(state: FileManagerUiState, modifier: Modifier) {
    Box(modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).padding(start = 4.dp), contentAlignment = Alignment.CenterStart) {
        if (state.location != null && !(state.loading && state.items.isEmpty())) {
            val folders = state.items.count { it.isDirectory }
            val files = state.items.size - folders
            InfinityMetaLine(
                segments = listOf(
                    pluralStringResource(Res.plurals.fm_folder_count, folders, folders),
                    pluralStringResource(Res.plurals.fm_file_count, files, files),
                ),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.testTag(UiTags.FM_FOLDER_COUNT),
            )
        }
    }
}

@Composable
private fun FileListBody(
    state: FileManagerUiState,
    actions: FileManagerUiActions,
    modifier: Modifier,
) {
    val search = state.search
    val loadError = state.loadError
    val phase = when {
        search != null -> FileListPhase.Search
        loadError != null && state.items.isEmpty() -> FileListPhase.Error
        state.loading && state.items.isEmpty() -> FileListPhase.Loading
        state.location == null -> FileListPhase.Unavailable
        state.viewMode == FileViewMode.GRID -> FileListPhase.Grid
        else -> FileListPhase.List
    }
    AnimatedContent(
        targetState = phase,
        transitionSpec = { InfinityMotion.fadeThrough() },
        modifier = modifier,
        label = "fm_list_phase",
    ) { current ->
        FileListPhaseContent(current, state, actions, Modifier.fillMaxSize())
    }
}

private enum class FileListPhase { Search, Error, Loading, Unavailable, Grid, List }

@Composable
private fun FileListPhaseContent(
    phase: FileListPhase,
    state: FileManagerUiState,
    actions: FileManagerUiActions,
    modifier: Modifier,
) {
    val controller = actions.controller
    val search = state.search
    // 错误退场期间保留对应文案，重试只触发真实目录刷新。
    val loadError = rememberLastNonNull(state.loadError)
    val compact = actions.host.workspaceTree
    when {
        phase == FileListPhase.Search && search != null -> SearchResults(state, search, actions, modifier)
        phase == FileListPhase.Error && loadError != null -> Box(modifier.testTag(UiTags.FM_LOAD_ERROR)) {
            val title = stringResource(opCodeReasonResource(loadError))
            if (compact) {
                FolderStatusMessage(
                    text = title,
                    error = true,
                    icon = Icons.Rounded.ErrorOutline,
                    action = { InfinityPillButton(text = stringResource(Res.string.fm_retry), onClick = controller::refresh) },
                )
            } else {
                InfinityPageState(PageStateScene.Files, PageStateKind.Error, title) {
                    InfinityButton(
                        text = stringResource(Res.string.fm_retry),
                        onClick = controller::refresh,
                        enabled = state.loadError != null && !state.loading,
                        icon = Icons.Rounded.Refresh,
                        variant = InfinityButtonVariant.AccentSurface,
                    )
                }
            }
        }
        phase == FileListPhase.Loading -> FolderLoading(modifier, compact)
        phase == FileListPhase.Unavailable -> LocationUnavailable(modifier, compact)
        phase == FileListPhase.Grid -> FileGrid(state, actions, modifier)
        phase == FileListPhase.List -> FileList(state, actions, modifier)
        // 退出中的一态可能已拿到新状态（如搜索刚关闭），留空等它淡出。
        else -> Box(modifier)
    }
}

/**
 * 多选时“..”仍占位、只是不可点，列表不因它消失而整体上移。
 * 设置次级页形态由页头返回与路径条回上一级，不显示“..”。
 */
internal fun FileManagerUiState.showUpEntry(host: FileManagerHostSpec): Boolean = canGoUp && !host.settingsPage

private const val FOLDER_HEADER_KEY = "host-folder-header"

/** 宿主页头插槽与当前文件夹；多选、搜索或没有位置时不显示。 */
private fun FileManagerUiState.folderHeaderScope(actions: FileManagerUiActions): Pair<@Composable (FileFolderHeaderScope) -> Unit, FileFolderHeaderScope>? {
    val header = actions.host.folderHeader ?: return null
    val locationId = location?.id ?: return null
    if (selecting || search != null) return null
    return header to FileFolderHeaderScope(locationId, path, items)
}

/** 单栏下占满整屏的文件预览；文件夹不进预览。 */
private fun FileManagerUiState.compactPreviewItem(): FileItem? = previewItem?.takeIf { !it.isDirectory }

/** 列表内容的身份：搜索结果整体算一页，其余按位置与路径区分。 */
private fun FileManagerUiState.listingKey(): String =
    if (search != null) "search" else "${location?.id}\u0000$path"

/**
 * 两个列表是否处在同一条层级链上：同一位置，或资料页里“会话工作区”与其下某个会话的工作区。
 * 同一层级链按面包屑层数横向滑动，换到别的位置则交叉淡入。
 */
internal fun sameHierarchy(from: FileManagerUiState, to: FileManagerUiState): Boolean {
    val a = from.location?.id
    val b = to.location?.id
    if (a == b) return true
    return (a == SESSIONS_LOCATION_ID && b?.startsWith("session:") == true && to.crumbs.size > 1) ||
        (b == SESSIONS_LOCATION_ID && a?.startsWith("session:") == true && from.crumbs.size > 1)
}

/**
 * 进入或返回文件夹时，新目录还在读取的这一小段里继续显示旧列表，读完后再整页滑入，
 * 免得滑进来的是一页加载指示再闪成列表；读取超过 [ListingSettleMillis] 才带着加载指示切换。
 */
@Composable
private fun rememberSettledListing(state: FileManagerUiState): FileManagerUiState {
    val shown = remember { ListingHolder(state) }
    val key = state.listingKey()
    val pending = key != shown.value.listingKey() && state.search == null &&
        state.loading && state.items.isEmpty() && state.loadError == null
    val isDesktop = com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop
    val settleMillis = if (isDesktop) 32L else ListingSettleMillis
    var timedOut by remember(key) { mutableStateOf(false) }
    if (pending) {
        LaunchedEffect(key, settleMillis) {
            delay(settleMillis)
            timedOut = true
        }
    }
    val result = if (pending && !timedOut) shown.value else state
    SideEffect { shown.value = result }
    return result
}

private class ListingHolder(var value: FileManagerUiState)

private const val ListingSettleMillis = 200L

private fun FileManagerController.openItem(item: FileItem) {
    if (item.isDirectory) open(item) else showPreview(item)
}

@Composable
private fun FileList(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier) {
    val controller = actions.controller
    val highlighted = state.previewItem?.ref
    val folderHeader = state.folderHeaderScope(actions)
    val animationsEnabled = rememberAnimationsEnabled()
    // 动画退出中的旧页沿用自己的滚动与展开状态，不与新位置共用列表。
    val tree = remember(controller, state.location?.id, state.path, actions.host.workspaceTree) { actions.tree }
    val rows = tree?.rows(state, controller)
    val branchMoving = tree?.animating == true
    val listState = tree?.listState ?: androidx.compose.foundation.lazy.rememberLazyListState()
    val content: @Composable BoxScope.(Int) -> Unit = { widthDp ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = actions.host.listBottomPadding()),
        ) {
            if (state.showUpEntry(actions.host)) {
                item(key = "..") { FileUpRow(parentTitle = state.parentFolderTitle(), onClick = controller::goUp, enabled = !state.selecting) }
            }
            if (folderHeader != null) {
                val (header, scope) = folderHeader
                item(key = FOLDER_HEADER_KEY) { header(scope) }
            }
            if (state.items.isEmpty()) {
                item(key = "empty") { EmptyFolder(state, actions) }
            }
            items(
                count = rows?.size ?: state.items.size,
                key = { index -> (rows?.get(index)?.item ?: state.items[index]).ref.listKey() },
            ) { index ->
                val row = rows?.get(index)
                val item = row?.item ?: state.items[index]
                FileRow(
                    item = item,
                    highlighted = item.ref == highlighted,
                    selecting = state.selecting,
                    checked = item.ref.path in state.selection,
                    onClick = {
                        if (tree != null && item.isDirectory) tree.toggle(item) else controller.openItem(item)
                    },
                    onToggleSelection = if (!state.canSelectEntries) null else ({
                        if (row != null && row.depth > 0) actions.selectTreeChild(item) else controller.toggleSelection(item)
                    }),
                    modifier = if (branchMoving && row != null) row.reveal else Modifier.animateItem(
                        fadeInSpec = if (animationsEnabled) tween(InfinityMotion.effectiveDurationMedium) else null,
                        placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                        fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.effectiveDurationShort) else null,
                    ),
                    treeRow = row,
                    treeWidthDp = widthDp,
                    itemStatus = actions.host.workspaceItemStatus,
                    menu = { dismiss -> FileItemMenu(item, state, actions, dismiss) },
                )
            }
        }
        InfinityVerticalScrollbar(listState = listState)
    }
    if (tree == null) {
        Box(modifier) { content(0) }
    } else {
        BoxWithConstraints(modifier) { content(maxWidth.value.toInt()) }
    }
}

@Composable
private fun FileGrid(state: FileManagerUiState, actions: FileManagerUiActions, modifier: Modifier) {
    val controller = actions.controller
    val highlighted = state.previewItem?.ref
    val folderHeader = state.folderHeaderScope(actions)
    val animationsEnabled = rememberAnimationsEnabled()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = modifier,
        contentPadding = PaddingValues(start = InfinitySpacing.Medium, end = InfinitySpacing.Medium, top = InfinitySpacing.XSmall, bottom = actions.host.listBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        if (state.showUpEntry(actions.host)) {
            item(key = "..") { FileUpTile(onClick = controller::goUp, enabled = !state.selecting) }
        }
        if (folderHeader != null) {
            val (header, scope) = folderHeader
            item(key = FOLDER_HEADER_KEY, span = { GridItemSpan(maxLineSpan) }) { header(scope) }
        }
        if (state.items.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { EmptyFolder(state, actions) }
        }
        items(state.items, key = { it.ref.listKey() }) { item ->
            FileTile(
                item = item,
                highlighted = item.ref == highlighted,
                selecting = state.selecting,
                checked = item.ref.path in state.selection,
                onClick = { controller.openItem(item) },
                onToggleSelection = if (state.canSelectEntries) ({ controller.toggleSelection(item) }) else null,
                modifier = Modifier.animateItem(
                    fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                    placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                    fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                ),
            )
        }
    }
}

@Composable
private fun FolderLoading(modifier: Modifier, compact: Boolean) {
    if (compact) {
        Box(modifier, contentAlignment = Alignment.Center) { InfinityLoadingIndicator() }
    } else {
        InfinityPageState(
            scene = PageStateScene.Files,
            kind = PageStateKind.Loading,
            title = stringResource(Res.string.shared_loading),
            modifier = modifier,
        )
    }
}

/** 宿主范围内没有可用位置（例如 Linux 主目录尚未就绪）。位置列表刚开始加载时先显示加载指示，避免一闪而过。 */
@Composable
private fun LocationUnavailable(modifier: Modifier, compact: Boolean) {
    val settled by produceState(initialValue = false) {
        delay(LocationSettleMillis)
        value = true
    }
    Box(modifier.testTag(UiTags.FM_LOCATION_UNAVAILABLE), contentAlignment = Alignment.Center) {
        if (settled) {
            val title = stringResource(Res.string.fm_location_unavailable)
            if (compact) {
                FolderStatusMessage(text = title, icon = Icons.Rounded.ErrorOutline)
            } else {
                InfinityPageState(PageStateScene.Files, PageStateKind.Error, title)
            }
        } else {
            InfinityLoadingIndicator()
        }
    }
}

private const val LocationSettleMillis = 600L

/**
 * 空目录提示；“会话工作区”汇总根为空时说明绑定项目的会话文件在哪里，避免像是读取失败。
 * 设置次级页形态没有悬浮按钮，可写目录在提示下给出“新建文件夹”与“导入”。
 */
@Composable
private fun EmptyFolder(state: FileManagerUiState, actions: FileManagerUiActions) {
    val text = if (state.location?.id == SESSIONS_LOCATION_ID) Res.string.fm_empty_sessions else Res.string.fm_empty_folder
    val offerCreate = actions.host.settingsPage && !state.selecting && state.writable()
    val importAction = actions.importFromDevice
    val modifier = Modifier.testTag(UiTags.FM_EMPTY)
    if (actions.host.workspaceTree && !offerCreate) {
        FolderStatusMessage(text = stringResource(text), icon = Icons.Rounded.FolderOff, modifier = modifier)
        return
    }
    val create: @Composable () -> Unit = {
        InfinityPillRow(reverseWhenStacked = false) {
            InfinityPillButton(
                text = stringResource(Res.string.fm_new_folder),
                onClick = { actions.openDialog(FileManagerDialog.NewFolder) },
                tone = InfinityPillTone.PRIMARY,
                icon = Icons.Rounded.CreateNewFolder,
                modifier = Modifier.testTag(UiTags.FM_EMPTY_NEW_FOLDER),
            )
            if (importAction != null) {
                InfinityPillButton(
                    text = stringResource(Res.string.fm_import_short),
                    onClick = importAction,
                    icon = Icons.Rounded.UploadFile,
                    modifier = Modifier.testTag(UiTags.FM_EMPTY_IMPORT),
                )
            }
        }
    }
    InfinityPageState(
        scene = PageStateScene.Files,
        kind = PageStateKind.Empty,
        title = stringResource(text),
        modifier = modifier,
        action = if (offerCreate) create else null,
    )
}

/** 搜索结果：副文字为所在路径，点结果定位到所在文件夹（文件同时打开预览）。 */
@Composable
private fun SearchResults(state: FileManagerUiState, search: FileSearchState, actions: FileManagerUiActions, modifier: Modifier) {
    val controller = actions.controller
    val locationTitle = state.location?.title.orEmpty()
    when {
        search.text.isBlank() && search.types.isEmpty() && search.modifiedAfter == null -> Box(modifier) {
            FolderStatusMessage(text = stringResource(Res.string.fm_search_hint), icon = Icons.Rounded.SearchOff)
        }
        search.running && search.hits.isEmpty() -> FolderLoading(modifier, actions.host.workspaceTree)
        search.hits.isEmpty() -> Box(modifier.testTag(UiTags.FM_EMPTY)) {
            val title = stringResource(Res.string.fm_search_empty)
            if (actions.host.workspaceTree) {
                FolderStatusMessage(text = title, icon = Icons.Rounded.SearchOff)
            } else {
                InfinityPageState(PageStateScene.Files, PageStateKind.NoResults, title) {
                    InfinityButton(
                        text = stringResource(Res.string.fm_search_close),
                        onClick = controller::closeSearch,
                        variant = InfinityButtonVariant.AccentSurface,
                    )
                }
            }
        }
        else -> Box(modifier) {
            val animationsEnabled = rememberAnimationsEnabled()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = InfinitySpacing.XSmall, bottom = InfinitySpacing.XLarge),
            ) {
                items(search.hits, key = { it.item.ref.listKey() }) { hit ->
                    FileRow(
                        item = hit.item,
                        highlighted = false,
                        selecting = false,
                        checked = false,
                        onClick = { controller.reveal(hit) },
                        onToggleSelection = null,
                        modifier = Modifier.animateItem(
                            fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                            placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                            fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                        ),
                        itemStatus = actions.host.workspaceItemStatus,
                        location = (listOf(locationTitle) + pathCrumbs(hit.parentPath).map { it.title }).joinToString(" › "),
                    )
                }
            }
            AnimatedVisibility(
                visible = search.running,
                enter = fadeIn(tween(InfinityMotion.DurationShort)),
                exit = fadeOut(tween(InfinityMotion.DurationShort)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
            }
        }
    }
}

/** 右下角 ＋：新建文件夹、新建文件、导入、粘贴剪贴板为文件。 */
@Composable
private fun FileManagerFab(actions: FileManagerUiActions, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        InfinityFloatingActionButton(
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(Res.string.fm_fab),
            onClick = { open = true },
            primary = true,
            modifier = Modifier.size(56.dp).testTag(UiTags.FM_FAB),
        )
        InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            FileCreateMenuItems(actions) { open = false }
        }
    }
}

/** 设置次级页和会话资源的页头 ＋：菜单与悬浮按钮相同。 */
@Composable
internal fun FileCreateButton(actions: FileManagerUiActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        InfinityIconButton(
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(Res.string.fm_fab),
            onClick = { open = true },
            modifier = Modifier.testTag(UiTags.FM_NEW),
        )
        InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            FileCreateMenuItems(actions) { open = false }
        }
    }
}

@Composable
private fun ColumnScope.FileCreateMenuItems(actions: FileManagerUiActions, dismiss: () -> Unit) {
    MenuAction(Icons.Rounded.CreateNewFolder, Res.string.fm_new_folder, UiTags.FM_FAB_NEW_FOLDER) {
        dismiss()
        actions.openDialog(FileManagerDialog.NewFolder)
    }
    MenuAction(Icons.AutoMirrored.Rounded.NoteAdd, Res.string.fm_new_file, UiTags.FM_FAB_NEW_FILE) {
        dismiss()
        actions.openDialog(FileManagerDialog.NewTextFile)
    }
    val importAction = actions.importFromDevice
    if (importAction != null) {
        MenuAction(Icons.Rounded.UploadFile, Res.string.fm_import, UiTags.FM_FAB_IMPORT) {
            dismiss()
            importAction()
        }
    }
    MenuAction(Icons.Rounded.ContentPaste, Res.string.fm_paste_as_file, UiTags.FM_FAB_PASTE) {
        dismiss()
        actions.pasteClipboard()
    }
}
