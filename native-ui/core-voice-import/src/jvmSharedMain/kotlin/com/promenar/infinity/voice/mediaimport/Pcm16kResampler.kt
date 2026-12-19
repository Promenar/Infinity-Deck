package com.promenar.infinity.voice.mediaimport

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** 接收流式生成的 16kHz 单声道 PCM16 帧块（缓冲区由发送方复用，消费方不得在回调外持有引用）。 */
fun interface Pcm16FrameSink {
    fun onFrames(pcm16Mono: ShortArray, frameCount: Int)
}

/**
 * 流式、固定有界内存的多声道降混 + 线性插值重采样器（目标固定为 16,000Hz 单声道 PCM16）。
 *
 * - 支持 8,000Hz–96,000Hz（兼容最高 192,000Hz 高解析音频）任意采样率向 16,000Hz 转换；
 * - 使用 64 位整数商余计算源采样位置（`outputFrameIndex * sourceRate / 16000`），长音频零浮点累积相位漂移；
 * - 跨块仅保留前一块末尾的 1 个单声道样本与固定容量工作数组，堆内存严格 O(1) 有界；
 * - 16,000Hz 单声道 PCM16 输入走逐样本透传快速路径。
 */
class Pcm16kResampler(
    val sourceSampleRateHz: Int,
    val sourceChannelCount: Int,
    private val sink: Pcm16FrameSink,
) {
    init {
        require(sourceSampleRateHz in MIN_SOURCE_SAMPLE_RATE_HZ..MAX_SOURCE_SAMPLE_RATE_HZ) {
            "不支持的源采样率：$sourceSampleRateHz Hz（支持范围 $MIN_SOURCE_SAMPLE_RATE_HZ..$MAX_SOURCE_SAMPLE_RATE_HZ Hz）"
        }
        require(sourceChannelCount in 1..MAX_SOURCE_CHANNELS) {
            "不支持的声道数：$sourceChannelCount（支持 1..$MAX_SOURCE_CHANNELS 声道）"
        }
    }

    private val sourceRateLong: Long = sourceSampleRateHz.toLong()
    private val monoChunkBuffer = FloatArray(WORK_CHUNK_FRAMES)
    private val outputChunkBuffer = ShortArray(WORK_CHUNK_FRAMES)
    private var outputChunkUsed: Int = 0

    private var receivedSourceFrames: Long = 0L
    private var prevBlockLastSample: Float = 0.0f
    private var emittedOutputFrames: Long = 0L
    private var finished: Boolean = false

    val totalInputFrames: Long
        get() = receivedSourceFrames

    val totalOutputFrames: Long
        get() = emittedOutputFrames

    /** 推入交错排列的 PCM16 样本（`shortCount` 必须为 [sourceChannelCount] 的整数倍）。 */
    fun writeInterleavedPcm16(samples: ShortArray, offsetShorts: Int = 0, shortCount: Int = samples.size - offsetShorts) {
        check(!finished) { "重采样流已结束，不能继续写入" }
        require(offsetShorts >= 0 && shortCount >= 0 && offsetShorts + shortCount <= samples.size) {
            "PCM16 数组区间越界：offset=$offsetShorts, count=$shortCount, size=${samples.size}"
        }
        require(shortCount % sourceChannelCount == 0) {
            "PCM16 样本数（$shortCount）不是声道数（$sourceChannelCount）的整数倍"
        }
        val totalFrames = shortCount / sourceChannelCount
        if (totalFrames == 0) return

        // 16kHz 单声道 PCM16 逐样本精确透传快速路径。
        if (sourceSampleRateHz == TARGET_SAMPLE_RATE_HZ && sourceChannelCount == 1) {
            receivedSourceFrames += totalFrames.toLong()
            prevBlockLastSample = samples[offsetShorts + shortCount - 1].toFloat()
            var cursor = offsetShorts
            var remaining = totalFrames
            while (remaining > 0) {
                val space = outputChunkBuffer.size - outputChunkUsed
                val toCopy = minOf(remaining, space)
                samples.copyInto(
                    destination = outputChunkBuffer,
                    destinationOffset = outputChunkUsed,
                    startIndex = cursor,
                    endIndex = cursor + toCopy,
                )
                outputChunkUsed += toCopy
                emittedOutputFrames += toCopy.toLong()
                cursor += toCopy
                remaining -= toCopy
                if (outputChunkUsed == outputChunkBuffer.size) {
                    flushOutputBuffer()
                }
            }
            return
        }

        var frameOffset = 0
        while (frameOffset < totalFrames) {
            val batchFrames = minOf(totalFrames - frameOffset, monoChunkBuffer.size)
            downmixPcm16ToMono(
                samples = samples,
                startShortIndex = offsetShorts + frameOffset * sourceChannelCount,
                frameCount = batchFrames,
            )
            processMonoChunk(batchFrames)
            frameOffset += batchFrames
        }
    }

    /** 推入小端交错排列的 PCM16 字节数组（`byteCount` 必须为 `sourceChannelCount * 2` 的整数倍）。 */
    fun writeInterleavedPcm16LeBytes(bytes: ByteArray, offsetBytes: Int = 0, byteCount: Int = bytes.size - offsetBytes) {
        check(!finished) { "重采样流已结束，不能继续写入" }
        require(offsetBytes >= 0 && byteCount >= 0 && offsetBytes + byteCount <= bytes.size) {
            "PCM16 字节区间越界：offset=$offsetBytes, count=$byteCount, size=${bytes.size}"
        }
        val bytesPerFrame = sourceChannelCount * 2
        require(byteCount % bytesPerFrame == 0) {
            "PCM16 字节数（$byteCount）不是源帧字节数（$bytesPerFrame）的整数倍"
        }
        val totalFrames = byteCount / bytesPerFrame
        if (totalFrames == 0) return

        // 16kHz 单声道 PCM16 逐样本精确透传快速路径。
        if (sourceSampleRateHz == TARGET_SAMPLE_RATE_HZ && sourceChannelCount == 1) {
            var byteCursor = offsetBytes
            repeat(totalFrames) {
                val low = bytes[byteCursor].toInt() and 0xFF
                val high = bytes[byteCursor + 1].toInt() shl 8
                val sample = (high or low).toShort()
                emitShortSample(sample)
                prevBlockLastSample = sample.toFloat()
                byteCursor += 2
            }
            receivedSourceFrames += totalFrames.toLong()
            return
        }

        var frameOffset = 0
        while (frameOffset < totalFrames) {
            val batchFrames = minOf(totalFrames - frameOffset, monoChunkBuffer.size)
            var byteCursor = offsetBytes + frameOffset * bytesPerFrame
            if (sourceChannelCount == 1) {
                for (i in 0 until batchFrames) {
                    val low = bytes[byteCursor].toInt() and 0xFF
                    val high = bytes[byteCursor + 1].toInt() shl 8
                    monoChunkBuffer[i] = (high or low).toShort().toFloat()
                    byteCursor += 2
                }
            } else if (sourceChannelCount == 2) {
                for (i in 0 until batchFrames) {
                    val left = ((bytes[byteCursor + 1].toInt() shl 8) or (bytes[byteCursor].toInt() and 0xFF)).toShort().toInt()
                    val right = ((bytes[byteCursor + 3].toInt() shl 8) or (bytes[byteCursor + 2].toInt() and 0xFF)).toShort().toInt()
                    monoChunkBuffer[i] = (left + right) * 0.5f
                    byteCursor += 4
                }
            } else {
                val invChannels = 1.0f / sourceChannelCount.toFloat()
                for (i in 0 until batchFrames) {
                    var sum = 0
                    repeat(sourceChannelCount) {
                        val s = ((bytes[byteCursor + 1].toInt() shl 8) or (bytes[byteCursor].toInt() and 0xFF)).toShort().toInt()
                        sum += s
                        byteCursor += 2
                    }
                    monoChunkBuffer[i] = sum.toFloat() * invChannels
                }
            }
            processMonoChunk(batchFrames)
            frameOffset += batchFrames
        }
    }

    /**
     * 推入交错排列的浮点样本，标尺为 PCM16 幅度范围 `[-32768.0f, 32767.0f]`。
     * 用于 PCM8 / PCM24 / PCM32 / IEEE Float32 解码后保持插值精度。
     */
    fun writeInterleavedPcmScaledFloats(
        samples: FloatArray,
        offsetFloats: Int = 0,
        floatCount: Int = samples.size - offsetFloats,
    ) {
        check(!finished) { "重采样流已结束，不能继续写入" }
        require(offsetFloats >= 0 && floatCount >= 0 && offsetFloats + floatCount <= samples.size) {
            "Float 数组区间越界：offset=$offsetFloats, count=$floatCount, size=${samples.size}"
        }
        require(floatCount % sourceChannelCount == 0) {
            "Float 样本数（$floatCount）不是声道数（$sourceChannelCount）的整数倍"
        }
        val totalFrames = floatCount / sourceChannelCount
        if (totalFrames == 0) return

        var frameOffset = 0
        while (frameOffset < totalFrames) {
            val batchFrames = minOf(totalFrames - frameOffset, monoChunkBuffer.size)
            var cursor = offsetFloats + frameOffset * sourceChannelCount
            if (sourceChannelCount == 1) {
                for (i in 0 until batchFrames) {
                    monoChunkBuffer[i] = sanitizeScaledSample(samples[cursor + i])
                }
            } else if (sourceChannelCount == 2) {
                for (i in 0 until batchFrames) {
                    val left = sanitizeScaledSample(samples[cursor])
                    val right = sanitizeScaledSample(samples[cursor + 1])
                    monoChunkBuffer[i] = (left + right) * 0.5f
                    cursor += 2
                }
            } else {
                val invChannels = 1.0f / sourceChannelCount.toFloat()
                for (i in 0 until batchFrames) {
                    var sum = 0.0f
                    repeat(sourceChannelCount) {
                        sum += sanitizeScaledSample(samples[cursor])
                        cursor++
                    }
                    monoChunkBuffer[i] = sum * invChannels
                }
            }
            processMonoChunk(batchFrames)
            frameOffset += batchFrames
        }
    }

    /** 完成流式重采样，刷出尾部边界帧并返回累计输出的 16kHz 单声道帧数。 */
    fun finish(): Long {
        if (finished) return emittedOutputFrames
        finished = true
        if (receivedSourceFrames > 0L) {
            while (true) {
                val scaled = emittedOutputFrames * sourceRateLong
                val srcIndex = scaled / TARGET_SAMPLE_RATE_LONG
                if (srcIndex >= receivedSourceFrames) break
                // 尾部剩余采样点的左样本与夹紧后的右边界样本均为最后一帧样本。
                emitFloatSample(prevBlockLastSample)
            }
        }
        flushOutputBuffer()
        return emittedOutputFrames
    }

    private fun downmixPcm16ToMono(samples: ShortArray, startShortIndex: Int, frameCount: Int) {
        var cursor = startShortIndex
        when (sourceChannelCount) {
            1 -> {
                for (i in 0 until frameCount) {
                    monoChunkBuffer[i] = samples[cursor + i].toFloat()
                }
            }
            2 -> {
                for (i in 0 until frameCount) {
                    val left = samples[cursor].toInt()
                    val right = samples[cursor + 1].toInt()
                    monoChunkBuffer[i] = (left + right) * 0.5f
                    cursor += 2
                }
            }
            else -> {
                val invChannels = 1.0f / sourceChannelCount.toFloat()
                for (i in 0 until frameCount) {
                    var sum = 0
                    repeat(sourceChannelCount) {
                        sum += samples[cursor].toInt()
                        cursor++
                    }
                    monoChunkBuffer[i] = sum.toFloat() * invChannels
                }
            }
        }
    }

    private fun processMonoChunk(frameCount: Int) {
        if (frameCount <= 0) return
        if (sourceSampleRateHz == TARGET_SAMPLE_RATE_HZ) {
            for (i in 0 until frameCount) {
                emitFloatSample(monoChunkBuffer[i])
            }
            prevBlockLastSample = monoChunkBuffer[frameCount - 1]
            receivedSourceFrames += frameCount.toLong()
            return
        }

        val blockStart = receivedSourceFrames
        val blockEnd = blockStart + frameCount.toLong()

        while (true) {
            val scaled = emittedOutputFrames * sourceRateLong
            val srcIndex = scaled / TARGET_SAMPLE_RATE_LONG
            val rem = scaled % TARGET_SAMPLE_RATE_LONG
            val neededMaxIndex = if (rem == 0L) srcIndex else srcIndex + 1L
            if (neededMaxIndex >= blockEnd) break

            val s0 = if (srcIndex < blockStart) {
                prevBlockLastSample
            } else {
                monoChunkBuffer[(srcIndex - blockStart).toInt()]
            }
            val interpolated = if (rem == 0L) {
                s0
            } else {
                val s1 = monoChunkBuffer[(srcIndex + 1L - blockStart).toInt()]
                val frac = rem.toFloat() * INV_TARGET_SAMPLE_RATE_FLOAT
                s0 + (s1 - s0) * frac
            }
            emitFloatSample(interpolated)
        }

        prevBlockLastSample = monoChunkBuffer[frameCount - 1]
        receivedSourceFrames = blockEnd
    }

    private fun sanitizeScaledSample(value: Float): Float {
        if (value.isNaN()) return 0.0f
        return value.coerceIn(MIN_PCM16_FLOAT, MAX_PCM16_FLOAT)
    }

    private fun emitFloatSample(sample: Float) {
        val quantized = sample.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        emitShortSample(quantized)
    }

    private fun emitShortSample(sample: Short) {
        outputChunkBuffer[outputChunkUsed++] = sample
        emittedOutputFrames++
        if (outputChunkUsed == outputChunkBuffer.size) {
            flushOutputBuffer()
        }
    }

    private fun flushOutputBuffer() {
        val count = outputChunkUsed
        if (count > 0) {
            outputChunkUsed = 0
            sink.onFrames(outputChunkBuffer, count)
        }
    }

    companion object {
        const val TARGET_SAMPLE_RATE_HZ: Int = ExternalAudioImportFormats.TARGET_SAMPLE_RATE_HZ
        const val MIN_SOURCE_SAMPLE_RATE_HZ: Int = 8_000
        const val MAX_SOURCE_SAMPLE_RATE_HZ: Int = 192_000
        const val MAX_SOURCE_CHANNELS: Int = 8
        const val MAX_WAV_DATA_BYTES: Long = 0xFFFF_FFFFL - 36L

        private const val TARGET_SAMPLE_RATE_LONG: Long = 16_000L
        private const val INV_TARGET_SAMPLE_RATE_FLOAT: Float = 1.0f / 16_000.0f
        private const val WORK_CHUNK_FRAMES: Int = 4096
        private const val MIN_PCM16_FLOAT: Float = -32768.0f
        private const val MAX_PCM16_FLOAT: Float = 32767.0f

        /** 计算给定源帧数重采样到 16,000Hz 后的精确理论输出帧数。 */
        fun expectedOutputFrames(sourceFrames: Long, sourceSampleRateHz: Int): Long {
            require(sourceFrames >= 0L) { "sourceFrames 不能为负数：$sourceFrames" }
            require(sourceSampleRateHz in MIN_SOURCE_SAMPLE_RATE_HZ..MAX_SOURCE_SAMPLE_RATE_HZ) {
                "不支持的源采样率：$sourceSampleRateHz"
            }
            if (sourceFrames == 0L) return 0L
            val numerator = sourceFrames * TARGET_SAMPLE_RATE_LONG
            return (numerator + sourceSampleRateHz - 1L) / sourceSampleRateHz
        }

        /**
         * 将 16kHz 单声道 PCM16 标准 44 字节 RIFF WAVE 头写入 [file] 起始位置。
         * 与录音主线 `RecordingWav.kt` 头部字节布局保持完全一致。
         */
        fun write16kMonoPcm16WavHeader(file: RandomAccessFile, pcmDataBytes: Long) {
            require(pcmDataBytes in 0L..MAX_WAV_DATA_BYTES && pcmDataBytes % 2L == 0L) {
                "无效的 16kHz Mono PCM16 WAV 数据字节数：$pcmDataBytes"
            }
            val header = ByteBuffer.allocate(ExternalAudioImportFormats.WAV_HEADER_BYTES)
                .order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".encodeToByteArray())
            header.putInt((pcmDataBytes + 36L).toInt())
            header.put("WAVEfmt ".encodeToByteArray())
            header.putInt(16)
            header.putShort(1) // PCM
            header.putShort(1) // Mono
            header.putInt(TARGET_SAMPLE_RATE_HZ)
            header.putInt(TARGET_SAMPLE_RATE_HZ * ExternalAudioImportFormats.TARGET_BYTES_PER_FRAME)
            header.putShort(ExternalAudioImportFormats.TARGET_BYTES_PER_FRAME.toShort())
            header.putShort(ExternalAudioImportFormats.TARGET_BITS_PER_SAMPLE.toShort())
            header.put("data".encodeToByteArray())
            header.putInt(pcmDataBytes.toInt())
            file.seek(0L)
            file.write(header.array())
            file.seek(ExternalAudioImportFormats.WAV_HEADER_BYTES + pcmDataBytes)
        }
    }
}

/**
 * 固定有界内存的 16kHz Mono PCM16 WAV 流式文件写入器。
 *
 * 先写入同目录隐藏暂存文件，流结束且未取消时回填 44 字节 WAV 头、执行 `fsync` 并原子替换目标文件；
 * 出现任何异常或协程取消时在 `close` / `finally` 中自动删除暂存文件，绝不向目标路径留下半截残留文件。
 */
internal class Pcm16kWavFileStreamWriter private constructor(
    private val targetWav: File,
    private val stagingPath: Path,
    private val raf: RandomAccessFile,
) : Pcm16FrameSink, AutoCloseable {
    private val writeByteBuffer = ByteArray(8192)
    private var writtenDataBytes: Long = 0L
    private var committed: Boolean = false
    private var closed: Boolean = false

    val writtenPcmFrames: Long
        get() = writtenDataBytes / ExternalAudioImportFormats.TARGET_BYTES_PER_FRAME

    override fun onFrames(pcm16Mono: ShortArray, frameCount: Int) {
        if (frameCount <= 0) return
        check(!closed) { "WAV 流写入器已关闭" }
        val addedBytes = frameCount.toLong() * 2L
        if (writtenDataBytes + addedBytes > Pcm16kResampler.MAX_WAV_DATA_BYTES) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "解码后的 PCM 数据超出标准 WAV 容量上限",
            )
        }
        var cursor = 0
        while (cursor < frameCount) {
            val batchFrames = minOf(frameCount - cursor, writeByteBuffer.size / 2)
            var byteIndex = 0
            for (i in 0 until batchFrames) {
                val sample = pcm16Mono[cursor + i].toInt()
                writeByteBuffer[byteIndex++] = sample.toByte()
                writeByteBuffer[byteIndex++] = (sample shr 8).toByte()
            }
            raf.write(writeByteBuffer, 0, batchFrames * 2)
            writtenDataBytes += batchFrames.toLong() * 2L
            cursor += batchFrames
        }
    }

    suspend fun commit(): ExternalAudioImportResult {
        check(!closed && !committed) { "WAV 流写入器不能重复提交" }
        currentCoroutineContext().ensureActive()
        val frames = writtenPcmFrames
        if (frames <= 0L) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "媒体音频轨道未解码出任何有效 PCM 音频帧",
            )
        }
        Pcm16kResampler.write16kMonoPcm16WavHeader(raf, writtenDataBytes)
        raf.setLength(ExternalAudioImportFormats.WAV_HEADER_BYTES + writtenDataBytes)
        raf.fd.sync()
        raf.close()
        closed = true

        currentCoroutineContext().ensureActive()
        replaceStagingAtomically(stagingPath, targetWav.toPath())
        committed = true
        val durationMs = frames * 1_000L / Pcm16kResampler.TARGET_SAMPLE_RATE_HZ
        return ExternalAudioImportResult(
            outputWavFile = targetWav,
            durationMs = durationMs,
            pcmFrames = frames,
        )
    }

    override fun close() {
        try {
            if (!closed) {
                closed = true
                runCatching { raf.close() }
            }
        } finally {
            if (!committed) {
                runCatching { Files.deleteIfExists(stagingPath) }
            }
        }
    }

    companion object {
        fun open(targetWav: File): Pcm16kWavFileStreamWriter {
            val stagingPath = createImportStagingWavPath(targetWav)
            var openedRaf: RandomAccessFile? = null
            try {
                val raf = RandomAccessFile(stagingPath.toFile(), "rw").also { openedRaf = it }
                raf.setLength(0L)
                Pcm16kResampler.write16kMonoPcm16WavHeader(raf, 0L)
                return Pcm16kWavFileStreamWriter(targetWav, stagingPath, raf)
            } catch (t: Throwable) {
                runCatching { openedRaf?.close() }
                runCatching { Files.deleteIfExists(stagingPath) }
                throw when (t) {
                    is ExternalAudioImportException, is CancellationException -> t
                    is IOException -> ExternalAudioImportException(
                        ExternalAudioImportError.IO_ERROR,
                        "无法创建目标 WAV 暂存文件：${t.message ?: targetWav.name}",
                        t,
                    )
                    else -> t
                }
            }
        }
    }
}

internal fun createImportStagingWavPath(targetWav: File): Path {
    val parent = targetWav.absoluteFile.parentFile
        ?: throw ExternalAudioImportException(
            ExternalAudioImportError.IO_ERROR,
            "目标 WAV 路径缺少有效的父目录：${targetWav.path}",
        )
    return try {
        val dir = Files.createDirectories(parent.toPath())
        Files.createTempFile(dir, ".voice-import-", ".wav.tmp")
    } catch (ioe: IOException) {
        throw ExternalAudioImportException(
            ExternalAudioImportError.IO_ERROR,
            "无法在目标目录创建暂存 WAV 文件：${ioe.message ?: parent.path}",
            ioe,
        )
    }
}

internal fun replaceStagingAtomically(stagingPath: Path, targetPath: Path) {
    try {
        try {
            Files.move(stagingPath, targetPath, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(stagingPath, targetPath, REPLACE_EXISTING)
        }
    } catch (ioe: IOException) {
        throw ExternalAudioImportException(
            ExternalAudioImportError.IO_ERROR,
            "无法写入最终目标 WAV 文件：${ioe.message ?: targetPath.fileName}",
            ioe,
        )
    }
}
