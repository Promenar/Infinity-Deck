package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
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
import com.promenar.infinity.ui.theme.InfinityTypography

/**
 * 热更新本地推荐模型目录 + 本地模型统一编辑与全站调用 + 录音多端实时同步高保真原型（v1.2）：
 * 1. 设置 → 本地模型：拆分「本地推理引擎 / 本机模型（点击进入统一 ModelEditorScreen、右侧开关开放至对话与剧场）/ 推荐下载（热更新签名目录 + 全部/对话/向量/重排筛选）/ 运行槽位」；
 * 2. 模型编辑页（ProtocolType.Local）：完全复用全站 ModelEditorScreen，支持改名/分类/上下文/能力/思考控制、顶栏本地测速、本地文件信息与设为录音默认模型开关，自动隐藏云端价格与请求头；
 * 3. 提供商管理联动 + 录音设置开放选择本机全部已下载/已导入对话模型（不绑定两档 Qwen3.5）+ 录音准备页（仅作未装本地模型时的推荐下载两档，ΔH = 0dp）；
 * 4. 跨设备同步与备份补齐「录音记录」层（文本与压缩音频 M4A 默认 / 仅同步文本 / 关闭），录音详情页零跳变呈现「音频同步中 / 仅同步文本」。
 */

@Composable
private fun ProtoLmTheme(dark: Boolean, content: @Composable () -> Unit) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
        content = content,
    )
}

@Composable
private fun ProtoTopHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityBackButton(onClick = {})
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun ProtoSoftTag(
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

private data class ProtoInstalledLocalModel(
    val id: String,
    val brand: String?,
    val fallbackIcon: ImageVector = Icons.Rounded.Memory,
    val name: String,
    val statusBadge: String? = null,
    val subtitle: String,
    val enabled: Boolean,
)

private data class ProtoRecommendedModel(
    val id: String,
    val brand: String?,
    val fallbackIcon: ImageVector = Icons.Rounded.Memory,
    val name: String,
    val badge: String? = null,
    val badgePrimary: Boolean = false,
    val subtitle: String,
    val installed: Boolean = false,
    val progress: Float? = null,
)

@Composable
private fun ProtoLocalModelsUnifiedScreen(
    compactFontStress: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val owned = listOf(
        ProtoInstalledLocalModel(
            id = "qwen3.5-2b",
            brand = "qwen",
            name = "Qwen3.5-2B",
            statusBadge = "已载入",
            subtitle = "推理 · 1.28 GB · Q4_K_M · 32K",
            enabled = true,
        ),
        ProtoInstalledLocalModel(
            id = "bge-small-zh",
            brand = null,
            fallbackIcon = Icons.Rounded.Hub,
            name = "bge-small-zh-v1.5",
            subtitle = "向量 · 47.9 MB · F16 · 512",
            enabled = true,
        ),
    )
    val recommended = listOf(
        ProtoRecommendedModel(
            id = "rec-2b",
            brand = "qwen",
            name = "Qwen3.5-2B",
            badge = "推荐",
            badgePrimary = true,
            subtitle = "对话 · 推理 · 1.28 GB · Q4_K_M",
            installed = true,
        ),
        ProtoRecommendedModel(
            id = "rec-08b",
            brand = "qwen",
            name = "Qwen3.5-0.8B",
            badge = "轻量",
            subtitle = "正在下载 · 342 MB / 533 MB",
            progress = 0.64f,
        ),
        ProtoRecommendedModel(
            id = "rec-rerank",
            brand = null,
            fallbackIcon = Icons.Rounded.Sort,
            name = "bge-reranker-v2-m3",
            subtitle = "重排 · 438 MB · Q4_K_M",
        ),
    )
    val filterChips = listOf("全部" to true, "对话" to false, "向量" to false, "重排" to false)

    Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ProtoTopHeader(title = "本地模型")
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            InfinitySettingsGroup(
                footer = "开启本地推理后，已启用的本地对话模型可在对话与剧场中按需自动载入，无需常驻内存。",
            ) {
                SettingsToggle(
                    title = "本地推理",
                    description = "CPU 运行 · llama.cpp",
                    icon = Icons.Rounded.Memory,
                    checked = true,
                    onCheckedChange = {},
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                SettingsToggle(
                    title = "启动时自动加载模型",
                    description = "仅在手动加载或按需使用时载入",
                    icon = Icons.Rounded.RestartAlt,
                    checked = false,
                    onCheckedChange = {},
                )
            }

            // Section 2: 本机模型（点击整行进入统一 ModelEditorScreen）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SettingsSectionHeader(
                    title = "本机模型",
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(15.dp))
                        Text("导入", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), maxLines = 1, softWrap = false)
                    }
                }
            }

            InfinitySettingsGroup(
                footer = "点按任意模型可调整名称、分类、上下文与思考控制；右侧开关控制是否在对话与剧场中显示。",
            ) {
                owned.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 66.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ModelBrandTile(
                            modelId = if (item.brand != null) item.name else null,
                            brandOverride = item.brand,
                            fallbackIcon = item.fallbackIcon,
                            size = 38.dp,
                            shape = RoundedCornerShape(11.dp),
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
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                item.statusBadge?.let { badge ->
                                    ProtoSoftTag(
                                        text = badge,
                                        container = scheme.primaryContainer.copy(alpha = 0.65f),
                                        content = scheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = if (compactFontStress) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinitySwitch(checked = item.enabled, onCheckedChange = {})
                    }
                }
            }

            // Section 3: 推荐下载（来自热更新签名目录）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SettingsSectionHeader(
                    title = "推荐下载",
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "目录 12/19",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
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
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filterChips.forEach { (label, selected) ->
                    InfinityFilterChip(
                        selected = selected,
                        onClick = {},
                        label = { Text(label, maxLines = 1, softWrap = false) },
                    )
                }
            }

            InfinitySettingsGroup(
                footer = "推荐清单随模型目录自动热更新，下载后经 SHA-256 校验并自动预填分类与上下文规格。",
            ) {
                recommended.forEachIndexed { idx, rec ->
                    if (idx > 0) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 66.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ModelBrandTile(
                                modelId = if (rec.brand != null) rec.name else null,
                                brandOverride = rec.brand,
                                fallbackIcon = rec.fallbackIcon,
                                size = 38.dp,
                                shape = RoundedCornerShape(11.dp),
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
                                        text = rec.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    rec.badge?.let { b ->
                                        ProtoSoftTag(
                                            text = b,
                                            container = if (rec.badgePrimary) scheme.primaryContainer.copy(alpha = 0.72f)
                                            else scheme.surfaceContainerHighest,
                                            content = if (rec.badgePrimary) scheme.primary else scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = rec.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = if (compactFontStress) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            when {
                                rec.installed -> ProtoSoftTag(
                                    text = "已下载",
                                    container = scheme.surfaceContainerHighest,
                                    content = scheme.onSurfaceVariant,
                                )
                                rec.progress != null -> InfinityPillButton(
                                    text = "取消",
                                    onClick = {},
                                    tone = InfinityPillTone.NEUTRAL,
                                    compact = true,
                                )
                                else -> InfinityPillButton(
                                    text = "下载",
                                    onClick = {},
                                    tone = InfinityPillTone.PRIMARY,
                                    compact = true,
                                )
                            }
                        }
                        if (rec.progress != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                InfinityLinearProgressIndicator(
                                    progress = { rec.progress },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${(rec.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            // Section 4: 运行槽位
            SettingsSectionHeader(
                title = "运行槽位",
                modifier = Modifier.padding(bottom = 8.dp),
            )
            InfinitySettingsGroup(bottomSpacing = 0.dp) {
                InfinitySettingsItem(
                    title = "对话",
                    subtitle = "Qwen3.5-2B",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = {},
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("已载入", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                        }
                    },
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                InfinitySettingsItem(
                    title = "向量",
                    subtitle = "bge-small-zh-v1.5",
                    icon = Icons.Rounded.Hub,
                    onClick = {},
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("已保存", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                        }
                    },
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                InfinitySettingsItem(
                    title = "重排",
                    subtitle = "未分配本地重排模型",
                    icon = Icons.Rounded.Sort,
                    onClick = {},
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("未分配", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                        }
                    },
                )
            }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtoLocalModelEditorScreen() {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ProtoTopHeader(
            title = "编辑模型",
            trailing = {
                InfinityPillButton(
                    text = "测试",
                    onClick = {},
                    tone = InfinityPillTone.PRIMARY,
                    compact = true,
                    modifier = Modifier.padding(end = 8.dp),
                )
            },
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            // Identity card
            InfinitySettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ModelBrandTile(
                        modelId = "Qwen3.5-2B",
                        brandOverride = "qwen",
                        size = 42.dp,
                        shape = RoundedCornerShape(12.dp),
                        withHairlineBorder = true,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Qwen3.5-2B",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Qwen3.5-2B-Q4_K_M.gguf",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinitySwitch(checked = true, onCheckedChange = {})
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                InfinitySettingsItem(
                    title = "显示名称",
                    subtitle = "Qwen3.5-2B",
                    onClick = {},
                    showChevron = true,
                )
            }

            // 模型类型（本地支持对话 / 推理 / 向量 / 重排）
            SettingsSectionHeader(title = "模型类型", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("对话" to false, "推理" to true, "向量" to false, "重排" to false).forEach { (label, active) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) scheme.primaryContainer else scheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (active) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.35f),
                            ),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) scheme.primary else scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            // 本地文件与录音用途（替代云端定价与请求头）
            SettingsSectionHeader(title = "本地文件与录音", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup {
                InfinitySettingsItem(
                    title = "GGUF 文件信息",
                    subtitle = "qwen35 · Q4_K_M · 1.28 GB · SHA-256 8a4f…2c9e",
                    icon = Icons.Rounded.Storage,
                    onClick = {},
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                SettingsToggle(
                    title = "固定用于录音整理",
                    description = "校验版本并锁定为端侧录音整理模型",
                    icon = Icons.Rounded.PushPin,
                    checked = true,
                    onCheckedChange = {},
                )
            }

            // 规格与能力
            SettingsSectionHeader(title = "规格与能力", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainerHigh,
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("上下文窗口", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            Text("32K", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainerHigh,
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("输出上限", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            Text("4K", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
                        }
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                InfinitySettingsItem(
                    title = "能力标签",
                    subtitle = "工具调用、思考",
                    icon = Icons.Rounded.Tune,
                    onClick = {},
                    showChevron = true,
                )
            }

            // 思考控制（复用 ModelReasoningSettings，Local 协议自动隐藏云端接口字段）
            SettingsSectionHeader(title = "思考控制", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup(
                footer = "自动识别自 GGUF 模板：支持开关思考（默认关闭）；录音整理自动按低开销无思考模式运行。",
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("自动" to true, "不支持" to false, "开关" to false, "多档位" to false).forEach { (label, selected) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            // Destructive action
            BettboxListGroup {
                InfinitySettingsItem(
                    title = "删除本地模型文件",
                    icon = Icons.Rounded.DeleteOutline,
                    titleColor = scheme.error,
                    onClick = {},
                )
            }
        }
    }
    }
}

@Composable
private fun ProtoProvidersAndSetupScreen() {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        // Part A: 提供商管理内置本地推理入口
        ProtoTopHeader(title = "提供商管理（内置入口）")
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            SettingsSectionHeader(title = "端侧推理", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup(footer = "已启用的本地模型会同步出现在对话与剧场模型选择器中。") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "本地推理",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                        Text(
                            "llama.cpp · 已安装 2 个 · 已启用 2 个",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ProtoSoftTag("2", scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                }
            }

            SettingsSectionHeader(title = "云端提供商", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 62.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ModelBrandTile("deepseek", brandOverride = "deepseek", size = 40.dp, shape = RoundedCornerShape(12.dp), withHairlineBorder = true)
                    Column(Modifier.weight(1f)) {
                        Text("DeepSeek", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                        Text("已启用 2 / 4", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                }
            }

            // Part B: 录音设置 · 端侧整理模型自由选择（列出本机全部已下载与已导入对话模型）
            SettingsSectionHeader(title = "录音设置 · 端侧整理模型选择", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup(
                footer = "自动列出本机全部已下载与已导入的对话/推理模型，不限于推荐档位；大内存手机或桌面端可自由选用更大参数量模型。",
            ) {
                ProtoRecordingLocalOptionRow(
                    title = "自动（跟随当前本地对话模型）",
                    subtitle = "未指定时优先复用当前已载入的对话模型",
                    badge = null,
                    selected = false,
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                ProtoRecordingLocalOptionRow(
                    title = "Gemma-4-E4B-it",
                    subtitle = "2.68 GB · Q4_K_M · 对话 / 推理",
                    badge = "本地导入",
                    selected = true,
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                ProtoRecordingLocalOptionRow(
                    title = "Qwen3.5-2B",
                    subtitle = "1.28 GB · Q4_K_M · 对话 / 推理",
                    badge = "推荐",
                    selected = false,
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                ProtoRecordingLocalOptionRow(
                    title = "Qwen3.5-0.8B",
                    subtitle = "533 MB · Q4_K_M · 对话 / 推理",
                    badge = "轻量",
                    selected = false,
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                InfinitySettingsItem(
                    title = "管理或导入本地模型",
                    subtitle = "前往本地模型库下载推荐模型或导入任意 GGUF",
                    onClick = {},
                    showChevron = true,
                )
            }

            // Part C: 录音准备页 · 仅作未装本地模型时的推荐下载两档（已有任意本地对话模型则直接标记已就绪）
            SettingsSectionHeader(title = "录音准备页 · 尚未安装时的推荐两档", modifier = Modifier.padding(bottom = 8.dp))
            Surface(
                shape = RoundedCornerShape(17.dp),
                color = scheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    ProtoSetupRow(
                        title = "语音听写模型",
                        detail = "离线实时转写 · X-ASR 480ms",
                        size = "134 MB",
                        checked = true,
                        installed = true,
                    )
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                    ProtoSetupRow(
                        title = "说话人分离模型",
                        detail = "区分多人发言并绑定声纹",
                        size = "32 MB",
                        checked = true,
                        installed = true,
                    )
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                    // Recommended starter local download row (only shown for download when no local chat model is installed yet)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Checkbox(checked = true, onCheckedChange = null, modifier = Modifier.padding(top = 2.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "端侧整理模型（推荐下载）",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "1.28 GB",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                "仅作快速起步推荐，也可在本地模型库导入任意模型；若本机已有对话模型将自动显示已就绪",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ProtoTierPill("轻量 0.8B · 533 MB", selected = false)
                                ProtoTierPill("均衡 2B · 推荐", selected = true)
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
private fun ProtoRecordingLocalOptionRow(
    title: String,
    subtitle: String,
    badge: String?,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (badge != null) {
                    ProtoSoftTag(
                        text = badge,
                        container = if (selected) scheme.primaryContainer.copy(alpha = 0.72f) else scheme.surfaceContainerHighest,
                        content = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ProtoSetupRow(
    title: String,
    detail: String,
    size: String,
    checked: Boolean,
    installed: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = !installed)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                Text(if (installed) "已就绪" else size, style = MaterialTheme.typography.labelMedium, color = if (installed) scheme.primary else scheme.onSurfaceVariant)
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProtoTierPill(text: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (selected) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.4f),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun ProtoRecordingSyncAndStatesScreen() {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ProtoTopHeader(title = "跨设备同步与录音同步态")
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            // Part A: 跨设备同步设置增量
            SettingsSectionHeader(title = "局域网实时同步设置", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup {
                SettingsToggle(
                    title = "局域网实时同步已开启",
                    description = "本机：OPPO Find N5 · Wi-Fi 直连",
                    icon = Icons.Rounded.Wifi,
                    checked = true,
                    onCheckedChange = {},
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                SettingsToggle(
                    title = "默认同步 API 凭据与密钥",
                    description = "提供商密钥、SSH 与钥匙串随配对设备加密同步",
                    icon = Icons.Rounded.Sync,
                    checked = true,
                    onCheckedChange = {},
                )
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                InfinitySettingsItem(
                    title = "同步录音记录",
                    subtitle = "逐字稿与整理稿秒同步，音频转轻量 M4A，不改原音",
                    subtitleMaxLines = 2,
                    icon = Icons.Rounded.Mic,
                    onClick = {},
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "文本与 M4A",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                        }
                    },
                )
            }

            // 常规加密备份新增层
            SettingsSectionHeader(title = "加密备份内容层（新增录音）", modifier = Modifier.padding(bottom = 8.dp))
            InfinitySettingsGroup {
                ProtoBackupLayerRow("核心配置与智能体", "4.2 MB", checked = true, alwaysOn = true)
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                ProtoBackupLayerRow("对话与剧场", "28.6 MB", checked = true)
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                ProtoBackupLayerRow("录音记录", "逐字稿、整理稿与归档 M4A · 14.2 MB", checked = true)
            }

            // Part B: 录音详情页 ΔH = 0dp 同步状态
            SettingsSectionHeader(title = "录音详情页 · 音频传输态（ΔH = 0dp）", modifier = Modifier.padding(bottom = 8.dp))
            ProtoSyncedRecorderCard(
                duration = "03:35",
                statusLabel = "音频同步中",
                syncing = true,
                textOnly = false,
            )
            Spacer(Modifier.height(10.dp))
            ProtoSyncedRecorderCard(
                duration = "03:35",
                statusLabel = "仅同步文本",
                syncing = false,
                textOnly = true,
            )
        }
    }
    }
}

@Composable
private fun ProtoBackupLayerRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    alwaysOn: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = !alwaysOn)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        if (alwaysOn) {
            Text("必选", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProtoSyncedRecorderCard(
    duration: String,
    statusLabel: String,
    syncing: Boolean,
    textOnly: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val bars = listOf(0.25f, 0.5f, 0.85f, 0.6f, 0.35f, 0.72f, 0.9f, 0.45f, 0.65f, 0.4f, 0.82f, 0.55f, 0.3f, 0.68f, 0.5f, 0.78f, 0.42f, 0.62f, 0.35f, 0.7f, 0.52f, 0.4f, 0.65f, 0.45f)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.width(66.dp)) {
                Text(
                    text = duration,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (syncing) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
            ) {
                val count = bars.size
                val step = size.width / count
                val barW = (step * 0.46f).coerceIn(2.dp.toPx(), 3.2.dp.toPx())
                val centerY = (size.height - 6.dp.toPx()) / 2f
                val maxH = size.height - 12.dp.toPx()
                val dark = scheme.background.red + scheme.background.green + scheme.background.blue < 1.5f
                val sp1 = if (dark) Color(0xFF9DB7FF) else Color(0xFF3B5BD9)
                val sp2 = if (dark) Color(0xFF6FD6C2) else Color(0xFF00796B)
                bars.forEachIndexed { idx, amp ->
                    val x = idx * step + step / 2f
                    val half = (maxH * amp * 0.5f).coerceAtLeast(3.dp.toPx())
                    val tint = when {
                        textOnly -> scheme.onSurfaceVariant.copy(alpha = 0.32f)
                        idx in 14..18 || idx >= 21 -> sp2.copy(alpha = if (syncing) 0.6f else 0.85f)
                        else -> sp1.copy(alpha = if (syncing) 0.6f else 0.85f)
                    }
                    drawLine(tint, Offset(x, centerY - half), Offset(x, centerY + half), strokeWidth = barW, cap = StrokeCap.Round)
                }
                val ribbonY = size.height - 3.dp.toPx()
                val ribbonH = 2.5.dp.toPx()
                val c1 = if (textOnly) scheme.onSurfaceVariant.copy(alpha = 0.25f) else sp1.copy(alpha = 0.78f)
                val c2 = if (textOnly) scheme.onSurfaceVariant.copy(alpha = 0.25f) else sp2.copy(alpha = 0.78f)
                drawRoundRect(c1, Offset(0f, ribbonY), Size(size.width * 0.58f, ribbonH), CornerRadius(ribbonH, ribbonH))
                drawRoundRect(c2, Offset(size.width * 0.60f, ribbonY), Size(size.width * 0.19f, ribbonH), CornerRadius(ribbonH, ribbonH))
                drawRoundRect(c1, Offset(size.width * 0.81f, ribbonY), Size(size.width * 0.08f, ribbonH), CornerRadius(ribbonH, ribbonH))
                drawRoundRect(c2, Offset(size.width * 0.90f, ribbonY), Size(size.width * 0.10f, ribbonH), CornerRadius(ribbonH, ribbonH))
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.4f)),
            ) {
                Text(
                    "1×",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant.copy(alpha = if (textOnly) 0.4f else 0.75f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHighest.copy(alpha = if (textOnly) 0.55f else 0.95f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    when {
                        syncing -> InfinityCircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = scheme.primary,
                            trackColor = scheme.primary.copy(alpha = 0.22f),
                        )
                        textOnly -> Icon(
                            Icons.Rounded.CloudOff,
                            contentDescription = "仅同步文本",
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp),
                        )
                        else -> Icon(Icons.Rounded.PlayArrow, null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoDesktopWideSyncPreview() {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
    Row(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        // Left recording list on macOS showing synced mobile recordings
        Column(
            modifier = Modifier
                .width(300.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("录音听写", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                ProtoSoftTag("已同步 2 条", scheme.primaryContainer.copy(alpha = 0.65f), scheme.primary)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = scheme.primaryContainer.copy(alpha = 0.36f),
                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("录音 2026-12-19 05:26", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("03:35", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant)
                    }
                    Text("有整理稿 · 音频同步中 (M4A)", style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("录音 2026-12-17 12:57", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("00:44", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant)
                    }
                    Text("有整理稿 · 2 位说话人 · 可回放", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                    Text("跨设备录音同步 · 文本与 M4A", style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
                }
            }
        }
        VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
        // Right pane: synced recording immediately readable while M4A transfers
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("录音 2026-12-19 05:26", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                InfinityPillButton(text = "重新整理", onClick = {}, tone = InfinityPillTone.NEUTRAL, compact = true)
            }
            ProtoSyncedRecorderCard(
                duration = "03:35",
                statusLabel = "音频同步中",
                syncing = true,
                textOnly = false,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("逐字稿", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.width(42.dp).height(2.5.dp).clip(CircleShape).background(scheme.primary))
                }
                Text("整理稿", style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProtoSoftTag("00:05", scheme.surfaceContainerHighest, scheme.onSurface)
                        ProtoSoftTag("说话人 1", scheme.primaryContainer.copy(alpha = 0.7f), scheme.primary)
                    }
                    Text(
                        "其实这部小说不是一个典型的末世存货流之类的，他只需要在开篇从末世前半个月左右开始叙述起，多呈现一些 2035 年高科技社会中 AI 与一体化设备的普及程度……",
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProtoSoftTag("00:33", scheme.surfaceContainerHighest, scheme.onSurface)
                        ProtoSoftTag("说话人 1", scheme.primaryContainer.copy(alpha = 0.7f), scheme.primary)
                    }
                    Text(
                        "男主角本身是新河集团高新技术研究产业院的高级研发工程师，有权利用集团资源做个人实验项目……",
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                    )
                }
            }
        }
    }
    }
}

@Preview(name = "1. 本地模型统一页（浅色 392dp）", widthDp = 392, heightDp = 1080, showBackground = true)
@Composable
fun LocalModelsUnifiedLightPreview() {
    ProtoLmTheme(dark = false) { ProtoLocalModelsUnifiedScreen() }
}

@Preview(name = "2. 本地模型编辑页（深色 OLED 392dp）", widthDp = 392, heightDp = 960, showBackground = true)
@Composable
fun LocalModelEditorDarkPreview() {
    ProtoLmTheme(dark = true) { ProtoLocalModelEditorScreen() }
}

@Preview(name = "3. 提供商联动与录音开放模型选择（浅色 392dp）", widthDp = 392, heightDp = 1220, showBackground = true)
@Composable
fun ProvidersEntryAndSetupTwoTierLightPreview() {
    ProtoLmTheme(dark = false) { ProtoProvidersAndSetupScreen() }
}

@Preview(name = "4. 跨设备录音同步与传输态（深色 OLED 392dp）", widthDp = 392, heightDp = 920, showBackground = true)
@Composable
fun RecordingSyncSettingsAndStateDarkPreview() {
    ProtoLmTheme(dark = true) { ProtoRecordingSyncAndStatesScreen() }
}

@Preview(name = "5. 本地模型窄屏大字压力测试（360dp 1.3×）", widthDp = 360, heightDp = 1140, fontScale = 1.3f, showBackground = true)
@Composable
fun LocalModelsCompactFontScalePreview() {
    ProtoLmTheme(dark = false) { ProtoLocalModelsUnifiedScreen(compactFontStress = true) }
}

@Preview(name = "6. macOS 宽屏跨端录音实时同步（860dp）", widthDp = 860, heightDp = 620, showBackground = true)
@Composable
fun DesktopSyncAndRecordingWidePreview() {
    ProtoLmTheme(dark = false) { ProtoDesktopWideSyncPreview() }
}
