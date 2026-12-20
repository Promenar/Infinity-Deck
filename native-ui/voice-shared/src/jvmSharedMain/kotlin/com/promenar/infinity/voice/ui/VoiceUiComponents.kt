package com.promenar.infinity.voice.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.recording.RecordingWaveformSamples
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.flow.StateFlow

/** 单源品牌光学声波标志：纯矢量绘制，零 Emoji、零外部位图依赖、100% 语义主题色。 */
@Composable
internal fun VoiceBrandGlyph(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val container = if (dark) scheme.surfaceContainerHigh else scheme.primaryContainer.copy(alpha = 0.72f)
    val borderColor = if (dark) scheme.primary.copy(alpha = 0.28f) else scheme.primary.copy(alpha = 0.20f)
    val accent = scheme.primary
    val secondaryAccent = scheme.onPrimaryContainer

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.28f),
        color = container,
        border = BorderStroke(0.75.dp, borderColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.2f)) {
            val heights = listOf(0.36f, 0.72f, 1.0f, 0.62f, 0.34f)
            val count = heights.size
            val barWidth = (this.size.width / (count * 2f - 1f)).coerceAtLeast(2.dp.toPx())
            val gap = barWidth
            val totalW = count * barWidth + (count - 1) * gap
            val startX = (this.size.width - totalW) / 2f
            val centerY = this.size.height / 2f
            heights.forEachIndexed { idx, ratio ->
                val barH = this.size.height * ratio
                val x = startX + idx * (barWidth + gap) + barWidth / 2f
                drawLine(
                    color = if (idx == 2) accent else secondaryAccent.copy(alpha = if (dark) 0.78f else 0.70f),
                    start = Offset(x, centerY - barH / 2f),
                    end = Offset(x, centerY + barH / 2f),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
internal fun VoiceStepPill(
    stepText: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Capsule,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Text(
            text = stepText,
            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

internal enum class VoiceStatusTone {
    READY,
    ACTIVE,
    WARNING,
    NEUTRAL,
}

@Composable
internal fun VoiceStatusBadge(
    label: String,
    tone: VoiceStatusTone,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val bg: Color
    val fg: Color
    when (tone) {
        VoiceStatusTone.READY -> {
            bg = domain.successContainer.copy(alpha = 0.55f)
            fg = domain.success
        }
        VoiceStatusTone.ACTIVE -> {
            bg = scheme.primaryContainer.copy(alpha = 0.65f)
            fg = scheme.primary
        }
        VoiceStatusTone.WARNING -> {
            bg = domain.warningContainer.copy(alpha = 0.60f)
            fg = domain.warning
        }
        VoiceStatusTone.NEUTRAL -> {
            bg = scheme.surfaceContainerHighest.copy(alpha = 0.72f)
            fg = scheme.onSurfaceVariant
        }
    }
    Surface(
        modifier = modifier,
        shape = InfinityShapeTokens.Small,
        color = bg,
    ) {
        Text(
            text = label,
            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** 紧凑实时采样声波条：直接订阅 [RecordingController.waveform]，暂停时平滑收拢至静态低振幅。 */
@Composable
internal fun VoiceMiniLiveWaveform(
    waveformFlow: StateFlow<RecordingWaveformSamples>,
    live: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 9,
) {
    val samples by waveformFlow.collectAsStateWithLifecycle()
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val fallbackRatios = listOf(0.28f, 0.56f, 0.42f, 0.86f, 0.64f, 0.92f, 0.48f, 0.70f, 0.34f)
    val tail = samples.levels.takeLast(barCount)

    Canvas(modifier = modifier.width(46.dp).height(18.dp)) {
        val count = barCount.coerceAtLeast(3)
        val barW = 2.5.dp.toPx()
        val gap = ((size.width - count * barW) / (count - 1).coerceAtLeast(1)).coerceAtLeast(1.dp.toPx())
        val midY = size.height / 2f
        for (idx in 0 until count) {
            val raw = if (tail.isNotEmpty()) {
                val sampleIdx = idx - (count - tail.size)
                if (sampleIdx >= 0) tail[sampleIdx] else 0.16f
            } else {
                if (live) fallbackRatios[idx % fallbackRatios.size] * 0.45f else 0.20f
            }
            val ratio = (if (live) raw.coerceIn(0.18f, 1.0f) else 0.22f)
            val barH = (size.height * ratio).coerceAtLeast(3.dp.toPx())
            val x = idx * (barW + gap) + barW / 2f
            drawLine(
                color = if (live) primary.copy(alpha = 0.88f) else muted,
                start = Offset(x, midY - barH / 2f),
                end = Offset(x, midY + barH / 2f),
                strokeWidth = barW,
                cap = StrokeCap.Round,
            )
        }
    }
}
