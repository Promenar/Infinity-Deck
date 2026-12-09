package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.storage.StoryTurnCommitEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryBranchSwitchTest : StoryTestRoom() {
    private val rooms get() = db.storyRoomDao()
    private val gateway = object : StoryLlmGateway {
        override suspend fun stream(request: StoryLlmRequest) =
            flowOf(StoryLlmEvent.TextDelta("公开回应"), StoryLlmEvent.Completed)

        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
    }

    @Test fun newestConversationWinsOverDepthAndStateEditsAndTruncatedHeadRecovers() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        suspend fun row(key: String, parent: String?, order: Long, state: Boolean = false) =
            insert(id, key, parent, order, body = if (state) "" else key, author = if (state) "NARRATOR" else "PLAYER")

        val entry = row("entry", room.activeHeadMessageId, 1)
        val alternate = row("alternate", room.activeHeadMessageId, 2)
        val old = row("old", entry.id, 3)
        val oldChild = row("old-child", old.id, 4)
        val oldTail = row("old-tail", oldChild.id, 5)
        val recent = row("recent", entry.id, 6)
        val deepTie = row("tie-a", recent.id, 7)
        val stableTie = row("tie-b", recent.id, 7)
        row("tie-zzz", entry.id, 7)
        row("state-on-old-conversation", oldTail.id, 150, state = true)
        row("older-state-fork", stableTie.id, 200, state = true)
        val latestState = row("latest-state-fork", stableTie.id, 8, state = true)
        val latestTail = row("latest-state-chain", latestState.id, 8, state = true)
        val engine = StoryRoomOrchestrator(db, gateway)

        // 旧入口可以精确回退，也模拟了旧版在分叉点截断的持久化状态。
        engine.switchBranchHead(id, entry.id)
        assertEquals(entry.id, rooms.getRoom(id)?.activeHeadMessageId)
        assertEquals(latestTail.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)

        val oldActive = engine.switchBranchHead(id, oldTail.id)
        assertEquals(oldActive, engine.switchToBranch(id, entry.id))
        val tiedActive = engine.switchBranchHead(id, deepTie.id)
        assertEquals(tiedActive, engine.switchToBranch(id, entry.id))
        engine.switchToBranch(id, alternate.id)
        assertEquals(latestTail.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)
    }

    @Test fun playerCannotCrossHiddenMessagesIncompleteGroupsOrSplitSyncEdges() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("主持", true), actor("甲")))
        val id = room.sessionId
        suspend fun row(
            key: String, parent: String?, order: Long, audience: String? = null, context: String? = null, body: String = key,
        ) = insert(id, key, parent, order, audience = audience, context = context, body = body)

        val entry = row("entry", room.activeHeadMessageId, 1)
        val alternate = row("alternate", room.activeHeadMessageId, 2)
        val visible = row("public", entry.id, 3)
        val directorOnly = row("director-only", entry.id, 101, audience = """["GM"]""")
        val afterPrivate = row("after-private", directorOnly.id, 102)
        val unavailable = row("partial-root", entry.id, 20, context = segment("partial", 0))
        val hiddenSegment = row("partial-tail", unavailable.id, 21, audience = """["GM"]""", context = segment("partial", 1))
        val afterPartial = row("after-partial", hiddenSegment.id, 25)
        val afterPartialAlternative = row("after-partial-alt", hiddenSegment.id, 26)
        val incomplete = row("incomplete-root", entry.id, 30, context = segment("incomplete", 0))
        row("after-incomplete", incomplete.id, 300)
        val syncRoot = row("sync-root", visible.id, 4, context = segment("complete", 0))
        val syncTail = row("sync-tail", syncRoot.id, 5, context = segment("complete", 1))
        row("off-intermediate-segment", syncRoot.id, 400)
        val reply = row("sync-reply", syncTail.id, 6, context = StorySyncTurnCodec.encodeReply(syncRoot.id))
        val detachedReply = row("detached-reply", entry.id, 500, context = StorySyncTurnCodec.encodeReply(syncRoot.id))
        val publicTail = row("public-tail", reply.id, 7)
        row("private-empty", publicTail.id, 600, audience = """["GM","PLAYER"]""", body = "")
        val engine = StoryRoomOrchestrator(db, gateway)

        engine.switchBranchHead(id, afterPrivate.id)
        // 当前头虽然在入口下方，玩家也不能沿隐藏祖先保留它。
        assertEquals(publicTail.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)
        val player = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        val timeline = player.timeline.filterIsInstance<StoryTimelineItem.Visible>()
        assertEquals(listOf(room.activeHeadMessageId, entry.id, visible.id, syncRoot.id, reply.id, publicTail.id),
            timeline.map { it.messageId })
        assertEquals(listOf(visible.id), timeline.single { it.messageId == visible.id }.orderedBranchMessageIds)
        assertEquals(2, timeline.single { it.messageId == syncRoot.id }.syncSegments.size)

        engine.switchToBranch(id, alternate.id)
        val before = rooms.getRoom(id)
        val missing = runCatching { engine.switchToBranch(id, "missing") }.exceptionOrNull()
        assertTrue(missing is IllegalArgumentException)
        for (hidden in listOf(directorOnly.id, unavailable.id, detachedReply.id)) {
            assertEquals(missing?.message, runCatching { engine.switchToBranch(id, hidden) }.exceptionOrNull()?.message)
        }
        assertTrue(runCatching { engine.switchToBranch(id, incomplete.id) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(before, rooms.getRoom(id))
        engine.switchBranchHead(id, afterPartial.id)
        val current = rooms.getRoom(id)
        val partialSwitch = runCatching { engine.switchToBranch(id, afterPartialAlternative.id) }.exceptionOrNull()
        assertEquals(missing?.message, partialSwitch?.message)
        assertEquals(current, rooms.getRoom(id))
        engine.switchToBranch(id, alternate.id)
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        assertEquals(afterPrivate.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)
    }

    @Test fun switchingEditedSyncBranchesKeepsOrdinaryRepliesAndStateAfterTheGroup() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("同步分支", listOf(actor("甲"), actor("主持", true)),
            opening = "公开开场"))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, gateway)
        val actions = listOf(
            StorySyncActionInput(StorySyncActionChannel.NARRATOR, "公开旁白"),
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "同步行动"),
        )
        val originalRun = engine.sendSyncTurn(id, actions)
        assertEquals("COMPLETED", originalRun.status)
        val original = db.storyArtifactDao().getRunCommits(id, originalRun.id).first().messageId
        engine.injectNarration(id, "旧线后续")
        val oldVisibleTail = rooms.getRoom(id)!!.activeHeadMessageId!!
        val gm = rooms.getParticipants(id).single { it.kind == "GM" }
        val silent = insert(id, "sync-silent", oldVisibleTail, 5, body = "", author = "GM", actor = gm.id)
        db.storyArtifactDao().insertTurnCommit(StoryTurnCommitEntity(silent.id, id, createdAt = silent.createdAt))
        val state = insert(id, "sync-state", silent.id, 6, body = "", author = "NARRATOR")
        insert(id, "uncommitted-silent", state.id, 7, body = "", author = "GM", actor = gm.id)
        val edit = engine.editAndRegenerateSyncTurn(id, original, actions.map { it.copy(content = "新版${it.content}") },
            StoryReader.Player)
        assertEquals("COMPLETED", edit.status)
        val replacement = db.storyArtifactDao().getRunCommits(id, edit.id).first().messageId
        engine.injectNarration(id, "新线后续")
        val newTail = rooms.getRoom(id)!!.activeHeadMessageId
        assertEquals(state.id, engine.switchToBranch(id, original).activeHeadMessageId)
        assertEquals(newTail, engine.switchToBranch(id, replacement).activeHeadMessageId)
        assertEquals(state.id, engine.switchBranchHead(id, original).activeHeadMessageId)
    }

    @Test fun blankSegmentsInCompleteGroupsDoNotTruncateTheBranch() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val entry = insert(id, "entry", room.activeHeadMessageId, 1)
        val alternate = insert(id, "alternate", room.activeHeadMessageId, 2)
        val blankRoot = insert(id, "blank-root", entry.id, 3, body = "", context = segment("first", 0))
        val firstTail = insert(id, "first-tail", blankRoot.id, 4, context = segment("first", 1))
        val ordinary = insert(id, "ordinary-fork", firstTail.id, 4)
        val secondRoot = insert(id, "second-root", firstTail.id, 5, context = segment("second", 0))
        val blankTail = insert(id, "blank-tail", secondRoot.id, 9, body = "", context = segment("second", 1))
        val engine = StoryRoomOrchestrator(db, gateway)

        engine.switchBranchHead(id, alternate.id)
        assertEquals(blankTail.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)
        val timeline = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
            .timeline.filterIsInstance<StoryTimelineItem.Visible>()
        assertEquals(listOf(ordinary.id, secondRoot.id), timeline.last().orderedBranchMessageIds)
        val moreRecent = insert(id, "ordinary-recent", firstTail.id, 7)
        engine.switchBranchHead(id, alternate.id)
        assertEquals(moreRecent.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)
        engine.switchBranchHead(id, alternate.id)
        assertEquals(blankTail.id, engine.switchBranchHead(id, firstTail.id).activeHeadMessageId)
        val sequel = insert(id, "public-sequel", blankTail.id, 10)
        engine.switchBranchHead(id, sequel.id)
        assertEquals(sequel.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)
        engine.switchBranchHead(id, alternate.id)
        assertEquals(sequel.id, engine.switchToBranch(id, entry.id).activeHeadMessageId)
    }

    private suspend fun insert(
        sessionId: String, id: String, parent: String?, time: Long, audience: String? = null,
        context: String? = null, body: String = id, author: String = "PLAYER", actor: String? = null,
    ): MessageEntity = MessageEntity(
        id, sessionId, "user", body, status = "completed", createdAt = time, parentMessageId = parent,
        storyAuthorKind = author, storyParticipantId = actor, visibleToJson = audience, turnContext = context,
    ).also { rooms.insertMessage(it) }

    private fun segment(id: String, order: Int): String =
        StorySyncTurnCodec.encode(StorySyncSegmentContext(id, order, 2))
}
