package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

private data class DropdownPreviewOption(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
    val dividerBefore: Boolean = false,
)

/**
 * 复用 `InfinityDropdownMenu` 静态外观壳体（14dp 外圆角 = 6dp 内衬 + 8dp 菜单项同心圆角、0.5dp 描边），
 * 供无 Popup 宿主的 Compose Preview 准确呈现菜单紧贴行尾触发按钮展开的真实位置。
 */
@Composable
private fun StaticInfinityDropdownMenuPreview(
    options: List<DropdownPreviewOption>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val container = if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest
    val edge = scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.10f)
    Surface(
        modifier = modifier.widthIn(min = 196.dp, max = 260.dp),
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.5.dp, edge),
        shadowElevation = if (dark) 10.dp else 6.dp,
    ) {
        Column(
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .widthIn(min = 196.dp, max = 260.dp)
                .padding(6.dp),
        ) {
            options.forEach { opt ->
                if (opt.dividerBefore) {
                    InfinityMenuDivider()
                }
                InfinityMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = opt.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    text = { Text(opt.label, maxLines = 1, softWrap = false) },
                    selected = opt.selected,
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun DropdownTriggerValue(label: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LocalIdleUnloadCardWithAttachedDropdown(
    selectedValueLabel: String,
    selectedSubtitle: String,
    backendDescription: String,
    options: List<DropdownPreviewOption>,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // 无任何冗余灰字脚注；直接使用分组卡片底边与贴合其下缘的下拉选单（真实运行时仅隔 4dp）。
        BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
            SettingsToggle(
                title = "本地推理",
                description = backendDescription,
                icon = Icons.Rounded.Memory,
                checked = true,
                onCheckedChange = {},
            )
            HorizontalDivider()
            SettingsToggle(
                title = "启动时自动加载模型",
                description = "仅在手动加载或按需使用时载入",
                icon = Icons.Rounded.RestartAlt,
                checked = false,
                enabled = true,
                descriptionMaxLines = 1,
                onCheckedChange = {},
            )
            HorizontalDivider()
            InfinitySettingsItem(
                icon = Icons.Rounded.TimerOff,
                title = "空闲自动卸载",
                subtitle = selectedSubtitle,
                enabled = true,
                onClick = {},
                modifier = Modifier.infinityMenuHost(active = true),
                trailingContent = { DropdownTriggerValue(selectedValueLabel) },
            )
        }
        // 紧贴「空闲自动卸载」行尾触发按钮下方（卡片内距 16dp，菜单顶缘贴在触发字样下方 4dp 处）。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp)
                .offset(y = (-10).dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            StaticInfinityDropdownMenuPreview(options = options)
        }
    }
}

private fun idleOptions(selectedMinutes: Int, desktopRecommended: Boolean): List<DropdownPreviewOption> = listOf(
    DropdownPreviewOption(
        label = if (!desktopRecommended) "5 分钟（推荐）" else "5 分钟",
        icon = Icons.Rounded.Schedule,
        selected = selectedMinutes == 5,
    ),
    DropdownPreviewOption(
        label = if (desktopRecommended) "15 分钟（推荐）" else "15 分钟",
        icon = Icons.Rounded.Schedule,
        selected = selectedMinutes == 15,
    ),
    DropdownPreviewOption("30 分钟", Icons.Rounded.Schedule, selected = selectedMinutes == 30),
    DropdownPreviewOption("1 小时", Icons.Rounded.Schedule, selected = selectedMinutes == 60),
    DropdownPreviewOption("常驻（不卸载）", Icons.Rounded.AllInclusive, selected = selectedMinutes == 0, dividerBefore = true),
)

@Preview(
    name = "桌面端 · 空闲自动卸载紧贴下拉（深色）",
    widthDp = 1040,
    heightDp = 540,
    showBackground = true,
)
@Composable
fun LocalIdleUnloadDesktopDarkPreview() {
    InfinityTheme(
        darkTheme = true,
        preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK),
    ) {
        CompositionLocalProvider(LocalPlatformCapabilities provides PlatformCapabilities(isDesktop = true)) {
            val scheme = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background)
                    .padding(horizontal = 32.dp, vertical = 24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = InfinitySpacing.SettingsMaxWidth)
                        .fillMaxWidth(),
                ) {
                    Text(
                        text = "本地模型",
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(bottom = 18.dp),
                    )
                    LocalIdleUnloadCardWithAttachedDropdown(
                        selectedValueLabel = "15 分钟",
                        selectedSubtitle = "无活动超时释放显存与内存",
                        backendDescription = "Apple Silicon Metal GPU（Apple M5 Max，48 GB 统一内存）",
                        options = idleOptions(selectedMinutes = 15, desktopRecommended = true),
                    )
                }
            }
        }
    }
}

@Preview(
    name = "移动端 · 空闲自动卸载紧贴下拉（深色）",
    widthDp = 412,
    heightDp = 560,
    showBackground = true,
)
@Composable
fun LocalIdleUnloadMobileDarkPreview() {
    InfinityTheme(
        darkTheme = true,
        preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK),
    ) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "本地模型",
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            LocalIdleUnloadCardWithAttachedDropdown(
                selectedValueLabel = "5 分钟",
                selectedSubtitle = "无活动超时释放显存与内存",
                backendDescription = "CPU 端侧推理（NEON 加速）",
                options = idleOptions(selectedMinutes = 5, desktopRecommended = false),
            )
        }
    }
}

@Preview(
    name = "移动端 · 空闲自动卸载紧贴下拉（浅色）",
    widthDp = 412,
    heightDp = 560,
    showBackground = true,
)
@Composable
fun LocalIdleUnloadMobileLightPreview() {
    InfinityTheme(
        darkTheme = false,
        preferences = InfinityThemePreferences(mode = InfinityThemeMode.LIGHT),
    ) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "本地模型",
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            LocalIdleUnloadCardWithAttachedDropdown(
                selectedValueLabel = "常驻",
                selectedSubtitle = "仅手动卸载或退出时释放",
                backendDescription = "CPU 端侧推理（NEON 加速）",
                options = idleOptions(selectedMinutes = 0, desktopRecommended = false),
            )
        }
    }
}

@Preview(
    name = "全站降级范式 · 闭合枚举紧贴下拉（深色）",
    widthDp = 1040,
    heightDp = 520,
    showBackground = true,
)
@Composable
fun DropdownDowngradePatternDesktopDarkPreview() {
    InfinityTheme(
        darkTheme = true,
        preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK),
    ) {
        CompositionLocalProvider(LocalPlatformCapabilities provides PlatformCapabilities(isDesktop = true)) {
            val scheme = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background)
                    .padding(horizontal = 32.dp, vertical = 24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = InfinitySpacing.SettingsMaxWidth)
                        .fillMaxWidth(),
                ) {
                    Text(
                        text = "全站闭合单选统一范式",
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(bottom = 18.dp),
                    )
                    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Language,
                            title = "语言",
                            onClick = {},
                            trailingContent = { DropdownTriggerValue("中文") },
                        )
                        HorizontalDivider()
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Contrast,
                            title = "主题模式",
                            onClick = {},
                            modifier = Modifier.infinityMenuHost(active = true),
                            trailingContent = { DropdownTriggerValue("深色") },
                        )
                        HorizontalDivider()
                        InfinitySettingsItem(
                            icon = Icons.Rounded.TravelExplore,
                            title = "搜索深度",
                            onClick = {},
                            trailingContent = { DropdownTriggerValue("标准") },
                        )
                        HorizontalDivider()
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Hub,
                            title = "接口协议",
                            onClick = {},
                            trailingContent = { DropdownTriggerValue("OpenAI 兼容") },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp)
                            .offset(y = (-96).dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        StaticInfinityDropdownMenuPreview(
                            options = listOf(
                                DropdownPreviewOption("跟随系统", Icons.Rounded.BrightnessAuto),
                                DropdownPreviewOption("浅色", Icons.Rounded.LightMode),
                                DropdownPreviewOption("深色", Icons.Rounded.DarkMode, selected = true),
                            ),
                        )
                    }
                }
            }
        }
    }
}
