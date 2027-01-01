package com.promenar.infinity.ui.chat


import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_config_approve_once
import com.promenar.infinity.resources.agent_config_title_generic
import com.promenar.infinity.resources.agent_config_where
import com.promenar.infinity.resources.agent_panels_irreversible_warning
import com.promenar.infinity.resources.agent_panels_network_allowed
import com.promenar.infinity.resources.chat_approval_approve_all
import com.promenar.infinity.resources.chat_approval_approve_current_a11y
import com.promenar.infinity.resources.chat_approval_approve_timed
import com.promenar.infinity.resources.chat_approval_approve_timed_hint
import com.promenar.infinity.resources.chat_approval_decline_current_a11y
import com.promenar.infinity.resources.chat_approval_executed
import com.promenar.infinity.resources.chat_approval_executed_at
import com.promenar.infinity.resources.chat_approval_execution_target_unknown
import com.promenar.infinity.resources.chat_approval_high_risk_target_warning
import com.promenar.infinity.resources.chat_approval_kind_builtin_command
import com.promenar.infinity.resources.chat_approval_kind_builtin_command_detail
import com.promenar.infinity.resources.chat_approval_kind_download_detail
import com.promenar.infinity.resources.chat_approval_kind_file_transfer
import com.promenar.infinity.resources.chat_approval_kind_linux_command
import com.promenar.infinity.resources.chat_approval_kind_linux_command_detail
import com.promenar.infinity.resources.chat_approval_kind_ssh_command
import com.promenar.infinity.resources.chat_approval_kind_ssh_command_detail
import com.promenar.infinity.resources.chat_approval_kind_termux_command
import com.promenar.infinity.resources.chat_approval_kind_termux_command_detail
import com.promenar.infinity.resources.chat_approval_kind_tool
import com.promenar.infinity.resources.chat_approval_kind_upload_detail
import com.promenar.infinity.resources.chat_approval_more_options_cd
import com.promenar.infinity.resources.chat_approval_preview_create_directory
import com.promenar.infinity.resources.chat_approval_preview_create_file
import com.promenar.infinity.resources.chat_approval_preview_edit
import com.promenar.infinity.resources.chat_approval_preview_move
import com.promenar.infinity.resources.chat_approval_preview_overwrite
import com.promenar.infinity.resources.chat_approval_preview_script
import com.promenar.infinity.resources.chat_approval_remaining
import com.promenar.infinity.resources.chat_approval_required
import com.promenar.infinity.resources.chat_approval_title_delete_file
import com.promenar.infinity.resources.chat_approval_title_js
import com.promenar.infinity.resources.chat_approval_title_knowledge_access
import com.promenar.infinity.resources.chat_approval_title_knowledge_access_rw
import com.promenar.infinity.resources.chat_approval_title_mcp
import com.promenar.infinity.resources.chat_approval_title_python
import com.promenar.infinity.resources.chat_approval_title_ssh_host_delete
import com.promenar.infinity.resources.chat_approval_title_ssh_host_save
import com.promenar.infinity.resources.chat_approval_title_ssh_install_key
import com.promenar.infinity.resources.chat_inline_approval_approve
import com.promenar.infinity.resources.chat_inline_approval_approve_current
import com.promenar.infinity.resources.chat_inline_approval_queue_collapse
import com.promenar.infinity.resources.chat_inline_approval_queue_expand
import com.promenar.infinity.resources.chat_inline_approval_queue_high_risk_cd
import com.promenar.infinity.resources.chat_inline_approval_reject
import com.promenar.infinity.resources.chat_inline_approval_reject_current
import com.promenar.infinity.resources.chat_inline_collapse
import com.promenar.infinity.resources.chat_inline_expand_all
import com.promenar.infinity.resources.chat_inline_retrieval_knowledge_completed
import com.promenar.infinity.resources.chat_inline_retrieval_knowledge_failed
import com.promenar.infinity.resources.chat_inline_retrieval_knowledge_running
import com.promenar.infinity.resources.chat_inline_retrieval_partial_failure
import com.promenar.infinity.resources.chat_inline_retrieval_result_count
import com.promenar.infinity.resources.chat_inline_retrieval_web_completed
import com.promenar.infinity.resources.chat_inline_retrieval_web_failed
import com.promenar.infinity.resources.chat_inline_retrieval_web_running
import com.promenar.infinity.resources.chat_postprocess_memory
import com.promenar.infinity.resources.chat_postprocess_summary
import com.promenar.infinity.resources.chat_rag_active
import com.promenar.infinity.resources.chat_rag_done
import com.promenar.infinity.resources.chat_rag_knowledge_retrieval
import com.promenar.infinity.resources.chat_rag_open_details
import com.promenar.infinity.resources.chat_rag_scanning
import com.promenar.infinity.resources.chat_tool_completed
import com.promenar.infinity.resources.chat_tool_execution_pipeline
import com.promenar.infinity.resources.chat_tool_pipeline_completed
import com.promenar.infinity.resources.chat_tool_pipeline_running
import com.promenar.infinity.resources.chat_tool_running
import com.promenar.infinity.resources.comfy_management_approval_approve_btn
import com.promenar.infinity.resources.comfy_management_approval_where
import com.promenar.infinity.resources.comfy_override_approval_approve_btn
import com.promenar.infinity.resources.comfy_override_approval_where
import com.promenar.infinity.resources.file_change_approval_delete_lines
import com.promenar.infinity.resources.knowledge_access_approve_ro
import com.promenar.infinity.resources.knowledge_access_approve_rw
import com.promenar.infinity.resources.permanent_delete_approval_preview
import com.promenar.infinity.resources.production_lock_approval_approve_btn
import com.promenar.infinity.resources.production_lock_approval_title
import com.promenar.infinity.resources.production_lock_approval_where
import com.promenar.infinity.resources.remote_mount_approval_approve_archive
import com.promenar.infinity.resources.remote_mount_approval_approve_download
import com.promenar.infinity.resources.remote_mount_approval_kind
import com.promenar.infinity.resources.remote_mount_approval_title_archive
import com.promenar.infinity.resources.remote_mount_approval_title_delete
import com.promenar.infinity.resources.remote_mount_approval_title_download
import com.promenar.infinity.resources.remote_mount_approval_title_mkdir
import com.promenar.infinity.resources.remote_mount_approval_title_rename
import com.promenar.infinity.resources.schedule_approval_target
import com.promenar.infinity.resources.sftp_transfer_overwrite_warning
import com.promenar.infinity.resources.skill_video_generation
import com.promenar.infinity.resources.theater_tool_admin
import com.promenar.infinity.resources.theater_tool_character
import com.promenar.infinity.resources.theater_tool_lorebook
import com.promenar.infinity.resources.theater_tool_media
import com.promenar.infinity.resources.theater_tool_persona
import com.promenar.infinity.resources.theater_tool_query
import com.promenar.infinity.resources.theater_tool_room
import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.*
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import com.promenar.infinity.ui.theme.rememberLastNonNull
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag as semanticsTestTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonSurface
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.textActionShape
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.Citation
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.KgPath
import com.promenar.infinity.data.model.PhaseStatus
import com.promenar.infinity.data.model.PostProcessStatus
import com.promenar.infinity.data.model.PostProcessTask
import com.promenar.infinity.data.model.PostProcessType
import com.promenar.infinity.data.model.RagMetadata
import com.promenar.infinity.data.model.RagPhase
import com.promenar.infinity.data.model.RagProgress
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.data.model.RagRetrievalTrace
import com.promenar.infinity.domain.jobs.SftpTransferDirection
import com.promenar.infinity.domain.tool.CommandToolBackend
import com.promenar.infinity.domain.tool.CommandToolClassification
import com.promenar.infinity.domain.tool.ToolExecutionTargets
import androidx.compose.ui.text.style.TextOverflow
import com.promenar.infinity.ui.chat.components.RagDetailsSheet
import com.promenar.infinity.ui.chat.components.ragScopeSegment
import com.promenar.infinity.ui.chat.components.ragSourceBreakdown
import com.promenar.infinity.ui.chat.components.resolve
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.InfinityShapeTokens

/**
 * Summary Indicator: A pulsing pill for high-level status (e.g., "Analyzing document structure...")
 */
@Composable
fun SummaryIndicator(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .wrapContentWidth()
            .padding(vertical = 4.dp),
        shape = InfinityShapeTokens.ListGroup,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val inspecting = LocalInspectionMode.current
            val pulseActive = rememberAnimationsEnabled() &&
                !inspecting &&
                LocalWorkspaceVisible.current &&
                !LocalMotionPaused.current
            val alphaState = if (pulseActive) {
                val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                infiniteTransition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "alpha"
                )
            } else {
                null
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer { alpha = alphaState?.value ?: if (inspecting) 0.3f else 1f }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Text(
                text = text,
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Deprecated("Use RagProgressCard instead", ReplaceWith("RagProgressCard"))
@Composable
fun RagOmniIndicator(
    progress: RagProgress?,
    metadata: RagMetadata?,
    references: List<RagReference>?,
    kgPaths: List<KgPath>? = null,
    isLoading: Boolean
) {
    var showDetailsSheet by remember { mutableStateOf(false) }

    val showProgress = when {
        isLoading -> true
        progress == null -> false
        (progress.percentage ?: 0) < 100 -> true
        else -> false
    }

    if (!showProgress && (references == null || references.isEmpty())) return

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(InfinityShapeTokens.Large)
            .clickable(enabled = (!references.isNullOrEmpty() || !kgPaths.isNullOrEmpty())) { showDetailsSheet = true },
        shape = InfinityShapeTokens.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.CloudSync,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(Res.string.chat_rag_knowledge_retrieval),
                        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (showProgress) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = InfinityShapeTokens.XSmall,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = stringResource(Res.string.chat_rag_active),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = InfinityTypography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (showProgress) {
                val percentage = progress?.percentage ?: if (isLoading) 30 else 0
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = progress?.stage ?: stringResource(Res.string.chat_rag_scanning),
                            style = InfinityTypography.labelSmall.copy(fontSize = 11.sp, fontFamily = InfinityMonospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "$percentage%",
                            style = InfinityTypography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        val animatedProgress by animateFloatAsState(
                            targetValue = percentage / 100f,
                            animationSpec = tween(500),
                            label = "rag_progress"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                                    )
                                )
                        )
                    }
                }
            }

            // References
            if (references != null && references.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = 4.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(references) { ref ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f),
                            shape = InfinityShapeTokens.Small,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(10.dp))
                                Text(
                                    text = ref.source.substringAfterLast("/"),
                                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDetailsSheet) {
        RagDetailsSheet(
            references = references,
            kgPaths = kgPaths,
            onDismissRequest = { showDetailsSheet = false }
        )
    }
}

@Composable
fun RagProgressCard(
    phases: List<RagPhase>,
    references: List<RagReference>?,
    kgPaths: List<KgPath>? = null,
    citations: List<Citation>? = null,
    isComplete: Boolean,
    modifier: Modifier = Modifier,
    trace: RagRetrievalTrace? = null,
) {
    var showDetailsSheet by remember { mutableStateOf(false) }

    val summary = ragInlineSummary(
        phases = phases,
        referenceCount = references.orEmpty().size,
        knowledgePathCount = kgPaths.orEmpty().size,
        citationCount = citations.orEmpty().size,
        isComplete = isComplete,
        trace = trace,
    )
    val activePhase = phases.find { it.status == PhaseStatus.ACTIVE }
    val ready = summary.status != RagInlineStatus.RUNNING
    val progress = if (ready) 1f else (activePhase?.progress ?: 0).coerceIn(0, 100) / 100f
    val webOnly = summary.source == RagInlineSource.WEB
    val summaryText = stringResource(
        when (summary.status) {
            RagInlineStatus.RUNNING -> if (webOnly) Res.string.chat_inline_retrieval_web_running else Res.string.chat_inline_retrieval_knowledge_running
            RagInlineStatus.COMPLETED -> if (webOnly) Res.string.chat_inline_retrieval_web_completed else Res.string.chat_inline_retrieval_knowledge_completed
            RagInlineStatus.FAILED -> if (webOnly) Res.string.chat_inline_retrieval_web_failed else Res.string.chat_inline_retrieval_knowledge_failed
        },
    )
    val scopeSegment = if (ready) ragScopeSegment(trace)?.resolve() else null
    val segments = buildList {
        add(summaryText)
        summary.resultCount?.let { count ->
            add(pluralStringResource(Res.plurals.chat_inline_retrieval_result_count, count, count))
        }
        scopeSegment?.let(::add)
    }
    val breakdown = if (ready) ragSourceBreakdown(references.orEmpty(), kgPaths.orEmpty().size, trace).map { it.resolve() } else emptyList()
    val partialFailureText = if (summary.partialFailure) {
        stringResource(Res.string.chat_inline_retrieval_partial_failure)
    } else null
    val openDetailsLabel = stringResource(Res.string.chat_rag_open_details)
    Column(modifier) {
        CompactStepRow(
            segments = segments,
            icon = Icons.Rounded.Search,
            active = !ready,
            progress = if (ready) null else progress,
            tone = if (summary.status == RagInlineStatus.FAILED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            state = partialFailureText ?: if (summary.status == RagInlineStatus.COMPLETED) stringResource(Res.string.chat_rag_done) else summaryText,
            clickLabel = openDetailsLabel,
            tag = UiTags.RAG_PROGRESS_CARD,
            onClick = { showDetailsSheet = true },
            failureText = partialFailureText,
            leading = {
                AnimatedVisibility(
                    visible = !ready,
                    enter = fadeIn(tween(160)) + expandHorizontally(tween(160)),
                    exit = fadeOut(tween(200)) + shrinkHorizontally(tween(200)),
                ) {
                    RetrievalScanIcon(tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f))
                }
            },
        )
        if (breakdown.isNotEmpty()) {
            InfinityMetaLine(
                segments = breakdown,
                style = InfinityTypography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(bottom = 4.dp).testTag(UiTags.RAG_SOURCE_BREAKDOWN),
            )
        }
    }

    if (showDetailsSheet) {
        RagDetailsSheet(
            references = references,
            kgPaths = kgPaths,
            citations = citations,
            trace = trace,
            onDismissRequest = { showDetailsSheet = false }
        )
    }
}

@Composable
fun ToolExecutionTimeline(
    steps: List<ExecutionStep>,
    isExecuting: Boolean = false
) {
    if (steps.isEmpty()) return

    Surface(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .padding(vertical = 4.dp),
        shape = InfinityShapeTokens.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(InfinityShapeTokens.Chip)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f), InfinityShapeTokens.Chip),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Terminal,
                        null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(Res.string.chat_tool_execution_pipeline),
                        style = InfinityTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isExecuting) stringResource(Res.string.chat_tool_pipeline_running) else stringResource(Res.string.chat_tool_pipeline_completed),
                        style = InfinityTypography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.padding(start = 12.dp)
            ) {
                steps.forEachIndexed { index, step ->
                    TimelineStep(
                        step = step,
                        isLast = index == steps.size - 1,
                        isActive = isExecuting && (index == steps.size - 1)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineStep(
    step: ExecutionStep,
    isLast: Boolean,
    isActive: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (isLast) 0.dp else 20.dp)
    ) {
        // Vertical Line & Dot
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(14.dp)
        ) {
            val dotColor = if (isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
            val inspecting = LocalInspectionMode.current
            val pulseActive = isActive &&
                rememberAnimationsEnabled() &&
                !inspecting &&
                LocalWorkspaceVisible.current &&
                !LocalMotionPaused.current
            val dotAlphaState = if (pulseActive) {
                rememberInfiniteTransition(label = "dot_pulse").animateFloat(
                    initialValue = 0.4f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
                    label = "alpha"
                )
            } else {
                null
            }

            Box(
                modifier = Modifier
                    .size(12.dp)
                    .graphicsLayer { alpha = dotAlphaState?.value ?: if (isActive && inspecting) 0.4f else 1f }
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
            )
            
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.toolName ?: step.type,
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            
            if (!step.toolArgs.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(vertical = 6.dp),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                ) {
                    Text(
                        text = step.toolArgs,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace, fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isActive) stringResource(Res.string.chat_tool_running) else stringResource(Res.string.chat_tool_completed),
                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                    color = if (isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    maxLines = 1,
                    softWrap = false,
                )
                
            }
        }
    }
}

@Composable
fun PostProcessBar(
    tasks: List<PostProcessTask>,
    onRemoveTask: (String) -> Unit
) {
    if (tasks.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tasks.forEach { task ->
            PostProcessChip(
                task = task,
                onRemove = { onRemoveTask(task.id) }
            )
        }
    }
}

@Composable
fun PostProcessChip(
    task: PostProcessTask,
    onRemove: () -> Unit
) {
    val label = when (task.type) {
        PostProcessType.ARCHIVE_TO_RAG -> stringResource(Res.string.chat_postprocess_memory)
        PostProcessType.AUTO_SUMMARY -> stringResource(Res.string.chat_postprocess_summary)
    }

    val iconColor = when (task.status) {
        PostProcessStatus.RUNNING -> MaterialTheme.colorScheme.primary
        PostProcessStatus.DONE -> MaterialTheme.colorScheme.primary
        PostProcessStatus.ERROR -> MaterialTheme.colorScheme.error
    }

    val icon = when (task.status) {
        PostProcessStatus.RUNNING -> Icons.Rounded.Sync
        PostProcessStatus.DONE -> Icons.Rounded.CheckCircle
        PostProcessStatus.ERROR -> Icons.Rounded.Error
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (task.status == PostProcessStatus.RUNNING) {
                val inspecting = LocalInspectionMode.current
                val pulseActive = rememberAnimationsEnabled() &&
                    !inspecting &&
                    LocalWorkspaceVisible.current &&
                    !LocalMotionPaused.current
                val alphaState = if (pulseActive) {
                    val infiniteTransition = rememberInfiniteTransition(label = "pp_pulse_${task.id}")
                    infiniteTransition.animateFloat(
                        initialValue = 0.4f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(800),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pp_alpha_${task.id}"
                    )
                } else {
                    null
                }
                Icon(
                    icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .size(12.dp)
                        .graphicsLayer { alpha = alphaState?.value ?: if (inspecting) 0.4f else 1f }
                )
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(12.dp)
                )
            }

            Text(
                text = label,
                style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    if (task.status == PostProcessStatus.DONE || task.status == PostProcessStatus.ERROR) {
        LaunchedEffect(task.id, task.status) {
            kotlinx.coroutines.delay(if (task.status == PostProcessStatus.ERROR) 5000L else 3000L)
            onRemove()
        }
    }
}

data class ApprovalDisplayCall(
    val name: String,
    val argumentsSummary: String,
    val riskLabel: String,
    val preview: ApprovalPreview.Preview? = null,
    val executionTarget: String? = null,
    val highRisk: Boolean = false,
    /** 文件写入类工具的差异预览；为空时使用 [preview] 的文本片段。 */
    val diffPreview: com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview? = null,
    /** schedule_create 的名称、触发规则与接下来几次时间；存在时替代参数文本。 */
    val schedule: ScheduleApprovalPreview? = null,
    /** 命令以后台任务启动时的运行方式。 */
    val background: BackgroundRunPreview? = null,
    /** 知识库访问授权的申请原因与挂载目标；存在时替代参数文本与通用类别说明。 */
    val knowledgeAccess: KnowledgeAccessApproval? = null,
    /** sftp_upload / sftp_download 的方向与两端路径；存在时替代参数文本。 */
    val transfer: SftpTransferApprovalPreview? = null,
    /** remote_mount_* 远程挂载归档/下载/目录管理的结构化审批预览；存在时替代参数文本。 */
    val remoteMount: RemoteMountApprovalPreview? = null,
    /** 可限时免审批的类别名称（如“技能目录变更”）；为空时卡片不提供 10 分钟免审批。 */
    val timedGrantLabel: String? = null,
    /** 每次都需批准、不可限时免审批的调用（如 `agents_write`）：菜单只有“仅批准这一次”与说明。 */
    val oneShotOnly: Boolean = false,
)

@Composable
private fun approvalPreviewTitle(preview: ApprovalPreview.Preview, displayedTarget: String? = null): String {
    val action = stringResource(
        when (preview.action) {
            ApprovalPreview.Action.OVERWRITE -> Res.string.chat_approval_preview_overwrite
            ApprovalPreview.Action.CREATE_FILE -> Res.string.chat_approval_preview_create_file
            ApprovalPreview.Action.EDIT -> Res.string.chat_approval_preview_edit
            ApprovalPreview.Action.MOVE -> Res.string.chat_approval_preview_move
            ApprovalPreview.Action.DELETE -> Res.string.permanent_delete_approval_preview
            ApprovalPreview.Action.CREATE_DIRECTORY -> Res.string.chat_approval_preview_create_directory
            ApprovalPreview.Action.SCRIPT -> Res.string.chat_approval_preview_script
        },
    )
    return if (preview.target.isBlank() || preview.target == displayedTarget) action else "$action  ${preview.target}"
}

@Composable
private fun approvalPreviewDetail(preview: ApprovalPreview.Preview, detail: String): String =
    localizeApprovalPreviewDetail(
        preview = preview,
        detail = detail,
        irreversibleWarning = stringResource(Res.string.agent_panels_irreversible_warning),
        networkAllowed = stringResource(Res.string.agent_panels_network_allowed),
    )

/** 只本地化格式化器生成的完整静态提示，目标与动态预览正文保持原文。 */
internal fun localizeApprovalPreviewDetail(
    preview: ApprovalPreview.Preview,
    detail: String,
    irreversibleWarning: String,
    networkAllowed: String,
): String = when {
    preview.action == ApprovalPreview.Action.DELETE && detail == ApprovalPreview.IRREVERSIBLE_WARNING ->
        irreversibleWarning
    preview.action == ApprovalPreview.Action.SCRIPT && preview.scriptAllowsNetwork && detail == ApprovalPreview.NETWORK_ALLOWED ->
        networkAllowed
    preview.action == ApprovalPreview.Action.SCRIPT && preview.scriptAllowsNetwork && detail.startsWith(ApprovalPreview.NETWORK_ALLOWED + "\n") ->
        networkAllowed + detail.removePrefix(ApprovalPreview.NETWORK_ALLOWED)
    else -> detail
}

private val approvalTechnicalLine = Regex("^(?:Execution mode|Arguments?|Parameters?|参数)\\s*[:：]", RegexOption.IGNORE_CASE)
private val approvalRiskStatement = Regex(
    "不可(?:恢复|撤销|逆)|高风险|(?:允许|可)联网|会(?:修改|删除|覆盖)|" +
        "irreversible|cannot be undone|high[- ]risk|network (?:access|enabled)|" +
        "(?:will|can) (?:modify|delete|overwrite|remove)|access(?:es)? the network",
    RegexOption.IGNORE_CASE,
)

private fun approvalExplanationLines(description: String): List<String> = description.lineSequence()
    .map(String::trim).filter { it.isNotBlank() && !approvalTechnicalLine.containsMatchIn(it) }.toList()

internal fun approvalRequestReason(description: String): String = approvalExplanationLines(description)
    .filterNot(approvalRiskStatement::containsMatchIn).joinToString("\n")

/** 结构化风险事实在前，说明文字中的风险句在后；去重后逐条展示。 */
internal fun approvalRiskLines(description: String, facts: List<String>): List<String> =
    (facts + approvalExplanationLines(description).filter(approvalRiskStatement::containsMatchIn))
        .map(String::trim).filter(String::isNotBlank).distinct()

/** 审批标题优先给出具体动作；没有专门名称时回落到工具类别名。 */
@Composable
internal fun approvalToolTitle(name: String): String = when {
    name == "python_sandbox" || name == "python_exec" -> stringResource(Res.string.chat_approval_title_python)
    name == "exec_js" -> stringResource(Res.string.chat_approval_title_js)
    name == "ssh_host_save" -> stringResource(Res.string.chat_approval_title_ssh_host_save)
    name == "ssh_host_delete" -> stringResource(Res.string.chat_approval_title_ssh_host_delete)
    name == "ssh_host_install_key" -> stringResource(Res.string.chat_approval_title_ssh_install_key)
    name == "delete_file" -> stringResource(Res.string.chat_approval_title_delete_file)
    name.startsWith("mcp__") -> stringResource(Res.string.chat_approval_title_mcp)
    name == REQUEST_KNOWLEDGE_ACCESS_TOOL -> stringResource(Res.string.chat_approval_title_knowledge_access)
    name == com.promenar.infinity.domain.agentconfig.AgentConfigTools.WRITE -> stringResource(Res.string.agent_config_title_generic)
    name == "production_update" -> stringResource(Res.string.production_lock_approval_title)
    name == "generate_video" || name == "video_generation" -> stringResource(Res.string.skill_video_generation)
    name == "remote_mount_archive" -> stringResource(Res.string.remote_mount_approval_title_archive)
    name == "remote_mount_download" -> stringResource(Res.string.remote_mount_approval_title_download)
    name == "remote_mount_mkdir" -> stringResource(Res.string.remote_mount_approval_title_mkdir)
    name == "remote_mount_rename" -> stringResource(Res.string.remote_mount_approval_title_rename)
    name == "remote_mount_delete" -> stringResource(Res.string.remote_mount_approval_title_delete)
    name == "theater_query" -> stringResource(Res.string.theater_tool_query)
    name == "theater_character" -> stringResource(Res.string.theater_tool_character)
    name == "theater_persona" -> stringResource(Res.string.theater_tool_persona)
    name == "theater_lorebook" -> stringResource(Res.string.theater_tool_lorebook)
    name == "theater_room" -> stringResource(Res.string.theater_tool_room)
    name == "theater_media" -> stringResource(Res.string.theater_tool_media)
    name == "theater_admin" -> stringResource(Res.string.theater_tool_admin)
    else -> toolFriendlyName(name)
}

/**
 * 没有授权目标、但写入位置固定的工具在元信息行显示的位置。仅用于显示，不参与授权比较或“始终允许”。
 * 生图和独立视频生成结果保存到默认媒体目录（`/media/<日期>/`），与 `media_fetch` 未指定路径时的显示一致。
 */
internal fun approvalFixedWriteTarget(name: String): String? = when (name) {
    "generate_image", "generate_video", "video_generation", "generate_speech", "generate_music" -> "/media"
    else -> null
}

/** 元信息行的目标：与工具 ID 相同（如隔离脚本的执行范围就是工具本身）时不再重复。 */
internal fun approvalHeaderTarget(name: String, target: String?): String? =
    target?.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) }

private fun approvalKindSymbol(toolName: String, executionTarget: String?, hostEscalation: Boolean) = when {
    hostEscalation -> Icons.Rounded.Warning
    sftpTransferDirection(toolName) != null -> Icons.Rounded.ImportExport
    com.promenar.infinity.domain.tool.RemoteMountOperation.fromTool(toolName) != null -> Icons.Rounded.CloudUpload
    CommandToolClassification.backendFor(toolName, ToolExecutionTargets.runsInLinux(executionTarget)) != null -> Icons.Rounded.Terminal
    toolName == REQUEST_KNOWLEDGE_ACCESS_TOOL -> Icons.Rounded.Key
    toolName == "production_update" &&
        com.promenar.infinity.data.production.ProductionLockApprovalPlanner.isLockTarget(executionTarget) -> Icons.Rounded.Movie
    isComfyFixedOverride(toolName, executionTarget) -> Icons.Rounded.Science
    isComfyManagementTool(toolName) -> Icons.Rounded.Tune
    else -> Icons.Rounded.Extension
}

/** 类别、风险与执行范围沿节点排列，窄屏时按字段换行，提权范围保持完整可读。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ApprovalKindBand(
    toolName: String,
    where: String?,
    riskLabel: String,
    modifier: Modifier = Modifier,
    executionTarget: String? = null,
    hostEscalation: Boolean = false,
    showIcon: Boolean = true,
    riskColor: Color = MaterialTheme.infinityDomainColors.warning,
) {
    val command = CommandToolClassification.backendFor(toolName, ToolExecutionTargets.runsInLinux(executionTarget)) != null
    val scheme = MaterialTheme.colorScheme
    val accent = when {
        hostEscalation -> MaterialTheme.infinityDomainColors.warning
        command -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    FlowRow(
        modifier = modifier.fillMaxWidth()
            .heightIn(min = if (LocalDensity.current.fontScale > 1.15f) 26.dp else 32.dp)
            .testTag(if (command) UiTags.CHAT_APPROVAL_KIND_COMMAND else UiTags.CHAT_APPROVAL_KIND_TOOL),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (showIcon) {
                Icon(approvalKindSymbol(toolName, executionTarget, hostEscalation), null, Modifier.size(16.dp), tint = accent)
            }
            Text(
                if (hostEscalation) "宿主无沙箱提权请求" else stringResource(approvalKindLabelResource(toolName, executionTarget)),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
        if (hostEscalation) {
            ApprovalTag("UNRESTRICTED_HOST（仅本次）")
        } else {
            if (riskLabel.isNotBlank() && riskLabel != where) {
                Text(riskLabel, style = MaterialTheme.typography.labelMedium, color = riskColor)
            }
            if (!where.isNullOrBlank()) {
                Text(where, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

internal fun isComfyFixedOverride(toolName: String, executionTarget: String?): Boolean =
    toolName == "comfy_run_workflow" &&
        com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner.isOverrideTarget(executionTarget)

internal fun isComfyManagementTool(toolName: String): Boolean =
    toolName in setOf(
        "comfy_save_submitter",
        "comfy_delete_submitter",
        "comfy_save_workflow",
        "comfy_delete_workflow",
        "comfy_define_template",
    )

/**
 * 类别条文案。SFTP 传输与远程命令同走 SSH 后端（路由、风险与后台任务归类不变），这里只把显示类别写成“文件传输”。
 */
internal fun approvalKindLabelResource(toolName: String, executionTarget: String?): StringResource =
    if (sftpTransferDirection(toolName) != null) Res.string.chat_approval_kind_file_transfer
    else if (com.promenar.infinity.domain.tool.RemoteMountOperation.fromTool(toolName) != null) Res.string.remote_mount_approval_kind
    else if (toolName == "production_update" && com.promenar.infinity.data.production.ProductionLockApprovalPlanner.isLockTarget(executionTarget)) {
        Res.string.production_lock_approval_where
    } else if (isComfyFixedOverride(toolName, executionTarget)) {
        Res.string.comfy_override_approval_where
    } else if (isComfyManagementTool(toolName)) {
        Res.string.comfy_management_approval_where
    } else when (CommandToolClassification.backendFor(toolName, ToolExecutionTargets.runsInLinux(executionTarget))) {
        CommandToolBackend.BUILTIN_SHELL, CommandToolBackend.BUILTIN_PYTHON -> Res.string.chat_approval_kind_builtin_command
        CommandToolBackend.LINUX -> Res.string.chat_approval_kind_linux_command
        CommandToolBackend.TERMUX -> Res.string.chat_approval_kind_termux_command
        CommandToolBackend.SSH -> Res.string.chat_approval_kind_ssh_command
        null -> Res.string.chat_approval_kind_tool
    }

/** 待本地化的类别说明：跨端字符串资源与格式参数。 */
internal data class ApprovalKindDetailResource(val resource: StringResource, val args: List<Any> = emptyList())

/** 类别说明文案；命令写清范围，传输写成“上传到 / 从 主机 下载”，普通工具不显示冗余说明。 */
internal fun approvalKindDetailResource(toolName: String, executionTarget: String?): ApprovalKindDetailResource? {
    sftpTransferDirection(toolName)?.let { direction ->
        val host = sftpTransferHost(executionTarget) ?: return null
        val resource = if (direction == SftpTransferDirection.UPLOAD) Res.string.chat_approval_kind_upload_detail
        else Res.string.chat_approval_kind_download_detail
        return ApprovalKindDetailResource(resource, listOf(host))
    }
    val resource = when (CommandToolClassification.backendFor(toolName, ToolExecutionTargets.runsInLinux(executionTarget))) {
        CommandToolBackend.BUILTIN_SHELL, CommandToolBackend.BUILTIN_PYTHON -> Res.string.chat_approval_kind_builtin_command_detail
        CommandToolBackend.LINUX -> Res.string.chat_approval_kind_linux_command_detail
        CommandToolBackend.TERMUX -> Res.string.chat_approval_kind_termux_command_detail
        CommandToolBackend.SSH -> Res.string.chat_approval_kind_ssh_command_detail
        null -> return null
    }
    return ApprovalKindDetailResource(resource)
}

/** 类别说明：命令写清以什么身份运行、能触及哪些范围；内置工具说明由 Infinity Deck 按固定规则执行；传输写明方向与主机。 */
@Composable
internal fun ApprovalKindDetail(toolName: String, executionTarget: String? = null) {
    val detail = approvalKindDetailResource(toolName, executionTarget) ?: return
    Text(
        stringResource(detail.resource, *detail.args.toTypedArray()).keepCjkTailTogether(),
        style = MaterialTheme.typography.bodySmall.forReading(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ApprovalReason(description: String) {
    val reason = approvalRequestReason(description)
    if (reason.isNotBlank()) {
        Text(
            text = reason.keepCjkTailTogether(),
            style = MaterialTheme.typography.bodySmall.forReading(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("CHAT_APPROVAL_REASON"),
        )
    }
}

/** 类别条上的执行位置：命令正文在下方完整展示时只给执行范围，不重复命令。 */
@Composable
private fun approvalCallWhere(call: ApprovalDisplayCall): String? {
    // 授权目标是挂载预览 JSON，不作为位置显示；类别条写“访问授权”。
    if (call.knowledgeAccess != null) return call.riskLabel
    // 制作项目已锁定修改：类别条右侧副标签只显示所属项目名称。
    if (call.name == "production_update" &&
        com.promenar.infinity.data.production.ProductionLockApprovalPlanner.isLockTarget(call.executionTarget)
    ) {
        return (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ProductionLock)
            ?.preflight?.productionTitle?.takeIf(String::isNotBlank)
    }
    if (isComfyFixedOverride(call.name, call.executionTarget)) {
        return (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyFixedOverride)
            ?.preflight?.hostName?.takeIf(String::isNotBlank)
    }
    if (isComfyManagementTool(call.name)) {
        return (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyManagement)
            ?.hostName?.takeIf(String::isNotBlank)
    }
    // 智能体配置的授权目标含字段摘要，不作为位置显示。
    if (call.name == com.promenar.infinity.domain.agentconfig.AgentConfigTools.WRITE ||
        com.promenar.infinity.domain.agentconfig.AgentConfigTools.isWriteTarget(call.executionTarget)
    ) return stringResource(Res.string.agent_config_where)
    val preview = call.preview
    val target = call.executionTarget?.let(ToolExecutionTargets::display)
        ?: preview?.target?.takeIf(String::isNotBlank)
    val headerTarget = if (preview?.action == ApprovalPreview.Action.SCRIPT && !preview.detail.isNullOrBlank()) {
        call.executionTarget?.let(ToolExecutionTargets::processScope) ?: target
    } else target
    return approvalHeaderTarget(
        call.name,
        headerTarget ?: approvalFixedWriteTarget(call.name)
            ?: call.schedule?.let { stringResource(Res.string.schedule_approval_target) }
            ?: stringResource(Res.string.chat_approval_execution_target_unknown),
    )
}

@Composable
private fun approvalKindWhere(call: ApprovalDisplayCall): String? {
    val where = approvalCallWhere(call)
    val preview = call.preview ?: return where
    if (call.schedule != null || call.transfer != null || call.remoteMount != null || call.knowledgeAccess != null) return where
    if (call.diffPreview != null && call.diffPreview !is com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.Diff &&
        call.diffPreview !is com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.Deletion
    ) return where
    return where?.takeUnless { preview.action != ApprovalPreview.Action.SCRIPT && it == preview.target }
}

@Composable
private fun ApprovalCallBody(call: ApprovalDisplayCall, description: String, pending: Boolean) {
    val preview = call.preview
    val target = call.executionTarget?.let(ToolExecutionTargets::display)
        ?: preview?.target?.takeIf(String::isNotBlank)
    call.knowledgeAccess?.let { access ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ApprovalCallTitle(
                name = call.name,
                pending = pending,
                titleOverride = if (access.readWrite) stringResource(Res.string.chat_approval_title_knowledge_access_rw) else null,
                trailingBadge = { KnowledgeAccessModeBadge(readWrite = access.readWrite) },
            )
            KnowledgeAccessApprovalBody(access)
        }
        return
    }
    (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.AgentConfig)?.let { agentConfig ->
        AgentConfigApprovalBody(agentConfig, call.name, pending)
        return
    }
    (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyTemplate)?.let { template ->
        ComfyTemplateApprovalBody(template, call.name, pending)
        return
    }
    (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyManagement)?.let { comfyManagement ->
        ComfyManagementApprovalBody(comfyManagement, call.name, pending)
        return
    }
    (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyFixedOverride)?.let { comfyOverride ->
        ComfyFixedOverrideApprovalBody(comfyOverride, call.name, pending)
        return
    }
    (call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ProductionLock)?.let { productionLock ->
        ProductionLockApprovalBody(productionLock, call.name, pending)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ApprovalCallTitle(call.name, pending)
        if (preview?.hostEscalation == true && !preview.escalationReason.isNullOrBlank()) {
            DecisionDetail {
                Text(
                    text = "智能体说明的提权原因",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.infinityDomainColors.warning,
                )
                Text(
                    text = preview.escalationReason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        ApprovalReason(description)
        val command = CommandToolClassification.backendFor(call.name) != null
        val riskFacts = buildList {
            if (preview?.action == ApprovalPreview.Action.DELETE && !preview.detail.isNullOrBlank()) {
                add(approvalPreviewDetail(preview, preview.detail))
            } else if (call.highRisk && !target.isNullOrBlank() && !command) {
                add(stringResource(Res.string.chat_approval_high_risk_target_warning))
            }
            if (preview?.scriptAllowsNetwork == true) add(stringResource(Res.string.agent_panels_network_allowed))
            if (call.transfer?.overwrite == true) add(stringResource(Res.string.sftp_transfer_overwrite_warning))
        }
        val riskLines = approvalRiskLines(description, riskFacts)

        // 结构化预览自带内容布局。普通参数、命令及删除对象只使用一层核对区，差异视口保留全部宽度。
        val structured = call.schedule != null || call.remoteMount != null || call.transfer != null
        val deletion = !structured && preview?.action == ApprovalPreview.Action.DELETE
        val diffPreview = call.diffPreview
        val diff = (diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.Diff)
            ?.takeIf { preview != null && preview.action in DiffPreviewActions }
        if (call.schedule != null) {
            ScheduleApprovalBlock(call.schedule)
        } else if (call.remoteMount != null) {
            RemoteMountApprovalBlock(call.remoteMount)
        } else if (call.transfer != null) {
            SftpTransferApprovalBlock(call.transfer)
        } else if (diff != null && preview != null) {
            ApprovalPreviewHeading(preview, target)
            com.promenar.infinity.ui.common.diff.FileDiffView(
                model = diff.model,
                maxViewportHeight = ApprovalDiffViewportHeight,
                modifier = Modifier.testTag("CHAT_APPROVAL_DIFF"),
            )
        } else {
            DecisionDetail {
                if (preview == null) {
                    ApprovalTextContent(call.argumentsSummary)
                } else {
                    val body = preview.detail?.takeIf { !deletion }?.let { detail ->
                        if (preview.action == ApprovalPreview.Action.SCRIPT && preview.scriptAllowsNetwork) {
                            detail.removePrefix(ApprovalPreview.NETWORK_ALLOWED).removePrefix("\n")
                        } else approvalPreviewDetail(preview, detail)
                    }.orEmpty()
                    if (preview.action != ApprovalPreview.Action.SCRIPT || body.isBlank()) {
                        ApprovalPreviewHeading(preview, target)
                    }
                    if (deletion && diffPreview is com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.Deletion) {
                        Text(
                            text = pluralStringResource(Res.plurals.file_change_approval_delete_lines, diffPreview.lines, diffPreview.lines),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("CHAT_APPROVAL_DELETE_LINES"),
                        )
                    } else if (body.isNotBlank()) {
                        ApprovalTextContent(body)
                    }
                }
                ApprovalKindDetail(call.name, call.executionTarget)
                if (deletion) riskLines.forEach { ApprovalRiskLine(it) }
            }
        }
        if (structured || diff != null) ApprovalKindDetail(call.name, call.executionTarget)
        call.background?.let { BackgroundRunLine(it) }
        if (!deletion) riskLines.forEach { ApprovalRiskLine(it) }
    }
}

@Composable
private fun ApprovalPreviewHeading(preview: ApprovalPreview.Preview, target: String?) {
    Text(
        text = approvalPreviewTitle(preview, target),
        style = MaterialTheme.typography.bodyMedium.forReading(),
        color = MaterialTheme.colorScheme.onSurface,
    )
    // 预览目标与授权目标相同时，以完整路径展示一次。二者不同时，类别行和预览分别保留各自的值。
    if (preview.action != ApprovalPreview.Action.SCRIPT && preview.target.isNotBlank() && preview.target == target) {
        Text(
            text = preview.target,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = InfinityMonospace,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 可用差异预览替换文本片段的动作。 */
private val DiffPreviewActions = setOf(
    ApprovalPreview.Action.OVERWRITE,
    ApprovalPreview.Action.CREATE_FILE,
    ApprovalPreview.Action.EDIT,
)

/** 审批卡内差异视口的最大高度；超出部分在视口内滚动。 */
private val ApprovalDiffViewportHeight = 280.dp

/** 审批卡内长参数展开后的最大视口高度；超出部分在视口内滚动，避免在聊天列表中无界嵌套滚动。 */
internal val ApprovalTextViewportHeight = 360.dp

/** 审批参数文本块的折叠规则：收起态只渲染前几行，展开态始终渲染完整原文。 */
internal object ApprovalTextBlockLayout {
    const val COLLAPSED_LINES = 6

    /** 收起态单行最多渲染的字符数；只限制渲染量，超出的部分由省略号和展开入口表达。 */
    private const val COLLAPSED_LINE_CHARS = 400

    /**
     * 不依赖布局即可确定收起态放不下全文：原文行数超过收起行数，或前几行中有超长行被渲染截断。
     * 软换行造成的溢出由界面布局结果补充判断。
     */
    fun hasExplicitOverflow(text: String): Boolean {
        val head = text.lineSequence().take(COLLAPSED_LINES + 1).toList()
        return head.size > COLLAPSED_LINES || head.any { it.length > COLLAPSED_LINE_CHARS }
    }

    /** 收起态渲染的文本：多取一行保证省略号出现，超长参数不在折叠时整段排版。 */
    fun collapsedText(text: String): String =
        text.lineSequence().take(COLLAPSED_LINES + 1).joinToString("\n") { it.take(COLLAPSED_LINE_CHARS) }

    /** 展开态渲染的文本：必须是完整原文，不做任何截断。 */
    fun expandedText(text: String): String = text
}

@Composable
internal fun ApprovalTextBlock(text: String, initiallyExpanded: Boolean = false, initialScroll: Int = 0) {
    DecisionDetail { ApprovalTextContent(text, initiallyExpanded, initialScroll) }
}

@Composable
private fun ApprovalTextContent(text: String, initiallyExpanded: Boolean = false, initialScroll: Int = 0) {
    val collapsedLines = ApprovalTextBlockLayout.COLLAPSED_LINES
    var expanded by remember(text) { mutableStateOf(initiallyExpanded) }
    val explicitLineOverflow = remember(text) { ApprovalTextBlockLayout.hasExplicitOverflow(text) }
    val collapsedText = remember(text) { ApprovalTextBlockLayout.collapsedText(text) }
    var hasOverflow by remember(text) { mutableStateOf(explicitLineOverflow) }
    val textStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = InfinityMonospace,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    )
    Column(Modifier.fillMaxWidth()) {
        if (expanded) {
            // 展开态展示完整参数：固定最大高度内自有滚动，滚到边界后交还外层聊天列表。
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = ApprovalTextViewportHeight)
                    .verticalScroll(rememberScrollState(initialScroll))
                    .testTag("CHAT_APPROVAL_TEXT_EXPANDED"),
            ) {
                SelectionContainer {
                    Text(
                        text = ApprovalTextBlockLayout.expandedText(text),
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            SelectionContainer {
                Text(
                    text = collapsedText,
                    style = textStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = collapsedLines,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { layout ->
                        hasOverflow = explicitLineOverflow || layout.hasVisualOverflow
                    },
                )
            }
        }
        if (hasOverflow || expanded) {
            ChatExpandLink(
                text = stringResource(if (expanded) Res.string.chat_inline_collapse else Res.string.chat_inline_expand_all),
                expanded = expanded,
                onClick = { expanded = !expanded },
            )
        }
    }
}

@Composable
fun ApprovalCard(
    toolName: String,
    description: String,
    calls: List<ApprovalDisplayCall> = emptyList(),
    isExecuted: Boolean = false,
    executionTime: String? = null,
    enabled: Boolean = true,
    onApprove: () -> Unit = {},
    onDecline: () -> Unit = {},
    onApproveAll: (() -> Unit)? = null,
    onApproveTimed: (() -> Unit)? = null,
) {
    val currentCall = calls.firstOrNull()
    val remainingCount = (calls.size - 1).coerceAtLeast(0)
    val currentName = currentCall?.name ?: toolName
    val currentRisk = currentCall?.riskLabel.orEmpty()
    val approveA11y = stringResource(Res.string.chat_approval_approve_current_a11y, currentName, currentRisk, remainingCount)
    val declineA11y = stringResource(Res.string.chat_approval_decline_current_a11y, currentName, currentRisk, remainingCount)
    val statusLabel = if (isExecuted) {
        executionTime?.let { stringResource(Res.string.chat_approval_executed_at, it) }
            ?: stringResource(Res.string.chat_approval_executed)
    } else stringResource(Res.string.chat_approval_required)

    val first = currentCall
    val queuedCalls = calls.drop(1)
    var queueExpanded by remember(first?.name, first?.executionTarget, first?.argumentsSummary, calls.size) {
        mutableStateOf(false)
    }
    val hostEscalation = first?.preview?.hostEscalation == true
    val palette = MaterialTheme.colorScheme
    val destructive = first?.preview?.action == ApprovalPreview.Action.DELETE
    val accent = when {
        isExecuted -> palette.onSurfaceVariant
        destructive -> palette.error
        hostEscalation || first?.highRisk == true -> MaterialTheme.infinityDomainColors.warning
        else -> palette.primary
    }
    val target = first?.executionTarget
    DecisionFlowLayout(
        icon = if (destructive && !hostEscalation) Icons.Rounded.DeleteOutline else approvalKindSymbol(currentName, target, hostEscalation),
        accent = accent,
        modifier = Modifier.padding(vertical = InfinitySpacing.Small).testTag(UiTags.CHAT_APPROVAL_CARD),
    ) {
        ApprovalKindBand(
            toolName = currentName,
            where = first?.let { approvalKindWhere(it) },
            riskLabel = currentRisk,
            executionTarget = target,
            hostEscalation = hostEscalation,
            showIcon = false,
            riskColor = if (isExecuted) MaterialTheme.infinityDomainColors.warning else accent,
        )
        // 尺寸过渡仅包住正文，保证下方审批操作完整可见。
        Box(
            modifier = Modifier
                .then(if (rememberAnimationsEnabled()) Modifier.animateContentSize(InfinityMotion.contentSizeSpec()) else Modifier)
                .semantics(mergeDescendants = false) { stateDescription = statusLabel }
                .testTag(if (isExecuted) UiTags.CHAT_APPROVAL_EXECUTED else UiTags.CHAT_APPROVAL_REQUIRED),
        ) {
            if (first == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ApprovalCallTitle(toolName, pending = !isExecuted)
                    ApprovalReason(description)
                    ApprovalKindDetail(toolName)
                    approvalRiskLines(description, emptyList()).forEach { ApprovalRiskLine(it) }
                }
            } else {
                ApprovalCallBody(first, description, pending = !isExecuted)
            }
        }
        Spacer(Modifier.height(4.dp))
        if (isExecuted) {
            Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val actionApproveLabel = if (remainingCount == 0) {
                val isProductionLock = currentCall?.name == "production_update" &&
                    com.promenar.infinity.data.production.ProductionLockApprovalPlanner.isLockTarget(currentCall.executionTarget)
                val isComfyOverride = currentCall != null &&
                    isComfyFixedOverride(currentCall.name, currentCall.executionTarget)
                val isComfyMgmt = currentCall != null && isComfyManagementTool(currentCall.name)
                val knowledgeApprove = currentCall?.knowledgeAccess?.takeIf { it.allowed }?.let { access ->
                    stringResource(if (access.readWrite) Res.string.knowledge_access_approve_rw else Res.string.knowledge_access_approve_ro)
                }
                when {
                    currentCall?.preview?.hostEscalation == true -> "批准本次提权执行"
                    knowledgeApprove != null -> knowledgeApprove
                    currentCall?.name == "remote_mount_archive" -> stringResource(Res.string.remote_mount_approval_approve_archive)
                    currentCall?.name == "remote_mount_download" -> stringResource(Res.string.remote_mount_approval_approve_download)
                    isProductionLock -> stringResource(Res.string.production_lock_approval_approve_btn)
                    isComfyOverride -> stringResource(Res.string.comfy_override_approval_approve_btn)
                    isComfyMgmt -> stringResource(Res.string.comfy_management_approval_approve_btn)
                    destructive -> stringResource(Res.string.permanent_delete_approval_preview)
                    else -> null
                }
            } else null
            ApprovalActionBar(
                remainingCount = remainingCount,
                totalCount = calls.size,
                enabled = enabled,
                approveA11y = approveA11y,
                declineA11y = declineA11y,
                onApprove = onApprove,
                onDecline = onDecline,
                onApproveAll = onApproveAll?.takeIf { remainingCount > 0 },
                approveLabel = actionApproveLabel,
                timedGrantLabel = currentCall?.timedGrantLabel,
                onApproveTimed = onApproveTimed?.takeIf { currentCall?.timedGrantLabel != null },
                oneShotOnly = currentCall?.oneShotOnly == true,
                destructive = destructive,
            )
        }
        if (queuedCalls.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            ApprovalQueuedCallsSection(
                queuedCalls = queuedCalls,
                expanded = queueExpanded,
                onToggle = { queueExpanded = !queueExpanded },
            )
        }
    }
}

/** 排队中的后续待批调用区：默认收起为紧凑摘要（保持操作栏紧贴当前待批调用），需要逐条细查时再展开详情。 */
@Composable
private fun ApprovalQueuedCallsSection(
    queuedCalls: List<ApprovalDisplayCall>,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val animate = rememberAnimationsEnabled()
    val toggleLabel = stringResource(
        if (expanded) Res.string.chat_inline_approval_queue_collapse else Res.string.chat_inline_approval_queue_expand,
    )
    Column(Modifier.fillMaxWidth().testTag(UiTags.CHAT_APPROVAL_QUEUE_SECTION)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(Res.string.chat_approval_remaining, queuedCalls.size),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = toggleLabel,
                onClick = onToggle,
                variant = InfinityButtonVariant.Subtle,
                size = InfinityButtonSize.Compact,
                trailingIcon = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                modifier = Modifier.testTag(UiTags.CHAT_APPROVAL_QUEUE_TOGGLE),
            )
        }
        AnimatedVisibility(
            visible = !expanded,
            enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            DecisionDetail {
                queuedCalls.forEachIndexed { index, call ->
                    if (index > 0) DetailRule()
                    ApprovalQueuedSummaryRow(queuePosition = index + 2, call = call)
                }
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (animate) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                queuedCalls.forEach { call ->
                    DetailRule()
                    ApprovalKindBand(
                        toolName = call.name,
                        where = approvalKindWhere(call),
                        riskLabel = call.riskLabel,
                        executionTarget = call.executionTarget,
                        hostEscalation = call.preview?.hostEscalation == true,
                    )
                    ApprovalCallBody(call, "", pending = false)
                }
            }
        }
    }
}

@Composable
private fun ApprovalQueuedSummaryRow(
    queuePosition: Int,
    call: ApprovalDisplayCall,
) {
    val where = approvalCallWhere(call)
    val unknownTarget = stringResource(Res.string.chat_approval_execution_target_unknown)
    val template = call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyTemplate
    val comfyManagement = call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyManagement
    val comfyOverride = call.diffPreview as? com.promenar.infinity.ui.chat.diff.ApprovalDiffPreview.ComfyFixedOverride
    val title = template?.templateName
        ?: comfyManagement?.title
        ?: comfyOverride?.preflight?.workflowName
        ?: approvalToolTitle(call.name)
    val displayWhere = where?.takeIf { it.isNotBlank() && it != call.name && it != title && it != unknownTarget }
    val showHighRiskIcon = call.highRisk ||
        call.preview?.action == ApprovalPreview.Action.DELETE ||
        call.preview?.scriptAllowsNetwork == true

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = queuePosition.toString().padStart(2, '0'),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (displayWhere != null) {
                        Text(
                            text = displayWhere,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = InfinityMetaSeparator,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    // 原始工具 ID 独立成节点渲染，确保语义查找与视觉截断互不干扰。
                    Text(
                        text = call.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showHighRiskIcon) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = stringResource(Res.string.chat_inline_approval_queue_high_risk_cd),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (call.riskLabel.isNotBlank()) ApprovalTag(call.riskLabel)
            }
        }
    }
}

/**
 * 拒绝与批准靠右并排，批准是卡片里唯一的主操作。有“全部批准”或“10 分钟内同类免审批”时，
 * 批准变为分体按钮：主体批准当前调用，右侧相连的箭头段打开其余批准方式菜单，不另占行。
 * 按钮文字始终单行；窄屏或大字号下并排放不下时整组竖排，批准在上。
 */
@Composable
internal fun ApprovalActionBar(
    remainingCount: Int,
    totalCount: Int,
    enabled: Boolean,
    approveA11y: String,
    declineA11y: String,
    onApprove: () -> Unit,
    onDecline: () -> Unit,
    onApproveAll: (() -> Unit)?,
    approveLabel: String? = null,
    timedGrantLabel: String? = null,
    onApproveTimed: (() -> Unit)? = null,
    initialMenuExpanded: Boolean = false,
    /** 每次都需批准的调用：保留分体按钮，菜单只有“仅批准这一次”与不提供限时免审批的说明。 */
    oneShotOnly: Boolean = false,
    destructive: Boolean = false,
) {
    val haptics = LocalInfinityHaptics.current
    val confirm: (() -> Unit) -> () -> Unit = { action -> { haptics.perform(InfinityHapticEvent.CONFIRM); action() } }
    val timed = onApproveTimed?.takeIf { timedGrantLabel != null && !oneShotOnly }
    val hasMore = onApproveAll != null || timed != null || oneShotOnly
    InfinityPillRow(Modifier.fillMaxWidth().padding(top = 4.dp), spacing = 8.dp, stackedSpacing = 8.dp) {
        InfinityPillButton(
            text = stringResource(if (remainingCount > 0) Res.string.chat_inline_approval_reject_current else Res.string.chat_inline_approval_reject),
            onClick = { haptics.perform(InfinityHapticEvent.REJECT); onDecline() },
            compact = !hasMore,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = declineA11y }.testTag(UiTags.CHAT_APPROVAL_DECLINE),
        )
        val approveText = approveLabel ?: stringResource(if (remainingCount > 0) Res.string.chat_inline_approval_approve_current else Res.string.chat_inline_approval_approve)
        val approveModifier = Modifier.semantics { contentDescription = approveA11y }.testTag(UiTags.CHAT_APPROVAL_APPROVE)
        if (!hasMore) {
            InfinityPillButton(
                text = approveText,
                onClick = confirm(onApprove),
                tone = if (destructive) InfinityPillTone.DESTRUCTIVE else InfinityPillTone.PRIMARY,
                compact = true,
                enabled = enabled,
                modifier = approveModifier,
            )
        } else {
            var menuExpanded by remember { mutableStateOf(initialMenuExpanded) }
            val approveVariant = if (destructive) InfinityButtonVariant.Destructive else InfinityButtonVariant.Primary
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                InfinityButtonSurface(
                    onClick = confirm(onApprove),
                    variant = approveVariant,
                    enabled = enabled,
                    shape = textActionShape(compact = false, leading = true),
                    modifier = approveModifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                ) { tint ->
                    Text(
                        approveText,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val moreA11y = stringResource(Res.string.chat_approval_more_options_cd)
                Box {
                    InfinityButtonSurface(
                        onClick = { haptics.perform(InfinityHapticEvent.SELECTION); menuExpanded = true },
                        variant = approveVariant,
                        enabled = enabled,
                        shape = textActionShape(compact = false, trailing = true),
                        modifier = Modifier.width(48.dp).fillMaxHeight().semantics { contentDescription = moreA11y }.testTag(UiTags.CHAT_APPROVAL_MORE),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) { tint ->
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                    }
                    InfinityDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }, minWidth = 240.dp) {
                        ApprovalMoreMenuItems(
                            totalCount = totalCount,
                            timedGrantLabel = timedGrantLabel,
                            onApproveAll = onApproveAll?.let { handler -> { menuExpanded = false; confirm(handler)() } },
                            onApproveTimed = timed?.let { handler -> { menuExpanded = false; confirm(handler)() } },
                            onApproveOnce = if (oneShotOnly) { { menuExpanded = false; confirm(onApprove)() } } else null,
                        )
                    }
                }
            }
        }
    }
}

/** 分体批准按钮的菜单项；截图预览以静态浮层渲染同一内容。 */
@Composable
internal fun ColumnScope.ApprovalMoreMenuItems(
    totalCount: Int,
    timedGrantLabel: String?,
    onApproveAll: (() -> Unit)?,
    onApproveTimed: (() -> Unit)?,
    onApproveOnce: (() -> Unit)? = null,
) {
    onApproveOnce?.let { handler ->
        InfinityMenuItem(
            text = {
                Text(
                    stringResource(Res.string.agent_config_approve_once),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Done, contentDescription = null) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            haptic = null,
            onClick = handler,
            modifier = Modifier.testTag(UiTags.CHAT_APPROVAL_APPROVE_ONCE),
        )
    }
    onApproveAll?.let { handler ->
        InfinityMenuItem(
            text = { Text(stringResource(Res.string.chat_approval_approve_all, totalCount), style = MaterialTheme.typography.labelLarge, maxLines = 2) },
            leadingIcon = { Icon(Icons.Rounded.DoneAll, contentDescription = null) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            haptic = null,
            onClick = handler,
            modifier = Modifier.testTag(UiTags.CHAT_APPROVAL_APPROVE_ALL),
        )
    }
    if (timedGrantLabel != null && onApproveTimed != null) {
        InfinityMenuItem(
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(Res.string.chat_approval_approve_timed), style = MaterialTheme.typography.labelLarge, maxLines = 2)
                    Text(
                        stringResource(Res.string.chat_approval_approve_timed_hint, timedGrantLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            },
            leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            haptic = null,
            onClick = onApproveTimed,
            modifier = Modifier.testTag(UiTags.CHAT_APPROVAL_APPROVE_TIMED),
        )
    }
}
