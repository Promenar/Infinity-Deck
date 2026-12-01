package com.promenar.infinity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianMenuSelected
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * Infinity Deck 全站统一按钮语义层级（方案 C · 微光暗夜光轨胶囊）。
 *
 * 零实时模糊契约：
 * - 不调用任何 RenderEffect / FrostedBackdrop，杜绝与毛玻璃面板嵌套导致二次离屏合成；
 * - 暗色模式下主按钮与危险按钮采用低眩光黑曜石宝石底 + 1dp 发光主色轨边 + 顶缘微高光；
 * - 嵌套于毛玻璃面板内时自动读取 [LocalFrostedChromeMaterial] 切为透膜底，零额外模糊开销；
 * - 所有变体均带可见轮廓或底面，彻底满足全站「禁止用裸文字替代按钮」门禁。
 */
enum class InfinityButtonVariant {
    /** 主行动按钮（提交、批准、连接、确认）。 */
    Primary,
    /** 强调次按钮（支持 [accentOverride] 随警示/成功语境着色，如内置代理、重建索引）。 */
    AccentSurface,
    /** 中性次按钮（取消、切换预设、辅助入口）。 */
    Surface,
    /** 弱化描边次按钮（透明底 + 细描边）。 */
    Outline,
    /** 轻量有界按钮（替代原生 TextButton，带极微底面与 0.55dp 细边）。 */
    Subtle,
    /** 破坏性主按钮（确认删除、清空、重置）。 */
    Destructive,
    /** 破坏性次按钮（黑曜石底 + 错误色文字与细描边）。 */
    DestructiveSurface,
}

enum class InfinityButtonSize(
    val minHeight: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val iconSize: Dp,
    val iconSpacing: Dp,
) {
    Compact(minHeight = 32.dp, horizontalPadding = 12.dp, verticalPadding = 4.dp, iconSize = 16.dp, iconSpacing = 5.dp),
    Standard(minHeight = 42.dp, horizontalPadding = 16.dp, verticalPadding = 6.dp, iconSize = 18.dp, iconSpacing = 6.dp),
    Large(minHeight = 46.dp, horizontalPadding = 18.dp, verticalPadding = 6.dp, iconSize = 18.dp, iconSpacing = 6.dp),
}

enum class InfinityIconButtonVariant {
    Ghost,
    Surface,
    Outline,
    Primary,
    DestructiveSurface,
}

enum class InfinityIconButtonSize(val visualSize: Dp, val iconSize: Dp) {
    Compact(visualSize = 32.dp, iconSize = 17.dp),
    Standard(visualSize = 40.dp, iconSize = 20.dp),
    Large(visualSize = 48.dp, iconSize = 22.dp),
}

@Immutable
internal data class InfinityButtonVisualSpec(
    val topFill: Color,
    val bottomFill: Color,
    val content: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val topGlint: Color,
    val topGlintWidth: Dp = 0.75.dp,
)

@Composable
internal fun resolveInfinityButtonSpec(
    variant: InfinityButtonVariant,
    enabled: Boolean,
    accentOverride: Color? = null,
): InfinityButtonVisualSpec {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val frosted = LocalFrostedChromeMaterial.current?.isFrosted == true
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian || frosted

    if (!enabled) {
        val disabledFill = if (dark) InfinityPureWhite.copy(alpha = 0.06f) else scheme.onSurface.copy(alpha = 0.07f)
        return InfinityButtonVisualSpec(
            topFill = disabledFill,
            bottomFill = disabledFill,
            content = scheme.onSurface.copy(alpha = 0.38f),
            borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.onSurface.copy(alpha = 0.10f),
            borderWidth = 0.6.dp,
            topGlint = Color.Transparent,
        )
    }

    val accent = accentOverride ?: scheme.primary
    return when (variant) {
        InfinityButtonVariant.Primary -> if (dark) {
            InfinityButtonVisualSpec(
                topFill = lerp(InfinityObsidianMenuSelected, accent, 0.36f),
                bottomFill = lerp(InfinityObsidianDialogContainer, accent, 0.22f),
                content = lerp(accent, InfinityPureWhite, 0.54f),
                borderColor = accent.copy(alpha = 0.84f),
                borderWidth = 1.dp,
                topGlint = lerp(accent, InfinityPureWhite, 0.42f).copy(alpha = 0.72f),
                topGlintWidth = 0.85.dp,
            )
        } else {
            InfinityButtonVisualSpec(
                topFill = lerp(accent, InfinityPureWhite, 0.07f),
                bottomFill = lerp(accent, InfinityPureBlack, 0.10f),
                content = if (accentOverride == null) scheme.onPrimary else InfinityPureWhite,
                borderColor = accent.copy(alpha = 0.82f),
                borderWidth = 0.85.dp,
                topGlint = InfinityPureWhite.copy(alpha = 0.30f),
            )
        }

        InfinityButtonVariant.AccentSurface -> InfinityButtonVisualSpec(
            topFill = if (dark) (if (frosted) accent.copy(alpha = 0.16f) else lerp(InfinityObsidianMenuSelected, accent, 0.16f)) else accent.copy(alpha = 0.11f),
            bottomFill = if (dark) (if (frosted) accent.copy(alpha = 0.09f) else lerp(InfinityObsidianDialogContainer, accent, 0.09f)) else accent.copy(alpha = 0.06f),
            content = if (dark) lerp(accent, InfinityPureWhite, 0.22f) else lerp(accent, InfinityPureBlack, 0.16f),
            borderColor = accent.copy(alpha = if (dark) 0.42f else 0.34f),
            borderWidth = 0.8.dp,
            topGlint = if (dark) accent.copy(alpha = 0.38f) else Color.Transparent,
        )

        InfinityButtonVariant.Surface -> if (dark && !obsidian) {
            val liftFill = scheme.onSurface.copy(alpha = 0.08f)
            InfinityButtonVisualSpec(
                topFill = liftFill,
                bottomFill = liftFill,
                content = accentOverride ?: scheme.onSurface,
                borderColor = scheme.onSurface.copy(alpha = 0.12f),
                borderWidth = 0.6.dp,
                topGlint = Color.Transparent,
            )
        } else {
            InfinityButtonVisualSpec(
                topFill = if (dark) (if (frosted) InfinityPureWhite.copy(alpha = 0.10f) else InfinityObsidianDialogChip) else scheme.surfaceContainerLowest,
                bottomFill = if (dark) (if (frosted) InfinityPureWhite.copy(alpha = 0.045f) else InfinityObsidianDialogContainer) else lerp(scheme.surfaceContainerLowest, scheme.onSurface, 0.03f),
                content = accentOverride ?: scheme.onSurface,
                borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.72f),
                borderWidth = 0.8.dp,
                topGlint = if (dark) InfinityPureWhite.copy(alpha = 0.20f) else Color.Transparent,
            )
        }

        InfinityButtonVariant.Outline -> InfinityButtonVisualSpec(
            topFill = Color.Transparent,
            bottomFill = Color.Transparent,
            content = accentOverride ?: scheme.onSurface,
            borderColor = accentOverride?.copy(alpha = if (dark) 0.48f else 0.42f)
                ?: if (dark) InfinityPureWhite.copy(alpha = 0.22f) else scheme.outline.copy(alpha = 0.40f),
            borderWidth = 0.8.dp,
            topGlint = if (dark) (accentOverride ?: InfinityPureWhite).copy(alpha = 0.12f) else Color.Transparent,
        )

        InfinityButtonVariant.Subtle -> InfinityButtonVisualSpec(
            topFill = if (dark) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.042f),
            bottomFill = if (dark) InfinityPureWhite.copy(alpha = 0.03f) else scheme.onSurface.copy(alpha = 0.032f),
            content = accentOverride ?: scheme.onSurface.copy(alpha = 0.88f),
            borderColor = accentOverride?.copy(alpha = 0.24f)
                ?: if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.52f),
            borderWidth = 0.55.dp,
            topGlint = Color.Transparent,
        )

        InfinityButtonVariant.Destructive -> if (dark) {
            InfinityButtonVisualSpec(
                topFill = lerp(InfinityObsidianMenuSelected, scheme.error, 0.34f),
                bottomFill = lerp(InfinityObsidianDialogContainer, scheme.error, 0.20f),
                content = lerp(scheme.error, InfinityPureWhite, 0.42f),
                borderColor = scheme.error.copy(alpha = 0.82f),
                borderWidth = 1.dp,
                topGlint = lerp(scheme.error, InfinityPureWhite, 0.30f).copy(alpha = 0.65f),
                topGlintWidth = 0.85.dp,
            )
        } else {
            InfinityButtonVisualSpec(
                topFill = lerp(scheme.error, InfinityPureWhite, 0.06f),
                bottomFill = lerp(scheme.error, InfinityPureBlack, 0.10f),
                content = scheme.onError,
                borderColor = scheme.error,
                borderWidth = 0.85.dp,
                topGlint = InfinityPureWhite.copy(alpha = 0.24f),
            )
        }

        InfinityButtonVariant.DestructiveSurface -> InfinityButtonVisualSpec(
            topFill = if (dark) lerp(InfinityObsidianMenuSelected, scheme.error, 0.13f) else scheme.error.copy(alpha = 0.08f),
            bottomFill = if (dark) lerp(InfinityObsidianDialogContainer, scheme.error, 0.08f) else scheme.error.copy(alpha = 0.05f),
            content = scheme.error,
            borderColor = scheme.error.copy(alpha = 0.40f),
            borderWidth = 0.8.dp,
            topGlint = if (dark) scheme.error.copy(alpha = 0.28f) else Color.Transparent,
        )
    }
}

internal fun defaultButtonHaptic(variant: InfinityButtonVariant): InfinityHapticEvent = when (variant) {
    InfinityButtonVariant.Primary -> InfinityHapticEvent.PRIMARY_ACTION
    InfinityButtonVariant.Destructive,
    InfinityButtonVariant.DestructiveSurface -> InfinityHapticEvent.DESTRUCTIVE
    InfinityButtonVariant.AccentSurface,
    InfinityButtonVariant.Surface,
    InfinityButtonVariant.Outline,
    InfinityButtonVariant.Subtle -> InfinityHapticEvent.TAP
}

/** 全站统一胶囊按钮底壳：供 [InfinityButton] 及分体胶囊 [InfinitySplitPillButton] 共享。 */
@Composable
internal fun InfinityButtonSurface(
    onClick: () -> Unit,
    variant: InfinityButtonVariant,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    glintCornerRadius: Dp = 22.dp,
    minHeight: Dp = InfinityButtonSize.Standard.minHeight,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    accentOverride: Color? = null,
    haptic: InfinityHapticEvent? = defaultButtonHaptic(variant),
    content: @Composable RowScope.(contentColor: Color) -> Unit,
) {
    val spec = resolveInfinityButtonSpec(variant = variant, enabled = enabled, accentOverride = accentOverride)
    val haptics = LocalInfinityHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animationsEnabled = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsEnabled) 0.975f else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) 60 else InfinityMotion.DurationShort,
            easing = InfinityMotion.EmphasizedDecelerate,
        ),
        label = "infinityButtonPressScale",
    )

    CompositionLocalProvider(LocalContentColor provides spec.content) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .heightIn(min = minHeight)
                .clip(shape)
                .drawWithCache {
                    val bgBrush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
                    onDrawBehind { drawRect(brush = bgBrush) }
                }
                .obsidianTopGlint(spec.topGlint, cornerRadius = glintCornerRadius, strokeWidth = spec.topGlintWidth)
                .then(
                    if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                        Modifier.border(spec.borderWidth, spec.borderColor, shape)
                    } else {
                        Modifier
                    },
                )
                .infinityPointerHand(enabled)
                .clickable(
                    interactionSource = interactionSource,
                    indication = InfinityIndication,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = {
                        val beforeSeq = haptics.dispatchSeq
                        onClick()
                        if (haptics.dispatchSeq == beforeSeq) {
                            haptic?.let(haptics::perform)
                        }
                    },
                )
                .padding(contentPadding),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                content(spec.content)
            }
        }
    }
}

/**
 * 全站统一文本/图文胶囊按钮（方案 C · 微光暗夜光轨胶囊）。
 *
 * 自动保证 `>= 48.dp` 触控区、单行省略不折行、键鼠手型光标、零重组按压缩放与毛玻璃面板透膜自适应。
 */
@Composable
fun InfinityButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: InfinityButtonVariant = InfinityButtonVariant.Surface,
    size: InfinityButtonSize = InfinityButtonSize.Standard,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    accentOverride: Color? = null,
) {
    val labelStyle = when (size) {
        InfinityButtonSize.Compact -> MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
        InfinityButtonSize.Standard -> MaterialTheme.typography.labelLarge.copy(fontSize = 14.5.sp)
        InfinityButtonSize.Large -> MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp)
    }
    val weight = if (variant == InfinityButtonVariant.Primary || variant == InfinityButtonVariant.Destructive) {
        FontWeight.SemiBold
    } else {
        FontWeight.Medium
    }
    val horizontalPad = when {
        size == InfinityButtonSize.Compact -> size.horizontalPadding
        icon != null || trailingIcon != null -> (size.horizontalPadding - 2.dp).coerceAtLeast(12.dp)
        else -> size.horizontalPadding
    }
    InfinityButtonSurface(
        onClick = onClick,
        variant = variant,
        modifier = modifier,
        enabled = enabled,
        shape = CircleShape,
        glintCornerRadius = size.minHeight / 2,
        minHeight = size.minHeight,
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = size.verticalPadding),
        accentOverride = accentOverride,
    ) { contentColor ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(size.iconSpacing),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(size.iconSize))
            }
            Text(
                text = text,
                style = labelStyle,
                fontWeight = weight,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingIcon != null) {
                Icon(
                    trailingIcon,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(size.iconSize),
                )
            }
        }
    }
}

/** 自定义槽位重载：承接带进度指示器或复合图标的胶囊按钮。 */
@Composable
fun InfinityButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: InfinityButtonVariant = InfinityButtonVariant.Primary,
    size: InfinityButtonSize = InfinityButtonSize.Standard,
    enabled: Boolean = true,
    accentOverride: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = size.horizontalPadding, vertical = size.verticalPadding),
    content: @Composable RowScope.() -> Unit,
) {
    InfinityButtonSurface(
        onClick = onClick,
        variant = variant,
        modifier = modifier,
        enabled = enabled,
        shape = CircleShape,
        glintCornerRadius = size.minHeight / 2,
        minHeight = size.minHeight,
        contentPadding = contentPadding,
        accentOverride = accentOverride,
    ) {
        content()
    }
}

/**
 * 全站统一圆形图标按钮：替代原生 `IconButton` / `FilledTonalIconButton` / `OutlinedIconButton`。
 * 始终保持 `>= 48.dp` 触控区，按压反馈精准裁切于圆形可视轮廓内。
 */
@Composable
fun InfinityIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: InfinityIconButtonVariant = InfinityIconButtonVariant.Ghost,
    size: InfinityIconButtonSize = InfinityIconButtonSize.Standard,
    enabled: Boolean = true,
    contentDescription: String? = null,
    accentOverride: Color? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val haptics = LocalInfinityHaptics.current
    val defaultHaptic = when (variant) {
        InfinityIconButtonVariant.Primary -> InfinityHapticEvent.PRIMARY_ACTION
        InfinityIconButtonVariant.DestructiveSurface -> InfinityHapticEvent.DESTRUCTIVE
        InfinityIconButtonVariant.Surface,
        InfinityIconButtonVariant.Outline -> InfinityHapticEvent.TAP
        InfinityIconButtonVariant.Ghost -> null
    }
    val spec = when {
        variant == InfinityIconButtonVariant.Ghost -> InfinityButtonVisualSpec(
            topFill = Color.Transparent,
            bottomFill = Color.Transparent,
            content = when {
                !enabled -> scheme.onSurface.copy(alpha = 0.38f)
                accentOverride != null -> accentOverride
                else -> scheme.onSurface
            },
            borderColor = Color.Transparent,
            borderWidth = 0.dp,
            topGlint = Color.Transparent,
        )
        variant == InfinityIconButtonVariant.Surface ->
            resolveInfinityButtonSpec(InfinityButtonVariant.Surface, enabled, accentOverride)
        variant == InfinityIconButtonVariant.Outline ->
            resolveInfinityButtonSpec(InfinityButtonVariant.Outline, enabled, accentOverride)
        variant == InfinityIconButtonVariant.Primary ->
            resolveInfinityButtonSpec(InfinityButtonVariant.Primary, enabled, accentOverride)
        else ->
            resolveInfinityButtonSpec(InfinityButtonVariant.DestructiveSurface, enabled, accentOverride)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animationsEnabled = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsEnabled) 0.94f else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) 60 else InfinityMotion.DurationShort,
            easing = InfinityMotion.EmphasizedDecelerate,
        ),
        label = "infinityIconPressScale",
    )

    val a11yModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    CompositionLocalProvider(LocalContentColor provides spec.content) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .then(a11yModifier)
                .infinityPointerHand(enabled)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = {
                        val beforeSeq = haptics.dispatchSeq
                        onClick()
                        if (haptics.dispatchSeq == beforeSeq) {
                            defaultHaptic?.let(haptics::perform)
                        }
                    },
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(size.visualSize)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(CircleShape)
                    .drawWithCache {
                        val bgBrush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
                        onDrawBehind {
                            if (spec.topFill.alpha > 0f || spec.bottomFill.alpha > 0f) {
                                drawRect(brush = bgBrush)
                            } else if (dark && variant == InfinityIconButtonVariant.Ghost && pressed) {
                                drawRect(color = InfinityPureWhite.copy(alpha = 0.06f))
                            }
                        }
                    }
                    .obsidianTopGlint(spec.topGlint, cornerRadius = size.visualSize / 2, strokeWidth = 0.65.dp)
                    .then(
                        if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                            Modifier.border(spec.borderWidth, spec.borderColor, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .pressFeedback(interactionSource, CircleShape),
            ) {
                content()
            }
        }
    }
}

/** 快捷重载：直接传入矢量图标与无障碍名称。 */
@Composable
fun InfinityIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: InfinityIconButtonVariant = InfinityIconButtonVariant.Ghost,
    size: InfinityIconButtonSize = InfinityIconButtonSize.Standard,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    InfinityIconButton(
        onClick = onClick,
        modifier = modifier,
        variant = variant,
        size = size,
        enabled = enabled,
        contentDescription = contentDescription,
        accentOverride = tint,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LocalContentColor.current,
            modifier = Modifier.size(size.iconSize),
        )
    }
}

/**
 * 全站统一零模糊悬浮行动胶囊（替代原生 MD3 `FloatingActionButton` / `SmallFloatingActionButton` / `ExtendedFloatingActionButton`）。
 */
@Composable
fun InfinityFloatingActionButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    primary: Boolean = true,
    compact: Boolean = false,
    enabled: Boolean = true,
) {
    val height = when {
        compact -> 44.dp
        text != null -> 48.dp
        else -> 52.dp
    }
    val variant = if (primary) InfinityButtonVariant.Primary else InfinityButtonVariant.Surface
    val scheme = MaterialTheme.colorScheme
    val iconTintOverride = if (primary) null else scheme.primary
    val a11yMod = if (text == null && contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    InfinityButtonSurface(
        onClick = onClick,
        variant = variant,
        modifier = modifier
            .then(a11yMod)
            .then(if (text == null) Modifier.size(height) else Modifier),
        enabled = enabled,
        shape = CircleShape,
        glintCornerRadius = height / 2,
        minHeight = height,
        contentPadding = if (text == null) PaddingValues(0.dp) else PaddingValues(horizontal = 18.dp, vertical = 8.dp),
    ) { contentColor ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (text != null) null else contentDescription,
                tint = iconTintOverride ?: contentColor,
                modifier = Modifier.size(if (compact) 20.dp else 22.dp),
            )
            if (text != null) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
