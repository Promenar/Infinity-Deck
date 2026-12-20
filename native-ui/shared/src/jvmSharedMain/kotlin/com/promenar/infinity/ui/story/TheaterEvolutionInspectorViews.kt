package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.context.StoryDiceLogItem
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.relation.StoryRelationEdge
import com.promenar.infinity.data.story.state.StoryProjectedStateBoard
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityDarkDomainColors
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_bookmarks_count_badge
import com.promenar.infinity.resources.theater_bookmarks_creator_agent
import com.promenar.infinity.resources.theater_bookmarks_creator_user
import com.promenar.infinity.resources.theater_bookmarks_current_badge
import com.promenar.infinity.resources.theater_bookmarks_default_act
import com.promenar.infinity.resources.theater_bookmarks_edit_cd
import com.promenar.infinity.resources.theater_bookmarks_empty
import com.promenar.infinity.resources.theater_bookmarks_empty_hint
import com.promenar.infinity.resources.theater_bookmarks_new_btn
import com.promenar.infinity.resources.theater_bookmarks_off_branch_badge
import com.promenar.infinity.resources.theater_bookmarks_restore_btn
import com.promenar.infinity.resources.theater_bookmarks_title
import com.promenar.infinity.resources.theater_chapter_compile_btn
import com.promenar.infinity.resources.theater_dice_badge_public
import com.promenar.infinity.resources.theater_dice_badge_secret
import com.promenar.infinity.resources.theater_dice_crit_failure
import com.promenar.infinity.resources.theater_dice_crit_success
import com.promenar.infinity.resources.theater_dice_default_reason
import com.promenar.infinity.resources.theater_dice_failure
import com.promenar.infinity.resources.theater_dice_filter_all
import com.promenar.infinity.resources.theater_dice_filter_critical
import com.promenar.infinity.resources.theater_dice_filter_public
import com.promenar.infinity.resources.theater_dice_filter_secret
import com.promenar.infinity.resources.theater_dice_hidden_banner_count
import com.promenar.infinity.resources.theater_dice_log_empty
import com.promenar.infinity.resources.theater_dice_log_title
import com.promenar.infinity.resources.theater_dice_log_total_badge
import com.promenar.infinity.resources.theater_dice_success
import com.promenar.infinity.resources.theater_portrait_override_anti_leak_hint
import com.promenar.infinity.resources.theater_portrait_override_batch_btn
import com.promenar.infinity.resources.theater_portrait_override_clear_slot_cd
import com.promenar.infinity.resources.theater_portrait_override_count_badge
import com.promenar.infinity.resources.theater_portrait_override_grid_title
import com.promenar.infinity.resources.theater_portrait_override_lightbox_btn
import com.promenar.infinity.resources.theater_portrait_override_restore_btn
import com.promenar.infinity.resources.theater_portrait_override_slot_default
import com.promenar.infinity.resources.theater_portrait_override_slot_fallback
import com.promenar.infinity.resources.theater_portrait_override_slot_library
import com.promenar.infinity.resources.theater_portrait_override_slot_tag
import com.promenar.infinity.resources.theater_relations_detail_badge
import com.promenar.infinity.resources.theater_relations_director_only_badge
import com.promenar.infinity.resources.theater_relations_empty
import com.promenar.infinity.resources.theater_relations_legend_friendly
import com.promenar.infinity.resources.theater_relations_legend_hostile
import com.promenar.infinity.resources.theater_relations_legend_secret
import com.promenar.infinity.resources.theater_relations_legend_trust
import com.promenar.infinity.resources.theater_relations_list_badge
import com.promenar.infinity.resources.theater_relations_locked_hint
import com.promenar.infinity.resources.theater_relations_matrix_badge
import com.promenar.infinity.resources.theater_relations_row_to_col
import com.promenar.infinity.resources.theater_relations_secret_badge
import com.promenar.infinity.resources.theater_relations_title
import com.promenar.infinity.resources.theater_relations_unset_label
import com.promenar.infinity.resources.theater_seat_portrait_label_field
import com.promenar.infinity.resources.theater_state_action_edit
import com.promenar.infinity.resources.theater_state_subtab_board
import com.promenar.infinity.resources.theater_state_subtab_bookmarks
import com.promenar.infinity.resources.theater_state_subtab_dice
import org.jetbrains.compose.resources.stringResource

/**
 * 检视器「状态」顶标签内嵌三段子切换：状态 | 判定 | 存档（严守 4 顶层标签不膨胀）。
 */
@Composable
internal fun TheaterStateInspectorHub(
    stateBoard: StoryProjectedStateBoard,
    rules: List<StoryStateRule>,
    diceLog: List<StoryDiceLogItem>,
    hiddenDiceCount: Int,
    bookmarks: List<StoryChapterBookmarkItem>,
    canCreateBookmark: Boolean,
    participants: List<SessionParticipantEntity>,
    playerDisplayName: String,
    isDirectorView: Boolean,
    isSpoilerLocked: Boolean,
    palette: TheaterObsidianPalette,
    onTogglePerspective: () -> Unit,
    onAddManualStateField: (
        target: StoryStateTarget,
        key: String,
        label: String,
        type: String,
        rawValue: String,
        meterMax: Double?,
        unit: String?,
        listItems: List<String>?,
        visibility: StoryStateFieldVisibility,
    ) -> Unit,
    onUpdateManualStateField: (
        sourceTarget: StoryStateTarget,
        fieldId: String,
        label: String,
        type: String,
        rawValue: String,
        meterMax: Double?,
        unit: String?,
        listItems: List<String>?,
        destTarget: StoryStateTarget?,
        visibility: StoryStateFieldVisibility?,
    ) -> Unit,
    onDeleteManualStateField: (sourceTarget: StoryStateTarget, fieldId: String) -> Unit,
    onReorderOrMoveManualStateField: (
        sourceTarget: StoryStateTarget,
        fieldId: String,
        destTarget: StoryStateTarget,
        targetIndex: Int,
        visibility: StoryStateFieldVisibility?,
        onFailureRollback: () -> Unit,
    ) -> Unit,
    onUpdateStateFieldVisibility: (
        sourceTarget: StoryStateTarget,
        fieldId: String,
        destTarget: StoryStateTarget,
        visibility: StoryStateFieldVisibility,
    ) -> Unit,
    onNarrowNpcPublicFields: (cardId: String, fieldIds: List<String>) -> Unit,
    onUpsertStateRule: (StoryStateRule) -> Unit,
    onRemoveStateRule: (String) -> Unit,
    onRequestCreateBookmark: () -> Unit,
    onRequestEditBookmark: (StoryChapterBookmarkItem) -> Unit,
    onRequestRestoreBookmark: (StoryChapterBookmarkItem) -> Unit,
    isDirectorParticipation: Boolean = false,
    onRequestCompileChapter: (() -> Unit)? = null,
    initialSubTab: TheaterStateSubTab = TheaterStateSubTab.BOARD,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    var activeSubTab by rememberSaveable { mutableStateOf(initialSubTab) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(TheaterStateSubTab.BOARD, stringResource(Res.string.theater_state_subtab_board)),
                    InfinitySegment(TheaterStateSubTab.DICE, stringResource(Res.string.theater_state_subtab_dice)),
                    InfinitySegment(TheaterStateSubTab.BOOKMARKS, stringResource(Res.string.theater_state_subtab_bookmarks)),
                ),
                selected = activeSubTab,
                onSelect = { activeSubTab = it },
                compact = true,
                fillWidth = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)

        AnimatedContent(
            targetState = activeSubTab,
            transitionSpec = {
                if (animationsEnabled) {
                    fadeIn(tween(InfinityMotion.DurationShort)) togetherWith
                        fadeOut(tween(InfinityMotion.DurationShort))
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "theater_state_subtab_content",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { subTab ->
            when (subTab) {
                TheaterStateSubTab.BOARD -> TheaterStateBoardTab(
                    stateBoard = stateBoard,
                    participants = participants,
                    playerDisplayName = playerDisplayName,
                    isDirectorView = isDirectorView,
                    isSpoilerLocked = isSpoilerLocked,
                    palette = palette,
                    onTogglePerspective = onTogglePerspective,
                    onAddManualStateField = onAddManualStateField,
                    onUpdateManualStateField = onUpdateManualStateField,
                    onDeleteManualStateField = onDeleteManualStateField,
                    onReorderOrMoveManualStateField = onReorderOrMoveManualStateField,
                    onUpdateStateFieldVisibility = onUpdateStateFieldVisibility,
                    onNarrowNpcPublicFields = onNarrowNpcPublicFields,
                    rules = rules,
                    onUpsertStateRule = onUpsertStateRule,
                    onRemoveStateRule = onRemoveStateRule,
                    isDirectorParticipation = isDirectorParticipation,
                    modifier = Modifier.fillMaxSize(),
                )
                TheaterStateSubTab.DICE -> TheaterDiceLogSubTab(
                    diceLog = diceLog,
                    hiddenDiceCount = hiddenDiceCount,
                    isDirectorView = isDirectorView,
                    isSpoilerLocked = isSpoilerLocked,
                    palette = palette,
                    onTogglePerspective = onTogglePerspective,
                    isDirectorParticipation = isDirectorParticipation,
                    modifier = Modifier.fillMaxSize(),
                )
                TheaterStateSubTab.BOOKMARKS -> TheaterBookmarksSubTab(
                    bookmarks = bookmarks,
                    canCreateBookmark = canCreateBookmark,
                    palette = palette,
                    onCreateBookmark = onRequestCreateBookmark,
                    onEditBookmark = onRequestEditBookmark,
                    onRestoreBookmark = onRequestRestoreBookmark,
                    onCompileChapter = onRequestCompileChapter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

// ============================================================================================
// #4 判定日志子页（导演全量明暗骰 + 玩家脱敏暗骰计数 + ≤ 55 目标值格式）
// ============================================================================================

@Composable
internal fun TheaterDiceLogSubTab(
    diceLog: List<StoryDiceLogItem>,
    hiddenDiceCount: Int,
    isDirectorView: Boolean,
    isSpoilerLocked: Boolean,
    palette: TheaterObsidianPalette,
    onTogglePerspective: () -> Unit,
    isDirectorParticipation: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    var selectedFilter by remember { mutableStateOf(TheaterDiceFilter.ALL) }

    val orderedRolls = remember(diceLog) { diceLog.asReversed() }
    val publicCount = remember(orderedRolls) { orderedRolls.count { !it.isSecret } }
    val secretCount = remember(orderedRolls) { orderedRolls.count { it.isSecret } }
    val criticalCount = remember(orderedRolls) {
        orderedRolls.count { it.critical == "SUCCESS" || it.critical == "FAILURE" }
    }
    val effectiveFilter = if (!isDirectorView && selectedFilter == TheaterDiceFilter.SECRET) {
        TheaterDiceFilter.ALL
    } else {
        selectedFilter
    }
    val filteredRolls = remember(orderedRolls, effectiveFilter) {
        filterDiceLog(orderedRolls, effectiveFilter)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.theater_dice_log_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                TheaterTagBadge(
                    text = stringResource(Res.string.theater_dice_log_total_badge, orderedRolls.size + hiddenDiceCount),
                    accent = scheme.primary,
                )
            }
            if (!isDirectorParticipation) {
                DirectorPerspectiveSegmentedSwitch(
                    isDirectorView = isDirectorView,
                    locked = isSpoilerLocked && !isDirectorView,
                    onSelectDirector = { wantDirector ->
                        if (wantDirector != isDirectorView) onTogglePerspective()
                    },
                )
            }
        }

        val filterScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(filterScroll)
                .horizontalScroll(filterScroll),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val filters = buildList {
                add(TheaterDiceFilter.ALL to stringResource(Res.string.theater_dice_filter_all, orderedRolls.size))
                add(TheaterDiceFilter.PUBLIC to stringResource(Res.string.theater_dice_filter_public, publicCount))
                if (isDirectorView) {
                    add(TheaterDiceFilter.SECRET to stringResource(Res.string.theater_dice_filter_secret, secretCount))
                }
                add(TheaterDiceFilter.CRITICAL to stringResource(Res.string.theater_dice_filter_critical, criticalCount))
            }
            filters.forEach { (filter, label) ->
                InfinityFilterChip(
                    selected = effectiveFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                )
            }
        }

        if (!isDirectorView && hiddenDiceCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.chip)
                    .border(0.5.dp, domain.warning.copy(alpha = 0.34f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(13.dp))
                Text(
                    text = stringResource(Res.string.theater_dice_hidden_banner_count, hiddenDiceCount),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (filteredRolls.isEmpty()) {
                item(key = "dice-empty") {
                    Text(
                        text = stringResource(Res.string.theater_dice_log_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(filteredRolls, key = { it.id }) { roll ->
                    TheaterDiceLogCard(item = roll, palette = palette)
                }
            }
        }
    }
}

@Composable
internal fun TheaterDiceLogCard(
    item: StoryDiceLogItem,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val outcomeTone = when {
        item.critical == "SUCCESS" || item.success == true -> domain.success
        item.critical == "FAILURE" || item.success == false -> scheme.error
        item.isSecret -> domain.warning
        else -> scheme.primary
    }
    val outcomeLabel = when {
        item.critical == "SUCCESS" -> stringResource(Res.string.theater_dice_crit_success)
        item.critical == "FAILURE" -> stringResource(Res.string.theater_dice_crit_failure)
        item.success == true -> stringResource(Res.string.theater_dice_success)
        item.success == false -> stringResource(Res.string.theater_dice_failure)
        else -> null
    }
    val timeText = remember(item.createdAt) {
        if (item.createdAt > 0L) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.createdAt))
        } else {
            ""
        }
    }
    val formulaText = remember(item.expression, item.total) {
        formatDiceFormula(item.expression, item.total)
    }
    val thresholdText = remember(item.dc, item.skillValue) {
        formatDiceThreshold(item.dc, item.skillValue)
    }
    val reasonText = item.reason?.takeIf(String::isNotBlank)
        ?: stringResource(Res.string.theater_dice_default_reason)
    val borderAccent = if (item.isSecret) domain.warning.copy(alpha = 0.42f) else palette.hairline

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, borderAccent),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(outcomeTone.copy(alpha = 0.85f)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (item.isSecret) Icons.Rounded.Lock else Icons.Rounded.Casino,
                        contentDescription = null,
                        tint = if (item.isSecret) domain.warning else outcomeTone,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = item.actorName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TheaterTagBadge(
                        text = stringResource(
                            if (item.isSecret) Res.string.theater_dice_badge_secret else Res.string.theater_dice_badge_public,
                        ),
                        accent = if (item.isSecret) domain.warning else scheme.primary,
                    )
                    Spacer(Modifier.weight(1f))
                    if (timeText.isNotEmpty()) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Text(
                    text = reasonText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityMetaLine(
                        segments = listOfNotNull(formulaText, thresholdText),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = InfinityMonospace,
                            fontFeatureSettings = "tnum",
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    if (outcomeLabel != null) {
                        TheaterTagBadge(text = outcomeLabel, accent = outcomeTone)
                    }
                }
            }
        }
    }
}

// ============================================================================================
// #7 命名章节存档点子页
// ============================================================================================

@Composable
internal fun TheaterBookmarksSubTab(
    bookmarks: List<StoryChapterBookmarkItem>,
    canCreateBookmark: Boolean,
    palette: TheaterObsidianPalette,
    onCreateBookmark: () -> Unit,
    onEditBookmark: (StoryChapterBookmarkItem) -> Unit,
    onRestoreBookmark: (StoryChapterBookmarkItem) -> Unit,
    onCompileChapter: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val sorted = remember(bookmarks) {
        bookmarks.sortedByDescending { it.createdAt }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.theater_bookmarks_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                TheaterTagBadge(
                    text = stringResource(Res.string.theater_bookmarks_count_badge, sorted.size),
                    accent = scheme.primary,
                )
            }
            if (onCompileChapter != null) {
                TheaterEvolutionPillButton(
                    label = stringResource(Res.string.theater_chapter_compile_btn),
                    icon = Icons.Rounded.AutoStories,
                    accent = scheme.primary,
                    filled = false,
                    enabled = canCreateBookmark,
                    onClick = onCompileChapter,
                )
            }
            TheaterEvolutionPillButton(
                label = stringResource(Res.string.theater_bookmarks_new_btn),
                icon = Icons.Rounded.BookmarkAdd,
                accent = scheme.primary,
                filled = true,
                enabled = canCreateBookmark,
                onClick = onCreateBookmark,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (sorted.isEmpty()) {
                item(key = "bookmarks-empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.theater_bookmarks_empty),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(Res.string.theater_bookmarks_empty_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                items(sorted, key = { it.id }) { bookmark ->
                    TheaterBookmarkCard(
                        bookmark = bookmark,
                        palette = palette,
                        onRestore = { onRestoreBookmark(bookmark) },
                        onEdit = { onEditBookmark(bookmark) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun TheaterBookmarkCard(
    bookmark: StoryChapterBookmarkItem,
    palette: TheaterObsidianPalette,
    onRestore: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val actBadge = bookmark.actLabel.trim().ifEmpty { stringResource(Res.string.theater_bookmarks_default_act) }
    val creatorLabel = when (bookmark.createdBy) {
        "USER" -> stringResource(Res.string.theater_bookmarks_creator_user)
        "AGENT" -> stringResource(Res.string.theater_bookmarks_creator_agent)
        else -> bookmark.createdBy
    }
    val timeText = remember(bookmark.createdAt) {
        if (bookmark.createdAt > 0L) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(bookmark.createdAt))
        } else {
            null
        }
    }
    val metaSegments = buildList {
        if (timeText != null) add(timeText)
        if (creatorLabel.isNotBlank()) add(creatorLabel)
        if (!bookmark.isOnActiveBranch && !bookmark.isCurrentHead) {
            add(stringResource(Res.string.theater_bookmarks_off_branch_badge))
        }
    }
    val previewText = bookmark.note?.takeIf(String::isNotBlank)
        ?: bookmark.messagePreview.takeIf(String::isNotBlank)
        ?: "—"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(
            0.75.dp,
            if (bookmark.isCurrentHead) scheme.primary.copy(alpha = 0.52f) else palette.hairline,
        ),
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = if (bookmark.isCurrentHead) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                TheaterTagBadge(
                    text = actBadge,
                    accent = if (bookmark.isCurrentHead) scheme.primary else domain.info,
                )
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (bookmark.isCurrentHead) {
                    TheaterTagBadge(
                        text = stringResource(Res.string.theater_bookmarks_current_badge),
                        accent = domain.success,
                        icon = Icons.Rounded.Check,
                    )
                }
            }
            if (metaSegments.isNotEmpty()) {
                InfinityMetaLine(
                    segments = metaSegments,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!bookmark.isCurrentHead) {
                    TheaterEvolutionPillButton(
                        label = stringResource(Res.string.theater_bookmarks_restore_btn),
                        icon = Icons.Rounded.History,
                        accent = scheme.primary,
                        onClick = onRestore,
                    )
                }
                Surface(
                    onClick = onEdit,
                    shape = InfinityShapeTokens.Chip,
                    color = palette.chip,
                    border = BorderStroke(0.5.dp, palette.hairline),
                ) {
                    Box(
                        modifier = Modifier.size(26.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(Res.string.theater_bookmarks_edit_cd),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================================
// #3 双向角色关系矩阵（≤6人）与按角色筛选列表（>6人）
// ============================================================================================

@Composable
internal fun TheaterRelationsSection(
    actors: List<TheaterRelationActorOption>,
    edges: List<StoryRelationEdge>,
    isDirectorView: Boolean,
    isSpoilerLocked: Boolean,
    palette: TheaterObsidianPalette,
    onRequestEditPair: (fromId: String, toId: String) -> Unit,
    initialSelectedPair: Pair<Int, Int>? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val animationsEnabled = rememberAnimationsEnabled()
    val useMatrix = shouldUseRelationMatrix(actors.size)
    val canEdit = !isSpoilerLocked && actors.size >= 2

    val defaultPair = remember(actors, edges, initialSelectedPair) {
        initialSelectedPair?.takeIf { (r, c) -> r in actors.indices && c in actors.indices && r != c }
            ?: run {
                val firstEdge = edges.firstOrNull()
                val r = firstEdge?.let { e -> actors.indexOfFirst { it.id == e.fromId } }?.takeIf { it >= 0 }
                val c = firstEdge?.let { e -> actors.indexOfFirst { it.id == e.toId } }?.takeIf { it >= 0 }
                if (r != null && c != null && r != c) r to c
                else if (actors.size >= 2) 0 to 1
                else null
            }
    }
    var selectedPair by remember(actors.map { it.id }) { mutableStateOf(defaultPair) }
    var selectedFocusActorId by remember(actors.map { it.id }) {
        mutableStateOf(actors.firstOrNull()?.id)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 顶部标题与编辑按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.theater_relations_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (actors.size >= 2) {
                        TheaterTagBadge(
                            text = stringResource(
                                if (useMatrix) Res.string.theater_relations_matrix_badge
                                else Res.string.theater_relations_list_badge,
                                actors.size,
                            ),
                            accent = scheme.primary,
                        )
                    }
                }
                if (isSpoilerLocked) {
                    Text(
                        text = stringResource(Res.string.theater_relations_locked_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (canEdit) {
                TheaterEvolutionPillButton(
                    label = stringResource(Res.string.theater_state_action_edit),
                    icon = Icons.Rounded.Edit,
                    accent = scheme.primary,
                    onClick = {
                        val pair = selectedPair
                        val fromId = if (useMatrix && pair != null) {
                            actors[pair.first].id
                        } else {
                            selectedFocusActorId ?: actors.first().id
                        }
                        val toId = if (useMatrix && pair != null) {
                            actors[pair.second].id
                        } else {
                            actors.firstOrNull { it.id != fromId }?.id ?: actors.last().id
                        }
                        onRequestEditPair(fromId, toId)
                    },
                )
            }
        }

        if (actors.size < 2) {
            Text(
                text = stringResource(Res.string.theater_relations_empty),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            return@Column
        }

        if (useMatrix) {
            val edgeMap = remember(edges) { edges.associateBy { it.fromId to it.toId } }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.75.dp, palette.hairline),
            ) {
                Column(
                    modifier = Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 列头
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.width(44.dp), contentAlignment = Alignment.CenterStart) {
                            Text(
                                text = stringResource(Res.string.theater_relations_row_to_col),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        actors.forEach { actor ->
                            Text(
                                text = actor.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // 矩阵行
                    actors.forEachIndexed { r, rowActor ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rowActor.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(44.dp),
                            )
                            actors.forEachIndexed { c, colActor ->
                                val edge = if (r == c) null else edgeMap[rowActor.id to colActor.id]
                                val isPrimary = selectedPair?.first == r && selectedPair?.second == c
                                val isSymmetric = selectedPair?.first == c && selectedPair?.second == r
                                TheaterMatrixScoreTile(
                                    edge = edge,
                                    isDiagonal = r == c,
                                    isSelected = isPrimary || isSymmetric,
                                    isPrimarySelected = isPrimary,
                                    palette = palette,
                                    onClick = if (r != c) {
                                        { selectedPair = r to c }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // 紧凑图例行
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RelationLegendDot(label = stringResource(Res.string.theater_relations_legend_trust), color = domain.success)
                        RelationLegendDot(label = stringResource(Res.string.theater_relations_legend_friendly), color = scheme.primary)
                        RelationLegendDot(label = stringResource(Res.string.theater_relations_legend_hostile), color = scheme.error)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(10.dp))
                            Text(
                                text = stringResource(Res.string.theater_relations_legend_secret),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 点选展开的双向详情卡
            val activePair = selectedPair?.takeIf { (r, c) -> r in actors.indices && c in actors.indices && r != c }
            AnimatedVisibility(
                visible = activePair != null,
                enter = if (animationsEnabled) {
                    expandVertically(tween(InfinityMotion.DurationMedium)) + fadeIn(tween(InfinityMotion.DurationShort))
                } else {
                    EnterTransition.None
                },
                exit = if (animationsEnabled) {
                    shrinkVertically(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort))
                } else {
                    ExitTransition.None
                },
            ) {
                if (activePair != null) {
                    val actorA = actors[activePair.first]
                    val actorB = actors[activePair.second]
                    val (forward, reverse) = resolveRelationPair(edges, actorA.id, actorB.id)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        contentColor = scheme.onSurface,
                        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.48f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                TheaterActorAvatar(
                                    name = actorA.name,
                                    avatarPath = actorA.avatarPath,
                                    avatarColor = actorA.avatarColor,
                                    seed = actorA.id,
                                    size = 24.dp,
                                )
                                Text(
                                    text = actorA.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                TheaterActorAvatar(
                                    name = actorB.name,
                                    avatarPath = actorB.avatarPath,
                                    avatarColor = actorB.avatarColor,
                                    seed = actorB.id,
                                    size = 24.dp,
                                )
                                Text(
                                    text = actorB.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.weight(1f))
                                TheaterTagBadge(
                                    text = stringResource(Res.string.theater_relations_detail_badge),
                                    accent = scheme.primary,
                                )
                            }

                            TheaterBidirectionalEdgeBlock(
                                fromName = actorA.name,
                                toName = actorB.name,
                                edge = forward,
                                palette = palette,
                                onClick = if (canEdit) ({ onRequestEditPair(actorA.id, actorB.id) }) else null,
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                            TheaterBidirectionalEdgeBlock(
                                fromName = actorB.name,
                                toName = actorA.name,
                                edge = reverse,
                                palette = palette,
                                onClick = if (canEdit) ({ onRequestEditPair(actorB.id, actorA.id) }) else null,
                            )
                        }
                    }
                }
            }
        } else {
            // > 6 人：角色筛选条 + 双向关系卡列表
            val focusActor = actors.firstOrNull { it.id == selectedFocusActorId } ?: actors.first()
            val chipScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalFadingEdges(chipScroll)
                    .horizontalScroll(chipScroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                actors.forEach { actor ->
                    InfinityFilterChip(
                        selected = actor.id == focusActor.id,
                        onClick = { selectedFocusActorId = actor.id },
                        label = { Text(actor.name, maxLines = 1, softWrap = false) },
                    )
                }
            }

            val others = actors.filterNot { it.id == focusActor.id }
            others.forEach { other ->
                val (outgoing, incoming) = resolveRelationPair(edges, focusActor.id, other.id)
                TheaterPairedRelationCard(
                    focusActor = focusActor,
                    otherActor = other,
                    outgoing = outgoing,
                    incoming = incoming,
                    palette = palette,
                    onClick = if (canEdit) ({ onRequestEditPair(focusActor.id, other.id) }) else null,
                )
            }
        }
    }
}

@Composable
private fun TheaterMatrixScoreTile(
    edge: StoryRelationEdge?,
    isDiagonal: Boolean,
    isSelected: Boolean,
    isPrimarySelected: Boolean,
    palette: TheaterObsidianPalette,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val score = edge?.attitude
    val isSecret = edge?.visibility in setOf(StoryStateFieldVisibility.GM_ONLY, StoryStateFieldVisibility.ACTOR_SECRET)
    val toneColor = when {
        score == null -> Color.Transparent
        score >= 50 -> domain.success
        score >= 15 -> scheme.primary
        score <= -15 -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    val bg = when {
        score == null -> palette.chip.copy(alpha = if (isDiagonal) 0.45f else 0.60f)
        score >= 50 || score >= 15 || score <= -15 -> toneColor.copy(alpha = if (palette.isDark) 0.18f else 0.13f)
        else -> palette.chip
    }
    val border = when {
        isPrimarySelected -> BorderStroke(1.5.dp, scheme.primary)
        isSelected -> BorderStroke(1.dp, scheme.primary.copy(alpha = 0.52f))
        score != null -> BorderStroke(0.5.dp, toneColor.copy(alpha = 0.28f))
        else -> BorderStroke(0.5.dp, palette.hairline.copy(alpha = 0.5f))
    }
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(bg)
            .border(border, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (score == null) "—" else formatAttitudeScore(score),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (score != null && abs(score) >= 30) FontWeight.SemiBold else FontWeight.Medium,
            color = if (score == null) scheme.onSurfaceVariant.copy(alpha = 0.45f) else toneColor,
            maxLines = 1,
            softWrap = false,
        )
        if (isSecret) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = stringResource(Res.string.theater_relations_secret_badge),
                tint = domain.warning,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(9.dp),
            )
        }
    }
}

@Composable
private fun RelationLegendDot(label: String, color: Color) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun TheaterBidirectionalEdgeBlock(
    fromName: String,
    toName: String,
    edge: StoryRelationEdge?,
    palette: TheaterObsidianPalette,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val score = edge?.attitude ?: 0
    val isSecret = edge?.visibility in setOf(StoryStateFieldVisibility.GM_ONLY, StoryStateFieldVisibility.ACTOR_SECRET)
    val tone = when {
        edge == null -> scheme.onSurfaceVariant
        score >= 50 -> domain.success
        score >= 15 -> scheme.primary
        score <= -15 -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "$fromName → $toName",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            TheaterTagBadge(
                text = edge?.label ?: stringResource(Res.string.theater_relations_unset_label),
                accent = tone,
            )
            if (isSecret) {
                TheaterTagBadge(
                    text = stringResource(Res.string.theater_relations_secret_badge),
                    accent = domain.warning,
                    icon = Icons.Rounded.Lock,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (edge == null) "—" else formatAttitudeScore(score),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = tone,
                maxLines = 1,
                softWrap = false,
            )
        }
        TheaterBipolarAttitudeBar(score = score, tone = tone, trackColor = palette.hairline)
        if (!edge?.note.isNullOrBlank()) {
            Text(
                text = edge!!.note!!,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TheaterPairedRelationCard(
    focusActor: TheaterRelationActorOption,
    otherActor: TheaterRelationActorOption,
    outgoing: StoryRelationEdge?,
    incoming: StoryRelationEdge?,
    palette: TheaterObsidianPalette,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Large)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TheaterActorAvatar(
                    name = otherActor.name,
                    avatarPath = otherActor.avatarPath,
                    avatarColor = otherActor.avatarColor,
                    seed = otherActor.id,
                    size = 30.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherActor.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = otherActor.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
            TheaterCompactDirectionRow(
                directionText = "${focusActor.name} → ${otherActor.name}",
                edge = outgoing,
                palette = palette,
            )
            TheaterCompactDirectionRow(
                directionText = "${otherActor.name} → ${focusActor.name}",
                edge = incoming,
                palette = palette,
            )
        }
    }
}

@Composable
private fun TheaterCompactDirectionRow(
    directionText: String,
    edge: StoryRelationEdge?,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val score = edge?.attitude ?: 0
    val isSecret = edge?.visibility in setOf(StoryStateFieldVisibility.GM_ONLY, StoryStateFieldVisibility.ACTOR_SECRET)
    val tone = when {
        edge == null -> scheme.onSurfaceVariant
        score >= 50 -> domain.success
        score >= 15 -> scheme.primary
        score <= -15 -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = directionText,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            TheaterTagBadge(
                text = edge?.label ?: stringResource(Res.string.theater_relations_unset_label),
                accent = tone,
            )
            if (isSecret) {
                TheaterTagBadge(
                    text = stringResource(Res.string.theater_relations_director_only_badge),
                    accent = domain.warning,
                    icon = Icons.Rounded.Lock,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (edge == null) "—" else formatAttitudeScore(score),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = tone,
                maxLines = 1,
                softWrap = false,
            )
        }
        TheaterBipolarAttitudeBar(score = score, tone = tone, trackColor = palette.hairline)
    }
}

@Composable
internal fun TheaterBipolarAttitudeBar(
    score: Int,
    tone: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = score.coerceIn(-100, 100) / 100f
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = radius)
        val centerX = size.width / 2f
        val barWidth = (size.width / 2f) * abs(clamped)
        if (barWidth > 0.5f) {
            val left = if (clamped >= 0f) centerX else centerX - barWidth
            drawRoundRect(
                color = tone,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = radius,
            )
        }
        drawRect(
            color = tone.copy(alpha = 0.5f),
            topLeft = Offset(centerX - 0.75.dp.toPx(), 0f),
            size = Size(1.5.dp.toPx(), size.height),
        )
    }
}

// ============================================================================================
// #6 房间立绘多情绪覆盖槽 4×2 网格卡
// ============================================================================================

@Composable
internal fun TheaterRoomPortraitOverrideCard(
    overrideManifest: StoryPortraitManifest?,
    overrideLabel: String,
    hasAnyPreviewAsset: Boolean,
    busy: Boolean,
    palette: TheaterObsidianPalette,
    onLabelChange: (String) -> Unit,
    onPickSlot: (StoryMood?) -> Unit,
    onClearSlot: (StoryMood?) -> Unit,
    onRestoreLibrary: () -> Unit,
    onBatchImport: () -> Unit,
    onOpenLightbox: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val slots = remember(overrideManifest) { buildRoomOverrideSlotEntries(overrideManifest) }
    val configuredCount = remember(slots) { slots.count { it.asset != null } }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.theater_portrait_override_grid_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                if (configuredCount > 0) {
                    TheaterTagBadge(
                        text = stringResource(Res.string.theater_portrait_override_count_badge, configuredCount),
                        accent = domain.warning,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (configuredCount > 0) {
                    TheaterEvolutionPillButton(
                        label = stringResource(Res.string.theater_portrait_override_restore_btn),
                        icon = Icons.Rounded.Refresh,
                        accent = scheme.onSurfaceVariant,
                        enabled = !busy,
                        onClick = onRestoreLibrary,
                    )
                }
            }

            // 防穿帮提示条（严格单行）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(scheme.primary.copy(alpha = if (palette.isDark) 0.12f else 0.08f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                Text(
                    text = stringResource(Res.string.theater_portrait_override_anti_leak_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (configuredCount > 0) {
                InfinityTextField(
                    value = overrideLabel,
                    onValueChange = { onLabelChange(it.take(120)) },
                    label = { Text(stringResource(Res.string.theater_seat_portrait_label_field)) },
                    singleLine = true,
                    compact = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 4×2 情绪覆盖槽网格
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                slots.chunked(4).forEach { rowSlots ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        rowSlots.forEach { slot ->
                            TheaterPortraitOverrideSlotTile(
                                entry = slot,
                                hasOverridePack = configuredCount > 0,
                                busy = busy,
                                palette = palette,
                                onPick = { onPickSlot(slot.mood) },
                                onClear = { onClearSlot(slot.mood) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.theater_portrait_override_batch_btn),
                    onClick = onBatchImport,
                    enabled = !busy,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Collections,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_portrait_override_lightbox_btn),
                    onClick = onOpenLightbox,
                    enabled = hasAnyPreviewAsset && !busy,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Fullscreen,
                )
            }
        }
    }
}

@Composable
private fun TheaterPortraitOverrideSlotTile(
    entry: TheaterPortraitSlotEntry,
    hasOverridePack: Boolean,
    busy: Boolean,
    palette: TheaterObsidianPalette,
    onPick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val shape = RoundedCornerShape(10.dp)
    val slotLabel = if (entry.mood == null) {
        stringResource(Res.string.theater_portrait_override_slot_default)
    } else {
        stringResource(storyMoodLabelRes(entry.mood.key))
    }
    val filled = entry.asset != null
    val clearCd = stringResource(Res.string.theater_portrait_override_clear_slot_cd, slotLabel)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.76f)
                .clip(shape)
                .background(if (filled) InfinityObsidianSolidContainer else palette.chip)
                .border(
                    width = if (filled) 1.dp else 0.65.dp,
                    color = if (filled) domain.warning.copy(alpha = 0.65f) else palette.hairline,
                    shape = shape,
                )
                .clickable(enabled = !busy, role = Role.Button, onClick = onPick),
            contentAlignment = Alignment.Center,
        ) {
            if (entry.asset != null) {
                TheaterPortraitMediaSurface(
                    asset = entry.asset,
                    contentDescription = slotLabel,
                    playMotion = false,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(InfinityPureBlack.copy(alpha = 0.72f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.theater_portrait_override_slot_tag),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = InfinityDarkDomainColors.warning,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(InfinityPureBlack.copy(alpha = 0.72f))
                        .clickable(enabled = !busy, role = Role.Button, onClick = onClear)
                        .semantics { contentDescription = clearCd },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = InfinityPureWhite,
                        modifier = Modifier.size(11.dp),
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(
                            if (hasOverridePack) {
                                Res.string.theater_portrait_override_slot_fallback
                            } else {
                                Res.string.theater_portrait_override_slot_library
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        Text(
            text = slotLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (filled) FontWeight.SemiBold else FontWeight.Normal,
            color = if (filled) scheme.onSurface else scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}
