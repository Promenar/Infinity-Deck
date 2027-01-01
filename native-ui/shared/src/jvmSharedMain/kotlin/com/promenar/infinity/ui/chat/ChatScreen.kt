@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.media.railWheel
import com.promenar.infinity.ui.runtime.LocalRuntimeEntry
import com.promenar.infinity.ui.runtime.RuntimeEntry
import androidx.compose.foundation.LocalIndication
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.LocalInfinityPressCorner
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.vector.ImageVector
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.horizontalFadingEdges
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.promenar.infinity.data.chat.queue.ComposerQuotes
import com.promenar.infinity.ui.chat.quote.ComposerQuoteArea
import com.promenar.infinity.ui.chat.quote.LocalMessageQuoteActions
import com.promenar.infinity.ui.chat.quote.MessageQuoteActions
import com.promenar.infinity.ui.chat.runmode.labelResource
import com.promenar.infinity.ui.common.dimOnPress
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.domain.media.ImageAnnotationKind
import com.promenar.infinity.resources.chat_document_importing
import com.promenar.infinity.resources.chat_menu_attach_image
import androidx.compose.ui.unit.Dp
import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.SideEffect
import com.promenar.infinity.ui.common.publishAmbientLightBounds
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.rememberLastNonNull
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.IntOffset
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Add
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import com.promenar.infinity.ui.common.reportInfinityNoticeHeaderBottom
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.text.font.FontWeight
import com.promenar.infinity.data.generation.ContextCompactionFailureReason
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.StringResource
import com.promenar.infinity.ui.common.ComposerKeyAction
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.common.infinityImeSafeKeyEvent
import com.promenar.infinity.ui.common.resolveComposerKeyAction
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Schedule
import com.promenar.infinity.ui.common.InfinityMenuDivider
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalTextStyle
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.annotation_cd_edit_image
import com.promenar.infinity.resources.annotation_kind_markup
import com.promenar.infinity.resources.annotation_kind_mask
import com.promenar.infinity.resources.annotation_kind_sketch
import com.promenar.infinity.resources.ask_card_input_placeholder
import com.promenar.infinity.resources.ask_card_send_other_cd
import com.promenar.infinity.resources.branch_label
import com.promenar.infinity.resources.chat_approval_risk_access_grant
import com.promenar.infinity.resources.chat_approval_risk_agent_config
import com.promenar.infinity.resources.chat_approval_risk_delete
import com.promenar.infinity.resources.chat_approval_risk_external_write
import com.promenar.infinity.resources.chat_approval_risk_file_write
import com.promenar.infinity.resources.chat_approval_risk_patch
import com.promenar.infinity.resources.chat_approval_risk_process
import com.promenar.infinity.resources.chat_approval_risk_safe_read
import com.promenar.infinity.resources.chat_approval_risk_script
import com.promenar.infinity.resources.chat_approval_risk_session_state
import com.promenar.infinity.resources.chat_approval_risk_unknown
import com.promenar.infinity.resources.chat_approval_unknown_tool
import com.promenar.infinity.resources.chat_cd_add_attachment
import com.promenar.infinity.resources.chat_cd_options
import com.promenar.infinity.resources.chat_cd_remove_document
import com.promenar.infinity.resources.chat_cd_remove_image
import com.promenar.infinity.resources.chat_cd_scroll_bottom
import com.promenar.infinity.resources.chat_cd_selected_image
import com.promenar.infinity.resources.chat_cd_send
import com.promenar.infinity.resources.chat_cd_stop
import com.promenar.infinity.resources.chat_context_btn_compress
import com.promenar.infinity.resources.chat_context_compacting
import com.promenar.infinity.resources.chat_context_compaction_failed_title
import com.promenar.infinity.resources.chat_context_compaction_retry
import com.promenar.infinity.resources.chat_context_compress_unavailable_generating
import com.promenar.infinity.resources.chat_context_compress_unavailable_running
import com.promenar.infinity.resources.chat_context_folded
import com.promenar.infinity.resources.chat_context_leaf_assistant_body
import com.promenar.infinity.resources.chat_context_leaf_assistant_prompt
import com.promenar.infinity.resources.chat_context_leaf_builtin
import com.promenar.infinity.resources.chat_context_leaf_character_scenario
import com.promenar.infinity.resources.chat_context_leaf_external_knowledge
import com.promenar.infinity.resources.chat_context_leaf_history_summary
import com.promenar.infinity.resources.chat_context_leaf_knowledge_catalog
import com.promenar.infinity.resources.chat_context_leaf_knowledge_graph
import com.promenar.infinity.resources.chat_context_leaf_lorebook
import com.promenar.infinity.resources.chat_context_leaf_mcp
import com.promenar.infinity.resources.chat_context_leaf_media
import com.promenar.infinity.resources.chat_context_leaf_memory
import com.promenar.infinity.resources.chat_context_leaf_permissions
import com.promenar.infinity.resources.chat_context_leaf_project_rules
import com.promenar.infinity.resources.chat_context_leaf_rag_history
import com.promenar.infinity.resources.chat_context_leaf_rag_lore
import com.promenar.infinity.resources.chat_context_leaf_reasoning
import com.promenar.infinity.resources.chat_context_leaf_retrieval
import com.promenar.infinity.resources.chat_context_leaf_runtime
import com.promenar.infinity.resources.chat_context_leaf_session_instructions
import com.promenar.infinity.resources.chat_context_leaf_skill_body
import com.promenar.infinity.resources.chat_context_leaf_skill_catalog
import com.promenar.infinity.resources.chat_context_leaf_snapshot
import com.promenar.infinity.resources.chat_context_leaf_stage_instructions
import com.promenar.infinity.resources.chat_context_leaf_status_board
import com.promenar.infinity.resources.chat_context_leaf_story_graph
import com.promenar.infinity.resources.chat_context_leaf_story_tools
import com.promenar.infinity.resources.chat_context_leaf_system_time
import com.promenar.infinity.resources.chat_context_leaf_task_plan
import com.promenar.infinity.resources.chat_context_leaf_tool_calls
import com.promenar.infinity.resources.chat_context_leaf_tool_guidance
import com.promenar.infinity.resources.chat_context_leaf_tool_results
import com.promenar.infinity.resources.chat_context_leaf_uncompressed_dialogue
import com.promenar.infinity.resources.chat_context_leaf_user_body
import com.promenar.infinity.resources.chat_context_leaf_web_search
import com.promenar.infinity.resources.chat_context_percentage
import com.promenar.infinity.resources.chat_context_remaining
import com.promenar.infinity.resources.chat_context_section_collapsed
import com.promenar.infinity.resources.chat_context_section_conversation
import com.promenar.infinity.resources.chat_context_section_expanded
import com.promenar.infinity.resources.chat_context_section_system
import com.promenar.infinity.resources.chat_context_section_tools
import com.promenar.infinity.resources.chat_context_threshold
import com.promenar.infinity.resources.chat_context_usage_percent
import com.promenar.infinity.resources.chat_context_usage_title
import com.promenar.infinity.resources.chat_context_usage_total
import com.promenar.infinity.resources.chat_dialog_rename_placeholder
import com.promenar.infinity.resources.chat_dialog_rename_title
import com.promenar.infinity.resources.chat_document_only_prompt
import com.promenar.infinity.resources.chat_document_inline_badge
import com.promenar.infinity.resources.chat_document_reference_mode
import com.promenar.infinity.resources.chat_document_view_details
import com.promenar.infinity.resources.chat_document_workspace_badge
import com.promenar.infinity.resources.chat_draft_budget_combined
import com.promenar.infinity.resources.chat_draft_budget_compactable
import com.promenar.infinity.resources.chat_draft_budget_exceeded
import com.promenar.infinity.resources.chat_draft_budget_save
import com.promenar.infinity.resources.chat_draft_budget_switch_model
import com.promenar.infinity.resources.chat_draft_budget_unknown_window
import com.promenar.infinity.resources.chat_draft_save_failed
import com.promenar.infinity.resources.chat_draft_save_failed_conflict
import com.promenar.infinity.resources.chat_draft_save_failed_read_only
import com.promenar.infinity.resources.chat_draft_save_failed_unavailable
import com.promenar.infinity.resources.chat_hint_select_model
import com.promenar.infinity.resources.chat_image_only_prompt
import com.promenar.infinity.resources.chat_input_placeholder
import com.promenar.infinity.resources.chat_input_placeholder_default
import com.promenar.infinity.resources.chat_input_placeholder_generating
import com.promenar.infinity.resources.chat_inspector_collapse
import com.promenar.infinity.resources.chat_inspector_count
import com.promenar.infinity.resources.chat_inspector_restore_width
import com.promenar.infinity.resources.chat_menu_clear_history
import com.promenar.infinity.resources.chat_menu_delete_session
import com.promenar.infinity.resources.chat_menu_rename
import com.promenar.infinity.resources.chat_menu_session_settings
import com.promenar.infinity.resources.chat_model_placeholder
import com.promenar.infinity.resources.chat_queue_menu_now
import com.promenar.infinity.resources.chat_queue_menu_queue
import com.promenar.infinity.resources.chat_queue_menu_steer
import com.promenar.infinity.resources.chat_queue_menu_stop
import com.promenar.infinity.resources.chat_queue_send_cd
import com.promenar.infinity.resources.chat_queue_send_more
import com.promenar.infinity.resources.chat_session_prompt_title
import com.promenar.infinity.resources.chat_status_completed
import com.promenar.infinity.resources.chat_status_error
import com.promenar.infinity.resources.chat_status_ready
import com.promenar.infinity.resources.chat_status_receiving
import com.promenar.infinity.resources.chat_status_thinking
import com.promenar.infinity.resources.chat_status_uploading
import com.promenar.infinity.resources.chat_task_generating
import com.promenar.infinity.resources.chat_task_pending
import com.promenar.infinity.resources.chat_task_pending_accessibility
import com.promenar.infinity.resources.chat_title_new
import com.promenar.infinity.resources.chat_top_workspace_cd
import com.promenar.infinity.resources.comfy_management_approval_tag
import com.promenar.infinity.resources.comfy_override_approval_tag
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_btn_confirm
import com.promenar.infinity.resources.common_dismiss
import com.promenar.infinity.resources.common_state_collapsed
import com.promenar.infinity.resources.common_state_expanded
import com.promenar.infinity.resources.git_top_bar_cd
import com.promenar.infinity.resources.history_window_load_older_chat
import com.promenar.infinity.resources.history_window_loading_older
import com.promenar.infinity.resources.history_window_remaining_count
import com.promenar.infinity.resources.interactive_submitting_ask
import com.promenar.infinity.resources.interactive_submitting_ask_queued
import com.promenar.infinity.resources.interactive_submitting_branch
import com.promenar.infinity.resources.interactive_submitting_branch_queued
import com.promenar.infinity.resources.interactive_submitting_secret
import com.promenar.infinity.resources.interactive_submitting_secret_queued
import com.promenar.infinity.resources.panel_hub_canvas_candidates
import com.promenar.infinity.resources.panel_hub_idle
import com.promenar.infinity.resources.production_lock_approval_tag
import com.promenar.infinity.resources.run_detail_jobs_finished
import com.promenar.infinity.resources.schedule_approval_risk
import com.promenar.infinity.resources.secret_guard_placeholder
import com.promenar.infinity.resources.session_export_title
import com.promenar.infinity.resources.session_message_open_parent
import com.promenar.infinity.resources.sheet_tab_model
import com.promenar.infinity.resources.ux2_quote_source_missing
import com.promenar.infinity.resources.workspace_missing_name
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.shouldInlineDocument
import com.promenar.infinity.ui.common.FileIdentityTitle
import com.promenar.infinity.ui.common.FileIdentityDetails
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.PhaseStatus
import com.promenar.infinity.data.model.PostProcessTask
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.ui.chat.components.TaskPanelSizeSpring
import com.promenar.infinity.ui.chat.components.TaskStatusDot
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinitySnackbarHost
import com.promenar.infinity.ui.theme.InfinityElevation
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.theme.forInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityPopover
import com.promenar.infinity.ui.common.InfinityPopoverSide
import com.promenar.infinity.ui.common.InfinityPopoverAlign
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonSurface
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFloatingActionButton
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionRow
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.Compress
import com.promenar.infinity.ui.theme.InfinityShapeTokens

/** 未配置嵌入模型或无检索范围的历史轨迹表示检索未执行，不单独构成检索步骤。 */
internal fun Message.hasRagArtifacts(): Boolean =
    !ragReferences.isNullOrEmpty() || !kgPaths.isNullOrEmpty() ||
        !citations.isNullOrEmpty() || ragReferencesLoading ||
        ragMetadata?.trace?.takeUnless { it.isSkipped } != null

internal fun selectRagActiveMessage(messages: List<Message>): Message? =
    messages.find { it.hasRagArtifacts() } ?: messages.lastOrNull()

/** 存在进行中阶段，或尚未进入任何已执行阶段的全等待列表时，视为检索仍在运行中，避免误显示「0 条结果」。 */
internal fun isRagPhasesLoading(
    isGeneratingGroup: Boolean,
    phases: List<com.promenar.infinity.data.model.RagPhase>,
): Boolean = isGeneratingGroup && (
    phases.any { it.status == PhaseStatus.ACTIVE } ||
        (phases.isNotEmpty() && phases.all { it.status == PhaseStatus.PENDING })
)

internal fun chatRenderStateTag(uiState: ChatUiState): String = when {
    uiState.error != null || uiState.generationNotice != null ||
        uiState.status == GenerationStatus.ERROR -> UiTags.CHAT_STATE_ERROR
    uiState.approvalRequest != null && !uiState.isApprovalSubmitting -> UiTags.CHAT_STATE_APPROVAL
    uiState.isGenerating -> UiTags.CHAT_STATE_GENERATING
    uiState.isLoading -> UiTags.CHAT_STATE_LOADING
    uiState.messages.isEmpty() -> UiTags.CHAT_STATE_EMPTY
    else -> UiTags.CHAT_STATE_READY
}

/**
 * 空会话粒子字标的显示条件：会话已就位，且没有任何消息、审批、加载或生成。
 * 进入会话的首帧会话对象尚未载入（消息同样为空、也未标记加载），必须排除，
 * 否则非空会话打开时字标会先淡入再随消息到达淡出。
 */
internal fun shouldShowEmptyWordmark(uiState: ChatUiState): Boolean =
    uiState.session != null && !uiState.isLoading && uiState.messages.isEmpty() &&
        uiState.approvalRequest == null && !uiState.isGenerating

data class ChatScreenState(
    val uiState: ChatUiState = ChatUiState(),
    val inputText: String = "",
    val tokenState: ChatViewModel.TokenIndicatorState = ChatViewModel.TokenIndicatorState(),
    val ragPhases: List<com.promenar.infinity.data.model.RagPhase> = emptyList(),
    val compressionState: ChatViewModel.CompressionState = ChatViewModel.CompressionState(),
    val postProcessTasks: List<PostProcessTask> = emptyList(),
    val generationRetry: com.promenar.infinity.domain.generation.GenerationRetry? = null,
    /** 当前生成任务的阶段，驱动生成动效；没有任务时为 null。 */
    val generationPhase: com.promenar.infinity.domain.generation.GenerationPhase? = null,
    /** 等待内置 Tailscale 接入时的连接浮窗内容。 */
    val tailnetWait: com.promenar.infinity.data.generation.TailnetWaitState? = null,
    val selectedImageUris: List<PlatformChatUri> = emptyList(),
    /** 与 [selectedImageUris] 按位对应：经画板处理过的图片的画法，用于缩略图角标。 */
    val selectedImageAnnotationKinds: List<com.promenar.infinity.domain.media.ImageAnnotationKind?> = emptyList(),
    val draftDocuments: List<MessageDocumentAttachment> = emptyList(),
    /** 草稿文档的上下文预算；预算按最新草稿重算期间为 null。 */
    val draftDocumentBudget: com.promenar.infinity.data.generation.DraftDocumentBudget? = null,
    /** 输入区上方的引用卡。 */
    val draftQuotes: List<com.promenar.infinity.data.chat.queue.ComposerQuoteDraft> = emptyList(),
    val isImportingDocument: Boolean = false,
    val modelDisplayNames: Map<String, String> = emptyMap(),
    /** 输入区推理强度胶囊；当前模型不支持调节时为 null。 */
    val reasoningControl: ChatReasoningControl? = null,
    /** 服务商 ID → 显示名，供生成统计浮卡使用。 */
    val providerDisplayNames: Map<String, String> = emptyMap(),
    val taskPanel: TaskPanelUiState? = null,
    /** 本次生成任务开始的墙钟时间；没有进行中的任务时为 null。 */
    val generationStartedAt: Long? = null,
    /** 外观页“完成后折叠过程”，由路由层从外观偏好读取后传入。 */
    val collapseFinishedTurns: Boolean = true,
    /** 外观页“新消息置顶展开”：发送后将提问推至顶部并动态预留首屏阅读画布。 */
    val turnTopAnchorEnabled: Boolean = true,
    /** 按当前会话模式（智能体 / 纯对话）解析出的流式输出跟随策略。 */
    val streamScrollMode: com.promenar.infinity.ui.theme.ChatStreamScrollMode =
        com.promenar.infinity.ui.theme.ChatStreamScrollMode.FOLLOW_TAIL,
    /** 路由层确认重生成截断等动作后下发的外部顶锚请求。 */
    val turnAnchorExternalRequest: ChatTurnAnchorRequest? = null,
    /** 当前会话各轮的图谱抽取状态，键为该轮最后一条助手消息。 */
    val turnGraphStates: Map<String, com.promenar.infinity.data.rag.TurnGraphState> = emptyMap(),
    /** 生成中按发送键排队的后续消息。 */
    val composerQueue: ComposerQueueUiState = ComposerQueueUiState(),
    /** 是否已锁定触摸；生成结束后仍保持，直到用户解锁。 */
    val touchLocked: Boolean = false,
    val touchLockUnlock: com.promenar.infinity.ui.theme.TouchLockUnlock = com.promenar.infinity.ui.theme.TouchLockUnlock.HOLD,
    /** 输入框斜杠命令目录（内置命令与当前会话可用技能）。 */
    val slashCommands: List<com.promenar.infinity.ui.chat.command.SlashCommand> = emptyList(),
    val stateBoard: com.promenar.infinity.data.state.StateBoardSnapshot? = null,
    /** 制作面板入口状态与数据源；数据源为 null 时（预览、截图）面板显示空状态。 */
    val production: com.promenar.infinity.ui.production.ProductionEntryState = com.promenar.infinity.ui.production.ProductionEntryState.Disabled,
    val productionSource: com.promenar.infinity.data.production.ProductionPanelSource? = null,
    /** 当前会话中等待用户决定的子代理审批，按请求时间排列，在会话流底部以卡片呈现。 */
    val subagentApprovals: List<com.promenar.infinity.data.subagent.SubagentApproval> = emptyList(),
    /** 本轮因 `ask_user` 暂停、等待回答的提问；卡片在会话流底部，输入栏写下的文字作为其他回答提交。 */
    val pendingQuestion: com.promenar.infinity.domain.ask.PendingQuestion? = null,
    /** 本轮因 `request_secret` 等待用户输入的保密请求；卡片与提问卡在同一位置。 */
    val pendingSecretInput: com.promenar.infinity.domain.secret.PendingSecretInput? = null,
    /** 保密输入卡正在提交或提交失败的状态。 */
    val secretInputSubmission: SecretInputSubmission? = null,
    /** 提问、保密输入与分支方案的统一即时提交状态：点击后 0ms 收起原卡片并展示过渡条，消除落盘与续跑空窗感。 */
    val interactiveSubmission: InteractiveSubmissionState? = null,
    /** 已提交、取消或过期的保密输入回执，显示在发起请求的回复之后。 */
    val secretInputReceipts: List<SecretInputReceipt> = emptyList(),
    /** `show_secret` 交给用户的保密输出卡，显示在发起调用的回复之后。 */
    val secretOutputCards: List<com.promenar.infinity.domain.secret.SecretOutputCard> = emptyList(),
    /** 会话工作区是 Git 仓库时的分支与改动摘要，显示在顶栏标题下方；否则为 null。 */
    val gitSummary: com.promenar.infinity.ui.git.GitEntrySummary.Repository? = null,
    /** 会话工作区最近一次读出的 Git 状态（含不是仓库、读取失败）；还没读出时为 null。功能面板的 Git 摘要据此占位。 */
    val gitEntry: com.promenar.infinity.ui.git.GitEntrySummary? = null,
    /** 本会话或其工作区因启动自检问题暂停写入，顶栏下方显示提示条。 */
    val startupWritePaused: Boolean = false,
    /** 侧载版顶栏标题旁的运行模式标识；Play 版为 null。 */
    val runMode: com.promenar.infinity.ui.chat.runmode.RunModeBadge? = null,
    /** 运行模式紧贴下拉选单是否展开。 */
    val runModeMenuExpanded: Boolean = false,
    /** 当前设备是否支持本地 Linux 运行模式。 */
    val runModeLinuxSupported: Boolean = true,
    /** 浮岛工具行的执行模式；会话关闭工具时为 null，不显示盾牌。 */
    val executionMode: com.promenar.infinity.ui.common.ExecutionMode? = null,
    /** 本会话有效的限时免审批：类别 → 到期 epoch 毫秒。 */
    val timedGrants: Map<com.promenar.infinity.domain.tool.ApprovalGrantCategory, Long> = emptyMap(),
    /** 顶栏状态行的会话工作区；解析完成前为 null，不显示。 */
    val workspace: com.promenar.infinity.ui.workspace.SessionWorkspaceUi? = null,
    /** 会话二级内容层级；宽窗口下其根即检视器当前页签，为空表示检视器收起。 */
    val inspectorPages: List<ChatPage> = emptyList(),
    val initialLastInspectorRoot: String? = null,
    /** 本会话 Agent 浏览器的页面与操作权状态；还没有打开网页时为 null，入口仍常驻并进入空状态。 */
    val browser: com.promenar.infinity.data.browser.BrowserUiState? = null,
    /** 外部入口请求打开后台任务列表的次数；每次加一，打开运行详情的“后台”页。 */
    val backgroundJobsRequest: Int = 0,
    /** 竖屏上滑抽屉在阻断式生成确认弹窗期间暂时让出，弹窗结束后自动恢复。 */
    val portraitDrawerSuspended: Boolean = false,
    /** 当前会话气泡朗读状态（活跃消息 ID 与阶段）。 */
    val readAloudState: ChatReadAloudUiState = ChatReadAloudUiState(),
    /** 当前路由会话 ID；首帧即确定，先于 [uiState.session] 异步加载完成。 */
    val sessionId: String? = uiState.session?.id,
    /** 桌面端检视器第 8 页签（Terminal）绑定的当前会话工作区目录与名称。 */
    val terminalWorkspaceDir: java.io.File? = null,
    val terminalWorkspaceLabel: String? = null,
)

@Immutable
data class ChatScreenActions(
    val onNavigateBack: () -> Unit = {},
    /** 允许或拒绝一项子代理审批（审批 id，是否允许）。 */
    val onResolveSubagentApproval: (String, Boolean) -> Unit = { _, _ -> },
    val onOpenWorkspace: () -> Unit = {},
    val onOpenGit: () -> Unit = {},
    val onExecutionModeChange: (com.promenar.infinity.ui.common.ExecutionMode) -> Unit = {},
    /** 点按顶栏状态行的工作区：打开工作区与 Agent 可达范围面板，可在其中切换。 */
    val onOpenWorkspaceStatus: () -> Unit = {},
    /** 窄窗口打开 Agent 浏览器整页；宽窗口由检视器页签承载。 */
    val onOpenBrowser: () -> Unit = {},
    /** 窄窗口以整页打开制作面板。 */
    val onOpenProduction: () -> Unit = {},
    /** 宽窗口检视器：替换整个层级（打开页签、收起）。 */
    val onSetInspectorPages: (List<ChatPage>) -> Unit = {},
    /** 宽窗口检视器的返回：弹出最上层，只剩根层时收起。 */
    val onInspectorBack: () -> Unit = {},
    /** 打开启动自检问题面板（会话暂停写入提示条的“处理”）。 */
    val onOpenStartupIssues: () -> Unit = {},
    /** 点运行模式标识或菜单项：环境不可用时回到检查点，否则打开模式切换。 */
    val onOpenRunMode: () -> Unit = {},
    /** 关闭运行模式紧贴下拉选单。 */
    val onDismissRunModeMenu: () -> Unit = {},
    /** 在运行模式紧贴下拉选单中选定模式。 */
    val onSelectRunMode: (com.promenar.infinity.domain.model.SessionRunMode) -> Unit = {},
    /** 打开资源管理器并定位到给定的工作区虚拟目录（媒体不可用占位的“在资源管理器中定位”）。 */
    val onLocateWorkspacePath: (String) -> Unit = {},
    /** 制作面板的“发送”：把一轮审核消息发到本会话；开轮或入队返回 true，暂不能接收返回 false。 */
    val onSendProductionReview: (suspend (String, com.promenar.infinity.data.chat.queue.PanelMessageOrigin) -> PanelSendResult)? = null,
    /** 空制作面板引导智能体建立制作项目的快捷消息发送回调。 */
    val onSendProductionPrompt: (suspend (String) -> PanelSendResult)? = null,
    val onOpenSettings: () -> Unit = {},
    /** 点输入区模型按钮；为 null 时与 [onOpenSettings] 相同。 */
    val onOpenModelPicker: (() -> Unit)? = null,
    val onOpenPromptEditor: () -> Unit = {},
    val onOpenClearDialog: () -> Unit = {},
    val onOpenRenameDialog: () -> Unit = {},
    /** 打开导出会话面板。 */
    val onOpenExport: () -> Unit = {},
    val onOpenDeleteDialog: () -> Unit = {},
    val onContentChange: (String, String) -> Unit = { _, _ -> },
    val onCopy: (String) -> Unit = {},
    val onReadAloud: ((String, String) -> Unit)? = null,
    val onDeleteMessage: (String) -> Unit = {},
    val onRegenerateMessage: (String) -> Unit = {},
    /** 最新一轮失败后直接重发（tailnet 失败的“重试”）。 */
    val onRetryLastMessage: () -> Unit = {},
    /** 打开 Tailscale 设置；为 null 时失败提示不显示设置与登录入口。 */
    val onOpenTailscaleSettings: (() -> Unit)? = null,
    val onBranchMessage: (String) -> Unit = {},
    val onEditUserMessage: (String, com.promenar.infinity.data.session.EditedUserMessagePayload) -> Unit = { _, _ -> },
    val onBranchWithEditMessage: (String, com.promenar.infinity.data.session.EditedUserMessagePayload) -> Unit = { _, _ -> },
    val editAttachmentBridge: UserMessageEditAttachmentBridge? = null,
    /** 打开某轮回复的“本轮记忆”面板，参数为记忆状态所在的助手消息 ID。 */
    val onOpenTurnMemory: (String) -> Unit = {},
    val onApprove: (com.promenar.infinity.data.model.ApprovalRequest) -> Unit = {},
    val onApproveAll: (com.promenar.infinity.data.model.ApprovalRequest) -> Unit = {},
    val onApproveTimed: (com.promenar.infinity.data.model.ApprovalRequest) -> Unit = {},
    val onRevokeTimedGrants: () -> Unit = {},
    val onDecline: (com.promenar.infinity.data.model.ApprovalRequest) -> Unit = {},
    val onRemovePostProcessTask: (String) -> Unit = {},
    val onManualSummary: () -> Unit = {},
    val onReasoningEffortChange: (com.promenar.infinity.data.model.params.ReasoningEffort?) -> Unit = {},
    val onDismissCompressionResult: () -> Unit = {},
    val onTextChange: (String) -> Unit = {},
    val onSend: (String, List<PlatformChatUri>) -> Unit = { _, _ -> },
    val onStop: () -> Unit = {},
    val onDismissGenerationError: () -> Unit = {},
    val onPickImages: () -> Unit = {},
    val onPickDocuments: () -> Unit = {},
    val onRemoveImage: (Int) -> Unit = {},
    val onRemoveDocument: (String) -> Unit = {},
    /** 点输入框里的图片进画板标注；为 null 时缩略图不可点。 */
    val onEditImage: ((Int) -> Unit)? = null,
    /** 附件菜单的“手绘草图”；为 null 时不显示该项。 */
    val onSketch: (() -> Unit)? = null,
    /** 把一份草稿文档转存到会话工作区，转存后以路径引用发送；为 null 时不显示该出路。 */
    val onSaveDraftDocumentToWorkspace: (suspend (String) -> com.promenar.infinity.data.document.DocumentWorkspaceSaveResult)? = null,
    /** 选字工具条的“引用”：来源消息 ID 与选中文字。 */
    val onQuote: (String, String) -> Unit = { _, _ -> },
    val onQuoteAnnotationChange: (String, String) -> Unit = { _, _ -> },
    val onRemoveQuote: (String) -> Unit = {},
    val onSnackbarAction: () -> Unit = {},
    val onContinueTask: () -> Unit = {},
    val onCompleteTask: () -> Unit = {},
    /** 向上扩窗加载更早历史消息。 */
    val onLoadOlderHistory: () -> Unit = {},
    /** 定位更早引用消息时自动扩窗至包含该消息。 */
    val onEnsureMessageVisible: (String) -> Unit = {},
    val onClearCompletedTask: () -> Unit = {},
    val onEditState: suspend (Long, com.promenar.infinity.data.state.StateOperation) -> String? = { _, _ -> null },
    val onRemoveState: suspend (Long) -> String? = { null },
    val onSteerQueued: (String) -> Unit = {},
    /** 返回是否受理；未受理（提问已过期或重复提交）时输入栏保留文字。 */
    val onAnswerQuestion: (com.promenar.infinity.domain.ask.PendingQuestion, com.promenar.infinity.domain.ask.AskUserAnswer) -> Boolean = { _, _ -> false },
    /** 提交保密输入；值数组交出后由接收方清零。返回是否受理。 */
    val onSubmitSecretInput: (com.promenar.infinity.domain.secret.PendingSecretInput, CharArray, String?) -> Boolean = { _, value, _ ->
        value.fill('\u0000')
        false
    },
    val onCancelSecretInput: (com.promenar.infinity.domain.secret.PendingSecretInput) -> Unit = {},
    /** 保密输入卡上的“改用浏览器登录 GitHub”；为 null 时不显示入口。 */
    val onGitHubBrowserLogin: (() -> Unit)? = null,
    /** 每张保密输出卡的操作入口。 */
    val secretOutputActions: (com.promenar.infinity.domain.secret.SecretOutputCard) -> SecretOutputActions = { SecretOutputActions() },
    /** 输入框提醒里把 GitHub 令牌存进 Git 凭据；令牌数组交出后由接收方清零，结果回调是否已保存。 */
    val onSaveComposerGitToken: (host: String, username: String, token: CharArray, onResult: (Boolean) -> Unit) -> Unit = { _, _, token, onResult ->
        token.fill('\u0000')
        onResult(false)
    },
    /** 已保存的 Git 凭据等去向，用于输入框提醒预填用户名。 */
    val loadSecretSaveTargets: suspend () -> SecretSaveTargets = { SecretSaveTargets() },
    val onSendSteering: (String, List<PlatformChatUri>) -> Unit = { _, _ -> },
    val onStopAndSend: (String, List<PlatformChatUri>) -> Unit = { _, _ -> },
    val onEditQueued: (String) -> Unit = {},
    val onMoveQueuedToFront: (String) -> Unit = {},
    val onRemoveQueued: (String) -> Unit = {},
    val onResumeQueue: () -> Unit = {},
    val onLockTouch: () -> Unit = {},
    val onUnlockTouch: () -> Unit = {},
    /** 点选斜杠命令候选。 */
    val onSlashCommandPicked: (com.promenar.infinity.ui.chat.command.SlashCommand) -> Unit = {},
    /** 斜杠命令候选弹出时调用一次，用于刷新技能列表。 */
    val onSlashPaletteShown: () -> Unit = {},
    /** 桌面端剪贴板粘贴图片时的回调；Android 保持空实现。 */
    val onPasteImages: ((List<PlatformChatUri>) -> Unit)? = null,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreenContent(
    state: ChatScreenState,
    actions: ChatScreenActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    snackbarData: InfinitySnackbarData? = null,
    attachmentMenuExpandedState: MutableState<Boolean> = remember { mutableStateOf(false) },
    /** 宽窗口检视器“文件”“Git”页签的内容：由路由层承载资源管理器与 Git 变更的层级。 */
    inspectorPageContent: @Composable BoxScope.() -> Unit = {},
    /** 供三形态检视器大页签 [androidx.compose.foundation.pager.HorizontalPager] 按页签按需渲染的页面槽位。 */
    inspectorPageSlot: (@Composable (ChatPage, (() -> Unit)?) -> Unit)? = null,
) {
    ChatScreenContent(
        state = state,
        actions = actions,
        streamingOverlayFlow = null,
        snackbarHostState = snackbarHostState,
        snackbarData = snackbarData,
        attachmentMenuExpandedState = attachmentMenuExpandedState,
        inspectorPageContent = inspectorPageContent,
        inspectorPageSlot = inspectorPageSlot,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChatScreenContent(
    state: ChatScreenState,
    actions: ChatScreenActions,
    streamingOverlayFlow: StateFlow<ChatStreamingOverlay>?,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    snackbarData: InfinitySnackbarData? = null,
    attachmentMenuExpandedState: MutableState<Boolean> = remember { mutableStateOf(false) },
    /** 宽窗口检视器“文件”“Git”页签的内容：由路由层承载资源管理器与 Git 变更的层级。 */
    inspectorPageContent: @Composable BoxScope.() -> Unit = {},
    /** 供三形态检视器大页签 [androidx.compose.foundation.pager.HorizontalPager] 按页签按需渲染的页面槽位。 */
    inspectorPageSlot: (@Composable (ChatPage, (() -> Unit)?) -> Unit)? = null,
) {
    CompositionLocalProvider(
        com.promenar.infinity.ui.common.LocalInfinitySurfaceMood provides com.promenar.infinity.ui.common.InfinitySurfaceMood.Obsidian,
    ) {
        ChatScreenContentBody(
            state = state,
            actions = actions,
            streamingOverlayFlow = streamingOverlayFlow,
            snackbarHostState = snackbarHostState,
            snackbarData = snackbarData,
            attachmentMenuExpandedState = attachmentMenuExpandedState,
            inspectorPageContent = inspectorPageContent,
            inspectorPageSlot = inspectorPageSlot,
        )
    }
}

private class ChatRootBoundsRef(var value: Rect = Rect.Zero)

private class DirectoryMessageIdTracker(var lastIds: List<String> = emptyList())

@Composable
private fun ChatStreamingOverlayScope(
    flow: StateFlow<ChatStreamingOverlay>?,
    fallbackContent: String,
    fallbackMessageId: String?,
    content: @Composable (streamingContent: String, streamingMessageId: String?) -> Unit,
) {
    if (flow != null) {
        val overlay by flow.collectAsState()
        content(overlay.content, overlay.messageId)
    } else {
        content(fallbackContent, fallbackMessageId)
    }
}

@Composable
private fun ChatTurnMeterSlot(
    lengths: List<Int>,
    currentIndexProvider: () -> Int,
    pendingIndices: Set<Int>,
    onPreview: (Int) -> String,
    onJump: (Int) -> Unit,
    onDirectory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChatTurnMeter(
        lengths = lengths,
        currentIndex = currentIndexProvider(),
        pendingIndices = pendingIndices,
        onPreview = onPreview,
        onJump = onJump,
        onDirectory = onDirectory,
        modifier = modifier,
    )
}

@Composable
private fun ChatPetOverlaySlot(
    streamingOverlayFlow: StateFlow<ChatStreamingOverlay>?,
    fallbackContentLength: Int,
    islandBounds: Rect,
    phase: com.promenar.infinity.domain.generation.GenerationPhase?,
    awaitingApproval: Boolean,
    awaitingAnswer: Boolean,
    reasoningLength: Int,
    modelId: String?,
    toolName: String?,
    sessionId: String?,
    emptySession: Boolean,
    sessionTitle: String?,
    modelName: String?,
    startedAt: Long?,
    question: String?,
) {
    val activeLength = if (streamingOverlayFlow != null) {
        val length by remember(streamingOverlayFlow) {
            streamingOverlayFlow.map { it.content.length }.distinctUntilChanged()
        }.collectAsState(initial = streamingOverlayFlow.value.content.length)
        length
    } else {
        fallbackContentLength
    }
    PlatformChatPetOverlay(
        islandBounds = islandBounds,
        phase = phase,
        awaitingApproval = awaitingApproval,
        awaitingAnswer = awaitingAnswer,
        contentLength = activeLength,
        reasoningLength = reasoningLength,
        modelId = modelId,
        toolName = toolName,
        sessionId = sessionId,
        emptySession = emptySession,
        sessionTitle = sessionTitle,
        modelName = modelName,
        outputChars = activeLength,
        startedAt = startedAt,
        question = question,
    )
}

@Composable
private fun ChatGenerationMotionProvider(
    streamingOverlayFlow: StateFlow<ChatStreamingOverlay>?,
    fallbackStreamingContent: String,
    phase: GenerationMotionPhase?,
    retry: com.promenar.infinity.domain.generation.GenerationRetry?,
    sessionKey: String?,
    latestAssistantMsg: Message?,
    sessionModelId: String?,
    generationStartedAt: Long?,
    content: @Composable () -> Unit,
) {
    val liveStreamingContent = if (streamingOverlayFlow != null) {
        streamingOverlayFlow.collectAsState().value.content
    } else {
        fallbackStreamingContent
    }
    val generationMotion = com.promenar.infinity.ui.common.motion.rememberGenerationMotion(
        phase = phase,
        retry = retry,
        sessionKey = sessionKey,
        tokenInput = com.promenar.infinity.ui.common.motion.TokenMotionInput(
            content = liveStreamingContent.ifEmpty { latestAssistantMsg?.content.orEmpty() },
            reasoning = latestAssistantMsg?.reasoning.orEmpty(),
            messageId = latestAssistantMsg?.id,
            modelId = latestAssistantMsg?.modelId ?: sessionModelId,
            runStartedAt = generationStartedAt,
            requestStartedAt = latestAssistantMsg?.tokens?.timing?.requestStartedAt,
            firstOutputAt = latestAssistantMsg?.tokens?.timing?.firstOutputAt,
            endedAt = latestAssistantMsg?.tokens?.timing?.endedAt,
            actualTokens = latestAssistantMsg?.tokens?.let { (it.output - it.summaryOutput).coerceAtLeast(0) },
            eligibleUsage = latestAssistantMsg?.tokens?.estimated == false,
            toolCalls = latestAssistantMsg?.toolCalls.orEmpty(),
        ),
    )
    CompositionLocalProvider(
        com.promenar.infinity.ui.common.motion.LocalGenerationMotion provides generationMotion,
        content = content,
    )
}

@Composable
private fun ChatScreenContentBody(
    state: ChatScreenState,
    actions: ChatScreenActions,
    streamingOverlayFlow: StateFlow<ChatStreamingOverlay>?,
    snackbarHostState: SnackbarHostState,
    snackbarData: InfinitySnackbarData?,
    attachmentMenuExpandedState: MutableState<Boolean>,
    inspectorPageContent: @Composable BoxScope.() -> Unit,
    inspectorPageSlot: (@Composable (ChatPage, (() -> Unit)?) -> Unit)?,
) {
    val uiState = state.uiState
    val inputText = state.inputText
    val tokenState = state.tokenState
    val ragPhases = state.ragPhases
    val compressionState = state.compressionState
    val selectedImageUris = state.selectedImageUris
    val draftDocuments = state.draftDocuments
    val draftQuotes = state.draftQuotes
    val listState = rememberLazyListState()
    val subagentApprovalGroups = remember(state.subagentApprovals) {
        state.subagentApprovals.groupBy { it.subagentIndex }.values.toList()
    }
    // 新到的子代理审批振动一次（与全局弹窗一致）；列表项滚出滚入不重复振动。
    val approvalHaptics = com.promenar.infinity.ui.common.LocalInfinityHaptics.current
    val newestSubagentApproval = remember(state.subagentApprovals) {
        state.subagentApprovals.maxByOrNull { it.requestedAt }?.id
    }
    LaunchedEffect(newestSubagentApproval) {
        if (newestSubagentApproval != null) approvalHaptics.perform(com.promenar.infinity.ui.common.InfinityHapticEvent.ATTENTION)
    }
    val globalNotice = com.promenar.infinity.ui.common.LocalInfinityNoticeController.current
    val selectModelHintText = stringResource(Res.string.chat_hint_select_model)
    var showModelHint by remember { mutableStateOf(false) }
    var attachmentMenuExpanded by attachmentMenuExpandedState
    val attachmentMenuVisibility = remember { MutableTransitionState(attachmentMenuExpanded) }
    val attachmentMenuCoversWindow = attachmentMenuExpanded || attachmentMenuVisibility.currentState ||
        attachmentMenuVisibility.targetState || !attachmentMenuVisibility.isIdle
    val chatRootBoundsRef = remember { ChatRootBoundsRef() }
    // 输入框浮岛在根坐标系中的范围：宠物站在它的上沿。
    var petIslandBounds by remember { mutableStateOf(Rect.Zero) }
    var composerTopInRoot by remember { mutableStateOf(0f) }
    var attachmentAnchorInRoot by remember { mutableStateOf(Rect.Zero) }
    val scope = rememberCoroutineScope()
    // 只在第一个词仍在输入时弹出候选：文本以 / 开头且尚未出现空白。
    val slashQuery = com.promenar.infinity.ui.chat.command.SlashCommandCatalog.triggerQuery(inputText, inputText.length)
    val workbench = LocalWorkbenchFiles.current
    val paletteKeys = com.promenar.infinity.ui.chat.command.rememberSlashPaletteNavigation()
    val cursor = remember(workbench) { ReferenceCursor() }
    val fileQuery = if (workbench != null && slashQuery == null && cursor.atEnd) referenceQuery(inputText) else null
    val slashPaletteVisible = slashQuery != null || fileQuery != null
    val slashMatches = remember(slashQuery, state.slashCommands) {
        slashQuery?.let { com.promenar.infinity.ui.chat.command.SlashCommandCatalog.filter(state.slashCommands, it) }.orEmpty()
    }
    LaunchedEffect(slashQuery != null) {
        if (slashQuery != null) actions.onSlashPaletteShown()
    }

    LaunchedEffect(showModelHint) {
        if (showModelHint) {
            delay(2500)
            showModelHint = false
        }
    }

    // 生成中也可以添加附件（随排队消息一起发出）；只有导入文档期间关闭菜单。
    LaunchedEffect(state.isImportingDocument) {
        if (state.isImportingDocument) {
            attachmentMenuExpanded = false
        }
    }

    val sessionTitle = uiState.session?.title ?: stringResource(Res.string.chat_title_new)
    val showTopBarDivider by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }
    val agentName = uiState.agentName

    // 计划工具结果不带清单，按完整会话顺序回放出每次调用前后的计划，跨窗口翻阅时同样准确。
    val activeSessionId = state.sessionId ?: uiState.session?.id
    val inInspectionMode = androidx.compose.ui.platform.LocalInspectionMode.current
    val fullSessionMessages = uiState.session?.messages?.takeIf { it.isNotEmpty() } ?: uiState.messages
    val pipelineGroups = remember(uiState.messages, fullSessionMessages) {
        val priorRuntime = lastRuntimeSnapshotBefore(fullSessionMessages, uiState.messages.firstOrNull()?.id)
        buildPipelineGroups(uiState.messages, initialRuntimeSnapshot = priorRuntime)
    }
    val pipelineGroupKeys = remember(pipelineGroups) { pipelineGroups.map { it.messages.first().id } }
    val subsequentUserTurnsByIndex = remember(pipelineGroups) {
        IntArray(pipelineGroups.size).also { counts ->
            var trailing = 0
            for (i in pipelineGroups.lastIndex downTo 0) {
                counts[i] = trailing
                val candidate = pipelineGroups[i]
                if (candidate.isUser &&
                    candidate.messages.firstOrNull()?.systemTrigger == null &&
                    candidate.messages.firstOrNull()?.name != com.promenar.infinity.data.branch.BranchPlanLedger.PLAN_MESSAGE_NAME
                ) {
                    trailing++
                }
            }
        }
    }
    val showHistoryHeader = uiState.historyWindow.hasOlder || uiState.historyWindow.loadingOlder
    val leadingItemCount = if (showHistoryHeader) 1 else 0
    val lastGroupListIndex = if (pipelineGroups.isEmpty()) -1 else leadingItemCount + pipelineGroups.lastIndex
    val mayHavePlanCalls = remember(fullSessionMessages) { hasPotentialPlanCalls(fullSessionMessages) }
    var asyncPlanSnapshots by remember(activeSessionId) { mutableStateOf<Map<String, PlanCallSnapshot>>(emptyMap()) }
    LaunchedEffect(activeSessionId, fullSessionMessages, mayHavePlanCalls, inInspectionMode) {
        if (inInspectionMode) return@LaunchedEffect
        if (!mayHavePlanCalls) {
            if (asyncPlanSnapshots.isNotEmpty()) asyncPlanSnapshots = emptyMap()
            return@LaunchedEffect
        }
        asyncPlanSnapshots = withContext(Dispatchers.Default) {
            planCallSnapshots(fullSessionMessages)
        }
    }
    val planSnapshots = if (inInspectionMode && mayHavePlanCalls) {
        remember(fullSessionMessages) { planCallSnapshots(fullSessionMessages) }
    } else if (mayHavePlanCalls) {
        asyncPlanSnapshots
    } else {
        emptyMap()
    }
    // 本轮唯一的进行中元素：只在最后一个助手分组上判定，动画与计时挂在它身上（工具行、思考行、正文末尾、等待行或审批与提问卡）。
    val liveToolKeys = LocalToolLiveOutput.current?.activeKeys?.collectAsState()?.value.orEmpty()
    val lastAssistantGroup = pipelineGroups.lastOrNull()?.takeIf { !it.isUser && !it.isNotice }
    val visibleApproval = uiState.approvalRequest?.takeUnless { uiState.isApprovalSubmitting }
    // 自动重试并入流末尾的状态行：记下界面收到这次重试的时刻，作为退避倒计时与重新连接计时的起点。
    val fixedNow = LocalLiveStepNow.current
    val liveRetry = remember(state.generationRetry, fixedNow) {
        state.generationRetry?.let { LiveRetry(it, fixedNow ?: System.currentTimeMillis()) }
    }
    val visiblePendingQuestion = state.pendingQuestion?.takeUnless { question ->
        state.interactiveSubmission?.kind == InteractiveSubmissionKind.ASK_USER &&
            state.interactiveSubmission.toolCallId == question.toolCallId
    }
    val blockingPendingQuestion = visiblePendingQuestion?.takeUnless { it.isAsync }
    val visiblePendingSecretInput = state.pendingSecretInput?.takeUnless { pending ->
        val err = state.secretInputSubmission?.takeIf { it.toolCallId == pending.toolCallId }?.error
        err == null &&
            state.interactiveSubmission?.kind == InteractiveSubmissionKind.SECRET_INPUT &&
            state.interactiveSubmission.toolCallId == pending.toolCallId
    }
    val blockingPendingSecretInput = visiblePendingSecretInput?.takeUnless { it.isAsync }
    val hasStreamingOverlayContent by remember(streamingOverlayFlow) {
        streamingOverlayFlow?.map { it.content.isNotEmpty() }?.distinctUntilChanged() ?: flowOf(false)
    }.collectAsState(initial = streamingOverlayFlow?.value?.content?.isNotEmpty() == true)
    val hasStreamingContent = if (streamingOverlayFlow != null) {
        hasStreamingOverlayContent
    } else {
        uiState.streamingContent.isNotEmpty()
    }
    val liveStep = remember(
        lastAssistantGroup?.messages, state.generationPhase, uiState.isGenerating, hasStreamingContent,
        visibleApproval, blockingPendingQuestion, liveToolKeys, state.generationStartedAt, liveRetry,
    ) {
        lastAssistantGroup?.let { group ->
            val groupIds = group.messages.mapTo(HashSet()) { it.id }
            resolveLiveStep(
                group.messages,
                LiveTurnSignals(
                    phase = state.generationPhase,
                    isGenerating = uiState.isGenerating,
                    hasStreamingContent = hasStreamingContent,
                    awaitingApproval = groupHasPendingApproval(group, visibleApproval, isLastGroup = true),
                    approvalMessageId = visibleApproval?.assistantMessageId,
                    awaitingAnswer = blockingPendingQuestion?.assistantMessageId?.let { it in groupIds } == true,
                    questionMessageId = blockingPendingQuestion?.assistantMessageId,
                    liveToolKeys = liveToolKeys,
                    generationStartedAt = state.generationStartedAt,
                    retry = liveRetry,
                ),
            )
        }
    }
    val secretsByGroup = remember(pipelineGroups, state.secretOutputCards, state.secretInputReceipts) {
        secretItemsByGroup(pipelineGroups.map { group -> group.messages.mapTo(HashSet()) { it.id } }, state.secretOutputCards, state.secretInputReceipts)
    }
    val branchAccess = LocalBranchAccess.current
    val pendingBranchPlan = branchAccess?.let { access ->
        remember(access) { access.controls.observePendingPlan(access.sessionId) }.collectAsState(initial = null).value
    }
    val activeSubmission = state.interactiveSubmission
    val visiblePendingBranchPlan = pendingBranchPlan?.takeUnless { pending ->
        activeSubmission?.kind == InteractiveSubmissionKind.BRANCH_PLAN &&
            activeSubmission.toolCallId == pending.toolCallId
    }
    val visiblePendingQuestionIdentity = visiblePendingQuestion?.let {
        askUserStateKey(it.sessionId, it.assistantMessageId, it.toolCallId)
    }
    val visiblePendingSecretIdentity = visiblePendingSecretInput?.let(::secretInputStateKey)
    val visiblePendingBranchIdentity = visiblePendingBranchPlan?.let {
        "${it.sessionId}:${it.assistantMessageId}:${it.toolCallId}"
    }
    var resolvingBranchPlan by remember { mutableStateOf<String?>(null) }
    val branchScope = rememberCoroutineScope()
    val collapseFinishedTurns = state.collapseFinishedTurns
    val turnTopAnchorEnabled = state.turnTopAnchorEnabled
    val currentStreamScrollMode by rememberUpdatedState(state.streamScrollMode)
    val animationsEnabled = rememberAnimationsEnabled()
    val activeInspectorRoot = state.inspectorPages.firstOrNull()
    val taskPanel = state.taskPanel
    var hiddenPlanSignature by rememberSaveable(activeSessionId) { mutableStateOf<String?>(null) }
    var planObservedIncomplete by rememberSaveable(activeSessionId, taskPanel?.planId) {
        mutableStateOf(false)
    }
    val autoHideDelay = completedPlanAutoHideDelay(taskPanel, uiState.isGenerating, planObservedIncomplete)
    // 打开会话时就已完成的计划不再出现；本次看着完成的计划停留片刻后自动收起。
    val planBarVisible = isTaskPlanBarVisible(taskPanel, hiddenPlanSignature) && autoHideDelay != 0L
    // 退场动画期间计划已不再可见，仍用最后一次可见的状态绘制，避免内容瞬间消失。
    var lastVisiblePlan by remember(activeSessionId) { mutableStateOf<TaskPanelUiState?>(null) }
    if (taskPanel != null && planBarVisible) lastVisiblePlan = taskPanel
    LaunchedEffect(taskPanel?.visibilitySignature(), autoHideDelay) {
        if (taskPanel?.isCompleted == false) planObservedIncomplete = true
        val delayMs = autoHideDelay?.takeIf { it > 0 } ?: return@LaunchedEffect
        delay(delayMs)
        hiddenPlanSignature = taskPanel?.visibilitySignature()
    }
    // 运行坞：计划、生成、审批、后台任务与状态面板合成一行，清单收进统一任务页签，统计挂在回复下方。
    var inspectorTerminalSelected by rememberSaveable(activeSessionId) { mutableStateOf(false) }
    var requestedRunTab by remember(activeSessionId) { mutableStateOf<com.promenar.infinity.ui.chat.components.RunDetailTab?>(null) }
    // 从运行坞进入，定位到当前会话对应的分组。
    var handledJobsRequest by remember { mutableIntStateOf(state.backgroundJobsRequest) }
    LaunchedEffect(state.backgroundJobsRequest) {
        if (state.backgroundJobsRequest == handledJobsRequest) return@LaunchedEffect
        handledJobsRequest = state.backgroundJobsRequest
        inspectorTerminalSelected = false
        requestedRunTab = com.promenar.infinity.ui.chat.components.RunDetailTab.BACKGROUND
        actions.onSetInspectorPages(openChatPageRoot(ChatPage.Run))
    }
    val agentActivity = com.promenar.infinity.ui.chat.components.rememberAgentActivityState(fastTick = activeInspectorRoot == ChatPage.Run || activeInspectorRoot == ChatPage.Execution)
    val activitySummary = agentActivity?.summary
    var pendingQuoteLocateId by remember(activeSessionId) { mutableStateOf<String?>(null) }
    var selectedQuestion by remember(activeSessionId) { mutableStateOf<String?>(null) }
    var markedQuestion by remember(activeSessionId) { mutableStateOf<String?>(null) }
    var executionFilter by remember(activeSessionId) { mutableStateOf(ExecutionFilter.ALL) }
    var executionRequest by remember(activeSessionId) { mutableIntStateOf(0) }
    val directoryMessages = uiState.directoryMessages ?: fullSessionMessages
    val turnNumbers = remember(activeSessionId, directoryMessages) { numberTurns(directoryMessages) }
    // 清洗旧版工具信封和整理长文在后台执行：按 activeSessionId 持久持有状态避免 10Hz 卸载重建 ChatTurnMeter；
    // 流式尾部增长保留旧索引待后台原子替换，ID 集合收缩/变更时同步按剩余有效 ID 裁剪以严守“替换中回答禁复用”。
    val directoryState = remember(activeSessionId) {
        mutableStateOf(chatDirectoryIndex(emptyList()))
    }
    val directoryIdTracker = remember(activeSessionId) { DirectoryMessageIdTracker() }
    val directoryMessageIds = remember(directoryMessages) { directoryMessages.map { it.id } }
    if (directoryIdTracker.lastIds !== directoryMessageIds) {
        val previousIds = directoryIdTracker.lastIds
        if (previousIds.isNotEmpty() && !isDirectoryTailGrowthOnly(previousIds, directoryMessageIds)) {
            directoryState.value = directoryState.value.pruneToValidMessageIds(directoryMessageIds.toHashSet())
        }
        directoryIdTracker.lastIds = directoryMessageIds
    }
    LaunchedEffect(activeSessionId, directoryMessages) {
        directoryState.value = withContext(Dispatchers.Default) {
            chatDirectoryIndex(directoryMessages)
        }
    }
    val directoryIndex = directoryState.value
    var directoryOpen by remember(activeSessionId) { mutableStateOf(false) }
    var readingAnchor by remember(activeSessionId) { mutableStateOf<ReadingAnchor?>(null) }
    var destination by remember(activeSessionId) { mutableStateOf<ReadingAnchor?>(null) }
    LaunchedEffect(activeInspectorRoot) { if (activeInspectorRoot != null) directoryOpen = false }
    // 总览页仅用轻量摘要投影（跳过大段 stdout/stderr 正则脱敏），进入执行详情页再启用全量脱敏投影。
    val executionProjectionMode = when {
        inspectorTerminalSelected -> null
        activeInspectorRoot == ChatPage.Execution -> ExecutionProjectionMode.FULL
        activeInspectorRoot == ChatPage.Run -> ExecutionProjectionMode.SUMMARY
        else -> null
    }
    val executionHistory = rememberExecutionHistory(
        activeSessionId,
        executionProjectionMode != null,
        if (uiState.session?.id == activeSessionId) fullSessionMessages else emptyList(),
        agentActivity,
        uiState.isGenerating,
        liveToolKeys,
        mode = executionProjectionMode ?: ExecutionProjectionMode.SUMMARY,
    )
    val showExecutions: (String?, ExecutionFilter) -> Unit = { question, filter ->
        inspectorTerminalSelected = false
        selectedQuestion = question
        markedQuestion = null
        executionFilter = filter
        executionRequest++
        actions.onSetInspectorPages(openChatPageRoot(ChatPage.Execution))
    }
    LaunchedEffect(markedQuestion) {
        if (markedQuestion != null) { delay(2400); markedQuestion = null }
    }
    val boardTitle = state.stateBoard?.board?.title
    val pendingApprovals = (uiState.approvalRequest?.takeUnless { uiState.isApprovalSubmitting }?.calls?.size?.coerceAtLeast(1) ?: 0) +
        state.subagentApprovals.size
    // 本轮用时由运行坞按秒自行刷新，不在这里计时，避免整个会话内容逐秒重组。
    val turnStartedAt = state.generationStartedAt?.takeIf { uiState.isGenerating }
    val dock = com.promenar.infinity.ui.chat.components.runDockState(
        plan = lastVisiblePlan.takeIf { taskPanel != null && planBarVisible },
        isGenerating = uiState.isGenerating,
        pendingApprovals = pendingApprovals,
        runningJobs = activitySummary?.runningJobs ?: 0,
        enabledSchedules = activitySummary?.enabledSchedules ?: 0,
        boardTitle = boardTitle,
        awaitingAnswer = blockingPendingQuestion != null || blockingPendingSecretInput != null,
        elapsedMillis = null,
    )
    var lastDock by remember(activeSessionId) { mutableStateOf(dock) }
    if (dock != null) lastDock = dock
    val runDockVisible = dock != null
    val currentRunDockVisible by rememberUpdatedState(runDockVisible)

    val density = LocalDensity.current
    val cachedComposerHeightPx = ChatComposerHeightCache.shared.get(
        hasRunDock = runDockVisible,
        density = density.density,
        fontScale = density.fontScale,
    ) ?: 0
    var measuredComposerHeightPx by remember { mutableIntStateOf(0) }
    var measuredForRunDock by remember { mutableStateOf<Boolean?>(null) }
    val composerHeightPx = when {
        measuredComposerHeightPx > 0 && measuredForRunDock == runDockVisible -> measuredComposerHeightPx
        cachedComposerHeightPx > 0 -> cachedComposerHeightPx
        measuredComposerHeightPx > 0 -> measuredComposerHeightPx
        else -> 0
    }
    val currentComposerHeightPx by rememberUpdatedState(composerHeightPx)
    val composerHeight = with(density) { composerHeightPx.toDp() }
    val composerInsets = chatComposerInsets(composerHeight, runDockVisible = runDockVisible)
    val canCacheBaselineComposerHeight =
        inputText.isEmpty() &&
            selectedImageUris.isEmpty() &&
            draftDocuments.isEmpty() &&
            draftQuotes.isEmpty() &&
            !state.isImportingDocument &&
            state.composerQueue.items.isEmpty() &&
            !slashPaletteVisible &&
            taskPanel.takeUnless { planBarVisible } == null &&
            state.postProcessTasks.isEmpty()
    LaunchedEffect(
        measuredComposerHeightPx,
        runDockVisible,
        canCacheBaselineComposerHeight,
        density.density,
        density.fontScale,
    ) {
        if (measuredComposerHeightPx <= 0 || !canCacheBaselineComposerHeight) return@LaunchedEffect
        // 等运行坞与浮岛高度动画稳定后再写入进程级基线缓存，避免记录展开中途帧高度。
        delay(250L)
        ChatComposerHeightCache.shared.record(
            hasRunDock = runDockVisible,
            heightPx = measuredComposerHeightPx,
            density = density.density,
            fontScale = density.fontScale,
        )
    }
    val describeImagePrompt = stringResource(Res.string.chat_image_only_prompt)
    val documentOnlyPrompt = stringResource(Res.string.chat_document_only_prompt)

    // ═══════════════════════════════════════════════════════════
    //  智能视角追踪 — 顶锚展开 + 分模式跟随（Agent 追底 / Chat 停起点）
    //  新消息发送 → 按顶锚设置把提问推至顶部并按当前模式初始化追踪 →
    //  首屏内 0 抖动，超出一屏后按策略追底或停在阅读起点 →
    //  用户往回看 → 切断追踪 → 推到底、滑回尾部停下或点 FAB → 恢复追踪
    // ═══════════════════════════════════════════════════════════

    var autoFollowState by remember(activeSessionId) { mutableStateOf(ChatAutoFollowState.FOLLOWING) }
    val autoFollowEnabled = autoFollowState.enabled
    val turnAnchorTracker = remember(activeSessionId) { ChatTurnAnchorTracker() }
    var anchoredUserGroupKey by remember(activeSessionId) { mutableStateOf<String?>(null) }
    var turnAnchorTriggerNonce by remember(activeSessionId) { mutableIntStateOf(0) }
    var pendingAnchorCommand by remember(activeSessionId) { mutableStateOf<TurnAnchorScrollCommand?>(null) }
    var handledExternalTurnAnchorNonce by remember(activeSessionId) { mutableIntStateOf(0) }
    fun requestTurnAnchor(explicitUserGroupKey: String? = null) {
        turnAnchorTracker.requestUserTurnAnchor(explicitUserGroupKey)
        turnAnchorTriggerNonce++
    }
    LaunchedEffect(activeSessionId, state.turnAnchorExternalRequest?.nonce) {
        val req = state.turnAnchorExternalRequest ?: return@LaunchedEffect
        if (req.nonce > handledExternalTurnAnchorNonce) {
            handledExternalTurnAnchorNonce = req.nonce
            requestTurnAnchor(req.userGroupKey)
        }
    }

    val userScrollConnection = rememberTimelineAutoFollowConnection(
        state = { autoFollowState },
        onStateChange = { autoFollowState = it },
    )

    val approvalIdentity = visibleApproval?.let { it.identityHash ?: it.hashCode().toString() }
    // 具备全站顶部悬浮胶囊宿主时，上下文压缩终态（无可压缩/失败/无锚点）交由顶部胶囊自动消退，列表尾部仅保留进行中微行。
    val showCompressionFeedback = compressionState.isCompressing ||
        (globalNotice == null && (
            (compressionState.result != null && compressionState.anchoredNoticeId == null) ||
                compressionState.detail.isNotBlank()
        ))
    val trailingIndices = resolveChatTrailingItemIndices(
        pipelineGroupCount = pipelineGroups.size,
        hasCompression = showCompressionFeedback,
        hasQuestion = visiblePendingQuestion != null,
        hasSecretInput = visiblePendingSecretInput != null,
        hasBranchPlan = visiblePendingBranchPlan != null,
        hasSubmission = activeSubmission != null,
        leadingItemCount = leadingItemCount,
    )
    val compressionItemIndex = trailingIndices.compression
    val questionItemIndex = trailingIndices.question
    val secretInputItemIndex = trailingIndices.secretInput
    val branchPlanItemIndex = trailingIndices.branchPlan
    val approvalItemIndex = trailingIndices.approval
    // 最后一个真实内容项下标（不含 bottom_spacer），供“已离开底部”判定与顶锚画布测高共用。
    val lastContentListIndex = (
        trailingIndices.approval +
            (if (visibleApproval != null) 1 else 0) +
            subagentApprovalGroups.size - 1
        ).coerceAtLeast(lastGroupListIndex)

    // 目录与消息列表共享同一套尾部槽位，待办只记录类型和来源，不复制工具参数或保密值。
    val askSlotLabel = inspectorWords("等待回答", "Question")
    val secretSlotLabel = inspectorWords("保密输入", "Secure input")
    val branchSlotLabel = inspectorWords("分支方案", "Branch plan")
    val approvalSlotLabel = inspectorWords("等待审批", "Approval")
    val agentSlotPrefix = inspectorWords("子智能体 ", "Agent ")
    val agentSlotSuffix = inspectorWords(" 审批", " approval")
    val directorySlots = remember(
        directoryIndex.indexById,
        visiblePendingQuestion,
        visiblePendingQuestionIdentity,
        questionItemIndex,
        visiblePendingSecretInput,
        visiblePendingSecretIdentity,
        secretInputItemIndex,
        visiblePendingBranchPlan,
        visiblePendingBranchIdentity,
        branchPlanItemIndex,
        visibleApproval,
        approvalIdentity,
        approvalItemIndex,
        subagentApprovalGroups,
        lastContentListIndex,
        askSlotLabel,
        secretSlotLabel,
        branchSlotLabel,
        approvalSlotLabel,
        agentSlotPrefix,
        agentSlotSuffix,
    ) {
        buildList<DirectorySlot> {
            fun addSlot(key: String, label: String, owner: String?, index: Int) {
                if (index >= 0) add(DirectorySlot(DirectoryPending(key, label, directoryIndex.indexById[owner] ?: -1), index))
            }
            if (visiblePendingQuestion != null) addSlot("ask:$visiblePendingQuestionIdentity",
                askSlotLabel, visiblePendingQuestion.assistantMessageId, questionItemIndex)
            if (visiblePendingSecretInput != null) addSlot("secret:$visiblePendingSecretIdentity",
                secretSlotLabel, visiblePendingSecretInput.assistantMessageId, secretInputItemIndex)
            if (visiblePendingBranchPlan != null) addSlot("branch:$visiblePendingBranchIdentity",
                branchSlotLabel, visiblePendingBranchPlan.assistantMessageId, branchPlanItemIndex)
            if (visibleApproval != null) addSlot("approval:$approvalIdentity", approvalSlotLabel,
                visibleApproval.assistantMessageId, approvalItemIndex)
            subagentApprovalGroups.forEachIndexed { i, group ->
                addSlot(
                    "agent:" + group.first().id,
                    "$agentSlotPrefix${group.first().subagentIndex + 1}$agentSlotSuffix",
                    null,
                    lastContentListIndex - subagentApprovalGroups.lastIndex + i,
                )
            }
        }
    }
    val pendingTurns = remember(directorySlots) { directorySlots.mapNotNull { it.item.turnIndex.takeIf { n -> n >= 0 } }.toSet() }
    val readingIndex = remember(directoryIndex, pipelineGroupKeys, leadingItemCount, listState) {
        derivedStateOf {
            val at = listState.firstVisibleItemIndex - leadingItemCount
            when {
                at >= pipelineGroupKeys.size -> directoryIndex.turns.lastIndex.coerceAtLeast(0)
                else -> {
                    var cursor = at.coerceAtLeast(0)
                    while (cursor > 0 && pipelineGroupKeys[cursor] !in directoryIndex.indexById) cursor--
                    pipelineGroupKeys.getOrNull(cursor)?.let(directoryIndex.indexById::get) ?: 0
                }
            }
        }
    }
    fun saveReadingAnchor() {
        if (readingAnchor != null) return
        val at = listState.firstVisibleItemIndex - leadingItemCount
        val key = pipelineGroupKeys.getOrNull(at.coerceAtLeast(0)) ?: pipelineGroupKeys.lastOrNull() ?: return
        val slot = directorySlots.firstOrNull { it.position == listState.firstVisibleItemIndex }
        val offset = if (slot != null || at in pipelineGroupKeys.indices) listState.firstVisibleItemScrollOffset else 0
        readingAnchor = ReadingAnchor(key, offset, slot?.item?.key)
    }
    fun goToTurn(index: Int) {
        val turn = directoryIndex.turns.getOrNull(index) ?: return
        saveReadingAnchor()
        autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
        destination = ReadingAnchor(turn.key, 0)
        if (turn.key !in pipelineGroupKeys) actions.onEnsureMessageVisible(turn.key)
    }
    fun returnToReading() {
        val anchor = readingAnchor ?: return
        readingAnchor = null
        autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
        destination = anchor
        if (anchor.key !in pipelineGroupKeys) actions.onEnsureMessageVisible(anchor.key)
    }
    LaunchedEffect(destination, pipelineGroupKeys, leadingItemCount, directorySlots) {
        val target = destination ?: return@LaunchedEffect
        val (index, offset) = target.resolve(pipelineGroupKeys, leadingItemCount, directorySlots) ?: run {
            if (directoryMessages.none { it.id == target.key }) destination = null
            return@LaunchedEffect
        }
        // 等待新窗口的消息进入列表。主动定位与分页保位互斥。
        withFrameNanos { }
        autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
        markedQuestion = target.key
        if (animationsEnabled && kotlin.math.abs(index - listState.firstVisibleItemIndex) in 1..6)
            listState.animateScrollToItem(index, offset)
        else {
            listState.requestScrollToItem(index, offset)
            // 目标通常正好在新窗口首行。等该布局完成后再允许用户滑动触发下一页。
            withFrameNanos { }
        }
        if (destination == target) destination = null
    }

    val isUserScrolledAway by remember(pipelineGroups.size, uiState.isGenerating, lastContentListIndex, lastGroupListIndex) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) return@derivedStateOf false

            val targetIndex = if (uiState.isGenerating && lastGroupListIndex >= 0) {
                lastGroupListIndex
            } else {
                lastContentListIndex
            }
            if (targetIndex < 0) return@derivedStateOf false

            val targetItem = visibleItems.firstOrNull { it.index == targetIndex }
            isChatContentScrolledAway(
                visibleItemBottomPx = targetItem?.let { it.offset + it.size },
                viewportEndOffsetPx = layoutInfo.viewportEndOffset,
                afterContentPaddingPx = layoutInfo.afterContentPadding,
                thresholdPx = with(density) { 60.dp.toPx() },
            )
        }
    }

    val anchoredGroupIndex = remember(anchoredUserGroupKey, pipelineGroups) {
        val key = anchoredUserGroupKey ?: return@remember -1
        pipelineGroups.indexOfFirst { it.messages.firstOrNull()?.id == key }
    }
    val anchoredListIndex = if (anchoredGroupIndex >= 0) leadingItemCount + anchoredGroupIndex else -1
    val anchorTopGapPx = with(density) { ChatTurnTopAnchorGap.roundToPx() }
    val baseBottomSpacerDp = remember {
        chatItemSpacing(previous = null, current = ChatItemKind.ASSISTANT, isLast = true).afterDp.dp
    }
    val baseBottomSpacerPx = with(density) { baseBottomSpacerDp.roundToPx() }
    val provisionalTurnHeightPx = with(density) { 48.dp.roundToPx() }
    var lastMeasuredCushionPx by remember(activeSessionId) { mutableIntStateOf(0) }
    val turnAnchorCushionPx by remember(
        turnTopAnchorEnabled,
        anchoredListIndex,
        lastContentListIndex,
        anchorTopGapPx,
        baseBottomSpacerPx,
        provisionalTurnHeightPx,
    ) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo
            val contentAreaHeightPx = (layout.viewportEndOffset - layout.afterContentPadding).coerceAtLeast(0)
            val anchoredItem = if (anchoredListIndex >= 0) visible.firstOrNull { it.index == anchoredListIndex } else null
            val lastContentItem = if (lastContentListIndex >= 0) visible.firstOrNull { it.index == lastContentListIndex } else null
            resolveTurnTopAnchorCushionPx(
                enabled = turnTopAnchorEnabled && anchoredListIndex >= 0,
                anchoredListIndex = anchoredListIndex,
                lastContentListIndex = lastContentListIndex,
                firstVisibleItemIndex = visible.firstOrNull()?.index ?: -1,
                lastVisibleItemIndex = visible.lastOrNull()?.index ?: -1,
                anchoredItemOffsetPx = anchoredItem?.offset,
                lastContentItemBottomPx = lastContentItem?.let { it.offset + it.size },
                contentAreaHeightPx = contentAreaHeightPx,
                anchorTopGapPx = anchorTopGapPx,
                baseBottomSpacerPx = baseBottomSpacerPx,
                previousCushionPx = lastMeasuredCushionPx,
                provisionalTurnHeightPx = provisionalTurnHeightPx,
                viewportEndOffsetPx = layout.viewportEndOffset,
                anchorScrollPending = pendingAnchorCommand != null,
            )
        }
    }
    SideEffect { lastMeasuredCushionPx = turnAnchorCushionPx }

    suspend fun scrollItemAboveComposer(
        activeIndex: Int,
        force: Boolean = false,
        preserveTop: Boolean = approvalIdentity != null && activeIndex == approvalItemIndex,
    ) {
        if (activeIndex < 0 || (!force && !autoFollowState.enabled)) return

        val liveComposerInsets = chatComposerInsets(
            with(density) { currentComposerHeightPx.toDp() },
            runDockVisible = currentRunDockVisible,
        )
        val inputOverlapPx = with(density) { liveComposerInsets.streamingOverlap.roundToPx() }

        // 基于最新一次布局读取目标 item，做像素级遮挡校正。
        // 目标 item 不在组成窗口内时直接返回，由调用方先粗滚再重新校正。
        suspend fun correctActiveOverlap() {
            if (!force && !autoFollowState.enabled) return
            val layoutInfo = listState.layoutInfo
            val activeItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIndex }
                ?: return
            val targetBottom = layoutInfo.viewportEndOffset - inputOverlapPx
            val delta = computeScrollIntoViewDelta(
                itemOffset = activeItem.offset,
                itemSize = activeItem.size,
                viewportStart = layoutInfo.viewportStartOffset,
                targetBottom = targetBottom,
                preserveTop = preserveTop,
            )
            if (delta > 0 && listState.canScrollForward) {
                listState.scrollBy(delta.toFloat())
            }
        }

        val activeItemVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == activeIndex }
        if (!activeItemVisible) {
            // 超长审批卡从顶部定位，避免把当前待批调用顶出视口上方；普通尾项仍对齐到底部。
            listState.scrollToItem(activeIndex, if (preserveTop) 0 else 100_000)
            withFrameNanos { }
        }

        correctActiveOverlap()
    }

    suspend fun scrollToStreamingTail() = scrollItemAboveComposer(lastGroupListIndex)

    // 新用户消息或重生成/重试 → 按模式初始化跟随状态，开启顶锚时将提问气泡平滑推至顶栏下方。
    val latestUserGroupKey = remember(pipelineGroups) {
        pipelineGroups.lastOrNull { it.isUser }?.messages?.firstOrNull()?.id
    }
    val presentGroupKeySet = remember(pipelineGroupKeys) { pipelineGroupKeys.toHashSet() }
    val sessionReadyForAnchor = isTurnAnchorSessionReady(
        isLoading = uiState.isLoading,
        requestedSessionId = state.sessionId,
        loadedSessionId = uiState.session?.id,
    )
    ChatTurnAnchorScrollEffect(
        activeSessionId = activeSessionId,
        sessionReadyForAnchor = sessionReadyForAnchor,
        isGenerating = uiState.isGenerating,
        latestUserGroupKey = latestUserGroupKey,
        presentGroupKeySet = presentGroupKeySet,
        turnTopAnchorEnabled = turnTopAnchorEnabled,
        streamScrollMode = currentStreamScrollMode,
        turnAnchorTriggerNonce = turnAnchorTriggerNonce,
        tracker = turnAnchorTracker,
        listState = listState,
        pipelineGroups = pipelineGroups,
        leadingItemCount = leadingItemCount,
        lastGroupListIndex = lastGroupListIndex,
        anchorTopGapPx = anchorTopGapPx,
        animationsEnabled = animationsEnabled,
        autoFollowState = autoFollowState,
        pendingCommand = pendingAnchorCommand,
        onAnchoredUserGroupKeyChange = { anchoredUserGroupKey = it },
        onAutoFollowStateChange = { autoFollowState = it },
        onPendingCommandChange = { pendingAnchorCommand = it },
        scrollItemAboveComposer = { idx, force -> scrollItemAboveComposer(idx, force = force) },
    )

    // 新的审批请求排在消息与其它待响应卡之后，自动跟随只对齐最后一条消息时它会落在输入栏与键盘下方；
    // 出现时把审批卡滚到输入栏上方，并对超长审批卡保护顶边，确保当前待批项与批准按钮可见可点。
    LaunchedEffect(showCompressionFeedback, compressionState.isCompressing, compressionState.result) {
        if (!showCompressionFeedback) return@LaunchedEffect
        withFrameNanos { }
        scrollItemAboveComposer(compressionItemIndex)
    }
    LaunchedEffect(approvalIdentity) {
        if (approvalIdentity == null) return@LaunchedEffect
        withFrameNanos { }
        if (autoFollowState.shouldRevealBlockingCard) {
            scrollItemAboveComposer(approvalItemIndex, force = true, preserveTop = true)
        }
    }
    // 分支方案卡排在提问卡、保密输入卡之后：出现时滚到输入栏上方，三个选择按钮可见可点。
    LaunchedEffect(visiblePendingBranchIdentity) {
        if (visiblePendingBranchIdentity == null) return@LaunchedEffect
        withFrameNanos { }
        if (autoFollowState.shouldRevealBlockingCard) {
            scrollItemAboveComposer(branchPlanItemIndex, force = true, preserveTop = true)
        }
    }
    // 提问卡与保密输入卡紧跟在消息（与上下文压缩反馈）之后：出现时同样滚到输入栏上方，
    // 否则自动跟随只对齐最后一条消息，卡片会被输入栏盖住，只露出顶边。
    LaunchedEffect(visiblePendingQuestionIdentity) {
        if (visiblePendingQuestionIdentity == null) return@LaunchedEffect
        withFrameNanos { }
        if (autoFollowState.shouldRevealBlockingCard) {
            scrollItemAboveComposer(questionItemIndex, force = true, preserveTop = true)
        }
    }
    LaunchedEffect(visiblePendingSecretIdentity) {
        if (visiblePendingSecretIdentity == null) return@LaunchedEffect
        withFrameNanos { }
        if (autoFollowState.shouldRevealBlockingCard) {
            scrollItemAboveComposer(secretInputItemIndex, force = true, preserveTop = true)
        }
    }

    var focusedInlineTarget by remember(activeSessionId) { mutableStateOf<ChatInlineInputTarget?>(null) }
    var inlineRevealTarget by remember(activeSessionId) { mutableStateOf<ChatInlineInputTarget?>(null) }
    var inlineRevealNonce by remember(activeSessionId) { mutableIntStateOf(0) }
    fun requestInlineReveal(target: ChatInlineInputTarget) {
        autoFollowState = ChatAutoFollowState.FOLLOWING
        inlineRevealTarget = target
        inlineRevealNonce++
    }
    LaunchedEffect(visiblePendingQuestionIdentity) {
        if (visiblePendingQuestionIdentity == null && focusedInlineTarget == ChatInlineInputTarget.QUESTION) {
            focusedInlineTarget = null
        }
    }
    LaunchedEffect(visiblePendingSecretIdentity) {
        if (visiblePendingSecretIdentity == null && focusedInlineTarget == ChatInlineInputTarget.SECRET_INPUT) {
            focusedInlineTarget = null
        }
    }
    LaunchedEffect(inlineRevealNonce) {
        if (inlineRevealNonce <= 0) return@LaunchedEffect
        val targetIndex = when (inlineRevealTarget) {
            ChatInlineInputTarget.QUESTION -> questionItemIndex.takeIf { visiblePendingQuestion != null }
            ChatInlineInputTarget.SECRET_INPUT -> secretInputItemIndex.takeIf { visiblePendingSecretInput != null }
            null -> null
        } ?: return@LaunchedEffect
        withFrameNanos { }
        scrollItemAboveComposer(targetIndex, force = true)
    }

    val latestAssistantMsg = uiState.messages.lastOrNull { it.role == MessageRole.ASSISTANT }
    val followContentLength = (latestAssistantMsg?.content?.length ?: 0) +
        (latestAssistantMsg?.reasoning?.length ?: 0) +
        if (streamingOverlayFlow == null) uiState.streamingContent.length else 0

    // 生成中跟随当前 AI item 的尾部。不能锚定 bottom_spacer：超长思考块生成时
    // spacer 往往不在 LazyColumn 组成窗口内，bringIntoView 会退化成 no-op。
    LaunchedEffect(
        uiState.isGenerating,
        focusedInlineTarget,
        latestAssistantMsg?.id,
        followContentLength,
        ragPhases.size,
        composerHeightPx,
        pendingAnchorCommand,
    ) {
        if (uiState.isGenerating && autoFollowState.enabled && pendingAnchorCommand == null && !listState.isScrollInProgress && focusedInlineTarget == null) {
            scrollToStreamingTail()
        }
    }
    val latestAutoFollowEnabled by rememberUpdatedState(autoFollowState.enabled)
    val latestPendingAnchorCommand by rememberUpdatedState(pendingAnchorCommand)
    val latestFocusedInlineTarget by rememberUpdatedState(focusedInlineTarget)
    val latestScrollToStreamingTail by rememberUpdatedState(::scrollToStreamingTail)
    LaunchedEffect(uiState.isGenerating, streamingOverlayFlow) {
        val overlayFlow = streamingOverlayFlow ?: return@LaunchedEffect
        if (!uiState.isGenerating) return@LaunchedEffect
        overlayFlow
            .map { it.content.length }
            .distinctUntilChanged()
            .conflate()
            .collect { length ->
                if (length > 0 && latestAutoFollowEnabled && latestPendingAnchorCommand == null && !listState.isScrollInProgress && latestFocusedInlineTarget == null) {
                    latestScrollToStreamingTail()
                }
            }
    }

    // 输入区首次测量、多行输入、卡片展开与 IME 动画都会改变尾部可见范围。
    // 同时观察目标条目的位置与高度，覆盖流结束后的操作行、内联输入框与异步解析。
    val imeInsets = WindowInsets.ime
    // Android 按返回键收起软键盘不会清除输入框焦点；若用户期间手动上滑后再次点开软键盘，
    // 监听 IME 高度抬升并在聚焦内联卡片时立即恢复自动跟随，避免输入框再次被输入浮岛遮挡。
    LaunchedEffect(focusedInlineTarget) {
        val target = focusedInlineTarget ?: return@LaunchedEffect
        var previousImeBottom = imeInsets.getBottom(density)
        snapshotFlow { imeInsets.getBottom(density) }.collect { imeBottom ->
            if (shouldRevealInlineInputOnImeChange(previousImeBottom, imeBottom, autoFollowState.enabled)) {
                requestInlineReveal(target)
            }
            previousImeBottom = imeBottom
        }
    }
    var initialWindowSettled by remember(activeSessionId) { mutableStateOf(inInspectionMode) }
    val followTargetIndex = resolveChatFollowTargetIndex(
        lastGroupListIndex = lastGroupListIndex,
        indices = trailingIndices,
        hasCompression = showCompressionFeedback,
        hasQuestion = visiblePendingQuestion != null,
        hasSecretInput = visiblePendingSecretInput != null,
        hasBranchPlan = visiblePendingBranchPlan != null,
        hasSubmission = activeSubmission != null,
        hasApproval = approvalIdentity != null,
        focusedInlineTarget = focusedInlineTarget,
    )
    LaunchedEffect(activeSessionId, followTargetIndex) {
        if (followTargetIndex < 0) initialWindowSettled = true
    }
    LaunchedEffect(activeSessionId, followTargetIndex, approvalIdentity) {
        if (followTargetIndex < 0) return@LaunchedEffect

        snapshotFlow {
            val layout = listState.layoutInfo
            val target = layout.visibleItemsInfo.firstOrNull { it.index == followTargetIndex }
            listOf(
                currentComposerHeightPx, imeInsets.getBottom(density), layout.viewportEndOffset,
                layout.afterContentPadding, layout.totalItemsCount,
                target?.offset ?: Int.MIN_VALUE, target?.size ?: 0,
                if (pendingAnchorCommand == null) 1 else 0,
            )
        }.conflate().collect { geometry ->
            if (geometry[0] <= 0 || geometry[2] <= 0 || geometry[4] == 0) return@collect
            if (!autoFollowState.enabled || pendingAnchorCommand != null || listState.isScrollInProgress) {
                if (!autoFollowState.enabled) initialWindowSettled = true
                return@collect
            }
            // 布局状态变化可能在测量过程中交给收集方，只让出调度时仍可能在测量中途恢复（发行设备测试 API 31 复现
            // performMeasureAndLayout called during measure layout）。等到下一帧的帧回调再滚动：这里一定不在测量布局中，
            // 与 Compose 自带滚动动画调用 scrollBy 的时机一致，校正最多晚一帧。
            withFrameNanos { }
            if (autoFollowState.enabled && pendingAnchorCommand == null && !listState.isScrollInProgress) {
                scrollItemAboveComposer(followTargetIndex)
                initialWindowSettled = true
            }
        }
    }

    TimelinePrependAnchorEffect(
        sessionKey = activeSessionId.orEmpty(),
        listState = listState,
        contentKeys = pipelineGroupKeys,
        leadingItemCount = leadingItemCount,
        navigating = destination != null,
    )
    TimelineAutoLoadOlderEffect(
        sessionKey = activeSessionId.orEmpty(),
        listState = listState,
        historyWindow = uiState.historyWindow,
        initialSettled = initialWindowSettled,
        navigating = destination != null,
        onLoadOlder = actions.onLoadOlderHistory,
    )

    // 用户主动滑回尾部（含惯性）停下时恢复追踪；若最近手势是在下拉看顶部且下方仍有余量，保持停留在阅读位置不弹回。
    LaunchedEffect(activeSessionId, followTargetIndex) {
        if (followTargetIndex < 0) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling || autoFollowState.enabled) return@collect
            val layout = listState.layoutInfo
            val overlapPx = with(density) {
                chatComposerInsets(
                    currentComposerHeightPx.toDp(),
                    runDockVisible = currentRunDockVisible,
                ).streamingOverlap.roundToPx()
            }
            val tailOverflow = layout.visibleItemsInfo.firstOrNull { it.index == followTargetIndex }
                ?.let { it.offset + it.size - (layout.viewportEndOffset - overlapPx) }
            val next = ChatAutoFollowPolicy.afterScrollSettled(
                state = autoFollowState,
                tailOverflowPx = tailOverflow,
                canScrollForward = listState.canScrollForward,
                tolerancePx = with(density) { ChatAutoFollowResumeTolerance.roundToPx() },
            )
            if (next != autoFollowState) autoFollowState = next
        }
    }

    // 会话内工作区媒体：解析环境、操作提示与播放协调（会话切换时暂停）。
    // 使用首帧即确定的 activeSessionId，避免异步会话回源时变更 staticCompositionLocalOf 触发整棵会话树强制重组。
    val mediaSnackbarHostState = remember { SnackbarHostState() }
    val mediaMessenger = com.promenar.infinity.ui.media.rememberSnackbarMediaMessenger(mediaSnackbarHostState)
    val workspaceMedia = com.promenar.infinity.ui.media.rememberSessionWorkspaceMedia(
        sessionId = activeSessionId,
        onLocate = actions.onLocateWorkspacePath,
    )
    // 浮岛光效与生成状态指示共用的生成阶段：有待批准的调用或待回答的提问时为等待审批；审批已批准执行中立即切回工具执行态。
    val motionPhase = com.promenar.infinity.ui.common.motion.generationMotionPhase(
        phase = state.generationPhase,
        awaitingUser = visibleApproval != null || state.subagentApprovals.isNotEmpty() ||
            blockingPendingQuestion != null || blockingPendingSecretInput != null,
    )
    CompositionLocalProvider(
        com.promenar.infinity.ui.media.LocalWorkspaceMedia provides workspaceMedia,
        com.promenar.infinity.ui.media.LocalMediaMessenger provides mediaMessenger,
        LocalBackgroundJobLabels provides rememberBackgroundJobLabels(),
    ) {
    ChatGenerationMotionProvider(
        streamingOverlayFlow = streamingOverlayFlow,
        fallbackStreamingContent = uiState.streamingContent,
        phase = motionPhase,
        retry = state.generationRetry,
        sessionKey = activeSessionId,
        latestAssistantMsg = latestAssistantMsg,
        sessionModelId = uiState.session?.modelId,
        generationStartedAt = state.generationStartedAt,
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPlaced { chatRootBoundsRef.value = it.boundsInRoot() }
            .testTag(UiTags.CHAT_ROOT),
    ) {
        val hostMaxWidth = maxWidth
        val rootIsShortHeight = maxHeight < 785.dp
        // 宽窗口（折叠屏内屏、平板）：固定分栏与扩大抽屉；竖屏：同窗口 93% 全高熏黑毛玻璃上滑抽屉。
        // 三形态共享同一份 state.inspectorPages 层级，折叠开合瞬间无缝衔接且零状态丢失。
        val inspectorMode = com.promenar.infinity.ui.common.LocalInfinityInspectorLayout.current
        val inspectorRoot = activeInspectorRoot?.takeIf { inspectorMode }
        val portraitDrawerOpen = !inspectorMode && activeInspectorRoot != null && !state.portraitDrawerSuspended
        val toggleInspectorPage: (ChatPage) -> Unit = { page ->
            val oldPages = if (inspectorTerminalSelected) emptyList() else state.inspectorPages
            inspectorTerminalSelected = false
            actions.onSetInspectorPages(toggleChatInspector(oldPages, page))
        }
        var lastInspectorRoot by rememberSaveable(activeSessionId) {
            mutableStateOf(state.initialLastInspectorRoot)
        }
        SideEffect { activeInspectorRoot?.let { lastInspectorRoot = it.token } }
        var inspectorWidened by rememberSaveable { mutableStateOf(false) }
        val inspectorResize = com.promenar.infinity.ui.common.LocalInfinityInspectorResize.current
            ?: if (inspectorMode && !com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop) rememberTouchInspectorWidth() else null
        var draggingInspectorWidth by remember { mutableStateOf<androidx.compose.ui.unit.Dp?>(null) }
        val desktopWidthEnabled = LocalInspectorLayout.current != null
        val bodyMaxWidth = if (desktopWidthEnabled) 812.dp else InfinitySpacing.ChatMaxWidth
        val customInspectorWidth = draggingInspectorWidth ?: inspectorResize?.persistedWidthDp?.dp?.takeUnless { inspectorWidened }
        val isResizingInspector = draggingInspectorWidth != null
        // 浏览器页签加宽时铺满会话区，只留左侧一条边距，再按一次恢复；桌面端支持拖拽自定义宽度并持久化记忆。
        val inspectorWidth = if (inspectorWidened && inspectorRoot == ChatPage.Browser) hostMaxWidth - BrowserMaximizedInset
        else com.promenar.infinity.ui.common.resolveDesktopInspectorWidth(
            hostMaxWidth,
            customInspectorWidth ?: 376.dp.takeIf { desktopWidthEnabled && !inspectorWidened },
            inspectorWidened,
        )
        // 让位后会话仍够宽（折叠屏内屏、平板默认 360dp）时固定分栏；加宽或窄宽窗放不下时以贴右缘全高抽屉覆盖。
        val inspectorFloats = com.promenar.infinity.ui.common.infinityInspectorPlacement(hostMaxWidth, inspectorWidth) ==
            com.promenar.infinity.ui.common.InfinityInspectorPlacement.Float
        val inspectorDockedOpen = inspectorRoot != null && !inspectorFloats
        val inspectorOverlayOpen = inspectorRoot != null && inspectorFloats
        val restoredWidth = com.promenar.infinity.ui.common.resolveDesktopInspectorWidth(
            hostMaxWidth, inspectorResize?.persistedWidthDp?.dp ?: 376.dp.takeIf { desktopWidthEnabled }, widened = false,
        )
        val canRestoreToDocked = inspectorWidened &&
            com.promenar.infinity.ui.common.infinityInspectorCanDock(hostMaxWidth, restoredWidth)
        val dismissOverlayInspector: () -> Unit = {
            if (canRestoreToDocked) inspectorWidened = false else actions.onSetInspectorPages(emptyList())
        }
        // 顶栏始终横跨全宽，检视器在顶栏下方、统一贴右缘 8dp 并通底 8dp。固定分栏时会话列与输入浮岛整体收到检视器左侧；
        // 其余时候右缘常驻边缘条，只有正文列表在末端多留出边缘条的宽度，输入浮岛保持居中、左右对称。
        val animatedChatEndReserved by animateDpAsState(
            targetValue = if (inspectorMode && inspectorDockedOpen) inspectorWidth + com.promenar.infinity.ui.common.InfinityInspectorGutter else 0.dp,
            animationSpec = tween(InfinityMotion.effectiveDurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
            label = "chat_inspector_reserved",
        )
        val chatEndReserved = if (isResizingInspector && inspectorMode && inspectorDockedOpen) {
            inspectorWidth + com.promenar.infinity.ui.common.InfinityInspectorGutter
        } else {
            animatedChatEndReserved
        }
        // 仅在工具条显隐时做过渡。窗口收放过程中按当帧实际边距为工具条留位。
        val stripVisibility by animateFloatAsState(
            targetValue = if (inspectorMode && !inspectorDockedOpen) 1f else 0f,
            animationSpec = tween(InfinityMotion.effectiveDurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
            label = "chat_strip_inset",
        )
        val chatStripInset = com.promenar.infinity.ui.common.infinityInspectorStripInset(
            hostMaxWidth, bodyMaxWidth, InfinitySpacing.ChatHorizontal,
        ) * stripVisibility
        val canvasSession = com.promenar.infinity.ui.canvas.LocalCanvasSession.current?.takeIf { it.sessionId == activeSessionId }
        // 工作台可回看已完成的清单。运行坞按原有节奏自动收起。
        val sidePlan = taskPanel?.takeIf { planBarVisible && it.totalCount > 0 }
        val desktopLayout = LocalInspectorLayout.current.takeIf { inspectorMode }
        val panels = desktopLayout ?: remember { WorkbenchTaskPanels() }
        val taskSections = panels.taskSections(
            canPin = inspectorMode,
            compactHeight = !inspectorMode && (rootIsShortHeight || density.fontScale > 1.1f),
            sessionId = activeSessionId,
            messages = if (uiState.session?.id == activeSessionId) uiState.messages else emptyList(),
            plan = taskPanel?.takeIf { it.totalCount > 0 },
            activity = agentActivity,
            executions = executionHistory.rows,
            onShowExecutions = { showExecutions(null, it) },
            generating = uiState.isGenerating,
            startedAt = turnStartedAt,
            openOutputs = {
                inspectorTerminalSelected = false
                actions.onSetInspectorPages(openChatPageRoot(ChatPage.Canvas))
            },
            requestedTab = requestedRunTab,
            consumeRequest = { requestedRunTab = null },
            onContinue = actions.onContinueTask,
            onComplete = actions.onCompleteTask,
            onHidePlan = { hiddenPlanSignature = sidePlan?.visibilitySignature() },
            onClearPlan = actions.onClearCompletedTask,
        )
        val sideArtifacts = canvasSession?.artifacts.orEmpty()
        val sideCandidates = canvasSession?.candidates.orEmpty()
        val sideBoard = state.stateBoard?.takeIf { it.board != null }
        // 任务面板完整展示本会话持久保留的任务与定时记录，不受 RunDock 10 分钟静默窗口隐藏。
        val hasRunContent = taskSections.hasContent
        // 功能面板统一入口：窄窗口顶栏按钮与宽窗口检视器页签、边缘条共用这一份条目，排序与可用性一致。
        // 状态面板在本会话被 Agent 调用过后保持可用，内容清空也不再回到“未使用”。
        var hubUsedToken by rememberSaveable(activeSessionId) { mutableStateOf("") }
        val hubUsed = remember(hubUsedToken, sideBoard != null) {
            panelHubUsage(
                restorePanelHubUsage(hubUsedToken),
                panelHubActive(sideBoard != null),
            )
        }
        SideEffect { savePanelHubUsage(hubUsed).let { if (it != hubUsedToken) hubUsedToken = it } }
        val finishedJobCount = remember(agentActivity?.jobs) {
            agentActivity?.jobs?.count { it.state.isTerminal } ?: 0
        }
        val runDockLabel = if (dock != null && dock.label !is com.promenar.infinity.ui.chat.components.RunDockLabel.Board) {
            com.promenar.infinity.ui.chat.components.runDockLabelText(dock)
        } else null
        val runSummary = when {
            runDockLabel != null -> runDockLabel
            finishedJobCount > 0 -> stringResource(Res.string.run_detail_jobs_finished, finishedJobCount)
            else -> stringResource(Res.string.panel_hub_idle)
        }
        val workspaceSummary = if (state.workspace != null) workspaceStatusName(state.workspace) else null
        val artifactCountLabel = if (sideArtifacts.isNotEmpty()) {
            pluralStringResource(Res.plurals.chat_inspector_count, sideArtifacts.size, sideArtifacts.size)
        } else null
        val candidateCountLabel = if (sideCandidates.isNotEmpty()) {
            pluralStringResource(Res.plurals.panel_hub_canvas_candidates, sideCandidates.size, sideCandidates.size)
        } else null
        val hubSummaries = mapOf(
            ChatPage.Run to runSummary,
            ChatPage.Explorer to panelHubJoin(listOf(workspaceSummary, artifactCountLabel, candidateCountLabel)),
            ChatPage.Git to panelHubGitSummary(state.gitEntry ?: state.gitSummary),
            ChatPage.Browser to panelHubBrowserSummary(state.browser),
            ChatPage.State to boardTitle,
            ChatPage.Production to state.production.title,
        )
        // 宽窗口（右侧固定/扩大抽屉）与竖屏（底部 93% 熏黑上滑抽屉）统一走同一套页签层级。
        val currentOnSetInspectorPages by rememberUpdatedState(actions.onSetInspectorPages)
        val openHubPage: (ChatPage) -> Unit = remember(activeSessionId) {
            { page ->
                if (page == ChatPage.Run) requestedRunTab = null
                if (page == ChatPage.Execution) {
                    selectedQuestion = null
                    executionFilter = ExecutionFilter.ALL
                    executionRequest++
                }
                currentOnSetInspectorPages(openChatPageRoot(page))
            }
        }
        val hubCapabilities = com.promenar.infinity.platform.LocalPlatformCapabilities.current
        val hubEntries = chatPanelHubEntries(
            signals = ChatPanelHubSignals(
                generating = uiState.isGenerating,
                pendingApprovals = pendingApprovals,
                runningJobs = activitySummary?.runningJobs ?: 0,
                browser = if (hubCapabilities.supportsBuiltInBrowser) state.browser?.mode else null,
                canvasCandidates = sideCandidates.size,
                hasStateBoard = sideBoard != null,
                production = state.production,
                used = hubUsed,
            ),
            summary = hubSummaries::get,
            onOpen = openHubPage,
            includeBrowser = hubCapabilities.supportsBuiltInBrowser,
        )
        val stripEntries = remember(hubEntries) {
            hubEntries.map { entry ->
                entry.copy(onOpen = { inspectorTerminalSelected = false; entry.onOpen() })
            }
        }
        val openTerminalOnDesktop: (() -> Unit)? = if (supportsInspectorTerminalTab()) {
            {
                inspectorTerminalSelected = true
                actions.onSetInspectorPages(openChatPageRoot(ChatPage.Run))
            }
        } else {
            null
        }
        // 快速查找仍可直达产物列表，兼容外接键盘原有的 Alt+4。
        val shortcutEntries = if (sideArtifacts.isEmpty() && sideCandidates.isEmpty()) stripEntries else {
            stripEntries + PanelHubEntry(ChatPage.Canvas, null, 0, false, true, onOpen = {
                inspectorTerminalSelected = false
                openHubPage(ChatPage.Canvas)
            })
        }
        if (desktopLayout != null && activeSessionId != null) {
            desktopLayout.BindPanelShortcuts(activeSessionId, shortcutEntries, openTerminalOnDesktop)
        } else if (activeSessionId != null) {
            val finder = com.promenar.infinity.ui.common.LocalTouchQuickFind.current
            if (finder != null) {
                val shortcuts = shortcutEntries.filter { it.available }.sortedBy { it.page.ordinal }.map {
                    com.promenar.infinity.ui.common.QuickItem(
                        it.page.token, it.page.inspectorTabLabel(), inspectorWords("当前会话", "This chat"),
                        com.promenar.infinity.ui.common.QuickKind.Panel, it.page.searchAliases(), it.page.hubIcon,
                    )
                }
                finder.BindPanels(activeSessionId, shortcuts) { id ->
                    shortcutEntries.firstOrNull { it.available && it.page.token == id }?.onOpen?.invoke()
                }
            }
        }
        // 会话列表把自己录进背景来源：仅在毛玻璃材质下启用录制；环境光省电档跳过背景录制，顶栏/悬浮检视器/胶囊条/浮岛同步切至实底。
        val composerSurface = LocalInfinityMotionStyles.current.surface
        val chatBackdrop = com.promenar.infinity.ui.common.rememberBackdropSource(
            enabled = composerSurface == com.promenar.infinity.ui.theme.ComposerSurfaceStyle.FROSTED,
        )
        val composerBackdrop = chatBackdrop
        val jumpToApproval: () -> Unit = {
            scope.launch {
                // 审批卡与子代理审批组都排在底部留白之前，跳到其中第一项。
                val pendingItems = (if (uiState.approvalRequest?.takeUnless { uiState.isApprovalSubmitting } != null) 1 else 0) +
                    (if (state.pendingQuestion != null) 1 else 0) + (if (state.pendingSecretInput != null) 1 else 0) +
                    (if (pendingBranchPlan != null) 1 else 0) + subagentApprovalGroups.size
                val target = listState.layoutInfo.totalItemsCount - 1 - pendingItems
                listState.animateScrollToItem(target.coerceAtLeast(0))
            }
        }
        // 三形态共用的可左右滑动检视器正文：大页签之间由 HorizontalPager 跟手滑动切换，页内边界自动接力；
        // 存在栈式子页（如制作定位文件）时锁定外层横滑并叠放子页。
        val availableInspectorKey = hubEntries.map { it.page to it.available }
        val availableInspectorPages = remember(availableInspectorKey) {
            hubEntries.filter { it.available }.map { it.page }.ifEmpty { listOf(ChatPage.Run) }
        }
        val stackedInspectorPage = state.inspectorPages.lastOrNull()?.takeIf { state.inspectorPages.size > 1 }
        val renderInspectorBody: @Composable (ChatPage, Boolean, Boolean, Boolean) -> Unit =
            { shownRoot, collapseOnAction, animateTabSwitch, inspectorExposed ->
            val revealApproval: () -> Unit = {
                if (collapseOnAction) actions.onSetInspectorPages(emptyList())
                else if (inspectorFloats) dismissOverlayInspector()
                jumpToApproval()
            }
            val activeRoot = shownRoot.takeIf { it in availableInspectorPages } ?: availableInspectorPages.first()
            val inspectorPager = rememberChatInspectorPager(
                tabs = availableInspectorPages,
                selected = activeRoot,
                onSelect = { page ->
                    if (page != state.inspectorPages.firstOrNull()) {
                        actions.onSetInspectorPages(openChatPageRoot(page))
                    }
                },
                sessionId = activeSessionId,
                motion = animateTabSwitch,
            )
            val outerPagerState = inspectorPager.state
            val heldStacked = rememberLastNonNull(stackedInspectorPage, key = "inspector-stacked-page")
            val stackedVisible = stackedInspectorPage != null && heldStacked != null
            val stackedVisibility = remember { MutableTransitionState(stackedVisible) }.apply {
                targetState = stackedVisible
            }
            Box(Modifier.fillMaxSize().clipToBounds()) {
                androidx.compose.foundation.pager.HorizontalPager(
                    state = outerPagerState,
                    beyondViewportPageCount = 0,
                    userScrollEnabled = !inspectorPager.switching && stackedInspectorPage == null && !hubCapabilities.isDesktop,
                    key = { inspectorPager.pages[it].token },
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val page = inspectorPager.pages[pageIndex]
                    Box(Modifier.fillMaxSize().clipToBounds()) {
                        when (page) {
                            ChatPage.Execution -> ChatInspectorRunTab(
                                pendingApprovals = pendingApprovals,
                                onJumpToApproval = revealApproval,
                                hasRunContent = true,
                            ) {
                                ExecutionPanel(
                                    rows = executionHistory.rows,
                                    turn = selectedQuestion?.let { turnNumbers[it] },
                                    onClearTurn = { selectedQuestion = null },
                                    onLocate = { row ->
                                        row.userMessageId?.let { question ->
                                            if (collapseOnAction) actions.onSetInspectorPages(emptyList())
                                            else if (inspectorFloats) dismissOverlayInspector()
                                            autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
                                            markedQuestion = question
                                            pendingQuoteLocateId = question
                                            actions.onEnsureMessageVisible(question)
                                        }
                                    },
                                    onClear = executionHistory.clear,
                                    activity = agentActivity,
                                    loading = executionHistory.loading,
                                    initialFilter = executionFilter,
                                    sessionId = activeSessionId,
                                    resetToken = executionRequest,
                                    verifySource = workbench?.let { w -> { path, line -> w.checkedSource(path,line) != null } },
                                    onOpenSource = workbench?.let { w -> { path, line ->
                                        scope.launch {
                                            w.checkedSource(path,line)?.let { source ->
                                                w.linked = source
                                                actions.onSetInspectorPages(openChatPageRoot(ChatPage.Explorer))
                                            }
                                        }
                                    } },
                                )
                            }
                            ChatPage.Run -> ChatInspectorRunTab(
                                pendingApprovals = pendingApprovals,
                                onJumpToApproval = revealApproval,
                                hasRunContent = hasRunContent,
                            ) {
                                Column(Modifier.fillMaxSize()) {
                                    if (desktopLayout == null) {
                                        if (inspectorMode) taskSections.pinned()
                                    }
                                    Box(Modifier.weight(1f).fillMaxWidth()) { taskSections.tasks() }
                                }
                            }
                            ChatPage.Canvas -> Unit // 产物列表在资源层级内渲染。
                            ChatPage.State -> if (sideBoard == null) {
                                ChatInspectorStateEmpty()
                            } else {
                                com.promenar.infinity.ui.chat.components.StateBoardContent(
                                    snapshot = sideBoard,
                                    isGenerating = uiState.isGenerating,
                                    onEdit = actions.onEditState,
                                    onRemove = actions.onRemoveState,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            ChatPage.Production -> {
                                val sessionId = uiState.session?.id
                                val source = state.productionSource
                                if (sessionId == null || source == null) {
                                    ChatInspectorProductionEmpty()
                                } else {
                                    com.promenar.infinity.ui.production.ProductionPanel(
                                        sessionId = sessionId,
                                        source = source,
                                        services = com.promenar.infinity.ui.production.rememberProductionPanelServices(
                                            sessionId,
                                            source,
                                            openRoute = com.promenar.infinity.ui.chat.LocalSessionSettingsNavigation.current?.openRoute,
                                            sendPanelMessage = actions.onSendProductionReview,
                                            sendSessionPrompt = actions.onSendProductionPrompt,
                                        ),
                                        onLocate = actions.onLocateWorkspacePath,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            ChatPage.Explorer, ChatPage.Git, ChatPage.Browser -> {
                                val allowCapture = inspectorExposed && !attachmentMenuCoversWindow && page == activeRoot &&
                                    outerPagerState.settledPage == pageIndex && !outerPagerState.isScrollInProgress &&
                                    stackedVisibility.isIdle && !stackedVisibility.currentState && !stackedVisibility.targetState
                                CompositionLocalProvider(
                                    com.promenar.infinity.ui.browser.LocalBrowserWindowCaptureAllowed provides allowCapture,
                                ) {
                                    if (inspectorPageSlot != null) inspectorPageSlot(page, null)
                                    else inspectorPageContent()
                                }
                            }
                        }
                    }
                }
                // 栈式推入的二级覆盖页（如制作页内定位工作区文件）叠在大页签之上。
                AnimatedVisibility(
                    visibleState = stackedVisibility,
                    enter = InfinityMotion.sharedAxisXEnter(forward = true),
                    exit = InfinityMotion.sharedAxisXExit(forward = false),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val activeStacked = heldStacked
                    if (activeStacked != null) {
                        val chrome = com.promenar.infinity.ui.common.LocalFrostedChromeMaterial.current
                        Surface(
                            color = if (activeStacked == ChatPage.Canvas) {
                                MaterialTheme.colorScheme.background.copy(alpha = 1f)
                            } else {
                                chrome?.let { it.frostedTint?.copy(alpha = 0.96f) ?: it.container }
                                    ?: MaterialTheme.colorScheme.background
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                val allowCapture = inspectorExposed && !attachmentMenuCoversWindow && stackedInspectorPage == activeStacked &&
                                    !transition.isRunning && transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
                                CompositionLocalProvider(
                                    com.promenar.infinity.ui.browser.LocalBrowserWindowCaptureAllowed provides allowCapture,
                                ) {
                                    if (activeStacked == ChatPage.Canvas) {
                                        BackHandler(enabled = stackedInspectorPage == ChatPage.Canvas, onBack = actions.onInspectorBack)
                                        com.promenar.infinity.ui.canvas.ResourceArtifactsPage(canvasSession, actions.onInspectorBack)
                                    } else if (inspectorPageSlot != null) {
                                        inspectorPageSlot(activeStacked, actions.onInspectorBack)
                                    } else inspectorPageContent()
                                }
                            }
                        }
                    }
                }
            }
        }
        val platformCapabilities = LocalPlatformCapabilities.current
        val showTouchLock = !platformCapabilities.isDesktop && !inspectorMode
        val effectiveRunMode = if (platformCapabilities.supportsLocalLinuxRuntime) state.runMode else null
        val compactDirectory = !inspectorMode || hostMaxWidth < 720.dp
        val directoryWidth = if (platformCapabilities.isDesktop) 380.dp else 330.dp
        val directorySpace by animateDpAsState(
            if (directoryOpen && !compactDirectory) directoryWidth else 0.dp,
            tween(if (animationsEnabled) 210 else 0), label = "会话目录让位",
        )
        val directoryFocus = androidx.compose.ui.platform.LocalFocusManager.current
        fun openDirectory() {
            directoryFocus.clearFocus()
            if (activeInspectorRoot != null) actions.onSetInspectorPages(emptyList())
            inspectorTerminalSelected = false
            directoryOpen = true
        }
        Scaffold(
            modifier = Modifier.padding(end = directorySpace),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
              com.promenar.infinity.ui.common.FrostedTopBar(chatBackdrop) {
              Column(Modifier.statusBarsPadding()) {
              Column(Modifier.reportInfinityNoticeHeaderBottom(gap = 8.dp)) {
                ChatTopBar(
                    title = sessionTitle,
                    onOpenDirectory = if (directoryIndex.turns.isNotEmpty() || directorySlots.isNotEmpty()) ::openDirectory else null,
                    showDivider = showTopBarDivider,
                    onBack = actions.onNavigateBack,
                    onSettings = actions.onOpenSettings,
                    onSessionPrompt = actions.onOpenPromptEditor,
                    onClearHistory = actions.onOpenClearDialog,
                    onRename = actions.onOpenRenameDialog,
                    onExport = actions.onOpenExport,
                    onDeleteSession = actions.onOpenDeleteDialog,
                    panelHub = hubEntries.takeUnless { inspectorMode },
                    git = state.gitSummary,
                    onOpenGit = if (inspectorMode) ({ toggleInspectorPage(ChatPage.Git) }) else actions.onOpenGit,
                    runMode = effectiveRunMode,
                    onRunMode = actions.onOpenRunMode,
                    runModeMenuExpanded = state.runModeMenuExpanded,
                    runModeLinuxSupported = state.runModeLinuxSupported,
                    onDismissRunModeMenu = actions.onDismissRunModeMenu,
                    onSelectRunMode = actions.onSelectRunMode,
                    workspace = state.workspace,
                    onWorkspaceStatus = actions.onOpenWorkspaceStatus,
                    isBranch = uiState.session?.parentSessionId != null || uiState.session?.parentSessionDeleted == true,
                    branchOpenParent = branchAccess?.parentSessionId?.let { parent -> { branchAccess.onOpenSession(parent) } },
                    touchLock = if (showTouchLock) ChatTopBarTouchLock(enabled = uiState.isGenerating, onLock = actions.onLockTouch) else null,
                )
                if (state.startupWritePaused) {
                    com.promenar.infinity.ui.startup.StartupWritePausedBanner(onOpen = actions.onOpenStartupIssues)
                }
              }
              }
              }
            },
            snackbarHost = {
                if (com.promenar.infinity.ui.common.LocalInfinityNoticeController.current == null) {
                    Box(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }) {
                        InfinitySnackbarHost(
                            hostState = snackbarHostState,
                            snackbarData = snackbarData,
                            onAction = {
                                actions.onSnackbarAction()
                            }
                        )
                        com.promenar.infinity.ui.media.MediaSnackbarHost(hostState = mediaSnackbarHostState)
                    }
                }
            }
        ) { padding ->
            val wordmarkPointer = remember { WordmarkPointer() }
            val showWordmark = shouldShowEmptyWordmark(uiState)
            if (state.touchLocked && !platformCapabilities.isDesktop) {
                TouchLockDialogWithClock(
                    dock = dock ?: lastDock,
                    isGenerating = uiState.isGenerating,
                    pendingApprovals = pendingApprovals,
                    startedAt = turnStartedAt,
                    unlock = state.touchLockUnlock,
                    onUnlock = actions.onUnlockTouch,
                )
            }
            // 收起后的边缘条贴右缘 8dp。
            val stripEnd = 8.dp
            // 审批卡在会话列底部；覆盖抽屉会盖住它，新审批到来时优先还原为固定分栏（无法分栏时收为边缘条）。
            val hasPendingApproval = pendingApprovals > 0
            LaunchedEffect(hasPendingApproval, inspectorOverlayOpen) {
                if (hasPendingApproval && inspectorOverlayOpen) dismissOverlayInspector()
            }
            // 引文定位：若来源在当前窗口外则自动扩窗后定位；来源已删除时提示。
            val quoteSourceMissing = stringResource(Res.string.ux2_quote_source_missing)
            val showPlatformToastFallback = rememberChatPlatformToastFallback()
            val latestGlobalNotice by rememberUpdatedState(globalNotice)
            val latestPipelineGroups by rememberUpdatedState(pipelineGroups)
            val latestFullSessionMessages by rememberUpdatedState(fullSessionMessages)
            val latestLeadingItemCount by rememberUpdatedState(leadingItemCount)
            val latestEnsureVisible by rememberUpdatedState(actions.onEnsureMessageVisible)
            LaunchedEffect(pendingQuoteLocateId, pipelineGroups, leadingItemCount) {
                val targetId = pendingQuoteLocateId ?: return@LaunchedEffect
                val index = pipelineGroups.indexOfFirst { group -> group.messages.any { it.id == targetId } }
                if (index >= 0) {
                    autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
                    val destination = leadingItemCount + index
                    if (!animationsEnabled || kotlin.math.abs(listState.firstVisibleItemIndex - destination) > 7)
                        listState.requestScrollToItem(destination)
                    else listState.animateScrollToItem(destination)
                    pendingQuoteLocateId = null
                }
            }
            val quoteActions = remember(actions.onQuote) {
                MessageQuoteActions(
                    onQuote = actions.onQuote,
                    onLocateSource = { sourceId ->
                        val index = latestPipelineGroups.indexOfFirst { group -> group.messages.any { it.id == sourceId } }
                        // 先停掉自动跟随，否则尾部几何监听会立刻把列表拉回输入区上方，看起来像没跳。
                        if (index >= 0) {
                            autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
                            scope.launch { listState.animateScrollToItem(latestLeadingItemCount + index) }
                        } else if (latestFullSessionMessages.any { it.id == sourceId }) {
                            autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
                            pendingQuoteLocateId = sourceId
                            latestEnsureVisible(sourceId)
                        } else {
                            latestGlobalNotice?.show(com.promenar.infinity.ui.common.InfinityNoticeSeverity.INFO, quoteSourceMissing, source = InfinityNoticeSource.CHAT)
                                ?: showPlatformToastFallback(quoteSourceMissing)
                        }
                    },
                )
            }
            // 会话区延伸到毛玻璃顶栏后方：列表以顶栏高度作上留白，其余居中层单独让出顶栏。
            val topBarInset = padding.calculateTopPadding()
            val layoutDirection = LocalLayoutDirection.current
            val wallpaperConfig = com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig.current
            val wallpaperDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val chatContentPaddingModifier = Modifier
                .fillMaxSize()
                .padding(
                    start = padding.calculateStartPadding(layoutDirection),
                    end = padding.calculateEndPadding(layoutDirection),
                    bottom = padding.calculateBottomPadding(),
                )
                .padding(end = chatEndReserved)
                .imePadding()
            Box(Modifier.fillMaxSize()) {
            // 开启聊天壁纸时把背景来源提升至壁纸 + 列表整层，让毛玻璃顶栏、输入浮岛与悬浮检视器实时折射壁纸，同时避免输入框自录制递归。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (wallpaperConfig.isActive) Modifier.composerBackdropSource(chatBackdrop) else Modifier),
            ) {
                if (wallpaperConfig.isActive) {
                    com.promenar.infinity.ui.wallpaper.ChatWallpaperLayer(
                        config = wallpaperConfig,
                        dark = wallpaperDark,
                        modifier = Modifier.fillMaxSize().testTag("CHAT_WALLPAPER_LAYER"),
                    )
                }
                Box(
                    modifier = chatContentPaddingModifier
                        .then(if (showWordmark) Modifier.trackWordmarkPointer(wordmarkPointer) else Modifier),
                ) {
            // 空会话的粒子字标画在列表下层，不拦截触摸；有了第一条消息就淡出并离开组合，粒子循环随之停止。
            AnimatedVisibility(
                visible = showWordmark,
                enter = fadeIn(tween(600)),
                exit = fadeOut(tween(500)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .widthIn(max = bodyMaxWidth)
                    .fillMaxWidth()
                    .padding(top = topBarInset, bottom = with(density) { composerHeightPx.toDp() }),
            ) {
                EmptyChatWordmark(dispersed = inputText.isNotEmpty(), pointer = wordmarkPointer)
            }
            val renderStateTag = chatRenderStateTag(uiState)
            // 生成中多留一段底部空间：与运行坞使用同一无回弹弹簧，进出时保持同相位平滑收回。
            val generatingExtraBottom by animateDpAsState(
                targetValue = if (uiState.isGenerating) ChatGeneratingExtraBottom else 0.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "chat_generating_bottom",
            )
            val focusManager = LocalFocusManager.current
            val chatFadeInSpec = if (animationsEnabled) ChatItemFadeIn else null
            val chatFadeOutSpec = if (animationsEnabled) ChatItemFadeOut else null
            // 毛玻璃顶栏与浮岛：未开壁纸时由列表独立录进背景来源，开启壁纸后由外层壁纸+列表容器统一录制。
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .then(if (!wallpaperConfig.isActive) Modifier.composerBackdropSource(chatBackdrop) else Modifier)
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .widthIn(max = bodyMaxWidth)
                    .fillMaxWidth()
                    .nestedScroll(userScrollConnection)
                    .testTag(renderStateTag)
                    // 轻点列表空白处清除焦点，正文选区随之释放；空的长按回调避免长按选字后抬手被当成轻点。
                    .pointerInput(focusManager) {
                        detectTapGestures(onLongPress = {}, onTap = { focusManager.clearFocus() })
                    },
                contentPadding = PaddingValues(
                    start = InfinitySpacing.ChatHorizontal,
                    top = topBarInset,
                    end = InfinitySpacing.ChatHorizontal + chatStripInset,
                    bottom = composerInsets.contentBottom + generatingExtraBottom,
                ),
            ) {
                if (showHistoryHeader) {
                    item(key = HISTORY_WINDOW_HEADER_KEY, contentType = "history_window_header") {
                        HistoryWindowHeader(
                            segments = if (uiState.historyWindow.loadingOlder) {
                                listOf(stringResource(Res.string.history_window_loading_older))
                            } else {
                                listOf(
                                    stringResource(Res.string.history_window_load_older_chat),
                                    stringResource(Res.string.history_window_remaining_count, uiState.historyWindow.remainingCount),
                                )
                            },
                            loading = uiState.historyWindow.loadingOlder,
                            onLoadOlder = actions.onLoadOlderHistory,
                        )
                    }
                }
                // pipelineGroups 已在外部通过 remember 计算，此处直接引用
                items(
                    count = pipelineGroups.size,
                    key = { pipelineGroups[it].messages.first().id },
                    contentType = { if (pipelineGroups[it].isUser) "user" else "assistant" },
                ) { idx ->
                    val group = pipelineGroups[idx]
                    val isGeneratingGroup = idx == pipelineGroups.lastIndex && uiState.isGenerating
                    val hasPendingApproval = groupHasPendingApproval(
                        group = group,
                        request = visibleApproval,
                        isLastGroup = idx == pipelineGroups.lastIndex,
                    )

                    val itemKind = if (group.isUser) ChatItemKind.USER else ChatItemKind.ASSISTANT
                    val previousKind = pipelineGroups.getOrNull(idx - 1)?.let {
                        if (it.isUser) ChatItemKind.USER else ChatItemKind.ASSISTANT
                    }
                    val spacing = chatItemSpacing(previousKind, itemKind)
                    val hasRagContent = selectRagActiveMessage(group.assistantMessages)?.let {
                        (if (isGeneratingGroup) ragPhases else emptyList()).isNotEmpty() || it.hasRagArtifacts()
                    } == true
                    // 保密输入回执与输出卡严格内联停留在发起调用的回复步骤位置，与回复同属一个列表项，出现时回复不重建。
                    // 新消息只淡入、不做位移动画：位移会与生成中按像素跟随滚动的逻辑互相拉扯。
                    val groupSecrets = secretsByGroup[idx]
                    Column(
                        Modifier
                            .animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = null)
                            .padding(top = spacing.beforeDp.dp),
                    ) {
                    val deferCanvasWebViewMount = !androidx.compose.ui.platform.LocalInspectionMode.current
                    CompositionLocalProvider(
                        LocalMessageQuoteActions provides quoteActions,
                        LocalPlanCallSnapshots provides planSnapshots,
                        LocalDeferCanvasWebViewMount provides deferCanvasWebViewMount,
                    ) {
                        val questionId = group.messages.first().id
                        LedgerQuestion(
                            turnNumbers[questionId]?.takeIf { group.isUser && uiState.session?.options?.toolsEnabled == true },
                            markedQuestion == questionId || (activeInspectorRoot == ChatPage.Execution && selectedQuestion == questionId),
                            onOpen = { showExecutions(questionId, ExecutionFilter.ALL) },
                        ) {
                        if (idx == pipelineGroups.lastIndex && !group.isUser && !group.isNotice &&
                            activeSessionId != null && uiState.session?.id == activeSessionId
                        ) {
                            key(activeSessionId, questionId) {
                                ExecutionProgress(
                                    activeSessionId, group,
                                    taskPanel?.takeIf { isTaskPlanBarVisible(it, hiddenPlanSignature) },
                                    isGeneratingGroup && !hasPendingApproval && blockingPendingQuestion == null && visiblePendingSecretInput == null,
                                )
                            }
                        }
                        ChatStreamingOverlayScope(
                            flow = if (isGeneratingGroup) streamingOverlayFlow else null,
                            fallbackContent = if (isGeneratingGroup) uiState.streamingContent else "",
                            fallbackMessageId = if (isGeneratingGroup) uiState.streamingMessageId else null,
                        ) { activeStreamingContent, activeStreamingMessageId ->
                        PipelineBubble(
                            hasRagContent = hasRagContent,
                            modifier = Modifier,
                            ragContent = {
                                val ragActiveMsg = selectRagActiveMessage(group.assistantMessages)
                                val targetPhases = if (isGeneratingGroup) ragPhases else emptyList()
                                val hasRagArtifacts = ragActiveMsg?.hasRagArtifacts() == true
                                val ragVisible = ragActiveMsg != null && (targetPhases.isNotEmpty() || hasRagArtifacts)
                                val ragLoading = isRagPhasesLoading(isGeneratingGroup, targetPhases)
                                val ragComplete = targetPhases.isNotEmpty() && targetPhases.all { it.status == PhaseStatus.DONE }
                                val liveSnapshot = ragActiveMsg?.takeIf { targetPhases.isNotEmpty() || hasRagArtifacts }?.let { activeMsg ->
                                    RagCardRenderSnapshot(
                                        phases = targetPhases,
                                        references = activeMsg.ragReferences,
                                        kgPaths = activeMsg.kgPaths,
                                        citations = activeMsg.citations,
                                        isComplete = if (isGeneratingGroup) (ragComplete || !ragLoading) else true,
                                        trace = activeMsg.ragMetadata?.trace,
                                    )
                                }
                                val shownSnapshot = rememberLastNonNull(liveSnapshot, key = group.messages.firstOrNull()?.id)
                                // 历史消息带 RAG 产物时首帧直接呈现；实时生成期仅在真实触发检索时平滑展开，结束后无论命中与否原地常驻摘要。
                                val ragVisibility = remember(group.messages.firstOrNull()?.id) {
                                    MutableTransitionState(ragVisible && !isGeneratingGroup)
                                }
                                SideEffect { ragVisibility.targetState = ragVisible }
                                AnimatedVisibility(
                                    visibleState = ragVisibility,
                                    enter = InfinityMotion.expandIn,
                                    exit = InfinityMotion.shrinkOut,
                                ) {
                                    if (shownSnapshot != null) {
                                        RagProgressCard(
                                            phases = shownSnapshot.phases,
                                            references = shownSnapshot.references,
                                            kgPaths = shownSnapshot.kgPaths,
                                            citations = shownSnapshot.citations,
                                            isComplete = shownSnapshot.isComplete,
                                            trace = shownSnapshot.trace,
                                        )
                                    }
                                }
                            },
                            group = group,
                            isGenerating = isGeneratingGroup,
                            collapseFinishedTurn = collapseFinishedTurns,
                            hasPendingApproval = hasPendingApproval,
                            interruptedByError = groupInterruptedByError(pipelineGroups, idx),
                            status = uiState.status,
                            streamingContent = activeStreamingContent,
                            streamingMessageId = activeStreamingMessageId,
                            fontSize = uiState.session?.options?.fontSize ?: 15,
                            modelDisplayNames = state.modelDisplayNames,
                            providerDisplayNames = state.providerDisplayNames,
                            onMessageContentChange = actions.onContentChange,
                            onContentChange = { newContent ->
                                group.assistantMessages.lastOrNull()?.let { lastMsg ->
                                    actions.onContentChange(lastMsg.id, newContent)
                                }
                            },
                            onCopy = { text ->
                                actions.onCopy(text)
                            },
                            onReadAloud = actions.onReadAloud,
                            readAloudPhase = group.assistantMessages.lastOrNull()?.id?.let { state.readAloudState.phaseFor(it) }
                                ?: ReadAloudPhase.IDLE,
                            onDelete = actions.onDeleteMessage,
                            onRegenerate = { msgId ->
                                val hasSubsequentTurns = subsequentUserTurnsByIndex[idx] > 0
                                if (!hasSubsequentTurns) {
                                    val targetUserKey = pipelineGroups.take(idx + 1)
                                        .lastOrNull { it.isUser }
                                        ?.messages?.firstOrNull()?.id
                                    requestTurnAnchor(targetUserKey)
                                }
                                actions.onRegenerateMessage(msgId)
                            },
                            onBranch = actions.onBranchMessage,
                            subsequentUserTurns = if (group.isUser) subsequentUserTurnsByIndex[idx] else 0,
                            onEditUserMessage = actions.onEditUserMessage.takeIf { !uiState.isGenerating && !hasPendingApproval }?.let { edit ->
                                { msgId, payload ->
                                    requestTurnAnchor(msgId)
                                    edit(msgId, payload)
                                }
                            },
                            onBranchWithEdit = actions.onBranchWithEditMessage.takeIf { !uiState.isGenerating && !hasPendingApproval },
                            editAttachmentBridge = actions.editAttachmentBridge.takeIf { !uiState.isGenerating && !hasPendingApproval },
                            onOpenTurnMemory = actions.onOpenTurnMemory.takeIf { uiState.session?.let { (it.ragOptions ?: RagOptions()).enableMemory } == true },
                            turnGraphStates = state.turnGraphStates,
                            failureActions = if (idx == pipelineGroups.lastIndex && !uiState.isGenerating) {
                                GenerationFailureActions(
                                    onRetry = {
                                        requestTurnAnchor(latestUserGroupKey)
                                        actions.onRetryLastMessage()
                                    },
                                    onSwitchModel = actions.onOpenModelPicker ?: actions.onOpenSettings,
                                    onOpenTailscaleSettings = actions.onOpenTailscaleSettings,
                                )
                            } else {
                                null
                            },
                            liveStep = if (group === lastAssistantGroup) liveStep else null,
                            secretReceipts = groupSecrets?.receipts.orEmpty(),
                            secretOutputCards = groupSecrets?.cards.orEmpty(),
                            secretOutputActions = actions.secretOutputActions,
                        )
                        }
                        }
                    }
                    }
                }

                if (showCompressionFeedback) {
                    item(key = "summary_card") {
                        Box(Modifier.animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = chatFadeOutSpec)) {
                            ContextCompactionFeedback(
                                state = compressionState,
                                onDismiss = actions.onDismissCompressionResult,
                                onRetry = actions.onManualSummary,
                            )
                        }
                    }
                }

                // 决定提交后批准的工具在审批流程内同步执行，请求要到执行结束才清除；
                // 期间收起卡片，由工具行与实时输出显示进度。提交未生效时请求仍在，卡片随即恢复。
                if (visiblePendingQuestion != null) {
                    val question = visiblePendingQuestion
                    val questionIdentity = visiblePendingQuestionIdentity
                        ?: askUserStateKey(question.sessionId, question.assistantMessageId, question.toolCallId)
                    item(key = askUserListItemKey(questionIdentity)) {
                        ChatApprovalLiveRegion(Modifier.animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = chatFadeOutSpec)) {
                            Column {
                                val questionLiveStep = liveStep?.takeIf { it.kind == LiveStepKind.QUESTION }
                                if (questionLiveStep != null) LiveWaitBadge(questionLiveStep)
                                AskUserCard(
                                    request = question.request,
                                    stateKey = questionIdentity,
                                    isAsync = question.isAsync,
                                    agentRunning = uiState.isGenerating,
                                    onSubmit = { answer -> actions.onAnswerQuestion(question, answer) },
                                    onSkip = { actions.onAnswerQuestion(question, com.promenar.infinity.domain.ask.AskUserAnswer(skipped = true)) },
                                    onCustomInputFocusChanged = { focused ->
                                        if (focused) {
                                            focusedInlineTarget = ChatInlineInputTarget.QUESTION
                                            requestInlineReveal(ChatInlineInputTarget.QUESTION)
                                        } else if (focusedInlineTarget == ChatInlineInputTarget.QUESTION) {
                                            focusedInlineTarget = null
                                        }
                                    },
                                    onCustomInputInteract = {
                                        if (!autoFollowState.enabled) {
                                            requestInlineReveal(ChatInlineInputTarget.QUESTION)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                if (visiblePendingSecretInput != null) {
                    val pending = visiblePendingSecretInput
                    val secretIdentity = visiblePendingSecretIdentity ?: secretInputStateKey(pending)
                    item(key = secretInputListItemKey(secretIdentity)) {
                        // 已移除的保密输入不在退场图层中保留内容。
                        ChatApprovalLiveRegion(Modifier.animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = null)) {
                            val submission = state.secretInputSubmission?.takeIf { it.toolCallId == pending.toolCallId }
                            SecretInputCard(
                                pending = pending,
                                onSubmit = { value, username -> actions.onSubmitSecretInput(pending, value, username) },
                                onCancel = { actions.onCancelSecretInput(pending) },
                                submitting = submission?.submitting == true,
                                error = submission?.error,
                                onGitHubBrowserLogin = actions.onGitHubBrowserLogin,
                                isAsync = pending.isAsync,
                                agentRunning = uiState.isGenerating,
                                onInputFocusChanged = { focused ->
                                    if (focused) {
                                        focusedInlineTarget = ChatInlineInputTarget.SECRET_INPUT
                                        requestInlineReveal(ChatInlineInputTarget.SECRET_INPUT)
                                    } else if (focusedInlineTarget == ChatInlineInputTarget.SECRET_INPUT) {
                                        focusedInlineTarget = null
                                    }
                                },
                                onInputInteract = {
                                    if (!autoFollowState.enabled) {
                                        requestInlineReveal(ChatInlineInputTarget.SECRET_INPUT)
                                    }
                                },
                            )
                        }
                    }
                }
                if (visiblePendingBranchPlan != null) {
                    val pending = visiblePendingBranchPlan
                    val branchIdentity = visiblePendingBranchIdentity
                        ?: "${pending.sessionId}:${pending.assistantMessageId}:${pending.toolCallId}"
                    item(key = "branch_plan:$branchIdentity") {
                        ChatApprovalLiveRegion(Modifier.animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = chatFadeOutSpec)) {
                            BranchPlanCard(
                                pending = pending,
                                enabled = resolvingBranchPlan != pending.toolCallId,
                                isAsync = pending.isAsync,
                                agentRunning = uiState.isGenerating,
                                onResolve = { answer ->
                                    val controls = branchAccess?.controls ?: return@BranchPlanCard
                                    resolvingBranchPlan = pending.toolCallId
                                    branchScope.launch {
                                        // 离开页面也要把选择落盘，否则这一轮会一直停在待处理。
                                        try {
                                            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { controls.resolvePlan(pending, answer) }
                                        } finally {
                                            resolvingBranchPlan = null
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                if (activeSubmission != null) {
                    val submitting = activeSubmission
                    item(key = "interactive_submission") {
                        ChatApprovalLiveRegion(Modifier.animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = chatFadeOutSpec)) {
                            val midRunAsync = submitting.isAsync && uiState.isGenerating
                            val title = when (submitting.kind) {
                                InteractiveSubmissionKind.ASK_USER -> stringResource(
                                    if (midRunAsync) Res.string.interactive_submitting_ask_queued else Res.string.interactive_submitting_ask,
                                )
                                InteractiveSubmissionKind.SECRET_INPUT -> stringResource(
                                    if (midRunAsync) Res.string.interactive_submitting_secret_queued else Res.string.interactive_submitting_secret,
                                )
                                InteractiveSubmissionKind.BRANCH_PLAN -> stringResource(
                                    if (midRunAsync) Res.string.interactive_submitting_branch_queued else Res.string.interactive_submitting_branch,
                                )
                            }
                            InteractiveSubmissionProgressCard(
                                title = title,
                                summary = submitting.summary,
                            )
                        }
                    }
                }
                val activeApprovalRequest = uiState.approvalRequest?.takeUnless { uiState.isApprovalSubmitting }
                if (activeApprovalRequest != null) {
                    val request = activeApprovalRequest
                    item(key = "approval_request") {
                        ChatApprovalLiveRegion(Modifier.animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = chatFadeOutSpec)) {
                            Column {
                                val approvalLiveStep = liveStep?.takeIf { it.kind == LiveStepKind.APPROVAL }
                                if (approvalLiveStep != null) LiveWaitBadge(approvalLiveStep)
                                val canScheduleExactNow = rememberCanScheduleExact()
                                ApprovalCard(
                                    toolName = request.calls.firstOrNull()?.toolName
                                        ?: request.toolName
                                        ?: stringResource(Res.string.chat_approval_unknown_tool),
                                    description = request.reason.orEmpty(),
                                    calls = request.calls.map { call ->
                                        val isProductionLock = call.toolName == "production_update" &&
                                            com.promenar.infinity.data.production.ProductionLockApprovalPlanner.isLockTarget(call.executionTarget)
                                        val isComfyOverride = call.toolName == "comfy_run_workflow" &&
                                            com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner.isOverrideTarget(call.executionTarget)
                                        val isComfyManagement = call.toolName in setOf(
                                            "comfy_save_submitter",
                                            "comfy_delete_submitter",
                                            "comfy_save_workflow",
                                            "comfy_delete_workflow",
                                            "comfy_define_template",
                                        )
                                        ApprovalDisplayCall(
                                            name = call.toolName,
                                            argumentsSummary = call.argumentsSummary,
                                            riskLabel = when {
                                                isProductionLock -> stringResource(Res.string.production_lock_approval_tag)
                                                isComfyOverride -> stringResource(Res.string.comfy_override_approval_tag)
                                                isComfyManagement -> stringResource(Res.string.comfy_management_approval_tag)
                                                else -> approvalRiskLabel(call.risk)
                                            },
                                            executionTarget = call.executionTarget,
                                            highRisk = call.risk in setOf("delete", "process"),
                                            timedGrantLabel = call.grantCategory?.let { timedGrantLabel(it) },
                                            oneShotOnly = call.toolName == com.promenar.infinity.domain.agentconfig.AgentConfigTools.WRITE ||
                                                isComfyOverride ||
                                                isComfyManagement ||
                                                com.promenar.infinity.domain.tool.RemoteMountOperation.fromTool(call.toolName) != null,
                                            preview = remember(call, request.assistantMessageId, uiState.messages) {
                                                ApprovalPreview.forCall(call, uiState.messages, request.assistantMessageId)
                                            },
                                            diffPreview = com.promenar.infinity.ui.chat.diff.rememberApprovalDiffPreview(
                                                call = call,
                                                messages = uiState.messages,
                                                assistantMessageId = request.assistantMessageId,
                                                sessionId = uiState.session?.id,
                                                privateWorkspaceRootUuid = uiState.session?.workspaceRootUuid,
                                                approvalReason = request.reason.orEmpty(),
                                            ),
                                            schedule = if (call.toolName != "schedule_create") null else {
                                                remember(call, request.assistantMessageId, uiState.messages, canScheduleExactNow) {
                                                    ApprovalPreview.arguments(call, uiState.messages, request.assistantMessageId)?.let { args ->
                                                        scheduleApprovalPreview(
                                                            args = args,
                                                            nowMillis = System.currentTimeMillis(),
                                                            zoneId = java.time.ZoneId.systemDefault().id,
                                                            exactAlarmAvailable = com.promenar.infinity.distribution.DistributionCapabilities.exactAlarmAvailable,
                                                            canScheduleExact = canScheduleExactNow,
                                                        )
                                                    }
                                                }
                                            },
                                            background = remember(call, request.assistantMessageId, uiState.messages) {
                                                ApprovalPreview.arguments(call, uiState.messages, request.assistantMessageId)?.let {
                                                    backgroundRunPreview(it, com.promenar.infinity.distribution.DistributionCapabilities.backgroundKeepAliveAvailable)
                                                }
                                            },
                                            transfer = remember(call, request.assistantMessageId, uiState.messages) {
                                                ApprovalPreview.arguments(call, uiState.messages, request.assistantMessageId)
                                                    ?.let { sftpTransferApprovalPreview(call.toolName, it) }
                                            },
                                            remoteMount = remember(call, request.assistantMessageId, uiState.messages) {
                                                ApprovalPreview.arguments(call, uiState.messages, request.assistantMessageId)
                                                    ?.let { remoteMountApprovalPreview(call.toolName, it, call.executionTarget) }
                                            },
                                            knowledgeAccess = if (call.toolName != REQUEST_KNOWLEDGE_ACCESS_TOOL) null else {
                                                remember(call, request.assistantMessageId, uiState.messages) {
                                                    val reason = ApprovalPreview.arguments(call, uiState.messages, request.assistantMessageId)
                                                        ?.get("reason")?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                                                    knowledgeAccessApproval(call.toolName, call.executionTarget, reason)
                                                }
                                            },
                                        )
                                    }.ifEmpty {
                                        listOf(ApprovalDisplayCall(
                                            name = request.toolName ?: stringResource(Res.string.chat_approval_unknown_tool),
                                            argumentsSummary = request.args.orEmpty(),
                                            riskLabel = approvalRiskLabel(request.type.orEmpty()),
                                        ))
                                    },
                                    onApprove = { actions.onApprove(request) },
                                    onApproveAll = { actions.onApproveAll(request) },
                                    onApproveTimed = { actions.onApproveTimed(request) },
                                    onDecline = { actions.onDecline(request) },
                                )
                            }
                        }
                    }
                }

                // 子代理在原地挂起等待；按子代理分组，每组一张分组卡。
                subagentApprovalGroups.forEach { group ->
                    item(key = "subagent_approval_${group.first().subagentIndex}_${group.first().id}") {
                        ChatApprovalLiveRegion(Modifier.animateItem(fadeInSpec = chatFadeInSpec, placementSpec = null, fadeOutSpec = chatFadeOutSpec)) {
                            SubagentApprovalGroup(group, onResolve = actions.onResolveSubagentApproval)
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    val cushionDp = with(density) { turnAnchorCushionPx.toDp() }
                    Spacer(modifier = Modifier.height(baseBottomSpacerDp + cushionDp))
                }
            }
                }
            }

            // ── Skeleton 与其他 Overlay 及悬浮输入框位于背景来源之外，避免自我录制递归 ──
            Box(modifier = chatContentPaddingModifier) {
            if (directoryIndex.turns.size >= 2) {
                key(activeSessionId) {
                    ChatTurnMeterSlot(
                        lengths = directoryIndex.lengths,
                        currentIndexProvider = { readingIndex.value },
                        pendingIndices = pendingTurns,
                        onPreview = { directoryIndex.turns.getOrNull(it)?.question.orEmpty().take(160) },
                        onJump = ::goToTurn,
                        onDirectory = ::openDirectory,
                        modifier = Modifier.align(Alignment.CenterStart)
                            .padding(top = topBarInset + 10.dp, bottom = composerHeight + 8.dp),
                    )
                }
            } else {
                InfinityVerticalScrollbar(listState = listState,
                    modifier = Modifier.padding(top = topBarInset, bottom = composerHeight))
            }
            // 桌面端本地 SQLite 切换会话通常 <15ms 完成，加 80ms 宽限期消除瞬态骨架屏闪白。
            val rawSkeletonNeeded = uiState.isLoading && uiState.messages.isEmpty()
            var skeletonGraceElapsed by remember(activeSessionId) { mutableStateOf(!platformCapabilities.isDesktop) }
            LaunchedEffect(activeSessionId, rawSkeletonNeeded, platformCapabilities.isDesktop) {
                if (!platformCapabilities.isDesktop) {
                    skeletonGraceElapsed = true
                } else if (rawSkeletonNeeded) {
                    skeletonGraceElapsed = false
                    kotlinx.coroutines.delay(80L)
                    skeletonGraceElapsed = true
                } else {
                    skeletonGraceElapsed = false
                }
            }
            AnimatedVisibility(
                visible = rawSkeletonNeeded && skeletonGraceElapsed,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .widthIn(max = bodyMaxWidth)
                    .fillMaxWidth()
                    .padding(top = topBarInset, bottom = 160.dp)
                    .testTag(UiTags.CHAT_LOADING_SKELETON)
            ) {
                ChatSkeleton(modifier = Modifier.fillMaxSize())
            }

            if (platformCapabilities.supportsBuiltInTailscale) {
                Box(Modifier.matchParentSize().padding(top = topBarInset)) {
                    PlatformTailnetConnectOverlaySlot(
                        wait = state.tailnetWait,
                        onCancel = actions.onStop,
                        bottomInset = with(density) { composerHeightPx.toDp() },
                    )
                }
            }

            CompositionLocalProvider(LocalComposerBackdrop provides composerBackdrop,
                LocalReferenceCursor provides cursor, LocalComposerKeys provides paletteKeys.takeIf { slashPaletteVisible }) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = bodyMaxWidth)
                    .fillMaxWidth()
                    .onSizeChanged {
                        measuredComposerHeightPx = it.height
                        measuredForRunDock = currentRunDockVisible
                    }
                    .onPlaced { composerTopInRoot = it.boundsInRoot().top }
                    .padding(horizontal = ComposerIslandHorizontalPadding)
                    .padding(bottom = 8.dp)
                    .testTag(UiTags.CHAT_COMPOSER),
            ) {
                val modelDisplayName = uiState.session?.modelId
                    ?.let(state.modelDisplayNames::get)
                    .orEmpty()
                ChatComposerStatusBar(
                    taskPanel = taskPanel.takeUnless { planBarVisible },
                    postProcessTasks = state.postProcessTasks,
                    onRemovePostProcessTask = actions.onRemovePostProcessTask,
                    onTaskClick = { hiddenPlanSignature = null },
                )
                    // 三种发送方式共用：纯附件时补默认提示词。
                    // 只有写了批注的引用时正文留空，引用本身就是这条消息。
                    // 预算重算期间沿用上一次结果，避免每次输入都让提示闪没。
                    var lastDraftBudget by remember { mutableStateOf(state.draftDocumentBudget) }
                    if (state.draftDocumentBudget != null || draftDocuments.isEmpty()) lastDraftBudget = state.draftDocumentBudget
                    val budgetNotice = remember(lastDraftBudget, draftDocuments) { draftBudgetNotice(lastDraftBudget, draftDocuments) }
                    var budgetNoticeFlashes by remember { mutableIntStateOf(0) }
                    val submitDraft: ((String, List<PlatformChatUri>) -> Unit) -> Unit = { send ->
                        if (budgetNotice?.blocksSend == true) {
                            budgetNoticeFlashes++
                        } else if (ComposerQuotes.hasSendableDraft(inputText, selectedImageUris.isNotEmpty(), draftDocuments.isNotEmpty(), draftQuotes)) {
                            val fallback = when {
                                draftDocuments.isNotEmpty() -> documentOnlyPrompt
                                selectedImageUris.isNotEmpty() -> describeImagePrompt
                                else -> ""
                            }
                            send(inputText.ifBlank { fallback }, selectedImageUris)
                        }
                    }
                    // 发送前检测疑似密钥：命中时先弹提醒面板，用户选“仍然发送”才执行原本的发送。
                    var secretGuard by remember { mutableStateOf<ComposerSecretGuardRequest?>(null) }
                    var secretGuardSaving by remember { mutableStateOf(false) }
                    var secretGuardFailed by remember { mutableStateOf(false) }
                    var secretGuardUsername by remember { mutableStateOf("") }
                    val guardedSend: (() -> Unit) -> Unit = { send ->
                        val matches = detectComposerSecrets(inputText)
                        if (matches.isEmpty()) send()
                        else {
                            secretGuardFailed = false
                            secretGuard = ComposerSecretGuardRequest(inputText, matches, send)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { petIslandBounds = it.boundsInRoot() }
                            .then(LocalConversationExtras.current?.composerTarget() ?: Modifier),
                    ) {
                        ChatInputBar(
                            text = inputText,
                            placeholder = if (agentName.isNotBlank()) {
                                stringResource(Res.string.chat_input_placeholder, agentName)
                            } else {
                                stringResource(Res.string.chat_input_placeholder_default)
                            },
                            onTextChange = { next ->
                                if (uiState.status == GenerationStatus.ERROR) {
                                    actions.onDismissGenerationError()
                                }
                                actions.onTextChange(next)
                            },
                            onSend = {
                                guardedSend {
                                    val question = visiblePendingQuestion?.takeUnless { it.isAsync && uiState.isGenerating }
                                    // 待回答时输入栏的文字就是“其他回答”，不另起一轮。
                                    if (question != null && inputText.isNotBlank()) {
                                        if (actions.onAnswerQuestion(question, com.promenar.infinity.domain.ask.AskUserAnswer(other = inputText.trim()))) {
                                            actions.onTextChange("")
                                        }
                                    } else {
                                        submitDraft { text, images ->
                                            requestTurnAnchor()
                                            actions.onSend(text, images)
                                        }
                                    }
                                }
                            },
                            answeringQuestion = visiblePendingQuestion != null && !(visiblePendingQuestion.isAsync && uiState.isGenerating),
                            status = uiState.status,
                            isGenerating = uiState.isGenerating,
                            onStop = actions.onStop,
                            onSendSteering = { guardedSend { submitDraft(actions.onSendSteering) } },
                            onStopAndSend = {
                                guardedSend {
                                    submitDraft { text, images ->
                                        requestTurnAnchor()
                                        actions.onStopAndSend(text, images)
                                    }
                                }
                            },
                            onDismissError = actions.onDismissGenerationError,
                            isModelSelected = uiState.session?.modelId?.isNotBlank() == true,
                            onModelHint = {
                                if (globalNotice != null) {
                                    globalNotice.show(com.promenar.infinity.ui.common.InfinityNoticeSeverity.INFO, selectModelHintText, source = InfinityNoticeSource.CHAT)
                                } else {
                                    showModelHint = true
                                }
                            },
                            hasImages = selectedImageUris.isNotEmpty(),
                            hasDocuments = draftDocuments.isNotEmpty(),
                            hasAnnotatedQuotes = ComposerQuotes.annotatedCount(draftQuotes) > 0,
                            isImportingDocument = state.isImportingDocument,
                            attachmentMenuExpanded = attachmentMenuExpanded,
                            onAttachmentMenuExpandedChange = { attachmentMenuExpanded = it },
                            onAttachmentAnchorBoundsChange = { attachmentAnchorInRoot = it },
                            // 运行坞：计划、生成、审批、后台任务与状态面板合成一行，清单收进运行详情，统计挂在回复下方。
                            // 内屏也显示运行坞：点按打开检视器运行页，详情与锁定触摸留在检视器。
                            runDockVisible = dock != null,
                            runDockSessionKey = activeSessionId,
                            runDock = {
                                val shownDock = lastDock
                                if (shownDock != null) {
                                    com.promenar.infinity.ui.chat.components.RunDockRow(
                                        state = shownDock,
                                        onOpen = { tab ->
                                            inspectorTerminalSelected = false
                                            hiddenPlanSignature = null
                                            if (tab == com.promenar.infinity.ui.chat.components.RunDetailTab.STATE) {
                                                actions.onSetInspectorPages(openChatPageRoot(ChatPage.State))
                                            } else {
                                                requestedRunTab = tab
                                                actions.onSetInspectorPages(openChatPageRoot(ChatPage.Run))
                                            }
                                        },
                                        startedAt = turnStartedAt,
                                    )
                                }
                            },
                            topContent = {
                                // 排队托盘紧贴输入区：自下而上是正在写的、排着的、正在运行的。
                                val queue = state.composerQueue
                                var lastQueue by remember { mutableStateOf(queue) }
                                if (queue.items.isNotEmpty()) lastQueue = queue
                                AnimatedVisibility(
                                    visible = queue.items.isNotEmpty(),
                                    enter = fadeIn(tween(220, delayMillis = 60)) +
                                        expandVertically(TaskPanelSizeSpring, expandFrom = Alignment.Bottom),
                                    exit = fadeOut(tween(160)) +
                                        shrinkVertically(TaskPanelSizeSpring, shrinkTowards = Alignment.Bottom),
                                ) {
                                    ComposerQueueTray(
                                        queue = lastQueue,
                                        compact = selectedImageUris.isNotEmpty() || draftDocuments.isNotEmpty() ||
                                            (!platformCapabilities.isDesktop && imeInsets.getBottom(density) > 0),
                                        canEdit = inputText.isBlank() && selectedImageUris.isEmpty() && draftDocuments.isEmpty() && draftQuotes.isEmpty(),
                                        onSteer = actions.onSteerQueued,
                                        onEdit = actions.onEditQueued,
                                        onMoveToFront = actions.onMoveQueuedToFront,
                                        onRemove = actions.onRemoveQueued,
                                        onResume = actions.onResumeQueue,
                                    )
                                }
                                // 斜杠命令候选紧贴输入区，在排队托盘之下，二者同时出现时上下排列、互不遮挡。
                                var lastSlashMatches by remember { mutableStateOf(slashMatches) }
                                var lastSlash by remember { mutableStateOf("") }
                                var lastReference by remember { mutableStateOf<String?>(null) }
                                if (slashPaletteVisible) {
                                    lastSlashMatches = slashMatches
                                    lastSlash = slashQuery.orEmpty()
                                    lastReference = fileQuery
                                }
                                AnimatedVisibility(
                                    visible = slashPaletteVisible,
                                    enter = fadeIn(tween(160)) +
                                        expandVertically(TaskPanelSizeSpring, expandFrom = Alignment.Bottom),
                                    exit = fadeOut(tween(120)) +
                                        shrinkVertically(TaskPanelSizeSpring, shrinkTowards = Alignment.Bottom),
                                ) {
                                    val reference = lastReference
                                    if (reference != null && workbench != null) {
                                        ReferenceSuggestions(workbench,reference,inputText,actions.onTextChange,paletteKeys,queue.items.isNotEmpty())
                                    } else com.promenar.infinity.ui.chat.command.SlashCommandPalette(
                                        commands = lastSlashMatches,
                                        onPick = { if(slashQuery != null) actions.onSlashCommandPicked(it) },
                                        query = lastSlash,
                                        onQueryChange = { if(slashQuery != null) actions.onTextChange("/$it") },
                                        onClose = { if(slashQuery != null) actions.onTextChange("") },
                                        navigation = paletteKeys,
                                    )
                                }
                                // 引用卡属于正在写的这条消息，紧贴输入区。
                                ComposerQuoteArea(
                                    quotes = draftQuotes,
                                    onAnnotationChange = actions.onQuoteAnnotationChange,
                                    onRemove = actions.onRemoveQuote,
                                )
                            },
                            modelName = modelDisplayName,
                            modelId = uiState.session?.modelId,
                            tokenState = tokenState.copy(isGenerating = tokenState.isGenerating || uiState.isGenerating),
                            isCompressing = compressionState.isCompressing,
                            onModelClick = actions.onOpenModelPicker ?: actions.onOpenSettings,
                            onManualSummary = actions.onManualSummary,
                            reasoningControl = state.reasoningControl,
                            onReasoningChange = actions.onReasoningEffortChange,
                            executionMode = state.executionMode,
                            onExecutionModeChange = actions.onExecutionModeChange,
                            timedGrants = state.timedGrants.entries.sortedBy { it.value }.map { (category, expiresAt) ->
                                TimedGrantDisplay(timedGrantLabel(category), expiresAt)
                            },
                            onRevokeTimedGrants = actions.onRevokeTimedGrants,
                            pendingApprovals = pendingApprovals,
                            onJumpToApproval = jumpToApproval,
                            onPasteImages = actions.onPasteImages,
                            attachmentContent = {
                                ChatComposerAttachments(
                                    imageUris = selectedImageUris,
                                    documents = draftDocuments,
                                    session = uiState.session,
                                    isImporting = state.isImportingDocument,
                                    onRemoveImage = actions.onRemoveImage,
                                    onRemoveDocument = actions.onRemoveDocument,
                                    imageAnnotationKinds = state.selectedImageAnnotationKinds,
                                    onEditImage = actions.onEditImage,
                                    budgetNotice = budgetNotice,
                                    budgetNoticeFlashes = budgetNoticeFlashes,
                                    onSaveDocument = actions.onSaveDraftDocumentToWorkspace,
                                    onSwitchModel = actions.onOpenModelPicker ?: actions.onOpenSettings,
                                )
                            },
                        )

                        // ── 模型未选择提示气泡（仅无全局通知宿主时兜底） ──
                        if (globalNotice == null) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showModelHint,
                                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = (-45).dp, x = (-10).dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    shadowElevation = InfinityElevation.Level3,
                                ) {
                                    Text(
                                        text = selectModelHintText,
                                        style = InfinityTypography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(
                                            horizontal = InfinitySpacing.Medium,
                                            vertical = InfinitySpacing.Small,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    val activeSecretGuard = secretGuard
                    if (activeSecretGuard != null) {
                        val request = activeSecretGuard
                        val placeholder = stringResource(Res.string.secret_guard_placeholder)
                        LaunchedEffect(request) {
                            secretGuardUsername = actions.loadSecretSaveTargets().gitHosts
                                .firstOrNull { it.first == "github.com" }?.second.orEmpty()
                        }
                        ComposerSecretGuardSheet(
                            request = request,
                            modelName = modelDisplayName,
                            defaultUsername = secretGuardUsername,
                            saving = secretGuardSaving,
                            saveFailed = secretGuardFailed,
                            onSaveToGit = { host, username ->
                                val first = request.matches.firstOrNull { it.kind.gitHubToken }
                                if (first != null && !secretGuardSaving) {
                                    val token = request.text.substring(first.range.first, first.range.last + 1)
                                    // 同一令牌在消息里出现多次时一并替换。
                                    val sameToken = request.matches.filter {
                                        it.kind.gitHubToken && request.text.substring(it.range.first, it.range.last + 1) == token
                                    }
                                    secretGuardSaving = true
                                    secretGuardFailed = false
                                    actions.onSaveComposerGitToken(host, username, token.toCharArray()) { saved ->
                                        secretGuardSaving = false
                                        if (saved) {
                                            actions.onTextChange(redactComposerSecrets(request.text, sameToken, placeholder))
                                            secretGuard = null
                                        } else {
                                            secretGuardFailed = true
                                        }
                                    }
                                }
                            },
                            onEdit = { secretGuard = null },
                            onSendAnyway = {
                                secretGuard = null
                                request.send()
                            },
                        )
                    }
            }
            }

            // 宠物图层：叠在聊天区域之上，只响应界面状态，不改动浮岛；桌面端按平台能力留空。
            ChatPetOverlaySlot(
                streamingOverlayFlow = streamingOverlayFlow,
                fallbackContentLength = uiState.streamingContent.length,
                islandBounds = petIslandBounds,
                phase = state.generationPhase,
                awaitingApproval = visibleApproval != null || state.subagentApprovals.isNotEmpty() ||
                    blockingPendingSecretInput != null,
                awaitingAnswer = blockingPendingQuestion != null,
                reasoningLength = latestAssistantMsg?.reasoning?.length ?: 0,
                modelId = uiState.session?.modelId,
                toolName = latestAssistantMsg?.toolCalls?.lastOrNull()?.name,
                sessionId = uiState.session?.id,
                emptySession = uiState.session != null && !uiState.isLoading && uiState.messages.isEmpty(),
                sessionTitle = uiState.session?.title,
                modelName = uiState.session?.modelId?.let(state.modelDisplayNames::get),
                startedAt = state.generationStartedAt,
                question = state.pendingQuestion?.request?.questions?.firstOrNull()?.question,
            )

            AnimatedVisibility(
                visible = isUserScrolledAway && pendingAnchorCommand == null && (!uiState.isGenerating || !autoFollowEnabled),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = composerInsets.fabBottom)
            ) {
                InfinityFloatingActionButton(
                    icon = Icons.Rounded.ArrowDownward,
                    contentDescription = stringResource(Res.string.chat_cd_scroll_bottom),
                    onClick = {
                        autoFollowState = ChatAutoFollowState.FOLLOWING
                        scope.launch {
                            scrollItemAboveComposer(
                                if (followTargetIndex >= 0) followTargetIndex else lastGroupListIndex,
                                force = true,
                            )
                        }
                    },
                    primary = false,
                    compact = true,
                    modifier = Modifier.testTag("chat_scroll_bottom"),
                )
            }
            AnimatedVisibility(
                visible = readingAnchor != null && !directoryOpen,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = composerHeight + 8.dp),
                enter = fadeIn(tween(if (animationsEnabled) 145 else 0)),
                exit = fadeOut(tween(if (animationsEnabled) 120 else 0)),
            ) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = inspectorWords("回到阅读位置", "Return to reading position"),
                    onClick = ::returnToReading, variant = InfinityIconButtonVariant.Surface,
                )
            }

            }
            if (inspectorMode) {
                val composerReserve = with(density) { composerHeightPx.toDp() }
                // 固定分栏与全高覆盖抽屉统一从顶栏下方起、贴右缘 8dp 并铺到底部 8dp，不截短检视器高度。
                val inspectorEnd = com.promenar.infinity.ui.common.InfinityInspectorGutter
                val inspectorBottom = 8.dp
                val inspectorTop = padding.calculateTopPadding()
                val animatedInspectorWidth by animateDpAsState(
                    targetValue = inspectorWidth,
                    animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                    label = "chat_inspector_width",
                )
                val effectiveInspectorWidth = if (isResizingInspector) inspectorWidth else animatedInspectorWidth
                val latestInspectorWidth by rememberUpdatedState(inspectorWidth)
                val latestResizingInspector by rememberUpdatedState(isResizingInspector)
                val inspectorWidthSettled by remember {
                    derivedStateOf { latestResizingInspector || animatedInspectorWidth == latestInspectorWidth }
                }
                com.promenar.infinity.ui.common.ReportInfinityNoticeHorizontalClearance(
                    endOffset = effectiveInspectorWidth + inspectorEnd + 12.dp,
                    enabled = inspectorRoot != null,
                )
                // 覆盖抽屉态（加宽或窄宽窗放不下双栏）在顶栏下方铺柔和暗幕，点按即还原为固定分栏或收起。
                val scrimDark = MaterialTheme.infinityDomainColors.isDark
                val scrimInteraction = remember { MutableInteractionSource() }
                val scrimLabel = stringResource(
                    if (canRestoreToDocked) Res.string.chat_inspector_restore_width else Res.string.chat_inspector_collapse,
                )
                AnimatedVisibility(
                    visible = inspectorOverlayOpen,
                    enter = fadeIn(tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.fillMaxSize().padding(top = inspectorTop),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = if (scrimDark) 0.46f else 0.18f))
                            .clickable(
                                interactionSource = scrimInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = scrimLabel,
                                onClick = dismissOverlayInspector,
                            )
                            .testTag(ChatInspectorTags.SCRIM),
                    )
                }
                Box(Modifier.fillMaxSize().padding(top = inspectorTop, bottom = padding.calculateBottomPadding()).imePadding()) {
                    // 检视器外壳同会话首次打开后零尺寸静音保活，避免折叠/展开重复冷挂载内部页签树。
                    val inspectorOpen = inspectorRoot != null
                    var inspectorMounted by remember(activeSessionId) { mutableStateOf(inspectorOpen) }
                    if (inspectorOpen && !inspectorMounted) inspectorMounted = true
                    val inspectorRevealState = animateFloatAsState(
                        targetValue = if (inspectorOpen) 1f else 0f,
                        animationSpec = if (inspectorOpen) {
                            tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)
                        } else {
                            tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)
                        },
                        label = "chat_inspector_card_reveal",
                    )
                    val inspectorHidden by remember {
                        derivedStateOf { !inspectorOpen && inspectorRevealState.value <= 0.001f }
                    }
                    val inspectorSettledVisible by remember {
                        derivedStateOf { inspectorOpen && inspectorRevealState.value >= 0.999f }
                    }
                    val parentInspectorMotionPaused = LocalMotionPaused.current
                    if (inspectorMounted) {
                        key(activeSessionId) {
                            CompositionLocalProvider(
                                LocalMotionPaused provides (parentInspectorMotionPaused || inspectorHidden),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = inspectorEnd, bottom = inspectorBottom)
                                        .width(effectiveInspectorWidth)
                                        .fillMaxHeight()
                                        .focusProperties { canFocus = !inspectorHidden }
                                        .then(
                                            if (inspectorHidden) {
                                                Modifier.clearAndSetSemantics { hideFromAccessibility() }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .layout { measurable, constraints ->
                                            if (inspectorHidden) return@layout layout(0, 0) {}
                                            val placeable = measurable.measure(constraints)
                                            layout(placeable.width, placeable.height) {
                                                placeable.placeRelative(0, 0)
                                            }
                                        }
                                        .graphicsLayer {
                                            val fraction = inspectorRevealState.value.coerceIn(0f, 1f)
                                            alpha = fraction
                                            translationX = size.width * (1f - fraction) / 3f
                                        },
                                ) {
                                    // 先于页面内容注册：页内详情、子目录的返回优先，没有可后退的层级时逐层弹出、最后收起。
                                    BackHandler(enabled = inspectorOpen, onBack = actions.onInspectorBack)
                                    val shownRoot = inspectorRoot ?: lastInspectorRoot?.let { restoreChatPages(it).firstOrNull() } ?: ChatPage.Run
                                    val inspectorEntries = remember(hubEntries) {
                                        hubEntries.map { entry ->
                                            entry.copy(onOpen = { inspectorTerminalSelected = false; entry.onOpen() })
                                        }
                                    }
                                    ChatInspectorCard(
                                        root = shownRoot,
                                        desktopSections = taskSections,
                                        entries = inspectorEntries,
                                        widened = inspectorWidened,
                                        onToggleWiden = {
                                            draggingInspectorWidth = null
                                            inspectorWidened = !inspectorWidened
                                        },
                                        onCollapse = {
                                            inspectorTerminalSelected = false
                                            actions.onSetInspectorPages(emptyList())
                                        },
                                        floating = inspectorFloats,
                                        frosted = desktopLayout != null || inspectorFloats || wallpaperConfig.isActive,
                                        backdrop = chatBackdrop,
                                        onLockTouch = actions.onLockTouch.takeIf { uiState.isGenerating && !platformCapabilities.isDesktop },
                                        terminalSelected = inspectorTerminalSelected,
                                        onSelectTerminal = if (supportsInspectorTerminalTab()) ({ inspectorTerminalSelected = true }) else null,
                                        terminalWorkspaceDir = state.terminalWorkspaceDir,
                                        terminalWorkspaceLabel = state.terminalWorkspaceLabel,
                                    ) {
                                        val exposed = inspectorOpen && inspectorWidthSettled && inspectorSettledVisible
                                        renderInspectorBody(shownRoot, false, inspectorWidthSettled, exposed)
                                    }
                                }
                            }
                        }
                    }
                    if (inspectorResize != null && inspectorRoot != null && !inspectorFloats) {
                        com.promenar.infinity.ui.common.InfinityInspectorResizeHandle(
                            currentWidth = effectiveInspectorWidth,
                            windowWidth = hostMaxWidth,
                            onDragStart = {
                                inspectorWidened = false
                                draggingInspectorWidth = inspectorWidth
                            },
                            onWidthChange = { nextWidth -> draggingInspectorWidth = nextWidth },
                            onDragEnd = { finalWidth ->
                                draggingInspectorWidth = null
                                inspectorResize.onPersistWidthDp(finalWidth.value.toInt())
                            },
                            onReset = {
                                draggingInspectorWidth = null
                                inspectorWidened = false
                                inspectorResize.onPersistWidthDp(null)
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(
                                    top = 8.dp,
                                    end = (effectiveInspectorWidth + inspectorEnd - 4.dp).coerceAtLeast(0.dp),
                                    bottom = inspectorBottom,
                                ),
                        )
                    }
                    // 收起后右缘常驻边缘条，是检视器唯一的开合入口；正文列表末端已让出它的宽度。鼠标直接拖动，触摸长按拖动。
                    Box(Modifier.fillMaxSize().padding(top = 8.dp, end = stripEnd, bottom = composerReserve + 8.dp)) {
                    AnimatedVisibility(
                        visible = inspectorRoot == null,
                        enter = fadeIn(tween(InfinityMotion.DurationShort, delayMillis = 90)) +
                            slideInHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) { it },
                        exit = fadeOut(tween(InfinityMotion.DurationShort)) +
                            slideOutHorizontally(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) { it },
                        // 未拖动时跟随窗口中线，移动范围止于输入浮岛上方。
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .inspectorStripDrag(
                                with(density) { (composerReserve + padding.calculateBottomPadding() - inspectorTop).toPx() },
                            ),
                    ) {
                        ChatInspectorStrip(
                            lastRoot = lastInspectorRoot?.let { restoreChatPages(it).firstOrNull() },
                            entries = stripEntries,
                            onExpand = {
                                inspectorTerminalSelected = false
                                actions.onSetInspectorPages(
                                    openChatPageRoot(
                                        defaultChatInspectorRoot(
                                            lastInspectorRoot?.let { restoreChatPages(it).firstOrNull() },
                                            hasRunContent,
                                            available = hubEntries.filter { it.available }.mapTo(mutableSetOf()) { it.page },
                                        ),
                                    ),
                                )
                            },
                            backdrop = chatBackdrop,
                            onLockTouch = actions.onLockTouch.takeIf { uiState.isGenerating && !platformCapabilities.isDesktop },
                            onOpenTerminal = openTerminalOnDesktop,
                        )
                    }
                    }
                }
            }
            }
        }

        // 竖屏形态：全部 8 个面板统一收敛为叠在 Scaffold（含 ChatTopBar）之上的同窗口 93% 熏黑毛玻璃上滑抽屉，
        // 避免被顶栏遮挡顶部圆角与拖拽把手，同时以 statusBarsPadding() 严守系统状态栏边界。
        if (!inspectorMode) {
            val scrimDark = MaterialTheme.infinityDomainColors.isDark
            val scrimInteraction = remember { MutableInteractionSource() }
            val collapseLabel = stringResource(Res.string.chat_inspector_collapse)
            AnimatedVisibility(
                visible = portraitDrawerOpen,
                enter = fadeIn(tween(InfinityMotion.DurationShort)),
                exit = fadeOut(tween(InfinityMotion.DurationShort)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = if (scrimDark) 0.56f else 0.22f))
                        .clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = collapseLabel,
                            onClick = { actions.onSetInspectorPages(emptyList()) },
                        )
                        .testTag(ChatInspectorTags.SCRIM),
                )
            }
            Box(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                AnimatedVisibility(
                    visible = portraitDrawerOpen,
                    enter = androidx.compose.animation.slideInVertically(
                        tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                    ) { it / 2 } + fadeIn(tween(InfinityMotion.DurationShort)),
                    exit = androidx.compose.animation.slideOutVertically(
                        tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate),
                    ) { it / 2 } + fadeOut(tween(InfinityMotion.DurationShort)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.93f),
                ) {
                    BackHandler(enabled = portraitDrawerOpen, onBack = actions.onInspectorBack)
                    val shownRoot = activeInspectorRoot ?: lastInspectorRoot?.let { restoreChatPages(it).firstOrNull() } ?: ChatPage.Run
                    ChatPortraitObsidianDrawer(
                        runStatus = taskSections.status,
                        root = shownRoot,
                        entries = hubEntries,
                        onClose = { actions.onSetInspectorPages(emptyList()) },
                        showBottomBar = stackedInspectorPage == null,
                        backdrop = chatBackdrop,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val exposed = portraitDrawerOpen &&
                            !transition.isRunning && transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
                        renderInspectorBody(shownRoot, true, true, exposed)
                    }
                }
            }
        }

        key(activeSessionId) {
        BackHandler(enabled = directoryOpen) { directoryOpen = false }
        AnimatedVisibility(
            visible = directoryOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(if (animationsEnabled) 210 else 0)) { it / 6 } + fadeIn(tween(if (animationsEnabled) 185 else 0)),
            exit = slideOutHorizontally(tween(if (animationsEnabled) 175 else 0)) { it / 6 } + fadeOut(tween(if (animationsEnabled) 145 else 0)),
        ) {
            Surface(
                modifier = (if (compactDirectory) Modifier.fillMaxWidth() else Modifier.width(directoryWidth)).fillMaxHeight(),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(Modifier.fillMaxSize().statusBarsPadding()) {
                    if (!compactDirectory) VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ChatTurnDirectory(
                        turns = directoryIndex.turns, currentIndex = readingIndex.value,
                        pending = directorySlots.map { it.item }, compact = compactDirectory,
                        canReturn = readingAnchor != null,
                        onJump = { n -> goToTurn(n); if (compactDirectory) directoryOpen = false },
                        onPending = { entry ->
                            directorySlots.firstOrNull { it.item.key == entry.key }?.let { slot ->
                                saveReadingAnchor()
                                destination = null
                                autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
                                if (compactDirectory) directoryOpen = false
                                listState.requestScrollToItem(slot.position, 0)
                            }
                        },
                        onReturn = { returnToReading(); directoryOpen = false },
                        onClose = { directoryOpen = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        }
        if (attachmentMenuCoversWindow) {
            BoxWithConstraints(modifier = Modifier.matchParentSize()) {
                val rootWidthPx = with(density) { maxWidth.toPx() }
                val rootHeightPx = with(density) { maxHeight.toPx() }
                val fallbackAnchorWidth = with(density) { 48.dp.toPx() }
                val fallbackMargin = with(density) { 16.dp.toPx() }
                val fallbackAnchorTop = rootHeightPx - with(density) { 100.dp.toPx() }
                // 状态恢复或静态预览可能先于首轮布局展开菜单；实测坐标到达前先约束在根布局内。
                val fallbackAnchorLeft = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                    fallbackMargin
                } else {
                    rootWidthPx - fallbackMargin - fallbackAnchorWidth
                }
                val fallbackAnchorBounds = Rect(
                    left = fallbackAnchorLeft,
                    top = fallbackAnchorTop,
                    right = fallbackAnchorLeft + fallbackAnchorWidth,
                    bottom = fallbackAnchorTop + fallbackAnchorWidth,
                )
                val fallbackComposerReserve = if (density.fontScale >= 1.8f) 176.dp else 136.dp
                val fallbackMaximumBottom = rootHeightPx - with(density) { fallbackComposerReserve.toPx() }
                val rootBounds = chatRootBoundsRef.value
                val attachmentPositionsReady = rootBounds != Rect.Zero &&
                    attachmentAnchorInRoot != Rect.Zero && composerTopInRoot > rootBounds.top
                val attachmentAnchorBounds = if (attachmentPositionsReady) {
                    Rect(
                        left = attachmentAnchorInRoot.left - rootBounds.left,
                        top = attachmentAnchorInRoot.top - rootBounds.top,
                        right = attachmentAnchorInRoot.right - rootBounds.left,
                        bottom = attachmentAnchorInRoot.bottom - rootBounds.top,
                    )
                } else {
                    fallbackAnchorBounds
                }
                AttachmentActionMenu(
                    expanded = attachmentMenuExpanded,
                    visibilityState = attachmentMenuVisibility,
                    anchorBounds = attachmentAnchorBounds,
                    // 首帧和键盘运动时，布局阶段再读取一次同帧锚点。
                    livePosition = {
                        val root = chatRootBoundsRef.value
                        val button = attachmentAnchorInRoot
                        val top = composerTopInRoot
                        if (root.width > 0 && button.width > 0 && top > root.top) {
                            button.translate(-root.left, -root.top) to (top - root.top)
                        } else null
                    },
                    maximumBottom = if (attachmentPositionsReady) {
                        composerTopInRoot - rootBounds.top
                    } else {
                        fallbackMaximumBottom
                    },
                    enabled = !state.isImportingDocument,
                    onDismiss = { attachmentMenuExpanded = false },
                    onPickImage = actions.onPickImages,
                    onPickDocument = actions.onPickDocuments,
                    onSketch = actions.onSketch,
                )
            }
        }
    }
    }
    }
}

@Composable
internal fun approvalRiskLabel(risk: String): String = stringResource(
    when (risk) {
        "safe_read" -> Res.string.chat_approval_risk_safe_read
        "session_state" -> Res.string.chat_approval_risk_session_state
        "file_write" -> Res.string.chat_approval_risk_file_write
        "patch" -> Res.string.chat_approval_risk_patch
        "delete" -> Res.string.chat_approval_risk_delete
        "process" -> Res.string.chat_approval_risk_process
        "script" -> Res.string.chat_approval_risk_script
        "external_write" -> Res.string.chat_approval_risk_external_write
        "schedule" -> Res.string.schedule_approval_risk
        "access_grant" -> Res.string.chat_approval_risk_access_grant
        "agent_config" -> Res.string.chat_approval_risk_agent_config
        else -> Res.string.chat_approval_risk_unknown
    },
)

/** 消息列表条目的淡入淡出；只用于透明度，不参与位移。 */
private val ChatItemFadeIn = tween<Float>(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)
private val ChatItemFadeOut = tween<Float>(InfinityMotion.DurationShort)

@Composable
internal fun ChatApprovalLiveRegion(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Assertive }
            .testTag("chat_approval_live_region"),
    ) { content() }
}

@Composable
fun ContextCircularIndicator(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = color.copy(alpha = 0.2f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
internal fun ChatComposerStatusBar(
    taskPanel: TaskPanelUiState?,
    postProcessTasks: List<PostProcessTask>,
    onRemovePostProcessTask: (String) -> Unit = {},
    onTaskClick: () -> Unit = {},
) {
    val livePanel = taskPanel?.takeUnless { it.isCompleted }
    val visible = livePanel != null || postProcessTasks.isNotEmpty()
    // 整条出现与消失时纵向展开收起；收起期间沿用最后一次的胶囊内容，不在动画中途变空。
    val shown = remember { arrayOfNulls<ComposerStatusContent>(1) }
    if (visible) shown[0] = ComposerStatusContent(livePanel, postProcessTasks)
    AnimatedVisibility(visible = visible, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
        val content = shown[0] ?: return@AnimatedVisibility
        ComposerStatusRow(content, onRemovePostProcessTask, onTaskClick)
    }
}

private data class ComposerStatusContent(
    val panel: TaskPanelUiState?,
    val postProcessTasks: List<PostProcessTask>,
)

@Composable
private fun ComposerStatusRow(
    content: ComposerStatusContent,
    onRemovePostProcessTask: (String) -> Unit,
    onTaskClick: () -> Unit,
) {
    val panel = content.panel
    val statusScroll = rememberScrollState()
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            .horizontalFadingEdges(statusScroll)
            .horizontalScroll(statusScroll).height(28.dp)
            .testTag("chat_composer_status_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (panel != null) {
            val generating = panel.capsuleMode == TaskCapsuleMode.GENERATING
            val description = if (generating) stringResource(Res.string.chat_task_generating)
                else stringResource(Res.string.chat_task_pending_accessibility, panel.pendingCount)
            Row(
                modifier = Modifier.height(28.dp).clip(InfinityShapeTokens.Field)
                    .clickable(role = Role.Button, onClick = onTaskClick)
                    .padding(horizontal = 8.dp)
                    .semantics { contentDescription = description }
                    .testTag(UiTags.CHAT_TASK_CAPSULE),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TaskStatusDot(
                    pulsing = panel.shouldPulse,
                    color = if (generating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                )
                Text(
                    text = if (generating) stringResource(Res.string.chat_task_generating)
                        else stringResource(Res.string.chat_task_pending, panel.pendingCount),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        content.postProcessTasks.forEach { task ->
            key(task.id) { PostProcessChip(task = task, onRemove = { onRemovePostProcessTask(task.id) }) }
        }
    }
}

@Composable
internal fun ChatModelSelector(
    modelName: String,
    modelId: String?,
    onClick: () -> Unit,
    /** 胶囊填充色，与推理档位胶囊同一种（见 [ComposerIslandMaterial.chip]）。 */
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    val anchor = LocalChatPopoverAnchors.current?.model
    val haptics = LocalInfinityHaptics.current
    // 40dp 外盒只撑触控区，按压反馈画在 32dp 胶囊里。
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier.height(40.dp)
            .then(if (anchor != null) Modifier.infinityPopoverAnchor(anchor) else Modifier)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = stringResource(Res.string.sheet_tab_model)) {
                haptics.perform(InfinityHapticEvent.SELECTION)
                onClick()
            }
            .testTag(UiTags.CHAT_MODEL_SELECTOR),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.height(ComposerChipHeight).composerChip(interaction, containerColor)
                .padding(start = 10.dp, end = 8.dp)
                .testTag("chat_model_capsule"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ModelBrandIcon(
                modelId = modelId,
                secondarySource = modelName,
                modifier = Modifier.size(16.dp),
                fallbackTint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = modelName.ifBlank { stringResource(Res.string.chat_model_placeholder) },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).widthIn(max = 160.dp),
            )
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TokenIndicator(
    state: ChatViewModel.TokenIndicatorState,
    onManualSummary: () -> Unit,
    isCompressing: Boolean,
) {
    var showPanel by remember { mutableStateOf(false) }
    // 面板里展开的分区在本页面内保留，再次打开面板时沿用。
    var expandedSections by remember { mutableStateOf(emptySet<String>()) }
    val anchor = rememberInfinityPopoverAnchor()
    val haptics = LocalInfinityHaptics.current

    val progress = (state.used.toFloat() / state.max.coerceAtLeast(1)).coerceIn(0f, 1f)
    val percentage = (state.used.toDouble() / state.max.coerceAtLeast(1) * 100).toInt()
    val description = stringResource(Res.string.chat_context_usage_percent, percentage)
    // 用量环没有容器，按下整体变淡，不画方块状态层。
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.height(40.dp)
            .infinityPopoverAnchor(anchor)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                if (!anchor.consumeRecentDismiss()) {
                    if (!showPanel) haptics.perform(InfinityHapticEvent.SELECTION)
                    showPanel = !showPanel
                }
            }
            .semantics { contentDescription = description }
            .testTag(UiTags.CHAT_TOKEN_INDICATOR)
            .dimOnPress(interaction)
            .widthIn(min = 40.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        // 只有圆环时与工具行其它按钮同为 40dp 宽，圆环居中。
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        ContextCircularIndicator(
            progress = progress,
            color = if (state.used > state.max * state.autoCompactionThreshold) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        // 窄窗口工具行放不下数字，只留圆环；读屏与弹出面板仍给出具体数值。
        if (com.promenar.infinity.ui.common.LocalInfinityInspectorLayout.current) {
            Text(
                text = stringResource(Res.string.chat_context_percentage, percentage),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
    // 贴着圆环向上弹出，从圆环处长出；不再用下拉菜单承载面板。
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
            state = state,
            isCompressing = isCompressing,
            expandedSections = expandedSections,
            onToggleSection = { id -> expandedSections = if (id in expandedSections) expandedSections - id else expandedSections + id },
            onManualSummary = {
                haptics.perform(InfinityHapticEvent.CONFIRM)
                onManualSummary()
                showPanel = false
            },
        )
    }
}

/** 上下文构成的一段：名称、Token 数与在构成条上的颜色。 */
private data class ContextSegment(val label: String, val tokens: Int, val color: Color)

/** 构成面板的一级分区：系统提示、工具定义、对话；[leaves] 只含非零的叶子类别。 */
private data class ContextSection(val id: String, val segment: ContextSegment, val leaves: List<ContextSegment>)

/**
 * 上下文用量面板：左侧环形总览（带自动压缩阈值刻度），右侧写清已用、上限与剩余；
 * 下方是三个分区的分色构成条，再下面是可折叠的分区列表，展开后逐行列出叶子类别。
 * 列表超出可用高度时在构成条以下滚动，立即压缩按钮固定在底部。
 */
@Composable
internal fun ContextUsagePanel(
    state: ChatViewModel.TokenIndicatorState,
    onManualSummary: () -> Unit,
    modifier: Modifier = Modifier,
    isCompressing: Boolean = false,
    expandedSections: Set<String> = emptySet(),
    onToggleSection: (String) -> Unit = {},
) {
    val progress = (state.used.toFloat() / state.max.coerceAtLeast(1)).coerceIn(0f, 1f)
    val threshold = state.autoCompactionThreshold.toFloat().coerceIn(0.5f, 0.95f)
    val thresholdLabel = stringResource(Res.string.chat_context_threshold, (threshold * 100).toInt())
    val usageLabel = stringResource(Res.string.chat_context_usage_percent, (progress * 100).toInt())
    val scheme = MaterialTheme.colorScheme
    val progressColor = if (progress > threshold) scheme.tertiary else scheme.primary
    val sectionColors = mapOf("system_prompt" to scheme.secondary, "tool_definitions" to scheme.tertiary, "conversation" to scheme.primary)
    val sections = state.categories.filter { it.id in sectionColors && it.tokens > 0 }.map { category ->
        ContextSection(
            id = category.id,
            segment = ContextSegment(contextSectionLabel(category.id), category.tokens, sectionColors.getValue(category.id)),
            leaves = category.children.filter { it.tokens > 0 }.map { leaf ->
                ContextSegment(contextLeafLabel(leaf.id, state.mcpServerNames), leaf.tokens, sectionColors.getValue(category.id))
            },
        )
    }
    val compressionUnavailableReason = when {
        isCompressing -> stringResource(Res.string.chat_context_compress_unavailable_running)
        state.isGenerating -> stringResource(Res.string.chat_context_compress_unavailable_generating)
        else -> null
    }
    Column(
        modifier = modifier.padding(InfinitySpacing.Large).testTag("context_usage_panel"),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
            ContextUsageRing(
                progress = progress,
                threshold = threshold,
                color = progressColor,
                label = stringResource(Res.string.chat_context_percentage, (progress * 100).toInt()),
                modifier = Modifier.size(64.dp).semantics {
                    contentDescription = thresholdLabel
                    stateDescription = usageLabel
                },
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(
                        Res.string.chat_context_usage_total,
                        ChatViewModel.formatTokenCount(state.used),
                        ChatViewModel.formatTokenCount(state.max),
                    ),
                    style = InfinityTypography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(
                        Res.string.chat_context_remaining,
                        ChatViewModel.formatTokenCount((state.max - state.used).coerceAtLeast(0)),
                    ),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(text = thresholdLabel, style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        ContextCompositionBar(segments = sections.map { it.segment }, max = state.max)
        if (sections.isNotEmpty()) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("context_usage_sections"),
            ) {
                sections.forEach { section ->
                    ContextSectionHeader(section, expanded = section.id in expandedSections, onToggle = { onToggleSection(section.id) })
                    AnimatedVisibility(visible = section.id in expandedSections) {
                        Column(Modifier.padding(start = 14.dp, bottom = 4.dp)) {
                            section.leaves.forEach { leaf -> ContextLeafRow(leaf, total = state.used) }
                        }
                    }
                }
            }
        }
        // 只在确有工具结果被折叠时说明；保留轮数是固定配置，在会话设置里调整。
        if (state.foldedToolResults > 0) {
            Text(
                text = stringResource(Res.string.chat_context_folded, state.foldedToolResults),
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        InfinityButton(
            text = stringResource(Res.string.chat_context_btn_compress),
            onClick = onManualSummary,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Standard,
            enabled = compressionUnavailableReason == null,
            icon = Icons.Rounded.Compress,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .testTag("context_usage_compact_now"),
        )
        if (compressionUnavailableReason != null) {
            Text(
                text = compressionUnavailableReason,
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

/** 分区标题行：色块、名称、合计与展开箭头，整行可点。 */
@Composable
private fun ContextSectionHeader(section: ContextSection, expanded: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "context_section_chevron")
    val state = stringResource(if (expanded) Res.string.chat_context_section_expanded else Res.string.chat_context_section_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(InfinityShapeTokens.Small)
            .clickable(enabled = section.leaves.isNotEmpty(), role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state }
            .testTag("context_section_${section.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(section.segment.color))
        Text(
            section.segment.label,
            style = InfinityTypography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            ChatViewModel.formatTokenCount(section.segment.tokens),
            style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        Icon(
            Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp).rotate(rotation),
        )
    }
}

/** 叶子类别一行：短名称、Token 数与按占已用总量比例的短条。 */
@Composable
private fun ContextLeafRow(leaf: ContextSegment, total: Int) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val share = (leaf.tokens.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(leaf.label, style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            ChatViewModel.formatTokenCount(leaf.tokens),
            style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        Canvas(Modifier.width(48.dp).height(6.dp).clip(CircleShape)) {
            drawRect(track)
            // 非零的类别至少画出一小段，避免看起来像没有占用。
            drawRect(leaf.color, size = androidx.compose.ui.geometry.Size(maxOf(size.width * share, size.height), size.height))
        }
    }
}

@Composable
private fun contextSectionLabel(id: String): String = stringResource(
    when (id) {
        "system_prompt" -> Res.string.chat_context_section_system
        "tool_definitions" -> Res.string.chat_context_section_tools
        else -> Res.string.chat_context_section_conversation
    },
)

/** 叶子类别的短名称；MCP 服务器用服务器名，查不到时用其 id。 */
@Composable
private fun contextLeafLabel(id: String, mcpServerNames: Map<String, String>): String {
    if (id.startsWith("mcp:")) {
        val serverId = id.removePrefix("mcp:")
        return stringResource(Res.string.chat_context_leaf_mcp, mcpServerNames[serverId] ?: serverId)
    }
    val res = ContextLeafLabels[id] ?: return id
    return stringResource(res)
}

private val ContextLeafLabels = mapOf(
    "assistant_prompt" to Res.string.chat_context_leaf_assistant_prompt,
    "session_instructions" to Res.string.chat_context_leaf_session_instructions,
    "project_rules" to Res.string.chat_context_leaf_project_rules,
    "runtime" to Res.string.chat_context_leaf_runtime,
    "permissions" to Res.string.chat_context_leaf_permissions,
    "tool_guidance" to Res.string.chat_context_leaf_tool_guidance,
    "skill_catalog" to Res.string.chat_context_leaf_skill_catalog,
    "knowledge_catalog" to Res.string.chat_context_leaf_knowledge_catalog,
    "history_summary" to Res.string.chat_context_leaf_history_summary,
    "builtin" to Res.string.chat_context_leaf_builtin,
    "user_body" to Res.string.chat_context_leaf_user_body,
    "assistant_body" to Res.string.chat_context_leaf_assistant_body,
    "reasoning" to Res.string.chat_context_leaf_reasoning,
    "tool_calls" to Res.string.chat_context_leaf_tool_calls,
    "tool_results" to Res.string.chat_context_leaf_tool_results,
    "media" to Res.string.chat_context_leaf_media,
    "memory" to Res.string.chat_context_leaf_memory,
    "retrieval" to Res.string.chat_context_leaf_retrieval,
    "knowledge_graph" to Res.string.chat_context_leaf_knowledge_graph,
    "system_time" to Res.string.chat_context_leaf_system_time,
    "snapshot" to Res.string.chat_context_leaf_snapshot,
    "web_search" to Res.string.chat_context_leaf_web_search,
    "task_plan" to Res.string.chat_context_leaf_task_plan,
    "status_board" to Res.string.chat_context_leaf_status_board,
    "state_board" to Res.string.chat_context_leaf_status_board,
    "skill_body" to Res.string.chat_context_leaf_skill_body,
    "stage_instructions" to Res.string.chat_context_leaf_stage_instructions,
    "character_scenario" to Res.string.chat_context_leaf_character_scenario,
    "lorebook" to Res.string.chat_context_leaf_lorebook,
    "story_tools" to Res.string.chat_context_leaf_story_tools,
    "uncompressed_dialogue" to Res.string.chat_context_leaf_uncompressed_dialogue,
    "rag_history" to Res.string.chat_context_leaf_rag_history,
    "rag_lore" to Res.string.chat_context_leaf_rag_lore,
    "external_knowledge" to Res.string.chat_context_leaf_external_knowledge,
    "story_graph" to Res.string.chat_context_leaf_story_graph,
)

/** 环形总览：底环、用量弧与一道自动压缩阈值刻度，中间写百分比。 */
@Composable
private fun ContextUsageRing(progress: Float, threshold: Float, color: Color, label: String, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val marker = MaterialTheme.colorScheme.onSurface
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke))
            if (progress > 0f) {
                drawArc(color, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            val angle = Math.toRadians((-90.0 + 360.0 * threshold))
            val radius = size.minDimension / 2
            val outer = Offset(center.x + (radius * kotlin.math.cos(angle)).toFloat(), center.y + (radius * kotlin.math.sin(angle)).toFloat())
            val inner = Offset(center.x + ((radius - stroke) * kotlin.math.cos(angle)).toFloat(), center.y + ((radius - stroke) * kotlin.math.sin(angle)).toFloat())
            drawLine(marker, inner, outer, strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
        }
        Text(label, style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 分色构成条：各段按占上限的比例排开，未用部分是底色。 */
@Composable
private fun ContextCompositionBar(segments: List<ContextSegment>, max: Int) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
        drawRect(track)
        var x = 0f
        val total = max.coerceAtLeast(1).toFloat()
        segments.forEach { segment ->
            val width = size.width * (segment.tokens / total).coerceIn(0f, 1f)
            if (width > 0f) {
                drawRect(segment.color, topLeft = Offset(x, 0f), size = androidx.compose.ui.geometry.Size(width.coerceAtMost(size.width - x), size.height))
                x += width
            }
        }
    }
}

@Composable
internal fun ContextCompactionFeedback(
    state: ChatViewModel.CompressionState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val phaseKey = when {
        state.isCompressing -> 0
        state.result != null -> 1
        state.isNoOp -> 2
        else -> 3
    }
    AnimatedContent(
        targetState = phaseKey,
        transitionSpec = { InfinityMotion.fadeThrough() },
        label = "context_compaction_feedback_morph",
        modifier = modifier
            .fillMaxWidth()
            .testTag("context_compaction_feedback")
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) { phase ->
        when (phase) {
            0 -> {
                CompactionTimelineDividerFrame {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        LiveStepDots(
                            phase = GenerationMotionPhase.WAIT,
                            dotSize = 3.5.dp,
                        )
                        Text(
                            text = state.detail.ifBlank { stringResource(Res.string.chat_context_compacting) },
                            style = InfinityTypography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val compactionStartedAt = state.startedAtMs
                        if (compactionStartedAt != null) {
                            LiveElapsedText(
                                startedAt = compactionStartedAt,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            )
                        }
                    }
                }
            }

            1 -> {
                ContextCompactionTimelineDivider(
                    delta = state.result.orEmpty(),
                    trailing = {
                        InfinityIconButton(
                            onClick = onDismiss,
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(Res.string.common_dismiss),
                            modifier = Modifier.size(32.dp).testTag("context_compaction_dismiss"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    },
                )
            }

            2 -> {
                CompactionTimelineDividerFrame(
                    trailing = {
                        InfinityIconButton(
                            onClick = onDismiss,
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(Res.string.common_dismiss),
                            modifier = Modifier.size(32.dp).testTag("context_compaction_dismiss"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    },
                ) {
                    Text(
                        text = state.detail,
                        style = InfinityTypography.labelSmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.chat_context_compaction_failed_title),
                            style = InfinityTypography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.detail.isNotBlank()) {
                            Text(
                                text = state.detail,
                                style = InfinityTypography.labelSmall.copy(fontSize = 11.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (state.failureReason != ContextCompactionFailureReason.GENERATION_ACTIVE) {
                        InfinityPillButton(
                            text = stringResource(Res.string.chat_context_compaction_retry),
                            onClick = onRetry,
                            tone = InfinityPillTone.NEUTRAL,
                            icon = Icons.Rounded.Refresh,
                            compact = true,
                            modifier = Modifier.testTag("context_compaction_retry"),
                        )
                    }
                    InfinityIconButton(
                        onClick = onDismiss,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(Res.string.common_dismiss),
                        modifier = Modifier.size(32.dp).testTag("context_compaction_dismiss"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class RagCardRenderSnapshot(
    val phases: List<com.promenar.infinity.data.model.RagPhase>,
    val references: List<com.promenar.infinity.data.model.RagReference>?,
    val kgPaths: List<com.promenar.infinity.data.model.KgPath>?,
    val citations: List<com.promenar.infinity.data.model.Citation>?,
    val isComplete: Boolean,
    val trace: com.promenar.infinity.data.model.RagRetrievalTrace?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatTopBar(
    title: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onSessionPrompt: () -> Unit = {},
    onClearHistory: () -> Unit,
    onRename: () -> Unit,
    onDeleteSession: () -> Unit,
    onExport: () -> Unit = {},
    showDivider: Boolean = false,
    windowInsets: WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
    /** 窄窗口 ⋮ 左侧的功能面板入口条目（见 [chatPanelHubEntries]）；宽窗口由检视器页签承载，传 null。 */
    panelHub: List<PanelHubEntry>? = null,
    git: com.promenar.infinity.ui.git.GitEntrySummary.Repository? = null,
    onOpenGit: () -> Unit = {},
    runMode: com.promenar.infinity.ui.chat.runmode.RunModeBadge? = null,
    onRunMode: () -> Unit = {},
    runModeMenuExpanded: Boolean = false,
    runModeLinuxSupported: Boolean = true,
    onDismissRunModeMenu: () -> Unit = {},
    onSelectRunMode: (com.promenar.infinity.domain.model.SessionRunMode) -> Unit = {},
    /** 状态行中运行模式之后的会话工作区；为 null 时不显示。 */
    workspace: com.promenar.infinity.ui.workspace.SessionWorkspaceUi? = null,
    onWorkspaceStatus: () -> Unit = {},
    /** 分支会话：标题前显示分支标记；主会话仍在时点按回到主会话。 */
    branchOpenParent: (() -> Unit)? = null,
    isBranch: Boolean = false,
    /** 窄窗口 ⋮ 左侧的锁定触摸；宽窗口由检视器运行页承载，传 null。 */
    touchLock: ChatTopBarTouchLock? = null,
    onOpenDirectory: (() -> Unit)? = null,
) {
    val haptics = LocalInfinityHaptics.current
    var showMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberInfinityPopoverAnchor()
    val finder = com.promenar.infinity.ui.common.LocalTouchQuickFind.current

    val dividerAlpha by animateFloatAsState(
        targetValue = if (showDivider) 1f else 0f,
        animationSpec = tween(150),
        label = "chat_top_divider",
    )
    Box {
    TopAppBar(
        expandedHeight = if (git != null || runMode != null || workspace != null) 64.dp else 56.dp,
        windowInsets = windowInsets,
        title = {
            // 标题独占首行；运行模式、工作区与 Git 合并为其下的状态行，标题再长也不挤动模式标识。
            val statusLine = git != null || runMode != null || workspace != null
            Column {
              Box(
                  modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = if (statusLine) 30.dp else 48.dp)
                      .padding(bottom = if (statusLine) 1.dp else 0.dp),
                  contentAlignment = if (statusLine) Alignment.BottomStart else Alignment.CenterStart,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (isBranch) {
                      val branchLabel = stringResource(Res.string.branch_label)
                      Icon(
                          Icons.Rounded.AccountTree,
                          contentDescription = branchLabel,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier
                              .then(
                                  if (branchOpenParent != null) Modifier.clickable(
                                      role = Role.Button,
                                      onClickLabel = stringResource(Res.string.session_message_open_parent),
                                      onClick = branchOpenParent,
                                  ) else Modifier,
                              )
                              .padding(end = 6.dp)
                              .size(18.dp)
                              .testTag("chat_top_branch"),
                      )
                  }
                  // 长标题单行横滑、右侧渐隐，不用省略号。
                  InfinityHeaderTitle(
                      text = title,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier
                          .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.chat_menu_rename), onClick = onRename)
                          .testTag("chat_top_title"),
                  )
                }
              }
                if (statusLine) BoxWithConstraints {
                    val style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum")
                    val chipStyle = InfinityTypography.labelMedium
                    val measurer = rememberTextMeasurer()
                    val density = LocalDensity.current
                    val runLabel = if (runMode != null) stringResource(runMode.mode.labelResource()) else null
                    val workspaceName = workspace?.let { com.promenar.infinity.ui.git.shortenMiddle(workspaceStatusName(it), 18) }
                    val gitLine = git?.let { com.promenar.infinity.ui.git.gitSummaryLine(it, compactChanges = true) }
                    val gitSuffix = git?.let { com.promenar.infinity.ui.git.gitSummarySuffix(it, compactChanges = true) }.orEmpty()
                    val gitBranch = gitLine?.removeSuffix(gitSuffix)?.let { com.promenar.infinity.ui.git.shortenMiddle(it, 22) }
                    val gitCounts = gitSuffix.removePrefix(" $InfinityMetaSeparator ")
                    val available = constraints.maxWidth.toFloat()
                    // 状态行逐级收缩：先收 Git 分支名，再把 Git 收成图标，最后运行模式只留图标。
                    val fit = remember(available, runLabel, workspaceName, gitLine, style, density) {
                        fun text(value: String, textStyle: androidx.compose.ui.text.TextStyle = style) =
                            measurer.measure(value, textStyle, maxLines = 1, softWrap = false).size.width.toFloat()
                        fun dp(value: Float) = with(density) { value.dp.toPx() }
                        val gitIcon = if (gitLine != null) dp(13f) else 0f
                        val gitText = dp(3f) + gitIcon
                        statusLineFit(
                            available = available,
                            widths = StatusLineWidths(
                                runFull = runLabel?.let { dp(17f) + text(it, chipStyle) } ?: 0f,
                                runIcon = if (runLabel != null) dp(14f) else 0f,
                                workspace = workspaceName?.let { dp(16f) + text(it) } ?: 0f,
                                gitFull = if (gitLine != null) gitText + text(gitBranch.orEmpty()) + text(gitSuffix) else 0f,
                                gitSuffix = if (gitLine != null) gitText + text(gitCounts) else 0f,
                                gitIcon = gitIcon,
                                separator = text(" $InfinityMetaSeparator "),
                            ),
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        // 运行模式标识只在侧载版出现；模式、工作区、分支各是独立的点按目标。
                        if (runMode != null) {
                            Box {
                                com.promenar.infinity.ui.chat.runmode.RunModeChip(
                                    runMode.mode,
                                    runMode.unavailable,
                                    onClick = onRunMode,
                                    showLabel = fit != StatusLineFit.RUN_ICON,
                                    modifier = Modifier.infinityMenuHost(active = runModeMenuExpanded),
                                )
                                com.promenar.infinity.ui.chat.runmode.RunModeDropdownMenu(
                                    expanded = runModeMenuExpanded,
                                    selected = runMode.mode,
                                    linuxSupported = runModeLinuxSupported,
                                    onDismissRequest = onDismissRunModeMenu,
                                    onSelect = onSelectRunMode,
                                )
                            }
                        }
                        if (runMode != null && (workspace != null || git != null)) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 24.dp)
                                    .padding(top = 2.dp),
                                contentAlignment = Alignment.TopStart,
                            ) {
                                Text(" $InfinityMetaSeparator ", style = style, color = MaterialTheme.colorScheme.outline, maxLines = 1, softWrap = false)
                            }
                        }
                        if (workspace != null && workspaceName != null) {
                            ChatTopBarWorkspace(
                                workspace = workspace,
                                name = workspaceName,
                                style = style,
                                onClick = onWorkspaceStatus,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (workspace != null && git != null) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 24.dp)
                                    .padding(top = 2.dp),
                                contentAlignment = Alignment.TopStart,
                            ) {
                                Text(" $InfinityMetaSeparator ", style = style, color = MaterialTheme.colorScheme.outline, maxLines = 1, softWrap = false)
                            }
                        }
                        // 分支 · 改动数 · ↑领先，点开 Git 面板；收缩时依次去掉分支名、只留图标，读屏始终读完整摘要。
                        if (git != null && gitLine != null) {
                            val description = stringResource(Res.string.git_top_bar_cd, gitLine)
                            Box(
                                modifier = Modifier
                                    .then(if (workspace == null) Modifier.weight(1f, fill = false) else Modifier)
                                    .heightIn(min = 24.dp)
                                    .clickable(role = Role.Button, onClick = onOpenGit)
                                    .clearAndSetSemantics { contentDescription = description }
                                    .testTag(UiTags.CHAT_GIT_LINE)
                                    .padding(top = 2.dp),
                                contentAlignment = Alignment.TopStart,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.AccountTree,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    when (fit) {
                                        StatusLineFit.FULL -> Row(verticalAlignment = Alignment.CenterVertically) {
                                            // 长分支名先从中间缩短，仍放不下时只截分支名，改动数与领先落后始终完整。
                                            Text(
                                                text = gitBranch.orEmpty(),
                                                style = style,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Text(text = gitSuffix, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                                        }
                                        StatusLineFit.GIT_SUFFIX -> if (gitCounts.isNotEmpty()) {
                                            Text(text = gitCounts, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                                        }
                                        StatusLineFit.GIT_ICON, StatusLineFit.RUN_ICON -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        navigationIcon = {
            LocalChatNavigationIcon.current?.invoke() ?: InfinityBackButton(onClick = onBack)
        },
        actions = {
            // 已有导航轨的会话由轨道承载入口。直屏保留锁、检视器与选项的原有顺序。
            val inlineRuntime = !LocalPlatformCapabilities.current.isDesktop &&
                LocalChatNavigationIcon.current == null && LocalRuntimeEntry.current != null
            val compactActions = inlineRuntime && androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width <
                with(LocalDensity.current) { 370.dp.roundToPx() }
            val target = if (compactActions) 42.dp else InfinitySpacing.MinimumTouchTarget
            if (touchLock != null) {
                // 不生成时保留透明占位，标题宽度与 ⋮ 的位置不随生成开始结束跳动。
                Box(
                    Modifier.width(target).height(InfinitySpacing.MinimumTouchTarget)
                        .graphicsLayer { alpha = if (touchLock.enabled) 1f else 0f }
                        .then(if (touchLock.enabled) Modifier else Modifier.clearAndSetSemantics {}),
                    contentAlignment = Alignment.Center,
                ) {
                    if (touchLock.enabled) TouchLockButton(onLock = touchLock.onLock, iconSize = 22.dp, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (finder != null && com.promenar.infinity.ui.common.LocalInfinityInspectorLayout.current) {
                InfinityIconButton(
                    icon = Icons.Rounded.Search, contentDescription = inspectorWords("快速查找", "Quick find"),
                    modifier = Modifier.size(48.dp).testTag("chat_quick_find"),
                    onClick = { finder.visible = true },
                )
            }
            if (inlineRuntime) RuntimeEntry(Modifier.width(target))
            if (panelHub != null) PanelHubButton(panelHub, Modifier.width(target))
            Box(Modifier.infinityPopoverAnchor(menuAnchor)) {
                InfinityIconButton(
                    onClick = { showMenu = true },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.chat_cd_options),
                    modifier = Modifier.width(target).testTag(UiTags.CHAT_OPTIONS),
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                InfinityDropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    minWidth = 190.dp,
                ) {
                    if (onOpenDirectory != null) {
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, null, Modifier.size(20.dp)) },
                            text = { Text(inspectorWords("会话目录与搜索", "Conversation outline"), style = InfinityTypography.labelLarge) },
                            onClick = { showMenu = false; onOpenDirectory() },
                        )
                    }
                    InfinityMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        text = { Text(stringResource(Res.string.chat_menu_session_settings), style = InfinityTypography.labelLarge) },
                        modifier = Modifier.testTag(UiTags.CHAT_SESSION_SETTINGS),
                        onClick = {
                            showMenu = false
                            onSettings()
                        }
                    )
                    InfinityMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        text = { Text(stringResource(Res.string.chat_session_prompt_title), style = InfinityTypography.labelLarge) },
                        onClick = {
                            showMenu = false
                            onSessionPrompt()
                        }
                    )
                    InfinityMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        text = { Text(stringResource(Res.string.chat_menu_clear_history), style = InfinityTypography.labelLarge) },
                        onClick = {
                            showMenu = false
                            onClearHistory()
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
                    InfinityMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        text = { Text(stringResource(Res.string.chat_menu_rename), style = InfinityTypography.labelLarge) },
                        onClick = {
                            showMenu = false
                            onRename()
                        }
                    )
                    InfinityMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.IosShare,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        text = { Text(stringResource(Res.string.session_export_title), style = InfinityTypography.labelLarge) },
                        modifier = Modifier.testTag(com.promenar.infinity.ui.chat.export.SessionExportTags.MENU),
                        onClick = {
                            showMenu = false
                            onExport()
                        }
                    )
                    InfinityMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        text = {
                            Text(
                                stringResource(Res.string.chat_menu_delete_session),
                                style = InfinityTypography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDeleteSession()
                        }
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        modifier = Modifier.testTag("chat_top_bar"),
    )
    HorizontalDivider(
        thickness = 0.75.dp,
        color = com.promenar.infinity.ui.common.rememberFrostedChromeMaterial(
            com.promenar.infinity.ui.common.FrostedChromeRole.TOP_BAR,
        ).edgeDivider,
        modifier = Modifier.align(Alignment.BottomCenter).alpha(dividerAlpha),
    )
    }
}

/** 顶栏锁定触摸入口；[enabled] 为 false（不在生成）时只留透明占位。 */
@Immutable
data class ChatTopBarTouchLock(val enabled: Boolean, val onLock: () -> Unit)

private val BrowserMaximizedInset = 24.dp

/** 顶栏状态行中工作区的显示名称。 */
@Composable
private fun workspaceStatusName(workspace: com.promenar.infinity.ui.workspace.SessionWorkspaceUi): String = when (workspace) {
    com.promenar.infinity.ui.workspace.SessionWorkspaceUi.Loading -> "…"
    com.promenar.infinity.ui.workspace.SessionWorkspaceUi.Private -> com.promenar.infinity.ui.workspace.privateWorkspaceLabel()
    is com.promenar.infinity.ui.workspace.SessionWorkspaceUi.Directory -> workspace.name
    is com.promenar.infinity.ui.workspace.SessionWorkspaceUi.Unavailable -> workspace.name ?: stringResource(Res.string.workspace_missing_name)
}

/** 顶栏状态行中的工作区：文件夹图标加名称，不可用时换成警示色；名称取状态行剩余宽度，放不下时从末尾省略。 */
@Composable
private fun ChatTopBarWorkspace(
    workspace: com.promenar.infinity.ui.workspace.SessionWorkspaceUi,
    name: String,
    style: androidx.compose.ui.text.TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unavailable = workspace is com.promenar.infinity.ui.workspace.SessionWorkspaceUi.Unavailable
    val color = if (unavailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    val description = stringResource(Res.string.chat_top_workspace_cd, workspaceStatusName(workspace))
    Box(
        modifier = modifier
            .heightIn(min = 24.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description }
            .testTag(UiTags.CHAT_WORKSPACE_LINE)
            .padding(top = 2.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                if (unavailable) Icons.Rounded.Warning else Icons.Outlined.Folder,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp),
            )
            Text(text = name, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun RenameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentName) }

    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.chat_dialog_rename_title),
        message = "",
        confirmText = stringResource(Res.string.common_btn_confirm),
        cancelText = stringResource(Res.string.common_btn_cancel),
        onConfirm = { onConfirm(text) },
        onCancel = onDismiss,
        confirmEnabled = text.isNotBlank(),
        content = {
            InfinityTextField(
                textStyle = LocalTextStyle.current.forInput(),
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(stringResource(Res.string.chat_dialog_rename_placeholder))
                },
                singleLine = true,
            )
        },
    )
}

@Composable
internal fun ChatComposerAttachments(
    imageUris: List<PlatformChatUri>,
    documents: List<MessageDocumentAttachment>,
    isImporting: Boolean,
    onRemoveImage: (Int) -> Unit = {},
    onRemoveDocument: (String) -> Unit = {},
    budgetNotice: DraftBudgetNotice? = null,
    /** 被拦下的发送次数，每次增加时提示条闪一次。 */
    budgetNoticeFlashes: Int = 0,
    onSaveDocument: (suspend (String) -> com.promenar.infinity.data.document.DocumentWorkspaceSaveResult)? = null,
    onSwitchModel: () -> Unit = {},
    imageAnnotationKinds: List<com.promenar.infinity.domain.media.ImageAnnotationKind?> = emptyList(),
    onEditImage: ((Int) -> Unit)? = null,
    session: Session? = null,
) {
    val animated = rememberAnimationsEnabled()
    val duration = if (animated) 205 else 0
    val pieces = remember(imageUris, imageAnnotationKinds, documents, session) {
        // 同一张图可多次选入。横带按出现序号区分，回调仍走原列表的下标。
        val seen = HashMap<String, Int>()
        buildList<ComposerPiece> {
            imageUris.forEachIndexed { index, uri ->
                val source = uri.toString()
                add(ComposerPiece.Image("image:$source#${seen.merge(source, 1, Int::plus)}", index, uri, imageAnnotationKinds.getOrNull(index)))
            }
            documents.forEach { document ->
                val inline = document.shouldInlineDocument(
                    session, isCurrentTurn = true, canUseWorkspaceTools = session?.options?.toolsEnabled != false,
                )
                add(ComposerPiece.Document(document, inline))
            }
        }
    }
    val visible = pieces.isNotEmpty() || isImporting
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(duration), expandFrom = Alignment.Bottom) + fadeIn(tween(duration)),
        exit = shrinkVertically(tween(duration), shrinkTowards = Alignment.Bottom) + fadeOut(tween(duration / 2)),
    ) {
        // 仅在退场期间保留最后一帧，收起后随动画内容一起释放。
        val shown = rememberLastNonNull(pieces.takeIf { visible }).orEmpty()
        val importing = rememberLastNonNull(isImporting.takeIf { visible }) == true
        val notice = rememberLastNonNull(budgetNotice)
        Column(Modifier.fillMaxWidth().padding(top = ComposerShellAttachmentInset)) {
            Row(
                Modifier.fillMaxWidth()
                    .then(if (documents.isNotEmpty() || importing) Modifier.testTag(UiTags.CHAT_DOCUMENT_CHIPS) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (shown.isNotEmpty()) {
                    ComposerPieceStrip(
                        pieces = shown,
                        modifier = Modifier.weight(1f),
                        notice = budgetNotice,
                        animated = animated,
                        enabled = visible,
                        onEditImage = onEditImage,
                        onRemove = { piece ->
                            when (piece) {
                                is ComposerPiece.Image -> onRemoveImage(piece.index)
                                is ComposerPiece.Document -> onRemoveDocument(piece.value.id)
                            }
                        },
                    )
                }
                AnimatedVisibility(
                    visible = importing,
                    enter = fadeIn(tween(duration)) + androidx.compose.animation.expandHorizontally(tween(duration)),
                    exit = fadeOut(tween(duration / 2)) + androidx.compose.animation.shrinkHorizontally(tween(duration)),
                ) {
                    val label = stringResource(Res.string.chat_document_importing)
                    Box(
                        Modifier.size(48.dp).testTag(UiTags.CHAT_DOCUMENT_IMPORTING)
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        InfinityCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }
            }
            AnimatedVisibility(
                visible = budgetNotice != null,
                enter = fadeIn(tween(duration)) + expandVertically(tween(duration)),
                exit = fadeOut(tween(duration)) + shrinkVertically(tween(duration)),
            ) {
                if (notice != null) {
                    // 普通附件与正文之间由编辑区提供留白，仅在出现预算提示时隔开两行。
                    Box(Modifier.padding(top = 8.dp)) {
                        DraftBudgetNoticeBar(notice, budgetNoticeFlashes, onSaveDocument, onSwitchModel)
                    }
                }
            }
        }
    }
}

private sealed interface ComposerPiece {
    val key: String

    data class Image(
        override val key: String,
        val index: Int,
        val uri: PlatformChatUri,
        val annotation: ImageAnnotationKind?,
    ) : ComposerPiece

    data class Document(val value: MessageDocumentAttachment, val inline: Boolean) : ComposerPiece {
        override val key = "document:${value.id}"
    }
}

@Composable
private fun ComposerPieceStrip(
    pieces: List<ComposerPiece>,
    modifier: Modifier,
    notice: DraftBudgetNotice?,
    animated: Boolean,
    enabled: Boolean,
    onEditImage: ((Int) -> Unit)?,
    onRemove: (ComposerPiece) -> Unit,
) {
    val flags = notice?.flaggedDocumentIds.orEmpty()
    val state = rememberLazyListState()
    val duration = if (animated) 205 else 0
    val edges = if (state.canScrollBackward || state.canScrollForward) {
        Modifier.horizontalFadingEdges(state.canScrollBackward, state.canScrollForward, 15.dp)
    } else Modifier
    BoxWithConstraints(modifier.height(68.dp)) {
        val cell = if (pieces.size == 1) maxWidth.coerceAtMost(286.dp)
            else ((maxWidth - 6.dp) / 2).coerceIn(130.dp, 234.dp)
        LazyRow(
            Modifier.fillMaxSize().then(edges).railWheel(com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop, state),
            state = state,
            contentPadding = PaddingValues(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(pieces, key = { _, piece -> piece.key }) { index, piece ->
                val moving = if (animated) Modifier.animateItem(
                    fadeInSpec = tween(duration),
                    placementSpec = tween(duration),
                    fadeOutSpec = tween(duration / 2),
                ) else Modifier
                when (piece) {
                    is ComposerPiece.Document -> ComposerDocumentLabel(
                        piece, moving.width(cell).height(68.dp), flags, enabled, index + 1, pieces.size,
                    ) { onRemove(piece) }
                    is ComposerPiece.Image -> {
                        val diameter by animateDpAsState(
                            targetValue = if (index == 0) 56.dp else 43.dp,
                            animationSpec = tween(duration), label = "待发附件直径",
                        )
                        ComposerImageOrb(
                            piece, moving.width(diameter + 12.dp).height(68.dp), diameter,
                            index + 1, pieces.size, enabled, onEditImage,
                        ) { onRemove(piece) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerDocumentLabel(
    piece: ComposerPiece.Document,
    modifier: Modifier,
    flags: Set<String>,
    enabled: Boolean,
    position: Int,
    count: Int,
    onRemove: () -> Unit,
) {
    val doc = piece.value
    val palette = MaterialTheme.colorScheme
    val mode = stringResource(if (piece.inline) Res.string.chat_document_inline_badge else Res.string.chat_document_reference_mode)
    val source = stringResource(if (piece.inline) Res.string.chat_document_inline_badge else Res.string.chat_document_workspace_badge)
    var opened by remember(doc.id) { mutableStateOf(false) }
    val remove = stringResource(Res.string.chat_cd_remove_document)
    Box(modifier) {
        FileIdentityDetails(
            opened && enabled, { opened = false }, doc.name, "$source  ·  ${formatCompactAttachmentSize(doc.sizeBytes)}",
            Modifier.testTag(UiTags.chatDocumentDetails(doc.id)),
        )
        Row(
            Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                .testTag(UiTags.chatDocumentChip(doc.id)).infinityPointerHand()
                .semantics {
                    stateDescription = "$position / $count"
                    customActions = listOf(CustomAccessibilityAction(remove) {
                        if (enabled) onRemove()
                        enabled
                    })
                }
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = stringResource(Res.string.chat_document_view_details)) {
                    opened = true
                }.padding(start = 2.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ComposerPieceArt(piece, flags, 42.dp)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                FileIdentityTitle(doc.name, MaterialTheme.typography.labelMedium, palette.onSurface)
                Text(
                    mode, style = MaterialTheme.typography.labelSmall, color = palette.onSurfaceVariant,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ComposerRemoveButton(
            onRemove, enabled, "$remove ${doc.name}",
            Modifier.offset(x = 23.dp, y = 1.dp).size(32.dp).testTag(UiTags.chatDocumentRemove(doc.id)),
        )
    }
}

@Composable
private fun ComposerImageOrb(
    piece: ComposerPiece.Image,
    modifier: Modifier,
    diameter: Dp,
    position: Int,
    count: Int,
    enabled: Boolean,
    onEditImage: ((Int) -> Unit)?,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val remove = stringResource(Res.string.chat_cd_remove_image)
    Box(modifier, contentAlignment = Alignment.Center) {
        val art = Modifier.size(diameter).clip(CircleShape).background(scheme.surface)
            .border(.75.dp, scheme.outlineVariant.copy(alpha = .66f), CircleShape)
            .semantics {
                stateDescription = "$position / $count"
                customActions = listOf(CustomAccessibilityAction(remove) {
                    if (enabled) onRemove()
                    enabled
                })
            }
        var preview by remember(piece.uri) { mutableStateOf(false) }
        val label = stringResource(if (onEditImage != null) Res.string.annotation_cd_edit_image else Res.string.chat_cd_selected_image)
        Box(art.infinityPointerHand().clickable(enabled = enabled, role = Role.Button, onClickLabel = label) {
            if (onEditImage != null) onEditImage(piece.index) else preview = true
        }.padding(1.dp)) {
            ComposerPieceArt(piece, emptySet(), diameter - 2.dp)
        }
        if (preview) {
            com.promenar.infinity.ui.renderer.ImageLightbox(
                imageUrl = piece.uri.toString(),
                model = piece.uri.toImageModel(),
                onDismiss = { preview = false },
            )
        }
        val offset = diameter * .36f
        ComposerRemoveButton(onRemove, enabled, "$remove $position", Modifier.offset(x = offset, y = -offset).size(32.dp))
    }
}

@Composable
private fun ComposerRemoveButton(onRemove: () -> Unit, enabled: Boolean, label: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    InfinityIconButton(
        onClick = onRemove, enabled = enabled, size = InfinityIconButtonSize.Compact,
        contentDescription = label, modifier = modifier,
    ) {
        Icon(
            Icons.Rounded.Close, null, Modifier.size(19.dp).clip(CircleShape)
                .background(scheme.surface).border(.8.dp, scheme.outlineVariant, CircleShape)
                .padding(3.dp), tint = scheme.onSurface,
        )
    }
}

private fun ImageAnnotationKind.composerLabel() = when (this) {
    ImageAnnotationKind.MARKUP -> Res.string.annotation_kind_markup
    ImageAnnotationKind.MASK -> Res.string.annotation_kind_mask
    ImageAnnotationKind.SKETCH -> Res.string.annotation_kind_sketch
}

@Composable
private fun ComposerPieceArt(piece: ComposerPiece, flags: Set<String>, size: Dp) {
    val scheme = MaterialTheme.colorScheme
    when (piece) {
        is ComposerPiece.Image -> Box(Modifier.size(size)) {
            coil3.compose.AsyncImage(
                model = piece.uri.toImageModel(),
                contentDescription = stringResource(Res.string.chat_cd_selected_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
            val annotation = piece.annotation
            if (annotation != null) {
                Icon(
                    when (annotation) {
                        ImageAnnotationKind.MARKUP -> Icons.Rounded.Draw
                        ImageAnnotationKind.MASK -> Icons.Rounded.Brush
                        ImageAnnotationKind.SKETCH -> Icons.Rounded.Gesture
                    },
                    contentDescription = stringResource(annotation.composerLabel()),
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 4.dp)
                        .size(20.dp).background(scheme.secondaryContainer, CircleShape).padding(3.dp)
                        .testTag(UiTags.chatImageAnnotationBadge(piece.index)),
                )
            }
        }
        is ComposerPiece.Document -> {
            val document = piece.value
            val visual = draftDocumentIconVisual(document, document.id in flags, scheme, MaterialTheme.infinityDomainColors)
            val workspace = !piece.inline
            Box(
                Modifier.size(size).background(visual.container, CircleShape)
                    .then(if (workspace) Modifier.testTag(UiTags.chatDocumentWorkspaceBadge(document.id)) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    visual.icon,
                    contentDescription = formatCompactAttachmentSize(document.sizeBytes),
                    modifier = Modifier.size(22.dp),
                    tint = visual.tint,
                )
            }
        }
    }
}

private data class DraftDocumentIconVisual(
    val icon: ImageVector,
    val container: Color,
    val tint: Color,
)

private fun draftDocumentIconVisual(
    document: MessageDocumentAttachment,
    flagged: Boolean,
    scheme: ColorScheme,
    domainColors: com.promenar.infinity.ui.theme.InfinityDomainColors,
): DraftDocumentIconVisual {
    if (flagged) {
        return DraftDocumentIconVisual(Icons.Rounded.Warning, domainColors.warningContainer, domainColors.warning)
    }
    val mime = document.mimeType.lowercase()
    val ext = document.name.substringAfterLast('.', "").lowercase()
    return when {
        mime.startsWith("video/") || ext in setOf("mp4", "mov", "mkv", "webm", "avi") ->
            DraftDocumentIconVisual(Icons.Rounded.Movie, scheme.errorContainer.copy(alpha = 0.72f), scheme.error)
        mime.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "flac", "ogg", "aac") ->
            DraftDocumentIconVisual(Icons.Rounded.AudioFile, domainColors.infoContainer, domainColors.info)
        mime == "application/pdf" || ext == "pdf" ->
            DraftDocumentIconVisual(Icons.Rounded.PictureAsPdf, domainColors.warningContainer, domainColors.warning)
        ext in setOf("zip", "tar", "gz", "tgz", "7z", "rar", "bz2", "xz") || mime.contains("zip") || mime.contains("archive") ->
            DraftDocumentIconVisual(Icons.Rounded.FolderZip, domainColors.warningContainer, domainColors.warning)
        mime.startsWith("text/") || mime in setOf("application/json", "application/xml", "application/yaml") ||
            ext in setOf("md", "markdown", "txt", "json", "yaml", "yml", "xml", "csv", "kt", "java", "py", "ts", "js", "doc", "docx", "xls", "xlsx", "ppt", "pptx") ->
            DraftDocumentIconVisual(Icons.Rounded.Description, scheme.primary.copy(alpha = 0.14f), scheme.primary)
        document.workspaceReference != null ->
            DraftDocumentIconVisual(Icons.Rounded.InsertDriveFile, scheme.primary.copy(alpha = 0.14f), scheme.primary)
        else ->
            DraftDocumentIconVisual(Icons.Rounded.Description, scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
    }
}

private fun formatCompactAttachmentSize(bytes: Long): String {
    if (bytes < 1024L) return "${bytes.coerceAtLeast(0L)} B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, if (kb < 10.0) "%.1f KB" else "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(java.util.Locale.US, if (mb < 10.0) "%.1f MB" else "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(java.util.Locale.US, "%.2f GB", gb)
}

/** 附件超限提示：采用「光学左渐隐雾带」警示语义，提供“存入工作区 / 换模型”紧凑出路。 */
@Composable
private fun DraftBudgetNoticeBar(
    notice: DraftBudgetNotice,
    flashes: Int,
    onSaveDocument: (suspend (String) -> com.promenar.infinity.data.document.DocumentWorkspaceSaveResult)?,
    onSwitchModel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domainColors = MaterialTheme.infinityDomainColors
    val dark = domainColors.isDark
    val accent = domainColors.warning
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saveFailure by remember { mutableStateOf<com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure?>(null) }
    // 发送被拦下时柔和增强左光带与微染雾带一次，提醒出路就在这里。
    val flash = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(flashes) {
        if (flashes > 0) {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(600))
        }
    }
    val estimated = ChatViewModel.formatTokenCount(notice.estimatedTokens)
    val budget = notice.budgetTokens?.let { ChatViewModel.formatTokenCount(it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) }.orEmpty()
    val message = when (notice.kind) {
        DraftBudgetNoticeKind.EXCEEDED -> stringResource(Res.string.chat_draft_budget_exceeded, estimated, budget)
        DraftBudgetNoticeKind.COMBINED -> stringResource(Res.string.chat_draft_budget_combined, estimated, budget)
        DraftBudgetNoticeKind.COMPACTABLE -> stringResource(Res.string.chat_draft_budget_compactable, estimated, budget)
        DraftBudgetNoticeKind.UNKNOWN_WINDOW -> stringResource(Res.string.chat_draft_budget_unknown_window)
    }
    val saveLabel = stringResource(Res.string.chat_draft_budget_save)
    val switchModelLabel = stringResource(Res.string.chat_draft_budget_switch_model)
    val onTriggerSave: (() -> Unit)? = if (onSaveDocument != null) {
        {
            if (!saving) {
                saving = true
                saveFailure = null
                scope.launch {
                    try {
                        for (id in notice.flaggedDocumentIds) {
                            val result = onSaveDocument(id)
                            if (result is com.promenar.infinity.data.document.DocumentWorkspaceSaveResult.Failure) {
                                saveFailure = result.reason
                                break
                            }
                        }
                    } finally {
                        saving = false
                    }
                }
            }
        }
    } else {
        null
    }

    InfinityOpticalVeilContainer(
        accent = accent,
        intensityBoost = flash.value,
        modifier = Modifier
            .padding(bottom = 8.dp)
            .testTag(UiTags.CHAT_DRAFT_BUDGET_NOTICE)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = if (notice.kind == DraftBudgetNoticeKind.UNKNOWN_WINDOW) {
                    Icons.AutoMirrored.Rounded.HelpOutline
                } else {
                    Icons.Rounded.WarningAmber
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Text(
                text = message.keepCjkTailTogether(),
                style = InfinityTypography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        val activeSaveFailure = saveFailure
        if (activeSaveFailure != null) {
            Text(
                text = stringResource(draftDocumentSaveFailureText(activeSaveFailure)),
                style = MaterialTheme.typography.bodySmall,
                color = if (dark) domainColors.ragError else scheme.error,
                modifier = Modifier
                    .padding(start = 22.dp)
                    .testTag(UiTags.CHAT_DRAFT_BUDGET_SAVE_ERROR),
            )
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            DraftBudgetActionButtons(
                saveLabel = saveLabel,
                switchModelLabel = switchModelLabel,
                saving = saving,
                onSave = onTriggerSave,
                onSwitchModel = onSwitchModel,
            )
        }
    }
}

@Composable
private fun DraftBudgetActionButtons(
    saveLabel: String,
    switchModelLabel: String,
    saving: Boolean,
    onSave: (() -> Unit)?,
    onSwitchModel: () -> Unit,
) {
    if (onSave != null) {
        DraftBudgetSaveStripButton(
            text = saveLabel,
            saving = saving,
            onClick = onSave,
            modifier = Modifier.testTag(UiTags.CHAT_DRAFT_BUDGET_SAVE),
        )
    }
    InfinityStripActionButton(
        text = switchModelLabel,
        onClick = onSwitchModel,
        tone = if (onSave == null) InfinityStripActionTone.Primary else InfinityStripActionTone.Secondary,
        modifier = Modifier.testTag(UiTags.CHAT_DRAFT_BUDGET_SWITCH_MODEL),
    )
}

/** 与 [InfinityStripActionButton] 完全同尺寸的存入工作区按钮，保存中原地切换加载指示器避免布局跳动。 */
@Composable
private fun DraftBudgetSaveStripButton(
    text: String,
    saving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!saving) {
        InfinityStripActionButton(
            text = text,
            onClick = onClick,
            tone = InfinityStripActionTone.Primary,
            modifier = modifier,
        )
        return
    }
    val accent = MaterialTheme.infinityDomainColors.warning
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = RoundedCornerShape(6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 26.dp)
                .clip(shape)
                .background(accent.copy(alpha = if (dark) 0.10f else 0.08f))
                .border(0.5.dp, accent.copy(alpha = if (dark) 0.16f else 0.14f), shape)
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InfinityCircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 1.8.dp,
                color = accent.copy(alpha = 0.72f),
            )
            Text(
                text = text,
                style = InfinityTypography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = accent.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun draftDocumentSaveFailureText(failure: com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure): StringResource = when (failure) {
    com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure.WorkspaceUnavailable -> Res.string.chat_draft_save_failed_unavailable
    com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure.ReadOnly -> Res.string.chat_draft_save_failed_read_only
    com.promenar.infinity.data.document.DocumentWorkspaceSaveFailure.NameConflict -> Res.string.chat_draft_save_failed_conflict
    else -> Res.string.chat_draft_save_failed
}

@Composable
fun ChatInputBar(
    text: String,
    placeholder: String = "",
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    status: GenerationStatus = GenerationStatus.IDLE,
    isGenerating: Boolean = status == GenerationStatus.UPLOADING ||
        status == GenerationStatus.THINKING || status == GenerationStatus.RECEIVING,
    onStop: () -> Unit = {},
    /** 生成中把草稿排到队首，当前步骤结束后发出（长按菜单）。 */
    onSendSteering: () -> Unit = {},
    /** 停止本轮并立即发出草稿（长按菜单）。 */
    onStopAndSend: () -> Unit = {},
    /** 有待回答的提问：输入栏写的是其他回答，浮岛描边转为琥珀色。 */
    answeringQuestion: Boolean = false,
    onDismissError: () -> Unit = {},
    isModelSelected: Boolean = true,
    onModelHint: () -> Unit = {},
    hasImages: Boolean = false,
    hasDocuments: Boolean = false,
    /** 至少一张引用卡写了批注；未写批注的引用不让发送键可用。 */
    hasAnnotatedQuotes: Boolean = false,
    isImportingDocument: Boolean = false,
    attachmentMenuExpanded: Boolean = false,
    onAttachmentMenuExpandedChange: (Boolean) -> Unit = {},
    onAttachmentAnchorBoundsChange: (Rect) -> Unit = {},
    modelName: String = "",
    modelId: String? = null,
    tokenState: ChatViewModel.TokenIndicatorState = ChatViewModel.TokenIndicatorState(),
    isCompressing: Boolean = false,
    onModelClick: () -> Unit = {},
    onManualSummary: () -> Unit = {},
    reasoningControl: ChatReasoningControl? = null,
    onReasoningChange: (com.promenar.infinity.data.model.params.ReasoningEffort?) -> Unit = {},
    /** 工具行上的执行模式盾牌；会话关闭工具时为 null，不显示。 */
    executionMode: com.promenar.infinity.ui.common.ExecutionMode? = null,
    onExecutionModeChange: (com.promenar.infinity.ui.common.ExecutionMode) -> Unit = {},
    timedGrants: List<TimedGrantDisplay> = emptyList(),
    onRevokeTimedGrants: () -> Unit = {},
    /** 待批准的数量；大于 0 时盾牌填色慢闪并显示数量，点按跳到 [onJumpToApproval]。 */
    pendingApprovals: Int = 0,
    onJumpToApproval: () -> Unit = {},
    attachmentContent: @Composable () -> Unit = {},
    /** 运行坞是否出现；出现时 [runDock] 作为浮岛顶层，与输入区共用底色、圆角与光效边框。 */
    runDockVisible: Boolean = false,
    /** 当前会话标识；用于识别进页首帧稳态与会话内实时状态切换，避免打开历史会话时运行坞播放“从 0 顶起”动画。 */
    runDockSessionKey: Any? = null,
    runDock: @Composable () -> Unit = {},
    /** 运行坞与输入区之间的内容（排队托盘、斜杠命令候选），与输入区共用底色和圆角。 */
    topContent: @Composable ColumnScope.() -> Unit = {},
    /** 桌面端剪贴板粘贴图片时的回调；Android 保持 null。 */
    onPasteImages: ((List<PlatformChatUri>) -> Unit)? = null,
) {
    val haptics = LocalInfinityHaptics.current
    val shownPlaceholder = when {
        answeringQuestion -> stringResource(Res.string.ask_card_input_placeholder)
        isGenerating -> stringResource(Res.string.chat_input_placeholder_generating)
        else -> placeholder
    }
    val effectiveStatus = if (isGenerating || status == GenerationStatus.ERROR) {
        status
    } else {
        GenerationStatus.IDLE
    }
    val attachmentIconRotation by animateFloatAsState(
        targetValue = if (attachmentMenuExpanded) 45f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "attachment_menu_rotation",
    )
    val attachmentStateDescription = stringResource(
        if (attachmentMenuExpanded) Res.string.common_state_expanded else Res.string.common_state_collapsed,
    )
    val attachmentContentDescription = stringResource(
        if (attachmentMenuExpanded) Res.string.common_dismiss else Res.string.chat_cd_add_attachment,
    )
    // 生成中写好了下一条：主按钮变为排队发送，外圈转动表示本轮仍在进行；长按展开插队、停止并发送与只停止。
    val hasDraft = text.isNotBlank() || hasImages || hasDocuments || hasAnnotatedQuotes
    val queueing = isGenerating && hasDraft && status in QueueableStatuses
    CompositionLocalProvider(LocalComposerIslandStyle provides TideComposerStyle) {
        ChatComposerIslandShell(
            text = text,
            placeholder = shownPlaceholder,
            onTextChange = onTextChange,
            canSubmit = hasDraft && !isImportingDocument,
            onSubmit = { if (isModelSelected) onSend() else onModelHint() },
            onDismissKey = {
                when {
                    attachmentMenuExpanded -> onAttachmentMenuExpandedChange(false)
                    status == GenerationStatus.ERROR -> onDismissError()
                }
            },
            isGenerating = isGenerating,
            isError = status == GenerationStatus.ERROR,
            borderOverride = if (answeringQuestion) BorderStroke(1.5.dp, MaterialTheme.infinityDomainColors.warning) else null,
            runDockVisible = runDockVisible,
            runDockSessionKey = runDockSessionKey,
            runDock = runDock,
            topContent = topContent,
            attachmentContent = attachmentContent,
            surfaceTestTag = UiTags.CHAT_INPUT_BAR_SURFACE,
            inputTestTag = UiTags.CHAT_INPUT,
            toolbarTestTag = "chat_composer_toolbar",
            onPasteImages = onPasteImages,
            actionRail = {
                TideActionRail(
                    active = isGenerating,
                    attachment = {
                        ChatCompactIconButton(
                            onClick = {
                                if (!attachmentMenuExpanded) haptics.perform(InfinityHapticEvent.SELECTION)
                                onAttachmentMenuExpandedChange(!attachmentMenuExpanded)
                            },
                            modifier = Modifier
                                .onPlaced { onAttachmentAnchorBoundsChange(it.boundsInRoot()) }
                                .semantics {
                                    stateDescription = attachmentStateDescription
                                    contentDescription = attachmentContentDescription
                                }
                                .testTag(UiTags.CHAT_ADD_ATTACHMENT),
                            enabled = !isImportingDocument,
                        ) {
                            if (isImportingDocument) InfinityCircularProgressIndicator(Modifier.size(20.dp).testTag(UiTags.CHAT_DOCUMENT_IMPORTING), strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.Add, contentDescription = null,
                                tint = if (hasImages || hasDocuments) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(ComposerAddIconSize).rotate(attachmentIconRotation))
                        }
                    },
                    generation = {
                        GenerationStatusButton(
                            status = if (queueing) GenerationStatus.IDLE else effectiveStatus,
                            onSend = { if (isModelSelected) onSend() else onModelHint() },
                            onStop = onStop,
                            onDismissError = onDismissError,
                            enabled = hasDraft && !isImportingDocument,
                            isModelSelected = isModelSelected,
                            idleDescription = if (answeringQuestion) stringResource(Res.string.ask_card_send_other_cd) else null,
                            queueActions = if (queueing && isModelSelected) {
                                QueueSendActions(onQueue = onSend, onSteer = onSendSteering, onStopAndSend = onStopAndSend, onStop = onStop)
                            } else {
                                null
                            },
                        )
                    },
                )
            },
        ) { material ->
            BoxWithConstraints(Modifier.weight(1f)) {
                // 空间不足时推理强度胶囊只留灯泡，模型名优先显示。
                val compactReasoning = maxWidth < ReasoningChipCompactBelow
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChatModelSelector(modelName, modelId, onModelClick, material.chip, Modifier.weight(1f, fill = false).widthIn(max = 216.dp))
                    if (reasoningControl != null) {
                        ChatReasoningChip(
                            reasoningControl, onReasoningChange, material.chip,
                            Modifier.padding(start = ComposerChipSpacing), compact = compactReasoning,
                        )
                    }
                }
            }
            if (executionMode != null) {
                ExecutionModeButton(
                    executionMode,
                    onExecutionModeChange,
                    timedGrants = timedGrants,
                    onRevokeTimedGrants = onRevokeTimedGrants,
                    pendingApprovals = pendingApprovals,
                    onJumpToApproval = onJumpToApproval,
                )
            }
            TokenIndicator(state = tokenState, onManualSummary = onManualSummary, isCompressing = isCompressing)
        }
    }
}

/** 排队时主按钮的四种发送方式；轻点即 [onQueue]，其余在长按菜单与无障碍操作里。 */
internal class QueueSendActions(
    val onQueue: () -> Unit,
    val onSteer: () -> Unit,
    val onStopAndSend: () -> Unit,
    val onStop: () -> Unit,
)

private val ReasoningChipCompactBelow = 200.dp

private val ComposerAddIconSize = 22.dp

/** 延续原有输入正文和占位文字的光学留白。 */
internal val ComposerTextInset = ComposerToolbarInset + (ChatCompactIconSize - ComposerAddIconSize) / 2 + ComposerAddIconSize * (5f / 24f)

/** 工具行模型胶囊与推理档位胶囊的间距。 */
private val ComposerChipSpacing = 6.dp
private val QueueableStatuses = setOf(GenerationStatus.UPLOADING, GenerationStatus.THINKING, GenerationStatus.RECEIVING)

@Composable
internal fun GenerationStatusButton(
    status: GenerationStatus,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onDismissError: () -> Unit,
    enabled: Boolean,
    isModelSelected: Boolean = true,
    /** 生成中已有草稿时的排队操作；非空时按钮外圈转动，长按弹出发送方式菜单。 */
    queueActions: QueueSendActions? = null,
    /** 空闲时发送键的读屏描述；为 null 时为普通“发送”。 */
    idleDescription: String? = null,
) {
    val active = status == GenerationStatus.UPLOADING || status == GenerationStatus.THINKING || status == GenerationStatus.RECEIVING
    val canSend = enabled && isModelSelected
    val visualVariant = if (status == GenerationStatus.ERROR) {
        com.promenar.infinity.ui.common.InfinityButtonVariant.Destructive
    } else {
        com.promenar.infinity.ui.common.InfinityButtonVariant.Primary
    }
    val visualEnabled = status == GenerationStatus.ERROR || active || canSend
    val targetSpec = com.promenar.infinity.ui.common.resolveInfinityButtonSpec(
        variant = visualVariant,
        enabled = visualEnabled,
    )
    val colorSpec = tween<Color>(InfinityMotion.DurationMedium, easing = InfinityMotion.Standard)
    val fill by animateColorAsState(targetValue = targetSpec.fill, animationSpec = colorSpec, label = "chat_send_fill")
    val borderColor by animateColorAsState(targetValue = targetSpec.borderColor, animationSpec = colorSpec, label = "chat_send_border")
    val contentColor by animateColorAsState(targetValue = targetSpec.content, animationSpec = colorSpec, label = "chat_send_content")
    val statusDescription = stringResource(
        when (status) {
            GenerationStatus.IDLE -> Res.string.chat_status_ready
            GenerationStatus.UPLOADING -> Res.string.chat_status_uploading
            GenerationStatus.THINKING -> Res.string.chat_status_thinking
            GenerationStatus.RECEIVING -> Res.string.chat_status_receiving
            GenerationStatus.COMPLETED -> Res.string.chat_status_completed
            GenerationStatus.ERROR -> Res.string.chat_status_error
        }
    )
    val actionDescription = when (status) {
        GenerationStatus.IDLE -> when {
            queueActions != null -> stringResource(Res.string.chat_queue_send_cd)
            else -> idleDescription ?: stringResource(Res.string.chat_cd_send)
        }
        GenerationStatus.UPLOADING,
        GenerationStatus.THINKING,
        GenerationStatus.RECEIVING -> stringResource(Res.string.chat_cd_stop)
        GenerationStatus.COMPLETED,
        GenerationStatus.ERROR -> statusDescription
    }

    val haptics = com.promenar.infinity.ui.common.LocalInfinityHaptics.current
    var menuOpen by remember { mutableStateOf(false) }
    if (queueActions == null) menuOpen = false
    val queueLabels = if (queueActions != null) {
        listOf(
            stringResource(Res.string.chat_queue_menu_steer) to queueActions.onSteer,
            stringResource(Res.string.chat_queue_menu_now) to queueActions.onStopAndSend,
            stringResource(Res.string.chat_queue_menu_stop) to queueActions.onStop,
        )
    } else null
    val moreLabel = stringResource(Res.string.chat_queue_send_more)
    val ringTrack = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
    // 排队时外圈转动：本轮仍在进行，草稿会在它之后发出。
    AnimatedVisibility(
        visible = queueActions != null,
        enter = fadeIn(tween(InfinityMotion.DurationMedium)) + scaleIn(tween(InfinityMotion.DurationMedium), initialScale = 0.85f),
        exit = fadeOut(tween(InfinityMotion.DurationShort)),
    ) {
        InfinityCircularProgressIndicator(
            modifier = Modifier.requiredSize(46.dp).testTag(UiTags.CHAT_QUEUE_RING),
            color = MaterialTheme.colorScheme.primary,
            trackColor = ringTrack,
            strokeWidth = 2.dp,
        )
    }
    val sendShape = LocalComposerIslandStyle.current.sendShape
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(sendShape)
            .background(fill)
            .then(
                if (targetSpec.borderWidth > 0.dp && borderColor.alpha > 0f) {
                    Modifier.border(targetSpec.borderWidth, borderColor, sendShape)
                } else {
                    Modifier
                },
            )
            .infinityContextClickable(
                enabled = status == GenerationStatus.IDLE || status == GenerationStatus.RECEIVING ||
                    status == GenerationStatus.THINKING || status == GenerationStatus.UPLOADING ||
                    status == GenerationStatus.ERROR,
                role = Role.Button,
                onLongClickLabel = if (queueActions != null) moreLabel else null,
                onLongClick = if (queueActions != null) {
                    { menuOpen = true }
                } else {
                    null
                },
                onClick = {
            when (status) {
                GenerationStatus.IDLE -> {
                    if (canSend) haptics.perform(com.promenar.infinity.ui.common.InfinityHapticEvent.PRIMARY_ACTION)
                    onSend()
                }
                GenerationStatus.ERROR -> {
                    haptics.perform(com.promenar.infinity.ui.common.InfinityHapticEvent.TAP)
                    onDismissError()
                }
                GenerationStatus.COMPLETED -> Unit
                else -> {
                    haptics.perform(com.promenar.infinity.ui.common.InfinityHapticEvent.SELECTION)
                    onStop()
                }
            }
                },
            )
            .semantics {
                contentDescription = actionDescription
                stateDescription = statusDescription
                liveRegion = if (status == GenerationStatus.ERROR) {
                    LiveRegionMode.Assertive
                } else {
                    LiveRegionMode.Polite
                }
                // 读屏用户不必长按：菜单里的三种方式直接作为自定义操作提供。
                queueLabels?.let { actions ->
                    customActions = actions.map { (label, run) -> CustomAccessibilityAction(label) { run(); true } }
                }
            }
            .testTag(UiTags.CHAT_GENERATION_ACTION),
        contentAlignment = Alignment.Center,
    ) {
        // 发送、停止与错误三种图标之间缩放交叉切换；读屏描述挂在按钮上，不随图标动画重复播报。
        AnimatedContent(
            targetState = when {
                active -> 1
                status == GenerationStatus.ERROR -> 2
                else -> 0
            },
            transitionSpec = {
                ContentTransform(
                    targetContentEnter = scaleIn(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate), initialScale = 0.6f) +
                        fadeIn(tween(InfinityMotion.DurationShort)),
                    initialContentExit = scaleOut(tween(InfinityMotion.DurationShort), targetScale = 0.6f) +
                        fadeOut(tween(InfinityMotion.DurationFadeOut)),
                )
            },
            contentAlignment = Alignment.Center,
            label = "chat_send_icon",
        ) { kind ->
            when (kind) {
                1 -> Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(contentColor))
                else -> Icon(
                    imageVector = if (kind == 2) Icons.Rounded.ErrorOutline else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
    if (queueActions != null) {
        val actions = queueActions
        InfinityDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, minWidth = 220.dp) {
            QueueMenuItem(Res.string.chat_queue_menu_queue, UiTags.CHAT_QUEUE_MENU_QUEUE, { menuOpen = false; actions.onQueue() }) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            QueueMenuItem(Res.string.chat_queue_menu_steer, UiTags.CHAT_QUEUE_MENU_STEER, { menuOpen = false; actions.onSteer() }) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            QueueMenuItem(Res.string.chat_queue_menu_now, UiTags.CHAT_QUEUE_MENU_NOW, { menuOpen = false; actions.onStopAndSend() }) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            InfinityMenuDivider()
            QueueMenuItem(Res.string.chat_queue_menu_stop, UiTags.CHAT_GENERATION_STOP, { menuOpen = false; actions.onStop() }, destructive = true) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.error))
            }
        }
    }
    }
}

@Composable
private fun QueueMenuItem(
    label: StringResource,
    tag: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    icon: @Composable () -> Unit,
) {
    InfinityMenuItem(
        text = { Text(stringResource(label)) },
        onClick = onClick,
        leadingIcon = { Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() } },
        destructive = destructive,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
fun ChatSkeleton(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "skeleton")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Column(
        modifier = modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Mock User Message
        Column(modifier = Modifier.align(Alignment.End), horizontalAlignment = Alignment.End) {
            Box(
                modifier = Modifier
                    .size(width = 160.dp, height = 48.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha))
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha * 0.5f))
            )
        }

        // Mock AI Message 1
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
            )
        }

        // Mock AI Message 2 (Thinking + Content)
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(width = 100.dp, height = 32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha * 0.2f))
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
            )
        }
    }
}

/** 助手组后紧跟错误组时，本组是被错误截断的半轮回复。 */
internal fun groupInterruptedByError(groups: List<PipelineGroup>, index: Int): Boolean {
    val group = groups.getOrNull(index) ?: return false
    if (group.isUser || group.isNotice) return false
    val next = groups.getOrNull(index + 1) ?: return false
    if (next.isUser || next.isNotice) return false
    return next.messages.firstOrNull()?.let { it.isError || it.errorMessage != null } == true
}

/** 审批请求指向本组的助手消息时视为待审批；旧请求缺少消息 ID 时只作用于最后一组。 */
internal fun groupHasPendingApproval(
    group: PipelineGroup,
    request: com.promenar.infinity.data.model.ApprovalRequest?,
    isLastGroup: Boolean,
): Boolean {
    if (request == null || group.isUser || group.isNotice) return false
    val targetId = request.assistantMessageId ?: return isLastGroup
    return group.messages.any { it.id == targetId }
}

/** 触摸锁定遮罩：运行坞的当前动作、计划进度与秒级用时；用时在这里逐秒刷新，只重组遮罩本身。 */
@Composable
private fun TouchLockDialogWithClock(
    dock: com.promenar.infinity.ui.chat.components.RunDockUiState?,
    isGenerating: Boolean,
    pendingApprovals: Int,
    startedAt: Long?,
    unlock: com.promenar.infinity.ui.theme.TouchLockUnlock,
    onUnlock: () -> Unit,
) {
    val elapsedSeconds by com.promenar.infinity.ui.chat.components.rememberRunElapsedSeconds(startedAt)
    val dockMeta = if (dock != null) com.promenar.infinity.ui.chat.components.runDockMetaText(dock, elapsedSeconds) else ""
    TouchLockDialog(
        state = TouchLockUiState(
            phase = touchLockPhase(isGenerating, pendingApprovals),
            label = touchLockStepTitle(dock?.label).orEmpty(),
            meta = dockMeta,
            progress = dock?.progress,
        ),
        unlock = unlock,
        onUnlock = onUnlock,
    )
}

@Composable
internal expect fun BoxScope.PlatformTailnetConnectOverlaySlot(
    wait: com.promenar.infinity.data.generation.TailnetWaitState?,
    onCancel: () -> Unit,
    bottomInset: androidx.compose.ui.unit.Dp,
)

@Composable
internal expect fun rememberCanScheduleExact(): Boolean

@Composable
internal expect fun rememberChatPlatformToastFallback(): (String) -> Unit

internal expect fun PlatformChatUri.toImageModel(): Any

internal expect fun readPlatformClipboardImages(): List<PlatformChatUri>

@Composable
internal expect fun PlatformChatPetOverlay(
    islandBounds: androidx.compose.ui.geometry.Rect,
    phase: com.promenar.infinity.domain.generation.GenerationPhase?,
    awaitingApproval: Boolean,
    awaitingAnswer: Boolean,
    contentLength: Int,
    reasoningLength: Int,
    modelId: String?,
    toolName: String?,
    sessionId: String?,
    emptySession: Boolean,
    sessionTitle: String?,
    modelName: String?,
    outputChars: Int,
    startedAt: Long?,
    question: String?,
)

/** 当前持有内联输入焦点的尾部交互卡类型，便于软键盘抬升时锚定对应卡片。 */
internal enum class ChatInlineInputTarget {
    QUESTION,
    SECRET_INPUT,
}

/** 聊天尾部待响应卡片按 `LazyColumn` 实际顺序计算列表下标，避免前置卡片存在时审批定位偏移。 */
internal data class ChatTrailingItemIndices(
    val compression: Int,
    val question: Int,
    val secretInput: Int,
    val branchPlan: Int,
    val submission: Int,
    val approval: Int,
)

internal fun resolveChatTrailingItemIndices(
    pipelineGroupCount: Int,
    hasCompression: Boolean,
    hasQuestion: Boolean,
    hasSecretInput: Boolean,
    hasBranchPlan: Boolean,
    hasSubmission: Boolean = false,
    leadingItemCount: Int = 0,
): ChatTrailingItemIndices {
    val compression = leadingItemCount + pipelineGroupCount
    val question = compression + if (hasCompression) 1 else 0
    val secretInput = question + if (hasQuestion) 1 else 0
    val branchPlan = secretInput + if (hasSecretInput) 1 else 0
    val submission = branchPlan + if (hasBranchPlan) 1 else 0
    val approval = submission + if (hasSubmission) 1 else 0
    return ChatTrailingItemIndices(
        compression = compression,
        question = question,
        secretInput = secretInput,
        branchPlan = branchPlan,
        submission = submission,
        approval = approval,
    )
}

/**
 * 解析聊天列表自动跟随（含 IME 抬升与卡片展开）的尾部目标下标：
 * 若提问卡或保密输入卡的内联输入框正持有焦点，优先锚定该卡片；否则跟随最底端可见交互卡。
 */
internal fun resolveChatFollowTargetIndex(
    lastGroupListIndex: Int,
    indices: ChatTrailingItemIndices,
    hasCompression: Boolean,
    hasQuestion: Boolean,
    hasSecretInput: Boolean,
    hasBranchPlan: Boolean,
    hasSubmission: Boolean,
    hasApproval: Boolean,
    focusedInlineTarget: ChatInlineInputTarget? = null,
): Int = when {
    focusedInlineTarget == ChatInlineInputTarget.QUESTION && hasQuestion -> indices.question
    focusedInlineTarget == ChatInlineInputTarget.SECRET_INPUT && hasSecretInput -> indices.secretInput
    hasApproval -> indices.approval
    hasSubmission -> indices.submission
    hasBranchPlan -> indices.branchPlan
    hasSecretInput -> indices.secretInput
    hasQuestion -> indices.question
    hasCompression -> indices.compression
    else -> lastGroupListIndex
}

internal fun shouldRevealInlineInputOnImeChange(
    previousImeBottomPx: Int,
    currentImeBottomPx: Int,
    autoFollowEnabled: Boolean,
): Boolean = currentImeBottomPx > previousImeBottomPx && !autoFollowEnabled

/** 计算将目标项推入输入栏上方所需的滚动偏移；[preserveTop] 开启时保证卡片顶边不被推出视口顶部。 */
internal fun computeScrollIntoViewDelta(
    itemOffset: Int,
    itemSize: Int,
    viewportStart: Int,
    targetBottom: Int,
    preserveTop: Boolean,
): Int {
    val overflow = (itemOffset + itemSize) - targetBottom
    if (overflow <= 0) return 0
    if (!preserveTop) return overflow
    val maxTopShift = (itemOffset - viewportStart).coerceAtLeast(0)
    return minOf(overflow, maxTopShift)
}

/**
 * 运行坞进页初态对齐策略：
 * - 首帧即可见（如命中进程级运行坞缓存）：直接保持已展开稳态，不播放从 0 顶起动画；
 * - 冷启进入会话最初 [initialSnapWindowMs]（默认 450ms）内、非生成中且首次由隐藏变为可见：
 *   递增 [snapGeneration] 瞬时对齐展开初态，避免异步回源后慢弹簧顶起列表；
 * - 会话停留期间的任何实时状态变化（开始生成、审批、任务推进、收起再展开）：
 *   维持当前 [snapGeneration]，完整保留原有进出过渡动效。
 */
internal class RunDockEntryTransitionPolicy(
    private val enteredAtMs: Long,
    initiallyVisible: Boolean,
    private val initialSnapWindowMs: Long = RUN_DOCK_INITIAL_SNAP_WINDOW_MS,
) {
    var hasSettledInitialAppearance: Boolean = initiallyVisible
        private set
    private var lastVisible: Boolean = initiallyVisible
    var snapGeneration: Int = 0
        private set

    fun shouldSnap(
        visible: Boolean,
        isGenerating: Boolean,
        nowMs: Long,
    ): Boolean = !lastVisible &&
        visible &&
        !hasSettledInitialAppearance &&
        !isGenerating &&
        (nowMs - enteredAtMs) in 0L..initialSnapWindowMs

    fun previewSnapGeneration(
        visible: Boolean,
        isGenerating: Boolean,
        nowMs: Long,
    ): Int = if (shouldSnap(visible, isGenerating, nowMs)) snapGeneration + 1 else snapGeneration

    fun commit(
        visible: Boolean,
        isGenerating: Boolean,
        nowMs: Long,
    ): Boolean {
        if (visible == lastVisible) return false
        val snapped = shouldSnap(visible, isGenerating, nowMs)
        lastVisible = visible
        if (visible) {
            hasSettledInitialAppearance = true
        }
        if (snapped) {
            snapGeneration++
        }
        return snapped
    }

    companion object {
        const val RUN_DOCK_INITIAL_SNAP_WINDOW_MS = 450L
    }
}
