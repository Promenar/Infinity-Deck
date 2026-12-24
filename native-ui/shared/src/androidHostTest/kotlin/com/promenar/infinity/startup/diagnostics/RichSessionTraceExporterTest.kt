package com.promenar.infinity.startup.diagnostics

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.MessageDocumentEnvelope
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionPayload
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StorySceneAssetDraft
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaPurpose
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
import com.promenar.infinity.data.story.catalog.withSuggestionIntent
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.catalog.StoryNarrativeStyle
import com.promenar.infinity.data.story.catalog.StoryParticipationMode
import com.promenar.infinity.data.story.catalog.StoryPlayerSnapshot
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.orchestration.StoryPlayerIntentCodec
import com.promenar.infinity.data.story.orchestration.StorySyncSegmentContext
import com.promenar.infinity.data.story.orchestration.StorySyncTurnCodec
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], manifest = Config.NONE)
class RichSessionTraceExporterTest {
    private lateinit var db: InfinityDatabase

    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), InfinityDatabase::class.java)
            .allowMainThreadQueries().build()
        db.sessionDao().insert(SessionEntity("chat", "agent", createdAt = 1, updatedAt = 2))
    }

    @After fun close() = db.close()

    @Test fun `剧场轨迹投影分支视角换景用途与灵魂字段存在性并遵守发行限制`() = runBlocking<Unit> {
        val directory = java.nio.file.Files.createTempDirectory("story-scene-trace").toFile()
        try {
            val catalog = StoryCatalogRepository(db, directory.resolve("avatars"))
            val manager = StoryRoomManager(db, catalog)
            val room = manager.createRoom(StoryRoomDraft("车站", listOf(StoryParticipantDraft(
                "向导", appearance = "fixture-avatar-detail", speechStyle = "fixture-speech-detail",
                secretNotes = "fixture-unpublished-notes",
            )), opening = "开场"))
            val id = room.sessionId
            val anchor = room.activeHeadMessageId!!
            manager.updateScenePresentation(id, StorySceneBackdropMode.TOP_AMBIENT, null, null)
            val scene = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("站台")).id)
            val other = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("其他场景")).id)
            catalog.setActiveRoomScene(id, scene.id, "default", anchor)
            db.storyRoomDao().insertMessage(MessageEntity("other-scene-branch", id, "user", "未选分支",
                parentMessageId = anchor, storyAuthorKind = "PLAYER", createdAt = 5))
            catalog.setActiveRoomScene(id, other.id, anchorMessageId = "other-scene-branch")
            db.sessionDao().insert(SessionEntity("trace-studio", "agent", "画室", createdAt = 1, updatedAt = 1))
            catalog.bindStudioSession(id, "trace-studio")
            val store = StoryRunStore(db, StoryAccessPolicy(db)) { 10L }
            val suggestion = StoryMediaSuggestionPayload("suggestion", StoryStageMediaKind.IMAGE, "新景", "fixture-only-prompt",
                purpose = StoryStageMediaPurpose.SCENE_BACKDROP, sceneName = "fixture-scene-name")
            store.upsertMediaSuggestionArtifact(id, anchor, suggestion)
            store.upsertStageMediaArtifact(id, anchor, StoryStageMediaPayload(
                "media", StoryStageMediaKind.IMAGE, StoryStageMediaStatus.QUEUED, "fixture-only-prompt",
                studioSessionId = "trace-studio",
            ).withSuggestionIntent(suggestion))

            for (format in listOf("rich-jsonl", "jsonl")) {
                val trace = records("--trace", id, "--format", format)
                val header = trace.single { it.field("event") == "trace.story_room" }
                assertThat(header.field("activeSceneBindingId")).isEqualTo(DiagnosticRedactor.correlationId(scene.id))
                assertThat(header.field("activeSceneViewId")).isEqualTo("default")
                assertThat(header.field("sceneBackdropMode")).isEqualTo("TOP_AMBIENT")
                assertThat(trace.single { it.field("event") == "trace.scene_change_event" }.field("viewId")).isEqualTo("default")
                assertThat(trace.single { it.field("event") == "trace.stage_media" }["replaceActiveScene"]).isEqualTo(JsonPrimitive(true))
                assertThat(trace.single { it.field("event") == "trace.media_suggestion" }.field("purpose")).isEqualTo("scene_backdrop")
                assertThat(trace.single { it.field("event") == "trace.actor_soul_profile" }["soulFields"].toString())
                    .isEqualTo("""["appearance","speech_style"]""")
                for (omitted in listOf("fixture-avatar-detail", "fixture-speech-detail", "fixture-unpublished-notes",
                    "fixture-only-prompt", "fixture-scene-name", DiagnosticRedactor.correlationId(other.id))) {
                    assertThat(trace.toString()).doesNotContain(omitted)
                }
                val restricted = records("--trace", id, "--format", format, allowText = false)
                assertThat(restricted.map { it.field("event") }).containsNoneOf(
                    "trace.story_room", "trace.scene_change_event", "trace.actor_soul_profile", "trace.stage_media", "trace.media_suggestion",
                )
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun `用户附件轨迹只输出文档数和仅工作区文档数`() = runBlocking {
        val files = """{"schema":"${MessageDocumentEnvelope.SCHEMA}","documents":[
            {"name":"private-filename.txt","content":"fixture-private-document-body","sizeBytes":35},
            {"name":"archive.zip","content":"","workspaceReference":{"path":"/private/workspace-file.zip"}}
        ]}"""
        db.messageDao().insert(MessageEntity("attachment-user", "chat", "user", "参考附件", files = files, createdAt = 10))

        val rows = records("--message", "chat", "attachment-user")
        val turn = rows.single { it.field("event") == "trace.turn" }

        assertThat(turn.field("documentCount")).isEqualTo("2")
        assertThat(turn.field("workspaceOnlyDocumentCount")).isEqualTo("1")
        assertThat(rows.toString()).doesNotContain("private-filename")
        assertThat(rows.toString()).doesNotContain("fixture-private-document-body")
        assertThat(rows.toString()).doesNotContain("/private/workspace-file.zip")
    }

    @Test fun `本地状态工具保留业务入参 步骤和回执并清洗凭据`() = runBlocking {
        val names = listOf("state_get", "state_define", "state_update", "state_remove", "submit_host_settlement", "theater_room")
        names.forEachIndexed { index, name ->
            val call = "state-call-$index"
            val owner = "state-owner-$index"
            val result = "state-result-$index"
            val arguments = """{"action":"inspect_state_board","value":"主角状态","api_key":"fixture-state-key"}"""
            insertAssistant(owner, call, arguments, 10L + index * 2, name = name, reasoning = "检查主角状态",
                steps = """[{"type":"toolResult","toolCallId":"$call","toolName":"$name","content":"状态校验完成"}]""")
            insertReceipt(result, owner, call, 11L + index * 2, "状态回执\nCookie: fixture-state-cookie")
            val detail = records("--call", "chat", call).single { it.field("event") == "trace.tool_call" }
            assertThat(detail.getValue("arguments").jsonObject.field("value")).isEqualTo("主角状态")
            assertThat(detail.field("result")).contains("状态回执")
            assertThat(detail.toString()).contains("状态校验完成")
            assertThat(detail.toString()).doesNotContain("fixture-state-key")
            assertThat(detail.toString()).doesNotContain("fixture-state-cookie")
            val receipt = records("--message", "chat", result).single { it.field("event") == "trace.turn" }
            assertThat(receipt.field("content")).contains("状态回执")
        }
        val timeline = records("--trace", "chat", "--format", "rich-jsonl", "--include",
            "content,reasoning,arguments,results,steps").joinToString()
        assertThat(timeline).contains("检查主角状态")
        val legacy = records("--trace", "chat", "--format", "jsonl").joinToString()
        assertThat(legacy).contains("主角状态")
        assertThat(legacy).contains("状态回执")
        assertThat(timeline + legacy).doesNotContain("fixture-state-")
        val play = records("--trace", "chat", "--format", "rich-jsonl", allowText = false).joinToString()
        assertThat(play).doesNotContain("主角状态")
        assertThat(play).doesNotContain("状态回执")
        val event = DiagnosticRedactor.projectStructuredFields("theater.message_operation", mapOf(
            "sessionId" to JsonPrimitive("room"),
            "operation" to JsonPrimitive("MOVE_STATE_TO_PLAYER"),
            "status" to JsonPrimitive("COMPLETED"),
            "content" to JsonPrimitive("主角状态密文"),
        ))
        assertThat(event["operation"]).isEqualTo(JsonPrimitive("MOVE_STATE_TO_PLAYER"))
        assertThat(event).doesNotContainKey("content")
    }

    @Test fun `分页与单条查询共享深层参数 预检步骤和真实回执`() = runBlocking {
        val arguments = """{"initial_state":{"shared_fields":[{"value":{"current":"100","item":[{"count":100}]}}]}}"""
        insertAssistant("first", "repeat", arguments, 10)
        insertAssistant("second", "repeat", """{"attempt":2}""", 30)
        insertReceipt("receipt-1", "first", "repeat", 40, "预检失败：数值类型不匹配")
        insertReceipt("receipt-2", "second", "repeat", 41, "第二次回执")
        val candidates = records("--call", "chat", "repeat")
        assertThat(candidates.filter { it.field("event") == "trace.call_candidate" }.map { it.field("attempt") })
            .containsExactly("1", "2").inOrder()
        val detail = records("--call", "chat", "repeat", "--attempt", "1")
        val tool = detail.single { it.field("event") == "trace.tool_call" }
        assertThat(tool.field("result")).isEqualTo("预检失败：数值类型不匹配")
        assertThat(tool.field("resultAssociation")).isEqualTo("matched")
        assertThat(tool.toString()).contains("预检步骤摘要")
        val deep = tool.getValue("arguments").toString()
        assertThat(deep).isEqualTo(arguments)
        assertThat(detail.joinToString()).doesNotContain("第二次回执")

        val page = records("--trace", "latest", "--limit", "4", "--format", "rich-jsonl", "--include",
            "content,reasoning,arguments,results,steps")
        assertThat(page.first().field("sessionId")).isEqualTo("chat")
        assertThat(page.first().field("formatVersion")).isEqualTo("2")
        assertThat(page.first().field("snapshotUpperMessageId")).isEqualTo("receipt-2")
        assertThat(page.single { it.field("messageId") == "first" && it.field("event") == "trace.turn" }
            .field("reasoning")).isEqualTo("持久化思考")
        assertThat(page.single { it.field("messageId") == "first" && it.field("event") == "trace.tool_call" }
            .getValue("arguments")).isEqualTo(tool.getValue("arguments"))
        assertThat(records("--message", "chat", "receipt-1").joinToString()).contains("预检失败：数值类型不匹配")
        val text = dump().lines(arrayOf("--message", "chat", "first", "--format", "text")).joinToString()
        assertThat(text).contains("预检失败：数值类型不匹配")
        assertThat(text).contains("入参")
        assertThat(text).contains("assistant")
    }

    @Test fun `不唯一的旧回执只给关联状态`() = runBlocking {
        insertAssistant("first", "one", "{}", 10)
        insertReceipt("orphan-1", null, "one", 11, "无法确认的内容甲")
        insertReceipt("orphan-2", null, "one", 12, "无法确认的内容乙")
        val detail = records("--call", "chat", "one").joinToString()
        assertThat(detail).contains("ambiguous")
        assertThat(detail).doesNotContain("无法确认的内容")
        val message = records("--message", "chat", "orphan-1").joinToString()
        assertThat(message).doesNotContain("无法确认的内容")
    }

    @Test fun `无父链接的重复 ID 和无效账本引用均不认领旧回执`() = runBlocking {
        insertAssistant("old", "repeat", "{}", 10)
        insertAssistant("new", "repeat", "{}", 20)
        insertReceipt("late", null, "repeat", 21, "晚到的旧回执")
        val retry = records("--call", "chat", "repeat", "--attempt", "2").joinToString()
        assertThat(retry).contains("ambiguous")
        assertThat(retry).doesNotContain("晚到的旧回执")

        db.messageDao().insert(MessageEntity("escaped-owner", "chat", "assistant", "",
            toolCalls = """[{"id":"\u0065ncoded","name":"write_state","arguments":"{}"}]""", createdAt = 23))
        insertAssistant("plain-owner", "encoded", "{}", 24)
        insertReceipt("escaped-receipt", null, "encoded", 25, "转义 ID 的潜在旧回执")
        val encoded = records("--call", "chat", "encoded", "--attempt", "2").joinToString()
        assertThat(encoded).contains("ambiguous")
        assertThat(encoded).doesNotContain("转义 ID 的潜在旧回执")

        insertReceipt("early", null, "ordered", 30, "同毫秒但更早的回执")
        insertAssistant("owner", "ordered", "{}", 30, resultMessageId = "early")
        insertReceipt("fallback", "owner", "ordered", 31, "不可认领的备选回执")
        val explicit = records("--call", "chat", "ordered").joinToString()
        assertThat(explicit).contains("invalid_reference")
        assertThat(explicit).doesNotContain("同毫秒但更早的回执")
        assertThat(explicit).doesNotContain("不可认领的备选回执")

        db.messageDao().insert(MessageEntity("empty-id", "chat", "assistant", "",
            toolCalls = """[{"id":""}]""", createdAt = 32))
        insertAssistant("unverified-owner", "maybe", "{}", 33)
        insertReceipt("unverified-result", null, "maybe", 34, "不能确认的回执")
        val unverified = records("--message", "chat", "unverified-owner").joinToString()
        assertThat(unverified).contains("ambiguous")
        assertThat(unverified).doesNotContain("不能确认的回执")
    }

    @Test fun `所有步骤中的捕获标记限制整个工具且旧 function 回执省略`() = runBlocking {
        val steps = diagnosticJson.encodeToString(listOf(
            mapOf("type" to "tool_call", "toolCallId" to "capture", "toolArgs" to "{}"),
            mapOf("type" to "tool_error", "toolCallId" to "capture", "toolArgs" to """{"capture_secret":{"slot":"TEST"}}""",
                "content" to "后续保密步骤"),
        ))
        insertAssistant("owner", "capture", """{"value":"调用保密入参"}""", 10, steps = steps)
        insertReceipt("captured", "owner", "capture", 11, "调用保密回执")
        db.messageDao().insert(MessageEntity("historical", "chat", "function", "旧保密回执",
            name = "show_secret", reasoning = "旧保密思考", createdAt = 12))
        db.messageDao().insert(MessageEntity("legacy-function", "chat", "function", "无名称标记的旧回执",
            name = "write_state", toolCallId = "capture", parentMessageId = "owner", createdAt = 13))
        val result = records("--message", "chat", "owner").joinToString() +
            records("--message", "chat", "historical").joinToString() +
            records("--message", "chat", "legacy-function").joinToString()
        assertThat(result).contains("[omitted:secret_tool]")
        assertThat(result).contains("[omitted:unverified_receipt]")
        listOf("后续保密步骤", "调用保密入参", "调用保密回执", "旧保密回执", "旧保密思考", "无名称标记的旧回执").forEach {
            assertThat(result).doesNotContain(it)
        }
    }

    @Test fun `保密来源整段省略且普通持久化文本清洗凭据`() = runBlocking {
        insertAssistant("first", "secure", """{"value":"无格式的保密入参"}""", 10, name = "request_secret")
        insertAssistant("second", "show", """{"value":"无格式的保密输出"}""", 20, name = "show_secret")
        insertReceipt("receipt-1", "first", "secure", 11, "无格式的保密回执")
        insertReceipt("receipt-2", "second", "show", 21, "无格式的保密回执")
        val plain = "正常正文\nAPI Key: fake-api-value\nAuthorization: Bearer fake-bearer-value\nCookie: fake-cookie-value"
        insertAssistant("third", "normal", "{}", 30, reasoning = plain)
        insertReceipt("receipt-3", "third", "normal", 31, plain)
        val output = records("--trace", "chat", "--format", "rich-jsonl", "--include",
            "content,reasoning,arguments,results,steps").joinToString()
        assertThat(output).contains("[omitted:secret_tool]")
        assertThat(output).contains("正常正文")
        listOf("无格式的保密", "fake-api-value", "fake-bearer-value", "fake-cookie-value").forEach {
            assertThat(output).doesNotContain(it)
        }
    }

    @Test fun `本地轨迹展示锁定房间及关联会话内容而 Play 省略正文`() = runBlocking {
        val room = SessionEntity("room", THEATER_SENTINEL_AGENT_ID, title = "剧透标题", createdAt = 1, updatedAt = 3,
            sessionMode = THEATER_SESSION_MODE)
        db.storyRoomDao().createRoom(room, StoryRoomEntity("room", playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "ROUND_ROBIN", spoilerLocked = true, createdAt = 1, updatedAt = 2))
        insertAssistant("backstage", "actor", """{"value":"幕后安排"}""", 10, session = "room")
        insertReceipt("backstage-receipt", "backstage", "actor", 11, "幕后回执", session = "room")
        val storedRoom = db.storyRoomDao().getRoom("room")!!
        db.storyRoomDao().updateRoom(storedRoom.copy(activeHeadMessageId = "backstage-receipt"))
        val rooms = records("--sessions")
        assertThat(rooms.first().field("sessionId")).isEqualTo(room.id)
        assertThat(rooms.first().field("sessionMode")).isEqualTo("theater")
        assertThat(rooms.first().field("title")).isEqualTo(room.title)
        assertThat(records("--sessions", allowText = false).first().field("title"))
            .isEqualTo("[omitted:distribution_policy]")
        val targets = listOf(
            arrayOf("--message", "room", "backstage"),
            arrayOf("--call", "room", "actor"),
            arrayOf("--trace", "room", "--format", "rich-jsonl", "--include", "content,reasoning,arguments,results"),
        )
        for (target in targets) {
            val local = records(*target).joinToString()
            assertThat(local).contains("剧透标题")
            assertThat(local).contains("幕后安排")
            assertThat(local).contains("幕后回执")
            val play = records(*target, allowText = false).joinToString()
            listOf("剧透标题", "幕后安排", "幕后回执", "持久化思考", "回复正文").forEach {
                assertThat(play).doesNotContain(it)
            }
        }

        val step = diagnosticJson.encodeToString(listOf(mapOf(
            "type" to "tool_call", "toolCallId" to "observe", "toolName" to "theater_query",
            "toolArgs" to """{"room_id":"room","action":"get_room"}""",
        )))
        insertAssistant("linked-room", "observe", """{"room_id":"room","action":"get_room"}""", 15,
            name = "theater_query", steps = step)
        insertReceipt("linked-receipt", "linked-room", "observe", 16, "目标房间回执")
        val linked = records("--message", "chat", "linked-room").joinToString()
        assertThat(linked).contains("持久化思考")
        assertThat(linked).contains("目标房间回执")

        db.sessionDao().insert(SessionEntity("child", "agent", title = "关联会话标题", parentSessionId = room.id,
            createdAt = 1, updatedAt = 2))
        val childMessage = MessageEntity("child-message", "child", "user", "关联会话正文", createdAt = 10)
        db.messageDao().insert(childMessage)
        val child = records("--message", "child", childMessage.id).joinToString()
        assertThat(child).contains("关联会话标题")
        assertThat(child).contains(childMessage.content)

        insertAssistant("open", "actor", """{"current":"100","note":"只可保留参数摘要"}""", 10)
        insertReceipt("open-receipt", "open", "actor", 11, "正文回执")
        val play = records("--message", "chat", "open", allowText = false).joinToString()
        assertThat(play).contains("[omitted:distribution_policy]")
        listOf("回复正文", "持久化思考", "正文回执", "预检步骤摘要", "只可保留参数摘要").forEach {
            assertThat(play).doesNotContain(it)
        }
    }

    @Test fun `锁定房间的私聊保密工具及捕获回执仍强制省略`() = runBlocking {
        val session = SessionEntity("room", THEATER_SENTINEL_AGENT_ID, sessionMode = THEATER_SESSION_MODE,
            createdAt = 1, updatedAt = 2)
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", spoilerLocked = true, createdAt = 1, updatedAt = 2)
        db.storyRoomDao().createRoom(session, room)
        val secretCall = ToolCall("secret", "show_secret", """{"value":"保密样本工具入参"}""")
        val captureCall = ToolCall("capture", "state_update", """{"capture_secret":{"value":"保密样本捕获入参"}}""")
        val assistant = MessageEntity("owner", session.id, "assistant", "保密样本助手正文", storyAuthorKind = "GM",
            reasoning = "保密样本助手思考", isError = 1,
            visibleToJson = """["PLAYER"]""", toolCalls = diagnosticJson.encodeToString(listOf(secretCall)), createdAt = 10)
        val receipt = MessageEntity("secret_result_theater", session.id, "tool", "保密样本工具回执",
            reasoning = "保密样本回执思考", toolCallId = "secret", visibleToJson = """["PLAYER"]""",
            parentMessageId = assistant.id, isError = 1, createdAt = 11)
        val captureOwner = assistant.copy(id = "capture-owner", parentMessageId = receipt.id, createdAt = 12,
            toolCalls = diagnosticJson.encodeToString(listOf(captureCall)))
        val captured = receipt.copy(id = "captured", toolCallId = "capture", parentMessageId = captureOwner.id,
            content = "保密样本捕获回执", reasoning = null, createdAt = 13)
        val echoOwner = assistant.copy(id = "echo-owner", parentMessageId = captured.id, createdAt = 14,
            toolCalls = diagnosticJson.encodeToString(listOf(ToolCall("echo", "state_get", """{"value":"保密样本回执参数"}"""))))
        val echoReceipt = receipt.copy(id = "secret_result_echo", toolCallId = "echo", parentMessageId = echoOwner.id,
            createdAt = 15)
        for (row in listOf(assistant, receipt, captureOwner, captured, echoOwner, echoReceipt)) db.messageDao().insert(row)
        db.toolExecutionLedgerDao().insert(ToolExecutionLedgerEntity(
            session.id, captureOwner.id, "capture", "state_update", "state_update", "", "",
            false, ToolLedgerStatus.FAILED, error = "保密样本账本错误", createdAt = 12, updatedAt = 13,
        ))
        db.toolExecutionLedgerDao().insert(ToolExecutionLedgerEntity(
            session.id, echoOwner.id, "echo", "state_get", "state_get", "", "",
            false, ToolLedgerStatus.FAILED, error = "保密样本回执账本", createdAt = 14, updatedAt = 15,
        ))
        db.storyRoomDao().updateRoom(room.copy(activeHeadMessageId = echoReceipt.id))
        val targets = listOf(
            arrayOf("--trace", session.id, "--format", "rich-jsonl"),
            arrayOf("--trace", session.id, "--format", "jsonl"),
            arrayOf("--call", session.id, "secret"),
            arrayOf("--call", session.id, "capture"),
            arrayOf("--message", session.id, assistant.id),
            arrayOf("--message", session.id, captureOwner.id),
            arrayOf("--message", session.id, echoOwner.id),
            arrayOf("--message", session.id, receipt.id),
            arrayOf("--message", session.id, captured.id),
        )
        for (target in targets) {
            val output = records(*target).joinToString()
            assertThat(output).contains("[omitted:secret_tool]")
            assertThat(output).doesNotContain("保密样本")
        }
    }

    @Test fun `旧回执若被空正文保密调用认领则省略其内容`() = runBlocking {
        val session = SessionEntity("room", THEATER_SENTINEL_AGENT_ID, sessionMode = THEATER_SESSION_MODE,
            createdAt = 1, updatedAt = 2)
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 2)
        db.storyRoomDao().createRoom(session, room)
        insertAssistant("board", "shared-call", "{}", 10, "state_get", session = session.id, resultMessageId = "receipt")
        db.messageDao().insert(MessageEntity("silent", session.id, "assistant", "",
            parentMessageId = "board", createdAt = 11))
        db.toolExecutionLedgerDao().insert(ToolExecutionLedgerEntity(
            session.id, "silent", "shared-call", "show_secret", "show_secret", "", "", false,
            ToolLedgerStatus.FAILED, resultMessageId = "receipt", createdAt = 11, updatedAt = 12,
        ))
        insertReceipt("receipt", "board", "shared-call", 12, "无凭据格式的保密回执样本", session = session.id)
        db.storyRoomDao().updateRoom(room.copy(activeHeadMessageId = "receipt"))

        val call = records("--call", session.id, "shared-call").single { it.field("event") == "trace.tool_call" }
        assertThat(call.field("resultAssociation")).isEqualTo("ambiguous")
        val query = records("--message", session.id, "receipt")
        val legacy = records("--trace", session.id, "--format", "jsonl")
        assertThat((query + legacy).toString()).doesNotContain("无凭据格式的保密回执样本")
    }

    @Test fun `旧版剧场 JSONL 超出单次输出预算时保留续页游标`() = runBlocking {
        val session = SessionEntity("room", THEATER_SENTINEL_AGENT_ID, sessionMode = THEATER_SESSION_MODE,
            createdAt = 1, updatedAt = 2)
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 2)
        db.storyRoomDao().createRoom(session, room)
        val arguments = (1..12).joinToString(",", "{", "}") { """"field$it":"${"测试".repeat(240)}"""" }
        var parent: String? = null
        repeat(100) { index ->
            val id = "board-$index"
            val calls = listOf(ToolCall("call-$index", "state_get", arguments))
            db.messageDao().insert(MessageEntity(id, session.id, "assistant", "状态查询",
                parentMessageId = parent, toolCalls = diagnosticJson.encodeToString(calls), createdAt = index.toLong()))
            parent = id
        }
        db.storyRoomDao().updateRoom(room.copy(activeHeadMessageId = parent))
        val lines = dump().lines(arrayOf("--trace", session.id, "--format", "jsonl"))
        assertThat(lines.sumOf { it.toByteArray().size + 1 }).isAtMost(512 * 1024)
        val rows = lines.map { diagnosticJson.parseToJsonElement(it).jsonObject }
        val initialTurns = rows.filter { it.field("event") == "trace.turn" }
        assertThat(initialTurns.last().field("messageId")).isEqualTo("board-99")
        assertThat(rows.last().field("truncatedReason")).isEqualTo("page_output_limit")
        val cursor = checkNotNull(rows.last().field("nextBeforeMessageId"))
        assertThat(cursor).isEqualTo(initialTurns.first().field("messageId"))
        val index = cursor.substringAfter("board-").toInt()
        val page = records("--trace", session.id, "--format", "jsonl", "--limit", "2", "--before", cursor)
        assertThat(page.filter { it.field("event") == "trace.turn" }.map { it.field("messageId") })
            .containsExactly("board-${index - 2}", "board-${index - 1}").inOrder()
        assertThat(page.last().field("nextBeforeMessageId")).isEqualTo("board-${index - 2}")
    }

    @Test fun `剧场诊断导出活跃分支上的私聊和脱敏思考`() = runBlocking {
        val session = SessionEntity("story", THEATER_SENTINEL_AGENT_ID, title = "剧场房间", createdAt = 1,
            updatedAt = 2, sessionMode = THEATER_SESSION_MODE)
        val rooms = db.storyRoomDao()
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 2)
        rooms.createRoom(session, room)
        for (row in listOf(
            MessageEntity("root", session.id, "user", "故事开场", createdAt = 1),
            MessageEntity("hidden-id", session.id, "user", "私聊内容", parentMessageId = "root",
                visibleToJson = """["仅用于受众的键"]""", storyAuthorKind = "PLAYER",
                reasoning = "角色思考\nAPI Key: fixture-private-key", createdAt = 2),
            MessageEntity("public-id", session.id, "assistant", "公开外在现象", parentMessageId = "hidden-id",
                reasoning = "历史主持人设定", storyAuthorKind = "NARRATOR", createdAt = 3),
            MessageEntity("silent-host", session.id, "assistant", "", parentMessageId = "public-id",
                reasoning = "静默主持草稿", storyAuthorKind = "GM", createdAt = 4),
            MessageEntity("other-branch", session.id, "user", "未选分支正文", parentMessageId = "root", createdAt = 4),
        )) db.messageDao().insert(row)
        rooms.updateRoom(room.copy(activeHeadMessageId = "silent-host"))

        val timeline = records("--trace", session.id, "--format", "rich-jsonl", "--include", "content,reasoning")
        assertThat(timeline.filter { it.field("event") == "trace.turn" }.map { it.field("content") })
            .containsExactly("故事开场", "私聊内容", "公开外在现象").inOrder()
        val privateRow = timeline.single { it.field("messageId") == "hidden-id" }
        assertThat(privateRow.field("storyAuthorKind")).isEqualTo("PLAYER")
        assertThat(privateRow["isPrivate"]).isEqualTo(JsonPrimitive(true))
        assertThat(privateRow.field("reasoning")).contains("角色思考")
        val publicRow = timeline.single { it.field("messageId") == "public-id" }
        assertThat(publicRow.field("storyAuthorKind")).isEqualTo("NARRATOR")
        assertThat(publicRow.field("reasoning")).isEqualTo("历史主持人设定")
        assertThat(publicRow).doesNotContainKey("isPrivate")
        for (excluded in listOf("未选分支正文", "other-branch", "静默主持草稿", "fixture-private-key", "仅用于受众的键")) {
            assertThat(timeline.toString()).doesNotContain(excluded)
        }
        val legacy = records("--trace", session.id, "--format", "jsonl")
        assertThat(legacy.filter { it.field("event") == "trace.turn" }.map { it.field("messageId") }).containsExactly(
            DiagnosticRedactor.correlationId("root"), DiagnosticRedactor.correlationId("hidden-id"),
            DiagnosticRedactor.correlationId("public-id"),
        )
        assertThat(legacy.single { it.field("messageId") == "hidden-id" }["isPrivate"]).isEqualTo(JsonPrimitive(true))
        assertThat(records("--message", session.id, "hidden-id").single { it.field("event") == "trace.turn" })
            .isEqualTo(privateRow)
        val text = dump().lines(arrayOf("--message", session.id, "hidden-id", "--format", "text")).joinToString()
        assertThat(text).contains("PLAYER · 私聊")
        val missing = records("--message", session.id, "missing")
        for (excluded in listOf("other-branch", "silent-host")) {
            assertThat(records("--message", session.id, excluded)).isEqualTo(missing)
        }
        val play = records("--trace", session.id, "--format", "rich-jsonl", "--include", "content,reasoning",
            allowText = false)
        assertThat(play.single { it.field("messageId") == "public-id" }.field("content"))
            .isEqualTo("[omitted:distribution_policy]")
        assertThat(play.toString()).doesNotContain("hidden-id")
        assertThat(play.toString()).doesNotContain("历史主持人设定")
    }

    @Test fun `原始指令只在本地授权轨迹呈现并清洗凭据和保密来源`() = runBlocking<Unit> {
        val session = SessionEntity("intent-room", THEATER_SENTINEL_AGENT_ID, title = "轨迹",
            sessionMode = THEATER_SESSION_MODE, createdAt = 1, updatedAt = 2)
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 2)
        val rooms = db.storyRoomDao()
        rooms.createRoom(session, room)
        rooms.insertMessage(MessageEntity("single", session.id, "user", "主角查看门口", createdAt = 2,
            storyAuthorKind = "PLAYER", turnContext = StoryPlayerIntentCodec.encode("查看门口 token=fixture-intent-token", "探查")))
        rooms.insertMessage(MessageEntity("segment", session.id, "user", "主角与甲低语", createdAt = 3,
            parentMessageId = "single", storyAuthorKind = "PLAYER", visibleToJson = """["GM","PLAYER"]""",
            turnContext = StorySyncTurnCodec.encode(StorySyncSegmentContext("group", 0, 1, sourceIntent = "低声询问"))))
        rooms.insertMessage(MessageEntity("secret-intent", session.id, "user", "保密关联", createdAt = 4,
            parentMessageId = "segment", storyAuthorKind = "PLAYER",
            executionSteps = """[{"type":"secret_input","content":"合成保密步骤"}]""",
            turnContext = StoryPlayerIntentCodec.encode("不得投影的保密来源")))
        rooms.updateRoom(room.copy(activeHeadMessageId = "secret-intent"))
        for (format in listOf("rich-jsonl", "jsonl")) {
            val local = records("--trace", session.id, "--format", format)
            val turns = local.filter { it.field("event") == "trace.turn" }
            assertThat(turns[0].field("sourceIntent")).isEqualTo("查看门口 token=[omitted]")
            assertThat(turns[1].field("sourceIntent")).isEqualTo("低声询问")
            assertThat(turns[2]).doesNotContainKey("sourceIntent")
            assertThat(local.toString()).doesNotContain("fixture-intent-token")
            assertThat(local.toString()).doesNotContain("不得投影的保密来源")
            val restricted = records("--trace", session.id, "--format", format, allowText = false)
            assertThat(restricted.none { "sourceIntent" in it }).isTrue()
            assertThat(restricted.toString()).doesNotContain("低声询问")
        }
        val strict = SessionTraceExporter(db.sessionDao(), db.messageDao(), db.toolExecutionLedgerDao(),
            mode = DiagnosticTraceMode.STRICT_SHAREABLE)
        assertThat(strict.export(session.id).toString()).doesNotContain("sourceIntent")
        val text = dump().lines(arrayOf("--message", session.id, "segment", "--format", "text")).joinToString()
        assertThat(text).contains("原始指令  低声询问")
    }

    @Test fun `扩写阶段请求计数和顺延类型按诊断白名单投影`() {
        val expansion = DiagnosticRedactor.projectStructuredFields("theater.host_outcome", mapOf(
            "stage" to JsonPrimitive("PLAYER_INTENT_EXPANSION"), "requests" to JsonPrimitive(2),
            "outcome" to JsonPrimitive("FAILED"), "reasonCode" to JsonPrimitive("EMPTY_OUTPUT"),
            "sourceIntent" to JsonPrimitive("不进入结构化事件"),
        ))
        assertThat(expansion.field("stage")).isEqualTo("PLAYER_INTENT_EXPANSION")
        assertThat(expansion.field("requests")).isEqualTo("2")
        assertThat(expansion).doesNotContainKey("sourceIntent")
        val continuation = DiagnosticRedactor.projectStructuredFields("theater.message_operation", mapOf(
            "operation" to JsonPrimitive("CONTINUE_STORY"), "status" to JsonPrimitive("COMPLETED"),
        ))
        assertThat(continuation.field("operation")).isEqualTo("CONTINUE_STORY")
    }

    @Test fun `剧场消息事件只保留会话哈希、固定枚举和头修订`() {
        val event = "theater.message_operation"
        val fields = mapOf(
            "sessionId" to JsonPrimitive("story-session"), "operation" to JsonPrimitive("COMPACT_CONTEXT"),
            "status" to JsonPrimitive("INSUFFICIENT_MESSAGES"), "headRevision" to JsonPrimitive(7L),
            "content" to JsonPrimitive("私聊内容"), "messageId" to JsonPrimitive("隐藏子树标识"),
        )
        val projected = DiagnosticRedactor.projectStructuredFields(event, fields)
        assertThat(projected.keys).containsExactly("sessionId", "operation", "status", "headRevision")
        assertThat(projected.field("sessionId")).isEqualTo(DiagnosticRedactor.correlationId("story-session"))
        assertThat(projected.field("headRevision")).isEqualTo("7")
        assertThat(DiagnosticRedactor.projectStructuredFields(event, fields + ("status" to JsonPrimitive("任意正文"))).keys)
            .doesNotContain("status")
    }

    @Test fun `手动字段管理事件仅导出操作状态和头修订`() {
        val event = "theater.message_operation"
        for (operation in listOf("ADD_STATE_FIELD", "UPDATE_STATE_FIELD", "DELETE_STATE_FIELD", "REORDER_STATE_FIELD")) {
            val fields = mapOf(
                "sessionId" to JsonPrimitive("story-session"), "operation" to JsonPrimitive(operation),
                "status" to JsonPrimitive("REJECTED"), "headRevision" to JsonPrimitive(4),
                "fieldId" to JsonPrimitive("隐藏标识"), "sourceTarget" to JsonPrimitive("隐藏卡片"),
                "label" to JsonPrimitive("秘密字段"), "value" to JsonPrimitive("秘密值"),
                "content" to JsonPrimitive("隐藏正文"), "error" to JsonPrimitive("隐藏错误"),
            )
            val projected = DiagnosticRedactor.projectStructuredFields(event, fields)
            assertThat(projected.keys).containsExactly("sessionId", "operation", "status", "headRevision")
            assertThat(projected.field("operation")).isEqualTo(operation)
            assertThat(projected.field("status")).isEqualTo("REJECTED")
        }
    }

    @Test fun `同步分轨正文在 ADB 时间线及单条查询可读`() = runBlocking {
        val session = SessionEntity("story", THEATER_SENTINEL_AGENT_ID, createdAt = 1,
            updatedAt = 2, sessionMode = THEATER_SESSION_MODE)
        val rooms = db.storyRoomDao()
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 2)
        rooms.createRoom(session, room)
        val ordinary = MessageEntity("root", session.id, "user", "原有公开消息", storyAuthorKind = "PLAYER", createdAt = 1)
        val public = ordinary.copy(id = "sync-public", content = "同步公开分轨样本", parentMessageId = ordinary.id,
            turnContext = StorySyncTurnCodec.encode(StorySyncSegmentContext("sync-group", 0, 2)), createdAt = 2)
        val private = public.copy(id = "sync-private", content = "同步私聊分轨样本", parentMessageId = public.id,
            visibleToJson = """["PLAYER","GM"]""",
            turnContext = StorySyncTurnCodec.encode(StorySyncSegmentContext("sync-group", 1, 2)), createdAt = 3)
        val reply = ordinary.copy(id = "sync-reply", role = "assistant", storyAuthorKind = "NARRATOR",
            content = "公开回复复述：${public.content}", parentMessageId = private.id,
            turnContext = StorySyncTurnCodec.encodeReply(public.id), createdAt = 4)
        for (row in listOf(ordinary, public, private, reply)) db.messageDao().insert(row)
        rooms.updateRoom(room.copy(activeHeadMessageId = reply.id))

        val timeline = records("--trace", session.id, "--format", "rich-jsonl")
        for (row in listOf(ordinary, public, private, reply)) {
            val turn = timeline.single { it.field("messageId") == row.id }
            assertThat(turn.field("content")).isEqualTo(row.content)
            assertThat(records("--message", session.id, row.id).single { it.field("event") == "trace.turn" })
                .isEqualTo(turn)
        }
        assertThat(timeline.single { it.field("messageId") == private.id }["isPrivate"]).isEqualTo(JsonPrimitive(true))
    }

    @Test fun `ADB 剧场轨迹首页导出各阶段事件且二次过滤落盘字段`() = runBlocking {
        val session = SessionEntity("story", THEATER_SENTINEL_AGENT_ID, createdAt = 1,
            updatedAt = 2, sessionMode = THEATER_SESSION_MODE)
        val rooms = db.storyRoomDao()
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 2)
        rooms.createRoom(session, room)
        db.messageDao().insert(MessageEntity("root", session.id, "user", "公开文本", storyAuthorKind = "PLAYER", createdAt = 1))
        rooms.updateRoom(room.copy(activeHeadMessageId = "root"))
        val event = UnifiedDiagnosticRecord(timestampMs = 4, event = "theater.host_outcome", fields = JsonObject(mapOf(
            "sessionId" to JsonPrimitive(session.id), "stage" to JsonPrimitive("HOST_PLANNING"),
            "requests" to JsonPrimitive(6), "repairs" to JsonPrimitive(0),
            "outcome" to JsonPrimitive("FALLBACK_NARRATOR"), "reasonCode" to JsonPrimitive("ROUND_LIMIT"),
            "arguments" to JsonPrimitive("工具参数私密值"), "exception" to JsonPrimitive("未脱敏异常内容"),
        )))
        val stages = listOf("HOST_PLANNING", "HOST_SETTLEMENT", "CHARACTER", "NARRATOR", "PRIVATE_HOST", "COMPACTION")
        val stageEvents = stages.map { stage ->
            event.copy(fields = JsonObject(event.fields + ("stage" to JsonPrimitive(stage))))
        }
        val round = event.copy(event = "theater.host_round", fields = JsonObject(event.fields + mapOf(
            "stage" to JsonPrimitive("CHARACTER"), "round" to JsonPrimitive(7),
            "elapsedMs" to JsonPrimitive(11), "toolCallCount" to JsonPrimitive(0),
            "completed" to JsonPrimitive(true), "textOnly" to JsonPrimitive(true),
        )))
        val tool = event.copy(event = "theater.host_tool_result", fields = JsonObject(event.fields + mapOf(
            "stage" to JsonPrimitive("PRIVATE_HOST"), "round" to JsonPrimitive(1),
            "toolName" to JsonPrimitive("get_actor_presence"), "outcome" to JsonPrimitive("ACCEPTED"),
            "reasonCode" to JsonPrimitive("OK"), "receipt" to JsonPrimitive("私密回执样本"),
            "audience" to JsonPrimitive("私密受众样本"), "participantId" to JsonPrimitive("私密席位样本"),
            "thinking" to JsonPrimitive("私密思考样本"), "stateValue" to JsonPrimitive("私密状态值样本"),
        )))
        val otherSession = event.copy(fields = JsonObject(event.fields + ("sessionId" to JsonPrimitive("chat"))))
        val genericTool = UnifiedDiagnosticRecord(timestampMs = 5, event = "tool.end", fields = JsonObject(mapOf(
            "sessionId" to JsonPrimitive(session.id), "toolName" to JsonPrimitive("roll_dice"),
            "callId" to JsonPrimitive("provider-call-private"),
        )))
        val sync = event.copy(event = "theater.sync_turn", fields = JsonObject(event.fields + mapOf(
            "operation" to JsonPrimitive("EDIT_REGENERATE_SYNC_TURN"), "outcome" to JsonPrimitive("COMPLETED"),
            "segmentCount" to JsonPrimitive(2), "publicCount" to JsonPrimitive(1),
            "privateCount" to JsonPrimitive(1), "narratorCount" to JsonPrimitive(0),
            "hasWorldSettlement" to JsonPrimitive(false), "content" to JsonPrimitive("同步玩家正文样本"),
            "audienceNames" to JsonPrimitive("同步隐藏角色样本"),
        )))
        val manual = event.copy(event = "theater.message_operation", fields = JsonObject(event.fields + mapOf(
            "operation" to JsonPrimitive("UPDATE_STATE_FIELD"), "status" to JsonPrimitive("COMPLETED"),
            "headRevision" to JsonPrimitive(7), "value" to JsonPrimitive("手改字段值样本"),
            "label" to JsonPrimitive("手改字段标签样本"),
        )))
        val branchSwitch = manual.copy(fields = JsonObject(manual.fields + mapOf(
            "operation" to JsonPrimitive("SWITCH_BRANCH"), "status" to JsonPrimitive("BUSY"),
            "targetMessageId" to JsonPrimitive("切换隐藏节点样本"), "visibleToJson" to JsonPrimitive("切换受众样本"),
            "content" to JsonPrimitive("切换正文样本"), "hiddenCount" to JsonPrimitive(943),
        )))
        val projected = DiagnosticRedactor.projectStructuredFields(branchSwitch.event, branchSwitch.fields)
        assertThat(projected.keys).containsExactly("sessionId", "operation", "status")
        assertThat(projected.field("operation")).isEqualTo("SWITCH_BRANCH")
        val retry = event.copy(event = "theater.host_retry", fields = JsonObject(event.fields + mapOf(
            "stage" to JsonPrimitive("PRIVATE_HOST"), "attempt" to JsonPrimitive(1),
            "failureCode" to JsonPrimitive("NETWORK"), "delayMs" to JsonPrimitive(1_000),
            "speakerName" to JsonPrimitive("重试私聊席位样本"),
        )))
        val dump = dump(diagnostics = {
            stageEvents + listOf(round, tool, otherSession, genericTool, sync, manual, branchSwitch, retry)
        })
        val legacy = dump.lines(arrayOf("--trace", session.id))
        val legacyPaged = dump.lines(arrayOf("--trace", session.id, "--limit", "1"))
        val rich = dump.lines(arrayOf("--trace", session.id, "--format", "rich-jsonl", "--limit", "1"))
        for (lines in listOf(legacy, legacyPaged, rich)) {
            assertThat(lines.count { "\"event\":\"theater.host_outcome\"" in it }).isEqualTo(stages.size)
            for (stage in stages) assertThat(lines.toString()).contains(stage)
            assertThat(lines.toString()).contains("ROUND_LIMIT")
            assertThat(lines.toString()).contains("get_actor_presence")
            assertThat(lines.toString()).contains("\"textOnly\":true")
            assertThat(lines.toString()).doesNotContain("私密回执样本")
            assertThat(lines.toString()).doesNotContain("私密受众样本")
            assertThat(lines.toString()).doesNotContain("私密席位样本")
            assertThat(lines.toString()).doesNotContain("私密思考样本")
            assertThat(lines.toString()).doesNotContain("私密状态值样本")
            assertThat(lines.toString()).doesNotContain("工具参数私密值")
            assertThat(lines.toString()).doesNotContain("未脱敏异常内容")
            assertThat(lines.toString()).doesNotContain("provider-call-private")
            val retryLine = lines.single { "\"event\":\"theater.host_retry\"" in it }
            assertThat(retryLine).contains("\"failureCode\":\"NETWORK\"")
            assertThat(retryLine).contains("\"delayMs\":1000")
            assertThat(retryLine).doesNotContain("重试私聊席位样本")
            val syncLine = lines.single { "\"event\":\"theater.sync_turn\"" in it }
            assertThat(syncLine).contains("\"operation\":\"EDIT_REGENERATE_SYNC_TURN\"")
            assertThat(syncLine).contains("\"privateCount\":1")
            assertThat(syncLine).doesNotContain("同步玩家正文样本")
            assertThat(syncLine).doesNotContain("同步隐藏角色样本")
            assertThat(syncLine).doesNotContain("\"stage\"")
            assertThat(syncLine).doesNotContain("\"reasonCode\"")
            val manualLine = lines.single { "\"operation\":\"UPDATE_STATE_FIELD\"" in it }
            assertThat(manualLine).contains("\"operation\":\"UPDATE_STATE_FIELD\"")
            assertThat(manualLine).contains("\"headRevision\":7")
            assertThat(manualLine).doesNotContain("手改字段")
            val switchLine = lines.single { "\"operation\":\"SWITCH_BRANCH\"" in it }
            assertThat(switchLine).contains("\"status\":\"BUSY\"")
            for (field in listOf("headRevision", "targetMessageId", "visibleToJson", "content", "hiddenCount", "切换")) {
                assertThat(switchLine).doesNotContain(field)
            }
        }
        assertThat(dump.lines(arrayOf("--trace", session.id, "--format", "text")).toString())
            .contains("EDIT_REGENERATE_SYNC_TURN")
        assertThat(dump.lines(arrayOf("--trace", session.id, "--format", "rich-jsonl", "--before", "root")).toString())
            .doesNotContain("theater.host_outcome")
    }

    @Test fun `截止时间保留完整记录并从实际输出的最老消息接续`() = runBlocking {
        repeat(20) { index ->
            db.messageDao().insert(MessageEntity("msg-$index", "chat", "user", "正文 $index", createdAt = index.toLong()))
        }
        var checks = 0
        val deadline = AdbTraceDeadline(1) { if (++checks > 40) 1 else 0 }
        val page = dump().lines(arrayOf("--trace", "latest", "--format", "rich-jsonl"), deadline)
            .map { diagnosticJson.parseToJsonElement(it).jsonObject }
        val turns = page.filter { it.field("event") == "trace.turn" }
        assertThat(turns).isNotEmpty()
        assertThat(turns.size).isLessThan(20)
        assertThat(page.last().field("truncatedReason")).isEqualTo("deadline")
        assertThat(page.last().field("nextBeforeMessageId")).isEqualTo(turns.first().field("messageId"))
        val older = records("--trace", "chat", "--format", "rich-jsonl", "--before", turns.first().field("messageId")!!)
        val ids = (older.filter { it.field("event") == "trace.turn" } + turns).map { it.field("messageId") }
        assertThat(ids).containsExactlyElementsIn((0..19).map { "msg-$it" }).inOrder()
    }

    @Test fun `单条入参裁剪时保留字符串和数字类型`() = runBlocking {
        val arguments = """{"operations":[{"value":"${"字".repeat(20_000)}"},{"value":100}]}"""
        insertAssistant("large", "large-call", arguments, 10)
        val tool = records("--call", "chat", "large-call").single { it.field("event") == "trace.tool_call" }
        assertThat(tool.field("truncatedReason")).contains("output_limit")
        assertThat(tool.getValue("arguments").toString()).contains("\"\$type\":\"string\"")
        assertThat(tool.getValue("arguments").toString()).contains("\"value\":100")
        assertThat(tool.getValue("arguments").toString().toByteArray().size).isAtMost(48 * 1024)
    }

    @Test fun `活跃分支导出判定章节关系并清洗机密且发行限制省略`() = runBlocking<Unit> {
        val rooms = db.storyRoomDao()
        val session = SessionEntity("snapshots", THEATER_SENTINEL_AGENT_ID, sessionMode = THEATER_SESSION_MODE,
            createdAt = 1, updatedAt = 2)
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", spoilerLocked = true, createdAt = 1, updatedAt = 2)
        rooms.createRoom(session, room)
        db.messageDao().insert(MessageEntity("anchor", session.id, "user", "开场", createdAt = 1))
        db.messageDao().insert(MessageEntity("off-branch", session.id, "user", "另一分支", parentMessageId = "anchor", createdAt = 2))
        rooms.updateRoom(room.copy(activeHeadMessageId = "anchor"))
        val dao = db.storyArtifactDao()
        dao.insertDiceRoll(com.promenar.infinity.data.story.storage.StoryDiceRollEntity(
            "roll", session.id, "anchor", "call", "PLAYER", inputJson = """{"reason":"调查 API Key: fixture-dice-key","secret":true}""",
            resultJson = """{"expression":"1d20","total":18,"success":true}""", createdAt = 1))
        for ((id, anchor, kind, payload) in listOf(
            listOf("bookmark", "anchor", "CHAPTER_BOOKMARK", """{"title":"第一章","note":"备注 token=fixture-note-token","scenarioSnapshot":{"hiddenTruth":"剧本机密"}}"""),
            listOf("relation", "anchor", "RELATION_SNAPSHOT", """{"edges":[{"fromId":"PLAYER","toId":"seat","label":"互信","note":"api_key=fixture-edge-key"}]}"""),
            listOf("other", "off-branch", "CHAPTER_BOOKMARK", """{"title":"未选分支存档"}"""),
        )) dao.insertArtifact(com.promenar.infinity.data.story.storage.StoryArtifactEntity(
            id, session.id, anchor, kind, "PUBLIC", id, payloadJson = payload, createdAt = 1))
        db.messageDao().insert(MessageEntity("secret_result_fixture", session.id, "tool", "opaque-secret-payload",
            parentMessageId = "anchor", name = "secret_output", createdAt = 3))
        rooms.updateRoom(room.copy(activeHeadMessageId = "secret_result_fixture"))
        dao.insertArtifact(com.promenar.infinity.data.story.storage.StoryArtifactEntity(
            "secret-bookmark", session.id, "secret_result_fixture", "CHAPTER_BOOKMARK", "PUBLIC", "secret",
            payloadJson = """{"title":"opaque-secret-payload","messagePreview":"opaque-secret-payload"}""", createdAt = 3))
        val records = records("--trace", session.id, "--format", "rich-jsonl")
        assertThat(records.map { it.field("event") }).containsAtLeast("trace.story_dice", "trace.chapter_bookmark", "trace.relation_snapshot")
        assertThat(records.single { it.field("event") == "trace.story_dice" }["isSecret"]).isEqualTo(JsonPrimitive(true))
        val text = records.toString()
        assertThat(text).contains("第一章")
        assertThat(text).contains("互信")
        for (secret in listOf("fixture-dice-key", "fixture-note-token", "fixture-edge-key", "剧本机密", "未选分支存档", "opaque-secret-payload")) {
            assertThat(text).doesNotContain(secret)
        }
        val restricted = records("--trace", session.id, "--format", "rich-jsonl", allowText = false).toString()
        assertThat(restricted).doesNotContain("第一章")
        assertThat(restricted).doesNotContain("互信")
        assertThat(restricted).doesNotContain("调查")
    }

    @Test fun `导演模式轨迹保留导演指令标签与房间扩展元数据`() = runBlocking {
        val roomId = "director-room"
        val snapshotJson = diagnosticJson.encodeToString(
            StoryPlayerSnapshot(
                roomConfig = StoryRoomConfig(
                    participationMode = StoryParticipationMode.DIRECTOR,
                    narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE,
                    sceneCastMap = mapOf("scene-1" to listOf("seat-a")),
                    externalKnowledge = StoryExternalKnowledgeConfig(
                        enabled = true,
                        gmOnlyDocumentIds = listOf("doc-1"),
                        gmOnlyFolderIds = listOf("folder-1"),
                    ),
                ),
            ),
        )
        db.storyRoomDao().createRoom(
            SessionEntity(roomId, THEATER_SENTINEL_AGENT_ID, title = "帝国暗面排戏", createdAt = 1, updatedAt = 5,
                sessionMode = THEATER_SESSION_MODE),
            StoryRoomEntity(roomId, playerSnapshotJson = snapshotJson, perspectiveMode = "DIRECTOR",
                schedulingMode = "GM_LED", spoilerLocked = false, createdAt = 1, updatedAt = 5),
        )
        db.messageDao().insert(
            MessageEntity(
                id = "cue-1",
                sessionId = roomId,
                role = "user",
                content = "先让何瑞斯压低声音汇报战损，再切入通讯干扰。",
                storyAuthorKind = "DIRECTOR",
                visibleToJson = """["GM"]""",
                createdAt = 10,
            ),
        )
        val stored = db.storyRoomDao().getRoom(roomId)!!
        db.storyRoomDao().updateRoom(stored.copy(activeHeadMessageId = "cue-1"))

        val rows = records("--trace", roomId, "--format", "rich-jsonl", "--include", "content")
        val roomMeta = rows.single { it.field("event") == "trace.story_room" }
        assertThat(roomMeta.field("participationMode")).isEqualTo("DIRECTOR")
        assertThat(roomMeta.field("narrativeStyle")).isEqualTo("NOVEL_ENSEMBLE")
        assertThat(roomMeta.field("sceneCastCount")).isEqualTo("1")
        assertThat(roomMeta.field("gmOnlyExternalCount")).isEqualTo("2")
        val cueTurn = rows.single { it.field("event") == "trace.turn" && it.field("messageId") == "cue-1" }
        assertThat(cueTurn.field("storyAuthorKind")).isEqualTo("DIRECTOR")
        assertThat(cueTurn.field("content")).contains("何瑞斯")

        val text = dump().lines(arrayOf("--trace", roomId, "--format", "text")).joinToString("\n")
        assertThat(text).contains("导演指令")
        assertThat(text).doesNotContain("私聊")
        assertThat(text).contains("模式 DIRECTOR")
        assertThat(text).contains("文体 NOVEL_ENSEMBLE")
        assertThat(text).contains("场景演员组 1")
        assertThat(text).contains("仅主持资料 2")
    }

    private fun dump(
        allowText: Boolean = true, diagnostics: suspend (String) -> List<UnifiedDiagnosticRecord> = { emptyList() },
    ) = DiagnosticDump(
        debug = true, developerModeEnabled = { true }, exporter = {
            val policy = AdbTracePolicy(db, allowText)
            SessionTraceExporter(db.sessionDao(), db.messageDao(), db.toolExecutionLedgerDao(),
                mode = DiagnosticTraceMode.ADB_LOCAL,
                adbPolicy = policy,
                rich = RichSessionTrace(db, policy), diagnostics = diagnostics,
                adbDeadline = AdbTraceDeadline(System.nanoTime() + 30_000_000_000L))
        },
    )

    private suspend fun records(vararg args: String, allowText: Boolean = true): List<JsonObject> =
        dump(allowText).lines(args).map { diagnosticJson.parseToJsonElement(it).jsonObject }

    private suspend fun insertAssistant(
        id: String, call: String, arguments: String, time: Long, name: String = "write_state",
        session: String = "chat", reasoning: String = "持久化思考",
        resultMessageId: String? = null, steps: String? = null,
    ) {
        db.messageDao().insert(MessageEntity(id, session, "assistant", "回复正文", reasoning = reasoning,
            toolCalls = diagnosticJson.encodeToString(listOf(ToolCall(call, name, arguments))),
            executionSteps = steps ?: """[{"type":"error","toolCallId":"$call","toolName":"$name","content":"预检步骤摘要"}]""",
            createdAt = time))
        db.toolExecutionLedgerDao().insert(ToolExecutionLedgerEntity(session, id, call, name, name, "", "",
            false, ToolLedgerStatus.FAILED, resultMessageId = resultMessageId, error = "工具执行失败",
            createdAt = time, updatedAt = time + 1))
    }

    private suspend fun insertReceipt(id: String, parent: String?, call: String, time: Long, body: String, session: String = "chat") {
        db.messageDao().insert(MessageEntity(id, session, "tool", body, parentMessageId = parent, toolCallId = call,
            isError = 1, createdAt = time))
    }

    private fun JsonObject.field(key: String): String? = this[key]?.jsonPrimitive?.content
}
