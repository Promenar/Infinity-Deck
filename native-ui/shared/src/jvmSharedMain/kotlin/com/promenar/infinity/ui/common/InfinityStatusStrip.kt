package com.promenar.infinity.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.status_strip_collapse
import com.promenar.infinity.resources.status_strip_dismiss
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import org.jetbrains.compose.resources.stringResource

/** 状态条的四种语义色。 */
enum class InfinityStatusKind { Success, Error, Info, Warning }

/**
 * 成功、错误、提示、警示四色状态条（采用「光学左渐隐雾带」）：
 * - [busy] 为 true 时图标换成转圈（如“正在测试连接”）；
 * - 读屏：错误立即播报，其余礼貌播报；
 * - [onDismiss] 给出时同时支持底部极轻「收起」微动作与左滑忽略，无孤立右侧「×」。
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
    val accentTarget = statusStripAccent(kind)
    val scheme = MaterialTheme.colorScheme
    val accent by animateColorAsState(accentTarget, tween(InfinityMotion.DurationShort), label = "status_strip_accent")
    val dismissCd = stringResource(Res.string.status_strip_dismiss)

    InfinityOpticalVeilContainer(
        accent = accent,
        modifier = modifier.semantics {
            liveRegion = if (kind == InfinityStatusKind.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite
        },
        onSwipeDismiss = if (onDismiss != null && dismissEnabled) onDismiss else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (busy) {
                InfinityCircularProgressIndicator(
                    modifier = Modifier.padding(top = 2.dp).size(15.dp),
                    color = accent,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = statusStripIcon(kind),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(top = 2.dp).size(15.dp),
                )
            }
            Text(
                text = message.keepCjkTailTogether(),
                style = InfinityTypography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        if (action != null || onDismiss != null) {
            InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
                action?.invoke()
                if (onDismiss != null) {
                    InfinityStripActionButton(
                        text = stringResource(Res.string.status_strip_collapse),
                        onClick = onDismiss,
                        tone = InfinityStripActionTone.QuietDismiss,
                        enabled = dismissEnabled,
                        accentOverride = accent,
                        modifier = dismissModifier.semantics { contentDescription = dismissCd },
                    )
                }
            }
        }
    }
}

@Composable
private fun statusStripAccent(kind: InfinityStatusKind): Color {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    return when (kind) {
        InfinityStatusKind.Success -> domain.success
        InfinityStatusKind.Error -> if (domain.isDark) domain.ragError else scheme.error
        InfinityStatusKind.Info -> domain.info
        InfinityStatusKind.Warning -> domain.warning
    }
}

private fun statusStripIcon(kind: InfinityStatusKind): ImageVector = when (kind) {
    InfinityStatusKind.Success -> Icons.Rounded.CheckCircle
    InfinityStatusKind.Error -> Icons.Rounded.ErrorOutline
    InfinityStatusKind.Info -> Icons.Rounded.Info
    InfinityStatusKind.Warning -> Icons.Rounded.WarningAmber
}
