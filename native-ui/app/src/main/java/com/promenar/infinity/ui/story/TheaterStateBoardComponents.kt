package com.promenar.infinity.ui.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID
import com.promenar.infinity.data.story.state.StoryProjectedCard
import com.promenar.infinity.data.story.state.StoryProjectedField
import com.promenar.infinity.data.story.state.StoryProjectedStateBoard
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

internal enum class TheaterStateFieldBucket {
    PUBLIC,
    PLAYER_PRIVATE,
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
        return if (cardOwnerId == STORY_PLAYER_OWNER_ID) {
            TheaterStateFieldBucket.PLAYER_PRIVATE
        } else {
            TheaterStateFieldBucket.GM_ONLY
        }
    }
    val audience = field.acl.visibleTo.orEmpty().toSet()
    return when {
        cardOwnerId == STORY_PLAYER_OWNER_ID -> {
            if ("PLAYER" in audience) TheaterStateFieldBucket.PLAYER_PRIVATE else TheaterStateFieldBucket.GM_ONLY
        }
        cardOwnerId != null && cardOwnerId in audience -> TheaterStateFieldBucket.ACTOR_SECRET
        "PLAYER" in audience -> TheaterStateFieldBucket.PLAYER_PRIVATE
        else -> TheaterStateFieldBucket.GM_ONLY
    }
}

internal fun isWideningToPublic(
    currentBucket: TheaterStateFieldBucket,
    targetVisibility: StoryStateFieldVisibility,
): Boolean = currentBucket != TheaterStateFieldBucket.PUBLIC && targetVisibility == StoryStateFieldVisibility.PUBLIC

internal fun defaultManualFieldVisibility(target: StoryStateTarget): StoryStateFieldVisibility = when (target) {
    StoryStateTarget.Shared -> StoryStateFieldVisibility.PUBLIC
    StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> StoryStateFieldVisibility.PLAYER_PRIVATE
    is StoryStateTarget.Card -> StoryStateFieldVisibility.ACTOR_SECRET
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
    else -> {
        val text = when (val v = field.value) {
            is JsonPrimitive -> v.contentOrNull.orEmpty()
            else -> v.toString()
        }
        text + field.unit.orEmpty()
    }
}

private fun formatStateNumber(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

private data class PermissionEditContext(
    val sourceTarget: StoryStateTarget,
    val cardTitle: String,
    val cardOwnerId: String?,
    val actorName: String?,
    val fields: List<StoryProjectedField>,
)

@Composable
internal fun TheaterStateBoardTab(
    stateBoard: StoryProjectedStateBoard,
    participants: List<SessionParticipantEntity>,
    playerDisplayName: String,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onAddManualStateField: (
        target: StoryStateTarget,
        key: String,
        label: String,
        type: String,
        rawValue: String,
        meterMax: Double?,
        visibility: StoryStateFieldVisibility,
    ) -> Unit,
    onMoveSharedFieldsToPlayer: (fieldIds: List<String>) -> Unit,
    onUpdateStateFieldVisibility: (
        sourceTarget: StoryStateTarget,
        fieldId: String,
        destTarget: StoryStateTarget,
        visibility: StoryStateFieldVisibility,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val participantsById = remember(participants) { participants.associateBy { it.id } }
    val playerCard = remember(stateBoard.cards) {
        stateBoard.cards.firstOrNull { it.ownerId == STORY_PLAYER_OWNER_ID }
    }
    val actorCards = remember(stateBoard.cards) {
        stateBoard.cards.filterNot { it.ownerId == STORY_PLAYER_OWNER_ID }
    }
    val publicSharedFields = remember(stateBoard.shared.fields) {
        stateBoard.shared.fields.filter { it.acl.visibility == StoryVisibility.PUBLIC }
    }
    val playerCardDefaultTitle = stringResource(R.string.theater_state_player_card_default)
    val playerCardTitle = if (playerDisplayName.isNotBlank()) {
        "$playerCardDefaultTitle ($playerDisplayName)"
    } else {
        playerCardDefaultTitle
    }

    var selectedFilter by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showMigrateSheet by remember { mutableStateOf(false) }
    var permissionContext by remember { mutableStateOf<PermissionEditContext?>(null) }

    LaunchedEffect(playerCard?.id, actorCards) {
        val validFilters = buildSet {
            add("ALL")
            add("SCENE")
            if (playerCard != null) add(STORY_PLAYER_CARD_ID)
            actorCards.forEach { add(it.ownerId) }
        }
        if (selectedFilter !in validFilters) selectedFilter = "ALL"
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.theater_state_board_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            TheaterTagBadge(
                text = stringResource(
                    if (isDirectorView) R.string.theater_state_director_badge
                    else R.string.theater_state_player_badge,
                ),
                accent = if (isDirectorView) scheme.primary else domain.warning,
                icon = if (isDirectorView) Icons.Rounded.Shield else Icons.Rounded.Lock,
            )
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
                selected = selectedFilter == "ALL",
                onClick = { selectedFilter = "ALL" },
                label = { Text(stringResource(R.string.theater_state_filter_all), maxLines = 1, softWrap = false) },
            )
            InfinityFilterChip(
                selected = selectedFilter == "SCENE",
                onClick = { selectedFilter = "SCENE" },
                label = { Text(stringResource(R.string.theater_state_filter_scene), maxLines = 1, softWrap = false) },
            )
            if (playerCard != null) {
                InfinityFilterChip(
                    selected = selectedFilter == STORY_PLAYER_CARD_ID,
                    onClick = { selectedFilter = STORY_PLAYER_CARD_ID },
                    label = { Text(stringResource(R.string.theater_state_filter_player), maxLines = 1, softWrap = false) },
                )
            }
            actorCards.forEach { card ->
                val title = participantsById[card.ownerId]?.displayName ?: card.partition.title
                InfinityFilterChip(
                    selected = selectedFilter == card.ownerId,
                    onClick = { selectedFilter = card.ownerId },
                    label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        val showShared = selectedFilter == "ALL" || selectedFilter == "SCENE"
        val showPlayer = playerCard != null && (selectedFilter == "ALL" || selectedFilter == STORY_PLAYER_CARD_ID)
        val filteredActorCards = when (selectedFilter) {
            "ALL" -> actorCards
            "SCENE", STORY_PLAYER_CARD_ID -> emptyList()
            else -> actorCards.filter { it.ownerId == selectedFilter }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showShared) {
                item(key = "shared-board") {
                    val sharedDefaultTitle = stringResource(R.string.theater_state_shared_title)
                    WorldPublicStateCard(
                        title = stateBoard.shared.title
                            .takeUnless { it.isBlank() || it == "公共状态" || it == "公共场景" }
                            ?: sharedDefaultTitle,
                        fields = stateBoard.shared.fields,
                        hiddenFieldCount = stateBoard.shared.hiddenFieldCount,
                        canOrganize = publicSharedFields.isNotEmpty(),
                        isDirectorView = isDirectorView,
                        palette = palette,
                        onOrganizeClick = { showMigrateSheet = true },
                        onAdjustPermissions = if (isDirectorView && stateBoard.shared.fields.isNotEmpty()) {
                            {
                                permissionContext = PermissionEditContext(
                                    sourceTarget = StoryStateTarget.Shared,
                                    cardTitle = sharedDefaultTitle,
                                    cardOwnerId = null,
                                    actorName = null,
                                    fields = stateBoard.shared.fields,
                                )
                            }
                        } else null,
                    )
                }
            }

            if (showPlayer) {
                item(key = "player-board") {
                    PlayerPrivateStateCard(
                        title = playerCardTitle,
                        card = requireNotNull(playerCard),
                        isDirectorView = isDirectorView,
                        palette = palette,
                        onAdjustPermissions = if (isDirectorView && playerCard.partition.fields.isNotEmpty()) {
                            {
                                permissionContext = PermissionEditContext(
                                    sourceTarget = StoryStateTarget.Card(STORY_PLAYER_CARD_ID),
                                    cardTitle = playerCardTitle,
                                    cardOwnerId = STORY_PLAYER_OWNER_ID,
                                    actorName = null,
                                    fields = playerCard.partition.fields,
                                )
                            }
                        } else null,
                    )
                }
            }

            items(filteredActorCards, key = { it.id }) { card ->
                val seat = participantsById[card.ownerId]
                val isGm = seat?.kind == "GM"
                val cardTitle = seat?.displayName ?: card.partition.title
                ActorTieredStateCard(
                    title = cardTitle,
                    card = card,
                    participant = seat,
                    isGm = isGm,
                    isDirectorView = isDirectorView,
                    palette = palette,
                    onAdjustPermissions = if (isDirectorView && card.partition.fields.isNotEmpty()) {
                        {
                            permissionContext = PermissionEditContext(
                                sourceTarget = StoryStateTarget.Card(card.id),
                                cardTitle = cardTitle,
                                cardOwnerId = card.ownerId,
                                actorName = cardTitle,
                                fields = card.partition.fields,
                            )
                        }
                    } else null,
                )
            }

            val allEmpty = stateBoard.shared.fields.isEmpty() &&
                stateBoard.shared.hiddenFieldCount == 0 &&
                stateBoard.cards.all { it.partition.fields.isEmpty() && it.partition.hiddenFieldCount == 0 }
            if (allEmpty) {
                item(key = "state-empty") {
                    Text(
                        text = stringResource(
                            if (isDirectorView) R.string.theater_state_empty
                            else R.string.theater_state_empty_player,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            if (isDirectorView) {
                item(key = "add-state-btn") {
                    InfinityButton(
                        text = stringResource(R.string.theater_state_add_field),
                        onClick = { showAddDialog = true },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Add,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showMigrateSheet && publicSharedFields.isNotEmpty()) {
        TheaterStateMigrationSheet(
            publicFields = publicSharedFields,
            palette = palette,
            onDismiss = { showMigrateSheet = false },
            onConfirmMove = { selectedIds ->
                showMigrateSheet = false
                onMoveSharedFieldsToPlayer(selectedIds)
            },
        )
    }

    val editingPerm = permissionContext
    if (isDirectorView && editingPerm != null && editingPerm.fields.isNotEmpty()) {
        TheaterStatePermissionSheet(
            context = editingPerm,
            palette = palette,
            onDismiss = { permissionContext = null },
            onApply = { fieldId, destTarget, visibility ->
                permissionContext = null
                onUpdateStateFieldVisibility(editingPerm.sourceTarget, fieldId, destTarget, visibility)
            },
        )
    }

    if (showAddDialog) {
        AddManualStateFieldDialog(
            participants = participants.filter { it.kind != "GM" },
            playerCardTitle = playerCardTitle,
            onDismiss = { showAddDialog = false },
            onConfirm = { target, key, label, type, value, maxVal, visibility ->
                onAddManualStateField(target, key, label, type, value, maxVal, visibility)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun StateCardHeaderPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.34f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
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
private fun StatePartitionShell(
    title: String,
    subtitle: String,
    subtitleIcon: ImageVector,
    accent: Color,
    leadingIcon: ImageVector? = null,
    participant: SessionParticipantEntity? = null,
    borderAccent: Color? = null,
    headerActionLabel: String? = null,
    headerActionIcon: ImageVector? = null,
    onHeaderAction: (() -> Unit)? = null,
    palette: TheaterObsidianPalette,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.85.dp, borderAccent ?: palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (participant != null) {
                    TheaterActorAvatar(
                        name = participant.displayName,
                        avatarPath = participant.avatarPath,
                        seed = participant.id,
                        isGm = participant.kind == "GM",
                        size = 26.dp,
                    )
                } else if (leadingIcon != null) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.15f))
                            .border(0.75.dp, accent.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(leadingIcon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        Icon(subtitleIcon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (headerActionLabel != null && headerActionIcon != null && onHeaderAction != null) {
                    StateCardHeaderPill(
                        label = headerActionLabel,
                        icon = headerActionIcon,
                        accent = scheme.primary,
                        onClick = onHeaderAction,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun WorldPublicStateCard(
    title: String,
    fields: List<StoryProjectedField>,
    hiddenFieldCount: Int,
    canOrganize: Boolean,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onOrganizeClick: () -> Unit,
    onAdjustPermissions: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val publicFields = fields.filter { classifyProjectedStateField(it, null, isDirectorView) == TheaterStateFieldBucket.PUBLIC }
    val playerScopedFields = fields.filter { classifyProjectedStateField(it, null, isDirectorView) == TheaterStateFieldBucket.PLAYER_PRIVATE }
    val gmOnlyFields = fields.filter { classifyProjectedStateField(it, null, isDirectorView) == TheaterStateFieldBucket.GM_ONLY }

    val actionLabel = when {
        canOrganize -> stringResource(R.string.theater_state_action_organize)
        onAdjustPermissions != null -> stringResource(R.string.theater_state_action_permissions)
        else -> null
    }
    val actionIcon = if (canOrganize) Icons.Rounded.SwapHoriz else Icons.Rounded.Tune
    val actionClick = if (canOrganize) onOrganizeClick else onAdjustPermissions

    StatePartitionShell(
        title = title,
        subtitle = stringResource(R.string.theater_state_shared_scope_note),
        subtitleIcon = Icons.Rounded.Public,
        accent = scheme.onSurfaceVariant,
        leadingIcon = Icons.Rounded.Public,
        headerActionLabel = actionLabel,
        headerActionIcon = actionIcon,
        onHeaderAction = actionClick,
        palette = palette,
    ) {
        if (fields.isEmpty() && hiddenFieldCount == 0) {
            Text(text = "—", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        publicFields.forEach { field ->
            ProjectedStateFieldRow(field = field, accent = scheme.primary)
        }
        if (playerScopedFields.isNotEmpty()) {
            VisibilityFieldGroupBox(
                label = stringResource(R.string.theater_state_group_player_private),
                icon = Icons.Rounded.Lock,
                accent = scheme.primary,
                fields = playerScopedFields,
            )
        }
        if (isDirectorView && gmOnlyFields.isNotEmpty()) {
            VisibilityFieldGroupBox(
                label = stringResource(R.string.theater_state_group_gm_only),
                icon = Icons.Rounded.Shield,
                accent = domain.warning,
                fields = gmOnlyFields,
            )
        }
        if (hiddenFieldCount > 0) {
            HiddenStateCountBar(
                text = stringResource(R.string.theater_state_hidden_count, hiddenFieldCount),
                palette = palette,
            )
        }
    }
}

@Composable
private fun PlayerPrivateStateCard(
    title: String,
    card: StoryProjectedCard,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onAdjustPermissions: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val fields = card.partition.fields
    val playerFields = fields.filter {
        classifyProjectedStateField(it, STORY_PLAYER_OWNER_ID, isDirectorView) == TheaterStateFieldBucket.PLAYER_PRIVATE
    }
    val gmOnlyFields = fields.filter {
        classifyProjectedStateField(it, STORY_PLAYER_OWNER_ID, isDirectorView) == TheaterStateFieldBucket.GM_ONLY
    }

    StatePartitionShell(
        title = title,
        subtitle = stringResource(R.string.theater_state_player_scope_note),
        subtitleIcon = Icons.Rounded.Lock,
        accent = scheme.primary,
        leadingIcon = Icons.Rounded.Person,
        borderAccent = scheme.primary.copy(alpha = 0.36f),
        headerActionLabel = if (onAdjustPermissions != null) stringResource(R.string.theater_state_action_permissions) else null,
        headerActionIcon = Icons.Rounded.Tune,
        onHeaderAction = onAdjustPermissions,
        palette = palette,
    ) {
        if (fields.isEmpty() && card.partition.hiddenFieldCount == 0) {
            Text(text = "—", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        playerFields.forEach { field ->
            ProjectedStateFieldRow(field = field, accent = scheme.primary)
        }
        if (isDirectorView && gmOnlyFields.isNotEmpty()) {
            VisibilityFieldGroupBox(
                label = stringResource(R.string.theater_state_group_gm_only),
                icon = Icons.Rounded.Shield,
                accent = domain.warning,
                fields = gmOnlyFields,
            )
        }
        if (card.partition.hiddenFieldCount > 0) {
            HiddenStateCountBar(
                text = stringResource(R.string.theater_state_hidden_gm_only_count, card.partition.hiddenFieldCount),
                palette = palette,
            )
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
    onAdjustPermissions: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = theaterActorAccent(card.ownerId, isGm = isGm)
    val fields = card.partition.fields
    val publicFields = fields.filter {
        classifyProjectedStateField(it, card.ownerId, isDirectorView) == TheaterStateFieldBucket.PUBLIC
    }
    val actorSecretFields = fields.filter {
        classifyProjectedStateField(it, card.ownerId, isDirectorView) == TheaterStateFieldBucket.ACTOR_SECRET
    }
    val gmOnlyFields = fields.filter {
        val bucket = classifyProjectedStateField(it, card.ownerId, isDirectorView)
        bucket == TheaterStateFieldBucket.GM_ONLY || bucket == TheaterStateFieldBucket.PLAYER_PRIVATE
    }

    val subtitle = when {
        isGm -> stringResource(R.string.theater_state_gm_legacy_scope_note)
        isDirectorView -> stringResource(R.string.theater_state_npc_director_scope_note)
        else -> stringResource(R.string.theater_state_npc_public_scope_note)
    }

    StatePartitionShell(
        title = title,
        subtitle = subtitle,
        subtitleIcon = if (isDirectorView) Icons.Rounded.Lock else Icons.Rounded.Visibility,
        accent = accent,
        participant = participant,
        headerActionLabel = if (onAdjustPermissions != null) stringResource(R.string.theater_state_action_permissions) else null,
        headerActionIcon = Icons.Rounded.Tune,
        onHeaderAction = onAdjustPermissions,
        palette = palette,
    ) {
        if (fields.isEmpty() && card.partition.hiddenFieldCount == 0) {
            Text(text = "—", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        publicFields.forEach { field ->
            ProjectedStateFieldRow(field = field, accent = accent)
        }
        if (isDirectorView && actorSecretFields.isNotEmpty()) {
            VisibilityFieldGroupBox(
                label = stringResource(R.string.theater_state_group_actor_secret, title),
                icon = Icons.Rounded.Lock,
                accent = domain.info,
                fields = actorSecretFields,
            )
        }
        if (isDirectorView && gmOnlyFields.isNotEmpty()) {
            VisibilityFieldGroupBox(
                label = stringResource(R.string.theater_state_group_gm_only),
                icon = Icons.Rounded.Shield,
                accent = domain.warning,
                fields = gmOnlyFields,
            )
        }
        if (card.partition.hiddenFieldCount > 0) {
            HiddenStateCountBar(
                text = stringResource(R.string.theater_state_hidden_count, card.partition.hiddenFieldCount),
                palette = palette,
            )
        }
    }
}

@Composable
private fun VisibilityFieldGroupBox(
    label: String,
    icon: ImageVector,
    accent: Color,
    fields: List<StoryProjectedField>,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(accent.copy(alpha = 0.09f))
            .border(0.75.dp, accent.copy(alpha = 0.28f), InfinityShapeTokens.Medium)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        fields.forEach { field ->
            ProjectedStateFieldRow(field = field, accent = accent)
        }
    }
}

@Composable
private fun HiddenStateCountBar(
    text: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(palette.chip)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProjectedStateFieldRow(field: StoryProjectedField, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    when (field.type) {
        "meter" -> {
            val obj = field.value as? JsonObject
            val cur = obj?.get("current")?.jsonPrimitive?.doubleOrNull ?: 0.0
            val max = (obj?.get("max")?.jsonPrimitive?.doubleOrNull ?: 100.0).coerceAtLeast(1.0)
            val ratio = (cur / max).toFloat().coerceIn(0f, 1f)
            val unit = field.unit.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        text = "${formatStateNumber(cur)} / ${formatStateNumber(max)}$unit",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityLinearProgressIndicator(
                    progress = { ratio },
                    color = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
            }
        }
        "list" -> {
            val items = (field.value as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            val listScroll = rememberScrollState()
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(listScroll)
                        .horizontalScroll(listScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items.forEach { item ->
                        TheaterTagBadge(text = item, accent = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        else -> {
            val valueStr = when (val v = field.value) {
                is JsonPrimitive -> v.contentOrNull.orEmpty()
                else -> v.toString()
            } + field.unit.orEmpty()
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
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 112.dp)
                        .padding(end = 8.dp),
                )
                Text(
                    text = valueStr,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TheaterStateMigrationSheet(
    publicFields: List<StoryProjectedField>,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onConfirmMove: (List<String>) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val selectedIds = remember(publicFields) { mutableStateListOf<String>() }

    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.theater_state_migrate_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.theater_state_migrate_guide),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                publicFields.forEach { field ->
                    val checked = field.id in selectedIds
                    val rowBg = if (checked) scheme.primary.copy(alpha = 0.11f) else palette.card
                    val rowBorder = if (checked) scheme.primary.copy(alpha = 0.45f) else palette.hairline
                    Surface(
                        onClick = {
                            if (checked) selectedIds.remove(field.id) else selectedIds.add(field.id)
                        },
                        shape = InfinityShapeTokens.Medium,
                        color = rowBg,
                        border = BorderStroke(0.85.dp, rowBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = field.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatStateFieldCompactSummary(field).ifBlank { "—" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TheaterTagBadge(
                                text = stringResource(
                                    if (checked) R.string.theater_state_migrate_badge_move
                                    else R.string.theater_state_migrate_badge_keep,
                                ),
                                accent = if (checked) scheme.primary else scheme.onSurfaceVariant,
                                icon = if (checked) Icons.Rounded.Lock else Icons.Rounded.Public,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(InfinityShapeTokens.Medium)
                    .background(domain.info.copy(alpha = 0.10f))
                    .border(0.75.dp, domain.info.copy(alpha = 0.25f), InfinityShapeTokens.Medium)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = domain.info, modifier = Modifier.size(14.dp))
                Text(
                    text = stringResource(R.string.theater_state_migrate_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(R.string.theater_state_migrate_confirm, selectedIds.size),
                    onClick = { onConfirmMove(selectedIds.toList()) },
                    enabled = selectedIds.isNotEmpty(),
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.Lock,
                    modifier = Modifier.weight(1.45f),
                )
            }
        }
    }
}

private data class PermissionOption(
    val destTarget: StoryStateTarget,
    val visibility: StoryStateFieldVisibility,
    val label: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TheaterStatePermissionSheet(
    context: PermissionEditContext,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onApply: (fieldId: String, destTarget: StoryStateTarget, visibility: StoryStateFieldVisibility) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    var selectedFieldId by remember(context.fields) { mutableStateOf(context.fields.first().id) }
    val selectedField = context.fields.firstOrNull { it.id == selectedFieldId } ?: context.fields.first()
    val currentBucket = classifyProjectedStateField(selectedField, context.cardOwnerId, isDirectorView = true)

    val labelPublic = stringResource(R.string.theater_state_perm_public)
    val labelPlayer = stringResource(R.string.theater_state_perm_player)
    val labelGm = stringResource(R.string.theater_state_perm_gm)
    val labelActor = context.actorName?.let { stringResource(R.string.theater_state_perm_actor, it) }

    val options = remember(context.sourceTarget, context.cardOwnerId, labelPublic, labelPlayer, labelActor, labelGm) {
        buildList {
            when (context.cardOwnerId) {
                null -> {
                    add(PermissionOption(StoryStateTarget.Shared, StoryStateFieldVisibility.PUBLIC, labelPublic))
                    add(PermissionOption(StoryStateTarget.Card(STORY_PLAYER_CARD_ID), StoryStateFieldVisibility.PLAYER_PRIVATE, labelPlayer))
                    add(PermissionOption(StoryStateTarget.Card(STORY_PLAYER_CARD_ID), StoryStateFieldVisibility.GM_ONLY, labelGm))
                }
                STORY_PLAYER_OWNER_ID -> {
                    add(PermissionOption(StoryStateTarget.Shared, StoryStateFieldVisibility.PUBLIC, labelPublic))
                    add(PermissionOption(StoryStateTarget.Card(STORY_PLAYER_CARD_ID), StoryStateFieldVisibility.PLAYER_PRIVATE, labelPlayer))
                    add(PermissionOption(StoryStateTarget.Card(STORY_PLAYER_CARD_ID), StoryStateFieldVisibility.GM_ONLY, labelGm))
                }
                else -> {
                    add(PermissionOption(context.sourceTarget, StoryStateFieldVisibility.PUBLIC, labelPublic))
                    if (labelActor != null) {
                        add(PermissionOption(context.sourceTarget, StoryStateFieldVisibility.ACTOR_SECRET, labelActor))
                    }
                    add(PermissionOption(context.sourceTarget, StoryStateFieldVisibility.GM_ONLY, labelGm))
                }
            }
        }
    }

    var selectedOption by remember(selectedFieldId, options) {
        val currentVis = when (currentBucket) {
            TheaterStateFieldBucket.PUBLIC -> StoryStateFieldVisibility.PUBLIC
            TheaterStateFieldBucket.PLAYER_PRIVATE -> StoryStateFieldVisibility.PLAYER_PRIVATE
            TheaterStateFieldBucket.ACTOR_SECRET -> StoryStateFieldVisibility.ACTOR_SECRET
            TheaterStateFieldBucket.GM_ONLY -> StoryStateFieldVisibility.GM_ONLY
        }
        mutableStateOf(options.firstOrNull { it.visibility == currentVis } ?: options.first())
    }
    val wideningToPublic = isWideningToPublic(currentBucket, selectedOption.visibility)

    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.theater_state_perm_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TheaterTagBadge(text = context.cardTitle, accent = scheme.primary)
                }
                Text(
                    text = stringResource(R.string.theater_state_perm_guide),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.theater_state_perm_field_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                val fieldScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(fieldScroll)
                        .horizontalScroll(fieldScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    context.fields.forEach { field ->
                        InfinityFilterChip(
                            selected = field.id == selectedField.id,
                            onClick = { selectedFieldId = field.id },
                            label = { Text(field.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.theater_state_perm_scope_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                val scopeScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(scopeScroll)
                        .horizontalScroll(scopeScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    options.forEach { option ->
                        InfinityFilterChip(
                            selected = selectedOption == option,
                            onClick = { selectedOption = option },
                            label = { Text(option.label, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }

            if (wideningToPublic) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(domain.warning.copy(alpha = 0.12f))
                        .border(0.75.dp, domain.warning.copy(alpha = 0.35f), InfinityShapeTokens.Medium)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = domain.warning, modifier = Modifier.size(15.dp))
                    Text(
                        text = stringResource(R.string.theater_state_perm_widen_warning),
                        style = MaterialTheme.typography.labelSmall,
                        color = domain.warning,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(R.string.theater_action_save),
                    onClick = { onApply(selectedField.id, selectedOption.destTarget, selectedOption.visibility) },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1.3f),
                )
            }
        }
    }
}

@Composable
private fun AddManualStateFieldDialog(
    participants: List<SessionParticipantEntity>,
    playerCardTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (
        target: StoryStateTarget,
        key: String,
        label: String,
        type: String,
        rawValue: String,
        meterMax: Double?,
        visibility: StoryStateFieldVisibility,
    ) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var target by remember { mutableStateOf<StoryStateTarget>(StoryStateTarget.Card(STORY_PLAYER_CARD_ID)) }
    var visibility by remember { mutableStateOf(StoryStateFieldVisibility.PLAYER_PRIVATE) }
    var label by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("text") }
    var rawValue by remember { mutableStateOf("") }
    var maxValue by remember { mutableStateOf("100") }

    val typeOptions = listOf(
        "text" to R.string.theater_state_type_text,
        "number" to R.string.theater_state_type_number,
        "meter" to R.string.theater_state_type_meter,
        "list" to R.string.theater_state_type_list,
    )

    val selectedActorName = (target as? StoryStateTarget.Card)?.let { cardTarget ->
        participants.firstOrNull { it.id == cardTarget.participantId }?.displayName
    }
    val visibilityOptions = when (target) {
        StoryStateTarget.Shared -> listOf(
            StoryStateFieldVisibility.PUBLIC to stringResource(R.string.theater_state_perm_public),
        )
        StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> listOf(
            StoryStateFieldVisibility.PLAYER_PRIVATE to stringResource(R.string.theater_state_perm_player),
            StoryStateFieldVisibility.GM_ONLY to stringResource(R.string.theater_state_perm_gm),
        )
        is StoryStateTarget.Card -> listOf(
            StoryStateFieldVisibility.ACTOR_SECRET to stringResource(
                R.string.theater_state_perm_actor,
                selectedActorName.orEmpty(),
            ),
            StoryStateFieldVisibility.PUBLIC to stringResource(R.string.theater_state_perm_public),
            StoryStateFieldVisibility.GM_ONLY to stringResource(R.string.theater_state_perm_gm),
        )
    }

    InfinityConfirmDialog(
        title = stringResource(R.string.theater_state_add_field),
        message = "",
        confirmText = stringResource(R.string.theater_action_save),
        onConfirm = {
            val trimmedLabel = label.trim()
            if (trimmedLabel.isNotEmpty()) {
                val generatedKey = generateStateFieldKey(trimmedLabel)
                onConfirm(target, generatedKey, trimmedLabel, type, rawValue.trim(), maxValue.toDoubleOrNull(), visibility)
            }
        },
        onCancel = onDismiss,
        confirmEnabled = label.isNotBlank(),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.theater_state_owner_label),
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
                            selected = target == StoryStateTarget.Shared,
                            onClick = {
                                target = StoryStateTarget.Shared
                                visibility = defaultManualFieldVisibility(StoryStateTarget.Shared)
                            },
                            label = { Text(stringResource(R.string.theater_state_filter_scene), maxLines = 1, softWrap = false) },
                        )
                        InfinityFilterChip(
                            selected = target == StoryStateTarget.Card(STORY_PLAYER_CARD_ID),
                            onClick = {
                                val next = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
                                target = next
                                visibility = defaultManualFieldVisibility(next)
                            },
                            label = { Text(playerCardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                        participants.forEach { seat ->
                            val seatTarget = StoryStateTarget.Card(seat.id)
                            InfinityFilterChip(
                                selected = target == seatTarget,
                                onClick = {
                                    target = seatTarget
                                    visibility = defaultManualFieldVisibility(seatTarget)
                                },
                                label = { Text(seat.displayName, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.theater_state_visibility_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    val visScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(visScroll)
                            .horizontalScroll(visScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        visibilityOptions.forEach { (option, optionLabel) ->
                            InfinityFilterChip(
                                selected = visibility == option,
                                onClick = { visibility = option },
                                label = { Text(optionLabel, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.theater_state_type_label),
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
                        typeOptions.forEach { (keyType, labelRes) ->
                            InfinityFilterChip(
                                selected = type == keyType,
                                onClick = { type = keyType },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }
                InfinityTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.theater_state_field_name_label)) },
                    placeholder = { Text(stringResource(R.string.theater_state_field_name_placeholder)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (type == "meter") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityTextField(
                            value = rawValue,
                            onValueChange = { rawValue = it },
                            label = { Text(stringResource(R.string.theater_state_value_label)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityTextField(
                            value = maxValue,
                            onValueChange = { maxValue = it },
                            label = { Text(stringResource(R.string.theater_state_meter_max_label)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    InfinityTextField(
                        value = rawValue,
                        onValueChange = { rawValue = it },
                        label = {
                            Text(
                                stringResource(
                                    if (type == "list") R.string.theater_state_list_value_label
                                    else R.string.theater_state_value_label,
                                ),
                            )
                        },
                        placeholder = if (type == "list") {
                            { Text(stringResource(R.string.theater_state_list_value_placeholder)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    )
}

/** 依据用户输入的中文/英文显示名静默生成合规的状态字段内部键，用户无需手填英文 Key。 */
private fun generateStateFieldKey(label: String): String {
    val ascii = label.lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(24)
    if (ascii.length >= 2 && ascii.first().isLetter()) return ascii
    val hash = label.hashCode().toUInt().toString(16).padStart(6, '0').take(8)
    return "field_$hash"
}
