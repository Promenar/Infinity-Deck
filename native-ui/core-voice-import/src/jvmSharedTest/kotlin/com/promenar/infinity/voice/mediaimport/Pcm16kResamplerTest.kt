package com.promenar.infinity.voice.mediaimport

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class Pcm16kResamplerTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun passthrough16kMonoPreservesBitExactSamples() {
        val input = ShortArray(16_000) { index ->
            when (index) {
                0 -> Short.MIN_VALUE
                1 -> -1
                2 -> 0
                3 -> 1
                4 -> Short.MAX_VALUE
                else -> (((index * 1103515245 + 12345) ushr 16) - 32768).toShort()
            }
        }

        val collectedShorts = ShortCollector()
        val resamplerFromShorts = Pcm16kResampler(16_000, 1, collectedShorts)
        resamplerFromShorts.writeInterleavedPcm16(input, 0, 500)
        resamplerFromShorts.writeInterleavedPcm16(input, 500, input.size - 500)
        val totalFromShorts = resamplerFromShorts.finish()

        assertEquals(16_000L, totalFromShorts)
        assertArrayEquals(input, collectedShorts.toShortArray())

        val leBytes = ByteArray(input.size * 2)
        ByteBuffer.wrap(leBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(input)
        val collectedFromBytes = ShortCollector()
        val resamplerFromBytes = Pcm16kResampler(16_000, 1, collectedFromBytes)
        resamplerFromBytes.writeInterleavedPcm16LeBytes(leBytes, 0, 1024)
        resamplerFromBytes.writeInterleavedPcm16LeBytes(leBytes, 1024, leBytes.size - 1024)
        val totalFromBytes = resamplerFromBytes.finish()

        assertEquals(16_000L, totalFromBytes)
        assertArrayEquals(input, collectedFromBytes.toShortArray())
    }

    @Test
    fun resamples48kMonoWithExactFrameCountAndSineFrequencyConservation() {
        val sourceRate = 48_000
        val sourceFrames = 48_000 // 1.0 秒
        val frequencyHz = 440.0
        val amplitude = 20_000.0

        val input = ShortArray(sourceFrames) { n ->
            (amplitude * sin(2.0 * PI * frequencyHz * n.toDouble() / sourceRate)).roundToInt().toShort()
        }

        val collector = ShortCollector()
        val resampler = Pcm16kResampler(sourceRate, 1, collector)
        resampler.writeInterleavedPcm16(input)
        val outFrames = resampler.finish()

        assertEquals(16_000L, outFrames)
        val output = collector.toShortArray()
        assertEquals(16_000, output.size)

        val energyRatio = normalizedToneEnergyRatio(output, Pcm16kResampler.TARGET_SAMPLE_RATE_HZ, frequencyHz)
        assertTrue(energyRatio > 0.999, "48kHz -> 16kHz 440Hz 正弦波主频能量比应 > 0.999，实际为 $energyRatio")
        val estimatedFreq = estimateZeroCrossingFrequencyHz(output, Pcm16kResampler.TARGET_SAMPLE_RATE_HZ)
        assertEquals(frequencyHz, estimatedFreq, 1.0)
    }

    @Test
    fun resamples44100StereoDownmixWithExactFramesFrequencyConservationAndNoOverflow() {
        val sourceRate = 44_100
        val sourceFrames = 44_100 // 1.0 秒立体声
        val frequencyHz = 1_000.0
        val leftAmp = 24_000.0
        val rightAmp = 8_000.0 // 左右平均幅度应为 16,000

        val stereo = ShortArray(sourceFrames * 2)
        for (frame in 0 until sourceFrames) {
            val phase = 2.0 * PI * frequencyHz * frame.toDouble() / sourceRate
            stereo[frame * 2] = (leftAmp * sin(phase)).roundToInt().toShort()
            stereo[frame * 2 + 1] = (rightAmp * sin(phase)).roundToInt().toShort()
        }

        val collector = ShortCollector()
        val resampler = Pcm16kResampler(sourceRate, 2, collector)
        resampler.writeInterleavedPcm16(stereo)
        val outFrames = resampler.finish()

        assertEquals(16_000L, outFrames)
        val output = collector.toShortArray()
        assertEquals(16_000, output.size)

        val energyRatio = normalizedToneEnergyRatio(output, 16_000, frequencyHz)
        assertTrue(energyRatio > 0.995, "44.1kHz Stereo -> 16kHz Mono 1kHz 正弦波能量比应 > 0.995，实际为 $energyRatio")

        // RMS 幅度应接近 16000 / sqrt(2) ≈ 11313.7
        val rms = computeRms(output)
        assertEquals(16_000.0 / sqrt(2.0), rms, 250.0)

        // 反相抵消与极值无溢出验证
        val extremeStereo = shortArrayOf(
            Short.MAX_VALUE, Short.MAX_VALUE,
            Short.MIN_VALUE, Short.MIN_VALUE,
            20_000, -20_000,
        )
        val extremeCollector = ShortCollector()
        val extremeResampler = Pcm16kResampler(16_000, 2, extremeCollector)
        extremeResampler.writeInterleavedPcm16(extremeStereo)
        extremeResampler.finish()
        assertArrayEquals(
            shortArrayOf(Short.MAX_VALUE, Short.MIN_VALUE, 0),
            extremeCollector.toShortArray(),
        )
    }

    @Test
    fun chunkSizeInvarianceAcrossSingleFramePrimeChunksAndBulkWrite() {
        val sourceRate = 44_100
        val frames = 5_000
        val stereo = ShortArray(frames * 2) { idx ->
            val frame = idx / 2
            val ch = idx % 2
            val freq = if (ch == 0) 330.0 else 660.0
            (18_000.0 * sin(2.0 * PI * freq * frame / sourceRate)).roundToInt().toShort()
        }

        val bulkCollector = ShortCollector()
        Pcm16kResampler(sourceRate, 2, bulkCollector).apply {
            writeInterleavedPcm16(stereo)
            finish()
        }

        val singleFrameCollector = ShortCollector()
        Pcm16kResampler(sourceRate, 2, singleFrameCollector).apply {
            for (f in 0 until frames) {
                writeInterleavedPcm16(stereo, f * 2, 2)
            }
            finish()
        }

        val primeChunkCollector = ShortCollector()
        Pcm16kResampler(sourceRate, 2, primeChunkCollector).apply {
            var cursorFrames = 0
            while (cursorFrames < frames) {
                val step = minOf(137, frames - cursorFrames)
                writeInterleavedPcm16(stereo, cursorFrames * 2, step * 2)
                cursorFrames += step
            }
            finish()
        }

        val expected = bulkCollector.toShortArray()
        assertEquals(Pcm16kResampler.expectedOutputFrames(frames.toLong(), sourceRate).toInt(), expected.size)
        assertArrayEquals(expected, singleFrameCollector.toShortArray())
        assertArrayEquals(expected, primeChunkCollector.toShortArray())
    }

    @Test
    fun maintainsBoundedWorkingBuffersAndWritesValidAtomicWavHeaderForLongStream() = runTest {
        val targetWav = File(tempDir, "long_stream_16k.wav")
        val sourceRate = 96_000
        val channels = 2
        val chunkFrames = 4096
        val reusableChunk = ShortArray(chunkFrames * channels)
        for (i in 0 until chunkFrames) {
            val s = (12_000.0 * sin(2.0 * PI * 500.0 * i / sourceRate)).roundToInt().toShort()
            reusableChunk[i * 2] = s
            reusableChunk[i * 2 + 1] = s
        }

        val totalBatches = 120 // 120 * 4096 = 491,520 帧 (96kHz 立体声，约 5.12 秒)
        val totalSourceFrames = totalBatches.toLong() * chunkFrames.toLong()

        val result = Pcm16kWavFileStreamWriter.open(targetWav).use { writer ->
            val resampler = Pcm16kResampler(sourceRate, channels, writer)

            // 通过反射核验重采样器内部持有的全部数组字段容量固定有界（不随推入帧数增长）。
            val arrayCapacitiesBefore = inspectInternalArrayElements(resampler)
            repeat(totalBatches) {
                resampler.writeInterleavedPcm16(reusableChunk)
            }
            val arrayCapacitiesAfter = inspectInternalArrayElements(resampler)
            assertEquals(arrayCapacitiesBefore, arrayCapacitiesAfter)
            assertTrue(arrayCapacitiesAfter <= 16_384, "重采样器内部数组元素总数必须严格有界：$arrayCapacitiesAfter")

            resampler.finish()
            writer.commit()
        }

        val expectedFrames = Pcm16kResampler.expectedOutputFrames(totalSourceFrames, sourceRate)
        assertEquals(expectedFrames, result.pcmFrames)
        assertEquals(expectedFrames * 1_000L / 16_000L, result.durationMs)
        assertTrue(targetWav.isFile)
        assertEquals(44L + expectedFrames * 2L, targetWav.length())

        // 验证同目录下无任何隐藏暂存文件残留
        val leftovers = tempDir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertTrue(leftovers.isEmpty(), "提交后不应残留暂存文件：$leftovers")

        // 验证 44 字节标准 16kHz Mono PCM16 WAV 头每个字段
        RandomAccessFile(targetWav, "r").use { raf ->
            val header = ByteArray(44)
            raf.readFully(header)
            val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val dataBytes = expectedFrames * 2L
            assertEquals("RIFF", header.decodeToString(0, 4))
            assertEquals(dataBytes + 36L, Integer.toUnsignedLong(buf.getInt(4)))
            assertEquals("WAVEfmt ", header.decodeToString(8, 16))
            assertEquals(16, buf.getInt(16))
            assertEquals(1, buf.getShort(20).toInt())
            assertEquals(1, buf.getShort(22).toInt())
            assertEquals(16_000, buf.getInt(24))
            assertEquals(32_000, buf.getInt(28))
            assertEquals(2, buf.getShort(32).toInt())
            assertEquals(16, buf.getShort(34).toInt())
            assertEquals("data", header.decodeToString(36, 40))
            assertEquals(dataBytes, Integer.toUnsignedLong(buf.getInt(40)))
        }
    }

    @Test
    fun rejectsOutOfRangeSampleRateOrChannelCount() {
        val noop = Pcm16FrameSink { _, _ -> }
        assertThrows<IllegalArgumentException> { Pcm16kResampler(4_000, 1, noop) }
        assertThrows<IllegalArgumentException> { Pcm16kResampler(384_000, 1, noop) }
        assertThrows<IllegalArgumentException> { Pcm16kResampler(16_000, 0, noop) }
        assertThrows<IllegalArgumentException> { Pcm16kResampler(16_000, 9, noop) }
    }

    private fun inspectInternalArrayElements(target: Any): Int {
        var elements = 0
        for (field in target.javaClass.declaredFields) {
            field.isAccessible = true
            when (val value = field.get(target)) {
                is ShortArray -> elements += value.size
                is FloatArray -> elements += value.size
                is ByteArray -> elements += value.size
                is IntArray -> elements += value.size
                is DoubleArray -> elements += value.size
            }
        }
        return elements
    }
}

internal class ShortCollector : Pcm16FrameSink {
    private var data = ShortArray(4096)
    private var size = 0

    override fun onFrames(pcm16Mono: ShortArray, frameCount: Int) {
        if (size + frameCount > data.size) {
            data = data.copyOf(maxOf(data.size * 2, size + frameCount))
        }
        pcm16Mono.copyInto(data, destinationOffset = size, startIndex = 0, endIndex = frameCount)
        size += frameCount
    }

    fun toShortArray(): ShortArray = data.copyOf(size)
}

/** 计算给定信号在 [targetFreqHz] 处的单频正交投影能量占总交流能量的比值（理想正弦波接近 1.0）。 */
internal fun normalizedToneEnergyRatio(samples: ShortArray, sampleRateHz: Int, targetFreqHz: Double): Double {
    // 跳过首尾各 32 帧避免边界截断效应，取整周期窗口做离散傅里叶投影。
    val margin = minOf(32, samples.size / 10)
    val available = samples.size - 2 * margin
    val samplesPerCycle = sampleRateHz.toDouble() / targetFreqHz
    val fullCycles = (available / samplesPerCycle).toInt().coerceAtLeast(1)
    val windowLength = (fullCycles * samplesPerCycle).roundToInt().coerceIn(1, available)

    var mean = 0.0
    for (i in 0 until windowLength) {
        mean += samples[margin + i].toDouble()
    }
    mean /= windowLength.toDouble()

    var cosSum = 0.0
    var sinSum = 0.0
    var totalEnergy = 0.0
    for (i in 0 until windowLength) {
        val x = samples[margin + i].toDouble() - mean
        val angle = 2.0 * PI * targetFreqHz * i.toDouble() / sampleRateHz.toDouble()
        cosSum += x * cos(angle)
        sinSum += x * sin(angle)
        totalEnergy += x * x
    }
    if (totalEnergy <= 1e-9) return 0.0
    val toneEnergy = 2.0 * (cosSum * cosSum + sinSum * sinSum) / windowLength.toDouble()
    return (toneEnergy / totalEnergy).coerceIn(0.0, 1.0)
}

internal fun estimateZeroCrossingFrequencyHz(samples: ShortArray, sampleRateHz: Int): Double {
    if (samples.size < 4) return 0.0
    var crossings = 0
    var firstCrossing = -1.0
    var lastCrossing = -1.0
    for (i in 1 until samples.size) {
        val prev = samples[i - 1].toDouble()
        val curr = samples[i].toDouble()
        if ((prev < 0.0 && curr >= 0.0) || (prev > 0.0 && curr <= 0.0)) {
            val denom = abs(prev) + abs(curr)
            val exactPos = if (denom > 0.0) (i - 1) + abs(prev) / denom else i.toDouble()
            if (firstCrossing < 0.0) firstCrossing = exactPos
            lastCrossing = exactPos
            crossings++
        }
    }
    if (crossings < 2 || lastCrossing <= firstCrossing) return 0.0
    val halfCycles = crossings - 1
    val elapsedSamples = lastCrossing - firstCrossing
    return (halfCycles.toDouble() * 0.5) * sampleRateHz.toDouble() / elapsedSamples
}

internal fun computeRms(samples: ShortArray): Double {
    if (samples.isEmpty()) return 0.0
    var sq = 0.0
    for (s in samples) {
        val d = s.toDouble()
        sq += d * d
    }
    return sqrt(sq / samples.size.toDouble())
}
