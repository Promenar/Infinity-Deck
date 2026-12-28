package com.promenar.infinity.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_skills_subtitle
import com.promenar.infinity.resources.desktop_storage_local_folder
import com.promenar.infinity.resources.desktop_storage_manage_local
import com.promenar.infinity.resources.explorer_action_add_remote_host
import com.promenar.infinity.resources.explorer_action_manage_device_storage
import com.promenar.infinity.resources.explorer_group_env_remote
import com.promenar.infinity.resources.explorer_group_local_spaces
import com.promenar.infinity.resources.explorer_group_quick_access
import com.promenar.infinity.resources.explorer_group_smart_views
import com.promenar.infinity.resources.explorer_nav_home
import com.promenar.infinity.resources.explorer_nav_home_subtitle
import com.promenar.infinity.resources.explorer_nav_linux_subtitle
import com.promenar.infinity.resources.explorer_nav_skills
import com.promenar.infinity.resources.explorer_nav_skills_subtitle
import com.promenar.infinity.resources.explorer_smart_ask
import com.promenar.infinity.resources.explorer_smart_fragments
import com.promenar.infinity.resources.explorer_smart_graph
import com.promenar.infinity.resources.explorer_smart_memory
import com.promenar.infinity.resources.file_manager_location_library
import com.promenar.infinity.resources.hub_pane_expand
import com.promenar.infinity.resources.hub_pane_restore
import com.promenar.infinity.resources.library_archived_workspaces_count
import com.promenar.infinity.resources.library_ask_placeholder
import com.promenar.infinity.resources.library_kb_subtitle_pending
import com.promenar.infinity.resources.library_kb_subtitle_ready
import com.promenar.infinity.resources.library_location_access_lost
import com.promenar.infinity.resources.library_location_app_workspace
import com.promenar.infinity.resources.library_location_branch_worktree
import com.promenar.infinity.resources.library_location_external_mount
import com.promenar.infinity.resources.library_location_retained_session
import com.promenar.infinity.resources.library_location_shared_storage
import com.promenar.infinity.resources.library_locations_less
import com.promenar.infinity.resources.library_locations_more
import com.promenar.infinity.resources.library_page_archived_workspaces
import com.promenar.infinity.resources.library_page_transfers
import com.promenar.infinity.resources.library_remote_archivable
import com.promenar.infinity.resources.library_remote_host_missing
import com.promenar.infinity.resources.library_remote_offline
import com.promenar.infinity.resources.library_remote_online
import com.promenar.infinity.resources.library_remote_readonly
import com.promenar.infinity.resources.library_sessions_subtitle_active
import com.promenar.infinity.resources.library_sessions_subtitle_retained
import com.promenar.infinity.resources.library_transfers_active_summary
import com.promenar.infinity.resources.library_transfers_idle_summary
import com.promenar.infinity.resources.library_transfers_paused_summary
import com.promenar.infinity.resources.nav_tab_library
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityPaneHeaderTitle
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.keepsFocusOnTap
import com.promenar.infinity.ui.files.FileBreadcrumbs
import com.promenar.infinity.ui.files.gitLabel
import com.promenar.infinity.ui.files.state.FileCrumb
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.onSelectionIndicator
import com.promenar.infinity.ui.theme.selectionIndicator
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 资源管理器方案 A（Finder 语义范式）四组导航语义：快速访问、本地空间、环境与远程、智能视图。 */
internal enum class LibraryNavGroupKind {
    QUICK_ACCESS,
    LOCAL_SPACES,
    ENV_AND_REMOTE,
    SMART_VIEWS,
}

/** 左列与图标条的一项。 */
@Immutable
internal data class LibraryNavEntry(
    val key: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String? = null,
    val badge: String? = null,
    val statusDotColor: Color? = null,
    val accentAction: Boolean = false,
    val location: FileLocation? = null,
    val pinRef: FileRef? = null,
)

@Immutable
internal data class LibraryNavGroup(
    val kind: LibraryNavGroupKind,
    val title: String,
    val entries: List<LibraryNavEntry>,
    val foldable: Boolean = false,
    val footer: String? = null,
    /** 组末的操作行（例如“管理本机挂载目录”“添加远程目录”），不随折叠隐藏，点按执行 [onAction] 而不是打开页面。 */
    val action: LibraryNavEntry? = null,
    val onAction: () -> Unit = {},
)

/** 左列超过这个数量的位置折叠起来。 */
private const val VISIBLE_LOCATIONS = 8

internal fun FileLocation.navIcon(isDesktop: Boolean = false): ImageVector = when (storageKind) {
    FileLocationStorageKind.SHARED_STORAGE -> if (isDesktop) Icons.Rounded.Computer else Icons.Rounded.Smartphone
    FileLocationStorageKind.EXTERNAL_MOUNT -> Icons.Rounded.FolderOpen
    FileLocationStorageKind.SFTP_REMOTE -> if (accessLost || remoteOnline == false) Icons.Rounded.CloudOff else Icons.Rounded.Cloud
    FileLocationStorageKind.BRANCH_WORKTREE -> Icons.Rounded.AccountTree
    FileLocationStorageKind.LINUX_HOME -> Icons.Rounded.Terminal
    FileLocationStorageKind.USER_SKILLS -> Icons.Rounded.Extension
    FileLocationStorageKind.APP_PROJECT -> Icons.Rounded.Work
    FileLocationStorageKind.RETAINED_SESSION -> Icons.Rounded.Inventory2
    FileLocationStorageKind.BUILTIN -> when (kind) {
        FileLocationKind.KNOWLEDGE_BASE -> Icons.Rounded.LocalLibrary
        FileLocationKind.SESSION_WORKSPACE -> Icons.Rounded.Forum
        else -> Icons.Rounded.FolderOpen
    }
}

internal fun pinTitle(ref: FileRef): String = ref.path.trimEnd('/').substringAfterLast('/').ifEmpty { ref.path }

/**
 * 固定文件夹在侧栏的标题与副标题。会话文件夹不在位置列表里：会话根以会话名为标题、“会话文件”为副标题；
 * 子文件夹的副标题为“会话文件 · 会话名”。
 */
internal fun pinLabels(ref: FileRef, locations: LibraryLocations): Pair<String, String?> {
    val listed = locations.locations.firstOrNull { it.id == ref.locationId }
    val session = locations.sessionNames[ref.locationId]
    val parent = locations.locations.firstOrNull { it.id == "sessions" }?.title
    val root = ref.path.trimEnd('/').isEmpty()
    return when {
        listed != null -> (if (root) listed.title else pinTitle(ref)) to listed.title.takeUnless { root }
        session != null && root -> session to parent
        session != null -> pinTitle(ref) to listOfNotNull(parent, session).joinToString(" · ") // wrap-check: allow 单行省略号副标题
        else -> pinTitle(ref) to null
    }
}

@Composable
private fun FileLocation.navSubtitle(accessLostText: String, retainedSessionCount: Int = 0): String? {
    if (storageKind == FileLocationStorageKind.SFTP_REMOTE) {
        if (accessLost) return stringResource(Res.string.library_remote_host_missing)
        val mode = stringResource(if (remoteReadOnly) Res.string.library_remote_readonly else Res.string.library_remote_archivable)
        val status = when (remoteOnline) {
            true -> stringResource(Res.string.library_remote_online)
            false -> stringResource(Res.string.library_remote_offline)
            null -> null
        }
        return listOfNotNull(remoteHostAlias, mode, status)
            .joinToString(" · ") // wrap-check: allow 单行省略号副标题
            .takeIf { it.isNotBlank() }
    }
    if (accessLost) return accessLostText
    val git = gitLabel()
    val originAndName = when (storageKind) {
        FileLocationStorageKind.BUILTIN -> when (kind) {
            FileLocationKind.SESSION_WORKSPACE -> stringResource(Res.string.library_sessions_subtitle_active)
            else -> null
        }
        FileLocationStorageKind.LINUX_HOME -> stringResource(Res.string.explorer_nav_linux_subtitle)
        FileLocationStorageKind.USER_SKILLS -> stringResource(
            if (LocalPlatformCapabilities.current.supportsLocalLinuxRuntime) Res.string.explorer_nav_skills_subtitle
            else Res.string.desktop_skills_subtitle,
        )
        FileLocationStorageKind.RETAINED_SESSION -> stringResource(Res.string.library_location_retained_session)
        FileLocationStorageKind.APP_PROJECT -> listOfNotNull(
            git ?: if (storageName == null || storageName == title) stringResource(Res.string.library_location_app_workspace) else null,
            storageName?.takeIf { it != title || git != null },
        ).joinToString(" · ").takeIf { it.isNotBlank() } // wrap-check: allow 单行横滑副标题
        FileLocationStorageKind.BRANCH_WORKTREE -> git ?: stringResource(Res.string.library_location_branch_worktree)
        FileLocationStorageKind.SHARED_STORAGE -> listOfNotNull(
            stringResource(
                if (LocalPlatformCapabilities.current.isDesktop) Res.string.desktop_storage_local_folder
                else Res.string.library_location_shared_storage,
            ),
            git ?: storageName,
        ).joinToString(" · ").takeIf { it.isNotBlank() } // wrap-check: allow 单行横滑副标题
        FileLocationStorageKind.EXTERNAL_MOUNT -> listOfNotNull(
            git,
            storageName ?: stringResource(Res.string.library_location_external_mount),
        ).joinToString(" · ").takeIf { it.isNotBlank() } // wrap-check: allow 单行横滑副标题
        FileLocationStorageKind.SFTP_REMOTE -> null
    }
    return originAndName ?: git
}

/** 左列与外屏文件页共用的四组导航：快速访问、本地空间、环境与远程、智能视图。 */
@Composable
internal fun rememberLibraryNavGroups(host: LibraryPageHost): List<LibraryNavGroup> {
    val pending by host.viewModel.pending.collectAsStateWithLifecycle()
    val overview by host.viewModel.overview.collectAsStateWithLifecycle()
    val locations by host.viewModel.locations.collectAsStateWithLifecycle()
    val transferSummary by remember(host.remoteTransfers) {
        host.remoteTransfers?.summary ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val supportsLocalLinux = LocalPlatformCapabilities.current.supportsLocalLinuxRuntime
    val domain = MaterialTheme.infinityDomainColors
    val newBadge = overview?.newLongTermMemories?.takeIf { it > 0 }?.toString()
    val accessLost = stringResource(Res.string.library_location_access_lost)
    val categorized = remember(locations.locations) { categorizeLibraryLocations(locations.locations) }

    @Composable
    fun toEntry(location: FileLocation): LibraryNavEntry {
        val statusDot = if (location.storageKind == FileLocationStorageKind.SFTP_REMOTE) {
            when {
                location.accessLost || location.remoteOnline == false -> domain.signalPending
                else -> domain.signalOn
            }
        } else {
            null
        }
        return LibraryNavEntry(
            key = LibraryPageKeys.browse(FileRef(location.id, "/")),
            icon = location.navIcon(isDesktop),
            title = location.title,
            subtitle = location.navSubtitle(accessLost, categorized.retainedSessionCount),
            statusDotColor = statusDot,
            location = location,
        )
    }

    val kbLocation = categorized.knowledgeDocs
    val currentOverview = overview
    val kbSubtitle = if (currentOverview != null) {
        if (pending.isEmpty()) stringResource(Res.string.library_kb_subtitle_ready, currentOverview.indexedDocuments)
        else stringResource(Res.string.library_kb_subtitle_pending, currentOverview.indexedDocuments, pending.size)
    } else {
        null
    }
    val kbEntry = LibraryNavEntry(
        key = LibraryPageKeys.browse(FileRef(LIBRARY_LOCATION_ID, "/")),
        icon = Icons.Rounded.LocalLibrary,
        title = kbLocation?.title ?: stringResource(Res.string.file_manager_location_library),
        subtitle = kbSubtitle,
        badge = pending.size.takeIf { it > 0 }?.toString(),
        location = kbLocation,
    )
    val archivedEntry = categorized.retainedSessions.takeIf { it.isNotEmpty() }?.let { retained ->
        LibraryNavEntry(
            key = LibraryPageKeys.ARCHIVED_WORKSPACES,
            icon = Icons.Rounded.Inventory2,
            title = stringResource(Res.string.library_page_archived_workspaces),
            subtitle = pluralStringResource(Res.plurals.library_archived_workspaces_count, retained.size, retained.size),
        )
    }
    val localSpaceEntries = listOf(kbEntry) +
        categorized.projects.map { toEntry(it) } +
        listOfNotNull(categorized.sessions?.let { toEntry(it) }, archivedEntry) +
        categorized.deviceStorage.map { toEntry(it) }
    val visibleLinux = if (supportsLocalLinux) categorized.linux else null
    val linuxAndSkillsEntries = listOfNotNull(visibleLinux, categorized.skills).map { loc ->
        val base = toEntry(loc)
        when (loc.storageKind) {
            FileLocationStorageKind.USER_SKILLS -> base.copy(
                title = stringResource(Res.string.explorer_nav_skills),
            )
            else -> base
        }
    }
    val remoteMountEntries = categorized.remoteSftpMounts.map { toEntry(it) }
    val activeTransfers = transferSummary?.activeCount ?: 0
    val pausedTransfers = transferSummary?.pausedCount ?: 0
    val speedText = transferSummary?.aggregateBytesPerSecond?.let(::formatTransferSpeed)
    val transferSubtitle = when {
        activeTransfers > 0 -> listOfNotNull(
            stringResource(Res.string.library_transfers_active_summary, activeTransfers),
            speedText,
        ).joinToString(" · ") // wrap-check: allow 单行省略号副标题
        pausedTransfers > 0 -> stringResource(Res.string.library_transfers_paused_summary, pausedTransfers)
        else -> stringResource(Res.string.library_transfers_idle_summary)
    }
    val transferEntry = LibraryNavEntry(
        key = LibraryPageKeys.TRANSFERS,
        icon = Icons.Rounded.SwapVert,
        title = stringResource(Res.string.library_page_transfers),
        subtitle = transferSubtitle,
        badge = activeTransfers.takeIf { it > 0 }?.toString(),
    )
    val locationById = remember(locations.locations) { locations.locations.associateBy { it.id } }
    val pinEntries = locations.pins
        .filter { ref ->
            supportsLocalLinux || (ref.locationId != "linux:home" && ref.locationId != "linux:root")
        }
        .map { ref ->
            val (title, subtitle) = pinLabels(ref, locations)
            LibraryNavEntry(
                key = LibraryPageKeys.browse(ref),
                icon = Icons.Rounded.PushPin,
                title = title,
                subtitle = subtitle,
                location = locationById[ref.locationId],
                pinRef = ref,
            )
        }
    val homeEntry = LibraryNavEntry(
        key = LibraryPageKeys.OVERVIEW,
        icon = Icons.Rounded.Home,
        title = stringResource(Res.string.explorer_nav_home),
        subtitle = stringResource(Res.string.explorer_nav_home_subtitle),
    )

    return listOf(
        LibraryNavGroup(
            kind = LibraryNavGroupKind.QUICK_ACCESS,
            title = stringResource(Res.string.explorer_group_quick_access),
            entries = listOf(homeEntry) + pinEntries,
        ),
        LibraryNavGroup(
            kind = LibraryNavGroupKind.LOCAL_SPACES,
            title = stringResource(Res.string.explorer_group_local_spaces),
            entries = localSpaceEntries,
            foldable = true,
            action = LibraryNavEntry(
                key = LIBRARY_MOUNTS_ACTION_KEY,
                icon = Icons.Rounded.CreateNewFolder,
                title = stringResource(
                    if (isDesktop) Res.string.desktop_storage_manage_local
                    else Res.string.explorer_action_manage_device_storage,
                ),
                accentAction = true,
            ),
            onAction = host.onManageMounts,
        ),
        LibraryNavGroup(
            kind = LibraryNavGroupKind.ENV_AND_REMOTE,
            title = stringResource(Res.string.explorer_group_env_remote),
            entries = linuxAndSkillsEntries + remoteMountEntries + transferEntry,
            action = LibraryNavEntry(
                key = LIBRARY_REMOTE_MOUNT_ACTION_KEY,
                icon = Icons.Rounded.CloudUpload,
                title = stringResource(Res.string.explorer_action_add_remote_host),
                accentAction = true,
            ),
            onAction = host.onAddRemoteMount,
        ),
        LibraryNavGroup(
            kind = LibraryNavGroupKind.SMART_VIEWS,
            title = stringResource(Res.string.explorer_group_smart_views),
            entries = listOf(
                LibraryNavEntry(LibraryPageKeys.ASK, Icons.Rounded.AutoAwesome, stringResource(Res.string.explorer_smart_ask)),
                LibraryNavEntry(
                    key = LibraryPageKeys.MEMORY,
                    icon = Icons.Rounded.Psychology,
                    title = stringResource(Res.string.explorer_smart_memory),
                    badge = newBadge ?: overview?.longTermMemories?.takeIf { it > 0 }?.toString(),
                ),
                LibraryNavEntry(
                    key = LibraryPageKeys.GRAPH,
                    icon = Icons.Rounded.Hub,
                    title = stringResource(Res.string.explorer_smart_graph),
                    badge = overview?.graphEntities?.takeIf { it > 0 }?.toString(),
                ),
                LibraryNavEntry(
                    key = LibraryPageKeys.FRAGMENTS,
                    icon = Icons.Rounded.Forum,
                    title = stringResource(Res.string.explorer_smart_fragments),
                    badge = overview?.fragments?.takeIf { it > 0 }?.toString(),
                ),
            ),
        ),
    ).filter { it.entries.isNotEmpty() || it.action != null }
}

/** 内屏左列：标题、传输管理入口、添加入口、问资料与四组导航。 */
@Composable
internal fun LibraryNavColumn(host: LibraryPageHost, addMenu: @Composable () -> Unit) {
    val groups = rememberLibraryNavGroups(host)
    val selected = libraryRootKey(host.navigator.stack)
    val transferSummary by remember(host.remoteTransfers) {
        host.remoteTransfers?.summary ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    var locationsExpanded by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag(LibraryTags.NAV_COLUMN),
    ) {
        InfinityTabHeader(title = stringResource(Res.string.nav_tab_library)) {
            RemoteTransferHeaderButton(
                activeCount = transferSummary?.activeCount ?: 0,
                onClick = { host.navigator.openRoot(LibraryPageKeys.TRANSFERS) },
            )
            Spacer(Modifier.width(4.dp))
            addMenu()
        }
        LibraryAskField(
            query = host.askQuery,
            onQueryChange = host.ask.onQueryChange,
            onSearch = host.ask.onSearch,
            focusOnEnter = host.ask.focusOnEnter,
            modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Small),
        )
        val navListState = androidx.compose.foundation.lazy.rememberLazyListState()
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = navListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = InfinitySpacing.XLarge),
        ) {
            groups.forEach { group ->
                item(key = "group-${group.kind}") { LibraryNavGroupTitle(group.title) }
                if (group.kind == LibraryNavGroupKind.SMART_VIEWS) {
                    item(key = "smart-views-grid") {
                        LibrarySmartViewsGrid(
                            entries = group.entries,
                            selectedKey = selected,
                            onSelect = { key ->
                                if (key == LibraryPageKeys.ASK) host.ask.onOpen()
                                else host.navigator.openRoot(key)
                            },
                            compact = true,
                            modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.XSmall),
                        )
                    }
                    return@forEach
                }
                val folded = group.foldable && !locationsExpanded && group.entries.size > VISIBLE_LOCATIONS
                val visible = if (folded) group.entries.take(VISIBLE_LOCATIONS) else group.entries
                val twoLine = group.entries.any { it.subtitle != null }
                items(visible, key = { "nav-${group.kind}-${it.key}" }) { entry ->
                    val locationActions = host.locationActions
                    val hasContextMenu = locationActions != null && (entry.location != null || entry.pinRef != null)
                    var menuOpen by remember(entry.key) { mutableStateOf(false) }
                    Box(Modifier.animateItem()) {
                        LibraryNavRow(
                            entry,
                            selected = entry.key == selected,
                            twoLine = twoLine && entry.subtitle != null,
                            onClick = { host.navigator.openRoot(entry.key) },
                            onLongClick = if (hasContextMenu) ({ menuOpen = true }) else null,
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
                if (group.foldable && group.entries.size > VISIBLE_LOCATIONS) {
                    item(key = "fold-${group.kind}") {
                        LibraryFoldRow(
                            modifier = Modifier.animateItem(),
                            twoLine = false,
                            text = if (locationsExpanded) {
                                stringResource(Res.string.library_locations_less)
                            } else {
                                stringResource(Res.string.library_locations_more, group.entries.size - VISIBLE_LOCATIONS)
                            },
                            expanded = locationsExpanded,
                            onClick = { locationsExpanded = !locationsExpanded },
                        )
                    }
                }
                val action = group.action
                if (action != null) {
                    item(key = "action-${group.kind}") {
                        LibraryNavRow(action, selected = false, twoLine = false, onClick = group.onAction, modifier = Modifier.animateItem())
                    }
                }
            }
        }
        InfinityVerticalScrollbar(listState = navListState)
        }
    }
}

@Composable
private fun LibraryNavGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = InfinitySpacing.ScreenHorizontal + InfinitySpacing.Medium,
            end = InfinitySpacing.ScreenHorizontal,
            top = InfinitySpacing.Large,
            bottom = InfinitySpacing.XSmall,
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryNavRow(
    entry: LibraryNavEntry,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    twoLine: Boolean = entry.subtitle != null,
    onLongClick: (() -> Unit)? = null,
) {
    // 选中高亮随切换渐变，与设置页左列一致。
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.selectionIndicator(MaterialTheme.colorScheme.surface) else MaterialTheme.colorScheme.surface,
        tween(InfinityMotion.DurationShort),
        label = "nav-row-container",
    )
    val content by animateColorAsState(
        when {
            selected -> MaterialTheme.colorScheme.onSelectionIndicator
            entry.accentAction -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        tween(InfinityMotion.DurationShort),
        label = "nav-row-content",
    )
    val clickMod = if (onLongClick != null) {
        Modifier.infinityContextClickable(role = Role.Tab, onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.infinityPointerHand().clickable(role = Role.Tab, onClick = onClick)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.ScreenHorizontal)
            .clip(MaterialTheme.shapes.large)
            .background(container)
            .then(clickMod)
            .heightIn(min = navRowHeight(twoLine))
            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small)
            .testTag(LibraryTags.navItem(entry.key)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Icon(entry.icon, contentDescription = null, tint = content, modifier = Modifier.size(InfinitySpacing.RowIconSize))
            val dotColor = entry.statusDotColor
            if (dotColor != null) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(container)
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = entry.subtitle
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val badge = entry.badge
        if (badge != null) {
            Badge { Text(badge) }
        }
    }
}

@Composable
private fun LibraryFoldRow(text: String, expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, twoLine: Boolean = false) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(InfinityMotion.DurationMedium), label = "fold-arrow")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.ScreenHorizontal)
            .clip(MaterialTheme.shapes.large)
            .infinityPointerHand()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = navRowHeight(twoLine))
            .padding(horizontal = InfinitySpacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Icon(
            Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(InfinitySpacing.RowIconSize).graphicsLayer { rotationZ = rotation },
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 展开后的全空间图标轨（72dp）：保留顶部还原按钮与全部核心空间锚点，不再丢失本地与远程位置。 */
@Composable
internal fun LibraryStrip(host: LibraryPageHost) {
    val groups = rememberLibraryNavGroups(host)
    val selected = libraryRootKey(host.navigator.stack)
    val locations by host.viewModel.locations.collectAsStateWithLifecycle()
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val supportsLocalLinux = LocalPlatformCapabilities.current.supportsLocalLinuxRuntime
    val categorized = remember(locations.locations) { categorizeLibraryLocations(locations.locations) }
    val allEntries = remember(groups) { groups.flatMap { it.entries }.associateBy { it.key } }
    val stripEntries = buildList {
        allEntries[LibraryPageKeys.OVERVIEW]?.let(::add)
        allEntries[LibraryPageKeys.browse(FileRef(LIBRARY_LOCATION_ID, "/"))]?.let(::add)
        categorized.projects.firstOrNull()?.let { loc -> allEntries[LibraryPageKeys.browse(FileRef(loc.id, "/"))]?.let(::add) }
        categorized.sessions?.let { loc -> allEntries[LibraryPageKeys.browse(FileRef(loc.id, "/"))]?.let(::add) }
        allEntries[LibraryPageKeys.ARCHIVED_WORKSPACES]?.let(::add)
        categorized.deviceStorage.firstOrNull()?.let { loc -> allEntries[LibraryPageKeys.browse(FileRef(loc.id, "/"))]?.let(::add) }
        if (supportsLocalLinux) {
            categorized.linux?.let { loc -> allEntries[LibraryPageKeys.browse(FileRef(loc.id, "/"))]?.let(::add) }
        }
        categorized.skills?.let { loc -> allEntries[LibraryPageKeys.browse(FileRef(loc.id, "/"))]?.let(::add) }
        categorized.remoteSftpMounts.firstOrNull()?.let { loc -> allEntries[LibraryPageKeys.browse(FileRef(loc.id, "/"))]?.let(::add) }
        allEntries[LibraryPageKeys.TRANSFERS]?.let(::add)
    }.distinctBy { it.key }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .testTag(LibraryTags.STRIP),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
    ) {
        Spacer(Modifier.size(InfinitySpacing.Small))
        stripEntries.forEach { entry ->
            val isSelected = entry.key == selected
            Box(
                Modifier
                    .size(InfinitySpacing.MinimumTouchTarget)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.selectionIndicator(MaterialTheme.colorScheme.surface) else MaterialTheme.colorScheme.surface,
                    )
                    .infinityPointerHand()
                    .clickable(role = Role.Tab, onClick = { host.navigator.openRoot(entry.key) })
                    .semantics { contentDescription = entry.title }
                    .testTag(LibraryTags.navItem(entry.key)),
                contentAlignment = Alignment.Center,
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Icon(
                        entry.icon,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.onSelectionIndicator else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val dotColor = entry.statusDotColor
                    if (dotColor != null) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
                val numericBadge = entry.badge?.takeIf { it.all(Char::isDigit) }
                if (numericBadge != null) {
                    Badge(Modifier.align(Alignment.TopEnd)) { Text(numericBadge) }
                }
            }
        }
    }
}

/** 2×2 智能视图网格卡片（问资料 / 记忆 / 图谱 / 片段），外屏主页采用 52dp 标准规格，内屏窄左侧栏采用 48dp 紧凑规格。 */
@Composable
internal fun LibrarySmartViewsGrid(
    entries: List<LibraryNavEntry>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val gap = if (compact) InfinitySpacing.Small else 10.dp
    val minHeight = if (compact) InfinitySpacing.RowSingleLineHeight else 52.dp
    val corner = if (compact) InfinityShapeTokens.Medium else InfinityShapeTokens.Field
    val horizontalPadding = if (compact) 10.dp else 14.dp
    val verticalPadding = if (compact) 10.dp else 12.dp
    val contentGap = if (compact) 6.dp else InfinitySpacing.Small
    val iconSize = if (compact) 16.dp else 18.dp
    val titleStyle = if (compact) {
        MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
    } else {
        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    }
    val badgeStyle = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium)
        .copy(fontFeatureSettings = "tnum")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                pair.forEach { entry ->
                    val active = entry.key == selectedKey
                    Surface(
                        onClick = { onSelect(entry.key) },
                        shape = corner,
                        color = if (active) scheme.selectionIndicator(scheme.surfaceContainer) else scheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (active) 1.dp else 0.5.dp,
                            color = if (active) scheme.primary.copy(alpha = 0.65f) else scheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = minHeight)
                            .testTag(LibraryTags.navItem(entry.key)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(contentGap),
                        ) {
                            Icon(
                                entry.icon,
                                contentDescription = null,
                                tint = if (active) scheme.onSelectionIndicator else scheme.primary,
                                modifier = Modifier.size(iconSize),
                            )
                            Text(
                                text = entry.title,
                                style = titleStyle,
                                color = if (active) scheme.onSelectionIndicator else scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val count = entry.badge
                            if (count != null) {
                                Text(
                                    text = count,
                                    style = badgeStyle,
                                    color = if (active) scheme.onSelectionIndicator.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** 问资料输入框：与全站搜索同一原子组件，输入即在右列（外屏为整页）显示关键词结果，按搜索键语义检索并作答。 */
@Composable
internal fun LibraryAskField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    /** 获得焦点时调用：外屏首页借此进入结果页。 */
    onFocused: (() -> Unit)? = null,
    /** 为 true 时进入组合后请求焦点并复位，用于从首页接过输入。 */
    focusOnEnter: MutableState<Boolean>? = null,
) {
    val focusManager = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(focusOnEnter?.value) {
        if (focusOnEnter?.value == true) {
            focusOnEnter.value = false
            runCatching { requester.requestFocus() }
        }
    }
    InfinitySearchBar(
        value = query,
        onValueChange = onQueryChange,
        // 按搜索键后收起键盘，让答案与结果露出来。
        onSearch = {
            focusManager.clearFocus()
            onSearch()
        },
        placeholder = stringResource(Res.string.library_ask_placeholder),
        // 整条搜索框（含清空按钮）点按时保持焦点，框外点按才退出输入。
        modifier = modifier.keepsFocusOnTap(),
        fieldModifier = Modifier
            .testTag(LibraryTags.ASK_FIELD)
            .focusRequester(requester)
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() },
    )
}

/** 展开 / 还原按钮，外观与对话页、剧场页顶栏统一：未展开为收起侧栏图标（MenuOpen），展开后为打开侧栏图标（Menu）。 */
@Composable
internal fun LibraryExpandButton(expanded: Boolean, onClick: () -> Unit) {
    InfinityIconButton(
        onClick = onClick,
        modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget).testTag(LibraryTags.EXPAND),
    ) {
        Icon(
            imageVector = if (expanded) Icons.Rounded.Menu else Icons.AutoMirrored.Rounded.MenuOpen,
            contentDescription = stringResource(if (expanded) Res.string.hub_pane_restore else Res.string.hub_pane_expand),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 内屏右列的页面层级路径：[titles] 自根页面到当前页，点某一级回到那一层（下标同 [titles]）。 */
internal class LibraryCrumbs(val titles: List<String>, val onGo: (Int) -> Unit)

/**
 * 资料页右列与外屏子页的页头：最左侧为展开 / 还原（内屏）或返回（外屏），然后是标题。
 * [crumbs] 给出时页头下方是与文件夹列表相同的路径条，上级可点；内屏页头不放返回图标。
 */
@Composable
internal fun LibraryPageHeader(
    title: String,
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
    modifier: Modifier = Modifier,
    meta: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = InfinitySpacing.XSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (leading) {
                is LibraryLeading.Expand -> LibraryExpandButton(leading.expanded, leading.onToggle)
                is LibraryLeading.Back -> InfinityBackButton(onClick = leading.onBack)
            }
            Spacer(Modifier.width(InfinitySpacing.XSmall))
            if (leading is LibraryLeading.Expand) {
                // 内屏右列是左列的下级：16sp 标题加信息行，视觉重心留给左列一级标题。
                InfinityPaneHeaderTitle(title = title, meta = meta, modifier = Modifier.weight(1f))
            } else {
                InfinityHeaderTitle(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            actions()
        }
        if (crumbs != null && crumbs.titles.size > 1) {
            FileBreadcrumbs(
                crumbs = crumbs.titles.mapIndexed { index, crumb -> FileCrumb(crumb, index.toString()) },
                onGo = { index -> index.toIntOrNull()?.let(crumbs.onGo) },
                modifier = Modifier.fillMaxWidth().padding(start = InfinitySpacing.Small, end = InfinitySpacing.XSmall),
                tagPrefix = LibraryTags.CRUMB,
            )
        }
    }
}

/** 外屏“文件”页的分类位置与已固定项：本机工作区与文件、远程存储（SFTP）与已固定快捷入口，长按条目打开黑曜石管理菜单。 */
@Composable
internal fun LibraryLocationRows(host: LibraryPageHost, dashboard: Boolean = false) {
    val groups = rememberLibraryNavGroups(host)
    val locationActions = host.locationActions
    groups.filter {
        it.kind == LibraryNavGroupKind.LOCAL_SPACES || it.kind == LibraryNavGroupKind.ENV_AND_REMOTE ||
            (!dashboard && it.kind == LibraryNavGroupKind.QUICK_ACCESS)
    }.forEach { group ->
        val entries = if (group.kind == LibraryNavGroupKind.QUICK_ACCESS) {
            group.entries.filter { it.pinRef != null }
        } else {
            group.entries
        }
        if (entries.isEmpty() && group.action == null) return@forEach
        var expanded by rememberSaveable(group.kind) { mutableStateOf(false) }
        val foldable = dashboard && entries.size > VISIBLE_LOCATIONS
        InfinitySettingsSection(title = group.title, footer = group.footer) {
            val row: @Composable (LibraryNavEntry) -> Unit = { entry ->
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
            if (foldable) {
                entries.take(VISIBLE_LOCATIONS).forEach { row(it) }
                AnimatedVisibility(expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                    Column { entries.drop(VISIBLE_LOCATIONS).forEach { row(it) } }
                }
                LibraryFoldRow(
                    text = if (expanded) stringResource(Res.string.library_locations_less)
                        else stringResource(Res.string.library_locations_more, entries.size - VISIBLE_LOCATIONS),
                    expanded = expanded, onClick = { expanded = !expanded },
                )
            } else {
                entries.forEach { row(it) }
            }
            val action = group.action
            if (action != null) {
                InfinitySettingsItem(
                    icon = action.icon,
                    title = action.title,
                    onClick = group.onAction,
                    showChevron = true,
                    singleLineTitle = true,
                    modifier = Modifier.testTag(LibraryTags.navItem(action.key)),
                )
            }
        }
    }
}

/** 位置分组末“管理本机挂载目录”操作行的标识，只用于测试标签。 */
internal const val LIBRARY_MOUNTS_ACTION_KEY = "action:mounts"

/** 远程存储分组末“添加远程目录”操作行的标识，只用于测试标签。 */
internal const val LIBRARY_REMOTE_MOUNT_ACTION_KEY = "action:remote_mounts"

/** 导航行高：单行为最小触控高度；双行为标题加一行小字再加上下内边距。 */
private fun navRowHeight(twoLine: Boolean) = if (twoLine) NAV_ROW_TWO_LINE_HEIGHT else InfinitySpacing.MinimumTouchTarget

private val NAV_ROW_TWO_LINE_HEIGHT = 56.dp
