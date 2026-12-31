package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** 仅接收当前分支允许显示的提问与回答正文。工具载荷、密文及保密回执不进入目录。 */
internal data class DirectoryTurn(val key: String, val question: String, val answers: List<String>)
internal data class DirectoryPending(val key: String, val label: String, val turnIndex: Int)

/** 命中坐标均基于原文，每轮只占一个结果，不复制正文。 */
internal data class DirectoryHit(
    val index: Int,
    val turnKey: String,
    val questionOffset: Int,
    val answerIndex: Int,
    val answerOffset: Int,
)

internal fun searchDirectoryTurns(
    turns: List<DirectoryTurn>,
    query: String,
    checkActive: () -> Unit = {},
): List<DirectoryHit> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return emptyList()
    return buildList {
        turns.forEachIndexed { index, turn ->
            checkActive()
            val question = turn.question.indexOf(keyword, ignoreCase = true)
            var offset = -1
            val answer = turn.answers.indexOfFirst {
                checkActive()
                offset = it.indexOf(keyword, ignoreCase = true)
                offset >= 0
            }
            if (question >= 0 || answer >= 0) add(DirectoryHit(index, turn.key, question, answer, offset))
        }
    }
}

internal fun List<DirectoryHit>.directoryStep(current: Int, step: Int): Int? {
    if (isEmpty()) return null
    val rank = binarySearchBy(current) { it.index }
    return when {
        rank >= 0 -> this[(rank + size + step) % size]
        step < 0 -> last()
        else -> first()
    }.index
}

internal fun DirectoryPending.matchesDirectoryQuery(keyword: String): Boolean =
    keyword.isEmpty() || label.contains(keyword, ignoreCase = true) ||
        (turnIndex >= 0 && (turnIndex + 1).toString() == keyword)

private val directoryFormatting = Regex("(?m)^#+\\s+|[*`~]+|\\s+")

/** 命中前留出短上下文，截断避开 UTF-16 代理对。无命中时也只整理预览范围。 */
internal fun directoryExcerpt(value: String, offset: Int): String {
    var start = (offset - 11).coerceIn(0, value.length)
    if (start in 1 until value.length && value[start].isLowSurrogate()) start--
    var end = start + min(270, value.length - start)
    if (end in 1 until value.length && value[end - 1].isHighSurrogate()) end--
    val slice = value.substring(start, end)
    val plain = if (offset >= 0) slice.replace('\n', ' ').replace('\r', ' ')
    else directoryFormatting.replace(slice, " ")
    return (if (start > 0) "…" else "") + plain.trim() + (if (end < value.length) "…" else "")
}

internal fun directoryHighlightRanges(text: String, keyword: String): List<IntRange> {
    if (keyword.isBlank()) return emptyList()
    return buildList {
        var pos = text.indexOf(keyword, ignoreCase = true)
        while (pos >= 0) {
            add(pos until pos + keyword.length)
            pos = text.indexOf(keyword, pos + keyword.length, ignoreCase = true)
        }
    }
}

@Composable
private fun directoryMarked(text: String, keyword: String): AnnotatedString {
    val accent = MaterialTheme.colorScheme.primary
    return remember(text, keyword, accent) {
        buildAnnotatedString {
            append(text)
            if (keyword.isNotEmpty()) {
                val mark = SpanStyle(color = accent, background = accent.copy(.13f), fontWeight = FontWeight.Bold)
                for (range in directoryHighlightRanges(text, keyword)) addStyle(mark, range.first, range.last + 1)
            }
        }
    }
}

@Composable
internal fun ChatTurnDirectory(
    turns: List<DirectoryTurn>,
    currentIndex: Int,
    pending: List<DirectoryPending>,
    compact: Boolean,
    canReturn: Boolean,
    onJump: (Int) -> Unit,
    onPending: (DirectoryPending) -> Unit,
    onReturn: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.typography
    val duration = if (rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current && !LocalInspectionMode.current) 210 else 0
    val focusManager = LocalFocusManager.current
    var inbox by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val keyword = query.trim()
    val searching = keyword.isNotEmpty()
    val padding = if (compact) 16.dp else 12.dp
    val grouped = remember(pending) { pending.groupingBy { it.turnIndex }.eachCount() }
    val queue = remember(pending, keyword) {
        if (searching) pending.filter { it.matchesDirectoryQuery(keyword) } else pending
    }
    var result by remember(keyword) { mutableStateOf<List<DirectoryHit>?>(null) }
    LaunchedEffect(turns, keyword) {
        if (searching) result = withContext(Dispatchers.Default) {
            searchDirectoryTurns(turns, keyword) { ensureActive() }
        }
    }
    // 流式更新时沿用已有坐标，切换分支或删除轮次后绝不将旧命中套在新轮次上。
    val hits = remember(result, turns) {
        result.orEmpty().filter { turns.getOrNull(it.index)?.key == it.turnKey }
    }
    val count = if (searching) hits.size else turns.size
    val rank = if (searching) hits.binarySearchBy(currentIndex) { it.index } else currentIndex
    val directory = rememberLazyListState(initialFirstVisibleItemIndex = max(0, rank - 2))
    val requests = rememberLazyListState()
    val expanded = remember { mutableStateSetOf<String>() }
    fun jump(index: Int) {
        focusManager.clearFocus()
        if (index in turns.indices) onJump(index)
    }
    fun openRequest(item: DirectoryPending) {
        focusManager.clearFocus()
        onPending(item)
    }
    // 键盘提交可能早于后台检索返回。切换关键词或分组即取消这次提交。
    var submitted by remember(keyword, inbox) { mutableStateOf(false) }
    LaunchedEffect(submitted, result) {
        if (!submitted || result == null) return@LaunchedEffect
        submitted = false
        hits.firstOrNull()?.let { jump(it.index) }
    }
    LaunchedEffect(keyword, inbox, rank, count, queue.size) {
        if (inbox) {
            if (queue.isNotEmpty()) requests.scrollToItem(0)
        } else if (count > 0) {
            val visible = directory.layoutInfo.visibleItemsInfo
            val first = visible.firstOrNull()?.index ?: -1
            val last = visible.lastOrNull()?.index ?: -1
            if (rank < 0 || rank !in first until last || searching) {
                val goal = max(0, rank - min(2, max(0, visible.size - 2)))
                if (duration > 0 && first >= 0 && abs(first - goal) in 1..5) directory.animateScrollToItem(goal)
                else directory.scrollToItem(goal)
            }
        }
    }
    val label = when {
        inbox -> inspectorWords("${queue.size} 项", "${queue.size}")
        searching && result == null -> "…"
        searching && rank < 0 -> inspectorWords("$count 轮", "$count")
        else -> "${(rank + 1).coerceIn(0, count)}/$count"
    }
    BoxWithConstraints(modifier.fillMaxSize().background(c.surface).imePadding()) {
        val short = maxHeight < 400.dp
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().height(if (short) 48.dp else 58.dp)
                    .padding(start = if (compact) 3.dp else 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (compact) InfinityIconButton(
                    Icons.AutoMirrored.Rounded.ArrowBack, inspectorWords("返回会话", "Back to chat"), onClose,
                )
                Text(
                    inspectorWords("会话刻度", "Conversation timeline"), Modifier.weight(1f),
                    color = c.onSurface, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 19.sp else 17.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                AnimatedVisibility(canReturn, enter = fadeIn(tween(duration)), exit = fadeOut(tween(duration))) {
                    InfinityIconButton(Icons.Rounded.Undo, inspectorWords("回到阅读位置", "Back to reading position"), onReturn)
                }
                if (!compact) {
                    InfinityIconButton(Icons.Rounded.Close, inspectorWords("收起导航", "Close timeline"), onClose)
                } else {
                    InfinityIconButton(
                        Icons.Rounded.VerticalAlignBottom, inspectorWords("定位最新一轮", "Latest turn"),
                        { jump(turns.lastIndex) }, enabled = turns.isNotEmpty(),
                    )
                }
            }
            InfinityTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = padding),
                singleLine = true, compact = true,
                placeholder = {
                    Text(
                        if (inbox) inspectorWords("查找待处理请求", "Search pending requests")
                        else inspectorWords("搜索当前会话", "Search this chat"),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = t.bodyMedium,
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(19.dp)) },
                trailingIcon = {
                    AnimatedVisibility(query.isNotEmpty(), enter = fadeIn(tween(duration)), exit = fadeOut(tween(duration))) {
                        InfinityIconButton(
                            Icons.Rounded.Close, inspectorWords("清空搜索", "Clear search"),
                            { query = "" }, size = InfinityIconButtonSize.Compact,
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    if (inbox) queue.firstOrNull()?.let(::openRequest)
                    else if (searching) submitted = true
                    else jump(0)
                }),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = padding).height(if (short) 44.dp else 58.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(false, inspectorWords("轮次", "Turns")),
                        InfinitySegment(true, inspectorWords("待处理", "Pending"), count = pending.size),
                    ),
                    selected = inbox, onSelect = { inbox = it; focusManager.clearFocus() },
                    modifier = Modifier.weight(1f).widthIn(max = 210.dp), compact = true, fillWidth = true,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    label, color = if (searching) c.primary else c.onSurfaceVariant,
                    style = t.labelMedium.copy(fontFeatureSettings = "tnum"), fontFamily = InfinityMonospace,
                    maxLines = 1, softWrap = false,
                )
            }
            AnimatedVisibility(
                visible = searching && !inbox,
                enter = fadeIn(tween(duration)) + androidx.compose.animation.expandVertically(tween(duration)),
                exit = fadeOut(tween(duration)) + androidx.compose.animation.shrinkVertically(tween(duration)),
            ) {
                Row(
                    Modifier.fillMaxWidth().height(48.dp).padding(start = padding, end = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (result == null) inspectorWords("搜索中", "Searching")
                        else inspectorWords("匹配 $count 轮", "$count matches"),
                        Modifier.weight(1f), style = t.labelLarge, color = c.primary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    InfinityIconButton(
                        Icons.Rounded.KeyboardArrowUp, inspectorWords("上一条结果", "Previous result"),
                        { hits.directoryStep(currentIndex, -1)?.let(::jump) }, enabled = hits.isNotEmpty(),
                    )
                    InfinityIconButton(
                        Icons.Rounded.KeyboardArrowDown, inspectorWords("下一条结果", "Next result"),
                        { hits.directoryStep(currentIndex, 1)?.let(::jump) }, enabled = hits.isNotEmpty(),
                    )
                }
            }
            AnimatedVisibility(
                !short && turns.isNotEmpty(),
                enter = fadeIn(tween(duration)) + androidx.compose.animation.expandVertically(tween(duration)),
                exit = fadeOut(tween(duration)) + androidx.compose.animation.shrinkVertically(tween(duration)),
            ) {
                if (turns.isNotEmpty()) DirectoryScale(turns, currentIndex, grouped.keys, hits, duration, ::jump)
            }
            HorizontalDivider(color = c.outlineVariant.copy(.56f))
            Crossfade(
                targetState = inbox, modifier = Modifier.weight(1f).fillMaxWidth(),
                animationSpec = tween(duration), label = "轮次与待处理",
            ) { showingQueue ->
                when {
                    !showingQueue && searching && result == null -> Unit
                    if (showingQueue) queue.isEmpty() else count == 0 -> DirectoryEmpty(
                        searching, showingQueue, onClear = { query = "" }, onBack = { inbox = false },
                    )
                    showingQueue -> LazyColumn(
                        Modifier.fillMaxSize(), state = requests,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        items(queue, key = { it.key }) { item ->
                            DirectoryPendingRow(item, keyword) { openRequest(item) }
                        }
                    }
                    else -> LazyColumn(
                        Modifier.fillMaxSize(), state = directory,
                        contentPadding = PaddingValues(8.dp, 6.dp, 8.dp, 26.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(count, key = { turns[if (searching) hits[it].index else it].key }) { row ->
                            val hit = hits.getOrNull(row)
                            val index = hit?.index ?: row
                            val turn = turns[index]
                            DirectoryTurnRow(
                                turn, index, turns.size, index == currentIndex, grouped[index] ?: 0, keyword, hit,
                                duration, turn.key in expanded,
                                onToggle = { if (!expanded.remove(turn.key)) expanded.add(turn.key) },
                                onClick = { jump(index) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryEmpty(searching: Boolean, inbox: Boolean, onClear: () -> Unit, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            if (searching) Icons.Rounded.Search else Icons.Rounded.CheckCircleOutline,
            null, Modifier.size(29.dp), tint = c.primary,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            when {
                searching -> inspectorWords("未找到匹配项", "No matches")
                inbox -> inspectorWords("没有待处理请求", "No pending requests")
                else -> inspectorWords("暂无会话轮次", "No turns yet")
            },
            style = MaterialTheme.typography.titleMedium, color = c.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (searching || inbox) {
            Spacer(Modifier.height(12.dp))
            InfinityButton(
                if (searching) inspectorWords("清空搜索", "Clear search") else inspectorWords("返回目录", "Back to turns"),
                if (searching) onClear else onBack, size = InfinityButtonSize.Compact,
            )
        }
    }
}

@Composable
private fun DirectoryPendingRow(item: DirectoryPending, keyword: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val warning = MaterialTheme.infinityDomainColors.warning
    val t = MaterialTheme.typography
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 82.dp).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(32.dp).background(warning.copy(.10f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Pause, null, Modifier.size(17.dp), tint = warning)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    directoryMarked(item.label, keyword), style = t.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                val n = item.turnIndex + 1
                InfinityMetaLine(
                    listOfNotNull(
                        if (n > 0) inspectorWords("第 $n 轮", "Turn $n") else null,
                        inspectorWords("等待处理", "Pending"),
                    ),
                    color = warning, style = t.labelMedium, maxLines = 1,
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = c.onSurfaceVariant)
        }
        HorizontalDivider(color = c.outlineVariant.copy(.43f))
    }
}

@Composable
private fun DirectoryTurnRow(
    turn: DirectoryTurn,
    index: Int,
    count: Int,
    active: Boolean,
    pending: Int,
    keyword: String,
    hit: DirectoryHit?,
    duration: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.typography
    val warning = MaterialTheme.infinityDomainColors.warning
    val focus by animateFloatAsState(if (active) 1f else 0f, tween(duration), label = "当前轮次")
    val number = index + 1
    val name = remember(turn.question, hit) { directoryExcerpt(turn.question, hit?.questionOffset ?: -1) }
    val answer = turn.answers.getOrNull(hit?.answerIndex ?: -1) ?: turn.answers.firstOrNull().orEmpty()
    // 不构造富文本树，摘要和类型提示只读首段，命中则优先呈现原文上下文。
    val prefix = remember(answer) { answer.take(270) }
    val body = remember(answer, hit) {
        val offset = hit?.answerOffset ?: -1
        if (offset >= 0) directoryExcerpt(answer, offset)
        else {
            val lead = prefix.lineSequence().map(String::trim).firstOrNull {
                it.isNotEmpty() && !it.startsWith("#") && !it.startsWith('|') &&
                    !it.startsWith("~~~") && !it.startsWith("```") && !it.startsWith('>')
            }
            if (lead == null || lead.length == prefix.length) directoryExcerpt(answer, -1)
            else directoryExcerpt(lead, -1)
        }
    }
    val kind = when {
        keyword.isNotEmpty() || pending > 0 -> ""
        "~~~" in prefix || "```" in prefix -> inspectorWords("代码", "Code")
        "|---" in prefix -> inspectorWords("表格", "Table")
        "\n> " in prefix || prefix.startsWith("> ") -> inspectorWords("引用", "Quote")
        else -> ""
    }
    val action = inspectorWords("查看第 $number 轮", "Open turn $number")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.primary.copy(.07f * focus))
            .semantics { selected = active }.clickable(onClickLabel = action, onClick = onClick)
            .padding(start = 4.dp, end = 1.dp).animateContentSize(tween(duration)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val node = if (pending > 0) warning else lerp(c.outline, c.primary, focus)
        Canvas(Modifier.width(22.dp).height(76.dp)) {
            val radius = (3.1f + 1.5f * focus).dp.toPx()
            val top = if (index == 0 && keyword.isEmpty()) center.y else 0f
            val bottom = if (number == count && keyword.isEmpty()) center.y else size.height
            drawLine(c.outlineVariant.copy(.76f), Offset(center.x, top), Offset(center.x, bottom), 1.dp.toPx())
            if (focus > 0f) {
                drawCircle(node.copy(.12f * focus), radius + 5.dp.toPx(), center)
                drawLine(
                    node.copy(.66f * focus), Offset(center.x, center.y - 19.dp.toPx()),
                    Offset(center.x, center.y + 19.dp.toPx()), 1.5.dp.toPx(),
                )
            }
            drawCircle(c.surface, radius + 1.dp.toPx(), center)
            drawCircle(node, radius, center)
            drawCircle(c.surface, radius * .5f, center)
        }
        Column(
            Modifier.weight(1f).padding(start = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    number.toString().padStart(2, '0'), style = t.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontFamily = InfinityMonospace, color = lerp(c.onSurfaceVariant, c.primary, focus),
                    fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    directoryMarked(name, keyword), style = t.titleSmall,
                    color = lerp(c.onSurface, c.primary, focus), fontWeight = FontWeight.SemiBold,
                    maxLines = if (expanded) 4 else if (keyword.isNotEmpty()) 2 else 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pending > 0) {
                    Text(
                        inspectorWords("$pending 项待处理", "$pending pending"), color = warning, style = t.labelMedium,
                        fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false,
                    )
                    Spacer(Modifier.width(8.dp))
                } else if (kind.isNotEmpty()) {
                    Text(
                        kind, style = t.labelSmall, color = c.primary,
                        modifier = Modifier.background(c.primary.copy(.08f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        maxLines = 1, softWrap = false,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (body.isNotEmpty()) Text(
                    directoryMarked(body, keyword), Modifier.weight(1f), style = t.bodySmall, color = c.onSurfaceVariant,
                    maxLines = if (expanded) 6 else if (keyword.isNotEmpty()) 2 else 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        InfinityIconButton(
            if (expanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
            if (expanded) inspectorWords("收起第 $number 轮预览", "Collapse turn $number preview")
            else inspectorWords("展开第 $number 轮预览", "Expand turn $number preview"),
            onToggle, size = InfinityIconButtonSize.Compact, tint = if (expanded) c.primary else c.onSurfaceVariant,
        )
    }
}

/** 每格按所覆盖轮次的问答长度聚合。指针及待办仍对准原始轮次，命中点按显示密度合并。 */
@Composable
private fun DirectoryScale(
    turns: List<DirectoryTurn>,
    currentIndex: Int,
    pending: Set<Int>,
    hits: List<DirectoryHit>,
    duration: Int,
    onJump: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.typography
    val warning = MaterialTheme.infinityDomainColors.warning
    val count = turns.size
    val focus = remember(count) { TurnMeterFocus() }
    val index = if (focus.active) focus.index else currentIndex.coerceIn(turns.indices)
    val lengths = remember(turns) { turns.map { turn -> turn.question.length + turn.answers.sumOf { it.length } } }
    val pressure by animateFloatAsState(
        if (focus.pressed) 1f else 0f, tween(if (focus.pressed) duration / 2 else duration), label = "读取刻度",
    )
    val progress = index.toFloat() / max(1, count - 1)
    val cursor by animateFloatAsState(progress, tween(if (focus.active) 0 else duration), label = "目录轮次")
    val jump by rememberUpdatedState(onJump)
    val description = inspectorWords("轮次刻度，拖动定位，长按微调", "Drag to seek, hold for finer control")
    val position = inspectorWords("第 ${index + 1} 轮，共 $count 轮", "Turn ${index + 1} of $count")
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 25.dp)) {
            Text(
                (index + 1).toString().padStart(2, '0'), color = c.primary, fontFamily = InfinityMonospace,
                fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
            )
            Text(
                " / $count", color = c.onSurfaceVariant, style = t.labelMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1, softWrap = false,
            )
            Spacer(Modifier.width(12.dp))
            val question = turns[index].question
            Text(
                remember(question) { directoryExcerpt(question, -1) }, Modifier.weight(1f), style = t.bodySmall,
                color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(54.dp)) {
            val slots = (maxWidth.value / 4.7f).toInt().coerceAtLeast(2)
            val ticks = remember(lengths, slots) { chatTurnBins(lengths, slots) }
            val hitBins = remember(hits, count, slots) {
                hits.map { (it.index.toFloat() / max(1, count - 1) * slots).roundToInt() }.distinct()
            }
            Canvas(
                Modifier.fillMaxSize().semantics {
                    contentDescription = description
                    stateDescription = position
                    if (count > 1) {
                        progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..(count - 1).toFloat(), count - 2)
                        setProgress {
                            if (!it.isFinite()) return@setProgress false
                            jump(it.roundToInt().coerceIn(turns.indices))
                            true
                        }
                    } else {
                        onClick { jump(0); true }
                    }
                }.scrubTurns(focus, count, { jump(it) }),
            ) {
                val pad = 8.dp.toPx()
                val span = max(1f, size.width - 2 * pad)
                val fraction = if (focus.active) progress else cursor
                val pos = pad + span * fraction
                val cy = center.y
                val blue = c.primary
                val lens = 29.dp.toPx()
                val point = Offset(pos, cy)
                drawCircle(Brush.radialGradient(listOf(blue.copy(.16f), Color.Transparent), point, lens), lens, point)
                ticks.forEachIndexed { i, value ->
                    val u = i.toFloat() / max(1, ticks.lastIndex)
                    val axis = pad + span * u
                    val proximity = (1 - abs(axis - pos) / lens).coerceIn(0f, 1f)
                    val major = if (i % 5 == 0) 1f else 0f
                    val half = (3 + value * 7 + major * 3 + proximity * proximity * (4 + pressure * 2)).dp.toPx()
                    val tone = if (u <= fraction) blue.copy(.8f) else c.outline.copy(.32f + .1f * major)
                    drawLine(tone, Offset(axis, cy - half), Offset(axis, cy + half), 1.8.dp.toPx(), StrokeCap.Round)
                }
                drawLine(blue, Offset(pos, cy - 17.dp.toPx()), Offset(pos, cy + 17.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                for (bin in hitBins) {
                    drawCircle(blue, 1.75.dp.toPx(), Offset(pad + span * bin / slots, cy + 19.dp.toPx()))
                }
                for (pendingIndex in pending) {
                    if (pendingIndex !in turns.indices) continue
                    val dot = Offset(pad + span * pendingIndex / max(1, count - 1), cy - 20.dp.toPx())
                    drawCircle(c.surface, 4.6.dp.toPx(), dot)
                    drawCircle(warning, 3.dp.toPx(), dot)
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                focus.precise, Modifier.align(Alignment.Center),
                enter = fadeIn(tween(duration)), exit = fadeOut(tween(duration)),
            ) {
                Box(
                    Modifier.widthIn(max = 190.dp).background(c.surface, CircleShape)
                        .border(1.dp, c.outlineVariant, CircleShape).padding(horizontal = 12.dp, vertical = 3.dp),
                ) {
                    TurnMeterDetail(index, count)
                }
            }
        }
    }
}
