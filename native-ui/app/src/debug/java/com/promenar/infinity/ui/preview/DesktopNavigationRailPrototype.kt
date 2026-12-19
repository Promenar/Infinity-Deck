package com.promenar.infinity.ui.preview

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * macOS 桌面端左侧导航轨方案 A 高保真原型（v1.0）：
 * - 上区（4 项业务工作区，统一图标 + 短字 RailItem）：对话 (⌘1) / 剧场 (⌘2) / 资料 (⌘3) / 录音 (⌘4)；
 * - 细分割线；
 * - 下区（3 项系统与状态控制，统一 34dp 紧凑方形图标）：同步（带在线绿点）/ 深浅主题 / 设置（⌘,，底部锚定）。
 * - 选中互斥规则：进入「设置 → 跨设备同步」时仅「同步」亮蓝；进入其他设置子页时仅「设置」亮蓝；无底部相邻双亮杂音。
 */

private enum class ProtoRailActiveState {
    CHAT,
    RECORDING,
    SETTINGS,
    SETTINGS_SYNC,
}

@Composable
private fun DesktopRailProtoTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
        content = content,
    )
}

@Preview(
    name = "Desktop NavRail Plan A · Dark (4 States)",
    widthDp = 1120,
    heightDp = 760,
    showBackground = true,
)
@Composable
fun DesktopNavRailPlanADarkPreview() {
    DesktopRailProtoTheme(dark = true) {
        DesktopNavRailPlanABoard(darkMode = true)
    }
}

@Preview(
    name = "Desktop NavRail Plan A · Light (3 States)",
    widthDp = 860,
    heightDp = 760,
    showBackground = true,
)
@Composable
fun DesktopNavRailPlanALightPreview() {
    DesktopRailProtoTheme(dark = false) {
        DesktopNavRailPlanALightBoard()
    }
}

@Composable
private fun DesktopNavRailPlanABoard(darkMode: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "macOS 桌面左侧导航轨 · 方案 A（深色）",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                Text(
                    text = "上区 4 项业务工作区（⌘1~⌘4）· 下区 3 项统一 34dp 系统图标（同步 / 主题 / 设置 ⌘,）",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ProtoWindowSlice(
                    caption = "1. 对话工作区（默认态）",
                    activeState = ProtoRailActiveState.CHAT,
                    darkMode = darkMode,
                    paneTitle = "对话",
                    paneSubtitle = "⌘1 · 常用主工作区",
                    modifier = Modifier.weight(1f),
                )
                ProtoWindowSlice(
                    caption = "2. 录音工作区（提升至上区 ⌘4）",
                    activeState = ProtoRailActiveState.RECORDING,
                    darkMode = darkMode,
                    paneTitle = "离线录音",
                    paneSubtitle = "⌘4 · 与对话/剧场/资料平级",
                    modifier = Modifier.weight(1f),
                )
                ProtoWindowSlice(
                    caption = "3. 设置页（底角 34dp 齿轮高亮）",
                    activeState = ProtoRailActiveState.SETTINGS,
                    darkMode = darkMode,
                    paneTitle = "设置 · 本地模型",
                    paneSubtitle = "⌘, · 悬停显示快捷键提示",
                    showSettingsTooltip = true,
                    modifier = Modifier.weight(1f),
                )
                ProtoWindowSlice(
                    caption = "4. 跨设备同步（单点亮蓝互斥）",
                    activeState = ProtoRailActiveState.SETTINGS_SYNC,
                    darkMode = darkMode,
                    paneTitle = "设置 · 跨设备同步",
                    paneSubtitle = "仅同步图标亮蓝，无双亮杂音",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DesktopNavRailPlanALightBoard() {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "macOS 桌面左侧导航轨 · 方案 A（浅色）",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                Text(
                    text = "验证浅色主题下分割线、34dp 系统按钮描边与选中高亮对比度",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ProtoWindowSlice(
                    caption = "1. 录音工作区（⌘4）",
                    activeState = ProtoRailActiveState.RECORDING,
                    darkMode = false,
                    paneTitle = "离线录音",
                    paneSubtitle = "上区全员图标 + 短字",
                    modifier = Modifier.weight(1f),
                )
                ProtoWindowSlice(
                    caption = "2. 设置页（⌘,）",
                    activeState = ProtoRailActiveState.SETTINGS,
                    darkMode = false,
                    paneTitle = "设置 · 本地模型",
                    paneSubtitle = "底部齿轮亮蓝 + 提示条",
                    showSettingsTooltip = true,
                    modifier = Modifier.weight(1f),
                )
                ProtoWindowSlice(
                    caption = "3. 跨设备同步",
                    activeState = ProtoRailActiveState.SETTINGS_SYNC,
                    darkMode = false,
                    paneTitle = "设置 · 跨设备同步",
                    paneSubtitle = "仅同步按钮亮蓝",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProtoWindowSlice(
    caption: String,
    activeState: ProtoRailActiveState,
    darkMode: Boolean,
    paneTitle: String,
    paneSubtitle: String,
    modifier: Modifier = Modifier,
    showSettingsTooltip: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val frameShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = caption,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(frameShape)
                .background(scheme.surface)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.72f), frameShape),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                ProtoDesktopRail(
                    activeState = activeState,
                    darkMode = darkMode,
                    modifier = Modifier
                        .width(76.dp)
                        .fillMaxHeight(),
                )
                VerticalDivider(
                    thickness = 1.dp,
                    color = scheme.outlineVariant.copy(alpha = 0.55f),
                )
                // 相邻工作区边缘上下文，帮助核对高度节奏与视觉留白
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(scheme.background)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = paneTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = paneSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (idx == 0) 56.dp else 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (idx == 0) {
                                        scheme.surfaceContainerHigh.copy(alpha = 0.72f)
                                    } else {
                                        scheme.surfaceContainerLow
                                    },
                                )
                                .border(
                                    1.dp,
                                    scheme.outlineVariant.copy(alpha = 0.45f),
                                    RoundedCornerShape(12.dp),
                                ),
                        )
                    }
                }
            }

            if (showSettingsTooltip) {
                ProtoSettingsTooltip(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 72.dp, bottom = 15.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoDesktopRail(
    activeState: ProtoRailActiveState,
    darkMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val railBg = scheme.surfaceContainerLowest

    Box(modifier = modifier.background(railBg)) {
        // macOS 窗口红黄绿控制点占位，还原真实顶部安全距（46dp）
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(11.dp).clip(CircleShape).background(scheme.error.copy(alpha = 0.85f)))
            Box(Modifier.size(11.dp).clip(CircleShape).background(domain.warning.copy(alpha = 0.88f)))
            Box(Modifier.size(11.dp).clip(CircleShape).background(domain.success.copy(alpha = 0.88f)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 46.dp, bottom = 14.dp, start = 8.dp, end = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProtoRailTabItem(
                icon = if (activeState == ProtoRailActiveState.CHAT) Icons.Rounded.ChatBubble else Icons.Rounded.ChatBubbleOutline,
                label = "对话",
                selected = activeState == ProtoRailActiveState.CHAT,
            )
            ProtoRailTabItem(
                icon = Icons.Rounded.TheaterComedy,
                label = "剧场",
                selected = false,
            )
            ProtoRailTabItem(
                icon = Icons.Rounded.Folder,
                label = "资料",
                selected = false,
            )
            ProtoRailTabItem(
                icon = if (activeState == ProtoRailActiveState.RECORDING) Icons.Rounded.Mic else Icons.Rounded.MicNone,
                label = "录音",
                selected = activeState == ProtoRailActiveState.RECORDING,
            )

            Spacer(Modifier.weight(1f))

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 6.dp),
                thickness = 1.dp,
                color = scheme.outlineVariant.copy(alpha = 0.55f),
            )

            // 下区 3 项统一 34dp 紧凑方形系统控制按钮：同步 / 深浅外观 / 设置
            ProtoSyncIconButton(
                active = activeState == ProtoRailActiveState.SETTINGS_SYNC,
                railSurfaceColor = railBg,
            )
            ProtoCompactIconButton(
                icon = if (darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                active = false,
            )
            ProtoCompactIconButton(
                icon = Icons.Rounded.Settings,
                active = activeState == ProtoRailActiveState.SETTINGS,
            )
        }
    }
}

@Composable
private fun ProtoRailTabItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val bg = if (selected) scheme.primary.copy(alpha = 0.16f) else Color.Transparent
    val border = if (selected) scheme.primary.copy(alpha = 0.42f) else Color.Transparent
    val tint = if (selected) scheme.primary else scheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ProtoSyncIconButton(
    active: Boolean,
    railSurfaceColor: Color,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val shape = RoundedCornerShape(10.dp)
    val bg = if (active) scheme.primary.copy(alpha = 0.18f) else scheme.surfaceContainerHigh
    val borderColor = if (active) scheme.primary.copy(alpha = 0.42f) else scheme.outlineVariant.copy(alpha = 0.75f)
    val tint = if (active) scheme.primary else scheme.onSurfaceVariant

    Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(shape)
                .background(bg)
                .border(1.dp, borderColor, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 2.dp, y = (-2).dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(railSurfaceColor)
                .padding(1.5.dp)
                .clip(CircleShape)
                .background(domain.success),
        )
    }
}

@Composable
private fun ProtoCompactIconButton(
    icon: ImageVector,
    active: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    val bg = if (active) scheme.primary.copy(alpha = 0.18f) else scheme.surfaceContainerHigh
    val borderColor = if (active) scheme.primary.copy(alpha = 0.42f) else scheme.outlineVariant.copy(alpha = 0.75f)
    val tint = if (active) scheme.primary else scheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
    }
}

@Composable
private fun ProtoSettingsTooltip(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.85f), shape)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "设置",
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = "⌘,",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}
