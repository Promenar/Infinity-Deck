package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianMenuContainer
import com.promenar.infinity.ui.theme.InfinityObsidianMenuSelected
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityShapes
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

private fun harmonizeProtoPrefs(dark: Boolean) = InfinityThemePreferences(
    mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
    colorSource = InfinityColorSource.INFINITY,
    primaryColor = InfinityDefaultPrimaryColor,
    pureBlack = true,
    hapticsEnabled = true,
    statusHapticsEnabled = true,
)

// ============================================================================
// Frame 1: 非会话页弹层 / 弹窗 / 菜单 / 输入框回退熏黑前类 MD3 精修风格（深色对比）
// ============================================================================

@Preview(name = "01 非会话浮层与输入框回退对比（深色）", widthDp = 860, heightDp = 860)
@Composable
fun NonSessionOverlaysRevertDarkPreview() {
    InfinityTheme(preferences = harmonizeProtoPrefs(dark = true)) {
        OverlaysComparisonBoard(dark = true)
    }
}

// ============================================================================
// Frame 2: 非会话页回退后效果（浅色验收）
// ============================================================================

@Preview(name = "02 非会话浮层与输入框效果（浅色）", widthDp = 430, heightDp = 820)
@Composable
fun NonSessionOverlaysRevertLightPreview() {
    InfinityTheme(preferences = harmonizeProtoPrefs(dark = false)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProtoHeaderBanner(
                    title = "非会话域 · 熏黑前类 MD3 精修风格（浅色）",
                    subtitle = "弹层/弹窗/菜单/输入框去重立体黑框，保留方案 C 品牌主按钮",
                )
                AfterNonSessionColumn(dark = false)
            }
        }
    }
}

// ============================================================================
// Frame 3: 设置首页等高 + 提供商 Base URL 间距修复 + 触感单开关精简（深色对比）
// ============================================================================

@Preview(name = "03 设置等高、提供商输入框修复与单开关触感（深色）", widthDp = 860, heightDp = 1220)
@Composable
fun SettingsUniformRowAndProviderFixDarkPreview() {
    InfinityTheme(preferences = harmonizeProtoPrefs(dark = true)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProtoHeaderBanner(
                    title = "设置首页行高统一 · 提供商输入框 BUG 修复 · 触感极简单开关",
                    subtitle = "左栏：同组 64dp 等高对比 ｜ 右上：Base URL 亮线与内网提示间距修复 ｜ 右下：触感仅留单开关零技术文案",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // 左栏：设置首页行高对比
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProtoTag("BEFORE · 当前参差高度（语言 / 提供商管理 48dp vs 邻项 64dp）", isAfter = false)
                        SettingsHomeSample(uniformHeight = false)

                        Spacer(Modifier.height(4.dp))

                        ProtoTag("AFTER · 统一 64dp 节奏（全页单双行高度对齐）", isAfter = true)
                        SettingsHomeSample(uniformHeight = true)
                    }

                    // 右栏：提供商输入框修复 + 单开关触感
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProtoTag("BEFORE · Base URL 蓝线贴底 + 内网提示 0dp 紧贴卡片底边", isAfter = false)
                        ProviderEndpointCardDemo(fixed = false)

                        ProtoTag("AFTER · 亮线内缩 10dp + 提示行上下留白（top 6 / bottom 14dp）", isAfter = true)
                        ProviderEndpointCardDemo(fixed = true)

                        Spacer(Modifier.height(2.dp))

                        ProtoTag("AFTER · 外观「触感」仅留 1 枚开关，底层静默适配线性马达/回退", isAfter = true)
                        SimplifiedHapticsSectionDemo()
                    }
                }
            }
        }
    }
}

// ============================================================================
// Frame 4: 窄屏 360dp + 1.3× 大字号验收
// ============================================================================

@Preview(
    name = "04 窄屏大字号验收（360dp · 1.3x）",
    widthDp = 360,
    heightDp = 960,
    fontScale = 1.3f,
)
@Composable
fun ProviderAndHapticsNarrowLargeFontPreview() {
    InfinityTheme(preferences = harmonizeProtoPrefs(dark = true)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProtoTag("AFTER · 外屏 360dp · 1.3× 大字号无挤压溢出", isAfter = true)
                ProviderEndpointCardDemo(fixed = true)
                SimplifiedHapticsSectionDemo()
                SettingsHomeSample(uniformHeight = true, compactGroups = true)
            }
        }
    }
}

// ============================================================================
// Board 1 Helpers: Overlays & TextField Before vs After
// ============================================================================

@Composable
private fun OverlaysComparisonBoard(dark: Boolean) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProtoHeaderBanner(
                title = "非会话域浮层回退至熏黑前类 MD3 精修风格（会话页继续保持熏黑毛玻璃）",
                subtitle = "借 LocalInfinitySurfaceMood 自动分流：Chat 路由内为 Obsidian，首页/资料/设置为 Standard（保留方案 C 品牌按钮）",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // BEFORE: 当前强熏黑立体弹窗
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ProtoTag("BEFORE · 当前设置页熏黑弹层（#070709 + 亮白边 + 顶高光 + 凹槽输入框）", isAfter = false)
                    SshFormSheetMock(obsidian = true, dark = dark)
                    ConfirmDialogMock(obsidian = true, dark = dark)
                    DropdownMenuMock(obsidian = true, dark = dark)
                }

                // AFTER: 熏黑前类 MD3 精修弹层 + 方案 C 品牌按钮
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ProtoTag("AFTER · 回退熏黑前类 MD3（surfaceContainer + 轻描边 + 无高光）", isAfter = true)
                    AfterNonSessionColumn(dark = dark)
                }
            }
        }
    }
}

@Composable
private fun AfterNonSessionColumn(dark: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SshFormSheetMock(obsidian = false, dark = dark)
        ConfirmDialogMock(obsidian = false, dark = dark)
        DropdownMenuMock(obsidian = false, dark = dark)
    }
}

@Composable
private fun SshFormSheetMock(obsidian: Boolean, dark: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val sheetBg = when {
        obsidian && dark -> InfinityObsidianSolidContainer
        !dark -> scheme.surfaceContainerLowest
        else -> scheme.surfaceContainer
    }
    val sheetBorder = when {
        obsidian && dark -> BorderStroke(1.dp, InfinityPureWhite.copy(alpha = 0.12f))
        else -> BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f))
    }
    val corner = if (obsidian) 24.dp else 28.dp
    Surface(
        shape = RoundedCornerShape(corner),
        color = sheetBg,
        contentColor = scheme.onSurface,
        border = sheetBorder,
        shadowElevation = if (obsidian) 12.dp else 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (obsidian && dark) {
                        Modifier.obsidianTopGlint(InfinityPureWhite.copy(alpha = 0.14f), cornerRadius = corner)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(if (obsidian) 38.dp else 40.dp)
                    .height(4.dp)
                    .background(
                        if (obsidian && dark) InfinityPureWhite.copy(alpha = 0.24f) else scheme.outlineVariant,
                        CircleShape,
                    ),
            )
            Text(
                text = "添加主机",
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            // 独立带框输入框（Standard vs Obsidian 对比）
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProtoTextFieldMock(
                    label = "主机名或 IP 地址",
                    value = "100.72.176.103",
                    focused = true,
                    obsidian = obsidian,
                    dark = dark,
                )
                ProtoTextFieldMock(
                    label = "用户名",
                    value = "Promenar",
                    focused = false,
                    obsidian = obsidian,
                    dark = dark,
                )
            }
            // 底部动作按钮：Standard 下次按钮改回轻盈半透提亮底（避免深黑坑），主按钮保留方案 C 品牌光轨
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProtoSecondaryCancelButton(
                    text = "取消",
                    obsidian = obsidian,
                    dark = dark,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "保存",
                    onClick = {},
                    variant = InfinityButtonVariant.Primary,
                    size = if (obsidian) InfinityButtonSize.Large else InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProtoTextFieldMock(
    label: String,
    value: String,
    focused: Boolean,
    obsidian: Boolean,
    dark: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val borderColor = when {
        focused -> accent.copy(alpha = if (obsidian) 0.86f else 0.90f)
        obsidian && dark -> InfinityPureWhite.copy(alpha = 0.16f)
        else -> scheme.outlineVariant.copy(alpha = if (dark) 0.72f else 0.78f)
    }
    val borderWidth = if (focused) 1.2.dp else 0.8.dp
    val shape = InfinityShapeTokens.Field

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (focused) accent else scheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp),
        )
        val boxMod = if (obsidian && dark) {
            val topFill = if (focused) Color(0xFF101822) else InfinityObsidianSolidContainer
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(shape)
                .drawWithCache {
                    val b = Brush.verticalGradient(listOf(topFill, InfinityObsidianDialogChip))
                    onDrawBehind { drawRect(b) }
                }
                .obsidianTopGlint(
                    if (focused) accent.copy(alpha = 0.45f) else InfinityPureWhite.copy(alpha = 0.10f),
                    cornerRadius = 14.dp,
                    strokeWidth = 0.75.dp,
                )
                .border(borderWidth, borderColor, shape)
        } else {
            val flatFill = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(shape)
                .background(flatFill)
                .border(borderWidth, borderColor, shape)
        }
        Row(
            modifier = boxMod.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace),
                color = scheme.onSurface,
            )
        }
    }
}

@Composable
private fun ConfirmDialogMock(obsidian: Boolean, dark: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val cardColor = when {
        obsidian && dark -> InfinityObsidianDialogContainer.copy(alpha = 0.96f)
        !dark -> scheme.surfaceContainerLowest
        else -> scheme.surfaceContainerHigh.copy(alpha = 0.94f)
    }
    val borderColor = when {
        obsidian && dark -> InfinityPureWhite.copy(alpha = 0.13f)
        else -> scheme.outlineVariant
    }
    val borderWidth = if (obsidian && dark) 1.dp else 0.5.dp
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InfinityShapes.extraLarge)
            .border(borderWidth, borderColor, InfinityShapes.extraLarge),
        color = cardColor,
        contentColor = scheme.onSurface,
        shape = InfinityShapes.extraLarge,
        shadowElevation = if (obsidian) 12.dp else 3.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (obsidian && dark) {
                        Modifier.obsidianTopGlint(InfinityPureWhite.copy(alpha = 0.15f), cornerRadius = 28.dp)
                    } else {
                        Modifier
                    },
                )
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(scheme.error.copy(alpha = 0.14f), InfinityShapeTokens.Field),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = scheme.error, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(
                        text = "删除提供商",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "将同时移除本地已保存的密钥与模型配置。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProtoSecondaryCancelButton(
                    text = "取消",
                    obsidian = obsidian,
                    dark = dark,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = "删除",
                    onClick = {},
                    variant = InfinityButtonVariant.Destructive,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProtoSecondaryCancelButton(
    text: String,
    obsidian: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    if (obsidian) {
        InfinityButton(
            text = text,
            onClick = {},
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Standard,
            modifier = modifier,
        )
    } else {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = modifier
                .heightIn(min = 42.dp)
                .clip(CircleShape)
                .background(scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.06f))
                .border(
                    width = 0.6.dp,
                    color = if (dark) scheme.onSurface.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.65f),
                    shape = CircleShape,
                )
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DropdownMenuMock(obsidian: Boolean, dark: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val bg = when {
        obsidian && dark -> InfinityObsidianMenuContainer
        !dark -> scheme.surfaceContainerLowest
        else -> scheme.surfaceContainerHighest
    }
    val edge = when {
        obsidian && dark -> InfinityPureWhite.copy(alpha = 0.14f)
        dark -> scheme.onSurface.copy(alpha = 0.08f)
        else -> scheme.onSurface.copy(alpha = 0.10f)
    }
    val selectedBg = when {
        obsidian && dark -> InfinityObsidianMenuSelected
        else -> scheme.primaryContainer.copy(alpha = if (dark) 0.30f else 0.45f)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(if (obsidian) 0.75.dp else 0.5.dp, edge),
        shadowElevation = if (obsidian) 10.dp else 6.dp,
        modifier = Modifier.fillMaxWidth(0.75f),
    ) {
        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(selectedBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("中文（简体）", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.Check, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("English", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            }
        }
    }
}

// ============================================================================
// Board 3 & 4 Helpers: Settings Uniform Height + Provider Base URL Fix + Single Haptics Switch
// ============================================================================

@Composable
private fun SettingsHomeSample(uniformHeight: Boolean, compactGroups: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "通用",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                modifier = Modifier.padding(start = 12.dp),
            )
            BettboxListGroup {
                SettingsRowMock(
                    icon = Icons.Rounded.Language,
                    title = "语言",
                    subtitle = null,
                    trailingText = "中文",
                    minHeight = if (uniformHeight) 64.dp else 48.dp,
                )
                SettingsRowMock(
                    icon = Icons.Rounded.Palette,
                    title = "外观",
                    subtitle = "主题、配色与壁纸",
                    minHeight = 64.dp,
                )
                SettingsRowMock(
                    icon = Icons.Rounded.Pets,
                    title = "宠物",
                    subtitle = "会话宠物",
                    minHeight = 64.dp,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "模型",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                modifier = Modifier.padding(start = 12.dp),
            )
            BettboxListGroup {
                SettingsRowMock(
                    icon = Icons.Rounded.Storage,
                    title = "提供商管理",
                    subtitle = null,
                    selected = true,
                    minHeight = if (uniformHeight) 64.dp else 48.dp,
                )
                SettingsRowMock(
                    icon = Icons.Rounded.SmartToy,
                    title = "默认模型",
                    subtitle = "默认对话、图像与索引模型",
                    minHeight = 64.dp,
                )
                if (!compactGroups) {
                    SettingsRowMock(
                        icon = Icons.Rounded.Hub,
                        title = "ComfyUI",
                        subtitle = "主机与工作流配置",
                        minHeight = 64.dp,
                    )
                    SettingsRowMock(
                        icon = Icons.Rounded.Memory,
                        title = "本地模型",
                        subtitle = "实验性",
                        minHeight = 64.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRowMock(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    trailingText: String? = null,
    selected: Boolean = false,
    minHeight: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(scheme.primaryContainer.copy(alpha = 0.28f)) else Modifier)
            .heightIn(min = minHeight)
            .padding(horizontal = 16.dp, vertical = if (subtitle != null) 12.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ProviderEndpointCardDemo(fixed: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BettboxListGroup {
            // Base URL 聚焦行
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = if (fixed) 18.dp else 10.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Base URL",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                    )
                    Text(
                        text = "https://promenar-fnos.tail6046d5.ts.net",
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = InfinityMonospace),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 聚焦指示线
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (fixed) 10.dp else 0.dp,
                        )
                        .fillMaxWidth()
                        .height(if (fixed) 1.75.dp else 2.dp)
                        .background(scheme.primary, RoundedCornerShape(1.dp)),
                )
            }
            // 内网识别提示行
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (fixed) 4.dp else 0.dp,
                        bottom = if (fixed) 14.dp else 0.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "已识别为内网地址",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.primary,
                )
            }
        }

        // 无下方提示行时的末行聚焦对照（API Key）
        if (fixed) {
            BettboxListGroup {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("API Key", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                            Text("••••••••••••", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                        }
                        Icon(Icons.Rounded.Visibility, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Icon(Icons.Rounded.Close, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                            .fillMaxWidth()
                            .height(1.75.dp)
                            .background(scheme.primary, RoundedCornerShape(1.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun SimplifiedHapticsSectionDemo() {
    InfinitySettingsSection(
        title = "触感",
        headerStartPadding = 12.dp,
    ) {
        SettingsToggle(
            title = "触感反馈",
            description = "操作与回复时轻振",
            checked = true,
            onCheckedChange = {},
        )
    }
}

// ============================================================================
// Common Prototype Chrome
// ============================================================================

@Composable
private fun ProtoHeaderBanner(title: String, subtitle: String) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProtoTag(text: String, isAfter: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (isAfter) scheme.primary else scheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = if (isAfter) 0.14f else 0.10f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            ),
            color = tint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
