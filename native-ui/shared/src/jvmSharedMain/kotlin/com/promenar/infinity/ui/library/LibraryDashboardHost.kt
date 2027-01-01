package com.promenar.infinity.ui.library

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.storage.RemoteTransferState
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinitySpacing
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LibraryHome(host: LibraryPageHost, addMenu: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().testTag(LibraryTags.page("home"))) {
        InfinityTabHeader(title = stringResource(Res.string.nav_tab_library)) {
            LibraryDashboardTools(host, phone = true)
            addMenu()
        }
        LibraryAskField(
            query = host.askQuery, onQueryChange = host.ask.onQueryChange, onSearch = host.ask.onSearch,
            modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 7.dp),
            onFocused = host.ask.onOpen,
        )
        Box(Modifier.weight(1f)) {
            val padding = libraryContentPadding()
            LibraryOverviewContent(
                host,
                PaddingValues(
                    start = 12.dp, end = 12.dp, top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + LocalHomeBottomInset.current,
                ),
            )
        }
    }
}

@Composable
internal fun LibraryDashboardTools(host: LibraryPageHost, phone: Boolean) {
    val summary by remember(host.remoteTransfers) {
        host.remoteTransfers?.summary ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    if (phone) {
        InfinityIconButton(
            Icons.Rounded.FolderOpen, stringResource(Res.string.library_dashboard_places),
            { host.navigator.push(LibraryPageKeys.FILES) }, variant = InfinityIconButtonVariant.Surface,
        )
    } else {
        InfinityIconButton(Icons.Rounded.Search, stringResource(Res.string.library_page_ask), host.ask.onOpen)
    }
    Spacer(Modifier.width(5.dp))
    RemoteTransferHeaderButton(summary?.activeCount ?: 0, { host.navigator.push(LibraryPageKeys.TRANSFERS) })
    Spacer(Modifier.width(4.dp))
}

/** 由资料页持有选中日期的最后一屏。离开概览停查，换日或退出资料页释放。 */
@Composable
internal fun rememberLibraryDayTimeline(vm: LibraryViewModel, epochDay: Long?): StateFlow<LibraryTimeline?>? {
    if (epochDay == null) return null
    return key(vm, epochDay) {
        val scope = rememberCoroutineScope()
        remember {
            val day = LocalDate.ofEpochDay(epochDay)
            vm.additionsFor(day, 5).map { LibraryTimeline(day, it) }
                .stateIn(scope, SharingStarted.WhileSubscribed(), null)
        }
    }
}

@Composable
internal fun LibraryOverviewContent(host: LibraryPageHost, padding: PaddingValues) {
    // 只在概览可见时更新相对时间，后台或离开页面停止订阅。
    val now by remember {
        flow {
            while (true) {
                val time = System.currentTimeMillis()
                emit(time)
                delay(60_000 - time % 60_000)
            }
        }
    }.collectAsStateWithLifecycle(initialValue = remember { System.currentTimeMillis() })
    val vm = host.viewModel
    val overview by vm.overview.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val latest by vm.additions.collectAsStateWithLifecycle()
    val week by vm.week.collectAsStateWithLifecycle()
    val busy by vm.busyDocuments.collectAsStateWithLifecycle()
    val cited by vm.recentCited.collectAsStateWithLifecycle()
    val tasks by remember(host.remoteTransfers) {
        host.remoteTransfers?.tasks ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val nav = host.navigator
    val phone = !nav.twoPane
    val paneTransitioning = LocalPaneTransitioning.current
    // 两栏展开期间延后呈现“快捷固定与位置”纵向展开，避免与横向宽度重排同帧碰撞。
    val showPlaces = phone || (nav.expanded && !paneTransitioning)
    val locations by vm.locations.collectAsStateWithLifecycle()
    val hasRemote = remember(locations.locations, tasks) {
        locations.locations.any { it.storageKind == FileLocationStorageKind.SFTP_REMOTE } ||
            tasks.any { it.state.isActiveTransfer() || it.state == RemoteTransferState.PAUSED }
    }
    val selected = host.selectedLibraryDay.value
    val day = week?.firstOrNull { it.date.toEpochDay() == selected }?.date
    // 返回首帧直接读取已有快照。切换日期时，标题与文档随同一份结果更新。
    val filtered = if (day != null) host.selectedTimeline?.collectAsStateWithLifecycle()?.value else null
    val timeline = filtered ?: latest?.let { LibraryTimeline(null, it) }
    val groups = rememberLibraryNavGroups(host)
    val pins = remember(groups) {
        groups.firstOrNull { it.kind == LibraryNavGroupKind.QUICK_ACCESS }?.entries.orEmpty().filter { it.pinRef != null }
    }
    val previewProvider: @Composable (String) -> String? = remember(vm) {
        { id ->
            val snippet by remember(vm, id) { vm.preview(id) }.collectAsStateWithLifecycle(null)
            snippet
        }
    }
    val openEntry: (String) -> Unit = remember(nav, host.ask) {
        { key ->
            when (key) {
                LibraryPageKeys.ASK -> host.ask.onOpen()
                LibraryPageKeys.FILES -> nav.push(LibraryPageKeys.RECENT)
                LibraryPageKeys.MEMORY, LibraryPageKeys.GRAPH, LibraryPageKeys.FRAGMENTS -> nav.openSection(key)
                else -> nav.push(key)
            }
        }
    }
    val selectDay: (LocalDate?) -> Unit = remember(host.selectedLibraryDay) {
        { host.selectedLibraryDay.value = it?.toEpochDay() }
    }
    LibraryDashboard(
        padding = padding, phone = phone, now = now, overview = overview, latest = latest, week = week.orEmpty(),
        desktop = LocalPlatformCapabilities.current.isDesktop, showLocations = showPlaces,
        timeline = timeline, pending = pending, busy = busy, cited = cited,
        preview = previewProvider,
        open = openEntry,
        selectDay = selectDay,
        resolve = vm::resolve,
        pins = if (pins.isEmpty()) null else ({ LibraryQuickPins(pins, nav::push, host.locationActions) }),
        locations = { LibraryLocationRows(host, dashboard = true) },
        remote = if (!hasRemote) null else ({ LibraryRemoteStatusCard(host) }),
    )
}

@Composable
internal fun LibraryQuickPins(pins: List<LibraryNavEntry>, open: (String) -> Unit, actions: LibraryLocationActions?) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.PushPin, stringResource(Res.string.library_group_pins), Modifier.size(17.dp), tint = colors.onSurfaceVariant)
        Spacer(Modifier.width(9.dp))
        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(pins, key = { it.key }) { entry ->
                var expanded by remember { mutableStateOf(false) }
                val shape = RoundedCornerShape(12.dp)
                Box {
                    Row(
                        Modifier.clip(shape).background(colors.surfaceContainerLowest)
                            .border(.7.dp, colors.outlineVariant.copy(.75f), shape)
                            .infinityContextClickable(role = Role.Button, onClick = { open(entry.key) },
                                onLongClick = if (actions == null) null else ({ expanded = true }))
                            .padding(horizontal = 13.dp, vertical = 9.dp).testTag(LibraryTags.navItem(entry.key)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Folder, null, Modifier.size(17.dp), tint = colors.primary)
                        Spacer(Modifier.width(7.dp))
                        LibraryLine(entry.title, Modifier.widthIn(max = 160.dp), 13, FontWeight.Medium)
                    }
                    if (actions != null) {
                        InfinityDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            LibraryLocationContextMenuItems(entry.title, entry.location, entry.pinRef, actions, dismiss = { expanded = false })
                        }
                    }
                }
            }
        }
    }
}

/** 资料目录提供完整索引数和原有的修改时间排序，首页展开时保留加入时间口径。 */
@Composable
internal fun LibraryRecentContent(host: LibraryPageHost, padding: PaddingValues, day: LocalDate? = null) {
    val vm = host.viewModel
    val overview by vm.overview.collectAsStateWithLifecycle()
    var updated by rememberSaveable(day) { mutableStateOf(false) }
    var limit by rememberSaveable(day) { mutableIntStateOf(50) }
    val feed = remember(vm, day, updated, limit) {
        if (updated) vm.recent else vm.additionsFor(day, limit + 1)
    }
    val current by key(updated) { feed.collectAsStateWithLifecycle(initialValue = null) }
    val rows = remember(current, limit) { current.orEmpty().take(limit) }
    Column(Modifier.fillMaxSize()) {
        if (day == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.ScreenHorizontal),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityScrollingLine(Modifier.weight(1f)) {
                    LibraryLine(stringResource(Res.string.library_dashboard_indexed, overview?.indexedDocuments?.let(::libraryGrouped) ?: "–"),
                        weight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                }
                InfinityButton(
                    stringResource(Res.string.library_dashboard_open_files),
                    { host.navigator.push(LibraryPageKeys.browse(LibraryViewModel.LIBRARY_ROOT)) },
                    size = InfinityButtonSize.Compact, icon = Icons.Rounded.FolderOpen,
                )
            }
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(false, stringResource(Res.string.library_recent_title)),
                    InfinitySegment(true, stringResource(Res.string.library_dashboard_updated)),
                ),
                selected = updated, onSelect = { updated = it }, compact = true, fillWidth = true,
                modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 8.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            if (rows.isEmpty() && current != null) item("empty") {
                LibraryEmptyText(stringResource(if (day == null) Res.string.library_recent_empty else Res.string.library_dashboard_no_day))
            }
            itemsIndexed(rows, key = { _, doc -> doc.documentId }) { index, doc ->
                ProvideGroupedPress {
                    Box(Modifier.animateItem().bettboxListGroupItem(index, rows.size)) {
                        DocumentRow(doc, added = !updated, onOpen = { host.navigator.push(LibraryPageKeys.document(doc.documentId)) })
                    }
                }
            }
            if (current.orEmpty().size > limit) item("more") {
                InfinityButton(stringResource(Res.string.library_dashboard_more), { limit += 50 }, Modifier.fillMaxWidth())
            }
        }
    }
}
