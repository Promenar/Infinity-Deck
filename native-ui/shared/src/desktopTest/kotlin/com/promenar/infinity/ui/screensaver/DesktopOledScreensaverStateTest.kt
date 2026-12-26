package com.promenar.infinity.ui.screensaver

import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.ui.theme.DesktopScreensaverDisplayScope
import com.promenar.infinity.ui.theme.OledScreensaverPreferences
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
    }
}
