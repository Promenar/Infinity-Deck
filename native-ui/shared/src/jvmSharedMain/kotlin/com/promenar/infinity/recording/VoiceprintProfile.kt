package com.promenar.infinity.recording

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 采集窗口与回放进度共用从左到右的坐标。负值表示尚未确认发言人。 */
internal class VoiceprintProfile(
    val levels: FloatArray,
    val speakers: IntArray,
    val silk: FloatArray,
    val spans: List<RecordingWaveformSpeakerSpan>,
) {
    fun speakerAt(fraction: Float): Int = spans.firstOrNull {
        fraction >= it.startFraction && (fraction < it.endFraction || fraction == 1f && it.endFraction == 1f)
    }?.speakerId ?: -1

    /** 只为回放选择纵向点列。每列保留原位峰值，换人或静音时分开取峰，丝线仍逐采样绘制。 */
    fun peakColumns(widthPx: Float, density: Float): BooleanArray {
        val count = (widthPx / maxOf(1.3f, density * 1.2f)).roundToInt().coerceAtLeast(1)
        if (count >= levels.size) return BooleanArray(levels.size) { levels[it] > 0f }
        val show = BooleanArray(levels.size)
        var start = 0
        for (column in 1..count) {
            val end = column * levels.size / count
            while (start < end) {
                var peak = start++
                if (levels[peak] == 0f) continue
                while (start < end && speakers[start] == speakers[peak] && levels[start] > 0f) {
                    if (levels[start] > levels[peak]) peak = start
                    start++
                }
                show[peak] = true
            }
        }
        return show
    }
}

internal fun voiceprintProfile(
    input: List<Float>,
    spans: List<RecordingWaveformSpeakerSpan>,
    liveDurationMs: Long? = null,
): VoiceprintProfile {
    val count = if (liveDurationMs == null) input.size else WAVEFORM_HISTORY_SIZE
    val offset = input.size - count
    val levels = FloatArray(count) { i ->
        val raw = input.getOrNull(offset + i) ?: 0f
        if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
    }
    val turns = if (liveDurationMs == null) spans else {
        // 录音只显示末尾一段时间，前面留空的区域不能沾上第一位发言人的颜色。
        val windowMs = WAVEFORM_SAMPLE_MILLIS * count.toFloat()
        val start = maxOf(0, -offset).toFloat() / count
        fun x(f: Float) = (1f - (1f - f) * liveDurationMs / windowMs).coerceIn(start, 1f)
        spans.mapNotNull { span ->
            val a = x(span.startFraction)
            val b = x(span.endFraction)
            if (b <= a) null else RecordingWaveformSpeakerSpan(a, b, span.speakerId)
        }
    }
    val speakers = IntArray(count) { -1 }
    var turn = 0
    for (i in levels.indices) {
        val at = (i + .5f) / count
        while (turn < turns.size && turns[turn].endFraction <= at) turn++
        val span = turns.getOrNull(turn)
        if (span != null && at >= span.startFraction) speakers[i] = span.speakerId
    }
    // 丝线层只在同一发言人的连续有声区间内平滑。原始尖峰另绘，静音保持为零。
    val silk = FloatArray(count)
    for (i in levels.indices) {
        if (levels[i] == 0f) continue
        var sum = 3f * levels[i]
        var weight = 3
        for (direction in -1..1 step 2) {
            for (step in 1..2) {
                val j = i + step * direction
                if (j !in levels.indices || speakers[i] != speakers[j] || levels[j] == 0f) break
                val w = 3 - abs(j - i)
                sum += w * levels[j]
                weight += w
            }
        }
        silk[i] = sum / weight
    }
    return VoiceprintProfile(levels, speakers, silk, turns)
}

/** 同一响度标尺用于实时与回放，均方根控制主体，保留短促峰值。 */
internal fun voiceprintLevel(rms: Float, peak: Int): Float =
    .84f * (rms * 4f).coerceIn(0f, 1f) + .16f * (peak / 16_384f).coerceIn(0f, 1f)

/** 每次只累计当前窗口，在读取原始音频的同一遍内产出显示信息。 */
internal class VoiceprintMeter(private val frames: Long) {
    private val count = minOf(frames, 512L).toInt()
    val levels = ArrayList<Float>(count)
    private var start = 0L
    private var end = if (count > 0) boundary(1) else 0L
    private var squares = 0.0
    private var peak = 0

    private fun boundary(index: Int) = frames / count * index + frames % count * index / count

    fun accept(position: Long, magnitude: Int) {
        squares += magnitude.toDouble() * magnitude
        peak = maxOf(peak, magnitude)
        if (position + 1 != end) return
        val rms = sqrt(squares / (end - start)).toFloat() / 32768f
        levels += voiceprintLevel(rms, peak)
        start = end
        if (levels.size < count) end = boundary(levels.size + 1)
        squares = 0.0
        peak = 0
    }
}
