package com.promenar.infinity.data.story.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.promenar.infinity.data.story.catalog.*
import java.nio.file.Files
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.domain.media.*
import java.io.File
import java.io.InputStream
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

    private fun service(resolver: WorkspaceMediaResolver = resolver(null)) = TheaterAgentService(
        db, catalog, manager, access, runs, StoryAvatarStore(File(assets.root, "avatars")),
        TheaterWorkspaceMedia(ApplicationProvider.getApplicationContext<Context>(), resolver, assets.root),
    )

    @Test fun `工具创建和查询新配置并以 null 清除旁白模型`() = runBlocking<Unit> {
        val theatre = service()
        suspend fun call(tool: String, body: String) = theatre.execute(tool, json(body), "普通会话")
        val id = call("theater_room", """{"action":"create","title":"测试","participants":[{"name":"向导"}],
            "rag_top_k":99,"auto_compaction_threshold":0.68,"keep_recent_messages":10,
            "character_word_target":100,"narrator_word_target":300,"narrator_model_id":" narration "}""")
            .getValue("id").jsonPrimitive.content
        suspend fun query() = call("theater_query", """{"action":"get_room","room_id":"$id"}""")
        val before = query()
        assertThat(before["rag_top_k"]).isEqualTo(JsonPrimitive(20))
        assertThat(before["auto_compaction_threshold"]).isEqualTo(JsonPrimitive(0.68))
        assertThat(before["keep_recent_messages"]).isEqualTo(JsonPrimitive(10))
        assertThat(before["character_word_target"]).isEqualTo(JsonPrimitive(100))
        assertThat(before["narrator_word_target"]).isEqualTo(JsonPrimitive(300))
        assertThat(before["narrator_model_id"]).isEqualTo(JsonPrimitive("narration"))
        call("theater_room", """{"action":"update_draft","room_id":"$id","title":"  新标题  ","narrator_model_id":null}""")
        val after = query()
        assertThat(after["title"]).isEqualTo(JsonPrimitive("新标题"))
        assertThat(after["narrator_model_id"]).isEqualTo(JsonNull)
        assertThat(after["rag_top_k"]).isEqualTo(JsonPrimitive(20))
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
                json("""{"action":"$action","room_id":"${room.sessionId}","title":"更名"}"""), "普通会话") }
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
