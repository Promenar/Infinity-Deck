package com.promenar.infinity.recording

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecordingDesktopStudioTest {
    private fun session(id: String, createdAt: Long = 1_000L) = RecordingSession(
        id = id,
        createdAt = createdAt,
        title = "录音 $id",
        phase = RecordingPhase.Finished,
    )

    @Test
    fun `标准桌面宽窗启用 296dp 目录栏与右侧双栏工作台`() {
        val metrics = resolveDesktopRecordingLayout(
            availableWidthDp = 1284f,
            availableHeightDp = 840f,
            sidebarCollapsed = false,
        )
        assertTrue(metrics.useMasterDetail)
        assertTrue(metrics.sidebarVisible)
        assertEquals(296f, metrics.sidebarWidthDp)
        assertEquals(987f, metrics.rightPaneWidthDp)
        assertTrue(metrics.useDualPaneStudio)
    }

    @Test
    fun `紧凑桌面窗保持左侧 276dp 目录常驻并自动收敛右侧为合并单行页签`() {
        val metrics = resolveDesktopRecordingLayout(
            availableWidthDp = 948f,
            availableHeightDp = 720f,
            sidebarCollapsed = false,
        )
        assertTrue(metrics.useMasterDetail)
        assertTrue(metrics.sidebarVisible)
        assertEquals(276f, metrics.sidebarWidthDp)
        assertEquals(671f, metrics.rightPaneWidthDp)
        assertFalse(metrics.useDualPaneStudio)
    }

    @Test
    fun `紧凑桌面窗收起左侧目录后右侧获得完整宽度自动恢复双栏`() {
        val metrics = resolveDesktopRecordingLayout(
            availableWidthDp = 948f,
            availableHeightDp = 720f,
            sidebarCollapsed = true,
        )
        assertTrue(metrics.useMasterDetail)
        assertFalse(metrics.sidebarVisible)
        assertEquals(948f, metrics.rightPaneWidthDp)
        assertTrue(metrics.useDualPaneStudio)
    }

    @Test
    fun `极窄窗口退化为单栏页面流`() {
        val metrics = resolveDesktopRecordingLayout(
            availableWidthDp = 760f,
            availableHeightDp = 720f,
            sidebarCollapsed = false,
        )
        assertFalse(metrics.useMasterDetail)
        assertFalse(metrics.sidebarVisible)
        assertEquals(0f, metrics.sidebarWidthDp)
    }

    @Test
    fun `主从双栏自动选中策略优先保留合法选择与活跃录音`() {
        val sessions = listOf(session("r1", 3000L), session("r2", 2000L), session("r3", 1000L))
        assertEquals("r2", resolveDesktopRecordingSelectionId(true, "r2", "r1", sessions))
        assertEquals("r2", resolveDesktopRecordingSelectionId(true, null, "r2", sessions))
        assertEquals("r1", resolveDesktopRecordingSelectionId(true, null, null, sessions))
        assertEquals("r1", resolveDesktopRecordingSelectionId(true, "missing", null, sessions))
        assertNull(resolveDesktopRecordingSelectionId(true, null, null, emptyList()))
        assertEquals("r2", resolveDesktopRecordingSelectionId(false, "r2", null, emptyList()))
    }

    @Test
    fun `删除当前选中录音后无缝补位相邻记录而不跳回空白页`() {
        val sessions = listOf(session("r1"), session("r2"), session("r3"))
        assertEquals("r2", resolveDesktopRecordingAfterDelete("r1", sessions, activeId = null))
        assertEquals("r3", resolveDesktopRecordingAfterDelete("r2", sessions, activeId = null))
        assertEquals("r2", resolveDesktopRecordingAfterDelete("r3", sessions, activeId = null))
        assertEquals("r1", resolveDesktopRecordingAfterDelete("r2", sessions, activeId = "r1"))
        assertNull(resolveDesktopRecordingAfterDelete("r1", listOf(session("r1")), activeId = null))
    }
}
