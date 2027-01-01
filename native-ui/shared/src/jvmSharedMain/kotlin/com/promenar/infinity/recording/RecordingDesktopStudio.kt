@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.recording

import com.promenar.infinity.ui.common.FloatingBatchMark
import com.promenar.infinity.ui.common.floatingBatchSurface
import androidx.compose.animation.Crossfade
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Widgets
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.LocalHomeBottomInset
import com.promenar.infinity.ui.common.HomeSectionLabel
import com.promenar.infinity.ui.common.FloatingList
import com.promenar.infinity.ui.common.floatingSelection
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.resources.recording_add_tile
import com.promenar.infinity.resources.recording_home_all
import com.promenar.infinity.resources.recording_home_organized
import com.promenar.infinity.resources.recording_home_pending
import com.promenar.infinity.resources.recording_home_long_form
import com.promenar.infinity.resources.recording_home_filter
import com.promenar.infinity.resources.recording_home_search
import com.promenar.infinity.resources.recording_selection_hidden
import com.promenar.infinity.resources.recording_selection_item
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewSidebar
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_actions
import com.promenar.infinity.resources.recording_audio_syncing
import com.promenar.infinity.resources.recording_audio_text_only
import com.promenar.infinity.resources.recording_cancel
import com.promenar.infinity.resources.recording_desktop_batch_select
import com.promenar.infinity.resources.recording_desktop_collapse_sidebar
import com.promenar.infinity.resources.recording_desktop_expand_sidebar
import com.promenar.infinity.resources.recording_desktop_options
import com.promenar.infinity.resources.recording_desktop_reveal_in_finder
import com.promenar.infinity.resources.recording_desktop_sidebar_title
import com.promenar.infinity.resources.recording_discard
import com.promenar.infinity.resources.recording_export_action
import com.promenar.infinity.resources.recording_has_summary
import com.promenar.infinity.resources.recording_organize_history_failed
import com.promenar.infinity.resources.recording_organize_history_running
import com.promenar.infinity.resources.recording_organized
import com.promenar.infinity.resources.recording_original_audio
import com.promenar.infinity.resources.recording_paused
import com.promenar.infinity.resources.recording_raw
import com.promenar.infinity.resources.recording_rename_title
import com.promenar.infinity.resources.recording_resume
import com.promenar.infinity.resources.recording_running
import com.promenar.infinity.resources.recording_search
import com.promenar.infinity.resources.recording_search_empty
import com.promenar.infinity.resources.recording_selection_all
import com.promenar.infinity.resources.recording_selection_clear
import com.promenar.infinity.resources.recording_selection_count
import com.promenar.infinity.resources.recording_selection_exit
import com.promenar.infinity.resources.recording_selection_results
import com.promenar.infinity.resources.recording_start
import com.promenar.infinity.resources.recording_today
import com.promenar.infinity.resources.recording_ui_delete
import com.promenar.infinity.resources.recording_ui_delete_confirm
import com.promenar.infinity.resources.recording_ui_interrupted
import com.promenar.infinity.resources.recording_ui_no_history
import com.promenar.infinity.resources.recording_yesterday
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMenuTouch
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.rememberPanelTabPagerState
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal val RecordingDesktopMasterDetailMinWidth: Dp = 820.dp
internal val RecordingDesktopMasterDetailMinHeight: Dp = 480.dp
internal val RecordingDesktopWideSidebarBreakpoint: Dp = 1120.dp
internal val RecordingDesktopSidebarWideWidth: Dp = 296.dp
internal val RecordingDesktopSidebarCompactWidth: Dp = 276.dp
internal val RecordingDesktopStudioDualPaneMinWidth: Dp = 720.dp
internal val RecordingDesktopHeaderHeight: Dp = 64.dp

/** 桌面端录音工作台响应式布局契约，用于双栏主从切分与单测断言。 */
internal data class RecordingDesktopLayoutMetrics(
    val useMasterDetail: Boolean,
    val sidebarVisible: Boolean,
    val sidebarWidthDp: Float,
    val rightPaneWidthDp: Float,
    val useDualPaneStudio: Boolean,
)

/**
 * 计算桌面端录音工作台布局：
 * - 内容区达到 820×480dp 时启用「左侧常驻录音目录 + 右侧全宽录音工作台」主从双栏；
 * - 常规桌面宽窗侧栏宽 296dp，紧凑桌面窗（820..1120dp）侧栏收紧为 276dp 保持常驻；
 * - 右侧工作台宽度 ≥ 720dp 时启用 45% 逐字稿 | 55% 整理稿并排双栏，否则平滑收敛为合并单行页签栏。
 */
internal fun resolveDesktopRecordingLayout(
    availableWidthDp: Float,
    availableHeightDp: Float,
    sidebarCollapsed: Boolean,
): RecordingDesktopLayoutMetrics {
    val useMasterDetail = availableWidthDp >= RecordingDesktopMasterDetailMinWidth.value &&
        availableHeightDp >= RecordingDesktopMasterDetailMinHeight.value
    if (!useMasterDetail) {
        return RecordingDesktopLayoutMetrics(
            useMasterDetail = false,
            sidebarVisible = false,
            sidebarWidthDp = 0f,
            rightPaneWidthDp = availableWidthDp.coerceAtLeast(0f),
            useDualPaneStudio = availableWidthDp >= 600f && availableHeightDp >= 480f,
        )
    }
    val sidebarWidthDp = if (availableWidthDp >= RecordingDesktopWideSidebarBreakpoint.value) {
        RecordingDesktopSidebarWideWidth.value
    } else {
        RecordingDesktopSidebarCompactWidth.value
    }
    val sidebarVisible = !sidebarCollapsed
    val rightPaneWidthDp = if (sidebarVisible) {
        (availableWidthDp - sidebarWidthDp - 1f).coerceAtLeast(0f)
    } else {
        availableWidthDp.coerceAtLeast(0f)
    }
    return RecordingDesktopLayoutMetrics(
        useMasterDetail = true,
        sidebarVisible = sidebarVisible,
        sidebarWidthDp = sidebarWidthDp,
        rightPaneWidthDp = rightPaneWidthDp,
        useDualPaneStudio = rightPaneWidthDp >= RecordingDesktopStudioDualPaneMinWidth.value,
    )
}

/** 桌面端主从双栏默认选中策略：优先保持既有合法选择，其次选中活跃录音，否则选中最新一条录音。 */
internal fun resolveDesktopRecordingSelectionId(
    stateReady: Boolean,
    currentSelectedId: String?,
    activeId: String?,
    sessions: List<RecordingSession>,
): String? {
    if (!stateReady) return currentSelectedId
    if (currentSelectedId != null && sessions.any { it.id == currentSelectedId }) {
        return currentSelectedId
    }
    if (activeId != null && sessions.any { it.id == activeId }) {
        return activeId
    }
    return sessions.firstOrNull()?.id
}

/** 桌面端主从双栏删除当前选中录音后的无缝补位策略：优先选相邻下一条，再退回上一条。 */
internal fun resolveDesktopRecordingAfterDelete(
    deletedId: String,
    sessions: List<RecordingSession>,
    activeId: String?,
): String? {
    val remaining = sessions.filter { it.id != deletedId }
    if (remaining.isEmpty()) return null
    if (activeId != null && activeId != deletedId && remaining.any { it.id == activeId }) {
        return activeId
    }
    val oldIndex = sessions.indexOfFirst { it.id == deletedId }.coerceAtLeast(0)
    return remaining.getOrNull(oldIndex)?.id ?: remaining.last().id
}

/**
 * macOS 桌面端原生主从双栏「录音工作台」：
 * - 左侧常驻 296/276dp 录音目录（64dp 顶栏、原地单行展开搜索、紧凑开始录音 CTA / 活跃计时卡、右键菜单与批量管理）；
 * - 右侧全宽录音工作台（64dp 对齐顶栏含侧栏折叠开关、全宽波形条、宽窗 45%/55% 并排双栏或紧凑窗合并 48dp 页签栏）。
 */
@Composable
internal fun DesktopRecordingMasterDetailLayout(
    metrics: RecordingDesktopLayoutMetrics,
    sidebarCollapsed: Boolean,
    onToggleSidebar: () -> Unit,
    state: RecordingScreenState,
    view: RecordingView,
    organized: Boolean,
    historyList: LazyListState,
    historyQuery: String,
    onHistoryQueryChange: (String) -> Unit,
    selecting: Boolean,
    selectedIds: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onExitSelection: () -> Unit,
    onDeleteSelection: () -> Unit,
    deleting: Boolean,
    animationsEnabled: Boolean,
    onMode: () -> Unit,
    onSelect: (RecordingSession) -> Unit,
    onStart: () -> Unit,
    onReturnActive: () -> Unit,
    onOrganizedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onConsent: () -> Unit,
    recordOverflowDropdown: (@Composable (Boolean, () -> Unit) -> Unit)?,
    onRename: () -> Unit,
    onRenameSession: (RecordingSession) -> Unit,
    onDeleteSession: (RecordingSession) -> Unit,
    onExportSession: ((RecordingSession) -> Unit)?,
    onRevealSessionInFinder: ((RecordingSession) -> Unit)?,
    onSelectLanguage: (RecordingLanguage) -> Unit,
    onExport: (() -> Unit)?,
    transcriptDropdown: @Composable () -> Unit,
    transcriptBanners: @Composable () -> Unit,
    speakerTools: @Composable () -> Unit,
    onPlay: (Long) -> Unit,
    onTogglePlayback: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onResumeCapture: () -> Unit,
    onSwitchInputDevice: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit,
    onContinue: () -> Unit,
    onDiscard: () -> Unit,
    onOrganize: () -> Unit,
    onRetryOrganize: () -> Unit,
    onCancelOrganize: () -> Unit,
    onSwitchToLocal: () -> Unit,
    onSpeakerSelect: (RecordingSpeakerSelection) -> Unit,
    editor: RecordingInlineEditor?,
    historySessions: StateFlow<List<RecordingSession>>? = null,
    liveDurationMs: StateFlow<Long>? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val motionEnabled = animationsEnabled && !LocalDesktopReduceMotion.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background,
        contentColor = scheme.onBackground,
    ) {
    Row(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = metrics.sidebarVisible,
            enter = if (motionEnabled) {
                expandHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                    fadeIn(tween(InfinityMotion.DurationShort))
            } else {
                EnterTransition.None
            },
            exit = if (motionEnabled) {
                shrinkHorizontally(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) +
                    fadeOut(tween(InfinityMotion.DurationShort))
            } else {
                ExitTransition.None
            },
        ) {
            Row(modifier = Modifier.fillMaxHeight()) {
                RecordingHomeDirectory(
                    widthDp = metrics.sidebarWidthDp.dp,
                    state = state,
                    selectedSessionId = view.current?.id,
                    listState = historyList,
                    query = historyQuery,
                    onQueryChange = onHistoryQueryChange,
                    selecting = selecting,
                    selectedIds = selectedIds,
                    onSelectionChange = onSelectionChange,
                    onExitSelection = onExitSelection,
                    onDeleteSelection = onDeleteSelection,
                    enabled = !deleting,
                    motionEnabled = motionEnabled,
                    onOpenSettings = {
                        onExitSelection()
                        onMode()
                    },
                    onStart = {
                        onExitSelection()
                        onStart()
                    },
                    onReturnActive = {
                        onExitSelection()
                        onReturnActive()
                    },
                    onSelect = onSelect,
                    onRenameSession = onRenameSession,
                    onDeleteSession = onDeleteSession,
                    onExportSession = onExportSession,
                    onRevealSessionInFinder = onRevealSessionInFinder,
                    historySessions = historySessions,
                    liveDurationMs = liveDurationMs,
                )
                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("recording_desktop_studio"),
        ) {
            DesktopRecordingStudioPane(
                view = view,
                organized = organized,
                dualPane = metrics.useDualPaneStudio,
                sidebarCollapsed = sidebarCollapsed,
                onToggleSidebar = onToggleSidebar,
                onMode = onMode,
                onStart = onStart,
                onOrganizedChange = onOrganizedChange,
                onEdit = onEdit,
                onConsent = onConsent,
                recordOverflowDropdown = recordOverflowDropdown,
                onRename = onRename,
                onSelectLanguage = onSelectLanguage,
                onExport = onExport,
                transcriptDropdown = transcriptDropdown,
                transcriptBanners = transcriptBanners,
                speakerTools = speakerTools,
                onPlay = onPlay,
                onTogglePlayback = onTogglePlayback,
                onPlaybackSpeedChange = onPlaybackSpeedChange,
                onResumeCapture = onResumeCapture,
                onSwitchInputDevice = onSwitchInputDevice,
                onSeek = onSeek,
                onSeekFinished = onSeekFinished,
                onPauseResume = onPauseResume,
                onFinish = onFinish,
                onContinue = onContinue,
                onDiscard = onDiscard,
                onReturnActive = onReturnActive,
                onOrganize = onOrganize,
                onRetryOrganize = onRetryOrganize,
                onCancelOrganize = onCancelOrganize,
                onSwitchToLocal = onSwitchToLocal,
                onSpeakerSelect = onSpeakerSelect,
                editor = editor,
                deleting = deleting,
            )

        }
    }
    }
}

@Composable
internal fun RecordingHomeDirectory(
    widthDp: Dp,
    state: RecordingScreenState,
    selectedSessionId: String?,
    listState: LazyListState,
    query: String,
    onQueryChange: (String) -> Unit,
    selecting: Boolean,
    selectedIds: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onExitSelection: () -> Unit,
    onDeleteSelection: () -> Unit,
    enabled: Boolean,
    motionEnabled: Boolean,
    onOpenSettings: () -> Unit,
    onStart: () -> Unit,
    onReturnActive: () -> Unit,
    onSelect: (RecordingSession) -> Unit,
    onRenameSession: (RecordingSession) -> Unit,
    onDeleteSession: (RecordingSession) -> Unit,
    onExportSession: ((RecordingSession) -> Unit)?,
    onRevealSessionInFinder: ((RecordingSession) -> Unit)?,
    sidebar: Boolean = true,
    onBack: (() -> Unit)? = null,
    onAddTile: (() -> Unit)? = null,
    historySessions: StateFlow<List<RecordingSession>>? = null,
    liveDurationMs: StateFlow<Long>? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val focus = LocalFocusManager.current
    val searchRequester = remember { FocusRequester() }
    var searchActive by rememberSaveable { mutableStateOf(query.isNotBlank()) }
    var filter by rememberSaveable { mutableStateOf(RecordingHomeFilter.All) }
    var filterOpen by remember { mutableStateOf(false) }
    val filters = listOf(
        stringResource(Res.string.recording_home_all),
        stringResource(Res.string.recording_home_organized),
        stringResource(Res.string.recording_home_pending),
        stringResource(Res.string.recording_home_long_form),
    )
    val iconSize = if (sidebar) InfinityIconButtonSize.Compact else InfinityIconButtonSize.Standard
    var lastQuery by rememberSaveable { mutableStateOf(query) }
    var lastFilter by rememberSaveable { mutableStateOf(filter) }
    LaunchedEffect(query, filter) {
        if (query != lastQuery || filter != lastFilter) {
            lastQuery = query
            lastFilter = filter
            listState.scrollToItem(0)
        }
    }

    val closeSearch = {
        focus.clearFocus()
        onQueryChange("")
        searchActive = false
    }

    BackHandler(enabled = searchActive && !selecting, onBack = closeSearch)
    val active = state.sessions.firstOrNull { it.id == state.activeId }
    // 历史目录订阅不含活跃录音的稳定流，避免活跃录音检查点更新触发历史列表与日期分组重算。
    val collectedHistory = historySessions?.collectAsStateWithLifecycle()?.value
    val stableHistory = collectedHistory ?: remember(state.sessions, state.activeId) {
        state.sessions.filter { it.id != state.activeId }
    }
    val today = stringResource(Res.string.recording_today)
    val yesterday = stringResource(Res.string.recording_yesterday)
    val locale = rememberRecordingLocale()
    val dayFormat = remember(locale) { DateFormat.getDateInstance(DateFormat.MEDIUM, locale) }
    val timeFormat = remember(locale) { DateFormat.getTimeInstance(DateFormat.SHORT, locale) }
    val allDateGroups = remember(stableHistory, today, yesterday, dayFormat) {
        val cal = Calendar.getInstance()
        val todayKey = cal.get(Calendar.YEAR) to cal.get(Calendar.DAY_OF_YEAR)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayKey = cal.get(Calendar.YEAR) to cal.get(Calendar.DAY_OF_YEAR)
        stableHistory.groupBy { item ->
            cal.timeInMillis = item.createdAt
            when (cal.get(Calendar.YEAR) to cal.get(Calendar.DAY_OF_YEAR)) {
                todayKey -> today
                yesterdayKey -> yesterday
                else -> dayFormat.format(Date(item.createdAt))
            }
        }
    }
    val groups = remember(allDateGroups, query, filter) {
        val needle = query.trim()
        if (filter == RecordingHomeFilter.All && needle.isEmpty()) {
            allDateGroups
        } else {
            buildMap {
                allDateGroups.forEach { (dayLabel, items) ->
                    val filtered = items.filter { filter.matches(it, needle) }
                    if (filtered.isNotEmpty()) put(dayLabel, filtered)
                }
            }
        }
    }
    val matching = remember(groups, state.activeId) {
        groups.values.flatten().filter { recordingDeletable(it, state.activeId) }.mapTo(mutableSetOf()) { it.id }
    }
    val headerMode = when {
        selecting -> DesktopSidebarHeaderMode.SELECTING
        searchActive -> DesktopSidebarHeaderMode.SEARCH
        else -> DesktopSidebarHeaderMode.DEFAULT
    }

    val bottomInset = LocalHomeBottomInset.current

    Column(
        modifier = Modifier
            .width(widthDp)
            .fillMaxHeight()
            .background(scheme.background)
            .testTag("recording_desktop_sidebar"),
    ) {
        // 64dp 目录顶栏：常态大标题 + 搜索/选项；搜索态 +0px 原地展开；批量态紧凑操作条
        AnimatedContent(
            targetState = headerMode,
            transitionSpec = {
                if (!motionEnabled) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(tween(170)) + slideInHorizontally(tween(190, easing = InfinityMotion.EmphasizedDecelerate)) { it / 12 })
                        .togetherWith(fadeOut(tween(110)) + slideOutHorizontally(tween(130)) { -it / 14 })
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(RecordingDesktopHeaderHeight),
            label = "recording_desktop_sidebar_header",
        ) { mode ->
            when (mode) {
                DesktopSidebarHeaderMode.SEARCH -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LaunchedEffect(Unit) { searchRequester.requestFocus() }
                        InfinitySearchBar(
                            value = query,
                            onValueChange = onQueryChange,
                            placeholder = stringResource(Res.string.recording_home_search),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recording_desktop_search_input"),
                            fieldModifier = Modifier.focusRequester(searchRequester),
                            borderless = true,
                            onEscape = closeSearch,
                            onSearch = { focus.clearFocus() },
                        )
                        InfinityButton(
                            text = stringResource(Res.string.recording_cancel),
                            onClick = closeSearch,
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                        )
                    }
                }

                DesktopSidebarHeaderMode.SELECTING -> {
                    val allSelected = matching.isNotEmpty() && selectedIds.containsAll(matching)
                    val selectLabel = when {
                        allSelected -> Res.string.recording_selection_clear
                        query.isNotBlank() -> Res.string.recording_selection_results
                        else -> Res.string.recording_selection_all
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .floatingBatchSurface()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        InfinityIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(Res.string.recording_selection_exit),
                            onClick = onExitSelection,
                            enabled = enabled,
                            size = InfinityIconButtonSize.Compact,
                        )
                        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                            Text(
                                pluralStringResource(Res.plurals.recording_selection_count, selectedIds.size, selectedIds.size),
                                style = InfinityTypography.labelLarge, color = scheme.primary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            val hidden = selectedIds.count { it !in matching }
                            if (hidden > 0) Text(
                                pluralStringResource(Res.plurals.recording_selection_hidden, hidden, hidden),
                                style = InfinityTypography.labelSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinityIconButton(
                            contentDescription = stringResource(selectLabel),
                            onClick = { onSelectionChange(toggleRecordingSearchSelection(selectedIds, matching)) },
                            size = InfinityIconButtonSize.Compact,
                            enabled = enabled && matching.isNotEmpty(),
                        ) {
                            FloatingBatchMark(allSelected, Modifier.alpha(if (enabled && matching.isNotEmpty()) 1f else .38f))
                        }
                        InfinityIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(Res.string.recording_ui_delete_confirm),
                            onClick = onDeleteSelection,
                            size = InfinityIconButtonSize.Compact,
                            enabled = enabled && selectedIds.isNotEmpty(),
                            tint = scheme.error,
                        )
                    }
                }

                DesktopSidebarHeaderMode.DEFAULT -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = if (onBack != null) 0.dp else 19.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (sidebar) 4.dp else 0.dp),
                    ) {
                        if (onBack != null) InfinityBackButton(onClick = onBack)
                        Text(
                            text = if (filter == RecordingHomeFilter.All) stringResource(Res.string.recording_desktop_sidebar_title)
                                else filters[filter.ordinal],
                            style = InfinityTypography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp),
                            color = scheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = stringResource(Res.string.recording_search),
                            enabled = enabled, size = iconSize,
                            modifier = Modifier.testTag("recording_desktop_search_btn"),
                            onClick = { searchActive = true; filter = RecordingHomeFilter.All },
                        )
                        InfinityIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = stringResource(Res.string.recording_desktop_options),
                            enabled = enabled, size = iconSize,
                            modifier = Modifier.testTag("recording_desktop_options_btn"),
                            onClick = onOpenSettings,
                        )
                        Box {
                            InfinityIconButton(
                                icon = Icons.Rounded.FilterList,
                                contentDescription = stringResource(Res.string.recording_home_filter),
                                enabled = enabled, size = iconSize,
                                modifier = Modifier.infinityMenuHost(active = filterOpen),
                                onClick = { filterOpen = true },
                            )
                            InfinityDropdownMenu(expanded = filterOpen, onDismissRequest = { filterOpen = false }) {
                                RecordingHomeFilter.entries.forEach { option ->
                                    InfinityMenuItem(
                                        text = { Text(filters[option.ordinal]) },
                                        selected = option == filter,
                                        onClick = { filter = option; filterOpen = false },
                                    )
                                }
                                if (onAddTile != null) {
                                    HorizontalDivider()
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.recording_add_tile)) },
                                        leadingIcon = { Icon(Icons.Rounded.Widgets, null) },
                                        onClick = { filterOpen = false; onAddTile() },
                                    )
                                }
                            }
                        }
                        InfinityIconButton(
                            icon = Icons.Rounded.Mic,
                            contentDescription = stringResource(Res.string.recording_start),
                            enabled = state.ready && enabled && active == null,
                            size = iconSize, variant = InfinityIconButtonVariant.Primary,
                            modifier = Modifier.testTag("recording_desktop_start_btn"),
                            onClick = {
                                filter = RecordingHomeFilter.All
                                onStart()
                            },
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = active != null,
            enter = if (motionEnabled) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (motionEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            val shown = rememberLastNonNull(active)
            if (shown != null) {
                val activeSelected = selectedSessionId == shown.id
                val paused = shown.phase == RecordingPhase.Paused
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.error.copy(alpha = if (dark) 0.14f else 0.09f),
                    border = BorderStroke(
                        width = if (activeSelected) 1.dp else 0.75.dp,
                        color = scheme.error.copy(alpha = if (activeSelected) 0.58f else 0.36f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .infinityPointerHand(enabled)
                        .clickable(enabled = enabled, role = Role.Button, onClick = onReturnActive)
                        .testTag("recording_desktop_active_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (paused) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .background(scheme.onSurfaceVariant.copy(alpha = 0.65f), CircleShape),
                            )
                        } else {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .background(scheme.error, CircleShape),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(if (paused) Res.string.recording_paused else Res.string.recording_running),
                                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = shown.title,
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        RecordingActiveCardDurationText(
                            liveDurationMs = liveDurationMs,
                            fallbackMs = state.durationMs,
                            paused = paused,
                        )
                    }
                }
            }
        }

        FloatingList(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomInset + 18.dp),
            ) {
                if (groups.isEmpty() && active == null && state.ready) {
                    item(key = "desktop-recording-empty") {
                        Box(
                            modifier = Modifier.fillParentMaxSize().padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (query.isBlank() && filter == RecordingHomeFilter.All) {
                                InfinityButton(
                                    text = stringResource(Res.string.recording_start),
                                    onClick = onStart,
                                    enabled = state.ready && enabled && !selecting,
                                    icon = Icons.Rounded.Mic,
                                )
                            } else {
                                Text(
                                    text = stringResource(Res.string.recording_search_empty),
                                    style = InfinityTypography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                groups.forEach { (day, sessions) ->
                    item(key = "desktop-date-$day") { HomeSectionLabel(day, sessions.size) }
                    items(sessions, key = { it.id }) { item ->
                        val condition: StringResource = when {
                            item.phase == RecordingPhase.Interrupted -> Res.string.recording_ui_interrupted
                            item.organized.isNotBlank() -> Res.string.recording_has_summary
                            item.segments.isNotEmpty() -> Res.string.recording_raw
                            else -> Res.string.recording_original_audio
                        }
                        val organizeBadge = recordingOrganizeHistoryStatus(item, state)
                        val organizeBadgeLabel = when (organizeBadge) {
                            RecordingOrganizeHistoryBadge.Organizing -> stringResource(Res.string.recording_organize_history_running)
                            RecordingOrganizeHistoryBadge.Failed -> stringResource(Res.string.recording_organize_history_failed)
                            null -> null
                        }
                        val audioSyncLabel = when (state.audioSyncStates[item.id]) {
                            RecordingAudioSyncState.SYNCING -> stringResource(Res.string.recording_audio_syncing)
                            RecordingAudioSyncState.TEXT_ONLY -> stringResource(Res.string.recording_audio_text_only)
                            else -> null
                        }
                        val subtitleSegments = buildList {
                            add(timeFormat.format(Date(item.createdAt)))
                            add(stringResource(condition))
                            if (organizeBadgeLabel != null) add(organizeBadgeLabel)
                            if (audioSyncLabel != null) add(audioSyncLabel)
                        }
                        val canDelete = item.id in matching
                        val checked = item.id in selectedIds
                        val toggleCheck = {
                            onSelectionChange(if (checked) selectedIds - item.id else selectedIds + item.id)
                        }
                        DesktopRecordingDirectoryRow(
                            item = item,
                            subtitleSegments = subtitleSegments,
                            organizeBadge = organizeBadge,
                            selected = !selecting && selectedSessionId == item.id,
                            sidebar = sidebar,
                            selecting = selecting,
                            checked = checked,
                            enabled = enabled && (!selecting || canDelete),
                            canDelete = canDelete,
                            onClick = {
                                if (selecting) toggleCheck() else onSelect(item)
                            },
                            onRename = { onRenameSession(item) },
                            onExport = onExportSession?.let { cb ->
                                if (item.organized.isNotBlank() || item.segments.isNotEmpty() || item.audioBytes > 0L) {
                                    { cb(item) }
                                } else {
                                    null
                                }
                            },
                            onRevealInFinder = onRevealSessionInFinder?.let { cb ->
                                { cb(item) }
                            },
                            onEnterBatchSelect = if (canDelete) toggleCheck else null,
                            onDelete = if (canDelete) ({ onDeleteSession(item) }) else null,
                        )
                    }
                }
            }
        }
    }
}

private enum class DesktopSidebarHeaderMode {
    DEFAULT,
    SEARCH,
    SELECTING,
}

/** 活跃录音卡 1Hz 计时叶子节点，局部订阅时长流避免整条目录侧栏每秒重组。 */
@Composable
private fun RecordingActiveCardDurationText(
    liveDurationMs: StateFlow<Long>?,
    fallbackMs: Long,
    paused: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val elapsedMs = liveDurationMs?.collectAsStateWithLifecycle()?.value ?: fallbackMs
    Text(
        text = recordingTimestamp(elapsedMs),
        style = InfinityTypography.labelMedium.copy(
            fontFamily = InfinityMonospace,
            fontFeatureSettings = "tnum",
            fontWeight = FontWeight.SemiBold,
        ),
        color = if (paused) scheme.onSurfaceVariant else scheme.error,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun DesktopRecordingDirectoryRow(
    item: RecordingSession,
    subtitleSegments: List<String>,
    organizeBadge: RecordingOrganizeHistoryBadge?,
    selected: Boolean,
    sidebar: Boolean,
    selecting: Boolean,
    checked: Boolean,
    enabled: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onExport: (() -> Unit)?,
    onRevealInFinder: (() -> Unit)?,
    onEnterBatchSelect: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    val menuTouch = remember { InfinityMenuTouch() }
    var menuOpen by remember(item.id) { mutableStateOf(false) }

    val highlighted = selected || checked
    val tint = if (highlighted) scheme.primary else scheme.onSurfaceVariant
    val rowBg by animateColorAsState(
        targetValue = when {
            selecting && checked -> scheme.primary.copy(alpha = if (hovered && enabled) .15f else .115f)
            (hovered || menuOpen) && enabled -> scheme.primary.copy(alpha = .05f)
            else -> Color.Transparent
        },
        animationSpec = tween(if (LocalDesktopReduceMotion.current) 0 else InfinityMotion.DurationShort),
        label = "录音行悬停",
    )
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .floatingSelection(!selecting && selected)
                .clip(RoundedCornerShape(15.dp))
                .background(rowBg)
                .hoverable(hoverSource)
                .infinityContextClickable(
                    enabled = enabled,
                    role = if (selecting) Role.Checkbox else Role.Button,
                    onClick = onClick,
                    onLongClick = when {
                        selecting -> null
                        sidebar -> ({ menuOpen = true })
                        else -> onEnterBatchSelect
                    },
                    onLongClickLabel = stringResource(
                        if (sidebar) Res.string.recording_actions else Res.string.recording_selection_item,
                    ),
                    touch = menuTouch,
                )
                .semantics {
                    if (selecting) toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                }
                .testTag("recording_desktop_row_${item.id}")
                .heightIn(min = 52.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Crossfade(
                targetState = selecting,
                animationSpec = tween(if (LocalDesktopReduceMotion.current) 0 else InfinityMotion.DurationShort),
                modifier = Modifier.size(21.dp).alpha(if (enabled) 1f else .38f),
                label = "录音选择标记",
            ) { showMark ->
                if (showMark) FloatingBatchMark(checked)
                else Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = InfinityTypography.bodyMedium.copy(
                        fontSize = 14.sp, lineHeight = 19.sp,
                        fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (highlighted) scheme.primary else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                InfinityMetaLine(
                    segments = subtitleSegments,
                    style = InfinityTypography.labelSmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (organizeBadge != null) {
                val dotColor = if (organizeBadge == RecordingOrganizeHistoryBadge.Organizing) scheme.primary else scheme.error
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(6.dp).background(dotColor, CircleShape).clearAndSetSemantics {})
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = recordingTimestamp(item.durationMs),
                style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
        }
        InfinityDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = {
                menuTouch.clear()
                menuOpen = false
            },
            touch = menuTouch,
            alignToAnchorEnd = true,
            minWidth = 176.dp,
        ) {
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(17.dp)) },
                text = { Text(stringResource(Res.string.recording_rename_title), maxLines = 1, softWrap = false) },
                onClick = {
                    menuTouch.clear()
                    menuOpen = false
                    onRename()
                },
            )
            if (onExport != null) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.IosShare, null, Modifier.size(17.dp)) },
                    text = { Text(stringResource(Res.string.recording_export_action), maxLines = 1, softWrap = false) },
                    onClick = {
                        menuTouch.clear()
                        menuOpen = false
                        onExport()
                    },
                )
            }
            if (onRevealInFinder != null) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, null, Modifier.size(17.dp)) },
                    text = { Text(stringResource(Res.string.recording_desktop_reveal_in_finder), maxLines = 1, softWrap = false) },
                    onClick = {
                        menuTouch.clear()
                        menuOpen = false
                        onRevealInFinder()
                    },
                )
            }
            if (onEnterBatchSelect != null) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(17.dp)) },
                    text = { Text(stringResource(Res.string.recording_desktop_batch_select), maxLines = 1, softWrap = false) },
                    onClick = {
                        menuTouch.clear()
                        menuOpen = false
                        onEnterBatchSelect()
                    },
                )
            }
            if (canDelete && onDelete != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp),
                    color = scheme.outlineVariant.copy(alpha = 0.55f),
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(17.dp)) },
                    text = { Text(stringResource(Res.string.recording_ui_delete), maxLines = 1, softWrap = false) },
                    destructive = true,
                    onClick = {
                        menuTouch.clear()
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun DesktopRecordingStudioPane(
    view: RecordingView,
    organized: Boolean,
    dualPane: Boolean,
    sidebarCollapsed: Boolean,
    onToggleSidebar: () -> Unit,
    onMode: () -> Unit,
    onStart: () -> Unit,
    onOrganizedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onConsent: () -> Unit,
    recordOverflowDropdown: (@Composable (Boolean, () -> Unit) -> Unit)?,
    onRename: () -> Unit,
    onSelectLanguage: (RecordingLanguage) -> Unit,
    onExport: (() -> Unit)?,
    transcriptDropdown: @Composable () -> Unit,
    transcriptBanners: @Composable () -> Unit,
    speakerTools: @Composable () -> Unit,
    onPlay: (Long) -> Unit,
    onTogglePlayback: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onResumeCapture: () -> Unit,
    onSwitchInputDevice: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit,
    onContinue: () -> Unit,
    onDiscard: () -> Unit,
    onReturnActive: () -> Unit,
    onOrganize: () -> Unit,
    onRetryOrganize: () -> Unit,
    onCancelOrganize: () -> Unit,
    onSwitchToLocal: () -> Unit,
    onSpeakerSelect: (RecordingSpeakerSelection) -> Unit,
    editor: RecordingInlineEditor?,
    deleting: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val current = view.current
    val showHeaderContinue = current != null &&
        view.state.activeId == null && current.canContinue && editor == null

    Column(modifier = Modifier.fillMaxSize()) {
        // 64dp 右侧工作台顶栏（与左侧 64dp 目录顶栏严格齐平）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(RecordingDesktopHeaderHeight)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DesktopRecordingHeaderIcon(
                icon = Icons.Outlined.ViewSidebar,
                contentDescription = stringResource(
                    if (sidebarCollapsed) Res.string.recording_desktop_expand_sidebar
                    else Res.string.recording_desktop_collapse_sidebar,
                ),
                active = sidebarCollapsed,
                iconModifier = Modifier.graphicsLayer { scaleX = -1f },
                modifier = Modifier.testTag("recording_desktop_sidebar_toggle"),
                onClick = onToggleSidebar,
            )

            if (current != null) {
                val createdLabel = rememberDesktopRecordingCreatedLabel(current.createdAt)
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(8.dp))
                            .infinityPointerHand(true)
                            .clickable(role = Role.Button, onClick = onRename)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = current.title,
                            style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(Res.string.recording_rename_title),
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Text(
                        text = createdLabel,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (showHeaderContinue) {
                    InfinityPillButton(
                        text = stringResource(Res.string.recording_resume),
                        onClick = {
                            haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                            onContinue()
                        },
                        tone = InfinityPillTone.NEUTRAL,
                        icon = Icons.Rounded.Mic,
                        compact = true,
                        enabled = !view.recognizing,
                    )
                }
                var overflowMenuOpen by remember(current.id) { mutableStateOf(false) }
                Box {
                    DesktopRecordingHeaderIcon(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(Res.string.recording_actions),
                        active = overflowMenuOpen,
                        enabled = !deleting,
                        onClick = {
                            if (recordOverflowDropdown != null) overflowMenuOpen = true else onMode()
                        },
                    )
                    recordOverflowDropdown?.invoke(overflowMenuOpen) { overflowMenuOpen = false }
                }
            } else {
                Spacer(Modifier.weight(1f))
                DesktopRecordingHeaderIcon(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(Res.string.recording_desktop_options),
                    enabled = !deleting,
                    onClick = onMode,
                )
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))

        if (current == null) {
            // 空态工作台（无录音时直接在此发起首条录音）
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = stringResource(Res.string.recording_ui_no_history),
                    style = InfinityTypography.titleMedium,
                    color = scheme.onSurface,
                )
                InfinityPillButton(
                    text = stringResource(Res.string.recording_start),
                    onClick = {
                        haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                        onStart()
                    },
                    tone = InfinityPillTone.PRIMARY,
                    icon = Icons.Rounded.Mic,
                    enabled = view.state.ready && !deleting,
                )
            }
            return
        }

        val paragraphs = remember(current.segments, current.distinguishSpeakers) {
            groupRecordingTranscriptParagraphs(current.segments, current.distinguishSpeakers)
        }
        var seekJumpSeq by remember(current.id) { mutableIntStateOf(0) }
        var seekJumpMs by remember(current.id) { mutableLongStateOf(0L) }
        val handleSeekCommit: (Long) -> Unit = { targetMs ->
            onSeek(targetMs.toFloat())
            onSeekFinished()
            seekJumpMs = targetMs
            seekJumpSeq++
        }
        val stripSession = rememberLastNonNull(
            current.takeIf { it.distinguishSpeakers && !view.active && view.state.speakerAnalysisId != it.id },
            current.id,
        )

        // 全宽波形播放条 / 实时录制波形条（无 960dp 居中挤压）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 10.dp),
        ) {
            WorkspaceRecorder(
                view = view,
                wide = true,
                paragraphs = paragraphs,
                onPlay = onTogglePlayback,
                onPlaybackSpeedChange = onPlaybackSpeedChange,
                onResumeCapture = onResumeCapture,
                onSwitchInputDevice = onSwitchInputDevice,
                onSeek = onSeek,
                onSeekCommit = handleSeekCommit,
            )
        }

        if (dualPane) {
            // 宽窗右侧 45% 逐字稿 | 55% 整理稿并排双栏
            val panePadding = PaddingValues(top = 12.dp, bottom = 18.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .padding(end = 18.dp),
                ) {
                    RecordingPaneHeader(stringResource(Res.string.recording_raw)) {
                        transcriptDropdown()
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                    transcriptBanners()
                    speakerTools()
                    AnimatedVisibility(
                        visible = current.distinguishSpeakers && !view.active && view.state.speakerAnalysisId != current.id,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        if (stripSession != null) {
                            Box(Modifier.padding(top = 10.dp)) {
                                RecordingSpeakerStrip(stripSession, onSpeakerSelect)
                            }
                        }
                    }
                    RecordingTranscriptList(
                        view = view,
                        paragraphs = paragraphs,
                        leading = null,
                        fill = true,
                        contentPadding = panePadding,
                        onPlay = onPlay,
                        seekJumpSeq = seekJumpSeq,
                        seekJumpMs = seekJumpMs,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        onSpeakerSelect = onSpeakerSelect,
                        desktopStyle = true,
                    )
                }
                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.50f))
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .padding(start = 18.dp),
                ) {
                    RecordingPaneHeader(stringResource(Res.string.recording_organized)) {
                        OrganizedPaneTrailingActions(
                            view = view,
                            compactLanguage = false,
                            editing = editor != null,
                            onSelectLanguage = onSelectLanguage,
                            onEdit = onEdit,
                            onExport = onExport,
                        )
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                    RecordingOrganizedList(
                        view = view,
                        leading = null,
                        fill = true,
                        contentPadding = panePadding,
                        onMode = onMode,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        onOrganize = onOrganize,
                        onRetryOrganize = onRetryOrganize,
                        onCancelOrganize = onCancelOrganize,
                        onConsent = onConsent,
                        onSwitchToLocal = onSwitchToLocal,
                        onPlay = onPlay,
                        editor = editor,
                    )
                }
            }
        } else {
            // 紧凑桌面窗（如 1024×720）：左侧目录常驻，右侧收敛为合并 48dp 单行页签栏
            val edge = 24.dp
            val tabs = listOf(false, true)
            val pagerState = rememberPanelTabPagerState(
                tabs = tabs,
                selected = organized,
                onSelect = onOrganizedChange,
                key = current.id,
            )
            val organizeDot = when {
                view.organizing -> scheme.primary
                current.lastOrganizeFailure != null && view.route != RecordingRoute.Raw -> scheme.error
                else -> null
            }
            val panePadding = PaddingValues(start = edge, end = edge, top = 12.dp, bottom = 18.dp)

            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(modifier = Modifier.padding(horizontal = edge)) {
                    InfinityPanelTabs(
                        tabs = listOf(
                            InfinityPanelTab(false, stringResource(Res.string.recording_raw)),
                            InfinityPanelTab(true, stringResource(Res.string.recording_organized), dot = organizeDot),
                        ),
                        selected = organized,
                        onSelect = onOrganizedChange,
                        bleed = edge,
                        pagerState = pagerState,
                        trailing = {
                            if (organized) {
                                OrganizedPaneTrailingActions(
                                    view = view,
                                    compactLanguage = false,
                                    editing = editor != null,
                                    onSelectLanguage = onSelectLanguage,
                                    onEdit = onEdit,
                                    onExport = onExport,
                                )
                            } else {
                                transcriptDropdown()
                            }
                        },
                    )
                }
                HorizontalPager(
                    state = pagerState,
                    key = { tabs[it] },
                    userScrollEnabled = editor == null,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { pageIndex ->
                    val pageOrganized = tabs[pageIndex]
                    Column(Modifier.fillMaxSize()) {
                        if (!pageOrganized) {
                            Column(Modifier.padding(horizontal = edge)) {
                                transcriptBanners()
                                speakerTools()
                                AnimatedVisibility(
                                    visible = current.distinguishSpeakers && !view.active && view.state.speakerAnalysisId != current.id,
                                    enter = InfinityMotion.expandIn,
                                    exit = InfinityMotion.shrinkOut,
                                ) {
                                    if (stripSession != null) {
                                        Box(Modifier.padding(top = 10.dp)) {
                                            RecordingSpeakerStrip(stripSession, onSpeakerSelect)
                                        }
                                    }
                                }
                            }
                            RecordingTranscriptList(
                                view = view,
                                paragraphs = paragraphs,
                                leading = null,
                                fill = true,
                                contentPadding = panePadding,
                                onPlay = onPlay,
                                seekJumpSeq = seekJumpSeq,
                                seekJumpMs = seekJumpMs,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                onSpeakerSelect = onSpeakerSelect,
                                desktopStyle = true,
                            )
                        } else {
                            RecordingOrganizedList(
                                view = view,
                                leading = null,
                                fill = true,
                                contentPadding = panePadding,
                                onMode = onMode,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                onOrganize = onOrganize,
                                onRetryOrganize = onRetryOrganize,
                                onCancelOrganize = onCancelOrganize,
                                onConsent = onConsent,
                                onSwitchToLocal = onSwitchToLocal,
                                onPlay = onPlay,
                                editor = editor,
                            )
                        }
                    }
                }
            }
        }

        // 仅在活跃录音期间展示底部录制控制条（浏览历史态零底部空栏）
        val hasFooterActions = view.active || view.state.activeId != null
        AnimatedVisibility(
            visible = hasFooterActions,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(
                        visible = view.active,
                        enter = expandHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                            fadeIn(tween(InfinityMotion.DurationMedium)),
                        exit = shrinkHorizontally(tween(InfinityMotion.DurationShort + InfinityMotion.DurationFadeOut, easing = InfinityMotion.EmphasizedAccelerate)) +
                            fadeOut(tween(InfinityMotion.DurationShort)),
                    ) {
                        InfinityPillButton(
                            text = stringResource(Res.string.recording_discard),
                            onClick = {
                                haptics.perform(InfinityHapticEvent.DESTRUCTIVE)
                                onDiscard()
                            },
                            tone = InfinityPillTone.DANGER,
                            compact = true,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    RecordingActionButtons(
                        view = view,
                        compact = true,
                        onPauseResume = onPauseResume,
                        onFinish = onFinish,
                        onContinue = onContinue,
                        onReturnActive = onReturnActive,
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopRecordingHeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    enabled: Boolean = true,
    iconModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = when {
            active -> scheme.primary.copy(alpha = if (dark) 0.16f else 0.12f)
            hovered && enabled -> if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        animationSpec = snap(),
        label = "recording_desktop_header_icon_bg",
    )
    val tint = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
        active -> scheme.primary
        hovered -> scheme.onSurface
        else -> scheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .hoverable(hoverSource)
            .infinityPointerHand(enabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(18.dp)
                .then(iconModifier),
        )
    }
}

@Composable
private fun rememberDesktopRecordingCreatedLabel(createdAt: Long): String {
    val today = stringResource(Res.string.recording_today)
    val yesterday = stringResource(Res.string.recording_yesterday)
    val locale = rememberRecordingLocale()
    val dayFormat = remember(locale) { DateFormat.getDateInstance(DateFormat.MEDIUM, locale) }
    val timeFormat = remember(locale) { DateFormat.getTimeInstance(DateFormat.SHORT, locale) }
    return remember(createdAt, today, yesterday, dayFormat, timeFormat) {
        fun dayKey(millis: Long) = Calendar.getInstance().apply { timeInMillis = millis }
            .let { it.get(Calendar.YEAR) to it.get(Calendar.DAY_OF_YEAR) }
        val now = System.currentTimeMillis()
        val yesterdayDate = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
        val datePrefix = when (dayKey(createdAt)) {
            dayKey(now) -> today
            dayKey(yesterdayDate) -> yesterday
            else -> dayFormat.format(Date(createdAt))
        }
        "$datePrefix ${timeFormat.format(Date(createdAt))}"
    }
}
