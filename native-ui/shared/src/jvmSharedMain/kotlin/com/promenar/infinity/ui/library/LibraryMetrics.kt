package com.promenar.infinity.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.library.LibraryOverview
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import org.jetbrains.compose.resources.stringResource

private data class LibraryMetric(
    val destination: String,
    val icon: ImageVector,
    val title: String,
    val description: String,
    val count: Int?,
)

private data class MeasuredCount(val text: AnnotatedString, val width: Int)

private fun TextMeasurer.measureCounts(
    count: Int?,
    chinese: Boolean,
    style: TextStyle,
    muted: Color,
): List<MeasuredCount> {
    val options = count?.let { libraryCountVariants(it, chinese) } ?: listOf(LibraryMetricValue("–"))
    return options.map { option ->
        val label = buildAnnotatedString {
            append(option.digits)
            if (option.unit.isNotEmpty()) {
                withStyle(SpanStyle(color = muted, fontSize = (style.fontSize.value * .72f).sp, fontWeight = FontWeight.Medium)) {
                    append("\u2009")
                    append(option.unit)
                }
            }
        }
        MeasuredCount(label, measure(label, style = style, softWrap = false, maxLines = 1).size.width)
    }
}

/** 先测同一行所有标签和完整读数。缩写仍不足时整组换列，避免某一项单独缩字。 */
@Composable
internal fun LibraryMetrics(overview: LibraryOverview?, onOpen: (String) -> Unit) {
    val metrics = listOf(
        LibraryMetric(
            LibraryPageKeys.FILES, Icons.Rounded.LocalLibrary,
            stringResource(Res.string.library_metric_documents),
            stringResource(Res.string.library_kpi_documents), overview?.indexedDocuments,
        ),
        LibraryMetric(
            LibraryPageKeys.MEMORY, Icons.Rounded.Psychology,
            stringResource(Res.string.library_metric_memory),
            stringResource(Res.string.library_kpi_memories), overview?.longTermMemories,
        ),
        LibraryMetric(
            LibraryPageKeys.GRAPH, Icons.Rounded.Hub,
            stringResource(Res.string.library_metric_graph),
            stringResource(Res.string.library_kpi_graph), overview?.graphEntities,
        ),
        LibraryMetric(
            LibraryPageKeys.FRAGMENTS, Icons.Rounded.Forum,
            stringResource(Res.string.library_metric_fragments),
            stringResource(Res.string.library_kpi_fragments), overview?.fragments,
        ),
    )
    val colors = MaterialTheme.colorScheme
    val chinese = rememberAppDisplayLocale().language == "zh"
    val measurer = rememberTextMeasurer(cacheSize = 24)
    val density = LocalDensity.current
    val enlarged = density.fontScale > 1.12f
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val large = maxWidth >= 465.dp
        val countSize = when {
            large -> 21
            enlarged -> 16
            else -> 18
        }
        val labelSize = when {
            large -> 14
            enlarged -> 11
            else -> 12
        }
        val numberStyle = MaterialTheme.typography.bodyMedium.copy(
            fontSize = countSize.sp, lineHeight = (countSize + 5).sp,
            fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum", color = colors.onSurface,
        )
        val titleStyle = MaterialTheme.typography.bodyMedium.copy(
            fontSize = labelSize.sp, lineHeight = (labelSize + 5).sp,
            fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant,
        )
        val options = remember(metrics, measurer, chinese, numberStyle, colors.onSurfaceVariant) {
            metrics.associateWith { measurer.measureCounts(it.count, chinese, numberStyle, colors.onSurfaceVariant) }
        }
        val labelWidth = remember(metrics, measurer, titleStyle) {
            metrics.maxOf { measurer.measure(it.title, style = titleStyle, softWrap = false).size.width }
        }
        val columnWidth = constraints.maxWidth
        fun available(columns: Int): Int = with(density) {
            (columnWidth - (columns - 1) * 1.dp.roundToPx()) / columns - 12.dp.roundToPx()
        }
        val columns = listOf(4, 2).firstOrNull { n ->
            val width = available(n)
            labelWidth <= width && options.values.all { variants -> variants.any { it.width <= width } }
        } ?: 1
        val width = available(columns)
        val inline = large && width >= labelWidth + with(density) { 23.dp.roundToPx() }
        Column(Modifier.fillMaxWidth()) {
            metrics.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    row.forEachIndexed { index, metric ->
                        val variants = options.getValue(metric)
                        val value = variants.firstOrNull { it.width <= width } ?: variants.last()
                        if (index > 0) {
                            VerticalDivider(
                                Modifier.height(35.dp), thickness = .6.dp, color = colors.onSurfaceVariant.copy(.17f),
                            )
                        }
                        val detail = when (metric.destination) {
                            LibraryPageKeys.MEMORY -> overview?.newLongTermMemories?.takeIf { it > 0 }?.let {
                                stringResource(Res.string.library_kpi_memories_new, it)
                            }
                            LibraryPageKeys.GRAPH -> overview?.graphRelations?.let {
                                stringResource(Res.string.library_kpi_graph_relations, it)
                            }
                            else -> null
                        }
                        val reading = listOfNotNull(metric.description, metric.count?.let(::libraryGrouped), detail)
                            .joinToString(", ")
                        Column(
                            Modifier.weight(1f)
                                .testTag(LibraryTags.navItem(metric.destination))
                                .clickable(role = Role.Button, onClickLabel = metric.title) { onOpen(metric.destination) }
                                .clearAndSetSemantics { contentDescription = reading }
                                .padding(vertical = if (large) 12.dp else 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (!inline) Icon(metric.icon, null, Modifier.size(19.dp), tint = colors.primary)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (inline) Icon(metric.icon, null, Modifier.size(18.dp), tint = colors.primary)
                                Text(metric.title, style = titleStyle, maxLines = 1, softWrap = false)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(value.text, style = numberStyle, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
