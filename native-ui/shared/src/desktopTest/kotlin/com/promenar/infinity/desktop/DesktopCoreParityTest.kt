package com.promenar.infinity.desktop

import com.promenar.infinity.data.generation.DraftBudgetStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.toCredentialUpdate
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.PromptResponse
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.ProtocolUsage
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorLiveState
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.domain.agentconfig.AgentConfigTools
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.StartGenerationResult
import com.promenar.infinity.domain.keychain.KeychainCategory
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.infra.util.Sha256Utils
import java.nio.file.Path
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopCoreParityTest {
    @TempDir
    lateinit var temporary: Path

    @Test
    fun `上下文用量估算返回完整分层类别并应用 contextUsageBaseline 缩放`() = runBlocking<Unit> {
        val reportedInputTokens = 45_000
        val protocol = object : LlmProtocol {
            override val protocolType = ProtocolType.OpenAI_ChatCompletions

            override suspend fun sendPrompt(request: PromptRequest) = flow {
                emit(StreamChunk.TextDelta("已收到请求并记录输入基线。"))
                emit(StreamChunk.Usage(ProtocolUsage(input = reportedInputTokens, output = 16, total = reportedInputTokens + 16)))
                emit(StreamChunk.Completed(CompletionReason.END_TURN))
            }

            override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("基线校准")
            override fun cancel() = Unit
        }
        val router = object : ProviderRequestRouter {
            private val config = UnifiedProviderConfig(protocol.protocolType, "https://example.test/v1", "", "parity-model")
            override fun resolve(modelId: String): ProviderResolution =
                ProviderResolution.Success(ResolvedProviderModel(modelId, "parity-model", "fake", "同源测试", config))

            override fun createClient(resolved: ResolvedProviderModel) =
                UnifiedLlmClient({ config }, protocolFactory = { protocol })
        }

        DesktopAppGraph.create(paths(), InMemoryEphemeralSecretStore(), s2Router = router).use { graph ->
            graph.platformServices.preferences.open("infinity_settings").edit(commit = true) {
                putInt("model_info_parity-model_context", 128_000)
            }
            val sessionId = "parity-context-session"
            graph.agentRepository.create(Agent("parity-agent", "对齐助手", systemPrompt = "请保持准确简洁。"))
            graph.sessionRepository.create(Session(sessionId, "parity-agent", modelId = "parity-model"))
            graph.wave2S2.prepareSession(sessionId)
            graph.messageManager.addMessage(sessionId, Message("u-1", MessageRole.USER, "请分析当前桌面核心运行时上下文占用情况。"))

            val before = graph.estimateContextUsage(sessionId)
            val beforeCategoryIds = before.categories.map { it.id }
            assertEquals(listOf("system_prompt", "tool_definitions", "conversation"), beforeCategoryIds)
            assertEquals(128_000, before.modelContextTokens)
            assertTrue(before.totalTokens > 0)
            assertTrue(before.totalTokens < reportedInputTokens)
            assertEquals(before.totalTokens, before.categories.sumOf { it.tokens })
            assertTrue(before.categories.single { it.id == "system_prompt" }.tokens > 0)
            assertTrue(before.categories.single { it.id == "tool_definitions" }.tokens > 0)
            assertTrue(before.categories.single { it.id == "conversation" }.tokens > 0)

            graph.messageManager.addMessage(sessionId, Message("a-1", MessageRole.ASSISTANT, ""))
            val started = graph.wave2S2.start(
                GenerationRequest(sessionId, "a-1", "u-1", "请分析当前桌面核心运行时上下文占用情况。", emptyList(), GenerationRuntimePolicy.BACKGROUND_ALLOWED),
            ) as StartGenerationResult.Started
            val terminal = withTimeout(10_000) {
                graph.generationCoordinator.awaitTaskCompletion(sessionId, started.taskId)
            }
            assertEquals(GenerationPhase.COMPLETED, terminal?.phase)
            val baseline = graph.wave2S2.store.getSession(sessionId)?.stats?.contextUsageBaseline
            assertNotNull(baseline)
            assertEquals(reportedInputTokens, baseline?.inputTokens)

            val calibrated = graph.estimateContextUsage(sessionId)
            assertEquals(listOf("system_prompt", "tool_definitions", "conversation"), calibrated.categories.map { it.id })
            assertTrue(calibrated.totalTokens >= reportedInputTokens)
            assertTrue(calibrated.totalTokens > before.totalTokens)
            assertEquals(calibrated.totalTokens, calibrated.categories.sumOf { it.tokens })
        }
    }

    @Test
    fun `草稿文档预算按真实上下文窗口判定适配与超限`() = runBlocking<Unit> {
        val router = object : ProviderRequestRouter {
            private val config = UnifiedProviderConfig(ProtocolType.OpenAI_ChatCompletions, "https://example.test/v1", "", "budget-model")
            override fun resolve(modelId: String): ProviderResolution =
                ProviderResolution.Success(ResolvedProviderModel(modelId, "budget-model", "fake", "预算测试", config))

            override fun createClient(resolved: ResolvedProviderModel) =
                UnifiedLlmClient({ config })
        }

        DesktopAppGraph.create(paths(), InMemoryEphemeralSecretStore(), s2Router = router).use { graph ->
            graph.platformServices.preferences.open("infinity_settings").edit(commit = true) {
                putInt("model_info_budget-model_context", 64_000)
            }
            val sessionId = "parity-budget-session"
            graph.agentRepository.create(Agent("budget-agent", "预算助手"))
            graph.sessionRepository.create(Session(sessionId, "budget-agent", modelId = "budget-model"))

            val smallText = "简短草稿附件内容"
            val smallDoc = MessageDocumentAttachment(
                id = "doc-small",
                name = "small.txt",
                mimeType = "text/plain",
                content = smallText,
                sizeBytes = smallText.encodeToByteArray().size.toLong(),
                sha256 = Sha256Utils.hash(smallText),
                estimatedTokens = 10,
            )
            val fits = graph.estimateDraftDocumentBudget(sessionId, "请阅读小附件", listOf(smallDoc))
            assertEquals(DraftBudgetStatus.FITS, fits.status)
            assertEquals(0L, fits.excessTokens)
            assertTrue(fits.overflowDocumentIds.isEmpty())
            assertEquals(1, fits.documents.size)

            val oversizedContent = "超长测试段落内容".repeat(15_000)
            val oversizedDoc = MessageDocumentAttachment(
                id = "doc-large",
                name = "large.txt",
                mimeType = "text/plain",
                content = oversizedContent,
                sizeBytes = oversizedContent.encodeToByteArray().size.toLong(),
                sha256 = Sha256Utils.hash(oversizedContent),
                estimatedTokens = 120_000,
            )
            val exceeded = graph.estimateDraftDocumentBudget(sessionId, "请阅读大附件", listOf(oversizedDoc))
            assertEquals(DraftBudgetStatus.EXCEEDED, exceeded.status)
            assertTrue(exceeded.excessTokens > 0L)
            assertTrue("doc-large" in exceeded.overflowDocumentIds)
            assertTrue("doc-large" in exceeded.individuallyOversizedDocumentIds)
        }
    }

    @Test
    fun `钥匙串仓库实时镜像提供商流且不阻塞初始化顺序`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val initialProviders = withTimeout(5_000) {
                graph.keychainRepository.entries().first()
            }.filter { it.category == KeychainCategory.PROVIDER }
            assertTrue(initialProviders.isEmpty())

            graph.providerManager.updateMainProvider(
                protocolType = ProtocolType.OpenAI_ChatCompletions,
                baseUrl = "https://api.example.test/v1",
                credentialUpdate = "sk-desktop-parity-secret".toCredentialUpdate(),
                model = "gpt-4o-mini",
                name = "桌面同源提供商",
            )

            val updated = withTimeout(5_000) {
                graph.keychainRepository.entries().first { items ->
                    items.any { it.category == KeychainCategory.PROVIDER && it.name == "桌面同源提供商" }
                }
            }
            val providerItem = updated.single { it.category == KeychainCategory.PROVIDER && it.name == "桌面同源提供商" }
            assertEquals("sk-desktop-parity-secret", graph.keychainRepository.reveal(providerItem.ref)?.toString(Charsets.UTF_8))
        }
    }

    @Test
    fun `录音资料库后端 remove 从真实索引工作区删除文档`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val backend = graph.recordingLibraryBackend()
            val id = "rec-parity-doc"
            val created = backend.create(id, "会议纪要-parity.md", "# 会议纪要\n内容".encodeToByteArray())
            backend.confirm(id)
            assertEquals(created.hash, backend.find(id)?.hash)

            backend.remove(id)
            assertNull(backend.find(id))
            val libraryRoot = graph.ensureLibraryRoot()
            assertNull(graph.indexedWorkspace.getByUuid(libraryRoot.uuid, id))
        }
    }

    @Test
    fun `目录工作区忙碌检查注册注销与文档收件箱剧场活跃态同源生效`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            assertFalse(graph.directoryWorkspaceBusyChecks.isBusy("s-busy"))
            val registration = graph.registerDirectoryWorkspaceBusyCheck { it == "s-busy" }
            assertTrue(graph.directoryWorkspaceBusyChecks.isBusy("s-busy"))
            assertFalse(graph.directoryWorkspaceBusyChecks.isBusy("s-other"))
            registration.close()
            assertFalse(graph.directoryWorkspaceBusyChecks.isBusy("s-busy"))

            val text = "外部文档正文"
            val doc = MessageDocumentAttachment(
                id = "inbox-doc",
                name = "notes.md",
                mimeType = "text/markdown",
                content = text,
                sizeBytes = text.encodeToByteArray().size.toLong(),
                sha256 = Sha256Utils.hash(text),
                estimatedTokens = 8,
            )
            graph.composerDocumentInbox.offer("s-inbox", doc)
            assertEquals(listOf(doc), graph.composerDocumentInbox.take("s-inbox"))
            assertTrue(graph.composerDocumentInbox.take("s-inbox").isEmpty())

            val runtime = graph.productionMediaRuntime()
            assertEquals(runtime, graph.installedProductionMediaRuntime.value)
            graph.updateInstalledProductionMediaRuntime(null)
            assertNull(graph.installedProductionMediaRuntime.value)
            graph.updateInstalledProductionMediaRuntime(runtime)
            assertEquals(runtime, graph.installedProductionMediaRuntime.value)

            val liveFlow = MutableStateFlow(StoryOrchestratorLiveState())
            val theaterRegistration = graph.registerTheaterLiveState("host-test", liveFlow)
            assertTrue(graph.activeTheaterLiveState.value.isEmpty())
            liveFlow.value = StoryOrchestratorLiveState(
                activeSessionId = "room-1",
                activeRunId = "run-1",
                phase = StoryOrchestratorPhase.STREAMING,
                activeRoomTitle = "星尘剧场",
                activeSpeakerName = "领航员",
            )
            val observed = withTimeout(5_000) {
                graph.activeTheaterLiveState.first { "host-test" in it }
            }
            assertEquals("星尘剧场", observed.getValue("host-test").activeRoomTitle)
            theaterRegistration.close()
            assertFalse("host-test" in graph.activeTheaterLiveState.value)

            val toolNames = graph.skillRegistry.getAllSkills().map { it.name }.toSet()
            assertTrue(AgentConfigTools.READ in toolNames)
            assertTrue(AgentConfigTools.WRITE in toolNames)

            graph.agentRepository.create(Agent("cfg-agent", "配置助手"))
            graph.sessionRepository.create(Session("cfg-session", "cfg-agent", modelId = "parity-model"))
            val loaded = requireNotNull(graph.wave2S2.loadGenerationSession("cfg-session"))
            assertNotNull(loaded.ragOptions)
            val writeTool = graph.wave2S2.sessionToolResolver.resolveForExecution(loaded)
                .single { it.function.name == AgentConfigTools.WRITE }
            val writeArgs = buildJsonObject {
                put("op", "update_session")
                put("id", loaded.id)
                put("reason", "更新会话标题")
                putJsonObject("fields") { put("title", "配置后标题") }
            }
            val target = graph.wave2S2.approvalTarget(loaded, writeTool, writeArgs.toString())
            assertNotNull(target)
            assertTrue(AgentConfigTools.isWriteTarget(target))
        }
    }

    @Test
    fun `默认空模型会话的只读上下文估算不触发 ProviderManager 单例异常且不写盘建私有根`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            graph.agentRepository.create(Agent("default-model-agent", "默认模型助手", modelId = ""))
            graph.sessionRepository.create(Session("readonly-ctx-session", "default-model-agent", modelId = null))
            graph.messageManager.addMessage(
                "readonly-ctx-session",
                Message("u-ro", MessageRole.USER, "你好，检查默认空模型下的只读上下文估算"),
            )

            assertNull(graph.database.sessionDao().getById("readonly-ctx-session")?.workspaceRootUuid)
            val estimate = graph.estimateContextUsage("readonly-ctx-session")
            assertTrue(estimate.totalTokens > 0)
            assertTrue(estimate.categories.any { it.id == "conversation" && it.tokens > 0 })
            assertNull(
                graph.database.sessionDao().getById("readonly-ctx-session")?.workspaceRootUuid,
                "只读上下文估算不得产生创建私有工作区根的写库副作用",
            )
        }
    }

    private fun paths() = DesktopAppPaths.fromBaseDir(temporary.toRealPath().toFile())
}
