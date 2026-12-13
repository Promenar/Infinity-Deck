package com.promenar.infinity.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Android 尚未迁移页面传入 `@DrawableRes Int?` 时的薄兼容重载。 */
@Composable
internal fun InfinityOptionIconBadge(
    @DrawableRes drawableRes: Int?,
    icon: ImageVector? = null,
    selected: Boolean = false,
    accentColor: Color? = null,
    destructive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (drawableRes == null) {
        InfinityOptionIconBadge(
            icon = icon,
            selected = selected,
            accentColor = accentColor,
            destructive = destructive,
            modifier = modifier,
        )
        return
    }
    val containerColor = when {
        destructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        accentColor != null -> accentColor.copy(alpha = if (selected) 0.22f else 0.14f)
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
    }
    val tintColor = when {
        destructive -> MaterialTheme.colorScheme.error
        accentColor != null -> accentColor
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .size(30.dp)
            .background(containerColor, RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(drawableRes),
            contentDescription = null,
            tint = if (!destructive && isMulticolorBrandDrawable(drawableRes)) Color.Unspecified else tintColor,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Android 尚未迁移页面传入 `drawableRes: Int?` 时的薄兼容重载（`drawableRes` 必填，避免省略时与跨端重载歧义）。 */
@Composable
internal fun InfinityOptionItem(
    title: String,
    onClick: () -> Unit,
    @DrawableRes drawableRes: Int?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleSegments: List<String>? = null,
    subtitleIsIdentifier: Boolean = false,
    subtitleMaxLines: Int = 1,
    titleMaxLines: Int? = null,
    icon: ImageVector? = null,
    accentColor: Color? = null,
    destructive: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    role: Role = Role.RadioButton,
) {
    if (drawableRes == null) {
        InfinityOptionItem(
            title = title,
            onClick = onClick,
            modifier = modifier,
            subtitle = subtitle,
            subtitleSegments = subtitleSegments,
            subtitleIsIdentifier = subtitleIsIdentifier,
            subtitleMaxLines = subtitleMaxLines,
            titleMaxLines = titleMaxLines,
            icon = icon,
            accentColor = accentColor,
            destructive = destructive,
            selected = selected,
            enabled = enabled,
            role = role,
        )
        return
    }
    InfinitySettingsItem(
        horizontalPadding = 0.dp,
        title = title,
        subtitle = subtitle,
        subtitleSegments = subtitleSegments,
        subtitleIsIdentifier = subtitleIsIdentifier,
        subtitleMaxLines = subtitleMaxLines,
        singleLineTitle = titleMaxLines == null,
        titleMaxLines = titleMaxLines,
        titleColor = if (destructive) MaterialTheme.colorScheme.error else null,
        leadingContent = {
            InfinityOptionIconBadge(
                drawableRes = drawableRes,
                icon = icon,
                selected = selected,
                accentColor = accentColor,
                destructive = destructive,
            )
        },
        onClick = onClick,
        enabled = enabled,
        role = role,
        selected = selected,
        modifier = modifier,
        trailingContent = {
            Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    )
}
