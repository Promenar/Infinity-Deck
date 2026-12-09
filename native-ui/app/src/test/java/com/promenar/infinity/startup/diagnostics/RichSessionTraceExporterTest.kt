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
import com.promenar.infinity.data.model.ToolCall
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

    @Test fun `未锁定房间也隐藏状态工具入参和回执正文`() = runBlocking {
        val arguments = """{"action":"create","initial_state":{"player_fields":[{"value":"主角状态密文"}]}}"""
        insertAssistant("state-creator", "state-call", arguments, 10, name = "theater_room", reasoning = "隐藏思考正文",
            steps = """[{"type":"toolResult","toolCallId":"state-call","toolName":"theater_room","content":"隐藏步骤正文"}]""")
        insertReceipt("state-result", "state-creator", "state-call", 11, "隐藏回执正文")
        val targets = listOf(
            arrayOf("--call", "chat", "state-call"),
            arrayOf("--message", "chat", "state-result"),
            arrayOf("--trace", "chat", "--format", "rich-jsonl", "--include", "content,reasoning,arguments,results,steps"),
        )
        for (target in targets) {
            val exported = records(*target).joinToString()
            assertThat(exported).contains("[omitted:theater_state]")
            assertThat(exported).doesNotContain("主角状态密文")
            assertThat(exported).doesNotContain("隐藏思考正文")
            assertThat(exported).doesNotContain("隐藏步骤正文")
            assertThat(exported).doesNotContain("隐藏回执正文")
        }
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

    @Test fun `剧场房间锁与 Play 策略适用于所有富入口`() = runBlocking {
        val room = SessionEntity("room", THEATER_SENTINEL_AGENT_ID, title = "剧透标题", createdAt = 1, updatedAt = 2,
            sessionMode = THEATER_SESSION_MODE)
        db.storyRoomDao().createRoom(room, StoryRoomEntity("room", playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "ROUND_ROBIN", spoilerLocked = true, createdAt = 1, updatedAt = 2))
        insertAssistant("backstage", "actor", """{"value":"幕后安排"}""", 10, session = "room")
        insertReceipt("backstage-receipt", "backstage", "actor", 11, "幕后回执", session = "room")
        val storedRoom = db.storyRoomDao().getRoom("room")!!
        db.storyRoomDao().updateRoom(storedRoom.copy(activeHeadMessageId = "backstage"))
        val spoiler = records("--message", "room", "backstage").joinToString()
        assertThat(spoiler).contains("[omitted:spoiler_locked]")
        listOf("剧透标题", "幕后安排", "幕后回执", "持久化思考", "回复正文").forEach {
            assertThat(spoiler).doesNotContain(it)
        }

        val step = diagnosticJson.encodeToString(listOf(mapOf(
            "type" to "tool_call", "toolCallId" to "observe", "toolName" to "theater_query",
            "toolArgs" to """{"room_id":"room"}""",
        )))
        insertAssistant("linked-room", "observe", "{}", 15, name = "theater_query", steps = step)
        val linked = records("--message", "chat", "linked-room").joinToString()
        assertThat(linked).contains("[omitted:spoiler_locked]")
        assertThat(linked).doesNotContain("持久化思考")

        insertAssistant("open", "actor", """{"current":"100","note":"只可保留参数摘要"}""", 10)
        insertReceipt("open-receipt", "open", "actor", 11, "正文回执")
        val play = records("--message", "chat", "open", allowText = false).joinToString()
        assertThat(play).contains("[omitted:distribution_policy]")
        listOf("回复正文", "持久化思考", "正文回执", "预检步骤摘要", "只可保留参数摘要").forEach {
            assertThat(play).doesNotContain(it)
        }
    }

    @Test fun `剧场诊断只导出活跃分支公开行且隐藏行与不存在同等处理`() = runBlocking {
        val session = SessionEntity("story", THEATER_SENTINEL_AGENT_ID, title = "剧场房间", createdAt = 1,
            updatedAt = 2, sessionMode = THEATER_SESSION_MODE)
        val rooms = db.storyRoomDao()
        val room = StoryRoomEntity(session.id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
            schedulingMode = "MANUAL", createdAt = 1, updatedAt = 2)
        rooms.createRoom(session, room)
        for (row in listOf(
            MessageEntity("root", session.id, "user", "故事开场", createdAt = 1),
            MessageEntity("hidden-id", session.id, "user", "私聊内容", parentMessageId = "root",
                visibleToJson = """["GM"]""", createdAt = 2),
            MessageEntity("public-id", session.id, "assistant", "公开外在现象", parentMessageId = "hidden-id",
                reasoning = "历史主持人设定", storyAuthorKind = "NARRATOR", createdAt = 3),
            MessageEntity("silent-host", session.id, "assistant", "", parentMessageId = "public-id",
                reasoning = "静默主持草稿", storyAuthorKind = "GM", createdAt = 4),
            MessageEntity("other-branch", session.id, "user", "未选分支正文", parentMessageId = "root", createdAt = 4),
        )) db.messageDao().insert(row)
        rooms.updateRoom(room.copy(activeHeadMessageId = "silent-host"))

        val timeline = records("--trace", session.id, "--format", "rich-jsonl")
        assertThat(timeline.filter { it.field("event") == "trace.turn" }.map { it.field("content") })
            .containsExactly("故事开场", "公开外在现象").inOrder()
        for (private in listOf("私聊内容", "hidden-id", "未选分支正文", "other-branch", "历史主持人设定")) {
            assertThat(timeline.toString()).doesNotContain(private)
        }
        assertThat(timeline.single { it.field("content") == "公开外在现象" }.field("storyAuthorKind")).isEqualTo("NARRATOR")
        val legacy = records("--trace", session.id, "--format", "jsonl")
        assertThat(legacy.filter { it.field("event") == "trace.turn" }.map { it.field("messageId") }).containsExactly(
            DiagnosticRedactor.correlationId("root"), DiagnosticRedactor.correlationId("public-id"),
        )
        val missing = records("--message", session.id, "missing")
        for (hidden in listOf("hidden-id", DiagnosticRedactor.correlationId("hidden-id"), "other-branch", "silent-host")) {
            assertThat(records("--message", session.id, hidden)).isEqualTo(missing)
        }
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

    @Test fun `同步分轨正文在 ADB 时间线及单条查询保持省略`() = runBlocking {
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
        val detail = records("--message", session.id, public.id)
        val legacy = records("--trace", session.id, "--format", "jsonl")
        assertThat(timeline.single { it.field("messageId") == ordinary.id }.field("content"))
            .isEqualTo(ordinary.content)
        for (rows in listOf(timeline, detail)) {
            assertThat(rows.single { it.field("messageId") == public.id }.field("content"))
                .isEqualTo("[omitted:sync_turn]")
        }
        assertThat(timeline.single { it.field("messageId") == reply.id }.field("content"))
            .isEqualTo("[omitted:sync_turn]")
        assertThat(legacy.single { it.field("messageId") == public.id }.keys).doesNotContain("contentLength")
        assertThat((timeline + detail + legacy).toString()).doesNotContain(private.id)
        assertThat((timeline + detail + legacy).toString()).doesNotContain(private.content)
        assertThat((timeline + detail + legacy).toString()).doesNotContain(public.content)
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
        val dump = dump(diagnostics = { stageEvents + listOf(round, tool, otherSession, genericTool, sync, manual, branchSwitch) })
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

    private fun dump(
        allowText: Boolean = true, diagnostics: suspend (String) -> List<UnifiedDiagnosticRecord> = { emptyList() },
    ) = DiagnosticDump(
        debug = true, developerModeEnabled = { true }, exporter = {
            SessionTraceExporter(db.sessionDao(), db.messageDao(), db.toolExecutionLedgerDao(),
                mode = DiagnosticTraceMode.ADB_LOCAL, rich = RichSessionTrace(db, allowText), diagnostics = diagnostics,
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
