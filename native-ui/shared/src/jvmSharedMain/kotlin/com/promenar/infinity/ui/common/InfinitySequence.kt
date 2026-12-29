package com.promenar.infinity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.theme.InfinityMonospace

/** 以正文可用宽度判断，分屏和大字号下自动收回侧栏。 */
internal fun sequenceRailWidth(width: Dp, fontScale: Float, desktopDetail: Boolean = false): Dp {
    val scale = fontScale.coerceAtLeast(1f)
    if (width < 640.dp * scale) return 0.dp
    if (!desktopDetail) return 174.dp * scale
    val progress = ((width / scale - 640.dp) / 400.dp).coerceIn(0f, 1f)
    return (152.dp + 52.dp * progress) * scale
}

internal val LocalCompactSequence = staticCompositionLocalOf { false }

@Composable
private fun SequenceRule() {
    val colors = MaterialTheme.colorScheme
    val opacity = if (colors.surface.luminance() < .43f) .82f else .88f
    HorizontalDivider(thickness = .8.dp, color = colors.outlineVariant.copy(alpha = opacity))
}

@Composable
private fun SequenceNumber(ordinal: Int, side: Boolean) {
    Text(
        text = ordinal.toString().padStart(2, '0'),
        color = MaterialTheme.colorScheme.primary,
        fontFamily = InfinityMonospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (side) 15.sp else 13.sp,
    )
}

/** 独立懒列表可拆分组头与行，不把整组装进单个列表项。 */
@Composable
fun InfinitySequenceHeader(
    ordinal: Int,
    title: String,
    modifier: Modifier = Modifier,
    trailingHeader: String? = null,
    headerActions: (@Composable () -> Unit)? = null,
    trailingHeaderColor: Color? = null,
) {
    val colors = MaterialTheme.colorScheme
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val stacked = maxWidth < 340.dp * scale
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 10.dp, top = 5.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SequenceNumber(ordinal, side = false)
                Box(Modifier.height(14.dp).width(1.dp).background(colors.primary.copy(alpha = .34f)))
                val label: @Composable (Modifier) -> Unit = {
                    Text(
                        title,
                        it.semantics { heading() },
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                    )
                }
                val summary: @Composable () -> Unit = {
                    if (trailingHeader != null) {
                        Text(
                            trailingHeader,
                            color = trailingHeaderColor ?: colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
                if (stacked) {
                    Column(Modifier.weight(1f)) {
                        label(Modifier)
                        summary()
                        headerActions?.invoke()
                    }
                } else {
                    label(Modifier.weight(1f))
                    summary()
                    headerActions?.invoke()
                }
            }
            SequenceRule()
        }
    }
}

@Composable
fun InfinitySequenceBody(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val type = MaterialTheme.typography
    val lines = type.copy(
        bodyLarge = type.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
        bodySmall = type.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
    )
    MaterialTheme(typography = lines) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            ProvideGroupedPress {
                ProvideUniformRowHeight {
                    Column(modifier.fillMaxWidth(), content = content)
                }
            }
        }
    }
}

@Composable
internal fun SequenceSection(
    ordinal: Int,
    title: String,
    modifier: Modifier,
    trailingHeader: String?,
    trailingHeaderColor: Color?,
    headerActions: (@Composable () -> Unit)?,
    footer: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val anchor = LocalSettingsSectionAnchor.current
        val rail = sequenceRailWidth(maxWidth, scale, desktopDetail = anchor != null)
        val compact = maxWidth - rail < 440.dp * scale.coerceAtLeast(1f)
        Column {
            if (rail > 0.dp) {
                SequenceRule()
            } else {
                InfinitySequenceHeader(ordinal, title, trailingHeader = trailingHeader,
                    headerActions = headerActions, trailingHeaderColor = trailingHeaderColor)
            }
            Row(Modifier.fillMaxWidth()) {
                if (rail > 0.dp) {
                    Column(Modifier.followSettingsSection(anchor).width(rail).padding(top = 15.dp, end = 6.dp)) {
                        SequenceNumber(ordinal, side = true)
                        Spacer(Modifier.height(6.dp))
                        Text(title, Modifier.semantics { heading() }, color = colors.onSurface,
                            fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
                        if (trailingHeader != null) {
                            Text(trailingHeader, Modifier.padding(top = 8.dp),
                                color = trailingHeaderColor ?: colors.onSurfaceVariant,
                                fontSize = 12.sp, lineHeight = 18.sp)
                        }
                        headerActions?.invoke()
                    }
                }
                Column(Modifier.weight(1f)) {
                    CompositionLocalProvider(LocalCompactSequence provides compact) {
                        InfinitySequenceBody(content = content)
                    }
                    footer()
                }
            }
        }
    }
}
