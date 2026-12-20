package com.promenar.infinity.data.story.studio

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
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
import com.promenar.infinity.data.story.catalog.playerSnapshot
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

/**
 * 剧场视觉画室运行时协调桥：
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

    /** 创建记忆严格隔离（SESSION 范围）的普通智能体会话，并立即绑定为当前房间画室。 */
    suspend fun createAndBindStudioSession(roomSessionId: String, agentId: String): String = withContext(Dispatchers.IO) {
        val roomSession = requireNotNull(db.storyRoomDao().getSession(roomSessionId)) { "剧场房间不存在" }
        val agent = loadAgent(agentId)
        val now = clock()
        val studioId = IdGenerator.session()
        val base = newSessionDefaults(
            sessionId = studioId,
            agentId = agentId,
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
                        runs.upsertStageMediaArtifact(
                            roomSessionId,
                            anchorMessageId,
                            payload.copy(
                                status = StoryStageMediaStatus.COMPLETED,
                                mediaPath = produced.path.trimStart('/'),
                                mimeType = produced.mimeType,
                                width = produced.width,
                                height = produced.height,
                                selected = true,
                                errorMessage = null,
                            ),
                        )
                        runCatching { runs.selectStageMediaCandidate(roomSessionId, mediaId) }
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
                    mediaPath = produced.path.trimStart('/'),
                    mimeType = produced.mimeType,
                    width = produced.width,
                    height = produced.height,
                    selected = true,
                    errorMessage = null,
                ),
            )
            runCatching { runs.selectStageMediaCandidate(roomSessionId, mediaId) }
            updated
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
        val resolution = runCatching { mediaResolver.resolve(studioSessionId, virtualPath) }.getOrNull()
            as? MediaResolution.Available ?: return@withContext null
        when (val src = resolution.source) {
            is MediaSource.LocalFile -> src.file.takeIf(File::exists)
            else -> {
                val cacheDir = File(stagingCacheDir, "theater_studio_media_cache").apply { mkdirs() }
                val ext = virtualPath.substringAfterLast('.', "bin").take(8).ifBlank { "bin" }
                val key = theaterSha256("$studioSessionId:$virtualPath:${resolution.ref.sizeBytes}".toByteArray()).take(24)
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
