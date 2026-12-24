package com.promenar.infinity.data.story.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.promenar.infinity.data.story.catalog.*
import java.nio.file.Files
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.StoryToolBridge
import com.promenar.infinity.data.story.orchestration.StoryToolBuffer
import com.promenar.infinity.data.story.orchestration.StoryToolContext
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import kotlinx.coroutines.flow.first
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.domain.media.*
import com.promenar.infinity.ui.chat.manager.skills.theaterTools
import java.io.File
import java.io.InputStream
import java.util.Base64
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class TheaterAgentServiceTest : StoryTestRoom() {
    private val access get() = StoryAccessPolicy(db)
    private val runs get() = StoryRunStore(db, access) { 1L }

    private fun service(
        resolver: WorkspaceMediaResolver = resolver(null),
        inspectVideo: (File) -> StoryVideoMetadata = { error("未预期的视频探测") },
    ) = TheaterAgentService(
        db, catalog, manager, access, runs, StoryAvatarStore(File(assets.root, "avatars")),
        TheaterWorkspaceMedia(ApplicationProvider.getApplicationContext<Context>(), resolver, assets.root, inspectVideo),
    )

    @Test fun `剧场工具创建更新查询灵魂字段并透传房间成员补丁`() = runBlocking<Unit> {
        val agent = service()
        suspend fun call(tool: String, body: String) = agent.execute("theater_$tool", json(body), "会话")
        val cardId = call("character", """{"action":"create","name":"向导","description":"带路人","appearance":"旧斗篷",
            "speech_style":"慢声","mannerisms":"转笔","boundaries":"守约"}""").getValue("id").jsonPrimitive.content
        call("character", """{"action":"update","character_id":"$cardId","appearance":"灰斗篷","mannerisms":""}""")
        val detail = call("query", """{"action":"get_character","character_id":"$cardId"}""")
        val summary = call("query", """{"action":"list_characters"}""").getValue("items").jsonArray.single().jsonObject
        for (row in listOf(detail, summary)) {
            assertThat(row["appearance"]).isEqualTo(JsonPrimitive("灰斗篷"))
            assertThat(row["speech_style"]).isEqualTo(JsonPrimitive("慢声"))
            assertThat(row["mannerisms"]).isEqualTo(JsonPrimitive(""))
            assertThat(row["boundaries"]).isEqualTo(JsonPrimitive("守约"))
        }
        val id = call("room", """{"action":"create","title":"首场","participants":[
            {"character_id":"$cardId","speech_style":"短句"},{"name":"同伴","mannerisms":"敲桌"}]}""")
            .getValue("id").jsonPrimitive.content
        val (guide, companion) = manager.getCast(id)
        assertThat(guide.snapshot().speechStyle).isEqualTo("短句")
        assertThat(guide.snapshot().appearance).isEqualTo("灰斗篷")
        assertThat(companion.snapshot().mannerisms).isEqualTo("敲桌")
        call("room", """{"action":"update_draft","room_id":"$id","participants":[{"participant_id":"${guide.id}","appearance":"蓝斗篷"}]}""")
        val root = db.storyRoomDao().getRoom(id)!!.activeHeadMessageId
        message(id, "开演", root)
        call("admin", """{"action":"update_started_room","room_id":"$id","participants":[{"participant_id":"${guide.id}","boundaries":"保守约定"}]}""")
        val updated = manager.getCast(id).first().snapshot()
        assertThat(updated.appearance).isEqualTo("蓝斗篷")
        assertThat(updated.boundaries).isEqualTo("保守约定")
        assertThat(catalog.getCharacter(cardId)?.soulProfile()?.appearance).isEqualTo("灰斗篷")
        manager.updateParticipantInRoom(id, guide.id, StoryParticipantPatch(appearance = "墨色斗篷"), writeBackToLibrary = true)
        assertThat(catalog.getCharacter(cardId)?.soulProfile()).isEqualTo(
            StoryCharacterSoulProfile("墨色斗篷", "慢声", "", "守约"),
        )
    }

    @Test fun `初始六类型规则关系书签及试演查询遵守防剧透边界`() = runBlocking<Unit> {
        val agent = service()
        suspend fun call(tool: String, body: String) = agent.execute("theater_$tool", json(body), "会话")
        val id = call("room", """{"action":"create","title":"新能力","participants":[{"kind":"GM"},{"name":"向导"}],
            "initial_state":{"shared_fields":[{"key":"bag","label":"库存","type":"inventory","value":[{"name":"火把","qty":2}]},
              {"key":"time","label":"时钟","type":"clock","value":{"current":0,"max":6}}],
              "cards":[{"participant_index":1,"fields":[{"key":"secret","label":"密值","type":"number","value":1,"visibility":"GM_ONLY"}]}],
              "rules":[{"id":"tick","name":"推进","kind":"PER_PUBLIC_TURN_DELTA","target":{"target":"shared","key":"time"},"delta":1},
                {"id":"hidden","name":"幕后规则机密","kind":"PER_PUBLIC_TURN_DELTA","target":{"actor_name":"向导","key":"secret"},"delta":1}]},
            "initial_relations":[{"from":"PLAYER","to":{"actor_name":"向导"},"label":"向导","attitude":10},
              {"from":{"participant_index":1},"to":"PLAYER","label":"暗中观察机密","attitude":-2,"visibility":"ACTOR_SECRET"}]}
        """).getValue("id").jsonPrimitive.content
        val room = db.storyRoomDao().getRoom(id)!!
        val board = runs.boardFor(access.openScope(id, com.promenar.infinity.data.story.access.StoryReader.Player,
            com.promenar.infinity.data.story.access.StoryReader.Player))
        assertThat(board.rules).hasSize(2)
        assertThat(board.shared.board.fields.map { it.type }).containsExactly("inventory", "clock")
        call("room", """{"action":"create_bookmark","room_id":"$id","title":"开篇","note":"重访"}""")
        val bookmarks = call("query", """{"action":"list_bookmarks","room_id":"$id"}""")
        assertThat(bookmarks.getValue("items").jsonArray).hasSize(1)
        assertThat(bookmarks.toString()).doesNotContain("scenarioSnapshot")
        val detail = call("query", """{"action":"get_room","room_id":"$id"}""")
        assertThat(detail.getValue("rules").jsonArray).hasSize(1)
        assertThat(detail.getValue("relations").jsonArray).hasSize(1)
        assertThat(detail.toString()).doesNotContain("幕后规则机密")
        assertThat(detail.toString()).doesNotContain("暗中观察机密")
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        val director = call("query", """{"action":"get_room","room_id":"$id"}""")
        assertThat(director.getValue("rules").jsonArray).hasSize(2)
        assertThat(director.getValue("relations").jsonArray).hasSize(2)
        message(id, "已经开演", room.activeHeadMessageId)
        val bookmark = call("room", """{"action":"create_bookmark","room_id":"$id","title":"演后"}""")
        assertThat(bookmark.getValue("bookmark").jsonObject.getValue("created_by")).isEqualTo(JsonPrimitive("AGENT"))
        val clone = call("room", """{"action":"clone_as_draft","room_id":"$id","title":"试演副本","include_portrait_overrides":false}""")
        val cloneId = clone.getValue("id").jsonPrimitive.content
        assertThat(clone["source_room_id"]).isEqualTo(JsonPrimitive(id))
        assertThat(db.storyRoomDao().getMessages(cloneId)).hasSize(1)
        val clonedBoard = runs.boardFor(access.openScope(cloneId, com.promenar.infinity.data.story.access.StoryReader.Director,
            com.promenar.infinity.data.story.access.StoryReader.Player))
        val oldSeat = manager.getCast(id).single { it.kind == "CHARACTER" }.id
        assertThat(storySnapshotJson.encodeToString(clonedBoard)).doesNotContain(oldSeat)
        call("admin", """{"action":"reset_to_draft","room_id":"$id"}""")
        assertThat(db.storyRoomDao().getMessages(id)).hasSize(1)
        assertThat(call("query", """{"action":"list_bookmarks","room_id":"$id"}""").getValue("items").jsonArray).isEmpty()
        manager.setPerspective(id, StoryPerspective.PLAYER)
        manager.setSpoilerLock(id, true)
        val locked = call("query", """{"action":"get_room","room_id":"$id"}""")
        assertThat(locked.keys).containsNoneOf("bookmarks", "rules", "relations")
        assertThat(call("query", """{"action":"list_bookmarks","room_id":"$id"}""").getValue("items").jsonArray).isEmpty()
        for ((tool, action) in listOf("room" to "clone_as_draft", "admin" to "reset_to_draft")) {
            val failure = runCatching { call(tool, """{"action":"$action","room_id":"$id"}""") }.exceptionOrNull()
            assertThat((failure as TheaterToolException).code).isEqualTo(TheaterError.ACCESS_DENIED)
        }
        manager.resetRoomToDraft(id, allowWhenSpoilerLocked = true)
        assertThat(db.storyRoomDao().getRoom(id)!!.spoilerLocked).isTrue()
    }

    @Test fun `房间快照与查询统一投影三类规则且隔离全部私密引用`() = runBlocking<Unit> {
        val agent = service()
        val fields = listOf("PUBLIC", "ACTOR_PLAYER", "ACTOR_SECRET", "GM_ONLY")
        val cardFields = fields.flatMapIndexed { index, visibility ->
            listOf("v" to "number", "tick" to "number", "label" to "text", "sum" to "number").map { (prefix, type) ->
                val value = if (type == "text") "\"正常\"" else "1"
                """{"key":"$prefix$index","label":"$prefix$index","type":"$type","value":$value,"visibility":"$visibility"}"""
            }
        }.joinToString(",")
        val rules = fields.indices.flatMap { index ->
            val ref = """{"actor_name":"向导","key":"v$index"}"""
            listOf(
                """{"id":"tick-$index","name":"推进$index","kind":"PER_PUBLIC_TURN_DELTA","target":{"actor_name":"向导","key":"tick$index"},"delta":1}""",
                """{"id":"label-$index","name":"标签$index","kind":"THRESHOLD_LABEL","target":{"actor_name":"向导","key":"label$index"},"source":$ref,"bands":[{"max_inclusive":10,"label":"正常"}],"fallback_label":"较高"}""",
                """{"id":"sum-$index","name":"合计$index","kind":"LINEAR_SUM","target":{"actor_name":"向导","key":"sum$index"},"terms":[{"source":{"target":"shared","key":"base"},"weight":1},{"source":$ref,"weight":1}]}""",
            )
        }.joinToString(",")
        val sharedFields = """{"key":"base","label":"基础","type":"number","value":1}"""
        val id = agent.execute("theater_room", json("""{"action":"create","title":"规则投影",
            "participants":[{"kind":"GM"},{"name":"向导"}],
            "initial_state":{"shared_fields":[$sharedFields],"cards":[{"participant_index":1,"fields":[$cardFields]}],"rules":[$rules]}}
        """), "会话").getValue("id").jsonPrimitive.content
        val seat = manager.getCast(id).single { it.kind == "CHARACTER" }.id
        val snapshots = StoryRoomSnapshotService(db)
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        for ((viewer, indices) in listOf(
            StoryReader.Director to listOf(0, 1, 2, 3),
            StoryReader.Gm to listOf(0, 1, 2, 3),
            StoryReader.Player to listOf(0, 1),
            StoryReader.Character(seat) to listOf(0, 1, 2),
        )) {
            val projected = snapshots.observeRoomSnapshot(id, viewer).first()!!.stateBoard.rules
            assertThat(projected.map { it.id }).containsExactlyElementsIn(
                indices.flatMap { index -> listOf("tick-$index", "label-$index", "sum-$index") },
            ).inOrder()
        }
        for ((perspective, reader) in listOf(StoryPerspective.DIRECTOR to StoryReader.Director, StoryPerspective.PLAYER to StoryReader.Player)) {
            manager.setPerspective(id, perspective)
            val snapshot = snapshots.observeRoomSnapshot(id, reader).first()!!
            val query = agent.execute("theater_query", json("""{"action":"get_room","room_id":"$id"}"""), "会话")
            assertThat(query.getValue("rules")).isEqualTo(storySnapshotJson.encodeToJsonElement(snapshot.stateBoard.rules))
        }
        manager.setSpoilerLock(id, true)
        val locked = agent.execute("theater_query", json("""{"action":"get_room","room_id":"$id"}"""), "会话")
        assertThat(locked.keys).doesNotContain("rules")
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `房间媒体工具按情绪独立绑定和清理覆盖槽`() = runBlocking<Unit> {
        val source = File(assets.root.canonicalFile, "换装.png").apply { writeBytes(portraitPng()) }
        val agent = service(resolver(source))
        val room = room()
        val seat = manager.getCast(room.sessionId).single()
        suspend fun media(action: String, mood: String? = null) = agent.execute("theater_media", buildJsonObject {
            put("action", action); put("room_id", room.sessionId); put("participant_id", seat.id)
            if (action.startsWith("bind")) put("workspace_path", "/media/换装.png")
            mood?.let { put("mood", it) }
        }, "会话")
        media("bind_room_portrait_override")
        media("bind_room_portrait_override", "happy")
        media("bind_room_portrait_override", "sad")
        assertThat(manager.getCast(room.sessionId).single().effectiveExpressionMoods()).containsExactly("happy", "sad")
        media("clear_room_portrait_override", "happy")
        val current = manager.getCast(room.sessionId).single()
        assertThat(current.effectiveExpressionMoods()).containsExactly("sad")
        assertThat(current.roomPortraitOverride()).isNotNull()
        val detail = agent.execute("theater_query", json("""{"action":"get_room","room_id":"${room.sessionId}"}"""), "会话")
        val participant = detail.getValue("participants").jsonArray.single().jsonObject
        assertThat(participant["has_portrait_override"]).isEqualTo(JsonPrimitive(true))
        assertThat(participant.getValue("override_moods").jsonArray).containsExactly(JsonPrimitive("sad"))
        media("clear_room_portrait_override")
        assertThat(manager.getCast(room.sessionId).single().effectivePortraitOverrideManifest()).isNull()
    }

    @Test fun `主角与角色初始状态和锁定房间迁移使用脱敏目录及版本围栏`() = runBlocking<Unit> {
        val agent = service()
        suspend fun call(body: String) = agent.execute("theater_room", json(body), "普通会话")
        val id = call("""{"action":"create","title":"迁移","spoiler_locked":true,
            "participants":[{"kind":"GM"},{"name":"向导"}],
            "initial_state":{"player_title":"主角随身",
              "shared_fields":[{"key":"old_bag","label":"旧库存","type":"text","value":"公共旧库存正文"}],
              "player_fields":[
                {"key":"bag","label":"随身","type":"text","value":"主角库存密文"},
                {"key":"switch","label":"暗线","type":"text","value":"主持隐藏正文","visibility":"GM_ONLY"}],
              "cards":[{"participant_index":1,"fields":[
                {"key":"bond","label":"主角与角色的约定","type":"text","value":"主角角色约定正文"},
                {"key":"secret","label":"角色私密标签","type":"text","value":"角色私密正文","visibility":"ACTOR_SECRET"},
                {"key":"dress","label":"披风","type":"text","value":"公开外观正文","visibility":"PUBLIC"}
              ]}]}}""").getValue("id").jsonPrimitive.content
        suspend fun inspect() = call("""{"action":"inspect_state_board","room_id":"$id"}""")
        val board = inspect()
        assertThat(board["viewer"]).isEqualTo(JsonPrimitive("PLAYER"))
        assertThat(board.toString()).contains("主角随身")
        assertThat(board.toString()).contains("PLAYER_PRIVATE")
        val npc = board.getValue("cards").jsonArray.map { it.jsonObject }.single { it["target"] != JsonPrimitive("PLAYER") }
        val npcFields = npc.getValue("fields").jsonArray.map { it.jsonObject }
        assertThat(npcFields.associate { it.getValue("key").jsonPrimitive.content to it["visibility"] }).containsExactly(
            "bond", JsonPrimitive("ACTOR_PLAYER"), "dress", JsonPrimitive("PUBLIC"),
        )
        assertThat(npcFields.none { "visible_to" in it }).isTrue()
        listOf("主角库存密文", "主持隐藏正文", "角色私密标签", "角色私密正文", "公开外观正文", "主角角色约定正文", "暗线").forEach {
            assertThat(board.toString()).doesNotContain(it)
        }
        assertThat(board["cards"]!!.jsonArray).hasSize(2)
        val target = npc.getValue("target").jsonPrimitive.content
        val narrow = """{"action":"migrate_state_fields","room_id":"$id","source_target":"$target","dest_target":"$target","visibility":"ACTOR_PLAYER","field_ids":["dress"]"""
        val narrowPreview = call("$narrow}")
        val narrowRevision = narrowPreview.getValue("revision").jsonPrimitive.long
        for (body in listOf(
            narrow.replace("dress", "missing") + "}",
            narrow.replace("dress", npcFields.single { it["key"] == JsonPrimitive("bond") }.getValue("id").jsonPrimitive.content) + "}",
            narrow.replace("ACTOR_PLAYER", "PUBLIC") + "}",
        )) {
            assertThat(runCatching { call(body) }.exceptionOrNull()).isInstanceOf(TheaterToolException::class.java)
        }
        call("""$narrow,"dry_run":false,"expected_revision":$narrowRevision}""")
        val narrowed = inspect()
        assertThat(narrowed.toString()).contains("ACTOR_PLAYER")
        assertThat(narrowed.toString()).doesNotContain("visible_to")
        val dress = narrowed.getValue("cards").jsonArray.flatMap { it.jsonObject.getValue("fields").jsonArray }
            .map { it.jsonObject }.single { it["key"] == JsonPrimitive("dress") }
        assertThat(dress["visibility"]).isEqualTo(JsonPrimitive("ACTOR_PLAYER"))
        val rev = narrowed["revision"]!!.jsonPrimitive.long
        val move = """{"action":"migrate_state_fields","room_id":"$id","field_ids":["old_bag"]"""
        val preview = call("$move}")
        assertThat(preview["dry_run"]).isEqualTo(JsonPrimitive(true))
        assertThat(preview["revision"]).isEqualTo(JsonPrimitive(rev))
        assertThat(runCatching { call("""$move,"dry_run":false}""") }.exceptionOrNull()).isInstanceOf(TheaterToolException::class.java)
        assertThat(runCatching { call("""$move,"source_target":"PLAYER","dest_target":"shared","visibility":"PUBLIC"}""") }
            .exceptionOrNull()).isInstanceOf(TheaterToolException::class.java)
        assertThat(runCatching { call("""{"action":"migrate_state_fields","room_id":"$id","field_ids":["missing"]}""") }
            .exceptionOrNull()).isInstanceOf(TheaterToolException::class.java)
        val applied = call("""$move,"dry_run":false,"expected_revision":$rev}""")
        assertThat(applied["dry_run"]).isEqualTo(JsonPrimitive(false))
        assertThat(applied.toString()).doesNotContain("公共旧库存正文")
        val after = inspect()
        assertThat(after.getValue("shared").jsonObject.getValue("fields").jsonArray).isEmpty()
        assertThat(after.getValue("cards").jsonArray.single { it.jsonObject["target"] == JsonPrimitive("PLAYER") }.toString())
            .contains("old_bag")
        assertThat(runCatching { call("""$move,"dry_run":false,"expected_revision":$rev}""") }.exceptionOrNull())
            .isInstanceOf(TheaterToolException::class.java)
    }

    @Test fun `状态板 action 拒绝无关参数并说明模式切换路径`() = runBlocking<Unit> {
        val agent = service()
        val id = room().sessionId
        for (action in listOf("inspect_state_board", "migrate_state_fields")) {
            val failure = runCatching {
                agent.execute("theater_room", json(
                    """{"action":"$action","room_id":"$id","perspective":"DIRECTOR"}""",
                ), "普通会话")
            }.exceptionOrNull()
            assertThat(failure).isInstanceOf(TheaterToolException::class.java)
            check(failure is TheaterToolException)
            assertThat(failure.diagnostic().toString()).contains("UNKNOWN_ARGUMENT")
            assertThat(failure.message).contains("不接受 perspective")
            assertThat(failure.message).contains("逐次审批")
        }
    }

    @Test fun `迁移诊断区分可见域错误同名冲突和玩家越权`() = runBlocking<Unit> {
        val agent = service()
        suspend fun call(body: String) = agent.execute("theater_room", json(body), "普通会话")
        val id = call("""{"action":"create","title":"字段迁移","participants":[{"name":"向导"}],
            "initial_state":{"shared_fields":[{"key":"bag","label":"旧库存","type":"text","value":"状态密文"}],
              "player_fields":[{"key":"bag","label":"主角库存","type":"text"}]}}""")
            .getValue("id").jsonPrimitive.content
        val actor = manager.getCast(id).single().id
        suspend fun reject(body: String, code: TheaterError, reason: String) {
            val failure = runCatching { call(body) }.exceptionOrNull() as TheaterToolException
            assertThat(failure.code).isEqualTo(code)
            assertThat(failure.message).contains(reason)
            assertThat(failure.diagnostic().toString()).doesNotContain("状态密文")
        }
        val move = """{"action":"migrate_state_fields","room_id":"$id","field_ids":["bag"]"""
        reject("""$move,"dest_target":"shared","visibility":"GM_ONLY"}""", TheaterError.INVALID_ARGUMENT,
            "shared 仅支持 PUBLIC")
        reject("""$move,"dest_target":"PLAYER","visibility":"PUBLIC"}""", TheaterError.INVALID_ARGUMENT,
            "PLAYER 仅支持 PLAYER_PRIVATE 或 GM_ONLY")
        reject("""$move,"dest_target":"$actor","visibility":"PLAYER_PRIVATE"}""", TheaterError.INVALID_ARGUMENT,
            "角色卡仅支持 ACTOR_PLAYER、ACTOR_SECRET、PUBLIC 或 GM_ONLY")
        reject("""$move,"dest_target":"PLAYER","visibility":"GM_ONLY"}""", TheaterError.ACCESS_DENIED,
            "玩家模式仅允许 shared -> PLAYER (PLAYER_PRIVATE)")
        reject("""$move,"title":"状态密文"}""", TheaterError.UNKNOWN_ARGUMENT, "未声明参数")
        reject("$move}", TheaterError.INVALID_ARGUMENT, "同名同可见域")
        reject("$move}", TheaterError.INVALID_ARGUMENT, "跨角色卡同名字段不能直接并入同一张 PLAYER 卡")
        reject("""{"action":"update_draft","room_id":"$id","perspective":"DIRECTOR"}""",
            TheaterError.ACCESS_DENIED, "逐次审批")
        assertThat(db.storyRoomDao().getRoom(id)?.perspectiveMode).isEqualTo("PLAYER")
    }

    @Test fun `工具创建和查询新配置并以 null 或空白清除模型覆盖`() = runBlocking<Unit> {
        val theatre = service()
        suspend fun call(tool: String, body: String) = theatre.execute(tool, json(body), "普通会话")
        val id = call("theater_room", """{"action":"create","title":"测试","participants":[{"name":"向导"}],
            "rag_top_k":99,"auto_compaction_threshold":0.68,"keep_recent_messages":10,
            "character_word_target":100,"narrator_word_target":300,"narrator_model_id":" narration ",
            "host_model_id":" host ","intent_expander_model_id":" writer ","player_intent_word_target":98,
            "player_intent_pov":"THIRD_PERSON","default_input_mode":"PROSE"}""")
            .getValue("id").jsonPrimitive.content
        suspend fun query() = call("theater_query", """{"action":"get_room","room_id":"$id"}""")
        val before = query()
        assertThat(before["rag_top_k"]).isEqualTo(JsonPrimitive(20))
        assertThat(before["auto_compaction_threshold"]).isEqualTo(JsonPrimitive(0.68))
        assertThat(before["keep_recent_messages"]).isEqualTo(JsonPrimitive(10))
        assertThat(before["character_word_target"]).isEqualTo(JsonPrimitive(100))
        assertThat(before["narrator_word_target"]).isEqualTo(JsonPrimitive(300))
        assertThat(before["narrator_model_id"]).isEqualTo(JsonPrimitive("narration"))
        assertThat(before["host_model_id"]).isEqualTo(JsonPrimitive("host"))
        assertThat(before["intent_expander_model_id"]).isEqualTo(JsonPrimitive("writer"))
        assertThat(before["player_intent_word_target"]).isEqualTo(JsonPrimitive(98))
        assertThat(before["player_intent_pov"]).isEqualTo(JsonPrimitive("THIRD_PERSON"))
        assertThat(before["default_input_mode"]).isEqualTo(JsonPrimitive("PROSE"))
        call("theater_room", """{"action":"update_draft","room_id":"$id","title":"  新标题  ","narrator_model_id":null,
            "host_model_id":null,"intent_expander_model_id":"  ","player_intent_word_target":0,"default_input_mode":"INTENT"}""")
        val after = query()
        assertThat(after["title"]).isEqualTo(JsonPrimitive("新标题"))
        assertThat(after["narrator_model_id"]).isEqualTo(JsonNull)
        assertThat(after["rag_top_k"]).isEqualTo(JsonPrimitive(20))
        assertThat(after["host_model_id"]).isEqualTo(JsonNull)
        assertThat(after["intent_expander_model_id"]).isEqualTo(JsonNull)
        assertThat(after["player_intent_word_target"]).isEqualTo(JsonPrimitive(0))
        assertThat(after["player_intent_pov"]).isEqualTo(JsonPrimitive("THIRD_PERSON"))
        assertThat(after["default_input_mode"]).isEqualTo(JsonPrimitive("INTENT"))
    }

    @Test fun `主持人工具拒绝角色资料与立绘并接受四项技术配置`() = runBlocking<Unit> {
        val service = service()
        suspend fun call(tool: String, input: String) = service.execute("theater_$tool", json(input), "普通会话")
        suspend fun rejected(tool: String, input: String): String {
            val issue = runCatching { call(tool, input) }.exceptionOrNull() as TheaterToolException
            return issue.diagnostic().toString()
        }
        for (field in listOf("character_id", "description", "secret_notes", "system_prompt")) {
            val issue = rejected("room", """{"action":"create","title":"验证","participants":[{"kind":"GM","$field":"资料"}]}""")
            assertThat(issue).contains("/participants/0/$field")
            assertThat(issue).contains("CHARACTER")
        }
        assertThat(rejected("room",
            """{"action":"create","title":"验证","participants":[{"kind":"GM","save_to_library":true}]}"""))
            .contains("/participants/0/save_to_library")
        val id = call("room", """{"action":"create","title":"验证","participants":[{"kind":"GM"},{"name":"系统"}]}""")
            .getValue("id").jsonPrimitive.content
        val host = db.storyRoomDao().getParticipants(id).single { it.kind == "GM" }
        assertThat(host.displayName).isEqualTo(STORY_HOST_DISPLAY_NAME)
        val npcRoom = call("room", """{"action":"create","title":"加席位","participants":[{"name":"甲"}]}""")
            .getValue("id").jsonPrimitive.content
        assertThat(rejected("room", """{"action":"add_participant","room_id":"$npcRoom",
            "participant":{"kind":"GM","name":"GM"}}""")).contains("/participant/name")
        call("room", """{"action":"add_participant","room_id":"$npcRoom","participant":{"kind":"GM"}}""")
        assertThat(db.storyRoomDao().getParticipants(npcRoom).last().displayName).isEqualTo(STORY_HOST_DISPLAY_NAME)

        val target = """"room_id":"$id","participant_id":"${host.id}""""
        for (field in listOf("name", "personality", "post_history_instructions")) {
            assertThat(rejected("admin", """{"action":"update_room_participant",$target,"$field":"资料"}"""))
                .contains("/$field")
        }
        call("admin", """{"action":"update_room_participant",$target,"model_id":"m",
            "speech_model_id":"s","voice_id":"v","sampling":{"temperature":0.5}}""")
        val updated = db.storyRoomDao().getParticipants(id).single { it.kind == "GM" }
        assertThat(listOf(updated.modelId, updated.speechModelId, updated.voiceId, updated.samplingJson))
            .containsExactly("m", "s", "v", """{"temperature":0.5}""")
        for (action in listOf("bind_room_portrait_override", "clear_room_portrait_override")) {
            assertThat(rejected("media", """{"action":"$action",$target}""")).contains("/participant_id")
        }
    }

    @Test fun `房间投影过滤秘密私聊暗骰和旁支并在锁定后隐藏全部历史`() = runBlocking<Unit> {
        val service = service()
        val created = service.execute("theater_room", json("""{
            "action":"create","title":"荒野","opening":"公开开场",
            "inline_player":{"name":"旅人","secret_notes":"密钥一","save_to_library":true},
            "participants":[{"name":"向导","secret_notes":"密钥二","save_to_library":true}]
        }"""), "普通会话")
        val id = created.getValue("id").jsonPrimitive.content
        val room = db.storyRoomDao().getRoom(id)!!
        val root = room.activeHeadMessageId!!
        val seat = manager.getCast(id).single()
        val whisper = message(id, "隐秘私聊", root, "CHARACTER", seat.id, listOf(seat.id))
        message(id, "隐藏分支", root, makeHead = false)
        val tail = message(id, "公开对话", whisper.id)
        db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity(
            "dark", id, tail.id, "key", "CHARACTER", seat.id,
            "{}", """{"value":"暗骰结果"}""", """["${seat.id}"]""", 1,
        ))
        val query = json("""{"action":"get_room","room_id":"$id","include_history":true}""")
        val player = service.execute("theater_query", query, "普通会话").toString()
        assertThat(player).contains("公开对话")
        listOf("密钥一", "密钥二", "隐秘私聊", "暗骰结果", "隐藏分支").forEach { assertThat(player).doesNotContain(it) }
        db.storyRoomDao().updateRoom(room.copy(
            activeHeadMessageId = tail.id, perspectiveMode = "DIRECTOR", spoilerLocked = true, unlockedAt = 1L,
        ))
        val locked = service.execute("theater_query", query, "普通会话").toString()
        assertThat(locked).contains("向导")
        listOf("公开开场", "公开对话", "密钥一", "密钥二", "隐秘私聊").forEach { assertThat(locked).doesNotContain(it) }
    }

    @Test fun `活跃房间回合阻断编辑和删除`() = runBlocking<Unit> {
        val room = room()
        runs.acquire(room.sessionId, "lease", "PLAYER", null)
        for ((tool, action) in listOf("theater_room" to "update_draft", "theater_admin" to "delete_room")) {
            val result = runCatching { service().execute(tool,
                buildJsonObject { put("action", action); put("room_id", room.sessionId)
                    if (action == "update_draft") put("title", "更名") }, "普通会话") }
            assertThat(result.exceptionOrNull()?.message).contains("等待房内回合结束")
        }
        assertThat(db.storyRoomDao().getRoom(room.sessionId)).isNotNull()
    }

    @Test fun theaterToolsNormalizeNarrativeFieldsAndPreserveLiteralIdentifiers() = runBlocking<Unit> {
        val tools = service()
        suspend fun run(tool: String, arguments: JsonObject) =
            tools.execute("theater_$tool", arguments, "当前会话").getValue("id").jsonPrimitive.content
        val escaped = """首行\r\n次行\n末行"""
        val normalized = "首行\n次行\n末行"
        val narrativeKeys = listOf("short_description", "description", "personality", "scenario", "message_examples",
            "post_history_instructions", "system_prompt", "secret_notes", "first_message")
        val characterId = run("character", buildJsonObject {
            put("action", "create")
            put("name", """访客\n一""")
            narrativeKeys.forEach { put(it, escaped) }
            putJsonArray("alternate_greetings") {
                add(escaped)
                add("代码：`C:\\new\\notes.txt`\n原样：\\n")
            }
        })
        val card = catalog.getCharacter(characterId)!!
        listOf(card.descriptionShort, card.description, card.personality, card.scenario, card.messageExamples,
            card.postHistoryInstructions, card.systemPrompt, card.secretNotes, card.firstMessage)
            .forEach { assertThat(it).isEqualTo(normalized) }
        assertThat(card.name).isEqualTo("""访客\n一""")
        assertThat(Json.decodeFromString<List<String>>(card.alternateGreetingsJson))
            .containsExactly(normalized, "代码：`C:\\new\\notes.txt`\n原样：\\n").inOrder()

        val roomId = run("room", buildJsonObject {
            put("action", "create")
            put("title", "归档")
            put("opening", escaped)
            putJsonArray("participants") { add(buildJsonObject { put("character_id", characterId) }) }
            putJsonObject("inline_player") { put("name", "旅人"); put("description", escaped) }
        })
        val room = db.storyRoomDao().getRoom(roomId)!!
        assertThat(db.storyRoomDao().getMessage(roomId, room.activeHeadMessageId!!)!!.content).isEqualTo(normalized)
        assertThat(room.playerProfile().description).isEqualTo(normalized)
        run("room", buildJsonObject {
            put("action", "update_draft")
            put("room_id", roomId)
            put("opening", """找到了文件 `C:\new\notes.txt`\n继续调查""")
        })
        assertThat(db.storyRoomDao().getMessage(roomId, room.activeHeadMessageId)!!.content)
            .isEqualTo("找到了文件 `C:\\new\\notes.txt`\n继续调查")

        val entryId = """clue\n1"""
        val loreArgs = buildJsonObject {
            put("action", "create")
            put("name", "世界书")
            putJsonArray("entries") { add(buildJsonObject { put("id", entryId); put("content", escaped) }) }
        }
        assertThat(TheaterArgs(loreArgs).loreEntries().single().id).isEqualTo(entryId)
        val loreId = run("lorebook", loreArgs)
        val entry = catalog.getLorebook(loreId)!!.book.entries.single()
        assertThat(entry.content).isEqualTo(normalized)
        assertThat(TheaterArgs(buildJsonObject { put("workspace_path", """/media/new\note.png""") })
            .required("workspace_path")).isEqualTo("""/media/new\note.png""")
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `工作区图片与视频以真实探测类型绑定并按所有引用回收`() = runBlocking<Unit> {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        bitmap.setPixel(1, 1, Color.RED)
        val png = try { bitmap.encodePng() } finally { bitmap.recycle() }
        val source = File(assets.root.canonicalFile, "fake.extension").apply { writeBytes(png) }
        val portraitDir = File(assets.root, "story_portraits")
        val avatarDir = File(assets.root, "avatars")
        val inspect: (File) -> StoryVideoMetadata = { StoryVideoMetadata(16, 16, 1000L) }
        val portraits = StoryPortraitStore(portraitDir, { file ->
            assertThat(file.readBytes().decodeToString()).contains("ftyp")
            StoryPortraitStore.VideoInspection(16, 16, 1000, png)
        })
        val repo = StoryCatalogRepository(db, avatarDir, portraits)
        val manager = StoryRoomManager(db, repo)
        val resolver = resolver(source)
        val tools = TheaterAgentService(db, repo, manager, access, runs, StoryAvatarStore(avatarDir),
            TheaterWorkspaceMedia(ApplicationProvider.getApplicationContext(), resolver, assets.root, inspect))
        suspend fun run(tool: String, raw: String) = tools.execute("theater_$tool", json(raw), "当前会话")
        val cardId = run("character", """{"action":"create","name":"向导"}""").getValue("id").jsonPrimitive.content
        val probe = run("query", """{"action":"probe_workspace_media","workspace_path":"/media/source.bin"}""")
        assertThat(probe.getValue("container").jsonPrimitive.content).isEqualTo("png")
        assertThat(probe.getValue("has_alpha").jsonPrimitive.boolean).isTrue()
        run("media", """{"action":"bind_avatar","character_id":"$cardId","workspace_path":"/media/source.bin"}""")
        assertThat(File(repo.getCharacter(cardId)!!.avatarPath!!).isFile).isTrue()
        run("media", """{"action":"bind_portrait","character_id":"$cardId","workspace_path":"/media/source.bin",
            "crop":{"left":0,"top":0,"right":0.5,"bottom":1}}""")
        val image = repo.getCharacter(cardId)!!.portraitManifest().default!!
        assertThat(image.width).isEqualTo(4)
        assertThat(image.hasAlpha).isTrue()
        val roomId = run("room", """{"action":"create","title":"房间","participants":[{"character_id":"$cardId"}]}""")
            .getValue("id").jsonPrimitive.content

        source.writeBytes(byteArrayOf(0, 0, 0, 16) + "ftypisom1234".encodeToByteArray())
        val pathCount = portraitDir.listFiles()!!.size
        assertThat(runCatching {
            run("media", """{"action":"bind_room_portrait_override","room_id":"$roomId",
                "participant_id":"invalid","workspace_path":"/media/source.bin"}""")
        }.isFailure).isTrue()
        assertThat(portraitDir.listFiles()!!.size).isEqualTo(pathCount)
        assertThat(repo.getCharacter(cardId)!!.portraitManifest().default).isEqualTo(image)

        val seat = manager.getCast(roomId).single()
        manager.updateParticipant(roomId, seat.id, StoryParticipantPatch(
            roomPortraitOverride = image, updateRoomPortraitOverride = true,
        ))
        run("media", """{"action":"bind_portrait","character_id":"$cardId","workspace_path":"/media/source.bin"}""")
        val video = repo.getCharacter(cardId)!!.portraitManifest().default!!
        assertThat(video.mediaKind).isEqualTo(StoryPortraitMediaKind.LOOP_VIDEO)
        assertThat(File(video.posterPath!!).isFile).isTrue()
        assertThat(File(image.path).isFile).isTrue()
        run("admin", """{"action":"delete_room","room_id":"$roomId"}""")
        assertThat(File(image.path).exists()).isFalse()
        run("media", """{"action":"clear_portrait","character_id":"$cardId"}""")
        assertThat(File(video.path).exists()).isFalse()
        assertThat(File(video.posterPath!!).exists()).isFalse()
        assertThat(assets.root.listFiles()!!.filter { it.name.startsWith("theater-media-") }).isEmpty()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `媒体兼容输入归一为 nervous 并立即开放房内表情`() = runBlocking<Unit> {
        val source = File(assets.root.canonicalFile, "立绘输入").apply { writeBytes(portraitPng()) }
        val tools = service(resolver(source))
        suspend fun call(tool: String, body: String) = tools.execute("theater_$tool", json(body), "普通会话")
        val cardId = call("character", """{"action":"create","name":"向导"}""").getValue("id").jsonPrimitive.content
        val room = room(cast = listOf(catalog.buildCharacterParticipantSnapshot(cardId), actor("主持", gm = true)))
        val dao = db.storyRoomDao()
        val gm = dao.getParticipants(room.sessionId).single { it.kind == "GM" }
        suspend fun bind(mood: String? = null) = call("media", buildJsonObject {
            put("action", "bind_portrait")
            put("character_id", cardId)
            put("workspace_path", "/media/portrait.png")
            mood?.let { put("mood", it) }
        }.toString())
        val bridge = StoryToolBridge()
        val castBefore = manager.getCast(room.sessionId)
        val actorBefore = castBefore.single { it.kind == "CHARACTER" }
        assertThat(bridge.tools(StoryToolContext(actorBefore, castBefore, null)).map { it.function.name })
            .doesNotContain("set_expression")
        bind()
        bind("neutral")
        for (input in listOf("shy", "nervous")) {
            bind(input)
            val card = catalog.getCharacter(cardId)!!.portraitManifest()
            assertThat(card.expressions.keys).containsExactly("neutral", "nervous")
            val character = call("query", """{"action":"get_character","character_id":"$cardId"}""")
            assertThat(character["moods"]!!.jsonArray.map { it.jsonPrimitive.content })
                .containsExactly("nervous", "neutral").inOrder()
            assertThat(character["has_portrait"]!!.jsonPrimitive.boolean).isTrue()
            card.allPaths().forEach { assertThat(character.toString()).doesNotContain(it) }

            val cast = manager.getCast(room.sessionId)
            val actor = cast.single { it.kind == "CHARACTER" }
            val context = StoryToolContext(actor, cast, null)
            val schema = bridge.tools(context).single { it.function.name == "set_expression" }.function.parameters
            val moods = json(schema).getValue("properties").jsonObject.getValue("mood").jsonObject
                .getValue("enum").jsonArray.map { it.jsonPrimitive.content }
            assertThat(moods).containsExactly("neutral", "nervous").inOrder()
            val buffer = StoryToolBuffer(StoryStateBoardEnvelope(cards = emptyList()))
            assertThat(bridge.execute(context, buffer,
                ProtocolToolCall("expression", "set_expression", """{"mood":"nervous"}""")).ok).isTrue()
            assertThat(buffer.expressionMood).isEqualTo("nervous")
            assertThat(bridge.execute(context, buffer,
                ProtocolToolCall("legacy", "set_expression", """{"mood":"shy"}""")).ok).isFalse()
        }

        val manifest = catalog.getCharacter(cardId)!!.portraitManifest()
        dao.saveParticipant(gm.copy(characterCardId = cardId, characterSnapshotJson =
            storySnapshotJson.encodeToString(StoryActorSnapshot(portraitManifest = manifest))))
        val legacy = room(cast = listOf(catalog.buildCharacterParticipantSnapshot(cardId)))
        val legacySeat = dao.getParticipants(legacy.sessionId).single()
        dao.saveParticipant(legacySeat.copy(characterSnapshotJson = "{}"))
        val firstRead = call("query",
            """{"action":"get_room","room_id":"${legacy.sessionId}","include_history":false}""")
        val inherited = firstRead.getValue("participants").jsonArray.single().jsonObject
        assertThat(inherited.getValue("has_portrait").jsonPrimitive.boolean).isTrue()
        assertThat(inherited.getValue("moods").jsonArray.map { it.jsonPrimitive.content })
            .containsExactly("nervous")
        val detail = call("query", """{"action":"get_room","room_id":"${room.sessionId}","include_history":false}""")
        val participants = detail.getValue("participants").jsonArray.map { it.jsonObject }
            .associateBy { it.getValue("kind").jsonPrimitive.content }
        val character = participants.getValue("CHARACTER")
        assertThat(character.getValue("has_portrait").jsonPrimitive.boolean).isTrue()
        assertThat(character.getValue("moods").jsonArray.map { it.jsonPrimitive.content })
            .containsExactly("nervous")
        val host = participants.getValue("GM")
        assertThat(host.getValue("has_portrait").jsonPrimitive.boolean).isFalse()
        assertThat(host.getValue("moods").jsonArray).isEmpty()
        manifest.allPaths().forEach { assertThat(firstRead.toString()).doesNotContain(it) }
        manifest.allPaths().forEach { assertThat(detail.toString()).doesNotContain(it) }
        assertThat(dao.getParticipants(legacy.sessionId).single().effectivePortraitManifest()).isEqualTo(manifest)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `三类头像支持裁切绑定与清除并只查询头像存在状态`() = runBlocking<Unit> {
        val source = File(assets.root.canonicalFile, "头像输入").apply { writeBytes(portraitPng(12, 8)) }
        val tools = service(resolver(source))
        suspend fun call(tool: String, raw: String) = tools.execute("theater_$tool", json(raw), "普通会话")
        val cardId = call("character", """{"action":"create","name":"向导"}""").getValue("id").jsonPrimitive.content
        val personaId = call("persona", """{"action":"create","name":"玩家"}""").getValue("id").jsonPrimitive.content
        val roomId = call("room", """{"action":"create","title":"房间","persona_id":"$personaId",
            "participants":[{"character_id":"$cardId"},{"kind":"GM"}]}""").getValue("id").jsonPrimitive.content
        val cast = manager.getCast(roomId)
        val seatId = cast.single { it.kind == "CHARACTER" }.id
        val host = cast.single { it.kind == "GM" }
        val legacyAvatar = StoryAvatarStore(File(assets.root, "avatars")).saveImported(portraitPng())
        db.storyRoomDao().saveParticipant(host.copy(avatarPath = legacyAvatar))

        suspend fun checkQuery(seatHasAvatar: Boolean, playerHasAvatar: Boolean) {
            val state = call("query", """{"action":"get_room","room_id":"$roomId"}""")
            val participants = state.getValue("participants").jsonArray.map { it.jsonObject }
            val avatarsByKind = participants.associate {
                it.getValue("kind").jsonPrimitive.content to it.getValue("has_avatar").jsonPrimitive.boolean
            }
            assertThat(avatarsByKind).containsExactly("CHARACTER", seatHasAvatar, "GM", false)
            assertThat(state.getValue("player").jsonObject.getValue("has_avatar").jsonPrimitive.boolean)
                .isEqualTo(playerHasAvatar)
            val personas = call("query", """{"action":"list_personas"}""")
            assertThat(personas.getValue("items").jsonArray.single().jsonObject.getValue("has_avatar").jsonPrimitive.boolean)
                .isEqualTo(playerHasAvatar)
            assertThat(state.toString() + personas).doesNotContain(assets.root.canonicalPath)
        }
        fun cropped(path: String?): File = File(requireNotNull(path)).also {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(it.path, bounds)
            assertThat(bounds.outWidth).isEqualTo(6)
            assertThat(bounds.outHeight).isEqualTo(8)
        }
        val input = """"workspace_path":"/media/input","crop":{"left":0,"top":0,"right":0.5,"bottom":1}"""
        val seatTarget = """"room_id":"$roomId","participant_id":"${seatId}""""
        checkQuery(false, false)
        val libraryReceipt = call("media", """{"action":"bind_avatar","character_id":"$cardId",$input}""")
        val card = cropped(catalog.getCharacter(cardId)!!.avatarPath)
        assertThat(libraryReceipt.toString()).doesNotContain(card.path)
        assertThat(manager.getCast(roomId).single { it.id == seatId }.avatarPath).isEqualTo(card.path)

        call("media", """{"action":"bind_room_avatar",$seatTarget,$input}""")
        val seat = cropped(manager.getCast(roomId).single { it.id == seatId }.avatarPath)
        call("media", """{"action":"bind_persona_avatar","persona_id":"$personaId",$input}""")
        val player = cropped(catalog.getPersona(personaId)!!.avatarPath)
        assertThat(db.storyRoomDao().getRoom(roomId)!!.playerAvatarPath).isEqualTo(player.path)
        checkQuery(true, true)

        call("media", """{"action":"clear_avatar","character_id":"$cardId"}""")
        assertThat(catalog.getCharacter(cardId)!!.avatarPath).isNull()
        assertThat(card.exists()).isFalse()
        assertThat(seat.isFile).isTrue()
        call("media", """{"action":"clear_room_avatar",$seatTarget}""")
        assertThat(seat.exists()).isFalse()
        checkQuery(false, true)
        call("media", """{"action":"clear_persona_avatar","persona_id":"$personaId"}""")
        assertThat(player.exists()).isFalse()
        checkQuery(false, false)
        assertThat(File(legacyAvatar).isFile).isTrue()
    }

    @Test fun `三类头像拒绝非静态媒体并先检查缺失目标 繁忙房和主持人`() = runBlocking<Unit> {
        val source = File(assets.root.canonicalFile, "头像输入")
        val tools = service(resolver(source)) { StoryVideoMetadata(16, 16, 1000L) }
        val card = catalog.saveCharacter(actor("向导").toCharacterCard(1))
        val persona = catalog.savePersona(PlayerPersonaEntity(
            storyId(), "玩家", createdAt = 1, updatedAt = 1,
        ))
        val room = room(cast = listOf(actor("演员"), actor("主持人", gm = true)))
        val seat = manager.getCast(room.sessionId).single { it.kind == "CHARACTER" }
        val host = manager.getCast(room.sessionId).single { it.kind == "GM" }

        suspend fun reject(action: String, target: Map<String, String>, code: TheaterError): TheaterToolException {
            val args = buildJsonObject {
                put("action", action)
                target.forEach { (key, value) -> put(key, value) }
                if (action.startsWith("bind_")) put("workspace_path", "/media/input")
            }
            val failure = runCatching { tools.execute("theater_media", args, "普通会话") }.exceptionOrNull()
            assertThat(failure).isInstanceOf(TheaterToolException::class.java)
            return (failure as TheaterToolException).also { assertThat(it.code).isEqualTo(code) }
        }

        val seatTarget = mapOf("room_id" to room.sessionId, "participant_id" to seat.id)
        val targets = mapOf(
            "avatar" to mapOf("character_id" to card.id),
            "persona_avatar" to mapOf("persona_id" to persona.id),
            "room_avatar" to seatTarget,
        )
        for (operation in listOf("bind", "clear")) {
            reject("${operation}_avatar", mapOf("character_id" to "缺失"), TheaterError.NOT_FOUND)
            reject("${operation}_persona_avatar", mapOf("persona_id" to "缺失"), TheaterError.NOT_FOUND)
            reject("${operation}_room_avatar", seatTarget + ("room_id" to "缺失"), TheaterError.NOT_FOUND)
            val failure = reject("${operation}_room_avatar", seatTarget + ("participant_id" to host.id),
                TheaterError.INVALID_ARGUMENT)
            assertThat(failure.issues.single().path).isEqualTo("/participant_id")
            reject("${operation}_room_avatar", seatTarget + ("participant_id" to "缺失"), TheaterError.NOT_FOUND)
            reject("${operation}_avatar", emptyMap(), TheaterError.NOT_FOUND)
            reject("${operation}_persona_avatar", emptyMap(), TheaterError.NOT_FOUND)
        }

        val video = byteArrayOf(0, 0, 0, 16) + "ftypisom1234".encodeToByteArray()
        val apng = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAACGFjVEwAAAACAAAAAPONk3AAAAAaZmNUTAAAAAAAAAABAAAAAQAAAAAAAAAAAAEACgAAWn8w0AAAAAxJREFUeJxj+M/AAAADAQEAyf6S7wAAABpmY1RMAAAAAQAAAAEAAAABAAAAAAAAAAAAAQAKAADBDNoEAAAAEGZkQVQAAAACeJxjYPjPAAACAgEAGz+uYAAAAABJRU5ErkJggg==",
        )
        for (media in listOf(portraitGif(), apng, video)) {
            source.writeBytes(media)
            for ((targetType, target) in targets) {
                assertThat(reject("bind_$targetType", target, TheaterError.INVALID_ARGUMENT).message).contains("静态图片")
            }
        }
        runs.acquire(room.sessionId, "lease", "PLAYER", null)
        for (action in listOf("bind_room_avatar", "clear_room_avatar")) {
            reject(action, seatTarget, TheaterError.ROOM_PHASE_CONFLICT)
        }
        assertThat(File(assets.root, "avatars").listFiles()!!.asList()).isEmpty()
        assertThat(assets.root.listFiles()!!.filter { it.name.startsWith("theater-media-") }).isEmpty()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `房间读取媒体期间变为繁忙时拒绝绑定`() = runBlocking<Unit> {
        val room = room()
        val roomId = room.sessionId
        val seat = manager.getCast(roomId).single()
        val source = File(assets.root.canonicalFile, "头像输入").apply { writeBytes(portraitPng()) }
        val baseResolver = resolver(source)
        val tools = service(object : WorkspaceMediaResolver by baseResolver {
            override suspend fun open(resolution: MediaResolution.Available): InputStream {
                runs.acquire(roomId, "lease", "PLAYER", null)
                return baseResolver.open(resolution)
            }
        })
        val input = json("""{"action":"bind_room_avatar","room_id":"$roomId","participant_id":"${seat.id}",
            "workspace_path":"/media/input"}""")
        val failure = runCatching { tools.execute("theater_media", input, "普通会话") }.exceptionOrNull()
        assertThat((failure as TheaterToolException).code).isEqualTo(TheaterError.ROOM_PHASE_CONFLICT)
        assertThat(File(assets.root, "avatars").listFiles()!!.asList()).isEmpty()
        assertThat(manager.getCast(roomId).single().avatarPath).isNull()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun `房间席位写入失败后回收新头像且维持原引用`() = runBlocking<Unit> {
        val roomId = room().sessionId
        val seat = manager.getCast(roomId).single()
        val avatarDir = File(assets.root, "avatars")
        val previous = StoryAvatarStore(avatarDir).saveImported(portraitPng())
        db.storyRoomDao().saveParticipant(seat.copy(avatarPath = previous))
        db.withTransaction {
            db.openHelper.writableDatabase.execSQL(
                """CREATE TEMP TRIGGER reject_avatar_update BEFORE UPDATE OF avatar_path ON session_participants
                    BEGIN SELECT RAISE(ABORT, '头像写入失败'); END""",
            )
        }
        val source = File(assets.root.canonicalFile, "头像输入").apply { writeBytes(portraitPng()) }
        val args = json("""{"action":"bind_room_avatar","room_id":"$roomId","participant_id":"${seat.id}",
            "workspace_path":"/media/input"}""")
        val result = runCatching { service(resolver(source)).execute("theater_media", args, "普通会话") }
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("头像写入失败")
        assertThat(manager.getCast(roomId).single().avatarPath).isEqualTo(previous)
        assertThat(avatarDir.listFiles()!!.map(File::getCanonicalPath)).containsExactly(previous)
    }

    @Test fun `媒体工具注册声明六种头像操作及三个目标参数`() {
        val tool = theaterTools(service()).single { it.name == "theater_media" }
        val properties = json(tool.parametersSchema).getValue("properties").jsonObject
        assertThat(properties.keys).containsAtLeast(
            "character_id", "room_id", "participant_id", "persona_id", "crop", "scene_id", "binding_id", "view_label",
        )
        val actions = properties.getValue("action").jsonObject.getValue("enum").jsonArray.map { it.jsonPrimitive.content }
        assertThat(actions).containsExactly(
            "bind_avatar", "clear_avatar", "bind_room_avatar", "clear_room_avatar", "bind_persona_avatar",
            "clear_persona_avatar", "bind_portrait", "clear_portrait", "bind_room_portrait_override", "clear_room_portrait_override",
            "bind_scene_image", "bind_room_scene_image", "set_active_scene", "set_scene_cast",
        )
    }

    @Test fun `媒体虚拟路径拒绝宿主绝对路径穿越与符号链接`() = runBlocking<Unit> {
        val target = File(assets.root, "target").apply { writeText("内容") }
        val linked = Files.createSymbolicLink(File(assets.root.canonicalFile, "link").toPath(), target.toPath()).toFile()
        val service = service(resolver(linked))
        for (path in listOf("/data/local/tmp/hidden.png", "media/../hidden.png", "/media/link")) {
            val args = buildJsonObject { put("action", "probe_workspace_media"); put("workspace_path", path) }
            assertThat(runCatching { service.execute("theater_query", args, "普通会话") }.isFailure).isTrue()
        }
    }

    private fun json(value: String) = Json.parseToJsonElement(value).jsonObject

    private fun resolver(file: File?) = object : WorkspaceMediaResolver {
        override suspend fun resolve(sessionId: String, path: String): MediaResolution =
            if (file == null) MediaResolution.Unavailable(path, MediaUnavailableReason.NOT_FOUND)
            else MediaResolution.Available(MediaRef(path, "application/octet-stream", MediaKind.FILE, file.length()), MediaSource.LocalFile(file))

        override suspend fun open(resolution: MediaResolution.Available): InputStream =
            (resolution.source as MediaSource.LocalFile).file.inputStream()
    }
}
