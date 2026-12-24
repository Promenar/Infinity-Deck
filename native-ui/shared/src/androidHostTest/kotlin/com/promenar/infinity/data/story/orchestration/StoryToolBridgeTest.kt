package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.dice.StoryDiceEngine
import com.promenar.infinity.data.story.state.StoryActorStateCard
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.state.StoryFieldAcl
import com.promenar.infinity.data.story.state.storyPlayerStateCard
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import kotlinx.coroutines.test.runTest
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

    @Test fun `主持可提出绘制并换景建议并验证图像类型和场景名`() {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT, studioTriggerMode = StoryStudioTriggerMode.HOST_SUGGEST)
        val pending = StoryToolBuffer(initial)
        val body = """{"title":"雨夜车站","prompt":"站台灯下积水","purpose":"scene_backdrop","scene_name":"夜间站台"}"""
        fun suggest(args: String) = bridge.execute(ctx, pending, ProtocolToolCall("media", "propose_stage_media", args))
        assertTrue(suggest(body).ok)
        val suggestion = checkNotNull(pending.mediaSuggestion)
        assertEquals(StoryStageMediaPurpose.SCENE_BACKDROP, suggestion.purpose)
        assertEquals("夜间站台", suggestion.sceneName)
        assertEquals(suggestion, StoryMediaSuggestionCodec.decode(StoryMediaSuggestionCodec.encode(suggestion)))
        assertFalse(suggest(body.replace("夜间站台", "")).ok)
        assertFalse(suggest(body.replace("{", "{\"kind\":\"video\",")).ok)
        assertEquals(suggestion, pending.mediaSuggestion)
        assertTrue(suggest("""{"title":"剧照","prompt":"两人等车"}""").ok)
        assertEquals(StoryStageMediaPurpose.ILLUSTRATION, pending.mediaSuggestion?.purpose)
    }

    @Test fun `规则解析执行三模板并拒绝侧信道与链式级联`() {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val pending = StoryToolBuffer(initial.copy(cards = initial.cards + storyPlayerStateCard()))
        fun call(name: String, body: String) = bridge.execute(ctx, pending, ProtocolToolCall(name, name, body))
        assertTrue(call("state_define", """{"target":"shared","title":"环境","fields":[
            {"key":"source","label":"源值","type":"number","value":3},
            {"key":"total","label":"总值","type":"number","value":0},
            {"key":"label","label":"状态","type":"text","value":"未知"}]}""").ok)
        assertTrue(call("state_define", """{"target":"PLAYER","title":"主角","fields":[{"key":"hidden","label":"密值","type":"number","value":7}]}""").ok)
        val linear = """{"id":"sum","name":"求和","kind":"LINEAR_SUM","target":{"target":"shared","key":"total"},"terms":[{"source":{"target":"shared","key":"source"},"weight":2}],"bias":1}"""
        assertTrue(call("rule_upsert", linear).ok)
        val summed = StoryStateRuleEngine.applyRules(pending.board, 1).nextEnvelope
        assertEquals(JsonPrimitive(7), summed.shared.board.fields.single { it.key == "total" }.value)
        assertFalse(call("rule_upsert", linear.replace("\"target\":\"shared\",\"key\":\"source\"", "\"target\":\"PLAYER\",\"key\":\"hidden\"")).ok)
        assertEquals(1, pending.board.rules.size)
        assertTrue(call("rule_remove", """{"rule_id":"sum"}""").ok)
        val threshold = """{"id":"label","name":"分级","kind":"THRESHOLD_LABEL","target":{"target":"shared","key":"label"},"source":{"target":"shared","key":"source"},"bands":[{"max_inclusive":4,"label":"平稳"}],"fallback_label":"警戒"}"""
        assertTrue(call("rule_upsert", threshold).ok)
        assertEquals(JsonPrimitive("平稳"), StoryStateRuleEngine.applyRules(pending.board, 1).nextEnvelope.shared.board.fields.single { it.key == "label" }.value)
        assertFalse(call("rule_upsert", """{"id":"tick","name":"推进","kind":"PER_PUBLIC_TURN_DELTA","target":{"target":"shared","key":"source"},"delta":1}""").ok)
        assertEquals(1, pending.board.rules.size)
        val privateCtx = context(gm, audience = listOf("GM", "PLAYER"))
        assertEquals(StoryToolCode.TOOL_NOT_AVAILABLE, bridge.execute(privateCtx, pending, ProtocolToolCall("rule", "rule_upsert", threshold)).code)
    }

    @Test fun `结算规则拒绝字段引用中的建房专属键`() {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val board = initial.copy(shared = initial.shared.copy(board = StateBoard("环境", listOf(
            StateField("source", "源值", "number", JsonPrimitive(3)),
            StateField("total", "总值", "number", JsonPrimitive(0)),
            StateField("label", "状态", "text", JsonPrimitive("未知")),
        ))))
        for (extra in listOf("\"actor_name\":\"甲\"", "\"participant_index\":0")) {
            val source = """{"target":"shared","key":"source",$extra}"""
            val rules = listOf(
                """{"id":"tick","name":"推进","kind":"PER_PUBLIC_TURN_DELTA","target":$source,"delta":1}""",
                """{"id":"label","name":"分级","kind":"THRESHOLD_LABEL","target":{"target":"shared","key":"label"},"source":$source,"bands":[{"max_inclusive":4,"label":"平稳"}]}""",
                """{"id":"sum","name":"求和","kind":"LINEAR_SUM","target":{"target":"shared","key":"total"},"terms":[{"source":$source}]}""",
            )
            for (rule in rules) {
                val pending = StoryToolBuffer(board)
                val receipt = bridge.execute(ctx, pending, ProtocolToolCall("rule", "rule_upsert", rule))
                assertEquals(rule, StoryToolCode.INVALID_ARGUMENT, receipt.code)
                assertEquals(board, pending.board)
            }
        }
    }

    @Test fun `私聊投影与读写工具均不暴露角色独有秘密`() {
        val pending = StoryToolBuffer(initial.copy(cards = listOf(StoryActorStateCard(a.id, a.id,
            board = StateBoard("甲状态", listOf(StateField("hidden", "暗线", "text", JsonPrimitive("甲独有密文")),
                StateField("bond", "约定", "text", JsonPrimitive("共同约定")))),
            fieldAcl = mapOf("hidden" to StoryFieldAcl(StoryVisibility.SECRET, listOf(a.id, "GM")),
                "bond" to StoryFieldAcl(StoryVisibility.SECRET, listOf(a.id, "PLAYER", "GM")))))))
        fun call(ctx: StoryToolContext, name: String, args: String) = bridge.execute(ctx, pending, ProtocolToolCall(name, name, args))
        val public = context(a, self = true)
        val whisper = context(a, self = true, audience = listOf(a.id, "PLAYER"))
        val read = """{"target":"${a.id}"}"""
        assertTrue(call(public, "state_get", read).body.contains("甲独有密文"))
        val visible = call(whisper, "state_get", read)
        assertTrue(visible.ok)
        assertFalse(visible.body.contains("甲独有密文"))
        assertFalse(visible.body.contains("暗线"))
        assertTrue(visible.body.contains("共同约定"))
        val before = pending.board
        for (args in listOf(
            "state_get" to """{"target":"${a.id}","key":"hidden"}""",
            "state_remove" to """{"target":"${a.id}","key":"hidden"}""",
            "state_update" to """{"target":"${a.id}","operations":[{"key":"hidden","op":"set","value":"偷改"}]}""",
            "state_define" to """{"target":"${a.id}","title":"甲状态","visibility":"ACTOR_SECRET","fields":[{"key":"new_secret","label":"新秘密","type":"text","value":"偷写"}]}""",
        )) {
            assertFalse(call(whisper, args.first, args.second).ok)
            assertEquals(before, pending.board)
        }
    }

    @Test fun `单槽覆盖关闭表情而多槽仅开放当前包有效情绪`() {
        val asset = StoryPortraitAsset("cover.png")
        fun ctx(pack: StoryPortraitManifest) = a.copy(characterSnapshotJson = storySnapshotJson.encodeToString(
            a.snapshot().copy(portraitManifest = StoryPortraitManifest(expressions = mapOf("angry" to asset)),
                roomPortraitOverrideManifest = pack))).let { StoryToolContext(it, listOf(it, gm), null) }
        val single = ctx(StoryPortraitManifest(default = asset))
        assertTrue(single.availableExpressionMoods.isEmpty())
        assertFalse(bridge.tools(single).any { it.function.name == "set_expression" })
        val multi = ctx(StoryPortraitManifest(default = asset, expressions = mapOf("happy" to asset, "neutral" to asset, "invalid" to asset)))
        assertEquals(setOf("happy"), multi.availableExpressionMoods)
        val schema = Json.parseToJsonElement(bridge.tools(multi).single { it.function.name == "set_expression" }.function.parameters).jsonObject
        assertEquals(listOf("neutral", "happy"), schema.getValue("properties").jsonObject.getValue("mood").jsonObject
            .getValue("enum").jsonArray.map { it.jsonPrimitive.content })
        val pending = StoryToolBuffer(initial)
        for (mood in listOf("angry", "invalid")) assertFalse(bridge.execute(multi, pending,
            ProtocolToolCall("expression", "set_expression", """{"mood":"$mood"}""")).ok)
        assertTrue(bridge.execute(multi, pending, ProtocolToolCall("expression", "set_expression", """{"mood":"happy"}""")).ok)
    }

    @Test fun `关系与规则及显式编辑跟随批次原子回滚`() {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val pending = StoryToolBuffer(initial, crossLaneHostSettlement = true)
        fun batch(actions: String) = bridge.execute(ctx, pending,
            ProtocolToolCall("batch", SETTLEMENT_TOOL, """{"actions":[$actions]}"""))
        val relation = """{"tool":"relation_update","arguments":{"upsert":[{"from_id":"PLAYER","to_id":"${a.id}","label":"信赖","attitude":20}]}}"""
        val define = """{"tool":"state_define","arguments":{"target":"shared","title":"环境","fields":[{"key":"time","label":"时间","type":"number","value":0}]}}"""
        val rule = """{"tool":"rule_upsert","arguments":{"id":"tick","name":"推进","kind":"PER_PUBLIC_TURN_DELTA","target":{"target":"shared","key":"time"},"delta":1}}"""
        assertFalse(batch("$relation,$define,$rule,{\"tool\":\"state_remove\",\"arguments\":{\"target\":\"shared\",\"key\":\"missing\"}}").ok)
        assertEquals(initial, pending.board)
        assertTrue(pending.relationUpdates.isEmpty())
        assertTrue(pending.explicitlyEditedFields.isEmpty())
        assertTrue(batch("$relation,$define,$rule").ok)
        assertEquals(1, pending.relationUpdates.size)
        assertEquals("tick", pending.board.rules.single().id)
        assertTrue(StoryStateRuleEngine.skipKey(StoryStateTarget.Shared, "time") in pending.explicitlyEditedFields)
        val copy = pending.settlementSnapshot()
        copy.relationUpdates.clear(); copy.explicitlyEditedFields.clear()
        assertEquals(1, pending.relationUpdates.size)
        assertFalse(pending.explicitlyEditedFields.isEmpty())
        assertTrue(bridge.execute(ctx, pending, ProtocolToolCall("remove", "rule_remove", """{"rule_id":"tick"}""")).ok)
        assertFalse(bridge.execute(ctx, pending, ProtocolToolCall("remove", "rule_remove", """{"rule_id":"tick"}""")).ok)
        assertTrue(pending.board.rules.isEmpty())
    }

    @Test fun `世界结算拒绝私有关系私聊回显与规则管理`() {
        val anchor = MessageEntity("source", "room", "user", "绝密口令千山暮雪", createdAt = 0)
        val world = StoryWorldSettlement(anchor.id, listOf(anchor), anchor)
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT, worldSettlement = world, publicEffectGuard = world)
        val pending = StoryToolBuffer(initial)
        assertFalse(bridge.tools(ctx).any { it.function.name in setOf("rule_upsert", "rule_remove", SETTLEMENT_TOOL) })
        fun relation(label: String, visibility: String, attitude: Int = 0) = bridge.execute(ctx, pending,
            ProtocolToolCall("relation", "relation_update", """{"upsert":[{"from_id":"PLAYER","to_id":"${a.id}","label":"$label","attitude":$attitude,"visibility":"$visibility"}]}"""))
        assertEquals(StoryToolCode.STATE_UNAVAILABLE, relation("信赖", "GM_ONLY").code)
        assertEquals(StoryToolCode.PRIVATE_WORLD_TEXT, relation("绝密口令千山暮雪", "PUBLIC").code)
        assertFalse(relation("信赖", "PUBLIC", 101).ok)
        assertTrue(pending.relationUpdates.isEmpty())
        assertTrue(relation("信赖", "PUBLIC").ok)
        val hidden = ctx.copy(relationEdges = listOf(com.promenar.infinity.data.story.relation.StoryRelationEdge(
            a.id, "PLAYER", "隐秘", visibility = StoryStateFieldVisibility.ACTOR_SECRET)))
        val removal = bridge.execute(hidden, pending, ProtocolToolCall("remove", "relation_update",
            """{"remove":[{"from_id":"${a.id}","to_id":"PLAYER"}]}"""))
        assertEquals(StoryToolCode.STATE_UNAVAILABLE, removal.code)
        val overwrite = bridge.execute(hidden, pending, ProtocolToolCall("upsert", "relation_update",
            """{"upsert":[{"from_id":"${a.id}","to_id":"PLAYER","label":"公开","attitude":0}]}"""))
        assertEquals(StoryToolCode.STATE_UNAVAILABLE, overwrite.code)
    }

    @Test fun `显式修改同时保护物理键显示键与稳定字段标识`() {
        val pending = StoryToolBuffer(initial.copy(cards = initial.cards + storyPlayerStateCard()))
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        assertTrue(bridge.execute(ctx, pending, ProtocolToolCall("define", "state_define",
            """{"target":"PLAYER","title":"主角","fields":[{"key":"hp","label":"生命","type":"number","value":4}]}""")).ok)
        val partition = pending.board.cards.single { it.isPlayerCard() }.toPartition()
        val field = partition.board.fields.single()
        pending.explicitlyEditedFields.clear()
        assertTrue(bridge.execute(ctx, pending, ProtocolToolCall("update", "state_update",
            """{"target":"PLAYER","operations":[{"key":"${partition.stableId(field.key)}","op":"increment","value":1}]}""")).ok)
        for (key in listOf(field.key, partition.displayKey(field.key), partition.stableId(field.key))) {
            assertTrue(StoryStateRuleEngine.skipKey(StoryStateTarget.Card("PLAYER"), key) in pending.explicitlyEditedFields)
        }
    }

    @Test fun `骰子理由按码点校验并规范化落盘`() {
        val pending = StoryToolBuffer(initial)
        fun roll(reason: JsonElement) = bridge.execute(context(a), pending, ProtocolToolCall("dice", "roll_dice",
            buildJsonObject { put("expression", "1d6"); put("reason", reason) }.toString()))
        for (bad in listOf(JsonNull, JsonPrimitive(7), JsonPrimitive("字".repeat(61)), JsonPrimitive("换\n行"),
            JsonPrimitive("分\u2028行"), JsonPrimitive("控制\u0000"))) {
            val receipt = roll(bad)
            assertEquals(StoryToolCode.INVALID_ARGUMENT, receipt.code)
            assertEquals("/reason", receipt.fieldPath)
        }
        assertTrue(pending.dice.isEmpty())
        assertTrue(roll(JsonPrimitive("  " + "🌟".repeat(60) + "  ")).ok)
        assertEquals("🌟".repeat(60), Json.parseToJsonElement(pending.dice.single().inputJson).jsonObject["reason"]!!.jsonPrimitive.content)
        assertTrue(roll(JsonPrimitive("   ")).ok)
        assertFalse("reason" in Json.parseToJsonElement(pending.dice.last().inputJson).jsonObject)
    }

    @Test fun `结算支持库存时钟并完整标记显式字段`() {
        val pending = StoryToolBuffer(initial)
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val defined = bridge.execute(ctx, pending, ProtocolToolCall("define", "state_define",
            """{"target":"shared","title":"环境","fields":[{"key":"bag","label":"库存","type":"inventory"},{"key":"time","label":"时钟","type":"clock"}]}"""))
        assertTrue(defined.body, defined.ok)
        for (key in listOf("bag", "time")) assertTrue(pending.board.shared.board.fields.any { it.key == key })
        val update = bridge.execute(ctx, pending, ProtocolToolCall("update", "state_update",
            """{"target":"shared","operations":[{"key":"time","op":"increment","value":1},{"key":"bag","op":"clear"}]}"""))
        assertTrue(update.body, update.ok)
    }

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

    @Test fun `批量动作清理空白兄弟字段并兼容扁平参数`() {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val pending = StoryToolBuffer(initial)
        fun submit(actions: String) = bridge.execute(ctx, pending, ProtocolToolCall("batch", "submit_host_settlement",
            """{"actions":[$actions]}"""))
        val define = """{"tool":"state_define","arguments":{"target":"SHARED","title":"状态","operations":null,
            "fields":[{"key":"score","label":"分数","type":"number","value":2,"unit":null,"op":null}]}}"""
        val update = """{"tool":"state_update","target":"shared","choices":null,
            "operations":[{"key":"score","op":"add","value":3,"label":null}]}"""
        assertTrue(submit("$define,$update").terminal)
        assertEquals(JsonPrimitive(5), pending.board.shared.board.fields.single().value)
        assertEquals("/actions/0", submit(define.dropLast(1) + """, "target":null}""").fieldPath)
        val invalid = submit(update.replace("\"add\"", "\"set\"").replace("\"value\":3", "\"value\":null"))
        assertEquals(StoryToolCode.INVALID_STATE_VALUE, invalid.code)
        assertEquals("/actions/0/arguments/operations/0/value", invalid.fieldPath)
    }

    @Test fun `状态与在场工具支持唯一角色名和保留目标且执行原有权限`() {
        val host = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val pending = StoryToolBuffer(initial.copy(cards = initial.cards + storyPlayerStateCard()))
        fun call(name: String, arguments: String, ctx: StoryToolContext = host) =
            bridge.execute(ctx, pending, ProtocolToolCall(name, name, arguments))
        fun define(target: String, ctx: StoryToolContext = host) = call("state_define", """{"target":"$target",
            "title":"状态","fields":[{"key":"ready","label":"准备","type":"text","value":"就绪"}]}""", ctx)
        assertTrue(define("player").ok)
        assertTrue(define("  乙  ").ok)
        assertTrue("就绪" in call("state_get", """{"target":"player","key":"ready"}""").body)
        assertTrue(call("state_remove", """{"target":"乙","key":"ready","operations":null}""").ok)
        assertTrue(call("set_actor_presence", """{"participant_id":" 乙 ","presence":"ABSENT","target":null}""").ok)
        assertEquals(b.id, pending.presenceChanges.single().participantId)
        val duplicate = host.copy(cast = host.cast.map { if (it.id == a.id) it.copy(displayName = "乙") else it })
        assertTrue("重名" in define("乙", duplicate).body)
        assertTrue("重名" in call("set_actor_presence", """{"participant_id":"乙","presence":"PRESENT"}""", duplicate).body)
        assertTrue(define(b.id, duplicate).ok)
        assertEquals(StoryToolCode.UNAUTHORIZED_TARGET, define("乙", context(a, self = true)).code)
        assertEquals(StoryToolCode.SHARED_BOARD_HOST_ONLY, define("SHARED", context(a, self = true)).code)
        assertEquals(StoryToolCode.STATE_UNAVAILABLE, define("player", context(a, self = true)).code)
    }

    @Test fun `独立结算工具共享参数清洗和末轮计数`() = runTest {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val pending = StoryToolBuffer(initial)
        val definition = ProtocolToolCall("define", "state_define", """{"target":" 甲 ","title":"状态","choices":null,
            "fields":[{"key":"ready","label":"准备","type":"text","value":"就绪","intent":null}]}""")
        val absence = ProtocolToolCall("absent", "set_actor_presence", """{"participant_id":"乙","presence":"ABSENT","target":null}""")
        val choices = ProtocolToolCall("choices", "propose_player_choices", """{"participant_id":null,
            "choices":[{"label":"进门","intent":"推门进入","key":null},{"label":"离开","intent":"沿来路离开"}]}""")
        val calls = listOf(definition, absence, choices)
        assertTrue(bridge.executeHostRound(ctx, pending, calls, round = 0).last().terminal)
        assertEquals(JsonPrimitive("就绪"), pending.board.cards.first().board.fields.single().value)
        assertEquals(b.id, pending.presenceChanges.single().participantId)
        assertEquals(2, pending.quickChoices.size)

        val fallback = StoryToolBuffer(initial)
        val bad = choices.copy(arguments = """{"choices":["进门"]}""")
        val receipts = bridge.executeHostRound(ctx, fallback, listOf(definition, bad, absence),
            round = 1, allowPartialSettlement = true)
        val accepted = receipts.single { it.terminal }
        assertEquals(StorySettlementCounts(2, 1), accepted.settlementCounts)
        assertEquals(JsonPrimitive(2), Json.parseToJsonElement(accepted.body).jsonObject["accepted_actions"])
        assertEquals(JsonPrimitive(1), Json.parseToJsonElement(accepted.body).jsonObject["dropped_actions"])
        assertEquals(StoryToolCode.INVALID_ARGUMENT, receipts[1].code)
        assertTrue(fallback.quickChoices.isEmpty())
    }

    @Test fun `两条结算路径末轮都拒绝含私聊或不可访问字段的批次`() = runTest {
        val secret = "暗线接头口令藏在旧钟柜里"
        val row = MessageEntity("source", "room", "user", secret, createdAt = 1L)
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT,
            publicEffectGuard = StoryWorldSettlement(row.id, listOf(row), row))
        val board = initial.copy(shared = initial.shared.copy(
            board = initial.shared.board.copy(fields = listOf(StateField("hidden", "暗号", "text", JsonPrimitive("封存")))),
            fieldAcl = mapOf("hidden" to StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER"))),
        ))
        val valid = ProtocolToolCall("ok", "set_actor_presence", """{"participant_id":"甲","presence":"ABSENT"}""")
        val malformed = ProtocolToolCall("bad", "propose_player_choices", """{"choices":["等待"]}""")
        val hidden = ProtocolToolCall("acl", "state_update", """{"target":"shared","operations":[{"key":"hidden","op":null}]}""")
        val echo = malformed.copy(id = "echo", arguments = """{"choices":["$secret"]}""")
        for (bundled in listOf(true, false)) for ((offense, reason) in listOf(
            hidden to StoryToolCode.STATE_UNAVAILABLE, echo to StoryToolCode.PRIVATE_WORLD_TEXT,
        )) {
            val calls = listOf(valid, malformed, offense)
            val batch = if (bundled) listOf(settlementCall(calls)) else calls
            val pending = StoryToolBuffer(board)
            val receipts = bridge.executeHostRound(ctx, pending, batch, round = 1, allowPartialSettlement = true)
            assertEquals(reason, receipts.single { it.outcome == StoryToolOutcome.REJECTED }.code)
            assertFalse(receipts.any { it.ok || it.terminal || secret in it.body })
            assertEquals(reason == StoryToolCode.PRIVATE_WORLD_TEXT, pending.unsafeSettlementOutput)
            assertEquals(board, pending.board)
            assertTrue(pending.presenceChanges.isEmpty())
        }
        val hiddenCard = initial.cards.first().copy(id = "private-card", visibility = StoryVisibility.SECRET,
            visibleTo = listOf("PLAYER"))
        val withHiddenCard = board.copy(cards = board.cards + hiddenCard)
        val target = ProtocolToolCall("card", "state_remove", """{"target":"private-card","key":"flag"}""")
        for (bundled in listOf(true, false)) for (offense in listOf(hidden, target)) {
            val replies = listOf(initial, withHiddenCard).map { envelope ->
                val pending = StoryToolBuffer(envelope)
                val calls = listOf(valid, offense)
                val batch = if (bundled) listOf(settlementCall(calls)) else calls
                val receipts = bridge.executeHostRound(ctx, pending, batch, round = 1, allowPartialSettlement = true)
                assertFalse(receipts.any { it.ok || it.terminal })
                assertTrue(pending.presenceChanges.isEmpty())
                receipts.map { it.body }
            }
            assertEquals(replies.first(), replies.last())
        }
    }

    @Test fun `末轮丢弃无效旁白提示并保留合法状态动作`() = runTest {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val valid = ProtocolToolCall("ok", "set_actor_presence", """{"participant_id":"甲","presence":"ABSENT"}""")
        val pending = StoryToolBuffer(initial)
        val call = settlementCall(listOf(valid), JsonPrimitive(17))
        assertFalse(bridge.executeHostRound(ctx, pending, listOf(call), round = 0).single().ok)
        assertTrue(pending.presenceChanges.isEmpty())
        val receipt = bridge.executeHostRound(ctx, pending, listOf(call), round = 1, allowPartialSettlement = true).single()
        assertEquals(StorySettlementCounts(1, 0), receipt.settlementCounts)
        assertEquals("", pending.narrationCue)
        assertEquals(a.id, pending.presenceChanges.single().participantId)
    }

    @Test fun `旧主持卡的隐藏字段与空卡产生相同的结算结果`() = runTest {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT)
        val card = StoryActorStateCard(gm.id, gm.id, board = StateBoard("主持旧卡", emptyList()))
        val hiddenOnly = card.copy(board = card.board.copy(fields = listOf(
            StateField("hidden", "暗号", "text", JsonPrimitive("封存")),
        )), fieldAcl = mapOf("hidden" to StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER"))))
        val valid = ProtocolToolCall("ok", "set_actor_presence", """{"participant_id":"甲","presence":"ABSENT"}""")
        val read = ProtocolToolCall("read", "state_get", """{"target":"${gm.id}"}""")
        val replies = listOf(card, hiddenOnly).map { gmCard ->
            val pending = StoryToolBuffer(initial.copy(cards = initial.cards + gmCard))
            val receipts = bridge.executeHostRound(ctx, pending, listOf(valid, read), round = 1, allowPartialSettlement = true)
            assertFalse(receipts.any { it.ok || it.terminal })
            assertTrue(pending.presenceChanges.isEmpty())
            receipts.map { it.body }
        }
        assertEquals(replies.first(), replies.last())
    }

    @Test fun `末轮可跳过已授权字段的非法操作和关闭的快捷行动工具`() = runTest {
        val ctx = context(gm).copy(hostStage = StoryHostStage.SETTLEMENT, quickChoicesEnabled = false)
        val valid = ProtocolToolCall("ok", "state_define", """{"target":"shared","title":"天气",
            "fields":[{"key":"rain","label":"降水","type":"number","value":2}]}""")
        val badUpdate = ProtocolToolCall("bad", "state_update", """{"target":"shared",
            "operations":[{"key":"rain","op":"multiply","value":4}]}""")
        val disabled = ProtocolToolCall("disabled", "propose_player_choices", """{"choices":["等待","进门"]}""")
        val pending = StoryToolBuffer(initial)
        val actions = listOf(valid, badUpdate, disabled)
        val receipts = bridge.executeHostRound(ctx, pending, actions, round = 1, allowPartialSettlement = true)
        assertEquals(listOf(StoryToolCode.OK, StoryToolCode.STATE_UNAVAILABLE, StoryToolCode.TOOL_NOT_AVAILABLE),
            receipts.map { it.code })
        assertEquals(StorySettlementCounts(1, 2), receipts.single { it.terminal }.settlementCounts)
        assertEquals(JsonPrimitive(2), pending.board.shared.board.fields.single().value)
    }

    private fun settlementCall(actions: List<ProtocolToolCall>, cue: JsonElement = JsonNull) =
        ProtocolToolCall("batch", "submit_host_settlement", buildJsonObject {
            put("narration_cue", cue)
            putJsonArray("actions") { actions.forEach { call -> add(buildJsonObject {
                put("tool", call.name)
                put("arguments", Json.parseToJsonElement(call.arguments))
            }) } }
        }.toString())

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
        assertEquals(JsonArray(com.promenar.infinity.data.state.StateBoardEngine.SUPPORTED_TYPES.map(::JsonPrimitive)).toString(),
            itemProperties("state_define", "fields").getValue("type").jsonObject.getValue("enum").toString())
        assertEquals(JsonArray(storyStateUpdateOps.map(::JsonPrimitive)).toString(),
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
