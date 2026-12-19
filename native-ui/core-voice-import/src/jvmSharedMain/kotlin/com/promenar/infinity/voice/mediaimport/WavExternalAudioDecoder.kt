package com.promenar.infinity.voice.mediaimport

import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * 纯 JVM 零原生依赖流式 WAV 解码器。
 *
 * 支持标准 RIFF WAVE（含带 `JUNK`/`LIST`/`fact`/`bext` 扩展块与 `WAVE_FORMAT_EXTENSIBLE` 头）：
 * - PCM 8-bit（unsigned）
 * - PCM 16-bit（signed little-endian）
 * - PCM 24-bit（signed packed little-endian）
 * - PCM 32-bit（signed little-endian）
 * - IEEE Float 32-bit（little-endian）
 *
 * 全程固定有界块内存读取，经 [Pcm16kResampler] 流式输出为标准 16kHz Mono PCM16 WAV。
 */
object WavExternalAudioDecoder {
    private const val WAVE_FORMAT_PCM: Int = 0x0001
    private const val WAVE_FORMAT_IEEE_FLOAT: Int = 0x0003
    private const val WAVE_FORMAT_EXTENSIBLE: Int = 0xFFFE
    private const val READ_CHUNK_FRAMES: Int = 4096

    // KSDATAFORMAT_SUBTYPE_PCM / IEEE_FLOAT 的尾部 14 字节标准 GUID 后缀：00 00 10 00 80 00 00 AA 00 38 9B 71
    private val extensibleGuidTail = byteArrayOf(
        0x00, 0x00, 0x10, 0x00,
        0x80.toByte(), 0x00, 0x00, 0xAA.toByte(),
        0x00, 0x38, 0x9B.toByte(), 0x71,
    )

    internal enum class WavSampleEncoding {
        PCM_U8,
        PCM_S16_LE,
        PCM_S24_LE,
        PCM_S32_LE,
        IEEE_FLOAT32_LE,
    }

    internal data class ParsedWavHeader(
        val sampleRateHz: Int,
        val channelCount: Int,
        val bitsPerSample: Int,
        val bytesPerFrame: Int,
        val encoding: WavSampleEncoding,
        val dataOffsetBytes: Long,
        val dataByteLength: Long,
        val totalFrames: Long,
    ) {
        val durationMs: Long
            get() = totalFrames * 1_000L / sampleRateHz.toLong()
    }

    /** 快速嗅探文件前 12 字节是否具备 RIFF/WAVE 魔数。 */
    fun hasRiffWaveSignature(file: File): Boolean {
        if (!file.isFile || file.length() < 12L) return false
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val prefix = ByteArray(12)
                raf.readFully(prefix)
                isAsciiTag(prefix, 0, "RIFF") && isAsciiTag(prefix, 8, "WAVE")
            }
        }.getOrDefault(false)
    }

    /** 探测 WAV 文件元数据而不加载音频主体到内存。 */
    suspend fun probe(file: File): ExternalAudioMetadata = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        validateWavSourceFile(file)
        val parsed = openAndParseHeader(file)
        ExternalAudioMetadata(
            fileName = file.name,
            durationMs = parsed.durationMs,
            fileSizeBytes = file.length(),
            sampleRateHz = parsed.sampleRateHz,
            channelCount = parsed.channelCount,
            hasVideoTrack = false,
        )
    }

    /** 流式解码 WAV 并重采样写入目标 16kHz Mono PCM16 WAV。 */
    suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit = {},
    ): ExternalAudioImportResult = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        validateWavSourceFile(source)
        if (source.canonicalFile == targetWav.canonicalFile) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "源 WAV 文件与目标输出路径不能相同：${source.path}",
            )
        }

        val header = openAndParseHeader(source)
        val totalMs = header.durationMs

        try {
            RandomAccessFile(source, "r").use { input ->
                Pcm16kWavFileStreamWriter.open(targetWav).use { writer ->
                    val resampler = Pcm16kResampler(
                        sourceSampleRateHz = header.sampleRateHz,
                        sourceChannelCount = header.channelCount,
                        sink = writer,
                    )
                    input.seek(header.dataOffsetBytes)

                    val rawBytes = ByteArray(READ_CHUNK_FRAMES * header.bytesPerFrame)
                    val floatSamples = if (header.encoding == WavSampleEncoding.PCM_S16_LE) {
                        FloatArray(0)
                    } else {
                        FloatArray(READ_CHUNK_FRAMES * header.channelCount)
                    }

                    onProgress(ExternalAudioDecodeProgress.of(0L, totalMs))

                    var remainingFrames = header.totalFrames
                    var decodedSourceFrames = 0L

                    while (remainingFrames > 0L) {
                        currentCoroutineContext().ensureActive()
                        val chunkFrames = minOf(remainingFrames, READ_CHUNK_FRAMES.toLong()).toInt()
                        val chunkBytes = chunkFrames * header.bytesPerFrame
                        input.readFully(rawBytes, 0, chunkBytes)

                        when (header.encoding) {
                            WavSampleEncoding.PCM_S16_LE -> {
                                resampler.writeInterleavedPcm16LeBytes(rawBytes, 0, chunkBytes)
                            }
                            WavSampleEncoding.PCM_U8 -> {
                                val sampleCount = chunkFrames * header.channelCount
                                for (i in 0 until sampleCount) {
                                    val unsigned = rawBytes[i].toInt() and 0xFF
                                    floatSamples[i] = ((unsigned - 128) shl 8).toFloat()
                                }
                                resampler.writeInterleavedPcmScaledFloats(floatSamples, 0, sampleCount)
                            }
                            WavSampleEncoding.PCM_S24_LE -> {
                                val sampleCount = chunkFrames * header.channelCount
                                var byteIndex = 0
                                for (i in 0 until sampleCount) {
                                    val b0 = rawBytes[byteIndex].toInt() and 0xFF
                                    val b1 = rawBytes[byteIndex + 1].toInt() and 0xFF
                                    val b2 = rawBytes[byteIndex + 2].toInt()
                                    val signed24 = (b2 shl 16) or (b1 shl 8) or b0
                                    floatSamples[i] = signed24.toFloat() * (1.0f / 256.0f)
                                    byteIndex += 3
                                }
                                resampler.writeInterleavedPcmScaledFloats(floatSamples, 0, sampleCount)
                            }
                            WavSampleEncoding.PCM_S32_LE -> {
                                val sampleCount = chunkFrames * header.channelCount
                                var byteIndex = 0
                                for (i in 0 until sampleCount) {
                                    val bits = (rawBytes[byteIndex].toInt() and 0xFF) or
                                        ((rawBytes[byteIndex + 1].toInt() and 0xFF) shl 8) or
                                        ((rawBytes[byteIndex + 2].toInt() and 0xFF) shl 16) or
                                        (rawBytes[byteIndex + 3].toInt() shl 24)
                                    floatSamples[i] = bits.toFloat() * (1.0f / 65_536.0f)
                                    byteIndex += 4
                                }
                                resampler.writeInterleavedPcmScaledFloats(floatSamples, 0, sampleCount)
                            }
                            WavSampleEncoding.IEEE_FLOAT32_LE -> {
                                val sampleCount = chunkFrames * header.channelCount
                                var byteIndex = 0
                                for (i in 0 until sampleCount) {
                                    val bits = (rawBytes[byteIndex].toInt() and 0xFF) or
                                        ((rawBytes[byteIndex + 1].toInt() and 0xFF) shl 8) or
                                        ((rawBytes[byteIndex + 2].toInt() and 0xFF) shl 16) or
                                        (rawBytes[byteIndex + 3].toInt() shl 24)
                                    val value = Float.fromBits(bits)
                                    val clamped = if (value.isNaN()) 0.0f else value.coerceIn(-1.0f, 1.0f)
                                    floatSamples[i] = if (clamped >= 0.0f) clamped * 32767.0f else clamped * 32768.0f
                                    byteIndex += 4
                                }
                                resampler.writeInterleavedPcmScaledFloats(floatSamples, 0, sampleCount)
                            }
                        }

                        remainingFrames -= chunkFrames.toLong()
                        decodedSourceFrames += chunkFrames.toLong()
                        val decodedMs = decodedSourceFrames * 1_000L / header.sampleRateHz.toLong()
                        onProgress(ExternalAudioDecodeProgress.of(decodedMs, totalMs))
                    }

                    currentCoroutineContext().ensureActive()
                    resampler.finish()
                    val result = writer.commit()
                    onProgress(ExternalAudioDecodeProgress(totalMs, totalMs, 1.0f))
                    result
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ie: ExternalAudioImportException) {
            throw ie
        } catch (eof: EOFException) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "WAV 音频数据被意外截断：${source.name}",
                eof,
            )
        } catch (ioe: IOException) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "读取或写入 WAV 文件时发生 IO 错误：${ioe.message ?: source.name}",
                ioe,
            )
        }
    }

    private fun validateWavSourceFile(file: File) {
        validateImportSourceFile(file)
        if (file.length() < ExternalAudioImportFormats.WAV_HEADER_BYTES) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "WAV 文件长度不足 44 字节标准头：${file.name}",
            )
        }
    }

    internal fun openAndParseHeader(file: File): ParsedWavHeader {
        try {
            RandomAccessFile(file, "r").use { raf ->
                val fileLength = raf.length()
                if (fileLength < ExternalAudioImportFormats.WAV_HEADER_BYTES) {
                    throw corruptWav("WAV 文件头不完整（${fileLength}B）")
                }

                val preamble = ByteArray(12)
                raf.readFully(preamble)
                if (!isAsciiTag(preamble, 0, "RIFF") || !isAsciiTag(preamble, 8, "WAVE")) {
                    throw corruptWav("缺少有效的 RIFF/WAVE 魔数标识")
                }

                val chunkHeader = ByteArray(8)
                val chunkHeaderBuf = ByteBuffer.wrap(chunkHeader).order(ByteOrder.LITTLE_ENDIAN)

                var fmtParsed: FmtInfo? = null
                var cursor = 12L

                while (cursor + 8L <= fileLength) {
                    raf.seek(cursor)
                    raf.readFully(chunkHeader)
                    val chunkSize = Integer.toUnsignedLong(chunkHeaderBuf.getInt(4))
                    val payloadStart = cursor + 8L

                    when {
                        isAsciiTag(chunkHeader, 0, "fmt ") -> {
                            if (chunkSize < 16L || payloadStart + chunkSize > fileLength) {
                                throw corruptWav("WAV fmt 块损坏或长度非法（size=$chunkSize）")
                            }
                            val fmtBytes = ByteArray(chunkSize.coerceAtMost(64L).toInt())
                            raf.readFully(fmtBytes)
                            fmtParsed = parseFmtChunk(fmtBytes, chunkSize)
                        }
                        isAsciiTag(chunkHeader, 0, "data") -> {
                            val fmt = fmtParsed ?: throw corruptWav("WAV data 块出现在 fmt 块之前")
                            val availableBytes = fileLength - payloadStart
                            if (chunkSize == 0L || availableBytes < fmt.bytesPerFrame.toLong()) {
                                throw corruptWav("WAV data 块不包含任何完整音频帧")
                            }
                            // 标准 RIFF WAV 声明的 data 长度超出文件剩余字节说明文件被截断损坏。
                            if (chunkSize != 0xFFFF_FFFFL && chunkSize > availableBytes) {
                                throw corruptWav("WAV data 块声明长度（$chunkSize）超出文件实际可用字节（$availableBytes）")
                            }
                            val effectiveBytes = if (chunkSize == 0xFFFF_FFFFL) availableBytes else chunkSize
                            val alignedBytes = effectiveBytes - (effectiveBytes % fmt.bytesPerFrame.toLong())
                            val totalFrames = alignedBytes / fmt.bytesPerFrame.toLong()
                            if (totalFrames <= 0L) {
                                throw corruptWav("WAV data 块无有效音频帧")
                            }
                            return ParsedWavHeader(
                                sampleRateHz = fmt.sampleRateHz,
                                channelCount = fmt.channelCount,
                                bitsPerSample = fmt.bitsPerSample,
                                bytesPerFrame = fmt.bytesPerFrame,
                                encoding = fmt.encoding,
                                dataOffsetBytes = payloadStart,
                                dataByteLength = alignedBytes,
                                totalFrames = totalFrames,
                            )
                        }
                    }

                    val paddedChunkSize = chunkSize + (chunkSize and 1L)
                    if (paddedChunkSize < 0L || payloadStart + paddedChunkSize < payloadStart) {
                        throw corruptWav("WAV 子块大小溢出")
                    }
                    cursor = payloadStart + paddedChunkSize
                }

                if (fmtParsed == null) {
                    throw corruptWav("WAV 文件缺少 fmt 格式描述块")
                }
                throw corruptWav("WAV 文件缺少 data 音频数据块")
            }
        } catch (ie: ExternalAudioImportException) {
            throw ie
        } catch (eof: EOFException) {
            throw corruptWav("读取 WAV 文件头时意外到达文件末尾", eof)
        } catch (ioe: IOException) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "读取 WAV 文件头失败：${ioe.message ?: file.name}",
                ioe,
            )
        }
    }

    private data class FmtInfo(
        val sampleRateHz: Int,
        val channelCount: Int,
        val bitsPerSample: Int,
        val bytesPerFrame: Int,
        val encoding: WavSampleEncoding,
    )

    private fun parseFmtChunk(fmtBytes: ByteArray, declaredChunkSize: Long): FmtInfo {
        val buf = ByteBuffer.wrap(fmtBytes).order(ByteOrder.LITTLE_ENDIAN)
        val rawFormatTag = buf.getShort(0).toInt() and 0xFFFF
        val channels = buf.getShort(2).toInt() and 0xFFFF
        val sampleRate = buf.getInt(4)
        val blockAlign = buf.getShort(12).toInt() and 0xFFFF
        val bitsPerSample = buf.getShort(14).toInt() and 0xFFFF

        if (channels !in 1..Pcm16kResampler.MAX_SOURCE_CHANNELS) {
            throw corruptWav("WAV 声道数非法：$channels")
        }
        if (sampleRate !in Pcm16kResampler.MIN_SOURCE_SAMPLE_RATE_HZ..Pcm16kResampler.MAX_SOURCE_SAMPLE_RATE_HZ) {
            throw corruptWav("WAV 采样率非法或超出支持范围：$sampleRate Hz")
        }

        val effectiveFormatTag = if (rawFormatTag == WAVE_FORMAT_EXTENSIBLE) {
            if (declaredChunkSize < 40L || fmtBytes.size < 40) {
                throw corruptWav("WAVE_FORMAT_EXTENSIBLE 头长度不足 40 字节")
            }
            val cbSize = buf.getShort(16).toInt() and 0xFFFF
            if (cbSize < 22) {
                throw corruptWav("WAVE_FORMAT_EXTENSIBLE 扩展区长度非法：$cbSize")
            }
            for (i in extensibleGuidTail.indices) {
                if (fmtBytes[28 + i] != extensibleGuidTail[i]) {
                    throw ExternalAudioImportException(
                        ExternalAudioImportError.UNSUPPORTED_FORMAT,
                        "不支持的 WAVE_FORMAT_EXTENSIBLE 子格式 GUID",
                    )
                }
            }
            buf.getShort(24).toInt() and 0xFFFF
        } else {
            rawFormatTag
        }

        val encoding = when (effectiveFormatTag) {
            WAVE_FORMAT_PCM -> {
                if (bitsPerSample <= 0 || bitsPerSample % 8 != 0) {
                    throw corruptWav("PCM WAV 位深非法：$bitsPerSample bits")
                }
                when (bitsPerSample) {
                    8 -> WavSampleEncoding.PCM_U8
                    16 -> WavSampleEncoding.PCM_S16_LE
                    24 -> WavSampleEncoding.PCM_S24_LE
                    32 -> WavSampleEncoding.PCM_S32_LE
                    else -> throw ExternalAudioImportException(
                        ExternalAudioImportError.UNSUPPORTED_FORMAT,
                        "不支持的 PCM WAV 位深：${bitsPerSample}-bit",
                    )
                }
            }
            WAVE_FORMAT_IEEE_FLOAT -> {
                if (bitsPerSample <= 0 || bitsPerSample % 8 != 0) {
                    throw corruptWav("IEEE Float WAV 位深非法：$bitsPerSample bits")
                }
                when (bitsPerSample) {
                    32 -> WavSampleEncoding.IEEE_FLOAT32_LE
                    else -> throw ExternalAudioImportException(
                        ExternalAudioImportError.UNSUPPORTED_FORMAT,
                        "不支持的 IEEE Float WAV 位深：${bitsPerSample}-bit（仅支持 32-bit Float）",
                    )
                }
            }
            else -> throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "不支持的压缩 WAV 音频编码格式（formatTag=0x${effectiveFormatTag.toString(16)}）",
            )
        }

        val expectedBytesPerFrame = channels * (bitsPerSample / 8)
        if (blockAlign != expectedBytesPerFrame) {
            throw corruptWav("WAV blockAlign（$blockAlign）与声道/位深（$expectedBytesPerFrame）不匹配")
        }

        return FmtInfo(
            sampleRateHz = sampleRate,
            channelCount = channels,
            bitsPerSample = bitsPerSample,
            bytesPerFrame = expectedBytesPerFrame,
            encoding = encoding,
        )
    }

    private fun isAsciiTag(bytes: ByteArray, offset: Int, tag: String): Boolean {
        if (offset + 4 > bytes.size || tag.length != 4) return false
        return bytes[offset] == tag[0].code.toByte() &&
            bytes[offset + 1] == tag[1].code.toByte() &&
            bytes[offset + 2] == tag[2].code.toByte() &&
            bytes[offset + 3] == tag[3].code.toByte()
    }

    private fun corruptWav(message: String, cause: Throwable? = null): ExternalAudioImportException =
        ExternalAudioImportException(ExternalAudioImportError.CORRUPT_MEDIA, message, cause)
}
