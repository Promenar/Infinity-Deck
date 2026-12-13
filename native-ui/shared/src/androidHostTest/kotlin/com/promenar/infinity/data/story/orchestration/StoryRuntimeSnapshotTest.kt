package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.withTransaction
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.relation.*
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryRuntimeSnapshotTest : StoryTestRoom() {
    @Test fun `玩家快照隐藏私聊书签暗关系和剧本机密导演可查看`() = runBlocking<Unit> {
        val source = room(cast = listOf(actor("甲"), actor("主持人", true)))
        val id = source.sessionId
        val seat = manager.getCast(id).first { it.kind == "CHARACTER" }.id
        val store = StoryRunStore(db, StoryAccessPolicy(db), { 1L })
        val secretScenario = StoryRoomScenario(currentAct = "第一幕", hiddenTruth = "剧本隐秘", worldTimeline = "幕后时间轴", privateObjective = "隐藏目标")
        manager.updateRoomScenario(id, secretScenario, true)
        store.createChapterBookmark(id, source.activeHeadMessageId!!, "公共书签")
        StoryRelationService(db).saveInitialRelations(id, listOf(
            StoryRelationEdge("PLAYER", seat, "公开关系"),
            StoryRelationEdge(seat, "PLAYER", "暗关系", visibility = StoryStateFieldVisibility.GM_ONLY),
        ))
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        val private = message(id, "主持私聊隐秘", source.activeHeadMessageId, audience = listOf("GM"))
        store.createChapterBookmark(id, private.id, "主持私聊书签")
        db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity("secret", id, private.id, "roll", "PLAYER",
            inputJson = """{"secret":true,"reason":"隐藏事由"}""", resultJson = """{"expression":"1d20","total":19}""",
            visibleToJson = """["GM"]""", createdAt = 2))
        val service = StoryRoomSnapshotService(db)
        val director = service.observeRoomSnapshot(id, StoryReader.Director).first()!!
        assertThat(director.diceLog.single().reason).isEqualTo("隐藏事由")
        assertThat(director.bookmarks).hasSize(2)
        assertThat(director.relations).hasSize(2)
        assertThat(director.hiddenDiceCount).isEqualTo(0)
        manager.setSpoilerLock(id, true)
        val player = service.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertThat(player.diceLog).isEmpty()
        assertThat(player.hiddenDiceCount).isEqualTo(1)
        assertThat(player.bookmarks.single().title).isEqualTo("公共书签")
        assertThat(player.relations.single().label).isEqualTo("公开关系")
        for (secret in listOf("剧本隐秘", "幕后时间轴", "隐藏目标", "主持私聊隐秘", "主持私聊书签", "暗关系", "隐藏事由")) {
            assertThat(player.toString()).doesNotContain(secret)
        }
        assertThat(service.observeRoomSnapshot(id, StoryReader.Director).first()).isNull()
        manager.updateRoomScenario(id, StoryRoomScenario(currentAct = "第二幕"), false)
        store.restoreChapterBookmark(id, player.bookmarks.single().id)
        assertThat(db.storyRoomDao().getRoom(id)!!.playerSnapshot().scenario).isEqualTo(secretScenario)
        assertThat(service.observeRoomSnapshot(id, StoryReader.Player).first()!!.scenario.hiddenTruth).isEmpty()
    }

    @Test fun `指纹覆盖所有分支骰子书签和关系增改删`() = runBlocking<Unit> {
        val source = room()
        val id = source.sessionId
        val fingerprint = StoryRoomSnapshotFingerprint(db)
        suspend fun digest() = db.withTransaction { fingerprint.roomRows(id, null) }
        var previous = digest()
        suspend fun changed() {
            val next = digest()
            assertThat(next).isNotEqualTo(previous)
            previous = next
        }
        db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity("dice", id, source.activeHeadMessageId!!, "call", "PLAYER",
            inputJson = "{}", resultJson = "{}", createdAt = 1))
        changed()
        db.openHelper.writableDatabase.execSQL("UPDATE story_dice_rolls SET result_json = '{\"total\":20}' WHERE id='dice'")
        changed()
        db.storyArtifactDao().deleteRoomDiceRolls(id)
        changed()
        val store = StoryRunStore(db, StoryAccessPolicy(db), { 1L })
        val bookmark = store.createChapterBookmark(id, source.activeHeadMessageId!!, "章节")
        changed()
        store.renameChapterBookmark(id, bookmark.id, "章节二")
        changed()
        store.deleteChapterBookmark(id, bookmark.id)
        changed()
        val seat = manager.getCast(id).single().id
        StoryRelationService(db).saveInitialRelations(id, listOf(StoryRelationEdge("PLAYER", seat, "关系")))
        changed()
        val row = db.storyArtifactDao().getArtifacts(id, "RELATION_SNAPSHOT").single()
        db.storyArtifactDao().updateUserArtifactPayload(id, row.id, "{}")
        changed()
        db.storyArtifactDao().deleteArtifact(id, row.id)
        changed()
    }
}
