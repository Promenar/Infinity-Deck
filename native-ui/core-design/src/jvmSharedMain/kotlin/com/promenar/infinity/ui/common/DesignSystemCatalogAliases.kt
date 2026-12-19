package com.promenar.infinity.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether

/**
 * DESIGN_SYSTEM.md v1.7 标准卡片容器（支持可点击态与语义描边，禁止嵌套实时模糊）。
 */
@Composable
fun InfinityCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = InfinityShapeTokens.Large,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    contentPadding: Dp = InfinitySpacing.Large,
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .infinityPointerHand(enabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier.then(clickModifier),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

/** `InfinitySettingsGroup` 的规范简写别名，默认 `footer = null` 严守文案克制红线。 */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    footer: String? = null,
    footerModifier: Modifier = Modifier,
    linkedFooter: AnnotatedString? = null,
    typographicFooter: Boolean = true,
    bottomSpacing: Dp = InfinitySpacing.SectionGap,
    groupBorder: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    InfinitySettingsGroup(
        modifier = modifier,
        footer = footer,
        footerModifier = footerModifier,
        linkedFooter = linkedFooter,
        typographicFooter = typographicFooter,
        bottomSpacing = bottomSpacing,
        groupBorder = groupBorder,
        content = content,
    )
}

/** `InfinitySettingsRowLayout` 的公开规范别名，用于无需整行点击但需与兄弟设置行严格等高的静态或自定义尾槽行。 */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    leadingSpacer: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    subtitleSegments: List<String>? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    InfinitySettingsRowLayout(
        title = title,
        subtitle = subtitle,
        modifier = modifier,
        icon = icon,
        enabled = enabled,
        leadingSpacer = leadingSpacer,
        leadingContent = leadingContent,
        subtitleSegments = subtitleSegments,
        trailingContent = trailingContent,
    )
}

/** 上滑面板与弹层统一页头，保持单行标题与尾槽操作等高对齐。 */
@Composable
fun InfinitySheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InfinityHeaderTitle(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** 紧贴触发控件锚点展开的闭合单选/操作菜单别名（委托 [InfinityDropdownMenu]，零脱节空隙）。 */
@Composable
fun InfinityAnchoredMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    minWidth: Dp = 160.dp,
    maxWidth: Dp = 280.dp,
    properties: PopupProperties = PopupProperties(focusable = true),
    touch: InfinityMenuTouch? = null,
    alignToAnchorEnd: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        minWidth = minWidth,
        maxWidth = maxWidth,
        properties = properties,
        touch = touch,
        alignToAnchorEnd = alignToAnchorEnd,
        content = content,
    )
}

/** 状态胶囊与语义徽章色调。 */
enum class InfinityStatusPillTone {
    Neutral,
    Primary,
    Success,
    Warning,
    Error,
    Info,
}

/** 轻量状态胶囊（单行紧凑标签 + 可选前置矢量图标，零 Emoji）。 */
@Composable
fun InfinityStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: InfinityStatusPillTone = InfinityStatusPillTone.Neutral,
    icon: ImageVector? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val (bg, fg) = when (tone) {
        InfinityStatusPillTone.Neutral -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
        InfinityStatusPillTone.Primary -> scheme.primaryContainer.copy(alpha = 0.42f) to scheme.primary
        InfinityStatusPillTone.Success -> domain.success.copy(alpha = 0.16f) to domain.success
        InfinityStatusPillTone.Warning -> domain.warning.copy(alpha = 0.16f) to domain.warning
        InfinityStatusPillTone.Error -> scheme.errorContainer.copy(alpha = 0.52f) to scheme.error
        InfinityStatusPillTone.Info -> domain.info.copy(alpha = 0.16f) to domain.info
    }
    Row(
        modifier = modifier
            .clip(InfinityShapeTokens.Capsule)
            .background(bg)
            .border(0.5.dp, fg.copy(alpha = 0.24f), InfinityShapeTokens.Capsule)
            .padding(horizontal = 8.dp, vertical = 3.dp),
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
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 紧凑语义徽章别名。 */
@Composable
fun InfinityBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: InfinityStatusPillTone = InfinityStatusPillTone.Neutral,
    icon: ImageVector? = null,
) {
    InfinityStatusPill(text = text, modifier = modifier, tone = tone, icon = icon)
}

/** 列表与页面统一空状态组件（仅接受矢量图标，禁止 Emoji 占位）。 */
@Composable
fun InfinityEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InfinitySpacing.XLarge, vertical = InfinitySpacing.XXLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(InfinityShapeTokens.Large)
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(InfinitySpacing.Medium))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(InfinitySpacing.XSmall))
            Text(
                text = subtitle.keepCjkTailTogether(),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(InfinitySpacing.Large))
            action()
        }
    }
}
