@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.git

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Commit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.git.GitBranch
import com.promenar.infinity.data.git.GitBranchList
import com.promenar.infinity.data.git.GitChangeGroup
import com.promenar.infinity.data.git.GitChangeKind
import com.promenar.infinity.data.git.GitChangeList
import com.promenar.infinity.data.git.GitChangesService
import com.promenar.infinity.data.git.GitCommitDetail
import com.promenar.infinity.data.git.GitCommitLog
import com.promenar.infinity.data.git.GitCommitSummary
import com.promenar.infinity.data.git.GitFileChange
import com.promenar.infinity.data.git.GitStatus
import com.promenar.infinity.data.git.GitStatusCache
import com.promenar.infinity.domain.branch.WorktreeEntry
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.file_change_open_diff_action
import com.promenar.infinity.resources.git_panel_ahead
import com.promenar.infinity.resources.git_panel_behind
import com.promenar.infinity.resources.git_panel_branch_current
import com.promenar.infinity.resources.git_panel_branch_detached
import com.promenar.infinity.resources.git_panel_branch_unborn
import com.promenar.infinity.resources.git_panel_branch_unknown
import com.promenar.infinity.resources.git_panel_branches_truncated
import com.promenar.infinity.resources.git_panel_change_added
import com.promenar.infinity.resources.git_panel_change_count
import com.promenar.infinity.resources.git_panel_change_count_truncated
import com.promenar.infinity.resources.git_panel_change_deleted
import com.promenar.infinity.resources.git_panel_change_modified
import com.promenar.infinity.resources.git_panel_change_renamed
import com.promenar.infinity.resources.git_panel_clean
import com.promenar.infinity.resources.git_panel_commit_files
import com.promenar.infinity.resources.git_panel_commit_files_truncated
import com.promenar.infinity.resources.git_panel_commit_no_files
import com.promenar.infinity.resources.git_panel_commits_truncated
import com.promenar.infinity.resources.git_panel_diff_commit
import com.promenar.infinity.resources.git_panel_diff_staged
import com.promenar.infinity.resources.git_panel_diff_unstaged
import com.promenar.infinity.resources.git_panel_diff_untracked
import com.promenar.infinity.resources.git_panel_empty_repository
import com.promenar.infinity.resources.git_panel_entry_cd
import com.promenar.infinity.resources.git_panel_entry_failed
import com.promenar.infinity.resources.git_panel_entry_loading
import com.promenar.infinity.resources.git_panel_entry_python_unavailable
import com.promenar.infinity.resources.git_panel_error_failed
import com.promenar.infinity.resources.git_panel_error_not_repository
import com.promenar.infinity.resources.git_panel_error_python
import com.promenar.infinity.resources.git_panel_error_timeout
import com.promenar.infinity.resources.git_panel_error_unsafe_path
import com.promenar.infinity.resources.git_panel_error_workspace
import com.promenar.infinity.resources.git_panel_fetch_days
import com.promenar.infinity.resources.git_panel_fetch_hours
import com.promenar.infinity.resources.git_panel_fetch_just_now
import com.promenar.infinity.resources.git_panel_fetch_minutes
import com.promenar.infinity.resources.git_panel_fetch_never
import com.promenar.infinity.resources.git_panel_group_header
import com.promenar.infinity.resources.git_panel_group_staged
import com.promenar.infinity.resources.git_panel_group_truncated
import com.promenar.infinity.resources.git_panel_group_unstaged
import com.promenar.infinity.resources.git_panel_group_untracked
import com.promenar.infinity.resources.git_panel_lines_a11y
import com.promenar.infinity.resources.git_panel_lines_binary
import com.promenar.infinity.resources.git_panel_no_branches
import com.promenar.infinity.resources.git_panel_no_changes
import com.promenar.infinity.resources.git_panel_no_commits
import com.promenar.infinity.resources.git_panel_no_upstream
import com.promenar.infinity.resources.git_panel_readonly_hint
import com.promenar.infinity.resources.git_panel_refresh
import com.promenar.infinity.resources.git_panel_renamed_from
import com.promenar.infinity.resources.git_panel_status_refreshing
import com.promenar.infinity.resources.git_panel_synced
import com.promenar.infinity.resources.git_panel_tab_branches
import com.promenar.infinity.resources.git_panel_tab_changes
import com.promenar.infinity.resources.git_panel_tab_commits
import com.promenar.infinity.resources.git_panel_title
import com.promenar.infinity.resources.git_panel_tracking_unknown
import com.promenar.infinity.resources.git_panel_upstream_missing
import com.promenar.infinity.resources.git_top_bar_changes
import com.promenar.infinity.resources.media_action_locate
import com.promenar.infinity.resources.shared_loading
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIdentifierText
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityPaneHeaderTitle
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinityRetryButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InspectorPanelHeaderHeight
import com.promenar.infinity.ui.common.InspectorPanelTopGap
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.diff.FileDiffModel
import com.promenar.infinity.ui.common.diff.FileDiffView
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.rememberPanelTabPagerState
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.hierarchicalTransition
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

object GitPanelTags {
    const val ROOT = "git_panel_root"
    const val ENTRY = "git_panel_entry"
    const val REFRESH = "git_panel_refresh"
    const val LOCATE = "git_panel_locate"
    const val STATE = "git_panel_state"
    const val CHANGES_LIST = "git_panel_changes_list"
    const val COMMITS_LIST = "git_panel_commits_list"
    const val COMMIT_FILES = "git_panel_commit_files"
    const val DIFF = "git_panel_diff"
    const val BRANCHES_LIST = "git_panel_branches_list"
    const val TRACKING = "git_panel_tracking"
    fun branch(name: String) = "git_panel_branch_$name"
    fun change(group: GitChangeGroup, path: String) = "git_panel_change_${group.name.lowercase()}_$path"
    fun commit(sha: String) = "git_panel_commit_$sha"
}

/** 宿主按会话注入 Git 变更面板 ViewModel 工厂；未提供时由平台默认工厂兜底。 */
val LocalGitPanelViewModelFactory = staticCompositionLocalOf<((sessionId: String) -> ViewModelProvider.Factory)?> { null }

@Composable
internal expect fun rememberPlatformGitPanelViewModelFactory(sessionId: String): ViewModelProvider.Factory?

/**
 * Git 变更的二级页面：由 [com.promenar.infinity.ui.common.InfinityAdaptivePaneHost] 承载，窄窗口整页、宽窗口在会话检视器中。
 * 打开时刷新一次，之后由用户手动刷新；页内详情先逐层返回，回到列表后再由 [onExit] 离开（为空时根层不显示返回）。
 */
@Composable
fun GitChangesPage(
    sessionId: String,
    onExit: (() -> Unit)?,
    pendingChange: GitChangeRef? = null,
    onChangeConsumed: () -> Unit = {},
    onLocateFile: ((String) -> Unit)? = null,
    onOpenWorkspace: (() -> Unit)? = null,
    isActive: Boolean = true,
) {
    val factory = LocalGitPanelViewModelFactory.current?.invoke(sessionId)
        ?: rememberPlatformGitPanelViewModelFactory(sessionId)
        ?: return
    val viewModel: GitPanelViewModel = viewModel(
        key = "git-panel-$sessionId",
        factory = factory,
    )
    GitChangesPage(
        viewModel = viewModel,
        onExit = onExit,
        pendingChange = pendingChange,
        onChangeConsumed = onChangeConsumed,
        onLocateFile = onLocateFile,
        onOpenWorkspace = onOpenWorkspace,
        isActive = isActive,
    )
}

/** 显式注入 [GitChangesService] 的跨端入口，供桌面宿主或自定义容器直接装配。 */
@Composable
fun GitChangesPage(
    sessionId: String,
    service: GitChangesService,
    onExit: (() -> Unit)?,
    listWorktrees: (suspend (String) -> Result<List<WorktreeEntry>>)? = null,
    statusCache: GitStatusCache? = null,
    pendingChange: GitChangeRef? = null,
    onChangeConsumed: () -> Unit = {},
    onLocateFile: ((String) -> Unit)? = null,
    onOpenWorkspace: (() -> Unit)? = null,
    isActive: Boolean = true,
) {
    val viewModel: GitPanelViewModel = viewModel(
        key = "git-panel-$sessionId",
        factory = GitPanelViewModel.factory(sessionId, service, listWorktrees, statusCache),
    )
    GitChangesPage(
        viewModel = viewModel,
        onExit = onExit,
        pendingChange = pendingChange,
        onChangeConsumed = onChangeConsumed,
        onLocateFile = onLocateFile,
        onOpenWorkspace = onOpenWorkspace,
        isActive = isActive,
    )
}

@Composable
fun GitChangesPage(
    viewModel: GitPanelViewModel,
    onExit: (() -> Unit)?,
    pendingChange: GitChangeRef? = null,
    onChangeConsumed: () -> Unit = {},
    onLocateFile: ((String) -> Unit)? = null,
    onOpenWorkspace: (() -> Unit)? = null,
    isActive: Boolean = true,
) {
    // 预组合页不订阅仓库，也不消费跳转或拦截返回。先打开面板，再顺序处理外部请求。
    if (isActive) {
        LifecycleStartEffect(viewModel) {
            viewModel.resumeStatus()
            onStopOrDispose { viewModel.close() }
        }
        val request by rememberUpdatedState(pendingChange)
        val consumed by rememberUpdatedState(onChangeConsumed)
        LaunchedEffect(viewModel) {
            viewModel.open()
            snapshotFlow { request }.collectLatest { ref ->
                if (ref != null) {
                    viewModel.openResourceChange(ref)
                    if (request == ref) consumed()
                }
            }
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(enabled = isActive && state.detail != null) { viewModel.back() }
    GitChangesPanel(
        state = state,
        actions = GitPanelActions(
            onRefresh = viewModel::refresh,
            onSelectTab = viewModel::selectTab,
            onOpenChange = viewModel::openChange,
            onOpenCommit = viewModel::openCommit,
            onOpenCommitFile = viewModel::openCommitFile,
            onBack = { viewModel.back() },
            onExit = onExit,
            onLocateFile = onLocateFile?.takeIf { isActive },
            onOpenWorkspace = onOpenWorkspace,
        ),
        modifier = gitPageModifier(),
    )
}

/** Git 页的边距外壳：检视器由内层页头与正文各自控制 16dp 基线；整页时避开系统栏。视觉实验室的 Git 版本复用同一外壳。 */
@Composable
internal fun gitPageModifier(): Modifier = Modifier
    .fillMaxSize()
    .then(
        if (LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector) Modifier
        else Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
    )

/** 无状态的面板内容；父容器必须给出有界高度（差异视图以 `Dp.Infinity` 视口填满剩余高度）。 */
@Composable
fun GitChangesPanel(
    state: GitPanelUiState,
    actions: GitPanelActions,
    modifier: Modifier = Modifier,
    nowMillis: Long? = null,
) {
    val readyStatus = (state.status as? GitLoad.Ready)?.value
    Column(modifier = modifier.testTag(GitPanelTags.ROOT)) {
        GitPanelHeader(state, readyStatus, nowMillis, actions)
        // 列表、文件差异、提交详情、提交内文件差异之间按层级做共享 X 轴切换；同一页内的数据刷新不触发切换。
        AnimatedContent(
            targetState = state,
            contentKey = { it.detail.pageKey },
            transitionSpec = { hierarchicalTransition { it.detail.depth } using SizeTransform(clip = false) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "git_panel_page",
        ) { shown ->
            when (val detail = shown.detail) {
                null -> Column(Modifier.fillMaxSize()) {
                    val tabs = GitPanelTab.entries
                    val pagerState = rememberPanelTabPagerState(tabs = tabs, selected = shown.tab, onSelect = actions.onSelectTab)
                    InfinityPanelTabs(
                        tabs = listOf(
                            InfinityPanelTab(
                                value = GitPanelTab.CHANGES,
                                label = stringResource(Res.string.git_panel_tab_changes),
                                count = (shown.status as? GitLoad.Ready)?.value?.takeIf { !it.isClean }?.let { countBadge(it) },
                            ),
                            InfinityPanelTab(value = GitPanelTab.COMMITS, label = stringResource(Res.string.git_panel_tab_commits)),
                            InfinityPanelTab(
                                value = GitPanelTab.BRANCHES,
                                label = stringResource(Res.string.git_panel_tab_branches),
                                count = (shown.branches as? GitLoad.Ready)?.value?.branches?.size?.takeIf { it > 0 }?.toString(),
                            ),
                        ),
                        selected = shown.tab,
                        onSelect = actions.onSelectTab,
                        contentInset = InfinitySpacing.ScreenHorizontal,
                        pagerState = pagerState,
                    )
                    HorizontalPager(
                        state = pagerState,
                        key = { tabs[it] },
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = InfinitySpacing.ScreenHorizontal),
                    ) { pageIndex ->
                        when (tabs[pageIndex]) {
                            GitPanelTab.CHANGES -> ChangesContent(shown.status, actions)
                            GitPanelTab.COMMITS -> CommitsContent(shown.log ?: GitLoad.Loading, actions)
                            GitPanelTab.BRANCHES -> BranchesContent(shown.branches ?: GitLoad.Loading, actions, shown.worktrees, shown.currentWorktreePath)
                        }
                    }
                }
                is GitPanelDetail.Change -> Box(Modifier.fillMaxSize().padding(horizontal = InfinitySpacing.ScreenHorizontal)) {
                    DiffContent(detail.diff, actions.onRefresh)
                }
                is GitPanelDetail.Commit -> Box(Modifier.fillMaxSize().padding(horizontal = InfinitySpacing.ScreenHorizontal)) {
                    val file = detail.file
                    if (file != null) DiffContent(file.diff, actions.onRefresh) else CommitDetailContent(detail, actions)
                }
            }
        }
        actions.onOpenWorkspace?.let { open ->
            WorkspaceSummary(readyStatus?.takeIf { state.tab == GitPanelTab.CHANGES && state.detail == null },
                com.promenar.infinity.ui.chat.ChatPage.Explorer, open)
        }
    }
}

/** 面板页的身份：同一页内数据变化（加载完成、刷新）不算换页。 */
private val GitPanelDetail?.pageKey: String
    get() = when (this) {
        null -> "list"
        is GitPanelDetail.Change -> "change:${group.name}:${change.path}"
        is GitPanelDetail.Commit -> "commit:${summary.sha}" + (file?.let { ":${it.change.path}" } ?: "")
    }

private val GitPanelDetail?.depth: Int
    get() = when (this) {
        null -> 0
        is GitPanelDetail.Change -> 1
        is GitPanelDetail.Commit -> if (file == null) 1 else 2
    }

/** 加载、失败、就绪三态之间交叉淡入；就绪后数据刷新原地更新。 */
@Composable
private fun <T> GitLoadContent(
    load: GitLoad<T>,
    label: String,
    content: @Composable (GitLoad<T>) -> Unit,
) {
    AnimatedContent(
        targetState = load,
        contentKey = {
            when (it) {
                GitLoad.Loading -> 0
                is GitLoad.Failed -> 1
                is GitLoad.Ready -> 2
            }
        },
        transitionSpec = { InfinityMotion.fadeThrough() },
        modifier = Modifier.fillMaxSize(),
        label = label,
    ) { shown -> content(shown) }
}

private fun countBadge(status: GitStatus): String =
    if (status.truncated) "${status.changeCount}+" else status.changeCount.toString()

@Composable
private fun GitPanelHeader(
    state: GitPanelUiState,
    readyStatus: GitStatus?,
    nowMillis: Long?,
    actions: GitPanelActions,
) {
    val detail = state.detail
    val showBack = detail != null || actions.onExit != null
    val inInspector = LocalInfinityPanePresentation.current == InfinityPanePresentation.Inspector
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (inInspector) InspectorPanelTopGap else 0.dp)
            .heightIn(min = InspectorPanelHeaderHeight)
            .padding(
                start = if (showBack) InfinitySpacing.XSmall else InfinitySpacing.ScreenHorizontal,
                end = InfinitySpacing.XSmall,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = showBack,
            enter = expandHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) + fadeIn(),
            exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfinityBackButton(onClick = { if (detail != null) actions.onBack() else actions.onExit?.invoke() })
                Spacer(modifier = Modifier.width(InfinitySpacing.XSmall))
            }
        }
        // 标题随页面纵向替换：进入更深一层自下而上，返回自上而下。
        AnimatedContent(
            targetState = state,
            contentKey = { it.detail.pageKey },
            transitionSpec = { InfinityMotion.sharedAxisY(forward = targetState.detail.depth > initialState.detail.depth) },
            modifier = Modifier.weight(1f),
            label = "git_panel_title",
        ) { shown ->
            when (val currentDetail = shown.detail) {
                null -> {
                    val status = (shown.status as? GitLoad.Ready)?.value ?: readyStatus
                    val title = status?.repositoryName?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.git_panel_title)
                    val headerMeta: (@Composable RowScope.() -> Unit)? = if (status != null) {
                        { GitHeaderBranchMeta(status, nowMillis) }
                    } else {
                        null
                    }
                    InfinityPaneHeaderTitle(
                        title = title,
                        modifier = Modifier.fillMaxWidth(),
                        meta = headerMeta,
                    )
                }
                is GitPanelDetail.Change -> HeaderTitles(
                    title = currentDetail.change.path,
                    subtitle = stringResource(
                        when (currentDetail.group) {
                            GitChangeGroup.STAGED -> Res.string.git_panel_diff_staged
                            GitChangeGroup.UNSTAGED -> Res.string.git_panel_diff_unstaged
                            GitChangeGroup.UNTRACKED -> Res.string.git_panel_diff_untracked
                        },
                    ),
                    identifier = true,
                )
                is GitPanelDetail.Commit -> {
                    val file = currentDetail.file
                    if (file != null) {
                        HeaderTitles(
                            title = file.change.path,
                            subtitle = stringResource(Res.string.git_panel_diff_commit, currentDetail.summary.shortSha),
                            identifier = true,
                        )
                    } else {
                        HeaderTitles(title = currentDetail.summary.title, subtitle = currentDetail.summary.shortSha, identifier = false)
                    }
                }
            }
        }
        val locate = actions.onLocateFile
        if (locate != null) {
            val path = state.locatableChangePath()
            val animate = rememberAnimationsEnabled()
            AnimatedVisibility(
                visible = path != null,
                enter = if (animate) expandHorizontally(tween(InfinityMotion.DurationMedium)) + fadeIn()
                else androidx.compose.animation.EnterTransition.None,
                exit = if (animate) shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut()
                else androidx.compose.animation.ExitTransition.None,
            ) {
                InfinityIconButton(
                    icon = Icons.Rounded.FolderOpen,
                    contentDescription = stringResource(Res.string.media_action_locate),
                    enabled = path != null,
                    onClick = { path?.let(locate) },
                    modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget).testTag(GitPanelTags.LOCATE),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RefreshButton(refreshing = state.refreshing, onClick = actions.onRefresh)
    }
}

/** 合并进 56dp 页头第二行的单行分支与同步摘要，消除 360dp ↔ 560dp 切换时 TAB 栏高度跳变。 */
@Composable
private fun GitHeaderBranchMeta(status: GitStatus, nowMillis: Long?) {
    val ticking by produceState(System.currentTimeMillis(), status.lastFetchSeconds, nowMillis) {
        if (nowMillis != null || status.lastFetchSeconds == null) return@produceState
        while (true) {
            delay(GIT_FETCH_AGE_TICK_MILLIS)
            value = System.currentTimeMillis()
        }
    }
    val now = nowMillis ?: ticking
    val tracking = status.tracking
    val upstream = tracking.upstream
    val missing = tracking.upstreamMissing == true && upstream != null
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val separatorColor = MaterialTheme.colorScheme.outline
    val label = branchLabel(status.branch, status.detached, status.head?.take(7), status.unborn)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.testTag(GitPanelTags.TRACKING),
    ) {
        Icon(
            imageVector = if (status.detached) Icons.Rounded.Commit else Icons.Rounded.AccountTree,
            contentDescription = null,
            tint = muted,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        when {
            status.detached -> Unit
            missing -> {
                GitTrackingSeparator(separatorColor)
                Text(
                    text = stringResource(Res.string.git_panel_upstream_missing, upstream),
                    style = InfinityTypography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            upstream == null -> {
                GitTrackingSeparator(separatorColor)
                Text(
                    text = stringResource(Res.string.git_panel_no_upstream),
                    style = InfinityTypography.labelMedium,
                    color = muted,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            else -> {
                Text(
                    text = "→ ${gitUpstreamLabel(status.branch, upstream)}",
                    style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.Normal),
                    color = muted,
                    maxLines = 1,
                    softWrap = false,
                )
                val fetchAge = gitFetchAge(status.lastFetchSeconds, now)
                val ahead = gitTrackingCount(tracking.ahead, tracking.truncated)
                val behind = gitTrackingCount(tracking.behind, tracking.truncated)
                val synced = ahead == null && behind == null && !tracking.countsUnknown
                if (!(synced && fetchAge == GitFetchAge.Never)) {
                    GitTrackingSeparator(separatorColor)
                    when {
                        tracking.countsUnknown -> SyncCount(Icons.AutoMirrored.Rounded.HelpOutline, stringResource(Res.string.git_panel_tracking_unknown), muted)
                        synced -> SyncCount(Icons.Rounded.Check, stringResource(Res.string.git_panel_synced), muted)
                        else -> {
                            if (behind != null) {
                                SyncCount(Icons.Rounded.ArrowDownward, stringResource(Res.string.git_panel_behind, behind), MaterialTheme.infinityDomainColors.warning)
                            }
                            if (behind != null && ahead != null) GitTrackingSeparator(separatorColor)
                            if (ahead != null) {
                                SyncCount(Icons.Rounded.ArrowUpward, stringResource(Res.string.git_panel_ahead, ahead), MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                GitTrackingSeparator(separatorColor)
                Text(fetchAgeLabel(fetchAge), style = InfinityTypography.labelMedium, color = muted, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** 刷新按钮；后台刷新期间图标换成转圈，仍可再次点按。 */
@Composable
private fun RefreshButton(refreshing: Boolean, onClick: () -> Unit) {
    val label = stringResource(if (refreshing) Res.string.git_panel_status_refreshing else Res.string.git_panel_refresh)
    InfinityIconButton(
        onClick = onClick,
        contentDescription = label,
        modifier = Modifier
            .size(InfinitySpacing.MinimumTouchTarget)
            .testTag(GitPanelTags.REFRESH),
    ) {
        Crossfade(targetState = refreshing, animationSpec = tween(InfinityMotion.DurationShort), label = "git_panel_refresh") { busy ->
            if (busy) {
                InfinityCircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HeaderTitles(title: String, subtitle: String, identifier: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.RowTwoLineGap),
    ) {
        // 路径类标题停在末尾，露出文件名；超出宽度时单行横滑。
        InfinityHeaderTitle(
            text = title,
            style = InfinityTypography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            alignEnd = identifier,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = subtitle,
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 列表页标题：仓库名；旧检查端不输出仓库名时用“Git”。 */
@Composable
private fun RepositoryTitle(repositoryName: String?) {
    val repository = repositoryName?.takeIf { it.isNotBlank() }
    Row(
        modifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        if (repository != null) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        InfinityHeaderTitle(
            text = repository ?: stringResource(Res.string.git_panel_title),
            style = InfinityTypography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 页头分为宽窄两种排布的分界：放得下分支行与同步行并排时合为一行。 */
private val BranchSyncWideWidth = 520.dp

/**
 * 页头的第二、三层：分支与上游一行，同步状态与抓取时间一行；宽窗口两行并排。
 * 分离 HEAD 与无上游时没有同步行；上游在本地不存在时同步行换成错误提示。
 * 抓取时间每分钟重算一次；截图测试传入固定时刻。
 */
@Composable
private fun BranchSyncRows(status: GitStatus, nowMillis: Long?) {
    val ticking by produceState(System.currentTimeMillis(), status.lastFetchSeconds, nowMillis) {
        if (nowMillis != null || status.lastFetchSeconds == null) return@produceState
        while (true) {
            delay(GIT_FETCH_AGE_TICK_MILLIS)
            value = System.currentTimeMillis()
        }
    }
    val now = nowMillis ?: ticking
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.XSmall)) {
        if (maxWidth >= BranchSyncWideWidth) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
            ) {
                BranchRefLine(status, Modifier.weight(1f))
                SyncLine(status, now)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.RowTwoLineGap)) {
                BranchRefLine(status, Modifier.fillMaxWidth())
                SyncLine(status, now)
            }
        }
    }
}

/** 分支行：分支名等宽显示，后接上游（与本地同名时只写远端名）；分离 HEAD 显示提交号；超出宽度时单行横滑。 */
@Composable
private fun BranchRefLine(status: GitStatus, modifier: Modifier) {
    val tracking = status.tracking
    val upstream = tracking.upstream
    val missing = tracking.upstreamMissing == true && upstream != null
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val label = branchLabel(status.branch, status.detached, status.head?.take(7), status.unborn)
    Row(
        modifier = modifier.heightIn(min = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = if (status.detached) Icons.Rounded.Commit else Icons.Rounded.AccountTree,
            contentDescription = null,
            tint = muted,
            modifier = Modifier.size(16.dp),
        )
        val scroll = rememberScrollState()
        Row(
            modifier = Modifier.weight(1f, fill = false)
                .horizontalFadingEdges(scroll, length = 20.dp)
                .horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = InfinityTypography.labelLarge.copy(fontFamily = InfinityMonospace),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            when {
                status.detached || missing -> Unit
                upstream == null -> {
                    GitTrackingSeparator(muted)
                    Text(
                        text = stringResource(Res.string.git_panel_no_upstream),
                        style = InfinityTypography.bodySmall,
                        color = muted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                else -> {
                    Text(
                        text = "  →  ",
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = gitUpstreamLabel(status.branch, upstream),
                        style = InfinityTypography.labelLarge.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.Normal),
                        color = muted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/**
 * 同步行：落后、领先计数（都为 0 时显示“已同步”，无法确定时显示中性提示），后接抓取时间。
 */
@Composable
private fun SyncLine(status: GitStatus, now: Long) {
    val tracking = status.tracking
    val upstream = tracking.upstream
    if (status.detached || upstream == null) return
    if (tracking.upstreamMissing == true) {
        Text(
            text = stringResource(Res.string.git_panel_upstream_missing, upstream),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(GitPanelTags.TRACKING),
        )
        return
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val fetchAge = gitFetchAge(status.lastFetchSeconds, now)
    val ahead = gitTrackingCount(tracking.ahead, tracking.truncated)
    val behind = gitTrackingCount(tracking.behind, tracking.truncated)
    val separatorColor = MaterialTheme.colorScheme.outline
    val scroll = rememberScrollState()
    Row(
        modifier = Modifier.heightIn(min = 20.dp)
            .horizontalFadingEdges(scroll, length = 20.dp)
            .horizontalScroll(scroll)
            .testTag(GitPanelTags.TRACKING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val synced = ahead == null && behind == null && !tracking.countsUnknown
        // 从未抓取时“已同步”没有依据，只显示抓取时间；本地领先或落后的计数照常显示。
        if (!(synced && fetchAge == GitFetchAge.Never)) {
            when {
                tracking.countsUnknown -> SyncCount(Icons.AutoMirrored.Rounded.HelpOutline, stringResource(Res.string.git_panel_tracking_unknown), muted)
                synced -> SyncCount(Icons.Rounded.Check, stringResource(Res.string.git_panel_synced), muted)
                else -> {
                    if (behind != null) {
                        SyncCount(Icons.Rounded.ArrowDownward, stringResource(Res.string.git_panel_behind, behind), MaterialTheme.infinityDomainColors.warning)
                    }
                    if (behind != null && ahead != null) GitTrackingSeparator(separatorColor)
                    if (ahead != null) {
                        SyncCount(Icons.Rounded.ArrowUpward, stringResource(Res.string.git_panel_ahead, ahead), MaterialTheme.colorScheme.primary)
                    }
                }
            }
            GitTrackingSeparator(separatorColor)
        }
        Text(fetchAgeLabel(fetchAge), style = InfinityTypography.bodySmall, color = muted, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun GitTrackingSeparator(color: Color) {
    Text(
        text = " $InfinityMetaSeparator ",
        style = InfinityTypography.bodySmall,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.clearAndSetSemantics { },
    )
}

@Composable
private fun SyncCount(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(
            text = text,
            style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun fetchAgeLabel(age: GitFetchAge): String = when (age) {
    GitFetchAge.Never -> stringResource(Res.string.git_panel_fetch_never)
    GitFetchAge.JustNow -> stringResource(Res.string.git_panel_fetch_just_now)
    is GitFetchAge.Minutes -> pluralStringResource(Res.plurals.git_panel_fetch_minutes, age.value, age.value)
    is GitFetchAge.Hours -> pluralStringResource(Res.plurals.git_panel_fetch_hours, age.value, age.value)
    is GitFetchAge.Days -> pluralStringResource(Res.plurals.git_panel_fetch_days, age.value, age.value)
}

@Composable
internal fun branchLabel(branch: String?, detached: Boolean, headShortSha: String?, unborn: Boolean): String {
    val name = when {
        detached -> stringResource(Res.string.git_panel_branch_detached, headShortSha.orEmpty())
        branch != null -> branch
        else -> stringResource(Res.string.git_panel_branch_unknown)
    }
    return if (unborn) stringResource(Res.string.git_panel_branch_unborn, name) else name
}

@Composable
internal fun changeCountLabel(count: Int, truncated: Boolean): String = when {
    truncated -> pluralStringResource(Res.plurals.git_panel_change_count_truncated, count, count)
    count == 0 -> stringResource(Res.string.git_panel_no_changes)
    else -> pluralStringResource(Res.plurals.git_panel_change_count, count, count)
}

// —— 工作区变更 ——

@Composable
private fun ChangesContent(load: GitLoad<GitStatus>, actions: GitPanelActions) = GitLoadContent(load, "git_changes_state") { status ->
    // 面板只读：提交、推送等写操作由用户直接告诉 Agent。
    val readonlyHint = stringResource(Res.string.git_panel_readonly_hint)
    when (status) {
        GitLoad.Loading -> GitPanelStateMessage(loading = true)
        is GitLoad.Failed -> GitPanelStateMessage(problem = status.problem, onRetry = actions.onRefresh)
        is GitLoad.Ready -> {
            val value = status.value
            if (value.isClean) {
                GitPanelStateMessage(
                    message = stringResource(if (value.unborn) Res.string.git_panel_empty_repository else Res.string.git_panel_clean),
                    hint = readonlyHint,
                )
            } else {
                val hint = listOfNotNull(
                    if (value.unborn) stringResource(Res.string.git_panel_empty_repository) else null,
                    readonlyHint,
                )
                // 列表各项等高：惰性列表看不到屏幕外的行，按三组全部变更算出是否有带路径第二行的项。
                val twoLine = GitChangeGroup.entries.any { group -> value.group(group).entries.any { it.hasSecondaryLine() } }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(GitPanelTags.CHANGES_LIST),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 16.dp),
                ) {
                    if (hint.isNotEmpty()) {
                        item(key = "hint", contentType = "hint") { PanelHint(text = hint.joinToString("\n")) }
                    }
                    GitChangeGroup.entries.forEach { group ->
                        changeGroup(group, value.group(group), actions, twoLine)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.changeGroup(group: GitChangeGroup, list: GitChangeList, actions: GitPanelActions, twoLine: Boolean) {
    if (list.entries.isEmpty()) return
    item(key = "header-${group.name}", contentType = "header") {
        GroupHeader(
            text = stringResource(
                Res.string.git_panel_group_header,
                stringResource(
                    when (group) {
                        GitChangeGroup.STAGED -> Res.string.git_panel_group_staged
                        GitChangeGroup.UNSTAGED -> Res.string.git_panel_group_unstaged
                        GitChangeGroup.UNTRACKED -> Res.string.git_panel_group_untracked
                    },
                ),
                list.size,
            ),
        )
    }
    items(list.entries, key = { "${group.name}:${it.path}" }, contentType = { "change" }) { change ->
        ChangeRow(
            change = change,
            untracked = group == GitChangeGroup.UNTRACKED,
            onClick = { actions.onOpenChange(group, change) },
            modifier = Modifier.testTag(GitPanelTags.change(group, change.path)),
            twoLine = twoLine,
        )
    }
    if (list.truncated) {
        item(key = "truncated-${group.name}", contentType = "footer") {
            FooterNote(pluralStringResource(Res.plurals.git_panel_group_truncated, list.size, list.size))
        }
    }
}

@Composable
private fun GroupHeader(text: String) {
    Text(
        text = text,
        style = InfinityTypography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = InfinitySpacing.Large, bottom = InfinitySpacing.XSmall)
            .semantics { heading() },
    )
}

@Composable
private fun PanelHint(text: String) {
    Text(
        text = text,
        style = InfinityTypography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.XSmall),
    )
}

@Composable
private fun FooterNote(text: String) {
    Text(
        text = text,
        style = InfinityTypography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.Small),
    )
}

@Composable
private fun ChangeRow(
    change: GitFileChange,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    untracked: Boolean = false,
    twoLine: Boolean = change.hasSecondaryLine(),
) {
    val kindLabel = if (untracked) stringResource(Res.string.git_panel_group_untracked) else changeKindLabel(change.kind)
    val linesA11y = if (change.addedLines != null && change.removedLines != null) {
        stringResource(Res.string.git_panel_lines_a11y, change.addedLines, change.removedLines)
    } else null
    val name = change.path.substringAfterLast('/')
    val directory = change.path.substringBeforeLast('/', missingDelimiterValue = "")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = changeRowMinHeight(twoLine || change.hasSecondaryLine()))
            .clip(InfinityShapeTokens.Medium)
            .clickable(role = Role.Button, onClickLabel = change.path, onClick = onClick)
            .semantics { contentDescription = listOfNotNull(kindLabel, change.path, linesA11y).joinToString(" ") }
            .padding(horizontal = InfinitySpacing.XSmall, vertical = InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        ChangeKindBadge(change.kind, untracked)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.RowTwoLineGap)) {
            // 列表各项等高：文件名与路径各限一行，中间省略保留扩展名与末级目录；完整路径见无障碍描述。
            InfinityIdentifierText(
                text = name,
                style = InfinityTypography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            val secondary = when {
                change.kind == GitChangeKind.RENAMED && change.oldPath != null ->
                    stringResource(Res.string.git_panel_renamed_from, change.oldPath)
                directory.isNotEmpty() -> directory
                else -> null
            }
            if (secondary != null) {
                InfinityIdentifierText(
                    text = secondary,
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
        }
        if (change.showsLineCounts()) {
            LineCounts(change)
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** 变更行是否带第二行（重命名来源或所在目录），与 [ChangeRow] 内 secondary 的判定一致。 */
private fun GitFileChange.hasSecondaryLine(): Boolean =
    (kind == GitChangeKind.RENAMED && oldPath != null) || path.substringBeforeLast('/', missingDelimiterValue = "").isNotEmpty()

/**
 * 变更行最小高度。列表各项等高：同列表有双行项时，单行项也取双行高并垂直居中。
 * 双行高 = 上下内边距 8dp×2 + 文件名 bodyMedium 一行 + 行距 2dp + 路径 bodySmall 一行，
 * 默认字号下为 16 + 20 + 2 + 18 = 56dp；行高按当前字号缩放实算，大字号下仍与双行项一致。
 */
@Composable
private fun changeRowMinHeight(twoLine: Boolean): Dp = with(LocalDensity.current) {
    val text = if (twoLine) {
        InfinityTypography.bodyMedium.lineHeight.toDp() + InfinitySpacing.RowTwoLineGap + InfinityTypography.bodySmall.lineHeight.toDp()
    } else {
        InfinityTypography.bodyMedium.lineHeight.toDp()
    }
    maxOf(InfinitySpacing.MinimumTouchTarget, text + InfinitySpacing.Small * 2)
}

/** 行数统计：只显示非零的一侧；二进制文件写明，其它无法统计的情况不显示。 */
@Composable
private fun LineCounts(change: GitFileChange) {
    val style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum")
    if (change.linesSkipped == "binary") {
        Text(
            stringResource(Res.string.git_panel_lines_binary),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    val added = change.addedLines ?: 0
    val removed = change.removedLines ?: 0
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (added > 0) Text("+$added", style = style, color = MaterialTheme.infinityDomainColors.success, maxLines = 1, softWrap = false)
        if (removed > 0) Text("\u2212$removed", style = style, color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun changeKindLabel(kind: GitChangeKind): String = stringResource(
    when (kind) {
        GitChangeKind.ADDED -> Res.string.git_panel_change_added
        GitChangeKind.MODIFIED -> Res.string.git_panel_change_modified
        GitChangeKind.DELETED -> Res.string.git_panel_change_deleted
        GitChangeKind.RENAMED -> Res.string.git_panel_change_renamed
    },
)

/** 资源行的单字母状态入口，和 Git 列表共用状态缩写与无障碍文案。 */
@Composable
fun GitChangeMark(ref: GitChangeRef, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = when (ref.change.kind) {
        GitChangeKind.MODIFIED -> scheme.primary
        GitChangeKind.DELETED -> scheme.error
        else -> scheme.tertiary
    }
    val kind = if (ref.group == GitChangeGroup.UNTRACKED) {
        stringResource(Res.string.git_panel_group_untracked)
    } else {
        changeKindLabel(ref.change.kind)
    }
    val action = stringResource(Res.string.file_change_open_diff_action)
    InfinityIconButton(
        onClick = onClick,
        modifier = modifier.size(36.dp),
        contentDescription = listOf(action, kind, ref.path).joinToString(", "),
    ) {
        Text(
            text = ref.mark,
            softWrap = false,
            modifier = Modifier
                .clearAndSetSemantics {}
                .clip(RoundedCornerShape(6.dp))
                .background(color.copy(alpha = 0.09f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = InfinityTypography.labelMedium,
            fontFamily = InfinityMonospace,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChangeKindBadge(kind: GitChangeKind, untracked: Boolean = false) {
    val domain = MaterialTheme.infinityDomainColors
    val letter = kind.mark(untracked)
    val color = if (untracked) MaterialTheme.colorScheme.onSurfaceVariant else when (kind) {
        GitChangeKind.ADDED -> domain.success
        GitChangeKind.MODIFIED -> domain.warning
        GitChangeKind.DELETED -> MaterialTheme.colorScheme.error
        GitChangeKind.RENAMED -> domain.info
    }
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = letter, style = InfinityTypography.labelMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

// —— 本地分支 ——

@Composable
private fun BranchesContent(
    load: GitLoad<GitBranchList>,
    actions: GitPanelActions,
    worktrees: List<WorktreeEntry> = emptyList(),
    currentWorktreePath: String? = null,
) = GitLoadContent(load, "git_branches_state") { branches ->
    when (branches) {
        GitLoad.Loading -> GitPanelStateMessage(loading = true)
        is GitLoad.Failed -> GitPanelStateMessage(problem = branches.problem, onRetry = actions.onRefresh)
        is GitLoad.Ready -> {
            val value = branches.value
            if (value.branches.isEmpty()) {
                GitPanelStateMessage(message = stringResource(Res.string.git_panel_no_branches))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(GitPanelTags.BRANCHES_LIST),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 16.dp),
                ) {
                    items(value.branches, key = { it.name }, contentType = { "branch" }) { branch ->
                        BranchRow(branch)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (value.truncated) {
                        item(key = "truncated", contentType = "footer") {
                            FooterNote(pluralStringResource(Res.plurals.git_panel_branches_truncated, value.branches.size, value.branches.size))
                        }
                    }
                    worktreeSection(entries = worktrees, currentPath = currentWorktreePath, onSelect = null)
                }
            }
        }
    }
}

/** 分支行只读展示：名称（当前分支带标记）、提交与标题、相对上游的领先落后。 */
@Composable
private fun BranchRow(branch: GitBranch) {
    val ahead = gitTrackingCount(branch.tracking.ahead, branch.tracking.truncated)
    val behind = gitTrackingCount(branch.tracking.behind, branch.tracking.truncated)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .semantics(mergeDescendants = true) {}
            .testTag(GitPanelTags.branch(branch.name))
            .padding(horizontal = InfinitySpacing.XSmall, vertical = InfinitySpacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (branch.current) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(Res.string.git_panel_branch_current),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = branch.name,
                    style = InfinityTypography.bodyMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontWeight = if (branch.current) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            val metaSegments = listOfNotNull(branch.shortSha, branch.title?.takeIf(String::isNotBlank))
            if (metaSegments.isNotEmpty()) {
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        segments = metaSegments,
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        if (ahead != null || behind != null) {
            Column(horizontalAlignment = Alignment.End) {
                val style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum")
                if (ahead != null) {
                    Text("\u2191$ahead", style = style, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                }
                if (behind != null) {
                    Text("\u2193$behind", style = style, color = MaterialTheme.infinityDomainColors.warning, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

// —— 最近提交 ——

@Composable
private fun CommitsContent(load: GitLoad<GitCommitLog>, actions: GitPanelActions) = GitLoadContent(load, "git_commits_state") { log ->
    when (log) {
        GitLoad.Loading -> GitPanelStateMessage(loading = true)
        is GitLoad.Failed -> GitPanelStateMessage(problem = log.problem, onRetry = actions.onRefresh)
        is GitLoad.Ready -> {
            val value = log.value
            if (value.commits.isEmpty()) {
                GitPanelStateMessage(message = stringResource(Res.string.git_panel_no_commits))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(GitPanelTags.COMMITS_LIST),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 16.dp),
                ) {
                    items(value.commits, key = { it.sha }, contentType = { "commit" }) { commit ->
                        CommitRow(commit, onClick = { actions.onOpenCommit(commit) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (value.truncated) {
                        item(key = "truncated", contentType = "footer") {
                            FooterNote(pluralStringResource(Res.plurals.git_panel_commits_truncated, value.commits.size, value.commits.size))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommitRow(commit: GitCommitSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(GitPanelTags.commit(commit.sha))
            .padding(horizontal = InfinitySpacing.XSmall, vertical = InfinitySpacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = commit.title,
                    style = InfinityTypography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            CommitMeta(commit)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CommitMeta(commit: GitCommitSummary) {
    InfinityScrollingLine(Modifier.fillMaxWidth()) {
        Text(
            text = commit.shortSha,
            style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(InfinitySpacing.Small))
        InfinityMetaLine(
            segments = listOf(commit.authorName.ifBlank { commit.authorEmail }, formatCommitTime(commit)),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private val CommitTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 按提交自身记录的时区显示，与 git log 一致，且不随设备时区变化。 */
internal fun formatCommitTime(commit: GitCommitSummary): String {
    val offset = ZoneOffset.ofTotalSeconds(commit.authorTimezoneSeconds.coerceIn(-MAX_OFFSET_SECONDS, MAX_OFFSET_SECONDS))
    return Instant.ofEpochSecond(commit.authorTimeSeconds).atOffset(offset).format(CommitTimeFormat)
}

private const val MAX_OFFSET_SECONDS = 18 * 3600

@Composable
private fun CommitDetailContent(detail: GitPanelDetail.Commit, actions: GitPanelActions) {
    LazyColumn(modifier = Modifier.fillMaxSize().testTag(GitPanelTags.COMMIT_FILES)) {
        item(key = "summary", contentType = "summary") {
            CommitSummaryCard(detail.summary, (detail.detail as? GitLoad.Ready)?.value)
        }
        when (val files = detail.detail) {
            GitLoad.Loading -> item(key = "loading", contentType = "state") {
                GitPanelStateMessage(loading = true, scrollable = false, modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp))
            }
            is GitLoad.Failed -> item(key = "failed", contentType = "state") {
                GitPanelStateMessage(
                    problem = files.problem,
                    onRetry = actions.onRefresh,
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                )
            }
            is GitLoad.Ready -> {
                val list = files.value.files
                // 列表各项等高：按全部提交文件算出是否有带第二行的项。
                val twoLine = list.entries.any { it.hasSecondaryLine() }
                item(key = "files-header", contentType = "header") {
                    GroupHeader(
                        if (list.entries.isEmpty()) {
                            stringResource(Res.string.git_panel_commit_no_files)
                        } else {
                            pluralStringResource(Res.plurals.git_panel_commit_files, list.size, list.size)
                        },
                    )
                }
                items(list.entries, key = { "file:${it.path}" }, contentType = { "change" }) { change ->
                    ChangeRow(change = change, onClick = { actions.onOpenCommitFile(change) }, twoLine = twoLine)
                }
                if (list.truncated) {
                    item(key = "files-truncated", contentType = "footer") {
                        FooterNote(pluralStringResource(Res.plurals.git_panel_commit_files_truncated, list.size, list.size))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommitSummaryCard(summary: GitCommitSummary, detail: GitCommitDetail?) {
    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
        ) {
            CommitMeta(summary)
            val body = detail?.message?.trim()?.substringAfter('\n', missingDelimiterValue = "")?.trim().orEmpty()
            if (body.isNotEmpty()) {
                Text(
                    text = body,
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 12,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityIdentifierText(
                text = summary.sha,
                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// —— 差异与状态 ——

@Composable
private fun DiffContent(load: GitLoad<FileDiffModel>, onRetry: () -> Unit) = GitLoadContent(load, "git_diff_state") { diff ->
    when (diff) {
        GitLoad.Loading -> GitPanelStateMessage(loading = true)
        is GitLoad.Failed -> GitPanelStateMessage(problem = diff.problem, onRetry = onRetry)
        // 父容器高度有界（面板剩余高度），视口可用 Dp.Infinity 填满。
        is GitLoad.Ready -> FileDiffView(
            model = diff.value,
            modifier = Modifier.fillMaxWidth().testTag(GitPanelTags.DIFF),
            maxViewportHeight = Dp.Infinity,
        )
    }
}

@Composable
internal fun problemMessage(problem: GitPanelProblem): String = stringResource(
    when (problem.kind) {
        GitProblemKind.PYTHON_UNAVAILABLE -> Res.string.git_panel_error_python
        GitProblemKind.NOT_REPOSITORY -> Res.string.git_panel_error_not_repository
        GitProblemKind.WORKSPACE_UNAVAILABLE -> Res.string.git_panel_error_workspace
        GitProblemKind.TIMED_OUT -> Res.string.git_panel_error_timeout
        GitProblemKind.UNSAFE_PATH -> Res.string.git_panel_error_unsafe_path
        GitProblemKind.FAILED -> Res.string.git_panel_error_failed
    },
)

@Composable
private fun GitPanelStateMessage(
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    problem: GitPanelProblem? = null,
    message: String? = null,
    hint: String? = null,
    onRetry: (() -> Unit)? = null,
    scrollable: Boolean = true,
) {
    val text = when {
        loading -> stringResource(Res.string.shared_loading)
        problem != null -> problemMessage(problem)
        else -> message.orEmpty()
    }
    val isError = problem != null && problem.kind != GitProblemKind.NOT_REPOSITORY
    // 有界容器内居中，内容超出高度（大字体、长说明）时可在自身范围内滚动；
    // 放在 Lazy 列表条目里时由调用方关闭滚动，避免同向嵌套滚动。
    Box(
        modifier = modifier
            .then(if (scrollable) Modifier.fillMaxSize() else Modifier)
            .testTag(GitPanelTags.STATE)
            .semantics { liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(InfinitySpacing.XLarge),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (loading) {
                InfinityLinearProgressIndicator(modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth())
                Spacer(modifier = Modifier.height(InfinitySpacing.Medium))
            }
            Text(
                text = text,
                style = InfinityTypography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            val problemDetailText = problem?.detail?.takeIf { it.isNotBlank() }
            if (problemDetailText != null) {
                Spacer(modifier = Modifier.height(InfinitySpacing.XSmall))
                Text(
                    text = problemDetailText,
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (hint != null) {
                Spacer(modifier = Modifier.height(InfinitySpacing.Small))
                Text(
                    text = hint,
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (onRetry != null && problem != null && problem.kind != GitProblemKind.PYTHON_UNAVAILABLE) {
                Spacer(modifier = Modifier.height(InfinitySpacing.Medium))
                InfinityRetryButton(onClick = onRetry)
            }
        }
    }
}

// —— 资源管理器入口 ——

/** 分支 · 改动数 · ↑领先 ↓落后；会话顶栏与资源管理器入口共用。 */
@Composable
internal fun gitSummaryLine(summary: GitEntrySummary.Repository, compactChanges: Boolean = false): String =
    branchLabel(summary.branch, summary.detached, summary.headShortSha, summary.unborn) + gitSummarySuffix(summary, compactChanges)

/** 分支名之后的“ · 改动数 · ↑领先 · ↓落后”；顶栏单独排版，让长分支名先被截断。 */
@Composable
internal fun gitSummarySuffix(summary: GitEntrySummary.Repository, compactChanges: Boolean = false): String =
    gitSummaryCounts(summary, compactChanges).joinToString(separator = " · ", prefix = " · ")  // wrap-check: allow 顶栏单行逐级收缩

/** 改动数、↑领先与↓落后，各为一段。 */
@Composable
internal fun gitSummaryCounts(summary: GitEntrySummary.Repository, compactChanges: Boolean = false): List<String> {
    val changes = if (compactChanges && !summary.truncated && summary.changeCount > 0) {
        pluralStringResource(Res.plurals.git_top_bar_changes, summary.changeCount, summary.changeCount)
    } else changeCountLabel(summary.changeCount, summary.truncated)
    return listOfNotNull(
        changes,
        gitTrackingCount(summary.ahead, null)?.let { "\u2191$it" },
        gitTrackingCount(summary.behind, null)?.let { "\u2193$it" },
    )
}

/** 会话工作区状态区中的 Git 入口：显示分支与改动数，点击打开 Git 变更面板。[GitEntrySummary.Hidden] 时不显示。 */
@Composable
fun GitWorkspaceEntry(
    summary: GitEntrySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitle = when (summary) {
        GitEntrySummary.Hidden -> return
        is GitEntrySummary.Repository ->
            listOf(branchLabel(summary.branch, summary.detached, summary.headShortSha, summary.unborn)) + gitSummaryCounts(summary)
        GitEntrySummary.Loading -> listOf(stringResource(Res.string.git_panel_entry_loading))
        GitEntrySummary.PythonUnavailable -> listOf(stringResource(Res.string.git_panel_entry_python_unavailable))
        GitEntrySummary.Failed -> listOf(stringResource(Res.string.git_panel_entry_failed))
    }
    val accent: Color = when (summary) {
        is GitEntrySummary.Repository -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val label = stringResource(Res.string.git_panel_entry_cd)
    BettboxListGroup(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .testTag(GitPanelTags.ENTRY)
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.RowTwoLineVertical),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountTree,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(InfinitySpacing.RowIconSize),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.RowTwoLineGap)) {
                Text(
                    text = stringResource(Res.string.git_panel_title),
                    style = InfinityTypography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                InfinityMetaLine(
                    segments = subtitle,
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
