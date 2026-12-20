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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianGlassTint
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 全站失败、警告与通知反馈体系重构原型（unified-failure-notice-v1）：
 *
 * 将全站 8 种割裂的报错/提醒形态收敛为 3 个克制层级：
 * - 层级 1（瞬态反馈）：顶栏悬浮微光胶囊（`InfinityNoticeCapsule`），统一取代 26 处私有 SnackbarHost 与 10 处 Android Toast；
 * - 层级 2（内联失败条与持久状态条）：低饱和微染底（error/warning 7–11%）+ 0.75dp 发丝线描边 + 左侧 2.5dp 内嵌色标 +
 *   紧凑右对齐扁平操作钮（`InfinityButton(Compact)`），彻底取代对话大圆卡+50% 双大胶囊、剧场手绘方钮与全站 16 处重色实底 errorContainer/warningContainer 砖块；
 * - 层级 3（整页阻断失败态）：居中 44dp 微染图标徽章 + 克制单行标题与原因 + 紧凑有界重试钮（退场 44dp 全圆角大胶囊 InfinityRetryButton）。
 */

/**
 * 内联失败/状态条专用微圆角扁平紧凑按钮（8dp 圆角、30dp 视觉高，绝不使用巨型 50% 大胶囊）：
 * 与 `InfinityButton` 共享精密微边扁平色板，零拟物高光、零硬编码色值。
 */
@Composable
private fun ProtoStripActionButton(
    text: String,
    emphasized: Boolean = false,
    icon: ImageVector? = null,
    accentOverride: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val accent = accentOverride ?: scheme.primary
    val fill = if (emphasized) {
        accent.copy(alpha = if (dark) 0.16f else 0.10f)
    } else {
        if (dark) InfinityPureWhite.copy(alpha = 0.06f) else scheme.onSurface.copy(alpha = 0.05f)
    }
    val border = if (emphasized) {
        accent.copy(alpha = if (dark) 0.34f else 0.28f)
    } else {
        if (dark) InfinityPureWhite.copy(alpha = 0.11f) else scheme.outlineVariant.copy(alpha = 0.55f)
    }
    val content = if (emphasized) accent else scheme.onSurface.copy(alpha = 0.88f)
    Surface(
        shape = InfinityShapeTokens.Small,
        color = fill,
        contentColor = content,
        border = BorderStroke(0.65.dp, border),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 30.dp)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
            }
            Text(
                text = text,
                style = InfinityTypography.labelMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = content,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtoInlineFailureStrip(
    icon: ImageVector,
    title: String,
    detail: String? = null,
    httpMeta: String? = null,
    rawExpanded: Boolean = false,
    rawPayload: String? = null,
    secondaryAction: String? = null,
    primaryAction: String,
    showMoreMenu: Boolean = false,
    showDismissIcon: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = if (dark) domain.ragError else scheme.error
    val fill = accent.copy(alpha = if (dark) 0.10f else 0.06f)
    val border = accent.copy(alpha = if (dark) 0.28f else 0.22f)
    val shape = InfinityShapeTokens.Medium

    Surface(
        shape = shape,
        color = fill,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val barW = 2.5.dp.toPx()
                    val insetY = 10.dp.toPx()
                    val barH = (size.height - insetY * 2f).coerceAtLeast(16.dp.toPx())
                    drawRoundRect(
                        color = accent.copy(alpha = if (dark) 0.85f else 0.78f),
                        topLeft = Offset(0f, (size.height - barH) / 2f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW, barW),
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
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
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (detail != null) {
                            Text(
                                text = detail,
                                style = InfinityTypography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (showDismissIcon && httpMeta == null && secondaryAction == null) {
                        // 剧场紧凑单行失败态：操作直接右对齐在同行，零多余换行
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProtoStripActionButton(
                                text = primaryAction,
                                emphasized = true,
                                icon = Icons.Rounded.Refresh,
                            )
                            InfinityIconButton(
                                onClick = {},
                                variant = InfinityIconButtonVariant.Ghost,
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = "忽略",
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (rawExpanded && rawPayload != null) {
                    Surface(
                        shape = InfinityShapeTokens.Small,
                        color = if (dark) InfinityObsidianSolidContainer else scheme.surfaceContainerLowest,
                        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = if (dark) 0.42f else 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = httpMeta ?: "原始诊断",
                                    style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                ProtoStripActionButton(
                                    text = "复制",
                                    emphasized = false,
                                    icon = Icons.Rounded.ContentCopy,
                                )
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
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (!(showDismissIcon && httpMeta == null && secondaryAction == null)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (httpMeta != null) {
                            Surface(
                                shape = InfinityShapeTokens.Small,
                                color = if (dark) InfinityPureWhite.copy(alpha = 0.05f) else scheme.onSurface.copy(alpha = 0.045f),
                                border = BorderStroke(
                                    0.5.dp,
                                    if (dark) InfinityPureWhite.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.45f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 28.dp)
                                        .padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = httpMeta,
                                        style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Icon(
                                        imageVector = if (rawExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (secondaryAction != null) {
                            ProtoStripActionButton(
                                text = secondaryAction,
                                emphasized = false,
                            )
                        }
                        ProtoStripActionButton(
                            text = primaryAction,
                            emphasized = true,
                        )
                        if (showMoreMenu) {
                            InfinityIconButton(
                                onClick = {},
                                variant = InfinityIconButtonVariant.Ghost,
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = "更多操作",
                            ) {
                                Icon(Icons.Rounded.MoreHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoRefinedStatusStrip(
    kind: InfinityStatusKind,
    message: String,
    actionLabel: String? = null,
    secondaryLabel: String? = null,
    showDismiss: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = when (kind) {
        InfinityStatusKind.Error -> if (dark) domain.ragError else scheme.error
        InfinityStatusKind.Warning -> domain.warning
        InfinityStatusKind.Info -> domain.info
        InfinityStatusKind.Success -> domain.success
    }
    val icon = when (kind) {
        InfinityStatusKind.Error -> Icons.Rounded.ErrorOutline
        InfinityStatusKind.Warning -> Icons.Rounded.WarningAmber
        InfinityStatusKind.Info -> Icons.Rounded.Info
        InfinityStatusKind.Success -> Icons.Rounded.CheckCircle
    }
    val fill = accent.copy(alpha = if (dark) 0.11f else 0.07f)
    val border = accent.copy(alpha = if (dark) 0.28f else 0.24f)

    Surface(
        shape = InfinityShapeTokens.Medium,
        color = fill,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp)
                .padding(
                    start = 12.dp,
                    end = if (showDismiss) 4.dp else 10.dp,
                    top = 7.dp,
                    bottom = 7.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = message,
                style = InfinityTypography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (secondaryLabel != null) {
                ProtoStripActionButton(
                    text = secondaryLabel,
                    emphasized = false,
                )
            }
            if (actionLabel != null) {
                ProtoStripActionButton(
                    text = actionLabel,
                    emphasized = true,
                    accentOverride = if (kind == InfinityStatusKind.Error) accent else null,
                )
            }
            if (showDismiss) {
                InfinityIconButton(
                    onClick = {},
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = "关闭提示",
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ProtoNoticeCapsulePreviewCard(
    kind: InfinityStatusKind,
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = when (kind) {
        InfinityStatusKind.Success -> domain.success
        InfinityStatusKind.Info -> scheme.primary
        InfinityStatusKind.Warning -> domain.warning
        InfinityStatusKind.Error -> domain.ragError
    }
    val icon = when (kind) {
        InfinityStatusKind.Success -> Icons.Rounded.CheckCircle
        InfinityStatusKind.Info -> Icons.Rounded.Info
        InfinityStatusKind.Warning -> Icons.Rounded.WarningAmber
        InfinityStatusKind.Error -> Icons.Rounded.ErrorOutline
    }
    val container = if (dark) InfinityObsidianGlassTint else InfinityPureWhite
    val borderColor = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.58f)

    Surface(
        shape = InfinityShapeTokens.XLarge,
        color = container,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 10.dp,
        modifier = Modifier.widthIn(max = 368.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(InfinityShapeTokens.XLarge)
                .drawWithCache {
                    val center = Offset(26.dp.toPx().coerceAtMost(size.width * 0.25f), size.height / 2f)
                    val radius = maxOf(size.height * 2.2f, 110.dp.toPx())
                    val glow = Brush.radialGradient(
                        0f to accent.copy(alpha = if (dark) 0.20f else 0.11f),
                        0.58f to accent.copy(alpha = if (dark) 0.06f else 0.03f),
                        1f to Color.Transparent,
                        center = center,
                        radius = radius,
                    )
                    onDrawBehind { drawRect(brush = glow) }
                },
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .padding(start = 10.dp, end = if (actionLabel != null) 8.dp else 16.dp, top = 7.dp, bottom = 7.dp),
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
                Column(
                    modifier = Modifier.weight(1f, fill = actionLabel != null),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (actionLabel != null) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.onSurface.copy(alpha = if (dark) 0.10f else 0.07f),
                        border = BorderStroke(0.5.dp, borderColor),
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtoEmptyErrorState(
    title: String,
    reason: String,
    retryLabel: String = "重试",
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = if (dark) domain.ragError else scheme.error

    Column(
        modifier = Modifier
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
                imageVector = Icons.Rounded.CloudOff,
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
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        InfinityButton(
            text = retryLabel,
            onClick = {},
            variant = InfinityButtonVariant.Surface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.Refresh,
        )
    }
}

@Composable
private fun ProtoSectionLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun ProtoUserBubble(text: String) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (dark) scheme.surfaceContainerHigh else scheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Preview(
    name = "1. 对话内联失败条（深色黑曜石）",
    showBackground = true,
    widthDp = 412,
    heightDp = 760,
)
@Composable
fun ChatFailureInlineDarkPreview() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProtoUserBubble("帮我对比这三张界面截图的留白节奏并给出改动建议")

            ProtoSectionLabel("折叠态 · 限流失败（主操作「重试」）")
            ProtoInlineFailureStrip(
                icon = Icons.Rounded.Speed,
                title = "请求过于频繁，模型服务暂时限流",
                detail = "rate_limit_exceeded · 请稍后重试或切换其它模型",
                httpMeta = "HTTP 429 · 详情",
                rawExpanded = false,
                secondaryAction = "换模型",
                primaryAction = "重试",
            )

            ProtoSectionLabel("展开态 · 含可复制原始诊断")
            ProtoInlineFailureStrip(
                icon = Icons.Rounded.ErrorOutline,
                title = "本地多模态上下文不足，无法容纳当前图文输入",
                detail = "需 17,420 tokens，当前实际窗口 16,384",
                httpMeta = "CONTEXT_LIMIT · 详情",
                rawExpanded = true,
                rawPayload = "code=CONTEXT_LIMIT reason=UPSTREAM\nrequired_tokens=17420 n_ctx=16384 images=6",
                secondaryAction = "重试",
                primaryAction = "换模型",
            )

            ProtoSectionLabel("余额/鉴权类（主操作自动切为「换模型」）")
            ProtoInlineFailureStrip(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "账户额度不足，当前模型无法继续响应",
                httpMeta = "HTTP 402 · 详情",
                secondaryAction = "重试",
                primaryAction = "换模型",
                showMoreMenu = true,
            )
        }
    }
}

@Preview(
    name = "2. 对话与剧场统一内联失败条（浅色云白）",
    showBackground = true,
    widthDp = 412,
    heightDp = 700,
)
@Composable
fun ChatAndTheaterFailureLightPreview() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.LIGHT, pureBlack = false)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProtoUserBubble("继续分析上一轮的代码架构差异")

            ProtoSectionLabel("普通对话 · 浅色内联失败条")
            ProtoInlineFailureStrip(
                icon = Icons.Rounded.CloudOff,
                title = "连接服务商超时，未收到完整回复",
                detail = "上游在 30 秒内未返回首个片段",
                httpMeta = "HTTP 504 · 详情",
                secondaryAction = "换模型",
                primaryAction = "重试",
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = scheme.outlineVariant.copy(alpha = 0.45f),
            )

            ProtoSectionLabel("剧场舞台 · 复用同一内联失败条（同行紧凑操作）")
            ProtoInlineFailureStrip(
                icon = Icons.Rounded.ErrorOutline,
                title = "角色「苏晚」回复中断",
                detail = "已保留本回合输入，可从当前断点继续",
                primaryAction = "重试",
                showDismissIcon = true,
            )

            ProtoSectionLabel("剧场舞台 · 含切换模型与详情")
            ProtoInlineFailureStrip(
                icon = Icons.Rounded.SwapHoriz,
                title = "主持人结算未完成",
                detail = "上游返回空内容，请重试或更换导演模型",
                httpMeta = "EMPTY_REPLY · 详情",
                secondaryAction = "换模型",
                primaryAction = "重试",
            )
        }
    }
}

@Preview(
    name = "3. 全站状态条与输入浮岛预算提醒（深色）",
    showBackground = true,
    widthDp = 412,
    heightDp = 760,
)
@Composable
fun UnifiedStatusStripsAndBudgetDarkPreview() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProtoSectionLabel("升级版 InfinityStatusStrip · 四档克制微染")
            ProtoRefinedStatusStrip(
                kind = InfinityStatusKind.Error,
                message = "知识库重建失败：磁盘空间不足",
                actionLabel = "重试",
                showDismiss = true,
            )
            ProtoRefinedStatusStrip(
                kind = InfinityStatusKind.Warning,
                message = "代理端口未响应，已回退直连模式",
                actionLabel = "检查配置",
            )
            ProtoRefinedStatusStrip(
                kind = InfinityStatusKind.Info,
                message = "已有 2 张较早图片移出视觉窗口，可随时按需回读",
                showDismiss = true,
            )
            ProtoRefinedStatusStrip(
                kind = InfinityStatusKind.Success,
                message = "局域网同步配对完成，设置与历史已对齐",
            )

            Spacer(Modifier.height(6.dp))
            ProtoSectionLabel("输入浮岛内联预算提醒（替代重黄砖块）")
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = InfinityObsidianSolidContainer,
                border = BorderStroke(0.75.dp, InfinityPureWhite.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProtoRefinedStatusStrip(
                        kind = InfinityStatusKind.Warning,
                        message = "附件预计超出上下文（14.2K / 11.3K）",
                        secondaryLabel = "存入工作区",
                        actionLabel = "换模型",
                    )
                    Text(
                        text = "帮我总结这份产品设计文档的核心结论…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfinityIconButton(
                                onClick = {},
                                variant = InfinityIconButtonVariant.Ghost,
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = "添加附件",
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                            Surface(
                                shape = CircleShape,
                                color = InfinityPureWhite.copy(alpha = 0.08f),
                            ) {
                                Text(
                                    text = "Gemma-4-26B · 本地",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                        InfinityIconButton(
                            onClick = {},
                            variant = InfinityIconButtonVariant.Primary,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = "发送",
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "4. 瞬态顶栏微光胶囊与整页失败态",
    showBackground = true,
    widthDp = 412,
    heightDp = 760,
)
@Composable
fun TransientCapsuleAndEmptyErrorStatePreview() {
    InfinityTheme(preferences = InfinityThemePreferences(mode = InfinityThemeMode.DARK, pureBlack = true)) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth()) {
                ProtoSectionLabel("层级 1 · 顶栏瞬态微光胶囊（取代 26 处 Snackbar 与 10 处 Toast）")
            }
            ProtoNoticeCapsulePreviewCard(
                kind = InfinityStatusKind.Error,
                title = "导出失败：目标目录无写入权限",
                actionLabel = "重试",
            )
            ProtoNoticeCapsulePreviewCard(
                kind = InfinityStatusKind.Warning,
                title = "当前模型未识别，请先手动调整分类",
                actionLabel = "去调整",
            )
            ProtoNoticeCapsulePreviewCard(
                kind = InfinityStatusKind.Success,
                title = "已将 3 张截图附加到输入框",
            )

            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth()) {
                ProtoSectionLabel("层级 3 · 整页阻断失败态（退场 44dp 全圆角大胶囊重试钮）")
            }
            Surface(
                shape = InfinityShapeTokens.Large,
                color = InfinityObsidianSolidContainer,
                border = BorderStroke(0.6.dp, InfinityPureWhite.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ProtoEmptyErrorState(
                    title = "无法加载远端模型目录",
                    reason = "连接超时，请检查网络或代理设置后重试",
                )
            }
        }
    }
}
