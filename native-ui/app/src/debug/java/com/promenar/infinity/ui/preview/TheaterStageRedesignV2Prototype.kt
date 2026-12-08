package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.ui.chat.AssistantActionRow
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ChatComposerToolChip
import com.promenar.infinity.ui.chat.ComposerIslandHorizontalPadding
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.ReadAloudPhase
import com.promenar.infinity.ui.chat.UserMessageBubble
import com.promenar.infinity.ui.chat.components.RunDockLabel
import com.promenar.infinity.ui.chat.components.RunDockRow
import com.promenar.infinity.ui.chat.components.RunDockTone
import com.promenar.infinity.ui.chat.components.RunDockUiState
import com.promenar.infinity.ui.chat.composerIslandMaterial
import com.promenar.infinity.ui.common.FrostedChromeBackdropLayer
import com.promenar.infinity.ui.common.FrostedChromeRole
import com.promenar.infinity.ui.common.FrostedTopBar
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.common.rememberBackdropSource
import com.promenar.infinity.ui.common.rememberFrostedChromeMaterial
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.theaterActorAccent
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 高保真视觉原型 · theater-stage-rebuild-v1
// 以 ChatScreen.kt 完整前端体系为母版，彻底推倒旧剧场会话页，重新设计剧场舞台会话体验：
// 1. 顶栏 1:1 复刻 ChatTopBar（FrostedTopBar + Material3 TopAppBar + 极简排版状态副行 + PanelHubButton）
// 2. 浮岛 1:1 还原纯净 ChatComposerIslandShell：零内部割裂白线！
//    点名/私聊/结算世界效果统一收口为浮岛外上方单行轻透舞台条（无双排演员重复）；
//    生成态直接接入 ChatScreen 同款 RunDockRow + ComposerDockStrip 细灯带 + 点阵波形屏
// 3. 消息流对齐 PipelineBubble 开放排版本体：无杂乱彩色外框徽章、极简内联检定条与出场线索、
//    原生 UserMessageBubble + AssistantActionRow（行内和谐集成 < 1/2 > 分支切换）
// 4. 检视器 1:1 复刻 ChatInspector 三形态体系：竖屏 93% 熏黑毛玻璃上滑抽屉 + 宽屏 20dp 悬浮分栏卡
// =================================================================================================

private data class ProtoCastSeat(
    val id: String,
    val name: String,
    val isHost: Boolean = false,
    val roleHint: String = "",
    val colorHex: String? = null,
    val present: Boolean = true,
)

private enum class ProtoStageTab(val label: String, val icon: ImageVector) {
    STATE("状态", Icons.Rounded.Dashboard),
    CAST("演员", Icons.Rounded.Groups),
    GRAPH("图谱", Icons.Rounded.Hub),
    SETTINGS("设置", Icons.Rounded.Tune),
}

private enum class ProtoComposerMode { PUBLIC, PRIVATE, NARRATOR }

private val SampleCast = listOf(
    ProtoCastSeat(id = "host", name = "主持人", isHost = true, roleHint = "戏外规则与世界状态"),
    ProtoCastSeat(id = "sys", name = "系统", colorHex = "#10B981", roleHint = "降临日规则终端"),
    ProtoCastSeat(id = "tang", name = "唐棠", colorHex = "#F59E0B", roleHint = "前排同学 · 弓箭手"),
    ProtoCastSeat(id = "zhou", name = "周野", colorHex = "#EF4444", roleHint = "体育委员 · 狂战士"),
)

@Composable
private fun ProtoThemeHost(
    dark: Boolean,
    streaming: Boolean = false,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = dark,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        val motion = rememberGenerationMotion(
            phase = if (streaming) GenerationMotionPhase.STREAM else null,
            retry = null,
            outputTokens = if (streaming) 180f else 0f,
        )
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            LocalInfinityMotionStyles provides InfinityMotionStyles(surface = ComposerSurfaceStyle.FROSTED),
            LocalGenerationMotion provides motion,
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProtoStageTopBar(
    title: String,
    scrolled: Boolean,
    streaming: Boolean,
    wideInspectorMode: Boolean,
    backgroundRunning: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val topBarChrome = rememberFrostedChromeMaterial(FrostedChromeRole.TOP_BAR)
    val backdrop = rememberBackdropSource(enabled = false)
    val statusScroll = rememberScrollState()

    FrostedTopBar(
        source = backdrop,
        bottomEdgeAlpha = if (scrolled) 1f else 0f,
    ) {
        Box {
            TopAppBar(
                expandedHeight = 64.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    InfinityBackButton(onClick = {})
                },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        InfinityHeaderTitle(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalFadingEdges(statusScroll)
                                .horizontalScroll(statusScroll),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val metaStyle = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum")
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "主持人控场",
                                style = metaStyle,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(" $InfinityMetaSeparator ", style = metaStyle, color = scheme.outline, maxLines = 1, softWrap = false)
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "降临日设定集",
                                style = metaStyle,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(" $InfinityMetaSeparator ", style = metaStyle, color = scheme.outline, maxLines = 1, softWrap = false)
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = domain.warning,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "防剧透锁",
                                style = metaStyle,
                                color = domain.warning,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                },
                actions = {
                    if (!wideInspectorMode && streaming) {
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = "锁定触摸",
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenLockPortrait,
                                contentDescription = null,
                                tint = scheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (!wideInspectorMode) {
                        Box(
                            modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.Rounded.SpaceDashboard,
                                    contentDescription = "剧场检视器",
                                    tint = scheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (backgroundRunning) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .size(8.dp)
                                            .background(scheme.primary, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                    InfinityIconButton(
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                        contentDescription = "更多选项",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = null,
                            tint = scheme.onSurface,
                        )
                    }
                },
            )
            if (scrolled) {
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = topBarChrome.edgeDivider,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/**
 * 浮岛外上方的单行统一舞台条：
 * - 公开模式：轻透点名胶囊 + 右侧在场人数；点按即点名或唤起发言，绝不塞进浮岛内部、绝不画割裂横线。
 * - 私聊模式：同一条无缝切换为私聊接收者多选 + 「结算世界效果」开关芯片（绝不出现两排重复角色）。
 */
@Composable
private fun ProtoStageCastRibbon(
    cast: List<ProtoCastSeat>,
    mode: ProtoComposerMode,
    selectedIds: Set<String>,
    settleWorldEffects: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val scroll = rememberScrollState()
    val neutralFill = if (dark) InfinityObsidianGlassTint.copy(alpha = 0.86f) else InfinityPureWhite.copy(alpha = 0.92f)
    val neutralBorder = if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.55f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalFadingEdges(scroll)
                .horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            cast.forEach { seat ->
                val selected = seat.id in selectedIds
                val accent = theaterActorAccent(seat.id, seat.colorHex, isGm = seat.isHost)
                val pillFill = when {
                    selected && mode == ProtoComposerMode.PRIVATE -> scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f)
                    selected -> accent.copy(alpha = if (dark) 0.24f else 0.14f)
                    else -> neutralFill
                }
                val pillBorder = when {
                    selected && mode == ProtoComposerMode.PRIVATE -> scheme.primary.copy(alpha = 0.58f)
                    selected -> accent.copy(alpha = 0.55f)
                    else -> neutralBorder
                }
                val textColor = when {
                    selected && mode == ProtoComposerMode.PRIVATE -> scheme.primary
                    selected -> accent
                    else -> scheme.onSurface.copy(alpha = 0.90f)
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
                    TheaterActorAvatar(
                        name = seat.name,
                        avatarColor = seat.colorHex,
                        seed = seat.id,
                        isGm = seat.isHost,
                        size = 18.dp,
                    )
                    if (selected && mode == ProtoComposerMode.PRIVATE) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    Text(
                        text = seat.name,
                        style = InfinityTypography.labelMedium,
                        color = textColor,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        if (mode == ProtoComposerMode.PRIVATE) {
            // 私聊态右缘固定锚定「世界结算」开关胶囊：无论房间角色再多，一触可达不滚出屏幕
            val settleFill = if (settleWorldEffects) {
                scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f)
            } else {
                neutralFill
            }
            val settleBorder = if (settleWorldEffects) {
                scheme.primary.copy(alpha = 0.60f)
            } else {
                neutralBorder
            }
            val settleFg = if (settleWorldEffects) scheme.primary else scheme.onSurfaceVariant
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
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = settleFg,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "世界结算",
                    style = InfinityTypography.labelMedium,
                    color = settleFg,
                    fontWeight = if (settleWorldEffects) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            Text(
                text = "${cast.size} 在场",
                style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ProtoQuickChoicesBar(choices: List<String>) {
    if (choices.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val scroll = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalFadingEdges(scroll)
            .horizontalScroll(scroll)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        choices.forEach { choice ->
            Surface(
                shape = CircleShape,
                color = if (dark) InfinityObsidianGlassTint.copy(alpha = 0.86f) else InfinityPureWhite.copy(alpha = 0.92f),
                border = BorderStroke(
                    0.65.dp,
                    if (dark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.55f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = choice,
                        style = InfinityTypography.labelMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoStageComposer(
    mode: ProtoComposerMode,
    draftText: String,
    selectedIds: Set<String>,
    settleWorldEffects: Boolean,
    streaming: Boolean,
    streamingLabel: String = "",
    quickChoices: List<String> = emptyList(),
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val borderOverride = when (mode) {
        ProtoComposerMode.PRIVATE -> BorderStroke(1.25.dp, scheme.primary.copy(alpha = 0.50f))
        ProtoComposerMode.NARRATOR -> BorderStroke(1.25.dp, domain.warning.copy(alpha = 0.45f))
        ProtoComposerMode.PUBLIC -> null
    }
    val placeholder = when (mode) {
        ProtoComposerMode.PUBLIC -> "向全场发言..."
        ProtoComposerMode.PRIVATE -> if (settleWorldEffects) "私聊 系统（结算世界效果）..." else "私聊 系统..."
        ProtoComposerMode.NARRATOR -> "写入旁白或场景转场..."
    }
    val modeLabel = when (mode) {
        ProtoComposerMode.PUBLIC -> "公开"
        ProtoComposerMode.PRIVATE -> "私聊"
        ProtoComposerMode.NARRATOR -> "旁白"
    }
    val modeIcon = when (mode) {
        ProtoComposerMode.PUBLIC -> Icons.Rounded.Forum
        ProtoComposerMode.PRIVATE -> Icons.Rounded.Lock
        ProtoComposerMode.NARRATOR -> Icons.Rounded.AutoAwesome
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ComposerIslandHorizontalPadding)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!streaming && quickChoices.isNotEmpty()) {
            ProtoQuickChoicesBar(quickChoices)
        }
        // 生成进行中自动平滑收起外部点名条，让 RunDock 点阵波形屏与流式正文完全无遮挡、零叠字
        if (!streaming) {
            ProtoStageCastRibbon(
                cast = SampleCast,
                mode = mode,
                selectedIds = selectedIds,
                settleWorldEffects = settleWorldEffects,
            )
        }
        // 纯净 1:1 ChatComposerIslandShell：零内部割裂横线！运行态自动滑出 RunDockRow + ComposerDockStrip 细灯带
        ChatComposerIslandShell(
            text = draftText,
            placeholder = placeholder,
            onTextChange = {},
            canSubmit = draftText.isNotBlank() && !streaming,
            onSubmit = {},
            isGenerating = streaming,
            borderOverride = borderOverride,
            runDockVisible = streaming,
            runDock = {
                RunDockRow(
                    state = RunDockUiState(
                        tone = RunDockTone.RUNNING,
                        label = RunDockLabel.Step(streamingLabel.ifBlank { "唐棠 正在回应" }),
                    ),
                    onOpen = {},
                    startedAt = null,
                )
            },
        ) { material ->
            val toolScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalFadingEdges(toolScroll)
                    .horizontalScroll(toolScroll),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChatComposerToolChip(
                    icon = modeIcon,
                    label = modeLabel,
                    containerColor = material.chip,
                    selected = mode != ProtoComposerMode.PUBLIC,
                    showArrow = true,
                    onClick = {},
                )
                ChatComposerToolChip(
                    icon = Icons.Rounded.VisibilityOff,
                    label = "玩家",
                    containerColor = material.chip,
                    selected = false,
                    showArrow = false,
                    onClick = {},
                )
                ChatComposerToolChip(
                    icon = Icons.Rounded.Wallpaper,
                    label = "融景",
                    containerColor = material.chip,
                    selected = true,
                    showArrow = true,
                    onClick = {},
                )
            }
            Spacer(Modifier.width(6.dp))
            GenerationStatusButton(
                status = if (streaming) GenerationStatus.RECEIVING else GenerationStatus.IDLE,
                onSend = {},
                onStop = {},
                onDismissError = {},
                enabled = draftText.isNotBlank(),
                isModelSelected = true,
            )
        }
    }
}

@Composable
private fun ProtoEditorialActorMessage(
    seat: ProtoCastSeat,
    metaSegments: List<String>,
    body: String,
    timestamp: String,
    diceSummary: Pair<String, Boolean>? = null,
    presenceNote: String? = null,
    branchLabel: String? = null,
    isPrivateReply: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = theaterActorAccent(seat.id, seat.colorHex, isGm = seat.isHost)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (presenceNote != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    contentDescription = null,
                    tint = domain.success,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = presenceNote,
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 极简杂志式角色栏头：26dp 头像 + 名称 + 静默排版元信息（零边框标签噪点）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TheaterActorAvatar(
                name = seat.name,
                avatarColor = seat.colorHex,
                seed = seat.id,
                isGm = seat.isHost,
                size = 26.dp,
            )
            Text(
                text = seat.name,
                style = InfinityTypography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
            if (isPrivateReply) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(12.dp),
                )
            }
            if (metaSegments.isNotEmpty()) {
                InfinityMetaLine(
                    segments = metaSegments,
                    style = InfinityTypography.labelSmall,
                    color = if (isPrivateReply) scheme.primary.copy(alpha = 0.86f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        // 检定微条：对齐 ChatScreen InlineToolRow 极简细竖线语汇
        if (diceSummary != null) {
            val (label, ok) = diceSummary
            val tone = if (ok) domain.success else scheme.error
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
                    imageVector = Icons.Rounded.Casino,
                    contentDescription = null,
                    tint = tone,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 开放式无框阅读正文（1:1 PipelineBubble 阅读排版）
        MarkdownText(
            markdown = body,
            fontSize = 15,
            compactSpacing = false,
            modifier = Modifier.fillMaxWidth(),
        )

        // 1:1 复用智能体会话页 AssistantActionRow + 行内和谐融入分支切换
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                AssistantActionRow(
                    modelDisplayName = "",
                    timestamp = timestamp,
                    isGenerating = false,
                    onCopy = {},
                    onReadAloud = {},
                    readAloudPhase = ReadAloudPhase.IDLE,
                    onRegenerate = {},
                    onSelectText = {},
                    onEdit = {},
                    onDelete = {},
                    animateVisibility = false,
                )
            }
            if (branchLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = branchLabel,
                        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoStreamingActorMessage(
    seat: ProtoCastSeat,
    elapsed: String,
    streamingBody: String,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = theaterActorAccent(seat.id, seat.colorHex, isGm = seat.isHost)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TheaterActorAvatar(
                name = seat.name,
                avatarColor = seat.colorHex,
                seed = seat.id,
                isGm = seat.isHost,
                size = 26.dp,
                highlighted = true,
            )
            Text(
                text = seat.name,
                style = InfinityTypography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
            InfinityMetaLine(
                segments = listOf("回应中", elapsed),
                style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        MarkdownText(
            markdown = streamingBody,
            isStreaming = true,
            fontSize = 15,
            compactSpacing = false,
            modifier = Modifier.fillMaxWidth(),
        )
        GenerationDots()
    }
}

@Composable
private fun ProtoStageBody(
    mode: ProtoComposerMode,
    streaming: Boolean,
    wideInspectorMode: Boolean,
    showDrawerOverlay: Boolean,
    drawerTab: ProtoStageTab = ProtoStageTab.CAST,
    dockedTab: ProtoStageTab = ProtoStageTab.STATE,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                ProtoStageTopBar(
                    title = "全球游戏化：我的职业是唯一隐藏",
                    scrolled = true,
                    streaming = streaming,
                    wideInspectorMode = wideInspectorMode,
                    backgroundRunning = true,
                )
            },
        ) { padding ->
            val topInset = padding.calculateTopPadding()
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    // 舞台消息流（1:1 ChatScreen 限宽阅读列 + 全高穿透至毛玻璃顶栏与输入浮岛后方）
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = if (streaming) 1 else 0,
                    )
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = InfinitySpacing.ChatMaxWidth)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = InfinitySpacing.ChatHorizontal,
                            end = InfinitySpacing.ChatHorizontal,
                            top = topInset + 12.dp,
                            bottom = if (streaming) 204.dp else 196.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        if (mode == ProtoComposerMode.PRIVATE) {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = "私聊 · 系统",
                                            style = InfinityTypography.labelSmall,
                                            color = scheme.primary,
                                        )
                                    }
                                    UserMessageBubble(
                                        message = Message(
                                            id = "u-priv",
                                            role = MessageRole.USER,
                                            content = "立刻消耗 1 点因果点，把走廊尽头那扇安全门的门锁强行改写为「已开启」。",
                                            createdAt = 1_765_209_600_000L,
                                        ),
                                        fontSize = 15,
                                    )
                                }
                            }
                            item {
                                ProtoEditorialActorMessage(
                                    seat = SampleCast[1],
                                    metaSegments = listOf("仅你可见"),
                                    isPrivateReply = true,
                                    body = "【指令确认】已扣除 `因果点 -1`（剩余 2）。门锁词条改写请求已提交至世界规则层，将在公开场景同步生效。",
                                    timestamp = "00:41",
                                )
                            }
                            item {
                                ProtoEditorialActorMessage(
                                    seat = SampleCast[0],
                                    metaSegments = listOf("戏外主持", "世界效果已结算"),
                                    diceSummary = "规则检定 · 门禁覆写成功" to true,
                                    body = "走廊尽头突然响起一声清脆的电子落锁弹开声，红色门禁灯毫无征兆地转绿。唐棠和周野同时回头望去，却没人察觉究竟是谁触发了开关。",
                                    timestamp = "00:41",
                                )
                            }
                        } else {
                            item {
                                ProtoEditorialActorMessage(
                                    seat = SampleCast[0],
                                    metaSegments = listOf("戏外主持"),
                                    body = "八点整，整座教学楼上空降下淡蓝色全息网格。每个人头顶都浮现出半透明的白色等级数字——唯独你的视野左下角，多出一行只有自己可见的暗金色字迹。",
                                    timestamp = "00:39",
                                )
                            }
                            item {
                                UserMessageBubble(
                                    message = Message(
                                        id = "u-1",
                                        role = MessageRole.USER,
                                        content = "压低声音问唐棠，她能看到我头顶的职业标识吗？同时悄悄打开自己的隐藏面板。",
                                        createdAt = 1_765_209_600_000L,
                                    ),
                                    fontSize = 15,
                                )
                            }
                            item {
                                ProtoEditorialActorMessage(
                                    seat = SampleCast[2],
                                    metaSegments = listOf("紧张"),
                                    presenceNote = "主持人安排唐棠登场",
                                    diceSummary = "察觉检定 1d20+2 = 16 · 成功" to true,
                                    body = "唐棠紧紧攥着课桌边缘，指节泛白，偏过头看了你两秒，声音压得极低：“空的……你头顶只有 Lv.1，职业栏是一片马赛克。先别出声，周野已经往走廊冲出去了。”",
                                    timestamp = "00:40",
                                    branchLabel = "1 / 2",
                                )
                            }
                            if (streaming) {
                                item {
                                    ProtoStreamingActorMessage(
                                        seat = SampleCast[3],
                                        elapsed = "0:06",
                                        streamingBody = "周野一脚踹开后门，走廊里灌进带着臭氧味的冷风，他反手抓起门边的消防斧回头喊道：“都别愣着了，楼梯口刷怪了——”",
                                    )
                                }
                            }
                        }
                    }

                    // 底部悬浮输入区（纯净 ChatComposerIslandShell + 外部轻透舞台条）
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = InfinitySpacing.ChatMaxWidth)
                            .fillMaxWidth(),
                    ) {
                        ProtoStageComposer(
                            mode = mode,
                            draftText = if (mode == ProtoComposerMode.PRIVATE) "" else "",
                            selectedIds = if (mode == ProtoComposerMode.PRIVATE) setOf("sys") else emptySet(),
                            settleWorldEffects = mode == ProtoComposerMode.PRIVATE,
                            streaming = streaming,
                            streamingLabel = "周野 正在回应 · 0:06",
                            quickChoices = if (mode == ProtoComposerMode.PUBLIC && !streaming) {
                                listOf("立刻跟上周野查看楼梯口", "先拉住唐棠核对隐藏面板")
                            } else {
                                emptyList()
                            },
                        )
                    }
                }

                // 宽屏展开态：1:1 复刻 ChatInspectorCard（20dp 独立圆角浮卡 + 底栏可展开页签轨）
                if (wideInspectorMode) {
                    ProtoWideInspectorCard(
                        selectedTab = dockedTab,
                        modifier = Modifier
                            .padding(top = topInset + 8.dp, end = 8.dp, bottom = 8.dp)
                            .width(340.dp)
                            .fillMaxHeight(),
                    )
                }
            }
        }

        // 竖屏形态：1:1 复刻 ChatPortraitObsidianDrawer（93% 同窗口熏黑毛玻璃上滑抽屉）
        if (showDrawerOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.scrim.copy(alpha = if (dark) 0.56f else 0.22f)),
            )
            ProtoPortraitInspectorDrawer(
                selectedTab = drawerTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.90f),
            )
        }
    }
}

@Composable
private fun ProtoInspectorBottomBar(
    selectedTab: ProtoStageTab,
    wideMode: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val chrome = LocalFrostedChromeMaterial.current
    val dividerColor = chrome?.edgeDivider?.let { it.copy(alpha = it.alpha * 0.7f) }
        ?: scheme.outlineVariant.copy(alpha = 0.6f)

    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = dividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ProtoStageTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Surface(
                        shape = InfinityShapeTokens.Medium,
                        color = if (selected) (chrome?.innerCard ?: scheme.surfaceContainerHigh) else Color.Transparent,
                        border = if (selected) chrome?.innerCardBorder else null,
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .padding(horizontal = if (selected) 12.dp else 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            if (selected) {
                                Text(
                                    text = tab.label,
                                    style = InfinityTypography.labelLarge,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(20.dp)
                    .background(dividerColor.copy(alpha = dividerColor.alpha * 0.8f)),
            )
            if (wideMode) {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = "加宽检视器",
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = "收起检视器",
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                    )
                }
            } else {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = "关闭抽屉",
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoWideInspectorCard(
    selectedTab: ProtoStageTab,
    modifier: Modifier = Modifier,
) {
    val chrome = rememberFrostedChromeMaterial(FrostedChromeRole.DOCKED_INSPECTOR)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = chrome.container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = chrome.border,
        shadowElevation = 4.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            FrostedChromeBackdropLayer(
                source = null,
                material = chrome,
                highlightHeight = 56.dp,
                cornerRadius = 20.dp,
                modifier = Modifier.matchParentSize(),
            )
            CompositionLocalProvider(LocalFrostedChromeMaterial provides chrome) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        ProtoInspectorTabBody(selectedTab)
                    }
                    ProtoInspectorBottomBar(selectedTab = selectedTab, wideMode = true)
                }
            }
        }
    }
}

@Composable
private fun ProtoPortraitInspectorDrawer(
    selectedTab: ProtoStageTab,
    modifier: Modifier = Modifier,
) {
    val chrome = rememberFrostedChromeMaterial(FrostedChromeRole.PORTRAIT_DRAWER)
    val dark = MaterialTheme.infinityDomainColors.isDark
    val drawerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Surface(
        modifier = modifier,
        shape = drawerShape,
        color = chrome.container,
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp),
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
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        ProtoInspectorTabBody(selectedTab)
                    }
                    ProtoInspectorBottomBar(selectedTab = selectedTab, wideMode = false)
                }
            }
        }
    }
}

@Composable
private fun ProtoInspectorTabBody(tab: ProtoStageTab) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val chrome = LocalFrostedChromeMaterial.current
    val cardColor = chrome?.innerCard ?: InfinityObsidianDialogContainer
    val cardBorder = chrome?.innerCardBorder ?: BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (tab) {
            ProtoStageTab.STATE -> {
                Text(
                    text = "世界与角色状态",
                    style = InfinityTypography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Surface(
                    shape = InfinityShapeTokens.Large,
                    color = cardColor,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("世界态势", style = InfinityTypography.titleSmall, color = scheme.onSurface, modifier = Modifier.weight(1f))
                            Text("降临日 · 08:04", style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text("秩序崩解度", style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                Text("34 / 100", style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.primary)
                            }
                            InfinityLinearProgressIndicator(progress = { 0.34f }, modifier = Modifier.fillMaxWidth())
                        }
                        Row(Modifier.fillMaxWidth()) {
                            Text("当前区域", style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("综合教学楼 3F", style = InfinityTypography.bodySmall, color = scheme.onSurface)
                        }
                    }
                }
                Surface(
                    shape = InfinityShapeTokens.Large,
                    color = cardColor,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("主角面板", style = InfinityTypography.titleSmall, color = scheme.onSurface)
                        Row(Modifier.fillMaxWidth()) {
                            Text("隐藏职业", style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("规则改写者 · Lv.1", style = InfinityTypography.bodySmall, color = domain.warning)
                        }
                        Row(Modifier.fillMaxWidth()) {
                            Text("因果点", style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("2 点", style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurface)
                        }
                    }
                }
            }
            ProtoStageTab.CAST -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("本场演员", style = InfinityTypography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                        Text("4 位在场 · 1 戏外主持 + 3 剧中角色", style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    InfinityButton(
                        text = "添加角色",
                        onClick = {},
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.PersonAdd,
                    )
                }
                SampleCast.forEach { seat ->
                    Surface(
                        shape = InfinityShapeTokens.Large,
                        color = cardColor,
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TheaterActorAvatar(
                                name = seat.name,
                                avatarColor = seat.colorHex,
                                seed = seat.id,
                                isGm = seat.isHost,
                                size = 34.dp,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = seat.name,
                                    style = InfinityTypography.titleSmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = seat.roleHint,
                                    style = InfinityTypography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            InfinityButton(
                                text = if (seat.isHost) "模型设置" else "配置",
                                onClick = {},
                                variant = InfinityButtonVariant.Outline,
                                size = InfinityButtonSize.Compact,
                            )
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Preview(name = "01 外屏深色 · 公开态纯净浮岛与外部舞台条", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun TheaterStageV2_01_OuterDarkPublic() {
    ProtoThemeHost(dark = true) {
        ProtoStageBody(
            mode = ProtoComposerMode.PUBLIC,
            streaming = false,
            wideInspectorMode = false,
            showDrawerOverlay = false,
        )
    }
}

@Preview(name = "02 外屏深色 · 私聊单排切换与世界结算", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun TheaterStageV2_02_OuterDarkPrivateAndSettle() {
    ProtoThemeHost(dark = true) {
        ProtoStageBody(
            mode = ProtoComposerMode.PRIVATE,
            streaming = false,
            wideInspectorMode = false,
            showDrawerOverlay = false,
        )
    }
}

@Preview(name = "03 外屏深色 · 生成态 RunDock 点阵屏与灯带", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun TheaterStageV2_03_OuterDarkStreamingRunDock() {
    ProtoThemeHost(dark = true, streaming = true) {
        ProtoStageBody(
            mode = ProtoComposerMode.PUBLIC,
            streaming = true,
            wideInspectorMode = false,
            showDrawerOverlay = false,
        )
    }
}

@Preview(name = "04 外屏深色 · 93% 熏黑毛玻璃上滑检视抽屉", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun TheaterStageV2_04_OuterDarkPortraitDrawer() {
    ProtoThemeHost(dark = true) {
        ProtoStageBody(
            mode = ProtoComposerMode.PUBLIC,
            streaming = false,
            wideInspectorMode = false,
            showDrawerOverlay = true,
            drawerTab = ProtoStageTab.CAST,
        )
    }
}

@Preview(name = "05 内屏深色 · 宽屏分栏与悬浮检视器卡片", widthDp = 840, heightDp = 880, showBackground = true)
@Composable
fun TheaterStageV2_05_WideInnerDarkDockedInspector() {
    ProtoThemeHost(dark = true) {
        ProtoStageBody(
            mode = ProtoComposerMode.PUBLIC,
            streaming = false,
            wideInspectorMode = true,
            showDrawerOverlay = false,
            dockedTab = ProtoStageTab.STATE,
        )
    }
}

@Preview(name = "06 外屏浅色 · 云白主题公开态对比", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun TheaterStageV2_06_OuterLightPublic() {
    ProtoThemeHost(dark = false) {
        ProtoStageBody(
            mode = ProtoComposerMode.PUBLIC,
            streaming = false,
            wideInspectorMode = false,
            showDrawerOverlay = false,
        )
    }
}
