package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import kotlinx.coroutines.CancellationException

internal enum class StoryHostEnd { PLAN_ACCEPTED, SETTLEMENT_ACCEPTED, NO_TOOLS, REPAIR_LIMIT, NO_PROGRESS, ROUND_LIMIT }

internal enum class StoryHostOutcome { PLAN_ACCEPTED, SETTLEMENT_ACCEPTED, FALLBACK_NARRATOR, EMPTY_SETTLEMENT, STALE_RUN, FAILED, CANCELLED }

internal enum class StoryHostFailure {
    STAGE_PREPARATION_FAILED, STALE_RUN, EXTERNAL_EVIDENCE_STALE, FRESHNESS_CHECK_FAILED, CONTEXT_WINDOW, MODEL_REQUEST_FAILED,
    STREAM_PROTOCOL, TOOL_EXECUTION_FAILED, CANCELLED,
}

internal class StoryExternalEvidenceStale : IllegalStateException("外部资料已变化，请重试当前回合")

/** 只接收阶段内的计数与固定枚举，原始模型和工具数据不进入诊断事件。 */
internal class StoryHostTrace(private val sessionId: String, private val stage: StoryHostStage) {
    private var requests = 0
    private var repairs = 0
    private var failure = StoryHostFailure.STAGE_PREPARATION_FAILED
    private var freshnessFailure: StoryHostFailure? = null

    fun request(round: Int, repairs: Int) {
        requests = round
        this.repairs = repairs
        failure = StoryHostFailure.MODEL_REQUEST_FAILED
    }

    fun round(elapsedNanos: Long, toolCallCount: Int, completed: Boolean) = record("theater.host_round",
        "round" to requests, "elapsedMs" to elapsedNanos / 1_000_000, "toolCallCount" to toolCallCount,
        "completed" to completed,
    )

    fun tool(name: String, receipt: StoryToolReceipt) = record("theater.host_tool_result",
        "round" to requests, "toolName" to DiagnosticRedactor.theaterToolName(name),
        "outcome" to receipt.outcome.name, "reasonCode" to receipt.code.name,
    )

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

    fun finish(end: StoryHostEnd) {
        val outcome = when (end) {
            StoryHostEnd.PLAN_ACCEPTED -> StoryHostOutcome.PLAN_ACCEPTED
            StoryHostEnd.SETTLEMENT_ACCEPTED -> StoryHostOutcome.SETTLEMENT_ACCEPTED
            else -> if (stage == StoryHostStage.PLANNING) StoryHostOutcome.FALLBACK_NARRATOR else StoryHostOutcome.EMPTY_SETTLEMENT
        }
        outcome(outcome, end.name)
    }

    fun fail(error: Exception) {
        val reason = if (error is CancellationException) StoryHostFailure.CANCELLED else freshnessFailure ?: failure
        val outcome = when (reason) {
            StoryHostFailure.CANCELLED -> StoryHostOutcome.CANCELLED
            StoryHostFailure.STALE_RUN, StoryHostFailure.EXTERNAL_EVIDENCE_STALE -> StoryHostOutcome.STALE_RUN
            else -> StoryHostOutcome.FAILED
        }
        outcome(outcome, reason.name)
    }

    private fun outcome(outcome: StoryHostOutcome, reason: String) = record("theater.host_outcome",
        "requests" to requests, "repairs" to repairs, "outcome" to outcome.name, "reasonCode" to reason,
    )

    private fun record(event: String, vararg fields: Pair<String, Any>) = AppDiagnostics.record(
        event, mapOf("sessionId" to sessionId, "stage" to "HOST_${stage.name}", *fields),
    )
}
