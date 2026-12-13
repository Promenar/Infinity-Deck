package com.promenar.infinity.desktop

import com.promenar.infinity.desktop.shell.DesktopVerificationSeedResult
import com.promenar.infinity.desktop.shell.DesktopVerificationSeedSupport
import java.io.File
import kotlinx.coroutines.runBlocking

/**
 * 仅供 `--render-prototypes` / `--verification-fixture` 模式使用的临时数据播种器：
 * 向隔离临时 Room 数据库写入真实提供商、智能体、会话、剧场房间、资料库文档与离线录音记录，
 * 直接由真实 `:shared` 生产 UI 渲染，绝不覆盖任何组件，绝不注入任何假终端输出。
 */
internal object DesktopVerificationSeeder {

    fun seed(graph: DesktopAppGraph): DesktopVerificationSeedResult =
        runBlocking { DesktopVerificationSeedSupport.seed(graph) }

    fun seedAndRun(
        baseDir: File,
        block: (DesktopAppGraph, DesktopVerificationSeedResult) -> Unit,
    ) {
        val paths = DesktopAppPaths.fromBaseDir(baseDir)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val seedResult = seed(graph)
            block(graph, seedResult)
        }
    }
}
