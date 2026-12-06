package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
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
import com.promenar.infinity.ui.story.TheaterSelectRow
import com.promenar.infinity.ui.story.TheaterStackedAvatars
import com.promenar.infinity.ui.story.TheaterTagBadge
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

private fun foldProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
    pureBlack = true,
    hapticsEnabled = true,
    statusHapticsEnabled = true,
)

// ── Frame 1: 展开内屏「世界书编辑」收进剧场右列（浅色，对齐 Find N5 实机） ───────────────

@Preview(name = "Fold-01 内屏：世界书编辑在右列", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun FoldProto_01_InnerLorebookRightPane() {
    InfinityTheme(preferences = foldProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            FoldTheaterInnerFrame(
                activeSubTab = "设定",
                leftContent = {
                    ProtoSettingsLeftColumn(selectedLorebook = "雾港克苏鲁")
                },
                rightContent = {
                    ProtoLorebookEditorPane()
                },
            )
        }
    }
}

// ── Frame 2: 展开内屏「角色卡编辑」收进剧场右列（深色） ──────────────────────────────────

@Preview(name = "Fold-02 内屏：角色卡编辑在右列", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun FoldProto_02_InnerCharacterRightPane() {
    InfinityTheme(preferences = foldProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            FoldTheaterInnerFrame(
                activeSubTab = "角色",
                leftContent = {
                    ProtoCharactersLeftColumn(selectedName = "艾琳")
                },
                rightContent = {
                    ProtoCharacterEditorPane()
                },
            )
        }
    }
}

// ── Frame 3: 展开内屏「玩家人设编辑」520dp 居中浮层（不切走右侧房间） ─────────────────────

@Preview(name = "Fold-03 内屏：玩家人设 520dp 居中浮层", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun FoldProto_03_InnerPersonaCenteredSheet() {
    InfinityTheme(preferences = foldProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            Box(modifier = Modifier.fillMaxSize()) {
                FoldTheaterInnerFrame(
                    activeSubTab = "设定",
                    leftContent = { ProtoSettingsLeftColumn(selectedLorebook = null) },
                    rightContent = { ProtoActiveRoomPlaceholder() },
                )
                ProtoCenteredSheetOverlay(
                    title = "编辑玩家人设",
                    maxWidth = 520.dp,
                    trailing = {
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "删除") {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    },
                ) {
                    ProtoPersonaEditorFields()
                }
            }
        }
    }
}

// ── Frame 4: 展开内屏「新建剧场房间」收进剧场右列（深色） ────────────────────────────────

@Preview(name = "Fold-04 内屏：新建房间在右列", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun FoldProto_04_InnerCreateRoomRightPane() {
    InfinityTheme(preferences = foldProtoPrefs(dark = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            FoldTheaterInnerFrame(
                activeSubTab = "房间",
                leftContent = { ProtoRoomsLeftColumn() },
                rightContent = { ProtoCreateRoomPane() },
            )
        }
    }
}

// ── Frame 5: 展开内屏「460dp 紧凑分组选择浮层」示例（绑定世界书多选） ─────────────────────

@Preview(name = "Fold-05 内屏：460dp 紧凑选择浮层", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun FoldProto_05_InnerCompactPickerSheet() {
    InfinityTheme(preferences = foldProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            Box(modifier = Modifier.fillMaxSize()) {
                FoldTheaterInnerFrame(
                    activeSubTab = "房间",
                    leftContent = { ProtoRoomsLeftColumn() },
                    rightContent = { ProtoActiveRoomPlaceholder() },
                )
                ProtoCenteredSheetOverlay(
                    title = "绑定世界书",
                    maxWidth = 460.dp,
                ) {
                    BettboxListGroup {
                        ProtoPickerRow("雾港克苏鲁", "12 条词条 · 扫描深度 20 条", selected = true)
                        InfinityGroupDivider()
                        ProtoPickerRow("贝克街维多利亚档案", "8 条词条 · 扫描深度 20 条", selected = false)
                        InfinityGroupDivider()
                        ProtoPickerRow("新港赛博义体百科", "16 条词条 · 扫描深度 24 条", selected = false)
                    }
                }
            }
        }
    }
}

// ── Frame 6: 展开内屏「编辑日常智能体」640dp 居中限宽表单 ─────────────────────────────────

@Preview(name = "Fold-06 内屏：智能体编辑 640dp 居中", widthDp = 814, heightDp = 898, showBackground = true)
@Composable
fun FoldProto_06_InnerAgentEditCentered() {
    InfinityTheme(preferences = foldProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            ProtoAgentEditCenteredScreen()
        }
    }
}

// ── Frame 7: 折叠外屏「玩家人设编辑」同源底部面板（412×915dp） ────────────────────────────

@Preview(name = "Fold-07 外屏：玩家人设底部面板", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun FoldProto_07_OuterPersonaSheet() {
    InfinityTheme(preferences = foldProtoPrefs(dark = false)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            val scheme = MaterialTheme.colorScheme
            Box(modifier = Modifier.fillMaxSize().background(scheme.background)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    ProtoHubHeader(title = "剧场")
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment("房间", "房间", count = 2),
                                InfinitySegment("角色", "角色", count = 3),
                                InfinitySegment("设定", "设定"),
                            ),
                            selected = "设定",
                            onSelect = {},
                            fillWidth = true,
                            compact = true,
                        )
                    }
                    ProtoSettingsLeftColumn(selectedLorebook = null)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.32f)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = scheme.surfaceContainerLowest,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(top = 12.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .width(40.dp)
                                    .height(4.dp)
                                    .background(scheme.outlineVariant, CircleShape),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "编辑玩家人设",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "删除") {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            ProtoPersonaEditorFields()
                        }
                    }
                }
            }
        }
    }
}

// ── Shared Prototype Building Blocks ─────────────────────────────────────────

@Composable
private fun FoldTheaterInnerFrame(
    activeSubTab: String,
    leftContent: @Composable () -> Unit,
    rightContent: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxSize().background(scheme.background)) {
        // Left NavigationRail (80dp)
        Column(
            modifier = Modifier
                .width(80.dp)
                .fillMaxHeight()
                .background(scheme.surface)
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProtoRailItem(Icons.Rounded.ChatBubble, "对话", selected = false)
            ProtoRailItem(Icons.Rounded.TheaterComedy, "剧场", selected = true)
            ProtoRailItem(Icons.Rounded.LocalLibrary, "资料", selected = false)
            ProtoRailItem(Icons.Rounded.Settings, "设置", selected = false)
        }
        // Left Theater List Pane (304dp)
        Column(
            modifier = Modifier
                .width(304.dp)
                .fillMaxHeight()
                .background(scheme.background),
        ) {
            ProtoHubHeader(title = "剧场")
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment("房间", "房间", count = 2),
                        InfinitySegment("角色", "角色", count = 3),
                        InfinitySegment("设定", "设定"),
                    ),
                    selected = activeSubTab,
                    onSelect = {},
                    fillWidth = true,
                    compact = true,
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                leftContent()
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(scheme.outlineVariant.copy(alpha = 0.45f)),
        )
        // Right Detail Pane (~429dp)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(scheme.background),
        ) {
            rightContent()
        }
    }
}

@Composable
private fun ProtoRailItem(icon: ImageVector, label: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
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
private fun ProtoHubHeader(title: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "搜索") {
            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        InfinityTabHeaderCircleAction(
            icon = Icons.Rounded.Add,
            contentDescription = "新建",
            onClick = {},
        )
    }
}

@Composable
private fun ProtoDetailPaneTopBar(
    title: String,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
            InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "关闭") {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
private fun ProtoSettingsLeftColumn(selectedLorebook: String?) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfinitySettingsSection(title = "剧场默认模型", bottomSpacing = 0.dp) {
            TheaterSelectRow(Icons.Rounded.SmartToy, "默认聊天模型", "Gemini 3.8 Flash", onClick = {})
            InfinityGroupDivider()
            TheaterSelectRow(Icons.Rounded.RecordVoiceOver, "默认语音模型", "跟随系统语音模型", onClick = {})
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("玩家人设", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            InfinityButton("新建人设", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Add)
        }
        BettboxListGroup {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TheaterActorAvatar(name = "林舟", seed = "linzhou", size = 34.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("林舟", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        TheaterTagBadge("默认", accent = scheme.primary)
                    }
                    Text("雾港报社夜间调查记者", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("世界书", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfinityButton("导入", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.UploadFile)
                InfinityButton("新建", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Add)
            }
        }
        BettboxListGroup {
            listOf(
                Triple("雾港克苏鲁", "扫描深度 20 条", "绑定于 1 个房间"),
                Triple("贝克街档案", "扫描深度 20 条", "绑定于 1 个房间"),
            ).forEachIndexed { idx, (name, depth, bound) ->
                if (idx > 0) InfinityGroupDivider()
                val sel = name == selectedLorebook
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (sel) Modifier.background(scheme.primary.copy(alpha = 0.12f)) else Modifier)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = if (idx == 0) domain.success else scheme.primary, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, color = if (sel) scheme.primary else scheme.onSurface)
                        InfinityMetaLine(segments = listOf(depth, bound), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ProtoCharactersLeftColumn(selectedName: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityButton("PNG / JSON", onClick = {}, variant = InfinityButtonVariant.AccentSurface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.UploadFile, modifier = Modifier.weight(1f))
            InfinityButton("引入智能体", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.SmartToy, modifier = Modifier.weight(1f))
        }
        BettboxListGroup {
            listOf(
                Triple("雾港主持", "克苏鲁跑团控场与旁白", true),
                Triple("艾琳", "手持黄铜提灯的档案员", false),
                Triple("守塔人·老陈", "守塔二十年的老水手", false),
            ).forEachIndexed { idx, (name, desc, isGm) ->
                if (idx > 0) InfinityGroupDivider()
                val sel = name == selectedName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (sel) Modifier.background(scheme.primary.copy(alpha = 0.14f)) else Modifier)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TheaterActorAvatar(name = name, seed = name, isGm = isGm, size = 36.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (sel) scheme.primary else scheme.onSurface)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ProtoRoomsLeftColumn() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部故事") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("雾港克苏鲁") })
            InfinityFilterChip(selected = false, onClick = {}, label = { Text("贝克街") })
        }
        InfinitySettingsSection(title = "全部剧场房间", bottomSpacing = 0.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.primary.copy(alpha = 0.10f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TheaterStackedAvatars(
                    items = listOf(
                        TheaterAvatarSpec("gm", "雾港主持", isGm = true),
                        TheaterAvatarSpec("irene", "艾琳"),
                    ),
                    size = 28.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("雾港第七夜", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        TheaterTagBadge("导演视角", accent = scheme.primary, icon = Icons.Rounded.Visibility)
                        TheaterTagBadge("雾港克苏鲁", accent = domain.success, icon = Icons.AutoMirrored.Rounded.MenuBook)
                    }
                    InfinityMetaLine(segments = listOf("GM 控场", "在场 2 · 暂离 1"), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityButton("导入角色卡", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.UploadFile, modifier = Modifier.weight(1f))
            InfinityButton("新建房间", onClick = {}, variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Add, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ProtoLorebookEditorPane() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(modifier = Modifier.fillMaxSize()) {
        ProtoDetailPaneTopBar(
            title = "编辑世界书",
            subtitle = "雾港克苏鲁 · 3 条词条",
            actions = {
                InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "导出 JSON") {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "删除") {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityTextField(value = "雾港克苏鲁", onValueChange = {}, label = { Text("世界书名称") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
            InfinityTextField(value = "1920 年代潮汐雾港、灯塔守夜规程与深海异常目击记录。", onValueChange = {}, label = { Text("简介") }, minLines = 2, maxLines = 3, compact = true, modifier = Modifier.fillMaxWidth())
            BettboxListGroup {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("扫描最近消息深度", style = MaterialTheme.typography.titleSmall)
                    InfinityInlineStepper(title = "扫描深度", value = "20", onDecrease = {}, onIncrease = {}, canDecrease = true, canIncrease = true)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("设定词条 (3)", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                InfinityButton("添加词条", onClick = {}, variant = InfinityButtonVariant.AccentSurface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Add)
            }
            BettboxListGroup {
                listOf(
                    Triple("雾港灯塔守夜规程", "每逢浓雾涨潮必须点燃三号备用煤油灯，严禁深夜开启北侧栈门。", true to null),
                    Triple("浓雾中的铜钟声", "只有曾在雾港失踪过的人才能听见水下沉钟的三次敲击。", false to "GM"),
                    Triple("老码头补给船", "每周三午后停靠一次，负责运送煤油、咸肉与外港旧报。", false to null),
                ).forEachIndexed { idx, (title, body, meta) ->
                    if (idx > 0) InfinityGroupDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (meta.first) TheaterTagBadge("常驻")
                                if (meta.second != null) TheaterTagBadge("仅 ${meta.second}", accent = domain.warning, icon = Icons.Rounded.Lock)
                            }
                            Text(body, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "删除词条") {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            InfinityButton("保存世界书", onClick = {}, variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ProtoCharacterEditorPane() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(modifier = Modifier.fillMaxSize()) {
        ProtoDetailPaneTopBar(
            title = "编辑角色",
            subtitle = "艾琳 · 角色库模板",
            actions = {
                InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "导出") {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "删除") {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterActorAvatar(name = "艾琳", seed = "irene", size = 52.dp)
                InfinityButton("更换头像", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Image)
            }
            InfinityTextField(value = "艾琳", onValueChange = {}, label = { Text("角色名称") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
            InfinityTextField(value = "手持黄铜提灯的冷静档案员", onValueChange = {}, label = { Text("一句话简介") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
            InfinityTextField(value = "克苏鲁, 调查员", onValueChange = {}, label = { Text("标签") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
            InfinityTextField(value = "出身雾港档案馆，习惯随身携带黄铜提灯与防水手账，遇险时先记录线索再做判断。", onValueChange = {}, label = { Text("角色档案") }, minLines = 3, maxLines = 4, compact = true, modifier = Modifier.fillMaxWidth())
            InfinitySettingsSection(title = "模型与语音", bottomSpacing = 0.dp) {
                TheaterSelectRow(Icons.Rounded.SmartToy, "专属聊天模型", "跟随房间 / 剧场默认", onClick = {})
                InfinityGroupDivider()
                TheaterSelectRow(Icons.Rounded.RecordVoiceOver, "专属语音模型", "跟随默认语音模型", onClick = {})
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = domain.warning.copy(alpha = 0.10f),
                border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.40f)),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(14.dp))
                        Text("角色秘密（仅导演与角色本人可见）", style = MaterialTheme.typography.labelMedium, color = domain.warning, fontWeight = FontWeight.SemiBold)
                    }
                    InfinityTextField(value = "她隐瞒了自己曾在 1924 年海难名单中出现过的真相。", onValueChange = {}, minLines = 2, maxLines = 3, compact = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            InfinityButton("保存角色", onClick = {}, variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ProtoCreateRoomPane() {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        ProtoDetailPaneTopBar(title = "新建剧场房间", subtitle = "在右侧配置后直接开演")
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityTextField(value = "贝克街午夜密室", onValueChange = {}, label = { Text("房间标题") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
            InfinityTextField(value = "雨滴敲打着二楼壁炉旁的玻璃窗，门外传来急促的脚步声。", onValueChange = {}, label = { Text("开场白（可选）") }, minLines = 2, maxLines = 3, compact = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProtoPerspectiveCard("导演视角", "可见全部幕后与秘密", Icons.Rounded.Visibility, selected = false, modifier = Modifier.weight(1f))
                ProtoPerspectiveCard("玩家视角", "屏蔽剧透，沉浸体验", Icons.Rounded.VisibilityOff, selected = true, modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("出场演员 (2)", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfinityButton("角色库", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Group)
                    InfinityButton("客串智能体", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.SmartToy)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfinityFilterChip(selected = true, onClick = {}, label = { Text("雾港主持 (GM)") })
                InfinityFilterChip(selected = false, onClick = {}, label = { Text("艾琳") })
            }
            InfinitySettingsSection(title = "设定与节奏", bottomSpacing = 0.dp) {
                TheaterSelectRow(Icons.Rounded.Person, "玩家人设", "林舟", onClick = {})
                InfinityGroupDivider()
                TheaterSelectRow(Icons.AutoMirrored.Rounded.MenuBook, "绑定世界书", "已选 1 本", onClick = {})
                InfinityGroupDivider()
                TheaterSelectRow(Icons.Rounded.SmartToy, "房间聊天模型", "跟随剧场默认（Gemini 3.8 Flash）", onClick = {})
                InfinityGroupDivider()
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("发言调度", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("MANUAL", "手动"),
                            InfinitySegment("ROUND_ROBIN", "轮转"),
                            InfinitySegment("NATURAL", "自然"),
                            InfinitySegment("GM_LED", "GM"),
                        ),
                        selected = "GM_LED",
                        onSelect = {},
                        fillWidth = true,
                        compact = true,
                    )
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            InfinityButton("创建并进入房间", onClick = {}, variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ProtoPerspectiveCard(title: String, subtitle: String, icon: ImageVector, selected: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Large,
        color = if (selected) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 1.25.dp else 0.75.dp, if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(icon, contentDescription = null, tint = if (selected) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
private fun ProtoPersonaEditorFields() {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TheaterActorAvatar(name = "林舟", seed = "linzhou", size = 50.dp)
            InfinityButton("更换头像", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Image)
        }
        InfinityTextField(value = "林舟", onValueChange = {}, label = { Text("人设名称") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
        InfinityTextField(value = "雾港报社夜间调查记者，擅长拆解旧案与海事档案。", onValueChange = {}, label = { Text("公开简介") }, minLines = 2, maxLines = 4, compact = true, modifier = Modifier.fillMaxWidth())
        InfinityTextField(value = "右臂有旧伤，口袋里藏着半张未寄出的电报。", onValueChange = {}, label = { Text("背景秘密（可选）") }, minLines = 2, maxLines = 3, compact = true, modifier = Modifier.fillMaxWidth())
        BettboxListGroup {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("设为新房间默认玩家人设", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                Switch(checked = true, onCheckedChange = {})
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityButton("取消", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, modifier = Modifier.weight(0.8f))
            InfinityButton("保存人设", onClick = {}, variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Check, modifier = Modifier.weight(1.2f))
        }
    }
}

@Composable
private fun ProtoCenteredSheetOverlay(
    title: String,
    maxWidth: Dp,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = scheme.surfaceContainerLowest,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.56f)),
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    trailing?.invoke()
                    InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "关闭") {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                content()
            }
        }
    }
}

@Composable
private fun ProtoPickerRow(title: String, subtitle: String?, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(scheme.primary.copy(alpha = 0.10f)) else Modifier)
            .clickable {}
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ProtoActiveRoomPlaceholder() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("雾港第七夜", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TheaterTagBadge("导演视角", accent = scheme.primary, icon = Icons.Rounded.Visibility)
                    TheaterTagBadge("雾港克苏鲁", accent = domain.success, icon = Icons.AutoMirrored.Rounded.MenuBook)
                    Text("GM 控场", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Column(
            modifier = Modifier.weight(1f).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = InfinityShapeTokens.Large,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "浓雾漫过灯塔栈桥，远处传来了三声低沉的雾笛。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoAgentEditCenteredScreen() {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize().background(scheme.background)) {
        // Full-width top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityIconButton(onClick = {}, contentDescription = "返回") {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text("编辑智能体", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        // Centered 640dp max-width body column
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(34.dp))
                    }
                    Text("Infinity-Code", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("通用 Coding 与工程协作智能体", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                InfinitySettingsSection(title = "基础信息", bottomSpacing = 0.dp) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            InfinityTextField(value = "Infinity-Code", onValueChange = {}, label = { Text("名称") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
                            InfinityTextField(value = "通用 Coding 与架构评审助手", onValueChange = {}, label = { Text("简介") }, singleLine = true, compact = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                InfinitySettingsSection(title = "模型与运行配置", bottomSpacing = 0.dp) {
                    TheaterSelectRow(Icons.Rounded.SmartToy, "默认模型", "Gemini 3.8 Flash · Gemini", onClick = {})
                    InfinityGroupDivider()
                    TheaterSelectRow(Icons.Rounded.Tune, "采样与推理参数", "默认平衡档", onClick = {})
                    InfinityGroupDivider()
                    TheaterSelectRow(Icons.Rounded.Lock, "系统提示词", "已配置 1,240 字", onClick = {})
                }
                InfinitySettingsSection(title = "工作区与记忆", bottomSpacing = 0.dp) {
                    TheaterSelectRow(Icons.Rounded.LocalLibrary, "默认工作区", "不绑定（新建私有空间）", onClick = {})
                    InfinityGroupDivider()
                    TheaterSelectRow(Icons.Rounded.Settings, "知识库与技能", "已启用 4 个技能包", onClick = {})
                }
            }
        }
    }
}
