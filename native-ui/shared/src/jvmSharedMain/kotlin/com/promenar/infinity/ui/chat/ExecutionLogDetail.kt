package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
private fun logMono(size: Int = 11) = MaterialTheme.typography.labelSmall.copy(
    fontFamily = InfinityMonospace, fontSize = size.sp, lineHeight = (size + 6).sp,
    fontFeatureSettings = "tnum", fontWeight = FontWeight.Normal, letterSpacing = 0.sp,
)

@Composable
internal fun ExecutionLogDetail(
    row: ExecutionRecord,
    back: () -> Unit,
    verifySource: (suspend (String, Int) -> Boolean)?,
    onOpenSource: ((String, Int) -> Unit)?,
) {
    key(row.id, row.output, row.logInfo, row.status) {
        val log by produceState<ExecutionLog?>(null) {
            value = withContext(Dispatchers.Default) { ExecutionLog(row) }
        }
        val loaded = log
        if (loaded == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                InfinityCircularProgressIndicator(Modifier.size(22.dp))
            }
        } else {
            ExecutionLogContent(row, loaded, back, verifySource, onOpenSource)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ExecutionLogContent(
    row: ExecutionRecord,
    log: ExecutionLog,
    back: () -> Unit,
    verifySource: (suspend (String, Int) -> Boolean)?,
    onOpenSource: ((String, Int) -> Unit)?,
) {
    val c = MaterialTheme.colorScheme
    val accent = if (ExecutionFilter.ERRORS.accepts(row)) c.error else c.primary
    val clipboard = LocalPlatformUiActions.current
    val focus = LocalFocusManager.current
    val duration = if (rememberAnimationsEnabled()) 160 else 0
    var stream by remember { mutableStateOf(LogStream.ALL) }
    val range = log.range(stream)
    val count = range.last - range.first + 1
    var search by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val term = query.trim()
    var results by remember(term, stream) { mutableStateOf<IntArray?>(null) }
    var cursor by remember(term, stream) { mutableIntStateOf(0) }
    val hits = results?.size ?: 0
    val error = log.error
    val first = error ?: log.lines.lastIndex
    var selected by remember { mutableIntStateOf(first) }
    val state = rememberLazyListState((first - if (error != null) 3 else 12).coerceAtLeast(0))
    var copied by remember { mutableIntStateOf(0) }
    fun copy(text: String, target: Int) {
        clipboard.copyToClipboard(text)
        copied = target
    }
    LaunchedEffect(copied) {
        if (copied != 0) {
            delay(1400)
            copied = 0
        }
    }
    fun locate(line: Int, targetStream: LogStream = stream, context: Int = 2) {
        stream = targetStream
        copied = 0
        val targetRange = log.range(targetStream)
        if (line !in targetRange) return
        selected = line
        state.requestScrollToItem((line - targetRange.first - context).coerceAtLeast(0))
    }
    fun cycle(delta: Int) {
        val matches = results ?: return
        if (matches.isEmpty()) return
        cursor = (cursor + delta + matches.size) % matches.size
        locate(matches[cursor])
    }
    fun clear() {
        focus.clearFocus()
        query = ""
        search = false
    }
    BackHandler { if (search) clear() else back() }
    LaunchedEffect(term, stream) {
        if (term.isNotEmpty()) {
            delay(125)
            val matches = log.find(stream, term)
            results = matches
            matches.firstOrNull()?.let { locate(it) }
        }
    }
    val candidate = remember(selected, stream) { if (selected in range) log.source(selected) else null }
    val location = key(candidate, verifySource, onOpenSource != null) {
        val verified by produceState<ExecutionSourceLocation?>(null) {
            if (candidate != null && verifySource != null && onOpenSource != null) {
                try {
                    if (verifySource(candidate.path, candidate.line)) value = candidate
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    // 工作区暂不可读时保留原始日志行，不提供未经验证的跳转。
                }
            }
        }
        verified
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            InfinityIconButton(Icons.AutoMirrored.Rounded.ArrowBack, inspectorWords("返回执行列表", "Back to executions"), back)
            Column(Modifier.weight(1f)) {
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(row.command.lineSequence().first(), style = logMono(13).copy(fontWeight = FontWeight.SemiBold), color = c.onSurface)
                }
                val stamp = remember(row.start) {
                    row.start.takeIf { it > 0 }?.let { executionClockFormat.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) }
                }
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        listOfNotNull(row.status.executionLabel(), stamp, row.duration?.let(::executionDuration),
                            if (log.truncated) inspectorWords("已截断", "Truncated") else null),
                        style = logMono(), maxLines = 1, color = accent,
                    )
                }
            }
            InfinityIconButton(
                if (copied == 1) Icons.Rounded.Done else Icons.Rounded.ContentCopy,
                stringResource(if (copied == 1) Res.string.execution_copied else Res.string.execution_copy),
                { copy(row.command, 1) }, tint = if (copied == 1) c.primary else c.onSurfaceVariant,
            )
        }
        Crossfade(search, Modifier.fillMaxWidth().height(48.dp), tween(duration), label = "在输出中搜索") { searching ->
            Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                if (searching) {
                    val requester = remember { FocusRequester() }
                    LaunchedEffect(Unit) { requester.requestFocus() }
                    InfinitySearchBar(
                        query, { query = it }, Modifier.weight(1f), inspectorWords("查找日志", "Find in log"),
                        onSearch = { cycle(1) }, onEscape = ::clear,
                        fieldModifier = Modifier.focusRequester(requester), borderless = true,
                    )
                    InfinityIconButton(Icons.Rounded.Close, stringResource(Res.string.common_btn_cancel), ::clear)
                    InfinityIconButton(Icons.Rounded.KeyboardArrowUp, inspectorWords("上一处匹配", "Previous match"), { cycle(-1) }, enabled = hits > 0)
                    InfinityIconButton(Icons.Rounded.KeyboardArrowDown, inspectorWords("下一处匹配", "Next match"), { cycle(1) }, enabled = hits > 0)
                } else {
                    if (log.split) InfinitySegmentedControl(
                        listOf(
                            InfinitySegment(LogStream.ALL, inspectorWords("合并", "Both")),
                            InfinitySegment(LogStream.OUT, "stdout"),
                            InfinitySegment(LogStream.ERR, "stderr"),
                        ),
                        stream,
                        { next ->
                            if (next != stream) {
                                val nextRange = log.range(next)
                                val target = when {
                                    selected in nextRange -> selected
                                    error != null && error in nextRange -> error
                                    else -> nextRange.last
                                }
                                locate(target, next, if (target == nextRange.last) 12 else 3)
                            }
                        },
                        Modifier.weight(1f).widthIn(max = 450.dp), fillWidth = true, compact = true,
                    ) else Text(stringResource(Res.string.execution_output), Modifier.weight(1f))
                    InfinityIconButton(Icons.Rounded.Search, inspectorWords("搜索日志", "Search log"), { search = true }, enabled = count > 0)
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).background(c.onSurface.copy(.027f))) {
            if (range.isEmpty()) {
                Text(inspectorWords("暂无输出", "No output"), Modifier.align(Alignment.Center), fontSize = 13.sp, color = c.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(count, key = { range.first + it }) { i ->
                        val line = range.first + i
                        ExecutionLogLine(log.lines[line], line, log, line == selected, term) {
                            selected = line
                            copied = 0
                            results?.binarySearch(line)?.takeIf { it >= 0 }?.let { cursor = it }
                        }
                    }
                }
                if (count > 200) ExecutionLogRuler(
                    state, count, (error ?: -1) - range.first, accent,
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(7.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            InfinityScrollingLine(Modifier.weight(1f)) {
                val status = when {
                    term.isNotEmpty() && results == null -> inspectorWords("查找中", "Searching")
                    term.isNotEmpty() && hits == 0 -> inspectorWords("未找到匹配行", "No matches")
                    term.isNotEmpty() -> inspectorWords("${cursor + 1} / $hits 行匹配", "${cursor + 1} / $hits matches")
                    copied == 2 -> inspectorWords("已复制第 ${selected + 1} 行", "Copied L${selected + 1}")
                    range.isEmpty() -> inspectorWords("0 行", "0 lines")
                    else -> inspectorWords("L${selected + 1}  ·  $count 行", "L${selected + 1}  ·  $count lines")
                }
                Text(status, style = logMono(), color = if (term.isNotEmpty()) c.primary else c.onSurfaceVariant)
            }
            InfinityIconButton(Icons.Rounded.VerticalAlignTop, inspectorWords("首行", "First line"), { locate(range.first) }, enabled = count > 0)
            InfinityIconButton(Icons.Rounded.VerticalAlignBottom, inspectorWords("末行", "Last line"), { locate(range.last, context = 0) }, enabled = count > 0)
            InfinityIconButton(
                if (copied == 2) Icons.Rounded.Done else Icons.Rounded.ContentCopy,
                inspectorWords("复制选中行", "Copy selected line"), { copy(log.lines[selected], 2) }, enabled = selected in range,
            )
        }
        AnimatedVisibility(
            visible = error != null || location != null,
            enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
            exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration)),
        ) {
            InfinityOpticalVeilContainer(
                accent = accent, modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (error != null) InfinityStripActionButton(
                        inspectorWords("跳到错误 · L${error + 1}", "Go to error · L${error + 1}"),
                        { clear(); locate(error, LogStream.ALL) }, emphasized = true,
                    )
                    Crossfade(location, animationSpec = tween(duration), label = "行内源码") { target ->
                        if (target != null) InfinityStripActionButton(
                            "${target.path.substringAfterLast('/')}:${target.line}",
                            { onOpenSource?.invoke(target.path, target.line) }, enabled = target == location,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutionLogLine(
    text: String,
    line: Int,
    log: ExecutionLog,
    selected: Boolean,
    query: String,
    choose: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val failed = line == log.error
    val accent = if (failed) c.error else c.primary
    val matched =
        remember(query, text) {
            if (query.isBlank()) -1 else text.indexOf(query, ignoreCase = true)
        }
    val styled =
        remember(text, query, c, matched) {
            buildAnnotatedString {
                append(text)
                var start = matched
                while (start >= 0 && query.isNotEmpty()) {
                    val end = start + query.length
                    addStyle(SpanStyle(color = c.onPrimary, background = c.primary), start, end)
                    start = text.indexOf(query, startIndex = end, ignoreCase = true)
                }
            }
        }
    val scroll = rememberScrollState()
    val textSize = 12
    val cellSize = with(LocalDensity.current) { (textSize.sp.toPx() * .6f) }
    LaunchedEffect(selected, matched, query, cellSize) {
        if (selected && matched >= 0)
            scroll.scrollTo(((matched - 6).coerceAtLeast(0) * cellSize).roundToInt())
        else if (query.isEmpty() && scroll.value > 0) scroll.scrollTo(0)
    }
    val ink =
        when {
            failed -> accent
            selected -> c.onSurface
            line in log.range(LogStream.ERR) -> c.onSurfaceVariant
            else -> c.onSurface.copy(.92f)
        }
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) accent.copy(.095f) else Color.Transparent)
            .infinityPointerHand()
            .clickable(role = Role.Button, onClickLabel = inspectorWords("选择第 ${line + 1} 行", "Select line ${line + 1}"), onClick = choose)
            .padding(
                start = 6.dp,
                end = 10.dp,
                top = 2.dp,
                bottom = 2.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val digits = maxOf(2, log.lines.size.toString().length)
        Text(
            (line + 1).toString(),
            style = logMono(),
            modifier = Modifier.width((digits * 7 * LocalDensity.current.fontScale + 5).dp),
            color = if (selected) accent else c.onSurfaceVariant.copy(.70f),
            textAlign = TextAlign.End,
            maxLines = 1, softWrap = false,
        )
        Canvas(Modifier.width(14.dp).height(18.dp)) {
            drawLine(
                if (selected) accent
                else if (failed) accent.copy(.48f) else c.outlineVariant.copy(.45f),
                Offset(center.x, 0f),
                Offset(center.x, size.height),
                if (selected) 2.dp.toPx() else .7.dp.toPx(),
            )
        }
        Box(Modifier.weight(1f).horizontalFadingEdges(scroll).horizontalScroll(scroll)) {
            Text(styled, style = logMono(textSize), color = ink, softWrap = false, maxLines = 1)
        }
    }
}

@Composable
private fun ExecutionLogRuler(
    state: LazyListState,
    count: Int,
    error: Int,
    accent: Color,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    Canvas(modifier) {
        val visible = state.layoutInfo.visibleItemsInfo.size
        if (visible == 0 || visible >= count) return@Canvas
        val h = size.height
        val thumb = (h * visible / count).coerceAtLeast(10.dp.toPx()).coerceAtMost(h)
        val y =
            (h - thumb) *
                (state.firstVisibleItemIndex.toFloat() / (count - visible)).coerceIn(0f, 1f)
        drawLine(
            c.outlineVariant.copy(.32f),
            Offset(center.x, 0f),
            Offset(center.x, h),
            .7.dp.toPx(),
        )
        drawLine(
            c.primary.copy(.62f),
            Offset(center.x, y),
            Offset(center.x, y + thumb),
            2.dp.toPx(),
        )
        if (error in 0 until count) {
            val mark = h * error / count
            drawLine(accent, Offset(0f, mark), Offset(size.width, mark), 2.dp.toPx())
        }
    }
}
