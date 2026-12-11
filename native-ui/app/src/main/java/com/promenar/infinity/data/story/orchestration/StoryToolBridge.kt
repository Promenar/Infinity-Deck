package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.remote.protocol.ProtocolToolFunction
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateOperation
import com.promenar.infinity.data.state.StateInputException
import com.promenar.infinity.data.state.StateValueNormalizer
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.dice.StoryDiceEngine
import com.promenar.infinity.data.story.dice.StoryDiceMode
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.lore.StoryJson
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
    val publicEffectGuard: StoryWorldSettlement? = worldSettlement,
) {
    val availableExpressionMoods: Set<String> = if (actor.kind == "GM") emptySet()
        else actor.effectivePortraitManifest().configuredExpressionMoods()
    val speaker = actor.reader()
    val present = cast.any { it.id == actor.id && it.kind == actor.kind && it.isAvailable() }
    val hasGm = presentGm(cast) != null
    val isGm = actor.kind == "GM" && present && hasGm
    val phase = if (audience == null) StoryStatePhase.PUBLIC else StoryStatePhase.PRIVATE
    val access = StoryAccessPolicy.AudiencePolicy(cast.map { it.id }.toSet())
    val crossLaneHostSettlement = isGm && hostStage == StoryHostStage.SETTLEMENT && worldSettlement == null && audience == null
    val stateAccess = StoryStateAccess(
        if (isGm) StoryStateViewer.GM else StoryStateViewer.CHARACTER(actor.id),
        present, hasGm, allowSelfStateWrite, phase, crossLaneHostSettlement,
        ownActorSecrets = !isGm && audience == null,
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

internal class StoryToolBuffer(
    val initialBoard: StoryStateBoardEnvelope,
    val crossLaneHostSettlement: Boolean = false,
) {
    var board = initialBoard
    val dice = mutableListOf<StoryPendingDice>()
    val planningDiceReceipts = mutableMapOf<StoryPlanningDice, String>()
    var plan: List<StorySpeakerStep> = emptyList()
    var unsafeSettlementOutput = false
    var narrationCue = ""
    var expressionMood: String? = null
    var quickChoices: List<StoryQuickChoice> = emptyList()
    val presenceChanges: MutableList<StoryPendingPresenceChange> = mutableListOf()

    fun settlementSnapshot() = StoryToolBuffer(board).also { it.applySettlement(this) }

    fun applySettlement(snapshot: StoryToolBuffer) {
        board = snapshot.board
        quickChoices = snapshot.quickChoices
        narrationCue = snapshot.narrationCue
        presenceChanges.clear()
        presenceChanges.addAll(snapshot.presenceChanges)
    }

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

internal data class StoryPlanningDice(val expression: String, val mode: StoryDiceMode, val dc: Long?, val skillValue: Long?)

internal enum class StoryToolOutcome { ACCEPTED, REJECTED, SKIPPED }

internal enum class StoryToolCode(val reason: String) {
    OK("已接受"),
    INVALID_ARGUMENT("参数无效，请按工具定义修正"),
    INVALID_STATE_VALUE("状态值不符合字段类型"),
    STATE_UNAVAILABLE("状态字段不可用或当前阶段无权执行"),
    SHARED_BOARD_HOST_ONLY("公共状态板由主持人统一结算，角色无权写入 shared。无需重试，请直接输出角色发言。"),
    UNAUTHORIZED_TARGET("角色只能写入自己的状态卡。无需重试，请直接输出角色发言。"),
    TOOL_NOT_AVAILABLE("当前步骤未开放此工具"),
    TOOL_ROUND_LIMIT("工具阶段已结束"),
    STREAM_INCOMPLETE("模型轮次未正常完成"),
    FRESHNESS_CHECK_FAILED("执行工具前的会话校验未通过"),
    PRIVATE_WORLD_TEXT("世界结算工具参数须为可公开的外在效果"),
    EMPTY_PLAN("接力计划须包含至少一步"),
    STEP_LIMIT_EXCEEDED("接力计划超出剩余步数"),
    MULTIPLE_PLANS("同一响应只允许提交一份接力计划"),
    ACTOR_NOT_PRESENT("接力席位须为在场角色"),
    INVALID_AUDIENCE("受众必须符合公开或私聊规则；私聊须包含发言席位及有效在场主体"),
    BACKSTAGE_DISABLED("房间未开启自动私聊"),
    NARRATOR_PRIVATE_FORBIDDEN("旁白只能公开发言"),
    SECRET_DICE_REQUIRED("幕后规划只允许暗骰，请省略 secret 或填写 true"),
    DICE_REPLAYED("本步骤已执行同一检定"),
    MULTIPLE_SETTLEMENTS("批量结算须单独提交一次"),
    ACTION_LIMIT_EXCEEDED("结算动作超出单批上限"),
    BATCH_REJECTED("结算整批未生效，请按失败回执修正后重新提交"),
    STAGE_TERMINATED("当前阶段已完成"),
}

internal class StoryToolValidation(val code: StoryToolCode, val fieldPath: String) :
    IllegalArgumentException(code.reason)

internal data class StoryToolReceipt(
    val outcome: StoryToolOutcome,
    val body: String,
    val code: StoryToolCode = StoryToolCode.OK,
    val fieldPath: String? = null,
    val terminal: Boolean = false,
) {
    val ok: Boolean get() = outcome == StoryToolOutcome.ACCEPTED
}

class StoryToolBridge(
    private val dice: StoryDiceEngine = StoryDiceEngine(),
    private val scheduler: StorySpeakerScheduler = StorySpeakerScheduler(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    internal fun tools(context: StoryToolContext): List<ProtocolTool> =
        if (!context.present) emptyList() else (listOf(
            if (context.hostStage == StoryHostStage.PLANNING) planningDiceTool else diceTool,
        ) + stateTools + listOfNotNull(
            choicesTool.takeIf { context.isGm && context.audience == null && context.quickChoicesEnabled &&
                context.hostStage != StoryHostStage.PLANNING },
            context.remainingReplies.takeIf { context.canPropose && it > 0 }?.let(::planTool),
            presenceTool.takeIf { context.canManagePresence },
            readPresenceTool.takeIf { context.isGm && context.audience != null },
            context.availableExpressionMoods.takeIf { it.isNotEmpty() }?.let(::expressionTool),
            if (context.hostStage == StoryHostStage.SETTLEMENT && context.worldSettlement == null && context.canManagePresence) {
                settlementTool(context.quickChoicesEnabled)
            } else null,
        )).filter { tool ->
            val name = tool.function.name
            when {
                context.worldSettlement != null -> name in worldSettlementTools
                context.hostStage == StoryHostStage.PLANNING -> name in planningTools
                context.hostStage == StoryHostStage.SETTLEMENT ->
                    name in settlementActions || name == SETTLEMENT_TOOL || (context.crossLaneHostSettlement && name == "state_get")
                !context.isGm && context.hasGm && !context.allowSelfStateWrite -> name !in stateWriteTools
                else -> true
            }
        }

    internal fun execute(
        context: StoryToolContext, buffer: StoryToolBuffer, call: ProtocolToolCall, callKey: String = call.id,
    ): StoryToolReceipt {
        if (tools(context).none { it.function.name == call.name }) return rejected(StoryToolCode.TOOL_NOT_AVAILABLE)
        val isPlan = call.name == PLAN_TOOL
        return try {
            require(call.arguments.length <= STORY_MAX_TOOL_ARGUMENTS)
            val args = if (call.name.startsWith("state_")) {
                try {
                    StoryJson.decode(call.arguments) as? JsonObject ?: return rejectedStateArguments()
                } catch (_: IllegalArgumentException) {
                    return rejectedStateArguments()
                }
            } else if (context.hostStage != null && context.worldSettlement == null) {
                StoryJson.decode(call.arguments) as? JsonObject ?: invalid()
            } else Json.parseToJsonElement(call.arguments).jsonObject
            if (call.name == SETTLEMENT_TOOL) return submitSettlement(context, buffer, args)
            if (context.publicEffectGuard?.let { args.exposesPrivateText(it) } == true) {
                buffer.unsafeSettlementOutput = true
                return rejected(StoryToolCode.PRIVATE_WORLD_TEXT)
            }
            executeAction(context, buffer, call.name, args, callKey)
        } catch (invalid: StoryToolValidation) {
            if (isPlan) rejectPlan(context, buffer, invalid.code, invalid.fieldPath)
            else rejected(invalid.code, invalid.fieldPath)
        } catch (_: IllegalArgumentException) {
            if (isPlan) rejectPlan(context, buffer, StoryToolCode.INVALID_ARGUMENT, "")
            else rejected(StoryToolCode.INVALID_ARGUMENT, "")
        }
    }

    internal fun privateSettlementRejection(correction: String): StoryToolReceipt =
        rejected(StoryToolCode.PRIVATE_WORLD_TEXT,
            reason = "结算动作已拒绝。请移除私聊细节，只保留公开客观状态变更与公开可读的建议。$correction")

    internal suspend fun executeHostRound(
        ctx: StoryToolContext, buffer: StoryToolBuffer, calls: List<ProtocolToolCall>, round: Int,
    ): List<StoryToolReceipt> {
        if (ctx.hostStage == StoryHostStage.PLANNING && calls.count { it.name == PLAN_TOOL } > 1) {
            val error = rejectPlan(ctx, buffer, StoryToolCode.MULTIPLE_PLANS, "/steps")
            return calls.map { if (it.name == PLAN_TOOL) error else error.copy(outcome = StoryToolOutcome.SKIPPED) }
        }
        if (ctx.hostStage == StoryHostStage.SETTLEMENT) {
            if (calls.none { it.name == SETTLEMENT_TOOL }) return executeLegacySettlement(ctx, buffer, calls)
            if (calls.size > 1) return calls.map { rejected(StoryToolCode.MULTIPLE_SETTLEMENTS, "/actions") }
        }
        var terminal = false
        return calls.map { call ->
            currentCoroutineContext().ensureActive()
            if (terminal) skipped(StoryToolCode.STAGE_TERMINATED)
            else execute(ctx, buffer, call, "$round:${call.id}").also { terminal = it.terminal }
        }
    }

    private suspend fun executeLegacySettlement(
        ctx: StoryToolContext, buffer: StoryToolBuffer, calls: List<ProtocolToolCall>,
    ): List<StoryToolReceipt> {
        val snapshot = buffer.settlementSnapshot()
        val receipts = mutableListOf<StoryToolReceipt>()
        for ((index, call) in calls.withIndex()) {
            currentCoroutineContext().ensureActive()
            val result = execute(ctx, snapshot, call)
            if (!result.ok) {
                buffer.unsafeSettlementOutput = buffer.unsafeSettlementOutput || snapshot.unsafeSettlementOutput
                return calls.indices.map { if (it == index) result else skipped(StoryToolCode.BATCH_REJECTED) }
            }
            receipts += result
        }
        buffer.applySettlement(snapshot)
        if (calls.any { it.name != "state_get" }) receipts[receipts.lastIndex] = receipts.last().copy(terminal = true)
        return receipts
    }

    private fun executeAction(
        ctx: StoryToolContext, buffer: StoryToolBuffer, name: String, args: JsonObject, callKey: String,
    ): StoryToolReceipt = try {
        when (name) {
            "propose_player_choices" -> choices(buffer, args)
            "roll_dice" -> roll(ctx, buffer, callKey, args)
            PLAN_TOOL -> plan(ctx, buffer, args)
            "set_actor_presence" -> presence(ctx, buffer, args)
            "get_actor_presence" -> readPresence(ctx, args)
            "set_expression" -> expression(ctx, buffer, args)
            else -> state(ctx, buffer, name, args)
        }
    } catch (invalid: StateInputException) {
        invalidState(invalid)
    }

    private fun submitSettlement(
        ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject,
    ): StoryToolReceipt {
        args.allowOnly("actions", "narration_cue")
        val actions = args["actions"] as? JsonArray ?: return rejected(StoryToolCode.INVALID_ARGUMENT, "/actions")
        if (actions.size > STORY_MAX_TOOLS_PER_ROUND) return rejected(StoryToolCode.ACTION_LIMIT_EXCEEDED, "/actions")
        val cuePath = "/narration_cue"
        val rawCue = args["narration_cue"]?.takeUnless { it == JsonNull }?.let {
            (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
                ?: return rejected(StoryToolCode.INVALID_ARGUMENT, cuePath)
        }.orEmpty()
        val cue = rawCue.trim()
        if (rawCue.any { it.isISOControl() || it == '\u2028' || it == '\u2029' } ||
            cue.codePointCount(0, cue.length) > MAX_NARRATION_CUE_CODE_POINTS || containsStoryPanel(cue)
        ) {
            return rejected(StoryToolCode.INVALID_ARGUMENT, cuePath)
        }
        val guard = ctx.publicEffectGuard
        if (guard != null) {
            if (guard.repeatsPrivateText(cue)) {
                buffer.unsafeSettlementOutput = true
                return rejected(StoryToolCode.PRIVATE_WORLD_TEXT, cuePath)
            }
            if (args.exposesPrivateText(guard)) {
                buffer.unsafeSettlementOutput = true
                return rejected(StoryToolCode.PRIVATE_WORLD_TEXT)
            }
        }
        val snapshot = buffer.settlementSnapshot()
        snapshot.narrationCue = cue
        val available = settlementActionTools(ctx.quickChoicesEnabled).mapTo(hashSetOf()) { it.function.name }
        for ((index, element) in actions.withIndex()) {
            val path = "/actions/$index"
            val result = try {
                val action = element.jsonObject
                action.allowOnly("tool", "arguments")
                val name = action.requiredString("tool")
                if (name !in available) return rejected(StoryToolCode.TOOL_NOT_AVAILABLE, "$path/tool", index)
                executeAction(ctx, snapshot, name, action.required("arguments").jsonObject, "")
            } catch (_: IllegalArgumentException) {
                return rejected(StoryToolCode.INVALID_ARGUMENT, path, index)
            }
            if (!result.ok) {
                return rejected(result.code, "$path/arguments${result.fieldPath.orEmpty()}", index)
            }
        }
        buffer.applySettlement(snapshot)
        return success(buildJsonObject { put("accepted_actions", actions.size) }, terminal = true)
    }

    private fun choices(buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.allowOnly("choices")
        val choices = (args.required("choices") as? JsonArray ?: invalid()).map { value ->
            val (label, intent) = if (value is JsonObject) {
                value.allowOnly("label", "intent")
                value.requiredString("label") to value.requiredString("intent")
            } else value.stringValue().let { it to it }
            StoryQuickChoice(choiceText(label, 24), choiceText(intent, 120))
        }.distinctBy(StoryQuickChoice::label)
        require(choices.size in 2..4)
        buffer.quickChoices = choices
        return success(buildJsonObject { put("count", choices.size) })
    }

    private fun choiceText(value: String, maxCodePoints: Int): String {
        require(value.none { it.isISOControl() || it == '\u2028' || it == '\u2029' })
        val text = value.trim()
        require(text.isNotEmpty())
        val end = text.offsetByCodePoints(0, minOf(maxCodePoints, text.codePointCount(0, text.length)))
        return text.substring(0, end).trimEnd()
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
        val planning = ctx.hostStage == StoryHostStage.PLANNING
        val original = args.requiredString("expression")
        val expression = if (planning) normalizePlanningDice(original) else original
        val mode = StoryDiceMode.valueOf(args.string("mode")?.uppercase() ?: "NORMAL")
        val secret = args["secret"]?.let { (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.booleanOrNull
            ?: throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, "/secret") } ?: planning
        if (planning && !secret) return rejected(StoryToolCode.SECRET_DICE_REQUIRED, "/secret")
        require(!secret || (ctx.isGm && (ctx.audience == listOf("GM") || planning)))
        val dc = args.integer("dc")
        val skillValue = args.integer("skill_value")
        val fingerprint = StoryPlanningDice(expression, mode, dc, skillValue).takeIf { planning }
        fingerprint?.let(buffer.planningDiceReceipts::get)?.let {
            return StoryToolReceipt(StoryToolOutcome.ACCEPTED, it, StoryToolCode.DICE_REPLAYED)
        }
        val roll = dice.roll(expression, mode, dc, skillValue, secret, ctx.hasGm)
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
        return success(result).also { if (fingerprint != null) buffer.planningDiceReceipts[fingerprint] = it.body }
    }

    private fun normalizePlanningDice(expression: String): String {
        // 保留整数的语法边界，避免把含空白的两个整数拼成一个有效值。
        require(!splitDiceInteger.containsMatchIn(expression))
        return diceInteger.replace(expression.filterNot(Char::isWhitespace).lowercase()) {
            it.value.trimStart('0').ifEmpty { "0" }
        }
    }

    private fun plan(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.allowOnly("steps")
        val steps = args["steps"] as? JsonArray ?: throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, "/steps")
        if (steps.size > ctx.remainingReplies) throw StoryToolValidation(StoryToolCode.STEP_LIMIT_EXCEEDED, "/steps")
        val parsed = steps.mapIndexed { index, element ->
            val path = "/steps/$index"
            val step = (element as? JsonObject)?.takeIf { it.keys.all { key -> key in planStepFields } }
                ?: throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, path)
            val id = (step["participant_id"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                ?: throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, "$path/participant_id")
            val audience = when (step["audience"]) {
                JsonPrimitive("PUBLIC") -> {
                    if (step["visible_to"] !in listOf(null, JsonNull, JsonArray(emptyList()))) {
                        throw StoryToolValidation(StoryToolCode.INVALID_AUDIENCE, "$path/visible_to")
                    }
                    null
                }
                JsonPrimitive("PRIVATE"), JsonPrimitive("WHISPER") -> {
                    if (id == NARRATOR_STEP) throw StoryToolValidation(StoryToolCode.NARRATOR_PRIVATE_FORBIDDEN, "$path/audience")
                    val targets = step["visible_to"] as? JsonArray
                        ?: throw StoryToolValidation(StoryToolCode.INVALID_AUDIENCE, "$path/visible_to")
                    targets.map {
                        (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
                            ?: throw StoryToolValidation(StoryToolCode.INVALID_AUDIENCE, "$path/visible_to")
                    }
                }
                else -> throw StoryToolValidation(StoryToolCode.INVALID_AUDIENCE, "$path/audience")
            }
            StorySpeakerStep(id, audience)
        }
        buffer.plan = scheduler.validateGmPlan(parsed, buffer.effectiveCast(ctx.cast), ctx.allowBackstageActions, ctx.remainingReplies)
        return success(buildJsonObject { put("accepted_steps", buffer.plan.size) }, terminal = ctx.hostStage == StoryHostStage.PLANNING)
    }

    private fun rejectPlan(
        ctx: StoryToolContext, buffer: StoryToolBuffer, code: StoryToolCode, path: String,
    ): StoryToolReceipt {
        val candidates = buffer.effectiveCast(ctx.cast).asSequence().filter { it.kind == "CHARACTER" && it.isAvailable() }
            .sortedWith(compareBy({ it.sortIndex }, { it.id })).take(32)
        return rejected(code, path, reason = "接力计划被拒绝，${code.reason}") {
            putJsonArray("present_candidates") {
                add(JsonPrimitive(NARRATOR_STEP))
                candidates.forEach { add(JsonPrimitive(it.id)) }
            }
            put("remaining_steps", ctx.remainingReplies)
        }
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
        if (ctx.hostStage != StoryHostStage.PLANNING ||
            present != target.isAvailable() || note != target.snapshot().absenceNote.orEmpty()
        ) buffer.presenceChanges += StoryPendingPresenceChange(id, target.displayName, present, note)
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
            "state_define" -> args.allowOnly("target", "title", "fields", "visibility")
            "state_update" -> args.allowOnly("target", "operations")
            "state_remove" -> args.allowOnly("target", "key")
        }
        val board = buffer.board
        val writingAsCharacter = name in stateWriteTools && !ctx.isGm
        val target = args.requiredString("target").let { id ->
            if (writingAsCharacter && ctx.hasGm && id == "shared") {
                return rejected(StoryToolCode.SHARED_BOARD_HOST_ONLY, "/target")
            }
            if (id == "shared") StoryStateTarget.Shared else if (id == STORY_PLAYER_CARD_ID) {
                if (!ctx.crossLaneHostSettlement) return rejected(StoryToolCode.STATE_UNAVAILABLE)
                StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
            } else {
                val owner = ctx.cast.firstOrNull { it.id == id }?.id
                    ?: board.cards.singleOrNull { it.id == id && ctx.permits(StoryFieldAcl(it.visibility, it.visibleTo)) }?.ownerId
                if (writingAsCharacter && owner != ctx.actor.id) {
                    return rejected(StoryToolCode.UNAUTHORIZED_TARGET, "/target")
                }
                if (owner == null) invalid()
                require(ctx.cast.any { it.id == owner })
                StoryStateTarget.Card(owner)
            }
        }
        val access = ctx.stateAccess
        val stageBoard = stateBoardForTools(ctx, board)
        val result = when (name) {
            "state_get" -> StoryStateBoardExecutor.get(
                stageBoard, access, target, args.string("key"), fieldId = args.string("field_id"),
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
                fieldVisibility = args.string("visibility")?.let { StoryStateFieldVisibility.valueOf(it) }
                    ?: target.defaultFieldVisibility().takeIf {
                        ctx.crossLaneHostSettlement || (!ctx.isGm && ctx.audience == null) ||
                            (ctx.audience != null && target is StoryStateTarget.Card &&
                                ctx.cast.any { it.id == target.participantId && it.kind == "CHARACTER" })
                    },
            )
            "state_update" -> updateState(ctx, board, target,
                Json.decodeFromJsonElement<List<StateOperation>>(args.required("operations")))
            else -> StoryStateBoardExecutor.remove(board, access, target, args.requiredString("key"), visibleTo = ctx.audience)
        }
        val projected = when (result) {
            is StoryStateResult.Rejected -> return rejected(StoryToolCode.STATE_UNAVAILABLE)
            is StoryStateResult.Read -> result.partition
            is StoryStateResult.Changed -> {
                buffer.board = result.envelope
                // 复用读取执行器中的状态板投影，只返回同一阶段可读取的字段。
                (StoryStateBoardExecutor.get(stateBoardForTools(ctx, buffer.board), access, target)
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
        val visibility = StoryVisibility.SECRET.takeIf { ctx.audience != null }
        val visible = StoryStateBoardExecutor.get(stateBoardForTools(ctx, board),
            ctx.stateAccess, target, visibility = visibility, visibleTo = ctx.audience) as? StoryStateResult.Read
        var issue: StateInputException? = null
        val normalized = operations.mapIndexed { index, raw ->
            val op = if (raw.op == "add") raw.copy(op = "increment") else raw
            val fields = visible?.partition?.fields.orEmpty()
            val field = fields.singleOrNull { it.id == op.key } ?: fields.singleOrNull { it.key == op.key }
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

    private fun stateBoardForTools(ctx: StoryToolContext, board: StoryStateBoardEnvelope): StoryStateBoardEnvelope =
        filterBoardForStatePrompt(board, ctx.speaker, ctx.audience, publicOnly = false,
            hostSettlement = ctx.crossLaneHostSettlement, ownActorSecrets = ctx.stateAccess.ownActorSecrets,
            gmSeatIds = ctx.cast.filter { it.kind == "GM" }.mapTo(hashSetOf()) { it.id }, permits = ctx::permits)

    private fun rejectedStateArguments() = StoryToolReceipt(StoryToolOutcome.REJECTED, buildJsonObject {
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
    }.toString(), StoryToolCode.INVALID_ARGUMENT, "")

    private fun invalidState(issue: StateInputException) = StoryToolReceipt(StoryToolOutcome.REJECTED, buildJsonObject {
        put("ok", false)
        put("reason", issue.reason)
        put("code", "INVALID_STATE_VALUE")
        put("retry", "after_input_fix")
        put("issues", JsonArray(listOf(issue.toIssue())))
    }.toString(), StoryToolCode.INVALID_STATE_VALUE, issue.path)

    private val diceTool = diceTool(planning = false)
    private val planningDiceTool = diceTool(planning = true)

    private fun diceTool(planning: Boolean) = tool("roll_dice",
        if (planning) "执行幕后暗骰检定，结果仅主持人可见。dc 和 skill_value 互斥。同一检定重放已有结果。"
        else "执行骰式检定。dc 和 skill_value 互斥。暗骰只在 GM 独立判定时可用。",
            """{
                "expression":{"type":"string","description":"骰式，可含加减，如 1d20+3 或 1d100。"},
                "mode":{"type":"string","enum":["normal","advantage","disadvantage"],"description":"通常、优势或劣势，默认通常。"},
                "dc":{"type":"integer","description":"D20 风格难度值。total >= dc 时成功，与 skill_value 互斥。"},
                "skill_value":{"type":"integer","description":"CoC／1d100 风格技能值。total <= skill_value 时成功，与 dc 互斥。"},
                "secret":{"type":"boolean","default":$planning,"description":"${if (planning) "省略时默认 true，只允许 true。" else "为 true 时仅 GM 可见，默认 false。"}"}
            }""", "expression")

    private val stateTools = listOf(
        tool("state_get", "读取当前阶段允许访问的状态字段。target 为 shared、PLAYER 或角色席位 ID，访问范围由当前阶段决定。",
            """{"target":{"type":"string"},"key":{"type":"string"},"field_id":{"type":"string"}}""", "target"),
        tool("state_define", "首次定义字段。时间、地点和天气写入 shared，主角属性、库存、随身空间和系统数值写入 PLAYER，角色私密状态写入对应席位。",
            """{
                "target":{"type":"string","description":"公共状态板填写 shared，主角卡填写 PLAYER，角色卡填写席位 participant_id 或当前状态卡 ID。"},
                "title":{"type":"string"},
                "visibility":{"type":"string","enum":["PUBLIC","PLAYER_PRIVATE","ACTOR_PLAYER","ACTOR_SECRET","GM_ONLY"],"description":"shared 仅支持 PUBLIC。PLAYER 默认 PLAYER_PRIVATE，也可设为 GM_ONLY。角色卡默认 ACTOR_PLAYER（主角、该角色与主持可见，其他角色和旁白不可见），也可设 ACTOR_SECRET（该角色与主持可见）、PUBLIC（全员外在可见）或 GM_ONLY（仅主持可见）。"},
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
                "target":{"type":"string","description":"公共状态板填写 shared，主角卡填写 PLAYER，角色卡填写席位 participant_id 或当前状态卡 ID。"},
                "operations":{"type":"array","items":{"type":"object","properties":{
                    "key":{"type":"string","description":"已有字段的 ID 或键。"},
                    "op":{"type":"string","enum":["set","add","append","remove"],
                        "description":"set 赋值，add 用数值增减 number 或进度条当前值，append／remove 增删清单项。"},
                    "value":{"description":"按字段类型和操作填写新值、数值增量或清单项。"}
                },"required":["key","op"],"additionalProperties":false}}
            }""", "target", "operations"),
        tool("state_remove", "删除指定状态字段。", """{"target":{"type":"string"},"key":{"type":"string"}}""", "target", "key"),
    )
    private val choicesTool = tool("propose_player_choices", "为玩家提供两到四条可选行动。使用短标题和贴合剧情的一句主角行动意图。",
        """{"choices":{"type":"array","minItems":2,"maxItems":4,"items":{"type":"object","properties":{
            "label":{"type":"string","maxLength":24,"description":"单行短标题"},
            "intent":{"type":"string","maxLength":120,"description":"单行具体主角行动意图"}
        },"required":["label","intent"],"additionalProperties":false}}}""", "choices")

    private fun planTool(remaining: Int) = tool(PLAN_TOOL,
        "一次提交有序且非空的接力计划，提交成功即结束规划。旁白使用 NARRATOR 且只能公开。私聊须列出发言席位及所有授权主体。",
        """{"steps":{"type":"array","minItems":1,"maxItems":$remaining,"items":{"type":"object","properties":{"participant_id":{"type":"string"},"audience":{"type":"string","enum":["PUBLIC","PRIVATE","WHISPER"]},"visible_to":{"type":["array","null"],"description":"公开时省略、填 null 或空数组。私聊时须填写受众。","items":{"type":"string"}}},"required":["participant_id","audience"],"additionalProperties":false}}}""", "steps")

    private val readPresenceTool = tool("get_actor_presence", "查看已知角色席位的在场状态。",
        """{"name":{"type":"string"}}""", "name")

    private val presenceTool = tool("set_actor_presence",
        "设置角色首次入场、暂离或回归（PRESENT / ABSENT），暂离时可提供公开去向。" +
            "已开放 propose_next_speakers 时，设为 PRESENT 后可在同回合调用该工具安排其发言。",
        """{"participant_id":{"type":"string"},"presence":{"type":"string","enum":["PRESENT","ABSENT"]},"note":{"type":"string","maxLength":160}}""",
        "participant_id", "presence",
    )

    private fun settlementActionTools(choicesEnabled: Boolean): List<ProtocolTool> =
        stateTools.filter { it.function.name in stateWriteTools } + listOfNotNull(presenceTool, choicesTool.takeIf { choicesEnabled })

    private fun settlementTool(choicesEnabled: Boolean): ProtocolTool {
        val actions = settlementActionTools(choicesEnabled)
        val argumentProperties = actions.flatMap {
            Json.parseToJsonElement(it.function.parameters).jsonObject.getValue("properties").jsonObject.entries
        }.associate { it.key to it.value }
        val required = buildList {
            add("state_define：target、title、fields，可选 visibility")
            add("state_update: target、operations")
            add("state_remove: target、key")
            add("set_actor_presence: participant_id、presence，note 可省略")
            if (choicesEnabled) add("propose_player_choices: choices")
        }.joinToString("；")
        return tool(SETTLEMENT_TOOL, "按顺序原子提交幕后结算并结束阶段。空 actions 表示无变更，可附带 narration_cue 供公开旁白描写。", buildJsonObject {
            putJsonObject("narration_cue") {
                put("type", "string")
                put("maxLength", MAX_NARRATION_CUE_CODE_POINTS)
                put("description", "给紧随其后的公开旁白提供 1～2 句可公开的神态、语气、体态或氛围描写提示。禁止包含原始数值、私聊原文、随身空间或任何未公开秘密。")
            }
            putJsonObject("actions") {
                put("type", "array")
                put("maxItems", STORY_MAX_TOOLS_PER_ROUND)
                putJsonObject("items") {
                    put("type", "object")
                    put("required", JsonArray(listOf(JsonPrimitive("tool"), JsonPrimitive("arguments"))))
                    put("additionalProperties", false)
                    putJsonObject("properties") {
                        putJsonObject("tool") {
                            put("type", "string")
                            put("enum", JsonArray(actions.map { JsonPrimitive(it.function.name) }))
                        }
                        putJsonObject("arguments") {
                            put("type", "object")
                            put("description", "各动作参数沿用同名工具。必填字段：$required。")
                            put("properties", JsonObject(argumentProperties))
                            put("additionalProperties", false)
                        }
                    }
                }
            }
        }.toString(), "actions")
    }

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
    private fun success(data: JsonObject, terminal: Boolean = false) =
        StoryToolReceipt(StoryToolOutcome.ACCEPTED, JsonObject(data + ("ok" to JsonPrimitive(true))).toString(), terminal = terminal)

    private fun rejected(
        code: StoryToolCode, path: String? = null, actionIndex: Int? = null, reason: String = code.reason,
        details: JsonObjectBuilder.() -> Unit = {},
    ) = StoryToolReceipt(StoryToolOutcome.REJECTED, buildJsonObject {
        put("ok", false)
        put("reason", reason)
        put("code", code.name)
        path?.let { put("field_path", it) }
        actionIndex?.let { put("action_index", it) }
        details()
    }.toString(), code, path)

    private fun skipped(code: StoryToolCode) = rejected(code).copy(outcome = StoryToolOutcome.SKIPPED)
}

internal fun filterBoardForStage(
    board: StoryStateBoardEnvelope, allows: (StoryFieldAcl) -> Boolean,
): StoryStateBoardEnvelope = filterStateBoard(board, { allows(StoryFieldAcl(it.visibility, it.visibleTo)) }) { _, acl ->
    allows(acl)
}

internal fun filterBoardForStatePrompt(
    board: StoryStateBoardEnvelope, speaker: StoryReader, audience: List<String>?, publicOnly: Boolean,
    hostSettlement: Boolean, ownActorSecrets: Boolean, gmSeatIds: Set<String>, permits: (StoryFieldAcl) -> Boolean,
): StoryStateBoardEnvelope {
    val canSettle = hostSettlement && speaker == StoryReader.Gm && audience == null && !publicOnly
    val actorId = (speaker as? StoryReader.Character)?.participantId
    return filterStateBoard(
        board,
        keepCard = { card ->
            when {
                card.isPlayerCard() -> canSettle && card.hasPlayerCardLock()
                card.ownerId in gmSeatIds && card.board.fields.isEmpty() -> false
                card.visibility == StoryVisibility.PUBLIC && card.visibleTo == null -> true
                canSettle -> StoryFieldAcl(card.visibility, card.visibleTo).isHostReadable()
                publicOnly -> false
                else -> permits(StoryFieldAcl(card.visibility, card.visibleTo))
            }
        },
    ) { card, acl ->
        when {
            acl == PublicStoryField -> true
            canSettle -> acl.isHostReadable()
            publicOnly -> false
            actorId != null && card?.ownerId == actorId && acl.isActorOwnedSecret(actorId) &&
                ((ownActorSecrets && audience == null) || audience.isPlayerWhisperWith(actorId)) -> true
            actorId != null && card != null && card.ownerId != actorId && acl.isActorPlayer(card.ownerId) -> false
            else -> permits(acl)
        }
    }
}

private fun filterStateBoard(
    board: StoryStateBoardEnvelope, keepCard: (StoryActorStateCard) -> Boolean,
    permits: (StoryActorStateCard?, StoryFieldAcl) -> Boolean,
): StoryStateBoardEnvelope {
    fun StoryBoardPartition.filtered(card: StoryActorStateCard?) = copy(
        board = this.board.copy(fields = this.board.fields.filter { permits(card, acl(it.key)) }),
    )
    return board.copy(
        shared = board.shared.filtered(null),
        cards = board.cards.filter(keepCard).map { it.withPartition(it.toPartition().filtered(it)) },
    )
}

private val stateWriteTools = setOf("state_define", "state_update", "state_remove")
private const val PLAN_TOOL = "propose_next_speakers"
private const val SETTLEMENT_TOOL = "submit_host_settlement"
private const val MAX_NARRATION_CUE_CODE_POINTS = 240
private val planningTools = setOf("roll_dice", "set_actor_presence", PLAN_TOOL)
private val worldSettlementTools = stateWriteTools + "set_actor_presence"
private val settlementActions = worldSettlementTools + "propose_player_choices"
private val planStepFields = setOf("participant_id", "audience", "visible_to")
private val diceInteger = Regex("[0-9]+")
private val splitDiceInteger = Regex("[0-9][\\s\\p{Z}]+[0-9]")

internal fun JsonElement.exposesPrivateText(guard: StoryWorldSettlement): Boolean =
    containsPrivateText(guard) || guard.repeatsPrivateText(textValues().joinToString(" "))

private fun JsonElement.textValues(): Sequence<String> = when (this) {
    is JsonObject -> values.asSequence().flatMap { it.textValues() }
    is JsonArray -> asSequence().flatMap { it.textValues() }
    is JsonPrimitive -> if (this == JsonNull) emptySequence() else sequenceOf(content)
}

private fun JsonElement.containsPrivateText(settlement: StoryWorldSettlement): Boolean = when (this) {
    is JsonObject -> any { (key, value) -> settlement.repeatsPrivateText(key) || value.containsPrivateText(settlement) }
    is JsonArray -> any { it.containsPrivateText(settlement) }
    is JsonPrimitive -> this != JsonNull && settlement.repeatsPrivateText(content)
}
