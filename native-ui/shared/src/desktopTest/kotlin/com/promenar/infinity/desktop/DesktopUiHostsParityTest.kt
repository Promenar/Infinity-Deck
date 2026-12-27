package com.promenar.infinity.desktop

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.mediagen.queue.PersistentMediaTask
import com.promenar.infinity.data.mediagen.queue.RoomMediaTaskStore
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.production.ProductionKind
import com.promenar.infinity.data.production.ProductionSourceRef
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.desktop.shell.DesktopAgentRuntimeSettingsViewModel
import com.promenar.infinity.desktop.shell.DesktopDiagnosticsExportResult
import com.promenar.infinity.desktop.shell.exportLatestDesktopDiagnostics
import com.promenar.infinity.desktop.shell.selectLatestDiagnosticsSessionId
import com.promenar.infinity.domain.mediagen.GenerationMode
import com.promenar.infinity.domain.mediagen.MediaCapabilities
import com.promenar.infinity.domain.mediagen.MediaChannel
import com.promenar.infinity.domain.mediagen.MediaGenerationRequest
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.domain.mediagen.MediaTask
import com.promenar.infinity.domain.mediagen.MediaTaskState
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import com.promenar.infinity.ui.chat.ChatViewModel
import com.promenar.infinity.ui.chat.createDesktopChatViewModelFactory
import com.promenar.infinity.ui.chat.desktopProductionMediaQueueFlow
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopUiHostsParityTest {
    @TempDir
    lateinit var directory: File

    private fun paths(name: String): DesktopAppPaths =
        DesktopAppPaths.fromBaseDir(directory.canonicalFile.resolve(name))

    @Test
    fun `桌面内置工具清单隐藏失效内置浏览器开关且无重复条目`() {
        val toolIds = DesktopAgentRuntimeSettingsViewModel.DESKTOP_BUILTIN_TOOL_SPECS.map { it.first }
        assertTrue(
            toolIds.none { it in setOf("browser_open", "browser_snapshot", "browser_click", "browser_type") },
            "桌面默认关闭内置浏览器，不应暴露失效开关：$toolIds",
        )
        assertTrue(
            toolIds.containsAll(listOf("web_search", "web_fetch", "view_media", "shell_exec")),
            "缺少桌面核心内置工具：$toolIds",
        )
        assertEquals(toolIds.distinct().size, toolIds.size)
    }

    @Test
    fun `诊断日志导出按更新时间降序选择最新用户会话且无会话时不写空文件`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths("diagnostics")).use { graph ->
            // 仅存在资料库等内部系统会话时，不应误选系统会话，也不应弹保存框或写出空文件。
            graph.ensureLibraryRoot()
            var chooserInvoked = false
            val emptyResult = exportLatestDesktopDiagnostics(graph) {
                chooserInvoked = true
                directory.resolve("should-not-exist.ndjson").absolutePath
            }
            assertEquals(DesktopDiagnosticsExportResult.NoSession, emptyResult)
            assertFalse(chooserInvoked)
            assertFalse(directory.resolve("should-not-exist.ndjson").exists())

            graph.database.agentDao().insert(AgentEntity("agent-diag", "诊断助手", createdAt = 1L))
            graph.database.sessionDao().insert(
                SessionEntity(id = "session-older", agentId = "agent-diag", title = "旧会话", createdAt = 100L, updatedAt = 1_000L),
            )
            graph.database.sessionDao().insert(
                SessionEntity(id = "session-newer", agentId = "agent-diag", title = "新会话", createdAt = 200L, updatedAt = 5_000L),
            )
            graph.database.messageDao().insert(
                MessageEntity(
                    id = "msg-newer",
                    sessionId = "session-newer",
                    role = "user",
                    content = "测试诊断导出内容",
                    createdAt = 5_000L,
                ),
            )

            assertEquals("session-newer", selectLatestDiagnosticsSessionId(graph))

            val outputFile = directory.resolve("exported/diagnostics.ndjson")
            val exported = exportLatestDesktopDiagnostics(graph) { outputFile.absolutePath }
            assertEquals(DesktopDiagnosticsExportResult.Exported(outputFile.absolutePath), exported)
            assertTrue(outputFile.isFile)
            val lines = outputFile.readText().lineSequence().filter(String::isNotBlank).toList()
            assertTrue(lines.isNotEmpty())
            assertTrue(lines.first().contains("trace.header"))
            assertTrue(lines.first().contains(DiagnosticRedactor.correlationId("session-newer")))
            assertFalse(lines.first().contains(DiagnosticRedactor.correlationId("session-older")))
            assertTrue(lines.last().contains("trace.end"))
            lines.forEach { Json.parseToJsonElement(it) }
        }
    }

    @Test
    fun `createDesktopChatViewModel 上下文占用估算返回带真实分层 categories 的 TokenIndicatorState`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths("context-usage")).use { graph ->
            val providerId = "ctx-provider"
            val modelId = "$providerId::ctx-model"
            graph.providerManager.addProvider(
                ProviderListItem(
                    id = providerId,
                    name = "测试提供商",
                    baseUrl = "https://provider.invalid/v1",
                    model = "ctx-model",
                    protocolType = ProtocolType.OpenAI_ChatCompletions,
                ),
            )
            graph.database.agentDao().insert(
                AgentEntity(
                    id = "agent-ctx",
                    name = "上下文助手",
                    systemPrompt = "你是一个负责精确核对桌面上下文分层统计的助手。",
                    model = modelId,
                    createdAt = 1L,
                ),
            )
            graph.database.sessionDao().insert(
                SessionEntity(
                    id = "session-ctx",
                    agentId = "agent-ctx",
                    title = "上下文测试会话",
                    modelId = modelId,
                    createdAt = 10L,
                    updatedAt = 20L,
                ),
            )
            graph.database.messageDao().insert(
                MessageEntity(
                    id = "msg-ctx-1",
                    sessionId = "session-ctx",
                    role = "user",
                    content = "请说明当前系统提示词、工具定义与对话历史各自的上下文占用。",
                    createdAt = 20L,
                ),
            )
            graph.ensurePrivateRoot("session-ctx")

            val views = ViewModelStore()
            try {
                val viewModel = ViewModelProvider.create(
                    views,
                    createDesktopChatViewModelFactory(graph),
                )[ChatViewModel::class]
                viewModel.loadSession("session-ctx")

                val indicator = withTimeout(10_000L) {
                    viewModel.tokenIndicatorState.first { state ->
                        state.categories.isNotEmpty() && state.used > 0
                    }
                }
                val categoryIds = indicator.categories.map { it.id }
                assertTrue(
                    categoryIds.containsAll(listOf("system_prompt", "tool_definitions", "conversation")),
                    "上下文分层缺少核心分区：$categoryIds",
                )
                assertTrue(indicator.used > 0)
                assertTrue(indicator.max > 0)
            } finally {
                views.clear()
            }
        }
    }

    @Test
    fun `productionMediaQueueFlow 与 ChatViewModel 制作入口随 installedProductionMediaRuntime 实时联动`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths("production-queue")).use { graph ->
            graph.updateInstalledProductionMediaRuntime(null)
            val queueFlow = desktopProductionMediaQueueFlow(graph)
            assertNull(queueFlow.first())

            graph.database.agentDao().insert(AgentEntity("agent-prod", "制作助手", createdAt = 1L))
            graph.database.sessionDao().insert(
                SessionEntity(
                    id = "session-prod",
                    agentId = "agent-prod",
                    title = "制作队列联动会话",
                    createdAt = 10L,
                    updatedAt = 20L,
                ),
            )
            graph.ensurePrivateRoot("session-prod")
            val production = graph.productionRepository.define("session-prod", "桌面短片测试", ProductionKind.FILM)
            val channel = MediaChannel(
                id = "cloud:fixture-video",
                group = MediaGroup.VIDEO,
                capabilities = MediaCapabilities(modes = setOf(GenerationMode.TEXT)),
            )
            val runningTask = MediaTask(
                id = "media-task-parity-1",
                request = MediaGenerationRequest(
                    channelId = channel.id,
                    mode = GenerationMode.TEXT,
                    prompt = "镜头 1 合成测试",
                    inputs = emptyList(),
                    sourceRef = ProductionSourceRef(production.production.id, "ep1", "S01").encode(),
                    sessionId = "session-prod",
                ),
                state = MediaTaskState.RUNNING,
                remoteId = "remote-parity-1",
                createdAt = 100L,
            )
            RoomMediaTaskStore(graph.database).save(
                PersistentMediaTask(
                    task = runningTask,
                    channel = channel,
                    bindingId = "binding-parity",
                    providerId = "default",
                    modelId = "fixture-video",
                    updatedAt = 100L,
                    historyOnly = true,
                ),
            )

            val views = ViewModelStore()
            try {
                val viewModel = ViewModelProvider.create(
                    views,
                    createDesktopChatViewModelFactory(graph),
                )[ChatViewModel::class]
                viewModel.loadSession("session-prod")

                val beforeInstall = withTimeout(10_000L) {
                    viewModel.productionEntry.first { it.hasProduction }
                }
                assertFalse(beforeInstall.running)

                val runtime = graph.productionMediaRuntime()
                graph.updateInstalledProductionMediaRuntime(runtime)
                assertSame(runtime.queue, queueFlow.first())

                val afterInstall = withTimeout(10_000L) {
                    viewModel.productionEntry.first { it.hasProduction && it.running }
                }
                assertTrue(afterInstall.running)

                graph.updateInstalledProductionMediaRuntime(null)
                assertNull(queueFlow.first())

                val afterCleared = withTimeout(10_000L) {
                    viewModel.productionEntry.first { it.hasProduction && !it.running }
                }
                assertFalse(afterCleared.running)
            } finally {
                graph.updateInstalledProductionMediaRuntime(null)
                views.clear()
            }
        }
    }
}
