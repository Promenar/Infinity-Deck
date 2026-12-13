package com.promenar.infinity.ui.production

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.domain.media.MediaSource
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.UnsupportedAudioFileException
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val MAX_WAVEFORM_DURATION_US = 120_000_000L
private const val DECODE_TIMEOUT_NS = 10_000_000_000L
private const val AFCONVERT_TIMEOUT_MS = 8_000L
private const val AFCONVERT_PATH = "/usr/bin/afconvert"
private const val WINDOW_US = 20_000L
private const val MAX_STREAMING_WINDOWS = (MAX_WAVEFORM_DURATION_US / WINDOW_US).toInt()

@Composable
internal actual fun rememberVoiceWaveformDecoder(): suspend (MediaSource) -> List<Float>? = remember {
    val decoder: suspend (MediaSource) -> List<Float>? = { source ->
        decodeDesktopVoiceWaveform(source)
    }
    decoder
}

/**
 * 桌面端真实音频波形解码：
 * 1. 优先通过 `javax.sound.sampled.AudioSystem` 直接读取 WAV/AIFF/AU（支持 PCM16、PCM_FLOAT 32-bit 及自动转换的 PCM 编码）；
 * 2. 对 MP3/M4A/AAC/FLAC/CAF 等压缩或无损封装，在 macOS 上调用系统内置 `/usr/bin/afconvert` 转为 16kHz 单声道 PCM16 WAV 再真实采样；
 * 3. 最长采样 120 秒，全程响应协程取消并清理临时文件，解码失败返回 null（绝不返回伪造波形）。
 */
private suspend fun decodeDesktopVoiceWaveform(source: MediaSource): List<Float>? {
    val local = source as? MediaSource.LocalFile ?: return null
    val file = local.file
    if (!file.isFile || file.length() <= 0L) return null

    val direct = try {
        decodeAudioFileDirectly(file)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: UnsupportedAudioFileException) {
        null
    } catch (_: Exception) {
        null
    }
    if (direct != null) return direct

    return decodeViaMacAfconvert(file)
}

private suspend fun decodeAudioFileDirectly(file: File): List<Float>? {
    AudioSystem.getAudioInputStream(file).use { rawStream ->
        return decodeAudioStream(rawStream)
    }
}

private suspend fun decodeViaMacAfconvert(file: File): List<Float>? {
    val osName = System.getProperty("os.name").orEmpty()
    if (!osName.contains("Mac", ignoreCase = true)) return null
    val tool = File(AFCONVERT_PATH)
    if (!tool.isFile || !tool.canExecute()) return null

    val tempWav = Files.createTempFile("infinity-waveform-", ".wav").toFile()
    var process: Process? = null
    try {
        currentCoroutineContext().ensureActive()
        val builder = ProcessBuilder(
            tool.absolutePath,
            "-f", "WAVE",
            "-d", "LEI16@16000",
            "-c", "1",
            "--mix",
            file.absolutePath,
            "-o", tempWav.absolutePath,
        )
        builder.redirectOutput(ProcessBuilder.Redirect.DISCARD)
        builder.redirectError(ProcessBuilder.Redirect.DISCARD)
        val started = builder.start()
        process = started
        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(AFCONVERT_TIMEOUT_MS)
        while (true) {
            currentCoroutineContext().ensureActive()
            if (started.waitFor(50L, TimeUnit.MILLISECONDS)) break
            if (System.nanoTime() >= deadlineNs) {
                started.destroyForcibly()
                return null
            }
        }
        if (started.exitValue() != 0 || !tempWav.isFile || tempWav.length() <= 44L) return null
        return decodeAudioFileDirectly(tempWav)
    } catch (cancelled: CancellationException) {
        process?.destroyForcibly()
        throw cancelled
    } catch (_: Exception) {
        process?.destroyForcibly()
        return null
    } finally {
        runCatching { tempWav.delete() }
    }
}

private suspend fun decodeAudioStream(rawStream: AudioInputStream): List<Float>? {
    val base = rawStream.format
    val directSupported =
        (base.encoding == AudioFormat.Encoding.PCM_SIGNED && base.sampleSizeInBits == 16) ||
            (base.encoding == AudioFormat.Encoding.PCM_FLOAT && base.sampleSizeInBits == 32)
    if (directSupported) {
        return readPcmStream(rawStream, base, rawStream.frameLength)
    }
    val sampleRate = if (base.sampleRate > 0f) base.sampleRate else 16_000f
    val channels = base.channels.coerceAtLeast(1)
    val pcm16Format = AudioFormat(
        AudioFormat.Encoding.PCM_SIGNED,
        sampleRate,
        16,
        channels,
        channels * 2,
        sampleRate,
        false,
    )
    if (!AudioSystem.isConversionSupported(pcm16Format, base)) return null
    AudioSystem.getAudioInputStream(pcm16Format, rawStream).use { converted ->
        val knownFrames = if (converted.frameLength > 0L) converted.frameLength else rawStream.frameLength
        return readPcmStream(converted, converted.format, knownFrames)
    }
}

private suspend fun readPcmStream(
    stream: AudioInputStream,
    format: AudioFormat,
    knownFrameLength: Long,
): List<Float>? {
    val sampleRate = format.sampleRate.toDouble()
    val channels = format.channels.coerceAtLeast(1)
    if (!sampleRate.isFinite() || sampleRate <= 0.0) return null
    val isFloat32 = format.encoding == AudioFormat.Encoding.PCM_FLOAT && format.sampleSizeInBits == 32
    val bytesPerSample = if (isFloat32) 4 else 2
    val frameSize = format.frameSize.takeIf { it >= bytesPerSample * channels } ?: (bytesPerSample * channels)
    val byteOrder = if (format.isBigEndian) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN

    val bufferFrames = 2048
    val bytes = ByteArray(bufferFrames * frameSize)
    val deadlineNs = System.nanoTime() + DECODE_TIMEOUT_NS

    if (knownFrameLength > 0L) {
        val durationUs = ((knownFrameLength.toDouble() * 1_000_000.0) / sampleRate)
            .toLong()
            .coerceIn(1L, MAX_WAVEFORM_DURATION_US)
        val accumulator = VoiceWaveformAccumulator(durationUs)
        var frameCursor = 0L
        var anyFrame = false
        var carry = 0
        while (System.nanoTime() < deadlineNs) {
            currentCoroutineContext().ensureActive()
            val read = stream.read(bytes, carry, bytes.size - carry)
            if (read < 0) break
            val total = carry + read
            val frames = total / frameSize
            val consumed = frames * frameSize
            carry = total - consumed
            if (frames > 0) {
                anyFrame = true
                val bb = ByteBuffer.wrap(bytes, 0, consumed).order(byteOrder)
                for (f in 0 until frames) {
                    val timeUs = (frameCursor * 1_000_000.0 / sampleRate).toLong()
                    if (timeUs > durationUs) {
                        return accumulator.snapshot()
                    }
                    var peak = 0f
                    val baseOffset = f * frameSize
                    for (c in 0 until channels) {
                        val sampleOffset = baseOffset + c * bytesPerSample
                        val amp = if (isFloat32) {
                            abs(bb.getFloat(sampleOffset))
                        } else {
                            pcm16Amplitude(bb.getShort(sampleOffset))
                        }
                        if (amp > peak) peak = amp
                    }
                    accumulator.record(peak, timeUs)
                    frameCursor++
                }
            }
            if (carry > 0 && consumed > 0) {
                System.arraycopy(bytes, consumed, bytes, 0, carry)
            }
        }
        return if (anyFrame) accumulator.snapshot() else null
    }

    // 未知总帧长时按 20ms 窗口记录真实峰值，读完后按实际总时长归并至 64 桶，内存恒定且零伪造。
    val windowPeaks = FloatArray(MAX_STREAMING_WINDOWS)
    var windowCount = 0
    var frameCursor = 0L
    var carry = 0
    while (System.nanoTime() < deadlineNs) {
        currentCoroutineContext().ensureActive()
        val read = stream.read(bytes, carry, bytes.size - carry)
        if (read < 0) break
        val total = carry + read
        val frames = total / frameSize
        val consumed = frames * frameSize
        carry = total - consumed
        if (frames > 0) {
            val bb = ByteBuffer.wrap(bytes, 0, consumed).order(byteOrder)
            for (f in 0 until frames) {
                val timeUs = (frameCursor * 1_000_000.0 / sampleRate).toLong()
                if (timeUs >= MAX_WAVEFORM_DURATION_US) {
                    windowCount = MAX_STREAMING_WINDOWS
                    frameCursor = ((MAX_WAVEFORM_DURATION_US.toDouble() / 1_000_000.0) * sampleRate).toLong()
                    break
                }
                val windowIdx = (timeUs / WINDOW_US).toInt().coerceIn(0, MAX_STREAMING_WINDOWS - 1)
                var peak = 0f
                val baseOffset = f * frameSize
                for (c in 0 until channels) {
                    val sampleOffset = baseOffset + c * bytesPerSample
                    val amp = if (isFloat32) {
                        abs(bb.getFloat(sampleOffset))
                    } else {
                        pcm16Amplitude(bb.getShort(sampleOffset))
                    }
                    if (amp > peak) peak = amp
                }
                if (peak.isFinite() && peak > windowPeaks[windowIdx]) {
                    windowPeaks[windowIdx] = peak.coerceIn(0f, 1f)
                }
                if (windowIdx + 1 > windowCount) windowCount = windowIdx + 1
                frameCursor++
            }
        }
        if (carry > 0 && consumed > 0) {
            System.arraycopy(bytes, consumed, bytes, 0, carry)
        }
        if (windowCount >= MAX_STREAMING_WINDOWS) break
    }
    if (frameCursor <= 0L || windowCount <= 0) return null
    val actualDurationUs = (frameCursor * 1_000_000.0 / sampleRate)
        .toLong()
        .coerceIn(1L, MAX_WAVEFORM_DURATION_US)
    val accumulator = VoiceWaveformAccumulator(actualDurationUs)
    for (i in 0 until windowCount) {
        val tUs = (i.toLong() * WINDOW_US + WINDOW_US / 2L).coerceAtMost(actualDurationUs)
        accumulator.record(windowPeaks[i], tUs)
    }
    return accumulator.snapshot()
}
