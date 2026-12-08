package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.ui.chat.AssistantActionRow
import com.promenar.infinity.ui.chat.ComposerChipHeight
import com.promenar.infinity.ui.chat.ComposerIslandLights
import com.promenar.infinity.ui.chat.ComposerIslandSurface
import com.promenar.infinity.ui.chat.ComposerTextInset
import com.promenar.infinity.ui.chat.ComposerToolbarInset
import com.promenar.infinity.ui.chat.LocalComposerGlow
import com.promenar.infinity.ui.chat.LocalComposerIslandStyle
import com.promenar.infinity.ui.chat.ReadAloudPhase
import com.promenar.infinity.ui.chat.UserMessageBubble
import com.promenar.infinity.ui.chat.composerChip
import com.promenar.infinity.ui.chat.composerIslandGlow
import com.promenar.infinity.ui.chat.composerIslandMaterial
import com.promenar.infinity.ui.chat.rememberComposerGlowState
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.FrostedTopBar
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFloatingActionButton
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.TheaterTagBadge
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.story.theaterActorAccent
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMotionStyles
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 高保真原型 · theater-chat-clone-host-v1
// 1. 剧场房间全量复用智能体会话页布局与组件：
//    - FrostedTopBar + 全高内容层（消息流真正延伸滚动到毛玻璃顶栏与半透明毛玻璃浮岛输入框下方）
//    - 直接复用 ChatInputBar 同款浮岛外壳（ComposerIslandSurface / ComposerIslandLights /
//      ComposerIslandCorner / ComposerToolbarInset / composerChip / 40dp 圆形 ArrowUpward 发送键）
//    - 直接复用 ChatScreen 同款 UserMessageBubble + 行内编辑卡 + AssistantActionRow（复制/朗读/重生成/更多->删除）
//      + 剧场分支切换胶囊 + 滚动回底 FAB
// 2. 戏外主持彻底去「GM/系统」称谓并去人设：
//    - 统一固定称谓「主持人」，不配置角色卡/自定义名字/头像/立绘/人设字段，仅保留模型与朗读音色配置；
//    - 剧情中的「系统」「GM」作为普通 NPC 独立配置，互不冲突。
// =================================================================================================

private fun chatCloneProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

@Composable
private fun TheaterChatCloneProtoSurface(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val frostedMotion = remember { InfinityMotionStyles(surface = ComposerSurfaceStyle.FROSTED) }
    val idleMotion = GenerationMotion.Ambient
    InfinityTheme(preferences = chatCloneProtoPrefs(dark)) {
        CompositionLocalProvider(
            LocalInfinityMotionStyles provides frostedMotion,
            LocalGenerationMotion provides idleMotion,
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
        ) {
            content()
        }
    }
}

private data class ProtoActorChip(
    val id: String,
    val name: String,
    val isHost: Boolean = false,
    val selected: Boolean = false,
    val colorHex: String? = null,
)

@Composable
private fun ProtoClonedChatIslandComposer(
    presentActors: List<ProtoActorChip>,
    quickChoices: List<String>,
    placeholder: String,
    draftText: String,
    modeLabel: String,
    perspectiveLabel: String,
    portraitLabel: String,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val glow = rememberComposerGlowState(generating = false, error = false)
    val material = composerIslandMaterial()
    val islandStyle = LocalComposerIslandStyle.current
    val motionStyle = LocalInfinityMotionStyles.current.composer

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (quickChoices.isNotEmpty()) {
            val choiceScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalFadingEdges(choiceScroll)
                    .horizontalScroll(choiceScroll),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                quickChoices.forEach { choice ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) InfinityObsidianGlassTint.copy(alpha = 0.80f) else InfinityPureWhite.copy(alpha = 0.84f),
                        border = BorderStroke(
                            0.75.dp,
                            if (isDark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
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
                                text = choice,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        // 与 ChatInputBar 完全同构的半透明熏黑/冷白毛玻璃浮岛外壳
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .composerIslandGlow(glow, material.topHighlight)
                .semantics { testTag = "proto_theater_composer_island" },
            shape = RoundedCornerShape(islandStyle.corner),
            color = material.container,
            border = material.border,
            tonalElevation = 0.dp,
            shadowElevation = islandStyle.shadowElevation,
        ) {
            CompositionLocalProvider(LocalComposerGlow provides glow) {
                Box {
                    ComposerIslandSurface(glow, Modifier.matchParentSize())
                    ComposerIslandLights(glow, motionStyle, Modifier.matchParentSize())
                    Column(Modifier.fillMaxWidth()) {
                        // topContent 槽位：紧凑在场席位点名条（复用 material.chip 半透质感，不抢占输入区呼吸）
                        if (presentActors.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "点名",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                val actorScroll = rememberScrollState()
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalFadingEdges(actorScroll)
                                        .horizontalScroll(actorScroll),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    presentActors.forEach { actor ->
                                        val accent = theaterActorAccent(actor.id, actor.colorHex, isGm = actor.isHost)
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (actor.selected) accent.copy(alpha = 0.22f) else material.chip)
                                                .then(
                                                    if (actor.selected) {
                                                        Modifier.border(0.75.dp, accent.copy(alpha = 0.60f), CircleShape)
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .padding(start = 3.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            TheaterActorAvatar(
                                                name = actor.name,
                                                avatarColor = actor.colorHex,
                                                seed = actor.id,
                                                isGm = actor.isHost,
                                                size = 18.dp,
                                            )
                                            Text(
                                                text = actor.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (actor.selected) accent else scheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${presentActors.size} 位在场",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = if (isDark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.35f),
                            )
                        }

                        // 与 ChatInputBar 完全同构的输入正文与底部 40dp 工具行
                        Column(
                            modifier = Modifier.padding(
                                start = ComposerToolbarInset,
                                end = ComposerToolbarInset,
                                top = 0.dp,
                                bottom = ComposerToolbarInset,
                            ),
                        ) {
                            val textSide = ComposerTextInset - ComposerToolbarInset
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                                    .padding(start = textSide, end = textSide, top = 12.dp, bottom = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (draftText.isEmpty()) {
                                    Text(
                                        text = placeholder,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.62f),
                                    )
                                } else {
                                    Text(
                                        text = draftText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.onSurface,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ProtoComposerToolChip(
                                    icon = Icons.Rounded.Forum,
                                    label = modeLabel,
                                    containerColor = material.chip,
                                    showChevron = true,
                                )
                                ProtoComposerToolChip(
                                    icon = Icons.Rounded.VisibilityOff,
                                    label = perspectiveLabel,
                                    containerColor = material.chip,
                                    showChevron = false,
                                )
                                ProtoComposerToolChip(
                                    icon = Icons.Rounded.Wallpaper,
                                    label = portraitLabel,
                                    containerColor = material.chip,
                                    showChevron = true,
                                )
                                Spacer(Modifier.weight(1f))
                                // 与 ChatInputBar GenerationStatusButton 完全同构的 40dp 同心圆发送键
                                val sendEnabled = draftText.isNotBlank()
                                val sendShape = islandStyle.sendShape
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(sendShape)
                                        .background(
                                            if (sendEnabled) scheme.primary else scheme.onSurface.copy(alpha = 0.12f),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "发送",
                                        tint = if (sendEnabled) scheme.onPrimary else scheme.onSurface.copy(alpha = 0.38f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoComposerToolChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    showChevron: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier.height(40.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .height(ComposerChipHeight)
                .composerChip(interaction, containerColor, outlined = false)
                .padding(start = 10.dp, end = if (showChevron) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
            if (showChevron) {
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun ProtoTheaterActorMessageRow(
    authorName: String,
    isHost: Boolean,
    moodBadge: String?,
    avatarColorHex: String?,
    content: String,
    timestamp: String,
    branchText: String?,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = theaterActorAccent(authorName, avatarColorHex, isGm = isHost)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        TheaterActorAvatar(
            name = authorName,
            avatarColor = avatarColorHex,
            seed = authorName,
            isGm = isHost,
            size = 30.dp,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = authorName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isHost) {
                    TheaterTagBadge(text = "戏外主持", accent = accent)
                } else {
                    TheaterTagBadge(text = "NPC", accent = scheme.onSurfaceVariant)
                }
                if (moodBadge != null) {
                    TheaterTagBadge(text = moodBadge, accent = scheme.primary)
                }
            }
            MarkdownText(
                markdown = content,
                fontSize = 15,
                compactSpacing = false,
                modifier = Modifier.fillMaxWidth(),
            )
            // 直接复用智能体会话页同款 AssistantActionRow（复制、朗读、重生成、更多->删除 + 右侧时间戳）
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
                        onDelete = {},
                        animateVisibility = false,
                    )
                }
                if (branchText != null) {
                    Spacer(Modifier.width(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = palette.chip,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                            Text(
                                text = branchText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 3.dp),
                            )
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoTheaterRoomViewport(
    dark: Boolean,
    showInlineUserEdit: Boolean = false,
    showScrollBottomFab: Boolean = true,
    showContextMenuPreview: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = rememberTheaterObsidianPalette()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    val actors = remember {
        listOf(
            ProtoActorChip("host", "主持人", isHost = true, selected = false),
            ProtoActorChip("npc-sys", "系统", isHost = false, selected = true, colorHex = "#38BDF8"),
            ProtoActorChip("npc-lin", "林雾", isHost = false, selected = false, colorHex = "#F59E0B"),
        )
    }

    // 关键：与 ChatScreen 完全同构的 Box 叠层，消息流真正充满全高并延伸到顶栏与底部半透明浮岛下方！
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        // 底层：全高可滚动消息流（真实实现中挂 Modifier.composerBackdropSource(theaterBackdrop)）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = InfinitySpacing.ChatHorizontal),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!showInlineUserEdit) {
                // 故意让第一段文字向上延伸到毛玻璃顶栏后方，展示顶栏通透分层
                Spacer(Modifier.height(44.dp))
                Text(
                    text = "清晨八点整，整座城市上空的穹顶亮起淡蓝色数据流，街道行人的视野边缘同时弹出半透明界面。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                Spacer(Modifier.height(64.dp))
            }

            // 1. 戏外「主持人」发言（无角色人设，负责环境描写与世界推进）
            if (!showInlineUserEdit) {
                ProtoTheaterActorMessageRow(
                    authorName = "主持人",
                    isHost = true,
                    moodBadge = null,
                    avatarColorHex = null,
                    content = "早高峰的地铁站台骤然静了下来。玻璃幕墙外悬浮的倒计时归零，站台广播断电，所有通勤者头顶依次浮现出淡青色的属性编号。",
                    timestamp = "22:46",
                    branchText = "1/2",
                    palette = palette,
                )
            }

            // 2. 剧中「系统」NPC（作为普通 NPC 独立配置，与戏外主持人彻底分离）
            ProtoTheaterActorMessageRow(
                authorName = "系统",
                isHost = false,
                moodBadge = "冷静",
                avatarColorHex = "#38BDF8",
                content = "【全球游戏化同步完成】检测到唯一隐藏职业模板——「规则编织者」。是否立即激活初始技能槽？",
                timestamp = "22:47",
                branchText = null,
                palette = palette,
            )

            // 3. 玩家消息（直接复用 ChatScreen 的 UserMessageBubble / 行内编辑卡）
            if (showInlineUserEdit) {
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
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "编辑消息（将保留原分支并重新生成）",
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
                            Text(
                                text = "先确认周围其他玩家的职业面板，同时默念：系统，把隐藏职业的代价完整告诉我。",
                                style = InfinityTypography.bodyLarge.forReading(),
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                        InfinityPillRow(modifier = Modifier.fillMaxWidth(), spacing = 8.dp) {
                            InfinityPillButton(text = "取消", onClick = {}, tone = InfinityPillTone.NEUTRAL)
                            InfinityPillButton(
                                text = "保存并重生成",
                                onClick = {},
                                tone = InfinityPillTone.PRIMARY,
                                icon = Icons.Rounded.Refresh,
                            )
                        }
                    }
                }
            } else {
                UserMessageBubble(
                    message = Message(
                        id = "proto-user-1",
                        role = MessageRole.USER,
                        content = "我退到立柱阴影里，在心里默念：系统，先展示唯一隐藏职业的触发条件，别急着激活。",
                        createdAt = 1796741220000L,
                    ),
                    fontSize = 15,
                    onDelete = {},
                    onRegenerate = {},
                    onEditSubmit = {},
                )
            }

            // 4. 继续向下延伸到半透明毛玻璃浮岛输入框底下的剧情文本（直观证明列表可滚到浮岛下面！）
            ProtoTheaterActorMessageRow(
                authorName = "林雾",
                isHost = false,
                moodBadge = "警惕",
                avatarColorHex = "#F59E0B",
                content = "她迅速压低帽檐，指尖抵住风衣暗袋里的铜钥匙，顺着人群骚动的方向扫了一眼站台出口的闸机：「别在光亮处看面板，刚才已经有人开始抢初始装备了。顺着检修通道跟我走，或者先问清楚你头顶那行金色字是怎么回事。」",
                timestamp = "22:48",
                branchText = null,
                palette = palette,
            )
        }

        // 顶层 1：复用全站 FrostedTopBar（与 ChatScreen 同源磨砂顶栏）
        FrostedTopBar(
            source = null,
            bottomEdgeAlpha = 0.22f,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "返回",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    InfinityHeaderTitle(
                        text = "全球游戏化：我的职业是唯一隐藏",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val headerMetaScroll = rememberScrollState()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(headerMetaScroll)
                            .horizontalScroll(headerMetaScroll),
                    ) {
                        TheaterTagBadge(text = "降临日设定集", accent = domain.success, icon = Icons.AutoMirrored.Rounded.MenuBook)
                        Text(
                            text = "主持人控场 · 3 位在场",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "检视器",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ViewSidebar, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "更多",
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
        }

        // 可选长按气泡操作菜单示意（贴右下展示与 ChatScreen 同款的复制/编辑/重生成/删除）
        if (showContextMenuPreview) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp, top = 76.dp)
                    .width(146.dp),
                shape = InfinityShapeTokens.Large,
                color = if (dark) InfinityObsidianGlassTint.copy(alpha = 0.94f) else scheme.surfaceContainerLowest,
                border = BorderStroke(0.75.dp, palette.hairline),
                shadowElevation = 6.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 5.dp)) {
                    ProtoMenuRow(Icons.Rounded.ContentCopy, "复制", scheme.onSurface)
                    ProtoMenuRow(Icons.Rounded.Edit, "编辑", scheme.onSurface)
                    ProtoMenuRow(Icons.Rounded.Refresh, "重新生成", scheme.onSurface)
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(vertical = 3.dp))
                    ProtoMenuRow(Icons.Rounded.DeleteOutline, "删除", scheme.error)
                }
            }
        }

        // 顶层 2：滚动回底 FAB（与 ChatScreen 同位置、同组件，按真实浮岛实测高度留足间距）
        if (showScrollBottomFab) {
            InfinityFloatingActionButton(
                icon = Icons.Rounded.ArrowDownward,
                contentDescription = "回到底部",
                onClick = {},
                primary = false,
                compact = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 212.dp),
            )
        }

        // 顶层 3：直接复用 ChatInputBar 同构的半透明毛玻璃浮岛输入框（覆盖在列表上方）
        ProtoClonedChatIslandComposer(
            presentActors = actors,
            quickChoices = listOf("向系统询问隐藏职业代价", "随林雾切入检修通道"),
            placeholder = "向全场发言，或点名「系统」/「主持人」…",
            draftText = if (showInlineUserEdit) "" else "先别激活，让我看清职业面板说明",
            modeLabel = "公开",
            perspectiveLabel = "玩家",
            portraitLabel = "映影",
            palette = palette,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = InfinitySpacing.ChatMaxWidth),
        )
    }
}

@Composable
private fun ProtoMenuRow(icon: ImageVector, label: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun ProtoHostInspectorPane(
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(palette.chrome)
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TheaterActorAvatar(name = "主持人", seed = "host", isGm = true, size = 32.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "主持人（戏外控场）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Text(
                    text = "仅配置模型与朗读音色 · 无角色人设",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        // 明确说明去人设边界
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Large,
            color = palette.card,
            border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.35f)),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = "戏外「主持人」恒定在场且不绑定角色人设，仅负责世界推进、环境描写、暗线裁定与角色调度。若需剧情中的「系统」或「GM」，请作为普通角色添加到演员阵容。",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = "模型与朗读配置",
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        BettboxListGroup {
            ProtoValueRow(Icons.Rounded.SmartToy, "主持聊天模型", "跟随房间模型 (Claude Sonnet)")
            InfinityGroupDivider()
            ProtoValueRow(Icons.Rounded.RecordVoiceOver, "主持语音模型", "跟随剧场默认语音")
        }
        InfinityTextField(
            value = "narrator_calm_cn",
            onValueChange = {},
            label = { Text("主持人朗读音色 ID（可选）") },
            singleLine = true,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )

        HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(vertical = 2.dp))

        Text(
            text = "演员阵容对比（互不重叠）",
            style = MaterialTheme.typography.labelMedium,
            color = scheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        ProtoCastSummaryCard(
            name = "主持人",
            badge = "戏外主持",
            subtitle = "无角色人设 · 模型与音色可独立配置",
            isHost = true,
            colorHex = null,
            actionLabel = "模型设置",
            palette = palette,
        )
        ProtoCastSummaryCard(
            name = "系统",
            badge = "NPC 角色",
            subtitle = "剧中系统面板角色 · 完整人设/性格/立绘",
            isHost = false,
            colorHex = "#38BDF8",
            actionLabel = "编辑人设",
            palette = palette,
        )
        ProtoCastSummaryCard(
            name = "林雾",
            badge = "NPC 角色",
            subtitle = "雾港同行者 · 完整人设/性格/立绘",
            isHost = false,
            colorHex = "#F59E0B",
            actionLabel = "编辑人设",
            palette = palette,
        )
    }
}

@Composable
private fun ProtoValueRow(icon: ImageVector, title: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun ProtoCastSummaryCard(
    name: String,
    badge: String,
    subtitle: String,
    isHost: Boolean,
    colorHex: String?,
    actionLabel: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = theaterActorAccent(name, colorHex, isGm = isHost)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TheaterActorAvatar(name = name, avatarColor = colorHex, seed = name, isGm = isHost, size = 32.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    TheaterTagBadge(text = badge, accent = accent)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityButton(
                text = actionLabel,
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
            )
        }
    }
}

// =================================================================================================
// 4 组高保真预览入口
// =================================================================================================

@Preview(name = "01 外屏深色 · 对话浮岛毛玻璃与列表穿底", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun TheaterChatCloneProto_01_OuterDark() {
    TheaterChatCloneProtoSurface(dark = true) {
        ProtoTheaterRoomViewport(
            dark = true,
            showInlineUserEdit = false,
            showScrollBottomFab = true,
            showContextMenuPreview = true,
        )
    }
}

@Preview(name = "02 外屏浅色 · 毛玻璃浮岛与玩家行内编辑", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun TheaterChatCloneProto_02_OuterLight() {
    TheaterChatCloneProtoSurface(dark = false) {
        ProtoTheaterRoomViewport(
            dark = false,
            showInlineUserEdit = true,
            showScrollBottomFab = false,
            showContextMenuPreview = false,
        )
    }
}

@Preview(name = "03 宽屏深色 · 房间复用布局 + 主持人无角色人设检视", widthDp = 900, heightDp = 720, showBackground = true)
@Composable
fun TheaterChatCloneProto_03_WideDarkPaneAndHostSettings() {
    TheaterChatCloneProtoSurface(dark = true) {
        val palette = rememberTheaterObsidianPalette()
        Row(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
            ProtoTheaterRoomViewport(
                dark = true,
                showInlineUserEdit = false,
                showScrollBottomFab = false,
                showContextMenuPreview = false,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(palette.hairline),
            )
            ProtoHostInspectorPane(
                palette = palette,
                modifier = Modifier.width(320.dp),
            )
        }
    }
}

@Preview(name = "04 建房页深色 · 独立启用主持人与NPC系统解耦", widthDp = 390, heightDp = 820, showBackground = true)
@Composable
fun TheaterChatCloneProto_04_CreateRoomNoHostPersona() {
    TheaterChatCloneProtoSurface(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityIconButton(onClick = {}, contentDescription = "返回") {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
                InfinityHeaderTitle(
                    text = "新建剧场房间",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            InfinityTextField(
                value = "全球游戏化：我的职业是唯一隐藏",
                onValueChange = {},
                label = { Text("剧场标题") },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // 独立「戏外主持人」卡片（开关控制，不可配置人设）
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.40f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TheaterActorAvatar(name = "主持人", seed = "host", isGm = true, size = 36.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "启用戏外主持人",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                            TheaterTagBadge(text = "无角色人设", accent = scheme.primary)
                        }
                        Text(
                            text = "推进世界事件、环境描写、暗线判定与角色调度；剧中「系统/GM」请在下方作为普通角色配置。",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinitySwitch(checked = true, onCheckedChange = {})
                }
            }

            // 演员阵容（全为剧中 NPC，去掉「担任 GM」开关）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "剧中演员阵容 (2)",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfinityButton(
                        text = "新建角色",
                        onClick = {},
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.PersonAdd,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = "角色库",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Group,
                        modifier = Modifier.weight(0.9f),
                    )
                    InfinityButton(
                        text = "导入智能体",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.SmartToy,
                        modifier = Modifier.weight(1.1f),
                    )
                }
                BettboxListGroup {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TheaterActorAvatar(name = "系统", avatarColor = "#38BDF8", seed = "npc-sys", isGm = false, size = 34.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("系统", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                TheaterTagBadge(text = "NPC", accent = Color(0xFF38BDF8))
                            }
                            Text(
                                text = "剧中全知规则面板，仅以冰冷机械提示音回应玩家查询",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "编辑") {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "移除") {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                    InfinityGroupDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TheaterActorAvatar(name = "林雾", avatarColor = "#F59E0B", seed = "npc-lin", isGm = false, size = 34.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("林雾", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                TheaterTagBadge(text = "NPC", accent = Color(0xFFF59E0B))
                            }
                            Text(
                                text = "早高峰地铁站台的同行幸存者，随身带着旧式铜钥匙",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "编辑") {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "移除") {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // 发言调度：GM 控场 -> 主持人控场
            InfinitySettingsSection(title = "剧本与节奏", bottomSpacing = 0.dp) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "发言调度模式",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                    )
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("MANUAL", "手动"),
                            InfinitySegment("ROUND_ROBIN", "轮流"),
                            InfinitySegment("NATURAL", "自然"),
                            InfinitySegment("GM_LED", "主持人"),
                        ),
                        selected = "GM_LED",
                        onSelect = {},
                        fillWidth = true,
                        compact = true,
                    )
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("允许幕后行动", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                        Text(
                            "开启后，主持人可按剧情触发角色背地行动与暗骰裁定",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinitySwitch(checked = true, onCheckedChange = {})
                }
            }

            Spacer(Modifier.weight(1f))
            InfinityButton(
                text = "开演",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                icon = Icons.Rounded.TheaterComedy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
