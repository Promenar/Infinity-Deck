package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewSidebar
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors

@Composable
private fun DesktopRecordingProtoTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (darkTheme) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = darkTheme,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides if (darkTheme) InfinitySurfaceMood.Obsidian else InfinitySurfaceMood.Standard,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = if (darkTheme) InfinityPureBlack else MaterialTheme.colorScheme.background,
                content = content,
            )
        }
    }
}

/** 模拟 macOS 主窗口 76dp 左侧主导航轨（对话 / 剧场 / 资料 / 录音 [激活] + 底部同步/主题/设置），完整呈现桌面上下文。 */
@Composable
private fun ProtoDesktopNavRail(darkTheme: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val railBg = if (darkTheme) scheme.surfaceContainerLowest else scheme.surfaceContainerLow
    Column(
        modifier = Modifier
            .width(76.dp)
            .fillMaxHeight()
            .background(railBg)
            .padding(top = 14.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // macOS 窗口红绿灯占位
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(11.dp).background(scheme.outlineVariant.copy(alpha = 0.7f), CircleShape))
            Box(Modifier.size(11.dp).background(scheme.outlineVariant.copy(alpha = 0.7f), CircleShape))
            Box(Modifier.size(11.dp).background(scheme.outlineVariant.copy(alpha = 0.7f), CircleShape))
        }
        Spacer(Modifier.height(22.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProtoRailNavItem(Icons.Rounded.ChatBubbleOutline, "对话", selected = false)
            ProtoRailNavItem(Icons.Rounded.TheaterComedy, "剧场", selected = false)
            ProtoRailNavItem(Icons.Rounded.FolderOpen, "资料", selected = false)
            ProtoRailNavItem(Icons.Rounded.Mic, "录音", selected = true)
        }
        Spacer(Modifier.weight(1f))
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                ProtoRailUtilityButton(Icons.Rounded.Sync)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(7.dp)
                        .background(domain.success, CircleShape),
                )
            }
            ProtoRailUtilityButton(if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode)
            ProtoRailUtilityButton(Icons.Rounded.Settings)
        }
    }
}

@Composable
private fun ProtoRailNavItem(icon: ImageVector, label: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (selected) scheme.primary.copy(alpha = 0.16f) else Color.Transparent
    val border = if (selected) scheme.primary.copy(alpha = 0.40f) else Color.Transparent
    val fg = if (selected) scheme.primary else scheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .then(if (selected) Modifier.border(0.75.dp, border, RoundedCornerShape(12.dp)) else Modifier)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(19.dp))
        Text(
            text = label,
            style = InfinityTypography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProtoRailUtilityButton(icon: ImageVector) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.7f))
            .border(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun ProtoDesktopHeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val bg = if (active) scheme.primary.copy(alpha = if (dark) 0.16f else 0.12f) else Color.Transparent
    val tint = if (active) scheme.primary else scheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

private data class ProtoRecordingRowItem(
    val id: String,
    val group: String,
    val title: String,
    val timeLabel: String,
    val statusLabel: String,
    val duration: String,
    val selected: Boolean = false,
    val hovered: Boolean = false,
    val live: Boolean = false,
)

/**
 * 桌面端左侧主目录栏（296dp，与「对话」「资料」等宽等高 64dp 顶栏）：
 * - 零无意义返回箭头；
 * - 顶栏与「对话」同构（大标题「录音」 + 原地展开筛选按钮 + 多选 + 录音设置）；
 * - 紧致主动作按钮「开始录音」（录音进行中自动切为活跃录音指示卡，实时跳秒且可随时切回）；
 * - 日期分组单选列表（点选即右侧原地切换，无手机式 `>` 跳转箭头，支持右键上下文菜单）。
 */
@Composable
private fun ProtoDesktopRecordingSidebar(
    widthDp: Dp,
    darkTheme: Boolean,
    searchActive: Boolean,
    searchQuery: String,
    liveRecording: Boolean,
    items: List<ProtoRecordingRowItem>,
    showContextMenuOnIndex: Int? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val sidebarBg = if (darkTheme) scheme.surfaceContainerLowest.copy(alpha = 0.55f) else scheme.background

    Box(
        modifier = Modifier
            .width(widthDp)
            .fillMaxHeight()
            .background(if (darkTheme) InfinityPureBlack else scheme.background)
            .background(sidebarBg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 64dp 目录顶栏（严格对齐右侧工作台 64dp 顶栏基准线）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(start = if (searchActive) 14.dp else 18.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (searchActive) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = searchQuery,
                            style = InfinityTypography.bodyMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Rounded.Cancel,
                            contentDescription = "清除关键词",
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "取消",
                            style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = scheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    Text(
                        text = "录音",
                        style = InfinityTypography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    ProtoDesktopHeaderIcon(Icons.Rounded.Search, "搜索录音")
                    ProtoDesktopHeaderIcon(Icons.Rounded.Checklist, "批量管理")
                    ProtoDesktopHeaderIcon(Icons.Rounded.Tune, "录音选项")
                }
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))

            // 紧致新建录音主入口 / 活跃录音实时卡（取代原 168dp 手机巨型头图，释放 124dp 列表空间）
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
                if (liveRecording) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.error.copy(alpha = if (darkTheme) 0.14f else 0.09f),
                        border = BorderStroke(0.75.dp, scheme.error.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(Modifier.size(8.dp).background(scheme.error, CircleShape))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "正在录音",
                                    style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "录音 2026-12-25 00:25",
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "01:24",
                                style = InfinityTypography.labelMedium.copy(
                                    fontFamily = InfinityMonospace,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = scheme.error,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = scheme.primary,
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = "开始录音",
                                style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 日期分组录音单选列表（点选即右栏切换，零手机式 > 箭头）
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                var lastGroup: String? = null
                items.forEachIndexed { idx, item ->
                    if (item.group != lastGroup) {
                        if (lastGroup != null) Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.group,
                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        lastGroup = item.group
                    }
                    val isContextTarget = showContextMenuOnIndex == idx
                    val rowBg = when {
                        item.selected -> scheme.primary.copy(alpha = if (darkTheme) 0.16f else 0.11f)
                        isContextTarget -> Color.Transparent
                        item.hovered -> if (darkTheme) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.04f)
                        else -> Color.Transparent
                    }
                    val rowBorder = when {
                        isContextTarget -> BorderStroke(1.5.dp, scheme.primary.copy(alpha = 0.78f))
                        item.selected -> BorderStroke(0.75.dp, scheme.primary.copy(alpha = if (darkTheme) 0.40f else 0.30f))
                        else -> null
                    }
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = rowBg,
                        border = rowBorder,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (item.selected) scheme.primary.copy(alpha = if (darkTheme) 0.22f else 0.16f)
                                        else scheme.surfaceContainerHigh,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = if (item.selected) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = item.title,
                                        style = InfinityTypography.bodyMedium.copy(
                                            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = item.duration,
                                        style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                                        color = if (item.selected) scheme.primary else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                InfinityMetaLine(
                                    segments = listOf(item.timeLabel, item.statusLabel),
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 右键菜单紧贴第 2 条聚焦目标卡下缘留出 4dp 呼吸间隙（完整保留圆角蓝框，零压边）
        if (showContextMenuOnIndex != null) {
            val shape = RoundedCornerShape(14.dp)
            Surface(
                shape = shape,
                color = if (darkTheme) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.80f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 318.dp, end = 12.dp)
                    .width(172.dp)
                    .shadow(10.dp, shape),
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    ProtoDesktopCtxItem(Icons.Rounded.Edit, "重命名")
                    ProtoDesktopCtxItem(Icons.Rounded.IosShare, "导出录音文档")
                    ProtoDesktopCtxItem(Icons.Rounded.FolderOpen, "在访达中显示")
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 6.dp),
                        color = scheme.outlineVariant.copy(alpha = 0.55f),
                    )
                    ProtoDesktopCtxItem(Icons.Rounded.DeleteOutline, "删除录音", destructive = true)
                }
            }
        }
    }
}

@Composable
private fun ProtoDesktopCtxItem(icon: ImageVector, label: String, destructive: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val fg = if (destructive) scheme.error else scheme.onSurface
    val iconFg = if (destructive) scheme.error else scheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = InfinityTypography.bodySmall.copy(fontSize = 13.sp),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProtoDesktopStudioDropdownPill(
    label: String,
    leadingIcon: ImageVector,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(leadingIcon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun ProtoDesktopSpeakerStrip() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    // 严格合计 100%（2% + 39% + 25% + 34%），与顶部波形四色时间段和逐字稿时间戳一一对应
    val speakers = listOf(
        Triple("说话人 1", "2%", scheme.primary),
        Triple("说话人 2", "39%", domain.warning),
        Triple("说话人 3", "25%", domain.success),
        Triple("说话人 4", "34%", scheme.tertiary),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        speakers.forEach { (name, pct, tint) ->
            Surface(
                shape = CircleShape,
                color = tint.copy(alpha = 0.14f),
                border = BorderStroke(0.5.dp, tint.copy(alpha = 0.28f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(6.dp).background(tint, CircleShape))
                    Text(name, style = InfinityTypography.labelMedium.copy(fontSize = 11.5.sp), color = scheme.onSurface, maxLines = 1)
                    Text(pct, style = InfinityTypography.labelSmall.copy(fontSize = 10.5.sp, fontFamily = InfinityMonospace), color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ProtoDesktopWaveformBar(live: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val barHeights = listOf(
        0.28f, 0.72f, 0.54f, 0.86f, 0.61f, 0.34f, 0.48f, 0.32f, 0.78f, 0.92f,
        0.66f, 0.44f, 0.56f, 0.80f, 0.42f, 0.62f, 0.88f, 0.74f, 0.94f, 0.68f,
        0.52f, 0.79f, 0.90f, 0.64f, 0.71f, 0.45f, 0.82f, 0.60f, 0.76f, 0.40f,
    )
    // 与说话人芯片严格一致（2% / 39% / 25% / 34%）
    val spans = listOf(
        Triple(0f, 0.02f, scheme.primary),
        Triple(0.02f, 0.41f, domain.warning),
        Triple(0.41f, 0.66f, domain.success),
        Triple(0.66f, 1.00f, scheme.tertiary),
    )
    val playheadFrac = 0.41f // 对应 02:42 播放位置
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(0.75.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (live) "01:24" else "02:42",
                    style = InfinityTypography.titleLarge.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
                if (live) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.size(7.dp).background(scheme.error, CircleShape))
                        Text(
                            text = "录音中 · MacBook Pro 麦克风",
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                } else {
                    Text(
                        text = "06:31 · 原录音",
                        style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (live) {
                VerticalDivider(modifier = Modifier.height(32.dp), color = scheme.outlineVariant.copy(alpha = 0.6f))
            }
            Canvas(modifier = Modifier.weight(1f).height(38.dp)) {
                val count = 72
                val step = size.width / count
                val barW = (step * 0.44f).coerceIn(2.dp.toPx(), 3.dp.toPx())
                val midY = if (live) size.height / 2f else size.height * 0.42f
                val maxH = size.height * 0.72f
                val liveCursorIndex = (count * 0.72f).toInt()
                for (i in 0 until count) {
                    val pos = (i + 0.5f) / count
                    val x = i * step + (step - barW) / 2f
                    if (live) {
                        if (i <= liveCursorIndex) {
                            val h = (maxH * barHeights[i % barHeights.size]).coerceAtLeast(4.dp.toPx())
                            val alpha = if (i > liveCursorIndex - 8) 0.96f else 0.58f
                            drawRoundRect(
                                color = scheme.primary.copy(alpha = alpha),
                                topLeft = Offset(x, midY - h / 2f),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                            )
                        } else {
                            // 右侧尚未录入的静默基线点，明确实时推进方向
                            val dotH = 3.dp.toPx()
                            drawRoundRect(
                                color = scheme.outlineVariant.copy(alpha = 0.42f),
                                topLeft = Offset(x, midY - dotH / 2f),
                                size = Size(barW, dotH),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                            )
                        }
                    } else {
                        val baseColor = spans.firstOrNull { pos >= it.first && pos <= it.second }?.third ?: scheme.tertiary
                        val barAlpha = if (pos <= playheadFrac) 0.92f else 0.42f
                        val h = (maxH * barHeights[i % barHeights.size]).coerceAtLeast(4.dp.toPx())
                        drawRoundRect(
                            color = baseColor.copy(alpha = barAlpha),
                            topLeft = Offset(x, midY - h / 2f),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }
                }
                if (live) {
                    val cursorX = (liveCursorIndex + 1) * step
                    drawLine(
                        color = scheme.error,
                        start = Offset(cursorX, 3.dp.toPx()),
                        end = Offset(cursorX, size.height - 3.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                } else {
                    val trackY = size.height - 3.dp.toPx()
                    val gap = 2.dp.toPx()
                    spans.forEach { (s, e, c) ->
                        val left = s * size.width + gap / 2f
                        val w = ((e - s) * size.width - gap).coerceAtLeast(3.dp.toPx())
                        drawRoundRect(
                            color = c.copy(alpha = 0.85f),
                            topLeft = Offset(left, trackY),
                            size = Size(w, 2.5.dp.toPx()),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                        )
                    }
                    // 清晰竖向 Playhead 播放游标
                    val playX = size.width * playheadFrac
                    drawLine(
                        color = scheme.onSurface,
                        start = Offset(playX, 2.dp.toPx()),
                        end = Offset(playX, size.height - 6.dp.toPx()),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            if (!live) {
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.75f)),
                ) {
                    Text(
                        text = "1×",
                        style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace),
                        color = scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "播放", tint = scheme.onSurface, modifier = Modifier.size(21.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoDesktopMermaidCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProtoDeskDiagramBox("技术与工具选型", emphasized = true)
                Canvas(modifier = Modifier.fillMaxWidth().height(22.dp)) {
                    val colW = (size.width - 16.dp.toPx()) / 3f
                    val centers = listOf(colW / 2f, size.width / 2f, size.width - colW / 2f)
                    val midX = size.width / 2f
                    val midY = size.height * 0.44f
                    val stroke = Stroke(1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val arrow = 3.5.dp.toPx()
                    val path = Path().apply {
                        moveTo(midX, 0f); lineTo(midX, midY)
                        moveTo(centers.first(), midY); lineTo(centers.last(), midY)
                        centers.forEach { cx ->
                            moveTo(cx, midY); lineTo(cx, size.height)
                            moveTo(cx - arrow, size.height - arrow); lineTo(cx, size.height); lineTo(cx + arrow, size.height - arrow)
                        }
                    }
                    drawPath(path, scheme.outline.copy(alpha = 0.85f), style = stroke)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtoDeskDiagramBox("PI / MINIMIX", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDeskDiagramBox("小米设备部署", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDeskDiagramBox("智能体封装", modifier = Modifier.weight(1f).fillMaxHeight())
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                    val colW = (size.width - 16.dp.toPx()) / 3f
                    val centers = listOf(colW / 2f, size.width / 2f, size.width - colW / 2f)
                    val stroke = Stroke(1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val arrow = 3.5.dp.toPx()
                    centers.forEach { cx ->
                        val p = Path().apply {
                            moveTo(cx, 0f); lineTo(cx, size.height)
                            moveTo(cx - arrow, size.height - arrow); lineTo(cx, size.height); lineTo(cx + arrow, size.height - arrow)
                        }
                        drawPath(p, scheme.outline.copy(alpha = 0.85f), style = stroke)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtoDeskSubBox("评估：不建议选用\n仅纯音频单一功能", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDeskSubBox("成本可控\n按需部署上线", modifier = Modifier.weight(1f).fillMaxHeight())
                    ProtoDeskSubBox("DSH / DI 路线\n非当前首选习惯", modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "全屏查看", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Icon(Icons.Rounded.Download, contentDescription = "导出图片", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoDeskDiagramBox(text: String, emphasized: Boolean = false, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (emphasized) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, if (emphasized) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(text, style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium), color = scheme.onSurface, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ProtoDeskSubBox(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(text, style = InfinityTypography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp), color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun ProtoDeskOpticalFallback() {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    InfinityOpticalVeilContainer(
        accent = domain.warning,
        contentPadding = PaddingValues(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(Icons.Rounded.AccountTree, contentDescription = null, tint = domain.warning, modifier = Modifier.size(15.dp))
            Text(
                text = "图表语法有误，暂无法渲染",
                style = InfinityTypography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
            )
        }
        Row(
            modifier = Modifier.padding(start = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(Icons.Rounded.Code to "源码", Icons.Rounded.ContentCopy to "复制").forEachIndexed { idx, (icon, label) ->
                val bg = if (idx == 0) {
                    if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.065f)
                } else {
                    if (dark) InfinityPureWhite.copy(alpha = 0.045f) else scheme.onSurface.copy(alpha = 0.04f)
                }
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text(label, style = InfinityTypography.labelMedium.copy(fontSize = 12.sp), color = scheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun ProtoDesktopUtterance(
    time: String,
    speaker: String,
    tint: Color,
    text: String,
    active: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val containerModifier = if (active) {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(scheme.primary.copy(alpha = if (dark) 0.10f else 0.06f))
            .border(0.75.dp, scheme.primary.copy(alpha = if (dark) 0.28f else 0.22f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    } else {
        Modifier.fillMaxWidth()
    }
    Column(modifier = containerModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityPillButton(
                text = time,
                onClick = {},
                tone = if (active) InfinityPillTone.PRIMARY else InfinityPillTone.NEUTRAL,
                icon = Icons.Rounded.PlayArrow,
                compact = true,
            )
            Surface(shape = CircleShape, color = tint.copy(alpha = 0.14f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.size(6.dp).background(tint, CircleShape))
                    Text(speaker, style = InfinityTypography.labelMedium, color = scheme.onSurface)
                }
            }
        }
        Text(text = text, style = InfinityTypography.bodyMedium.forReading(), color = scheme.onSurface)
    }
}

/**
 * 右侧全宽录音工作台：
 * - 64dp 顶栏（左侧侧栏折叠按钮 + 可编辑标题 + 轻日期 + 右侧「继续录音」与全局「⋯」）；
 * - 宽屏（右栏 >= 720dp）：45% 逐字稿 | 55% 整理稿双栏并排；
 * - 窄桌面窗口（右栏 < 720dp）：自动退化为合并 48dp 页签单栏，左目录栏保持常驻不跳页。
 */
@Composable
private fun ProtoDesktopRecordingStudio(
    darkTheme: Boolean,
    live: Boolean,
    dualPane: Boolean,
    showFallbackDiagram: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    Column(modifier = Modifier.fillMaxSize()) {
        // 64dp 右侧工作台顶栏（与左侧 64dp 目录顶栏通栏齐平）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProtoDesktopHeaderIcon(Icons.Outlined.ViewSidebar, "收起录音列表")
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = if (live) "录音 2026-12-25 00:25" else "录音 2026-12-24 20:40",
                    style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "重命名录音",
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (live) "刚刚" else "昨天 20:40",
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (!live) {
                InfinityPillButton(
                    text = "继续录音",
                    onClick = {},
                    tone = InfinityPillTone.NEUTRAL,
                    icon = Icons.Rounded.Mic,
                    compact = true,
                )
            }
            ProtoDesktopHeaderIcon(Icons.Rounded.MoreHoriz, "录音操作")
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))

        // 波形播放器 / 实时录制波形条
        Box(modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 10.dp)) {
            ProtoDesktopWaveformBar(live = live)
        }

        if (dualPane) {
            // 宽屏 45% 逐字稿 | 55% 整理稿双栏
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            ) {
                // 左分栏：逐字稿（45%）
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .padding(end = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "逐字稿",
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (!live) {
                            ProtoDesktopStudioDropdownPill("转写", Icons.Rounded.GraphicEq)
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                    Spacer(Modifier.height(10.dp))
                    if (!live) {
                        ProtoDesktopSpeakerStrip()
                        Spacer(Modifier.height(12.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (live) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("00:00", style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace), color = scheme.onSurfaceVariant)
                                Text(
                                    "我们这次先把桌面端录音工作台从手机放大版改成原生主从双栏，左侧保留列表随时点切，右侧直接并排看逐字稿和整理稿。",
                                    style = InfinityTypography.bodyMedium.forReading(),
                                    color = scheme.onSurface,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("00:52", style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace), color = scheme.primary)
                                Text(
                                    "如果窗口拉窄到一千像素左右，右侧就自动收敛成合并页签，同时左侧列表仍然常驻不跳页……",
                                    style = InfinityTypography.bodyMedium.forReading(),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            ProtoDesktopUtterance(
                                time = "00:00",
                                speaker = "说话人 1",
                                tint = scheme.primary,
                                text = "我们先过一下今天工具选型与部署成本的讨论。",
                            )
                            ProtoDesktopUtterance(
                                time = "00:08",
                                speaker = "说话人 2",
                                tint = domain.warning,
                                text = "最多输出结果因为以前什么全量化什么标准化你是不懂的，我自己用我的工具不就行，那我后面给他布个小米的没几个钱。老套餐拿一档的 PLUS PRO，国内审查比较松。",
                            )
                            ProtoDesktopUtterance(
                                time = "02:42",
                                speaker = "说话人 3",
                                tint = domain.success,
                                text = "国内本来量没那么大，而且得看你带出来以后有多少人在用、并发多少。如果一个账号平时一两台电脑，突然每天并发变成二十三十四十，那一下就是给他做测试。",
                                active = true,
                            )
                            ProtoDesktopUtterance(
                                time = "04:18",
                                speaker = "说话人 4",
                                tint = scheme.tertiary,
                                text = "所以工具选型优先看生态与长期可控度，纯音频单一功能方案不建议直接引入主链路。",
                            )
                        }
                    }
                }
                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.50f))
                // 右分栏：整理稿（55%，给流程图、表格与长文更充裕横向空间）
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .padding(start = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "整理稿",
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        ProtoDesktopStudioDropdownPill("简体中文", Icons.Rounded.Language)
                        if (!live) {
                            ProtoDesktopHeaderIcon(Icons.Rounded.EditNote, "编辑整理稿")
                            ProtoDesktopHeaderIcon(Icons.Rounded.IosShare, "导出")
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                    Spacer(Modifier.height(12.dp))
                    if (live) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = scheme.surfaceContainerLow,
                            border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "实时草稿 · 结束后自动精修",
                                    style = InfinityTypography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("00:00", style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace), color = scheme.primary)
                                Text(
                                    "明确桌面端录音工作台采用「左侧常驻目录 + 右侧双栏工作区」架构，消除手机放大版跳页割裂。",
                                    style = InfinityTypography.bodyMedium.forReading(),
                                    color = scheme.onSurface,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("00:52", style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace), color = scheme.primary)
                                Text(
                                    "窗口收窄至约 1000px 时右侧自动切回合并页签，同时保持左侧录音列表常驻。",
                                    style = InfinityTypography.bodyMedium.forReading(),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                                InfinityMetaLine(
                                    segments = listOf("云端", "Gemini 3.5 Flash", "昨天 20:51"),
                                    style = InfinityTypography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "综合业务规划与生态布局结构化综述",
                                style = InfinityTypography.headlineSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    lineBreak = LineBreak.Heading,
                                ),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "本综述整合了关于技术工具选型、套餐与风控、业务体量与测试、商业化逻辑以及角色定位的多方要点，旨在厘清当前技术路径与推进计划。",
                                style = InfinityTypography.bodyMedium.forReading(),
                                color = scheme.onSurfaceVariant,
                            )
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                            Text(
                                text = "一、技术与工具选型",
                                style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                            )
                            if (showFallbackDiagram) {
                                ProtoDeskOpticalFallback()
                            } else {
                                ProtoDesktopMermaidCard()
                            }
                        }
                    }
                }
            }
        } else {
            // 紧凑桌面窗口（如 1024×720）：右栏自动退化为合并 48dp 页签单栏，左目录栏继续常驻
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text("逐字稿", style = InfinityTypography.titleSmall, color = scheme.onSurfaceVariant)
                        }
                        Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text("整理稿", style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .width(34.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                    .background(scheme.primary),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ProtoDesktopStudioDropdownPill("简体中文", Icons.Rounded.Language)
                        ProtoDesktopHeaderIcon(Icons.Rounded.EditNote, "编辑整理稿")
                        ProtoDesktopHeaderIcon(Icons.Rounded.IosShare, "导出")
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                        InfinityMetaLine(
                            segments = listOf("云端", "Gemini 3.5 Flash", "昨天 20:51"),
                            style = InfinityTypography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "综合业务规划与生态布局结构化综述",
                        style = InfinityTypography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineBreak = LineBreak.Heading,
                        ),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "本综述整合了关于技术工具选型、套餐与风控、业务体量与测试、商业化逻辑以及角色定位的多方要点，旨在厘清当前技术路径与推进计划。",
                        style = InfinityTypography.bodyMedium.forReading(),
                        color = scheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Text(
                        text = "一、技术与工具选型",
                        style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                    )
                    ProtoDesktopMermaidCard()
                }
            }
        }

        // 仅在实时录音进行中呈现右侧底部录制控制条（查看历史态零底部空栏）
        if (live) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityPillButton(text = "放弃", onClick = {}, tone = InfinityPillTone.DANGER, compact = true)
                Spacer(Modifier.weight(1f))
                InfinityPillButton(text = "暂停", onClick = {}, tone = InfinityPillTone.NEUTRAL, icon = Icons.Rounded.Pause, compact = true)
                InfinityPillButton(text = "结束并保存", onClick = {}, tone = InfinityPillTone.PRIMARY, icon = Icons.Rounded.Stop, compact = true)
            }
        }
    }
}

private fun sampleDesktopRecordings(selectedFirst: Boolean = true, hoveredSecond: Boolean = false) = listOf(
    ProtoRecordingRowItem("r1", "昨天", "录音 2026-12-24 20:40", "20:40", "有整理稿", "06:31", selected = selectedFirst),
    ProtoRecordingRowItem("r2", "2026年12月19日", "录音 2026-12-19 05:26", "05:26", "有整理稿", "03:35", hovered = hoveredSecond),
    ProtoRecordingRowItem("r3", "2026年12月17日", "录音 2026-12-17 12:57", "12:57", "有整理稿", "00:44"),
    ProtoRecordingRowItem("r4", "2026年12月17日", "产品架构评审会", "10:15", "有整理稿", "18:42"),
)

// ---------------------------------------------------------------------------
// D1: macOS 桌面标准宽屏（1360×840）深色 · 常驻左侧 296dp 目录 + 右侧全宽双栏工作台（零跳页）
// ---------------------------------------------------------------------------
@Preview(name = "D1 Desktop Master-Detail Dark", widthDp = 1360, heightDp = 840, showBackground = true)
@Composable
fun D1_DesktopRecordingMasterDetailDarkPreview() {
    DesktopRecordingProtoTheme(darkTheme = true) {
        Row(modifier = Modifier.fillMaxSize()) {
            ProtoDesktopNavRail(darkTheme = true)
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ProtoDesktopRecordingSidebar(
                widthDp = 296.dp,
                darkTheme = true,
                searchActive = false,
                searchQuery = "",
                liveRecording = false,
                items = sampleDesktopRecordings(selectedFirst = true),
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ProtoDesktopRecordingStudio(darkTheme = true, live = false, dualPane = true)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// D2: macOS 桌面标准宽屏（1360×840）浅色 · 侧栏原地筛选展开 + 右键上下文菜单 + 光学雾带降级
// ---------------------------------------------------------------------------
@Preview(name = "D2 Desktop Master-Detail Light Search & Menu", widthDp = 1360, heightDp = 840, showBackground = true)
@Composable
fun D2_DesktopRecordingMasterDetailLightPreview() {
    DesktopRecordingProtoTheme(darkTheme = false) {
        Row(modifier = Modifier.fillMaxSize()) {
            ProtoDesktopNavRail(darkTheme = false)
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ProtoDesktopRecordingSidebar(
                widthDp = 296.dp,
                darkTheme = false,
                searchActive = true,
                searchQuery = "录音 2026",
                liveRecording = false,
                items = sampleDesktopRecordings(selectedFirst = true, hoveredSecond = true).take(3),
                showContextMenuOnIndex = 1,
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ProtoDesktopRecordingStudio(darkTheme = false, live = false, dualPane = true, showFallbackDiagram = true)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// D3: macOS 桌面标准宽屏（1360×840）深色 · 实时录音进行态（左侧活跃录音卡 + 右侧实时双栏与底控条）
// ---------------------------------------------------------------------------
@Preview(name = "D3 Desktop Live Recording Dark", widthDp = 1360, heightDp = 840, showBackground = true)
@Composable
fun D3_DesktopRecordingLiveCaptureDarkPreview() {
    DesktopRecordingProtoTheme(darkTheme = true) {
        Row(modifier = Modifier.fillMaxSize()) {
            ProtoDesktopNavRail(darkTheme = true)
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ProtoDesktopRecordingSidebar(
                widthDp = 296.dp,
                darkTheme = true,
                searchActive = false,
                searchQuery = "",
                liveRecording = true,
                items = sampleDesktopRecordings(selectedFirst = false),
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ProtoDesktopRecordingStudio(darkTheme = true, live = true, dualPane = true)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// D4: macOS 紧凑桌面窗口（1024×720）深色 · 左目录常驻 + 右侧自动收敛为合并页签单栏
// ---------------------------------------------------------------------------
@Preview(name = "D4 Desktop Compact Window Dark", widthDp = 1024, heightDp = 720, showBackground = true)
@Composable
fun D4_DesktopRecordingCompactWindowDarkPreview() {
    DesktopRecordingProtoTheme(darkTheme = true) {
        Row(modifier = Modifier.fillMaxSize()) {
            ProtoDesktopNavRail(darkTheme = true)
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ProtoDesktopRecordingSidebar(
                widthDp = 272.dp,
                darkTheme = true,
                searchActive = false,
                searchQuery = "",
                liveRecording = false,
                items = sampleDesktopRecordings(selectedFirst = true),
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ProtoDesktopRecordingStudio(darkTheme = true, live = false, dualPane = false)
            }
        }
    }
}
