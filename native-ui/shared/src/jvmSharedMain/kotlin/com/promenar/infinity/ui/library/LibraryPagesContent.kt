package com.promenar.infinity.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.rag.KgDocumentAssignment
import com.promenar.infinity.data.rag.KgDocumentCollectionInfo
import com.promenar.infinity.data.rag.KgDocumentSetting
import com.promenar.infinity.data.storage.REMOTE_PREVIEW_CACHE_MAX_BYTES
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.library.ConversationFragment
import com.promenar.infinity.domain.library.DocumentBody
import com.promenar.infinity.domain.library.DocumentGraphState
import com.promenar.infinity.domain.library.DocumentInsight
import com.promenar.infinity.domain.library.FragmentGroup
import com.promenar.infinity.domain.library.GraphStopReason
import com.promenar.infinity.domain.library.LibraryDocumentSummary
import com.promenar.infinity.domain.library.LibraryOverview
import com.promenar.infinity.domain.library.PendingDocument
import com.promenar.infinity.domain.library.PendingKind
import com.promenar.infinity.domain.library.PendingStage
import com.promenar.infinity.domain.storage.RemoteTransferDirection
import com.promenar.infinity.domain.storage.RemoteTransferState
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.recording.LOCAL_RECORDING_MIME
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.explorer_nav_home
import com.promenar.infinity.resources.explorer_nav_pending_count
import com.promenar.infinity.resources.explorer_nav_recent
import com.promenar.infinity.resources.file_manager_location_library
import com.promenar.infinity.resources.kda_mode_collection
import com.promenar.infinity.resources.kda_row
import com.promenar.infinity.resources.kda_row_collection
import com.promenar.infinity.resources.kda_row_follow
import com.promenar.infinity.resources.kgc_action_reextract
import com.promenar.infinity.resources.kgc_doc_collection_row
import com.promenar.infinity.resources.kgc_doc_collection_value
import com.promenar.infinity.resources.library_action_confirm_graph
import com.promenar.infinity.resources.library_action_extract_graph
import com.promenar.infinity.resources.library_action_rebuild
import com.promenar.infinity.resources.library_action_retry
import com.promenar.infinity.resources.library_action_retry_graph
import com.promenar.infinity.resources.library_doc_agent_view
import com.promenar.infinity.resources.library_doc_chunks
import com.promenar.infinity.resources.library_doc_details
import com.promenar.infinity.resources.library_doc_edit
import com.promenar.infinity.resources.library_doc_extracted
import com.promenar.infinity.resources.library_doc_location
import com.promenar.infinity.resources.library_doc_no_body
import com.promenar.infinity.resources.library_doc_not_found
import com.promenar.infinity.resources.library_doc_source
import com.promenar.infinity.resources.library_doc_status
import com.promenar.infinity.resources.library_doc_status_indexed
import com.promenar.infinity.resources.library_doc_truncated
import com.promenar.infinity.resources.library_doc_versions
import com.promenar.infinity.resources.library_fragment_count
import com.promenar.infinity.resources.library_fragment_delete
import com.promenar.infinity.resources.library_fragments_clear
import com.promenar.infinity.resources.library_fragments_clear_message
import com.promenar.infinity.resources.library_fragments_clear_title
import com.promenar.infinity.resources.library_fragments_deleted_session
import com.promenar.infinity.resources.library_fragments_empty
import com.promenar.infinity.resources.library_graph_attention
import com.promenar.infinity.resources.library_graph_budget_calls
import com.promenar.infinity.resources.library_graph_budget_duration
import com.promenar.infinity.resources.library_graph_budget_output
import com.promenar.infinity.resources.library_graph_row
import com.promenar.infinity.resources.library_graph_state_complete
import com.promenar.infinity.resources.library_graph_state_confirm
import com.promenar.infinity.resources.library_graph_state_extracting
import com.promenar.infinity.resources.library_graph_state_extracting_progress
import com.promenar.infinity.resources.library_graph_state_none
import com.promenar.infinity.resources.library_graph_state_partial
import com.promenar.infinity.resources.library_group_pins
import com.promenar.infinity.resources.library_kpi_documents
import com.promenar.infinity.resources.library_kpi_fragments
import com.promenar.infinity.resources.library_kpi_graph
import com.promenar.infinity.resources.library_kpi_graph_relations
import com.promenar.infinity.resources.library_kpi_memories
import com.promenar.infinity.resources.library_kpi_memories_new
import com.promenar.infinity.resources.library_memory_disabled
import com.promenar.infinity.resources.library_memory_enable
import com.promenar.infinity.resources.library_memory_search
import com.promenar.infinity.resources.library_notice_with_reason
import com.promenar.infinity.resources.library_overview_manage_transfers
import com.promenar.infinity.resources.library_overview_preview_cache
import com.promenar.infinity.resources.library_overview_remote_empty
import com.promenar.infinity.resources.library_overview_remote_mounts_count
import com.promenar.infinity.resources.library_overview_remote_title
import com.promenar.infinity.resources.library_archived_workspaces_count
import com.promenar.infinity.resources.library_archived_workspaces_empty
import com.promenar.infinity.resources.library_location_retained_session
import com.promenar.infinity.resources.library_page_archived_workspaces
import com.promenar.infinity.resources.library_page_ask
import com.promenar.infinity.resources.library_page_cited
import com.promenar.infinity.resources.library_page_document
import com.promenar.infinity.resources.library_page_files
import com.promenar.infinity.resources.library_page_fragments
import com.promenar.infinity.resources.library_page_graph
import com.promenar.infinity.resources.library_page_memory
import com.promenar.infinity.resources.library_page_overview
import com.promenar.infinity.resources.library_page_pending
import com.promenar.infinity.resources.library_page_recent
import com.promenar.infinity.resources.library_page_transfers
import com.promenar.infinity.resources.library_pending_empty
import com.promenar.infinity.resources.library_pending_failed
import com.promenar.infinity.resources.library_pending_graph
import com.promenar.infinity.resources.library_pending_graph_progress
import com.promenar.infinity.resources.library_pending_indexing
import com.promenar.infinity.resources.library_pending_preparing
import com.promenar.infinity.resources.library_pending_queued
import com.promenar.infinity.resources.library_pending_queued_plain
import com.promenar.infinity.resources.library_pending_retrying
import com.promenar.infinity.resources.library_pending_saving
import com.promenar.infinity.resources.library_pending_stale
import com.promenar.infinity.resources.library_pending_title
import com.promenar.infinity.resources.library_pending_vectorizing
import com.promenar.infinity.resources.library_pending_vectorizing_progress
import com.promenar.infinity.resources.library_recent_empty
import com.promenar.infinity.resources.library_recent_title
import com.promenar.infinity.resources.library_remote_add_mount
import com.promenar.infinity.resources.library_transfers_more_queued
import com.promenar.infinity.resources.library_view_all
import com.promenar.infinity.resources.nav_tab_library
import com.promenar.infinity.resources.recording_library_ui_document
import com.promenar.infinity.resources.recording_local_document
import com.promenar.infinity.resources.sftp_transfers_caching_from
import com.promenar.infinity.resources.sftp_transfers_download_from
import com.promenar.infinity.resources.sftp_transfers_upload_to
import com.promenar.infinity.ui.common.IndexingIndicator
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityPropertyDivider
import com.promenar.infinity.ui.common.InfinityPropertyRow
import com.promenar.infinity.ui.common.InfinityPropertySheet
import com.promenar.infinity.ui.common.InfinityPropertyValueAligned
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.LocalInfinitySettingsLeading
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.ProvideGroupedPress
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.bettboxListGroupItem
import com.promenar.infinity.ui.common.keepsFocusOnTap
import com.promenar.infinity.ui.files.formatFileSize
import com.promenar.infinity.ui.memory.LongTermMemoryContent
import com.promenar.infinity.ui.memory.LongTermMemoryEditSheet
import com.promenar.infinity.ui.memory.LongTermMemorySourceLabel
import com.promenar.infinity.ui.memory.LongTermMemoryViewModel
import com.promenar.infinity.ui.rag.KnowledgeGraphScreen
import com.promenar.infinity.ui.rag.KnowledgeGraphViewModel
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 内容宽度达到这个值时使用宽版（文档正文 + 检视器、概览两列卡片）。 */
private val WideContentWidth = 600.dp

/** 概览里待处理与最近各显示的条数。 */
private const val OVERVIEW_PENDING = 3
private const val OVERVIEW_RECENT = 5

@Composable
internal fun LibraryPageContent(
    page: LibraryPage,
    host: LibraryPageHost,
    leading: LibraryLeading,
    trail: LibraryTrail?,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val title = libraryPageTitle(page, host)
    val crumbs = if (trail != null) {
        val titles = trail.keys.map { key -> libraryPageTitle(LibraryPageKeys.parse(key), host) }
        LibraryCrumbs(titles, trail.onGo)
    } else {
        null
    }
    when (page) {
        is LibraryPage.Browse -> LibraryBrowsePage(page.ref, host, leading, previewFilePath = page.previewFilePath)
        LibraryPage.Graph -> LibraryGraphPage(host, leading)
        LibraryPage.Memory -> LibraryMemoryPage(host, title, leading, crumbs)
        LibraryPage.Transfers -> LibraryTransfersPage(leading, crumbs, host.remoteTransfers)
        is LibraryPage.Document -> LibraryDocumentPage(page.documentId, host, title, leading, crumbs)
        is LibraryPage.FragmentSession -> LibraryFragmentSessionPage(page.sessionId, host, title, leading, crumbs)
        else -> LibraryPageFrame(title, leading, crumbs, Modifier.testTag(LibraryTags.page(page.javaClass.simpleName)), actions = actions) { padding ->
            when (page) {
                LibraryPage.Overview -> LibraryOverviewContent(host, padding, entryCards = false)
                LibraryPage.Recent -> LibraryRecentContent(host, padding)
                LibraryPage.Pending -> LibraryPendingContent(host, padding)
                LibraryPage.Cited -> LibraryCitedContent(host, padding)
                LibraryPage.Fragments -> LibraryFragmentsContent(host, padding)
                LibraryPage.Files -> LibraryFilesContent(host, padding)
                LibraryPage.ArchivedWorkspaces -> LibraryArchivedWorkspacesContent(host, padding)
                LibraryPage.Ask -> LibraryAskContent(host, padding)
                else -> Unit
            }
        }
    }
}

/** 页面在左列、图标条、页头与路径条里显示的名称。 */
@Composable
internal fun libraryPageTitle(page: LibraryPage, host: LibraryPageHost): String = when (page) {
    LibraryPage.Overview -> stringResource(Res.string.library_page_overview)
    LibraryPage.Recent -> stringResource(Res.string.library_page_recent)
    LibraryPage.Pending -> stringResource(Res.string.library_page_pending)
    LibraryPage.Cited -> stringResource(Res.string.library_page_cited)
    LibraryPage.Memory -> stringResource(Res.string.library_page_memory)
    LibraryPage.Fragments -> stringResource(Res.string.library_page_fragments)
    LibraryPage.Graph -> stringResource(Res.string.library_page_graph)
    LibraryPage.Files -> stringResource(Res.string.library_page_files)
    LibraryPage.Transfers -> stringResource(Res.string.library_page_transfers)
    LibraryPage.ArchivedWorkspaces -> stringResource(Res.string.library_page_archived_workspaces)
    LibraryPage.Ask -> stringResource(Res.string.library_page_ask)
    is LibraryPage.Document -> {
        val recent by host.viewModel.recent.collectAsStateWithLifecycle()
        val pending by host.viewModel.pending.collectAsStateWithLifecycle()
        recent.firstOrNull { it.documentId == page.documentId }?.name
            ?: pending.firstOrNull { it.documentId == page.documentId }?.name
            ?: stringResource(Res.string.library_page_document)
    }
    is LibraryPage.FragmentSession -> {
        val groups by host.viewModel.fragmentGroups.collectAsStateWithLifecycle()
        groups.firstOrNull { it.sessionId == page.sessionId }?.sessionTitle
            ?: stringResource(Res.string.library_fragments_deleted_session)
    }
    is LibraryPage.Browse -> {
        val locations by host.viewModel.locations.collectAsStateWithLifecycle()
        val location = locations.locations.firstOrNull { it.id == page.ref.locationId }
        if (page.ref.path == "/" || page.ref.path.isEmpty()) {
            location?.title ?: locations.sessionNames[page.ref.locationId] ?: stringResource(Res.string.library_page_files)
        } else {
            pinTitle(page.ref)
        }
    }
}

/** 资料页自画页头的页面骨架；内容边距含底部导航栏留白。 */
@Composable
internal fun LibraryPageFrame(
    title: String,
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
    modifier: Modifier = Modifier,
    meta: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        LibraryPageHeader(title = title, leading = leading, crumbs = crumbs, meta = meta, actions = actions)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            content(libraryContentPadding())
        }
    }
}

@Composable
private fun libraryContentPadding(): PaddingValues = PaddingValues(
    start = InfinitySpacing.ScreenHorizontal,
    end = InfinitySpacing.ScreenHorizontal,
    top = InfinitySpacing.Small,
    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + InfinitySpacing.XLarge,
)

// ---------------------------------------------------------------------------------------------
// 外屏首页与概览

/** 外屏资源管理器主页：全局搜索、最近访问快卡、已固定、本地空间、环境与远程及智能视图 2×2 网格。 */
@Composable
internal fun LibraryHome(host: LibraryPageHost, addMenu: @Composable () -> Unit) {
    val transferSummary by remember(host.remoteTransfers) {
        host.remoteTransfers?.summary ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val remoteTasks by remember(host.remoteTransfers) {
        host.remoteTransfers?.tasks ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val locations by host.viewModel.locations.collectAsStateWithLifecycle()
    val recent by host.viewModel.recent.collectAsStateWithLifecycle()
    val pending by host.viewModel.pending.collectAsStateWithLifecycle()
    val hasRemoteStatus = remember(remoteTasks, locations.locations) {
        locations.locations.any { it.storageKind == FileLocationStorageKind.SFTP_REMOTE } ||
            remoteTasks.any {
                it.state.isActiveTransfer() || it.state == RemoteTransferState.PAUSED
            }
    }
    val groups = rememberLibraryNavGroups(host)
    val locationActions = host.locationActions
    val pinsTitle = stringResource(Res.string.library_group_pins)

    Column(Modifier.fillMaxSize().testTag(LibraryTags.page("home"))) {
        InfinityTabHeader(title = stringResource(Res.string.nav_tab_library)) {
            RemoteTransferHeaderButton(
                activeCount = transferSummary?.activeCount ?: 0,
                onClick = { host.navigator.push(LibraryPageKeys.TRANSFERS) },
            )
            Spacer(Modifier.width(4.dp))
            addMenu()
        }
        LibraryAskField(
            query = host.askQuery,
            onQueryChange = host.ask.onQueryChange,
            onSearch = host.ask.onSearch,
            modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Small),
            onFocused = host.ask.onOpen,
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = libraryContentPadding(),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            if (recent.isNotEmpty() || pending.isNotEmpty()) {
                item(key = "home-recent-strip") {
                    LibraryOuterRecentStrip(
                        recent = recent.take(2),
                        pendingCount = pending.size,
                        onOpenOverview = { host.navigator.push(LibraryPageKeys.OVERVIEW) },
                        onOpenPending = { host.navigator.push(LibraryPageKeys.PENDING) },
                        onOpenDocument = { docId -> host.navigator.push(LibraryPageKeys.document(docId)) },
                    )
                }
            }
            groups.forEach { group ->
                if (group.kind == LibraryNavGroupKind.SMART_VIEWS) {
                    item(key = "home-group-smart") {
                        Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LibrarySmartViewsGrid(
                                entries = group.entries,
                                selectedKey = null,
                                onSelect = { key ->
                                    if (key == LibraryPageKeys.ASK) host.ask.onOpen()
                                    else host.navigator.push(key)
                                },
                            )
                        }
                    }
                    return@forEach
                }
                val entries = if (group.kind == LibraryNavGroupKind.QUICK_ACCESS && (recent.isNotEmpty() || pending.isNotEmpty())) {
                    group.entries.filterNot { it.key == LibraryPageKeys.OVERVIEW }
                } else {
                    group.entries
                }
                if (entries.isEmpty() && group.action == null) return@forEach
                val sectionTitle = if (group.kind == LibraryNavGroupKind.QUICK_ACCESS && entries.none { it.key == LibraryPageKeys.OVERVIEW }) {
                    pinsTitle
                } else {
                    group.title
                }
                item(key = "home-group-${group.kind}") {
                    InfinitySettingsSection(title = sectionTitle, footer = group.footer) {
                        entries.forEach { entry ->
                            val hasContextMenu = locationActions != null && (entry.location != null || entry.pinRef != null)
                            var menuOpen by remember(entry.key) { mutableStateOf(false) }
                            Box(Modifier.fillMaxWidth()) {
                                InfinitySettingsItem(
                                    icon = entry.icon,
                                    title = entry.title,
                                    subtitle = entry.subtitle,
                                    onClick = { host.navigator.push(entry.key) },
                                    onLongClick = if (hasContextMenu) ({ menuOpen = true }) else null,
                                    showChevron = true,
                                    singleLineTitle = true,
                                    modifier = Modifier.testTag(LibraryTags.navItem(entry.key)),
                                )
                                if (hasContextMenu) {
                                    InfinityDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        LibraryLocationContextMenuItems(
                                            entryTitle = entry.title,
                                            location = entry.location,
                                            pinRef = entry.pinRef,
                                            actions = locationActions,
                                            dismiss = { menuOpen = false },
                                        )
                                    }
                                }
                            }
                        }
                        val action = group.action
                        if (action != null) {
                            InfinitySettingsItem(
                                icon = action.icon,
                                title = action.title,
                                titleColor = MaterialTheme.colorScheme.primary,
                                onClick = group.onAction,
                                showChevron = true,
                                singleLineTitle = true,
                                modifier = Modifier.testTag(LibraryTags.navItem(action.key)),
                            )
                        }
                    }
                }
            }
            if (hasRemoteStatus) {
                item(key = "home-overview-remote") {
                    LibraryRemoteStatusCard(host)
                }
            }
        }
    }
}

@Composable
private fun LibraryOuterRecentStrip(
    recent: List<LibraryDocumentSummary>,
    pendingCount: Int,
    onOpenOverview: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.explorer_nav_recent),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            InfinityButton(
                text = if (pendingCount > 0) stringResource(Res.string.explorer_nav_pending_count, pendingCount) else stringResource(Res.string.explorer_nav_home),
                onClick = if (pendingCount > 0) onOpenPending else onOpenOverview,
                variant = InfinityButtonVariant.Outline,
                size = InfinityButtonSize.Compact,
            )
        }
        if (recent.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                recent.forEach { doc ->
                    Surface(
                        onClick = { onOpenDocument(doc.documentId) },
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.LocalLibrary,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = doc.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = stringResource(Res.string.file_manager_location_library),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (recent.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryOverviewContent(host: LibraryPageHost, padding: PaddingValues, entryCards: Boolean) {
    val vm = host.viewModel
    val overview by vm.overview.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val busy by vm.busyDocuments.collectAsStateWithLifecycle()
    val remoteTasks by remember(host.remoteTransfers) {
        host.remoteTransfers?.tasks ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val locations by vm.locations.collectAsStateWithLifecycle()
    val hasRemoteStatus = remember(remoteTasks, locations.locations) {
        locations.locations.any { it.storageKind == FileLocationStorageKind.SFTP_REMOTE } ||
            remoteTasks.any {
                it.state.isActiveTransfer() || it.state == RemoteTransferState.PAUSED
            }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideContentWidth
        val pendingCard: @Composable () -> Unit = {
            LibraryPendingCard(
                pending = pending,
                busy = busy,
                onViewAll = { host.navigator.openSection(LibraryPageKeys.PENDING) },
                onOpen = { host.navigator.push(LibraryPageKeys.document(it.documentId)) },
                onResolve = { vm.resolve(it) },
            )
        }
        val recentCard: @Composable () -> Unit = {
            LibraryRecentCard(
                recent = recent,
                onViewAll = { host.navigator.openSection(LibraryPageKeys.RECENT) },
                onOpen = { host.navigator.push(LibraryPageKeys.document(it.documentId)) },
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
        ) {
            item(key = "kpi") {
                // 外屏首页：统计卡兼作四个入口，不再另放入口卡；内屏左列已有入口，统计卡选中对应项。
                LibraryKpiGrid(overview, entryCards, wide) { entry, section ->
                    if (entryCards) host.navigator.push(entry) else host.navigator.openSection(section)
                }
            }
            if (hasRemoteStatus) {
                item(key = "remote-status") {
                    LibraryRemoteStatusCard(host)
                }
            }
            if (wide) {
                item(key = "columns") {
                    LibraryOverviewColumns(pending = pendingCard, cited = { RecentCitedCard(host) }, recent = recentCard)
                }
            } else {
                item(key = "pending") { pendingCard() }
                item(key = "recent") { recentCard() }
                item(key = "cited") { RecentCitedCard(host) }
            }
        }
    }
}

/** 概览「远程传输与存储」态势卡：一眼看清当前传输进度、SFTP 挂载数与 256 MB 预览缓存占用。 */
@Composable
private fun LibraryRemoteStatusCard(host: LibraryPageHost) {
    val tasks by remember(host.remoteTransfers) {
        host.remoteTransfers?.tasks ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val summary by remember(host.remoteTransfers) {
        host.remoteTransfers?.summary ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val cacheStats by remember(host.remoteCacheStats) {
        host.remoteCacheStats ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val locations by host.viewModel.locations.collectAsStateWithLifecycle()
    val sftpMounts = remember(locations.locations) {
        locations.locations.filter { it.storageKind == FileLocationStorageKind.SFTP_REMOTE }
    }
    val activeTask = remember(tasks) {
        tasks.firstOrNull { it.state.isActiveTransfer() }
            ?: tasks.firstOrNull { it.state == RemoteTransferState.PAUSED }
    }
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    LibraryCard(
        title = stringResource(Res.string.library_overview_remote_title),
        onViewAll = { host.navigator.openSection(LibraryPageKeys.TRANSFERS) },
        actionLabel = stringResource(Res.string.library_overview_manage_transfers),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            if (activeTask != null) {
                val progress = transferProgressFraction(activeTask.bytesTransferred, activeTask.bytesTotal)
                val upload = activeTask.direction == RemoteTransferDirection.UPLOAD
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(InfinityShapeTokens.Chip)
                            .background(domain.infoContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (upload) Icons.Rounded.CloudUpload else Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = domain.onInfoContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            InfinityScrollingLine(Modifier.weight(1f)) {
                                Text(
                                    text = activeTask.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (progress != null) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        if (progress != null) {
                            InfinityLinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            )
                        } else {
                            InfinityLinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            )
                        }
                        val dirHost = stringResource(
                            when (activeTask.direction) {
                                RemoteTransferDirection.UPLOAD -> Res.string.sftp_transfers_upload_to
                                RemoteTransferDirection.DOWNLOAD -> Res.string.sftp_transfers_download_from
                                RemoteTransferDirection.PREVIEW_CACHE -> Res.string.sftp_transfers_caching_from
                            },
                            activeTask.hostAlias,
                        )
                        val otherActive = ((summary?.activeCount ?: 0) - 1).coerceAtLeast(0)
                        val moreQueuedText = if (otherActive > 0) stringResource(Res.string.library_transfers_more_queued, otherActive) else null
                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                            InfinityMetaLine(
                                segments = listOfNotNull(
                                    dirHost,
                                    if (activeTask.bytesTotal > 0L) "${formatFileSize(activeTask.bytesTransferred)} / ${formatFileSize(activeTask.bytesTotal)}" else null,
                                    formatTransferSpeed(activeTask.bytesPerSecond),
                                    moreQueuedText,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
            } else if (sftpMounts.isEmpty()) {
                Text(
                    text = stringResource(Res.string.library_overview_remote_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                InfinityPillButton(
                    text = stringResource(Res.string.library_remote_add_mount),
                    icon = Icons.Rounded.CloudUpload,
                    onClick = host.onAddRemoteMount,
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
            }

            if (sftpMounts.isNotEmpty() || activeTask != null) {
                val usedBytes = cacheStats?.usedBytes ?: 0L
                val maxBytes = cacheStats?.maxBytes ?: REMOTE_PREVIEW_CACHE_MAX_BYTES
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        segments = listOf(
                            stringResource(Res.string.library_overview_remote_mounts_count, sftpMounts.size),
                            stringResource(
                                Res.string.library_overview_preview_cache,
                                formatFileSize(usedBytes),
                                formatFileSize(maxBytes),
                            ),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 宽版概览排成两列：左列待处理、最近被引用，右列最近加入。
 * 两列各自从上往下堆叠，卡片高度随自身内容，不与另一列的卡片等高。
 */
@Composable
internal fun LibraryOverviewColumns(
    pending: @Composable () -> Unit,
    cited: @Composable () -> Unit,
    recent: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Large), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large)) {
            pending()
            cited()
        }
        Box(Modifier.weight(1f)) { recent() }
    }
}

/** 概览“待处理”卡：最多列出 [OVERVIEW_PENDING] 条，更多时给出“查看全部”。 */
@Composable
internal fun LibraryPendingCard(
    pending: List<PendingDocument>,
    busy: Set<String>,
    onViewAll: () -> Unit,
    onOpen: (PendingDocument) -> Unit,
    onResolve: (PendingDocument) -> Unit,
) {
    LibraryCard(
        title = stringResource(Res.string.library_pending_title),
        count = pending.size,
        onViewAll = if (pending.size > OVERVIEW_PENDING) onViewAll else null,
    ) {
        if (pending.isEmpty()) {
            LibraryEmptyText(stringResource(Res.string.library_pending_empty))
        } else {
            pending.take(OVERVIEW_PENDING).forEach { doc ->
                PendingRow(doc, busy = doc.documentId in busy, onOpen = { onOpen(doc) }, onResolve = { onResolve(doc) })
            }
        }
    }
}

/** 概览“最近加入”卡：最多列出 [OVERVIEW_RECENT] 条，更多时给出“查看全部”。 */
@Composable
internal fun LibraryRecentCard(
    recent: List<LibraryDocumentSummary>,
    onViewAll: () -> Unit,
    onOpen: (LibraryDocumentSummary) -> Unit,
) {
    LibraryCard(
        title = stringResource(Res.string.library_recent_title),
        onViewAll = if (recent.size > OVERVIEW_RECENT) onViewAll else null,
    ) {
        if (recent.isEmpty()) {
            LibraryEmptyText(stringResource(Res.string.library_recent_empty))
        } else {
            recent.take(OVERVIEW_RECENT).forEach { doc -> DocumentRow(doc, onOpen = { onOpen(doc) }) }
        }
    }
}

/** 概览统计卡：宽版一行四张，窄版两列等高；[entryCards] 时兼作入口，带页面图标与页面名。 */
@Composable
internal fun LibraryKpiGrid(
    overview: LibraryOverview?,
    entryCards: Boolean,
    wide: Boolean,
    open: (entry: String, section: String) -> Unit,
) {
    val o = overview
    val tiles: List<@Composable (Modifier) -> Unit> = listOf(
        { m ->
            KpiTile(
                label = stringResource(Res.string.library_kpi_documents),
                value = o?.indexedDocuments,
                onClick = { open(LibraryPageKeys.FILES, LibraryPageKeys.RECENT) },
                entry = if (entryCards) KpiEntry(LibraryPageKeys.FILES, Icons.Rounded.Description, stringResource(Res.string.library_page_files), showLabel = true) else null,
                modifier = m,
            )
        },
        { m ->
            val newMemories = o?.newLongTermMemories?.takeIf { it > 0 }
            val newMemoriesDetail = if (newMemories != null) stringResource(Res.string.library_kpi_memories_new, newMemories) else null
            KpiTile(
                label = stringResource(Res.string.library_kpi_memories),
                value = o?.longTermMemories,
                detail = newMemoriesDetail,
                onClick = { open(LibraryPageKeys.MEMORY, LibraryPageKeys.MEMORY) },
                entry = if (entryCards) KpiEntry(LibraryPageKeys.MEMORY, Icons.Rounded.Psychology, stringResource(Res.string.library_page_memory)) else null,
                modifier = m,
            )
        },
        { m ->
            val relations = o?.graphRelations
            val relationsDetail = if (relations != null) stringResource(Res.string.library_kpi_graph_relations, relations) else null
            KpiTile(
                label = stringResource(Res.string.library_kpi_graph),
                value = o?.graphEntities,
                detail = relationsDetail,
                onClick = { open(LibraryPageKeys.GRAPH, LibraryPageKeys.GRAPH) },
                entry = if (entryCards) KpiEntry(LibraryPageKeys.GRAPH, Icons.Rounded.Hub, stringResource(Res.string.library_page_graph), showLabel = true) else null,
                modifier = m,
            )
        },
        { m ->
            KpiTile(
                label = stringResource(Res.string.library_kpi_fragments),
                value = o?.fragments,
                onClick = { open(LibraryPageKeys.FRAGMENTS, LibraryPageKeys.FRAGMENTS) },
                entry = if (entryCards) KpiEntry(LibraryPageKeys.FRAGMENTS, Icons.Rounded.Forum, stringResource(Res.string.library_page_fragments)) else null,
                modifier = m,
            )
        },
    )
    // 固定列数逐行排布并按行等高，大字号下长标题换行而不是把卡片挤到单独一行。
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
        tiles.chunked(if (wide) 4 else 2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

/** 统计卡兼作入口时的页面键、图标与页面名。 */
private data class KpiEntry(val key: String, val icon: ImageVector, val title: String, val showLabel: Boolean = false)

@Composable
private fun KpiTile(
    label: String,
    value: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    entry: KpiEntry? = null,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.heightIn(min = 88.dp).then(if (entry != null) Modifier.testTag(LibraryTags.navItem(entry.key)) else Modifier),
    ) {
        Column(Modifier.padding(InfinitySpacing.Large), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // 图标单独一行，页面名占满卡片宽度，大字号英文长名按词换行而不是在词中断开。
            if (entry != null) {
                Icon(entry.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = InfinitySpacing.XSmall, bottom = InfinitySpacing.XSmall),
                )
            }
            // 数值变化时纵向替换：增加自下而上，减少自上而下。
            AnimatedContent(
                targetState = value,
                transitionSpec = { InfinityMotion.sharedAxisY(forward = (targetState ?: 0) >= (initialState ?: 0)) },
                label = "kpi-value",
            ) { shown -> Text(shown?.toString() ?: "–", style = MaterialTheme.typography.headlineSmall) }
            // 兼作入口时只在统计口径与页面名不同（已索引文档、图谱实体）时补一行说明。
            if (entry == null || entry.showLabel) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun LibraryCard(
    title: String,
    count: Int? = null,
    onViewAll: (() -> Unit)? = null,
    titleStyle: TextStyle? = null,
    actionLabel: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec()).padding(vertical = InfinitySpacing.Small)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = InfinitySpacing.MinimumTouchTarget).padding(start = InfinitySpacing.Large, end = InfinitySpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = titleStyle ?: MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                val positiveCount = count?.takeIf { it > 0 }
                if (positiveCount != null) {
                    Text(positiveCount.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(InfinitySpacing.Small))
                }
                if (onViewAll != null) {
                    InfinityPillButton(
                        text = actionLabel ?: stringResource(Res.string.library_view_all),
                        onClick = onViewAll,
                        tone = InfinityPillTone.NEUTRAL,
                        compact = true,
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun LibraryEmptyText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Medium),
    )
}

@Composable
private fun pendingStatusText(doc: PendingDocument): String {
    val reason = doc.reason
    val queuePos = doc.queuePosition
    return when (doc.kind) {
        PendingKind.FAILED -> if (reason != null) {
            stringResource(Res.string.library_notice_with_reason, stringResource(Res.string.library_pending_failed), reason)
        } else {
            stringResource(Res.string.library_pending_failed)
        }
        PendingKind.GRAPH_ATTENTION -> if (reason != null) {
            stringResource(Res.string.library_notice_with_reason, stringResource(Res.string.library_graph_attention), reason)
        } else {
            stringResource(Res.string.library_graph_attention)
        }
        PendingKind.QUEUED -> if (queuePos != null) {
            stringResource(Res.string.library_pending_queued, queuePos)
        } else {
            stringResource(Res.string.library_pending_queued_plain)
        }
        PendingKind.INDEXING -> indexingStatusText(doc)
        PendingKind.STALE -> stringResource(Res.string.library_pending_stale)
    }
}

@Composable
private fun indexingStatusText(doc: PendingDocument): String {
    val processed = doc.processed
    val total = doc.total?.takeIf { it > 0 }
    return when (doc.stage) {
        PendingStage.VECTORIZING -> when {
            doc.lastError != null -> stringResource(Res.string.library_pending_retrying, doc.lastError)
            total != null && processed != null -> stringResource(Res.string.library_pending_vectorizing_progress, processed, total)
            else -> stringResource(Res.string.library_pending_vectorizing)
        }
        PendingStage.EXTRACTING_GRAPH ->
            if (total != null && processed != null) stringResource(Res.string.library_pending_graph_progress, processed, total)
            else stringResource(Res.string.library_pending_graph)
        PendingStage.SAVING -> stringResource(Res.string.library_pending_saving)
        PendingStage.PREPARING -> stringResource(Res.string.library_pending_preparing)
        null -> stringResource(Res.string.library_pending_indexing)
    }
}

@Composable
private fun PendingRow(doc: PendingDocument, busy: Boolean, onOpen: () -> Unit, onResolve: () -> Unit) {
    val icon = when (doc.kind) {
        PendingKind.FAILED -> Icons.Rounded.ErrorOutline
        PendingKind.GRAPH_ATTENTION -> Icons.Rounded.Hub
        PendingKind.QUEUED -> Icons.Rounded.HourglassTop
        PendingKind.INDEXING -> Icons.Rounded.Sync
        PendingKind.STALE -> Icons.Rounded.Edit
    }
    val tint = if (doc.kind == PendingKind.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 64.dp)
            .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Small, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(InfinitySpacing.RowIconSize))
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(doc.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, softWrap = false)
            }
            // 状态单行：索引指示在前、文字在后，列表各项等高；完整错误进文档页查看。
            PendingStatusLine(doc, tint)
            InfinityScrollingLine(Modifier.fillMaxWidth(), alignEnd = true) {
                Text(doc.folderPath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline, maxLines = 1, softWrap = false)
            }
        }
        val action: StringResource? = when (doc.kind) {
            PendingKind.FAILED -> Res.string.library_action_retry
            PendingKind.GRAPH_ATTENTION -> if (doc.graphConfirmation) Res.string.library_action_confirm_graph else Res.string.library_action_retry_graph
            PendingKind.STALE -> Res.string.library_action_rebuild
            else -> null
        }
        if (action != null) {
            InfinityButton(
                text = stringResource(action),
                onClick = onResolve,
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                enabled = !busy,
            )
        }
    }
}

/** 一行状态：有索引进度时先画与生成指示同风格的索引指示；行高固定，有无指示的行一样高。 */
@Composable
private fun PendingStatusLine(doc: PendingDocument, color: Color, style: TextStyle = MaterialTheme.typography.labelMedium) {
    Row(
        Modifier.heightIn(min = PendingStatusLineHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        val motion = doc.indexMotionState()
        if (motion != null) {
            IndexingIndicator(motion)
        }
        Text(pendingStatusText(doc), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 最高的索引指示（两种 ∞）为 16dp。 */
private val PendingStatusLineHeight = 18.dp

@Composable
private fun DocumentRow(doc: LibraryDocumentSummary, onOpen: () -> Unit) {
    val now = remember { System.currentTimeMillis() }
    val sizeText = formatLibraryFileSize(doc.sizeBytes)
    val timeText = formatLibraryRelativeMinuteTime(doc.lastModified, now)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 56.dp)
            .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(InfinitySpacing.RowIconSize))
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(doc.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, softWrap = false)
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    listOf(
                        doc.folderPath,
                        sizeText,
                        timeText,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    // 元数据单行：长路径不把个别行撑高，列表各项等高。
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 最近、待处理与外屏“文件”页

@Composable
private fun LibraryRecentContent(host: LibraryPageHost, padding: PaddingValues) {
    val recent by host.viewModel.recent.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        if (recent.isEmpty()) item(key = "empty") { LibraryEmptyText(stringResource(Res.string.library_recent_empty)) }
        itemsIndexed(recent, key = { _, it -> it.documentId }) { index, doc ->
            ProvideGroupedPress {
                Box(Modifier.animateItem().bettboxListGroupItem(index, recent.size)) {
                    DocumentRow(doc, onOpen = { host.navigator.push(LibraryPageKeys.document(doc.documentId)) })
                }
            }
        }
    }
}

@Composable
private fun LibraryPendingContent(host: LibraryPageHost, padding: PaddingValues) {
    val pending by host.viewModel.pending.collectAsStateWithLifecycle()
    val busy by host.viewModel.busyDocuments.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        if (pending.isEmpty()) item(key = "empty") { LibraryEmptyText(stringResource(Res.string.library_pending_empty)) }
        itemsIndexed(pending, key = { _, it -> it.documentId }) { index, doc ->
            ProvideGroupedPress {
                Box(Modifier.animateItem().bettboxListGroupItem(index, pending.size)) {
                    PendingRow(
                        doc,
                        busy = doc.documentId in busy,
                        onOpen = { host.navigator.push(LibraryPageKeys.document(doc.documentId)) },
                        onResolve = { host.viewModel.resolve(doc) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryFilesContent(host: LibraryPageHost, padding: PaddingValues) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)) {
        LibraryLocationRows(host)
    }
}

@Composable
private fun LibraryArchivedWorkspacesContent(host: LibraryPageHost, padding: PaddingValues) {
    val locations by host.viewModel.locations.collectAsStateWithLifecycle()
    val retained = remember(locations.locations) {
        categorizeLibraryLocations(locations.locations).retainedSessions
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val locationActions = host.locationActions
    val retainedLabel = stringResource(Res.string.library_location_retained_session)
    Box(Modifier.fillMaxSize()) {
        if (retained.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = stringResource(Res.string.library_archived_workspaces_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                item(key = "archived-group") {
                    InfinitySettingsSection(
                        title = pluralStringResource(
                            Res.plurals.library_archived_workspaces_count,
                            retained.size,
                            retained.size,
                        ),
                        bottomSpacing = 0.dp,
                    ) {
                        retained.forEachIndexed { index, location ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                            var menuOpen by remember(location.id) { mutableStateOf(false) }
                            Box {
                                InfinitySettingsItem(
                                    icon = Icons.Rounded.FolderOpen,
                                    title = location.title,
                                    subtitle = retainedLabel,
                                    singleLineTitle = true,
                                    subtitleMaxLines = 1,
                                    showChevron = false,
                                    onClick = {
                                        host.navigator.push(
                                            LibraryPageKeys.browse(
                                                com.promenar.infinity.domain.files.FileRef(location.id, "/"),
                                            ),
                                        )
                                    },
                                    onLongClick = if (locationActions != null) ({ menuOpen = true }) else null,
                                    trailingContent = if (locationActions != null) {
                                        {
                                            Box {
                                                InfinityIconButton(
                                                    icon = Icons.Rounded.MoreVert,
                                                    contentDescription = location.title,
                                                    variant = InfinityIconButtonVariant.Ghost,
                                                    onClick = { menuOpen = true },
                                                )
                                                InfinityDropdownMenu(
                                                    expanded = menuOpen,
                                                    onDismissRequest = { menuOpen = false },
                                                    alignToAnchorEnd = true,
                                                ) {
                                                    LibraryLocationContextMenuItems(
                                                        entryTitle = location.title,
                                                        location = location,
                                                        pinRef = null,
                                                        actions = locationActions,
                                                        dismiss = { menuOpen = false },
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        InfinityVerticalScrollbar(listState = listState)
    }
}

// ---------------------------------------------------------------------------------------------
// 文档详情：阅读优先，“智能体视角”在宽版为右侧检视器、窄版在正文下方。

private sealed interface Loaded<out T> {
    data object Loading : Loaded<Nothing>
    data class Ready<T>(val value: T?) : Loaded<T>
}

@Composable
private fun LibraryDocumentPage(
    documentId: String,
    host: LibraryPageHost,
    title: String,
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
) {
    val pendingList by host.viewModel.pending.collectAsStateWithLifecycle()
    val livePending = pendingList.firstOrNull { it.documentId == documentId }
    // 阶段变化（含离开待处理列表）时重读快照，图谱状态与实体随之更新；进度数字不触发重读。
    val insight by produceState<Loaded<DocumentInsight>>(Loaded.Loading, documentId, livePending?.kind, livePending?.stage) {
        value = Loaded.Ready(host.viewModel.insight(documentId))
    }
    val body by produceState<Loaded<DocumentBody>>(Loaded.Loading, documentId) {
        value = Loaded.Ready(host.viewModel.body(documentId))
    }
    val rootUuid by host.workspaceRootUuid.collectAsStateWithLifecycle()
    val resolvedTitle = (insight as? Loaded.Ready)?.value?.name ?: title
    // 从问资料结果进入：定位到本篇的命中段落；从对话引用进入：定位到被引用的段落。
    val askState by host.askViewModel.state.collectAsStateWithLifecycle()
    val fromAsk = LibraryPageKeys.ASK in host.navigator.stack
    val request = host.locateRequest?.takeIf { it.documentId == documentId }
        ?: if (fromAsk) DocumentLocateRequest.fromAsk(documentId, askState.hitsForDocument(documentId)) else null
    val readyBody = (body as? Loaded.Ready)?.value
    val located = remember(readyBody, request) {
        if (readyBody == null || request == null) null else locateRequest(readyBody, request, host.chunkLocator)
    }
    var focus by rememberSaveable(documentId, located?.hitCount) { mutableIntStateOf(0) }
    val bodyScroll = rememberScrollState()
    var viewportTop by remember { mutableFloatStateOf(0f) }
    val locateData = if (located != null && request != null) located to request else null
    val locateDataHolder = remember(documentId) { LatestValue<Pair<LocatedBody, DocumentLocateRequest>>() }
    if (locateData != null) locateDataHolder.value = locateData
    val locateBar: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = locateData != null,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            val held = locateDataHolder.value
            if (held != null) {
                val (loc, req) = held
                DocumentLocateBar(
                    hitCount = loc.hitCount,
                    focus = focus.coerceIn(0, (loc.hitCount - 1).coerceAtLeast(0)),
                    cited = !req.fromAsk,
                    onMove = { delta -> focus = (focus + delta).mod(loc.hitCount) },
                )
            }
        }
    }
    val bodyModifier = Modifier.onGloballyPositioned { viewportTop = it.positionInRoot().y }.verticalScroll(bodyScroll)
    val readyInsight = (insight as? Loaded.Ready)?.value
    val notFound = insight is Loaded.Ready && readyInsight == null
    val busy by host.viewModel.busyDocuments.collectAsStateWithLifecycle()
    val attention = readyInsight?.let { documentAttention(documentPending(it, livePending)?.kind, it.graph) }
    // 提示条退场期间沿用最近一次的内容。
    val heldAttention = remember(documentId) { LatestValue<DocumentAttention>() }
    if (attention != null) heldAttention.value = attention
    var showDetails by rememberSaveable(documentId) { mutableStateOf(false) }
    val kgHost = host.kgHost ?: resolveDefaultLibraryKgHost()
    var activeSubSheet by remember(documentId) { mutableStateOf<DocumentDetailSubSheet?>(null) }
    var assignmentVersion by remember(documentId) { mutableIntStateOf(0) }
    val openSubSheet: (DocumentDetailSubSheet) -> Unit = { target ->
        showDetails = false
        activeSubSheet = target
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideContentWidth
        val headerMeta: (@Composable RowScope.() -> Unit)? = if (readyInsight != null) {
            {
                Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(documentGraphText(readyInsight.graph, livePending), softWrap = false, maxLines = 1)
            }
        } else {
            null
        }
        LibraryPageFrame(
            title = resolvedTitle,
            leading = leading,
            crumbs = crumbs,
            modifier = Modifier.testTag(LibraryTags.page("document")),
            meta = headerMeta,
            actions = {
                // 窄屏的详情与被引用收进底部面板，正文再长也能直接打开。
                if (!wide && !notFound) {
                    val attentionText = if (attention != null) stringResource(documentAttentionText(attention)) else null
                    InfinityIconButton(
                        onClick = { showDetails = true },
                        variant = InfinityIconButtonVariant.Ghost,
                        modifier = Modifier.testTag("library_doc_details"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (attentionText != null) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.semantics { contentDescription = attentionText },
                                    )
                                }
                            },
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = stringResource(Res.string.library_doc_details))
                        }
                    }
                }
                if (!notFound) LibraryRecordingPlaybackButton(documentId = documentId, onOpenRecording = host.onOpenRecording)
                val root = rootUuid
                if (root != null) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = stringResource(Res.string.library_doc_edit),
                        onClick = { host.onNavigateToSecondary(NavDestinations.docEditor(root, documentId)) },
                    )
                }
            },
        ) { padding ->
            if (notFound) {
                LibraryEmptyText(stringResource(Res.string.library_doc_not_found))
                return@LibraryPageFrame
            }
            val info = readyInsight
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f)) {
                        locateBar()
                        Column(Modifier.weight(1f).then(bodyModifier).padding(padding)) {
                            DocumentBodyView(body, located, focus, bodyScroll) { viewportTop }
                        }
                    }
                    Column(
                        Modifier
                            .width(280.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(top = padding.calculateTopPadding(), end = InfinitySpacing.ScreenHorizontal, bottom = padding.calculateBottomPadding()),
                        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
                    ) {
                        if (info != null) {
                            DocumentDetailCard(
                                info = info,
                                livePending = livePending,
                                host = host,
                                kgHost = kgHost,
                                assignmentVersion = assignmentVersion,
                                onOpenSubSheet = openSubSheet,
                            )
                        }
                        DocumentCitationsCard(documentId, host, titleStyle = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    locateBar()
                    AnimatedVisibility(
                        visible = attention != null,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        val shown = attention ?: heldAttention.value
                        if (info != null && shown != null) {
                            DocumentAttentionBar(
                                attention = shown,
                                enabled = info.documentId !in busy,
                                onAction = { host.viewModel.resolveAttention(shown, info) },
                                modifier = Modifier.padding(start = InfinitySpacing.ScreenHorizontal, end = InfinitySpacing.ScreenHorizontal, top = InfinitySpacing.Small),
                            )
                        }
                    }
                    Column(Modifier.weight(1f).then(bodyModifier).padding(padding)) {
                        DocumentBodyView(body, located, focus, bodyScroll) { viewportTop }
                    }
                }
            }
        }
        if (activeSubSheet == null) {
            InfinityBottomSheet(
                show = showDetails && !wide && !notFound,
                onDismiss = { showDetails = false },
                title = stringResource(Res.string.library_doc_agent_view),
                scrollContent = true,
                dragGesturesEnabled = false,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large)) {
                    if (readyInsight != null) {
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(vertical = InfinitySpacing.Small)) {
                                DocumentDetailSheet(
                                    info = readyInsight,
                                    livePending = livePending,
                                    host = host,
                                    kgHost = kgHost,
                                    assignmentVersion = assignmentVersion,
                                    onOpenSubSheet = openSubSheet,
                                )
                            }
                        }
                    }
                    DocumentCitationsCard(documentId, host, titleStyle = MaterialTheme.typography.titleMedium)
                }
            }
        }
        when (val subSheet = activeSubSheet) {
            is DocumentDetailSubSheet.CollectionSettings -> if (kgHost != null) {
                KgCollectionSettingsHost(
                    kgHost = kgHost,
                    title = subSheet.title,
                    folderId = null,
                    collectionId = subSheet.collectionId,
                    onDismiss = { activeSubSheet = null },
                )
            }
            is DocumentDetailSubSheet.CollectionAssignment -> if (kgHost != null) {
                DocumentCollectionAssignmentSheet(
                    database = kgHost.database,
                    documentId = subSheet.documentId,
                    documentName = subSheet.documentName,
                    onChanged = { assignmentVersion++ },
                    onDismiss = { activeSubSheet = null },
                )
            }
            is DocumentDetailSubSheet.Reextract -> if (kgHost != null) {
                KgBatchExtractionHost(
                    kgHost = kgHost,
                    target = KgBatchTarget.Documents(listOf(subSheet.documentId)),
                    onQueued = host.viewModel::reportGraphQueued,
                    onDismiss = { activeSubSheet = null },
                )
            }
            null -> Unit
        }
    }
}

/** 文档详情二级面板目标，统一提升至文档页宿主渲染，确保窄屏不与详情面板叠加弹层。 */
private sealed interface DocumentDetailSubSheet {
    data class CollectionSettings(val title: String, val collectionId: String) : DocumentDetailSubSheet
    data class CollectionAssignment(val documentId: String, val documentName: String) : DocumentDetailSubSheet
    data class Reextract(val documentId: String) : DocumentDetailSubSheet
}

@Composable
private fun DocumentBodyView(
    body: Loaded<DocumentBody>,
    located: LocatedBody?,
    focus: Int,
    scroll: ScrollState,
    viewportTop: () -> Float,
) {
    AnimatedContent(targetState = body, contentKey = { it is Loaded.Loading }, transitionSpec = { InfinityMotion.fadeThrough() }, label = "doc-body") {
        DocumentBodyState(it, located, focus, scroll, viewportTop)
    }
}

@Composable
private fun DocumentBodyState(
    body: Loaded<DocumentBody>,
    located: LocatedBody?,
    focus: Int,
    scroll: ScrollState,
    viewportTop: () -> Float,
) {
    when (body) {
        Loaded.Loading -> Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
            InfinityLoadingIndicator()
        }
        is Loaded.Ready -> {
            val value = body.value
            if (value == null || value.text.isBlank()) {
                LibraryEmptyText(stringResource(Res.string.library_doc_no_body))
                return
            }
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                if (value.extracted) {
                    Text(stringResource(Res.string.library_doc_extracted), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SelectionContainer {
                    if (located != null) {
                        LocatedBodySegments(located, markdown = value.markdown && !located.plainText, focus = focus, scroll = scroll, viewportTop = viewportTop)
                    } else if (value.markdown) {
                        MarkdownText(markdown = value.text, modifier = Modifier.fillMaxWidth())
                    } else {
                        Text(value.text, style = MaterialTheme.typography.bodyMedium.forReading())
                    }
                }
                if (value.truncated) {
                    Text(stringResource(Res.string.library_doc_truncated), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 文档的索引状态：进度随待处理列表实时更新；列表里没有这篇时按快照显示。 */
private fun documentPending(info: DocumentInsight, livePending: PendingDocument?): PendingDocument? =
    livePending ?: info.pending?.let { PendingDocument(info.documentId, info.ref, info.name, info.folderPath, it, info.failureReason) }

/** 宽屏右栏的详情卡。 */
@Composable
private fun DocumentDetailCard(
    info: DocumentInsight,
    livePending: PendingDocument?,
    host: LibraryPageHost,
    kgHost: LibraryKgActionsHost?,
    assignmentVersion: Int,
    onOpenSubSheet: (DocumentDetailSubSheet) -> Unit,
) {
    LibraryCard(title = stringResource(Res.string.library_doc_agent_view), titleStyle = MaterialTheme.typography.titleMedium) {
        DocumentDetailSheet(
            info = info,
            livePending = livePending,
            host = host,
            kgHost = kgHost,
            assignmentVersion = assignmentVersion,
            onOpenSubSheet = onOpenSubSheet,
        )
    }
}

/** 文档详情属性表，分索引、图谱与合集、文件三段；宽屏右栏与窄屏底部面板共用。 */
@Composable
private fun DocumentDetailSheet(
    info: DocumentInsight,
    livePending: PendingDocument?,
    host: LibraryPageHost,
    kgHost: LibraryKgActionsHost?,
    assignmentVersion: Int,
    onOpenSubSheet: (DocumentDetailSubSheet) -> Unit,
) {
    val busy by host.viewModel.busyDocuments.collectAsStateWithLifecycle()
    val enabled = info.documentId !in busy
    val pending = documentPending(info, livePending)
    val sizeText = formatLibraryFileSize(info.sizeBytes)
    val timeText = formatLibraryDateTime(info.lastModified)
    InfinityPropertySheet {
        DocumentStatusRow(info, pending, enabled, host)
        InfinityPropertyRow(stringResource(Res.string.library_doc_chunks), info.chunkCount.toString())
        InfinityPropertyDivider()
        if (info.mimeType == LOCAL_RECORDING_MIME) {
            InfinityPropertyRow(
                label = stringResource(Res.string.recording_library_ui_document),
                value = stringResource(Res.string.recording_local_document),
            )
        } else {
            DocumentGraphRows(
                info = info,
                pending = pending,
                enabled = enabled,
                host = host,
                kgHost = kgHost,
                assignmentVersion = assignmentVersion,
                onOpenSubSheet = onOpenSubSheet,
            )
        }
        InfinityPropertyDivider()
        InfinityPropertyRow(
            label = stringResource(Res.string.library_doc_location),
            value = info.folderPath,
            supporting = listOf(sizeText, timeText).joinToString(" $InfinityMetaSeparator "),
        )
        val source = info.source
        if (source != null) {
            InfinityPropertyRow(stringResource(Res.string.library_doc_source), source)
        }
        if (info.versionCount > 0) InfinityPropertyRow(stringResource(Res.string.library_doc_versions), info.versionCount.toString())
    }
}

/** 详情“状态”行的短状态；失败原因另起一行显示。 */
@Composable
private fun pendingStatusLabel(doc: PendingDocument): String = when (doc.kind) {
    PendingKind.FAILED -> stringResource(Res.string.library_pending_failed)
    PendingKind.GRAPH_ATTENTION -> stringResource(Res.string.library_graph_attention)
    else -> pendingStatusText(doc)
}

/** “状态”行：已索引或进度（带索引指示）；失败或过期时取值用 error 色，行尾放重试或重建。 */
@Composable
private fun DocumentStatusRow(info: DocumentInsight, pending: PendingDocument?, enabled: Boolean, host: LibraryPageHost) {
    val problem = pending?.kind == PendingKind.FAILED || pending?.kind == PendingKind.STALE
    val color = if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val action: StringResource? = when (pending?.kind) {
        PendingKind.FAILED -> Res.string.library_action_retry
        PendingKind.STALE -> Res.string.library_action_rebuild
        else -> null
    }
    val reason = pending?.reason?.takeIf {
        pending.kind == PendingKind.FAILED || pending.kind == PendingKind.STALE || pending.kind == PendingKind.GRAPH_ATTENTION
    }
    InfinityPropertyRow(
        label = stringResource(Res.string.library_doc_status),
        valueContent = {
            if (pending == null) {
                Text(stringResource(Res.string.library_doc_status_indexed), style = MaterialTheme.typography.bodyMedium, color = color)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                    val motion = pending.indexMotionState()
                    if (motion != null) {
                        IndexingIndicator(motion)
                    }
                    Text(pendingStatusLabel(pending), style = MaterialTheme.typography.bodyMedium, color = color)
                }
            }
        },
        supporting = reason,
        trailing = if (action == null) {
            null
        } else {
            {
                InfinityButton(
                    text = stringResource(action),
                    onClick = { if (pending?.kind == PendingKind.FAILED) host.viewModel.retry(info.documentId) else host.viewModel.rebuild(info.documentId) },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    enabled = enabled,
                )
            }
        },
    )
}

/** 文档知识图谱状态的一行文字；文档详情“知识图谱”行与内屏页头信息行共用。 */
@Composable
internal fun documentGraphText(graph: DocumentGraphState, pending: PendingDocument?): String = when (graph) {
    DocumentGraphState.NotExtracted -> stringResource(Res.string.library_graph_state_none)
    is DocumentGraphState.Extracting -> {
        val progress = liveGraphProgress(graph.processed, graph.total, pending)
        if (progress != null) stringResource(Res.string.library_graph_state_extracting_progress, progress.first, progress.second)
        else stringResource(Res.string.library_graph_state_extracting)
    }
    is DocumentGraphState.Complete -> stringResource(Res.string.library_graph_state_complete, graph.entities, graph.relations)
    is DocumentGraphState.Partial -> stringResource(
        Res.string.library_graph_state_partial,
        graph.processed,
        graph.total,
        stringResource(
            when (graph.reason) {
                GraphStopReason.CALLS -> Res.string.library_graph_budget_calls
                GraphStopReason.OUTPUT_TOKENS -> Res.string.library_graph_budget_output
                GraphStopReason.DURATION -> Res.string.library_graph_budget_duration
            },
        ),
    )
    is DocumentGraphState.ConfirmationRequired -> stringResource(Res.string.library_graph_state_confirm)
    is DocumentGraphState.Failed -> graph.reason
}

/**
 * 详情第二段：知识图谱状态与动作（抽取、确认用量或重试）、实体标签、所属合集与合集归属。
 * 抽取中的窗口数随待处理列表实时更新。
 */
@Composable
private fun DocumentGraphRows(
    info: DocumentInsight,
    pending: PendingDocument?,
    enabled: Boolean,
    host: LibraryPageHost,
    kgHost: LibraryKgActionsHost?,
    assignmentVersion: Int,
    onOpenSubSheet: (DocumentDetailSubSheet) -> Unit,
) {
    val graph = info.graph
    val text = documentGraphText(graph, pending)
    val canEditCollections = host.collections.editable && kgHost != null
    // 所属合集与篇序随图谱状态刷新：抽取完成后文档才写入合集成员。
    val collection by produceState<KgDocumentCollectionInfo?>(null, info.documentId, graph, assignmentVersion) {
        value = try {
            withContext(Dispatchers.IO) { host.collections.info(info.documentId) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("[Library] 读取所属合集失败", failure)
            null
        }
    }
    // 合集归属在抽取前也可设置，下次抽取直接写入选定的合集。
    val assignment by produceState<KgDocumentAssignment?>(null, info.documentId, graph, assignmentVersion) {
        value = try {
            withContext(Dispatchers.IO) { host.collections.assignment(info.documentId) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("[Library] 读取合集归属失败", failure)
            null
        }
    }
    // 文档还在排队、索引或解析失败时，先处理索引本身。
    val indexBusy = pending?.kind in setOf(PendingKind.QUEUED, PendingKind.INDEXING, PendingKind.FAILED)
    val action: Pair<StringResource, () -> Unit>? = if (indexBusy) {
        null
    } else {
        when (graph) {
            DocumentGraphState.NotExtracted, is DocumentGraphState.ConfirmationRequired ->
                (if (graph is DocumentGraphState.ConfirmationRequired) Res.string.library_action_confirm_graph else Res.string.library_action_extract_graph) to
                    { host.viewModel.requestGraphExtraction(info.documentId, info.name) }
            is DocumentGraphState.Partial, is DocumentGraphState.Failed ->
                Res.string.library_action_retry_graph to { host.viewModel.retry(info.documentId) }
            // 换了模型或提示词后可重新抽取，与批量抽取走同一个用量确认；旧图谱在新结果提交前保留。
            is DocumentGraphState.Complete -> Res.string.kgc_action_reextract to {
                if (canEditCollections) onOpenSubSheet(DocumentDetailSubSheet.Reextract(info.documentId))
            }
            is DocumentGraphState.Extracting -> Res.string.library_graph_state_extracting to {}
        }
    }
    InfinityPropertyRow(
        label = stringResource(Res.string.library_graph_row),
        value = text,
        trailing = if (action == null) {
            null
        } else {
            {
                InfinityButton(
                    text = stringResource(action.first),
                    onClick = action.second,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    enabled = enabled && graph !is DocumentGraphState.Extracting,
                    modifier = Modifier.testTag("library_doc_graph_action"),
                )
            }
        },
    )
    // 尚未抽取时由上一行说明状态，不再重复一行。
    val heldEntities = remember(info.documentId) { LatestValue<List<String>>() }
    if (info.entities.isNotEmpty()) heldEntities.value = info.entities
    AnimatedVisibility(
        visible = info.entities.isNotEmpty(),
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) {
        val entities = heldEntities.value
        if (entities != null) {
            InfinityPropertyValueAligned(Modifier.padding(bottom = InfinitySpacing.Small)) {
                DocumentEntityChips(entities)
            }
        }
    }
    val currentCollection = collection
    if (currentCollection != null) {
        val ordinal = currentCollection.ordinal
        InfinityPropertyRow(
            label = stringResource(Res.string.kgc_doc_collection_row),
            value = if (ordinal != null) stringResource(Res.string.kgc_doc_collection_value, currentCollection.title, ordinal) else currentCollection.title,
            onClick = {
                if (canEditCollections) {
                    onOpenSubSheet(DocumentDetailSubSheet.CollectionSettings(currentCollection.title, currentCollection.collectionId))
                }
            },
            modifier = Modifier.testTag("library_doc_collection"),
        )
    }
    val currentAssignment = assignment
    if (currentAssignment != null) {
        val collectionTitle = currentCollection?.title
        val assignmentValue = when (currentAssignment.mode) {
            KgDocumentSetting.FOLLOW_FOLDER -> stringResource(Res.string.kda_row_follow, currentAssignment.folderCollectionTitle)
            KgDocumentSetting.COLLECTION -> if (collectionTitle != null) {
                stringResource(Res.string.kda_row_collection, collectionTitle)
            } else {
                stringResource(Res.string.kda_mode_collection)
            }
            else -> stringResource(currentAssignment.mode.rowLabelResource())
        }
        InfinityPropertyRow(
            label = stringResource(Res.string.kda_row),
            value = assignmentValue,
            onClick = {
                if (canEditCollections) {
                    onOpenSubSheet(DocumentDetailSubSheet.CollectionAssignment(info.documentId, info.name))
                }
            },
            modifier = Modifier.testTag("library_doc_assignment_row"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentEntityChips(entities: List<String>) {
    InfinityTagScrollRow(spacing = InfinitySpacing.XSmall) {
        entities.forEach { entity ->
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    entity,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = InfinitySpacing.Small, vertical = InfinitySpacing.XSmall),
                )
            }
        }
    }
}

/** 只保存最近一次非空值，供提示条退场动画期间继续显示原内容；不触发重组。 */
private class LatestValue<T : Any> {
    var value: T? = null
}

/** 窄屏正文上方的提示条：统一使用低饱和微染状态条与紧凑操作按钮。 */
@Composable
private fun DocumentAttentionBar(attention: DocumentAttention, enabled: Boolean, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val kind = when (attention) {
        DocumentAttention.INDEX_FAILED -> InfinityStatusKind.Error
        DocumentAttention.STALE -> InfinityStatusKind.Warning
        DocumentAttention.GRAPH_CONFIRM -> InfinityStatusKind.Info
    }
    InfinityStatusStrip(
        kind = kind,
        message = stringResource(documentAttentionText(attention)),
        modifier = modifier.testTag("library_doc_attention"),
        action = {
            InfinityStripActionButton(
                text = stringResource(documentAttentionAction(attention)),
                onClick = onAction,
                emphasized = attention == DocumentAttention.INDEX_FAILED,
                enabled = enabled,
                modifier = Modifier.testTag("library_doc_attention_action"),
            )
        },
    )
}

private fun documentAttentionText(attention: DocumentAttention): StringResource = when (attention) {
    DocumentAttention.INDEX_FAILED -> Res.string.library_pending_failed
    DocumentAttention.STALE -> Res.string.library_pending_stale
    DocumentAttention.GRAPH_CONFIRM -> Res.string.library_graph_state_confirm
}

private fun documentAttentionAction(attention: DocumentAttention): StringResource = when (attention) {
    DocumentAttention.INDEX_FAILED -> Res.string.library_action_retry
    DocumentAttention.STALE -> Res.string.library_action_rebuild
    DocumentAttention.GRAPH_CONFIRM -> Res.string.library_action_confirm_graph
}

/** 提示条动作复用文档页已有的 ViewModel 调用。 */
private fun LibraryViewModel.resolveAttention(attention: DocumentAttention, info: DocumentInsight) {
    when (attention) {
        DocumentAttention.INDEX_FAILED -> retry(info.documentId)
        DocumentAttention.STALE -> rebuild(info.documentId)
        DocumentAttention.GRAPH_CONFIRM -> requestGraphExtraction(info.documentId, info.name)
    }
}

// ---------------------------------------------------------------------------------------------
// 对话片段

@Composable
private fun LibraryFragmentsContent(host: LibraryPageHost, padding: PaddingValues) {
    val groups by host.viewModel.fragmentGroups.collectAsStateWithLifecycle()
    ProvideUniformRowHeight(twoLine = groups.isNotEmpty()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            if (groups.isEmpty()) item(key = "empty") { LibraryEmptyText(stringResource(Res.string.library_fragments_empty)) }
            itemsIndexed(groups, key = { _, it -> it.sessionId }) { index, group ->
                ProvideGroupedPress {
                    FragmentGroupRow(
                        group,
                        onOpen = { host.navigator.push(LibraryPageKeys.fragmentSession(group.sessionId)) },
                        modifier = Modifier.animateItem().bettboxListGroupItem(index, groups.size),
                    )
                }
            }
        }
    }
}

/** 对话片段的会话行：与设置页列表行相同的几何，副标题为智能体、片段数与最近时间。 */
@Composable
internal fun FragmentGroupRow(group: FragmentGroup, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val now = remember { System.currentTimeMillis() }
    val timeText = formatLibraryRelativeMinuteTime(group.lastAt, now)
    InfinitySettingsItem(
        icon = Icons.Rounded.Forum,
        title = group.sessionTitle ?: stringResource(Res.string.library_fragments_deleted_session),
        titleColor = if (group.sessionTitle == null) MaterialTheme.colorScheme.onSurfaceVariant else null,
        subtitleSegments = listOfNotNull(
            group.agentName,
            pluralStringResource(Res.plurals.library_fragment_count, group.fragmentCount, group.fragmentCount),
            timeText,
        ),
        singleLineTitle = true,
        subtitleMaxLines = 1,
        onClick = onOpen,
        showChevron = true,
        modifier = modifier,
    )
}

@Composable
private fun LibraryFragmentSessionPage(
    sessionId: String,
    host: LibraryPageHost,
    title: String,
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
) {
    val fragments by remember(sessionId) { host.viewModel.fragments(sessionId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    LibraryPageFrame(
        title = title,
        leading = leading,
        crumbs = crumbs,
        modifier = Modifier.testTag(LibraryTags.page("fragment_session")),
        actions = {
            if (fragments.isNotEmpty()) {
                InfinityButton(
                    text = stringResource(Res.string.library_fragments_clear),
                    onClick = { confirmClear = true },
                    variant = InfinityButtonVariant.DestructiveSurface,
                    size = InfinityButtonSize.Compact,
                )
            }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
            if (fragments.isEmpty()) item(key = "empty") { LibraryEmptyText(stringResource(Res.string.library_fragments_empty)) }
            items(fragments, key = { it.id }) { fragment ->
                Box(Modifier.animateItem()) { FragmentRow(fragment, onDelete = { host.viewModel.deleteFragment(fragment.id) }) }
            }
        }
    }
    if (confirmClear) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.library_fragments_clear_title),
            message = stringResource(Res.string.library_fragments_clear_message),
            confirmText = stringResource(Res.string.library_fragments_clear),
            onConfirm = {
                confirmClear = false
                host.viewModel.clearFragments(sessionId)
                host.navigator.back()
            },
            onCancel = { confirmClear = false },
            isDestructive = true,
        )
    }
}

@Composable
private fun FragmentRow(fragment: ConversationFragment, onDelete: () -> Unit) {
    val createdText = formatLibraryDateTime(fragment.createdAt)
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = InfinitySpacing.Large, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = InfinitySpacing.Small)) {
                Text(
                    createdText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                SelectionContainer {
                    Text(fragment.content, style = MaterialTheme.typography.bodyMedium, maxLines = 12, overflow = TextOverflow.Ellipsis)
                }
            }
            InfinityIconButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(Res.string.library_fragment_delete),
                onClick = onDelete,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 长期记忆与知识图谱

@Composable
private fun LibraryMemoryPage(
    host: LibraryPageHost,
    title: String,
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
) {
    val memoryFactory = host.memoryViewModelFactory ?: defaultLibraryMemoryViewModelFactory()
    val memory: LongTermMemoryViewModel = viewModel(factory = memoryFactory)
    val enabled by memory.enabled.collectAsStateWithLifecycle()
    val items by memory.items.collectAsStateWithLifecycle()
    val query by memory.query.collectAsStateWithLifecycle()
    val newIds by host.viewModel.newMemoryIds.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // 离开页面时清除“新”标记：停留期间角标保持可见。
    DisposableEffect(Unit) { onDispose { host.viewModel.markMemoriesSeen() } }

    LibraryPageFrame(
        title = title,
        leading = leading,
        crumbs = crumbs,
        modifier = Modifier.testTag(LibraryTags.page("memory")),
        actions = {
            InfinityIconButton(
                icon = if (searching) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = stringResource(Res.string.library_memory_search),
                onClick = {
                    if (searching) memory.setQuery("")
                    searching = !searching
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = searching, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                InfinityTextField(
                    value = query,
                    onValueChange = memory::setQuery,
                    singleLine = true,
                    placeholder = { Text(stringResource(Res.string.library_memory_search), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    textStyle = MaterialTheme.typography.bodyLarge.forInput(),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Small).keepsFocusOnTap(),
                )
            }
            AnimatedVisibility(visible = !enabled, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                val domain = MaterialTheme.infinityDomainColors
                Surface(
                    shape = InfinityShapeTokens.Medium,
                    color = domain.info.copy(alpha = 0.12f),
                    contentColor = domain.info,
                    border = BorderStroke(0.8.dp, domain.info.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.XSmall),
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(Res.string.library_memory_disabled),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityButton(
                            text = stringResource(Res.string.library_memory_enable),
                            onClick = { memory.setEnabled(true) },
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            accentOverride = domain.info,
                        )
                    }
                }
            }
            LongTermMemoryContent(
                enabled = enabled,
                items = items,
                query = query,
                onEnabledChange = memory::setEnabled,
                onOpen = { editingId = it.id },
                contentPadding = padding,
                modifier = Modifier.weight(1f),
                showToggle = false,
                newIds = newIds,
            )
        }
    }

    val editing = items.firstOrNull { it.memory.id == editingId }
    if (editingId != null && editing == null) editingId = null
    if (editing != null) {
        val source by produceState<LongTermMemorySourceLabel?>(null, editing.memory.id) {
            value = memory.sourceLabel(editing.memory, editing.agentName)
        }
        LongTermMemoryEditSheet(
            memory = editing.memory,
            source = source,
            onDismiss = { editingId = null },
            onSave = { kind, newTitle, content ->
                scope.launch { if (memory.save(editing.memory, kind, newTitle, content)) editingId = null }
            },
            onDelete = {
                editingId = null
                memory.delete(editing.memory)
            },
        )
    }
}

/** 知识图谱整页嵌入：沿用图谱页自己的顶栏与实体搜索，最左侧按钮换成资料页的展开 / 还原或返回。 */
@Composable
private fun LibraryGraphPage(host: LibraryPageHost, leading: LibraryLeading) {
    val graphFactory = host.knowledgeGraphViewModelFactory ?: defaultLibraryKnowledgeGraphViewModelFactory()
    val graphViewModel: KnowledgeGraphViewModel = viewModel(factory = graphFactory)
    val leadingButton: @Composable () -> Unit = {
        when (leading) {
            is LibraryLeading.Expand -> LibraryExpandButton(leading.expanded, leading.onToggle)
            is LibraryLeading.Back -> InfinityBackButton(onClick = leading.onBack)
        }
    }
    Box(Modifier.fillMaxSize().testTag(LibraryTags.page("graph"))) {
        CompositionLocalProvider(LocalInfinitySettingsLeading provides leadingButton) {
            KnowledgeGraphScreen(
                viewModel = graphViewModel,
                onNavigateBack = { host.navigator.back() },
                onOpenSession = host.onOpenSession,
            )
        }
    }
}
