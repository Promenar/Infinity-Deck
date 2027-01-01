package com.promenar.infinity.ui.media

import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withPermit

private const val FILM_FRAMES_LRU_CAPACITY = 16

private data class FilmFramesCacheKey(
    val source: MediaSource,
    val sizeBytes: Long,
    val sha256: String?,
    val durationMs: Long?,
)

private val filmFramesLruCache = LruCache<FilmFramesCacheKey, List<ImageBitmap>>(FILM_FRAMES_LRU_CAPACITY)

/** 等分关键帧抽样，解码失败不补帧；进程级 16 条 LRU 缓存复用已解码抽帧，滚动掠过时跳过解码。 */
@Composable
internal actual fun rememberFilmFrames(available: MediaResolution.Available): List<ImageBitmap> {
    val context = LocalContext.current.applicationContext
    val visible = LocalWorkspaceVisible.current && !LocalInspectionMode.current
    val cacheKey = remember(available) {
        FilmFramesCacheKey(
            source = available.source,
            sizeBytes = available.ref.sizeBytes,
            sha256 = available.ref.sha256,
            durationMs = available.ref.durationMs,
        )
    }
    var frames by remember(cacheKey) { mutableStateOf(filmFramesLruCache.get(cacheKey)) }
    LaunchedEffect(cacheKey, visible) {
        if (!visible || frames != null) return@LaunchedEffect
        filmFramesLruCache.get(cacheKey)?.let { cached ->
            frames = cached
            return@LaunchedEffect
        }
        delay(220)
        val decoded = try {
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
                                time, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 160, 120,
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
        if (decoded.isNotEmpty()) {
            filmFramesLruCache.put(cacheKey, decoded)
        }
        frames = decoded
    }
    return frames.orEmpty()
}
