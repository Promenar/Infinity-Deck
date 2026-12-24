package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.remote.protocol.ProtocolToolFunction
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateOperation
import com.promenar.infinity.data.state.StateInputException
import com.promenar.infinity.data.state.StateValueNormalizer
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryCastProposalKind
import com.promenar.infinity.data.story.catalog.StoryCastProposalPayload
import com.promenar.infinity.data.story.catalog.StoryCastProfileFieldChange
import com.promenar.infinity.data.story.catalog.StoryProfilePatchMode
import com.promenar.infinity.data.story.catalog.STORY_CAST_PROFILE_PATCH_FIELDS
import com.promenar.infinity.data.story.catalog.storySoulProfileToolFields
import com.promenar.infinity.data.story.catalog.previewStoryCastProfileChanges
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryNarrativeStyle
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPurpose
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.StoryStudioTriggerMode
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.catalog.effectiveExpressionMoods
import com.promenar.infinity.data.story.catalog.parseStoryStateRule
import com.promenar.infinity.data.story.relation.*
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storyDisplayName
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

internal data class StoryLibraryCandidate(val id: String, val name: String, val summary: String)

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
    val relationEdges: List<StoryRelationEdge> = emptyList(),
    val studioTriggerMode: StoryStudioTriggerMode = StoryStudioTriggerMode.MANUAL_ONLY,
    val boundScenes: List<SessionSceneAssetEntity> = emptyList(),
    val activeSceneBindingId: String? = null,
    val isDirectorParticipation: Boolean = false,
    val narrativeStyle: StoryNarrativeStyle = StoryNarrativeStyle.RPG_DIALOGUE,
    val sceneCastMap: Map<String, List<String>> = emptyMap(),
    val hostCastProposalsEnabled: Boolean = false,
    val libraryCandidates: List<StoryLibraryCandidate> = emptyList(),
    val activeSceneViewId: String? = null,
) {
    val availableExpressionMoods: Set<String> = if (actor.kind == "GM") emptySet()
        else actor.effectiveExpressionMoods().filterTo(linkedSetOf()) { it != StoryMood.NEUTRAL.key && StoryMood.fromKey(it) != null }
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
    val canProposeCastChange: Boolean = crossLaneHostSettlement && hostCastProposalsEnabled
    val canSuggestStageMedia = crossLaneHostSettlement && studioTriggerMode == StoryStudioTriggerMode.HOST_SUGGEST
    val canSetActiveScene = crossLaneHostSettlement && boundScenes.any { it.sessionId == actor.sessionId }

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
    var planSkipPresentReason: String? = null
    var unsafeSettlementOutput = false
    var narrationCue = ""
    var ruleReceiptRequired = false
    var rulePublicSummary = ""
    var ruleGmSummary = ""
    val relationUpdates = mutableListOf<StoryRelationUpdate>()
    val explicitlyEditedFields = mutableSetOf<String>()
    var expressionMood: String? = null
    var quickChoices: List<StoryQuickChoice> = emptyList()
    var mediaSuggestion: StoryMediaSuggestionPayload? = null
    val castProposals: MutableList<StoryCastProposalPayload> = mutableListOf()
    var activeSceneBindingId: String? = null
    var activeSceneViewId: String? = null
    val presenceChanges: MutableList<StoryPendingPresenceChange> = mutableListOf()

    fun settlementSnapshot() = StoryToolBuffer(board).also { it.applySettlement(this) }

    fun applySettlement(snapshot: StoryToolBuffer) {
        board = snapshot.board
        quickChoices = snapshot.quickChoices
        mediaSuggestion = snapshot.mediaSuggestion
        castProposals.clear()
        castProposals.addAll(snapshot.castProposals)
        activeSceneBindingId = snapshot.activeSceneBindingId
        activeSceneViewId = snapshot.activeSceneViewId
        narrationCue = snapshot.narrationCue
        ruleReceiptRequired = snapshot.ruleReceiptRequired
        rulePublicSummary = snapshot.rulePublicSummary
        ruleGmSummary = snapshot.ruleGmSummary
        relationUpdates.clear()
        relationUpdates.addAll(snapshot.relationUpdates)
        explicitlyEditedFields.clear()
        explicitlyEditedFields.addAll(snapshot.explicitlyEditedFields)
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
    PRESENT_INTERACTION_UNSCHEDULED("公开互动需要安排回应席位或提供具体的跳过理由"),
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

internal class StoryToolValidation(val code: StoryToolCode, val fieldPath: String, hint: String = code.reason) :
    IllegalArgumentException(hint)

internal data class StorySettlementCounts(val accepted: Int, val dropped: Int)

internal data class StoryToolReceipt(
    val outcome: StoryToolOutcome,
    val body: String,
    val code: StoryToolCode = StoryToolCode.OK,
    val fieldPath: String? = null,
    val terminal: Boolean = false,
    val settlementCounts: StorySettlementCounts? = null,
    val blocksSettlementFallback: Boolean = false,
) {
    val ok: Boolean get() = outcome == StoryToolOutcome.ACCEPTED
    val canDropFromSettlement: Boolean get() = !blocksSettlementFallback && code in recoverableSettlementCodes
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
            relationTool.takeIf { context.crossLaneHostSettlement || context.worldSettlement != null },
            ruleUpsertTool.takeIf { context.crossLaneHostSettlement },
            ruleRemoveTool.takeIf { context.crossLaneHostSettlement },
            choicesTool.takeIf { context.isGm && context.audience == null && context.quickChoicesEnabled && !context.isDirectorParticipation &&
                context.hostStage != StoryHostStage.PLANNING },
            context.remainingReplies.takeIf { context.canPropose && it > 0 }?.let { planTool(it, context.cast.activeCharacterSeats()) },
            presenceTool.takeIf { context.canManagePresence },
            readPresenceTool.takeIf { context.isGm && context.audience != null },
            context.availableExpressionMoods.takeIf { it.isNotEmpty() }?.let(::expressionTool),
            mediaSuggestionTool.takeIf { context.canSuggestStageMedia },
            castProposalTool.takeIf { context.canProposeCastChange },
            activeSceneTool.takeIf { context.canSetActiveScene },
            if (context.crossLaneHostSettlement) settlementTool(context) else null,
        )).filter { tool ->
            val name = tool.function.name
            when {
                context.worldSettlement != null -> name in worldSettlementTools
                context.hostStage == StoryHostStage.PLANNING -> name in planningTools
                context.hostStage == StoryHostStage.SETTLEMENT ->
                    name in settlementActions || name in studioSettlementActions || name in castSettlementActions || name == SETTLEMENT_TOOL ||
                        (context.crossLaneHostSettlement && name == "state_get")
                !context.isGm && context.hasGm && !context.allowSelfStateWrite -> name !in stateWriteTools
                else -> true
            }
        }

    internal fun execute(
        context: StoryToolContext, buffer: StoryToolBuffer, call: ProtocolToolCall, callKey: String = call.id,
        allowPartialSettlement: Boolean = false,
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
            val allowPartial = allowPartialSettlement && context.crossLaneHostSettlement
            if (call.name == SETTLEMENT_TOOL) return submitSettlement(context, buffer, args, allowPartial)
            if (context.publicEffectGuard?.let { args.exposesPrivateText(it) } == true) {
                buffer.unsafeSettlementOutput = true
                return rejected(StoryToolCode.PRIVATE_WORLD_TEXT)
            }
            executeAction(context, buffer, call.name, args, callKey, allowPartial)
        } catch (invalid: StoryToolValidation) {
            if (isPlan) rejectPlan(context, buffer, invalid.code, invalid.fieldPath)
            else rejected(invalid.code, invalid.fieldPath, reason = invalid.message ?: invalid.code.reason)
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
        allowPartialSettlement: Boolean = false,
    ): List<StoryToolReceipt> {
        if (ctx.hostStage == StoryHostStage.PLANNING && calls.count { it.name == PLAN_TOOL } > 1) {
            val error = rejectPlan(ctx, buffer, StoryToolCode.MULTIPLE_PLANS, "/steps")
            return calls.map { if (it.name == PLAN_TOOL) error else error.copy(outcome = StoryToolOutcome.SKIPPED) }
        }
        if (ctx.hostStage == StoryHostStage.SETTLEMENT) {
            if (calls.none { it.name == SETTLEMENT_TOOL }) {
                return executeLegacySettlement(ctx, buffer, calls, allowPartialSettlement && ctx.crossLaneHostSettlement)
            }
            if (calls.size > 1) return calls.map { rejected(StoryToolCode.MULTIPLE_SETTLEMENTS, "/actions") }
        }
        var terminal = false
        return calls.map { call ->
            currentCoroutineContext().ensureActive()
            if (terminal) skipped(StoryToolCode.STAGE_TERMINATED)
            else execute(ctx, buffer, call, "$round:${call.id}", allowPartialSettlement).also { terminal = it.terminal }
        }
    }

    private suspend fun executeLegacySettlement(
        ctx: StoryToolContext, buffer: StoryToolBuffer, calls: List<ProtocolToolCall>, allowPartial: Boolean,
    ): List<StoryToolReceipt> {
        fun rejectBatch(index: Int, failure: StoryToolReceipt): List<StoryToolReceipt> {
            val data = Json.parseToJsonElement(failure.body).jsonObject
            val indexed = failure.copy(body = buildJsonObject {
                data.forEach { (key, value) -> put(key, value) }
                put("action_index", index)
                put("field_path", failure.fieldPath.orEmpty())
            }.toString())
            return calls.indices.map { if (it == index) indexed else skipped(StoryToolCode.BATCH_REJECTED) }
        }

        ctx.publicEffectGuard?.let { guard ->
            val arguments = mutableListOf<JsonElement>()
            for ((index, call) in calls.withIndex()) {
                currentCoroutineContext().ensureActive()
                val parsed = if (call.arguments.length <= STORY_MAX_TOOL_ARGUMENTS) {
                    runCatching { Json.parseToJsonElement(call.arguments) }.getOrNull()
                } else null
                if (guard.repeatsPrivateText(call.name) || guard.repeatsPrivateText(call.id) ||
                    guard.repeatsPrivateText(call.arguments) || parsed?.exposesPrivateText(guard) == true
                ) {
                    buffer.unsafeSettlementOutput = true
                    return rejectBatch(index, rejected(StoryToolCode.PRIVATE_WORLD_TEXT))
                }
                parsed?.let(arguments::add)
            }
            if (arguments.isNotEmpty() && JsonArray(arguments).exposesPrivateText(guard)) {
                buffer.unsafeSettlementOutput = true
                return rejectBatch(0, rejected(StoryToolCode.PRIVATE_WORLD_TEXT))
            }
        }

        val snapshot = buffer.settlementSnapshot()
        val receipts = mutableListOf<StoryToolReceipt>()
        for ((index, call) in calls.withIndex()) {
            currentCoroutineContext().ensureActive()
            val result = execute(ctx, snapshot, call, allowPartialSettlement = allowPartial)
            if (!result.ok && (!allowPartial || !result.canDropFromSettlement)) {
                buffer.unsafeSettlementOutput = buffer.unsafeSettlementOutput || snapshot.unsafeSettlementOutput
                return rejectBatch(index, result)
            }
            receipts += result
        }

        val acceptedActions = calls.indices.filter {
            (calls[it].name in settlementActions || calls[it].name in studioSettlementActions ||
                calls[it].name in castSettlementActions) && receipts[it].ok
        }
        val firstFailure = receipts.indexOfFirst { !it.ok }
        if (firstFailure >= 0 && acceptedActions.isEmpty()) return rejectBatch(firstFailure, receipts[firstFailure])
        buffer.applySettlement(snapshot)
        if (firstFailure >= 0) {
            val terminal = acceptedActions.last()
            receipts[terminal] = receipts[terminal].withSettlementCounts(
                acceptedActions.size, receipts.count { !it.ok },
            )
        } else if (acceptedActions.isNotEmpty()) {
            receipts[receipts.lastIndex] = receipts.last().copy(terminal = true)
        }
        return receipts
    }

    private fun executeAction(
        ctx: StoryToolContext, buffer: StoryToolBuffer, name: String, rawArgs: JsonObject, callKey: String,
        allowPartial: Boolean,
    ): StoryToolReceipt = try {
        val args = normalizeSettlementArguments(name, rawArgs)
        when (name) {
            "propose_player_choices" -> choices(buffer, args)
            "propose_stage_media" -> suggestMedia(ctx, buffer, args)
            "propose_cast_change" -> proposeCastChange(ctx, buffer, args)
            "set_active_scene" -> setActiveScene(ctx, buffer, args)
            "roll_dice" -> roll(ctx, buffer, callKey, args)
            PLAN_TOOL -> plan(ctx, buffer, args)
            "set_actor_presence" -> presence(ctx, buffer, args, allowPartial)
            "get_actor_presence" -> readPresence(ctx, args)
            "set_expression" -> expression(ctx, buffer, args)
            "relation_update" -> relations(ctx, buffer, args)
            "rule_upsert" -> upsertRule(ctx, buffer, args)
            "rule_remove" -> removeRule(ctx, buffer, args)
            else -> state(ctx, buffer, name, args, allowPartial)
        }
    } catch (invalid: StateInputException) {
        invalidState(invalid)
    }

    private fun submitSettlement(
        ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject, allowPartial: Boolean,
    ): StoryToolReceipt {
        val guard = ctx.publicEffectGuard
        if (guard != null && args.exposesPrivateText(guard)) {
            buffer.unsafeSettlementOutput = true
            if (args["narration_cue"]?.exposesPrivateText(guard) == true) {
                return rejected(StoryToolCode.PRIVATE_WORLD_TEXT, "/narration_cue")
            }
            val index = (args["actions"] as? JsonArray)?.indexOfFirst { it.exposesPrivateText(guard) }?.takeIf { it >= 0 }
            return rejected(StoryToolCode.PRIVATE_WORLD_TEXT, index?.let { "/actions/$it" } ?: "/actions", index)
        }
        args.onlyFields("", "actions", "narration_cue")
        val actions = args.arrayAt("actions")
        if (actions.size > STORY_MAX_TOOLS_PER_ROUND) return rejected(StoryToolCode.ACTION_LIMIT_EXCEEDED, "/actions")

        var firstFailure: StoryToolReceipt? = null
        val snapshot = buffer.settlementSnapshot()
        snapshot.narrationCue = try {
            narrationCue(args)
        } catch (invalid: StoryToolValidation) {
            val failure = rejected(invalid.code, invalid.fieldPath, reason = invalid.message.orEmpty())
            if (!allowPartial) return failure
            firstFailure = failure
            ""
        }
        val available = settlementActionTools(ctx).mapTo(hashSetOf()) { it.function.name }
        var accepted = 0
        for ((index, element) in actions.withIndex()) {
            val result = executeBundledAction(ctx, snapshot, element, index, available, allowPartial)
            if (result.ok) {
                accepted++
            } else {
                if (!allowPartial || !result.canDropFromSettlement) {
                    buffer.unsafeSettlementOutput = buffer.unsafeSettlementOutput || snapshot.unsafeSettlementOutput
                    return result
                }
                if (firstFailure == null) firstFailure = result
            }
        }
        if (firstFailure != null && accepted == 0) return firstFailure
        buffer.applySettlement(snapshot)
        val data = buildJsonObject {
            put("accepted_actions", accepted)
            buffer.mediaSuggestion?.let {
                put("media_suggestion", "已附带舞台媒体建议，等待用户手动确认。")
            }
            if (buffer.castProposals.isNotEmpty()) {
                put("cast_proposals_count", buffer.castProposals.size)
                put("cast_proposals_notice", "已附带角色变动提案，等待用户手动确认。")
            }
            buffer.activeSceneBindingId?.let {
                put("active_scene_binding_id", it)
                buffer.activeSceneViewId?.let { viewId -> put("active_scene_view_id", viewId) }
                put("synced_participant_ids", JsonArray(sceneCastIds(ctx, it).map(::JsonPrimitive)))
            }
        }
        return if (firstFailure == null) {
            success(data, terminal = true)
        } else {
            success(data).withSettlementCounts(accepted, actions.size - accepted)
        }
    }

    private fun narrationCue(args: JsonObject): String {
        val rawCue = args.optionalStringAt("narration_cue").orEmpty()
        val cue = rawCue.trim()
        if (rawCue.any { it.isISOControl() || it == '\u2028' || it == '\u2029' } ||
            cue.codePointCount(0, cue.length) > MAX_NARRATION_CUE_CODE_POINTS || containsStoryPanel(cue)
        ) {
            invalidAt("/narration_cue",
                "请填写不超过 $MAX_NARRATION_CUE_CODE_POINTS 字的单行公开描写提示，或省略该字段。")
        }
        return cue
    }

    private fun executeBundledAction(
        ctx: StoryToolContext, snapshot: StoryToolBuffer, element: JsonElement, index: Int,
        available: Set<String>, allowPartial: Boolean,
    ): StoryToolReceipt {
        val path = "/actions/$index"
        return try {
            val action = element as? JsonObject
                ?: invalidAt("", "请提交包含 tool 和 arguments 的对象。")
            val name = action.stringAt("tool")
            val arguments = if ("arguments" in action) {
                action.onlyFields("", "tool", "arguments")
                action["arguments"] as? JsonObject ?: invalidAt("/arguments", "请将动作参数写为 JSON 对象。")
            } else JsonObject(action - "tool")
            if (name !in available) return rejected(StoryToolCode.TOOL_NOT_AVAILABLE, "$path/tool", index,
                "请选择本阶段开放的结算动作。")
            val result = try {
                executeAction(ctx, snapshot, name, arguments, "", allowPartial)
            } catch (failure: StoryToolValidation) {
                throw StoryToolValidation(failure.code, "/arguments${failure.fieldPath}", failure.message.orEmpty())
            } catch (_: IllegalArgumentException) {
                invalidAt("/arguments", "请按该动作的参数定义修正后重新提交整批动作。")
            }
            if (result.ok) result else {
                val reason = Json.parseToJsonElement(result.body).jsonObject["reason"]?.jsonPrimitive?.content
                rejected(result.code, "$path/arguments${result.fieldPath.orEmpty()}", index, reason ?: result.code.reason)
                    .copy(blocksSettlementFallback = result.blocksSettlementFallback)
            }
        } catch (failure: StoryToolValidation) {
            rejected(failure.code, path + failure.fieldPath, index, failure.message.orEmpty())
        }
    }

    private fun StoryToolReceipt.withSettlementCounts(accepted: Int, dropped: Int): StoryToolReceipt {
        val data = Json.parseToJsonElement(body).jsonObject
        return copy(terminal = true, settlementCounts = StorySettlementCounts(accepted, dropped), body = buildJsonObject {
            data.forEach { (key, value) -> put(key, value) }
            put("accepted_actions", accepted)
            put("dropped_actions", dropped)
        }.toString())
    }

    private fun relationActor(ctx: StoryToolContext, raw: String): String {
        if (raw == "PLAYER") return raw
        val cast = ctx.cast.filter { it.kind == "CHARACTER" && !it.snapshot().retired }
        return cast.singleOrNull { it.id == raw }?.id ?: cast.singleOrNull { it.displayName == raw }?.id
            ?: invalidAt("", "关系参与者须为 PLAYER、有效席位 ID 或唯一角色名。")
    }

    private fun relations(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.onlyFields("", "upsert", "remove")
        fun items(key: String) = if (key !in args) emptyList() else args.objectListAt(key) { item, _ -> item }
        val upsert = items("upsert").map { item ->
            item.onlyFields("", "from_id", "to_id", "label", "attitude", "note", "visibility")
            val attitude = item.integer("attitude") ?: invalidAt("/upsert", "关系须提供态度数值。")
            if (attitude !in -100L..100L) invalidAt("/upsert", "态度须在 -100..100。")
            val edge = StoryRelationEdge(relationActor(ctx, item.stringAt("from_id")), relationActor(ctx, item.stringAt("to_id")),
                item.stringAt("label"), attitude.toInt(), item.optionalStringAt("note"),
                item.optionalStringAt("visibility")?.let(StoryStateFieldVisibility::valueOf) ?: StoryStateFieldVisibility.PUBLIC).normalized()
            if (ctx.worldSettlement != null && edge.visibility != StoryStateFieldVisibility.PUBLIC) {
                throw StoryToolValidation(StoryToolCode.STATE_UNAVAILABLE, "/upsert", "世界结算仅允许 PUBLIC 关系。")
            }
            edge
        }
        val remove = items("remove").map { item ->
            item.onlyFields("", "from_id", "to_id")
            StoryRelationKey(relationActor(ctx, item.stringAt("from_id")), relationActor(ctx, item.stringAt("to_id"))).also {
                require(it.fromId != it.toId)
            }
        }
        require(upsert.isNotEmpty() || remove.isNotEmpty())
        if (ctx.worldSettlement != null) {
            val previous = ctx.relationEdges.associateBy { it.fromId to it.toId }.toMutableMap()
            for (update in buffer.relationUpdates) {
                update.remove.forEach { previous.remove(it.fromId to it.toId) }
                update.upsert.forEach { previous[it.fromId to it.toId] = it }
            }
            val touched = upsert.map { it.fromId to it.toId } + remove.map { it.fromId to it.toId }
            if (touched.any { key -> previous[key]?.visibility?.let { it != StoryStateFieldVisibility.PUBLIC } == true }) {
                return stateUnavailable("/remove")
            }
        }
        buffer.relationUpdates += StoryRelationUpdate(upsert, remove)
        return success(buildJsonObject { put("upserted", upsert.size); put("removed", remove.size) })
    }

    private fun upsertRule(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        if (!ctx.crossLaneHostSettlement) return stateUnavailable("/target")
        val rule = parseStoryStateRule(args) { ref ->
            ref.onlyFields("", "target", "key", "field_id")
            val raw = ref.stringAt("target")
            when (raw) {
                "shared" -> StoryStateTarget.Shared
                "PLAYER" -> StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
                else -> StoryStateTarget.Card(buffer.board.cards.singleOrNull { it.id == raw }?.ownerId ?: relationActor(ctx, raw))
            }
        }
        buffer.board = try { StoryStateRuleEngine.addOrUpdateRule(buffer.board, rule) } catch (_: IllegalArgumentException) {
            invalidAt("/target", "规则须满足目标与源字段类型、目标受众包含于源受众、无环无级联和容量限制。")
        }
        return success(buildJsonObject { put("rule_id", rule.id) })
    }

    private fun removeRule(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.onlyFields("", "rule_id")
        val id = args.stringAt("rule_id")
        if (!ctx.crossLaneHostSettlement || buffer.board.rules.none { it.id == id }) return stateUnavailable("/rule_id")
        buffer.board = StoryStateRuleEngine.removeRule(buffer.board, id)
        return success(buildJsonObject { put("rule_id", id) })
    }

    private fun resolveScene(ctx: StoryToolContext, supplied: String): SessionSceneAssetEntity {
        val scenes = ctx.boundScenes.filter { it.sessionId == ctx.actor.sessionId }
        return scenes.firstOrNull { it.id == supplied } ?: scenes.singleOrNull { it.name == supplied }
            ?: invalidAt("/scene_id", "请使用当前房间已绑定的场景 ID 或唯一精确名称。")
    }

    private fun setActiveScene(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.onlyFields("", "scene_id", "view_id")
        val scene = resolveScene(ctx, args.stringAt("scene_id"))
        val view = args.optionalStringAt("view_id")?.trim()
        if (view != null && !scene.manifest().supportsView(view)) {
            invalidAt("/view_id", "请选择该场景的视角 ID 或 default。")
        }
        buffer.activeSceneBindingId = scene.id
        buffer.activeSceneViewId = view
        val synced = sceneCastIds(ctx, scene.id)
        if (synced.isNotEmpty()) {
            val characters = ctx.cast.activeCharacterSeats()
            val characterIds = characters.mapTo(hashSetOf()) { it.id }
            buffer.presenceChanges.removeAll { it.participantId in characterIds }
            buffer.presenceChanges += characters.map { seat ->
                StoryPendingPresenceChange(seat.id, seat.displayName, seat.id in synced, "")
            }
        }
        return success(buildJsonObject {
            put("active_scene_binding_id", scene.id)
            view?.let { put("active_scene_view_id", it) }
            put("synced_participant_ids", JsonArray(synced.map(::JsonPrimitive)))
        })
    }

    private fun sceneCastIds(ctx: StoryToolContext, sceneId: String): Set<String> {
        if (!ctx.canManagePresence) return emptySet()
        val assigned = ctx.sceneCastMap[sceneId].orEmpty().toSet()
        return ctx.cast.activeCharacterSeats().filter { it.id in assigned }.mapTo(linkedSetOf()) { it.id }
    }

    private fun suggestMedia(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.onlyFields("", "kind", "title", "prompt", "scene_id", "participant_ids", "purpose", "scene_name")
        val kind = when (args.optionalStringAt("kind") ?: "image") {
            "image" -> StoryStageMediaKind.IMAGE
            "video" -> StoryStageMediaKind.VIDEO
            else -> invalidAt("/kind", "请填写 image 或 video。")
        }
        val purpose = when (args.optionalStringAt("purpose") ?: "illustration") {
            "illustration" -> StoryStageMediaPurpose.ILLUSTRATION
            "scene_backdrop" -> StoryStageMediaPurpose.SCENE_BACKDROP
            else -> invalidAt("/purpose", "请填写 illustration 或 scene_backdrop。")
        }
        val sceneName = if (purpose == StoryStageMediaPurpose.SCENE_BACKDROP) {
            if (kind != StoryStageMediaKind.IMAGE) invalidAt("/kind", "绘制并换景需要静态图片。")
            castProposalText(args.stringAt("scene_name"), "/scene_name", 120, singleLine = true)
        } else null
        val title = args.stringAt("title").trim()
        if (title.codePointCount(0, title.length) !in 1..24 || title.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) {
            invalidAt("/title", "请填写 1～24 字的单行标题。")
        }
        val prompt = args.stringAt("prompt").trim()
        if (prompt.codePointCount(0, prompt.length) !in 1..1200) invalidAt("/prompt", "请填写 1～1200 字的画面描述。")
        val sceneId = args.optionalStringAt("scene_id")?.let { resolveScene(ctx, it).id }
        val present = buffer.effectiveCast(ctx.cast).activeCharacterSeats().filter { it.isAvailable() }.mapTo(hashSetOf()) { it.id }
        val participantIds = if (args["participant_ids"] == null || args["participant_ids"] == JsonNull) emptyList()
            else args.arrayAt("participant_ids").mapIndexed { index, item -> item.stringAt("/participant_ids/$index") }
                .filter { it in present }.distinct()
        buffer.mediaSuggestion = StoryMediaSuggestionPayload(storyId(), kind, title, prompt,
            sceneBindingId = sceneId, participantIds = participantIds, createdAt = clock(),
            purpose = purpose, sceneName = sceneName)
        return success(buildJsonObject {
            put("message", "已附带舞台媒体建议，等待用户手动确认。")
        })
    }

    private fun proposeCastChange(ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        if (buffer.castProposals.size >= 2) {
            return rejected(StoryToolCode.ACTION_LIMIT_EXCEEDED, reason = "单回合最多提出 2 条角色变动提案。")
        }
        val action = args.stringAt("action")
        val reason = castProposalText(args.stringAt("reason"), "/reason", 160, singleLine = true)
        val now = clock()
        val active = ctx.cast.activeCharacterSeats()
        fun targetSeat(): SessionParticipantEntity {
            val supplied = args.stringAt("participant_id").trim()
            return active.firstOrNull { it.id == supplied }
                ?: StoryCharacterNameMatch(active, supplied).seat
                ?: invalidAt("/participant_id", "请选择活跃角色席位 ID 或唯一精确名称。")
        }
        val proposal = when (action) {
            "add_from_library" -> {
                args.onlyFields("", "action", "reason", "character_card_id")
                val supplied = args.stringAt("character_card_id").trim()
                val card = ctx.libraryCandidates.singleOrNull { it.id == supplied }
                    ?: ctx.libraryCandidates.singleOrNull { it.name.trim() == supplied }
                    ?: invalidAt("/character_card_id", "请选择角色库候选中的卡片 ID 或唯一精确名称。")
                if (active.any { it.characterCardId == card.id }) {
                    invalidAt("/character_card_id", "该角色卡已在当前分支活跃。")
                }
                StoryCastProposalPayload(storyId(), StoryCastProposalKind.ADD_FROM_LIBRARY, reason = reason,
                    characterCardId = card.id, actorName = card.name, description = card.summary,
                    createdAt = now, updatedAt = now)
            }
            "create_room_actor" -> {
                args.onlyFields("", "action", "reason", "actor_name", "description", "personality", "scenario", "message_examples",
                    *storySoulProfileToolFields.toTypedArray())
                val name = castProposalText(args.stringAt("actor_name"), "/actor_name", 40, singleLine = true)
                if (ctx.cast.any { (it.kind == "GM" || it.isActiveOnBranch()) &&
                        it.displayName.trim().equals(name, ignoreCase = true) }) {
                    invalidAt("/actor_name", "角色名称不能与活跃角色或主持人重名。")
                }
                val description = castProposalText(args.stringAt("description"), "/description", 1200)
                fun optionalProfile(field: String, max: Int): String {
                    val value = args.optionalStringAt(field).orEmpty().trim()
                    if (value.codePointCount(0, value.length) > max) invalidAt("/$field", "内容最多 $max 字。")
                    return value
                }
                StoryCastProposalPayload(storyId(), StoryCastProposalKind.CREATE_ROOM_ACTOR, reason = reason,
                    actorName = name, description = description, personality = optionalProfile("personality", 800),
                    scenario = optionalProfile("scenario", 800), messageExamples = optionalProfile("message_examples", 1200),
                    appearance = optionalProfile("appearance", 1200), speechStyle = optionalProfile("speech_style", 1200),
                    mannerisms = optionalProfile("mannerisms", 1200), boundaries = optionalProfile("boundaries", 1200),
                    createdAt = now, updatedAt = now)
            }
            "archive_actor" -> {
                args.onlyFields("", "action", "reason", "participant_id")
                val seat = targetSeat()
                if (buffer.effectiveCast(active).none { it.id != seat.id && it.isAvailable() }) {
                    invalidAt("/participant_id", "归档后至少需保留 1 名其他在场活跃角色。")
                }
                StoryCastProposalPayload(storyId(), StoryCastProposalKind.ARCHIVE_ACTOR, reason = reason,
                    targetParticipantId = seat.id, actorName = seat.displayName, createdAt = now, updatedAt = now)
            }
            "update_actor_profile" -> {
                args.onlyFields("", "action", "reason", "participant_id", "profile_changes",
                    *storySoulProfileToolFields.toTypedArray())
                val seat = targetSeat()
                val directChanges = storySoulProfileToolFields.mapNotNull { field ->
                    args.optionalStringAt(field)?.let {
                        StoryCastProfileFieldChange(field, StoryProfilePatchMode.REPLACE, castProposalText(it, "/$field", 1200))
                    }
                }
                val suppliedChanges = if (args["profile_changes"] == null && directChanges.isNotEmpty()) emptyList() else {
                    if (args.arrayAt("profile_changes").size !in 1..4) {
                        invalidAt("/profile_changes", "请填写 1～4 项人设变更。")
                    }
                    args.objectListAt("profile_changes") { item, path ->
                        item.onlyFields(path, "field", "mode", "content")
                        val field = item.stringAt("field", path)
                        if (field !in STORY_CAST_PROFILE_PATCH_FIELDS) invalidAt("$path/field", "请选择支持的人设字段。")
                        val mode = when (item.stringAt("mode", path)) {
                            "append" -> StoryProfilePatchMode.APPEND
                            "replace" -> StoryProfilePatchMode.REPLACE
                            else -> invalidAt("$path/mode", "请选择 append 或 replace。")
                        }
                        StoryCastProfileFieldChange(field, mode,
                            castProposalText(item.stringAt("content", path), "$path/content", 1200))
                    }
                }
                if (directChanges.any { direct -> suppliedChanges.any { it.field == direct.field } }) {
                    invalidAt("/profile_changes", "同一灵魂字段只能使用一种填写方式。")
                }
                val changes = suppliedChanges + directChanges
                if (changes.size > 4) invalidAt("/profile_changes", "请填写 1～4 项人设变更。")
                val diffs = previewStoryCastProfileChanges(seat, changes).groupBy { it.field }
                if (diffs.values.none { it.first().before != it.last().after }) {
                    invalidAt("/profile_changes", "提案必须包含真实的人设变更。")
                }
                StoryCastProposalPayload(storyId(), StoryCastProposalKind.UPDATE_ACTOR_PROFILE, reason = reason,
                    targetParticipantId = seat.id, actorName = seat.displayName, profileChanges = changes,
                    createdAt = now, updatedAt = now)
            }
            else -> invalidAt("/action", "请选择支持的角色变动动作。")
        }
        val resolvedTexts = JsonArray(listOfNotNull(proposal.characterCardId, proposal.targetParticipantId,
            proposal.actorName, proposal.description).map(::JsonPrimitive))
        if (ctx.publicEffectGuard?.let { resolvedTexts.exposesPrivateText(it) } == true) {
            buffer.unsafeSettlementOutput = true
            return rejected(StoryToolCode.PRIVATE_WORLD_TEXT)
        }
        if (buffer.castProposals.any { existing ->
                existing.kind == proposal.kind && when (proposal.kind) {
                    StoryCastProposalKind.ADD_FROM_LIBRARY -> existing.characterCardId == proposal.characterCardId
                    StoryCastProposalKind.CREATE_ROOM_ACTOR -> existing.actorName.trim().equals(proposal.actorName.trim(), ignoreCase = true)
                    else -> existing.targetParticipantId == proposal.targetParticipantId
                }
            }) {
            invalidAt("/action", "本回合已提出相同的角色变动建议。")
        }
        buffer.castProposals += proposal
        return success(buildJsonObject { put("message", "已附带角色变动提案，等待用户手动确认。") })
    }

    private fun castProposalText(value: String, path: String, max: Int, singleLine: Boolean = false): String {
        val trimmed = value.trim()
        if (trimmed.codePointCount(0, trimmed.length) !in 1..max ||
            singleLine && value.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) {
            val line = if (singleLine) "单行" else ""
            invalidAt(path, "请填写 1～$max 字的${line}内容。")
        }
        return trimmed
    }

    private fun choices(buffer: StoryToolBuffer, args: JsonObject): StoryToolReceipt {
        args.onlyFields("", "choices")
        val choices = args.arrayAt("choices").mapIndexed { index, value ->
            val path = "/choices/$index"
            if (value is JsonObject) {
                value.onlyFields(path, "label", "intent")
                StoryQuickChoice(choiceText(value.stringAt("label", path), 24, "$path/label"),
                    choiceText(value.stringAt("intent", path), 120, "$path/intent"))
            } else {
                val text = value.stringAt(path)
                StoryQuickChoice(choiceText(text, 24, path), choiceText(text, 120, path))
            }
        }.distinctBy(StoryQuickChoice::label)
        if (choices.size !in 2..4) invalidAt("/choices", "请提供两到四条标题各异的行动建议。")
        buffer.quickChoices = choices
        return success(buildJsonObject { put("count", choices.size) })
    }

    private fun choiceText(value: String, maxCodePoints: Int, path: String): String {
        val text = value.trim()
        if (text.isEmpty() || value.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) {
            invalidAt(path, "请填写非空单行文本。")
        }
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
        args.allowOnly("expression", "mode", "dc", "skill_value", "secret", "reason")
        val rawReason = args["reason"]?.let {
            (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
                ?: invalidAt("/reason", "判定理由须为字符串或省略。")
        }
        val reason = rawReason?.trim()?.takeIf(String::isNotEmpty)
        if (rawReason?.any { it.isISOControl() || it == '\u2028' || it == '\u2029' } == true ||
            (reason?.codePointCount(0, reason.length) ?: 0) > 60) {
            invalidAt("/reason", "判定理由须为不超过 60 字的单行文本。")
        }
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
        buffer.dice += StoryPendingDice(key, JsonObject((args - "reason") +
            if (reason == null) emptyMap() else mapOf("reason" to JsonPrimitive(reason))).toString(), result.toString(), ctx.access.encode(roll.audience ?: ctx.audience))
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
        args.allowOnly("steps", "skip_present_reason")
        val skipReason = args.optionalStringAt("skip_present_reason")?.let { reason ->
            if (reason.codePointCount(0, reason.length) > MAX_SKIP_PRESENT_REASON ||
                reason.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }
            ) throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, "/skip_present_reason")
            val meaningfulText = reason.filter(Char::isLetterOrDigit).lowercase()
            reason.trim().takeUnless { meaningfulText in emptySkipPresentReasons }
        }
        val cast = buffer.effectiveCast(ctx.cast)
        val names = cast.activeCharacterSeats().groupBy { it.storyDisplayName }
        val seatIds = cast.mapTo(hashSetOf()) { it.id }
        val steps = args["steps"] as? JsonArray ?: throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, "/steps")
        if (steps.size > ctx.remainingReplies) throw StoryToolValidation(StoryToolCode.STEP_LIMIT_EXCEEDED, "/steps")
        val parsed = steps.mapIndexed { index, element ->
            val path = "/steps/$index"
            val step = (element as? JsonObject)?.takeIf { it.keys.all { key -> key in planStepFields } }
                ?: throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, path)
            val participant = (step["participant_id"] as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
                ?: throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, "$path/participant_id")
            val id = if (participant == NARRATOR_STEP || participant in seatIds) participant
                else names[participant]?.singleOrNull()?.id ?: participant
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
        buffer.plan = scheduler.validateGmPlan(parsed, cast, ctx.allowBackstageActions, ctx.remainingReplies)
        buffer.planSkipPresentReason = skipReason
        return success(buildJsonObject { put("accepted_steps", buffer.plan.size) }, terminal = ctx.hostStage == StoryHostStage.PLANNING)
    }

    internal fun correctPublicInteraction(interaction: StoryPublicInteraction): StoryToolReceipt {
        val names = JsonArray(interaction.candidateNames.map(::JsonPrimitive))
        return rejected(StoryToolCode.PRESENT_INTERACTION_UNSCHEDULED, "/steps",
            reason = "规划纠偏。主角刚在公开回合点名或直接说话。相关在场角色为 $names。" +
                "请重新调用 propose_next_speakers，将能回应的相关角色安排在 NARRATOR 前。" +
                "确有剧情理由跳过全部在场角色时，填写 skip_present_reason。")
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

    private fun presence(
        ctx: StoryToolContext, buffer: StoryToolBuffer, args: JsonObject, allowPartial: Boolean,
    ): StoryToolReceipt {
        if (!allowPartial) args.onlyFields("", "participant_id", "presence", "note")
        val supplied = args.stringAt("participant_id")
        val target = ctx.cast.activeCharacterSeats().find { it.id == supplied } ?: run {
            val match = StoryCharacterNameMatch(ctx.cast, supplied)
            val reason = if (match.ambiguous) {
                "角色名称重名，请填写名册中的席位 ID。"
            } else "未找到匹配的未退场角色，请核对名册中的席位 ID 或名称。"
            match.seat ?: return rejected(StoryToolCode.INVALID_ARGUMENT, "/participant_id", reason = reason)
                .copy(blocksSettlementFallback = allowPartial)
        }
        val id = target.id
        if (id != supplied && ctx.publicEffectGuard?.repeatsPrivateText(id) == true) {
            buffer.unsafeSettlementOutput = true
            return rejected(StoryToolCode.PRIVATE_WORLD_TEXT, "/participant_id")
        }
        if (allowPartial) args.onlyFields("", "participant_id", "presence", "note")
        val presence = args.stringAt("presence")
        if (presence !in setOf("PRESENT", "ABSENT")) invalidAt("/presence", "请填写 PRESENT 或 ABSENT。")
        val providedNote = args.optionalStringAt("note").orEmpty()
        if (providedNote.length > 160) invalidAt("/note", "请将暂离备注缩短至 160 字以内，或省略该字段。")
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

    private fun state(
        ctx: StoryToolContext, buffer: StoryToolBuffer, name: String, args: JsonObject, allowPartial: Boolean,
    ): StoryToolReceipt {
        fun validateFields() = when (name) {
            "state_get" -> args.allowOnly("target", "key", "field_id")
            "state_define" -> args.onlyFields("", "target", "title", "fields", "visibility")
            "state_update" -> args.onlyFields("", "target", "operations")
            else -> args.onlyFields("", "target", "key")
        }
        if (!allowPartial) validateFields()
        val board = buffer.board
        val writingAsCharacter = name in stateWriteTools && !ctx.isGm
        val supplied = args.stringAt("target")
        val target = when {
            supplied.equals("shared", ignoreCase = true) -> {
                if (writingAsCharacter && ctx.hasGm) return rejected(StoryToolCode.SHARED_BOARD_HOST_ONLY, "/target")
                StoryStateTarget.Shared
            }
            supplied.equals(STORY_PLAYER_CARD_ID, ignoreCase = true) -> {
                if (!ctx.crossLaneHostSettlement) return rejected(StoryToolCode.STATE_UNAVAILABLE, "/target")
                    .copy(blocksSettlementFallback = true)
                StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
            }
            else -> {
                val exactSeat = ctx.cast.firstOrNull { it.id == supplied }
                val exactCard = board.cards.singleOrNull {
                    it.id == supplied && ctx.permits(StoryFieldAcl(it.visibility, it.visibleTo))
                }
                val match = if (exactSeat == null && exactCard == null) StoryCharacterNameMatch(ctx.cast, supplied) else null
                val owner = exactSeat?.id ?: exactCard?.ownerId ?: match?.seat?.id
                if (writingAsCharacter && owner != ctx.actor.id) {
                    return rejected(StoryToolCode.UNAUTHORIZED_TARGET, "/target")
                }
                if (owner == null || ctx.cast.none { it.id == owner }) {
                    val reason = if (match?.ambiguous == true) {
                        "角色名称重名，请填写名册中的席位 ID。"
                    } else "未找到可用的状态目标，请核对名册中的席位 ID、角色名称或状态卡 ID。"
                    return rejected(StoryToolCode.INVALID_ARGUMENT, "/target", reason = reason)
                        .copy(blocksSettlementFallback = allowPartial)
                }
                if (match?.seat != null && ctx.publicEffectGuard?.repeatsPrivateText(owner) == true) {
                    buffer.unsafeSettlementOutput = true
                    return rejected(StoryToolCode.PRIVATE_WORLD_TEXT, "/target")
                }
                StoryStateTarget.Card(owner)
            }
        }
        val access = ctx.stateAccess
        val stageBoard = stateBoardForTools(ctx, board)
        if (allowPartial) {
            val authorizedBoard = if (name == "state_define") board else stageBoard
            settlementAclRejection(access, authorizedBoard, target, name, args)?.let { return it }
            validateFields()
        }
        val result = when (name) {
            "state_get" -> StoryStateBoardExecutor.get(
                stageBoard, access, target, args.string("key"), fieldId = args.string("field_id"),
            )
            "state_define" -> StoryStateBoardExecutor.define(
                board, access, target, args.stringAt("title"),
                args.objectListAt("fields") { field, path ->
                    field.stringAt("key", path)
                    field.stringAt("label", path)
                    field.stringAt("type", path).also {
                        if (it !in StateBoardEngine.SUPPORTED_TYPES) {
                            invalidAt("$path/type", "请填写 ${StateBoardEngine.SUPPORTED_TYPES.joinToString("、")}。")
                        }
                    }
                    field.optionalStringAt("unit", path)
                    val definition = decodeStateArgument<StateField>(field, path)
                    try {
                        StateValueNormalizer.definition(definition)
                    } catch (invalid: StateInputException) {
                        throw invalid.at("$path/value")
                    }
                },
                clock(), visibleTo = ctx.audience,
                fieldVisibility = args.optionalStringAt("visibility")?.let { value ->
                    StoryStateFieldVisibility.entries.find { it.name == value }
                        ?: invalidAt("/visibility", "请选择该目标允许的可见性枚举，或省略该字段以使用默认值。")
                }
                    ?: target.defaultFieldVisibility().takeIf {
                        ctx.crossLaneHostSettlement || (!ctx.isGm && ctx.audience == null) ||
                            (ctx.audience != null && target is StoryStateTarget.Card &&
                                ctx.cast.any { it.id == target.participantId && it.kind == "CHARACTER" })
                    },
            )
            "state_update" -> updateState(ctx, board, target, args.objectListAt("operations") { operation, path ->
                operation.stringAt("key", path)
                operation.stringAt("op", path)
                decodeStateArgument<StateOperation>(operation, path)
            })
            else -> StoryStateBoardExecutor.remove(board, access, target, args.stringAt("key"), visibleTo = ctx.audience)
        }
        val projected = when (result) {
            is StoryStateResult.Rejected -> {
                val path = when (name) {
                    "state_define" -> "/fields"
                    "state_update" -> "/operations"
                    "state_remove" -> "/key"
                    else -> "/target"
                }
                return stateUnavailable(path)
            }
            is StoryStateResult.Read -> result.partition
            is StoryStateResult.Changed -> {
                if (ctx.crossLaneHostSettlement) {
                    fun partition(envelope: StoryStateBoardEnvelope) = when (target) {
                        StoryStateTarget.Shared -> envelope.shared
                        is StoryStateTarget.Card -> envelope.cards.singleOrNull { it.ownerId == target.participantId || it.id == target.participantId }?.toPartition()
                    }
                    val before = partition(buffer.board)
                    val after = partition(result.envelope)
                    val inputKeys = when (name) {
                        "state_define" -> (args["fields"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.get("key")?.jsonPrimitive?.content }
                        "state_update" -> (args["operations"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.get("key")?.jsonPrimitive?.content }
                        else -> listOf(args.stringAt("key"))
                    }
                    for (part in listOfNotNull(before, after)) for (field in part.board.fields) {
                        val keys = listOf(field.key, part.displayKey(field.key), part.stableId(field.key))
                        if (keys.any { it in inputKeys } || before?.board?.fields?.find { it.key == field.key } != after?.board?.fields?.find { it.key == field.key }) {
                            keys.forEach { buffer.explicitlyEditedFields += StoryStateRuleEngine.skipKey(target, it) }
                        }
                    }
                    inputKeys.forEach { buffer.explicitlyEditedFields += StoryStateRuleEngine.skipKey(target, it) }
                }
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

    private fun settlementAclRejection(
        access: StoryStateAccess, authorizedBoard: StoryStateBoardEnvelope,
        target: StoryStateTarget, name: String, args: JsonObject,
    ): StoryToolReceipt? {
        if (name == "state_define") {
            val visibility = (args["visibility"] as? JsonPrimitive)?.takeIf { it.isString }
                ?.let { value -> StoryStateFieldVisibility.entries.find { it.name == value.content } }
            if (visibility != null && target.fieldAcl(visibility) == null) {
                return stateUnavailable("/visibility", blocksFallback = true)
            }
        }
        if (StoryStateBoardExecutor.get(authorizedBoard, access, target) !is StoryStateResult.Read) {
            return stateUnavailable("/target", blocksFallback = true)
        }
        // 只根据授权投影判断可达性。缺失键与隐藏键共用同一阻断回执，避免通过提交结果推断私密字段。
        val keys = when (name) {
            "state_update" -> (args["operations"] as? JsonArray).orEmpty().mapIndexedNotNull { index, entry ->
                (entry as? JsonObject)?.get("key").stringValueOrNull()?.let { "/operations/$index/key" to it }
            }
            "state_remove", "state_get" -> listOfNotNull(args["key"].stringValueOrNull()?.let { "/key" to it })
            else -> emptyList()
        }
        val unresolved = keys.firstOrNull { (_, key) ->
            StoryStateBoardExecutor.get(authorizedBoard, access, target, key) !is StoryStateResult.Read
        }
        if (unresolved != null) return stateUnavailable(unresolved.first, blocksFallback = true)
        val fieldId = args["field_id"].stringValueOrNull()
        if (name == "state_get" && fieldId != null &&
            StoryStateBoardExecutor.get(authorizedBoard, access, target, fieldId = fieldId) !is StoryStateResult.Read
        ) return stateUnavailable("/field_id", blocksFallback = true)
        return null
    }

    private fun JsonElement?.stringValueOrNull(): String? =
        (this as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content

    private fun stateUnavailable(path: String, blocksFallback: Boolean = false) =
        rejected(StoryToolCode.STATE_UNAVAILABLE, path,
            reason = "请核对目标、字段、操作类型及当前阶段的写入权限。")
            .copy(blocksSettlementFallback = blocksFallback)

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
                "reason":{"type":"string","maxLength":60,"description":"可选的单行判定理由，按 Unicode 码点最多 60 字，空白视为省略。"},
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
                "visibility":{"type":["string","null"],"enum":["PUBLIC","PLAYER_PRIVATE","ACTOR_PLAYER","ACTOR_SECRET","GM_ONLY",null],"description":"shared 仅支持 PUBLIC。PLAYER 默认 PLAYER_PRIVATE，也可设为 GM_ONLY。角色卡默认 ACTOR_PLAYER（主角、该角色与主持可见，其他角色和旁白不可见），也可设 ACTOR_SECRET（该角色与主持可见）、PUBLIC（全员外在可见）或 GM_ONLY（仅主持可见）。"},
                "fields":{"type":"array","items":{"type":"object","properties":{
                    "key":{"type":"string","description":"以小写字母开头，使用小写字母、数字和下划线标识字段。"},
                    "label":{"type":"string"},
                    "type":{"type":"string","enum":${JsonArray(StateBoardEngine.SUPPORTED_TYPES.map(::JsonPrimitive))}},
                    "value":{"description":"text 为字符串，number 为数值，meter 为含数值 current 和 max 的对象，list 为字符串数组，inventory 为物品数组，clock 为 {current,max,status,deadline?,on_trigger?}，status 支持 ${StateBoardEngine.CLOCK_STATUSES.joinToString("/")}。"},
                    "unit":{"type":["string","null"]}
                },"required":["key","label","type"],"additionalProperties":false}}
            }""", "target", "title", "fields"),
        tool("state_update", "按状态字段 ID 或键更新已有字段。",
            """{
                "target":{"type":"string","description":"公共状态板填写 shared，主角卡填写 PLAYER，角色卡填写席位 participant_id 或当前状态卡 ID。"},
                "operations":{"type":"array","items":{"type":"object","properties":{
                    "key":{"type":"string","description":"已有字段的 ID 或键。"},
                    "op":{"type":"string","enum":${JsonArray(storyStateUpdateOps.map(::JsonPrimitive))},
                        "description":"set 赋值，add 为 increment 别名，可增减 number、meter 或 clock；append／remove 增删 list 或 inventory 项；clear 清空。"},
                    "value":{"description":"按字段类型和操作填写新值、数值增量或清单项。"}
                },"required":["key","op"],"additionalProperties":false}}
            }""", "target", "operations"),
        tool("state_remove", "删除指定状态字段。", """{"target":{"type":"string"},"key":{"type":"string"}}""", "target", "key"),
    )
    private val relationTool = tool("relation_update", "更新有向双向关系快照，反向边独立；态度 -100..100。世界结算仅允许 PUBLIC。",
        """{"upsert":{"type":"array","items":{"type":"object","properties":{
            "from_id":{"type":"string"},"to_id":{"type":"string"},"label":{"type":"string"},"attitude":{"type":"integer","minimum":-100,"maximum":100},
            "note":{"type":"string"},"visibility":{"type":"string","enum":${JsonArray(StoryStateFieldVisibility.entries.map { JsonPrimitive(it.name) })}}
        },"required":["from_id","to_id","label","attitude"],"additionalProperties":false}},
        "remove":{"type":"array","items":{"type":"object","properties":{"from_id":{"type":"string"},"to_id":{"type":"string"}},"required":["from_id","to_id"],"additionalProperties":false}}}""")
    private val ruleUpsertTool = tool("rule_upsert", "常规幕后结算增改声明式微规则；受众不可扩张，无环无级联，最多 20 条。",
        storyRuleProperties.toString(), "id", "name", "kind", "target")
    private val ruleRemoveTool = tool("rule_remove", "常规幕后结算删除已有微规则。", """{"rule_id":{"type":"string"}}""", "rule_id")

    private val choicesTool = tool("propose_player_choices", "为玩家提供两到四条可选行动。使用短标题和贴合剧情的一句主角行动意图。",
        """{"choices":{"type":"array","minItems":2,"maxItems":4,"items":{"type":"object","properties":{
            "label":{"type":"string","maxLength":24,"description":"单行短标题"},
            "intent":{"type":"string","maxLength":120,"description":"单行具体主角行动意图"}
        },"required":["label","intent"],"additionalProperties":false}}}""", "choices")

    private fun planTool(remaining: Int, characters: List<SessionParticipantEntity>): ProtocolTool {
        val seats = characters.joinToString("；") { seat ->
            val name = seat.storyDisplayName.replace(Regex("""[\p{Cc}\p{Zl}\p{Zp}]"""), " ")
            val presence = if (seat.isAvailable()) "在场" else "暂离，须先 set_actor_presence 设为 PRESENT"
            "${seat.id} = $name（$presence）"
        }
        val participant = buildJsonObject {
            put("type", "string")
            put("enum", JsonArray((listOf(NARRATOR_STEP) + characters.map { it.id }).map(::JsonPrimitive)))
            put("description", listOf("NARRATOR = 公开旁白", seats).filter(String::isNotEmpty).joinToString("；"))
        }
        return tool(PLAN_TOOL,
            "一次提交有序且非空的接力计划。旁白使用 NARRATOR 且只能公开。私聊须列出发言席位及所有授权主体。",
            """{
                "steps":{"type":"array","minItems":1,"maxItems":$remaining,"items":{"type":"object","properties":{
                    "participant_id":$participant,
                    "audience":{"type":"string","enum":["PUBLIC","PRIVATE","WHISPER"]},
                    "visible_to":{"type":["array","null"],"description":"公开时省略、填 null 或空数组。私聊时须填写受众。","items":{"type":"string"}}
                },"required":["participant_id","audience"],"additionalProperties":false}},
                "skip_present_reason":{"type":"string","maxLength":$MAX_SKIP_PRESENT_REASON,"description":"跳过全部在场角色时填写具体剧情理由。"}
            }""", "steps")
    }

    private val readPresenceTool = tool("get_actor_presence", "查看已知角色席位的在场状态。",
        """{"name":{"type":"string"}}""", "name")

    private val presenceTool = tool("set_actor_presence",
        "设置角色首次入场、暂离或回归（PRESENT / ABSENT），暂离时可提供公开去向。" +
            "已开放 propose_next_speakers 时，设为 PRESENT 后可在同回合调用该工具安排其发言。",
        """{"participant_id":{"type":"string"},"presence":{"type":"string","enum":["PRESENT","ABSENT"]},"note":{"type":["string","null"],"maxLength":160}}""",
        "participant_id", "presence",
    )

    private val mediaSuggestionTool = tool(
        "propose_stage_media", "提出供用户手动确认的舞台媒体建议。", """{
            "kind":{"type":"string","enum":["image","video"],"default":"image"},
            "title":{"type":"string","minLength":1,"maxLength":24,"description":"简短单行标题"},
            "prompt":{"type":"string","minLength":1,"maxLength":1200,"description":"公开画面的具体构图与氛围"},
            "scene_id":{"type":"string","description":"当前已绑定场景 ID 或唯一精确名称"},
            "purpose":{"type":"string","enum":["illustration","scene_backdrop"],"default":"illustration"},
            "scene_name":{"type":"string","maxLength":120,"description":"绘制并换景时的新场景名称"},
            "participant_ids":{"type":"array","items":{"type":"string"}}
        }""", "title", "prompt",
    )

    private val castProposalTool = tool(
        "propose_cast_change", "提出供用户手动确认的角色变动建议，单回合最多 2 条。仅限核心人物登场、彻底退场或重大人设变化。" +
            "add_from_library 填 character_card_id；create_room_actor 填 actor_name、description；" +
            "archive_actor 填 participant_id；update_actor_profile 填 participant_id 和 profile_changes，灵魂档案字段也可直接填写并覆盖旧值。", """{
            "action":{"type":"string","enum":["add_from_library","create_room_actor","archive_actor","update_actor_profile"]},
            "reason":{"type":"string","minLength":1,"maxLength":160,"description":"单行公开剧情理由"},
            "character_card_id":{"type":"string","description":"角色库候选 ID 或唯一精确名称"},
            "participant_id":{"type":"string","description":"活跃角色席位 ID 或唯一精确名称"},
            "actor_name":{"type":"string","minLength":1,"maxLength":40,"description":"新角色单行名称"},
            "description":{"type":"string","minLength":1,"maxLength":1200,"description":"新角色简介"},
            "personality":{"type":"string","maxLength":800,"description":"新角色性格"},
            "scenario":{"type":"string","maxLength":800,"description":"新角色当前剧情情境"},
            "message_examples":{"type":"string","maxLength":1200,"description":"新角色示例台词"},
            "appearance":{"type":"string","maxLength":1200,"description":"外貌形象"},
            "speech_style":{"type":"string","maxLength":1200,"description":"语言风格与口癖"},
            "mannerisms":{"type":"string","maxLength":1200,"description":"行为习惯与小动作"},
            "boundaries":{"type":"string","maxLength":1200,"description":"行动原则与底线"},
            "profile_changes":{"type":"array","minItems":1,"maxItems":4,"items":{
                "type":"object","additionalProperties":false,"required":["field","mode","content"],
                "properties":{
                    "field":{"type":"string","enum":["description","personality","scenario","messageExamples","appearance","speech_style","mannerisms","boundaries"]},
                    "mode":{"type":"string","enum":["append","replace"]},
                    "content":{"type":"string","minLength":1,"maxLength":1200}
                }
            }}
        }""", "action", "reason",
    )

    private val activeSceneTool = tool(
        "set_active_scene", "将当前房间的已绑定场景切换为活跃场景。",
        """{"scene_id":{"type":"string","description":"当前已绑定场景 ID 或唯一精确名称"},
            "view_id":{"type":"string","description":"该场景的视角 ID，default 选择默认图"}}""", "scene_id",
    )

    private fun settlementActionTools(context: StoryToolContext): List<ProtocolTool> =
        stateTools.filter { it.function.name in stateWriteTools } + listOfNotNull(
            presenceTool, relationTool, ruleUpsertTool, ruleRemoveTool,
            choicesTool.takeIf { context.quickChoicesEnabled && !context.isDirectorParticipation },
            mediaSuggestionTool.takeIf { context.canSuggestStageMedia },
            castProposalTool.takeIf { context.canProposeCastChange },
            activeSceneTool.takeIf { context.canSetActiveScene },
        )

    private fun settlementTool(context: StoryToolContext): ProtocolTool {
        val actions = settlementActionTools(context)
        val target = buildJsonObject {
            storyRuleProperties.getValue("target").jsonObject.forEach { (key, value) -> put(key, value) }
            put("type", JsonArray(listOf(JsonPrimitive("string"), JsonPrimitive("object"))))
            val targets = if (context.isDirectorParticipation) "shared、席位 ID 或状态卡 ID" else "shared、PLAYER、席位 ID 或状态卡 ID"
            put("description", "state_define、state_update、state_remove 填字符串 $targets。rule_upsert 填字段引用对象 {target, key, field_id?}。")
        }
        val argumentProperties = actions.flatMap {
            Json.parseToJsonElement(it.function.parameters).jsonObject.getValue("properties").jsonObject.entries
        }.filterNot { it.key == "target" }.associate { it.key to it.value }.toMutableMap()
        argumentProperties["target"] = target
        if (context.canSuggestStageMedia) {
            // 批量动作共享参数对象，保留状态板标题及微规则的 kind 枚举。
            argumentProperties["title"] = buildJsonObject {
                put("type", "string")
                put("description", "状态板标题；舞台媒体建议标题最多 24 字。")
            }
            argumentProperties["kind"] = buildJsonObject {
                put("type", "string")
                put("enum", JsonArray(StoryStateRuleKind.entries.map { JsonPrimitive(it.name) } +
                    listOf(JsonPrimitive("image"), JsonPrimitive("video"))))
                put("description", "微规则模板类型或舞台媒体类型。")
            }
        }
        if (context.canProposeCastChange) {
            argumentProperties["participant_id"] = buildJsonObject {
                put("type", "string")
                put("description", "在场变更或角色变动提案的活跃角色席位 ID 或唯一精确名称。")
            }
        }
        val required = buildList {
            add("state_define：target、title、fields，可选 visibility")
            add("state_update: target、operations")
            add("state_remove: target、key")
            add("set_actor_presence: participant_id、presence，note 可省略")
            add("relation_update: upsert 或 remove（至少一项非空）")
            add("rule_upsert: id、name、kind、target 及对应模板参数")
            add("rule_remove: rule_id")
            if (context.quickChoicesEnabled && !context.isDirectorParticipation) add("propose_player_choices: choices")
            if (context.canSuggestStageMedia) add("propose_stage_media: title、prompt，可选 kind、scene_id、participant_ids、purpose、scene_name")
            if (context.canSetActiveScene) add("set_active_scene: scene_id，可选 view_id")
            if (context.canProposeCastChange) add("propose_cast_change: action、reason 及对应动作参数")
        }.joinToString("；")
        return tool(SETTLEMENT_TOOL, "按顺序提交幕后结算并结束阶段。空 actions 表示无变更，可附带 narration_cue 供公开旁白描写。", buildJsonObject {
            putJsonObject("narration_cue") {
                put("type", nullableStringType)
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
                            put("description", "只填写所选动作的参数。角色目标及在场变更请使用阶段名册中的席位 ID。必填字段：$required。")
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

    private fun JsonObject.onlyFields(path: String, vararg names: String) {
        if (keys.any { it !in names }) invalidAt(path, "请仅使用工具定义中的字段。")
    }

    private fun JsonObject.arrayAt(name: String): JsonArray =
        get(name) as? JsonArray ?: invalidAt("/$name", "请填写 JSON 数组。")

    private fun JsonObject.stringAt(name: String, path: String = ""): String =
        get(name).stringAt("$path/$name")

    private fun JsonElement?.stringAt(path: String): String =
        (this as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
            ?: invalidAt(path, "请填写非空字符串。")

    private fun JsonObject.optionalStringAt(name: String, path: String = ""): String? =
        get(name)?.takeUnless { it == JsonNull }?.let {
            (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
                ?: invalidAt("$path/$name", "请填写字符串或省略该字段。")
        }

    private inline fun <T> JsonObject.objectListAt(name: String, read: (JsonObject, String) -> T): List<T> =
        arrayAt(name).mapIndexed { index, element ->
            val path = "/$name/$index"
            read(element as? JsonObject ?: invalidAt(path, "请填写 JSON 对象。"), path)
        }

    private inline fun <reified T> decodeStateArgument(value: JsonObject, path: String): T = try {
        Json.decodeFromJsonElement(value)
    } catch (_: IllegalArgumentException) {
        invalidAt(path, "请按工具定义修正字段名称与类型。")
    }

    private fun invalidAt(path: String, hint: String): Nothing =
        throw StoryToolValidation(StoryToolCode.INVALID_ARGUMENT, path, hint)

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
    val projected = filterStateBoard(
        board,
        keepCard = { card ->
            when {
                card.isPlayerCard() -> canSettle && card.hasPlayerCardLock()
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
            actorId != null && card?.ownerId == actorId && ownActorSecrets && audience == null &&
                acl.isActorOwnedSecret(actorId) -> true
            actorId != null && card?.ownerId == actorId && audience.isPlayerWhisperWith(actorId) -> acl.isActorPlayer(actorId)
            actorId != null && card != null && card.ownerId != actorId && acl.isActorPlayer(card.ownerId) -> false
            else -> permits(acl)
        }
    }
    // 以可见字段判断旧主持卡是否为空，防止投影暴露隐藏字段的存在。
    return projected.copy(cards = projected.cards.filterNot { it.ownerId in gmSeatIds && it.board.fields.isEmpty() })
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

internal val stateWriteTools = setOf("state_define", "state_update", "state_remove")
internal const val PLAN_TOOL = "propose_next_speakers"
internal const val SETTLEMENT_TOOL = "submit_host_settlement"
private val nullableStringType = JsonArray(listOf(JsonPrimitive("string"), JsonPrimitive("null")))
private const val MAX_NARRATION_CUE_CODE_POINTS = 240
private const val MAX_SKIP_PRESENT_REASON = 160

private val emptySkipPresentReasons = setOf(
    "", "无", "暂无", "无理由", "不适用", "待填写", "待补充", "占位", "na", "none", "null", "tbd",
)
internal val planningTools = setOf("roll_dice", "set_actor_presence", PLAN_TOOL)
internal val worldSettlementTools = stateWriteTools + setOf("set_actor_presence", "relation_update")
internal val settlementActions = worldSettlementTools + setOf("propose_player_choices", "rule_upsert", "rule_remove")
internal val studioSettlementActions = setOf("propose_stage_media", "set_active_scene")
internal val castSettlementActions = setOf("propose_cast_change")
internal val storyStateUpdateOps = StateBoardEngine.SUPPORTED_OPS + "add"
internal val stateUpdateOps = storyStateUpdateOps
internal val hostSettlementTools = settlementActions + setOf(SETTLEMENT_TOOL, "state_get")
internal val publicCharacterTools = setOf("roll_dice", "state_get", "set_expression") + stateWriteTools
internal val privateHostTools = setOf("roll_dice", "state_get", "get_actor_presence") + stateWriteTools
internal val storyNativeStageTools = linkedMapOf(
    "planning" to planningTools, "settlement" to hostSettlementTools,
    "world_settlement" to worldSettlementTools, "public_character" to publicCharacterTools,
    "private_character" to publicCharacterTools, "private_host" to privateHostTools, "narrator" to emptySet(),
)
private val recoverableSettlementCodes = setOf(
    StoryToolCode.INVALID_ARGUMENT, StoryToolCode.INVALID_STATE_VALUE,
    StoryToolCode.TOOL_NOT_AVAILABLE, StoryToolCode.STATE_UNAVAILABLE,
)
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

internal val storyRuleProperties: JsonObject get() = buildJsonObject {
    fun type(name: String) = buildJsonObject { put("type", name) }
    fun obj(props: JsonObject, vararg required: String) = buildJsonObject {
        put("type", "object"); put("properties", props); put("additionalProperties", false)
        put("required", JsonArray(required.map(::JsonPrimitive)))
    }
    val ref = obj(buildJsonObject {
        put("target", type("string")); put("key", type("string")); put("field_id", type("string"))
    }, "target", "key")
    for (key in listOf("id", "name", "fallback_label")) put(key, type("string"))
    put("kind", buildJsonObject { put("type", "string"); put("enum", JsonArray(StoryStateRuleKind.entries.map { JsonPrimitive(it.name) })) })
    put("target", ref); put("source", ref)
    for (key in listOf("delta", "bias", "min_value", "max_value")) put(key, type("number"))
    for (key in listOf("enabled", "only_when_actor_present")) put(key, type("boolean"))
    put("bands", buildJsonObject {
        put("type", "array"); put("description", "最多 ${StoryStateRuleEngine.MAX_THRESHOLD_BANDS} 段")
        put("items", obj(buildJsonObject { put("max_inclusive", type("number")); put("label", type("string")) }, "max_inclusive", "label"))
    })
    put("terms", buildJsonObject {
        put("type", "array"); put("description", "最多 ${StoryStateRuleEngine.MAX_LINEAR_SUM_TERMS} 项")
        put("items", obj(buildJsonObject { put("source", ref); put("weight", type("number")) }, "source"))
    })
}
