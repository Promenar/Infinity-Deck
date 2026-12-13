package com.promenar.infinity.desktop

import com.promenar.infinity.data.backup.BackupExportOptions
import com.promenar.infinity.data.backup.BackupLayer
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.McpServerEntity
import com.promenar.infinity.data.local.db.entity.McpToolSnapshotEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.model.DocumentScope
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.RagOptions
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
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.repository.WriteResult
import com.promenar.infinity.domain.schedule.ScheduleCreateArgs
import com.promenar.infinity.domain.schedule.ScheduleRunResult
import com.promenar.infinity.domain.schedule.ScheduleTrigger
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.ui.chat.manager.ContextBuilderParams
import com.promenar.infinity.ui.chat.manager.skills.RequestedSkill
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.content.TextContent
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopUnifiedGraphIntegrationTest {
    @TempDir lateinit var temporary: File
    private val paths get() = DesktopAppPaths.fromBaseDir(temporary.canonicalFile)

    @Test
    fun `四波次就绪且已启用 HTTP MCP 与共享工具同表可见`() = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            assertSame(graph.platformServices.providerManager, graph.providerManager)
            assertSame(graph.wave2S2.generationCoordinator, graph.generationCoordinator)
            assertSame(graph.wave3, graph.ragLibrary)
            assertSame(graph.wave4SysSync.backupRuntime, graph.backupRuntime)
            assertSame(graph.wave4StoryRecording.recording, graph.recordingRuntime)
            assertEquals(BackupStartupState.Ready, graph.backupRuntime.state.value)
            assertThrows(IllegalStateException::class.java) {
                DesktopDatabaseFactory.open(paths.databaseFile).close()
            }

            val dao = graph.database.skillDao()
            dao.insertMcpServer(McpServerEntity("fixture", "资料 MCP", "https://mcp.example.test"))
            dao.insertMcpToolSnapshots(listOf(McpToolSnapshotEntity(
                "fixture", "lookup", "查询资料", """{"type":"object","properties":{}}""", 1L,
            )))
            withTimeout(5_000) {
                while (graph.skillRegistry.getAllSkills().none { it.mcpServerId == "fixture" }) delay(20)
            }
            val tools = graph.skillRegistry.getAllSkills()
            assertTrue(tools.map { it.name }.toSet().containsAll(setOf(
                "calculator", "write_file", "knowledge_search", "memory_read", "schedule_create",
                "activate_skill", "install_skill", "theater_media",
            )))
            assertFalse(tools.any { it.name.contains("termux") || it.name.contains("linux") ||
                it.name.contains("tailnet") || it.name == "pet" })
            assertTrue(graph.skillCatalog.scan(null).builtin.none { it.name == "pet-pack-authoring" })
            graph.skillCatalog.installApproved(
                mapOf("SKILL.md" to "---\nname: test-skill\ndescription: 测试技能\n---\n测试正文".encodeToByteArray()),
                overwrite = false, enableAfterInstall = true,
            )
            val skills = graph.wave2S2.skillCatalog.scan(workspace = null)
            assertTrue(skills.requested("/test-skill") is RequestedSkill.Loaded)
        }
    }

    @Test
    fun `资料索引和两类记忆由会话上下文实际读取`() = runBlocking {
        val http = HttpClient(MockEngine { request ->
            val input = Json.parseToJsonElement((request.body as TextContent).text).jsonObject.getValue("input").jsonArray
            val rows = input.indices.joinToString(",") { """{"index":$it,"embedding":[1.0,0.0,0.0]}""" }
            respondOk("""{"data":[$rows],"usage":{"total_tokens":1}}""")
        }) { install(HttpTimeout) }
        try {
            DesktopAppGraph.createEphemeral(paths, router = fixtureRouter(), embeddingHttp = http).use { graph ->
                graph.preferences.open("infinity_settings").edit().putString("preset_embedding_model", MODEL).apply()
                graph.providerManager.refreshAll()
                seedSession(graph)
                val session = graph.wave2S2.prepareSession(SESSION)
                graph.preferences.open(LongTermMemoryPreferences.PREFERENCES_NAME).edit()
                    .putBoolean(LongTermMemoryPreferences.KEY, true).apply()
                graph.wave3.longTermMemoryRepository.save(LongTermMemoryKind.PROJECT, "统一总装资料", "持久项目事实")

                val root = graph.ensureLibraryRoot()
                val document = graph.indexedWorkspace.createFileInWorkspace(
                    root.uuid, "fixture-document", "fixture.txt", "unified library evidence", root.uuid, "/fixture.txt",
                )
                withTimeout(10_000) {
                    while (graph.database.fileEntryDao().getActiveByUuid(root.uuid, document.uuid)?.vectorizedAt == null) delay(20)
                }
                graph.messageManager.addMessage(SESSION, Message("memory-user", MessageRole.USER, "unified memory evidence"))
                graph.messageManager.addMessage(SESSION, Message("memory-assistant", MessageRole.ASSISTANT, "unified memory answer"))
                assertTrue(graph.wave3.memoryManager.addTurnToMemory(
                    SESSION, "unified memory evidence", "unified memory answer", "memory-user", "memory-assistant",
                ) > 0)
                assertTrue(graph.wave2S2.memorySearchPort.searchMemory(session, "unified memory").isNotEmpty())
                val context = graph.wave2S2.contextBuilder.buildContext(ContextBuilderParams(
                    SESSION, "unified evidence", assistantMsgId = "next", session = session, availableToolNames = setOf("memory_read"),
                    ragOptions = RagOptions(documentScope = DocumentScope.KNOWLEDGE_BASE, enableQueryRewrite = false, enableKnowledgeGraph = false),
                ))
                assertTrue(context.ragReferences.any { it.documentId == document.uuid })
                assertTrue(context.finalSystemPrompt.contains("统一总装资料"))
                val edit = graph.fileOperationRepository.writeFileAtomicExact(
                    root.uuid, document.uuid, "revised library evidence", SESSION, document.hash,
                )
                check(edit is WriteResult.Success)
                withTimeout(10_000) {
                    while (graph.database.vectorDao().getByDocIds(listOf(document.uuid))
                            .none { !it.stale && it.content.contains("revised library evidence") }) delay(20)
                }
                graph.indexedWorkspace.permanentDeleteIfHash(root.uuid, document.uuid, edit.newHash)
                assertTrue(graph.database.vectorDao().getByDocIds(listOf(document.uuid)).isEmpty())
                assertFalse(File(root.physicalRootPath, "fixture.txt").exists())
                assertFalse(File(root.physicalRootPath).list().orEmpty().any { it.startsWith(".infinity-delete-") })
            }
        } finally {
            http.close()
            http.coroutineContext[Job]?.join()
        }
    }

    @Test
    fun `排期到期经真实调度器和生成协调器写回系统回合`() = runBlocking {
        val clock = AtomicLong(System.currentTimeMillis())
        DesktopAppGraph.createEphemeral(paths, router = fixtureRouter(), clock = clock::get).use { graph ->
            seedSession(graph)
            val controller = graph.scheduledTaskController
            val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(clock.get() + 60_000), ZoneOffset.UTC)
            val task = controller.create(SESSION, ScheduleCreateArgs("一次检查", "统一排期检查", ScheduleTrigger.Once(at.toString(), "UTC"))).task
            clock.set(checkNotNull(task.nextFireAtMillis))
            controller.reconcile()
            withTimeout(10_000) {
                while (controller.find(task.id)?.lastResult != ScheduleRunResult.COMPLETED) delay(20)
            }
            val messages = checkNotNull(graph.sessionRepository.getById(SESSION)).messages
            assertTrue(messages.any { it.role == MessageRole.USER && it.content.contains("统一排期检查") })
            assertTrue(messages.any { it.role == MessageRole.ASSISTANT && it.content == "排期回合完成" })
        }
    }

    @Test
    fun `加密备份恢复共享配置和会话并刷新录音与技能目录`() = runBlocking {
        val password = "fixture-password".toCharArray()
        try {
            DesktopAppGraph.createEphemeral(paths).use { graph ->
                seedSession(graph)
                val settings = graph.preferences.open("infinity_settings")
                settings.edit().putString("user_name", "恢复测试").apply()
                val skill = graph.skillCatalog.installApproved(
                    mapOf("SKILL.md" to "---\nname: restore-fixture\ndescription: 验证技能恢复\n---\n测试技能".encodeToByteArray()),
                    overwrite = false, enableAfterInstall = true,
                )
                val backup = temporary.resolve("graph.idbk")
                backup.outputStream().use {
                    graph.backupRepository.exportTo(it, BackupExportOptions(
                        encryptPackage = true, password = password, passwordConfirmation = password,
                        layers = setOf(BackupLayer.CORE, BackupLayer.SESSIONS),
                    ))
                }
                val recording = graph.recordingRuntime.controller
                val addedRecording = RecordingSession(
                    "d1fc59e2-a13e-46a7-9709-dcc142d78b84", 1L, "待重载录音", phase = RecordingPhase.Finished,
                )
                graph.recordingStore.write(addedRecording)
                graph.skillCatalog.delete(skill)
                graph.database.sessionDao().deleteById(SESSION)
                settings.edit().clear().apply()
                assertNull(graph.sessionRepository.getById(SESSION))
                val revision = ProviderConfigurationRevision.current()
                val pending = backup.inputStream().use { graph.backupRepository.stageLocalRestore(it, password) }
                graph.backupRepository.authorizePendingRestore(pending.txId)
                graph.wave4SysSync.applyPendingRestore()
                assertEquals(SESSION, graph.sessionRepository.getById(SESSION)?.id)
                assertEquals("恢复测试", settings.getString("user_name"))
                assertTrue(ProviderConfigurationRevision.current() > revision)
                assertTrue(graph.skillCatalog.scan(null).user.any { it.name == "restore-fixture" })
                assertNotSame(recording, graph.recordingRuntime.controller)
                assertTrue(graph.recordingRuntime.controller.state.value.ready)
                assertTrue(graph.recordingRuntime.controller.state.value.sessions.any { it.id == addedRecording.id })
                assertTrue(graph.recordingService.state.value.recordings.any { it.id == addedRecording.id })
                assertTrue(graph.backupRuntime.hasCompletedRestore(pending.txId))
                graph.close()
                graph.close()
            }
            DesktopAppGraph.createEphemeral(paths).use { graph ->
                assertEquals(SESSION, graph.sessionRepository.getById(SESSION)?.id)
            }
        } finally {
            password.fill('\u0000')
        }
    }

    private suspend fun seedSession(graph: DesktopAppGraph) {
        val now = System.currentTimeMillis()
        graph.database.agentDao().insert(AgentEntity("fixture-agent", "测试助手", createdAt = now))
        graph.database.sessionDao().insert(SessionEntity(
            SESSION, "fixture-agent", modelId = MODEL, runMode = SessionRunMode.BUILTIN.name, createdAt = now, updatedAt = now,
        ))
    }

    private fun fixtureRouter() = object : ProviderRequestRouter {
        private val config = UnifiedProviderConfig(ProtocolType.OpenAI_ChatCompletions, "https://models.example.test/v1", "fixture", "fixture-model")
        override fun resolve(modelId: String) = ProviderResolution.Success(ResolvedProviderModel(modelId, "fixture-model", "fixture", "测试路由", config))
        override fun createClient(resolved: ResolvedProviderModel) = UnifiedLlmClient({ config }, protocolFactory = {
            object : LlmProtocol {
                override val protocolType = config.protocolType
                override suspend fun sendPrompt(request: PromptRequest) = flow {
                    emit(StreamChunk.TextDelta("排期回合完成"))
                    emit(StreamChunk.Completed(CompletionReason.END_TURN))
                }
                override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("测试标题")
                override fun cancel() = Unit
            }
        })
    }

    private companion object {
        const val MODEL = "fixture::fixture-model"
        const val SESSION = "unified-session"
    }
}
