package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test

class StoryManualStateFieldsTest {
    @Test fun `删除清理孤立收窄规则并保留能匹配历史源字段的规则`() {
        val player = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
        val field = StateField("bag", "背包", "text", JsonPrimitive("历史值"))
        val acl = StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER", "GM"))
        val historical = StoryStateBoardEnvelope(shared = StoryBoardPartition(StateBoard("公共", listOf(field))))
        val rule = StoryFieldNarrowingRecord(StoryStateTarget.Shared, "bag", "bag", player, acl)
        val orphan = rule.copy(sourceTarget = StoryStateTarget.Card("missing"))
        val playerCard = storyPlayerStateCard(StateBoard("主角", listOf(field), listOf("bag"), mapOf("bag" to 1L)))
            .copy(fieldAcl = mapOf("bag" to acl), fieldIds = mapOf("bag" to "bag"), fieldKeys = mapOf("bag" to "bag"))
        val board = StoryStateBoardEnvelope(cards = listOf(playerCard), fieldNarrowing = listOf(rule, orphan))
        val removed = StoryManualStateFields.remove(board, player, "bag", sequenceOf(historical))

        assertThat(removed.cards.single()).isEqualTo(storyPlayerStateCard(StateBoard("主角", emptyList())))
        assertThat(removed.fieldNarrowing).containsExactly(rule)
    }

    @Test fun `同卡编辑可见域也拒绝同名同可见域`() {
        val target = StoryStateTarget.Card("actor")
        val empty = StoryStateBoardEnvelope(cards = listOf(StoryActorStateCard("actor", "actor",
            board = StateBoard("角色", emptyList()))))
        val field = StateField("bag", "背包", "text")
        val private = StoryManualStateFields.add(empty, target, field, StoryStateFieldVisibility.ACTOR_SECRET, 1)
        val board = StoryManualStateFields.add(private, target, field, StoryStateFieldVisibility.PUBLIC, 2)
        val partition = board.cards.single().toPartition()
        val public = partition.board.fields.single { partition.acl(it.key) == PublicStoryField }
        val failure = runCatching {
            StoryManualStateFields.update(board, target, partition.stableId(public.key), "新背包", JsonPrimitive("值"),
                unit = null, visibility = StoryStateFieldVisibility.ACTOR_SECRET, now = 3)
        }.exceptionOrNull()
        assertThat(failure).isInstanceOf(StoryStateFieldConflict::class.java)
    }
}
