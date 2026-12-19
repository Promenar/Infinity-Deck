package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.ForkRight
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.TextFields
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography

private data class DesktopProtoMenuEntry(
    val label: String,
    val icon: ImageVector? = null,
    val shortcut: String? = null,
    val hovered: Boolean = false,
    val accentIcon: Boolean = false,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val isHeader: Boolean = false,
    val dividerBefore: Boolean = false,
)

/**
 * 桌面端统一主题化右键上下文菜单静态原型壳：
 * - 100% 沿用 InfinityDropdownMenu 令牌（14dp 外圆角 = 6dp 内衬 + 8dp 菜单项圆角、0.5dp/0.75dp 描边、深色黑曜石顶部高光）；
 * - 桌面键鼠紧凑项高 34dp、17dp 矢量图标、右侧等宽快捷键标签、悬停底色、危险项错误色。
 */
@Composable
private fun DesktopThemedContextMenuCard(
    entries: List<DesktopProtoMenuEntry>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian
    val container = when {
        dark && obsidian -> InfinityObsidianMenuContainer
        dark -> scheme.surfaceContainerHighest
        else -> scheme.surfaceContainerLowest
    }
    val edge = when {
        dark && obsidian -> InfinityPureWhite.copy(alpha = 0.14f)
        dark -> scheme.onSurface.copy(alpha = 0.10f)
        else -> scheme.onSurface.copy(alpha = 0.10f)
    }
    val highlight = if (dark && obsidian) InfinityPureWhite.copy(alpha = 0.16f) else Color.Transparent
    val hoverBg = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.06f)
    val destructiveHoverBg = scheme.error.copy(alpha = if (dark) 0.14f else 0.10f)

    Surface(
        modifier = modifier.widthIn(min = 198.dp, max = 246.dp),
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = scheme.onSurface,
        border = BorderStroke(if (dark && obsidian) 0.75.dp else 0.5.dp, edge),
        shadowElevation = if (dark) 12.dp else 6.dp,
    ) {
        Column(
            modifier = Modifier
                .drawWithContent {
                    drawContent()
                    if (highlight.alpha > 0f) {
                        val stroke = 0.5.dp.toPx()
                        val inset = 14.dp.toPx()
                        drawLine(
                            color = highlight,
                            start = Offset(inset, stroke / 2f),
                            end = Offset(size.width - inset, stroke / 2f),
                            strokeWidth = stroke,
                        )
                    }
                }
                .width(IntrinsicSize.Max)
                .widthIn(min = 198.dp, max = 246.dp)
                .padding(6.dp),
        ) {
            entries.forEach { entry ->
                if (entry.dividerBefore) {
                    InfinityMenuDivider()
                }
                if (entry.isHeader) {
                    Text(
                        text = entry.label,
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    return@forEach
                }
                val textColor = when {
                    !entry.enabled -> scheme.onSurface.copy(alpha = 0.36f)
                    entry.destructive -> scheme.error
                    else -> scheme.onSurface
                }
                val iconTint = when {
                    !entry.enabled -> scheme.onSurface.copy(alpha = 0.36f)
                    entry.destructive -> scheme.error
                    entry.accentIcon -> scheme.primary
                    else -> scheme.onSurfaceVariant
                }
                val rowBg = when {
                    !entry.hovered -> Color.Transparent
                    entry.destructive -> destructiveHoverBg
                    else -> hoverBg
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(rowBg)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (entry.icon != null) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (entry.shortcut != null) {
                        Text(
                            text = entry.shortcut,
                            style = InfinityTypography.labelSmall.copy(fontSize = 11.5.sp),
                            color = if (entry.enabled) {
                                scheme.onSurfaceVariant.copy(alpha = 0.72f)
                            } else {
                                scheme.onSurface.copy(alpha = 0.28f)
                            },
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrototypeDesktopTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val caps = PlatformCapabilities(isDesktop = true)
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    )
    InfinityTheme(darkTheme = dark, preferences = prefs) {
        CompositionLocalProvider(
            LocalPlatformCapabilities provides caps,
            LocalInfinitySurfaceMood provides if (dark) InfinitySurfaceMood.Obsidian else InfinitySurfaceMood.Standard,
            content = content,
        )
    }
}

@Composable
private fun DesktopSectionTag(text: String) {
    Text(
        text = text,
        style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        softWrap = false,
    )
}

/** 预览 1：深色 Obsidian 桌面端右键菜单全景（划词引用 / 助手消息 / 用户气泡 / 输入框）。 */
@Preview(name = "1 · 桌面右键菜单全景（深色黑曜石）", widthDp = 960, heightDp = 620)
@Composable
fun DesktopContextMenuChatDarkPreview() {
    PrototypeDesktopTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // 列 1：助手正文划词选中右键
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DesktopSectionTag("助手正文 · 划词选中右键")
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.08f)),
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                append("启用新上下文菜单管线后，")
                                withStyle(
                                    SpanStyle(
                                        background = scheme.primary.copy(alpha = 0.30f),
                                        color = scheme.onSurface,
                                    ),
                                ) {
                                    append("选中任意片段可直接引用到输入框")
                                }
                                append("，无需再切换到底部弹层选字。")
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = scheme.onSurface,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    DesktopThemedContextMenuCard(
                        entries = listOf(
                            DesktopProtoMenuEntry("引用", Icons.Rounded.FormatQuote, hovered = true, accentIcon = true),
                            DesktopProtoMenuEntry("复制", Icons.Rounded.ContentCopy, shortcut = "⌘C"),
                            DesktopProtoMenuEntry("全选", Icons.Rounded.SelectAll, shortcut = "⌘A"),
                            DesktopProtoMenuEntry("复制全文", Icons.Rounded.ContentCopy, dividerBefore = true),
                            DesktopProtoMenuEntry("朗读", Icons.AutoMirrored.Rounded.VolumeUp),
                            DesktopProtoMenuEntry("重新生成", Icons.Rounded.Refresh),
                            DesktopProtoMenuEntry("从这里分支", Icons.Rounded.ForkRight),
                            DesktopProtoMenuEntry("删除", Icons.Rounded.DeleteOutline, destructive = true, dividerBefore = true),
                        ),
                    )
                }

                // 列 2：助手正文未划词直接右键
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DesktopSectionTag("助手正文 · 无选区直接右键")
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, InfinityPureWhite.copy(alpha = 0.08f)),
                    ) {
                        Text(
                            text = "直接右键任意回复，不再弹出空白原生菜单，而是直接给出完整消息操作。",
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = scheme.onSurface,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    DesktopThemedContextMenuCard(
                        entries = listOf(
                            DesktopProtoMenuEntry("引用回复", Icons.Rounded.FormatQuote, accentIcon = true),
                            DesktopProtoMenuEntry("复制全文", Icons.Rounded.ContentCopy, hovered = true),
                            DesktopProtoMenuEntry("全选", Icons.Rounded.SelectAll, shortcut = "⌘A"),
                            DesktopProtoMenuEntry("朗读", Icons.AutoMirrored.Rounded.VolumeUp, dividerBefore = true),
                            DesktopProtoMenuEntry("重新生成", Icons.Rounded.Refresh),
                            DesktopProtoMenuEntry("从这里分支", Icons.Rounded.ForkRight),
                            DesktopProtoMenuEntry("复制全部过程", Icons.Rounded.ContentCopy),
                            DesktopProtoMenuEntry("删除", Icons.Rounded.DeleteOutline, destructive = true, dividerBefore = true),
                        ),
                    )
                }

                // 列 3：用户气泡右键 + 输入框右键
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesktopSectionTag("用户消息气泡 · 右键补齐引用")
                        DesktopThemedContextMenuCard(
                            entries = listOf(
                                DesktopProtoMenuEntry("01:08", isHeader = true),
                                DesktopProtoMenuEntry("复制", Icons.Rounded.ContentCopy),
                                DesktopProtoMenuEntry("引用", Icons.Rounded.FormatQuote, hovered = true, accentIcon = true),
                                DesktopProtoMenuEntry("选择文字", Icons.Rounded.TextFields),
                                DesktopProtoMenuEntry("编辑", Icons.Rounded.Edit),
                                DesktopProtoMenuEntry("重新发送", Icons.Rounded.Refresh),
                                DesktopProtoMenuEntry("从这里分支", Icons.Rounded.ForkRight),
                                DesktopProtoMenuEntry("删除", Icons.Rounded.DeleteOutline, destructive = true, dividerBefore = true),
                            ),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesktopSectionTag("输入框 · 主题化编辑菜单")
                        DesktopThemedContextMenuCard(
                            entries = listOf(
                                DesktopProtoMenuEntry("剪切", Icons.Rounded.ContentCut, shortcut = "⌘X", enabled = false),
                                DesktopProtoMenuEntry("复制", Icons.Rounded.ContentCopy, shortcut = "⌘C", enabled = false),
                                DesktopProtoMenuEntry("粘贴", Icons.Rounded.ContentPaste, shortcut = "⌘V", hovered = true),
                                DesktopProtoMenuEntry("全选", Icons.Rounded.SelectAll, shortcut = "⌘A", dividerBefore = true),
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** 预览 2：浅色模式桌面端右键菜单（冷白容器 + 细描边 + 快捷键对齐）。 */
@Preview(name = "2 · 桌面右键菜单（浅色模式）", widthDp = 760, heightDp = 420)
@Composable
fun DesktopContextMenuLightPreview() {
    PrototypeDesktopTheme(dark = false) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopSectionTag("助手划词右键 · 浅色主题")
                DesktopThemedContextMenuCard(
                    entries = listOf(
                        DesktopProtoMenuEntry("引用", Icons.Rounded.FormatQuote, hovered = true, accentIcon = true),
                        DesktopProtoMenuEntry("复制", Icons.Rounded.ContentCopy, shortcut = "⌘C"),
                        DesktopProtoMenuEntry("全选", Icons.Rounded.SelectAll, shortcut = "⌘A"),
                        DesktopProtoMenuEntry("复制全文", Icons.Rounded.ContentCopy, dividerBefore = true),
                        DesktopProtoMenuEntry("朗读", Icons.AutoMirrored.Rounded.VolumeUp),
                        DesktopProtoMenuEntry("重新生成", Icons.Rounded.Refresh),
                        DesktopProtoMenuEntry("从这里分支", Icons.Rounded.ForkRight),
                        DesktopProtoMenuEntry("删除", Icons.Rounded.DeleteOutline, destructive = true, dividerBefore = true),
                    ),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopSectionTag("输入框右键 · 浅色主题")
                DesktopThemedContextMenuCard(
                    entries = listOf(
                        DesktopProtoMenuEntry("剪切", Icons.Rounded.ContentCut, shortcut = "⌘X"),
                        DesktopProtoMenuEntry("复制", Icons.Rounded.ContentCopy, shortcut = "⌘C", hovered = true),
                        DesktopProtoMenuEntry("粘贴", Icons.Rounded.ContentPaste, shortcut = "⌘V"),
                        DesktopProtoMenuEntry("全选", Icons.Rounded.SelectAll, shortcut = "⌘A", dividerBefore = true),
                    ),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopSectionTag("剧场消息右键 · 浅色主题")
                DesktopThemedContextMenuCard(
                    entries = listOf(
                        DesktopProtoMenuEntry("复制", Icons.Rounded.ContentCopy, shortcut = "⌘C"),
                        DesktopProtoMenuEntry("全选", Icons.Rounded.SelectAll, shortcut = "⌘A"),
                        DesktopProtoMenuEntry("复制全文", Icons.Rounded.ContentCopy, dividerBefore = true),
                        DesktopProtoMenuEntry("朗读", Icons.AutoMirrored.Rounded.VolumeUp),
                        DesktopProtoMenuEntry("编辑", Icons.Rounded.Edit),
                        DesktopProtoMenuEntry("重新演绎", Icons.Rounded.Refresh),
                        DesktopProtoMenuEntry("删除", Icons.Rounded.DeleteOutline, destructive = true, dividerBefore = true),
                    ),
                )
            }
        }
    }
}

@Composable
private fun SidebarHeaderDemoColumn(
    dark: Boolean,
    showTooltip: Boolean,
    filtering: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.65f)
    Surface(
        modifier = Modifier.width(304.dp),
        shape = RoundedCornerShape(16.dp),
        color = scheme.background,
        border = BorderStroke(0.75.dp, borderColor),
    ) {
        Column {
            // 64dp 等高顶栏，与剧场/资料/设置侧栏完全对齐
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(start = 18.dp, end = 12.dp),
            ) {
                if (filtering) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.surfaceContainerLow)
                                .border(1.dp, scheme.primary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Search, null, Modifier.size(16.dp), scheme.primary)
                            Text(
                                text = "筛选当前列表",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.FilterListOff, null, Modifier.size(18.dp), scheme.primary)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "对话",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onBackground,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            // 纯动作图标按钮（不再伪装成带描边的输入框）
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (showTooltip) {
                                            if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.06f)
                                        } else {
                                            Color.Transparent
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = "快速查找",
                                    tint = if (showTooltip) scheme.onSurface else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.FilterList,
                                    contentDescription = "筛选列表",
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Spacer(Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "新建会话",
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 模拟悬停快速查找按钮时的轻巧快捷键提示气泡 + 会话列表上下文
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "置顶",
                        style = InfinityTypography.labelSmall,
                        color = scheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, borderColor),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Codex CLI", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
                                Text("Infinity-Code", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text("12/18", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        text = "最近",
                        style = InfinityTypography.labelSmall,
                        color = scheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, borderColor),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("嗨", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
                                Text("Random Chat", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text("12/19", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }

                if (showTooltip && !filtering) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 44.dp),
                        shape = RoundedCornerShape(9.dp),
                        color = if (dark) InfinityObsidianMenuContainer else scheme.surfaceContainerLowest,
                        border = BorderStroke(0.75.dp, if (dark) InfinityPureWhite.copy(alpha = 0.14f) else borderColor),
                        shadowElevation = 8.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("快速查找", style = InfinityTypography.labelMedium, color = scheme.onSurface, maxLines = 1)
                            Text("⌘K", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** 预览 3：桌面端对话侧栏顶栏去伪输入框化（常态标题 + 纯动作按钮 / 悬停提示 / 筛选展开真正输入框）。 */
@Preview(name = "3 · 对话顶栏去伪输入框化（深色）", widthDp = 980, heightDp = 340)
@Composable
fun DesktopDirectoryHeaderRedesignDarkPreview() {
    PrototypeDesktopTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopSectionTag("常态 · 统一标题「对话」+ 纯动作按钮")
                SidebarHeaderDemoColumn(dark = true, showTooltip = false, filtering = false)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopSectionTag("悬停搜索按钮 · 轻提示「快速查找 ⌘K」")
                SidebarHeaderDemoColumn(dark = true, showTooltip = true, filtering = false)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopSectionTag("点击筛选 · 原地展开真正输入框")
                SidebarHeaderDemoColumn(dark = true, showTooltip = false, filtering = true)
            }
        }
    }
}

/** 预览 4：桌面端 ⌘K 命令面板唤出形态（顶部锚定弹性进场 + 聚焦高亮 + 键盘引导）。 */
@Preview(name = "4 · ⌘K 快速查找面板（丝滑动效目标态）", widthDp = 820, heightDp = 500)
@Composable
fun DesktopQuickFindPalettePreview() {
    PrototypeDesktopTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            // 底层淡入半透明遮罩
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.scrim.copy(alpha = 0.44f)),
                contentAlignment = Alignment.TopCenter,
            ) {
                val shape = RoundedCornerShape(20.dp)
                Surface(
                    modifier = Modifier
                        .padding(top = 56.dp, start = 24.dp, end = 24.dp)
                        .widthIn(max = 564.dp)
                        .fillMaxWidth(),
                    shape = shape,
                    color = InfinityObsidianMenuContainer,
                    border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.14f)),
                    shadowElevation = 20.dp,
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), scheme.primary)
                            Text(
                                text = "查找会话、房间、面板或命令",
                                color = scheme.onSurfaceVariant,
                                fontSize = 15.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(InfinityPureWhite.copy(alpha = 0.06f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, "关闭", Modifier.size(16.dp), scheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = InfinityPureWhite.copy(alpha = 0.08f))
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "最近会话",
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                            )
                            PaletteProtoRow(
                                icon = Icons.Rounded.ChatBubbleOutline,
                                title = "Codex CLI",
                                hint = "Infinity-Code",
                                highlighted = true,
                                current = true,
                            )
                            PaletteProtoRow(
                                icon = Icons.Rounded.ChatBubbleOutline,
                                title = "科幻游戏化剧本杀",
                                hint = "Chronicle",
                                highlighted = false,
                                current = false,
                            )
                            Text(
                                text = "剧场房间",
                                style = InfinityTypography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
                            )
                            PaletteProtoRow(
                                icon = Icons.Rounded.TheaterComedy,
                                title = "雾港灯塔跑团开局",
                                hint = "剧场",
                                highlighted = false,
                                current = false,
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = InfinityPureWhite.copy(alpha = 0.08f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Text("↑ ↓  选择", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                            Text("↵  打开", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                            Text("Esc  关闭", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteProtoRow(
    icon: ImageVector,
    title: String,
    hint: String,
    highlighted: Boolean,
    current: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (highlighted || current) scheme.primary else scheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) scheme.primary.copy(alpha = 0.165f) else Color.Transparent)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(17.dp), tint)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (current) {
            Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), scheme.primary)
        }
        Text(hint, style = InfinityTypography.labelSmall, color = tint, maxLines = 1)
    }
}
