@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.story

import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import com.promenar.infinity.ui.common.rememberPlatformImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.story.catalog.StoryPlayerInputMode
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.STORY_DEFAULT_SCENE_VIEW
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.context.StoryContextUsageSummary
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState
import com.promenar.infinity.data.story.orchestration.StoryQuickChoice
import com.promenar.infinity.data.story.orchestration.StoryRecoverableFailure
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshot
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ChatViewModel
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.chat.ContextUsagePanel
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.LocalComposerIslandStyle
import com.promenar.infinity.ui.chat.TouchLockButton
import com.promenar.infinity.ui.chat.TouchLockDialog
import com.promenar.infinity.ui.chat.TouchLockPhase
import com.promenar.infinity.ui.chat.TouchLockUiState
import com.promenar.infinity.ui.chat.liveClockText
import com.promenar.infinity.ui.common.BackdropSource
import com.promenar.infinity.ui.common.FrostedChromeBackdropLayer
import com.promenar.infinity.ui.common.FrostedChromeRole
import com.promenar.infinity.ui.common.FrostedTopBar
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityInlineFailureStrip
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinityPaneTags
import com.promenar.infinity.ui.common.InfinityPopover
import com.promenar.infinity.ui.common.InfinityPopoverAlign
import com.promenar.infinity.ui.common.InfinityPopoverSide
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.LocalInfinityInspectorLayout
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.common.pressFeedback
import com.promenar.infinity.ui.common.rememberFrostedChromeMaterial
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import com.promenar.infinity.ui.common.reportInfinityNoticeHeaderBottom
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.TouchLockUnlock
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.status_strip_ignore
import com.promenar.infinity.resources.chat_context_percentage
import com.promenar.infinity.resources.chat_context_usage_title
import com.promenar.infinity.resources.chat_inspector_collapse
import com.promenar.infinity.resources.chat_inspector_expand
import com.promenar.infinity.resources.chat_inspector_restore_width
import com.promenar.infinity.resources.chat_inspector_widen
import com.promenar.infinity.resources.theater_composer_hint_director_cue
import com.promenar.infinity.resources.theater_composer_hint_narrator
import com.promenar.infinity.resources.theater_composer_hint_private
import com.promenar.infinity.resources.theater_composer_hint_private_intent
import com.promenar.infinity.resources.theater_composer_hint_private_pick
import com.promenar.infinity.resources.theater_composer_hint_private_settle
import com.promenar.infinity.resources.theater_composer_hint_private_settle_intent
import com.promenar.infinity.resources.theater_composer_hint_public
import com.promenar.infinity.resources.theater_composer_hint_public_intent
import com.promenar.infinity.resources.theater_composer_mode_director_cue
import com.promenar.infinity.resources.theater_composer_mode_director_cue_desc
import com.promenar.infinity.resources.theater_composer_mode_narrator
import com.promenar.infinity.resources.theater_composer_mode_narrator_desc
import com.promenar.infinity.resources.theater_composer_mode_private
import com.promenar.infinity.resources.theater_composer_mode_public
import com.promenar.infinity.resources.theater_composer_narrator_auto_relay
import com.promenar.infinity.resources.theater_participation_director
import com.promenar.infinity.resources.theater_context_usage_cd
import com.promenar.infinity.resources.theater_header_external_badge
import com.promenar.infinity.resources.theater_header_spoiler_locked_short
import com.promenar.infinity.resources.theater_host_display_name
import com.promenar.infinity.resources.theater_input_mode_intent
import com.promenar.infinity.resources.theater_input_mode_prose
import com.promenar.infinity.resources.theater_input_mode_toggle_cd
import com.promenar.infinity.resources.theater_inspector_tab_cast
import com.promenar.infinity.resources.theater_inspector_tab_graph
import com.promenar.infinity.resources.theater_inspector_tab_settings
import com.promenar.infinity.resources.theater_inspector_tab_state
import com.promenar.infinity.resources.theater_inspector_tab_studio
import com.promenar.infinity.resources.theater_list_pane_collapse_cd
import com.promenar.infinity.resources.theater_list_pane_expand_cd
import com.promenar.infinity.resources.theater_menu_clone_draft
import com.promenar.infinity.resources.theater_menu_clone_safe_badge
import com.promenar.infinity.resources.theater_menu_conclude_unlock
import com.promenar.infinity.resources.theater_menu_delete_room
import com.promenar.infinity.resources.theater_menu_rename_room
import com.promenar.infinity.resources.theater_menu_reset_draft
import com.promenar.infinity.resources.theater_menu_room_settings
import com.promenar.infinity.resources.theater_menu_switch_director
import com.promenar.infinity.resources.theater_menu_switch_player
import com.promenar.infinity.resources.theater_narrator_advance_cd
import com.promenar.infinity.resources.theater_narrator_display_name
import com.promenar.infinity.resources.theater_background_task_running
import com.promenar.infinity.resources.theater_background_task_failed
import com.promenar.infinity.resources.theater_portrait_clear_view_cd
import com.promenar.infinity.resources.theater_portrait_mode_cd
import com.promenar.infinity.resources.theater_portrait_mode_follow_default
import com.promenar.infinity.resources.theater_portrait_mode_title
import com.promenar.infinity.resources.theater_private_settle_chip
import com.promenar.infinity.resources.theater_private_settle_chip_short
import com.promenar.infinity.resources.theater_quick_choice_cd
import com.promenar.infinity.resources.theater_recovery_detail_committed
import com.promenar.infinity.resources.theater_recovery_detail_uncommitted
import com.promenar.infinity.resources.theater_recovery_dismiss_cd
import com.promenar.infinity.resources.theater_recovery_retry_action
import com.promenar.infinity.resources.theater_recovery_title_generic
import com.promenar.infinity.resources.theater_recovery_title_stage_actor
import com.promenar.infinity.resources.theater_recovery_title_stage_character
import com.promenar.infinity.resources.theater_recovery_title_stage_host_planning
import com.promenar.infinity.resources.theater_recovery_title_stage_host_settlement
import com.promenar.infinity.resources.theater_recovery_title_stage_intent
import com.promenar.infinity.resources.theater_recovery_title_stage_narrator
import com.promenar.infinity.resources.theater_rehearsal_section_title
import com.promenar.infinity.resources.theater_room_actions_header
import com.promenar.infinity.resources.theater_room_inspector_cd
import com.promenar.infinity.resources.theater_room_more_cd
import com.promenar.infinity.resources.theater_scene_clear_active
import com.promenar.infinity.resources.theater_scene_default_view
import com.promenar.infinity.resources.theater_scene_manage_in_studio
import com.promenar.infinity.resources.theater_stage_present_short
import com.promenar.infinity.resources.theater_sync_queue_add_cd
import com.promenar.infinity.resources.theater_sync_queue_send_cd
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 剧场检视器五个页签的统一图标。 */
internal fun TheaterInspectorTab.stageIcon(): ImageVector = when (this) {
    TheaterInspectorTab.STATE -> Icons.Rounded.Dashboard
    TheaterInspectorTab.CAST -> Icons.Rounded.Groups
    TheaterInspectorTab.STUDIO -> Icons.Rounded.Palette
    TheaterInspectorTab.GRAPH -> Icons.Rounded.Hub
    TheaterInspectorTab.SETTINGS -> Icons.Rounded.Tune
}

/** 剧场检视器五个页签的短标题资源。 */
internal fun TheaterInspectorTab.stageLabelRes(): StringResource = when (this) {
    TheaterInspectorTab.STATE -> Res.string.theater_inspector_tab_state
    TheaterInspectorTab.CAST -> Res.string.theater_inspector_tab_cast
    TheaterInspectorTab.STUDIO -> Res.string.theater_inspector_tab_studio
    TheaterInspectorTab.GRAPH -> Res.string.theater_inspector_tab_graph
    TheaterInspectorTab.SETTINGS -> Res.string.theater_inspector_tab_settings
}

/** 汇总后台异步任务运行/异常态，用于顶栏与检视器角标。 */
internal data class TheaterBackgroundSignal(
    val running: Boolean,
    val failed: Boolean,
)

internal fun resolveTheaterBackgroundSignal(
    snapshot: StoryRoomSnapshot?,
    status: StoryRoomBackgroundStatus,
): TheaterBackgroundSignal {
    val cfg = snapshot?.roomConfig ?: return TheaterBackgroundSignal(running = false, failed = false)
    val states = buildList {
        if (cfg.ragEnabled) {
            add(status.memoryEmbedding.state)
            add(status.loreIndexing.state)
        }
        if (cfg.graphEnabled) {
            add(status.graphExtraction.state)
        }
        add(status.rollingSummary.state)
    }
    val running = StoryBackgroundStageState.RUNNING in states
    val failed = !running && StoryBackgroundStageState.FAILED in states
    return TheaterBackgroundSignal(running = running, failed = failed)
}

private enum class StageHeaderAction { None, Clear, Lock }

/** 副行按“首项、分隔符、下一项”排布。首屏余量不足时，连同分隔符整项移至可横滑区。 */
@Composable
private fun TheaterStageStatusLine(content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    var viewport by remember { mutableIntStateOf(0) }
    val fade = 12.dp
    Layout(
        content = content,
        modifier = Modifier.fillMaxWidth()
            .onSizeChanged { viewport = it.width }
            .horizontalFadingEdges(scroll, length = fade)
            .horizontalScroll(scroll),
    ) { children, constraints ->
        val slots = children.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = constraints.minWidth.takeIf { it > 0 } ?: viewport
        val full = slots.sumOf { it.width }
        val stop = width - fade.roundToPx()
        val offsets = IntArray(slots.size)
        var x = 0
        for (index in slots.indices) {
            if (index % 2 == 1 && full > width && x < width) {
                val group = slots[index].width + (slots.getOrNull(index + 1)?.width ?: 0)
                if (x + group > stop) x = width
            }
            offsets[index] = x
            x += slots[index].width
        }
        val height = slots.maxOfOrNull { it.height } ?: 0
        layout(maxOf(x, constraints.minWidth), maxOf(height, constraints.minHeight)) {
            slots.forEachIndexed { index, slot -> slot.placeRelative(offsets[index], 0) }
        }
    }
}

/**
 * 剧场舞台顶栏：1:1 复刻 ChatScreen 的 FrostedTopBar + Material3 TopAppBar 结构。
 * 副行采用极简排版状态行（调度 · 世界书 · 外部资料 · 防剧透锁），告别彩色外框标签堆叠；
 * 接入 reportInfinityNoticeHeaderBottom 确保顶部通知胶囊永不遮挡顶栏。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TheaterStageTopBar(
    backdrop: BackdropSource?,
    title: String,
    snapshot: StoryRoomSnapshot?,
    isDirectorView: Boolean,
    isSpoilerLocked: Boolean,
    showDivider: Boolean,
    showBackButton: Boolean,
    listPaneExpanded: Boolean?,
    onToggleListPane: (() -> Unit)?,
    onNavigateBack: () -> Unit,
    wideInspectorMode: Boolean,
    isGenerating: Boolean,
    backgroundSignal: TheaterBackgroundSignal,
    showClearViewButton: Boolean,
    hasPresentHost: Boolean,
    onToggleClearView: () -> Unit,
    onRenameRoom: () -> Unit,
    onSelectScheduling: (StoryScheduling) -> Unit,
    onOpenLorebooksSettings: () -> Unit,
    onOpenExternalKnowledgeSettings: () -> Unit,
    onOpenStudioInspector: () -> Unit = {},
    onSelectActiveScene: (bindingId: String?, viewId: String?, syncCast: Boolean) -> Unit = { _, _, _ -> },
    onTogglePerspective: () -> Unit,
    onLockTouch: () -> Unit,
    onOpenPortraitInspector: () -> Unit,
    onOpenRoomSettings: () -> Unit,
    onRequestUnlock: () -> Unit,
    onRequestDeleteRoom: () -> Unit,
    onRequestCloneRoom: () -> Unit = {},
    onRequestResetRoom: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val haptics = LocalInfinityHaptics.current
    var optionsMenuOpen by remember { mutableStateOf(false) }
    var schedulingMenuOpen by remember { mutableStateOf(false) }
    var sceneMenuOpen by remember { mutableStateOf(false) }

    val dividerAlpha by animateFloatAsState(
        targetValue = if (showDivider) 1f else 0f,
        animationSpec = tween(150),
        label = "theater_top_divider",
    )
    val topBarChrome = rememberFrostedChromeMaterial(FrostedChromeRole.TOP_BAR)
    val hasStatusLine = snapshot != null
    val compactTitle = !wideInspectorMode && (LocalDensity.current.fontScale > 1.15f || title.length > 12)
    val displayTitle = if (compactTitle) title.substringAfterLast('·').trimStart().ifBlank { title } else title
    val supportsTouchLock = !wideInspectorMode && !LocalPlatformCapabilities.current.isDesktop
    val showTouchLock = supportsTouchLock && isGenerating
    val animate = rememberAnimationsEnabled() && !LocalInspectionMode.current

    FrostedTopBar(source = backdrop) {
        Column(Modifier.statusBarsPadding()) {
            Column(Modifier.reportInfinityNoticeHeaderBottom(gap = 8.dp)) {
                Box {
                    TopAppBar(
                        expandedHeight = if (hasStatusLine) 64.dp else 56.dp,
                        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        navigationIcon = {
                            when {
                                showBackButton -> InfinityBackButton(onClick = onNavigateBack)
                                onToggleListPane != null -> {
                                    val expanded = listPaneExpanded == true
                                    InfinityIconButton(
                                        onClick = onToggleListPane,
                                        variant = InfinityIconButtonVariant.Ghost,
                                        size = InfinityIconButtonSize.Standard,
                                        contentDescription = stringResource(
                                            if (expanded) Res.string.theater_list_pane_collapse_cd
                                            else Res.string.theater_list_pane_expand_cd,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = if (expanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                                            contentDescription = null,
                                            tint = scheme.onSurface,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                else -> Spacer(Modifier.width(4.dp))
                            }
                        },
                        title = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // 与 ChatTopBar 保持 1:1 视觉间距：主标题保留 30dp 热区并贴底对齐、副行保留 24dp 热区并贴顶对齐（视觉空隙约 3dp）
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = if (hasStatusLine) 30.dp else 48.dp)
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = stringResource(Res.string.theater_menu_rename_room),
                                            onClick = onRenameRoom,
                                        )
                                        .padding(bottom = if (hasStatusLine) 1.dp else 0.dp),
                                    contentAlignment = if (hasStatusLine) Alignment.BottomStart else Alignment.CenterStart,
                                ) {
                                    InfinityHeaderTitle(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = scheme.onSurface,
                                        modifier = Modifier.fillMaxWidth().then(
                                            if (displayTitle == title) Modifier else Modifier.semantics { contentDescription = title },
                                        ),
                                    )
                                }
                                if (snapshot != null) {
                                    TheaterStageStatusLine {
                                        val metaStyle = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum")
                                        var renderedAny = false

                                        @Composable
                                        fun metaSep() {
                                            if (renderedAny) {
                                                Box(
                                                    modifier = Modifier
                                                        .heightIn(min = 24.dp)
                                                        .padding(top = 2.dp),
                                                    contentAlignment = Alignment.TopStart,
                                                ) {
                                                    Text(
                                                        text = " $InfinityMetaSeparator ",
                                                        style = metaStyle,
                                                        color = scheme.outline,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                            renderedAny = true
                                        }

                                        val isDirectorParticipation = snapshot.isDirectorParticipation
                                        if (isDirectorParticipation) {
                                            metaSep()
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 24.dp)
                                                    .padding(top = 2.dp),
                                                contentAlignment = Alignment.TopStart,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.MovieFilter,
                                                        contentDescription = null,
                                                        tint = scheme.tertiary,
                                                        modifier = Modifier.size(12.dp),
                                                    )
                                                    Text(
                                                        text = stringResource(Res.string.theater_participation_director),
                                                        style = metaStyle,
                                                        color = scheme.tertiary,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                        }

                                        // 防剧透锁定时前置提醒；扮演模式下切换上帝视角不插入副行文字以免整段横跳
                                        if (!isDirectorParticipation && isSpoilerLocked && !isDirectorView) {
                                            metaSep()
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 24.dp)
                                                    .clickable(role = Role.Button, onClick = onRequestUnlock)
                                                    .padding(top = 2.dp),
                                                contentAlignment = Alignment.TopStart,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lock,
                                                        contentDescription = null,
                                                        tint = domain.warning,
                                                        modifier = Modifier.size(12.dp),
                                                    )
                                                    Text(
                                                        text = stringResource(Res.string.theater_header_spoiler_locked_short),
                                                        style = metaStyle,
                                                        color = domain.warning,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                        }

                                        metaSep()
                                        Box {
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 24.dp)
                                                    .clickable(role = Role.Button, onClick = { schedulingMenuOpen = true })
                                                    .padding(top = 2.dp),
                                                contentAlignment = Alignment.TopStart,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = scheme.onSurfaceVariant,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Text(
                                                        text = stringResource(schedulingLabelRes(snapshot.room.schedulingMode)),
                                                        style = metaStyle,
                                                        color = scheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                            InfinityDropdownMenu(
                                                expanded = schedulingMenuOpen,
                                                onDismissRequest = { schedulingMenuOpen = false },
                                                minWidth = 188.dp,
                                            ) {
                                                val schedulings = buildList {
                                                    if (hasPresentHost) add(StoryScheduling.GM_LED)
                                                    add(StoryScheduling.NATURAL)
                                                    add(StoryScheduling.MANUAL)
                                                    add(StoryScheduling.ROUND_ROBIN)
                                                }
                                                schedulings.forEach { mode ->
                                                    InfinityMenuItem(
                                                        text = { Text(stringResource(schedulingLabelRes(mode.name))) },
                                                        selected = snapshot.room.schedulingMode == mode.name,
                                                        onClick = {
                                                            schedulingMenuOpen = false
                                                            onSelectScheduling(mode)
                                                        },
                                                    )
                                                }
                                            }
                                        }

                                        val activeScene = snapshot.scenes.firstOrNull { it.id == snapshot.activeSceneBindingId }
                                        if (activeScene != null || snapshot.scenes.isNotEmpty()) {
                                            metaSep()
                                            val activeManifest = remember(activeScene?.manifestJson) { activeScene?.manifest() }
                                            val activeViewLabel = remember(activeManifest, snapshot.activeSceneViewId) {
                                                snapshot.activeSceneViewId
                                                    ?.takeUnless { it == STORY_DEFAULT_SCENE_VIEW }
                                                    ?.let { vid -> activeManifest?.views?.firstOrNull { it.id == vid }?.label }
                                            }
                                            val sceneChipSegments = when {
                                                activeScene == null -> listOf(stringResource(Res.string.theater_scene_manage_in_studio))
                                                !activeViewLabel.isNullOrBlank() -> listOf(activeScene.name, activeViewLabel)
                                                else -> listOf(activeScene.name)
                                            }
                                            Box {
                                                Box(
                                                    modifier = Modifier
                                                        .heightIn(min = 24.dp)
                                                        .clickable(role = Role.Button) { sceneMenuOpen = true }
                                                        .padding(top = 2.dp),
                                                    contentAlignment = Alignment.TopStart,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Landscape,
                                                            contentDescription = null,
                                                            tint = if (activeScene != null) scheme.primary else scheme.onSurfaceVariant,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                        InfinityMetaLine(
                                                            segments = sceneChipSegments,
                                                            style = metaStyle,
                                                            color = if (activeScene != null) scheme.primary else scheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Rounded.ExpandMore,
                                                            contentDescription = null,
                                                            tint = if (activeScene != null) scheme.primary.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                    }
                                                }
                                                InfinityDropdownMenu(
                                                    expanded = sceneMenuOpen,
                                                    onDismissRequest = { sceneMenuOpen = false },
                                                    minWidth = 216.dp,
                                                ) {
                                                    snapshot.scenes.forEach { scene ->
                                                        val sceneManifest = scene.manifest()
                                                        val isCurrentScene = scene.id == snapshot.activeSceneBindingId
                                                        val isDefaultViewSelected = isCurrentScene &&
                                                            (snapshot.activeSceneViewId.isNullOrBlank() || snapshot.activeSceneViewId == STORY_DEFAULT_SCENE_VIEW)
                                                        InfinityMenuItem(
                                                            leadingIcon = {
                                                                Icon(Icons.Rounded.Landscape, contentDescription = null, modifier = Modifier.size(17.dp))
                                                            },
                                                            text = {
                                                                if (sceneManifest.views.isNotEmpty()) {
                                                                    InfinityMetaLine(
                                                                        segments = listOf(scene.name, stringResource(Res.string.theater_scene_default_view)),
                                                                        style = MaterialTheme.typography.bodyMedium,
                                                                        color = MaterialTheme.colorScheme.onSurface,
                                                                        maxLines = 1,
                                                                    )
                                                                } else {
                                                                    Text(
                                                                        text = scene.name,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                }
                                                            },
                                                            selected = isDefaultViewSelected,
                                                            onClick = {
                                                                sceneMenuOpen = false
                                                                onSelectActiveScene(scene.id, STORY_DEFAULT_SCENE_VIEW, true)
                                                            },
                                                        )
                                                        sceneManifest.views.forEach { viewSlot ->
                                                            val isViewSelected = isCurrentScene && snapshot.activeSceneViewId == viewSlot.id
                                                            InfinityMenuItem(
                                                                text = {
                                                                    InfinityMetaLine(
                                                                        segments = listOf(scene.name, viewSlot.label),
                                                                        style = MaterialTheme.typography.bodyMedium,
                                                                        color = MaterialTheme.colorScheme.onSurface,
                                                                        maxLines = 1,
                                                                    )
                                                                },
                                                                selected = isViewSelected,
                                                                onClick = {
                                                                    sceneMenuOpen = false
                                                                    onSelectActiveScene(scene.id, viewSlot.id, true)
                                                                },
                                                            )
                                                        }
                                                    }
                                                    if (activeScene != null) {
                                                        InfinityMenuDivider()
                                                        InfinityMenuItem(
                                                            leadingIcon = {
                                                                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(17.dp))
                                                            },
                                                            text = { Text(stringResource(Res.string.theater_scene_clear_active)) },
                                                            onClick = {
                                                                sceneMenuOpen = false
                                                                onSelectActiveScene(null, null, false)
                                                            },
                                                        )
                                                    }
                                                    InfinityMenuDivider()
                                                    InfinityMenuItem(
                                                        leadingIcon = {
                                                            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(17.dp))
                                                        },
                                                        text = { Text(stringResource(Res.string.theater_scene_manage_in_studio)) },
                                                        onClick = {
                                                            sceneMenuOpen = false
                                                            onOpenStudioInspector()
                                                        },
                                                    )
                                                }
                                            }
                                        }

                                        val loreInfos = snapshot.lorebookInfos
                                        if (loreInfos.isNotEmpty()) {
                                            metaSep()
                                            val firstTitle = loreInfos.first().title
                                            val loreLabel = if (loreInfos.size > 1) "$firstTitle +${loreInfos.size - 1}" else firstTitle
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 24.dp)
                                                    .clickable(role = Role.Button, onClick = onOpenLorebooksSettings)
                                                    .padding(top = 2.dp),
                                                contentAlignment = Alignment.TopStart,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                        contentDescription = null,
                                                        tint = scheme.onSurfaceVariant,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Text(
                                                        text = loreLabel,
                                                        style = metaStyle,
                                                        color = scheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                        }

                                        val extCfg = snapshot.roomConfig.externalKnowledge
                                        val extCount = if (extCfg.enabled) {
                                            maxOf(snapshot.externalMountDiagnostics.size, extCfg.totalMountCount())
                                        } else {
                                            0
                                        }
                                        if (extCount > 0) {
                                            metaSep()
                                            Box(
                                                modifier = Modifier
                                                    .heightIn(min = 24.dp)
                                                    .clickable(role = Role.Button, onClick = onOpenExternalKnowledgeSettings)
                                                    .padding(top = 2.dp),
                                                contentAlignment = Alignment.TopStart,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                                                        contentDescription = null,
                                                        tint = scheme.onSurfaceVariant,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Text(
                                                        text = stringResource(Res.string.theater_header_external_badge, extCount),
                                                        style = metaStyle,
                                                        color = scheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            // 手机的清屏和触摸锁共用一个固定槽位，生成期间仍可从更多菜单清屏。
                            if (supportsTouchLock || showClearViewButton) {
                                Crossfade(
                                    targetState = when {
                                        showTouchLock -> StageHeaderAction.Lock
                                        showClearViewButton -> StageHeaderAction.Clear
                                        else -> StageHeaderAction.None
                                    },
                                    modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                                    animationSpec = tween(if (animate) InfinityMotion.DurationShort else 0),
                                    label = "剧场顶栏操作",
                                ) { action ->
                                    when (action) {
                                        StageHeaderAction.Lock -> TouchLockButton(
                                            onLock = onLockTouch,
                                            iconSize = 22.dp,
                                            tint = scheme.onSurface,
                                        )
                                        StageHeaderAction.Clear -> InfinityIconButton(
                                            onClick = onToggleClearView,
                                            variant = InfinityIconButtonVariant.Ghost,
                                            size = InfinityIconButtonSize.Standard,
                                            contentDescription = stringResource(Res.string.theater_portrait_clear_view_cd),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Visibility,
                                                contentDescription = null,
                                                tint = scheme.onSurface,
                                                modifier = Modifier.size(21.dp),
                                            )
                                        }
                                        StageHeaderAction.None -> Unit
                                    }
                                }
                            }
                            if (!wideInspectorMode) {
                                // 窄屏面板入口：1:1 复刻 ChatScreen PanelHubButton 视觉语汇，点按直开 93% 熏黑毛玻璃抽屉
                                val hubInteraction = remember { MutableInteractionSource() }
                                val hubCd = stringResource(Res.string.theater_room_inspector_cd)
                                Box(
                                    modifier = Modifier
                                        .size(InfinitySpacing.MinimumTouchTarget)
                                        .clickable(
                                            interactionSource = hubInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = {
                                                haptics.toggle(true)
                                                onOpenPortraitInspector()
                                            },
                                        )
                                        .semantics { contentDescription = hubCd },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.size(36.dp)
                                            .background(scheme.primary.copy(alpha = 0.065f), CircleShape)
                                            .pressFeedback(hubInteraction, CircleShape),
                                    )
                                    Box {
                                        Icon(
                                            imageVector = Icons.Rounded.SpaceDashboard,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        when {
                                            backgroundSignal.failed -> Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 2.dp, y = (-2).dp)
                                                    .size(8.dp)
                                                    .background(scheme.error, CircleShape),
                                            )
                                            backgroundSignal.running || isGenerating -> Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 2.dp, y = (-2).dp)
                                                    .size(8.dp)
                                                    .background(scheme.primary, CircleShape),
                                            )
                                            isDirectorView -> Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 2.dp, y = (-2).dp)
                                                    .size(6.dp)
                                                    .background(scheme.primary, CircleShape),
                                            )
                                        }
                                    }
                                }
                            }
                            Box {
                                InfinityIconButton(
                                    onClick = { optionsMenuOpen = true },
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Standard,
                                    contentDescription = stringResource(Res.string.theater_room_more_cd),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = null,
                                        tint = scheme.onSurface,
                                    )
                                }
                                InfinityDropdownMenu(
                                    expanded = optionsMenuOpen,
                                    onDismissRequest = { optionsMenuOpen = false },
                                    alignToAnchorEnd = true,
                                    minWidth = 196.dp,
                                ) {
                                    InfinityMenuHeader(stringResource(Res.string.theater_room_actions_header))
                                    if (showTouchLock && showClearViewButton) {
                                        InfinityMenuItem(
                                            text = { Text(stringResource(Res.string.theater_portrait_clear_view_cd)) },
                                            leadingIcon = { Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                optionsMenuOpen = false
                                                onToggleClearView()
                                            },
                                        )
                                    }
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_menu_rename_room)) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            optionsMenuOpen = false
                                            onRenameRoom()
                                        },
                                    )
                                    val isDirectorParticipation = snapshot?.isDirectorParticipation == true
                                    if (!isDirectorParticipation) {
                                        if (isSpoilerLocked && !isDirectorView) {
                                            InfinityMenuItem(
                                                text = { Text(stringResource(Res.string.theater_menu_conclude_unlock)) },
                                                leadingIcon = { Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                onClick = {
                                                    optionsMenuOpen = false
                                                    onRequestUnlock()
                                                },
                                            )
                                        } else {
                                            InfinityMenuItem(
                                                text = {
                                                    Text(
                                                        stringResource(
                                                            if (isDirectorView) Res.string.theater_menu_switch_player
                                                            else Res.string.theater_menu_switch_director,
                                                        ),
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        if (isDirectorView) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                },
                                                onClick = {
                                                    optionsMenuOpen = false
                                                    onTogglePerspective()
                                                },
                                            )
                                        }
                                    }
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_menu_room_settings)) },
                                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            optionsMenuOpen = false
                                            onOpenRoomSettings()
                                        },
                                    )
                                    val canCloneRoom = !(isSpoilerLocked && !isDirectorView) && !isGenerating
                                    val canResetRoom = snapshot?.room?.spoilerLocked != true && !isGenerating
                                    InfinityMenuDivider()
                                    InfinityMenuHeader(stringResource(Res.string.theater_rehearsal_section_title))
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_menu_clone_draft)) },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        trailingIcon = {
                                            TheaterTagBadge(
                                                text = stringResource(Res.string.theater_menu_clone_safe_badge),
                                                accent = domain.success,
                                            )
                                        },
                                        enabled = canCloneRoom,
                                        onClick = {
                                            optionsMenuOpen = false
                                            onRequestCloneRoom()
                                        },
                                    )
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_menu_reset_draft)) },
                                        leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        enabled = canResetRoom,
                                        destructive = true,
                                        onClick = {
                                            optionsMenuOpen = false
                                            onRequestResetRoom()
                                        },
                                    )
                                    InfinityMenuDivider()
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_menu_delete_room)) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        destructive = true,
                                        onClick = {
                                            optionsMenuOpen = false
                                            onRequestDeleteRoom()
                                        },
                                    )
                                }
                            }
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = topBarChrome.edgeDivider,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .alpha(dividerAlpha),
                    )
                }
            }
        }
    }
}

/**
 * 剧场底部悬浮输入区（对齐已确认原型 theater-solid-tactile-v1）：
 * - 浮岛外上方：12dp 厚实实底黑曜石指令卡片砖 + 暂存同步队列条（日常 0 占用）；
 * - 浮岛顶部一体化舞台托槽（Docked Deck Header）：通过 ChatComposerIslandShell(topContent) 内聚角色软方砖与 0.5dp 发丝线，杜绝透明椭圆浮压滚动正文；
 * - 浮岛底部工具栏：10dp 实底软方控件，三栏窄舞台下「立绘模式」自适应收拢为 34dp 有界图标钮，零挤压零裁切。
 */
@Composable
internal fun TheaterStageComposerDock(
    sessionKey: String?,
    presentActors: List<SessionParticipantEntity>,
    hasPresentHost: Boolean,
    quickChoices: List<StoryQuickChoice>,
    quickChoicesVisible: Boolean,
    composerMode: TheaterComposerMode,
    inputMode: StoryPlayerInputMode,
    draftText: String,
    privateTargetIds: Set<String>,
    cueParticipantId: String?,
    settleWorldEffects: Boolean,
    queuedSyncActions: List<TheaterQueuedSyncAction>,
    isGenerating: Boolean,
    isCompressing: Boolean,
    contextUsage: StoryContextUsageSummary?,
    runDockTitle: String,
    runStartedAtMs: Long?,
    isRetrying: Boolean,
    effectivePortraitMode: StoryPortraitDisplayMode,
    roomPortraitModeOverride: StoryPortraitDisplayMode?,
    defaultPortraitMode: StoryPortraitDisplayMode,
    onDraftChange: (String) -> Unit,
    onModeChange: (TheaterComposerMode) -> Unit,
    onToggleInputMode: () -> Unit,
    onTogglePrivateTarget: (String) -> Unit,
    onToggleSettleWorldEffects: () -> Unit,
    onCueActor: (String) -> Unit,
    onTriggerNarratorAdvance: () -> Unit,
    onEnqueueSyncAction: () -> Unit,
    onEditQueuedSyncAction: (String) -> Unit,
    onRemoveQueuedSyncAction: (String) -> Unit,
    onOpenSyncManageSheet: () -> Unit,
    onCompactContextNow: () -> Unit,
    onOpenCastInspector: () -> Unit,
    onOpenRunInspector: () -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onSelectQuickChoice: (StoryQuickChoice) -> Unit,
    onLongPressQuickChoice: (StoryQuickChoice) -> Unit,
    onSend: () -> Unit,
    onCancelRun: () -> Unit,
    isDirectorParticipation: Boolean = false,
    narratorAutoRelay: Boolean = false,
    onToggleNarratorAutoRelay: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val animationsEnabled = rememberAnimationsEnabled()
    val hostLabel = stringResource(Res.string.theater_host_display_name)
    val privateNames = remember(presentActors, privateTargetIds, hostLabel) {
        presentActors
            .filter { it.id in privateTargetIds }
            .map { if (it.kind == "GM") hostLabel else it.displayName }
    }
    val isGmOnlyPrivate = remember(composerMode, presentActors, privateTargetIds) {
        composerMode == TheaterComposerMode.PRIVATE &&
            privateTargetIds.isNotEmpty() &&
            privateTargetIds.all { id -> presentActors.firstOrNull { it.id == id }?.kind == "GM" }
    }
    val supportsIntentMode = !isDirectorParticipation && (
        composerMode == TheaterComposerMode.PUBLIC ||
            (composerMode == TheaterComposerMode.PRIVATE && !isGmOnlyPrivate)
        )
    val effectiveIntentActive = supportsIntentMode && inputMode == StoryPlayerInputMode.INTENT
    var speechModeMenuOpen by remember { mutableStateOf(false) }
    var portraitModeMenuOpen by remember { mutableStateOf(false) }

    val placeholder = when (composerMode) {
        TheaterComposerMode.DIRECTOR_CUE -> stringResource(Res.string.theater_composer_hint_director_cue)
        TheaterComposerMode.PUBLIC -> stringResource(
            if (effectiveIntentActive) Res.string.theater_composer_hint_public_intent
            else Res.string.theater_composer_hint_public,
        )
        TheaterComposerMode.NARRATOR -> stringResource(Res.string.theater_composer_hint_narrator)
        TheaterComposerMode.PRIVATE -> when {
            privateNames.isEmpty() -> stringResource(Res.string.theater_composer_hint_private_pick)
            settleWorldEffects -> stringResource(
                if (effectiveIntentActive) Res.string.theater_composer_hint_private_settle_intent
                else Res.string.theater_composer_hint_private_settle,
                privateNames.joinToString("、"),
            )
            else -> stringResource(
                if (effectiveIntentActive) Res.string.theater_composer_hint_private_intent
                else Res.string.theater_composer_hint_private,
                privateNames.joinToString("、"),
            )
        }
    }
    val borderOverride = when {
        isGenerating && isRetrying -> BorderStroke(0.95.dp, domain.warning.copy(alpha = 0.48f))
        composerMode == TheaterComposerMode.DIRECTOR_CUE -> BorderStroke(1.25.dp, scheme.tertiary.copy(alpha = 0.50f))
        composerMode == TheaterComposerMode.PRIVATE -> BorderStroke(1.25.dp, scheme.primary.copy(alpha = 0.50f))
        composerMode == TheaterComposerMode.NARRATOR -> BorderStroke(1.25.dp, domain.warning.copy(alpha = 0.45f))
        composerMode == TheaterComposerMode.PUBLIC && effectiveIntentActive ->
            BorderStroke(0.95.dp, scheme.primary.copy(alpha = 0.34f))
        else -> null
    }

    val dark = domain.isDark
    val deckDivider = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val compactToolbar = maxWidth < 385.dp || (fontScale > 1.15f && maxWidth < 460.dp)
        val tightToolbar = maxWidth < 340.dp || (fontScale > 1.15f && maxWidth < 380.dp)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedVisibility(
                visible = !isDirectorParticipation && quickChoicesVisible && quickChoices.isNotEmpty() && !isGenerating,
                enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
                exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
            ) {
                TheaterStageQuickChoicesBar(
                    choices = quickChoices,
                    tight = compactToolbar,
                    enabled = !isGenerating,
                    onSelectChoice = onSelectQuickChoice,
                    onLongPressChoice = onLongPressQuickChoice,
                )
            }

            // 暂存同步队列条：仅扮演模式队列非空且未生成时平滑滑出，日常 0 占用
            AnimatedVisibility(
                visible = !isDirectorParticipation && queuedSyncActions.isNotEmpty() && !isGenerating,
                enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
                exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
            ) {
                TheaterSyncQueueTray(
                    queuedActions = queuedSyncActions,
                    presentActors = presentActors,
                    hostLabel = hostLabel,
                    onEditQueuedAction = onEditQueuedSyncAction,
                    onRemoveQueuedAction = onRemoveQueuedSyncAction,
                    onOpenManageSheet = onOpenSyncManageSheet,
                )
            }

            val totalSyncCount = queuedSyncActions.size + if (draftText.isNotBlank()) 1 else 0
            val canSubmitTurn = totalSyncCount > 0 && !isGenerating
            val showDockedDeck = !isGenerating && (composerMode != TheaterComposerMode.PRIVATE || presentActors.isNotEmpty())
            val theaterIslandStyle = LocalComposerIslandStyle.current.copy(
                corner = 20.dp,
                sendCorner = null,
                chipCorner = 10.dp,
            )
            val runHeaderBg = if (dark) InfinityPureWhite.copy(alpha = 0.03f) else scheme.surfaceContainerLow.copy(alpha = 0.72f)

            CompositionLocalProvider(LocalComposerIslandStyle provides theaterIslandStyle) {
                ChatComposerIslandShell(
                text = draftText,
                placeholder = placeholder,
                onTextChange = onDraftChange,
                canSubmit = canSubmitTurn,
                onSubmit = onSend,
                isGenerating = isGenerating,
                borderOverride = borderOverride,
                runDockVisible = isGenerating,
                runDockSessionKey = sessionKey,
                showRunDockStrip = false,
                placeholderSingleLine = true,
                compactTextTopPadding = true,
                toolbarHorizontalInset = 10.dp,
                toolbarBottomInset = 9.dp,
                textHorizontalInset = 10.dp,
                runDock = {
                    TheaterStageRunStatusStrip(
                        title = runDockTitle,
                        startedAtMs = runStartedAtMs,
                        isRetrying = isRetrying,
                        animationsEnabled = animationsEnabled,
                        deckHeaderBg = runHeaderBg,
                        deckDivider = deckDivider,
                        onOpenRunInspector = onOpenRunInspector,
                    )
                },
                topContent = {
                    AnimatedVisibility(
                        visible = showDockedDeck,
                        enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
                        exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TheaterStageCastRibbon(
                                presentActors = presentActors,
                                hostLabel = hostLabel,
                                hasPresentHost = hasPresentHost,
                                composerMode = composerMode,
                                privateTargetIds = privateTargetIds,
                                cueParticipantId = cueParticipantId,
                                settleWorldEffects = settleWorldEffects,
                                onCueActor = onCueActor,
                                onTriggerNarratorAdvance = onTriggerNarratorAdvance,
                                onTogglePrivateTarget = onTogglePrivateTarget,
                                onToggleSettleWorldEffects = onToggleSettleWorldEffects,
                                onOpenCastInspector = onOpenCastInspector,
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = deckDivider)
                        }
                    }
                },
            ) { islandMaterial ->
                val modeIcon = when (composerMode) {
                    TheaterComposerMode.DIRECTOR_CUE -> Icons.Rounded.MovieFilter
                    TheaterComposerMode.PUBLIC -> Icons.Rounded.Forum
                    TheaterComposerMode.PRIVATE -> Icons.Rounded.Lock
                    TheaterComposerMode.NARRATOR -> Icons.Rounded.Campaign
                }
                val modeLabel = when (composerMode) {
                    TheaterComposerMode.DIRECTOR_CUE -> stringResource(Res.string.theater_composer_mode_director_cue)
                    TheaterComposerMode.PUBLIC -> stringResource(Res.string.theater_composer_mode_public)
                    TheaterComposerMode.PRIVATE -> stringResource(Res.string.theater_composer_mode_private)
                    TheaterComposerMode.NARRATOR -> stringResource(Res.string.theater_composer_mode_narrator)
                }
                val modeAccent = when (composerMode) {
                    TheaterComposerMode.DIRECTOR_CUE -> scheme.tertiary
                    TheaterComposerMode.NARRATOR -> domain.warning
                    else -> scheme.primary
                }
                // 先为立绘切换留足空间，只有发言与输入方式参与横向滚动。
                val toolbarScroll = rememberScrollState()
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .horizontalFadingEdges(toolbarScroll)
                            .horizontalScroll(toolbarScroll),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box {
                            TheaterComposerToolControl(
                                icon = modeIcon,
                                label = modeLabel,
                                active = composerMode != TheaterComposerMode.PUBLIC,
                                trailingChevron = true,
                                accentOverride = modeAccent,
                                compact = tightToolbar,
                                onClick = { speechModeMenuOpen = true },
                            )
                            InfinityDropdownMenu(
                                expanded = speechModeMenuOpen,
                                onDismissRequest = { speechModeMenuOpen = false },
                                minWidth = 216.dp,
                            ) {
                                if (isDirectorParticipation) {
                                    InfinityMenuItem(
                                        text = {
                                            Column {
                                                Text(stringResource(Res.string.theater_composer_mode_director_cue), maxLines = 1, softWrap = false)
                                                Text(
                                                    text = stringResource(Res.string.theater_composer_mode_director_cue_desc),
                                                    style = InfinityTypography.labelSmall,
                                                    color = scheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.MovieFilter, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        selected = composerMode == TheaterComposerMode.DIRECTOR_CUE,
                                        onClick = {
                                            speechModeMenuOpen = false
                                            onModeChange(TheaterComposerMode.DIRECTOR_CUE)
                                        },
                                    )
                                    InfinityMenuItem(
                                        text = {
                                            Column {
                                                Text(stringResource(Res.string.theater_composer_mode_narrator), maxLines = 1, softWrap = false)
                                                Text(
                                                    text = stringResource(Res.string.theater_composer_mode_narrator_desc),
                                                    style = InfinityTypography.labelSmall,
                                                    color = scheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        selected = composerMode == TheaterComposerMode.NARRATOR,
                                        onClick = {
                                            speechModeMenuOpen = false
                                            onModeChange(TheaterComposerMode.NARRATOR)
                                        },
                                    )
                                } else {
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_composer_mode_public)) },
                                        leadingIcon = { Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        selected = composerMode == TheaterComposerMode.PUBLIC,
                                        onClick = {
                                            speechModeMenuOpen = false
                                            onModeChange(TheaterComposerMode.PUBLIC)
                                        },
                                    )
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_composer_mode_private)) },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        selected = composerMode == TheaterComposerMode.PRIVATE,
                                        onClick = {
                                            speechModeMenuOpen = false
                                            onModeChange(TheaterComposerMode.PRIVATE)
                                        },
                                    )
                                    InfinityMenuItem(
                                        text = { Text(stringResource(Res.string.theater_composer_mode_narrator)) },
                                        leadingIcon = { Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        selected = composerMode == TheaterComposerMode.NARRATOR,
                                        onClick = {
                                            speechModeMenuOpen = false
                                            onModeChange(TheaterComposerMode.NARRATOR)
                                        },
                                    )
                                }
                            }
                        }

                        if (composerMode == TheaterComposerMode.NARRATOR) {
                            val autoRelayLabel = stringResource(Res.string.theater_composer_narrator_auto_relay)
                            TheaterComposerToolControl(
                                icon = Icons.Rounded.PlayArrow,
                                label = autoRelayLabel,
                                active = narratorAutoRelay,
                                trailingChevron = false,
                                compact = tightToolbar,
                                enabled = !isGenerating,
                                onClick = onToggleNarratorAutoRelay,
                                modifier = Modifier.semantics {
                                    contentDescription = autoRelayLabel
                                    selected = narratorAutoRelay
                                },
                            )
                        } else if (!isDirectorParticipation) {
                            val inputModeToggleCd = stringResource(Res.string.theater_input_mode_toggle_cd)
                            TheaterComposerToolControl(
                                icon = if (effectiveIntentActive) Icons.Rounded.AutoAwesome else Icons.Rounded.EditNote,
                                label = stringResource(
                                    if (effectiveIntentActive) Res.string.theater_input_mode_intent
                                    else Res.string.theater_input_mode_prose,
                                ),
                                active = effectiveIntentActive,
                                trailingChevron = false,
                                compact = tightToolbar,
                                enabled = supportsIntentMode && !isGenerating,
                                onClick = onToggleInputMode,
                                modifier = Modifier.semantics {
                                    contentDescription = inputModeToggleCd
                                    selected = effectiveIntentActive
                                },
                            )
                        }
                    }

                    Box {
                        val portraitShort = stringResource(storyPortraitModeShortLabelRes(effectivePortraitMode))
                        val portraitCd = stringResource(Res.string.theater_portrait_mode_cd, portraitShort)
                        if (compactToolbar) {
                            TheaterComposerIconToolControl(
                                icon = storyPortraitModeIcon(effectivePortraitMode),
                                active = effectivePortraitMode != StoryPortraitDisplayMode.OFF,
                                contentDescription = portraitCd,
                                onClick = { portraitModeMenuOpen = true },
                            )
                        } else {
                            TheaterComposerToolControl(
                                icon = storyPortraitModeIcon(effectivePortraitMode),
                                label = portraitShort,
                                active = effectivePortraitMode != StoryPortraitDisplayMode.OFF,
                                trailingChevron = true,
                                onClick = { portraitModeMenuOpen = true },
                            )
                        }
                        InfinityDropdownMenu(
                            expanded = portraitModeMenuOpen,
                            onDismissRequest = { portraitModeMenuOpen = false },
                            minWidth = 214.dp,
                        ) {
                            InfinityMenuHeader(stringResource(Res.string.theater_portrait_mode_title))
                            StoryPortraitDisplayMode.entries.forEach { mode ->
                                InfinityMenuItem(
                                    text = { Text(stringResource(storyPortraitModeLabelRes(mode))) },
                                    leadingIcon = {
                                        Icon(storyPortraitModeIcon(mode), contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    selected = roomPortraitModeOverride == mode ||
                                        (roomPortraitModeOverride == null && effectivePortraitMode == mode),
                                    onClick = {
                                        portraitModeMenuOpen = false
                                        onUpdateRoomPortraitMode(mode)
                                    },
                                )
                            }
                            if (roomPortraitModeOverride != null) {
                                InfinityMenuDivider()
                                InfinityMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                Res.string.theater_portrait_mode_follow_default,
                                                stringResource(storyPortraitModeLabelRes(defaultPortraitMode)),
                                            ),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            storyPortraitModeIcon(defaultPortraitMode),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    selected = false,
                                    onClick = {
                                        portraitModeMenuOpen = false
                                        onUpdateRoomPortraitMode(null)
                                    },
                                )
                            }
                        }
                    }
                }

                if (contextUsage != null) {
                    TheaterStageContextUsageRingButton(
                        usage = contextUsage,
                        isGenerating = isGenerating,
                        isCompressing = isCompressing,
                        showPercentage = !compactToolbar && LocalInfinityInspectorLayout.current,
                        onManualCompact = onCompactContextNow,
                    )
                }

                if (!isDirectorParticipation) {
                    Spacer(Modifier.width(4.dp))

                    // A1 显式「加入本回合同步队列」圆形小图标按钮（紧邻发送键，有草稿即亮起）
                    val haptics = LocalInfinityHaptics.current
                    val canQueueDraft = draftText.isNotBlank() && !isGenerating
                    val queueAddCd = stringResource(Res.string.theater_sync_queue_add_cd)
                    val queueBtnFill = if (canQueueDraft) {
                        scheme.primary.copy(alpha = if (dark) 0.18f else 0.11f)
                    } else if (dark) {
                        scheme.surfaceContainerHigh
                    } else {
                        islandMaterial.chip
                    }
                    val queueBtnBorder = if (canQueueDraft) {
                        scheme.primary.copy(alpha = 0.48f)
                    } else if (dark) {
                        InfinityPureWhite.copy(alpha = 0.10f)
                    } else {
                        scheme.outlineVariant.copy(alpha = 0.50f)
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(queueBtnFill)
                            .border(0.65.dp, queueBtnBorder, CircleShape)
                            .clickable(enabled = canQueueDraft, role = Role.Button, onClickLabel = queueAddCd) {
                                haptics.perform(InfinityHapticEvent.SELECTION)
                                onEnqueueSyncAction()
                            }
                            .semantics { contentDescription = queueAddCd },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = null,
                            tint = if (canQueueDraft) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.50f),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                val syncSendCd = if (queuedSyncActions.isNotEmpty() && !isGenerating) {
                    stringResource(Res.string.theater_sync_queue_send_cd, totalSyncCount)
                } else {
                    null
                }
                Box(
                    modifier = if (syncSendCd != null) {
                        Modifier.semantics { contentDescription = syncSendCd }
                    } else {
                        Modifier
                    },
                ) {
                    GenerationStatusButton(
                        status = if (isGenerating) GenerationStatus.RECEIVING else GenerationStatus.IDLE,
                        onSend = onSend,
                        onStop = onCancelRun,
                        onDismissError = {},
                        enabled = totalSyncCount > 0,
                        isModelSelected = true,
                    )
                    if (queuedSyncActions.isNotEmpty() && !isGenerating && totalSyncCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(scheme.inverseSurface)
                                .border(1.2.dp, scheme.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = totalSyncCount.toString(),
                                style = InfinityTypography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 10.sp),
                                color = scheme.inverseOnSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun TheaterStageRunStatusStrip(
    title: String,
    startedAtMs: Long?,
    isRetrying: Boolean,
    animationsEnabled: Boolean,
    deckHeaderBg: Color,
    deckDivider: Color,
    onOpenRunInspector: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val inspection = LocalInspectionMode.current
    val motionVisible = LocalWorkspaceVisible.current && !LocalMotionPaused.current
    var elapsedSec by remember(startedAtMs) {
        mutableIntStateOf(
            if (startedAtMs != null) {
                ((System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) / 1000L).toInt()
            } else 0,
        )
    }
    LaunchedEffect(startedAtMs, motionVisible) {
        if (startedAtMs == null || !motionVisible) return@LaunchedEffect
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) / 1000L).toInt()
            delay(1000L)
        }
    }
    val dotAlphaState = if (animationsEnabled && !inspection && motionVisible) {
        val transition = rememberInfiniteTransition(label = "theater_run_dot")
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "theater_run_dot_alpha",
        )
    } else {
        null
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(deckHeaderBg)
                .heightIn(min = 38.dp)
                .clickable(role = Role.Button, onClick = onOpenRunInspector)
                .padding(start = 10.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = dotAlphaState?.value ?: 1f }
                    .clip(CircleShape)
                    .background(if (isRetrying) domain.warning else scheme.primary),
            )
            Text(
                text = title,
                style = InfinityTypography.labelMedium,
                color = scheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (startedAtMs != null) {
                Text(
                    text = liveClockText(elapsedSec.toLong()),
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = deckDivider)
    }
}

/**
 * 时间线末尾的回合断点恢复条（对齐已确认原型 unified-failure-notice-v1）：
 * 随消息流自然滚动（绝不钉死底栏），直接复用全站统一内联失败条单行紧凑模式，保留已完成回复与「重试 / 忽略」操作。
 */
@Composable
internal fun TheaterStageFailureRecoveryRow(
    failure: StoryRecoverableFailure,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current

    val title = when (failure.stage) {
        StoryLiveStage.HOST_PLANNING -> stringResource(Res.string.theater_recovery_title_stage_host_planning)
        StoryLiveStage.HOST_SETTLEMENT -> stringResource(Res.string.theater_recovery_title_stage_host_settlement)
        StoryLiveStage.NARRATOR -> stringResource(Res.string.theater_recovery_title_stage_narrator)
        StoryLiveStage.PLAYER_INTENT_EXPANSION -> stringResource(Res.string.theater_recovery_title_stage_intent)
        StoryLiveStage.CHARACTER, StoryLiveStage.PRIVATE_HOST -> {
            val speaker = failure.speakerName?.takeIf(String::isNotBlank)
            if (speaker != null) {
                stringResource(Res.string.theater_recovery_title_stage_actor, speaker)
            } else {
                stringResource(Res.string.theater_recovery_title_stage_character)
            }
        }
        else -> stringResource(Res.string.theater_recovery_title_generic)
    }
    val detail = if (failure.inputAlreadyCommitted) {
        stringResource(Res.string.theater_recovery_detail_committed, failure.errorMessage)
    } else {
        stringResource(Res.string.theater_recovery_detail_uncommitted, failure.errorMessage)
    }
    val retryLabel = stringResource(Res.string.theater_recovery_retry_action)
    val ignoreLabel = stringResource(Res.string.status_strip_ignore)

    InfinityInlineFailureStrip(
        icon = Icons.Rounded.ErrorOutline,
        title = title,
        detail = detail,
        modifier = modifier,
        onSwipeDismiss = onDismiss,
        inlineTrailingActions = {
            InfinityStripActionButton(
                text = retryLabel,
                onClick = {
                    haptics.perform(InfinityHapticEvent.SELECTION)
                    onRetry()
                },
                tone = InfinityStripActionTone.Primary,
                icon = Icons.Rounded.Refresh,
            )
            InfinityStripActionButton(
                text = ignoreLabel,
                onClick = {
                    haptics.perform(InfinityHapticEvent.SELECTION)
                    onDismiss()
                },
                tone = InfinityStripActionTone.QuietDismiss,
            )
        },
    )
}

@Composable
private fun TheaterComposerToolControl(
    icon: ImageVector,
    label: String,
    active: Boolean,
    trailingChevron: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentOverride: Color? = null,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    val shape = InfinityShapeTokens.Chip
    val activeAccent = accentOverride ?: scheme.primary
    val bg = when {
        active -> activeAccent.copy(alpha = if (dark) 0.18f else 0.12f)
        dark -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLow
    }
    val border = when {
        active -> activeAccent.copy(alpha = 0.42f)
        dark -> InfinityPureWhite.copy(alpha = 0.10f)
        else -> scheme.outlineVariant.copy(alpha = 0.50f)
    }
    val fg = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.42f)
        active -> activeAccent
        else -> scheme.onSurface
    }
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .border(if (active) 0.75.dp else 0.55.dp, border, shape)
            .clickable(enabled = enabled, role = Role.Button) {
                haptics.perform(InfinityHapticEvent.SELECTION)
                onClick()
            }
            .padding(horizontal = if (compact) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!compact) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            style = InfinityTypography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
        if (trailingChevron) {
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = fg.copy(alpha = 0.75f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun TheaterComposerIconToolControl(
    icon: ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    val shape = InfinityShapeTokens.Chip
    val bg = when {
        active -> scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f)
        dark -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerLow
    }
    val border = when {
        active -> scheme.primary.copy(alpha = 0.42f)
        dark -> InfinityPureWhite.copy(alpha = 0.10f)
        else -> scheme.outlineVariant.copy(alpha = 0.50f)
    }
    val fg = if (active) scheme.primary else scheme.onSurfaceVariant
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .background(bg)
            .border(if (active) 0.75.dp else 0.55.dp, border, shape)
            .clickable(role = Role.Button, onClickLabel = contentDescription) {
                haptics.perform(InfinityHapticEvent.SELECTION)
                onClick()
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TheaterStageQuickChoicesBar(
    tight: Boolean,
    choices: List<StoryQuickChoice>,
    enabled: Boolean,
    onSelectChoice: (StoryQuickChoice) -> Unit,
    onLongPressChoice: (StoryQuickChoice) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    val scroll = rememberScrollState()
    val tileShape = RoundedCornerShape(12.dp)
    val tileFill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val tileBorder = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.55f)
    val compact = LocalDensity.current.fontScale > 1.15f || tight
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalFadingEdges(scroll)
            .horizontalScroll(scroll)
            .padding(start = 2.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        choices.forEach { choice ->
            val choiceCd = stringResource(Res.string.theater_quick_choice_cd, choice.label)
            Surface(
                shape = tileShape,
                color = tileFill,
                border = BorderStroke(0.75.dp, tileBorder),
                modifier = Modifier
                    .clip(tileShape)
                    .combinedClickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClick = { onSelectChoice(choice) },
                        onLongClick = {
                            haptics.perform(InfinityHapticEvent.SELECTION)
                            onLongPressChoice(choice)
                        },
                    )
                    .semantics { contentDescription = choiceCd },
            ) {
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .padding(start = 6.dp, end = if (compact) 9.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(scheme.primary.copy(alpha = 0.85f)),
                    )
                    if (!compact) Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = choice.label,
                        style = InfinityTypography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 1:1 复刻 ChatScreen 上下文占用圆环按钮与向上弹出面板（复用 ContextUsagePanel）。 */
@Composable
private fun TheaterStageContextUsageRingButton(
    usage: StoryContextUsageSummary,
    isGenerating: Boolean,
    isCompressing: Boolean,
    showPercentage: Boolean,
    onManualCompact: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val anchor = rememberInfinityPopoverAnchor()
    var showPanel by remember { mutableStateOf(false) }
    var expandedSections by remember { mutableStateOf(setOf("system_prompt", "conversation")) }

    val maxTokens = usage.maxTokens.coerceAtLeast(1)
    val progress = (usage.usedTokens.toFloat() / maxTokens).coerceIn(0f, 1f)
    val percentage = (progress * 100f).roundToInt()
    val threshold = usage.autoCompactionThreshold.toFloat().coerceIn(0.5f, 0.95f)
    val indicatorColor = if (progress > threshold) scheme.tertiary else scheme.primary
    val cd = stringResource(Res.string.theater_context_usage_cd) + " $percentage%"

    val tokenIndicatorState = remember(usage, isGenerating) {
        ChatViewModel.TokenIndicatorState(
            used = usage.usedTokens,
            max = maxTokens,
            autoCompactionThreshold = usage.autoCompactionThreshold,
            isGenerating = isGenerating,
            keepRecentTurns = usage.keepRecentMessages,
            categories = usage.categories,
        )
    }

    Row(
        modifier = Modifier
            .height(36.dp)
            .infinityPopoverAnchor(anchor)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                if (!anchor.consumeRecentDismiss()) {
                    if (!showPanel) haptics.perform(InfinityHapticEvent.SELECTION)
                    showPanel = !showPanel
                }
            }
            .semantics { contentDescription = cd }
            .dimOnPress(interaction)
            .widthIn(min = if (showPercentage) 40.dp else 32.dp)
            .padding(horizontal = if (showPercentage) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        ContextCircularIndicator(
            progress = progress,
            color = indicatorColor,
            modifier = Modifier.size(18.dp),
        )
        if (showPercentage) {
            Text(
                text = stringResource(Res.string.chat_context_percentage, percentage),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    InfinityPopover(
        show = showPanel,
        anchor = anchor,
        onDismissRequest = { showPanel = false },
        side = InfinityPopoverSide.Above,
        align = InfinityPopoverAlign.Auto,
        width = 320.dp,
        title = stringResource(Res.string.chat_context_usage_title),
    ) {
        ContextUsagePanel(
            state = tokenIndicatorState,
            isCompressing = isCompressing,
            expandedSections = expandedSections,
            onToggleSection = { id ->
                expandedSections = if (id in expandedSections) expandedSections - id else expandedSections + id
            },
            onManualSummary = {
                showPanel = false
                onManualCompact()
            },
        )
    }
}

@Composable
private fun TheaterStageCastRibbon(
    presentActors: List<SessionParticipantEntity>,
    hostLabel: String,
    hasPresentHost: Boolean,
    composerMode: TheaterComposerMode,
    privateTargetIds: Set<String>,
    cueParticipantId: String?,
    settleWorldEffects: Boolean,
    onCueActor: (String) -> Unit,
    onTriggerNarratorAdvance: () -> Unit,
    onTogglePrivateTarget: (String) -> Unit,
    onToggleSettleWorldEffects: () -> Unit,
    onOpenCastInspector: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    val scroll = rememberScrollState()
    val deckHeaderBg = if (dark) InfinityPureWhite.copy(alpha = 0.03f) else scheme.surfaceContainerLow.copy(alpha = 0.72f)
    val neutralFill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val neutralBorder = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.50f)
    val chipShape = InfinityShapeTokens.Chip
    val isPrivateMode = composerMode == TheaterComposerMode.PRIVATE
    val npcActors = remember(presentActors) { presentActors.filter { it.kind != "GM" } }
    val displayActors = remember(presentActors, npcActors, isPrivateMode) {
        if (isPrivateMode) {
            presentActors.sortedBy { if (it.kind == "GM") 0 else 1 }
        } else {
            npcActors
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(deckHeaderBg)
            .padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(scroll)
                .horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 公开/旁白模式：首位固定为内置「旁白」软方砖（点击 = 主持人静默结算 + 旁白推进剧情）
            if (!isPrivateMode) {
                val narratorLabel = stringResource(Res.string.theater_narrator_display_name)
                val narratorCd = stringResource(Res.string.theater_narrator_advance_cd)
                val narratorFill = scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f)
                val narratorBorder = scheme.primary.copy(alpha = 0.42f)
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(chipShape)
                        .background(narratorFill)
                        .border(0.75.dp, narratorBorder, chipShape)
                        .clickable(role = Role.Button, onClickLabel = narratorCd) {
                            haptics.perform(InfinityHapticEvent.SELECTION)
                            onTriggerNarratorAdvance()
                        }
                        .semantics { contentDescription = narratorCd }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = narratorLabel,
                        style = InfinityTypography.labelMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            displayActors.forEach { seat ->
                val isGm = seat.kind == "GM"
                val accent = theaterActorAccent(seat.id, seat.profile().avatarColor.takeUnless { isGm }, isGm = isGm)
                val selected = if (isPrivateMode) {
                    seat.id in privateTargetIds
                } else {
                    seat.id == cueParticipantId
                }
                val chipFill = when {
                    selected && isPrivateMode -> scheme.primary.copy(alpha = if (dark) 0.20f else 0.12f)
                    selected -> accent.copy(alpha = if (dark) 0.20f else 0.12f)
                    else -> neutralFill
                }
                val chipBorder = when {
                    selected && isPrivateMode -> scheme.primary.copy(alpha = 0.48f)
                    selected -> accent.copy(alpha = 0.48f)
                    else -> neutralBorder
                }
                val textColor = when {
                    selected && isPrivateMode -> scheme.primary
                    selected -> accent
                    else -> scheme.onSurface
                }

                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(chipShape)
                        .background(chipFill)
                        .border(if (selected) 0.75.dp else 0.55.dp, chipBorder, chipShape)
                        .clickable(role = Role.Button) {
                            haptics.select(selected)
                            if (isPrivateMode) {
                                onTogglePrivateTarget(seat.id)
                            } else {
                                onCueActor(seat.id)
                            }
                        }
                        .padding(start = 5.dp, end = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    TheaterActorAvatar(
                        name = if (isGm) hostLabel else seat.displayName,
                        avatarPath = if (isGm) null else seat.avatarPath,
                        avatarColor = if (isGm) null else seat.profile().avatarColor,
                        seed = seat.id,
                        isGm = isGm,
                        size = 20.dp,
                    )
                    if (selected && isPrivateMode) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    Text(
                        text = if (isGm) hostLabel else seat.displayName.substringAfter('·'),
                        style = InfinityTypography.labelMedium,
                        color = textColor,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        if (isPrivateMode && hasPresentHost) {
            val settleFill = if (settleWorldEffects) {
                scheme.primary.copy(alpha = if (dark) 0.20f else 0.12f)
            } else {
                neutralFill
            }
            val settleBorder = if (settleWorldEffects) {
                scheme.primary.copy(alpha = 0.48f)
            } else {
                neutralBorder
            }
            val settleFg = if (settleWorldEffects) scheme.primary else scheme.onSurfaceVariant
            val settleDesc = stringResource(Res.string.theater_private_settle_chip)
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(chipShape)
                    .background(settleFill)
                    .border(if (settleWorldEffects) 0.75.dp else 0.55.dp, settleBorder, chipShape)
                    .clickable(role = Role.Button, onClickLabel = settleDesc) {
                        haptics.toggle(!settleWorldEffects)
                        onToggleSettleWorldEffects()
                    }
                    .semantics {
                        contentDescription = settleDesc
                        this.selected = settleWorldEffects
                    }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = settleFg,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = stringResource(Res.string.theater_private_settle_chip_short),
                    style = InfinityTypography.labelMedium,
                    color = settleFg,
                    fontWeight = if (settleWorldEffects) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            val castLabel = stringResource(Res.string.theater_stage_present_short, npcActors.size)
            Box(
                modifier = Modifier
                    .height(30.dp)
                    .clip(chipShape)
                    .background(
                        if (dark) scheme.surfaceContainerHighest.copy(alpha = 0.75f)
                        else scheme.surfaceContainerHigh,
                    )
                    .clickable(role = Role.Button, onClick = onOpenCastInspector)
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = castLabel,
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

// =================================================================================================
// 1:1 复刻 ChatInspector 三形态毛玻璃检视器：宽屏悬浮卡 + 边缘条 + 竖屏 93% 熏黑毛玻璃上滑抽屉
// =================================================================================================

private val StageInspectorCorner = 20.dp
private val StageInspectorStripCorner = 24.dp

@Composable
internal fun TheaterStageInspectorCard(
    activeTab: TheaterInspectorTab,
    onSelectTab: (TheaterInspectorTab) -> Unit,
    widened: Boolean,
    onToggleWiden: () -> Unit,
    onCollapse: () -> Unit,
    backgroundSignal: TheaterBackgroundSignal,
    floating: Boolean,
    frosted: Boolean,
    backdrop: BackdropSource?,
    onLockTouch: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val paneLabel = stringResource(Res.string.theater_room_inspector_cd)
    val haptics = LocalInfinityHaptics.current
    val useFrosted = floating || frosted
    val chrome = rememberFrostedChromeMaterial(
        if (useFrosted) FrostedChromeRole.FLOATING_INSPECTOR else FrostedChromeRole.DOCKED_INSPECTOR,
    )
    Surface(
        modifier = modifier
            .semantics { paneTitle = paneLabel }
            .testTag(InfinityPaneTags.INSPECTOR),
        shape = RoundedCornerShape(StageInspectorCorner),
        color = if (chrome.frostedTint != null) Color.Transparent else chrome.container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = chrome.border,
        shadowElevation = if (floating) 10.dp else 4.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            FrostedChromeBackdropLayer(
                source = if (useFrosted) backdrop else null,
                material = chrome,
                highlightHeight = 56.dp,
                cornerRadius = StageInspectorCorner,
                modifier = Modifier.matchParentSize(),
            )
            CompositionLocalProvider(LocalFrostedChromeMaterial provides chrome) {
                Column(Modifier.fillMaxSize()) {
                    TheaterInspectorHeading(activeTab) {
                        val heldLock = rememberLastNonNull(onLockTouch, key = "theater-inspector-lock")
                        AnimatedVisibility(
                            visible = onLockTouch != null && heldLock != null,
                            enter = expandHorizontally(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
                            exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
                        ) {
                            heldLock?.let {
                                TouchLockButton(
                                    onLock = it,
                                    iconSize = 17.dp,
                                    size = InfinityIconButtonSize.Compact,
                                )
                            }
                        }
                        if (!LocalPlatformCapabilities.current.isDesktop) InfinityIconButton(
                            onClick = {
                                haptics.toggle(!widened)
                                onToggleWiden()
                            },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(
                                if (widened) Res.string.chat_inspector_restore_width else Res.string.chat_inspector_widen,
                            ),
                        ) {
                            Icon(
                                imageVector = if (widened) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        InfinityIconButton(
                            onClick = {
                                haptics.toggle(false)
                                onCollapse()
                            },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(Res.string.chat_inspector_collapse),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    CompositionLocalProvider(LocalInfinityPanePresentation provides InfinityPanePresentation.Inspector) {
                        Box(Modifier.weight(1f).fillMaxWidth(), content = content)
                    }
                    HorizontalDivider(
                        color = chrome.edgeDivider.copy(alpha = chrome.edgeDivider.alpha * 0.7f),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TheaterStageInspectorTabRow(
                            activeTab = activeTab,
                            backgroundSignal = backgroundSignal,
                            onSelectTab = { tab ->
                                haptics.select(tab == activeTab)
                                onSelectTab(tab)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TheaterStageInspectorStrip(
    activeTab: TheaterInspectorTab,
    onOpenTab: (TheaterInspectorTab) -> Unit,
    onExpand: () -> Unit,
    backgroundSignal: TheaterBackgroundSignal,
    isDirectorView: Boolean,
    backdrop: BackdropSource?,
    onLockTouch: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalInfinityHaptics.current
    val scheme = MaterialTheme.colorScheme
    val motion = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val chrome = rememberFrostedChromeMaterial(FrostedChromeRole.FLOATING_STRIP)

    Surface(
        modifier = modifier.testTag(InfinityPaneTags.INSPECTOR_STRIP),
        shape = RoundedCornerShape(StageInspectorStripCorner),
        color = if (chrome.frostedTint != null) Color.Transparent else chrome.container,
        contentColor = scheme.onSurface,
        border = chrome.border,
        shadowElevation = 6.dp,
    ) {
        Box {
            FrostedChromeBackdropLayer(
                source = backdrop,
                material = chrome,
                highlightHeight = 36.dp,
                cornerRadius = StageInspectorStripCorner,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TheaterInspectorTab.entries.forEach { tab ->
                        val label = stringResource(tab.stageLabelRes())
                        val interaction = remember { MutableInteractionSource() }
                        val showGraphSpinner = tab == TheaterInspectorTab.GRAPH && backgroundSignal.running
                        val showGraphError = tab == TheaterInspectorTab.GRAPH && backgroundSignal.failed
                        val showDirectorIndicator = tab == TheaterInspectorTab.STATE && isDirectorView
                        val selected = tab == activeTab
                        val marker by animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            animationSpec = tween(if (motion) 180 else 0),
                            label = "上次停留的剧场页签",
                        )
                        val tabIconTint by animateColorAsState(
                            targetValue = if (showDirectorIndicator || selected) scheme.primary else scheme.onSurfaceVariant,
                            animationSpec = tween(if (motion) InfinityMotion.DurationShort else 0),
                            label = "theater_strip_tab_tint",
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        haptics.toggle(true)
                                        onOpenTab(tab)
                                    },
                                )
                                .semantics { contentDescription = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.align(Alignment.CenterStart)
                                    .padding(start = 3.dp)
                                    .width(2.5.dp)
                                    .height(19.dp * marker)
                                    .background(scheme.primary, CircleShape),
                            )
                            Box(Modifier.size(40.dp).pressFeedback(interaction, CircleShape))
                            Box {
                                if (showGraphSpinner) {
                                    InfinityCircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = scheme.primary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = tab.stageIcon(),
                                        contentDescription = null,
                                        tint = tabIconTint,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                when {
                                    showGraphError -> Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .size(7.dp)
                                            .background(scheme.error, CircleShape),
                                    )
                                    showDirectorIndicator -> Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .size(6.dp)
                                            .background(scheme.primary, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier
                        .width(24.dp)
                        .padding(vertical = 2.dp),
                    color = chrome.edgeDivider,
                )
                val heldStripLock = rememberLastNonNull(onLockTouch, key = "theater-strip-lock")
                AnimatedVisibility(
                    visible = onLockTouch != null && heldStripLock != null,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    heldStripLock?.let { TouchLockButton(onLock = it) }
                }
                InfinityIconButton(
                    onClick = {
                        haptics.toggle(true)
                        onExpand()
                    },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.chat_inspector_expand),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardDoubleArrowLeft,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TheaterStagePortraitDrawer(
    activeTab: TheaterInspectorTab,
    onSelectTab: (TheaterInspectorTab) -> Unit,
    onClose: () -> Unit,
    backgroundSignal: TheaterBackgroundSignal,
    showBottomBar: Boolean,
    backdrop: BackdropSource?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val paneLabel = stringResource(Res.string.theater_room_inspector_cd)
    val haptics = LocalInfinityHaptics.current
    val chrome = rememberFrostedChromeMaterial(FrostedChromeRole.PORTRAIT_DRAWER)
    val dark = MaterialTheme.infinityDomainColors.isDark
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 110.dp.toPx() }
    val imeVisible = rememberPlatformImeVisible()
    val drawerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    BackHandler(enabled = true, onBack = onClose)

    Surface(
        modifier = modifier
            .offset { IntOffset(0, dragOffsetY.value.roundToInt().coerceAtLeast(0)) }
            .semantics { paneTitle = paneLabel },
        shape = drawerShape,
        color = if (chrome.frostedTint != null) Color.Transparent else chrome.container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = chrome.border,
        shadowElevation = 14.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            FrostedChromeBackdropLayer(
                source = backdrop,
                material = chrome,
                highlightHeight = 56.dp,
                cornerRadius = 24.dp,
                modifier = Modifier.matchParentSize(),
            )
            CompositionLocalProvider(LocalFrostedChromeMaterial provides chrome) {
                Column(Modifier.fillMaxSize()) {
                    // 仅顶部拖拽把手区独占下滑关闭手势，绝不抢占内部滚动列表
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(onClose) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        scope.launch {
                                            dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                                        }
                                    },
                                    onDragEnd = {
                                        scope.launch {
                                            if (dragOffsetY.value >= dismissThresholdPx) {
                                                haptics.toggle(false)
                                                onClose()
                                                dragOffsetY.snapTo(0f)
                                            } else {
                                                dragOffsetY.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch {
                                            dragOffsetY.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            )
                                        }
                                    },
                                )
                            }
                            .padding(top = 8.dp, bottom = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .background(
                                    if (dark) InfinityPureWhite.copy(alpha = 0.24f) else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape,
                                ),
                        )
                    }
                    TheaterInspectorHeading(activeTab) {
                        InfinityIconButton(
                            onClick = {
                                haptics.toggle(false)
                                onClose()
                            },
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = stringResource(Res.string.chat_inspector_collapse),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    CompositionLocalProvider(LocalInfinityPanePresentation provides InfinityPanePresentation.Inspector) {
                        Box(Modifier.weight(1f).fillMaxWidth(), content = content)
                    }
                    AnimatedVisibility(
                        visible = showBottomBar && !imeVisible,
                        enter = expandVertically(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
                        exit = shrinkVertically(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                        ) {
                            HorizontalDivider(
                                color = chrome.edgeDivider.copy(alpha = chrome.edgeDivider.alpha * 0.7f),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TheaterStageInspectorTabRow(
                                    activeTab = activeTab,
                                    backgroundSignal = backgroundSignal,
                                    onSelectTab = { tab ->
                                        haptics.select(tab == activeTab)
                                        onSelectTab(tab)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TheaterInspectorHeading(
    activeTab: TheaterInspectorTab,
    actions: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = rememberAnimationsEnabled() && !LocalInspectionMode.current
    Box(Modifier.fillMaxWidth().heightIn(min = 46.dp)) {
        Row(
            modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 15.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Crossfade(
                targetState = activeTab,
                animationSpec = tween(if (motion) 150 else 0),
                modifier = Modifier.weight(1f),
                label = "剧场检视器标题",
            ) { tab ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = (tab.ordinal + 1).toString().padStart(2, '0'),
                        style = InfinityTypography.labelLarge,
                        fontFamily = InfinityMonospace,
                        fontWeight = FontWeight.Bold,
                        color = scheme.primary,
                    )
                    Text(
                        text = " / " + TheaterInspectorTab.entries.size.toString().padStart(2, '0'),
                        style = InfinityTypography.labelMedium,
                        fontFamily = InfinityMonospace,
                        color = scheme.onSurfaceVariant,
                    )
                    Box(Modifier.padding(horizontal = 10.dp).size(1.dp, 14.dp).background(scheme.outlineVariant))
                    Text(
                        text = stringResource(tab.stageLabelRes()),
                        fontSize = 16.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 13.dp),
            thickness = 0.6.dp,
            color = scheme.outlineVariant.copy(alpha = 0.55f),
        )
    }
}

@Composable
private fun TheaterStageInspectorTabRow(
    activeTab: TheaterInspectorTab,
    backgroundSignal: TheaterBackgroundSignal,
    onSelectTab: (TheaterInspectorTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animate = rememberAnimationsEnabled() && !LocalInspectionMode.current
    Row(
        modifier = modifier.heightIn(min = 54.dp).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TheaterInspectorTab.entries.forEach { tab ->
            val active = tab == activeTab
            val graph = tab == TheaterInspectorTab.GRAPH
            val progress by animateFloatAsState(
                targetValue = if (active) 1f else 0f,
                animationSpec = tween(if (animate) 205 else 0),
                label = "剧场页签",
            )
            val tint = lerp(scheme.onSurfaceVariant, scheme.primary, progress)
            val label = stringResource(tab.stageLabelRes())
            val taskState = when {
                graph && backgroundSignal.running -> stringResource(Res.string.theater_background_task_running)
                graph && backgroundSignal.failed -> stringResource(Res.string.theater_background_task_failed)
                else -> null
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelectTab(tab) })
                    .semantics {
                        contentDescription = label
                        if (taskState != null) stateDescription = taskState
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .height(27.dp)
                        .fillMaxWidth(0.87f)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.12f * progress), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (graph && backgroundSignal.running) {
                        InfinityCircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp, color = tint)
                    } else {
                        Icon(tab.stageIcon(), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    }
                    if (graph && backgroundSignal.failed) {
                        Box(Modifier.offset(11.dp, (-7).dp).size(6.dp).background(scheme.error, CircleShape))
                    }
                }
                Text(
                    text = label,
                    color = tint,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/** 剧场生成态触摸锁全屏遮罩：1:1 复用 ChatScreen 的 TouchLockDialog 与 liveClockText 计时。 */
@Composable
internal fun TheaterStageTouchLockOverlay(
    isGenerating: Boolean,
    stepLabel: String,
    startedAtMs: Long?,
    unlock: TouchLockUnlock,
    onUnlock: () -> Unit,
) {
    val elapsedSec by produceState(initialValue = 0L, isGenerating, startedAtMs) {
        if (!isGenerating || startedAtMs == null) {
            value = 0L
        } else {
            while (true) {
                value = ((System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)) / 1_000L
                delay(1_000L)
            }
        }
    }
    TouchLockDialog(
        state = TouchLockUiState(
            phase = if (isGenerating) TouchLockPhase.RUNNING else TouchLockPhase.DONE,
            label = if (isGenerating) stepLabel else "",
            meta = if (isGenerating && startedAtMs != null) liveClockText(elapsedSec) else "",
        ),
        unlock = unlock,
        onUnlock = onUnlock,
    )
}
