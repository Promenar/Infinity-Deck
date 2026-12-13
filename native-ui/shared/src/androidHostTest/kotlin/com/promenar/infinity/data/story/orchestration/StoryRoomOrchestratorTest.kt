package com.promenar.infinity.data.story.orchestration

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryPresenceWitnesses
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.context.StoryStateProjection
import com.promenar.infinity.data.story.graph.StoryGraphFact
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryArtifactSourceEntity
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.fieldText
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.*

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryRoomOrchestratorTest : StoryTestRoom() {
    private val rooms get() = db.storyRoomDao()
    private val artifacts get() = db.storyArtifactDao()
    private val gateway = FakeGateway()

    @Test fun `无变化结算形成摘要边界只回注紧邻上一轮`() = runBlocking<Unit> {
        val rule = StoryInitialStateRuleDraft(Json.parseToJsonElement("""{"id":"tick","name":"推进","kind":"PER_PUBLIC_TURN_DELTA","target":{"target":"shared","key":"time"},"delta":1}""").jsonObject)
        val room = manager.createRoom(StoryRoomDraft("摘要边界", listOf(actor("主持", true), actor("甲")),
            initialState = StoryInitialStateDraft(sharedFields = listOf(StateField("time", "时钟", "clock",
                Json.parseToJsonElement("""{"current":0,"max":1}"""))), rules = listOf(rule))))
        val engine = StoryRoomOrchestrator(db, gateway)
        val contexts = mutableListOf<Boolean>()
        gateway.reply = { _, request ->
            if (request.tools.any { it.function.name == SETTLEMENT_TOOL }) {
                contexts += request.messages.any { it.content.contains("上一轮声明式微规则执行摘要") }
                tools(ProtocolToolCall("settle", SETTLEMENT_TOOL, """{"actions":[]}"""))
            } else finish("晨光洒下")
        }
        repeat(3) { assertEquals("COMPLETED", engine.triggerNarratorAdvance(room.sessionId).status) }
        assertEquals(listOf(false, true, false), contexts)
    }

    @Test fun `当前头手动关系合并保留既有分支书签及开场基线`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("关系历史", listOf(actor("甲")), perspective = StoryPerspective.DIRECTOR,
            initialRelations = listOf(StoryInitialRelationDraft(JsonPrimitive("PLAYER"), buildJsonObject { put("participant_index", 0) }, "信赖", 10))))
        val id = room.sessionId
        val seat = manager.getCast(id).single().id
        val engine = StoryRoomOrchestrator(db, gateway, roomManager = manager)
        val access = StoryAccessPolicy(db)
        val relation = com.promenar.infinity.data.story.relation.StoryRelationService(db)
        suspend fun attitude(sessionId: String = id) = relation.read(access.openScope(sessionId, StoryReader.Director, StoryReader.Player)).single().attitude
        val bookmark = engine.createChapterBookmark(id, room.activeHeadMessageId!!, "开场关系")
        val privateAnchor = message(id, "原分支暗线", room.activeHeadMessageId, author = "CHARACTER", seat = seat, audience = listOf(seat, "GM"))
        val later = message(id, "保留的原分支", privateAnchor.id)
        engine.restoreChapterBookmark(id, bookmark.id)
        engine.updateRelations(id, com.promenar.infinity.data.story.relation.StoryRelationUpdate(upsert = listOf(
            com.promenar.infinity.data.story.relation.StoryRelationEdge("PLAYER", seat, "信赖", 50))), StoryReader.Director)
        assertEquals(room.activeHeadMessageId, rooms.getRoom(id)!!.activeHeadMessageId)
        assertEquals(50, attitude())
        val clone = engine.cloneRoomAsDraft(id, viewerIsDirector = true)
        assertEquals(10, attitude(clone.sessionId))
        engine.switchToBranch(id, later.id)
        assertEquals(10, attitude())
        assertEquals(10, relation.read(access.openScope(id, StoryReader.Player, StoryReader.Player)).single().attitude)
        engine.restoreChapterBookmark(id, bookmark.id)
        assertEquals(10, attitude())
        engine.updateRelations(id, com.promenar.infinity.data.story.relation.StoryRelationUpdate(upsert = listOf(
            com.promenar.infinity.data.story.relation.StoryRelationEdge("PLAYER", seat, "信赖", 70))), StoryReader.Director)
        engine.resetRoomToDraft(id)
        assertEquals(10, attitude())
    }

    @Test fun `全部新编排入口在运行中拒绝写入且保留房间`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("并发围栏", listOf(actor("甲")), perspective = StoryPerspective.DIRECTOR))
        val id = room.sessionId
        val seat = manager.getCast(id).single().id
        val engine = StoryRoomOrchestrator(db, gateway, roomManager = manager)
        val runs = StoryRunStore(db, StoryAccessPolicy(db), System::currentTimeMillis)
        runs.acquire(id, "busy", "PLAYER", null)
        val before = rooms.getRoom(id)
        val rule = StoryStateRule.PerPublicTurnDelta("tick", "推进", StoryStateFieldRef(StoryStateTarget.Shared, "time"), 1.0)
        val actions = listOf<suspend () -> Unit>(
            { engine.upsertStateRule(id, rule, StoryReader.Director) },
            { engine.removeStateRule(id, "tick", StoryReader.Director) },
            { engine.updateRelations(id, com.promenar.infinity.data.story.relation.StoryRelationUpdate(), StoryReader.Director) },
            { engine.createChapterBookmark(id, room.activeHeadMessageId!!, "标记") },
            { engine.renameChapterBookmark(id, "bookmark", "标题") },
            { engine.deleteChapterBookmark(id, "bookmark") },
            { engine.restoreChapterBookmark(id, "bookmark") },
            { engine.setRoomPortraitOverride(id, seat, asset = StoryPortraitAsset("missing")) },
            { engine.clearRoomPortraitOverride(id, seat) },
            { engine.cloneRoomAsDraft(id) },
            { engine.resetRoomToDraft(id) },
        )
        for (action in actions) {
            assertTrue(runCatching { action() }.exceptionOrNull() is StoryRunBusyException)
            assertEquals(before, rooms.getRoom(id))
        }
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun `立绘编排入口独立引用事务且按情绪清理`() = runBlocking<Unit> {
        val room = room()
        val seat = manager.getCast(room.sessionId).single()
        val engine = StoryRoomOrchestrator(db, gateway, roomManager = manager)
        val portrait = catalog.importPortraitAsset(portraitPng())
        engine.setRoomPortraitOverride(room.sessionId, seat.id, StoryMood.HAPPY, portrait, "试装")
        assertEquals(setOf("happy"), manager.getCast(room.sessionId).single().effectiveExpressionMoods())
        engine.clearRoomPortraitOverride(room.sessionId, seat.id, StoryMood.HAPPY)
        assertNull(manager.getCast(room.sessionId).single().effectivePortraitOverrideManifest())
    }

    @Test fun `规则在常规结算后执行并按可见域回注及分支回溯`() = runBlocking<Unit> {
        fun rule(id: String, target: String, key: String, name: String = id) = StoryInitialStateRuleDraft(
            Json.parseToJsonElement("""{"id":"$id","name":"$name","kind":"PER_PUBLIC_TURN_DELTA","target":{$target,"key":"$key"},"delta":1}""").jsonObject)
        val room = manager.createRoom(StoryRoomDraft("规则集成", listOf(actor("主持", true), actor("甲"), actor("缺席").copy(present = false)),
            perspective = StoryPerspective.DIRECTOR, initialState = StoryInitialStateDraft(
                sharedFields = listOf(StateField("time", "时间", "number", JsonPrimitive(0)), StateField("touched", "手改", "number", JsonPrimitive(0)),
                    StateField("manual", "手动保护", "number", JsonPrimitive(4))),
                cards = listOf(StoryInitialStateCardDraft(participantIndex = 1,
                    fields = listOf(StateField("secret", "隐秘计数", "number", JsonPrimitive(2))),
                    fieldVisibility = mapOf("secret" to StoryStateFieldVisibility.GM_ONLY)),
                    StoryInitialStateCardDraft(participantIndex = 2, fields = listOf(StateField("off", "缺席计数", "number", JsonPrimitive(0))))),
                rules = listOf(rule("time_tick", "\"target\":\"shared\"", "time"), rule("touched_tick", "\"target\":\"shared\"", "touched"),
                    rule("manual_tick", "\"target\":\"shared\"", "manual"), rule("secret_tick", "\"participant_index\":1", "secret", "规则绝密名称"),
                    rule("offline_tick", "\"participant_index\":2", "off")))))
        val id = room.sessionId
        val access = StoryAccessPolicy(db)
        val runs = StoryRunStore(db, access, System::currentTimeMillis)
        val opening = room.activeHeadMessageId!!
        val engine = StoryRoomOrchestrator(db, gateway, roomManager = manager)
        val openingBookmark = engine.createChapterBookmark(id, opening, "规则前")
        engine.updateManualStateField(id, StoryStateTarget.Shared, "manual", "手动保护", JsonPrimitive(4), null, viewer = StoryReader.Director)
        var settlements = 0
        gateway.reply = { _, request ->
            val prompt = request.messages.joinToString("\n") { it.content }
            if (request.tools.any { it.function.name == SETTLEMENT_TOOL }) {
                if (settlements++ == 0) {
                    assertFalse(prompt.contains("上一轮声明式微规则执行摘要"))
                    tools(ProtocolToolCall("settle", SETTLEMENT_TOOL, """{"actions":[
                        {"tool":"state_update","arguments":{"target":"shared","operations":[{"key":"touched","op":"set","value":9}]}},
                        {"tool":"relation_update","arguments":{"upsert":[{"from_id":"PLAYER","to_id":"甲","label":"信赖","attitude":10}]}}
                    ]}"""))
                } else {
                    assertTrue(prompt, prompt.contains("上一轮声明式微规则执行摘要"))
                    assertTrue(prompt.contains("规则绝密名称"))
                    tools(ProtocolToolCall("settle", SETTLEMENT_TOOL, """{"actions":[]}"""))
                }
            } else {
                assertTrue(prompt, prompt.contains("本回合确定性规则的公开结果"))
                assertFalse(prompt.contains("规则绝密名称"))
                assertFalse(prompt.contains("隐秘计数"))
                finish("时间悄然流逝")
            }
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val firstHead = rooms.getRoom(id)!!.activeHeadMessageId!!
        suspend fun board() = runs.boardFor(access.openScope(id, StoryReader.Director, StoryReader.Player))
        val first = board()
        assertEquals(listOf(1, 9, 4), first.shared.board.fields.map { it.value.jsonPrimitive.int })
        assertEquals(3, first.cards.single { it.ownerId == rooms.getParticipants(id).single { it.displayName == "甲" }.id }.board.fields.single().value.jsonPrimitive.int)
        assertEquals(0, first.cards.single { it.ownerId == rooms.getParticipants(id).single { it.displayName == "缺席" }.id }.board.fields.single().value.jsonPrimitive.int)
        val receipt = artifacts.getArtifacts(id, "STATE").single { it.scopeKey == "STATE_RULE_RECEIPT" }
        assertEquals("[\"GM\"]", receipt.visibleToJson)
        assertEquals(firstHead, receipt.anchorMessageId)
        assertEquals(firstHead, artifacts.getArtifacts(id, "RELATION_SNAPSHOT").single().anchorMessageId)
        assertTrue(receipt.payloadJson.contains("规则绝密名称"))
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        assertEquals(2, board().shared.board.fields.first().value.jsonPrimitive.int)
        val secondHead = rooms.getRoom(id)!!.activeHeadMessageId!!
        engine.restoreChapterBookmark(id, openingBookmark.id)
        val gmScope = access.openScope(id, StoryReader.Gm, StoryReader.Gm)
        assertEquals("", runs.latestRuleSummary(gmScope))
        assertEquals(0, board().shared.board.fields.first().value.jsonPrimitive.int)
        assertEquals(5, board().rules.size)
        engine.deleteMessage(id, secondHead, StoryReader.Director)
        assertEquals(1, artifacts.getArtifacts(id, "STATE").count { it.scopeKey == "STATE_RULE_RECEIPT" })
        engine.resetRoomToDraft(id)
        assertTrue(artifacts.getArtifacts(id, "STATE").none { it.scopeKey == "STATE_RULE_RECEIPT" })
        assertTrue(artifacts.getArtifacts(id, "RELATION_SNAPSHOT").isEmpty())
    }

    @Test fun `并发安全入口管理规则关系存档立绘与试演`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("入口", listOf(actor("甲")), perspective = StoryPerspective.DIRECTOR,
            opening = "开场", initialState = StoryInitialStateDraft(sharedFields = listOf(StateField("time", "时间", "number", JsonPrimitive(0))))))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway, roomManager = manager)
        val access = StoryAccessPolicy(db)
        val runs = StoryRunStore(db, access, System::currentTimeMillis)
        val director = StoryReader.Director
        val rule = StoryStateRule.PerPublicTurnDelta("tick", "时光", StoryStateFieldRef(StoryStateTarget.Shared, "time"), 1.0)
        assertTrue(runCatching { engine.upsertStateRule(id, rule, StoryReader.Player) }.isFailure)
        engine.upsertStateRule(id, rule, director)
        assertEquals(listOf(rule), runs.boardFor(access.openScope(id, director, StoryReader.Player)).rules)
        engine.removeStateRule(id, "tick", director)
        assertTrue(runs.boardFor(access.openScope(id, director, StoryReader.Player)).rules.isEmpty())
        for (type in listOf("inventory", "clock")) engine.addManualStateField(id, StoryStateTarget.Shared,
            StateField(type, type, type), StoryStateFieldVisibility.PUBLIC, director)
        val seat = rooms.getParticipants(id).single()
        val hidden = com.promenar.infinity.data.story.relation.StoryRelationEdge(seat.id, "PLAYER", "秘密", 4,
            visibility = StoryStateFieldVisibility.ACTOR_SECRET)
        engine.updateRelations(id, com.promenar.infinity.data.story.relation.StoryRelationUpdate(upsert = listOf(hidden)), director)
        assertTrue(runCatching { engine.updateRelations(id, com.promenar.infinity.data.story.relation.StoryRelationUpdate(
            upsert = listOf(hidden.copy(label = "覆盖", visibility = StoryStateFieldVisibility.PUBLIC))), StoryReader.Player) }.isFailure)
        assertTrue(runCatching { engine.updateRelations(id, com.promenar.infinity.data.story.relation.StoryRelationUpdate(
            remove = listOf(com.promenar.infinity.data.story.relation.StoryRelationKey(seat.id, "PLAYER"))), StoryReader.Player) }.isFailure)
        val anchor = rooms.getRoom(id)!!.activeHeadMessageId!!
        val bookmark = engine.createChapterBookmark(id, anchor, "第一幕", "检查")
        engine.renameChapterBookmark(id, bookmark.id, "新标题", "新备注")
        assertEquals("新标题", runs.listChapterBookmarks(id, director).single().title)
        val later = message(id, "新分支", anchor)
        engine.restoreChapterBookmark(id, bookmark.id)
        assertEquals(anchor, rooms.getRoom(id)!!.activeHeadMessageId)
        assertNotNull(rooms.getMessage(id, later.id))
        engine.deleteChapterBookmark(id, bookmark.id)
        assertTrue(runs.listChapterBookmarks(id, director).isEmpty())
        val cloned = engine.cloneRoomAsDraft(id, viewerIsDirector = true)
        assertNotEquals(id, cloned.sessionId)
        assertEquals(1, rooms.getMessages(cloned.sessionId).size)
        engine.resetRoomToDraft(id)
        assertEquals(1, rooms.getMessages(id).size)
    }

    @Test fun `限流重试清除半截流并尊重退避上限`() = runBlocking<Unit> {
        val id = room().sessionId
        val waits = mutableListOf<Long>()
        lateinit var engine: StoryRoomOrchestrator
        engine = StoryRoomOrchestrator(db, gateway, retryDelay = { millis ->
            waits += millis
            assertEquals("", engine.liveState.value.streamingText)
            assertEquals(1, engine.liveState.value.retryAttempt)
            assertEquals("RATE_LIMIT", engine.liveState.value.retryFailureCode)
        })
        gateway.reply = { index, _ ->
            if (index == 0) {
                emit(StoryLlmEvent.TextDelta("丢弃这段"))
                emit(StoryLlmEvent.Error("限流", failureCode = GenerationFailureCode.RATE_LIMIT, retryAfterSeconds = 120))
            } else finish("本次仅保留完整旁白")
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        assertEquals(listOf(15_000L), waits)
        assertEquals("本次仅保留完整旁白", rooms.getMessages(id).last().content)
        assertEquals(0, engine.liveState.value.retryAttempt)
    }

    @Test fun `常规传输重试最多两次且权限错误立即停止`() = runBlocking<Unit> {
        val id = room().sessionId
        val waits = mutableListOf<Long>()
        val engine = StoryRoomOrchestrator(db, gateway, retryDelay = { waits += it })
        gateway.reply = { _, _ -> emit(StoryLlmEvent.Error("网络中断", failureCode = GenerationFailureCode.NETWORK)) }
        assertEquals("FAILED", engine.triggerNarratorAdvance(id).status)
        assertEquals(listOf(1_000L, 2_000L), waits)
        assertEquals(3, gateway.requests.size)
        gateway.reply = { _, _ ->
            emit(StoryLlmEvent.Error("不可重试", failureCode = GenerationFailureCode.CONTENT_FILTERED, retryable = true))
        }
        assertEquals("FAILED", engine.retryFailedTurn(id).status)
        assertEquals(4, gateway.requests.size)
        assertEquals(2, waits.size)
    }

    @Test fun `幕后残缺终态仅重试一次且未确认工具不落盘`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("幕后重试", listOf(actor("主持", true), actor("甲")),
            scheduling = StoryScheduling.GM_LED)).sessionId
        val waits = mutableListOf<Long>()
        val engine = StoryRoomOrchestrator(db, gateway, retryDelay = { waits += it })
        gateway.reply = { _, _ ->
            emit(StoryLlmEvent.ToolCall(ProtocolToolCall("半截", "roll_dice", """{"sides":20}""")))
        }
        assertEquals("FAILED", engine.continueStory(id).status)
        assertEquals(listOf(1_000L), waits)
        assertEquals(2, gateway.requests.size)
        assertTrue(rooms.getMessages(id).all { it.role != "assistant" || it.storyAuthorKind == "NARRATOR" })
    }

    @Test fun `旁白断点仅恢复未落盘的阶段`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("精确断点", listOf(actor("主持", true), actor("苏晚")),
            scheduling = StoryScheduling.GM_LED, maxAutoReplies = 2)).sessionId
        val actorId = rooms.getParticipants(id).single { it.kind == "CHARACTER" }.id
        gateway.reply = { index, _ ->
            when (index) {
                0 -> tools(ProtocolToolCall("plan", "propose_next_speakers",
                    """{"steps":[{"participant_id":"${actorId}","audience":"PUBLIC"},{"participant_id":"NARRATOR","audience":"PUBLIC"}]}"""))
                1 -> finish("已经落盘的发言")
                2 -> tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                3 -> emit(StoryLlmEvent.Error("鉴权失败", failureCode = GenerationFailureCode.AUTH))
                else -> finish("恢复后的旁白")
            }
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        val failed = engine.sendPlayerMessage(id, "已经落盘的玩家输入")
        assertEquals("FAILED", failed.status)
        assertTrue(engine.liveState.value.recoverableFailure?.inputAlreadyCommitted == true)
        assertTrue(runCatching { engine.retryFailedTurn(id, failed.requestKey) }.isFailure)
        val committed = rooms.getMessages(id).map { it.id }.toSet()
        assertEquals("COMPLETED", engine.retryFailedTurn(id).status)
        assertEquals(5, gateway.requests.size)
        assertEquals("恢复后的旁白", rooms.getMessages(id).single { it.id !in committed }.content)
        assertNull(engine.liveState.value.recoverableFailure)
    }

    @Test fun `取消页面等待仍可重进观察且过期停止动作无法取消新运行`() = runBlocking<Unit> {
        val id = room().sessionId
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val streaming = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val engine = StoryRoomOrchestrator(db, gateway, applicationScope = scope)
        val snapshots = StoryRoomSnapshotService(db, liveState = engine.liveState)
        try {
            gateway.reply = { _, _ ->
                emit(StoryLlmEvent.TextDelta("保留的流"))
                streaming.complete(Unit)
                finish.await()
                emit(StoryLlmEvent.Completed)
            }
            val page = launch { engine.runInApplication { triggerNarratorAdvance(id) } }
            withTimeout(5_000L) { streaming.await() }
            page.cancelAndJoin()
            engine.cancelActiveRunIfCurrent("过期运行")
            assertTrue(snapshots.observeRoomsOverview().first().single().isGenerating)
            val live = snapshots.observeLiveState(id, StoryReader.Player).first()
            assertEquals("保留的流", live.streamingText)
            engine.cancelActiveRunIfCurrent(checkNotNull(live.activeRunId))
            assertFalse(snapshots.observeRoomsOverview().first().single().isGenerating)
            assertEquals("IDLE", engine.liveState.value.phase.name)
        } finally {
            scope.cancel()
        }
    }

    @Test fun `玩家输入回执区分落盘前后且修订变化使断点失效`() = runBlocking<Unit> {
        val id = room().sessionId
        val actorId = rooms.getParticipants(id).single().id
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { _, _ -> emit(StoryLlmEvent.Error("鉴权失败", failureCode = GenerationFailureCode.AUTH)) }
        val before = engine.submitInputInApplication { sendPlayerMessage(id, "向前走", expandIntent = true) }
        assertFalse(before.inputAlreadyCommitted)
        assertTrue(before.retryAvailable)
        assertNotNull(before.errorMessage)
        val after = engine.submitInputInApplication { sendPlayerMessage(id, "向前走", explicitTargetParticipantId = actorId) }
        assertTrue(after.inputAlreadyCommitted)
        assertTrue(after.retryAvailable)
        assertNotNull(after.errorMessage)
        message(id, "其他窗口已写入", rooms.getRoom(id)?.activeHeadMessageId)
        assertTrue(runCatching { engine.retryFailedTurn(id) }.isFailure)
        assertNull(engine.liveState.value.recoverableFailure)
    }

    @Test fun `提交前显式停止保留扩写输入且恢复只提交一次`() = runBlocking<Unit> {
        val id = room().sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val entered = CompletableDeferred<Unit>()
        gateway.reply = { index, _ ->
            if (index == 0) {
                entered.complete(Unit)
                awaitCancellation()
            } else finish("重新扩写后的动作")
        }
        val send = async { engine.submitInputInApplication { sendPlayerMessage(id, "观察石门", expandIntent = true) } }
        withTimeout(5_000) { entered.await() }
        engine.cancelActiveRunIfCurrent(checkNotNull(engine.liveState.value.activeRunId))
        assertTrue(runCatching { send.await() }.exceptionOrNull() is CancellationException)
        assertNull(engine.liveState.value.lastError)
        assertFalse(checkNotNull(engine.liveState.value.recoverableFailure).inputAlreadyCommitted)
        assertEquals("COMPLETED", engine.retryFailedTurn(id).status)
        assertEquals("重新扩写后的动作", rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }.content)
        assertNull(engine.liveState.value.recoverableFailure)
    }

    @Test fun `同步私聊只恢复剩余受众且其他角色看不到失败摘要`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("同步恢复", listOf(actor("甲"), actor("乙"), actor("丙")),
            maxAutoReplies = 3)).sessionId
        val (first, second, outsider) = rooms.getParticipants(id)
        gateway.reply = { index, _ ->
            if (index == 1) emit(StoryLlmEvent.Error("私密失败原文", failureCode = GenerationFailureCode.AUTH))
            else finish("第 ${index + 1} 个回复")
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db, liveState = engine.liveState)
        val result = engine.sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "私聊输入", listOf(first.id, second.id)),
        ))
        assertEquals("FAILED", result.status)
        val playerFailure = snapshots.observeLiveState(id, StoryReader.Player).first().recoverableFailure
        assertNotNull(playerFailure)
        assertNull(playerFailure?.speakerName)
        val other = snapshots.observeLiveState(id, StoryReader.Character(outsider.id)).first()
        assertNull(other.recoverableFailure)
        assertNull(other.lastError)
        val committed = rooms.getMessages(id).map { it.id }.toSet()
        assertEquals("COMPLETED", engine.retryFailedTurn(id).status)
        assertEquals(second.id, rooms.getMessages(id).single { it.id !in committed }.storyParticipantId)
        assertEquals(3, gateway.requests.size)
    }

    @Test fun `入场与离场旁白记录前后在场并集且历史编辑沿用原快照`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("在场", listOf(
            actor("主持", true), actor("离场"), actor("入场").copy(present = false), actor("缺席").copy(present = false),
        ), opening = "隔离开场", roomConfig = StoryRoomConfig(presenceIsolationEnabled = true)))
        val id = room.sessionId
        val (_, leaving, entering, absent) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.injectNarration(id, "入场之前的独立事件")
        val earlier = requireNotNull(rooms.getRoom(id)?.activeHeadMessageId)
        gateway.reply = { index, _ ->
            if (index == 0) tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[
                {"tool":"set_actor_presence","arguments":{"participant_id":"${leaving.id}","presence":"ABSENT"}},
                {"tool":"set_actor_presence","arguments":{"participant_id":"${entering.id}","presence":"PRESENT"}}
            ]}"""))
            else finish("新角色走进大厅，旧角色前往码头")
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val narration = requireNotNull(rooms.getRoom(id)?.activeHeadMessageId)
        suspend fun snapshot(messageId: String) = Json.decodeFromString<Set<String>>(
            artifacts.getWindowArtifacts(id, "PRESENCE_SNAPSHOT", listOf(messageId)).single().payloadJson,
        )
        assertTrue(snapshot(narration).containsAll(listOf(leaving.id, entering.id)))
        assertFalse(absent.id in snapshot(narration))
        val access = StoryAccessPolicy(db)
        val reader = StoryReader.Character(entering.id)
        assertTrue(narration in access.openScope(id, reader, reader).stageMessageIds())
        val later = manager.addParticipant(id, actor("后来"))
        val edited = engine.editMessage(id, earlier, "校订后的独立事件", StoryReader.Player)
        assertEquals(snapshot(earlier), snapshot(edited.id))
        assertFalse(later.id in snapshot(edited.id))
        assertFalse(edited.id in access.openScope(id, StoryReader.Character(later.id), StoryReader.Character(later.id)).stageMessageIds())
    }

    @Test fun `草稿开场编辑清空与增删席位同步维护在场快照`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("在场"), actor("将入场").copy(present = false)))
        val id = room.sessionId
        val anchor = requireNotNull(room.activeHeadMessageId)
        val (first, second) = rooms.getParticipants(id)
        suspend fun snapshots() = artifacts.getWindowArtifacts(id, "PRESENCE_SNAPSHOT", listOf(anchor))
        suspend fun present() = Json.decodeFromString<Set<String>>(snapshots().single().payloadJson)
        assertEquals(setOf(first.id), present())
        manager.setParticipantPresence(id, second.id, true)
        assertEquals(setOf(first.id, second.id), present())
        val added = manager.addParticipant(id, actor("新角色"))
        manager.removeParticipant(id, first.id)
        assertEquals(setOf(second.id, added.id), present())
        val oldSnapshot = snapshots().single().id
        manager.updateDraftOpening(id, "修改后的开场")
        assertNotEquals(oldSnapshot, snapshots().single().id)
        assertEquals(setOf(second.id, added.id), present())
        assertNotNull(artifacts.getTurnCommit(id, anchor))
        manager.updateDraftOpening(id, "")
        assertTrue(snapshots().isEmpty())
        assertNull(artifacts.getTurnCommit(id, anchor))
        manager.setParticipantPresence(id, added.id, false)
        manager.updateDraftOpening(id, "恢复开场")
        assertEquals(setOf(second.id), present())
    }

    @Test fun `幕后单次结算持久化三层状态且角色只收到自己的私密字段`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("三层状态", listOf(actor("主持", true), actor("甲"), actor("乙")),
            opening = "公开开场", perspective = StoryPerspective.DIRECTOR,
            initialState = StoryInitialStateDraft(playerFields = listOf(StateField("bag", "库存", "text", JsonPrimitive("主角库存内容"))))))
        val id = room.sessionId
        val (host, a, b) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val cue = "甲将披风拉紧，厅中一时静了下来。"
        fun action(target: String, key: String, value: String, visibility: String?) = buildJsonObject {
            put("tool", "state_define")
            putJsonObject("arguments") {
                put("target", target)
                put("title", if (target == "shared") "公共状态" else "角色状态")
                visibility?.let { put("visibility", it) }
                put("fields", JsonArray(listOf(Json.encodeToJsonElement(StateField.serializer(),
                    StateField(key, key, "text", JsonPrimitive(value))))))
            }
        }
        gateway.reply = { index, request ->
            val prompt = request.messages.joinToString { it.content }
            when (index) {
                0 -> {
                    assertTrue("主角库存内容" in prompt)
                    val args = buildJsonObject {
                        put("narration_cue", cue)
                        put("actions", JsonArray(listOf(
                            action("shared", "weather", "公共天气内容", null),
                            action("PLAYER", "system", "主角私密数值", null),
                            action(a.id, "carry", "甲私密物品内容", null),
                            action(a.id, "own", "只有甲知道的约定", "ACTOR_SECRET"),
                            action(a.id, "hidden", "主持隐藏数值", "GM_ONLY"),
                            action(a.id, "clothes", "甲公开披风", "PUBLIC"),
                        )))
                    }
                    tools(ProtocolToolCall("settle", "submit_host_settlement", args.toString()))
                }
                1 -> {
                    assertTrue("公共天气内容" in prompt)
                    assertTrue("本回合主持人提供的外在神态与氛围提示（仅作场景描写参考，禁止暴露数值或未公开秘密）：$cue" in prompt)
                    assertTrue("甲公开披风" in prompt)
                    assertFalse(listOf("主角库存内容", "主角私密数值", "甲私密物品内容", "主持隐藏数值", "只有甲知道的约定", "\"id\":\"PLAYER\"").any { it in prompt })
                    finish("雷雨降临")
                }
                2 -> {
                    assertTrue(prompt, "甲私密物品内容" in prompt)
                    assertTrue("只有甲知道的约定" in prompt)
                    assertFalse(cue in prompt)
                    assertFalse(listOf("主角库存内容", "主角私密数值", "主持隐藏数值").any { it in prompt })
                    finish("甲整理披风")
                }
                else -> {
                    assertTrue("甲公开披风" in prompt)
                    assertFalse(listOf("主角库存内容", "主角私密数值", "甲私密物品内容", "主持隐藏数值").any { it in prompt })
                    finish("乙观察天色")
                }
            }
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val version = artifacts.getStateVersion(id, requireNotNull(rooms.getRoom(id)?.activeHeadMessageId))!!
        assertEquals(StoryStateCommitType.HOST_SETTLEMENT, version.decodeBoard()?.commitMeta?.type)
        val snapshots = StoryRoomSnapshotService(db)
        val player = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!.stateBoard
        assertFalse(player.cards.any { it.ownerId == host.id })
        assertEquals(listOf("bag", "system"), player.cards.single { it.id == "PLAYER" }.partition.fields.map { it.key })
        val npc = player.cards.single { it.ownerId == a.id }.partition
        assertEquals(listOf("carry", "clothes"), npc.fields.map { it.key })
        assertTrue(npc.fields.all { it.acl.visibleTo == null })
        assertEquals(2, npc.hiddenFieldCount)
        val director = snapshots.observeRoomSnapshot(id, StoryReader.Director).first()!!.stateBoard
        assertEquals(listOf(a.id, "PLAYER", "GM"), director.cards.single { it.ownerId == a.id }.partition.fields.single { it.key == "carry" }.acl.visibleTo)
        assertEquals(listOf("GM"), director.cards.single { it.ownerId == a.id }.partition.fields.single { it.key == "hidden" }.acl.visibleTo)
        val access = StoryAccessPolicy(db)
        val projection = StoryStateProjection(db)
        suspend fun prompt(speaker: StoryReader, audience: List<String>?, settlement: Boolean = false, publicOnly: Boolean = false) =
            projection.format(access.openScope(id, speaker, speaker, audience), hostSettlement = settlement,
                publicOnly = publicOnly, ownActorSecrets = speaker is StoryReader.Character && audience == null)
        val owner = StoryReader.Character(a.id)
        val other = StoryReader.Character(b.id)
        assertTrue("甲私密物品内容" in prompt(StoryReader.Gm, null, settlement = true))
        assertTrue("甲私密物品内容" in prompt(owner, listOf("PLAYER", a.id)))
        assertFalse("只有甲知道的约定" in prompt(owner, listOf("PLAYER", a.id)))
        assertTrue("只有甲知道的约定" in prompt(owner, null))
        assertFalse("甲私密物品内容" in prompt(other, listOf("PLAYER", b.id)))
        assertFalse("甲私密物品内容" in prompt(owner, listOf("PLAYER", a.id, b.id)))
        assertFalse("甲私密物品内容" in prompt(other, listOf("PLAYER", a.id, b.id)))
        assertFalse("甲私密物品内容" in prompt(owner, null, publicOnly = true))
        assertEquals("COMPLETED", engine.triggerActorTurn(id, a.id).status)
        assertEquals("COMPLETED", engine.triggerActorTurn(id, b.id).status)
        val late = manager.addParticipant(id, actor("晚到"))
        assertEquals("COMPLETED", engine.triggerActorTurn(id, late.id).status)
    }

    @Test fun `玩家不能手动新增编辑删除或重排状态字段`() = runBlocking<Unit> {
        val id = room().sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val before = rooms.getRoom(id)
        val shared = StoryStateTarget.Shared
        val player = StoryReader.Player
        val edits = listOf<suspend () -> Unit>(
            { engine.addManualStateField(id, shared, StateField("road", "道路", "text"), StoryStateFieldVisibility.PUBLIC, player) },
            { engine.updateManualStateField(id, shared, "road", "道路", JsonPrimitive("小径"), null, null, null, player) },
            { engine.deleteManualStateField(id, shared, "road", player) },
            { engine.reorderOrMoveManualStateField(id, shared, "road", shared, 0, null, player) },
            { engine.updateManualStateFieldVisibility(id, shared, "road", shared, StoryStateFieldVisibility.PUBLIC, player) },
        )
        for (edit in edits) {
            val failure = runCatching { edit() }.exceptionOrNull()
            assertEquals("仅导演模式支持管理状态字段", failure?.message)
            assertEquals(before, rooms.getRoom(id))
        }
        assertTrue(runCatching {
            engine.addManualStateField(id, shared, StateField("road", "道路", "text"),
                StoryStateFieldVisibility.PUBLIC, StoryReader.Director)
        }.exceptionOrNull()?.message.orEmpty().contains("未启用导演模式"))
    }

    @Test fun `字段编辑独立锚定并在提示中标记手动值`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("手动状态", listOf(actor("甲")), opening = "开场",
            perspective = StoryPerspective.DIRECTOR,
            initialState = StoryInitialStateDraft(sharedFields = listOf(
                StateField("bag", "库存", "list", JsonArray(listOf(JsonPrimitive("地图")))),
                StateField("name", "称呼", "text", JsonPrimitive("旧称呼")),
            ))))
        val id = room.sessionId
        val initial = artifacts.getStateVersion(id, room.activeHeadMessageId!!)
        val engine = StoryRoomOrchestrator(db, gateway)
        val store = StoryRunStore(db, StoryAccessPolicy(db)) { 20L }
        val shared = StoryStateTarget.Shared
        val player = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
        val director = StoryReader.Director
        val added = engine.addManualStateField(id, shared, StateField("hp", "生命", "meter",
            Json.parseToJsonElement("""{"current":5,"max":10}"""), " 点 "), StoryStateFieldVisibility.PUBLIC, director)
        val addedBoard = checkNotNull(added.decodeBoard())
        val hp = addedBoard.shared.board.fields.last()
        val fieldId = addedBoard.shared.stableId(hp.key)
        assertEquals("点", hp.unit)
        assertEquals(room.activeHeadMessageId, rooms.getMessage(id, added.anchorMessageId)?.parentMessageId)
        assertEquals(initial, artifacts.getStateVersion(id, room.activeHeadMessageId!!))
        assertFalse(StoryRoomSnapshotService(db).observeRoomSnapshot(id, director).first()!!.hasStoryTurns)
        manager.updateDraftOpening(id, "新开场")
        assertEquals("新开场", rooms.getMessage(id, room.activeHeadMessageId!!)?.content)

        val bag = engine.updateManualStateField(id, shared, "bag", " 我的库存 ",
            JsonArray(listOf(JsonPrimitive("手电"), JsonPrimitive("地图"))), " ", null, null, director)
        val moved = engine.updateManualStateField(id, shared, fieldId, " 体力 ",
            Json.parseToJsonElement("""{"current":"14","max":"20"}"""), "次", player,
            StoryStateFieldVisibility.GM_ONLY, director, destIndex = 0)
        assertEquals(bag.anchorMessageId, rooms.getMessage(id, moved.anchorMessageId)?.parentMessageId)
        assertNull(rooms.getMessage(id, moved.anchorMessageId)?.visibleToJson)
        engine.updateManualStateField(id, shared, "name", "称呼", JsonPrimitive("手改称呼"), null, null, null, director)

        val access = StoryAccessPolicy(db)
        val scope = access.openScope(id, director, StoryReader.Player)
        val board = store.boardFor(scope)
        val card = board.cards.single { it.id == STORY_PLAYER_CARD_ID }.toPartition()
        val edited = card.board.fields.single()
        assertEquals(fieldId, card.stableId(edited.key))
        assertEquals("体力", edited.label)
        assertEquals("次", edited.unit)
        assertEquals(Json.parseToJsonElement("""{"current":14,"max":20}"""), edited.value)
        assertEquals(listOf("GM"), card.acl(edited.key).visibleTo)
        assertEquals(listOf(edited.key), card.board.manualKeys)
        assertEquals(moved.decodeBoard()?.revision, card.board.manualRevisions[edited.key])
        val inventory = board.shared.board.fields.first()
        assertEquals("我的库存", inventory.label)
        assertNull(inventory.unit)
        assertEquals(bag.decodeBoard()?.revision, board.shared.board.manualRevisions[inventory.key])
        val prompt = StoryStateProjection(db).format(scope, hostSettlement = true)
        assertTrue(prompt.contains("手动修改值优先"))
        assertTrue(prompt.contains(""""manual":true"""))
        assertTrue(prompt.contains("手改称呼"))
        assertTrue(prompt.contains("手电"))
        val beforeInvalid = rooms.getRoom(id)
        for (invalid in listOf(JsonNull, JsonPrimitive("错误"), Json.parseToJsonElement("""{"current":25,"max":20}"""))) {
            assertTrue(runCatching { engine.updateManualStateField(id, player, fieldId, "体力", invalid, "次",
                null, null, director) }.isFailure)
        }
        assertEquals(beforeInvalid, rooms.getRoom(id))
    }

    @Test fun `字段删除分支化并且结算更新保持手动排序`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("状态回放", listOf(actor("主持", true), actor("甲")),
            perspective = StoryPerspective.DIRECTOR, opening = "开场",
            initialState = StoryInitialStateDraft(sharedFields = listOf(
                StateField("time", "时间", "number", JsonPrimitive(1)),
                StateField("place", "地点", "text", JsonPrimitive("码头")),
                StateField("clue", "线索", "text", JsonPrimitive("待删除线索")),
            ))))
        val id = room.sessionId
        val shared = StoryStateTarget.Shared
        val director = StoryReader.Director
        val engine = StoryRoomOrchestrator(db, gateway)
        val access = StoryAccessPolicy(db)
        val store = StoryRunStore(db, access) { 20L }
        suspend fun board() = store.boardFor(access.openScope(id, director, StoryReader.Player))
        val added = engine.addManualStateField(id, shared, StateField("flag", "旗帜", "text", JsonPrimitive("待收起")),
            StoryStateFieldVisibility.PUBLIC, director)
        val flagId = checkNotNull(added.decodeBoard()).shared.stableId("flag")
        val sorted = engine.reorderOrMoveManualStateField(id, shared, "place", shared, -4, null, director)
        assertEquals(listOf("place", "time", "clue", flagId), sorted.decodeBoard()?.commitMeta?.partitionOrders?.get("shared"))
        val deleted = engine.deleteManualStateField(id, shared, flagId, director)
        val partition = board().shared
        assertEquals(listOf("place", "time", "clue"), partition.board.fields.map { it.key })
        assertFalse("flag" in partition.fieldAcl || "flag" in partition.fieldIds || "flag" in partition.fieldKeys ||
            "flag" in partition.board.manualKeys || "flag" in partition.board.manualRevisions)
        assertEquals(sorted.anchorMessageId, rooms.getMessage(id, deleted.anchorMessageId)?.parentMessageId)

        gateway.reply = { index, request ->
            val prompt = request.messages.joinToString { it.content }
            assertFalse("待收起" in prompt)
            if (index == 0) tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[
                {"tool":"state_update","arguments":{"target":"shared","operations":[{"key":"time","op":"set","value":2}]}}
            ]}"""))
            else finish("码头钟响。")
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val head = checkNotNull(rooms.getRoom(id)?.activeHeadMessageId)
        val settlement = artifacts.getStateVersion(id, head)
        assertEquals(StoryStateCommitType.HOST_SETTLEMENT, settlement?.decodeBoard()?.commitMeta?.type)
        assertEquals(listOf("place", "time", "clue"), board().shared.board.fields.map { it.key })
        assertEquals(JsonPrimitive(2), board().shared.board.fields[1].value)

        engine.switchBranchHead(id, sorted.anchorMessageId)
        assertEquals(listOf("place", "time", "clue", "flag"), board().shared.board.fields.map { it.key })
        engine.switchBranchHead(id, head)
        assertEquals(listOf("place", "time", "clue"), board().shared.board.fields.map { it.key })
        engine.deleteManualStateField(id, shared, "clue", director)
        assertEquals(settlement, artifacts.getStateVersion(id, head))
    }

    @Test fun `跨区拖放原位插入并在删除后继续保护历史私密字段`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("拖放", listOf(actor("甲"), actor("乙")), opening = "开场",
            perspective = StoryPerspective.DIRECTOR, initialState = StoryInitialStateDraft(
                sharedFields = listOf(StateField("bag", "旧背包", "text", JsonPrimitive("需隐藏的原公开内容"))),
                playerFields = listOf(StateField("gear", "装备", "text", JsonPrimitive("刀")),
                    StateField("coins", "钱袋", "number", JsonPrimitive(3))),
            )))
        val id = room.sessionId
        val (first, other) = rooms.getParticipants(id)
        val shared = StoryStateTarget.Shared
        val player = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
        val director = StoryReader.Director
        val engine = StoryRoomOrchestrator(db, gateway)
        val access = StoryAccessPolicy(db)
        val store = StoryRunStore(db, access) { 20L }
        suspend fun board() = store.boardFor(access.openScope(id, director, StoryReader.Player))
        val earlier = message(id, "旧支线", room.activeHeadMessageId, makeHead = false)
        val moved = engine.reorderOrMoveManualStateField(id, shared, "bag", player, 1, null, director)
        val playerPartition = board().cards.single { it.id == STORY_PLAYER_CARD_ID }.toPartition()
        assertEquals(listOf("gear", "bag", "coins"), playerPartition.board.fields.map { it.key })
        assertEquals(listOf("PLAYER", "GM"), playerPartition.acl("bag").visibleTo)
        assertEquals(playerPartition.board.fields.map { playerPartition.stableId(it.key) },
            moved.decodeBoard()?.commitMeta?.partitionOrders?.get("PLAYER"))
        val actor = StoryStateTarget.Card(first.id)
        engine.reorderOrMoveManualStateField(id, player, "bag", actor, Int.MAX_VALUE, null, director)
        val ownerBoard = board().cards.single { it.id == first.id }.toPartition()
        assertEquals(listOf(first.id, "PLAYER", "GM"), ownerBoard.acl("bag").visibleTo)
        val added = engine.addManualStateField(id, StoryStateTarget.Card(other.id), StateField("bag", "同名", "text"),
            StoryStateFieldVisibility.ACTOR_PLAYER, director)
        val otherField = checkNotNull(added.decodeBoard()).cards.single { it.id == other.id }.toPartition().stableId("bag")
        val before = rooms.getRoom(id)
        assertTrue(runCatching {
            engine.reorderOrMoveManualStateField(id, StoryStateTarget.Card(other.id), otherField, actor, 0, null, director)
        }.exceptionOrNull()?.message.orEmpty().contains("同名同可见域"))
        assertEquals(before, rooms.getRoom(id))

        val deleted = engine.deleteManualStateField(id, actor, "bag", director)
        assertFalse(board().cards.single { it.id == first.id }.board.fields.any { it.key == "bag" })
        engine.switchBranchHead(id, earlier.id)
        val restored = board()
        assertTrue(restored.shared.board.fields.isEmpty())
        assertEquals(JsonPrimitive("需隐藏的原公开内容"), restored.cards.single { it.id == first.id }.board.fields.single().value)
        val unrelated = StoryReader.Character(other.id)
        assertFalse(StoryStateProjection(db).format(access.openScope(id, unrelated, unrelated), ownActorSecrets = true)
            .contains("需隐藏的原公开内容"))
        engine.switchBranchHead(id, deleted.anchorMessageId)
        assertFalse(board().cards.single { it.id == first.id }.board.fields.any { it.key == "bag" })
    }

    @Test fun `玩家迁移在回溯后仍收窄且导演可显式恢复公开`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("老房", listOf(actor("甲")), opening = "开场",
            perspective = StoryPerspective.DIRECTOR,
            initialState = StoryInitialStateDraft(sharedFields = listOf(StateField("inventory", "库存", "text", JsonPrimitive("旧公开库存"))))))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.injectNarration(id, "旧分支")
        val old = requireNotNull(rooms.getRoom(id)?.activeHeadMessageId)
        val branch = message(id, "平行分支", room.activeHeadMessageId, makeHead = false)
        val before = rooms.getRoom(id)!!
        assertTrue(runCatching { engine.moveSharedFieldsToPlayer(id, listOf("inventory", "不存在"), StoryReader.Player) }.isFailure)
        assertEquals(before, rooms.getRoom(id))
        val version = engine.moveSharedFieldsToPlayer(id, listOf("inventory"), StoryReader.Player)
        assertEquals(StoryStateCommitType.MANUAL_MIGRATION, version.decodeBoard()?.commitMeta?.type)
        assertEquals(before.policyRevision + 1, rooms.getRoom(id)?.policyRevision)
        val access = StoryAccessPolicy(db)
        val actorId = rooms.getParticipants(id).single().id
        suspend fun actorPrompt() = StoryStateProjection(db).format(
            access.openScope(id, StoryReader.Character(actorId), StoryReader.Character(actorId)), ownActorSecrets = true,
        )
        suspend fun playerBoard() = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!.stateBoard
        for (head in listOf(old, branch.id, requireNotNull(room.activeHeadMessageId))) {
            engine.switchBranchHead(id, head)
            assertFalse("旧公开库存" in actorPrompt())
            assertTrue(playerBoard().shared.fields.isEmpty())
            assertEquals("inventory", playerBoard().cards.single { it.id == "PLAYER" }.partition.fields.single().id)
        }
        engine.updateManualStateFieldVisibility(id, StoryStateTarget.Card("PLAYER"), "inventory",
            StoryStateTarget.Shared, StoryStateFieldVisibility.PUBLIC, StoryReader.Director)
        assertTrue("旧公开库存" in actorPrompt())
        engine.switchBranchHead(id, branch.id)
        assertTrue("旧公开库存" in actorPrompt())
    }

    @Test fun `玩家收窄角色公开字段后历史分支保留字段值与授权`() = runBlocking<Unit> {
        val initialFields = listOf(
            StateField("coat", "灰色旧披风", "number", JsonPrimitive(2), "件"),
            StateField("owner_secret", "角色独知", "text", JsonPrimitive("角色秘密正文")),
            StateField("host_secret", "主持独知", "text", JsonPrimitive("主持秘密正文")),
        )
        val draft = StoryInitialStateCardDraft(participantIndex = 0, fields = initialFields,
            fieldVisibility = mapOf("coat" to StoryStateFieldVisibility.PUBLIC,
                "owner_secret" to StoryStateFieldVisibility.ACTOR_SECRET, "host_secret" to StoryStateFieldVisibility.GM_ONLY))
        val room = manager.createRoom(StoryRoomDraft("旧角色卡", listOf(actor("甲"), actor("乙")), opening = "开场",
            spoilerLocked = true, initialState = StoryInitialStateDraft(cards = listOf(draft))))
        val id = room.sessionId
        val (owner, other) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val access = StoryAccessPolicy(db)
        val store = StoryRunStore(db, access) { 1L }
        suspend fun board() = store.boardFor(access.openScope(id, StoryReader.Player, StoryReader.Player))
        suspend fun otherPrompt() = StoryStateProjection(db).format(
            access.openScope(id, StoryReader.Character(other.id), StoryReader.Character(other.id)), ownActorSecrets = true,
        )
        val first = board().cards.single { it.id == owner.id }.toPartition()
        val before = rooms.getRoom(id)
        val parallel = message(id, "旧分支", room.activeHeadMessageId, makeHead = false)
        assertTrue("灰色旧披风" in otherPrompt())
        for (unavailable in listOf("missing", first.stableId("owner_secret"), first.stableId("host_secret"))) {
            assertTrue(runCatching {
                engine.narrowNpcPublicFieldsToActorPlayer(id, owner.id, listOf("coat", unavailable), StoryReader.Player)
            }.isFailure)
            assertEquals(before, rooms.getRoom(id))
            assertEquals(PublicStoryField, board().cards.single { it.id == owner.id }.toPartition().acl("coat"))
        }
        val applied = engine.narrowNpcPublicFieldsToActorPlayer(id, owner.id, listOf("coat"), StoryReader.Player)
        assertFalse(listOf("角色秘密正文", "主持秘密正文").any { it in applied.snapshotJson })
        val safe = applied.decodeBoard()!!.cards.single { it.id == owner.id }.toPartition()
        assertEquals(first.board.fields.first(), safe.board.fields.single())
        assertEquals(listOf("PLAYER"), safe.acl("coat").visibleTo)
        assertEquals(first.stableId("coat"), safe.stableId("coat"))
        val rule = board().fieldNarrowing.single()
        assertEquals(PublicStoryField, rule.sourceAcl)
        assertTrue(rule.acl.isActorPlayer(owner.id))
        assertEquals(rule.sourceTarget, rule.destTarget)
        for (head in listOf(parallel.id, requireNotNull(room.activeHeadMessageId), applied.anchorMessageId)) {
            engine.switchBranchHead(id, head)
            assertFalse("灰色旧披风" in otherPrompt())
            val projected = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
                .stateBoard.cards.single { it.id == owner.id }.partition
            assertEquals(listOf("coat"), projected.fields.map { it.id })
            assertEquals(JsonPrimitive(2), projected.fields.single().value)
            assertEquals("件", projected.fields.single().unit)
            assertNull(projected.fields.single().acl.visibleTo)
            assertEquals(2, projected.hiddenFieldCount)
        }
        assertTrue(runCatching {
            engine.updateManualStateFieldVisibility(id, StoryStateTarget.Card(owner.id), "coat",
                StoryStateTarget.Card(owner.id), StoryStateFieldVisibility.PUBLIC, StoryReader.Player)
        }.isFailure)
    }

    @Test fun `同源公开字段移到别的卡后切换分支仍受最新收窄规则约束`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("旧分支", listOf(actor("甲")), opening = "开场",
            perspective = StoryPerspective.DIRECTOR,
            initialState = StoryInitialStateDraft(sharedFields = listOf(StateField("bag", "库存", "text", JsonPrimitive("旧公开值"))))))
        val id = room.sessionId
        val seat = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.injectNarration(id, "分支一")
        val original = requireNotNull(rooms.getRoom(id)?.activeHeadMessageId)
        engine.updateManualStateFieldVisibility(id, StoryStateTarget.Shared, "bag", StoryStateTarget.Card(seat.id),
            StoryStateFieldVisibility.PUBLIC, StoryReader.Director)
        engine.injectNarration(id, "字段归入角色卡的支线")
        val other = requireNotNull(rooms.getRoom(id)?.activeHeadMessageId)
        engine.switchBranchHead(id, original)
        engine.moveSharedFieldsToPlayer(id, listOf("bag"), StoryReader.Player)
        engine.switchBranchHead(id, other)
        val player = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!.stateBoard
        assertTrue(player.cards.single { it.ownerId == seat.id }.partition.fields.isEmpty())
        assertEquals("旧公开值", player.cards.single { it.id == "PLAYER" }.partition.fields.single().value.jsonPrimitive.content)
        engine.updateManualStateFieldVisibility(id, StoryStateTarget.Card("PLAYER"), "bag", StoryStateTarget.Card("PLAYER"),
            StoryStateFieldVisibility.GM_ONLY, StoryReader.Director)
        engine.updateManualStateFieldVisibility(id, StoryStateTarget.Card("PLAYER"), "bag", StoryStateTarget.Card("PLAYER"),
            StoryStateFieldVisibility.PLAYER_PRIVATE, StoryReader.Director)
        engine.switchBranchHead(id, original)
        val actor = StoryReader.Character(seat.id)
        val scope = StoryAccessPolicy(db).openScope(id, actor, actor)
        assertFalse("旧公开值" in StoryStateProjection(db).format(scope, ownActorSecrets = true))
    }

    @Test fun `导演公开旧 ACL 字段后回放保留唯一字段标识`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("旧权限", listOf(actor("甲")), opening = "开场",
            perspective = StoryPerspective.DIRECTOR))
        val id = room.sessionId
        val anchor = requireNotNull(room.activeHeadMessageId)
        val seat = rooms.getParticipants(id).single()
        val original = requireNotNull(artifacts.getStateVersion(id, anchor))
        val board = requireNotNull(original.decodeBoard())
        val legacy = board.copy(shared = StoryBoardPartition(
            board.shared.board.copy(fields = listOf(StateField("clue", "旧线索", "text", JsonPrimitive("待公开线索")))),
            fieldAcl = mapOf("clue" to StoryFieldAcl(StoryVisibility.PUBLIC, listOf(seat.id))),
        ))
        artifacts.updateStateVersion(original.copy(snapshotJson = Json.encodeToString(legacy)))
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.injectNarration(id, "开始剧情")
        engine.updateManualStateFieldVisibility(id, StoryStateTarget.Shared, "clue", StoryStateTarget.Shared,
            StoryStateFieldVisibility.PUBLIC, StoryReader.Director)
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Director).first()!!.stateBoard
        assertEquals("clue", snapshot.shared.fields.single().id)
        assertEquals(StoryVisibility.PUBLIC, snapshot.shared.fields.single().acl.visibility)
    }

    @Test fun `玩家迁移的回执和旧手工写入隔离主持人字段`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("玩家迁移", listOf(actor("甲")), opening = "开场",
            initialState = StoryInitialStateDraft(
                sharedFields = listOf(StateField("bag", "库存", "text", JsonPrimitive("旧公开值"))),
                playerFields = listOf(StateField("bag", "暗线", "text", JsonPrimitive("隐藏内容"))),
                playerFieldVisibility = mapOf("bag" to StoryStateFieldVisibility.GM_ONLY),
            )))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val result = engine.moveSharedFieldsToPlayer(id, listOf("bag"), StoryReader.Player)
        assertFalse("隐藏内容" in result.snapshotJson)
        assertTrue("旧公开值" in result.snapshotJson)
        assertFalse("story-field-" in result.snapshotJson)
        assertTrue(runCatching {
            engine.applyManualStateBoard(id, StoryStateBoardEnvelope(cards = listOf(storyPlayerStateCard())))
        }.isFailure)
        val actual = artifacts.getLatestStateVersion(id)!!.decodeBoard()!!
        assertTrue("隐藏内容" in Json.encodeToString(actual))
        assertFalse(runCatching { engine.applyManualStateBoard(id,
            StoryStateBoardEnvelope(cards = listOf(storyPlayerStateCard().copy(visibility = StoryVisibility.PUBLIC))))
        }.isSuccess)
    }

    @Test fun `手动和自动压缩分别使用后入场角色的可见前缀`() = runBlocking<Unit> {
        for (automatic in listOf(false, true)) {
            gateway.requests.clear()
            val room = manager.createRoom(StoryRoomDraft("视角摘要", listOf(actor("先到"), actor("后到").copy(present = false)),
                opening = "隔离旧事甲", roomConfig = StoryRoomConfig(
                    presenceIsolationEnabled = true, keepRecentMessages = 6, ragTopK = 0, autoCompactionThreshold = 0.5)))
            val id = room.sessionId
            val access = StoryAccessPolicy(db)
            val retrieval = StoryRetrievalService(db)
            val late = rooms.getParticipants(id).last()
            val seed = StoryRoomOrchestrator(db, gateway)
            seed.injectNarration(id, "隔离旧事乙")
            manager.setParticipantPresence(id, late.id, true)
            repeat(9) { seed.injectNarration(id, "入场后剧情第${it}项") }
            val background = if (automatic) StoryPostTurnProcessor(db, this, access, retrieval, StoryGraphService(db), gateway = gateway) else null
            val engine = StoryRoomOrchestrator(db, gateway, postTurnProcessor = background)
            gateway.contextLength = 16_384
            gateway.reply = { _, request ->
                val content = request.messages.last().content
                finish(if ("隔离旧事" in content) "全局隔离旧事摘要" else "角色入场后专属摘要")
            }
            if (automatic) {
                engine.injectNarration(id, "林".repeat(9_000))
                coroutineContext.job.children.toList().joinAll()
            } else assertTrue(engine.compactContextNow(id, StoryReader.Player))
            val character = StoryReader.Character(late.id)
            val scope = access.openScope(id, character, character)
            val summary = requireNotNull(retrieval.findSummary(scope))
            assertEquals("角色入场后专属摘要", summary.text)
            assertEquals(scope.stageMessageIds().dropLast(6), summary.coveredMessageIds)
            val characterRequest = gateway.requests.single { "隔离旧事" !in it.messages.last().content }
            assertTrue("入场后剧情第0项" in characterRequest.messages.last().content)
            assertFalse("隔离旧事" in characterRequest.messages.last().content)
        }
    }

    @Test fun `公开点名经一次纠偏后前置角色而独处与顺延先结算再旁白`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("苏晚"),
        ), scheduling = StoryScheduling.GM_LED, maxAutoReplies = 2,
            roomConfig = StoryRoomConfig(quickChoicesEnabled = true))).sessionId
        val stageOrder = mutableListOf<String>()
        var skipReason = ""
        var settleExploration = false
        gateway.reply = { _, request ->
            val instruction = request.messages.first().content
            when {
                "幕后规划" in instruction -> {
                    val correction = request.messages.any { "规划纠偏" in it.content && "苏晚" in it.content }
                    stageOrder += if (correction) "纠偏" else "规划"
                    tools(ProtocolToolCall("plan", "propose_next_speakers",
                        """{"steps":[{"participant_id":"NARRATOR","audience":"PUBLIC"}],"skip_present_reason":"$skipReason"}"""))
                }
                "幕后结算" in instruction -> {
                    stageOrder += "结算"
                    val actions = if (settleExploration) """[
                        {"tool":"state_define","arguments":{"target":"shared","title":"场景","fields":[
                            {"key":"lamp","label":"壁灯","type":"text","value":"已点亮"}]}},
                        {"tool":"propose_player_choices","arguments":{"choices":["查看壁灯","离开门厅"]}}
                    ]""" else "[]"
                    tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":$actions}"""))
                }
                "公开旁白阶段" in instruction -> {
                    stageOrder += "旁白"
                    finish("光照进门厅")
                }
                else -> {
                    stageOrder += "角色"
                    finish("苏晚抬手示意")
                }
            }
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "苏晚，门能打开吗？").status)
        assertEquals(listOf("规划", "纠偏", "角色", "结算", "旁白"), stageOrder)
        val planningTrace = AppDiagnostics.readEvents(sessionId = id).filter { it.fieldText("stage") == "HOST_PLANNING" }
        assertTrue(planningTrace.any { it.fieldText("reasonCode") == "PRESENT_INTERACTION_UNSCHEDULED" })
        val outcome = planningTrace.single { it.event == "theater.host_outcome" }
        assertEquals("FALLBACK_CHARACTER", outcome.fieldText("outcome"))
        assertEquals("2", outcome.fieldText("requests"))
        assertEquals("1", outcome.fieldText("repairs"))
        stageOrder.clear()
        assertEquals("COMPLETED", engine.continueStory(id).status)
        assertEquals(listOf("规划", "结算", "旁白"), stageOrder)
        stageOrder.clear()
        settleExploration = true
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "独自沿着门厅探索").status)
        assertEquals(listOf("规划", "结算", "旁白"), stageOrder)
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals(JsonPrimitive("已点亮"), snapshot.stateBoard.shared.fields.single().value)
        assertEquals(listOf("查看壁灯", "离开门厅"), snapshot.quickChoices)
        settleExploration = false
        stageOrder.clear()
        skipReason = "对方昏迷，无法回应"
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "「你还好吗？」").status)
        assertEquals(listOf("规划", "结算", "旁白"), stageOrder)
    }

    @Test fun `同步公开分轨补位读取原始意图且私聊对象只留在私聊轨`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("苏晚"), actor("老赵"),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        val (publicActor, privateActor) = rooms.getParticipants(id).filter { it.kind == "CHARACTER" }
        val secret = "老赵，蓝纹密匣藏在码头底下"
        val stages = mutableListOf<String>()
        gateway.reply = { _, request ->
            val instruction = request.messages.first().content
            when {
                "扩写为主角" in instruction -> finish("我站在门厅，轻轻抬头")
                "幕后规划" in instruction -> {
                    assertTrue(request.messages.none { secret in it.content })
                    stages += "规划"
                    if (stages.count { it == "规划" } > 1) {
                        val receipt = request.messages.last().content
                        assertTrue("苏晚" in receipt && "老赵" !in receipt)
                    }
                    tools(ProtocolToolCall("plan", "propose_next_speakers",
                        """{"steps":[{"participant_id":"NARRATOR","audience":"PUBLIC"}]}"""))
                }
                "幕后结算" in instruction -> {
                    assertTrue(request.messages.none { secret in it.content })
                    stages += "结算"
                    tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                }
                "公开旁白阶段" in instruction -> {
                    stages += "旁白"
                    finish("门厅里的光线渐暗")
                }
                else -> {
                    val privateReply = request.messages.any { secret in it.content }
                    stages += if (privateReply) "私聊" else "公开角色"
                    finish(if (privateReply) "已记下密匣去向" else "可以通过")
                }
            }
        }
        val run = StoryRoomOrchestrator(db, gateway).sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "问苏晚这里能否通行", expandIntent = true),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, secret, audience = listOf(privateActor.id)),
        ))
        assertEquals("COMPLETED", run.status)
        assertEquals(listOf("私聊", "规划", "规划", "公开角色", "结算", "旁白"), stages)
        val replies = rooms.getMessages(id).filter { it.storyAuthorKind == "CHARACTER" }
        assertEquals(publicActor.id, replies.single { it.visibleToJson == null }.storyParticipantId)
        assertEquals(privateActor.id, replies.single { it.visibleToJson != null }.storyParticipantId)
    }

    @Test fun `预算为一时空规划和单次纠偏失败均只补首个点名角色并结算`() = runBlocking<Unit> {
        for (submitNarrator in listOf(false, true)) {
            gateway.requests.clear()
            val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
                StoryParticipantDraft.host(), actor("苏晚"), actor("老赵"),
            ), scheduling = StoryScheduling.GM_LED, maxAutoReplies = 1)).sessionId
            var planningRequests = 0
            gateway.reply = { _, request ->
                when {
                    request.tools.any { it.function.name == "propose_next_speakers" } -> {
                        planningRequests++
                        when {
                            !submitNarrator -> finish("规划未提交")
                            planningRequests == 1 -> tools(ProtocolToolCall("plan", "propose_next_speakers",
                                """{"steps":[{"participant_id":"NARRATOR","audience":"PUBLIC"}]}"""))
                            else -> {
                                assertEquals(2, planningRequests)
                                tools(ProtocolToolCall("invalid", "propose_next_speakers", """{"steps":[]}"""))
                            }
                        }
                    }
                    request.tools.any { it.function.name == "submit_host_settlement" } ->
                        tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                    else -> finish("老赵应了一声")
                }
            }
            val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "老赵、苏晚，请过来")
            assertEquals("COMPLETED", run.status)
            val cast = rooms.getParticipants(id)
            val replies = artifacts.getRunCommits(id, run.id).mapNotNull { rooms.getMessage(id, it.messageId) }
            assertEquals(listOf("PLAYER", "CHARACTER"), replies.map { it.storyAuthorKind })
            assertEquals(cast.single { it.displayName == "老赵" }.id, replies.last().storyParticipantId)
            assertEquals(if (submitNarrator) 4 else 3, gateway.requests.size)
        }
    }

    @Test fun `主持持续调用工具达到请求预算后回到公开旁白且不提交暗骰`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("向导"),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        var planningRequests = 0
        gateway.reply = { _, request ->
            if ("幕后规划" in request.messages.first().content) {
                planningRequests++
                tools(ProtocolToolCall("roll", "roll_dice", """{"expression":"1d20+$planningRequests"}"""))
            } else finish("门厅亮起灯火")
        }
        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "看看四周")
        assertEquals("主持请求次数 $planningRequests", "COMPLETED", run.status)
        assertEquals(6, planningRequests)
        val messages = rooms.getMessages(id)
        assertTrue(messages.any { it.storyAuthorKind == "NARRATOR" && it.content == "门厅亮起灯火" })
        assertFalse(messages.any { it.storyAuthorKind == "GM" || artifacts.getDiceRolls(id, it.id).isNotEmpty() })
    }

    @Test fun `第六次规划请求的入场与计划生效且终结后的工具不执行`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("向导").copy(present = false),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        var planningRequests = 0
        gateway.reply = { _, request ->
            val guidance = request.messages.first().content
            when {
                "幕后规划" in guidance -> {
                    assertFalse(request.messages.any { "调用 state_update" in it.content || "可用 state_get" in it.content })
                    planningRequests++
                    emit(StoryLlmEvent.TextDelta("幕后草稿".repeat(2_800)))
                    if (planningRequests < 6) {
                        tools(ProtocolToolCall("roll", "roll_dice", """{"expression":"1d20+$planningRequests"}"""))
                    } else tools(
                        ProtocolToolCall("entry", "set_actor_presence", """{"participant_id":"${npc.id}","presence":"PRESENT"}"""),
                        ProtocolToolCall("plan", "propose_next_speakers",
                            """{"steps":[{"participant_id":"${npc.id}","audience":"PUBLIC","visible_to":null}]}"""),
                        ProtocolToolCall("leave", "set_actor_presence", """{"participant_id":"${npc.id}","presence":"ABSENT"}"""),
                    )
                }
                "幕后结算" in guidance -> finish("结算正文不可见")
                else -> {
                    assertFalse(request.messages.any { "幕后草稿" in it.content })
                    finish("向导返回门厅")
                }
            }
        }
        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "请向导过来")
        assertEquals("COMPLETED", run.status)
        assertEquals(6, planningRequests)
        assertEquals("PRESENT", rooms.getParticipants(id).single { it.id == npc.id }.presence)
        assertTrue(rooms.getMessages(id).any { it.storyParticipantId == npc.id && it.content == "向导返回门厅" })
    }

    @Test fun `规划响应包含多个方案时整批拒绝且允许下一轮修正`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("向导"),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        val plan = ProtocolToolCall("plan", "propose_next_speakers",
            """{"steps":[{"participant_id":"NARRATOR","audience":"PUBLIC"}]}""")
        gateway.reply = { index, request ->
            when (index) {
                0 -> tools(die(secret = true), plan, plan.copy(id = "duplicate"))
                1 -> {
                    val receipts = request.messages.filter { it.role == "tool" }
                    assertEquals(3, receipts.size)
                    assertTrue(receipts.all { "MULTIPLE_PLANS" in it.content })
                    tools(plan)
                }
                2 -> tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                else -> finish("脚步声从门外传来")
            }
        }
        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "继续")
        assertEquals("COMPLETED", run.status)
        assertEquals(4, gateway.requests.size)
        assertFalse(rooms.getMessages(id).any { it.storyAuthorKind == "GM" })
    }

    @Test fun `规划暗骰重放连续两轮无进展后丢弃暗骰与在场变更`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("向导"),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        gateway.reply = { _, request ->
            if ("幕后规划" in request.messages.first().content) tools(
                die(secret = true),
                ProtocolToolCall("leave", "set_actor_presence", """{"participant_id":"${npc.id}","presence":"ABSENT"}"""),
            ) else if ("幕后结算" in request.messages.first().content) {
                tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
            } else finish("风吹过门厅")
        }
        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "继续")
        assertEquals("COMPLETED", run.status)
        assertEquals(5, gateway.requests.size)
        assertEquals("PRESENT", rooms.getParticipants(id).single { it.id == npc.id }.presence)
        assertFalse(rooms.getMessages(id).any { it.storyAuthorKind == "GM" })
    }

    @Test fun `结算无工具只纠偏一次并可提交有效状态`() = runBlocking<Unit> {
        for (recover in listOf(true, false)) {
            gateway.requests.clear()
            val id = room(cast = listOf(StoryParticipantDraft.host(), actor("向导"))).sessionId
            val body = "模型误写的结算正文"
            gateway.reply = { index, request ->
                when (index) {
                    0 -> finish(body)
                    1 -> {
                        assertTrue(request.tools.any { it.function.name == "submit_host_settlement" })
                        assertTrue("严禁输出正文" in request.messages.first().content)
                        assertTrue(request.messages.none { body in it.content })
                        if (recover) tools(define()) else finish(body)
                    }
                    2 -> {
                        assertTrue(request.tools.isEmpty())
                        assertEquals(recover, request.messages.any { "旗帜" in it.content })
                        finish("钟声远去")
                    }
                    else -> error("空工具纠偏超限")
                }
            }
            assertEquals("COMPLETED", StoryRoomOrchestrator(db, gateway).triggerNarratorAdvance(id).status)
            assertEquals(3, gateway.requests.size)
            assertEquals(recover, artifacts.getStateVersions(id).any { it.source == "TURN" })
        }
    }

    @Test fun `规划召回仅补记本回合公开玩家输入的见证`() = runBlocking<Unit> {
        for (sync in listOf(false, true)) {
            val id = manager.createRoom(StoryRoomDraft("召回", listOf(
                StoryParticipantDraft.host(), actor("守卫"), actor("信使").copy(present = false),
            ), opening = "城门外", scheduling = StoryScheduling.GM_LED,
                roomConfig = StoryRoomConfig(presenceIsolationEnabled = true))).sessionId
            val (gm, guard, courier) = rooms.getParticipants(id)
            val engine = StoryRoomOrchestrator(db, gateway)
            val old = "他离场时的旧公开对话"
            val trigger = "我拨通信使的电话"
            val secret = "专门给守卫的密语"
            engine.sendNarratorMessage(id, old)
            gateway.reply = { _, request ->
                when {
                    request.tools.any { it.function.name == "propose_next_speakers" } -> {
                        val plan = ProtocolToolCall("plan", "propose_next_speakers",
                            """{"steps":[{"participant_id":"${courier.id}","audience":"PUBLIC"}]}""")
                        tools(ProtocolToolCall("entry", "set_actor_presence",
                            """{"participant_id":"${courier.id}","presence":"PRESENT"}"""), plan)
                    }
                    request.tools.any { it.function.name == "submit_host_settlement" } ->
                        tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                    else -> {
                        val prompt = request.messages.joinToString { it.content }
                        if ("以 信使 的身份" in prompt) {
                            assertTrue(trigger in prompt)
                            assertFalse(old in prompt)
                            assertFalse(secret in prompt)
                            finish("接通了")
                        } else {
                            finish(if (secret in prompt) "守卫收起纸条" else "窗外起风")
                        }
                    }
                }
            }
            val run = if (sync) engine.sendSyncTurn(id, listOf(
                StorySyncActionInput(StorySyncActionChannel.PRIVATE, secret, listOf(guard.id)),
                StorySyncActionInput(StorySyncActionChannel.PUBLIC, trigger),
            )) else engine.sendPlayerMessage(id, trigger)
            assertEquals("COMPLETED", run.status)
            val rows = rooms.getMessages(id)
            assertTrue(rows.any { it.storyParticipantId == courier.id && it.content == "接通了" })
            val access = StoryAccessPolicy(db)
            val reader = StoryReader.Character(courier.id)
            val castScope = access.openScope(id, reader, reader)
            suspend fun witnesses(content: String): Set<String> {
                val row = rows.single { it.content == content }
                val snapshot = artifacts.getWindowArtifacts(id, "PRESENCE_SNAPSHOT", listOf(row.id)).single()
                return StoryPresenceWitnesses.decode(snapshot.payloadJson).forBranch(castScope.activeAncestorIds)
            }
            assertEquals(setOf(gm.id, guard.id, courier.id), witnesses(trigger))
            assertFalse(courier.id in witnesses(old))
            if (sync) {
                assertFalse(courier.id in witnesses(secret))
            } else {
                val input = rows.single { it.content == trigger }
                engine.switchBranchHead(id, input.id)
                assertEquals("ABSENT", rooms.getParticipants(id).single { it.id == courier.id }.presence)
                manager.setParticipantPresence(id, courier.id, present = true)
                val alternative = access.openScope(id, reader, reader)
                assertFalse(alternative.knows(input))
                assertFalse(input.id in alternative.stageMessageIds())
            }
        }
    }

    @Test fun `普通结算校验失败后修正并在终结请求中提交`() = runBlocking<Unit> {
        val id = room(cast = listOf(StoryParticipantDraft.host(), actor("向导"))).sessionId
        val actions = """{"tool":"state_define","arguments":${define().arguments}}"""
        val invalid = """{"tool":"state_remove","arguments":{"target":"shared","key":"missing"}}"""
        fun submit(actions: String) = ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[$actions]}""")
        gateway.reply = { index, request ->
            when (index) {
                0 -> tools(submit("$actions,$invalid"))
                1 -> {
                    assertTrue("/actions/1" in request.messages.last().content)
                    assertFalse(rooms.getMessages(id).any { it.storyAuthorKind == "GM" })
                    tools(submit(actions))
                }
                else -> {
                    assertTrue(request.tools.isEmpty())
                    assertTrue(request.messages.any { "旗帜" in it.content })
                    finish("微风从走廊拂过")
                }
            }
        }
        assertEquals("COMPLETED", StoryRoomOrchestrator(db, gateway).triggerNarratorAdvance(id).status)
        assertEquals(3, gateway.requests.size)
        assertNotNull(artifacts.getStateVersion(id, rooms.getRoom(id)!!.activeHeadMessageId!!))
    }

    @Test fun `普通结算的旧工具批次没有合法动作时继续旁白`() = runBlocking<Unit> {
        val id = room(cast = listOf(StoryParticipantDraft.host(), actor("向导"))).sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { _, request ->
            if ("幕后结算" in request.messages.first().content) tools(
                ProtocolToolCall("read", "state_get", """{"target":"shared"}"""),
                ProtocolToolCall("missing", "state_remove", """{"target":"shared","key":"missing"}"""),
            ) else {
                assertFalse(request.messages.any { "旗帜" in it.content })
                finish("钟声仍在回荡")
            }
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        assertEquals(3, gateway.requests.size)
        assertTrue(artifacts.getStateVersions(id).none { it.source == "TURN" })
    }

    @Test fun `双轨结算首轮拒绝整批并在末轮按顺序提交合法动作`() = runBlocking<Unit> {
        for (bundled in listOf(true, false)) {
            AppDiagnostics.initialize(assets.newFolder())
            val id = room(cast = listOf(StoryParticipantDraft.host(), actor("向导"))).sessionId
            val definition = define()
            val bad = ProtocolToolCall("bad", "propose_player_choices", """{"choices":["返回"]}""")
            val update = ProtocolToolCall("update", "state_update", """{"target":"SHARED","title":null,
                "operations":[{"key":"flag","op":"set","value":"旗帜已升起","label":null}]}""")
            val actions = listOf(definition, bad, update)
            val bundle = ProtocolToolCall("settlement", "submit_host_settlement", buildJsonObject {
                put("narration_cue", "窗扇轻响")
                putJsonArray("actions") { actions.forEach { call -> add(buildJsonObject {
                    put("tool", call.name)
                    put("arguments", Json.parseToJsonElement(call.arguments))
                }) } }
            }.toString())
            var requests = 0
            gateway.reply = { _, request ->
                if (request.tools.any { it.function.name == "submit_host_settlement" }) {
                    requests++
                    assertTrue(artifacts.getStateVersions(id).none { it.source == "TURN" })
                    if (requests == 2) {
                        val correction = request.messages.filter { it.role == "tool" }
                            .single { "INVALID_ARGUMENT" in it.content }
                        assertTrue((if (bundled) "/actions/1/arguments/choices" else "/choices") in correction.content)
                        if (!bundled) assertEquals(2, request.messages.count { "BATCH_REJECTED" in it.content })
                    }
                    if (bundled) tools(bundle) else tools(*actions.toTypedArray())
                } else {
                    if (bundled) assertTrue(request.messages.any { "窗扇轻响" in it.content })
                    finish("风吹过走廊")
                }
            }
            assertEquals("COMPLETED", StoryRoomOrchestrator(db, gateway).triggerNarratorAdvance(id).status)
            assertEquals(2, requests)
            val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
            assertEquals(JsonPrimitive("旗帜已升起"), snapshot.stateBoard.shared.fields.single().value)
            assertTrue(snapshot.quickChoices.isEmpty())
            val outcome = AppDiagnostics.readEvents(sessionId = id).single {
                it.event == "theater.host_outcome" && it.fieldText("stage") == "HOST_SETTLEMENT"
            }
            assertEquals("SETTLEMENT_ACCEPTED", outcome.fieldText("outcome"))
            val partial = AppDiagnostics.readEvents(sessionId = id).single {
                it.event == "theater.host_tool_result" && it.fieldText("acceptedActions") == "2"
            }
            assertEquals("1", partial.fieldText("droppedActions"))
        }
    }

    @Test fun `公开发送触及修正上限与重生成协议失败均有脱敏轨迹`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("向导"),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        var dispatches = 0
        gateway.reply = { _, request ->
            if ("幕后规划" in request.messages.first().content) {
                dispatches++
                emit(StoryLlmEvent.ThinkingDelta("幕后思考私密值"))
                emit(StoryLlmEvent.TextDelta("剧场草稿私密值"))
                tools(
                    ProtocolToolCall("private-provider-id", "roll_dice", """{"expression":"1d99721+$dispatches"}"""),
                    ProtocolToolCall("plan", "propose_next_speakers",
                        """{"steps":[{"participant_id":"private-seat","audience":"PUBLIC"}]}"""),
                )
            } else finish("远处传来钟声")
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "原始玩家输入").status)
        assertEquals(3, dispatches)
        val player = rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }
        gateway.reply = { _, _ -> emit(StoryLlmEvent.Error("原始协议异常内容", protocolViolation = true)) }
        assertEquals("FAILED", engine.regenerateFromPlayerMessage(id, player.id, StoryReader.Player).status)
        val events = AppDiagnostics.readEvents(sessionId = id)
        val hostEvents = events.filter { it.fieldText("stage") == "HOST_PLANNING" }
        val outcomes = hostEvents.filter { it.event == "theater.host_outcome" }
        assertEquals(listOf("FALLBACK_NARRATOR", "FAILED"), outcomes.map { it.fieldText("outcome") })
        assertEquals(listOf("REPAIR_LIMIT", "STREAM_PROTOCOL"), outcomes.map { it.fieldText("reasonCode") })
        assertEquals(listOf("3", "1"), outcomes.map { it.fieldText("requests") })
        assertEquals(listOf("2", "0"), outcomes.map { it.fieldText("repairs") })
        assertEquals(listOf("true", "true", "true", "false", "false"),
            hostEvents.filter { it.event == "theater.host_round" }.map { it.fieldText("completed") })
        val retry = hostEvents.single { it.event == "theater.host_retry" }
        assertEquals("STREAM_PROTOCOL", retry.fieldText("failureCode"))
        assertEquals("1", retry.fieldText("attempt"))
        assertEquals(listOf("PLAYER" to "COMPLETED", "REGENERATE_PLAYER" to "FAILED"), events
            .filter { it.event == "theater.message_operation" }.map { it.fieldText("operation") to it.fieldText("status") })
        val exported = events.joinToString { it.toJsonLine() }
        listOf("private-provider-id", "private-seat", "99721", "原始玩家输入", "幕后思考私密值",
            "剧场草稿私密值", "原始协议异常内容").forEach { assertFalse(it in exported) }
    }

    @Test fun `规划无工具结束时重新核对房间策略且不继续旁白`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("向导"),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        gateway.reply = { _, _ ->
            manager.setParticipantPresence(id, npc.id, false)
            finish("失效的主持草稿")
        }
        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "继续")
        assertEquals("FAILED", run.status)
        assertEquals(1, run.committedSteps)
        assertEquals(1, gateway.requests.size)
        assertFalse(rooms.getMessages(id).any {
            it.storyAuthorKind == "GM" || it.storyAuthorKind == "NARRATOR" && it.content.isNotBlank()
        })
        val outcome = AppDiagnostics.readEvents(sessionId = id).single { it.event == "theater.host_outcome" }
        assertEquals("STALE_RUN", outcome.fieldText("outcome"))
        assertEquals("STALE_RUN", outcome.fieldText("reasonCode"))
    }

    @Test fun `互动纠偏请求期间席位变动不会提交过期计划或兜底`() = runBlocking<Unit> {
        val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
            StoryParticipantDraft.host(), actor("苏晚"),
        ), scheduling = StoryScheduling.GM_LED)).sessionId
        val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        gateway.reply = { index, request ->
            if (index == 1) {
                assertTrue(request.messages.any { "PRESENT_INTERACTION_UNSCHEDULED" in it.content })
                manager.setParticipantPresence(id, npc.id, false)
            }
            tools(ProtocolToolCall("plan", "propose_next_speakers",
                """{"steps":[{"participant_id":"NARRATOR","audience":"PUBLIC"}]}"""))
        }

        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "苏晚，你听得到吗？")
        assertEquals("FAILED", run.status)
        assertEquals(2, gateway.requests.size)
        assertEquals(1, run.committedSteps)
        assertFalse(rooms.getMessages(id).any { it.role == "assistant" && it.content.isNotBlank() })
    }

    @Test fun `私聊分片与拒单续轮只显示和重放正文`() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("苏晚"))).sessionId
        val npc = rooms.getParticipants(id).single()
        val access = StoryAccessPolicy(db)
        val embedded = CopyOnWriteArrayList<String>()
        val processor = StoryPostTurnProcessor(db, this, access, StoryRetrievalService(db), StoryGraphService(db),
            embed = {
                embedded += it
                null
            })
        val engine = StoryRoomOrchestrator(db, gateway, postTurnProcessor = processor)
        gateway.reply = { index, request ->
            when (index) {
                0 -> {
                    val instruction = request.messages.first()
                    assertEquals("system", instruction.role)
                    assertTrue(listOf("私聊受众", "玩家", "苏晚").all { it in instruction.content })
                    assertFalse(request.messages.any { it.role == "assistant" })
                    for (fragment in listOf("[", "私", "聊：陈默", "、苏晚] ", "[苏晚", "]", ": ")) {
                        emit(StoryLlmEvent.TextDelta(fragment))
                        assertEquals("", engine.liveState.value.streamingText)
                    }
                    emit(StoryLlmEvent.TextDelta("我听见了。"))
                    assertEquals("我听见了。", engine.liveState.value.streamingText)
                    tools(ProtocolToolCall("denied", "state_get", """{"target":"PLAYER","key":"秘密"}"""))
                }
                1 -> {
                    assertTrue("STATE_UNAVAILABLE" in request.messages.last().content)
                    assertEquals("我听见了。", request.messages.last { it.role == "assistant" }.content)
                    assertTrue(request.messages.first().content.contains("私聊受众"))
                    emit(StoryLlmEvent.TextDelta("【私聊："))
                    assertEquals("我听见了。", engine.liveState.value.streamingText)
                    emit(StoryLlmEvent.TextDelta("苏晚】【苏晚】：门口有人。"))
                    assertEquals("我听见了。门口有人。", engine.liveState.value.streamingText)
                    emit(StoryLlmEvent.Completed)
                }
                else -> {
                    assertEquals(listOf("我听见了。门口有人。"), request.messages.filter { it.role == "assistant" }.map { it.content })
                    finish("[苏晚]：我记得。")
                }
            }
        }
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "听得见吗？", listOf(npc.id), npc.id).status)
        coroutineContext.job.children.toList().joinAll()
        assertTrue("我听见了。门口有人。" in embedded)
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "还记得吗？", listOf(npc.id), npc.id).status)
        assertEquals(setOf("我听见了。门口有人。", "我记得。"),
            rooms.getMessages(id).filter { it.storyAuthorKind == "CHARACTER" }.map { it.content }.toSet())
    }

    @Test fun `工具续轮保留同一句引号中的私聊标签引用`() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("苏晚"))).sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        val expected = "她问：“【私聊：苏晚】是什么意思？”"
        gateway.reply = { index, _ ->
            if (index == 0) {
                emit(StoryLlmEvent.TextDelta("她问：“"))
                tools(ProtocolToolCall("denied", "state_get", """{"target":"PLAYER","key":"秘密"}"""))
            } else {
                emit(StoryLlmEvent.TextDelta("【私聊：苏晚】是什么意思？”"))
                assertEquals(expected, engine.liveState.value.streamingText)
                emit(StoryLlmEvent.Completed)
            }
        }
        assertEquals("COMPLETED", engine.triggerActorTurn(id, npc.id).status)
        assertEquals(expected, rooms.getMessages(id).single { it.storyAuthorKind == "CHARACTER" }.content)
    }

    @Test fun `公开重说与来回切换分支都采用纯净历史正文`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("苏晚")))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        val oldText = "【私聊：陈默、苏晚】 [苏晚]: 旧分支台词。"
        val old = message(id, oldText, room.activeHeadMessageId, "CHARACTER", npc.id)
        gateway.reply = { index, request ->
            assertFalse(request.messages.first().content.contains("私聊受众为"))
            val assistant = request.messages.filter { it.role == "assistant" }.map { it.content }
            when (index) {
                0 -> {
                    assertTrue(request.messages.first().content.contains("重说"))
                    assertEquals(emptyList<String>(), assistant)
                    finish("[苏晚]: 新分支台词。")
                }
                else -> {
                    assertEquals(listOf(if (index == 1) "旧分支台词。" else "新分支台词。"), assistant)
                    finish("【私聊:苏晚】【苏晚】：后续台词。")
                }
            }
        }
        assertEquals("COMPLETED", engine.rerollMessage(id, old.id, StoryReader.Player).status)
        val replacement = requireNotNull(rooms.getRoom(id)?.activeHeadMessageId)
        assertEquals("新分支台词。", rooms.getMessage(id, replacement)?.content)
        for (head in listOf(old.id, replacement)) {
            assertEquals(head, engine.switchToBranch(id, head).activeHeadMessageId)
            assertEquals("COMPLETED", engine.triggerActorTurn(id, npc.id).status)
            val tip = requireNotNull(rooms.getRoom(id)?.activeHeadMessageId)
            assertEquals("后续台词。", rooms.getMessage(id, tip)?.content)
        }
        assertEquals(oldText, rooms.getMessage(id, old.id)?.content)
    }

    @Test fun `角色和旁白保留状态卡前后的正文且流式预览不清空`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val room = room()
        val id = room.sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { index, _ ->
            val speech = if (index == 0) "“我看看状态卡，再出发。”" else "薄雾漫过码头。"
            val prefix = if (index == 0) "[甲]: " else "【旁白】："
            emit(StoryLlmEvent.TextDelta(prefix + speech))
            emit(StoryLlmEvent.TextDelta("\n\n【状态"))
            assertEquals(speech, engine.liveState.value.streamingText)
            emit(StoryLlmEvent.TextDelta("卡】\n- 生命：100"))
            assertEquals(speech, engine.liveState.value.streamingText)
            emit(StoryLlmEvent.TextDelta("\n\n远处响起钟声。"))
            emit(StoryLlmEvent.Completed)
        }
        assertEquals("COMPLETED", engine.triggerActorTurn(id, npc.id).status)
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val messages = rooms.getMessages(id).filterNot { it.id == room.activeHeadMessageId }
        assertEquals("“我看看状态卡，再出发。”\n\n远处响起钟声。",
            messages.single { it.storyAuthorKind == "CHARACTER" }.content)
        assertEquals("薄雾漫过码头。\n\n远处响起钟声。",
            messages.single { it.storyAuthorKind == "NARRATOR" }.content)
        val outcomes = AppDiagnostics.readEvents(sessionId = id).filter { it.event == "theater.host_outcome" }
        assertEquals(listOf("CHARACTER", "NARRATOR"), outcomes.map { it.fieldText("stage") })
        assertEquals(List(2) { "COMPLETED_PANEL_STRIPPED" }, outcomes.map { it.fieldText("reasonCode") })
    }

    @Test fun `角色和旁白区分空白或思考与纯状态卡`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = room().sessionId
        val originalMessages = rooms.getMessages(id)
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        for (output in listOf("  ", "【状态卡】\n体力：100", "[私聊：甲]")) {
            gateway.reply = { _, _ ->
                emit(StoryLlmEvent.ThinkingDelta("内部思考样本"))
                finish(output)
            }
            assertEquals("FAILED", engine.triggerActorTurn(id, npc.id).status)
            assertEquals("FAILED", engine.triggerNarratorAdvance(id).status)
        }
        assertEquals(originalMessages, rooms.getMessages(id))
        val events = AppDiagnostics.readEvents(sessionId = id)
        assertEquals(listOf("EMPTY_OUTPUT", "EMPTY_OUTPUT", "ONLY_STORY_PANEL", "ONLY_STORY_PANEL", "EMPTY_OUTPUT", "EMPTY_OUTPUT"),
            events.filter { it.event == "theater.host_outcome" }.map { it.fieldText("reasonCode") })
        assertTrue(events.filter { it.event == "theater.host_outcome" }.all { it.fieldText("requests") == "2" })
        assertEquals(12, gateway.requests.size)
        assertFalse(events.any { "内部思考样本" in it.toJsonLine() || "体力" in it.toJsonLine() })
    }

    @Test fun `角色旁白和私聊主持空发言各纠偏一次并提交有效正文`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val actorRoom = room()
        val hostRoom = room(cast = listOf(actor("主持", true)))
        val npc = rooms.getParticipants(actorRoom.sessionId).single()
        val host = rooms.getParticipants(hostRoom.sessionId).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        val operations: List<Triple<String, String, suspend () -> StoryRunEntity>> = listOf(
            Triple("CHARACTER", "") { engine.triggerActorTurn(actorRoom.sessionId, npc.id) },
            Triple("NARRATOR", "【状态卡】\n体力：100") { engine.triggerNarratorAdvance(actorRoom.sessionId) },
            Triple("PRIVATE_HOST", "") { engine.triggerActorTurn(hostRoom.sessionId, host.id, listOf("GM", "PLAYER")) },
        )
        for ((stage, emptyText, run) in operations) {
            val firstRequest = gateway.requests.size
            gateway.reply = { index, request ->
                if (index == firstRequest) {
                    emit(StoryLlmEvent.ThinkingDelta("内部思考"))
                    finish(emptyText)
                } else {
                    assertTrue(request.messages.any { it.role == "system" && "上一轮未输出有效发言正文" in it.content })
                    assertFalse(request.messages.any { "内部思考" in it.content || "体力：100" in it.content })
                    finish("有效发言")
                }
            }
            val result = run()
            assertEquals("COMPLETED", result.status)
            assertEquals(2, gateway.requests.size - firstRequest)
            assertEquals("有效发言", rooms.getMessages(result.sessionId).last().content)
            val events = AppDiagnostics.readEvents(sessionId = result.sessionId)
            val outcome = events.last { it.event == "theater.host_outcome" && it.fieldText("stage") == stage }
            assertEquals("2", outcome.fieldText("requests"))
            assertEquals("COMPLETED", outcome.fieldText("outcome"))
            assertEquals(listOf("1", "2"), events.filter {
                it.event == "theater.host_round" && it.fieldText("stage") == stage
            }.map { it.fieldText("round") })
        }
    }

    @Test fun `主持结算后仅有状态卡的旁白纠偏一次并一并提交结算产物`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("城门", listOf(actor("主持", true)),
            opening = "城门紧闭", roomConfig = StoryRoomConfig(quickChoicesEnabled = true)))
        val id = room.sessionId
        val narration = "城门上升，守卫吹响号角。"
        val retryInstruction = "上一轮未输出有效发言正文"
        gateway.reply = { index, request ->
            when (index) {
                0 -> {
                    assertTrue(request.tools.any { it.function.name == "submit_host_settlement" })
                    tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[
                        {"tool":"state_define","arguments":${define().arguments}},
                        {"tool":"propose_player_choices","arguments":{"choices":["穿过城门","留在门外"]}}
                    ]}"""))
                }
                1 -> {
                    assertTrue(request.tools.isEmpty())
                    assertTrue(request.messages.none { retryInstruction in it.content })
                    finish("【状态卡】\n体力：100")
                }
                2 -> {
                    assertTrue(request.tools.isEmpty())
                    assertTrue(request.messages.any { it.role == "system" && retryInstruction in it.content })
                    assertEquals(room.activeHeadMessageId, rooms.getRoom(id)?.activeHeadMessageId)
                    finish(narration)
                }
                else -> error("主持结算和旁白纠偏各只能请求一次")
            }
        }

        val run = StoryRoomOrchestrator(db, gateway).triggerNarratorAdvance(id)

        assertEquals(3, gateway.requests.size)
        assertEquals("COMPLETED", run.status)
        val message = rooms.getMessages(id).single { it.id != room.activeHeadMessageId }
        assertEquals("NARRATOR", message.storyAuthorKind)
        assertEquals(narration, message.content)
        assertEquals(message.id, rooms.getRoom(id)?.activeHeadMessageId)
        assertEquals(message.id, artifacts.getRunCommits(id, run.id).single().messageId)
        val version = artifacts.getStateVersions(id).single { it.source == "TURN" }
        assertEquals(message.id, version.anchorMessageId)
        val board = checkNotNull(version.decodeBoard())
        assertEquals(StoryStateCommitType.HOST_SETTLEMENT, board.commitMeta?.type)
        assertEquals(JsonPrimitive("立起"), board.shared.board.fields.single { it.key == "flag" }.value)
        val choices = artifacts.getWindowArtifacts(id, "QUICK_CHOICES", listOf(message.id)).single()
        assertEquals(listOf(StoryQuickChoice("穿过城门"), StoryQuickChoice("留在门外")),
            StoryQuickChoiceCodec.decode(choices.payloadJson))
    }

    @Test fun `已经掷骰或被取消的空发言不会请求纠偏`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = room().sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        val originalHead = rooms.getRoom(id)!!.activeHeadMessageId
        gateway.reply = { index, _ ->
            when (index) {
                0 -> tools(die())
                1 -> finish("")
                else -> error("产生工具副作用后不应请求纠偏")
            }
        }
        assertEquals("FAILED", engine.triggerActorTurn(id, npc.id).status)
        assertEquals(2, gateway.requests.size)
        assertEquals(originalHead, rooms.getRoom(id)!!.activeHeadMessageId)
        val failure = AppDiagnostics.readEvents(sessionId = id).last { it.event == "theater.host_outcome" }
        assertEquals("EMPTY_OUTPUT", failure.fieldText("reasonCode"))
        assertEquals("2", failure.fieldText("requests"))

        val cancelling = CompletableDeferred<Unit>()
        gateway.reply = { _, _ ->
            emit(StoryLlmEvent.Completed)
            cancelling.complete(Unit)
            awaitCancellation()
        }
        val run = async { engine.triggerActorTurn(id, npc.id) }
        withTimeout(5_000) { cancelling.await() }
        engine.cancelActiveRun(id)
        run.join()
        assertEquals(3, gateway.requests.size)
        assertEquals(originalHead, rooms.getRoom(id)!!.activeHeadMessageId)
        val cancelled = AppDiagnostics.readEvents(sessionId = id).last { it.event == "theater.host_outcome" }
        assertEquals("CANCELLED", cancelled.fieldText("reasonCode"))
        assertEquals("1", cancelled.fieldText("requests"))
    }

    @Test fun `空发言后房间策略变化会阻止纠偏请求`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = room().sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { _, _ ->
            val current = checkNotNull(rooms.getRoom(id))
            rooms.updateRoom(current.copy(policyRevision = current.policyRevision + 1))
            finish("")
        }
        assertEquals("FAILED", engine.triggerActorTurn(id, npc.id).status)
        assertEquals(1, gateway.requests.size)
        val outcome = AppDiagnostics.readEvents(sessionId = id).last { it.event == "theater.host_outcome" }
        assertEquals("STALE_RUN", outcome.fieldText("reasonCode"))
        assertEquals("1", outcome.fieldText("requests"))
    }

    @Test fun `公开旁白纠偏仍拦截私聊正文回显`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = room().sessionId
        val npc = rooms.getParticipants(id).single()
        val privateText = "蓝纹密函锁在北岸石井下"
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { index, request ->
            when (index) {
                0 -> finish("我会妥善保管")
                1 -> finish("")
                2 -> {
                    assertTrue(request.messages.first().content.contains("上一轮未输出有效发言正文"))
                    assertTrue(request.messages.none { privateText in it.content })
                    finish(privateText)
                }
                else -> error("空发言只能纠偏一次")
            }
        }
        val result = engine.sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, privateText, listOf(npc.id)),
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "向海岸出发"),
        ))
        assertEquals("FAILED", result.status)
        assertEquals(3, gateway.requests.size)
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        val visible = snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>()
        assertTrue(visible.none { it.authorKind == "NARRATOR" && it.content == privateText })
        val outcome = AppDiagnostics.readEvents(sessionId = id).last { it.event == "theater.host_outcome" }
        assertEquals("PRIVATE_ECHO_BLOCKED", outcome.fieldText("reasonCode"))
        assertEquals("2", outcome.fieldText("requests"))
    }

    @Test fun `角色连续两轮越权后直接收口为纯文本`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = manager.createRoom(StoryRoomDraft("舞台", listOf(StoryParticipantDraft.host(), actor("系统")),
            allowSelfStateWrite = true, opening = "公开开场\n【状态卡】\n生命：100")).sessionId
        val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { index, request ->
            if (index > 0) {
                val receipt = request.messages.last().content
                assertTrue("SHARED_BOARD_HOST_ONLY" in receipt && "无需重试" in receipt)
            }
            if (index < 2) {
                assertTrue(request.tools.any { it.function.name == "state_update" })
                tools(ProtocolToolCall("call", "state_update",
                    """{"target":"shared","operations":[{"op":"set","key":"私密字段样本","value":1}]}"""))
            } else {
                assertTrue(request.tools.isEmpty())
                finish("门开了。\n[状态卡]\n生命：100")
            }
        }
        assertEquals("COMPLETED", engine.triggerActorTurn(id, npc.id).status)
        assertEquals(3, gateway.requests.size)
        assertEquals("门开了。", rooms.getMessages(id).single { it.storyAuthorKind == "CHARACTER" }.content)
        val events = AppDiagnostics.readEvents(sessionId = id)
        val toolEvents = events.filter { it.event == "theater.host_tool_result" }
        assertEquals(List(2) { "SHARED_BOARD_HOST_ONLY" }, toolEvents.map { it.fieldText("reasonCode") })
        assertEquals(List(2) { "REJECTED" }, toolEvents.map { it.fieldText("outcome") })
        assertEquals(listOf("false", "false", "true"),
            events.filter { it.event == "theater.host_round" }.map { it.fieldText("textOnly") })
        assertFalse(events.any { "私密字段样本" in it.toJsonLine() || "无需重试" in it.toJsonLine() })
    }

    @Test fun `角色连续工具超限时返回可归因失败且不提交工具结果`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = room().sessionId
        val npc = rooms.getParticipants(id).single()
        gateway.reply = { _, _ -> tools(die()) }
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("FAILED", engine.triggerActorTurn(id, npc.id).status)
        assertEquals("剧场工具轮次超限", engine.liveState.value.lastError)
        assertEquals(7, gateway.requests.size)
        assertTrue(gateway.requests.dropLast(1).all { it.tools.isNotEmpty() })
        assertTrue(gateway.requests.last().tools.isEmpty())
        assertTrue(artifacts.getAllDiceRolls(id).isEmpty())
        val events = AppDiagnostics.readEvents(sessionId = id)
        assertEquals("7", events.last { it.event == "theater.host_round" }.fieldText("round"))
        assertEquals("SKIPPED", events.last { it.event == "theater.host_tool_result" }.fieldText("outcome"))
        assertEquals("TOOL_ROUND_LIMIT", events.last { it.event == "theater.host_outcome" }.fieldText("reasonCode"))
    }

    @Test fun `角色在六轮有效工具后可以用第七轮发言`() = runBlocking<Unit> {
        val id = room().sessionId
        val npc = rooms.getParticipants(id).single()
        gateway.reply = { index, request ->
            if (index < 6) tools(die())
            else {
                assertTrue(request.tools.isEmpty())
                finish("我已经确认方位。")
            }
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", engine.triggerActorTurn(id, npc.id).status)
        assertEquals(7, gateway.requests.size)
        assertEquals(6, artifacts.getAllDiceRolls(id).size)
        assertEquals("我已经确认方位。", rooms.getMessages(id).single { it.storyAuthorKind == "CHARACTER" }.content)
    }

    @Test fun `运行收尾失败仍记录玩家操作并保留取消语义`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        for (cancelled in listOf(false, true)) {
            val id = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
                StoryParticipantDraft.host(), actor("向导"),
            ), scheduling = StoryScheduling.GM_LED)).sessionId
            var failFinish = false
            val engine = StoryRoomOrchestrator(db, gateway, clock = {
                if (failFinish) throw java.io.IOException("原始收尾错误")
                10L
            })
            gateway.reply = { _, _ ->
                failFinish = true
                if (cancelled) throw CancellationException("原始取消原因")
                emit(StoryLlmEvent.Error("原始传输错误"))
            }
            val failure = runCatching { engine.sendPlayerMessage(id, "继续") }.exceptionOrNull()
            assertTrue(if (cancelled) failure is CancellationException else failure is java.io.IOException)
            assertNull(engine.liveState.value.activeRunId)
            val events = AppDiagnostics.readEvents(sessionId = id)
            val operation = events.single { it.event == "theater.message_operation" }
            assertEquals(if (cancelled) "CANCELLED" else "FAILED", operation.fieldText("status"))
            assertFalse(events.any { "原始" in it.toJsonLine() })
            failFinish = false
            engine.recoverInterruptedRuns()
        }
    }

    @Test fun `公开各段按规划分工且主持正文与思考不落盘`() = runBlocking<Unit> {
        for (narratorFirst in listOf(false, true)) {
            val room = manager.createRoom(StoryRoomDraft("公开舞台", listOf(
                StoryParticipantDraft.host(), actor("向导"),
            ), opening = "门厅灯火明亮", scheduling = StoryScheduling.GM_LED,
                perspective = StoryPerspective.DIRECTOR, roomConfig = StoryRoomConfig(
                narratorModelId = "narrator", characterWordTarget = 70, narratorWordTarget = 150,
            )))
            val id = room.sessionId
            val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
            val stageOrder = mutableListOf<String>()
            gateway.reply = { _, request ->
                val instruction = request.messages.first().content
                when {
                    "幕后规划" in instruction -> {
                        assertFalse(request.tools.any { it.function.name.startsWith("state_") })
                        assertFalse(request.messages.any { it.role == "tool" })
                        val order = if (narratorFirst) listOf("NARRATOR", npc.id) else listOf(npc.id, "NARRATOR")
                        val steps = order.joinToString(",") { """{"participant_id":"$it","audience":"PUBLIC"}""" }
                        emit(StoryLlmEvent.TextDelta("主持调度正文不可见"))
                        emit(StoryLlmEvent.ThinkingDelta("主持调度思考不可见"))
                        tools(die(secret = true), ProtocolToolCall("plan", "propose_next_speakers", """{"steps":[$steps]}"""))
                    }
                    "幕后结算" in instruction -> {
                        stageOrder += "结算"
                        assertFalse(request.tools.any { it.function.name == "propose_next_speakers" })
                        emit(StoryLlmEvent.TextDelta("主持结算正文不可见"))
                        tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                    }
                    request.modelId == "narrator" -> {
                        stageOrder += "旁白"
                        assertTrue("150" in instruction && "状态卡" in instruction)
                        assertTrue(request.tools.isEmpty())
                        finish("光线越过窗框")
                    }
                    else -> {
                        stageOrder += "角色"
                        assertTrue("70" in instruction && "状态卡" in instruction)
                        assertFalse(request.tools.any { it.function.name in setOf("state_define", "state_update", "state_remove") })
                        assertTrue(request.tools.any { it.function.name == "state_get" })
                        finish("向导指了指前方")
                    }
                }
            }
            assertEquals("COMPLETED", StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "前方是什么？").status)
            assertEquals(if (narratorFirst) listOf("结算", "旁白", "角色", "结算")
                else listOf("角色", "结算", "旁白"), stageOrder)
            val lines = rooms.getMessages(id).filter { it.content.isNotBlank() }
            assertFalse(lines.any { it.storyAuthorKind == "GM" })
            assertFalse(rooms.getMessages(id).any { it.reasoning?.contains("主持调度思考") == true })
            val narrator = lines.single { it.role == "assistant" && it.storyAuthorKind == "NARRATOR" }
            assertNull(narrator.storyParticipantId)
            assertNull(narrator.visibleToJson)
            val hostAnchor = rooms.getMessages(id).single { it.storyAuthorKind == "GM" && it.content.isBlank() }
            assertEquals(1, artifacts.getDiceRolls(id, hostAnchor.id).size)
            val timeline = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!.timeline
            assertTrue(timeline.filterIsInstance<StoryTimelineItem.Visible>().all { it.hiddenDiceCount == 0 })
            val director = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Director).first()!!
            assertEquals(1, director.timeline.filterIsInstance<StoryTimelineItem.Visible>().sumOf { it.diceRolls.size })
        }
    }

    @Test fun `全局主持模型用于规划结算和私聊且其他阶段沿用各自模型`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft(
            "公开舞台", listOf(StoryParticipantDraft.host(), actor("向导").copy(modelId = "character-model")),
            opening = "门厅灯火明亮", scheduling = StoryScheduling.GM_LED, modelId = "room-model",
        ))
        val id = room.sessionId
        val (host, npc) = rooms.getParticipants(id)
        val stageModels = mutableListOf<Pair<String, String?>>()
        var globalHostReads = 0
        val engine = StoryRoomOrchestrator(db, gateway, defaultHostModelId = {
            globalHostReads++
            "global-host"
        })
        gateway.reply = { _, request ->
            val instruction = request.messages.first().content
            when {
                "将玩家最后一条指令扩写" in instruction -> {
                    stageModels += "扩写" to request.modelId
                    finish("我朝向导走去。")
                }
                "幕后规划" in instruction -> {
                    stageModels += "规划" to request.modelId
                    tools(ProtocolToolCall("plan", "propose_next_speakers",
                        """{"steps":[{"participant_id":"${npc.id}","audience":"PUBLIC"},{"participant_id":"NARRATOR","audience":"PUBLIC"}]}"""))
                }
                "幕后结算" in instruction -> {
                    stageModels += "结算" to request.modelId
                    tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                }
                "主持人定向私聊" in instruction -> {
                    stageModels += "私聊" to request.modelId
                    finish("主持人低声解释规则")
                }
                request.tools.isEmpty() -> {
                    stageModels += "旁白" to request.modelId
                    finish("光线越过窗框")
                }
                else -> {
                    stageModels += "角色" to request.modelId
                    finish("向导指了指前方")
                }
            }
        }

        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "走向向导", expandIntent = true).status)
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "这条规则怎么理解？", listOf(host.id), host.id).status)
        assertEquals(listOf(
            "扩写" to "room-model", "规划" to "global-host", "角色" to "character-model",
            "结算" to "global-host", "旁白" to "room-model", "私聊" to "global-host",
        ), stageModels)
        assertEquals(3, globalHostReads)
    }

    @Test fun `房间主持配置优先于旧主持席位且空全局配置回退房间和网关`() = runBlocking<Unit> {
        data class ModelCase(
            val roomHost: String? = null,
            val legacyHost: String? = null,
            val globalHost: String? = "global-host",
            val roomModel: String? = "room-model",
            val expected: String,
        )
        val cases = listOf(
            ModelCase(roomHost = "room-host", legacyHost = "legacy-host", expected = "room-host"),
            ModelCase(legacyHost = "legacy-host", expected = "legacy-host"),
            ModelCase(legacyHost = "  ", expected = "global-host"),
            ModelCase(globalHost = null, expected = "room-model"),
            ModelCase(globalHost = "  ", roomModel = null, expected = "gateway-default"),
        )
        gateway.defaultModelId = "gateway-default"
        for (case in cases) {
            val room = manager.createRoom(StoryRoomDraft(
                "私聊舞台", listOf(StoryParticipantDraft.host()), modelId = case.roomModel,
                roomConfig = StoryRoomConfig(hostModelId = case.roomHost),
            ))
            val id = room.sessionId
            val host = rooms.getParticipants(id).single()
            if (case.legacyHost != null) rooms.saveParticipant(host.copy(modelId = case.legacyHost))
            val engine = StoryRoomOrchestrator(db, gateway, defaultHostModelId = { case.globalHost })

            assertEquals(case.toString(), "COMPLETED", engine.sendPlayerMessage(id, "请解释规则", listOf(host.id), host.id).status)
            assertEquals(case.toString(), case.expected, gateway.requests.last().modelId)
        }
    }

    @Test fun `人工压缩仅使用公开分支且快照即时反映覆盖`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val room = manager.createRoom(StoryRoomDraft("摘要", listOf(actor("向导").copy(description = "角色背景")),
            perspective = StoryPerspective.DIRECTOR, opening = "公开开场",
            roomConfig = StoryRoomConfig(keepRecentMessages = 6, ragTopK = 0)))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db, gateway = gateway)
        assertTrue(runCatching { engine.compactContextNow(id, StoryReader.Director) }.exceptionOrNull()
            is StoryCompactionInsufficientException)
        val npc = rooms.getParticipants(id).single()
        var head = room.activeHeadMessageId
        val public = (1..9).map { index ->
            message(id, "公开记录第 ${index} 项", head).also { row -> head = row.id }
        }
        val secret = message(id, "仅玩家与向导可见的暗语", head, audience = listOf("PLAYER", npc.id))
        val before = snapshots.observeRoomSnapshot(id, StoryReader.Director).first()!!.contextUsage
        assertTrue(before.canCompactNow)
        assertEquals(listOf("system_prompt", "tool_definitions", "conversation"), before.categories.map { it.id })
        assertEquals(before.categories.sumOf { it.tokens }, before.usedTokens)
        assertTrue(before.categories[0].children.single { it.id == "character_scenario" }.tokens > 0)
        assertTrue(before.categories[1].tokens > 0)
        gateway.reply = { _, request ->
            assertEquals(512, request.maxOutputTokens)
            val prompt = request.messages.last().content
            assertTrue(public.first().content in prompt)
            assertFalse(secret.content in prompt || public.last().content in prompt)
            finish("公开的早期记录摘要")
        }
        assertTrue(engine.compactContextNow(id, StoryReader.Director))
        val stages = AppDiagnostics.readEvents(sessionId = id).filter { it.fieldText("stage") == "COMPACTION" }
        assertEquals("true", stages.single { it.event == "theater.host_round" }.fieldText("completed"))
        assertEquals("COMPLETED", stages.single { it.event == "theater.host_outcome" }.fieldText("reasonCode"))
        assertFalse(stages.any { secret.content in it.toJsonLine() || "公开的早期记录摘要" in it.toJsonLine() })
        val after = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals(listOf(room.activeHeadMessageId, public[0].id, public[1].id, public[2].id),
            after.activeSummary!!.coveredMessageIds)
        assertEquals(secret.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertFalse(after.contextUsage.canCompactNow)
        assertTrue(after.contextUsage.usedTokens < before.usedTokens)
        engine.switchBranchHead(id, public[2].id)
        assertNull(snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!.activeSummary)
    }

    @Test fun `摘要分批时为前一批结果和提示词保留窗口`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("摘要", listOf(actor("向导")), opening = "公开开场",
            roomConfig = StoryRoomConfig(keepRecentMessages = 6, ragTopK = 0)))
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.sendNarratorMessage(room.sessionId, "远山".repeat(1_400))
        repeat(6) { engine.sendNarratorMessage(room.sessionId, "新场景") }
        gateway.contextLength = 1_600
        gateway.reply = { _, request ->
            val tokens = request.messages.sumOf { com.promenar.infinity.data.generation.ApproximateTokenEstimator.estimate(it) }
            assertTrue(tokens + request.maxOutputTokens!! <= 1_600)
            finish("前情".repeat(220))
        }
        assertTrue(engine.compactContextNow(room.sessionId, StoryReader.Player))
        assertTrue(gateway.requests.size > 1)
    }

    @Test fun `固定历史超出实际窗口时在发起模型请求前失败`() = runBlocking<Unit> {
        val id = room().sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.contextLength = 4_096
        engine.sendNarratorMessage(id, "石".repeat(5_000))
        assertEquals("FAILED", engine.triggerNarratorAdvance(id).status)
        assertTrue(gateway.requests.isEmpty())
    }

    @Test fun `自动摘要达到窗口阈值后增量压缩并保留最近消息`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("摘要", listOf(actor("向导")), opening = "开场",
            roomConfig = StoryRoomConfig(ragTopK = 0, keepRecentMessages = 6, autoCompactionThreshold = 0.5)))
        val id = room.sessionId
        val access = StoryAccessPolicy(db)
        val retrieval = StoryRetrievalService(db)
        val processor = StoryPostTurnProcessor(db, this, access, retrieval, StoryGraphService(db), gateway = gateway)
        val engine = StoryRoomOrchestrator(db, gateway, postTurnProcessor = processor)
        gateway.contextLength = 128_000
        repeat(8) { engine.injectNarration(id, "蛮荒森林") }
        coroutineContext.job.children.toList().joinAll()
        assertTrue(gateway.requests.isEmpty())
        gateway.contextLength = 16_384
        gateway.reply = { _, _ -> finish("前情摘要") }
        engine.injectNarration(id, "林".repeat(9_000))
        coroutineContext.job.children.toList().joinAll()
        val public = access.openScope(id, StoryReader.Player, StoryReader.Player)
        val first = retrieval.findSummary(public)!!
        assertEquals(public.stageMessageIds().dropLast(6), first.coveredMessageIds)
        assertFalse(gateway.requests.single().messages.last().content.contains("林".repeat(100)))
        engine.injectNarration(id, "新的各地动向")
        coroutineContext.job.children.toList().joinAll()
        assertEquals(2, gateway.requests.size)
        val incremental = gateway.requests.last().messages.last().content
        assertTrue(first.text in incremental)
        assertFalse("开场" in incremental)
    }

    @Test fun `玩家旁白原样入场 AI 旁白可分支编辑重说删除`() = runBlocking<Unit> {
        val id = room().sessionId
        manager.updateRoomConfig(id, narratorModelId = "scene-model")
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.injectNarration(id, "  恰有微风  ", triggerRelay = true)
        val player = rooms.getMessages(id).single { it.content == "  恰有微风  " }
        assertEquals("user", player.role)
        assertTrue(gateway.requests.isEmpty())
        gateway.reply = { index, request ->
            assertEquals("scene-model", request.modelId)
            assertTrue(request.tools.isEmpty())
            assertFalse(request.messages.any { it.content.contains("应已回滚的正文") })
            finish(if (index == 0) "灯影摇曳" else "微雨降临")
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val original = rooms.getMessages(id).single { it.content == "灯影摇曳" }
        assertEquals("assistant", original.role)
        val later = message(id, "应已回滚的正文", original.id)
        assertEquals("COMPLETED", engine.rerollMessage(id, original.id, StoryReader.Player).status)
        val fork = rooms.getMessages(id).single { it.content == "微雨降临" }
        assertEquals(player.id, fork.parentMessageId)
        val edited = engine.editMessage(id, fork.id, "雨势渐弱", StoryReader.Player)
        assertEquals(player.id, edited.parentMessageId)
        assertEquals("assistant", edited.role)
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        val item = snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.messageId == edited.id }
        assertTrue(item.canReroll && item.canEdit && item.canDelete)
        assertTrue(item.siblingMessageIds.containsAll(listOf(original.id, fork.id)))
        engine.switchBranchHead(id, later.id)
        assertEquals(later.id, rooms.getRoom(id)!!.activeHeadMessageId)
        engine.deleteMessage(id, original.id, StoryReader.Player)
        assertEquals(player.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertNull(rooms.getMessage(id, later.id))
        assertNotNull(rooms.getMessage(id, edited.id))
    }

    @Test fun `定向主持私聊只进选定受众 手动旁白严格读取公开历史`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("系统")))
        val id = room.sessionId
        val (host, npc) = rooms.getParticipants(id)
        val secret = "仅主持知晓的暗语"
        val response = "主持定向回答规则"
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { _, request ->
            val prompt = request.messages.joinToString("\n") { it.content }
            when {
                "主持人定向私聊" in prompt -> {
                    assertTrue(secret in prompt)
                    assertTrue("私聊受众" in request.messages.first().content && "主持人" in request.messages.first().content)
                    assertTrue(request.tools.any { it.function.name == "get_actor_presence" })
                    assertFalse(request.tools.any { it.function.name in setOf("set_actor_presence", "propose_next_speakers") })
                    finish("【私聊：主持人】【主持人】：$response")
                }
                else -> {
                    assertFalse(secret in prompt || response in prompt)
                    finish("窗外传来风铃声")
                }
            }
        }
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, secret, listOf(host.id), host.id).status)
        assertEquals(1, gateway.requests.size)
        val privateRow = rooms.getMessages(id).single { it.content == response }
        assertEquals("""["GM","PLAYER"]""", privateRow.visibleToJson)
        assertEquals(host.id, privateRow.storyParticipantId)
        val outsider = StoryAccessPolicy(db).openScope(id, StoryReader.Character(npc.id), StoryReader.Character(npc.id))
        assertFalse(StoryAccessPolicy(db).projectMessages(outsider).toString().contains(response))
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        assertEquals(4, gateway.requests.size)
        assertTrue(gateway.requests[1].messages.first().content.contains("幕后结算"))
        assertTrue(gateway.requests[2].messages.first().content.contains("严禁输出正文"))
        assertTrue(gateway.requests[3].messages.first().content.contains("旁白"))
        val outcomes = AppDiagnostics.readEvents(sessionId = id).filter { it.event == "theater.host_outcome" }
        assertEquals(listOf("PRIVATE_HOST", "HOST_SETTLEMENT", "NARRATOR"), outcomes.map { it.fieldText("stage") })
        assertEquals(listOf("COMPLETED", "NO_TOOLS", "COMPLETED"), outcomes.map { it.fieldText("reasonCode") })
        assertFalse(outcomes.any { secret in it.toJsonLine() || response in it.toJsonLine() || host.id in it.toJsonLine() })
    }

    @Test fun `定向主持可查询多个在场角色且两轮重复查询后收口`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val id = room(cast = listOf(StoryParticipantDraft.host(), actor("甲"), actor("乙"), actor("丙"))).sessionId
        val host = rooms.getParticipants(id).single { it.kind == "GM" }
        gateway.reply = { index, request ->
            if (index < 5) {
                assertTrue(request.tools.any { it.function.name == "get_actor_presence" })
                val name = listOf("甲", "乙", "丙")[index.coerceAtMost(2)]
                tools(ProtocolToolCall("read", "get_actor_presence", """{"name":"$name"}"""))
            } else {
                assertTrue(request.tools.isEmpty())
                finish("三人均在场。")
            }
        }
        val run = StoryRoomOrchestrator(db, gateway)
            .sendPlayerMessage(id, "请确认在场角色", listOf(host.id), host.id)
        assertEquals("COMPLETED", run.status)
        assertEquals(6, gateway.requests.size)
        val stage = AppDiagnostics.readEvents(sessionId = id).filter { it.fieldText("stage") == "PRIVATE_HOST" }
        assertEquals(List(5) { "ACCEPTED" },
            stage.filter { it.event == "theater.host_tool_result" }.map { it.fieldText("outcome") })
        assertEquals("true", stage.last { it.event == "theater.host_round" }.fieldText("textOnly"))
        assertFalse(stage.any { it.toJsonLine().contains("三人均在场") || it.toJsonLine().contains("present") })
    }

    @Test fun multiplePrivateRecipientsReplyInSeatOrder() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("甲"), actor("乙"))).sessionId
        val cast = rooms.getParticipants(id)
        val run = StoryRoomOrchestrator(db, gateway)
            .sendPlayerMessage(id, "密谈", audience = cast.reversed().map { it.id })

        assertEquals("COMPLETED", run.status)
        assertEquals(cast.map { it.id }, rooms.getMessages(id).mapNotNull { it.storyParticipantId })
        assertEquals(2, gateway.requests.size)
    }

    @Test fun deletionRestoresChoicesAndPresenceAndClearsSubtreeSources() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("守卫")))
        val id = room.sessionId
        val (host, guard) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun snapshot() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!

        gateway.reply = { _, request ->
            if (request.tools.isNotEmpty() && request.messages.last().role != "tool") {
                tools(ProtocolToolCall("choices", "propose_player_choices", """{"choices":["进门","离开"]}"""))
            } else finish("门外无人")
        }
        assertEquals("COMPLETED", engine.triggerActorTurn(id, host.id).status)
        val parent = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertEquals(listOf("进门", "离开"), snapshot().quickChoices)
        engine.sendPlayerMessage(id, "进门")
        val input = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertTrue(snapshot().quickChoices.isEmpty())

        gateway.reply = { _, request ->
            if (request.tools.isNotEmpty() && request.messages.last().role != "tool") tools(
                define(),
                ProtocolToolCall("leave", "set_actor_presence",
                    """{"participant_id":"${guard.id}","presence":"ABSENT","note":"守卫前往门外"}"""),
            ) else finish("守卫走远")
        }
        assertEquals("COMPLETED", engine.triggerActorTurn(id, host.id).status)
        val child = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertEquals("ABSENT", rooms.getParticipants(id).single { it.id == guard.id }.presence)
        assertNotNull(artifacts.getStateVersion(id, child))

        val derived = StoryArtifactEntity("summary-cleanup", id, parent, "SUMMARY", "test", "summary",
            payloadJson = "{}", createdAt = 1)
        artifacts.insertArtifact(derived, listOf(
            StoryArtifactSourceEntity(derived.id, id, parent, 0),
            StoryArtifactSourceEntity(derived.id, id, child, 1),
        ))
        artifacts.insertArtifact(derived.copy(id = "orphan", kind = "MEMORY"))
        val hidden = message(id, "主持人独有", child, "GM", host.id, listOf("GM"), makeHead = false)
        assertEquals(
            runCatching { engine.deleteMessage(id, "缺失", StoryReader.Player) }.exceptionOrNull()?.message,
            runCatching { engine.deleteMessage(id, hidden.id, StoryReader.Player) }.exceptionOrNull()?.message,
        )
        assertTrue(runCatching { engine.deleteMessage(id, room.activeHeadMessageId!!, StoryReader.Player) }.isFailure)
        assertEquals(
            runCatching { engine.switchBranchHead(id, "缺失") }.exceptionOrNull()?.message,
            runCatching { engine.switchBranchHead(id, hidden.id) }.exceptionOrNull()?.message,
        )
        val initialAlternative = message(id, "报告保护", parent, author = "NARRATOR", makeHead = false)
        artifacts.insertStateVersion(StoryStateBoardVersionEntity(
            "initial-alternative", id, initialAlternative.id, "INITIAL", Json.encodeToString(StoryStateBoardEnvelope()), 1,
        ))
        assertTrue(runCatching { engine.deleteMessage(id, initialAlternative.id, StoryReader.Player) }.isFailure)
        val revision = rooms.getRoom(id)!!.headRevision
        assertEquals(StoryMessageDeleteResult(parent, revision + 1), engine.deleteMessage(id, input, StoryReader.Player))
        assertEquals(setOf(room.activeHeadMessageId, parent, initialAlternative.id), rooms.getMessages(id).map { it.id }.toSet())
        assertEquals(listOf("PRESENT", "PRESENT"), rooms.getParticipants(id).map { it.presence })
        assertEquals("门外无人", rooms.getSession(id)!!.lastMessage)
        assertEquals(listOf("进门", "离开"), snapshot().quickChoices)
        assertTrue(snapshot().stateBoard.shared.fields.isEmpty())
        assertNull(artifacts.getStateVersion(id, child))
        assertNull(artifacts.getTurnCommit(id, child))
        assertTrue(artifacts.getDiceRolls(id, child).isEmpty())
        assertTrue(artifacts.getArtifacts(id, "SUMMARY").isEmpty())
        assertTrue(artifacts.getArtifacts(id, "MEMORY").isEmpty())
    }

    @Test fun switchingEditedPlayerBranchesRestoresBothTimelines() = runBlocking<Unit> {
        val id = room().sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun timeline() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
            .timeline.filterIsInstance<StoryTimelineItem.Visible>()
        suspend fun send(text: String) {
            assertEquals("COMPLETED", engine.sendPlayerMessage(id, "@甲 $text").status)
        }

        send("原分支")
        val original = timeline().first { it.authorKind == "PLAYER" }.messageId
        send("原分支后续一")
        send("原分支后续二")
        val originalTimeline = timeline().map { it.messageId }
        assertEquals("COMPLETED", engine.editAndRegeneratePlayerMessage(id, original, "@甲 新分支", StoryReader.Player).status)
        val replacement = timeline().first { it.authorKind == "PLAYER" }.messageId
        send("新分支后续一")
        send("新分支后续二")
        val replacementTimeline = timeline().map { it.messageId }
        assertEquals(setOf(original, replacement), timeline().first { it.messageId == replacement }.orderedBranchMessageIds.toSet())

        engine.switchToBranch(id, original)
        assertEquals(originalTimeline, timeline().map { it.messageId })
        engine.switchToBranch(id, replacement)
        assertEquals(replacementTimeline, timeline().map { it.messageId })
    }

    @Test fun switchingRerolledNpcAndNarratorBranchesRestoresBothTimelines() = runBlocking<Unit> {
        for (kind in listOf("CHARACTER", "NARRATOR")) {
            val id = room().sessionId
            val engine = StoryRoomOrchestrator(db, gateway)
            val snapshots = StoryRoomSnapshotService(db)
            suspend fun timeline() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
                .timeline.filterIsInstance<StoryTimelineItem.Visible>()
            suspend fun continueBranch(prefix: String) {
                engine.injectNarration(id, "${prefix}后续一")
                engine.injectNarration(id, "${prefix}后续二")
            }
            gateway.reply = { _, _ -> finish("原回复") }
            val first = if (kind == "CHARACTER") engine.triggerActorTurn(id, rooms.getParticipants(id).single().id)
                else engine.triggerNarratorAdvance(id)
            assertEquals("COMPLETED", first.status)
            val original = timeline().last().also { assertEquals(kind, it.authorKind) }.messageId
            continueBranch("原回复")
            val originalTimeline = timeline().map { it.messageId }
            gateway.reply = { _, _ -> finish("重生成回复") }
            assertEquals("COMPLETED", engine.rerollMessage(id, original, StoryReader.Player).status)
            val replacement = timeline().last().messageId
            assertEquals(setOf(original, replacement), timeline().last().orderedBranchMessageIds.toSet())
            continueBranch("重生成回复")
            val replacementTimeline = timeline().map { it.messageId }

            engine.switchToBranch(id, original)
            assertEquals(originalTimeline, timeline().map { it.messageId })
            engine.switchToBranch(id, replacement)
            assertEquals(replacementTimeline, timeline().map { it.messageId })
        }
    }

    @Test fun switchingRestoresSilentSettlementAndManualStateTailWithBranchProjections() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("城门", listOf(actor("主持", true), actor("守卫")),
            opening = "城门紧闭", scheduling = StoryScheduling.GM_LED, perspective = StoryPerspective.DIRECTOR,
            roomConfig = StoryRoomConfig(quickChoicesEnabled = true, graphEnabled = true)))
        val id = room.sessionId
        val guard = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        val engine = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun snapshot() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
        fun StoryRoomSnapshot.visible() = timeline.filterIsInstance<StoryTimelineItem.Visible>()
        val alternate = message(id, "桥上分支", room.activeHeadMessageId, makeHead = false)
        gateway.reply = { _, request ->
            when {
                "幕后规划" in request.messages.first().content -> tools(ProtocolToolCall("plan", "propose_next_speakers",
                    """{"steps":[{"participant_id":"${guard.id}","audience":"PUBLIC"}]}"""))
                "幕后结算" in request.messages.first().content -> tools(ProtocolToolCall("settle", "submit_host_settlement",
                    """{"actions":[
                      {"tool":"state_define","arguments":${define().arguments}},
                      {"tool":"set_actor_presence","arguments":{"participant_id":"${guard.id}","presence":"ABSENT"}},
                      {"tool":"propose_player_choices","arguments":{"choices":["打开城门","留在门外"]}}
                    ]}"""))
                else -> finish("守卫打开城门")
            }
        }
        assertEquals("COMPLETED", engine.sendPlayerMessage(id, "观察城门").status)
        val original = snapshot().visible().first { it.authorKind == "PLAYER" }.messageId
        val visibleTail = snapshot().visible().last()
        val settlementId = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertNotEquals(visibleTail.messageId, settlementId)
        assertTrue(rooms.getMessage(id, settlementId)!!.isPublicSilentHostAnchor())
        assertNotNull(artifacts.getTurnCommit(id, settlementId))

        val shared = StoryStateTarget.Shared
        engine.addManualStateField(id, shared, StateField("signal", "警报", "text", JsonPrimitive("解除")),
            StoryStateFieldVisibility.PUBLIC, StoryReader.Director)
        val fieldId = snapshot().stateBoard.shared.fields.single { it.key == "signal" }.id
        val manual = engine.reorderOrMoveManualStateField(id, shared, fieldId, shared, 0, viewer = StoryReader.Director)
        val scope = StoryAccessPolicy(db).openScope(id, StoryReader.Player, StoryReader.Player)
        val retrieval = StoryRetrievalService(db)
        retrieval.storeSummary(scope, scope.stageMessageIds().take(2), "城门分支摘要", anchorAtHead = true)
        StoryGraphService(db).record(scope, listOf(visibleTail.messageId), listOf(StoryGraphFact("城门", "由", "守卫开启")))
        val expected = snapshot()
        assertEquals(listOf("signal", "flag"), expected.stateBoard.shared.fields.map { it.key })
        assertEquals("ABSENT", expected.participants.single { it.id == guard.id }.presence)
        assertEquals(listOf("打开城门", "留在门外"), expected.quickChoices)
        assertEquals("城门分支摘要", expected.activeSummary?.text)
        assertEquals("守卫开启", expected.graph.edges.single().target)

        engine.switchToBranch(id, alternate.id)
        val other = snapshot()
        assertEquals("PRESENT", other.participants.single { it.id == guard.id }.presence)
        assertEquals("PRESENT", rooms.getParticipants(id).single { it.id == guard.id }.presence)
        assertTrue(other.stateBoard.shared.fields.isEmpty())
        assertTrue(other.quickChoices.isEmpty() && other.graph.edges.isEmpty())
        assertNull(other.activeSummary)

        assertEquals(manual.anchorMessageId, engine.switchToBranch(id, original).activeHeadMessageId)
        val restored = snapshot()
        assertEquals(expected.visible(), restored.visible())
        assertEquals(expected.stateBoard, restored.stateBoard)
        assertEquals(expected.quickChoices, restored.quickChoices)
        assertEquals(expected.graph, restored.graph)
        assertEquals(expected.activeSummary, restored.activeSummary)
        assertEquals("ABSENT", rooms.getParticipants(id).single { it.id == guard.id }.presence)
        assertEquals(visibleTail.content, rooms.getSession(id)?.lastMessage)
    }

    @Test fun editingAndRegeneratingForksAtPlayerMessageAndPreservesFailureBranch() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun timeline() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
            .timeline.filterIsInstance<StoryTimelineItem.Visible>()

        gateway.reply = { _, request ->
            if (request.messages.last().role != "tool") tools(die()) else finish("旧回复")
        }
        engine.sendPlayerMessage(id, "@甲 原文")
        val player = rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }
        val reply = rooms.getRoom(id)!!.activeHeadMessageId!!
        val editedReply = engine.editMessage(id, reply, "手工编辑", StoryReader.Player)
        assertEquals(player.id, editedReply.parentMessageId)
        assertEquals(npc.id, editedReply.storyParticipantId)
        assertTrue(artifacts.getDiceRolls(id, reply).isNotEmpty())
        assertEquals(setOf(reply, editedReply.id), timeline().last().orderedBranchMessageIds.toSet())
        assertEquals(2, timeline().last().branchCount)
        assertTrue(timeline().last().canDelete && timeline().last().canEdit)
        assertFalse(timeline().first().canDelete)
        assertTrue(timeline().single { it.messageId == player.id }.canRegenerate)

        gateway.reply = { _, request ->
            assertFalse(request.messages.any { it.content.contains("旧回复") || it.content.contains("手工编辑") })
            finish("新回复")
        }
        assertEquals("COMPLETED", engine.regenerateFromPlayerMessage(id, player.id, StoryReader.Player).status)
        assertEquals(3, rooms.getChildrenMessages(id, player.id).size)
        assertEquals(3, timeline().last().branchCount)
        engine.switchBranchHead(id, reply)
        assertEquals("旧回复", timeline().last().content)

        gateway.reply = { _, _ -> throw StoryModelFailure("测试模型失败") }
        assertEquals("FAILED", engine.editAndRegeneratePlayerMessage(id, player.id, "@甲 新版", StoryReader.Player).status)
        val failedBranch = rooms.getMessages(id).single { it.content == "@甲 新版" }
        assertEquals(player.parentMessageId, failedBranch.parentMessageId)
        assertEquals(failedBranch.id, rooms.getRoom(id)!!.activeHeadMessageId)

        gateway.reply = { _, request ->
            assertTrue(request.messages.any { it.content.contains("@甲 新版") })
            assertFalse(request.messages.any { it.content.contains("@甲 原文") })
            finish("重试成功")
        }
        assertEquals("COMPLETED", engine.regenerateFromPlayerMessage(id, failedBranch.id, StoryReader.Player).status)
        assertEquals("重试成功", timeline().last().content)
        assertNotNull(rooms.getMessage(id, reply))
    }

    @Test fun manualRegenerationReusesTheOriginalPublicResponderWithoutMention() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("甲"), actor("乙"))).sessionId
        val target = rooms.getParticipants(id).last()
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.sendPlayerMessage(id, "开门", explicitTargetParticipantId = target.id)
        val original = rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }
        assertEquals("COMPLETED", engine.regenerateFromPlayerMessage(id, original.id, StoryReader.Player).status)
        assertEquals(listOf(target.id, target.id), rooms.getChildrenMessages(id, original.id).map { it.storyParticipantId })
        assertEquals("COMPLETED", engine.editAndRegeneratePlayerMessage(id, original.id, "打开侧门", StoryReader.Player).status)
        val newHead = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertEquals(target.id, rooms.getMessage(id, newHead)!!.storyParticipantId)
    }

    @Test fun privateEditAndRegenerationKeepAudienceAndSiblingReplies() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("甲"), actor("乙"), actor("丙"))).sessionId
        val recipients = rooms.getParticipants(id).take(2).map { it.id }
        val engine = StoryRoomOrchestrator(db, gateway)
        engine.sendPlayerMessage(id, "第一版密谈", audience = recipients)
        val original = rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }
        gateway.reply = { _, request ->
            assertFalse(request.messages.any { it.content.contains("第一版密谈") })
            finish("第二版答复")
        }
        val edited = engine.editAndRegeneratePlayerMessage(id, original.id, "第二版密谈", StoryReader.Player)
        assertEquals("COMPLETED", edited.status)
        val input = rooms.getChildrenMessages(id, original.parentMessageId).single { it.id != original.id }
        assertEquals(original.visibleToJson, input.visibleToJson)
        assertEquals(2, artifacts.getRunCommits(id, edited.id).drop(1).size)
        assertEquals("COMPLETED", engine.regenerateFromPlayerMessage(id, input.id, StoryReader.Player).status)
        assertEquals(2, rooms.getChildrenMessages(id, input.id).size)
        assertEquals(setOf(input.visibleToJson), rooms.getMessages(id).filter { it.storyParticipantId != null }
            .map { it.visibleToJson }.toSet())
        assertEquals(1, rooms.getChildrenMessages(id, original.id).size)
    }

    @Test fun messageOperationsRejectBusySlotAndRoomDeletion() = runBlocking<Unit> {
        val id = room().sessionId
        val root = rooms.getRoom(id)!!.activeHeadMessageId!!
        val player = message(id, "@甲 继续", root)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        gateway.reply = { _, _ ->
            entered.complete(Unit)
            release.await()
            finish("接续")
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        val active = async { engine.regenerateFromPlayerMessage(id, player.id, StoryReader.Player) }
        withTimeout(5_000) { entered.await() }
        assertTrue(runCatching { engine.deleteMessage(id, player.id, StoryReader.Player) }.exceptionOrNull() is StoryRunBusyException)
        assertTrue(runCatching { engine.editMessage(id, player.id, "编辑", StoryReader.Player) }.exceptionOrNull() is StoryRunBusyException)
        assertTrue(runCatching { engine.switchBranchHead(id, root) }.exceptionOrNull() is StoryRunBusyException)
        assertTrue(runCatching { engine.compactContextNow(id, StoryReader.Player) }.exceptionOrNull() is StoryRunBusyException)
        release.complete(Unit)
        assertEquals("COMPLETED", active.await().status)

        engine.beginRoomDeletion(id)
        try {
            assertTrue(runCatching { engine.deleteMessage(id, player.id, StoryReader.Player) }.isFailure)
            assertTrue(runCatching { engine.regenerateFromPlayerMessage(id, player.id, StoryReader.Player) }.isFailure)
        } finally {
            engine.endRoomDeletion(id)
        }
    }

    @Test fun `同步结算拒绝回执不含密文且可重交 或耗尽后保留已提交发言`() = runBlocking<Unit> {
        for (recoverAt in listOf(2, 1 + STORY_HOST_REPAIR_LIMIT, null)) {
            val recover = recoverAt != null
            AppDiagnostics.initialize(assets.newFolder())
            val room = manager.createRoom(StoryRoomDraft("同步私聊", listOf(actor("主持", true), actor("甲")),
                opening = "门厅寂静", scheduling = StoryScheduling.GM_LED))
            val id = room.sessionId
            val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
            val secret = "暗线接头口令藏在旧钟柜里"
            var narratorCalled = false
            var attempts = 0
            gateway.reply = { _, request ->
                val instruction = request.messages.first().content
                when {
                    request.tools.any { it.function.name == "submit_host_settlement" } -> {
                        attempts++
                        assertTrue(request.messages.none { secret in it.toString() })
                        if (attempts > 1) {
                            val receipt = request.messages.last()
                            assertEquals("tool", receipt.role)
                            assertTrue("PRIVATE_WORLD_TEXT" in receipt.content)
                            assertTrue("移除私聊细节" in receipt.content)
                            val rejected = request.messages[request.messages.lastIndex - 1].toolCalls.orEmpty().single()
                            assertEquals("{}", rejected.arguments)
                            assertEquals(rejected.id, receipt.toolCallId)
                        }
                        val cue = if (attempts == recoverAt) "窗扇摇晃" else secret
                        val invalidChoice = if (attempts == 1 + STORY_HOST_REPAIR_LIMIT) {
                            "," + """{"tool":"propose_player_choices","arguments":{"choices":["等待"]}}"""
                        } else ""
                        tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[
                            {"tool":"state_define","arguments":${define().arguments}}$invalidChoice
                        ],"narration_cue":"$cue"}"""))
                    }
                    "幕后规划" in instruction -> tools(ProtocolToolCall("plan", "propose_next_speakers",
                        """{"steps":[{"participant_id":"${npc.id}","audience":"PUBLIC"}]}"""))
                    "公开旁白" in instruction -> {
                        narratorCalled = true
                        assertTrue("窗扇摇晃" in instruction)
                        assertTrue(request.messages.none { secret in it.toString() })
                        finish("门厅传来回声")
                    }
                    else -> finish(if (request.messages.any { secret in it.content }) "甲点头确认" else "甲推开窗扇")
                }
            }
            val run = StoryRoomOrchestrator(db, gateway).sendSyncTurn(id, listOf(
                StorySyncActionInput(StorySyncActionChannel.PUBLIC, "我推门进入"),
                StorySyncActionInput(StorySyncActionChannel.PRIVATE, secret, listOf(npc.id)),
            ))
            assertEquals(if (recover) "COMPLETED" else "FAILED", run.status)
            assertEquals(recoverAt ?: 1 + STORY_HOST_REPAIR_LIMIT, attempts)
            assertEquals(recover, narratorCalled)
            assertEquals(recover, artifacts.getStateVersions(id).any { it.source == "TURN" })
            val persisted = rooms.getMessages(id)
            assertTrue(persisted.any { it.visibleToJson == null && it.content == "我推门进入" })
            assertTrue(persisted.any { it.visibleToJson == null && it.content == "甲推开窗扇" })
            assertTrue(persisted.any { it.visibleToJson != null && it.content == "甲点头确认" })
            assertTrue(persisted.none { it.visibleToJson == null && secret in it.toString() })
            val events = AppDiagnostics.readEvents(sessionId = id)
            val outcome = events.last {
                it.event == "theater.host_outcome" && it.fieldText("stage") == "HOST_SETTLEMENT"
            }
            assertEquals(if (recover) "SETTLEMENT_ACCEPTED" else "PRIVATE_ECHO_BLOCKED", outcome.fieldText("reasonCode"))
            assertEquals(recoverAt == 1 + STORY_HOST_REPAIR_LIMIT, events.any { it.fieldText("droppedActions") == "1" })
            assertFalse(secret in outcome.toJsonLine())
        }
    }

    @Test fun `世界结算的空调用和拒绝回执均能纠偏并原子提交安全状态`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("向导")))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).last()
        val secret = "鹭鸟密函的编号为 671983"
        val source = message(id, secret, room.activeHeadMessageId, audience = listOf("PLAYER", npc.id))
        val engine = StoryRoomOrchestrator(db, gateway, defaultHostModelId = { "global-host" })
        gateway.reply = { index, request ->
            when (index) {
                0 -> finish("这里应当使用工具")
                1 -> {
                    assertTrue("严禁输出正文" in request.messages.first().content)
                    assertTrue("state_define" in request.messages.first().content)
                    assertTrue(request.messages.none { "这里应当使用工具" in it.content })
                    tools(define("绝不能写入的标签"), define(secret).copy(id = "671983"))
                }
                2 -> {
                    val receipt = request.messages.last()
                    assertEquals("tool", receipt.role)
                    assertTrue("PRIVATE_WORLD_TEXT" in receipt.content)
                    assertTrue("移除私聊细节" in receipt.content)
                    assertTrue(request.messages.none { "绝不能写入的标签" in it.toString() })
                    assertEquals("{}", request.messages[request.messages.lastIndex - 1].toolCalls.orEmpty().single().arguments)
                    tools(define("窗扇状态"))
                }
                3 -> {
                    assertEquals("tool", request.messages.last().role)
                    finish("窗扇晃动")
                }
                4 -> {
                    assertTrue(request.tools.isEmpty())
                    assertTrue(request.messages.any { "窗扇晃动" in it.content })
                    assertTrue(request.messages.none { secret in it.toString() })
                    finish("风灌入厅内")
                }
                else -> error("世界结算超出预期请求")
            }
        }
        assertEquals("COMPLETED", engine.settlePrivateWorldEffects(id, source.id, StoryReader.Player).status)
        assertEquals(5, gateway.requests.size)
        assertEquals(List(4) { "global-host" } + listOf(null), gateway.requests.map { it.modelId })
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals(listOf("窗扇状态"), snapshot.stateBoard.shared.fields.map { it.label })
        assertEquals(1, artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).size)
    }

    @Test fun `世界结算在末次工具请求成功时提交效果且不追加请求`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("向导")))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).last()
        val source = message(id, "秘密托付蓝纹书函", room.activeHeadMessageId, audience = listOf("PLAYER", npc.id))
        gateway.reply = { index, request ->
            when {
                request.tools.isEmpty() -> finish("窗扇打开了")
                index == 0 -> tools(define())
                else -> {
                    assertTrue(index < STORY_HOST_REQUEST_LIMIT)
                    tools(ProtocolToolCall("update", "state_update",
                        """{"target":"shared","operations":[{"key":"flag","op":"set","value":"已检视 $index 次"}]}"""))
                }
            }
        }
        val run = StoryRoomOrchestrator(db, gateway).settlePrivateWorldEffects(id, source.id, StoryReader.Player)
        assertEquals("COMPLETED", run.status)
        assertEquals(STORY_HOST_REQUEST_LIMIT + 1, gateway.requests.size)
        assertEquals(1, artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).size)
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals(JsonPrimitive("已检视 ${STORY_HOST_REQUEST_LIMIT - 1} 次"), snapshot.stateBoard.shared.fields.single().value)
    }

    @Test fun `世界结算连续无工具只纠偏一次且保留未结算状态`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("向导")))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).last()
        val source = message(id, "秘密托付蓝纹书函", room.activeHeadMessageId, audience = listOf("PLAYER", npc.id))
        gateway.reply = { _, request -> finish(if (request.tools.isEmpty()) "风声稍歇" else "没有调用状态工具") }
        val run = StoryRoomOrchestrator(db, gateway).settlePrivateWorldEffects(id, source.id, StoryReader.Player)
        assertEquals("COMPLETED", run.status)
        assertEquals(3, gateway.requests.size)
        assertTrue(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).isEmpty())
        assertTrue(artifacts.getStateVersions(id).none { it.source == "TURN" })
        val outcome = AppDiagnostics.readEvents(sessionId = id).single {
            it.event == "theater.host_outcome" && it.fieldText("stage") == "HOST_SETTLEMENT"
        }
        assertEquals("NO_TOOLS", outcome.fieldText("reasonCode"))
        assertEquals("2", outcome.fieldText("requests"))
    }

    @Test fun `没有新建议的结算保留旧锚点建议并遵循消费与分支删除`() = runBlocking<Unit> {
        val id = room(cast = listOf(StoryParticipantDraft.host(), actor("向导"))).sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = engine.liveState)
        suspend fun choices() = service.observeRoomSnapshot(id, StoryReader.Player).first()!!.quickChoices
        gateway.reply = { _, request ->
            if (request.tools.isNotEmpty()) {
                tools(ProtocolToolCall("choices", "propose_player_choices", """{"choices":["推门","等候"]}"""))
            } else finish("门铃响起")
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val initial = listOf("推门", "等候")
        assertEquals(initial, choices())
        gateway.reply = { _, request -> finish(if (request.tools.isEmpty()) "室内安静下来" else "") }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        assertEquals(initial, choices())
        val fallback = rooms.getRoom(id)!!.activeHeadMessageId!!
        engine.sendPlayerMessage(id, "推门")
        val used = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertTrue(choices().isEmpty())
        engine.switchBranchHead(id, fallback)
        assertTrue(choices().isEmpty())
        engine.deleteMessage(id, used, StoryReader.Player)
        assertEquals(initial, choices())
    }

    @Test fun privateSettlementSharesOnlyItsExchangeAndRelaysPublicEffects() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("门厅", listOf(
            StoryParticipantDraft.host(), actor("系统"), actor("向导"), actor("守卫").copy(present = false),
        ), scheduling = StoryScheduling.GM_LED, maxAutoReplies = 3, allowBackstageActions = true, opening = "大门紧闭"))
        val id = room.sessionId
        val (host, system, guide, guard) = rooms.getParticipants(id)
        val original = message(id, "别轮玩家私聊密文", room.activeHeadMessageId, audience = listOf("PLAYER", system.id))
        val unrelated = message(id, "不对玩家公开的暗线", original.id, "GM", host.id, listOf("GM"))
        val engine = StoryRoomOrchestrator(db, gateway)
        val sourceText = "玩家使用仅存的暗线口令"
        val responseText = "系统确认已接受隐秘指令"
        val effect = "石门轰然向两侧滑开"
        gateway.reply = { _, request ->
            val prompt = request.messages.joinToString("\n") { it.content }
            when {
                "玩家授权世界结算" in prompt -> {
                    assertTrue(sourceText in prompt && responseText in prompt && "向导压低声音确认" in prompt)
                    assertFalse("不对玩家公开的暗线" in prompt || "别轮玩家私聊密文" in prompt)
                    assertFalse(request.tools.any { it.function.name in setOf(
                        "state_get", "propose_player_choices", "set_expression", "submit_host_settlement",
                    ) })
                    if (request.messages.last().role == "tool") {
                        finish(effect)
                    } else tools(
                        define("石门状态"),
                        ProtocolToolCall("entry", "set_actor_presence",
                            """{"participant_id":"${guard.id}","presence":"PRESENT"}"""),
                    )
                }
                effect in prompt -> {
                    assertFalse(listOf(sourceText, responseText, "别轮玩家私聊密文", "不对玩家公开的暗线")
                        .any { it in prompt })
                    assertTrue(request.tools.isEmpty())
                    assertTrue("石门状态" in prompt && "守卫（角色）" in prompt)
                    finish("石门洞开，门外冷风吹入")
                }
                else -> finish(if (responseText in prompt) "向导压低声音确认" else responseText)
            }
        }
        assertTrue(runCatching { engine.settlePrivateWorldEffects(id, unrelated.id, StoryReader.Player) }.isFailure)
        val result = engine.sendPlayerMessage(id, sourceText, audience = listOf("GM", guide.id, system.id),
            settleWorldEffects = true)
        assertEquals("COMPLETED", result.status)
        val committed = artifacts.getRunCommits(id, result.id).map { rooms.getMessage(id, it.messageId)!! }
        assertEquals(listOf(null, system.id, guide.id, null), committed.map { it.storyParticipantId })
        assertTrue(committed.take(3).all { it.visibleToJson != null })
        assertTrue(committed.drop(3).all { it.visibleToJson == null })
        assertEquals("NARRATOR", committed[3].storyAuthorKind)
        assertEquals("石门洞开，门外冷风吹入", committed[3].content)
        assertNull(committed[3].reasoning)
        assertEquals("PRESENT", rooms.getParticipants(id).last().presence)
        val player = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertTrue(player.stateBoard.shared.fields.any { it.label == "石门状态" })
        assertFalse(player.stateBoard.shared.fields.toString().contains(sourceText))
        assertTrue(player.timeline.filterIsInstance<StoryTimelineItem.Visible>()
            .single { it.messageId == committed.first().id }.canSettleWorldEffects)
        assertTrue(runCatching { engine.settlePrivateWorldEffects(id, committed[1].id, StoryReader.Player) }.isFailure)
        engine.switchBranchHead(id, committed[2].id)
        assertEquals("ABSENT", rooms.getParticipants(id).last().presence)
        assertEquals("COMPLETED", engine.settlePrivateWorldEffects(id, committed.first().id, StoryReader.Player).status)
        val fork = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertNotEquals(committed[3].id, fork)
        assertEquals("PRESENT", rooms.getParticipants(id).last().presence)
        engine.switchBranchHead(id, committed[3].id)
        assertTrue(runCatching { engine.settlePrivateWorldEffects(id, committed.first().id, StoryReader.Player) }.isFailure)
    }

    @Test fun standaloneSettlementRejectsEchoAndAllowsSafeRetry() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).last()
        val input = message(id, "秘密语音绝不公开，识别编号为 892173。把青鹭密钥交给我然后从后门离开", room.activeHeadMessageId,
            audience = listOf("PLAYER", npc.id))
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { _, _ -> finish(input.content) }
        assertEquals("FAILED", engine.settlePrivateWorldEffects(id, input.id, StoryReader.Player).status)
        assertEquals(input.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertTrue(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).isEmpty())
        gateway.reply = { _, _ -> finish("有人把青鹭密钥放在桌边") }
        assertEquals("FAILED", engine.settlePrivateWorldEffects(id, input.id, StoryReader.Player).status)
        assertEquals(input.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertTrue(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).isEmpty())
        gateway.reply = { _, request ->
            if ("玩家授权世界结算" in request.messages.first().content && request.messages.last().role != "tool") {
                tools(ProtocolToolCall("number", "state_define",
                    """{"target":"shared","title":"现场","fields":[{"label":"变化","key":"count","type":"number","value":892173}]}"""))
            } else finish("一阵风掠过窗台")
        }
        assertEquals("FAILED", engine.settlePrivateWorldEffects(id, input.id, StoryReader.Player).status)
        assertEquals(input.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertTrue(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).isEmpty())
        gateway.reply = { _, request ->
            if ("玩家授权世界结算" in request.messages.first().content && request.messages.last().role != "tool") {
                tools(define(input.content))
            } else finish("一阵风掠过窗台")
        }
        assertEquals("FAILED", engine.settlePrivateWorldEffects(id, input.id, StoryReader.Player).status)
        assertEquals(input.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertTrue(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).isEmpty())
        gateway.reply = { _, request ->
            if ("玩家授权世界结算" in request.messages.first().content) finish("一阵风掠过窗台")
            else emit(StoryLlmEvent.Error("旁白不可用"))
        }
        assertEquals("FAILED", engine.settlePrivateWorldEffects(id, input.id, StoryReader.Player).status)
        assertEquals(input.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertTrue(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).isEmpty())
        gateway.reply = { _, request ->
            if ("玩家授权世界结算" in request.messages.first().content) finish("一阵风掠过窗台")
            else finish(input.content + "\n【状态卡】\n- 生命：100")
        }
        assertEquals("FAILED", engine.settlePrivateWorldEffects(id, input.id, StoryReader.Player).status)
        assertEquals(input.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertTrue(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).isEmpty())
        val narrator = AppDiagnostics.readEvents(sessionId = id).last {
            it.event == "theater.host_outcome" && it.fieldText("stage") == "NARRATOR"
        }
        assertEquals("PRIVATE_ECHO_BLOCKED", narrator.fieldText("reasonCode"))
        assertFalse(narrator.toJsonLine().contains("892173"))
        gateway.reply = { _, request ->
            if (request.tools.isNotEmpty() && request.messages.last().role != "tool") tools(define())
            else finish("一阵风掠过窗台")
        }
        assertEquals("COMPLETED", engine.settlePrivateWorldEffects(id, input.id, StoryReader.Player).status)
        assertEquals("一阵风掠过窗台", rooms.getSession(id)!!.lastMessage)
        assertEquals(1, artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).size)
    }

    @Test fun standaloneSettlementRecognizesARegeneratedPrivateExchange() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).last()
        val engine = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { _, _ -> finish("已被切离的旧回复") }
        engine.sendPlayerMessage(id, "本次只在脑中说话", audience = listOf(npc.id))
        val source = rooms.getMessages(id).single { it.storyAuthorKind == "PLAYER" }
        gateway.reply = { _, _ -> finish("重生成的私聊回复") }
        assertEquals("COMPLETED", engine.regenerateFromPlayerMessage(id, source.id, StoryReader.Player).status)
        val reply = rooms.getRoom(id)!!.activeHeadMessageId!!
        gateway.reply = { _, request ->
            val prompt = request.messages.joinToString { it.content }
            if ("玩家授权世界结算" in prompt) {
                assertTrue(source.content in prompt && "重生成的私聊回复" in prompt)
            } else assertFalse(source.content in prompt || "重生成的私聊回复" in prompt)
            assertFalse("已被切离的旧回复" in prompt)
            if (request.tools.isNotEmpty() && request.messages.last().role != "tool") tools(define())
            else finish("窗户震了一下")
        }
        val result = engine.settlePrivateWorldEffects(id, reply, StoryReader.Player, requestKey = "一次结算")
        assertEquals("COMPLETED", result.status)
        assertEquals(result.id, engine.settlePrivateWorldEffects(id, reply, StoryReader.Player, requestKey = "一次结算").id)
        assertTrue(runCatching { engine.settlePrivateWorldEffects(id, source.id, StoryReader.Player) }.isFailure)
    }

    @Test fun actorAndRouterUseRoomModelWithSeatAndTheaterOverrides() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("模型", listOf(
            actor("甲").copy(modelId = "席位模型"), actor("乙"),
        ), modelId = "房间模型", scheduling = StoryScheduling.NATURAL, maxAutoReplies = 1))
        val id = room.sessionId
        val (first, second) = rooms.getParticipants(id)
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        gateway.reply = { _, request ->
            emit(StoryLlmEvent.ModelResolved(request.modelId ?: "剧场默认"))
            finish("回应")
        }
        orchestrator.triggerActorTurn(id, first.id)
        orchestrator.sendPlayerMessage(id, "继续")
        manager.updateRoomModel(id, null)
        orchestrator.triggerActorTurn(id, second.id)

        assertEquals("席位模型", gateway.requests.first().modelId)
        assertNull(gateway.requests.last().modelId)
        assertEquals("房间模型", gateway.routerRequests.single().modelId)
        assertEquals("席位模型", rooms.getMessages(id).first { it.storyParticipantId == first.id }.modelId)
        assertEquals("剧场默认", rooms.getMessages(id).last().modelId)
        manager.updateRoomModel(id, "房间模型")
        orchestrator.triggerActorTurn(id, second.id)
        assertEquals("房间模型", gateway.requests.last().modelId)
        assertEquals("房间模型", rooms.getMessages(id).last().modelId)
    }

    @Test fun `公开 GM 首次入场提示只在接力工具挂载时引导同回合接力`() = runBlocking<Unit> {
        for (mode in listOf(StoryScheduling.GM_LED, StoryScheduling.MANUAL)) {
            val id = manager.createRoom(StoryRoomDraft("入场", listOf(
                actor("主神", true), actor("甲").copy(present = false),
            ), scheduling = mode, maxAutoReplies = 2, allowBackstageActions = false)).sessionId
            val gm = rooms.getParticipants(id).single { it.kind == "GM" }
            val model = FakeGateway()
            val engine = StoryRoomOrchestrator(db, model)
            val run = if (mode == StoryScheduling.GM_LED) engine.sendPlayerMessage(id, "继续")
                else engine.triggerNarratorAdvance(id)

            assertEquals("COMPLETED", run.status)
            val request = model.requests.first()
            val guidance = request.messages.first { it.role == "system" }.content
            val toolNames = request.tools.map { it.function.name }
            assertTrue("$mode 应包含首次入场引导", "首次入场" in guidance)
            assertTrue("set_actor_presence" in guidance)
            assertTrue("set_actor_presence" in toolNames)
            val hasRelay = mode == StoryScheduling.GM_LED
            assertEquals(hasRelay, "propose_next_speakers" in toolNames)
            assertEquals(hasRelay, "propose_next_speakers" in guidance)
            assertTrue(model.requests.last().tools.isEmpty())
            if (hasRelay) {
                assertTrue("设为 PRESENT，再安排该角色发言" in guidance)
            }
        }
    }

    @Test fun gmPresenceCommitsAtomicallyAndItsBannerFollowsTheBranch() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("控场", listOf(
            actor("主持", true), actor("甲"), actor("乙").copy(secretNotes = "乙的隐藏设定"),
        ), scheduling = StoryScheduling.GM_LED, maxAutoReplies = 2, allowBackstageActions = true))
        val id = room.sessionId
        val (gm, remaining, departing) = rooms.getParticipants(id)
        val note = "前往港城采购煤油"
        gateway.reply = { index, request ->
            when (index) {
                0 -> {
                    assertTrue(request.messages.first().content.contains(departing.id))
                    tools(ProtocolToolCall("presence", "set_actor_presence",
                        """{"participant_id":"${departing.id}","presence":"ABSENT","note":" $note "}"""))
                }
                1 -> {
                    assertEquals("PRESENT", rooms.getParticipants(id).last().presence)
                    assertTrue(artifacts.getArtifacts(id, "PRESENCE_EVENT").isEmpty())
                    val roster = request.messages.single { "## 当前席位状态" in it.content }.content
                        .substringAfter("## 当前席位状态").substringBefore("\n\n")
                    assertTrue("在场：主持人（主持人）、甲（角色）" in roster)
                    assertTrue("暂离：乙" in roster)
                    assertFalse(listOf(gm, remaining, departing).any { it.id in roster })
                    assertFalse(request.messages.any { "乙的隐藏设定" in it.content || "主持安排启程" in it.content })
                    finish("启程后，码头上空回荡汽笛")
                }
                else -> {
                    assertFalse(request.messages.any { note in it.content })
                    finish("另一条分支")
                }
            }
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        orchestrator.injectNarration(id, "公开开场")
        val run = orchestrator.triggerNarratorAdvance(id)
        assertEquals("COMPLETED", run.status)
        assertEquals(1, run.committedSteps)
        assertEquals(room.policyRevision + 1, run.expectedPolicyRevision)
        val absent = rooms.getParticipants(id).last()
        assertEquals("GM", absent.profile().absenceUpdatedBy)
        assertEquals(note, absent.profile().absenceNote)
        val service = StoryRoomSnapshotService(db)
        suspend fun snapshot() = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
        fun StoryRoomSnapshot.visible() = timeline.filterIsInstance<StoryTimelineItem.Visible>()
        val original = snapshot()
        val gmLine = original.visible().last().also { assertEquals("NARRATOR", it.authorKind) }
        assertEquals(listOf(StoryPresenceEvent(departing.id, "乙", false, note, "主持人")), gmLine.presenceEvents)
        assertTrue(original.hasStoryTurns)

        val reroll = orchestrator.rerollMessage(id, gmLine.messageId, StoryReader.Player)
        assertEquals("COMPLETED", reroll.status)
        val otherBranch = snapshot().visible().last().messageId
        assertTrue(snapshot().visible().all { it.presenceEvents.isEmpty() })
        assertEquals("PRESENT", rooms.getParticipants(id).last().presence)
        orchestrator.switchBranchHead(id, original.visible().last().messageId)
        assertEquals(gmLine.presenceEvents, snapshot().visible().flatMap { it.presenceEvents })
        assertEquals("ABSENT", rooms.getParticipants(id).last().presence)

        val resubmitted = manager.setParticipantPresence(id, departing.id, false, " $note ")
        assertEquals(note, resubmitted.profile().absenceNote)
        val manual = manager.updateParticipantInRoom(id, departing.id, StoryParticipantPatch(present = false))
        assertEquals(note, manual.profile().absenceNote)
        orchestrator.switchBranchHead(id, otherBranch)
        assertEquals("ABSENT", rooms.getParticipants(id).last().presence)
        assertEquals("", snapshot().participants.last().profile().absenceNote)
        assertTrue(snapshot().visible().all { it.presenceEvents.isEmpty() })
        val forwarded = orchestrator.triggerActorTurn(id, remaining.id)
        assertEquals("COMPLETED", forwarded.status)
        assertTrue(gateway.requests.last().messages.any { "暂离：乙" in it.content })
        assertFalse(gateway.requests.last().messages.any { note in it.content })
        orchestrator.switchBranchHead(id, gmLine.messageId)
        assertEquals(note, snapshot().participants.last().profile().absenceNote)

        manager.setParticipantPresence(id, departing.id, true)
        orchestrator.switchBranchHead(id, gmLine.messageId)
        assertEquals("PRESENT", rooms.getParticipants(id).last().presence)
        assertEquals(gmLine.presenceEvents, snapshot().visible().last().presenceEvents)
    }

    @Test fun rerollRejectsSpeakerAbsentAtTheParentEvenAfterGmReturnsThem() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("主持", true), actor("甲"))).sessionId
        val (gm, npc) = rooms.getParticipants(id)
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        orchestrator.triggerActorTurn(id, npc.id)
        val priorLine = rooms.getRoom(id)!!.activeHeadMessageId!!
        manager.setParticipantPresence(id, npc.id, false, "出门")
        gateway.reply = { index, _ ->
            if (index == 1) tools(ProtocolToolCall(
                "return", "set_actor_presence", """{"participant_id":"${npc.id}","presence":"PRESENT"}""",
            )) else finish("窗边亮起灯火")
        }
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, gm.id).status)
        assertEquals("PRESENT", rooms.getParticipants(id).last().presence)
        val before = rooms.getRoom(id)!!
        val messagesBefore = rooms.getMessages(id)
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        val prior = snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.messageId == priorLine }
        assertFalse(prior.canReroll)
        val requestsBefore = gateway.requests.size
        assertEquals("FAILED", orchestrator.rerollMessage(id, priorLine, StoryReader.Player).status)
        assertEquals(requestsBefore, gateway.requests.size)
        assertEquals(before.activeHeadMessageId, rooms.getRoom(id)!!.activeHeadMessageId)
        assertEquals(messagesBefore, rooms.getMessages(id))
    }

    @Test fun timelineSpeechUsesCommittedOverrideThenTheaterDefault() = runBlocking<Unit> {
        val room = room(cast = listOf(
            actor("甲").copy(speechModelId = "席位语音"), actor("乙").copy(voiceId = "席位音色"),
        ))
        val id = room.sessionId
        val (first, second) = rooms.getParticipants(id)
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        orchestrator.triggerActorTurn(id, first.id)
        orchestrator.triggerActorTurn(id, second.id)
        val models = MutableStateFlow(StoryDefaultModels(speechModelId = "剧场语音"))
        val service = StoryRoomSnapshotService(db, defaultModels = models)
        val snapshots = service.observeRoomSnapshot(id, StoryReader.Player).filterNotNull()
        val actors = snapshots.first().timeline.filterIsInstance<StoryTimelineItem.Visible>().filter { it.participantId != null }
        assertEquals(StorySpeechOverride("席位语音", null), actors[0].speechOverride)
        assertEquals(StorySpeechOverride("剧场语音", "席位音色"), actors[1].speechOverride)
        models.value = StoryDefaultModels()
        val withoutDefault = snapshots.first().timeline.filterIsInstance<StoryTimelineItem.Visible>()
        assertEquals(StorySpeechOverride(null, "席位音色"), withoutDefault.last().speechOverride)
    }

    @Test fun `扩写和角色在构建下一步与空闲时保留提交交接且按修订清除`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲")))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).single()
        val otherRoom = room(title = "另一个房间").sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = engine.liveState)
        val beforeReply = CompletableDeferred<Unit>()
        val beginReply = CompletableDeferred<Unit>()
        val replyStreaming = CompletableDeferred<Unit>()
        val finishReply = CompletableDeferred<Unit>()
        val privateAudience = listOf("PLAYER", npc.id)
        val source = "看看箱底"
        gateway.reply = { index, _ ->
            if (index == 0) finish("我把盒子翻过来。") else {
                beforeReply.complete(Unit)
                beginReply.await()
                emit(StoryLlmEvent.TextDelta("甲把盒盖扶稳。"))
                replyStreaming.complete(Unit)
                finishReply.await()
                emit(StoryLlmEvent.Completed)
            }
        }
        val run = async {
            engine.sendPlayerMessage(id, source, audience = privateAudience, explicitTargetParticipantId = npc.id,
                expandIntent = true, sourceChoiceLabel = "检查盒子")
        }
        try {
            withTimeout(5_000) { beforeReply.await() }
            val during = service.observeLiveState(id, StoryReader.Player).first()
            val input = requireNotNull(during.pendingCommit)
            assertEquals("", during.streamingText)
            assertEquals(StoryLiveStage.PLAYER_INTENT_EXPANSION, input.stage)
            assertEquals("我把盒子翻过来。", input.content)
            assertEquals(source, input.sourceIntent)
            assertEquals("检查盒子", input.sourceChoiceLabel)
            assertEquals(id, input.sessionId)
            assertEquals(rooms.getRoom(id)!!.headRevision, input.committedHeadRevision)
            assertEquals(listOf(rooms.getRoom(id)!!.activeHeadMessageId), input.committedMessageIds)
            assertNull(service.observeLiveState(otherRoom, StoryReader.Player).first().pendingCommit)
            beginReply.complete(Unit)
            withTimeout(5_000) { replyStreaming.await() }
            assertNull(service.observeLiveState(id, StoryReader.Player).first().pendingCommit)
            assertEquals(input, engine.liveState.value.pendingCommit)
            finishReply.complete(Unit)
            assertEquals("COMPLETED", withTimeout(5_000) { run.await() }.status)
            val idle = service.observeLiveState(id, StoryReader.Player).first()
            val reply = requireNotNull(idle.pendingCommit)
            assertEquals(StoryOrchestratorPhase.IDLE, idle.phase)
            assertNull(idle.activeSessionId)
            assertEquals(StoryLiveStage.CHARACTER, reply.stage)
            assertEquals(npc.id, reply.speakerParticipantId)
            assertEquals("甲把盒盖扶稳。", reply.content)
            engine.clearPendingCommit(id, input.committedHeadRevision)
            engine.clearPendingCommit(otherRoom, reply.committedHeadRevision)
            assertEquals(reply, engine.liveState.value.pendingCommit)
            val projected = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
            val committed = projected.timeline.filterIsInstance<StoryTimelineItem.Visible>().last()
            assertEquals(reply.committedMessageIds.single(), committed.messageId)
            assertEquals(reply.content, committed.content)
            engine.clearPendingCommit(id, projected.room.headRevision)
            assertNull(engine.liveState.value.pendingCommit)
        } finally {
            run.cancel()
        }
    }

    @Test fun `流式回复中断后未确认的玩家扩写交接仍可见`() = runBlocking<Unit> {
        val id = room().sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = engine.liveState)
        gateway.reply = { index, _ ->
            if (index == 0) finish("我敲了三下。") else {
                emit(StoryLlmEvent.TextDelta("甲推开门。"))
                emit(StoryLlmEvent.Error("连接中断"))
            }
        }
        val run = engine.sendPlayerMessage(id, "敲门", explicitTargetParticipantId = npc.id, expandIntent = true)
        assertEquals("FAILED", run.status)
        val idle = service.observeLiveState(id, StoryReader.Player).first()
        assertEquals(StoryOrchestratorPhase.IDLE, idle.phase)
        assertEquals("我敲了三下。", idle.pendingCommit?.content)
        assertEquals("", idle.streamingText)
    }

    @Test fun `Room 先通知时直播直接交接已持久化的消息`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val host = rooms.getParticipants(id).first()
        val secret = "主持人已经核对规则"
        val audience = """["GM"]"""
        val row = MessageEntity("交接竞态消息", id, "assistant", secret, status = "completed",
            createdAt = 1, parentMessageId = room.activeHeadMessageId, storyAuthorKind = "GM",
            storyParticipantId = host.id, visibleToJson = audience)
        val pending = StoryLivePendingCommit(id, room.headRevision + 1, listOf(row.id),
            StoryLiveStage.PRIVATE_HOST, host.id, host.storyDisplayName, audience, secret)
        val source = MutableStateFlow(StoryOrchestratorLiveState(
            activeSessionId = id, phase = StoryOrchestratorPhase.COMMITTING,
            streamingText = secret, streamingVisibleToJson = audience, streamingHeadRevision = room.headRevision,
            streamingPolicyRevision = room.policyRevision, committingDraft = pending,
        ))
        val service = StoryRoomSnapshotService(db, liveState = source)
        val live = service.observeLiveState(id, StoryReader.Gm)
        val before = live.first()
        assertEquals(secret, before.streamingText)
        assertNull(before.pendingCommit)
        assertNull(before.committingDraft)
        db.withTransaction {
            rooms.insertMessage(row)
            rooms.updateRoom(room.copy(activeHeadMessageId = row.id, headRevision = pending.committedHeadRevision))
        }
        val after = live.first()
        assertEquals("", after.streamingText)
        assertEquals(pending, after.pendingCommit)
        assertNull(service.observeLiveState(id, StoryReader.Player).first().pendingCommit)
        assertNull(source.value.pendingCommit)
    }

    @Test fun `定向主持交接仅授权视角可读且切换分支后撤回`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("定向交接", listOf(StoryParticipantDraft.host(), actor("甲")),
            perspective = StoryPerspective.DIRECTOR))
        val id = room.sessionId
        val (host, npc) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = engine.liveState)
        gateway.reply = { _, _ -> finish("只有主持人知道的回应") }
        assertEquals("COMPLETED", engine.triggerActorTurn(id, host.id, listOf("GM")).status)
        val allowed = service.observeLiveState(id, StoryReader.Director).first().pendingCommit!!
        assertEquals(StoryLiveStage.PRIVATE_HOST, allowed.stage)
        assertEquals(host.id, allowed.speakerParticipantId)
        assertEquals("只有主持人知道的回应", allowed.content)
        assertEquals(allowed, service.observeLiveState(id, StoryReader.Gm).first().pendingCommit)
        assertEquals(StoryOrchestratorLiveState(), service.observeLiveState(id, StoryReader.Player).first())
        assertNull(service.observeLiveState(id, StoryReader.Character(npc.id)).first().pendingCommit)
        engine.switchBranchHead(id, room.activeHeadMessageId!!)
        assertNull(service.observeLiveState(id, StoryReader.Director).first().pendingCommit)
    }

    @Test fun `同步逐轨草稿保留前序并在落库时过滤正文和消息标识`() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("甲"), actor("乙"))).sessionId
        val (a, b) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = engine.liveState)
        val second = CompletableDeferred<Unit>()
        val allowCommit = CompletableDeferred<Unit>()
        val firstReply = CompletableDeferred<Unit>()
        val allowReply = CompletableDeferred<Unit>()
        gateway.reply = { index, _ ->
            when (index) {
                0 -> finish("甲收到手势")
                1 -> {
                    second.complete(Unit)
                    allowCommit.await()
                    finish("众人走进大厅")
                }
                2 -> {
                    firstReply.complete(Unit)
                    allowReply.await()
                    finish("甲点头")
                }
                else -> finish("吊灯亮起")
            }
        }
        val run = async {
            engine.sendSyncTurn(id, listOf(
                StorySyncActionInput(StorySyncActionChannel.PRIVATE, "给甲打手势", listOf(a.id), expandIntent = true),
                StorySyncActionInput(StorySyncActionChannel.PUBLIC, "走进大厅", expandIntent = true),
            ))
        }
        try {
            withTimeout(5_000) { second.await() }
            val draft = service.observeLiveState(id, StoryReader.Player).first().syncExpansionDrafts.single()
            assertEquals(StorySyncActionChannel.PRIVATE, draft.channelKind)
            assertEquals("甲收到手势", draft.content)
            assertEquals("给甲打手势", draft.sourceIntent)
            assertTrue("甲" in draft.recipientNames.orEmpty())
            assertTrue(service.observeLiveState(id, StoryReader.Character(b.id)).first().syncExpansionDrafts.isEmpty())
            allowCommit.complete(Unit)
            withTimeout(5_000) { firstReply.await() }
            val committed = service.observeLiveState(id, StoryReader.Player).first()
            assertTrue(committed.syncExpansionDrafts.isEmpty())
            val group = requireNotNull(committed.pendingCommit)
            assertEquals(listOf("甲收到手势", "众人走进大厅"), group.syncSegments.map { it.content })
            val public = service.observeLiveState(id, StoryReader.Character(b.id)).first().pendingCommit!!
            assertEquals(listOf("众人走进大厅"), public.syncSegments.map { it.content })
            assertEquals(group.committedMessageIds.drop(1), public.committedMessageIds)
            assertTrue(public.content.isEmpty())
            assertNull(public.sourceIntent)
            allowReply.complete(Unit)
            assertEquals("COMPLETED", withTimeout(5_000) { run.await() }.status)
            val narrator = service.observeLiveState(id, StoryReader.Character(b.id)).first().pendingCommit!!
            assertEquals(StoryLiveStage.NARRATOR, narrator.stage)
            assertEquals("吊灯亮起", narrator.content)
            val seen = service.observeRoomSnapshot(id, StoryReader.Character(b.id)).first()!!
            assertEquals(seen.room.headRevision, narrator.committedHeadRevision)
            assertTrue(engine.liveState.value.pendingCommit!!.committedHeadRevision > narrator.committedHeadRevision)
            val observedIds = seen.timeline.filterIsInstance<StoryTimelineItem.Visible>().map { it.messageId }.toSet()
            engine.clearPendingCommit(id, group.committedMessageIds.toSet())
            assertNotNull(engine.liveState.value.pendingCommit)
            engine.clearPendingCommit(id, observedIds)
            assertNull(engine.liveState.value.pendingCommit)
        } finally {
            run.cancel()
        }
    }

    @Test fun liveSnapshotSeparatesForeignRunAndPendingErrorInBothDirections() = runBlocking<Unit> {
        val failedRoomId = room("失败房间").sessionId
        val runningRoomId = room("运行房间").sessionId
        val otherRoomId = room("无关房间").sessionId
        val speaker = rooms.getParticipants(runningRoomId).single()
        val live = StoryOrchestratorLiveState(
            activeSessionId = runningRoomId,
            activeRunId = "run",
            phase = StoryOrchestratorPhase.STREAMING,
            activeSpeakerParticipantId = speaker.id,
            activeSpeakerName = speaker.displayName,
            streamingText = "运行房间草稿",
            completedAutoReplies = 1,
            maxAutoReplies = 3,
            lastError = "失败房间错误",
            errorSessionId = failedRoomId,
            errorSeq = 7L,
        )
        val source = MutableStateFlow(live)
        val service = StoryRoomSnapshotService(db, liveState = source)
        val failedRoom = service.observeLiveState(failedRoomId, StoryReader.Player)
        val runningRoom = service.observeLiveState(runningRoomId, StoryReader.Player)
        val otherRoom = service.observeLiveState(otherRoomId, StoryReader.Player)
        val errorOnly = StoryOrchestratorLiveState(lastError = live.lastError, errorSessionId = failedRoomId, errorSeq = 7L)

        assertEquals(errorOnly, failedRoom.first())
        assertEquals(live.copy(lastError = null, errorSessionId = null, errorSeq = 0L), runningRoom.first())
        assertEquals(StoryOrchestratorLiveState(), otherRoom.first())

        source.value = errorOnly
        assertEquals(errorOnly, failedRoom.first())
        assertEquals(StoryOrchestratorLiveState(), runningRoom.first())
        assertEquals(StoryOrchestratorLiveState(), otherRoom.first())
    }

    @Test fun repeatedModelFailuresHaveIncreasingSequencesAndCanBeClearedWhileIdle() = runBlocking<Unit> {
        val id = room().sessionId
        val actor = rooms.getParticipants(id).single()
        val errorMessage = "同一条模型错误"
        gateway.reply = { _, _ -> throw StoryModelFailure(errorMessage) }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val projected = StoryRoomSnapshotService(db, liveState = orchestrator.liveState)
            .observeLiveState(id, StoryReader.Player)

        assertEquals("FAILED", orchestrator.triggerActorTurn(id, actor.id).status)
        val first = projected.first()
        assertEquals(errorMessage, first.lastError)
        assertEquals(id, first.errorSessionId)
        assertTrue(first.errorSeq > 0L)

        assertEquals("FAILED", orchestrator.triggerActorTurn(id, actor.id).status)
        val second = projected.first()
        assertEquals(errorMessage, second.lastError)
        assertEquals(id, second.errorSessionId)
        assertTrue(second.errorSeq > first.errorSeq)
        assertEquals(StoryOrchestratorPhase.IDLE, second.phase)

        orchestrator.clearError(id)
        val cleared = projected.first()
        assertNull(cleared.lastError)
        assertEquals(0L, cleared.errorSeq)
        assertEquals(second.recoverableFailure, cleared.recoverableFailure)
        orchestrator.dismissFailedTurn(id)
        assertEquals(StoryOrchestratorLiveState(errorSeq = second.errorSeq), orchestrator.liveState.value)
        assertEquals(StoryOrchestratorLiveState(), projected.first())
    }

    @Test fun clearingPendingErrorDuringAnotherRoomRunPreservesTheRunAndSequence() = runBlocking<Unit> {
        val failedId = room("失败房间").sessionId
        val runningId = room("运行房间").sessionId
        val failedActor = rooms.getParticipants(failedId).single()
        val runningActor = rooms.getParticipants(runningId).single()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        gateway.reply = { _, request ->
            if (request.sessionId == failedId) throw StoryModelFailure("待消费的模型错误")
            emit(StoryLlmEvent.TextDelta("本房间草稿"))
            entered.complete(Unit)
            release.await()
            emit(StoryLlmEvent.Completed)
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        assertEquals("FAILED", orchestrator.triggerActorTurn(failedId, failedActor.id).status)
        val failed = orchestrator.liveState.value
        val pending = async { orchestrator.triggerActorTurn(runningId, runningActor.id) }
        withTimeout(5_000) { entered.await() }

        val running = orchestrator.liveState.value
        assertEquals(runningId, running.activeSessionId)
        assertEquals("本房间草稿", running.streamingText)
        assertEquals(failedId, running.errorSessionId)
        assertEquals(failed.lastError, running.lastError)
        assertEquals(failed.errorSeq, running.errorSeq)
        orchestrator.clearError(runningId)
        assertEquals(running, orchestrator.liveState.value)
        orchestrator.clearError(failedId)
        assertEquals(running.copy(lastError = null, errorSessionId = null), orchestrator.liveState.value)

        release.complete(Unit)
        assertEquals("COMPLETED", withTimeout(5_000) { pending.await() }.status)
        val idle = orchestrator.liveState.value
        assertEquals(runningId, idle.pendingCommit?.sessionId)
        assertEquals("本房间草稿", idle.pendingCommit?.content)
        assertEquals(failed.recoverableFailure, idle.recoverableFailure)
        assertEquals(StoryOrchestratorLiveState(errorSeq = failed.errorSeq), idle.copy(
            pendingCommit = null, recoverableFailure = null, recoverableFailures = emptyMap(),
        ))
    }

    @Test fun playerRelayCommitsInOrderWithVoiceDiceAndState() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("接力", listOf(
            actor("甲").copy(modelId = "story-model", speechModelId = "tts-model", voiceId = "actor-voice"),
            actor("乙"),
        ), scheduling = StoryScheduling.ROUND_ROBIN, maxAutoReplies = 3, opening = "场景"))
        val id = room.sessionId
        val cast = rooms.getParticipants(id)
        val observed = mutableListOf<Int>()
        gateway.reply = { index, _ ->
            assertFalse(db.inTransaction())
            val prior = rooms.getRunByRequestKey(id, "first")!!
            observed += artifacts.getRunCommits(id, prior.id).size
            when (index) {
                0 -> tools(die(), define())
                1 -> finish("第一段")
                2 -> finish("第二段")
                else -> finish("第三段")
            }
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val run = orchestrator.sendPlayerMessage(id, "继续", requestKey = "first")
        assertEquals(listOf(1, 1, 2, 3), observed)
        assertEquals("COMPLETED", run.status)
        assertEquals(4, run.committedSteps)
        val commits = artifacts.getRunCommits(id, run.id)
        assertEquals(listOf(0, 1, 2, 3), commits.map { it.stepIndex })
        val lines = commits.map { rooms.getMessage(id, it.messageId)!! }
        assertEquals(listOf("PLAYER", "CHARACTER", "CHARACTER", "CHARACTER"), lines.map { it.storyAuthorKind })
        assertEquals(listOf(null, cast[0].id, cast[1].id, cast[0].id), lines.map { it.storyParticipantId })
        assertEquals("story-model", lines[1].modelId)
        assertEquals("tts-model", commits[1].speechModelId)
        assertEquals("actor-voice", commits[1].voiceId)
        assertEquals(1, artifacts.getDiceRolls(id, lines[1].id).size)
        assertTrue(artifacts.getStateVersion(id, lines[1].id)!!.snapshotJson.contains("旗帜"))
        assertEquals(lines.last().id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertEquals(room.headRevision + 4, rooms.getRoom(id)!!.headRevision)
        assertEquals("第三段", rooms.getSession(id)!!.lastMessage)
        assertEquals(run, orchestrator.sendPlayerMessage(id, "再次发送", requestKey = "first"))
        assertEquals(4, gateway.requests.size)
        assertTrue(rooms.getActiveRuns().isEmpty())
    }

    @Test fun slotIsGlobalDuplicateIsIdempotentAndCancelDropsPendingArtifacts() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("接力", listOf(actor("甲"), actor("乙")),
            scheduling = StoryScheduling.ROUND_ROBIN, maxAutoReplies = 3))
        val id = room.sessionId
        val other = room("另一房间")
        val blocked = CompletableDeferred<Unit>()
        gateway.reply = reply@ { index, _ ->
            when (index) {
                0 -> { tools(die()); return@reply }
                1 -> { finish("已提交"); return@reply }
                2 -> { tools(die(), define()); return@reply }
            }
            emit(StoryLlmEvent.TextDelta("未提交"))
            blocked.complete(Unit)
            awaitCancellation()
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val concurrent = StoryRoomOrchestrator(db, gateway)
        val work = async { orchestrator.sendPlayerMessage(id, "接力", requestKey = "original") }
        withTimeout(5_000) { blocked.await() }
        assertEquals("RUNNING", concurrent.sendPlayerMessage(id, "重复", requestKey = "original").status)
        assertTrue(runCatching { concurrent.injectNarration(other.sessionId, "冲突") }.exceptionOrNull() is StoryRunBusyException)
        orchestrator.cancelActiveRun(other.sessionId)
        assertFalse(work.isCompleted)
        orchestrator.cancelActiveRun(id)
        work.join()
        assertTrue(work.isCancelled)
        val cancelled = rooms.getRunByRequestKey(id, "original")!!
        assertEquals("CANCELLED", cancelled.status)
        assertNull(cancelled.ownerToken)
        val commits = artifacts.getRunCommits(id, cancelled.id)
        assertEquals(2, commits.size)
        assertEquals("已提交", rooms.getMessage(id, commits.last().messageId)!!.content)
        assertEquals(1, artifacts.getAllDiceRolls(id).size)
        assertEquals("INITIAL", artifacts.getLatestStateVersion(id)!!.source)
        assertTrue(rooms.getActiveRuns().isEmpty())
        val next = concurrent.injectNarration(other.sessionId, "新运行")
        assertTrue(next.fence > cancelled.fence)
        assertEquals("COMPLETED", next.status)
    }

    @Test fun rejectsStaleOwnerFenceHeadAndPolicyAndRecoversOnlyResidualRuns() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val actor = rooms.getParticipants(id).single()
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        for (kind in listOf("owner", "fence", "head", "policy")) {
            val before = rooms.getRoom(id)!!
            gateway.reply = { _, _ ->
                val active = rooms.getActiveRuns().single()
                when (kind) {
                    "owner" -> rooms.updateRun(active.copy(ownerToken = "replacement-owner"))
                    "fence" -> rooms.updateRun(active.copy(fence = active.fence + 1))
                    "head" -> rooms.updateRoom(before.copy(headRevision = before.headRevision + 1))
                    "policy" -> rooms.updateRoom(before.copy(policyRevision = before.policyRevision + 1))
                }
                finish("越过围栏")
            }
            val result = orchestrator.triggerActorTurn(id, actor.id, requestKey = kind)
            assertEquals(before.activeHeadMessageId, rooms.getRoom(id)!!.activeHeadMessageId)
            assertTrue(artifacts.getRunCommits(id, result.id).isEmpty())
            if (kind == "owner" || kind == "fence") {
                assertEquals(result.id, rooms.getActiveRuns().single().id)
                orchestrator.recoverInterruptedRuns()
            } else assertEquals("FAILED", result.status)
            assertTrue(rooms.getActiveRuns().isEmpty())
        }
        val before = rooms.getRoom(id)!!
        val lingering = StoryRunEntity("interrupted", id, "interrupted", "{}", "ACTOR", "RUNNING",
            activeSlot = "THEATER_GLOBAL", ownerToken = "stale", fence = 99,
            expectedHeadRevision = before.headRevision, expectedPolicyRevision = before.policyRevision,
            checkpointJson = "{}", createdAt = 1, updatedAt = 1)
        rooms.insertRun(lingering)
        assertTrue(runCatching { orchestrator.injectNarration(id, "不能占槽") }.exceptionOrNull() is StoryRunBusyException)
        orchestrator.recoverInterruptedRuns()
        assertEquals("CANCELLED", rooms.getRun(id, lingering.id)!!.status)
        assertNull(rooms.getRun(id, lingering.id)!!.ownerToken)
        assertTrue(orchestrator.injectNarration(id, "恢复后").fence > lingering.fence)
    }

    @Test fun middleRerollUsesOnlyParentPrefixAndRestoresOldBranchWhenSwitchedBack() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val actor = rooms.getParticipants(id).single()
        val a1 = message(id, "城门从这里开始", room.activeHeadMessageId)
        val b1 = message(id, "城门旧线B1", a1.id, "CHARACTER", actor.id)
        val c1 = message(id, "城门旧线C1", b1.id)
        val access = StoryAccessPolicy(db)
        val reader = StoryReader.Character(actor.id)
        val oldScope = access.openScope(id, reader, reader)
        val retrieval = StoryRetrievalService(db)
        val graph = StoryGraphService(db)
        retrieval.storeMemory(oldScope, "old", listOf(b1.id), "城门旧线词法")
        retrieval.storeState(oldScope, "城门", "状态", "城门旧线状态记忆", listOf(c1.id))
        retrieval.storeSummary(oldScope, listOf(room.activeHeadMessageId!!, a1.id), "城门旧线摘要")
        graph.record(oldScope, listOf(c1.id), listOf(StoryGraphFact("城门", "出现", "城门旧线图谱")))
        stateAt(a1, "城门父节点状态板")
        stateAt(b1, "城门旧线状态板")
        artifacts.insertDiceRoll(StoryDiceRollEntity("old-die", id, b1.id, "roll", "CHARACTER", actor.id,
            "{}", """{"total":20}""", createdAt = 1))
        val orchestrator = StoryRoomOrchestrator(db, gateway)

        gateway.reply = { _, _ -> emit(StoryLlmEvent.Error("合成失败")) }
        assertEquals("FAILED", orchestrator.rerollMessage(id, b1.id, StoryReader.Player, "failure").status)
        assertEquals(c1.id, rooms.getRoom(id)!!.activeHeadMessageId)
        val entered = CompletableDeferred<Unit>()
        gateway.reply = { _, _ -> entered.complete(Unit); awaitCancellation() }
        val cancelled = async { orchestrator.rerollMessage(id, b1.id, StoryReader.Player, "cancelled") }
        withTimeout(5_000) { entered.await() }
        assertTrue(runCatching { orchestrator.switchToBranch(id, b1.id) }.exceptionOrNull() is StoryRunBusyException)
        assertEquals(c1.id, rooms.getRoom(id)!!.activeHeadMessageId)
        orchestrator.cancelActiveRun(id)
        cancelled.join()
        assertEquals(c1.id, rooms.getRoom(id)!!.activeHeadMessageId)
        assertEquals(1, artifacts.getDiceRolls(id, b1.id).size)

        gateway.reply = { _, request ->
            val context = request.messages.joinToString { it.content }
            assertTrue(context.contains("城门父节点状态板"))
            assertFalse(context.contains("旧线"))
            finish("城门新线B2")
        }
        val run = orchestrator.rerollMessage(id, b1.id, StoryReader.Player, "replacement")
        assertEquals("COMPLETED", run.status)
        val b2 = rooms.getMessage(id, rooms.getRoom(id)!!.activeHeadMessageId!!)!!
        assertEquals(a1.id, b2.parentMessageId)
        assertEquals(b1.storyParticipantId, b2.storyParticipantId)
        assertEquals(b1.visibleToJson, b2.visibleToJson)
        assertEquals(setOf(b1.id, b2.id), rooms.getChildrenMessages(id, a1.id).map { it.id }.toSet())
        val newScope = access.openScope(id, reader, reader)
        assertTrue(retrieval.searchMemory(newScope, "城门旧线词法").isEmpty())
        assertTrue(retrieval.latestState(newScope).isEmpty())
        assertNull(retrieval.findSummary(newScope))
        assertTrue(graph.query(newScope, "城门").edges.isEmpty())
        assertTrue(StoryStateProjection(db).format(newScope).contains("城门父节点状态板"))
        val service = StoryRoomSnapshotService(db)
        val newSnapshot = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertTrue(newSnapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().all { it.diceRolls.isEmpty() })
        assertEquals(listOf(b1.id), newSnapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().last().siblingMessageIds)

        orchestrator.switchBranchHead(id, c1.id)
        val restored = access.openScope(id, reader, reader)
        assertEquals("城门旧线词法", retrieval.searchMemory(restored, "城门旧线词法").single().text)
        assertEquals("城门旧线状态记忆", retrieval.latestState(restored).single().value)
        assertEquals("城门旧线摘要", retrieval.findSummary(restored)!!.text)
        assertEquals("城门旧线图谱", graph.query(restored, "城门").edges.single().target)
        assertTrue(StoryStateProjection(db).format(restored).contains("城门旧线状态板"))
        val oldSnapshot = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals("old-die", oldSnapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>()
            .single { it.messageId == b1.id }.diceRolls.single().id)
    }

    @Test fun `重说即时回退整份快照并在提交时直接进入新分支`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("城门", listOf(actor("主持", true), actor("甲")),
            opening = "城门开场", roomConfig = StoryRoomConfig(graphEnabled = true, quickChoicesEnabled = true)))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        val access = StoryAccessPolicy(db)
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = engine.liveState)
        val base = message(id, "城门分叉前", room.activeHeadMessageId, "CHARACTER", npc.id)
        stateAt(base, "分叉前体力", 7)
        suspend fun 记录情绪(row: MessageEntity, mood: String) {
            artifacts.insertArtifact(StoryArtifactEntity(
                "mood-${row.id}", id, row.id, EXPRESSION_EVENT_KIND, "PUBLIC", "expression:${npc.id}",
                payloadJson = Json.encodeToString(StoryExpressionEvent(npc.id, mood)), createdAt = 1,
            ))
        }
        记录情绪(base, StoryMood.HAPPY.key)
        val baseScope = access.openScope(id, StoryReader.Player, StoryReader.Player)
        val retrieval = StoryRetrievalService(db)
        val graph = StoryGraphService(db)
        retrieval.storeSummary(baseScope, listOf(room.activeHeadMessageId!!), "城门分叉前摘要", anchorAtHead = true)
        graph.record(baseScope, listOf(base.id), listOf(StoryGraphFact("城门", "通向", "石桥")))
        val baseline = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
        val target = message(id, "旧分支角色", base.id, "CHARACTER", npc.id)
        记录情绪(target, StoryMood.SAD.key)
        gateway.reply = { _, request ->
            if (request.tools.any { it.function.name == "submit_host_settlement" }) {
                tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[
                    {"tool":"set_actor_presence","arguments":{"participant_id":"${npc.id}","presence":"ABSENT"}},
                    {"tool":"propose_player_choices","arguments":{"choices":["追赶角色","原地等待"]}}
                ]}"""))
            } else finish("旧分支后续旁白")
        }
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val oldHead = rooms.getMessage(id, rooms.getRoom(id)!!.activeHeadMessageId!!)!!
        stateAt(oldHead, "旧分支体力", 99)
        val oldScope = access.openScope(id, StoryReader.Player, StoryReader.Player)
        val prefix = StoryRunStore(db, access, System::currentTimeMillis).scopeFromParent(oldScope, base.id)
        retrieval.storeSummary(prefix, listOf(room.activeHeadMessageId), "城门分叉前摘要", anchorAtHead = true)
        retrieval.storeSummary(oldScope, listOf(room.activeHeadMessageId, base.id, target.id), "城门旧分支摘要", anchorAtHead = true)
        graph.record(oldScope, listOf(oldHead.id), listOf(StoryGraphFact("城门", "通向", "旧港口")))
        val snapshots = Channel<StoryRoomSnapshot>(Channel.UNLIMITED)
        val observer = launch { service.observeRoomSnapshot(id, StoryReader.Player).filterNotNull().collect { snapshots.send(it) } }
        suspend fun 下一快照() = withTimeout(5_000) { snapshots.receive() }
        val old = 下一快照()
        assertEquals(JsonPrimitive(99), old.stateBoard.shared.fields.single().value)
        assertEquals(StoryMood.SAD.key, old.actorMoods[npc.id])
        assertEquals("ABSENT", old.participants.single { it.id == npc.id }.presence)
        assertEquals(listOf("追赶角色", "原地等待"), old.quickChoices)
        assertEquals("城门旧分支摘要", old.activeSummary?.text)
        assertTrue(old.graph.edges.any { it.target == "旧港口" })

        for (outcome in listOf("取消", "失败", "成功")) {
            val entered = CompletableDeferred<StoryLlmRequest>()
            val resume = CompletableDeferred<Unit>()
            gateway.reply = { _, request ->
                entered.complete(request)
                resume.await()
                if (outcome == "失败") throw IllegalStateException("模拟上游异常")
                finish("新分支角色")
            }
            val run = async { engine.rerollMessage(id, target.id, StoryReader.Player) }
            val prompt = withTimeout(5_000) { entered.await() }.messages.joinToString { it.content }
            assertTrue("分叉前体力" in prompt)
            assertFalse("旧分支" in prompt)
            assertEquals(oldHead.id, rooms.getRoom(id)!!.activeHeadMessageId)
            val preview = 下一快照()
            assertEquals(baseline.timeline, preview.timeline)
            assertEquals(baseline.stateBoard, preview.stateBoard)
            assertEquals(baseline.actorMoods, preview.actorMoods)
            assertEquals("PRESENT", preview.participants.single { it.id == npc.id }.presence)
            assertEquals(baseline.graph, preview.graph)
            assertEquals(baseline.activeSummary, preview.activeSummary)
            assertEquals(baseline.quickChoices, preview.quickChoices)
            assertEquals(baseline.contextUsage, preview.contextUsage)

            if (outcome == "取消") {
                engine.cancelActiveRun(id)
                run.join()
                assertTrue(run.isCancelled)
            } else {
                resume.complete(Unit)
                assertEquals(if (outcome == "成功") "COMPLETED" else "FAILED", run.await().status)
            }
            val after = 下一快照()
            if (outcome == "成功") {
                val reply = after.timeline.filterIsInstance<StoryTimelineItem.Visible>().last()
                assertEquals("新分支角色", reply.content)
                assertEquals(2, reply.branchCount)
                assertEquals(1, reply.branchIndex)
                assertEquals(baseline.stateBoard, after.stateBoard)
                val saved = checkNotNull(artifacts.getStateVersion(id, reply.messageId)?.decodeBoard())
                assertEquals(JsonPrimitive(7), saved.shared.board.fields.single().value)
                assertTrue(checkNotNull(saved.commitMeta).fields.isEmpty())
                assertEquals("PRESENT", after.participants.single { it.id == npc.id }.presence)
            } else {
                assertEquals(old, after)
            }
        }
        observer.cancelAndJoin()
    }

    @Test fun `单条玩家消息重生成即时保留输入并同步回退状态板`() = runBlocking<Unit> {
        验证玩家重生成预览(同步回合 = false)
    }

    @Test fun `同步回合重生成即时保留整组输入并同步回退状态板`() = runBlocking<Unit> {
        验证玩家重生成预览(同步回合 = true)
    }

    private suspend fun CoroutineScope.验证玩家重生成预览(同步回合: Boolean) {
        val room = room()
        val id = room.sessionId
        val npc = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = engine.liveState)
        gateway.reply = { index, _ -> finish(if (同步回合 && index == 0) "密谈旧回复" else "公开旧回复") }
        val original = if (同步回合) engine.sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "玩家行动"),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "同步耳语", listOf(npc.id)),
        )) else engine.sendPlayerMessage(id, "玩家行动", explicitTargetParticipantId = npc.id)
        assertEquals("COMPLETED", original.status)
        val commits = artifacts.getRunCommits(id, original.id).map { rooms.getMessage(id, it.messageId)!! }
        val root = commits.first()
        val base = if (同步回合) commits[1] else root
        stateAt(root, "玩家行动基准", 4)
        val oldHead = message(id, "旧后续旁白", commits.last().id, "NARRATOR")
        stateAt(oldHead, "旧后续状态", 91)
        val snapshots = Channel<StoryRoomSnapshot>(Channel.UNLIMITED)
        val observer = launch { service.observeRoomSnapshot(id, StoryReader.Player).filterNotNull().collect { snapshots.send(it) } }
        suspend fun 下一快照() = withTimeout(5_000) { snapshots.receive() }
        val old = 下一快照()
        assertEquals(JsonPrimitive(91), old.stateBoard.shared.fields.single().value)
        for (outcome in listOf("取消", "失败", "成功")) {
            val entered = CompletableDeferred<StoryLlmRequest>()
            val resume = CompletableDeferred<Unit>()
            val firstRequest = gateway.requests.size
            gateway.reply = { index, request ->
                entered.complete(request)
                resume.await()
                if (outcome == "失败") emit(StoryLlmEvent.Error("模拟上游失败"))
                else finish(if (同步回合 && index == firstRequest) "密谈新回复" else "公开新回复")
            }
            val run = async { engine.regenerateFromPlayerMessage(id, root.id, StoryReader.Player) }
            val prompt = withTimeout(5_000) { entered.await() }.messages.joinToString { it.content }
            assertTrue("玩家行动基准" in prompt)
            assertFalse("旧后续" in prompt || "旧回复" in prompt)
            val preview = 下一快照()
            assertEquals(oldHead.id, rooms.getRoom(id)!!.activeHeadMessageId)
            val timeline = preview.timeline.filterIsInstance<StoryTimelineItem.Visible>()
            assertEquals(listOf(room.activeHeadMessageId, root.id), timeline.map { it.messageId })
            if (同步回合) assertEquals(listOf("玩家行动", "同步耳语"), timeline.last().syncSegments.map { it.content })
            assertEquals(JsonPrimitive(4), preview.stateBoard.shared.fields.single().value)

            if (outcome == "取消") {
                engine.cancelActiveRun(id)
                run.join()
                assertTrue(run.isCancelled)
            } else {
                resume.complete(Unit)
                assertEquals(if (outcome == "失败") "FAILED" else "COMPLETED", run.await().status)
            }
            val after = 下一快照()
            if (outcome == "成功") {
                val replies = after.timeline.filterIsInstance<StoryTimelineItem.Visible>().drop(timeline.size)
                assertTrue(replies.isNotEmpty() && replies.all { it.content.endsWith("新回复") })
                val firstCommit = artifacts.getRunCommits(id, run.await().id).first()
                assertEquals(base.id, rooms.getMessage(id, firstCommit.messageId)?.parentMessageId)
                assertEquals(preview.stateBoard, after.stateBoard)
            } else {
                assertEquals(old, after)
            }
        }
        observer.cancelAndJoin()
    }

    @Test fun `切换兄弟分支时独立回放各自状态板`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val first = message(id, "左侧分支", room.activeHeadMessageId)
        stateAt(first, "左侧体力", 12)
        val second = message(id, "右侧分支", room.activeHeadMessageId)
        stateAt(second, "右侧体力", 34)
        val engine = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db)
        for ((branch, value) in listOf(first to 12, second to 34, first to 12)) {
            engine.switchToBranch(id, branch.id)
            val snapshot = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
            assertEquals(branch.id, snapshot.room.activeHeadMessageId)
            assertEquals(JsonPrimitive(value), snapshot.stateBoard.shared.fields.single().value)
        }
    }

    @Test fun gmJudgmentDropsTextAndReadOnlyToolsWithoutSideEffects() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("控场", listOf(actor("主持", true)),
            scheduling = StoryScheduling.GM_LED, allowBackstageActions = true))
        val id = room.sessionId
        gateway.reply = { index, request ->
            when (index) {
                0 -> {
                    val instruction = request.messages.first().content
                    listOf("对玩家不可见", "secret=true", "NARRATOR").forEach {
                        assertTrue(instruction.contains(it))
                    }
                    assertFalse(request.tools.any { it.function.name.startsWith("state_") })
                    tools(ProtocolToolCall("read", "state_get", """{"target":"shared"}"""))
                }
                1 -> finish("重复剧情")
                2 -> {
                    assertFalse(request.messages.any { "重复剧情" in it.content })
                    tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                }
                else -> {
                    assertFalse(request.messages.any { "重复剧情" in it.content })
                    finish("公开叙事")
                }
            }
        }
        val run = StoryRoomOrchestrator(db, gateway).sendPlayerMessage(id, "继续")
        assertEquals("COMPLETED", run.status)
        assertEquals(4, gateway.requests.size)
        assertEquals(2, run.committedSteps)
        assertEquals(listOf("继续", "公开叙事"), rooms.getMessages(id).map { it.content }.filter(String::isNotBlank))
        assertTrue(rooms.getMessages(id).all { it.visibleToJson == null })
    }

    @Test fun gmDoesNotRunJudgmentForInjectedNarrationEvenWhenBackstageIsEnabled() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("控场", listOf(actor("主持", true)),
            scheduling = StoryScheduling.GM_LED, allowBackstageActions = true))
        gateway.reply = { _, request ->
            assertTrue("公开叙事阶段" in request.messages.first().content)
            finish("公开回应")
        }
        val run = StoryRoomOrchestrator(db, gateway).injectNarration(room.sessionId, "旁白", triggerRelay = true)
        assertEquals("COMPLETED", run.status)
        assertEquals(0, gateway.requests.size)
        assertEquals(1, run.committedSteps)
    }

    @Test fun statePromptWithoutVersionsProvidesEmptyCardsOnlyWhenToolsAreAvailable() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("在场"), actor("暂离"), actor("退役")))
        val id = room.sessionId
        val (present, absent, retired) = rooms.getParticipants(id)
        manager.setParticipantPresence(id, absent.id, false)
        manager.removeParticipant(id, retired.id)
        db.openHelper.writableDatabase.execSQL("DELETE FROM story_state_board_versions WHERE session_id = ?", arrayOf(id))
        val reader = StoryReader.Character(present.id)
        val scope = StoryAccessPolicy(db).openScope(id, reader, reader)
        val projection = StoryStateProjection(db)
        assertEquals("", projection.format(scope, toolsAvailable = false))
        val prompt = projection.format(scope, toolsAvailable = true)
        listOf("state_define", "state_update", "state_get", "【状态卡】", "cards[].id").forEach {
            assertTrue(prompt.contains(it))
        }
        val board = Json.parseToJsonElement(prompt.lineSequence().single { it.startsWith("{") }).jsonObject
        assertTrue(board.getValue("shared").jsonObject.getValue("fields").jsonArray.isEmpty())
        val card = board.getValue("cards").jsonArray.single().jsonObject
        assertEquals(JsonPrimitive(present.id), card["id"])
        assertEquals(card["id"], card["ownerId"])
        assertEquals(JsonPrimitive("在场"), card.getValue("state").jsonObject["title"])
        assertTrue(card.getValue("state").jsonObject.getValue("fields").jsonArray.isEmpty())
    }

    @Test fun timelineBranchAlternativesAreSortedAndRedactedForEachViewer() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("分支", listOf(actor("主持", true)),
            perspective = StoryPerspective.DIRECTOR, opening = "开场"))
        val id = room.sessionId
        val gm = rooms.getParticipants(id).single()
        val head = message(id, "当前", room.activeHeadMessageId, "GM", gm.id)
        fun alternative(key: String, time: Long, body: String = key, audience: String? = null) =
            head.copy(id = key, createdAt = time, content = body, visibleToJson = audience)
        val first = alternative("z-old", 0)
        val tied = alternative(head.id + "-after", 1)
        val newer = alternative("a-new", 2)
        val secret = alternative("secret", 3, audience = """["GM"]""")
        listOf(newer, tied, secret, first, alternative("blank", 0, " ")).forEach { rooms.insertMessage(it) }
        val snapshots = StoryRoomSnapshotService(db)
        val public = listOf(first.id, head.id, tied.id, newer.id)
        for ((reader, expected) in listOf(StoryReader.Player to public, StoryReader.Director to public + secret.id)) {
            val lines = snapshots.observeRoomSnapshot(id, reader).first()!!.timeline.filterIsInstance<StoryTimelineItem.Visible>()
            val current = lines.last()
            assertEquals(expected, current.orderedBranchMessageIds)
            assertEquals(1, current.branchIndex)
            assertEquals(expected.size, current.branchCount)
            assertEquals(expected.filterNot { it == head.id }, current.siblingMessageIds)
            assertEquals(listOf(lines.first().messageId), lines.first().orderedBranchMessageIds)
            assertEquals(0, lines.first().branchIndex)
            assertEquals(1, lines.first().branchCount)
        }
    }

    @Test fun gmJudgmentAndFailedPrivatePlanStayIsolatedWhileExplicitPrivateChatWorks() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("控场", listOf(actor("主持", true), actor("甲")),
            scheduling = StoryScheduling.GM_LED, perspective = StoryPerspective.DIRECTOR, opening = "开场",
            allowBackstageActions = true, roomConfig = StoryRoomConfig(graphEnabled = true)))
        val id = room.sessionId
        val npc = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        gateway.reply = { index, request ->
            when (index) {
                0 -> tools(die(secret = true), ProtocolToolCall("plan", "propose_next_speakers",
                    """{"steps":[{"participant_id":"${npc.id}","audience":"WHISPER","visible_to":["GM"]}]}"""))
                1 -> {
                    assertTrue(request.messages.last().content.contains("接力计划被拒绝"))
                    finish("只给GM的20点")
                }
                2 -> {
                    assertFalse(request.messages.joinToString { it.content }.contains("只给GM"))
                    tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
                }
                3 -> finish("一阵风吹开窗户")
                else -> finish("显式私聊答复")
            }
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val gmRun = orchestrator.sendPlayerMessage(id, "请继续")
        assertEquals("COMPLETED", gmRun.status)
        assertEquals(4, gateway.requests.size)
        val service = StoryRoomSnapshotService(db, liveState = orchestrator.liveState)
        val director = service.observeRoomSnapshot(id, StoryReader.Director).first()!!
        val player = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals("一阵风吹开窗户", player.session.lastMessage)
        assertEquals(0, director.timeline.filterIsInstance<StoryTimelineItem.Visible>().sumOf { it.diceRolls.size })
        assertEquals(0, player.timeline.filterIsInstance<StoryTimelineItem.Visible>().sumOf { it.diceRolls.size })
        assertEquals(0, player.timeline.filterIsInstance<StoryTimelineItem.HiddenPrivateEvent>().size)
        assertFalse(director.timeline.toString().contains("只给GM"))

        val narration = orchestrator.injectNarration(id, "旁白事件")
        val anchor = artifacts.getRunCommits(id, narration.id).single()
        assertEquals("NARRATOR", rooms.getMessage(id, anchor.messageId)!!.storyAuthorKind)
        val private = orchestrator.sendPlayerMessage(id, "显式私聊", listOf(npc.id), npc.id)
        assertEquals("COMPLETED", private.status)
        val last = service.observeRoomSnapshot(id, StoryReader.Player).first()!!.timeline.last() as StoryTimelineItem.Visible
        assertEquals("显式私聊答复", last.content)
        assertNotNull(last.privateAudienceNames)
    }

    @Test fun gmPlanExecutesValidPublicQueueAndObservesManualStateWrite() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("控场", listOf(actor("主持", true), actor("甲"), actor("乙")),
            scheduling = StoryScheduling.GM_LED, maxAutoReplies = 3))
        val id = room.sessionId
        val cast = rooms.getParticipants(id).filter { it.kind == "CHARACTER" }
        gateway.reply = { index, _ ->
            when (index) {
                0 -> tools(ProtocolToolCall("plan", "propose_next_speakers",
                    """{"steps":[{"participant_id":"${cast[1].id}","audience":"PUBLIC"},{"participant_id":"${cast[0].id}","audience":"PUBLIC"}]}"""))
                1 -> finish("乙先发言")
                2 -> finish("甲接力")
                else -> tools(ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}"""))
            }
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val run = orchestrator.sendPlayerMessage(id, "走起")
        val commits = artifacts.getRunCommits(id, run.id)
        assertEquals(4, gateway.requests.size)
        assertEquals(listOf("乙先发言", "甲接力"),
            commits.drop(1).map { rooms.getMessage(id, it.messageId)!!.content })
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        val revision = rooms.getRoom(id)!!.policyRevision
        val service = StoryRoomSnapshotService(db)
        val initial = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
        val update = async(start = CoroutineStart.UNDISPATCHED) {
            service.observeRoomSnapshot(id, StoryReader.Player).first { it != null && it.room.policyRevision > revision }
        }
        val envelope = StoryStateBoardEnvelope().let { it.copy(shared = it.shared.copy(
            board = it.shared.board.copy(title = "手改状态板"),
        )) }
        assertEquals("MANUAL", orchestrator.applyManualStateBoard(id, envelope).source)
        assertEquals("手改状态板", withTimeout(5_000) { update.await() }!!.stateBoard.shared.title)
        assertEquals(initial.room.headRevision, rooms.getRoom(id)!!.headRevision)
    }

    @Test fun privateDraftIsProjectedAndRevokedBeforeAConflictedCommit() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("流式私聊", listOf(actor("主持", true)),
            perspective = StoryPerspective.DIRECTOR))
        val id = room.sessionId
        val gm = rooms.getParticipants(id).single()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        gateway.reply = { _, _ ->
            emit(StoryLlmEvent.TextDelta("私聊草稿"))
            entered.complete(Unit)
            release.await()
            emit(StoryLlmEvent.Completed)
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val service = StoryRoomSnapshotService(db, liveState = orchestrator.liveState)
        val pending = async { orchestrator.triggerActorTurn(id, gm.id, listOf("GM")) }
        withTimeout(5_000) { entered.await() }
        val director = service.observeLiveState(id, StoryReader.Director)
        assertEquals("私聊草稿", director.first().streamingText)
        val player = service.observeLiveState(id, StoryReader.Player).first()
        assertTrue(player.streamingText.isBlank())
        assertNull(player.activeSpeakerParticipantId)

        orchestrator.switchBranchHead(id, room.activeHeadMessageId!!)
        assertTrue(director.first().streamingText.isBlank())
        release.complete(Unit)
        assertEquals("FAILED", withTimeout(5_000) { pending.await() }.status)
        assertEquals(room.activeHeadMessageId, rooms.getRoom(id)!!.activeHeadMessageId)
        assertTrue(service.observeRoomSnapshot(id, StoryReader.Director).first()!!.timeline.isEmpty())
    }

    @Test fun foreignStateLaneCannotRestorePublicFieldsAndGmCannotSeePlayerOnlyFields() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("状态隔离", listOf(actor("主持", true), actor("甲")),
            perspective = StoryPerspective.DIRECTOR))
        val id = room.sessionId
        val gm = rooms.getParticipants(id).single { it.kind == "GM" }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val blank = StoryStateBoardEnvelope()
        fun field(key: String, value: String) = StateField(key, key, "text", JsonPrimitive(value))
        val authorized = blank.copy(shared = blank.shared.copy(
            board = blank.shared.board.copy(fields = listOf(field("gm", "独立判定"), field("player", "玩家专属"))),
            fieldAcl = mapOf("gm" to StoryFieldAcl(StoryVisibility.SECRET),
                "player" to StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER"))),
        ))
        orchestrator.applyManualStateBoard(id, authorized)
        val hidden = message(id, "私聊", room.activeHeadMessageId, "GM", gm.id, listOf("GM"))
        val polluted = authorized.copy(shared = authorized.shared.copy(
            board = authorized.shared.board.copy(fields = authorized.shared.board.fields + field("old", "隐藏锚点携带旧的公共字段")),
        ))
        artifacts.insertStateVersion(StoryStateBoardVersionEntity("hidden-state", id, hidden.id, "TURN",
            Json.encodeToString(polluted), 1))
        val target = message(id, "原发言", hidden.id, "GM", gm.id)
        gateway.reply = { index, request ->
            val prompt = request.messages.joinToString { it.content }
            assertFalse("隐藏锚点" in prompt || "玩家专属" in prompt)
            if (index == 0) {
                assertTrue(request.tools.any { it.function.name == "state_get" })
                tools(define())
            } else {
                assertTrue("旗帜" in prompt)
                finish("重说")
            }
        }
        assertEquals("COMPLETED", orchestrator.rerollMessage(id, target.id, StoryReader.Player).status)
        val service = StoryRoomSnapshotService(db)
        val player = service.observeRoomSnapshot(id, StoryReader.Player).first()!!.stateBoard
        assertEquals(setOf("player", "flag"), player.shared.fields.map { it.key }.toSet())
        assertEquals(1, player.shared.hiddenFieldCount)
        val gmView = service.observeRoomSnapshot(id, StoryReader.Gm).first()!!.stateBoard
        assertEquals(setOf("gm", "flag"), gmView.shared.fields.map { it.key }.toSet())
    }

    @Test fun policyChangeStopsToolReplayBeforeAnotherProviderRequest() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        val actor = rooms.getParticipants(id).single()
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        gateway.reply = { _, _ ->
            entered.complete(Unit)
            release.await()
            tools(ProtocolToolCall("read", "state_get", """{"target":"shared"}"""))
        }
        val pending = async { orchestrator.triggerActorTurn(id, actor.id) }
        withTimeout(5_000) { entered.await() }
        orchestrator.applyManualStateBoard(id, StoryStateBoardEnvelope())
        release.complete(Unit)
        val run = withTimeout(5_000) { pending.await() }
        assertEquals("FAILED", run.status)
        assertEquals(1, gateway.requests.size)
        assertTrue(artifacts.getRunCommits(id, run.id).isEmpty())
    }

    @Test fun postTurnFallsBackToLexicalAndRejectedWriteCannotCrossBranchRevision() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        manager.updateRoomConfig(id, graphEnabled = true)
        val actor = rooms.getParticipants(id).single()
        val access = StoryAccessPolicy(db)
        val retrieval = StoryRetrievalService(db)
        val graph = StoryGraphService(db)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val extractions = AtomicInteger()
        val processor = StoryPostTurnProcessor(db, this, access, retrieval, graph, embed = {
            if (it == "另一个结果") {
                entered.complete(Unit)
                release.await()
            }
            error("向量服务不可用")
        }, extract = {
            extractions.incrementAndGet()
            StoryPostTurnExtraction()
        })
        val orchestrator = StoryRoomOrchestrator(db, gateway, postTurnProcessor = processor)
        gateway.reply = { index, _ -> finish(if (index == 0) "词法回退结果" else "另一个结果") }
        orchestrator.triggerActorTurn(id, actor.id)
        val reader = StoryReader.Character(actor.id)
        withTimeout(5_000) {
            while (retrieval.searchMemory(access.openScope(id, reader, reader), "词法").isEmpty()) delay(10)
        }
        coroutineContext.job.children.toList().joinAll()
        orchestrator.triggerActorTurn(id, actor.id)
        withTimeout(5_000) { entered.await() }
        orchestrator.switchBranchHead(id, room.activeHeadMessageId!!)
        release.complete(Unit)
        coroutineContext.job.children.toList().joinAll()
        assertEquals(1, artifacts.getArtifacts(id, "MEMORY").size)
        assertEquals(1, extractions.get())
    }

    private suspend fun stateAt(message: MessageEntity, title: String, stamina: Int? = null) {
        val initial = StoryStateBoardEnvelope()
        val fields = stamina?.let { listOf(StateField("stamina", "体力", "number", JsonPrimitive(it))) }.orEmpty()
        val board = initial.copy(shared = initial.shared.copy(board = initial.shared.board.copy(title = title, fields = fields)))
        artifacts.insertStateVersion(StoryStateBoardVersionEntity("state-${message.id}", message.sessionId, message.id,
            "TURN", Json.encodeToString(board), 1))
    }

    private fun die(secret: Boolean = false) =
        ProtocolToolCall("roll", "roll_dice", """{"expression":"1d20","secret":$secret}""")

    private fun define(label: String = "旗帜") = ProtocolToolCall("define", "state_define",
        """{"target":"shared","title":"战场","fields":[{"key":"flag","label":"$label","type":"text","value":"立起"}]}""")

    private class FakeGateway : StoryLlmGateway {
        val requests = CopyOnWriteArrayList<StoryLlmRequest>()
        val routerRequests = CopyOnWriteArrayList<StoryRouterRequest>()
        var defaultModelId: String? = null
        override suspend fun resolveModelId(modelId: String?): String? = modelId ?: defaultModelId
        var contextLength: Int? = null
        override fun modelContextLength(modelId: String?) = contextLength
        var reply: suspend FlowCollector<StoryLlmEvent>.(Int, StoryLlmRequest) -> Unit = { _, _ -> finish("回应") }
        override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow {
            requests += request
            reply(requests.lastIndex, request)
        }
        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? {
            routerRequests += request
            return null
        }
    }

    private companion object {
        suspend fun FlowCollector<StoryLlmEvent>.finish(content: String) {
            emit(StoryLlmEvent.TextDelta(content))
            emit(StoryLlmEvent.Completed)
        }

        suspend fun FlowCollector<StoryLlmEvent>.tools(vararg calls: ProtocolToolCall) {
            calls.forEach { emit(StoryLlmEvent.ToolCall(it)) }
            emit(StoryLlmEvent.Completed)
        }
    }
}
