package com.promenar.infinity.recording

import java.io.File

interface RecordingRefiner : AutoCloseable {
    fun refine(pcm: ShortArray): String?
    override fun close() = Unit
}

fun interface RecordingRefinerFactory {
    fun create(directory: File, hotwords: List<RecordingHotword>): RecordingRefiner
}

private val senseVoiceControlTagRegex = Regex("<\\|[^|]+\\|>")

fun sanitizeSenseVoiceOutput(raw: String, hotwords: List<RecordingHotword>): String? {
    val cleaned = normalizeRecordingText(senseVoiceControlTagRegex.replace(raw, ""))
    if (cleaned.isBlank()) return null
    val replaced = if (hotwords.isEmpty()) cleaned else RecordingHotwordReplacer(hotwords).replace(cleaned)
    return normalizeRecordingText(replaced).takeIf { it.isNotBlank() }
}

object EmptyRecordingDecoder : RecordingDecoder {
    override fun accept(pcm: ShortArray) = RecordingRecognition("")
    override fun reset() = Unit
    override fun finish() = ""
}

class RecordingReplacingDecoder(
    private val delegate: RecordingDecoder,
    entries: List<RecordingHotword>,
) : RecordingDecoder by delegate {
    private val replacer = RecordingHotwordReplacer(entries)
    override fun accept(pcm: ShortArray): RecordingRecognition = delegate.accept(pcm).let { it.copy(text = replacer.replace(it.text)) }
    override fun restartAtOnset(onset: Int, pcm: ShortArray): RecordingRecognition =
        delegate.restartAtOnset(onset, pcm).let { it.copy(text = replacer.replace(it.text)) }
    override fun finish() = replacer.replace(delegate.finish())
}

data class RecordingSpeakerResult(
    val turns: List<RecordingSpeakerTurn>,
    val speakers: List<RecordingSpeaker>,
)

data class RecordingSpeakerModels(val segmentation: File, val embedding: File)

enum class RecordingRefineMode {
    AUTO,
    ALWAYS_ON,
    OFF,
}

const val RECORDING_PLAYBACK_MIN_SPEED = 0.75f
const val RECORDING_PLAYBACK_MAX_SPEED = 2.0f
val RECORDING_PLAYBACK_SPEED_PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

fun normalizeRecordingPlaybackSpeed(speed: Float): Float {
    require(speed.isFinite()) { "播放倍速必须是有限数值" }
    return speed.coerceIn(RECORDING_PLAYBACK_MIN_SPEED, RECORDING_PLAYBACK_MAX_SPEED)
}

interface RecordingAudioPlayer : AutoCloseable {
    fun open(wavFile: File)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun stop()
    fun currentPositionMs(): Long
    fun durationMs(): Long
    fun isPlaying(): Boolean
    fun setPlaybackSpeed(speed: Float) { normalizeRecordingPlaybackSpeed(speed) }
    fun playbackSpeed(): Float = 1.0f
}
