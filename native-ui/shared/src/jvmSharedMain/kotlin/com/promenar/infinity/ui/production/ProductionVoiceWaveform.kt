package com.promenar.infinity.ui.production

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.p2_voice_waveform
import com.promenar.infinity.resources.p2_waveform_unavailable
import com.promenar.infinity.ui.media.LocalWorkspaceMedia
import com.promenar.infinity.ui.theme.InfinityMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private enum class WaveformDisplayState { LOADING, READY, UNAVAILABLE }

private const val SkeletonBarCount = 30

/** 平台音频波形真实解码器：Android 走 MediaExtractor/MediaCodec，Desktop 走 AudioSystem + CoreAudio 真实 PCM 解码。 */
@Composable
internal expect fun rememberVoiceWaveformDecoder(): suspend (MediaSource) -> List<Float>?

/** 波形按真实解码振幅绘制；首帧即保留 48dp 定高槽位防列表跳动，最长采样两分钟。 */
@Composable
internal fun ProductionVoiceWaveform(path: String) {
    val environment = LocalWorkspaceMedia.current
    val decodeWaveform = rememberVoiceWaveformDecoder()
    var peaks by remember(environment, path) { mutableStateOf<List<Float>?>(null) }
    var loaded by remember(environment, path) { mutableStateOf(false) }
    LaunchedEffect(environment, path, decodeWaveform) {
        if (environment != null) {
            try {
                peaks = withContext(Dispatchers.IO) {
                    val mapped = environment.resolver.productionPath(environment.sessionId, path)
                    val available = environment.resolver.resolve(environment.sessionId, mapped) as? MediaResolution.Available
                    if (available != null) decodeWaveform(available.source) else null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                peaks = null
            }
        }
        loaded = true
    }
    val label = stringResource(Res.string.p2_voice_waveform)
    val color = MaterialTheme.colorScheme.primary
    val skeletonColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
    val values = peaks
    val displayState = when {
        !values.isNullOrEmpty() -> WaveformDisplayState.READY
        loaded -> WaveformDisplayState.UNAVAILABLE
        else -> WaveformDisplayState.LOADING
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = displayState,
            transitionSpec = { InfinityMotion.fadeThrough() },
            label = "voice_waveform_state",
        ) { state ->
            when (state) {
                WaveformDisplayState.LOADING -> Canvas(Modifier.fillMaxWidth().height(32.dp)) {
                    val step = size.width / SkeletonBarCount
                    for (i in 0 until SkeletonBarCount) {
                        val height = size.height * (0.25f + (i % 3) * 0.16f)
                        val x = (i + 0.5f) * step
                        drawLine(
                            skeletonColor,
                            Offset(x, (size.height - height) / 2),
                            Offset(x, (size.height + height) / 2),
                            strokeWidth = (step * 0.45f).coerceAtLeast(1.5f),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                WaveformDisplayState.READY -> {
                    val readyValues = values.orEmpty()
                    Canvas(Modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = label }) {
                        if (readyValues.isEmpty()) return@Canvas
                        val step = size.width / readyValues.size
                        readyValues.forEachIndexed { index, peak ->
                            val height = (peak.coerceIn(0f, 1f) * size.height).coerceAtLeast(2f)
                            val x = (index + 0.5f) * step
                            drawLine(
                                color,
                                Offset(x, (size.height - height) / 2),
                                Offset(x, (size.height + height) / 2),
                                strokeWidth = (step * 0.55f).coerceAtLeast(1f),
                            )
                        }
                    }
                }
                WaveformDisplayState.UNAVAILABLE -> Text(
                    stringResource(Res.string.p2_waveform_unavailable),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
