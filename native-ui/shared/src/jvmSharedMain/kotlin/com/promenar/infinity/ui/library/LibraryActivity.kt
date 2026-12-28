package com.promenar.infinity.ui.library

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.library.CitedDocument
import com.promenar.infinity.domain.library.LibraryDocumentSummary
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.files.FileTypeBadge
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.jetbrains.compose.resources.stringResource

private val dayLabel = DateTimeFormatter.ofPattern("MM.dd")
private val hourLabel = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun ActivityHeading(title: String, open: (() -> Unit)?, reset: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LibraryLine(title, Modifier.weight(1f), 16, FontWeight.SemiBold)
        if (reset != null) {
            InfinityButton(
                stringResource(Res.string.library_dashboard_all_dates), reset,
                size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.AccentSurface,
            )
        }
        if (open != null) {
            InfinityIconButton(
                Icons.Rounded.ChevronRight, stringResource(Res.string.library_view_all) + " " + title, open,
                variant = InfinityIconButtonVariant.Surface, size = InfinityIconButtonSize.Compact,
            )
        }
    }
}

@Composable
internal fun LibraryTimelineCard(
    timeline: LibraryTimeline?,
    wide: Boolean,
    now: Long,
    open: (String) -> Unit,
    onReset: () -> Unit,
) {
    val ms = if (rememberAnimationsEnabled()) 190 else 0
    AnimatedContent(
        targetState = timeline,
        contentKey = { it?.day },
        transitionSpec = {
            (fadeIn(tween(ms * 2 / 3, ms / 3)) togetherWith fadeOut(tween(ms / 3)))
                .using(SizeTransform { _, _ -> tween(ms) })
        }, label = "library-timeline",
    ) { snapshot ->
        val date = snapshot?.day
        val title = if (date == null) stringResource(Res.string.library_recent_title)
            else stringResource(Res.string.library_metric_added_day, dayLabel.format(date))
        val rows = snapshot?.documents.orEmpty().take(if (wide) 5 else 3)
        Column {
            ActivityHeading(
                title, open = { open(date?.let(LibraryPageKeys::added) ?: LibraryPageKeys.RECENT) },
                reset = if (date == null) null else onReset,
            )
            LibraryPanel {
                if (rows.isEmpty() && snapshot != null) {
                    ActivityEmpty(stringResource(if (date == null) Res.string.library_recent_empty else Res.string.library_dashboard_no_day))
                }
                rows.forEachIndexed { index, doc ->
                    if (index != 0) ActivityDivider(96)
                    TimelineEntry(doc, index, rows.size, date != null, wide, now) {
                        open(LibraryPageKeys.document(doc.documentId))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityDivider(inset: Int) {
    HorizontalDivider(Modifier.padding(start = inset.dp, end = 14.dp), .55.dp, MaterialTheme.colorScheme.outlineVariant.copy(.65f))
}

@Composable
private fun ActivityEmpty(text: String, ask: (() -> Unit)? = null) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 70.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(if (ask != null) Icons.Rounded.FormatQuote else Icons.Rounded.FolderOpen, null, Modifier.size(20.dp), ink)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = ink)
        if (ask != null) InfinityButton(stringResource(Res.string.library_page_ask), ask, size = InfinityButtonSize.Compact)
    }
}

@Composable
private fun TimelineEntry(
    doc: LibraryDocumentSummary,
    index: Int,
    count: Int,
    selected: Boolean,
    wide: Boolean,
    now: Long,
    open: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val large = LocalDensity.current.fontScale > 1.1f
    val timestamp = Instant.ofEpochMilli(doc.addedAt).atZone(ZoneId.systemDefault())
    val relative = formatLibraryRelativeMinuteTime(doc.addedAt, now)
    val age = when {
        selected -> hourLabel.format(timestamp)
        now - doc.addedAt > 7 * 86_400_000L -> dayLabel.format(timestamp)
        rememberAppDisplayLocale().language == "zh" -> relative
        else -> if (timestamp.toLocalDate() == Instant.ofEpochMilli(now).atZone(timestamp.zone).toLocalDate())
            hourLabel.format(timestamp) else dayLabel.format(timestamp)
    }
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open)
            .height(IntrinsicSize.Min).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(if (large) 73.dp else 58.dp).semantics { contentDescription = relative }) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                LibraryLine(age, sp = 12, color = colors.onSurfaceVariant)
            }
        }
        Canvas(Modifier.width(17.dp).fillMaxHeight()) {
            val x = size.width / 2f
            val y = size.height / 2f
            drawLine(colors.primary.copy(.29f), Offset(x, if (index > 0) 0f else y),
                Offset(x, if (index == count - 1) y else size.height), 1.dp.toPx())
            drawCircle(colors.primary.copy(if (index == 0) .19f else .075f), 6.dp.toPx())
            drawCircle(colors.primary, 3.dp.toPx())
            if (index != 0) drawCircle(colors.surfaceContainerLowest, 1.8.dp.toPx())
        }
        val kind = doc.name.substringAfterLast('.', "").takeIf { !large && it.length in 1..8 }?.uppercase()
        val text = listOfNotNull(doc.folderPath, kind, formatLibraryFileSize(doc.sizeBytes)).joinToString("   ·   ")
        DocumentLines(doc.name, text, wide, Modifier.weight(1f).padding(start = 9.dp, top = 10.dp, bottom = 10.dp))
    }
}

@Composable
private fun DocumentLines(title: String, meta: String, wide: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            LibraryLine(title, sp = if (wide) 15 else 14, weight = FontWeight.Medium)
        }
        InfinityScrollingLine(Modifier.fillMaxWidth()) {
            LibraryLine(meta, sp = 12, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun LibraryReferences(cited: List<CitedDocument>, wide: Boolean, now: Long, open: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val entries = cited.take(if (wide) 5 else 3)
    val maxCount = entries.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    Column {
        ActivityHeading(stringResource(Res.string.library_cited_recent_title), { open(LibraryPageKeys.CITED) })
        LibraryPanel {
            if (entries.isEmpty()) {
                ActivityEmpty(stringResource(Res.string.library_cited_empty)) { open(LibraryPageKeys.ASK) }
            }
            entries.forEachIndexed { i, doc ->
                if (i > 0) ActivityDivider(62)
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { open(LibraryPageKeys.document(doc.documentId)) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val item = remember(doc) { FileItem(FileRef(LIBRARY_LOCATION_ID, doc.name), doc.name, false, 0, doc.lastCitedAt) }
                    FileTypeBadge(item, size = 34.dp)
                    val meta = listOfNotNull(doc.lastSessionTitle, doc.lastAgentName, formatLibraryRelativeMinuteTime(doc.lastCitedAt, now))
                    DocumentLines(doc.name, meta.joinToString("   ·   "), wide, Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        LibraryLine(stringResource(Res.string.library_dashboard_cite_count, libraryGrouped(doc.count)),
                            sp = 13, weight = FontWeight.Medium, color = colors.primary)
                        Box(Modifier.width(45.dp).height(3.dp).clip(CircleShape).background(colors.primary.copy(.1f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(doc.count.toFloat() / maxCount).background(colors.primary))
                        }
                    }
                }
            }
        }
    }
}
