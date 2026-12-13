package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState
import com.promenar.infinity.data.story.orchestration.StoryExternalStatus
import com.promenar.infinity.data.story.orchestration.StoryRetrievalStatus
import com.promenar.infinity.data.story.orchestration.StoryRetrievalTrace
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.text.NumberFormat
import java.util.Locale
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_action_cancel
import com.promenar.infinity.resources.theater_action_retry
import com.promenar.infinity.resources.theater_header_bg_failed
import com.promenar.infinity.resources.theater_header_bg_running
import com.promenar.infinity.resources.theater_scenario_act_hint
import com.promenar.infinity.resources.theater_scenario_act_label
import com.promenar.infinity.resources.theater_scenario_dialog_subtitle
import com.promenar.infinity.resources.theater_scenario_dialog_title
import com.promenar.infinity.resources.theater_scenario_gm_section
import com.promenar.infinity.resources.theater_scenario_premise_label
import com.promenar.infinity.resources.theater_scenario_private_goal_label
import com.promenar.infinity.resources.theater_scenario_public_goal_label
import com.promenar.infinity.resources.theater_scenario_public_section
import com.promenar.infinity.resources.theater_scenario_save_btn
import com.promenar.infinity.resources.theater_scenario_timeline_hint
import com.promenar.infinity.resources.theater_scenario_timeline_label
import com.promenar.infinity.resources.theater_scenario_truth_label
import com.promenar.infinity.resources.theater_trace_backstage_detail
import com.promenar.infinity.resources.theater_trace_degraded_fallback
import com.promenar.infinity.resources.theater_trace_expand_cd
import com.promenar.infinity.resources.theater_trace_external_cutoff_invalid
import com.promenar.infinity.resources.theater_trace_external_detail_both
import com.promenar.infinity.resources.theater_trace_external_detail_docs
import com.promenar.infinity.resources.theater_trace_external_detail_graph
import com.promenar.infinity.resources.theater_trace_external_detail_lexical_both
import com.promenar.infinity.resources.theater_trace_external_detail_lexical_docs
import com.promenar.infinity.resources.theater_trace_external_short
import com.promenar.infinity.resources.theater_trace_external_stale
import com.promenar.infinity.resources.theater_trace_external_unavailable
import com.promenar.infinity.resources.theater_trace_failed_fallback
import com.promenar.infinity.resources.theater_trace_graph_detail
import com.promenar.infinity.resources.theater_trace_graph_short
import com.promenar.infinity.resources.theater_trace_memory_detail_lexical
import com.promenar.infinity.resources.theater_trace_memory_detail_semantic
import com.promenar.infinity.resources.theater_trace_memory_short
import com.promenar.infinity.resources.theater_trace_row_backstage
import com.promenar.infinity.resources.theater_trace_row_external
import com.promenar.infinity.resources.theater_trace_row_graph
import com.promenar.infinity.resources.theater_trace_row_memory
import com.promenar.infinity.resources.theater_trace_row_worldbook
import com.promenar.infinity.resources.theater_trace_worldbook_detail
import com.promenar.infinity.resources.theater_trace_worldbook_detail_no_sem
import com.promenar.infinity.resources.theater_trace_worldbook_detail_trimmed
import com.promenar.infinity.resources.theater_trace_worldbook_short
import com.promenar.infinity.resources.theater_trace_worldbook_trimmed_short
import org.jetbrains.compose.resources.stringResource

internal enum class TheaterIndicatorTone { RUNNING, OK, DEGRADED, FAILED, MUTED }

@Composable
internal fun TheaterStatusDot(
    tone: TheaterIndicatorTone,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val color = when (tone) {
        TheaterIndicatorTone.RUNNING -> scheme.primary
        TheaterIndicatorTone.OK -> domain.success
        TheaterIndicatorTone.DEGRADED -> domain.warning
        TheaterIndicatorTone.FAILED -> scheme.error
        TheaterIndicatorTone.MUTED -> scheme.onSurfaceVariant.copy(alpha = 0.65f)
    }
    Box(
        modifier = modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color),
    )
}

internal fun StoryBackgroundStageState.toIndicatorTone(): TheaterIndicatorTone = when (this) {
    StoryBackgroundStageState.RUNNING -> TheaterIndicatorTone.RUNNING
    StoryBackgroundStageState.SUCCESS -> TheaterIndicatorTone.OK
    StoryBackgroundStageState.FAILED -> TheaterIndicatorTone.FAILED
    StoryBackgroundStageState.UNCONFIGURED, StoryBackgroundStageState.IDLE -> TheaterIndicatorTone.MUTED
}

internal fun formatTheaterContextWindow(tokens: Int): String = when {
    tokens >= 1_000_000 && tokens % 1_000_000 == 0 -> "${tokens / 1_000_000}M"
    tokens >= 1_000_000 -> String.format(Locale.US, "%.1fM", tokens / 1_000_000.0)
    tokens >= 1_000 && tokens % 1_000 == 0 -> "${tokens / 1_000}K"
    tokens >= 1_000 -> String.format(Locale.US, "%.1fK", tokens / 1_000.0)
    else -> tokens.toString()
}

internal fun formatTheaterTokenExact(tokens: Int): String =
    NumberFormat.getIntegerInstance(Locale.US).format(tokens.coerceAtLeast(0))

internal data class TheaterTraceDetailItem(
    val icon: ImageVector,
    val label: String,
    val text: String,
    val tone: TheaterIndicatorTone,
)

/**
 * 回合内极简检索微条：收起为单行 24dp 胶囊，点击原地展开 2–4 行明细，不弹大窗；
 * 关闭的功能（例如默认关闭的图谱或未启用的 RAG/外部资料）自动隐藏。
 */
internal data class TheaterRetrievalTracePresentation(
    val displaySegments: List<String>,
    val details: List<TheaterTraceDetailItem>,
    val tone: TheaterIndicatorTone,
)

@Composable
internal fun rememberTheaterRetrievalTracePresentation(
    trace: StoryRetrievalTrace,
): TheaterRetrievalTracePresentation? {
    val showLore = trace.lorebookHitCount > 0 || trace.lorebookTrimmedCount > 0
    val showMemory = trace.ragEnabled && trace.memoryHitCount > 0
    val showGraph = trace.graphEnabled && (trace.graphEdgeCount > 0 || trace.graphNodeCount > 0)
    val externalTotalHits = trace.externalHitCount + trace.externalGraphHitCount
    val externalIssue = trace.externalEnabled && trace.externalStatus in setOf(
        StoryExternalStatus.SOURCE_UNAVAILABLE,
        StoryExternalStatus.CUTOFF_INVALID,
        StoryExternalStatus.STALE_CONTEXT,
    )
    val showExternal = trace.externalEnabled && (externalTotalHits > 0 || externalIssue)
    val showBackstage = trace.externalEnabled && (trace.backstageHitCount ?: 0) > 0
    val hasWarningOrError = trace.status != StoryRetrievalStatus.OK

    if (!showLore && !showMemory && !showGraph && !showExternal && !showBackstage && !hasWarningOrError) return null

    val segments = buildList {
        if (showLore) {
            if (trace.lorebookTrimmedCount > 0) {
                add(stringResource(Res.string.theater_trace_worldbook_trimmed_short, trace.lorebookHitCount, trace.lorebookTrimmedCount))
            } else {
                add(stringResource(Res.string.theater_trace_worldbook_short, trace.lorebookHitCount))
            }
        }
        if (showMemory) {
            add(stringResource(Res.string.theater_trace_memory_short, trace.memoryHitCount))
        }
        if (showGraph) {
            add(stringResource(Res.string.theater_trace_graph_short, maxOf(trace.graphEdgeCount, trace.graphNodeCount)))
        }
        if (showExternal) {
            add(stringResource(Res.string.theater_trace_external_short, externalTotalHits))
        }
    }
    val fallbackSummary = when {
        !trace.reasonSummary.isNullOrBlank() -> trace.reasonSummary
        trace.status == StoryRetrievalStatus.FAILED -> stringResource(Res.string.theater_trace_failed_fallback)
        else -> stringResource(Res.string.theater_trace_degraded_fallback)
    }
    val displaySegments = segments.ifEmpty { listOf(fallbackSummary) }

    val details = buildList {
        if (showLore) {
            val usedStr = formatTheaterTokenExact(trace.lorebookUsedTokens)
            val budgetStr = formatTheaterTokenExact(trace.lorebookBudgetTokens)
            val detailText = when {
                trace.lorebookTrimmedCount > 0 -> stringResource(
                    Res.string.theater_trace_worldbook_detail_trimmed,
                    trace.lorebookHitCount, trace.lorebookTrimmedCount, usedStr, budgetStr,
                )
                trace.ragEnabled && trace.lorebookSemanticCount > 0 -> stringResource(
                    Res.string.theater_trace_worldbook_detail,
                    trace.lorebookHitCount, trace.lorebookKeywordCount, trace.lorebookSemanticCount, usedStr, budgetStr,
                )
                else -> stringResource(
                    Res.string.theater_trace_worldbook_detail_no_sem,
                    trace.lorebookHitCount, usedStr, budgetStr,
                )
            }
            add(
                TheaterTraceDetailItem(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    label = stringResource(Res.string.theater_trace_row_worldbook),
                    text = detailText,
                    tone = if (trace.lorebookTrimmedCount > 0) TheaterIndicatorTone.DEGRADED else TheaterIndicatorTone.OK,
                ),
            )
        }
        if (showMemory) {
            add(
                TheaterTraceDetailItem(
                    icon = Icons.Rounded.Memory,
                    label = stringResource(Res.string.theater_trace_row_memory),
                    text = stringResource(
                        if (trace.memorySemanticUsed) Res.string.theater_trace_memory_detail_semantic
                        else Res.string.theater_trace_memory_detail_lexical,
                        trace.memoryHitCount,
                    ),
                    tone = TheaterIndicatorTone.OK,
                ),
            )
        }
        if (showGraph) {
            add(
                TheaterTraceDetailItem(
                    icon = Icons.Rounded.Hub,
                    label = stringResource(Res.string.theater_trace_row_graph),
                    text = stringResource(Res.string.theater_trace_graph_detail, trace.graphEdgeCount, trace.graphNodeCount),
                    tone = TheaterIndicatorTone.OK,
                ),
            )
        }
        if (showExternal) {
            val isLexical = trace.externalStatus == StoryExternalStatus.LEXICAL_ONLY
            val detailText = when (trace.externalStatus) {
                StoryExternalStatus.SOURCE_UNAVAILABLE -> stringResource(Res.string.theater_trace_external_unavailable)
                StoryExternalStatus.CUTOFF_INVALID -> stringResource(Res.string.theater_trace_external_cutoff_invalid)
                StoryExternalStatus.STALE_CONTEXT -> stringResource(Res.string.theater_trace_external_stale)
                else -> when {
                    trace.externalHitCount > 0 && trace.externalGraphHitCount > 0 -> stringResource(
                        if (isLexical) Res.string.theater_trace_external_detail_lexical_both
                        else Res.string.theater_trace_external_detail_both,
                        trace.externalHitCount,
                        trace.externalGraphHitCount,
                    )
                    trace.externalHitCount > 0 -> stringResource(
                        if (isLexical) Res.string.theater_trace_external_detail_lexical_docs
                        else Res.string.theater_trace_external_detail_docs,
                        trace.externalHitCount,
                    )
                    else -> stringResource(Res.string.theater_trace_external_detail_graph, trace.externalGraphHitCount)
                }
            }
            val externalTone = when (trace.externalStatus) {
                StoryExternalStatus.SOURCE_UNAVAILABLE,
                StoryExternalStatus.CUTOFF_INVALID,
                StoryExternalStatus.STALE_CONTEXT,
                StoryExternalStatus.LEXICAL_ONLY -> TheaterIndicatorTone.DEGRADED
                else -> TheaterIndicatorTone.OK
            }
            add(
                TheaterTraceDetailItem(
                    icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                    label = stringResource(Res.string.theater_trace_row_external),
                    text = detailText,
                    tone = externalTone,
                ),
            )
        }
        if (showBackstage) {
            add(
                TheaterTraceDetailItem(
                    icon = Icons.Rounded.Lock,
                    label = stringResource(Res.string.theater_trace_row_backstage),
                    text = stringResource(Res.string.theater_trace_backstage_detail, trace.backstageHitCount ?: 0),
                    tone = TheaterIndicatorTone.DEGRADED,
                ),
            )
        }
        if (!trace.reasonSummary.isNullOrBlank() && (hasWarningOrError || isEmpty())) {
            add(
                TheaterTraceDetailItem(
                    icon = Icons.Rounded.Memory,
                    label = stringResource(Res.string.theater_trace_row_memory),
                    text = trace.reasonSummary,
                    tone = if (trace.status == StoryRetrievalStatus.FAILED) TheaterIndicatorTone.FAILED else TheaterIndicatorTone.DEGRADED,
                ),
            )
        }
    }

    val tone = when (trace.status) {
        StoryRetrievalStatus.FAILED -> TheaterIndicatorTone.FAILED
        StoryRetrievalStatus.DEGRADED -> TheaterIndicatorTone.DEGRADED
        StoryRetrievalStatus.OK -> TheaterIndicatorTone.OK
    }
    return TheaterRetrievalTracePresentation(
        displaySegments = displaySegments,
        details = details,
        tone = tone,
    )
}

@Composable
internal fun TheaterRetrievalTraceSummaryChip(
    presentation: TheaterRetrievalTracePresentation,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val border = when (presentation.tone) {
        TheaterIndicatorTone.FAILED -> BorderStroke(0.65.dp, scheme.error.copy(alpha = 0.42f))
        TheaterIndicatorTone.DEGRADED -> BorderStroke(0.65.dp, domain.warning.copy(alpha = 0.42f))
        else -> null
    }
    val bgColor = when (presentation.tone) {
        TheaterIndicatorTone.FAILED -> scheme.error.copy(alpha = if (dark) 0.14f else 0.08f)
        TheaterIndicatorTone.DEGRADED -> domain.warning.copy(alpha = if (dark) 0.13f else 0.08f)
        else -> if (dark) scheme.surfaceContainerHigh.copy(alpha = 0.72f) else scheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = border,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                enabled = presentation.details.isNotEmpty(),
                role = Role.Button,
                onClickLabel = stringResource(Res.string.theater_trace_expand_cd),
                onClick = onToggle,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            TheaterStatusDot(presentation.tone)
            InfinityMetaLine(
                segments = presentation.displaySegments,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                color = if (presentation.tone == TheaterIndicatorTone.FAILED) scheme.error else scheme.onSurfaceVariant,
                maxLines = 1,
            )
            if (presentation.details.isNotEmpty()) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
internal fun TheaterRetrievalTraceDetailDrawer(
    presentation: TheaterRetrievalTracePresentation,
    expanded: Boolean,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val animationsEnabled = rememberAnimationsEnabled()
    AnimatedVisibility(
        visible = expanded && presentation.details.isNotEmpty(),
        enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
        exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = palette.chrome.copy(alpha = 0.88f),
            border = BorderStroke(0.65.dp, palette.hairline),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                presentation.details.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            imageVector = line.icon,
                            contentDescription = null,
                            tint = when (line.tone) {
                                TheaterIndicatorTone.FAILED -> scheme.error
                                TheaterIndicatorTone.DEGRADED -> domain.warning
                                TheaterIndicatorTone.MUTED -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
                                else -> scheme.primary.copy(alpha = 0.85f)
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = line.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                            modifier = Modifier.widthIn(min = 52.dp),
                        )
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = when (line.tone) {
                                TheaterIndicatorTone.FAILED -> scheme.error
                                TheaterIndicatorTone.DEGRADED -> domain.warning
                                else -> scheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TheaterRetrievalTraceInline(
    trace: StoryRetrievalTrace,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val presentation = rememberTheaterRetrievalTracePresentation(trace) ?: return
    var expanded by rememberSaveable(trace) { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        TheaterRetrievalTraceSummaryChip(
            presentation = presentation,
            expanded = expanded,
            onToggle = { expanded = !expanded },
        )
        TheaterRetrievalTraceDetailDrawer(
            presentation = presentation,
            expanded = expanded,
            palette = palette,
        )
    }
}

/**
 * 顶栏后台异步微态指示器：仅在已启用功能处于运行中或异常时显示；功能关闭或空闲时完全隐藏。
 */
@Composable
internal fun TheaterHeaderBackgroundPill(
    roomConfig: StoryRoomConfig,
    backgroundStatus: StoryRoomBackgroundStatus,
    palette: TheaterObsidianPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeStates = buildList {
        if (roomConfig.ragEnabled) {
            add(backgroundStatus.memoryEmbedding.state)
            add(backgroundStatus.loreIndexing.state)
        }
        if (roomConfig.graphEnabled) {
            add(backgroundStatus.graphExtraction.state)
        }
        add(backgroundStatus.rollingSummary.state)
    }
    val running = StoryBackgroundStageState.RUNNING in activeStates
    val failed = !running && StoryBackgroundStageState.FAILED in activeStates
    if (!running && !failed) return

    val scheme = MaterialTheme.colorScheme
    val tone = if (running) TheaterIndicatorTone.RUNNING else TheaterIndicatorTone.FAILED
    val border = if (running) scheme.primary.copy(alpha = 0.45f) else scheme.error.copy(alpha = 0.45f)
    val label = stringResource(if (running) Res.string.theater_header_bg_running else Res.string.theater_header_bg_failed)

    Surface(
        shape = CircleShape,
        color = palette.chip,
        border = BorderStroke(0.65.dp, border),
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            TheaterStatusDot(tone)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = if (failed) scheme.error else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * 浮岛输入框上方的单行横滑快捷行动选项胶囊条（点一下即发送，不挡自由输入）。
 */
@Composable
internal fun TheaterQuickChoicesStrip(
    choices: List<String>,
    palette: TheaterObsidianPalette,
    enabled: Boolean,
    onSelectChoice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (choices.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    val choicesScroll = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalFadingEdges(choicesScroll)
            .horizontalScroll(choicesScroll),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        choices.forEach { choice ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (palette.isDark) {
                    InfinityObsidianGlassTint.copy(alpha = 0.80f)
                } else {
                    InfinityPureWhite.copy(alpha = 0.84f)
                },
                border = BorderStroke(
                    0.75.dp,
                    if (palette.isDark) {
                        InfinityPureWhite.copy(alpha = 0.14f)
                    } else {
                        scheme.outlineVariant.copy(alpha = 0.55f)
                    },
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = enabled, role = Role.Button) { onSelectChoice(choice) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = choice,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 检视器顶部极简同步状态条（同步中 / 已同步 / 未配置 / 失败带原地重试钮）。
 */
@Composable
internal fun TheaterInspectorSyncStrip(
    tone: TheaterIndicatorTone,
    title: String,
    subtitle: String,
    palette: TheaterObsidianPalette,
    showRetryButton: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val border = when (tone) {
        TheaterIndicatorTone.FAILED -> scheme.error.copy(alpha = 0.45f)
        TheaterIndicatorTone.RUNNING -> scheme.primary.copy(alpha = 0.45f)
        TheaterIndicatorTone.DEGRADED -> domain.warning.copy(alpha = 0.45f)
        else -> palette.hairline
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = palette.card,
        border = BorderStroke(0.75.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TheaterStatusDot(tone)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (tone == TheaterIndicatorTone.FAILED) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showRetryButton) {
                InfinityButton(
                    text = stringResource(Res.string.theater_action_retry),
                    onClick = onAction,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Refresh,
                )
            } else {
                InfinityIconButton(
                    onClick = onAction,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(Res.string.theater_action_retry),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

/**
 * 房间「剧本与模组设定」双区编辑器（固定顶栏 + 内部滚动 + 固定底栏，严守玩家视角防剧透）。
 */
@Composable
internal fun TheaterScenarioEditorDialog(
    initial: StoryRoomScenario,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onSave: (StoryRoomScenario) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    var currentAct by remember(initial) { mutableStateOf(initial.currentAct) }
    var premise by remember(initial) { mutableStateOf(initial.premise) }
    var publicObjective by remember(initial) { mutableStateOf(initial.publicObjective) }
    var hiddenTruth by remember(initial) { mutableStateOf(initial.hiddenTruth) }
    var worldTimeline by remember(initial) { mutableStateOf(initial.worldTimeline) }
    var privateObjective by remember(initial) { mutableStateOf(initial.privateObjective) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .imePadding()
                .obsidianTopGlint(color = scheme.onSurface.copy(alpha = 0.14f), cornerRadius = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = palette.chrome,
            border = BorderStroke(0.9.dp, palette.hairline),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.theater_scenario_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.theater_scenario_dialog_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinityIconButton(
                        onClick = onDismiss,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(Res.string.theater_action_cancel),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = palette.hairline)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.theater_scenario_public_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    InfinityTextField(
                        value = currentAct,
                        onValueChange = { currentAct = it.take(80) },
                        label = { Text(stringResource(Res.string.theater_scenario_act_label)) },
                        placeholder = { Text(stringResource(Res.string.theater_scenario_act_hint)) },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = publicObjective,
                        onValueChange = { publicObjective = it },
                        label = { Text(stringResource(Res.string.theater_scenario_public_goal_label)) },
                        minLines = 2,
                        maxLines = 4,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = premise,
                        onValueChange = { premise = it },
                        label = { Text(stringResource(Res.string.theater_scenario_premise_label)) },
                        minLines = 2,
                        maxLines = 4,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (isDirectorView) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = InfinityShapeTokens.Large,
                            color = domain.warning.copy(alpha = 0.06f),
                            border = BorderStroke(0.8.dp, domain.warning.copy(alpha = 0.42f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = domain.warning,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(Res.string.theater_scenario_gm_section),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = domain.warning,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                InfinityTextField(
                                    value = hiddenTruth,
                                    onValueChange = { hiddenTruth = it },
                                    label = { Text(stringResource(Res.string.theater_scenario_truth_label)) },
                                    minLines = 2,
                                    maxLines = 5,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                InfinityTextField(
                                    value = worldTimeline,
                                    onValueChange = { worldTimeline = it },
                                    label = { Text(stringResource(Res.string.theater_scenario_timeline_label)) },
                                    supportingText = { Text(stringResource(Res.string.theater_scenario_timeline_hint)) },
                                    minLines = 3,
                                    maxLines = 6,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                InfinityTextField(
                                    value = privateObjective,
                                    onValueChange = { privateObjective = it },
                                    label = { Text(stringResource(Res.string.theater_scenario_private_goal_label)) },
                                    minLines = 2,
                                    maxLines = 3,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_action_cancel),
                        onClick = onDismiss,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.theater_scenario_save_btn),
                        onClick = {
                            onSave(
                                StoryRoomScenario(
                                    currentAct = currentAct.trim(),
                                    publicObjective = publicObjective.trim(),
                                    premise = premise.trim(),
                                    hiddenTruth = if (isDirectorView) hiddenTruth.trim() else initial.hiddenTruth,
                                    worldTimeline = if (isDirectorView) worldTimeline.trim() else initial.worldTimeline,
                                    privateObjective = if (isDirectorView) privateObjective.trim() else initial.privateObjective,
                                ),
                            )
                        },
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        icon = Icons.Rounded.Check,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
