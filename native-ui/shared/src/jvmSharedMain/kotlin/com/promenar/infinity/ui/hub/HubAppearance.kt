package com.promenar.infinity.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.isSilver


internal val HubPortraitSize = 32.dp
internal val HubAgentInset = 8.dp
internal val HubChildInset = HubAgentInset + HubPortraitSize
internal val LocalHubCompact = staticCompositionLocalOf { false }

/** 窄目录按实际栏宽收紧行距，独立手机页保留较宽的阅读留白。 */
@Composable
internal fun HubDirectoryGroup(
    title: String,
    count: Int,
    ordinal: Int,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = LocalPlatformCapabilities.current.isDesktop || maxWidth <= HubListPaneWidth
        CompositionLocalProvider(LocalHubCompact provides compact) {
            Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 11.dp else 16.dp)) {
                HubDirectoryHeading(title, count, ordinal)
                content()
            }
        }
    }
}

@Composable
private fun HubDirectoryHeading(title: String, count: Int, ordinal: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 5.dp)
            .padding(top = if (ordinal == 1) 4.dp else 13.dp, bottom = 4.dp)
            .heightIn(min = 22.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            ordinal.toString().padStart(2, '0'), fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.primary,
        )
        Spacer(Modifier.width(9.dp))
        Text(title, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(
            count.toString(), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = colors.primary,
        )
        HorizontalDivider(Modifier.weight(1f).padding(start = 10.dp), thickness = .6.dp, color = colors.outlineVariant)
    }
}

@Composable
internal fun HubDirectoryDivider() {
    val line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .8f)
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).drawWithCache {
        val stroke = .55.dp.toPx()
        onDrawBehind { drawLine(line, Offset.Zero, Offset(size.width, 0f), stroke) }
    })
}

internal fun Modifier.hubSelectedLine(accent: Color): Modifier =
    background(accent.copy(alpha = .105f)).drawWithCache {
        val width = 2.3.dp.toPx()
        val radius = CornerRadius(3.dp.toPx())
        onDrawBehind {
            drawRoundRect(accent, Offset(0f, size.height * .28f), Size(width, size.height * .44f), radius)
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
        Modifier.size(HubPortraitSize).shadow(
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
