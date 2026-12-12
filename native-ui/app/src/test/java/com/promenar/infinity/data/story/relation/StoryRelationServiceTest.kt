package com.promenar.infinity.data.story.relation

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryRelationServiceTest : StoryTestRoom() {
    @Test fun `关系按方向唯一合并并随分支回滚`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val seats = manager.getCast(room.sessionId)
        val service = StoryRelationService(db)
        val edge = StoryRelationEdge(seats[0].id, seats[1].id, "信任", 300)
        service.saveInitialRelations(room.sessionId, listOf(edge))
        val access = StoryAccessPolicy(db)
        fun reader() = StoryReader.Player
        assertThat(service.read(access.openScope(room.sessionId, reader(), reader())).single().attitude).isEqualTo(100)
        val next = message(room.sessionId, "冲突", room.activeHeadMessageId)
        service.merge(room.sessionId, next.id, StoryRelationUpdate(upsert = listOf(edge.copy(label = "敌对"))))
        assertThat(service.read(access.openScope(room.sessionId, reader(), reader())).single().label).isEqualTo("敌对")
        val store = com.promenar.infinity.data.story.orchestration.StoryRunStore(db, access, { 1L })
        store.switchHead(room.sessionId, room.activeHeadMessageId!!)
        assertThat(service.read(access.openScope(room.sessionId, reader(), reader())).single().label).isEqualTo("信任")
    }

    @Test fun `私有关系按起点所有者隔离且公开上下文不包含秘密`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙"), actor("主持人", true)))
        val seats = manager.getCast(room.sessionId).filter { it.kind == "CHARACTER" }
        val a = seats[0].id
        val b = seats[1].id
        val service = StoryRelationService(db)
        service.saveInitialRelations(room.sessionId, listOf(
            StoryRelationEdge(a, b, "公开"),
            StoryRelationEdge(b, a, "甲不知道", visibility = StoryStateFieldVisibility.ACTOR_SECRET),
            StoryRelationEdge(a, "PLAYER", "玩家也可见", visibility = StoryStateFieldVisibility.ACTOR_PLAYER),
            StoryRelationEdge("PLAYER", a, "玩家私密", visibility = StoryStateFieldVisibility.PLAYER_PRIVATE),
            StoryRelationEdge("PLAYER", b, "主持机密", visibility = StoryStateFieldVisibility.GM_ONLY),
        ))
        val access = StoryAccessPolicy(db)
        val player = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        assertThat(service.read(player).map { it.label }).containsExactly("公开", "玩家也可见", "玩家私密")
        val actor = access.openScope(room.sessionId, StoryReader.Character(a), StoryReader.Character(a))
        assertThat(service.read(actor).map { it.label }).containsExactly("公开", "玩家也可见")
        assertThat(service.format(actor)).doesNotContain("甲不知道")
        val gm = access.openScope(room.sessionId, StoryReader.Gm, StoryReader.Gm, listOf("GM"))
        assertThat(service.read(gm)).hasSize(5)
        assertThat(service.format(gm)).contains("暗关系:GM_ONLY")
        val publicGm = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Gm)
        assertThat(service.format(publicGm)).doesNotContain("主持机密")
        assertThat(service.format(publicGm, hostPhase = true)).contains("主持机密")
    }

    @Test fun `非法自环与跨房席位被拒绝`() = runBlocking<Unit> {
        val room = room()
        val seat = manager.getCast(room.sessionId).single().id
        val service = StoryRelationService(db)
        assertThat(runCatching { service.saveInitialRelations(room.sessionId, listOf(StoryRelationEdge(seat, seat, "自环"))) }.isFailure).isTrue()
        assertThat(runCatching { service.saveInitialRelations(room.sessionId, listOf(StoryRelationEdge(seat, "foreign", "越界"))) }.isFailure).isTrue()
    }
    @Test fun `合并移除只处理指定方向并拒绝无效可见域及空标签`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val seats = manager.getCast(room.sessionId)
        val a = seats[0].id
        val b = seats[1].id
        val service = StoryRelationService(db)
        service.saveInitialRelations(room.sessionId, listOf(StoryRelationEdge(a, b, "  信任  "), StoryRelationEdge(b, a, "戒备", -200)))
        service.merge(room.sessionId, room.activeHeadMessageId!!, StoryRelationUpdate(remove = listOf(StoryRelationKey(a, b))))
        val access = StoryAccessPolicy(db)
        var scope = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        assertThat(service.read(scope).single().label).isEqualTo("戒备")
        assertThat(service.read(scope).single().attitude).isEqualTo(-100)
        for (edge in listOf(StoryRelationEdge(a, b, " "), StoryRelationEdge(a, b, "私密", visibility = StoryStateFieldVisibility.PLAYER_PRIVATE))) {
            assertThat(runCatching { service.merge(room.sessionId, room.activeHeadMessageId!!, StoryRelationUpdate(upsert = listOf(edge))) }.isFailure).isTrue()
        }
        scope = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        assertThat(service.read(scope)).hasSize(1)
    }

    @Test fun `派生重建保留用户关系且私聊锚点关系不会进入公开上下文`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val seats = manager.getCast(room.sessionId)
        val service = StoryRelationService(db)
        service.saveInitialRelations(room.sessionId, listOf(StoryRelationEdge(seats[0].id, seats[1].id, "公开关系")))
        val private = message(room.sessionId, "私聊", room.activeHeadMessageId, audience = listOf(seats[1].id, "PLAYER"))
        service.merge(room.sessionId, private.id, StoryRelationUpdate(upsert = listOf(StoryRelationEdge(seats[0].id, seats[1].id, "私聊改变"))))
        db.storyArtifactDao().deleteDerivedArtifactsForSubtree(room.sessionId, private.id)
        val scope = StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Character(seats[0].id), StoryReader.Character(seats[0].id))
        assertThat(service.format(scope)).contains("公开关系")
        assertThat(service.format(scope)).doesNotContain("私聊改变")
        assertThat(db.storyArtifactDao().getArtifacts(room.sessionId, "RELATION_SNAPSHOT")).hasSize(2)
    }

    @Test fun `混合受众不得借主持人身份读取暗关系`() = runBlocking<Unit> {
        val source = room(cast = listOf(actor("甲"), actor("乙"), actor("主持人", true)))
        val seat = manager.getCast(source.sessionId).first { it.kind == "CHARACTER" }.id
        val service = StoryRelationService(db)
        service.saveInitialRelations(source.sessionId, listOf(
            StoryRelationEdge("PLAYER", seat, "混合暗关系机密", visibility = StoryStateFieldVisibility.GM_ONLY),
            StoryRelationEdge(seat, "PLAYER", "所有者私有关系", visibility = StoryStateFieldVisibility.ACTOR_SECRET),
        ))
        val scope = StoryAccessPolicy(db).openScope(source.sessionId, StoryReader.Gm, StoryReader.Gm, listOf("GM", "PLAYER"))
        assertThat(service.format(scope)).doesNotContain("混合暗关系机密")
        assertThat(service.format(scope, hostPhase = true)).doesNotContain("混合暗关系机密")
        assertThat(service.format(scope)).doesNotContain("所有者私有关系")
        val ownerScope = StoryAccessPolicy(db).openScope(source.sessionId, StoryReader.Gm, StoryReader.Gm, listOf("GM", seat))
        assertThat(service.format(ownerScope)).contains("所有者私有关系")
        assertThat(service.format(ownerScope)).doesNotContain("混合暗关系机密")
        val other = manager.getCast(source.sessionId).last { it.kind == "CHARACTER" }.id
        val mixedScope = StoryAccessPolicy(db).openScope(source.sessionId, StoryReader.Gm, StoryReader.Gm, listOf("GM", seat, other))
        assertThat(service.format(mixedScope)).doesNotContain("所有者私有关系")
    }

    @Test fun `退场角色的历史关系不阻断后续合并并可以移除`() = runBlocking<Unit> {
        val source = room(cast = listOf(actor("甲"), actor("乙"), actor("丙")))
        val seats = manager.getCast(source.sessionId)
        val service = StoryRelationService(db)
        service.saveInitialRelations(source.sessionId, listOf(StoryRelationEdge(seats[0].id, seats[1].id, "历史关系")))
        manager.removeParticipant(source.sessionId, seats[0].id)
        service.merge(source.sessionId, source.activeHeadMessageId!!, StoryRelationUpdate(upsert = listOf(StoryRelationEdge(seats[2].id, seats[1].id, "新关系"))))
        val access = StoryAccessPolicy(db)
        assertThat(service.read(access.openScope(source.sessionId, StoryReader.Player, StoryReader.Player))).hasSize(2)
        service.merge(source.sessionId, source.activeHeadMessageId!!, StoryRelationUpdate(remove = listOf(StoryRelationKey(seats[0].id, seats[1].id))))
        assertThat(service.read(access.openScope(source.sessionId, StoryReader.Player, StoryReader.Player)).single().label).isEqualTo("新关系")
    }

}
