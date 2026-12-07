package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Work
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.onSelectionIndicator
import com.promenar.infinity.ui.theme.selectionIndicator

/**
 * 原型版本：resource-explorer-v1
 * 评审范围（遵循视觉宪法 v1.4 与方案 A「Finder 语义范式」）：
 * 1. 外屏单栏完整主流程（主页含最近访问与四组位置 / 目录视口含位置快切与多选底条 / 统一检视与双层路径卡）；
 * 2. OPPO Find N5 展开内屏（750dp）状态 B1：主导航轨 + Finder 完整边栏 + 统一文件视口（含 Linux ~ | / 合并体验）；
 * 3. OPPO Find N5 展开内屏（750dp）点选文件交互对比：B2（全空间 72dp 图标轨 + 列表 + 常驻右侧实时检视器）vs B2-Alt（常驻完整边栏 + 右侧原地检视页）；
 * 4. 浅色云白主题与 360dp / 1.3x 极端大字号压力验收；
 * 5. 跨空间树形目标选择器弹窗与删除会话「归档进知识库 vs 转为项目空间」二选一弹窗。
 */

private data class ProtoNavItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector,
    val badge: String? = null,
    val onlineDot: Boolean = false,
)

private data class ProtoFileItem(
    val name: String,
    val metaSegments: List<String>,
    val isDir: Boolean,
    val selected: Boolean = false,
    val checked: Boolean = false,
)

private val ProtoLocalSpaces = listOf(
    ProtoNavItem("kb", "知识库", "自动备份 · AI 检索", Icons.Rounded.LocalLibrary, "24"),
    ProtoNavItem("project", "项目空间", "应用项目与保留目录", Icons.Rounded.Work, "5"),
    ProtoNavItem("session", "会话空间", "全部 /home/session", Icons.Rounded.Forum, "6"),
    ProtoNavItem("phone", "本机存储", "手机共享目录 · 卸载不丢", Icons.Rounded.Smartphone, "3"),
)

private val ProtoEnvSpaces = listOf(
    ProtoNavItem("linux", "Linux", "Alpine 容器 · ~ | /", Icons.Rounded.Terminal, "~|/"),
    ProtoNavItem("skills", "技能库", "核心备份 · /mnt/skills", Icons.Rounded.Extension, "4"),
    ProtoNavItem("remote", "远程主机", "prod-ubuntu · SFTP", Icons.Rounded.Cloud, "在线", onlineDot = true),
)

private val ProtoSmartViews = listOf(
    ProtoNavItem("ask", "问资料", null, Icons.Rounded.AutoAwesome),
    ProtoNavItem("memory", "记忆", null, Icons.Rounded.Psychology, "38"),
    ProtoNavItem("graph", "图谱", null, Icons.Rounded.Hub, "142"),
    ProtoNavItem("collections", "合集", null, Icons.Rounded.CollectionsBookmark, "4"),
)

private val ProtoProjectFiles = listOf(
    ProtoFileItem("保留会话 20261207-1620", listOf("保留成果", "8 项", "1 小时前"), isDir = true, checked = true),
    ProtoFileItem("python-data-pipeline", listOf("应用项目", "main", "14 项"), isDir = true),
    ProtoFileItem("README.md", listOf("Markdown", "3.2 KB", "可页内编辑"), isDir = false, selected = true, checked = true),
    ProtoFileItem("summary-report.csv", listOf("表格", "48 KB", "今天 16:22"), isDir = false),
)

private val ProtoLinuxFiles = listOf(
    ProtoFileItem(".profile", listOf("Shell 配置", "412 B", "可页内编辑"), isDir = false),
    ProtoFileItem("scripts", listOf("目录", "4 个脚本", "今天"), isDir = true),
    ProtoFileItem("apk-mirrors.sh", listOf("脚本", "1.8 KB", "昨天"), isDir = false),
    ProtoFileItem("workspace-notes.md", listOf("Markdown", "6.4 KB", "12-06"), isDir = false),
)

@Composable
private fun ExplorerProtoTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        ),
    ) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

@Composable
private fun DeviceShellCard(
    caption: String,
    width: Dp,
    modifier: Modifier = Modifier,
    dark: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.width(width).fillMaxHeight()) {
        ExplorerProtoTheme(dark = dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(InfinityShapeTokens.Large)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f), InfinityShapeTokens.Large)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun ProtoStatusChip(
    text: String,
    accent: Boolean = false,
    positive: Boolean = false,
    warning: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val fg = when {
        positive -> domain.success
        warning -> domain.warning
        accent -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    val bg = when {
        positive -> domain.success.copy(alpha = 0.12f)
        warning -> domain.warning.copy(alpha = 0.12f)
        accent -> scheme.primary.copy(alpha = 0.12f)
        else -> scheme.surfaceContainerHigh
    }
    val stroke = when {
        positive -> domain.success.copy(alpha = 0.28f)
        warning -> domain.warning.copy(alpha = 0.28f)
        accent -> scheme.primary.copy(alpha = 0.28f)
        else -> scheme.outlineVariant.copy(alpha = 0.55f)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(0.75.dp, stroke, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoSidebarRow(
    item: ProtoNavItem,
    selected: Boolean,
    showChevron: Boolean,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val rowBg = if (selected) scheme.selectionIndicator(scheme.surface) else Color.Transparent
    val iconTint = if (selected) scheme.onSelectionIndicator else scheme.onSurfaceVariant
    val titleColor = if (selected) scheme.onSelectionIndicator else scheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .heightIn(min = if (compact) 40.dp else 44.dp)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
            if (item.onlineDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(domain.signalOn),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = titleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.subtitle.isNullOrBlank()) {
                InfinityScrollingLine {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) scheme.onSelectionIndicator.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (!item.badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(scheme.surfaceContainerHighest)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = item.badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ProtoFinderSidebar(
    selectedId: String,
    isOuterHome: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(if (isOuterHome) scheme.background else scheme.surfaceContainerLowest)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // Header + Add Location
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "资源",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            InfinityButton(
                text = "添加位置",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Add,
            )
        }

        // Global Search Bar
        InfinitySearchBar(
            value = "",
            onValueChange = {},
            placeholder = "搜索全部文件或问资料…",
            borderless = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // Outer Home: Recent Quick Cards
        if (isOuterHome) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "最近访问",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "待索引 1",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtoQuickRecentCard(
                        icon = Icons.Rounded.Folder,
                        title = "保留会话 1620",
                        subtitle = "项目空间 · 8 项",
                        modifier = Modifier.weight(1f),
                    )
                    ProtoQuickRecentCard(
                        icon = Icons.Rounded.LocalLibrary,
                        title = "视觉宪法-v1.4",
                        subtitle = "知识库 · 已索引",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Group 1: Quick Access / Pins
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ProtoGroupLabel(if (isOuterHome) "已固定" else "快速访问")
            InfinitySettingsGroup(bottomSpacing = 0.dp) {
                if (!isOuterHome) {
                    ProtoSidebarRow(
                        item = ProtoNavItem("home", "主页", "最近打开与待处理", Icons.Rounded.Home),
                        selected = selectedId == "home",
                        showChevron = false,
                        compact = true,
                    )
                    InfinityGroupDivider()
                }
                ProtoSidebarRow(
                    item = ProtoNavItem("pin_nexara", "Nexara 主仓", "本机存储 · main", Icons.Rounded.PushPin, "Git"),
                    selected = selectedId == "pin_nexara",
                    showChevron = isOuterHome,
                    compact = !isOuterHome,
                )
            }
        }

        // Group 2: Local Spaces
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ProtoGroupLabel("本地空间")
            InfinitySettingsGroup(bottomSpacing = 0.dp) {
                ProtoLocalSpaces.forEachIndexed { idx, item ->
                    if (idx > 0) InfinityGroupDivider()
                    ProtoSidebarRow(
                        item = item,
                        selected = selectedId == item.id,
                        showChevron = isOuterHome,
                        compact = !isOuterHome,
                    )
                }
            }
        }

        // Group 3: Environment & Remote
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ProtoGroupLabel("环境与远程")
            InfinitySettingsGroup(bottomSpacing = 0.dp) {
                ProtoEnvSpaces.forEachIndexed { idx, item ->
                    if (idx > 0) InfinityGroupDivider()
                    ProtoSidebarRow(
                        item = item,
                        selected = selectedId == item.id,
                        showChevron = isOuterHome,
                        compact = !isOuterHome,
                    )
                }
            }
        }

        // Group 4: Smart Views (2x2 compact grid pills)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ProtoGroupLabel("智能视图")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProtoSmartTile(ProtoSmartViews[0], Modifier.weight(1f))
                ProtoSmartTile(ProtoSmartViews[1], Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProtoSmartTile(ProtoSmartViews[2], Modifier.weight(1f))
                ProtoSmartTile(ProtoSmartViews[3], Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProtoGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun ProtoQuickRecentCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoSmartTile(item: ProtoNavItem, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(item.icon, contentDescription = item.title, tint = scheme.primary, modifier = Modifier.size(16.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!item.badge.isNullOrBlank()) {
                Text(
                    text = item.badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ProtoBottomDock() {
    val scheme = MaterialTheme.colorScheme
    HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.6f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerLowest)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            Triple("对话", Icons.Rounded.ChatBubble, false),
            Triple("剧场", Icons.Rounded.TheaterComedy, false),
            Triple("资源", Icons.Rounded.Folder, true),
            Triple("设置", Icons.Rounded.Settings, false),
        ).forEach { (label, icon, active) ->
            val pillBg = if (active) scheme.selectionIndicator(scheme.surfaceContainerLowest) else Color.Transparent
            val fg = if (active) scheme.onSelectionIndicator else scheme.onSurfaceVariant
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .padding(horizontal = if (active) 16.dp else 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ProtoNavigationRail() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(68.dp)
            .fillMaxHeight()
            .background(scheme.surfaceContainerLowest)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(
            Triple("对话", Icons.Rounded.ChatBubble, false),
            Triple("剧场", Icons.Rounded.TheaterComedy, false),
            Triple("资源", Icons.Rounded.Folder, true),
            Triple("设置", Icons.Rounded.Settings, false),
        ).forEach { (label, icon, active) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 32.dp)
                        .clip(CircleShape)
                        .background(if (active) scheme.selectionIndicator(scheme.surfaceContainerLowest) else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (active) scheme.onSelectionIndicator else scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 展开检视态下的全空间 72dp 图标轨（修复现网丢掉本地与远程位置的缺陷）。 */
@Composable
private fun ProtoFullSpaceStrip(selectedId: String) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val items = listOf(
        Triple("home", "主页", Icons.Rounded.Home),
        Triple("kb", "知识库", Icons.Rounded.LocalLibrary),
        Triple("project", "项目空间", Icons.Rounded.Work),
        Triple("session", "会话空间", Icons.Rounded.Forum),
        Triple("phone", "本机存储", Icons.Rounded.Smartphone),
        Triple("linux", "Linux", Icons.Rounded.Terminal),
        Triple("skills", "技能库", Icons.Rounded.Extension),
        Triple("remote", "远程主机", Icons.Rounded.Cloud),
    )
    Column(
        modifier = Modifier
            .width(68.dp)
            .fillMaxHeight()
            .background(scheme.surfaceContainerLowest)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        InfinityIconButton(
            icon = Icons.Rounded.Menu,
            contentDescription = "还原完整边栏",
            onClick = {},
            variant = InfinityIconButtonVariant.Surface,
            size = InfinityIconButtonSize.Standard,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
            thickness = 0.5.dp,
            color = scheme.outlineVariant.copy(alpha = 0.6f),
        )
        items.forEach { (id, title, icon) ->
            val selected = id == selectedId
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) scheme.selectionIndicator(scheme.surfaceContainerLowest) else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Box {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (selected) scheme.onSelectionIndicator else scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    if (id == "remote") {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(domain.signalOn),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoFileViewport(
    locationTitle: String,
    breadcrumbs: List<String>,
    statusChips: List<Triple<String, Boolean, Boolean>>, // label, positive, warning
    files: List<ProtoFileItem>,
    isOuter: Boolean,
    showQuickSwitcher: Boolean = false,
    showLinuxRootToggle: Boolean = false,
    showExpandLeading: Boolean = false,
    multiSelectMode: Boolean = false,
    highlightSelected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxHeight().background(scheme.background)) {
        // Unified Explorer Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainerLowest)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isOuter) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = {},
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Compact,
                )
                InfinityButton(
                    text = locationTitle,
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    trailingIcon = Icons.Rounded.KeyboardArrowDown,
                )
                Spacer(Modifier.weight(1f))
            } else {
                if (showExpandLeading) {
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.MenuOpen,
                        contentDescription = "展开右侧实时检视器",
                        onClick = {},
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                    )
                }
                InfinityScrollingLine(alignEnd = true, modifier = Modifier.weight(1f)) {
                    breadcrumbs.forEachIndexed { idx, crumb ->
                        if (idx > 0) {
                            Text(
                                text = " / ",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Text(
                            text = crumb,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (idx == breadcrumbs.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (idx == breadcrumbs.lastIndex) scheme.onSurface else scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (showLinuxRootToggle) {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment("home", "~"),
                        InfinitySegment("root", "/"),
                    ),
                    selected = "home",
                    onSelect = {},
                    compact = true,
                )
            }
            InfinityIconButton(
                icon = Icons.Rounded.Search,
                contentDescription = "当前搜索",
                onClick = {},
                variant = InfinityIconButtonVariant.Surface,
                size = InfinityIconButtonSize.Compact,
            )
            InfinityIconButton(
                icon = Icons.Rounded.GridView,
                contentDescription = "切换视图",
                onClick = {},
                variant = InfinityIconButtonVariant.Surface,
                size = InfinityIconButtonSize.Compact,
            )
            InfinityIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "新建或导入",
                onClick = {},
                variant = InfinityIconButtonVariant.Primary,
                size = InfinityIconButtonSize.Compact,
            )
        }

        // Outer Quick Space Switcher Drawer Strip
        if (showQuickSwitcher) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "跨空间快切（无需退回主页）",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
                InfinityTagScrollRow(spacing = 6.dp) {
                    listOf("知识库", "项目空间", "会话空间", "本机存储", "Linux", "技能库", "远程主机").forEach { name ->
                        ProtoStatusChip(text = name, accent = name == locationTitle)
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.6f))
        }

        // Single-line Transparent Space Truth Strip (T2)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainerLowest.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            InfinityTagScrollRow(spacing = 6.dp) {
                statusChips.forEach { (label, pos, warn) ->
                    ProtoStatusChip(text = label, positive = pos, warning = warn)
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.5f))

        // File List
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            files.forEach { file ->
                val active = (highlightSelected && file.selected) || (multiSelectMode && file.checked)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) scheme.selectionIndicator(scheme.surfaceContainer) else scheme.surfaceContainer,
                    border = BorderStroke(
                        width = if (active) 1.dp else 0.5.dp,
                        color = if (active) scheme.primary.copy(alpha = 0.65f) else scheme.outlineVariant.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (multiSelectMode) {
                            Icon(
                                imageVector = if (file.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (file.checked) scheme.primary else scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (file.isDir) Icons.Rounded.Folder else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = if (file.isDir) scheme.primary else scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            InfinityMetaLine(
                                segments = file.metaSegments,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        if (!multiSelectMode) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }

        // Multi-Select Unified Action Bar
        if (multiSelectMode) {
            HorizontalDivider(thickness = 0.75.dp, color = scheme.primary.copy(alpha = 0.45f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = "已选 2 项 · 统一跨空间操作",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.primary,
                    maxLines = 1,
                )
                InfinityTagScrollRow(spacing = 6.dp) {
                    InfinityButton("复制/移动", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.DriveFileMove)
                    InfinityButton("归档知识库", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.LocalLibrary)
                    InfinityButton("发到会话", {}, variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact, icon = Icons.AutoMirrored.Rounded.Send)
                    InfinityIconButton(Icons.Rounded.Delete, "删除", {}, variant = InfinityIconButtonVariant.DestructiveSurface, size = InfinityIconButtonSize.Compact)
                }
            }
        }
    }
}

@Composable
private fun ProtoInspectorPane(
    showBackButton: Boolean,
    showExpandToggle: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(scheme.surfaceContainerLowest),
    ) {
        // Inspector Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showBackButton) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回列表",
                    onClick = {},
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Compact,
                )
            }
            Icon(Icons.Rounded.Description, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = "README.md",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "编辑",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Edit,
            )
            if (showExpandToggle) {
                InfinityIconButton(
                    icon = Icons.AutoMirrored.Rounded.MenuOpen,
                    contentDescription = "双栏检视",
                    onClick = {},
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Compact,
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.6f))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Live Preview / Editor Block
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = scheme.background,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("实时预览 · 全可写空间支持页内编辑", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                        Text("UTF-8 · 3.2 KB", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant, maxLines = 1)
                    }
                    Text(
                        text = "# 保留会话成果\n已按统一资源管理器规范纳管。\n支持直接页内编辑、归档进知识库或一键绑定新会话。",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                        color = scheme.onSurface,
                    )
                }
            }

            // Dual-Layer Path Truth Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("双层路径与生命周期", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface, maxLines = 1)
                        InfinityButton("复制路径", {}, variant = InfinityButtonVariant.Outline, size = InfinityButtonSize.Compact, icon = Icons.Rounded.ContentCopy)
                    }
                    ProtoPathRow("逻辑地址", "infinity://project/session-1620/README.md", accent = true)
                    ProtoPathRow("执行路径", "/workspace/README.md（Linux）")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProtoStatusChip("不入应用备份", warning = true)
                        ProtoStatusChip("未建 AI 索引")
                    }
                }
            }
        }

        // Unified Action Matrix
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.6f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainerLow)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityButton("复制 / 移动", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.DriveFileMove, modifier = Modifier.weight(1f))
                InfinityButton("归档知识库", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.LocalLibrary, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityButton("发到会话", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.AutoMirrored.Rounded.Send, modifier = Modifier.weight(1f))
                InfinityButton("固定侧栏", {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, icon = Icons.Rounded.PushPin, modifier = Modifier.weight(1f))
            }
            InfinityButton(
                text = "以此目录新建对话",
                onClick = {},
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Standard,
                icon = Icons.Rounded.Forum,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ProtoPathRow(label: String, value: String, accent: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
        InfinityScrollingLine(alignEnd = true) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
                color = if (accent) scheme.primary else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

// =============================================================================
// PREVIEW 01: OUTER SCREEN FULL FLOW (380dp x 3 FRAMES)
// =============================================================================
@Preview(name = "01 外屏单栏三步主流程（380dp · 深色）", widthDp = 1220, heightDp = 860, locale = "zh-rCN")
@Composable
fun ResourceExplorerProto_01_OuterFlowDark() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101318))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DeviceShellCard(caption = "外屏 1/3 · 资源主页（含最近访问与方案 A 四组）", width = 384.dp) {
            Column(Modifier.fillMaxSize()) {
                ProtoFinderSidebar(selectedId = "", isOuterHome = true, modifier = Modifier.weight(1f))
                ProtoBottomDock()
            }
        }
        DeviceShellCard(caption = "外屏 2/3 · 目录视口（顶栏位置快切 + 多选底条）", width = 384.dp) {
            ProtoFileViewport(
                locationTitle = "项目空间",
                breadcrumbs = listOf("项目空间"),
                statusChips = listOf(
                    Triple("应用内目录", false, false),
                    Triple("不入应用备份", false, true),
                    Triple("未建索引", false, false),
                    Triple("可直连对话", true, false),
                ),
                files = ProtoProjectFiles,
                isOuter = true,
                showQuickSwitcher = true,
                multiSelectMode = true,
            )
        }
        DeviceShellCard(caption = "外屏 3/3 · 统一检视器（双层路径 + 全盘动作栏）", width = 384.dp) {
            ProtoInspectorPane(showBackButton = true)
        }
    }
}

// =============================================================================
// PREVIEW 02: FIND N5 UNFOLDED INNER SCREEN B1 (750dp DEFAULT SPLIT + LINUX)
// =============================================================================
@Preview(name = "02 Find N5 展开内屏 · 常规态 B1（含 Linux ~ | / 原地合并）", widthDp = 782, heightDp = 858, locale = "zh-rCN")
@Composable
fun ResourceExplorerProto_02_InnerDefaultAndLinuxDark() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101318))
            .padding(16.dp),
    ) {
        DeviceShellCard(caption = "Find N5 展开内屏（750dp）· 状态 B1：主导航轨 + Finder 完整边栏 + Linux 原地 ~ | / 统一视口", width = 750.dp) {
            Row(Modifier.fillMaxSize()) {
                ProtoNavigationRail()
                VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ProtoFinderSidebar(selectedId = "linux", isOuterHome = false, modifier = Modifier.width(264.dp))
                VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ProtoFileViewport(
                    locationTitle = "Linux",
                    breadcrumbs = listOf("Linux", "~ (/root)"),
                    statusChips = listOf(
                        Triple("Alpine 容器", false, false),
                        Triple("不入应用备份", false, true),
                        Triple("原 Linux 独立浏览器已合入", true, false),
                    ),
                    files = ProtoLinuxFiles,
                    isOuter = false,
                    showLinuxRootToggle = true,
                    showExpandLeading = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// =============================================================================
// PREVIEW 03: FIND N5 INNER SCREEN A2 COMPARISON (B2 vs B2-ALT SIDE BY SIDE!)
// =============================================================================
@Preview(name = "03 展开内屏点选文件对照：B2（自动收边栏双栏检视）vs B2-Alt（常驻边栏原地预览）", widthDp = 1552, heightDp = 860, locale = "zh-rCN")
@Composable
fun ResourceExplorerProto_03_InnerInspectComparisonDark() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101318))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Left: B2 (Recommended — Auto-expand Dual Inspector with Full-Space Strip)
        DeviceShellCard(caption = "方案 B2（推荐）· 点文件自动展开：72dp 全空间图标轨 + 文件列表 + 常驻右侧检视器", width = 750.dp) {
            Row(Modifier.fillMaxSize()) {
                ProtoFullSpaceStrip(selectedId = "project")
                VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ProtoFileViewport(
                    locationTitle = "项目空间",
                    breadcrumbs = listOf("项目空间", "保留会话 1620"),
                    statusChips = listOf(
                        Triple("不入应用备份", false, true),
                        Triple("可直连对话", true, false),
                    ),
                    files = ProtoProjectFiles,
                    isOuter = false,
                    highlightSelected = true,
                    modifier = Modifier.width(300.dp),
                )
                VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ProtoInspectorPane(showBackButton = false, modifier = Modifier.weight(1f))
            }
        }

        // Right: B2-Alt (Keep full sidebar, inline preview on right column)
        DeviceShellCard(caption = "方案 B2-Alt（备选）· 保持完整边栏，右列原地切进检视页（切文件需点返回或手动展开）", width = 750.dp) {
            Row(Modifier.fillMaxSize()) {
                ProtoNavigationRail()
                VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ProtoFinderSidebar(selectedId = "project", isOuterHome = false, modifier = Modifier.width(264.dp))
                VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ProtoInspectorPane(showBackButton = true, showExpandToggle = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

// =============================================================================
// PREVIEW 04: LIGHT THEME & 360dp / 1.3x FONT SCALE STRESS CHECK
// =============================================================================
@Preview(name = "04 浅色云白主题与 360dp 1.3x 大字号压力验收", widthDp = 824, heightDp = 860, locale = "zh-rCN")
@Composable
fun ResourceExplorerProto_04_LightAndNarrowStress() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1F28))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DeviceShellCard(caption = "浅色云白主题 · 外屏资源主页", width = 416.dp, dark = false) {
            Column(Modifier.fillMaxSize()) {
                ProtoFinderSidebar(selectedId = "", isOuterHome = true, modifier = Modifier.weight(1f))
                ProtoBottomDock()
            }
        }

        Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                DeviceShellCard(caption = "360dp · 1.3x 极端大字号压力验收", width = 360.dp, dark = true) {
                    ProtoFileViewport(
                        locationTitle = "项目空间",
                        breadcrumbs = listOf("项目空间", "保留会话 20261207-1620"),
                        statusChips = listOf(
                            Triple("应用内目录", false, false),
                            Triple("不入应用备份", false, true),
                            Triple("可直连对话", true, false),
                        ),
                        files = ProtoProjectFiles,
                        isOuter = true,
                        multiSelectMode = true,
                    )
                }
            }
        }
    }
}

// =============================================================================
// PREVIEW 05: CROSS-SPACE PICKER & SESSION-DELETE TWO-CHOICE RETENTION
// =============================================================================
@Preview(name = "05 跨空间分区目标选择器与删除会话二选一保留弹窗", widthDp = 840, heightDp = 640, locale = "zh-rCN")
@Composable
fun ResourceExplorerProto_05_DialogsDark() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101318))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left: Grouped Cross-Space Target Picker
        DeviceShellCard(caption = "统一跨空间目标选择器（取代平铺横向条）", width = 396.dp) {
            val scheme = MaterialTheme.colorScheme
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("复制到目标位置", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface, maxLines = 1)
                        Text("保留会话 20261207-1620（整目录 · 8 项）", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    InfinityIconButton(Icons.Rounded.CreateNewFolder, "新建目录", {}, variant = InfinityIconButtonVariant.Surface, size = InfinityIconButtonSize.Compact)
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    ProtoGroupLabel("本地空间")
                    InfinitySettingsGroup(bottomSpacing = 4.dp) {
                        ProtoSidebarRow(ProtoNavItem("kb", "知识库", "自动备份并立即建 AI 索引", Icons.Rounded.LocalLibrary, "推荐"), selected = true, showChevron = false)
                        InfinityGroupDivider()
                        ProtoSidebarRow(ProtoNavItem("p", "项目空间 / python-data-pipeline", "应用内项目", Icons.Rounded.Work), selected = false, showChevron = true)
                        InfinityGroupDivider()
                        ProtoSidebarRow(ProtoNavItem("ph", "本机存储 / Download", "手机存储 · 卸载不丢", Icons.Rounded.Smartphone), selected = false, showChevron = true)
                    }
                    ProtoGroupLabel("环境与远程")
                    InfinitySettingsGroup(bottomSpacing = 0.dp) {
                        ProtoSidebarRow(ProtoNavItem("l", "Linux / ~ (/root)", "容器家目录", Icons.Rounded.Terminal), selected = false, showChevron = true)
                        InfinityGroupDivider()
                        ProtoSidebarRow(ProtoNavItem("r", "远程主机 / prod-ubuntu", "经传输队列上传并校验", Icons.Rounded.Cloud, "在线", onlineDot = true), selected = false, showChevron = true)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfinityButton("取消", {}, variant = InfinityButtonVariant.Surface, modifier = Modifier.weight(1f))
                    InfinityButton("复制到知识库", {}, variant = InfinityButtonVariant.Primary, modifier = Modifier.weight(1.3f))
                }
            }
        }

        // Right: Session Delete Two-Choice Retention Dialog
        DeviceShellCard(caption = "删除会话保留文件 · 明确二选一归宿", width = 396.dp) {
            val scheme = MaterialTheme.colorScheme
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("删除前如何处理本会话的 5 个文件？", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface)
                    Text("对话记录将被删除，你可以选择文件的后续去向：", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    ProtoRetentionOptionCard(
                        icon = Icons.Rounded.LocalLibrary,
                        title = "归档进知识库",
                        description = "长期沉淀为资料文档，所有会话的智能体随时可语义检索。",
                        chips = listOf(Triple("自动备份", true, false), Triple("AI 全域可搜", true, false)),
                        selected = true,
                    )
                    ProtoRetentionOptionCard(
                        icon = Icons.Rounded.Work,
                        title = "转为项目空间",
                        description = "保留为独立项目目录，可随时开启新对话或附加挂载。",
                        chips = listOf(Triple("可直连新对话", true, false), Triple("不入应用备份", false, true)),
                        selected = false,
                    )
                    ProtoRetentionOptionCard(
                        icon = Icons.Rounded.Delete,
                        title = "一并删除文件",
                        description = "不保留私有文件副本，立即释放存储空间。",
                        chips = emptyList(),
                        selected = false,
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfinityButton("取消", {}, variant = InfinityButtonVariant.Surface, modifier = Modifier.weight(1f))
                    InfinityButton("归档并删除会话", {}, variant = InfinityButtonVariant.Primary, modifier = Modifier.weight(1.4f))
                }
            }
        }
    }
}

@Composable
private fun ProtoRetentionOptionCard(
    icon: ImageVector,
    title: String,
    description: String,
    chips: List<Triple<String, Boolean, Boolean>>,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.selectionIndicator(scheme.surfaceContainer) else scheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 1.dp else 0.5.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = if (selected) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
                if (selected) {
                    Box(
                        modifier = Modifier.size(20.dp).clip(CircleShape).background(scheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "已选中", tint = scheme.onPrimary, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            if (chips.isNotEmpty()) {
                InfinityTagScrollRow(spacing = 6.dp) {
                    chips.forEach { (label, pos, warn) -> ProtoStatusChip(text = label, positive = pos, warning = warn) }
                }
            }
        }
    }
}
