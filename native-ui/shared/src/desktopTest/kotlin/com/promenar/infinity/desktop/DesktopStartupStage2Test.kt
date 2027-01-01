package com.promenar.infinity.desktop

import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopStartupStage2Test {
    @TempDir lateinit var temporary: File
    private val paths get() = DesktopAppPaths.fromBaseDir(temporary.canonicalFile)

    @Test
    fun `延迟Stage2模式窗前核心依赖同步就绪且beforeRestore等待Stage2完成`() = runBlocking {
        DesktopAppGraph.createEphemeral(paths, deferStage2 = true, loadNativeBridges = false).use { graph ->
            // 窗前阶段一同步就绪全部宿主外壳，绝不抛出 UninitializedPropertyAccessException。
            assertNotNull(graph.platformServices)
            assertNotNull(graph.wave2S2)
            assertNotNull(graph.wave3)
            assertNotNull(graph.wave4StoryRecording)
            assertNotNull(graph.wave4SysSync)
            assertNotNull(graph.recordingController)
            assertFalse(graph.stage2Ready.isCompleted)

            // 备份恢复前钩子必须触发并等待 Stage 2 完成，避免与后台恢复竞态。
            withTimeout(15_000) { graph.beforeRestore() }
            assertTrue(graph.stage2Ready.isCompleted)

            // 幂等重复调用 startStage2 保持已完成状态。
            graph.startStage2()
            withTimeout(5_000) { graph.stage2Ready.await() }
            assertTrue(graph.stage2Ready.isCompleted)
        }
    }

    @Test
    fun `未触发Stage2即关闭图实例不会悬挂stage2Ready`() = runBlocking {
        val graph = DesktopAppGraph.createEphemeral(paths, deferStage2 = true, loadNativeBridges = false)
        assertFalse(graph.stage2Ready.isCompleted)
        graph.close()
        assertTrue(graph.stage2Ready.isCompleted)
    }
}
