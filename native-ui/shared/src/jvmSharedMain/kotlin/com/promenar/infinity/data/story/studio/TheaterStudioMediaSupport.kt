package com.promenar.infinity.data.story.studio

import com.promenar.infinity.data.workspace.LinuxSessionPaths
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.domain.media.*
import kotlinx.serialization.json.*

data class TheaterMediaDispatchRequest(
    val roomSessionId: String,
    val anchorMessageId: String,
    val kind: StoryStageMediaKind,
    val prompt: String,
    val aspectRatio: String = "16:9",
    val durationSeconds: Int? = null,
    val firstFrameWorkspacePath: String? = null,
    val participantIds: List<String> = emptyList(),
    val sceneBindingIds: List<String> = emptyList(),
    val extraReferenceWorkspacePaths: List<String> = emptyList(),
    val turnExcerpt: String = "",
    val suggestionId: String? = null,
    val purpose: StoryStageMediaPurpose = StoryStageMediaPurpose.ILLUSTRATION,
    val replaceActiveScene: Boolean = false,
    val targetSceneName: String? = null,
)

fun buildStudioMediaTaskPrompt(
    request: TheaterMediaDispatchRequest,
    styleAnchor: String,
    references: List<TheaterPreparedReference>,
): String = buildString {
    val video = request.kind == StoryStageMediaKind.VIDEO
    val asSceneBackdrop = !video && (request.replaceActiveScene || request.purpose == StoryStageMediaPurpose.SCENE_BACKDROP)
    appendLine(
        when {
            video -> "请制作一段剧场舞台视频。"
            asSceneBackdrop -> "请制作一张剧场舞台场景背景立绘（空镜构图，用作全屏舞台氛围背景，请避免人物主体遮挡画面中心与阅读区，突出空间层次、光线与环境细节）。"
            else -> "请制作一张剧场舞台插画。"
        },
    )
    if (asSceneBackdrop && !request.targetSceneName.isNullOrBlank()) {
        appendLine("目标场景名称：${request.targetSceneName.trim()}")
    }
    appendLine("画幅比例：${request.aspectRatio}")
    if (video) appendLine("视频时长：${request.durationSeconds ?: StoryRoomStudioConfig().defaultVideoDurationSeconds} 秒")
    if (styleAnchor.isNotBlank()) appendLine("房间画风：$styleAnchor")
    if (request.turnExcerpt.isNotBlank()) appendLine("回合剧情：${request.turnExcerpt}")
    appendLine("画面意图：${request.prompt}")
    if (references.isNotEmpty()) {
        appendLine("参考资产（工作区路径）：")
        references.forEach { reference ->
            val role = when (reference.role) {
                "character" -> "角色形象"
                "scene" -> "场景"
                "first_frame" -> "首帧"
                else -> "参考图"
            }
            theaterVirtualPath(reference.workspacePath)?.let {
                appendLine("- $role · ${reference.label}：$it")
            }
        }
    }
    val tool = if (video) "generate_video" else "generate_image"
    append("优先调用 $tool 或 comfy_run_workflow，使用以上参考资产，将 yield_after_seconds 设为 0，等待生成完成并返回工作区媒体路径。")
}

internal val StoryStageMediaKind.mediaKind: MediaKind
    get() = if (this == StoryStageMediaKind.IMAGE) MediaKind.IMAGE else MediaKind.VIDEO

private fun MediaRef.validFor(kind: MediaKind): Boolean =
    this.kind == kind && sizeBytes in 1..MAX_WORKSPACE_MEDIA_BYTES && mimeType.startsWith(if (kind == MediaKind.IMAGE) "image/" else "video/") &&
        theaterVirtualPath(path) == LinuxSessionPaths.restoreMediaPath(path)

fun extractProducedStageMedia(messages: List<Message>, kind: StoryStageMediaKind): MediaRef? {
    val expected = kind.mediaKind
    for (message in messages.asReversed()) {
        if (message.role != MessageRole.ASSISTANT) continue
        for (step in message.executionSteps.orEmpty().asReversed()) {
            step.media.orEmpty().lastOrNull { it.validFor(expected) }?.let { return it }
            if (step.toolName != "comfy_run_workflow") continue
            for (result in listOfNotNull(step.content, step.data)) {
                val media = theaterReadOrNull {
                    (Json.parseToJsonElement(result) as? JsonObject)?.get("media") as? JsonArray
                } ?: continue
                for (entry in media.asReversed()) {
                    val ref = theaterReadOrNull {
                        val item = entry.jsonObject
                        MediaRef(
                            path = item.getValue("path").jsonPrimitive.content,
                            mimeType = (item["mime_type"] ?: item.getValue("mimeType")).jsonPrimitive.content,
                            kind = MediaKind.valueOf(item.getValue("kind").jsonPrimitive.content.uppercase()),
                            sizeBytes = (item["size_bytes"] ?: item.getValue("sizeBytes")).jsonPrimitive.long,
                        )
                    }
                    if (ref?.validFor(expected) == true) return ref
                }
            }
        }
    }
    return null
}

internal fun StoryRoomEntity.theaterStudioViewer(): StoryReader =
    if (perspectiveMode == "DIRECTOR" && allowsDirector()) StoryReader.Director else StoryReader.Player

internal fun StoryScope.canReadStageMedia(row: StoryArtifactEntity): Boolean {
    val anchor = messagesById[row.anchorMessageId] ?: return false
    return row.sessionId == sessionId && knows(anchor, viewer) &&
        (anchor.storyAuthorKind != "GM" || anchor.content.isNotBlank()) &&
        access.isVisibleToReader(anchor.visibleToJson, viewer) &&
        access.isVisibleToReader(row.visibleToJson, viewer)
}

suspend fun promoteStageMediaToScene(
    db: InfinityDatabase,
    catalog: StoryCatalogRepository,
    mediaResolver: WorkspaceMediaResolver,
    roomSessionId: String,
    mediaId: String,
    sceneName: String,
    targetSceneId: String? = null,
    viewLabel: String? = null,
    setAsActive: Boolean = true,
): SessionSceneAssetEntity {
    val access = StoryAccessPolicy(db)
    val room = requireNotNull(db.storyRoomDao().getRoom(roomSessionId)) { "剧场房间不存在" }
    val scope = access.openScope(roomSessionId, room.theaterStudioViewer(), StoryReader.Player)
    val row = requireNotNull(db.storyArtifactDao().getArtifacts(roomSessionId, StoryArtifactKind.STAGE_MEDIA.name)
        .firstOrNull { it.itemKey == mediaId && scope.canReadStageMedia(it) }) { "舞台媒体不存在或当前视角不可见" }
    val payload = requireNotNull(StoryStageMediaCodec.decode(row.payloadJson)) { "舞台媒体数据无效" }
    require(payload.kind == StoryStageMediaKind.IMAGE && payload.status == StoryStageMediaStatus.COMPLETED) {
        "仅已完成的舞台插画可导入场景"
    }
    val image = requireNotNull(payload.mediaPath?.let {
        readTheaterWorkspaceMedia(mediaResolver, payload.studioSessionId, it, MediaKind.IMAGE)
    }) { "舞台图片缺失或不可读" }

    return catalog.changePortraitReferences {
        access.requireCurrent(scope, verifyHistory = true)
        val current = requireNotNull(db.storyArtifactDao().getArtifact(roomSessionId, row.id))
        require(current.payloadJson == row.payloadJson && scope.canReadStageMedia(current)) { "舞台媒体已变化，请重试" }
        val scene = if (targetSceneId == null) catalog.createSceneAsset(StorySceneAssetDraft(sceneName))
            else requireNotNull(catalog.getScene(targetSceneId)) { "目标场景不存在" }
        val previous = catalog.listRoomScenes(roomSessionId).firstOrNull { it.sourceSceneId == scene.id }
        val viewId = targetSceneId?.let { storyId() }
        val imported = catalog.importSceneImage(scene.id, image.bytes, viewId, viewLabel?.trim().orEmpty().ifBlank { "舞台视角" })
        val binding = catalog.bindSceneToRoom(roomSessionId, scene.id)
        val result = if (previous != null && viewId != null) {
            // 保留房间已有的场景覆盖，只追加本次导入的视角。
            val slot = imported.manifest().views.single { it.id == viewId }
            catalog.updateRoomScene(roomSessionId, binding.id, StoryRoomScenePatch(
                manifest = previous.manifest().copy(views = previous.manifest().views + slot),
            ))
        } else binding
        if (setAsActive) catalog.setActiveRoomScene(roomSessionId, result.id)
        else if (scope.room.activeSceneBindingId == null) catalog.setActiveRoomScene(roomSessionId, null)
        result
    }
}
