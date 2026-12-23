package com.promenar.infinity.ui.chat.manager.skills

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.agent.TheaterAgentService
import com.promenar.infinity.data.story.agent.TheaterWorkspaceMedia
import com.promenar.infinity.data.story.catalog.StoryAvatarStore
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.external.StoryExternalTestLibrary
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.subagent.SubagentLimits
import com.promenar.infinity.data.subagent.SubagentToolProfile
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaUnavailableReason
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.tool.ToolArgumentApprovalRules
import com.promenar.infinity.domain.tool.ToolExecutionPolicy
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.fail
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class TheaterSkillsTest : StoryTestRoom() {
    private fun skills() = theaterTools(storyAgent())

    private fun storyAgent(): TheaterAgentService {
        val access = StoryAccessPolicy(db)
        val resolver = object : WorkspaceMediaResolver {
            override suspend fun resolve(sessionId: String, path: String): MediaResolution =
                MediaResolution.Unavailable(path, MediaUnavailableReason.NOT_FOUND)
            override suspend fun open(resolution: MediaResolution.Available): InputStream = error("文件不存在")
        }
        return TheaterAgentService(db, catalog, manager, access, StoryRunStore(db, access) { 1L },
            StoryAvatarStore(File(assets.root, "avatars")),
            TheaterWorkspaceMedia(ApplicationProvider.getApplicationContext(), resolver, assets.root))
    }

    @Test fun `建房工具前置初始状态分区和开场白约束`() {
        val room = skills().single { it.name == "theater_room" }
        val props = Json.parseToJsonElement(room.parametersSchema).jsonObject.getValue("properties").jsonObject
        val initial = props.getValue("initial_state").jsonObject
        for (description in listOf(room.description, initial.getValue("description").jsonPrimitive.content)) {
            assertThat(description).contains("initial_state.player_fields")
            assertThat(description).contains("PLAYER_PRIVATE")
            assertThat(description).contains("无需建房后再迁移")
            assertThat(description).contains("initial_state.shared_fields")
            assertThat(description).contains("上限 20 项")
            assertThat(description).contains("【状态卡】")
        }
        assertThat(props.getValue("opening").jsonObject.getValue("description").jsonPrimitive.content)
            .contains("严禁手写【状态卡】")
    }

    @Test fun `状态板工具公开精确可见域契约和按动作的错误`() = runBlocking<Unit> {
        val room = skills().single { it.name == "theater_room" }
        val props = Json.parseToJsonElement(room.parametersSchema).jsonObject.getValue("properties").jsonObject
        val visibility = props.getValue("visibility").jsonObject.getValue("description").jsonPrimitive.content
        assertThat(visibility).contains("shared 仅支持 PUBLIC")
        assertThat(visibility).contains("PLAYER 仅支持 PLAYER_PRIVATE")
        assertThat(visibility).contains("角色卡不支持 PLAYER_PRIVATE")
        assertThat(visibility).contains("ACTOR_PLAYER")
        assertThat(room.description).contains("PUBLIC -> ACTOR_PLAYER")
        assertThat(room.description).contains("narration_cue")
        assertThat(room.description).contains("references/theater.md")
        assertThat(room.description).contains("不接受 perspective")
        for ((action, extra) in listOf("inspect_state_board" to "perspective", "migrate_state_fields" to "unknown")) {
            val result = room.execute(Json.parseToJsonElement(
                """{"action":"$action","room_id":"缺省房间","$extra":"敏感样本"}""",
            ).jsonObject, context(false, null))
            assertThat(result.status).isEqualTo("error")
            val diagnostic = Json.parseToJsonElement(result.content).jsonObject
            assertThat(diagnostic["code"]).isEqualTo(JsonPrimitive("UNKNOWN_ARGUMENT"))
            assertThat(diagnostic["message"]!!.jsonPrimitive.content).contains("按房间当前模式")
            assertThat(result.content).doesNotContain("敏感样本")
        }
    }

    @Test fun `完整剧场可经工具创建与查询且管理员逐次审批`() = runBlocking<Unit> {
        val definitions = skills().associateBy { it.name }
        assertThat(definitions).hasSize(7)
        suspend fun run(tool: String, body: String, approved: Boolean = false, subagent: String? = null) =
            definitions.getValue("theater_$tool").execute(Json.parseToJsonElement(body).jsonObject,
                context(approved, subagent))
        val bookId = run("lorebook", """{"action":"create","name":"设定","entries":[{"content":"公开传说"}]}""").idFromContent()
        val cardId = run("character", """{"action":"create","name":"向导","secret_notes":"藏匿物品"}""").idFromContent()
        val roomId = run("room", """{"action":"create","title":"灯塔","lorebook_ids":["$bookId"],
            "participants":[{"character_id":"$cardId"}],"inline_player":{"name":"船员","save_to_library":true},
            "opening":"灯亮了","spoiler_locked":true}""").idFromContent()
        val detail = run("query", """{"action":"get_room","room_id":"$roomId"}""").content
        assertThat(detail).contains("向导")
        assertThat(detail).contains("船员")
        assertThat(detail).doesNotContain("藏匿物品")
        assertThat(detail).doesNotContain("灯亮了")
        val admin = definitions.getValue("theater_admin").toProtocolTool()
        assertThat(admin.risk).isEqualTo(ToolRisk.AGENT_CONFIG)
        assertThat(ToolArgumentApprovalRules.requiresNonGrantableApproval("theater_admin", null)).isTrue()
        ExecutionMode.entries.forEach { mode ->
            assertThat(ToolExecutionPolicy.requiresApproval(mode, "theater_admin", admin.risk)).isTrue()
            assertThat(ToolExecutionPolicy.grantCategory(mode, "theater_admin", admin.risk)).isNull()
        }
        assertThat(SubagentLimits.toolset(listOf(admin.copy(risk = ToolRisk.SAFE_READ)), SubagentToolProfile.INHERIT)).isEmpty()
        val deletion = """{"action":"delete_room","room_id":"$roomId"}"""
        assertThat(run("admin", deletion).status).isEqualTo("error")
        assertThat(run("admin", deletion, approved = true, subagent = "子代理").status).isEqualTo("error")
        val unlock = """{"action":"update_started_room","room_id":"$roomId","spoiler_locked":false}"""
        assertThat(run("admin", unlock, approved = true).status).isEqualTo("error")
        assertThat(db.storyRoomDao().getRoom(roomId)?.spoilerLocked).isTrue()
        assertThat(run("admin", deletion, approved = true).idFromContent()).isEqualTo(roomId)
        assertThat(db.storyRoomDao().getRoom(roomId)).isNull()
    }

    @Test fun `资料库工具锚定章序并按房间视角裁剪摘要`() = runBlocking<Unit> {
        val library = StoryExternalTestLibrary(db)
        library.seed()
        library.relation(library.first, "公开角色")
        library.relation(library.future, "未来角色")
        val definitions = skills().associateBy { it.name }
        suspend fun run(tool: String, body: String, approved: Boolean = false) =
            definitions.getValue("theater_$tool").execute(Json.parseToJsonElement(body).jsonObject, context(approved, null))
        val query = definitions.getValue("theater_query")
        val props = Json.parseToJsonElement(query.parametersSchema).jsonObject.getValue("properties").jsonObject
        assertThat(props.keys).containsAtLeast("collection_id", "cutoff_doc_id", "cutoff_ordinal", "offset", "limit")
        assertThat(run("query", """{"action":"list_library_collections"}""").content).contains(library.work)
        assertThat(run("query", """{"action":"list_collection_chapters","collection_id":"${library.work}",
            "offset":1,"limit":1}""").content).contains(library.future)
        val characters = run("query", """{"action":"list_collection_characters","collection_id":"${library.work}",
            "cutoff_ordinal":1,"limit":10}""").content
        assertThat(characters).contains("公开角色")
        assertThat(characters).doesNotContain("未来角色")
        val create = """{"action":"create","title":"穿书","participants":[{"name":"向导"}],
            "external_knowledge":{"enabled":true,"graph_enabled":true,"spoiler_policy":"GM_BACKSTAGE_INERTIA",
            "collections":[{"collection_id":"${library.work}","cutoff_ordinal":1}]}}"""
        val id = run("room", create).idFromContent()
        val mounted = db.storyRoomDao().getRoom(id)!!.playerSnapshot().roomConfig.externalKnowledge
        assertThat(mounted.collections.single().cutoffDocId).isEqualTo(library.first)
        assertThat(mounted.collections.single().orderFingerprint).hasLength(64)
        assertThat(run("room", """{"action":"update_draft","room_id":"$id",
            "external_knowledge":{"graph_enabled":false}}""").idFromContent()).isEqualTo(id)
        val patch = """{"action":"update_started_room","room_id":"$id","external_knowledge":{"enabled":false}}"""
        assertThat(run("admin", patch).status).isEqualTo("error")
        assertThat(run("admin", patch, approved = true).idFromContent()).isEqualTo(id)
        assertThat(db.storyRoomDao().getRoom(id)!!.playerSnapshot().roomConfig.externalKnowledge.enabled).isFalse()

        val locked = run("room", create.replace(""""title":""", """"spoiler_locked":true,"title":""")).idFromContent()
        val lockedDetail = run("query", """{"action":"get_room","room_id":"$locked"}""").content
        assertThat(lockedDetail).contains("external_knowledge")
        for (secret in listOf("spoiler_policy", "GM_BACKSTAGE_INERTIA", "cutoff_doc_id", library.work, library.future)) {
            assertThat(lockedDetail).doesNotContain(secret)
        }
        assertThat(run("admin", patch.replace(id, locked), approved = true).content).contains("防剧透锁定")
    }

    @Test fun `资料库文件查询与主持提案开关同步声明工具契约`() = runBlocking<Unit> {
        val definitions = skills().associateBy { it.name }
        val query = definitions.getValue("theater_query")
        assertThat(query.risk).isEqualTo(ToolRisk.SAFE_READ)
        val queryProps = Json.parseToJsonElement(query.parametersSchema).jsonObject.getValue("properties").jsonObject
        assertThat(queryProps.getValue("action").jsonObject.getValue("enum").jsonArray)
            .contains(JsonPrimitive("list_library_files"))
        assertThat(queryProps.getValue("keyword").jsonObject["type"]).isEqualTo(JsonPrimitive("string"))
        assertThat(queryProps.getValue("limit").jsonObject["type"]).isEqualTo(JsonPrimitive("integer"))
        for (field in listOf("document_ids", "folder_ids", "gm_only_document_ids", "gm_only_folder_ids")) {
            assertThat(query.description).contains(field)
        }
        val result = query.execute(buildJsonObject { put("action", "capabilities") }, context(false, null))
        assertThat(result.status).isEqualTo("success")
        val tools = Json.parseToJsonElement(result.content).jsonObject.getValue("tools").jsonObject
        val queryCaps = tools.getValue("theater_query").jsonObject
        assertThat(queryCaps.getValue("actions").jsonArray).contains(JsonPrimitive("list_library_files"))
        assertThat(queryCaps.getValue("arguments_by_action").jsonObject.getValue("list_library_files").jsonArray)
            .containsExactly(JsonPrimitive("action"), JsonPrimitive("keyword"), JsonPrimitive("limit"))

        for ((tool, actions) in mapOf(
            "theater_room" to listOf("create", "update_draft"),
            "theater_admin" to listOf("update_started_room"),
        )) {
            val definition = definitions.getValue(tool)
            val props = Json.parseToJsonElement(definition.parametersSchema).jsonObject.getValue("properties").jsonObject
            assertThat(props.getValue("host_cast_proposals_enabled").jsonObject["type"]).isEqualTo(JsonPrimitive("boolean"))
            val argsByAction = tools.getValue(tool).jsonObject.getValue("arguments_by_action").jsonObject
            for (action in actions) {
                assertThat(argsByAction.getValue(action).jsonArray).contains(JsonPrimitive("host_cast_proposals_enabled"))
            }
        }
        assertThat(definitions.getValue("theater_room").description).contains("host_cast_proposals_enabled")
        val rejected = query.execute(buildJsonObject {
            put("action", "list_library_files")
            put("room_id", "无关房间")
        }, context(false, null))
        assertThat(rejected.status).isEqualTo("error")
        assertThat(Json.parseToJsonElement(rejected.content).jsonObject["code"]).isEqualTo(JsonPrimitive("UNKNOWN_ARGUMENT"))
    }

    @Test fun `资料库文件查询返回规范路径和索引状态并按名称或路径搜索`() = runBlocking<Unit> {
        val library = StoryExternalTestLibrary(db)
        library.seed()
        db.fileEntryDao().insertAllAbort(listOf(
            library.file("archive", "Archive", directory = true),
            library.file("outline-folder", "帝国暗面", directory = true, parent = "archive"),
            library.file("outline", "全书大纲及规划初稿.TXT", parent = "outline-folder")
                .copy(mimeType = "text/plain", vectorizedAt = 1, kgExtractedAt = 2),
            library.file("root-file", "Note.md"),
            library.file("parentless-file", "Standalone.md", parent = null),
            library.file("blank-parent", "BlankParent.md", parent = ""),
            library.file("recycled", "回收文档.md").copy(inRecycleBin = true),
            library.file("unsupported", "图片.png").copy(mimeType = "image/png"),
            library.file("other-workspace", "私有文档.md").copy(workspaceRootUuid = "other"),
        ))
        val query = skills().single { it.name == "theater_query" }
        suspend fun files(keyword: String? = null): Map<String, JsonObject> {
            val result = query.execute(buildJsonObject {
                put("action", "list_library_files")
                keyword?.let { put("keyword", it) }
            }, context(false, null))
            assertThat(result.status).isEqualTo("success")
            return Json.parseToJsonElement(result.content).jsonObject.getValue("items").jsonArray
                .map { it.jsonObject }.associateBy { it.getValue("id").jsonPrimitive.content }
        }
        val all = files()
        assertThat(all.keys).containsExactly(library.folder, library.first, library.future,
            "archive", "outline-folder", "outline", "root-file", "parentless-file", "blank-parent")
        assertThat(all.getValue("archive")).isEqualTo(buildJsonObject {
            put("id", "archive")
            put("name", "Archive")
            put("path", "/Archive")
            put("is_directory", true)
            put("parent_id", JsonNull)
            put("mime_type", JsonNull)
            put("vectorized", false)
            put("kg_extracted", false)
        })
        assertThat(all.getValue("outline-folder")["path"]).isEqualTo(JsonPrimitive("/Archive/帝国暗面"))
        assertThat(all.getValue("outline-folder")["parent_id"]).isEqualTo(JsonPrimitive("archive"))
        assertThat(all.getValue("outline")).isEqualTo(buildJsonObject {
            put("id", "outline")
            put("name", "全书大纲及规划初稿.TXT")
            put("path", "/Archive/帝国暗面/全书大纲及规划初稿.TXT")
            put("is_directory", false)
            put("parent_id", "outline-folder")
            put("mime_type", "text/plain")
            put("vectorized", true)
            put("kg_extracted", true)
        })
        assertThat(all.getValue("root-file")["path"]).isEqualTo(JsonPrimitive("/Note.md"))
        assertThat(all.getValue("root-file")["parent_id"]).isEqualTo(JsonNull)
        assertThat(all.getValue("parentless-file")["path"]).isEqualTo(JsonPrimitive("/Standalone.md"))
        assertThat(all.getValue("parentless-file")["parent_id"]).isEqualTo(JsonNull)
        assertThat(all.getValue("blank-parent")["parent_id"]).isEqualTo(JsonNull)
        assertThat(files("aRCHIVE/帝国暗面").keys).containsExactly("outline-folder", "outline")
        assertThat(files("初稿.txt").keys).containsExactly("outline")
        assertThat(files("library.md")).isEmpty()
        assertThat(files("不存在的资料")).isEmpty()
    }

    @Test fun `资料库文件查询限制默认和最大条数并防止父节点循环`() = runBlocking<Unit> {
        val library = StoryExternalTestLibrary(db)
        library.seed()
        db.fileEntryDao().insertAllAbort((1..205).map { library.file("bulk-$it") } + listOf(
            library.file("cycle-a", "CycleA", directory = true, parent = "cycle-b"),
            library.file("cycle-b", "CycleB", directory = true, parent = "cycle-a"),
            library.file("self-cycle", "SelfCycle", directory = true, parent = "self-cycle"),
            library.file("orphan", "Orphan.md", parent = "missing-parent"),
        ))
        val query = skills().single { it.name == "theater_query" }
        suspend fun files(keyword: String, limit: Int? = null): List<JsonObject> {
            val result = query.execute(buildJsonObject {
                put("action", "list_library_files")
                put("keyword", keyword)
                limit?.let { put("limit", it) }
            }, context(false, null))
            assertThat(result.status).isEqualTo("success")
            return Json.parseToJsonElement(result.content).jsonObject.getValue("items").jsonArray.map { it.jsonObject }
        }
        assertThat(files("bulk")).hasSize(50)
        assertThat(files("bulk", 3)).hasSize(3)
        assertThat(files("bulk", 200)).hasSize(200)
        assertThat(files("bulk", 999)).hasSize(200)
        assertThat(files("bulk", 0)).hasSize(1)
        val cycles = files("cycle").associateBy { it.getValue("id").jsonPrimitive.content }
        assertThat(cycles.keys).containsExactly("cycle-a", "cycle-b", "self-cycle")
        assertThat(cycles.getValue("cycle-a")["path"]).isEqualTo(JsonPrimitive("/CycleB/CycleA"))
        assertThat(cycles.getValue("cycle-b")["path"]).isEqualTo(JsonPrimitive("/CycleA/CycleB"))
        assertThat(cycles.getValue("self-cycle")["path"]).isEqualTo(JsonPrimitive("/SelfCycle"))
        assertThat(files("orphan").single()["path"]).isEqualTo(JsonPrimitive("/Orphan.md"))
    }

    @Test fun `筹建工具说明房内 GM 席位的原生能力`() {
        val description = skills().single { it.name == "theater_room" }.description
        for (entry in listOf(
            "kind=\"GM\"", "原生", "set_actor_presence", "propose_next_speakers",
            "state_define", "state_update", "state_get", "state_remove", "roll_dice",
            "propose_player_choices", "{label, intent}", "戏外主持人", "kind=\"CHARACTER\"",
            "host_model_id", "intent_expander_model_id", "player_intent_word_target", "player_intent_pov", "default_input_mode",
        )) {
            assertThat(description).contains(entry)
        }
    }

    @Test fun `剧场工具创建与修改初始状态并声明实际情绪枚举`() = runBlocking<Unit> {
        val definitions = skills().associateBy { it.name }
        val roomTool = definitions.getValue("theater_room")
        val roomProperties = Json.parseToJsonElement(roomTool.parametersSchema).jsonObject.getValue("properties").jsonObject
        assertThat(roomProperties.getValue("initial_state").jsonObject.getValue("properties").jsonObject.keys)
            .containsExactly("shared_title", "shared_fields", "player_title", "player_fields", "cards", "rules")
        val media = Json.parseToJsonElement(definitions.getValue("theater_media").parametersSchema).jsonObject
        val moods = media.getValue("properties").jsonObject.getValue("mood").jsonObject.getValue("enum").jsonArray
        assertThat(moods.map { it.jsonPrimitive.content }).containsExactlyElementsIn(StoryMood.entries.map { it.key }).inOrder()

        suspend fun run(body: String) = roomTool.execute(Json.parseToJsonElement(body).jsonObject, context(false, null))
        val created = run("""{"action":"create","title":"灯塔","opening":"夜幕降临",
            "participants":[{"name":"向导"},{"name":"观星者"}],
            "initial_state":{"shared_title":"灯塔","shared_fields":[{"key":"clues","label":"线索","type":"list","value":["潮汐图"]}],
            "cards":[{"actor_name":"向导","fields":[{"key":"role","label":"身份","type":"text","value":"领航"}]},
            {"participant_index":1,"fields":[{"key":"clock","label":"时钟","type":"meter","value":{"current":2,"max":6}}]}]}}""")
        val id = created.idFromContent()
        val artifacts = db.storyArtifactDao()
        val opening = db.storyRoomDao().getRoom(id)!!.activeHeadMessageId!!
        val first = artifacts.getStateVersion(id, opening)!!
        val initial = Json.decodeFromString<StoryStateBoardEnvelope>(first.snapshotJson)
        assertThat(first.source).isEqualTo("INITIAL")
        assertThat(initial.shared.board.fields.single().value).isEqualTo(JsonArray(listOf(JsonPrimitive("潮汐图"))))
        val cast = manager.getCast(id)
        val actorCards = initial.cards.filterNot { it.ownerId == com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID }
        assertThat(initial.cards.first().ownerId).isEqualTo(com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID)
        assertThat(actorCards.map { it.ownerId }).containsExactlyElementsIn(cast.map { it.id }).inOrder()
        assertThat(actorCards.map { it.board.fields.single().key }).containsExactly("role", "clock").inOrder()
        assertThat(run("""{"action":"update_draft","room_id":"$id","initial_state":{"shared_fields":[
            {"key":"coins","label":"金币","type":"number","value":2}]}}""").idFromContent()).isEqualTo(id)
        val updated = artifacts.getStateVersions(id).single()
        assertThat(updated.id).isEqualTo(first.id)
        assertThat(Json.decodeFromString<StoryStateBoardEnvelope>(updated.snapshotJson).shared.board.fields.single().key)
            .isEqualTo("coins")

        val invalid = run("""{"action":"update_draft","room_id":"$id","opening":"不应提交",
            "initial_state":{"shared_fields":[{"key":"clock","label":"时钟","type":"meter","value":{"current":7,"max":6}}]}}""")
        assertThat(invalid.status).isEqualTo("error")
        assertThat(db.storyRoomDao().getMessage(id, opening)!!.content).isEqualTo("夜幕降临")
        assertThat(artifacts.getStateVersions(id).single()).isEqualTo(updated)
        manager.setSpoilerLock(id, true)
        assertThat(run("""{"action":"update_draft","room_id":"$id","initial_state":{}}""").status).isEqualTo("error")
        manager.unlockSpoilers(id)
        manager.setSpoilerLock(id, false)
        message(id, "已开演", opening)
        assertThat(run("""{"action":"update_draft","room_id":"$id","initial_state":{}}""").status).isEqualTo("error")
        assertThat(artifacts.getStateVersions(id).single()).isEqualTo(updated)
    }

    @Test fun `初始状态一次归一化并汇总独立字段问题`() = runBlocking<Unit> {
        val tool = skills().single { it.name == "theater_room" }
        suspend fun run(body: String) = tool.execute(Json.parseToJsonElement(body).jsonObject, context(false, null))
        val result = run("""{"action":"create","title":"货仓","participants":[{"name":"船长"}],
            "initial_state":{"shared_fields":[
                {"key":"hp","label":"生命","type":"number","value":"40"},
                {"key":"clock","label":"计时","type":"meter","value":{"current":"100","max":"100"}},
                {"key":"bag","label":"物品","type":"list","value":{"item":["旧手机","泡面×2"]},"unit":""},
                {"key":"empty","label":"空袋","type":"list","value":""}]}}""")
        assertThat(result.status).isNotEqualTo("error")
        val id = result.idFromContent()
        val version = db.storyArtifactDao().getStateVersions(id).single()
        val fields = Json.decodeFromString<StoryStateBoardEnvelope>(version.snapshotJson).shared.board.fields
        assertThat(JsonArray(fields.map { it.value }).toString()).isEqualTo(
            """[40,{"current":100,"max":100},["旧手机","泡面×2"],[]]""")
        assertThat(fields[2].unit).isNull()

        val invalid = run("""{"action":"update_draft","room_id":"$id","initial_state":{"shared_fields":[
            {"key":"hp","label":"生命","type":"number","value":"40点"},
            {"key":"clock","label":"计时","type":"meter","value":"0/100"},
            {"key":"bag","label":"物品","type":"list","value":[" "]},
            {"key":"range","label":"范围","type":"meter","value":{"current":101,"max":100}},
            {"key":"hp","label":"重复","type":"number","value":40}]}}""")
        val error = Json.parseToJsonElement(invalid.content).jsonObject
        assertThat(error["code"]).isEqualTo(JsonPrimitive("INVALID_STATE_VALUE"))
        val issues = error.getValue("issues").jsonArray.map { it.jsonObject }
        assertThat(issues.map { it.getValue("path").jsonPrimitive.content }).containsExactly(
            "/initial_state/shared_fields/0/value", "/initial_state/shared_fields/1/value",
            "/initial_state/shared_fields/2/value/0", "/initial_state/shared_fields/3/value/current",
            "/initial_state/shared_fields/4/key",
        )
        assertThat(issues[1]["example"].toString()).isEqualTo("""{"current":0,"max":100}""")
        assertThat(db.storyArtifactDao().getStateVersions(id).single()).isEqualTo(version)
    }

    @Test fun `草稿初始状态按原样匹配带空格的既有席位名`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor(" 向导 "), actor("向导")))
        val tool = skills().single { it.name == "theater_room" }
        val args = Json.parseToJsonElement("""{"action":"update_draft","room_id":"${room.sessionId}","initial_state":{
            "cards":[{"actor_name":" 向导 ","fields":[{"key":"role","label":"角色","type":"text","value":"领航"}]}]}}""").jsonObject
        assertThat(tool.execute(args, context(false, null)).status).isNotEqualTo("error")
        val snapshot = db.storyArtifactDao().getStateVersions(room.sessionId).single().snapshotJson
        val cards = Json.decodeFromString<StoryStateBoardEnvelope>(snapshot).cards
            .filterNot { it.ownerId == com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID }
        assertThat(cards[0].board.fields.single().value).isEqualTo(JsonPrimitive("领航"))
        assertThat(cards[1].board.fields).isEmpty()
    }

    @Test fun `草稿设置席位在场并从初始开场快照排除缺席演员`() = runBlocking<Unit> {
        val tool = skills().single { it.name == "theater_room" }
        suspend fun run(body: String) = tool.execute(Json.parseToJsonElement(body).jsonObject, context(false, null))
        fun code(result: com.promenar.infinity.data.model.ToolResult) =
            Json.parseToJsonElement(result.content).jsonObject["code"]?.jsonPrimitive?.content
        val room = run("""{"action":"create","title":"渡口","opening":"雨停了","participants":[
            {"name":"向导"},{"name":"旅人","present":false,"absence_note":" 候船 ","save_to_library":true}
        ]}""").idFromContent()
        val (guide, traveler) = manager.getCast(room)
        assertThat(traveler.presence).isEqualTo("ABSENT")
        assertThat(traveler.snapshot().absenceNote).isEqualTo("候船")
        val opening = db.storyArtifactDao().getArtifacts(room, "PRESENCE_SNAPSHOT").single()
        assertThat(Json.decodeFromString<List<String>>(opening.payloadJson)).containsExactly(guide.id)
        val library = catalog.buildCharacterParticipantSnapshot(traveler.characterCardId!!)
        assertThat(library.present).isTrue()
        assertThat(library.absenceNote).isEmpty()
        val newActor = run("""{"action":"add_participant","room_id":"$room","participant":{
            "character_id":"${traveler.characterCardId}","present":false,"absence_note":"在船上"}}""").idFromContent()
        val actor = manager.getCast(room).single { it.id == newActor }
        assertThat(actor.presence).isEqualTo("ABSENT")
        assertThat(actor.snapshot().absenceNote).isEqualTo("在船上")

        val bad = run("""{"action":"add_participant","room_id":"$room","participant":{"name":"不应新增","absence_note":"矛盾"}}""")
        assertThat(code(bad)).isEqualTo("INVALID_ARGUMENT")
        assertThat(bad.content).contains("/participant/absence_note")
        val restore = """{"action":"set_participant_presence","room_id":"$room","participant_id":"$newActor","present":true}"""
        assertThat(run(restore).status).isNotEqualTo("error")
        val restored = manager.getCast(room).single { it.id == newActor }
        assertThat(restored.presence).isEqualTo("PRESENT")
        assertThat(restored.snapshot().absenceNote).isEmpty()
        manager.setSpoilerLock(room, true)
        assertThat(code(run(restore))).isEqualTo("ROOM_PHASE_CONFLICT")
        manager.unlockSpoilers(room)
        manager.setSpoilerLock(room, false)
        message(room, "出发", db.storyRoomDao().getRoom(room)!!.activeHeadMessageId)
        assertThat(code(run(restore))).isEqualTo("ROOM_PHASE_CONFLICT")
    }

    @Test fun `剧场诊断可自纠且内部失败与取消保持各自语义`() = runBlocking<Unit> {
        val definitions = skills().associateBy { it.name }
        suspend fun run(tool: String, body: String): JsonObject = Json.parseToJsonElement(
            definitions.getValue("theater_$tool").execute(Json.parseToJsonElement(body).jsonObject, context(false, null)).content,
        ).jsonObject
        val action = run("room", """{"action":"fake-action"}""")
        assertThat(action["code"]).isEqualTo(JsonPrimitive("INVALID_ACTION"))
        assertThat(action.getValue("actions").jsonArray).contains(JsonPrimitive("set_participant_presence"))
        assertThat(action.toString()).doesNotContain("fake-action")
        val unknown = run("query", """{"action":"list_rooms","token":"/private/example"}""")
        assertThat(unknown["code"]).isEqualTo(JsonPrimitive("UNKNOWN_ARGUMENT"))
        assertThat(unknown.getValue("allowed_arguments").jsonArray).containsExactly(JsonPrimitive("action"), JsonPrimitive("keyword"), JsonPrimitive("limit")).inOrder()
        assertThat(unknown.toString()).doesNotContain("/private/example")
        val missing = run("query", """{"action":"probe_workspace_media"}""")
        assertThat(missing["code"]).isEqualTo(JsonPrimitive("MISSING_REQUIRED_ARGUMENT"))
        assertThat(missing.getValue("issues").jsonArray.single().jsonObject["path"]).isEqualTo(JsonPrimitive("/workspace_path"))
        val lore = run("lorebook", """{"action":"create","name":"港口","entries":[
            {"id":"same"},{"id":"same","content":"潮汐","visible_roles":[2]}]}""")
        assertThat(lore.getValue("issues").jsonArray.map { it.jsonObject["path"]?.jsonPrimitive?.content }).containsExactly(
            "/entries/0/content", "/entries/1/id", "/entries/1/visible_roles/0",
        )
        val broken = mockk<TheaterAgentService>()
        val tool = theaterTools(broken).single { it.name == "theater_query" }
        val args = buildJsonObject { put("action", "list_rooms") }
        coEvery { broken.execute(any(), any(), any()) } throws java.io.IOException("/private/host-path")
        val error = tool.execute(args, context(false, null)).content
        assertThat(error).contains("INTERNAL_ERROR")
        assertThat(error).doesNotContain("/private/host-path")
        val cancellation = CancellationException("取消")
        coEvery { broken.execute(any(), any(), any()) } throws cancellation
        try {
            tool.execute(args, context(false, null))
            fail("应保留取消")
        } catch (received: CancellationException) {
            assertThat(received).isSameInstanceAs(cancellation)
        }
    }

    private fun com.promenar.infinity.data.model.ToolResult.idFromContent() =
        Json.parseToJsonElement(content).jsonObject.getValue("id").jsonPrimitive.content

    private fun context(approved: Boolean, subagent: String?) = object : SkillExecutionContext {
        override val sessionId = "普通会话"
        override val agentId = "智能体"
        override val workspacePath: String? = null
        override val workspaceRootUuid = "工作区"
        override val isApprovalBoundExecution = approved
        override val sourceSubagentId = subagent
    }
}
