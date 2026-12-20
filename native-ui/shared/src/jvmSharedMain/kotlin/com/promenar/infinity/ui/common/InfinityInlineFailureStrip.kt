package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 由 [InfinityOpticalVeilContainer] 向下注入的当前条带语义色，使内部微动作钮自动与条带同频染色。 */
internal val LocalInfinityStripAccent = compositionLocalOf<Color?> { null }

/** 光学左渐隐雾带内微动作按钮的视觉权重分层。 */
enum class InfinityStripActionTone {
    /** 语义主动作：主题淡染微底 + 0.5dp 发丝微边（生成 / 重试 / 存入工作区 / 去处理）。 */
    Primary,

    /** 柔和次动作：极轻中性微底无硬框（微调 / 换模型 / 刷新 / 详情）。 */
    Secondary,

    /** 静默收口动作：极低存在感轻底 + 次级前景色，替代突兀孤立的「×」（暂不 / 忽略 / 收起）。 */
    QuietDismiss,
}

private val OpticalVeilShape = RoundedCornerShape(
    topStart = 2.dp,
    bottomStart = 2.dp,
    topEnd = 8.dp,
    bottomEnd = 8.dp,
)

private val StripActionChipShape = RoundedCornerShape(6.dp)

/**
 * 全站统一沉浸式内联条底座：「光学左渐隐雾带（Obsidian Optical Veil）」。
 * - 零封闭圆角方盒、零外轮廓硬框；
 * - 左侧 2dp 纵向柔化语义光学竖标 + 水平右向渐隐雾带（深色 11%→3.5%→0% / 浅色 8%→2.5%→0%），自然消融进背景画布；
 * - [onSwipeDismiss] 非空时提供流畅的左滑忽略手势，与底部 [InfinityStripActionTone.QuietDismiss] 微动作构成双路径收口。
 */
@Composable
fun InfinityOpticalVeilContainer(
    accent: Color,
    modifier: Modifier = Modifier,
    intensityBoost: Float = 0f,
    onSwipeDismiss: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    val boost = intensityBoost.coerceIn(0f, 1f)
    val startAlpha = (if (dark) 0.11f else 0.08f) + boost * (if (dark) 0.10f else 0.08f)
    val midAlpha = (if (dark) 0.035f else 0.025f) + boost * (if (dark) 0.04f else 0.03f)
    val veilBrush = Brush.horizontalGradient(
        0.0f to accent.copy(alpha = startAlpha),
        0.55f to accent.copy(alpha = midAlpha),
        1.0f to Color.Transparent,
    )
    val railCoreAlpha = ((if (dark) 0.90f else 0.82f) + boost * 0.10f).coerceAtMost(1f)
    val railBrush = Brush.verticalGradient(
        0.0f to accent.copy(alpha = 0.25f),
        0.2f to accent.copy(alpha = railCoreAlpha),
        0.8f to accent.copy(alpha = railCoreAlpha),
        1.0f to accent.copy(alpha = 0.25f),
    )

    val swipeModifier = if (onSwipeDismiss != null) {
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        val animationsEnabled = rememberAnimationsEnabled() && !LocalInspectionMode.current
        val haptics = LocalInfinityHaptics.current
        val offsetX = remember(onSwipeDismiss) { Animatable(0f) }
        val thresholdPx = with(density) { 88.dp.toPx() }
        Modifier
            .graphicsLayer {
                translationX = offsetX.value
                alpha = (1f + (offsetX.value / (thresholdPx * 1.8f))).coerceIn(0.25f, 1f)
            }
            .pointerInput(onSwipeDismiss, thresholdPx, animationsEnabled) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (offsetX.value + dragAmount).coerceIn(-thresholdPx * 1.6f, 0f)
                        scope.launch { offsetX.snapTo(next) }
                    },
                    onDragEnd = {
                        if (offsetX.value <= -thresholdPx) {
                            haptics.perform(InfinityHapticEvent.TAP)
                            scope.launch {
                                if (animationsEnabled) {
                                    offsetX.animateTo(
                                        targetValue = -thresholdPx * 2.2f,
                                        animationSpec = tween(InfinityMotion.DurationShort),
                                    )
                                }
                                onSwipeDismiss()
                            }
                        } else {
                            scope.launch {
                                if (animationsEnabled) {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(InfinityMotion.DurationShort),
                                    )
                                } else {
                                    offsetX.snapTo(0f)
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            if (animationsEnabled) {
                                offsetX.animateTo(0f, tween(InfinityMotion.DurationShort))
                            } else {
                                offsetX.snapTo(0f)
                            }
                        }
                    },
                )
            }
    } else {
        Modifier
    }

    CompositionLocalProvider(LocalInfinityStripAccent provides accent) {
        Box(
            modifier = modifier
                .then(swipeModifier)
                .fillMaxWidth()
                .clip(OpticalVeilShape)
                .background(veilBrush)
                .drawBehind {
                    drawRect(
                        brush = railBrush,
                        topLeft = Offset.Zero,
                        size = Size(2.dp.toPx(), size.height),
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = content,
            )
        }
    }
}

/**
 * 收回 48dp 无障碍触控热区在标准字号下围绕 26dp 视觉微钮产生的多余透明上下留白，
 * 使动作行紧密贴合正文下方，同时保持按钮节点本身完整的 48dp 无障碍热区；大字号或换行时自动退回 0 裁剪。
 */
internal fun Modifier.trimStripActionRowTouchMargin(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val maxSingleLineTouchPx = 48.dp.roundToPx()
    val bleed = if (placeable.height in (32.dp.roundToPx())..maxSingleLineTouchPx) {
        9.dp.roundToPx()
    } else {
        0
    }
    val visualHeight = (placeable.height - bleed * 2).coerceAtLeast(28.dp.roundToPx())
    layout(placeable.width, visualHeight) {
        placeable.placeRelative(0, -bleed)
    }
}

/** 光学左渐隐雾带底部微动作流式行：窄屏/大字号自动换行不截断，常规字号与正文左缘精准对齐。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InfinityStripActionRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: androidx.compose.ui.unit.Dp = 6.dp,
    content: @Composable FlowRowScope.() -> Unit,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .trimStripActionRowTouchMargin(),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 非独立点击的纯视觉微动作提示徽标（用于整行可点的启动/写入暂停横幅，避免嵌套点击语义）。 */
@Composable
internal fun InfinityOpticalVeilActionCue(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
) {
    val dark = MaterialTheme.infinityDomainColors.isDark
    val bg = accent.copy(alpha = if (dark) 0.16f else 0.12f)
    val border = accent.copy(alpha = if (dark) 0.24f else 0.20f)
    Row(
        modifier = modifier
            .heightIn(min = 26.dp)
            .clip(StripActionChipShape)
            .background(bg)
            .border(0.5.dp, border, StripActionChipShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = text,
            style = InfinityTypography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = accent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

/**
 * 光学左渐隐雾带专用的 6dp 柔角低存在感微动作按钮（26dp 视觉高、48dp 无障碍触控热区）：
 * - [InfinityStripActionTone.Primary]：语义淡染微底 + 0.5dp 柔边；
 * - [InfinityStripActionTone.Secondary]：极微中性底面无硬框；
 * - [InfinityStripActionTone.QuietDismiss]：低对比收口轻面（暂不 / 忽略 / 收起），彻底替代孤立「×」。
 */
@Composable
fun InfinityStripActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    tone: InfinityStripActionTone = if (emphasized) InfinityStripActionTone.Primary else InfinityStripActionTone.Secondary,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentOverride: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val accent = accentOverride ?: LocalInfinityStripAccent.current ?: scheme.primary
    val haptics = LocalInfinityHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animationsEnabled = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsEnabled) (if (isDesktop) 0.985f else 0.975f) else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) 55 else InfinityMotion.DurationShort,
            easing = InfinityMotion.EmphasizedDecelerate,
        ),
        label = "strip_action_press_scale",
    )
    val rawBg = when (tone) {
        InfinityStripActionTone.Primary -> accent.copy(alpha = if (dark) 0.16f else 0.12f)
        InfinityStripActionTone.Secondary -> if (dark) InfinityPureWhite.copy(alpha = 0.06f) else scheme.onSurface.copy(alpha = 0.055f)
        InfinityStripActionTone.QuietDismiss -> if (dark) InfinityPureWhite.copy(alpha = 0.035f) else scheme.onSurface.copy(alpha = 0.035f)
    }
    val rawFg = when (tone) {
        InfinityStripActionTone.Primary -> accent
        InfinityStripActionTone.Secondary -> scheme.onSurface.copy(alpha = 0.88f)
        InfinityStripActionTone.QuietDismiss -> scheme.onSurfaceVariant.copy(alpha = 0.78f)
    }
    val rawBorder = when (tone) {
        InfinityStripActionTone.Primary -> accent.copy(alpha = if (dark) 0.24f else 0.20f)
        InfinityStripActionTone.Secondary,
        InfinityStripActionTone.QuietDismiss -> Color.Transparent
    }
    val bg = if (enabled) rawBg else rawBg.copy(alpha = rawBg.alpha * 0.45f)
    val fg = if (enabled) rawFg else scheme.onSurface.copy(alpha = 0.38f)
    val border = if (enabled) rawBorder else rawBorder.copy(alpha = rawBorder.alpha * 0.45f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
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
                        haptics.perform(
                            if (tone == InfinityStripActionTone.Primary) {
                                InfinityHapticEvent.SELECTION
                            } else {
                                InfinityHapticEvent.TAP
                            },
                        )
                    }
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .heightIn(min = 26.dp)
                .clip(StripActionChipShape)
                .background(bg)
                .then(if (border.alpha > 0f) Modifier.border(0.5.dp, border, StripActionChipShape) else Modifier)
                .pressFeedback(interactionSource, StripActionChipShape)
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = InfinityTypography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = if (tone == InfinityStripActionTone.Primary) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 全站统一消息流内联失败条（对话与剧场共用，采用「光学左渐隐雾带」）：
 * - 零封闭红边框卡，左侧 2dp 柔化语义竖标 + 水平渐隐微光雾带；
 * - 动作统一左对齐收于正文下方（支持 [inlineTrailingActions] / [footerActions] + 诊断折展 + 左滑忽略）。
 */
@Composable
fun InfinityInlineFailureStrip(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    detail: String? = null,
    detailTestTag: String? = null,
    titleFontSize: TextUnit = 13.5.sp,
    detailFontSize: TextUnit = 12.sp,
    rawMetaLabel: String? = null,
    rawToggleLabel: String? = null,
    rawToggleContentDescription: String? = null,
    rawToggleTestTag: String? = null,
    rawExpanded: Boolean = false,
    onToggleRawExpanded: (() -> Unit)? = null,
    rawHeaderLabel: String? = null,
    rawPayload: String? = null,
    rawPanelTestTag: String? = null,
    rawCopyLabel: String? = null,
    rawCopied: Boolean = false,
    rawCopyTestTag: String? = null,
    onCopyRaw: (() -> Unit)? = null,
    onSwipeDismiss: (() -> Unit)? = null,
    inlineTrailingActions: (@Composable () -> Unit)? = null,
    footerActions: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = if (dark) domain.ragError else scheme.error
    val hasRawToggle = onToggleRawExpanded != null && !rawToggleLabel.isNullOrBlank()
    val hasFooterRow = hasRawToggle || footerActions != null

    InfinityOpticalVeilContainer(
        accent = accent,
        modifier = modifier,
        onSwipeDismiss = onSwipeDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(15.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (!eyebrow.isNullOrBlank()) {
                    Text(
                        text = eyebrow,
                        style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = accent.copy(alpha = if (dark) 0.92f else 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = title,
                    style = InfinityTypography.bodyMedium.copy(
                        fontSize = titleFontSize,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                )
                if (detail != null) {
                    Text(
                        text = detail,
                        style = InfinityTypography.bodySmall.copy(
                            fontSize = detailFontSize,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (detailTestTag != null) Modifier.testTag(detailTestTag) else Modifier,
                    )
                }
            }
        }

        if (inlineTrailingActions != null && !hasFooterRow) {
            InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
                inlineTrailingActions()
            }
        }

        if (hasFooterRow) {
            InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
                footerActions?.invoke()
                if (hasRawToggle && onToggleRawExpanded != null) {
                    val toggleInteraction = remember { MutableInteractionSource() }
                    val toggleBg = if (rawExpanded) {
                        accent.copy(alpha = if (dark) 0.14f else 0.09f)
                    } else if (dark) {
                        InfinityPureWhite.copy(alpha = 0.06f)
                    } else {
                        scheme.onSurface.copy(alpha = 0.055f)
                    }
                    val toggleBorder = if (rawExpanded) {
                        accent.copy(alpha = if (dark) 0.28f else 0.22f)
                    } else {
                        Color.Transparent
                    }
                    val toggleContent = if (rawExpanded) accent else scheme.onSurfaceVariant
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .then(if (rawToggleTestTag != null) Modifier.testTag(rawToggleTestTag) else Modifier)
                            .then(
                                if (!rawToggleContentDescription.isNullOrBlank()) {
                                    Modifier.semantics { contentDescription = rawToggleContentDescription }
                                } else {
                                    Modifier
                                },
                            )
                            .minimumInteractiveComponentSize()
                            .infinityPointerHand()
                            .clickable(
                                interactionSource = toggleInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onToggleRawExpanded,
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 26.dp)
                                .clip(StripActionChipShape)
                                .background(toggleBg)
                                .then(if (toggleBorder.alpha > 0f) Modifier.border(0.5.dp, toggleBorder, StripActionChipShape) else Modifier)
                                .pressFeedback(toggleInteraction, StripActionChipShape)
                                .padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (!rawMetaLabel.isNullOrBlank()) {
                                Text(
                                    text = rawMetaLabel,
                                    style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                                    color = toggleContent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = "·",
                                    style = InfinityTypography.labelSmall,
                                    color = toggleContent.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Text(
                                text = rawToggleLabel.orEmpty(),
                                style = InfinityTypography.labelMedium.copy(fontSize = 12.sp),
                                color = toggleContent,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Icon(
                                imageVector = if (rawExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = toggleContent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        if (!rawPayload.isNullOrBlank()) {
            AnimatedVisibility(
                visible = rawExpanded,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                Surface(
                    shape = InfinityShapeTokens.Small,
                    color = if (dark) InfinityObsidianSolidContainer else scheme.surfaceContainerLowest,
                    contentColor = scheme.onSurfaceVariant,
                    border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.34f else 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp)
                        .then(if (rawPanelTestTag != null) Modifier.testTag(rawPanelTestTag) else Modifier),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = rawHeaderLabel.orEmpty(),
                                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (onCopyRaw != null && !rawCopyLabel.isNullOrBlank()) {
                                InfinityStripActionButton(
                                    text = rawCopyLabel,
                                    onClick = onCopyRaw,
                                    tone = if (rawCopied) InfinityStripActionTone.Primary else InfinityStripActionTone.Secondary,
                                    icon = if (rawCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    accentOverride = if (rawCopied) domain.success else null,
                                    modifier = if (rawCopyTestTag != null) Modifier.testTag(rawCopyTestTag) else Modifier,
                                )
                            }
                        }
                        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
                        Text(
                            text = rawPayload,
                            style = InfinityTypography.bodySmall.copy(
                                fontFamily = InfinityMonospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            ),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 全站统一整页阻断失败态（层级 3，对齐已确认原型 `unified-failure-notice-v1`）：
 * 44dp 语义微染圆徽 + 克制标题与单行原因 + 紧凑有界重试按钮。
 */
@Composable
fun InfinityEmptyErrorState(
    title: String,
    modifier: Modifier = Modifier,
    reason: String? = null,
    icon: ImageVector = Icons.Rounded.CloudOff,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = if (dark) domain.ragError else scheme.error

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (dark) 0.13f else 0.08f))
                .border(0.75.dp, accent.copy(alpha = if (dark) 0.30f else 0.24f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (!reason.isNullOrBlank()) {
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onRetry != null) {
            InfinityRetryButton(
                onClick = onRetry,
                text = retryLabel ?: stringResource(Res.string.shared_btn_retry),
            )
        }
    }
}
