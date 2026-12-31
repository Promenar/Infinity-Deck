package com.promenar.infinity.ui.media

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.recording.RecordingVoiceprint
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.media_playback_progress
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FilmStrip(frames: List<ImageBitmap>, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(6.dp)), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        frames.forEach { frame ->
            Image(frame, null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop)
        }
    }
}

/** 保留原生滑条的无障碍、键盘与手势仲裁，仅在松手时向播放引擎提交一次定位。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilmTimeline(
    position: Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    levels: List<Float> = LocalFilmLevels.current,
    frames: List<ImageBitmap> = LocalFilmFrames.current,
) {
    val shade = MaterialTheme.colorScheme.scrim
    val cursorColor = MaterialTheme.infinityDomainColors.overlayContent
    val voice = LocalFilmVoiceprint.current
    val label = stringResource(Res.string.media_playback_progress)
    var pending by remember(duration) { mutableStateOf<Float?>(null) }
    val fraction = pending ?: if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val gain by animateFloatAsState(
        if (levels.isEmpty()) 0f else 1f, tween(InfinityMotion.effectiveDurationShort), label = "film_peaks",
    )
    Slider(
        value = fraction,
        enabled = duration > 0,
        onValueChange = { pending = it },
        onValueChangeFinished = {
            pending?.let { filmSeekTarget(duration, it) }?.let(onSeek)
            pending = null
        },
        modifier = modifier.semantics { contentDescription = label },
        thumb = { Spacer(Modifier.size(10.dp)) },
        track = {
            if (voice != null && levels.isNotEmpty()) {
                RecordingVoiceprint(Modifier.fillMaxWidth().height(146.dp), emptyList(), levels, fraction,
                    playing = voice && pending == null, scrubbing = pending != null)
            } else Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
                if (frames.size >= 2) FilmStrip(frames, Modifier.fillMaxWidth().height(31.dp))
                Canvas(Modifier.matchParentSize()) {
                    val x = fraction * size.width
                    val y = center.y
                    if (frames.size >= 2) {
                        drawRect(shade.copy(alpha = .38f), Offset(x, y - 15.5.dp.toPx()),
                            Size(size.width - x, 31.dp.toPx()))
                        drawLine(cursorColor, Offset(x, 0f), Offset(x, size.height),
                            if (pending == null) 2.dp.toPx() else 4.dp.toPx(), StrokeCap.Round)
                    } else {
                        if (levels.isNotEmpty()) {
                            val pitch = size.width / levels.size
                            val stroke = minOf(pitch * .62f, 2.4.dp.toPx())
                            levels.forEachIndexed { i, level ->
                                val xx = (i + .5f) * pitch
                                val radius = level.coerceIn(0f, 1f) * (y - stroke / 2) * gain
                                val alpha = if (xx < x || position == 0L && pending == null) 1f else .36f
                                drawLine(accent.copy(alpha = alpha), Offset(xx, y - radius),
                                    Offset(xx, y + radius), stroke, StrokeCap.Round)
                            }
                        } else {
                            drawLine(accent.copy(alpha = .28f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
                            if (duration <= 0L) return@Canvas
                            val count = (size.width / 6.dp.toPx()).toInt().coerceAtLeast(2)
                            for (index in 0..count) {
                                val xx = index * size.width / count
                                val h = (if (index % 5 == 0) 9.dp else 5.dp).toPx()
                                drawLine(accent.copy(alpha = if (xx < x) .76f else .32f),
                                    Offset(xx, y - h), Offset(xx, y - 3.dp.toPx()), .8.dp.toPx())
                            }
                            drawLine(accent, Offset(0f, y), Offset(x, y), 1.5.dp.toPx())
                        }
                        if (duration > 0 && (levels.isEmpty() || pending != null || position > 0)) {
                            val head = Offset(x, y)
                            if (pending != null) drawCircle(accent.copy(alpha = .24f), 12.dp.toPx(), head)
                            drawCircle(accent, if (pending == null) 5.dp.toPx() else 3.5.dp.toPx(), head)
                        }
                    }
                }
            }
        },
    )
}
