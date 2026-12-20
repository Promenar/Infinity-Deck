package com.promenar.infinity.ui.production

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.formatPlatformAbbrevDateTime
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.production.*
import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_candidates_channel
import com.promenar.infinity.resources.p2_change_approve_all
import com.promenar.infinity.resources.p2_change_badge_new
import com.promenar.infinity.resources.p2_change_badge_old
import com.promenar.infinity.resources.p2_change_handled_count
import com.promenar.infinity.resources.p2_change_item_count
import com.promenar.infinity.resources.p2_change_no_note
import com.promenar.infinity.resources.p2_change_pending_count
import com.promenar.infinity.resources.p2_change_request
import com.promenar.infinity.resources.p2_change_source_agent
import com.promenar.infinity.resources.p2_change_source_user
import com.promenar.infinity.resources.p2_default_channel
import com.promenar.infinity.resources.p2_dubbed
import com.promenar.infinity.resources.p2_empty_queue
import com.promenar.infinity.resources.p2_experimental_strip
import com.promenar.infinity.resources.p2_filter_all
import com.promenar.infinity.resources.p2_filter_locked
import com.promenar.infinity.resources.p2_filter_redo
import com.promenar.infinity.resources.p2_filter_review
import com.promenar.infinity.resources.p2_filter_todo
import com.promenar.infinity.resources.p2_lock_then_output
import com.promenar.infinity.resources.p2_media_counts
import com.promenar.infinity.resources.p2_media_models
import com.promenar.infinity.resources.p2_native
import com.promenar.infinity.resources.p2_no_output
import com.promenar.infinity.resources.p2_no_shots_split
import com.promenar.infinity.resources.p2_none
import com.promenar.infinity.resources.p2_optional_stage_animatic_hint
import com.promenar.infinity.resources.p2_optional_stage_post_hint
import com.promenar.infinity.resources.p2_progress_series_episodes
import com.promenar.infinity.resources.p2_progress_shots_locked
import com.promenar.infinity.resources.p2_progress_shots_redo
import com.promenar.infinity.resources.p2_progress_shots_review
import com.promenar.infinity.resources.p2_project_progress
import com.promenar.infinity.resources.p2_queue_unavailable
import com.promenar.infinity.resources.p2_recent
import com.promenar.infinity.resources.p2_scene_shots_duration
import com.promenar.infinity.resources.p2_scenes
import com.promenar.infinity.resources.p2_season
import com.promenar.infinity.resources.p2_series_progress
import com.promenar.infinity.resources.p2_skip
import com.promenar.infinity.resources.p2_stage_animatic
import com.promenar.infinity.resources.p2_stage_animatic_optional
import com.promenar.infinity.resources.p2_stage_assets
import com.promenar.infinity.resources.p2_stage_count_pending
import com.promenar.infinity.resources.p2_stage_count_redo
import com.promenar.infinity.resources.p2_stage_cuts
import com.promenar.infinity.resources.p2_stage_episodes
import com.promenar.infinity.resources.p2_stage_no_cuts
import com.promenar.infinity.resources.p2_stage_no_visual_assets
import com.promenar.infinity.resources.p2_stage_pending_fill
import com.promenar.infinity.resources.p2_stage_post_process_optional
import com.promenar.infinity.resources.p2_stage_post_process_optional_review
import com.promenar.infinity.resources.p2_stage_scenes
import com.promenar.infinity.resources.p2_stage_scenes_pending
import com.promenar.infinity.resources.p2_stage_shots
import com.promenar.infinity.resources.p2_stage_shots_compact
import com.promenar.infinity.resources.p2_stage_sound
import com.promenar.infinity.resources.p2_stage_sound_summary
import com.promenar.infinity.resources.p2_stage_unlock_after_board
import com.promenar.infinity.resources.p2_task_kind_image
import com.promenar.infinity.resources.p2_task_kind_music
import com.promenar.infinity.resources.p2_task_kind_speech
import com.promenar.infinity.resources.p2_task_kind_video
import com.promenar.infinity.resources.p2_tasks
import com.promenar.infinity.resources.p2_tasks_active
import com.promenar.infinity.resources.p2_track_environment
import com.promenar.infinity.resources.p2_track_music
import com.promenar.infinity.resources.p2_workflow_section
import com.promenar.infinity.resources.p2_workflow_storyboard_summary
import com.promenar.infinity.resources.p3_cut_version
import com.promenar.infinity.resources.p3_previs_badge
import com.promenar.infinity.resources.p3_previs_clay
import com.promenar.infinity.resources.p3_previs_overview_subtitle
import com.promenar.infinity.resources.production_cost_failed
import com.promenar.infinity.resources.production_cost_generated
import com.promenar.infinity.resources.production_cost_none
import com.promenar.infinity.resources.production_cost_section
import com.promenar.infinity.resources.production_cost_times
import com.promenar.infinity.resources.production_cost_unit
import com.promenar.infinity.resources.production_lock_diff_cleared
import com.promenar.infinity.resources.production_lock_diff_old_empty
import com.promenar.infinity.resources.production_panel_episode_count
import com.promenar.infinity.resources.production_panel_no_script
import com.promenar.infinity.resources.production_panel_no_shots
import com.promenar.infinity.resources.production_panel_scene_number
import com.promenar.infinity.resources.production_panel_shot_generating
import com.promenar.infinity.resources.production_panel_shot_review
import com.promenar.infinity.resources.production_panel_stage_not_started
import com.promenar.infinity.resources.production_review_approved
import com.promenar.infinity.resources.production_review_pending
import com.promenar.infinity.resources.production_review_round
import com.promenar.infinity.resources.production_review_round_items
import com.promenar.infinity.resources.production_review_rounds
import com.promenar.infinity.resources.production_task_cancel
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

// ---------- 总览 ----------

@Composable
internal fun ProductionManagementTab(
    production: Production, tasks: List<MediaTask>, busy: Boolean, services: ProductionPanelServices,
    onScene: (String) -> Unit, onAsset: (String) -> Unit,
    onRun: (ProductionUserAction) -> Unit, onSubmit: suspend (ProductionUserAction) -> String?, onCancelTask: (String) -> Unit,
    channels: List<MediaChannel> = emptyList(),
    costStats: ProductionCostStats = productionCostStats(production, tasks),
    onShot: (String, String) -> Unit = { _, _ -> },
    onOpenTab: (ProductionTab) -> Unit = {},
    onOpenAssets: (AssetKind?) -> Unit = {},
    onOpenPrevis: () -> Unit = { onOpenTab(ProductionTab.CUT) },
) {
    val pendingChanges = production.pendingChangeRequests()
    val active = tasks.overviewQueueTasks(services.pendingRegistrations)
    val recent = tasks.recentQueueTasks(services.pendingRegistrations)
    val progress = production.progressItems()
    val now = rememberProductionNow(progress.any { it is ProgressItem.Run })
    val stats = remember(production) { production.shotStats() }
    val supportsVideoEditing = LocalPlatformCapabilities.current.supportsVideoEditingFfmpeg
    val displayStages = remember(production, supportsVideoEditing) {
        val visible = production.visibleStages()
        if (supportsVideoEditing) visible
        else visible.filter { it.stage != ProductionStage.ANIMATIC && it.stage != ProductionStage.EDIT }
    }
    LazyColumn(contentPadding = ProductionPagePadding, verticalArrangement = Arrangement.spacedBy(ProductionSectionGap)) {
        if (stats.total > 0) item("top-progress") {
            OverviewTopProgressCard(
                production = production,
                stats = stats,
                onClick = {
                    val targetTab = if (stats.review > 0 || stats.redo > 0 || stats.locked > 0) ProductionTab.OUTPUT else ProductionTab.STORYBOARD
                    onOpenTab(targetTab)
                },
            )
        }
        if (pendingChanges.isNotEmpty()) item("changes") {
            val unapprovedIds = pendingChanges.filter { production.verdictOf(ReviewTarget.change(it.id))?.kind != ReviewKind.APPROVE }.map { it.id }
            val headerCounts = production.changeRequestHeaderCounts(pendingChanges)
            val sectionTitle = stringResource(Res.string.p2_change_request)
            val titleSegments = listOfNotNull(
                sectionTitle,
                headerCounts.unhandled.takeIf { it > 0 }?.let { stringResource(Res.string.p2_change_pending_count, it) },
                headerCounts.handled.takeIf { it > 0 }?.let { stringResource(Res.string.p2_change_handled_count, it) },
            )
            ProductionSection(
                title = sectionTitle,
                titleSegments = titleSegments,
                titleAction = if (unapprovedIds.size >= 2) {
                    {
                        InfinityPillButton(
                            text = stringResource(Res.string.p2_change_approve_all),
                            onClick = { onRun(ProductionUserAction.ApproveChangeRequests(unapprovedIds)) },
                            tone = InfinityPillTone.PRIMARY,
                            icon = Icons.Rounded.DoneAll,
                            enabled = !busy,
                            compact = true,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    }
                } else null,
            ) {
                pendingChanges.forEachIndexed { index, request ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                        )
                    }
                    ChangeRequestRow(request, production, busy, onRun, onSubmit)
                }
            }
        }
        item("stages") {
            ProductionSection(stringResource(Res.string.p2_workflow_section)) {
                displayStages.forEach { stage ->
                    WorkflowStageRow(
                        stage = stage,
                        production = production,
                        busy = busy,
                        onNavigate = {
                            if (stage.stage == ProductionStage.VISUAL_DEV) {
                                val firstVisualKind = production.visualAssets().firstOrNull()?.kind ?: AssetKind.CHARACTER
                                onOpenAssets(firstVisualKind)
                            } else if (stage.stage == ProductionStage.SOUND) {
                                onOpenAssets(AssetKind.SOUND)
                            } else {
                                onOpenTab(workflowStageTarget(stage.stage))
                            }
                        },
                        onToggleSkipAnimatic = { skipped ->
                            onRun(ProductionUserAction.SetStage(ProductionStage.ANIMATIC, if (skipped) StageStatus.SKIPPED else StageStatus.NOT_STARTED))
                        },
                        onToggleSkipPostProcess = { skipped ->
                            val targetStatus = if (skipped) StageStatus.SKIPPED else if (production.hasDerivedTakes()) StageStatus.IN_PROGRESS else StageStatus.NOT_STARTED
                            onRun(ProductionUserAction.SetStage(ProductionStage.POST_PROCESS, targetStatus))
                        },
                        onOpenPrevis = onOpenPrevis,
                    )
                }
            }
        }
        item("tasks") {
            ProductionSection(stringResource(Res.string.p2_tasks), trailing = stringResource(Res.string.p2_tasks_active, active.count { it.isActiveTask() } + progress.size)) {
                if (services.queue == null || services.projectSourcePrefix == null) ProductionMutedRow(stringResource(Res.string.p2_queue_unavailable))
                else if (active.isEmpty() && progress.isEmpty()) ProductionMutedRow(stringResource(Res.string.p2_empty_queue))
                progress.forEach { ProductionProgressRow(it, production, now, busy, onRun, onShot) }
                active.forEach { ProductionTaskRow(it, services, busy, onCancelTask, production.taskTitleSegments(it.request.sourceRef), channels) }
            }
        }
        if (recent.isNotEmpty()) item("recent") {
            ProductionSection(stringResource(Res.string.p2_recent)) {
                recent.forEach { ProductionTaskRow(it, services, busy, onCancelTask, production.taskTitleSegments(it.request.sourceRef), channels) }
            }
        }
        item("cost") { ProductionCostSection(production, costStats, onShot, onAsset) }
        if (production.unregisteredFiles.isNotEmpty()) item("unregistered") { ProductionUnregisteredSection(production) }
        if (production.reviewRounds.isNotEmpty()) item("rounds") { ProductionReviewRounds(production.reviewRounds) }
        if (production.showEpisodeNumbers()) {
            production.seasons.filter { it.episodes.isNotEmpty() }.forEach { season ->
                item("season-${season.id}") {
                    ProductionSection(season.title ?: stringResource(Res.string.p2_season, season.number)) {
                        season.episodes.forEach { episode -> EpisodeProgressRow(episode) { onScene(episode.id) } }
                    }
                }
            }
        }
        item("models") {
            ProductionSection(null) {
                val counts = MediaGroup.entries.associateWith { group -> channels.count { it.group == group } }
                val audioCount = counts.getValue(MediaGroup.SPEECH) + counts.getValue(MediaGroup.MUSIC)
                ProductionRow(
                    stringResource(Res.string.p2_media_models),
                    icon = Icons.Rounded.Hub,
                    value = if (channels.isEmpty()) null else stringResource(Res.string.p2_media_counts, counts.getValue(MediaGroup.IMAGE), counts.getValue(MediaGroup.VIDEO), audioCount),
                    enabled = services.onOpenMediaModels != null,
                    onClick = services.onOpenMediaModels ?: {},
                )
            }
        }
    }
}

/** 剧本阶段汇总分类：没有挂接任何剧本文档（且未锁定）的集数不视为待审。 */
internal enum class ScriptStageKind {
    NOT_STARTED,
    SINGLE_EPISODE,
    ALL_APPROVED,
    PARTIAL_SCRIPTED_APPROVED,
    PENDING,
}

internal data class ScriptStageSummary(
    val kind: ScriptStageKind,
    val locked: Int,
    val scriptedEpisodes: Int,
    val totalEpisodes: Int,
)

internal fun Production.scriptStageSummary(): ScriptStageSummary {
    val episodes = episodes()
    val scripted = episodes.filter { !it.scriptPath.isNullOrBlank() || it.scriptLocked }
    val locked = scripted.count { it.scriptLocked }
    val kind = when {
        scripted.isEmpty() -> ScriptStageKind.NOT_STARTED
        episodes.size == 1 -> ScriptStageKind.SINGLE_EPISODE
        locked == scripted.size && scripted.size == episodes.size -> ScriptStageKind.ALL_APPROVED
        locked == scripted.size -> ScriptStageKind.PARTIAL_SCRIPTED_APPROVED
        else -> ScriptStageKind.PENDING
    }
    return ScriptStageSummary(kind = kind, locked = locked, scriptedEpisodes = scripted.size, totalEpisodes = episodes.size)
}

/** 分镜阶段汇总分类：没有拆出任何镜头的空场不视为待审，锁定/待审统计仅针对已有镜头的场。 */
internal enum class StoryboardStageKind {
    NOT_STARTED,
    ALL_APPROVED,
    PENDING,
}

internal data class StoryboardStageSummary(
    val kind: StoryboardStageKind,
    val totalScenes: Int,
    val scenesWithShots: Int,
    val lockedScenes: Int,
    val pendingScenes: Int,
)

internal fun Production.storyboardStageSummary(): StoryboardStageSummary {
    val scenes = episodes().flatMap { it.scenes }
    val withShots = scenes.filter { it.shots.isNotEmpty() }
    val locked = withShots.count { it.storyboardLocked }
    val pending = withShots.size - locked
    val kind = when {
        withShots.isEmpty() -> StoryboardStageKind.NOT_STARTED
        pending == 0 -> StoryboardStageKind.ALL_APPROVED
        else -> StoryboardStageKind.PENDING
    }
    return StoryboardStageSummary(
        kind = kind,
        totalScenes = scenes.size,
        scenesWithShots = withShots.size,
        lockedScenes = locked,
        pendingScenes = pending,
    )
}

/** 总览变更请求分组的未处理与已处理计数，用于区分待审条数与本轮已批未发条数。 */
internal data class ChangeRequestHeaderCounts(
    val unhandled: Int,
    val handled: Int,
)

internal fun Production.changeRequestHeaderCounts(
    pendingChanges: List<ShotChangeRequest> = pendingChangeRequests(),
): ChangeRequestHeaderCounts {
    val unhandled = pendingChanges.count { verdictOf(ReviewTarget.change(it.id)) == null }
    return ChangeRequestHeaderCounts(unhandled = unhandled, handled = pendingChanges.size - unhandled)
}

/** 是否存在尚未给出审批结论的内容变更请求，用于驱动总览页签的待审提示点。 */
internal fun Production.hasUnhandledChangeRequests(): Boolean = changeRequestHeaderCounts().unhandled > 0

/** 分镜预演处于跳过或未开始（尚无预演镜头）时展示简洁可选说明。 */
internal fun useAnimaticOptionalHint(skipped: Boolean, totalShots: Int, previewedShots: Int): Boolean =
    skipped || totalShots <= 0 || previewedShots <= 0

/** 后处理处于跳过或未开始（尚无派生镜头）时展示简洁可选说明。 */
internal fun usePostProcessOptionalHint(skipped: Boolean, derivedShots: Int): Boolean =
    skipped || derivedShots <= 0

/** 总览置顶紧凑项目进度摘要卡：单集显示全片定稿进度，多集显示全剧汇总进度与待审/重做摘要。 */
@Composable
private fun OverviewTopProgressCard(
    production: Production,
    stats: ShotStats,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isSeries = production.showEpisodeNumbers()
    val label = stringResource(if (isSeries) Res.string.p2_series_progress else Res.string.p2_project_progress)
    val summary = stringResource(Res.string.p2_progress_shots_locked, stats.locked, stats.total)
    val detailSegments = if (isSeries) {
        buildList {
            val episodeCount = production.episodes().size
            if (episodeCount > 0) add(stringResource(Res.string.p2_progress_series_episodes, episodeCount))
            if (stats.review > 0) add(stringResource(Res.string.p2_progress_shots_review, stats.review))
            if (stats.redo > 0) add(stringResource(Res.string.p2_progress_shots_redo, stats.redo))
        }
    } else emptyList()
    BettboxListGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            ProductionProgressBar(stats.progress)
            if (detailSegments.isNotEmpty()) {
                InfinityMetaLine(
                    segments = detailSegments,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun ChangeRequestRow(
    request: ShotChangeRequest,
    production: Production,
    busy: Boolean,
    onRun: (ProductionUserAction) -> Unit,
    onSubmit: suspend (ProductionUserAction) -> String?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val target = ReviewTarget.change(request.id)
    val shot = production.findShot(request.episodeId, request.shotCode)?.shot
    val shotTitle = shot?.title?.takeIf(String::isNotBlank)
    val codeSegments = listOfNotNull(
        request.episodeId.takeIf { production.showEpisodeNumbers() },
        request.shotCode,
    )
    val sourceText = stringResource(if (request.source == ChangeSource.AGENT) Res.string.p2_change_source_agent else Res.string.p2_change_source_user)
    val countText = stringResource(Res.string.p2_change_item_count, request.changes.size)
    val noNoteText = stringResource(Res.string.p2_change_no_note)
    val metaSegments = buildList {
        add(sourceText)
        add(countText)
        if (request.note.isNullOrBlank()) add(noNoteText)
    }
    val formatStrings = rememberChangeRequestFormatStrings()
    val diffLines = formatShotChangeRequestDiffs(production, request.changes, formatStrings)
    val chip = production.reviewChipSpec(target)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                InfinityMetaLine(
                    segments = codeSegments,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.primary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                chip?.let { ProductionStatusChip(it.text, it.tone) }
            }
            if (shotTitle != null) {
                Text(
                    text = shotTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityMetaLine(
                segments = metaSegments,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
            )
        }

        request.note?.takeIf(String::isNotBlank)?.let { reason ->
            Surface(
                shape = InfinityShapeTokens.Chip,
                color = domain.infoContainer.copy(alpha = 0.42f),
                border = BorderStroke(0.5.dp, domain.onInfoContainer.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = domain.onInfoContainer,
                        modifier = Modifier.padding(top = 2.dp).size(15.dp),
                    )
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall.forReading(),
                        color = scheme.onSurface,
                    )
                }
            }
        }

        if (diffLines.isNotEmpty()) {
            Surface(
                shape = InfinityShapeTokens.Medium,
                color = scheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    diffLines.forEachIndexed { index, line ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = scheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                        ChangeRequestDiffRow(line)
                    }
                }
            }
        }

        ProductionReviewNotes(production, target)
        ProductionReviewActions(production, target, listOf(request.shotCode, stringResource(Res.string.p2_change_request)), busy, onRun, onSubmit)
    }
}

@Composable
private fun ChangeRequestDiffRow(line: ChangeRequestDiffLine) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val emptyOld = stringResource(Res.string.production_lock_diff_old_empty)
    val clearedNew = stringResource(Res.string.production_lock_diff_cleared)

    fun inlineDiffText(): AnnotatedString = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = scheme.onSurfaceVariant,
                textDecoration = if (line.oldText != null) TextDecoration.LineThrough else TextDecoration.None,
            ),
        ) {
            append(line.oldText ?: emptyOld)
        }
        append("  →  ")
        withStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.Medium)) {
            append(line.newText ?: clearedNew)
        }
    }

    @Composable
    fun DiffLabel(modifier: Modifier = Modifier) {
        val labelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
        val segments = line.labelSegments
        if (segments != null) {
            InfinityMetaLine(segments = segments, style = labelStyle, color = scheme.onSurfaceVariant, modifier = modifier)
        } else {
            Text(text = line.label, style = labelStyle, color = scheme.onSurfaceVariant, modifier = modifier)
        }
    }

    when {
        line.stacked -> Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DiffLabel()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Surface(shape = InfinityShapeTokens.XSmall, color = scheme.surfaceContainerHighest) {
                    Text(
                        text = stringResource(Res.string.p2_change_badge_old),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = line.oldText ?: emptyOld,
                    style = MaterialTheme.typography.bodySmall.forReading(),
                    color = scheme.onSurfaceVariant,
                    textDecoration = if (line.oldText != null) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Surface(shape = InfinityShapeTokens.XSmall, color = domain.infoContainer.copy(alpha = 0.72f)) {
                    Text(
                        text = stringResource(Res.string.p2_change_badge_new),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = domain.onInfoContainer,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = line.newText ?: clearedNew,
                    style = MaterialTheme.typography.bodySmall.forReading(),
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        line.headerAbove -> Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DiffLabel()
            Text(
                text = inlineDiffText(),
                style = MaterialTheme.typography.bodySmall.forReading(),
            )
        }
        else -> Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = line.label,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(0.24f),
            )
            Text(
                text = inlineDiffText(),
                style = MaterialTheme.typography.bodySmall.forReading(),
                modifier = Modifier.weight(0.76f),
            )
        }
    }
}

@Composable
private fun WorkflowStageRow(
    stage: StageState,
    production: Production,
    busy: Boolean,
    onNavigate: () -> Unit,
    onToggleSkipAnimatic: (Boolean) -> Unit,
    onToggleSkipPostProcess: (Boolean) -> Unit = {},
    onOpenPrevis: () -> Unit = onNavigate,
) {
    val episodes = production.episodes()
    val stats = production.shotStats()
    when (stage.stage) {
        ProductionStage.ANIMATIC -> {
            val previsEpisodes = episodes.filter { !it.previsPath.isNullOrBlank() }
            if (previsEpisodes.isNotEmpty()) {
                val previsShotCount = previsEpisodes.sumOf { ep -> ep.scenes.sumOf { sc -> sc.shots.size } }
                val totalCount = stats.total.coerceAtLeast(previsShotCount)
                ProductionRow(
                    title = stage.stage.label(),
                    icon = stage.stage.icon(),
                    subtitleSegments = listOf(
                        stringResource(Res.string.p3_previs_overview_subtitle, previsShotCount, totalCount),
                        stringResource(Res.string.p3_previs_clay),
                    ),
                    chip = ProductionChipSpec(stringResource(Res.string.p3_previs_badge), ProductionTone.INFO),
                    enabled = !busy,
                    onClick = onOpenPrevis,
                )
            } else {
                val done = production.shotLocations().count { it.shot.previewPath != null }
                val skipped = stage.status == StageStatus.SKIPPED
                val subtitle = when {
                    skipped -> stage.status.label()
                    useAnimaticOptionalHint(skipped, stats.total, done) -> stringResource(Res.string.p2_optional_stage_animatic_hint)
                    else -> stringResource(Res.string.p2_stage_animatic_optional, done, stats.total)
                }
                ProductionRow(
                    title = stage.stage.label(),
                    icon = stage.stage.icon(),
                    subtitle = subtitle,
                    chevron = false,
                    enabled = !busy,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(Res.string.p2_skip), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                            InfinitySwitch(
                                checked = skipped,
                                onCheckedChange = { next -> onToggleSkipAnimatic(next) },
                                enabled = !busy,
                            )
                        }
                    },
                    onClick = {
                        if (skipped) onToggleSkipAnimatic(false) else onOpenPrevis()
                    },
                )
            }
        }
        ProductionStage.SCRIPT -> {
            val summary = production.scriptStageSummary()
            val subtitle = when {
                episodes.isEmpty() -> stringResource(Res.string.production_panel_no_script)
                episodes.size == 1 -> episodes.single().scriptPath?.substringAfterLast('/') ?: stringResource(Res.string.production_panel_no_script)
                else -> pluralStringResource(Res.plurals.production_panel_episode_count, episodes.size, episodes.size)
            }
            val chip = when (summary.kind) {
                ScriptStageKind.NOT_STARTED -> ProductionChipSpec(stringResource(Res.string.production_panel_stage_not_started), ProductionTone.NEUTRAL)
                ScriptStageKind.SINGLE_EPISODE -> episodes.single().let { ep ->
                    production.reviewChipSpec(ReviewTarget.script(ep.id), settled = ep.scriptLocked)
                        ?: ProductionChipSpec(stringResource(Res.string.production_review_pending), ProductionTone.WARNING)
                }
                ScriptStageKind.ALL_APPROVED -> ProductionChipSpec(stringResource(Res.string.production_review_approved), ProductionTone.SUCCESS)
                ScriptStageKind.PARTIAL_SCRIPTED_APPROVED -> ProductionChipSpec(stringResource(Res.string.p2_stage_episodes, summary.locked, summary.totalEpisodes), ProductionTone.INFO)
                ScriptStageKind.PENDING -> ProductionChipSpec(stringResource(Res.string.p2_stage_episodes, summary.locked, summary.scriptedEpisodes), ProductionTone.WARNING)
            }
            ProductionRow(title = stage.stage.label(), icon = stage.stage.icon(), subtitle = subtitle, chip = chip, enabled = !busy, onClick = onNavigate)
        }
        ProductionStage.VISUAL_DEV -> {
            val visual = production.visualAssets()
            val breakdown = listOf(AssetKind.CHARACTER, AssetKind.LOCATION, AssetKind.PROP, AssetKind.STYLE).mapNotNull { kind ->
                visual.count { it.kind == kind }.takeIf { it > 0 }?.let { "${kind.label()} $it" }
            }.joinToString(" · ") // wrap-check: allow 资产各品类统计摘要，受单行省略限制
            val done = visual.count { it.status == AssetStatus.LOCKED }
            val review = visual.count { it.status == AssetStatus.REVIEW }
            val redo = visual.count { it.status == AssetStatus.REDO }
            val chip = when {
                visual.isEmpty() -> ProductionChipSpec(stringResource(Res.string.production_panel_stage_not_started), ProductionTone.NEUTRAL)
                done == visual.size -> ProductionChipSpec(stringResource(Res.string.p2_stage_assets, done, visual.size), ProductionTone.SUCCESS)
                redo > 0 -> ProductionChipSpec(stringResource(Res.string.p2_stage_count_redo, done, visual.size, redo), ProductionTone.ERROR)
                review > 0 -> ProductionChipSpec(stringResource(Res.string.p2_stage_count_pending, done, visual.size, review), ProductionTone.WARNING)
                else -> ProductionChipSpec(stringResource(Res.string.p2_stage_assets, done, visual.size), ProductionTone.INFO)
            }
            ProductionRow(
                title = stage.stage.label(),
                icon = stage.stage.icon(),
                subtitle = breakdown.ifBlank { stringResource(Res.string.p2_stage_no_visual_assets) },
                chip = chip,
                enabled = !busy,
                onClick = onNavigate,
            )
        }
        ProductionStage.STORYBOARD -> {
            val summary = production.storyboardStageSummary()
            val totalSeconds = formatShotSeconds(production.shotLocations().sumOf { it.shot.durationSeconds })
            val subtitle = when {
                summary.totalScenes == 0 -> stringResource(Res.string.production_panel_no_shots)
                summary.scenesWithShots == 0 -> null
                else -> stringResource(Res.string.p2_workflow_storyboard_summary, summary.totalScenes, stats.total, totalSeconds)
            }
            val subtitleSegments = if (summary.totalScenes > 0 && summary.scenesWithShots == 0) {
                listOf("${stringResource(Res.string.p2_scenes)} ${summary.totalScenes}", stringResource(Res.string.p2_no_shots_split))
            } else null
            val chip = when (summary.kind) {
                StoryboardStageKind.NOT_STARTED -> ProductionChipSpec(stringResource(Res.string.production_panel_stage_not_started), ProductionTone.NEUTRAL)
                StoryboardStageKind.ALL_APPROVED -> ProductionChipSpec(stringResource(Res.string.p2_stage_scenes, summary.lockedScenes, summary.scenesWithShots), ProductionTone.SUCCESS)
                StoryboardStageKind.PENDING -> ProductionChipSpec(stringResource(Res.string.p2_stage_scenes_pending, summary.pendingScenes), ProductionTone.WARNING)
            }
            ProductionRow(
                title = stage.stage.label(),
                icon = stage.stage.icon(),
                subtitle = subtitle,
                subtitleSegments = subtitleSegments,
                chip = chip,
                enabled = !busy,
                onClick = onNavigate,
            )
        }
        ProductionStage.GENERATION -> {
            val scenes = episodes.flatMap { it.scenes }
            val unlockedAll = !production.experimental && stats.total > 0 && scenes.isNotEmpty() && scenes.none { it.storyboardLocked } && stats.review == 0 && stats.locked == 0 && stats.generating == 0
            val subtitle = when {
                unlockedAll -> stringResource(Res.string.p2_stage_unlock_after_board)
                stats.generating > 0 -> stringResource(Res.string.p2_tasks_active, stats.generating)
                stats.total > 0 -> stringResource(Res.string.p2_stage_shots, stats.locked, stats.total)
                else -> stringResource(Res.string.production_panel_no_shots)
            }
            val chip = when {
                stats.total == 0 -> ProductionChipSpec(stringResource(Res.string.production_panel_stage_not_started), ProductionTone.NEUTRAL)
                stats.locked == stats.total -> ProductionChipSpec(stringResource(Res.string.production_review_approved), ProductionTone.SUCCESS)
                stats.redo > 0 -> ProductionChipSpec(stringResource(Res.string.p2_stage_count_redo, stats.locked, stats.total, stats.redo), ProductionTone.ERROR)
                stats.review > 0 -> ProductionChipSpec(stringResource(Res.string.p2_stage_count_pending, stats.locked, stats.total, stats.review), ProductionTone.WARNING)
                stats.generating > 0 -> ProductionChipSpec(stringResource(Res.string.production_panel_shot_generating), ProductionTone.INFO)
                else -> ProductionChipSpec(stringResource(Res.string.p2_stage_shots_compact, stats.locked, stats.total), ProductionTone.NEUTRAL)
            }
            ProductionRow(title = stage.stage.label(), icon = stage.stage.icon(), subtitle = subtitle, chip = chip, enabled = !busy, onClick = onNavigate)
        }
        ProductionStage.POST_PROCESS -> {
            val postStats = production.postProcessStats()
            val skipped = stage.status == StageStatus.SKIPPED && !production.hasDerivedTakes()
            val subtitle = when {
                skipped -> stage.status.label()
                usePostProcessOptionalHint(skipped, postStats.derived) -> stringResource(Res.string.p2_optional_stage_post_hint)
                postStats.review > 0 -> stringResource(Res.string.p2_stage_post_process_optional_review, postStats.derived, stats.total, postStats.review)
                else -> stringResource(Res.string.p2_stage_post_process_optional, postStats.derived, stats.total)
            }
            ProductionRow(
                title = stage.stage.label(),
                icon = stage.stage.icon(),
                subtitle = subtitle,
                chevron = false,
                enabled = !busy,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(Res.string.p2_skip), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        InfinitySwitch(
                            checked = skipped,
                            onCheckedChange = { next -> onToggleSkipPostProcess(next) },
                            enabled = !busy && !production.hasDerivedTakes(),
                        )
                    }
                },
                onClick = {
                    if (skipped) onToggleSkipPostProcess(false) else onNavigate()
                },
            )
        }
        ProductionStage.SOUND -> {
            val dialogueCount = production.shotLocations().sumOf { it.shot.dialogue.size }
            val sounds = production.assets.filter { it.kind == AssetKind.SOUND }
            val subtitle = stringResource(Res.string.p2_stage_sound_summary, dialogueCount, sounds.size)
            val chip = when {
                sounds.any { it.status == AssetStatus.REVIEW } -> ProductionChipSpec(stringResource(Res.string.production_review_pending), ProductionTone.WARNING)
                sounds.isNotEmpty() && sounds.all { it.status == AssetStatus.LOCKED } -> ProductionChipSpec(stringResource(Res.string.production_review_approved), ProductionTone.SUCCESS)
                dialogueCount > 0 && sounds.isEmpty() -> ProductionChipSpec(stringResource(Res.string.p2_stage_pending_fill), ProductionTone.NEUTRAL)
                else -> ProductionChipSpec(stage.status.label(), stage.status.tone())
            }
            ProductionRow(title = stage.stage.label(), icon = stage.stage.icon(), subtitle = subtitle, chip = chip, enabled = !busy, onClick = onNavigate)
        }
        ProductionStage.EDIT -> {
            val cuts = production.cuts
            val subtitle = if (cuts.isEmpty()) stringResource(Res.string.p2_stage_no_cuts) else stringResource(Res.string.p3_cut_version, cuts.maxOf { it.number })
            val chip = if (cuts.isEmpty()) ProductionChipSpec(stringResource(Res.string.production_panel_stage_not_started), ProductionTone.NEUTRAL)
            else ProductionChipSpec(stringResource(Res.string.p2_stage_cuts, cuts.size), ProductionTone.INFO)
            ProductionRow(title = stage.stage.label(), icon = stage.stage.icon(), subtitle = subtitle, chip = chip, enabled = !busy, onClick = onNavigate)
        }
    }
}

/** 成本：各阶段生成次数，以及达到提醒阈值的镜头与资产。只记录次数，费用在用量专区。 */
@Composable
private fun ProductionCostSection(production: Production, stats: ProductionCostStats, onShot: (String, String) -> Unit, onAsset: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
        ProductionSection(stringResource(Res.string.production_cost_section), trailing = stringResource(Res.string.production_cost_unit)) {
            val stages = ProductionStage.entries.mapNotNull { stage -> stats.byStage[stage]?.takeIf { it.total > 0 }?.let { stage to it } }
            if (stages.isEmpty()) ProductionMutedRow(stringResource(Res.string.production_cost_none))
            stages.forEach { (stage, count) -> ProductionRow(stage.label(), icon = stage.icon(), value = generationTimes(count.total), subtitle = count.failed.takeIf { it > 0 }?.let { stringResource(Res.string.production_cost_failed, it) }, chevron = false) }
        }
        if (stats.alertShots.isNotEmpty() || stats.alertAssets.isNotEmpty()) ProductionSection(null) {
            stats.alertShots.forEach { (key, count) ->
                val shot = production.findShot(key.episodeId, key.shotCode)?.shot
                ProductionRow(
                    listOfNotNull(key.shotCode, shot?.title).joinToString(" "),
                    chip = ProductionChipSpec(generationTimes(count.total), ProductionTone.WARNING),
                    onClick = { onShot(key.episodeId, key.shotCode) },
                )
            }
            stats.alertAssets.forEach { (assetId, count) ->
                ProductionRow(
                    production.findAsset(assetId)?.name ?: assetId,
                    chip = ProductionChipSpec(generationTimes(count.total), ProductionTone.WARNING),
                    onClick = { onAsset(assetId) },
                )
            }
        }
    }
}

/** 生成次数：“N 次”，有失败时追加失败次数。 */
/** 次数达到提醒阈值：在总览与对象上用警示色标出。 */
internal fun costAlert(count: GenerationCount): Boolean = count.total >= PRODUCTION_COST_ALERT_COUNT

@Composable
internal fun generationTimes(total: Int): String = pluralStringResource(Res.plurals.production_cost_times, total, total)

@Composable
internal fun generatedTimes(total: Int): String = pluralStringResource(Res.plurals.production_cost_generated, total, total)

/** 审核记录：已发送的轮次，只读。 */
@Composable
private fun ProductionReviewRounds(rounds: List<ReviewRound>) {
    ProductionSection(stringResource(Res.string.production_review_rounds)) {
        // 最新一轮在前。
        rounds.sortedByDescending { it.number }.take(REVIEW_ROUNDS_SHOWN).forEach { round ->
            ProductionRow(
                stringResource(Res.string.production_review_round, round.number),
                subtitle = pluralStringResource(Res.plurals.production_review_round_items, round.entries.size, round.entries.size),
                value = formatPlatformAbbrevDateTime(round.sentAt, includeYear = true),
                chevron = false,
            )
        }
    }
}

private const val REVIEW_ROUNDS_SHOWN = 10

/** 试验项目提示条：页内置顶，保留烧瓶图标，采用与状态条一致的低饱和警示微染与 0.75dp 发丝线描边。 */
@Composable
internal fun ProductionTrialStrip(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = domain.warning
    Surface(
        shape = InfinityShapeTokens.Medium,
        color = accent.copy(alpha = if (dark) 0.11f else 0.07f),
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, accent.copy(alpha = if (dark) 0.28f else 0.24f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 42.dp)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Science, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(Res.string.p2_experimental_strip),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
            )
        }
    }
}

/** 分组之间的间距：标题与上一组之间留出呼吸。 */
internal val ProductionSectionGap = 20.dp

internal fun ProductionStage.icon(): ImageVector = when (this) {
    ProductionStage.SCRIPT -> Icons.Rounded.Description
    ProductionStage.VISUAL_DEV -> Icons.Rounded.Palette
    ProductionStage.STORYBOARD -> Icons.AutoMirrored.Rounded.ViewList
    ProductionStage.ANIMATIC -> Icons.Rounded.Slideshow
    ProductionStage.GENERATION -> Icons.Rounded.Movie
    ProductionStage.POST_PROCESS -> Icons.Rounded.AutoFixHigh
    ProductionStage.SOUND -> Icons.Rounded.GraphicEq
    ProductionStage.EDIT -> Icons.Rounded.ContentCut
}

/** 阶段行右侧的进度标签：已定或已跳过直接显示状态，其余按阶段写出具体进度。 */
@Composable
internal fun stageChip(production: Production, state: StageState, services: ProductionPanelServices): ProductionChipSpec {
    if (state.status == StageStatus.LOCKED || state.status == StageStatus.SKIPPED) return ProductionChipSpec(state.status.label(), state.status.tone())
    val visual = production.visualAssets()
    val (done, total) = when (state.stage) {
        ProductionStage.VISUAL_DEV -> visual.count { it.status == AssetStatus.LOCKED } to visual.size
        ProductionStage.SOUND -> {
            val dialogue = production.shotLocations().sumOf { it.shot.dialogue.size }
            val sounds = production.assets.count { it.kind == AssetKind.SOUND }
            if (dialogue + sounds == 0) return ProductionChipSpec(state.note ?: state.status.label(), state.status.tone())
            return ProductionChipSpec(stringResource(Res.string.p2_stage_sound, dialogue, sounds), if (state.status == StageStatus.IN_PROGRESS) ProductionTone.INFO else ProductionTone.NEUTRAL)
        }
        ProductionStage.EDIT -> {
            val versions = production.cuts.size
            return if (versions > 0) ProductionChipSpec(stringResource(Res.string.p2_stage_cuts, versions), ProductionTone.INFO)
            else ProductionChipSpec(state.note ?: state.status.label(), state.status.tone())
        }
        else -> production.stageProgressCounts(state.stage) ?: (0 to 0)
    }
    if (total == 0) return ProductionChipSpec(state.note ?: state.status.label(), state.status.tone())
    val text = when (state.stage) {
        ProductionStage.SCRIPT -> stringResource(Res.string.p2_stage_episodes, done, total)
        ProductionStage.VISUAL_DEV -> stringResource(Res.string.p2_stage_assets, done, total)
        ProductionStage.STORYBOARD -> stringResource(Res.string.p2_stage_scenes, done, total)
        ProductionStage.ANIMATIC -> stringResource(Res.string.p2_stage_animatic, done, total)
        else -> stringResource(Res.string.p2_stage_shots, done, total)
    }
    val tone = when {
        done == total -> ProductionTone.SUCCESS
        done > 0 || state.status == StageStatus.IN_PROGRESS -> ProductionTone.INFO
        else -> ProductionTone.NEUTRAL
    }
    return ProductionChipSpec(text, tone)
}

/** 任务行标题：镜头编号与标题，配音追加对白序号；无法解析时由调用方回退到原始引用。 */
internal fun Production.taskTitleSegments(sourceRef: String): List<String> {
    val ref = ProductionSourceRef.parse(sourceRef) ?: return emptyList()
    if (ref.productionId != id) return emptyList()
    val shot = shotLocations().firstOrNull { it.episode.id == ref.episodeId && it.shot.code == ref.shotCode }?.shot
    return listOfNotNull(shot?.code ?: ref.shotCode, shot?.title, ref.dialogueIndex?.let { "#${it + 1}" })
}

internal fun MediaTask.tone(pendingRegistrations: Set<String>): ProductionTone = when {
    awaitingRegistration(pendingRegistrations) -> ProductionTone.INFO
    else -> when (state) {
        MediaTaskState.AWAITING_APPROVAL, MediaTaskState.RESULT_UNKNOWN -> ProductionTone.WARNING
        MediaTaskState.QUEUED, MediaTaskState.SUBMITTING, MediaTaskState.CANCELED -> ProductionTone.NEUTRAL
        MediaTaskState.RUNNING, MediaTaskState.DOWNLOADING -> ProductionTone.INFO
        MediaTaskState.COMPLETED -> ProductionTone.SUCCESS
        MediaTaskState.FAILED, MediaTaskState.DOWNLOAD_FAILED -> ProductionTone.ERROR
    }
}

@Composable
private fun MediaTask.kindLabel(channels: List<MediaChannel>): String = stringResource(
    when (request.mode) {
        GenerationMode.SPEECH -> Res.string.p2_task_kind_speech
        GenerationMode.MUSIC -> Res.string.p2_task_kind_music
        else -> when (channels.firstOrNull { it.id == request.channelId }?.group) {
            MediaGroup.IMAGE -> Res.string.p2_task_kind_image
            MediaGroup.SPEECH -> Res.string.p2_task_kind_speech
            MediaGroup.MUSIC -> Res.string.p2_task_kind_music
            else -> Res.string.p2_task_kind_video
        }
    },
)

/** 任务行：对象、种类、通道与错误，右侧状态与紧凑取消钮。 */
@Composable
internal fun ProductionTaskRow(task: MediaTask, services: ProductionPanelServices, busy: Boolean, onCancel: (String) -> Unit, titleSegments: List<String> = emptyList(), channels: List<MediaChannel> = emptyList()) {
    val running = task.isActiveTask() && task.state != MediaTaskState.QUEUED
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(com.promenar.infinity.ui.theme.InfinityMotion.contentSizeSpec())
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val title = titleSegments.ifEmpty { listOf(task.request.sourceRef) } + task.kindLabel(channels)
                Text(
                    title.joinToString(" · "), // wrap-check: allow 任务标题固定单行省略，右侧为状态
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                InfinityMetaLine(
                    segments = services.channelLabelSegments(task.request.channelId) + listOfNotNull(task.error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            val percent = task.progress?.takeIf { running }?.let { " ${(it * 100).toInt()}%" }.orEmpty()
            ProductionStatusChip(task.stateLabel(services.pendingRegistrations) + percent, task.tone(services.pendingRegistrations))
            AnimatedVisibility(
                visible = task.canCancel(),
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.production_task_cancel),
                    onClick = { onCancel(task.id) },
                    variant = InfinityIconButtonVariant.Outline,
                    size = InfinityIconButtonSize.Compact,
                    enabled = !busy && services.queue != null,
                    modifier = Modifier.testTag(ProductionUiTags.TASK_CANCEL),
                )
            }
        }
        AnimatedVisibility(
            visible = running,
            enter = com.promenar.infinity.ui.theme.InfinityMotion.expandIn,
            exit = com.promenar.infinity.ui.theme.InfinityMotion.shrinkOut,
        ) {
            ProductionProgressBar(task.progress)
        }
    }
}

@Composable
internal fun OutputFilter.label(): String = stringResource(when (this) {
    OutputFilter.ALL -> Res.string.p2_filter_all
    OutputFilter.REVIEW -> Res.string.p2_filter_review
    OutputFilter.REDO -> Res.string.p2_filter_redo
    OutputFilter.LOCKED -> Res.string.p2_filter_locked
    OutputFilter.TODO -> Res.string.p2_filter_todo
})

// ---------- 出片 ----------

@Composable
internal fun ProductionOutputTab(
    production: Production,
    filter: OutputFilter,
    onFilter: (OutputFilter) -> Unit,
    services: ProductionPanelServices,
    tasks: List<MediaTask>,
    channels: List<MediaChannel>,
    channelOrder: List<String>,
    onShot: (String, String) -> Unit,
    onScene: (String) -> Unit,
    busy: Boolean = false,
    onRun: (ProductionUserAction) -> Unit = {},
    onSubmit: suspend (ProductionUserAction) -> String? = { null },
) {
    val episodes = production.episodes()
    var selectedEpisodeId by rememberSaveable(production.id) { mutableStateOf<String?>(null) }
    val visibleEpisodeIds = remember(episodes, selectedEpisodeId) {
        filterEpisodes(episodes, selectedEpisodeId).mapTo(mutableSetOf()) { it.id }
    }
    val rows = production.outputItems(filter)
    val multiEpisode = production.showEpisodeNumbers()
    // 按场分组：同一场的镜头放进一张卡片，未锁定的场只占一行。
    val groups = rows.fold(mutableListOf<Pair<Pair<Episode, Scene>, MutableList<OutputItem>>>()) { acc, row ->
        val key = when (row) {
            is OutputItem.UnlockedScene -> row.episode to row.scene
            is OutputItem.ShotRow -> row.location.episode to row.location.scene
        }
        if (key.first.id !in visibleEpisodeIds) return@fold acc
        if (acc.lastOrNull()?.first?.let { it.first.id == key.first.id && it.second.code == key.second.code } == true) acc.last().second += row
        else acc += key to mutableListOf(row)
        acc
    }
    LazyColumn(contentPadding = ProductionPagePadding, verticalArrangement = Arrangement.spacedBy(ProductionSectionGap)) {
        if (episodes.size > 1) {
            item("episode-filter") {
                EpisodeFilterPicker(episodes, selectedEpisodeId, { selectedEpisodeId = it })
            }
        }
        item("filter") { InfinitySegmentedControl(OutputFilter.entries.map { InfinitySegment(it, it.label()) }, selected = filter, onSelect = onFilter, modifier = Modifier.fillMaxWidth()) }
        if (groups.isEmpty()) item("empty") { ProductionSection(null) { ProductionMutedRow(stringResource(Res.string.p2_no_output)) } }
        groups.forEach { (key, items) ->
            val (episode, scene) = key
            item("${episode.id}/${scene.code}") {
                val unlocked = items.any { it is OutputItem.UnlockedScene }
                val sceneTarget = ReviewTarget.scene(episode.id, scene.code)
                val chip = production.reviewChipSpec(sceneTarget, settled = scene.storyboardLocked)
                val sceneLabel = listOf(stringResource(Res.string.production_panel_scene_number, scene.number), scene.heading)
                var reviewOpen by remember(sceneTarget) { mutableStateOf(false) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProductionSceneHeader(
                        scene = scene,
                        meta = listOfNotNull(
                            episode.takeIf { multiEpisode }?.let { episodeName(it).joinToString(" ") },
                            stringResource(Res.string.p2_scene_shots_duration, scene.shots.size, formatShotSeconds(scene.shots.sumOf { it.durationSeconds })),
                        ),
                        statusChip = chip,
                        action = if (unlocked && scene.shots.isNotEmpty()) ({
                            ProductionReviewActions(
                                production = production,
                                target = sceneTarget,
                                label = sceneLabel,
                                busy = busy,
                                onRun = onRun,
                                onSubmit = onSubmit,
                                settled = scene.storyboardLocked,
                                compact = true,
                                externalExpanded = reviewOpen,
                                onExternalExpandedChange = { reviewOpen = it },
                            )
                        }) else null,
                    )
                    if (unlocked && scene.shots.isNotEmpty()) {
                        ProductionInlineReviewSlot(
                            visible = reviewOpen,
                            production = production,
                            target = sceneTarget,
                            label = sceneLabel,
                            busy = busy,
                            onDismiss = { reviewOpen = false },
                            onSubmit = onSubmit,
                            settled = scene.storyboardLocked,
                        )
                    }
                    ProductionReviewNotes(production, sceneTarget)
                    BettboxListGroup {
                        Column(Modifier.padding(vertical = InfinitySpacing.XSmall)) {
                            items.forEach { row ->
                                when (row) {
                                    is OutputItem.UnlockedScene -> ProductionRow(stringResource(Res.string.p2_lock_then_output), titleColor = MaterialTheme.colorScheme.onSurfaceVariant, onClick = { onScene(row.episode.id) })
                                    is OutputItem.ShotRow -> OutputShotRow(production, row.location, services, tasks, channels, channelOrder, onShot)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutputShotRow(production: Production, location: ShotLocation, services: ProductionPanelServices, tasks: List<MediaTask>, channels: List<MediaChannel>, channelOrder: List<String>, onShot: (String, String) -> Unit) {
    val shot = location.shot
    val running = services.shotSourceRef?.invoke(production, location)?.let { ref -> tasks.lastOrNull { it.request.sourceRef == ref && it.isActiveTask() } }
    val take = shot.displayTake()
    val chip = if (running != null) ProductionChipSpec(running.stateLabel() + (running.progress?.let { " ${(it * 100).toInt()}%" } ?: ""), ProductionTone.INFO) else ProductionChipSpec(shot.status.label(), shot.status.tone())
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button) { onShot(location.episode.id, shot.code) }
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(64.dp).aspectRatio(16f / 9f)) {
            ProductionThumbnail(take?.path ?: shot.previewPath, Modifier.fillMaxSize().then(if (take == null) Modifier.alpha(0.5f) else Modifier))
            if (shot.takes.size > 1) ClipBadge(shot.takes.size.toString(), Modifier.align(Alignment.BottomStart))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row {
                Text(shot.code, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                Text(" ${shot.title}", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val detail = if (take != null) {
                val channel = services.channelLabelSegments(take.source.service).formatChannelLabel()
                stringResource(Res.string.p2_candidates_channel, shot.takes.size, channel)
            } else {
                val channelId = resolvedShotChannel(shot, channels, channelOrder, production.defaultVideoChannelId)?.id ?: shot.channelId
                val channel = channelId?.let(services.channelLabelSegments) ?: listOf(stringResource(Res.string.p2_default_channel))
                (channel + shot.mode.label()).joinToString(" · ") // wrap-check: allow 产出列表副标题固定单行省略
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ProductionStatusChip(chip.text, chip.tone)
    }
}

/** 结构化场头卡片：场号胶囊、状态、操作按钮与独立场景名行。 */
@Composable
internal fun ProductionSceneHeader(
    scene: Scene,
    meta: List<String>,
    modifier: Modifier = Modifier,
    statusChip: ProductionChipSpec? = null,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = InfinityShapeTokens.Small, color = scheme.primaryContainer) {
                        Text(
                            "${stringResource(Res.string.production_panel_scene_number, scene.number)} · ${scene.code}", // wrap-check: allow 场号胶囊固定单行
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    statusChip?.let { ProductionStatusChip(it.text, it.tone) }
                }
                action?.invoke(this)
            }
            Text(
                scene.heading,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotEmpty()) {
                InfinityMetaLine(segments = meta, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

// ---------- 剪辑 ----------

private val ClipDpPerSecond = 18.dp
/** 片段宽度按时长比例；过短的片段保留能完整显示镜号与角色简称的最小宽度。 */
private fun cutClipWidth(clip: ProductionCutClip): Dp = (ClipDpPerSecond * clip.seconds.toFloat()).coerceAtLeast(64.dp)

@Composable
internal fun CutTimeline(
    production: Production,
    version: ProductionCutVersion,
    isPreview: Boolean,
    onShot: (String, String) -> Unit,
    activeClipIndex: Int? = null,
    onSelectClip: ((Int) -> Unit)? = null,
) {
    val locations = production.shotLocations().toList()
    val clipWidths = version.clips.map(::cutClipWidth)
    val width = clipWidths.fold(0.dp) { sum, it -> sum + it }.coerceAtLeast(120.dp)
    val domain = MaterialTheme.infinityDomainColors
    val scheme = MaterialTheme.colorScheme
    val timelineScroll = rememberScrollState()
    Box(Modifier.fillMaxWidth().horizontalFadingEdges(timelineScroll).horizontalScroll(timelineScroll)) {
        Column(Modifier.width(width + 3.dp * version.clips.size), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                version.clips.forEachIndexed { index, clip ->
                    val clipWidth = clipWidths[index]
                    val active = activeClipIndex == index
                    val shot = locations.firstOrNull { it.episode.id == clip.episodeId && it.shot.code == clip.shotCode }?.shot
                    val shape = RoundedCornerShape(7.dp)
                    val label = clip.shotCode.removePrefix("SC").ifBlank { clip.shotCode }
                    Box(
                        Modifier.width(clipWidth).height(54.dp).clip(shape)
                            .then(
                                when {
                                    clip.path != null && active -> Modifier.background(scheme.surfaceContainerHighest).border(1.5.dp, scheme.primary, shape)
                                    clip.path != null -> Modifier.background(scheme.surfaceContainerHighest)
                                    active -> Modifier.background(scheme.primary.copy(alpha = 0.12f)).border(1.5.dp, scheme.primary, shape)
                                    isPreview -> Modifier.background(scheme.surfaceContainerHighest)
                                    else -> Modifier.border(1.dp, scheme.outline, shape)
                                },
                            )
                            .clickable(role = Role.Button) {
                                if (onSelectClip != null) onSelectClip(index) else onShot(clip.episodeId, clip.shotCode)
                            },
                    ) {
                        when {
                            clip.path != null -> {
                                ProductionThumbnail(clip.path, Modifier.fillMaxSize())
                                val review = if (shot?.status == ShotStatus.REVIEW && !isPreview) stringResource(Res.string.production_panel_shot_review) else null
                                val badge = listOfNotNull(label, review).joinToString(" · ") // wrap-check: allow 剪辑缩略图角标固定单行
                                ClipBadge(badge, Modifier.align(Alignment.BottomStart))
                            }
                            isPreview -> Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.Center) {
                                Text(
                                    clip.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    secondsLabel(clip.seconds),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (active) scheme.primary else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            else -> Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) scheme.primary else scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                    }
                }
            }
            // 对白轨：分镜对白，标明原生或配音。
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                version.clips.forEachIndexed { index, clip ->
                    val clipWidth = clipWidths[index]
                    val line = locations.firstOrNull { it.episode.id == clip.episodeId && it.shot.code == clip.shotCode }?.shot?.dialogue?.firstOrNull()
                    if (line == null) Spacer(Modifier.width(clipWidth).height(18.dp))
                    else TrackSpan(
                        listOf(
                            shortTrackSpeaker(production.findAsset(line.characterAssetId)?.name ?: line.characterAssetId),
                            stringResource(if (line.audioSource == DialogueAudioSource.NATIVE) Res.string.p2_native else Res.string.p2_dubbed),
                        ),
                        scheme.tertiaryContainer, scheme.onTertiaryContainer, clipWidth,
                    )
                }
            }
            val ambience = locations.mapNotNull { it.shot.sound }.flatMap { it.split(InfinityMetaSeparator) }.map(String::trim).filter(String::isNotBlank).distinct().take(3)
            TrackSpan(listOf(stringResource(Res.string.p2_track_environment)) + ambience, domain.successContainer, domain.onSuccessContainer, width)
            // 与导出一致：第一个已锁定的声音资产作为音乐铺底。
            val music = production.assets.firstOrNull { it.kind == AssetKind.SOUND && it.status == AssetStatus.LOCKED }?.name ?: stringResource(Res.string.p2_none)
            TrackSpan(listOf(stringResource(Res.string.p2_track_music), music), domain.infoContainer, domain.onInfoContainer, width)
        }
    }
}

@Composable
private fun TrackSpan(segments: List<String>, container: Color, content: Color, width: Dp) {
    Box(Modifier.width(width).height(18.dp).clip(RoundedCornerShape(5.dp)).background(container).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
        val text = segments.joinToString(" · ") // wrap-check: allow 18dp 剪辑轨道固定单行省略
        Text(text, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ClipBadge(text: String, modifier: Modifier = Modifier) {
    Box(modifier.padding(3.dp).clip(InfinityShapeTokens.XSmall).background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f)).padding(horizontal = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.infinityDomainColors.overlayContent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
