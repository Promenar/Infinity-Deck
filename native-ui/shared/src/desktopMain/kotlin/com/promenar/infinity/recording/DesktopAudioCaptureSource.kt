package com.promenar.infinity.recording

import com.promenar.infinity.desktop.nativebridge.MacAudioBridge
import com.promenar.infinity.desktop.nativebridge.MacAudioCaptureBackend
import com.promenar.infinity.desktop.nativebridge.MacAudioCaptureListener
import com.promenar.infinity.desktop.nativebridge.MacMicrophoneAuthStatus
import java.io.IOException
import java.util.concurrent.locks.ReentrantLock
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.withLock

data class DesktopAudioInputDevice(
    val name: String,
    val description: String,
    val id: String = name,
    val isDefault: Boolean = false,
)

class DesktopMicrophonePermissionDeniedException(
    val status: MacMicrophoneAuthStatus,
    message: String,
) : IllegalStateException(message)

internal class DesktopAudioCaptureSource(
    private val deviceName: String?,
    private val macBackend: MacAudioCaptureBackend?,
) : RecordingAudioSource, AutoCloseable {
    /** 默认使用系统输入，macOS 也接受设备列表提供的稳定 ID。 */
    constructor(deviceName: String? = null) : this(deviceName, availableMacBackend())

    @Volatile private var active: ActiveCapture? = null

    @Synchronized
    override fun start() {
        check(active == null) { "录音输入已启动" }
        val source = macBackend?.let { MacAudioCaptureSource(it, deviceName) }
            ?: JavaSoundCaptureSource(deviceName)
        val capture = ActiveCapture(source, if (macBackend == null) "Java Sound" else "AVFoundation")
        source.start()
        active = capture
    }

    override fun read(buffer: ShortArray): Int {
        val capture = active ?: return -1
        val count = capture.source.read(buffer)
        if (active !== capture) return -1
        if (count > 0) capture.diagnose(buffer, count)
        return count
    }

    @Synchronized
    override fun stop() {
        val capture = active ?: return
        active = null
        capture.source.stop()
    }

    override fun close() = stop()

    private class ActiveCapture(val source: RecordingAudioSource, private val backendName: String) {
        private var zeroSamples = 0

        @Synchronized
        fun diagnose(samples: ShortArray, count: Int) {
            // 精确全零可能来自静音设备。只记录诊断，保留 PCM 与录音时长。
            var reachedThreshold = false
            for (index in 0 until count) {
                if (samples[index].toInt() != 0) {
                    zeroSamples = 0
                } else if (zeroSamples < ZERO_DIAGNOSTIC_SAMPLES) {
                    zeroSamples++
                    if (zeroSamples == ZERO_DIAGNOSTIC_SAMPLES) reachedThreshold = true
                }
            }
            if (reachedThreshold) {
                logger.log(System.Logger.Level.WARNING, "录音输入（$backendName）连续 3 秒收到全零 PCM，请检查麦克风静音和输入音量。")
            }
        }
    }

    companion object {
        private const val ZERO_DIAGNOSTIC_SAMPLES = RecordingCapturePolicy.SAMPLE_RATE * 3
        private val logger = System.getLogger(DesktopAudioCaptureSource::class.java.name)

        private fun availableMacBackend(): MacAudioCaptureBackend? =
            MacAudioBridge.takeIf { it.isAvailable }

        @JvmStatic
        fun microphoneAuthorizationStatus(): MacMicrophoneAuthStatus = MacAudioBridge.authorizationStatus()

        /** 可能等待系统授权提示，在 IO 线程调用。 */
        @JvmStatic
        fun requestMicrophoneAuthorization(): Boolean = MacAudioBridge.requestAuthorization()

        @JvmStatic
        fun openMicrophonePrivacySettings(): Boolean = MacAudioBridge.openMicrophonePrivacySettings()

        @JvmStatic
        fun listInputDevices(): List<DesktopAudioInputDevice> =
            availableMacBackend()?.listInputDevices() ?: JavaSoundCaptureSource.listInputDevices()
    }
}

private class MacAudioCaptureSource(
    private val backend: MacAudioCaptureBackend,
    private val deviceName: String?,
) : RecordingAudioSource {
    private val pcm = MacPcmBuffer()
    private var handle = 0L

    override fun start() {
        val status = resolveMicrophoneAuthorization()
        if (status != MacMicrophoneAuthStatus.AUTHORIZED) throw permissionDenied(status)

        val deviceId = deviceName?.let { selected ->
            val devices = backend.listInputDevices()
            (devices.firstOrNull { it.id == selected } ?: devices.firstOrNull { it.name == selected })?.id
                ?: throw IllegalArgumentException("找不到指定的 macOS 录音输入设备")
        }
        handle = backend.startCapture(deviceId, pcm)
        if (handle == 0L) {
            // 设备打开前原生侧会再次检查权限，覆盖请求后权限发生变化的情况。
            val current = backend.authorizationStatus()
            if (current != MacMicrophoneAuthStatus.AUTHORIZED) throw permissionDenied(current)
            throw pcm.startFailure()
        }
    }

    private fun resolveMicrophoneAuthorization(): MacMicrophoneAuthStatus {
        val status = backend.authorizationStatus()
        if (status != MacMicrophoneAuthStatus.NOT_DETERMINED) return status
        if (backend.requestAuthorization()) return MacMicrophoneAuthStatus.AUTHORIZED
        return backend.authorizationStatus()
    }

    private fun permissionDenied(status: MacMicrophoneAuthStatus): DesktopMicrophonePermissionDeniedException {
        val message = when (status) {
            MacMicrophoneAuthStatus.DENIED -> "麦克风权限已拒绝，请在系统设置中允许访问麦克风。"
            MacMicrophoneAuthStatus.RESTRICTED -> "系统限制了麦克风访问。"
            MacMicrophoneAuthStatus.NOT_DETERMINED -> "麦克风授权尚未完成。"
            else -> "无法获取 macOS 麦克风权限。"
        }
        return DesktopMicrophonePermissionDeniedException(status, message)
    }

    override fun read(buffer: ShortArray): Int = pcm.read(buffer)

    override fun stop() {
        // 先唤醒读取线程，再等待 AVFoundation 停止和排空回调。
        pcm.close()
        val current = handle
        handle = 0L
        if (current != 0L) backend.stopCapture(current)
    }
}

private class MacPcmBuffer : MacAudioCaptureListener {
    private val lock = ReentrantLock()
    private val ready = lock.newCondition()
    private val chunks = ArrayDeque<ShortArray>()
    private var headOffset = 0
    private var pendingSamples = 0
    private var closed = false
    private var failure: IOException? = null

    override fun onPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        lock.withLock {
            if (closed || failure != null) return
            if (samples.size > CAPACITY - pendingSamples) {
                fail("麦克风输入积压超过缓冲区容量，录音已中断。")
            } else {
                chunks.addLast(samples)
                pendingSamples += samples.size
                ready.signalAll()
            }
        }
    }

    override fun onError(message: String) = lock.withLock {
        if (closed || failure != null) return@withLock
        fail(message)
    }

    fun startFailure(): IOException = lock.withLock {
        failure ?: IOException("无法启动 macOS 麦克风采集")
    }

    fun read(buffer: ShortArray): Int = lock.withLock {
        while (!closed && failure == null && pendingSamples == 0 && buffer.isNotEmpty()) ready.await()
        if (closed) return -1
        failure?.let { throw it }
        val count = minOf(buffer.size, pendingSamples)
        var copied = 0
        while (copied < count) {
            val chunk = chunks.first()
            val size = minOf(count - copied, chunk.size - headOffset)
            chunk.copyInto(buffer, copied, headOffset, headOffset + size)
            copied += size
            headOffset += size
            if (headOffset == chunk.size) {
                chunks.removeFirst()
                headOffset = 0
            }
        }
        pendingSamples -= count
        count
    }

    fun close() = lock.withLock {
        closed = true
        clear()
        ready.signalAll()
    }

    private fun fail(message: String) {
        failure = IOException(message)
        clear()
        ready.signalAll()
    }

    private fun clear() {
        chunks.clear()
        headOffset = 0
        pendingSamples = 0
    }

    private companion object {
        const val CAPACITY = RecordingCapturePolicy.SAMPLE_RATE * 2
    }
}

private class JavaSoundCaptureSource(private val deviceName: String?) : RecordingAudioSource {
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

    companion object {
        private val FORMAT = AudioFormat(RecordingCapturePolicy.SAMPLE_RATE.toFloat(), 16, 1, true, false)
        private val LINE_INFO = DataLine.Info(TargetDataLine::class.java, FORMAT)

        fun listInputDevices(): List<DesktopAudioInputDevice> = AudioSystem.getMixerInfo().mapNotNull { info ->
            val supported = runCatching { AudioSystem.getMixer(info).isLineSupported(LINE_INFO) }.getOrDefault(false)
            if (supported) DesktopAudioInputDevice(info.name, info.description) else null
        }
    }
}
