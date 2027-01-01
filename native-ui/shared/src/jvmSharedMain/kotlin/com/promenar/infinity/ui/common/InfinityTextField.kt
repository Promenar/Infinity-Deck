package com.promenar.infinity.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.isPureBlack
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors

@Immutable
internal data class InfinityTextFieldVisualSpec(
    val topFill: Color,
    val bottomFill: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val topGlint: Color,
    val labelColor: Color,
    val textColor: Color,
    val placeholderColor: Color,
    val iconColor: Color,
    val supportingColor: Color,
    val cursorColor: Color,
)

@Composable
internal fun resolveInfinityTextFieldSpec(
    focused: Boolean,
    isError: Boolean,
    enabled: Boolean,
): InfinityTextFieldVisualSpec {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val frosted = LocalFrostedChromeMaterial.current?.isFrosted == true
    val obsidian = LocalInfinitySurfaceMood.current == InfinitySurfaceMood.Obsidian || frosted

    if (!enabled) {
        val disabledFill = if (dark) InfinityPureWhite.copy(alpha = 0.04f) else scheme.onSurface.copy(alpha = 0.045f)
        val disabledText = scheme.onSurface.copy(alpha = 0.38f)
        return InfinityTextFieldVisualSpec(
            topFill = disabledFill,
            bottomFill = disabledFill,
            borderColor = if (dark && obsidian) InfinityPureWhite.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.42f),
            borderWidth = 0.8.dp,
            topGlint = Color.Transparent,
            labelColor = disabledText,
            textColor = disabledText,
            placeholderColor = disabledText,
            iconColor = disabledText,
            supportingColor = disabledText,
            cursorColor = scheme.primary,
        )
    }

    val accent = if (isError) scheme.error else scheme.primary
    val topFill = when {
        scheme.isPureBlack && focused -> lerp(scheme.surface, accent, 0.08f)
        scheme.isPureBlack -> scheme.surface
        dark && frosted && focused -> accent.copy(alpha = 0.12f)
        dark && frosted -> InfinityPureWhite.copy(alpha = 0.06f)
        dark && obsidian && focused -> lerp(LocalDeckSurfaces.current.solidContainer, accent, 0.08f)
        dark && obsidian -> LocalDeckSurfaces.current.solidContainer
        dark -> scheme.surfaceContainerLow
        focused -> lerp(scheme.surfaceContainerLowest, accent, 0.04f)
        else -> scheme.surfaceContainerLow
    }
    val bottomFill = when {
        scheme.isPureBlack -> scheme.surface
        dark && frosted -> InfinityPureWhite.copy(alpha = 0.035f)
        dark && obsidian -> LocalDeckSurfaces.current.dialogChip
        dark -> scheme.surfaceContainerLow
        else -> scheme.surfaceContainerLowest
    }
    val targetBorderColor = when {
        isError -> scheme.error.copy(alpha = 0.88f)
        focused -> accent.copy(alpha = if (obsidian) 0.86f else 0.90f)
        dark && obsidian -> InfinityPureWhite.copy(alpha = 0.16f)
        else -> scheme.outlineVariant.copy(alpha = 0.72f)
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "infinityTextFieldBorderColor",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused || isError) 1.2.dp else 0.8.dp,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "infinityTextFieldBorderWidth",
    )
    val labelTarget = when {
        isError -> scheme.error
        focused -> accent
        else -> scheme.onSurfaceVariant
    }
    val labelColor by animateColorAsState(
        targetValue = labelTarget,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "infinityTextFieldLabelColor",
    )
    val topGlint = when {
        dark && obsidian && (focused || isError) -> lerp(accent, InfinityPureWhite, 0.40f).copy(alpha = 0.45f)
        dark && obsidian -> InfinityPureWhite.copy(alpha = 0.10f)
        else -> Color.Transparent
    }

    return InfinityTextFieldVisualSpec(
        topFill = topFill,
        bottomFill = bottomFill,
        borderColor = borderColor,
        borderWidth = borderWidth,
        topGlint = topGlint,
        labelColor = labelColor,
        textColor = scheme.onSurface,
        placeholderColor = scheme.onSurfaceVariant.copy(alpha = 0.65f),
        iconColor = if (focused || isError) accent else scheme.onSurfaceVariant,
        supportingColor = if (isError) scheme.error else scheme.onSurfaceVariant,
        cursorColor = accent,
    )
}

/**
 * Infinity Deck 全站统一表单输入框（黑曜石微光凹槽 · 与方案 C 光轨按钮同源）。
 *
 * - 零实时模糊，嵌套于毛玻璃面板时自动读取 [LocalFrostedChromeMaterial] 切换半透膜底；
 * - 调用方传入的 [modifier]（含 `testTag`、`focusRequester`、`onKeyEvent`）直接绑定至根节点 [BasicTextField]，
 *   保证 Compose UI 语义与输入测试 100% 兼容；
 * - 强制应用 [forInput] 换行策略，编辑态不触发整段回流。
 */
@Composable
fun InfinityTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = InfinityShapeTokens.Field,
    compact: Boolean = false,
) {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val focused by resolvedInteraction.collectIsFocusedAsState()
    val spec = resolveInfinityTextFieldSpec(focused = focused, isError = isError, enabled = enabled)
    val effectiveTextStyle = textStyle.copy(color = spec.textColor).forInput()

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(
            if (isError) Modifier.semantics { error("") } else Modifier,
        ),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = effectiveTextStyle.forInput(),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        interactionSource = resolvedInteraction,
        cursorBrush = SolidColor(spec.cursorColor),
        decorationBox = { innerTextField ->
            InfinityTextFieldDecoration(
                isEmpty = value.isEmpty(),
                spec = spec,
                shape = shape,
                singleLine = singleLine,
                compact = compact,
                isError = isError,
                textStyle = effectiveTextStyle.forInput(),
                label = label,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                prefix = prefix,
                suffix = suffix,
                supportingText = supportingText,
                innerTextField = innerTextField,
            )
        },
    )
}

/** [TextFieldValue] 重载，支持需要光标/选区精确控制的场景。 */
@Composable
fun InfinityTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = InfinityShapeTokens.Field,
    compact: Boolean = false,
) {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val focused by resolvedInteraction.collectIsFocusedAsState()
    val spec = resolveInfinityTextFieldSpec(focused = focused, isError = isError, enabled = enabled)
    val effectiveTextStyle = textStyle.copy(color = spec.textColor).forInput()

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(
            if (isError) Modifier.semantics { error("") } else Modifier,
        ),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = effectiveTextStyle.forInput(),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        interactionSource = resolvedInteraction,
        cursorBrush = SolidColor(spec.cursorColor),
        decorationBox = { innerTextField ->
            InfinityTextFieldDecoration(
                isEmpty = value.text.isEmpty(),
                spec = spec,
                shape = shape,
                singleLine = singleLine,
                compact = compact,
                isError = isError,
                textStyle = effectiveTextStyle.forInput(),
                label = label,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                prefix = prefix,
                suffix = suffix,
                supportingText = supportingText,
                innerTextField = innerTextField,
            )
        },
    )
}

@Composable
private fun InfinityTextFieldDecoration(
    isEmpty: Boolean,
    spec: InfinityTextFieldVisualSpec,
    shape: Shape,
    singleLine: Boolean,
    compact: Boolean,
    isError: Boolean,
    textStyle: TextStyle,
    label: (@Composable () -> Unit)?,
    placeholder: (@Composable () -> Unit)?,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
    prefix: (@Composable () -> Unit)?,
    suffix: (@Composable () -> Unit)?,
    supportingText: (@Composable () -> Unit)?,
    innerTextField: @Composable () -> Unit,
) {
    val minFieldHeight = if (compact) 44.dp else 48.dp
    val verticalPad = if (compact) 10.dp else 12.dp
    val startPad = if (leadingIcon != null) 10.dp else 14.dp
    val endPad = if (trailingIcon != null) 8.dp else 14.dp

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (label != null) {
            CompositionLocalProvider(
                LocalContentColor provides spec.labelColor,
                LocalTextStyle provides MaterialTheme.typography.labelMedium.copy(color = spec.labelColor),
            ) {
                Box(modifier = Modifier.padding(start = 2.dp)) {
                    label()
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minFieldHeight)
                .clip(shape)
                .drawWithCache {
                    val bgBrush = Brush.verticalGradient(listOf(spec.topFill, spec.bottomFill))
                    onDrawBehind { drawRect(brush = bgBrush) }
                }
                .obsidianTopGlint(spec.topGlint, cornerRadius = 14.dp, strokeWidth = 0.75.dp)
                .border(spec.borderWidth, spec.borderColor, shape)
                .padding(start = startPad, end = endPad, top = verticalPad, bottom = verticalPad),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (leadingIcon != null) {
                CompositionLocalProvider(LocalContentColor provides spec.iconColor) {
                    Box(contentAlignment = Alignment.Center) {
                        leadingIcon()
                    }
                }
            }
            if (prefix != null) {
                CompositionLocalProvider(
                    LocalContentColor provides spec.placeholderColor,
                    LocalTextStyle provides textStyle.copy(color = spec.placeholderColor),
                ) {
                    prefix()
                }
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (isEmpty && placeholder != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides spec.placeholderColor,
                        LocalTextStyle provides textStyle.copy(color = spec.placeholderColor),
                    ) {
                        placeholder()
                    }
                }
                innerTextField()
            }
            if (suffix != null) {
                CompositionLocalProvider(
                    LocalContentColor provides spec.placeholderColor,
                    LocalTextStyle provides textStyle.copy(color = spec.placeholderColor),
                ) {
                    suffix()
                }
            }
            if (trailingIcon != null) {
                CompositionLocalProvider(LocalContentColor provides spec.iconColor) {
                    Box(contentAlignment = Alignment.Center) {
                        trailingIcon()
                    }
                }
            }
        }

        if (supportingText != null) {
            CompositionLocalProvider(
                LocalContentColor provides spec.supportingColor,
                LocalTextStyle provides MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = spec.supportingColor,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .then(
                            if (isError) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                        ),
                ) {
                    supportingText()
                }
            }
        }
    }
}
