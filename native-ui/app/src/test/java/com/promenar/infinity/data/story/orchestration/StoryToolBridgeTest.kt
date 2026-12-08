package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.story.dice.StoryDiceEngine
import com.promenar.infinity.data.story.state.StoryActorStateCard
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import kotlinx.serialization.json.*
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

    @Test fun `快捷选项只允许公开主持并按四十个字符裁剪与去重`() {
        val pending = StoryToolBuffer(initial)
        fun call(ctx: StoryToolContext, vararg values: String) = bridge.execute(ctx, pending,
            ProtocolToolCall("choices", "propose_player_choices", buildJsonObject {
                putJsonArray("choices") { values.forEach { add(JsonPrimitive(it)) } }
            }.toString()))
        assertFalse(call(context(a), "进入", "离开").ok)
        assertFalse(call(context(gm, audience = listOf("GM")), "进入", "离开").ok)
        assertFalse(call(context(gm).copy(quickChoicesEnabled = false), "进入", "离开").ok)
        assertFalse(call(context(gm), "进入", "进入").ok)
        assertFalse(call(context(gm), "两\n行", "离开").ok)
        assertFalse(call(context(gm), "一", "二", "三", "四", "五").ok)
        val long = "🌟".repeat(41)
        assertTrue(call(context(gm), long, "  离开  ", long + "重复").ok)
        assertEquals(listOf("🌟".repeat(40), "离开"), pending.quickChoices)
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

    @Test fun `初始缺席的角色首次入场后可在同一回合接力`() {
        val ctx = context(gm).copy(cast = listOf(a.copy(presence = "ABSENT"), b, gm),
            gmRelay = true, remainingReplies = 2)
        val pending = StoryToolBuffer(initial)
        val plan = ProtocolToolCall("plan", "propose_next_speakers",
            """{"steps":[{"participant_id":"${a.id}","audience":"PUBLIC"}]}""")

        assertFalse(bridge.execute(ctx, StoryToolBuffer(initial), plan).ok)
        assertTrue(bridge.execute(ctx, pending, ProtocolToolCall("entry", "set_actor_presence",
            """{"participant_id":"${a.id}","presence":"PRESENT"}""")).ok)
        assertTrue(bridge.execute(ctx, pending, plan).ok)
        assertEquals(listOf(StorySpeakerStep(a.id)), pending.plan)

        val description = bridge.tools(ctx).single { it.function.name == "set_actor_presence" }.function.description
        assertTrue("首次入场" in description)
        assertTrue("同回合" in description && "propose_next_speakers" in description)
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

    @Test fun diceReceiptUsesInclusiveThresholdAndOmitsRuleForRawRolls() {
        val pending = StoryToolBuffer(initial)
        fun call(args: String) = bridge.execute(context(a), pending, ProtocolToolCall("dice", "roll_dice", args))
        fun check(args: String, rule: String, comparison: String, success: Boolean) {
            val receipt = call(args)
            assertTrue(receipt.ok)
            val body = Json.parseToJsonElement(receipt.body).jsonObject
            assertEquals(rule, body.getValue("rule").jsonPrimitive.content)
            assertEquals(comparison, body.getValue("comparison").jsonPrimitive.content)
            assertEquals(success, body.getValue("success").jsonPrimitive.boolean)
        }
        check("""{"expression":"1d20","dc":5}""", "gte_dc", "5 >= 5 -> 成功", true)
        check("""{"expression":"1d100","skill_value":5}""", "lte_skill", "5 <= 5 -> 成功", true)
        check("""{"expression":"1d100","skill_value":4}""", "lte_skill", "5 <= 4 -> 失败", false)
        val raw = Json.parseToJsonElement(call("""{"expression":"1d20"}""").body).jsonObject
        assertTrue(raw.keys.intersect(setOf("success", "rule", "comparison")).isEmpty())
        assertFalse(call("""{"expression":"1d20","dc":5,"skill_value":5}""").ok)
        assertEquals(4, pending.dice.size)
    }

    @Test fun stateToolSchemaAndAddOperationMatch() {
        val ctx = context(gm)
        bridge.tools(ctx).filter { it.function.name.startsWith("state_") }.forEach { tool ->
            assertTrue(ToolSchemaValidator().validateDefinition(tool.function.parameters) is ToolSchemaValidation.Valid)
        }
        val schemas = bridge.tools(ctx).associate { it.function.name to
            Json.parseToJsonElement(it.function.parameters).jsonObject.getValue("properties").jsonObject }
        fun itemProperties(tool: String, parameter: String) =
            schemas.getValue(tool).getValue(parameter).jsonObject.getValue("items").jsonObject
                .getValue("properties").jsonObject
        assertEquals("""["text","number","meter","list"]""",
            itemProperties("state_define", "fields").getValue("type").jsonObject.getValue("enum").toString())
        assertEquals("""["set","add","append","remove"]""",
            itemProperties("state_update", "operations").getValue("op").jsonObject.getValue("enum").toString())
        val pending = StoryToolBuffer(initial)
        fun call(name: String, arguments: String) =
            bridge.execute(ctx, pending, ProtocolToolCall(name, name, arguments))
        assertTrue(call("state_define",
            """{"target":"shared","title":"状态","fields":[{"key":"coins","label":"金币","type":"number","value":5}]}""").ok)
        assertTrue(call("state_update",
            """{"target":"shared","operations":[{"key":"coins","op":"add","value":-2}]}""").ok)
        assertEquals(JsonPrimitive(3), pending.board.shared.board.fields.single().value)
        assertFalse(call("state_update",
            """{"target":"shared","operations":[{"key":"coins","op":"append","value":"线索"}]}""").ok)
        assertEquals(JsonPrimitive(3), pending.board.shared.board.fields.single().value)
    }

    @Test fun `房内工具保存规范值且私有类型诊断遵循当前舞台权限`() {
        val pending = StoryToolBuffer(initial)
        fun call(ctx: StoryToolContext, name: String, args: String) =
            bridge.execute(ctx, pending, ProtocolToolCall(name, name, args))

        assertTrue(call(context(gm), "state_define", """{"target":"shared","title":"状态","fields":[
            {"key":"hp","label":"生命","type":"number","value":"40"},
            {"key":"clock","label":"时钟","type":"meter","value":{"current":"100","max":"100"}},
            {"key":"bag","label":"物品","type":"list","value":{"item":["旧手机","泡面×2"]},"unit":""},
            {"key":"empty","label":"空袋","type":"list","value":""}]}""").ok)
        assertEquals("""[40,{"current":100,"max":100},["旧手机","泡面×2"],[]]""",
            JsonArray(pending.board.shared.board.fields.map { it.value }).toString())
        assertNull(pending.board.shared.board.fields[2].unit)
        assertTrue(call(context(gm), "state_update", """{"target":"shared","operations":[
            {"key":"hp","op":"set","value":"41.0000000000000000001"},
            {"key":"clock","op":"set","value":{"current":"90","max":"100"}},
            {"key":"clock","op":"add","value":"-2"},
            {"key":"bag","op":"append","value":{"item":["绳子"]}}]}""").ok)
        assertEquals("""[41.0000000000000000001,{"current":88,"max":100},["旧手机","泡面×2","绳子"],[]]""",
            JsonArray(pending.board.shared.board.fields.map { it.value }).toString())

        val before = pending.board
        val invalid = """{"target":"shared","operations":[{"key":"clock","op":"set","value":"0/100"}]}"""
        val allowed = call(context(gm), "state_update", invalid)
        assertFalse(allowed.ok)
        assertTrue(allowed.body.contains("/operations/0/value"))
        val denied = call(context(a), "state_update", invalid)
        assertFalse(denied.body.contains("INVALID_STATE_VALUE"))
        val duplicate = call(context(gm), "state_update",
            """{"target":"shared","operations":[{"key":"clock","op":"set","value":{"current":0,"max":20,"max":100}}]}""")
        assertTrue(duplicate.body.contains("INVALID_ARGUMENT"))
        assertEquals(before, pending.board)
    }

    @Test fun stateTargetsAcceptVisibleCardIdsWithoutExposingHiddenAliases() {
        val aliased = initial.copy(cards = listOf(
            initial.cards[0].copy(id = "public-card"),
            initial.cards[1].copy(id = "private-card", visibility = StoryVisibility.SECRET, visibleTo = listOf("GM")),
        ))
        val pending = StoryToolBuffer(aliased)
        fun get(ctx: StoryToolContext, target: String) = bridge.execute(ctx, pending,
            ProtocolToolCall(target, "state_get", """{"target":"$target"}"""))
        assertTrue(get(context(a), "public-card").ok)
        assertTrue(get(context(a), a.id).ok)
        assertEquals(get(context(a), "missing"), get(context(a), "private-card"))
        assertTrue(get(context(gm, audience = listOf("GM")), "private-card").ok)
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
