package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.story.catalog.StoryDefaultModels
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.portraitManifest
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.data.story.orchestration.StoryRoomOverviewItem
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.LorebookEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.desktop.dragdrop.classifyDesktopTheaterDrop
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.navigation.TheaterPaneTarget
import com.promenar.infinity.navigation.parseTheaterPaneTarget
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
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.desktop_drop_notice_unsupported
import com.promenar.infinity.resources.desktop_drop_pill_files
import com.promenar.infinity.resources.desktop_drop_pill_images
import com.promenar.infinity.resources.desktop_drop_theater_hub_hint
import com.promenar.infinity.resources.desktop_drop_theater_hub_title
import com.promenar.infinity.resources.theater_action_new_character
import com.promenar.infinity.resources.theater_action_new_lorebook
import com.promenar.infinity.resources.theater_action_new_persona
import com.promenar.infinity.resources.theater_action_new_room
import com.promenar.infinity.resources.theater_badge_default
import com.promenar.infinity.resources.theater_badge_director
import com.promenar.infinity.resources.theater_badge_has_secret
import com.promenar.infinity.resources.theater_badge_npc
import com.promenar.infinity.resources.theater_badge_player
import com.promenar.infinity.resources.theater_badge_player_locked
import com.promenar.infinity.resources.theater_character_no_desc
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
import com.promenar.infinity.resources.theater_global_models_footer
import com.promenar.infinity.resources.theater_global_models_section
import com.promenar.infinity.resources.theater_global_portrait_mode
import com.promenar.infinity.resources.theater_global_speech_model
import com.promenar.infinity.resources.theater_hub_add_hint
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
import com.promenar.infinity.resources.theater_room_has_guest
import com.promenar.infinity.resources.theater_room_more_cd
import com.promenar.infinity.resources.theater_room_no_preview
import com.promenar.infinity.resources.theater_room_present_absent_count
import com.promenar.infinity.resources.theater_room_present_count
import com.promenar.infinity.resources.theater_rundock_compacting
import com.promenar.infinity.resources.theater_rundock_expanding_intent
import com.promenar.infinity.resources.theater_rundock_host_planning
import com.promenar.infinity.resources.theater_rundock_host_settlement
import com.promenar.infinity.resources.theater_rundock_narrator
import com.promenar.infinity.resources.theater_rundock_retrying
import com.promenar.infinity.resources.theater_section_all_rooms
import com.promenar.infinity.resources.theater_section_lorebooks
import com.promenar.infinity.resources.theater_section_personas
import com.promenar.infinity.resources.theater_select_room_hint
import com.promenar.infinity.resources.theater_tab_characters
import com.promenar.infinity.resources.theater_tab_rooms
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
    onOpenDefaultModels: () -> Unit,
    widePaneMode: Boolean,
) {
    val host = rememberPlatformTheaterHost()
    val vm: TheaterHubViewModel = viewModel(factory = TheaterHubViewModel.factory(host))
    val state by vm.uiState.collectAsState()
    val providerModels by host.providerManager.providerModels.collectAsState()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme

    var addMenuExpanded by remember { mutableStateOf(false) }
    var showAgentImportSheet by remember { mutableStateOf(false) }
    var showGlobalChatModelPicker by remember { mutableStateOf(false) }
    var showGlobalHostModelPicker by remember { mutableStateOf(false) }
    var showGlobalSpeechModelPicker by remember { mutableStateOf(false) }
    var showGlobalPortraitModePicker by remember { mutableStateOf(false) }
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

                    TheaterHubSubTab.SETTINGS -> TheaterSetupListPane(
                        defaultModels = state.defaultModels,
                        providerModels = providerModels,
                        onPickDefaultChatModel = { showGlobalChatModelPicker = true },
                        onPickDefaultHostModel = { showGlobalHostModelPicker = true },
                        onPickDefaultSpeechModel = { showGlobalSpeechModelPicker = true },
                        onPickDefaultPortraitMode = { showGlobalPortraitModePicker = true },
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

        val hubPreviewFiles = hubDropPreview?.files.orEmpty()
        val pngCount = hubPreviewFiles.count { !it.isDirectory && it.extension.equals("png", ignoreCase = true) }
        val jsonCount = hubPreviewFiles.count { !it.isDirectory && it.extension.equals("json", ignoreCase = true) }
        val hubDropPills = buildList {
            if (pngCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_images, pngCount), accent = true))
            }
            if (jsonCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.AutoStories, stringResource(Res.string.desktop_drop_pill_files, jsonCount), accent = true))
            }
        }
        DesktopDropOverlay(
            visible = hubDropPreview != null,
            icon = Icons.Rounded.UploadFile,
            title = stringResource(Res.string.desktop_drop_theater_hub_title),
            subtitle = stringResource(Res.string.desktop_drop_theater_hub_hint),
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

    TheaterPortraitModePickerSheet(
        show = showGlobalPortraitModePicker,
        title = stringResource(Res.string.theater_global_portrait_mode),
        selectedMode = state.defaultModels.portraitDisplayMode,
        followDefaultMode = null,
        onSelect = { mode -> mode?.let(vm::setDefaultPortraitDisplayMode) },
        onDismiss = { showGlobalPortraitModePicker = false },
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
                    viewerIsDirector = activeCloneTarget.perspectiveMode == "DIRECTOR",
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
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        .padding(top = 12.dp),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
            item(key = "rooms-section-header") {
                Text(
                    text = stringResource(Res.string.theater_section_all_rooms),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                )
            }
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

        item(key = "rooms-add-hint") {
            Text(
                text = stringResource(Res.string.theater_hub_add_hint),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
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
    var menuOpen by remember(room.sessionId) { mutableStateOf(false) }
    val isDirector = room.perspectiveMode == "DIRECTOR"
    val canCloneDraft = !(room.spoilerLocked && !isDirector) && !room.isGenerating
    val modeBadge = when {
        isDirector -> stringResource(Res.string.theater_badge_director)
        room.spoilerLocked -> stringResource(Res.string.theater_badge_player_locked)
        else -> stringResource(Res.string.theater_badge_player)
    }
    val modeIcon = when {
        isDirector -> Icons.Rounded.Visibility
        room.spoilerLocked -> Icons.Rounded.Lock
        else -> Icons.Rounded.VisibilityOff
    }
    val modeAccent = when {
        isDirector -> scheme.primary
        room.spoilerLocked -> domain.warning
        else -> domain.info
    }
    val scheduleText = stringResource(schedulingLabelRes(room.schedulingMode))
    val castStatusText = if (room.absentCount > 0) {
        stringResource(Res.string.theater_room_present_absent_count, room.presentCount, room.absentCount)
    } else {
        stringResource(Res.string.theater_room_present_count, room.presentCount)
    }
    val metaSegments = buildList {
        add(scheduleText)
        add(castStatusText)
        if (room.hasGuestAgent) add(stringResource(Res.string.theater_room_has_guest))
    }

    val isDark = scheme.background.luminance() < 0.5f
    val palette = rememberTheaterObsidianPalette()
    val hasBackdrop = room.backdropMedia.isNotEmpty()
    val cardBase = when {
        selected && isDark -> palette.selectedBubble
        selected -> scheme.primaryContainer.copy(alpha = 0.28f)
        isDark -> scheme.surfaceContainerLow
        else -> scheme.surfaceContainerLowest
    }
    val borderColor = when {
        selected -> scheme.primary.copy(alpha = if (isDark) 0.75f else 0.65f)
        room.isGenerating -> scheme.primary.copy(alpha = if (isDark) 0.55f else 0.50f)
        hasBackdrop -> if (isDark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.65f)
        else -> scheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.55f)
    }
    val badgeBacking = if (hasBackdrop) {
        cardBase.copy(alpha = if (isDark) 0.72f else 0.82f)
    } else {
        Color.Transparent
    }
    val timePillBg = if (isDark) {
        InfinityObsidianMenuContainer.copy(alpha = 0.66f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = 0.80f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theater_room_card_${room.sessionId}"),
        shape = InfinityShapeTokens.Large,
        color = cardBase,
        border = BorderStroke(if (selected) 1.25.dp else if (room.isGenerating) 1.dp else 0.75.dp, borderColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 104.dp)
                .clickable(role = Role.Button, onClick = onClick),
        ) {
            TheaterRoomCinemaBackdrop(
                media = room.backdropMedia,
                accentFallback = modeAccent,
                isDark = isDark,
                cardBase = cardBase,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                TheaterFixedWidthAvatarColumn(
                    items = room.participants.map {
                        TheaterAvatarSpec(it.id, it.name, it.avatarPath, it.avatarColor, it.kind == "GM")
                    },
                    ringColor = cardBase,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = room.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theater_room_title_${room.sessionId}"),
                        )
                        if (room.isGenerating) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(scheme.primary.copy(alpha = if (isDark) 0.18f else 0.11f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primary),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_hub_generating_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(InfinityShapeTokens.Capsule)
                                    .background(if (hasBackdrop) timePillBg else Color.Transparent)
                                    .padding(horizontal = if (hasBackdrop) 6.dp else 0.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = theaterRelativeTime(room.updatedAt),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (hasBackdrop) scheme.onSurface.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Box {
                            InfinityIconButton(
                                onClick = { menuOpen = true },
                                variant = InfinityIconButtonVariant.Ghost,
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = stringResource(Res.string.theater_room_more_cd),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            InfinityDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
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
                                        menuOpen = false
                                        onCloneDraft()
                                    },
                                )
                            }
                        }
                    }
                    val badgesScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(badgesScroll)
                            .horizontalScroll(badgesScroll),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.clip(InfinityShapeTokens.Capsule).background(badgeBacking)) {
                            TheaterTagBadge(text = modeBadge, accent = modeAccent, icon = modeIcon)
                        }
                        if (room.lorebooks.isNotEmpty()) {
                            val primaryBook = room.lorebooks.first().title
                            val bookLabel = if (room.lorebooks.size > 1) {
                                "$primaryBook +${room.lorebooks.size - 1}"
                            } else {
                                primaryBook
                            }
                            Box(modifier = Modifier.clip(InfinityShapeTokens.Capsule).background(badgeBacking)) {
                                TheaterTagBadge(
                                    text = bookLabel,
                                    accent = domain.success,
                                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                                )
                            }
                        }
                    }
                    InfinityMetaLine(
                        segments = metaSegments,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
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
                    } else null
                    Text(
                        text = liveStageText
                            ?: room.messagePreview?.takeIf(String::isNotBlank)
                            ?: stringResource(Res.string.theater_room_no_preview),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (liveStageText != null) scheme.primary else scheme.onSurfaceVariant,
                        fontWeight = if (liveStageText != null) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
    onPickDefaultPortraitMode: () -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "theater-global-models") {
            InfinitySettingsSection(
                title = stringResource(Res.string.theater_global_models_section),
                footer = stringResource(Res.string.theater_global_models_footer),
                bottomSpacing = 0.dp,
            ) {
                TheaterSelectRow(
                    icon = Icons.Rounded.SmartToy,
                    title = stringResource(Res.string.theater_global_chat_model),
                    value = chatModelLabel,
                    onClick = onPickDefaultChatModel,
                )
                InfinityGroupDivider()
                TheaterSelectRow(
                    icon = Icons.Rounded.Psychology,
                    title = stringResource(Res.string.theater_global_host_model),
                    value = hostModelLabel,
                    onClick = onPickDefaultHostModel,
                )
                InfinityGroupDivider()
                TheaterSelectRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = stringResource(Res.string.theater_global_speech_model),
                    value = speechModelLabel,
                    onClick = onPickDefaultSpeechModel,
                )
                InfinityGroupDivider()
                TheaterSelectRow(
                    icon = storyPortraitModeIcon(defaultModels.portraitDisplayMode),
                    title = stringResource(Res.string.theater_global_portrait_mode),
                    value = stringResource(storyPortraitModeLabelRes(defaultModels.portraitDisplayMode)),
                    onClick = onPickDefaultPortraitMode,
                )
            }
        }
        item(key = "personas-header") {
            Text(
                text = stringResource(Res.string.theater_section_personas),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }

        item(key = "personas-list") {
            val animationsEnabled = rememberAnimationsEnabled()
            if (personas.isEmpty()) {
                Text(
                    text = stringResource(Res.string.theater_empty_personas_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                BettboxListGroup(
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

        item(key = "lorebooks-header") {
            Text(
                text = stringResource(Res.string.theater_section_lorebooks),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 2.dp, top = 6.dp),
            )
        }

        item(key = "lorebooks-list") {
            val animationsEnabled = rememberAnimationsEnabled()
            if (lorebooks.isEmpty()) {
                Text(
                    text = stringResource(Res.string.theater_empty_lorebooks_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                BettboxListGroup(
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
