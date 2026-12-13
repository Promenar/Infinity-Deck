package com.promenar.infinity.recording

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine

internal data class DesktopAudioInputDevice(val name: String, val description: String)

internal class DesktopAudioCaptureSource(private val deviceName: String? = null) : RecordingAudioSource, AutoCloseable {
    @Volatile private var line: TargetDataLine? = null
    private val readLock = Any()
    private var pcmBytes = ByteArray(0)

    @Synchronized
    override fun start() {
        check(line == null) { "录音输入已启动" }
        val input = if (deviceName == null) {
            AudioSystem.getTargetDataLine(FORMAT)
        } else {
            val device = AudioSystem.getMixerInfo().firstOrNull {
                it.name == deviceName && AudioSystem.getMixer(it).isLineSupported(LINE_INFO)
            } ?: throw IllegalArgumentException("找不到支持 16 kHz 单声道录音的指定设备")
            AudioSystem.getTargetDataLine(FORMAT, device)
        }
        try {
            input.open(FORMAT)
            input.start()
            line = input
        } catch (failure: Throwable) {
            runCatching { input.close() }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    override fun read(buffer: ShortArray): Int = synchronized(readLock) {
        val input = line ?: return@synchronized -1
        if (buffer.isEmpty()) return@synchronized 0
        val bytes = Math.multiplyExact(buffer.size, 2)
        if (pcmBytes.size < bytes) pcmBytes = ByteArray(bytes)
        val count = input.read(pcmBytes, 0, bytes)
        if (count < 0) return@synchronized count
        val samples = count / 2
        repeat(samples) { index ->
            val low = pcmBytes[index * 2].toInt() and 0xff
            val high = pcmBytes[index * 2 + 1].toInt() shl 8
            buffer[index] = (high or low).toShort()
        }
        samples
    }

    @Synchronized
    override fun stop() {
        val input = line ?: return
        line = null
        try {
            input.stop()
            // 丢弃未交付的帧，并解除另一个线程的阻塞读取。
            input.flush()
        } finally {
            input.close()
        }
    }

    override fun close() = stop()

    companion object {
        private val FORMAT = AudioFormat(16_000f, 16, 1, true, false)
        private val LINE_INFO = DataLine.Info(TargetDataLine::class.java, FORMAT)

        fun listInputDevices(): List<DesktopAudioInputDevice> = AudioSystem.getMixerInfo().mapNotNull { info ->
            val supported = runCatching { AudioSystem.getMixer(info).isLineSupported(LINE_INFO) }.getOrDefault(false)
            if (supported) DesktopAudioInputDevice(info.name, info.description) else null
        }
    }
}
