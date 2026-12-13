package com.promenar.infinity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors

@Immutable
internal data class InfinityChipVisualSpec(
    val topFill: Color,
    val bottomFill: Color,
    val content: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val topGlint: Color = Color.Transparent,
) {
    val fill: Color get() = topFill
}

private fun flatChipSpec(
    fill: Color,
    content: Color,
    borderColor: Color,
    borderWidth: Dp,
): InfinityChipVisualSpec = InfinityChipVisualSpec(
    topFill = fill,
    bottomFill = fill,
    content = content,
    borderColor = borderColor,
    borderWidth = borderWidth,
    topGlint = Color.Transparent,
)

@Composable
internal fun resolveInfinityChipSpec(
    selected: Boolean,
    enabled: Boolean,
    accentOverride: Color? = null,
): InfinityChipVisualSpec {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val frosted = LocalFrostedChromeMaterial.current?.isFrosted == true
    val accent = accentOverride ?: scheme.primary

    if (!enabled) {
        return flatChipSpec(
            fill = if (dark) InfinityPureWhite.copy(alpha = 0.04f) else scheme.onSurface.copy(alpha = 0.05f),
            content = scheme.onSurface.copy(alpha = 0.36f),
            borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.07f) else scheme.outlineVariant.copy(alpha = 0.40f),
            borderWidth = 0.5.dp,
        )
    }

    return if (selected) {
        flatChipSpec(
            fill = accent.copy(alpha = if (dark) (if (frosted) 0.20f else 0.16f) else 0.12f),
            content = if (dark) lerp(accent, InfinityPureWhite, 0.28f) else lerp(accent, InfinityPureBlack, 0.14f),
            borderColor = accent.copy(alpha = if (dark) 0.38f else 0.34f),
            borderWidth = 0.75.dp,
        )
    } else {
        flatChipSpec(
            fill = when {
                dark && frosted -> InfinityPureWhite.copy(alpha = 0.07f)
                dark -> scheme.surfaceContainerHigh
                else -> scheme.surfaceContainerLow
            },
            content = scheme.onSurfaceVariant,
            borderColor = if (dark) InfinityPureWhite.copy(alpha = if (frosted) 0.11f else 0.09f) else scheme.outlineVariant.copy(alpha = 0.55f),
            borderWidth = 0.55.dp,
        )
    }
}

/**
 * Infinity Deck 全站统一筛选芯片（10dp 柔润圆角 + 精密微边扁平底面 + 零渐变零顶光零实时模糊）。
 *
 * 自动保证 `>= 48dp` 触控热区、零重组按压缩放、读屏选中态语义与离散轻触反馈。
 */
@Composable
fun InfinityFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    showSelectedCheck: Boolean = false,
    accentOverride: Color? = null,
    shape: Shape = InfinityShapeTokens.Chip,
    interactionSource: MutableInteractionSource? = null,
) {
    val spec = resolveInfinityChipSpec(selected = selected, enabled = enabled, accentOverride = accentOverride)
    val haptics = LocalInfinityHaptics.current
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by resolvedInteraction.collectIsPressedAsState()
    val animationsEnabled = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsEnabled) 0.975f else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) 60 else InfinityMotion.DurationShort,
            easing = InfinityMotion.EmphasizedDecelerate,
        ),
        label = "infinityChipPressScale",
    )

    CompositionLocalProvider(
        LocalContentColor provides spec.content,
        LocalTextStyle provides MaterialTheme.typography.labelMedium.copy(color = spec.content),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .heightIn(min = 34.dp)
                .clip(shape)
                .background(spec.fill)
                .then(
                    if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                        Modifier.border(spec.borderWidth, spec.borderColor, shape)
                    } else {
                        Modifier
                    },
                )
                .infinityPointerHand(enabled)
                .semantics { this.selected = selected }
                .clickable(
                    interactionSource = resolvedInteraction,
                    indication = InfinityIndication,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onClick = {
                        haptics.perform(InfinityHapticEvent.SELECTION)
                        onClick()
                    },
                )
                .padding(horizontal = 11.dp, vertical = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                when {
                    leadingIcon != null -> leadingIcon()
                    selected && showSelectedCheck -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = spec.content,
                        modifier = Modifier.size(14.dp),
                    )
                }
                label()
                if (trailingIcon != null) {
                    trailingIcon()
                }
            }
        }
    }
}

/** 便捷纯文本筛选芯片重载。 */
@Composable
fun InfinityChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showSelectedCheck: Boolean = true,
    accentOverride: Color? = null,
) {
    InfinityFilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        enabled = enabled,
        showSelectedCheck = showSelectedCheck,
        accentOverride = accentOverride,
    )
}
