package com.promenar.infinity.ui.media

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.ui.production.rememberVoiceWaveformDecoder
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal fun filmSeekTarget(duration: Long, fraction: Float): Long? =
    if (duration <= 0L || !fraction.isFinite()) null
    else (duration * fraction.toDouble().coerceIn(0.0, 1.0)).roundToLong().coerceIn(0L, duration)

/** 仅处理有明确帧长的小端 PCM16。按完整时域分桶，截断流与未知编码均不显示波形。 */
internal fun readFilmPcm(stream: InputStream, buckets: Int = 180, checkActive: () -> Unit = {}): List<Float>? {
    val input = DataInputStream(stream.buffered())
    fun le32() = Integer.reverseBytes(input.readInt())
    fun le16() = java.lang.Short.reverseBytes(input.readShort()).toInt() and 0xffff
    return try {
        if (input.readInt() != 0x52494646) return null // RIFF
        val length = le32()
        if (length <= 0 || input.readInt() != 0x57415645) return null // WAVE
        var channels = 0
        var offset = 4
        while (offset < minOf(length, 1024 * 1024)) {
            val tag = input.readInt()
            val size = le32()
            offset += 8
            if (size < 0 || size > length - offset) return null
            var consumed = 0
            if (tag == 0x666d7420) { // fmt
                if (size < 16 || le16() != 1) return null
                channels = le16()
                if (channels !in 1..8 || le32() <= 0) return null
                le32()
                if (le16() != channels * 2 || le16() != 16) return null
                consumed = 16
            } else if (tag == 0x64617461) { // data
                if (channels == 0 || size !in 1..(32 * 1024 * 1024) || size % (channels * 2) != 0) return null
                val frames = size / (channels * 2)
                val peaks = FloatArray(minOf(frames, buckets))
                val bytes = ByteArray(8192)
                var cursor = 0
                while (cursor < size) {
                    checkActive()
                    val count = minOf(bytes.size, size - cursor)
                    input.readFully(bytes, 0, count)
                    for (i in 0 until count step 2) {
                        val frame = (cursor + i) / (2 * channels)
                        val bucket = (frame.toLong() * peaks.size / frames).toInt()
                        val sample = (bytes[i].toInt() and 255) or (bytes[i + 1].toInt() shl 8)
                        peaks[bucket] = maxOf(peaks[bucket], abs(sample) / 32768f)
                    }
                    cursor += count
                }
                return peaks.toList()
            }
            val rest = size - consumed + (size and 1)
            if (rest > 1024 * 1024 || input.skipBytes(rest) != rest) return null
            offset += size + (size and 1)
        }
        null
    } catch (_: java.io.EOFException) { null }
}

internal val filmDecodeGate = Semaphore(2)

@Composable
internal fun rememberFilmPeaks(available: MediaResolution.Available, playerDuration: Long = 0L): List<Float> {
    val decode = rememberVoiceWaveformDecoder()
    val visible = LocalWorkspaceVisible.current && !LocalInspectionMode.current
    var levels by remember(available) { mutableStateOf<List<Float>?>(null) }
    val duration = playerDuration.takeIf { it > 0L } ?: available.ref.durationMs ?: 0L
    val canDecode = duration in 1L..120_000L
    LaunchedEffect(available, visible, canDecode) {
        if (!visible || !levels.isNullOrEmpty()) return@LaunchedEffect
        delay(180)
        levels = try {
            filmDecodeGate.withPermit {
                withContext(Dispatchers.IO) {
                    val source = available.source
                    val ref = available.ref
                    val job = currentCoroutineContext()
                    val pcm = if (source is MediaSource.LocalFile && ref.path.endsWith(".wav", true)) {
                        source.file.inputStream().use { readFilmPcm(it) { job.ensureActive() } }
                    } else null
                    // 原声纹解码器最多覆盖 120 秒，不能把前段峰值拉伸至整条长音频。
                    pcm ?: if (canDecode) decode(source) else null
                }
            }.orEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { emptyList() }
    }
    return levels.orEmpty()
}

@Composable
internal expect fun rememberFilmFrames(available: MediaResolution.Available): List<ImageBitmap>

internal val LocalFilmFrames = compositionLocalOf { emptyList<ImageBitmap>() }
internal val LocalFilmLevels = compositionLocalOf { emptyList<Float>() }
