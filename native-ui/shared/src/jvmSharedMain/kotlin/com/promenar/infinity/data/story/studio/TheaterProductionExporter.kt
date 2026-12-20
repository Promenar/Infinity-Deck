package com.promenar.infinity.data.story.studio

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.media.MediaTypeSniffer
import com.promenar.infinity.data.production.*
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.lore.LorebookCodec
import com.promenar.infinity.data.story.orchestration.EXPRESSION_EVENT_KIND
import com.promenar.infinity.data.story.orchestration.StoryExpressionHistory
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.SessionLorebookEntity
import com.promenar.infinity.domain.media.*
import java.math.BigInteger
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

data class TheaterProductionExportRequest(
    val roomSessionId: String,
    val studioSessionId: String,
    val title: String? = null,
    val kind: ProductionKind = ProductionKind.SERIES,
    val includeParticipantIds: Set<String>? = null,
    val includeSceneBindingIds: Set<String>? = null,
    val includeStageMediaIds: Set<String>? = null,
    val includeLorebooks: Boolean = true,
    val includeScript: Boolean = true,
)

data class TheaterProductionExportResult(
    val studioSessionId: String,
    val productionId: String,
    val rootPath: String,
    val characterAssetCount: Int,
    val locationAssetCount: Int,
    val styleAssetCount: Int,
    val keyframeShotCount: Int,
    val videoTakeCount: Int,
    val documentCount: Int,
)

class TheaterProductionExporter(
    private val db: InfinityDatabase,
    private val productionRepository: ProductionRepository,
    private val workspaceFiles: ProductionWorkspaceFiles,
    private val mediaResolver: WorkspaceMediaResolver,
    private val access: StoryAccessPolicy = StoryAccessPolicy(db),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun export(request: TheaterProductionExportRequest): TheaterProductionExportResult =
        withContext(Dispatchers.IO) {
            // 同一画室的重复导出串行执行，内容寻址的媒体文件可安全复用。
            exportLocks[request.studioSessionId.hashCode() and (exportLocks.size - 1)].withLock {
                exportRoom(request)
            }
        }

    private suspend fun exportRoom(request: TheaterProductionExportRequest): TheaterProductionExportResult {
        val sessionId = request.studioSessionId
        val roomId = request.roomSessionId
        val scope = db.runInDatabaseTransaction {
            val room = requireNotNull(db.storyRoomDao().getRoom(roomId)) { "剧场房间不存在" }
            require(room.studioSessionId == sessionId) { "请选择当前房间绑定的画室" }
            access.openScope(roomId, room.theaterStudioViewer(), StoryReader.Player)
        }
        val player = scope.room.playerSnapshot()
        val config = player.roomConfig.studio
        val roomTitle = requireNotNull(db.storyRoomDao().getSession(roomId)) { "剧场房间会话不存在" }.title
        val scenes = db.storySceneAssetDao().listRoomScenes(roomId)
        val books = if (request.includeLorebooks) db.storyRoomDao().getLorebookBindings(roomId) else emptyList()
        val messages = access.projectMessages(scope).filterIsInstance<StoryMessageUi.Visible>()
        val moods = StoryExpressionHistory(scope.activeChain,
            db.storyArtifactDao().getArtifacts(roomId, EXPRESSION_EVENT_KIND), scope.access, scope.viewer).latestMoods()
        val stageMedia = db.storyArtifactDao().getArtifacts(roomId, StoryArtifactKind.STAGE_MEDIA.name)
            .filter(scope::canReadStageMedia)
            .mapNotNull { StoryStageMediaCodec.decode(it.payloadJson) }
            .filter { it.status == StoryStageMediaStatus.COMPLETED &&
                (request.includeStageMediaIds?.contains(it.id) ?: it.selected) }
        access.requireCurrent(scope, verifyHistory = true)
        val title = exportTitle(request.title ?: roomTitle, "剧场制作")
        var snapshot = productionRepository.get(sessionId)
            ?: productionRepository.define(sessionId, title, request.kind, aspectRatio = config.defaultAspectRatio)
        val productionId = snapshot.production.id
        val root = snapshot.production.rootPath
        val owner = "theater-export-${clock()}-${UUID.randomUUID()}"
        val episodeId = "S1E01"
        val sceneCode = "SC01"

        suspend fun checkCurrent() {
            access.requireCurrent(scope, verifyHistory = true)
            val latest = requireNotNull(productionRepository.get(sessionId))
            require(latest.production.id == productionId && latest.production.rootPath == root &&
                latest.revision == snapshot.revision) { "制作项目已变化，请重新导出" }
        }
        suspend fun update(ops: List<JsonObject>) {
            if (ops.isEmpty()) return
            checkCurrent()
            productionRepository.recordContextRead(sessionId, owner, snapshot.revision, productionId)
            snapshot = productionRepository.update(sessionId, owner, ops)
            check(snapshot.production.id == productionId) { "画室制作项目绑定已变化" }
        }
        suspend fun copyMedia(directory: String, media: TheaterMediaBytes): String {
            val hash = theaterSha256(media.bytes)
            val extension = MediaTypeSniffer.extension(media.mimeType, null)
            val path = "$root/$directory/$hash.$extension"
            checkCurrent()
            // 媒体使用摘要命名，避免重试覆盖用户锁定镜头引用的旧文件。
            val resolved = mediaResolver.resolve(sessionId, mediaResolver.productionPath(sessionId, path))
            if (resolved is MediaResolution.Available) {
                val existingHash = mediaResolver.open(resolved).use { theaterSha256(it.readTheaterBytes(MAX_WORKSPACE_MEDIA_BYTES)) }
                require(existingHash == hash) { "目标媒体文件已被修改，请检查制作工作区" }
            } else {
                workspaceFiles.write(sessionId, path, media.bytes, expectedSha256 = null)
            }
            return path
        }
        suspend fun writeDocument(path: String, content: String): Boolean {
            checkCurrent()
            val bytes = content.toByteArray(Charsets.UTF_8)
            val old = workspaceFiles.read(sessionId, path)
            if (old?.contentEquals(bytes) == true) return false
            workspaceFiles.write(sessionId, path, bytes, expectedSha256 = old?.let(::theaterSha256))
            return true
        }
        fun asset(id: String) = snapshot.production.assets.firstOrNull { it.id == id }
        fun Asset?.exportLocked() = this != null && (status == AssetStatus.LOCKED || viewsLocked || looks.any { it.locked })
        fun episode() = snapshot.production.seasons.flatMap { it.episodes }.firstOrNull { it.id == episodeId }
        fun scene() = episode()?.scenes?.firstOrNull { it.code == sceneCode }

        if (snapshot.production.aspectRatio != config.defaultAspectRatio) {
            checkCurrent()
            val existing = snapshot.production
            snapshot = productionRepository.define(sessionId, existing.title, existing.kind, root,
                existing.logline, config.defaultAspectRatio)
        }

        var characters = 0
        var locations = 0
        var styles = 0
        var keyframes = 0
        var videos = 0
        var documents = 0

        for (participant in scope.participants.values) {
            if (participant.kind == "GM" || participant.snapshot().retired ||
                request.includeParticipantIds?.contains(participant.id) == false) continue
            val id = exportAssetId("char", roomId, participant.id)
            val old = asset(id)
            if (old.exportLocked()) continue
            val image = participant.theaterPortraitPaths(moods[participant.id]).firstNotNullOfOrNull(::readTheaterLocalImage)
            val path = image?.let { copyMedia("assets/$id", it) }
            val name = exportTitle(participant.displayName, "角色")
            val description = participant.snapshot().description.take(1000)
            val ops = mutableListOf<JsonObject>()
            if (old == null || old.name != name || old.description != description) {
                ops += assetOperation(id, "character", name, description)
            }
            if (path != null && old?.currentVersionPath() != path) {
                ops += versionOperation(id, path)
            }
            if (path != null && old?.looks?.firstOrNull { it.id == "theater" }?.sheetPath != path) {
                ops += operation("upsert_look") {
                    put("asset_id", id); put("look_id", "theater"); put("name", "剧场形象")
                    put("sheet_path", path)
                }
            }
            update(ops)
            characters++
        }

        for (binding in scenes) {
            if (request.includeSceneBindingIds?.contains(binding.id) == false) continue
            val id = exportAssetId("loc", roomId, binding.id)
            val old = asset(id)
            if (old.exportLocked()) continue
            val manifest = binding.manifest()
            val primaryAsset = manifest.default ?: manifest.views.firstOrNull()?.asset
            val primary = primaryAsset?.theaterImagePaths()?.firstNotNullOfOrNull(::readTheaterLocalImage)
                ?.let { copyMedia("assets/$id", it) }
            val views = mutableListOf<ReferenceSlot>()
            for (view in manifest.views) {
                val image = view.asset.theaterImagePaths().firstNotNullOfOrNull(::readTheaterLocalImage) ?: continue
                views += ReferenceSlot(exportAssetId("view", roomId, view.id),
                    exportTitle(view.label, "场景视角"), copyMedia("assets/$id", image))
            }
            val name = exportTitle(binding.name, "场景")
            val description = listOf(binding.description, binding.atmosphere).filter(String::isNotBlank).joinToString("\n").take(1000)
            val ops = mutableListOf<JsonObject>()
            val mergedViews = old?.referenceViews.orEmpty().filterNot { it.id in views.map(ReferenceSlot::id) } + views
            if (old == null || old.name != name || old.description != description || old.referenceViews != mergedViews) {
                ops += assetOperation(id, "location", name, description, mergedViews)
            }
            if (primary != null && old?.currentVersionPath() != primary) ops += versionOperation(id, primary)
            update(ops)
            locations++
        }

        if (config.styleAnchor.isNotBlank()) {
            val id = exportAssetId("style", roomId, "anchor")
            val old = asset(id)
            if (!old.exportLocked()) {
                if (old == null || old.description != config.styleAnchor || old.name != "剧场画风") {
                    update(listOf(assetOperation(id, "style", "剧场画风", config.styleAnchor)))
                }
                styles++
            }
        }

        if (request.includeLorebooks) {
            val path = "$root/bible/theater-world.md"
            val scenario = if (scope.viewer == StoryReader.Director) player.scenario else player.scenario.publicView()
            val bible = buildString {
                appendLine("# $title · 世界设定")
                for ((label, content) in listOf(
                    "故事前提" to scenario.premise, "当前幕" to scenario.currentAct, "公开目标" to scenario.publicObjective,
                    "隐藏真相" to scenario.hiddenTruth, "世界时间线" to scenario.worldTimeline,
                    "私密目标" to scenario.privateObjective,
                )) {
                    if (content.isNotBlank()) { appendLine("\n## $label"); appendLine(content) }
                }
                books.forEach { appendLorebook(it, scope) }
            }
            writeDocument(path, bible)
            val document = DocumentRef("剧场世界设定", path)
            val refs = snapshot.production.bible.filterNot { it.path == path } + document
            if (refs != snapshot.production.bible) update(listOf(operation("set_bible") {
                put("documents", Json.encodeToJsonElement(refs))
            }))
            documents++
        }

        if (request.includeScript || stageMedia.isNotEmpty()) {
            val ops = mutableListOf<JsonObject>()
            if (snapshot.production.seasons.none { it.id == "S1" }) ops += operation("upsert_season") {
                put("id", "S1"); put("number", 1)
            }
            val old = episode()
            val scriptPath = "$root/$episodeId/script.md"
            var scriptChanged = false
            val writeScript = request.includeScript && old?.scriptLocked != true
            if (writeScript) {
                val script = buildString {
                    appendLine("# $title · 第一集")
                    for (message in messages) {
                        appendLine("\n## ${message.authorDisplayName}")
                        appendLine(message.content)
                    }
                }
                scriptChanged = writeDocument(scriptPath, script)
                documents++
            }
            if (old == null || writeScript && (scriptChanged || old.scriptPath != scriptPath)) {
                ops += operation("upsert_episode") {
                    put("season_id", "S1"); put("id", episodeId)
                    put("number", old?.number ?: 1); put("title", old?.title ?: title)
                    if (writeScript) put("script_path", scriptPath)
                }
            }
            if (scene() == null) ops += operation("upsert_scene") {
                put("episode_id", episodeId); put("code", sceneCode); put("number", 1)
                put("heading", "剧场舞台")
            }
            update(ops)
        }

        for (payload in stageMedia) {
            if (scene()?.storyboardLocked == true) continue
            val code = stageShotCode(roomId, payload.id)
            val old = scene()?.shots?.firstOrNull { it.code == code }
            if (old?.status == ShotStatus.LOCKED) continue
            val source = payload.mediaPath?.let {
                readTheaterWorkspaceMedia(mediaResolver, payload.studioSessionId, it, payload.kind.mediaKind)
            } ?: continue
            val isImage = payload.kind == StoryStageMediaKind.IMAGE
            val path = copyMedia("$episodeId/${if (isImage) "keyframes" else "takes"}", source)
            val previewPath = if (isImage) path else payload.posterPath?.let {
                readTheaterWorkspaceMedia(mediaResolver, payload.studioSessionId, it, MediaKind.IMAGE)
            }?.let { copyMedia("$episodeId/keyframes", it) }
            val input = previewPath?.let {
                ShotInput(if (isImage) InputRole.FIRST_FRAME else InputRole.REFERENCE, it, if (isImage) "舞台插画" else "视频封面")
            }
            val mode = if (isImage) ShotMode.FIRST_FRAME else if (input != null) ShotMode.REFERENCE else ShotMode.TEXT
            val shotTitle = exportTitle(payload.prompt, if (isImage) "舞台插画" else "舞台视频")
            val duration = (payload.durationSeconds?.takeIf { it > 0 } ?: config.defaultVideoDurationSeconds).toDouble()
            val prompt = payload.prompt.take(7000)
            val inputs = listOfNotNull(input)
            val preview = previewPath?.let { PreviewKind.KEYFRAME }
            val location = payload.sceneBindingId?.let { asset(exportAssetId("loc", roomId, it)) }?.id
            val appearances = payload.participantIds.distinct().mapNotNull { participantId ->
                val character = asset(exportAssetId("char", roomId, participantId)) ?: return@mapNotNull null
                val look = character.looks.firstOrNull { it.id == "theater" } ?: return@mapNotNull null
                ShotAppearance(character.id, look.id, ProductionRules.defaultSlotsForAppearance(look))
            }
            val ops = mutableListOf<JsonObject>()
            if (old == null || old.title != shotTitle || old.durationSeconds != duration ||
                old.mode != mode || (!old.promptUserEdited && old.prompt != prompt) ||
                old.inputs != inputs || old.previewPath != previewPath ||
                old.preview != preview || old.locationAssetId != location || old.appearances != appearances) {
                ops += operation("upsert_shot") {
                    put("episode_id", episodeId); put("scene_code", sceneCode); put("code", code)
                    put("title", shotTitle); put("duration_seconds", duration); put("prompt", prompt)
                    put("mode", mode.name.lowercase())
                    put("inputs", Json.encodeToJsonElement(inputs))
                    put("location_asset_id", location?.let(::JsonPrimitive) ?: JsonNull)
                    put("appearances", Json.encodeToJsonElement(appearances))
                    put("preview", if (previewPath != null) JsonPrimitive("keyframe") else JsonNull)
                    put("preview_path", previewPath?.let(::JsonPrimitive) ?: JsonNull)
                }
            }
            if (!isImage && old?.takes.orEmpty().none { it.path == path }) {
                // 已生成素材的导入不启动生成任务，在同一次更新中恢复项目原有实验模式。
                val experimental = snapshot.production.experimental
                if (!experimental) ops += operation("set_experimental") { put("enabled", true) }
                ops += operation("add_take") {
                    put("episode_id", episodeId); put("shot_code", code); put("path", path)
                    put("service", "剧场画室"); put("mode", mode.name.lowercase())
                    put("note", "舞台媒体 ${payload.id.take(120)}")
                }
                if (!experimental) ops += operation("set_experimental") { put("enabled", false) }
            }
            update(ops)
            if (isImage) keyframes++ else videos++
        }

        return TheaterProductionExportResult(sessionId, productionId, root, characters, locations, styles,
            keyframes, videos, documents)
    }

    private fun StringBuilder.appendLorebook(binding: SessionLorebookEntity, scope: StoryScope) {
        val book = theaterReadOrNull { LorebookCodec.decode(binding.bookSnapshotJson) } ?: return
        val acl = theaterReadOrNull { Json.parseToJsonElement(binding.entryAclMapJson).jsonObject }
        val entries = book.entries.filter { entry ->
            entry.enabled && (scope.viewer == StoryReader.Director || when (val encoded = acl?.get(entry.id)) {
                JsonNull -> entry.visibleRoles == null
                is JsonArray -> entry.visibleRoles != null && scope.access.isVisibleToReader(encoded.toString(), scope.viewer)
                else -> false
            })
        }
        appendLine("\n## ${book.name?.takeIf(String::isNotBlank) ?: "世界书"}")
        entries.forEach { entry ->
            appendLine("\n### ${entry.name?.takeIf(String::isNotBlank) ?: "词条"}")
            appendLine(entry.content)
        }
    }

    companion object {
        private val exportLocks = Array(32) { Mutex() }
    }
}

private fun exportTitle(text: String, fallback: String): String = text.trim().take(120).ifBlank { fallback }

private fun exportAssetId(prefix: String, roomId: String, sourceId: String): String =
    "$prefix-${theaterSha256("$roomId:$sourceId".toByteArray()).take(32)}"

private fun stageShotCode(roomId: String, mediaId: String): String =
    "SC01-${BigInteger(theaterSha256("$roomId:$mediaId".toByteArray()).take(32), 16)}"

private fun operation(name: String, fields: JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject {
    put("op", name)
    fields()
}

private fun assetOperation(id: String, kind: String, name: String, description: String,
    views: List<ReferenceSlot>? = null): JsonObject = operation("upsert_asset") {
    put("id", id); put("kind", kind); put("name", name); put("description", description)
    views?.let { put("reference_views", Json.encodeToJsonElement(it)) }
}

private fun versionOperation(id: String, path: String): JsonObject = operation("add_asset_version") {
    put("asset_id", id); put("path", path)
}
