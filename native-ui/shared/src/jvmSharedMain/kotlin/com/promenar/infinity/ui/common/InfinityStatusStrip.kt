package com.promenar.infinity.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.status_strip_dismiss
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import org.jetbrains.compose.resources.stringResource

/** 状态条的四种语义色。 */
enum class InfinityStatusKind { Success, Error, Info, Warning }

/**
 * 成功、错误、提示、警示四色状态条，用于同步反馈与连接测试结果。
 * - [busy] 为 true 时图标换成转圈（如“正在测试连接”）；
 * - 读屏：错误立即播报，其余礼貌播报；
 * - [onDismiss] 给出时在尾部显示 48dp 关闭按钮。
 */
@Composable
fun InfinityStatusStrip(
    kind: InfinityStatusKind,
    message: String,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    dismissEnabled: Boolean = true,
    dismissModifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val (containerTarget, accentTarget) = statusStripColors(kind)
    val dark = MaterialTheme.infinityDomainColors.isDark
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(containerTarget, tween(InfinityMotion.DurationShort), label = "status_strip_container")
    val accent by animateColorAsState(accentTarget, tween(InfinityMotion.DurationShort), label = "status_strip_accent")
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = if (kind == InfinityStatusKind.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        shape = StripShape,
        color = container,
        contentColor = scheme.onSurface,
        border = BorderStroke(0.75.dp, accent.copy(alpha = if (dark) 0.28f else 0.24f)),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 42.dp)
                .padding(
                    start = 12.dp,
                    end = if (onDismiss != null) 4.dp else 10.dp,
                    top = 7.dp,
                    bottom = 7.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (busy) {
                InfinityCircularProgressIndicator(Modifier.size(16.dp), color = accent, strokeWidth = 2.dp)
            } else {
                Icon(statusStripIcon(kind), contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
            }
            Text(
                text = message.keepCjkTailTogether(),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            action?.invoke()
            if (onDismiss != null) {
                InfinityIconButton(
                    onClick = onDismiss,
                    enabled = dismissEnabled,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(Res.string.status_strip_dismiss),
                    accentOverride = scheme.onSurfaceVariant.copy(alpha = if (dismissEnabled) 0.9f else 0.4f),
                    modifier = dismissModifier,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun statusStripColors(kind: InfinityStatusKind): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val fillAlpha = if (dark) 0.11f else 0.07f
    return when (kind) {
        InfinityStatusKind.Success -> domain.success.copy(alpha = fillAlpha) to domain.success
        InfinityStatusKind.Error -> {
            val accent = if (dark) domain.ragError else scheme.error
            accent.copy(alpha = fillAlpha) to accent
        }
        InfinityStatusKind.Info -> domain.info.copy(alpha = fillAlpha) to domain.info
        InfinityStatusKind.Warning -> domain.warning.copy(alpha = fillAlpha) to domain.warning
    }
}

private fun statusStripIcon(kind: InfinityStatusKind): ImageVector = when (kind) {
    InfinityStatusKind.Success -> Icons.Rounded.CheckCircle
    InfinityStatusKind.Error -> Icons.Rounded.ErrorOutline
    InfinityStatusKind.Info -> Icons.Rounded.Info
    InfinityStatusKind.Warning -> Icons.Rounded.WarningAmber
}

private val StripShape = InfinityShapeTokens.Medium
