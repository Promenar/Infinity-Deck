package com.promenar.infinity.data.story.studio

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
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
import com.promenar.infinity.data.story.catalog.StoryStageMediaCodec
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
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
