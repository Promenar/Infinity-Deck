package com.promenar.infinity.ui.chat

import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.ui.canvas.ArtifactKindIcon
import com.promenar.infinity.ui.canvas.CanvasSessionAccess
import com.promenar.infinity.ui.canvas.LocalCanvasSession
import com.promenar.infinity.ui.canvas.artifactMeta
import com.promenar.infinity.ui.chat.components.AgentActivityState
import com.promenar.infinity.ui.chat.components.BackgroundJobGroups
import com.promenar.infinity.ui.chat.components.ClearFinishedJobsButton
import com.promenar.infinity.ui.chat.components.ClearFinishedJobsDialog
import com.promenar.infinity.ui.chat.components.DeleteScheduleDialog
import com.promenar.infinity.ui.chat.components.FinishedJobGroup
import com.promenar.infinity.ui.chat.components.RunDetailTab
import com.promenar.infinity.ui.chat.components.RunPlanFooter
import com.promenar.infinity.ui.chat.components.RunningJobCard
import com.promenar.infinity.ui.chat.components.ScheduledTaskRow
import com.promenar.infinity.ui.chat.components.backgroundJobGroups
import com.promenar.infinity.ui.chat.components.rememberRunElapsedSeconds
import com.promenar.infinity.ui.chat.components.runDockElapsedText
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion

private val mobileSectionOrder = listOf(
    DeckBlock.Plan, DeckBlock.Agents, DeckBlock.Running, DeckBlock.Artifacts, DeckBlock.Finished, DeckBlock.Schedules,
)

internal class TaskPanelPreferences(touch: Boolean = false) {
    var pinned by mutableStateOf<DeckBlock?>(null)
        private set
    var folded by mutableStateOf(if (touch) setOf(DeckBlock.Finished, DeckBlock.Schedules) else emptySet())
        private set

    private val shownCounts = mutableStateMapOf<DeckBlock, Int>()

    fun shown(block: DeckBlock) = shownCounts[block] ?: 0

    fun show(block: DeckBlock, count: Int) {
        if (count <= 0) shownCounts.remove(block) else shownCounts[block] = count
    }

    fun pin(block: DeckBlock) {
        pinned = if (pinned == block) null else block
        folded = folded - block
    }

    fun fold(block: DeckBlock) {
        folded = if (block in folded) folded - block else folded + block
    }
}

private val touchPreferencesSaver = listSaver<TaskPanelPreferences, String>(
    save = { prefs ->
        listOf(prefs.pinned?.name.orEmpty()) + DeckBlock.entries.map { block ->
            "${block.name}:${block in prefs.folded}:${prefs.shown(block)}"
        }
    },
    restore = { values ->
        TaskPanelPreferences().apply {
            DeckBlock.entries.firstOrNull { it.name == values.first() }?.let(::pin)
            values.drop(1).forEach { entry ->
                val (name, folded, count) = entry.split(':')
                val block = DeckBlock.entries.firstOrNull { it.name == name } ?: return@forEach
                if (folded.toBoolean()) fold(block)
                show(block, count.toIntOrNull() ?: 0)
            }
        }
    },
)

private val planViewSaver = listSaver<PlanViewState, Boolean>(
    save = { listOf(it.folded, it.showAll) },
    restore = { PlanViewState(it[0]).apply { showAll = it[1] } },
)

/** 只保存当前窗口的布局偏好。历史会话的消息、任务和回调不进入该缓存。 */
internal class TaskPanelSessions {
    private val preferences = object : LinkedHashMap<String, TaskPanelPreferences>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TaskPanelPreferences>?) = size > 200
    }
    fun forSession(id: String) = preferences.getOrPut(id) { TaskPanelPreferences() }
}

private val zh: Boolean @Composable get() = Locale.current.language == "zh"
@Composable internal fun inspectorWords(cn: String, en: String) = if (zh) cn else en
private val tones @Composable get() = MaterialTheme.colorScheme

@Composable private fun Hairline() = HorizontalDivider(thickness = .5.dp, color = tones.onSurface.copy(alpha = .1f))

@Composable
internal fun TaskPanelHeader(status: @Composable () -> Unit, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(ChatPage.Run.hubIcon, null, tint = tones.primary, modifier = Modifier.size(20.dp))
        Text(ChatPage.Run.inspectorTabLabel(), style = MaterialTheme.typography.titleMedium)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { status() }
        TaskIconButton(Icons.Rounded.Close, inspectorWords("收起任务", "Close tasks"), onClose, "tasks_close")
    }
    Hairline()
}

@Composable internal fun touchTasks() = LocalInspectorLayout.current == null

internal open class WorkbenchTaskPanels {
    private val sessions = TaskPanelSessions()

    @Composable
    fun taskSections(
        sessionId: String?,
        messages: List<Message>,
        plan: TaskPanelUiState?,
        activity: AgentActivityState?,
        generating: Boolean,
        startedAt: Long?,
        openOutputs: () -> Unit,
        requestedTab: RunDetailTab?,
        consumeRequest: () -> Unit,
        onContinue: () -> Unit,
        onComplete: () -> Unit,
        onHidePlan: () -> Unit,
        onClearPlan: () -> Unit,
        canPin: Boolean = true,
        compactHeight: Boolean = false,
        executions: List<ExecutionRecord> = emptyList(),
        onShowExecutions: (ExecutionFilter) -> Unit = {},
    ): InspectorTaskSections {
        val touch = touchTasks()
        val prefs = if (touch) key(sessionId) {
            rememberSaveable(saver = touchPreferencesSaver) { TaskPanelPreferences(touch = true) }
        } else remember(sessionId) { sessionId?.let(sessions::forSession) ?: TaskPanelPreferences() }
        val agentIds = remember(sessionId, messages) { currentTurnAgentIds(messages) }
        val canvas = LocalCanvasSession.current?.takeIf { it.sessionId == sessionId }
        val active = activity?.takeIf { it.access.sessionId == sessionId &&
            it.jobs.all { job -> job.sessionId == sessionId } && it.schedules.all { task -> task.sessionId == sessionId }
        }
        val jobs = remember(active?.jobs) { backgroundJobGroups(active?.jobs.orEmpty()) }
        val unordered = taskPanelBlocks(
            plan != null, agentIds.isNotEmpty(), jobs, !active?.schedules.isNullOrEmpty(),
            !canvas?.artifacts.isNullOrEmpty() || !canvas?.candidates.isNullOrEmpty(),
        )
        val blocks = if (touch) mobileSectionOrder.filter { it in unordered } else unordered
        val pin = prefs.pinned?.takeIf { canPin && it in blocks }
        val animate = rememberAnimationsEnabled()
        val list = key(sessionId) { androidx.compose.foundation.lazy.rememberLazyListState() }
        val pinnedScroll = remember(sessionId, pin) { ScrollState(0) }
        val expansion = remember(sessionId) { JobExpansion(autoExpand = !touch) }
        // 只在计划换新或真正结束时重置手动展开状态，作业刷新不会反复收起清单。
        val settled = plan?.isCompleted == true && !generating
        val planView = key(sessionId, plan?.planId, settled) {
            rememberSaveable(saver = planViewSaver) { PlanViewState(folded = settled && pin != DeckBlock.Plan) }
        }
        val content = TaskSnapshot(
            plan, planView, active, jobs, agentIds, generating, canvas, openOutputs,
            onContinue, onComplete, onHidePlan, onClearPlan, expansion, canPin, compactHeight,
        )
        val unpinned = blocks.filterNot { it == pin }
        return InspectorTaskSections(
            hasContent = generating || blocks.isNotEmpty() || executions.isNotEmpty(),
            status = {
                AnimatedVisibility(
                    visible = generating,
                    enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
                    exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
                ) { GeneratingStatus(startedAt) }
                AnimatedVisibility(
                    visible = touch && !generating && plan != null,
                    enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
                    exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
                ) {
                    Text(
                        if (plan?.isCompleted == true) inspectorWords("已完成", "Completed") else inspectorWords("已暂停", "Paused"),
                        style = MaterialTheme.typography.bodySmall, color = tones.onSurfaceVariant,
                    )
                }
            },
            pinned = {
                AnimatedVisibility(
                    visible = pin != null,
                    enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
                    exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
                ) {
                    val block = com.promenar.infinity.ui.theme.rememberLastNonNull(pin, key = sessionId ?: "idle")
                    if (block != null) {
                        Column(Modifier.fillMaxWidth().background(tones.primary.copy(alpha = .055f))) {
                            Crossfade(block, animationSpec = if (animate) tween(160) else snap(), label = "lab_pin_crossfade") { shown ->
                                key(sessionId, shown) {
                                    Box(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                                        Column(Modifier.fillMaxWidth().verticalScroll(pinnedScroll)
                                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
                                            TaskSection(shown, content, prefs, fixed = true, alone = false)
                                        }
                                        InfinityVerticalScrollbar(pinnedScroll)
                                    }
                                }
                            }
                            Hairline()
                        }
                    }
                }
            },
            tasks = {
                val target = taskTarget(requestedTab, blocks, active?.schedules?.any { it.enabled } == true)
                LaunchedEffect(sessionId, requestedTab, target, pin) {
                    if (requestedTab == null) return@LaunchedEffect
                    if (target != null) {
                        if (target == DeckBlock.Plan) planView.folded = false
                        else if (target in prefs.folded) prefs.fold(target)
                        if (pin == target) pinnedScroll.scrollTo(0)
                        else list.scrollToItem(unpinned.indexOf(target) + if (executions.isNotEmpty()) 1 else 0)
                    }
                    consumeRequest()
                }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = list, modifier = Modifier.fillMaxSize().testTag("desktop_tasks"),
                        contentPadding = PaddingValues(horizontal = if (touch) 16.dp else 13.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(if (touch) 4.dp else 8.dp),
                    ) {
                        if (executions.isNotEmpty()) item("execution-metrics") {
                            ExecutionMetrics(executions, onShowExecutions)
                        }
                        // 各组会异步到达。首项保留位置，避免计划加载后把首屏锚在旧的作业或产物组。
                        itemsIndexed(unpinned, key = { index, block ->
                            if (index == 0) "top" else block.name
                        }) { _, block ->
                            key(sessionId, block) {
                                Box(if (animate) Modifier.animateItem() else Modifier) {
                                    TaskSection(block, content, prefs, fixed = false, alone = blocks.size == 1)
                                }
                            }
                        }
                        if (executions.isNotEmpty()) item("recent-executions") {
                            ExecutionRecents(executions, onShowExecutions)
                        }
                    }
                    InfinityVerticalScrollbar(list)
                }
            },
        )
    }
}


@Composable
internal fun TaskIconButton(
    icon: ImageVector, label: String, action: () -> Unit, tag: String,
    active: Boolean = false, modifier: Modifier = Modifier,
) {
    val touch = touchTasks()
    InfinityIconButton(
        onClick = action, variant = InfinityIconButtonVariant.Ghost, size = if (touch) InfinityIconButtonSize.Standard else InfinityIconButtonSize.Compact,
        contentDescription = label, modifier = (if (touch) Modifier.size(48.dp) else modifier).testTag(tag),
    ) { Icon(icon, null, Modifier.size(if (touch) 20.dp else 17.dp), tint = if (active) tones.primary else tones.onSurfaceVariant) }
}

@Composable private fun GeneratingStatus(startedAt: Long?) {
    val elapsed by rememberRunElapsedSeconds(startedAt)
    Row(Modifier.testTag("desktop_agent_status"), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (rememberAnimationsEnabled()) {
            InfinityCircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = tones.primary)
        } else {
            Icon(Icons.Rounded.RadioButtonChecked, null, Modifier.size(12.dp), tint = tones.primary)
        }
        Text(if (touchTasks()) inspectorWords("执行中", "Running") else inspectorWords("智能体执行中", "Agent running"), Modifier.weight(1f, fill = false),
            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = tones.primary)
        elapsed?.let { Text(runDockElapsedText(it), fontSize = 12.sp, color = tones.onSurfaceVariant, maxLines = 1, softWrap = false) }
    }
}

/** 当前展开的作业按 ID 跟随状态移动。只有未手动选择时才默认展开首个运行项。 */
internal class JobExpansion(private val autoExpand: Boolean = true) {
    private var selected by mutableStateOf<String?>(null)
    private var manual by mutableStateOf(!autoExpand)
    fun current(groups: BackgroundJobGroups): String? = if (manual) selected else groups.running.firstOrNull()?.id

    fun revealedCount(block: DeckBlock, groups: BackgroundJobGroups): Int {
        val id = selected ?: return 0
        val rows = when (block) {
            DeckBlock.Running -> groups.running
            DeckBlock.Finished -> groups.finished
            else -> return 0
        }
        return rows.indexOfFirst { it.id == id } + 1
    }

    fun collapseOutside(block: DeckBlock, groups: BackgroundJobGroups, limit: Int) {
        if (revealedCount(block, groups) > limit) selected = null
    }

    fun toggle(id: String, groups: BackgroundJobGroups) {
        selected = id.takeUnless { current(groups) == id }
        manual = true
    }
}

private data class TaskSnapshot(
    val plan: TaskPanelUiState?,
    val planView: PlanViewState,
    val activity: AgentActivityState?,
    val jobs: BackgroundJobGroups,
    val agentIds: List<String>,
    val generating: Boolean,
    val canvas: CanvasSessionAccess?,
    val openOutputs: () -> Unit,
    val onContinue: () -> Unit,
    val onComplete: () -> Unit,
    val onHidePlan: () -> Unit,
    val onClearPlan: () -> Unit,
    val expansion: JobExpansion,
    val canPin: Boolean,
    val compactHeight: Boolean,
)

@Composable
private fun TaskSection(
    block: DeckBlock,
    snapshot: TaskSnapshot,
    prefs: TaskPanelPreferences,
    fixed: Boolean,
    alone: Boolean,
) {
    val plan = snapshot.plan.takeIf { block == DeckBlock.Plan }
    val press = remember { MutableInteractionSource() }
    val view = snapshot.planView
    val activity = snapshot.activity
    val jobs = snapshot.jobs
    val label = when (block) {
        DeckBlock.Plan -> remember(plan?.title) { shortPlanTitle(plan?.title.orEmpty()) }.ifBlank { inspectorWords("任务计划", "Plan") }
        DeckBlock.Agents -> inspectorWords("子代理", "Subagents")
        DeckBlock.Running -> inspectorWords("运行中", "Running")
        DeckBlock.Finished -> inspectorWords("后台作业日志", "Finished job logs")
        DeckBlock.Schedules -> inspectorWords("定时任务", "Schedules")
        DeckBlock.Artifacts -> inspectorWords("最近产物", "Recent outputs")
    }
    val size = when (block) {
        DeckBlock.Plan -> plan?.totalCount ?: 0
        DeckBlock.Agents -> snapshot.agentIds.size
        DeckBlock.Running -> jobs.running.size
        DeckBlock.Finished -> jobs.finished.size
        DeckBlock.Schedules -> activity?.schedules?.size ?: 0
        DeckBlock.Artifacts -> snapshot.canvas?.artifacts?.size ?: 0
    }
    val count = when (block) {
        DeckBlock.Plan -> plan?.let { "${it.doneCount} / ${it.totalCount}" }.orEmpty()
        DeckBlock.Agents -> size.toString() + inspectorWords(" 组", " batches")
        DeckBlock.Artifacts -> (size + snapshot.canvas?.candidates.orEmpty().size).toString()
        else -> size.toString()
    }
    val folded = if (plan != null) view.folded else block in prefs.folded
    val animate = rememberAnimationsEnabled()
    var clearing by remember { mutableStateOf(false) }
    val attention = if (block == DeckBlock.Finished) jobs.finished.count { it.requiresAttention() } else 0
    val touch = touchTasks()
    val base = if (touch) block.mobilePreviewCount(snapshot.compactHeight) else block.previewCount(fixed, alone)
    val limit = if (plan != null) {
        if (view.showAll) size else base
    } else maxOf(base, prefs.shown(block), snapshot.expansion.revealedCount(block, jobs))
    Column(Modifier.fillMaxWidth().testTag("lab_section_$block")) {
        Row(Modifier.fillMaxWidth().heightIn(min = if (touch) 52.dp else if (plan != null) 42.dp else 38.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .then(
                        if (plan != null) Modifier.dimOnPress(press).clickable(
                            interactionSource = press, indication = null, role = Role.Button,
                            onClickLabel = if (folded) inspectorWords("展开计划", "Expand plan") else inspectorWords("收起计划", "Collapse plan"),
                        ) { view.folded = !folded }
                        else Modifier.infinityPointerHand().clickable(role = Role.Button) { prefs.fold(block) },
                    )
                    .heightIn(min = if (touch) 48.dp else 0.dp)
                    .testTag("task_fold_$block").padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(if (folded) Icons.Rounded.KeyboardArrowRight else Icons.Rounded.KeyboardArrowDown,
                    null, Modifier.size(16.dp), tint = tones.onSurfaceVariant)
                Text(label, modifier = if (plan != null || touch) Modifier.weight(1f) else Modifier,
                    fontSize = if (touch) 16.sp else 14.sp, fontWeight = FontWeight.SemiBold, color = tones.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (plan != null && plan.doneCount == plan.totalCount) {
                    Icon(Icons.Rounded.Check, inspectorWords("全部完成", "Completed"), Modifier.size(15.dp), tint = tones.primary)
                }
                Text(count, color = tones.onSurfaceVariant, fontSize = if (touch) 13.sp else 12.sp, maxLines = 1, softWrap = false)
                if (attention > 0) {
                    Text(inspectorWords("$attention 项异常", if (attention == 1) "1 issue" else "$attention issues"), fontSize = if (touch) 13.sp else 12.sp, color = tones.error,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            when (block) {
                DeckBlock.Plan -> if (plan != null) {
                    PlanGoalButton(plan, snapshot.generating, onCollapse = {
                        view.folded = true
                        if (!touch) snapshot.onHidePlan()
                    }, onClear = snapshot.onClearPlan)
                }
                DeckBlock.Finished -> if (activity?.access?.jobs != null) {
                    ClearFinishedJobsButton { clearing = true }
                }
                DeckBlock.Artifacts -> TaskIconButton(Icons.Rounded.FolderOpen, inspectorWords("打开产物列表", "Open outputs"),
                    snapshot.openOutputs, "lab_open_artifacts")
                else -> Unit
            }
            if (snapshot.canPin) TaskIconButton(Icons.Rounded.PushPin, if (fixed) inspectorWords("取消固定", "Unpin") else inspectorWords("固定在上方", "Pin above"),
                {
                    if (plan != null) view.folded = false
                    prefs.pin(block)
                }, "lab_pin_$block", fixed, modifier = if (plan != null) Modifier.size(32.dp) else Modifier)
        }
        AnimatedVisibility(
            visible = !folded,
            enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            Column(if (animate) Modifier.animateContentSize(InfinityMotion.contentSizeSpec()) else Modifier) {
                if (activity != null && touch) {
                    com.promenar.infinity.ui.chat.components.TaskCapabilityActions(
                        activity, schedules = block == DeckBlock.Schedules,
                        jobs = block == DeckBlock.Running || block == DeckBlock.Finished && jobs.running.isEmpty(),
                    )
                }
                when (block) {
                    DeckBlock.Plan -> plan?.let { PlanTimeline(it, limit, snapshot.generating) }
                    DeckBlock.Agents -> snapshot.agentIds.takeLast(limit).forEach { id -> key(id) { SubagentGroupCard(id) } }
                    DeckBlock.Running -> activity?.let { RunningSection(it, jobs, snapshot.expansion, limit) }
                    DeckBlock.Finished -> activity?.let {
                        FinishedJobGroup(
                            jobs.finished.take(limit), it.nowMillis, snapshot.expansion.current(jobs),
                            { id -> snapshot.expansion.toggle(id, jobs) }, it.access.onOpenLog, it.access.jobs, it.access.sessionId,
                        )
                    }
                    DeckBlock.Schedules -> activity?.let { ScheduleSection(it, limit) }
                    DeckBlock.Artifacts -> snapshot.canvas?.let {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(tones.onSurface.copy(alpha = .058f))) {
                            RecentOutputs(it, limit, snapshot.openOutputs)
                        }
                    }
                }
                if (size > base) {
                    val more = size > limit
                    val step = if (block == DeckBlock.Plan || size - limit <= 14) size - limit else 12
                    InfinityButton(
                        text = when {
                            !more -> inspectorWords("收起", "Show less")
                            block == DeckBlock.Plan -> inspectorWords("查看全部 ${size} 步", "Show all $size steps")
                            else -> inspectorWords("再显示 $step 项", "Show $step more")
                        },
                        icon = if (more) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                        variant = InfinityButtonVariant.Subtle, size = if (touch) InfinityButtonSize.Standard else InfinityButtonSize.Compact,
                        onClick = {
                            if (plan != null) view.showAll = more
                            else {
                                if (!more) snapshot.expansion.collapseOutside(block, jobs, base)
                                prefs.show(block, if (more) limit + step else 0)
                            }
                        },
                        modifier = (if (touch) Modifier.padding(start = 32.dp, top = 6.dp).heightIn(min = 48.dp)
                            else if (plan != null) Modifier.padding(start = 32.dp).height(32.dp)
                            else Modifier.fillMaxWidth().padding(top = 6.dp)).testTag("task_more_$block"),
                    )
                }
                if (plan != null) {
                    if (touch) {
                        RunPlanFooter(plan, snapshot.generating, snapshot.onContinue, snapshot.onComplete, compact = false)
                    } else CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides 32.dp,
                        LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    ) {
                        RunPlanFooter(plan, snapshot.generating, snapshot.onContinue, snapshot.onComplete, compact = true)
                    }
                }
            }
        }
        if ((plan != null || touch) && !fixed && !alone) {
            Spacer(Modifier.height(8.dp))
            Hairline()
        }
    }
    if (clearing && activity != null && jobs.finished.isNotEmpty()) {
        ClearFinishedJobsDialog(jobs.finished.size, jobs.running.size, activity.onClearFinished) { clearing = false }
    }
}


@Composable
private fun RunningSection(activity: AgentActivityState, jobs: BackgroundJobGroups, expansion: JobExpansion, limit: Int) {
    val running = jobs.running
    val titled = running.any { !it.title.isNullOrBlank() }
    val transfer = running.any { it.transfer != null }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        running.take(limit).forEach { job ->
            key(job.id) {
                RunningJobCard(
                    job, activity.nowMillis, expansion.current(jobs) == job.id,
                    onToggle = { expansion.toggle(job.id, jobs) },
                    onStop = { activity.onStop(job.id) },
                    onOpenLog = job.logWorkspacePath?.let { path -> { activity.access.onOpenLog(path) } },
                    liveOutput = { activity.access.liveOutput(job) },
                    listHasTitle = titled, listHasTransfer = transfer,
                )
            }
        }
    }
}

@Composable
private fun ScheduleSection(activity: AgentActivityState, limit: Int) {
    var deletingId by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(tones.onSurface.copy(alpha = .058f))) {
        activity.schedules.take(limit).forEach { task ->
            key(task.id) {
                ScheduledTaskRow(task, activity.nowMillis, { activity.onToggleSchedule(task.id, it) }, { deletingId = task.id })
            }
        }
    }
    activity.schedules.find { it.id == deletingId }?.let { task ->
        DeleteScheduleDialog(task, activity.onDeleteSchedule) { deletingId = null }
    }
}


@Composable
private fun RecentOutputs(canvas: CanvasSessionAccess, limit: Int, openOutputs: () -> Unit) {
    // 宿主按更新时间排序，打开文件、原型和历史版本仍由同一会话控制。
    canvas.artifacts.take(limit).forEach { item ->
        key(item.id) {
            Row(
                Modifier.fillMaxWidth().infinityPointerHand().clickable(role = Role.Button) { canvas.openArtifact(item) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtifactKindIcon(item.kind, 32.dp)
                Column(Modifier.weight(1f)) {
                    Text(item.title, fontSize = if (touchTasks()) 14.sp else 13.sp, lineHeight = if (touchTasks()) 20.sp else 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(artifactMeta(item), color = tones.onSurfaceVariant, fontSize = if (touchTasks()) 13.sp else 12.sp, lineHeight = if (touchTasks()) 18.sp else 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.KeyboardArrowRight, null, Modifier.size(15.dp), tint = tones.onSurfaceVariant)
            }
        }
    }
    if (canvas.candidates.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().infinityPointerHand().clickable(role = Role.Button, onClick = openOutputs)
                .heightIn(min = if (touchTasks()) 48.dp else 39.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(16.dp), tint = tones.onSurfaceVariant)
            Text(inspectorWords("工作区待收录", "Workspace files"), Modifier.weight(1f), color = tones.onSurface,
                fontSize = if (touchTasks()) 14.sp else 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(canvas.candidates.size.toString(), color = tones.onSurfaceVariant, fontSize = if (touchTasks()) 13.sp else 12.sp)
            Icon(Icons.Rounded.KeyboardArrowRight, null, Modifier.size(14.dp), tint = tones.onSurfaceVariant)
        }
    }
}
