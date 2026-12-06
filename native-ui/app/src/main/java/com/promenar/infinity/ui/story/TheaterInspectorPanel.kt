package com.promenar.infinity.ui.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.story.graph.StoryGraphProjection
import com.promenar.infinity.data.story.state.StoryProjectedCard
import com.promenar.infinity.data.story.state.StoryProjectedField
import com.promenar.infinity.data.story.state.StoryProjectedPartition
import com.promenar.infinity.data.story.state.StoryProjectedStateBoard
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

@Composable
internal fun TheaterInspectorPanel(
    stateBoard: StoryProjectedStateBoard,
    participants: List<SessionParticipantEntity>,
    graph: StoryGraphProjection,
    isDirectorView: Boolean,
    libraryCharacters: List<CharacterCardEntity>,
    dailyAgents: List<AgentEntity>,
    onTogglePresence: (String, Boolean) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    onAddManualStateField: (ownerId: String?, key: String, label: String, type: String, rawValue: String, meterMax: Double?, secret: Boolean) -> Unit,
    docked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = rememberTheaterObsidianPalette()
    var activeTab by remember { mutableStateOf(TheaterInspectorTab.STATE) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.chrome),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (docked) Modifier.heightIn(min = 64.dp) else Modifier)
                .padding(horizontal = 12.dp, vertical = if (docked) 8.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityFilterChip(
                selected = activeTab == TheaterInspectorTab.STATE,
                onClick = { activeTab = TheaterInspectorTab.STATE },
                label = { Text(stringResource(R.string.theater_inspector_tab_state)) },
            )
            InfinityFilterChip(
                selected = activeTab == TheaterInspectorTab.CAST,
                onClick = { activeTab = TheaterInspectorTab.CAST },
                label = { Text(stringResource(R.string.theater_inspector_tab_cast)) },
            )
            InfinityFilterChip(
                selected = activeTab == TheaterInspectorTab.GRAPH,
                onClick = { activeTab = TheaterInspectorTab.GRAPH },
                leadingIcon = { Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(13.dp)) },
                label = { Text(stringResource(R.string.theater_inspector_tab_graph)) },
            )
        }
        HorizontalDivider(color = palette.hairline)

        when (activeTab) {
            TheaterInspectorTab.STATE -> TheaterStateBoardTab(
                stateBoard = stateBoard,
                participants = participants,
                isDirectorView = isDirectorView,
                palette = palette,
                onAddManualStateField = onAddManualStateField,
                modifier = Modifier.weight(1f),
            )
            TheaterInspectorTab.CAST -> TheaterCastTab(
                participants = participants,
                libraryCharacters = libraryCharacters,
                dailyAgents = dailyAgents,
                palette = palette,
                onTogglePresence = onTogglePresence,
                onRemoveParticipant = onRemoveParticipant,
                onAddCharacter = onAddCharacter,
                onAddGuestAgent = onAddGuestAgent,
                modifier = Modifier.weight(1f),
            )
            TheaterInspectorTab.GRAPH -> TheaterGraphTab(
                graph = graph,
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TheaterStateBoardTab(
    stateBoard: StoryProjectedStateBoard,
    participants: List<SessionParticipantEntity>,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onAddManualStateField: (ownerId: String?, key: String, label: String, type: String, rawValue: String, meterMax: Double?, secret: Boolean) -> Unit,
    docked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val participantsById = remember(participants) { participants.associateBy { it.id } }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }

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
            )
            TheaterTagBadge(
                text = if (isDirectorView) {
                    stringResource(R.string.theater_state_director_badge)
                } else {
                    stringResource(R.string.theater_state_player_badge)
                },
                accent = if (isDirectorView) scheme.primary else domain.warning,
                icon = if (isDirectorView) Icons.Rounded.Shield else Icons.Rounded.Lock,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityFilterChip(
                selected = selectedFilter == "ALL",
                onClick = { selectedFilter = "ALL" },
                label = { Text(stringResource(R.string.theater_state_filter_all)) },
            )
            InfinityFilterChip(
                selected = selectedFilter == "SCENE",
                onClick = { selectedFilter = "SCENE" },
                label = { Text(stringResource(R.string.theater_state_filter_scene)) },
            )
            stateBoard.cards.forEach { card ->
                val title = participantsById[card.ownerId]?.displayName ?: card.partition.title
                InfinityFilterChip(
                    selected = selectedFilter == card.ownerId,
                    onClick = { selectedFilter = card.ownerId },
                    label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val showShared = selectedFilter == "ALL" || selectedFilter == "SCENE"
            val filteredCards = when (selectedFilter) {
                "ALL" -> stateBoard.cards
                "SCENE" -> emptyList()
                else -> stateBoard.cards.filter { it.ownerId == selectedFilter }
            }

            if (showShared) {
                item(key = "shared-board") {
                    StatePartitionCard(
                        title = stateBoard.shared.title.ifBlank { stringResource(R.string.theater_state_shared_title) },
                        badge = stringResource(R.string.theater_badge_public),
                        accent = scheme.primary,
                        participant = null,
                        partition = stateBoard.shared,
                        isDirectorView = isDirectorView,
                        palette = palette,
                    )
                }
            }

            items(filteredCards, key = { it.id }) { card ->
                val seat = participantsById[card.ownerId]
                val isGm = seat?.kind == "GM"
                StatePartitionCard(
                    title = seat?.displayName ?: card.partition.title,
                    badge = if (isGm) stringResource(R.string.theater_badge_gm) else stringResource(R.string.theater_badge_npc),
                    accent = theaterActorAccent(card.ownerId, isGm = isGm),
                    participant = seat,
                    partition = card.partition,
                    isDirectorView = isDirectorView,
                    palette = palette,
                )
            }

            if (stateBoard.shared.fields.isEmpty() &&
                stateBoard.shared.hiddenFieldCount == 0 &&
                stateBoard.cards.all { it.partition.fields.isEmpty() && it.partition.hiddenFieldCount == 0 }
            ) {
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

    if (showAddDialog) {
        AddManualStateFieldDialog(
            participants = participants,
            onDismiss = { showAddDialog = false },
            onConfirm = { ownerId, key, label, type, value, maxVal, secret ->
                onAddManualStateField(ownerId, key, label, type, value, maxVal, secret)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun StatePartitionCard(
    title: String,
    badge: String,
    accent: Color,
    participant: SessionParticipantEntity?,
    partition: StoryProjectedPartition,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val publicFields = partition.fields.filter { it.acl.visibility == StoryVisibility.PUBLIC }
    val secretFields = partition.fields.filter { it.acl.visibility == StoryVisibility.SECRET }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (participant != null) {
                    TheaterActorAvatar(
                        name = participant.displayName,
                        avatarPath = participant.avatarPath,
                        seed = participant.id,
                        isGm = participant.kind == "GM",
                        size = 26.dp,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TheaterTagBadge(text = badge, accent = accent)
            }

            if (publicFields.isEmpty() && secretFields.isEmpty() && partition.hiddenFieldCount == 0) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            publicFields.forEach { field ->
                ProjectedStateFieldRow(field = field, accent = accent)
            }

            if (isDirectorView && secretFields.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(domain.warning.copy(alpha = 0.10f))
                        .border(0.75.dp, domain.warning.copy(alpha = 0.32f), InfinityShapeTokens.Medium)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(12.dp))
                        Text(
                            text = stringResource(R.string.theater_state_secret_section),
                            style = MaterialTheme.typography.labelSmall,
                            color = domain.warning,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    secretFields.forEach { field ->
                        ProjectedStateFieldRow(field = field, accent = domain.warning)
                    }
                }
            }

            if (partition.hiddenFieldCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(palette.chip)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.theater_state_hidden_count, partition.hiddenFieldCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(field.label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Text(
                        text = "${formatCompactNumber(cur)} / ${formatCompactNumber(max)}$unit",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(field.label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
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
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text(
                    text = valueStr,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
            }
        }
    }
}

private fun formatCompactNumber(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format("%.1f", v)

@Composable
private fun AddManualStateFieldDialog(
    participants: List<SessionParticipantEntity>,
    onDismiss: () -> Unit,
    onConfirm: (ownerId: String?, key: String, label: String, type: String, rawValue: String, meterMax: Double?, secret: Boolean) -> Unit,
) {
    var ownerId by remember { mutableStateOf<String?>(null) }
    var key by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("text") }
    var rawValue by remember { mutableStateOf("") }
    var maxValue by remember { mutableStateOf("100") }
    var secret by remember { mutableStateOf(false) }

    InfinityConfirmDialog(
        title = stringResource(R.string.theater_state_add_field),
        message = "",
        confirmText = stringResource(R.string.theater_action_save),
        onConfirm = {
            if (key.isNotBlank() && label.isNotBlank()) {
                onConfirm(ownerId, key, label, type, rawValue, maxValue.toDoubleOrNull(), secret)
            }
        },
        onCancel = onDismiss,
        confirmEnabled = key.isNotBlank() && label.isNotBlank(),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(
                        selected = ownerId == null,
                        onClick = { ownerId = null },
                        label = { Text(stringResource(R.string.theater_state_filter_scene)) },
                    )
                    participants.forEach { seat ->
                        InfinityFilterChip(
                            selected = ownerId == seat.id,
                            onClick = { ownerId = seat.id },
                            label = { Text(seat.displayName, maxLines = 1) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("text", "number", "meter", "list").forEach { t ->
                        InfinityFilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t) },
                        )
                    }
                }
                InfinityTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Key (a-z)") },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.theater_field_name)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = rawValue,
                    onValueChange = { rawValue = it },
                    label = { Text(if (type == "list") "A, B, C" else "Value") },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (type == "meter") {
                    InfinityTextField(
                        value = maxValue,
                        onValueChange = { maxValue = it },
                        label = { Text("Max") },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.theater_state_secret_section), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = secret, onCheckedChange = { secret = it })
                }
            }
        },
    )
}

@Composable
private fun TheaterCastTab(
    participants: List<SessionParticipantEntity>,
    libraryCharacters: List<CharacterCardEntity>,
    dailyAgents: List<AgentEntity>,
    palette: TheaterObsidianPalette,
    onTogglePresence: (String, Boolean) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val providerModelsFlow = remember { runCatching { ProviderManager.getInstance().providerModels }.getOrNull() }
    val providerModels = providerModelsFlow?.collectAsState()?.value.orEmpty()
    var pickerMode by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityButton(
                text = stringResource(R.string.theater_cast_add_character),
                onClick = { pickerMode = "CHAR" },
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Group,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = stringResource(R.string.theater_cast_add_guest),
                onClick = { pickerMode = "AGENT" },
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.SmartToy,
                modifier = Modifier.weight(1f),
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(participants, key = { it.id }) { seat ->
                val present = seat.presence == "PRESENT"
                val isGm = seat.kind == "GM"
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TheaterActorAvatar(
                            name = seat.displayName,
                            avatarPath = seat.avatarPath,
                            seed = seat.id,
                            isGm = isGm,
                            size = 34.dp,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = seat.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                TheaterTagBadge(
                                    text = if (isGm) stringResource(R.string.theater_badge_gm) else stringResource(R.string.theater_badge_npc),
                                    accent = theaterActorAccent(seat.id, isGm = isGm),
                                )
                            }
                            InfinityMetaLine(
                                segments = buildList {
                                    add(
                                        if (present) stringResource(R.string.theater_cast_present)
                                        else stringResource(R.string.theater_cast_absent),
                                    )
                                    seat.modelId?.takeIf(String::isNotBlank)?.let {
                                        val display = resolveModelDisplayName(it, providerModels)
                                        if (display.isNotBlank()) add(display)
                                    }
                                    seat.voiceId?.takeIf(String::isNotBlank)?.let { add(it) }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Switch(
                            checked = present,
                            onCheckedChange = { onTogglePresence(seat.id, it) },
                        )
                        if (participants.size > 1) {
                            InfinityButton(
                                text = stringResource(R.string.theater_cast_remove),
                                onClick = { onRemoveParticipant(seat.id) },
                                variant = InfinityButtonVariant.Subtle,
                                size = InfinityButtonSize.Compact,
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (pickerMode != null) {
        InfinityConfirmDialog(
            title = if (pickerMode == "CHAR") {
                stringResource(R.string.theater_cast_add_character)
            } else {
                stringResource(R.string.theater_cast_add_guest)
            },
            message = "",
            confirmText = stringResource(R.string.theater_action_close),
            cancelText = null,
            onConfirm = { pickerMode = null },
            onCancel = { pickerMode = null },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (pickerMode == "CHAR") {
                        libraryCharacters.take(12).forEach { card ->
                            InfinityButton(
                                text = card.name,
                                onClick = {
                                    onAddCharacter(card.id)
                                    pickerMode = null
                                },
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        dailyAgents.take(12).forEach { agent ->
                            InfinityButton(
                                text = agent.name,
                                onClick = {
                                    onAddGuestAgent(agent)
                                    pickerMode = null
                                },
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun TheaterGraphTab(
    graph: StoryGraphProjection,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (graph.nodes.isEmpty() && graph.edges.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.theater_graph_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TheaterTagBadge(
                        text = stringResource(R.string.theater_graph_nodes_count, graph.nodes.size),
                        accent = scheme.primary,
                        icon = Icons.Rounded.Hub,
                    )
                    TheaterTagBadge(
                        text = stringResource(R.string.theater_graph_edges_count, graph.edges.size),
                        accent = scheme.primary,
                    )
                }
            }
            if (graph.nodes.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        graph.nodes.forEach { node ->
                            TheaterTagBadge(text = node.name, accent = theaterActorAccent(node.name))
                        }
                    }
                }
            }
            items(graph.edges) { edge ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = palette.card,
                    border = BorderStroke(0.75.dp, palette.hairline),
                ) {
                    Text(
                        text = "${edge.source} → ${edge.relation} → ${edge.target}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
