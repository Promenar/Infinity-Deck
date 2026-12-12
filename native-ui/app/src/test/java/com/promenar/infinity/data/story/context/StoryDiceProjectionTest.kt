package com.promenar.infinity.data.story.context

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.storage.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryDiceProjectionTest : StoryTestRoom() {
    @Test fun `上下文只注入受众目击明骰且扩写不注入`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("主持人", true)))
        val dao = db.storyArtifactDao()
        val ids = manager.getCast(room.sessionId).map { it.id }.toSet()
        repeat(15) { i ->
            dao.insertDiceRoll(StoryDiceRollEntity("dice-$i", room.sessionId, room.activeHeadMessageId!!, "call-$i", "PLAYER",
                inputJson = """{"reason":"理由$i","secret":${i == 14}}""",
                resultJson = """{"expression":"1d20","total":20,"dc":10,"success":true,"critical":"SUCCESS"}""",
                visibleToJson = if (i == 14) StoryVisibilityCodec.encode(listOf("GM"), ids) else null,
                createdAt = i.toLong()))
        }
        val access = StoryAccessPolicy(db)
        val player = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        val projection = StoryDiceProjection(db)
        val publicText = projection.format(player)
        assertThat(publicText).contains("理由13")
        assertThat(publicText).doesNotContain("理由14")
        assertThat(publicText.lines().filter { "[公开]" in it }).hasSize(5)
        val gm = access.openScope(room.sessionId, StoryReader.Gm, StoryReader.Gm, listOf("GM"))
        assertThat(projection.format(gm)).contains("[暗骰]")
        assertThat(projection.format(gm).lines().filter { "1d20" in it }).hasSize(12)
        val builder = StoryTurnContextBuilder(db)
        val publicGm = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Gm)
        assertThat(builder.build(publicGm).usageParts.single { it.id == "dice_log" }.content).doesNotContain("理由14")
        assertThat(builder.build(publicGm, StoryContextOptions(hostSettlementBoard = true)).usageParts.single { it.id == "dice_log" }.content).contains("理由14")
        assertThat(builder.build(gm).usageParts.single { it.id == "dice_log" }.content).contains("理由14")
        val expanded = builder.build(player, StoryContextOptions(playerIntent = "观察"))
        assertThat(expanded.usageParts.filter { it.id == "dice_log" }.all { it.content.isEmpty() }).isTrue()
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player).first()!!
        assertThat(snapshot.diceLog).hasSize(14)
        assertThat(snapshot.hiddenDiceCount).isEqualTo(1)
        assertThat(snapshot.diceLog.any { it.isSecret }).isFalse()
    }
    @Test fun `暗骰标识损坏授权与未目击私聊在角色上下文中全部隔离`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙"), actor("主持人", true)))
        val seats = manager.getCast(room.sessionId)
        val a = seats.first { it.kind == "CHARACTER" }
        val b = seats.last { it.kind == "CHARACTER" }
        val private = message(room.sessionId, "乙的私聊", room.activeHeadMessageId, audience = listOf(b.id, "PLAYER"))
        val dao = db.storyArtifactDao()
        val ids = seats.map { it.id }.toSet()
        fun roll(id: String, anchor: String, input: String, audience: String? = null) = StoryDiceRollEntity(
            id, room.sessionId, anchor, id, "PLAYER", inputJson = input,
            resultJson = """{"expression":"1d100","total":5,"skill_value":50,"success":true}""",
            visibleToJson = audience, createdAt = 1)
        dao.insertDiceRoll(roll("unseen", private.id, """{"reason":"私聊事由"}""", StoryVisibilityCodec.encode(listOf(b.id, "PLAYER"), ids)))
        dao.insertDiceRoll(roll("secret-public-anchor", room.activeHeadMessageId!!, """{"secret":true,"reason":"暗骰事由"}"""))
        val access = StoryAccessPolicy(db)
        val scope = access.openScope(room.sessionId, StoryReader.Character(a.id), StoryReader.Character(a.id))
        assertThat(StoryDiceProjection(db).format(scope)).isEmpty()
        val player = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        assertThat(StoryDiceProjection(db).project(player).items.map { it.id }).containsExactly("unseen")
        assertThat(StoryDiceProjection(db).project(player).hiddenDiceCount).isEqualTo(1)
        val off = message(room.sessionId, "未选", room.activeHeadMessageId, makeHead = false)
        dao.insertDiceRoll(roll("off", off.id, """{"reason":"未选骰子"}"""))
        assertThat(StoryDiceProjection(db).project(player).items.map { it.id }).doesNotContain("off")
    }

    @Test fun `判定文本总预算封顶且优先保留最新结果`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("主持人", true)))
        repeat(20) { i -> db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity(
            "dice-$i", room.sessionId, room.activeHeadMessageId!!, "call-$i", "PLAYER",
            inputJson = """{"reason":"最近$i${"长事由".repeat(100)}"}""",
            resultJson = """{"expression":"1d20","total":$i}""", createdAt = i.toLong())) }
        val scope = StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Gm, StoryReader.Gm, listOf("GM"))
        val text = StoryDiceProjection(db).format(scope)
        assertThat(text.length).isAtMost(1500)
        assertThat(text).contains("最近19")
        assertThat(text).doesNotContain("最近0")
    }

    @Test fun `混合受众含主持人仍不能读取暗骰`() = runBlocking<Unit> {
        val source = room(cast = listOf(actor("甲"), actor("主持人", true)))
        db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity("secret", source.sessionId, source.activeHeadMessageId!!,
            "roll", "PLAYER", inputJson = """{"secret":true,"reason":"混合暗骰机密"}""",
            resultJson = """{"expression":"1d20","total":20}""", visibleToJson = """["GM"]""", createdAt = 1))
        val scope = StoryAccessPolicy(db).openScope(source.sessionId, StoryReader.Gm, StoryReader.Gm, listOf("GM", "PLAYER"))
        assertThat(StoryDiceProjection(db).format(scope)).doesNotContain("混合暗骰机密")
        assertThat(StoryDiceProjection(db).format(scope, hostPhase = true)).doesNotContain("混合暗骰机密")
    }

    @Test fun `天然极值标记不覆盖实际阈值成败`() {
        val item = StoryDiceLogItem("roll", "anchor", null, "玩家", false, null, "1d20", 20,
            dc = 30, success = false, critical = "SUCCESS")
        assertThat(item.outcome).contains("失败")
        assertThat(item.outcome).contains("大成功")
    }

}
