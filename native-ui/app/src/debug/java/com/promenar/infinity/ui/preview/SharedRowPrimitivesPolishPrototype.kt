package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityConfirmDialogCard
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityOptionIconBadge
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/**
 * 隔离高保真原型：5 项底层公共原语修复 + 官方单选卡原语 `InfinityChoiceOptionCard`。
 *
 * 重点验证 OPPO Find N5 外屏（351dp）默认字号与 1.3x 大字号、中英文双主题下：
 * 1. `InfinitySettingsRowLayout` + `InfinityStepperSetting` + `UniformRowHeight`：同组全部严格 64dp 等高、单行渐隐横滑，消除 64/76/84dp 参差；
 * 2. `InfinityOptionItem`：默认单行标题/副标题 + 固定 20dp 右侧对勾占位（点选零缩宽抖动）；
 * 3. `InfinityChoiceOptionCard`：全站统一单选卡原语（内联图标 + 通栏单行元数据 + 右置单选圆钮）；
 * 4. `InfinityConfirmDialog`：默认采用 `usePlatformDefaultWidth = false` + 24dp 边距（上限 360dp），351dp 外屏释放至 303dp 宽。
 *
 * 原型版本：row-primitives-hard-gate-v1
 */
@Preview(name = "01 N5外屏351dp 设置组+步进器+选项行 深中", widthDp = 351, heightDp = 760, locale = "zh-rCN")
@Composable
fun SharedPrimitivesProto_01_OuterDarkZh() {
    PrimitivesProtoFrame(InfinityThemeMode.DARK) {
        InfinitySettingsSection(title = "运行策略（5 行同组严格等高 64dp）") {
            ProtoSettingsRow(
                icon = Icons.Rounded.Speed,
                title = "单次最大轮次",
                subtitle = "单条消息内最多连续执行轮次",
                trailingText = "30 轮",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoSettingsRow(
                icon = Icons.Rounded.Tune,
                title = "上下文窗口阈值",
                subtitle = "超过阈值后自动压缩较早轮次",
                trailingText = "80%",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoStepperRow(
                icon = Icons.Rounded.Repeat,
                title = "重复调用上限",
                subtitle = "相同工具与参数连续重复时暂停",
                value = "3 次",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoStepperRow(
                icon = Icons.Rounded.Refresh,
                title = "断流自动重试",
                subtitle = "断网、超时或限流时重发，0 为关闭",
                value = "2 次",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoSettingsRow(
                icon = Icons.Rounded.Shield,
                title = "重置高危审批授权",
                subtitle = "清空本会话已记住的临时放行",
                trailingText = null,
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "选项面板（固定 20dp 勾位 + 单行等高）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
        BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
            ProtoOptionItem(
                icon = Icons.Rounded.Palette,
                title = "柔和配色",
                subtitle = "克制低饱和强调色，适合长时间阅读",
                selected = false,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoOptionItem(
                icon = Icons.Rounded.AutoAwesome,
                title = "鲜活配色",
                subtitle = "高对比主题主色，操作焦点与徽章更突出",
                selected = true,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoOptionItem(
                icon = Icons.Rounded.Tune,
                title = "中性极简",
                subtitle = "低彩度冷灰中性层次，减少界面色块干扰",
                selected = false,
            )
        }
    }
}

@Preview(name = "02 N5外屏351dp 1.3x大字 设置组+单选卡 深中", widthDp = 351, heightDp = 820, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun SharedPrimitivesProto_02_OuterDarkZhLargeFont() {
    PrimitivesProtoFrame(InfinityThemeMode.DARK) {
        InfinitySettingsSection(title = "1.3× 大字号同组严格单行等高") {
            ProtoSettingsRow(
                icon = Icons.Rounded.Speed,
                title = "单次最大执行轮次上限",
                subtitle = "单条消息内最多连续执行轮次",
                trailingText = "30 轮",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoStepperRow(
                icon = Icons.Rounded.Repeat,
                title = "重复调用上限",
                subtitle = "相同工具与参数连续重复时暂停",
                value = "3 次",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ProtoStepperRow(
                icon = Icons.Rounded.Refresh,
                title = "断流自动重试",
                subtitle = "断网、超时或限流时重发，0 为关闭",
                value = "2 次",
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "统一单选卡原语 InfinityChoiceOptionCard",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProtoChoiceOptionCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "仅本次对话生效",
                segments = listOf("独立检索范围", "不影响全局"),
                selected = true,
            )
            ProtoChoiceOptionCard(
                icon = Icons.Rounded.Shield,
                title = "遵循智能体默认",
                segments = listOf("自动同步上限", "跨会话复用"),
                selected = false,
            )
            ProtoChoiceOptionCard(
                icon = Icons.Rounded.Tune,
                title = "暂不挂载外部资料",
                segments = listOf("仅使用本会话上下文"),
                selected = false,
            )
        }
    }
}

@Preview(name = "03 351dp外屏 浅英1.3x 确认弹窗303dp宽", widthDp = 351, heightDp = 640, locale = "en", fontScale = 1.3f)
@Composable
fun SharedPrimitivesProto_03_OuterLightEnConfirmDialog() {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = InfinityThemeMode.LIGHT,
            colorSource = InfinityColorSource.INFINITY,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFE7ECF2))
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfinityConfirmDialogCard(
                title = "Switch scope?",
                message = "",
                messageSegments = listOf("3 mounted sources", "Read-only"),
                confirmText = "Apply",
                cancelText = "Cancel",
                onConfirm = {},
                onCancel = {},
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtoChoiceOptionCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Keep current mounts",
                        segments = listOf("Auto-backed up", "AI searchable"),
                        selected = true,
                    )
                    ProtoChoiceOptionCard(
                        icon = Icons.Rounded.Shield,
                        title = "Reset to agent default",
                        segments = listOf("Shared scope", "Instant apply"),
                        selected = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimitivesProtoFrame(
    mode: InfinityThemeMode,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = mode,
            colorSource = InfinityColorSource.INFINITY,
        ),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ProtoSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingText: String?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.RowTwoLineVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(InfinitySpacing.RowIconSize + InfinitySpacing.RowIconGap),
            contentAlignment = Alignment.CenterStart,
        ) {
            Icon(icon, null, Modifier.size(InfinitySpacing.RowIconSize), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.width(4.dp))
            }
            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProtoStepperRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.RowTwoLineVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(InfinitySpacing.RowIconSize + InfinitySpacing.RowIconGap),
            contentAlignment = Alignment.CenterStart,
        ) {
            Icon(icon, null, Modifier.size(InfinitySpacing.RowIconSize), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        InfinityInlineStepper(
            title = title,
            value = value,
            onDecrease = {},
            onIncrease = {},
        )
    }
}

@Composable
private fun ProtoOptionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.RowTwoLineVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(InfinitySpacing.RowIconSize + InfinitySpacing.RowIconGap),
            contentAlignment = Alignment.CenterStart,
        ) {
            InfinityOptionIconBadge(icon = icon, selected = selected)
        }
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        // 固定 20dp 尾部勾位：选中与未选中文字区宽度完全一致，杜绝点选瞬间跳行
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ProtoChoiceOptionCard(
    icon: ImageVector,
    title: String,
    segments: List<String>,
    selected: Boolean,
    destructive: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = if (destructive) scheme.error else scheme.primary
    val containerColor = when {
        selected && destructive -> scheme.errorContainer.copy(alpha = 0.28f)
        selected -> scheme.primaryContainer.copy(alpha = 0.28f)
        else -> scheme.surfaceContainerLow
    }
    val borderColor = if (selected) accent else scheme.outlineVariant.copy(alpha = 0.6f)
    Surface(
        shape = InfinityShapeTokens.Field,
        color = containerColor,
        border = BorderStroke(if (selected) 1.dp else 0.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = {}, role = Role.RadioButton),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected || destructive) accent else scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (destructive && selected) scheme.error else scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        segments = segments,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) accent else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
