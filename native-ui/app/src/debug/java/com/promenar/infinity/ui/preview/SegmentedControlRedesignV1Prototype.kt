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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDefaultPrimaryColor
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

// =================================================================================================
// 全站分段页签组件（InfinitySegmentedControl）视觉重制对比原型 · segmented-control-redesign-v1
// 目的：直面现状 4 项几何/材质硬伤（7dp vs 3dp 不对称内缩、圆角不同心、死灰线框无景深、40dp 轨道笨重），
// 在深色黑曜石与浅色双模式下并行对照：
//   - 现状（当前线上 InfinitySegmentedControl）
//   - 方案 A（推荐）：精密浮雕同心轨道（Apple / Linear 经典演进，36dp 纤薄 + 四边 3dp 严格同心 11dp→8dp + 柔和阴影/顶部光学微光）
//   - 方案 B：全圆角柔光胶囊（Capsule 四边 3dp 同心 + 轻量语义微染高辨识滑块）
//   - 方案 C：极简线性底标（去灰槽化，通栏极细底线 + 弹性圆角主色短标，零容器重量）
// =================================================================================================

@Composable
private fun SegmentedProtoTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val prefs = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        pureBlack = dark,
        colorSource = InfinityColorSource.INFINITY,
        primaryColor = InfinityDefaultPrimaryColor,
    )
    InfinityTheme(preferences = prefs) {
        CompositionLocalProvider(
            LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
            content = content,
        )
    }
}

/** 方案 A（推荐）：精密浮雕同心轨道（外 11dp / 四边严格等距 3dp / 内 8dp，去死灰框改柔光阴影与黑曜石高光）。 */
@Composable
private fun OptionA_PrecisionConcentricSegmented(
    items: List<Pair<String, ImageVector?>>,
    selectedIndex: Int,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val trackHeight = if (compact) 32.dp else 36.dp
    val trackShape = RoundedCornerShape(11.dp)
    val thumbShape = RoundedCornerShape(8.dp)
    val trackBg = if (dark) InfinityPureWhite.copy(alpha = 0.055f) else scheme.onSurface.copy(alpha = 0.065f)
    val trackBorder = if (dark) InfinityPureWhite.copy(alpha = 0.07f) else scheme.onSurface.copy(alpha = 0.04f)
    val thumbBg = if (dark) Color(0xFF232730) else InfinityPureWhite
    val thumbBorderBrush = if (dark) {
        Brush.verticalGradient(
            0f to InfinityPureWhite.copy(alpha = 0.16f),
            0.45f to InfinityPureWhite.copy(alpha = 0.06f),
            1f to InfinityPureWhite.copy(alpha = 0.02f),
        )
    } else {
        Brush.verticalGradient(
            0f to InfinityPureBlack.copy(alpha = 0.04f),
            1f to InfinityPureBlack.copy(alpha = 0.08f),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .clip(trackShape)
            .background(trackBg)
            .border(0.5.dp, trackBorder, trackShape)
            .padding(3.dp), // 四边严格等距 3.dp，11 - 3 = 8 完美同心！
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, (label, icon) ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (selected) {
                                Modifier
                                    .shadow(
                                        elevation = if (dark) 3.dp else 2.5.dp,
                                        shape = thumbShape,
                                        ambientColor = InfinityPureBlack.copy(alpha = if (dark) 0.45f else 0.12f),
                                        spotColor = InfinityPureBlack.copy(alpha = if (dark) 0.45f else 0.14f),
                                    )
                                    .clip(thumbShape)
                                    .background(thumbBg)
                                    .border(0.5.dp, thumbBorderBrush, thumbShape)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = label,
                            style = (if (compact) InfinityTypography.labelMedium else InfinityTypography.labelLarge).copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                letterSpacing = 0.1.sp,
                            ),
                            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 方案 B：全圆角微光胶囊（Capsule 轨道 + 四边严格 3dp 内缩 + 柔和语义主色染底，一眼辨识选中项）。 */
@Composable
private fun OptionB_TintedCapsuleSegmented(
    items: List<Pair<String, ImageVector?>>,
    selectedIndex: Int,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val trackHeight = if (compact) 32.dp else 36.dp
    val trackBg = if (dark) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.055f)
    val trackBorder = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.045f)
    val thumbBg = if (dark) scheme.primary.copy(alpha = 0.20f) else InfinityPureWhite
    val thumbBorder = if (dark) scheme.primary.copy(alpha = 0.42f) else scheme.primary.copy(alpha = 0.24f)
    val selectedInk = if (dark) scheme.primary else scheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .clip(CircleShape)
            .background(trackBg)
            .border(0.5.dp, trackBorder, CircleShape)
            .padding(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, (label, icon) ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (selected) {
                                Modifier
                                    .shadow(
                                        elevation = if (dark) 0.dp else 2.dp,
                                        shape = CircleShape,
                                        ambientColor = scheme.primary.copy(alpha = 0.14f),
                                        spotColor = scheme.primary.copy(alpha = 0.16f),
                                    )
                                    .clip(CircleShape)
                                    .background(thumbBg)
                                    .border(0.75.dp, thumbBorder, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) selectedInk else scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = label,
                            style = (if (compact) InfinityTypography.labelMedium else InfinityTypography.labelLarge).copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (selected) selectedInk else scheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 方案 C：极简去盒子底标（零厚重灰槽，通栏 0.75dp 细底线 + 居中主色短指示条，极致通透）。 */
@Composable
private fun OptionC_MinimalUnderlineSegmented(
    items: List<Pair<String, ImageVector?>>,
    selectedIndex: Int,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val barHeight = if (compact) 34.dp else 38.dp

    Box(modifier = modifier.fillMaxWidth().height(barHeight)) {
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            thickness = 0.75.dp,
            color = scheme.outlineVariant.copy(alpha = 0.35f),
        )
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, (label, icon) ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = label,
                            style = (if (compact) InfinityTypography.labelMedium else InfinityTypography.labelLarge).copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .width(28.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(scheme.primary),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedComparisonCard(
    title: String,
    badge: String?,
    accent: Color,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (badge == "推荐") 1.dp else 0.6.dp,
            color = if (badge == "推荐") accent.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = if (dark) 0.35f else 0.55f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                )
                if (badge != null) {
                    Surface(
                        shape = InfinityShapeTokens.XSmall,
                        color = accent.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = badge,
                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun SegmentedComparisonColumn(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    SegmentedProtoTheme(dark = dark) {
        val scheme = MaterialTheme.colorScheme
        val twoItems = listOf("插画" to Icons.Rounded.Image, "视频" to Icons.Rounded.Movie)
        val twoPlain = listOf("插画" to null, "视频" to null)
        val threeItems = listOf("状态" to null, "判定" to null, "存档" to null)
        val fourItems = listOf("房间" to null, "角色" to null, "场景" to null, "设置" to null)

        Column(
            modifier = modifier
                .background(scheme.background)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (dark) "深色黑曜石模式" else "浅色克制模式",
                style = InfinityTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )

            // 现状基线（直接渲染真实线上 InfinitySegmentedControl）
            SegmentedComparisonCard(
                title = "现状 · 当前全站分段控件",
                badge = "对比基线",
                accent = scheme.onSurfaceVariant,
            ) {
                InfinitySegmentedControl(
                    segments = listOf(InfinitySegment("a", "插画"), InfinitySegment("b", "视频")),
                    selected = "a",
                    onSelect = {},
                    fillWidth = true,
                )
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment("s", "状态"),
                        InfinitySegment("r", "判定"),
                        InfinitySegment("b", "存档"),
                    ),
                    selected = "s",
                    onSelect = {},
                    fillWidth = true,
                )
            }

            // 方案 A（推荐）：精密浮雕同心轨道
            SegmentedComparisonCard(
                title = "方案 A · 精密浮雕同心轨道",
                badge = "推荐",
                accent = scheme.primary,
            ) {
                OptionA_PrecisionConcentricSegmented(twoPlain, selectedIndex = 0)
                OptionA_PrecisionConcentricSegmented(threeItems, selectedIndex = 0)
                OptionA_PrecisionConcentricSegmented(fourItems, selectedIndex = 2, compact = true)
            }

            // 方案 B：全圆角微光胶囊
            SegmentedComparisonCard(
                title = "方案 B · 全圆角微光胶囊",
                badge = null,
                accent = scheme.primary,
            ) {
                OptionB_TintedCapsuleSegmented(twoItems, selectedIndex = 0)
                OptionB_TintedCapsuleSegmented(threeItems, selectedIndex = 1)
                OptionB_TintedCapsuleSegmented(fourItems, selectedIndex = 2, compact = true)
            }

            // 方案 C：极简去盒子底标
            SegmentedComparisonCard(
                title = "方案 C · 极简去盒子底标",
                badge = null,
                accent = scheme.primary,
            ) {
                OptionC_MinimalUnderlineSegmented(twoPlain, selectedIndex = 0)
                OptionC_MinimalUnderlineSegmented(threeItems, selectedIndex = 0)
                OptionC_MinimalUnderlineSegmented(fourItems, selectedIndex = 2, compact = true)
            }
        }
    }
}

@Preview(
    name = "全站分段页签 3 套重制方案对比（浅色 + 深色并排）",
    showBackground = true,
    widthDp = 840,
    heightDp = 920,
)
@Composable
fun SegmentedControlRedesignComparisonPreview() {
    Row(modifier = Modifier.fillMaxSize()) {
        SegmentedComparisonColumn(dark = false, modifier = Modifier.weight(1f).fillMaxHeight())
        SegmentedComparisonColumn(dark = true, modifier = Modifier.weight(1f).fillMaxHeight())
    }
}
