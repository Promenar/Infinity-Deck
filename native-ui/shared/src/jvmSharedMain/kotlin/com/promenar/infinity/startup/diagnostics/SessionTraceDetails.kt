package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import kotlinx.serialization.json.JsonObject

internal const val ADB_TRACE_SOURCE_BYTES = 128 * 1024

internal const val ADB_TRACE_PAGE_BYTES = 512 * 1024
internal const val ADB_TRACE_TURN_TOOLS_BYTES = 192 * 1024

internal enum class TraceInclude(val option: String) {
    CONTENT("content"), REASONING("reasoning"), ARGUMENTS("arguments"), RESULTS("results"), STEPS("steps");

    companion object {
        val defaults = setOf(CONTENT, ARGUMENTS, RESULTS)
        fun parse(csv: String): Set<TraceInclude>? {
            val names = csv.split(',')
            val fields = names.map { name -> entries.find { it.option == name } ?: return null }.toSet()
            return fields.takeIf { it.size == names.size }
        }
    }
}

internal enum class RichTraceFormat { JSONL, TEXT }

internal sealed interface RichTraceTarget {
    data class Timeline(val page: TracePage, val include: Set<TraceInclude>) : RichTraceTarget
    data class Call(val id: String, val attempt: Int?) : RichTraceTarget
    data class Message(val id: String) : RichTraceTarget
}

internal data class LegacyTracePrivacy(
    val spoilerLocked: Boolean = false,
    val secretIds: Set<String> = emptySet(),
    val unverifiedIds: Set<String> = emptySet(),
    val receiptOmission: String? = null,
    val theaterStateIds: Set<String> = emptySet(),
)

internal fun isSecretReceipt(row: MessageEntity): Boolean =
    isSecretTraceTool(row.name) || row.id.startsWith("secret_result_")

internal expect class AdbTraceDeadline {
    fun check()
}

internal interface SessionTraceDetails {
    suspend fun legacyPrivacy(
        session: SessionEntity, row: MessageEntity, entries: List<ToolExecutionLedgerEntity>, deadline: AdbTraceDeadline,
    ): LegacyTracePrivacy

    fun activeTheaterRows(sessionId: String, page: TracePage?, deadline: AdbTraceDeadline): List<MessageEntity>?

    suspend fun activeTheaterSnapshots(sessionId: String, deadline: AdbTraceDeadline): List<JsonObject>

    suspend fun export(
        requestedSession: String, target: RichTraceTarget, format: RichTraceFormat, deadline: AdbTraceDeadline,
        resolve: suspend (String) -> SessionEntity?, events: suspend (String) -> List<UnifiedDiagnosticRecord>,
    ): List<String>?
}
