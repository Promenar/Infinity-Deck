package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.DefaultRecordingAtomicFiles
import com.promenar.infinity.recording.contracts.RecordingAtomicFiles
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.abs

@Serializable
internal data class RecordingEnvelopeCacheData(
    @Required val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val audioRevision: Long,
    val frameCount: Long,
    val barCount: Int,
    @Required val algorithmVersion: Int = CURRENT_ALGORITHM_VERSION,
    val peakValues: List<Float>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val CURRENT_ALGORITHM_VERSION = 1
    }
}

internal class RecordingEnvelopeRepository(
    private val atomicFiles: RecordingAtomicFiles = DefaultRecordingAtomicFiles,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun loadOrBuild(
        file: File,
        ref: RecordingAudioRef,
        frameCount: Long,
        provider: RecordingAudioSourceProvider,
    ): List<Float> = withContext(Dispatchers.IO) {
        require(frameCount >= 0L)
        val barCount = minOf(frameCount, 96L).toInt()
        val cached = try {
            json.decodeFromString<RecordingEnvelopeCacheData>(file.readText())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            null
        }
        if (cached != null &&
            cached.schemaVersion == RecordingEnvelopeCacheData.CURRENT_SCHEMA_VERSION &&
            cached.audioRevision == ref.audioRevision &&
            cached.frameCount == frameCount &&
            cached.barCount == barCount &&
            cached.algorithmVersion == RecordingEnvelopeCacheData.CURRENT_ALGORITHM_VERSION &&
            cached.peakValues.size == barCount &&
            cached.peakValues.all { it in 0f..1f }
        ) {
            return@withContext cached.peakValues
        }

        val peaks = if (barCount == 0) emptyList() else buildPeaks(ref, frameCount, barCount, provider)
        val data = RecordingEnvelopeCacheData(
            audioRevision = ref.audioRevision,
            frameCount = frameCount,
            barCount = barCount,
            peakValues = peaks,
        )
        try {
            atomicFiles.writeBytesAtomically(file, json.encodeToString(data).encodeToByteArray())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            // 缓存写入失败时仍可使用本次计算的波形。
        }
        peaks
    }

    private suspend fun buildPeaks(
        ref: RecordingAudioRef,
        frameCount: Long,
        barCount: Int,
        provider: RecordingAudioSourceProvider,
    ): List<Float> {
        val buffer = ShortArray(4096)
        // 拆成商与余数计算柱边界，避免总帧数与柱序号相乘时溢出。
        val quotient = frameCount / barCount
        val remainder = frameCount % barCount
        return provider.open(ref, AudioFrameRange(0L, frameCount)).use { reader ->
            var position = 0L
            List(barCount) { index ->
                val end = quotient * (index + 1) + remainder * (index + 1) / barCount
                var peak = 0
                while (position < end) {
                    val requested = minOf(buffer.size.toLong(), end - position).toInt()
                    val count = reader.read(buffer, maxFrames = requested)
                    check(count in 1..requested) { "音频帧数不足或读取数量异常" }
                    repeat(count) { sample ->
                        peak = maxOf(peak, abs(buffer[sample].toInt()))
                    }
                    position += count.toLong()
                }
                (peak / 16_384f).coerceAtMost(1f)
            }
        }
    }
}
