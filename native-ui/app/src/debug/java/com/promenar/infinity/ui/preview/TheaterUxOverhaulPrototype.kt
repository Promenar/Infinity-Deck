package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.BettboxListGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.infinityMenuColors
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.story.TheaterActorAvatar
import com.promenar.infinity.ui.story.TheaterTagBadge
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

private fun uxProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    pureBlack = dark,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
)

// =================================================================================================
// 剧场全面体验升级高保真原型 · theater-ux-overhaul-v1
// 覆盖 1–6 项全部界面改动（内外屏双适配）：
//   1. 右上角圆形 + 统一收口全部新建/导入菜单，清空列表冗余按钮与重复入口
//   2. 文案统一为「导入智能体」
//   3. 展开内屏右栏与房内检查器接入 InfinityPageStack 视差推入与跟手返回动效
//   4. 新建房间：玩家身份与演员默认直接内联创建/编辑，库选与智能体导入退居快捷填充
//   5. 删除独立「裁切头像」按钮，头像/立绘/循环视频选材后默认进入统一交互式裁切与时间裁剪流
// =================================================================================================

@Composable
private fun ProtoNavRail() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(64.dp)
            .fillMaxHeight()
            .background(scheme.surfaceContainerLowest)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Surface(
            shape = CircleShape,
            color = scheme.primary.copy(alpha = 0.16f),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.TheaterComedy, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
            }
        }
        Icon(Icons.Rounded.LocalLibrary, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.Settings, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ProtoUnifiedAddMenuOverlay(modifier: Modifier = Modifier) {
    // 严格复用全站 InfinityDropdownMenu 的容器色、圆角（14dp = 6dp 内衬 + 8dp 项圆角）、顶部高光、
    // InfinityMenuHeader / InfinityMenuItem / InfinityMenuDivider，与首页对话页与资料页完全一致。
    CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
        val colors = infinityMenuColors()
        val shape = RoundedCornerShape(14.dp)
        Surface(
            modifier = modifier
                .width(232.dp)
                .shadow(
                    elevation = 2.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                ),
            shape = shape,
            color = colors.container,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(0.75.dp, colors.edge),
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier
                    .drawWithContent {
                        drawContent()
                        if (colors.highlight.alpha > 0f) {
                            val stroke = 0.5.dp.toPx()
                            val inset = 14.dp.toPx()
                            drawLine(
                                color = colors.highlight,
                                start = Offset(inset, stroke / 2f),
                                end = Offset(size.width - inset, stroke / 2f),
                                strokeWidth = stroke,
                            )
                        }
                    }
                    .padding(6.dp),
            ) {
                InfinityMenuHeader("新建")
                InfinityMenuItem(
                    text = { Text("新建房间") },
                    leadingIcon = { Icon(Icons.Rounded.TheaterComedy, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = {},
                )
                InfinityMenuItem(
                    text = { Text("新建角色") },
                    leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = {},
                )
                InfinityMenuItem(
                    text = { Text("新建世界书") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = {},
                )
                InfinityMenuItem(
                    text = { Text("新建玩家人设") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = {},
                )
                InfinityMenuDivider()
                InfinityMenuHeader("导入")
                InfinityMenuItem(
                    text = { Text("导入角色卡") },
                    leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = {},
                )
                InfinityMenuItem(
                    text = { Text("导入智能体") },
                    leadingIcon = { Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = {},
                )
                InfinityMenuItem(
                    text = { Text("导入世界书") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun ProtoHubHeader(
    title: String = "剧场",
) {
    // 严格使用真实 InfinityTabHeader（不传 onSearchActiveChange -> 移除冗余搜索按钮），仅保留右侧圆形 +。
    InfinityTabHeader(title = title) {
        InfinityTabHeaderCircleAction(
            icon = Icons.Rounded.Add,
            contentDescription = "新建与导入",
            onClick = {},
        )
    }
}

@Composable
private fun ProtoCleanRoomsList(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfinitySettingsSection(title = "全部房间", bottomSpacing = 0.dp) {
            ProtoRoomListRow(
                title = "雾港钟楼的第八夜",
                mode = "玩家视角",
                modeAccent = domain.info,
                lore = "雾港编年史",
                meta = listOf("自然接力", "3 位在场"),
                preview = "林雾收起怀表，望向潮湿石阶尽头的煤气灯。",
                time = "2 分钟前",
                selected = true,
            )
            InfinityGroupDivider()
            ProtoRoomListRow(
                title = "旧都书局奇案",
                mode = "导演模式",
                modeAccent = scheme.primary,
                lore = "旧都志",
                meta = listOf("手动点名", "2 位在场", "1 位暂离"),
                preview = "账本夹层掉出一张盖有朱砂印的借书条。",
                time = "昨天",
                selected = false,
            )
        }
        Text(
            text = "点击右上角 + 可随时新建房间、角色、世界书或导入素材",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun ProtoRoomListRow(
    title: String,
    mode: String,
    modeAccent: Color,
    lore: String,
    meta: List<String>,
    preview: String,
    time: String,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(scheme.primary.copy(alpha = 0.12f)) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        TheaterActorAvatar(name = title.take(1), seed = title, size = 34.dp, highlighted = selected)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TheaterTagBadge(text = mode, accent = modeAccent, icon = Icons.Rounded.VisibilityOff)
                TheaterTagBadge(text = lore, accent = domain.success, icon = Icons.AutoMirrored.Rounded.MenuBook)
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
private fun ProtoCreateRoomInlineBody(
    embeddedInWidePane: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = if (embeddedInWidePane) 16.dp else 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!embeddedInWidePane) {
                InfinityIconButton(onClick = {}, contentDescription = "返回") {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
            }
            Text(
                text = "新建剧场房间",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (embeddedInWidePane) {
                InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "关闭") {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (embeddedInWidePane) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityTextField(
                value = "雾港钟楼的第八夜",
                onValueChange = {},
                label = { Text("房间标题") },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // 玩家身份：默认直接手写，库选退居右上角“从人设库填充”
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "本局玩家身份",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                        }
                        InfinityButton(
                            text = "从人设库填充",
                            onClick = {},
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Group,
                        )
                    }
                    InfinityTextField(
                        value = "沈言（见习调查员）",
                        onValueChange = {},
                        label = { Text("玩家称呼") },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityTextField(
                        value = "带着旧式黄铜怀表与一封未署名来信，冒雨赶到雾港南码头。",
                        onValueChange = {},
                        label = { Text("身份背景与外观") },
                        minLines = 2,
                        maxLines = 3,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "同时保存到人设库以便复用",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Switch(checked = false, onCheckedChange = {})
                    }
                }
            }

            // 演员阵容：主入口为「新建角色」，旁边是「角色库」与「导入智能体」（窄屏不挤成一行，避免截断）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "演员阵容 (2)",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = "新建角色",
                        onClick = {},
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.PersonAdd,
                        modifier = Modifier.weight(1.05f),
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
                    ProtoCreateCastRow(
                        name = "林雾",
                        subtitle = "钟楼守夜人，冷淡克制，随身提着熄火铜灯",
                        badge = "本局新建",
                        badgeAccent = domain.info,
                        isGm = false,
                    )
                    InfinityGroupDivider()
                    ProtoCreateCastRow(
                        name = "雾都司仪",
                        subtitle = "负责推动线索与环境描写",
                        badge = "GM",
                        badgeAccent = scheme.primary,
                        isGm = true,
                    )
                }
            }

            // 视角与开场（单行切换按钮内容水平居中）
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text("导演模式", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.25.dp, scheme.primary),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text("玩家视角", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                }
            }
        }

        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            InfinityButton(
                text = "开演",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = if (embeddedInWidePane) InfinityButtonSize.Compact else InfinityButtonSize.Large,
                icon = Icons.Rounded.TheaterComedy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ProtoCreateCastRow(
    name: String,
    subtitle: String,
    badge: String,
    badgeAccent: Color,
    isGm: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TheaterActorAvatar(name = name, seed = name, isGm = isGm, size = 34.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                TheaterTagBadge(text = badge, accent = badgeAccent)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "编辑角色") {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "移除") {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ProtoMockPortraitCanvas(
    modifier: Modifier = Modifier,
    transparentChecker: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    Canvas(modifier = modifier) {
        if (transparentChecker) {
            val cell = 12.dp.toPx()
            val c1 = scheme.surfaceContainerHigh
            val c2 = scheme.surfaceContainerLow
            var y = 0f
            var row = 0
            while (y < size.height) {
                var x = 0f
                var col = row % 2
                while (x < size.width) {
                    drawRect(if (col % 2 == 0) c1 else c2, Offset(x, y), Size(cell, cell))
                    x += cell
                    col++
                }
                y += cell
                row++
            }
        } else {
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(scheme.primaryContainer, scheme.surfaceContainerHigh, scheme.background),
                ),
            )
        }
        // 简约抽象人物剪影（矢量绘制，无 Emoji）
        val cx = size.width * 0.5f
        val headY = size.height * 0.30f
        val headR = size.minDimension * 0.14f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(scheme.primary.copy(alpha = 0.85f), domain.info.copy(alpha = 0.55f)),
                center = Offset(cx, headY),
                radius = headR * 1.4f,
            ),
            radius = headR,
            center = Offset(cx, headY),
        )
        val body = Path().apply {
            moveTo(cx - headR * 2.2f, size.height * 0.94f)
            quadraticTo(cx - headR * 1.7f, headY + headR * 1.35f, cx, headY + headR * 1.25f)
            quadraticTo(cx + headR * 1.7f, headY + headR * 1.35f, cx + headR * 2.2f, size.height * 0.94f)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.verticalGradient(
                colors = listOf(scheme.primary.copy(alpha = 0.78f), scheme.tertiary.copy(alpha = 0.55f)),
                startY = headY + headR,
                endY = size.height,
            ),
        )
    }
}

// -------------------------------------------------------------------------------------------------
// Preview 1: 展开内屏 · 统一右上角 + 下拉菜单 + 干净房间列表 + 右栏内联新建房间
// -------------------------------------------------------------------------------------------------
@Composable
private fun TheaterHubUnfoldedCanvas(showAddMenu: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxSize().background(scheme.background)) {
        ProtoNavRail()
        Box(
            modifier = Modifier
                .width(304.dp)
                .fillMaxHeight()
                .background(scheme.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                ProtoHubHeader()
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("ROOMS", "房间", count = 2),
                            InfinitySegment("CHARS", "角色", count = 4),
                            InfinitySegment("SETUP", "配置"),
                        ),
                        selected = "ROOMS",
                        onSelect = {},
                        fillWidth = true,
                        compact = true,
                    )
                }
                Spacer(Modifier.height(6.dp))
                ProtoCleanRoomsList(modifier = Modifier.weight(1f))
            }
            if (showAddMenu) {
                ProtoUnifiedAddMenuOverlay(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 56.dp, end = 12.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(scheme.outlineVariant.copy(alpha = 0.45f)),
        )
        ProtoCreateRoomInlineBody(
            embeddedInWidePane = true,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Preview(name = "1_内屏_统一加号菜单与内联建房", widthDp = 880, heightDp = 920, showBackground = true)
@Composable
fun TheaterHubUnifiedMenuUnfoldedPreview() {
    InfinityTheme(preferences = uxProtoPrefs(dark = true)) {
        TheaterHubUnfoldedCanvas(showAddMenu = true)
    }
}

// -------------------------------------------------------------------------------------------------
// Preview 2: 折叠外屏 · 内联新建房间（本局玩家身份直编 + 演员直建/库选/导入智能体）
// -------------------------------------------------------------------------------------------------
@Preview(name = "2_外屏_内联新建房间", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun TheaterCreateRoomInlineFoldedPreview() {
    InfinityTheme(preferences = uxProtoPrefs(dark = true)) {
        ProtoCreateRoomInlineBody(embeddedInWidePane = false)
    }
}

// -------------------------------------------------------------------------------------------------
// Preview 3: 展开内屏 · 建房内快速新建角色居中卡片（不占全屏）
// -------------------------------------------------------------------------------------------------
@Preview(name = "3_内屏_建房快速新建角色卡片", widthDp = 880, heightDp = 920, showBackground = true)
@Composable
fun TheaterCreateRoomQuickCharSheetPreview() {
    InfinityTheme(preferences = uxProtoPrefs(dark = true)) {
        val scheme = MaterialTheme.colorScheme
        Box(modifier = Modifier.fillMaxSize().background(scheme.background)) {
            TheaterHubUnfoldedCanvas(showAddMenu = false)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InfinityPureBlack.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .padding(24.dp),
                    shape = InfinityShapeTokens.Large,
                    color = InfinityObsidianDialogContainer,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "新建本局角色",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "关闭") {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(68.dp)
                                    .height(102.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                            ) {
                                ProtoMockPortraitCanvas(Modifier.fillMaxSize(), transparentChecker = true)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TheaterActorAvatar(name = "林雾", seed = "linwu", size = 36.dp)
                                    InfinityButton(
                                        text = "选头像",
                                        onClick = {},
                                        variant = InfinityButtonVariant.Surface,
                                        size = InfinityButtonSize.Compact,
                                        icon = Icons.Rounded.Image,
                                    )
                                    InfinityButton(
                                        text = "选立绘",
                                        onClick = {},
                                        variant = InfinityButtonVariant.Surface,
                                        size = InfinityButtonSize.Compact,
                                        icon = Icons.Rounded.Portrait,
                                    )
                                }
                                Text(
                                    text = "选择图片或视频后自动进入裁切与时长裁剪",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                        InfinityTextField(
                            value = "林雾",
                            onValueChange = {},
                            label = { Text("角色名称") },
                            singleLine = true,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = "雾港钟楼守夜人，外表冷淡克制，擅长追踪与机械修理，暗中调查八年前的停钟事件。",
                            onValueChange = {},
                            label = { Text("角色设定与性格") },
                            minLines = 3,
                            maxLines = 4,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        BettboxListGroup {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("担任本局主持人 (GM)", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                                Switch(checked = false, onCheckedChange = {})
                            }
                            InfinityGroupDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("同时保存到角色库", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                                Switch(checked = true, onCheckedChange = {})
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfinityButton(
                                text = "取消",
                                onClick = {},
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                modifier = Modifier.weight(0.75f),
                            )
                            InfinityButton(
                                text = "加入阵容",
                                onClick = {},
                                variant = InfinityButtonVariant.Primary,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Check,
                                modifier = Modifier.weight(1.25f),
                            )
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Preview 4: 统一默认媒体裁切器 · 静态立绘（保透明 PNG + 2:3 / 原比例 / 自由）
// -------------------------------------------------------------------------------------------------
@Preview(name = "4_外屏_默认立绘裁切器_保透明", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun TheaterMediaCropPortraitPreview() {
    InfinityTheme(preferences = uxProtoPrefs(dark = true)) {
        val scheme = MaterialTheme.colorScheme
        val overlay = MaterialTheme.infinityDomainColors.overlayContent
        val domain = MaterialTheme.infinityDomainColors
        Surface(Modifier.fillMaxSize(), color = scheme.surface) {
            Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 6.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityIconButton(onClick = {}, contentDescription = "关闭") {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                    InfinityHeaderTitle(
                        text = "裁切立绘",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    TheaterTagBadge(text = "PNG 透明通道", accent = domain.success)
                    Spacer(Modifier.width(8.dp))
                    InfinityButton(
                        text = "完成",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(InfinityShapeTokens.Medium),
                ) {
                    ProtoMockPortraitCanvas(Modifier.fillMaxSize(), transparentChecker = true)
                    Canvas(Modifier.fillMaxSize()) {
                        val boxHeight = size.height * 0.86f
                        val boxWidth = (boxHeight * (2f / 3f)).coerceAtMost(size.width * 0.84f)
                        val rect = Rect(
                            left = (size.width - boxWidth) / 2f,
                            top = (size.height - boxHeight) / 2f,
                            right = (size.width + boxWidth) / 2f,
                            bottom = (size.height + boxHeight) / 2f,
                        )
                        val scrimPath = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(Offset.Zero, size))
                            addRect(rect)
                        }
                        drawPath(scrimPath, scheme.scrim.copy(alpha = 0.56f))
                        drawRect(overlay.copy(alpha = 0.92f), rect.topLeft, rect.size, style = Stroke(1.5.dp.toPx()))
                        for (f in listOf(1f / 3f, 2f / 3f)) {
                            val x = rect.left + rect.width * f
                            val y = rect.top + rect.height * f
                            drawLine(overlay.copy(alpha = 0.35f), Offset(x, rect.top), Offset(x, rect.bottom), 0.75.dp.toPx())
                            drawLine(overlay.copy(alpha = 0.35f), Offset(rect.left, y), Offset(rect.right, y), 0.75.dp.toPx())
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("2:3 立绘") })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("原图比例") })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("自由裁切") })
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    InfinitySlider(value = 0.28f, onValueChange = {}, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton("旋转", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Rotate90DegreesCw, modifier = Modifier.weight(1f))
                    InfinityButton("镜像", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Flip, modifier = Modifier.weight(1f))
                    InfinityButton("重置", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.RestartAlt, modifier = Modifier.weight(1f))
                    InfinityButton("换图", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.AddPhotoAlternate, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Preview 5: 统一默认媒体裁切器 · 循环视频（空间裁切 + 时间轴裁剪 ≤20s + 自动静音）
// -------------------------------------------------------------------------------------------------
@Preview(name = "5_外屏_默认视频裁切与时长裁剪", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun TheaterMediaCropVideoPreview() {
    InfinityTheme(preferences = uxProtoPrefs(dark = true)) {
        val scheme = MaterialTheme.colorScheme
        val overlay = MaterialTheme.infinityDomainColors.overlayContent
        val domain = MaterialTheme.infinityDomainColors
        Surface(Modifier.fillMaxSize(), color = scheme.surface) {
            Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 6.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityIconButton(onClick = {}, contentDescription = "关闭") {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                    InfinityHeaderTitle(
                        text = "裁切动态立绘",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    InfinityButton(
                        text = "导出应用",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(InfinityShapeTokens.Medium),
                ) {
                    ProtoMockPortraitCanvas(Modifier.fillMaxSize(), transparentChecker = false)
                    Canvas(Modifier.fillMaxSize()) {
                        val boxHeight = size.height * 0.88f
                        val boxWidth = (boxHeight * (2f / 3f)).coerceAtMost(size.width * 0.82f)
                        val rect = Rect(
                            left = (size.width - boxWidth) / 2f,
                            top = (size.height - boxHeight) / 2f,
                            right = (size.width + boxWidth) / 2f,
                            bottom = (size.height + boxHeight) / 2f,
                        )
                        val scrimPath = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(Offset.Zero, size))
                            addRect(rect)
                        }
                        drawPath(scrimPath, scheme.scrim.copy(alpha = 0.58f))
                        drawRect(overlay.copy(alpha = 0.92f), rect.topLeft, rect.size, style = Stroke(1.5.dp.toPx()))
                    }
                    Surface(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = InfinityPureBlack.copy(alpha = 0.72f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = InfinityPureWhite, modifier = Modifier.size(16.dp))
                            Text("00:01.0 – 00:07.5 (6.5s)", style = MaterialTheme.typography.labelSmall, color = InfinityPureWhite)
                            Icon(Icons.Rounded.VolumeOff, contentDescription = null, tint = InfinityPureWhite.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // 时间轴裁剪条
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = InfinityShapeTokens.Large,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                Text("循环片段裁剪", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                            }
                            TheaterTagBadge(text = "已选 6.5s / 上限 20s", accent = domain.success)
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        ) {
                            val totalW = size.width
                            val h = size.height
                            // 模拟 8 格缩略帧轨
                            val frames = 8
                            val step = totalW / frames
                            for (i in 0 until frames) {
                                drawRect(
                                    color = if (i % 2 == 0) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh,
                                    topLeft = Offset(i * step, 0f),
                                    size = Size(step - 1.dp.toPx(), h),
                                )
                            }
                            val startX = totalW * 0.14f
                            val endX = totalW * 0.68f
                            drawRect(scheme.scrim.copy(alpha = 0.55f), Offset.Zero, Size(startX, h))
                            drawRect(scheme.scrim.copy(alpha = 0.55f), Offset(endX, 0f), Size(totalW - endX, h))
                            drawRoundRect(
                                color = scheme.primary,
                                topLeft = Offset(startX, 1.dp.toPx()),
                                size = Size(endX - startX, h - 2.dp.toPx()),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                style = Stroke(2.5.dp.toPx()),
                            )
                            // 左右手柄
                            drawRoundRect(scheme.primary, Offset(startX - 5.dp.toPx(), 0f), Size(10.dp.toPx(), h), CornerRadius(4.dp.toPx()))
                            drawRoundRect(scheme.primary, Offset(endX - 5.dp.toPx(), 0f), Size(10.dp.toPx(), h), CornerRadius(4.dp.toPx()))
                            // 当前播放指针
                            val playX = totalW * 0.36f
                            drawLine(InfinityPureWhite, Offset(playX, 0f), Offset(playX, h), 2.dp.toPx())
                        }
                        Text(
                            text = "导出时使用硬件加速裁切画面、自动移除音轨并提取首帧作为封面",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("2:3 立绘") })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("原画比例") })
                    InfinityButton("换视频", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.Videocam)
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Preview 6: 展开内屏 · 干净角色列表（去重复操作栏）+ 角色编辑页（移除独立裁切头像按钮）
// -------------------------------------------------------------------------------------------------
@Preview(name = "6_内屏_干净角色列表与精简头像立绘区", widthDp = 880, heightDp = 920, showBackground = true)
@Composable
fun TheaterCharacterEditorCleanMediaPreview() {
    InfinityTheme(preferences = uxProtoPrefs(dark = true)) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Row(modifier = Modifier.fillMaxSize().background(scheme.background)) {
            ProtoNavRail()
            Column(
                modifier = Modifier
                    .width(304.dp)
                    .fillMaxHeight()
                    .background(scheme.background),
            ) {
                ProtoHubHeader()
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("ROOMS", "房间", count = 2),
                            InfinitySegment("CHARS", "角色", count = 4),
                            InfinitySegment("SETUP", "配置"),
                        ),
                        selected = "CHARS",
                        onSelect = {},
                        fillWidth = true,
                        compact = true,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部") })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("悬疑") })
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("蒸汽") })
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    BettboxListGroup {
                        ProtoCharHubRow("林雾", "钟楼守夜人", listOf("动态立绘", "4 表情"), selected = true)
                        InfinityGroupDivider()
                        ProtoCharHubRow("沈知行", "旧港法医，寡言细致", listOf("主立绘"), selected = false)
                        InfinityGroupDivider()
                        ProtoCharHubRow("雾都司仪", "悬疑旁白与事件主持", listOf("GM"), selected = false)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(scheme.outlineVariant.copy(alpha = 0.45f)),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(scheme.background),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("编辑角色", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                        Text("林雾", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "删除") {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    InfinityIconButton(onClick = {}, size = InfinityIconButtonSize.Compact, contentDescription = "关闭") {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 精简后的「主立绘与独立头像」卡片：去掉冗余的“裁切头像”按钮，选图即裁切
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .height(144.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                                ) {
                                    ProtoMockPortraitCanvas(Modifier.fillMaxSize(), transparentChecker = true)
                                    Surface(
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                        shape = RoundedCornerShape(999.dp),
                                        color = InfinityPureBlack.copy(alpha = 0.72f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(Icons.Rounded.MotionPhotosOn, contentDescription = null, tint = InfinityPureWhite, modifier = Modifier.size(11.dp))
                                            Text("循环", style = MaterialTheme.typography.labelSmall, color = InfinityPureWhite)
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("角色立绘", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                                        TheaterTagBadge(text = "循环视频", accent = domain.success)
                                    }
                                    Text(
                                        text = "支持静图、动图与 20 秒内循环视频，选取后默认进入裁切与时长裁剪。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        InfinityButton(
                                            text = "更换立绘",
                                            onClick = {},
                                            variant = InfinityButtonVariant.AccentSurface,
                                            size = InfinityButtonSize.Compact,
                                            icon = Icons.Rounded.Image,
                                            modifier = Modifier.weight(1f),
                                        )
                                        InfinityButton(
                                            text = "全屏",
                                            onClick = {},
                                            variant = InfinityButtonVariant.Surface,
                                            size = InfinityButtonSize.Compact,
                                            icon = Icons.Rounded.Fullscreen,
                                        )
                                        InfinityIconButton(
                                            onClick = {},
                                            size = InfinityIconButtonSize.Compact,
                                            contentDescription = "清除立绘",
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TheaterActorAvatar(name = "林雾", seed = "linwu", size = 36.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("圆形头像", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = scheme.onSurface)
                                    Text("选取后自动进入 1:1 圆形取景", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                }
                                InfinityButton(
                                    text = "从立绘取景",
                                    onClick = {},
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.Crop,
                                )
                                InfinityButton(
                                    text = "选图",
                                    onClick = {},
                                    variant = InfinityButtonVariant.AccentSurface,
                                    size = InfinityButtonSize.Compact,
                                )
                            }
                        }
                    }

                    // 7 组表情差分示意
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("情绪差分立绘 (4/7)", style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                            InfinityButton("批量导入", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.AutoAwesome)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("平静" to true, "喜悦" to true, "悲伤" to false, "愤怒" to true).forEach { (mood, filled) ->
                                Surface(
                                    modifier = Modifier.weight(1f).aspectRatio(0.72f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = scheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = if (filled) 1.dp else 0.75.dp,
                                        color = if (filled) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.45f),
                                    ),
                                ) {
                                    Box(Modifier.fillMaxSize()) {
                                        if (filled) ProtoMockPortraitCanvas(Modifier.fillMaxSize(), transparentChecker = true)
                                        Surface(
                                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                                            color = InfinityPureBlack.copy(alpha = 0.65f),
                                        ) {
                                            Text(
                                                text = mood,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InfinityPureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
    }
}

@Composable
private fun ProtoCharHubRow(
    name: String,
    summary: String,
    badges: List<String>,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(scheme.primary.copy(alpha = 0.12f)) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TheaterActorAvatar(name = name, seed = name, size = 38.dp, highlighted = selected)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (selected) scheme.primary else scheme.onSurface)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                badges.forEach { TheaterTagBadge(text = it, accent = scheme.onSurfaceVariant) }
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}
