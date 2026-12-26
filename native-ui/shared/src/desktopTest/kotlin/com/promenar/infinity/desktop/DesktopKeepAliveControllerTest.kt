package com.promenar.infinity.desktop

import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobExitAction
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.jobs.BackgroundJobState
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopKeepAliveControllerTest {

    @TempDir
    lateinit var temporary: Path

    @Test
    fun `后台保活快照按生成、审批、任务与录音准确计算托盘角标等级与退出确认`() {
        val idle = computeKeepAliveSnapshot(emptyMap(), emptyList(), enabledSchedules = 2, isRecording = false)
        assertFalse(idle.hasActiveWork)
        assertFalse(idle.shouldConfirmQuit)
        assertFalse(idle.keepAliveAsserted)
        assertEquals(MacChromeBridge.STATUS_IDLE, idle.trayStatusLevel)
        assertEquals(2, idle.enabledSchedules)

        val running = computeKeepAliveSnapshot(
            sessions = mapOf("s1" to snapshot("s1", GenerationPhase.STREAMING)),
            jobs = listOf(job("j1", "s1", BackgroundJobState.RUNNING)),
            enabledSchedules = 0,
            isRecording = false,
        )
        assertEquals(1, running.activeGenerations)
        assertEquals(1, running.runningJobs)
        assertEquals(0, running.pendingApprovals)
        assertTrue(running.hasActiveWork)
        assertTrue(running.shouldConfirmQuit)
        assertTrue(running.keepAliveAsserted)
        assertEquals(MacChromeBridge.STATUS_RUNNING, running.trayStatusLevel)

        // 待审批优先级高于运行中（角标切琥珀色，即使无活跃生成也必须拦截误退出）
        val approval = computeKeepAliveSnapshot(
            sessions = mapOf(
                "s1" to snapshot("s1", GenerationPhase.STREAMING),
                "s2" to snapshot("s2", GenerationPhase.WAITING_APPROVAL),
            ),
            jobs = listOf(job("j1", "s1", BackgroundJobState.EXITED)),
            enabledSchedules = 1,
            isRecording = false,
        )
        assertEquals(1, approval.activeGenerations)
        assertEquals(1, approval.pendingApprovals)
        assertEquals(0, approval.runningJobs)
        assertTrue(approval.shouldConfirmQuit)
        assertEquals(MacChromeBridge.STATUS_APPROVAL, approval.trayStatusLevel)

        val recordingOnly = computeKeepAliveSnapshot(emptyMap(), emptyList(), enabledSchedules = 0, isRecording = true)
        assertTrue(recordingOnly.hasActiveWork)
        assertTrue(recordingOnly.keepAliveAsserted)
        assertTrue(recordingOnly.shouldConfirmQuit)
        assertEquals(MacChromeBridge.STATUS_RUNNING, recordingOnly.trayStatusLevel)
    }

    @Test
    fun `宿主托盘与通知事件指令解析覆盖全部合法路由与异常输入`() {
        assertEquals(DesktopHostCommand.StartScreensaver, parseDesktopHostCommand("screensaver_now"))
        assertEquals(DesktopHostCommand.ScreensaverWake, parseDesktopHostCommand("screensaver_wake"))
        assertEquals(DesktopHostCommand.ShowWindow, parseDesktopHostCommand("show"))
        assertEquals(DesktopHostCommand.NewChat, parseDesktopHostCommand(" new_chat "))
        assertEquals(DesktopHostCommand.OpenBackgroundSettings, parseDesktopHostCommand("background"))
        assertEquals(DesktopHostCommand.RequestQuit, parseDesktopHostCommand("quit"))
        assertEquals(DesktopHostCommand.OpenSession("sess-42"), parseDesktopHostCommand("open_session:sess-42"))
        assertEquals(DesktopHostCommand.ShowWindow, parseDesktopHostCommand("open_session:   "))
        assertNull(parseDesktopHostCommand(null))
        assertNull(parseDesktopHostCommand(""))
        assertNull(parseDesktopHostCommand("unknown_cmd"))
    }

    @Test
    fun `托盘菜单文案支持中英文、精简非零摘要与立即护屏快捷入口`() {
        val approval = DesktopKeepAliveSnapshot(activeGenerations = 1, runningJobs = 2, pendingApprovals = 1, keepAliveAsserted = true)
        val zh = formatDesktopTrayMenuText(approval, english = false)
        assertTrue("等待确认" in zh.summary)
        assertEquals("3 个任务运行中 · 1 项等待确认", zh.metrics)
        assertEquals("立即护屏", zh.screensaverLabel)
        assertEquals("退出 Infinity Deck", zh.quitLabel)

        val en = formatDesktopTrayMenuText(DesktopKeepAliveSnapshot(), english = true)
        assertTrue("Ready" in en.summary)
        assertEquals("", en.metrics)
        assertEquals("Start Screensaver", en.screensaverLabel)
        assertEquals("Quit Infinity Deck", en.quitLabel)
    }

    @Test
    fun `保活控制器在真实桌面图上同步托盘状态并转发原生宿主指令`() = runBlocking {
        val port = FakeNativeKeepAlivePort()
        val paths = DesktopAppPaths.fromBaseDir(temporary.resolve("graph").toFile())
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val controller = DesktopKeepAliveController(graph, port = port, enableNativeTray = true)
            try {
                controller.start()
                withTimeout(5_000) {
                    while (port.statusUpdates.isEmpty()) kotlinx.coroutines.delay(20)
                }
                assertTrue(port.notificationPermissionRequested.get())
                assertEquals(MacChromeBridge.STATUS_IDLE, port.statusUpdates.last().first)

                port.events.offer("open_session:sess-99")
                val cmd = withTimeout(5_000) { controller.commands.first() }
                assertEquals(DesktopHostCommand.OpenSession("sess-99"), cmd)

                port.events.offer("quit")
                val quit = withTimeout(5_000) { controller.commands.first() }
                assertEquals(DesktopHostCommand.RequestQuit, quit)
            } finally {
                controller.close()
            }
            assertEquals(1, port.removedCount.get())
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `原生保活桥接在非打包单测环境中安全执行断言与队列轮询`() {
        MacChromeBridge.load()
        MacChromeBridge.setKeepAliveActive(true, "unit-test-keep-alive")
        MacChromeBridge.setKeepAliveActive(false, "unit-test-release")
        assertNull(MacChromeBridge.waitHostEvent(15))
        // 非 .app 打包上下文下 SMAppService 受守卫拦截，不抛异常且返回 false。
        assertFalse(MacChromeBridge.isLaunchAtLoginEnabled())
        assertFalse(MacChromeBridge.setLaunchAtLogin(false))
    }

    private fun snapshot(sessionId: String, phase: GenerationPhase) = GenerationTaskSnapshot(
        taskId = "task-$sessionId",
        sessionId = sessionId,
        assistantMessageId = "msg-$sessionId",
        phase = phase,
        generatedChars = 12,
        startedAt = 1_000L,
    )

    private fun job(id: String, sessionId: String, state: BackgroundJobState) = BackgroundJob(
        id = id,
        sessionId = sessionId,
        runner = BackgroundJobRunner.SHELL,
        summary = "echo ok",
        state = state,
        exitCode = if (state == BackgroundJobState.EXITED) 0 else null,
        startedAtMillis = 1_000L,
        endedAtMillis = if (state.isTerminal) 2_000L else null,
        maxRuntimeMinutes = 10,
        onExit = BackgroundJobExitAction.NOTIFY,
        logWorkspacePath = null,
        liveOutputKey = "job:$id",
    )

    private class FakeNativeKeepAlivePort : DesktopNativeKeepAlivePort {
        val notificationPermissionRequested = AtomicBoolean(false)
        val removedCount = AtomicInteger(0)
        val statusUpdates = CopyOnWriteArrayList<Pair<Int, String>>()
        val keepAliveCalls = CopyOnWriteArrayList<Boolean>()
        val notifications = CopyOnWriteArrayList<Triple<String, String, String>>()
        val events = LinkedBlockingQueue<String>()

        override fun setKeepAliveActive(active: Boolean, reason: String) {
            keepAliveCalls += active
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
            statusUpdates += statusLevel to summary
        }

        override fun removeStatusItem() {
            removedCount.incrementAndGet()
        }

        override fun waitHostEvent(timeoutMs: Int): String? =
            events.poll(timeoutMs.toLong().coerceAtLeast(10L), TimeUnit.MILLISECONDS)

        override fun requestNotificationPermission() {
            notificationPermissionRequested.set(true)
        }

        override fun postNotification(identifier: String, title: String, body: String, sessionId: String) {
            notifications += Triple(identifier, title, sessionId)
        }

        override fun setLaunchAtLogin(enabled: Boolean): Boolean = false
        override fun isLaunchAtLoginEnabled(): Boolean = false
    }
}
