package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.withTransaction
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.storage.*
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.relation.*
import kotlinx.serialization.json.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryDraftRuntimeTest : StoryTestRoom() {
    @Test fun `克隆草稿使用新席位且只复制开场状态`() = runBlocking<Unit> {
        val source = room()
        val sourceSeat = manager.getCast(source.sessionId).single()
        message(source.sessionId, "试演", source.activeHeadMessageId)
        val cloned = manager.cloneRoomAsDraft(source.sessionId)
        val seat = manager.getCast(cloned.sessionId).single()
        assertThat(seat.id).isNotEqualTo(sourceSeat.id)
        assertThat(db.storyRoomDao().getSession(cloned.sessionId)!!.title).endsWith("（副本）")
        assertThat(hasStartedStoryTurns(db.storyRoomDao().getMessages(cloned.sessionId))).isFalse()
        val initial = db.storyArtifactDao().getStateVersion(cloned.sessionId, cloned.activeHeadMessageId!!)!!
        assertThat(initial.snapshotJson).contains(seat.id)
        assertThat(initial.snapshotJson).doesNotContain(sourceSeat.id)
    }

    @Test fun `防剧透克隆与重置拒绝玩家且不产生副作用`() = runBlocking<Unit> {
        val source = manager.createRoom(StoryRoomDraft("锁定", listOf(actor("甲")), spoilerLocked = true))
        assertThat(runCatching { manager.cloneRoomAsDraft(source.sessionId) }.isFailure).isTrue()
        assertThat(runCatching { manager.resetRoomToDraft(source.sessionId) }.isFailure).isTrue()
        assertThat(db.storyRoomDao().listTheaterSessions()).hasSize(1)
        val clone = manager.cloneRoomAsDraft(source.sessionId, viewerIsDirector = true)
        assertThat(clone.spoilerLocked).isFalse()
        manager.requireDraftRoom(clone)
    }

    @Test fun `重置清除所有试演分支和运行记录但保留开场快照`() = runBlocking<Unit> {
        val source = room()
        val turn = message(source.sessionId, "行动", source.activeHeadMessageId)
        val dao = db.storyArtifactDao()
        dao.insertDiceRoll(StoryDiceRollEntity("dice", source.sessionId, turn.id, "call", "PLAYER",
            inputJson = "{}", resultJson = "{}", createdAt = 1))
        val store = StoryRunStore(db, StoryAccessPolicy(db), { 1L })
        val lease = store.acquire(source.sessionId, "key", "CONTINUE", null).run
        assertThat(runCatching { manager.resetRoomToDraft(source.sessionId) }.isFailure).isTrue()
        store.finish(lease, "COMPLETED")
        manager.resetRoomToDraft(source.sessionId)
        assertThat(db.storyRoomDao().getMessages(source.sessionId).map { it.id }).containsExactly(source.activeHeadMessageId)
        assertThat(dao.getAllDiceRolls(source.sessionId)).isEmpty()
        assertThat(db.storyRoomDao().getLatestRun(source.sessionId)).isNull()
        assertThat(dao.getStateVersion(source.sessionId, source.activeHeadMessageId!!)!!.source).isEqualTo("INITIAL")
        manager.requireDraftRoom(db.storyRoomDao().getRoom(source.sessionId)!!)
    }

    @Test fun `章节回滚保留后续分支并静默恢复剧本`() = runBlocking<Unit> {
        val source = room()
        val store = StoryRunStore(db, StoryAccessPolicy(db), { 1L })
        val bookmark = store.createChapterBookmark(source.sessionId, source.activeHeadMessageId!!, "开场", "备注")
        val later = message(source.sessionId, "后续剧情", source.activeHeadMessageId)
        manager.updateRoomScenario(source.sessionId, StoryRoomScenario(currentAct = "第二幕", hiddenTruth = "秘密"), true)
        store.restoreChapterBookmark(source.sessionId, bookmark.id)
        assertThat(db.storyRoomDao().getRoom(source.sessionId)!!.activeHeadMessageId).isEqualTo(source.activeHeadMessageId)
        assertThat(db.storyRoomDao().getRoom(source.sessionId)!!.playerSnapshot().scenario.currentAct).isEmpty()
        assertThat(db.storyRoomDao().getMessage(source.sessionId, later.id)).isNotNull()
        store.switchHead(source.sessionId, later.id)
        store.renameChapterBookmark(source.sessionId, bookmark.id, "第一章")
        val snap = StoryRoomSnapshotService(db).observeRoomSnapshot(source.sessionId, StoryReader.Player)
        val snapshot = kotlinx.coroutines.withTimeout(10000) { snap.first { it != null }!! }
        assertThat(snapshot.bookmarks.single().title).isEqualTo("第一章")
        store.deleteChapterBookmark(source.sessionId, bookmark.id)
        assertThat(db.storyArtifactDao().getArtifacts(source.sessionId, "CHAPTER_BOOKMARK")).isEmpty()
    }
    @Test fun `克隆精准重映射初始状态卡字段权限世界书和关系`() = runBlocking<Unit> {
        val source = room(cast = listOf(actor("甲"), actor("乙")))
        val seats = manager.getCast(source.sessionId)
        val a = seats[0].id
        val b = seats[1].id
        val dao = db.storyArtifactDao()
        val initial = dao.getStateVersion(source.sessionId, source.activeHeadMessageId!!)!!
        val board = storySnapshotJson.decodeFromString<StoryStateBoardEnvelope>(initial.snapshotJson)
        val card = board.cards.single { it.ownerId == a }.copy(
            board = StateBoard("甲", listOf(StateField("target", "目标", "text", JsonPrimitive(b)))),
            fieldAcl = mapOf("target" to StoryFieldAcl(StoryVisibility.SECRET, listOf(a, b, "GM"))),
        )
        dao.updateStateVersion(initial.copy(snapshotJson = storySnapshotJson.encodeToString(board.copy(cards = board.cards.map {
            if (it.id == a) card else it
        }))))
        db.storyRoomDao().saveLorebookBinding(SessionLorebookEntity("binding", source.sessionId, sortIndex = 0,
            bookSnapshotJson = "{}", entryAclMapJson = """{"entry":["$a","GM"]}""", createdAt = 1, updatedAt = 1))
        StoryRelationService(db).saveInitialRelations(source.sessionId, listOf(StoryRelationEdge(a, b, "互信")))
        val clone = manager.cloneRoomAsDraft(source.sessionId)
        val copied = manager.getCast(clone.sessionId)
        val ca = copied.first { it.displayName == seats[0].displayName }.id
        val cb = copied.first { it.displayName == seats[1].displayName }.id
        val clonedBoard = storySnapshotJson.decodeFromString<StoryStateBoardEnvelope>(dao.getStateVersion(clone.sessionId, clone.activeHeadMessageId!!)!!.snapshotJson)
        val copiedCard = clonedBoard.cards.single { it.ownerId == ca }
        assertThat(copiedCard.id).isEqualTo(ca)
        assertThat(copiedCard.fieldAcl.getValue("target").visibleTo).containsExactly(ca, cb, "GM")
        assertThat(copiedCard.board.fields.single().value).isEqualTo(JsonPrimitive(cb))
        assertThat(db.storyRoomDao().getLorebookBindings(clone.sessionId).single().entryAclMapJson).contains(ca)
        val relation = StoryRelationService(db).read(StoryAccessPolicy(db).openScope(clone.sessionId, StoryReader.Player, StoryReader.Player)).single()
        assertThat(relation.fromId).isEqualTo(ca)
        assertThat(relation.toId).isEqualTo(cb)
        assertThat(remapSeatReferences(JsonPrimitive("前缀$a"), mapOf(a to ca))).isEqualTo(JsonPrimitive("前缀$a"))
    }

    @Test fun `重置恢复开场在场基线并保留开场关系清理所有派生产物`() = runBlocking<Unit> {
        val source = room(cast = listOf(actor("甲"), actor("乙")))
        val seats = manager.getCast(source.sessionId)
        val a = seats[0]
        val b = seats[1]
        StoryRelationService(db).saveInitialRelations(source.sessionId, listOf(StoryRelationEdge(a.id, b.id, "开场关系")))
        val turn = message(source.sessionId, "试演", source.activeHeadMessageId)
        db.storyRoomDao().saveParticipant(a.copy(presence = "ABSENT", characterSnapshotJson = storySnapshotJson.encodeToString(
            a.snapshot().copy(absenceNote = "途中离开", presenceBaseline = StoryPresenceBaseline(true, "", null)),
        )))
        val dao = db.storyArtifactDao()
        for (kind in listOf("SUMMARY", "MEMORY", "GRAPH", "CHAPTER_BOOKMARK", "RELATION_SNAPSHOT")) {
            dao.insertArtifact(StoryArtifactEntity("artifact-$kind", source.sessionId, turn.id, kind, "PUBLIC", kind, payloadJson = "{}", createdAt = 2))
        }
        dao.insertStateVersion(StoryStateBoardVersionEntity("later-state", source.sessionId, turn.id, "TURN", "{}", 2))
        val restored = manager.resetRoomToDraft(source.sessionId)
        assertThat(restored.headRevision).isGreaterThan(source.headRevision)
        assertThat(restored.policyRevision).isGreaterThan(source.policyRevision)
        val actor = manager.getCast(source.sessionId).first { it.id == a.id }
        assertThat(actor.presence).isEqualTo("PRESENT")
        assertThat(actor.snapshot().presenceBaseline).isNull()
        assertThat(actor.snapshot().absenceNote).isEmpty()
        assertThat(dao.getStateVersions(source.sessionId)).hasSize(1)
        for (kind in listOf("SUMMARY", "MEMORY", "GRAPH", "CHAPTER_BOOKMARK")) assertThat(dao.getArtifacts(source.sessionId, kind)).isEmpty()
        assertThat(dao.getArtifacts(source.sessionId, "RELATION_SNAPSHOT")).hasSize(1)
        db.withTransaction { db.query("PRAGMA foreign_key_check", emptyArray()).use { assertThat(it.count).isEqualTo(0) } }
    }

    @Test fun `章节校验归属标题运行门禁与派生重建保护`() = runBlocking<Unit> {
        val source = room()
        val other = room("另房")
        val store = StoryRunStore(db, StoryAccessPolicy(db), { 1L })
        assertThat(runCatching { store.createChapterBookmark(source.sessionId, other.activeHeadMessageId!!, "越界") }.isFailure).isTrue()
        assertThat(runCatching { store.createChapterBookmark(source.sessionId, source.activeHeadMessageId!!, " ") }.isFailure).isTrue()
        val bookmark = store.createChapterBookmark(source.sessionId, source.activeHeadMessageId!!, "开场")
        db.storyArtifactDao().deleteDerivedArtifactsForSubtree(source.sessionId, source.activeHeadMessageId!!)
        assertThat(db.storyArtifactDao().getArtifacts(source.sessionId, "CHAPTER_BOOKMARK")).hasSize(1)
        assertThat(runCatching { store.deleteChapterBookmark(other.sessionId, bookmark.id) }.isFailure).isTrue()
        val lease = store.acquire(source.sessionId, "busy", "TURN", null).run
        assertThat(runCatching { store.restoreChapterBookmark(source.sessionId, bookmark.id) }.isFailure).isTrue()
        store.finish(lease, "COMPLETED")
        store.restoreChapterBookmark(source.sessionId, bookmark.id)
    }

    @Test fun `重置事务失败不删除原剧情与状态`() = runBlocking<Unit> {
        val source = room()
        val turn = message(source.sessionId, "保留剧情", source.activeHeadMessageId)
        val before = db.storyRoomDao().getRoom(source.sessionId)
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER deny_room_reset BEFORE UPDATE ON story_rooms BEGIN SELECT RAISE(ABORT, 'fixture'); END")
        assertThat(runCatching { manager.resetRoomToDraft(source.sessionId) }.isFailure).isTrue()
        assertThat(db.storyRoomDao().getMessage(source.sessionId, turn.id)).isNotNull()
        assertThat(db.storyRoomDao().getRoom(source.sessionId)).isEqualTo(before)
    }

    @Test fun `重置清除同一数据库所有图谱服务实例的房间缓存`() = runBlocking<Unit> {
        val source = room()
        val scope = StoryAccessPolicy(db).openScope(source.sessionId, StoryReader.Player, StoryReader.Player)
        val first = com.promenar.infinity.data.story.graph.StoryGraphService(db)
        val second = com.promenar.infinity.data.story.graph.StoryGraphService(db)
        first.query(scope, "甲")
        second.query(scope, "甲")
        assertThat(first.cachedSessions()).contains(source.sessionId)
        assertThat(second.cachedSessions()).contains(source.sessionId)
        manager.resetRoomToDraft(source.sessionId)
        assertThat(first.cachedSessions()).doesNotContain(source.sessionId)
        assertThat(second.cachedSessions()).doesNotContain(source.sessionId)
    }

}
