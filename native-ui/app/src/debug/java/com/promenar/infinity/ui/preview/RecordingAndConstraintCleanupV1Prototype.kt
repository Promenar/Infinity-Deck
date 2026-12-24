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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewSidebar
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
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
import com.promenar.infinity.ui.theme.infinityDomainColors

@Composable
private fun CleanupProtoTheme(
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
                contentColor = MaterialTheme.colorScheme.onBackground,
                content = content,
            )
        }
    }
}

@Composable
private fun CleanupProtoNavRail(darkTheme: Boolean, activeTab: String) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            repeat(3) {
                Box(Modifier.size(11.dp).background(scheme.outlineVariant.copy(alpha = 0.7f), CircleShape))
            }
        }
        Spacer(Modifier.height(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            listOf(
                Triple("chat", Icons.Rounded.ChatBubbleOutline, "对话"),
                Triple("theater", Icons.Rounded.TheaterComedy, "剧场"),
                Triple("library", Icons.Rounded.FolderOpen, "资料"),
                Triple("recording", Icons.Rounded.Mic, "录音"),
            ).forEach { (id, icon, label) ->
                val selected = activeTab == id
                val bg = if (selected) scheme.primary.copy(alpha = 0.16f) else Color.Transparent
                val fg = if (selected) scheme.primary else scheme.onSurfaceVariant
                Column(
                    modifier = Modifier
                        .width(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .then(if (selected) Modifier.border(0.75.dp, scheme.primary.copy(alpha = 0.40f), RoundedCornerShape(12.dp)) else Modifier)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(19.dp))
                    Text(label, style = InfinityTypography.labelSmall.copy(fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal), color = fg, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                CleanupProtoRailUtil(Icons.Rounded.Sync, active = false)
                Box(Modifier.align(Alignment.TopEnd).padding(2.dp).size(7.dp).background(domain.success, CircleShape))
            }
            CleanupProtoRailUtil(if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, active = false)
            CleanupProtoRailUtil(Icons.Rounded.Settings, active = activeTab == "settings")
        }
    }
}

@Composable
private fun CleanupProtoRailUtil(icon: ImageVector, active: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (active) scheme.primary.copy(alpha = 0.18f) else scheme.surfaceContainerHigh.copy(alpha = 0.7f)
    val border = if (active) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.6f)
    val tint = if (active) scheme.primary else scheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.6.dp, border, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun CleanupProtoMenuItem(
    icon: ImageVector? = null,
    label: String,
    subtitle: String? = null,
    selected: Boolean = false,
    destructive: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val fg = when {
        destructive -> scheme.error
        selected -> scheme.primary
        else -> scheme.onSurface
    }
    val iconFg = when {
        destructive -> scheme.error
        selected -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    val bg = if (selected) scheme.primary.copy(alpha = 0.12f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(17.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                style = InfinityTypography.bodySmall.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = InfinityTypography.labelSmall.copy(fontSize = 11.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun CleanupProtoDropdownRow(
    title: String,
    subtitle: String? = null,
    value: String,
    active: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (subtitle != null) 62.dp else 54.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = scheme.onSurface, maxLines = 1)
            if (subtitle != null) {
                Text(subtitle, style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Surface(
            shape = CircleShape,
            color = if (active) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
            border = BorderStroke(0.75.dp, if (active) scheme.primary.copy(alpha = 0.50f) else scheme.outlineVariant.copy(alpha = 0.65f)),
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = value,
                    style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (active) scheme.primary else scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = if (active) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// C1: 桌面端录音顶栏 `⋯` 动作菜单改为紧贴行尾展开的 InfinityDropdownMenu（彻底废除居中大弹窗）
// ---------------------------------------------------------------------------
@Preview(name = "C1 TopBar Overflow Dropdown Menu Dark", widthDp = 1280, heightDp = 760, showBackground = true)
@Composable
fun C1_DesktopRecordingTopBarMenuDarkPreview() {
    CleanupProtoTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                CleanupProtoNavRail(darkTheme = true, activeTab = "recording")
                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                // 左侧常驻目录
                Column(
                    modifier = Modifier
                        .width(296.dp)
                        .fillMaxHeight()
                        .background(scheme.surfaceContainerLowest.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = 18.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("录音", style = InfinityTypography.headlineSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Search, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.Tune, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
                    Box(Modifier.fillMaxWidth().padding(12.dp)) {
                        Surface(shape = RoundedCornerShape(11.dp), color = scheme.primary, modifier = Modifier.fillMaxWidth().height(38.dp)) {
                            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                                Icon(Icons.Rounded.Mic, null, tint = scheme.onPrimary, modifier = Modifier.size(17.dp))
                                Text("开始录音", style = InfinityTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = scheme.onPrimary)
                            }
                        }
                    }
                    Text("昨天", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = scheme.primary.copy(alpha = 0.16f),
                        border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.40f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(scheme.primary.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.GraphicEq, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("录音 2026-12-24 20:40", style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("06:31", style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace), color = scheme.primary)
                                }
                                InfinityMetaLine(segments = listOf("20:40", "有整理稿"), style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                // 右侧录音工作台
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.ViewSidebar, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp).graphicsLayer { scaleX = -1f })
                        Text("录音 2026-12-24 20:40", style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                        Icon(Icons.Rounded.Edit, null, tint = scheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
                        Text("昨天 20:40", style = InfinityTypography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        InfinityPillButton(text = "继续录音", onClick = {}, tone = InfinityPillTone.NEUTRAL, icon = Icons.Rounded.Mic, compact = true)
                        // 激活态 `⋯` 按钮（锚定下方紧贴弹出菜单）
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(scheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MoreHoriz, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
                    // 背景工作区示意
                    Box(Modifier.fillMaxWidth().padding(24.dp)) {
                        Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainer, border = BorderStroke(0.75.dp, scheme.outlineVariant), modifier = Modifier.fillMaxWidth().height(64.dp)) {
                            Row(
                                Modifier.fillMaxSize().padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Text("06:31", style = InfinityTypography.titleLarge.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.SemiBold))
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    listOf(10, 18, 26, 14, 22, 30, 16, 12, 24, 28, 19, 11, 21, 29, 15, 25, 17, 13, 27, 20, 14, 23, 18, 11, 22, 26, 15, 19, 12, 24, 16, 10).forEachIndexed { i, h ->
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(h.dp)
                                                .clip(CircleShape)
                                                .background(if (i < 11) scheme.primary.copy(alpha = 0.72f) else scheme.outlineVariant.copy(alpha = 0.78f)),
                                        )
                                    }
                                }
                                Text("1×", style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace), color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                    Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp)) {
                        Column(Modifier.weight(0.45f).padding(end = 18.dp)) {
                            Text("逐字稿", style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                            Spacer(Modifier.height(14.dp))
                            Text("我们先过一下今天工具选型与部署成本的讨论。", style = InfinityTypography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                        VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                        Column(Modifier.weight(0.55f).padding(start = 18.dp)) {
                            Text("整理稿", style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                            Spacer(Modifier.height(14.dp))
                            Text("综合业务规划与生态布局结构化综述", style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                }
            }

            // 紧贴顶栏 `⋯` 右缘正下方 4dp 展开的 InfinityDropdownMenu（零全屏黑遮罩、零居中大弹窗）
            val menuShape = RoundedCornerShape(14.dp)
            Surface(
                shape = menuShape,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 52.dp, end = 20.dp)
                    .width(204.dp)
                    .shadow(12.dp, menuShape),
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    CleanupProtoMenuItem(Icons.Rounded.Tune, "录音整理")
                    CleanupProtoMenuItem(Icons.Rounded.Description, "本录音热词")
                    CleanupProtoMenuItem(Icons.Rounded.Refresh, "重新整理")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp), color = scheme.outlineVariant.copy(alpha = 0.55f))
                    CleanupProtoMenuItem(Icons.Rounded.IosShare, "导出录音文档")
                    CleanupProtoMenuItem(Icons.Rounded.GraphicEq, "导出 M4A 音频")
                    CleanupProtoMenuItem(Icons.Rounded.GraphicEq, "导出 WAV 音频")
                    CleanupProtoMenuItem(Icons.Rounded.FolderOpen, "在访达中显示")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp), color = scheme.outlineVariant.copy(alpha = 0.55f))
                    CleanupProtoMenuItem(Icons.Rounded.DeleteOutline, "删除录音", destructive = true)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// C2: 收紧后的「录音整理」设置弹窗（440dp 单列，零平铺单选、零左右失衡空洞，整理方式改为紧贴下拉）
// ---------------------------------------------------------------------------
@Preview(name = "C2 Compact Recording Options Dialog Dropdown Dark", widthDp = 960, heightDp = 740, showBackground = true)
@Composable
fun C2_RecordingOptionsCompactDropdownDarkPreview() {
    CleanupProtoTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            Box {
                val dialogShape = RoundedCornerShape(22.dp)
                Surface(
                    shape = dialogShape,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.75f)),
                    modifier = Modifier.width(448.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // 标题栏
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(scheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Tune, null, tint = scheme.primary, modifier = Modifier.size(19.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("录音整理", style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text("仅应用于此录音", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.Close, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }

                        // 分组 1：整理与输出（彻底消灭 3 行平铺单选，双行严格 54dp 等高对称紧贴下拉）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("整理与输出", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = scheme.surfaceContainer,
                                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                            ) {
                                Column {
                                    CleanupProtoDropdownRow(
                                        title = "整理方式",
                                        value = "优先云端",
                                        active = true,
                                    )
                                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 14.dp))
                                    CleanupProtoDropdownRow(
                                        title = "整理稿输出语言",
                                        value = "简体中文",
                                        active = false,
                                    )
                                }
                            }
                        }

                        // 分组 2：录制选项（同组开关严格 54dp 等高且与上方胶囊右缘统一对齐）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("录制选项", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = scheme.surfaceContainer,
                                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                            ) {
                                Column {
                                    Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("录制中生成整理草稿", style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp), modifier = Modifier.weight(1f))
                                        Switch(checked = true, onCheckedChange = null)
                                    }
                                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 14.dp))
                                    Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("区分说话人", style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp), modifier = Modifier.weight(1f))
                                        Switch(checked = true, onCheckedChange = null)
                                    }
                                }
                            }
                        }

                        // 分组 3：更多与全局资源（桌面端「录音整理设置」直达桌面设置分栏，零单页全屏）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("全局资源", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = scheme.surfaceContainer,
                                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                            ) {
                                Column {
                                    listOf(
                                        Icons.Rounded.Settings to "录音整理设置",
                                        Icons.Rounded.FileDownload to "离线录音准备",
                                        Icons.Rounded.Description to "热词库",
                                        Icons.Rounded.Person to "声纹库",
                                    ).forEachIndexed { idx, (ic, label) ->
                                        if (idx > 0) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 14.dp))
                                        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Icon(ic, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                            Text(label, style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp), modifier = Modifier.weight(1f))
                                            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // 底部双按钮
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                            InfinityPillButton("取消", onClick = {}, tone = InfinityPillTone.NEUTRAL)
                            InfinityPillButton("应用", onClick = {}, tone = InfinityPillTone.PRIMARY)
                        }
                    }
                }

                // 紧贴「整理方式」下拉胶囊下方 4.5dp 展开的 3 项 InfinityDropdownMenu（与胶囊及开关右缘严格对齐，零重叠、零残影）
                val menuShape = RoundedCornerShape(14.dp)
                Surface(
                    shape = menuShape,
                    color = scheme.surfaceContainerHighest,
                    border = BorderStroke(0.85.dp, scheme.outlineVariant.copy(alpha = 0.90f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 150.dp, end = 34.dp)
                        .width(220.dp)
                        .shadow(16.dp, menuShape),
                ) {
                    Column(Modifier.padding(6.dp)) {
                        CleanupProtoMenuItem(label = "本地整理", subtitle = "使用设备上的整理模型")
                        CleanupProtoMenuItem(label = "优先云端", subtitle = "每条录音单独授权", selected = true)
                        CleanupProtoMenuItem(label = "仅转写", subtitle = "保存原音和逐字稿")
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// C3: 桌面端双栏「设置 → 录音整理」（音频归档改单行下拉 + 整理模型新增独立「云端整理模型」）
// ---------------------------------------------------------------------------
@Preview(name = "C3 Desktop Settings Two-Pane Recording & Cloud Model Dark", widthDp = 1360, heightDp = 840, showBackground = true)
@Composable
fun C3_DesktopSettingsRecordingTwoPaneDarkPreview() {
    CleanupProtoTheme(darkTheme = true) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        Row(modifier = Modifier.fillMaxSize()) {
            CleanupProtoNavRail(darkTheme = true, activeTab = "settings")
            VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
            // 左侧 300dp 设置分类目录
            Column(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .background(scheme.surfaceContainerLowest.copy(alpha = 0.55f)),
            ) {
                Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                    Text("设置", style = InfinityTypography.headlineSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple(Icons.Rounded.Cloud, "提供商与模型", false),
                        Triple(Icons.Rounded.AutoAwesome, "默认模型", false),
                        Triple(Icons.Rounded.Memory, "本地推理模型", false),
                        Triple(Icons.Rounded.Mic, "录音整理", true),
                        Triple(Icons.Rounded.Palette, "外观与动效", false),
                        Triple(Icons.Rounded.Sync, "跨设备同步", false),
                    ).forEach { (ic, title, sel) ->
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (sel) scheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                            border = if (sel) BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.38f)) else null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(ic, null, tint = if (sel) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                Text(title, style = InfinityTypography.bodyMedium.copy(fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal), color = if (sel) scheme.primary else scheme.onSurface)
                            }
                        }
                    }
                }
            }
            VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
            // 右侧居中 720dp 设置内容区
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 28.dp), contentAlignment = Alignment.CenterStart) {
                    Text("录音整理", style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        modifier = Modifier.widthIn(max = 700.dp).fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        // 1. 整理模型（独立云端整理模型 + 端侧整理模型，一眼可见且体例统一！）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("整理模型", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                            Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerLow, border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f))) {
                                Column {
                                    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("云端整理模型", style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium))
                                            InfinityMetaLine(
                                                segments = listOf("跟随快速模型", "Gemini 3.5 Flash"),
                                                style = InfinityTypography.bodySmall,
                                                color = scheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 16.dp))
                                    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("端侧整理模型", style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium))
                                            InfinityMetaLine(
                                                segments = listOf("自动", "跟随当前本地对话模型"),
                                                style = InfinityTypography.bodySmall,
                                                color = scheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        // 2. 音频归档（告别 3 行平铺单选，收口为单行下拉！）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("音频归档", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.weight(1f))
                                Text("M4A 约 21 MB/时，省约 81%", style = InfinityTypography.labelSmall, color = scheme.onSurfaceVariant)
                            }
                            Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerLow, border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f))) {
                                CleanupProtoDropdownRow(
                                    title = "归档策略",
                                    subtitle = "8 小时约占 1.09 GB（原 WAV 与 M4A）",
                                    value = "保留原音频",
                                )
                            }
                        }

                        // 3. 离线识别模型（紧凑展示）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("离线识别模型", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                            Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerLow, border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f))) {
                                Column {
                                    listOf(
                                        Triple("听写模型", "中英 · 约 169 MB", true),
                                        Triple("转写精修模型", "约 237 MB · 可选增强", true),
                                        Triple("声纹模型", "中文 · 约 30 MB", true),
                                    ).forEachIndexed { idx, (t, sub, installed) ->
                                        if (idx > 0) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 16.dp))
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(t, style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium))
                                                Text(sub, style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
                                            }
                                            if (installed) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                                                    Text("已安装", style = InfinityTypography.labelMedium, color = scheme.onSurface)
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 16.dp))
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("精修模式", style = InfinityTypography.bodyMedium, color = scheme.onSurface)
                                        InfinitySegmentedControl(
                                            segments = listOf(
                                                InfinitySegment("auto", "自动"),
                                                InfinitySegment("on", "始终开启"),
                                                InfinitySegment("off", "关闭"),
                                            ),
                                            selected = "auto",
                                            onSelect = {},
                                            fillWidth = true,
                                            compact = true,
                                        )
                                    }
                                }
                            }
                        }

                        // 4. 热词与说话人（严格等高双行标准入口，主副层级清晰）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("热词与说话人", style = InfinityTypography.labelMedium, color = scheme.primary, modifier = Modifier.padding(start = 4.dp))
                            Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerLow, border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f))) {
                                Column {
                                    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("热词库", style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = scheme.onSurface)
                                            Text("已启用 3 条 · 共 6 条", style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 16.dp))
                                    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("声纹库", style = InfinityTypography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = scheme.onSurface)
                                            Text("已建档 2 人", style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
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

// ---------------------------------------------------------------------------
// C4: 云端整理模型选择器（浅色桌面居中弹层 + 跟随快速模型首行 + 统一 3 行云端模型列表）
// ---------------------------------------------------------------------------
@Preview(name = "C4 Cloud Organize Model Picker Light", widthDp = 960, heightDp = 760, showBackground = true)
@Composable
fun C4_RecordingCloudModelPickerLightPreview() {
    CleanupProtoTheme(darkTheme = false) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(24.dp)
            Surface(
                shape = shape,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.75f)),
                modifier = Modifier.width(460.dp).shadow(16.dp, shape),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("云端整理模型", style = InfinityTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Close, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    // 搜索栏
                    Surface(shape = CircleShape, color = scheme.surfaceContainerHigh.copy(alpha = 0.8f), modifier = Modifier.fillMaxWidth().height(42.dp)) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Search, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Text("搜索模型名称或提供商", style = InfinityTypography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                    // 首行：跟随快速模型（默认项）+ 其余已配置云端模型（全部 5 行严格 64dp 等高且排印体例完全一致）
                    Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerLow, border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f))) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(scheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("跟随快速模型", style = InfinityTypography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 1)
                                    InfinityMetaLine(segments = listOf("当前", "Gemini 3.5 Flash"), style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant)
                                }
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 14.dp))
                            // 已自定义选中的独立云端模型（统一 64dp 等高与统一 InfinityMetaLine 副标题排印）
                            listOf(
                                Triple("DeepSeek V4.1", listOf("DeepSeek", "deepseek-v4.1"), true),
                                Triple("Gemini 3.5 Flash", listOf("Gemini", "gemini-3.5-flash"), false),
                                Triple("Claude Sonnet 4.6", listOf("Anthropic", "claude-sonnet-4-6"), false),
                                Triple("GLM-5 Turbo", listOf("智谱清言", "glm-5-turbo"), false),
                            ).forEachIndexed { idx, (name, segments, sel) ->
                                if (idx > 0) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = 14.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .background(if (sel) scheme.secondaryContainer.copy(alpha = 0.52f) else Color.Transparent)
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(if (sel) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Cloud, null, tint = if (sel) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(name, style = InfinityTypography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = if (sel) scheme.primary else scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        InfinityMetaLine(segments = segments, style = InfinityTypography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    if (sel) {
                                        Icon(Icons.Rounded.Check, null, tint = scheme.primary, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                    // 底部快捷跳转默认模型设置
                    Surface(shape = RoundedCornerShape(14.dp), color = scheme.surfaceContainerLow, border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f))) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("管理默认模型与提供商", style = InfinityTypography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
