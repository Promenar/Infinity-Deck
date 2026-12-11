package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import kotlinx.coroutines.CancellationException

internal enum class StoryHostEnd { PLAN_ACCEPTED, SETTLEMENT_ACCEPTED, NO_TOOLS, REPAIR_LIMIT, NO_PROGRESS, ROUND_LIMIT }

internal enum class StoryHostOutcome { PLAN_ACCEPTED, SETTLEMENT_ACCEPTED, FALLBACK_NARRATOR, FALLBACK_CHARACTER, EMPTY_SETTLEMENT, COMPLETED, STALE_RUN, FAILED, CANCELLED }

internal enum class StoryStageSuccess { COMPLETED, COMPLETED_PANEL_STRIPPED }

internal enum class StoryHostFailure {
    STAGE_PREPARATION_FAILED, STALE_RUN, EXTERNAL_EVIDENCE_STALE, FRESHNESS_CHECK_FAILED, CONTEXT_WINDOW, MODEL_REQUEST_FAILED,
    STREAM_PROTOCOL, TOOL_EXECUTION_FAILED, EMPTY_OUTPUT, ONLY_STORY_PANEL, PRIVATE_ECHO_BLOCKED,
    UNSAFE_SETTLEMENT_OUTPUT, TOOL_ROUND_LIMIT, COMMIT_FAILED, CANCELLED,
}

internal val StoryLiveStage.traceRequestLimit: Int
    get() = when (this) {
        StoryLiveStage.COMPACTION -> Int.MAX_VALUE
        StoryLiveStage.HOST_PLANNING -> STORY_HOST_REQUEST_LIMIT
        // 主持结算含世界结算，沿用发言请求上限。
        StoryLiveStage.HOST_SETTLEMENT, StoryLiveStage.CHARACTER, StoryLiveStage.NARRATOR,
        StoryLiveStage.PRIVATE_HOST, StoryLiveStage.PLAYER_INTENT_EXPANSION -> STORY_SPEECH_REQUEST_LIMIT
    }

internal class StoryExternalEvidenceStale : IllegalStateException("外部资料已变化，请重试当前回合")

/** 只接收阶段内的计数与固定枚举，原始模型和工具数据不进入诊断事件。 */
internal class StoryHostTrace(private val sessionId: String, private val stage: StoryLiveStage) {
    private var requests = 0
    private var repairs = 0
    private var failure = StoryHostFailure.STAGE_PREPARATION_FAILED
    private var freshnessFailure: StoryHostFailure? = null

    fun retry(attempt: Int, failureCode: String, delayMs: Long) {
        AppDiagnostics.record("theater.host_retry", mapOf(
            "sessionId" to sessionId, "stage" to stage.name, "attempt" to attempt,
            "failureCode" to failureCode, "delayMs" to delayMs,
        ))
    }

    fun request(round: Int, repairs: Int = 0) {
        requests = round
        this.repairs = repairs
        failure = StoryHostFailure.MODEL_REQUEST_FAILED
    }

    fun round(elapsedNanos: Long, toolCallCount: Int, completed: Boolean, textOnly: Boolean) = record("theater.host_round",
        "round" to requests, "elapsedMs" to elapsedNanos / 1_000_000, "toolCallCount" to toolCallCount,
        "completed" to completed, "textOnly" to textOnly,
    )

    fun tool(name: String, receipt: StoryToolReceipt) = tool(name, receipt.outcome, receipt.code, receipt.settlementCounts)

    fun skipTool(name: String, reason: StoryToolCode) = tool(name, StoryToolOutcome.SKIPPED, reason)

    private fun tool(name: String, outcome: StoryToolOutcome, reason: StoryToolCode, counts: StorySettlementCounts? = null) {
        val fields = listOf(
            "round" to requests, "toolName" to DiagnosticRedactor.theaterToolName(name),
            "outcome" to outcome.name, "reasonCode" to reason.name,
        ) + counts?.let { listOf("acceptedActions" to it.accepted, "droppedActions" to it.dropped) }.orEmpty()
        record("theater.host_tool_result", *fields.toTypedArray())
    }

    fun failureAt(reason: StoryHostFailure) {
        failure = reason
    }

    suspend fun <T> verifyFresh(check: suspend () -> T): T = try {
        check()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        freshnessFailure = when (error) {
            is StoryExternalEvidenceStale -> StoryHostFailure.EXTERNAL_EVIDENCE_STALE
            is StoryRunStale -> StoryHostFailure.STALE_RUN
            else -> StoryHostFailure.FRESHNESS_CHECK_FAILED
        }
        throw error
    }

    fun finish(end: StoryHostEnd, characterFallback: Boolean = false) {
        val outcome = when {
            characterFallback -> StoryHostOutcome.FALLBACK_CHARACTER
            end == StoryHostEnd.PLAN_ACCEPTED -> StoryHostOutcome.PLAN_ACCEPTED
            end == StoryHostEnd.SETTLEMENT_ACCEPTED -> StoryHostOutcome.SETTLEMENT_ACCEPTED
            else -> if (stage == StoryLiveStage.HOST_PLANNING) StoryHostOutcome.FALLBACK_NARRATOR else StoryHostOutcome.EMPTY_SETTLEMENT
        }
        outcome(outcome, end.name)
    }

    fun complete(stripped: Boolean = false) = outcome(StoryHostOutcome.COMPLETED,
        (if (stripped) StoryStageSuccess.COMPLETED_PANEL_STRIPPED else StoryStageSuccess.COMPLETED).name)

    fun stale() = outcome(StoryHostOutcome.STALE_RUN, StoryHostFailure.STALE_RUN.name)

    fun fail(error: Exception) {
        val reason = when (error) {
            is CancellationException -> StoryHostFailure.CANCELLED
            is StoryRunStale -> StoryHostFailure.STALE_RUN
            is StoryExternalEvidenceStale -> StoryHostFailure.EXTERNAL_EVIDENCE_STALE
            is StoryToolRoundLimit -> StoryHostFailure.TOOL_ROUND_LIMIT
            is StoryPrivateEchoBlocked -> StoryHostFailure.PRIVATE_ECHO_BLOCKED
            else -> freshnessFailure ?: failure
        }
        val outcome = when (reason) {
            StoryHostFailure.CANCELLED -> StoryHostOutcome.CANCELLED
            StoryHostFailure.STALE_RUN, StoryHostFailure.EXTERNAL_EVIDENCE_STALE -> StoryHostOutcome.STALE_RUN
            else -> StoryHostOutcome.FAILED
        }
        outcome(outcome, reason.name)
    }

    suspend inline fun <T> track(action: () -> T): T = try {
        action()
    } catch (failure: Exception) {
        fail(failure)
        throw failure
    }

    private fun outcome(outcome: StoryHostOutcome, reason: String) = record("theater.host_outcome",
        "requests" to requests, "repairs" to repairs, "outcome" to outcome.name, "reasonCode" to reason,
    )

    private fun record(event: String, vararg fields: Pair<String, Any>) = AppDiagnostics.record(
        event, mapOf("sessionId" to sessionId, "stage" to stage.name, *fields),
    )
}

internal enum class StorySyncOperation { SYNC_TURN, EDIT_REGENERATE_SYNC_TURN, REGENERATE_SYNC_TURN }

internal val syncStoryRunKinds = StorySyncOperation.entries.mapTo(hashSetOf()) { it.name }

internal data class StorySyncCounts(
    val segmentCount: Int,
    val publicCount: Int,
    val privateCount: Int,
    val narratorCount: Int,
    val hasWorldSettlement: Boolean,
) {
    companion object {
        fun from(actions: List<StorySyncActionInput>) = StorySyncCounts(
            actions.size,
            actions.count { it.channel == StorySyncActionChannel.PUBLIC },
            actions.count { it.channel == StorySyncActionChannel.PRIVATE },
            actions.count { it.channel == StorySyncActionChannel.NARRATOR },
            actions.any { it.channel == StorySyncActionChannel.PRIVATE && it.settleWorldEffects },
        )
    }

    fun fields(sessionId: String, operation: StorySyncOperation, outcome: String): Map<String, Any> = mapOf(
        "sessionId" to sessionId,
        "operation" to operation.name,
        "segmentCount" to segmentCount,
        "publicCount" to publicCount,
        "privateCount" to privateCount,
        "narratorCount" to narratorCount,
        "hasWorldSettlement" to hasWorldSettlement,
        "outcome" to outcome,
    )
}

internal class StorySyncTurnTrace(private val sessionId: String, private val operation: StorySyncOperation) {
    var counts = StorySyncCounts(0, 0, 0, 0, false)
    var replayed = false

    suspend fun track(run: suspend () -> StoryRunEntity) = try {
        run().also { record(if (replayed) "REPLAYED" else it.status) }
    } catch (cancelled: CancellationException) {
        record("CANCELLED")
        throw cancelled
    } catch (failure: Exception) {
        record(operationFailure(failure))
        throw failure
    }

    private fun record(outcome: String) =
        AppDiagnostics.record("theater.sync_turn", counts.fields(sessionId, operation, outcome))
}
