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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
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
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 原型版本：button-flat-revamp-proto-v1
 * 对比「现状（方案 C 拟物渐变 + 顶光）」与三种现代纯平升级方向：
 * - A：精密微边扁平（Flat Precision · Linear / Raycast）
 * - B：极简高对比实心（Modern Flat Tonal · Apple / Claude / ChatGPT）
 * - C：低眩光暗底纯平（Dark Flat Tinted · 保留暗夜低眩光色阶但完全去立体）
 */
private enum class FlatDirection(
    val badge: String,
    val title: String,
    val subtitle: String,
) {
    CURRENT(
        badge = "现状",
        title = "当前方案 C（渐变 + 顶光）",
        subtitle = "纵向明暗渐变 + 顶缘高光弧 + 重描边",
    ),
    DIR_A(
        badge = "方向 A",
        title = "精密微边扁平（推荐）",
        subtitle = "实心冰蓝主钮 + 纯平浅染细边 + 同源分段条",
    ),
    DIR_B(
        badge = "方向 B",
        title = "极简高对比实心",
        subtitle = "纯白/墨黑主钮 + 纯色明度阶梯近无框",
    ),
    DIR_C(
        badge = "方向 C",
        title = "低眩光暗底纯平",
        subtitle = "保留暗底冰蓝护眼基调，彻底去渐变去顶光",
    ),
}

private data class ProtoFlatButtonStyle(
    val fill: Color,
    val content: Color,
    val borderColor: Color,
    val borderWidth: Dp,
)

@Composable
private fun resolveProtoButtonStyle(
    direction: FlatDirection,
    variant: InfinityButtonVariant,
    enabled: Boolean = true,
): ProtoFlatButtonStyle {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    if (!enabled) {
        return ProtoFlatButtonStyle(
            fill = if (dark) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.06f),
            content = scheme.onSurface.copy(alpha = 0.36f),
            borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.08f),
            borderWidth = 0.5.dp,
        )
    }

    return when (direction) {
        FlatDirection.CURRENT -> error("CURRENT uses real InfinityButton directly")

        FlatDirection.DIR_A -> when (variant) {
            InfinityButtonVariant.Primary -> ProtoFlatButtonStyle(
                fill = scheme.primary,
                content = scheme.onPrimary,
                borderColor = Color.Transparent,
                borderWidth = 0.dp,
            )
            InfinityButtonVariant.AccentSurface -> ProtoFlatButtonStyle(
                fill = scheme.primary.copy(alpha = if (dark) 0.13f else 0.10f),
                content = if (dark) lerp(scheme.primary, InfinityPureWhite, 0.22f) else lerp(scheme.primary, InfinityPureBlack, 0.16f),
                borderColor = scheme.primary.copy(alpha = if (dark) 0.28f else 0.26f),
                borderWidth = 0.75.dp,
            )
            InfinityButtonVariant.Surface -> ProtoFlatButtonStyle(
                fill = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.surfaceContainerHigh,
                content = scheme.onSurface,
                borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.12f) else scheme.outlineVariant.copy(alpha = 0.65f),
                borderWidth = 0.6.dp,
            )
            InfinityButtonVariant.Outline -> ProtoFlatButtonStyle(
                fill = Color.Transparent,
                content = scheme.onSurface,
                borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.18f) else scheme.outline.copy(alpha = 0.38f),
                borderWidth = 0.75.dp,
            )
            InfinityButtonVariant.Subtle -> ProtoFlatButtonStyle(
                fill = if (dark) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.045f),
                content = scheme.onSurface.copy(alpha = 0.88f),
                borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.45f),
                borderWidth = 0.5.dp,
            )
            InfinityButtonVariant.Destructive -> ProtoFlatButtonStyle(
                fill = scheme.error,
                content = scheme.onError,
                borderColor = Color.Transparent,
                borderWidth = 0.dp,
            )
            InfinityButtonVariant.DestructiveSurface -> ProtoFlatButtonStyle(
                fill = scheme.error.copy(alpha = if (dark) 0.12f else 0.09f),
                content = scheme.error,
                borderColor = scheme.error.copy(alpha = if (dark) 0.30f else 0.28f),
                borderWidth = 0.75.dp,
            )
        }

        FlatDirection.DIR_B -> when (variant) {
            InfinityButtonVariant.Primary -> ProtoFlatButtonStyle(
                fill = if (dark) lerp(scheme.onSurface, InfinityPureWhite, 0.55f) else scheme.onSurface,
                content = if (dark) InfinityPureBlack else InfinityPureWhite,
                borderColor = Color.Transparent,
                borderWidth = 0.dp,
            )
            InfinityButtonVariant.AccentSurface -> ProtoFlatButtonStyle(
                fill = scheme.primary.copy(alpha = if (dark) 0.16f else 0.12f),
                content = if (dark) lerp(scheme.primary, InfinityPureWhite, 0.26f) else lerp(scheme.primary, InfinityPureBlack, 0.18f),
                borderColor = scheme.primary.copy(alpha = if (dark) 0.10f else 0.08f),
                borderWidth = 0.5.dp,
            )
            InfinityButtonVariant.Surface -> ProtoFlatButtonStyle(
                fill = if (dark) InfinityPureWhite.copy(alpha = 0.11f) else scheme.onSurface.copy(alpha = 0.07f),
                content = scheme.onSurface,
                borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.06f) else scheme.onSurface.copy(alpha = 0.05f),
                borderWidth = 0.5.dp,
            )
            InfinityButtonVariant.Outline -> ProtoFlatButtonStyle(
                fill = Color.Transparent,
                content = scheme.onSurface,
                borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outline.copy(alpha = 0.32f),
                borderWidth = 0.75.dp,
            )
            InfinityButtonVariant.Subtle -> ProtoFlatButtonStyle(
                fill = if (dark) InfinityPureWhite.copy(alpha = 0.06f) else scheme.onSurface.copy(alpha = 0.04f),
                content = scheme.onSurface.copy(alpha = 0.86f),
                borderColor = Color.Transparent,
                borderWidth = 0.dp,
            )
            InfinityButtonVariant.Destructive -> ProtoFlatButtonStyle(
                fill = scheme.error,
                content = scheme.onError,
                borderColor = Color.Transparent,
                borderWidth = 0.dp,
            )
            InfinityButtonVariant.DestructiveSurface -> ProtoFlatButtonStyle(
                fill = scheme.error.copy(alpha = if (dark) 0.15f else 0.10f),
                content = scheme.error,
                borderColor = scheme.error.copy(alpha = 0.08f),
                borderWidth = 0.5.dp,
            )
        }

        FlatDirection.DIR_C -> when (variant) {
            InfinityButtonVariant.Primary -> if (dark) {
                ProtoFlatButtonStyle(
                    fill = lerp(scheme.surfaceContainerHigh, scheme.primary, 0.26f),
                    content = lerp(scheme.primary, InfinityPureWhite, 0.52f),
                    borderColor = scheme.primary.copy(alpha = 0.56f),
                    borderWidth = 0.85.dp,
                )
            } else {
                ProtoFlatButtonStyle(
                    fill = scheme.primary,
                    content = scheme.onPrimary,
                    borderColor = Color.Transparent,
                    borderWidth = 0.dp,
                )
            }
            InfinityButtonVariant.AccentSurface -> ProtoFlatButtonStyle(
                fill = if (dark) lerp(scheme.surfaceContainer, scheme.primary, 0.12f) else scheme.primary.copy(alpha = 0.10f),
                content = if (dark) lerp(scheme.primary, InfinityPureWhite, 0.24f) else lerp(scheme.primary, InfinityPureBlack, 0.16f),
                borderColor = scheme.primary.copy(alpha = if (dark) 0.32f else 0.30f),
                borderWidth = 0.75.dp,
            )
            InfinityButtonVariant.Surface -> ProtoFlatButtonStyle(
                fill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest,
                content = scheme.onSurface,
                borderColor = if (dark) scheme.outlineVariant.copy(alpha = 0.78f) else scheme.outlineVariant.copy(alpha = 0.70f),
                borderWidth = 0.65.dp,
            )
            InfinityButtonVariant.Outline -> ProtoFlatButtonStyle(
                fill = Color.Transparent,
                content = scheme.onSurface,
                borderColor = if (dark) scheme.outlineVariant else scheme.outline.copy(alpha = 0.40f),
                borderWidth = 0.75.dp,
            )
            InfinityButtonVariant.Subtle -> ProtoFlatButtonStyle(
                fill = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLow,
                content = scheme.onSurface.copy(alpha = 0.88f),
                borderColor = scheme.outlineVariant.copy(alpha = 0.52f),
                borderWidth = 0.55.dp,
            )
            InfinityButtonVariant.Destructive -> if (dark) {
                ProtoFlatButtonStyle(
                    fill = lerp(scheme.surfaceContainerHigh, scheme.error, 0.26f),
                    content = lerp(scheme.error, InfinityPureWhite, 0.42f),
                    borderColor = scheme.error.copy(alpha = 0.60f),
                    borderWidth = 0.85.dp,
                )
            } else {
                ProtoFlatButtonStyle(
                    fill = scheme.error,
                    content = scheme.onError,
                    borderColor = Color.Transparent,
                    borderWidth = 0.dp,
                )
            }
            InfinityButtonVariant.DestructiveSurface -> ProtoFlatButtonStyle(
                fill = if (dark) lerp(scheme.surfaceContainer, scheme.error, 0.11f) else scheme.error.copy(alpha = 0.08f),
                content = scheme.error,
                borderColor = scheme.error.copy(alpha = if (dark) 0.34f else 0.30f),
                borderWidth = 0.75.dp,
            )
        }
    }
}

@Composable
private fun resolveProtoChipStyle(
    direction: FlatDirection,
    selected: Boolean,
    enabled: Boolean = true,
): ProtoFlatButtonStyle {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    if (!enabled) {
        return ProtoFlatButtonStyle(
            fill = if (dark) InfinityPureWhite.copy(alpha = 0.04f) else scheme.onSurface.copy(alpha = 0.05f),
            content = scheme.onSurface.copy(alpha = 0.36f),
            borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.07f) else scheme.outlineVariant.copy(alpha = 0.40f),
            borderWidth = 0.5.dp,
        )
    }
    return when (direction) {
        FlatDirection.CURRENT -> error("CURRENT uses real InfinityFilterChip directly")

        FlatDirection.DIR_A -> if (selected) {
            ProtoFlatButtonStyle(
                fill = scheme.primary.copy(alpha = if (dark) 0.16f else 0.12f),
                content = if (dark) lerp(scheme.primary, InfinityPureWhite, 0.28f) else lerp(scheme.primary, InfinityPureBlack, 0.14f),
                borderColor = scheme.primary.copy(alpha = if (dark) 0.38f else 0.34f),
                borderWidth = 0.75.dp,
            )
        } else {
            ProtoFlatButtonStyle(
                fill = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
                content = scheme.onSurfaceVariant,
                borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.55f),
                borderWidth = 0.55.dp,
            )
        }

        FlatDirection.DIR_B -> if (selected) {
            ProtoFlatButtonStyle(
                fill = scheme.primary.copy(alpha = if (dark) 0.20f else 0.14f),
                content = if (dark) lerp(scheme.primary, InfinityPureWhite, 0.32f) else lerp(scheme.primary, InfinityPureBlack, 0.16f),
                borderColor = Color.Transparent,
                borderWidth = 0.dp,
            )
        } else {
            ProtoFlatButtonStyle(
                fill = if (dark) InfinityPureWhite.copy(alpha = 0.07f) else scheme.onSurface.copy(alpha = 0.055f),
                content = scheme.onSurfaceVariant,
                borderColor = Color.Transparent,
                borderWidth = 0.dp,
            )
        }

        FlatDirection.DIR_C -> if (selected) {
            ProtoFlatButtonStyle(
                fill = if (dark) lerp(scheme.surfaceContainerHigh, scheme.primary, 0.22f) else scheme.primary.copy(alpha = 0.14f),
                content = if (dark) lerp(scheme.primary, InfinityPureWhite, 0.40f) else scheme.primary,
                borderColor = scheme.primary.copy(alpha = if (dark) 0.52f else 0.42f),
                borderWidth = 0.8.dp,
            )
        } else {
            ProtoFlatButtonStyle(
                fill = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest,
                content = scheme.onSurfaceVariant,
                borderColor = scheme.outlineVariant.copy(alpha = if (dark) 0.65f else 0.60f),
                borderWidth = 0.6.dp,
            )
        }
    }
}

@Composable
private fun ProtoButton(
    direction: FlatDirection,
    text: String,
    variant: InfinityButtonVariant,
    modifier: Modifier = Modifier,
    size: InfinityButtonSize = InfinityButtonSize.Standard,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    if (direction == FlatDirection.CURRENT) {
        InfinityButton(
            text = text,
            onClick = {},
            modifier = modifier,
            variant = variant,
            size = size,
            enabled = enabled,
            icon = icon,
        )
        return
    }
    val style = resolveProtoButtonStyle(direction, variant, enabled)
    val labelStyle = when (size) {
        InfinityButtonSize.Compact -> MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
        InfinityButtonSize.Standard -> MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp)
        InfinityButtonSize.Large -> MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp)
    }
    val weight = if (variant == InfinityButtonVariant.Primary || variant == InfinityButtonVariant.Destructive) {
        FontWeight.SemiBold
    } else {
        FontWeight.Medium
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = size.minHeight)
            .clip(CircleShape)
            .background(style.fill)
            .then(
                if (style.borderWidth > 0.dp && style.borderColor.alpha > 0f) {
                    Modifier.border(style.borderWidth, style.borderColor, CircleShape)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = size.horizontalPadding, vertical = size.verticalPadding),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(size.iconSpacing),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = style.content, modifier = Modifier.size(size.iconSize))
            }
            Text(
                text = text,
                style = labelStyle,
                fontWeight = weight,
                color = style.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoIconButton(
    direction: FlatDirection,
    icon: ImageVector,
    variant: InfinityIconButtonVariant,
) {
    if (direction == FlatDirection.CURRENT) {
        InfinityIconButton(
            onClick = {},
            variant = variant,
            size = InfinityIconButtonSize.Standard,
            contentDescription = null,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
        }
        return
    }
    val mapped = when (variant) {
        InfinityIconButtonVariant.Primary -> InfinityButtonVariant.Primary
        InfinityIconButtonVariant.Surface -> InfinityButtonVariant.Surface
        InfinityIconButtonVariant.Outline -> InfinityButtonVariant.Outline
        InfinityIconButtonVariant.DestructiveSurface -> InfinityButtonVariant.DestructiveSurface
        InfinityIconButtonVariant.Ghost -> InfinityButtonVariant.Subtle
    }
    val style = resolveProtoButtonStyle(direction, mapped, enabled = true)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(style.fill)
            .then(
                if (style.borderWidth > 0.dp && style.borderColor.alpha > 0f) {
                    Modifier.border(style.borderWidth, style.borderColor, CircleShape)
                } else {
                    Modifier
                },
            ),
    ) {
        Icon(icon, contentDescription = null, tint = style.content, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun ProtoChip(
    direction: FlatDirection,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    showCheck: Boolean = false,
    shape: Shape = InfinityShapeTokens.Chip,
) {
    if (direction == FlatDirection.CURRENT) {
        InfinityFilterChip(
            selected = selected,
            onClick = {},
            enabled = enabled,
            showSelectedCheck = showCheck,
            shape = shape,
            leadingIcon = leadingIcon?.let { vec ->
                { Icon(vec, contentDescription = null, modifier = Modifier.size(14.dp)) }
            },
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
        return
    }
    val style = resolveProtoChipStyle(direction, selected, enabled)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(shape)
            .background(style.fill)
            .then(
                if (style.borderWidth > 0.dp && style.borderColor.alpha > 0f) {
                    Modifier.border(style.borderWidth, style.borderColor, shape)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            when {
                leadingIcon != null -> Icon(leadingIcon, contentDescription = null, tint = style.content, modifier = Modifier.size(14.dp))
                selected && showCheck -> Icon(Icons.Rounded.Check, contentDescription = null, tint = style.content, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = style.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DirectionHeaderBanner(direction: FlatDirection) {
    val scheme = MaterialTheme.colorScheme
    val isRecommended = direction == FlatDirection.DIR_A
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isRecommended) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
                border = BorderStroke(
                    0.6.dp,
                    if (isRecommended) scheme.primary.copy(alpha = 0.36f) else scheme.outlineVariant.copy(alpha = 0.6f),
                ),
            ) {
                Text(
                    text = direction.badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isRecommended) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            Text(
                text = direction.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = direction.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InspectorRealSceneColumn(
    direction: FlatDirection,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val panelBg = if (dark) scheme.surfaceContainerLowest else scheme.surface
    val cardBg = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest
    val hairline = if (dark) InfinityPureWhite.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.55f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = panelBg,
        border = BorderStroke(0.75.dp, hairline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DirectionHeaderBanner(direction)
            HorizontalDivider(color = hairline)

            // 1. 检视器顶栏页签（现状为 4 颗独立鼓包芯片，A/B/C 统一为同源扁平分段条）
            if (direction == FlatDirection.CURRENT) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProtoChip(direction, "状态", selected = true)
                    ProtoChip(direction, "演员", selected = false)
                    ProtoChip(direction, "图谱", selected = false, leadingIcon = Icons.Rounded.Hub)
                    ProtoChip(direction, "设置", selected = false, leadingIcon = Icons.Rounded.Tune)
                }
            } else {
                InfinitySegmentedControl(
                    segments = listOf(
                        InfinitySegment("STATE", "状态"),
                        InfinitySegment("CAST", "演员"),
                        InfinitySegment("GRAPH", "图谱"),
                        InfinitySegment("SETTINGS", "设置"),
                    ),
                    selected = "STATE",
                    onSelect = {},
                    fillWidth = true,
                    compact = true,
                )
            }

            // 2. 状态面板标题 + 角色筛选芯片行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "状态面板",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Surface(
                    shape = CircleShape,
                    color = scheme.primary.copy(alpha = 0.13f),
                    border = BorderStroke(0.65.dp, scheme.primary.copy(alpha = 0.30f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(12.dp))
                        Text(
                            text = "导演视角",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProtoChip(direction, "全部", selected = true)
                ProtoChip(direction, "场景", selected = false)
                ProtoChip(direction, "雾之主", selected = false)
                ProtoChip(direction, "林雾", selected = false)
            }

            // 3. 剧本大纲卡片（对应截图 2 上半区）
            Text(
                text = "剧本与模组大纲",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = cardBg,
                border = BorderStroke(0.75.dp, hairline),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "未设置剧本大纲",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                    }
                    Text(
                        text = "模组跑团与小说穿书可填写当前幕次、公开目标与 GM 幕后真相。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ProtoButton(
                        direction = direction,
                        text = "编辑剧本大纲与时间轴",
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Edit,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 4. 真实相邻扁平参照物：分段滑块 + 开关组
            Text(
                text = "上下文预算与记忆引擎",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment("C", "精简 4K"),
                    InfinitySegment("A", "自适应 16K"),
                    InfinitySegment("D", "深度 40K"),
                ),
                selected = "A",
                onSelect = {},
                fillWidth = true,
                compact = true,
            )
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("剧场语义记忆（RAG）", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                        Text("配好向量模型时自动启用语义召回", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    InfinitySwitch(checked = true, onCheckedChange = {})
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("自动提取剧情图谱", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                        Text("默认关闭，按分支维护人物关系", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    InfinitySwitch(checked = false, onCheckedChange = {})
                }
            }

            // 5. 底部/弹窗操作按钮组对比
            HorizontalDivider(color = hairline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProtoButton(
                    direction = direction,
                    text = "取消",
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.weight(1f),
                )
                ProtoButton(
                    direction = direction,
                    text = "创建剧场",
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.weight(1.35f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProtoButton(
                    direction = direction,
                    text = "移除挂载",
                    variant = InfinityButtonVariant.DestructiveSurface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.weight(1f),
                )
                ProtoButton(
                    direction = direction,
                    text = "删除房间",
                    variant = InfinityButtonVariant.Destructive,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Delete,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ButtonVariantMatrixColumn(
    direction: FlatDirection,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val panelBg = if (dark) scheme.surfaceContainerLowest else scheme.surface
    val hairline = if (dark) InfinityPureWhite.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.55f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = panelBg,
        border = BorderStroke(0.75.dp, hairline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DirectionHeaderBanner(direction)
            HorizontalDivider(color = hairline)

            ProtoButton(direction, "Primary 主行动按钮", InfinityButtonVariant.Primary, Modifier.fillMaxWidth(), icon = Icons.Rounded.Check)
            ProtoButton(direction, "AccentSurface 强调次钮", InfinityButtonVariant.AccentSurface, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
            ProtoButton(direction, "Surface 中性次按钮", InfinityButtonVariant.Surface, Modifier.fillMaxWidth())
            ProtoButton(direction, "Outline 弱描边按钮", InfinityButtonVariant.Outline, Modifier.fillMaxWidth())
            ProtoButton(direction, "Subtle 轻量有界按钮", InfinityButtonVariant.Subtle, Modifier.fillMaxWidth())
            ProtoButton(direction, "Destructive 危险主操作", InfinityButtonVariant.Destructive, Modifier.fillMaxWidth(), icon = Icons.Rounded.Delete)
            ProtoButton(direction, "DestructiveSurface 危险次钮", InfinityButtonVariant.DestructiveSurface, Modifier.fillMaxWidth())
            ProtoButton(direction, "Disabled 不可用态", InfinityButtonVariant.Primary, Modifier.fillMaxWidth(), enabled = false)

            Spacer(Modifier.height(2.dp))
            Text("图标按钮与芯片状态", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProtoIconButton(direction, Icons.Rounded.Add, InfinityIconButtonVariant.Primary)
                ProtoIconButton(direction, Icons.Rounded.Refresh, InfinityIconButtonVariant.Surface)
                ProtoIconButton(direction, Icons.Rounded.Tune, InfinityIconButtonVariant.Outline)
                ProtoIconButton(direction, Icons.Rounded.Delete, InfinityIconButtonVariant.DestructiveSurface)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProtoChip(direction, "已选芯片", selected = true, showCheck = true)
                ProtoChip(direction, "未选芯片", selected = false)
                ProtoChip(direction, "禁用", selected = false, enabled = false)
            }
        }
    }
}

@Preview(
    name = "1_Dark_InspectorRealScene_Compare",
    widthDp = 1360,
    heightDp = 880,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
fun ButtonFlatRevamp_01_DarkInspectorCompare() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InfinityPureBlack)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlatDirection.entries.forEach { dir ->
                        InspectorRealSceneColumn(direction = dir, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Preview(
    name = "2_Dark_FullVariantMatrix_Compare",
    widthDp = 1360,
    heightDp = 780,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
fun ButtonFlatRevamp_02_DarkMatrixCompare() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InfinityPureBlack)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlatDirection.entries.forEach { dir ->
                        ButtonVariantMatrixColumn(direction = dir, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Preview(
    name = "3_Light_InspectorRealScene_Compare",
    widthDp = 1360,
    heightDp = 880,
    showBackground = true,
    backgroundColor = 0xFFFBF8FB,
)
@Composable
fun ButtonFlatRevamp_03_LightInspectorCompare() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.LIGHT)) {
        CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Standard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlatDirection.entries.forEach { dir ->
                        InspectorRealSceneColumn(direction = dir, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
