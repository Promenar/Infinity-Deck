package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.story.dice.StoryDiceEngine
import com.promenar.infinity.data.story.state.StoryActorStateCard
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import org.junit.Assert.*
import org.junit.Test

class StoryToolBridgeTest {
    private val gm = seat("主持", kind = "GM")
    private val a = seat("甲")
    private val b = seat("乙")
    private val bridge = StoryToolBridge(StoryDiceEngine { 4 })
    private val initial = StoryStateBoardEnvelope(cards = listOf(a, b).map {
        StoryActorStateCard(it.id, it.id, board = StateBoard(it.displayName, emptyList()))
    })

    private fun context(actor: com.promenar.infinity.data.story.storage.SessionParticipantEntity,
        gmPresent: Boolean = true, self: Boolean = false, audience: List<String>? = null) =
        StoryToolContext(actor, if (gmPresent) listOf(a, b, gm) else listOf(a, b), audience, self)

    @Test fun publicPresentGmCanChangeOnlyActiveCharacterSeats() {
        val pending = StoryToolBuffer(initial)
        fun change(ctx: StoryToolContext, args: String) =
            bridge.execute(ctx, pending, ProtocolToolCall("presence", "set_actor_presence", args))
        val valid = """{"participant_id":"${a.id}","presence":"ABSENT","note":"赴港"}"""
        assertFalse(change(context(a), valid).ok)
        assertFalse(change(context(gm, gmPresent = false), valid).ok)
        assertFalse(change(context(gm, audience = listOf("GM")), valid).ok)
        assertFalse(change(context(gm), valid.replace(a.id, gm.id)).ok)
        assertFalse(change(context(gm), valid.replace(a.id, "missing")).ok)
        assertFalse(change(context(gm), valid.replace("ABSENT", "UNKNOWN")).ok)
        assertFalse(change(context(gm), valid.replace("赴港", "去".repeat(161))).ok)
        assertFalse(change(context(gm), """{"participant_id":"${a.id}","presence":"ABSENT","secret":true}""").ok)
        assertTrue(change(context(gm), valid).ok)
        assertEquals("赴港", pending.presenceChanges.single().note)
        assertTrue(change(context(gm), valid.replace("ABSENT", "PRESENT")).ok)
        assertEquals("", pending.presenceChanges.single().note)
        assertTrue(pending.presenceChanges.single().present)
    }

    @Test fun nextSpeakerPlanUsesPresenceChangesFromTheSameTurn() {
        val ctx = context(gm).copy(gmRelay = true, remainingReplies = 2)
        fun change(buffer: StoryToolBuffer, value: String) = bridge.execute(ctx, buffer, ProtocolToolCall(
            "presence", "set_actor_presence", """{"participant_id":"${a.id}","presence":"$value"}""",
        ))
        fun plan(buffer: StoryToolBuffer) = bridge.execute(ctx, buffer, ProtocolToolCall(
            "plan", "propose_next_speakers", """{"steps":[{"participant_id":"${a.id}","audience":"PUBLIC"}]}""",
        ))
        val absent = StoryToolBuffer(initial)
        assertTrue(change(absent, "ABSENT").ok)
        assertFalse(plan(absent).ok)
        val returned = StoryToolBuffer(initial)
        assertTrue(change(returned, "ABSENT").ok)
        assertTrue(change(returned, "PRESENT").ok)
        assertTrue(plan(returned).ok)
        assertEquals(listOf(StorySpeakerStep(a.id)), returned.plan)
    }

    @Test fun secretDiceRequiresGmOnlyStageAndCannotBeAuthorizedByArguments() {
        val pending = StoryToolBuffer(initial)
        val args = """{"expression":"1d20","dc":5}"""
        assertTrue(bridge.execute(context(a), pending, ProtocolToolCall("one", "roll_dice", args)).ok)
        val secret = """{"expression":"1d20","secret":true}"""
        assertFalse(bridge.execute(context(gm), pending, ProtocolToolCall("two", "roll_dice", secret)).ok)
        assertFalse(bridge.execute(context(gm, audience = listOf("GM", "PLAYER")), pending,
            ProtocolToolCall("three", "roll_dice", secret)).ok)
        assertFalse(bridge.execute(context(a, audience = listOf(a.id)), pending, ProtocolToolCall(
            "four", "roll_dice", """{"expression":"1d20","secret":true,"actor_kind":"GM"}""")).ok)
        assertTrue(bridge.execute(context(gm, audience = listOf("GM")), pending,
            ProtocolToolCall("five", "roll_dice", secret)).ok)
        assertEquals(listOf(null, """["GM"]"""), pending.dice.map { it.visibleToJson })
    }

    @Test fun stateToolsEnforceQ5AndReprojectReceipts() {
        val pending = StoryToolBuffer(initial)
        var number = 0
        fun call(ctx: StoryToolContext, name: String, args: String) =
            bridge.execute(ctx, pending, ProtocolToolCall((number++).toString(), name, args))
        fun fields(target: String, value: String = "公开") =
            """{"target":"$target","title":"状态","fields":[{"key":"flag","label":"标记","type":"text","value":"$value"}]}"""
        assertTrue(call(context(gm), "state_define", fields("shared")).ok)
        assertTrue(call(context(a), "state_get", """{"target":"shared"}""").body.contains("公开"))
        assertFalse(call(context(a), "state_define", fields(a.id)).ok)
        assertTrue(call(context(a, self = true), "state_define", fields(a.id)).ok)
        assertFalse(call(context(a, self = true), "state_define", fields(b.id)).ok)
        assertFalse(call(context(a, self = true), "state_remove", """{"target":"shared","key":"flag"}""").ok)
        assertTrue(call(context(a, gmPresent = false), "state_update",
            """{"target":"shared","operations":[{"key":"flag","op":"set","value":"改变"}]}""").ok)
        assertTrue(call(context(a, gmPresent = false), "state_remove", """{"target":"shared","key":"flag"}""").ok)
        assertTrue(call(context(a, gmPresent = false), "state_define", fields(a.id)).ok)
        assertTrue(call(context(gm, audience = listOf("GM")), "state_define", fields("shared", "密标")).ok)
        assertFalse(call(context(gm), "state_get", """{"target":"shared"}""").body.contains("密标"))
        assertFalse(call(context(gm, audience = listOf("GM", "PLAYER")),
            "state_get", """{"target":"shared"}""").body.contains("密标"))
        assertTrue(call(context(gm, audience = listOf("GM")), "state_get", """{"target":"shared"}""").body.contains("密标"))
    }
}
