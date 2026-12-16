package com.promenar.infinity.desktop.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.promenar.infinity.data.jobs.BackgroundJobRecord
import com.promenar.infinity.data.jobs.BackgroundJobStore
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.desktop.DesktopVerificationSeeder
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.awt.EventQueue
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

@OptIn(ExperimentalComposeUiApi::class)
class DesktopTaskPanelTest {
    @TempDir lateinit var temp: File

    @Test fun `会话八条已结束作业直接列出并原位展开第七条日志`() {
        val session = "session-desktop-verify-release"
        val paths = DesktopAppPaths.fromBaseDir(temp)
        val store = BackgroundJobStore(paths.dataDir.resolve("background-jobs"))
        val now = System.currentTimeMillis()
        runBlocking {
            for (index in 1..8) {
                val id = "job-panel-$index"
                val directory = paths.cachesDir.resolve("job-runs/$id").apply { mkdirs() }
                directory.resolve("output.log").writeText("执行结果编号 $index")
                val end = now - index * 60_000L
                store.put(BackgroundJobRecord(
                    id = id, sessionId = session, workspaceRootUuid = "test", runner = "SHELL",
                    summary = "任务 $index", state = "EXITED", exitCode = if (index == 7) 1 else 0,
                    startedAtMillis = end - 738, endedAtMillis = end, maxRuntimeMinutes = 10,
                    onExit = "none", logWorkspacePath = "job-log:$id", runDirectory = directory.path,
                ))
            }
        }
        DesktopVerificationSeeder.seedAndRun(temp) { graph, _ ->
            val scene = onUi {
                ImageComposeScene(width = 1440, height = 900, density = Density(1f)) {
                    CompositionLocalProvider(LocalDesktopReduceMotion provides true) {
                        DesktopAppRoot(graph, DesktopRootUiState(), {}, bypassOnboarding = true, initialSessionId = session)
                    }
                }
            }
            fun nodes(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
                yield(node)
                node.children.forEach { yieldAll(nodes(it)) }
            }
            fun awaitPanel(tag: String, action: (SemanticsNode) -> Boolean) {
                val deadline = System.nanoTime() + 12_000_000_000L
                while (System.nanoTime() < deadline) {
                    val ready = onUi {
                        scene.render(System.nanoTime()).close()
                        val row = scene.semanticsOwners.asSequence().flatMap { nodes(it.unmergedRootSemanticsNode) }
                            .firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
                        row != null && row.boundsInRoot.height > 0 && action(row)
                    }
                    if (ready) return
                    Thread.sleep(20)
                }
                error("任务页未按预期显示 $tag")
            }
            fun click(row: SemanticsNode): Boolean = nodes(row)
                .firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }?.invoke() == true
            try {
                awaitPanel("chat_inspector_strip_run", ::click)
                awaitPanel("background_job_job-panel-8") { true }
                awaitPanel("background_job_job-panel-7", ::click)
                awaitPanel("background_job_job-panel-7") { row ->
                    nodes(row).any { it.config.getOrNull(SemanticsProperties.Text)?.any { text ->
                        text.text.contains("执行结果编号 7")
                    } == true }
                }
            } finally {
                onUi { scene.close() }
            }
        }
    }

    private fun <T> onUi(action: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(action) }
        return result!!.getOrThrow()
    }
}
