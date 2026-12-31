package com.promenar.infinity.data.story.retrieval

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.context.StoryStateProjection
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.graph.*
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryBranchAndSummaryIsolationTest : StoryTestRoom() {
    @Test fun `图谱缓存命中并识别同时间覆盖及来源正文原位修改`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val actor = StoryReader.Character(db.storyRoomDao().getParticipants(id).single().id)
        val access = StoryAccessPolicy(db)
        val scope = access.openScope(id, StoryReader.Player, actor)
        val anchor = requireNotNull(room.activeHeadMessageId)
        val graph = StoryGraphService(db) { 123L }

        graph.record(scope, listOf(anchor), listOf(StoryGraphFact("城门", "通往", "旧港口")))
        val first = graph.query(scope, "城门")
        assertThat(graph.query(scope, "城门")).isSameInstanceAs(first)
        graph.record(scope, listOf(anchor), listOf(StoryGraphFact("城门", "通往", "新港口")))
        assertThat(graph.query(scope, "城门").edges.single().target).isEqualTo("新港口")

        db.withTransaction {
            db.openHelper.writableDatabase.execSQL("UPDATE messages SET content = ? WHERE id = ?", arrayOf("覆盖正文", anchor))
        }
        assertThat(graph.query(scope, "城门").edges).isEmpty()
        val refreshed = access.openScope(id, StoryReader.Player, actor)
        assertThat(graph.query(refreshed, "城门").edges).isEmpty()
    }

    @Test fun `重说保留旧分支 但旧分支五类产物立即退出新投影`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val actor = StoryReader.Character(db.storyRoomDao().getParticipants(id).single().id)
        val access = StoryAccessPolicy(db)
        val retrieval = StoryRetrievalService(db)
        val graph = StoryGraphService(db)
        val state = StoryStateProjection(db)
        val old = message(id, "旧线城门", room.activeHeadMessageId)
        val before = access.openScope(id, StoryReader.Player, actor)
        retrieval.storeMemory(before, "memory", listOf(old.id), "旧线城门")
        retrieval.storeState(before, "城门", "状态", "旧线开启", listOf(old.id))
        retrieval.storeSummary(before, before.activeChain.map { it.id }, "旧线摘要")
        graph.record(before, listOf(old.id), listOf(StoryGraphFact("城门", "守护", "旧线守卫")))
        db.storyArtifactDao().insertStateVersion(StoryStateBoardVersionEntity(
            "old-state", id, old.id, "TURN", """{"version":2,"shared":{"board":{"title":"旧线状态板","fields":[]}}}""", 1,
        ))
        assertThat(retrieval.findSummary(before)?.text).isEqualTo("旧线摘要")
        assertThat(graph.query(before, "城门").edges).hasSize(1)
        assertThat(state.format(before)).contains("旧线状态板")

        val sibling = message(id, "同级新线", room.activeHeadMessageId)
        val after = access.openScope(id, StoryReader.Player, actor)
        assertThat(retrieval.searchMemory(after, "旧线").isEmpty()).isTrue()
        assertThat(retrieval.latestState(after)).isEmpty()
        assertThat(retrieval.findSummary(after)).isNull()
        assertThat(graph.query(after, "城门").nodes).isEmpty()
        assertThat(state.format(after)).doesNotContain("旧线状态板")
        assertThat(db.storyRoomDao().getMessage(id, old.id)?.content).isEqualTo("旧线城门")
        assertThat(db.storyRoomDao().getMessage(id, sibling.id)?.parentMessageId).isEqualTo(old.parentMessageId)
        assertThat(db.storyArtifactDao().getArtifacts(id, "SUMMARY")).hasSize(1)
    }

    @Test fun `摘要随覆盖正文和策略修订失效 可在追加公开消息后复用`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val actor = StoryReader.Character(db.storyRoomDao().getParticipants(id).single().id)
        val access = StoryAccessPolicy(db)
        val retrieval = StoryRetrievalService(db)
        val opening = requireNotNull(room.activeHeadMessageId)
        val before = access.openScope(id, StoryReader.Player, actor)
        retrieval.storeSummary(before, listOf(opening), "原摘要")
        val second = message(id, "继续", opening)
        val appended = access.openScope(id, StoryReader.Player, actor)
        assertThat(retrieval.findSummary(appended)?.text).isEqualTo("原摘要")
        db.withTransaction {
            db.openHelper.writableDatabase.execSQL("UPDATE messages SET content = ? WHERE id = ?", arrayOf("改写", opening))
        }
        val rewritten = access.openScope(id, StoryReader.Player, actor)
        assertThat(retrieval.findSummary(rewritten)).isNull()
        retrieval.storeSummary(rewritten, listOf(opening, second.id), "重建")
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        val changedPolicy = access.openScope(id, StoryReader.Player, actor)
        assertThat(retrieval.findSummary(changedPolicy)).isNull()
        assertThat(runCatching { retrieval.findSummary(rewritten) }.isFailure).isTrue()
    }

    @Test fun `缺失来源链接的残存产物即使预热过也不返回`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val actor = StoryReader.Character(db.storyRoomDao().getParticipants(id).single().id)
        val opening = requireNotNull(room.activeHeadMessageId)
        val head = message(id, "城门关闭", opening)
        val scope = StoryAccessPolicy(db).openScope(id, StoryReader.Player, actor)
        val retrieval = StoryRetrievalService(db)
        val graph = StoryGraphService(db)
        val sourceIds = listOf(opening, head.id)
        retrieval.storeMemory(scope, "two", sourceIds, "城门开启")
        graph.record(scope, sourceIds, listOf(StoryGraphFact("城门", "连通", "广场")))
        assertThat(retrieval.searchMemory(scope, "城门")).hasSize(1)
        assertThat(graph.query(scope, "城门").edges).hasSize(1)

        val alien = room("另一间房")
        db.withTransaction {
            val existing = db.storyArtifactDao().getArtifacts(id, "MEMORY").single()
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO story_artifact_sources(artifact_id, session_id, message_id, ordinal) VALUES (?, ?, ?, ?)",
                arrayOf<Any?>(existing.id, alien.sessionId, alien.activeHeadMessageId, 2),
            )
        }
        assertThat(retrieval.searchMemory(scope, "城门")).isEmpty()
        db.withTransaction {
            db.openHelper.writableDatabase.execSQL("DELETE FROM story_artifact_sources WHERE session_id = ?", arrayOf(alien.sessionId))
        }
        assertThat(retrieval.searchMemory(scope, "城门")).hasSize(1)

        db.withTransaction {
            val artifacts = db.storyArtifactDao()
            val memoryId = artifacts.getArtifacts(id, "MEMORY").single().id
            val graphId = artifacts.getArtifacts(id, "GRAPH").single().id
            for (artifact in listOf(memoryId, graphId)) {
                db.openHelper.writableDatabase.execSQL(
                    "DELETE FROM story_artifact_sources WHERE artifact_id = ? AND message_id = ?", arrayOf(artifact, opening),
                )
                db.openHelper.writableDatabase.execSQL(
                    "UPDATE story_artifact_sources SET ordinal = 0 WHERE artifact_id = ?", arrayOf(artifact),
                )
            }
        }
        assertThat(retrieval.searchMemory(scope, "城门")).isEmpty()
        assertThat(graph.query(scope, "城门").edges).isEmpty()
    }

    @Test fun `覆盖同一前缀的兄弟摘要各自保留`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val root = requireNotNull(room.activeHeadMessageId)
        val rooms = db.storyRoomDao()
        val actor = StoryReader.Character(rooms.getParticipants(id).single().id)
        val access = StoryAccessPolicy(db)
        val retrieval = StoryRetrievalService(db)
        val before = message(id, "旧分支", root)
        retrieval.storeSummary(access.openScope(id, StoryReader.Player, actor), listOf(root), "旧摘要")
        message(id, "新分支", root)
        val newScope = access.openScope(id, StoryReader.Player, actor)
        assertThat(retrieval.findSummary(newScope)).isNull()
        retrieval.storeSummary(newScope, listOf(root), "新摘要")
        assertThat(retrieval.findSummary(newScope)?.text).isEqualTo("新摘要")
        val current = requireNotNull(rooms.getRoom(id))
        rooms.updateRoom(current.copy(activeHeadMessageId = before.id, headRevision = current.headRevision + 1))
        assertThat(retrieval.findSummary(access.openScope(id, StoryReader.Player, actor))?.text).isEqualTo("旧摘要")
    }

    @Test fun `同锚点私密新值获准时按写入顺序覆盖且不影响公开`() = runBlocking<Unit> {
        val room = room()
        val actor = StoryReader.Character(db.storyRoomDao().getParticipants(room.sessionId).single().id)
        val access = StoryAccessPolicy(db)
        val public = access.openScope(room.sessionId, StoryReader.Player, actor)
        val private = access.openScope(room.sessionId, StoryReader.Player, actor, listOf(actor.participantId))
        val retrieval = StoryRetrievalService(db) { 1 }
        val anchor = listOf(requireNotNull(room.activeHeadMessageId))
        retrieval.storeState(public, "城门", "状态", "a", anchor)
        retrieval.storeState(private, "城门", "状态", "z", anchor)
        assertThat(retrieval.latestState(public).single().value).isEqualTo("a")
        assertThat(retrieval.latestState(private).single().value).isEqualTo("z")
    }

    @Test fun `仅私聊尾部不同的兄弟分支也不能覆盖或串用公开摘要`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val root = requireNotNull(room.activeHeadMessageId)
        val rooms = db.storyRoomDao()
        val actor = StoryReader.Character(rooms.getParticipants(id).single().id)
        val access = StoryAccessPolicy(db)
        val retrieval = StoryRetrievalService(db)
        val branchA = message(id, "甲的私聊", root, audience = listOf("PLAYER"))
        val scopeA = access.openScope(id, StoryReader.Player, actor)
        retrieval.storeSummary(scopeA, listOf(root), "分支甲摘要")

        message(id, "乙的私聊", root, audience = listOf("PLAYER"))
        val scopeB = access.openScope(id, StoryReader.Player, actor)
        assertThat(scopeB.stageMessageIds()).isEqualTo(scopeA.stageMessageIds())
        assertThat(retrieval.findSummary(scopeB)).isNull()
        retrieval.storeSummary(scopeB, listOf(root), "分支乙摘要")
        assertThat(retrieval.findSummary(scopeB)?.text).isEqualTo("分支乙摘要")

        val current = requireNotNull(rooms.getRoom(id))
        rooms.updateRoom(current.copy(activeHeadMessageId = branchA.id, headRevision = current.headRevision + 1))
        assertThat(retrieval.findSummary(access.openScope(id, StoryReader.Player, actor))?.text).isEqualTo("分支甲摘要")
    }
}
