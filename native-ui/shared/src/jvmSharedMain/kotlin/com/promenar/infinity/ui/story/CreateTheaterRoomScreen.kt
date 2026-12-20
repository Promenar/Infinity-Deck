package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.chat.rememberMergedProviderModels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.story.catalog.StoryActorKind
import com.promenar.infinity.data.story.catalog.StoryInlinePlayerDraft
import com.promenar.infinity.data.story.catalog.StoryNarrativeStyle
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryParticipationMode
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.avatar_editor_replace_failed
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_cd_back
import com.promenar.infinity.resources.theater_action_close
import com.promenar.infinity.resources.theater_allow_backstage_desc
import com.promenar.infinity.resources.theater_allow_backstage_title
import com.promenar.infinity.resources.theater_allow_self_state_desc
import com.promenar.infinity.resources.theater_allow_self_state_title
import com.promenar.infinity.resources.theater_badge_director
import com.promenar.infinity.resources.theater_badge_gm
import com.promenar.infinity.resources.theater_badge_player
import com.promenar.infinity.resources.theater_narrative_style_novel
import com.promenar.infinity.resources.theater_narrative_style_novel_desc
import com.promenar.infinity.resources.theater_narrative_style_rpg
import com.promenar.infinity.resources.theater_narrative_style_rpg_desc
import com.promenar.infinity.resources.theater_narrative_style_title
import com.promenar.infinity.resources.theater_participation_director
import com.promenar.infinity.resources.theater_participation_mode_label
import com.promenar.infinity.resources.theater_participation_roleplay
import com.promenar.infinity.resources.theater_bound_lorebooks_count
import com.promenar.infinity.resources.theater_bound_lorebooks_label
import com.promenar.infinity.resources.theater_bound_lorebooks_none
import com.promenar.infinity.resources.theater_cast_empty_hint
import com.promenar.infinity.resources.theater_cast_from_library
import com.promenar.infinity.resources.theater_cast_section_count
import com.promenar.infinity.resources.theater_create_cast_badge_inline
import com.promenar.infinity.resources.theater_create_cast_edit_cd
import com.promenar.infinity.resources.theater_create_cast_import_agent
import com.promenar.infinity.resources.theater_create_cast_library_short
import com.promenar.infinity.resources.theater_create_cast_new_character
import com.promenar.infinity.resources.theater_create_cast_remove_cd
import com.promenar.infinity.resources.theater_create_host_desc
import com.promenar.infinity.resources.theater_create_host_title
import com.promenar.infinity.resources.theater_create_player_desc_label
import com.promenar.infinity.resources.theater_create_player_desc_placeholder
import com.promenar.infinity.resources.theater_create_player_fill_from_library
import com.promenar.infinity.resources.theater_create_player_name_label
import com.promenar.infinity.resources.theater_create_player_name_placeholder
import com.promenar.infinity.resources.theater_create_player_save_library
import com.promenar.infinity.resources.theater_create_player_section
import com.promenar.infinity.resources.theater_create_quick_char_confirm_add
import com.promenar.infinity.resources.theater_create_quick_char_confirm_save
import com.promenar.infinity.resources.theater_create_quick_char_pick_avatar
import com.promenar.infinity.resources.theater_create_quick_char_pick_portrait
import com.promenar.infinity.resources.theater_create_quick_char_save_library
import com.promenar.infinity.resources.theater_create_quick_char_title_edit
import com.promenar.infinity.resources.theater_create_quick_char_title_new
import com.promenar.infinity.resources.theater_create_room_title
import com.promenar.infinity.resources.theater_empty_characters_desc
import com.promenar.infinity.resources.theater_empty_lorebooks_desc
import com.promenar.infinity.resources.theater_field_description
import com.promenar.infinity.resources.theater_field_name
import com.promenar.infinity.resources.theater_field_opening
import com.promenar.infinity.resources.theater_field_opening_placeholder
import com.promenar.infinity.resources.theater_field_room_title
import com.promenar.infinity.resources.theater_field_room_title_placeholder
import com.promenar.infinity.resources.theater_follow_theater_chat_model
import com.promenar.infinity.resources.theater_host_display_name
import com.promenar.infinity.resources.theater_lorebook_meta
import com.promenar.infinity.resources.theater_max_auto_replies_label
import com.promenar.infinity.resources.theater_perspective_director_desc
import com.promenar.infinity.resources.theater_perspective_label
import com.promenar.infinity.resources.theater_perspective_player_desc
import com.promenar.infinity.resources.theater_portrait_avatar_clear
import com.promenar.infinity.resources.theater_portrait_section_title
import com.promenar.infinity.resources.theater_rhythm_section
import com.promenar.infinity.resources.theater_room_chat_model
import com.promenar.infinity.resources.theater_scheduling_label
import com.promenar.infinity.resources.theater_spoiler_lock_desc
import com.promenar.infinity.resources.theater_spoiler_lock_title
import com.promenar.infinity.resources.theater_start_show
import org.jetbrains.compose.resources.stringResource

private data class SelectedCastEntry(
    val localKey: String,
    val draft: StoryParticipantDraft,
    val inlineCreated: Boolean = false,
)

@Composable
internal fun CreateTheaterRoomScreen(
    onNavigateBack: () -> Unit,
    onRoomCreated: (String) -> Unit,
    embeddedInWidePane: Boolean = false,
) {
    val host = rememberPlatformTheaterHost()
    val readCroppedAvatar = rememberTheaterCroppedAvatarReader()
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val avatarReplaceFailedMsg = stringResource(Res.string.avatar_editor_replace_failed)

    val characters by host.catalog.observeCharacters().collectAsState(initial = emptyList())
    val personas by host.catalog.observePersonas().collectAsState(initial = emptyList())
    val lorebooks by host.catalog.observeLorebooks().collectAsState(initial = emptyList())
    val theaterDefaults by host.defaultModelStore.state.collectAsState()
    val persistedProviderModels by host.providerManager.providerModels.collectAsState()
    val providerModels = rememberMergedProviderModels(persistedProviderModels)
    val chatModels = remember(providerModels) { providerModels.theaterChatModels() }
    var dailyAgents by remember { mutableStateOf<List<AgentEntity>>(emptyList()) }

    LaunchedEffect(Unit) {
        dailyAgents = withContext(Dispatchers.IO) { runCatching { host.loadAgents() }.getOrDefault(emptyList()) }
    }

    var title by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("") }
    var participationMode by remember { mutableStateOf(StoryParticipationMode.ROLEPLAY) }
    var narrativeStyle by remember { mutableStateOf(StoryNarrativeStyle.RPG_DIALOGUE) }
    var narrativeStyleMenuOpen by remember { mutableStateOf(false) }
    var perspective by remember { mutableStateOf(StoryPerspective.PLAYER) }
    var spoilerLocked by remember { mutableStateOf(false) }

    // 本局玩家身份：默认直接手写，也支持从人设库填充并可继续修改
    var playerName by remember { mutableStateOf("") }
    var playerDescription by remember { mutableStateOf("") }
    var playerSecretNotes by remember { mutableStateOf("") }
    var playerAvatarPath by remember { mutableStateOf<String?>(null) }
    var savePlayerToLibrary by remember { mutableStateOf(false) }
    var prefilledDefaultPersona by remember { mutableStateOf(false) }

    LaunchedEffect(personas) {
        if (!prefilledDefaultPersona && playerName.isBlank() && playerDescription.isBlank()) {
            val defaultPersona = personas.firstOrNull { it.defaultSlot == 1 }
            if (defaultPersona != null) {
                playerName = defaultPersona.name
                playerDescription = defaultPersona.description
                playerSecretNotes = defaultPersona.secretNotes
                playerAvatarPath = defaultPersona.avatarPath
                prefilledDefaultPersona = true
            }
        }
    }

    val selectedCast = remember { mutableStateListOf<SelectedCastEntry>() }
    val stagedPortraits = remember { mutableStateListOf<StoryPortraitAsset>() }
    var enableHost by remember { mutableStateOf(true) }
    var selectedLorebookIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedRoomModelId by remember { mutableStateOf<String?>(null) }
    var scheduling by remember { mutableStateOf(StoryScheduling.GM_LED) }
    var maxAutoReplies by remember { mutableIntStateOf(3) }
    var allowBackstage by remember { mutableStateOf(false) }
    var allowSelfState by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }

    var showLibraryPicker by remember { mutableStateOf(false) }
    var showAgentPicker by remember { mutableStateOf(false) }
    var showPersonaPicker by remember { mutableStateOf(false) }
    var showLorebookPicker by remember { mutableStateOf(false) }
    var showRoomModelPicker by remember { mutableStateOf(false) }

    // 建房内快速新建/编辑角色弹窗状态
    var showQuickCharSheet by remember { mutableStateOf(false) }
    var editingCastIndex by remember { mutableStateOf<Int?>(null) }
    var quickCharName by remember { mutableStateOf("") }
    var quickCharDescription by remember { mutableStateOf("") }
    var quickCharAvatarPath by remember { mutableStateOf<String?>(null) }
    var quickCharPortrait by remember { mutableStateOf<StoryPortraitAsset?>(null) }
    var quickCharSaveToLibrary by remember { mutableStateOf(false) }
    var quickCharCanSaveToLibrary by remember { mutableStateOf(true) }

    val quickCharAvatarLauncher = rememberAvatarCropLauncher(
        onCropped = { croppedUri ->
            scope.launch {
                runCatching {
                    val bytes = readCroppedAvatar(croppedUri)
                    withContext(Dispatchers.IO) { host.avatarFiles.saveImage(bytes) }
                }.onSuccess { savedPath ->
                    quickCharAvatarPath = savedPath
                }.onFailure { err ->
                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                }
            }
        },
        onFailure = {
            notice?.show(InfinityNoticeSeverity.ERROR, avatarReplaceFailedMsg)
        },
    )

    val quickCharPortraitLauncher = rememberTheaterPortraitCropLauncher(
        onImported = { imported ->
            stagedPortraits += imported
            quickCharPortrait = imported
        },
        onError = { err ->
            notice?.show(InfinityNoticeSeverity.ERROR, err)
        },
    )

    val openNewQuickCharacter: () -> Unit = {
        editingCastIndex = null
        quickCharName = ""
        quickCharDescription = ""
        quickCharAvatarPath = null
        quickCharPortrait = null
        quickCharSaveToLibrary = false
        quickCharCanSaveToLibrary = true
        showQuickCharSheet = true
    }

    val openEditCastEntry: (Int) -> Unit = { index ->
        val entry = selectedCast[index]
        editingCastIndex = index
        quickCharName = entry.draft.name
        quickCharDescription = entry.draft.description.ifBlank { entry.draft.personality }
        quickCharAvatarPath = entry.draft.avatarPath
        quickCharPortrait = entry.draft.portraitManifest?.default
        quickCharSaveToLibrary = entry.draft.saveToLibrary
        quickCharCanSaveToLibrary = entry.draft.characterCardId == null
        showQuickCharSheet = true
    }

    val discardStagedAndBack: () -> Unit = {
        val toClean = stagedPortraits.toList()
        stagedPortraits.clear()
        if (toClean.isNotEmpty()) {
            scope.launch {
                toClean.forEach { runCatching { host.catalog.discardUnreferencedPortrait(it) } }
            }
        }
        onNavigateBack()
    }

    val hasGm = enableHost
    LaunchedEffect(hasGm) {
        if (!hasGm && scheduling == StoryScheduling.GM_LED) {
            scheduling = StoryScheduling.NATURAL
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = if (embeddedInWidePane) 16.dp else 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!embeddedInWidePane) {
                InfinityIconButton(
                    onClick = discardStagedAndBack,
                    contentDescription = stringResource(Res.string.common_cd_back),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
            }
            InfinityHeaderTitle(
                text = stringResource(Res.string.theater_create_room_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (embeddedInWidePane) {
                InfinityIconButton(
                    onClick = discardStagedAndBack,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(Res.string.theater_action_close),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (embeddedInWidePane) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .then(if (embeddedInWidePane) Modifier.fillMaxWidth() else Modifier.widthIn(max = 640.dp).fillMaxWidth())
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = if (embeddedInWidePane) 12.dp else 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfinityTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(Res.string.theater_field_room_title)) },
                    placeholder = { Text(stringResource(Res.string.theater_field_room_title_placeholder)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 参与模式：扮演模式（含主角化身）vs 导演模式（纯群像、单一全局导演视角）
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(Res.string.theater_participation_mode_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment(
                                value = StoryParticipationMode.ROLEPLAY,
                                label = stringResource(Res.string.theater_participation_roleplay),
                                leading = {
                                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                            ),
                            InfinitySegment(
                                value = StoryParticipationMode.DIRECTOR,
                                label = stringResource(Res.string.theater_participation_director),
                                leading = {
                                    Icon(Icons.Rounded.MovieFilter, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                            ),
                        ),
                        selected = participationMode,
                        onSelect = { nextMode ->
                            if (nextMode != participationMode) {
                                participationMode = nextMode
                                if (nextMode == StoryParticipationMode.DIRECTOR) {
                                    perspective = StoryPerspective.DIRECTOR
                                    spoilerLocked = false
                                    narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE
                                    if (enableHost) scheduling = StoryScheduling.GM_LED
                                    if (maxAutoReplies == 3) maxAutoReplies = 5
                                } else {
                                    narrativeStyle = StoryNarrativeStyle.RPG_DIALOGUE
                                    if (maxAutoReplies == 5) maxAutoReplies = 3
                                }
                            }
                        },
                        fillWidth = true,
                        compact = true,
                    )
                }

                // 本局玩家身份卡片：仅扮演模式展示，导演模式无主角化身
                AnimatedVisibility(
                    visible = participationMode == StoryParticipationMode.ROLEPLAY,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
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
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = stringResource(Res.string.theater_create_player_section),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                )
                            }
                            if (personas.isNotEmpty()) {
                                InfinityButton(
                                    text = stringResource(Res.string.theater_create_player_fill_from_library),
                                    onClick = { showPersonaPicker = true },
                                    variant = InfinityButtonVariant.Subtle,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Group,
                                )
                            }
                        }
                        InfinityTextField(
                            value = playerName,
                            onValueChange = { playerName = it },
                            label = { Text(stringResource(Res.string.theater_create_player_name_label)) },
                            placeholder = { Text(stringResource(Res.string.theater_create_player_name_placeholder)) },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = playerDescription,
                            onValueChange = { playerDescription = it },
                            label = { Text(stringResource(Res.string.theater_create_player_desc_label)) },
                            placeholder = { Text(stringResource(Res.string.theater_create_player_desc_placeholder)) },
                            minLines = 2,
                            maxLines = 4,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(Res.string.theater_create_player_save_library),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Switch(
                                checked = savePlayerToLibrary,
                                onCheckedChange = { savePlayerToLibrary = it },
                                enabled = playerName.isNotBlank(),
                            )
                        }
                    }
                    }
                }

                // 戏外主持人独立开关卡片（无角色人设，不与剧中“系统/GM”重叠）
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(
                        0.75.dp,
                        if (enableHost) scheme.primary.copy(alpha = 0.35f) else scheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TheaterActorAvatar(
                            name = stringResource(Res.string.theater_host_display_name),
                            isGm = true,
                            size = 34.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.theater_create_host_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = stringResource(Res.string.theater_create_host_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        InfinitySwitch(
                            checked = enableHost,
                            onCheckedChange = { enableHost = it },
                        )
                    }
                }

                // 演员阵容：主入口为「新建角色」，旁列「角色库」与「导入智能体」
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(Res.string.theater_cast_section_count, selectedCast.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityButton(
                            text = stringResource(Res.string.theater_create_cast_new_character),
                            onClick = {
                                if (selectedCast.size < 12) openNewQuickCharacter()
                            },
                            enabled = selectedCast.size < 12,
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.PersonAdd,
                            modifier = Modifier.weight(1.05f),
                        )
                        InfinityButton(
                            text = stringResource(Res.string.theater_create_cast_library_short),
                            onClick = { showLibraryPicker = true },
                            enabled = selectedCast.size < 12,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Group,
                            modifier = Modifier.weight(0.9f),
                        )
                        InfinityButton(
                            text = stringResource(Res.string.theater_create_cast_import_agent),
                            onClick = { showAgentPicker = true },
                            enabled = selectedCast.size < 12,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.SmartToy,
                            modifier = Modifier.weight(1.1f),
                        )
                    }
                    if (selectedCast.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.theater_cast_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    } else {
                        // 演员列表行无论是否填写简介均按 64dp 双行高对齐（大字号同步随动）。
                        val typography = MaterialTheme.typography
                        val castRowMinHeight = with(LocalDensity.current) {
                            maxOf(
                                InfinitySpacing.RowTwoLineHeight,
                                16.dp +
                                    typography.titleSmall.lineHeight.toDp() +
                                    2.dp +
                                    typography.bodySmall.lineHeight.toDp(),
                            )
                        }
                        BettboxListGroup {
                            selectedCast.forEachIndexed { idx, entry ->
                                if (idx > 0) InfinityGroupDivider()
                                val isGm = entry.draft.kind == StoryActorKind.GM
                                val summary = entry.draft.description.ifBlank { entry.draft.personality }
                                    .lineSequence().firstOrNull().orEmpty()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = castRowMinHeight)
                                        .clickable(role = Role.Button) { openEditCastEntry(idx) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TheaterActorAvatar(
                                        name = entry.draft.name,
                                        avatarPath = entry.draft.avatarPath,
                                        avatarColor = entry.draft.avatarColor,
                                        seed = entry.localKey,
                                        isGm = isGm,
                                        size = 34.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            InfinityScrollingLine(modifier = Modifier.weight(1f, fill = false)) {
                                                Text(
                                                    text = entry.draft.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                            if (isGm) {
                                                TheaterTagBadge(text = stringResource(Res.string.theater_badge_gm), accent = scheme.primary)
                                            } else if (entry.inlineCreated) {
                                                TheaterTagBadge(
                                                    text = stringResource(Res.string.theater_create_cast_badge_inline),
                                                    accent = domain.info,
                                                )
                                            }
                                        }
                                        if (summary.isNotBlank()) {
                                            InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    text = summary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = scheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        InfinityIconButton(
                                            onClick = { openEditCastEntry(idx) },
                                            size = InfinityIconButtonSize.Compact,
                                            contentDescription = stringResource(Res.string.theater_create_cast_edit_cd),
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        InfinityIconButton(
                                            onClick = { selectedCast.removeAt(idx) },
                                            size = InfinityIconButtonSize.Compact,
                                            contentDescription = stringResource(Res.string.theater_create_cast_remove_cd),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 信息视角：仅扮演模式展示（导演模式固定全局导演视角，不提供视角切换或防剧透锁）
                AnimatedVisibility(
                    visible = participationMode == StoryParticipationMode.ROLEPLAY,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(Res.string.theater_perspective_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            InfinitySegmentedControl(
                                segments = listOf(
                                    InfinitySegment(
                                        value = StoryPerspective.PLAYER,
                                        label = stringResource(Res.string.theater_badge_player),
                                        leading = {
                                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(15.dp))
                                        },
                                    ),
                                    InfinitySegment(
                                        value = StoryPerspective.DIRECTOR,
                                        label = stringResource(Res.string.theater_badge_director),
                                        leading = {
                                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                                        },
                                    ),
                                ),
                                selected = perspective,
                                onSelect = { next ->
                                    perspective = next
                                    if (next == StoryPerspective.DIRECTOR) spoilerLocked = false
                                },
                                fillWidth = true,
                                compact = true,
                            )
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
                                            text = stringResource(Res.string.theater_spoiler_lock_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = stringResource(Res.string.theater_spoiler_lock_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    InfinitySwitch(checked = spoilerLocked, onCheckedChange = { spoilerLocked = it })
                                }
                            }
                        }
                    }
                }

                InfinityTextField(
                    value = opening,
                    onValueChange = { opening = it },
                    label = { Text(stringResource(Res.string.theater_field_opening)) },
                    placeholder = { Text(stringResource(Res.string.theater_field_opening_placeholder)) },
                    minLines = 2,
                    maxLines = 4,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Story & Pacing
                InfinitySettingsSection(title = stringResource(Res.string.theater_rhythm_section), bottomSpacing = 0.dp) {
                    Box {
                        val styleLabel = stringResource(
                            if (narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE) Res.string.theater_narrative_style_novel
                            else Res.string.theater_narrative_style_rpg,
                        )
                        val styleDesc = stringResource(
                            if (narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE) Res.string.theater_narrative_style_novel_desc
                            else Res.string.theater_narrative_style_rpg_desc,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { narrativeStyleMenuOpen = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(Res.string.theater_narrative_style_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = styleDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = styleLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Icon(
                                    Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        InfinityDropdownMenu(
                            expanded = narrativeStyleMenuOpen,
                            onDismissRequest = { narrativeStyleMenuOpen = false },
                            alignToAnchorEnd = true,
                            minWidth = 204.dp,
                        ) {
                            InfinityMenuItem(
                                text = { Text(stringResource(Res.string.theater_narrative_style_rpg)) },
                                leadingIcon = { Icon(Icons.Rounded.TheaterComedy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                selected = narrativeStyle == StoryNarrativeStyle.RPG_DIALOGUE,
                                onClick = {
                                    narrativeStyle = StoryNarrativeStyle.RPG_DIALOGUE
                                    narrativeStyleMenuOpen = false
                                },
                            )
                            InfinityMenuItem(
                                text = { Text(stringResource(Res.string.theater_narrative_style_novel)) },
                                leadingIcon = { Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                selected = narrativeStyle == StoryNarrativeStyle.NOVEL_ENSEMBLE,
                                onClick = {
                                    narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE
                                    narrativeStyleMenuOpen = false
                                },
                            )
                        }
                    }
                    InfinityGroupDivider()
                    TheaterSelectRow(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        title = stringResource(Res.string.theater_bound_lorebooks_label),
                        value = if (selectedLorebookIds.isEmpty()) {
                            stringResource(Res.string.theater_bound_lorebooks_none)
                        } else {
                            stringResource(Res.string.theater_bound_lorebooks_count, selectedLorebookIds.size)
                        },
                        onClick = { showLorebookPicker = true },
                    )
                    InfinityGroupDivider()
                    val theaterDefaultDisplay = theaterDefaults.chatModelId?.takeIf(String::isNotBlank)
                        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
                    val followTheaterLabel = formatTheaterModelFollowLabel(
                        prefix = stringResource(Res.string.theater_follow_theater_chat_model),
                        effectiveModelName = theaterDefaultDisplay,
                    )
                    val roomModelLabel = selectedRoomModelId?.takeIf(String::isNotBlank)
                        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
                        ?: followTheaterLabel
                    TheaterSelectRow(
                        icon = Icons.Rounded.SmartToy,
                        title = stringResource(Res.string.theater_room_chat_model),
                        value = roomModelLabel,
                        onClick = { showRoomModelPicker = true },
                    )
                    InfinityGroupDivider()
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.theater_scheduling_label),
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
                    val pacingRowMinHeight = createTheaterTwoLineRowMinHeight()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = pacingRowMinHeight)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InfinityScrollingLine(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.theater_max_auto_replies_label),
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        InfinityInlineStepper(
                            title = stringResource(Res.string.theater_max_auto_replies_label),
                            value = maxAutoReplies.toString(),
                            onDecrease = { if (maxAutoReplies > 1) maxAutoReplies-- },
                            onIncrease = { if (maxAutoReplies < 8) maxAutoReplies++ },
                            canDecrease = maxAutoReplies > 1,
                            canIncrease = maxAutoReplies < 8,
                        )
                    }
                    InfinityGroupDivider()
                    CreateTheaterConfigSwitchRow(
                        title = stringResource(Res.string.theater_allow_backstage_title),
                        subtitle = stringResource(Res.string.theater_allow_backstage_desc),
                        checked = allowBackstage,
                        onCheckedChange = { allowBackstage = it },
                        minHeight = pacingRowMinHeight,
                    )
                    InfinityGroupDivider()
                    CreateTheaterConfigSwitchRow(
                        title = stringResource(Res.string.theater_allow_self_state_title),
                        subtitle = stringResource(Res.string.theater_allow_self_state_desc),
                        checked = allowSelfState,
                        onCheckedChange = { allowSelfState = it },
                        minHeight = pacingRowMinHeight,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        if (embeddedInWidePane) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfinityButton(
                text = stringResource(Res.string.theater_start_show),
                onClick = {
                    if (creating) return@InfinityButton
                    creating = true
                    scope.launch {
                        runCatching {
                            val isDirectorMode = participationMode == StoryParticipationMode.DIRECTOR
                            val inlinePlayer = if (isDirectorMode) null else playerName.trim().takeIf(String::isNotBlank)?.let { cleanName ->
                                StoryInlinePlayerDraft(
                                    name = cleanName,
                                    description = playerDescription.trim(),
                                    secretNotes = playerSecretNotes.trim(),
                                    avatarPath = playerAvatarPath,
                                    saveToLibrary = savePlayerToLibrary,
                                )
                            }
                            val participants = buildList {
                                if (enableHost) {
                                    add(StoryParticipantDraft.host())
                                }
                                addAll(selectedCast.map { it.draft })
                            }
                            withContext(Dispatchers.IO) {
                                host.roomManager.createRoom(
                                    StoryRoomDraft(
                                        title = title.trim(),
                                        participants = participants,
                                        playerPersonaId = null,
                                        lorebookIds = selectedLorebookIds.toList(),
                                        perspective = if (isDirectorMode) StoryPerspective.DIRECTOR else perspective,
                                        spoilerLocked = !isDirectorMode && perspective == StoryPerspective.PLAYER && spoilerLocked,
                                        scheduling = scheduling,
                                        maxAutoReplies = maxAutoReplies,
                                        allowBackstageActions = allowBackstage,
                                        allowSelfStateWrite = allowSelfState,
                                        opening = opening.trim().takeIf(String::isNotBlank),
                                        modelId = selectedRoomModelId,
                                        inlinePlayerPersona = inlinePlayer,
                                        roomConfig = StoryRoomConfig(
                                            participationMode = participationMode,
                                            narrativeStyle = narrativeStyle,
                                        ),
                                    ),
                                )
                            }
                        }.onSuccess { room ->
                            stagedPortraits.clear()
                            creating = false
                            onRoomCreated(room.sessionId)
                        }.onFailure { err ->
                            creating = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                        }
                    }
                },
                enabled = title.isNotBlank() && (enableHost || selectedCast.isNotEmpty()) && !creating,
                variant = InfinityButtonVariant.Primary,
                size = if (embeddedInWidePane) InfinityButtonSize.Compact else InfinityButtonSize.Large,
                icon = Icons.Rounded.TheaterComedy,
                modifier = if (embeddedInWidePane) Modifier.fillMaxWidth() else Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            )
        }
    }

    // 建房内快速新建/编辑本局角色浮层（内屏 520dp 居中卡片，外屏底部面板）
    TheaterCompactOptionSheet(
        show = showQuickCharSheet,
        onDismiss = { showQuickCharSheet = false },
        title = stringResource(
            if (editingCastIndex == null) Res.string.theater_create_quick_char_title_new
            else Res.string.theater_create_quick_char_title_edit,
        ),
        centeredMaxWidth = 520.dp,
        dragGesturesEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val portraitShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(102.dp)
                        .clip(portraitShape)
                        .background(scheme.surfaceContainer)
                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), portraitShape)
                        .clickable(role = Role.Button) { quickCharPortraitLauncher.launch() },
                    contentAlignment = Alignment.Center,
                ) {
                    val asset = quickCharPortrait
                    if (asset != null) {
                        TheaterPortraitMediaSurface(
                            asset = asset,
                            contentDescription = quickCharName.ifBlank { stringResource(Res.string.theater_portrait_section_title) },
                            playMotion = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Portrait,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TheaterActorAvatar(
                        name = quickCharName.ifBlank { "?" },
                        avatarPath = quickCharAvatarPath,
                        seed = quickCharName.ifBlank { "new" },
                        isGm = false,
                        size = 36.dp,
                    )
                    InfinityButton(
                        text = stringResource(Res.string.theater_create_quick_char_pick_avatar),
                        onClick = { quickCharAvatarLauncher.launch() },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Image,
                    )
                    if (quickCharAvatarPath != null) {
                        InfinityIconButton(
                            onClick = { quickCharAvatarPath = null },
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(Res.string.theater_portrait_avatar_clear),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                    InfinityButton(
                        text = stringResource(Res.string.theater_create_quick_char_pick_portrait),
                        onClick = { quickCharPortraitLauncher.launch() },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Portrait,
                    )
                }
            }

            InfinityTextField(
                value = quickCharName,
                onValueChange = { quickCharName = it },
                label = { Text(stringResource(Res.string.theater_field_name)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = quickCharDescription,
                onValueChange = { quickCharDescription = it },
                label = { Text(stringResource(Res.string.theater_field_description)) },
                minLines = 3,
                maxLines = 5,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (quickCharCanSaveToLibrary) {
                BettboxListGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InfinityScrollingLine(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.theater_create_quick_char_save_library),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        InfinitySwitch(checked = quickCharSaveToLibrary, onCheckedChange = { quickCharSaveToLibrary = it })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = { showQuickCharSheet = false },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(0.75f),
                )
                InfinityButton(
                    text = stringResource(
                        if (editingCastIndex == null) Res.string.theater_create_quick_char_confirm_add
                        else Res.string.theater_create_quick_char_confirm_save,
                    ),
                    onClick = {
                        val trimmedName = quickCharName.trim()
                        if (trimmedName.isBlank()) return@InfinityButton
                        val editIdx = editingCastIndex
                        if (editIdx != null && editIdx in selectedCast.indices) {
                            val existing = selectedCast[editIdx]
                            val nextManifest = quickCharPortrait?.let { p ->
                                (existing.draft.portraitManifest ?: StoryPortraitManifest()).copy(default = p)
                            } ?: existing.draft.portraitManifest
                            selectedCast[editIdx] = existing.copy(
                                draft = existing.draft.copy(
                                    name = trimmedName,
                                    kind = StoryActorKind.CHARACTER,
                                    avatarPath = quickCharAvatarPath,
                                    description = quickCharDescription.trim(),
                                    portraitManifest = nextManifest,
                                    saveToLibrary = quickCharCanSaveToLibrary && quickCharSaveToLibrary,
                                ),
                            )
                        } else {
                            val manifest = quickCharPortrait?.let { StoryPortraitManifest(default = it) }
                            val draft = StoryParticipantDraft(
                                name = trimmedName,
                                kind = StoryActorKind.CHARACTER,
                                avatarPath = quickCharAvatarPath,
                                description = quickCharDescription.trim(),
                                portraitManifest = manifest,
                                saveToLibrary = quickCharSaveToLibrary,
                            )
                            selectedCast += SelectedCastEntry(
                                localKey = "inline-${System.currentTimeMillis()}-${selectedCast.size}",
                                draft = draft,
                                inlineCreated = true,
                            )
                        }
                        showQuickCharSheet = false
                    },
                    enabled = quickCharName.isNotBlank(),
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Check,
                    modifier = Modifier.weight(1.25f),
                )
            }
        }
    }

    // Character Library Picker Sheet
    TheaterCompactOptionSheet(
        show = showLibraryPicker,
        onDismiss = { showLibraryPicker = false },
        title = stringResource(Res.string.theater_cast_from_library),
        centeredMaxWidth = 460.dp,
    ) {
        if (characters.isEmpty()) {
            Text(
                text = stringResource(Res.string.theater_empty_characters_desc),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            BettboxListGroup {
                characters.forEachIndexed { idx, card ->
                    if (idx > 0) InfinityGroupDivider()
                    val alreadyAdded = selectedCast.any { it.draft.characterCardId == card.id }
                    TheaterPickerOptionRow(
                        label = card.name,
                        subtitle = card.descriptionShort.ifBlank { card.description.lineSequence().firstOrNull().orEmpty() }.takeIf(String::isNotBlank),
                        selected = alreadyAdded,
                        leadingIcon = Icons.Rounded.Group,
                        onClick = {
                            if (selectedCast.size >= 12) return@TheaterPickerOptionRow
                            scope.launch {
                                val draft = withContext(Dispatchers.IO) {
                                    host.catalog.buildCharacterParticipantSnapshot(card.id)
                                }
                                selectedCast += SelectedCastEntry("card-${card.id}-${selectedCast.size}", draft)
                            }
                            showLibraryPicker = false
                        },
                    )
                }
            }
        }
    }

    // Import Agent Picker Sheet
    TheaterCompactOptionSheet(
        show = showAgentPicker,
        onDismiss = { showAgentPicker = false },
        title = stringResource(Res.string.theater_create_cast_import_agent),
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            dailyAgents.forEachIndexed { idx, agent ->
                if (idx > 0) InfinityGroupDivider()
                TheaterPickerOptionRow(
                    label = agent.name,
                    subtitle = agent.description.takeIf(String::isNotBlank),
                    leadingIcon = Icons.Rounded.SmartToy,
                    onClick = {
                        if (selectedCast.size >= 12) return@TheaterPickerOptionRow
                        scope.launch {
                            val draft = withContext(Dispatchers.IO) {
                                host.catalog.buildGuestParticipantSnapshot(agent)
                            }
                            selectedCast += SelectedCastEntry("agent-${agent.id}-${selectedCast.size}", draft)
                        }
                        showAgentPicker = false
                    },
                )
            }
        }
    }

    // Fill Player Identity from Library Sheet
    TheaterCompactOptionSheet(
        show = showPersonaPicker,
        onDismiss = { showPersonaPicker = false },
        title = stringResource(Res.string.theater_create_player_fill_from_library),
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            personas.forEachIndexed { idx, persona ->
                if (idx > 0) InfinityGroupDivider()
                TheaterPickerOptionRow(
                    label = persona.name,
                    subtitle = persona.description.takeIf(String::isNotBlank),
                    leadingIcon = Icons.Rounded.Person,
                    onClick = {
                        playerName = persona.name
                        playerDescription = persona.description
                        playerSecretNotes = persona.secretNotes
                        playerAvatarPath = persona.avatarPath
                        savePlayerToLibrary = false
                        showPersonaPicker = false
                    },
                )
            }
        }
    }

    // Lorebook Multi-Picker Sheet
    TheaterCompactOptionSheet(
        show = showLorebookPicker,
        onDismiss = { showLorebookPicker = false },
        title = stringResource(Res.string.theater_bound_lorebooks_label),
        centeredMaxWidth = 460.dp,
    ) {
        if (lorebooks.isEmpty()) {
            Text(
                text = stringResource(Res.string.theater_empty_lorebooks_desc),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            BettboxListGroup {
                lorebooks.forEachIndexed { idx, book ->
                    if (idx > 0) InfinityGroupDivider()
                    val picked = book.id in selectedLorebookIds
                    TheaterPickerOptionRow(
                        label = book.name,
                        subtitle = book.description.ifBlank { stringResource(Res.string.theater_lorebook_meta, book.scanDepth) },
                        selected = picked,
                        leadingIcon = Icons.AutoMirrored.Rounded.MenuBook,
                        onClick = {
                            selectedLorebookIds = if (picked) selectedLorebookIds - book.id else selectedLorebookIds + book.id
                        },
                    )
                }
            }
        }
    }

    val theaterDefaultChatName = theaterDefaults.chatModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
    TheaterModelPickerSheet(
        show = showRoomModelPicker,
        title = stringResource(Res.string.theater_room_chat_model),
        defaultLabel = formatTheaterModelFollowLabel(
            prefix = stringResource(Res.string.theater_follow_theater_chat_model),
            effectiveModelName = theaterDefaultChatName,
        ),
        selectedModelId = selectedRoomModelId,
        models = chatModels,
        onSelect = { selectedRoomModelId = it },
        onDismiss = { showRoomModelPicker = false },
    )
}

/** 建房页双行配置组最小行高：以 64dp 为下限并随字号同步，保证步进器行与开关行严格等高。 */
@Composable
private fun createTheaterTwoLineRowMinHeight(): Dp {
    val typography = MaterialTheme.typography
    return with(LocalDensity.current) {
        maxOf(
            InfinitySpacing.RowTwoLineHeight,
            InfinitySpacing.RowTwoLineVertical * 2 +
                typography.bodyLarge.lineHeight.toDp() +
                InfinitySpacing.RowTwoLineGap +
                typography.bodySmall.lineHeight.toDp(),
        )
    }
}

@Composable
private fun CreateTheaterConfigSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    minHeight: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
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

@Composable
private fun PerspectiveToggleButton(
    title: String,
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
