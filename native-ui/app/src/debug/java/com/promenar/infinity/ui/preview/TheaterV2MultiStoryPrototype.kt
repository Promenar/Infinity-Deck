package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterAvatarSpec
import com.promenar.infinity.ui.story.TheaterObsidianPalette
import com.promenar.infinity.ui.story.TheaterStackedAvatars
import com.promenar.infinity.ui.story.TheaterTagBadge
import com.promenar.infinity.ui.story.rememberTheaterObsidianPalette
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

private fun v2ProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
    pureBlack = true,
    hapticsEnabled = true,
    statusHapticsEnabled = true,
)

// ── Frame 1: 外屏「剧场 → 房间」多故事世界观筛选与世界书徽章 ──────────────────────

@Preview(name = "V2-01 外屏：多故事房间与世界书筛选", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TheaterV2_01_OuterHubRoomsMultiStory() {
    InfinityTheme(preferences = v2ProtoPrefs(dark = false)) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            V2ProtoHubHeader(title = "剧场")
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(0, "房间", count = 3),
                        InfinitySegment(1, "角色", count = 8),
                        InfinitySegment(2, "设定"),
                    ),
                    selected = 0,
                    onSelect = {},
                    fillWidth = true,
                    compact = true,
                )
            }
            // 多故事世界观筛选胶囊（当绑定了多个世界书时自动出现）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部故事") })
                InfinityFilterChip(
                    selected = false,
                    onClick = {},
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(13.dp)) },
                    label = { Text("雾港克苏鲁") },
                )
                InfinityFilterChip(
                    selected = false,
                    onClick = {},
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(13.dp)) },
                    label = { Text("维多利亚伦敦") },
                )
                InfinityFilterChip(
                    selected = false,
                    onClick = {},
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(13.dp)) },
                    label = { Text("赛博新港") },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinitySettingsSection(title = "全部剧场", bottomSpacing = 0.dp) {
                    V2ProtoRoomCard(
                        title = "雾港灯塔：第七夜",
                        time = "10:42",
                        perspectiveText = "玩家视角",
                        perspectiveAccent = domain.info,
                        perspectiveIcon = Icons.Rounded.VisibilityOff,
                        lorebookBadge = "雾港克苏鲁",
                        meta = listOf("GM 控场", "2 在场 / 1 暂离"),
                        preview = "艾琳压低声音：煤油灯芯发黑，老陈出远门前留的钥匙不见了…",
                        avatars = listOf(
                            TheaterAvatarSpec("gm-1", "雾港主持", isGm = true),
                            TheaterAvatarSpec("a-1", "艾琳"),
                            TheaterAvatarSpec("a-2", "守塔人·老陈"),
                        ),
                    )
                    InfinityGroupDivider()
                    V2ProtoRoomCard(
                        title = "贝克街雾夜委托",
                        time = "昨天",
                        perspectiveText = "导演视角",
                        perspectiveAccent = scheme.primary,
                        perspectiveIcon = Icons.Rounded.Visibility,
                        lorebookBadge = "维多利亚伦敦",
                        meta = listOf("手动点名", "3 在场"),
                        preview = "夏洛克：信封边缘的红黏土来自南肯辛顿的马车轨道。",
                        avatars = listOf(
                            TheaterAvatarSpec("a-3", "夏洛克"),
                            TheaterAvatarSpec("a-4", "艾琳·艾德勒"),
                        ),
                    )
                    InfinityGroupDivider()
                    V2ProtoRoomCard(
                        title = "九号义体诊所",
                        time = "12/04",
                        perspectiveText = "玩家视角 · 锁定",
                        perspectiveAccent = domain.warning,
                        perspectiveIcon = Icons.Rounded.Lock,
                        lorebookBadge = "赛博新港",
                        meta = listOf("自然接话", "4 在场"),
                        preview = "义体医生推了推护目镜：这颗芯片的加密层不属于本地帮派。",
                        avatars = listOf(
                            TheaterAvatarSpec("a-5", "义体医生"),
                            TheaterAvatarSpec("a-6", "黑客·K"),
                        ),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = "导入角色卡",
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
            V2ProtoBottomNavBar()
        }
    }
}

// ── Frame 2: 外屏「剧场 → 设定」新增剧场全局默认模型 + 玩家人设 + 多世界书 ──────────

@Preview(name = "V2-02 外屏：剧场设定与全局默认模型", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TheaterV2_02_OuterHubSettingsGlobalModels() {
    InfinityTheme(preferences = v2ProtoPrefs(dark = false)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            V2ProtoHubHeader(title = "剧场")
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment(0, "房间", count = 3),
                        InfinitySegment(1, "角色", count = 8),
                        InfinitySegment(2, "设定"),
                    ),
                    selected = 2,
                    onSelect = {},
                    fillWidth = true,
                    compact = true,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfinitySettingsSection(
                    title = "剧场默认模型",
                    footer = "当房间通用模型与 NPC 专属模型均未覆盖时，剧场将使用此处指定的全局默认模型。",
                    bottomSpacing = 0.dp,
                ) {
                    V2ProtoSelectRow(
                        icon = Icons.Rounded.SmartToy,
                        title = "默认聊天模型",
                        value = "Gemini 3.5 Flash",
                    )
                    InfinityGroupDivider()
                    V2ProtoSelectRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = "默认语音模型",
                        value = "跟随系统语音模型",
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "玩家人设",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                    )
                    InfinityButton(
                        text = "新建人设",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Add,
                    )
                }
                BettboxListGroup {
                    V2ProtoSimpleEntityRow(
                        icon = Icons.Rounded.Person,
                        title = "调查员·林舟",
                        subtitle = "报社夜间记者，随身携带怀表与胶片相机",
                        badge = "默认",
                    )
                    InfinityGroupDivider()
                    V2ProtoSimpleEntityRow(
                        icon = Icons.Rounded.Person,
                        title = "义体义警·灰鸦",
                        subtitle = "前安保外勤，熟悉下城区黑市通道",
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "世界书",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfinityButton(
                            text = "导入 JSON",
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.UploadFile,
                        )
                        InfinityButton(
                            text = "新建世界书",
                            onClick = {},
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Add,
                        )
                    }
                }
                BettboxListGroup {
                    V2ProtoSimpleEntityRow(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        title = "雾港克苏鲁设定集",
                        subtitle = "12 条词条 · 绑定于 1 个房间",
                    )
                    InfinityGroupDivider()
                    V2ProtoSimpleEntityRow(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        title = "维多利亚伦敦",
                        subtitle = "9 条词条 · 绑定于 1 个房间",
                    )
                    InfinityGroupDivider()
                    V2ProtoSimpleEntityRow(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        title = "赛博新港",
                        subtitle = "15 条词条 · 绑定于 1 个房间",
                    )
                }
            }
            V2ProtoBottomNavBar()
        }
    }
}

// ── Frame 3: 展开内屏（深色）停靠检视器「演员」页：在场/暂离分组 + GM 切换通知 ────

@Preview(name = "V2-03 内屏(深色)：停靠检视器演员在场/暂离分组", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun TheaterV2_03_InnerDockedInspectorCastAndAbsence() {
    InfinityTheme(preferences = v2ProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val palette = rememberTheaterObsidianPalette()
            Row(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
                V2ProtoNavRail()
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    V2ProtoStagePane(palette = palette, listExpanded = false)
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(palette.hairline))
                V2ProtoDockedInspectorShell(
                    activeTab = 1,
                    palette = palette,
                    modifier = Modifier.width(320.dp),
                ) {
                    V2ProtoCastTabContent(palette = palette)
                }
            }
        }
    }
}

// ── Frame 4: 展开内屏（浅色）右侧检视器内嵌下钻「编辑 NPC 人设、状态与模型」（零全屏弹窗）──

@Preview(name = "V2-04 内屏(浅色)：检视器内嵌编辑 NPC 席位（零全屏弹窗）", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun TheaterV2_04_InnerInPaneEditNpcSeat() {
    InfinityTheme(preferences = v2ProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val palette = rememberTheaterObsidianPalette()
            Row(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
                V2ProtoNavRail()
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    V2ProtoStagePane(palette = palette, listExpanded = false)
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(palette.hairline))
                V2ProtoInPaneSeatEditor(
                    palette = palette,
                    modifier = Modifier.width(320.dp),
                )
            }
        }
    }
}

// ── Frame 5: 展开内屏（浅色）右侧检视器第 4 页签「设置」：世界书 + 本房模型 + 玩家人设 ──

@Preview(name = "V2-05 内屏(浅色)：检视器「设置」世界书/房间模型/玩家人设", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun TheaterV2_05_InnerInPaneRoomSettingsLoreAndPersona() {
    InfinityTheme(preferences = v2ProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val palette = rememberTheaterObsidianPalette()
            Row(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
                V2ProtoNavRail()
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    V2ProtoStagePane(palette = palette, listExpanded = false)
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(palette.hairline))
                V2ProtoDockedInspectorShell(
                    activeTab = 3,
                    palette = palette,
                    modifier = Modifier.width(320.dp),
                ) {
                    V2ProtoRoomSettingsTabContent(palette = palette, showInlinePersonaEdit = true)
                }
            }
        }
    }
}

// ── Frame 6: 外屏半屏抽屉中的「设置」页签（4 枚页签不溢出、零嵌套全屏弹窗）──────────

@Preview(name = "V2-06 外屏：抽屉内 4 页签与房间设置（世界书/模型/人设）", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun TheaterV2_06_OuterBottomSheetSettings() {
    InfinityTheme(preferences = v2ProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val palette = rememberTheaterObsidianPalette()
            val scheme = MaterialTheme.colorScheme
            Box(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
                V2ProtoStagePane(palette = palette, listExpanded = null)
                // 半透明背景遮罩 + 底部限高抽屉
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.32f)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.86f),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = palette.chrome,
                        tonalElevation = 2.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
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
                                        .clip(CircleShape)
                                        .background(scheme.outlineVariant),
                                )
                            }
                            Text(
                                text = "状态、演员与房间设置",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                            V2ProtoInspectorTabStrip(activeTab = 3, docked = false)
                            HorizontalDivider(color = palette.hairline)
                            Box(modifier = Modifier.weight(1f)) {
                                V2ProtoRoomSettingsTabContent(palette = palette, showInlinePersonaEdit = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── 共享原型组件 ─────────────────────────────────────────────────────────────

@Composable
private fun V2ProtoHubHeader(title: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = InfinitySpacing.ScreenHorizontal + InfinitySpacing.XSmall, end = InfinitySpacing.ScreenHorizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = scheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        InfinityIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = "搜索",
            onClick = {},
            variant = InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Standard,
            tint = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(4.dp))
        InfinityTabHeaderCircleAction(
            icon = Icons.Rounded.Add,
            contentDescription = "新建",
            onClick = {},
        )
    }
}

@Composable
private fun V2ProtoRoomCard(
    title: String,
    time: String,
    perspectiveText: String,
    perspectiveAccent: Color,
    perspectiveIcon: ImageVector,
    lorebookBadge: String,
    meta: List<String>,
    preview: String,
    avatars: List<TheaterAvatarSpec>,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        TheaterStackedAvatars(items = avatars, size = 30.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TheaterTagBadge(text = perspectiveText, accent = perspectiveAccent, icon = perspectiveIcon)
                TheaterTagBadge(text = lorebookBadge, accent = domain.success, icon = Icons.AutoMirrored.Rounded.MenuBook)
            }
            InfinityMetaLine(
                segments = meta,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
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

@Composable
private fun V2ProtoSelectRow(
    icon: ImageVector,
    title: String,
    value: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun V2ProtoSimpleEntityRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                if (badge != null) {
                    TheaterTagBadge(text = badge, accent = scheme.primary)
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun V2ProtoBottomNavBar() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.ChatBubble, contentDescription = "对话", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.TheaterComedy, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    Text("剧场", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
            Icon(Icons.Rounded.LocalLibrary, contentDescription = "资料", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun V2ProtoNavRail() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(74.dp)
            .fillMaxHeight()
            .background(scheme.surfaceContainerLow)
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        V2ProtoRailItem(Icons.Rounded.ChatBubble, "对话", selected = false)
        V2ProtoRailItem(Icons.Rounded.TheaterComedy, "剧场", selected = true)
        V2ProtoRailItem(Icons.Rounded.LocalLibrary, "资料", selected = false)
        V2ProtoRailItem(Icons.Rounded.Settings, "设置", selected = false)
    }
}

@Composable
private fun V2ProtoRailItem(icon: ImageVector, label: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun V2ProtoStagePane(
    palette: TheaterObsidianPalette,
    listExpanded: Boolean?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(modifier = Modifier.fillMaxSize().background(palette.canvas)) {
        // 顶栏（64dp 与常规对话页与停靠检视器完全齐平）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.chrome)
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (listExpanded != null) {
                InfinityIconButton(
                    onClick = {},
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = if (listExpanded) "收起剧场列表" else "展开剧场列表",
                ) {
                    Icon(
                        if (listExpanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                }
            } else {
                InfinityIconButton(
                    onClick = {},
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "返回",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(19.dp))
                }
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TheaterTagBadge(text = "导演视角", accent = scheme.primary, icon = Icons.Rounded.Visibility)
                    TheaterTagBadge(text = "雾港克苏鲁", accent = domain.success, icon = Icons.AutoMirrored.Rounded.MenuBook)
                    Text("GM 控场", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
            InfinityIconButton(
                onClick = {},
                size = InfinityIconButtonSize.Compact,
                contentDescription = "状态与演员面板",
            ) {
                Icon(Icons.AutoMirrored.Rounded.ViewSidebar, contentDescription = null, modifier = Modifier.size(19.dp))
            }
            InfinityIconButton(
                onClick = {},
                size = InfinityIconButtonSize.Compact,
                contentDescription = "更多房间选项",
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = null, modifier = Modifier.size(19.dp))
            }
        }
        HorizontalDivider(color = palette.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // GM 切换 NPC 暂离的剧情事件条
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = domain.warning, modifier = Modifier.size(16.dp))
                    Text(
                        text = "雾港主持 将「守塔人·老陈」设为暂离：出远门前往港城采购煤油",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            // GM 消息
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                TheaterActorAvatar(name = "雾港主持", seed = "gm-1", isGm = true, size = 32.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("雾港主持", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                        TheaterTagBadge(text = "GM", accent = scheme.primary)
                    }
                    Text(
                        text = "海雾漫上二层石阶。老陈一早乘渡船去港城采购煤油了，塔楼里只剩你与艾琳两人，配电箱后方传来微弱的刮擦声。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "朗读") {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(16.dp))
                        }
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "重说") {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                        }
                    }
                }
            }

            // 艾琳回复
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                TheaterActorAvatar(name = "艾琳", seed = "a-1", size = 32.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("艾琳", style = MaterialTheme.typography.labelLarge, color = domain.info, fontWeight = FontWeight.SemiBold)
                        TheaterTagBadge(text = "DeepSeek R1", accent = scheme.onSurfaceVariant)
                    }
                    Text(
                        text = "“老陈出门前说过地下室门栓已经锈死了。林舟，你拿手电照着左侧，我来把配电箱的铁盖掀开。”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                }
            }
        }

        // 底部点名条（仅展示在场演员，老陈暂离后自动隐藏）+ 三态输入岛
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("点名：", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("艾琳") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("GM") })
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                border = BorderStroke(0.75.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("向全场发言…", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InfinityFilterChip(selected = true, onClick = {}, label = { Text("公开") })
                        InfinityFilterChip(
                            selected = false,
                            onClick = {},
                            leadingIcon = { Icon(Icons.Rounded.Lock, null, Modifier.size(12.dp)) },
                            label = { Text("私聊") },
                        )
                        InfinityFilterChip(selected = false, onClick = {}, label = { Text("旁白") })
                        Spacer(Modifier.weight(1f))
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Primary,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "发送",
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun V2ProtoDockedInspectorShell(
    activeTab: Int,
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(palette.chrome),
    ) {
        V2ProtoInspectorTabStrip(activeTab = activeTab, docked = true)
        HorizontalDivider(color = palette.hairline)
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun V2ProtoInspectorTabStrip(activeTab: Int, docked: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (docked) Modifier.heightIn(min = 64.dp) else Modifier)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityFilterChip(selected = activeTab == 0, onClick = {}, label = { Text("状态") })
        InfinityFilterChip(selected = activeTab == 1, onClick = {}, label = { Text("演员") })
        InfinityFilterChip(
            selected = activeTab == 2,
            onClick = {},
            leadingIcon = { Icon(Icons.Rounded.Hub, null, Modifier.size(12.dp)) },
            label = { Text("图谱") },
        )
        InfinityFilterChip(
            selected = activeTab == 3,
            onClick = {},
            leadingIcon = { Icon(Icons.Rounded.Tune, null, Modifier.size(12.dp)) },
            label = { Text("设置") },
        )
    }
}

@Composable
private fun V2ProtoCastTabContent(palette: TheaterObsidianPalette) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InfinityButton(
                text = "添加角色",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Group,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "拉入客串",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.SmartToy,
                modifier = Modifier.weight(1f),
            )
        }

        Text("在场（2）", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)

        V2ProtoCastActorCard(
            name = "雾港主持",
            seed = "gm-1",
            isGm = true,
            roleBadge = "GM",
            modelBadge = "跟随房间 · Gemini 3.5 Flash",
            modelOverridden = false,
            absentNote = null,
            palette = palette,
        )
        V2ProtoCastActorCard(
            name = "艾琳",
            seed = "a-1",
            isGm = false,
            roleBadge = "NPC",
            modelBadge = "专属 · DeepSeek R1",
            modelOverridden = true,
            absentNote = null,
            palette = palette,
        )

        Spacer(Modifier.height(2.dp))
        Text("暂离（1）", style = MaterialTheme.typography.labelMedium, color = domain.warning, fontWeight = FontWeight.SemiBold)

        V2ProtoCastActorCard(
            name = "守塔人·老陈",
            seed = "a-2",
            isGm = false,
            roleBadge = "暂离",
            modelBadge = "跟随房间 · Gemini 3.5 Flash",
            modelOverridden = false,
            absentNote = "去向：出远门前往港城采购煤油（GM 切换）",
            palette = palette,
        )

        Text(
            text = "已展开剧情的席位将保留以维护历史连贯，点按卡片可动态编辑人设、模型或切换在场/暂离。",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun V2ProtoCastActorCard(
    name: String,
    seed: String,
    isGm: Boolean,
    roleBadge: String,
    modelBadge: String,
    modelOverridden: Boolean,
    absentNote: String?,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val isAbsent = absentNote != null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isAbsent) 0.84f else 1f),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, if (isAbsent) domain.warning.copy(alpha = 0.4f) else palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TheaterActorAvatar(name = name, seed = seed, isGm = isGm, size = 34.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TheaterTagBadge(
                            text = roleBadge,
                            accent = when {
                                isAbsent -> domain.warning
                                isGm -> scheme.primary
                                else -> domain.info
                            },
                        )
                    }
                    TheaterTagBadge(
                        text = modelBadge,
                        accent = if (modelOverridden) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                InfinityIconButton(
                    onClick = {},
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "编辑 $name 人设与模型",
                ) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                }
            }
            if (absentNote != null) {
                Text(
                    text = absentNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = domain.warning,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityButton(
                    text = if (isAbsent) "回归在场" else "设为暂离",
                    onClick = {},
                    variant = if (isAbsent) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.DirectionsWalk,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "换模型 / 人设",
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun V2ProtoInPaneSeatEditor(
    palette: TheaterObsidianPalette,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(palette.chrome),
    ) {
        // 顶栏（64dp 与演播室齐平，内嵌二级返回，零全屏弹窗）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InfinityIconButton(
                onClick = {},
                size = InfinityIconButtonSize.Compact,
                contentDescription = "返回演员表",
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("编辑席位", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("守塔人·老陈 · NPC", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = palette.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("出场状态", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(0, "在场"),
                    InfinitySegment(1, "暂离"),
                ),
                selected = 1,
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
            InfinityTextField(
                value = "出远门前往港城采购煤油",
                onValueChange = {},
                label = { Text("暂离去向备注（对在场角色与 GM 可见）") },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("专属模型与语音", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            BettboxListGroup {
                V2ProtoSelectRow(Icons.Rounded.SmartToy, "聊天模型", "DeepSeek R1")
                InfinityGroupDivider()
                V2ProtoSelectRow(Icons.Rounded.RecordVoiceOver, "语音模型", "跟随默认")
            }

            Text("本房动态人设", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinityTextField(
                value = "守塔人·老陈",
                onValueChange = {},
                label = { Text("展示名称") },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = "在雾港守塔二十年的老船员，右腿微跛，熟悉潮汐与地下室机关。此刻正挂念灯塔旧账本。",
                onValueChange = {},
                label = { Text("角色档案与近期变化") },
                minLines = 2,
                maxLines = 4,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = domain.warning.copy(alpha = 0.08f),
                border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Lock, null, tint = domain.warning, modifier = Modifier.size(13.dp))
                        Text("秘密设定（仅导演与本人可见）", style = MaterialTheme.typography.labelSmall, color = domain.warning)
                    }
                    Text(
                        text = "此行去港城实际是为了把十年前沉船的黄铜罗盘交给神秘买家。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurface,
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = palette.card,
                border = BorderStroke(0.75.dp, palette.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("同时写回角色库", style = MaterialTheme.typography.labelLarge)
                        Text("默认关闭，仅更新本房间副本", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    Switch(checked = false, onCheckedChange = {})
                }
            }
        }

        HorizontalDivider(color = palette.hairline)
        Box(modifier = Modifier.padding(12.dp)) {
            InfinityButton(
                text = "保存本房改动",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Check,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun V2ProtoRoomSettingsTabContent(
    palette: TheaterObsidianPalette,
    showInlinePersonaEdit: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 本房通用模型
        Text("本房通用模型", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
        BettboxListGroup {
            V2ProtoSelectRow(
                icon = Icons.Rounded.SmartToy,
                title = "房间聊天模型",
                value = "Gemini 3.5 Flash",
            )
        }

        // 2. 已绑定世界书（动态增删与刷新）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("绑定世界书（2）", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinityButton(
                text = "绑定世界书",
                onClick = {},
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Add,
            )
        }
        BettboxListGroup {
            V2ProtoBoundLorebookRow("雾港克苏鲁设定集", "12 条词条 · 已同步")
            InfinityGroupDivider()
            V2ProtoBoundLorebookRow("海事灯塔手册", "5 条词条 · 有更新")
        }

        // 3. 本房玩家人设（动态切换与热编辑）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("本房玩家人设", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinityButton(
                text = "切换人设",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.SwapHoriz,
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Large,
            color = palette.card,
            border = BorderStroke(0.75.dp, palette.hairline),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Person, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("调查员·林舟", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("报社夜间记者，右臂轻伤包扎中", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    if (!showInlinePersonaEdit) {
                        InfinityButton(
                            text = "编辑",
                            onClick = {},
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                        )
                    }
                }
                if (showInlinePersonaEdit) {
                    InfinityTextField(
                        value = "调查员·林舟",
                        onValueChange = {},
                        label = { Text("玩家名称") },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = "报社夜间记者，随身携带怀表与手电，刚才在暗礁擦伤了右臂。",
                        onValueChange = {},
                        label = { Text("本房玩家设定") },
                        minLines = 2,
                        maxLines = 3,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("同时写回人设库", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Switch(checked = false, onCheckedChange = {})
                    }
                    InfinityButton(
                        text = "应用人设更新",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Check,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 4. 发言调度与规则
        Text("发言调度与规则", style = MaterialTheme.typography.labelMedium, color = scheme.primary, fontWeight = FontWeight.SemiBold)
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
        BettboxListGroup {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("单次接力上限", style = MaterialTheme.typography.titleSmall)
                InfinityInlineStepper(
                    title = "单次接力上限",
                    value = "3",
                    onDecrease = {},
                    onIncrease = {},
                    canDecrease = true,
                    canIncrease = true,
                )
            }
            InfinityGroupDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("允许 NPC 幕后私聊", style = MaterialTheme.typography.titleSmall)
                    Text("默认关闭", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
                Switch(checked = false, onCheckedChange = {})
            }
        }
    }
}

@Composable
private fun V2ProtoBoundLorebookRow(title: String, meta: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "刷新世界书快照") {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
        }
        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "解绑世界书") {
            Icon(Icons.Rounded.Close, null, Modifier.size(16.dp))
        }
    }
}
