package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySans
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/**
 * 隔离高保真原型：`usage-monitor-v1`
 *
 * 验收范围（4 项）：
 * 1. 「用量管理」改名「用量监控」，顶部标题与设置入口统一更新。
 * 2. 新增「按提供商」聚合统计分区：展示提供商矢量品牌图标、模型数/缓存命中、右侧双行等宽数字（总 Token + 估算费用），
 *    支持轻点按提供商筛选下方「按模型」明细并一键清除筛选。
 * 3. 重构「按模型」列表行消除副标题裁切：标题同行展示提供商微标与「自定义」标签，左副行仅放输入/输出/缓存，
 *    右侧双行等宽数字对齐总 Token 与费用（无定价时显示主色「设置定价」提示），轻点整行打开自定义单价抽屉。
 * 4. 新增统一「自定义模型单价」底抽屉（用量监控与模型编辑页共用），并在「模型编辑」页规格参数下方补充「参考定价」分区。
 */

@Composable
private fun UsageMonitorProtoTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
            pureBlack = dark,
        ),
    ) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Surface(color = MaterialTheme.colorScheme.background) {
                content()
            }
        }
    }
}

private data class ProtoProviderRow(
    val id: String,
    val name: String,
    val brandHint: String?,
    val subtitle: String,
    val totalTokens: String,
    val costText: String,
    val costMuted: Boolean = false,
    val isUnattributed: Boolean = false,
    val selected: Boolean = false,
)

private data class ProtoModelRow(
    val name: String,
    val providerName: String?,
    val cacheText: String?,
    val ioText: String,
    val totalTokens: String,
    val costText: String,
    val pricingMissing: Boolean = false,
    val isCustomPricing: Boolean = false,
)

@Composable
private fun ProtoTopBar(title: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = scheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoGlobalSummaryCard(
    total: String,
    input: String,
    output: String,
    cost: String,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        shape = InfinityShapeTokens.Large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "总计 Token 用量",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = total,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = scheme.primary,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.primary.copy(alpha = 0.10f))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "输入 $input",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary.copy(alpha = 0.5f),
                    maxLines = 1,
                )
                Text(
                    text = "输出 $output",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "预计费用 $cost",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                color = scheme.tertiary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ProtoMicroTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProtoProviderUsageRow(
    item: ProtoProviderRow,
    showDivider: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val rowBg = if (item.selected) scheme.primary.copy(alpha = 0.10f) else Color.Transparent
    Column(modifier = Modifier.fillMaxWidth().background(rowBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {}
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModelBrandTile(
                modelId = item.brandHint,
                size = 34.dp,
                shape = RoundedCornerShape(10.dp),
                fallbackIcon = if (item.isUnattributed) Icons.AutoMirrored.Rounded.HelpOutline else Icons.Rounded.Cloud,
                withHairlineBorder = true,
                secondarySource = item.name,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (item.selected) scheme.primary else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.selected) {
                        ProtoMicroTag(
                            text = "已筛选",
                            containerColor = scheme.primary.copy(alpha = 0.16f),
                            contentColor = scheme.primary,
                        )
                    }
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.totalTokens,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = item.costText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = if (item.costMuted) FontWeight.Normal else FontWeight.Medium,
                    ),
                    color = if (item.costMuted) scheme.onSurfaceVariant else scheme.tertiary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (showDivider) {
            InfinityGroupDivider(startInset = 62.dp)
        }
    }
}

@Composable
private fun ProtoModelUsageRow(
    item: ProtoModelRow,
    showDivider: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val metaLine = listOfNotNull(
        item.providerName,
        item.cacheText,
    ).joinToString(" · ")
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {}
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.isCustomPricing) {
                        ProtoMicroTag(
                            text = "自定义",
                            containerColor = scheme.primary.copy(alpha = 0.14f),
                            contentColor = scheme.primary,
                        )
                    }
                }
                if (metaLine.isNotEmpty()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = item.ioText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 11.5.sp,
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.totalTokens,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = item.costText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = if (item.pricingMissing) scheme.primary else scheme.tertiary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (showDivider) {
            InfinityGroupDivider(startInset = 16.dp)
        }
    }
}

@Composable
private fun ProtoPricingFieldRow(
    label: String,
    value: String,
    placeholder: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (value.isNotEmpty()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = InfinityMonospace,
                    fontSize = 14.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InfinitySans,
                    fontSize = 12.5.sp,
                ),
                color = scheme.onSurfaceVariant.copy(alpha = 0.58f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoPricingEditorSheetCard(
    modelName: String,
    providerName: String,
    sourceSummary: String,
    inputPrice: String,
    outputPrice: String,
    cacheReadPrice: String,
    cacheWritePrice: String,
    hasCustomOverride: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(scheme.outlineVariant.copy(alpha = 0.6f)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModelBrandTile(
                    modelId = "deepseek-v4.1-flash",
                    size = 36.dp,
                    shape = RoundedCornerShape(10.dp),
                    withHairlineBorder = true,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = modelName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ProtoMicroTag(
                            text = providerName,
                            containerColor = scheme.surfaceContainerHighest,
                            contentColor = scheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = sourceSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            InfinitySettingsGroup {
                ProtoPricingFieldRow(
                    label = "输入单价（美元 / 百万 Token）",
                    value = inputPrice,
                    placeholder = "例如 0.12",
                )
                InfinityGroupDivider(startInset = 16.dp)
                ProtoPricingFieldRow(
                    label = "输出单价（美元 / 百万 Token）",
                    value = outputPrice,
                    placeholder = "例如 0.48",
                )
                InfinityGroupDivider(startInset = 16.dp)
                ProtoPricingFieldRow(
                    label = "缓存读取单价（选填）",
                    value = cacheReadPrice,
                    placeholder = "留空按输入单价计",
                )
                InfinityGroupDivider(startInset = 16.dp)
                ProtoPricingFieldRow(
                    label = "缓存写入单价（选填）",
                    value = cacheWritePrice,
                    placeholder = "留空按输入单价计",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasCustomOverride) {
                    InfinityButton(
                        text = "恢复自动",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Restore,
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfinityButton(
                        text = "取消",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    )
                    InfinityButton(
                        text = "保存",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoModelEditorPricingSection() {
    val scheme = MaterialTheme.colorScheme
    InfinitySettingsSection(
        title = "参考定价",
        footer = "美元 / 百万 Token，仅用于本模型用量估算",
        typographicFooter = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf(
                Triple("输入", "$0.75", "目录"),
                Triple("输出", "$3.75", "目录"),
                Triple("缓存读取", "$0.075", "目录"),
            ).forEach { (label, value, _) ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        InfinityGroupDivider(startInset = 16.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "当前来源：模型目录",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            InfinityButton(
                text = "自定义",
                onClick = {},
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.Edit,
            )
        }
    }
}

@Preview(
    name = "1. 用量监控暗色总览（提供商聚合 + 模型无裁切）",
    widthDp = 412,
    heightDp = 1220,
    showBackground = true,
)
@Composable
fun UsageMonitorDarkPreview() {
    UsageMonitorProtoTheme(dark = true) {
        val providers = listOf(
            ProtoProviderRow("or", "OpenRouter", "openrouter", "3 个模型 · 缓存 92.8%", "143.6M", "$3.00"),
            ProtoProviderRow("mm", "MiniMax", "minimax-m4", "2 个模型 · 缓存 86.9%", "5.2M", "$1.18"),
            ProtoProviderRow("gg", "Google AI Studio", "gemini-3.8-flash", "2 个模型 · 缓存 96.5%", "392.2K", "$0.062"),
            ProtoProviderRow("ali", "阿里云百炼", "qwen3.8-flash", "1 个模型", "95.2K", "$0.016"),
            ProtoProviderRow("un", "未归属提供商", null, "1 个模型 · 历史记录", "447", "暂无定价", costMuted = true, isUnattributed = true),
        )
        val models = listOf(
            ProtoModelRow("DeepSeek V4.1 Flash", "OpenRouter", "缓存 92.4%", "入 133.6M · 出 824.6K", "134.4M", "$1.67"),
            ProtoModelRow("GLM-5.3-Flash", "OpenRouter", "缓存 99.1%", "入 8.6M · 出 21.7K", "8.6M", "$0.28"),
            ProtoModelRow("MiniMax-M4", "MiniMax", "缓存 87.0%", "入 4.8M · 出 112.2K", "4.9M", "$1.12", isCustomPricing = true),
            ProtoModelRow("Gemini 3.8 Flash", "Google AI Studio", "缓存 96.5%", "入 328.8K · 出 2.1K", "330.8K", "$0.0402"),
            ProtoModelRow("Gemini 3.8 Flash", "OpenRouter", null, "入 456.6K · 出 184.7K", "641.3K", "$1.0351"),
            ProtoModelRow("my-private-finetune", "自建网关", null, "入 60.0K · 出 1.4K", "61.4K", "设置定价", pricingMissing = true),
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            ProtoTopBar("用量监控")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                ProtoGlobalSummaryCard(
                    total = "149.3M",
                    input = "148.1M",
                    output = "1.2M",
                    cost = "$4.26",
                )
                Spacer(Modifier.height(16.dp))
                InfinitySettingsSection(
                    title = "按提供商",
                    footer = "轻点提供商可筛选下方模型明细",
                    typographicFooter = true,
                ) {
                    providers.forEachIndexed { idx, row ->
                        ProtoProviderUsageRow(row, showDivider = idx < providers.lastIndex)
                    }
                }
                InfinitySettingsSection(
                    title = "按模型",
                    footer = "轻点任意模型可设置自定义单价覆盖",
                    typographicFooter = true,
                ) {
                    models.forEachIndexed { idx, row ->
                        ProtoModelUsageRow(row, showDivider = idx < models.lastIndex)
                    }
                }
            }
        }
    }
}

@Preview(
    name = "2. 浅色筛选态与自定义单价抽屉",
    widthDp = 412,
    heightDp = 980,
    showBackground = true,
)
@Composable
fun UsageMonitorPricingSheetAndLightPreview() {
    UsageMonitorProtoTheme(dark = false) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinitySettingsSection(title = "按提供商") {
                ProtoProviderUsageRow(
                    ProtoProviderRow("or", "OpenRouter", "openrouter", "3 个模型 · 缓存 92.8%", "143.6M", "$3.00", selected = true),
                    showDivider = true,
                )
                ProtoProviderUsageRow(
                    ProtoProviderRow("gg", "Google AI Studio", "gemini-3.8-flash", "2 个模型 · 缓存 96.5%", "392.2K", "$0.062"),
                    showDivider = false,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "按模型 · OpenRouter",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.primary,
                    maxLines = 1,
                )
                InfinityButton(
                    text = "清除筛选",
                    onClick = {},
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Close,
                )
            }
            InfinitySettingsGroup {
                ProtoModelUsageRow(
                    ProtoModelRow("DeepSeek V4.1 Flash", null, "缓存 92.4%", "入 133.6M · 出 824.6K", "134.4M", "$1.67"),
                    showDivider = true,
                )
                ProtoModelUsageRow(
                    ProtoModelRow("GLM-5.3-Flash", null, "缓存 99.1%", "入 8.6M · 出 21.7K", "8.6M", "$0.28"),
                    showDivider = false,
                )
            }
            Spacer(Modifier.height(4.dp))
            ProtoPricingEditorSheetCard(
                modelName = "DeepSeek V4.1 Flash",
                providerName = "OpenRouter",
                sourceSummary = "当前来源：模型目录 · 美元 / 百万 Token",
                inputPrice = "0.12",
                outputPrice = "0.48",
                cacheReadPrice = "0.0024",
                cacheWritePrice = "",
                hasCustomOverride = true,
            )
        }
    }
}

@Preview(
    name = "3. 窄屏 1.15x 模型编辑参考定价与明细防裁切",
    widthDp = 360,
    heightDp = 760,
    fontScale = 1.15f,
    showBackground = true,
)
@Composable
fun UsageMonitorModelEditorAndNarrowPreview() {
    UsageMonitorProtoTheme(dark = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProtoModelEditorPricingSection()
            InfinitySettingsSection(
                title = "窄屏 1.15x 明细防裁切校验",
                footer = "轻点任意模型可自定义单价",
                typographicFooter = true,
            ) {
                ProtoProviderUsageRow(
                    ProtoProviderRow("gg", "Google AI Studio", "gemini-3.8-flash", "2 个模型 · 缓存 96.5%", "392.2K", "$0.062"),
                    showDivider = true,
                )
                ProtoModelUsageRow(
                    ProtoModelRow("DeepSeek V4.1 Flash", "OpenRouter", "缓存 92.4%", "入 133.6M · 出 824.6K", "134.4M", "$1.67", isCustomPricing = true),
                    showDivider = true,
                )
                ProtoModelUsageRow(
                    ProtoModelRow("Gemini 3.5 Flash Lite", "Google AI Studio", null, "入 60.0K · 出 1.4K", "61.4K", "设置定价", pricingMissing = true),
                    showDivider = false,
                )
            }
        }
    }
}
