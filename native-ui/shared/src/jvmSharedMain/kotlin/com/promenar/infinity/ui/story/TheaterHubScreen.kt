package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.common.InfinityPageState
import com.promenar.infinity.ui.common.PageStateKind
import com.promenar.infinity.ui.common.PageStateScene
import com.promenar.infinity.resources.common_search_no_results
import com.promenar.infinity.resources.token_filter_clear
import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.theme.InfinityPureBlack
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.data.story.orchestration.StoryRoomBackdropItem
import com.promenar.infinity.data.story.catalog.StoryPortraitMediaKind
import com.promenar.infinity.resources.theater_lobby_enter
import com.promenar.infinity.resources.theater_lobby_resume
import com.promenar.infinity.resources.theater_lobby_stage_preview
import com.promenar.infinity.ui.chat.rememberMergedProviderModels

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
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
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.HomeNavigationRow
import com.promenar.infinity.ui.common.HomeNavigationGroup
import com.promenar.infinity.ui.common.HomeSectionLabel
import com.promenar.infinity.ui.common.LocalHomeBottomInset
import com.promenar.infinity.ui.common.FloatingList
import com.promenar.infinity.ui.common.floatingSelection
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.infinitySecondaryClick
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.rememberInfinityMenuTouch
import com.promenar.infinity.ui.theme.InfinityMotion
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
import com.promenar.infinity.resources.theater_global_speech_model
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
                    notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err), source = InfinityNoticeSource.THEATER)
                }
            }
        },
        onError = { err ->
            pagerScope.launch {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err), source = InfinityNoticeSource.THEATER)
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
                        notice?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.theater_import_success, title), source = InfinityNoticeSource.THEATER)
                    }
                },
                onError = { err ->
                    pagerScope.launch {
                        notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err), source = InfinityNoticeSource.THEATER)
                    }
                },
            )
        },
        onError = { err ->
            pagerScope.launch {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err), source = InfinityNoticeSource.THEATER)
            }
        },
    )

    val openRoom: (String) -> Unit = { id ->
        if (widePaneMode) onSelectRoomInPane(id) else onOpenRoomFullScreen(id)
    }

    val listPane: @Composable (Modifier, Boolean) -> Unit = { paneMod, inShelf ->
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

            BoxWithConstraints(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                val showCounts = maxWidth >= 300.dp * LocalDensity.current.fontScale
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(TheaterHubSubTab.ROOMS, stringResource(Res.string.theater_tab_rooms), count = state.totalRoomCount.takeIf { showCounts }),
                        InfinitySegment(TheaterHubSubTab.CHARACTERS, stringResource(Res.string.theater_tab_characters), count = state.characters.size.takeIf { showCounts }),
                        InfinitySegment(TheaterHubSubTab.SCENES, stringResource(Res.string.theater_tab_scenes), count = state.totalSceneCount.takeIf { showCounts }),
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
                beyondViewportPageCount = 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("theater_hub_pager"),
            ) { page ->
                FloatingList(Modifier.fillMaxSize()) {
                    when (subTabs[page]) {
                        TheaterHubSubTab.ROOMS -> TheaterRoomsListPane(
                            rooms = state.rooms,
                            isLoading = state.isLoading,
                            inShelf = inShelf,
                            onCreateRoom = onCreateRoom,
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
                            isLoading = state.isLoading,
                            inShelf = inShelf,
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
                                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: "无法打开资产工坊", source = InfinityNoticeSource.THEATER)
                                        }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        TheaterHubSubTab.SETTINGS -> TheaterSetupListPane(
                            previewMedia = (state.rooms.firstOrNull { it.sessionId == selectedRoomId }
                                ?: state.rooms.firstOrNull())?.backdropMedia.orEmpty(),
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
                            notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, pngCard.name), source = InfinityNoticeSource.THEATER)
                        } else {
                            vm.previewImportBytes(bytes, isPng = true) { err ->
                                pagerScope.launch {
                                    notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err), source = InfinityNoticeSource.THEATER)
                                }
                            }
                        }
                    }
                    jsonFile != null -> {
                        val bytes = withContext(Dispatchers.IO) {
                            runCatching { jsonFile.takeIf { it.length() <= 16L * 1024L * 1024L }?.readBytes() }.getOrNull()
                        }
                        if (bytes == null || bytes.isEmpty()) {
                            notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, jsonFile.name), source = InfinityNoticeSource.THEATER)
                        } else {
                            // 优先按角色卡 JSON 预览导入；不匹配角色卡结构时自动回落为世界书 JSON 导入。
                            vm.previewImportBytes(bytes, isPng = false) {
                                vm.importLorebookJson(
                                    json = bytes.toString(Charsets.UTF_8),
                                    onSuccess = { title ->
                                        pagerScope.launch {
                                            notice?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.theater_import_success, title), source = InfinityNoticeSource.THEATER)
                                        }
                                    },
                                    onError = { err ->
                                        pagerScope.launch {
                                            notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.theater_import_failed, err), source = InfinityNoticeSource.THEATER)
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
                            source = InfinityNoticeSource.THEATER,
                        )
                    }
                    else -> notice?.show(InfinityNoticeSeverity.WARNING, getString(Res.string.desktop_drop_notice_unsupported), source = InfinityNoticeSource.THEATER)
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
            val shelfWidth = when {
                maxWidth >= 1024.dp -> 420.dp
                maxWidth >= 712.dp -> 336.dp
                else -> 304.dp
            }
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
            val listPaneFractionState = animateFloatAsState(
                targetValue = if (showListPane) 1f else 0f,
                animationSpec = if (animationsEnabled) {
                    tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)
                } else {
                    snap()
                },
                label = "theater_list_pane_fraction",
            )
            val listPaneHidden by remember {
                derivedStateOf { !showListPane && listPaneFractionState.value <= 0.001f }
            }
            val parentMotionPaused = LocalMotionPaused.current
            Row(modifier = Modifier.fillMaxSize()) {
                // 固定宽左栏平移收放并在完全隐藏后零尺寸静音保活，避免 expandHorizontally 逐帧重排与销毁列表滚动状态。
                CompositionLocalProvider(LocalMotionPaused provides (parentMotionPaused || listPaneHidden)) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clipToBounds()
                            .focusProperties { canFocus = !listPaneHidden }
                            .then(
                                if (listPaneHidden) {
                                    Modifier.clearAndSetSemantics { hideFromAccessibility() }
                                } else {
                                    Modifier
                                },
                            )
                            .layout { measurable, constraints ->
                                if (listPaneHidden) return@layout layout(0, 0) {}
                                val fullWidthPx = (shelfWidth + 1.dp).roundToPx().coerceIn(0, constraints.maxWidth)
                                val placeable = measurable.measure(
                                    constraints.copy(minWidth = fullWidthPx, maxWidth = fullWidthPx),
                                )
                                val fraction = listPaneFractionState.value.coerceIn(0f, 1f)
                                val visibleWidth = (fullWidthPx * fraction).roundToInt().coerceIn(0, fullWidthPx)
                                layout(visibleWidth, placeable.height) {
                                    placeable.placeRelativeWithLayer(x = visibleWidth - fullWidthPx, y = 0) {
                                        alpha = fraction
                                    }
                                }
                            },
                    ) {
                        Row(modifier = Modifier.fillMaxHeight()) {
                            listPane(Modifier.width(shelfWidth), true)
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(scheme.outlineVariant.copy(alpha = 0.45f)),
                            )
                        }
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
                            // 首次快照未回包前保持静谧占位，避免冷启瞬闪空态文案。
                            if (!state.isLoading) {
                                InfinityPageState(
                                    scene = PageStateScene.Theater,
                                    kind = PageStateKind.Empty,
                                    title = stringResource(Res.string.theater_select_room_hint),
                                ) {
                                    InfinityButton(
                                        text = stringResource(Res.string.theater_action_new_room),
                                        onClick = onCreateRoom,
                                        variant = InfinityButtonVariant.AccentSurface,
                                        icon = Icons.Rounded.Add,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            listPane(Modifier.fillMaxWidth(), false)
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
    if (pending != null) {
        val pendingImportTitle = stringResource(Res.string.theater_import_preview_title, pending.decoded.card.name)
        InfinityBottomSheet(
            show = true,
            onDismiss = vm::dismissImportPreview,
            title = pendingImportTitle,
            height = InfinitySheetHeight.Content,
            centeredMaxWidth = 460.dp,
        ) {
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
                                            source = InfinityNoticeSource.THEATER,
                                        )
                                    }
                                },
                                onError = { err ->
                                    pagerScope.launch {
                                        notice?.show(
                                            InfinityNoticeSeverity.ERROR,
                                            getString(Res.string.theater_import_failed, err),
                                            source = InfinityNoticeSource.THEATER,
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
    if (showAgentImportSheet) {
        TheaterCompactOptionSheet(
            show = true,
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
                                            source = InfinityNoticeSource.THEATER,
                                        )
                                    }
                                },
                                onError = { err ->
                                    notice?.show(InfinityNoticeSeverity.ERROR, err, source = InfinityNoticeSource.THEATER)
                                },
                            )
                        },
                    )
                }
            }
        }
    }

    if (showPersonaEditorSheet) {
        TheaterPersonaEditorSheet(
            show = true,
            personaId = editingPersonaId,
            onDismiss = { showPersonaEditorSheet = false },
        )
    }

    if (showGlobalChatModelPicker) {
        TheaterModelPickerSheet(
            show = true,
            title = stringResource(Res.string.theater_global_chat_model),
            defaultLabel = stringResource(Res.string.theater_follow_system_chat_model),
            selectedModelId = state.defaultModels.chatModelId,
            models = chatModels,
            onSelect = vm::setDefaultChatModel,
            onDismiss = { showGlobalChatModelPicker = false },
        )
    }

    if (showGlobalHostModelPicker) {
        TheaterModelPickerSheet(
            show = true,
            title = stringResource(Res.string.theater_global_host_model),
            defaultLabel = stringResource(Res.string.theater_follow_room_model_plain),
            selectedModelId = state.defaultModels.hostModelId,
            models = chatModels,
            onSelect = vm::setDefaultHostModel,
            onDismiss = { showGlobalHostModelPicker = false },
        )
    }

    if (showGlobalSpeechModelPicker) {
        TheaterModelPickerSheet(
            show = true,
            title = stringResource(Res.string.theater_global_speech_model),
            defaultLabel = stringResource(Res.string.theater_follow_system_speech_model),
            selectedModelId = state.defaultModels.speechModelId,
            models = speechModels,
            onSelect = vm::setDefaultSpeechModel,
            onDismiss = { showGlobalSpeechModelPicker = false },
        )
    }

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
                                source = InfinityNoticeSource.THEATER,
                            )
                        }
                    },
                    onError = { err ->
                        notice?.show(InfinityNoticeSeverity.ERROR, err, source = InfinityNoticeSource.THEATER)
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
    isLoading: Boolean,
    inShelf: Boolean,
    onCreateRoom: () -> Unit,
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
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val narrow = maxWidth < 318.dp || LocalDensity.current.fontScale > 1.1f
        val cast = remember(rooms, narrow) { theaterLobbyCast(rooms.map { it.backdropMedia }, narrow) }
        Column {
            if (lorebookFilters.isNotEmpty()) {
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
                            label = { Text(filter.title, modifier = Modifier.widthIn(max = 130.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(top = 10.dp, bottom = 14.dp + LocalHomeBottomInset.current),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (rooms.isEmpty() && isLoading) {
                    item(key = "rooms-loading") {
                        Spacer(Modifier.height(12.dp))
                    }
                } else if (rooms.isEmpty()) {
                    item(key = "rooms-empty") {
                        if (!inShelf) {
                            if (selectedLorebookKey != null) {
                                InfinityPageState(
                                    scene = PageStateScene.Theater,
                                    kind = PageStateKind.NoResults,
                                    title = stringResource(Res.string.common_search_no_results),
                                    modifier = Modifier.fillParentMaxHeight(),
                                ) {
                                    InfinityButton(
                                        text = stringResource(Res.string.token_filter_clear),
                                        onClick = { onSelectLorebookFilter(null) },
                                        variant = InfinityButtonVariant.AccentSurface,
                                    )
                                }
                            } else {
                                InfinityPageState(
                                    scene = PageStateScene.Theater,
                                    kind = PageStateKind.Empty,
                                    title = stringResource(Res.string.theater_empty_rooms_title),
                                    detail = stringResource(Res.string.theater_empty_rooms_desc),
                                    modifier = Modifier.fillParentMaxHeight(),
                                ) {
                                    InfinityButton(
                                        text = stringResource(Res.string.theater_action_new_room),
                                        onClick = onCreateRoom,
                                        variant = InfinityButtonVariant.AccentSurface,
                                        icon = Icons.Rounded.Add,
                                    )
                                }
                            }
                        } else Surface(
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
                    itemsIndexed(rooms, key = { _, room -> room.sessionId }) { index, room ->
                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                                placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                                fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                            ),
                        ) {
                            TheaterRoomRow(
                                room = room,
                                lead = index == 0,
                                media = cast[index],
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
    }
}

@Composable
private fun TheaterRoomRow(
    lead: Boolean,
    media: List<StoryRoomBackdropItem>,
    room: StoryRoomOverviewItem,
    selected: Boolean,
    onClick: () -> Unit,
    onCloneDraft: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val animationsEnabled = rememberAnimationsEnabled()

    var menuOpen by remember(room.sessionId) { mutableStateOf(false) }
    var menuOpenedBySecondaryClick by remember(room.sessionId) { mutableStateOf(false) }
    val menuTouch = rememberInfinityMenuTouch()
    val hoverSource = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    val isFocused by cardInteraction.collectIsFocusedAsState()

    val isDirectorParticipation = room.participationMode == StoryParticipationMode.DIRECTOR
    val isDirector = isDirectorParticipation || room.perspectiveMode == "DIRECTOR"
    val canCloneDraft = !(room.spoilerLocked && !isDirector) && !room.isGenerating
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
    val hasBackdrop = media.isNotEmpty()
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
        selected || isFocused -> scheme.primary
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
    val darkDrape = lead && !hasBackdrop
    val ink = when {
        darkDrape -> InfinityPureWhite
        selected -> scheme.primary
        else -> scheme.onSurface
    }
    val muted = if (darkDrape) InfinityPureWhite.copy(alpha = .9f) else scheme.onSurfaceVariant
    val accent = if (darkDrape) InfinityPureWhite else scheme.primary
    val large = LocalDensity.current.fontScale > 1.1f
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
        shape = RoundedCornerShape(if (lead) 21.dp else 16.dp),
        color = cardBase,
        border = BorderStroke(if (selected || isFocused) 1.4.dp else 0.75.dp, borderColor),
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
            if (hasBackdrop) {
                TheaterRoomCinemaBackdrop(media, scheme.primary, isDark, cardBase, Modifier.matchParentSize())
            } else {
                TheaterLobbyDrape(room.sessionId, Modifier.matchParentSize(), lead)
            }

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

            val inset = if (lead) 17.dp else 16.dp
            val textFraction = if (hasBackdrop) .56f else .82f
            val preview = room.messagePreview?.takeIf { it.isNotBlank() }
            Column(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = if (lead) (if (large) 250.dp else 215.dp) else 105.dp)
                    .padding(horizontal = inset, vertical = if (lead) 14.dp else 11.dp),
                verticalArrangement = if (lead) Arrangement.SpaceBetween else Arrangement.SpaceEvenly,
            ) {
                if (lead) {
                    Row(
                        Modifier.fillMaxWidth(if (hasBackdrop) .67f else 1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Row(
                            Modifier.weight(1f, fill = false).background(accent.copy(alpha = .11f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(15.dp), tint = accent)
                            Text(
                                stringResource(if (preview == null) Res.string.theater_lobby_enter else Res.string.theater_lobby_resume),
                                color = accent, fontSize = 12.sp, lineHeight = 17.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            theaterRelativeTime(room.updatedAt), color = muted, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(
                    Modifier.fillMaxWidth(textFraction).heightIn(min = if (lead) 0.dp else 83.dp),
                    verticalArrangement = if (lead) Arrangement.spacedBy(6.dp) else Arrangement.SpaceEvenly,
                ) {
                    if (lead && room.lorebooks.isNotEmpty()) {
                        Text(
                            metaPrimaryText, color = accent, fontSize = 12.sp, lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            room.title, Modifier.weight(1f, fill = false).testTag("theater_room_title_${room.sessionId}"),
                            color = ink, fontWeight = FontWeight.SemiBold,
                            fontSize = if (lead) 24.sp else 16.sp, lineHeight = if (lead) 34.sp else 22.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (room.spoilerLocked) {
                            Icon(
                                Icons.Rounded.Lock, stringResource(Res.string.theater_badge_locked_short),
                                Modifier.size(14.dp), tint = muted,
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = liveStageText,
                        transitionSpec = {
                            if (animationsEnabled) fadeIn(tween(InfinityMotion.DurationShort)) togetherWith fadeOut(tween(InfinityMotion.DurationShort))
                            else EnterTransition.None togetherWith ExitTransition.None
                        },
                        label = "theater_room_excerpt",
                    ) { stage ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (stage != null) GenerationDots(dotSize = 4.dp, gap = 3.dp, lift = 2.dp)
                            val lines = if (lead && !large) 2 else 1
                            Text(
                                stage ?: preview ?: stringResource(Res.string.theater_room_no_preview),
                                color = if (stage != null) accent else muted,
                                fontSize = 13.sp, lineHeight = 18.sp,
                                minLines = lines, maxLines = lines, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = if (lead) 34.dp else 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!lead && room.lorebooks.isNotEmpty() && !large) {
                            Text(
                                metaPrimaryText, Modifier.weight(1f, fill = false), color = accent,
                                fontSize = 11.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinityMetaLine(
                            segments = listOf(perspectiveName, presenceText),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (lead) 12.sp else 11.sp),
                            color = muted, maxLines = 1,
                        )
                    }
                }
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = if (lead) 14.dp else 7.dp, bottom = if (lead) 12.dp else 8.dp)
                    .size(34.dp).background(scheme.surface.copy(alpha = .86f), CircleShape),
            ) {
                InfinityIconButton(
                    icon = Icons.Rounded.MoreHoriz, contentDescription = moreCd,
                    size = InfinityIconButtonSize.Compact, tint = scheme.onSurfaceVariant,
                    onClick = {
                        menuTouch.clear()
                        menuOpenedBySecondaryClick = false
                        menuOpen = true
                    },
                )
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
        }
    }
}

@Composable
private fun TheaterCharactersListPane(
    characters: List<CharacterCardEntity>,
    isLoading: Boolean,
    inShelf: Boolean,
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

    val motion = rememberAnimationsEnabled()
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        if (allTags.isNotEmpty()) {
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
                            label = { Text(tag, Modifier.widthIn(max = 130.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 10.dp, bottom = 26.dp + LocalHomeBottomInset.current),
        ) {
            if (characters.isEmpty() && isLoading) {
                item(key = "char-loading") {
                    Spacer(Modifier.height(12.dp))
                }
            } else if (characters.isEmpty()) {
                item(key = "char-empty") {
                    if (!inShelf) {
                        if (selectedTag != null) {
                            InfinityPageState(
                                scene = PageStateScene.Theater,
                                kind = PageStateKind.NoResults,
                                title = stringResource(Res.string.common_search_no_results),
                                modifier = Modifier.fillParentMaxHeight(),
                            ) {
                                InfinityButton(
                                    text = stringResource(Res.string.token_filter_clear),
                                    onClick = { onSelectTag(null) },
                                    variant = InfinityButtonVariant.AccentSurface,
                                )
                            }
                        } else {
                            InfinityPageState(
                                scene = PageStateScene.Theater,
                                kind = PageStateKind.Empty,
                                title = stringResource(Res.string.theater_empty_characters_title),
                                detail = stringResource(Res.string.theater_empty_characters_desc),
                                modifier = Modifier.fillParentMaxHeight(),
                            )
                        }
                    } else Surface(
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
                itemsIndexed(characters, key = { _, card -> card.id }) { index, card ->
                    val tags = remember(card.tagsJson) { parseCardTags(card.tagsJson) }
                    val manifest = remember(card.rawExtensionsJson) { card.portraitManifest() }
                    val portrait = manifest.resolveForMood(null)
                    val art = portrait?.posterPath?.takeIf(String::isNotBlank)
                        ?: portrait?.takeIf { it.mediaKind == StoryPortraitMediaKind.STATIC_IMAGE }?.path?.takeIf(String::isNotBlank)
                    val hero = index == 0 && art != null
                    val selected = card.id == selectedCharacterId
                    val title = when {
                        hero -> InfinityPureWhite
                        selected -> scheme.primary
                        else -> scheme.onSurface
                    }
                    val muted = if (hero) InfinityPureWhite.copy(.92f) else scheme.onSurfaceVariant
                    val summary = card.descriptionShort.ifBlank { card.description.lineSequence().firstOrNull().orEmpty() }
                        .ifBlank { stringResource(Res.string.theater_character_no_desc) }
                    val model = card.modelId?.takeIf(String::isNotBlank)?.let { resolveModelDisplayName(it, providerModels) }
                    val expressions = manifest.configuredExpressionMoods().size
                    val metadata = listOfNotNull(
                        model,
                        when {
                            portrait?.isDynamicMotion() == true -> stringResource(Res.string.theater_portrait_hub_meta_dynamic)
                            portrait != null -> stringResource(Res.string.theater_portrait_hub_meta_main)
                            else -> null
                        },
                        if (expressions > 0) stringResource(Res.string.theater_portrait_hub_meta_expr, expressions) else null,
                        card.voiceId?.takeIf(String::isNotBlank),
                    ) + tags.take(3)
                    val shape = RoundedCornerShape(if (hero) 22.dp else 15.dp)
                    Box(
                        Modifier.fillMaxWidth().animateItem(
                            fadeInSpec = if (motion) tween(InfinityMotion.DurationMedium) else null,
                            placementSpec = if (motion) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                            fadeOutSpec = if (motion) tween(InfinityMotion.DurationShort) else null,
                        ).padding(top = 2.dp, bottom = if (hero) 10.dp else 2.dp)
                            .floatingSelection(selected)
                            .clip(shape)
                            .then(if (hero && selected) Modifier.border(1.4.dp, scheme.primary, shape) else Modifier)
                            .infinityPointerHand().clickable(role = Role.Button) { onEditCharacter(card.id) },
                    ) {
                        if (hero && art != null) {
                            TheaterLobbyDrape(card.id, Modifier.matchParentSize(), true)
                            BoxWithConstraints(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                                val platformContext = LocalPlatformContext.current
                                val targetW = (constraints.maxWidth * 0.51f).toInt().coerceIn(1, 720)
                                val targetH = constraints.maxHeight.coerceIn(1, 720)
                                val heroRequest = remember(art, targetW, targetH, platformContext) {
                                    ImageRequest.Builder(platformContext)
                                        .data(File(art))
                                        .size(CoilSize(targetW, targetH))
                                        .crossfade(false)
                                        .build()
                                }
                                AsyncImage(
                                    model = heroRequest, contentDescription = null, contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter, modifier = Modifier.fillMaxHeight().fillMaxWidth(.51f),
                                )
                            }
                            Box(Modifier.matchParentSize()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, InfinityPureBlack.copy(.06f), InfinityPureBlack.copy(.84f))))
                                .background(Brush.horizontalGradient(listOf(InfinityPureBlack.copy(.52f), Color.Transparent))))
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = if (hero) 17.dp else 12.dp, vertical = if (hero) 17.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            if (!hero) {
                                TheaterActorAvatar(
                                    name = card.name, avatarPath = card.avatarPath?.takeIf(String::isNotBlank) ?: art,
                                    seed = card.id, size = 38.dp,
                                )
                            }
                            Column(
                                if (hero) Modifier.fillMaxWidth(.54f).heightIn(min = 201.dp) else Modifier.weight(1f),
                                verticalArrangement = if (hero) Arrangement.SpaceBetween else Arrangement.spacedBy(5.dp),
                            ) {
                                if (hero) {
                                    Row(
                                        Modifier.background(InfinityPureBlack.copy(.42f), CircleShape).padding(10.dp, 5.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Rounded.Person, null, Modifier.size(14.dp), tint = title)
                                        Text(
                                            tags.firstOrNull() ?: stringResource(Res.string.theater_tab_characters),
                                            color = title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(if (hero) 5.dp else 2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            card.name, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold,
                                            fontSize = if (hero) 24.sp else 14.sp, lineHeight = if (hero) 34.sp else 19.sp,
                                            color = title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                        if (card.secretNotes.isNotBlank()) {
                                            Icon(
                                                Icons.Rounded.Lock, stringResource(Res.string.theater_badge_has_secret),
                                                Modifier.size(13.dp), tint = if (hero) muted else domain.warning,
                                            )
                                        }
                                    }
                                    Text(
                                        summary, color = muted, fontSize = if (hero) 13.sp else 11.5.sp, lineHeight = if (hero) 18.sp else 16.sp,
                                        maxLines = if (hero) 2 else 1, overflow = TextOverflow.Ellipsis,
                                    )
                                    val fallback = stringResource(Res.string.theater_badge_npc)
                                    InfinityMetaLine(
                                        segments = metadata.ifEmpty { listOf(fallback) },
                                        style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1,
                                    )
                                }
                            }
                            if (!hero) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp), tint = muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TheaterSetupListPane(
    previewMedia: List<StoryRoomBackdropItem> = emptyList(),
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
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp + LocalHomeBottomInset.current),
    ) {
        item(key = "theater-global-stage-preview") {
            Box(Modifier.padding(horizontal = 12.dp)) { TheaterLobbyStagePreview(defaultModels, previewMedia) }
        }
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
            HomeNavigationGroup(
                title = stringResource(Res.string.theater_global_models_section),
            ) {
                HomeNavigationRow(
                    icon = Icons.Rounded.SmartToy,
                    title = stringResource(Res.string.theater_global_chat_model),
                    subtitle = chatModelLabel,
                    showChevron = true,
                    onClick = onPickDefaultChatModel,
                )
                HomeNavigationRow(
                    icon = Icons.Rounded.Psychology,
                    title = stringResource(Res.string.theater_global_host_model),
                    subtitle = hostModelLabel,
                    showChevron = true,
                    onClick = onPickDefaultHostModel,
                )
                HomeNavigationRow(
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
                    HomeSectionLabel(stringResource(Res.string.theater_section_personas))
                    Text(
                        text = stringResource(Res.string.theater_empty_personas_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                }
            } else {
                HomeNavigationGroup(
                    title = stringResource(Res.string.theater_section_personas),
                    modifier = if (animationsEnabled) {
                        Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
                    } else {
                        Modifier
                    },
                ) {
                    personas.forEach { persona ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(15.dp))
                                .infinityPointerHand()
                                .clickable(role = Role.Button) { onEditPersona(persona.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    HomeSectionLabel(stringResource(Res.string.theater_section_lorebooks))
                    Text(
                        text = stringResource(Res.string.theater_empty_lorebooks_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
                    )
                }
            } else {
                HomeNavigationGroup(
                    title = stringResource(Res.string.theater_section_lorebooks),
                    modifier = if (animationsEnabled) {
                        Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
                    } else {
                        Modifier
                    },
                ) {
                    lorebooks.forEach { book ->
                        val isSelected = selectedLorebookId != null && book.id == selectedLorebookId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .floatingSelection(isSelected)
                                .clip(RoundedCornerShape(15.dp))
                                .infinityPointerHand()
                                .clickable(role = Role.Button) { onEditLorebook(book.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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

@Composable
private fun TheaterLobbyStagePreview(defaults: StoryDefaultModels, media: List<StoryRoomBackdropItem>) {
    val scheme = MaterialTheme.colorScheme
    val motion = rememberAnimationsEnabled()
    val stage = media.firstOrNull { !it.isPortrait }
    val actor = media.firstOrNull { it.isPortrait }
    val tone = if (scheme.background.luminance() < .5f) InfinityPureBlack else InfinityPureWhite
    Crossfade(
        targetState = Triple(defaults.portraitDisplayMode, defaults.sceneBackdropMode, defaults.sceneScrimLevel),
        modifier = Modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(20.dp)).background(scheme.surfaceContainerHigh),
        animationSpec = if (motion) tween(220) else snap(),
        label = "theater_lobby_stage_preview",
    ) { (mode, scene, level) ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val platformContext = LocalPlatformContext.current
            val density = LocalDensity.current
            val stageW = constraints.maxWidth.coerceIn(1, 960)
            val stageH = constraints.maxHeight.coerceIn(1, 480)
            if (scene != StorySceneBackdropMode.OFF) {
                if (stage != null) {
                    val stageRequest = remember(stage.path, stageW, stageH, platformContext) {
                        ImageRequest.Builder(platformContext)
                            .data(File(stage.path))
                            .size(CoilSize(stageW, stageH))
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(stageRequest, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                } else {
                    TheaterLobbyDrape("stage", Modifier.matchParentSize(), true)
                }
                val opacity = when (level) {
                    StorySceneScrimLevel.IMMERSIVE -> .04f
                    StorySceneScrimLevel.BALANCED -> .25f
                    StorySceneScrimLevel.READABLE -> .57f
                }
                Box(Modifier.matchParentSize().background(tone.copy(alpha = opacity)))
                if (scene == StorySceneBackdropMode.TOP_AMBIENT) {
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, scheme.surfaceContainerHigh))))
                }
            }
            if (actor != null && mode != StoryPortraitDisplayMode.OFF) {
                val width = when (mode) {
                    StoryPortraitDisplayMode.INLINE_CARD -> 48.dp
                    StoryPortraitDisplayMode.CARD_BACKDROP -> 99.dp
                    else -> 78.dp
                }
                val card = mode != StoryPortraitDisplayMode.AMBIENT
                val actorW = with(density) { width.roundToPx() }.coerceIn(1, 480)
                val actorRequest = remember(actor.path, actorW, stageH, platformContext) {
                    ImageRequest.Builder(platformContext)
                        .data(File(actor.path))
                        .size(CoilSize(actorW, stageH))
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    actorRequest, null, Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, top = 8.dp, bottom = if (card) 8.dp else 0.dp)
                        .width(width).fillMaxHeight().then(if (card) Modifier.clip(RoundedCornerShape(10.dp)).background(scheme.surface.copy(.74f)) else Modifier),
                    alignment = Alignment.TopCenter, contentScale = ContentScale.Crop,
                )
            }
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to InfinityPureBlack.copy(.74f), .60f to Color.Transparent)))
            Text(
                stringResource(Res.string.theater_lobby_stage_preview), Modifier.align(Alignment.CenterStart).padding(start = 20.dp).fillMaxWidth(.66f),
                style = MaterialTheme.typography.headlineMedium, color = InfinityPureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
