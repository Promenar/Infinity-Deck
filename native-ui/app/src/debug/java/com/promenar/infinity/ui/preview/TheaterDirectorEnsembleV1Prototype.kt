package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 剧场导演模式与长篇群像创作升级高保真原型 · theater-director-ensemble-v1
// 严格遵循视觉与交互宪法：
// - 双轴解耦：参与模式（扮演模式 / 导演模式）与信息视角（玩家视角 / 上帝视角）
// - 导演模式固定单导演全局视角，不显示视角切换、防剧透锁、玩家人设与私聊频道
// - 全站零 Emoji、零冗余散落小灰字脚注、同组兄弟行严格等高、下拉选单紧贴入口零脱节
// - 整编小说章节直接复用房间绑定协作者智能体会话（studioSessionId），零黑盒编辑器
// =================================================================================================

private fun directorProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

private enum class ProtoParticipationMode { ROLEPLAY, DIRECTOR }
private enum class ProtoPerspective { PLAYER, OMNISCIENT }
private enum class ProtoComposerChannel { DIRECTOR_CUE, NARRATOR }
private enum class ProtoInspectorTab { STATE, CAST, STUDIO, SETTINGS }

@Composable
private fun DirectorProtoTheme(
    dark: Boolean,
    desktop: Boolean = false,
    content: @Composable () -> Unit,
) {
    val caps = PlatformCapabilities(isDesktop = desktop)
    InfinityTheme(preferences = directorProtoPrefs(dark)) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            LocalPlatformCapabilities provides caps,
        ) {
            content()
        }
    }
}

@Composable
private fun DirectorProtoFrame(
    dark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = if (dark) InfinityObsidianSolidContainer else scheme.background,
        contentColor = scheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.30f else 0.55f)),
    ) {
        content()
    }
}

@Composable
private fun DirectorProtoSectionLabel(text: String) {
    Text(
        text = text,
        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun DirectorProtoDropdownSlot(
    value: String,
    accentTint: Color? = null,
    leadingIcon: ImageVector? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val fg = accentTint ?: scheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (accentTint != null) accentTint.copy(alpha = 0.14f) else Color.Transparent,
        border = if (accentTint != null) BorderStroke(0.6.dp, accentTint.copy(alpha = 0.35f)) else null,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (accentTint != null) 8.dp else 2.dp,
                vertical = if (accentTint != null) 4.dp else 2.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = value,
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = fg,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private data class DirectorProtoMenuEntry(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector,
    val selected: Boolean = false,
    val destructive: Boolean = false,
)

@Composable
private fun DirectorProtoAttachedMenu(
    entries: List<DirectorProtoMenuEntry>,
    width: Dp = 220.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier.width(width),
        shape = InfinityShapeTokens.Large,
        color = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.38f else 0.55f)),
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            entries.forEach { item ->
                val fg = when {
                    item.destructive -> scheme.error
                    item.selected -> scheme.primary
                    else -> scheme.onSurface
                }
                val bg = if (item.selected) scheme.primary.copy(alpha = if (dark) 0.14f else 0.10f) else Color.Transparent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Medium)
                        .background(bg)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(17.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = item.title,
                            style = InfinityTypography.bodyMedium.copy(
                                fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.subtitle != null) {
                            Text(
                                text = item.subtitle,
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (item.selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorProtoTagPill(
    text: String,
    accent: Color,
    icon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = text,
                style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

// =================================================================================================
// 1. 建房页：参与模式拆分 + 「上帝视角」更名（扮演模式 vs 导演模式对比）
// =================================================================================================

@Composable
private fun CreateRoomModePane(
    mode: ProtoParticipationMode,
    perspective: ProtoPerspective,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    DirectorProtoFrame(dark = dark, modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部导航栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "返回",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "新建剧场房间",
                    style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                InfinityButton(
                    text = "创建",
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    onClick = {},
                )
            }
            HorizontalDivider(thickness = 0.6.dp, color = scheme.outlineVariant.copy(alpha = 0.25f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 房间标题
                InfinityTextField(
                    value = if (mode == ProtoParticipationMode.DIRECTOR) "帝国暗面 · 第四十九章" else "极寒纪元：零下四十度",
                    onValueChange = {},
                    label = { Text("房间标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 参与模式（核心新轴：扮演模式 vs 导演模式；零额外灰字说明）
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DirectorProtoSectionLabel("参与模式")
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment(
                                value = ProtoParticipationMode.ROLEPLAY,
                                label = "扮演模式",
                                leading = {
                                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                            ),
                            InfinitySegment(
                                value = ProtoParticipationMode.DIRECTOR,
                                label = "导演模式",
                                leading = {
                                    Icon(Icons.Rounded.MovieFilter, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                            ),
                        ),
                        selected = mode,
                        onSelect = {},
                        fillWidth = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (mode == ProtoParticipationMode.ROLEPLAY) {
                    // 仅扮演模式显示：信息视角（旧「导演模式」已更名为「上帝视角」）
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DirectorProtoSectionLabel("信息视角")
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment(
                                    value = ProtoPerspective.PLAYER,
                                    label = "玩家视角",
                                    leading = {
                                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                ),
                                InfinitySegment(
                                    value = ProtoPerspective.OMNISCIENT,
                                    label = "上帝视角",
                                    leading = {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                ),
                            ),
                            selected = perspective,
                            onSelect = {},
                            fillWidth = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // 扮演模式：防剧透锁定（仅玩家视角显示）+ 玩家人设（严格同高、单行副标题）
                    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                        if (perspective == ProtoPerspective.PLAYER) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("硬核防剧透锁定", style = InfinityTypography.titleSmall, maxLines = 1)
                                    Text(
                                        "完结前不可切至上帝视角",
                                        style = InfinityTypography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                InfinitySwitch(checked = false, onCheckedChange = {})
                            }
                            InfinityGroupDivider()
                        }
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Person,
                            title = "玩家人设",
                            subtitle = "林澈 · 列车见习机械师",
                            showChevron = true,
                            onClick = {},
                        )
                    }
                }

                // 叙事与调度配置（扮演/导演共用统一容器，导演模式自动切换为群像小说体默认档）
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DirectorProtoSectionLabel("叙事与调度")
                    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                        InfinitySettingsItem(
                            icon = Icons.Rounded.AutoStories,
                            title = "叙事风格",
                            subtitle = if (mode == ProtoParticipationMode.DIRECTOR) "第三人称群像长文" else "跑团回合对戏",
                            trailingContent = {
                                DirectorProtoDropdownSlot(
                                    if (mode == ProtoParticipationMode.DIRECTOR) "群像小说体" else "跑团对戏",
                                )
                            },
                            onClick = {},
                        )
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Tune,
                            title = "发言调度",
                            subtitle = if (mode == ProtoParticipationMode.DIRECTOR) "主持人统一排戏" else "自然接话",
                            trailingContent = {
                                DirectorProtoDropdownSlot(
                                    if (mode == ProtoParticipationMode.DIRECTOR) "主持人调度" else "自然模式",
                                )
                            },
                            onClick = {},
                        )
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Groups,
                            title = "参演角色",
                            subtitle = if (mode == ProtoParticipationMode.DIRECTOR) "何瑞斯、李哲、索恩 等 6 人" else "沈青、老魏 等 3 人",
                            showChevron = true,
                            onClick = {},
                        )
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Folder,
                            title = "外部资料库",
                            subtitle = if (mode == ProtoParticipationMode.DIRECTOR) "帝国暗面 · 含 1 份仅主持大纲" else "未挂载",
                            showChevron = true,
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 2. 导演模式舞台：OOC「导演指令」时间线 + 输入浮岛（导演指令 2 项下拉 / 旁白自动接演）
// =================================================================================================

@Composable
private fun DirectorStagePane(
    channel: ProtoComposerChannel,
    showChannelMenu: Boolean,
    narratorAutoRelay: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    DirectorProtoFrame(dark = dark, modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部栏：导演模式无「视角切换眼睛图标」，只保留当前模式与场景徽标
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "返回",
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "帝国暗面 · 第四十九章",
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DirectorProtoTagPill("导演模式", scheme.tertiary, Icons.Rounded.MovieFilter)
                        Text(
                            text = "火星南极冰原",
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "检视器",
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = scheme.outlineVariant.copy(alpha = 0.22f))

            // 舞台时间线
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 章节书签锚点
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.6.dp, color = scheme.outlineVariant.copy(alpha = 0.35f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                        Text(
                            text = "第四十九章 · 冰原共振",
                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = scheme.primary,
                        )
                    }
                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.6.dp, color = scheme.outlineVariant.copy(alpha = 0.35f))
                }

                // OOC 导演指令条（紧凑戏外场记卡片，清晰区分于正文，整编小说自动剥离）
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = scheme.tertiary.copy(alpha = if (dark) 0.10f else 0.07f),
                    border = BorderStroke(0.75.dp, scheme.tertiary.copy(alpha = 0.34f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .width(3.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(scheme.tertiary),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.MovieFilter,
                                    contentDescription = null,
                                    tint = scheme.tertiary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "导演指令",
                                    style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.tertiary,
                                )
                                Text(
                                    text = "戏外",
                                    style = InfinityTypography.labelSmall.copy(fontSize = 10.sp),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "切入火星南极地下井口，让何瑞斯与李哲就“是否激活共振仪”产生正面分歧，留半拍悬念给外围警戒哨。",
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurface.copy(alpha = 0.90f),
                            )
                        }
                    }
                }

                // 旁白正文块
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = scheme.surfaceContainerLow.copy(alpha = if (dark) 0.65f else 0.85f),
                    border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.25f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = domain.warning, modifier = Modifier.size(13.dp))
                            Text(
                                text = "旁白",
                                style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = domain.warning,
                            )
                        }
                        Text(
                            text = "风雪拍打着冰层下的铅钢闸门，探针读数在零下八十度的寒雾里发出断续蜂鸣。井壁深处，一道暗绿色的脉冲顺着古老电缆爬上控制台。",
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurface,
                        )
                    }
                }

                // 角色群像对戏卡片（无玩家化身参与）
                DirectorProtoActorCard(
                    name = "何瑞斯",
                    roleTag = "机械教勘探官",
                    body = "他按住护目镜边缘，指节在低温里发白：“读数已经越过红线，立刻切断主回路。再晚十秒，底下沉睡的东西会把整座穹顶听成信标。”",
                    accent = scheme.primary,
                    dark = dark,
                )
                DirectorProtoActorCard(
                    name = "李哲",
                    roleTag = "舰队情报参谋",
                    body = "李哲没有松开启动阀，目光仍死死锁在频谱图上：“这是三百年来唯一一次完整回波。现在断电，我们连对手在哪颗星区都无从反推。”",
                    accent = domain.info,
                    dark = dark,
                )
            }

            // 底部输入浮岛（紧贴触发按钮上方展示 2 项通道下拉，零脱节空隙）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                val islandBorder = when (channel) {
                    ProtoComposerChannel.DIRECTOR_CUE -> BorderStroke(1.1.dp, scheme.tertiary.copy(alpha = 0.50f))
                    ProtoComposerChannel.NARRATOR -> BorderStroke(1.1.dp, domain.warning.copy(alpha = 0.50f))
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
                    border = islandBorder,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // 顶部在场演员条（无玩家）
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DirectorProtoCastChip("何瑞斯", scheme.primary)
                            DirectorProtoCastChip("李哲", domain.info)
                            DirectorProtoCastChip("旁白", domain.warning)
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "在场 2/6",
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f),
                        )

                        // 输入区
                        Text(
                            text = when (channel) {
                                ProtoComposerChannel.DIRECTOR_CUE -> "输入戏外导演指令，指导下一幕节奏与冲突…"
                                ProtoComposerChannel.NARRATOR -> "写一段场景转场或环境旁白…"
                            },
                            style = InfinityTypography.bodyMedium,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        // 底部工具栏：通道下拉 + 旁白模式内联「自动接演」+ 立绘模式 + 发送
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, bottom = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val channelColor = if (channel == ProtoComposerChannel.DIRECTOR_CUE) scheme.tertiary else domain.warning
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = channelColor.copy(alpha = 0.14f),
                                border = BorderStroke(0.7.dp, channelColor.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        if (channel == ProtoComposerChannel.DIRECTOR_CUE) Icons.Rounded.MovieFilter else Icons.Rounded.Campaign,
                                        contentDescription = null,
                                        tint = channelColor,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = if (channel == ProtoComposerChannel.DIRECTOR_CUE) "导演指令" else "旁白",
                                        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = channelColor,
                                    )
                                    Icon(
                                        Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = channelColor,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }

                            if (channel == ProtoComposerChannel.NARRATOR) {
                                val relayAccent = if (narratorAutoRelay) scheme.primary else scheme.onSurfaceVariant
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (narratorAutoRelay) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        0.7.dp,
                                        if (narratorAutoRelay) scheme.primary.copy(alpha = 0.38f) else scheme.outlineVariant.copy(alpha = 0.35f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = relayAccent,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = "自动接演",
                                            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                            color = relayAccent,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            InfinityIconButton(
                                onClick = {},
                                variant = InfinityIconButtonVariant.Ghost,
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = "立绘模式",
                            ) {
                                Icon(Icons.Rounded.Portrait, contentDescription = null, modifier = Modifier.size(17.dp))
                            }

                            Surface(
                                shape = CircleShape,
                                color = scheme.primary,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "发送",
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (showChannelMenu) {
                    Box(modifier = Modifier.padding(start = 10.dp, bottom = 46.dp)) {
                        DirectorProtoAttachedMenu(
                            entries = listOf(
                                DirectorProtoMenuEntry(
                                    title = "导演指令",
                                    subtitle = "戏外调度主持人与群像",
                                    icon = Icons.Rounded.MovieFilter,
                                    selected = channel == ProtoComposerChannel.DIRECTOR_CUE,
                                ),
                                DirectorProtoMenuEntry(
                                    title = "旁白",
                                    subtitle = "写入公开舞台叙述",
                                    icon = Icons.Rounded.Campaign,
                                    selected = channel == ProtoComposerChannel.NARRATOR,
                                ),
                            ),
                            width = 216.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorProtoActorCard(
    name: String,
    roleTag: String,
    body: String,
    accent: Color,
    dark: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(0.65.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.26f else 0.42f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f))
                        .border(0.8.dp, accent.copy(alpha = 0.40f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = name.take(1),
                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                    )
                }
                Text(
                    text = name,
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
                Text(
                    text = roleTag,
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = body,
                style = InfinityTypography.bodySmall,
                color = scheme.onSurface,
            )
        }
    }
}

@Composable
private fun DirectorProtoCastChip(label: String, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = 0.28f)),
    ) {
        Text(
            text = label,
            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = scheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

// =================================================================================================
// 3. 外部资料挂载：文档级「全员可见 / 仅主持」幕后大纲隔离
// =================================================================================================

@Composable
private fun ExternalKnowledgeGmOnlyPane(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    DirectorProtoFrame(dark = dark, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "外部资料库",
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                DirectorProtoTagPill("已挂载 3 项", scheme.primary)
            }

            // 开关组（等高，无冗余脚注）
            BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("启用外部资料检索", style = InfinityTypography.titleSmall, maxLines = 1)
                        Text(
                            "仅检索当前挂载的文件夹与文档",
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinitySwitch(checked = true, onCheckedChange = {})
                }
            }

            DirectorProtoSectionLabel("已挂载内容")

            // 挂载列表（严格等高 64.dp；文档级可见范围下拉紧贴第 2 行触发器正下方展开）
            Box(modifier = Modifier.fillMaxWidth()) {
                BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                    ExternalMountRow(
                        icon = Icons.Rounded.Folder,
                        title = "帝国暗面",
                        meta = "文件夹 · 4 份文档",
                        gmOnly = false,
                        accent = scheme.primary,
                    )
                    InfinityGroupDivider()
                    ExternalMountRow(
                        icon = Icons.Rounded.Description,
                        title = "全书大纲及规划初稿.txt",
                        meta = "文档 · 覆盖目录权限",
                        gmOnly = true,
                        accent = domain.warning,
                    )
                    InfinityGroupDivider()
                    ExternalMountRow(
                        icon = Icons.Rounded.Description,
                        title = "角色设定与星区年表.txt",
                        meta = "文档 · 已就绪",
                        gmOnly = false,
                        accent = scheme.primary,
                    )
                }

                // 紧贴第 2 行「仅主持 ⌄」按钮底边展开（覆盖第 3 行，零脱节空隙）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 114.dp, end = 42.dp),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    DirectorProtoAttachedMenu(
                        entries = listOf(
                            DirectorProtoMenuEntry(
                                title = "全员可见",
                                subtitle = "角色与旁白可按需检索",
                                icon = Icons.Rounded.Public,
                                selected = false,
                            ),
                            DirectorProtoMenuEntry(
                                title = "仅主持可见",
                                subtitle = "作为幕后大纲，角色不可见",
                                icon = Icons.Rounded.VisibilityOff,
                                selected = true,
                            ),
                        ),
                        width = 232.dp,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            InfinityButton(
                text = "挂载资料库内容",
                icon = Icons.Rounded.Add,
                variant = InfinityButtonVariant.AccentSurface,
                size = InfinityButtonSize.Standard,
                modifier = Modifier.fillMaxWidth(),
                onClick = {},
            )
        }
    }
}

@Composable
private fun ExternalMountRow(
    icon: ImageVector,
    title: String,
    meta: String,
    gmOnly: Boolean,
    accent: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (gmOnly) accent else scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = InfinityTypography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                style = InfinityTypography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DirectorProtoDropdownSlot(
            value = if (gmOnly) "仅主持" else "全员",
            accentTint = if (gmOnly) accent else null,
            leadingIcon = if (gmOnly) Icons.Rounded.VisibilityOff else null,
        )
        InfinityIconButton(
            onClick = {},
            variant = InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Compact,
            contentDescription = "移除",
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

// =================================================================================================
// 4. 场景关联演员组 + 委派协作者智能体「整编小说章节」弹层
// =================================================================================================

@Composable
private fun SceneCastGroupInspectorPane(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    DirectorProtoFrame(dark = dark, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部协作者智能体会话条（复用 studioSessionId）
            BoundAgentStatusBanner(
                title = "帝国暗面 · 创作协作者",
                subtitle = "已绑定 · 可生图、整编章节与归档资料",
                dark = dark,
            )

            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment("scenes", "场景", count = 3),
                    InfinitySegment("gallery", "图集", count = 4),
                ),
                selected = "scenes",
                onSelect = {},
                fillWidth = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // 等高场景列表（74.dp）+ 紧贴第 1 行「⋯」按钮展开的操作菜单
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SceneCastRow(
                        name = "火星南极冰原",
                        castSummary = "关联演员：何瑞斯、李哲",
                        active = true,
                        dark = dark,
                    )
                    SceneCastRow(
                        name = "泰拉审判庭密室",
                        castSummary = "关联演员：索恩、赫克特、裁决官",
                        active = false,
                        dark = dark,
                    )
                    SceneCastRow(
                        name = "轨道星港甲板",
                        castSummary = "未关联演员",
                        active = false,
                        dark = dark,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 56.dp, end = 8.dp),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    DirectorProtoAttachedMenu(
                        entries = listOf(
                            DirectorProtoMenuEntry(
                                title = "切换场景并同步演员",
                                subtitle = "设为活跃并同步在场演员",
                                icon = Icons.Rounded.Groups,
                                selected = true,
                            ),
                            DirectorProtoMenuEntry(
                                title = "仅切换场景背景",
                                icon = Icons.Rounded.Wallpaper,
                            ),
                            DirectorProtoMenuEntry(
                                title = "关联演员组",
                                icon = Icons.Rounded.Person,
                            ),
                            DirectorProtoMenuEntry(
                                title = "解绑场景",
                                icon = Icons.Rounded.Close,
                                destructive = true,
                            ),
                        ),
                        width = 236.dp,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(
                    text = "绑定场景",
                    icon = Icons.Rounded.Add,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                    onClick = {},
                )
                InfinityButton(
                    text = "绘制场景",
                    icon = Icons.Rounded.AutoAwesome,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun BoundAgentStatusBanner(
    title: String,
    subtitle: String,
    dark: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Medium,
        color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.25f else 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(domain.signalOn),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = InfinityTypography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityButton(
                text = "打开",
                icon = Icons.Rounded.OpenInNew,
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                onClick = {},
            )
        }
    }
}

@Composable
private fun SceneCastRow(
    name: String,
    castSummary: String,
    active: Boolean,
    dark: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp),
        shape = InfinityShapeTokens.Medium,
        color = if (active) scheme.primary.copy(alpha = if (dark) 0.12f else 0.08f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (active) 1.dp else 0.6.dp,
            color = if (active) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.25f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) scheme.primary.copy(alpha = 0.20f) else scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Landscape,
                    contentDescription = null,
                    tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = name,
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (active) {
                        DirectorProtoTagPill("当前", scheme.primary)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = castSummary,
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            InfinityIconButton(
                onClick = {},
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = "场景操作",
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ChapterCompileDispatchSheetPane(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    DirectorProtoFrame(dark = dark, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.scrim.copy(alpha = 0.28f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 拖把条
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(scheme.outlineVariant.copy(alpha = 0.65f)),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "整编小说章节",
                            style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "关闭",
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    // 复用绑定协作者智能体会话
                    BoundAgentStatusBanner(
                        title = "帝国暗面 · 创作协作者",
                        subtitle = "委派智能体读取实录并写入工作区章节稿",
                        dark = dark,
                    )

                    // 范围选择（紧贴下拉，零嵌套弹层）
                    Column(modifier = Modifier.fillMaxWidth()) {
                        BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                            InfinitySettingsItem(
                                icon = Icons.Rounded.Bookmark,
                                title = "实录范围",
                                subtitle = "已过滤 4 条戏外指令",
                                trailingContent = { DirectorProtoDropdownSlot("第四十九章 → 当前") },
                                onClick = {},
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            DirectorProtoAttachedMenu(
                                entries = listOf(
                                    DirectorProtoMenuEntry(
                                        title = "第四十九章 → 当前",
                                        subtitle = "18 条剧内实录",
                                        icon = Icons.Rounded.Bookmark,
                                        selected = true,
                                    ),
                                    DirectorProtoMenuEntry(
                                        title = "最近 20 条实录",
                                        icon = Icons.Rounded.AutoStories,
                                    ),
                                    DirectorProtoMenuEntry(
                                        title = "全部活跃分支正史",
                                        icon = Icons.Rounded.Description,
                                    ),
                                ),
                                width = 248.dp,
                            )
                        }
                    }

                    InfinityTextField(
                        value = "第四十九章 冰原共振",
                        onValueChange = {},
                        label = { Text("目标章节名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // 同组等高选项开关（零散落说明）
                    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("附带状态与场景变动摘要", style = InfinityTypography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                            InfinitySwitch(checked = true, onCheckedChange = {})
                        }
                        InfinityGroupDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("成稿后自动归档至资料库", style = InfinityTypography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                            InfinitySwitch(checked = false, onCheckedChange = {})
                        }
                    }

                    InfinityButton(
                        text = "发送给协作者整编",
                        icon = Icons.Rounded.SmartToy,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Large,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {},
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 5. 桌面端双栏剧场导演工作台（左舞台 + 右停靠检视器书签页与「整编章节」入口）
// =================================================================================================

@Composable
private fun DesktopBookmarksInspectorPane(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = if (dark) InfinityObsidianSolidContainer else scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.7.dp, scheme.outlineVariant.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(ProtoInspectorTab.STATE, "状态"),
                    InfinitySegment(ProtoInspectorTab.CAST, "演员"),
                    InfinitySegment(ProtoInspectorTab.STUDIO, "画室"),
                    InfinitySegment(ProtoInspectorTab.SETTINGS, "设置"),
                ),
                selected = ProtoInspectorTab.STATE,
                onSelect = {},
                fillWidth = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "章节书签",
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                InfinityButton(
                    text = "整编章节",
                    icon = Icons.Rounded.AutoStories,
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    onClick = {},
                )
                InfinityButton(
                    text = "新书签",
                    icon = Icons.Rounded.BookmarkAdd,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    onClick = {},
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DesktopBookmarkItem(
                    title = "第四十九章 · 冰原共振",
                    meta = "当前分支 · 18 条实录 · 火星南极冰原",
                    current = true,
                    dark = dark,
                )
                DesktopBookmarkItem(
                    title = "第四十八章 · 轨道简报",
                    meta = "16:12 · 用户创建 · 泰拉审判庭密室",
                    current = false,
                    dark = dark,
                )
            }

            Spacer(Modifier.weight(1f))

            BoundAgentStatusBanner(
                title = "帝国暗面 · 创作协作者",
                subtitle = "已绑定 · 可直接整编章节或绘制场景",
                dark = dark,
            )
        }
    }
}

@Composable
private fun DesktopBookmarkItem(
    title: String,
    meta: String,
    current: Boolean,
    dark: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (current) 0.9.dp else 0.65.dp,
            color = if (current) scheme.primary.copy(alpha = 0.48f) else scheme.outlineVariant.copy(alpha = 0.25f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                Icons.Rounded.Bookmark,
                contentDescription = null,
                tint = if (current) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = InfinityTypography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

// =================================================================================================
// @Preview 入口集合（6 张：暗色/亮色 + 手机/桌面双端）
// =================================================================================================

@Preview(name = "1. 建房双模式对比（扮演含视角切换 vs 导演模式）Dark", widthDp = 820, heightDp = 820)
@Composable
fun TheaterCreateRoomModeSplitDarkPreview() {
    DirectorProtoTheme(dark = true) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CreateRoomModePane(
                mode = ProtoParticipationMode.ROLEPLAY,
                perspective = ProtoPerspective.PLAYER,
                dark = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            CreateRoomModePane(
                mode = ProtoParticipationMode.DIRECTOR,
                perspective = ProtoPerspective.OMNISCIENT,
                dark = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Preview(name = "1B. 建房导演模式 Light 390dp", widthDp = 390, heightDp = 720)
@Composable
fun TheaterCreateRoomDirectorLightPreview() {
    DirectorProtoTheme(dark = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
        ) {
            CreateRoomModePane(
                mode = ProtoParticipationMode.DIRECTOR,
                perspective = ProtoPerspective.OMNISCIENT,
                dark = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(name = "2. 导演模式舞台（左：OOC 导演指令下拉 / 右：旁白自动接演）Dark", widthDp = 820, heightDp = 820)
@Composable
fun TheaterDirectorStageComposerDarkPreview() {
    DirectorProtoTheme(dark = true) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DirectorStagePane(
                channel = ProtoComposerChannel.DIRECTOR_CUE,
                showChannelMenu = true,
                narratorAutoRelay = false,
                dark = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            DirectorStagePane(
                channel = ProtoComposerChannel.NARRATOR,
                showChannelMenu = false,
                narratorAutoRelay = true,
                dark = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Preview(name = "2B. 导演模式舞台 Light 390dp", widthDp = 390, heightDp = 800)
@Composable
fun TheaterDirectorStageLightPreview() {
    DirectorProtoTheme(dark = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
        ) {
            DirectorStagePane(
                channel = ProtoComposerChannel.NARRATOR,
                showChannelMenu = false,
                narratorAutoRelay = true,
                dark = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(name = "3. 外部资料文档级「仅主持」幕后大纲隔离 Dark 390dp", widthDp = 390, heightDp = 700)
@Composable
fun TheaterExternalKnowledgeGmOnlyDarkPreview() {
    DirectorProtoTheme(dark = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
        ) {
            ExternalKnowledgeGmOnlyPane(dark = true, modifier = Modifier.fillMaxSize())
        }
    }
}

@Preview(name = "4. 场景关联演员组 + 委派协作者整编章节 Dark", widthDp = 820, heightDp = 800)
@Composable
fun TheaterSceneCastAndChapterCompileDarkPreview() {
    DirectorProtoTheme(dark = true) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SceneCastGroupInspectorPane(
                dark = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            ChapterCompileDispatchSheetPane(
                dark = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Preview(name = "5. 桌面端双栏导演工作台 Dark 1120dp", widthDp = 1120, heightDp = 740)
@Composable
fun TheaterDesktopDirectorWorkspaceDarkPreview() {
    DirectorProtoTheme(dark = true, desktop = true) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DirectorStagePane(
                channel = ProtoComposerChannel.DIRECTOR_CUE,
                showChannelMenu = false,
                narratorAutoRelay = false,
                dark = true,
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight(),
            )
            DesktopBookmarksInspectorPane(
                dark = true,
                modifier = Modifier
                    .widthIn(min = 340.dp, max = 380.dp)
                    .fillMaxHeight(),
            )
        }
    }
}
