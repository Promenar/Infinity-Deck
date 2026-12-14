package com.promenar.infinity.desktop

import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.PromptResponse
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.StartGenerationResult
import com.promenar.infinity.domain.jobs.BackgroundJobExitAction
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.model.effectiveForPlatform
import com.promenar.infinity.utils.InfinityLogger
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWave2S2Test {
    @TempDir lateinit var temporary: Path

    @Test
    fun desktopRegistryUsesSharedToolDefinitions() {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val tools = graph.skillRegistry.getAllSkills()
            val names = tools.map { it.name }.toSet()
            assertEquals(tools.size, names.size)
            assertTrue(names.size >= 50)
            assertTrue(names.containsAll(setOf(
                "calculator", "read_file", "write_file", "job_status", "shell_exec", "web_search", "web_fetch",
                "theater_query", "theater_media",
            )))
            assertFalse(names.any {
                it in setOf(
                    "termux_exec", "tailnet_status", "copy_knowledge_to_linux", "pet",
                    "browser_open", "browser_snapshot", "browser_click", "browser_type",
                )
            })
        }
    }

    @Test
    fun `同步 Linux 会话生成使用桌面路径且工具起止诊断模式一致`() = runBlocking {
        val calls = AtomicInteger()
        val sessionId = "s2-session"
        val callId = "calculator-${UUID.randomUUID()}"
        val appPaths = paths()
        val expectedSkills = appPaths.dataDir.resolve("agent_skills").canonicalPath
        lateinit var expectedWorkspace: String
        val protocol = object : LlmProtocol {
            override val protocolType = ProtocolType.OpenAI_ChatCompletions

            override suspend fun sendPrompt(request: PromptRequest) = flow {
                when (calls.getAndIncrement()) {
                    0 -> {
                        assertTrue(request.messages.any { it.role == "user" && it.content.contains("6 * 7") })
                        assertTrue(request.tools.orEmpty().any { it.function.name == "calculator" })
                        val system = request.messages.filter { it.role == "system" }.joinToString("\n") { it.content }
                        assertTrue("macOS 桌面内置（默认使用 Seatbelt 沙箱）" in system)
                        assertTrue(expectedWorkspace in system)
                        assertTrue(expectedSkills in system)
                        assertFalse("/mnt/skills" in system)
                        emit(StreamChunk.TextDelta("计算中"))
                        emit(StreamChunk.ToolCallDelta(callId, "calculator", """{"expression":"6 * 7"}""", 0))
                        emit(StreamChunk.Completed(CompletionReason.TOOL_CALLS, listOf(callId)))
                    }
                    1 -> {
                        assertTrue(request.messages.any { it.role == "tool" && it.content.contains("42") })
                        emit(StreamChunk.TextDelta("答案是"))
                        emit(StreamChunk.TextDelta(" 42。"))
                        emit(StreamChunk.Completed(CompletionReason.END_TURN))
                    }
                    else -> error("本测试只允许两次流式请求")
                }
            }

            override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("算术")
            override fun cancel() = Unit
        }
        val router = object : ProviderRequestRouter {
            private val config = UnifiedProviderConfig(protocol.protocolType, "https://example.test/v1", "", "arithmetic")
            override fun resolve(modelId: String): ProviderResolution =
                ProviderResolution.Success(ResolvedProviderModel(modelId, "arithmetic", "fake", "受控协议", config))

            override fun createClient(resolved: ResolvedProviderModel) =
                UnifiedLlmClient({ config }, protocolFactory = { protocol })
        }

        DesktopAppGraph.create(appPaths, InMemoryEphemeralSecretStore(), s2Router = router).use { graph ->
            seedSession(graph, SessionRunMode.LINUX)
            graph.wave2S2.prepareSession(sessionId)
            expectedWorkspace = graph.wave2S2.workingDirectory(sessionId).canonicalPath
            graph.messageManager.addMessage(sessionId, Message("user-s2", MessageRole.USER, "计算 6 * 7"))
            graph.messageManager.addMessage(sessionId, Message("assistant-s2", MessageRole.ASSISTANT, ""))
            val request = GenerationRequest(
                sessionId, "assistant-s2", "user-s2", "计算 6 * 7", emptyList(), GenerationRuntimePolicy.BACKGROUND_ALLOWED,
            )
            val started = graph.wave2S2.start(request) as StartGenerationResult.Started
            val terminal = withTimeout(10_000) { graph.generationCoordinator.awaitTaskCompletion(request.sessionId, started.taskId) }
            assertEquals(GenerationPhase.COMPLETED, terminal?.phase)
            val persistedSession = checkNotNull(graph.sessionRepository.getById(request.sessionId))
            assertEquals("LINUX", graph.database.sessionDao().getById(sessionId)?.runMode)
            assertEquals(SessionRunMode.LINUX, persistedSession.runMode)
            assertEquals(SessionRunMode.BUILTIN, persistedSession.runMode.effectiveForPlatform())
            val messages = persistedSession.messages
            assertTrue(messages.any { it.id == "user-s2" && it.content.contains("6 * 7") })
            assertTrue(messages.any { it.role == MessageRole.ASSISTANT && it.content.contains("答案是 42。") })
            assertTrue(messages.flatMap { it.executionSteps.orEmpty() }.any {
                it.toolName == "calculator" && (it.content?.contains("42") == true)
            })
            val diagnostic = InfinityLogger.diagnosticSnapshot().filter { it.fields["callId"] == callId }
            for (event in listOf("tool.start", "tool.end")) {
                val matches = diagnostic.filter { it.event == event }
                assertTrue(matches.isNotEmpty(), event)
                assertTrue(matches.all { it.fields["runMode"] == "BUILTIN" }, event)
            }
            assertEquals(2, calls.get())
        }
    }

    @Test
    fun builtinCommandWritesInsideWorkspaceAndRejectsOutsideWrite() = runBlocking {
        requireSeatbelt()
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            seedSession(graph)
            val root = graph.wave2S2.ensurePrivateRoot("s2-session")
            val inside = Path.of(root.physicalRootPath, "inside")
            val outside = temporary.resolve("outside")
            val allowed = graph.builtinExecService.runShell(root.uuid, "s2-session", "printf ok > inside", null, 3)
            val denied = graph.builtinExecService.runShell(root.uuid, "s2-session", "printf denied > '${outside}'", null, 3)
            assertTrue(allowed.succeeded)
            assertEquals("ok", Files.readString(inside))
            assertFalse(denied.succeeded)
            assertFalse(Files.exists(outside))
        }
    }

    @Test
    fun backgroundCommandPublishesTerminalStateAndWritesLog() = runBlocking {
        requireSeatbelt()
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            seedSession(graph)
            val root = graph.wave2S2.ensurePrivateRoot("s2-session")
            val jobs = graph.backgroundJobManager
            val started = jobs.startBuiltin(
                "s2-session", root.uuid, BackgroundJobRunner.SHELL, "printf 's2-test-job\\n'", null, 1, BackgroundJobExitAction.NONE,
                SessionRunMode.BUILTIN,
            )
            val finished = withTimeout(10_000) { jobs.waitFor("s2-session", started.id, 5) }
            assertEquals("EXITED", finished.record.state)
            assertEquals(0, finished.record.exitCode)
            assertTrue(finished.tail.text.contains("s2-test-job"))
            assertTrue(Files.walk(Path.of(finished.record.runDirectory)).use { paths ->
                paths.anyMatch { Files.isRegularFile(it) && it.fileName.toString().endsWith(".log") }
            })
        }
    }

    @Test
    fun graphClosesIdempotentlyAndReleasesDatabase() {
        val paths = paths()
        val first = DesktopAppGraph.createEphemeral(paths)
        first.generationCoordinator
        first.branchSessionService
        first.close()
        first.close()
        assertTrue(runCatching { first.wave2S2 }.isFailure)
        DesktopAppGraph.createEphemeral(paths).use { assertTrue(it.skillRegistry.getAllSkills().isNotEmpty()) }
    }

    private suspend fun seedSession(graph: DesktopAppGraph, runMode: SessionRunMode = SessionRunMode.BUILTIN) {
        graph.agentRepository.create(Agent("s2-agent", "S2"))
        graph.sessionRepository.create(Session("s2-session", "s2-agent", modelId = "arithmetic", runMode = runMode))
    }

    private fun paths() = DesktopAppPaths.fromBaseDir(temporary.toRealPath().toFile())

    private fun requireSeatbelt() {
        assumeTrue(System.getProperty("os.name").startsWith("Mac") && Files.isExecutable(Path.of("/usr/bin/sandbox-exec")))
    }
}
