package com.promenar.infinity.voice.mediaimport

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Android 原生零 FFmpeg 外部音视频离线解码器。
 *
 * - 普通 WAV 直接走纯 JVM [WavExternalAudioDecoder] 快速路径；
 * - MP3 / M4A / AAC / FLAC / MP4 / MOV（及压缩编码 WAV）使用系统 [MediaExtractor] 提取首条 `audio/` 轨道，
 *   通过 [MediaCodec] 固定有界缓冲区流式解码 PCM，再经 [Pcm16kResampler] 输出标准 16kHz Mono PCM16 WAV。
 */
class AndroidExternalAudioDecoder {
    suspend fun probe(file: File): ExternalAudioMetadata = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        validateImportSourceFile(file)

        if (ExternalAudioImportFormats.isWavFile(file)) {
            try {
                return@withContext WavExternalAudioDecoder.probe(file)
            } catch (e: ExternalAudioImportException) {
                if (e.error != ExternalAudioImportError.UNSUPPORTED_FORMAT) throw e
            }
        }

        val extractor = MediaExtractor()
        try {
            openExtractorDataSource(extractor, file)
            val selection = inspectExtractorTracks(extractor)
            val format = selection.audioFormat
            val sampleRate = format.intOrZero(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.intOrZero(MediaFormat.KEY_CHANNEL_COUNT)
            if (sampleRate <= 0 || channels <= 0) {
                throw ExternalAudioImportException(
                    ExternalAudioImportError.CORRUPT_MEDIA,
                    "音频轨道缺少有效的采样率或声道数信息：${file.name}",
                )
            }
            val durationMs = (selection.durationUs.coerceAtLeast(0L) + 500L) / 1_000L
            ExternalAudioMetadata(
                fileName = file.name,
                durationMs = durationMs,
                fileSizeBytes = file.length(),
                sampleRateHz = sampleRate,
                channelCount = channels,
                hasVideoTrack = selection.hasVideoTrack,
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit = {},
    ): ExternalAudioImportResult = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        validateImportSourceFile(source)
        if (source.canonicalFile == targetWav.canonicalFile) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "源媒体文件与目标 WAV 路径不能相同：${source.path}",
            )
        }

        if (ExternalAudioImportFormats.isWavFile(source)) {
            try {
                return@withContext WavExternalAudioDecoder.decodeTo16kMonoWav(source, targetWav, onProgress)
            } catch (e: ExternalAudioImportException) {
                if (e.error != ExternalAudioImportError.UNSUPPORTED_FORMAT) throw e
            }
        }

        decodeWithMediaCodec(source, targetWav, onProgress)
    }

    private suspend fun decodeWithMediaCodec(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit,
    ): ExternalAudioImportResult {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var codecStarted = false
        try {
            openExtractorDataSource(extractor, source)
            val selection = inspectExtractorTracks(extractor)
            val trackFormat = selection.audioFormat
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?.takeIf { it.isNotBlank() }
                ?: throw ExternalAudioImportException(
                    ExternalAudioImportError.CORRUPT_MEDIA,
                    "音频轨道缺少 MIME 类型描述：${source.name}",
                )

            val initialSampleRate = trackFormat.intOrZero(MediaFormat.KEY_SAMPLE_RATE)
            val initialChannels = trackFormat.intOrZero(MediaFormat.KEY_CHANNEL_COUNT)
            if (initialSampleRate <= 0 || initialChannels <= 0) {
                throw ExternalAudioImportException(
                    ExternalAudioImportError.CORRUPT_MEDIA,
                    "音频轨道采样率或声道数无效：${source.name}",
                )
            }

            trackFormat.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            extractor.selectTrack(selection.audioTrackIndex)

            val decoder = try {
                MediaCodec.createDecoderByType(mime)
            } catch (e: IllegalArgumentException) {
                throw ExternalAudioImportException(
                    ExternalAudioImportError.UNSUPPORTED_FORMAT,
                    "设备缺少对应音频解码器（$mime）",
                    e,
                )
            } catch (e: IOException) {
                throw ExternalAudioImportException(
                    ExternalAudioImportError.UNSUPPORTED_FORMAT,
                    "无法创建系统音频解码器（$mime）",
                    e,
                )
            }
            codec = decoder

            try {
                decoder.configure(trackFormat, null, null, 0)
                decoder.start()
                codecStarted = true
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                throw ExternalAudioImportException(
                    ExternalAudioImportError.CORRUPT_MEDIA,
                    "音频解码器配置失败（$mime）：${e.message ?: source.name}",
                    e,
                )
            }

            val totalMs = (selection.durationUs.coerceAtLeast(0L) + 500L) / 1_000L
            onProgress(ExternalAudioDecodeProgress.of(0L, totalMs))

            return Pcm16kWavFileStreamWriter.open(targetWav).use { wavWriter ->
                val bufferInfo = MediaCodec.BufferInfo()
                val transferBytes = ByteArray(TRANSFER_BUFFER_BYTES)
                val floatScratch = FloatArray(TRANSFER_BUFFER_BYTES / 2)
                val carryBytes = ByteArray(MAX_PCM_FRAME_BYTES)
                var carryLength = 0

                var activePcmSpec: DecodedPcmSpec? = null
                var resampler: Pcm16kResampler? = null

                var inputEnded = false
                var outputEnded = false
                var lastInputPtsUs = 0L
                var idleSpinAfterEos = 0

                while (!outputEnded) {
                    currentCoroutineContext().ensureActive()

                    if (!inputEnded) {
                        val inputIndex = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inputIndex >= 0) {
                            val inputBuffer = decoder.getInputBuffer(inputIndex)
                                ?: throw ExternalAudioImportException(
                                    ExternalAudioImportError.CORRUPT_MEDIA,
                                    "无法获取音频解码器输入缓冲区",
                                )
                            inputBuffer.clear()
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    lastInputPtsUs,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputEnded = true
                            } else {
                                val sampleTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                                lastInputPtsUs = sampleTimeUs
                                val sampleFlags = mapExtractorFlagsToCodecFlags(extractor.sampleFlags)
                                decoder.queueInputBuffer(inputIndex, 0, sampleSize, sampleTimeUs, sampleFlags)
                                extractor.advance()
                            }
                        }
                    }

                    when (val outputIndex = decoder.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)) {
                        MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (inputEnded) {
                                idleSpinAfterEos++
                                if (idleSpinAfterEos > MAX_IDLE_SPINS_AFTER_EOS) {
                                    throw ExternalAudioImportException(
                                        ExternalAudioImportError.CORRUPT_MEDIA,
                                        "音频解码器在流末尾超时未完成输出：${source.name}",
                                    )
                                }
                            }
                        }
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            idleSpinAfterEos = 0
                            val updatedSpec = parseOutputPcmSpec(decoder.outputFormat, initialSampleRate, initialChannels)
                            if (activePcmSpec != updatedSpec) {
                                resampler?.finish()
                                carryLength = 0
                                activePcmSpec = updatedSpec
                                resampler = Pcm16kResampler(
                                    sourceSampleRateHz = updatedSpec.sampleRateHz,
                                    sourceChannelCount = updatedSpec.channelCount,
                                    sink = wavWriter,
                                )
                            }
                        }
                        else -> if (outputIndex >= 0) {
                            idleSpinAfterEos = 0
                            try {
                                val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                                if (!isConfig && bufferInfo.size > 0) {
                                    val spec = activePcmSpec ?: parseOutputPcmSpec(
                                        decoder.getOutputFormat(outputIndex),
                                        initialSampleRate,
                                        initialChannels,
                                    ).also { firstSpec ->
                                        activePcmSpec = firstSpec
                                        resampler = Pcm16kResampler(
                                            sourceSampleRateHz = firstSpec.sampleRateHz,
                                            sourceChannelCount = firstSpec.channelCount,
                                            sink = wavWriter,
                                        )
                                    }
                                    val currentResampler = checkNotNull(resampler)
                                    val outputBuffer = decoder.getOutputBuffer(outputIndex)
                                        ?: throw ExternalAudioImportException(
                                            ExternalAudioImportError.CORRUPT_MEDIA,
                                            "无法获取音频解码器输出缓冲区",
                                        )
                                    outputBuffer.order(ByteOrder.LITTLE_ENDIAN)
                                    outputBuffer.position(bufferInfo.offset)
                                    outputBuffer.limit(bufferInfo.offset + bufferInfo.size)

                                    carryLength = drainDecodedPcmBuffer(
                                        buffer = outputBuffer,
                                        spec = spec,
                                        resampler = currentResampler,
                                        transferBytes = transferBytes,
                                        floatScratch = floatScratch,
                                        carryBytes = carryBytes,
                                        initialCarryLength = carryLength,
                                    )

                                    val ptsMs = (bufferInfo.presentationTimeUs.coerceAtLeast(0L)) / 1_000L
                                    val decodedMs = if (totalMs > 0L) {
                                        ptsMs.coerceAtMost(totalMs)
                                    } else {
                                        wavWriter.writtenPcmFrames * 1_000L / Pcm16kResampler.TARGET_SAMPLE_RATE_HZ
                                    }
                                    onProgress(ExternalAudioDecodeProgress.of(decodedMs, totalMs))
                                }
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    outputEnded = true
                                }
                            } finally {
                                decoder.releaseOutputBuffer(outputIndex, false)
                            }
                        }
                    }
                }

                currentCoroutineContext().ensureActive()
                resampler?.finish()
                val result = wavWriter.commit()
                val finalTotalMs = if (totalMs > 0L) maxOf(totalMs, result.durationMs) else result.durationMs
                onProgress(ExternalAudioDecodeProgress(finalTotalMs, finalTotalMs, 1.0f))
                result
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ie: ExternalAudioImportException) {
            throw ie
        } catch (e: MediaCodec.CodecException) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "音频流解码失败：${e.diagnosticInfo}",
                e,
            )
        } catch (ioe: IOException) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "解码外部媒体时发生 IO 错误：${ioe.message ?: source.name}",
                ioe,
            )
        } catch (t: Throwable) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "外部媒体文件损坏或无法解码：${t.message ?: source.name}",
                t,
            )
        } finally {
            codec?.let { instance ->
                if (codecStarted) {
                    runCatching { instance.stop() }
                }
                runCatching { instance.release() }
            }
            runCatching { extractor.release() }
        }
    }

    private fun openExtractorDataSource(extractor: MediaExtractor, file: File) {
        try {
            extractor.setDataSource(file.absolutePath)
        } catch (ioe: IOException) {
            val error = if (!file.exists() || !file.canRead()) {
                ExternalAudioImportError.IO_ERROR
            } else {
                ExternalAudioImportError.CORRUPT_MEDIA
            }
            throw ExternalAudioImportException(
                error,
                "无法解析媒体容器格式：${file.name}",
                ioe,
            )
        }
    }

    private data class TrackSelection(
        val audioTrackIndex: Int,
        val audioFormat: MediaFormat,
        val hasVideoTrack: Boolean,
        val durationUs: Long,
    )

    private fun inspectExtractorTracks(extractor: MediaExtractor): TrackSelection {
        val count = extractor.trackCount
        if (count <= 0) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "媒体容器中未发现任何可识别轨道",
            )
        }

        var firstAudioTrack = -1
        var firstAudioFormat: MediaFormat? = null
        var hasVideoTrack = false
        var fallbackDurationUs = 0L

        for (index in 0 until count) {
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val trackDurationUs = format.longOrZero(MediaFormat.KEY_DURATION)
            if (trackDurationUs > fallbackDurationUs) {
                fallbackDurationUs = trackDurationUs
            }
            if (mime.startsWith("video/", ignoreCase = true)) {
                hasVideoTrack = true
            } else if (firstAudioTrack < 0 && mime.startsWith("audio/", ignoreCase = true)) {
                firstAudioTrack = index
                firstAudioFormat = format
            }
        }

        if (firstAudioTrack < 0 || firstAudioFormat == null) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.NO_AUDIO_TRACK,
                "媒体文件不包含音频轨道",
            )
        }

        val audioDurationUs = firstAudioFormat.longOrZero(MediaFormat.KEY_DURATION)
            .takeIf { it > 0L }
            ?: fallbackDurationUs

        return TrackSelection(
            audioTrackIndex = firstAudioTrack,
            audioFormat = firstAudioFormat,
            hasVideoTrack = hasVideoTrack,
            durationUs = audioDurationUs,
        )
    }

    private data class DecodedPcmSpec(
        val sampleRateHz: Int,
        val channelCount: Int,
        val pcmEncoding: Int,
        val bytesPerSample: Int,
    ) {
        val bytesPerFrame: Int
            get() = channelCount * bytesPerSample
    }

    private fun parseOutputPcmSpec(
        outputFormat: MediaFormat,
        fallbackSampleRate: Int,
        fallbackChannels: Int,
    ): DecodedPcmSpec {
        val sampleRate = outputFormat.intOrZero(MediaFormat.KEY_SAMPLE_RATE)
            .takeIf { it > 0 }
            ?: fallbackSampleRate
        val channels = outputFormat.intOrZero(MediaFormat.KEY_CHANNEL_COUNT)
            .takeIf { it > 0 }
            ?: fallbackChannels
        if (sampleRate !in Pcm16kResampler.MIN_SOURCE_SAMPLE_RATE_HZ..Pcm16kResampler.MAX_SOURCE_SAMPLE_RATE_HZ) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "不支持的音频采样率：$sampleRate Hz",
            )
        }
        if (channels !in 1..Pcm16kResampler.MAX_SOURCE_CHANNELS) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "不支持的音频声道数：$channels",
            )
        }
        val encoding = if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            AudioFormat.ENCODING_PCM_16BIT
        }
        val bytesPerSample = when (encoding) {
            AudioFormat.ENCODING_PCM_8BIT -> 1
            AudioFormat.ENCODING_PCM_16BIT -> 2
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 4
            else -> throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "不支持的解码器 PCM 输出编码：$encoding",
            )
        }
        return DecodedPcmSpec(
            sampleRateHz = sampleRate,
            channelCount = channels,
            pcmEncoding = encoding,
            bytesPerSample = bytesPerSample,
        )
    }

    private fun drainDecodedPcmBuffer(
        buffer: ByteBuffer,
        spec: DecodedPcmSpec,
        resampler: Pcm16kResampler,
        transferBytes: ByteArray,
        floatScratch: FloatArray,
        carryBytes: ByteArray,
        initialCarryLength: Int,
    ): Int {
        val frameBytes = spec.bytesPerFrame
        var carryLen = initialCarryLength

        while (buffer.hasRemaining()) {
            if (carryLen > 0) {
                val need = frameBytes - carryLen
                if (buffer.remaining() < need) {
                    val rem = buffer.remaining()
                    buffer.get(carryBytes, carryLen, rem)
                    return carryLen + rem
                }
                buffer.get(carryBytes, carryLen, need)
                feedAlignedPcmBytes(carryBytes, frameBytes, spec, resampler, floatScratch)
                carryLen = 0
                continue
            }

            val maxChunkBytes = minOf(buffer.remaining(), transferBytes.size)
            val alignedBytes = maxChunkBytes - (maxChunkBytes % frameBytes)
            if (alignedBytes > 0) {
                buffer.get(transferBytes, 0, alignedBytes)
                feedAlignedPcmBytes(transferBytes, alignedBytes, spec, resampler, floatScratch)
            } else {
                val rem = buffer.remaining()
                buffer.get(carryBytes, 0, rem)
                carryLen = rem
            }
        }
        return carryLen
    }

    private fun feedAlignedPcmBytes(
        bytes: ByteArray,
        alignedByteCount: Int,
        spec: DecodedPcmSpec,
        resampler: Pcm16kResampler,
        floatScratch: FloatArray,
    ) {
        when (spec.pcmEncoding) {
            AudioFormat.ENCODING_PCM_16BIT -> {
                resampler.writeInterleavedPcm16LeBytes(bytes, 0, alignedByteCount)
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                val maxSamplesPerBatch = (floatScratch.size / spec.channelCount) * spec.channelCount
                var offset = 0
                while (offset < alignedByteCount) {
                    val count = minOf(alignedByteCount - offset, maxSamplesPerBatch)
                    for (i in 0 until count) {
                        val u8 = bytes[offset + i].toInt() and 0xFF
                        floatScratch[i] = ((u8 - 128) shl 8).toFloat()
                    }
                    resampler.writeInterleavedPcmScaledFloats(floatScratch, 0, count)
                    offset += count
                }
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val totalSamples = alignedByteCount / 3
                val maxSamplesPerBatch = (floatScratch.size / spec.channelCount) * spec.channelCount
                var sampleOffset = 0
                while (sampleOffset < totalSamples) {
                    val count = minOf(totalSamples - sampleOffset, maxSamplesPerBatch)
                    var byteCursor = sampleOffset * 3
                    for (i in 0 until count) {
                        val b0 = bytes[byteCursor].toInt() and 0xFF
                        val b1 = bytes[byteCursor + 1].toInt() and 0xFF
                        val b2 = bytes[byteCursor + 2].toInt()
                        val signed24 = (b2 shl 16) or (b1 shl 8) or b0
                        floatScratch[i] = signed24.toFloat() * (1.0f / 256.0f)
                        byteCursor += 3
                    }
                    resampler.writeInterleavedPcmScaledFloats(floatScratch, 0, count)
                    sampleOffset += count
                }
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val totalSamples = alignedByteCount / 4
                val maxSamplesPerBatch = (floatScratch.size / spec.channelCount) * spec.channelCount
                var sampleOffset = 0
                while (sampleOffset < totalSamples) {
                    val count = minOf(totalSamples - sampleOffset, maxSamplesPerBatch)
                    var byteCursor = sampleOffset * 4
                    for (i in 0 until count) {
                        val s32 = (bytes[byteCursor].toInt() and 0xFF) or
                            ((bytes[byteCursor + 1].toInt() and 0xFF) shl 8) or
                            ((bytes[byteCursor + 2].toInt() and 0xFF) shl 16) or
                            (bytes[byteCursor + 3].toInt() shl 24)
                        floatScratch[i] = s32.toFloat() * (1.0f / 65_536.0f)
                        byteCursor += 4
                    }
                    resampler.writeInterleavedPcmScaledFloats(floatScratch, 0, count)
                    sampleOffset += count
                }
            }
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val totalSamples = alignedByteCount / 4
                val maxSamplesPerBatch = (floatScratch.size / spec.channelCount) * spec.channelCount
                var sampleOffset = 0
                while (sampleOffset < totalSamples) {
                    val count = minOf(totalSamples - sampleOffset, maxSamplesPerBatch)
                    var byteCursor = sampleOffset * 4
                    for (i in 0 until count) {
                        val bits = (bytes[byteCursor].toInt() and 0xFF) or
                            ((bytes[byteCursor + 1].toInt() and 0xFF) shl 8) or
                            ((bytes[byteCursor + 2].toInt() and 0xFF) shl 16) or
                            (bytes[byteCursor + 3].toInt() shl 24)
                        val v = Float.fromBits(bits)
                        val clamped = if (v.isNaN()) 0.0f else v.coerceIn(-1.0f, 1.0f)
                        floatScratch[i] = if (clamped >= 0.0f) clamped * 32767.0f else clamped * 32768.0f
                        byteCursor += 4
                    }
                    resampler.writeInterleavedPcmScaledFloats(floatScratch, 0, count)
                    sampleOffset += count
                }
            }
        }
    }

    private fun mapExtractorFlagsToCodecFlags(sampleFlags: Int): Int {
        var flags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        return flags
    }

    private fun MediaFormat.intOrZero(key: String): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(0) else 0

    private fun MediaFormat.longOrZero(key: String): Long =
        if (containsKey(key)) runCatching { getLong(key) }.getOrDefault(0L) else 0L

    private companion object {
        const val CODEC_TIMEOUT_US: Long = 10_000L
        const val TRANSFER_BUFFER_BYTES: Int = 16 * 1024
        const val MAX_PCM_FRAME_BYTES: Int = Pcm16kResampler.MAX_SOURCE_CHANNELS * 4
        const val MAX_IDLE_SPINS_AFTER_EOS: Int = 1_000
    }
}

actual class ExternalAudioDecoder actual constructor() {
    private val delegate = AndroidExternalAudioDecoder()

    actual suspend fun probe(file: File): ExternalAudioMetadata =
        delegate.probe(file)

    actual suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit,
    ): ExternalAudioImportResult =
        delegate.decodeTo16kMonoWav(source, targetWav, onProgress)
}
