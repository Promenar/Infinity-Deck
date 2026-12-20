package com.promenar.infinity.recording

import com.promenar.infinity.desktop.nativebridge.MacAudioBridge
import com.promenar.infinity.desktop.nativebridge.MacAudioCaptureBackend
import com.promenar.infinity.desktop.nativebridge.MacAudioCaptureListener
import com.promenar.infinity.desktop.nativebridge.MacMicrophoneAuthStatus
import java.io.IOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DesktopAudioCaptureSourceTest {
    @Test
    fun `拒绝或限制访问时不申请也不开启设备`() {
        for (status in listOf(MacMicrophoneAuthStatus.DENIED, MacMicrophoneAuthStatus.RESTRICTED)) {
            val backend = FakeMacAudioBackend(status)
            DesktopAudioCaptureSource(null, backend).use { source ->
                val failure = assertThrows(DesktopMicrophonePermissionDeniedException::class.java) {
                    source.start()
                }
                assertEquals(status, failure.status)
                assertEquals(0, backend.requests)
                assertEquals(0, backend.starts)
            }
        }
    }

    @Test
    fun `首次申请被拒后报告实际权限且可在授权后重试`() {
        val backend = FakeMacAudioBackend(MacMicrophoneAuthStatus.NOT_DETERMINED)
        DesktopAudioCaptureSource(null, backend).use { source ->
            val failure = assertThrows(DesktopMicrophonePermissionDeniedException::class.java) {
                source.start()
            }
            assertEquals(MacMicrophoneAuthStatus.DENIED, failure.status)
            assertEquals(1, backend.requests)
            assertEquals(0, backend.starts)

            backend.status = MacMicrophoneAuthStatus.AUTHORIZED
            source.start()
            assertEquals(1, backend.starts)
        }
    }

    @Test
    fun `按顺序跨回调读取 PCM 且保留上一块的余量`() {
        val backend = FakeMacAudioBackend(MacMicrophoneAuthStatus.NOT_DETERMINED, grant = true)
        DesktopAudioCaptureSource(null, backend).use { source ->
            source.start()
            assertEquals(1, backend.requests)
            backend.listener.onPcm(shortArrayOf(-32768, 0, 32767))
            backend.listener.onPcm(shortArrayOf(256, -256))

            val first = ShortArray(2)
            assertEquals(2, source.read(first))
            assertArrayEquals(shortArrayOf(-32768, 0), first)

            val second = ShortArray(4)
            assertEquals(3, source.read(second))
            assertArrayEquals(shortArrayOf(32767, 256, -256, 0), second)
        }
    }

    @Test
    fun `停止和关闭均唤醒读取并且只释放当前会话一次`() {
        val backend = FakeMacAudioBackend()
        DesktopAudioCaptureSource(null, backend).use { source ->
            source.start()
            val previousListener = backend.listener
            withBlockedRead(source) { read ->
                backend.onStop = { assertEquals(-1, read.get(3, TimeUnit.SECONDS)) }
                source.stop()
            }
            source.stop()
            assertEquals(1, backend.stops)

            source.start()
            previousListener.onPcm(shortArrayOf(10))
            withBlockedRead(source) { read ->
                backend.onStop = { assertEquals(-1, read.get(3, TimeUnit.SECONDS)) }
                source.close()
            }
            assertEquals(2, backend.stops)
        }
    }

    @Test
    fun `原生运行时错误唤醒读取并传递原因`() {
        val backend = FakeMacAudioBackend()
        DesktopAudioCaptureSource(null, backend).use { source ->
            source.start()
            withBlockedRead(source) { read ->
                backend.listener.onError("麦克风已断开")
                val failure = assertThrows(ExecutionException::class.java) { read.get(3, TimeUnit.SECONDS) }
                assertTrue(failure.cause is IOException)
                assertEquals("麦克风已断开", failure.cause?.message)
            }
        }
        assertEquals(1, backend.stops)
    }

    @Test
    fun `原生启动失败传递原因且不释放无效句柄`() {
        val backend = FakeMacAudioBackend(startError = "无法启动会话")
        DesktopAudioCaptureSource(null, backend).use { source ->
            val failure = assertThrows(IOException::class.java) { source.start() }
            assertEquals("无法启动会话", failure.message)
            assertEquals(-1, source.read(ShortArray(1)))
        }
        assertEquals(0, backend.stops)
    }

    @Test
    fun `有界缓冲区溢出时向读取端报告中断`() {
        val backend = FakeMacAudioBackend()
        DesktopAudioCaptureSource(null, backend).use { source ->
            source.start()
            backend.listener.onPcm(ShortArray(RecordingCapturePolicy.SAMPLE_RATE * 3))
            assertThrows(IOException::class.java) { source.read(ShortArray(1)) }
        }
    }

    @Test
    fun `映射原生设备元数据且支持按 ID 或既有名称选择`() {
        val devices = MacAudioBridge.decodeInputDevices(arrayOf(
            "id-b", "内置麦克风", "Apple Inc.", "1",
            "id-a", "外接 🎙", "", "0",
        ))
        assertEquals(listOf(
            DesktopAudioInputDevice("内置麦克风", "Apple Inc.", "id-b", true),
            DesktopAudioInputDevice("外接 🎙", "", "id-a"),
        ), devices)
        assertEquals(DesktopAudioInputDevice("旧设备", "设备描述", "旧设备", false),
            DesktopAudioInputDevice("旧设备", "设备描述"))

        val backend = FakeMacAudioBackend(devices = devices)
        for (selection in listOf("外接 🎙", "id-a")) {
            DesktopAudioCaptureSource(selection, backend).use { source ->
                source.start()
                assertEquals("id-a", backend.selectedId)
            }
        }
    }

    private fun withBlockedRead(
        source: DesktopAudioCaptureSource,
        action: (FutureTask<Int>) -> Unit,
    ) {
        val read = FutureTask<Int> { source.read(ShortArray(1)) }
        val reader = Thread(read, "desktop-audio-test-reader").apply {
            isDaemon = true
            start()
        }
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
            while (reader.state != Thread.State.WAITING && !read.isDone && System.nanoTime() < deadline) {
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1))
            }
            assertEquals(Thread.State.WAITING, reader.state)
            action(read)
        } finally {
            read.cancel(true)
        }
    }

    private class FakeMacAudioBackend(
        var status: MacMicrophoneAuthStatus = MacMicrophoneAuthStatus.AUTHORIZED,
        private val grant: Boolean = false,
        private val startError: String? = null,
        private val devices: List<DesktopAudioInputDevice> = emptyList(),
    ) : MacAudioCaptureBackend {
        var requests = 0
        var starts = 0
        var stops = 0
        var selectedId: String? = null
        var onStop: () -> Unit = {}
        lateinit var listener: MacAudioCaptureListener

        override fun authorizationStatus() = status

        override fun requestAuthorization(timeoutMs: Long): Boolean {
            requests++
            status = if (grant) MacMicrophoneAuthStatus.AUTHORIZED else MacMicrophoneAuthStatus.DENIED
            return grant
        }

        override fun listInputDevices() = devices

        override fun startCapture(deviceUniqueId: String?, listener: MacAudioCaptureListener): Long {
            starts++
            selectedId = deviceUniqueId
            this.listener = listener
            if (startError != null) {
                listener.onError(startError)
                return 0L
            }
            return 1L
        }

        override fun stopCapture(handle: Long) {
            assertEquals(1L, handle)
            onStop()
            stops++
        }
    }
}
