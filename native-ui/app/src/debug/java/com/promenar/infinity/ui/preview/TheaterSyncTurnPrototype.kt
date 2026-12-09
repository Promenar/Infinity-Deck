package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ChatComposerToolChip
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 剧场「同步发言 / 同步动作」高保真视觉原型（theater-sync-turn-v1）：
 * 1) A1 显式小图标触发：输入浮岛底栏右侧提供克制的「加入本回合同步」图标按钮，发送键附带总条数徽标；
 * 2) 浮岛上方紧凑同步队列条：平时 0 像素占空，攒入后悬浮于单行舞台条与输入浮岛之间，支持单条回填编辑、删除与展开管理；
 * 3) B1 时间线聚合卡片：同一同步回合的公开 / 私聊 / 旁白补充聚合为单张分区玩家气泡，通道归属与保密层级一眼清晰，整组原子重生成/删除/编辑；
 * 4) 严守舞台条职责边界：空输入框点击舞台条 NPC 仍保留即时单人触发（不入队列），队列非空时禁止误触即时单发。
 */
private enum class ProtoSyncChannel { PUBLIC, PRIVATE, NARRATOR }

private data class ProtoSyncSegment(
    val channel: ProtoSyncChannel,
    val audienceLabel: String,
    val content: String,
    val settleWorldEffects: Boolean = false,
)

@Composable
private fun ProtoSyncTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = dark,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        val motion = rememberGenerationMotion(phase = null, retry = null, outputTokens = 0f)
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            LocalInfinityMotionStyles provides InfinityMotionStyles(surface = ComposerSurfaceStyle.FROSTED),
            LocalGenerationMotion provides motion,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                content()
            }
        }
    }
}

private fun ProtoSyncChannel.icon(): ImageVector = when (this) {
    ProtoSyncChannel.PUBLIC -> Icons.Rounded.Forum
    ProtoSyncChannel.PRIVATE -> Icons.Rounded.Lock
    ProtoSyncChannel.NARRATOR -> Icons.Rounded.Campaign
}

@Composable
private fun ProtoSyncChannel.tint(): Color {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    return when (this) {
        ProtoSyncChannel.PUBLIC -> scheme.onSurfaceVariant
        ProtoSyncChannel.PRIVATE -> scheme.primary
        ProtoSyncChannel.NARRATOR -> domain.warning
    }
}

@Composable
private fun ProtoTheaterHeader(
    title: String,
    subtitleLeft: String,
    subtitleRight: String,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.background.copy(alpha = 0.94f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    InfinityHeaderTitle(text = title)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = subtitleLeft,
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = subtitleRight,
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.SpaceDashboard,
                        contentDescription = "检视器",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "更多选项",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = scheme.outlineVariant.copy(alpha = 0.28f),
            )
        }
    }
}

/** B1 聚合卡片：同一同步回合的公开/私聊/旁白动作按通道轻分区聚合为单张玩家消息气泡。 */
@Composable
private fun ProtoSyncTurnAggregatedBubble(
    segments: List<ProtoSyncSegment>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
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
    val hasSettle = segments.any { it.settleWorldEffects }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val bubbleMaxWidth = maxWidth * 0.86f
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .widthIn(max = bubbleMaxWidth),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // 极简气泡外眉标（与现有私聊眉标风格统一，交代同步回合与世界结算态）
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
                    text = "同步回合 · ${segments.size} 项动作",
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
                        text = "世界结算",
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
                color = scheme.surfaceContainerHigh,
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
                        val accent = seg.channel.tint()
                        val barColor = when (seg.channel) {
                            ProtoSyncChannel.PUBLIC -> scheme.outlineVariant.copy(alpha = 0.72f)
                            ProtoSyncChannel.PRIVATE -> scheme.primary.copy(alpha = 0.85f)
                            ProtoSyncChannel.NARRATOR -> accent.copy(alpha = 0.85f)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .drawBehind {
                                    val barW = 2.5.dp.toPx()
                                    val topPad = 2.dp.toPx()
                                    val botPad = 2.dp.toPx()
                                    val barH = (size.height - topPad - botPad).coerceAtLeast(barW)
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(0f, topPad),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                    )
                                }
                                .padding(start = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = seg.channel.icon(),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = seg.audienceLabel,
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
                                    fontSize = 14.5.sp,
                                    lineHeight = 21.5.sp,
                                ).forReading(),
                                color = scheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 浮岛上方紧凑同步队列条：位于单行舞台条与输入浮岛之间，点击任意条可回填编辑，支持单删与展开管理。 */
@Composable
private fun ProtoSyncQueueTray(
    queued: List<ProtoSyncSegment>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "同步本回合 · 已暂存 ${queued.size} 项",
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                // 管理按钮（可见胶囊边界，符合全站 UI 门禁）
                Row(
                    modifier = Modifier
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest.copy(alpha = if (dark) 0.65f else 0.9f))
                        .border(0.5.dp, trayBorder, CircleShape)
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
                        text = "管理",
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            queued.forEach { seg ->
                val accent = seg.channel.tint()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .padding(start = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = seg.channel.icon(),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = seg.audienceLabel,
                        style = InfinityTypography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = seg.content,
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "移除此项",
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 剧场同步输入区（含单行舞台条 + 可选同步队列条 + 纯净输入浮岛 + A1 显式「+ 同步」小图标 + 发送角标）。 */
@Composable
private fun ProtoTheaterSyncComposerDock(
    mode: ProtoSyncChannel,
    draftText: String,
    queued: List<ProtoSyncSegment>,
    privateTargets: List<String>,
    settleWorldEffects: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val neutralFill = if (dark) InfinityObsidianGlassTint.copy(alpha = 0.92f) else InfinityPureWhite.copy(alpha = 0.95f)
    val neutralBorder = if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.55f)
    val totalToSend = queued.size + if (draftText.isNotBlank()) 1 else 0
    val borderOverride = when (mode) {
        ProtoSyncChannel.PRIVATE -> BorderStroke(1.25.dp, scheme.primary.copy(alpha = 0.50f))
        ProtoSyncChannel.NARRATOR -> BorderStroke(1.25.dp, domain.warning.copy(alpha = 0.45f))
        ProtoSyncChannel.PUBLIC -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 单行舞台条（私聊态展示主持人+NPC+世界结算；公开态展示旁白+NPC+在场人数）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (mode == ProtoSyncChannel.PRIVATE) {
                listOf("主持人" to true, "苏晚" to false, "周野" to ("周野" in privateTargets)).forEach { (name, _) ->
                    val selected = name in privateTargets
                    val fill = if (selected) scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f) else neutralFill
                    val border = if (selected) scheme.primary.copy(alpha = 0.58f) else neutralBorder
                    val fg = if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.9f)
                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(CircleShape)
                            .background(fill)
                            .border(0.65.dp, border, CircleShape)
                            .padding(start = 3.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TheaterActorAvatar(
                            name = name,
                            avatarPath = null,
                            avatarColor = null,
                            seed = name,
                            isGm = name == "主持人",
                            size = 18.dp,
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(10.dp),
                            )
                        }
                        Text(
                            text = name,
                            style = InfinityTypography.labelMedium,
                            color = fg,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                val settleFill = if (settleWorldEffects) scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f) else neutralFill
                val settleBorder = if (settleWorldEffects) scheme.primary.copy(alpha = 0.55f) else neutralBorder
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(settleFill)
                        .border(0.65.dp, settleBorder, CircleShape)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (settleWorldEffects) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "世界结算",
                        style = InfinityTypography.labelMedium,
                        color = if (settleWorldEffects) scheme.primary else scheme.onSurfaceVariant,
                        fontWeight = if (settleWorldEffects) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = if (dark) 0.16f else 0.10f))
                        .border(0.65.dp, scheme.primary.copy(alpha = 0.42f), CircleShape)
                        .padding(start = 3.dp, end = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.90f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    Text(
                        text = "旁白",
                        style = InfinityTypography.labelMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                listOf("苏晚", "周野").forEach { name ->
                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(CircleShape)
                            .background(neutralFill)
                            .border(0.65.dp, neutralBorder, CircleShape)
                            .padding(start = 3.dp, end = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        TheaterActorAvatar(
                            name = name,
                            avatarPath = null,
                            avatarColor = null,
                            seed = name,
                            isGm = false,
                            size = 18.dp,
                        )
                        Text(
                            text = name,
                            style = InfinityTypography.labelMedium,
                            color = scheme.onSurface.copy(alpha = 0.90f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(neutralFill)
                        .border(0.65.dp, neutralBorder, CircleShape)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "2 在场",
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // 暂存同步队列条（仅 queued 非空时展示，日常 0 占用）
        if (queued.isNotEmpty()) {
            ProtoSyncQueueTray(queued = queued)
        }

        // 纯净输入浮岛（100% 复用 ChatComposerIslandShell）
        ChatComposerIslandShell(
            text = draftText,
            placeholder = when (mode) {
                ProtoSyncChannel.PUBLIC -> "向全场发言…"
                ProtoSyncChannel.PRIVATE -> "私聊 ${privateTargets.joinToString("、")}…"
                ProtoSyncChannel.NARRATOR -> "补充旁白或客观环境…"
            },
            onTextChange = {},
            canSubmit = totalToSend > 0,
            onSubmit = {},
            isGenerating = false,
            borderOverride = borderOverride,
            runDockVisible = false,
        ) { islandMaterial ->
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChatComposerToolChip(
                    icon = mode.icon(),
                    label = when (mode) {
                        ProtoSyncChannel.PUBLIC -> "公开"
                        ProtoSyncChannel.PRIVATE -> "私聊"
                        ProtoSyncChannel.NARRATOR -> "旁白"
                    },
                    containerColor = islandMaterial.chip,
                    selected = mode != ProtoSyncChannel.PUBLIC,
                    showArrow = true,
                    onClick = {},
                )
                ChatComposerToolChip(
                    icon = Icons.Rounded.Portrait,
                    label = "融景",
                    containerColor = islandMaterial.chip,
                    selected = true,
                    showArrow = true,
                    onClick = {},
                )
            }

            ContextCircularIndicator(
                progress = 0.08f,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )

            Spacer(Modifier.width(6.dp))

            // A1 显式「加入同步队列」小图标按钮（紧邻发送按钮，有草稿即亮起）
            val canQueue = draftText.isNotBlank()
            val queueBtnFill = if (canQueue) {
                scheme.primary.copy(alpha = if (dark) 0.18f else 0.11f)
            } else {
                islandMaterial.chip
            }
            val queueBtnBorder = if (canQueue) {
                scheme.primary.copy(alpha = 0.48f)
            } else {
                neutralBorder
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(queueBtnFill)
                    .border(0.75.dp, queueBtnBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlaylistAdd,
                    contentDescription = "加入本回合同步队列",
                    tint = if (canQueue) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(Modifier.width(6.dp))

            // 发送按钮（当本回合含 ≥2 条同步动作时右上角挂微缩总条数徽标）
            Box(modifier = Modifier.size(36.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (totalToSend > 0) scheme.primary else islandMaterial.chip),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = if (totalToSend > 1) "同步发送 $totalToSend 项" else "发送",
                        tint = if (totalToSend > 0) scheme.onPrimary else scheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (queued.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (dark) InfinityPureWhite else scheme.onSurface)
                            .border(1.2.dp, scheme.background, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = totalToSend.toString(),
                            style = InfinityTypography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 10.sp),
                            color = if (dark) Color.Black else InfinityPureWhite,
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

/** 帧 1：深色 351dp 外屏 —— 正在攒同步回合（已暂存 2 条：公开 + 私聊主持人，正在写第 3 条私聊周野，发送角标显示 3）。 */
@Preview(name = "01_QueueComposingDark", widthDp = 351, heightDp = 760, showBackground = true)
@Composable
fun TheaterSync_01_QueueComposingDark() {
    ProtoSyncTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            ProtoTheaterHeader(
                title = "末世前七天：我把整座城搬进了随身空间",
                subtitleLeft = "主持人控场",
                subtitleRight = "寒潮纪设定集",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 上文旁白节选
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(142.dp)
                            .clip(CircleShape)
                            .background(scheme.outlineVariant.copy(alpha = 0.65f)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "旁白",
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "敲门声响了三下，很急。\n\n「陈默！开门！我下夜班顺路买的关东煮，再不给我就凉了！」\n\n是苏晚。她还活着，还在门外，拎着一袋热的东西。",
                            style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, lineHeight = 22.sp).forReading(),
                            color = scheme.onSurface.copy(alpha = 0.92f),
                        )
                    }
                }
            }
            ProtoTheaterSyncComposerDock(
                mode = ProtoSyncChannel.PRIVATE,
                draftText = "手机盲打发消息：半小时后楼下超市碰头，别问原因。",
                queued = listOf(
                    ProtoSyncSegment(
                        channel = ProtoSyncChannel.PUBLIC,
                        audienceLabel = "公开",
                        content = "笑着拉开门，接过关东煮：「谢了，先进来坐。」",
                    ),
                    ProtoSyncSegment(
                        channel = ProtoSyncChannel.PRIVATE,
                        audienceLabel = "私聊 · 主持人",
                        content = "趁她低头换鞋，把桌上那半瓶水收进随身空间测试触发延迟",
                        settleWorldEffects = true,
                    ),
                ),
                privateTargets = listOf("周野"),
                settleWorldEffects = false,
            )
        }
    }
}

/** 帧 2：深色 351dp 外屏 —— 发送后的时间线呈现：B1 聚合卡片 + 苏晚仅基于公开动作的自然回应 + 旁白推进。 */
@Preview(name = "02_TimelineAggregatedCardDark", widthDp = 351, heightDp = 760, showBackground = true)
@Composable
fun TheaterSync_02_TimelineAggregatedCardDark() {
    ProtoSyncTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            ProtoTheaterHeader(
                title = "末世前七天：我把整座城搬进了随身空间",
                subtitleLeft = "主持人控场",
                subtitleRight = "寒潮纪设定集",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProtoSyncTurnAggregatedBubble(
                    segments = listOf(
                        ProtoSyncSegment(
                            channel = ProtoSyncChannel.PUBLIC,
                            audienceLabel = "公开",
                            content = "笑着拉开门，接过关东煮：「谢了，先进来坐。」",
                        ),
                        ProtoSyncSegment(
                            channel = ProtoSyncChannel.PRIVATE,
                            audienceLabel = "私聊 · 主持人",
                            content = "趁她低头换鞋，把桌上那半瓶水收进随身空间测试触发延迟。",
                            settleWorldEffects = true,
                        ),
                        ProtoSyncSegment(
                            channel = ProtoSyncChannel.PRIVATE,
                            audienceLabel = "私聊 · 周野",
                            content = "手机盲打发消息：半小时后楼下超市碰头，别问原因。",
                        ),
                    ),
                )

                // 苏晚仅看到公开分轨的回应（极简无框杂志排版）
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TheaterActorAvatar(
                            name = "苏晚",
                            avatarPath = null,
                            avatarColor = null,
                            seed = "苏晚",
                            isGm = false,
                            size = 24.dp,
                        )
                        Text(
                            text = "苏晚",
                            style = InfinityTypography.titleSmall,
                            color = scheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "17:48",
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "「怎么手这么凉？」她弯腰把帆布鞋踢到玄关一侧，顺手把热气腾腾的纸碗递进你怀里，「今天风邪门得很，广播说明晚就要下冻雨了。」",
                        style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, lineHeight = 22.sp).forReading(),
                        color = scheme.onSurface.copy(alpha = 0.93f),
                    )
                }

                // 旁白统一推进（含外在世界结算结果，绝不泄露私聊原文）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(74.dp)
                            .clip(CircleShape)
                            .background(scheme.outlineVariant.copy(alpha = 0.65f)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "旁白",
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "桌面空出一小块干爽的圆印，水声在门厅关上的瞬间被暖气嗡鸣盖住；玄关外电梯停在了六楼。",
                            style = InfinityTypography.bodyLarge.copy(fontSize = 14.sp, lineHeight = 21.sp).forReading(),
                            color = scheme.onSurface.copy(alpha = 0.88f),
                        )
                    }
                }
            }
            // 日常空队列态：输入区 100% 保持原样清爽，仅右端克制保留「+ 同步」小图标
            ProtoTheaterSyncComposerDock(
                mode = ProtoSyncChannel.PUBLIC,
                draftText = "",
                queued = emptyList(),
                privateTargets = emptyList(),
                settleWorldEffects = false,
            )
        }
    }
}

/** 帧 3：深色 351dp 外屏 —— 点击「管理」或长按 B1 卡片「编辑整组」拉起的同步回合编排弹层。 */
@Preview(name = "03_ManageAndEditSheetDark", widthDp = 351, heightDp = 760, showBackground = true)
@Composable
fun TheaterSync_03_ManageAndEditSheetDark() {
    ProtoSyncTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        val segments = listOf(
            ProtoSyncSegment(
                channel = ProtoSyncChannel.PUBLIC,
                audienceLabel = "公开 · 全场可见",
                content = "笑着拉开门，接过关东煮：「谢了，先进来坐。」",
            ),
            ProtoSyncSegment(
                channel = ProtoSyncChannel.PRIVATE,
                audienceLabel = "私聊 · 主持人",
                content = "趁她低头换鞋，把桌上那半瓶水收进随身空间测试触发延迟。",
                settleWorldEffects = true,
            ),
            ProtoSyncSegment(
                channel = ProtoSyncChannel.PRIVATE,
                audienceLabel = "私聊 · 周野",
                content = "手机盲打发消息：半小时后楼下超市碰头，别问原因。",
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.84f)),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.6.dp, InfinityPureWhite.copy(alpha = 0.10f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(scheme.outlineVariant.copy(alpha = 0.7f)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "同步回合编排",
                                style = InfinityTypography.titleMedium,
                                color = scheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "同一刻发出，按可见范围隔离",
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("新增一条", maxLines = 1, softWrap = false)
                        }
                    }

                    segments.forEachIndexed { idx, seg ->
                        val accent = seg.channel.tint()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = scheme.surfaceContainerHigh,
                            border = BorderStroke(0.6.dp, InfinityPureWhite.copy(alpha = 0.09f)),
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
                                            .height(24.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.16f))
                                            .border(0.6.dp, accent.copy(alpha = 0.45f), CircleShape)
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(seg.channel.icon(), contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                                        Text(
                                            text = seg.audienceLabel,
                                            style = InfinityTypography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    if (seg.settleWorldEffects) {
                                        Row(
                                            modifier = Modifier
                                                .height(24.dp)
                                                .clip(CircleShape)
                                                .background(scheme.primary.copy(alpha = 0.14f))
                                                .padding(horizontal = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(11.dp))
                                            Text(
                                                text = "世界结算",
                                                style = InfinityTypography.labelSmall,
                                                color = scheme.primary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = "#${idx + 1}",
                                        style = InfinityTypography.labelSmall,
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.6f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除此分轨",
                                            tint = scheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = seg.content,
                                    style = InfinityTypography.bodyMedium.copy(lineHeight = 20.sp).forReading(),
                                    color = scheme.onSurface,
                                )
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
                            onClick = {},
                            variant = InfinityButtonVariant.Outline,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("清空队列", maxLines = 1, softWrap = false)
                        }
                        InfinityButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Standard,
                            modifier = Modifier.weight(1.6f),
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("同步发送 (3)", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

/** 帧 4：浅色 351dp 窄屏 + 1.15x 大字号校验 —— 同时验收 B1 聚合卡片与同步队列条/浮岛工具栏无挤压截断。 */
@Preview(name = "04_NarrowLargeFontLight", widthDp = 351, heightDp = 760, fontScale = 1.15f, showBackground = true)
@Composable
fun TheaterSync_04_NarrowLargeFontLight() {
    ProtoSyncTheme(dark = false) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            ProtoTheaterHeader(
                title = "末世前七天：我把整座城搬进了随身空间",
                subtitleLeft = "主持人控场",
                subtitleRight = "寒潮纪设定集",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ProtoSyncTurnAggregatedBubble(
                    segments = listOf(
                        ProtoSyncSegment(
                            channel = ProtoSyncChannel.PUBLIC,
                            audienceLabel = "公开",
                            content = "把热关东煮放到茶几上：「快趁热吃，顺便帮我核对一下这份采购单。」",
                        ),
                        ProtoSyncSegment(
                            channel = ProtoSyncChannel.PRIVATE,
                            audienceLabel = "私聊 · 主持人",
                            content = "暗中确认空间当前剩余容积与冷却限制。",
                            settleWorldEffects = false,
                        ),
                    ),
                )
            }
            ProtoTheaterSyncComposerDock(
                mode = ProtoSyncChannel.PUBLIC,
                draftText = "顺手把阳台窗帘拉紧一点",
                queued = listOf(
                    ProtoSyncSegment(
                        channel = ProtoSyncChannel.PRIVATE,
                        audienceLabel = "私聊 · 周野",
                        content = "到楼下先去五金店把发电机定金付了",
                    ),
                ),
                privateTargets = emptyList(),
                settleWorldEffects = false,
            )
        }
    }
}
