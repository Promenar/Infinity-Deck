package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TheaterComedy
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidChip
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography

/**
 * 移动端首页原地展开搜索（InfinityTabHeader 单行 64dp 零撑高原型）：
 * - 点击顶栏 🔍 按钮后，在原 64dp 顶栏行内从右侧搜索按钮位置向左平滑展开输入框 + 次级「取消」按钮；
 * - 零上滑面板、零纵向撑高（+0px）、与下方列表卡片 16dp 左右基准线严格对齐。
 */
@Composable
private fun MobileHubInlineSearchPrototypeCanvas(
    darkTheme: Boolean,
    query: String,
) {
    val prefs = if (darkTheme) {
        InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)
    } else {
        InfinityThemePreferences(mode = InfinityThemeMode.LIGHT, pureBlack = false)
    }
    InfinityTheme(preferences = prefs) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 原地单行 64dp 搜索顶栏（替代原两行撑高或丑陋上滑面板）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = InfinitySpacing.ScreenHorizontal),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
            ) {
                InfinitySearchBar(
                    value = query,
                    onValueChange = {},
                    placeholder = "搜索会话或助手",
                    borderless = true,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "取消",
                    onClick = {},
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Compact,
                )
            }

            Spacer(Modifier.height(InfinitySpacing.Small))

            // 原地实时过滤后的会话分组
            InfinitySettingsSection(
                title = "最近",
                headerStartPadding = InfinitySpacing.ScreenHorizontal,
            ) {
                ProtoHubSessionRow(
                    title = "Codex CLI",
                    subtitle = "Infinity-Code",
                    trailing = "01:33",
                    pinned = true,
                )
                ProtoHubSessionRow(
                    title = "你好",
                    subtitle = "Infinity-Code",
                    trailing = "12/17",
                    pinned = false,
                )
                ProtoHubSessionRow(
                    title = "雾港第七夜跑团剧场搭",
                    subtitle = "Infinity-Code",
                    trailing = "12/6",
                    pinned = false,
                )
            }

            Spacer(Modifier.height(InfinitySpacing.SectionGap))

            // 原地实时过滤后的智能体分组
            InfinitySettingsSection(
                title = "智能体",
                headerStartPadding = InfinitySpacing.ScreenHorizontal,
            ) {
                ProtoHubAgentRow(
                    badgeLetter = "∞",
                    name = "Infinity-Code",
                    meta = "8 个会话 · 通用 Coding",
                    badgeColor = scheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ProtoHubSessionRow(
    title: String,
    subtitle: String,
    trailing: String,
    pinned: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (pinned) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = trailing,
                style = InfinityTypography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProtoHubAgentRow(
    badgeLetter: String,
    name: String,
    meta: String,
    badgeColor: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badgeLetter,
                style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = badgeColor,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = meta,
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

private data class ProtoQuickResult(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val highlighted: Boolean = false,
)

@Composable
private fun ProtoQuickResultRow(
    item: ProtoQuickResult,
    obsidian: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val rowBg = if (item.highlighted) {
        if (dark && obsidian) scheme.primary.copy(alpha = 0.16f) else scheme.primary.copy(alpha = 0.12f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = if (item.highlighted) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = item.subtitle,
                style = InfinityTypography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ProtoQuickSectionLabel(title: String) {
    Text(
        text = title,
        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 6.dp),
    )
}

/**
 * 会话内 / 外接键盘 Ctrl+K 快速查找（窄屏手机：顶部锚定全幅黑曜石搜索视图，彻底废除上滑面板与拖拽把手）。
 */
@Composable
private fun MobileInChatQuickFindOverlayCanvas() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InfinityObsidianSolidContainer),
            ) {
                // 顶栏 64dp 原位：返回按钮 + 胶囊搜索框（零拖拽把手、零底部上滑抽屉）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(start = 4.dp, end = InfinitySpacing.ScreenHorizontal),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                    )
                    InfinitySearchBar(
                        value = "",
                        onValueChange = {},
                        placeholder = "搜索会话、剧场、助手或面板",
                        borderless = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = InfinityPureWhite.copy(alpha = 0.08f),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    ProtoQuickSectionLabel("当前会话")
                    ProtoQuickResultRow(
                        ProtoQuickResult("任务", "当前会话面板", Icons.Rounded.TaskAlt, highlighted = true),
                        obsidian = true,
                    )
                    ProtoQuickResultRow(
                        ProtoQuickResult("文件", "当前会话面板", Icons.Rounded.FolderOpen),
                        obsidian = true,
                    )

                    ProtoQuickSectionLabel("最近会话")
                    ProtoQuickResultRow(
                        ProtoQuickResult("Codex CLI", "Infinity-Code", Icons.Rounded.ChatBubbleOutline),
                        obsidian = true,
                    )
                    ProtoQuickResultRow(
                        ProtoQuickResult("你好", "Infinity-Code", Icons.Rounded.ChatBubbleOutline),
                        obsidian = true,
                    )

                    ProtoQuickSectionLabel("剧场")
                    ProtoQuickResultRow(
                        ProtoQuickResult("极寒纪元：零下四十度", "剧场房间", Icons.Rounded.TheaterComedy),
                        obsidian = true,
                    )
                    ProtoQuickResultRow(
                        ProtoQuickResult("极寒纪元（测试房）", "剧场房间", Icons.Rounded.TheaterComedy),
                        obsidian = true,
                    )
                }
            }
        }
    }
}

/**
 * 折叠屏内屏 / 平板快速查找：顶部居中黑曜石命令浮窗（与 macOS ⌘K 一致，零上滑面板）。
 */
@Composable
private fun FoldableQuickFindPaletteCanvas() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            val scheme = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                // 底层虚化压暗会话背景示意
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Codex CLI", style = InfinityTypography.titleMedium, color = scheme.onSurface.copy(alpha = 0.25f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(InfinityPureWhite.copy(alpha = 0.05f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(InfinityPureWhite.copy(alpha = 0.04f)),
                    )
                }

                // 轻压暗遮罩
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.56f)),
                )

                // 顶部居中黑曜石悬浮命令卡
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp, start = 24.dp, end = 24.dp)
                        .widthIn(max = 540.dp)
                        .fillMaxWidth()
                        .drawWithContent {
                            drawContent()
                            drawLine(
                                color = InfinityPureWhite.copy(alpha = 0.16f),
                                start = Offset(18.dp.toPx(), 0.5.dp.toPx()),
                                end = Offset(size.width - 18.dp.toPx(), 0.5.dp.toPx()),
                                strokeWidth = 0.75.dp.toPx(),
                            )
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = InfinityObsidianDialogContainer,
                    border = BorderStroke(1.dp, InfinityPureWhite.copy(alpha = 0.14f)),
                    shadowElevation = 20.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "查找会话、剧场、助手或面板…",
                                style = InfinityTypography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(InfinityObsidianSolidChip)
                                    .border(0.5.dp, InfinityPureWhite.copy(alpha = 0.10f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "关闭",
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = InfinityPureWhite.copy(alpha = 0.08f))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            ProtoQuickSectionLabel("最近会话")
                            ProtoQuickResultRow(
                                ProtoQuickResult("Codex CLI", "Infinity-Code", Icons.Rounded.ChatBubbleOutline, highlighted = true),
                                obsidian = true,
                            )
                            ProtoQuickResultRow(
                                ProtoQuickResult("你好", "Infinity-Code", Icons.Rounded.ChatBubbleOutline),
                                obsidian = true,
                            )

                            ProtoQuickSectionLabel("当前会话面板")
                            ProtoQuickResultRow(
                                ProtoQuickResult("任务", "当前会话", Icons.Rounded.TaskAlt),
                                obsidian = true,
                            )
                            ProtoQuickResultRow(
                                ProtoQuickResult("文档与产物", "当前会话", Icons.Rounded.Description),
                                obsidian = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "1 · 手机首页原地展开搜索（深色 OLED · +0px）", widthDp = 390, heightDp = 720)
@Composable
fun MobileHubInlineSearchDarkPreview() {
    MobileHubInlineSearchPrototypeCanvas(darkTheme = true, query = "Infinity")
}

@Preview(name = "2 · 手机首页原地展开搜索（浅色云白 · +0px）", widthDp = 390, heightDp = 720)
@Composable
fun MobileHubInlineSearchLightPreview() {
    MobileHubInlineSearchPrototypeCanvas(darkTheme = false, query = "Infinity")
}

@Preview(name = "3 · 会话内快速查找（手机顶部锚定 · 零上滑面板）", widthDp = 390, heightDp = 720)
@Composable
fun MobileInChatQuickFindOverlayDarkPreview() {
    MobileInChatQuickFindOverlayCanvas()
}

@Preview(name = "4 · 折叠屏/平板快速查找（顶部居中黑曜石浮窗）", widthDp = 820, heightDp = 560)
@Composable
fun FoldableQuickFindPaletteDarkPreview() {
    FoldableQuickFindPaletteCanvas()
}
