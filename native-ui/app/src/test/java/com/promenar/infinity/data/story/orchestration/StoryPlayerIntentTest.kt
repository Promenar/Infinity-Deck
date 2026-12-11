package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryPlayerIntentTest : StoryTestRoom() {
    private val rooms get() = db.storyRoomDao()
    private val requests = mutableListOf<StoryLlmRequest>()
    private var respond: suspend (StoryLlmRequest) -> String = { "我伸手按住门环。" }
    private val gateway = object : StoryLlmGateway {
        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow {
            requests += request
            emit(StoryLlmEvent.TextDelta(respond(request)))
            emit(StoryLlmEvent.Completed)
        }
    }

    @Test fun `新旧选择 JSON 兼容 且指令标记与同步标记隔离`() {
        val choices = listOf(StoryQuickChoice("探查", "俯身查看门锁"), StoryQuickChoice("离开"))
        assertEquals(choices, StoryQuickChoiceCodec.decode(StoryQuickChoiceCodec.encode(choices)))
        assertEquals(listOf(StoryQuickChoice("探查"), StoryQuickChoice("离开")),
            StoryQuickChoiceCodec.decode("""["探查","离开"]"""))
        assertTrue(StoryQuickChoiceCodec.encode(choices).contains(""""intent":"离开""""))
        val metadata = StoryPlayerIntentCodec.encode("俯身查看门锁", "探查")
        assertFalse(StorySyncTurnCodec.isTagged(metadata))
        assertFalse(StorySyncTurnCodec.isReply(metadata))
        assertEquals("探查", StoryPlayerIntentCodec.decode(metadata)?.choiceLabel)
        assertNull(StoryPlayerIntentCodec.decode(StorySyncTurnCodec.encodeReply("other")))
    }

    @Test fun `扩写重试 使用独立模型并投影选项溯源 新分支使用父节点上下文`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("试演", listOf(actor("甲")), modelId = "room-model",
            opening = "你站在门前", roomConfig = StoryRoomConfig(intentExpanderModelId = "expand-model",
                playerIntentWordTarget = 74, playerIntentPov = StoryIntentPov.SECOND_PERSON)))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        respond = { if (requests.size == 1) "【状态卡】\n库存：0" else "你伸手按住门环。" }
        assertEquals("COMPLETED", engine.sendQuickChoice(id, StoryQuickChoice("探查", "俯身查看门锁")).status)
        assertEquals(2, requests.size)
        for (request in requests) {
            assertEquals("expand-model", request.modelId)
            assertTrue(request.tools.isEmpty())
            val prompt = request.messages.joinToString { it.content }
            assertTrue(prompt.contains("你站在门前"))
            assertTrue(prompt.contains("俯身查看门锁"))
            assertTrue(prompt.contains("74"))
            assertTrue(prompt.contains("第二人称"))
        }
        assertTrue(requests.last().messages.first().content.contains("上一轮未输出有效发言正文"))
        val source = rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }
        assertEquals("你伸手按住门环。", source.content)
        val snapshot = checkNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first())
        val item = snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().last()
        assertEquals("俯身查看门锁", item.sourceIntent)
        assertEquals("探查", item.sourceChoiceLabel)

        engine.editAndRegeneratePlayerMessage(id, source.id, "改为敲门", StoryReader.Player, expandIntent = true)
        assertFalse(requests[2].messages.any { it.content.contains(source.content) })
        val edited = rooms.getMessages(id).single {
            StoryPlayerIntentCodec.decode(it.turnContext)?.intent == "改为敲门"
        }
        assertEquals(source.parentMessageId, edited.parentMessageId)
        engine.editAndRegeneratePlayerMessage(id, edited.id, "我敲了三下。", StoryReader.Player)
        val prose = rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" && it.content == "我敲了三下。" }
        assertEquals(source.parentMessageId, prose.parentMessageId)
        assertNull(prose.turnContext)
    }

    @Test fun `扩写失败或取消后无输入提交`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val id = room.sessionId
        val (a, b) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        respond = { "" }
        assertEquals("FAILED", engine.sendPlayerMessage(id, "试探", expandIntent = true).status)
        assertEquals(2, requests.size)
        assertEquals(1, rooms.getMessages(id).size)
        val started = CompletableDeferred<Unit>()
        val streaming = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
            override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow {
                emit(StoryLlmEvent.TextDelta("【状态卡】"))
                emit(StoryLlmEvent.TextDelta("\n\n我举起提灯。\n"))
                started.complete(Unit)
                awaitCancellation()
            }
        }
        val cancelledEngine = StoryRoomOrchestrator(db, streaming)
        val running = async {
            cancelledEngine.sendPlayerMessage(id, "举灯", audience = listOf(a.id), expandIntent = true, requestKey = "cancel")
        }
        withTimeout(5_000) { started.await() }
        assertEquals(StoryLiveStage.PLAYER_INTENT_EXPANSION, cancelledEngine.liveState.value.stage)
        assertEquals("我举起提灯。", cancelledEngine.liveState.value.streamingText.trim())
        assertNull(cancelledEngine.liveState.value.activeSpeakerParticipantId)
        assertEquals("玩家", cancelledEngine.liveState.value.activeSpeakerName)
        val snapshots = StoryRoomSnapshotService(db, liveState = cancelledEngine.liveState)
        assertEquals("我举起提灯。", snapshots.observeLiveState(id, StoryReader.Player).first().streamingText)
        assertNull(snapshots.observeLiveState(id, StoryReader.Character(b.id)).first().stage)
        assertNotNull(cancelledEngine.liveState.value.streamingVisibleToJson)
        cancelledEngine.cancelActiveRun(id)
        runCatching { running.await() }
        assertEquals("CANCELLED", rooms.getRunByRequestKey(id, "cancel")?.status)
        assertEquals(room.activeHeadMessageId, rooms.getRoom(id)?.activeHeadMessageId)
        assertEquals(1, rooms.getMessages(id).size)
    }

    @Test fun `空稿重试前重新核对房间配置`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        respond = {
            manager.updateRoomConfig(id, playerIntentWordTarget = 75)
            ""
        }
        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "轻敲门框", expandIntent = true)
        assertEquals("FAILED", run.status)
        assertEquals(1, requests.size)
        assertEquals(1, rooms.getMessages(id).size)
    }

    @Test fun `指令继续跳过玩家输入 正文继续保留 原始地点可用于自然推进`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val skipped = engine.sendPlayerMessage(id, "  继续！？  ", expandIntent = true)
        assertEquals("CONTINUE_STORY", skipped.kind)
        assertEquals("COMPLETED", skipped.status)
        assertTrue(rooms.getMessages(id).none { it.storyAuthorKind == "PLAYER" })
        assertTrue(requests.single().messages.first().content.contains("顺延"))
        engine.sendPlayerMessage(id, "继续")
        assertEquals("继续", rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }.content)
        assertEquals("CONTINUE_STORY", engine.continueStory(id).kind)
    }

    @Test fun `混合分轨仅扩写合格指令 同受众原文隔离并可幂等重放和编辑`() = runBlocking<Unit> {
        fun field(key: String, value: String) = StateField(key, key, "text", JsonPrimitive(value))
        val book = catalog.saveLorebook(Lorebook(listOf(
            LorebookEntry("persistent", content = "单独召回的世界书正文", constant = true),
        ), name = "测试世界书"))
        val room = manager.createRoom(StoryRoomDraft("受众隔离", listOf(actor("主持", true), actor("甲"), actor("乙")),
            opening = "大厅公开开场", modelId = "room-model", lorebookIds = listOf(book.id),
            scenario = StoryRoomScenario(premise = "剧本公开设定", hiddenTruth = "剧本隐藏真相"),
            roomConfig = StoryRoomConfig(intentExpanderModelId = "expand-model"),
            initialState = StoryInitialStateDraft(
                sharedFields = listOf(field("weather", "大厅正在下雨")),
                playerFields = listOf(field("bag", "主角可见库存"), field("hidden", "主持人暗值")),
                playerFieldVisibility = mapOf("hidden" to StoryStateFieldVisibility.GM_ONLY),
                cards = listOf(StoryInitialStateCardDraft(actorName = "甲", fields = listOf(
                    field("common", "主角与甲的约定"), field("visible", "甲的外在伤痕"), field("secret", "甲的独有秘密"),
                ), fieldVisibility = mapOf(
                    "visible" to StoryStateFieldVisibility.PUBLIC, "secret" to StoryStateFieldVisibility.ACTOR_SECRET,
                ))),
            )))
        val id = room.sessionId
        val (host, a, b) = rooms.getParticipants(id)
        val aHistory = message(id, "甲与主角的同频道历史", room.activeHeadMessageId, audience = listOf(a.id, "PLAYER"))
        val bHistory = message(id, "乙与主角的跨频道历史", aHistory.id, audience = listOf(b.id, "PLAYER"))
        val sharedHistory = message(id, "三方共享但受众不同的历史", bHistory.id, audience = listOf(a.id, b.id, "PLAYER"))
        message(id, "主持幕后历史", sharedHistory.id, author = "GM", seat = host.id, audience = listOf("GM"))
        val actions = listOf(
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "公开指令", expandIntent = true),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "甲的私聊指令", listOf(a.id), expandIntent = true),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "乙的原样发言", listOf(b.id)),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "请主持人解释规则", listOf(host.id), expandIntent = true),
            StorySyncActionInput(StorySyncActionChannel.NARRATOR, "  旁白原样提交  ", expandIntent = true),
        )
        respond = { request ->
            if (request.modelId == "expand-model") {
                if (request.messages.last().content == "公开指令") "玩家迈入大厅。" else "玩家压低声音询问。"
            } else when {
                request.messages.first().content.contains("旁白阶段") -> "风摇动窗扇。"
                request.messages.first().content.contains("幕后") -> ""
                else -> "角色低声应答。"
            }
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        val run = engine.sendSyncTurn(id, actions, requestKey = "mix")
        assertEquals("COMPLETED", run.status)
        val expansions = requests.filter { it.modelId == "expand-model" }
        assertEquals(listOf("公开指令", "甲的私聊指令"), expansions.map { it.messages.last().content })
        val (public, private) = expansions.map { request -> request.messages.joinToString { it.content } }
        for (prompt in listOf(public, private)) {
            for (allowed in listOf("大厅正在下雨", "主角可见库存", "主角与甲的约定", "甲的外在伤痕", "剧本公开设定")) {
                assertTrue("缺少玩家可见内容 $allowed", prompt.contains(allowed))
            }
            for (hidden in listOf("甲的独有秘密", "主持人暗值", "剧本隐藏真相", "乙与主角的跨频道历史",
                "三方共享但受众不同的历史", "主持幕后历史", "乙的原样发言", "请主持人解释规则", "单独召回的世界书正文")) {
                assertFalse("出站提示包含未获授权内容 $hidden", prompt.contains(hidden))
            }
        }
        assertTrue(public.contains("大厅公开开场"))
        assertFalse(public.contains("甲与主角的同频道历史"))
        assertTrue("私聊扩写缺少已提交的公开场景历史", private.contains("大厅公开开场"))
        assertTrue(private.contains("甲与主角的同频道历史"))
        assertFalse("私聊扩写包含同回合尚未提交的公开分轨正文", private.contains("玩家迈入大厅"))
        val snapshot = checkNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first())
        val group = snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.syncSegments.isNotEmpty() }
        assertEquals(listOf("公开指令", "甲的私聊指令", null, null, null), group.syncSegments.map { it.sourceIntent })
        assertEquals(listOf("玩家迈入大厅。", "玩家压低声音询问。", "乙的原样发言", "请主持人解释规则", "  旁白原样提交  "),
            group.syncSegments.map { it.content })
        val observer = checkNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Character(b.id)).first())
        assertTrue(observer.timeline.filterIsInstance<StoryTimelineItem.Visible>().flatMap { it.syncSegments }
            .none { it.sourceIntent == "甲的私聊指令" })

        val requestCount = requests.size
        assertEquals(run.id, engine.sendSyncTurn(id, actions, requestKey = "mix").id)
        assertEquals(requestCount, requests.size)
        assertTrue(runCatching { engine.sendSyncTurn(id, actions.map { it.copy(expandIntent = false) }, "mix") }.isFailure)

        val regenerating = engine.editAndRegenerateSyncTurn(id, group.messageId, listOf(
            actions[0].copy(content = "改写同步指令"), actions[4],
        ), StoryReader.Player)
        assertEquals("COMPLETED", regenerating.status)
        assertFalse(requests[requestCount].messages.any { it.content.contains("玩家迈入大厅") })
        val editedGroup = checkNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first())
            .timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.syncSegments.isNotEmpty() }
        assertEquals(listOf("改写同步指令", null), editedGroup.syncSegments.map { it.sourceIntent })
    }

    @Test fun `后一轨扩写失败时整组无提交`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        respond = { if (it.messages.last().content == "无法成稿") "" else "我试探着迈步。" }
        val engine = StoryRoomOrchestrator(db, gateway)
        val run = engine.sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "先行一步", expandIntent = true),
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "无法成稿", expandIntent = true),
        ))
        assertEquals("FAILED", run.status)
        assertEquals(3, requests.size)
        assertEquals(1, rooms.getMessages(id).size)
        assertEquals(room.activeHeadMessageId, rooms.getRoom(id)?.activeHeadMessageId)
        assertEquals(0, run.committedSteps)
    }

    @Test fun `主持三阶段优先房间覆盖再回退席位和房间模型`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("主持模型", listOf(StoryParticipantDraft.host(), actor("甲")),
            scheduling = StoryScheduling.GM_LED, opening = "灯亮了。", modelId = "room-model",
            roomConfig = StoryRoomConfig(hostModelId = "host-model", intentExpanderModelId = "expand-model")))
        val id = room.sessionId
        val host = manager.getCast(id).first()
        // 模拟存量席位与房间覆盖不一致的数据，直接验证阶段选择优先级。
        rooms.saveParticipant(host.copy(modelId = "old-seat"))
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", engine.continueStory(id).status)
        assertEquals("host-model", requests.first().modelId)
        assertTrue(requests.first().messages.first().content.contains("顺延"))
        assertEquals(listOf("host-model", "host-model", "host-model", "room-model"), requests.map { it.modelId })
        assertTrue(requests[1].tools.any { it.function.name == "submit_host_settlement" })
        assertTrue(rooms.getMessages(id).none { it.storyAuthorKind == "PLAYER" })
        val beforeAdvance = requests.size
        engine.triggerNarratorAdvance(id)
        assertEquals(listOf("host-model", "host-model", "room-model"), requests.drop(beforeAdvance).map { it.modelId })
        val text = "  继续？我想先问主持人一条规则。  "
        engine.sendPlayerMessage(id, text, listOf(host.id), expandIntent = true)
        assertEquals("host-model", requests.last().modelId)
        assertEquals(text, rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }.content)
        assertNull(rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }.turnContext)

        manager.updateRoomConfig(id, clearHostModel = true)
        rooms.saveParticipant(manager.getCast(id).first().copy(modelId = "legacy-seat"))
        engine.sendPlayerMessage(id, "规则补充", listOf("GM"), expandIntent = true)
        assertEquals("legacy-seat", requests.last().modelId)
        manager.updateRoomConfig(id, clearHostModel = true)
        engine.sendPlayerMessage(id, "第二条规则", listOf("GM"), expandIntent = true)
        assertEquals("room-model", requests.last().modelId)
        engine.sendPlayerMessage(id, "提灯", expandIntent = true)
        assertTrue(requests.any { it.modelId == "expand-model" && it.messages.last().content == "提灯" })
    }
}
