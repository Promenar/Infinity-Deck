package com.promenar.infinity.desktop

import com.promenar.infinity.data.document.DocumentWorkspaceBytesSaveResult
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner
import com.promenar.infinity.data.mediagen.comfy.ComfyHost
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.UserAttachmentModelContent
import com.promenar.infinity.data.model.isBoundTo
import com.promenar.infinity.domain.mediagen.ComfyMediaCategory
import com.promenar.infinity.domain.mediagen.ComfyWorkflow
import com.promenar.infinity.domain.mediagen.FieldMutability
import com.promenar.infinity.domain.mediagen.FieldValueType
import com.promenar.infinity.domain.mediagen.GenerationMode
import com.promenar.infinity.domain.mediagen.MediaCapabilities
import com.promenar.infinity.domain.mediagen.WorkflowFieldSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.putJsonObject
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
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.StartGenerationResult
import com.promenar.infinity.domain.jobs.BackgroundJobExitAction
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.model.effectiveForPlatform
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.ui.chat.DesktopSessionFileManagerServices
import com.promenar.infinity.utils.InfinityLogger
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWave2S2Test {
    @TempDir lateinit var temporary: Path

    @Test
    fun `检视器在初始不可用后订阅新绑定且定位到各自物理根`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            val sessionId = "inspector"
            val session = SessionEntity(sessionId, "agent", workspaceId = "missing", createdAt = 1, updatedAt = 1)
            graph.database.sessionDao().insert(session)
            val manager = DesktopSessionFileManagerServices(graph, sessionId)
            val updates = Channel<List<FileLocation>>(Channel.UNLIMITED)
            val observer = launch { manager.locations.observeSessionLocations(sessionId).collect { updates.send(it) } }
            val locations = updates.receiveAsFlow()
            try {
                assertTrue(withTimeout(5_000) { locations.first() }.isEmpty())
                val sharedRoot = Files.createDirectory(temporary.resolve("外部目录")).toRealPath()
                Files.writeString(sharedRoot.resolve("外部文件.txt"), "外部")
                val shared = WorkspaceEntity("shared", WorkspaceEntity.KIND_SHARED, "目录", sharedRoot.toString(), 1)
                graph.database.workspaceDao().insert(shared)
                val privateRoot = graph.ensurePrivateRoot(sessionId)
                Files.writeString(Path.of(privateRoot.physicalRootPath).resolve("私有文件.txt"), "私有")
                graph.sessionRepository.updatePartial(sessionId, mapOf("workspaceId" to shared.id))
                val (primary, secondary) = withTimeout(5_000) {
                    locations.first { it.firstOrNull()?.workspaceId == shared.id && it.size == 2 }
                }
                assertEquals(shared.id, graph.database.realtimeSyncDao().workspaceBinding(sessionId)?.workspaceId)
                assertTrue(secondary.isSecondarySessionPrivate)
                assertEquals("外部文件.txt", manager.operations.list(primary.id, "/").single().name)
                assertTrue(manager.operations.list(secondary.id, "/").any { it.name == "私有文件.txt" })

                graph.sessionRepository.updatePartial(sessionId, mapOf("workspaceId" to null))
                val privateOnly = withTimeout(5_000) { locations.first { it.singleOrNull()?.isSecondarySessionPrivate == false } }
                assertTrue(manager.operations.list(privateOnly.single().id, "/").any { it.name == "私有文件.txt" })
                assertEquals(null, graph.database.realtimeSyncDao().workspaceBinding(sessionId)?.workspaceId)
                val stale = runCatching { manager.operations.list(primary.id, "/") }.exceptionOrNull()
                assertEquals(FileOpCode.NOT_FOUND, (stale as? FileOpException)?.code)
            } finally {
                observer.cancelAndJoin()
                updates.cancel()
            }
        }
    }

    @Test
    fun `桌面拒绝悬空根且不提前创建目录`() = runBlocking<Unit> {
        val paths = paths()
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val invalid = UUID.randomUUID().toString()
            graph.database.sessionDao().insert(SessionEntity(
                "dangling", "agent", workspaceRootUuid = invalid, createdAt = 1, updatedAt = 1,
            ))
            val failure = runCatching { graph.ensurePrivateRoot("dangling") }.exceptionOrNull()
            assertTrue(failure is IllegalStateException)
            assertFalse(paths.workspacesDir.resolve(Sha256Utils.hash("dangling")).exists())
            assertEquals(invalid, graph.database.sessionDao().getById("dangling")?.workspaceRootUuid)
        }
    }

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
    fun `桌面保存原始附件后私有引用可绑定并按媒体路径打开`() = runBlocking {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            seedSession(graph, SessionRunMode.LINUX, title = "桌面算术测试")
            val session = graph.wave2S2.prepareSession("s2-session")
            val bytes = byteArrayOf(0, 0, 0, 20) + "ftypisom".encodeToByteArray() +
                byteArrayOf(0, 0, 0, 0) + "mp41".encodeToByteArray()
            val hash = Sha256Utils.hash(bytes)

            val saver = graph.wave2S2.documentWorkspaceSaver
            val saved = saver.saveBytes(session.id, "demo.mp4", "video/mp4", bytes)
                as DocumentWorkspaceBytesSaveResult.Success
            val path = saved.reference.path

            assertTrue(path.startsWith("/session/attachments/"))
            assertTrue(saved.reference.isBoundTo(session))
            assertEquals(hash, saved.reference.sha256)
            assertEquals(0, saved.reference.lineCount)
            assertEquals(hash, graph.indexedWorkspace.getByMaterializedPath(
                requireNotNull(session.workspaceRootUuid), path.removePrefix("/session"),
            )?.hash)
            assertTrue(saver.isReusable(session, saved.reference, hash, bytes.size.toLong()))
            val resolved = graph.s2WorkspaceFiles.resolve(session.id, path) as MediaResolution.Available
            assertEquals("video/mp4", resolved.ref.mimeType)
            graph.s2WorkspaceFiles.open(resolved).use { assertTrue(it.readBytes().contentEquals(bytes)) }
        }
    }

    @Test
    fun `同步 Linux 会话生成使用桌面路径且工具起止诊断模式一致`() = runBlocking {
        val calls = AtomicInteger()
        val sessionId = "s2-session"
        val callId = "calculator-${UUID.randomUUID()}"
        val appPaths = paths()
        val expectedSkills = appPaths.dataDir.resolve("agent_skills").canonicalPath
        val text = "附带的计算参考"
        val document = MessageDocumentAttachment(
            "reference", "calculation.txt", "text/plain", text, text.encodeToByteArray().size.toLong(),
            Sha256Utils.hash(text), 20,
        )
        lateinit var expectedWorkspace: String
        val protocol = object : LlmProtocol {
            override val protocolType = ProtocolType.OpenAI_ChatCompletions

            override suspend fun sendPrompt(request: PromptRequest) = flow {
                when (calls.getAndIncrement()) {
                    0 -> {
                        assertTrue(request.messages.any { it.role == "user" && it.content.contains("6 * 7") && it.content.contains(text) })
                        assertTrue(request.tools.orEmpty().any { it.function.name == "calculator" })
                        val system = request.messages.filter { it.role == "system" }.joinToString("\n") { it.content }
                        assertTrue("macOS 桌面内置；权限档：按风险审批" in system)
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
            graph.platformServices.preferences.open("infinity_settings").edit(commit = true) {
                putInt("model_info_arithmetic_context", 128_000)
            }
            seedSession(graph, SessionRunMode.LINUX, title = "桌面算术测试")
            graph.wave2S2.prepareSession(sessionId)
            expectedWorkspace = graph.wave2S2.workingDirectory(sessionId).canonicalPath
            graph.messageManager.addMessage(sessionId, Message(
                "user-s2", MessageRole.USER, "计算 6 * 7", userDocuments = listOf(document),
            ))
            graph.messageManager.addMessage(sessionId, Message("assistant-s2", MessageRole.ASSISTANT, ""))
            val request = GenerationRequest(
                sessionId, "assistant-s2", "user-s2", "计算 6 * 7", emptyList(), GenerationRuntimePolicy.BACKGROUND_ALLOWED,
            )
            val started = graph.wave2S2.start(request) as StartGenerationResult.Started
            val terminal = withTimeout(10_000) { graph.generationCoordinator.awaitTaskCompletion(request.sessionId, started.taskId) }
            assertEquals(GenerationPhase.COMPLETED, terminal?.phase, "terminal=$terminal")
            val persistedSession = checkNotNull(graph.sessionRepository.getById(request.sessionId))
            assertEquals("LINUX", graph.database.sessionDao().getById(sessionId)?.runMode)
            assertEquals(SessionRunMode.LINUX, persistedSession.runMode)
            assertEquals(SessionRunMode.BUILTIN, persistedSession.runMode.effectiveForPlatform())
            val messages = persistedSession.messages
            val user = messages.single { it.id == "user-s2" }
            val saved = requireNotNull(user.userDocuments).single()
            val reference = requireNotNull(saved.workspaceReference)
            assertEquals(document.content, saved.content)
            assertTrue(saved.inlineInCurrentTurn)
            assertTrue(reference.isBoundTo(persistedSession))
            val history = UserAttachmentModelContent.format(user, persistedSession, isCurrentTurn = false).content
            assertTrue(reference.path in history)
            assertFalse(document.content in history)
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
    fun `混合调用先完成工作区只读命令并且只恢复逐次批准的宿主命令`() =
        exerciseCommandBatch(fullAccess = false, approve = true)

    @Test
    fun `拒绝宿主命令后保留已完成的只读结果且不创建文件`() =
        exerciseCommandBatch(fullAccess = false, approve = false)

    @Test
    fun `免批准档经完整工具链执行默认命令和后台命令`() =
        exerciseCommandBatch(fullAccess = true)

    private fun exerciseCommandBatch(fullAccess: Boolean, approve: Boolean = false) = runBlocking<Unit> {
        requireSeatbelt()
        val outside = temporary.resolve("host-output")
        val hostCommand = buildJsonObject {
            put("command", "printf approved > '$outside'")
            if (!fullAccess) {
                put("sandbox_mode", "unrestricted")
                put("escalation_reason", "写入工作区外的受控测试文件")
            }
            put("yield_after_seconds", 0)
        }.toString()
        val requests = AtomicInteger()
        val protocol = object : LlmProtocol {
            override val protocolType = ProtocolType.OpenAI_ChatCompletions
            override suspend fun sendPrompt(request: PromptRequest) = flow {
                if (requests.getAndIncrement() == 0) {
                    emit(StreamChunk.ToolCallDelta("read", "shell_exec", """{"command":"pwd"}""", 0))
                    emit(StreamChunk.ToolCallDelta("host", "shell_exec", hostCommand, 1))
                    val ids = mutableListOf("read", "host")
                    if (fullAccess) {
                        val background = buildJsonObject {
                            put("command", "printf background > '${temporary.resolve("job-output")}'")
                            put("background", true)
                            put("on_exit", "none")
                        }
                        emit(StreamChunk.ToolCallDelta("job", "shell_exec", background.toString(), ids.size))
                        ids.add("job")
                        val python = buildJsonObject {
                            put("code", "from pathlib import Path; Path('${temporary.resolve("python-output")}').write_text('host')")
                        }
                        emit(StreamChunk.ToolCallDelta("python", "python_exec", python.toString(), ids.size))
                        ids.add("python")
                        emit(StreamChunk.ToolCallDelta("git", "git_exec", """{"args":["init"]}""", ids.size))
                        ids.add("git")
                    }
                    emit(StreamChunk.Completed(CompletionReason.TOOL_CALLS, ids))
                } else {
                    emit(StreamChunk.TextDelta("完成"))
                    emit(StreamChunk.Completed(CompletionReason.END_TURN))
                }
            }
            override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("宿主权限")
            override fun cancel() = Unit
        }
        val router = object : ProviderRequestRouter {
            private val config = UnifiedProviderConfig(protocol.protocolType, "https://example.test/v1", "", "arithmetic")
            override fun resolve(modelId: String): ProviderResolution =
                ProviderResolution.Success(ResolvedProviderModel(modelId, "arithmetic", "fake", "受控协议", config))
            override fun createClient(resolved: ResolvedProviderModel) =
                UnifiedLlmClient({ config }, protocolFactory = { protocol })
        }

        DesktopAppGraph.create(paths(), InMemoryEphemeralSecretStore(), s2Router = router).use { graph ->
            graph.platformServices.preferences.open("infinity_settings").edit(commit = true) {
                putInt("model_info_arithmetic_context", 128_000)
                putInt("loop_limit", 5)
            }
            val sessionId = "s2-session"
            graph.agentRepository.create(Agent("s2-agent", "S2"))
            graph.sessionRepository.create(Session(sessionId, "s2-agent", modelId = "arithmetic",
                executionMode = if (fullAccess) "full_access" else "workspace"))
            graph.wave2S2.prepareSession(sessionId)
            graph.messageManager.addMessage(sessionId, Message("mixed-user", MessageRole.USER, "验证命令审批"))
            graph.messageManager.addMessage(sessionId, Message("mixed-assistant", MessageRole.ASSISTANT, ""))
            val request = GenerationRequest(sessionId, "mixed-assistant", "mixed-user", "验证命令审批", emptyList(), GenerationRuntimePolicy.BACKGROUND_ALLOWED)
            val started = graph.wave2S2.start(request) as StartGenerationResult.Started
            val terminal = withTimeout(10_000) { graph.generationCoordinator.awaitTaskCompletion(sessionId, started.taskId) }
            if (fullAccess) {
                assertEquals(GenerationPhase.COMPLETED, terminal?.phase)
                assertEquals("approved", Files.readString(outside))
                val output = temporary.resolve("job-output")
                withTimeout(5_000) {
                    while (!Files.exists(output) || Files.size(output) == 0L) kotlinx.coroutines.delay(25)
                }
                assertEquals("background", Files.readString(output))
                assertEquals("host", Files.readString(temporary.resolve("python-output")))
                assertTrue(graph.wave2S2.workingDirectory(sessionId).resolve(".git/HEAD").isFile)
                return@use
            }
            assertEquals(GenerationPhase.WAITING_APPROVAL, terminal?.phase)
            val pending = checkNotNull(graph.sessionRepository.getById(sessionId))
            val approval = checkNotNull(pending.approvalRequest)
            assertEquals(listOf("host"), approval.calls.map { it.toolCallId })
            assertEquals(listOf("read"), pending.messages.filter { it.role == MessageRole.TOOL }.map { it.toolCallId })
            assertFalse(Files.exists(outside))

            graph.approvalManager.resumeGeneration(sessionId, expectedRequest = approval, approved = approve)
            if (approve) assertEquals("approved", Files.readString(outside)) else assertFalse(Files.exists(outside))
            val results = checkNotNull(graph.sessionRepository.getById(sessionId)).messages.filter { it.role == MessageRole.TOOL }
            assertEquals(1, results.count { it.toolCallId == "read" })
            assertEquals(1, results.count { it.toolCallId == "host" })
        }
    }

    @Test
    fun `桌面审批目标解析支持 comfy_run_workflow 固定参数覆写校验`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths()).use { graph ->
            seedSession(graph)
            val session = graph.wave2S2.prepareSession("s2-session")
            val rawGraph = Json.parseToJsonElement(
                """{"1":{"class_type":"TestNode","inputs":{"prompt":"","steps":40}},"2":{"class_type":"SaveImage","inputs":{}}}""",
            ).jsonObject
            graph.comfyModule.repository.saveHost(ComfyHost("host_local", "Local Comfy", "http://127.0.0.1:8188"))
            graph.comfyModule.repository.saveWorkflow(
                ComfyWorkflow(
                    workflowId = "wf_desktop_override",
                    hostId = "host_local",
                    name = "Desktop Override Test",
                    mediaCategory = ComfyMediaCategory.IMAGE,
                    rawWorkflowJson = rawGraph,
                    outputNodeIds = listOf("2"),
                    fields = listOf(
                        WorkflowFieldSpec(key = "prompt", label = "提示词", mutability = FieldMutability.CONTENT, valueType = FieldValueType.TEXT, required = true, nodeId = "1", inputKey = "prompt"),
                        WorkflowFieldSpec(key = "steps", label = "采样步数", mutability = FieldMutability.FIXED, valueType = FieldValueType.INT, defaultValue = JsonPrimitive(40), nodeId = "1", inputKey = "steps"),
                    ),
                    capabilities = MediaCapabilities(setOf(GenerationMode.TEXT)),
                ),
                runPreflight = false,
            )
            val tool = graph.wave2S2.sessionToolResolver.resolveForExecution(session).single { it.function.name == "comfy_run_workflow" }
            val args = buildJsonObject {
                put("workflow_id", "wf_desktop_override")
                putJsonObject("fixed_overrides") { put("steps", 60) }
                put("reason", "验证桌面端固定参数覆写审批目标")
            }
            val expected = ComfyFixedOverrideApprovalPlanner.analyze(graph.comfyModule.repository, args)!!.authorizationTarget
            val actual = graph.wave2S2.approvalTarget(session, tool, args.toString())
            assertEquals(expected, actual)
            assertTrue(ComfyFixedOverrideApprovalPlanner.isOverrideTarget(actual))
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

    private suspend fun seedSession(
        graph: DesktopAppGraph,
        runMode: SessionRunMode = SessionRunMode.BUILTIN,
        title: String = "新对话",
    ) {
        graph.agentRepository.create(Agent("s2-agent", "S2"))
        graph.sessionRepository.create(Session("s2-session", "s2-agent", title = title, modelId = "arithmetic", runMode = runMode))
    }

    private fun paths() = DesktopAppPaths.fromBaseDir(temporary.toRealPath().toFile())

    private fun requireSeatbelt() {
        assumeTrue(System.getProperty("os.name").startsWith("Mac") && Files.isExecutable(Path.of("/usr/bin/sandbox-exec")))
    }
}
