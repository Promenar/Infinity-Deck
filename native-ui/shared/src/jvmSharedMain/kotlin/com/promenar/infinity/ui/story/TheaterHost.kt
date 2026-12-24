package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.data.story.catalog.StoryAvatarFiles
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StoryStageMediaCodec
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaPurpose
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.storage.StoryArtifactDao
import com.promenar.infinity.data.story.storage.StoryRoomDao
import com.promenar.infinity.data.story.studio.TheaterAssetGenerationRequest
import com.promenar.infinity.data.story.studio.TheaterAssetGenerationResult
import com.promenar.infinity.data.story.studio.TheaterChapterCompileRequest
import com.promenar.infinity.data.story.studio.TheaterChapterCompileResult
import com.promenar.infinity.data.story.studio.TheaterMediaDispatchRequest
import com.promenar.infinity.data.story.studio.TheaterStudioBridge
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/** 可绑定为剧场画室的普通智能体会话摘要（携带所属智能体信息供手风琴分组）。 */
internal data class TheaterStudioSessionOption(
    val sessionId: String,
    val title: String,
    val agentId: String = "",
    val agentName: String?,
    val agentIcon: String = "",
    val agentColor: String = "",
    val agentAvatarPath: String? = null,
    val updatedAt: Long,
)

/** 从剧场舞台向绑定画室派发图片/视频任务的表单输入。 */
internal data class TheaterStudioDispatchRequest(
    val anchorMessageId: String,
    val kind: StoryStageMediaKind,
    val userPrompt: String,
    val aspectRatio: String,
    val durationSeconds: Int? = null,
    val selectedParticipantIds: List<String> = emptyList(),
    val selectedSceneBindingIds: List<String> = emptyList(),
    val selectedReferenceMediaIds: List<String> = emptyList(),
    val firstFrameMediaId: String? = null,
    val suggestionId: String? = null,
    val purpose: StoryStageMediaPurpose = StoryStageMediaPurpose.ILLUSTRATION,
    val replaceActiveScene: Boolean = false,
    val targetSceneName: String? = null,
)

/** 剧场资产一键导入影视制作面板后的结果摘要。 */
internal data class TheaterStudioProductionExportSummary(
    val studioSessionId: String,
    val projectId: String,
    val importedCharacters: Int,
    val importedScenes: Int,
    val importedMedia: Int,
)

/** 剧场视觉画室运行时与跨页桥接契约（Android / Desktop 分别注入真实实现）。 */
internal data class TheaterStudioActions(
    val loadOrdinarySessions: suspend () -> List<TheaterStudioSessionOption> = { emptyList() },
    val createAndBindStudioSession: suspend (roomSessionId: String, agentId: String?) -> String = { _, _ ->
        error("画室服务尚未就绪")
    },
    val ensureAssetWorkshopSession: suspend () -> String = {
        error("画室服务尚未就绪")
    },
    val dispatchAssetGeneration: suspend (TheaterAssetGenerationRequest) -> TheaterAssetGenerationResult = {
        error("画室服务尚未就绪")
    },
    val bindExistingStudioSession: suspend (roomSessionId: String, studioSessionId: String) -> Unit = { _, _ ->
        error("画室服务尚未就绪")
    },
    val unbindStudioSession: suspend (roomSessionId: String) -> Unit = { _ -> },
    val dispatchStageMedia: suspend (roomSessionId: String, request: TheaterStudioDispatchRequest) -> StoryStageMediaPayload = { _, _ ->
        error("画室服务尚未就绪")
    },
    val cancelStageMedia: suspend (roomSessionId: String, mediaId: String) -> Unit = { _, _ -> },
    val syncStageMediaFromStudio: suspend (roomSessionId: String, mediaId: String) -> StoryStageMediaPayload? = { _, _ -> null },
    val selectStageMediaCandidate: suspend (roomSessionId: String, mediaId: String) -> Unit = { _, _ -> },
    val deleteStageMedia: suspend (roomSessionId: String, mediaId: String) -> Unit = { _, _ -> },
    val dismissMediaSuggestion: suspend (roomSessionId: String, suggestionId: String) -> Unit = { _, _ -> },
    val promoteStageMediaToScene: suspend (
        roomSessionId: String,
        mediaId: String,
        sceneName: String,
        writeBackToLibrary: Boolean,
    ) -> SessionSceneAssetEntity = { _, _, _, _ -> error("画室服务尚未就绪") },
    val exportToProduction: suspend (roomSessionId: String) -> TheaterStudioProductionExportSummary = { _ ->
        error("影视制作桥接尚未就绪")
    },
    val dispatchChapterCompilation: suspend (TheaterChapterCompileRequest) -> TheaterChapterCompileResult = { _ ->
        error("协作者章节整编尚未就绪")
    },
    val resolveWorkspaceMediaFile: suspend (studioSessionId: String, virtualPath: String) -> File? = { _, _ -> null },
    val openStudioSession: (studioSessionId: String, openProductionPanel: Boolean) -> Unit = { _, _ -> },
    val openExternalVideo: (File) -> Boolean = { false },
)

/**
 * 剧场全量界面共享的跨平台后端依赖契约：
 * - Android 侧由 [rememberPlatformTheaterHost] 自动装配应用级剧场服务；
 * - Desktop 侧由 `DesktopTheaterWorkspaceHost(graph)` 经 [LocalTheaterHostDependencies] 注入桌面应用图真实后端，
 *   避免共享层与桌面层直接读取全局单例或硬编码路径。
 */
internal class TheaterHostDependencies(
    val catalog: StoryCatalogRepository,
    val roomManager: StoryRoomManager,
    val snapshotService: StoryRoomSnapshotService,
    val orchestrator: StoryRoomOrchestrator,
    val defaultModelStore: StoryDefaultModelStore,
    val externalKnowledgeService: StoryExternalKnowledgeService,
    val avatarFiles: StoryAvatarFiles,
    val providerManager: ProviderManager,
    val themePreferencesFlow: StateFlow<InfinityThemePreferences>,
    val readAloudBackend: () -> GeminiMediaGenerationBackend,
    val loadAgents: suspend () -> List<AgentEntity>,
    val roomDao: StoryRoomDao,
    val artifactDao: StoryArtifactDao,
    val backgroundStatusFlow: StateFlow<Map<String, StoryRoomBackgroundStatus>>,
    val onRetryBackgroundTasks: (String) -> Unit,
    val onEnsureLoreIndexed: (String, Boolean) -> Unit,
    val draftStore: TheaterComposerDraftStore,
    val draftPersistScope: CoroutineScope,
    val stagingCacheDir: File,
    val copyToClipboard: (String) -> Unit,
    val inspectorPreferenceStore: TheaterInspectorPreferenceStore? = null,
    val studioActions: TheaterStudioActions = TheaterStudioActions(),
)

internal val LocalTheaterHostDependencies = staticCompositionLocalOf<TheaterHostDependencies?> { null }

/** 跨页直达画室会话（可选自动打开影视制作面板）的平台导航回调。 */
internal val LocalTheaterOpenChatNavigator =
    staticCompositionLocalOf<((studioSessionId: String, openProductionPanel: Boolean) -> Unit)?> { null }

/** 将 [TheaterStudioBridge] 适配为共享 UI 层使用的 [TheaterStudioActions]。 */
internal fun buildTheaterStudioActions(
    bridge: TheaterStudioBridge,
    db: InfinityDatabase,
    openStudioSession: (studioSessionId: String, openProductionPanel: Boolean) -> Unit,
    openExternalVideo: (File) -> Boolean,
): TheaterStudioActions = TheaterStudioActions(
    loadOrdinarySessions = {
        withContext(Dispatchers.IO) {
            val agentsById = db.agentDao().getAll().associateBy { it.id }
            db.sessionDao().getAll()
                .filter { it.sessionMode != "theater" && it.agentId != "__system__" && it.parentSessionId == null && !it.id.startsWith("sa_") }
                .sortedWith(
                    compareByDescending<com.promenar.infinity.data.local.db.entity.SessionEntity> { PresetAgents.isTheaterAssistant(it.agentId) }
                        .thenByDescending { it.updatedAt },
                )
                .map { row ->
                    val agent = agentsById[row.agentId]
                    TheaterStudioSessionOption(
                        sessionId = row.id,
                        title = row.title,
                        agentId = row.agentId,
                        agentName = agent?.name,
                        agentIcon = agent?.icon.orEmpty(),
                        agentColor = agent?.color.orEmpty(),
                        agentAvatarPath = agent?.avatarPath,
                        updatedAt = row.updatedAt,
                    )
                }
        }
    },
    createAndBindStudioSession = { roomId, agentId -> bridge.createAndBindStudioSession(roomId, agentId) },
    ensureAssetWorkshopSession = { bridge.ensureAssetWorkshopSession() },
    dispatchAssetGeneration = bridge::dispatchAssetGeneration,
    bindExistingStudioSession = bridge::bindExistingStudioSession,
    unbindStudioSession = bridge::unbindStudioSession,
    dispatchStageMedia = { roomSessionId, req ->
        val mediaById = withContext(Dispatchers.IO) {
            db.storyArtifactDao().getArtifacts(roomSessionId, StoryArtifactKind.STAGE_MEDIA.name)
                .mapNotNull { StoryStageMediaCodec.decode(it.payloadJson) }
                .associateBy { it.id }
        }
        val firstFramePath = req.firstFrameMediaId?.let { mediaById[it]?.mediaPath }
        val extraRefPaths = req.selectedReferenceMediaIds.mapNotNull { mediaById[it]?.mediaPath }
        bridge.dispatchStageMedia(
            TheaterMediaDispatchRequest(
                roomSessionId = roomSessionId,
                anchorMessageId = req.anchorMessageId,
                kind = req.kind,
                prompt = req.userPrompt,
                aspectRatio = req.aspectRatio,
                durationSeconds = req.durationSeconds,
                firstFrameWorkspacePath = firstFramePath,
                participantIds = req.selectedParticipantIds,
                sceneBindingIds = req.selectedSceneBindingIds,
                extraReferenceWorkspacePaths = extraRefPaths,
                suggestionId = req.suggestionId,
                purpose = req.purpose,
                replaceActiveScene = req.replaceActiveScene,
                targetSceneName = req.targetSceneName,
            ),
        )
    },
    cancelStageMedia = bridge::cancelStageMedia,
    syncStageMediaFromStudio = bridge::syncStageMediaFromStudio,
    selectStageMediaCandidate = bridge::selectStageMediaCandidate,
    deleteStageMedia = bridge::deleteStageMedia,
    dismissMediaSuggestion = bridge::dismissMediaSuggestion,
    promoteStageMediaToScene = bridge::promoteStageMediaToScene,
    exportToProduction = { roomSessionId ->
        val res = bridge.exportToProduction(roomSessionId)
        TheaterStudioProductionExportSummary(
            studioSessionId = res.studioSessionId,
            projectId = res.productionId,
            importedCharacters = res.characterAssetCount,
            importedScenes = res.locationAssetCount,
            importedMedia = res.keyframeShotCount + res.videoTakeCount,
        )
    },
    dispatchChapterCompilation = bridge::dispatchChapterCompilation,
    resolveWorkspaceMediaFile = bridge::resolveWorkspaceMediaFile,
    openStudioSession = openStudioSession,
    openExternalVideo = openExternalVideo,
)

@Composable
internal expect fun rememberPlatformTheaterHost(): TheaterHostDependencies

/** 有界流式读取，杜绝大文件一次性全量加载导致内存溢出。 */
internal fun readBoundedStreamBytes(
    input: InputStream,
    maxBytes: Int,
    tooLargeMessage: String = "文件超出大小限制",
    emptyMessage: String = "文件为空",
): ByteArray {
    require(maxBytes > 0) { "读取上限必须大于零" }
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { tooLargeMessage }
        output.write(buffer, 0, read)
    }
    require(total > 0) { emptyMessage }
    return output.toByteArray()
}

/** 有界流式复制到临时文件，用于立绘/媒体暂存与导入。 */
internal fun copyBoundedStreamToFile(
    input: InputStream,
    destination: File,
    maxBytes: Long,
    tooLargeMessage: String = "媒体文件超出大小限制",
    emptyMessage: String = "媒体文件为空",
) {
    require(maxBytes > 0L) { "写入上限必须大于零" }
    destination.parentFile?.mkdirs()
    destination.outputStream().use { out ->
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { tooLargeMessage }
            out.write(buffer, 0, read)
        }
        require(total > 0L) { emptyMessage }
    }
}
