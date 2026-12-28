package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.story.catalog.StoryCastProposalPayload
import com.promenar.infinity.data.story.catalog.StoryCastProposalStatus
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionPayload
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.orchestration.StoryLivePendingCommit
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.data.story.orchestration.StoryLiveSyncDraftSegment
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorLiveState
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.data.story.orchestration.StoryPresenceEvent
import com.promenar.infinity.data.story.orchestration.StorySyncActionChannel
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.ui.chat.AssistantActionRow
import com.promenar.infinity.resources.chat_action_cancel_read_aloud
import com.promenar.infinity.resources.chat_action_read_aloud
import com.promenar.infinity.resources.chat_action_stop_read_aloud
import com.promenar.infinity.ui.chat.MessageContextMenu
import com.promenar.infinity.ui.common.DesktopExtraContextAction
import com.promenar.infinity.ui.common.DesktopMessageContextMenuActions
import com.promenar.infinity.ui.common.desktopMessageContextMenu
import com.promenar.infinity.ui.chat.ReadAloudPhase
import com.promenar.infinity.ui.chat.UserMessageBubble
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.pressFeedback
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InlineEditorKeyAction
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.infinityImeSafeKeyEvent
import com.promenar.infinity.ui.common.infinityMenuTouch
import com.promenar.infinity.ui.common.rememberInfinityMenuTouch
import com.promenar.infinity.ui.common.resolveInlineEditorKeyAction
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_action_edit
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.theater_action_save
import com.promenar.infinity.resources.theater_badge_gm
import com.promenar.infinity.resources.theater_badge_only_visible
import com.promenar.infinity.resources.theater_badge_private_reply
import com.promenar.infinity.resources.theater_badge_private_to
import com.promenar.infinity.resources.theater_bookmarks_menu_save_action
import com.promenar.infinity.resources.theater_branch_counter
import com.promenar.infinity.resources.theater_branch_next_cd
import com.promenar.infinity.resources.theater_branch_prev_cd
import com.promenar.infinity.resources.theater_composer_mode_director_cue
import com.promenar.infinity.resources.theater_composer_mode_narrator
import com.promenar.infinity.resources.theater_stage_director_cue_tag
import com.promenar.infinity.resources.theater_dice_crit_failure
import com.promenar.infinity.resources.theater_dice_crit_success
import com.promenar.infinity.resources.theater_dice_failure
import com.promenar.infinity.resources.theater_dice_public_prefix
import com.promenar.infinity.resources.theater_dice_secret_prefix
import com.promenar.infinity.resources.theater_dice_success
import com.promenar.infinity.resources.theater_hidden_private_event
import com.promenar.infinity.resources.theater_hidden_secret_dice
import com.promenar.infinity.resources.theater_hidden_secret_dice_multi
import com.promenar.infinity.resources.theater_host_display_name
import com.promenar.infinity.resources.theater_live_actor_tool
import com.promenar.infinity.resources.theater_live_backstage_compacting
import com.promenar.infinity.resources.theater_live_backstage_planning
import com.promenar.infinity.resources.theater_live_backstage_settlement
import com.promenar.infinity.resources.theater_live_expanding_intent
import com.promenar.infinity.resources.theater_msg_edit_title
import com.promenar.infinity.resources.theater_narrator_display_name
import com.promenar.infinity.resources.theater_player_edit_hint_intent
import com.promenar.infinity.resources.theater_player_edit_hint_prose
import com.promenar.infinity.resources.theater_player_edit_mode_intent
import com.promenar.infinity.resources.theater_player_edit_mode_prose
import com.promenar.infinity.resources.theater_player_edit_submit_intent
import com.promenar.infinity.resources.theater_player_edit_submit_prose
import com.promenar.infinity.resources.theater_player_edit_title
import com.promenar.infinity.resources.theater_presence_event_absent
import com.promenar.infinity.resources.theater_presence_event_absent_note
import com.promenar.infinity.resources.theater_portrait_lightbox_cd
import com.promenar.infinity.resources.theater_presence_event_present
import com.promenar.infinity.resources.theater_private_settle_action
import com.promenar.infinity.resources.theater_room_empty_stage
import com.promenar.infinity.resources.theater_source_intent_label
import com.promenar.infinity.resources.theater_source_intent_toggle_cd
import com.promenar.infinity.resources.theater_state_filter_player
import com.promenar.infinity.resources.theater_studio_draw_action
import com.promenar.infinity.resources.theater_sync_turn_eyebrow
import org.jetbrains.compose.resources.stringResource

// 生成、待落盘与历史记录共用署名对比度及玩家气泡色，交接时不改变发言人的辨识色。
@Composable
internal fun stageSpeakerAccent(seed: String, avatarColor: String?, isGm: Boolean) = lerp(
    theaterActorAccent(seed, avatarColor, isGm),
    MaterialTheme.colorScheme.onSurface,
    if (MaterialTheme.infinityDomainColors.isDark) 0.07f else 0.46f,
)

@Composable
private fun stagePlayerTone() = MaterialTheme.colorScheme.run {
    if (background.luminance() < 0.5f) primaryContainer else lerp(surface, primary, 0.115f)
}

/** 静谧居中舞台空态：对齐 ChatScreen 留白呼吸感，不使用沉重边框卡片。 */
@Composable
internal fun TheaterStageEmptyPlaceholder(
    roomTitle: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.TheaterComedy,
            contentDescription = null,
            tint = scheme.onSurfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.size(32.dp),
        )
        Text(
            text = roomTitle,
            style = InfinityTypography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface.copy(alpha = 0.86f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(Res.string.theater_room_empty_stage),
            style = InfinityTypography.bodySmall,
            color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
        )
    }
}

/** 隐蔽私聊时间线分隔提示：1:1 对齐 ChatScreen 的 ContextCompactionTimelineDivider 极简中置细线语汇。 */
@Composable
internal fun TheaterStageHiddenPrivateRow(
    item: StoryTimelineItem.HiddenPrivateEvent,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val lineColor = scheme.outlineVariant.copy(alpha = 0.45f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (item.hiddenDiceCount > 0) {
            TheaterStageHiddenDiceLine(count = item.hiddenDiceCount)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = lineColor)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = domain.warning.copy(alpha = 0.85f),
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = stringResource(
                        Res.string.theater_hidden_private_event,
                        item.participantNames.joinToString("、"),
                    ),
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = lineColor)
        }
    }
}

/**
 * 剧场可见时间线消息：
 * - PLAYER：100% 复用 ChatScreen 的 UserMessageBubble（原位内联编辑、长按菜单、选字复制），私聊眉标采用极简无框排版。
 * - CHARACTER / GM（戏外主持人）：100% 开放式杂志排版（对齐 PipelineBubble），26dp 头像 + 名称 + 静默排版元信息，
 *   全消息区域支持长按呼出 MessageContextMenu 与原位内联编辑卡，底栏 1:1 复用 AssistantActionRow 并行内无缝融入 < 1 / 2 > 分支切换。
 * - NARRATOR：对齐 ThinkingTrace 的 2dp 细竖线舞台指示语汇，同样支持长按菜单与原位编辑。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TheaterStageVisibleRow(
    item: StoryTimelineItem.Visible,
    fontSize: Int,
    isDirectorView: Boolean,
    readAloudPhase: ReadAloudPhase,
    busy: Boolean,
    portraitMode: StoryPortraitDisplayMode,
    portraitAsset: StoryPortraitAsset?,
    compactScreen: Boolean,
    allowInlineAnimatedGif: Boolean,
    frostedReadable: Boolean,
    onOpenPortrait: (() -> Unit)?,
    onCopy: () -> Unit,
    onSelectText: () -> Unit,
    onReadAloud: () -> Unit,
    onReroll: () -> Unit,
    onRegeneratePlayer: () -> Unit,
    onEditPlayerSubmit: (String, Boolean) -> Unit,
    onEditSyncTurn: () -> Unit,
    onEditInlineSubmit: (String) -> Unit,
    onRequestDelete: () -> Unit,
    onSettleWorldEffects: () -> Unit,
    onSwitchBranch: (targetMessageId: String, direction: Int) -> Unit,
    onCreateBookmark: (() -> Unit)? = null,
    stageMediaItems: List<StoryStageMediaPayload> = emptyList(),
    mediaSuggestion: StoryMediaSuggestionPayload? = null,
    castProposals: List<StoryCastProposalPayload> = emptyList(),
    resolveStudioMediaFile: suspend (String, String) -> File? = { _, _ -> null },
    onRequestDrawMedia: (() -> Unit)? = null,
    onSelectStageMediaCandidate: (String) -> Unit = {},
    onOpenStudioSession: (String) -> Unit = {},
    onCancelStageMedia: (String) -> Unit = {},
    onSyncStageMedia: (String) -> Unit = {},
    onSetStageMediaAsScene: (StoryStageMediaPayload) -> Unit = {},
    onSaveStageMediaToLibrary: (StoryStageMediaPayload) -> Unit = {},
    onAnimateStageMedia: (StoryStageMediaPayload) -> Unit = {},
    onRegenerateStageMedia: (StoryStageMediaPayload) -> Unit = {},
    onExportToProduction: () -> Unit = {},
    onDeleteStageMedia: (String) -> Unit = {},
    onOpenStageImageLightbox: (StoryStageMediaPayload) -> Unit = {},
    onPlayStageVideo: (StoryStageMediaPayload, File) -> Unit = { _, _ -> },
    onEditSuggestion: (StoryMediaSuggestionPayload) -> Unit = {},
    onConfirmSuggestion: (StoryMediaSuggestionPayload) -> Unit = {},
    onDismissSuggestion: (StoryMediaSuggestionPayload) -> Unit = {},
    onConfirmCastProposalDirect: (StoryCastProposalPayload) -> Unit = {},
    onTweakCastProposal: (StoryCastProposalPayload) -> Unit = {},
    onInspectCastProposalCard: (StoryCastProposalPayload) -> Unit = {},
    onMarkCastProposalAbsentInstead: (StoryCastProposalPayload) -> Unit = {},
    onReviewCastProposalDiff: (StoryCastProposalPayload) -> Unit = {},
    onDismissCastProposal: (StoryCastProposalPayload) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val wallpaper = LocalChatWallpaperConfig.current
    val darkSurface = scheme.background.luminance() < 0.5f
    val palette = rememberTheaterObsidianPalette()
    val timestampText = remember(item.createdAt) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.createdAt))
    }
    val branchIds = remember(item.messageId, item.orderedBranchMessageIds, item.siblingMessageIds) {
        item.orderedBranchMessageIds.ifEmpty { listOf(item.messageId) + item.siblingMessageIds }
    }
    val totalBranches = maxOf(item.branchCount, branchIds.size)
    val bookmarkMenuBlock: (@Composable (dismiss: () -> Unit) -> Unit)? =
        if (onCreateBookmark != null && !busy) {
            { dismiss ->
                InfinityMenuItem(
                    text = { Text(stringResource(Res.string.theater_bookmarks_menu_save_action)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        dismiss()
                        onCreateBookmark()
                    },
                )
            }
        } else {
            null
        }
    val settleMenuBlock: (@Composable (dismiss: () -> Unit) -> Unit)? =
        if (item.canSettleWorldEffects && !busy) {
            { dismiss ->
                InfinityMenuItem(
                    text = { Text(stringResource(Res.string.theater_private_settle_action)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        dismiss()
                        onSettleWorldEffects()
                    },
                )
            }
        } else {
            null
        }
    val bookmarkSaveLabel = stringResource(Res.string.theater_bookmarks_menu_save_action)
    val settleWorldLabel = stringResource(Res.string.theater_private_settle_action)
    val drawMediaLabel = stringResource(Res.string.theater_studio_draw_action)
    val drawMediaMenuBlock: (@Composable (dismiss: () -> Unit) -> Unit)? =
        if (onRequestDrawMedia != null) {
            { dismiss ->
                InfinityMenuItem(
                    text = { Text(drawMediaLabel) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        dismiss()
                        onRequestDrawMedia()
                    },
                )
            }
        } else null
    val readAloudActionLabel = stringResource(
        when (readAloudPhase) {
            ReadAloudPhase.IDLE -> Res.string.chat_action_read_aloud
            ReadAloudPhase.LOADING -> Res.string.chat_action_cancel_read_aloud
            ReadAloudPhase.PLAYING -> Res.string.chat_action_stop_read_aloud
        },
    )
    val desktopBookmarkExtra = buildList {
        if (onRequestDrawMedia != null) {
            add(
                DesktopExtraContextAction(
                    id = "theater_draw_media",
                    label = drawMediaLabel,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onRequestDrawMedia,
                ),
            )
        }
        if (onCreateBookmark != null && !busy) {
            add(
                DesktopExtraContextAction(
                    id = "theater_bookmark",
                    label = bookmarkSaveLabel,
                    icon = Icons.Rounded.BookmarkAdd,
                    onClick = onCreateBookmark,
                ),
            )
        }
    }
    val desktopActorExtras = buildList {
        addAll(desktopBookmarkExtra)
        if (item.canSettleWorldEffects && !busy) {
            add(
                DesktopExtraContextAction(
                    id = "theater_settle_world_effects",
                    label = settleWorldLabel,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onSettleWorldEffects,
                ),
            )
        }
    }
    val narratorExtraMenu: (@Composable (dismiss: () -> Unit) -> Unit)? =
        if (drawMediaMenuBlock != null || bookmarkMenuBlock != null) {
            { dismiss ->
                drawMediaMenuBlock?.invoke(dismiss)
                bookmarkMenuBlock?.invoke(dismiss)
            }
        } else null
    val actorExtraMenu: (@Composable (dismiss: () -> Unit) -> Unit)? =
        if (drawMediaMenuBlock != null || bookmarkMenuBlock != null || settleMenuBlock != null) {
            { dismiss ->
                drawMediaMenuBlock?.invoke(dismiss)
                bookmarkMenuBlock?.invoke(dismiss)
                settleMenuBlock?.invoke(dismiss)
            }
        } else {
            null
        }
    val pendingCastProposals = remember(castProposals) {
        castProposals.filter { it.status == StoryCastProposalStatus.PENDING }
    }
    val stageMediaAndSuggestionBlock: @Composable () -> Unit = {
        if (stageMediaItems.isNotEmpty()) {
            TheaterTurnStageMediaBlock(
                items = stageMediaItems,
                resolveFile = resolveStudioMediaFile,
                onSelectCandidate = onSelectStageMediaCandidate,
                onOpenStudio = onOpenStudioSession,
                onCancelTask = onCancelStageMedia,
                onSyncTask = onSyncStageMedia,
                onSetAsActiveScene = onSetStageMediaAsScene,
                onSaveToSceneLibrary = onSaveStageMediaToLibrary,
                onAnimateToVideo = onAnimateStageMedia,
                onRegenerate = onRegenerateStageMedia,
                onExportToProduction = onExportToProduction,
                onDeleteMedia = onDeleteStageMedia,
                onOpenImageLightbox = onOpenStageImageLightbox,
                onPlayVideo = onPlayStageVideo,
            )
        }
        if (mediaSuggestion != null && !mediaSuggestion.dismissed) {
            TheaterMediaSuggestionStrip(
                suggestion = mediaSuggestion,
                onEdit = { onEditSuggestion(mediaSuggestion) },
                onConfirmGenerate = { onConfirmSuggestion(mediaSuggestion) },
                onDismiss = { onDismissSuggestion(mediaSuggestion) },
            )
        }
        pendingCastProposals.forEach { proposal ->
            TheaterCastProposalStrip(
                proposal = proposal,
                busy = busy,
                onConfirmDirect = { onConfirmCastProposalDirect(proposal) },
                onTweakCreate = { onTweakCastProposal(proposal) },
                onInspectLibraryCard = { onInspectCastProposalCard(proposal) },
                onMarkAbsentInstead = { onMarkCastProposalAbsentInstead(proposal) },
                onReviewProfileDiff = { onReviewCastProposalDiff(proposal) },
                onDismiss = { onDismissCastProposal(proposal) },
            )
        }
    }

    if (item.syncGroupId != null && item.syncSegments.size >= 2) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TheaterSyncTurnAggregatedBubble(
                item = item,
                fontSize = fontSize,
                busy = busy,
                onCopy = onCopy,
                onSelectText = onSelectText,
                onEditSyncTurn = onEditSyncTurn,
                onRegenerateSyncTurn = onRegeneratePlayer,
                onRequestDelete = onRequestDelete,
                extraMenuItems = bookmarkMenuBlock,
            )
            if (totalBranches > 1) {
                TheaterInlineBranchStepper(
                    branchIds = branchIds,
                    currentIndex = item.branchIndex,
                    totalBranches = totalBranches,
                    busy = busy,
                    onSwitchBranch = onSwitchBranch,
                )
            }
        }
        return
    }

    when (item.authorKind) {
        "PLAYER" -> {
            val privateNames = item.privateAudienceNames?.filterNot { it == item.authorName }
            val syntheticMessage = remember(item.messageId, item.content, item.createdAt) {
                Message(
                    id = item.messageId,
                    role = MessageRole.USER,
                    content = item.content,
                    createdAt = item.createdAt,
                )
            }
            val sourceIntent = item.sourceIntent?.takeIf(String::isNotBlank)
            val hasSourceIntent = sourceIntent != null && item.syncGroupId == null
            var showSourceIntent by rememberSaveable(item.messageId) { mutableStateOf(false) }
            var isEditingIntentPlayer by rememberSaveable(item.messageId) { mutableStateOf(false) }
            val animationsEnabled = rememberAnimationsEnabled()
            val haptics = LocalInfinityHaptics.current
            LaunchedEffect(item.canEdit, busy, hasSourceIntent) {
                if (!item.canEdit || busy || !hasSourceIntent) isEditingIntentPlayer = false
            }

            AnimatedContent(
                targetState = isEditingIntentPlayer && hasSourceIntent && item.canEdit && !busy,
                transitionSpec = {
                    if (animationsEnabled) {
                        (fadeIn(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                            expandVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)))
                            .togetherWith(
                                fadeOut(tween(InfinityMotion.DurationShort)) +
                                    shrinkVertically(tween(InfinityMotion.DurationShort)),
                            )
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "theater_player_intent_edit",
                modifier = Modifier.fillMaxWidth(),
            ) { editingIntent ->
                if (editingIntent && sourceIntent != null) {
                    TheaterPlayerIntentEditorCard(
                        sourceIntent = sourceIntent,
                        currentProse = item.content,
                        fontSize = fontSize,
                        onCancel = { isEditingIntentPlayer = false },
                        onSubmit = { updatedText, expandAsIntent ->
                            isEditingIntentPlayer = false
                            onEditPlayerSubmit(updatedText, expandAsIntent)
                        },
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!privateNames.isNullOrEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(end = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_badge_private_to, privateNames.joinToString("、")),
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        val attachedIntentStrip: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? =
                            if (hasSourceIntent) {
                                {
                                    TheaterAttachedIntentStrip(
                                        choiceLabel = item.sourceChoiceLabel,
                                        sourceIntent = sourceIntent,
                                        expanded = showSourceIntent,
                                        animationsEnabled = animationsEnabled,
                                        darkSurface = darkSurface,
                                        onToggle = {
                                            haptics.perform(InfinityHapticEvent.SELECTION)
                                            showSourceIntent = !showSourceIntent
                                        },
                                    )
                                }
                            } else {
                                null
                            }
                        val combinedExtraMenu: (@Composable (dismiss: () -> Unit) -> Unit)? =
                            if ((hasSourceIntent && item.canEdit && !busy) || drawMediaMenuBlock != null || bookmarkMenuBlock != null || settleMenuBlock != null) {
                                { dismiss ->
                                    if (hasSourceIntent && item.canEdit && !busy) {
                                        InfinityMenuItem(
                                            text = { Text(stringResource(Res.string.chat_action_edit)) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                            onClick = {
                                                dismiss()
                                                isEditingIntentPlayer = true
                                            },
                                        )
                                    }
                                    drawMediaMenuBlock?.invoke(dismiss)
                                    bookmarkMenuBlock?.invoke(dismiss)
                                    settleMenuBlock?.invoke(dismiss)
                                }
                            } else null
                        MaterialTheme(colorScheme = scheme.copy(surfaceContainerHigh = stagePlayerTone())) {
                            UserMessageBubble(
                                message = syntheticMessage,
                                fontSize = fontSize,
                                onCopy = onCopy,
                                onRegenerate = if (item.canRegenerate && !busy) onRegeneratePlayer else null,
                                onEditSubmit = if (!hasSourceIntent && item.canEdit && !busy) { payload ->
                                    if (item.syncGroupId != null) onEditSyncTurn()
                                    else onEditPlayerSubmit(payload.content, false)
                                } else null,
                                onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                extraMenuItems = combinedExtraMenu,
                                topStrip = attachedIntentStrip,
                            )
                        }
                        if (totalBranches > 1) {
                            TheaterInlineBranchStepper(
                                branchIds = branchIds,
                                currentIndex = item.branchIndex,
                                totalBranches = totalBranches,
                                busy = busy,
                                onSwitchBranch = onSwitchBranch,
                            )
                        }
                        stageMediaAndSuggestionBlock()
                    }
                }
            }
        }

        "DIRECTOR" -> {
            var showDirectorMenu by remember(item.messageId) { mutableStateOf(false) }
            var isEditing by rememberSaveable(item.messageId) { mutableStateOf(false) }
            val menuTouch = rememberInfinityMenuTouch()
            LaunchedEffect(item.canEdit, busy) {
                if (!item.canEdit || busy) isEditing = false
            }

            AnimatedContent(
                targetState = isEditing && item.canEdit && !busy,
                transitionSpec = {
                    (fadeIn(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                        expandVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)))
                        .togetherWith(
                            fadeOut(tween(InfinityMotion.DurationShort)) +
                                shrinkVertically(tween(InfinityMotion.DurationShort)),
                        )
                },
                label = "theater_director_cue_edit",
                modifier = Modifier.fillMaxWidth(),
            ) { editing ->
                if (editing) {
                    TheaterInlineMessageEditorCard(
                        initialContent = item.content,
                        fontSize = fontSize,
                        onCancel = { isEditing = false },
                        onSave = { updated ->
                            isEditing = false
                            onEditPlayerSubmit(updated, false)
                        },
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .infinityMenuTouch(menuTouch)
                                    .combinedClickable(
                                        interactionSource = null,
                                        indication = null,
                                        onClick = {},
                                        onLongClick = { showDirectorMenu = true },
                                    ),
                                shape = InfinityShapeTokens.Medium,
                                color = scheme.tertiary.copy(alpha = if (darkSurface) 0.11f else 0.07f),
                                border = BorderStroke(
                                    0.75.dp,
                                    scheme.tertiary.copy(alpha = if (darkSurface) 0.30f else 0.24f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .fillMaxHeight()
                                            .background(scheme.tertiary),
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MovieFilter,
                                                contentDescription = null,
                                                tint = scheme.tertiary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = stringResource(Res.string.theater_composer_mode_director_cue),
                                                style = InfinityTypography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = scheme.tertiary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Text(
                                                text = InfinityMetaSeparator,
                                                style = InfinityTypography.labelSmall,
                                                color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Text(
                                                text = stringResource(Res.string.theater_stage_director_cue_tag),
                                                style = InfinityTypography.labelSmall,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        SelectionContainer(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .desktopMessageContextMenu(
                                                    DesktopMessageContextMenuActions(
                                                        onCopyFullText = onCopy,
                                                        onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                                        onRegenerate = if (item.canRegenerate && !busy) onRegeneratePlayer else null,
                                                        extraActions = desktopBookmarkExtra,
                                                        onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                                    ),
                                                ),
                                        ) {
                                            MarkdownText(
                                                markdown = item.content,
                                                fontSize = (fontSize - 1).coerceAtLeast(13),
                                                overrideColor = scheme.onSurface.copy(alpha = 0.92f),
                                                compactSpacing = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                            MessageContextMenu(
                                expanded = showDirectorMenu,
                                onDismiss = { showDirectorMenu = false },
                                touch = menuTouch,
                                onCopy = onCopy,
                                onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                                onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                onRegenerate = if (item.canRegenerate && !busy) onRegeneratePlayer else null,
                                onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                extraMenuItems = bookmarkMenuBlock,
                                timestamp = timestampText,
                            )
                        }
                        if (totalBranches > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TheaterInlineBranchStepper(
                                    branchIds = branchIds,
                                    currentIndex = item.branchIndex,
                                    totalBranches = totalBranches,
                                    busy = busy,
                                    onSwitchBranch = onSwitchBranch,
                                )
                            }
                        }
                        if (stageMediaItems.isNotEmpty() || (mediaSuggestion != null && !mediaSuggestion.dismissed) || pendingCastProposals.isNotEmpty()) {
                            stageMediaAndSuggestionBlock()
                        }
                    }
                }
            }
        }

        "NARRATOR" -> {
            var showNarratorMenu by remember(item.messageId) { mutableStateOf(false) }
            var isEditing by rememberSaveable(item.messageId) { mutableStateOf(false) }
            val menuTouch = rememberInfinityMenuTouch()
            LaunchedEffect(item.canEdit, busy) {
                if (!item.canEdit || busy) isEditing = false
            }

            AnimatedContent(
                targetState = isEditing && item.canEdit && !busy,
                transitionSpec = {
                    (fadeIn(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                        expandVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)))
                        .togetherWith(
                            fadeOut(tween(InfinityMotion.DurationShort)) +
                                shrinkVertically(tween(InfinityMotion.DurationShort)),
                        )
                },
                label = "theater_narrator_edit",
                modifier = Modifier.fillMaxWidth(),
            ) { editing ->
                if (editing) {
                    TheaterInlineMessageEditorCard(
                        initialContent = item.content,
                        fontSize = fontSize,
                        onCancel = { isEditing = false },
                        onSave = { updated ->
                            isEditing = false
                            onEditInlineSubmit(updated)
                        },
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box {
                            val ruleColor = scheme.outlineVariant.copy(alpha = 0.65f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .infinityMenuTouch(menuTouch)
                                    .combinedClickable(
                                        interactionSource = null,
                                        indication = null,
                                        onClick = {},
                                        onLongClick = { showNarratorMenu = true },
                                    ),
                            ) {
                                Box(modifier = Modifier.matchParentSize()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(vertical = 3.dp)
                                            .width(2.dp)
                                            .fillMaxHeight()
                                            .background(ruleColor, CircleShape),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Campaign,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = stringResource(Res.string.theater_composer_mode_narrator),
                                            style = InfinityTypography.labelMedium,
                                            color = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    SelectionContainer(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .desktopMessageContextMenu(
                                                DesktopMessageContextMenuActions(
                                                    onCopyFullText = onCopy,
                                                    onReadAloud = onReadAloud,
                                                    readAloudLabel = readAloudActionLabel,
                                                    readAloudActive = readAloudPhase != ReadAloudPhase.IDLE,
                                                    onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                                    onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                                    extraActions = desktopBookmarkExtra,
                                                    onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                                ),
                                            ),
                                    ) {
                                        MarkdownText(
                                            markdown = item.content,
                                            fontSize = (fontSize - 1).coerceAtLeast(13),
                                            overrideColor = scheme.onSurfaceVariant,
                                            compactSpacing = false,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            MessageContextMenu(
                                expanded = showNarratorMenu,
                                onDismiss = { showNarratorMenu = false },
                                touch = menuTouch,
                                onCopy = onCopy,
                                onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                                onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                extraMenuItems = narratorExtraMenu,
                                timestamp = timestampText,
                            )
                        }
                        if (stageMediaItems.isNotEmpty() || (mediaSuggestion != null && !mediaSuggestion.dismissed) || pendingCastProposals.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                stageMediaAndSuggestionBlock()
                            }
                        }
                        if (item.canReroll || onRequestDrawMedia != null) {
                            TheaterTurnFooter(
                                modifier = Modifier.padding(start = 12.dp),
                                branchIds = branchIds,
                                currentIndex = item.branchIndex,
                                totalBranches = totalBranches,
                                busy = busy,
                                onSwitchBranch = onSwitchBranch,
                            ) { drawFits ->
                                AssistantActionRow(
                                    modelDisplayName = "",
                                    timestamp = timestampText,
                                    isGenerating = false,
                                    onCopy = onCopy,
                                    onVisualize = onRequestDrawMedia.takeIf { drawFits },
                                    visualizeContentDescription = drawMediaLabel,
                                    onReadAloud = onReadAloud,
                                    readAloudPhase = readAloudPhase,
                                    onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                    onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                                    onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                    onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                    extraMenuItems = narratorExtraMenu,
                                    animateVisibility = false,
                                )
                            }
                        } else if (totalBranches > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TheaterInlineBranchStepper(
                                    branchIds = branchIds,
                                    currentIndex = item.branchIndex,
                                    totalBranches = totalBranches,
                                    busy = busy,
                                    onSwitchBranch = onSwitchBranch,
                                )
                            }
                        }
                    }
                }
            }
        }

        else -> {
            val isGm = item.authorKind == "GM"
            val accent = stageSpeakerAccent(item.participantId ?: item.authorName, item.avatarColor, isGm)
            val isPrivate = !item.privateAudienceNames.isNullOrEmpty()
            val isBackstage = isPrivate && isDirectorView
            val useInlineCard = !isGm && portraitMode == StoryPortraitDisplayMode.INLINE_CARD && portraitAsset != null
            val useCardBackdrop = !isGm && portraitMode == StoryPortraitDisplayMode.CARD_BACKDROP && portraitAsset != null
            val useReadingSurface = frostedReadable && wallpaper.effectiveAssistantCard
            // 立绘仅改变背景、正文留白和插图占位。编辑、选区、头像和朗读反馈始终使用同一份内容。
            val motionMs = if (rememberAnimationsEnabled()) 252 else 0
            val frame by animateFloatAsState(
                if (useCardBackdrop || useReadingSurface) 1f else 0f,
                animationSpec = tween(motionMs),
                label = "剧场阅读留白",
            )
            val portrait by animateFloatAsState(
                if (useCardBackdrop) 1f else 0f,
                animationSpec = tween(motionMs),
                label = "剧场映影",
            )
            val activeMoodKey = item.expressionMood?.takeIf { !isGm && it != StoryMood.NEUTRAL.key }
            val moodLabel = if (activeMoodKey != null) stringResource(storyMoodLabelRes(activeMoodKey)) else null
            val speakerDisplayName = if (isGm) {
                stringResource(Res.string.theater_host_display_name)
            } else {
                item.authorName
            }
            val mastheadMeta = buildList {
                if (isGm) add(stringResource(Res.string.theater_badge_gm))
                if (moodLabel != null) add(moodLabel)
                if (isPrivate) {
                    add(
                        if (isDirectorView) {
                            stringResource(Res.string.theater_badge_only_visible, item.privateAudienceNames!!.joinToString("、"))
                        } else {
                            stringResource(Res.string.theater_badge_private_reply)
                        },
                    )
                }
            }

            var showActorMenu by remember(item.messageId) { mutableStateOf(false) }
            var isEditing by rememberSaveable(item.messageId) { mutableStateOf(false) }
            val actorMenuTouch = rememberInfinityMenuTouch()
            LaunchedEffect(item.canEdit, busy) {
                if (!item.canEdit || busy) isEditing = false
            }

            val editorialTurn: @Composable () -> Unit = {
                AnimatedContent(
                    targetState = isEditing && item.canEdit && !busy,
                    transitionSpec = {
                        (fadeIn(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) +
                            expandVertically(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)))
                            .togetherWith(
                                fadeOut(tween(InfinityMotion.DurationShort)) +
                                    shrinkVertically(tween(InfinityMotion.DurationShort)),
                            )
                    },
                    label = "theater_actor_edit",
                    modifier = Modifier.fillMaxWidth(),
                ) { editing ->
                    if (editing) {
                        TheaterInlineMessageEditorCard(
                            initialContent = item.content,
                            fontSize = fontSize,
                            onCancel = { isEditing = false },
                            onSave = { updated ->
                                isEditing = false
                                onEditInlineSubmit(updated)
                            },
                        )
                    } else {
                        Box {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .infinityMenuTouch(actorMenuTouch)
                                    .combinedClickable(
                                        interactionSource = null,
                                        indication = null,
                                        onClick = {},
                                        onLongClick = { showActorMenu = true },
                                    ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val tracePresentation = item.retrievalTrace?.let { rememberTheaterRetrievalTracePresentation(it) }
                                var traceExpanded by rememberSaveable(item.messageId) { mutableStateOf(false) }
                                val inlineHeaderTrace = tracePresentation != null && mastheadMeta.isEmpty()

                                // 极简编辑式栏头：26dp 头像 + 角色名 + 右对齐无边微底检索摘要或静默元信息
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TheaterActorAvatar(
                                        name = speakerDisplayName,
                                        avatarPath = if (isGm) null else item.avatarPath,
                                        avatarColor = if (isGm) null else item.avatarColor,
                                        seed = item.participantId ?: item.authorName,
                                        isGm = isGm,
                                        size = 26.dp,
                                        highlighted = readAloudPhase != ReadAloudPhase.IDLE,
                                        modifier = if (onOpenPortrait != null && !isGm) {
                                            Modifier.clickable(
                                                role = Role.Button,
                                                onClickLabel = stringResource(Res.string.theater_portrait_lightbox_cd),
                                                onClick = onOpenPortrait,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    Text(
                                        text = speakerDisplayName,
                                        style = InfinityTypography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isPrivate) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (isDirectorView) domain.warning else scheme.primary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                    if (mastheadMeta.isNotEmpty()) {
                                        InfinityMetaLine(
                                            segments = mastheadMeta,
                                            style = InfinityTypography.labelSmall,
                                            color = when {
                                                isBackstage -> domain.warning
                                                isPrivate -> scheme.primary.copy(alpha = 0.88f)
                                                else -> scheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                        )
                                    } else if (tracePresentation != null) {
                                        Spacer(Modifier.weight(1f))
                                        TheaterRetrievalTraceSummaryChip(
                                            presentation = tracePresentation,
                                            expanded = traceExpanded,
                                            onToggle = { traceExpanded = !traceExpanded },
                                        )
                                    }
                                }

                                if (tracePresentation != null) {
                                    if (!inlineHeaderTrace) {
                                        TheaterRetrievalTraceSummaryChip(
                                            presentation = tracePresentation,
                                            expanded = traceExpanded,
                                            onToggle = { traceExpanded = !traceExpanded },
                                        )
                                    }
                                    TheaterRetrievalTraceDetailDrawer(
                                        presentation = tracePresentation,
                                        expanded = traceExpanded,
                                        palette = palette,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    if (portraitAsset != null && !isGm) {
                                        AnimatedVisibility(
                                            visible = useInlineCard,
                                            enter = expandIn(tween(motionMs), expandFrom = Alignment.TopStart) +
                                                fadeIn(tween(motionMs)),
                                            exit = shrinkOut(tween(motionMs), shrinkTowards = Alignment.TopStart) +
                                                fadeOut(tween(motionMs)),
                                        ) {
                                            TheaterInlinePortraitCard(
                                                asset = portraitAsset,
                                                actorName = speakerDisplayName,
                                                actorSeed = item.participantId ?: item.authorName,
                                                actorColor = item.avatarColor,
                                                isGm = isGm,
                                                cardWidth = if (compactScreen) 52.dp else 64.dp,
                                                cardHeight = if (compactScreen) 76.dp else 92.dp,
                                                allowAnimatedGif = allowInlineAnimatedGif,
                                                onClick = { onOpenPortrait?.invoke() },
                                                modifier = Modifier.padding(end = 12.dp),
                                            )
                                        }
                                    }
                                    SelectionContainer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .desktopMessageContextMenu(
                                                DesktopMessageContextMenuActions(
                                                    onCopyFullText = onCopy,
                                                    onReadAloud = onReadAloud,
                                                    readAloudLabel = readAloudActionLabel,
                                                    readAloudActive = readAloudPhase != ReadAloudPhase.IDLE,
                                                    onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                                    onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                                    extraActions = desktopActorExtras,
                                                    onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                                ),
                                            ),
                                    ) {
                                        MarkdownText(
                                            markdown = item.content,
                                            fontSize = fontSize,
                                            compactSpacing = false,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(end = 12.dp * portrait),
                                        )
                                    }
                                }

                                stageMediaAndSuggestionBlock()

                                if (item.hiddenDiceCount > 0) {
                                    TheaterStageHiddenDiceLine(count = item.hiddenDiceCount)
                                }
                                item.diceRolls.forEach { roll ->
                                    TheaterStageDiceLine(roll = roll)
                                }

                                // 1:1 复用智能体会话页 AssistantActionRow：剧情正文将「绘制画面」内联收归统一 48dp 无底纹图标行；戏外主持私聊仅在更多/右键菜单保留。
                                val inlineDrawMedia = onRequestDrawMedia.takeUnless { isGm && isPrivate }
                                TheaterTurnFooter(
                                    modifier = Modifier,
                                    branchIds = branchIds,
                                    currentIndex = item.branchIndex,
                                    totalBranches = totalBranches,
                                    busy = busy,
                                    onSwitchBranch = onSwitchBranch,
                                ) { drawFits ->
                                    AssistantActionRow(
                                        modelDisplayName = "",
                                        timestamp = timestampText,
                                        isGenerating = false,
                                        onCopy = onCopy,
                                        onVisualize = inlineDrawMedia.takeIf { drawFits },
                                        visualizeContentDescription = drawMediaLabel,
                                        onReadAloud = onReadAloud,
                                        readAloudPhase = readAloudPhase,
                                        onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                        onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                                        onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                        onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                        extraMenuItems = actorExtraMenu,
                                        animateVisibility = false,
                                    )
                                }
                            }

                            MessageContextMenu(
                                expanded = showActorMenu,
                                onDismiss = { showActorMenu = false },
                                touch = actorMenuTouch,
                                onCopy = onCopy,
                                onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                                onEdit = if (item.canEdit && !busy) ({ isEditing = true }) else null,
                                onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                extraMenuItems = actorExtraMenu,
                                timestamp = timestampText,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item.presenceEvents.forEach { event ->
                    TheaterStagePresenceCue(event = event, fallbackOperator = speakerDisplayName)
                }
                Box(Modifier.fillMaxWidth()) {
                    if (frame > 0f) {
                        val shape = InfinityShapeTokens.Large
                        val readingBase = if (darkSurface) {
                            scheme.surfaceContainerLow.copy(alpha = 0.78f)
                        } else {
                            InfinityPureWhite.copy(alpha = 0.84f)
                        }
                        val readingEdge = if (darkSurface) {
                            InfinityPureWhite.copy(alpha = 0.10f)
                        } else {
                            scheme.outlineVariant.copy(alpha = 0.40f)
                        }
                        val portraitBase = if (palette.isDark) palette.card else scheme.surfaceContainerLowest
                        val border = lerp(readingEdge, accent.copy(alpha = 0.25f), portrait)
                        Box(
                            Modifier.matchParentSize()
                                .graphicsLayer { alpha = frame }
                                .clip(shape)
                                .background(lerp(readingBase, portraitBase, portrait))
                                .border(0.5.dp + 0.25.dp * portrait, border, shape),
                        ) {
                            if (portraitAsset != null && portrait > 0f) {
                                TheaterCardBackdropLayer(
                                    asset = portraitAsset,
                                    actorName = speakerDisplayName,
                                    accent = accent,
                                    allowAnimatedGif = allowInlineAnimatedGif,
                                    palette = palette,
                                    modifier = Modifier.matchParentSize()
                                        .wrapContentWidth(Alignment.End)
                                        .widthIn(max = 220.dp)
                                        .graphicsLayer { alpha = portrait },
                                )
                            }
                        }
                    }
                    Box(Modifier.padding(horizontal = 14.dp * frame, vertical = 12.dp * frame)) {
                        editorialTurn()
                    }
                }
            }
        }
    }
}

/**
 * 已扩写主角发言的双模式原位内联编辑卡（1:1 对齐已确认原型 theater-intent-expansion-v2 帧 2）：
 * 支持在「改原指令重扩」与「直接改正文」之间一键切换，提交后从当前消息父节点开启新分支。
 */
@Composable
private fun TheaterPlayerIntentEditorCard(
    sourceIntent: String,
    currentProse: String,
    fontSize: Int,
    onCancel: () -> Unit,
    onSubmit: (String, Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    var editAsIntent by rememberSaveable(sourceIntent, currentProse) { mutableStateOf(true) }
    var intentDraft by remember(sourceIntent) {
        mutableStateOf(TextFieldValue(text = sourceIntent, selection = TextRange(sourceIntent.length)))
    }
    var proseDraft by remember(currentProse) {
        mutableStateOf(TextFieldValue(text = currentProse, selection = TextRange(currentProse.length)))
    }
    val activeField = if (editAsIntent) intentDraft else proseDraft
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    val canSave = activeField.text.trim().isNotEmpty()

    Surface(
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(Res.string.theater_player_edit_title),
                    style = InfinityTypography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityFilterChip(
                    selected = editAsIntent,
                    onClick = { editAsIntent = true },
                    label = {
                        Text(
                            text = stringResource(Res.string.theater_player_edit_mode_intent),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
                InfinityFilterChip(
                    selected = !editAsIntent,
                    onClick = { editAsIntent = false },
                    label = {
                        Text(
                            text = stringResource(Res.string.theater_player_edit_mode_prose),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
            }
            Surface(
                shape = InfinityShapeTokens.Field,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BasicTextField(
                    value = activeField,
                    onValueChange = { updated ->
                        if (editAsIntent) intentDraft = updated else proseDraft = updated
                    },
                    textStyle = InfinityTypography.bodyLarge.copy(
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.5).sp,
                        color = scheme.onSurface,
                    ).forInput(),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 240.dp)
                        .focusRequester(focusRequester)
                        .infinityImeSafeKeyEvent { keyEvent ->
                            when (
                                resolveInlineEditorKeyAction(
                                    key = keyEvent.key,
                                    type = keyEvent.type,
                                    isShiftPressed = keyEvent.isShiftPressed,
                                    isCtrlPressed = keyEvent.isCtrlPressed,
                                    isAltPressed = keyEvent.isAltPressed,
                                    isMetaPressed = keyEvent.isMetaPressed,
                                    isComposing = activeField.composition != null,
                                    canSubmit = canSave,
                                )
                            ) {
                                InlineEditorKeyAction.CANCEL -> {
                                    onCancel()
                                    true
                                }
                                InlineEditorKeyAction.SUBMIT -> {
                                    onSubmit(activeField.text.trim(), editAsIntent)
                                    true
                                }
                                InlineEditorKeyAction.CONSUME_NOOP -> true
                                InlineEditorKeyAction.PASS_THROUGH -> false
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            Text(
                text = stringResource(
                    if (editAsIntent) Res.string.theater_player_edit_hint_intent
                    else Res.string.theater_player_edit_hint_prose,
                ),
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = onCancel,
                    variant = InfinityButtonVariant.Outline,
                    size = InfinityButtonSize.Compact,
                )
                InfinityButton(
                    text = stringResource(
                        if (editAsIntent) Res.string.theater_player_edit_submit_intent
                        else Res.string.theater_player_edit_submit_prose,
                    ),
                    onClick = { if (canSave) onSubmit(activeField.text.trim(), editAsIntent) },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    icon = if (editAsIntent) Icons.Rounded.AutoAwesome else null,
                    enabled = canSave,
                )
            }
        }
    }
}

/**
 * 原位内联编辑卡：1:1 对齐 ChatScreen UserMessageInlineEditorCard 的黑曜石槽位与编辑手感，
 * 替代过去割裂的确认弹窗编辑。
 */
@Composable
private fun TheaterInlineMessageEditorCard(
    initialContent: String,
    fontSize: Int,
    onCancel: () -> Unit,
    onSave: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    var fieldValue by remember(initialContent) {
        mutableStateOf(TextFieldValue(text = initialContent, selection = TextRange(initialContent.length)))
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    val canSave = fieldValue.text.trim().isNotEmpty()

    Surface(
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(Res.string.theater_msg_edit_title),
                    style = InfinityTypography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
            }
            Surface(
                shape = InfinityShapeTokens.Field,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { fieldValue = it },
                    textStyle = InfinityTypography.bodyLarge.copy(
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.5).sp,
                        color = scheme.onSurface,
                    ).forInput(),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 240.dp)
                        .focusRequester(focusRequester)
                        .infinityImeSafeKeyEvent { keyEvent ->
                            when (
                                resolveInlineEditorKeyAction(
                                    key = keyEvent.key,
                                    type = keyEvent.type,
                                    isShiftPressed = keyEvent.isShiftPressed,
                                    isCtrlPressed = keyEvent.isCtrlPressed,
                                    isAltPressed = keyEvent.isAltPressed,
                                    isMetaPressed = keyEvent.isMetaPressed,
                                    isComposing = fieldValue.composition != null,
                                    canSubmit = canSave,
                                )
                            ) {
                                InlineEditorKeyAction.CANCEL -> {
                                    onCancel()
                                    true
                                }
                                InlineEditorKeyAction.SUBMIT -> {
                                    onSave(fieldValue.text.trim())
                                    true
                                }
                                InlineEditorKeyAction.CONSUME_NOOP -> true
                                InlineEditorKeyAction.PASS_THROUGH -> false
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = onCancel,
                    variant = InfinityButtonVariant.Outline,
                    size = InfinityButtonSize.Compact,
                )
                InfinityButton(
                    text = stringResource(Res.string.theater_action_save),
                    onClick = { if (canSave) onSave(fieldValue.text.trim()) },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    enabled = canSave,
                )
            }
        }
    }
}

/** 极简内联分支切换：与 AssistantActionRow 时间戳同权重、同字号、零沉重外框，带轻触觉与按压反馈。 */
/** 窄栏先给时间和触控目标留足宽度。绘制入口在更多菜单中始终可用，分支可另起一行。 */
@Composable
private fun TheaterTurnFooter(
    modifier: Modifier,
    branchIds: List<String>,
    currentIndex: Int,
    totalBranches: Int,
    busy: Boolean,
    onSwitchBranch: (String, Int) -> Unit,
    actions: @Composable (drawFits: Boolean) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val expandedWidth = 232.dp + 42.dp * scale
        val drawFits = maxWidth >= expandedWidth
        val stepper: @Composable () -> Unit = {
            TheaterInlineBranchStepper(branchIds, currentIndex, totalBranches, busy, onSwitchBranch)
        }
        if (totalBranches > 1 && maxWidth < expandedWidth + 128.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                actions(drawFits)
                stepper()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { actions(drawFits) }
                if (totalBranches > 1) {
                    Spacer(Modifier.width(4.dp))
                    stepper()
                }
            }
        }
    }
}

@Composable
private fun TheaterInlineBranchStepper(
    branchIds: List<String>,
    currentIndex: Int,
    totalBranches: Int,
    busy: Boolean,
    onSwitchBranch: (targetMessageId: String, direction: Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val currentIdx = currentIndex.coerceIn(0, totalBranches - 1)
    val hasPrev = currentIdx > 0 && !busy
    val hasNext = currentIdx < totalBranches - 1 && !busy

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .pressFeedback(prevInteraction, CircleShape)
                .clickable(
                    interactionSource = prevInteraction,
                    indication = null,
                    enabled = hasPrev,
                    role = Role.Button,
                ) {
                    branchIds.getOrNull(currentIdx - 1)?.let { targetId ->
                        haptics.select(true)
                        onSwitchBranch(targetId, -1)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(Res.string.theater_branch_prev_cd),
                tint = if (hasPrev) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.30f),
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = stringResource(Res.string.theater_branch_counter, currentIdx + 1, totalBranches),
            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .pressFeedback(nextInteraction, CircleShape)
                .clickable(
                    interactionSource = nextInteraction,
                    indication = null,
                    enabled = hasNext,
                    role = Role.Button,
                ) {
                    branchIds.getOrNull(currentIdx + 1)?.let { targetId ->
                        haptics.select(true)
                        onSwitchBranch(targetId, 1)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(Res.string.theater_branch_next_cd),
                tint = if (hasNext) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.30f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** 极简出场/退场线索：去卡片化单行排版，不打断故事节奏。 */
@Composable
private fun TheaterStagePresenceCue(
    event: StoryPresenceEvent,
    fallbackOperator: String,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = if (event.present) domain.success else domain.warning
    val operator = event.operatorName.ifBlank { fallbackOperator }
    val text = when {
        event.present -> stringResource(Res.string.theater_presence_event_present, operator, event.actorName)
        event.note.isNotBlank() -> stringResource(Res.string.theater_presence_event_absent_note, operator, event.actorName, event.note)
        else -> stringResource(Res.string.theater_presence_event_absent, operator, event.actorName)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = InfinityTypography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 极简 2dp 竖线检定微条：对齐 ChatScreen InlineToolRow 极简工业美学，展示事由与 ≤ N 目标值。 */
@Composable
internal fun TheaterStageDiceLine(roll: StoryDiceRollEntity) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val info = remember(roll.id, roll.inputJson, roll.resultJson, roll.visibleToJson) {
        parseTimelineDiceRoll(roll)
    }

    val tone = when {
        info.critical == "SUCCESS" || info.success == true -> domain.success
        info.critical == "FAILURE" || info.success == false -> scheme.error
        info.isSecret -> domain.warning
        else -> scheme.primary
    }
    val prefix = stringResource(if (info.isSecret) Res.string.theater_dice_secret_prefix else Res.string.theater_dice_public_prefix)
    val outcomeText = when {
        info.critical == "SUCCESS" -> stringResource(Res.string.theater_dice_crit_success)
        info.critical == "FAILURE" -> stringResource(Res.string.theater_dice_crit_failure)
        info.success == true -> stringResource(Res.string.theater_dice_success)
        info.success == false -> stringResource(Res.string.theater_dice_failure)
        else -> null
    }
    val segments = buildList {
        add(prefix)
        info.reason?.let { add(it) }
        add(info.formulaText)
        if (outcomeText != null) add(outcomeText)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(16.dp)
                .clip(CircleShape)
                .background(tone.copy(alpha = 0.72f)),
        )
        Icon(
            imageVector = if (info.isSecret) Icons.Rounded.Lock else Icons.Rounded.Casino,
            contentDescription = null,
            tint = tone,
            modifier = Modifier.size(14.dp),
        )
        InfinityMetaLine(
            segments = segments,
            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun TheaterStageHiddenDiceLine(count: Int) {
    if (count <= 0) return
    val domain = MaterialTheme.infinityDomainColors
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(16.dp)
                .clip(CircleShape)
                .background(domain.warning.copy(alpha = 0.70f)),
        )
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = domain.warning,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = if (count == 1) {
                stringResource(Res.string.theater_hidden_secret_dice)
            } else {
                stringResource(Res.string.theater_hidden_secret_dice_multi, count)
            },
            style = InfinityTypography.labelMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun resolveAttachedIntentHeaderText(
    intentPrefix: String,
    choiceLabel: String?,
    sourceIntent: String,
    expanded: Boolean,
): String {
    val cleanChoice = choiceLabel?.trim()?.takeIf(String::isNotEmpty)
    val cleanIntent = sourceIntent.trim()
    val distinctChoice = cleanChoice?.takeIf { it != cleanIntent }
    return if (expanded) {
        if (distinctChoice != null) "$intentPrefix $InfinityMetaSeparator $distinctChoice" else intentPrefix
    } else {
        "$intentPrefix $InfinityMetaSeparator ${cleanChoice ?: cleanIntent}"
    }
}

/**
 * 气泡顶部一体化内嵌「原指令」槽（1:1 对齐 theater-solid-tactile-v1）：
 * - 与 UserMessageBubble 完全等宽且严丝合缝，杜绝独立悬浮卡片左悬突出；
 * - 展开态仅在标题行保留「原指令」（若有独立短选单标签则保留「原指令 · 标签」），正下方展示完整原指令，绝不重复同一句话。
 */
@Composable
internal fun TheaterAttachedIntentStrip(
    choiceLabel: String?,
    sourceIntent: String,
    expanded: Boolean,
    animationsEnabled: Boolean,
    darkSurface: Boolean,
    onToggle: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val intentPrefix = stringResource(Res.string.theater_source_intent_label)
    val toggleCd = stringResource(Res.string.theater_source_intent_toggle_cd)
    val headerText = resolveAttachedIntentHeaderText(
        intentPrefix = intentPrefix,
        choiceLabel = choiceLabel,
        sourceIntent = sourceIntent,
        expanded = expanded,
    )
    val stripBg = scheme.primary.copy(alpha = if (darkSurface) 0.11f else 0.08f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(stripBg)
            .then(
                if (onToggle != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = toggleCd, onClick = onToggle)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = headerText,
                style = InfinityTypography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onToggle != null) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = scheme.primary.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            Text(
                text = sourceIntent,
                style = InfinityTypography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 流式→持久化无缝交接行：在 Room 快照回流前的 50–200ms 窗口内，以与最终落盘消息完全同构的排版与色板
 * 原位承接已提交消息，彻底消除气泡消失、跳动与灰暗淡入闪动。
 */
@Composable
internal fun TheaterStagePendingCommitRow(
    pending: StoryLivePendingCommit,
    participants: List<SessionParticipantEntity>,
    fontSize: Int,
    frostedReadable: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val wallpaper = LocalChatWallpaperConfig.current
    val darkSurface = scheme.background.luminance() < 0.5f
    val hostLabel = stringResource(Res.string.theater_host_display_name)
    val narratorLabel = stringResource(Res.string.theater_narrator_display_name)

    if (pending.syncSegments.size >= 2) {
        TheaterPendingSyncAggregatedCard(
            segments = pending.syncSegments,
            fontSize = fontSize,
            hostLabel = hostLabel,
        )
        return
    }

    if (pending.stage == StoryLiveStage.PLAYER_INTENT_EXPANSION) {
        val bubbleColor = if (wallpaper.isActive) {
            if (darkSurface) stagePlayerTone().copy(alpha = 0.86f)
            else scheme.primaryContainer.copy(alpha = 0.90f)
        } else {
            stagePlayerTone()
        }
        val bubbleTextColor = if (wallpaper.isActive && !darkSurface) {
            scheme.onPrimaryContainer
        } else {
            scheme.onSurface
        }
        val divider = if (darkSurface) {
            InfinityPureWhite.copy(alpha = 0.08f)
        } else {
            scheme.outlineVariant.copy(alpha = 0.45f)
        }
        val sourceIntent = pending.sourceIntent?.takeIf(String::isNotBlank)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val bubbleMaxWidth = maxWidth * 0.82f
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .widthIn(max = bubbleMaxWidth),
            ) {
                Surface(
                    shape = InfinityShapeTokens.ListGroup,
                    color = bubbleColor,
                    border = BorderStroke(0.5.dp, divider),
                    modifier = Modifier.widthIn(max = bubbleMaxWidth),
                ) {
                    Column {
                        if (sourceIntent != null) {
                            TheaterAttachedIntentStrip(
                                choiceLabel = pending.sourceChoiceLabel,
                                sourceIntent = sourceIntent,
                                expanded = false,
                                animationsEnabled = false,
                                darkSurface = darkSurface,
                                onToggle = null,
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = divider)
                        }
                        Text(
                            text = pending.content,
                            style = InfinityTypography.bodyLarge.copy(
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize * 1.5).sp,
                            ).forReading(),
                            color = bubbleTextColor,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
        return
    }

    val isNarrator = pending.stage == StoryLiveStage.NARRATOR
    if (isNarrator) {
        val ruleColor = scheme.outlineVariant.copy(alpha = 0.65f)
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(vertical = 3.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(ruleColor, CircleShape),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = narratorLabel,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                MarkdownText(
                    markdown = pending.content,
                    fontSize = (fontSize - 1).coerceAtLeast(13),
                    overrideColor = scheme.onSurfaceVariant,
                    compactSpacing = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    val seat = participants.firstOrNull { it.id == pending.speakerParticipantId }
    val isGm = seat?.kind == "GM" || pending.stage == StoryLiveStage.PRIVATE_HOST
    val displayName = when {
        isGm -> hostLabel
        !pending.speakerName.isNullOrBlank() -> pending.speakerName
        else -> seat?.displayName.orEmpty()
    }
    val seatAvatarColor = remember(seat?.id, seat?.characterSnapshotJson) { seat?.profile()?.avatarColor }
    val accent = stageSpeakerAccent(pending.speakerParticipantId ?: displayName, seatAvatarColor.takeUnless { isGm }, isGm)
    val useReadingSurface = frostedReadable && wallpaper.effectiveAssistantCard

    val bodyBlock: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (seat != null || isGm) {
                    TheaterActorAvatar(
                        name = displayName.ifBlank { hostLabel },
                        avatarPath = if (isGm) null else seat?.avatarPath,
                        avatarColor = if (isGm) null else seatAvatarColor,
                        seed = pending.speakerParticipantId ?: displayName,
                        isGm = isGm,
                        size = 26.dp,
                    )
                }
                if (displayName.isNotBlank()) {
                    Text(
                        text = displayName,
                        style = InfinityTypography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            MarkdownText(
                markdown = pending.content,
                fontSize = fontSize,
                compactSpacing = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (useReadingSurface) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Large,
            color = if (darkSurface) {
                scheme.surfaceContainerLow.copy(alpha = 0.78f)
            } else {
                InfinityPureWhite.copy(alpha = 0.84f)
            },
            border = BorderStroke(
                0.5.dp,
                if (darkSurface) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.40f),
            ),
        ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                bodyBlock()
            }
        }
    } else {
        bodyBlock()
    }
}

@Composable
private fun TheaterPendingSyncAggregatedCard(
    segments: List<StoryLiveSyncDraftSegment>,
    fontSize: Int,
    hostLabel: String,
    activeStreamingText: String = "",
    activeSpeakerLabel: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val wallpaper = LocalChatWallpaperConfig.current
    val dark = scheme.background.luminance() < 0.5f
    val bubbleColor = if (wallpaper.isActive) {
        if (dark) scheme.surfaceContainerHigh.copy(alpha = 0.88f)
        else scheme.primaryContainer.copy(alpha = 0.90f)
    } else {
        scheme.surfaceContainerHigh
    }
    val bubbleTextColor = if (wallpaper.isActive && !dark) {
        scheme.onPrimaryContainer
    } else {
        scheme.onSurface
    }
    val borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.11f) else scheme.outlineVariant.copy(alpha = 0.50f)
    val dividerColor = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.36f)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val bubbleMaxWidth = maxWidth * 0.86f
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .widthIn(max = bubbleMaxWidth),
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(end = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(Res.string.theater_sync_turn_eyebrow),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (activeSpeakerLabel != null) {
                        GenerationDots()
                    }
                }
                Surface(
                    shape = InfinityShapeTokens.ListGroup,
                    color = bubbleColor,
                    border = BorderStroke(0.6.dp, borderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        segments.forEachIndexed { index, seg ->
                            if (index > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = dividerColor,
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                )
                            }
                            val accent = when (seg.channelKind) {
                                StorySyncActionChannel.PUBLIC -> scheme.onSurfaceVariant
                                StorySyncActionChannel.PRIVATE -> scheme.primary
                                StorySyncActionChannel.NARRATOR -> domain.warning
                            }
                            val icon = when (seg.channelKind) {
                                StorySyncActionChannel.PUBLIC -> Icons.Rounded.Forum
                                StorySyncActionChannel.PRIVATE -> Icons.Rounded.Lock
                                StorySyncActionChannel.NARRATOR -> Icons.Rounded.Campaign
                            }
                            val label = resolveSyncAudienceLabel(
                                channel = seg.channelKind,
                                targetIds = emptyList(),
                                presentActors = emptyList(),
                                hostLabel = hostLabel,
                                presetNames = seg.recipientNames,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Box(modifier = Modifier.matchParentSize()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(vertical = 2.dp)
                                            .width(2.5.dp)
                                            .fillMaxHeight()
                                            .background(accent.copy(alpha = 0.80f), CircleShape),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                                        Text(
                                            text = label,
                                            style = InfinityTypography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = seg.content,
                                        style = InfinityTypography.bodyLarge.copy(
                                            fontSize = fontSize.sp,
                                            lineHeight = (fontSize * 1.5).sp,
                                        ).forReading(),
                                        color = bubbleTextColor,
                                    )
                                }
                            }
                        }
                        if (activeStreamingText.isNotBlank()) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = dividerColor,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MarkdownText(
                                    markdown = activeStreamingText,
                                    isStreaming = true,
                                    fontSize = fontSize,
                                    compactSpacing = false,
                                )
                                GenerationDots()
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 剧场实时流式状态行（与智能体会话 LiveStatusRow + RunDockRow 保持 1:1 极简分工）：
 * - 唯一计时器与检索状态收口于底部 RunDockRow，时间线不重复计时且不弹出跳动检索徽标；
 * - 幕后静默阶段（调度 / 结算 / 压缩）仅呈柔灰极简一行「[点阵] 调度中」，不伪造主持人发言头；
 * - 上台发言阶段（角色 / 旁白 / 私聊主持人）首字前仅呈「[头像/图标] 名称 [点阵]」，流式正文出现后回归纯标题头 + 尾部点阵。
 */
@Composable
internal fun TheaterStageStreamingRow(
    liveState: StoryOrchestratorLiveState,
    participants: List<SessionParticipantEntity>,
    fontSize: Int,
) {
    val scheme = MaterialTheme.colorScheme
    val mutedColor = scheme.onSurfaceVariant.copy(alpha = 0.72f)
    val hostLabel = stringResource(Res.string.theater_host_display_name)
    val narratorLabel = stringResource(Res.string.theater_narrator_display_name)
    val seat = participants.firstOrNull { it.id == liveState.activeSpeakerParticipantId }

    // 多轨同步扩写中：已完成分轨保持原位稳定展示，避免轨间切换时回落为「调度中」闪烁
    if (liveState.syncExpansionDrafts.isNotEmpty()) {
        TheaterPendingSyncAggregatedCard(
            segments = liveState.syncExpansionDrafts,
            fontSize = fontSize,
            hostLabel = hostLabel,
            activeStreamingText = if (liveState.stage == StoryLiveStage.PLAYER_INTENT_EXPANSION) {
                liveState.streamingText
            } else {
                ""
            },
            activeSpeakerLabel = liveState.activeSpeakerName ?: stringResource(Res.string.theater_state_filter_player),
        )
        return
    }

    val isBackstage = liveState.stage == StoryLiveStage.HOST_PLANNING ||
        liveState.stage == StoryLiveStage.HOST_SETTLEMENT ||
        liveState.stage == StoryLiveStage.COMPACTION ||
        (liveState.stage == null && seat == null && liveState.activeSpeakerName.isNullOrBlank())

    if (isBackstage) {
        val quietLabel = when (liveState.stage) {
            StoryLiveStage.HOST_SETTLEMENT -> stringResource(Res.string.theater_live_backstage_settlement)
            StoryLiveStage.COMPACTION -> stringResource(Res.string.theater_live_backstage_compacting)
            else -> stringResource(Res.string.theater_live_backstage_planning)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GenerationDots()
            Text(
                text = quietLabel,
                style = InfinityTypography.labelMedium,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }

    if (liveState.stage == StoryLiveStage.PLAYER_INTENT_EXPANSION) {
        val dark = MaterialTheme.infinityDomainColors.isDark
        val wallpaper = LocalChatWallpaperConfig.current
        val protagonistName = liveState.activeSpeakerName?.takeIf(String::isNotBlank)
            ?: stringResource(Res.string.theater_state_filter_player)
        val hasBody = liveState.streamingText.isNotBlank()
        val bubbleColor = if (wallpaper.isActive) {
            if (dark) stagePlayerTone().copy(alpha = 0.86f)
            else scheme.primaryContainer.copy(alpha = 0.90f)
        } else {
            stagePlayerTone()
        }
        val stripBg = scheme.primary.copy(alpha = if (dark) 0.11f else 0.08f)
        val divider = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f)

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val bubbleMaxWidth = maxWidth * 0.82f
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .widthIn(max = bubbleMaxWidth),
            ) {
                Surface(
                    shape = InfinityShapeTokens.ListGroup,
                    color = bubbleColor,
                    border = BorderStroke(0.5.dp, divider),
                    modifier = Modifier.widthIn(max = bubbleMaxWidth),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(stripBg)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(Res.string.theater_live_expanding_intent, protagonistName),
                                style = InfinityTypography.labelMedium,
                                color = scheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (!hasBody) {
                                GenerationDots()
                            }
                        }
                        if (hasBody) {
                            HorizontalDivider(thickness = 0.5.dp, color = divider)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MarkdownText(
                                    markdown = liveState.streamingText,
                                    isStreaming = true,
                                    fontSize = fontSize,
                                    compactSpacing = false,
                                )
                                GenerationDots()
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val isGm = seat?.kind == "GM" || liveState.stage == StoryLiveStage.PRIVATE_HOST
    val isNarratorStage = liveState.stage == StoryLiveStage.NARRATOR
    val displayName = when {
        isNarratorStage -> narratorLabel
        isGm -> hostLabel
        !liveState.activeSpeakerName.isNullOrBlank() -> liveState.activeSpeakerName
        else -> seat?.displayName
    }
    val hasStreamingBody = liveState.streamingText.isNotBlank()
    val seatAvatarColor = remember(seat?.id, seat?.characterSnapshotJson) { seat?.profile()?.avatarColor }
    val speakerAccent = when {
        isNarratorStage -> scheme.onSurfaceVariant.copy(alpha = 0.80f)
        seat != null -> stageSpeakerAccent(seat.id, seatAvatarColor.takeUnless { isGm }, isGm)
        else -> scheme.primary
    }
    val ruleColor = scheme.outlineVariant.copy(alpha = 0.65f)

    Box(modifier = Modifier.fillMaxWidth()) {
        if (isNarratorStage) {
            Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(vertical = 3.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(ruleColor, CircleShape),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isNarratorStage) {
                        Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                    } else Modifier,
                ),
            verticalArrangement = Arrangement.spacedBy(if (isNarratorStage) 6.dp else 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isNarratorStage) 5.dp else 8.dp),
            ) {
                when {
                    isNarratorStage -> Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                        modifier = Modifier.size(13.dp),
                    )
                    seat != null -> TheaterActorAvatar(
                        name = displayName ?: seat.displayName,
                        avatarPath = if (isGm) null else seat.avatarPath,
                        avatarColor = if (isGm) null else seatAvatarColor,
                        seed = seat.id,
                        isGm = isGm,
                        size = 26.dp,
                        highlighted = true,
                    )
                }
                if (!displayName.isNullOrBlank()) {
                    Text(
                        text = displayName,
                        style = if (isNarratorStage) InfinityTypography.labelMedium else InfinityTypography.labelLarge,
                        fontWeight = if (isNarratorStage) FontWeight.Normal else FontWeight.SemiBold,
                        color = speakerAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (!hasStreamingBody) {
                    GenerationDots()
                }
                if (liveState.phase == StoryOrchestratorPhase.EXECUTING_TOOLS) {
                    Text(
                        text = stringResource(Res.string.theater_live_actor_tool),
                        style = InfinityTypography.labelSmall,
                        color = mutedColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (hasStreamingBody) {
                MarkdownText(
                    markdown = liveState.streamingText,
                    isStreaming = true,
                    fontSize = if (isNarratorStage) (fontSize - 1).coerceAtLeast(13) else fontSize,
                    overrideColor = if (isNarratorStage) scheme.onSurfaceVariant else null,
                    compactSpacing = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                GenerationDots()
            }
        }
    }
}
