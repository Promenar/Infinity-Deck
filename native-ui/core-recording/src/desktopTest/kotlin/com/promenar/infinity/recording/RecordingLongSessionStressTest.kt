package com.promenar.infinity.recording

import com.promenar.infinity.desktop.nativebridge.MacAudioPlaybackBridge
import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.parallel.Isolated
import java.io.File
import java.io.RandomAccessFile
import java.lang.management.ManagementFactory
import java.lang.management.MemoryType
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Control
import javax.sound.sampled.DataLine
import javax.sound.sampled.LineListener
import javax.sound.sampled.SourceDataLine
import kotlin.random.Random

@Isolated("JVM 堆峰值统计需要隔离其他测试的分配")
class RecordingLongSessionStressTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun wavReaderRandomSeeksAcrossEightHourSparseWavWithoutOom() = runBlocking<Unit> {
        val totalFrames = 8L * 3600L * 16_000L
        val middleFrame = 4L * 3600L * 16_000L
        val lateFrame = (8L * 3600L - 1L) * 16_000L
        val firstProbe = ShortArray(64) { (1_000 + it * 17).toShort() }
        val middleProbe = ShortArray(64) { (-10_000 - it * 31).toShort() }
        val lateProbe = ShortArray(64) { (20_000 + it * 53).toShort() }
        val wav = writeSparseWav(
            "reader-eight-hours.wav",
            totalFrames,
            0L to firstProbe,
            middleFrame to middleProbe,
            lateFrame to lateProbe,
        )
        assertEquals(921_600_000L + 44L, wav.length())

        val ref = RecordingAudioRef("long-reader", audioRevision = 1L)
        var leaseCloseCount = 0
        val heap = HeapBudget()
        WavRecordingAudioReader.open(wav, ref, null, AutoCloseable { leaseCloseCount++ }).use { reader ->
            assertEquals(460_800_000L, reader.descriptor.totalFrames)
            assertEquals(ref, reader.descriptor.ref)
            assertEquals(RecordingAudioFormatSpec(), reader.descriptor.format)
            heap.assertWithinBudget("打开八小时 WAV")

            for ((frame, expected) in listOf(lateFrame to lateProbe, 0L to firstProbe, middleFrame to middleProbe)) {
                reader.seekTo(frame)
                assertEquals(frame, reader.positionFrames)
                val actual = ShortArray(expected.size)
                var offset = 0
                while (offset < actual.size) {
                    val count = minOf(13, actual.size - offset)
                    assertEquals(count, reader.read(actual, offsetFrames = offset, maxFrames = count))
                    offset += count
                }
                assertArrayEquals(expected, actual, "第 $frame 帧的探针样本")
                assertEquals(frame + expected.size, reader.positionFrames)
                heap.assertWithinBudget("定位并分块读取第 $frame 帧")
            }

            // 让中段探针的前 32 帧和后 32 帧分处一次 read 的两个内部缓冲块。
            val bufferFrames = 16 * 1024 / 2
            val probeOffset = bufferFrames - 32
            val crossBoundaryStart = middleFrame - probeOffset
            val expected = ShortArray(bufferFrames + 64)
            middleProbe.copyInto(expected, destinationOffset = probeOffset)
            val actual = ShortArray(expected.size)
            reader.seekTo(crossBoundaryStart)
            assertEquals(actual.size, reader.read(actual))
            assertArrayEquals(expected, actual)
            assertEquals(crossBoundaryStart + actual.size, reader.positionFrames)

            reader.seekTo(totalFrames - 1L)
            val tail = ShortArray(8)
            assertEquals(1, reader.read(tail))
            assertEquals(0.toShort(), tail[0])
            assertEquals(totalFrames, reader.positionFrames)
            assertEquals(0, reader.read(tail))
            assertEquals(0, leaseCloseCount)
            heap.assertWithinBudget("跨缓冲边界及文件末尾读取")
        }
        assertEquals(1, leaseCloseCount)
        heap.assertWithinBudget("关闭八小时 WAV")
    }

    @Test
    fun streamingSourceDataLineBackendOpensAndSeeksTwoAndEightHourSparseWavWithinMemoryBudget() {
        val wavs = longPlaybackWavs()
        val lines = mutableListOf<FakeSourceDataLine>()
        val heap = HeapBudget()
        val backend = StreamingSourceDataLineBackend {
            FakeSourceDataLine().also { lines.add(it) }
        }
        DesktopAudioPlaybackPlayer(backend).use { player ->
            for ((wav, durationMs) in wavs) {
                player.open(wav)
                assertEquals(durationMs, player.durationMs())
                assertEquals(0L, player.currentPositionMs())
                assertTrue(lines.last().isOpen())
                assertTrue(lines.dropLast(1).all { !it.isOpen() && it.closeCount == 1 })
                heap.assertWithinBudget("打开 ${wav.name}")

                for (positionMs in seekPositions(durationMs)) {
                    player.seekTo(positionMs)
                    assertEquals(positionMs, player.currentPositionMs())
                    heap.assertWithinBudget("${wav.name} 定位至 ${positionMs}ms")
                }
                for (speed in RECORDING_PLAYBACK_SPEED_PRESETS) {
                    val positionMs = player.currentPositionMs()
                    player.setPlaybackSpeed(speed)
                    assertEquals(speed, player.playbackSpeed())
                    assertEquals(positionMs, player.currentPositionMs())
                    assertEquals(durationMs, player.durationMs())
                    heap.assertWithinBudget("${wav.name} 设置 ${speed} 倍速")
                }
                assertFalse(player.isPlaying())
            }
            player.close()
            player.close()
            assertEquals(0L, player.durationMs())
            assertEquals(0L, player.currentPositionMs())
        }
        assertEquals(2, lines.size)
        for (line in lines) {
            assertEquals(1, line.openCount)
            assertEquals(1, line.closeCount)
            assertFalse(line.isOpen())
        }
        heap.assertWithinBudget("关闭流式播放器")
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun macNativePlayerOpensAndSeeksTwoAndEightHourSparseWavWithinMemoryBudget() {
        assumeTrue(System.getProperty("os.arch") in setOf("aarch64", "arm64"))
        assertTrue(MacAudioPlaybackBridge.isAvailable, "macOS 原生播放库应随桌面测试提供")
        val wavs = longPlaybackWavs()
        val heap = HeapBudget()
        DesktopAudioPlaybackPlayer().use { player ->
            for ((wav, durationMs) in wavs) {
                player.open(wav)
                assertMillisecondsNear(durationMs, player.durationMs())
                assertMillisecondsNear(0L, player.currentPositionMs())
                heap.assertWithinBudget("原生播放器打开 ${wav.name}")

                for (positionMs in seekPositions(durationMs)) {
                    player.seekTo(positionMs)
                    assertMillisecondsNear(positionMs, player.currentPositionMs())
                    heap.assertWithinBudget("原生播放器定位至 ${positionMs}ms")
                }
                for (speed in RECORDING_PLAYBACK_SPEED_PRESETS) {
                    val positionMs = player.currentPositionMs()
                    player.setPlaybackSpeed(speed)
                    assertEquals(speed, player.playbackSpeed())
                    assertMillisecondsNear(positionMs, player.currentPositionMs())
                    assertMillisecondsNear(durationMs, player.durationMs())
                    heap.assertWithinBudget("原生播放器设置 ${speed} 倍速")
                }

                repeat(2) {
                    player.stop()
                    assertEquals(0L, player.currentPositionMs())
                    assertFalse(player.isPlaying())
                }
                repeat(2) {
                    player.close()
                    assertEquals(0L, player.durationMs())
                    assertEquals(0L, player.currentPositionMs())
                    assertFalse(player.isPlaying())
                }
                heap.assertWithinBudget("关闭原生播放器的 ${wav.name}")
            }
        }
        heap.assertWithinBudget("释放原生播放器")
    }

    @Test
    fun envelopeRepositoryStreamsTwoHourSparseWavPeaksAndHitsCacheOnSecondCall() = runBlocking<Unit> {
        val totalFrames = 2L * 3600L * 16_000L
        val framesPerBar = totalFrames / 96L
        val wav = writeSparseWav(
            "envelope-two-hours.wav",
            totalFrames,
            0L to shortArrayOf(16_384),
            (48L * framesPerBar + framesPerBar / 2L) to shortArrayOf(-8_192),
            (totalFrames - 1L) to shortArrayOf(12_288),
        )
        assertEquals(230_400_000L + 44L, wav.length())
        val envelopeFile = File(directory, "envelope.json")
        val ref = RecordingAudioRef("long-envelope", audioRevision = 1L)
        var openCount = 0
        var leaseCloseCount = 0
        val heap = HeapBudget()
        val countingProvider = object : RecordingAudioSourceProvider {
            override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader {
                openCount++
                check(openCount == 1) { "包络缓存命中时不应再次打开 WAV" }
                return WavRecordingAudioReader.open(wav, ref, range, AutoCloseable { leaseCloseCount++ })
            }
        }

        val peaks = RecordingEnvelopeRepository().loadOrBuild(envelopeFile, ref, totalFrames, countingProvider)
        assertEquals(96, peaks.size)
        assertEquals(1, openCount)
        assertEquals(1, leaseCloseCount)
        assertTrue(envelopeFile.isFile && envelopeFile.length() > 0L)
        for (index in peaks.indices) {
            when (index) {
                0 -> assertEquals(1.0f, peaks[index], 0.001f)
                48 -> assertEquals(0.5f, peaks[index], 0.001f)
                95 -> assertEquals(0.75f, peaks[index], 0.001f)
                else -> assertEquals(0f, peaks[index], "静默柱 $index")
            }
        }
        heap.assertWithinBudget("流式扫描两小时 WAV 并持久化包络")

        // 删除原音频并新建仓库实例，验证磁盘缓存能够独立恢复全部峰值。
        assertTrue(wav.delete())
        val cached = RecordingEnvelopeRepository().loadOrBuild(envelopeFile, ref, totalFrames, countingProvider)
        assertEquals(peaks, cached)
        assertEquals(1, openCount)
        assertEquals(1, leaseCloseCount)
        heap.assertWithinBudget("读取持久化包络缓存")
    }

    private fun writeSparseWav(name: String, totalFrames: Long, vararg probes: Pair<Long, ShortArray>): File {
        val file = File(directory, name)
        RandomAccessFile(file, "rw").use { wav ->
            // 只扩展逻辑文件长度，并写入标准 WAV 头和少量探针样本。
            wav.setLength(44L + totalFrames * 2L)
            updateRecordingWavHeader(wav, totalFrames * 2L)
            for ((frame, samples) in probes) {
                require(frame >= 0L && frame + samples.size <= totalFrames)
                wav.seek(44L + frame * 2L)
                for (sample in samples) {
                    wav.write(sample.toInt() and 0xff)
                    wav.write((sample.toInt() ushr 8) and 0xff)
                }
            }
        }
        assertEquals(44L + totalFrames * 2L, file.length())
        return file
    }

    private fun longPlaybackWavs(): List<Pair<File, Long>> {
        val twoHours = writeSparseWav("playback-two-hours.wav", 2L * 3600L * 16_000L)
        val eightHours = writeSparseWav("playback-eight-hours.wav", 8L * 3600L * 16_000L)
        assertEquals(230_400_000L + 44L, twoHours.length())
        assertEquals(921_600_000L + 44L, eightHours.length())
        return listOf(twoHours to 7_200_000L, eightHours to 28_800_000L)
    }

    private fun seekPositions(durationMs: Long): List<Long> {
        val random = Random(42)
        return listOf(0L, durationMs / 2L, durationMs - 1_000L) +
            List(16) { random.nextLong(durationMs) } + listOf(0L, durationMs - 1_000L)
    }

    private fun assertMillisecondsNear(expected: Long, actual: Long) {
        assertTrue(actual in (expected - 2L)..(expected + 2L), "预期 ${expected}ms，实际 ${actual}ms")
    }

    private class HeapBudget {
        private val pools = ManagementFactory.getMemoryPoolMXBeans()
            .filter { it.type == MemoryType.HEAP && it.isValid }
        private val baseline: Long

        init {
            check(pools.isNotEmpty()) { "JVM 未提供堆内存池统计" }
            // 基线前回收其他测试的垃圾，重置各堆内存池峰值以覆盖操作期间的分配。
            System.gc()
            baseline = pools.sumOf { it.usage.used }
            pools.forEach { it.resetPeakUsage() }
        }

        fun assertWithinBudget(stage: String) {
            // 各池峰值之和是保守估计，可保留操作中已被 GC 回收的大块分配证据。
            val peak = pools.sumOf { maxOf(it.peakUsage.used, it.usage.used) }
            val growth = (peak - baseline).coerceAtLeast(0L)
            assertTrue(growth < MAX_HEAP_GROWTH_BYTES, "$stage 的 JVM 堆峰值增量为 $growth 字节，应低于 128 MiB")
        }
    }

    private class FakeSourceDataLine : SourceDataLine {
        var openCount = 0
            private set
        var closeCount = 0
            private set
        private lateinit var audioFormat: AudioFormat
        private var capacity = 0
        private var opened = false
        private var running = false
        private var renderedFrames = 0L

        override fun open(format: AudioFormat, bufferSize: Int) {
            audioFormat = format
            capacity = bufferSize
            opened = true
            openCount++
        }

        override fun open(format: AudioFormat) = open(format, 4096 * format.frameSize)

        override fun open() {
            error("测试音频行必须提供格式")
        }

        override fun start() {
            running = true
        }

        override fun stop() {
            running = false
        }

        override fun drain() = Unit
        override fun flush() = Unit

        override fun write(data: ByteArray, offset: Int, length: Int): Int {
            if (!running) return 0
            renderedFrames += length / audioFormat.frameSize
            return length
        }

        override fun close() {
            opened = false
            running = false
            closeCount++
        }

        override fun isOpen(): Boolean = opened
        override fun isRunning(): Boolean = running
        override fun isActive(): Boolean = running
        override fun getFormat(): AudioFormat = audioFormat
        override fun getBufferSize(): Int = capacity
        override fun available(): Int = capacity
        override fun getFramePosition(): Int = renderedFrames.toInt()
        override fun getLongFramePosition(): Long = renderedFrames
        override fun getMicrosecondPosition(): Long = renderedFrames * 1_000_000L / 16_000L
        override fun getLevel(): Float = AudioSystem.NOT_SPECIFIED.toFloat()
        override fun getLineInfo(): DataLine.Info = DataLine.Info(SourceDataLine::class.java, audioFormat)
        override fun getControls(): Array<Control> = emptyArray()
        override fun isControlSupported(control: Control.Type): Boolean = false
        override fun getControl(control: Control.Type): Control = throw IllegalArgumentException()
        override fun addLineListener(listener: LineListener) = Unit
        override fun removeLineListener(listener: LineListener) = Unit
    }

    private companion object {
        const val MAX_HEAP_GROWTH_BYTES = 128L * 1024L * 1024L
    }
}
