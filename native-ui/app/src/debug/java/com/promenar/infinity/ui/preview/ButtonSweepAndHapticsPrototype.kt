package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.common.resolveInfinityButtonSpec
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

private fun sweepProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
    pureBlack = true,
    hapticsEnabled = true,
    statusHapticsEnabled = true,
)

// ============================================================================
// Board 1: 全站手写扁平 MD3 按钮扫尾对比（Before vs After 方案 C）
// ============================================================================

@Preview(name = "01 按钮扫尾对比 · 暗夜", showBackground = true, widthDp = 430, heightDp = 1340)
@Composable
fun ButtonSweepComparisonDarkPreview() = ButtonSweepComparisonBoard(dark = true)

@Preview(name = "01 按钮扫尾对比 · 浅色", showBackground = true, widthDp = 430, heightDp = 1340)
@Composable
fun ButtonSweepComparisonLightPreview() = ButtonSweepComparisonBoard(dark = false)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ButtonSweepComparisonBoard(dark: Boolean) {
    InfinityTheme(darkTheme = dark, preferences = sweepProtoPrefs(dark)) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors
        val bg = if (dark) InfinityPureBlack else scheme.background

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (dark) "全站扁平 MD3 按钮扫尾 · 方案 C 对照" else "全站扁平 MD3 按钮扫尾 · 浅色对照",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onBackground,
                )
                Text(
                    text = "核查全仓 803 文件检出 13 高优 + 17 中优 + 1 处旧芯片重载；以下呈现核心组件替换前后对比。",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            // 区块 01：输入浮岛发送 / 停止 / 错误圆形按钮
            ProtoCompareSection(
                kicker = "01 · 输入浮岛发送 / 停止 / 错误按钮（ChatScreen.kt）",
                note = "保留 40dp 布局、长按排队菜单、排队外环与图标变形动画，仅将扁平纯色圆壳升级为方案 C 光轨。",
            ) {
                CompareLabelRow("现状（扁平 MD3 实色圆）", isAfter = false)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.XLarge)
                        .background(if (dark) InfinityObsidianSolidContainer else scheme.surfaceContainerLow)
                        .border(0.75.dp, if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant, InfinityShapeTokens.XLarge)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProtoSendStateChip("空闲禁用") {
                        LegacyFlatSendCircle(kind = 0, enabled = false)
                    }
                    ProtoSendStateChip("可发送") {
                        LegacyFlatSendCircle(kind = 0, enabled = true)
                    }
                    ProtoSendStateChip("生成停止") {
                        LegacyFlatSendCircle(kind = 1, enabled = true, queued = true)
                    }
                    ProtoSendStateChip("错误态") {
                        LegacyFlatSendCircle(kind = 2, enabled = true)
                    }
                }

                CompareLabelRow("改后（方案 C 黑曜石微光圆钮）", isAfter = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.XLarge)
                        .background(if (dark) InfinityObsidianSolidContainer else scheme.surfaceContainerLow)
                        .border(0.75.dp, if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant, InfinityShapeTokens.XLarge)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProtoSendStateChip("空闲禁用") {
                        PlanCSendCircle(kind = 0, enabled = false)
                    }
                    ProtoSendStateChip("可发送") {
                        PlanCSendCircle(kind = 0, enabled = true)
                    }
                    ProtoSendStateChip("生成停止") {
                        PlanCSendCircle(kind = 1, enabled = true, queued = true)
                    }
                    ProtoSendStateChip("错误态") {
                        PlanCSendCircle(kind = 2, enabled = true)
                    }
                }
            }

            // 区块 02：SSH / 钥匙串弹窗底栏 & 全宽破坏性操作条
            ProtoCompareSection(
                kicker = "02 · 弹窗底栏「保存/确认」与全宽破坏性按钮（SSH / 钥匙串 / 服务商 / SFTP）",
                note = "消除手写 Surface(primary) 亮蓝实心块与无描边 errorContainer 扁平条。",
            ) {
                CompareLabelRow("现状（手写扁平 Surface）", isAfter = false)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityPillButton(text = "取消", onClick = {}, modifier = Modifier.weight(1f))
                    Surface(
                        onClick = {},
                        shape = CircleShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("保存", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Surface(
                    shape = InfinityShapeTokens.Large,
                    color = scheme.errorContainer.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = scheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("删除提供商", style = MaterialTheme.typography.labelLarge, color = scheme.error)
                    }
                }

                CompareLabelRow("改后（方案 C 主钮 + 加载态 + 破坏性次钮）", isAfter = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityPillButton(text = "取消", onClick = {}, modifier = Modifier.weight(1f))
                    InfinityButton(
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Large,
                        modifier = Modifier.weight(1f),
                    ) {
                        val contentTint = androidx.compose.material3.LocalContentColor.current
                        InfinityCircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = contentTint,
                            trackColor = contentTint.copy(alpha = 0.28f),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("保存中", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityButton(
                        text = "删除提供商",
                        onClick = {},
                        variant = InfinityButtonVariant.DestructiveSurface,
                        size = InfinityButtonSize.Large,
                        icon = Icons.Rounded.DeleteOutline,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = "移出列表",
                        onClick = {},
                        variant = InfinityButtonVariant.DestructiveSurface,
                        size = InfinityButtonSize.Large,
                        icon = Icons.Rounded.LinkOff,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 区块 03：筛选胶囊、顶栏角标圆钮与紧凑动作胶囊
            ProtoCompareSection(
                kicker = "03 · 模型/传输筛选胶囊、顶栏角标圆钮与紧凑动作胶囊",
                note = "统一 ProviderModelsFilterRow、TransferFilterChipPill、RemoteTransferHeaderButton 及导入/播控/范围/热词。",
            ) {
                CompareLabelRow("现状（扁平实蓝筛选胶囊 + 扁平灰圆角标）", isAfter = false)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = CircleShape, color = scheme.primary) {
                        Text(
                            "全部 441",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Surface(shape = CircleShape, color = scheme.surfaceContainerHigh.copy(alpha = 0.72f)) {
                        Text(
                            "推理 328",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    BadgedBox(badge = { Badge { Text("2") } }) {
                        Surface(shape = CircleShape, color = scheme.surfaceContainerHigh, modifier = Modifier.size(34.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                CompareLabelRow("改后（方案 C 光轨筛选芯片 + 光轨角标圆钮 + 紧凑动作）", isAfter = true)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityFilterChip(selected = true, onClick = {}, label = { Text("全部 441") }, shape = CircleShape)
                    InfinityFilterChip(selected = false, onClick = {}, label = { Text("推理 328") }, shape = CircleShape)
                    InfinityFilterChip(
                        selected = false,
                        onClick = {},
                        label = { Text("黑曜石热词") },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgedBox(badge = { Badge { Text("2") } }) {
                        PlanCSurfaceCircleAction(sizeDp = 34) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                    InfinityButton(
                        text = "导入模型",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Add,
                    )
                    InfinityButton(
                        text = "播放",
                        onClick = {},
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.PlayArrow,
                    )
                    InfinityButton(
                        text = "当前目录",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        trailingIcon = Icons.Rounded.ArrowDropDown,
                    )
                    InfinityButton(
                        text = "排队 3",
                        onClick = {},
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        trailingIcon = Icons.Rounded.KeyboardArrowDown,
                    )
                }
                Text(
                    text = "注：所有组件 100% 零实时高斯模糊；中优 17 处（预览浮层、头像工具、画笔粗细、终端按键、采样预设等）同步归口。",
                    style = MaterialTheme.typography.labelSmall,
                    color = domain.info,
                )
            }
        }
    }
}

@Composable
private fun ProtoCompareSection(
    kicker: String,
    note: String,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Large)
            .background(if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest)
            .obsidianTopGlint(if (dark) InfinityPureWhite.copy(alpha = 0.14f) else Color.Transparent, cornerRadius = 16.dp)
            .border(0.8.dp, if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.7f), InfinityShapeTokens.Large)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(kicker, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface)
            Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        content()
    }
}

@Composable
private fun CompareLabelRow(label: String, isAfter: Boolean) {
    val domain = MaterialTheme.infinityDomainColors
    val tint = if (isAfter) domain.success else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(tint))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = tint,
        )
    }
}

@Composable
private fun ProtoSendStateChip(caption: String, button: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        button()
        Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LegacyFlatSendCircle(kind: Int, enabled: Boolean, queued: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val bg = when {
        kind == 2 -> scheme.error
        kind == 1 || enabled -> scheme.primary
        else -> scheme.surfaceContainerHighest
    }
    val fg = when {
        kind == 2 -> scheme.onError
        kind == 1 || enabled -> scheme.onPrimary
        else -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
        if (queued) {
            InfinityCircularProgressIndicator(
                progress = { 0.68f },
                modifier = Modifier.requiredSize(46.dp),
                strokeWidth = 2.dp,
            )
        }
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(bg),
            contentAlignment = Alignment.Center,
        ) {
            when (kind) {
                1 -> Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(fg))
                2 -> Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                else -> Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun PlanCSendCircle(kind: Int, enabled: Boolean, queued: Boolean = false) {
    val variant = when (kind) {
        2 -> InfinityButtonVariant.Destructive
        else -> InfinityButtonVariant.Primary
    }
    val activeEnabled = kind != 0 || enabled
    val spec = resolveInfinityButtonSpec(variant = variant, enabled = activeEnabled)
    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
        if (queued) {
            InfinityCircularProgressIndicator(
                progress = { 0.68f },
                modifier = Modifier.requiredSize(46.dp),
                strokeWidth = 2.dp,
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .drawWithCache {
                    val brush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
                    onDrawBehind { drawRect(brush = brush) }
                }
                .obsidianTopGlint(spec.topGlint, cornerRadius = 20.dp, strokeWidth = spec.topGlintWidth)
                .border(spec.borderWidth, spec.borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            when (kind) {
                1 -> Box(Modifier.size(13.dp).clip(RoundedCornerShape(3.dp)).background(spec.content))
                2 -> Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = spec.content, modifier = Modifier.size(20.dp))
                else -> Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = spec.content, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun PlanCSurfaceCircleAction(sizeDp: Int, content: @Composable () -> Unit) {
    val spec = resolveInfinityButtonSpec(variant = InfinityButtonVariant.Surface, enabled = true)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .drawWithCache {
                val brush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
                onDrawBehind { drawRect(brush = brush) }
            }
            .obsidianTopGlint(spec.topGlint, cornerRadius = (sizeDp / 2).dp, strokeWidth = spec.topGlintWidth)
            .border(spec.borderWidth, spec.borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides spec.content) {
            content()
        }
    }
}

// ============================================================================
// Board 2: 「外观 → 触感」线性马达精细触感与流式打字感设置原型
// ============================================================================

@Preview(name = "02 触感设置原型 · 暗夜", showBackground = true, widthDp = 412, heightDp = 1120)
@Composable
fun HapticsSettingsLinearMotorDarkPreview() = HapticsSettingsProtoBoard(dark = true)

@Preview(name = "02 触感设置原型 · 浅色", showBackground = true, widthDp = 412, heightDp = 1120)
@Composable
fun HapticsSettingsLinearMotorLightPreview() = HapticsSettingsProtoBoard(dark = false)

@Preview(name = "02 触感设置原型 · 360dp 大字号", showBackground = true, widthDp = 360, heightDp = 1400, fontScale = 1.25f)
@Composable
fun HapticsSettingsLinearMotorNarrowPreview() = HapticsSettingsProtoBoard(dark = true)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HapticsSettingsProtoBoard(dark: Boolean) {
    InfinityTheme(darkTheme = dark, preferences = sweepProtoPrefs(dark)) {
        val scheme = MaterialTheme.colorScheme
        val bg = if (dark) InfinityPureBlack else scheme.background

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "外观 → 触感（X/Z 轴线性马达精细触感）",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onBackground,
                )
                Text(
                    text = "基于 Android 12+ 原生 VibrationEffect.Composition 驱动线性马达；支持逐项手动关闭与现场试振。",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            InfinitySettingsSection(
                title = "触感",
                footer = "跟随系统触摸振动开关；无线性马达硬件时自动回退系统标准触感。长回复指超过 10 秒。",
                bottomSpacing = 0.dp,
            ) {
                SettingsToggle(
                    title = "触感反馈",
                    description = "点按、切换、发送、审批与复制时振动",
                    checked = true,
                    onCheckedChange = {},
                    descriptionMaxLines = 2,
                )
                SettingsToggle(
                    title = "线性马达精细波形",
                    description = "组合多段脉冲，区分轻点、主操作、删除与提醒手感",
                    checked = true,
                    onCheckedChange = {},
                    descriptionMaxLines = 2,
                )
                SettingsToggle(
                    title = "流式回复打字触感",
                    description = "回复实时输出时轻柔高频微振，自动限频且长输出防疲劳",
                    checked = true,
                    onCheckedChange = {},
                    descriptionMaxLines = 2,
                )
                SettingsToggle(
                    title = "状态提醒",
                    description = "待审批、长回复完成、失败或悬浮提示时提醒",
                    checked = true,
                    onCheckedChange = {},
                    descriptionMaxLines = 2,
                )

                // 紧凑内嵌「手感试振」行（零空腹，真机点按即时体会各组合波形差异）
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.55f),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "试振不同手感",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "LRA 多原语就绪",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                            color = scheme.primary,
                            maxLines = 1,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityButton(text = "轻点", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact)
                        InfinityButton(text = "主操作", onClick = {}, variant = InfinityButtonVariant.AccentSurface, size = InfinityButtonSize.Compact)
                        InfinityButton(text = "审批提醒", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact)
                        InfinityButton(text = "流式打字", onClick = {}, variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact)
                    }
                }
            }

            // 13 档线性马达组合波形谱系说明卡（供评审对照，不进入正式设置页）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(InfinityShapeTokens.Large)
                    .background(if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest)
                    .border(0.8.dp, if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.65f), InfinityShapeTokens.Large)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                    Text(
                        text = "线性马达原语组合谱系（仅原型对照）",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HapticPatternLine("TAP / STEP", "LOW_TICK 0.30", "次级按钮、刻度滑块、步进器")
                HapticPatternLine("PRIMARY_ACTION", "CLICK 0.55 + 16ms + TICK 0.35", "发送、保存、录音启停主钮")
                HapticPatternLine("TOGGLE ON/OFF", "LOW_TICK→CLICK / TICK→LOW_TICK", "开关拨动升/降双音")
                HapticPatternLine("DESTRUCTIVE", "THUD 0.68 + 38ms + LOW_TICK 0.48", "删除、清空、移出确认")
                HapticPatternLine("ATTENTION", "QUICK_RISE → CLICK → CLICK", "待审批三连轻叩")
                HapticPatternLine("COMPLETED / FAIL", "RISE→CLICK→THUD / 三重沉振", "长回复完成与失败区分")
                HapticPatternLine("STREAM_TICK", "LOW_TICK 0.14–0.22（≥50ms 限频）", "流式打字感，15s 自动防疲劳")
            }
        }
    }
}

@Composable
private fun HapticPatternLine(name: String, recipe: String, usage: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Small)
            .background(if (MaterialTheme.infinityDomainColors.isDark) InfinityObsidianDialogChip else scheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.SemiBold),
                color = scheme.primary,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = recipe,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace, fontSize = 10.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(text = usage, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
