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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/**
 * macOS Apple Silicon Metal 端侧推理高保真桌面原型（v1.0）：
 * 1. 设置双栏 → 本地模型（深色 48GB M5 Max 态 + 浅色 16GB 内存适配提示态）：
 *    - 本地推理引擎：Apple Silicon Metal GPU + 统一内存规格、启动自动加载；
 *    - 本机模型：单文件与多分片 GGUF 导入、Metal 槽位状态、右侧开关开放至对话与剧场、点击进统一编辑页；
 *    - 推荐下载：热更新签名目录 + 桌面高阶三档（Qwen3.5-9B / Gemma-4-26B-A4B / Qwen3.6-35B-A3B）与基础档；
 *    - 运行槽位：主对话 / 向量 / 重排槽位（显示 Metal GPU 与上下文窗口）。
 * 2. 桌面双栏联动视图：提供商管理内置不可删除「端侧推理 / 本地推理」入口 + 录音整理开放式「端侧整理模型」选择器。
 */

@Composable
private fun DesktopLocalProtoTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
        content = content,
    )
}

@Composable
private fun DesktopSoftTag(
    text: String,
    container: Color,
    content: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = content,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun DesktopSettingsSidebarStub(
    selectedKey: String,
    localSubtitle: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "设置",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
            modifier = Modifier.padding(horizontal = 6.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsSectionHeader(
                title = "模型",
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            BettboxListGroup {
                SidebarNavRow(
                    icon = Icons.Rounded.Dns,
                    title = "提供商管理",
                    subtitle = "7 个云端 · 已开启端侧推理",
                    selected = selectedKey == "providers",
                )
                InfinityGroupDivider(startInset = 52.dp)
                SidebarNavRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "默认模型",
                    subtitle = "默认对话、图像与索引模型",
                    selected = selectedKey == "defaults",
                )
                InfinityGroupDivider(startInset = 52.dp)
                SidebarNavRow(
                    icon = Icons.Rounded.Memory,
                    title = "本地模型",
                    subtitle = localSubtitle,
                    selected = selectedKey == "local",
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsSectionHeader(
                title = "知识库",
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            BettboxListGroup {
                SidebarNavRow(
                    icon = Icons.Rounded.Mic,
                    title = "录音整理",
                    subtitle = "离线转写与端侧整理模型",
                    selected = selectedKey == "recording",
                )
            }
        }
    }
}

@Composable
private fun SidebarNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) scheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp),
        )
    }
}

private data class ProtoRecItem(
    val title: String,
    val brandKey: String?,
    val fallbackIcon: ImageVector,
    val badge: String?,
    val badgeAccent: Boolean,
    val meta: List<String>,
    val minRamGb: Int,
    val downloaded: Boolean = false,
    val progress: Float? = null,
    val progressText: String? = null,
)

@Composable
private fun DesktopLocalModelsPane(
    dark: Boolean,
    totalRamGb: Int,
    chipName: String,
    showDownloading: Boolean,
    installedSecondModel: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val warnContainer = if (dark) Color(0xFFD97706).copy(alpha = 0.18f) else Color(0xFFF59E0B).copy(alpha = 0.16f)
    val warnContent = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309)

    val recommendations = listOf(
        ProtoRecItem(
            title = "Qwen3.5-9B",
            brandKey = "qwen",
            fallbackIcon = Icons.Rounded.AutoAwesome,
            badge = "推荐",
            badgeAccent = true,
            meta = listOf("对话", "推理", "5.7 GB", "Q4_K_M", "16G+"),
            minRamGb = 16,
            downloaded = true,
        ),
        ProtoRecItem(
            title = "Gemma-4-26B-A4B",
            brandKey = "google",
            fallbackIcon = Icons.Rounded.AutoAwesome,
            badge = "MoE",
            badgeAccent = false,
            meta = listOf("对话", "推理", "17.0 GB", "UD-Q4_K_M", "24G+"),
            minRamGb = 24,
            progress = if (showDownloading) 0.49f else null,
            progressText = if (showDownloading) "正在下载 · 8.4 GB / 17.0 GB" else null,
        ),
        ProtoRecItem(
            title = "Qwen3.6-35B-A3B",
            brandKey = "qwen",
            fallbackIcon = Icons.Rounded.AutoAwesome,
            badge = "旗舰",
            badgeAccent = true,
            meta = listOf("对话", "推理", "22.1 GB", "UD-Q4_K_M", "32G+"),
            minRamGb = 32,
            downloaded = installedSecondModel,
        ),
        ProtoRecItem(
            title = "Qwen3.5-2B",
            brandKey = "qwen",
            fallbackIcon = Icons.Rounded.AutoAwesome,
            badge = "轻量",
            badgeAccent = false,
            meta = listOf("对话", "推理", "1.3 GB", "Q4_K_M", "8G+"),
            minRamGb = 8,
        ),
        ProtoRecItem(
            title = "bge-small-zh-v1.5",
            brandKey = null,
            fallbackIcon = Icons.Rounded.Hub,
            badge = null,
            badgeAccent = false,
            meta = listOf("向量", "47.9 MB", "F16"),
            minRamGb = 4,
        ),
        ProtoRecItem(
            title = "bge-reranker-v2-m3",
            brandKey = null,
            fallbackIcon = Icons.Rounded.Sort,
            badge = null,
            badgeAccent = false,
            meta = listOf("重排", "438.4 MB", "Q4_K_M"),
            minRamGb = 6,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        // 顶栏标题（保持桌面双栏简洁风格，硬件规格融入引擎状态行）
        Text(
            text = "本地模型",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        // Section 1: 本地推理引擎
        InfinitySettingsGroup(
            footer = "开启本地推理后，已启用的本地对话模型可在对话与剧场中按需自动载入，无需常驻内存。",
        ) {
            SettingsToggle(
                title = "本地推理",
                description = "Apple Silicon Metal GPU · $chipName（${totalRamGb} GB 统一内存）",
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
                onCheckedChange = {},
            )
        }

        // Section 2: 本机模型
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = InfinitySpacing.RowHorizontal, bottom = InfinitySpacing.SectionHeaderBottom),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsSectionHeader(
                title = "本机模型",
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "导入 GGUF",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Add,
            )
        }

        InfinitySettingsGroup(
            footer = "支持导入单文件或多分片 GGUF（如 Qwen4-35B-A3B）；点进模型可调整显示名称、分类、上下文与思考方式。",
        ) {
            OwnedLocalRow(
                title = "Qwen3.5-9B",
                brandKey = "qwen",
                loadedTag = "Metal 已加载",
                segments = listOf("推理", "5.68 GB", "Q4_K_M", "32K"),
                checked = true,
            )
            if (installedSecondModel) {
                HorizontalDivider()
                OwnedLocalRow(
                    title = "Qwen3.6-35B-A3B",
                    brandKey = "qwen",
                    loadedTag = null,
                    segments = listOf("推理", "22.13 GB", "UD-Q4_K_M", "32K"),
                    checked = true,
                )
            }
        }

        // Section 3: 推荐下载
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = InfinitySpacing.RowHorizontal, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsSectionHeader(
                title = "推荐下载",
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "目录热更新",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "刷新推荐目录",
                    onClick = {},
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = InfinitySpacing.Small),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfinityFilterChip(label = { Text("全部") }, selected = true, onClick = {})
            InfinityFilterChip(label = { Text("对话") }, selected = false, onClick = {})
            InfinityFilterChip(label = { Text("向量") }, selected = false, onClick = {})
            InfinityFilterChip(label = { Text("重排") }, selected = false, onClick = {})
        }

        InfinitySettingsGroup(
            footer = "桌面端优先展示适配本机内存的精选单文件 GGUF，下载经 SHA-256 校验并自动写入元数据；亦支持手动导入任意分片模型。",
        ) {
            recommendations.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider()
                val ramTight = item.minRamGb > totalRamGb
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (item.brandKey != null) {
                            ModelBrandTile(
                                modelId = item.title,
                                brandOverride = item.brandKey,
                                size = 38.dp,
                                shape = RoundedCornerShape(10.dp),
                                withHairlineBorder = true,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(scheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = item.fallbackIcon,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                item.badge?.let { badge ->
                                    DesktopSoftTag(
                                        text = badge,
                                        container = if (item.badgeAccent) {
                                            scheme.primaryContainer.copy(alpha = 0.72f)
                                        } else {
                                            scheme.surfaceContainerHighest
                                        },
                                        content = if (item.badgeAccent) scheme.primary else scheme.onSurfaceVariant,
                                    )
                                }
                                if (ramTight) {
                                    DesktopSoftTag(
                                        text = "建议 ${item.minRamGb}G+ 内存",
                                        container = warnContainer,
                                        content = warnContent,
                                    )
                                }
                            }
                            if (item.progressText != null) {
                                Text(
                                    text = item.progressText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            } else {
                                InfinityMetaLine(
                                    segments = item.meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }

                        when {
                            item.progress != null -> InfinityPillButton(
                                text = "取消",
                                onClick = {},
                                tone = InfinityPillTone.NEUTRAL,
                            )
                            item.downloaded -> Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = scheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    text = "已下载",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            else -> InfinityButton(
                                text = "下载",
                                onClick = {},
                                variant = if (ramTight) InfinityButtonVariant.Surface else InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Compact,
                            )
                        }
                    }
                    if (item.progress != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InfinityLinearProgressIndicator(
                                progress = { item.progress },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${(item.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Section 4: 运行槽位
        SettingsSectionHeader(
            title = "运行槽位",
            modifier = Modifier.padding(start = InfinitySpacing.RowHorizontal, bottom = InfinitySpacing.SectionHeaderBottom),
        )
        InfinitySettingsGroup {
            SlotPreviewRow(
                title = "主对话槽位",
                subtitle = "Qwen3.5-9B · Metal GPU · 16K 上下文",
                loaded = true,
            )
            HorizontalDivider()
            SlotPreviewRow(
                title = "向量槽位",
                subtitle = "未加载 · 按需自动载入或手动指定",
                loaded = false,
            )
            HorizontalDivider()
            SlotPreviewRow(
                title = "重排槽位",
                subtitle = "未加载 · 按需自动载入或手动指定",
                loaded = false,
            )
        }
    }
}

@Composable
private fun OwnedLocalRow(
    title: String,
    brandKey: String,
    loadedTag: String?,
    segments: List<String>,
    checked: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModelBrandTile(
            modelId = title,
            brandOverride = brandKey,
            size = 38.dp,
            shape = RoundedCornerShape(10.dp),
            withHairlineBorder = true,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (loadedTag != null) {
                    DesktopSoftTag(
                        text = loadedTag,
                        container = scheme.primaryContainer.copy(alpha = 0.65f),
                        content = scheme.primary,
                    )
                }
            }
            InfinityMetaLine(
                segments = segments,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        InfinitySwitch(checked = checked, onCheckedChange = {})
    }
}

@Composable
private fun SlotPreviewRow(
    title: String,
    subtitle: String,
    loaded: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            tint = if (loaded) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        InfinityButton(
            text = if (loaded) "卸载" else "选择模型",
            onClick = {},
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
        )
    }
}

@Preview(name = "macOS 本地模型 深色 48GB", widthDp = 1200, heightDp = 1420, locale = "zh-rCN")
@Composable
fun DesktopLocalModelsDarkPreview() {
    DesktopLocalProtoTheme(dark = true) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Row(modifier = Modifier.fillMaxSize()) {
                DesktopSettingsSidebarStub(
                    selectedKey = "local",
                    localSubtitle = "Apple Metal · 已启用 2 个",
                    modifier = Modifier.width(290.dp),
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Box(modifier = Modifier.weight(1f)) {
                    DesktopLocalModelsPane(
                        dark = true,
                        totalRamGb = 48,
                        chipName = "Apple M5 Max",
                        showDownloading = true,
                        installedSecondModel = true,
                    )
                }
            }
        }
    }
}

@Preview(name = "macOS 本地模型 浅色 16GB 内存提示", widthDp = 1200, heightDp = 1320, locale = "zh-rCN")
@Composable
fun DesktopLocalModelsLight16GbPreview() {
    DesktopLocalProtoTheme(dark = false) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Row(modifier = Modifier.fillMaxSize()) {
                DesktopSettingsSidebarStub(
                    selectedKey = "local",
                    localSubtitle = "Apple Metal · 已启用 1 个",
                    modifier = Modifier.width(290.dp),
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Box(modifier = Modifier.weight(1f)) {
                    DesktopLocalModelsPane(
                        dark = false,
                        totalRamGb = 16,
                        chipName = "Apple M4",
                        showDownloading = false,
                        installedSecondModel = false,
                    )
                }
            }
        }
    }
}

@Preview(name = "macOS 提供商内置入口与录音端侧模型选择器", widthDp = 1200, heightDp = 760, locale = "zh-rCN")
@Composable
fun DesktopProvidersAndRecordingPickerPreview() {
    DesktopLocalProtoTheme(dark = true) {
        val scheme = MaterialTheme.colorScheme
        Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
            Row(modifier = Modifier.fillMaxSize()) {
                // 左半区：桌面提供商管理含内置「端侧推理」
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "提供商管理",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                        )
                        InfinityButton(
                            text = "添加",
                            onClick = {},
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Add,
                        )
                    }

                    SettingsSectionHeader(title = "端侧推理")
                    InfinitySettingsGroup(
                        footer = "已启用的本地模型会同步出现在对话与剧场模型选择器中。",
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ModelBrandTile(
                                modelId = "local",
                                brandOverride = "local",
                                size = 42.dp,
                                shape = RoundedCornerShape(12.dp),
                                withHairlineBorder = true,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "本地推理",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface,
                                )
                                InfinityMetaLine(
                                    segments = listOf("llama.cpp Metal", "已安装 2 个", "已启用 2 个"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Surface(shape = CircleShape, color = scheme.surfaceContainerHighest) {
                                Text(
                                    text = "2",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SettingsSectionHeader(title = "云端提供商", modifier = Modifier.weight(1f))
                        InfinityMetaLine(
                            segments = listOf("7 个提供商", "31 个已启用模型"),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    InfinitySettingsGroup {
                        InfinitySettingsItem(
                            title = "DeepSeek",
                            subtitle = "api.deepseek.com · 3/6",
                            showChevron = true,
                            onClick = {},
                        )
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            title = "Gemini",
                            subtitle = "generativelanguage.googleapis.com · 13/76",
                            showChevron = true,
                            onClick = {},
                        )
                    }
                }

                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))

                // 右半区：桌面录音整理 → 端侧整理模型开放选择器（含多分片导入模型）
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "端侧整理模型（录音设置）",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                    )
                    SettingsSectionHeader(title = "端侧整理模型")
                    InfinitySettingsGroup(
                        footer = "自动列出本机全部已下载与已导入的对话/推理模型，不限于推荐档位；Mac 统一内存可自由选用 9B / 26B / 35B 或导入的分片模型。",
                    ) {
                        PickerOptionRow(
                            title = "自动（跟随当前本地对话模型）",
                            subtitle = "未指定时优先复用当前已载入的对话模型",
                            badge = null,
                            selected = false,
                        )
                        InfinityGroupDivider()
                        PickerOptionRow(
                            title = "Qwen3.5-9B",
                            subtitle = "5.68 GB · Q4_K_M · 对话 / 推理",
                            badge = "推荐",
                            selected = true,
                        )
                        InfinityGroupDivider()
                        PickerOptionRow(
                            title = "Qwen3.6-35B-A3B",
                            subtitle = "22.13 GB · UD-Q4_K_M · 对话 / 推理",
                            badge = "旗舰",
                            selected = false,
                        )
                        InfinityGroupDivider()
                        PickerOptionRow(
                            title = "Qwen4-35B-A3B",
                            subtitle = "35.18 GB（2 分片）· UD-Q4_K_M · 对话 / 推理",
                            badge = "已导入",
                            selected = false,
                        )
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            title = "管理或导入本地模型",
                            subtitle = "前往本地模型库下载推荐模型或导入任意 GGUF",
                            showChevron = true,
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerOptionRow(
    title: String,
    subtitle: String,
    badge: String?,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                )
                if (badge != null) {
                    DesktopSoftTag(
                        text = badge,
                        container = if (selected) scheme.primaryContainer.copy(alpha = 0.7f) else scheme.surfaceContainerHighest,
                        content = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "已选中",
                tint = scheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
