package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.chat.rememberMergedProviderModels

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.story.catalog.StoryDefaultModels
import com.promenar.infinity.data.story.catalog.StoryOpaquePortraitScenePolicy
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.data.story.catalog.portraitManifest
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.data.story.catalog.StoryParticipationMode
import com.promenar.infinity.data.story.orchestration.StoryRoomOverviewItem
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.LorebookEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.desktop.dragdrop.DesktopTheaterDropPlan
import com.promenar.infinity.desktop.dragdrop.classifyDesktopTheaterDrop
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.navigation.TheaterPaneTarget
import com.promenar.infinity.navigation.parseTheaterPaneTarget
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.DesktopDropOverlay
import com.promenar.infinity.ui.common.DesktopDropOverlayPill
import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.RegisterDesktopDropTarget
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.infinitySecondaryClick
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.rememberInfinityMenuTouch
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.desktop_drop_notice_unsupported
import com.promenar.infinity.resources.desktop_drop_pill_browser_image
import com.promenar.infinity.resources.desktop_drop_pill_regular_images
import com.promenar.infinity.resources.desktop_drop_theater_regular_image_hint
import com.promenar.infinity.resources.desktop_drop_theater_regular_image_notice
import com.promenar.infinity.resources.desktop_drop_theater_regular_image_title
import com.promenar.infinity.resources.desktop_drop_pill_files
import com.promenar.infinity.resources.desktop_drop_pill_images
import com.promenar.infinity.resources.desktop_drop_theater_hub_hint
import com.promenar.infinity.resources.desktop_drop_theater_hub_title
import com.promenar.infinity.resources.theater_action_new_character
import com.promenar.infinity.resources.theater_action_new_lorebook
import com.promenar.infinity.resources.theater_action_new_persona
import com.promenar.infinity.resources.theater_action_new_room
import com.promenar.infinity.resources.theater_action_new_scene
import com.promenar.infinity.resources.theater_badge_default
import com.promenar.infinity.resources.theater_badge_director
import com.promenar.infinity.resources.theater_badge_has_secret
import com.promenar.infinity.resources.theater_badge_locked_short
import com.promenar.infinity.resources.theater_badge_npc
import com.promenar.infinity.resources.theater_badge_player
import com.promenar.infinity.resources.theater_character_no_desc
import com.promenar.infinity.resources.theater_participation_director
import com.promenar.infinity.resources.theater_clone_open_action
import com.promenar.infinity.resources.theater_clone_success_notice
import com.promenar.infinity.resources.theater_empty_characters_desc
import com.promenar.infinity.resources.theater_empty_characters_title
import com.promenar.infinity.resources.theater_empty_lorebooks_desc
import com.promenar.infinity.resources.theater_empty_personas_desc
import com.promenar.infinity.resources.theater_empty_rooms_desc
import com.promenar.infinity.resources.theater_empty_rooms_title
import com.promenar.infinity.resources.theater_filter_all
import com.promenar.infinity.resources.theater_filter_all_stories
import com.promenar.infinity.resources.theater_follow_room_model_plain
import com.promenar.infinity.resources.theater_follow_system_chat_model
import com.promenar.infinity.resources.theater_follow_system_speech_model
import com.promenar.infinity.resources.theater_global_chat_model
import com.promenar.infinity.resources.theater_global_host_model
import com.promenar.infinity.resources.theater_global_models_section
import com.promenar.infinity.resources.theater_global_portrait_mode
import com.promenar.infinity.resources.theater_global_speech_model
import com.promenar.infinity.resources.theater_hub_generating_badge
import com.promenar.infinity.resources.theater_hub_generating_generic
import com.promenar.infinity.resources.theater_import_confirm
import com.promenar.infinity.resources.theater_import_embed_lore_desc
import com.promenar.infinity.resources.theater_import_embed_lore_title
import com.promenar.infinity.resources.theater_import_failed
import com.promenar.infinity.resources.theater_import_greetings_summary
import com.promenar.infinity.resources.theater_import_preview_title
import com.promenar.infinity.resources.theater_import_success
import com.promenar.infinity.resources.theater_lorebook_bound_rooms_count
import com.promenar.infinity.resources.theater_lorebook_meta
import com.promenar.infinity.resources.theater_lorebook_no_desc
import com.promenar.infinity.resources.theater_lorebook_unbound
import com.promenar.infinity.resources.theater_menu_add_cd
import com.promenar.infinity.resources.theater_menu_clone_draft
import com.promenar.infinity.resources.theater_menu_clone_safe_badge
import com.promenar.infinity.resources.theater_menu_from_novel
import com.promenar.infinity.resources.theater_menu_import_agent
import com.promenar.infinity.resources.theater_menu_import_card
import com.promenar.infinity.resources.theater_menu_import_lorebook
import com.promenar.infinity.resources.theater_menu_section_create
import com.promenar.infinity.resources.theater_menu_section_import
import com.promenar.infinity.resources.theater_persona_no_desc
import com.promenar.infinity.resources.theater_portrait_hub_meta_dynamic
import com.promenar.infinity.resources.theater_portrait_hub_meta_expr
import com.promenar.infinity.resources.theater_portrait_hub_meta_main
import com.promenar.infinity.resources.theater_room_more_cd
import com.promenar.infinity.resources.theater_room_no_preview
import com.promenar.infinity.resources.theater_room_present_count
import com.promenar.infinity.resources.theater_room_present_ratio
import com.promenar.infinity.resources.theater_rundock_compacting
import com.promenar.infinity.resources.theater_rundock_expanding_intent
import com.promenar.infinity.resources.theater_rundock_host_planning
import com.promenar.infinity.resources.theater_rundock_host_settlement
import com.promenar.infinity.resources.theater_rundock_narrator
import com.promenar.infinity.resources.theater_rundock_retrying
import com.promenar.infinity.resources.theater_section_lorebooks
import com.promenar.infinity.resources.theater_section_personas
import com.promenar.infinity.resources.theater_select_room_hint
import com.promenar.infinity.resources.theater_tab_characters
import com.promenar.infinity.resources.theater_tab_rooms
import com.promenar.infinity.resources.theater_tab_scenes
import com.promenar.infinity.resources.theater_tab_settings
import com.promenar.infinity.resources.theater_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.getString

internal val LocalTheaterCardDropImporter = staticCompositionLocalOf<((List<File>) -> Unit)?> { null }

@Composable
internal fun TheaterHubScreen(
    selectedRoomId: String?,
    detailRoute: String? = null,
    onSelectRoomInPane: (String?) -> Unit,
    onSelectDetailInPane: (String?) -> Unit = {},
    onOpenRoomFullScreen: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onCreateNovelRoom: () -> Unit = {},
    onEditCharacter: (String?) -> Unit,
    onEditLorebook: (String?) -> Unit,
    onEditScene: (String?) -> Unit = {},
    onOpenDefaultModels: () -> Unit,
    widePaneMode: Boolean,
) {
    val host = rememberPlatformTheaterHost()
    val vm: TheaterHubViewModel = viewModel(factory = TheaterHubViewModel.factory(host))
    val state by vm.uiState.collectAsState()
    val persistedProviderModels by host.providerManager.providerModels.collectAsState()
    val providerModels = rememberMergedProviderModels(persistedProviderModels)
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme

    var addMenuExpanded by remember { mutableStateOf(false) }
    var showAgentImportSheet by remember { mutableStateOf(false) }
    var showGlobalChatModelPicker by remember { mutableStateOf(false) }
    var showGlobalHostModelPicker by remember { mutableStateOf(false) }
    var showGlobalSpeechModelPicker by remember { mutableStateOf(false) }
    var showPersonaEditorSheet by rememberSaveable { mutableStateOf(false) }
    var editingPersonaId by rememberSaveable { mutableStateOf<String?>(null) }
    var cloningRoomTarget by remember { mutableStateOf<StoryRoomOverviewItem?>(null) }
    var listPaneExpanded by rememberSaveable { mutableStateOf(true) }
    val animationsEnabled = rememberAnimationsEnabled()
    val subTabs = TheaterHubSubTab.entries
    val pagerState = rememberPagerState(
        initialPage = subTabs.indexOf(state.subTab).coerceAtLeast(0),
        pageCount = { subTabs.size },
    )
    val pagerScope = rememberCoroutineScope()
    LaunchedEffect(state.subTab) {
        val targetPage = subTabs.indexOf(state.subTab).coerceAtLeast(0)
        if (pagerState.targetPage != targetPage) {
            if (animationsEnabled) {
                pagerState.animateScrollToPage(targetPage)
            } else {
                pagerState.scrollToPage(targetPage)
            }
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                subTabs.getOrNull(page)?.let(vm::selectSubTab)
            }
    }
    val chatModels = remember(providerModels) { providerModels.theaterChatModels() }
    val speechModels = remember(providerModels) { providerModels.theaterSpeechModels() }
    val detailTarget = remember(detailRoute) { parseTheaterPaneTarget(detailRoute) }
    val selectedCharacterId = (detailTarget as? TheaterPaneTarget.EditCharacter)?.cardId
    val selectedLorebookId = (detailTarget as? TheaterPaneTarget.EditLorebook)?.bookId
    val selectedSceneId = (detailTarget as? TheaterPaneTarget.EditScene)?.sceneId

    val pickCardFile = rememberTheaterSingleFilePicker(
        mimeTypes = listOf("image/png", "application/json", "*/*"),
        maxBytes = 32 * 1024 * 1024,
        onPicked = { bytes ->
            val isPng = bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
            vm.previewImportBytes(bytes, isPng) { err ->
                pagerScope.launch {
                    notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err))
                }
            }
        },
        onError = { err ->
            pagerScope.launch {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err))
            }
        },
    )

    val pickLorebookFile = rememberTheaterSingleFilePicker(
        mimeTypes = listOf("application/json", "*/*"),
        maxBytes = 16 * 1024 * 1024,
        onPicked = { bytes ->
            val text = bytes.toString(Charsets.UTF_8)
            vm.importLorebookJson(
                json = text,
                onSuccess = { title ->
                    pagerScope.launch {
                        notice?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.theater_import_success, title))
                    }
                },
                onError = { err ->
                    pagerScope.launch {
                        notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err))
                    }
                },
            )
        },
        onError = { err ->
            pagerScope.launch {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err))
            }
        },
    )

    val openRoom: (String) -> Unit = { id ->
        if (widePaneMode) onSelectRoomInPane(id) else onOpenRoomFullScreen(id)
    }

    val listPane: @Composable (Modifier) -> Unit = { paneMod ->
        Column(
            modifier = paneMod
                .fillMaxHeight()
                .background(scheme.background)
                .then(if (widePaneMode) Modifier.navigationBarsPadding() else Modifier)
                .testTag("theater_hub_root"),
        ) {
            InfinityTabHeader(
                title = stringResource(Res.string.theater_title),
            ) {
                Box {
                    InfinityTabHeaderCircleAction(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(Res.string.theater_menu_add_cd),
                        onClick = { addMenuExpanded = true },
                    )
                    InfinityDropdownMenu(
                        expanded = addMenuExpanded,
                        onDismissRequest = { addMenuExpanded = false },
                        minWidth = 220.dp,
                        alignToAnchorEnd = true,
                    ) {
                        InfinityMenuHeader(stringResource(Res.string.theater_menu_section_create))
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_action_new_room)) },
                            leadingIcon = { Icon(Icons.Rounded.TheaterComedy, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onCreateRoom()
                            },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_menu_from_novel)) },
                            leadingIcon = { Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onCreateNovelRoom()
                            },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_action_new_character)) },
                            leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onEditCharacter(null)
                            },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_action_new_scene)) },
                            leadingIcon = { Icon(Icons.Rounded.Landscape, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onEditScene(null)
                            },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_action_new_lorebook)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onEditLorebook(null)
                            },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_action_new_persona)) },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                editingPersonaId = null
                                showPersonaEditorSheet = true
                            },
                        )
                        InfinityMenuDivider()
                        InfinityMenuHeader(stringResource(Res.string.theater_menu_section_import))
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_menu_import_card)) },
                            leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                pickCardFile()
                            },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_menu_import_agent)) },
                            leadingIcon = { Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                vm.refreshDailyAgents()
                                showAgentImportSheet = true
                            },
                        )
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.theater_menu_import_lorebook)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                pickLorebookFile()
                            },
                        )
                    }
                }
            }

            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(TheaterHubSubTab.ROOMS, stringResource(Res.string.theater_tab_rooms), count = state.totalRoomCount),
                        InfinitySegment(TheaterHubSubTab.CHARACTERS, stringResource(Res.string.theater_tab_characters), count = state.characters.size),
                        InfinitySegment(TheaterHubSubTab.SCENES, stringResource(Res.string.theater_tab_scenes), count = state.totalSceneCount),
                        InfinitySegment(TheaterHubSubTab.SETTINGS, stringResource(Res.string.theater_tab_settings)),
                    ),
                    selected = state.subTab,
                    onSelect = { tab ->
                        vm.selectSubTab(tab)
                        val targetPage = subTabs.indexOf(tab).coerceAtLeast(0)
                        pagerScope.launch {
                            if (animationsEnabled) {
                                pagerState.animateScrollToPage(targetPage)
                            } else {
                                pagerState.scrollToPage(targetPage)
                            }
                        }
                    },
                    fillWidth = true,
                    compact = true,
                    pagerState = pagerState,
                )
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("theater_hub_pager"),
            ) { page ->
                when (subTabs[page]) {
                    TheaterHubSubTab.ROOMS -> TheaterRoomsListPane(
                        rooms = state.rooms,
                        lorebookFilters = state.roomLorebookFilters,
                        selectedLorebookKey = state.selectedLorebookKey,
                        onSelectLorebookFilter = vm::selectLorebookFilter,
                        selectedRoomId = if (widePaneMode && detailTarget == null) selectedRoomId else null,
                        onOpenRoom = openRoom,
                        onCloneRoom = { cloningRoomTarget = it },
                        modifier = Modifier.fillMaxSize(),
                    )

                    TheaterHubSubTab.CHARACTERS -> TheaterCharactersListPane(
                        characters = state.characters,
                        selectedCharacterId = if (widePaneMode) selectedCharacterId else null,
                        providerModels = providerModels,
                        allTags = state.allCharacterTags,
                        selectedTag = state.selectedTag,
                        onSelectTag = vm::selectTag,
                        onEditCharacter = { onEditCharacter(it) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    TheaterHubSubTab.SCENES -> TheaterScenesListPane(
                        scenes = state.scenes,
                        lorebooks = state.lorebooks,
                        sceneRoomCounts = state.sceneRoomCounts,
                        selectedLorebookId = state.selectedSceneLorebookId,
                        onSelectLorebookId = vm::selectSceneLorebookFilter,
                        selectedSceneId = if (widePaneMode) selectedSceneId else null,
                        onEditScene = { onEditScene(it) },
                        onOpenAssetWorkshop = {
                            pagerScope.launch {
                                runCatching { host.studioActions.ensureAssetWorkshopSession() }
                                    .onSuccess { sid -> host.studioActions.openStudioSession(sid, false) }
                                    .onFailure { err ->
                                        notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "无法打开资产工坊")
                                    }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    TheaterHubSubTab.SETTINGS -> TheaterSetupListPane(
                        defaultModels = state.defaultModels,
                        providerModels = providerModels,
                        onPickDefaultChatModel = { showGlobalChatModelPicker = true },
                        onPickDefaultHostModel = { showGlobalHostModelPicker = true },
                        onPickDefaultSpeechModel = { showGlobalSpeechModelPicker = true },
                        onSelectDefaultPortraitMode = vm::setDefaultPortraitDisplayMode,
                        onSelectDefaultSceneBackdropMode = vm::setDefaultSceneBackdropMode,
                        onSelectDefaultSceneScrimLevel = vm::setDefaultSceneScrimLevel,
                        onSelectDefaultOpaquePortraitPolicy = vm::setDefaultOpaquePortraitScenePolicy,
                        personas = state.personas,
                        lorebooks = state.lorebooks,
                        selectedLorebookId = if (widePaneMode) selectedLorebookId else null,
                        lorebookRoomCounts = state.lorebookRoomCounts,
                        onEditPersona = { id ->
                            editingPersonaId = id
                            showPersonaEditorSheet = true
                        },
                        onEditLorebook = { onEditLorebook(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    val importDroppedTheaterFiles: (List<File>) -> Unit = remember(vm, pagerScope, notice) {
        { droppedFiles ->
            pagerScope.launch {
                val plan = withContext(Dispatchers.IO) {
                    classifyDesktopTheaterDrop(droppedFiles, acceptsPortraitDrop = false)
                }
                val pngCard = plan.characterCardPngFiles.firstOrNull()
                val jsonFile = plan.characterOrLoreJsonFiles.firstOrNull()
                when {
                    pngCard != null -> {
                        val bytes = withContext(Dispatchers.IO) {
                            runCatching { pngCard.takeIf { it.length() <= 32L * 1024L * 1024L }?.readBytes() }.getOrNull()
                        }
                        if (bytes == null || bytes.isEmpty()) {
                            notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, pngCard.name))
                        } else {
                            vm.previewImportBytes(bytes, isPng = true) { err ->
                                pagerScope.launch {
                                    notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err))
                                }
                            }
                        }
                    }
                    jsonFile != null -> {
                        val bytes = withContext(Dispatchers.IO) {
                            runCatching { jsonFile.takeIf { it.length() <= 16L * 1024L * 1024L }?.readBytes() }.getOrNull()
                        }
                        if (bytes == null || bytes.isEmpty()) {
                            notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, jsonFile.name))
                        } else {
                            // 优先按角色卡 JSON 预览导入；不匹配角色卡结构时自动回落为世界书 JSON 导入。
                            vm.previewImportBytes(bytes, isPng = false) {
                                vm.importLorebookJson(
                                    json = bytes.toString(Charsets.UTF_8),
                                    onSuccess = { title ->
                                        pagerScope.launch {
                                            notice?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.theater_import_success, title))
                                        }
                                    },
                                    onError = { err ->
                                        pagerScope.launch {
                                            notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err))
                                        }
                                    },
                                )
                            }
                        }
                    }
                    plan.regularImageFiles.isNotEmpty() -> {
                        notice?.show(
                            InfinityNoticeSeverity.INFO,
                            getString(Res.string.desktop_drop_theater_regular_image_notice),
                        )
                    }
                    else -> notice?.show(InfinityNoticeSeverity.WARNING, getString(Res.string.desktop_drop_notice_unsupported))
                }
            }
        }
    }

    var hubDropPreview by remember { mutableStateOf<DesktopDropPreview?>(null) }
    RegisterDesktopDropTarget(
        enabled = state.pendingImport == null && !showAgentImportSheet && !showPersonaEditorSheet && cloningRoomTarget == null,
        priority = 10,
        onDragChanged = { hubDropPreview = it },
        onDrop = { droppedFiles ->
            importDroppedTheaterFiles(droppedFiles)
            true
        },
    )

    CompositionLocalProvider(LocalTheaterCardDropImporter provides importDroppedTheaterFiles) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (widePaneMode && maxWidth >= 680.dp) {
            val activeRoomId = selectedRoomId?.takeIf { id -> state.rooms.any { it.sessionId == id } }
                ?: state.rooms.firstOrNull()?.sessionId
            LaunchedEffect(activeRoomId, selectedRoomId) {
                if (activeRoomId != null && selectedRoomId != activeRoomId) {
                    onSelectRoomInPane(activeRoomId)
                }
            }
            val showListPane = listPaneExpanded || activeRoomId == null || detailTarget != null
            val basePage = remember(activeRoomId) {
                if (activeRoomId != null) TheaterWidePanePage.Room(activeRoomId) else TheaterWidePanePage.Empty
            }
            val rightPages = remember(basePage, detailTarget) {
                if (detailTarget != null) {
                    listOf(basePage, TheaterWidePanePage.Detail(detailTarget))
                } else {
                    listOf(basePage)
                }
            }
            Row(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = showListPane,
                    enter = if (animationsEnabled) expandHorizontally() + fadeIn() else EnterTransition.None,
                    exit = if (animationsEnabled) shrinkHorizontally() + fadeOut() else ExitTransition.None,
                ) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        listPane(Modifier.width(304.dp))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(scheme.outlineVariant.copy(alpha = 0.45f)),
                        )
                    }
                }
                InfinityPageStack(
                    pages = rightPages,
                    popped = if (rightPages.size > 1) rightPages.dropLast(1) else null,
                    onPop = { onSelectDetailInPane(null) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { stack ->
                    when (val top = stack.last()) {
                        is TheaterWidePanePage.Detail -> when (val target = top.target) {
                            TheaterPaneTarget.CreateRoom -> CreateTheaterRoomScreen(
                                onNavigateBack = { onSelectDetailInPane(null) },
                                onRoomCreated = { createdId -> onSelectRoomInPane(createdId) },
                                embeddedInWidePane = true,
                            )
                            TheaterPaneTarget.CreateNovelRoom -> TheaterNovelWhatIfWizardScreen(
                                onNavigateBack = { onSelectDetailInPane(null) },
                                onRoomCreated = { createdId -> onSelectRoomInPane(createdId) },
                                embeddedInWidePane = true,
                            )
                            is TheaterPaneTarget.EditCharacter -> TheaterCharacterEditorScreen(
                                cardId = target.cardId,
                                onNavigateBack = { onSelectDetailInPane(null) },
                                embeddedInWidePane = true,
                            )
                            is TheaterPaneTarget.EditLorebook -> TheaterLorebookEditorScreen(
                                bookId = target.bookId,
                                onNavigateBack = { onSelectDetailInPane(null) },
                                embeddedInWidePane = true,
                            )
                            is TheaterPaneTarget.EditScene -> TheaterSceneEditorScreen(
                                sceneId = target.sceneId,
                                onNavigateBack = { onSelectDetailInPane(null) },
                                embeddedInWidePane = true,
                            )
                            is TheaterPaneTarget.Room -> TheaterRoomRoute(
                                sessionId = target.sessionId,
                                onNavigateBack = { onSelectDetailInPane(null) },
                                onOpenDefaultModels = onOpenDefaultModels,
                                showBackButton = false,
                                embeddedInWidePane = true,
                                listPaneExpanded = showListPane,
                                onToggleListPane = { listPaneExpanded = !showListPane },
                                onOpenRoom = openRoom,
                            )
                        }
                        is TheaterWidePanePage.Room -> TheaterRoomRoute(
                            sessionId = top.sessionId,
                            onNavigateBack = { onSelectRoomInPane(null) },
                            onOpenDefaultModels = onOpenDefaultModels,
                            showBackButton = false,
                            embeddedInWidePane = true,
                            listPaneExpanded = showListPane,
                            onToggleListPane = { listPaneExpanded = !showListPane },
                            onOpenRoom = openRoom,
                        )
                        TheaterWidePanePage.Empty -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(scheme.background)
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.TheaterComedy,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(40.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_select_room_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                                InfinityButton(
                                    text = stringResource(Res.string.theater_action_new_room),
                                    onClick = onCreateRoom,
                                    variant = InfinityButtonVariant.Primary,
                                    icon = Icons.Rounded.Add,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            listPane(Modifier.fillMaxWidth())
        }

        val hubPreviewPlan by produceState<DesktopTheaterDropPlan?>(null, hubDropPreview) {
            val files = hubDropPreview?.files
            value = if (files.isNullOrEmpty()) null else withContext(Dispatchers.IO) {
                classifyDesktopTheaterDrop(files, acceptsPortraitDrop = false)
            }
        }
        val pngCardCount = hubPreviewPlan?.characterCardPngFiles?.size ?: 0
        val jsonCount = hubPreviewPlan?.characterOrLoreJsonFiles?.size ?: 0
        val regularImageCount = hubPreviewPlan?.regularImageFiles?.size ?: 0
        val hasBrowserRegularImage = hubDropPreview?.files == null && hubDropPreview?.hasImageFlavor == true
        val onlyRegularImages = pngCardCount == 0 && jsonCount == 0 && (regularImageCount > 0 || hasBrowserRegularImage)
        val hubDropPills = buildList {
            if (pngCardCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_images, pngCardCount), accent = true))
            }
            if (jsonCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.AutoStories, stringResource(Res.string.desktop_drop_pill_files, jsonCount), accent = true))
            }
            if (regularImageCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_regular_images, regularImageCount)))
            } else if (hasBrowserRegularImage) {
                add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_browser_image)))
            }
        }
        DesktopDropOverlay(
            visible = hubDropPreview != null,
            icon = if (onlyRegularImages) Icons.Rounded.ImageNotSupported else Icons.Rounded.UploadFile,
            title = stringResource(
                if (onlyRegularImages) Res.string.desktop_drop_theater_regular_image_title
                else Res.string.desktop_drop_theater_hub_title,
            ),
            subtitle = stringResource(
                if (onlyRegularImages) Res.string.desktop_drop_theater_regular_image_hint
                else Res.string.desktop_drop_theater_hub_hint,
            ),
            pills = hubDropPills,
        )
    }
    }

    // SillyTavern Card Import Preview BottomSheet (compact 460dp on wide screens)
    val pending = state.pendingImport
    val pendingImportTitle = if (pending != null) {
        stringResource(Res.string.theater_import_preview_title, pending.decoded.card.name)
    } else {
        null
    }
    InfinityBottomSheet(
        show = pending != null,
        onDismiss = vm::dismissImportPreview,
        title = pendingImportTitle,
        height = InfinitySheetHeight.Content,
        centeredMaxWidth = 460.dp,
    ) {
        if (pending != null) {
            val domain = MaterialTheme.infinityDomainColors
            val card = pending.decoded.card
            val greetingsCount = 1 + card.alternateGreetings.size
            val loreCount = card.characterBook?.entries?.size ?: 0
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TheaterActorAvatar(name = card.name, seed = card.name, size = 48.dp, highlighted = true)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(card.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            TheaterTagBadge(
                                text = "${pending.decoded.specVersion.name} ${if (pending.isPng) "PNG" else "JSON"}",
                                accent = domain.success,
                            )
                        }
                        Text(
                            text = stringResource(Res.string.theater_import_greetings_summary, greetingsCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                if (loreCount > 0) {
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.theater_import_embed_lore_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = stringResource(Res.string.theater_import_embed_lore_desc, loreCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = pending.importEmbeddedLorebook,
                            onCheckedChange = vm::setImportEmbeddedLorebook,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfinityButton(
                        text = stringResource(Res.string.common_btn_cancel),
                        onClick = vm::dismissImportPreview,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        modifier = Modifier.weight(0.75f),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.theater_import_confirm),
                        onClick = {
                            vm.confirmPendingImport(
                                onSuccess = { importedName ->
                                    pagerScope.launch {
                                        notice?.show(
                                            InfinityNoticeSeverity.SUCCESS,
                                            getString(Res.string.theater_import_success, importedName),
                                        )
                                    }
                                },
                                onError = { err ->
                                    pagerScope.launch {
                                        notice?.show(
                                            InfinityNoticeSeverity.ERROR,
                                            getString(Res.string.theater_import_failed, err),
                                        )
                                    }
                                },
                            )
                        },
                        enabled = !state.busy,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Check,
                        modifier = Modifier.weight(1.25f),
                    )
                }
            }
        }
    }

    // Import from Daily Agent Sheet (compact 460dp grouped picker)
    TheaterCompactOptionSheet(
        show = showAgentImportSheet,
        onDismiss = { showAgentImportSheet = false },
        title = stringResource(Res.string.theater_menu_import_agent),
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            state.dailyAgents.forEachIndexed { idx, agent ->
                if (idx > 0) InfinityGroupDivider()
                TheaterPickerOptionRow(
                    label = agent.name,
                    subtitle = agent.description.takeIf(String::isNotBlank),
                    leadingIcon = Icons.Rounded.SmartToy,
                    onClick = {
                        showAgentImportSheet = false
                        vm.importCharacterFromAgent(
                            agent = agent,
                            onSuccess = { importedName ->
                                pagerScope.launch {
                                    notice?.show(
                                        InfinityNoticeSeverity.SUCCESS,
                                        getString(Res.string.theater_import_success, importedName),
                                    )
                                }
                            },
                            onError = { err ->
                                notice?.show(InfinityNoticeSeverity.ERROR, err)
                            },
                        )
                    },
                )
            }
        }
    }

    TheaterPersonaEditorSheet(
        show = showPersonaEditorSheet,
        personaId = editingPersonaId,
        onDismiss = { showPersonaEditorSheet = false },
    )

    TheaterModelPickerSheet(
        show = showGlobalChatModelPicker,
        title = stringResource(Res.string.theater_global_chat_model),
        defaultLabel = stringResource(Res.string.theater_follow_system_chat_model),
        selectedModelId = state.defaultModels.chatModelId,
        models = chatModels,
        onSelect = vm::setDefaultChatModel,
        onDismiss = { showGlobalChatModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showGlobalHostModelPicker,
        title = stringResource(Res.string.theater_global_host_model),
        defaultLabel = stringResource(Res.string.theater_follow_room_model_plain),
        selectedModelId = state.defaultModels.hostModelId,
        models = chatModels,
        onSelect = vm::setDefaultHostModel,
        onDismiss = { showGlobalHostModelPicker = false },
    )

    TheaterModelPickerSheet(
        show = showGlobalSpeechModelPicker,
        title = stringResource(Res.string.theater_global_speech_model),
        defaultLabel = stringResource(Res.string.theater_follow_system_speech_model),
        selectedModelId = state.defaultModels.speechModelId,
        models = speechModels,
        onSelect = vm::setDefaultSpeechModel,
        onDismiss = { showGlobalSpeechModelPicker = false },
    )

    val activeCloneTarget = cloningRoomTarget
    if (activeCloneTarget != null) {
        val hubPalette = rememberTheaterObsidianPalette()
        TheaterCloneRoomDialog(
            sourceTitle = activeCloneTarget.title,
            palette = hubPalette,
            onDismiss = { cloningRoomTarget = null },
            onConfirm = { newTitle, keepPortraits ->
                cloningRoomTarget = null
                vm.cloneRoomAsDraft(
                    sourceSessionId = activeCloneTarget.sessionId,
                    newTitle = newTitle,
                    includePortraitOverrides = keepPortraits,
                    viewerIsDirector = activeCloneTarget.participationMode == StoryParticipationMode.DIRECTOR ||
                        activeCloneTarget.perspectiveMode == "DIRECTOR",
                    onSuccess = { cloned ->
                        pagerScope.launch {
                            notice?.show(
                                severity = InfinityNoticeSeverity.SUCCESS,
                                message = getString(Res.string.theater_clone_success_notice, newTitle),
                                action = InfinityNoticeAction(
                                    label = getString(Res.string.theater_clone_open_action),
                                    onClick = { openRoom(cloned.sessionId) },
                                ),
                            )
                        }
                    },
                    onError = { err ->
                        notice?.show(InfinityNoticeSeverity.ERROR, err)
                    },
                )
            },
        )
    }
}

private sealed interface TheaterWidePanePage {
    data object Empty : TheaterWidePanePage
    data class Room(val sessionId: String) : TheaterWidePanePage
    data class Detail(val target: TheaterPaneTarget) : TheaterWidePanePage
}

@Composable
private fun TheaterRoomsListPane(
    rooms: List<StoryRoomOverviewItem>,
    lorebookFilters: List<TheaterLorebookFilterOption>,
    selectedLorebookKey: String?,
    onSelectLorebookFilter: (String?) -> Unit,
    selectedRoomId: String?,
    onOpenRoom: (String) -> Unit,
    onCloneRoom: (StoryRoomOverviewItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val listHorizontalPadding = if (isDesktop) 12.dp else 16.dp
    val itemSpacing = if (isDesktop) 8.dp else 10.dp

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = listHorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        if (lorebookFilters.size >= 2) {
            item(key = "rooms-lorebook-filters") {
                val filterScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(filterScroll)
                        .horizontalScroll(filterScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(
                        selected = selectedLorebookKey == null,
                        onClick = { onSelectLorebookFilter(null) },
                        label = { Text(stringResource(Res.string.theater_filter_all_stories)) },
                    )
                    lorebookFilters.forEach { filter ->
                        InfinityFilterChip(
                            selected = selectedLorebookKey == filter.key,
                            onClick = { onSelectLorebookFilter(filter.key) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(13.dp))
                            },
                            label = { Text(filter.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
        }
        if (rooms.isEmpty()) {
            item(key = "rooms-empty") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.primary.copy(alpha = 0.10f))
                                .border(
                                    width = 0.75.dp,
                                    color = scheme.primary.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(10.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TheaterComedy,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = stringResource(Res.string.theater_empty_rooms_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.theater_empty_rooms_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(items = rooms, key = { it.sessionId }) { room ->
                Box(
                    modifier = Modifier.animateItem(
                        fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                        placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                        fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                    ),
                ) {
                    TheaterRoomRow(
                        room = room,
                        selected = room.sessionId == selectedRoomId,
                        onClick = { onOpenRoom(room.sessionId) },
                        onCloneDraft = { onCloneRoom(room) },
                    )
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun TheaterRoomRow(
    room: StoryRoomOverviewItem,
    selected: Boolean,
    onClick: () -> Unit,
    onCloneDraft: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val animationsEnabled = rememberAnimationsEnabled()
    val inspecting = LocalInspectionMode.current

    var menuOpen by remember(room.sessionId) { mutableStateOf(false) }
    var menuOpenedBySecondaryClick by remember(room.sessionId) { mutableStateOf(false) }
    val menuTouch = rememberInfinityMenuTouch()
    val hoverSource = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val moreInteraction = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    val isFocused by cardInteraction.collectIsFocusedAsState()
    val isMoreFocused by moreInteraction.collectIsFocusedAsState()

    val isDirectorParticipation = room.participationMode == StoryParticipationMode.DIRECTOR
    val isDirector = isDirectorParticipation || room.perspectiveMode == "DIRECTOR"
    val canCloneDraft = !(room.spoilerLocked && !isDirector) && !room.isGenerating
    val modeIcon = when {
        isDirectorParticipation -> Icons.Rounded.MovieFilter
        isDirector -> Icons.Rounded.Visibility
        room.spoilerLocked -> Icons.Rounded.Lock
        else -> Icons.Rounded.VisibilityOff
    }
    val modeAccent = when {
        isDirectorParticipation -> scheme.tertiary
        isDirector -> scheme.primary
        room.spoilerLocked -> domain.warning
        else -> domain.info
    }
    val perspectiveName = stringResource(
        when {
            isDirectorParticipation -> Res.string.theater_participation_director
            isDirector -> Res.string.theater_badge_director
            else -> Res.string.theater_badge_player
        },
    )
    val metaPrimaryText = if (room.lorebooks.isNotEmpty()) {
        val primaryBook = room.lorebooks.first().title
        if (room.lorebooks.size > 1) "$primaryBook +${room.lorebooks.size - 1}" else primaryBook
    } else {
        perspectiveName
    }
    val totalCast = room.presentCount + room.absentCount
    val presenceText = if (room.absentCount > 0) {
        stringResource(Res.string.theater_room_present_ratio, room.presentCount, totalCast)
    } else {
        stringResource(Res.string.theater_room_present_count, room.presentCount)
    }
    val moreCd = stringResource(Res.string.theater_room_more_cd)

    val isDark = scheme.background.luminance() < 0.5f
    val palette = rememberTheaterObsidianPalette()
    val hasBackdrop = room.backdropMedia.isNotEmpty()
    val baseUnselected = if (isDark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest
    val baseSelected = if (isDark) {
        palette.selectedBubble
    } else {
        lerp(scheme.surfaceContainerLowest, scheme.primary, 0.065f)
    }
    val baseHovered = if (isDark) {
        lerp(scheme.surfaceContainerLow, scheme.surfaceContainerHigh, 0.45f)
    } else {
        lerp(scheme.surfaceContainerLowest, scheme.primary, 0.025f)
    }
    val targetCardBase = when {
        selected -> baseSelected
        isDesktop && (isHovered || menuOpen) -> baseHovered
        else -> baseUnselected
    }
    val cardBase by animateColorAsState(
        targetValue = targetCardBase,
        animationSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else snap(),
        label = "theater_room_card_base",
    )
    val targetBorderColor = when {
        selected -> scheme.primary.copy(alpha = if (isDark) 0.34f else 0.36f)
        room.isGenerating -> scheme.primary.copy(alpha = if (isDark) 0.38f else 0.34f)
        isDesktop && (isHovered || menuOpen) -> if (isDark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.72f)
        hasBackdrop -> if (isDark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.58f)
        else -> scheme.outlineVariant.copy(alpha = if (isDark) 0.32f else 0.48f)
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else snap(),
        label = "theater_room_card_border",
    )
    val selectedBarProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedDecelerate)
        } else {
            snap()
        },
        label = "theater_room_selected_bar",
    )
    val showDesktopMore = isDesktop && (isHovered || isFocused || isMoreFocused || menuOpen)
    val desktopMoreProgress by animateFloatAsState(
        targetValue = if (showDesktopMore) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedDecelerate)
        } else {
            snap()
        },
        label = "theater_room_more_swap",
    )
    val timePillBg = if (isDark) {
        InfinityObsidianMenuContainer.copy(alpha = 0.72f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = 0.82f)
    }
    val moreBtnBg = when {
        isDesktop -> if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
        hasBackdrop -> timePillBg
        menuOpen -> scheme.surfaceContainerHigh.copy(alpha = 0.85f)
        else -> scheme.surfaceContainerHigh.copy(alpha = 0.48f)
    }
    val moreBtnBorder = when {
        isDesktop -> scheme.outlineVariant.copy(alpha = if (isDark) 0.65f else 0.75f)
        hasBackdrop -> if (isDark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.65f)
        else -> scheme.outlineVariant.copy(alpha = 0.45f)
    }
    val participants = remember(room.participants) {
        room.participants.map {
            TheaterAvatarSpec(it.id, it.name, it.avatarPath, it.avatarColor, it.kind == "GM")
        }
    }

    val liveStageText = if (room.isGenerating) {
        when {
            room.activeRetryAttempt > 0 && room.activeRetryMaxAttempts > 0 -> stringResource(
                Res.string.theater_rundock_retrying,
                room.activeRetryAttempt,
                room.activeRetryMaxAttempts,
            )
            room.activeStage == StoryLiveStage.HOST_PLANNING -> stringResource(Res.string.theater_rundock_host_planning)
            room.activeStage == StoryLiveStage.HOST_SETTLEMENT -> stringResource(Res.string.theater_rundock_host_settlement)
            room.activeStage == StoryLiveStage.NARRATOR -> stringResource(Res.string.theater_rundock_narrator)
            room.activeStage == StoryLiveStage.PLAYER_INTENT_EXPANSION -> stringResource(Res.string.theater_rundock_expanding_intent)
            room.activeStage == StoryLiveStage.COMPACTION -> stringResource(Res.string.theater_rundock_compacting)
            else -> stringResource(Res.string.theater_hub_generating_generic)
        }
    } else {
        null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isDesktop) Modifier.hoverable(hoverSource) else Modifier)
            .testTag("theater_room_card_${room.sessionId}"),
        shape = InfinityShapeTokens.Large,
        color = cardBase,
        border = BorderStroke(if (selected || room.isGenerating) 1.dp else 0.75.dp, borderColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .infinityPointerHand()
                .clickable(
                    interactionSource = cardInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                )
                .infinitySecondaryClick(
                    enabled = isDesktop,
                    touch = menuTouch,
                    onSecondaryClick = {
                        menuOpenedBySecondaryClick = true
                        menuOpen = true
                    },
                ),
        ) {
            TheaterRoomCinemaBackdrop(
                media = room.backdropMedia,
                accentFallback = modeAccent,
                isDark = isDark,
                cardBase = cardBase,
                modifier = Modifier.matchParentSize(),
            )

            // 选中态左侧 3dp 圆角竖向主题指示条：matchParentSize 隔离测量，距上下 16dp 避开大圆角裁切
            if (selectedBarProgress > 0.01f) {
                Box(modifier = Modifier.matchParentSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .padding(vertical = 16.dp)
                            .width(3.dp)
                            .graphicsLayer {
                                alpha = selectedBarProgress
                                scaleY = 0.45f + 0.55f * selectedBarProgress
                            }
                            .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                            .background(scheme.primary),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                // 第 1 层（顶栏）：通栏标题 + 右侧等宽时间/演绎中胶囊 + 紧凑 24dp 更多按钮（零 48dp 行高撑爆）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = if (isDesktop) 14.5.sp else 15.sp,
                            lineHeight = 21.sp,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theater_room_title_${room.sessionId}"),
                    )

                    val statusBadge: @Composable (Modifier) -> Unit = { statusMod ->
                        if (room.isGenerating) {
                            val pulseAlpha = if (animationsEnabled && !inspecting) {
                                rememberInfiniteTransition(label = "theater_room_gen_dot").animateFloat(
                                    initialValue = 1f,
                                    targetValue = 0.42f,
                                    animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
                                    label = "theater_room_gen_dot_alpha",
                                ).value
                            } else {
                                1f
                            }
                            Row(
                                modifier = statusMod
                                    .clip(InfinityShapeTokens.Capsule)
                                    .background(
                                        if (hasBackdrop) {
                                            timePillBg
                                        } else {
                                            scheme.primary.copy(alpha = if (isDark) 0.14f else 0.09f)
                                        },
                                    )
                                    .border(
                                        width = 0.75.dp,
                                        color = scheme.primary.copy(alpha = 0.34f),
                                        shape = InfinityShapeTokens.Capsule,
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .graphicsLayer { alpha = pulseAlpha }
                                        .clip(CircleShape)
                                        .background(scheme.primary),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_hub_generating_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = scheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                )
                            }
                        } else {
                            Box(
                                modifier = statusMod
                                    .clip(InfinityShapeTokens.Capsule)
                                    .background(if (hasBackdrop) timePillBg else Color.Transparent)
                                    .padding(horizontal = if (hasBackdrop) 6.dp else 0.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = theaterRelativeTime(room.updatedAt),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (hasBackdrop) scheme.onSurface.copy(alpha = 0.88f) else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                )
                            }
                        }
                    }

                    val roomMenu: @Composable () -> Unit = {
                        InfinityDropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = {
                                menuTouch.clear()
                                menuOpen = false
                                menuOpenedBySecondaryClick = false
                            },
                            touch = if (menuOpenedBySecondaryClick) menuTouch else null,
                            alignToAnchorEnd = true,
                            minWidth = 196.dp,
                        ) {
                            InfinityMenuItem(
                                text = { Text(stringResource(Res.string.theater_menu_clone_draft)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                trailingIcon = {
                                    TheaterTagBadge(
                                        text = stringResource(Res.string.theater_menu_clone_safe_badge),
                                        accent = domain.success,
                                    )
                                },
                                enabled = canCloneDraft,
                                onClick = {
                                    menuTouch.clear()
                                    menuOpen = false
                                    menuOpenedBySecondaryClick = false
                                    onCloneDraft()
                                },
                            )
                        }
                    }

                    if (isDesktop) {
                        Box(
                            modifier = Modifier
                                .widthIn(min = 24.dp)
                                .heightIn(min = 24.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            statusBadge(
                                Modifier.graphicsLayer {
                                    alpha = 1f - desktopMoreProgress
                                    translationX = -4.dp.toPx() * desktopMoreProgress
                                },
                            )
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        alpha = desktopMoreProgress
                                        val s = 0.92f + 0.08f * desktopMoreProgress
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(CircleShape)
                                    .background(moreBtnBg)
                                    .border(0.75.dp, moreBtnBorder, CircleShape)
                                    .infinityPointerHand(enabled = showDesktopMore)
                                    .clickable(
                                        interactionSource = moreInteraction,
                                        indication = LocalIndication.current,
                                        enabled = showDesktopMore,
                                        role = Role.Button,
                                        onClickLabel = moreCd,
                                        onClick = {
                                            menuTouch.clear()
                                            menuOpenedBySecondaryClick = false
                                            menuOpen = true
                                        },
                                    )
                                    .semantics {
                                        contentDescription = moreCd
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            roomMenu()
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            statusBadge(Modifier)
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(moreBtnBg)
                                        .border(0.75.dp, moreBtnBorder, CircleShape)
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = moreCd,
                                            onClick = {
                                                menuTouch.clear()
                                                menuOpenedBySecondaryClick = false
                                                menuOpen = true
                                            },
                                        )
                                        .semantics {
                                            contentDescription = moreCd
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = null,
                                        tint = if (hasBackdrop) scheme.onSurface else scheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                roomMenu()
                            }
                        }
                    }
                }

                Spacer(Modifier.height(5.dp))

                // 第 2 层（剧情摘录）：常规 2 行最近消息预览，生成中平滑切为 1 行主色实时阶段
                AnimatedContent(
                    targetState = liveStageText,
                    transitionSpec = {
                        if (animationsEnabled) {
                            fadeIn(tween(InfinityMotion.DurationShort)) togetherWith fadeOut(tween(InfinityMotion.DurationShort))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "theater_room_excerpt",
                ) { activeStageText ->
                    if (activeStageText != null) {
                        Text(
                            text = activeStageText,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        val previewText = room.messagePreview?.takeIf(String::isNotBlank)
                        Text(
                            text = previewText ?: stringResource(Res.string.theater_room_no_preview),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (previewText != null) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // 第 3 层（底栏）：横向紧凑叠层头像 + 无底克制元信息 + 右侧等宽在场比例
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TheaterStackedAvatarStrip(
                        items = participants,
                        ringColor = cardBase,
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = null,
                            tint = modeAccent,
                            modifier = Modifier.size(13.dp),
                        )
                        if (room.spoilerLocked && !isDirector) {
                            Text(
                                text = stringResource(Res.string.theater_badge_locked_short),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = domain.warning,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                            )
                            Text(
                                text = InfinityMetaSeparator,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                            )
                        }
                        Text(
                            text = metaPrimaryText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(InfinityShapeTokens.Capsule)
                            .background(if (hasBackdrop) timePillBg else Color.Transparent)
                            .padding(horizontal = if (hasBackdrop) 6.dp else 0.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = presenceText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (hasBackdrop) scheme.onSurface.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TheaterCharactersListPane(
    characters: List<CharacterCardEntity>,
    selectedCharacterId: String?,
    providerModels: List<ModelInfo>,
    allTags: List<String>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
    onEditCharacter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (allTags.isNotEmpty()) {
            item(key = "char-tags") {
                val tagsScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(tagsScroll)
                        .horizontalScroll(tagsScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(
                        selected = selectedTag == null,
                        onClick = { onSelectTag(null) },
                        label = { Text(stringResource(Res.string.theater_filter_all)) },
                    )
                    allTags.forEach { tag ->
                        InfinityFilterChip(
                            selected = selectedTag.equals(tag, ignoreCase = true),
                            onClick = { onSelectTag(tag) },
                            label = { Text(tag) },
                        )
                    }
                }
            }
        }

        if (characters.isEmpty()) {
            item(key = "char-empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(Res.string.theater_empty_characters_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(Res.string.theater_empty_characters_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            item(key = "char-list") {
                val animationsEnabled = rememberAnimationsEnabled()
                BettboxListGroup(
                    modifier = if (animationsEnabled) {
                        Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
                    } else {
                        Modifier
                    },
                ) {
                    characters.forEachIndexed { idx, card ->
                        if (idx > 0) InfinityGroupDivider()
                        val tags = parseCardTags(card.tagsJson)
                        val portraitManifest = card.portraitManifest()
                        val exprCount = portraitManifest.configuredExpressionMoods().size
                        val defaultPortrait = portraitManifest.default
                        val portraitLabel = when {
                            defaultPortrait?.isDynamicMotion() == true -> stringResource(Res.string.theater_portrait_hub_meta_dynamic)
                            defaultPortrait != null -> stringResource(Res.string.theater_portrait_hub_meta_main)
                            else -> null
                        }
                        val badges = buildList {
                            portraitLabel?.let { add(it) }
                            if (exprCount > 0) add(stringResource(Res.string.theater_portrait_hub_meta_expr, exprCount))
                            card.modelId?.takeIf(String::isNotBlank)?.let {
                                val display = resolveModelDisplayName(it, providerModels)
                                if (display.isNotBlank()) add(display)
                            }
                            card.voiceId?.takeIf(String::isNotBlank)?.let { add(it) }
                            addAll(tags.take(3))
                        }
                        val isSelected = selectedCharacterId != null && card.id == selectedCharacterId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isSelected) Modifier.background(scheme.primary.copy(alpha = 0.12f)) else Modifier)
                                .clickable(role = Role.Button) { onEditCharacter(card.id) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TheaterActorAvatar(name = card.name, avatarPath = card.avatarPath, seed = card.id, size = 42.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = card.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) scheme.primary else scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (card.secretNotes.isNotBlank()) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = stringResource(Res.string.theater_badge_has_secret),
                                            tint = domain.warning,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                                val summary = card.descriptionShort
                                    .ifBlank { card.description.lineSequence().firstOrNull().orEmpty() }
                                    .ifBlank { stringResource(Res.string.theater_character_no_desc) }
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (badges.isNotEmpty()) {
                                        TheaterSingleLineBadgeRow(
                                            badges = badges,
                                            accent = scheme.onSurfaceVariant,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        TheaterTagBadge(
                                            text = stringResource(Res.string.theater_badge_npc),
                                            accent = scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TheaterSetupListPane(
    defaultModels: StoryDefaultModels,
    providerModels: List<ModelInfo>,
    onPickDefaultChatModel: () -> Unit,
    onPickDefaultHostModel: () -> Unit,
    onPickDefaultSpeechModel: () -> Unit,
    onSelectDefaultPortraitMode: (StoryPortraitDisplayMode) -> Unit,
    onSelectDefaultSceneBackdropMode: (StorySceneBackdropMode) -> Unit,
    onSelectDefaultSceneScrimLevel: (StorySceneScrimLevel) -> Unit,
    onSelectDefaultOpaquePortraitPolicy: (StoryOpaquePortraitScenePolicy) -> Unit,
    personas: List<PlayerPersonaEntity>,
    lorebooks: List<LorebookEntity>,
    selectedLorebookId: String?,
    lorebookRoomCounts: Map<String, Int>,
    onEditPersona: (String) -> Unit,
    onEditLorebook: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val chatModelLabel = defaultModels.chatModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: stringResource(Res.string.theater_follow_system_chat_model)
    val hostModelLabel = defaultModels.hostModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: stringResource(Res.string.theater_follow_room_model_plain)
    val speechModelLabel = defaultModels.speechModelId?.takeIf(String::isNotBlank)
        ?.let { resolveModelDisplayName(it, providerModels).ifBlank { it } }
        ?: stringResource(Res.string.theater_follow_system_speech_model)

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "theater-global-stage-presentation") {
            TheaterStagePresentationSection(
                portraitModeOverride = null,
                defaultPortraitMode = defaultModels.portraitDisplayMode,
                sceneBackdropModeOverride = null,
                defaultSceneBackdropMode = defaultModels.sceneBackdropMode,
                sceneScrimLevelOverride = null,
                defaultSceneScrimLevel = defaultModels.sceneScrimLevel,
                opaquePolicyOverride = null,
                defaultOpaquePolicy = defaultModels.opaquePortraitScenePolicy,
                allowFollowDefault = false,
                useSettingsSection = true,
                onSelectPortraitMode = { it?.let(onSelectDefaultPortraitMode) },
                onSelectSceneBackdropMode = { it?.let(onSelectDefaultSceneBackdropMode) },
                onSelectSceneScrimLevel = { it?.let(onSelectDefaultSceneScrimLevel) },
                onSelectOpaquePolicy = { it?.let(onSelectDefaultOpaquePortraitPolicy) },
            )
        }
        item(key = "theater-global-models") {
            InfinitySettingsSection(
                title = stringResource(Res.string.theater_global_models_section),
                bottomSpacing = 0.dp,
            ) {
                InfinitySettingsItem(
                    icon = Icons.Rounded.SmartToy,
                    title = stringResource(Res.string.theater_global_chat_model),
                    subtitle = chatModelLabel,
                    showChevron = true,
                    onClick = onPickDefaultChatModel,
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    icon = Icons.Rounded.Psychology,
                    title = stringResource(Res.string.theater_global_host_model),
                    subtitle = hostModelLabel,
                    showChevron = true,
                    onClick = onPickDefaultHostModel,
                )
                InfinityGroupDivider()
                InfinitySettingsItem(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = stringResource(Res.string.theater_global_speech_model),
                    subtitle = speechModelLabel,
                    showChevron = true,
                    onClick = onPickDefaultSpeechModel,
                )
            }
        }
        item(key = "personas-list") {
            val animationsEnabled = rememberAnimationsEnabled()
            if (personas.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.SectionHeaderBottom)) {
                    SettingsSectionHeader(
                        title = stringResource(Res.string.theater_section_personas),
                        titleStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    Text(
                        text = stringResource(Res.string.theater_empty_personas_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                }
            } else {
                InfinitySettingsSection(
                    title = stringResource(Res.string.theater_section_personas),
                    bottomSpacing = 0.dp,
                    modifier = if (animationsEnabled) {
                        Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
                    } else {
                        Modifier
                    },
                ) {
                    personas.forEachIndexed { idx, persona ->
                        if (idx > 0) InfinityGroupDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onEditPersona(persona.id) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TheaterActorAvatar(name = persona.name, avatarPath = persona.avatarPath, seed = persona.id, size = 36.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = persona.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (persona.defaultSlot == 1) {
                                        TheaterTagBadge(text = stringResource(Res.string.theater_badge_default), accent = scheme.primary)
                                    }
                                }
                                Text(
                                    text = persona.description.ifBlank { stringResource(Res.string.theater_persona_no_desc) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        item(key = "lorebooks-list") {
            val animationsEnabled = rememberAnimationsEnabled()
            if (lorebooks.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.SectionHeaderBottom)) {
                    SettingsSectionHeader(
                        title = stringResource(Res.string.theater_section_lorebooks),
                        titleStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                    Text(
                        text = stringResource(Res.string.theater_empty_lorebooks_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                }
            } else {
                InfinitySettingsSection(
                    title = stringResource(Res.string.theater_section_lorebooks),
                    bottomSpacing = 0.dp,
                    modifier = if (animationsEnabled) {
                        Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
                    } else {
                        Modifier
                    },
                ) {
                    lorebooks.forEachIndexed { idx, book ->
                        if (idx > 0) InfinityGroupDivider()
                        val isSelected = selectedLorebookId != null && book.id == selectedLorebookId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isSelected) Modifier.background(scheme.primary.copy(alpha = 0.12f)) else Modifier)
                                .clickable(role = Role.Button) { onEditLorebook(book.id) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = if (book.semanticEnabled) domain.success else scheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = book.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) scheme.primary else scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = book.description.lineSequence().firstOrNull()?.takeIf(String::isNotBlank)
                                        ?: stringResource(Res.string.theater_lorebook_no_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val boundCount = lorebookRoomCounts[book.id] ?: 0
                                val metaSegments = listOf(
                                    stringResource(Res.string.theater_lorebook_meta, book.scanDepth),
                                    if (boundCount > 0) {
                                        stringResource(Res.string.theater_lorebook_bound_rooms_count, boundCount)
                                    } else {
                                        stringResource(Res.string.theater_lorebook_unbound)
                                    },
                                )
                                InfinityMetaLine(
                                    segments = metaSegments,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                                    maxLines = 1,
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

/**
 * 按可用宽度实测的单行标签条：绝不横向裁切半个字，也不折行；
 * 剩余标签自动收敛为 `+N` 徽章，保证同类列表项严格固定等高。
 */
@Composable
private fun TheaterSingleLineBadgeRow(
    badges: List<String>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val gapPx = 5.dp
    SubcomposeLayout(modifier = modifier) { constraints ->
        val maxWidth = constraints.maxWidth
        val spacing = gapPx.roundToPx()
        val itemConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val measured = badges.mapIndexed { idx, label ->
            subcompose("badge-$idx") {
                TheaterTagBadge(text = label, accent = accent)
            }.single().measure(itemConstraints)
        }
        val widths = measured.map { it.width }
        var visibleCount = 0
        var usedWidth = 0
        var overflowPlaceable: androidx.compose.ui.layout.Placeable? = null

        for (i in widths.indices) {
            val remainingAfter = widths.size - (i + 1)
            val gapBefore = if (visibleCount > 0) spacing else 0
            val nextWidth = usedWidth + gapBefore + widths[i]
            if (remainingAfter == 0) {
                if (nextWidth <= maxWidth || visibleCount == 0) {
                    visibleCount = i + 1
                    usedWidth = nextWidth
                } else {
                    val hidden = widths.size - visibleCount
                    overflowPlaceable = subcompose("overflow-final-$hidden") {
                        TheaterTagBadge(text = "+$hidden", accent = accent)
                    }.single().measure(itemConstraints)
                }
            } else {
                val overflowCandidate = subcompose("overflow-probe-$remainingAfter") {
                    TheaterTagBadge(text = "+$remainingAfter", accent = accent)
                }.single().measure(itemConstraints)
                if (nextWidth + spacing + overflowCandidate.width <= maxWidth) {
                    visibleCount = i + 1
                    usedWidth = nextWidth
                } else {
                    val hidden = widths.size - visibleCount
                    overflowPlaceable = subcompose("overflow-final-$hidden") {
                        TheaterTagBadge(text = "+$hidden", accent = accent)
                    }.single().measure(itemConstraints)
                    break
                }
            }
        }

        val shown = measured.take(visibleCount)
        val height = (shown + listOfNotNull(overflowPlaceable)).maxOfOrNull { it.height } ?: 0
        val totalWidth = (shown.sumOf { it.width } +
            (shown.size - 1).coerceAtLeast(0) * spacing +
            (overflowPlaceable?.let { (if (shown.isNotEmpty()) spacing else 0) + it.width } ?: 0))
            .coerceAtMost(maxWidth)

        val layoutWidth = totalWidth.coerceAtLeast(constraints.minWidth)
        layout(layoutWidth, height) {
            var x = 0
            shown.forEach { placeable ->
                placeable.placeRelative(x, (height - placeable.height) / 2)
                x += placeable.width + spacing
            }
            overflowPlaceable?.let { overflow ->
                if (x + overflow.width <= maxWidth) {
                    overflow.placeRelative(x, (height - overflow.height) / 2)
                }
            }
        }
    }
}
