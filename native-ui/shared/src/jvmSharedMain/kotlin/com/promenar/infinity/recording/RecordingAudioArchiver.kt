package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import com.promenar.infinity.recording.contracts.RecordingDigest
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs

internal data class RecordingArchiveEncodeOptions(
    val targetBitrate: Int = DEFAULT_AAC_BITRATE,
    val sampleRate: Int = RecordingStore.SAMPLE_RATE,
    val channelCount: Int = 1,
) {
    init {
        require(targetBitrate > 0)
        require(sampleRate > 0)
        require(channelCount in 1..2)
    }

    companion object {
        const val DEFAULT_AAC_BITRATE = 48_000
        const val VERIFICATION_VERSION = 1
    }
}

internal data class RecordingArchiveProbeResult(
    val durationMs: Long,
    val sampleRate: Int,
    val channelCount: Int,
    val estimatedFrameCount: Long,
)

internal data class RecordingArchiveEncodeResult(
    val encodedBytes: Long,
    val sha256: String,
    val pcmFrameCount: Long,
    val targetBitrate: Int,
    val verificationVersion: Int = RecordingArchiveEncodeOptions.VERIFICATION_VERSION,
)

internal interface RecordingAudioArchiver {
    val isAvailable: Boolean

    suspend fun encodeWavToM4a(
        sourceWav: File,
        targetM4a: File,
        options: RecordingArchiveEncodeOptions = RecordingArchiveEncodeOptions(),
    ): RecordingArchiveEncodeResult

    suspend fun verifyM4a(
        m4aFile: File,
        expectedPcmFrameCount: Long,
        expectedFormat: RecordingAudioFormatSpec = RecordingAudioFormatSpec(),
    ): RecordingArchiveProbeResult

    suspend fun decodeM4aToWav(
        sourceM4a: File,
        targetWav: File,
        expectedFormat: RecordingAudioFormatSpec = RecordingAudioFormatSpec(),
    ): Long
}

internal object UnsupportedRecordingAudioArchiver : RecordingAudioArchiver {
    override val isAvailable: Boolean = false

    override suspend fun encodeWavToM4a(
        sourceWav: File,
        targetM4a: File,
        options: RecordingArchiveEncodeOptions,
    ): RecordingArchiveEncodeResult = throw UnsupportedOperationException("当前平台不支持 M4A 音频归档")

    override suspend fun verifyM4a(
        m4aFile: File,
        expectedPcmFrameCount: Long,
        expectedFormat: RecordingAudioFormatSpec,
    ): RecordingArchiveProbeResult = throw UnsupportedOperationException("当前平台不支持 M4A 音频归档")

    override suspend fun decodeM4aToWav(
        sourceM4a: File,
        targetWav: File,
        expectedFormat: RecordingAudioFormatSpec,
    ): Long = throw UnsupportedOperationException("当前平台不支持 M4A 音频归档")
}

internal fun computeRecordingArchiveSha256(file: File): String = RecordingDigest.sha256Hex(file)

internal fun verifyArchiveFrameTolerance(
    expectedFrames: Long,
    actualFrames: Long,
    sampleRate: Int = RecordingStore.SAMPLE_RATE,
) {
    check(expectedFrames >= 0L && actualFrames >= 0L) { "归档音频帧数不能为负数" }
    if (expectedFrames == 0L) {
        check(actualFrames == 0L) { "空录音的归档帧数必须为零" }
    } else {
        val tolerance = maxOf(4096L, sampleRate / 2L)
        check(actualFrames > 0L && abs(actualFrames - expectedFrames) <= tolerance) {
            "归档音频帧数不符，期望 $expectedFrames 帧，实际 $actualFrames 帧"
        }
    }
}

internal fun readValidatedWavPcmFrameCount(wavFile: File): Long {
    require(wavFile.isFile) { "录音 WAV 文件不存在" }
    return RandomAccessFile(wavFile, "r").use { file ->
        val dataBytes = file.length() - RecordingStore.WAV_HEADER_BYTES
        require(dataBytes >= 0L) { "录音 WAV 文件头不完整" }
        require(dataBytes % 2L == 0L) { "录音 WAV 的 PCM16 数据长度必须为偶数" }
        val header = ByteArray(RecordingStore.WAV_HEADER_BYTES.toInt())
        file.readFully(header)
        require(header.decodeToString(0, 4) == "RIFF" && header.decodeToString(8, 12) == "WAVE") {
            "录音音频不是 WAV 文件"
        }
        // 原始录音为单声道 PCM16，每两个字节对应一帧。
        dataBytes / 2L
    }
}
