package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityAvatarInitialInk
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityKgEntityDark
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianMenuSelected
import com.promenar.infinity.ui.theme.InfinityObsidianSolidChip
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.onSelectionIndicator
import com.promenar.infinity.ui.theme.selectionIndicator

private fun theaterProtoPrefs(dark: Boolean = true) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
    pureBlack = true,
    hapticsEnabled = true,
    statusHapticsEnabled = true,
)

private data class ProtoActor(
    val initial: String,
    val name: String,
    val roleTag: String,
    val accent: Color,
    val isGm: Boolean = false,
)

private val ProtoGm = ProtoActor("GM", "雾港主持", "GM", InfinityKgEntityDark[5], isGm = true)
private val ProtoKeeper = ProtoActor("陈", "守塔人·老陈", "NPC", InfinityKgEntityDark[6])
private val ProtoIrene = ProtoActor("艾", "艾琳", "调查员", InfinityKgEntityDark[3])
private val ProtoCaptain = ProtoActor("赫", "船长·赫克托", "NPC", InfinityKgEntityDark[2])
private val ProtoPlayer = ProtoActor("林", "林渡", "玩家", InfinityKgEntityDark[4])
private val ProtoCoderGuest = ProtoActor("码", "Infinity-Code", "客串智能体", InfinityKgEntityDark[1])

// ============================================================================
// Frame 1: 外屏「剧场」主标签首页（4 格底栏 + 房间/角色/设定分段 + 多角色房间列表）
// ============================================================================

@Preview(name = "01 剧场首页与4格底栏（外屏）", widthDp = 390, heightDp = 844)
@Composable
fun Theater01HubOuterPreview() {
    InfinityTheme(preferences = theaterProtoPrefs(dark = true)) {
        TheaterHubPhoneScreen(selectedSubTab = 0)
    }
}

// ============================================================================
// Frame 2: 外屏并排「角色库」与「设定（玩家人设 + 世界书 + 酒馆卡导入预览）」
// ============================================================================

@Preview(name = "02 角色库与设定+酒馆导入（外屏双联）", widthDp = 820, heightDp = 880)
@Composable
fun Theater02LibraryAndLorePreview() {
    InfinityTheme(preferences = theaterProtoPrefs(dark = true)) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProtoPhoneFrame(title = "剧场 · 角色库", modifier = Modifier.weight(1f)) {
                TheaterCharacterLibraryScreen()
            }
            ProtoPhoneFrame(title = "剧场 · 设定与酒馆导入", modifier = Modifier.weight(1f)) {
                TheaterSettingsLoreAndImportScreen()
            }
        }
    }
}

// ============================================================================
// Frame 3: 新建剧场房间配置页（视角模式 + 硬核防剧透锁 + 演员表 + 调度与成本）
// ============================================================================

@Preview(name = "03 新建剧场房间配置（外屏）", widthDp = 390, heightDp = 960)
@Composable
fun Theater03CreateRoomPreview() {
    InfinityTheme(preferences = theaterProtoPrefs(dark = true)) {
        Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onSurface) {
            TheaterCreateRoomScreen()
        }
    }
}

// ============================================================================
// Frame 4: 剧场对话主界面对照（左：导演上帝视角 · 右：玩家防剧透沉浸视角）
// ============================================================================

@Preview(name = "04 剧场房间：导演视角 vs 玩家防剧透视角", widthDp = 820, heightDp = 920)
@Composable
fun Theater04RoomDirectorVsPlayerPreview() {
    InfinityTheme(preferences = theaterProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProtoPhoneFrame(title = "导演视角（全可见 · 底层仍四层隔离）", modifier = Modifier.weight(1f)) {
                    TheaterRoomChatScreen(directorView = true)
                }
                ProtoPhoneFrame(title = "玩家视角（沉浸防剧透 · 暗骰/幕后已遮蔽）", modifier = Modifier.weight(1f)) {
                    TheaterRoomChatScreen(directorView = false)
                }
            }
        }
    }
}

// ============================================================================
// Frame 5: 多卡片状态面板对照（左：导演视角 · 右：玩家视角秘密遮蔽）
// ============================================================================

@Preview(name = "05 多角色状态面板：导演 vs 玩家视角", widthDp = 820, heightDp = 840)
@Composable
fun Theater05StateBoardDirectorVsPlayerPreview() {
    InfinityTheme(preferences = theaterProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProtoPhoneFrame(title = "多卡状态面板 · 导演视角", modifier = Modifier.weight(1f)) {
                    TheaterMultiCardStateBoardPanel(directorView = true)
                }
                ProtoPhoneFrame(title = "多卡状态面板 · 玩家视角", modifier = Modifier.weight(1f)) {
                    TheaterMultiCardStateBoardPanel(directorView = false)
                }
            }
        }
    }
}

// ============================================================================
// Frame 6: 折叠屏展开内屏三栏全景（4 格 NavigationRail + 剧场列 + 黑曜石主区 + 右检视器）
// ============================================================================

@Preview(name = "06 折叠屏展开内屏三栏全景", widthDp = 1120, heightDp = 880)
@Composable
fun Theater06InnerFoldableThreePanePreview() {
    InfinityTheme(preferences = theaterProtoPrefs(dark = true)) {
        Surface(color = Color.Black, contentColor = MaterialTheme.colorScheme.onSurface) {
            TheaterInnerThreePaneWorkspace()
        }
    }
}

// ============================================================================
// Shared Components for Prototypes
// ============================================================================

@Composable
private fun ProtoPhoneFrame(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        ) {
            content()
        }
    }
}

@Composable
private fun ActorAvatarCircle(
    actor: ProtoActor,
    size: Dp = 36.dp,
    highlighted: Boolean = false,
    cutoutRingColor: Color? = null,
) {
    // Opaque deep-tinted gradient so stacked avatars never bleed through each other
    val topColor = androidx.compose.ui.graphics.lerp(InfinityObsidianSolidContainer, actor.accent, 0.78f)
    val bottomColor = androidx.compose.ui.graphics.lerp(InfinityObsidianSolidContainer, actor.accent, 0.44f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(topColor, bottomColor)))
            .then(
                when {
                    highlighted -> Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    cutoutRingColor != null -> Modifier.border(2.dp, cutoutRingColor, CircleShape)
                    else -> Modifier.border(1.dp, InfinityPureWhite.copy(alpha = 0.22f), CircleShape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (actor.isGm) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = actor.name,
                tint = InfinityAvatarInitialInk,
                modifier = Modifier.size(size * 0.52f),
            )
        } else {
            Text(
                text = actor.initial,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = (size.value * 0.38f).sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = InfinityAvatarInitialInk,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StackedActorAvatars(
    actors: List<ProtoActor>,
    size: Dp = 28.dp,
    ringColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val shown = actors.take(3)
    val step = size * 0.56f
    Box(
        modifier = Modifier
            .width(size + step * (shown.size - 1).coerceAtLeast(0))
            .height(size),
        contentAlignment = Alignment.CenterStart,
    ) {
        shown.forEachIndexed { idx, actor ->
            Box(modifier = Modifier.offset(x = step * idx)) {
                ActorAvatarCircle(actor = actor, size = size, cutoutRingColor = ringColor)
            }
        }
    }
}

@Composable
private fun CompactTagBadge(
    text: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .clip(InfinityShapeTokens.Small)
            .background(accent.copy(alpha = 0.14f))
            .border(0.75.dp, accent.copy(alpha = 0.32f), InfinityShapeTokens.Small)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FourTabBottomDock(selectedIndex: Int) {
    val scheme = MaterialTheme.colorScheme
    val tabs = listOf(
        Triple("对话", Icons.Rounded.ChatBubble, 0),
        Triple("剧场", Icons.Rounded.TheaterComedy, 1),
        Triple("资料", Icons.Rounded.LocalLibrary, 2),
        Triple("设置", Icons.Rounded.Settings, 3),
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (label, icon, idx) ->
                val selected = idx == selectedIndex
                val bg = if (selected) scheme.selectionIndicator() else Color.Transparent
                val fg = if (selected) scheme.onSelectionIndicator else scheme.onSurfaceVariant
                Row(
                    modifier = Modifier
                        .weight(if (selected) 1.35f else 1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(bg),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(19.dp))
                    if (selected) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = fg,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// Screen 1: Theater Hub (Rooms)
// ============================================================================

@Composable
private fun TheaterHubPhoneScreen(selectedSubTab: Int) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "剧场",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            InfinityIconButton(
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "搜索剧场",
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(4.dp))
            InfinityIconButton(
                onClick = {},
                variant = InfinityIconButtonVariant.Primary,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "新建剧场房间",
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }

        // 3 Sub-sections segmented control
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(0, "房间", count = 3),
                    InfinitySegment(1, "角色", count = 12),
                    InfinitySegment(2, "设定"),
                ),
                selected = selectedSubTab,
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Pinned Room
            InfinitySettingsSection(title = "进行中", bottomSpacing = 0.dp) {
                TheaterRoomListItem(
                    title = "雾港灯塔：第七夜",
                    actors = listOf(ProtoGm, ProtoKeeper, ProtoIrene, ProtoCaptain),
                    modeBadge = "玩家视角 · 锁定",
                    modeIcon = Icons.Rounded.Lock,
                    modeAccent = domain.warning,
                    scheduleTag = "GM 控场 · 4 人",
                    preview = "守塔人·老陈：「灯油快见底了，别让雾进二楼。」",
                    time = "14:22",
                    pinned = true,
                )
            }

            // Recent Rooms
            InfinitySettingsSection(title = "全部剧场", bottomSpacing = 0.dp) {
                TheaterRoomListItem(
                    title = "霓虹雨夜：第七区",
                    actors = listOf(ProtoGm, ProtoIrene, ProtoCaptain),
                    modeBadge = "导演视角",
                    modeIcon = Icons.Rounded.Visibility,
                    modeAccent = scheme.primary,
                    scheduleTag = "自然接话 · 3 人",
                    preview = "GM：已更新 2 张状态卡 · 暗骰检定完成",
                    time = "昨天",
                    pinned = false,
                )
                InfinityGroupDivider()
                TheaterRoomListItem(
                    title = "苍白议会",
                    actors = listOf(ProtoKeeper, ProtoIrene, ProtoCoderGuest),
                    modeBadge = "玩家视角",
                    modeIcon = Icons.Rounded.VisibilityOff,
                    modeAccent = domain.info,
                    scheduleTag = "手动点名 · 含客串",
                    preview = "艾琳：「我把那份加密日志交给了技术顾问。」",
                    time = "12/3",
                    pinned = false,
                )
            }

            // Quick Actions strip (import / cast library)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = "导入酒馆角色卡",
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.UploadFile,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "新建房间",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Add,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        FourTabBottomDock(selectedIndex = 1)
    }
}

@Composable
private fun TheaterRoomListItem(
    title: String,
    actors: List<ProtoActor>,
    modeBadge: String,
    modeIcon: ImageVector,
    modeAccent: Color,
    scheduleTag: String,
    preview: String,
    time: String,
    pinned: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        StackedActorAvatars(actors = actors, size = 28.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (pinned) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "已置顶",
                            tint = scheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                CompactTagBadge(text = modeBadge, accent = modeAccent, icon = modeIcon)
                Text(
                    text = scheduleTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ============================================================================
// Screen 2A: Character Library
// ============================================================================

@Composable
private fun TheaterCharacterLibraryScreen() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(0, "房间", count = 3),
                InfinitySegment(1, "角色", count = 12),
                InfinitySegment(2, "设定"),
            ),
            selected = 1,
            onSelect = {},
            fillWidth = true,
            compact = true,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("GM") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("克苏鲁") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("客串") })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityButton(
                text = "导入 PNG / JSON",
                onClick = {},
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.UploadFile,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "新建角色",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Add,
                modifier = Modifier.weight(0.85f),
            )
        }

        BettboxListGroup {
            CharacterCardRow(
                actor = ProtoGm,
                summary = "擅长规则裁定、暗骰与悬疑氛围推进",
                badges = listOf("Gemini 3.8", "旁白音色"),
                hasSecret = false,
            )
            InfinityGroupDivider()
            CharacterCardRow(
                actor = ProtoKeeper,
                summary = "沉默寡言的老守塔人，隐瞒着十年前沉船真相",
                badges = listOf("DeepSeek V4.1", "低沉男声", "含秘密"),
                hasSecret = true,
            )
            InfinityGroupDivider()
            CharacterCardRow(
                actor = ProtoIrene,
                summary = "档案室出身的年轻调查员，随身携带加密笔记",
                badges = listOf("酒馆 V3", "清亮女声", "含世界书"),
                hasSecret = true,
            )
            InfinityGroupDivider()
            CharacterCardRow(
                actor = ProtoCaptain,
                summary = "走私补给船船长，精明现实、只认筹码",
                badges = listOf("GLM-5.4", "含秘密"),
                hasSecret = true,
            )
            InfinityGroupDivider()
            CharacterCardRow(
                actor = ProtoCoderGuest,
                summary = "从日常智能体引入副本，独立于原会话",
                badges = listOf("来自智能体"),
                hasSecret = false,
                accentOverride = domain.success,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterCardRow(
    actor: ProtoActor,
    summary: String,
    badges: List<String>,
    hasSecret: Boolean,
    accentOverride: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActorAvatarCircle(actor = actor, size = 42.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = actor.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                CompactTagBadge(
                    text = actor.roleTag,
                    accent = accentOverride ?: actor.accent,
                )
                if (hasSecret) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = "含私密设定",
                        tint = MaterialTheme.infinityDomainColors.warning,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                badges.forEach { badge ->
                    CompactTagBadge(text = badge, accent = scheme.onSurfaceVariant)
                }
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

// ============================================================================
// Screen 2B: Player Personas + Lorebooks + SillyTavern Card Import Preview
// ============================================================================

@Composable
private fun TheaterSettingsLoreAndImportScreen() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(0, "房间", count = 3),
                InfinitySegment(1, "角色", count = 12),
                InfinitySegment(2, "设定"),
            ),
            selected = 2,
            onSelect = {},
            fillWidth = true,
            compact = true,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("玩家人设", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinityButton(
                text = "新建人设",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Add,
            )
        }
        BettboxListGroup {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActorAvatarCircle(actor = ProtoPlayer, size = 36.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("林渡", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                        CompactTagBadge("默认", accent = scheme.primary)
                    }
                    Text("失忆的民俗记者，随身携带一枚铜怀表", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("世界书（Lorebook）", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinityButton(
                text = "导入 JSON",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.UploadFile,
            )
        }
        BettboxListGroup {
            LorebookRow("雾港地方志", "常驻 4 条 · 关键词 28 条 · 已同步图谱", domain.success)
            InfinityGroupDivider()
            LorebookRow("第七区帮派档案", "常驻 2 条 · 关键词 19 条 · 仅关键词触发", scheme.primary)
        }

        // SillyTavern PNG Card Import Preview Sheet Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Large,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.42f)),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActorAvatarCircle(actor = ProtoIrene, size = 46.dp, highlighted = true)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("导入预览：艾琳", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            CompactTagBadge("酒馆 V3 PNG", accent = domain.success)
                        }
                        Text("已读取立绘头像、开场白（2 版）与对话示例", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("同步导入内嵌世界书", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("检测到 12 条雾港背景词条", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Switch(checked = true, onCheckedChange = {})
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfinityButton(
                        text = "取消",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        modifier = Modifier.weight(0.7f),
                    )
                    InfinityButton(
                        text = "导入角色卡",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Check,
                        modifier = Modifier.weight(1.3f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LorebookRow(title: String, meta: String, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = scheme.onSurface)
            Text(meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

// ============================================================================
// Screen 3: Create Theater Room
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TheaterCreateRoomScreen() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityIconButton(onClick = {}, contentDescription = "返回") {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text("新建剧场房间", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityTextField(
                value = "雾港灯塔：第七夜",
                onValueChange = {},
                label = { Text("房间标题") },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Perspective mode selector (2 balanced cards)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("视角模式", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PerspectiveOptionCard(
                        title = "导演视角",
                        subtitle = "上帝全可见 · 跑团写文",
                        icon = Icons.Rounded.Visibility,
                        selected = false,
                        modifier = Modifier.weight(1f),
                    )
                    PerspectiveOptionCard(
                        title = "玩家视角",
                        subtitle = "防剧透沉浸 · 隐藏暗骰",
                        icon = Icons.Rounded.VisibilityOff,
                        selected = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Hardcore spoiler lock toggle under player view
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("硬核防剧透锁定", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                        Text("完结前禁止切到上帝视角偷看", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Switch(checked = true, onCheckedChange = {})
                }
            }

            // Cast picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("演员表（4 位）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfinityButton(
                            text = "角色库",
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Group,
                        )
                        InfinityButton(
                            text = "客串智能体",
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.SmartToy,
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ProtoGm, ProtoKeeper, ProtoIrene, ProtoCaptain).forEach { actor ->
                        InfinityFilterChip(
                            selected = actor.isGm,
                            onClick = {},
                            leadingIcon = { ActorAvatarCircle(actor = actor, size = 18.dp) },
                            label = { Text(if (actor.isGm) "${actor.name} · GM" else actor.name) },
                        )
                    }
                }
            }

            // Orchestration & Lore settings
            InfinitySettingsSection(title = "剧本与发言节奏", bottomSpacing = 0.dp) {
                CreateMetaRow("玩家人设", "林渡（调查员）", Icons.Rounded.Person)
                InfinityGroupDivider()
                CreateMetaRow("绑定世界书", "雾港地方志（1 本）", Icons.Rounded.MenuBook)
                InfinityGroupDivider()
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("发言调度", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment(0, "手动"),
                            InfinitySegment(1, "轮转"),
                            InfinitySegment(2, "自然"),
                            InfinitySegment(3, "GM"),
                        ),
                        selected = 3,
                        onSelect = {},
                        fillWidth = true,
                        compact = true,
                    )
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("单次自动接力上限", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    CompactTagBadge("最多 3 句", accent = scheme.primary)
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("允许 NPC 幕后私聊", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                        Text("默认关闭，开启后 GM 可触发角色背地行动", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Switch(checked = false, onCheckedChange = {})
                }
            }
        }

        Box(modifier = Modifier.padding(16.dp)) {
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

@Composable
private fun PerspectiveOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Large,
        color = if (selected) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.25.dp else 0.75.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = if (selected) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
private fun CreateMetaRow(title: String, value: String, icon: ImageVector) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = scheme.onSurface, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

// ============================================================================
// Screen 4: Theater Room Chat (Obsidian Mood — Director vs Player View)
// ============================================================================

@Composable
private fun TheaterRoomChatScreen(directorView: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Obsidian Frosted Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(InfinityObsidianSolidContainer)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "返回") {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "雾港灯塔：第七夜",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactTagBadge(
                        text = if (directorView) "导演视角" else "玩家视角 · 锁定",
                        accent = if (directorView) scheme.primary else domain.warning,
                        icon = if (directorView) Icons.Rounded.Visibility else Icons.Rounded.Lock,
                    )
                    Text("GM 控场", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
            InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "状态与演员面板") {
                Icon(Icons.Rounded.ViewSidebar, contentDescription = null, modifier = Modifier.size(19.dp))
            }
            InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "更多") {
                Icon(Icons.Rounded.MoreVert, contentDescription = null, modifier = Modifier.size(19.dp))
            }
        }
        HorizontalDivider(color = InfinityPureWhite.copy(alpha = 0.09f))

        // Message timeline
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Neutral Narration Event Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Medium,
                color = InfinityObsidianSolidChip,
                border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.10f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Text(
                        text = "旁白：暴雨拍打灯塔玻璃，二楼煤油灯骤然暗了一拍。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            // 2. GM Bubble + Secret Dice Roll Card
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                ActorAvatarCircle(actor = ProtoGm, size = 30.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("雾港主持", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ProtoGm.accent)
                        CompactTagBadge("GM", accent = ProtoGm.accent)
                    }
                    // Secret dice roll card — full detail in Director view, shielded in Player view
                    Surface(
                        shape = InfinityShapeTokens.Medium,
                        color = InfinityObsidianDialogContainer,
                        border = BorderStroke(0.75.dp, if (directorView) domain.success.copy(alpha = 0.45f) else domain.warning.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (directorView) Icons.Rounded.Casino else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (directorView) domain.success else domain.warning,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = if (directorView) {
                                    "暗骰 · 1d100 = 18 / 侦查 65（极难成功 · 仅 GM）"
                                } else {
                                    "GM 进行了一次暗骰检定（结果已隐藏）"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (directorView) domain.success else domain.warning,
                            )
                        }
                    }
                    Text(
                        text = "雾气从窗缝渗了进来。你隐约看见楼梯转角处有一道潮湿的脚印，正对着旧档案柜。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                }
            }

            // 3. NPC Backstage Whisper (Full visible to Director; collapsed hint to Player)
            if (directorView) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = InfinityObsidianDialogContainer,
                    border = BorderStroke(0.85.dp, domain.warning.copy(alpha = 0.42f)),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ActorAvatarCircle(actor = ProtoKeeper, size = 24.dp)
                            Text("守塔人·老陈", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ProtoKeeper.accent)
                            CompactTagBadge("仅 GM · 老陈 · 艾琳", accent = domain.warning, icon = Icons.Rounded.Lock)
                        }
                        Text(
                            text = "（压低声音对艾琳）「别让那个记者碰三楼的铜锁，今晚的潮水不对劲。」",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface.copy(alpha = 0.92f),
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = InfinityObsidianSolidChip,
                    border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.30f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(14.dp))
                        Text(
                            text = "守塔人·老陈与艾琳在走廊低声交谈（私密）",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 4. Player Whisper to Irene (visible in BOTH modes since Player is a participant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                    color = InfinityObsidianMenuSelected,
                    border = BorderStroke(0.85.dp, scheme.primary.copy(alpha = 0.55f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CompactTagBadge("私聊 → 艾琳", accent = scheme.primary, icon = Icons.Rounded.Lock)
                        Text(
                            text = "老陈刚才神色不对，你手里是不是有旧档案室的钥匙？",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                        )
                    }
                }
            }

            // 5. Irene Whisper Reply (with per-character TTS + Reroll icons)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                ActorAvatarCircle(actor = ProtoIrene, size = 30.dp, highlighted = true)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("艾琳", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ProtoIrene.accent)
                        CompactTagBadge("私聊回复", accent = ProtoIrene.accent, icon = Icons.Rounded.Lock)
                    }
                    Text(
                        text = "「嘘……确实在我口袋里。等老陈去添油，我们一起上三楼。」",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "角色音色朗读", tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        Icon(Icons.Rounded.Refresh, contentDescription = "让艾琳重说", tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        Text("清亮女声 · DeepSeek V4.1", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Bottom Cast Quick-Cue Strip + Obsidian Composer Island
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Compact one-row actor cue bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("点名：", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                listOf(ProtoGm, ProtoKeeper, ProtoIrene, ProtoCaptain).forEach { actor ->
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (actor == ProtoIrene) actor.accent.copy(alpha = 0.20f) else InfinityObsidianSolidChip)
                            .border(
                                0.75.dp,
                                if (actor == ProtoIrene) actor.accent.copy(alpha = 0.65f) else InfinityPureWhite.copy(alpha = 0.12f),
                                CircleShape,
                            )
                            .padding(start = 3.dp, end = 7.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ActorAvatarCircle(actor = actor, size = 20.dp)
                        Text(
                            text = if (actor.isGm) "GM" else actor.name.substringAfter("·"),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Obsidian Composer Island
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .obsidianTopGlint(color = InfinityPureWhite.copy(alpha = 0.14f), cornerRadius = 22.dp),
                shape = RoundedCornerShape(22.dp),
                color = InfinityObsidianSolidContainer,
                border = BorderStroke(1.dp, InfinityPureWhite.copy(alpha = 0.14f)),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "对艾琳私聊（老陈与船长不可见）…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("公开") })
                        InfinityFilterChip(
                            selected = true,
                            onClick = {},
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(13.dp)) },
                            label = { Text("私聊：艾琳") },
                        )
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("旁白") })
                        Spacer(Modifier.weight(1f))
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Primary,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "发送",
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Screen 5: Multi-Card StateBoard (Director vs Player View)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TheaterMultiCardStateBoardPanel(directorView: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(InfinityObsidianSolidContainer)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Inspector top header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("状态面板", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            CompactTagBadge(
                text = if (directorView) "GM 全读写 · 导演视角" else "玩家视角 · 秘密已遮蔽",
                accent = if (directorView) scheme.primary else domain.warning,
                icon = if (directorView) Icons.Rounded.Shield else Icons.Rounded.Lock,
            )
        }

        // Card filter chips
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("场景") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("林渡") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("艾琳") })
        }

        // 1. Shared Scene Board Card
        StateBoardCardSurface(title = "公共场景 · 雾港灯塔", badge = "公共", accent = scheme.primary) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StateKeyValue("位置", "灯塔二楼走廊")
                StateKeyValue("时间", "02:40")
            }
            StateMeterRow(label = "海雾浓度", current = 78, max = 100, unit = "%", color = domain.warning)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CompactTagBadge("生锈钥匙", accent = scheme.onSurfaceVariant)
                CompactTagBadge("残缺航海日志", accent = scheme.onSurfaceVariant)
                CompactTagBadge("潮湿脚印", accent = scheme.onSurfaceVariant)
            }
        }

        // 2. Player Character Sheet Card
        StateBoardCardSurface(
            title = "林渡",
            badge = "玩家",
            accent = ProtoPlayer.accent,
            leadingAvatar = ProtoPlayer,
        ) {
            StateMeterRow(label = "生命 HP", current = 11, max = 12, unit = "", color = domain.success)
            StateMeterRow(label = "理智 SAN", current = 54, max = 65, unit = "", color = scheme.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactTagBadge("手电筒", accent = scheme.onSurfaceVariant)
                CompactTagBadge("铜怀表", accent = scheme.onSurfaceVariant)
            }
        }

        // 3. NPC Character Sheet Card (with SECRET fields)
        StateBoardCardSurface(
            title = "艾琳",
            badge = "NPC",
            accent = ProtoIrene.accent,
            leadingAvatar = ProtoIrene,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StateKeyValue("当前情绪", "警觉 · 试探")
                StateKeyValue("信任度", "62 / 100")
            }
            StateMeterRow(label = "信任进度", current = 62, max = 100, unit = "", color = ProtoIrene.accent)
            HorizontalDivider(color = InfinityPureWhite.copy(alpha = 0.08f))
            if (directorView) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(domain.warning.copy(alpha = 0.10f))
                        .border(0.75.dp, domain.warning.copy(alpha = 0.32f), InfinityShapeTokens.Medium)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(12.dp))
                        Text("私密状态（仅 GM 与艾琳）", style = MaterialTheme.typography.labelSmall, color = domain.warning, fontWeight = FontWeight.SemiBold)
                    }
                    Text("隐藏动机：确认三楼密室是否留有兄长失踪记录", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                    Text("暗藏物品：旧档案室铜钥匙", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(InfinityObsidianSolidChip)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(14.dp))
                    Text("2 项私密状态（玩家视角已遮蔽）", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun StateBoardCardSurface(
    title: String,
    badge: String,
    accent: Color,
    leadingAvatar: ProtoActor? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = InfinityObsidianDialogContainer,
        border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.12f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (leadingAvatar != null) {
                    ActorAvatarCircle(actor = leadingAvatar, size = 26.dp)
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                CompactTagBadge(badge, accent = accent)
            }
            content()
        }
    }
}

@Composable
private fun StateKeyValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun StateMeterRow(label: String, current: Int, max: Int, unit: String, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "$current / $max$unit",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
        }
        InfinityLinearProgressIndicator(
            progress = { current.toFloat() / max.toFloat() },
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
        )
    }
}

// ============================================================================
// Screen 6: Inner Foldable Wide-Screen 3-Pane Workspace
// ============================================================================

@Composable
private fun TheaterInnerThreePaneWorkspace() {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Pane 0: 4-Tab NavigationRail
        Column(
            modifier = Modifier
                .width(76.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLow)
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val railItems = listOf(
                Triple("对话", Icons.Rounded.ChatBubble, false),
                Triple("剧场", Icons.Rounded.TheaterComedy, true),
                Triple("资料", Icons.Rounded.LocalLibrary, false),
                Triple("设置", Icons.Rounded.Settings, false),
            )
            railItems.forEach { (label, icon, selected) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 34.dp)
                            .clip(CircleShape)
                            .background(if (selected) scheme.selectionIndicator() else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (selected) scheme.onSelectionIndicator else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        // Pane 1: Theater Left List Column (Standard Mood)
        Column(
            modifier = Modifier
                .width(288.dp)
                .fillMaxHeight()
                .background(scheme.background)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("剧场", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, modifier = Modifier.weight(1f))
                InfinityIconButton(onClick = {}, variant = InfinityIconButtonVariant.Primary, size = InfinityIconButtonSize.Compact, contentDescription = "新建") {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(0, "房间", count = 3),
                    InfinitySegment(1, "角色", count = 12),
                    InfinitySegment(2, "设定"),
                ),
                selected = 0,
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
            Surface(
                shape = InfinityShapeTokens.Large,
                color = scheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)),
            ) {
                TheaterRoomListItem(
                    title = "雾港灯塔：第七夜",
                    actors = listOf(ProtoGm, ProtoKeeper, ProtoIrene),
                    modeBadge = "导演视角",
                    modeIcon = Icons.Rounded.Visibility,
                    modeAccent = scheme.primary,
                    scheduleTag = "GM · 4 人",
                    preview = "艾琳：「等老陈去添油，我们上三楼。」",
                    time = "14:22",
                    pinned = true,
                )
            }
            BettboxListGroup {
                TheaterRoomListItem(
                    title = "霓虹雨夜：第七区",
                    actors = listOf(ProtoGm, ProtoCaptain),
                    modeBadge = "玩家视角",
                    modeIcon = Icons.Rounded.VisibilityOff,
                    modeAccent = MaterialTheme.infinityDomainColors.warning,
                    scheduleTag = "自然 · 3 人",
                    preview = "GM：暗骰检定完成",
                    time = "昨天",
                    pinned = false,
                )
            }
        }

        // Vertical Hairline
        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(InfinityPureWhite.copy(alpha = 0.08f)))

        // Pane 2: Center Obsidian Story Room
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                TheaterRoomChatScreen(directorView = true)
            }
        }

        // Vertical Hairline
        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(InfinityPureWhite.copy(alpha = 0.08f)))

        // Pane 3: Docked Right Inspector (State / Cast / Graph)
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Column(
                modifier = Modifier
                    .width(316.dp)
                    .fillMaxHeight()
                    .background(InfinityObsidianSolidContainer),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("状态") })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("演员") })
                    InfinityFilterChip(
                        selected = false,
                        onClick = {},
                        leadingIcon = { Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(13.dp)) },
                        label = { Text("图谱") },
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    TheaterMultiCardStateBoardPanel(directorView = true)
                }
            }
        }
    }
}
