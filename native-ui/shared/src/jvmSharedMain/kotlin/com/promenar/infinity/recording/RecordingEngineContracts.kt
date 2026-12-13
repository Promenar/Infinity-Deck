package com.promenar.infinity.recording

import java.io.File

internal interface RecordingRefiner : AutoCloseable {
    fun refine(pcm: ShortArray): String?
    override fun close() = Unit
}

internal fun interface RecordingRefinerFactory {
    fun create(directory: File, hotwords: List<RecordingHotword>): RecordingRefiner
}

private val senseVoiceControlTagRegex = Regex("<\\|[^|]+\\|>")

internal fun sanitizeSenseVoiceOutput(raw: String, hotwords: List<RecordingHotword>): String? {
    val cleaned = normalizeRecordingText(senseVoiceControlTagRegex.replace(raw, ""))
    if (cleaned.isBlank()) return null
    val replaced = if (hotwords.isEmpty()) cleaned else RecordingHotwordReplacer(hotwords).replace(cleaned)
    return normalizeRecordingText(replaced).takeIf { it.isNotBlank() }
}

internal object EmptyRecordingDecoder : RecordingDecoder {
    override fun accept(pcm: ShortArray) = RecordingRecognition("")
    override fun reset() = Unit
    override fun finish() = ""
}

internal class RecordingReplacingDecoder(
    private val delegate: RecordingDecoder,
    entries: List<RecordingHotword>,
) : RecordingDecoder by delegate {
    private val replacer = RecordingHotwordReplacer(entries)
    override fun accept(pcm: ShortArray): RecordingRecognition = delegate.accept(pcm).let { it.copy(text = replacer.replace(it.text)) }
    override fun restartAtOnset(onset: Int, pcm: ShortArray): RecordingRecognition =
        delegate.restartAtOnset(onset, pcm).let { it.copy(text = replacer.replace(it.text)) }
    override fun finish() = replacer.replace(delegate.finish())
}

internal data class RecordingSpeakerResult(
    val turns: List<RecordingSpeakerTurn>,
    val speakers: List<RecordingSpeaker>,
)

internal data class RecordingSpeakerModels(val segmentation: File, val embedding: File)

internal enum class RecordingRefineMode {
    AUTO,
    ALWAYS_ON,
    OFF,
}

internal interface RecordingAudioPlayer : AutoCloseable {
    fun open(wavFile: File)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun stop()
    fun currentPositionMs(): Long
    fun durationMs(): Long
    fun isPlaying(): Boolean
}
