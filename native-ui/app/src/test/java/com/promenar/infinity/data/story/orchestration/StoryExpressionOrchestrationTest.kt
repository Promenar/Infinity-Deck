package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.portraitGif
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryExpressionOrchestrationTest : StoryTestRoom() {
    @Test fun `表情差分按席位开放工具并校验参数`() = runBlocking<Unit> {
        val room = room()
        val seat = manager.getCast(room.sessionId).single()
        val bridge = StoryToolBridge()
        val buffer = StoryToolBuffer(StoryStateBoardEnvelope())
        fun call(args: String) = ProtocolToolCall("expression", "set_expression", args)
        val bare = StoryToolContext(seat, listOf(seat), null)
        assertThat(bridge.tools(bare).map { it.function.name }).doesNotContain("set_expression")
        assertThat(bridge.execute(bare, buffer, call("""{"mood":"neutral"}""")).ok).isFalse()

        val image = StoryPortraitAsset("fixture.gif")
        val manifest = StoryPortraitManifest(image, mapOf("happy" to image, "neutral" to image, "sad" to image, "other" to image))
        val configured = seat.copy(characterSnapshotJson = storySnapshotJson.encodeToString(seat.snapshot().copy(portraitManifest = manifest)))
        val context = StoryToolContext(configured, listOf(configured), null)
        val tool = bridge.tools(context).single { it.function.name == "set_expression" }
        val enum = Json.parseToJsonElement(tool.function.parameters).jsonObject.getValue("properties").jsonObject
            .getValue("mood").jsonObject.getValue("enum").jsonArray.map { it.jsonPrimitive.content }
        assertThat(enum).containsExactly("neutral", "happy", "sad").inOrder()
        listOf("""{}""", """{"mood":1}""", """{"mood":"angry"}""", """{"mood":"HAPPY"}""",
            """{"mood":"happy","participant_id":"other"}""").forEach {
            assertThat(bridge.execute(context, buffer, call(it)).ok).isFalse()
        }
        assertThat(buffer.expressionMood).isNull()
        assertThat(bridge.execute(context, buffer, call("""{"mood":"happy"}""")).ok).isTrue()
        assertThat(buffer.expressionMood).isEqualTo("happy")
        assertThat(bridge.execute(context, buffer, call("""{"mood":"neutral"}""")).ok).isTrue()
        assertThat(buffer.expressionMood).isEqualTo("neutral")
        val absent = configured.copy(presence = "ABSENT")
        assertThat(bridge.tools(StoryToolContext(absent, listOf(absent), null))).isEmpty()
    }

    @Test fun `情绪和发言一并提交且非叶重生成从父节点回溯`() = runBlocking<Unit> {
        val image = catalog.importPortraitAsset(portraitGif())
        val room = room(cast = listOf(actor("甲").copy(
            portraitManifest = StoryPortraitManifest(expressions = mapOf("happy" to image, "sad" to image)),
        )))
        val id = room.sessionId
        val seat = manager.getCast(id).single()
        val artifacts = db.storyArtifactDao()
        var mood: String? = "happy"
        var text = "先笑"
        var expectedCommitted = 0
        val gateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null

            override suspend fun stream(request: StoryLlmRequest) = flow {
                val current = mood
                if (current != null && request.messages.last().role != "tool") {
                    assertThat(request.tools.any { it.function.name == "set_expression" }).isTrue()
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("expression", "set_expression", """{"mood":"$current"}""")))
                } else {
                    assertThat(artifacts.getArtifacts(id, EXPRESSION_EVENT_KIND)).hasSize(expectedCommitted)
                    emit(StoryLlmEvent.TextDelta(text))
                }
                emit(StoryLlmEvent.Completed)
            }
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun snapshot() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
        fun StoryRoomSnapshot.lines() = timeline.filterIsInstance<StoryTimelineItem.Visible>().filter { it.participantId == seat.id }

        assertThat(orchestrator.triggerActorTurn(id, seat.id).status).isEqualTo("COMPLETED")
        expectedCommitted++
        val first = snapshot().lines().single()
        mood = "sad"
        text = "后来难过"
        assertThat(orchestrator.triggerActorTurn(id, seat.id).status).isEqualTo("COMPLETED")
        expectedCommitted++
        val target = snapshot().lines().last()
        mood = null
        text = "仍然难过"
        assertThat(orchestrator.triggerActorTurn(id, seat.id).status).isEqualTo("COMPLETED")
        val original = snapshot()
        val originalHead = original.lines().last().messageId
        assertThat(original.actorMoods).containsExactly(seat.id, "sad")
        assertThat(original.lines().map { it.expressionMood }).containsExactly("happy", "sad", "sad").inOrder()

        text = "改说另一句"
        assertThat(orchestrator.rerollMessage(id, target.messageId, StoryReader.Player).status).isEqualTo("COMPLETED")
        val replacement = snapshot()
        assertThat(replacement.actorMoods).containsExactly(seat.id, "happy")
        assertThat(replacement.lines().map { it.expressionMood }).containsExactly("happy", "happy").inOrder()
        assertThat(replacement.lines().last().parentMessageId).isEqualTo(first.messageId)
        orchestrator.switchBranchHead(id, originalHead)
        assertThat(snapshot().actorMoods).containsExactly(seat.id, "sad")
        assertThat(snapshot().lines().last().expressionMood).isEqualTo("sad")
    }
}
