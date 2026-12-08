package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.remote.protocol.ProtocolToolFunction
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateOperation
import com.promenar.infinity.data.state.StateInputException
import com.promenar.infinity.data.state.StateValueNormalizer
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.dice.StoryDiceEngine
import com.promenar.infinity.data.story.dice.StoryDiceMode
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.lore.StoryJson
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.serialization.json.*

internal enum class StoryHostStage { PLANNING, SETTLEMENT }

internal data class StoryToolContext(
    val actor: SessionParticipantEntity,
    val cast: List<SessionParticipantEntity>,
    val audience: List<String>?,
    val allowSelfStateWrite: Boolean = false,
    val allowBackstageActions: Boolean = false,
    val gmRelay: Boolean = false,
    val remainingReplies: Int = 0,
    val quickChoicesEnabled: Boolean = true,
    val worldSettlement: StoryWorldSettlement? = null,
    val hostStage: StoryHostStage? = null,
    val backstagePlanning: Boolean = false,
) {
    val availableExpressionMoods: Set<String> = if (actor.kind == "GM") emptySet()
        else actor.effectivePortraitManifest().configuredExpressionMoods()
    val speaker = actor.reader()
    val present = cast.any { it.id == actor.id && it.kind == actor.kind && it.isAvailable() }
    val hasGm = presentGm(cast) != null
    val isGm = actor.kind == "GM" && present && hasGm
    val phase = if (audience == null) StoryStatePhase.PUBLIC else StoryStatePhase.PRIVATE
    val access = StoryAccessPolicy.AudiencePolicy(cast.map { it.id }.toSet())
    val stateAccess = StoryStateAccess(
        if (isGm) StoryStateViewer.GM else StoryStateViewer.CHARACTER(actor.id),
        present, hasGm, allowSelfStateWrite, phase,
    )
    val canManagePresence: Boolean = isGm && audience == null
    val canPropose = gmRelay && isGm && audience == null

    fun permits(acl: StoryFieldAcl): Boolean {
        if (acl.visibility == StoryVisibility.PUBLIC && acl.visibleTo == null) return true
        return try {
            access.isAllowedForStage(access.encode(acl.visibleTo ?: listOf("GM")), speaker, audience)
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}

internal data class StoryPendingDice(
    val callKey: String,
    val inputJson: String,
    val resultJson: String,
    val visibleToJson: String?,
)

internal data class StoryPendingPresenceChange(
    val participantId: String,
    val displayName: String,
    val present: Boolean,
    val note: String,
)

internal class StoryToolBuffer(val initialBoard: StoryStateBoardEnvelope) {
    var board = initialBoard
    val dice = mutableListOf<StoryPendingDice>()
    var plan: List<StorySpeakerStep> = emptyList()
    var planRejected = false
    var unsafeSettlementOutput = false
    var expressionMood: String? = null
    var quickChoices: List<String> = emptyList()
    val presenceChanges: MutableList<StoryPendingPresenceChange> = mutableListOf()

    fun effectiveCast(cast: List<SessionParticipantEntity>): List<SessionParticipantEntity> {
        val changes = presenceChanges.associateBy { it.participantId }
        return cast.map { seat ->
            changes[seat.id]?.let { change ->
                seat.copy(
                    presence = if (change.present) "PRESENT" else "ABSENT",
                    characterSnapshotJson = storySnapshotJson.encodeToString(seat.snapshot().copy(absenceNote = change.note)),
                )
            } ?: seat
        }
    }
}

internal data class StoryToolReceipt(val ok: Boolean, val body: String)

class StoryToolBridge(
    private val dice: StoryDiceEngine = StoryDiceEngine(),
    private val scheduler: StorySpeakerScheduler = StorySpeakerScheduler(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    internal fun tools(context: StoryToolContext): List<ProtocolTool> =
        if (!context.present) emptyList() else (commonTools + listOfNotNull(
            choicesTool.takeIf { context.isGm && context.audience == null && context.quickChoicesEnabled &&
                context.hostStage != StoryHostStage.PLANNING },
            planTool.takeIf { context.canPropose },
            presenceTool.takeIf { context.canManagePresence },
            readPresenceTool.takeIf { context.isGm && context.audience != null },
            context.availableExpressionMoods.takeIf { it.isNotEmpty() }?.let(::expressionTool),
        )).filter { tool ->
            val name = tool.function.name
            when {
                context.worldSettlement != null -> name in worldSettlementTools
                context.hostStage == StoryHostStage.PLANNING -> name in planningTools
                context.hostStage == StoryHostStage.SETTLEMENT -> name in settlementTools
                !context.isGm && context.hasGm && !context.allowSelfStateWrite -> name !in stateWriteTools
                else -> true
            }
        }

    internal fun execute(
        context: StoryToolContext, buffer: StoryToolBuffer, call: ProtocolToolCall, callKey: String = call.id,
    ): StoryToolReceipt {
        if (tools(context).none { it.function.name == call.name }) return rejected("当前步骤未开放此工具")
        return try {
            require(call.arguments.length <= STORY_MAX_TOOL_ARGUMENTS)
            val args = if (call.name.startsWith("state_")) {
                try {
                    StoryJson.decode(call.arguments) as? JsonObject ?: return rejectedStateArguments()
                } catch (_: IllegalArgumentException) {
                    return rejectedStateArguments()
                }
            } else Json.parseToJsonElement(call.arguments).jsonObject
            if (context.worldSettlement != null && args.containsPrivateText(context.worldSettlement)) {
                buffer.unsafeSettlementOutput = true
                return rejected("世界结算工具参数须为可公开的外在效果")
            }
            when (call.name) {
                "propose_player_choices" -> choices(buffer, args)
                "roll_dice" -> roll(context, buffer, callKey, args)
                "propose_next_speakers" -> plan(context, buffer, args)
                "set_actor_presence" -> presence(context, buffer, args)
                "get_actor_presence" -> readPresence(context, args)
                "set_expression" -> expression(context, buffer, args)
                else -> state(context, buffer, call.name, args)
            }
        } catch (invalid: StateInputException) {
            invalidState(invalid)
        } catch (_: IllegalArgumentException) {
            if (call.name == "propose_next_speakers") {
                buffer.planRejected = true
                buffer.plan = emptyList()
                rejected("接力计划被拒绝，自动接力结束")
            } else rejected("参数无效或当前阶段无权执行")
        }
    }

    private fun choices(buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.allowOnly("choices")
        val choices = (args.required("choices") as? JsonArray ?: invalid()).map { value ->
            val text = value.stringValue().trim()
            require(text.isNotEmpty() && text.none { it.isISOControl() || it == '\u2028' || it == '\u2029' })
            val end = text.offsetByCodePoints(0, minOf(40, text.codePointCount(0, text.length)))
            text.substring(0, end).trimEnd()
        }.distinct()
        require(choices.size in 2..4)
        buffer.quickChoices = choices
        return success(buildJsonObject { put("count", choices.size) })
    }

    private fun expression(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.allowOnly("mood")
        val mood = args.requiredString("mood")
        require(mood == StoryMood.NEUTRAL.key || mood in ctx.availableExpressionMoods)
        buffer.expressionMood = mood
        return success(buildJsonObject { put("mood", mood) })
    }

    private fun roll(ctx: StoryToolContext, buffer: StoryToolBuffer, key: String, args: JsonObject): StoryToolReceipt {
        args.allowOnly("expression", "mode", "dc", "skill_value", "secret")
        val expression = args.requiredString("expression")
        val mode = StoryDiceMode.valueOf(args.string("mode")?.uppercase() ?: "NORMAL")
        val secret = args["secret"]?.let { it.jsonPrimitive.takeUnless(JsonPrimitive::isString)?.booleanOrNull ?: invalid() } ?: (ctx.hostStage == StoryHostStage.PLANNING)
        require(!secret || (ctx.isGm && (ctx.audience == listOf("GM") || ctx.hostStage == StoryHostStage.PLANNING)))
        require(ctx.hostStage != StoryHostStage.PLANNING || secret)
        val roll = dice.roll(expression, mode, args.integer("dc"), args.integer("skill_value"), secret, ctx.hasGm)
        val result = buildJsonObject {
            put("expression", roll.expression)
            put("mode", roll.mode.name.lowercase())
            put("total", roll.selected.total)
            put("selected_index", roll.selectedIndex)
            roll.dc?.let { put("dc", it) }
            roll.skillValue?.let { put("skill_value", it) }
            roll.success?.let { put("success", it) }
            roll.rule?.let { put("rule", it) }
            roll.comparison?.let { put("comparison", it) }
            roll.critical?.let { put("critical", it.name) }
            put("attempts", buildJsonArray {
                roll.attempts.forEach { attempt -> add(buildJsonObject {
                    put("total", attempt.total)
                    put("terms", buildJsonArray {
                        attempt.terms.forEach { term -> add(buildJsonObject {
                            put("subtotal", term.subtotal)
                            term.sides?.let { put("sides", it) }
                            put("dice", buildJsonArray {
                                term.dice.forEach { die -> add(buildJsonObject { put("value", die.value); put("kept", die.kept) }) }
                            })
                        }) }
                    })
                }) }
            })
        }
        buffer.dice += StoryPendingDice(key, args.toString(), result.toString(), ctx.access.encode(roll.audience ?: ctx.audience))
        return success(result)
    }

    private fun plan(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.allowOnly("steps")
        require(!buffer.planRejected)
        val steps = args.required("steps").jsonArray.map { element ->
            val step = element.jsonObject
            step.allowOnly("participant_id", "audience", "visible_to")
            val audience = when (step.requiredString("audience")) {
                "PUBLIC" -> null.also { require(step["visible_to"]?.let { it is JsonArray && it.isEmpty() } != false) }
                "PRIVATE", "WHISPER" -> step.required("visible_to").jsonArray.map { it.stringValue() }
                else -> invalid()
            }
            StorySpeakerStep(step.requiredString("participant_id"), audience)
        }
        buffer.plan = scheduler.validateGmPlan(steps, buffer.effectiveCast(ctx.cast), ctx.allowBackstageActions, ctx.remainingReplies)
        return success(buildJsonObject { put("accepted_steps", buffer.plan.size) })
    }

    private fun readPresence(ctx: StoryToolContext, args: JsonObject): StoryToolReceipt {
        args.allowOnly("name")
        val name = args.requiredString("name")
        val seat = requireNotNull(ctx.cast.singleOrNull {
            it.displayName == name && it.kind == "CHARACTER" && !it.snapshot().retired
        })
        return success(buildJsonObject { put("present", seat.isAvailable()) })
    }

    private fun presence(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.allowOnly("participant_id", "presence", "note")
        val id = args.requiredString("participant_id")
        val target = requireNotNull(ctx.cast.find { it.id == id && it.kind == "CHARACTER" && !it.snapshot().retired })
        val presence = args.requiredString("presence")
        require(presence in setOf("PRESENT", "ABSENT"))
        val providedNote = args.string("note").orEmpty()
        require(providedNote.length <= 160)
        val present = presence == "PRESENT"
        val note = if (present || ctx.backstagePlanning) "" else providedNote.trim()
        buffer.presenceChanges.removeAll { it.participantId == id }
        buffer.presenceChanges += StoryPendingPresenceChange(id, target.displayName, present, note)
        return success(buildJsonObject {
            put("participant_id", id)
            put("name", target.displayName)
            put("presence", presence)
            put("note", note)
        })
    }

    private fun state(ctx: StoryToolContext, buffer: StoryToolBuffer, name: String, args: JsonObject): StoryToolReceipt {
        when (name) {
            "state_get" -> args.allowOnly("target", "key", "field_id")
            "state_define" -> args.allowOnly("target", "title", "fields")
            "state_update" -> args.allowOnly("target", "operations")
            "state_remove" -> args.allowOnly("target", "key")
        }
        val board = buffer.board
        val target = args.requiredString("target").let { id ->
            if (id == "shared") StoryStateTarget.Shared else {
                val owner = ctx.cast.firstOrNull { it.id == id }?.id
                    ?: board.cards.singleOrNull { it.id == id && ctx.permits(StoryFieldAcl(it.visibility, it.visibleTo)) }?.ownerId
                    ?: invalid()
                require(ctx.cast.any { it.id == owner })
                StoryStateTarget.Card(owner)
            }
        }
        val access = ctx.stateAccess
        val result = when (name) {
            "state_get" -> StoryStateBoardExecutor.get(
                filterBoardForStage(board, ctx::permits), access, target, args.string("key"), fieldId = args.string("field_id"),
            )
            "state_define" -> StoryStateBoardExecutor.define(
                board, access, target, args.requiredString("title"),
                Json.decodeFromJsonElement<List<StateField>>(args.required("fields")).mapIndexed { index, field ->
                    try {
                        StateValueNormalizer.definition(field)
                    } catch (invalid: StateInputException) {
                        throw invalid.at("/fields/$index/value")
                    }
                },
                clock(), visibleTo = ctx.audience,
            )
            "state_update" -> updateState(ctx, board, target,
                Json.decodeFromJsonElement<List<StateOperation>>(args.required("operations")))
            else -> StoryStateBoardExecutor.remove(board, access, target, args.requiredString("key"), visibleTo = ctx.audience)
        }
        val projected = when (result) {
            is StoryStateResult.Rejected -> return rejected("状态字段不可用或当前阶段无权执行")
            is StoryStateResult.Read -> result.partition
            is StoryStateResult.Changed -> {
                buffer.board = result.envelope
                // 复用读取执行器中的状态板投影，只返回同一阶段可读取的字段。
                (StoryStateBoardExecutor.get(filterBoardForStage(buffer.board, ctx::permits), access, target)
                    as? StoryStateResult.Read)?.partition
            }
        }
        return success(buildJsonObject {
            projected?.let { partition ->
                put("title", partition.title)
                put("fields", buildJsonArray {
                    partition.fields.forEach { field -> add(buildJsonObject {
                        put("id", field.id)
                        put("key", field.key)
                        put("label", field.label)
                        put("type", field.type)
                        put("value", field.value)
                        field.unit?.let { put("unit", it) }
                    }) }
                })
            }
        })
    }

    private fun updateState(
        ctx: StoryToolContext, board: StoryStateBoardEnvelope, target: StoryStateTarget, operations: List<StateOperation>,
    ): StoryStateResult {
        val visibility = if (ctx.audience == null) StoryVisibility.PUBLIC else StoryVisibility.SECRET
        val visible = StoryStateBoardExecutor.get(filterBoardForStage(board, ctx::permits),
            ctx.stateAccess, target, visibility = visibility, visibleTo = ctx.audience) as? StoryStateResult.Read
        var issue: StateInputException? = null
        val normalized = operations.mapIndexed { index, raw ->
            val op = if (raw.op == "add") raw.copy(op = "increment") else raw
            val field = visible?.partition?.fields?.singleOrNull { it.key == op.key || it.id == op.key }
            try {
                field?.let { StateValueNormalizer.operation(it.type, op) } ?: op
            } catch (invalid: StateInputException) {
                if (issue == null) issue = invalid.at("/operations/$index/value")
                op
            }
        }
        val result = StoryStateBoardExecutor.update(board, ctx.stateAccess, target, normalized, clock(), visibleTo = ctx.audience)
        // 只在执行器确认字段和写入权限后披露可见字段的值校验结果。
        if (result == StoryStateResult.Rejected(StoryStateError.INVALID_STATE)) issue?.let { throw it }
        return result
    }

    private fun rejectedStateArguments() = StoryToolReceipt(false, buildJsonObject {
        put("ok", false)
        put("reason", "状态工具参数须为合法 JSON 对象，字段名须唯一")
        put("code", "INVALID_ARGUMENT")
        put("retry", "after_input_fix")
        putJsonArray("issues") {
            add(buildJsonObject {
                put("code", "INVALID_ARGUMENT")
                put("path", "")
                put("reason", "请提交字段唯一的 JSON 对象")
                put("received_type", "raw_json")
                putJsonObject("example") { put("target", "shared") }
            })
        }
    }.toString())

    private fun invalidState(issue: StateInputException) = StoryToolReceipt(false, buildJsonObject {
        put("ok", false)
        put("reason", issue.reason)
        put("code", "INVALID_STATE_VALUE")
        put("retry", "after_input_fix")
        put("issues", JsonArray(listOf(issue.toIssue())))
    }.toString())

    private val commonTools = listOf(
        tool("roll_dice", "执行骰式检定。dc 和 skill_value 互斥。暗骰只在 GM 独立判定时可用。",
            """{
                "expression":{"type":"string","description":"骰式，可含加减，如 1d20+3 或 1d100。"},
                "mode":{"type":"string","enum":["normal","advantage","disadvantage"],"description":"通常、优势或劣势，默认通常。"},
                "dc":{"type":"integer","description":"D20 风格难度值。total >= dc 时成功，与 skill_value 互斥。"},
                "skill_value":{"type":"integer","description":"CoC／1d100 风格技能值。total <= skill_value 时成功，与 dc 互斥。"},
                "secret":{"type":"boolean","description":"为 true 时仅 GM 可见，默认 false。"}
            }""", "expression"),
        tool("state_get", "读取当前阶段允许访问的状态字段。target 为 shared 或角色席位 ID。",
            """{"target":{"type":"string"},"key":{"type":"string"},"field_id":{"type":"string"}}""", "target"),
        tool("state_define", "在公共状态板或角色状态卡中首次定义字段。",
            """{
                "target":{"type":"string","description":"公共状态板填写 shared，角色卡填写席位 participant_id 或当前状态卡 ID。"},
                "title":{"type":"string"},
                "fields":{"type":"array","items":{"type":"object","properties":{
                    "key":{"type":"string","description":"以小写字母开头，使用小写字母、数字和下划线标识字段。"},
                    "label":{"type":"string"},
                    "type":{"type":"string","enum":["text","number","meter","list"]},
                    "value":{"description":"text 为字符串，number 为数值，meter 为含数值 current 和 max 的对象，list 为字符串数组。"},
                    "unit":{"type":"string"}
                },"required":["key","label","type"],"additionalProperties":false}}
            }""", "target", "title", "fields"),
        tool("state_update", "按状态字段 ID 或键更新已有字段。",
            """{
                "target":{"type":"string","description":"公共状态板填写 shared，角色卡填写席位 participant_id 或当前状态卡 ID。"},
                "operations":{"type":"array","items":{"type":"object","properties":{
                    "key":{"type":"string","description":"已有字段的 ID 或键。"},
                    "op":{"type":"string","enum":["set","add","append","remove"],
                        "description":"set 赋值，add 用数值增减 number 或进度条当前值，append／remove 增删清单项。"},
                    "value":{"description":"按字段类型和操作填写新值、数值增量或清单项。"}
                },"required":["key","op"],"additionalProperties":false}}
            }""", "target", "operations"),
        tool("state_remove", "删除指定状态字段。", """{"target":{"type":"string"},"key":{"type":"string"}}""", "target", "key"),
    )
    private val choicesTool = tool("propose_player_choices", "为玩家提供两到四条可选行动。每项使用单行简短文字。",
        """{"choices":{"type":"array","items":{"type":"string","maxLength":40},"minItems":2,"maxItems":4}}""", "choices")

    private val planTool = tool("propose_next_speakers", "按顺序安排角色和公开旁白。旁白使用 NARRATOR 且不能作为受众。私聊须列出发言席位及所有授权主体。",
        """{"steps":{"type":"array","items":{"type":"object","properties":{"participant_id":{"type":"string"},"audience":{"enum":["PUBLIC","PRIVATE","WHISPER"]},"visible_to":{"type":"array","items":{"type":"string"}}},"required":["participant_id","audience"],"additionalProperties":false}}}""", "steps")

    private val readPresenceTool = tool("get_actor_presence", "查看已知角色席位的在场状态。",
        """{"name":{"type":"string"}}""", "name")

    private val presenceTool = tool("set_actor_presence",
        "设置角色首次入场、暂离或回归（PRESENT / ABSENT），暂离时可提供公开去向。" +
            "已开放 propose_next_speakers 时，设为 PRESENT 后可在同回合调用该工具安排其发言。",
        """{"participant_id":{"type":"string"},"presence":{"type":"string","enum":["PRESENT","ABSENT"]},"note":{"type":"string","maxLength":160}}""",
        "participant_id", "presence",
    )

    private fun expressionTool(moods: Set<String>): ProtocolTool = tool(
        "set_expression", "为当前发言席位切换表情。", buildJsonObject {
            putJsonObject("mood") {
                put("type", "string")
                put("enum", JsonArray((listOf(StoryMood.NEUTRAL.key) + moods.sorted()).map(::JsonPrimitive)))
            }
        }.toString(), "mood",
    )

    private fun tool(name: String, description: String, properties: String, vararg required: String): ProtocolTool {
        val schema = buildJsonObject {
            put("type", "object")
            put("properties", Json.parseToJsonElement(properties))
            put("required", JsonArray(required.map(::JsonPrimitive)))
            put("additionalProperties", false)
        }
        return ProtocolTool(function = ProtocolToolFunction(name, description, schema.toString()))
    }

    private fun JsonObject.required(name: String): JsonElement = get(name) ?: invalid()
    private fun JsonObject.allowOnly(vararg names: String) = require(keys.all { it in names })
    private fun JsonObject.string(name: String) = get(name)?.stringValue()
    private fun JsonObject.requiredString(name: String) = string(name)?.takeIf(String::isNotBlank) ?: invalid()
    private fun JsonObject.integer(name: String) = get(name)?.let { it.jsonPrimitive.takeUnless(JsonPrimitive::isString)?.longOrNull ?: invalid() }
    private fun JsonElement.stringValue() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid()
    private fun invalid(): Nothing = throw IllegalArgumentException()
    private fun success(data: JsonObject) = StoryToolReceipt(true, JsonObject(data + ("ok" to JsonPrimitive(true))).toString())
    private fun rejected(reason: String) = StoryToolReceipt(false, buildJsonObject {
        put("ok", false)
        put("reason", reason)
    }.toString())
}

internal fun filterBoardForStage(
    board: StoryStateBoardEnvelope, allows: (StoryFieldAcl) -> Boolean,
): StoryStateBoardEnvelope {
    fun StoryBoardPartition.filtered() = copy(board = this.board.copy(fields = this.board.fields.filter { field ->
        val acl = fieldAcl[field.key]
        val markedSecret = fieldIds[field.key]?.startsWith("secret-") == true
        (!markedSecret || acl?.visibility == StoryVisibility.SECRET) && allows(acl ?: StoryFieldAcl())
    }))
    return board.copy(
        shared = board.shared.filtered(),
        cards = board.cards.filter { allows(StoryFieldAcl(it.visibility, it.visibleTo)) }
            .map { it.withPartition(it.toPartition().filtered()) },
    )
}

private val stateWriteTools = setOf("state_define", "state_update", "state_remove")
private val planningTools = setOf("roll_dice", "set_actor_presence", "propose_next_speakers")
private val worldSettlementTools = stateWriteTools + "set_actor_presence"
private val settlementTools = worldSettlementTools + "propose_player_choices"

private fun JsonElement.containsPrivateText(settlement: StoryWorldSettlement): Boolean = when (this) {
    is JsonObject -> any { (key, value) -> settlement.repeatsPrivateText(key) || value.containsPrivateText(settlement) }
    is JsonArray -> any { it.containsPrivateText(settlement) }
    is JsonPrimitive -> this != JsonNull && settlement.repeatsPrivateText(content)
}
