package com.promenar.infinity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.compositeOver
import com.promenar.infinity.ui.theme.InfinitySpacing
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.isPureBlack
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * Infinity Deck 全站统一按钮语义层级（精密微边扁平 · Flat Precision）。
 *
 * 零实时模糊、零拟物渐变与零顶缘高光契约：
 * - 不调用任何 RenderEffect / FrostedBackdrop，杜绝与毛玻璃面板嵌套导致二次离屏合成；
 * - 主行动与危险主操作采用纯色高对比实底，一眼锚定唯一主操作；
 * - 次级与强调次按钮采用纯色低透微染底面 + 克制 0.5–0.75dp 发丝线描边，与扁平分段控件和分组卡片浑然一体；
 * - 嵌套于毛玻璃面板内时自动读取 [LocalFrostedChromeMaterial] 微调底面透度，零额外模糊开销；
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
    Compact(minHeight = 32.dp, horizontalPadding = 11.dp, verticalPadding = 2.dp, iconSize = 16.dp, iconSpacing = 5.dp),
    Standard(minHeight = 34.dp, horizontalPadding = 14.dp, verticalPadding = 2.dp, iconSize = 18.dp, iconSpacing = 6.dp),
    Large(minHeight = 34.dp, horizontalPadding = 16.dp, verticalPadding = 2.dp, iconSize = 18.dp, iconSpacing = 6.dp),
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
    val topGlint: Color = Color.Transparent,
    val topGlintWidth: Dp = 0.dp,
) {
    val fill: Color get() = topFill
}

private fun flatButtonSpec(
    fill: Color,
    content: Color,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = 0.dp,
): InfinityButtonVisualSpec = InfinityButtonVisualSpec(
    topFill = fill,
    bottomFill = fill,
    content = content,
    borderColor = borderColor,
    borderWidth = borderWidth,
    topGlint = Color.Transparent,
    topGlintWidth = 0.dp,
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

    if (!enabled) {
        return flatButtonSpec(
            fill = if (dark) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.06f),
            content = scheme.onSurface.copy(alpha = 0.36f),
            borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.onSurface.copy(alpha = 0.08f),
            borderWidth = 0.5.dp,
        )
    }

    val accent = accentOverride ?: scheme.primary
    return when (variant) {
        InfinityButtonVariant.Primary -> {
            val content = if (accentOverride == null) {
                scheme.onPrimary
            } else if (accent.luminance() > 0.36f) {
                InfinityPureBlack
            } else {
                InfinityPureWhite
            }
            flatButtonSpec(
                fill = accent,
                content = content,
            )
        }

        InfinityButtonVariant.AccentSurface -> flatButtonSpec(
            fill = accent.copy(alpha = if (dark) (if (frosted) 0.16f else 0.13f) else 0.10f),
            content = if (dark) lerp(accent, InfinityPureWhite, 0.22f) else lerp(accent, InfinityPureBlack, 0.16f),
            borderColor = accent.copy(alpha = if (dark) 0.28f else 0.26f),
            borderWidth = 0.75.dp,
        )

        InfinityButtonVariant.Surface -> flatButtonSpec(
            fill = when {
                scheme.isPureBlack -> scheme.surface
                dark -> InfinityPureWhite.copy(alpha = if (frosted) 0.10f else 0.08f)
                else -> scheme.surfaceContainerHigh
            },
            content = accentOverride ?: scheme.onSurface,
            borderColor = if (dark) InfinityPureWhite.copy(alpha = if (frosted) 0.14f else 0.12f) else scheme.outlineVariant.copy(alpha = 0.65f),
            borderWidth = 0.6.dp,
        )

        InfinityButtonVariant.Outline -> flatButtonSpec(
            fill = Color.Transparent,
            content = accentOverride ?: scheme.onSurface,
            borderColor = accentOverride?.copy(alpha = if (dark) 0.42f else 0.38f)
                ?: if (dark) InfinityPureWhite.copy(alpha = 0.18f) else scheme.outline.copy(alpha = 0.38f),
            borderWidth = 0.75.dp,
        )

        InfinityButtonVariant.Subtle -> flatButtonSpec(
            fill = if (scheme.isPureBlack) scheme.surface else if (dark) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.045f),
            content = accentOverride ?: scheme.onSurface.copy(alpha = 0.88f),
            borderColor = accentOverride?.copy(alpha = 0.22f)
                ?: if (dark) InfinityPureWhite.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.45f),
            borderWidth = 0.5.dp,
        )

        InfinityButtonVariant.Destructive -> flatButtonSpec(
            fill = scheme.error,
            content = scheme.onError,
        )

        InfinityButtonVariant.DestructiveSurface -> flatButtonSpec(
            fill = scheme.error.copy(alpha = if (dark) 0.12f else 0.09f),
            content = scheme.error,
            borderColor = scheme.error.copy(alpha = if (dark) 0.30f else 0.28f),
            borderWidth = 0.75.dp,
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

/** 仅在提问和保密决策子树内切换到微棱，不影响并列的普通操作与圆形图标。 */
internal val LocalPrecisionActions = staticCompositionLocalOf { false }

@Composable
internal fun PrecisionActions(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPrecisionActions provides true, content = content)
}

internal fun textActionHeight(desktop: Boolean, compact: Boolean): Dp =
    ((if (compact) 32 else 34) - if (desktop) 4 else 0).dp

@Composable
internal fun textActionShape(compact: Boolean, leading: Boolean = false, trailing: Boolean = false): Shape {
    val outer = if (!LocalPrecisionActions.current) 12.dp else if (compact) 8.dp else 10.dp
    val start = if (trailing) 4.dp else outer
    val end = if (leading) 4.dp else outer
    return RoundedCornerShape(start, end, end, start)
}

@Composable
private fun textActionSpec(
    variant: InfinityButtonVariant,
    enabled: Boolean,
    accentOverride: Color?,
): InfinityButtonVisualSpec {
    val c = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val main = variant == InfinityButtonVariant.Primary || variant == InfinityButtonVariant.Destructive
    val danger = variant == InfinityButtonVariant.Destructive || variant == InfinityButtonVariant.DestructiveSurface
    val colored = main || danger || variant == InfinityButtonVariant.AccentSurface
    if (!enabled) return resolveInfinityButtonSpec(variant, false, accentOverride)
    if (LocalPrecisionActions.current) {
        if (colored) return resolveInfinityButtonSpec(variant, true, accentOverride)
        return flatButtonSpec(
            if (c.isPureBlack) c.surface else if (dark) c.onSurface.copy(.075f) else c.surfaceContainerLowest.copy(.78f),
            accentOverride ?: c.onSurface, c.outline.copy(if (dark) .44f else .36f), .8.dp,
        )
    }
    if (!colored) return flatButtonSpec(
        if (c.isPureBlack) c.surface else c.onSurface.copy(if (dark) .07f else .045f),
        accentOverride ?: c.onSurfaceVariant, c.outline.copy(.16f), .5.dp,
    )
    val ink = if (danger) c.error else accentOverride ?: c.primary
    return flatButtonSpec(
        ink.copy(if (main) .115f else .064f), lerp(ink, c.onSurface, if (dark) .09f else .13f),
        ink.copy(if (main) .38f else .19f), .75.dp,
    )
}

/** 点击和键盘焦点在外层，紧凑轮廓与墨迹在内层，不以固定高度压缩大字体。 */
@Composable
internal fun InfinityButtonSurface(
    onClick: () -> Unit,
    variant: InfinityButtonVariant,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    iconOnly: Boolean = false,
    minHeight: Dp = InfinityButtonSize.Standard.minHeight,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    accentOverride: Color? = null,
    haptic: InfinityHapticEvent? = defaultButtonHaptic(variant),
    content: @Composable RowScope.(contentColor: Color) -> Unit,
) {
    val spec = if (iconOnly) resolveInfinityButtonSpec(variant, enabled, accentOverride)
        else textActionSpec(variant, enabled, accentOverride)
    val haptics = LocalInfinityHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animationsEnabled = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val isDesktop = com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsEnabled) (if (isDesktop) 0.985f else 0.975f) else 1f,
        animationSpec = tween(
            durationMillis = when {
                isDesktop && pressed -> 35
                isDesktop -> 60
                pressed -> 60
                else -> InfinityMotion.DurationShort
            },
            easing = InfinityMotion.EmphasizedDecelerate,
        ),
        label = "infinityButtonPressScale",
    )

    val compact = minHeight <= 32.dp
    val visual = if (iconOnly) minHeight else textActionHeight(isDesktop, compact)
    val hit = if (isDesktop) 36.dp else InfinitySpacing.MinimumTouchTarget
    val outline = shape ?: textActionShape(compact)
    val hover by interactionSource.collectIsHoveredAsState()
    val focus by interactionSource.collectIsFocusedAsState()
    val tint = when {
        !enabled -> 0f
        pressed -> .13f
        hover -> .075f
        else -> 0f
    }
    val transitionMs = if (!animationsEnabled) 0 else if (pressed) 60 else 145
    val fill by animateColorAsState(
        spec.content.copy(tint).compositeOver(spec.fill), tween(transitionMs), label = "动作底色",
    )
    val ink by animateColorAsState(spec.content, tween(transitionMs), label = "动作文字")
    val stroke = if (focus) 1.5.dp else spec.borderWidth
    val line = if (focus) ink else spec.borderColor
    CompositionLocalProvider(LocalContentColor provides ink) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .infinityPointerHand(enabled)
                .clickable(
                    interactionSource = interactionSource, indication = null,
                    enabled = enabled, role = Role.Button,
                    onClick = {
                        val beforeSeq = haptics.dispatchSeq
                        onClick()
                        if (haptics.dispatchSeq == beforeSeq) haptic?.let(haptics::perform)
                    },
                )
                .sizeIn(minHeight = hit, minWidth = hit)
                .wrapContentHeight()
                .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .heightIn(min = visual)
                .clip(outline)
                .background(fill)
                .then(if (stroke > 0.dp) Modifier.border(stroke, line, outline) else Modifier)
                .indication(interactionSource, InfinityIndication)
                .padding(contentPadding),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                content(ink)
            }
        }
    }
}

/**
 * 全站统一文字与图文按钮（精密微边扁平 · Flat Precision）。
 *
 * 移动端默认保留 `48.dp` 触控区、单行省略不折行、键鼠手型光标、零重组按压缩放与毛玻璃面板透度自适应。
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

/** 自定义槽位重载：承接带进度指示器或复合图标的文字按钮。 */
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
    val isDesktop = com.promenar.infinity.platform.LocalPlatformCapabilities.current.isDesktop
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsEnabled) (if (isDesktop) 0.96f else 0.94f) else 1f,
        animationSpec = tween(
            durationMillis = when {
                isDesktop && pressed -> 35
                isDesktop -> 60
                pressed -> 60
                else -> InfinityMotion.DurationShort
            },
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
                    .then(
                        when {
                            spec.fill.alpha > 0f -> Modifier.background(spec.fill)
                            dark && variant == InfinityIconButtonVariant.Ghost && pressed ->
                                Modifier.background(InfinityPureWhite.copy(alpha = 0.06f))
                            else -> Modifier
                        },
                    )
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
        shape = if (text == null) CircleShape else null,
        iconOnly = text == null,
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
