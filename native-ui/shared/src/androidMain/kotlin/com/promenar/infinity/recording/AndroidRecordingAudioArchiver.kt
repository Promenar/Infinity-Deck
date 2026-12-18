package com.promenar.infinity.recording

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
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

internal class AndroidRecordingAudioArchiver : RecordingAudioArchiver {
    override val isAvailable: Boolean = true

    override suspend fun encodeWavToM4a(
        sourceWav: File,
        targetM4a: File,
        options: RecordingArchiveEncodeOptions,
    ): RecordingArchiveEncodeResult = withContext(Dispatchers.IO) {
        val sampleCount = readValidatedWavPcmFrameCount(sourceWav)
        require(sampleCount % options.channelCount == 0L) { "录音 WAV 包含不完整的 PCM16 帧" }
        val pcmFrameCount = sampleCount / options.channelCount
        require(pcmFrameCount > 0L) { "空录音无法编码为 M4A" }
        val staging = createStagingFile(targetM4a, ".m4a")
        try {
            RandomAccessFile(sourceWav, "r").use { wav ->
                validateWavFormat(wav, pcmFrameCount, options)
                encodePcm(wav, staging, pcmFrameCount, options)
            }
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
        val probe = decodePcm(m4aFile, expectedFormat, allowStereoDownmix = false)
        verifyArchiveFrameTolerance(expectedPcmFrameCount, probe.estimatedFrameCount, expectedFormat.sampleRate)
        probe
    }

    override suspend fun decodeM4aToWav(
        sourceM4a: File,
        targetWav: File,
        expectedFormat: RecordingAudioFormatSpec,
    ): Long = withContext(Dispatchers.IO) {
        validateExpectedFormat(expectedFormat)
        val staging = createStagingFile(targetWav, ".wav")
        try {
            val frameCount = RandomAccessFile(staging, "rw").use { wav ->
                wav.setLength(RecordingStore.WAV_HEADER_BYTES)
                wav.seek(RecordingStore.WAV_HEADER_BYTES)
                var writtenBytes = 0L
                var pcmBytes = ByteArray(0)
                val probe = decodePcm(sourceM4a, expectedFormat, allowStereoDownmix = true) { buffer, format ->
                    val frames = buffer.remaining() / format.bytesPerFrame
                    val size = frames * expectedFormat.bytesPerFrame
                    check(writtenBytes + size <= MAX_WAV_DATA_BYTES) { "解码后的 PCM 数据超出 WAV 容量" }
                    if (pcmBytes.size < size) pcmBytes = ByteArray(size)
                    if (format.channelCount == expectedFormat.channelCount) {
                        buffer.get(pcmBytes, 0, size)
                    } else {
                        // 使用 Int 求均值，避免两个 PCM16 样本相加时溢出。
                        repeat(frames) { frame ->
                            val sample = (buffer.short.toInt() + buffer.short.toInt()) / 2
                            pcmBytes[frame * 2] = sample.toByte()
                            pcmBytes[frame * 2 + 1] = (sample shr 8).toByte()
                        }
                    }
                    wav.write(pcmBytes, 0, size)
                    writtenBytes += size
                }
                check(writtenBytes / expectedFormat.bytesPerFrame == probe.estimatedFrameCount)
                writeWavHeader(wav, writtenBytes, expectedFormat)
                wav.fd.sync()
                probe.estimatedFrameCount
            }
            currentCoroutineContext().ensureActive()
            replaceFromStaging(staging, targetWav)
            frameCount
        } finally {
            staging.delete()
        }
    }

    private fun validateWavFormat(
        wav: RandomAccessFile,
        pcmFrameCount: Long,
        options: RecordingArchiveEncodeOptions,
    ) {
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

    private suspend fun encodePcm(
        wav: RandomAccessFile,
        staging: File,
        pcmFrameCount: Long,
        options: RecordingArchiveEncodeOptions,
    ) {
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC, options.sampleRate, options.channelCount,
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, options.targetBitrate)
            setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        var codecStarted = false
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            codecStarted = true
            val muxer = MediaMuxer(staging.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var muxerStarted = false
            try {
                val info = MediaCodec.BufferInfo()
                val pcm = ByteArray(32 * 1024)
                val bytesPerFrame = options.channelCount * 2
                var submittedFrames = 0L
                var inputEnded = false
                var outputEnded = false
                var track = -1
                wav.seek(RecordingStore.WAV_HEADER_BYTES)
                while (!outputEnded) {
                    currentCoroutineContext().ensureActive()
                    if (!inputEnded) {
                        val input = codec.dequeueInputBuffer(CODEC_WAIT_US)
                        if (input >= 0) {
                            val buffer = checkNotNull(codec.getInputBuffer(input))
                            buffer.clear()
                            val ptsUs = submittedFrames * 1_000_000L / options.sampleRate
                            if (submittedFrames == pcmFrameCount) {
                                codec.queueInputBuffer(input, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputEnded = true
                            } else {
                                val frames = minOf(
                                    pcmFrameCount - submittedFrames,
                                    (buffer.remaining() / bytesPerFrame).toLong(),
                                    (pcm.size / bytesPerFrame).toLong(),
                                ).toInt()
                                check(frames > 0) { "AAC 编码器输入缓冲区不足一帧" }
                                val size = frames * bytesPerFrame
                                wav.readFully(pcm, 0, size)
                                buffer.put(pcm, 0, size)
                                codec.queueInputBuffer(input, 0, size, ptsUs, 0)
                                submittedFrames += frames
                            }
                        }
                    }
                    when (val output = codec.dequeueOutputBuffer(info, CODEC_WAIT_US)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted) { "AAC 编码器重复更改输出格式" }
                            track = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        else -> if (output >= 0) {
                            try {
                                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                    check(muxerStarted) { "AAC 编码器尚未提供输出格式" }
                                    val buffer = checkNotNull(codec.getOutputBuffer(output))
                                    buffer.position(info.offset)
                                    buffer.limit(info.offset + info.size)
                                    muxer.writeSampleData(track, buffer, info)
                                }
                                outputEnded = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            } finally {
                                codec.releaseOutputBuffer(output, false)
                            }
                        }
                    }
                }
                check(inputEnded && muxerStarted) { "AAC 编码未正常完成" }
                check(wav.length() == RecordingStore.WAV_HEADER_BYTES + pcmFrameCount * bytesPerFrame) {
                    "录音 WAV 在归档期间发生长度变化"
                }
                // 封装完成后才能读取 MP4 索引并进行归档验证。
                muxerStarted = false
                muxer.stop()
            } finally {
                if (muxerStarted) runCatching { muxer.stop() }
                muxer.release()
            }
        } finally {
            if (codecStarted) runCatching { codec.stop() }
            codec.release()
        }
    }

    private suspend fun decodePcm(
        source: File,
        expectedFormat: RecordingAudioFormatSpec,
        allowStereoDownmix: Boolean,
        onPcm: ((ByteBuffer, RecordingAudioFormatSpec) -> Unit)? = null,
    ): RecordingArchiveProbeResult {
        require(source.isFile && source.length() > 0L) { "M4A 归档不存在或为空" }
        validateExpectedFormat(expectedFormat)
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(source.absolutePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("M4A 归档缺少音频轨道")
            val format = extractor.getTrackFormat(track)
            val mime = checkNotNull(format.getString(MediaFormat.KEY_MIME))
            check(mime.contains("mp4a", ignoreCase = true) || mime.contains("aac", ignoreCase = true)) {
                "M4A 归档的音频轨道不是 AAC"
            }
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            validateDecodedFormat(format, expectedFormat, allowStereoDownmix)
            extractor.selectTrack(track)
            val codec = MediaCodec.createDecoderByType(mime)
            var codecStarted = false
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                codecStarted = true
                val info = MediaCodec.BufferInfo()
                var inputEnded = false
                var outputEnded = false
                var lastInputPtsUs = 0L
                var decodedFrames = 0L
                var outputFormat: RecordingAudioFormatSpec? = null
                while (!outputEnded) {
                    currentCoroutineContext().ensureActive()
                    if (!inputEnded) {
                        val input = codec.dequeueInputBuffer(CODEC_WAIT_US)
                        if (input >= 0) {
                            val buffer = checkNotNull(codec.getInputBuffer(input))
                            buffer.clear()
                            val size = extractor.readSampleData(buffer, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(input, 0, 0, lastInputPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputEnded = true
                            } else {
                                check(size <= buffer.capacity()) { "AAC 音频帧超出解码器输入缓冲区" }
                                lastInputPtsUs = extractor.sampleTime
                                codec.queueInputBuffer(input, 0, size, lastInputPtsUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                    when (val output = codec.dequeueOutputBuffer(info, CODEC_WAIT_US)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            outputFormat = validateDecodedFormat(codec.outputFormat, expectedFormat, allowStereoDownmix)
                        }
                        else -> if (output >= 0) {
                            try {
                                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                    val pcmFormat = outputFormat ?: validateDecodedFormat(
                                        codec.getOutputFormat(output), expectedFormat, allowStereoDownmix,
                                    )
                                    outputFormat = pcmFormat
                                    check(info.size % pcmFormat.bytesPerFrame == 0) { "AAC 解码产生不完整的 PCM16 帧" }
                                    val buffer = checkNotNull(codec.getOutputBuffer(output)).order(ByteOrder.LITTLE_ENDIAN)
                                    buffer.position(info.offset)
                                    buffer.limit(info.offset + info.size)
                                    onPcm?.invoke(buffer, pcmFormat)
                                    decodedFrames += info.size / pcmFormat.bytesPerFrame
                                }
                                outputEnded = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            } finally {
                                codec.releaseOutputBuffer(output, false)
                            }
                        }
                    }
                }
                check(inputEnded && decodedFrames > 0L) { "M4A 归档未能完整解码出音频帧" }
                val pcmFormat = checkNotNull(outputFormat)
                return RecordingArchiveProbeResult(
                    decodedFrames * 1_000L / pcmFormat.sampleRate,
                    pcmFormat.sampleRate,
                    pcmFormat.channelCount,
                    decodedFrames,
                )
            } finally {
                if (codecStarted) runCatching { codec.stop() }
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }

    private fun validateExpectedFormat(format: RecordingAudioFormatSpec) {
        require(format.sampleRate > 0 && format.channelCount in 1..2 && format.bitsPerSample == 16) {
            "归档音频格式必须使用有效采样率的单声道或立体声 PCM16"
        }
    }

    private fun validateDecodedFormat(
        format: MediaFormat,
        expectedFormat: RecordingAudioFormatSpec,
        allowStereoDownmix: Boolean,
    ): RecordingAudioFormatSpec {
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        check(sampleRate > 0 && channelCount > 0) { "归档音频的采样率或声道数无效" }
        check(sampleRate == expectedFormat.sampleRate) { "归档音频采样率与预期不一致" }
        check(channelCount == expectedFormat.channelCount ||
            (allowStereoDownmix && channelCount == 2 && expectedFormat.channelCount == 1)
        ) { "归档音频声道数与预期不一致" }
        check(!format.containsKey(MediaFormat.KEY_PCM_ENCODING) ||
            format.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_16BIT
        ) { "AAC 解码器没有输出 PCM16" }
        return RecordingAudioFormatSpec(sampleRate = sampleRate, channelCount = channelCount)
    }

    private fun writeWavHeader(wav: RandomAccessFile, writtenBytes: Long, format: RecordingAudioFormatSpec) {
        updateRecordingWavHeader(wav, writtenBytes)
        // 现有录音写头函数使用固定的 16 kHz 单声道，按显式指定的输出格式修正相关字段。
        if (format.sampleRate != RecordingStore.SAMPLE_RATE || format.channelCount != 1) {
            val byteRate = format.sampleRate.toLong() * format.bytesPerFrame
            check(byteRate <= 0xffff_ffffL) { "WAV 字节率超出文件头容量" }
            val fields = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                .putShort(format.channelCount.toShort())
                .putInt(format.sampleRate)
                .putInt(byteRate.toInt())
                .putShort(format.bytesPerFrame.toShort())
            wav.seek(22L)
            wav.write(fields.array())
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

    private companion object {
        const val CODEC_WAIT_US = 10_000L
        const val MAX_WAV_DATA_BYTES = 0xffff_ffffL - 36L
    }
}
