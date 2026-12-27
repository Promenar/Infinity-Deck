package com.promenar.infinity.ui.screensaver

import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.desktop.screensaver.DesktopOledScreensaverController
import com.promenar.infinity.desktop.screensaver.DesktopScreensaverPlatformBridge
import com.promenar.infinity.ui.theme.DesktopScreensaverDisplayScope
import com.promenar.infinity.ui.theme.OledScreensaverPreferences
import java.awt.EventQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS

class DesktopOledScreensaverStateTest {

    @Test
    fun `解析 macOS 多屏描述文本并过滤非法行`() {
        val raw = """
            0,0.0,0.0,3840.0,1080.0,1,0
            1,3840.0,-460.0,1152.0,2048.0,0,0
            bad-line
            2,-1512.0,0.0,1512.0,982.0,0,1
        """.trimIndent()

        val displays = parseMacDisplaysSpec(raw)
        assertEquals(3, displays.size)
        assertEquals(DesktopDisplayInfo(0, 0.0, 0.0, 3840.0, 1080.0, isMain = true, isBuiltIn = false), displays[0])
        assertEquals(DesktopDisplayInfo(1, 3840.0, -460.0, 1152.0, 2048.0, isMain = false, isBuiltIn = false), displays[1])
        assertEquals(DesktopDisplayInfo(2, -1512.0, 0.0, 1512.0, 982.0, isMain = false, isBuiltIn = true), displays[2])
        assertTrue(parseMacDisplaysSpec("").isEmpty())
    }

    @Test
    fun `多屏目标规划严格按全部屏幕、仅外接屏幕与仅主屏幕分配主动画屏与纯黑熄灭屏`() {
        val ultrawideMain = DesktopDisplayInfo(0, 0.0, 0.0, 3840.0, 1080.0, isMain = true, isBuiltIn = false)
        val verticalExt = DesktopDisplayInfo(1, 3840.0, 0.0, 1152.0, 2048.0, isMain = false, isBuiltIn = false)
        val macbookBuiltIn = DesktopDisplayInfo(2, -1512.0, 0.0, 1512.0, 982.0, isMain = false, isBuiltIn = true)
        val allDisplays = listOf(ultrawideMain, verticalExt, macbookBuiltIn)

        val allPlan = resolveDesktopScreensaverTargets(allDisplays, DesktopScreensaverDisplayScope.ALL_DISPLAYS)
        assertNotNull(allPlan)
        assertEquals(0, allPlan!!.primaryDisplay.index)
        assertEquals(listOf(1, 2), allPlan.blackoutDisplayIndices)

        val primaryOnly = resolveDesktopScreensaverTargets(allDisplays, DesktopScreensaverDisplayScope.PRIMARY_ONLY)
        assertNotNull(primaryOnly)
        assertEquals(0, primaryOnly!!.primaryDisplay.index)
        assertTrue(primaryOnly.blackoutDisplayIndices.isEmpty())

        val externalOnly = resolveDesktopScreensaverTargets(allDisplays, DesktopScreensaverDisplayScope.EXTERNAL_ONLY)
        assertNotNull(externalOnly)
        assertEquals(0, externalOnly!!.primaryDisplay.index)
        assertEquals(listOf(1), externalOnly.blackoutDisplayIndices)

        // 当内建屏为主屏、外接屏为副屏且选择「仅外接屏幕」时，主动画落在外接屏，不熄灭内建屏
        val laptopMain = DesktopDisplayInfo(0, 0.0, 0.0, 1512.0, 982.0, isMain = true, isBuiltIn = true)
        val extOled = DesktopDisplayInfo(1, 1512.0, 0.0, 3840.0, 1080.0, isMain = false, isBuiltIn = false)
        val laptopWithExt = resolveDesktopScreensaverTargets(
            listOf(laptopMain, extOled),
            DesktopScreensaverDisplayScope.EXTERNAL_ONLY,
        )
        assertNotNull(laptopWithExt)
        assertEquals(1, laptopWithExt!!.primaryDisplay.index)
        assertTrue(laptopWithExt.blackoutDisplayIndices.isEmpty())

        // 仅内建屏且选「仅外接屏幕」：自动触发跳过（null），手动进入则兜底保护主屏
        val laptopOnlyAuto = resolveDesktopScreensaverTargets(
            listOf(laptopMain),
            DesktopScreensaverDisplayScope.EXTERNAL_ONLY,
            fallbackToPrimaryWhenNoExternal = false,
        )
        assertNull(laptopOnlyAuto)

        val laptopOnlyManual = resolveDesktopScreensaverTargets(
            listOf(laptopMain),
            DesktopScreensaverDisplayScope.EXTERNAL_ONLY,
            fallbackToPrimaryWhenNoExternal = true,
        )
        assertNotNull(laptopOnlyManual)
        assertEquals(0, laptopOnlyManual!!.primaryDisplay.index)
        assertTrue(laptopOnlyManual.blackoutDisplayIndices.isEmpty())
    }

    @Test
    fun `桌面自动触发校验启用状态、空闲阈值与目标屏幕存在性`() {
        val prefs = OledScreensaverPreferences(enabled = true, idleTimeoutMinutes = 5)
        assertFalse(shouldAutoTriggerDesktopScreensaver(prefs, systemIdleSeconds = 299.5, hasTargetDisplays = true))
        assertTrue(shouldAutoTriggerDesktopScreensaver(prefs, systemIdleSeconds = 300.0, hasTargetDisplays = true))
        assertFalse(shouldAutoTriggerDesktopScreensaver(prefs, systemIdleSeconds = 305.0, hasTargetDisplays = false))
        assertFalse(shouldAutoTriggerDesktopScreensaver(prefs.copy(enabled = false), systemIdleSeconds = 600.0, hasTargetDisplays = true))
        assertFalse(shouldAutoTriggerDesktopScreensaver(prefs, systemIdleSeconds = Double.NaN, hasTargetDisplays = true))
        assertFalse(shouldAutoTriggerDesktopScreensaver(prefs, systemIdleSeconds = -10.0, hasTargetDisplays = true))
    }

    @Test
    fun `鼠标防微震唤醒阈值忽略桌面微振并在 24pt 移动时唤醒`() {
        assertFalse(exceedsMouseWakeThreshold(100.0, 100.0, 110.0, 105.0))
        assertFalse(exceedsMouseWakeThreshold(100.0, 100.0, 123.9, 100.0))
        assertTrue(exceedsMouseWakeThreshold(100.0, 100.0, 124.0, 100.0))
        assertTrue(exceedsMouseWakeThreshold(100.0, 100.0, 117.0, 117.0))
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `macOS 原生桥接可无权限读取系统空闲时长与显示器拓扑`() {
        MacChromeBridge.load()
        val idle = MacChromeBridge.systemIdleSeconds()
        assertTrue(idle >= 0.0 && idle.isFinite(), "systemIdleSeconds 应为有限非负数，实测=$idle")
        val spec = MacChromeBridge.listDisplays()
        val displays = parseMacDisplaysSpec(spec)
        assertTrue(displays.isNotEmpty(), "macOS 宿主机至少应返回一块显示器，原始输出=$spec")
        assertTrue(displays.any { it.isMain })

        // 未进入护屏态时，原生诊断信息应确认非活跃、无残留遮罩且未隐藏系统菜单栏与程序坞。
        val debugInfo = MacChromeBridge.screensaverOverlayDebugInfo()
        assertTrue("active=0" in debugInfo, "空闲态 debugInfo=$debugInfo")
        assertTrue("blackouts=0" in debugInfo, "空闲态不应残留黑屏遮罩：$debugInfo")
        assertTrue("hideMenu=0" in debugInfo && "hideDock=0" in debugInfo, "空闲态不应隐藏系统栏：$debugInfo")

        // 从 AWT EDT 调用 listDisplays 与 screensaverOverlayDebugInfo 必须无锁即时返回（严禁触发 AppKit AB-BA 死锁）。
        var edtDisplaysSpec: String? = null
        var edtDebugInfo: String? = null
        val done = CountDownLatch(1)
        EventQueue.invokeLater {
            try {
                edtDisplaysSpec = MacChromeBridge.listDisplays()
                edtDebugInfo = MacChromeBridge.screensaverOverlayDebugInfo()
            } finally {
                done.countDown()
            }
        }
        assertTrue(done.await(3, TimeUnit.SECONDS), "从 AWT EDT 调用 listDisplays/debugInfo 超时（疑似死锁）")
        assertTrue(parseMacDisplaysSpec(edtDisplaysSpec.orEmpty()).isNotEmpty())
        assertTrue("active=0" in edtDebugInfo.orEmpty())
    }

    @Test
    fun `桌面护屏异步进入与退出将全部 JNI 查询派发至 IO 调度器且绝不阻塞调用线程`() = runBlocking {
        val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "test-screensaver-io").apply { isDaemon = true }
        }
        val ioDispatcher = ioExecutor.asCoroutineDispatcher()
        try {
            val callerThread = Thread.currentThread().name
            val queryThreads = java.util.Collections.synchronizedList(mutableListOf<String>())
            val exitCalls = mutableListOf<Boolean>()
            var focusedMainCount = 0
            val fakeIdleSeconds = AtomicReference(320.0)
            val dismissIdleQueried = CompletableDeferred<Unit>()
            val bridge = object : DesktopScreensaverPlatformBridge {
                override fun listDisplaysSpec(): String {
                    queryThreads += Thread.currentThread().name
                    return "0,0.0,0.0,3840.0,1080.0,1,0\n1,3840.0,0.0,1512.0,982.0,0,1\n"
                }

                override fun systemIdleSeconds(): Double {
                    queryThreads += Thread.currentThread().name
                    dismissIdleQueried.complete(Unit)
                    return fakeIdleSeconds.get()
                }

                override fun systemReduceMotion(): Boolean {
                    queryThreads += Thread.currentThread().name
                    return true
                }

                override fun enterScreensaverOverlay(
                    windowTitle: String,
                    primaryDisplayIndex: Int,
                    blackoutIndicesCsv: String,
                    hideCursor: Boolean,
                ) = Unit

                override fun exitScreensaverOverlay(restorePreviousApp: Boolean) {
                    exitCalls += restorePreviousApp
                }
            }

            val controller = DesktopOledScreensaverController(
                scope = this,
                bridge = bridge,
                ioDispatcher = ioDispatcher,
                onFocusMainWindow = { focusedMainCount += 1 },
            )

            // 1. 手动触发立即返回，不阻塞调用线程；调度完成后在 IO 线程拉取拓扑并激活护屏。
            controller.requestEnter(manual = true, displayScope = DesktopScreensaverDisplayScope.ALL_DISPLAYS)
            assertNull(controller.session.value.activePlan)
            val active = withTimeout(5_000L) {
                controller.session.first { it.activePlan != null }
            }
            assertEquals(0, active.activePlan!!.primaryDisplay.index)
            assertEquals(listOf(1), active.activePlan!!.blackoutDisplayIndices)
            assertTrue(active.manualTriggered)
            assertTrue(active.reduceMotion)
            assertTrue(queryThreads.isNotEmpty() && queryThreads.all { it.startsWith("test-screensaver-io") && it != callerThread })

            // 2. 带待确认项退出：立即清空 activePlan、通知非恢复前应用并聚焦主窗，同时异步记录退出空闲秒数。
            controller.latestStatusHasPendingApproval = true
            controller.dismiss(fromNativeMonitor = false)
            assertNull(controller.session.value.activePlan)
            assertEquals(1, focusedMainCount)
            assertEquals(listOf(false), exitCalls)
            withTimeout(5_000L) { dismissIdleQueried.await() }
            withTimeout(5_000L) {
                while (controller.dismissedAtIdleSeconds != 320.0) {
                    kotlinx.coroutines.yield()
                }
            }
            assertEquals(320.0, controller.dismissedAtIdleSeconds)

            // 3. 空闲秒数尚未清零前，自动轮询不得立即二次重触发；用户重新操作使空闲归零后才重新允许自动触发。
            val prefs = OledScreensaverPreferences(enabled = true, idleTimeoutMinutes = 5)
            assertFalse(controller.pollAutoIdleOnce(prefs))
            assertNull(controller.session.value.activePlan)

            fakeIdleSeconds.set(1.0)
            assertFalse(controller.pollAutoIdleOnce(prefs))
            assertEquals(-1.0, controller.dismissedAtIdleSeconds)

            fakeIdleSeconds.set(305.0)
            assertTrue(controller.pollAutoIdleOnce(prefs))
            assertNotNull(controller.session.value.activePlan)
            assertFalse(controller.session.value.manualTriggered)
            assertTrue(queryThreads.all { it.startsWith("test-screensaver-io") && it != callerThread })
        } finally {
            ioExecutor.shutdownNow()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `异步进入在途时若提前退出或被取消，过期查询结果不会延迟弹出护屏`() = runTest {
        val deferredIo = StandardTestDispatcher(testScheduler)
        val bridge = object : DesktopScreensaverPlatformBridge {
            override fun listDisplaysSpec(): String = "0,0.0,0.0,2560.0,1440.0,1,0\n"
            override fun systemIdleSeconds(): Double = 0.0
            override fun systemReduceMotion(): Boolean = false
            override fun enterScreensaverOverlay(
                windowTitle: String,
                primaryDisplayIndex: Int,
                blackoutIndicesCsv: String,
                hideCursor: Boolean,
            ) = Unit

            override fun exitScreensaverOverlay(restorePreviousApp: Boolean) = Unit
        }
        val controller = DesktopOledScreensaverController(
            scope = this,
            bridge = bridge,
            ioDispatcher = deferredIo,
        )

        controller.requestEnter(manual = true, displayScope = DesktopScreensaverDisplayScope.PRIMARY_ONLY)
        controller.dismiss(fromNativeMonitor = false)
        advanceUntilIdle()

        assertNull(controller.session.value.activePlan)
        assertEquals(0, controller.session.value.sessionSeq)
    }
}
