package com.promenar.infinity.recording

import com.promenar.infinity.desktop.nativebridge.MacAudioPlaybackBridge
import java.io.EOFException
import java.io.File
import java.io.IOException
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.math.roundToInt

internal interface DesktopAudioPlaybackBackend : AutoCloseable {
    fun open(file: File)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun stop()
    fun setPlaybackSpeed(speed: Float)
    fun playbackSpeed(): Float
    fun currentPositionMs(): Long
    fun durationMs(): Long
    fun isPlaying(): Boolean
    override fun close()
}

/** 由 macOS 原生流式解码与保调变速引擎驱动播放。 */
internal class MacNativeAudioPlaybackBackend : DesktopAudioPlaybackBackend {
    private var handle = 0L
    private var speed = 1.0f

    @Synchronized
    override fun open(file: File) {
        close()
        val next = MacAudioPlaybackBridge.open(file.absolutePath)
        check(next != 0L) { "无法创建 macOS 音频播放会话" }
        try {
            MacAudioPlaybackBridge.setRate(next, speed)
            handle = next
        } catch (failure: Throwable) {
            runCatching { MacAudioPlaybackBridge.close(next) }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    @Synchronized
    override fun play() {
        if (handle != 0L) MacAudioPlaybackBridge.play(handle)
    }

    @Synchronized
    override fun pause() {
        if (handle != 0L) MacAudioPlaybackBridge.pause(handle)
    }

    @Synchronized
    override fun seekTo(positionMs: Long) {
        if (handle != 0L) MacAudioPlaybackBridge.seekTo(handle, positionMs)
    }

    @Synchronized
    override fun stop() {
        if (handle != 0L) MacAudioPlaybackBridge.stop(handle)
    }

    @Synchronized
    override fun setPlaybackSpeed(speed: Float) {
        val normalized = normalizeRecordingPlaybackSpeed(speed)
        if (handle != 0L) MacAudioPlaybackBridge.setRate(handle, normalized)
        this.speed = normalized
    }

    @Synchronized
    override fun playbackSpeed(): Float = speed

    @Synchronized
    override fun currentPositionMs(): Long =
        if (handle != 0L) MacAudioPlaybackBridge.currentPositionMs(handle) else 0L

    @Synchronized
    override fun durationMs(): Long =
        if (handle != 0L) MacAudioPlaybackBridge.durationMs(handle) else 0L

    @Synchronized
    override fun isPlaying(): Boolean =
        handle != 0L && MacAudioPlaybackBridge.isPlaying(handle)

    @Synchronized
    override fun close() {
        val current = handle
        handle = 0L
        MacAudioPlaybackBridge.close(current)
    }
}

/** Java Sound 回退路径，每次最多读取与输出一块 PCM，并按源帧维护时间轴。 */
internal class StreamingSourceDataLineBackend(
    private val lineFactory: (AudioFormat) -> SourceDataLine = AudioSystem::getSourceDataLine,
) : DesktopAudioPlaybackBackend {
    private var sourceFile: File? = null
    private var line: SourceDataLine? = null
    private var totalFrames = 0L
    private var positionFrames = 0L
    private var speed = 1.0f
    private var activeRun: PlaybackRun? = null

    private class PlaybackRun(
        val startFrame: Long,
        val lineStartFrame: Long,
        val speed: Float,
    ) {
        lateinit var thread: Thread
        @Volatile var cancelled = false
        @Volatile var completed = false
        @Volatile var failure: Throwable? = null
    }

    @Synchronized
    override fun open(file: File) {
        close()
        val (format, frames) = openPcmStream(file).use { input ->
            require(input.frameLength >= 0L) { "无法确定音频总帧数" }
            input.format to input.frameLength
        }
        val next = lineFactory(format)
        try {
            next.open(format, BLOCK_FRAMES * format.frameSize)
            sourceFile = file.absoluteFile
            totalFrames = frames
            line = next
        } catch (failure: Throwable) {
            runCatching { next.close() }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    @Synchronized
    override fun play() {
        val file = sourceFile ?: return
        val currentLine = line ?: return
        if (activeRun?.thread?.isAlive == true || totalFrames == 0L) return
        pause()
        if (positionFrames >= totalFrames) positionFrames = 0L

        val run = PlaybackRun(positionFrames, currentLine.longFramePosition, speed)
        run.thread = Thread({ stream(file, currentLine, run) }, "infinity-audio-playback").apply {
            isDaemon = true
        }
        activeRun = run
        try {
            currentLine.start()
            run.thread.start()
        } catch (failure: Throwable) {
            activeRun = null
            runCatching { currentLine.stop() }.onFailure(failure::addSuppressed)
            runCatching { currentLine.flush() }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    @Synchronized
    override fun pause() {
        val run = activeRun ?: return
        val currentLine = checkNotNull(line)
        run.cancelled = true
        // 先停止音频行，按已实际播放的帧保存位置，再丢弃待播数据并等待补流退出。
        try {
            currentLine.stop()
            positionFrames = sourcePosition(run, currentLine)
        } finally {
            try {
                currentLine.flush()
            } finally {
                joinStreamThread(run.thread)
                activeRun = null
                // 清除停止请求与最后一次写入之间可能残留的数据。
                currentLine.flush()
            }
        }
    }

    @Synchronized
    override fun seekTo(positionMs: Long) {
        val currentLine = line ?: return
        val resume = activeRun?.thread?.isAlive == true
        pause()
        val rate = currentLine.format.frameRate.toDouble()
        positionFrames = (positionMs.coerceAtLeast(0L) * rate / 1_000.0)
            .toLong().coerceIn(0L, totalFrames)
        if (resume && positionFrames < totalFrames) play()
    }

    @Synchronized
    override fun stop() {
        pause()
        positionFrames = 0L
    }

    @Synchronized
    override fun setPlaybackSpeed(speed: Float) {
        val normalized = normalizeRecordingPlaybackSpeed(speed)
        if (normalized == this.speed) return
        val resume = activeRun?.thread?.isAlive == true
        pause()
        this.speed = normalized
        if (resume && positionFrames < totalFrames) play()
    }

    @Synchronized
    override fun playbackSpeed(): Float = speed

    @Synchronized
    override fun currentPositionMs(): Long {
        reportStreamFailure()
        val currentLine = line ?: return 0L
        val frames = activeRun?.let { sourcePosition(it, currentLine) } ?: positionFrames
        return milliseconds(frames, currentLine.format)
    }

    @Synchronized
    override fun durationMs(): Long {
        reportStreamFailure()
        val currentLine = line ?: return 0L
        return milliseconds(totalFrames, currentLine.format)
    }

    @Synchronized
    override fun isPlaying(): Boolean {
        reportStreamFailure()
        return activeRun?.thread?.isAlive == true
    }

    @Synchronized
    override fun close() {
        val currentLine = line
        try {
            pause()
        } finally {
            line = null
            sourceFile = null
            totalFrames = 0L
            positionFrames = 0L
            currentLine?.close()
        }
    }

    private fun sourcePosition(run: PlaybackRun, currentLine: SourceDataLine): Long {
        if (run.completed) return totalFrames
        val playedFrames = (currentLine.longFramePosition - run.lineStartFrame).coerceAtLeast(0L)
        val sourceFrames = (playedFrames * run.speed.toDouble()).toLong()
        return (run.startFrame + sourceFrames).coerceIn(run.startFrame, totalFrames)
    }

    private fun milliseconds(frames: Long, format: AudioFormat): Long =
        (frames * 1_000.0 / format.frameRate).toLong()

    private fun reportStreamFailure() {
        val run = activeRun ?: return
        val failure = run.failure ?: return
        run.failure = null
        throw failure
    }

    // 流线程不获取后端监视器，控制线程可安全等待其退出。
    private fun stream(file: File, currentLine: SourceDataLine, run: PlaybackRun) {
        try {
            openPcmStream(file).use { input ->
                if (!input.format.matches(currentLine.format)) {
                    throw IOException("播放期间音频格式发生变化")
                }
                skipToFrame(input, run)
                if (!run.cancelled) {
                    if (run.speed == 1.0f) {
                        writeOriginal(input, currentLine, run)
                    } else {
                        writeResampled(input, currentLine, run)
                    }
                }
            }
            if (!run.cancelled) {
                currentLine.drain()
                if (!run.cancelled) run.completed = true
            }
        } catch (failure: Throwable) {
            if (!run.cancelled) run.failure = failure
        } finally {
            if (!run.cancelled) {
                runCatching { currentLine.stop() }.onFailure { failure ->
                    if (run.failure == null) run.failure = failure
                }
            }
        }
    }

    private fun writeOriginal(input: AudioInputStream, currentLine: SourceDataLine, run: PlaybackRun) {
        val buffer = ByteArray(BLOCK_FRAMES * input.format.frameSize)
        while (!run.cancelled) {
            val count = input.read(buffer)
            if (count < 0) return
            writeBlock(currentLine, run, buffer, count)
        }
    }

    private fun skipToFrame(input: AudioInputStream, run: PlaybackRun) {
        val frameSize = input.format.frameSize
        var remaining = Math.multiplyExact(run.startFrame, frameSize.toLong())
        val scratch = ByteArray(BLOCK_FRAMES * frameSize)
        while (remaining > 0L && !run.cancelled) {
            val skipped = input.skip(minOf(remaining, scratch.size.toLong()))
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val count = input.read(scratch, 0, minOf(remaining, scratch.size.toLong()).toInt())
                if (count < 0) throw EOFException("音频在定位目标之前结束")
                remaining -= count
            }
        }
    }

    private fun writeResampled(input: AudioInputStream, currentLine: SourceDataLine, run: PlaybackRun) {
        val frameSize = input.format.frameSize
        val reader = PcmFrameReader(input)
        var left = ByteArray(frameSize)
        var right = ByteArray(frameSize)
        val output = ByteArray(BLOCK_FRAMES * frameSize)
        var hasLeft = reader.readFrame(left)
        var hasRight = hasLeft && reader.readFrame(right)
        var fraction = 0.0

        // 保留相邻源帧和小数相位，跨块插值时延续同一时间轴，末帧沿用自身采样值。
        while (hasLeft && !run.cancelled) {
            var offset = 0
            while (hasLeft && offset < output.size && !run.cancelled) {
                for (channelOffset in 0 until frameSize step 2) {
                    val first = pcmSample(left, channelOffset)
                    val second = if (hasRight) pcmSample(right, channelOffset) else first
                    val sample = (first + (second - first) * fraction).roundToInt()
                    output[offset + channelOffset] = sample.toByte()
                    output[offset + channelOffset + 1] = (sample shr 8).toByte()
                }
                offset += frameSize
                fraction += run.speed.toDouble()
                while (fraction >= 1.0 && hasLeft) {
                    fraction -= 1.0
                    hasLeft = hasRight
                    if (hasLeft) {
                        val previous = left
                        left = right
                        right = previous
                        hasRight = reader.readFrame(right)
                    }
                }
            }
            writeBlock(currentLine, run, output, offset)
        }
    }

    private fun pcmSample(frame: ByteArray, offset: Int): Int =
        (frame[offset].toInt() and 0xff) or (frame[offset + 1].toInt() shl 8)

    private fun writeBlock(currentLine: SourceDataLine, run: PlaybackRun, data: ByteArray, size: Int) {
        val frameSize = currentLine.format.frameSize
        var offset = 0
        while (offset < size && !run.cancelled) {
            // 仅提交当前缓冲区可接受的完整帧，使暂停时不会卡在等待缓冲空间的写入中。
            val available = minOf(size - offset, currentLine.available())
            val writable = available - available % frameSize
            if (writable > 0 && !run.cancelled) {
                offset += currentLine.write(data, offset, writable)
            }
            if (offset < size && !run.cancelled) Thread.sleep(5L)
        }
    }

    private fun joinStreamThread(thread: Thread) {
        var interrupted = false
        while (thread.isAlive) {
            try {
                thread.join()
            } catch (_: InterruptedException) {
                interrupted = true
            }
        }
        if (interrupted) Thread.currentThread().interrupt()
    }

    private class PcmFrameReader(private val input: AudioInputStream) {
        private val frameSize = input.format.frameSize
        private val buffer = ByteArray(BLOCK_FRAMES * frameSize)
        private var offset = 0
        private var limit = 0

        fun readFrame(frame: ByteArray): Boolean {
            while (offset >= limit) {
                limit = input.read(buffer)
                offset = 0
                if (limit < 0) return false
            }
            buffer.copyInto(frame, 0, offset, offset + frameSize)
            offset += frameSize
            return true
        }
    }

    private companion object {
        const val BLOCK_FRAMES = 4096

        /** 统一为小端 16 位有符号 PCM，便于对所有声道执行流式插值。 */
        fun openPcmStream(file: File): AudioInputStream {
            val source = AudioSystem.getAudioInputStream(file)
            try {
                val format = source.format
                require(format.sampleRate.isFinite() && format.sampleRate > 0f && format.channels > 0) {
                    "无效的音频采样率或声道数"
                }
                val pcm = AudioFormat(format.sampleRate, 16, format.channels, true, false)
                return if (format.matches(pcm)) source else AudioSystem.getAudioInputStream(pcm, source)
            } catch (failure: Throwable) {
                runCatching { source.close() }.onFailure(failure::addSuppressed)
                throw failure
            }
        }
    }
}

internal class DesktopAudioPlaybackPlayer internal constructor(
    private val backend: DesktopAudioPlaybackBackend,
) : RecordingAudioPlayer {
    constructor() : this(
        if (MacAudioPlaybackBridge.isAvailable) MacNativeAudioPlaybackBackend()
        else StreamingSourceDataLineBackend(),
    )

    override fun open(wavFile: File) = backend.open(wavFile)
    override fun play() = backend.play()
    override fun pause() = backend.pause()
    override fun seekTo(positionMs: Long) = backend.seekTo(positionMs)
    override fun stop() = backend.stop()
    override fun setPlaybackSpeed(speed: Float) = backend.setPlaybackSpeed(speed)
    override fun playbackSpeed(): Float = backend.playbackSpeed()
    override fun currentPositionMs(): Long = backend.currentPositionMs()
    override fun durationMs(): Long = backend.durationMs()
    override fun isPlaying(): Boolean = backend.isPlaying()
    override fun close() = backend.close()
}
