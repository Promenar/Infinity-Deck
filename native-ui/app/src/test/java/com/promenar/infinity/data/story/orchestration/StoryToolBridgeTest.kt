package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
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

    @Test fun `快捷选项兼容旧字符串并按码点裁剪与去重`() {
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
        assertEquals(listOf(StoryQuickChoice("🌟".repeat(24), long), StoryQuickChoice("离开")), pending.quickChoices)
    }

    @Test fun `结构化选项独立校验标题与指令`() {
        val pending = StoryToolBuffer(initial)
        fun call(choices: String) = bridge.execute(context(gm), pending,
            ProtocolToolCall("choices", "propose_player_choices", """{"choices":$choices}"""))
        val intent = "🌟".repeat(121)
        assertTrue(call("""[{"label":"探查","intent":"$intent"},{"label":"撤退","intent":"退回巷口"}]""").ok)
        assertEquals(listOf(StoryQuickChoice("探查", "🌟".repeat(120)), StoryQuickChoice("撤退", "退回巷口")),
            pending.quickChoices)
        assertFalse(call("""[{"label":"探查","intent":"\u2028探门"},"撤退"]""").ok)
        assertFalse(call("""[{"label":"探查","intent":"  "},"撤退"]""").ok)
        assertFalse(call("""[{"label":"探查"},"撤退"]""").ok)
        assertFalse(call("""[{"label":"探查","intent":"探门","extra":0},"撤退"]""").ok)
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

    @Test fun `规划校验允许修正并保留已接受的计划`() {
        val ctx = context(gm).copy(gmRelay = true, remainingReplies = 1, hostStage = StoryHostStage.PLANNING)
        val pending = StoryToolBuffer(initial)
        fun plan(steps: String) = bridge.execute(ctx, pending,
            ProtocolToolCall("plan", "propose_next_speakers", """{"steps":[$steps]}"""))
        fun step(fields: String = "") = """{"participant_id":"${a.id}","audience":"PUBLIC"$fields}"""
        fun error(receipt: StoryToolReceipt, code: String, path: String) {
            assertFalse(receipt.ok)
            val body = Json.parseToJsonElement(receipt.body).jsonObject
            assertEquals(JsonPrimitive(code), body["code"])
            assertEquals(JsonPrimitive(path), body["field_path"])
            assertTrue("NARRATOR" in receipt.body)
            assertFalse("UNTRUSTED_INPUT" in receipt.body)
        }
        error(plan(""), "EMPTY_PLAN", "/steps")
        error(plan("${step()},${step()}"), "STEP_LIMIT_EXCEEDED", "/steps")
        error(plan(step().replace(a.id, "UNTRUSTED_INPUT")), "ACTOR_NOT_PRESENT", "/steps/0/participant_id")
        error(plan(step(""","visible_to":["UNTRUSTED_INPUT"]""")), "INVALID_AUDIENCE", "/steps/0/visible_to")
        error(plan("""{"participant_id":"NARRATOR","audience":"PRIVATE","visible_to":["GM"]}"""),
            "NARRATOR_PRIVATE_FORBIDDEN", "/steps/0/audience")
        for (format in listOf("", ""","visible_to":null""", ""","visible_to":[]""")) {
            assertTrue(plan(step(format)).ok)
            assertEquals(listOf(StorySpeakerStep(a.id)), pending.plan)
        }
        error(plan(""), "EMPTY_PLAN", "/steps")
        assertEquals(listOf(StorySpeakerStep(a.id)), pending.plan)
    }

    @Test fun `规划工具映射非退场席位并且只为合法计划保存跳过理由`() {
        val absent = b.copy(presence = "ABSENT")
        val retired = seat("退场").copy(characterSnapshotJson = """{"retired":true}""")
        val ctx = context(gm).copy(cast = listOf(gm, a, absent, retired), gmRelay = true,
            remainingReplies = 1, hostStage = StoryHostStage.PLANNING)
        val schema = bridge.tools(ctx).single { it.function.name == "propose_next_speakers" }
        val properties = Json.parseToJsonElement(schema.function.parameters).jsonObject.getValue("properties").jsonObject
        val participant = properties.getValue("steps").jsonObject.getValue("items").jsonObject
            .getValue("properties").jsonObject.getValue("participant_id").jsonObject
        assertEquals(JsonArray(listOf("NARRATOR", a.id, b.id).map(::JsonPrimitive)), participant["enum"])
        assertTrue("${a.id} = 甲（在场）" in participant.getValue("description").jsonPrimitive.content)
        assertTrue("${b.id} = 乙（暂离" in participant.getValue("description").jsonPrimitive.content)
        val pending = StoryToolBuffer(initial)
        fun plan(id: String, reason: String) = bridge.execute(ctx, pending, ProtocolToolCall("plan",
            "propose_next_speakers", """{"steps":[{"participant_id":"$id","audience":"PUBLIC"}],"skip_present_reason":"$reason"}"""))
        assertTrue(plan("甲", " ").ok)
        assertEquals(listOf(StorySpeakerStep(a.id)), pending.plan)
        assertNull(pending.planSkipPresentReason)
        for (placeholder in listOf("无。", "待填写", "N/A")) {
            assertTrue(plan("NARRATOR", placeholder).ok)
            assertNull(pending.planSkipPresentReason)
        }
        assertFalse(plan("乙", "暂离").ok)
        assertTrue(plan("NARRATOR", "  甲已昏迷  ").ok)
        assertFalse(plan("NARRATOR", "一".repeat(161)).ok)
        assertEquals(listOf(StorySpeakerStep(NARRATOR_STEP)), pending.plan)
        assertEquals("甲已昏迷", pending.planSkipPresentReason)
        val ambiguous = bridge.execute(ctx.copy(cast = ctx.cast + seat("甲")), pending, ProtocolToolCall("duplicate",
            "propose_next_speakers", """{"steps":[{"participant_id":"甲","audience":"PUBLIC"}]}"""))
        assertEquals(StoryToolCode.ACTOR_NOT_PRESENT, ambiguous.code)
    }

    @Test fun `规划暗骰按规范化输入重放且公共骰定义独立`() {
        var samples = 0
        val diceBridge = StoryToolBridge(StoryDiceEngine { samples++ })
        val ctx = context(gm).copy(hostStage = StoryHostStage.PLANNING)
        val pending = StoryToolBuffer(initial)
        fun roll(id: String, args: String) = diceBridge.execute(ctx, pending, ProtocolToolCall(id, "roll_dice", args))
        val first = roll("first", """{"expression":"1d20+3","dc":10}""")
        val replay = roll("retry", """{"secret":true,"mode":"normal","dc":10,"expression":" 01D20 + 03 "}""")
        assertTrue(first.ok)
        assertEquals(first.body, replay.body)
        assertEquals(1, samples)
        assertEquals("""["GM"]""", pending.dice.single().visibleToJson)
        assertTrue("SECRET_DICE_REQUIRED" in roll("public", """{"expression":"1d20","secret":false}""").body)
        fun schema(ctx: StoryToolContext) = diceBridge.tools(ctx).single { it.function.name == "roll_dice" }
            .function.parameters
        assertTrue("默认 true" in schema(ctx))
        assertTrue("默认 false" in schema(context(gm)))
    }

    @Test fun `普通结算按顺序原子执行且空动作可结束`() {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val pending = StoryToolBuffer(initial)
        val definition = """{"tool":"state_define","arguments":{"target":"shared","title":"状态","fields":[{"key":"score","label":"分数","type":"number","value":2}]}}"""
        val update = """{"tool":"state_update","arguments":{"target":"shared","operations":[{"key":"score","op":"add","value":3}]}}"""
        val absence = """{"tool":"set_actor_presence","arguments":{"participant_id":"${a.id}","presence":"ABSENT"}}"""
        val choices = """{"tool":"propose_player_choices","arguments":{"choices":["进入","离开"]}}"""
        fun submit(actions: String, context: StoryToolContext = ctx) = bridge.execute(context, pending,
            ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[$actions]}"""))
        val rejected = submit("$definition,$absence,$update,$choices", ctx.copy(quickChoicesEnabled = false))
        assertFalse(rejected.ok)
        assertTrue("/actions/3" in rejected.body && "TOOL_NOT_AVAILABLE" in rejected.body)
        assertEquals(initial, pending.board)
        assertTrue(pending.presenceChanges.isEmpty() && pending.quickChoices.isEmpty())
        assertTrue(submit("$definition,$absence,$update,$choices").ok)
        assertEquals(JsonPrimitive(5), pending.board.shared.board.fields.single().value)
        assertFalse(pending.presenceChanges.single().present)
        assertEquals(listOf(StoryQuickChoice("进入"), StoryQuickChoice("离开")), pending.quickChoices)
        assertTrue(submit("").ok)
    }

    @Test fun `批量结算兼容可选空值并精确定位失败动作`() {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val pending = StoryToolBuffer(initial)
        val absence = """{"tool":"set_actor_presence","arguments":{"participant_id":"${a.id}","presence":"ABSENT","note":null}}"""
        fun submit(extra: String) = bridge.execute(ctx, pending,
            ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[$absence,$extra],"narration_cue":null}"""))
        val invalid = submit("""{"tool":"set_actor_presence","arguments":{"participant_id":"${b.id}","presence":"LEAK_MARKER"}}""")
        val receipt = Json.parseToJsonElement(invalid.body).jsonObject
        assertEquals(JsonPrimitive(1), receipt["action_index"])
        assertEquals(JsonPrimitive("/actions/1/arguments/presence"), receipt["field_path"])
        assertTrue("PRESENT" in invalid.body)
        assertFalse("LEAK_MARKER" in invalid.body)
        assertTrue(pending.presenceChanges.isEmpty())
        val badUnit = submit("""{"tool":"state_define","arguments":{"target":"shared","title":"天气",
            "fields":[{"key":"rain","label":"降水","type":"number","value":1,"unit":7}]}}""")
        assertEquals("/actions/1/arguments/fields/0/unit", badUnit.fieldPath)
        assertTrue(pending.presenceChanges.isEmpty())
        assertTrue(submit("""{"tool":"state_define","arguments":{"target":"shared","title":"天气","visibility":null,
            "fields":[{"key":"rain","label":"降水","type":"number","value":1,"unit":null}]}}""").ok)
        assertFalse(pending.presenceChanges.single().present)
        assertNull(pending.board.shared.board.fields.single().unit)
    }

    @Test fun `旁白提示校验类型控制字符长度及私聊原文`() {
        val secret = "藏在北侧木箱下的密信"
        val row = MessageEntity("source", "room", "user", secret, createdAt = 1L)
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT,
            publicEffectGuard = StoryWorldSettlement(row.id, listOf(row), row))
        val schema = bridge.tools(ctx).single { it.function.name == "submit_host_settlement" }.function.parameters
        val properties = Json.parseToJsonElement(schema).jsonObject
        assertEquals(JsonArray(listOf(JsonPrimitive("actions"))), properties["required"])
        assertEquals(JsonPrimitive(240), properties["properties"]!!.jsonObject["narration_cue"]!!.jsonObject["maxLength"])
        val pending = StoryToolBuffer(initial)
        fun submit(cue: JsonElement) = bridge.execute(ctx, pending, ProtocolToolCall("cue", "submit_host_settlement",
            buildJsonObject { put("actions", JsonArray(emptyList())); put("narration_cue", cue) }.toString()))
        assertTrue(submit(JsonNull).ok)
        assertTrue(submit(JsonPrimitive("  " + "🌧".repeat(240) + "  ")).terminal)
        for (cue in listOf(JsonPrimitive(42), JsonPrimitive("【状态卡】"), JsonPrimitive("\n门铃轻响"),
            JsonPrimitive("门铃\u2028轻响"), JsonPrimitive("门铃\u2029轻响"), JsonPrimitive("🌧".repeat(241)))) {
            val result = submit(cue)
            assertEquals(StoryToolCode.INVALID_ARGUMENT, result.code)
            assertEquals("/narration_cue", result.fieldPath)
        }
        assertFalse(pending.unsafeSettlementOutput)
        val result = submit(JsonPrimitive("  $secret  "))
        assertEquals(StoryToolCode.PRIVATE_WORLD_TEXT, result.code)
        assertEquals("/narration_cue", result.fieldPath)
        assertTrue(pending.unsafeSettlementOutput)
        assertFalse(secret in result.body)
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
        assertEquals(listOf(a.id, "PLAYER", "GM"), pending.board.cards.single { it.id == a.id }.fieldAcl.getValue("flag").visibleTo)
        val oneToOne = context(a, self = true, audience = listOf(a.id, "PLAYER"))
        val authorizedGroup = context(a, self = true, audience = listOf(a.id, "PLAYER", "GM"))
        val bond = fields(a.id).replace("flag", "bond")
        assertFalse(call(oneToOne, "state_define", bond).ok)
        assertTrue(call(authorizedGroup, "state_define", bond).ok)
        assertTrue(call(oneToOne, "state_get", """{"target":"${a.id}","key":"bond"}""").ok)
        assertTrue(call(authorizedGroup, "state_update",
            """{"target":"${a.id}","operations":[{"key":"bond","op":"set","value":"已更新"}]}""").body.contains("已更新"))
        assertFalse(call(context(b, audience = listOf(a.id, b.id, "PLAYER")),
            "state_get", """{"target":"${a.id}","key":"bond"}""").ok)
        assertEquals(StoryToolCode.UNAUTHORIZED_TARGET,
            call(context(a, self = true), "state_define", fields(b.id)).code)
        assertEquals(StoryToolCode.SHARED_BOARD_HOST_ONLY,
            call(context(a, self = true), "state_define", fields("shared")).code)
        assertEquals(StoryToolCode.SHARED_BOARD_HOST_ONLY,
            call(context(a, self = true), "state_remove", """{"target":"shared","key":"flag"}""").code)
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
