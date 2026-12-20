package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.generation.ContextUsageCategory
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ChatComposerToolChip
import com.promenar.infinity.ui.chat.ChatViewModel
import com.promenar.infinity.ui.chat.ContextCircularIndicator
import com.promenar.infinity.ui.chat.ContextUsagePanel
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.UserMessageBubble
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.FrostedChromeBackdropLayer
import com.promenar.infinity.ui.common.FrostedChromeRole
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.common.InfinityStepperSetting
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.common.rememberFrostedChromeMaterial
import com.promenar.infinity.ui.story.TheaterComposerMode
import com.promenar.infinity.ui.story.TheaterInspectorTab
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 剧场三层舞台架构、顶栏独立跳转、上下文圆环压缩与双期望字数高保真原型（theater-stage-v3-arch-v1）。
 * 覆盖：
 * 1. 外屏暗色公开态（顶栏独立跳转 + 旁白首位舞台条 + 去掉玩家按钮 + 浮岛上下文圆环）
 * 2. 外屏暗色上下文用量弹出面板（1:1 复用 ContextUsagePanel + 立即压缩）
 * 3. 外屏暗色私聊态（主持人首位舞台条 + 多选私聊 + 世界结算 + 纯角色回复无状态卡泄露）
 * 4. 外屏暗色 93% 磨砂抽屉设置页（视角切换 + 旁白模型 + RAG 召回条数 + 自动压缩阈值/保留条数 + 双期望字数）
 * 5. 外屏浅色导演提醒态 + 卡片映影长消息防变形（贴顶受控高度 + 底部柔和羽化）
 */

private data class ProtoV3Actor(
    val id: String,
    val name: String,
    val glyph: String,
    val color: Color,
    val isHost: Boolean = false,
    val isNarrator: Boolean = false,
)

private val ProtoV3CastPublic = listOf(
    ProtoV3Actor("narrator", "旁白", "旁", Color(0xFF7B93FF), isNarrator = true),
    ProtoV3Actor("sys", "系统", "系", Color(0xFF4F9D7A)),
    ProtoV3Actor("tang", "唐棠", "唐", Color(0xFFB88A44)),
    ProtoV3Actor("zhou", "周野", "周", Color(0xFF9C5E5E)),
)

private val ProtoV3CastPrivate = listOf(
    ProtoV3Actor("host", "主持人", "主", Color(0xFF8B6EF3), isHost = true),
    ProtoV3Actor("sys", "系统", "系", Color(0xFF4F9D7A)),
    ProtoV3Actor("tang", "唐棠", "唐", Color(0xFFB88A44)),
    ProtoV3Actor("zhou", "周野", "周", Color(0xFF9C5E5E)),
)

@Composable
private fun ProtoV3HostTheme(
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ProtoV3TopBar(
    title: String,
    scheduling: String,
    lorebook: String,
    externalCount: Int,
    isDirectorView: Boolean,
    isSpoilerLocked: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val chrome = rememberFrostedChromeMaterial(FrostedChromeRole.TOP_BAR)
    val metaStyle = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(chrome.container)
            .padding(top = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = scheme.onSurface, modifier = Modifier.size(22.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                InfinityHeaderTitle(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
                val sublineScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(sublineScroll)
                        .horizontalScroll(sublineScroll),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 导演视角激活时置顶提醒，确保窄屏外屏绝不滚出右缘；每段独立可点跳转对应功能
                    var any = false
                    @Composable
                    fun sep() {
                        if (any) ProtoV3HeaderSep(metaStyle)
                        any = true
                    }
                    if (isDirectorView) {
                        sep()
                        ProtoV3HeaderSegment(Icons.Rounded.Visibility, "导演视角", scheme.primary, metaStyle)
                    } else if (isSpoilerLocked) {
                        sep()
                        ProtoV3HeaderSegment(Icons.Rounded.Lock, "防剧透锁", domain.warning, metaStyle)
                    }
                    sep()
                    ProtoV3HeaderSegment(Icons.Rounded.AutoAwesome, scheduling, scheme.onSurfaceVariant, metaStyle)
                    sep()
                    ProtoV3HeaderSegment(Icons.AutoMirrored.Rounded.MenuBook, lorebook, scheme.onSurfaceVariant, metaStyle)
                    if (externalCount > 0) {
                        sep()
                        ProtoV3HeaderSegment(Icons.AutoMirrored.Rounded.LibraryBooks, "外部资料 $externalCount", scheme.onSurfaceVariant, metaStyle)
                    }
                }
            }
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SpaceDashboard, null, tint = scheme.onSurface, modifier = Modifier.size(21.dp))
            }
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MoreVert, null, tint = scheme.onSurface, modifier = Modifier.size(21.dp))
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = chrome.edgeDivider)
    }
}

@Composable
private fun ProtoV3HeaderSegment(
    icon: ImageVector,
    label: String,
    tint: Color,
    style: androidx.compose.ui.text.TextStyle,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        Text(label, style = style, color = tint, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ProtoV3HeaderSep(style: androidx.compose.ui.text.TextStyle) {
    Text(
        text = " $InfinityMetaSeparator ",
        style = style,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun ProtoV3CastRibbon(
    mode: TheaterComposerMode,
    actors: List<ProtoV3Actor>,
    selectedIds: Set<String>,
    settleWorld: Boolean,
    presentNpcCount: Int,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val neutralFill = if (dark) InfinityObsidianGlassTint.copy(alpha = 0.92f) else InfinityPureWhite.copy(alpha = 0.95f)
    val neutralBorder = if (dark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.55f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val actorScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(actorScroll)
                .horizontalScroll(actorScroll),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            actors.forEach { actor ->
                val selected = actor.id in selectedIds
                val pillFill = when {
                    selected && mode == TheaterComposerMode.PRIVATE -> scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f)
                    actor.isNarrator && mode != TheaterComposerMode.PRIVATE -> scheme.primary.copy(alpha = if (dark) 0.16f else 0.10f)
                    else -> neutralFill
                }
                val pillBorder = when {
                    selected && mode == TheaterComposerMode.PRIVATE -> scheme.primary.copy(alpha = 0.58f)
                    actor.isNarrator && mode != TheaterComposerMode.PRIVATE -> scheme.primary.copy(alpha = 0.42f)
                    else -> neutralBorder
                }
                val fg = when {
                    selected && mode == TheaterComposerMode.PRIVATE -> scheme.primary
                    actor.isNarrator && mode != TheaterComposerMode.PRIVATE -> scheme.primary
                    else -> scheme.onSurface.copy(alpha = 0.92f)
                }
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(pillFill)
                        .border(0.65.dp, pillBorder, CircleShape)
                        .padding(start = 3.dp, end = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(actor.color.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            actor.isNarrator -> Icon(Icons.Rounded.Campaign, null, tint = Color.White, modifier = Modifier.size(11.dp))
                            actor.isHost -> Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(11.dp))
                            else -> Text(actor.glyph, style = InfinityTypography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                    if (selected && mode == TheaterComposerMode.PRIVATE) {
                        Icon(Icons.Rounded.Lock, null, tint = fg, modifier = Modifier.size(11.dp))
                    }
                    Text(
                        text = actor.name,
                        style = InfinityTypography.labelMedium,
                        color = fg,
                        fontWeight = if (selected || actor.isNarrator) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        if (mode == TheaterComposerMode.PRIVATE) {
            val settleFill = if (settleWorld) scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f) else neutralFill
            val settleBorder = if (settleWorld) scheme.primary.copy(alpha = 0.60f) else neutralBorder
            val settleFg = if (settleWorld) scheme.primary else scheme.onSurfaceVariant
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(settleFill)
                    .border(0.65.dp, settleBorder, CircleShape)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = settleFg, modifier = Modifier.size(12.dp))
                Text(
                    text = "世界结算",
                    style = InfinityTypography.labelMedium,
                    color = settleFg,
                    fontWeight = if (settleWorld) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(neutralFill)
                    .border(0.65.dp, neutralBorder, CircleShape)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$presentNpcCount 在场",
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ProtoV3ComposerDock(
    mode: TheaterComposerMode,
    placeholder: String,
    portraitLabel: String,
    contextProgress: Float,
    contextThreshold: Float = 0.80f,
    actors: List<ProtoV3Actor>,
    selectedIds: Set<String> = emptySet(),
    settleWorld: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val borderOverride = if (mode == TheaterComposerMode.PRIVATE) {
        BorderStroke(1.25.dp, scheme.primary.copy(alpha = 0.50f))
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProtoV3CastRibbon(
            mode = mode,
            actors = actors,
            selectedIds = selectedIds,
            settleWorld = settleWorld,
            presentNpcCount = 3,
        )
        ChatComposerIslandShell(
            text = "",
            placeholder = placeholder,
            onTextChange = {},
            canSubmit = false,
            onSubmit = {},
            isGenerating = false,
            borderOverride = borderOverride,
            runDockVisible = false,
            runDockSessionKey = "proto-v3",
            runDock = {},
        ) { material ->
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChatComposerToolChip(
                    icon = if (mode == TheaterComposerMode.PRIVATE) Icons.Rounded.Lock else Icons.Rounded.Forum,
                    label = if (mode == TheaterComposerMode.PRIVATE) "私聊" else "公开",
                    containerColor = material.chip,
                    selected = mode != TheaterComposerMode.PUBLIC,
                    showArrow = true,
                    onClick = {},
                )
                ChatComposerToolChip(
                    icon = Icons.Rounded.Portrait,
                    label = portraitLabel,
                    containerColor = material.chip,
                    selected = true,
                    showArrow = true,
                    onClick = {},
                )
            }
            // 与智能体会话 1:1 同款上下文占用圆环（替代原「玩家」芯片）
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .widthIn(min = 40.dp)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                ContextCircularIndicator(
                    progress = contextProgress,
                    color = if (contextProgress > contextThreshold) scheme.tertiary else scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(2.dp))
            GenerationStatusButton(
                status = GenerationStatus.IDLE,
                onSend = {},
                onStop = {},
                onDismissError = {},
                enabled = false,
                isModelSelected = true,
            )
        }
    }
}

@Composable
private fun ProtoV3NarratorTurn(
    text: String,
    eyebrowNote: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val ruleColor = scheme.outlineVariant.copy(alpha = 0.65f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val barWidth = 2.dp.toPx()
                val insetY = 3.dp.toPx()
                drawRoundRect(
                    color = ruleColor,
                    topLeft = Offset(0f, insetY),
                    size = Size(barWidth, (size.height - insetY * 2f).coerceAtLeast(barWidth)),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
            .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.Campaign, null, tint = scheme.onSurfaceVariant.copy(alpha = 0.82f), modifier = Modifier.size(13.dp))
            Text("旁白", style = InfinityTypography.labelMedium, color = scheme.onSurfaceVariant.copy(alpha = 0.85f), maxLines = 1, softWrap = false)
            if (eyebrowNote != null) {
                Text(" $InfinityMetaSeparator $eyebrowNote", style = InfinityTypography.labelSmall, color = scheme.outline, maxLines = 1, softWrap = false)
            }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun ProtoV3ActorTurn(
    actor: ProtoV3Actor,
    meta: String? = null,
    content: String,
    timestamp: String = "02:18",
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(26.dp).clip(CircleShape).background(actor.color.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(actor.glyph, style = InfinityTypography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
            Text(actor.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, maxLines = 1, softWrap = false)
            if (meta != null) {
                Text(meta, style = InfinityTypography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
        Text(content, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.ContentCopy, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Icon(Icons.Rounded.VolumeUp, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Icon(Icons.Rounded.Refresh, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Icon(Icons.Rounded.MoreHoriz, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Spacer(Modifier.weight(1f))
            Text(timestamp, style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.outline, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun ProtoV3TallCardBackdropAntiDistortionDemo(
    actor: ProtoV3Actor,
    content: String,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = rememberTheaterObsidianPalette()
    val scrimBase = if (palette.isDark) palette.card else scheme.surfaceContainerLowest

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = scrimBase,
        border = BorderStroke(0.75.dp, actor.color.copy(alpha = 0.28f)),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // 修复核心：映影立绘视口改为贴顶对齐 + 受控最大高度（280dp）+ 底部羽化，长卡片绝不纵向拉伸放大变形！
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxWidth(0.58f)
                    .widthIn(max = 240.dp)
                    .height(260.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(actor.color.copy(alpha = 0.34f), actor.color.copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.65f, size.height * 0.30f),
                            radius = size.maxDimension * 0.85f,
                        ),
                    )
                    // 模拟人物上半身自然比例剪影（头肩比例保持正常，不随 500dp 卡片拉长变形）
                    val cx = size.width * 0.62f
                    drawCircle(
                        color = actor.color.copy(alpha = 0.42f),
                        radius = size.width * 0.20f,
                        center = Offset(cx, size.height * 0.30f),
                    )
                    drawOval(
                        color = actor.color.copy(alpha = 0.30f),
                        topLeft = Offset(cx - size.width * 0.34f, size.height * 0.48f),
                        size = Size(size.width * 0.68f, size.height * 0.54f),
                    )
                    // 左缘水平羽化 + 底部垂直羽化自然融入长卡底色
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to scrimBase,
                            0.42f to scrimBase.copy(alpha = 0.72f),
                            1.0f to Color.Transparent,
                        ),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.62f to scrimBase.copy(alpha = 0.15f),
                            0.88f to scrimBase.copy(alpha = 0.78f),
                            1.0f to scrimBase,
                        ),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProtoV3ActorTurn(
                    actor = actor,
                    meta = "映影模式 · 贴顶受控视口",
                    content = content,
                    timestamp = "02:24",
                )
            }
        }
    }
}

private fun sampleTheaterTokenState(): ChatViewModel.TokenIndicatorState =
    ChatViewModel.TokenIndicatorState(
        used = 43_200,
        max = 128_000,
        systemTokens = 16_800,
        summaryTokens = 4_200,
        activeTokens = 17_400,
        ragTokens = 4_800,
        autoCompactionThreshold = 0.80,
        isGenerating = false,
        keepRecentTurns = 12,
        categories = listOf(
            ContextUsageCategory(
                id = "system_prompt",
                tokens = 16_800,
                children = listOf(
                    ContextUsageCategory("assistant_prompt", 4_100),
                    ContextUsageCategory("knowledge_catalog", 6_900),
                    ContextUsageCategory("status_board", 1_600),
                    ContextUsageCategory("history_summary", 4_200),
                ),
            ),
            ContextUsageCategory(
                id = "tool_definitions",
                tokens = 1_800,
                children = listOf(ContextUsageCategory("builtin", 1_800)),
            ),
            ContextUsageCategory(
                id = "conversation",
                tokens = 24_600,
                children = listOf(
                    ContextUsageCategory("user_body", 6_400),
                    ContextUsageCategory("assistant_body", 13_400),
                    ContextUsageCategory("memory", 2_600),
                    ContextUsageCategory("retrieval", 1_500),
                    ContextUsageCategory("knowledge_graph", 700),
                ),
            ),
        ),
    )

// =================================================================================================
// Frame 1: 外屏暗色公开态 — 顶栏独立跳转 + 旁白首位舞台条 + 纯净浮岛 + 上下文占用圆环
// =================================================================================================
@Preview(name = "01_OuterDarkPublicNarratorRibbon", widthDp = 360, heightDp = 780, showBackground = true, locale = "zh-rCN")
@Composable
internal fun TheaterV3_01_OuterDarkPublicNarratorRibbon() {
    ProtoV3HostTheme(dark = true) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 86.dp, bottom = 196.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item {
                    ProtoV3NarratorTurn(
                        text = "楼道铁门猛地震了一声，刺骨的雾气顺着门缝涌进出租屋。客厅吊灯闪烁两下，窗外那行半透明字样正缓缓染成暗绿色。",
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        UserMessageBubble(
                            message = Message(id = "u1", role = MessageRole.USER, content = "唐棠，先把直播关了，我去猫眼看一眼楼下。", createdAt = 0L),
                            fontSize = 15,
                            onCopy = {},
                        )
                    }
                }
                item {
                    ProtoV3ActorTurn(
                        actor = ProtoV3CastPublic[2],
                        meta = "紧张",
                        content = "「别、别开锁啊！」唐棠一把把泡面桶塞回茶几，手忙脚乱按熄手机屏幕，压低声音拉住你衣角，「刚才弹幕都在刷三楼楼梯间有黑影在爬，你别拿命硬凑猫眼！」",
                    )
                }
                item {
                    ProtoV3NarratorTurn(
                        eyebrowNote = "状态已结算",
                        text = "直播画面黑屏的瞬间，门外重物拖拽声忽然停在你们这层楼梯转角。防盗门猫眼的铜环泛起一层极薄的白霜。",
                    )
                }
            }
            Box(Modifier.align(Alignment.TopCenter)) {
                ProtoV3TopBar(
                    title = "全球游戏化：我的职业是唯一隐藏",
                    scheduling = "主持人控场",
                    lorebook = "降临日设定集",
                    externalCount = 2,
                    isDirectorView = false,
                    isSpoilerLocked = false,
                )
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                ProtoV3ComposerDock(
                    mode = TheaterComposerMode.PUBLIC,
                    placeholder = "向全场发言…",
                    portraitLabel = "融景",
                    contextProgress = 0.34f,
                    actors = ProtoV3CastPublic,
                )
            }
        }
    }
}

// =================================================================================================
// Frame 2: 外屏暗色 — 点击输入栏圆环弹出 1:1 智能体同款 ContextUsagePanel + 立即压缩
// =================================================================================================
@Preview(name = "02_OuterDarkContextPopover", widthDp = 360, heightDp = 780, showBackground = true, locale = "zh-rCN")
@Composable
internal fun TheaterV3_02_OuterDarkContextPopover() {
    ProtoV3HostTheme(dark = true) {
        val chrome = rememberFrostedChromeMaterial(FrostedChromeRole.FLOATING_INSPECTOR)
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 86.dp, bottom = 196.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item {
                    ProtoV3NarratorTurn(
                        text = "防盗门猫眼的铜环泛起一层极薄的白霜。走廊声控灯熄灭，黑暗中只剩下缓慢的刮擦声。",
                    )
                }
            }
            Box(Modifier.align(Alignment.TopCenter)) {
                ProtoV3TopBar(
                    title = "全球游戏化：我的职业是唯一隐藏",
                    scheduling = "主持人控场",
                    lorebook = "降临日设定集",
                    externalCount = 2,
                    isDirectorView = false,
                    isSpoilerLocked = false,
                )
            }
            // 轻微背景压暗 + 不透明深色浮卡（与 ChatScreen InfinityPopover 容器材质一致，绝不透字重叠）
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 164.dp)
                    .width(320.dp)
                    .heightIn(max = 500.dp),
                shape = RoundedCornerShape(20.dp),
                color = InfinityObsidianDialogContainer,
                border = chrome.border,
                shadowElevation = 16.dp,
            ) {
                ContextUsagePanel(
                    state = sampleTheaterTokenState(),
                    onManualSummary = {},
                    expandedSections = setOf("system_prompt", "conversation"),
                )
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                ProtoV3ComposerDock(
                    mode = TheaterComposerMode.PUBLIC,
                    placeholder = "向全场发言…",
                    portraitLabel = "融景",
                    contextProgress = 0.34f,
                    actors = ProtoV3CastPublic,
                )
            }
        }
    }
}

// =================================================================================================
// Frame 3: 外屏暗色私聊态 — 主持人首位舞台条 + 系统纯角色私聊回复（零状态卡、零越权推剧情）
// =================================================================================================
@Preview(name = "03_OuterDarkPrivateHostFirst", widthDp = 360, heightDp = 780, showBackground = true, locale = "zh-rCN")
@Composable
internal fun TheaterV3_03_OuterDarkPrivateHostFirst() {
    ProtoV3HostTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 86.dp, bottom = 196.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Lock, null, tint = scheme.primary, modifier = Modifier.size(11.dp))
                            Text("仅对 系统 可见", style = InfinityTypography.labelSmall, color = scheme.primary, maxLines = 1, softWrap = false)
                        }
                        UserMessageBubble(
                            message = Message(id = "u2", role = MessageRole.USER, content = "消耗 1 点权限点数，对我自己挂一个隐匿状态，能撑多久？", createdAt = 0L),
                            fontSize = 15,
                            onCopy = {},
                        )
                    }
                }
                item {
                    // 纯角色私聊回复：短小精炼、不输出原始【状态卡】、绝不越权推动客厅/楼道剧情
                    ProtoV3ActorTurn(
                        actor = ProtoV3CastPrivate[1],
                        meta = "私聊回复",
                        content = "【系统提示】指令已受理。已为你挂载临时效果「低存在感隐匿」，持续 10 分钟。\n提醒：在 Lv.5 绿级裂隙辐射区内，剧烈肢体接触或高声交谈会提前打断隐匿。当前剩余权限点数已同步更新至面板。",
                        timestamp = "02:20",
                    )
                }
                item {
                    // 仅当开启「世界结算」或手动点旁白时，才由主持人结算状态后交由旁白呈现在公开台面
                    ProtoV3NarratorTurn(
                        eyebrowNote = "世界结算 · 公开后果",
                        text = "空气在你肩侧轻轻扭曲了一瞬。几步外的唐棠下意识眨了眨眼，原本紧盯着你的视线微微失焦，像一时没找准你站在客厅的哪一侧。",
                    )
                }
            }
            Box(Modifier.align(Alignment.TopCenter)) {
                ProtoV3TopBar(
                    title = "全球游戏化：我的职业是唯一隐藏",
                    scheduling = "主持人控场",
                    lorebook = "降临日设定集",
                    externalCount = 2,
                    isDirectorView = false,
                    isSpoilerLocked = true,
                )
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                ProtoV3ComposerDock(
                    mode = TheaterComposerMode.PRIVATE,
                    placeholder = "对 系统 私聊（自动结算世界效果）…",
                    portraitLabel = "融景",
                    contextProgress = 0.36f,
                    actors = ProtoV3CastPrivate,
                    selectedIds = setOf("sys"),
                    settleWorld = true,
                )
            }
        }
    }
}

// =================================================================================================
// Frame 4: 外屏暗色 93% 磨砂抽屉设置页 — 视角 + 旁白模型 + RAG 召回条数 + 自动压缩 + 双期望字数
// =================================================================================================
@Preview(name = "04_OuterDarkSettingsTab", widthDp = 360, heightDp = 1140, showBackground = true, locale = "zh-rCN")
@Composable
internal fun TheaterV3_04_OuterDarkSettingsTab() {
    ProtoV3HostTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        val chrome = rememberFrostedChromeMaterial(FrostedChromeRole.PORTRAIT_DRAWER)
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.TopCenter)) {
                ProtoV3TopBar(
                    title = "全球游戏化：我的职业是唯一隐藏",
                    scheduling = "主持人控场",
                    lorebook = "降临日设定集",
                    externalCount = 2,
                    isDirectorView = false,
                    isSpoilerLocked = false,
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)))
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.93f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = Color.Transparent,
                border = chrome.border,
                shadowElevation = 14.dp,
            ) {
                Box(Modifier.fillMaxSize()) {
                    FrostedChromeBackdropLayer(
                        source = null,
                        material = chrome,
                        highlightHeight = 56.dp,
                        cornerRadius = 24.dp,
                        modifier = Modifier.matchParentSize(),
                    )
                    CompositionLocalProvider(LocalFrostedChromeMaterial provides chrome) {
                        Column(Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.width(36.dp).height(4.dp).background(InfinityPureWhite.copy(alpha = 0.24f), CircleShape))
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // 1. 阅读视角（从输入浮岛迁入房间设置）
                                ProtoV3SectionLabel("阅读视角")
                                InfinitySegmentedControl(
                                    segments = listOf(
                                        InfinitySegment("PLAYER", "玩家视角"),
                                        InfinitySegment("DIRECTOR", "导演视角"),
                                    ),
                                    selected = "PLAYER",
                                    onSelect = {},
                                    fillWidth = true,
                                    compact = true,
                                )

                                // 2. 模型与立绘（含新增旁白独立模型）
                                ProtoV3SectionLabel("模型与立绘")
                                BettboxListGroup {
                                    ProtoV3SelectRow(Icons.Rounded.SmartToy, "房间默认模型", "Qwen3.8 Flash Next")
                                    InfinityGroupDivider()
                                    ProtoV3SelectRow(Icons.Rounded.Campaign, "旁白专用模型", "跟随房间")
                                    InfinityGroupDivider()
                                    ProtoV3SelectRow(Icons.Rounded.Portrait, "立绘展示模式", "融景沉浸")
                                }

                                // 3. 记忆、RAG 与自动压缩（彻底取消 4K/16K/40K 人工封顶）
                                ProtoV3SectionLabel("记忆、RAG 与自动压缩")
                                BettboxListGroup {
                                    InfinityStepperSetting(
                                        title = "RAG 召回条数",
                                        description = "记忆、资料与语义世界书",
                                        value = "8 条",
                                        onDecrease = {},
                                        onIncrease = {},
                                    )
                                    InfinityGroupDivider()
                                    InfinityStepperSetting(
                                        title = "自动压缩阈值",
                                        description = "超模型窗口占比自动压缩",
                                        value = "80%",
                                        onDecrease = {},
                                        onIncrease = {},
                                    )
                                    InfinityGroupDivider()
                                    InfinityStepperSetting(
                                        title = "保留最近原文",
                                        description = "压缩保留的近期对话条数",
                                        value = "12 条",
                                        onDecrease = {},
                                        onIncrease = {},
                                    )
                                    InfinityGroupDivider()
                                    ProtoV3SwitchRow("剧场语义记忆（RAG）", "按向量召回历史记忆与设定", true)
                                    InfinityGroupDivider()
                                    ProtoV3SwitchRow("自动提取剧情图谱", "按分支增量维护人物与线索", true)
                                }

                                // 4. 发言篇幅引导（软约束，宽范围 Slider，角色与旁白独立可配）
                                ProtoV3SectionLabel("发言篇幅引导（软约束）")
                                BettboxListGroup {
                                    ProtoV3WordTargetSliderRow(
                                        title = "角色发言期望字数",
                                        value = 300,
                                        maxWords = 2000,
                                        maxLabel = "2000 字",
                                    )
                                    InfinityGroupDivider()
                                    ProtoV3WordTargetSliderRow(
                                        title = "旁白推进期望字数",
                                        value = 600,
                                        maxWords = 3000,
                                        maxLabel = "3000 字",
                                    )
                                }
                            }
                            HorizontalDivider(color = chrome.edgeDivider.copy(alpha = chrome.edgeDivider.alpha * 0.7f))
                            ProtoV3DrawerBottomBar(active = TheaterInspectorTab.SETTINGS)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoV3SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun ProtoV3SelectRow(icon: ImageVector, title: String, value: String) {
    InfinitySettingsRowLayout(
        title = title,
        subtitle = value,
        subtitleMaxLines = 1,
        singleLineTitle = true,
        icon = icon,
    ) {
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProtoV3SwitchRow(title: String, subtitle: String, checked: Boolean) {
    InfinitySettingsRowLayout(
        title = title,
        subtitle = subtitle,
        subtitleMaxLines = 1,
        singleLineTitle = true,
    ) {
        InfinitySwitch(checked = checked, onCheckedChange = {})
    }
}

@Composable
private fun ProtoV3WordTargetSliderRow(
    title: String,
    value: Int,
    maxWords: Int,
    maxLabel: String,
) {
    val scheme = MaterialTheme.colorScheme
    val valueText = if (value <= 0) "不限" else "约 $value 字"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = valueText,
                style = InfinityTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = if (value <= 0) scheme.onSurfaceVariant else scheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
        InfinitySlider(
            value = value.toFloat(),
            onValueChange = {},
            valueRange = 0f..maxWords.toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "不限",
                style = InfinityTypography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = maxLabel,
                style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ProtoV3DrawerBottomBar(active: TheaterInspectorTab) {
    val scheme = MaterialTheme.colorScheme
    val chrome = LocalFrostedChromeMaterial.current
    val items = listOf(
        TheaterInspectorTab.STATE to (Icons.Rounded.Dashboard to "状态"),
        TheaterInspectorTab.CAST to (Icons.Rounded.Groups to "演员"),
        TheaterInspectorTab.STUDIO to (Icons.Rounded.AutoAwesome to "画室"),
        TheaterInspectorTab.GRAPH to (Icons.Rounded.Hub to "图谱"),
        TheaterInspectorTab.SETTINGS to (Icons.Rounded.Tune to "设置"),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEach { (tab, pair) ->
                val selected = tab == active
                Surface(
                    shape = InfinityShapeTokens.Medium,
                    color = if (selected) (chrome?.innerCard ?: scheme.surfaceContainerHigh) else Color.Transparent,
                    border = if (selected) chrome?.innerCardBorder else null,
                ) {
                    Row(
                        modifier = Modifier.height(40.dp).padding(horizontal = if (selected) 12.dp else 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(pair.first, null, tint = if (selected) scheme.onSurface else scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        if (selected) {
                            Text(pair.second, style = InfinityTypography.labelLarge, color = scheme.onSurface, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
    }
}

// =================================================================================================
// Frame 5: 外屏浅色导演视角提示 + 映影长卡片立绘防变形验证
// =================================================================================================
@Preview(name = "05_OuterLightDirectorAndBackdropFix", widthDp = 360, heightDp = 780, showBackground = true, locale = "zh-rCN")
@Composable
internal fun TheaterV3_05_OuterLightDirectorAndBackdropFix() {
    ProtoV3HostTheme(dark = false) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 86.dp, bottom = 196.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    ProtoV3TallCardBackdropAntiDistortionDemo(
                        actor = ProtoV3CastPublic[1],
                        content = "【系统提示】权限列表校验完毕。\n\n1. 洞察（被动）：可读取目标基础职业、等级与当前负面状态，不消耗权限点数。\n2. 发布任务（1 点）：向单一目标或小范围发布真实任务，完成后按系统规则发放经验与掉落。\n3. 数值修正（1 点）：对可见面板中的单条基础数值施加临时增幅或压制，持续 10 分钟。\n4. 踢出 / 封号（2–3 点）：强制中断目标本次降临映射，但会立刻抬升全球平衡性修正读数。\n\n备注：即便角色单条回复多达十余行，右侧映影立绘也严格锁定贴顶 260dp 视口并在底部平滑羽化，不再随卡片高度纵向拉伸裁切变形。",
                    )
                }
            }
            Box(Modifier.align(Alignment.TopCenter)) {
                ProtoV3TopBar(
                    title = "全球游戏化：我的职业是唯一隐藏",
                    scheduling = "主持人控场",
                    lorebook = "降临日设定集",
                    externalCount = 0,
                    isDirectorView = true,
                    isSpoilerLocked = false,
                )
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                ProtoV3ComposerDock(
                    mode = TheaterComposerMode.PUBLIC,
                    placeholder = "向全场发言…",
                    portraitLabel = "映影",
                    contextProgress = 0.84f,
                    actors = ProtoV3CastPublic,
                )
            }
        }
    }
}
