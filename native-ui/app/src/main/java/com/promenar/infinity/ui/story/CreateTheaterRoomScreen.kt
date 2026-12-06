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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.story.catalog.StoryActorKind
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SelectedCastEntry(
    val localKey: String,
    val draft: StoryParticipantDraft,
)

@Composable
internal fun CreateTheaterRoomScreen(
    onNavigateBack: () -> Unit,
    onRoomCreated: (String) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    val characters by app.storyCatalogRepository.observeCharacters().collectAsState(initial = emptyList())
    val personas by app.storyCatalogRepository.observePersonas().collectAsState(initial = emptyList())
    val lorebooks by app.storyCatalogRepository.observeLorebooks().collectAsState(initial = emptyList())
    val theaterDefaults by app.storyDefaultModelStore.state.collectAsState()
    val providerModelsFlow = remember { runCatching { ProviderManager.getInstance().providerModels }.getOrNull() }
    val providerModels = providerModelsFlow?.collectAsState()?.value.orEmpty()
    val chatModels = remember(providerModels) {
        providerModels.filter { it.enabled && it.effectiveMediaSettings() == null }
    }
    var dailyAgents by remember { mutableStateOf<List<AgentEntity>>(emptyList()) }

    LaunchedEffect(Unit) {
        dailyAgents = withContext(Dispatchers.IO) { runCatching { app.database.agentDao().getAll() }.getOrDefault(emptyList()) }
    }

    var title by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("") }
    var perspective by remember { mutableStateOf(StoryPerspective.PLAYER) }
    var spoilerLocked by remember { mutableStateOf(false) }
    val selectedCast = remember { mutableStateListOf<SelectedCastEntry>() }
    var selectedPersonaId by remember { mutableStateOf<String?>(null) }
    var selectedLorebookIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedRoomModelId by remember { mutableStateOf<String?>(null) }
    var scheduling by remember { mutableStateOf(StoryScheduling.MANUAL) }
    var maxAutoReplies by remember { mutableIntStateOf(3) }
    var allowBackstage by remember { mutableStateOf(false) }
    var allowSelfState by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }

    var showLibraryPicker by remember { mutableStateOf(false) }
    var showAgentPicker by remember { mutableStateOf(false) }
    var showPersonaPicker by remember { mutableStateOf(false) }
    var showLorebookPicker by remember { mutableStateOf(false) }
    var showRoomModelPicker by remember { mutableStateOf(false) }

    val hasGm = selectedCast.any { it.draft.kind == StoryActorKind.GM }
    LaunchedEffect(hasGm) {
        if (!hasGm && scheduling == StoryScheduling.GM_LED) {
            scheduling = StoryScheduling.NATURAL
        }
    }

    val defaultPersona = personas.firstOrNull { it.defaultSlot == 1 }
    val activePersona = personas.firstOrNull { it.id == selectedPersonaId } ?: defaultPersona

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityIconButton(
                onClick = onNavigateBack,
                contentDescription = stringResource(R.string.common_cd_back),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text(
                text = stringResource(R.string.theater_create_room_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.theater_field_room_title)) },
                placeholder = { Text(stringResource(R.string.theater_field_room_title_placeholder)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            InfinityTextField(
                value = opening,
                onValueChange = { opening = it },
                label = { Text(stringResource(R.string.theater_field_opening)) },
                placeholder = { Text(stringResource(R.string.theater_field_opening_placeholder)) },
                minLines = 2,
                maxLines = 4,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.theater_perspective_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PerspectiveOptionCard(
                        title = stringResource(R.string.theater_badge_director),
                        subtitle = stringResource(R.string.theater_perspective_director_desc),
                        icon = Icons.Rounded.Visibility,
                        selected = perspective == StoryPerspective.DIRECTOR,
                        onClick = {
                            perspective = StoryPerspective.DIRECTOR
                            spoilerLocked = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    PerspectiveOptionCard(
                        title = stringResource(R.string.theater_badge_player),
                        subtitle = stringResource(R.string.theater_perspective_player_desc),
                        icon = Icons.Rounded.VisibilityOff,
                        selected = perspective == StoryPerspective.PLAYER,
                        onClick = { perspective = StoryPerspective.PLAYER },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            AnimatedVisibility(
                visible = perspective == StoryPerspective.PLAYER,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                BettboxListGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.theater_spoiler_lock_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = stringResource(R.string.theater_spoiler_lock_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = spoilerLocked, onCheckedChange = { spoilerLocked = it })
                    }
                }
            }

            // Cast section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.theater_cast_section_count, selectedCast.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfinityButton(
                            text = stringResource(R.string.theater_cast_from_library),
                            onClick = { showLibraryPicker = true },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Group,
                        )
                        InfinityButton(
                            text = stringResource(R.string.theater_cast_from_agent),
                            onClick = { showAgentPicker = true },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.SmartToy,
                        )
                    }
                }
                if (selectedCast.isEmpty()) {
                    Text(
                        text = stringResource(R.string.theater_cast_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.theater_cast_tap_gm_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        selectedCast.forEachIndexed { idx, entry ->
                            val isGm = entry.draft.kind == StoryActorKind.GM
                            InfinityFilterChip(
                                selected = isGm,
                                onClick = {
                                    // Toggle GM role (enforcing max 1 GM)
                                    val nextKind = if (isGm) StoryActorKind.CHARACTER else StoryActorKind.GM
                                    if (nextKind == StoryActorKind.GM) {
                                        for (i in selectedCast.indices) {
                                            if (selectedCast[i].draft.kind == StoryActorKind.GM) {
                                                selectedCast[i] = selectedCast[i].copy(
                                                    draft = selectedCast[i].draft.copy(kind = StoryActorKind.CHARACTER),
                                                )
                                            }
                                        }
                                    }
                                    selectedCast[idx] = entry.copy(draft = entry.draft.copy(kind = nextKind))
                                },
                                leadingIcon = {
                                    TheaterActorAvatar(
                                        name = entry.draft.name,
                                        avatarPath = entry.draft.avatarPath,
                                        avatarColor = entry.draft.avatarColor,
                                        seed = entry.localKey,
                                        isGm = isGm,
                                        size = 18.dp,
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.theater_action_delete),
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { selectedCast.removeAt(idx) },
                                    )
                                },
                                label = {
                                    Text(if (isGm) "${entry.draft.name} (GM)" else entry.draft.name)
                                },
                            )
                        }
                    }
                }
            }

            // Story & Pacing
            InfinitySettingsSection(title = stringResource(R.string.theater_rhythm_section), bottomSpacing = 0.dp) {
                CreateMetaRow(
                    title = stringResource(R.string.theater_player_persona_label),
                    value = activePersona?.name ?: stringResource(R.string.theater_player_persona_default),
                    icon = Icons.Rounded.Person,
                    onClick = { showPersonaPicker = true },
                )
                InfinityGroupDivider()
                CreateMetaRow(
                    title = stringResource(R.string.theater_bound_lorebooks_label),
                    value = if (selectedLorebookIds.isEmpty()) {
                        stringResource(R.string.theater_bound_lorebooks_none)
                    } else {
                        stringResource(R.string.theater_bound_lorebooks_count, selectedLorebookIds.size)
                    },
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    onClick = { showLorebookPicker = true },
                )
                InfinityGroupDivider()
                val theaterDefaultDisplay = theaterDefaults.chatModelId?.takeIf(String::isNotBlank)
                    ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
                val followTheaterLabel = if (theaterDefaultDisplay != null) {
                    stringResource(R.string.theater_follow_theater_chat_model_named, theaterDefaultDisplay)
                } else {
                    stringResource(R.string.theater_follow_theater_chat_model)
                }
                val roomModelLabel = selectedRoomModelId?.takeIf(String::isNotBlank)
                    ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
                    ?: followTheaterLabel
                CreateMetaRow(
                    title = stringResource(R.string.theater_room_chat_model),
                    value = roomModelLabel,
                    icon = Icons.Rounded.SmartToy,
                    onClick = { showRoomModelPicker = true },
                )
                InfinityGroupDivider()
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.theater_scheduling_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    val availableModes = buildList {
                        add(StoryScheduling.MANUAL)
                        add(StoryScheduling.ROUND_ROBIN)
                        add(StoryScheduling.NATURAL)
                        if (hasGm) add(StoryScheduling.GM_LED)
                    }
                    InfinitySegmentedControl(
                        segments = availableModes.map { InfinitySegment(it, stringResource(schedulingShortLabelRes(it.name))) },
                        selected = scheduling,
                        onSelect = { scheduling = it },
                        fillWidth = true,
                        compact = true,
                    )
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.theater_max_auto_replies_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    InfinityInlineStepper(
                        title = stringResource(R.string.theater_max_auto_replies_label),
                        value = maxAutoReplies.toString(),
                        onDecrease = { if (maxAutoReplies > 1) maxAutoReplies-- },
                        onIncrease = { if (maxAutoReplies < 8) maxAutoReplies++ },
                        canDecrease = maxAutoReplies > 1,
                        canIncrease = maxAutoReplies < 8,
                    )
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.theater_allow_backstage_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.theater_allow_backstage_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = allowBackstage, onCheckedChange = { allowBackstage = it })
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.theater_allow_self_state_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.theater_allow_self_state_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = allowSelfState, onCheckedChange = { allowSelfState = it })
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            InfinityButton(
                text = stringResource(R.string.theater_start_show),
                onClick = {
                    if (creating) return@InfinityButton
                    creating = true
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                app.storyRoomManager.createRoom(
                                    StoryRoomDraft(
                                        title = title.trim(),
                                        participants = selectedCast.map { it.draft },
                                        playerPersonaId = selectedPersonaId,
                                        lorebookIds = selectedLorebookIds.toList(),
                                        perspective = perspective,
                                        spoilerLocked = perspective == StoryPerspective.PLAYER && spoilerLocked,
                                        scheduling = scheduling,
                                        maxAutoReplies = maxAutoReplies,
                                        allowBackstageActions = allowBackstage,
                                        allowSelfStateWrite = allowSelfState,
                                        opening = opening.trim().takeIf(String::isNotBlank),
                                        modelId = selectedRoomModelId,
                                    ),
                                )
                            }
                        }.onSuccess { room ->
                            creating = false
                            onRoomCreated(room.sessionId)
                        }.onFailure { err ->
                            creating = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                        }
                    }
                },
                enabled = title.isNotBlank() && selectedCast.isNotEmpty() && !creating,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                icon = Icons.Rounded.TheaterComedy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // Character Library Picker Sheet
    InfinityBottomSheet(
        show = showLibraryPicker,
        onDismiss = { showLibraryPicker = false },
        title = stringResource(R.string.theater_cast_from_library),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (characters.isEmpty()) {
                Text(
                    text = stringResource(R.string.theater_empty_characters_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            characters.forEach { card ->
                val alreadyAdded = selectedCast.any { it.draft.characterCardId == card.id }
                InfinityButton(
                    text = card.name,
                    icon = if (alreadyAdded) Icons.Rounded.Check else null,
                    onClick = {
                        if (selectedCast.size >= 12) return@InfinityButton
                        scope.launch {
                            val draft = withContext(Dispatchers.IO) {
                                app.storyCatalogRepository.buildCharacterParticipantSnapshot(card.id)
                            }
                            selectedCast += SelectedCastEntry("card-${card.id}-${selectedCast.size}", draft)
                        }
                        showLibraryPicker = false
                    },
                    variant = if (alreadyAdded) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    // Guest Agent Picker Sheet
    InfinityBottomSheet(
        show = showAgentPicker,
        onDismiss = { showAgentPicker = false },
        title = stringResource(R.string.theater_cast_from_agent),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            dailyAgents.forEach { agent ->
                InfinityButton(
                    text = agent.name,
                    onClick = {
                        if (selectedCast.size >= 12) return@InfinityButton
                        scope.launch {
                            val draft = withContext(Dispatchers.IO) {
                                app.storyCatalogRepository.buildGuestParticipantSnapshot(agent)
                            }
                            selectedCast += SelectedCastEntry("agent-${agent.id}-${selectedCast.size}", draft)
                        }
                        showAgentPicker = false
                    },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    // Persona Picker Sheet
    InfinityBottomSheet(
        show = showPersonaPicker,
        onDismiss = { showPersonaPicker = false },
        title = stringResource(R.string.theater_player_persona_label),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityButton(
                text = stringResource(R.string.theater_player_persona_default),
                onClick = {
                    selectedPersonaId = null
                    showPersonaPicker = false
                },
                variant = if (selectedPersonaId == null) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.fillMaxWidth(),
            )
            personas.forEach { persona ->
                InfinityButton(
                    text = persona.name,
                    onClick = {
                        selectedPersonaId = persona.id
                        showPersonaPicker = false
                    },
                    variant = if (selectedPersonaId == persona.id) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    // Lorebook Multi-Picker Sheet
    InfinityBottomSheet(
        show = showLorebookPicker,
        onDismiss = { showLorebookPicker = false },
        title = stringResource(R.string.theater_bound_lorebooks_label),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (lorebooks.isEmpty()) {
                Text(
                    text = stringResource(R.string.theater_empty_lorebooks_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            lorebooks.forEach { book ->
                val picked = book.id in selectedLorebookIds
                InfinityButton(
                    text = book.name,
                    onClick = {
                        selectedLorebookIds = if (picked) selectedLorebookIds - book.id else selectedLorebookIds + book.id
                    },
                    variant = if (picked) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = if (picked) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.MenuBook,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    val theaterDefaultChatName = theaterDefaults.chatModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    TheaterModelPickerSheet(
        show = showRoomModelPicker,
        title = stringResource(R.string.theater_room_chat_model),
        defaultLabel = if (theaterDefaultChatName != null) {
            stringResource(R.string.theater_follow_theater_chat_model_named, theaterDefaultChatName)
        } else {
            stringResource(R.string.theater_follow_theater_chat_model)
        },
        selectedModelId = selectedRoomModelId,
        models = chatModels,
        onSelect = { selectedRoomModelId = it },
        onDismiss = { showRoomModelPicker = false },
    )
}

@Composable
private fun PerspectiveOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.clickable(role = Role.RadioButton, onClick = onClick),
        shape = InfinityShapeTokens.Large,
        color = if (selected) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.25.dp else 0.75.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun CreateMetaRow(
    title: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}
