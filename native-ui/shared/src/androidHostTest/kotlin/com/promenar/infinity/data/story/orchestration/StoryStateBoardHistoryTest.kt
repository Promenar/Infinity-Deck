package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.state.StoryBoardPartition
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.state.StoryStateCommitMeta
import com.promenar.infinity.data.story.state.StoryStateCommitType
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryStateBoardHistoryTest : StoryTestRoom() {
    @Test fun `排序按稳定标识回放且保留未列出的分轨字段相对顺序`() = runBlocking<Unit> {
        val room = room()
        val root = checkNotNull(room.activeHeadMessageId)
        val id = room.sessionId
        val anchor = message(id, "", root, author = "NARRATOR")
        val stableIds = mapOf("physical_a" to "stable-a", "physical_b" to "stable-b")
        fun partition(vararg keys: String) = StoryBoardPartition(
            StateBoard("公共", keys.map { StateField(it, it, "text") }), fieldIds = stableIds,
        )
        val initial = StoryStateBoardEnvelope(shared = partition("extra_b", "physical_a", "extra_a", "physical_b"))
        val reorder = initial.copy(
            shared = partition("physical_b", "physical_a"),
            commitMeta = StoryStateCommitMeta(StoryStateCommitType.MANUAL_MIGRATION, emptyList(),
                partitionOrders = mapOf("shared" to listOf("missing", "stable-b", "stable-a"))),
        )
        val versions = listOf(
            StoryStateBoardVersionEntity("initial", id, root, "INITIAL", Json.encodeToString(initial), 1L),
            StoryStateBoardVersionEntity("reorder", id, anchor.id, "MANUAL", Json.encodeToString(reorder), 2L),
        )
        val scope = StoryAccessPolicy(db).openScope(id, StoryReader.Player, StoryReader.Player)
        val fields = StoryStateBoardHistory.restore(scope, versions).shared.board.fields
        assertThat(fields.map { it.key }).containsExactly("physical_b", "physical_a", "extra_b", "extra_a").inOrder()
    }
}
