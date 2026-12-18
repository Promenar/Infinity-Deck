package com.promenar.infinity.recording

import com.promenar.infinity.desktop.nativebridge.MacAudioPlaybackBridge
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Control
import javax.sound.sampled.DataLine
import javax.sound.sampled.LineListener
import javax.sound.sampled.SourceDataLine
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopAudioPlaybackPlayerTest {
    @TempDir lateinit var directory: Path

    @Test
    fun `长 WAV 分块输出 自然结束后可以从头重播`() {
        val wav = writeWav("long.wav", SAMPLE_RATE * 5)
        val line = FakeSourceDataLine()
        StreamingSourceDataLineBackend { line }.use { backend ->
            backend.open(wav)
            assertEquals(5_000L, backend.durationMs())
            assertEquals(0L, line.writtenBytes.get())

            backend.play()
            awaitFinished(backend)
            val bytesPerPlayback = SAMPLE_RATE * 5L * FRAME_BYTES
            assertEquals(bytesPerPlayback, line.writtenBytes.get())
            assertTrue(line.writeSizes.size > 1)
            assertTrue(line.writeSizes.all { it in 1..(4096 * FRAME_BYTES) })
            assertTrue(line.writeSizes.max() < wav.length() / 10)
            assertEquals(5_000L, backend.currentPositionMs())
            assertFalse(backend.isPlaying())

            backend.play()
            awaitFinished(backend)
            assertEquals(bytesPerPlayback * 2, line.writtenBytes.get())
            assertEquals(5_000L, backend.currentPositionMs())
            assertFalse(backend.isPlaying())
        }
        assertEquals(1, line.lifecycle.count { it == "close" })
    }

    @Test
    fun `定位后暂停保留实际播放帧 停止归零 释放幂等`() {
        val wav = writeWav("seek.wav", SAMPLE_RATE * 5)
        val line = FakeSourceDataLine().apply { holdAfterFirstWrite = true }
        StreamingSourceDataLineBackend { line }.use { backend ->
            backend.open(wav)
            backend.seekTo(1_251L)
            assertEquals(1_251L, backend.currentPositionMs())
            backend.play()
            await { line.writtenBytes.get() > 0L }
            assertTrue(backend.isPlaying())
            val renderedSourceFrame = 1_251L * SAMPLE_RATE / 1_000 + line.getLongFramePosition()
            val renderedPosition = renderedSourceFrame * 1_000 / SAMPLE_RATE
            backend.pause()
            assertFalse(backend.isPlaying())
            assertEquals(renderedPosition, backend.currentPositionMs())
            assertTrue(renderedPosition > 1_251L)
            assertEquals(sample(1_251 * SAMPLE_RATE / 1_000), line.firstSamples[0])
            assertTrue(line.lifecycle.containsAll(listOf("start", "stop", "flush")))

            // 恢复播放时只输出暂停位置之后的源帧，已排队但未播放的数据也须重新读取。
            val writtenBeforeResume = line.writtenBytes.get()
            line.holdAfterFirstWrite = false
            backend.play()
            awaitFinished(backend)
            val remainingFrames = SAMPLE_RATE * 5L - renderedSourceFrame
            assertEquals(remainingFrames * FRAME_BYTES, line.writtenBytes.get() - writtenBeforeResume)
            assertEquals(sample(renderedSourceFrame.toInt()), line.firstSamples[1])

            backend.seekTo(Long.MAX_VALUE)
            assertEquals(5_000L, backend.currentPositionMs())
            backend.seekTo(-1L)
            assertEquals(0L, backend.currentPositionMs())
            backend.stop()
            assertEquals(0L, backend.currentPositionMs())
            assertFalse(backend.isPlaying())
            backend.close()
            backend.close()
            assertEquals(0L, backend.durationMs())
            assertEquals(0L, backend.currentPositionMs())
        }
        assertEquals(1, line.lifecycle.count { it == "close" })
    }

    @Test
    fun `关闭播放中的后端等待补流退出且只释放一次音频行`() {
        val wav = writeWav("close.wav", SAMPLE_RATE * 5)
        val line = FakeSourceDataLine().apply { holdAfterFirstWrite = true }
        StreamingSourceDataLineBackend { line }.use { backend ->
            backend.open(wav)
            backend.play()
            await { line.writtenBytes.get() > 0L }
            assertTrue(backend.isPlaying())
            backend.close()
            backend.close()
            assertFalse(backend.isPlaying())
            assertFalse(line.isOpen())
            assertEquals(0L, backend.currentPositionMs())
            assertEquals(0L, backend.durationMs())
            assertEquals("close", line.lifecycle.last())
        }
        assertEquals(1, line.lifecycle.count { it == "close" })
    }

    @Test
    fun `播放中跳转及变速重新定位到实际播放进度`() {
        val wav = writeWav("live.wav", SAMPLE_RATE * 8)
        val line = FakeSourceDataLine().apply { holdAfterFirstWrite = true }
        StreamingSourceDataLineBackend { line }.use { backend ->
            backend.open(wav)
            backend.play()
            await { line.writtenBytes.get() > 0L }

            val firstRunBytes = line.writtenBytes.get()
            val firstRunFrames = line.getLongFramePosition()
            backend.seekTo(2_000L)
            await { line.writtenBytes.get() > firstRunBytes }
            assertTrue(backend.isPlaying())
            val framesBeforeRateChange = line.getLongFramePosition()
            val sourceFrame = 2L * SAMPLE_RATE + framesBeforeRateChange - firstRunFrames
            assertEquals(sourceFrame * 1_000 / SAMPLE_RATE, backend.currentPositionMs())

            val secondRunBytes = line.writtenBytes.get()
            backend.setPlaybackSpeed(2.0f)
            await { line.writtenBytes.get() > secondRunBytes }
            assertTrue(backend.isPlaying())
            val playedAtDoubleSpeed = line.getLongFramePosition() - framesBeforeRateChange
            assertEquals((sourceFrame + playedAtDoubleSpeed * 2) * 1_000 / SAMPLE_RATE, backend.currentPositionMs())
            backend.stop()
            assertFalse(backend.isPlaying())
            assertEquals(0L, backend.currentPositionMs())
        }
    }

    @Test
    fun `流式变速输出帧数符合倍速比例并规范化入参`() {
        val wav = writeWav("rates.wav", SAMPLE_RATE * 3)
        val line = FakeSourceDataLine()
        StreamingSourceDataLineBackend { line }.use { backend ->
            backend.open(wav)

            fun playAt(speed: Float): Long {
                backend.setPlaybackSpeed(speed)
                assertEquals(speed, backend.playbackSpeed())
                backend.seekTo(0L)
                val previousBytes = line.writtenBytes.get()
                backend.play()
                awaitFinished(backend)
                assertEquals(3_000L, backend.currentPositionMs())
                assertEquals(3_000L, backend.durationMs())
                return line.writtenBytes.get() - previousBytes
            }

            val normalBytes = playAt(1.0f)
            assertEquals(SAMPLE_RATE * 3L * FRAME_BYTES, normalBytes)
            assertEquals(normalBytes / 2, playAt(2.0f))
            assertEquals(normalBytes * 4 / 3, playAt(0.75f))
            assertTrue(line.writeSizes.all { it <= 4096 * FRAME_BYTES })

            assertSpeedValidation(backend::setPlaybackSpeed, backend::playbackSpeed)
        }
    }

    @Test
    fun `线性插值跨越输入分块边界且保留输出顺序`() {
        val wav = writeWav("interpolate.wav", 8193)
        // 第 5461 个输出帧对应源帧 4095.75，恰好跨越输入块。
        val probeFrames = setOf(0L, 1L, 5461L, 5462L)
        val line = FakeSourceDataLine(probeFrames)
        StreamingSourceDataLineBackend { line }.use { backend ->
            backend.setPlaybackSpeed(0.75f)
            backend.open(wav)
            backend.play()
            awaitFinished(backend)
            for (outputFrame in probeFrames) {
                val source = outputFrame * 0.75
                val left = source.toInt()
                val fraction = source - left
                val expected = (sample(left) + (sample(left + 1) - sample(left)) * fraction).roundToInt()
                assertEquals(expected, line.probeSamples.getValue(outputFrame))
            }
        }
    }

    @Test
    fun `注入后端的桌面播放器在打开与重新打开文件时保留倍速`() {
        val first = writeWav("first.wav", SAMPLE_RATE)
        val second = writeWav("second.wav", SAMPLE_RATE * 2)
        val lines = mutableListOf<FakeSourceDataLine>()
        val backend = StreamingSourceDataLineBackend {
            FakeSourceDataLine().also { lines.add(it) }
        }
        DesktopAudioPlaybackPlayer(backend).use { player ->
            assertEquals(1.0f, player.playbackSpeed())
            player.setPlaybackSpeed(1.25f)
            player.open(first)
            assertEquals(1.25f, player.playbackSpeed())
            assertEquals(1_000L, player.durationMs())
            player.open(second)
            assertEquals(1.25f, player.playbackSpeed())
            assertEquals(2_000L, player.durationMs())
            player.close()
            player.open(first)
            assertEquals(1.25f, player.playbackSpeed())
            player.play()
            await { !player.isPlaying() }
            assertEquals(SAMPLE_RATE * FRAME_BYTES * 4L / 5, lines.last().writtenBytes.get())
            assertSpeedValidation(player::setPlaybackSpeed, player::playbackSpeed)
        }
        assertEquals(3, lines.size)
        assertTrue(lines.all { line -> line.lifecycle.count { it == "close" } == 1 })
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `Apple Silicon 默认播放器通过原生桥打开中文路径并控制倍速`() {
        assumeTrue(System.getProperty("os.arch") in setOf("aarch64", "arm64"))
        assertTrue(MacAudioPlaybackBridge.isAvailable, "macOS 原生播放库应随桌面测试提供")
        val wav = writeWav("中文流式回放/录音.wav", SAMPLE_RATE * 3 / 2)
        DesktopAudioPlaybackPlayer().use { player ->
            player.setPlaybackSpeed(1.5f)
            player.open(wav)
            assertEquals(1.5f, player.playbackSpeed())
            assertTrue(player.durationMs() in 1499L..1501L)
            RECORDING_PLAYBACK_SPEED_PRESETS.forEach { speed ->
                player.setPlaybackSpeed(speed)
                assertEquals(speed, player.playbackSpeed())
            }
            assertSpeedValidation(player::setPlaybackSpeed, player::playbackSpeed)
            player.seekTo(500L)
            assertTrue(player.currentPositionMs() in 499L..501L)
            player.stop()
            assertEquals(0L, player.currentPositionMs())
            assertFalse(player.isPlaying())
            player.close()
            player.close()
            assertEquals(0L, player.durationMs())
            assertEquals(0L, player.currentPositionMs())
        }
    }

    private fun assertSpeedValidation(setRate: (Float) -> Unit, getRate: () -> Float) {
        setRate(0.1f)
        assertEquals(0.75f, getRate())
        setRate(4.0f)
        assertEquals(2.0f, getRate())
        for (invalid in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { setRate(invalid) }
            assertEquals(2.0f, getRate())
        }
    }

    private fun awaitFinished(backend: DesktopAudioPlaybackBackend) {
        await { !backend.isPlaying() }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!condition() && System.nanoTime() < deadline) {
            Thread.sleep(5L)
        }
        assertTrue(condition(), "等待流式播放状态超时")
    }

    private fun writeWav(name: String, frameCount: Int): File {
        val file = directory.resolve(name).toFile()
        file.parentFile.mkdirs()
        val pcm = ByteBuffer.allocate(frameCount * FRAME_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frameCount) { index -> pcm.putShort(sample(index).toShort()) }
        val format = AudioFormat(SAMPLE_RATE.toFloat(), 16, 1, true, false)
        AudioInputStream(ByteArrayInputStream(pcm.array()), format, frameCount.toLong()).use { input ->
            AudioSystem.write(input, AudioFileFormat.Type.WAVE, file)
        }
        return file
    }

    private class FakeSourceDataLine(
        private val probeFrames: Set<Long> = emptySet(),
    ) : SourceDataLine {
        val writeSizes = CopyOnWriteArrayList<Int>()
        val writtenBytes = AtomicLong()
        val lifecycle = CopyOnWriteArrayList<String>()
        val firstSamples = CopyOnWriteArrayList<Int>()
        val probeSamples = mutableMapOf<Long, Int>()
        private val renderedFrames = AtomicLong()
        private lateinit var audioFormat: AudioFormat
        @Volatile private var opened = false
        @Volatile private var running = false
        @Volatile private var writesThisRun = 0
        @Volatile var holdAfterFirstWrite = false

        override fun open(format: AudioFormat, bufferSize: Int) {
            audioFormat = format
            opened = true
            lifecycle += "open"
        }

        override fun open(format: AudioFormat) = open(format, 4096 * format.frameSize)

        override fun open() {
            error("测试音频行必须提供格式")
        }

        override fun start() {
            writesThisRun = 0
            running = true
            lifecycle += "start"
        }

        override fun write(data: ByteArray, offset: Int, length: Int): Int {
            if (!running) return 0
            check(Thread.currentThread().isDaemon)
            check(length % audioFormat.frameSize == 0)
            val frames = length / audioFormat.frameSize
            val startFrame = writtenBytes.get() / audioFormat.frameSize
            if (writesThisRun == 0) {
                firstSamples += ByteBuffer.wrap(data, offset, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
            }
            for (frame in probeFrames) {
                if (frame in startFrame until startFrame + frames) {
                    val index = offset + (frame - startFrame).toInt() * audioFormat.frameSize
                    probeSamples[frame] = ByteBuffer.wrap(data, index, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
                }
            }
            writeSizes += length
            // 模拟音频行缓冲：第一块只有一半已实际播放，其余须在暂停时丢弃。
            renderedFrames.addAndGet(if (holdAfterFirstWrite) frames / 2L else frames.toLong())
            writesThisRun++
            writtenBytes.addAndGet(length.toLong())
            return length
        }

        override fun available(): Int =
            if (holdAfterFirstWrite && writesThisRun > 0) 0 else getBufferSize()

        override fun drain() {
            lifecycle += "drain"
        }

        override fun stop() {
            running = false
            lifecycle += "stop"
        }

        override fun flush() {
            lifecycle += "flush"
        }

        override fun close() {
            opened = false
            running = false
            lifecycle += "close"
        }

        override fun isOpen(): Boolean = opened
        override fun isRunning(): Boolean = running
        override fun isActive(): Boolean = running
        override fun getFormat(): AudioFormat = audioFormat
        override fun getBufferSize(): Int = 4096 * audioFormat.frameSize
        override fun getFramePosition(): Int = renderedFrames.get().toInt()
        override fun getLongFramePosition(): Long = renderedFrames.get()
        override fun getMicrosecondPosition(): Long = renderedFrames.get() * 1_000_000 / SAMPLE_RATE
        override fun getLevel(): Float = AudioSystem.NOT_SPECIFIED.toFloat()
        override fun getLineInfo(): DataLine.Info = DataLine.Info(SourceDataLine::class.java, audioFormat)
        override fun getControls(): Array<Control> = emptyArray()
        override fun isControlSupported(control: Control.Type): Boolean = false
        override fun getControl(control: Control.Type): Control = throw IllegalArgumentException()
        override fun addLineListener(listener: LineListener) = Unit
        override fun removeLineListener(listener: LineListener) = Unit
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val FRAME_BYTES = 2

        fun sample(index: Int): Int = (12_000 * sin(2 * PI * 440 * index / SAMPLE_RATE)).roundToInt()
    }
}
