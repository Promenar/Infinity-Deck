package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_task_clear_completed
import com.promenar.infinity.resources.chat_task_continue
import com.promenar.infinity.resources.chat_task_hide
import com.promenar.infinity.resources.chat_task_mark_completed
import com.promenar.infinity.resources.chat_task_step_doing
import com.promenar.infinity.resources.chat_task_step_done
import com.promenar.infinity.resources.chat_task_step_dropped
import com.promenar.infinity.resources.chat_task_step_todo
import com.promenar.infinity.resources.run_card_steps_completed
import com.promenar.infinity.resources.run_detail_elapsed_minutes
import com.promenar.infinity.resources.run_detail_elapsed_seconds
import com.promenar.infinity.resources.run_detail_group_done
import com.promenar.infinity.resources.run_detail_jobs_finished
import com.promenar.infinity.resources.run_detail_jobs_running
import com.promenar.infinity.resources.run_detail_more
import com.promenar.infinity.resources.run_detail_status_done
import com.promenar.infinity.resources.run_detail_status_paused
import com.promenar.infinity.resources.run_detail_status_running
import com.promenar.infinity.resources.run_detail_step_collapse
import com.promenar.infinity.resources.run_detail_step_expand
import com.promenar.infinity.resources.run_detail_step_of
import com.promenar.infinity.resources.run_detail_tab_background
import com.promenar.infinity.resources.run_detail_tab_plan
import com.promenar.infinity.resources.run_detail_tab_state
import com.promenar.infinity.resources.run_detail_title_default
import com.promenar.infinity.resources.run_detail_current
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.rememberPanelTabPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Dp
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.promenar.infinity.ui.chat.chatCardBorderColor
import com.promenar.infinity.ui.chat.chatCardContainerColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.state.StateBoardSnapshot
import com.promenar.infinity.data.state.StateOperation
import com.promenar.infinity.ui.chat.ChatViewModel
import com.promenar.infinity.ui.chat.TaskPanelStep
import com.promenar.infinity.ui.chat.TaskPanelStepStatus
import com.promenar.infinity.ui.chat.TaskPanelUiState
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.inspectorTopGap
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import kotlinx.coroutines.delay
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import com.promenar.infinity.ui.theme.InfinityMotion
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.ui.semantics.contentDescription
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.promenar.infinity.ui.theme.InfinityShapeTokens

enum class RunDetailTab { PLAN, BACKGROUND, STATE }

/** 详情面板可显示的页：没有内容的页不出现；首选页不可用时退回第一页。 */
internal fun runDetailTabs(hasPlan: Boolean, hasBackground: Boolean, hasState: Boolean): List<RunDetailTab> = buildList {
    if (hasPlan) add(RunDetailTab.PLAN)
    if (hasBackground) add(RunDetailTab.BACKGROUND)
    if (hasState) add(RunDetailTab.STATE)
}

/**
 * 运行详情：计划、后台任务与状态面板分页查看；本次运行的统计挂在对应回复下方，这里不显示。
 * 标题区写清当前进度与用时；隐藏或清除计划收进右上角菜单。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RunDetailSheet(
    initialTab: RunDetailTab?,
    plan: TaskPanelUiState?,
    isGenerating: Boolean,
    turnStartedAt: Long?,
    activity: AgentActivityState?,
    stateBoard: StateBoardSnapshot?,
    onDismiss: () -> Unit,
    onContinue: () -> Unit,
    onComplete: () -> Unit,
    onHidePlan: () -> Unit,
    onClearPlan: () -> Unit,
    onEditState: suspend (Long, StateOperation) -> String?,
    onRemoveState: suspend (Long) -> String?,
) {
    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Large, contentDragsSheet = false) {
        RunDetailContent(
            initialTab = initialTab,
            plan = plan,
            isGenerating = isGenerating,
            turnStartedAt = turnStartedAt,
            activity = activity,
            stateBoard = stateBoard,
            onDismiss = onDismiss,
            onContinue = onContinue,
            onComplete = onComplete,
            onHidePlan = onHidePlan,
            onClearPlan = onClearPlan,
            onEditState = onEditState,
            onRemoveState = onRemoveState,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/** 运行详情正文；[nowMillis] 固定时（截图预览）不再按秒刷新用时。 */
@Composable
internal fun RunDetailContent(
    initialTab: RunDetailTab?,
    plan: TaskPanelUiState?,
    isGenerating: Boolean,
    turnStartedAt: Long?,
    activity: AgentActivityState?,
    stateBoard: StateBoardSnapshot?,
    onDismiss: () -> Unit,
    onContinue: () -> Unit,
    onComplete: () -> Unit,
    onHidePlan: () -> Unit,
    onClearPlan: () -> Unit,
    onEditState: suspend (Long, StateOperation) -> String?,
    onRemoveState: suspend (Long) -> String?,
    modifier: Modifier = Modifier,
    nowMillis: Long? = null,
) {
    val tabs = runDetailTabs(
        hasPlan = plan != null,
        hasBackground = activity?.isEmpty == false,
        hasState = stateBoard?.board != null,
    )
    var selected by remember { mutableStateOf(initialTab?.takeIf { it in tabs } ?: tabs.firstOrNull()) }
    val tab = selected?.takeIf { it in tabs } ?: tabs.firstOrNull()
    var now by remember { mutableLongStateOf(nowMillis ?: System.currentTimeMillis()) }
    LaunchedEffect(isGenerating, nowMillis) {
        while (isGenerating && nowMillis == null) { now = System.currentTimeMillis(); delay(1_000) }
    }
    Column(modifier.fillMaxWidth().testTag(UiTags.CHAT_RUN_SHEET)) {
        RunDetailHeader(
            plan = plan,
            isGenerating = isGenerating,
            elapsedMillis = turnStartedAt?.takeIf { isGenerating }?.let { (now - it).coerceAtLeast(0) },
            activity = activity,
            onHidePlan = onHidePlan.takeIf { plan != null && !plan.isCompleted },
            onClearPlan = onClearPlan.takeIf { plan?.isCompleted == true && !isGenerating },
        )
        val activeTab = tab ?: tabs.firstOrNull()
        if (tabs.size > 1 && activeTab != null) {
            val pagerState = rememberPanelTabPagerState(tabs = tabs, selected = activeTab, onSelect = { selected = it })
            RunDetailTabs(
                tabs = tabs,
                selected = activeTab,
                plan = plan,
                activity = activity,
                onSelect = { selected = it },
                pagerState = pagerState,
            )
            HorizontalPager(
                state = pagerState,
                key = { tabs[it] },
                verticalAlignment = Alignment.Top,
                userScrollEnabled = !com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { pageIndex ->
                Box(Modifier.fillMaxSize()) {
                    when (tabs[pageIndex]) {
                        RunDetailTab.PLAN -> plan?.let {
                            RunPlanTab(it, isGenerating, onContinue = { onDismiss(); onContinue() }, onComplete = onComplete)
                        }
                        RunDetailTab.BACKGROUND -> activity?.let { state ->
                            AgentActivityTabContent(state, onOpenLog = { path -> onDismiss(); state.access.onOpenLog(path) }, modifier = Modifier.fillMaxSize())
                        }
                        RunDetailTab.STATE -> stateBoard?.let { snapshot ->
                            StateBoardContent(
                                snapshot = snapshot,
                                isGenerating = isGenerating,
                                onEdit = onEditState,
                                onRemove = onRemoveState,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when (activeTab) {
                    RunDetailTab.PLAN -> plan?.let {
                        RunPlanTab(it, isGenerating, onContinue = { onDismiss(); onContinue() }, onComplete = onComplete)
                    }
                    RunDetailTab.BACKGROUND -> activity?.let { state ->
                        AgentActivityTabContent(state, onOpenLog = { path -> onDismiss(); state.access.onOpenLog(path) }, modifier = Modifier.fillMaxSize())
                    }
                    RunDetailTab.STATE -> stateBoard?.let { snapshot ->
                        StateBoardContent(
                            snapshot = snapshot,
                            isGenerating = isGenerating,
                            onEdit = onEditState,
                            onRemove = onRemoveState,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    null -> Unit
                }
            }
        }
    }
}

/** 状态卡的状态标签：进行中带呼吸圆点，完成用成功色，暂停用中性色。 */
private enum class RunStatus { RUNNING, DONE, PAUSED }

/**
 * B 档统一 56dp 轻页头（y=4..60dp, x=16dp）：
 * - 第一行：标题与右侧更多菜单（隐藏或清除计划），严格对齐全站 16dp 左基线；
 * - 第二行元信息：状态圆点 + 状态文案 · 第 N / M 步 · 后台任务数 · 等宽用时。
 */
@Composable
private fun RunDetailHeader(
    plan: TaskPanelUiState?,
    isGenerating: Boolean,
    elapsedMillis: Long?,
    activity: AgentActivityState?,
    onHidePlan: (() -> Unit)?,
    onClearPlan: (() -> Unit)?,
) {
    val status = when {
        isGenerating -> RunStatus.RUNNING
        plan?.isCompleted == true -> RunStatus.DONE
        plan != null -> RunStatus.PAUSED
        else -> null
    }
    val jobs = activity?.jobs.orEmpty()
    val groups = backgroundJobGroups(jobs)
    val summary = listOfNotNull(
        status?.let {
            when (it) {
                RunStatus.RUNNING -> stringResource(Res.string.run_detail_status_running)
                RunStatus.DONE -> stringResource(Res.string.run_detail_status_done)
                RunStatus.PAUSED -> stringResource(Res.string.run_detail_status_paused)
            }
        },
        plan?.let { runPlanStepSummary(it) }?.let {
            when (it) {
                is RunPlanStepSummary.AtStep -> stringResource(Res.string.run_detail_step_of, it.position, it.total)
                is RunPlanStepSummary.Finished -> stringResource(Res.string.run_card_steps_completed, it.done, it.total)
            }
        },
        groups.running.size.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.run_detail_jobs_running, it, it) },
        groups.finished.size.takeIf { it > 0 }?.let { stringResource(Res.string.run_detail_jobs_finished, it) },
    )
    val hasMenu = onHidePlan != null || onClearPlan != null
    val clock = elapsedMillis?.let { runClockText(it) }
    val spokenClock = elapsedMillis?.let { runElapsedText(it) }
    val statusDotColor = when (status) {
        RunStatus.RUNNING -> MaterialTheme.infinityDomainColors.signalOn
        RunStatus.DONE -> MaterialTheme.infinityDomainColors.success
        RunStatus.PAUSED -> MaterialTheme.colorScheme.outline
        null -> null
    }
    val dotPulsing = status == RunStatus.RUNNING &&
        rememberAnimationsEnabled() &&
        !LocalInspectionMode.current &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current
    val dotAlphaState = if (dotPulsing) {
        val transition = rememberInfiniteTransition(label = "run_status_dot")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "run_status_dot_alpha",
        )
    } else null
    val title = plan?.title?.takeIf(String::isNotBlank) ?: stringResource(Res.string.run_detail_title_default)

    com.promenar.infinity.ui.common.InfinityInspectorTopBar(
        title = title,
        modifier = Modifier.testTag(UiTags.CHAT_RUN_STATUS_CARD),
        meta = if (summary.isNotEmpty() || clock != null) {
            {
                statusDotColor?.let { dotColor ->
                    Box(
                        Modifier
                            .size(7.dp)
                            .graphicsLayer { alpha = dotAlphaState?.value ?: 1f }
                            .background(dotColor, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary.joinToString(" $InfinityMetaSeparator "),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (summary.isNotEmpty() && clock != null) {
                    Text(" $InfinityMetaSeparator ", maxLines = 1, softWrap = false, modifier = Modifier.clearAndSetSemantics { })
                }
                clock?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.semantics { spokenClock?.let { spoken -> contentDescription = spoken } },
                    )
                }
            }
        } else null,
        actions = {
            if (hasMenu) {
                RunDetailMenu(onHidePlan, onClearPlan)
            }
        },
    )
}

@Composable
internal fun RunDetailMenu(onHidePlan: (() -> Unit)?, onClearPlan: (() -> Unit)?) {
    var menu by remember { mutableStateOf(false) }
    Box {
        InfinityIconButton(
            onClick = { menu = true },
            variant = InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Standard,
            contentDescription = stringResource(Res.string.run_detail_more),
            modifier = Modifier.size(48.dp).testTag(UiTags.CHAT_RUN_SHEET_MENU),
        ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = null)
        }
        InfinityDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            onHidePlan?.let { hide ->
                InfinityMenuItem(
                    text = { Text(stringResource(Res.string.chat_task_hide)) },
                    onClick = { menu = false; hide() },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(UiTags.CHAT_TASK_CLOSE),
                )
            }
            onClearPlan?.let { clear ->
                InfinityMenuItem(
                    text = { Text(stringResource(Res.string.chat_task_clear_completed)) },
                    onClick = { menu = false; clear() },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(UiTags.CHAT_TASK_CLOSE),
                )
            }
        }
    }
}

private val RunCardBarGap = 10.dp
private val RunCardBarMinWidth = 32.dp
private val RunCardBarHeight = 3.dp

/**
 * 状态卡第二行：左侧摘要与等宽用时，右侧进度条占满剩余宽度。摘要过长时先省略摘要，
 * 进度条至少保留 [RunCardBarMinWidth]；用时朗读为“用时 N 分 M 秒”，分隔符不朗读。
 */
@Composable
private fun RunCardMetaRow(
    summary: String?,
    clock: String?,
    spokenClock: String?,
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                summary?.let {
                    Text(it, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
                if (summary != null && clock != null) {
                    Text(" $InfinityMetaSeparator ", style = style, color = color, maxLines = 1, softWrap = false, modifier = Modifier.clearAndSetSemantics { })
                }
                clock?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.semantics { spokenClock?.let { spoken -> contentDescription = spoken } },
                    )
                }
            }
            progress?.let { value ->
                InfinityLinearProgressIndicator(
                    progress = { value },
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val bar = measurables.getOrNull(1)
        val gap = RunCardBarGap.roundToPx()
        val textMax = if (bar != null) (width - gap - RunCardBarMinWidth.roundToPx()).coerceAtLeast(0) else width
        val text = measurables[0].measure(Constraints(maxWidth = textMax))
        val barPlaceable = bar?.measure(
            Constraints.fixed(
                width = (width - (if (text.width > 0) text.width + gap else 0)).coerceAtLeast(0),
                height = RunCardBarHeight.roundToPx(),
            ),
        )
        val height = maxOf(text.height, barPlaceable?.height ?: 0)
        layout(width, height) {
            text.place(0, (height - text.height) / 2)
            barPlaceable?.place(width - barPlaceable.width, (height - barPlaceable.height) / 2)
        }
    }
}

@Composable
private fun RunStatusPill(status: RunStatus) {
    val scheme = MaterialTheme.colorScheme
    val (label, container, content) = when (status) {
        RunStatus.RUNNING -> Triple(stringResource(Res.string.run_detail_status_running), scheme.primaryContainer, scheme.onPrimaryContainer)
        RunStatus.DONE -> Triple(stringResource(Res.string.run_detail_status_done), MaterialTheme.infinityDomainColors.successContainer, MaterialTheme.infinityDomainColors.onSuccessContainer)
        RunStatus.PAUSED -> Triple(stringResource(Res.string.run_detail_status_paused), scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
    }
    val dotPulsing = status == RunStatus.RUNNING &&
        rememberAnimationsEnabled() &&
        !LocalInspectionMode.current &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current
    val dotAlphaState = if (dotPulsing) {
        val pulse = rememberInfiniteTransition(label = "run_status_pulse")
        pulse.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "run_status_dot",
        )
    } else null
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).graphicsLayer { alpha = dotAlphaState?.value ?: 1f }.background(content, CircleShape))
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** 状态卡用时：不足一小时为“分:秒”，否则“时:分:秒”。 */
internal fun runClockText(millis: Long): String {
    val total = (millis / 1_000).coerceAtLeast(0)
    val hours = total / 3_600
    val minutes = total % 3_600 / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** 后台任务分组：运行中在前、已结束在后，组内保持原顺序。 */
internal data class BackgroundJobGroups(val running: List<BackgroundJob>, val finished: List<BackgroundJob>)

internal fun backgroundJobGroups(jobs: List<BackgroundJob>): BackgroundJobGroups {
    val (finished, running) = jobs.partition { it.state.isTerminal }
    return BackgroundJobGroups(running, finished)
}

@Composable
private fun RunDetailTabs(
    tabs: List<RunDetailTab>,
    selected: RunDetailTab?,
    plan: TaskPanelUiState?,
    activity: AgentActivityState?,
    onSelect: (RunDetailTab) -> Unit,
    pagerState: PagerState? = null,
) {
    InfinityPanelTabs(
        tabs = tabs.map { tab ->
            when (tab) {
                RunDetailTab.PLAN -> InfinityPanelTab(
                    tab,
                    stringResource(Res.string.run_detail_tab_plan),
                    count = plan?.let { "${it.doneCount}/${it.totalCount}" },
                    testTag = UiTags.runSheetTab(tab.name),
                )
                RunDetailTab.BACKGROUND -> InfinityPanelTab(
                    tab,
                    stringResource(Res.string.run_detail_tab_background),
                    count = activity?.let { (it.jobs.size + it.schedules.size).takeIf { n -> n > 0 }?.toString() },
                    testTag = UiTags.runSheetTab(tab.name),
                )
                RunDetailTab.STATE -> InfinityPanelTab(tab, stringResource(Res.string.run_detail_tab_state), testTag = UiTags.runSheetTab(tab.name))
            }
        },
        selected = selected ?: tabs.first(),
        onSelect = onSelect,
        contentInset = InfinitySpacing.ScreenHorizontal,
        pagerState = pagerState,
    )
}

// 两个按钮各占一半宽度、等高；窄的检视器与大字号下文字可换成两行，不截断。
private val RunPlanFooterButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

@Composable
internal fun ColumnScope.RunPlanFooter(
    plan: TaskPanelUiState,
    isGenerating: Boolean,
    onContinue: () -> Unit,
    onComplete: () -> Unit,
    compact: Boolean = false,
) {
    val buttonSize = if (compact) InfinityButtonSize.Compact else InfinityButtonSize.Standard
    val minimum = if (compact) 34.dp else 48.dp
    val padding = if (compact) PaddingValues(horizontal = 10.dp, vertical = 5.dp) else RunPlanFooterButtonPadding
    AnimatedVisibility(
        visible = !plan.isCompleted && !isGenerating,
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (!compact) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(
                    if (compact) PaddingValues(top = 8.dp, bottom = 4.dp)
                    else PaddingValues(start = InfinitySpacing.ScreenHorizontal, end = InfinitySpacing.ScreenHorizontal, top = 12.dp, bottom = 16.dp),
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    onClick = onComplete,
                    variant = InfinityButtonVariant.Outline,
                    size = buttonSize,
                    enabled = !isGenerating,
                    contentPadding = padding,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = minimum).testTag(UiTags.CHAT_TASK_COMPLETE),
                ) { Text(stringResource(Res.string.chat_task_mark_completed), textAlign = TextAlign.Center) }
                InfinityButton(
                    onClick = onContinue,
                    variant = InfinityButtonVariant.Primary,
                    size = buttonSize,
                    enabled = !isGenerating,
                    contentPadding = padding,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = minimum).testTag(UiTags.CHAT_TASK_CONTINUE),
                ) { Text(stringResource(Res.string.chat_task_continue), textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun RunPlanTab(
    plan: TaskPanelUiState,
    isGenerating: Boolean,
    onContinue: () -> Unit,
    onComplete: () -> Unit,
) {
    val groups = remember(plan.steps) { runPlanGroups(plan.steps) }
    // 与状态卡“第 N / M 步”同一来源，避免清单的“当前”与卡片步数各说各话。
    val currentStepId = runPlanCurrentStepId(plan)
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).testTag(UiTags.CHAT_TASK_STEP_LIST),
            contentPadding = PaddingValues(
                start = InfinitySpacing.ScreenHorizontal,
                end = InfinitySpacing.ScreenHorizontal,
                top = 14.dp,
                bottom = 18.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            groups.forEachIndexed { index, group ->
                val prefix = if (group.collapsed) "group-collapsed" else "group-card"
                item(key = "$prefix:$index") {
                    RunPlanGroupContent(group, currentStepId, plan.shouldPulse)
                }
            }
        }
        RunPlanFooter(plan, isGenerating, onContinue, onComplete)
    }
}

/** 计划的行与分组在页签和桌面单页之间共用，容器决定可见范围。 */
@Composable
internal fun RunPlanGroupContent(
    group: RunPlanGroup,
    currentStepId: String?,
    pulsing: Boolean,
    visibleSteps: List<TaskPanelStep> = group.steps,
    compact: Boolean = false,
) {
    if (group.collapsed && group.title != null) {
        RunPlanCollapsedGroupCard(group.title, group)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        group.title?.let { title ->
            RunPlanGroupHeader(title, group)
        }
        if (visibleSteps.isNotEmpty()) {
            Surface(
                shape = InfinityShapeTokens.Field,
                color = chatCardContainerColor(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(0.5.dp, chatCardBorderColor()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    visibleSteps.forEachIndexed { stepIndex, step ->
                        if (stepIndex > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                modifier = Modifier.padding(start = 42.dp, end = 14.dp),
                            )
                        }
                        key(step.id) {
                            RunPlanStepRow(
                                step = step,
                                current = step.id == currentStepId,
                                pulsing = pulsing,
                                compact = compact,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RunPlanCollapsedGroupCard(title: String, group: RunPlanGroup) {
    val domain = MaterialTheme.infinityDomainColors
    Surface(
        shape = InfinityShapeTokens.Field,
        color = chatCardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.5.dp, chatCardBorderColor()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = domain.success, modifier = Modifier.size(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(Res.string.run_detail_group_done, group.doneCount, group.leafCount),
                style = MaterialTheme.typography.labelMedium,
                color = domain.success,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun RunPlanGroupHeader(title: String, group: RunPlanGroup) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (group.leafCount > 0) {
            Text(
                text = "${group.doneCount}/${group.leafCount}",
                style = MaterialTheme.typography.labelMedium,
                color = if (group.doneCount == group.leafCount) MaterialTheme.infinityDomainColors.success else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun RunPlanStepRow(step: TaskPanelStep, current: Boolean, pulsing: Boolean, compact: Boolean) {
    val vertical = if (compact) 7.dp else 11.dp
    val scheme = MaterialTheme.colorScheme
    val statusLabel = stringResource(
        when (step.status) {
            TaskPanelStepStatus.TODO -> Res.string.chat_task_step_todo
            TaskPanelStepStatus.DOING -> Res.string.chat_task_step_doing
            TaskPanelStepStatus.DONE -> Res.string.chat_task_step_done
            TaskPanelStepStatus.DROPPED -> Res.string.chat_task_step_dropped
        },
    )
    val finished = step.status == TaskPanelStepStatus.DONE || step.status == TaskPanelStepStatus.DROPPED
    var expanded by remember(step.id) { mutableStateOf(false) }
    var hasOverflow by remember(step.id, step.title) { mutableStateOf(false) }
    val canToggleExpand = !step.isGroup && (hasOverflow || expanded)
    val indentStart = 14.dp + InfinitySpacing.Medium * (step.depth - 1).coerceAtLeast(0)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .animateContentSize(InfinityMotion.contentSizeSpec())
            .then(
                if (canToggleExpand) Modifier.clickable(role = Role.Button, onClick = { expanded = !expanded })
                else Modifier,
            )
            .semantics(mergeDescendants = true) { if (!step.isGroup) stateDescription = statusLabel },
    ) {
        if (current) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp)
                    .width(3.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(scheme.primary),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = indentStart, end = 14.dp, top = vertical, bottom = vertical),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    step.isGroup -> Unit
                    step.status == TaskPanelStepStatus.DONE -> Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = scheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp),
                    )
                    step.status == TaskPanelStepStatus.DROPPED -> Icon(
                        Icons.Rounded.Block,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    step.status == TaskPanelStepStatus.DOING || current -> TaskStatusDot(
                        pulsing = pulsing,
                        color = scheme.primary,
                    )
                    else -> Icon(
                        Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = scheme.outline,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = step.title,
                    style = if (step.isGroup) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium.forReading(),
                    fontWeight = if (current) FontWeight.Medium else null,
                    color = when {
                        finished -> scheme.onSurfaceVariant.copy(alpha = 0.78f)
                        current -> scheme.onSurface
                        else -> scheme.onSurface.copy(alpha = 0.9f)
                    },
                    textDecoration = if (step.status == TaskPanelStepStatus.DROPPED && !step.isGroup) TextDecoration.LineThrough else null,
                    maxLines = if (expanded || step.isGroup) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { layout ->
                        if (!expanded) hasOverflow = layout.hasVisualOverflow
                    },
                )
                if (current && !compact) {
                    Text(
                        text = stringResource(Res.string.run_detail_status_running),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = scheme.primary,
                    )
                }
                if (canToggleExpand) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(if (expanded) Res.string.run_detail_step_collapse else Res.string.run_detail_step_expand),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            if (current && compact) {
                Text(
                    text = stringResource(Res.string.run_detail_current),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
internal fun runElapsedText(millis: Long): String {
    val seconds = millis / 1_000
    return if (seconds < 60) stringResource(Res.string.run_detail_elapsed_seconds, seconds)
    else stringResource(Res.string.run_detail_elapsed_minutes, seconds / 60, seconds % 60)
}
