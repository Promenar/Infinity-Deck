package com.promenar.infinity.desktop

import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.DesktopPlatformPaths
import com.promenar.infinity.recording.RecordingAudioSource
import com.promenar.infinity.recording.RecordingScreenState
import com.promenar.infinity.recording.toActivitySnapshot
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopRecordingMaintenanceGateTest {
    @TempDir
    lateinit var temporary: Path

    @Test
    fun `录音活动快照独立映射采集与处理状态`() {
        val idle = RecordingScreenState(ready = true)
        val idleSnapshot = idle.toActivitySnapshot()
        assertFalse(idleSnapshot.isCapturing)
        assertFalse(idleSnapshot.isProcessing)
        assertFalse(idleSnapshot.hasActiveMutation)

        for ((field, state) in listOf(
            "activeId" to idle.copy(activeId = "recording"),
            "opening" to idle.copy(opening = true),
        )) {
            val snapshot = state.toActivitySnapshot()
            assertTrue(snapshot.isCapturing, field)
            assertFalse(snapshot.isProcessing, field)
            assertTrue(snapshot.hasActiveMutation, field)
        }

        for ((field, state) in listOf(
            "recognizingId" to idle.copy(recognizingId = "recording"),
            "organizingId" to idle.copy(organizingId = "recording"),
            "refiningId" to idle.copy(refiningId = "recording"),
            "speakerAnalysisId" to idle.copy(speakerAnalysisId = "recording"),
        )) {
            val snapshot = state.toActivitySnapshot()
            assertFalse(snapshot.isCapturing, field)
            assertTrue(snapshot.isProcessing, field)
            assertTrue(snapshot.hasActiveMutation, field)
        }
    }

    @Test
    fun `空闲时维护租约互斥并阻止旧控制器启动录音`() = runBlocking<Unit> {
        val source = SyntheticAudioSource()
        openRuntime(source).use { runtime ->
            val original = runtime.recordingController
            withTimeout(15_000L) { original.state.first { it.ready } }
            assertFalse(runtime.currentActivity().hasActiveMutation)

            val lease = runtime.acquireMaintenanceLease("restore")
            assertThrows(IllegalStateException::class.java) {
                runBlocking { runtime.acquireMaintenanceLease("concurrent") }
            }
            assertSame(original, runtime.recordingController)

            original.capture(null) {}
            // 为错误启动留出有界观察时间，验证异步采集命令没有生效。
            assertNull(withTimeoutOrNull(300L) { source.starts.first { it > 0 } })
            assertEquals(0, source.starts.value)
            assertFalse(runtime.currentActivity().hasActiveMutation)

            lease.release()
            assertNotSame(original, runtime.recordingController)
            assertTrue(runtime.recordingController.state.value.ready)
        }
    }

    @Test
    fun `活跃录音拦截维护与还原并可在结束后获取租约`() = runBlocking<Unit> {
        val source = SyntheticAudioSource()
        openRuntime(source).use { runtime ->
            val recording = runtime.recordingController
            withTimeout(15_000L) { recording.state.first { it.ready } }
            recording.capture(null) {}
            val capturing = withTimeout(15_000L) {
                runtime.activity.first { it.isCapturing && it.activeId != null }
            }
            withTimeout(15_000L) { source.starts.first { it > 0 } }

            val leaseFailure = assertThrows(IllegalStateException::class.java) {
                runBlocking { runtime.acquireMaintenanceLease("restore") }
            }
            assertTrue(leaseFailure.message.orEmpty().contains("请先结束录音或转写"))

            val pauseFailure = assertThrows(IllegalStateException::class.java) {
                runBlocking { runtime.pauseRecordingForRestore() }
            }
            assertTrue(pauseFailure.message.orEmpty().contains("请先结束录音或转写"))
            assertSame(recording, runtime.recordingController)
            assertTrue(runtime.currentActivity().isCapturing)
            assertEquals(capturing.activeId, runtime.currentActivity().activeId)
            assertFalse(source.isStopped)

            recording.finish {}
            withTimeout(15_000L) { runtime.activity.first { !it.hasActiveMutation } }
            assertTrue(source.isStopped)
            runtime.acquireMaintenanceLease("restore").release()
            assertNotSame(recording, runtime.recordingController)
            assertTrue(runtime.recordingController.state.value.ready)
        }
    }

    @Test
    fun `维护租约重复释放或关闭只重载一次控制器`() = runBlocking<Unit> {
        val opens = AtomicInteger()
        openRuntime(opens = opens).use { runtime ->
            val original = runtime.recordingController
            withTimeout(15_000L) { original.state.first { it.ready } }
            assertEquals(1, opens.get())

            val released = runtime.acquireMaintenanceLease("restore")
            released.release()
            val afterRelease = runtime.recordingController
            assertNotSame(original, afterRelease)
            assertTrue(afterRelease.state.value.ready)
            assertEquals(2, opens.get())

            repeat(2) {
                released.release()
                assertSame(afterRelease, runtime.recordingController)
                released.close()
                assertSame(afterRelease, runtime.recordingController)
                assertEquals(2, opens.get())
            }

            val closed = runtime.acquireMaintenanceLease("restore")
            closed.close()
            val afterClose = runtime.recordingController
            assertNotSame(afterRelease, afterClose)
            assertTrue(afterClose.state.value.ready)
            assertEquals(3, opens.get())

            repeat(2) {
                closed.close()
                assertSame(afterClose, runtime.recordingController)
                assertEquals(3, opens.get())
            }
        }
    }

    @Test
    fun `录音活动驱动保活断言和托盘状态并在结束后复位`() = runBlocking<Unit> {
        val source = SyntheticAudioSource()
        openRuntime(source).use { runtime ->
            val recording = runtime.recordingController
            withTimeout(15_000L) { recording.state.first { it.ready } }
            val port = FakeNativeKeepAlivePort()
            DesktopKeepAliveController(
                sessionsFlow = flowOf(emptyMap()),
                jobsFlow = flowOf(emptyList()),
                schedulesFlow = flowOf(emptyList()),
                recordingActiveFlow = runtime.activity.map { it.hasActiveMutation }.distinctUntilChanged(),
                languageTagFlow = flowOf("zh-CN"),
                notificationsEnabled = { false },
                port = port,
                enableNativeTray = true,
            ).use { controller ->
                controller.start()
                withTimeout(15_000L) { port.statusLevel.first { it == MacChromeBridge.STATUS_IDLE } }
                val idle = controller.snapshot.value
                assertFalse(idle.isRecording)
                assertFalse(idle.hasActiveWork)
                assertFalse(idle.keepAliveAsserted)
                assertEquals(MacChromeBridge.STATUS_IDLE, idle.trayStatusLevel)
                assertEquals(false, port.keepAliveActive.value)

                recording.capture(null) {}
                val running = withTimeout(15_000L) { controller.snapshot.first { it.isRecording } }
                withTimeout(15_000L) { source.starts.first { it > 0 } }
                assertTrue(running.hasActiveWork)
                assertTrue(running.keepAliveAsserted)
                assertEquals(MacChromeBridge.STATUS_RUNNING, running.trayStatusLevel)
                withTimeout(15_000L) { port.statusLevel.first { it == MacChromeBridge.STATUS_RUNNING } }
                assertEquals(true, port.keepAliveActive.value)

                recording.finish {}
                val finished = withTimeout(15_000L) { controller.snapshot.first { !it.isRecording } }
                assertFalse(finished.hasActiveWork)
                assertFalse(finished.keepAliveAsserted)
                assertEquals(MacChromeBridge.STATUS_IDLE, finished.trayStatusLevel)
                withTimeout(15_000L) { port.statusLevel.first { it == MacChromeBridge.STATUS_IDLE } }
                assertEquals(false, port.keepAliveActive.value)
            }
        }
    }

    private fun openRuntime(
        source: SyntheticAudioSource = SyntheticAudioSource(),
        opens: AtomicInteger = AtomicInteger(),
    ): DesktopWave4StoryAndRecordingRuntime {
        val paths = DesktopPlatformPaths(DesktopAppPaths.fromBaseDir(temporary.toFile()))
        val preferences = DesktopKeyValueStoreFactory(paths.prefsDir)
        val assets = DesktopPlatformAssets()
        return DesktopWave4StoryAndRecordingRuntime.open(paths, preferences, assets) {
            opens.incrementAndGet()
            DesktopRecordingRuntime(paths, preferences, assets, captureSource = { source })
        }
    }

    private class SyntheticAudioSource : RecordingAudioSource {
        val starts = MutableStateFlow(0)
        private val stopped = CountDownLatch(1)
        val isStopped get() = stopped.count == 0L

        override fun start() {
            starts.update { it + 1 }
        }

        override fun read(buffer: ShortArray): Int {
            // 短暂等待模拟持续的 PCM 输入，停止时立即唤醒读取线程。
            if (stopped.await(10L, TimeUnit.MILLISECONDS)) return -1
            val count = minOf(buffer.size, 160)
            buffer.fill(0, 0, count)
            return count
        }

        override fun stop() {
            stopped.countDown()
        }
    }

    private class FakeNativeKeepAlivePort : DesktopNativeKeepAlivePort {
        val statusLevel = MutableStateFlow<Int?>(null)
        val keepAliveActive = MutableStateFlow<Boolean?>(null)

        override fun setKeepAliveActive(active: Boolean, reason: String) {
            keepAliveActive.value = active
        }

        override fun updateStatusItem(
            statusLevel: Int,
            summary: String,
            metrics: String,
            screensaverLabel: String,
            showLabel: String,
            newChatLabel: String,
            backgroundLabel: String,
            quitLabel: String,
        ) {
            this.statusLevel.value = statusLevel
        }

        override fun removeStatusItem() = Unit

        override fun waitHostEvent(timeoutMs: Int): String? {
            Thread.sleep(timeoutMs.toLong())
            return null
        }

        override fun requestNotificationPermission() = Unit
        override fun postNotification(identifier: String, title: String, body: String, sessionId: String) = Unit
        override fun setLaunchAtLogin(enabled: Boolean): Boolean = false
        override fun isLaunchAtLoginEnabled(): Boolean = false
    }
}
