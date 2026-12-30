package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.params.SamplingParam
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_context_usage_fraction
import com.promenar.infinity.resources.spectrum_session_unknown
import com.promenar.infinity.resources.spectrum_session_usage
import com.promenar.infinity.resources.spectrum_session_used
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.params.SamplingParamLayout
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import org.jetbrains.compose.resources.stringResource

/** 两栏共用滚动位置，收窄面板时只移动原有两组，保留输入焦点、展开项和菜单状态。 */
@Composable
internal fun SessionColumns(
    editingRight: Boolean = false,
    first: @Composable (ScrollState?) -> Unit,
    second: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val wide = maxWidth >= 604.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Layout(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(top = 14.dp, bottom = 12.dp),
            content = {
                // 右栏独立排版，左栏的方案差异行增减不应带动右栏正在编辑的参数。
                Column { first(scroll.takeUnless { wide && editingRight }) }
                Column { second() }
            },
        ) { children, constraints ->
            val gap = 18.dp.roundToPx()
            val width = constraints.maxWidth
            val firstWidth = if (wide) (width - gap) / 2 else width
            val secondWidth = if (wide) width - gap - firstWidth else width
            val left = children[0].measure(constraints.copy(minWidth = firstWidth, maxWidth = firstWidth, minHeight = 0))
            val right = children[1].measure(constraints.copy(minWidth = secondWidth, maxWidth = secondWidth, minHeight = 0))
            val height = if (wide) maxOf(left.height, right.height) else left.height + right.height
            layout(width, maxOf(height, constraints.minHeight)) {
                left.placeRelative(0, 0)
                if (wide) right.placeRelative(firstWidth + gap, 0) else right.placeRelative(0, left.height)
            }
        }
    }
}

internal fun ChatViewModel.TokenIndicatorState.forSession(session: Session?): ChatViewModel.TokenIndicatorState? =
    takeIf { session != null && estimatedSessionId == session.id && estimatedModelId == session.modelId }

internal fun sessionParamGroups(layout: SamplingParamLayout): List<SamplingParamLayout> {
    val (sampling, output) = layout.visible.partition {
        it == SamplingParam.TEMPERATURE || it == SamplingParam.TOP_P || it == SamplingParam.TOP_K
    }
    return if (sampling.isEmpty() || output.isEmpty()) listOf(layout) else listOf(
        layout.copy(visible = sampling, notApplicable = emptyList()),
        layout.copy(visible = output),
    )
}

/** 容量取正式请求的窗口来源，无法确认时只展示估算用量。 */
internal fun sessionUsageRatio(used: Int, max: Int, capacityKnown: Boolean): Float? =
    if (capacityKnown && used >= 0 && max > 0) (used.toFloat() / max).coerceAtMost(1f) else null

@Composable
internal fun SessionContextMeter(
    usage: ChatViewModel.TokenIndicatorState?,
    capacityKnown: Boolean,
    thresholdPercent: Int,
    onOpenUsage: (() -> Unit)?,
) {
    val title = stringResource(Res.string.spectrum_session_usage)
    if (usage == null) {
        InfinitySettingsRowLayout(title, trailingContent = { Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant) })
        Spacer(Modifier.height(20.dp))
        return
    }
    val ratio = sessionUsageRatio(usage.used, usage.max, capacityKnown)
    val used = ChatViewModel.formatTokenCount(usage.used)
    val value = if (ratio == null) stringResource(Res.string.spectrum_session_used, used)
        else stringResource(Res.string.chat_context_usage_fraction, used, ChatViewModel.formatTokenCount(usage.max))
    val row = Modifier.testTag("session_context_usage")
    if (ratio != null && onOpenUsage != null) {
        InfinityValueRow(title, value, onOpenUsage, modifier = row)
    } else {
        InfinitySettingsRowLayout(
            title = title,
            subtitle = if (ratio == null) stringResource(Res.string.spectrum_session_unknown) else null,
            modifier = row,
            trailingMaxWidthFraction = .5f,
        ) {
            InfinityScrollingLine {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, softWrap = false)
            }
        }
    }
    if (ratio == null) return
    val progress = if (LocalDesktopReduceMotion.current) null else animateFloatAsState(ratio, label = "session_usage")
    val ink = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val step = size.width / 80
            val fill = progress?.value ?: ratio
            repeat(80) { index ->
                val x = step * (index + .5f)
                val top = if (index % 8 == 0) 0f else size.height * .34f
                drawLine(if ((index + .5f) / 80f <= fill) ink else line,
                    Offset(x, top), Offset(x, size.height), step * .54f)
            }
            val threshold = size.width * thresholdPercent / 100
            drawLine(ink, Offset(threshold, 0f), Offset(threshold, size.height), 2.dp.toPx())
        }
    }
}
