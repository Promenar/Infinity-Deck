package com.promenar.infinity.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.LocalInspectorLayout
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.ThemedListGroup
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.isSilver

@Composable
internal fun HubDirectoryGroup(
    title: String,
    count: Int,
    headerStartPadding: Dp,
    modifier: Modifier,
    pinned: Boolean = false,
    agents: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val silver = MaterialTheme.isSilver
    val desktop = LocalPlatformCapabilities.current.isDesktop
    val scheme = MaterialTheme.colorScheme
    val inset = if (silver && desktop) 12.dp else headerStartPadding
    val side = if (desktop) 10.dp else 14.dp
    val gap = when {
        silver -> if (desktop) 18.dp else 19.dp
        desktop -> 20.dp
        else -> InfinitySpacing.SectionGap
    }
    Column(modifier.fillMaxWidth().padding(horizontal = inset).padding(bottom = gap)) {
        if (silver) {
            Row(
                Modifier.fillMaxWidth().padding(start = side, end = side, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = if (desktop) 12.sp else 13.sp, fontWeight = FontWeight.Medium, letterSpacing = .2.sp,
                    ),
                    color = if (pinned) scheme.primary else scheme.onSurfaceVariant,
                )
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.Normal),
                    color = scheme.onSurfaceVariant,
                )
            }
        } else {
            SettingsSectionHeader(
                title = title,
                titleStyle = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(
                    start = InfinitySpacing.RowHorizontal,
                    end = InfinitySpacing.RowHorizontal,
                    bottom = InfinitySpacing.SectionHeaderBottom,
                ),
            )
        }
        ThemedListGroup(
            modifier = Modifier,
            emphasized = pinned,
            flat = !pinned && !agents && !MaterialTheme.infinityDomainColors.isDark,
            content = content,
        )
    }
}

@Composable
internal fun SilverSessionLine(
    title: String,
    subtitle: String?,
    horizontalPadding: Dp,
    modifier: Modifier,
    leadingContent: (@Composable () -> Unit)?,
    trailingContent: @Composable () -> Unit,
    selected: Boolean,
    activity: HubSessionActivity?,
) {
    val desktop = LocalInspectorLayout.current != null
    val scheme = MaterialTheme.colorScheme
    val inset = minOf(horizontalPadding, if (desktop) 11.dp else 14.dp)
    val lead = if (selected) scheme.primary else scheme.onSurface
    val trace = scheme.outlineVariant.copy(alpha = .48f)
    val selection = if (selected) {
        Modifier.clip(RoundedCornerShape(if (desktop) 9.dp else 13.dp)).background(
            Brush.horizontalGradient(listOf(scheme.secondaryContainer, scheme.secondaryContainer.copy(alpha = .42f))),
        )
    } else Modifier
    val branch = leadingContent != null && subtitle != null
    val status = MaterialTheme.typography.labelMedium.copy(
        fontSize = if (desktop) 11.sp else 12.sp,
        fontFamily = if (activity == null) InfinityMonospace else null,
        fontWeight = FontWeight.Medium,
    )
    val minimum = when {
        subtitle == null -> if (desktop) 39.dp else 49.dp
        desktop -> 54.dp
        else -> 60.dp
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = minimum).then(selection).drawWithCache {
            val line = .5.dp.toPx().coerceAtLeast(1f)
            onDrawWithContent {
                drawContent()
                if (!selected && horizontalPadding > 0.dp) {
                    drawLine(trace, Offset(inset.toPx(), size.height - line), Offset(size.width - inset.toPx(), size.height - line), line)
                }
                if (selected) {
                    drawRoundRect(lead, Offset(0f, size.height * .28f), Size(2.dp.toPx(), size.height * .44f), CornerRadius(2.dp.toPx()))
                }
            }
        }.padding(horizontal = inset, vertical = if (desktop) 6.dp else 7.dp),
        horizontalArrangement = Arrangement.spacedBy(if (desktop) 5.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingContent?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            HubRowText(
                title,
                MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (desktop) 13.sp else 15.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    lineHeight = if (desktop) 19.sp else 22.sp,
                ),
                lead, Modifier.fillMaxWidth(),
            )
            if (subtitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    HubRowText(
                        subtitle,
                        MaterialTheme.typography.bodySmall.copy(fontSize = if (desktop) 11.sp else 12.sp, lineHeight = if (desktop) 16.sp else 18.sp),
                        scheme.onSurfaceVariant, Modifier.weight(1f),
                    )
                    if (branch) MaterialTheme(typography = MaterialTheme.typography.copy(labelMedium = status)) { trailingContent() }
                }
            }
        }
        if (!branch) MaterialTheme(typography = MaterialTheme.typography.copy(labelMedium = status)) { trailingContent() }
    }
}

/** 装饰头像外缘，保留照片、生成头像和用户配置的身份色。 */
@Composable
internal fun HubPortrait(content: @Composable () -> Unit) {
    if (!MaterialTheme.isSilver) {
        content()
        return
    }
    val stroke = if (MaterialTheme.infinityDomainColors.isDark) .32f else .75f
    val edge = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.size(40.dp).shadow(
            2.dp, CircleShape, clip = false,
            ambientColor = edge.copy(alpha = .14f), spotColor = edge.copy(alpha = .19f),
        ).drawWithCache {
            val line = 1.dp.toPx()
            val sheen = Brush.linearGradient(
                listOf(InfinityPureWhite.copy(alpha = stroke), Color.Transparent, edge.copy(alpha = .14f)),
                start = Offset(size.width * .18f, 0f), end = Offset(size.width * .63f, size.height),
            )
            onDrawWithContent {
                drawContent()
                drawCircle(sheen, radius = size.minDimension / 2 - line / 2, style = Stroke(line))
            }
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}
