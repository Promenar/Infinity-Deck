package com.promenar.infinity.ui.library

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.library.*
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.time.LocalDate
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** 速览始终阅读最近的资料，筛选仅影响时间线。 */
internal data class LibraryTimeline(val day: LocalDate?, val documents: List<LibraryDocumentSummary>)

@Composable
internal fun LibraryDashboard(
    padding: PaddingValues,
    phone: Boolean,
    overview: LibraryOverview?,
    latest: List<LibraryDocumentSummary>?,
    week: List<LibraryDay>,
    timeline: LibraryTimeline?,
    pending: List<PendingDocument>,
    busy: Set<String>,
    cited: List<CitedDocument>,
    preview: @Composable (String) -> String?,
    open: (String) -> Unit,
    selectDay: (LocalDate?) -> Unit,
    resolve: (PendingDocument) -> Unit,
    pins: (@Composable () -> Unit)? = null,
    locations: (@Composable () -> Unit)? = null,
    remote: (@Composable () -> Unit)? = null,
    now: Long,
    desktop: Boolean = false,
    showLocations: Boolean = phone,
) {
    val motion = rememberAnimationsEnabled()
    val duration = if (motion) 220 else 0
    val openDocument: (String) -> Unit = remember(open) { { open(LibraryPageKeys.document(it)) } }
    if (desktop) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // 仅桌面端按 730dp 断点切分双列，将主体抽离为独立组合作用域避免过渡帧全树重组。
            val wide = maxWidth >= 730.dp
            LibraryDashboardBody(
                wide = wide,
                padding = padding,
                phone = phone,
                overview = overview,
                latest = latest,
                week = week,
                timeline = timeline,
                pending = pending,
                busy = busy,
                cited = cited,
                preview = preview,
                open = open,
                openDocument = openDocument,
                selectDay = selectDay,
                resolve = resolve,
                pins = pins,
                locations = locations,
                remote = remote,
                now = now,
                showLocations = showLocations,
                duration = duration,
            )
        }
    } else {
        // 折叠内屏与手机始终保持单列纵向顺序，无需 BoxWithConstraints 子组合。
        LibraryDashboardBody(
            wide = false,
            padding = padding,
            phone = phone,
            overview = overview,
            latest = latest,
            week = week,
            timeline = timeline,
            pending = pending,
            busy = busy,
            cited = cited,
            preview = preview,
            open = open,
            openDocument = openDocument,
            selectDay = selectDay,
            resolve = resolve,
            pins = pins,
            locations = locations,
            remote = remote,
            now = now,
            showLocations = showLocations,
            duration = duration,
        )
    }
}

@Composable
private fun LibraryDashboardBody(
    wide: Boolean,
    padding: PaddingValues,
    phone: Boolean,
    overview: LibraryOverview?,
    latest: List<LibraryDocumentSummary>?,
    week: List<LibraryDay>,
    timeline: LibraryTimeline?,
    pending: List<PendingDocument>,
    busy: Set<String>,
    cited: List<CitedDocument>,
    preview: @Composable (String) -> String?,
    open: (String) -> Unit,
    openDocument: (String) -> Unit,
    selectDay: (LocalDate?) -> Unit,
    resolve: (PendingDocument) -> Unit,
    pins: (@Composable () -> Unit)?,
    locations: (@Composable () -> Unit)?,
    remote: (@Composable () -> Unit)?,
    now: Long,
    showLocations: Boolean,
    duration: Int,
) {
    val paneTransitioning = LocalPaneTransitioning.current
    val inset = if (wide) 30.dp else padding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr)
    val daily = timeline?.day
    val placesExit = if (paneTransitioning) {
        ExitTransition.None
    } else {
        shrinkVertically(tween(duration)) + fadeOut(tween(duration))
    }
    val summary: @Composable () -> Unit = {
        Column {
            if (!latest.isNullOrEmpty()) {
                LibraryDigest(latest, wide, phone, now, preview, openDocument)
                Spacer(Modifier.height(3.dp))
            }
            LibraryMetrics(overview, open)
        }
    }
    val chart: @Composable () -> Unit = { LibraryWeekChart(week, daily, wide, selectDay) }
    val recent: @Composable () -> Unit = {
        LibraryTimelineCard(timeline, wide, now, open, onReset = { selectDay(null) })
    }
    val citations: @Composable () -> Unit = { LibraryReferences(cited, wide, now, open) }
    LazyColumn(
        Modifier.fillMaxSize().testTag("library-dashboard"),
        contentPadding = PaddingValues(start = inset, end = inset, bottom = padding.calculateBottomPadding()),
    ) {
        item("summary") {
            Box(Modifier.fillMaxWidth().padding(top = if (wide) 8.dp else 3.dp, bottom = 6.dp)) {
                if (wide) LibrarySummaryColumns(summary, chart) else summary()
            }
        }
        if (pins != null) item("pins") {
            AnimatedVisibility(
                showLocations,
                enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
                exit = placesExit,
            ) { pins() }
        }
        item("pending") {
            AnimatedVisibility(
                pending.isNotEmpty(),
                enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
                exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration)),
            ) {
                var last by remember { mutableStateOf(pending) }
                if (pending.isNotEmpty()) SideEffect { last = pending }
                val tasks = pending.ifEmpty { last }
                if (tasks.isNotEmpty()) {
                    LibraryPendingSummary(tasks, busy, wide, { open(LibraryPageKeys.PENDING) }, resolve)
                }
            }
        }
        if (wide) {
            item("activity") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    Box(Modifier.weight(1.13f)) { recent() }
                    Box(Modifier.weight(1f)) { citations() }
                }
            }
        } else {
            item("trend") {
                Box(Modifier.padding(top = 5.dp)) {
                    LibraryPanel(radius = 16) {
                        Spacer(Modifier.height(6.dp))
                        chart()
                        Spacer(Modifier.height(9.dp))
                    }
                }
            }
            item("timeline") { recent() }
        }
        if (locations != null) item("locations") {
            AnimatedVisibility(
                showLocations,
                enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
                exit = placesExit,
            ) { Column(Modifier.fillMaxWidth().padding(top = 12.dp)) { locations() } }
        }
        if (!wide) item("cited") { citations() }
        if (remote != null) item("remote") { Box(Modifier.padding(top = 14.dp)) { remote() } }
    }
}

/** 曲线与左侧文档实测高度对齐，无须预测字体缩放后的高度。 */
@Composable
private fun LibrarySummaryColumns(summary: @Composable () -> Unit, chart: @Composable () -> Unit) {
    Layout(
        content = {
            Box { summary() }
            LibraryPanel(Modifier.fillMaxHeight(), radius = 19) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) { chart() }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { children, bounds ->
        val gap = 20.dp.roundToPx()
        val first = ((bounds.maxWidth - gap) * 1.13f / 2.13f).roundToInt()
        val lead = children.first().measure(Constraints.fixedWidth(first))
        val height = lead.height.coerceAtLeast(215.dp.roundToPx())
        val graph = children.last().measure(Constraints.fixed(bounds.maxWidth - gap - first, height))
        layout(bounds.maxWidth, height) {
            lead.placeRelative(0, (height - lead.height) / 2)
            graph.placeRelative(first + gap, 0)
        }
    }
}

@Composable
private fun LibraryPendingSummary(
    tasks: List<PendingDocument>,
    busy: Set<String>,
    wide: Boolean,
    open: () -> Unit,
    resolve: (PendingDocument) -> Unit,
) {
    val first = tasks.first()
    val retry = tasks.size == 1 && first.kind == PendingKind.FAILED
    val colors = MaterialTheme.colorScheme
    val theme = MaterialTheme.infinityDomainColors
    val ongoing = first.kind == PendingKind.QUEUED || first.kind == PendingKind.INDEXING
    val ink = if (ongoing) colors.primary else theme.warning
    val title = stringResource(Res.string.library_dashboard_pending, libraryGrouped(tasks.size))
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(15.dp))
            .background(ink.copy(if (theme.isDark) .105f else .062f))
            .clickable(role = Role.Button, onClick = open)
            .padding(start = 14.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val state = first.indexMotionState()
        if (state != null) IndexingIndicator(state)
        else Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(19.dp), ink)
        val status = pendingStatusText(first)
        if (wide) {
            LibraryLine(title, sp = 14, weight = FontWeight.Medium, color = ink)
            InfinityScrollingLine(Modifier.weight(1f)) {
                LibraryLine(first.name + "  ·  " + status, sp = 13, color = colors.onSurfaceVariant)
            }
        } else {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LibraryLine(if (tasks.size > 1) title else status, sp = 13, weight = FontWeight.Medium, color = ink)
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    LibraryLine(if (tasks.size > 1) status + "  ·  " + first.name else first.name, sp = 12, color = colors.onSurfaceVariant)
                }
            }
        }
        InfinityButton(
            stringResource(if (retry) Res.string.library_action_retry else Res.string.library_dashboard_open),
            onClick = { if (retry) resolve(first) else open() },
            enabled = !retry || first.documentId !in busy, size = InfinityButtonSize.Compact, accentOverride = ink,
        )
    }
}
