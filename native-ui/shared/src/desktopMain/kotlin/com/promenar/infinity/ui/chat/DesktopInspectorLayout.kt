package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import com.promenar.infinity.ui.canvas.LocalCanvasSession
import com.promenar.infinity.ui.canvas.CanvasSessionAccess
import com.promenar.infinity.ui.canvas.ArtifactKindIcon
import com.promenar.infinity.ui.canvas.artifactMeta
import com.promenar.infinity.ui.chat.components.rememberRunElapsedSeconds
import com.promenar.infinity.ui.chat.components.runDockElapsedText
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityMetaLine
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.semantics.contentDescription
import com.promenar.infinity.ui.common.infinityPointerHand
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.subagent.SubagentLimits
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.ui.chat.components.AgentActivityState
import com.promenar.infinity.ui.chat.components.RunDetailTab
import com.promenar.infinity.ui.chat.manager.ToolFailureSummary
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion

internal enum class DeckBlock { Plan, Agents, Activity, History, Artifacts }

internal fun validDetail(requested: RunDetailTab?, blocks: List<DeckBlock>): RunDetailTab? =
    when (requested) {
        RunDetailTab.PLAN -> requested.takeIf { DeckBlock.Plan in blocks }
        RunDetailTab.BACKGROUND -> requested.takeIf { DeckBlock.Activity in blocks }
        else -> null
    }

internal class DesktopPanelState {
    var pinned by mutableStateOf<DeckBlock?>(null)
        private set
    var folded by mutableStateOf(emptySet<DeckBlock>())
        private set

    fun pin(block: DeckBlock) {
        pinned = if (pinned == block) null else block
        folded = folded - block
    }

    fun fold(block: DeckBlock) {
        folded = if (block in folded) folded - block else folded + block
    }
}

/** 只保存当前窗口的布局偏好。历史会话的消息、任务和回调不进入该缓存。 */
internal class DesktopPanelSessions {
    private val preferences = object : LinkedHashMap<String, DesktopPanelState>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DesktopPanelState>?) = size > 200
    }
    fun forSession(id: String) = preferences.getOrPut(id) { DesktopPanelState() }
}

internal fun desktopInvocations(messages: List<Message>): List<ToolInvocationPresentation> =
    messages.asReversed().asSequence()
        .takeWhile { it.role != MessageRole.USER }
        .filter { it.role == MessageRole.ASSISTANT }
        .flatMap { toolInvocations(it.executionSteps.orEmpty()).asReversed() }
        .filter { it.call != null }
        .take(48).toList().asReversed()

private val zh: Boolean @Composable get() = Locale.current.language == "zh"
@Composable private fun words(cn: String, en: String) = if (zh) cn else en
private val tones @Composable get() = MaterialTheme.colorScheme

/** 通过共享面板条目建导航，终端继续交给原有 PTY 宿主。 */
internal class DesktopInspectorLayout(private val shortcuts: DesktopPanelShortcuts? = null) : InspectorLayout {
    @Composable
    override fun BindPanelShortcuts(sessionId: String, entries: List<PanelHubEntry>, terminal: (() -> Unit)?) {
        shortcuts?.Bind(sessionId, entries, terminal)
    }

    private val sessions = DesktopPanelSessions()

    @Composable
    override fun Header(page: ChatPage?, onCollapse: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(page?.hubIcon ?: InspectorTerminalIcon, null, Modifier.size(18.dp), tint = tones.primary)
            Text(page?.inspectorTabLabel() ?: inspectorTerminalTabLabel(), Modifier.weight(1f),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            HeaderButton(Icons.Rounded.Close, words("收起检视器", "Close inspector"), onCollapse, ChatInspectorTags.COLLAPSE)
        }
        Hairline()
    }

    @Composable
    override fun Navigation(entries: List<PanelHubEntry>, page: ChatPage?, select: (PanelHubEntry) -> Unit, terminal: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().background(tones.onSurface.copy(alpha = .028f)).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // “状态”和“产物”即使还没有内容也保留位置，避免在运行中挤走其他页签。
            entries.sortedBy { it.page.ordinal }.forEach { entry ->
                key(entry.page) {
                    NavItem(entry.page.inspectorTabLabel(), entry.page == page, entry.available,
                        ChatInspectorTags.tab(entry.page), { select(entry) }, entry.description()) { color ->
                        PanelHubIcon(entry, color)
                    }
                }
            }
            NavItem(inspectorTerminalTabLabel(), page == null, true, "chat_inspector_tab_terminal", terminal) { color ->
                Icon(InspectorTerminalIcon, null, Modifier.size(20.dp), tint = color)
            }
        }
    }

    @Composable
    override fun taskSections(
        sessionId: String?,
        messages: List<Message>,
        plan: TaskPanelUiState?,
        activity: AgentActivityState?,
        generating: Boolean,
        startedAt: Long?,
        openOutputs: () -> Unit,
        requestedTab: RunDetailTab?,
        showingTasks: Boolean,
        showDetails: (RunDetailTab?) -> Unit,
    ): InspectorTaskSections {
        val prefs = remember(sessionId) { sessionId?.let(sessions::forSession) ?: DesktopPanelState() }
        val history = remember(sessionId, messages) { desktopInvocations(messages) }
        val agentIds = remember(history) {
            history.filter { it.name == SubagentLimits.TOOL_NAME }.mapNotNull { it.call?.id }.distinct()
        }
        val canvas = LocalCanvasSession.current?.takeIf { it.sessionId == sessionId }
        val blocks = buildList {
            if (plan != null) add(DeckBlock.Plan)
            if (agentIds.isNotEmpty()) add(DeckBlock.Agents)
            if (activity?.isEmpty == false) add(DeckBlock.Activity)
            if (history.isNotEmpty()) add(DeckBlock.History)
            if (!canvas?.artifacts.isNullOrEmpty() || !canvas?.candidates.isNullOrEmpty()) add(DeckBlock.Artifacts)
        }
        val target = validDetail(requestedTab, blocks)
        LaunchedEffect(sessionId, requestedTab, target) {
            if (requestedTab != null && target == null) showDetails(null)
        }
        val animate = rememberAnimationsEnabled()
        val pin = prefs.pinned?.takeIf { it in blocks }
        var output by remember(sessionId) { mutableStateOf<ToolRawText?>(null) }
        key(sessionId) { ToolFullResultSheet(output, words("命令回执", "Command response")) { output = null } }
        val content = TaskSnapshot(plan, activity, history, agentIds, generating, canvas, openOutputs) { output = it }
        val openDetail: (RunDetailTab) -> Unit = { showDetails(it) }
        return InspectorTaskSections(
            hasContent = generating || blocks.isNotEmpty(),
            pinned = {
                AnimatedVisibility(
                    visible = pin != null && (!showingTasks || target == null),
                    enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
                    exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
                ) {
                    val block = com.promenar.infinity.ui.theme.rememberLastNonNull(pin, key = sessionId ?: "idle")
                    if (block != null) {
                        Column(Modifier.fillMaxWidth().background(tones.primary.copy(alpha = .055f))) {
                            Crossfade(block, animationSpec = if (animate) tween(160) else snap(), label = "lab_pin_crossfade") { shown ->
                                key(sessionId, shown) {
                                    Column(Modifier.fillMaxWidth().heightIn(max = 224.dp).verticalScroll(rememberScrollState())
                                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
                                        TaskSection(shown, content, prefs, openDetail, fixed = true)
                                    }
                                }
                            }
                            Hairline()
                        }
                    }
                }
            },
            tasks = { details ->
                Crossfade(targetState = target, animationSpec = if (rememberAnimationsEnabled()) tween(160) else snap(),
                    label = "desktop_task_details") { selectedTab ->
                    if (selectedTab != null) {
                        Column(Modifier.fillMaxSize()) {
                            InfinityButton(
                                text = words("返回任务概览", "Task overview"),
                                onClick = { showDetails(null) },
                                icon = Icons.Rounded.KeyboardArrowLeft,
                                variant = InfinityButtonVariant.Subtle,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                            Box(Modifier.weight(1f)) { details(selectedTab) }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (generating) key(sessionId) { GeneratingStatus(startedAt) }
                            blocks.filterNot { it == pin }.forEach { block ->
                                key(sessionId, block) { TaskSection(block, content, prefs, openDetail) }
                            }
                            if (blocks.size == 1 && pin != null) {
                                Text(words("已固定在上方，可切换其他面板。", "Pinned above. Open another panel below."),
                                    color = tones.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun RowScope.NavItem(
    label: String, active: Boolean, enabled: Boolean, tag: String, select: () -> Unit,
    description: String = label,
    icon: @Composable (Color) -> Unit,
) {
    val tint = if (active) tones.primary else tones.onSurfaceVariant
    val shape = RoundedCornerShape(12.dp)
    val fill by androidx.compose.animation.animateColorAsState(
        if (active) tones.primary.copy(alpha = .14f) else Color.Transparent,
        animationSpec = if (rememberAnimationsEnabled()) tween(165) else snap(), label = "deck_item",
    )
    Column(
        Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).background(fill)
            .alpha(if (enabled) 1f else .42f).infinityPointerHand(enabled)
            .semantics { selected = active; contentDescription = description }
            .clickable(enabled = enabled, role = Role.Tab, onClick = select)
            .testTag(tag).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        icon(tint)
        Text(label, color = tint, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable private fun Hairline() = HorizontalDivider(thickness = .5.dp, color = tones.onSurface.copy(alpha = .1f))

@Composable
private fun HeaderButton(icon: ImageVector, label: String, action: () -> Unit, tag: String, active: Boolean = false) {
    InfinityIconButton(
        onClick = action, variant = InfinityIconButtonVariant.Ghost, size = InfinityIconButtonSize.Compact,
        contentDescription = label, modifier = Modifier.testTag(tag),
    ) { Icon(icon, null, Modifier.size(17.dp), tint = if (active) tones.primary else tones.onSurfaceVariant) }
}

@Composable private fun GeneratingStatus(startedAt: Long?) {
    val elapsed by rememberRunElapsedSeconds(startedAt)
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InfinityCircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp, color = tones.primary)
        Text(words("智能体执行中", "Agent running"), Modifier.weight(1f), fontSize = 13.sp, color = tones.primary)
        elapsed?.let { Text(runDockElapsedText(it), fontSize = 13.sp, color = tones.primary) }
    }
}

private data class TaskSnapshot(
    val plan: TaskPanelUiState?,
    val activity: AgentActivityState?,
    val history: List<ToolInvocationPresentation>,
    val agentIds: List<String>,
    val generating: Boolean,
    val canvas: CanvasSessionAccess?,
    val openOutputs: () -> Unit,
    val showOutput: (ToolRawText) -> Unit,
)


@Composable
private fun TaskSection(
    block: DeckBlock,
    snapshot: TaskSnapshot,
    prefs: DesktopPanelState,
    onDetails: (RunDetailTab) -> Unit,
    fixed: Boolean = false,
) {
    val label = when (block) {
        DeckBlock.Plan -> words("任务计划", "Plan")
        DeckBlock.Agents -> words("子代理", "Subagents")
        DeckBlock.Activity -> words("后台任务", "Background")
        DeckBlock.History -> words("本轮执行", "Activity")
        DeckBlock.Artifacts -> words("最近产物", "Recent outputs")
    }
    val plan = snapshot.plan
    val activity = snapshot.activity
    val count = when (block) {
        DeckBlock.Plan -> plan?.let { "${it.doneCount} / ${it.totalCount}" }.orEmpty()
        DeckBlock.Agents -> snapshot.agentIds.size.toString() + words(" 组", " batches")
        DeckBlock.Activity -> activity?.let { (it.jobs.size + it.schedules.size).toString() }.orEmpty()
        DeckBlock.History -> if (snapshot.history.size == 48) words("最近 48 条", "Latest 48") else snapshot.history.size.toString()
        DeckBlock.Artifacts -> snapshot.canvas?.let { (it.artifacts.size + it.candidates.size).toString() }.orEmpty()
    }
    val folded = block in prefs.folded
    Column(Modifier.fillMaxWidth().testTag("lab_section_$block")) {
        Row(Modifier.fillMaxWidth().heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .infinityPointerHand().clickable(role = Role.Button, onClick = { prefs.fold(block) })
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(if (folded) Icons.Rounded.KeyboardArrowRight else Icons.Rounded.KeyboardArrowDown,
                    null, Modifier.size(16.dp), tint = tones.onSurfaceVariant)
                Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (fixed) tones.primary else tones.onSurface)
                Text(count, color = tones.onSurfaceVariant, fontSize = 12.sp)
            }
            if (block == DeckBlock.Artifacts && snapshot.canvas != null) {
                HeaderButton(Icons.Rounded.FolderOpen, words("打开产物列表", "Open outputs"),
                    snapshot.openOutputs, "lab_open_artifacts")
            }
            if (block == DeckBlock.Plan || block == DeckBlock.Activity) {
                HeaderButton(Icons.Rounded.ListAlt, words("查看完整详情", "Show details"),
                    { onDetails(if (block == DeckBlock.Plan) RunDetailTab.PLAN else RunDetailTab.BACKGROUND) },
                    "lab_details_$block")
            }
            HeaderButton(Icons.Rounded.PushPin, if (fixed) words("取消固定", "Unpin") else words("固定在上方", "Pin above"),
                { prefs.pin(block) }, "lab_pin_$block", fixed)
        }
        val animate = rememberAnimationsEnabled()
        AnimatedVisibility(
            visible = !folded,
            enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                .background(tones.onSurface.copy(alpha = .058f))) {
                when (block) {
                    DeckBlock.Plan -> plan?.let {
                        val progress = it.doneCount.toFloat() / it.totalCount.coerceAtLeast(1)
                        val fill by androidx.compose.animation.core.animateFloatAsState(progress.coerceIn(0f, 1f),
                            animationSpec = if (animate) tween(200) else snap(), label = "lab_plan_progress")
                        Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp)
                            .height(3.dp).clip(RoundedCornerShape(2.dp)).background(tones.primary.copy(alpha = .14f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(tones.primary))
                        }
                        val visible = if (fixed) {
                            val current = it.steps.indexOfFirst { step -> step.id == it.currentStepId }.coerceAtLeast(0)
                            it.steps.drop((current - 1).coerceIn(0, (it.steps.size - 4).coerceAtLeast(0))).take(4)
                        } else it.steps
                        visible.forEach { step ->
                            val active = step.id == it.currentStepId && !it.isCompleted
                            val icon = when (step.status) {
                                TaskPanelStepStatus.DONE -> Icons.Rounded.CheckCircle
                                TaskPanelStepStatus.DROPPED -> Icons.Rounded.RemoveCircleOutline
                                else -> if (active) Icons.Rounded.PlayCircleOutline else Icons.Rounded.RadioButtonUnchecked
                            }
                            CompactLine(icon, step.title, current = active, depth = step.depth,
                                completed = step.status == TaskPanelStepStatus.DONE, onClick = { onDetails(RunDetailTab.PLAN) })
                        }
                    }
                    DeckBlock.Agents -> snapshot.agentIds.forEach { id -> key(id) { SubagentGroupCard(id) } }
                    DeckBlock.Activity -> activity?.let {
                        val jobs = it.jobs.sortedBy { job -> job.state.isTerminal }
                        for (job in jobs.take(if (fixed) 3 else 6)) {
                            val status = when (job.state) {
                                BackgroundJobState.RUNNING -> words("运行中", "Running")
                                BackgroundJobState.EXITED -> words("退出码", "Exit") + " " + (job.exitCode ?: "–")
                                BackgroundJobState.STOPPED -> words("已停止", "Stopped")
                                BackgroundJobState.TIMED_OUT -> words("超时", "Timed out")
                                BackgroundJobState.INTERRUPTED -> words("中断", "Interrupted")
                                BackgroundJobState.FAILED -> words("失败", "Failed")
                            }
                            CompactLine(InspectorTerminalIcon, job.title?.takeIf(String::isNotBlank) ?: job.summary,
                                status, current = !job.state.isTerminal, onClick = { onDetails(RunDetailTab.BACKGROUND) })
                        }
                        it.schedules.take(if (fixed) 1 else 3).forEach { task ->
                            CompactLine(Icons.Rounded.Schedule, task.name, if (task.enabled) words("已启用", "Enabled") else words("已停用", "Off"),
                                onClick = { onDetails(RunDetailTab.BACKGROUND) })
                        }
                    }
                    DeckBlock.History -> ExecutionRows(snapshot, fixed)
                    DeckBlock.Artifacts -> snapshot.canvas?.let { RecentOutputs(it, fixed, snapshot.openOutputs) }
                }
            }
        }
    }
}

@Composable
private fun CompactLine(
    icon: ImageVector,
    title: String,
    status: String? = null,
    current: Boolean = false,
    completed: Boolean = false,
    failed: Boolean = false,
    depth: Int = 0,
    duration: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val tint = if (failed) tones.error else if (current) tones.primary else tones.onSurface
    Row(
        Modifier.fillMaxWidth()
            .background(if (current) tones.primary.copy(alpha = .12f) else Color.Transparent)
            .then(if (onClick == null) Modifier else Modifier.infinityPointerHand().clickable(role = Role.Button, onClick = onClick))
            .heightIn(min = 39.dp)
            .padding(start = (10 + depth.coerceIn(0, 3) * 10).dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = if (failed) tones.error else if (completed || current) tones.primary else tones.onSurfaceVariant)
        Text(title, Modifier.weight(1f), color = tint, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        status?.let {
            InfinityMetaLine(
                segments = listOfNotNull(it, duration),
                modifier = Modifier.widthIn(max = 144.dp),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = if (failed) tones.error else tones.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (onClick != null) Icon(Icons.Rounded.KeyboardArrowRight, null, Modifier.size(14.dp), tint = tones.onSurfaceVariant)
    }
}

/** 只使用已经返回的命令正文。参数与其他种类的工具内容留在原有会话详情。 */
internal fun desktopCommandExit(invocation: ToolInvocationPresentation): Int? =
    if (!invocation.isCommand) null else invocation.results.asReversed().firstNotNullOfOrNull {
        subagentCommandResult(invocation.name, it.content.orEmpty().removePrefix(ToolFailureSummary.PREFIX))?.exitCode
    }

internal fun desktopCommandOutput(invocation: ToolInvocationPresentation): ToolRawText? {
    if (!invocation.isCommand) return null
    val lines = invocation.results.mapNotNull { step ->
        val text = step.content?.removePrefix(ToolFailureSummary.PREFIX)?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        // 后台任务只返回日志尾部，保留截断标志、状态和日志引用。
        if (invocation.name?.startsWith("job_") == true || text.contains("\"log_tail\"")) text
        else subagentCommandResult(invocation.name, text)?.output ?: text
    }
    return toolRawText(null, lines)
}

@Composable
private fun ExecutionRows(snapshot: TaskSnapshot, fixed: Boolean) {
    var all by remember { mutableStateOf(false) }
    val animate = rememberAnimationsEnabled()
    val records = snapshot.history.asReversed()
    Column(if (animate) Modifier.animateContentSize() else Modifier) {
        records.take(if (all && !fixed) records.size else 4).forEach { invocation ->
            val exit = remember(invocation) { desktopCommandExit(invocation) }
            val failed = invocation.failed || (exit != null && exit != 0)
            val duration = invocation.durationMs?.let { millis ->
                val value = toolDurationText(millis)
                stringResource(value.resource, *value.args.toTypedArray())
            }
            val state = when {
                exit != null -> words("退出码", "Exit") + " " + exit
                failed -> words("失败", "Failed")
                invocation.complete -> words("已返回", "Returned")
                snapshot.generating -> words("执行中", "Running")
                else -> words("未收到结果", "No result")
            }
            val readable = invocation.isCommand && invocation.results.any { !it.content.isNullOrBlank() }
            CompactLine(
                icon = if (invocation.name == "artifact_publish") Icons.Rounded.Inventory2 else toolStepIcon(invocation.name),
                title = if (invocation.name == "artifact_publish") words("保存产物", "Save output") else toolFriendlyName(invocation.name),
                status = state,
                duration = duration,
                current = !invocation.complete && snapshot.generating,
                completed = invocation.complete && !failed,
                failed = failed,
                onClick = if (!readable) null else {
                    { desktopCommandOutput(invocation)?.let(snapshot.showOutput) }
                },
            )
        }
        if (!fixed && records.size > 4) {
            InfinityButton(
                text = if (all) words("收起记录", "Show less") else words("展开最近 ${records.size} 条", "Show latest ${records.size}"),
                icon = if (all) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                onClick = { all = !all }, size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.Subtle,
                modifier = Modifier.fillMaxWidth().padding(6.dp),
            )
        }
    }
}

@Composable
private fun RecentOutputs(canvas: CanvasSessionAccess, fixed: Boolean, openOutputs: () -> Unit) {
    // 宿主按更新时间排序，打开文件、原型和历史版本仍由同一会话控制。
    canvas.artifacts.take(if (fixed) 2 else 3).forEach { item ->
        key(item.id) {
            Row(
                Modifier.fillMaxWidth().infinityPointerHand().clickable(role = Role.Button) { canvas.openArtifact(item) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtifactKindIcon(item.kind, 32.dp)
                Column(Modifier.weight(1f)) {
                    Text(item.title, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(artifactMeta(item), color = tones.onSurfaceVariant, fontSize = 12.sp,
                        lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.KeyboardArrowRight, null, Modifier.size(15.dp), tint = tones.onSurfaceVariant)
            }
        }
    }
    if (canvas.candidates.isNotEmpty()) {
        CompactLine(Icons.Rounded.FolderOpen, words("工作区待收录", "Workspace files"),
            status = canvas.candidates.size.toString(), onClick = openOutputs)
    }
}
