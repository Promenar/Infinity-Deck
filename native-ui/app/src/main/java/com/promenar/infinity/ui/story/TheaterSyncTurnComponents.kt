package com.promenar.infinity.ui.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.R
import com.promenar.infinity.data.story.catalog.StoryPlayerInputMode
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.orchestration.MAX_SYNC_SEGMENTS
import com.promenar.infinity.data.story.orchestration.StorySyncActionChannel
import com.promenar.infinity.data.story.orchestration.StorySyncActionInput
import com.promenar.infinity.data.story.orchestration.StorySyncSegmentSnapshot
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.chat.MessageContextMenu
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.common.infinityMenuTouch
import com.promenar.infinity.ui.common.rememberInfinityMenuTouch
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** 剧场前端同步队列与弹层使用的单条同步分轨草稿。 */
internal data class TheaterQueuedSyncAction(
    val id: String = UUID.randomUUID().toString(),
    val channel: StorySyncActionChannel,
    val content: String,
    val privateTargetIds: List<String> = emptyList(),
    val settleWorldEffects: Boolean = false,
    val expandIntent: Boolean = false,
) {
    fun toStorySyncActionInput(): StorySyncActionInput = when (channel) {
        StorySyncActionChannel.PUBLIC -> StorySyncActionInput(
            channel = StorySyncActionChannel.PUBLIC,
            content = content.trim(),
            expandIntent = expandIntent,
        )
        StorySyncActionChannel.NARRATOR -> StorySyncActionInput(
            channel = StorySyncActionChannel.NARRATOR,
            content = content,
            expandIntent = false,
        )
        StorySyncActionChannel.PRIVATE -> StorySyncActionInput(
            channel = StorySyncActionChannel.PRIVATE,
            content = content.trim(),
            audience = privateTargetIds,
            settleWorldEffects = settleWorldEffects,
            expandIntent = expandIntent,
        )
    }

    fun supportsIntentExpansion(presentActors: List<SessionParticipantEntity>): Boolean = when (channel) {
        StorySyncActionChannel.PUBLIC -> true
        StorySyncActionChannel.NARRATOR -> false
        StorySyncActionChannel.PRIVATE -> {
            val gmIds = presentActors.filter { it.kind == "GM" }.mapTo(hashSetOf()) { it.id }
            privateTargetIds.any { it != "GM" && it !in gmIds }
        }
    }
}

internal fun TheaterComposerMode.toSyncChannel(): StorySyncActionChannel = when (this) {
    TheaterComposerMode.PUBLIC -> StorySyncActionChannel.PUBLIC
    TheaterComposerMode.PRIVATE -> StorySyncActionChannel.PRIVATE
    TheaterComposerMode.NARRATOR -> StorySyncActionChannel.NARRATOR
}

internal fun StorySyncActionChannel.toComposerMode(): TheaterComposerMode = when (this) {
    StorySyncActionChannel.PUBLIC -> TheaterComposerMode.PUBLIC
    StorySyncActionChannel.PRIVATE -> TheaterComposerMode.PRIVATE
    StorySyncActionChannel.NARRATOR -> TheaterComposerMode.NARRATOR
}

/** 将快照中的同步分轨还原为可编辑列表（把受众中的 "GM" 映射为在场主持人 ID 以便弹层勾选回显）。 */
internal fun List<StorySyncSegmentSnapshot>.toEditableSyncActions(
    presentActors: List<SessionParticipantEntity>,
): List<TheaterQueuedSyncAction> {
    val hostId = presentActors.firstOrNull { it.kind == "GM" }?.id
    val validIds = presentActors.mapTo(hashSetOf()) { it.id }
    return map { seg ->
        val mappedTargets = seg.audienceIds.orEmpty().mapNotNull { raw ->
            val resolved = if (raw == "GM") hostId else raw
            resolved?.takeIf { it in validIds }
        }.distinct()
        TheaterQueuedSyncAction(
            id = seg.messageId,
            channel = seg.channel,
            content = seg.sourceIntent ?: seg.content,
            privateTargetIds = if (seg.channel == StorySyncActionChannel.PRIVATE) mappedTargets else emptyList(),
            settleWorldEffects = seg.channel == StorySyncActionChannel.PRIVATE && seg.settleWorldEffects,
            expandIntent = seg.sourceIntent != null && seg.channel != StorySyncActionChannel.NARRATOR,
        )
    }
}

private fun StorySyncActionChannel.syncIcon(): ImageVector = when (this) {
    StorySyncActionChannel.PUBLIC -> Icons.Rounded.Forum
    StorySyncActionChannel.PRIVATE -> Icons.Rounded.Lock
    StorySyncActionChannel.NARRATOR -> Icons.Rounded.Campaign
}

@Composable
private fun StorySyncActionChannel.syncAccent(): Color {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    return when (this) {
        StorySyncActionChannel.PUBLIC -> scheme.onSurfaceVariant
        StorySyncActionChannel.PRIVATE -> scheme.primary
        StorySyncActionChannel.NARRATOR -> domain.warning
    }
}

@Composable
internal fun resolveSyncAudienceLabel(
    channel: StorySyncActionChannel,
    targetIds: List<String>,
    presentActors: List<SessionParticipantEntity>,
    hostLabel: String,
    presetNames: List<String>? = null,
): String {
    val publicLabel = stringResource(R.string.theater_composer_mode_public)
    val privateLabel = stringResource(R.string.theater_composer_mode_private)
    val narratorLabel = stringResource(R.string.theater_sync_channel_narrator_short)
    return when (channel) {
        StorySyncActionChannel.PUBLIC -> publicLabel
        StorySyncActionChannel.NARRATOR -> narratorLabel
        StorySyncActionChannel.PRIVATE -> {
            val names = presetNames?.takeIf { it.isNotEmpty() } ?: run {
                val byId = presentActors.associateBy { it.id }
                targetIds.mapNotNull { id ->
                    if (id == "GM") hostLabel
                    else byId[id]?.let { seat -> if (seat.kind == "GM") hostLabel else seat.displayName.substringAfter('·') }
                }.distinct()
            }
            if (names.isEmpty()) privateLabel else "$privateLabel $InfinityMetaSeparator ${names.joinToString("、")}"
        }
    }
}

/**
 * 浮岛上方紧凑同步队列条（对齐已确认原型 theater-sync-turn-v1）：
 * 仅在队列非空且未生成时展示，日常 0 占用；点击任意条可回填到输入框修改，右侧支持单删与展开管理。
 */
@Composable
internal fun TheaterSyncQueueTray(
    queuedActions: List<TheaterQueuedSyncAction>,
    presentActors: List<SessionParticipantEntity>,
    hostLabel: String,
    onEditQueuedAction: (String) -> Unit,
    onRemoveQueuedAction: (String) -> Unit,
    onOpenManageSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    val trayFill = if (dark) {
        InfinityObsidianGlassTint.copy(alpha = 0.94f)
    } else {
        InfinityPureWhite.copy(alpha = 0.96f)
    }
    val trayBorder = if (dark) {
        InfinityPureWhite.copy(alpha = 0.13f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.55f)
    }
    val rowBg = if (dark) {
        InfinityPureWhite.copy(alpha = 0.045f)
    } else {
        scheme.surfaceContainerLow.copy(alpha = 0.85f)
    }
    val visibleItems = remember(queuedActions) {
        if (queuedActions.size <= 3) queuedActions else queuedActions.takeLast(3)
    }
    val hiddenCount = (queuedActions.size - visibleItems.size).coerceAtLeast(0)
    val removeCd = stringResource(R.string.theater_sync_queue_remove_cd)
    val manageLabel = stringResource(R.string.theater_sync_queue_manage)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = trayFill,
        border = BorderStroke(0.65.dp, trayBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(13.dp),
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.theater_sync_queue_header),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = InfinityMetaSeparator,
                        style = InfinityTypography.labelSmall,
                        color = scheme.outline,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = stringResource(R.string.theater_sync_queue_count, queuedActions.size),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest.copy(alpha = if (dark) 0.65f else 0.90f))
                        .border(0.5.dp, trayBorder, CircleShape)
                        .clickable(role = Role.Button, onClickLabel = manageLabel) {
                            haptics.perform(InfinityHapticEvent.SELECTION)
                            onOpenManageSheet()
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UnfoldMore,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = if (hiddenCount > 0) "$manageLabel (+$hiddenCount)" else manageLabel,
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            visibleItems.forEach { action ->
                val accent = action.channel.syncAccent()
                val label = resolveSyncAudienceLabel(
                    channel = action.channel,
                    targetIds = action.privateTargetIds,
                    presentActors = presentActors,
                    hostLabel = hostLabel,
                )
                val showIntentModeTag = action.supportsIntentExpansion(presentActors)
                val isIntentTrack = showIntentModeTag && action.expandIntent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .clickable(role = Role.Button) {
                            haptics.perform(InfinityHapticEvent.SELECTION)
                            onEditQueuedAction(action.id)
                        }
                        .padding(start = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = action.channel.syncIcon(),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = label,
                        style = InfinityTypography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (showIntentModeTag) {
                        Surface(
                            shape = CircleShape,
                            color = if (isIntentTrack) {
                                scheme.primary.copy(alpha = if (dark) 0.22f else 0.12f)
                            } else {
                                scheme.surfaceContainerHighest.copy(alpha = if (dark) 0.72f else 0.90f)
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    if (isIntentTrack) R.string.theater_input_mode_intent
                                    else R.string.theater_input_mode_prose,
                                ),
                                style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                                color = if (isIntentTrack) scheme.primary else scheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (action.settleWorldEffects) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.theater_private_settle_chip_short),
                            tint = scheme.primary,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    Text(
                        text = action.content.replace('\n', ' '),
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = removeCd) {
                                haptics.perform(InfinityHapticEvent.SELECTION)
                                onRemoveQueuedAction(action.id)
                            }
                            .semantics { contentDescription = removeCd },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * B1 时间线同步回合聚合卡片（对齐已确认原型 theater-sync-turn-v1）：
 * 同一同步回合的公开 / 私聊 / 旁白补充聚合为单张右对齐分区气泡，长按菜单以整组为单位原子操作。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TheaterSyncTurnAggregatedBubble(
    item: StoryTimelineItem.Visible,
    fontSize: Int,
    busy: Boolean,
    onCopy: () -> Unit,
    onSelectText: () -> Unit,
    onEditSyncTurn: () -> Unit,
    onRegenerateSyncTurn: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val wallpaper = LocalChatWallpaperConfig.current
    val dark = scheme.background.luminance() < 0.5f
    val hostLabel = stringResource(R.string.theater_host_display_name)
    val segments = item.syncSegments
    val hasSettle = segments.any { it.settleWorldEffects }
    var showMenu by remember(item.messageId) { mutableStateOf(false) }
    val menuTouch = rememberInfinityMenuTouch()
    val timestampText = remember(item.createdAt) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.createdAt))
    }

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
    val borderColor = if (dark) {
        InfinityPureWhite.copy(alpha = 0.11f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.50f)
    }
    val dividerColor = if (dark) {
        InfinityPureWhite.copy(alpha = 0.08f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.36f)
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val bubbleMaxWidth = maxWidth * 0.86f
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .widthIn(max = bubbleMaxWidth),
        ) {
            Column(
                modifier = Modifier
                    .infinityMenuTouch(menuTouch)
                    .infinityContextClickable(
                        interactionSource = null,
                        indication = null,
                        touch = menuTouch,
                        pointerHand = false,
                        onClick = {},
                        onLongClick = { showMenu = true },
                    ),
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
                        text = stringResource(R.string.theater_sync_turn_eyebrow),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = InfinityMetaSeparator,
                        style = InfinityTypography.labelSmall,
                        color = scheme.outline,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = stringResource(R.string.theater_sync_turn_segment_count, segments.size),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (hasSettle) {
                        Text(
                            text = InfinityMetaSeparator,
                            style = InfinityTypography.labelSmall,
                            color = scheme.outline,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = stringResource(R.string.theater_private_settle_chip_short),
                            style = InfinityTypography.labelSmall,
                            color = scheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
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
                            val accent = seg.channel.syncAccent()
                            val barColor = when (seg.channel) {
                                StorySyncActionChannel.PUBLIC -> scheme.outlineVariant.copy(alpha = 0.72f)
                                StorySyncActionChannel.PRIVATE -> scheme.primary.copy(alpha = 0.85f)
                                StorySyncActionChannel.NARRATOR -> accent.copy(alpha = 0.85f)
                            }
                            val label = resolveSyncAudienceLabel(
                                channel = seg.channel,
                                targetIds = seg.audienceIds.orEmpty(),
                                presentActors = emptyList(),
                                hostLabel = hostLabel,
                                presetNames = seg.audienceNames,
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
                                            .background(barColor, CircleShape),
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
                                        Icon(
                                            imageVector = seg.channel.syncIcon(),
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = label,
                                            style = InfinityTypography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!seg.sourceIntent.isNullOrBlank()) {
                                        var showSegIntent by remember(seg.messageId) { mutableStateOf(false) }
                                        val segToggleCd = stringResource(R.string.theater_source_intent_toggle_cd)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = scheme.primary.copy(alpha = if (dark) 0.14f else 0.08f),
                                            border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = if (dark) 0.30f else 0.22f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(role = Role.Button, onClickLabel = segToggleCd) {
                                                    showSegIntent = !showSegIntent
                                                },
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = scheme.primary,
                                                        modifier = Modifier.size(11.dp),
                                                    )
                                                    Text(
                                                        text = stringResource(R.string.theater_source_intent_label),
                                                        style = InfinityTypography.labelSmall.copy(fontSize = 10.5.sp),
                                                        color = scheme.primary,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                    Text(
                                                        text = InfinityMetaSeparator,
                                                        style = InfinityTypography.labelSmall.copy(fontSize = 10.5.sp),
                                                        color = scheme.primary.copy(alpha = 0.65f),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                    Text(
                                                        text = seg.sourceIntent,
                                                        style = InfinityTypography.labelSmall.copy(fontSize = 10.5.sp),
                                                        color = scheme.primary,
                                                        maxLines = if (showSegIntent) Int.MAX_VALUE else 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    Icon(
                                                        imageVector = if (showSegIntent) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = scheme.primary.copy(alpha = 0.8f),
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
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
                    }
                }
            }

            MessageContextMenu(
                expanded = showMenu,
                onDismiss = { showMenu = false },
                touch = menuTouch,
                onCopy = {
                    showMenu = false
                    onCopy()
                },
                onSelectText = if (item.content.isNotBlank()) ({
                    showMenu = false
                    onSelectText()
                }) else null,
                onEdit = if (item.canEdit && !busy) ({
                    showMenu = false
                    onEditSyncTurn()
                }) else null,
                onRegenerate = if (item.canRegenerate && !busy) ({
                    showMenu = false
                    onRegenerateSyncTurn()
                }) else null,
                onDelete = if (item.canDelete && !busy) ({
                    showMenu = false
                    onRequestDelete()
                }) else null,
                isUser = true,
                timestamp = timestampText,
            )
        }
    }
}

/**
 * 同步回合编排 / 整组编辑弹层（对齐已确认原型 theater-sync-turn-v1 帧 3）：
 * - 队列管理态（editMode = false）：编辑暂存队列、增删分轨、清空队列或一键同步发送；
 * - 整组编辑态（editMode = true）：修改已有 B1 同步回合卡片并作为新兄弟分支整组重生成。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TheaterSyncTurnManageSheet(
    editMode: Boolean,
    initialActions: List<TheaterQueuedSyncAction>,
    presentActors: List<SessionParticipantEntity>,
    hasPresentHost: Boolean,
    onDismiss: (latestActions: List<TheaterQueuedSyncAction>) -> Unit,
    onClearQueue: (() -> Unit)?,
    onSubmit: (List<TheaterQueuedSyncAction>) -> Unit,
    defaultInputMode: StoryPlayerInputMode = StoryPlayerInputMode.INTENT,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    val hostLabel = stringResource(R.string.theater_host_display_name)
    val sortedPrivateActors = remember(presentActors) {
        presentActors.sortedBy { if (it.kind == "GM") 0 else 1 }
    }
    val defaultPrivateTarget = remember(sortedPrivateActors) {
        (sortedPrivateActors.firstOrNull { it.kind == "CHARACTER" } ?: sortedPrivateActors.firstOrNull())?.id
    }
    val items = remember(initialActions) {
        mutableStateListOf<TheaterQueuedSyncAction>().apply { addAll(initialActions) }
    }
    val validCount = items.count { action ->
        action.content.isNotBlank() &&
            (action.channel != StorySyncActionChannel.PRIVATE || action.privateTargetIds.isNotEmpty())
    }
    val allValid = items.isNotEmpty() && validCount == items.size
    val borderColor = if (dark) {
        InfinityPureWhite.copy(alpha = 0.09f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.50f)
    }
    val deleteCd = stringResource(R.string.theater_sync_sheet_delete_segment_cd)

    InfinityModalSheet(
        onDismissRequest = { onDismiss(items.toList()) },
        height = InfinitySheetHeight.Large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (editMode) R.string.theater_sync_sheet_title_edit
                            else R.string.theater_sync_sheet_title_queue,
                        ),
                        style = InfinityTypography.titleMedium,
                        color = scheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.theater_sync_sheet_subtitle),
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                InfinityButton(
                    onClick = {
                        if (items.size < MAX_SYNC_SEGMENTS) {
                            haptics.perform(InfinityHapticEvent.SELECTION)
                            items.add(
                                TheaterQueuedSyncAction(
                                    channel = StorySyncActionChannel.PUBLIC,
                                    content = "",
                                    expandIntent = defaultInputMode == StoryPlayerInputMode.INTENT,
                                ),
                            )
                        }
                    },
                    enabled = items.size < MAX_SYNC_SEGMENTS,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.theater_sync_sheet_add), maxLines = 1, softWrap = false)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items.forEachIndexed { idx, action ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.surfaceContainerHigh,
                        border = BorderStroke(0.6.dp, borderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    StorySyncActionChannel.entries.forEach { ch ->
                                        val selected = action.channel == ch
                                        val chAccent = ch.syncAccent()
                                        val chLabel = when (ch) {
                                            StorySyncActionChannel.PUBLIC -> stringResource(R.string.theater_composer_mode_public)
                                            StorySyncActionChannel.PRIVATE -> stringResource(R.string.theater_composer_mode_private)
                                            StorySyncActionChannel.NARRATOR -> stringResource(R.string.theater_composer_mode_narrator)
                                        }
                                        val enabledChannel = ch != StorySyncActionChannel.PRIVATE || sortedPrivateActors.isNotEmpty()
                                        Row(
                                            modifier = Modifier
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) chAccent.copy(alpha = if (dark) 0.22f else 0.14f)
                                                    else scheme.surfaceContainerHighest.copy(alpha = 0.55f),
                                                )
                                                .border(
                                                    0.6.dp,
                                                    if (selected) chAccent.copy(alpha = 0.52f) else borderColor,
                                                    CircleShape,
                                                )
                                                .clickable(enabled = enabledChannel, role = Role.Button) {
                                                    haptics.select(selected)
                                                    val nextTargets = when (ch) {
                                                        StorySyncActionChannel.PRIVATE ->
                                                            action.privateTargetIds.ifEmpty { listOfNotNull(defaultPrivateTarget) }
                                                        else -> emptyList()
                                                    }
                                                    items[idx] = action.copy(
                                                        channel = ch,
                                                        privateTargetIds = nextTargets,
                                                        settleWorldEffects = ch == StorySyncActionChannel.PRIVATE &&
                                                            action.settleWorldEffects && hasPresentHost,
                                                        expandIntent = if (ch == StorySyncActionChannel.NARRATOR) false else action.expandIntent,
                                                    )
                                                }
                                                .semantics { this.selected = selected }
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = ch.syncIcon(),
                                                contentDescription = null,
                                                tint = if (selected) chAccent else scheme.onSurfaceVariant,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Text(
                                                text = chLabel,
                                                style = InfinityTypography.labelSmall,
                                                color = if (selected) chAccent else scheme.onSurfaceVariant,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    if (action.supportsIntentExpansion(presentActors)) {
                                        val isIntentTrack = action.expandIntent
                                        val trackModeCd = stringResource(R.string.theater_sync_track_mode_toggle_cd)
                                        Row(
                                            modifier = Modifier
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isIntentTrack) scheme.primary.copy(alpha = if (dark) 0.22f else 0.14f)
                                                    else scheme.surfaceContainerHighest.copy(alpha = 0.55f),
                                                )
                                                .border(
                                                    0.6.dp,
                                                    if (isIntentTrack) scheme.primary.copy(alpha = 0.52f) else borderColor,
                                                    CircleShape,
                                                )
                                                .clickable(role = Role.Button, onClickLabel = trackModeCd) {
                                                    haptics.toggle(!isIntentTrack)
                                                    items[idx] = action.copy(expandIntent = !isIntentTrack)
                                                }
                                                .semantics {
                                                    contentDescription = trackModeCd
                                                    selected = isIntentTrack
                                                }
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isIntentTrack) Icons.Rounded.AutoAwesome else Icons.Rounded.EditNote,
                                                contentDescription = null,
                                                tint = if (isIntentTrack) scheme.primary else scheme.onSurfaceVariant,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Text(
                                                text = stringResource(
                                                    if (isIntentTrack) R.string.theater_input_mode_intent
                                                    else R.string.theater_input_mode_prose,
                                                ),
                                                style = InfinityTypography.labelSmall,
                                                color = if (isIntentTrack) scheme.primary else scheme.onSurfaceVariant,
                                                fontWeight = if (isIntentTrack) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "#${idx + 1}",
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    softWrap = false,
                                )

                                if (items.size > 1 || !editMode) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.65f))
                                            .clickable(role = Role.Button, onClickLabel = deleteCd) {
                                                haptics.perform(InfinityHapticEvent.SELECTION)
                                                items.removeAt(idx)
                                                if (!editMode && items.isEmpty()) {
                                                    onClearQueue?.invoke()
                                                }
                                            }
                                            .semantics { contentDescription = deleteCd },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }

                            if (action.channel == StorySyncActionChannel.PRIVATE) {
                                val targetScroll = rememberScrollState()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalFadingEdges(targetScroll)
                                        .horizontalScroll(targetScroll),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    sortedPrivateActors.forEach { seat ->
                                        val isGm = seat.kind == "GM"
                                        val name = if (isGm) hostLabel else seat.displayName.substringAfter('·')
                                        val selected = seat.id in action.privateTargetIds
                                        Row(
                                            modifier = Modifier
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f)
                                                    else scheme.surfaceContainerHighest.copy(alpha = 0.50f),
                                                )
                                                .border(
                                                    0.6.dp,
                                                    if (selected) scheme.primary.copy(alpha = 0.55f) else borderColor,
                                                    CircleShape,
                                                )
                                                .clickable(role = Role.Button) {
                                                    haptics.select(selected)
                                                    val next = action.privateTargetIds.toMutableList()
                                                    if (seat.id in next) {
                                                        if (next.size > 1) next.remove(seat.id)
                                                    } else {
                                                        next.add(seat.id)
                                                    }
                                                    items[idx] = action.copy(privateTargetIds = next)
                                                }
                                                .semantics { this.selected = selected }
                                                .padding(start = 3.dp, end = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            TheaterActorAvatar(
                                                name = name,
                                                avatarPath = if (isGm) null else seat.avatarPath,
                                                avatarColor = if (isGm) null else seat.profile().avatarColor,
                                                seed = seat.id,
                                                isGm = isGm,
                                                size = 18.dp,
                                            )
                                            Text(
                                                text = name,
                                                style = InfinityTypography.labelSmall,
                                                color = if (selected) scheme.primary else scheme.onSurface,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }

                                    if (hasPresentHost) {
                                        val settleOn = action.settleWorldEffects
                                        Row(
                                            modifier = Modifier
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (settleOn) scheme.primary.copy(alpha = if (dark) 0.22f else 0.14f)
                                                    else scheme.surfaceContainerHighest.copy(alpha = 0.50f),
                                                )
                                                .border(
                                                    0.6.dp,
                                                    if (settleOn) scheme.primary.copy(alpha = 0.55f) else borderColor,
                                                    CircleShape,
                                                )
                                                .clickable(role = Role.Button) {
                                                    haptics.toggle(!settleOn)
                                                    items[idx] = action.copy(settleWorldEffects = !settleOn)
                                                }
                                                .semantics { this.selected = settleOn }
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = if (settleOn) scheme.primary else scheme.onSurfaceVariant,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.theater_private_settle_chip_short),
                                                style = InfinityTypography.labelSmall,
                                                color = if (settleOn) scheme.primary else scheme.onSurfaceVariant,
                                                fontWeight = if (settleOn) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }

                            InfinityTextField(
                                value = action.content,
                                onValueChange = { updated ->
                                    items[idx] = action.copy(content = updated)
                                },
                                placeholder = {
                                    Text(stringResource(R.string.theater_sync_sheet_input_hint))
                                },
                                singleLine = false,
                                maxLines = 4,
                                compact = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    onClick = {
                        if (editMode) {
                            onDismiss(items.toList())
                        } else {
                            onClearQueue?.invoke()
                        }
                    },
                    variant = InfinityButtonVariant.Outline,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(
                            if (editMode) R.string.common_cancel else R.string.theater_sync_sheet_clear,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityButton(
                    onClick = {
                        if (allValid) onSubmit(items.toList())
                    },
                    enabled = allValid,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1.6f),
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (editMode) R.string.theater_sync_sheet_save_regenerate
                            else R.string.theater_sync_sheet_send,
                            items.size,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
