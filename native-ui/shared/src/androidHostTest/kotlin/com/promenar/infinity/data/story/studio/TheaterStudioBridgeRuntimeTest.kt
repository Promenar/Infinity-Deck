package com.promenar.infinity.data.story.studio

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.branch.BranchMessageBridge
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.toDomain
import com.promenar.infinity.data.model.toEntity
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.StorySceneAssetDraft
import com.promenar.infinity.data.story.catalog.StoryStageMediaCodec
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPurpose
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.portraitManifest
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.domain.generation.CancellationReason
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.generation.StartGenerationResult
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.ui.chat.ChatStore
import java.io.File
import java.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TheaterStudioBridgeRuntimeTest : StoryTestRoom() {
    private lateinit var scope: CoroutineScope
    private lateinit var chatStore: ChatStore
    private lateinit var workspace: TheaterTestWorkspace
    private lateinit var productionRepo: ProductionRepository
    private lateinit var fakeCoordinator: FakeStudioGenerationCoordinator
    private lateinit var bridge: TheaterStudioBridge
    private var clockMs = 1_700_000_000_000L

    @Before
    fun initBridge() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        chatStore = ChatStore()
        workspace = TheaterTestWorkspace()
        productionRepo = ProductionRepository(db, workspace)
        fakeCoordinator = FakeStudioGenerationCoordinator()
        val messageBridge = object : BranchMessageBridge {
            override suspend fun addMessage(sessionId: String, message: Message) {
                db.messageDao().insert(message.toEntity(sessionId))
                chatStore.updateSession(sessionId) { it.copy(messages = it.messages + message) }
            }

            override fun mirrorPersistedMessage(sessionId: String, message: Message) {
                chatStore.updateSession(sessionId) { it.copy(messages = it.messages + message) }
            }

            override suspend fun mirrorPersistedPendingApprovalState(
                sessionId: String,
                messageId: String,
                toolCallIds: List<String>?,
            ) = Unit
        }
        bridge = TheaterStudioBridge(
            db = db,
            catalog = catalog,
            mediaStore = workspace,
            mediaResolver = workspace,
            productionRepository = productionRepo,
            productionWorkspaceFiles = workspace,
            chatStore = chatStore,
            messageBridge = messageBridge,
            coordinator = fakeCoordinator,
            loadAgent = { null },
            loadSession = { sid -> db.sessionDao().getById(sid)?.toDomain() },
            ensureSessionWorkspace = { sid -> "ws-$sid" to File(assets.root, "ws-$sid").apply { mkdirs() }.absolutePath },
            resolveDefaultModelId = { "test-model" },
            stagingCacheDir = File(assets.root, "cache").apply { mkdirs() },
            scope = scope,
            clock = { clockMs++ },
        )
    }

    @After
    fun closeBridge() {
        scope.cancel()
        runBlocking { productionRepo.shutdown() }
    }

    @Test
    fun createAndBindStudioSessionIsolatesMemoryScopeToSession() = runBlocking {
        val storyRoom = room(cast = listOf(actor("顾清寒")))
        db.agentDao().insert(AgentEntity(id = "agent-1", name = "画师助手", systemPrompt = "", createdAt = clockMs))

        val studioId = bridge.createAndBindStudioSession(storyRoom.sessionId, "agent-1")

        val persistedRoom = requireNotNull(db.storyRoomDao().getRoom(storyRoom.sessionId))
        val studio = requireNotNull(db.sessionDao().getById(studioId)).toDomain()
        assertThat(persistedRoom.studioSessionId).isEqualTo(studioId)
        assertThat(studio.title).contains("剧场画室")
        assertThat(studio.ragOptions?.memoryScope).isEqualTo(ConversationScope.SESSION)
        assertThat(studio.ragOptions?.graphScope).isEqualTo(ConversationScope.SESSION)
        assertThat(studio.ragOptions?.isGlobal).isFalse()
    }

    @Test
    fun dispatchStageMediaCompletesAndPersistsSelectedArtifact() = runBlocking {
        val storyRoom = room(cast = listOf(actor("顾清寒")))
        val anchorId = requireNotNull(db.storyRoomDao().getRoom(storyRoom.sessionId)?.activeHeadMessageId)
        db.agentDao().insert(AgentEntity(id = "agent-studio", name = "剧场画师", systemPrompt = "", createdAt = clockMs))
        val studioId = bridge.createAndBindStudioSession(storyRoom.sessionId, "agent-studio")

        val png = TINY_PNG
        val outputPath = "media/2026-12-20/stage_out.png"
        workspace.seed(studioId, outputPath, png)

        fakeCoordinator.onStart = { req, taskId ->
            db.messageDao().insert(
                Message(
                    id = req.assistantMessageId,
                    role = MessageRole.ASSISTANT,
                    content = "已绘制完成",
                    parentMessageId = req.userMessageId,
                    executionSteps = listOf(
                        ExecutionStep(
                            id = "step-1",
                            type = "tool",
                            toolName = "generate_image",
                            media = listOf(
                                MediaRef(
                                    path = "/$outputPath",
                                    mimeType = "image/png",
                                    kind = MediaKind.IMAGE,
                                    sizeBytes = png.size.toLong(),
                                    width = 1280,
                                    height = 720,
                                ),
                            ),
                        ),
                    ),
                ).toEntity(req.sessionId),
            )
            fakeCoordinator.complete(taskId, req.sessionId, req.assistantMessageId, GenerationPhase.COMPLETED)
        }

        val initial = bridge.dispatchStageMedia(
            TheaterMediaDispatchRequest(
                roomSessionId = storyRoom.sessionId,
                anchorMessageId = anchorId,
                kind = StoryStageMediaKind.IMAGE,
                prompt = "雪夜三号餐车暖黄吊灯",
            ),
        )

        val finished = awaitArtifactStatus(storyRoom.sessionId, initial.id, StoryStageMediaStatus.COMPLETED)
        assertThat(finished.mediaPath).isEqualTo(outputPath)
        assertThat(finished.mimeType).isEqualTo("image/png")
        assertThat(finished.selected).isTrue()
    }

    @Test
    fun dispatchStageMediaStopsAtWaitingApprovalAndSyncsAfterManualCompletion() = runBlocking {
        val storyRoom = room(cast = listOf(actor("顾清寒")))
        val anchorId = requireNotNull(db.storyRoomDao().getRoom(storyRoom.sessionId)?.activeHeadMessageId)
        db.agentDao().insert(AgentEntity(id = "agent-studio2", name = "剧场画师", systemPrompt = "", createdAt = clockMs))
        val studioId = bridge.createAndBindStudioSession(storyRoom.sessionId, "agent-studio2")

        val png = TINY_PNG
        val outputPath = "media/2026-12-20/approved_out.png"
        workspace.seed(studioId, outputPath, png)
        var capturedAssistantId = ""
        var capturedUserId = ""

        fakeCoordinator.onStart = { req, taskId ->
            capturedAssistantId = req.assistantMessageId
            capturedUserId = req.userMessageId.orEmpty()
            fakeCoordinator.complete(taskId, req.sessionId, req.assistantMessageId, GenerationPhase.WAITING_APPROVAL)
        }

        val initial = bridge.dispatchStageMedia(
            TheaterMediaDispatchRequest(
                roomSessionId = storyRoom.sessionId,
                anchorMessageId = anchorId,
                kind = StoryStageMediaKind.IMAGE,
                prompt = "需确认的舞台插画",
            ),
        )

        val waiting = awaitArtifactStatus(storyRoom.sessionId, initial.id, StoryStageMediaStatus.WAITING_APPROVAL)
        assertThat(waiting.mediaPath).isNull()
        assertThat(fakeCoordinator.startCount).isEqualTo(1)

        // 模拟用户在画室会话手动确认并完成工具后，再点同步拉取。
        db.messageDao().insert(
            Message(
                id = capturedAssistantId,
                role = MessageRole.ASSISTANT,
                content = "用户确认后生成完成",
                parentMessageId = capturedUserId,
                executionSteps = listOf(
                    ExecutionStep(
                        id = "step-approved",
                        type = "tool",
                        toolName = "generate_image",
                        media = listOf(
                            MediaRef(
                                path = outputPath,
                                mimeType = "image/png",
                                kind = MediaKind.IMAGE,
                                sizeBytes = png.size.toLong(),
                            ),
                        ),
                    ),
                ),
            ).toEntity(studioId),
        )

        val synced = bridge.syncStageMediaFromStudio(storyRoom.sessionId, initial.id)
        assertThat(synced?.status).isEqualTo(StoryStageMediaStatus.COMPLETED)
        assertThat(synced?.mediaPath).isEqualTo(outputPath)
    }

    @Test
    fun dispatchChapterCompilationSendsStructuredExportPromptToBoundStudioSession() = runBlocking {
        val storyRoom = room(cast = listOf(actor("何瑞斯"), actor("李哲")))
        val unboundErr = runCatching {
            bridge.dispatchChapterCompilation(
                request = TheaterChapterCompileRequest(
                    roomSessionId = storyRoom.sessionId,
                    chapterTitle = "第一章 寒夜入港",
                ),
            )
        }.exceptionOrNull()
        assertThat(unboundErr).isInstanceOf(IllegalArgumentException::class.java)

        db.agentDao().insert(AgentEntity(id = "agent-writer", name = "剧场编审", systemPrompt = "", createdAt = clockMs))
        val studioId = bridge.createAndBindStudioSession(storyRoom.sessionId, "agent-writer")
        var capturedRequest: GenerationRequest? = null
        fakeCoordinator.onStart = { req, taskId ->
            capturedRequest = req
            fakeCoordinator.complete(taskId, req.sessionId, req.assistantMessageId, GenerationPhase.COMPLETED)
        }

        val result = bridge.dispatchChapterCompilation(
            request = TheaterChapterCompileRequest(
                roomSessionId = storyRoom.sessionId,
                chapterTitle = "第一章 寒夜入港",
                fromBookmarkId = "bm-01",
                includeStateDelta = true,
                archiveToLibrary = true,
            ),
        )

        assertThat(result.studioSessionId).isEqualTo(studioId)
        assertThat(fakeCoordinator.startCount).isEqualTo(1)
        val req = requireNotNull(capturedRequest)
        assertThat(req.sessionId).isEqualTo(studioId)
        val userMsg = requireNotNull(db.messageDao().getById(result.userMessageId))
        assertThat(userMsg.content).contains("theater_query")
        assertThat(userMsg.content).contains("export_transcript")
        assertThat(userMsg.content).contains("from_bookmark_id=\"bm-01\"")
        assertThat(userMsg.content).contains("第一章 寒夜入港")
        assertThat(userMsg.content).contains("归档")
    }

    @Test
    fun createStudioWithoutAgentLazilyActivatesBuiltInTheaterAssistantAndWorkshop() = runBlocking {
        val storyRoom = room(cast = listOf(actor("沈清辞")))
        assertThat(db.agentDao().getById(PresetAgents.THEATER_ASSISTANT_ID)).isNull()

        val studioId = bridge.createAndBindStudioSession(storyRoom.sessionId, agentId = null)
        val assistant = db.agentDao().getById(PresetAgents.THEATER_ASSISTANT_ID)
        assertThat(assistant).isNotNull()
        assertThat(assistant?.toolsEnabledByDefault).isTrue()
        val studio = requireNotNull(db.sessionDao().getById(studioId))
        assertThat(studio.agentId).isEqualTo(PresetAgents.THEATER_ASSISTANT_ID)

        val workshopId = bridge.ensureAssetWorkshopSession()
        val workshopIdAgain = bridge.ensureAssetWorkshopSession()
        assertThat(workshopId).isEqualTo(PresetAgents.THEATER_ASSET_WORKSHOP_SESSION_ID)
        assertThat(workshopIdAgain).isEqualTo(workshopId)
        assertThat(db.sessionDao().getById(workshopId)?.agentId).isEqualTo(PresetAgents.THEATER_ASSISTANT_ID)
    }

    @Test
    fun dispatchStageMediaWithReplaceActiveSceneAutoPromotesSceneAtAnchor() = runBlocking {
        assertAutoPromotesScene("media/2026-12-24/rainy_pier.png", linux = false)
        assertAutoPromotesScene("/media/2026-12-24/rainy_pier.png", linux = false)
        assertAutoPromotesScene("/home/session/media/2026-12-24/rainy_pier.png", linux = true)
    }

    private suspend fun assertAutoPromotesScene(outputPath: String, linux: Boolean) {
        val storyRoom = room(cast = listOf(actor("沈清辞")))
        val anchorId = requireNotNull(db.storyRoomDao().getRoom(storyRoom.sessionId)?.activeHeadMessageId)
        val studioId = bridge.createAndBindStudioSession(storyRoom.sessionId, agentId = null)

        if (linux) {
            workspace.linuxSessions += studioId
            db.sessionDao().updateRunMode(studioId, "LINUX", clockMs++)
        }
        workspace.seed(studioId, outputPath, TINY_PNG)
        fakeCoordinator.onStart = { req, taskId ->
            db.messageDao().insert(
                Message(
                    id = req.assistantMessageId,
                    role = MessageRole.ASSISTANT,
                    content = "场景绘制完成",
                    parentMessageId = req.userMessageId,
                    executionSteps = listOf(
                        ExecutionStep(
                            id = "step-scene",
                            type = "tool",
                            toolName = "generate_image",
                            media = listOf(
                                MediaRef(
                                    path = outputPath,
                                    mimeType = "image/png",
                                    kind = MediaKind.IMAGE,
                                    sizeBytes = TINY_PNG.size.toLong(),
                                    width = 1920,
                                    height = 1080,
                                ),
                            ),
                        ),
                    ),
                ).toEntity(req.sessionId),
            )
            fakeCoordinator.complete(taskId, req.sessionId, req.assistantMessageId, GenerationPhase.COMPLETED)
        }

        val initial = bridge.dispatchStageMedia(
            TheaterMediaDispatchRequest(
                roomSessionId = storyRoom.sessionId,
                anchorMessageId = anchorId,
                kind = StoryStageMediaKind.IMAGE,
                purpose = StoryStageMediaPurpose.SCENE_BACKDROP,
                replaceActiveScene = true,
                targetSceneName = "雾港九号码头",
                prompt = "冷蓝细雨中的老式铁桥与昏黄航标灯",
            ),
        )

        val finished = awaitArtifactStatus(storyRoom.sessionId, initial.id, StoryStageMediaStatus.COMPLETED)
        assertThat(finished.replaceActiveScene).isTrue()
        assertThat(finished.purpose).isEqualTo(StoryStageMediaPurpose.SCENE_BACKDROP)
        // 媒体完成与自动换景分别落库，等待换景事务提交。
        val updatedRoom = kotlinx.coroutines.withTimeout(5_000) {
            var current = requireNotNull(db.storyRoomDao().getRoom(storyRoom.sessionId))
            while (current.activeSceneBindingId == null) {
                delay(10)
                current = requireNotNull(db.storyRoomDao().getRoom(storyRoom.sessionId))
            }
            current
        }
        assertThat(bridge.resolveWorkspaceMediaFile(studioId, requireNotNull(finished.mediaPath))).isNotNull()
        assertThat(bridge.resolveWorkspaceMediaFile(studioId, outputPath)).isNotNull()
        if (linux) {
            assertThat(finished.mediaPath).isEqualTo(outputPath)
            val legacy = finished.copy(mediaPath = outputPath.removePrefix("/"))
            val restored = StoryStageMediaCodec.decode(StoryStageMediaCodec.encode(legacy))
            assertThat(restored?.mediaPath).isEqualTo(outputPath)
            assertThat(bridge.resolveWorkspaceMediaFile(studioId, requireNotNull(legacy.mediaPath))).isNotNull()
        } else {
            assertThat(finished.mediaPath).isEqualTo(outputPath.removePrefix("/"))
        }
        val sceneEvents = db.storyArtifactDao().getArtifacts(storyRoom.sessionId, StoryArtifactKind.SCENE_CHANGE_EVENT.name)
        assertThat(sceneEvents.map { it.anchorMessageId }).contains(anchorId)
        assertThat(updatedRoom.activeSceneBindingId).isNotNull()
        val boundScene = db.storySceneAssetDao().listRoomScenes(storyRoom.sessionId)
            .firstOrNull { it.id == updatedRoom.activeSceneBindingId }
        assertThat(boundScene?.name).isEqualTo("雾港九号码头")
        assertThat(boundScene?.manifest()?.default?.path).isNotNull()
    }

    @Test
    fun dispatchAssetGenerationUpdatesCharacterPortraitAndScenePrimaryImage() = runBlocking {
        val card = catalog.saveCharacter(
            CharacterCardEntity(
                id = storyId(),
                name = "林墨",
                personality = "冷静克制",
                createdAt = clockMs,
                updatedAt = clockMs,
            ),
        )
        val scene = catalog.createSceneAsset(StorySceneAssetDraft(name = "雾港旧书店", atmosphere = "暖黄煤油灯"))
        val workshopId = bridge.ensureAssetWorkshopSession()
        val charOut = "media/2026-12-24/linmo_portrait.png"
        val sceneOut = "media/2026-12-24/bookstore.png"
        workspace.seed(workshopId, charOut, TINY_PNG)
        workspace.seed(workshopId, sceneOut, TINY_PNG)

        var currentOut = charOut
        fakeCoordinator.onStart = { req, taskId ->
            db.messageDao().insert(
                Message(
                    id = req.assistantMessageId,
                    role = MessageRole.ASSISTANT,
                    content = "已绘制",
                    parentMessageId = req.userMessageId,
                    executionSteps = listOf(
                        ExecutionStep(
                            id = "step-asset",
                            type = "tool",
                            toolName = "generate_image",
                            media = listOf(
                                MediaRef(
                                    path = "/$currentOut",
                                    mimeType = "image/png",
                                    kind = MediaKind.IMAGE,
                                    sizeBytes = TINY_PNG.size.toLong(),
                                ),
                            ),
                        ),
                    ),
                ).toEntity(req.sessionId),
            )
            fakeCoordinator.complete(taskId, req.sessionId, req.assistantMessageId, GenerationPhase.COMPLETED)
        }

        val charRes = bridge.dispatchAssetGeneration(
            TheaterAssetGenerationRequest(
                target = TheaterAssetGenerationTarget.CharacterMainPortrait(card.id),
                feedbackNote = "衣领加上暗银胸针",
            ),
        )
        assertThat(charRes.appliedCount).isEqualTo(1)
        assertThat(catalog.getCharacter(card.id)?.portraitManifest()?.default?.path).isNotNull()

        currentOut = sceneOut
        val sceneRes = bridge.dispatchAssetGeneration(
            TheaterAssetGenerationRequest(
                target = TheaterAssetGenerationTarget.ScenePrimaryImage(scene.id),
                feedbackNote = "窗外增加细雨反光",
            ),
        )
        assertThat(sceneRes.appliedCount).isEqualTo(1)
        assertThat(catalog.getScene(scene.id)?.manifest()?.default?.path).isNotNull()
    }

    private suspend fun awaitArtifactStatus(
        roomId: String,
        mediaId: String,
        expected: StoryStageMediaStatus,
    ) = run {
        repeat(100) {
            val row = db.storyArtifactDao().getArtifacts(roomId, StoryArtifactKind.STAGE_MEDIA.name)
                .firstOrNull { it.itemKey == mediaId }
            val payload = row?.let { StoryStageMediaCodec.decode(it.payloadJson) }
            if (payload?.status == expected) return@run payload
            delay(25)
        }
        error("等待舞台媒体状态 $expected 超时")
    }

    private class FakeStudioGenerationCoordinator : GenerationCoordinator {
        var startCount = 0
        var onStart: (suspend (GenerationRequest, String) -> Unit)? = null
        private val pending = mutableMapOf<String, CompletableDeferred<GenerationTaskSnapshot?>>()
        override val sessions = MutableStateFlow<Map<String, GenerationTaskSnapshot>>(emptyMap())
        override val active = MutableStateFlow<GenerationTaskSnapshot?>(null)
        private val sessionFlows = mutableMapOf<String, MutableStateFlow<GenerationTaskSnapshot?>>()

        override fun observe(sessionId: String): StateFlow<GenerationTaskSnapshot?> =
            sessionFlows.getOrPut(sessionId) { MutableStateFlow(null) }

        override suspend fun start(request: GenerationRequest): StartGenerationResult = start(request) { true }

        override suspend fun start(request: GenerationRequest, onAdmission: (String) -> Boolean): StartGenerationResult {
            startCount++
            val taskId = "task-$startCount"
            onAdmission(taskId)
            pending[taskId] = CompletableDeferred()
            onStart?.invoke(request, taskId)
            return StartGenerationResult.Started(taskId)
        }

        fun complete(taskId: String, sessionId: String, assistantId: String, phase: GenerationPhase) {
            val snap = GenerationTaskSnapshot(
                taskId = taskId,
                sessionId = sessionId,
                assistantMessageId = assistantId,
                phase = phase,
                generatedChars = 0,
                startedAt = 1L,
            )
            sessionFlows.getOrPut(sessionId) { MutableStateFlow(null) }.value = snap
            pending[taskId]?.complete(snap)
        }

        override suspend fun awaitTaskCompletion(sessionId: String, taskId: String): GenerationTaskSnapshot? =
            pending[taskId]?.await()

        override fun cancel(taskId: String, reason: CancellationReason): Boolean {
            pending[taskId]?.complete(null)
            return true
        }

        override fun acknowledgeTerminal(taskId: String): Boolean = true
        override fun release(sessionId: String, discardTerminal: Boolean) = Unit
        override fun release(sessionId: String, expectedTaskId: String, discardTerminal: Boolean) = Unit
    }

    private companion object {
        val TINY_PNG: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR4nGNgYAAAAAMAAbitOmMAAAAASUVORK5CYII=",
        )
    }
}
