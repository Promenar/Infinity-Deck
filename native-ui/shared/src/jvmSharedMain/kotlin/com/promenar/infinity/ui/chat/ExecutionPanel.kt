package com.promenar.infinity.ui.chat

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.chat.components.AgentActivityState
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.util.Locale

private val metrics = listOf(
    ExecutionFilter.RUNNING, ExecutionFilter.DONE, ExecutionFilter.ERRORS, ExecutionFilter.SCHEDULED,
)

/**
 * 按系统 `fontScale` 查表收敛固定字号，替代高成本的 `BasicText(autoSize = TextAutoSize.StepBased)` 多轮二分测量。
 * 在常规字号保持 `baseSp`，大字号/超大字号按档平滑下调至不低于 `minSp`。
 */
internal fun executionFixedFontSizeSp(fontScale: Float, baseSp: Float, minSp: Float): Float {
    val span = (baseSp - minSp).coerceAtLeast(0f)
    val reduction = when {
        fontScale <= 1.0f -> 0f
        fontScale <= 1.15f -> span * 0.25f
        fontScale <= 1.30f -> span * 0.50f
        fontScale <= 1.50f -> span * 0.75f
        else -> span
    }
    return (baseSp - reduction).coerceIn(minSp, baseSp)
}

@Composable
private fun ExecutionFilter.label() = stringResource(
    when (this) {
        ExecutionFilter.ALL -> Res.string.execution_all
        ExecutionFilter.RUNNING -> Res.string.execution_running
        ExecutionFilter.DONE -> Res.string.execution_done
        ExecutionFilter.ERRORS -> Res.string.execution_errors
        ExecutionFilter.SCHEDULED -> Res.string.execution_scheduled
        ExecutionFilter.PENDING -> Res.string.execution_pending
        ExecutionFilter.STOPPED -> Res.string.execution_halt
    },
)

@Composable
internal fun ExecutionSource.label() = stringResource(
    when (this) {
        ExecutionSource.ALL -> Res.string.execution_sources
        ExecutionSource.FOREGROUND -> Res.string.execution_foreground
        ExecutionSource.BACKGROUND -> Res.string.execution_background
        ExecutionSource.AGENT -> Res.string.execution_agent
        ExecutionSource.COMMAND -> Res.string.execution_command
        ExecutionSource.TOOL -> Res.string.execution_tool
        ExecutionSource.TIMED -> Res.string.execution_timed
    },
)

@Composable
internal fun ExecutionMetrics(
    rows: List<ExecutionRecord>,
    onSelect: (ExecutionFilter) -> Unit,
    modifier: Modifier = Modifier,
) = ExecutionStats(rows, null, onSelect, modifier)

@Composable
private fun ExecutionStats(
    rows: List<ExecutionRecord>,
    selectedFilter: ExecutionFilter?,
    onSelect: (ExecutionFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val labelFontSp = executionFixedFontSizeSp(fontScale = fontScale, baseSp = 11f, minSp = 9f)
    val counts = remember(rows) { metrics.associateWith { filter -> rows.count(filter::accepts) } }
    val duration = if (rememberAnimationsEnabled()) 165 else 0
    Row(modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        metrics.forEachIndexed { index, filter ->
            if (index > 0) VerticalDivider(Modifier.height(23.dp), color = colors.outlineVariant.copy(.55f))
            val active = selectedFilter == filter
            val label = filter.label()
            val count = counts.getValue(filter)
            val countBaseSp = when {
                count >= 100_000 -> 14f
                count >= 10_000 -> 16f
                else -> 19f
            }
            val countFontSp = executionFixedFontSizeSp(fontScale = fontScale, baseSp = countBaseSp, minSp = 10f)
            val accent = when {
                filter == ExecutionFilter.ERRORS && count > 0 -> colors.error
                active || filter == ExecutionFilter.RUNNING -> colors.primary
                else -> colors.onSurface
            }
            val fill by animateColorAsState(
                if (active) accent.copy(.10f) else Color.Transparent, tween(duration), label = "执行分类",
            )
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(fill)
                    .semantics { selected = active }.infinityPointerHand()
                    .clickable(role = Role.Button, onClickLabel = label) {
                        onSelect(if (active) ExecutionFilter.ALL else filter)
                    }.padding(vertical = 5.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    remember(count) { String.format(Locale.US, "%,d", count) },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = countFontSp.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                        color = accent, fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    label, style = MaterialTheme.typography.labelSmall.copy(
                        color = if (active) accent else colors.onSurfaceVariant, fontSize = labelFontSp.sp, lineHeight = 16.sp,
                    ), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selectedFilter == null) {
            InfinityIconButton(
                Icons.Rounded.ChevronRight, stringResource(Res.string.execution_show_all),
                { onSelect(ExecutionFilter.ALL) }, size = InfinityIconButtonSize.Compact,
            )
        }
    }
}

@Composable
internal fun ExecutionPanel(
    rows: List<ExecutionRecord>,
    turn: Int?,
    onClearTurn: () -> Unit,
    onLocate: (ExecutionRecord) -> Unit,
    onClear: (List<ExecutionRecord>) -> Unit,
    activity: AgentActivityState?,
    loading: Boolean,
    modifier: Modifier = Modifier,
    initialFilter: ExecutionFilter = ExecutionFilter.ALL,
    sessionId: String? = null,
    resetToken: Int = 0,
    verifySource: (suspend (String, Int) -> Boolean)? = null,
    onOpenSource: ((String, Int) -> Unit)? = null,
) {
    val resetKey = sessionId to resetToken
    // 以 (sessionId, resetToken) 键值记忆重置全部 8 项内部状态（含清空危险弹窗），免去外层 key() 重建与组合期二次赋值。
    var filter by remember(sessionId, resetToken, initialFilter) { mutableStateOf(initialFilter) }
    var source by remember(sessionId, resetToken) { mutableStateOf(ExecutionSource.ALL) }
    var newest by remember(sessionId, resetToken) { mutableStateOf(true) }
    var search by remember(sessionId, resetToken) { mutableStateOf(false) }
    var query by remember(sessionId, resetToken) { mutableStateOf("") }
    var expanded by remember(sessionId, resetToken) { mutableStateOf<String?>(null) }
    var clearing by remember(sessionId, resetToken) { mutableStateOf<List<ExecutionRecord>?>(null) }
    var logId by remember(sessionId, resetToken) { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    LaunchedEffect(sessionId, resetToken) {
        if (list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0) {
            list.scrollToItem(0)
        }
    }
    val scope = rememberCoroutineScope()
    val motion = rememberAnimationsEnabled()
    val statusLabels = ExecutionStatus.entries.map { it.executionLabel() }
    val statuses = remember(statusLabels) {
        ExecutionStatus.entries.indices.associate { ExecutionStatus.entries[it] to statusLabels[it] }
    }
    val mainLabel = stringResource(Res.string.execution_main)
    val bounds = remember(turn, source, query, mainLabel, statuses) {
        ExecutionScope(turn, source, query, mainLabel, statuses)
    }
    val numbered = remember(rows) { indexExecutions(rows) }
    val scoped = remember(numbered, bounds) { numbered.filter { bounds.matches(it.record) } }
    val stats = remember(scoped) { scoped.map { it.record } }
    val visible = remember(scoped, filter, newest) {
        val selected = scoped.filter { filter.accepts(it.record) }
        if (newest) selected.asReversed() else selected
    }
    val finished = remember(rows) { rows.filter(ExecutionRecord::clearable) }
    fun top() {
        list.requestScrollToItem(0)
        expanded = null
    }
    fun resetScope() {
        source = ExecutionSource.ALL
        if (turn != null) onClearTurn()
        top()
    }
    fun reset() {
        filter = ExecutionFilter.ALL
        query = ""
        search = false
        newest = true
        resetScope()
    }
    val detail = logId?.let { id -> rows.firstOrNull { it.id == id && !it.output.isNullOrBlank() } }
    LaunchedEffect(logId, detail?.id) {
        if (detail == null) logId = null
    }
    Crossfade(detail?.id, modifier.fillMaxSize(), tween(if (motion) 160 else 0), label = "执行日志") { id ->
        if (id != null) {
            val current = rows.firstOrNull { it.id == id && !it.output.isNullOrBlank() }
            if (current != null) ExecutionLogDetail(current, { logId = null }, verifySource, onOpenSource)
            return@Crossfade
        }
        Column(Modifier.fillMaxSize()) {
            ExecutionStats(stats, filter, { filter = it; top() })
            ExecutionToolbar(
                resetKey = resetKey,
                stats = stats, filter = filter, count = visible.size, onFilter = { filter = it; top() },
                source = source, onSource = { source = it; top() }, turn = turn, resetScope = ::resetScope,
                search = search, onSearch = { search = it }, query = query, onQuery = { query = it; top() },
                newest = newest, onReverse = { newest = !newest; top() },
                canClear = !loading && finished.isNotEmpty(), onClear = { clearing = finished },
            )
            HorizontalDivider(Modifier.padding(horizontal = 15.dp, vertical = 5.dp), .6.dp, MaterialTheme.colorScheme.outlineVariant.copy(.68f))
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), state = list,
                contentPadding = PaddingValues(start = 11.dp, end = 11.dp, bottom = 16.dp),
            ) {
                if (visible.isEmpty()) item {
                    Column(
                        Modifier.fillParentMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    ) {
                        if (loading) InfinityCircularProgressIndicator(Modifier.size(22.dp))
                        Text(
                            stringResource(when {
                                loading -> Res.string.execution_loading
                                rows.isEmpty() -> Res.string.execution_empty
                                else -> Res.string.execution_no_match
                            }),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                        )
                        if (!loading && (rows.isNotEmpty() || turn != null || source != ExecutionSource.ALL || filter != ExecutionFilter.ALL || search)) {
                            InfinityButton(stringResource(Res.string.execution_reset), ::reset, size = InfinityButtonSize.Compact)
                        }
                    }
                }
                items(visible, key = { it.record.id }) { entry ->
                    val record = entry.record
                    val open = expanded == record.id
                    Column(if (motion) Modifier.animateItem() else Modifier) {
                        ExecutionLine(entry, rows.size, open, activity, onLocate, onOpenLog = { logId = record.id }, toggle = {
                            expanded = if (open) null else record.id
                            val index = visible.indexOfFirst { it.record.id == record.id }
                            if (!open && index >= 0) scope.launch {
                                if (motion) list.animateScrollToItem(index) else list.scrollToItem(index)
                            }
                        })
                        HorizontalDivider(Modifier.padding(start = 28.dp, end = 7.dp), .55.dp, MaterialTheme.colorScheme.outlineVariant.copy(.52f))
                    }
                }
            }
        }
    }
    clearing?.let { confirmed ->
        InfinityConfirmDialog(
            title = stringResource(Res.string.execution_clear_title),
            message = stringResource(Res.string.execution_clear_body, confirmed.size),
            confirmText = stringResource(Res.string.execution_confirm_clear),
            isDestructive = true, confirmEnabled = !loading && confirmed.isNotEmpty(),
            onCancel = { clearing = null },
            onConfirm = { clearing = null; onClear(confirmed) },
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ExecutionToolbar(
    resetKey: Any,
    stats: List<ExecutionRecord>, filter: ExecutionFilter, count: Int, onFilter: (ExecutionFilter) -> Unit,
    source: ExecutionSource, onSource: (ExecutionSource) -> Unit, turn: Int?, resetScope: () -> Unit,
    search: Boolean, onSearch: (Boolean) -> Unit, query: String, onQuery: (String) -> Unit,
    newest: Boolean, onReverse: () -> Unit, canClear: Boolean, onClear: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val duration = if (rememberAnimationsEnabled()) 160 else 0
    val close = { focus.clearFocus(); onQuery(""); onSearch(false) }
    BackHandler(enabled = search, onBack = close)
    Crossfade(
        search, Modifier.fillMaxWidth().padding(horizontal = 13.dp).height(48.dp),
        animationSpec = tween(duration), label = "执行搜索",
    ) { finding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val narrow = maxWidth < 350.dp
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (finding) {
                    val requester = remember { FocusRequester() }
                    LaunchedEffect(Unit) { requester.requestFocus() }
                    InfinitySearchBar(
                        query, onQuery, Modifier.weight(1f), placeholder = stringResource(Res.string.execution_search),
                        onSearch = { focus.clearFocus() }, onEscape = close,
                        fieldModifier = Modifier.focusRequester(requester),
                    )
                    InfinityIconButton(Icons.Rounded.Close, stringResource(Res.string.common_btn_cancel), close)
                    return@Row
                }
                val colors = MaterialTheme.colorScheme
                val active = source != ExecutionSource.ALL
                val range = turn != null || active
                val order = stringResource(if (newest) Res.string.execution_newest else Res.string.execution_oldest)
                var categories by remember(resetKey) { mutableStateOf(false) }
                var sources by remember(resetKey) { mutableStateOf(false) }
                var more by remember(resetKey) { mutableStateOf(false) }
                val action = Modifier.width(48.dp)
                val compact = InfinityIconButtonSize.Compact
                val categoryFontSp = executionFixedFontSizeSp(
                    fontScale = LocalDensity.current.fontScale,
                    baseSp = 13f,
                    minSp = 10f,
                )
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f, false).infinityMenuHost(categories)) {
                        InfinityButton(
                            onClick = { categories = true }, variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                "${filter.label()} $count", Modifier.weight(1f, false),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = categoryFontSp.sp, color = LocalContentColor.current, fontFeatureSettings = "tnum",
                                ),
                                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                            )
                            Icon(Icons.Rounded.ExpandMore, null, Modifier.padding(start = 3.dp).size(16.dp))
                        }
                        InfinityDropdownMenu(categories, { categories = false }) {
                            ExecutionFilter.entries.forEach { category ->
                                InfinityMenuItem(
                                    text = { Text("${category.label()}  ${stats.count(category::accepts)}") },
                                    selected = filter == category, onClick = { categories = false; onFilter(category) },
                                )
                            }
                        }
                    }
                    if (range) {
                        val label = listOfNotNull(
                            turn?.let { stringResource(Res.string.execution_turn, it) },
                            source.label().takeIf { active },
                        )
                        Row(
                            Modifier.padding(start = 5.dp).widthIn(max = if (narrow) 60.dp else 76.dp).clip(RoundedCornerShape(9.dp))
                                .background(colors.primary.copy(.075f)).infinityPointerHand()
                                .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.execution_clear_scope), onClick = resetScope)
                                .padding(horizontal = 4.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfinityScrollingLine(Modifier.weight(1f, false), fadeWidth = 8.dp) {
                                InfinityMetaLine(label, style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, color = colors.primary)
                            }
                            Icon(Icons.Rounded.Close, null, Modifier.size(13.dp), tint = colors.primary)
                        }
                    } else {
                        Text(order, Modifier.padding(start = 7.dp).widthIn(max = 64.dp),
                            color = colors.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                InfinityIconButton(Icons.Rounded.Search, stringResource(Res.string.execution_search), { onSearch(true) }, action, size = compact)
                Box(Modifier.infinityMenuHost(sources)) {
                    InfinityIconButton(
                        Icons.Rounded.Tune, stringResource(Res.string.execution_source), { sources = true }, action,
                        tint = if (active) colors.primary else colors.onSurface, size = compact,
                    )
                    InfinityDropdownMenu(sources, { sources = false }, alignToAnchorEnd = true) {
                        ExecutionSource.entries.forEach { channel ->
                            InfinityMenuItem(
                                text = { Text(channel.label()) }, selected = source == channel,
                                onClick = { sources = false; onSource(channel) },
                            )
                        }
                    }
                }
                if (!narrow) InfinityIconButton(
                    if (newest) Icons.Rounded.South else Icons.Rounded.North,
                    stringResource(if (newest) Res.string.execution_oldest else Res.string.execution_newest),
                    onReverse, action, size = compact,
                )
                Box(Modifier.infinityMenuHost(more)) {
                    InfinityIconButton(Icons.Rounded.MoreHoriz, stringResource(Res.string.execution_more), { more = true }, action, size = compact)
                    InfinityDropdownMenu(more, { more = false }, alignToAnchorEnd = true) {
                        if (narrow) {
                            InfinityMenuItem(
                                text = { Text(stringResource(if (newest) Res.string.execution_oldest else Res.string.execution_newest)) },
                                leadingIcon = { Icon(if (newest) Icons.Rounded.North else Icons.Rounded.South, null) },
                                onClick = { more = false; onReverse() },
                            )
                        }
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.execution_clear)) },
                            destructive = true, enabled = canClear, onClick = { more = false; onClear() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExecutionRecents(rows: List<ExecutionRecord>, onShow: (ExecutionFilter) -> Unit) {
    val recent = remember(rows) { rows.asSequence().filterNot { it.isPlan }.take(4).toList() }
    if (recent.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(inspectorWords("最近执行", "Recent executions"), Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall)
            InfinityButton(
                onClick = { onShow(ExecutionFilter.ALL) }, variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
            ) {
                Text(inspectorWords("全部执行", "All executions"))
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp))
            }
        }
        recent.forEach { row ->
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(row.turn?.toString()?.padStart(2, '0') ?: "—", color = colors.primary,
                    style = MaterialTheme.typography.labelMedium)
                Text(row.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium)
                Text(row.status.executionLabel(), style = MaterialTheme.typography.labelMedium,
                    color = if (ExecutionFilter.ERRORS.accepts(row)) colors.error else colors.onSurfaceVariant)
            }
        }
    }
}
