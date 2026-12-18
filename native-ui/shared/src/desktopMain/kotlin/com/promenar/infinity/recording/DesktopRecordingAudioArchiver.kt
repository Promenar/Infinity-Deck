package com.promenar.infinity.recording

import com.promenar.infinity.desktop.nativebridge.MacAudioArchiveBridge
import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal class DesktopRecordingAudioArchiver : RecordingAudioArchiver {
    override val isAvailable: Boolean get() = MacAudioArchiveBridge.isAvailable

    override suspend fun encodeWavToM4a(
        sourceWav: File,
        targetM4a: File,
        options: RecordingArchiveEncodeOptions,
    ): RecordingArchiveEncodeResult = withContext(Dispatchers.IO) {
        requireAvailable()
        val sampleCount = readValidatedWavPcmFrameCount(sourceWav)
        require(sampleCount % options.channelCount == 0L) { "录音 WAV 包含不完整的 PCM16 帧" }
        val pcmFrameCount = sampleCount / options.channelCount
        require(pcmFrameCount > 0L) { "空录音无法编码为 M4A" }
        validateWavFormat(sourceWav, pcmFrameCount, options)

        val staging = createStagingFile(targetM4a, ".m4a")
        try {
            val encodedFrames = MacAudioArchiveBridge.encodeWavToM4a(
                sourceWav.absolutePath, staging.absolutePath, options.sampleRate, options.channelCount, options.targetBitrate,
            )
            check(encodedFrames == pcmFrameCount &&
                sourceWav.length() == RecordingStore.WAV_HEADER_BYTES + pcmFrameCount * options.channelCount * 2L
            ) { "录音 WAV 在归档期间发生长度变化或未完整编码" }
            currentCoroutineContext().ensureActive()
            verifyM4a(
                staging,
                pcmFrameCount,
                RecordingAudioFormatSpec(sampleRate = options.sampleRate, channelCount = options.channelCount),
            )
            currentCoroutineContext().ensureActive()
            // 在替换目标前完成哈希，确保摘要与本次已经验证的归档字节对应。
            val result = RecordingArchiveEncodeResult(
                staging.length(),
                computeRecordingArchiveSha256(staging),
                pcmFrameCount,
                options.targetBitrate,
            )
            currentCoroutineContext().ensureActive()
            replaceFromStaging(staging, targetM4a)
            result
        } finally {
            staging.delete()
        }
    }

    override suspend fun verifyM4a(
        m4aFile: File,
        expectedPcmFrameCount: Long,
        expectedFormat: RecordingAudioFormatSpec,
    ): RecordingArchiveProbeResult = withContext(Dispatchers.IO) {
        requireAvailable()
        validateExpectedFormat(expectedFormat)
        require(m4aFile.isFile && m4aFile.length() > 0L) { "M4A 归档不存在或为空" }
        val probe = MacAudioArchiveBridge.probeM4a(m4aFile.absolutePath)
        check(probe.size == 3) { "M4A 归档探测结果不完整" }
        val (sampleRate, channelCount, decodedFrames) = probe
        check(sampleRate == expectedFormat.sampleRate.toLong()) { "归档音频采样率与预期不一致" }
        check(channelCount == expectedFormat.channelCount.toLong()) { "归档音频声道数与预期不一致" }
        check(decodedFrames > 0L) { "M4A 归档未能完整解码出音频帧" }
        verifyArchiveFrameTolerance(expectedPcmFrameCount, decodedFrames, expectedFormat.sampleRate)
        RecordingArchiveProbeResult(
            decodedFrames * 1_000L / sampleRate,
            sampleRate.toInt(),
            channelCount.toInt(),
            decodedFrames,
        )
    }

    override suspend fun decodeM4aToWav(
        sourceM4a: File,
        targetWav: File,
        expectedFormat: RecordingAudioFormatSpec,
    ): Long = withContext(Dispatchers.IO) {
        requireAvailable()
        validateExpectedFormat(expectedFormat)
        require(sourceM4a.isFile && sourceM4a.length() > 0L) { "M4A 归档不存在或为空" }
        val staging = createStagingFile(targetWav, ".wav")
        try {
            val frameCount = MacAudioArchiveBridge.decodeM4aToWav(
                sourceM4a.absolutePath, staging.absolutePath, expectedFormat.sampleRate, expectedFormat.channelCount,
            )
            check(frameCount > 0L &&
                staging.length() == RecordingStore.WAV_HEADER_BYTES + frameCount * expectedFormat.bytesPerFrame
            ) { "M4A 归档未能完整解码出音频帧" }
            currentCoroutineContext().ensureActive()
            replaceFromStaging(staging, targetWav)
            frameCount
        } finally {
            staging.delete()
        }
    }

    private fun requireAvailable() {
        if (!isAvailable) throw UnsupportedOperationException("当前平台不支持 M4A 音频归档")
    }

    private fun validateExpectedFormat(format: RecordingAudioFormatSpec) {
        require(format.sampleRate > 0 && format.channelCount in 1..2 && format.bitsPerSample == 16) {
            "归档音频格式必须使用有效采样率的单声道或立体声 PCM16"
        }
    }

    private fun validateWavFormat(source: File, pcmFrameCount: Long, options: RecordingArchiveEncodeOptions) {
        RandomAccessFile(source, "r").use { wav ->
            val header = ByteArray(RecordingStore.WAV_HEADER_BYTES.toInt())
            wav.readFully(header)
            val fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val bytesPerFrame = options.channelCount * 2
            val dataBytes = pcmFrameCount * bytesPerFrame
            require(header.decodeToString(0, 4) == "RIFF" && header.decodeToString(8, 16) == "WAVEfmt " &&
                header.decodeToString(36, 40) == "data" && fields.getInt(16) == 16 &&
                fields.getShort(20).toInt() == 1 && fields.getShort(34).toInt() == 16
            ) { "录音 WAV 必须使用标准 44 字节 PCM16 文件头" }
            require(fields.getShort(22).toInt() == options.channelCount &&
                fields.getInt(24) == options.sampleRate && fields.getShort(32).toInt() == bytesPerFrame
            ) { "录音 WAV 的采样率或声道数与归档参数不一致" }
            require(wav.length() == RecordingStore.WAV_HEADER_BYTES + dataBytes &&
                Integer.toUnsignedLong(fields.getInt(40)) == dataBytes &&
                Integer.toUnsignedLong(fields.getInt(4)) == dataBytes + 36L
            ) { "录音 WAV 的 PCM 数据长度不一致" }
        }
    }

    private fun createStagingFile(target: File, suffix: String): File {
        val parent = checkNotNull(target.absoluteFile.parentFile)
        val directory = Files.createDirectories(parent.toPath())
        return Files.createTempFile(directory, ".recording-archive-", suffix).toFile()
    }

    private fun replaceFromStaging(staging: File, target: File) {
        try {
            Files.move(staging.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(staging.toPath(), target.toPath(), REPLACE_EXISTING)
        }
    }
}
