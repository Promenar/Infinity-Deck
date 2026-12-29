package com.promenar.infinity.ui.chat

import java.util.Locale

internal val ExecutionRecord.isPlan: Boolean
    get() = schedule != null || status == ExecutionStatus.SCHEDULED || status == ExecutionStatus.PAUSED

internal enum class ExecutionFilter {
    ALL, RUNNING, DONE, ERRORS, SCHEDULED, PENDING, STOPPED;

    fun accepts(record: ExecutionRecord): Boolean = when (this) {
        ALL -> true
        RUNNING -> record.status == ExecutionStatus.RUNNING
        DONE -> record.status == ExecutionStatus.DONE
        ERRORS -> when (record.status) {
            ExecutionStatus.TIMEOUT, ExecutionStatus.FAILED, ExecutionStatus.INTERRUPTED -> true
            else -> false
        }
        SCHEDULED -> record.isPlan || record.timed
        PENDING -> record.status == ExecutionStatus.WAITING || record.status == ExecutionStatus.QUEUED
        STOPPED -> when (record.status) {
            ExecutionStatus.STOPPED, ExecutionStatus.REJECTED, ExecutionStatus.CANCELLED, ExecutionStatus.SKIPPED -> true
            else -> false
        }
    }
}

internal enum class ExecutionSource {
    ALL, FOREGROUND, BACKGROUND, AGENT, COMMAND, TOOL, TIMED;

    fun accepts(record: ExecutionRecord): Boolean = when (this) {
        ALL -> true
        FOREGROUND -> !record.background && !record.isPlan
        BACKGROUND -> record.background && !record.isPlan
        AGENT -> record.agent != null
        COMMAND -> !record.tool && !record.isPlan
        TOOL -> record.tool && !record.isPlan
        TIMED -> record.timed && !record.isPlan
    }
}

internal data class ExecutionScope(
    val turn: Int? = null,
    val source: ExecutionSource = ExecutionSource.ALL,
    val query: String = "",
    val mainAgent: String = "",
    val statuses: Map<ExecutionStatus, String> = emptyMap(),
) {
    private val term = query.trim()

    fun matches(row: ExecutionRecord): Boolean =
        (turn == null || row.turn == turn) && source.accepts(row) && (
            term.isEmpty() || row.command.contains(term, true) || row.title.contains(term, true) ||
                (row.agent ?: mainAgent).contains(term, true) || row.host?.contains(term, true) == true ||
                statuses[row.status]?.contains(term, true) == true || row.turn?.toString() == term
            )
}

internal data class NumberedExecution(val number: Int, val record: ExecutionRecord)

/** 在整个会话中编号，筛选和反转列表均不改变同一条执行的序号。 */
internal fun indexExecutions(rows: List<ExecutionRecord>): List<NumberedExecution> =
    rows.sortedWith(compareBy(ExecutionRecord::start, ExecutionRecord::id))
        .mapIndexed { index, record -> NumberedExecution(index + 1, record) }

internal fun executionDuration(millis: Long): String = when {
    millis < 1_000 -> "${millis}ms"
    millis < 60_000 -> "${millis / 1000}.${millis / 100 % 10}s"
    millis < 3_600_000 -> String.format(Locale.ROOT, "%02d:%02d", millis / 60_000, millis / 1000 % 60)
    else -> String.format(Locale.ROOT, "%d:%02d:%02d", millis / 3_600_000, millis / 60_000 % 60, millis / 1000 % 60)
}
