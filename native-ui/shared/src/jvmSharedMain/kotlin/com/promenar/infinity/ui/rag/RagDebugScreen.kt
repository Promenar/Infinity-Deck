package com.promenar.infinity.ui.rag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.rag_debug_doc_vectors
import com.promenar.infinity.resources.rag_debug_empty
import com.promenar.infinity.resources.rag_debug_memory_vectors
import com.promenar.infinity.resources.rag_debug_redundancy
import com.promenar.infinity.resources.rag_debug_section_health
import com.promenar.infinity.resources.rag_debug_section_sessions
import com.promenar.infinity.resources.rag_debug_section_types
import com.promenar.infinity.resources.rag_debug_summary_vectors
import com.promenar.infinity.resources.rag_debug_title
import com.promenar.infinity.resources.rag_debug_total_vectors
import com.promenar.infinity.resources.rag_debug_vectors_count
import com.promenar.infinity.resources.workbench_refresh
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.bettboxListGroup
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RagDebugScreen(
    viewModel: RagViewModel,
    onNavigateBack: () -> Unit,
) {
    val locale = rememberAppDisplayLocale()
    val vectorStats by viewModel.vectorStats.collectAsState()
    val sessionTitles by produceState<Map<String, String>>(emptyMap(), vectorStats?.bySession, viewModel) {
        val sessions = vectorStats?.bySession?.take(5).orEmpty()
        value = if (sessions.isEmpty()) {
            emptyMap()
        } else {
            viewModel.lookupSessionTitles(sessions.map { it.sessionId })
        }
    }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.rag_debug_title),
        onBack = onNavigateBack,
        actions = {
            InfinityIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(Res.string.workbench_refresh),
                onClick = { viewModel.loadCollections() },
                tint = MaterialTheme.colorScheme.primary,
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bettboxListGroup()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val stats = vectorStats
                if (stats != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            String.format(locale, "%,d", stats.total),
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            stringResource(Res.string.rag_debug_total_vectors, stats.storageSizeMb),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSectionHeader(stringResource(Res.string.rag_debug_section_types))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DistributionRow(
                            label = stringResource(Res.string.rag_debug_doc_vectors),
                            count = stats.byType.doc,
                            total = stats.total,
                            color = MaterialTheme.colorScheme.primary,
                            locale = locale,
                        )
                        DistributionRow(
                            label = stringResource(Res.string.rag_debug_memory_vectors),
                            count = stats.byType.memory,
                            total = stats.total,
                            color = MaterialTheme.colorScheme.secondary,
                            locale = locale,
                        )
                        DistributionRow(
                            label = stringResource(Res.string.rag_debug_summary_vectors),
                            count = stats.byType.summary,
                            total = stats.total,
                            color = MaterialTheme.colorScheme.tertiary,
                            locale = locale,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSectionHeader(stringResource(Res.string.rag_debug_section_health))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(Res.string.rag_debug_redundancy),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "${String.format(locale, "%.1f", stats.redundancyRate * 100)}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (stats.redundancyRate > 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                        InfinityLinearProgressIndicator(
                            progress = { stats.redundancyRate.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (stats.redundancyRate > 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSectionHeader(stringResource(Res.string.rag_debug_section_sessions))
                    val topSessions = stats.bySession.take(5)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        topSessions.forEachIndexed { index, session ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "${index + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        sessionTitles[session.sessionId] ?: session.sessionId.take(12),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    stringResource(Res.string.rag_debug_vectors_count, String.format(locale, "%,d", session.count)),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            stringResource(Res.string.rag_debug_empty),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
private fun DistributionRow(
    label: String,
    count: Int,
    total: Int,
    color: Color,
    locale: java.util.Locale,
) {
    val fraction = if (total > 0) count.toFloat() / total else 0f
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(String.format(locale, "%,d", count), style = MaterialTheme.typography.bodySmall, color = color)
        }
        InfinityLinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}
