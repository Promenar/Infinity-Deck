package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.onSelectionIndicator
import com.promenar.infinity.ui.theme.selectionIndicator

/**
 * 隔离高保真原型：`smart-views-plan-a-v1`
 *
 * 确认范围：
 * 1. 外屏资源主页（`compact = false`）：卡片最小高度 `52dp`、`14dp` 圆角、横纵统一 `10dp` 间距、
 *    水平内边距 `14dp`、`18dp` 图标、`bodyMedium Medium (14sp)` 标题与 `labelMedium tnum (12sp)` 计数。
 * 2. 内屏窄左侧栏（`compact = true`）：卡片最小高度 `48dp`、`12dp` 圆角、横纵统一 `8dp` 间距、
 *    水平内边距 `10dp`、`16dp` 图标、`bodySmall Medium (13sp)` 标题与 `labelSmall tnum (11sp)` 计数。
 */
private data class SmartViewProtoItem(
    val key: String,
    val icon: ImageVector,
    val title: String,
    val badge: String? = null,
)

private val SmartViewsZhItems = listOf(
    SmartViewProtoItem("ask", Icons.Rounded.AutoAwesome, "问资料"),
    SmartViewProtoItem("memory", Icons.Rounded.Psychology, "记忆", "3"),
    SmartViewProtoItem("graph", Icons.Rounded.Hub, "图谱"),
    SmartViewProtoItem("fragments", Icons.Rounded.Forum, "片段", "460"),
)

private val SmartViewsEnItems = listOf(
    SmartViewProtoItem("ask", Icons.Rounded.AutoAwesome, "Ask"),
    SmartViewProtoItem("memory", Icons.Rounded.Psychology, "Memory", "3"),
    SmartViewProtoItem("graph", Icons.Rounded.Hub, "Graph"),
    SmartViewProtoItem("fragments", Icons.Rounded.Forum, "Snippets", "460"),
)

@Composable
private fun SmartViewsBaselineGrid(
    items: List<SmartViewProtoItem>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { entry ->
                    Surface(
                        onClick = {},
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(entry.icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            entry.badge?.let { count ->
                                Text(
                                    text = count,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartViewsPlanAGrid(
    items: List<SmartViewProtoItem>,
    selectedKey: String? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val gap = if (compact) InfinitySpacing.Small else 10.dp
    val minHeight = if (compact) InfinitySpacing.RowSingleLineHeight else 52.dp
    val corner = if (compact) InfinityShapeTokens.Medium else InfinityShapeTokens.Field
    val horizontalPadding = if (compact) 10.dp else 14.dp
    val verticalPadding = if (compact) 10.dp else 12.dp
    val contentGap = if (compact) 6.dp else InfinitySpacing.Small
    val iconSize = if (compact) 16.dp else 18.dp
    val titleStyle = if (compact) {
        MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
    } else {
        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    }
    val badgeStyle = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium)
        .copy(fontFeatureSettings = "tnum")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                pair.forEach { entry ->
                    val active = entry.key == selectedKey
                    Surface(
                        onClick = {},
                        shape = corner,
                        color = if (active) scheme.selectionIndicator(scheme.surfaceContainer) else scheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (active) 1.dp else 0.5.dp,
                            color = if (active) scheme.primary.copy(alpha = 0.65f) else scheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = minHeight),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(contentGap),
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = null,
                                tint = if (active) scheme.onSelectionIndicator else scheme.primary,
                                modifier = Modifier.size(iconSize),
                            )
                            Text(
                                text = entry.title,
                                style = titleStyle,
                                color = if (active) scheme.onSelectionIndicator else scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            entry.badge?.let { count ->
                                Text(
                                    text = count,
                                    style = badgeStyle,
                                    color = if (active) scheme.onSelectionIndicator.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProtoRemoteStatusContextCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = InfinitySpacing.Small)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                    .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "远程传输与存储",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                InfinityPillButton(
                    text = "管理传输",
                    onClick = {},
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
            }
            BoxMetaLineContext()
        }
    }
}

@Composable
private fun BoxMetaLineContext() {
    InfinityMetaLine(
        segments = listOf("1 个 SFTP 挂载", "预览缓存 0 B / 256.0 MB"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small),
    )
}

@Composable
private fun ProtoSidebarRow(icon: ImageVector, title: String, selected: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (selected) scheme.selectionIndicator(scheme.surface) else scheme.surface
    val fg = if (selected) scheme.onSelectionIndicator else scheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.ScreenHorizontal)
            .clip(MaterialTheme.shapes.large)
            .background(bg)
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(InfinitySpacing.RowIconSize))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SmartViewsPreviewCanvas(dark: Boolean, pureBlack: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = pureBlack,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Preview(name = "外屏主页深色纯黑：现状 vs 方案 A", widthDp = 412, heightDp = 640, showBackground = true)
@Composable
internal fun SmartViewsPlanAOuterDarkPreview() {
    SmartViewsPreviewCanvas(dark = true, pureBlack = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Large),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                Text(
                    text = "现状对照（36dp · 横 6 / 纵 18）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SmartViewsBaselineGrid(items = SmartViewsZhItems)
            }
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                Text(
                    text = "智能视图（方案 A：52dp · 14dp 圆角 · 10dp 等距）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SmartViewsPlanAGrid(items = SmartViewsZhItems, compact = false)
            }
            ProtoRemoteStatusContextCard()
        }
    }
}

@Preview(name = "内屏窄左侧栏深色纯黑：方案 A 紧凑 48dp", widthDp = 280, heightDp = 420, showBackground = true)
@Composable
internal fun SmartViewsPlanAInnerSidebarDarkPreview() {
    SmartViewsPreviewCanvas(dark = true, pureBlack = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = InfinitySpacing.Medium),
        ) {
            Text(
                text = "环境与远程",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = InfinitySpacing.ScreenHorizontal + InfinitySpacing.Medium,
                    end = InfinitySpacing.ScreenHorizontal,
                    bottom = InfinitySpacing.XSmall,
                ),
            )
            ProtoSidebarRow(Icons.Rounded.Terminal, "Linux 环境")
            ProtoSidebarRow(Icons.Rounded.SwapHoriz, "传输管理")
            Text(
                text = "智能视图",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = InfinitySpacing.ScreenHorizontal + InfinitySpacing.Medium,
                    end = InfinitySpacing.ScreenHorizontal,
                    top = InfinitySpacing.Large,
                    bottom = InfinitySpacing.XSmall,
                ),
            )
            SmartViewsPlanAGrid(
                items = SmartViewsZhItems,
                selectedKey = "memory",
                compact = true,
                modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.XSmall),
            )
        }
    }
}

@Preview(name = "外屏浅色窄屏 1.15x 大字号：中英对照", widthDp = 360, heightDp = 500, fontScale = 1.15f, showBackground = true)
@Composable
internal fun SmartViewsPlanALightNarrowLargeFontPreview() {
    SmartViewsPreviewCanvas(dark = false, pureBlack = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Large),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                Text(
                    text = "智能视图",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SmartViewsPlanAGrid(items = SmartViewsZhItems, compact = false)
            }
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                Text(
                    text = "Smart Views",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SmartViewsPlanAGrid(items = SmartViewsEnItems, selectedKey = "fragments", compact = false)
            }
            ProtoRemoteStatusContextCard()
        }
    }
}
