package com.promenar.infinity.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing

/**
 * 全站统一单选选项卡原语：
 * - 分类图标（16dp）内联至标题行，释放副标题通栏宽度；
 * - 标题与原子分段副标题严格单行 T2 渐隐横滑（`InfinityScrollingLine` + `InfinityMetaLine(maxLines = 1)`）；
 * - 单选圆钮（20dp）固定置右垂直居中，保证同组所有兄弟卡片任意屏宽与大字号下像素级等高。
 */
@Composable
fun InfinityChoiceOptionCard(
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    subtitleSegments: List<String>? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    tag: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalInfinityHaptics.current
    val accent = if (destructive) scheme.error else scheme.primary
    val containerColor = when {
        selected && destructive -> scheme.errorContainer.copy(alpha = 0.28f)
        selected -> scheme.primaryContainer.copy(alpha = 0.28f)
        else -> scheme.surfaceContainerLow
    }
    val borderColor = if (selected) accent else scheme.outlineVariant.copy(alpha = 0.6f)
    val cleanSegments = subtitleSegments?.filter(String::isNotBlank)?.takeIf { it.isNotEmpty() }
    val hasSubtitle = cleanSegments != null || !subtitle.isNullOrBlank()

    Surface(
        shape = InfinityShapeTokens.Field,
        color = containerColor,
        border = BorderStroke(if (selected) 1.dp else 0.5.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = enabled,
                onClick = {
                    haptics.select(selected)
                    onClick()
                },
                role = Role.RadioButton,
            )
            .let { if (tag != null) it.testTag(tag) else it },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected || destructive) accent else scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (destructive && selected) scheme.error else scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (hasSubtitle) {
                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                        if (cleanSegments != null) {
                            InfinityMetaLine(
                                segments = cleanSegments,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        } else if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) accent else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
