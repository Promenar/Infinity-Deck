package com.promenar.infinity.ui.production

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.domain.media.MediaSource
import java.nio.ByteOrder
import kotlin.math.abs
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

@Composable
internal actual fun rememberVoiceWaveformDecoder(): suspend (MediaSource) -> List<Float>? {
    val appContext = LocalContext.current.applicationContext
    return remember(appContext) {
        val decoder: suspend (MediaSource) -> List<Float>? = { source ->
            decodeAndroidVoiceWaveform(appContext, source)
        }
        decoder
    }
}

private suspend fun decodeAndroidVoiceWaveform(context: Context, source: MediaSource): List<Float>? {
    val extractor = MediaExtractor()
    var decoder: MediaCodec? = null
    try {
        when (source) {
            is MediaSource.LocalFile -> extractor.setDataSource(source.file.absolutePath)
            is MediaSource.ContentUri -> extractor.setDataSource(context, Uri.parse(source.uri), null)
        }
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return null
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val duration = (if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 120_000_000L)
            .coerceIn(1L, 120_000_000L)
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME) ?: return null)
        decoder = codec
        codec.configure(format, null, null, 0)
        codec.start()
        val values = VoiceWaveformAccumulator(duration)
        val info = MediaCodec.BufferInfo()
        var inputEnded = false
        var outputEnded = false
        var floatPcm = false
        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!outputEnded && System.nanoTime() < deadline) {
            currentCoroutineContext().ensureActive()
            if (!inputEnded) {
                val index = codec.dequeueInputBuffer(10_000)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index) ?: return null
                    val count = extractor.readSampleData(buffer, 0)
                    val time = extractor.sampleTime
                    inputEnded = count < 0 || time >= duration
                    codec.queueInputBuffer(
                        index,
                        0,
                        if (inputEnded) 0 else count,
                        if (inputEnded) 0 else time,
                        if (inputEnded) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0,
                    )
                    if (!inputEnded) extractor.advance()
                }
            }
            val output = codec.dequeueOutputBuffer(info, 10_000)
            if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val outFormat = codec.outputFormat
                floatPcm = outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                rate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else if (output >= 0) {
                try {
                    codec.getOutputBuffer(output)?.let { buffer ->
                        buffer.order(ByteOrder.LITTLE_ENDIAN)
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        var sample = 0
                        while (buffer.remaining() >= if (floatPcm) 4 else 2) {
                            val amplitude = if (floatPcm) abs(buffer.float) else pcm16Amplitude(buffer.short)
                            val time = info.presentationTimeUs +
                                sample.toLong() * 1_000_000 / (rate.toLong() * channels.coerceAtLeast(1))
                            values.record(amplitude, time)
                            sample++
                        }
                    }
                    outputEnded = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                } finally {
                    codec.releaseOutputBuffer(output, false)
                }
            }
        }
        return if (outputEnded) values.snapshot() else null
    } finally {
        decoder?.let { runCatching { it.stop() }; it.release() }
        extractor.release()
    }
}
