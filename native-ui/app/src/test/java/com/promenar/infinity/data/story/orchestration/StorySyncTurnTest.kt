package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.STORY_HOST_DISPLAY_NAME
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.fieldText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StorySyncTurnTest : StoryTestRoom() {
    private val rooms get() = db.storyRoomDao()
    private val gateway = object : StoryLlmGateway {
        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        override suspend fun stream(request: StoryLlmRequest) = flow {
            emit(StoryLlmEvent.TextDelta("回应"))
            emit(StoryLlmEvent.Completed)
        }
    }

    @Test fun `类型标记在 v41 消息列往返并兼容旧上下文`() = runBlocking<Unit> {
        val context = StorySyncSegmentContext("group", 1, 3, true)
        val encoded = StorySyncTurnCodec.encode(context)
        assertEquals(context, StorySyncTurnCodec.decode(encoded))
        for (legacy in listOf(null, "旧上下文", """{"groupId":"legacy","order":0,"total":1}""")) {
            assertNull(StorySyncTurnCodec.decode(legacy))
            assertFalse(StorySyncTurnCodec.isTagged(legacy))
        }
        assertNull(StorySyncTurnCodec.decode(encoded.replace(""""total":3""", """"total":0""")))
        val room = room()
        val run = StoryRoomOrchestrator(db, gateway).sendSyncTurn(room.sessionId, listOf(
            StorySyncActionInput(StorySyncActionChannel.NARRATOR, "旁白甲"),
            StorySyncActionInput(StorySyncActionChannel.NARRATOR, "旁白乙"),
        ))
        val cuts = db.storyArtifactDao().getRunCommits(room.sessionId, run.id)
        val rows = cuts.map { rooms.getMessage(room.sessionId, it.messageId)!! }
        assertEquals(listOf(0, 1), rows.map { StorySyncTurnCodec.decode(it.turnContext)?.order })
        val groupId = checkNotNull(StorySyncTurnCodec.decode(rows.first().turnContext)).groupId
        assertNotEquals(rows.first().id, groupId)
        assertEquals(setOf(groupId), rows.mapNotNull { StorySyncTurnCodec.decode(it.turnContext)?.groupId }.toSet())
        assertEquals(41, db.openHelper.readableDatabase.version)
        assertEquals(room.headRevision + 1, rooms.getRoom(room.sessionId)?.headRevision)
    }

    @Test fun `无效分轨在取得运行租约之前拒绝`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙").copy(present = false)))
        val id = room.sessionId
        val absent = rooms.getParticipants(id).single { it.presence == "ABSENT" }
        val public = StorySyncActionInput(StorySyncActionChannel.PUBLIC, "公开行动")
        val private = StorySyncActionInput(StorySyncActionChannel.PRIVATE, "动作", listOf(absent.id))
        val invalid = listOf(
            emptyList(), List(9) { public }, listOf(public.copy(content = " \n ")),
            listOf(public.copy(audience = emptyList())), listOf(public.copy(settleWorldEffects = true)),
            listOf(private), listOf(private.copy(audience = listOf("PLAYER"))),
            listOf(private.copy(audience = listOf(rooms.getParticipants(id).first().id), settleWorldEffects = true)),
        )
        val engine = StoryRoomOrchestrator(db, gateway)
        for ((index, actions) in invalid.withIndex()) {
            assertTrue(runCatching { engine.sendSyncTurn(id, actions, "invalid-$index") }.exceptionOrNull() is IllegalArgumentException)
            assertNull(rooms.getRunByRequestKey(id, "invalid-$index"))
        }
        assertEquals(room, rooms.getRoom(id))
        assertEquals(1, rooms.getMessages(id).size)
    }

    @Test fun `旁白分轨原样提交并原子切换编辑和删除分支`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val text = listOf("  第一段\n", "第二段")
        val actions = text.map { StorySyncActionInput(StorySyncActionChannel.NARRATOR, it) }
        val original = engine.sendSyncTurn(id, actions, "original")
        assertEquals("COMPLETED", original.status)
        val rows = db.storyArtifactDao().getRunCommits(id, original.id).map { rooms.getMessage(id, it.messageId)!! }
        assertEquals(text, rows.map { it.content })
        assertEquals(listOf(room.activeHeadMessageId, rows.first().id), rows.map { it.parentMessageId })
        assertTrue(rows.all { it.storyAuthorKind == "NARRATOR" && it.visibleToJson == null })
        assertEquals(original.id, engine.sendSyncTurn(id, actions, "original").id)
        assertTrue(runCatching { engine.sendSyncTurn(id, actions.take(1), "original") }.isFailure)
        assertTrue(runCatching { engine.editMessage(id, rows.last().id, "旧入口", StoryReader.Player) }.isFailure)
        assertTrue(runCatching { engine.rerollMessage(id, rows.last().id, StoryReader.Player, "old-reroll") }.isFailure)
        assertNull(rooms.getRunByRequestKey(id, "old-reroll"))
        val edit = engine.editAndRegenerateSyncTurn(id, rows.last().id, actions.take(1), StoryReader.Player)
        assertEquals("COMPLETED", edit.status)
        val replacement = rooms.getMessage(id, rooms.getRoom(id)!!.activeHeadMessageId!!)!!
        assertEquals(room.activeHeadMessageId, replacement.parentMessageId)
        engine.switchBranchHead(id, rows.first().id)
        assertEquals(rows.last().id, rooms.getRoom(id)!!.activeHeadMessageId)
        val item = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
            .timeline.filterIsInstance<StoryTimelineItem.Visible>().last()
        assertEquals(rows.first().id, item.messageId)
        assertEquals(text, item.syncSegments.map { it.content })
        val page = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player, flowOf(1)).first()!!
        assertEquals(2, page.totalTimelineCount)
        assertEquals(2, (page.timeline.single() as StoryTimelineItem.Visible).syncSegments.size)
        assertTrue(page.hasOlderTimeline)
        assertEquals(setOf(rows.first().id, replacement.id), item.orderedBranchMessageIds.toSet())
        val host = rooms.getParticipants(id).single { it.kind == "GM" }
        val internalAnchor = message(id, "", rows.last().id, author = "GM", seat = host.id)
        val downstream = message(id, "已有外景", internalAnchor.id, author = "NARRATOR")
        engine.switchBranchHead(id, replacement.id)
        engine.switchBranchHead(id, rows.first().id)
        assertEquals(downstream.id, rooms.getRoom(id)!!.activeHeadMessageId)
        engine.deleteMessage(id, rows.last().id, StoryReader.Player)
        assertEquals(room.activeHeadMessageId, rooms.getRoom(id)!!.activeHeadMessageId)
        assertNull(rooms.getMessage(id, rows.first().id))
        assertNull(rooms.getMessage(id, rows.last().id))
        assertNull(rooms.getMessage(id, internalAnchor.id))
        assertNull(rooms.getMessage(id, downstream.id))
        assertNotNull(rooms.getMessage(id, replacement.id))
    }

    @Test fun `局部可见的分轨不提供整组修改权限`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val host = rooms.getParticipants(id).single { it.kind == "GM" }
        val actor = rooms.getParticipants(id).single { it.kind == "CHARACTER" }
        val engine = StoryRoomOrchestrator(db, gateway)
        val actions = listOf(
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "机密标记", listOf(host.id), true),
            StorySyncActionInput(StorySyncActionChannel.NARRATOR, "外景分轨"),
        )
        val run = engine.sendSyncTurn(id, actions)
        val rows = db.storyArtifactDao().getRunCommits(id, run.id).map { rooms.getMessage(id, it.messageId)!! }
        manager.setSpoilerLock(id, true)
        assertNull(StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Director).first())
        assertTrue(runCatching { engine.deleteMessage(id, rows.first().id, StoryReader.Director) }.isFailure)
        val playerGroup = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
            .timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.messageId == rows.first().id }
        assertEquals(listOf("GM"), playerGroup.syncSegments.first().audienceIds)
        assertEquals(listOf(STORY_HOST_DISPLAY_NAME), playerGroup.syncSegments.first().audienceNames)
        val viewer = StoryReader.Character(actor.id)
        val item = StoryRoomSnapshotService(db).observeRoomSnapshot(id, viewer).first()!!
            .timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.content == "外景分轨" }
        assertEquals(rows[1].id, item.messageId)
        assertEquals(1, item.syncSegments.size)
        assertFalse(item.canDelete || item.canEdit || item.canRegenerate)
        assertFalse(item.toString().contains(rows.first().id))
        assertTrue(runCatching { engine.deleteMessage(id, item.messageId, viewer) }.isFailure)
        assertTrue(runCatching { engine.editAndRegenerateSyncTurn(id, item.messageId, actions, viewer) }.isFailure)
    }

    @Test fun `不可见同步私聊及回复不会改变局部视角的头或修订`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val id = room.sessionId
        val (recipient, other) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val channel = StorySyncActionInput(StorySyncActionChannel.PRIVATE, "测试私聊", listOf(recipient.id))
        assertEquals("COMPLETED", engine.sendSyncTurn(id, listOf(
            channel, StorySyncActionInput(StorySyncActionChannel.NARRATOR, "公开观察"),
        )).status)
        val service = StoryRoomSnapshotService(db)
        suspend fun snapshot() = checkNotNull(service.observeRoomSnapshot(id, StoryReader.Character(other.id)).first())
        val first = snapshot()
        val item = first.timeline.filterIsInstance<StoryTimelineItem.Visible>().last()
        assertEquals(1, item.syncSegments.size)
        assertEquals(item.messageId, first.room.activeHeadMessageId)
        assertEquals(room.headRevision + 1, first.room.headRevision)
        assertEquals("COMPLETED", engine.sendSyncTurn(id, listOf(channel)).status)
        val second = snapshot()
        assertEquals(first.timeline, second.timeline)
        assertEquals(first.room.activeHeadMessageId, second.room.activeHeadMessageId)
        assertEquals(first.room.headRevision, second.room.headRevision)
    }

    @Test fun `分轨元数据变化触发同一订阅的快照失效`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val run = StoryRoomOrchestrator(db, gateway).sendSyncTurn(id,
            listOf(StorySyncActionInput(StorySyncActionChannel.PRIVATE, "测试分轨", listOf("GM"))))
        val commit = db.storyArtifactDao().getRunCommits(id, run.id).first()
        val source = rooms.getMessage(id, commit.messageId)!!
        val flags = Channel<Boolean>(Channel.UNLIMITED)
        val job = launch {
            StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).collect { snapshot ->
                val item = snapshot?.timeline?.filterIsInstance<StoryTimelineItem.Visible>()?.single { it.messageId == source.id }
                flags.send(checkNotNull(item).syncSegments.single().settleWorldEffects)
            }
        }
        try {
            assertFalse(withTimeout(10_000) { flags.receive() })
            val context = checkNotNull(StorySyncTurnCodec.decode(source.turnContext))
            assertEquals(1, db.messageDao().update(source.copy(
                turnContext = StorySyncTurnCodec.encode(context.copy(settleWorldEffects = true)),
            )))
            assertTrue(withTimeout(10_000) { flags.receive() })
        } finally {
            job.cancel()
            flags.close()
        }
    }

    @Test fun `多个私聊按分轨与席位顺序回复并由组尾重生成和级联删除`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val id = room.sessionId
        val (first, second) = rooms.getParticipants(id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val run = engine.sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "  分轨一  ", listOf(second.id, first.id)),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "  分轨二  ", listOf(second.id)),
        ))
        val artifacts = db.storyArtifactDao()
        suspend fun committed(runId: String) = artifacts.getRunCommits(id, runId).map { rooms.getMessage(id, it.messageId)!! }
        assertEquals("COMPLETED", run.status)
        val rows = committed(run.id)
        val (root, tail) = rows
        assertTrue(rows.all { it.visibleToJson != null })
        assertEquals(listOf(null, null, first.id, second.id, second.id), rows.map { it.storyParticipantId })
        assertTrue(root.content == "分轨一" && tail.content == "分轨二")
        assertEquals(listOf(root.id, root.id, tail.id), rows.drop(2).map { StorySyncTurnCodec.replySource(it.turnContext) })
        val replay = engine.regenerateFromPlayerMessage(id, tail.id, StoryReader.Player, requestKey = "repeat")
        assertEquals("COMPLETED", replay.status)
        val rebuilt = committed(replay.id)
        assertEquals(tail.id, rebuilt.first().parentMessageId)
        assertEquals(replay.id, engine.regenerateFromPlayerMessage(id, root.id, StoryReader.Player, requestKey = "repeat").id)
        assertTrue(rows.all { rooms.getMessage(id, it.id) != null })
        val scope = StoryAccessPolicy(db).openScope(id, StoryReader.Player, StoryReader.Player)
        val branch = StoryAccessPolicy(db).openScope(id, StoryReader.Player, StoryReader.Player, listOf("PLAYER", second.id))
        StoryRetrievalService(db).storeMemory(branch, "同步临时记忆", listOf(tail.id), "分轨记忆")
        assertTrue(tail.id !in scope.stageMessageIds())
        engine.deleteMessage(id, tail.id, StoryReader.Player)
        assertEquals(room.activeHeadMessageId, rooms.getRoom(id)?.activeHeadMessageId)
        assertTrue((rows + rebuilt).all { rooms.getMessage(id, it.id) == null })
        assertTrue(artifacts.getArtifacts(id, StoryArtifactKind.MEMORY.name).isEmpty())
        assertTrue(artifacts.getArtifacts(id, StoryArtifactKind.PRESENCE_SNAPSHOT.name).none { it.anchorMessageId == tail.id })
    }

    @Test fun `同时使用同一请求标识只取得一份租约`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val input = listOf(StorySyncActionInput(StorySyncActionChannel.NARRATOR, "同时抵达"))
        val barrier = CompletableDeferred<Unit>()
        val callers = List(6) {
            async {
                barrier.await()
                runCatching { StoryRoomOrchestrator(db, gateway).sendSyncTurn(id, input, "concurrent") }
            }
        }
        barrier.complete(Unit)
        val runs = callers.awaitAll().map { it.getOrThrow() }
        assertEquals(1, runs.map { it.id }.toSet().size)
        assertEquals(1, rooms.getMessages(id).count { StorySyncTurnCodec.isTagged(it.turnContext) })
        assertEquals("COMPLETED", rooms.getRunByRequestKey(id, "concurrent")?.status)
    }

    @Test fun `运行中重复请求复用租约且取消诊断只包含安全元数据`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val id = room.sessionId
        val (seat, other) = rooms.getParticipants(id)
        val blocked = CompletableDeferred<Unit>()
        val blockingGateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
            override suspend fun stream(request: StoryLlmRequest) = flow<StoryLlmEvent> {
                emit(StoryLlmEvent.TextDelta("流式测试哨兵"))
                blocked.complete(Unit)
                awaitCancellation()
            }
        }
        val actions = listOf(StorySyncActionInput(StorySyncActionChannel.PRIVATE, "诊断哨兵", listOf(seat.id)))
        val engine = StoryRoomOrchestrator(db, blockingGateway)
        val concurrent = StoryRoomOrchestrator(db, blockingGateway)
        val work = async { engine.sendSyncTurn(id, actions, "same") }
        withTimeout(10_000) { blocked.await() }
        val snapshots = StoryRoomSnapshotService(db, liveState = engine.liveState)
        val received = snapshots.observeLiveState(id, StoryReader.Character(seat.id)).first()
        val hidden = snapshots.observeLiveState(id, StoryReader.Character(other.id)).first()
        assertTrue(received.streamingText.isNotBlank())
        assertTrue(hidden.streamingText.isBlank())
        assertNull(hidden.activeSpeakerName)
        val replay = concurrent.sendSyncTurn(id, actions, "same")
        assertEquals("RUNNING", replay.status)
        assertTrue(runCatching { concurrent.sendSyncTurn(id, actions, "other") }.exceptionOrNull() is StoryRunBusyException)
        assertNull(rooms.getRunByRequestKey(id, "other"))
        engine.cancelActiveRun(id)
        work.join()
        assertTrue(work.isCancelled)
        assertEquals("CANCELLED", rooms.getRunByRequestKey(id, "same")?.status)
        assertEquals(1, rooms.getMessages(id).count { StorySyncTurnCodec.isTagged(it.turnContext) })
        assertTrue(rooms.getActiveRuns().isEmpty())
        val events = AppDiagnostics.readEvents(sessionId = id).filter { it.event == "theater.sync_turn" }
        assertEquals(listOf("REPLAYED", "BUSY", "CANCELLED"), events.map { it.fieldText("outcome") })
        assertTrue(events.all { it.fieldText("segmentCount") == "1" && it.fieldText("privateCount") == "1" &&
            it.fieldText("operation") == "SYNC_TURN" && it.fieldText("hasWorldSettlement") == "false" })
        assertFalse(events.any { "诊断哨兵" in it.toJsonLine() || seat.id in it.toJsonLine() || "same" in it.toJsonLine() })
        assertNull(withTimeoutOrNull(1_000) { engine.sendSyncTurn(id, actions, "timeout") })
    }
}
