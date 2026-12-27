package com.promenar.infinity.data.story.studio

import com.promenar.infinity.data.workspace.LinuxSessionPaths
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.agent.ensureTheaterAssistantAgent
import com.promenar.infinity.data.branch.BranchMessageBridge
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.toDomain
import com.promenar.infinity.data.model.toEntity
import com.promenar.infinity.data.production.ProductionWorkspaceFiles
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaPurpose
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.catalog.portraitManifest
import com.promenar.infinity.data.story.catalog.soulProfile
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.orchestration.EXPRESSION_EVENT_KIND
import com.promenar.infinity.data.story.orchestration.StoryExpressionHistory
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.domain.generation.CancellationReason
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.generation.GenerationInteractionMode
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.StartGenerationResult
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.domain.media.WorkspaceMediaStore
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.usecase.IdGenerator
import com.promenar.infinity.domain.usecase.newSessionDefaults
import com.promenar.infinity.ui.chat.ChatStore
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 资产编辑页一键委派画室智能体绘制或微调的目标类型。 */
sealed class TheaterAssetGenerationTarget {
    data class CharacterMainPortrait(val cardId: String) : TheaterAssetGenerationTarget()
    data class CharacterExpression(val cardId: String, val mood: StoryMood) : TheaterAssetGenerationTarget()
    data class CharacterBatchExpressions(val cardId: String, val moods: List<StoryMood>) : TheaterAssetGenerationTarget()
    data class ScenePrimaryImage(val sceneId: String) : TheaterAssetGenerationTarget()
    data class SceneViewVariant(val sceneId: String, val viewLabel: String) : TheaterAssetGenerationTarget()
}

/** 资产编辑页向画室会话派发绘制或单行微调意见的请求。 */
data class TheaterAssetGenerationRequest(
    val target: TheaterAssetGenerationTarget,
    val feedbackNote: String = "",
    val studioSessionId: String? = null,
)

/** 资产编辑页单轮绘制或微调的回执。 */
data class TheaterAssetGenerationResult(
    val studioSessionId: String,
    val appliedCount: Int,
    val waitingApproval: Boolean = false,
    val message: String,
)

/** 委派房间绑定协作者智能体会话整编小说章节的请求。 */
data class TheaterChapterCompileRequest(
    val roomSessionId: String,
    val chapterTitle: String,
    val fromBookmarkId: String? = null,
    val toBookmarkId: String? = null,
    val recentLimit: Int? = null,
    val includeStateDelta: Boolean = true,
    val archiveToLibrary: Boolean = false,
)

/** 协作者智能体章节整编派发回执。 */
data class TheaterChapterCompileResult(
    val studioSessionId: String,
    val userMessageId: String,
    val assistantMessageId: String,
    val chapterTitle: String,
)

/**
 * 剧场视觉画室与协作者运行时协调桥：
 * - 严格按用户显式触发执行单轮画室派发；
 * - 遇到 WAITING_APPROVAL / WAITING_INPUT 立即落盘等待状态并停止，绝不绕过审批或自动续跑；
 * - 复用现有普通会话执行链（[ChatStore]、[BranchMessageBridge]、[GenerationCoordinator]），
 *   原生获得会话工作区、工具体系与局域网 CAS 同步能力。
 */
class TheaterStudioBridge(
    private val db: InfinityDatabase,
    private val catalog: StoryCatalogRepository,
    private val mediaStore: WorkspaceMediaStore,
    private val mediaResolver: WorkspaceMediaResolver,
    private val productionRepository: ProductionRepository,
    private val productionWorkspaceFiles: ProductionWorkspaceFiles,
    private val chatStore: ChatStore,
    private val messageBridge: BranchMessageBridge,
    private val coordinator: GenerationCoordinator,
    private val loadAgent: suspend (String) -> Agent?,
    private val loadSession: suspend (String) -> Session?,
    private val ensureSessionWorkspace: suspend (String) -> Pair<String, String>?,
    private val resolveDefaultModelId: () -> String?,
    private val stagingCacheDir: File,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val access = StoryAccessPolicy(db)
    private val runs = StoryRunStore(db, access, clock)
    private val referenceBridge = TheaterReferenceBridge(mediaStore, mediaResolver)
    private val productionExporter = TheaterProductionExporter(
        db = db,
        productionRepository = productionRepository,
        workspaceFiles = productionWorkspaceFiles,
        mediaResolver = mediaResolver,
        access = access,
        clock = clock,
    )
    private val activeJobs = ConcurrentHashMap<String, Job>()

    /**
     * 创建记忆严格隔离（SESSION 范围）的普通智能体会话，并立即绑定为当前房间画室。
     * 未指定 [agentId] 或指向内置「剧场助手」时，先按需幂等激活内置「剧场助手」并继承其模型与提示词配置。
     */
    suspend fun createAndBindStudioSession(roomSessionId: String, agentId: String? = null): String = withContext(Dispatchers.IO) {
        val roomSession = requireNotNull(db.storyRoomDao().getSession(roomSessionId)) { "剧场房间不存在" }
        val now = clock()
        val effectiveAgentId = if (agentId.isNullOrBlank() || PresetAgents.isTheaterAssistant(agentId)) {
            ensureTheaterAssistantAgent(db, now).id
        } else {
            agentId
        }
        val agent = loadAgent(effectiveAgentId)
        val studioId = IdGenerator.session()
        val base = newSessionDefaults(
            sessionId = studioId,
            agentId = effectiveAgentId,
            agent = agent,
            fallbackModelId = resolveDefaultModelId(),
            globalRagConfig = RagConfiguration(),
            now = now,
        )
        val isolatedRag: RagOptions = (base.ragOptions ?: RagOptions()).copy(
            memoryScope = ConversationScope.SESSION,
            graphScope = ConversationScope.SESSION,
            isGlobal = false,
        )
        val studioTitle = "剧场画室 · ${roomSession.title.trim().take(40).ifBlank { "未命名房间" }}"
        val session = base.copy(
            title = studioTitle,
            ragOptions = isolatedRag,
        )
        db.sessionDao().insert(session.toEntity())
        val ws = runCatching { ensureSessionWorkspace(studioId) }.getOrNull()
        val hydrated = if (ws != null) {
            session.copy(workspaceRootUuid = ws.first, workspacePath = ws.second, updatedAt = clock()).also {
                db.sessionDao().update(it.toEntity())
            }
        } else {
            session
        }
        chatStore.upsertSession(hydrated)
        catalog.bindStudioSession(roomSessionId, studioId)
        studioId
    }

    /**
     * 获取或按需创建「剧场助手」名下的固定公共资产工坊会话（供脱离具体房间的角色库/场景库绘制统一复用画风）。
     */
    suspend fun ensureAssetWorkshopSession(preferredSessionId: String? = null): String = withContext(Dispatchers.IO) {
        val preferred = preferredSessionId?.takeIf(String::isNotBlank)
        if (preferred != null) {
            val row = db.sessionDao().getById(preferred)
            if (row != null && row.sessionMode != "theater" && row.agentId != "__system__") {
                return@withContext row.id
            }
        }
        val now = clock()
        val assistant = ensureTheaterAssistantAgent(db, now)
        val workshopId = PresetAgents.THEATER_ASSET_WORKSHOP_SESSION_ID
        val existing = db.sessionDao().getById(workshopId)
        if (existing != null) {
            if (existing.workspaceRootUuid.isNullOrBlank()) {
                runCatching { ensureSessionWorkspace(workshopId) }.getOrNull()?.let { (rootUuid, path) ->
                    val updated = existing.copy(workspaceRootUuid = rootUuid, workspacePath = path, updatedAt = clock())
                    db.sessionDao().update(updated)
                    chatStore.upsertSession(updated.toDomain())
                }
            }
            return@withContext existing.id
        }
        val agent = loadAgent(assistant.id)
        val base = newSessionDefaults(
            sessionId = workshopId,
            agentId = assistant.id,
            agent = agent,
            fallbackModelId = resolveDefaultModelId(),
            globalRagConfig = RagConfiguration(),
            now = now,
        )
        val isolatedRag = (base.ragOptions ?: RagOptions()).copy(
            memoryScope = ConversationScope.SESSION,
            graphScope = ConversationScope.SESSION,
            isGlobal = false,
        )
        val session = base.copy(
            title = "剧场助手 · 资产工坊",
            ragOptions = isolatedRag,
        )
        db.sessionDao().insert(session.toEntity())
        val ws = runCatching { ensureSessionWorkspace(workshopId) }.getOrNull()
        val hydrated = if (ws != null) {
            session.copy(workspaceRootUuid = ws.first, workspacePath = ws.second, updatedAt = clock()).also {
                db.sessionDao().update(it.toEntity())
            }
        } else {
            session
        }
        chatStore.upsertSession(hydrated)
        workshopId
    }

    suspend fun bindExistingStudioSession(roomSessionId: String, studioSessionId: String) {
        withContext(Dispatchers.IO) {
            catalog.bindStudioSession(roomSessionId, studioSessionId)
        }
    }

    suspend fun unbindStudioSession(roomSessionId: String) {
        withContext(Dispatchers.IO) {
            catalog.unbindStudioSession(roomSessionId)
        }
    }

    /** 将用户确认的绘图/生视频请求送入绑定画室执行，并异步跟踪回写舞台媒体产物。 */
    suspend fun dispatchStageMedia(request: TheaterMediaDispatchRequest): StoryStageMediaPayload = withContext(Dispatchers.IO) {
        val room = requireNotNull(db.storyRoomDao().getRoom(request.roomSessionId)) { "剧场房间不存在" }
        val studioSessionId = requireNotNull(room.studioSessionId?.takeIf(String::isNotBlank)) { "请先为当前房间绑定画室会话" }
        val anchor = requireNotNull(db.storyRoomDao().getMessage(request.roomSessionId, request.anchorMessageId)) {
            "目标剧场消息不存在"
        }
        val studioConfig = room.playerSnapshot().roomConfig.studio
        val allParticipants = db.storyRoomDao().getParticipants(request.roomSessionId)
        val selectedParticipants = if (request.participantIds.isNotEmpty()) {
            val wanted = request.participantIds.toSet()
            allParticipants.filter { it.id in wanted }
        } else {
            emptyList()
        }
        val scopeView = access.openScope(request.roomSessionId, room.theaterStudioViewer(), com.promenar.infinity.data.story.access.StoryReader.Player)
        val moods = StoryExpressionHistory(
            scopeView.activeChain,
            db.storyArtifactDao().getArtifacts(request.roomSessionId, EXPRESSION_EVENT_KIND),
            scopeView.access,
            scopeView.viewer,
        ).latestMoods()
        val roomScenes = catalog.listRoomScenes(request.roomSessionId)
        val selectedScenes = if (request.sceneBindingIds.isNotEmpty()) {
            val wanted = request.sceneBindingIds.toSet()
            roomScenes.filter { it.id in wanted }
        } else {
            emptyList()
        }

        val preparedRefs = referenceBridge.prepare(
            studioSessionId = studioSessionId,
            participants = selectedParticipants,
            actorMoods = moods,
            scenes = selectedScenes,
            firstFrameWorkspacePath = request.firstFrameWorkspacePath,
            extraWorkspacePaths = request.extraReferenceWorkspacePaths,
        )

        val effectiveTurnExcerpt = request.turnExcerpt.ifBlank { anchor.content.trim().take(360) }
        val effectivePrompt = request.prompt.trim().ifBlank { effectiveTurnExcerpt.take(160) }
        val normalizedRequest = request.copy(
            prompt = effectivePrompt,
            aspectRatio = request.aspectRatio.ifBlank { studioConfig.defaultAspectRatio },
            durationSeconds = if (request.kind == StoryStageMediaKind.VIDEO) {
                request.durationSeconds ?: studioConfig.defaultVideoDurationSeconds
            } else null,
            turnExcerpt = effectiveTurnExcerpt,
        )
        val taskPrompt = buildStudioMediaTaskPrompt(
            request = normalizedRequest,
            styleAnchor = studioConfig.styleAnchor,
            references = preparedRefs.items,
        )

        val now = clock()
        val mediaId = "stage_${UUID.randomUUID()}"
        val effectivePurpose = if (normalizedRequest.kind == StoryStageMediaKind.IMAGE && normalizedRequest.replaceActiveScene) {
            StoryStageMediaPurpose.SCENE_BACKDROP
        } else {
            normalizedRequest.purpose
        }
        val initialPayload = StoryStageMediaPayload(
            id = mediaId,
            kind = normalizedRequest.kind,
            status = StoryStageMediaStatus.RUNNING,
            prompt = effectivePrompt,
            aspectRatio = normalizedRequest.aspectRatio,
            durationSeconds = normalizedRequest.durationSeconds,
            studioSessionId = studioSessionId,
            referenceLabels = preparedRefs.items.map { it.label },
            sceneBindingId = normalizedRequest.sceneBindingIds.firstOrNull(),
            participantIds = normalizedRequest.participantIds,
            selected = true,
            purpose = effectivePurpose,
            replaceActiveScene = normalizedRequest.kind == StoryStageMediaKind.IMAGE &&
                (normalizedRequest.replaceActiveScene || effectivePurpose == StoryStageMediaPurpose.SCENE_BACKDROP),
            targetSceneName = normalizedRequest.targetSceneName?.trim()?.takeIf(String::isNotBlank),
            createdAt = now,
            updatedAt = now,
        )
        val persisted = runs.upsertStageMediaArtifact(request.roomSessionId, request.anchorMessageId, initialPayload)
        if (!request.suggestionId.isNullOrBlank()) {
            runCatching { runs.dismissMediaSuggestionArtifact(request.roomSessionId, request.suggestionId) }
        }

        val job = scope.launch(Dispatchers.IO) {
            runStudioGenerationTurn(
                roomSessionId = request.roomSessionId,
                anchorMessageId = request.anchorMessageId,
                studioSessionId = studioSessionId,
                mediaId = mediaId,
                initialPayload = persisted,
                taskPrompt = taskPrompt,
            )
        }
        activeJobs[mediaId] = job
        job.invokeOnCompletion { activeJobs.remove(mediaId, job) }
        persisted
    }

    /** 复用房间绑定的协作者智能体会话（studioSessionId），派发基于干净实录的小说章节整编任务。 */
    suspend fun dispatchChapterCompilation(
        request: TheaterChapterCompileRequest,
    ): TheaterChapterCompileResult = withContext(Dispatchers.IO) {
        val room = requireNotNull(db.storyRoomDao().getRoom(request.roomSessionId)) { "剧场房间不存在" }
        val roomSession = requireNotNull(db.storyRoomDao().getSession(request.roomSessionId)) { "剧场房间会话不存在" }
        val studioSessionId = requireNotNull(room.studioSessionId?.takeIf(String::isNotBlank)) {
            "请先为当前剧场房间绑定协作者会话"
        }
        val chapterTitle = request.chapterTitle.trim().take(80)
        require(chapterTitle.isNotEmpty()) { "请输入目标章节名" }

        val slug = chapterTitle
            .replace(Regex("""[\\/:*?"<>|\s]+"""), "_")
            .trim('_')
            .take(48)
            .ifBlank { "chapter_${clock()}" }
        val targetPath = "chapters/$slug.md"
        val queryArgs = buildList {
            add("action=\"export_transcript\"")
            add("room_id=\"${request.roomSessionId}\"")
            request.fromBookmarkId?.takeIf(String::isNotBlank)?.let { add("from_bookmark_id=\"$it\"") }
            request.toBookmarkId?.takeIf(String::isNotBlank)?.let { add("to_bookmark_id=\"$it\"") }
            if (request.fromBookmarkId.isNullOrBlank() && request.toBookmarkId.isNullOrBlank() && request.recentLimit != null) {
                add("recent_limit=${request.recentLimit.coerceIn(1, 200)}")
            }
            add("include_director_cues=false")
            add("include_state_delta=${request.includeStateDelta}")
        }.joinToString(", ")

        val taskPrompt = buildString {
            appendLine("请将剧场房间「${roomSession.title}」的本段剧内实录整编为可发布的小说章节正文。")
            appendLine()
            appendLine("## 执行步骤")
            appendLine("1. 首先调用工具 `theater_query($queryArgs)` 读取已自动剔除戏外导演指令的干净实录与状态摘要。")
            appendLine("2. 严格依据实录中实际发生的剧情、台词、人物动作与环境细节，保持原有长篇文风与第三人称群像视角，润色整编为连贯的文学章节正文「$chapterTitle」；不得编造未发生的关键转折，不得残留任何戏外导演指令、系统提示或数值面板。")
            appendLine("3. 将完整章节 Markdown 正文写入当前会话工作区 `$targetPath`。")
            if (request.archiveToLibrary) {
                appendLine("4. 写入工作区完成后，使用资料库/知识库工具将该章节归档至资料库，供后续剧场幕次检索。")
            }
            appendLine()
            append("完成后简要回报成稿字数、工作区路径及核心剧情节点摘要。")
        }

        val compileId = "chapter_${UUID.randomUUID()}"
        val userMsgId = "studio_u_$compileId"
        val assistantMsgId = "studio_a_$compileId"
        val started = chatStore.turnAdmission.withLock(studioSessionId) {
            val loaded = chatStore.getOrLoadSession(studioSessionId) { loadSession(studioSessionId) }
                ?: error("协作者会话不存在或已删除")
            if (coordinator.isSessionBusy(studioSessionId)) {
                error("协作者会话正在执行其他任务，请稍候再试")
            }
            val now = clock()
            messageBridge.addMessage(
                studioSessionId,
                Message(
                    id = userMsgId,
                    role = MessageRole.USER,
                    content = taskPrompt,
                    createdAt = now,
                ),
            )
            messageBridge.addMessage(
                studioSessionId,
                Message(
                    id = assistantMsgId,
                    role = MessageRole.ASSISTANT,
                    content = "",
                    parentMessageId = userMsgId,
                    modelId = loaded.modelId,
                    createdAt = now + 1L,
                ),
            )
            coordinator.start(
                GenerationRequest(
                    sessionId = studioSessionId,
                    assistantMessageId = assistantMsgId,
                    userMessageId = userMsgId,
                    userContent = taskPrompt,
                    imageDataUrls = emptyList(),
                    runtimePolicy = GenerationRuntimePolicy.BACKGROUND_ALLOWED,
                    requestId = compileId,
                    interactionMode = GenerationInteractionMode.INTERACTIVE,
                ),
            )
        }
        when (started) {
            is StartGenerationResult.Started,
            is StartGenerationResult.Queued,
            is StartGenerationResult.Existing -> TheaterChapterCompileResult(
                studioSessionId = studioSessionId,
                userMessageId = userMsgId,
                assistantMessageId = assistantMsgId,
                chapterTitle = chapterTitle,
            )
            is StartGenerationResult.Busy -> error("协作者会话正在执行其他任务，请稍候再试")
            is StartGenerationResult.Rejected -> error("协作者会话未接受任务：${started.error.code}")
        }
    }

    private suspend fun runStudioGenerationTurn(
        roomSessionId: String,
        anchorMessageId: String,
        studioSessionId: String,
        mediaId: String,
        initialPayload: StoryStageMediaPayload,
        taskPrompt: String,
    ) {
        val userMsgId = "studio_u_$mediaId"
        val assistantMsgId = "studio_a_$mediaId"
        var payload = initialPayload
        var taskId: String? = null
        try {
            val started = chatStore.turnAdmission.withLock(studioSessionId) {
                val loaded = chatStore.getOrLoadSession(studioSessionId) { loadSession(studioSessionId) }
                    ?: error("画室会话不存在或已删除")
                if (coordinator.isSessionBusy(studioSessionId)) {
                    error("画室正在执行其他任务，请稍候再试")
                }
                val now = clock()
                messageBridge.addMessage(
                    studioSessionId,
                    Message(
                        id = userMsgId,
                        role = MessageRole.USER,
                        content = taskPrompt,
                        createdAt = now,
                    ),
                )
                messageBridge.addMessage(
                    studioSessionId,
                    Message(
                        id = assistantMsgId,
                        role = MessageRole.ASSISTANT,
                        content = "",
                        parentMessageId = userMsgId,
                        modelId = loaded.modelId,
                        createdAt = now + 1L,
                    ),
                )
                coordinator.start(
                    GenerationRequest(
                        sessionId = studioSessionId,
                        assistantMessageId = assistantMsgId,
                        userMessageId = userMsgId,
                        userContent = taskPrompt,
                        imageDataUrls = emptyList(),
                        runtimePolicy = GenerationRuntimePolicy.BACKGROUND_ALLOWED,
                        requestId = mediaId,
                        interactionMode = GenerationInteractionMode.INTERACTIVE,
                    ),
                )
            }

            taskId = when (started) {
                is StartGenerationResult.Started -> started.taskId
                is StartGenerationResult.Queued -> started.taskId
                is StartGenerationResult.Existing -> started.snapshot.taskId
                is StartGenerationResult.Busy -> error("画室正在执行其他任务，请稍候再试")
                is StartGenerationResult.Rejected -> error("画室未接受任务：${started.error.code}")
            }

            payload = runs.upsertStageMediaArtifact(
                roomSessionId,
                anchorMessageId,
                payload.copy(
                    status = if (started is StartGenerationResult.Queued) StoryStageMediaStatus.QUEUED else StoryStageMediaStatus.RUNNING,
                    studioMessageId = assistantMsgId,
                    studioTaskId = taskId,
                ),
            )

            val terminal = coordinator.awaitTaskCompletion(studioSessionId, taskId)
            if (terminal?.phase != GenerationPhase.PERSISTENCE_FAILED) {
                coordinator.acknowledgeTerminal(taskId)
            }
            coordinator.release(studioSessionId, taskId)

            when (terminal?.phase) {
                GenerationPhase.WAITING_APPROVAL,
                GenerationPhase.WAITING_INPUT -> {
                    runs.upsertStageMediaArtifact(
                        roomSessionId,
                        anchorMessageId,
                        payload.copy(status = StoryStageMediaStatus.WAITING_APPROVAL, errorMessage = null),
                    )
                }

                GenerationPhase.CANCELLED -> {
                    runs.upsertStageMediaArtifact(
                        roomSessionId,
                        anchorMessageId,
                        payload.copy(status = StoryStageMediaStatus.CANCELLED, errorMessage = null),
                    )
                }

                GenerationPhase.FAILED,
                GenerationPhase.PERSISTENCE_FAILED -> {
                    val reason = terminal.error?.failure?.technical?.takeIf(String::isNotBlank)
                        ?: terminal.error?.code?.name
                        ?: "画室生成失败"
                    runs.upsertStageMediaArtifact(
                        roomSessionId,
                        anchorMessageId,
                        payload.copy(status = StoryStageMediaStatus.FAILED, errorMessage = reason),
                    )
                }

                else -> {
                    val turnMessages = readStudioTurnMessages(studioSessionId, userMsgId)
                    val produced = extractProducedStageMedia(turnMessages, payload.kind)
                    if (produced != null) {
                        val completed = runs.upsertStageMediaArtifact(
                            roomSessionId,
                            anchorMessageId,
                            payload.copy(
                                status = StoryStageMediaStatus.COMPLETED,
                                mediaPath = theaterStoredMediaPath(produced.path),
                                mimeType = produced.mimeType,
                                width = produced.width,
                                height = produced.height,
                                selected = true,
                                errorMessage = null,
                            ),
                        )
                        runCatching { runs.selectStageMediaCandidate(roomSessionId, mediaId) }
                        maybeAutoApplySceneBackdrop(roomSessionId, anchorMessageId, completed)
                    } else {
                        val studioRow = db.sessionDao().getById(studioSessionId)
                        if (studioRow?.approvalRequest != null || studioRow?.loopStatus == "waiting_approval") {
                            runs.upsertStageMediaArtifact(
                                roomSessionId,
                                anchorMessageId,
                                payload.copy(status = StoryStageMediaStatus.WAITING_APPROVAL, errorMessage = null),
                            )
                        } else {
                            runs.upsertStageMediaArtifact(
                                roomSessionId,
                                anchorMessageId,
                                payload.copy(
                                    status = StoryStageMediaStatus.FAILED,
                                    errorMessage = "画室本次未产出媒体文件，可前往画室查看详情",
                                ),
                            )
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                taskId?.let { coordinator.cancel(it, CancellationReason.USER) }
                runCatching {
                    runs.upsertStageMediaArtifact(
                        roomSessionId,
                        anchorMessageId,
                        payload.copy(status = StoryStageMediaStatus.CANCELLED, errorMessage = null),
                    )
                }
            }
            throw cancelled
        } catch (failure: Exception) {
            withContext(NonCancellable) {
                runCatching {
                    runs.upsertStageMediaArtifact(
                        roomSessionId,
                        anchorMessageId,
                        payload.copy(
                            status = StoryStageMediaStatus.FAILED,
                            errorMessage = failure.message?.take(240) ?: failure.javaClass.simpleName,
                        ),
                    )
                }
            }
        }
    }

    /** 取消正在运行的舞台媒体任务。 */
    suspend fun cancelStageMedia(roomSessionId: String, mediaId: String) = withContext(Dispatchers.IO) {
        activeJobs.remove(mediaId)?.cancel()
        val row = db.storyArtifactDao().getArtifacts(roomSessionId, StoryArtifactKind.STAGE_MEDIA.name)
            .firstOrNull { it.itemKey == mediaId } ?: return@withContext
        val payload = com.promenar.infinity.data.story.catalog.StoryStageMediaCodec.decode(row.payloadJson) ?: return@withContext
        payload.studioTaskId?.let { coordinator.cancel(it, CancellationReason.USER) }
        if (payload.status != StoryStageMediaStatus.COMPLETED) {
            runs.upsertStageMediaArtifact(
                roomSessionId,
                row.anchorMessageId,
                payload.copy(status = StoryStageMediaStatus.CANCELLED, errorMessage = null),
            )
        }
    }

    /** 用户在画室会话手动确认审批并跑完后，同步拉取最新产出的舞台媒体文件。 */
    suspend fun syncStageMediaFromStudio(roomSessionId: String, mediaId: String): StoryStageMediaPayload? =
        withContext(Dispatchers.IO) {
            val row = db.storyArtifactDao().getArtifacts(roomSessionId, StoryArtifactKind.STAGE_MEDIA.name)
                .firstOrNull { it.itemKey == mediaId } ?: return@withContext null
            val payload = com.promenar.infinity.data.story.catalog.StoryStageMediaCodec.decode(row.payloadJson)
                ?: return@withContext null
            val turnMessages = readStudioTurnMessages(payload.studioSessionId, "studio_u_$mediaId")
            val produced = extractProducedStageMedia(turnMessages, payload.kind) ?: return@withContext payload
            val updated = runs.upsertStageMediaArtifact(
                roomSessionId,
                row.anchorMessageId,
                payload.copy(
                    status = StoryStageMediaStatus.COMPLETED,
                    mediaPath = theaterStoredMediaPath(produced.path),
                    mimeType = produced.mimeType,
                    width = produced.width,
                    height = produced.height,
                    selected = true,
                    errorMessage = null,
                ),
            )
            runCatching { runs.selectStageMediaCandidate(roomSessionId, mediaId) }
            maybeAutoApplySceneBackdrop(roomSessionId, row.anchorMessageId, updated)
            updated
        }

    /**
     * 资产管理页（角色库 / 场景库）一键委派画室智能体绘制或原地微调，并在完成后自动回填资产槽位。
     * 严格遵守单轮受控执行：遇到 WAITING_APPROVAL / WAITING_INPUT 立即停止并返回等待状态，绝不绕过审批。
     */
    suspend fun dispatchAssetGeneration(
        request: TheaterAssetGenerationRequest,
    ): TheaterAssetGenerationResult = withContext(Dispatchers.IO) {
        val studioSessionId = ensureAssetWorkshopSession(request.studioSessionId)
        val note = request.feedbackNote.trim()
        when (val target = request.target) {
            is TheaterAssetGenerationTarget.CharacterMainPortrait -> {
                val card = requireNotNull(catalog.getCharacter(target.cardId)) { "角色卡不存在" }
                val refPath = stageAssetReferenceFile(studioSessionId, card.portraitManifest().default?.path, "char_${card.id}_main")
                val prompt = buildCharacterAssetPrompt(card, mood = null, refPath = refPath, feedbackNote = note)
                val outcome = runControlledImageAssetTurn(studioSessionId, prompt)
                if (outcome.waitingApproval) {
                    return@withContext TheaterAssetGenerationResult(studioSessionId, 0, true, "画室待审批，请前往画室确认")
                }
                val file = outcome.file ?: error(outcome.error ?: "画室未产出立绘图片")
                val imported = catalog.importPortraitAssetFromFile(file, outcome.mimeType)
                catalog.setCharacterDefaultPortrait(card.id, imported)
                TheaterAssetGenerationResult(studioSessionId, 1, false, "已更新角色主立绘")
            }

            is TheaterAssetGenerationTarget.CharacterExpression -> {
                val card = requireNotNull(catalog.getCharacter(target.cardId)) { "角色卡不存在" }
                val refPath = stageAssetReferenceFile(studioSessionId, card.portraitManifest().default?.path, "char_${card.id}_main")
                val prompt = buildCharacterAssetPrompt(card, mood = target.mood, refPath = refPath, feedbackNote = note)
                val outcome = runControlledImageAssetTurn(studioSessionId, prompt)
                if (outcome.waitingApproval) {
                    return@withContext TheaterAssetGenerationResult(studioSessionId, 0, true, "画室待审批，请前往画室确认")
                }
                val file = outcome.file ?: error(outcome.error ?: "画室未产出表情立绘")
                val imported = catalog.importPortraitAssetFromFile(file, outcome.mimeType)
                catalog.setCharacterExpressionPortrait(card.id, target.mood, imported)
                TheaterAssetGenerationResult(studioSessionId, 1, false, "已更新「${target.mood.zhLabel()}」表情立绘")
            }

            is TheaterAssetGenerationTarget.CharacterBatchExpressions -> {
                val card = requireNotNull(catalog.getCharacter(target.cardId)) { "角色卡不存在" }
                val moods = target.moods.distinct().ifEmpty { error("没有待补全的表情槽位") }
                val refPath = stageAssetReferenceFile(studioSessionId, card.portraitManifest().default?.path, "char_${card.id}_main")
                var applied = 0
                for (mood in moods) {
                    val prompt = buildCharacterAssetPrompt(card, mood = mood, refPath = refPath, feedbackNote = note)
                    val outcome = runControlledImageAssetTurn(studioSessionId, prompt)
                    if (outcome.waitingApproval) {
                        return@withContext TheaterAssetGenerationResult(
                            studioSessionId = studioSessionId,
                            appliedCount = applied,
                            waitingApproval = true,
                            message = if (applied > 0) "已补全 $applied 项，后续表情待画室审批" else "画室待审批，请前往画室确认",
                        )
                    }
                    val file = outcome.file ?: error(outcome.error ?: "补全「${mood.zhLabel()}」失败")
                    val imported = catalog.importPortraitAssetFromFile(file, outcome.mimeType)
                    catalog.setCharacterExpressionPortrait(card.id, mood, imported)
                    applied++
                }
                TheaterAssetGenerationResult(studioSessionId, applied, false, "已自动补全 $applied 项表情立绘")
            }

            is TheaterAssetGenerationTarget.ScenePrimaryImage -> {
                val scene = requireNotNull(catalog.getScene(target.sceneId)) { "场景资产不存在" }
                val refPath = stageAssetReferenceFile(studioSessionId, scene.manifest().primaryImagePath(), "scene_${scene.id}_main")
                val prompt = buildSceneAssetPrompt(scene, viewLabel = null, refPath = refPath, feedbackNote = note)
                val outcome = runControlledImageAssetTurn(studioSessionId, prompt)
                if (outcome.waitingApproval) {
                    return@withContext TheaterAssetGenerationResult(studioSessionId, 0, true, "画室待审批，请前往画室确认")
                }
                val file = outcome.file ?: error(outcome.error ?: "画室未产出场景图")
                catalog.importSceneImage(scene.id, file.readBytes())
                TheaterAssetGenerationResult(studioSessionId, 1, false, "已更新场景主图")
            }

            is TheaterAssetGenerationTarget.SceneViewVariant -> {
                val scene = requireNotNull(catalog.getScene(target.sceneId)) { "场景资产不存在" }
                val label = target.viewLabel.trim().ifBlank { "视角 ${scene.manifest().views.size + 1}" }
                val refPath = stageAssetReferenceFile(studioSessionId, scene.manifest().primaryImagePath(), "scene_${scene.id}_main")
                val prompt = buildSceneAssetPrompt(scene, viewLabel = label, refPath = refPath, feedbackNote = note)
                val outcome = runControlledImageAssetTurn(studioSessionId, prompt)
                if (outcome.waitingApproval) {
                    return@withContext TheaterAssetGenerationResult(studioSessionId, 0, true, "画室待审批，请前往画室确认")
                }
                val file = outcome.file ?: error(outcome.error ?: "画室未产出视角图")
                val viewId = "view_${storyId().take(8)}"
                catalog.importSceneImage(scene.id, file.readBytes(), viewId = viewId, label = label)
                TheaterAssetGenerationResult(studioSessionId, 1, false, "已新增视角「$label」")
            }
        }
    }

    private suspend fun maybeAutoApplySceneBackdrop(
        roomSessionId: String,
        anchorMessageId: String,
        payload: StoryStageMediaPayload,
    ) {
        if (payload.kind != StoryStageMediaKind.IMAGE || payload.status != StoryStageMediaStatus.COMPLETED) return
        if (!payload.replaceActiveScene && payload.purpose != StoryStageMediaPurpose.SCENE_BACKDROP) return
        val mediaPath = payload.mediaPath?.takeIf(String::isNotBlank) ?: return
        val file = resolveWorkspaceMediaFile(payload.studioSessionId, mediaPath) ?: return
        val targetName = payload.targetSceneName?.takeIf(String::isNotBlank)
            ?: payload.prompt.trim().take(24).ifBlank { "舞台场景" }
        val existingBinding = payload.sceneBindingId?.takeIf(String::isNotBlank)
        runCatching {
            catalog.promoteFileToRoomScene(
                sessionId = roomSessionId,
                file = file,
                name = targetName,
                bindingId = if (payload.targetSceneName.isNullOrBlank()) existingBinding else null,
                writeBackToLibrary = false,
                anchorMessageId = anchorMessageId,
            )
        }
    }

    private data class AssetImageOutcome(
        val file: File? = null,
        val mimeType: String? = null,
        val waitingApproval: Boolean = false,
        val error: String? = null,
    )

    private suspend fun runControlledImageAssetTurn(
        studioSessionId: String,
        taskPrompt: String,
    ): AssetImageOutcome {
        val opId = "asset_${UUID.randomUUID()}"
        val userMsgId = "studio_u_$opId"
        val assistantMsgId = "studio_a_$opId"
        val started = chatStore.turnAdmission.withLock(studioSessionId) {
            val loaded = chatStore.getOrLoadSession(studioSessionId) { loadSession(studioSessionId) }
                ?: error("画室会话不存在或已删除")
            if (coordinator.isSessionBusy(studioSessionId)) {
                error("画室正在执行其他任务，请稍候再试")
            }
            val now = clock()
            messageBridge.addMessage(
                studioSessionId,
                Message(id = userMsgId, role = MessageRole.USER, content = taskPrompt, createdAt = now),
            )
            messageBridge.addMessage(
                studioSessionId,
                Message(
                    id = assistantMsgId,
                    role = MessageRole.ASSISTANT,
                    content = "",
                    parentMessageId = userMsgId,
                    modelId = loaded.modelId,
                    createdAt = now + 1L,
                ),
            )
            coordinator.start(
                GenerationRequest(
                    sessionId = studioSessionId,
                    assistantMessageId = assistantMsgId,
                    userMessageId = userMsgId,
                    userContent = taskPrompt,
                    imageDataUrls = emptyList(),
                    runtimePolicy = GenerationRuntimePolicy.BACKGROUND_ALLOWED,
                    requestId = opId,
                    interactionMode = GenerationInteractionMode.INTERACTIVE,
                ),
            )
        }
        val taskId = when (started) {
            is StartGenerationResult.Started -> started.taskId
            is StartGenerationResult.Queued -> started.taskId
            is StartGenerationResult.Existing -> started.snapshot.taskId
            is StartGenerationResult.Busy -> error("画室正在执行其他任务，请稍候再试")
            is StartGenerationResult.Rejected -> error("画室未接受任务：${started.error.code}")
        }
        val terminal = coordinator.awaitTaskCompletion(studioSessionId, taskId)
        if (terminal?.phase != GenerationPhase.PERSISTENCE_FAILED) {
            coordinator.acknowledgeTerminal(taskId)
        }
        coordinator.release(studioSessionId, taskId)
        return when (terminal?.phase) {
            GenerationPhase.WAITING_APPROVAL,
            GenerationPhase.WAITING_INPUT -> AssetImageOutcome(waitingApproval = true)
            GenerationPhase.CANCELLED -> AssetImageOutcome(error = "绘制已取消")
            GenerationPhase.FAILED,
            GenerationPhase.PERSISTENCE_FAILED -> AssetImageOutcome(
                error = terminal.error?.failure?.technical?.takeIf(String::isNotBlank)
                    ?: terminal.error?.code?.name
                    ?: "画室绘制失败",
            )
            else -> {
                val turnMessages = readStudioTurnMessages(studioSessionId, userMsgId)
                val produced = extractProducedStageMedia(turnMessages, StoryStageMediaKind.IMAGE)
                if (produced != null) {
                    val file = resolveWorkspaceMediaFile(studioSessionId, produced.path)
                    if (file != null) AssetImageOutcome(file = file, mimeType = produced.mimeType)
                    else AssetImageOutcome(error = "产出的图片文件不可读")
                } else {
                    val studioRow = db.sessionDao().getById(studioSessionId)
                    if (studioRow?.approvalRequest != null || studioRow?.loopStatus == "waiting_approval") {
                        AssetImageOutcome(waitingApproval = true)
                    } else {
                        AssetImageOutcome(error = "画室本次未产出图片，可前往画室查看详情")
                    }
                }
            }
        }
    }

    private suspend fun stageAssetReferenceFile(
        studioSessionId: String,
        localPath: String?,
        nameHint: String,
    ): String? {
        val file = localPath?.takeIf(String::isNotBlank)?.let(::File)?.takeIf(File::exists) ?: return null
        val bytes = runCatching { file.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val ext = file.extension.lowercase().takeIf { it in setOf("png", "jpg", "jpeg", "webp") } ?: "png"
        val mime = when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            else -> "image/png"
        }
        val hash = theaterSha256(bytes).take(12)
        val relPath = "theater_refs/${nameHint.take(28)}_$hash.$ext"
        return runCatching {
            val saved = mediaStore.save(
                sessionId = studioSessionId,
                payload = com.promenar.infinity.domain.media.MediaPayload.Bytes(bytes),
                origin = com.promenar.infinity.domain.media.MediaOrigin.DOWNLOAD,
                mimeTypeHint = mime,
                targetPath = relPath,
            )
            theaterVirtualPath(saved.path) ?: relPath
        }.getOrNull()
    }

    private fun buildCharacterAssetPrompt(
        card: com.promenar.infinity.data.story.storage.CharacterCardEntity,
        mood: StoryMood?,
        refPath: String?,
        feedbackNote: String,
    ): String = buildString {
        val soul = card.soulProfile()
        if (mood == null) {
            appendLine("请为剧场角色「${card.name}」绘制一张高质量竖构图角色主立绘（优先透明底或干净柔和纯色背景，便于舞台融景展示）。")
            appendLine("画幅比例：3:4")
        } else {
            appendLine("请基于角色主立绘参考图，为剧场角色「${card.name}」绘制「${mood.zhLabel()}」表情差分立绘，严格保持发色、脸型、服饰与画风一致，仅突出当前神态与情绪细节。")
            appendLine("画幅比例：3:4")
        }
        if (card.descriptionShort.isNotBlank()) appendLine("角色定位：${card.descriptionShort.trim()}")
        if (soul.appearance.isNotBlank()) appendLine("外貌形象：${soul.appearance}")
        if (card.personality.isNotBlank()) appendLine("性格气质：${card.personality.trim().take(260)}")
        if (soul.mannerisms.isNotBlank()) appendLine("标志性神态/动作：${soul.mannerisms}")
        if (card.description.isNotBlank()) appendLine("背景补充：${card.description.trim().take(280)}")
        if (!refPath.isNullOrBlank()) {
            theaterVirtualPath(refPath)?.let { appendLine("参考主立绘（工作区路径）：$it") }
        }
        if (feedbackNote.isNotBlank()) appendLine("本轮微调意见：$feedbackNote")
        append("请优先调用 generate_image 或 comfy_run_workflow，将 yield_after_seconds 设为 0，等待生成完成并返回工作区图片路径。")
    }

    private suspend fun buildSceneAssetPrompt(
        scene: com.promenar.infinity.data.story.storage.StorySceneAssetEntity,
        viewLabel: String?,
        refPath: String?,
        feedbackNote: String,
    ): String = buildString {
        if (viewLabel == null) {
            appendLine("请为剧场场景「${scene.name}」绘制一张 16:9 宽银幕空镜场景主立绘（用作舞台全屏背景，请勿加入无关人物前景，突出空间结构、光线与氛围）。")
        } else {
            appendLine("请基于场景主图参考，为剧场场景「${scene.name}」延展绘制同机位/同空间风格的「$viewLabel」变体视角图（16:9 空镜场景）。")
        }
        appendLine("画幅比例：16:9")
        if (scene.atmosphere.isNotBlank()) appendLine("氛围标签：${scene.atmosphere.trim()}")
        if (scene.description.isNotBlank()) appendLine("环境描写：${scene.description.trim().take(400)}")
        scene.linkedLorebookId?.let { loreId ->
            catalog.getLorebook(loreId)?.book?.let { book ->
                val bookName = book.name?.takeIf(String::isNotBlank) ?: return@let
                val bookDesc = book.description?.trim()?.take(180)?.takeIf(String::isNotBlank)
                appendLine("关联世界书：$bookName${bookDesc?.let { " — $it" }.orEmpty()}")
            }
        }
        if (!refPath.isNullOrBlank()) {
            theaterVirtualPath(refPath)?.let { appendLine("参考场景主图（工作区路径）：$it") }
        }
        if (feedbackNote.isNotBlank()) appendLine("本轮微调意见：$feedbackNote")
        append("请优先调用 generate_image 或 comfy_run_workflow，将 yield_after_seconds 设为 0，等待生成完成并返回工作区图片路径。")
    }

    private fun StoryMood.zhLabel(): String = when (this) {
        StoryMood.NEUTRAL -> "平静"
        StoryMood.HAPPY -> "开心"
        StoryMood.SAD -> "失落"
        StoryMood.ANGRY -> "愤怒"
        StoryMood.SURPRISED -> "惊讶"
        StoryMood.NERVOUS -> "紧张"
        StoryMood.SERIOUS -> "严肃"
    }

    suspend fun selectStageMediaCandidate(roomSessionId: String, mediaId: String) {
        withContext(Dispatchers.IO) {
            runs.selectStageMediaCandidate(roomSessionId, mediaId)
        }
    }

    suspend fun deleteStageMedia(roomSessionId: String, mediaId: String) {
        withContext(Dispatchers.IO) {
            activeJobs.remove(mediaId)?.cancel()
            runs.deleteStageMediaArtifact(roomSessionId, mediaId)
        }
    }

    suspend fun dismissMediaSuggestion(roomSessionId: String, suggestionId: String) {
        withContext(Dispatchers.IO) {
            runs.dismissMediaSuggestionArtifact(roomSessionId, suggestionId)
        }
    }

    /** 将已完成的舞台插画设为房间当前活跃场景（可选同时写入全局场景库）。 */
    suspend fun promoteStageMediaToScene(
        roomSessionId: String,
        mediaId: String,
        sceneName: String,
        writeBackToLibrary: Boolean,
    ): SessionSceneAssetEntity = withContext(Dispatchers.IO) {
        if (writeBackToLibrary) {
            com.promenar.infinity.data.story.studio.promoteStageMediaToScene(
                db = db,
                catalog = catalog,
                mediaResolver = mediaResolver,
                roomSessionId = roomSessionId,
                mediaId = mediaId,
                sceneName = sceneName,
                setAsActive = true,
            )
        } else {
            val row = requireNotNull(
                db.storyArtifactDao().getArtifacts(roomSessionId, StoryArtifactKind.STAGE_MEDIA.name)
                    .firstOrNull { it.itemKey == mediaId },
            ) { "舞台媒体不存在" }
            val payload = requireNotNull(
                com.promenar.infinity.data.story.catalog.StoryStageMediaCodec.decode(row.payloadJson),
            ) { "舞台媒体数据无效" }
            val mediaPath = requireNotNull(payload.mediaPath?.takeIf(String::isNotBlank)) { "舞台图片路径缺失" }
            val file = requireNotNull(resolveWorkspaceMediaFile(payload.studioSessionId, mediaPath)) { "舞台图片不可读" }
            catalog.promoteFileToRoomScene(
                sessionId = roomSessionId,
                file = file,
                name = sceneName,
                writeBackToLibrary = false,
            )
        }
    }

    /** 一键将房间全部角色、场景、设定、剧本文本与已选舞台图/视频同步到绑定画室的影视制作面板。 */
    suspend fun exportToProduction(roomSessionId: String): TheaterProductionExportResult = withContext(Dispatchers.IO) {
        val room = requireNotNull(db.storyRoomDao().getRoom(roomSessionId)) { "剧场房间不存在" }
        val studioSessionId = requireNotNull(room.studioSessionId?.takeIf(String::isNotBlank)) { "请先绑定画室会话" }
        productionExporter.export(
            TheaterProductionExportRequest(
                roomSessionId = roomSessionId,
                studioSessionId = studioSessionId,
            ),
        )
    }

    /** 将画室工作区内的虚拟媒体路径解析为可供 UI 渲染/播放的本地文件。 */
    suspend fun resolveWorkspaceMediaFile(studioSessionId: String, virtualPath: String): File? = withContext(Dispatchers.IO) {
        val path = LinuxSessionPaths.restoreMediaPath(virtualPath)
        val resolution = runCatching { mediaResolver.resolve(studioSessionId, path) }.getOrNull()
            as? MediaResolution.Available ?: return@withContext null
        when (val src = resolution.source) {
            is MediaSource.LocalFile -> src.file.takeIf(File::exists)
            else -> {
                val cacheDir = File(stagingCacheDir, "theater_studio_media_cache").apply { mkdirs() }
                val fileName = path.substringAfterLast('/')
                val ext = fileName.substringAfterLast('.', "").filter { it.isLetterOrDigit() }.take(8).ifBlank { "bin" }
                val key = theaterSha256("$studioSessionId:$path:${resolution.ref.sizeBytes}".toByteArray()).take(24)
                val target = File(cacheDir, "$key.$ext")
                if (!target.exists() || target.length() != resolution.ref.sizeBytes) {
                    mediaResolver.open(resolution).use { input ->
                        target.outputStream().use { out -> input.copyTo(out) }
                    }
                }
                target.takeIf(File::exists)
            }
        }
    }

    private suspend fun readStudioTurnMessages(studioSessionId: String, userMessageId: String): List<Message> {
        val all = db.messageDao().getBySession(studioSessionId).map { it.toDomain() }
        val idx = all.indexOfLast { it.id == userMessageId }
        return if (idx >= 0) all.drop(idx) else all.takeLast(8)
    }
}
