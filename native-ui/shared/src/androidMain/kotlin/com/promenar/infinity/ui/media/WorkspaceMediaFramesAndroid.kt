package com.promenar.infinity.ui.media

import android.media.MediaMetadataRetriever
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withPermit

/** 等分抽样，解码失败不补帧。滚动掠过时跳过解码，退出组合即释放。 */
@Composable
internal actual fun rememberFilmFrames(available: MediaResolution.Available): List<ImageBitmap> {
    val context = LocalContext.current.applicationContext
    val visible = LocalWorkspaceVisible.current && !LocalInspectionMode.current
    var frames by remember(available) { mutableStateOf<List<ImageBitmap>?>(null) }
    LaunchedEffect(available, visible) {
        if (!visible || frames != null) return@LaunchedEffect
        delay(220)
        frames = try {
            filmDecodeGate.withPermit {
                withContext(Dispatchers.IO) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, playbackUri(available.source))
                        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull() ?: return@withContext emptyList<ImageBitmap>()
                        if (duration !in 1000L..(Long.MAX_VALUE / 1000)) return@withContext emptyList<ImageBitmap>()
                        val count = (duration / 1500L).coerceIn(4, 8).toInt()
                        List(count) { index ->
                            ensureActive()
                            val time = (duration * 1000L / (count * 2)) * (index * 2 + 1)
                            requireNotNull(retriever.getScaledFrameAtTime(
                                time, MediaMetadataRetriever.OPTION_CLOSEST, 160, 120,
                            )).asImageBitmap()
                        }
                    } finally {
                        retriever.release()
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { emptyList() }
    }
    return frames.orEmpty()
}
