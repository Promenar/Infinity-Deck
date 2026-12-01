package com.promenar.infinity.ui.preview

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLoadingIndicator
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.LoadingSize
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityCustomShapes
import com.promenar.infinity.ui.theme.InfinityIceBlueSeed
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityObsidianMenuSelected
import com.promenar.infinity.ui.theme.InfinityObsidianSolidChip
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPresetColors
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether

/**
 * Infinity Deck 设计系统活体组件陈列馆与多形态页面原型（隔离于 debug 源码）。
 *
 * 包含 4 套标准评审展板：
 * 1. Foundations：四级黑曜石纵深、11 枚主色种子、领域/信号色、字体层级与防倒挂对照、间距与圆角标尺；
 * 2. Components：方案 C 按钮 7 变体 × 3 尺寸、分段滑块、滑块/开关、4 级状态条与悬浮通知胶囊、无框页脚设置组；
 * 3. Page Shell：折叠屏内屏三栏 vs 外屏竖屏窄栏（360dp / 1.25x 大字号）高保真页面拼板；
 * 4. Phase 2 Candidates：表单输入框、筛选芯片与进度条的 MD3 现状 vs Infinity 光轨候选风格对比原型。
 */
private fun catalogPrefs(dark: Boolean): InfinityThemePreferences = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityIceBlueSeed.value.toLong(),
    pureBlack = dark,
)

@Composable
private fun CatalogCanvas(dark: Boolean, title: String, subtitle: String, content: @Composable () -> Unit) {
    InfinityTheme(darkTheme = dark, preferences = catalogPrefs(dark)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(InfinitySpacing.Large),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "INFINITY DECK DESIGN SYSTEM · v1.0",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                    color = scheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = scheme.onSurface,
                )
                Text(
                    text = subtitle.keepCjkTailTogether(),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}

@Composable
private fun CatalogBlock(
    heading: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val container = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest
    val border = if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.56f)
    val glint = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else Color.Transparent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Large)
            .background(container)
            .obsidianTopGlint(glint, cornerRadius = 16.dp)
            .border(1.dp, border, InfinityShapeTokens.Large)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
        )
        content()
    }
}

// ============================================================================
// Board 1: Foundations（表面阶梯 · 色彩 · 排版与防倒挂 · 间距圆角）
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoundationsBoard(dark: Boolean) {
    CatalogCanvas(
        dark = dark,
        title = if (dark) "基础视觉令牌 · 黑曜石暗夜" else "基础视觉令牌 · 云白浅色",
        subtitle = "四级黑曜石表面纵深、预设主色种子、字体防倒挂层级与 4dp 间距标尺",
    ) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        CatalogBlock("01 · 四级表面纵深阶梯（Surface Elevation）") {
            val levels = if (dark) {
                listOf(
                    Triple("L0 画布", InfinityPureBlack, "#000000"),
                    Triple("L1 面板", InfinityObsidianSolidContainer, "#070709"),
                    Triple("L2 弹窗", InfinityObsidianDialogContainer, "#0A0B0F"),
                    Triple("L3 菜单", InfinityObsidianMenuContainer, "#0E1016"),
                )
            } else {
                listOf(
                    Triple("L0 页面", scheme.background, "bg"),
                    Triple("L1 低阶", scheme.surfaceContainerLow, "low"),
                    Triple("L2 卡片", scheme.surfaceContainerLowest, "#FFFFFF"),
                    Triple("L3 容器", scheme.surfaceContainerHigh, "high"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                levels.forEach { (label, color, tag) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(InfinityShapeTokens.Medium)
                            .background(color)
                            .obsidianTopGlint(
                                if (dark) InfinityPureWhite.copy(alpha = 0.16f) else Color.Transparent,
                                cornerRadius = 12.dp,
                            )
                            .border(
                                1.dp,
                                if (dark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.6f),
                                InfinityShapeTokens.Medium,
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
                        Text(
                            tag,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        CatalogBlock("02 · 11 预设主色种子与领域语义色") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfinityPresetColors.forEachIndexed { idx, seed ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(InfinityShapeTokens.Small)
                            .background(seed)
                            .then(
                                if (idx == 0) Modifier.border(1.5.dp, scheme.onSurface, InfinityShapeTokens.Small)
                                else Modifier,
                            ),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SemanticColorChip("成功", domain.success, Modifier.weight(1f))
                SemanticColorChip("警示", domain.warning, Modifier.weight(1f))
                SemanticColorChip("信息", domain.info, Modifier.weight(1f))
                SemanticColorChip("错误", domain.ragError, Modifier.weight(1f))
            }
        }

        CatalogBlock("03 · 字号层级与防倒挂规范") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("headlineMedium · 20sp 主标题", style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface)
                Text("titleMedium · 16sp Medium 列表与卡片标题", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text("titleSmall · 14sp Medium 紧凑卡片标题下限", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                Text("bodySmall · 13sp Normal 说明文字永远不大于上方标题", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(
                    "JetBrains Mono NL · tnum 0/13 · 951 ms · sha256: 5aa2981a",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.primary,
                )
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(InfinityShapeTokens.Medium)
                    .background(domain.warning.copy(alpha = if (dark) 0.12f else 0.08f))
                    .border(0.8.dp, domain.warning.copy(alpha = 0.38f), InfinityShapeTokens.Medium)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = domain.warning, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "海外服务建议配合代理",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                    )
                    Text(
                        "将自动走内置或系统代理",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                InfinityButton(
                    text = "内置代理",
                    onClick = {},
                    variant = InfinityButtonVariant.AccentSurface,
                    size = InfinityButtonSize.Compact,
                    accentOverride = domain.warning,
                )
            }
        }

        CatalogBlock("04 · 4dp 间距标尺与语义圆角") {
            val spaces = listOf("XS 4dp" to 20.dp, "SM 8dp" to 40.dp, "MD 12dp" to 60.dp, "LG 16dp" to 80.dp, "Section 24dp" to 120.dp)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                spaces.forEach { (name, w) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            name,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.width(86.dp),
                        )
                        Box(
                            modifier = Modifier
                                .width(w)
                                .height(8.dp)
                                .clip(InfinityShapeTokens.XSmall)
                                .background(scheme.primary.copy(alpha = 0.72f)),
                        )
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RadiusTokenPill("XS 4dp", InfinityShapeTokens.XSmall)
                RadiusTokenPill("SM 8dp", InfinityShapeTokens.Small)
                RadiusTokenPill("MD 12dp", InfinityShapeTokens.Medium)
                RadiusTokenPill("LG 16dp", InfinityShapeTokens.Large)
                RadiusTokenPill("XL 24dp", InfinityShapeTokens.XLarge)
                RadiusTokenPill("Pill", CircleShape)
            }
        }
    }
}

@Composable
private fun SemanticColorChip(label: String, color: Color, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(InfinityShapeTokens.Small)
            .background(color.copy(alpha = 0.14f))
            .border(0.8.dp, color.copy(alpha = 0.42f), InfinityShapeTokens.Small)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun RadiusTokenPill(label: String, shape: androidx.compose.ui.graphics.Shape) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(shape)
            .background(scheme.primary.copy(alpha = 0.12f))
            .border(1.dp, scheme.primary.copy(alpha = 0.48f), shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace), color = scheme.onSurface)
    }
}

// ============================================================================
// Board 2: Components（方案 C 按钮 · 滑块分段 · 通知胶囊与状态条 · 设置无框页脚）
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComponentsBoard(dark: Boolean) {
    CatalogCanvas(
        dark = dark,
        title = if (dark) "活体组件陈列馆 · 暗夜" else "活体组件陈列馆 · 浅色",
        subtitle = "100% 生产组件真实渲染：方案 C 光轨按钮、分段滑块、悬浮通知与无框页脚分组",
    ) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        CatalogBlock("01 · 方案 C 按钮 7 变体 × 图标按钮 × 自适应胶囊行") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(text = "主行动", onClick = {}, variant = InfinityButtonVariant.Primary, icon = Icons.Rounded.AutoAwesome)
                InfinityButton(text = "强调次钮", onClick = {}, variant = InfinityButtonVariant.AccentSurface)
                InfinityButton(text = "中性次钮", onClick = {}, variant = InfinityButtonVariant.Surface)
                InfinityButton(text = "描边按钮", onClick = {}, variant = InfinityButtonVariant.Outline)
                InfinityButton(text = "轻量有界", onClick = {}, variant = InfinityButtonVariant.Subtle)
                InfinityButton(text = "确认删除", onClick = {}, variant = InfinityButtonVariant.Destructive, icon = Icons.Rounded.DeleteOutline)
                InfinityButton(text = "危险次钮", onClick = {}, variant = InfinityButtonVariant.DestructiveSurface)
                InfinityButton(text = "已禁用", onClick = {}, variant = InfinityButtonVariant.Primary, enabled = false)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfinityButton(text = "Compact", onClick = {}, variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact)
                InfinityIconButton(onClick = {}, variant = InfinityIconButtonVariant.Primary, size = InfinityIconButtonSize.Standard, contentDescription = "新建") {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                InfinityIconButton(onClick = {}, variant = InfinityIconButtonVariant.Surface, size = InfinityIconButtonSize.Standard, contentDescription = "刷新") {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                InfinityIconButton(onClick = {}, variant = InfinityIconButtonVariant.Outline, size = InfinityIconButtonSize.Standard, contentDescription = "设置") {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                InfinityIconButton(onClick = {}, variant = InfinityIconButtonVariant.DestructiveSurface, size = InfinityIconButtonSize.Standard, contentDescription = "移除") {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
                InfinityPillButton(text = "拒绝本次", onClick = {}, tone = InfinityPillTone.NEUTRAL)
                InfinityPillButton(text = "批准执行", onClick = {}, tone = InfinityPillTone.PRIMARY, icon = Icons.Rounded.Check)
            }
        }

        CatalogBlock("02 · 分段滑块、连续滑块与通知胶囊 / 状态条") {
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment("all", "全部", count = 441),
                    InfinitySegment("reason", "推理", count = 334),
                    InfinitySegment("chat", "对话", count = 107),
                ),
                selected = "all",
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
            InfinitySlider(value = 0.65f, onValueChange = {}, modifier = Modifier.fillMaxWidth())
            NoticeSpecimenCapsule(
                message = "连接正常 · 951 ms 延迟",
                accent = domain.success,
                icon = Icons.Rounded.CheckCircle,
            )
            InfinityStatusStrip(
                kind = InfinityStatusKind.Warning,
                message = "当前工作区尚未建立索引，检索结果仅覆盖文件名。",
                action = {
                    InfinityButton(
                        text = "重建",
                        onClick = {},
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        accentOverride = domain.warning,
                    )
                },
            )
        }

        InfinitySettingsSection(
            title = "无框页脚设置分组（typographicFooter = true）",
            footer = "开启毛玻璃材质后，内部按钮自动感知外框材质并切为透膜底，零二次实时模糊开销。",
            bottomSpacing = 0.dp,
        ) {
            InfinitySettingsItem(
                icon = Icons.Rounded.Palette,
                title = "外观与聊天壁纸",
                subtitle = "黑曜石暗夜 · 冰蓝 · 极夜流光",
                showChevron = true,
                onClick = {},
            )
            SettingsToggle(
                icon = Icons.Rounded.AutoAwesome,
                title = "厚玻璃环境光浸润",
                description = "235dp 内相邻毛玻璃切面感应生成光效",
                checked = true,
                onCheckedChange = {},
            )
        }
    }
}

@Composable
private fun NoticeSpecimenCapsule(message: String, accent: Color, icon: ImageVector) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val container = if (dark) InfinityObsidianSolidContainer else scheme.surfaceContainerLowest
    val border = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.58f)
    val topHi = if (dark) InfinityPureWhite.copy(alpha = 0.14f) else InfinityPureWhite.copy(alpha = 0.92f)
    val shape = RoundedCornerShape(24.dp)

    Surface(
        shape = shape,
        color = container,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, border),
        shadowElevation = 6.dp,
    ) {
        Box(Modifier.clip(shape)) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val hiPx = 18.dp.toPx().coerceAtMost(size.height)
                        val hiBrush = Brush.verticalGradient(
                            0f to topHi,
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = hiPx,
                        )
                        val glowBrush = Brush.radialGradient(
                            0f to accent.copy(alpha = if (dark) 0.20f else 0.11f),
                            0.58f to accent.copy(alpha = if (dark) 0.06f else 0.03f),
                            1f to Color.Transparent,
                            center = Offset(26.dp.toPx(), size.height / 2f),
                            radius = maxOf(size.height * 2.2f, 110.dp.toPx()),
                        )
                        onDrawBehind {
                            drawRect(brush = glowBrush)
                            drawRect(brush = hiBrush, size = Size(size.width, hiPx))
                        }
                    },
            )
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .padding(start = 10.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (dark) 0.18f else 0.12f))
                        .border(0.5.dp, accent.copy(alpha = if (dark) 0.30f else 0.24f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ============================================================================
// Board 3: Page Shell（多形态页面原型：折叠屏三栏 vs 外屏窄宽大字号）
// ============================================================================

@Composable
private fun PageShellBoard(wide: Boolean) {
    InfinityTheme(darkTheme = true, preferences = catalogPrefs(dark = true)) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(InfinityPureBlack),
        ) {
            if (wide) {
                // 左侧会话轨
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .fillMaxHeight()
                        .background(InfinityObsidianSolidContainer)
                        .border(0.5.dp, InfinityPureWhite.copy(alpha = 0.10f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("会话工作区", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Primary,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = "新建会话",
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Medium)
                            .background(InfinityObsidianMenuSelected)
                            .border(0.8.dp, scheme.primary.copy(alpha = 0.45f), InfinityShapeTokens.Medium)
                            .padding(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("设计系统视觉宪法", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("黑曜石光学规范 · 2 分钟前", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Medium)
                            .padding(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("SFTP 远端资产归档", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1)
                            Text("fnos:/home · 昨天", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant.copy(alpha = 0.7f), maxLines = 1)
                        }
                    }
                }
            }

            // 中央主聊天区
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(InfinityPureBlack),
            ) {
                // 顶栏（模拟毛玻璃熏黑条）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(InfinityObsidianSolidContainer)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "设计系统视觉宪法",
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Gemini 3.5 · 128K · 已挂载",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.16f))
                            .border(0.8.dp, scheme.primary.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "0/13",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InfinityMonospace,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.primary,
                            maxLines = 1,
                        )
                    }
                    InfinityIconButton(
                        onClick = {},
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = "打开检视器",
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                HorizontalDivider(color = InfinityPureWhite.copy(alpha = 0.10f), thickness = 0.75.dp)

                // 对话主体
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 用户气泡
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Box(
                            modifier = Modifier
                                .clip(InfinityCustomShapes.ChatBubbleUser)
                                .background(scheme.primary.copy(alpha = 0.16f))
                                .border(0.8.dp, scheme.primary.copy(alpha = 0.42f), InfinityCustomShapes.ChatBubbleUser)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                "核验全站按钮、圆角与毛玻璃表面，生成可执行设计系统归档。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                            )
                        }
                    }

                    // 黑曜石工具执行卡（L2 纵深 + obsidianTopGlint）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Large)
                            .background(InfinityObsidianDialogContainer)
                            .obsidianTopGlint(InfinityPureWhite.copy(alpha = 0.16f), cornerRadius = 16.dp)
                            .border(1.dp, InfinityPureWhite.copy(alpha = 0.12f), InfinityShapeTokens.Large)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Terminal, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                "扫描主题令牌与组件分布",
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "已完成 0:03",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InfinityMonospace,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = domain.success,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(InfinityShapeTokens.Medium)
                                .background(InfinityObsidianDialogChip)
                                .border(0.5.dp, InfinityPureWhite.copy(alpha = 0.08f), InfinityShapeTokens.Medium)
                                .padding(10.dp),
                        ) {
                            Text(
                                "UI 文件 765 · 内联裸色 0 · 方案 C 按钮全覆盖 · 91 类截图基线就绪",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfinityButton(
                                text = "完整结果",
                                onClick = {},
                                variant = InfinityButtonVariant.Outline,
                                size = InfinityButtonSize.Compact,
                            )
                            InfinityButton(
                                text = "打开目录",
                                onClick = {},
                                variant = InfinityButtonVariant.Subtle,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.FolderOpen,
                            )
                        }
                    }

                    Text(
                        "设计系统宪章、可视化 VI 大卡与 6 份特效参考实现已全部按规范归档。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                }

                // 底部熏黑输入浮岛
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.XLarge)
                            .background(InfinityObsidianSolidContainer)
                            .obsidianTopGlint(InfinityPureWhite.copy(alpha = 0.16f), cornerRadius = 24.dp)
                            .border(1.dp, scheme.primary.copy(alpha = 0.55f), InfinityShapeTokens.XLarge)
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "继续微调设计令牌或审阅 Phase 2 原型…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityButtonVariant.Primary.let { InfinityIconButtonVariant.Primary },
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = "发送",
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (wide) {
                // 右侧黑曜石检视器
                Column(
                    modifier = Modifier
                        .width(230.dp)
                        .fillMaxHeight()
                        .background(InfinityObsidianSolidContainer)
                        .border(0.5.dp, InfinityPureWhite.copy(alpha = 0.10f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("本次运行", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                        Text("FROSTED 78%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace), color = scheme.primary)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Medium)
                            .background(InfinityObsidianSolidChip)
                            .border(0.5.dp, InfinityPureWhite.copy(alpha = 0.08f), InfinityShapeTokens.Medium)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = domain.success, modifier = Modifier.size(15.dp))
                            Text("设计系统归档完成", style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
                        }
                        Text("6 份特效参考实现 · VI 交互大卡 · 4 套 Compose 展板", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.weight(1f))
                    InfinityLoadingIndicator(size = LoadingSize.SMALL)
                }
            }
        }
    }
}

// ============================================================================
// Board 4: Phase 2 候选风格化原型（输入框 · 筛选芯片 · 进度条）
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Phase2ControlsCandidateBoard(dark: Boolean) {
    CatalogCanvas(
        dark = dark,
        title = if (dark) "Phase 2 候选风格化对照 · 暗夜" else "Phase 2 候选风格化对照 · 浅色",
        subtitle = "现状原生 MD3 控件 vs 与方案 C 光轨同源的 Infinity 风格候选原语（待视觉确认后进入 Phase 2 替换）",
    ) {
        val scheme = MaterialTheme.colorScheme
        val domain = MaterialTheme.infinityDomainColors

        // 1. 表单输入框对比
        CatalogBlock("01 · 表单输入框（拟替换全站 69 处裸 OutlinedTextField）") {
            Text("现状：原生 MD3 线框（直角偏硬、暗色下与光轨按钮割裂）", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            OutlinedTextField(
                value = "https://openrouter.ai/api/v1",
                onValueChange = {},
                label = { Text("接口地址") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
            Text("候选：InfinityTextField（14dp 柔润凹槽 + 聚焦 1.2dp 主色光轨 + 顶缘微高光）", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
            ProtoInfinityTextField(
                label = "接口地址（常规态）",
                value = "https://openrouter.ai/api/v1",
                leadingIcon = Icons.Rounded.Key,
                focused = false,
                isError = false,
            )
            ProtoInfinityTextField(
                label = "API 密钥（聚焦光轨态）",
                value = "sk-or-v1-49a2••••••••8f1c",
                leadingIcon = Icons.Rounded.Key,
                focused = true,
                isError = false,
            )
            ProtoInfinityTextField(
                label = "模型标识（校验失败态）",
                value = "invalid/model-id",
                leadingIcon = Icons.Rounded.ErrorOutline,
                focused = false,
                isError = true,
                supportingText = "未在当前提供商目录中找到该模型",
            )
        }

        // 2. 筛选芯片对比
        CatalogBlock("02 · 筛选芯片（拟统一散落原生 FilterChip）") {
            Text("现状：原生 MD3 FilterChip", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = true, onClick = {}, label = { Text("支持推理") })
                FilterChip(selected = false, onClick = {}, label = { Text("免费模型") })
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
            Text("候选：InfinityChip（10dp 胶囊化小圆角 + 选中态方案 C 光轨底面）", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProtoInfinityChip(label = "支持推理 · 334", selected = true)
                ProtoInfinityChip(label = "视觉理解 · 128", selected = true)
                ProtoInfinityChip(label = "免费模型 · 42", selected = false)
                ProtoInfinityChip(label = "长上下文", selected = false)
            }
        }

        // 3. 进度指示器对比
        CatalogBlock("03 · 进度与加载指示器（拟统一 127 处原生进度条）") {
            Text("现状：原生 MD3 Linear / CircularProgressIndicator", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LinearProgressIndicator(progress = { 0.68f }, modifier = Modifier.weight(1f))
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
            Text("候选：InfinityProgressBar（6dp 黑曜石微轨 + 主色渐变填充）与微光点阵", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ProtoInfinityProgressBar(progress = 0.68f, modifier = Modifier.weight(1f))
                Text(
                    "68%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = InfinityMonospace,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.primary,
                )
                InfinityLoadingIndicator(size = LoadingSize.SMALL)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProtoInfinityProgressBar(progress = 1f, accent = domain.success, modifier = Modifier.weight(1f))
                Text("同步完成", style = MaterialTheme.typography.labelSmall, color = domain.success)
            }
        }
    }
}

@Composable
private fun ProtoInfinityTextField(
    label: String,
    value: String,
    leadingIcon: ImageVector,
    focused: Boolean,
    isError: Boolean,
    supportingText: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = RoundedCornerShape(14.dp)
    val accent = if (isError) scheme.error else scheme.primary
    val topFill = when {
        dark && focused -> lerp(InfinityObsidianSolidContainer, accent, 0.08f)
        dark -> InfinityObsidianSolidContainer
        focused -> lerp(scheme.surfaceContainerLowest, accent, 0.04f)
        else -> scheme.surfaceContainerLow
    }
    val bottomFill = if (dark) InfinityObsidianDialogChip else scheme.surfaceContainerLowest
    val borderColor = when {
        isError -> scheme.error.copy(alpha = 0.85f)
        focused -> accent.copy(alpha = 0.86f)
        dark -> InfinityPureWhite.copy(alpha = 0.16f)
        else -> scheme.outlineVariant.copy(alpha = 0.72f)
    }
    val borderWidth: Dp = if (focused || isError) 1.2.dp else 0.8.dp
    val glint = if (dark && focused) lerp(accent, InfinityPureWhite, 0.4f).copy(alpha = 0.45f)
    else if (dark) InfinityPureWhite.copy(alpha = 0.10f)
    else Color.Transparent

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                isError -> scheme.error
                focused -> accent
                else -> scheme.onSurfaceVariant
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .drawWithCache {
                    val bg = Brush.verticalGradient(listOf(topFill, bottomFill))
                    onDrawBehind { drawRect(brush = bg) }
                }
                .obsidianTopGlint(glint, cornerRadius = 14.dp, strokeWidth = 0.75.dp)
                .border(borderWidth, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = if (focused || isError) accent else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = if (isError) scheme.error else scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProtoInfinityChip(label: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val shape = RoundedCornerShape(10.dp)
    val topFill = when {
        selected && dark -> lerp(InfinityObsidianMenuSelected, scheme.primary, 0.28f)
        selected -> scheme.primary.copy(alpha = 0.14f)
        dark -> InfinityObsidianDialogChip
        else -> scheme.surfaceContainerLowest
    }
    val bottomFill = when {
        selected && dark -> lerp(InfinityObsidianDialogContainer, scheme.primary, 0.15f)
        selected -> scheme.primary.copy(alpha = 0.08f)
        dark -> InfinityObsidianDialogContainer
        else -> scheme.surfaceContainerLow
    }
    val borderColor = when {
        selected -> scheme.primary.copy(alpha = if (dark) 0.78f else 0.56f)
        dark -> InfinityPureWhite.copy(alpha = 0.14f)
        else -> scheme.outlineVariant.copy(alpha = 0.65f)
    }
    val contentColor = when {
        selected && dark -> lerp(scheme.primary, InfinityPureWhite, 0.45f)
        selected -> scheme.primary
        else -> scheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .clip(shape)
            .drawWithCache {
                val bg = Brush.verticalGradient(listOf(topFill, bottomFill))
                onDrawBehind { drawRect(bg) }
            }
            .obsidianTopGlint(
                if (selected && dark) scheme.primary.copy(alpha = 0.48f) else Color.Transparent,
                cornerRadius = 10.dp,
                strokeWidth = 0.7.dp,
            )
            .border(if (selected) 0.9.dp else 0.7.dp, borderColor, shape)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = contentColor, modifier = Modifier.size(14.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProtoInfinityProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val track = if (dark) InfinityObsidianSolidChip else scheme.surfaceContainerHigh
    val border = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.45f)
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(7.dp)
            .clip(CircleShape)
            .background(track)
            .border(0.5.dp, border, CircleShape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(clamped)
                .clip(CircleShape)
                .drawWithCache {
                    val brush = Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = 0.72f),
                            if (dark) lerp(accent, InfinityPureWhite, 0.28f) else accent,
                        ),
                    )
                    onDrawBehind { drawRect(brush) }
                },
        )
    }
}

// ============================================================================
// @Preview 入口集合（供 Compose Preview Sidecar 实时渲染）
// ============================================================================

@Preview(name = "01-Foundations-Dark", widthDp = 412, heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "01-Foundations-Light", widthDp = 412, heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
fun DesignSystemFoundationsBoardPreview() {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    FoundationsBoard(dark = dark)
}

@Preview(name = "02-Components-Dark", widthDp = 412, heightDp = 1080, uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "02-Components-Light", widthDp = 412, heightDp = 1080, uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
fun DesignSystemComponentsBoardPreview() {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    ComponentsBoard(dark = dark)
}

@Preview(name = "03-PageShell-FoldWide", widthDp = 840, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun DesignSystemPageShellWidePreview() {
    PageShellBoard(wide = true)
}

@Preview(name = "03-PageShell-OuterCompactLargeFont", widthDp = 360, heightDp = 760, fontScale = 1.25f, uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun DesignSystemPageShellCompactPreview() {
    PageShellBoard(wide = false)
}

@Preview(name = "04-Phase2Candidates-Dark", widthDp = 412, heightDp = 1220, uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "04-Phase2Candidates-Light", widthDp = 412, heightDp = 1220, uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
fun DesignSystemPhase2CandidatesPreview() {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    Phase2ControlsCandidateBoard(dark = dark)
}
