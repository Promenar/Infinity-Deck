package com.promenar.infinity.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import org.jetbrains.compose.resources.stringResource

/**
 * 内联失败条与状态条专用的微圆角扁平紧凑操作按钮（8dp 圆角、30dp 视觉高、48dp 触控区）：
 * 复用全站精密微边扁平色板，彻底替代消息流内臃肿的 50% 宽大胶囊按钮。
 */
@Composable
fun InfinityStripActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentOverride: Color? = null,
) {
    val variant = if (emphasized) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Subtle
    val spec = resolveInfinityButtonSpec(
        variant = variant,
        enabled = enabled,
        accentOverride = accentOverride,
    )
    InfinityButtonSurface(
        onClick = onClick,
        variant = variant,
        modifier = modifier,
        enabled = enabled,
        shape = InfinityShapeTokens.Small,
        glintCornerRadius = 8.dp,
        minHeight = 30.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
        accentOverride = accentOverride,
    ) { contentColor ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                style = InfinityTypography.labelMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = contentColor.takeIf { it != Color.Unspecified } ?: spec.content,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 全站统一消息流内联失败条（对话与剧场共用，对齐已确认原型 `unified-failure-notice-v1`）：
 * - 低饱和语义微染底（深色 10% / 浅色 6%）+ 0.75dp 发丝线描边 + 左侧 2.5dp 内嵌色标；
 * - 支持两种布局节奏：
 *   1. 单行紧凑模式（[inlineTrailingActions] 非空且无底栏/详情）：右侧直接放紧凑「重试」与「忽略」；
 *   2. 标准带底栏模式：底部左端放可选诊断详情折展芯片，右端放紧凑右对齐操作组，原始诊断框在底栏下方平滑展开不顶跳按钮。
 */
@Composable
fun InfinityInlineFailureStrip(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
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
    inlineTrailingActions: (@Composable () -> Unit)? = null,
    footerActions: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = if (dark) domain.ragError else scheme.error
    val fill = accent.copy(alpha = if (dark) 0.10f else 0.06f)
    val border = accent.copy(alpha = if (dark) 0.28f else 0.22f)
    val hasRawToggle = onToggleRawExpanded != null && !rawToggleLabel.isNullOrBlank()
    val hasFooterRow = hasRawToggle || footerActions != null

    Surface(
        shape = InfinityShapeTokens.Medium,
        color = fill,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .background(accent.copy(alpha = if (dark) 0.85f else 0.78f), CircleShape),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.5.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = if (detail == null) Alignment.CenterVertically else Alignment.Top,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(top = if (detail == null) 0.dp else 1.dp)
                            .size(18.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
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
                    if (inlineTrailingActions != null && !hasFooterRow) {
                        inlineTrailingActions()
                    }
                }

                if (hasFooterRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (hasRawToggle && onToggleRawExpanded != null) {
                            val toggleShape = InfinityShapeTokens.Small
                            val toggleInteraction = remember { MutableInteractionSource() }
                            val toggleBg = if (rawExpanded) {
                                accent.copy(alpha = if (dark) 0.14f else 0.09f)
                            } else if (dark) {
                                InfinityPureWhite.copy(alpha = 0.05f)
                            } else {
                                scheme.onSurface.copy(alpha = 0.045f)
                            }
                            val toggleBorder = if (rawExpanded) {
                                accent.copy(alpha = if (dark) 0.34f else 0.28f)
                            } else if (dark) {
                                InfinityPureWhite.copy(alpha = 0.10f)
                            } else {
                                scheme.outlineVariant.copy(alpha = 0.45f)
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
                                    .clip(toggleShape)
                                    .background(toggleBg)
                                    .border(0.6.dp, toggleBorder, toggleShape)
                                    .infinityPointerHand()
                                    .clickable(
                                        interactionSource = toggleInteraction,
                                        indication = InfinityIndication,
                                        role = Role.Button,
                                        onClick = onToggleRawExpanded,
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 28.dp)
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
                                        style = InfinityTypography.labelSmall,
                                        color = toggleContent,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Icon(
                                        imageVector = if (rawExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = toggleContent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        footerActions?.invoke()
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
                            border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.42f else 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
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
                                            emphasized = rawCopied,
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
