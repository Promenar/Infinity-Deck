package com.promenar.infinity.data.story.agent

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.external.StoryExternalTestLibrary
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class TheaterDirectorToolsAndTranscriptTest : StoryTestRoom() {
    private val service by lazy {
        val access = StoryAccessPolicy(db)
        TheaterAgentService(db, catalog, manager, access, StoryRunStore(db, access) { 1L },
            StoryAvatarFiles(File(assets.root, "avatars")), object : StoryWorkspaceMedia {
                override suspend fun <T> stage(
                    sessionId: String, rawPath: String, use: suspend (File, ByteArray, StoryWorkspaceMediaProbe) -> T,
                ): T = error("未预期的媒体读取")

                override fun cropImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray =
                    error("未预期的媒体裁切")
            })
    }

    private suspend fun call(tool: String, body: String): JsonObject =
        service.execute("theater_$tool", Json.parseToJsonElement(body).jsonObject, "普通会话")

    private suspend fun detail(id: String) = call("query", """{"action":"get_room","room_id":"$id"}""")

    private fun JsonObject.strings(key: String) = getValue(key).jsonArray.map { it.jsonPrimitive.content }

    @Test fun `导演建房保存叙事风格与仅主持资料并按视角查询`() = runBlocking<Unit> {
        val library = StoryExternalTestLibrary(db)
        library.seed()
        val id = call("room", """{"action":"create","title":"群像剧场","participants":[{"name":"甲"}],
            "participation_mode":"DIRECTOR","narrative_style":"NOVEL_ENSEMBLE",
            "external_knowledge":{"enabled":true,"gm_only_document_ids":["${library.future}"],
            "gm_only_folder_ids":["${library.folder}"]}}""").getValue("id").jsonPrimitive.content
        val saved = db.storyRoomDao().getRoom(id)!!.playerSnapshot().roomConfig
        assertEquals(StoryParticipationMode.DIRECTOR, saved.participationMode)
        assertEquals(StoryNarrativeStyle.NOVEL_ENSEMBLE, saved.narrativeStyle)
        assertEquals(listOf(library.future), saved.externalKnowledge.gmOnlyDocumentIds)
        assertEquals(listOf(library.folder), saved.externalKnowledge.gmOnlyFolderIds)
        val queried = detail(id)
        assertEquals(JsonPrimitive("DIRECTOR"), queried["participation_mode"])
        assertEquals(JsonPrimitive("NOVEL_ENSEMBLE"), queried["narrative_style"])
        assertEquals(JsonPrimitive("DIRECTOR"), queried["perspective"])
        val external = queried.getValue("external_knowledge").jsonObject
        assertEquals(listOf(library.future), external.strings("gm_only_document_ids"))
        assertEquals(listOf(library.folder), external.strings("gm_only_folder_ids"))
        val roleplayId = call("room", """{"action":"create","title":"角色剧场","participants":[{"name":"乙"}],
            "external_knowledge":{"gm_only_document_ids":["${library.first}"]}}""").getValue("id").jsonPrimitive.content
        assertFalse("gm_only_document_ids" in detail(roleplayId).getValue("external_knowledge").jsonObject)
        manager.setPerspective(roleplayId, StoryPerspective.DIRECTOR)
        assertEquals(listOf(library.first), detail(roleplayId).getValue("external_knowledge").jsonObject.strings("gm_only_document_ids"))
    }

    @Test fun `更新草稿参与模式与开演后叙事风格保留未指定的资料挂载`() = runBlocking<Unit> {
        val library = StoryExternalTestLibrary(db)
        library.seed()
        val draft = room()
        val id = draft.sessionId
        call("room", """{"action":"update_draft","room_id":"$id","participation_mode":"DIRECTOR",
            "narrative_style":"NOVEL_ENSEMBLE","external_knowledge":{"gm_only_document_ids":["${library.future}"]}}""")
        assertEquals(JsonPrimitive("DIRECTOR"), detail(id)["participation_mode"])
        message(id, "推进剧情", draft.activeHeadMessageId, author = "DIRECTOR")
        call("admin", """{"action":"update_started_room","room_id":"$id","participation_mode":"DIRECTOR",
            "narrative_style":"RPG_DIALOGUE","external_knowledge":{"gm_only_folder_ids":["${library.folder}"]}}""")
        val queried = detail(id)
        assertEquals(JsonPrimitive("DIRECTOR"), queried["participation_mode"])
        assertEquals(JsonPrimitive("RPG_DIALOGUE"), queried["narrative_style"])
        val external = queried.getValue("external_knowledge").jsonObject
        assertEquals(listOf(library.future), external.strings("gm_only_document_ids"))
        assertEquals(listOf(library.folder), external.strings("gm_only_folder_ids"))
        assertTrue(runCatching {
            call("admin", """{"action":"update_started_room","room_id":"$id","participation_mode":"ROLEPLAY"}""")
        }.isFailure)
        assertEquals(JsonPrimitive("DIRECTOR"), detail(id)["participation_mode"])
    }

    @Test fun `场景绑定返回去重映射且切换时可控制是否同步演员`() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("甲"), actor("乙"), actor("主持", gm = true))).sessionId
        val (a, b, gm) = manager.getCast(id)
        val first = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("站台")).id)
        val second = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("餐车")).id)
        val assigned = call("media", """{"action":"set_scene_cast","room_id":"$id","binding_id":"${first.id}",
            "participant_ids":["${a.id}","${a.id}"]}""")
        assertEquals(listOf(a.id), assigned.getValue("scene_cast_map").jsonObject.strings(first.id))
        call("media", """{"action":"set_scene_cast","room_id":"$id","binding_id":"${second.id}","participant_ids":["${b.id}"]}""")
        assertTrue(runCatching {
            call("media", """{"action":"set_scene_cast","room_id":"$id","binding_id":"${first.id}","participant_ids":["${gm.id}"]}""")
        }.isFailure)
        call("media", """{"action":"set_active_scene","room_id":"$id","binding_id":"${first.id}"}""")
        assertEquals(listOf("PRESENT", "ABSENT", "PRESENT"), manager.getCast(id).map { it.presence })
        call("media", """{"action":"set_active_scene","room_id":"$id","binding_id":"${second.id}","sync_cast":false}""")
        assertEquals(listOf("PRESENT", "ABSENT", "PRESENT"), manager.getCast(id).map { it.presence })
        call("media", """{"action":"set_active_scene","room_id":"$id","binding_id":"${second.id}","sync_cast":true}""")
        assertEquals(listOf("ABSENT", "PRESENT", "PRESENT"), manager.getCast(id).map { it.presence })
        assertEquals(listOf(a.id), detail(id).getValue("scene_cast_map").jsonObject.strings(first.id))
        val scenes = call("query", """{"action":"list_room_scenes","room_id":"$id"}""").getValue("items").jsonArray
            .map { it.jsonObject }.associateBy { it.getValue("id").jsonPrimitive.content }
        assertEquals(listOf(b.id), scenes.getValue(second.id).strings("linked_participant_ids"))
        assertEquals(JsonPrimitive(true), scenes.getValue(second.id)["active"])
        val cleared = call("media", """{"action":"set_scene_cast","room_id":"$id","binding_id":"${first.id}","participant_ids":[]}""")
        assertFalse(first.id in cleared.getValue("scene_cast_map").jsonObject)
    }

    @Test fun `实录按活跃分支书签闭区间导出并默认过滤导演指令及空消息`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("实录", listOf(actor("甲").copy(description = "角".repeat(220)), actor("主持", gm = true)),
            opening = "开场", roomConfig = StoryRoomConfig(participationMode = StoryParticipationMode.DIRECTOR,
                narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE)))
        val id = room.sessionId
        val seat = manager.getCast(id).first { it.kind == "CHARACTER" }
        val scene = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("站台")).id)
        manager.setActiveScene(id, scene.id)
        val from = message(id, "起点", room.activeHeadMessageId, author = "NARRATOR")
        val cue = message(id, "导演调度", from.id, author = "DIRECTOR")
        val blank = message(id, " \n", cue.id, author = "DIRECTOR")
        val end = message(id, "终点", blank.id, author = "CHARACTER", seat = seat.id)
        val tail = message(id, "区间外", end.id, author = "NARRATOR")
        message(id, "末尾导演调度", tail.id, author = "DIRECTOR")
        val branch = message(id, "非活跃分支", from.id, author = "NARRATOR", makeHead = false)
        suspend fun bookmark(messageId: String) = call("room", """{"action":"create_bookmark","room_id":"$id",
            "message_id":"$messageId","title":"存档"}""").getValue("id").jsonPrimitive.content
        val startId = bookmark(from.id)
        val endId = bookmark(end.id)
        val branchId = bookmark(branch.id)
        val interval = """{"action":"export_transcript","room_id":"$id","from_bookmark_id":"$startId","to_bookmark_id":"$endId"}"""
        val exported = call("query", interval)
        fun entries(result: JsonObject) = result.getValue("entries").jsonArray.map { it.jsonObject }
        assertEquals(listOf(from.id, end.id), entries(exported).map { it.getValue("message_id").jsonPrimitive.content })
        assertEquals(JsonPrimitive(1), exported["filtered_director_cue_count"])
        assertEquals(JsonPrimitive(2), exported["entry_count"])
        assertEquals(JsonPrimitive("DIRECTOR"), exported["participation_mode"])
        assertEquals(JsonPrimitive("NOVEL_ENSEMBLE"), exported["narrative_style"])
        assertEquals(JsonPrimitive("站台"), exported["active_scene_name"])
        assertEquals(JsonPrimitive("甲"), entries(exported).last()["author_name"])
        assertEquals(JsonPrimitive("CHARACTER"), entries(exported).last()["author_kind"])
        assertEquals(JsonPrimitive(end.createdAt), entries(exported).last()["created_at"])
        val cast = exported.getValue("cast").jsonArray.single().jsonObject
        assertEquals(JsonPrimitive(seat.id), cast["id"])
        assertEquals(JsonPrimitive("PRESENT"), cast["presence"])
        assertEquals(JsonPrimitive("角".repeat(200)), cast["description"])
        assertTrue("state_summary" in exported)
        val withCues = call("query", interval.dropLast(1) + ""","include_director_cues":true,"include_state_delta":false}""")
        assertEquals(listOf(from.id, cue.id, end.id), entries(withCues).map { it.getValue("message_id").jsonPrimitive.content })
        assertEquals(JsonPrimitive(0), withCues["filtered_director_cue_count"])
        assertFalse("state_summary" in withCues)
        val recent = call("query", """{"action":"export_transcript","room_id":"$id","recent_limit":2}""")
        assertEquals(listOf(end.id, tail.id), entries(recent).map { it.getValue("message_id").jsonPrimitive.content })
        assertEquals(JsonPrimitive(2), recent["filtered_director_cue_count"])
        val emptyBounds = call("query", """{"action":"export_transcript","room_id":"$id","from_bookmark_id":"","to_bookmark_id":null,"recent_limit":2}""")
        assertEquals(recent, emptyBounds)
        val since = call("query", """{"action":"export_transcript","room_id":"$id","from_bookmark_id":"$endId","recent_limit":1}""")
        assertEquals(listOf(end.id, tail.id), entries(since).map { it.getValue("message_id").jsonPrimitive.content })
        val until = call("query", """{"action":"export_transcript","room_id":"$id","to_bookmark_id":"$startId"}""")
        assertEquals(listOf(room.activeHeadMessageId, from.id), entries(until).map { it.getValue("message_id").jsonPrimitive.content })
        assertTrue(runCatching {
            call("query", """{"action":"export_transcript","room_id":"$id","recent_limit":201}""")
        }.isFailure)
        assertTrue(runCatching {
            call("query", """{"action":"export_transcript","room_id":"$id","from_bookmark_id":"$branchId"}""")
        }.isFailure)
        assertTrue(runCatching {
            call("query", """{"action":"export_transcript","room_id":"$id","from_bookmark_id":"$endId","to_bookmark_id":"$startId"}""")
        }.isFailure)
    }

    @Test fun `玩家视角导出保留可见状态并遵守私聊和防剧透边界`() = runBlocking<Unit> {
        val id = call("room", """{"action":"create","title":"可见区间","participants":[{"kind":"GM"},{"name":"甲"}],
            "initial_state":{"shared_fields":[{"key":"public","label":"公开字段","type":"text","value":"公开值"}],
            "cards":[{"actor_name":"甲","fields":[{"key":"secret","label":"隐藏字段","type":"text","value":"隐藏值","visibility":"GM_ONLY"}]}]}}""")
            .getValue("id").jsonPrimitive.content
        val initial = db.storyRoomDao().getRoom(id)!!
        val cue = message(id, "导演调度", initial.activeHeadMessageId, author = "DIRECTOR")
        val gmId = manager.getCast(id).single { it.kind == "GM" }.id
        val secret = message(id, "幕后消息", cue.id, author = "GM", seat = gmId, audience = listOf("GM"))
        val publicMessage = message(id, "公开消息", secret.id, author = "NARRATOR")
        val args = """{"action":"export_transcript","room_id":"$id","include_director_cues":true}"""
        val exported = call("query", args)
        assertEquals(JsonPrimitive(1), exported["filtered_director_cue_count"])
        assertEquals(listOf(publicMessage.id), exported.getValue("entries").jsonArray.map { it.jsonObject.getValue("message_id").jsonPrimitive.content })
        assertTrue(exported.getValue("state_summary").toString().contains("公开值"))
        assertFalse(exported.toString().contains("隐藏值"))
        assertFalse(exported.toString().contains("幕后消息"))
        manager.setSpoilerLock(id, true)
        val failure = runCatching { call("query", args) }.exceptionOrNull() as? TheaterToolException
        assertEquals(TheaterError.ACCESS_DENIED, failure?.code)
    }
}
