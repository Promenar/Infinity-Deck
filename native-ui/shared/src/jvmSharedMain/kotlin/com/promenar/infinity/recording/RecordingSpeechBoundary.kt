package com.promenar.infinity.recording

internal data class RecordingSpeechWindow(
    val onset: Int? = null,
    val end: Int? = null,
) {
    companion object {
        val None = RecordingSpeechWindow()
    }
}

/** 在连续音频中定位已确认的起声和停顿，返回相对于当前 PCM 块的样本偏移。 */
internal class RecordingSpeechBoundary(private val classify: (FloatArray) -> Float) {
    private val window = FloatArray(WINDOW_SAMPLES)
    private var used = 0
    private var speech = 0
    private var silence = 0
    private var utteranceWindows = 0

    // 每次最多输入一个采集块。保留不足一窗的样本，下次接着判定。
    fun accept(pcm: ShortArray): RecordingSpeechWindow {
        var onset: Int? = null
        var endpoint: Int? = null
        for (index in pcm.indices) {
            window[used++] = pcm[index] / 32768f
            if (used < window.size) continue
            used = 0
            val probability = classify(window)
            if (speech < MIN_SPEECH_WINDOWS) {
                speech = if (probability >= ONSET) speech + 1 else 0
                if (speech == MIN_SPEECH_WINDOWS) {
                    onset = index + 1 - speech * WINDOW_SAMPLES
                    utteranceWindows = MIN_SPEECH_WINDOWS
                }
            } else {
                utteranceWindows++
                silence = if (probability < CONTINUATION) silence + 1 else 0
                val voicedWindows = (utteranceWindows - silence).coerceAtLeast(0)
                val silenceWindows = when {
                    voicedWindows < SHORT_UTTERANCE_WINDOWS -> SHORT_UTTERANCE_SILENCE_WINDOWS
                    voicedWindows >= LONG_UTTERANCE_WINDOWS -> LONG_UTTERANCE_SILENCE_WINDOWS
                    else -> MIN_SILENCE_WINDOWS
                }
                if (silence >= silenceWindows) {
                    endpoint = index + 1
                    speech = 0
                    silence = 0
                    utteranceWindows = 0
                }
            }
        }
        return if (onset == null && endpoint == null) RecordingSpeechWindow.None else RecordingSpeechWindow(onset, endpoint)
    }

    companion object {
        const val WINDOW_SAMPLES = 512
        const val ONSET = .5f
        const val CONTINUATION = .28f
        const val MIN_SPEECH_WINDOWS = 3
        const val SHORT_UTTERANCE_WINDOWS = 125
        const val LONG_UTTERANCE_WINDOWS = 468
        const val SHORT_UTTERANCE_SILENCE_WINDOWS = 62
        const val MIN_SILENCE_WINDOWS = 44
        const val LONG_UTTERANCE_SILENCE_WINDOWS = 34
    }
}
