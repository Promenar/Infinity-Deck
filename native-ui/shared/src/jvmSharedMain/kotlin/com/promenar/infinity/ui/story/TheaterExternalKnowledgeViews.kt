package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.promenar.infinity.data.story.catalog.StoryActorKind
import com.promenar.infinity.data.story.catalog.StoryCanonSpoilerPolicy
import com.promenar.infinity.data.story.catalog.StoryExternalCollectionMount
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryInlinePlayerDraft
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.external.StoryExternalChapterItem
import com.promenar.infinity.data.story.external.StoryExternalCollectionCandidate
import com.promenar.infinity.data.story.external.StoryExternalEntityCandidate
import com.promenar.infinity.data.story.external.StoryExternalFileCandidate
import com.promenar.infinity.data.story.external.StoryExternalMountDiagnostic
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_action_cancel
import com.promenar.infinity.resources.theater_ext_cutoff_btn
import com.promenar.infinity.resources.theater_ext_cutoff_chapter_label
import com.promenar.infinity.resources.theater_ext_cutoff_desc_end
import com.promenar.infinity.resources.theater_ext_cutoff_desc_range
import com.promenar.infinity.resources.theater_ext_cutoff_desc_unset
import com.promenar.infinity.resources.theater_ext_cutoff_dialog_subtitle
import com.promenar.infinity.resources.theater_ext_cutoff_dialog_title
import com.promenar.infinity.resources.theater_ext_cutoff_empty
import com.promenar.infinity.resources.theater_ext_cutoff_none_desc
import com.promenar.infinity.resources.theater_ext_cutoff_none_option
import com.promenar.infinity.resources.theater_ext_cutoff_set
import com.promenar.infinity.resources.theater_ext_cutoff_unset
import com.promenar.infinity.resources.theater_ext_empty_mounts_hint
import com.promenar.infinity.resources.theater_ext_kind_doc
import com.promenar.infinity.resources.theater_ext_kind_folder
import com.promenar.infinity.resources.theater_ext_kind_shared
import com.promenar.infinity.resources.theater_ext_kind_shared_short
import com.promenar.infinity.resources.theater_ext_kind_work
import com.promenar.infinity.resources.theater_ext_kind_work_short
import com.promenar.infinity.resources.theater_ext_locked_badge
import com.promenar.infinity.resources.theater_ext_locked_desc
import com.promenar.infinity.resources.theater_ext_locked_title
import com.promenar.infinity.resources.theater_ext_meta_docs
import com.promenar.infinity.resources.theater_ext_meta_entities
import com.promenar.infinity.resources.theater_ext_meta_lexical_only
import com.promenar.infinity.resources.theater_ext_meta_override_gm_only
import com.promenar.infinity.resources.theater_ext_meta_vector_ready
import com.promenar.infinity.resources.theater_ext_mount_btn
import com.promenar.infinity.resources.theater_ext_picker_confirm
import com.promenar.infinity.resources.theater_ext_picker_empty_collections
import com.promenar.infinity.resources.theater_ext_picker_empty_files
import com.promenar.infinity.resources.theater_ext_picker_loading
import com.promenar.infinity.resources.theater_ext_picker_readonly_note
import com.promenar.infinity.resources.theater_ext_picker_tab_collections
import com.promenar.infinity.resources.theater_ext_picker_tab_files
import com.promenar.infinity.resources.theater_ext_picker_title
import com.promenar.infinity.resources.theater_ext_readonly_badge
import com.promenar.infinity.resources.theater_ext_remove_cd
import com.promenar.infinity.resources.theater_ext_scope_gm_only_desc
import com.promenar.infinity.resources.theater_ext_scope_gm_only_short
import com.promenar.infinity.resources.theater_ext_scope_gm_only_title
import com.promenar.infinity.resources.theater_ext_scope_public_desc
import com.promenar.infinity.resources.theater_ext_scope_public_short
import com.promenar.infinity.resources.theater_ext_scope_public_title
import com.promenar.infinity.resources.theater_ext_section_title
import com.promenar.infinity.resources.theater_ext_spoiler_gm_inertia
import com.promenar.infinity.resources.theater_ext_spoiler_gm_inertia_full
import com.promenar.infinity.resources.theater_ext_spoiler_policy_label
import com.promenar.infinity.resources.theater_ext_spoiler_strict
import com.promenar.infinity.resources.theater_ext_spoiler_strict_full
import com.promenar.infinity.resources.theater_ext_status_cutoff_invalid
import com.promenar.infinity.resources.theater_ext_status_missing
import com.promenar.infinity.resources.theater_ext_status_ready
import com.promenar.infinity.resources.theater_ext_toggle_enable_desc
import com.promenar.infinity.resources.theater_ext_toggle_enable_saved_desc
import com.promenar.infinity.resources.theater_ext_toggle_enable_title
import com.promenar.infinity.resources.theater_ext_toggle_graph_desc
import com.promenar.infinity.resources.theater_ext_toggle_graph_title
import com.promenar.infinity.resources.theater_novel_wizard_cast_hint
import com.promenar.infinity.resources.theater_novel_wizard_change_collection
import com.promenar.infinity.resources.theater_novel_wizard_chars_hint_all
import com.promenar.infinity.resources.theater_novel_wizard_chars_hint_cutoff
import com.promenar.infinity.resources.theater_novel_wizard_create_btn
import com.promenar.infinity.resources.theater_novel_wizard_creating
import com.promenar.infinity.resources.theater_novel_wizard_empty_library_desc
import com.promenar.infinity.resources.theater_novel_wizard_empty_library_title
import com.promenar.infinity.resources.theater_novel_wizard_fast_badge
import com.promenar.infinity.resources.theater_novel_wizard_gm_badge
import com.promenar.infinity.resources.theater_novel_wizard_gm_desc
import com.promenar.infinity.resources.theater_novel_wizard_gm_name
import com.promenar.infinity.resources.theater_novel_wizard_mode_canon
import com.promenar.infinity.resources.theater_novel_wizard_mode_original
import com.promenar.infinity.resources.theater_novel_wizard_no_chars
import com.promenar.infinity.resources.theater_novel_wizard_npc_evidence
import com.promenar.infinity.resources.theater_novel_wizard_pick_chapter
import com.promenar.infinity.resources.theater_novel_wizard_player_desc_label
import com.promenar.infinity.resources.theater_novel_wizard_player_desc_placeholder
import com.promenar.infinity.resources.theater_novel_wizard_player_name_label
import com.promenar.infinity.resources.theater_novel_wizard_player_name_placeholder
import com.promenar.infinity.resources.theater_novel_wizard_room_title_label
import com.promenar.infinity.resources.theater_novel_wizard_step1
import com.promenar.infinity.resources.theater_novel_wizard_step2
import com.promenar.infinity.resources.theater_novel_wizard_step3
import com.promenar.infinity.resources.theater_novel_wizard_subtitle
import com.promenar.infinity.resources.theater_novel_wizard_title
import org.jetbrains.compose.resources.stringResource

/**
 * 房间设置页「外部资料库与原著挂载（只读）」区块（1:1 对齐 theater-phase-b-proto-v1 帧 1 & 帧 2）：
 * - 玩家防剧透锁定时只显示琥珀只读锁卡，绝不泄露隐藏合集、切入点与幕后策略；
 * - 关闭外部总开关时保留已有挂载列表并隐藏外部图谱开关与卡片；
 * - 开启时展示动态只读挂载诊断、章节切入点选择及防剧透策略分段控制。
 */
@Composable
internal fun TheaterExternalMountsSection(
    externalConfig: StoryExternalKnowledgeConfig,
    diagnostics: List<StoryExternalMountDiagnostic>,
    isDirectorView: Boolean,
    isSpoilerLocked: Boolean,
    palette: TheaterObsidianPalette,
    onUpdateExternal: (StoryExternalKnowledgeConfig) -> Unit,
    onOpenMountPicker: () -> Unit,
    onOpenCutoffPicker: (collectionId: String, currentCutoffDocId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val lockedReadOnly = isSpoilerLocked && !isDirectorView

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.theater_ext_section_title),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TheaterTagBadge(
                text = stringResource(
                    if (lockedReadOnly) Res.string.theater_ext_locked_badge else Res.string.theater_ext_readonly_badge,
                ),
                accent = if (lockedReadOnly) domain.warning else domain.success,
                icon = if (lockedReadOnly) Icons.Rounded.Lock else Icons.Rounded.Shield,
            )
        }

        if (lockedReadOnly) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = domain.warning.copy(alpha = 0.08f),
                border = BorderStroke(0.8.dp, domain.warning.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = domain.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(Res.string.theater_ext_locked_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.theater_ext_locked_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            return
        }

        val savedCount = externalConfig.totalMountCount()
        BettboxListGroup {
            TheaterExternalSwitchRow(
                title = stringResource(Res.string.theater_ext_toggle_enable_title),
                subtitle = if (!externalConfig.enabled && savedCount > 0) {
                    stringResource(Res.string.theater_ext_toggle_enable_saved_desc, savedCount)
                } else {
                    stringResource(Res.string.theater_ext_toggle_enable_desc)
                },
                checked = externalConfig.enabled,
                onCheckedChange = { nextEnabled ->
                    onUpdateExternal(externalConfig.copy(enabled = nextEnabled))
                },
            )
            AnimatedVisibility(
                visible = externalConfig.enabled,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                Column {
                    InfinityGroupDivider()
                    TheaterExternalSwitchRow(
                        title = stringResource(Res.string.theater_ext_toggle_graph_title),
                        subtitle = stringResource(Res.string.theater_ext_toggle_graph_desc),
                        checked = externalConfig.graphEnabled,
                        onCheckedChange = { nextGraph ->
                            onUpdateExternal(externalConfig.copy(graphEnabled = nextGraph))
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = externalConfig.enabled,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val diagById = remember(diagnostics) { diagnostics.associateBy { "${it.kind}:${it.id}" } }

                if (externalConfig.totalMountCount() == 0) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Text(
                            text = stringResource(Res.string.theater_ext_empty_mounts_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // 挂载的作品 / 通用合集卡片
                externalConfig.collections.forEach { mount ->
                    val diag = diagById["work:${mount.collectionId}"]
                        ?: diagById["shared:${mount.collectionId}"]
                        ?: diagById["collection:${mount.collectionId}"]
                    val isWork = diag?.kind == "work" || mount.collectionId.startsWith("work:")
                    val title = diag?.title?.takeIf(String::isNotBlank) ?: mount.collectionId
                    val available = diag?.available ?: true
                    val cutoffInvalid = diag?.statusMessage?.contains("失效") == true
                    val totalChapters = diag?.totalChapters
                    val cutoffOrdinal = diag?.cutoffOrdinal ?: mount.cutoffOrdinal
                    val cutoffTitle = diag?.cutoffTitle

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        border = BorderStroke(
                            0.75.dp,
                            if (!available || cutoffInvalid) domain.warning.copy(alpha = 0.45f) else palette.hairline,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            (if (isWork) scheme.primary else domain.success).copy(alpha = 0.14f),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (isWork) Icons.Rounded.AutoStories else Icons.AutoMirrored.Rounded.LibraryBooks,
                                        contentDescription = null,
                                        tint = if (isWork) scheme.primary else domain.success,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (available) scheme.onSurface else scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        TheaterTagBadge(
                                            text = stringResource(
                                                if (isWork) Res.string.theater_ext_kind_work else Res.string.theater_ext_kind_shared,
                                            ),
                                            accent = if (isWork) scheme.primary else domain.success,
                                        )
                                    }
                                    val metaSegments = buildList {
                                        if (totalChapters != null && totalChapters > 0) {
                                            add(stringResource(Res.string.theater_ext_meta_docs, totalChapters))
                                        }
                                        add(
                                            when {
                                                cutoffInvalid -> stringResource(Res.string.theater_ext_status_cutoff_invalid)
                                                !available -> stringResource(Res.string.theater_ext_status_missing)
                                                else -> stringResource(Res.string.theater_ext_status_ready)
                                            },
                                        )
                                    }
                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                        InfinityMetaLine(
                                            segments = metaSegments,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (!available || cutoffInvalid) domain.warning else scheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                InfinityIconButton(
                                    onClick = {
                                        onUpdateExternal(
                                            externalConfig.copy(
                                                collections = externalConfig.collections.filterNot {
                                                    it.collectionId == mount.collectionId
                                                },
                                            ),
                                        )
                                    },
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = stringResource(Res.string.theater_ext_remove_cd),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }

                            if (isWork) {
                                HorizontalDivider(color = palette.hairline)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        if (cutoffInvalid) Icons.Rounded.WarningAmber else Icons.Rounded.BookmarkBorder,
                                        contentDescription = null,
                                        tint = domain.warning,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (cutoffOrdinal != null && !cutoffTitle.isNullOrBlank()) {
                                                stringResource(Res.string.theater_ext_cutoff_set, cutoffOrdinal, cutoffTitle)
                                            } else {
                                                stringResource(Res.string.theater_ext_cutoff_unset)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = when {
                                                cutoffInvalid -> stringResource(Res.string.theater_ext_status_cutoff_invalid)
                                                cutoffOrdinal != null && totalChapters != null && cutoffOrdinal < totalChapters ->
                                                    stringResource(
                                                        Res.string.theater_ext_cutoff_desc_range,
                                                        cutoffOrdinal + 1,
                                                        totalChapters,
                                                    )
                                                cutoffOrdinal != null -> stringResource(Res.string.theater_ext_cutoff_desc_end)
                                                else -> stringResource(Res.string.theater_ext_cutoff_desc_unset)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cutoffInvalid) domain.warning else scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    InfinityButton(
                                        text = stringResource(Res.string.theater_ext_cutoff_btn),
                                        onClick = { onOpenCutoffPicker(mount.collectionId, mount.cutoffDocId) },
                                        variant = InfinityButtonVariant.Surface,
                                        size = InfinityButtonSize.Compact,
                                    )
                                }
                            }
                        }
                    }
                }

                // 防剧透策略（仅当存在作品合集且导演视角时可切换 GM 幕后惯性）
                val hasWorkMount = externalConfig.collections.any { mount ->
                    val d = diagById["work:${mount.collectionId}"]
                    d?.kind == "work" || mount.collectionId.startsWith("work:")
                }
                if (hasWorkMount && isDirectorView) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.theater_ext_spoiler_policy_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment(
                                    StoryCanonSpoilerPolicy.STRICT_CUTOFF,
                                    stringResource(Res.string.theater_ext_spoiler_strict),
                                ),
                                InfinitySegment(
                                    StoryCanonSpoilerPolicy.GM_BACKSTAGE_INERTIA,
                                    stringResource(Res.string.theater_ext_spoiler_gm_inertia),
                                ),
                            ),
                            selected = externalConfig.spoilerPolicy,
                            onSelect = { nextPolicy ->
                                onUpdateExternal(externalConfig.copy(spoilerPolicy = nextPolicy))
                            },
                            fillWidth = true,
                            compact = true,
                        )
                    }
                }

                // 显式挂载的文件夹与独立文档（去重合并公开与仅主持项；单文档设为仅主持自动覆盖目录权限）
                val gmOnlyFolders = remember(externalConfig.gmOnlyFolderIds) { externalConfig.gmOnlyFolderIds.toSet() }
                val gmOnlyDocs = remember(externalConfig.gmOnlyDocumentIds) { externalConfig.gmOnlyDocumentIds.toSet() }
                val mountedFolders = remember(externalConfig.folderIds, externalConfig.gmOnlyFolderIds) {
                    (externalConfig.folderIds + externalConfig.gmOnlyFolderIds).distinct()
                }
                val mountedDocs = remember(externalConfig.documentIds, externalConfig.gmOnlyDocumentIds) {
                    (externalConfig.documentIds + externalConfig.gmOnlyDocumentIds).distinct()
                }
                val fileItems = mountedFolders.map { it to true } + mountedDocs.map { it to false }
                if (fileItems.isNotEmpty()) {
                    BettboxListGroup {
                        fileItems.forEachIndexed { index, (uuid, isFolder) ->
                            if (index > 0) InfinityGroupDivider()
                            val kindKey = if (isFolder) "folder" else "document"
                            val diag = diagById["$kindKey:$uuid"]
                            val available = diag?.available ?: true
                            val displayName = diag?.title?.takeIf(String::isNotBlank) ?: uuid
                            val isGmOnly = if (isFolder) uuid in gmOnlyFolders else uuid in gmOnlyDocs
                            var scopeMenuOpen by remember(uuid, isFolder) { mutableStateOf(false) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .padding(start = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    when {
                                        !available -> Icons.Rounded.WarningAmber
                                        isFolder -> Icons.Rounded.Folder
                                        else -> Icons.Rounded.Description
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        !available -> domain.warning
                                        isGmOnly -> domain.warning
                                        else -> scheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (available) scheme.onSurface else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        TheaterStatusDot(
                                            if (available) TheaterIndicatorTone.OK else TheaterIndicatorTone.DEGRADED,
                                        )
                                        Text(
                                            text = when {
                                                !available -> stringResource(Res.string.theater_ext_status_missing)
                                                !isFolder && isGmOnly && externalConfig.folderIds.isNotEmpty() ->
                                                    stringResource(Res.string.theater_ext_meta_override_gm_only)
                                                isFolder -> stringResource(Res.string.theater_ext_kind_folder)
                                                else -> stringResource(Res.string.theater_ext_kind_doc)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (available) scheme.onSurfaceVariant else domain.warning,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isDirectorView) {
                                    Box {
                                        val pillTint = if (isGmOnly) domain.warning else scheme.onSurfaceVariant
                                        Surface(
                                            onClick = { scopeMenuOpen = true },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isGmOnly) domain.warning.copy(alpha = 0.14f) else Color.Transparent,
                                            border = if (isGmOnly) BorderStroke(0.6.dp, domain.warning.copy(alpha = 0.35f)) else null,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(
                                                    horizontal = if (isGmOnly) 8.dp else 4.dp,
                                                    vertical = 4.dp,
                                                ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                if (isGmOnly) {
                                                    Icon(
                                                        Icons.Rounded.VisibilityOff,
                                                        contentDescription = null,
                                                        tint = pillTint,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                                Text(
                                                    text = stringResource(
                                                        if (isGmOnly) Res.string.theater_ext_scope_gm_only_short
                                                        else Res.string.theater_ext_scope_public_short,
                                                    ),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = pillTint,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                                Icon(
                                                    Icons.Rounded.ExpandMore,
                                                    contentDescription = null,
                                                    tint = pillTint,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
                                        }
                                        InfinityDropdownMenu(
                                            expanded = scopeMenuOpen,
                                            onDismissRequest = { scopeMenuOpen = false },
                                            alignToAnchorEnd = true,
                                            minWidth = 220.dp,
                                        ) {
                                            InfinityMenuItem(
                                                text = {
                                                    Column {
                                                        Text(stringResource(Res.string.theater_ext_scope_public_title))
                                                        Text(
                                                            stringResource(Res.string.theater_ext_scope_public_desc),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = scheme.onSurfaceVariant,
                                                        )
                                                    }
                                                },
                                                leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                selected = !isGmOnly,
                                                onClick = {
                                                    scopeMenuOpen = false
                                                    onUpdateExternal(
                                                        if (isFolder) {
                                                            externalConfig.copy(
                                                                folderIds = (externalConfig.folderIds + uuid).distinct(),
                                                                gmOnlyFolderIds = externalConfig.gmOnlyFolderIds.filterNot { it == uuid },
                                                            )
                                                        } else {
                                                            externalConfig.copy(
                                                                documentIds = (externalConfig.documentIds + uuid).distinct(),
                                                                gmOnlyDocumentIds = externalConfig.gmOnlyDocumentIds.filterNot { it == uuid },
                                                            )
                                                        },
                                                    )
                                                },
                                            )
                                            InfinityMenuItem(
                                                text = {
                                                    Column {
                                                        Text(stringResource(Res.string.theater_ext_scope_gm_only_title))
                                                        Text(
                                                            stringResource(Res.string.theater_ext_scope_gm_only_desc),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = scheme.onSurfaceVariant,
                                                        )
                                                    }
                                                },
                                                leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                selected = isGmOnly,
                                                onClick = {
                                                    scopeMenuOpen = false
                                                    onUpdateExternal(
                                                        if (isFolder) {
                                                            externalConfig.copy(
                                                                folderIds = externalConfig.folderIds.filterNot { it == uuid },
                                                                gmOnlyFolderIds = (externalConfig.gmOnlyFolderIds + uuid).distinct(),
                                                            )
                                                        } else {
                                                            externalConfig.copy(
                                                                documentIds = externalConfig.documentIds.filterNot { it == uuid },
                                                                gmOnlyDocumentIds = (externalConfig.gmOnlyDocumentIds + uuid).distinct(),
                                                            )
                                                        },
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                                InfinityIconButton(
                                    onClick = {
                                        onUpdateExternal(
                                            if (isFolder) {
                                                externalConfig.copy(
                                                    folderIds = externalConfig.folderIds.filterNot { it == uuid },
                                                    gmOnlyFolderIds = externalConfig.gmOnlyFolderIds.filterNot { it == uuid },
                                                )
                                            } else {
                                                externalConfig.copy(
                                                    documentIds = externalConfig.documentIds.filterNot { it == uuid },
                                                    gmOnlyDocumentIds = externalConfig.gmOnlyDocumentIds.filterNot { it == uuid },
                                                )
                                            },
                                        )
                                    },
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = stringResource(Res.string.theater_ext_remove_cd),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                InfinityButton(
                    text = stringResource(Res.string.theater_ext_mount_btn),
                    onClick = onOpenMountPicker,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Add,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * 「挂载资料库来源（只读）」紧凑黑曜石弹窗（1:1 对齐 theater-phase-b-proto-v1 帧 5）。
 */
@Composable
internal fun TheaterMountSourcePickerDialog(
    initialConfig: StoryExternalKnowledgeConfig,
    collections: List<StoryExternalCollectionCandidate>,
    files: List<StoryExternalFileCandidate>,
    loading: Boolean,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onConfirm: (StoryExternalKnowledgeConfig) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    var tab by remember { mutableStateOf("COLLECTIONS") }
    var selectedCollectionIds by remember(initialConfig) {
        mutableStateOf<Set<String>>(initialConfig.collections.map { it.collectionId }.toSet())
    }
    var selectedFolderIds by remember(initialConfig) {
        mutableStateOf((initialConfig.folderIds + initialConfig.gmOnlyFolderIds).toSet())
    }
    var selectedDocIds by remember(initialConfig) {
        mutableStateOf((initialConfig.documentIds + initialConfig.gmOnlyDocumentIds).toSet())
    }
    val totalSelected = selectedCollectionIds.size + selectedFolderIds.size + selectedDocIds.size

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .obsidianTopGlint(color = scheme.onSurface.copy(alpha = 0.14f), cornerRadius = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = palette.chrome,
            border = BorderStroke(0.9.dp, palette.hairline),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 固定顶栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.theater_ext_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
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
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("COLLECTIONS", stringResource(Res.string.theater_ext_picker_tab_collections)),
                            InfinitySegment("FILES", stringResource(Res.string.theater_ext_picker_tab_files)),
                        ),
                        selected = tab,
                        onSelect = { tab = it },
                        fillWidth = true,
                        compact = true,
                    )

                    if (loading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfinityCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(Res.string.theater_ext_picker_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    } else if (tab == "COLLECTIONS") {
                        if (collections.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.theater_ext_picker_empty_collections),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        } else {
                            BettboxListGroup {
                                collections.forEachIndexed { idx, item ->
                                    if (idx > 0) InfinityGroupDivider()
                                    val isWork = item.kind == "work"
                                    val selected = item.id in selectedCollectionIds
                                    val vectorReady = item.vectorizedCount > 0
                                    val segments = buildList {
                                        add(stringResource(Res.string.theater_ext_meta_docs, item.documentCount))
                                        add(
                                            stringResource(
                                                if (vectorReady) Res.string.theater_ext_meta_vector_ready
                                                else Res.string.theater_ext_meta_lexical_only,
                                            ),
                                        )
                                        if (item.nodeCount > 0) {
                                            add(stringResource(Res.string.theater_ext_meta_entities, item.nodeCount))
                                        }
                                    }
                                    TheaterMountCandidateRow(
                                        icon = if (isWork) Icons.Rounded.AutoStories else Icons.AutoMirrored.Rounded.LibraryBooks,
                                        title = item.title,
                                        badgeText = stringResource(
                                            if (isWork) Res.string.theater_ext_kind_work_short
                                            else Res.string.theater_ext_kind_shared_short,
                                        ),
                                        badgeAccent = if (isWork) scheme.primary else domain.success,
                                        metaSegments = segments,
                                        selected = selected,
                                        dotTone = if (vectorReady) TheaterIndicatorTone.OK else TheaterIndicatorTone.DEGRADED,
                                        onClick = {
                                            val next = selectedCollectionIds.toMutableSet()
                                            if (!next.add(item.id)) next.remove(item.id)
                                            selectedCollectionIds = next
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        val visibleFiles = remember(files) {
                            files.filterNot { it.isDirectory && it.parentUuid == null }
                        }
                        if (visibleFiles.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.theater_ext_picker_empty_files),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        } else {
                            BettboxListGroup {
                                visibleFiles.forEachIndexed { idx, file ->
                                    if (idx > 0) InfinityGroupDivider()
                                    val selected = if (file.isDirectory) {
                                        file.uuid in selectedFolderIds
                                    } else {
                                        file.uuid in selectedDocIds
                                    }
                                    val segments = buildList {
                                        add(
                                            stringResource(
                                                if (file.isDirectory) Res.string.theater_ext_kind_folder
                                                else Res.string.theater_ext_kind_doc,
                                            ),
                                        )
                                        if (!file.isDirectory) {
                                            add(
                                                stringResource(
                                                    if (file.vectorized) Res.string.theater_ext_meta_vector_ready
                                                    else Res.string.theater_ext_meta_lexical_only,
                                                ),
                                            )
                                        }
                                    }
                                    TheaterMountCandidateRow(
                                        icon = if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                        title = file.name,
                                        badgeText = stringResource(
                                            if (file.isDirectory) Res.string.theater_ext_kind_folder
                                            else Res.string.theater_ext_kind_doc,
                                        ),
                                        badgeAccent = if (file.isDirectory) scheme.primary else scheme.onSurfaceVariant,
                                        metaSegments = segments,
                                        selected = selected,
                                        dotTone = if (file.vectorized || file.isDirectory) TheaterIndicatorTone.OK else TheaterIndicatorTone.DEGRADED,
                                        onClick = {
                                            if (file.isDirectory) {
                                                val next = selectedFolderIds.toMutableSet()
                                                if (!next.add(file.uuid)) next.remove(file.uuid)
                                                selectedFolderIds = next
                                            } else {
                                                val next = selectedDocIds.toMutableSet()
                                                if (!next.add(file.uuid)) next.remove(file.uuid)
                                                selectedDocIds = next
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.card,
                        border = BorderStroke(0.7.dp, palette.hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = domain.success,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(Res.string.theater_ext_picker_readonly_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // 固定底栏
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
                        text = stringResource(Res.string.theater_ext_picker_confirm, totalSelected),
                        onClick = {
                            val existingMounts = initialConfig.collections.associateBy { it.collectionId }
                            val mergedMounts = selectedCollectionIds.map { id ->
                                existingMounts[id] ?: StoryExternalCollectionMount(collectionId = id)
                            }
                            val keptGmFolders = initialConfig.gmOnlyFolderIds.filter { it in selectedFolderIds }.distinct()
                            val keptGmDocs = initialConfig.gmOnlyDocumentIds.filter { it in selectedDocIds }.distinct()
                            val gmFolderSet = keptGmFolders.toSet()
                            val gmDocSet = keptGmDocs.toSet()
                            onConfirm(
                                initialConfig.copy(
                                    enabled = if (totalSelected > 0) true else initialConfig.enabled,
                                    collections = mergedMounts,
                                    folderIds = selectedFolderIds.filterNot { it in gmFolderSet },
                                    documentIds = selectedDocIds.filterNot { it in gmDocSet },
                                    gmOnlyFolderIds = keptGmFolders,
                                    gmOnlyDocumentIds = keptGmDocs,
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

@Composable
private fun TheaterMountCandidateRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    badgeText: String,
    badgeAccent: Color,
    metaSegments: List<String>,
    selected: Boolean,
    dotTone: TheaterIndicatorTone,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(badgeAccent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = badgeAccent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TheaterTagBadge(text = badgeText, accent = badgeAccent)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                TheaterStatusDot(dotTone)
                InfinityScrollingLine(Modifier.weight(1f)) {
                    InfinityMetaLine(
                        segments = metaSegments,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/**
 * 作品章节切入点选择器弹窗：用于房间设置页与「从小说/资料库开局」共用。
 */
@Composable
internal fun TheaterChapterCutoffPickerDialog(
    chapters: List<StoryExternalChapterItem>,
    selectedDocId: String?,
    loading: Boolean,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onSelect: (StoryExternalChapterItem?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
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
                            text = stringResource(Res.string.theater_ext_cutoff_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.theater_ext_cutoff_dialog_subtitle),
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
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (loading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfinityCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(Res.string.theater_ext_picker_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    } else if (chapters.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.theater_ext_cutoff_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        // 选项 0（双行）与所有章节行（单行）统一按双行最小高度对齐，随大字号同步伸缩不裁切。
                        val typography = MaterialTheme.typography
                        val cutoffRowMinHeight = with(LocalDensity.current) {
                            maxOf(
                                InfinitySpacing.RowTwoLineHeight,
                                InfinitySpacing.RowTwoLineVertical * 2 +
                                    typography.titleSmall.lineHeight.toDp() +
                                    InfinitySpacing.RowTwoLineGap +
                                    typography.labelSmall.lineHeight.toDp(),
                            )
                        }
                        BettboxListGroup {
                            // 选项 0：不限章节
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = cutoffRowMinHeight)
                                    .clickable { onSelect(null) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                        Text(
                                            text = stringResource(Res.string.theater_ext_cutoff_none_option),
                                            style = typography.titleSmall,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                        Text(
                                            text = stringResource(Res.string.theater_ext_cutoff_none_desc),
                                            style = typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                if (selectedDocId == null) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            chapters.forEach { chapter ->
                                InfinityGroupDivider()
                                val chosen = chapter.docId == selectedDocId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = cutoffRowMinHeight)
                                        .clickable { onSelect(chapter) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    InfinityScrollingLine(Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(
                                                Res.string.theater_ext_cutoff_chapter_label,
                                                chapter.ordinal,
                                                chapter.title,
                                            ),
                                            style = typography.bodyMedium,
                                            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (chosen) scheme.primary else scheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    if (chosen) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 「从小说 / 资料库开局」一体化穿书 What-If 建房页（1:1 对齐 theater-phase-b-proto-v1 帧 4）：
 * - 兼容折叠屏展开内屏右列承载与外屏全屏页，补齐 statusBars / navigationBars / imePadding；
 * - 选原著合集 → 选切入章与防剧透策略 → 纯本地零等待按切入点截取登场人物（扮演原著角色或原创穿书）→ 一键建房。
 */
@Composable
internal fun TheaterNovelWhatIfWizardScreen(
    onNavigateBack: () -> Unit,
    onRoomCreated: (String) -> Unit,
    embeddedInWidePane: Boolean = false,
) {
    val host = rememberPlatformTheaterHost()
    val notice = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    val palette = rememberTheaterObsidianPalette()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    var loadingCollections by remember { mutableStateOf(true) }
    var collections by remember { mutableStateOf<List<StoryExternalCollectionCandidate>>(emptyList()) }
    var selectedCollection by remember { mutableStateOf<StoryExternalCollectionCandidate?>(null) }

    var loadingChapters by remember { mutableStateOf(false) }
    var chapters by remember { mutableStateOf<List<StoryExternalChapterItem>>(emptyList()) }
    var selectedCutoff by remember { mutableStateOf<StoryExternalChapterItem?>(null) }
    var spoilerPolicy by remember { mutableStateOf(StoryCanonSpoilerPolicy.STRICT_CUTOFF) }

    var characters by remember { mutableStateOf<List<StoryExternalEntityCandidate>>(emptyList()) }
    var identityMode by remember { mutableStateOf("CANON") } // CANON | ORIGINAL
    var selectedPlayerCanon by remember { mutableStateOf<StoryExternalEntityCandidate?>(null) }
    var customPlayerName by remember { mutableStateOf("") }
    var customPlayerDesc by remember { mutableStateOf("") }
    var roomTitle by remember { mutableStateOf("") }
    val selectedNpcIds = remember { mutableStateListOf<String>() }

    var showCollectionPicker by remember { mutableStateOf(false) }
    var showChapterPicker by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        loadingCollections = true
        val loaded = withContext(Dispatchers.IO) {
            runCatching { host.externalKnowledgeService.listAvailableCollections() }.getOrDefault(emptyList())
        }
        collections = loaded
        val preferred = loaded.firstOrNull { it.kind == "work" } ?: loaded.firstOrNull()
        selectedCollection = preferred
        if (preferred != null) {
            roomTitle = "${preferred.title}（改写线）"
        }
        loadingCollections = false
    }

    LaunchedEffect(selectedCollection?.id) {
        val col = selectedCollection ?: run {
            chapters = emptyList()
            selectedCutoff = null
            return@LaunchedEffect
        }
        loadingChapters = true
        val loadedChapters = withContext(Dispatchers.IO) {
            runCatching { host.externalKnowledgeService.listCollectionChapters(col.id) }.getOrDefault(emptyList())
        }
        chapters = loadedChapters
        selectedCutoff = if (col.kind == "work") loadedChapters.lastOrNull() else null
        if (roomTitle.isBlank()) roomTitle = "${col.title}（改写线）"
        loadingChapters = false
    }

    LaunchedEffect(selectedCollection?.id, selectedCutoff?.docId) {
        val col = selectedCollection ?: run {
            characters = emptyList()
            return@LaunchedEffect
        }
        val loadedChars = withContext(Dispatchers.IO) {
            runCatching {
                host.externalKnowledgeService.listCutoffCharacters(
                    collectionId = col.id,
                    cutoffDocId = selectedCutoff?.docId,
                    limit = 20,
                )
            }.getOrDefault(emptyList())
        }
        characters = loadedChars
        if (loadedChars.isEmpty()) {
            identityMode = "ORIGINAL"
            selectedPlayerCanon = null
            selectedNpcIds.clear()
        } else {
            val currentPlayer = selectedPlayerCanon?.takeIf { cur -> loadedChars.any { it.nodeId == cur.nodeId } }
                ?: loadedChars.first()
            selectedPlayerCanon = currentPlayer
            selectedNpcIds.clear()
            loadedChars.filter { it.nodeId != currentPlayer.nodeId }.take(3).forEach {
                selectedNpcIds += it.nodeId
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
    ) {
        // 64dp 标准页头
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(palette.chrome)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityIconButton(
                onClick = onNavigateBack,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.theater_action_cancel),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(Res.string.theater_novel_wizard_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.theater_novel_wizard_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (embeddedInWidePane) {
                TheaterTagBadge(
                    text = stringResource(Res.string.theater_novel_wizard_fast_badge),
                    accent = domain.success,
                    icon = Icons.Rounded.AutoAwesome,
                )
            }
        }
        HorizontalDivider(color = palette.hairline)

        if (loadingCollections) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                InfinityCircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
            }
        } else if (collections.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = stringResource(Res.string.theater_novel_wizard_empty_library_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.theater_novel_wizard_empty_library_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    InfinityButton(
                        text = stringResource(Res.string.theater_action_cancel),
                        onClick = onNavigateBack,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Standard,
                    )
                }
            }
        } else {
            val activeCollection = selectedCollection ?: collections.first()
            val isWork = activeCollection.kind == "work"

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 1. 选择原著作品合集
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(Res.string.theater_novel_wizard_step1),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        BettboxListGroup {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(scheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (isWork) Icons.Rounded.AutoStories else Icons.AutoMirrored.Rounded.LibraryBooks,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = activeCollection.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val segments = buildList {
                                        add(stringResource(Res.string.theater_ext_meta_docs, activeCollection.documentCount))
                                        add(
                                            stringResource(
                                                if (activeCollection.vectorizedCount > 0) Res.string.theater_ext_meta_vector_ready
                                                else Res.string.theater_ext_meta_lexical_only,
                                            ),
                                        )
                                        if (activeCollection.nodeCount > 0) {
                                            add(stringResource(Res.string.theater_ext_meta_entities, activeCollection.nodeCount))
                                        }
                                    }
                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                        InfinityMetaLine(
                                            segments = segments,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (collections.size > 1) {
                                    InfinityButton(
                                        text = stringResource(Res.string.theater_novel_wizard_change_collection),
                                        onClick = { showCollectionPicker = true },
                                        variant = InfinityButtonVariant.Surface,
                                        size = InfinityButtonSize.Compact,
                                    )
                                }
                            }
                        }

                        InfinityTextField(
                            value = roomTitle,
                            onValueChange = { roomTitle = it.take(80) },
                            label = { Text(stringResource(Res.string.theater_novel_wizard_room_title_label)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // 2. 切入章节与防剧透策略（仅作品合集支持章节切入点）
                    if (isWork) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(Res.string.theater_novel_wizard_step2),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = InfinityShapeTokens.Large,
                                color = palette.card,
                                border = BorderStroke(0.75.dp, palette.hairline),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.BookmarkBorder,
                                            contentDescription = null,
                                            tint = domain.warning,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            val cut = selectedCutoff
                                            Text(
                                                text = if (cut != null) {
                                                    stringResource(Res.string.theater_ext_cutoff_set, cut.ordinal, cut.title)
                                                } else {
                                                    stringResource(Res.string.theater_ext_cutoff_unset)
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = when {
                                                    cut != null && cut.ordinal < chapters.size ->
                                                        stringResource(Res.string.theater_ext_cutoff_desc_range, cut.ordinal + 1, chapters.size)
                                                    cut != null -> stringResource(Res.string.theater_ext_cutoff_desc_end)
                                                    else -> stringResource(Res.string.theater_ext_cutoff_desc_unset)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        InfinityButton(
                                            text = stringResource(Res.string.theater_novel_wizard_pick_chapter),
                                            onClick = { showChapterPicker = true },
                                            variant = InfinityButtonVariant.Surface,
                                            size = InfinityButtonSize.Compact,
                                            icon = Icons.Rounded.ChevronRight,
                                        )
                                    }
                                    InfinitySegmentedControl(
                                        segments = listOf(
                                            InfinitySegment(
                                                StoryCanonSpoilerPolicy.STRICT_CUTOFF,
                                                stringResource(
                                                    if (embeddedInWidePane) Res.string.theater_ext_spoiler_strict_full
                                                    else Res.string.theater_ext_spoiler_strict,
                                                ),
                                            ),
                                            InfinitySegment(
                                                StoryCanonSpoilerPolicy.GM_BACKSTAGE_INERTIA,
                                                stringResource(
                                                    if (embeddedInWidePane) Res.string.theater_ext_spoiler_gm_inertia_full
                                                    else Res.string.theater_ext_spoiler_gm_inertia,
                                                ),
                                            ),
                                        ),
                                        selected = spoilerPolicy,
                                        onSelect = { spoilerPolicy = it },
                                        fillWidth = true,
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }

                    // 3. 你的身份与同场原著角色
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.theater_novel_wizard_step3),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            val activeCutoff = selectedCutoff
                            Text(
                                text = if (activeCutoff != null) {
                                    stringResource(Res.string.theater_novel_wizard_chars_hint_cutoff, activeCutoff.ordinal)
                                } else {
                                    stringResource(Res.string.theater_novel_wizard_chars_hint_all)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }

                        if (characters.isNotEmpty()) {
                            InfinitySegmentedControl(
                                segments = listOf(
                                    InfinitySegment("CANON", stringResource(Res.string.theater_novel_wizard_mode_canon)),
                                    InfinitySegment("ORIGINAL", stringResource(Res.string.theater_novel_wizard_mode_original)),
                                ),
                                selected = identityMode,
                                onSelect = { identityMode = it },
                                fillWidth = true,
                                compact = true,
                            )
                        }

                        if (identityMode == "CANON" && characters.isNotEmpty()) {
                            val charsScroll = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalFadingEdges(charsScroll)
                                    .horizontalScroll(charsScroll),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                characters.forEach { entity ->
                                    val chosen = entity.nodeId == selectedPlayerCanon?.nodeId
                                    InfinityFilterChip(
                                        selected = chosen,
                                        onClick = {
                                            selectedPlayerCanon = entity
                                            selectedNpcIds.remove(entity.nodeId)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (chosen) Icons.Rounded.Check else Icons.Rounded.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        },
                                        label = { Text(entity.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    )
                                }
                            }
                        } else {
                            if (characters.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.theater_novel_wizard_no_chars),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            InfinityTextField(
                                value = customPlayerName,
                                onValueChange = { customPlayerName = it.take(40) },
                                label = { Text(stringResource(Res.string.theater_novel_wizard_player_name_label)) },
                                placeholder = { Text(stringResource(Res.string.theater_novel_wizard_player_name_placeholder)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            InfinityTextField(
                                value = customPlayerDesc,
                                onValueChange = { customPlayerDesc = it.take(400) },
                                label = { Text(stringResource(Res.string.theater_novel_wizard_player_desc_label)) },
                                placeholder = { Text(stringResource(Res.string.theater_novel_wizard_player_desc_placeholder)) },
                                minLines = 2,
                                maxLines = 4,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Text(
                            text = stringResource(Res.string.theater_novel_wizard_cast_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        val npcCandidates = remember(characters, identityMode, selectedPlayerCanon) {
                            if (identityMode == "CANON" && selectedPlayerCanon != null) {
                                characters.filterNot { it.nodeId == selectedPlayerCanon?.nodeId }.take(8)
                            } else {
                                characters.take(8)
                            }
                        }
                        BettboxListGroup {
                            // 固定 GM 席位
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.SmartToy,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                        Text(
                                            text = stringResource(Res.string.theater_novel_wizard_gm_name),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                        Text(
                                            text = stringResource(Res.string.theater_novel_wizard_gm_desc),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                TheaterTagBadge(
                                    text = stringResource(Res.string.theater_novel_wizard_gm_badge),
                                    accent = scheme.primary,
                                )
                            }
                            npcCandidates.forEach { entity ->
                                InfinityGroupDivider()
                                val checked = entity.nodeId in selectedNpcIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                            Text(
                                                text = entity.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                            Text(
                                                text = stringResource(Res.string.theater_novel_wizard_npc_evidence, entity.evidenceCount),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    InfinitySwitch(
                                        checked = checked,
                                        onCheckedChange = { on ->
                                            if (on) {
                                                if (entity.nodeId !in selectedNpcIds) selectedNpcIds += entity.nodeId
                                            } else {
                                                selectedNpcIds.remove(entity.nodeId)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 固定底栏
            HorizontalDivider(color = palette.hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.chrome)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (embeddedInWidePane) {
                    Spacer(Modifier.weight(1f))
                }
                InfinityButton(
                    text = stringResource(Res.string.theater_action_cancel),
                    onClick = onNavigateBack,
                    enabled = !creating,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = if (embeddedInWidePane) Modifier else Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(
                        if (creating) Res.string.theater_novel_wizard_creating else Res.string.theater_novel_wizard_create_btn,
                    ),
                    onClick = {
                        if (creating) return@InfinityButton
                        creating = true
                        val finalTitle = roomTitle.trim().ifBlank { "${activeCollection.title}（改写线）" }
                        val cut = if (isWork) selectedCutoff else null
                        val playerName = if (identityMode == "CANON" && selectedPlayerCanon != null) {
                            selectedPlayerCanon!!.name
                        } else {
                            customPlayerName.trim().ifBlank { "穿书旅人" }
                        }
                        val playerDesc = if (identityMode == "CANON" && selectedPlayerCanon != null) {
                            "扮演《${activeCollection.title}》原著角色「${selectedPlayerCanon!!.name}」，" +
                                (cut?.let { "自第 ${it.ordinal} 篇「${it.title}」之后开启自由改写分支。" } ?: "在原著世界观中开启自由改写分支。")
                        } else {
                            customPlayerDesc.trim().ifBlank {
                                "踏入《${activeCollection.title}》世界的穿书者，将凭自己的选择改写既定走向。"
                            }
                        }
                        val gmSeat = StoryParticipantDraft.host()
                        val npcSeats = characters.filter { it.nodeId in selectedNpcIds }.map { entity ->
                            StoryParticipantDraft(
                                name = entity.name,
                                kind = StoryActorKind.CHARACTER,
                                description = "《${activeCollection.title}》原著登场角色「${entity.name}」（类型：${entity.type}）。请结合挂载的外部只读资料与当前分支互动自然演绎其言行。",
                            )
                        }
                        val externalConfig = StoryExternalKnowledgeConfig(
                            enabled = true,
                            graphEnabled = activeCollection.nodeCount > 0,
                            collections = listOf(
                                StoryExternalCollectionMount(
                                    collectionId = activeCollection.id,
                                    cutoffDocId = cut?.docId,
                                    cutoffOrdinal = cut?.ordinal,
                                ),
                            ),
                            spoilerPolicy = if (isWork) spoilerPolicy else StoryCanonSpoilerPolicy.STRICT_CUTOFF,
                        )
                        val scenario = StoryRoomScenario(
                            currentAct = cut?.let {
                                val cleanTitle = it.title.substringBeforeLast('.').ifBlank { it.title }
                                "第 ${it.ordinal} 篇：$cleanTitle"
                            } ?: activeCollection.title,
                            publicObjective = "自切入节点起自由行动，探索属于当前分支的新走向。",
                            premise = "基于只读挂载的原著《${activeCollection.title}》开启互动改写。当前分支已建立的对话、状态板与记忆永远优先于外部原著资料。",
                        )
                        val draft = StoryRoomDraft(
                            title = finalTitle,
                            participants = listOf(gmSeat) + npcSeats,
                            perspective = StoryPerspective.DIRECTOR,
                            spoilerLocked = false,
                            scheduling = StoryScheduling.GM_LED,
                            maxAutoReplies = 2,
                            inlinePlayerPersona = StoryInlinePlayerDraft(
                                name = playerName,
                                description = playerDesc,
                            ),
                            roomConfig = StoryRoomConfig(
                                externalKnowledge = externalConfig,
                            ),
                            scenario = scenario,
                        )
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) { host.roomManager.createRoom(draft) }
                            }.onSuccess { created ->
                                creating = false
                                onRoomCreated(created.sessionId)
                            }.onFailure { err ->
                                creating = false
                                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "创建剧场失败")
                            }
                        }
                    },
                    enabled = !creating,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = if (embeddedInWidePane) Modifier else Modifier.weight(1.3f),
                )
            }

            if (showCollectionPicker) {
                TheaterCompactOptionSheet(
                    show = true,
                    onDismiss = { showCollectionPicker = false },
                    title = stringResource(Res.string.theater_novel_wizard_step1),
                    centeredMaxWidth = 460.dp,
                ) {
                    BettboxListGroup {
                        collections.forEachIndexed { idx, col ->
                            if (idx > 0) InfinityGroupDivider()
                            TheaterPickerOptionRow(
                                label = col.title,
                                subtitle = stringResource(Res.string.theater_ext_meta_docs, col.documentCount),
                                leadingIcon = if (col.kind == "work") Icons.Rounded.AutoStories else Icons.AutoMirrored.Rounded.LibraryBooks,
                                selected = col.id == activeCollection.id,
                                onClick = {
                                    selectedCollection = col
                                    roomTitle = "${col.title}（改写线）"
                                    showCollectionPicker = false
                                },
                            )
                        }
                    }
                }
            }

            if (showChapterPicker) {
                TheaterChapterCutoffPickerDialog(
                    chapters = chapters,
                    selectedDocId = selectedCutoff?.docId,
                    loading = loadingChapters,
                    palette = palette,
                    onDismiss = { showChapterPicker = false },
                    onSelect = { chosen ->
                        selectedCutoff = chosen
                        showChapterPicker = false
                    },
                )
            }
        }
    }
}

/** 剧场外部资料双行开关行：64dp 下限等高，标题与副标题均采用单行渐隐横滑。 */
@Composable
private fun TheaterExternalSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        InfinitySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
