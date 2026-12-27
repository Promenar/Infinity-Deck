package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.isArchivedOnBranch
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID
import com.promenar.infinity.data.story.state.StoryProjectedCard
import com.promenar.infinity.data.story.state.StoryProjectedField
import com.promenar.infinity.data.story.state.StoryProjectedStateBoard
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.state_clock_active
import com.promenar.infinity.resources.state_clock_cancelled
import com.promenar.infinity.resources.state_clock_triggered
import com.promenar.infinity.resources.theater_action_delete
import com.promenar.infinity.resources.theater_action_save
import com.promenar.infinity.resources.theater_rules_delete_message
import com.promenar.infinity.resources.theater_rules_delete_title
import com.promenar.infinity.resources.theater_state_action_add_short
import com.promenar.infinity.resources.theater_state_action_done
import com.promenar.infinity.resources.theater_state_action_edit
import com.promenar.infinity.resources.theater_state_add_field
import com.promenar.infinity.resources.theater_state_add_to_section_cd
import com.promenar.infinity.resources.theater_state_board_title
import com.promenar.infinity.resources.theater_state_clock_current_label
import com.promenar.infinity.resources.theater_state_clock_deadline_label
import com.promenar.infinity.resources.theater_state_clock_deadline_placeholder
import com.promenar.infinity.resources.theater_state_clock_gm_section
import com.promenar.infinity.resources.theater_state_clock_max_label
import com.promenar.infinity.resources.theater_state_clock_trigger_label
import com.promenar.infinity.resources.theater_state_clock_trigger_placeholder
import com.promenar.infinity.resources.theater_state_delete_confirm_btn
import com.promenar.infinity.resources.theater_state_delete_confirm_message
import com.promenar.infinity.resources.theater_state_delete_confirm_title
import com.promenar.infinity.resources.theater_state_delete_field_cd
import com.promenar.infinity.resources.theater_state_drag_handle_cd
import com.promenar.infinity.resources.theater_state_drop_hint_actor
import com.promenar.infinity.resources.theater_state_drop_hint_player
import com.promenar.infinity.resources.theater_state_drop_hint_public
import com.promenar.infinity.resources.theater_state_edit_empty_drop
import com.promenar.infinity.resources.theater_state_edit_field_title
import com.promenar.infinity.resources.theater_state_edit_title
import com.promenar.infinity.resources.theater_state_empty
import com.promenar.infinity.resources.theater_state_empty_player
import com.promenar.infinity.resources.theater_state_field_name_label
import com.promenar.infinity.resources.theater_state_field_name_placeholder
import com.promenar.infinity.resources.theater_state_filter_all
import com.promenar.infinity.resources.theater_state_filter_player
import com.promenar.infinity.resources.theater_state_filter_scene
import com.promenar.infinity.resources.theater_state_gm_legacy_scope_note
import com.promenar.infinity.resources.theater_state_group_actor_player
import com.promenar.infinity.resources.theater_state_group_actor_secret
import com.promenar.infinity.resources.theater_state_group_gm_only
import com.promenar.infinity.resources.theater_state_group_public
import com.promenar.infinity.resources.theater_state_hidden_count
import com.promenar.infinity.resources.theater_state_hidden_gm_only_count
import com.promenar.infinity.resources.theater_state_inventory_count
import com.promenar.infinity.resources.theater_state_inventory_name_placeholder
import com.promenar.infinity.resources.theater_state_inventory_note_placeholder
import com.promenar.infinity.resources.theater_state_list_add_item
import com.promenar.infinity.resources.theater_state_list_count_tag
import com.promenar.infinity.resources.theater_state_list_item_placeholder
import com.promenar.infinity.resources.theater_state_list_items_header
import com.promenar.infinity.resources.theater_state_list_remove_item_cd
import com.promenar.infinity.resources.theater_state_meter_max_label
import com.promenar.infinity.resources.theater_state_narrow_npc_action
import com.promenar.infinity.resources.theater_state_narrow_npc_confirm
import com.promenar.infinity.resources.theater_state_narrow_npc_desc
import com.promenar.infinity.resources.theater_state_narrow_npc_title
import com.promenar.infinity.resources.theater_state_npc_actor_player_scope_note
import com.promenar.infinity.resources.theater_state_npc_mixed_scope_note
import com.promenar.infinity.resources.theater_state_npc_public_scope_note
import com.promenar.infinity.resources.theater_state_npc_tiered_scope_note
import com.promenar.infinity.resources.theater_state_number_value_label
import com.promenar.infinity.resources.theater_state_owner_label
import com.promenar.infinity.resources.theater_state_perm_actor
import com.promenar.infinity.resources.theater_state_perm_actor_player
import com.promenar.infinity.resources.theater_state_perm_gm
import com.promenar.infinity.resources.theater_state_perm_hint_actor
import com.promenar.infinity.resources.theater_state_perm_hint_actor_player
import com.promenar.infinity.resources.theater_state_perm_hint_gm
import com.promenar.infinity.resources.theater_state_perm_hint_player
import com.promenar.infinity.resources.theater_state_perm_hint_public
import com.promenar.infinity.resources.theater_state_perm_player
import com.promenar.infinity.resources.theater_state_perm_public
import com.promenar.infinity.resources.theater_state_perm_widen_warning
import com.promenar.infinity.resources.theater_state_perspective_director
import com.promenar.infinity.resources.theater_state_perspective_player
import com.promenar.infinity.resources.theater_state_player_card_default
import com.promenar.infinity.resources.theater_state_player_scope_note
import com.promenar.infinity.resources.theater_state_shared_scope_note
import com.promenar.infinity.resources.theater_state_shared_title
import com.promenar.infinity.resources.theater_state_text_value_label
import com.promenar.infinity.resources.theater_state_type_clock
import com.promenar.infinity.resources.theater_state_type_inventory
import com.promenar.infinity.resources.theater_state_type_label
import com.promenar.infinity.resources.theater_state_type_list
import com.promenar.infinity.resources.theater_state_type_meter
import com.promenar.infinity.resources.theater_state_type_number
import com.promenar.infinity.resources.theater_state_type_text
import com.promenar.infinity.resources.theater_state_unit_label
import com.promenar.infinity.resources.theater_state_unit_placeholder
import com.promenar.infinity.resources.theater_state_value_label
import com.promenar.infinity.resources.theater_state_vis_short_actor
import com.promenar.infinity.resources.theater_state_vis_short_actor_player
import com.promenar.infinity.resources.theater_state_vis_short_gm
import com.promenar.infinity.resources.theater_state_vis_short_player
import com.promenar.infinity.resources.theater_state_vis_short_public
import com.promenar.infinity.resources.theater_state_visibility_label
import com.promenar.infinity.resources.theater_state_widen_drop_confirm
import com.promenar.infinity.resources.theater_state_widen_drop_message
import com.promenar.infinity.resources.theater_state_widen_drop_title
import org.jetbrains.compose.resources.stringResource

internal enum class TheaterStateFieldBucket {
    PUBLIC,
    PLAYER_PRIVATE,
    ACTOR_PLAYER,
    ACTOR_SECRET,
    GM_ONLY,
}

internal fun classifyProjectedStateField(
    field: StoryProjectedField,
    cardOwnerId: String?,
    isDirectorView: Boolean,
): TheaterStateFieldBucket {
    if (field.acl.visibility == StoryVisibility.PUBLIC) {
        return TheaterStateFieldBucket.PUBLIC
    }
    if (!isDirectorView) {
        return when (cardOwnerId) {
            STORY_PLAYER_OWNER_ID -> TheaterStateFieldBucket.PLAYER_PRIVATE
            null -> TheaterStateFieldBucket.GM_ONLY
            else -> TheaterStateFieldBucket.ACTOR_PLAYER
        }
    }
    val audience = field.acl.visibleTo.orEmpty().toSet()
    return when {
        cardOwnerId == STORY_PLAYER_OWNER_ID -> {
            if ("PLAYER" in audience) TheaterStateFieldBucket.PLAYER_PRIVATE else TheaterStateFieldBucket.GM_ONLY
        }
        cardOwnerId != null && cardOwnerId in audience && "PLAYER" in audience -> TheaterStateFieldBucket.ACTOR_PLAYER
        cardOwnerId != null && cardOwnerId in audience -> TheaterStateFieldBucket.ACTOR_SECRET
        "PLAYER" in audience -> TheaterStateFieldBucket.PLAYER_PRIVATE
        else -> TheaterStateFieldBucket.GM_ONLY
    }
}

internal fun TheaterStateFieldBucket.toFieldVisibility(): StoryStateFieldVisibility = when (this) {
    TheaterStateFieldBucket.PUBLIC -> StoryStateFieldVisibility.PUBLIC
    TheaterStateFieldBucket.PLAYER_PRIVATE -> StoryStateFieldVisibility.PLAYER_PRIVATE
    TheaterStateFieldBucket.ACTOR_PLAYER -> StoryStateFieldVisibility.ACTOR_PLAYER
    TheaterStateFieldBucket.ACTOR_SECRET -> StoryStateFieldVisibility.ACTOR_SECRET
    TheaterStateFieldBucket.GM_ONLY -> StoryStateFieldVisibility.GM_ONLY
}

internal fun isWideningToPublic(
    currentBucket: TheaterStateFieldBucket,
    targetVisibility: StoryStateFieldVisibility,
): Boolean = currentBucket != TheaterStateFieldBucket.PUBLIC && targetVisibility == StoryStateFieldVisibility.PUBLIC

internal fun defaultManualFieldVisibility(target: StoryStateTarget): StoryStateFieldVisibility = when (target) {
    StoryStateTarget.Shared -> StoryStateFieldVisibility.PUBLIC
    StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> StoryStateFieldVisibility.PLAYER_PRIVATE
    is StoryStateTarget.Card -> StoryStateFieldVisibility.ACTOR_PLAYER
}

internal fun allowedFieldVisibilities(target: StoryStateTarget): List<StoryStateFieldVisibility> = when (target) {
    StoryStateTarget.Shared -> listOf(StoryStateFieldVisibility.PUBLIC)
    StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> listOf(
        StoryStateFieldVisibility.PLAYER_PRIVATE,
        StoryStateFieldVisibility.GM_ONLY,
    )
    is StoryStateTarget.Card -> listOf(
        StoryStateFieldVisibility.ACTOR_PLAYER,
        StoryStateFieldVisibility.ACTOR_SECRET,
        StoryStateFieldVisibility.PUBLIC,
        StoryStateFieldVisibility.GM_ONLY,
    )
}

internal fun nextQuickFieldVisibility(
    target: StoryStateTarget,
    current: StoryStateFieldVisibility,
): StoryStateFieldVisibility? {
    val options = allowedFieldVisibilities(target)
    if (options.size <= 1) return null
    val idx = options.indexOf(current)
    return options[(idx + 1) % options.size]
}

internal fun formatStateFieldCompactSummary(field: StoryProjectedField): String = when (field.type) {
    "meter" -> {
        val obj = field.value as? JsonObject
        val cur = obj?.get("current")?.jsonPrimitive?.doubleOrNull ?: 0.0
        val max = (obj?.get("max")?.jsonPrimitive?.doubleOrNull ?: 100.0).coerceAtLeast(1.0)
        "${formatStateNumber(cur)} / ${formatStateNumber(max)}${field.unit.orEmpty()}"
    }
    "list" -> {
        val items = (field.value as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        items.joinToString("、")
    }
    "inventory" -> formatInventoryCompactSummary(parseInventoryItems(field.value))
    "clock" -> parseClockValue(field.value)?.let(::formatClockCompactSummary).orEmpty()
    else -> {
        val text = when (val v = field.value) {
            is JsonPrimitive -> v.contentOrNull.orEmpty()
            else -> v.toString()
        }
        text + field.unit.orEmpty()
    }
}

/** 当前活跃分支可见的席位集合：排除已退场移除或尚未在当前分支入场的未来角色。 */
internal fun visibleBranchStateParticipants(
    participants: List<SessionParticipantEntity>,
): List<SessionParticipantEntity> = participants.filterNot { seat ->
    val profile = seat.profile()
    profile.retired || profile.notYetJoinedOnBranch
}

/** 过滤当前活跃分支可见的角色状态卡：与当前分支可见席位对齐，排除未入场/已退场未来角色与无字段的归档/主持人残留卡。 */
internal fun visibleBranchActorStateCards(
    cards: List<StoryProjectedCard>,
    participants: List<SessionParticipantEntity>,
): List<StoryProjectedCard> {
    val visibleSeatsById = visibleBranchStateParticipants(participants).associateBy { it.id }
    return cards.filter { card ->
        if (card.ownerId == STORY_PLAYER_OWNER_ID) return@filter false
        val seat = visibleSeatsById[card.ownerId] ?: return@filter false
        val hasFields = card.partition.fields.isNotEmpty() || card.partition.hiddenFieldCount > 0
        when {
            seat.kind == "GM" -> hasFields
            seat.isArchivedOnBranch() -> hasFields
            else -> true
        }
    }
}

/** 校验当前选中的状态面板筛选 Chip：若目标角色在分支/存档回溯后不可见，则立即平滑回落至「全部」。 */
internal fun resolveStateBoardFilter(
    selectedFilter: String,
    hasPlayerCard: Boolean,
    visibleActorCards: List<StoryProjectedCard>,
): String {
    val valid = selectedFilter == "ALL" ||
        selectedFilter == "SCENE" ||
        (hasPlayerCard && selectedFilter == STORY_PLAYER_CARD_ID) ||
        visibleActorCards.any { it.ownerId == selectedFilter }
    return if (valid) selectedFilter else "ALL"
}

private fun formatStateNumber(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

private data class FieldEditorRequest(
    val isCreate: Boolean,
    val sourceTarget: StoryStateTarget,
    val field: StoryProjectedField? = null,
    val currentBucket: TheaterStateFieldBucket? = null,
)

private data class DeleteFieldConfirm(
    val sourceTarget: StoryStateTarget,
    val fieldId: String,
    val label: String,
)

private data class WidenDropConfirm(
    val result: TheaterStateDragDropResult,
    val fieldLabel: String,
)

private data class WidenVisibilityConfirm(
    val sourceTarget: StoryStateTarget,
    val field: StoryProjectedField,
    val targetVisibility: StoryStateFieldVisibility,
)

private data class NarrowNpcPublicRequest(
    val cardId: String,
    val actorName: String,
    val publicFields: List<StoryProjectedField>,
)

private data class QuickInventoryEditRequest(
    val sourceTarget: StoryStateTarget,
    val field: StoryProjectedField,
    val visibilityLabel: String,
)

@Composable
internal fun TheaterStateBoardTab(
    stateBoard: StoryProjectedStateBoard,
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
    rules: List<StoryStateRule> = emptyList(),
    onUpsertStateRule: (StoryStateRule) -> Unit = {},
    onRemoveStateRule: (String) -> Unit = {},
    isDirectorParticipation: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()
    val visibleParticipants = remember(participants) { visibleBranchStateParticipants(participants) }
    val participantsById = remember(visibleParticipants) { visibleParticipants.associateBy { it.id } }
    val nonGmSeats = remember(visibleParticipants) { visibleParticipants.filter { it.kind != "GM" && it.isActiveOnBranch() } }
    val playerCard = remember(stateBoard.cards) {
        stateBoard.cards.firstOrNull { it.ownerId == STORY_PLAYER_OWNER_ID }
    }
    val actorCards = remember(stateBoard.cards, visibleParticipants) {
        visibleBranchActorStateCards(stateBoard.cards, visibleParticipants)
    }
    val playerCardDefaultTitle = stringResource(Res.string.theater_state_player_card_default)
    val playerCardTitle = if (playerDisplayName.isNotBlank()) {
        "$playerCardDefaultTitle ($playerDisplayName)"
    } else {
        playerCardDefaultTitle
    }
    val sharedDefaultTitle = stringResource(Res.string.theater_state_shared_title)
    val sharedTitle = stateBoard.shared.title
        .takeUnless { it.isBlank() || it == "公共状态" || it == "公共场景" }
        ?: sharedDefaultTitle

    var selectedFilter by remember { mutableStateOf("ALL") }
    var isEditMode by remember { mutableStateOf(false) }
    var editorRequest by remember { mutableStateOf<FieldEditorRequest?>(null) }
    var deleteConfirm by remember { mutableStateOf<DeleteFieldConfirm?>(null) }
    var widenDropConfirm by remember { mutableStateOf<WidenDropConfirm?>(null) }
    var widenVisConfirm by remember { mutableStateOf<WidenVisibilityConfirm?>(null) }
    var narrowNpcRequest by remember { mutableStateOf<NarrowNpcPublicRequest?>(null) }
    var quickInventoryEdit by remember { mutableStateOf<QuickInventoryEditRequest?>(null) }
    var editingRuleSheetOpen by remember { mutableStateOf(false) }
    var editingRuleTarget by remember { mutableStateOf<StoryStateRule?>(null) }
    var deleteRuleConfirm by remember { mutableStateOf<StoryStateRule?>(null) }

    val ruleFieldOptions = remember(stateBoard, visibleParticipants, sharedTitle, playerCardTitle, isDirectorView) {
        collectRuleFieldOptions(stateBoard, visibleParticipants, sharedTitle, playerCardTitle, isDirectorView)
    }

    val quickAdjustInventory: (StoryStateTarget, StoryProjectedField, Int, Double) -> Unit =
        { target, field, itemIdx, delta ->
            val currentItems = parseInventoryItems(field.value).toMutableList()
            if (itemIdx in currentItems.indices) {
                val targetItem = currentItems[itemIdx]
                val nextQty = targetItem.qty + delta
                if (nextQty <= 0.0) {
                    currentItems.removeAt(itemIdx)
                } else {
                    currentItems[itemIdx] = targetItem.copy(qty = nextQty)
                }
                onUpdateManualStateField(
                    target,
                    field.id,
                    field.label,
                    field.type,
                    buildInventoryJson(currentItems).toString(),
                    null,
                    null,
                    null,
                    null,
                    null,
                )
            }
        }

    LaunchedEffect(isDirectorView) {
        if (!isDirectorView) {
            isEditMode = false
            editorRequest = null
            deleteConfirm = null
            widenDropConfirm = null
            widenVisConfirm = null
            quickInventoryEdit = null
            editingRuleSheetOpen = false
            editingRuleTarget = null
            deleteRuleConfirm = null
        } else {
            narrowNpcRequest = null
        }
    }

    val effectiveFilter = resolveStateBoardFilter(
        selectedFilter = selectedFilter,
        hasPlayerCard = playerCard != null,
        visibleActorCards = actorCards,
    )
    LaunchedEffect(effectiveFilter) {
        if (selectedFilter != effectiveFilter) selectedFilter = effectiveFilter
    }

    val dragState = remember { TheaterStateDragReorderState() }

    AnimatedContent(
        targetState = isDirectorView && isEditMode,
        transitionSpec = {
            if (animationsEnabled) {
                fadeIn() togetherWith fadeOut()
            } else {
                fadeIn(androidx.compose.animation.core.snap()) togetherWith
                    fadeOut(androidx.compose.animation.core.snap())
            }
        },
        label = "theater-state-board-mode",
        modifier = modifier.fillMaxSize(),
    ) { editing ->
        if (editing) {
            TheaterStateEditModeContent(
                stateBoard = stateBoard,
                visibleActorCards = actorCards,
                sharedTitle = sharedTitle,
                playerCardTitle = playerCardTitle,
                nonGmSeats = nonGmSeats,
                participantsById = participantsById,
                palette = palette,
                dragState = dragState,
                isDirectorParticipation = isDirectorParticipation,
                onDone = {
                    dragState.cancelDrag()
                    isEditMode = false
                },
                onAddField = { target ->
                    editorRequest = FieldEditorRequest(isCreate = true, sourceTarget = target)
                },
                onEditField = { sourceTarget, field, bucket ->
                    editorRequest = FieldEditorRequest(
                        isCreate = false,
                        sourceTarget = sourceTarget,
                        field = field,
                        currentBucket = bucket,
                    )
                },
                onQuickCycleVisibility = { sourceTarget, field, currentBucket ->
                    val next = nextQuickFieldVisibility(sourceTarget, currentBucket.toFieldVisibility())
                        ?: return@TheaterStateEditModeContent
                    if (isWideningToPublic(currentBucket, next)) {
                        widenVisConfirm = WidenVisibilityConfirm(sourceTarget, field, next)
                    } else {
                        onUpdateStateFieldVisibility(sourceTarget, field.id, sourceTarget, next)
                    }
                },
                onRequestDelete = { sourceTarget, field ->
                    deleteConfirm = DeleteFieldConfirm(sourceTarget, field.id, field.label)
                },
                onDropCompleted = { result, fieldLabel ->
                    if (isCrossSectionWideningToPublic(result.sourceTarget, result.destTarget)) {
                        widenDropConfirm = WidenDropConfirm(result, fieldLabel)
                    } else {
                        onReorderOrMoveManualStateField(
                            result.sourceTarget,
                            result.fieldId,
                            result.destTarget,
                            result.destIndex,
                            null,
                            { dragState.clearPending() },
                        )
                    }
                },
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(Res.string.theater_state_board_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedVisibility(
                            visible = isDirectorView,
                            enter = if (animationsEnabled) {
                                fadeIn(tween(InfinityMotion.DurationShort)) +
                                    expandHorizontally(
                                        tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedDecelerate),
                                        expandFrom = Alignment.End,
                                    )
                            } else {
                                EnterTransition.None
                            },
                            exit = if (animationsEnabled) {
                                fadeOut(tween(InfinityMotion.DurationShort)) +
                                    shrinkHorizontally(
                                        tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate),
                                        shrinkTowards = Alignment.End,
                                    )
                            } else {
                                ExitTransition.None
                            },
                        ) {
                            Box(modifier = Modifier.padding(end = if (isDirectorParticipation) 0.dp else 6.dp)) {
                                StateHeaderPillButton(
                                    label = stringResource(Res.string.theater_state_action_edit),
                                    icon = Icons.Rounded.Edit,
                                    accent = scheme.primary,
                                    onClick = { isEditMode = true },
                                )
                            }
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
                }

                val filterScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(filterScroll)
                        .horizontalScroll(filterScroll)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(
                        selected = effectiveFilter == "ALL",
                        onClick = { selectedFilter = "ALL" },
                        label = { Text(stringResource(Res.string.theater_state_filter_all), maxLines = 1, softWrap = false) },
                    )
                    InfinityFilterChip(
                        selected = effectiveFilter == "SCENE",
                        onClick = { selectedFilter = "SCENE" },
                        label = { Text(stringResource(Res.string.theater_state_filter_scene), maxLines = 1, softWrap = false) },
                    )
                    if (playerCard != null) {
                        InfinityFilterChip(
                            selected = effectiveFilter == STORY_PLAYER_CARD_ID,
                            onClick = { selectedFilter = STORY_PLAYER_CARD_ID },
                            label = { Text(stringResource(Res.string.theater_state_filter_player), maxLines = 1, softWrap = false) },
                        )
                    }
                    actorCards.forEach { card ->
                        val title = participantsById[card.ownerId]?.displayName ?: card.partition.title
                        InfinityFilterChip(
                            selected = effectiveFilter == card.ownerId,
                            onClick = { selectedFilter = card.ownerId },
                            label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }

                val showShared = effectiveFilter == "ALL" || effectiveFilter == "SCENE"
                val showPlayer = playerCard != null && (effectiveFilter == "ALL" || effectiveFilter == STORY_PLAYER_CARD_ID)
                val filteredActorCards = when (effectiveFilter) {
                    "ALL" -> actorCards
                    "SCENE", STORY_PLAYER_CARD_ID -> emptyList()
                    else -> actorCards.filter { it.ownerId == effectiveFilter }
                }

                val cardMotionModifier = if (animationsEnabled) {
                    Modifier.animateContentSize(
                        tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                    )
                } else {
                    Modifier
                }
                val itemFadeInSpec = if (animationsEnabled) tween<Float>(InfinityMotion.DurationMedium) else null
                val itemPlacementSpec = if (animationsEnabled) {
                    spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
                } else {
                    null
                }
                val itemFadeOutSpec = if (animationsEnabled) tween<Float>(InfinityMotion.DurationShort) else null
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showShared) {
                        item(key = "shared-board") {
                            Box(modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec).then(cardMotionModifier)) {
                                WorldPublicStateCard(
                                    title = sharedTitle,
                                    fields = stateBoard.shared.fields,
                                    hiddenFieldCount = stateBoard.shared.hiddenFieldCount,
                                    isDirectorView = isDirectorView,
                                    palette = palette,
                                    onQuickAdjustInventory = { field, idx, delta ->
                                        quickAdjustInventory(StoryStateTarget.Shared, field, idx, delta)
                                    },
                                    onOpenInventoryEditor = { field, visLabel ->
                                        quickInventoryEdit = QuickInventoryEditRequest(StoryStateTarget.Shared, field, visLabel)
                                    },
                                )
                            }
                        }
                    }

                    if (showPlayer) {
                        item(key = "player-board") {
                            Box(modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec).then(cardMotionModifier)) {
                                val playerTarget = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
                                PlayerPrivateStateCard(
                                    title = playerCardTitle,
                                    card = requireNotNull(playerCard),
                                    isDirectorView = isDirectorView,
                                    palette = palette,
                                    onQuickAdjustInventory = { field, idx, delta ->
                                        quickAdjustInventory(playerTarget, field, idx, delta)
                                    },
                                    onOpenInventoryEditor = { field, visLabel ->
                                        quickInventoryEdit = QuickInventoryEditRequest(playerTarget, field, visLabel)
                                    },
                                )
                            }
                        }
                    }

                    items(filteredActorCards, key = { it.id }) { card ->
                        val seat = participantsById[card.ownerId]
                        val isGm = seat?.kind == "GM"
                        val cardTitle = seat?.displayName ?: card.partition.title
                        val cardTarget = StoryStateTarget.Card(card.ownerId)
                        Box(modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec).then(cardMotionModifier)) {
                            ActorTieredStateCard(
                                title = cardTitle,
                                card = card,
                                participant = seat,
                                isGm = isGm,
                                isDirectorView = isDirectorView,
                                palette = palette,
                                onRequestNarrowPublic = if (!isDirectorView && !isGm) {
                                    { publicFields ->
                                        narrowNpcRequest = NarrowNpcPublicRequest(
                                            cardId = card.id,
                                            actorName = cardTitle,
                                            publicFields = publicFields,
                                        )
                                    }
                                } else {
                                    null
                                },
                                onQuickAdjustInventory = { field, idx, delta ->
                                    quickAdjustInventory(cardTarget, field, idx, delta)
                                },
                                onOpenInventoryEditor = { field, visLabel ->
                                    quickInventoryEdit = QuickInventoryEditRequest(cardTarget, field, visLabel)
                                },
                            )
                        }
                    }

                    if (effectiveFilter == "ALL" && (rules.isNotEmpty() || isDirectorView)) {
                        item(key = "micro-rules-card") {
                            Box(modifier = Modifier.animateItem(fadeInSpec = itemFadeInSpec, placementSpec = itemPlacementSpec, fadeOutSpec = itemFadeOutSpec).then(cardMotionModifier)) {
                                TheaterMicroRulesCard(
                                    rules = rules,
                                    fieldOptions = ruleFieldOptions,
                                    isDirectorView = isDirectorView,
                                    palette = palette,
                                    onAddRule = {
                                        editingRuleTarget = null
                                        editingRuleSheetOpen = true
                                    },
                                    onEditRule = { rule ->
                                        editingRuleTarget = rule
                                        editingRuleSheetOpen = true
                                    },
                                )
                            }
                        }
                    }

                    val allEmpty = stateBoard.shared.fields.isEmpty() &&
                        stateBoard.shared.hiddenFieldCount == 0 &&
                        (playerCard == null || (playerCard.partition.fields.isEmpty() && playerCard.partition.hiddenFieldCount == 0)) &&
                        actorCards.all { it.partition.fields.isEmpty() && it.partition.hiddenFieldCount == 0 }
                    if (allEmpty) {
                        item(key = "state-empty") {
                            Text(
                                text = stringResource(
                                    if (isDirectorView) Res.string.theater_state_empty
                                    else Res.string.theater_state_empty_player,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    val activeEditor = editorRequest
    if (isDirectorView && activeEditor != null) {
        TheaterStateFieldEditorSheet(
            request = activeEditor,
            participants = nonGmSeats,
            playerCardTitle = playerCardTitle,
            sharedTitle = sharedTitle,
            palette = palette,
            isDirectorParticipation = isDirectorParticipation,
            onDismiss = { editorRequest = null },
            onSaveCreate = { target, key, label, type, rawValue, meterMax, unit, listItems, visibility ->
                editorRequest = null
                onAddManualStateField(target, key, label, type, rawValue, meterMax, unit, listItems, visibility)
            },
            onSaveEdit = { sourceTarget, fieldId, label, type, rawValue, meterMax, unit, listItems, destTarget, visibility ->
                editorRequest = null
                onUpdateManualStateField(
                    sourceTarget, fieldId, label, type, rawValue, meterMax, unit, listItems, destTarget, visibility,
                )
            },
            onRequestDelete = { sourceTarget, field ->
                editorRequest = null
                deleteConfirm = DeleteFieldConfirm(sourceTarget, field.id, field.label)
            },
        )
    }

    val pendingDelete = deleteConfirm
    if (isDirectorView && pendingDelete != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_state_delete_confirm_title),
            message = stringResource(Res.string.theater_state_delete_confirm_message, pendingDelete.label),
            confirmText = stringResource(Res.string.theater_state_delete_confirm_btn),
            isDestructive = true,
            onConfirm = {
                deleteConfirm = null
                onDeleteManualStateField(pendingDelete.sourceTarget, pendingDelete.fieldId)
            },
            onCancel = { deleteConfirm = null },
        )
    }

    val pendingWidenDrop = widenDropConfirm
    if (isDirectorView && pendingWidenDrop != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_state_widen_drop_title),
            message = stringResource(Res.string.theater_state_widen_drop_message, pendingWidenDrop.fieldLabel),
            confirmText = stringResource(Res.string.theater_state_widen_drop_confirm),
            onConfirm = {
                val res = pendingWidenDrop.result
                widenDropConfirm = null
                onReorderOrMoveManualStateField(
                    res.sourceTarget,
                    res.fieldId,
                    res.destTarget,
                    res.destIndex,
                    StoryStateFieldVisibility.PUBLIC,
                    { dragState.clearPending() },
                )
            },
            onCancel = {
                widenDropConfirm = null
                dragState.clearPending()
            },
        )
    }

    val pendingWidenVis = widenVisConfirm
    if (isDirectorView && pendingWidenVis != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_state_widen_drop_title),
            message = stringResource(Res.string.theater_state_widen_drop_message, pendingWidenVis.field.label),
            confirmText = stringResource(Res.string.theater_state_widen_drop_confirm),
            onConfirm = {
                widenVisConfirm = null
                onUpdateStateFieldVisibility(
                    pendingWidenVis.sourceTarget,
                    pendingWidenVis.field.id,
                    pendingWidenVis.sourceTarget,
                    pendingWidenVis.targetVisibility,
                )
            },
            onCancel = { widenVisConfirm = null },
        )
    }

    val pendingNarrowNpc = narrowNpcRequest
    if (!isDirectorView && pendingNarrowNpc != null) {
        TheaterNpcNarrowPublicSheet(
            request = pendingNarrowNpc,
            palette = palette,
            onDismiss = { narrowNpcRequest = null },
            onConfirm = { fieldIds ->
                narrowNpcRequest = null
                onNarrowNpcPublicFields(pendingNarrowNpc.cardId, fieldIds)
            },
        )
    }

    val activeQuickInventory = quickInventoryEdit
    if (isDirectorView && activeQuickInventory != null) {
        TheaterInventoryEditorSheet(
            fieldLabel = activeQuickInventory.field.label,
            visibilityLabel = activeQuickInventory.visibilityLabel,
            initialItems = parseInventoryItems(activeQuickInventory.field.value),
            palette = palette,
            onDismiss = { quickInventoryEdit = null },
            onSave = { updatedItems ->
                quickInventoryEdit = null
                onUpdateManualStateField(
                    activeQuickInventory.sourceTarget,
                    activeQuickInventory.field.id,
                    activeQuickInventory.field.label,
                    activeQuickInventory.field.type,
                    buildInventoryJson(updatedItems).toString(),
                    null,
                    null,
                    null,
                    null,
                    null,
                )
            },
        )
    }

    if (isDirectorView && editingRuleSheetOpen) {
        TheaterMicroRuleEditorSheet(
            existingRule = editingRuleTarget,
            fieldOptions = ruleFieldOptions,
            palette = palette,
            onDismiss = {
                editingRuleSheetOpen = false
                editingRuleTarget = null
            },
            onSave = { rule ->
                editingRuleSheetOpen = false
                editingRuleTarget = null
                onUpsertStateRule(rule)
            },
            onRequestDelete = editingRuleTarget?.let { targetRule ->
                {
                    editingRuleSheetOpen = false
                    editingRuleTarget = null
                    deleteRuleConfirm = targetRule
                }
            },
        )
    }

    val pendingDeleteRule = deleteRuleConfirm
    if (isDirectorView && pendingDeleteRule != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_rules_delete_title),
            message = stringResource(Res.string.theater_rules_delete_message, pendingDeleteRule.name),
            confirmText = stringResource(Res.string.theater_action_delete),
            isDestructive = true,
            onConfirm = {
                deleteRuleConfirm = null
                onRemoveStateRule(pendingDeleteRule.id)
            },
            onCancel = { deleteRuleConfirm = null },
        )
    }
}

@Composable
internal fun DirectorPerspectiveSegmentedSwitch(
    isDirectorView: Boolean,
    locked: Boolean,
    onSelectDirector: (Boolean) -> Unit,
) {
    val domain = MaterialTheme.infinityDomainColors
    val playerLabel = stringResource(Res.string.theater_state_perspective_player)
    val directorLabel = stringResource(Res.string.theater_state_perspective_director)
    val segments = listOf(
        InfinitySegment(value = false, label = playerLabel),
        InfinitySegment(
            value = true,
            label = directorLabel,
            leading = if (locked) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = domain.warning,
                        modifier = Modifier.size(12.dp),
                    )
                }
            } else {
                null
            },
        ),
    )
    InfinitySegmentedControl(
        segments = segments,
        selected = isDirectorView,
        onSelect = onSelectDirector,
        compact = true,
        fillWidth = true,
        modifier = Modifier.width(if (locked) 136.dp else 124.dp),
    )
}

@Composable
private fun StateHeaderPillButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val bg = if (filled) accent else accent.copy(alpha = if (dark) 0.16f else 0.11f)
    val content = if (filled) scheme.onPrimary else accent
    Surface(
        onClick = onClick,
        shape = InfinityShapeTokens.Chip,
        color = bg,
        border = if (filled) null else BorderStroke(0.65.dp, accent.copy(alpha = 0.36f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun TheaterStateEditModeContent(
    stateBoard: StoryProjectedStateBoard,
    visibleActorCards: List<StoryProjectedCard>,
    sharedTitle: String,
    playerCardTitle: String,
    nonGmSeats: List<SessionParticipantEntity>,
    participantsById: Map<String, SessionParticipantEntity>,
    palette: TheaterObsidianPalette,
    dragState: TheaterStateDragReorderState,
    isDirectorParticipation: Boolean = false,
    onDone: () -> Unit,
    onAddField: (StoryStateTarget) -> Unit,
    onEditField: (StoryStateTarget, StoryProjectedField, TheaterStateFieldBucket) -> Unit,
    onQuickCycleVisibility: (StoryStateTarget, StoryProjectedField, TheaterStateFieldBucket) -> Unit,
    onRequestDelete: (StoryStateTarget, StoryProjectedField) -> Unit,
    onDropCompleted: (TheaterStateDragDropResult, String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()

    val spacingPx = with(density) { 6.dp.toPx() }
    LaunchedEffect(spacingPx) { dragState.updateSpacing(spacingPx) }

    // 构建包含「世界公开 / 主角面板 / 当前活跃分支可见非主持人角色」的完整分区列表（含空分区）
    val visibleCards = remember(stateBoard.cards, visibleActorCards) {
        buildList {
            stateBoard.cards.firstOrNull { it.ownerId == STORY_PLAYER_OWNER_ID }?.let(::add)
            addAll(visibleActorCards)
        }
    }
    val cardsByOwner = remember(visibleCards) { visibleCards.associateBy { it.ownerId } }
    val cardsById = remember(visibleCards) { visibleCards.associateBy { it.id } }

    data class SectionMeta(
        val target: StoryStateTarget,
        val title: String,
        val ownerId: String?,
        val seat: SessionParticipantEntity?,
    )

    val sectionMetas = remember(cardsByOwner, visibleActorCards, sharedTitle, playerCardTitle, nonGmSeats, participantsById, isDirectorParticipation) {
        buildList {
            add(SectionMeta(StoryStateTarget.Shared, sharedTitle, null, null))
            if (!isDirectorParticipation) {
                add(SectionMeta(StoryStateTarget.Card(STORY_PLAYER_CARD_ID), playerCardTitle, STORY_PLAYER_OWNER_ID, null))
            }
            val addedOwnerIds = mutableSetOf(STORY_PLAYER_OWNER_ID)
            nonGmSeats.forEach { seat ->
                addedOwnerIds += seat.id
                val existingCard = cardsByOwner[seat.id]
                val target = StoryStateTarget.Card(existingCard?.id ?: seat.id)
                add(SectionMeta(target, seat.displayName, seat.id, seat))
            }
            visibleActorCards.forEach { card ->
                if (card.ownerId !in addedOwnerIds) {
                    val seat = participantsById[card.ownerId]
                    if (seat != null && seat.kind != "GM") {
                        add(SectionMeta(StoryStateTarget.Card(card.id), seat.displayName, card.ownerId, seat))
                    }
                }
            }
        }
    }

    val fieldLookup = remember(stateBoard.shared, visibleCards, sectionMetas) {
        buildMap<String, Pair<StoryProjectedField, TheaterStateFieldBucket>> {
            stateBoard.shared.fields.forEach { field ->
                val token = "${statePartitionKey(StoryStateTarget.Shared)}::${field.id}"
                put(token, field to classifyProjectedStateField(field, null, isDirectorView = true))
            }
            visibleCards.forEach { card ->
                val target = StoryStateTarget.Card(card.id)
                card.partition.fields.forEach { field ->
                    val token = "${statePartitionKey(target)}::${field.id}"
                    put(token, field to classifyProjectedStateField(field, card.ownerId, isDirectorView = true))
                }
            }
        }
    }

    val persistedSections = remember(stateBoard, sectionMetas, cardsById, cardsByOwner) {
        sectionMetas.map { meta ->
            val fields = when (meta.target) {
                StoryStateTarget.Shared -> stateBoard.shared.fields
                is StoryStateTarget.Card -> {
                    val card = cardsById[meta.target.participantId]
                        ?: meta.ownerId?.let { cardsByOwner[it] }
                    card?.partition?.fields.orEmpty()
                }
            }
            TheaterStateEditSection(
                target = meta.target,
                items = fields.map { f ->
                    TheaterStateDragItem(
                        token = "${statePartitionKey(meta.target)}::${f.id}",
                        originTarget = meta.target,
                        fieldId = f.id,
                    )
                },
            )
        }
    }

    LaunchedEffect(persistedSections) {
        dragState.reconcilePersisted(persistedSections)
    }

    val displaySections = dragState.displaySections(persistedSections)
    val metaByTarget = remember(sectionMetas) { sectionMetas.associateBy { it.target } }
    val latestPersisted by rememberUpdatedState(persistedSections)
    val latestFieldLookup by rememberUpdatedState(fieldLookup)
    val latestOnDrop by rememberUpdatedState(onDropCompleted)

    // 边缘自动滚动支持：拖拽项贴近可视区上下沿时平滑跟滚
    var listTopInWindow by remember { mutableFloatStateOf(0f) }
    var listHeightPx by remember { mutableFloatStateOf(0f) }
    var draggedTopInWindow by remember { mutableFloatStateOf(0f) }
    var draggedHeightPx by remember { mutableFloatStateOf(0f) }
    val edgeZonePx = with(density) { 56.dp.toPx() }
    val maxAutoScrollStepPx = with(density) { 12.dp.toPx() }

    LaunchedEffect(dragState.draggingToken) {
        if (dragState.draggingToken == null) return@LaunchedEffect
        while (dragState.draggingToken != null) {
            if (listHeightPx > 0f && draggedHeightPx > 0f) {
                val centerY = draggedTopInWindow + draggedHeightPx * 0.5f + dragState.dragOffsetY
                val topDist = centerY - listTopInWindow
                val bottomDist = (listTopInWindow + listHeightPx) - centerY
                val scrollDelta = when {
                    topDist < edgeZonePx -> -maxAutoScrollStepPx * ((edgeZonePx - topDist) / edgeZonePx).coerceIn(0.2f, 1f)
                    bottomDist < edgeZonePx -> maxAutoScrollStepPx * ((edgeZonePx - bottomDist) / edgeZonePx).coerceIn(0.2f, 1f)
                    else -> 0f
                }
                if (scrollDelta != 0f) {
                    val consumed = listState.scrollBy(scrollDelta)
                    if (consumed != 0f && dragState.onDragDelta(consumed)) {
                        haptics.perform(InfinityHapticEvent.SELECTION)
                    }
                }
            }
            delay(16L)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏：编辑状态面板 + 新增 + 完成
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(Res.string.theater_state_edit_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StateHeaderPillButton(
                    label = stringResource(Res.string.theater_state_action_add_short),
                    icon = Icons.Rounded.Add,
                    accent = scheme.primary,
                    filled = false,
                    onClick = {
                        onAddField(
                            if (isDirectorParticipation) StoryStateTarget.Shared
                            else StoryStateTarget.Card(STORY_PLAYER_CARD_ID),
                        )
                    },
                )
                StateHeaderPillButton(
                    label = stringResource(Res.string.theater_state_action_done),
                    icon = Icons.Rounded.Check,
                    accent = scheme.primary,
                    filled = true,
                    onClick = onDone,
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    listTopInWindow = coords.positionInWindow().y
                    listHeightPx = coords.size.height.toFloat()
                }
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            displaySections.forEach { section ->
                val meta = metaByTarget[section.target] ?: return@forEach
                val sectionKey = statePartitionKey(section.target)
                val isDropHovered = dragState.isCrossSectionActive() && dragState.currentTarget() == section.target

                item(key = "sec-hdr-$sectionKey") {
                    val dropHintLabel = when {
                        !isDropHovered -> null
                        section.target == StoryStateTarget.Shared -> stringResource(Res.string.theater_state_drop_hint_public)
                        section.target == StoryStateTarget.Card(STORY_PLAYER_CARD_ID) ->
                            stringResource(Res.string.theater_state_drop_hint_player)
                        else -> stringResource(Res.string.theater_state_drop_hint_actor, meta.title)
                    }
                    StateEditSectionHeader(
                        title = meta.title,
                        count = section.items.size,
                        dropHintLabel = dropHintLabel,
                        palette = palette,
                        leading = {
                            when {
                                section.target == StoryStateTarget.Shared -> Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(scheme.onSurface.copy(alpha = 0.08f))
                                        .border(0.75.dp, palette.hairline, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                section.target == StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primary.copy(alpha = 0.14f))
                                        .border(0.75.dp, scheme.primary.copy(alpha = 0.42f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                else -> TheaterActorAvatar(
                                    name = meta.title,
                                    avatarPath = meta.seat?.avatarPath,
                                    isGm = false,
                                    size = 22.dp,
                                )
                            }
                        },
                        onQuickAdd = { onAddField(section.target) },
                        modifier = Modifier.onSizeChanged { sz ->
                            dragState.updateHeaderHeight(section.target, sz.height.toFloat())
                        },
                    )
                }

                if (section.items.isEmpty()) {
                    item(key = "sec-empty-$sectionKey") {
                        StateEmptyPartitionDropSlot(
                            palette = palette,
                            modifier = Modifier.onSizeChanged { sz ->
                                dragState.updateEmptySlotHeight(sz.height.toFloat())
                            },
                        )
                    }
                } else {
                    items(section.items, key = { it.token }) { dragItem ->
                        val resolved = fieldLookup[dragItem.token] ?: return@items
                        val field = resolved.first
                        val rawBucket = resolved.second
                        val isDraggingThis = dragState.draggingToken == dragItem.token
                        val previewVisibility = if (isDraggingThis && dragState.isCrossSectionActive()) {
                            defaultManualFieldVisibility(section.target)
                        } else {
                            rawBucket.toFieldVisibility()
                        }
                        val actorShortName = if (section.target != StoryStateTarget.Shared &&
                            section.target != StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
                        ) {
                            meta.title.take(3)
                        } else {
                            null
                        }

                        StateEditCompactFieldRow(
                            field = field,
                            visibility = previewVisibility,
                            actorShortName = actorShortName,
                            dragging = isDraggingThis,
                            dragOffsetY = if (isDraggingThis) dragState.dragOffsetY else 0f,
                            palette = palette,
                            onMeasured = { topY, heightPx ->
                                dragState.updateItemHeight(dragItem.token, heightPx)
                                if (isDraggingThis) {
                                    draggedTopInWindow = topY
                                    draggedHeightPx = heightPx
                                }
                            },
                            onDragStart = {
                                if (dragState.startDrag(dragItem.token, latestPersisted)) {
                                    haptics.perform(InfinityHapticEvent.SELECTION)
                                }
                            },
                            onDragDelta = { dy ->
                                if (dragState.draggingToken == dragItem.token && dragState.onDragDelta(dy)) {
                                    haptics.perform(InfinityHapticEvent.SELECTION)
                                }
                            },
                            onDragEnd = {
                                val result = dragState.finishDrag()
                                if (result != null) {
                                    val label = latestFieldLookup[dragItem.token]?.first?.label ?: field.label
                                    latestOnDrop(result, label)
                                }
                            },
                            onDragCancel = { dragState.cancelDrag() },
                            onEditClick = {
                                if (!dragState.isDragging) {
                                    onEditField(section.target, field, rawBucket)
                                }
                            },
                            onVisibilityClick = {
                                if (!dragState.isDragging) {
                                    onQuickCycleVisibility(section.target, field, rawBucket)
                                }
                            },
                            onDeleteClick = {
                                if (!dragState.isDragging) {
                                    onRequestDelete(section.target, field)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StateEditSectionHeader(
    title: String,
    count: Int,
    dropHintLabel: String?,
    palette: TheaterObsidianPalette,
    leading: @Composable () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val highlighted = dropHintLabel != null
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (highlighted) {
                    Modifier
                        .clip(shape)
                        .background(scheme.primary.copy(alpha = 0.12f))
                        .border(0.75.dp, scheme.primary.copy(alpha = 0.45f), shape)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                } else {
                    Modifier.padding(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 2.dp)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        leading()
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) scheme.primary else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (dropHintLabel != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.primary.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = dropHintLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.chip)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        InfinityIconButton(
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(Res.string.theater_state_add_to_section_cd),
            onClick = onQuickAdd,
            variant = InfinityIconButtonVariant.Surface,
            size = InfinityIconButtonSize.Compact,
        )
    }
}

@Composable
private fun StateEmptyPartitionDropSlot(
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(palette.card.copy(alpha = 0.55f))
            .border(0.75.dp, palette.hairline, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(Res.string.theater_state_edit_empty_drop),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StateEditCompactFieldRow(
    field: StoryProjectedField,
    visibility: StoryStateFieldVisibility,
    actorShortName: String?,
    dragging: Boolean,
    dragOffsetY: Float,
    palette: TheaterObsidianPalette,
    onMeasured: (topInWindow: Float, heightPx: Float) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onEditClick: () -> Unit,
    onVisibilityClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val shape = RoundedCornerShape(12.dp)
    val accent = when (visibility) {
        StoryStateFieldVisibility.PUBLIC -> scheme.onSurfaceVariant
        StoryStateFieldVisibility.PLAYER_PRIVATE -> scheme.primary
        StoryStateFieldVisibility.ACTOR_PLAYER -> scheme.primary
        StoryStateFieldVisibility.ACTOR_SECRET -> domain.warning
        StoryStateFieldVisibility.GM_ONLY -> scheme.error
    }
    val rowBg = if (dragging) {
        if (palette.isDark) palette.chrome else scheme.surfaceContainerHigh
    } else {
        palette.card
    }
    val borderColor = if (dragging) scheme.primary else palette.hairline
    val borderWidth = if (dragging) 1.5.dp else 0.75.dp

    val latestStart by rememberUpdatedState(onDragStart)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onDragEnd)
    val latestCancel by rememberUpdatedState(onDragCancel)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 10f else 0f)
            .graphicsLayer {
                translationY = if (dragging) dragOffsetY else 0f
                val s = if (dragging) 1.015f else 1f
                scaleX = s
                scaleY = s
            }
            .onGloballyPositioned { coords ->
                onMeasured(coords.positionInWindow().y, coords.size.height.toFloat())
            }
            .then(if (dragging) Modifier.shadow(10.dp, shape) else Modifier)
            .clip(shape)
            .background(rowBg)
            .border(borderWidth, borderColor, shape)
            .padding(start = 4.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 1. 左侧即时拖拽手柄
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 38.dp)
                .pointerInput(field.id) {
                    detectDragGestures(
                        onDragStart = { latestStart() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            latestDelta(dragAmount.y)
                        },
                        onDragEnd = { latestEnd() },
                        onDragCancel = { latestCancel() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = stringResource(Res.string.theater_state_drag_handle_cd),
                tint = if (dragging) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.58f),
                modifier = Modifier.size(18.dp),
            )
        }

        // 2. 中间双行统一紧凑内容区（轻点进入字段编辑抽屉）
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onEditClick)
                .padding(vertical = 1.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = field.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (field.type) {
                    "meter" -> {
                        val obj = field.value as? JsonObject
                        val cur = obj?.get("current")?.jsonPrimitive?.doubleOrNull ?: 0.0
                        val max = (obj?.get("max")?.jsonPrimitive?.doubleOrNull ?: 100.0).coerceAtLeast(1.0)
                        val ratio = (cur / max).toFloat().coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .size(width = 30.dp, height = 5.dp)
                                .clip(CircleShape)
                                .background(palette.hairline),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceAtLeast(0.08f))
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                        }
                        Text(
                            text = "${formatStateNumber(cur)}/${formatStateNumber(max)}${field.unit.orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    "number" -> {
                        StateMicroTypeTag(stringResource(Res.string.theater_state_type_number), palette)
                        Text(
                            text = formatStateFieldCompactSummary(field),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    "list" -> {
                        val items = (field.value as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                        StateMicroTypeTag(stringResource(Res.string.theater_state_list_count_tag, items.size), palette)
                        Text(
                            text = items.joinToString("、").ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    "inventory" -> {
                        val items = parseInventoryItems(field.value)
                        StateMicroTypeTag(stringResource(Res.string.theater_state_inventory_count, items.size), palette)
                        Text(
                            text = formatInventoryCompactSummary(items).ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    "clock" -> {
                        val clock = parseClockValue(field.value)
                        StateMicroTypeTag(stringResource(Res.string.theater_state_type_clock), palette)
                        Text(
                            text = clock?.let(::formatClockCompactSummary).orEmpty().ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (clock?.isTriggered == true) scheme.error else scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    else -> {
                        StateMicroTypeTag(stringResource(Res.string.theater_state_type_text), palette)
                        Text(
                            text = formatStateFieldCompactSummary(field).ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 3. 右侧可见域快捷胶囊 + 单键删除按钮
        StateEditVisibilityBadgePill(
            visibility = visibility,
            actorShortName = actorShortName,
            onClick = onVisibilityClick,
        )
        InfinityIconButton(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(Res.string.theater_state_delete_field_cd),
            onClick = onDeleteClick,
            variant = InfinityIconButtonVariant.DestructiveSurface,
            size = InfinityIconButtonSize.Compact,
        )
    }
}

@Composable
private fun StateMicroTypeTag(
    label: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(palette.chip)
            .border(0.5.dp, palette.hairline, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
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
private fun StateEditVisibilityBadgePill(
    visibility: StoryStateFieldVisibility,
    actorShortName: String?,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val (accent, icon, label) = when (visibility) {
        StoryStateFieldVisibility.PUBLIC -> Triple(
            scheme.onSurfaceVariant,
            Icons.Rounded.Public,
            stringResource(Res.string.theater_state_vis_short_public),
        )
        StoryStateFieldVisibility.PLAYER_PRIVATE -> Triple(
            scheme.primary,
            Icons.Rounded.Lock,
            stringResource(Res.string.theater_state_vis_short_player),
        )
        StoryStateFieldVisibility.ACTOR_PLAYER -> Triple(
            scheme.primary,
            Icons.Rounded.Group,
            stringResource(Res.string.theater_state_vis_short_actor_player, actorShortName.orEmpty()),
        )
        StoryStateFieldVisibility.ACTOR_SECRET -> Triple(
            domain.warning,
            Icons.Rounded.Lock,
            stringResource(Res.string.theater_state_vis_short_actor, actorShortName.orEmpty()),
        )
        StoryStateFieldVisibility.GM_ONLY -> Triple(
            scheme.error,
            Icons.Rounded.Shield,
            stringResource(Res.string.theater_state_vis_short_gm),
        )
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun WorldPublicStateCard(
    title: String,
    fields: List<StoryProjectedField>,
    hiddenFieldCount: Int,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onQuickAdjustInventory: (StoryProjectedField, Int, Double) -> Unit = { _, _, _ -> },
    onOpenInventoryEditor: (StoryProjectedField, String) -> Unit = { _, _ -> },
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val publicFields = remember(fields, isDirectorView) {
        if (isDirectorView) {
            fields.filter { classifyProjectedStateField(it, cardOwnerId = null, isDirectorView = true) == TheaterStateFieldBucket.PUBLIC }
        } else {
            fields
        }
    }
    val gmOnlyFields = remember(fields, isDirectorView) {
        if (isDirectorView) {
            fields.filter { classifyProjectedStateField(it, cardOwnerId = null, isDirectorView = true) != TheaterStateFieldBucket.PUBLIC }
        } else {
            emptyList()
        }
    }
    val publicVisLabel = stringResource(Res.string.theater_state_perm_public)
    val gmVisLabel = stringResource(Res.string.theater_state_perm_gm)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(scheme.onSurface.copy(alpha = 0.08f))
                        .border(0.75.dp, palette.hairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = stringResource(Res.string.theater_state_shared_scope_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (publicFields.isEmpty() && gmOnlyFields.isEmpty() && hiddenFieldCount == 0) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                publicFields.forEach { field ->
                    ProjectedStateFieldItem(
                        field = field,
                        palette = palette,
                        accentColor = scheme.primary,
                        isDirectorView = isDirectorView,
                        isSecret = false,
                        onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                        onOpenInventoryEditor = { onOpenInventoryEditor(field, publicVisLabel) },
                    )
                }
                if (gmOnlyFields.isNotEmpty()) {
                    if (publicFields.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                    }
                    val allSecretClocks = gmOnlyFields.all { it.type == "clock" }
                    StateTierSubsectionHeader(
                        label = stringResource(
                            if (allSecretClocks) Res.string.theater_state_clock_gm_section
                            else Res.string.theater_state_group_gm_only,
                        ),
                        icon = Icons.Rounded.Shield,
                        accent = scheme.error,
                    )
                    gmOnlyFields.forEach { field ->
                        ProjectedStateFieldItem(
                            field = field,
                            palette = palette,
                            accentColor = if (field.type == "clock") domain.warning else scheme.error,
                            isDirectorView = isDirectorView,
                            isSecret = true,
                            onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                            onOpenInventoryEditor = { onOpenInventoryEditor(field, gmVisLabel) },
                        )
                    }
                }
            }

            if (!isDirectorView && hiddenFieldCount > 0) {
                HiddenFieldsSummaryBar(
                    text = stringResource(Res.string.theater_state_hidden_count, hiddenFieldCount),
                    palette = palette,
                )
            }
        }
    }
}

@Composable
private fun PlayerPrivateStateCard(
    title: String,
    card: StoryProjectedCard,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onQuickAdjustInventory: (StoryProjectedField, Int, Double) -> Unit = { _, _, _ -> },
    onOpenInventoryEditor: (StoryProjectedField, String) -> Unit = { _, _ -> },
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val playerVisLabel = stringResource(Res.string.theater_state_perm_player)
    val gmVisLabel = stringResource(Res.string.theater_state_perm_gm)
    val privateFields = remember(card.partition.fields, isDirectorView) {
        card.partition.fields.filter {
            classifyProjectedStateField(it, STORY_PLAYER_OWNER_ID, isDirectorView) != TheaterStateFieldBucket.GM_ONLY
        }
    }
    val gmFields = remember(card.partition.fields, isDirectorView) {
        if (isDirectorView) {
            card.partition.fields.filter {
                classifyProjectedStateField(it, STORY_PLAYER_OWNER_ID, isDirectorView = true) == TheaterStateFieldBucket.GM_ONLY
            }
        } else {
            emptyList()
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.34f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.14f))
                        .border(0.75.dp, scheme.primary.copy(alpha = 0.42f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = stringResource(Res.string.theater_state_player_scope_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (privateFields.isEmpty() && gmFields.isEmpty() && card.partition.hiddenFieldCount == 0) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                privateFields.forEach { field ->
                    ProjectedStateFieldItem(
                        field = field,
                        palette = palette,
                        accentColor = scheme.primary,
                        isDirectorView = isDirectorView,
                        isSecret = false,
                        onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                        onOpenInventoryEditor = { onOpenInventoryEditor(field, playerVisLabel) },
                    )
                }
                if (gmFields.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                    StateTierSubsectionHeader(
                        label = stringResource(Res.string.theater_state_group_gm_only),
                        icon = Icons.Rounded.Shield,
                        accent = scheme.error,
                    )
                    gmFields.forEach { field ->
                        ProjectedStateFieldItem(
                            field = field,
                            palette = palette,
                            accentColor = if (field.type == "clock") domain.warning else scheme.error,
                            isDirectorView = isDirectorView,
                            isSecret = true,
                            onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                            onOpenInventoryEditor = { onOpenInventoryEditor(field, gmVisLabel) },
                        )
                    }
                }
            }

            if (!isDirectorView && card.partition.hiddenFieldCount > 0) {
                HiddenFieldsSummaryBar(
                    text = stringResource(Res.string.theater_state_hidden_gm_only_count, card.partition.hiddenFieldCount),
                    palette = palette,
                )
            }
        }
    }
}

@Composable
private fun ActorTieredStateCard(
    title: String,
    card: StoryProjectedCard,
    participant: SessionParticipantEntity?,
    isGm: Boolean,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onRequestNarrowPublic: ((List<StoryProjectedField>) -> Unit)? = null,
    onQuickAdjustInventory: (StoryProjectedField, Int, Double) -> Unit = { _, _, _ -> },
    onOpenInventoryEditor: (StoryProjectedField, String) -> Unit = { _, _ -> },
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val actorPlayerVisLabel = stringResource(Res.string.theater_state_perm_actor_player, title)
    val publicVisLabel = stringResource(Res.string.theater_state_perm_public)
    val actorSecretVisLabel = stringResource(Res.string.theater_state_perm_actor, title)
    val gmVisLabel = stringResource(Res.string.theater_state_perm_gm)
    val actorPlayerFields = remember(card.partition.fields, card.ownerId, isDirectorView) {
        card.partition.fields.filter {
            classifyProjectedStateField(it, card.ownerId, isDirectorView) == TheaterStateFieldBucket.ACTOR_PLAYER
        }
    }
    val publicFields = remember(card.partition.fields, card.ownerId, isDirectorView) {
        card.partition.fields.filter {
            classifyProjectedStateField(it, card.ownerId, isDirectorView) == TheaterStateFieldBucket.PUBLIC
        }
    }
    val actorSecretFields = remember(card.partition.fields, card.ownerId, isDirectorView) {
        if (isDirectorView) {
            card.partition.fields.filter {
                classifyProjectedStateField(it, card.ownerId, isDirectorView = true) == TheaterStateFieldBucket.ACTOR_SECRET
            }
        } else {
            emptyList()
        }
    }
    val gmOnlyFields = remember(card.partition.fields, card.ownerId, isDirectorView) {
        if (isDirectorView) {
            card.partition.fields.filter {
                val bucket = classifyProjectedStateField(it, card.ownerId, isDirectorView = true)
                bucket == TheaterStateFieldBucket.GM_ONLY || bucket == TheaterStateFieldBucket.PLAYER_PRIVATE
            }
        } else {
            emptyList()
        }
    }

    val scopeNote = when {
        isGm -> stringResource(Res.string.theater_state_gm_legacy_scope_note)
        isDirectorView -> stringResource(Res.string.theater_state_npc_tiered_scope_note)
        actorPlayerFields.isNotEmpty() && publicFields.isNotEmpty() -> stringResource(Res.string.theater_state_npc_mixed_scope_note)
        actorPlayerFields.isNotEmpty() -> stringResource(Res.string.theater_state_npc_actor_player_scope_note)
        else -> stringResource(Res.string.theater_state_npc_public_scope_note)
    }
    val scopeIcon = when {
        isGm -> Icons.Rounded.Shield
        !isDirectorView && actorPlayerFields.isNotEmpty() -> Icons.Rounded.Group
        else -> Icons.Rounded.Visibility
    }
    val scopeTint = if (!isGm && !isDirectorView && actorPlayerFields.isNotEmpty()) scheme.primary else scheme.onSurfaceVariant

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TheaterActorAvatar(
                    name = title,
                    avatarPath = participant?.avatarPath,
                    isGm = isGm,
                    size = 28.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = scopeIcon,
                            contentDescription = null,
                            tint = scopeTint,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = scopeNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (actorPlayerFields.isEmpty() && publicFields.isEmpty() && actorSecretFields.isEmpty() &&
                gmOnlyFields.isEmpty() && card.partition.hiddenFieldCount == 0
            ) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                var renderedSection = false
                if (actorPlayerFields.isNotEmpty()) {
                    StateTierSubsectionHeader(
                        label = stringResource(Res.string.theater_state_group_actor_player, title),
                        icon = Icons.Rounded.Group,
                        accent = scheme.primary,
                    )
                    actorPlayerFields.forEach { field ->
                        ProjectedStateFieldItem(
                            field = field,
                            palette = palette,
                            accentColor = scheme.primary,
                            isDirectorView = isDirectorView,
                            isSecret = false,
                            onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                            onOpenInventoryEditor = { onOpenInventoryEditor(field, actorPlayerVisLabel) },
                        )
                    }
                    renderedSection = true
                }
                if (publicFields.isNotEmpty()) {
                    if (renderedSection) HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                    val showPublicHeader = renderedSection || isDirectorView || onRequestNarrowPublic != null
                    if (showPublicHeader) {
                        StateTierSubsectionHeader(
                            label = stringResource(Res.string.theater_state_group_public),
                            icon = Icons.Rounded.Public,
                            accent = scheme.onSurfaceVariant,
                            trailingAction = if (onRequestNarrowPublic != null) {
                                {
                                    Surface(
                                        onClick = { onRequestNarrowPublic(publicFields) },
                                        shape = CircleShape,
                                        color = scheme.primary.copy(alpha = 0.12f),
                                        border = BorderStroke(0.65.dp, scheme.primary.copy(alpha = 0.34f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(11.dp),
                                            )
                                            Text(
                                                text = stringResource(Res.string.theater_state_narrow_npc_action),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.primary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                    val publicAccent = if (actorPlayerFields.isNotEmpty()) scheme.onSurfaceVariant else scheme.primary
                    publicFields.forEach { field ->
                        ProjectedStateFieldItem(
                            field = field,
                            palette = palette,
                            accentColor = publicAccent,
                            isDirectorView = isDirectorView,
                            isSecret = false,
                            onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                            onOpenInventoryEditor = { onOpenInventoryEditor(field, publicVisLabel) },
                        )
                    }
                    renderedSection = true
                }
                if (actorSecretFields.isNotEmpty()) {
                    if (renderedSection) HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                    StateTierSubsectionHeader(
                        label = stringResource(Res.string.theater_state_group_actor_secret, title),
                        icon = Icons.Rounded.Lock,
                        accent = domain.warning,
                    )
                    actorSecretFields.forEach { field ->
                        ProjectedStateFieldItem(
                            field = field,
                            palette = palette,
                            accentColor = domain.warning,
                            isDirectorView = isDirectorView,
                            isSecret = true,
                            onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                            onOpenInventoryEditor = { onOpenInventoryEditor(field, actorSecretVisLabel) },
                        )
                    }
                    renderedSection = true
                }
                if (gmOnlyFields.isNotEmpty()) {
                    if (renderedSection) HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                    StateTierSubsectionHeader(
                        label = stringResource(Res.string.theater_state_group_gm_only),
                        icon = Icons.Rounded.Shield,
                        accent = scheme.error,
                    )
                    gmOnlyFields.forEach { field ->
                        ProjectedStateFieldItem(
                            field = field,
                            palette = palette,
                            accentColor = if (field.type == "clock") domain.warning else scheme.error,
                            isDirectorView = isDirectorView,
                            isSecret = true,
                            onQuickAdjustInventory = { idx, delta -> onQuickAdjustInventory(field, idx, delta) },
                            onOpenInventoryEditor = { onOpenInventoryEditor(field, gmVisLabel) },
                        )
                    }
                }
            }

            if (!isDirectorView && card.partition.hiddenFieldCount > 0) {
                HiddenFieldsSummaryBar(
                    text = stringResource(Res.string.theater_state_hidden_count, card.partition.hiddenFieldCount),
                    palette = palette,
                )
            }
        }
    }
}

@Composable
private fun StateTierSubsectionHeader(
    label: String,
    icon: ImageVector,
    accent: Color,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailingAction?.invoke()
    }
}

@Composable
private fun HiddenFieldsSummaryBar(
    text: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.chip)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProjectedStateFieldItem(
    field: StoryProjectedField,
    palette: TheaterObsidianPalette,
    accentColor: Color,
    isDirectorView: Boolean = false,
    isSecret: Boolean = false,
    onQuickAdjustInventory: ((Int, Double) -> Unit)? = null,
    onOpenInventoryEditor: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    when (field.type) {
        "inventory" -> {
            TheaterInventoryFieldBlock(
                field = field,
                items = parseInventoryItems(field.value),
                isDirectorView = isDirectorView,
                accentColor = accentColor,
                palette = palette,
                onQuickAdjustItem = onQuickAdjustInventory,
                onOpenEditor = onOpenInventoryEditor,
            )
        }
        "clock" -> {
            val clock = parseClockValue(field.value)
            if (clock != null) {
                TheaterClockFieldBlock(
                    title = field.label,
                    clock = clock,
                    isSecret = isSecret,
                    accentColor = accentColor,
                    palette = palette,
                )
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        "meter" -> {
            val obj = field.value as? JsonObject
            val cur = obj?.get("current")?.jsonPrimitive?.doubleOrNull ?: 0.0
            val max = (obj?.get("max")?.jsonPrimitive?.doubleOrNull ?: 100.0).coerceAtLeast(1.0)
            val ratio = (cur / max).toFloat().coerceIn(0f, 1f)
            val animationsEnabled = rememberAnimationsEnabled()
            val animatedRatio by animateFloatAsState(
                targetValue = ratio,
                animationSpec = tween(
                    durationMillis = if (animationsEnabled) InfinityMotion.DurationMedium else 0,
                    easing = InfinityMotion.EmphasizedDecelerate,
                ),
                label = "theater_state_meter_ratio",
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${formatStateNumber(cur)} / ${formatStateNumber(max)}${field.unit.orEmpty()}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = accentColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityLinearProgressIndicator(
                    progress = { animatedRatio },
                    modifier = Modifier.fillMaxWidth(),
                    color = accentColor,
                    trackColor = palette.hairline,
                )
            }
        }
        "list" -> {
            val items = (field.value as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (items.isEmpty()) {
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    val listScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(listScroll)
                            .horizontalScroll(listScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items.forEach { itemText ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.chip)
                                    .border(0.5.dp, palette.hairline, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = itemText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
        else -> {
            val displayValue = formatStateFieldCompactSummary(field).ifBlank { "—" }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TheaterStateFieldEditorSheet(
    request: FieldEditorRequest,
    participants: List<SessionParticipantEntity>,
    playerCardTitle: String,
    sharedTitle: String,
    palette: TheaterObsidianPalette,
    isDirectorParticipation: Boolean = false,
    onDismiss: () -> Unit,
    onSaveCreate: (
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
    onSaveEdit: (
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
    onRequestDelete: (StoryStateTarget, StoryProjectedField) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val existing = request.field
    val initialType = existing?.type ?: "text"
    val initialOwner = if (isDirectorParticipation && request.sourceTarget == StoryStateTarget.Card(STORY_PLAYER_CARD_ID)) {
        StoryStateTarget.Shared
    } else {
        request.sourceTarget
    }
    val initialVisibility = request.currentBucket?.toFieldVisibility()
        ?: defaultManualFieldVisibility(initialOwner)

    var selectedType by remember(request) { mutableStateOf(initialType) }
    var selectedOwner by remember(request) { mutableStateOf(initialOwner) }
    var selectedVisibility by remember(request) { mutableStateOf(initialVisibility) }
    var label by remember(request) { mutableStateOf(existing?.label.orEmpty()) }
    val existingClock = remember(request) {
        if (existing?.type == "clock") parseClockValue(existing.value) else null
    }
    var rawValue by remember(request) {
        mutableStateOf(
            when (existing?.type) {
                "meter" -> {
                    val cur = (existing.value as? JsonObject)?.get("current")?.jsonPrimitive?.doubleOrNull ?: 0.0
                    formatStateNumber(cur)
                }
                "clock" -> formatEvolutionNumber(existingClock?.current ?: 0.0)
                "number" -> (existing.value as? JsonPrimitive)?.contentOrNull.orEmpty()
                "text" -> (existing.value as? JsonPrimitive)?.contentOrNull.orEmpty()
                else -> ""
            },
        )
    }
    var meterMax by remember(request) {
        mutableStateOf(
            when (existing?.type) {
                "meter" -> {
                    val max = (existing.value as? JsonObject)?.get("max")?.jsonPrimitive?.doubleOrNull ?: 100.0
                    formatStateNumber(max)
                }
                "clock" -> formatEvolutionNumber(existingClock?.max ?: 4.0)
                else -> "100"
            },
        )
    }
    var clockDeadline by remember(request) { mutableStateOf(existingClock?.deadline.orEmpty()) }
    var clockOnTrigger by remember(request) { mutableStateOf(existingClock?.onTrigger.orEmpty()) }
    var clockStatus by remember(request) { mutableStateOf(existingClock?.status ?: "ACTIVE") }
    var unit by remember(request) { mutableStateOf(existing?.unit.orEmpty()) }
    val listItems = remember(request) {
        mutableStateListOf<String>().apply {
            if (existing?.type == "list") {
                (existing.value as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.let(::addAll)
            }
        }
    }
    val inventoryItems = remember(request) {
        mutableStateListOf<TheaterInventoryItemUi>().apply {
            if (existing?.type == "inventory") {
                addAll(parseInventoryItems(existing.value))
            }
        }
    }
    var newListEntry by remember(request) { mutableStateOf("") }
    var newInventoryName by remember(request) { mutableStateOf("") }
    var newInventoryNote by remember(request) { mutableStateOf("") }

    val selectedActorName = (selectedOwner as? StoryStateTarget.Card)?.let { cardTarget ->
        participants.firstOrNull { it.id == cardTarget.participantId }?.displayName
    }
    val legalVisibilities = allowedFieldVisibilities(selectedOwner)
    val wideningWarning = request.currentBucket != null &&
        isWideningToPublic(request.currentBucket, selectedVisibility)

    val typeLabelRes = when (selectedType) {
        "number" -> Res.string.theater_state_type_number
        "meter" -> Res.string.theater_state_type_meter
        "list" -> Res.string.theater_state_type_list
        "inventory" -> Res.string.theater_state_type_inventory
        "clock" -> Res.string.theater_state_type_clock
        else -> Res.string.theater_state_type_text
    }

    val numericValid = when (selectedType) {
        "number" -> rawValue.trim().toDoubleOrNull() != null
        "meter" -> rawValue.trim().toDoubleOrNull() != null && (meterMax.trim().toDoubleOrNull() ?: 0.0) > 0.0
        "clock" -> {
            val cur = rawValue.trim().ifEmpty { "0" }.toDoubleOrNull()
            val max = meterMax.trim().toDoubleOrNull()
            cur != null && max != null && max > 0.0 && cur >= 0.0 && cur <= max
        }
        else -> true
    }
    val canSave = label.trim().isNotEmpty() && numericValid

    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(
                            if (request.isCreate) Res.string.theater_state_add_field
                            else Res.string.theater_state_edit_field_title,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!request.isCreate) {
                        TheaterTagBadge(
                            text = stringResource(typeLabelRes),
                            accent = scheme.primary,
                        )
                    }
                }
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (request.isCreate) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.theater_state_type_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        val typeScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalFadingEdges(typeScroll)
                                .horizontalScroll(typeScroll),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "text" to Res.string.theater_state_type_text,
                                "number" to Res.string.theater_state_type_number,
                                "meter" to Res.string.theater_state_type_meter,
                                "list" to Res.string.theater_state_type_list,
                                "inventory" to Res.string.theater_state_type_inventory,
                                "clock" to Res.string.theater_state_type_clock,
                            ).forEach { (keyType, lblRes) ->
                                InfinityFilterChip(
                                    selected = selectedType == keyType,
                                    onClick = {
                                        selectedType = keyType
                                        if (keyType == "clock") {
                                            if (rawValue.isBlank()) rawValue = "0"
                                            if (meterMax == "100" || meterMax.isBlank()) meterMax = "6"
                                        }
                                    },
                                    label = { Text(stringResource(lblRes), maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                    }
                }

                InfinityTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(Res.string.theater_state_field_name_label)) },
                    placeholder = { Text(stringResource(Res.string.theater_state_field_name_placeholder)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                when (selectedType) {
                    "meter" -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityTextField(
                                value = rawValue,
                                onValueChange = { rawValue = it },
                                label = { Text(stringResource(Res.string.theater_state_value_label)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityTextField(
                                value = meterMax,
                                onValueChange = { meterMax = it },
                                label = { Text(stringResource(Res.string.theater_state_meter_max_label)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        InfinityTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text(stringResource(Res.string.theater_state_unit_label)) },
                            placeholder = { Text(stringResource(Res.string.theater_state_unit_placeholder)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    "number" -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityTextField(
                                value = rawValue,
                                onValueChange = { rawValue = it },
                                label = { Text(stringResource(Res.string.theater_state_number_value_label)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.weight(1.3f),
                            )
                            InfinityTextField(
                                value = unit,
                                onValueChange = { unit = it },
                                label = { Text(stringResource(Res.string.theater_state_unit_label)) },
                                placeholder = { Text(stringResource(Res.string.theater_state_unit_placeholder)) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    "list" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(Res.string.theater_state_list_items_header, listItems.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            if (listItems.isNotEmpty()) {
                                val chipsScroll = rememberScrollState()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalFadingEdges(chipsScroll)
                                        .horizontalScroll(chipsScroll),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listItems.forEachIndexed { idx, entry ->
                                        Surface(
                                            onClick = { listItems.removeAt(idx) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = palette.chip,
                                            border = BorderStroke(0.75.dp, palette.hairline),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = entry,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(Res.string.theater_state_list_remove_item_cd),
                                                    tint = scheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityTextField(
                                    value = newListEntry,
                                    onValueChange = { newListEntry = it },
                                    placeholder = { Text(stringResource(Res.string.theater_state_list_item_placeholder)) },
                                    singleLine = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityButton(
                                    text = stringResource(Res.string.theater_state_list_add_item),
                                    onClick = {
                                        val cleaned = newListEntry.trim()
                                        if (cleaned.isNotEmpty()) {
                                            listItems.add(cleaned)
                                            newListEntry = ""
                                        }
                                    },
                                    enabled = newListEntry.isNotBlank(),
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Add,
                                )
                            }
                        }
                    }
                    "inventory" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(Res.string.theater_state_inventory_count, inventoryItems.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            inventoryItems.forEachIndexed { idx, item ->
                                TheaterInventoryEditableItemRow(
                                    item = item,
                                    palette = palette,
                                    onDecrease = {
                                        val nextQty = item.qty - 1.0
                                        if (nextQty <= 0.0) inventoryItems.removeAt(idx)
                                        else inventoryItems[idx] = item.copy(qty = nextQty)
                                    },
                                    onIncrease = { inventoryItems[idx] = item.copy(qty = item.qty + 1.0) },
                                    onRemove = { inventoryItems.removeAt(idx) },
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                InfinityTextField(
                                    value = newInventoryName,
                                    onValueChange = { newInventoryName = it.take(StateBoardEngine.MAX_INVENTORY_NAME) },
                                    placeholder = { Text(stringResource(Res.string.theater_state_inventory_name_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    singleLine = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityButton(
                                    text = stringResource(Res.string.theater_state_list_add_item),
                                    onClick = {
                                        val trimmed = newInventoryName.trim()
                                        if (trimmed.isNotEmpty() && inventoryItems.size < StateBoardEngine.MAX_INVENTORY_ITEMS) {
                                            val existingIdx = inventoryItems.indexOfFirst { it.name == trimmed }
                                            val note = newInventoryNote.trim().takeIf(String::isNotEmpty)
                                            if (existingIdx >= 0) {
                                                val prev = inventoryItems[existingIdx]
                                                inventoryItems[existingIdx] = prev.copy(qty = prev.qty + 1.0, note = note ?: prev.note)
                                            } else {
                                                inventoryItems.add(TheaterInventoryItemUi(trimmed, 1.0, note))
                                            }
                                            newInventoryName = ""
                                            newInventoryNote = ""
                                        }
                                    },
                                    enabled = newInventoryName.isNotBlank() && inventoryItems.size < StateBoardEngine.MAX_INVENTORY_ITEMS,
                                    variant = InfinityButtonVariant.AccentSurface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Add,
                                )
                            }
                            if (newInventoryName.isNotBlank()) {
                                InfinityTextField(
                                    value = newInventoryNote,
                                    onValueChange = { newInventoryNote = it.take(StateBoardEngine.MAX_INVENTORY_NOTE) },
                                    placeholder = { Text(stringResource(Res.string.theater_state_inventory_note_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    singleLine = true,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    "clock" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityTextField(
                                    value = rawValue,
                                    onValueChange = { rawValue = it },
                                    label = { Text(stringResource(Res.string.theater_state_clock_current_label)) },
                                    singleLine = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityTextField(
                                    value = meterMax,
                                    onValueChange = { meterMax = it },
                                    label = { Text(stringResource(Res.string.theater_state_clock_max_label)) },
                                    singleLine = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            InfinitySegmentedControl(
                                segments = listOf(
                                    InfinitySegment("ACTIVE", stringResource(Res.string.state_clock_active)),
                                    InfinitySegment("TRIGGERED", stringResource(Res.string.state_clock_triggered)),
                                    InfinitySegment("CANCELLED", stringResource(Res.string.state_clock_cancelled)),
                                ),
                                selected = clockStatus,
                                onSelect = { clockStatus = it },
                                compact = true,
                                fillWidth = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            InfinityTextField(
                                value = clockDeadline,
                                onValueChange = { clockDeadline = it.take(StateBoardEngine.MAX_CLOCK_DEADLINE) },
                                label = { Text(stringResource(Res.string.theater_state_clock_deadline_label)) },
                                placeholder = { Text(stringResource(Res.string.theater_state_clock_deadline_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            InfinityTextField(
                                value = clockOnTrigger,
                                onValueChange = { clockOnTrigger = it.take(StateBoardEngine.MAX_CLOCK_ON_TRIGGER) },
                                label = { Text(stringResource(Res.string.theater_state_clock_trigger_label)) },
                                placeholder = { Text(stringResource(Res.string.theater_state_clock_trigger_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    else -> {
                        InfinityTextField(
                            value = rawValue,
                            onValueChange = { rawValue = it },
                            label = { Text(stringResource(Res.string.theater_state_text_value_label)) },
                            singleLine = false,
                            maxLines = 4,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(Res.string.theater_state_owner_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    val ownerScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(ownerScroll)
                            .horizontalScroll(ownerScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfinityFilterChip(
                            selected = selectedOwner == StoryStateTarget.Shared,
                            onClick = {
                                selectedOwner = StoryStateTarget.Shared
                                selectedVisibility = defaultManualFieldVisibility(StoryStateTarget.Shared)
                            },
                            label = { Text(sharedTitle, maxLines = 1, softWrap = false) },
                        )
                        if (!isDirectorParticipation) {
                            val playerTarget = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
                            InfinityFilterChip(
                                selected = selectedOwner == playerTarget,
                                onClick = {
                                    selectedOwner = playerTarget
                                    selectedVisibility = defaultManualFieldVisibility(playerTarget)
                                },
                                label = { Text(playerCardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                        participants.forEach { seat ->
                            val seatTarget = StoryStateTarget.Card(seat.id)
                            InfinityFilterChip(
                                selected = selectedOwner == seatTarget,
                                onClick = {
                                    selectedOwner = seatTarget
                                    selectedVisibility = defaultManualFieldVisibility(seatTarget)
                                },
                                label = { Text(seat.displayName, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(Res.string.theater_state_visibility_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        legalVisibilities.forEach { vis ->
                            val visLabel = when (vis) {
                                StoryStateFieldVisibility.PUBLIC -> stringResource(Res.string.theater_state_perm_public)
                                StoryStateFieldVisibility.PLAYER_PRIVATE -> stringResource(Res.string.theater_state_perm_player)
                                StoryStateFieldVisibility.ACTOR_PLAYER -> stringResource(
                                    Res.string.theater_state_perm_actor_player,
                                    selectedActorName.orEmpty(),
                                )
                                StoryStateFieldVisibility.ACTOR_SECRET -> stringResource(
                                    Res.string.theater_state_perm_actor,
                                    selectedActorName.orEmpty(),
                                )
                                StoryStateFieldVisibility.GM_ONLY -> stringResource(Res.string.theater_state_perm_gm)
                            }
                            InfinityFilterChip(
                                selected = selectedVisibility == vis,
                                onClick = { selectedVisibility = vis },
                                label = { Text(visLabel, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    val visHint = when (selectedVisibility) {
                        StoryStateFieldVisibility.PUBLIC -> stringResource(Res.string.theater_state_perm_hint_public)
                        StoryStateFieldVisibility.PLAYER_PRIVATE -> stringResource(Res.string.theater_state_perm_hint_player)
                        StoryStateFieldVisibility.ACTOR_PLAYER -> stringResource(
                            Res.string.theater_state_perm_hint_actor_player,
                            selectedActorName.orEmpty(),
                        )
                        StoryStateFieldVisibility.ACTOR_SECRET -> stringResource(
                            Res.string.theater_state_perm_hint_actor,
                            selectedActorName.orEmpty(),
                        )
                        StoryStateFieldVisibility.GM_ONLY -> stringResource(Res.string.theater_state_perm_hint_gm)
                    }
                    val hintAccent = when (selectedVisibility) {
                        StoryStateFieldVisibility.ACTOR_PLAYER, StoryStateFieldVisibility.PLAYER_PRIVATE -> scheme.primary
                        StoryStateFieldVisibility.ACTOR_SECRET -> domain.warning
                        StoryStateFieldVisibility.GM_ONLY -> scheme.error
                        StoryStateFieldVisibility.PUBLIC -> scheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(hintAccent.copy(alpha = 0.08f))
                            .border(0.5.dp, hintAccent.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = hintAccent,
                            modifier = Modifier.padding(top = 1.dp).size(13.dp),
                        )
                        Text(
                            text = visHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                if (wideningWarning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Medium)
                            .background(domain.warning.copy(alpha = 0.12f))
                            .border(0.75.dp, domain.warning.copy(alpha = 0.36f), InfinityShapeTokens.Medium)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = domain.warning,
                            modifier = Modifier.padding(top = 1.dp).size(15.dp),
                        )
                        Text(
                            text = stringResource(Res.string.theater_state_perm_widen_warning),
                            style = MaterialTheme.typography.labelSmall,
                            color = domain.warning,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!request.isCreate && existing != null) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_action_delete),
                        onClick = { onRequestDelete(request.sourceTarget, existing) },
                        variant = InfinityButtonVariant.DestructiveSurface,
                        size = InfinityButtonSize.Standard,
                        icon = Icons.Rounded.DeleteOutline,
                    )
                }
                Spacer(Modifier.weight(1f))
                InfinityButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.widthIn(min = 76.dp),
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_action_save),
                    onClick = {
                        val trimmedLabel = label.trim()
                        val effectiveList = if (selectedType == "list") {
                            val pending = newListEntry.trim()
                            if (pending.isNotEmpty()) listItems.toList() + pending else listItems.toList()
                        } else {
                            null
                        }
                        val effectiveRawValue = when (selectedType) {
                            "inventory" -> {
                                val pendingName = newInventoryName.trim()
                                val combined = buildList {
                                    addAll(inventoryItems)
                                    if (pendingName.isNotEmpty() && size < StateBoardEngine.MAX_INVENTORY_ITEMS) {
                                        val note = newInventoryNote.trim().takeIf(String::isNotEmpty)
                                        val existingIdx = indexOfFirst { it.name == pendingName }
                                        if (existingIdx >= 0) {
                                            val prev = this[existingIdx]
                                            this[existingIdx] = prev.copy(qty = prev.qty + 1.0, note = note ?: prev.note)
                                        } else {
                                            add(TheaterInventoryItemUi(pendingName, 1.0, note))
                                        }
                                    }
                                }
                                buildInventoryJson(combined).toString()
                            }
                            "clock" -> buildClockJson(
                                current = rawValue.trim().ifEmpty { "0" }.toDoubleOrNull() ?: 0.0,
                                max = meterMax.trim().toDoubleOrNull() ?: 4.0,
                                status = clockStatus,
                                deadline = clockDeadline,
                                onTrigger = clockOnTrigger,
                            ).toString()
                            else -> rawValue.trim()
                        }
                        val effectiveUnit = if (selectedType == "number" || selectedType == "meter") unit else null
                        if (request.isCreate) {
                            onSaveCreate(
                                selectedOwner,
                                generateStateFieldKey(trimmedLabel),
                                trimmedLabel,
                                selectedType,
                                effectiveRawValue,
                                meterMax.trim().toDoubleOrNull(),
                                effectiveUnit,
                                effectiveList,
                                selectedVisibility,
                            )
                        } else if (existing != null) {
                            onSaveEdit(
                                request.sourceTarget,
                                existing.id,
                                trimmedLabel,
                                existing.type,
                                effectiveRawValue,
                                meterMax.trim().toDoubleOrNull(),
                                effectiveUnit,
                                effectiveList,
                                selectedOwner,
                                selectedVisibility,
                            )
                        }
                    },
                    enabled = canSave,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.widthIn(min = 84.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TheaterNpcNarrowPublicSheet(
    request: NarrowNpcPublicRequest,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val selectedIds = remember(request) {
        mutableStateListOf<String>().apply { addAll(request.publicFields.map { it.id }) }
    }

    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.theater_state_narrow_npc_title, request.actorName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
            }

            Text(
                text = stringResource(Res.string.theater_state_narrow_npc_desc, request.actorName),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                request.publicFields.forEach { field ->
                    val checked = field.id in selectedIds
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (checked) scheme.primary.copy(alpha = 0.08f) else palette.card)
                            .border(
                                width = 0.75.dp,
                                color = if (checked) scheme.primary.copy(alpha = 0.40f) else palette.hairline,
                                shape = shape,
                            )
                            .clickable(role = Role.Checkbox) {
                                if (checked) selectedIds.remove(field.id) else selectedIds.add(field.id)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = field.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val summary = formatStateFieldCompactSummary(field)
                            if (summary.isNotBlank()) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Spacer(Modifier.weight(1f))
                InfinityButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_state_narrow_npc_confirm, selectedIds.size),
                    onClick = { onConfirm(selectedIds.toList()) },
                    enabled = selectedIds.isNotEmpty(),
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                )
            }
        }
    }
}

/** 依据用户输入的中文/英文显示名静默生成合规的状态字段内部键，用户无需手填英文 Key。 */
private fun generateStateFieldKey(label: String): String {
    val ascii = label.lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(24)
    if (ascii.length >= 2 && ascii.first().isLetter()) return ascii
    val hash = label.hashCode().toUInt().toString(16).padStart(6, '0').take(8)
    return "field_$hash"
}
