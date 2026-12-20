package com.promenar.infinity.data.story.studio

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.agent.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.orchestration.*
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.startup.diagnostics.AdbTraceDeadline
import com.promenar.infinity.startup.diagnostics.RichTraceStore
import com.promenar.infinity.ui.chat.manager.skills.theaterTools
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class TheaterHostMediaToolTest : StoryTestRoom() {
    private val access get() = StoryAccessPolicy(db)
    private val runs get() = StoryRunStore(db, access) { 20L }
    private val bridge = StoryToolBridge(clock = { 20L })

    @Test fun `主持人建议按模式开放并随结算锚点持久化`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("主持", gm = true), actor("向导"),
            StoryParticipantDraft("暂离", present = false)))
        val cast = manager.getCast(room.sessionId)
        val gm = cast.single { it.kind == "GM" }
        val present = cast.single { it.displayName == "向导" }
        val scene = catalog.createSceneAsset(StorySceneAssetDraft("冰原站台"))
        val binding = catalog.bindSceneToRoom(room.sessionId, scene.id)
        val manual = StoryToolContext(gm, cast, null, hostStage = StoryHostStage.SETTLEMENT,
            boundScenes = listOf(binding))
        val pending = StoryToolBuffer(StoryStateBoardEnvelope())
        val proposal = ProtocolToolCall("suggest", "propose_stage_media", buildJsonObject {
            put("title", "风雪对峙")
            put("prompt", "广角构图，冰原站台风雪中的向导")
            put("scene_id", binding.name)
            put("participant_ids", JsonArray((cast.map { it.id } + "foreign").map(::JsonPrimitive)))
        }.toString())
        assertFalse(bridge.tools(manual).any { it.function.name == proposal.name })
        assertFalse(hostInstruction(StoryHostStage.SETTLEMENT, manual).contains(proposal.name))
        assertTrue(hostInstruction(StoryHostStage.SETTLEMENT, manual).contains(binding.id))
        assertFalse(bridge.tools(manual).single { it.function.name == SETTLEMENT_TOOL }.function.parameters.contains(proposal.name))
        assertEquals(StoryToolCode.TOOL_NOT_AVAILABLE, bridge.execute(manual, pending, proposal).code)
        assertNull(pending.mediaSuggestion)
        fun bundled(call: ProtocolToolCall) = ProtocolToolCall("batch", SETTLEMENT_TOOL, buildJsonObject {
            putJsonArray("actions") {
                add(buildJsonObject {
                    put("tool", call.name)
                    put("arguments", Json.parseToJsonElement(call.arguments))
                })
            }
        }.toString())
        assertFalse(bridge.execute(manual, pending, bundled(proposal)).ok)
        assertNull(pending.mediaSuggestion)
        catalog.updateStudioConfig(room.sessionId, StoryRoomStudioConfig(StoryStudioTriggerMode.HOST_SUGGEST))
        val enabled = manual.copy(studioTriggerMode = StoryStudioTriggerMode.HOST_SUGGEST)
        assertTrue(bridge.tools(enabled).any { it.function.name == proposal.name })
        assertTrue(hostInstruction(StoryHostStage.SETTLEMENT, enabled).contains("手动确认"))
        assertTrue(bridge.tools(enabled).single { it.function.name == SETTLEMENT_TOOL }.function.parameters.contains(proposal.name))
        assertFalse(bridge.tools(enabled.copy(hostStage = StoryHostStage.PLANNING)).any { it.function.name == proposal.name })
        assertTrue(bridge.execute(enabled, StoryToolBuffer(StoryStateBoardEnvelope()), bundled(proposal)).ok)
        assertFalse(bridge.execute(enabled, pending, proposal.copy(arguments = """{"title":"建议","prompt":"公开画面","scene_id":"foreign"}""")).ok)
        assertNull(pending.mediaSuggestion)
        val receipt = bridge.executeHostRound(enabled, pending, listOf(proposal), 0).single()
        assertTrue(receipt.ok)
        assertTrue(receipt.terminal)
        assertTrue(receipt.body.contains("手动确认"))
        val suggestion = requireNotNull(pending.mediaSuggestion)
        assertEquals(binding.id, suggestion.sceneBindingId)
        assertEquals(listOf(present.id), suggestion.participantIds)
        assertEquals(StoryStageMediaKind.IMAGE, suggestion.kind)
        assertEquals(suggestion, pending.settlementSnapshot().mediaSuggestion)
        val artifacts = db.storyArtifactDao()
        assertTrue(artifacts.getArtifacts(room.sessionId, StoryArtifactKind.MEDIA_SUGGESTION.name).isEmpty())
        val store = runs
        val scope = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Gm)
        val lease = store.acquire(room.sessionId, "suggestion", "CONTINUE", null).run
        val anchor = MessageEntity("suggestion-anchor", room.sessionId, "assistant", "风雪渐急",
            createdAt = 20L, parentMessageId = scope.activeHeadMessageId, storyAuthorKind = "NARRATOR")
        store.commit(lease, anchor, gm, pending, scope)
        val saved = artifacts.getArtifacts(room.sessionId, StoryArtifactKind.MEDIA_SUGGESTION.name).single()
        assertEquals(anchor.id, saved.anchorMessageId)
        assertEquals(suggestion, StoryMediaSuggestionCodec.decode(saved.payloadJson))
        assertTrue(artifacts.getArtifacts(room.sessionId, StoryArtifactKind.STAGE_MEDIA.name).isEmpty())
        assertNull(db.storyRoomDao().getRoom(room.sessionId)?.studioSessionId)
    }

    @Test fun `切换场景只允许房间绑定且失败批次不改变缓冲区`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("主持", gm = true)))
        val other = room("另一房间")
        val first = catalog.bindSceneToRoom(room.sessionId, catalog.createSceneAsset(StorySceneAssetDraft("站台")).id)
        val second = catalog.bindSceneToRoom(room.sessionId, catalog.createSceneAsset(StorySceneAssetDraft("车厢")).id)
        val foreign = catalog.bindSceneToRoom(other.sessionId, first.sourceSceneId!!)
        val gm = manager.getCast(room.sessionId).single()
        val ctx = StoryToolContext(gm, listOf(gm), null, hostStage = StoryHostStage.SETTLEMENT,
            boundScenes = listOf(first, second), activeSceneBindingId = first.id)
        val buffer = StoryToolBuffer(StoryStateBoardEnvelope())
        fun switch(id: String) = ProtocolToolCall("scene", "set_active_scene",
            buildJsonObject { put("scene_id", id) }.toString())
        assertFalse(bridge.tools(ctx.copy(boundScenes = emptyList())).any { it.function.name == "set_active_scene" })
        assertFalse(bridge.execute(ctx, buffer, switch(foreign.id)).ok)
        assertNull(buffer.activeSceneBindingId)
        val rejected = bridge.executeHostRound(ctx, buffer, listOf(switch(second.id), switch(foreign.id)), 0)
        assertTrue(rejected.none { it.ok })
        assertNull(buffer.activeSceneBindingId)
        assertTrue(bridge.execute(ctx, buffer, switch(second.name)).ok)
        assertEquals(second.id, buffer.settlementSnapshot().activeSceneBindingId)
        val store = runs
        val scope = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Gm)
        val lease = store.acquire(room.sessionId, "scene-switch", "CONTINUE", null).run
        val anchor = MessageEntity("scene-anchor", room.sessionId, "assistant", "进入车厢",
            createdAt = 20L, parentMessageId = scope.activeHeadMessageId, storyAuthorKind = "NARRATOR")
        store.commit(lease, anchor, gm, buffer, scope)
        assertEquals(second.id, db.storyRoomDao().getRoom(room.sessionId)?.activeSceneBindingId)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `场景查询和媒体绑定隔离库与房间且不披露物理路径`() = runBlocking<Unit> {
        val room = room()
        val other = room("另一房间")
        val scene = catalog.createSceneAsset(StorySceneAssetDraft("冰原", atmosphere = "风雪", tags = listOf("雪地")))
        val binding = catalog.bindSceneToRoom(room.sessionId, scene.id)
        val foreign = catalog.bindSceneToRoom(other.sessionId, scene.id)
        val bitmap = Bitmap.createBitmap(16, 12, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().use { stream ->
            try {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                stream.toByteArray()
            } finally {
                bitmap.recycle()
            }
        }
        val source = File(assets.root, "source.png").apply { writeBytes(bytes) }
        val workspace = object : StoryWorkspaceMedia {
            override suspend fun <T> stage(sessionId: String, rawPath: String,
                use: suspend (File, ByteArray, StoryWorkspaceMediaProbe) -> T): T {
                assertEquals("work", sessionId)
                assertEquals("/media/source.png", workspaceVirtualPath(rawPath))
                return use(source, bytes, StoryWorkspaceMediaProbe("png", 16, 12, null, true, false, false, bytes.size))
            }
            override fun cropImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray = bytes
        }
        val service = TheaterAgentService(db, catalog, manager, access, runs,
            StoryAvatarStore(File(assets.root, "avatars")), workspace)
        suspend fun call(tool: String, action: String, vararg fields: Pair<String, String>) =
            service.execute(tool, buildJsonObject {
                put("action", action)
                fields.forEach { (key, value) -> put(key, value) }
            }, "work")
        suspend fun bindLibrary(label: String? = null) = call("theater_media", "bind_scene_image",
            *(listOf("scene_id" to scene.id, "workspace_path" to "/media/source.png") +
                listOfNotNull(label?.let { "view_label" to it })).toTypedArray())
        bindLibrary()
        bindLibrary("侧面")
        val slotId = catalog.getScene(scene.id)!!.manifest().views.single().id
        bindLibrary("侧面")
        assertEquals(slotId, catalog.getScene(scene.id)!!.manifest().views.single().id)
        val detail = call("theater_query", "get_scene", "scene_id" to scene.id)
        assertTrue(detail.toString().contains("侧面"))
        assertFalse(detail.toString().contains(assets.root.absolutePath))
        val listed = call("theater_query", "list_scenes", "keyword" to "雪地")
        assertEquals(JsonPrimitive(2), listed.getValue("items").jsonArray.single().jsonObject["bound_room_count"])
        call("theater_media", "bind_room_scene_image", "room_id" to room.sessionId,
            "binding_id" to binding.id, "workspace_path" to "/media/source.png", "view_label" to "室内")
        assertEquals("室内", catalog.listRoomScenes(room.sessionId).single().manifest().views.single().label)
        assertEquals("侧面", catalog.getScene(scene.id)!!.manifest().views.single().label)
        assertTrue(runCatching { call("theater_media", "set_active_scene", "room_id" to room.sessionId,
            "binding_id" to foreign.id) }.isFailure)
        call("theater_media", "set_active_scene", "room_id" to room.sessionId, "binding_id" to binding.id)
        val roomScenes = call("theater_query", "list_room_scenes", "room_id" to room.sessionId)
        assertEquals(JsonPrimitive(binding.id), roomScenes["active_scene_binding_id"])
        assertFalse(roomScenes.toString().contains(assets.root.absolutePath))
        assertTrue(runCatching { call("theater_media", "bind_scene_image", "scene_id" to scene.id,
            "workspace_path" to source.absolutePath) }.isFailure)
        assertTrue(call("theater_query", "list_stage_media", "room_id" to room.sessionId)
            .getValue("items").jsonArray.isEmpty())
        val schemas = theaterTools(service).associate { tool ->
            tool.name to Json.parseToJsonElement(tool.parametersSchema).jsonObject.getValue("properties").jsonObject
        }
        for ((tool, actions) in mapOf(
            "theater_query" to setOf("list_scenes", "get_scene", "list_room_scenes", "list_stage_media"),
            "theater_media" to setOf("bind_scene_image", "bind_room_scene_image", "set_active_scene"),
        )) {
            val properties = schemas.getValue(tool)
            val advertised = properties.getValue("action").jsonObject.getValue("enum").jsonArray.map { it.jsonPrimitive.content }
            assertTrue(advertised.containsAll(actions))
            for (action in actions) assertTrue(properties.keys.containsAll(theaterActionArguments.getValue(tool).getValue(action)))
        }
    }

    @Test fun `舞台媒体只查询活跃分支及当前可见域并隔离锁定与物理路径`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("主持", gm = true), actor("向导")))
        val gm = manager.getCast(room.sessionId).single { it.kind == "GM" }
        val studio = SessionEntity("studio-fixture", "agent", createdAt = 1L, updatedAt = 1L)
        db.sessionDao().insert(studio)
        catalog.bindStudioSession(room.sessionId, studio.id)
        val scene = catalog.createSceneAsset(StorySceneAssetDraft("站台"))
        val binding = catalog.bindSceneToRoom(room.sessionId, scene.id)
        val rootId = requireNotNull(room.activeHeadMessageId)
        val privateAnchor = message(room.sessionId, "幕后准备", rootId, author = "GM", seat = gm.id, audience = listOf("GM"))
        val current = message(room.sessionId, "公开转场", privateAnchor.id)
        val offBranch = message(room.sessionId, "其他分支", rootId, makeHead = false)
        val store = runs
        suspend fun save(id: String, anchor: String, kind: StoryStageMediaKind, path: String?) =
            store.upsertStageMediaArtifact(room.sessionId, anchor, StoryStageMediaPayload(
                id, kind, StoryStageMediaStatus.COMPLETED, "画面 $id", studioSessionId = studio.id,
                mediaPath = path, createdAt = 10L,
            ))
        save("public-video", current.id, StoryStageMediaKind.VIDEO, "media/stage.mp4")
        save("private-image", privateAnchor.id, StoryStageMediaKind.IMAGE, "media/private.png")
        save("off-branch-image", offBranch.id, StoryStageMediaKind.IMAGE, "media/other.png")
        val legacy = StoryStageMediaPayload("legacy", StoryStageMediaKind.IMAGE, StoryStageMediaStatus.FAILED,
            "旧画面", studioSessionId = studio.id, mediaPath = "/Users/example/hidden.png", createdAt = 2L)
        db.storyArtifactDao().insertArtifact(StoryArtifactEntity("legacy-row", room.sessionId, current.id,
            StoryArtifactKind.STAGE_MEDIA.name, "STUDIO", legacy.id, payloadJson = StoryStageMediaCodec.encode(legacy), createdAt = 2L))
        store.upsertMediaSuggestionArtifact(room.sessionId, current.id,
            StoryMediaSuggestionPayload("suggestion", StoryStageMediaKind.IMAGE, "转场", "公开画面"))
        val service = TheaterAgentService(db, catalog, manager, access, store,
            StoryAvatarStore(File(assets.root, "avatars")), object : StoryWorkspaceMedia {
                override suspend fun <T> stage(sessionId: String, rawPath: String,
                    use: suspend (File, ByteArray, StoryWorkspaceMediaProbe) -> T): T = error("查询不得读取工作区")
                override fun cropImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray = error("查询不得裁图")
            })
        suspend fun query(kind: String? = null): List<JsonObject> =
            service.execute("theater_query", buildJsonObject {
                put("action", "list_stage_media")
                put("room_id", room.sessionId)
                kind?.let { put("kind", it) }
            }, "work").getValue("items").jsonArray.map { it.jsonObject }
        assertEquals(setOf("public-video", "legacy"), query().map { it.getValue("id").jsonPrimitive.content }.toSet())
        assertEquals(JsonPrimitive("media/stage.mp4"), query("video").single()["media_path"])
        assertEquals(JsonNull, query("image").single()["media_path"])
        manager.setPerspective(room.sessionId, StoryPerspective.DIRECTOR)
        assertEquals(setOf("public-video", "private-image", "legacy"), query().map { it.getValue("id").jsonPrimitive.content }.toSet())
        manager.setPerspective(room.sessionId, StoryPerspective.PLAYER)
        manager.setSpoilerLock(room.sessionId, true)
        assertTrue(query().isEmpty())
        val snapshots = db.runInDatabaseTransaction {
            RichTraceStore(db, AdbTraceDeadline(System.nanoTime() + 30_000_000_000L), room.sessionId, true).storySnapshotRecords(room.sessionId)
        }
        val roomRecord = snapshots.single { it["event"] == JsonPrimitive("trace.story_room") }
        assertEquals(JsonPrimitive(DiagnosticRedactor.correlationId(studio.id)), roomRecord["studioSessionId"])
        assertEquals(JsonPrimitive(DiagnosticRedactor.correlationId(binding.id)), roomRecord["activeSceneBindingId"])
        assertEquals(JsonPrimitive(1), roomRecord["boundSceneCount"])
        assertEquals(3, snapshots.count { it["event"] == JsonPrimitive("trace.stage_media") })
        assertEquals(1, snapshots.count { it["event"] == JsonPrimitive("trace.media_suggestion") })
        assertFalse(snapshots.toString().contains("/Users/"))
        assertFalse(snapshots.toString().contains("off-branch-image"))
        val restricted = db.runInDatabaseTransaction {
            RichTraceStore(db, AdbTraceDeadline(System.nanoTime() + 30_000_000_000L), room.sessionId, false).storySnapshotRecords(room.sessionId)
        }
        assertTrue(restricted.isEmpty())
    }

    @Test fun `诊断舞台媒体只保留安全路径和允许的元数据`() {
        val payload = buildJsonObject {
            put("id", "media-id")
            put("kind", "video")
            put("status", "failed")
            put("mediaPath", "/Users/example/private.png")
            put("selected", true)
            put("prompt", "不导出的画面提示")
            put("errorMessage", "失败 Authorization: Bearer sample-secret")
        }
        val projected = DiagnosticRedactor.storyArtifactFields("STAGE_MEDIA", payload)
        assertEquals(JsonPrimitive("video"), projected["kind"])
        assertEquals(JsonPrimitive(true), projected["selected"])
        assertFalse(projected.toString().contains("/Users/"))
        assertFalse(projected.toString().contains("sample-secret"))
        assertFalse(projected.containsKey("prompt"))
        val safe = DiagnosticRedactor.storyArtifactFields("STAGE_MEDIA",
            JsonObject(payload + ("mediaPath" to JsonPrimitive("media/stage.mp4"))))
        assertEquals(JsonPrimitive("media/stage.mp4"), safe["mediaPath"])
    }
}
