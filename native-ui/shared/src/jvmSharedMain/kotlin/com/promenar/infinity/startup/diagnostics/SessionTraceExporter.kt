package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.files.isSystemSession
import com.promenar.infinity.data.local.db.dao.MessageDao
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.local.db.dao.ToolExecutionLedgerDao
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.trigger.SystemTriggerMessage
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlin.coroutines.coroutineContext

internal class SessionTraceExporter(
    private val sessions: SessionDao,
    private val messages: MessageDao,
    private val ledger: ToolExecutionLedgerDao,
    private val diagnostics: suspend (String) -> List<UnifiedDiagnosticRecord> = {
        AppDiagnostics.readRecentEvents(sessionId = it, limit = Int.MAX_VALUE)
    },
    private val snapshotTransaction: suspend (suspend () -> TraceSnapshot?) -> TraceSnapshot? = { it() },
    private val clock: () -> Long = System::currentTimeMillis,
    private val mode: DiagnosticTraceMode = DiagnosticTraceMode.STRICT_SHAREABLE,
    private val adbPolicy: AdbTracePolicy = AdbTracePolicy(),
    private val rich: SessionTraceDetails? = null,
    private val adbDeadline: AdbTraceDeadline? = null,
) {
    suspend fun exportRich(
        session: String, target: RichTraceTarget, format: RichTraceFormat, deadline: AdbTraceDeadline,
    ): List<String>? = if (mode == DiagnosticTraceMode.ADB_LOCAL) {
        rich?.export(session, target, format, deadline, ::resolveSession, diagnostics)
    } else null

    suspend fun listRecentSessions(limit: Int): List<String> {
        if (limit <= 0) return emptyList()
        val adb = mode == DiagnosticTraceMode.ADB_LOCAL
        val list = if (adb) {
            (sessions.getAll().asSequence() + sessions.getTheaterSessions().asSequence())
                .filterNot(::isSystemSession)
                .sortedByDescending { it.updatedAt }
                .distinctBy { it.id }
                .take(limit)
                .toList()
        } else recentSessions(limit)
        return list.map { session ->
            adbDeadline?.check()
            traceLine("trace.session") {
                put("sessionId", DiagnosticRedactor.correlationId(session.id))
                put("title", traceTitle(session, locked = false))
                if (adb) put("sessionMode", if (session.isTheaterTrace()) "theater" else "chat")
                put("runMode", SessionRunMode.fromStored(session.runMode)?.name)
                put("updatedAt", session.updatedAt)
            }
        }
    }

    suspend fun recentSessionSummaries(limit: Int = 20): List<TraceSessionSummary> {
        val list = recentSessions(limit)
        val context = coroutineContext
        return list.map { session ->
            context.ensureActive()
            val toolCalls = messages.getBySession(session.id).sumOf { message ->
                if (message.role == "assistant") decodeList<ToolCall>(message.toolCalls).size else 0
            }
            TraceSessionSummary(
                sessionId = session.id,
                title = session.title.ifBlank { session.id.take(8) },
                runMode = SessionRunMode.fromStored(session.runMode)?.name,
                updatedAt = session.updatedAt,
                toolCallCount = toolCalls,
            )
        }
    }

    suspend fun export(sessionId: String, page: TracePage? = null): List<String>? {
        val snapshot = snapshotTransaction { loadSnapshot(sessionId, page) } ?: return null
        val session = snapshot.session
        val safeSessionId = DiagnosticRedactor.correlationId(session.id)
        val needsToolEvents = page == null || snapshot.turns.any { it.ledger.isNotEmpty() || !it.message.toolCalls.isNullOrBlank() }
        val includeTheaterEvents = session.isTheaterTrace() && page?.beforeMessageId == null
        val events = (if (needsToolEvents || includeTheaterEvents) diagnostics(session.id) else emptyList()).filter {
            it.fieldText("sessionId") == safeSessionId &&
                (it.event.startsWith("llm.") || it.event.startsWith("tool.") || it.event.startsWith("linux.") ||
                    includeTheaterEvents && DiagnosticRedactor.isTheaterEvent(it.event))
        }
        val toolEvents = events.asSequence().filter { it.event == "tool.approval" || it.event == "tool.end" }
            .groupBy { it.fieldText("messageId").orEmpty() to it.fieldText("callId").orEmpty() }
        val header = traceLine("trace.header") {
            diagnosticBuildFields().forEach { (key, value) -> put(key, value) }
            put("sessionId", safeSessionId)
            put("title", traceTitle(session, snapshot.spoilerLocked))
            put("runMode", SessionRunMode.fromStored(session.runMode)?.name)
            put("exportedAt", clock())
            put("appDiagnosticsIncluded", page == null)
        }
        val limitOutput = mode == DiagnosticTraceMode.ADB_LOCAL && adbPolicy.allowText
        var bytes = if (limitOutput) header.traceLineBytes() else 0
        // 预留结束记录空间，超限时仍可按最早已输出消息的游标续查。
        val budget = ADB_TRACE_PAGE_BYTES - 512
        val groups = mutableListOf<List<String>>()
        var oldestEmitted: String? = null
        var next = snapshot.nextBeforeMessageId
        var truncated: String? = null
        val turns = if (limitOutput) snapshot.turns.asReversed() else snapshot.turns
        for (turn in turns) {
            coroutineContext.ensureActive()
            adbDeadline?.check()
            val group = renderTurn(snapshot, turn, toolEvents, limitOutput)
            if (limitOutput) {
                val size = group.sumOf { it.traceLineBytes() }
                if (bytes + size > budget) {
                    next = oldestEmitted
                    truncated = "page_output_limit"
                    break
                }
                bytes += size
                oldestEmitted = DiagnosticRedactor.correlationId(turn.message.id)
            }
            groups += group
        }
        val context = coroutineContext
        return buildList {
            add(header)
            val ordered = if (limitOutput) groups.asReversed() else groups
            ordered.forEach { addAll(it) }
            for (row in snapshot.storySnapshots) {
                val line = row.toString()
                if (limitOutput && bytes + line.traceLineBytes() > budget) {
                    truncated = "page_output_limit"
                    break
                }
                bytes += line.traceLineBytes()
                add(line)
            }
            for (event in events) {
                context.ensureActive()
                val exported = when {
                    DiagnosticRedactor.isTheaterEvent(event.event) -> event.projectTheaterEvent()
                    page != null -> continue
                    session.isTheaterTrace() -> event.copy(fields = JsonObject(event.fields - "callId"), exception = null)
                    else -> event
                }
                val line = exported.toJsonLine()
                if (limitOutput) {
                    adbDeadline?.check()
                    bytes += line.traceLineBytes()
                    if (bytes > budget) {
                        truncated = "page_output_limit"
                        break
                    }
                }
                add(line)
            }
            add(traceLine("trace.end") {
                put("turnCount", groups.size)
                if (page != null || next != null) put("nextBeforeMessageId", next)
                truncated?.let { put("truncatedReason", it) }
            })
        }
    }

    private suspend fun renderTurn(
        snapshot: TraceSnapshot,
        turn: TraceTurn,
        toolEvents: Map<Pair<String, String>, List<UnifiedDiagnosticRecord>>,
        limitOutput: Boolean,
    ): List<String> {
        val context = coroutineContext
        val locked = snapshot.spoilerLocked || turn.privacy.spoilerLocked
        val theater = snapshot.session.isTheaterTrace()
        return buildList {
            add(turnLine(turn.message, theater, locked, turn.privacy.receiptOmission))
            val calls = decodeList<ToolCall>(boundedStoredJson(turn.message.toolCalls)).associateBy(ToolCall::id)
            val entries = turn.ledger.associateBy(ToolExecutionLedgerEntity::toolCallId)
            val messageKey = DiagnosticRedactor.correlationId(turn.message.id)
            var toolBytes = 0
            for (callId in calls.keys + entries.keys) {
                context.ensureActive()
                adbDeadline?.check()
                val related = toolEvents[messageKey to DiagnosticRedactor.correlationId(callId)].orEmpty()
                val omission = when {
                    locked -> TRACE_SPOILER_LOCKED
                    callId in turn.privacy.secretIds -> TRACE_SECRET_TOOL
                    callId in turn.privacy.theaterStateIds -> TRACE_THEATER_STATE
                    callId in turn.privacy.unverifiedIds -> "unverified_source"
                    else -> null
                }
                val line = toolLine(turn.message, callId, calls[callId], entries[callId], related, omission)
                if (limitOutput) {
                    toolBytes += line.traceLineBytes()
                    if (toolBytes > ADB_TRACE_TURN_TOOLS_BYTES) {
                        this[0] = turnLine(turn.message, theater, locked, turn.privacy.receiptOmission,
                            truncated = "turn_tool_output_limit")
                        break
                    }
                }
                add(line)
            }
        }
    }

    private suspend fun recentSessions(limit: Int): List<SessionEntity> {
        if (limit <= 0) return emptyList()
        return sessions.getAll().asSequence().filterNot(::isSystemSession).take(limit).toList()
    }

    private suspend fun resolveSession(sessionId: String): SessionEntity? {
        val single = when {
            sessionId == "latest" -> recentSessions(1).firstOrNull()
            DiagnosticRedactor.isReference(sessionId) ->
                sessions.getAll().firstOrNull { DiagnosticRedactor.correlationId(it.id) == sessionId }
            else -> sessions.getById(sessionId)
        }?.takeUnless(::isSystemSession)
        if (mode != DiagnosticTraceMode.ADB_LOCAL || (single != null && sessionId != "latest")) return single
        val rooms = sessions.getTheaterSessions()
        val theater = when {
            sessionId == "latest" -> rooms.firstOrNull()
            DiagnosticRedactor.isReference(sessionId) ->
                rooms.firstOrNull { DiagnosticRedactor.correlationId(it.id) == sessionId }
            else -> rooms.firstOrNull { it.id == sessionId }
        }
        return if (theater != null && (single == null || theater.updatedAt > single.updatedAt)) theater else single
    }

    private suspend fun loadSnapshot(sessionId: String, page: TracePage?): TraceSnapshot? {
        val session = resolveSession(sessionId) ?: return null
        val adb = mode == DiagnosticTraceMode.ADB_LOCAL
        val locked = adb && adbPolicy.spoilerLocked(session)
        val rows = when {
            session.isTheaterTrace() -> {
                // ADB 的两种 JSONL 格式共用活跃分支及渠道过滤。
                if (!adb || rich == null || adbDeadline == null) emptyList()
                else rich.activeTheaterRows(session.id, page, adbDeadline) ?: return null
            }
            page == null -> messages.getBySession(session.id)
            else -> {
                val before = page.beforeMessageId?.let { findMessageCursor(session.id, it) ?: return null }
                messages.historyBefore(session.id, before, page.limit + 1, emptyList()).take(page.limit + 1)
            }
        }
        val hasOlder = page != null && rows.size > page.limit
        val selected = if (page == null) rows else rows.take(page.limit).asReversed()
        val next = if (hasOlder) DiagnosticRedactor.correlationId(selected.first().id) else null
        val turns = selected.map { message ->
            coroutineContext.ensureActive()
            adbDeadline?.check()
            val entries = if (message.role == "assistant") ledger.getForAssistant(session.id, message.id)
                .sortedWith(compareBy(ToolExecutionLedgerEntity::createdAt, ToolExecutionLedgerEntity::toolCallId))
            else emptyList()
            val privacy = when {
                !adb || locked -> LegacyTracePrivacy()
                rich != null && adbDeadline != null -> rich.legacyPrivacy(session, message, entries, adbDeadline)
                isSecretReceipt(message) -> LegacyTracePrivacy(receiptOmission = TRACE_SECRET_TOOL)
                message.role == "tool" && adbPolicy.omitsTheaterState(listOfNotNull(message.name), null) ->
                    LegacyTracePrivacy(receiptOmission = TRACE_THEATER_STATE)
                else -> LegacyTracePrivacy()
            }
            TraceTurn(message, entries, privacy)
        }
        val storySnapshots = if (adb && adbPolicy.allowText && session.isTheaterTrace() && page?.beforeMessageId == null && adbDeadline != null)
            rich?.activeTheaterSnapshots(session.id, adbDeadline).orEmpty() else emptyList()
        return TraceSnapshot(session, turns, nextBeforeMessageId = next, spoilerLocked = locked, storySnapshots = storySnapshots)
    }

    private suspend fun findMessageCursor(sessionId: String, reference: String): String? =
        if (DiagnosticRedactor.isReference(reference)) {
            sessions.getContextMessageIds(sessionId).firstOrNull { DiagnosticRedactor.correlationId(it) == reference }
        } else {
            messages.getById(reference)?.takeIf { it.sessionId == sessionId }?.id
        }

    private fun traceTitle(session: SessionEntity, locked: Boolean): String = when {
        mode == DiagnosticTraceMode.STRICT_SHAREABLE -> DiagnosticRedactor.traceTitle(session.title, session.id)
        locked -> traceOmitted(TRACE_SPOILER_LOCKED)
        !adbPolicy.allowText -> traceOmitted(TRACE_DISTRIBUTION)
        else -> AdbTraceRedactor.title(session.title)
    }

    private fun boundedStoredJson(value: String?): String? =
        value?.takeUnless {
            mode == DiagnosticTraceMode.ADB_LOCAL &&
                (it.length > MAX_ADB_STORED_JSON_CHARS || !AdbTraceRedactor.hasBoundedNesting(it))
        }

    private fun turnLine(
        message: MessageEntity, theater: Boolean, locked: Boolean, receiptOmission: String?, truncated: String? = null,
    ): String = traceLine("trace.turn") {
        val adbText = mode == DiagnosticTraceMode.ADB_LOCAL && adbPolicy.allowText
        put("messageId", DiagnosticRedactor.correlationId(message.id))
        put("role", message.role.takeIf { it in setOf("user", "assistant", "tool", "system", "function", "developer") })
        message.traceStoryAuthorKind()?.let { put("storyAuthorKind", it) }
        if (adbText && theater && message.visibleToJson != null) put("isPrivate", true)
        if (adbText && theater && !locked && receiptOmission == null) {
            message.traceSourceIntent()?.let { put("sourceIntent", AdbTraceRedactor.intentPreview(it)) }
        }
        put("modelId", message.modelId?.let(DiagnosticRedactor::safeLabel))
        put("createdAt", message.createdAt)
        if (adbText || !message.isSyncTurnTraceMessage()) put("contentLength", message.content.length)
        val steps = boundedStoredJson(message.executionSteps)?.let {
            runCatching { diagnosticJson.parseToJsonElement(it) }.getOrNull()
        }
        put("stepCount", (steps as? JsonArray)?.size ?: 0)
        put("isError", message.isError != 0)
        truncated?.let { put("truncatedReason", it) }
        if (message.name == SystemTriggerMessage.MESSAGE_NAME) {
            put("messageName", SystemTriggerMessage.MESSAGE_NAME)
            SystemTriggerMessage.parse(message.content)?.let { parsed ->
                put("triggerKind", parsed.kind.name)
                if (parsed.deliveryIds.isNotEmpty()) put("triggerDeliveryCount", parsed.deliveryIds.size)
                parsed.consumerAssistantId?.let { put("triggerConsumerMessageId", DiagnosticRedactor.correlationId(it)) }
            }
        }
        if (mode == DiagnosticTraceMode.ADB_LOCAL && message.isError != 0) {
            val reason = when {
                locked -> TRACE_SPOILER_LOCKED
                !adbPolicy.allowText -> TRACE_DISTRIBUTION
                else -> receiptOmission
            }
            put("errorPreview", reason?.let(::traceOmitted) ?: AdbTraceRedactor.errorPreview(message.content))
            if (reason == null) AdbTraceRedactor.contextFailure(message.errorMessage)?.let { put("contextFailure", it) }
        }
    }

    private fun toolLine(
        message: MessageEntity,
        callId: String,
        call: ToolCall?,
        entry: ToolExecutionLedgerEntity?,
        events: List<UnifiedDiagnosticRecord>,
        sourceOmission: String?,
    ): String = traceLine("trace.tool_call") {
        val approval = events.lastOrNull { it.event == "tool.approval" }
        val completed = events.lastOrNull {
            it.event == "tool.end" && it.fieldText("status") != "SKIPPED" &&
                (entry == null || it.fieldText("status") == entry.status.name)
        }
        put("callId", DiagnosticRedactor.correlationId(callId))
        put("messageId", DiagnosticRedactor.correlationId(message.id))
        put("toolName", (entry?.toolName ?: call?.name)?.let(DiagnosticRedactor::safeLabel))
        val omission = if (mode != DiagnosticTraceMode.ADB_LOCAL) null else sourceOmission ?: when {
            isSecretTraceTool(entry?.toolName) || isSecretTraceTool(call?.name) ||
                isSecretTraceCapture(parseArgumentObject(call?.arguments)) -> TRACE_SECRET_TOOL
            adbPolicy.omitsTheaterState(listOfNotNull(entry?.toolName, call?.name), parseArgumentObject(call?.arguments)) ->
                TRACE_THEATER_STATE
            else -> null
        }
        put("arguments", if (omission != null) JsonPrimitive(traceOmitted(omission)) else traceArguments(call?.arguments))
        put("requiresApproval", entry?.let { JsonPrimitive(it.requiresApproval) } ?: JsonNull)
        put("approvalOutcome", entry?.approvalOutcome() ?: approval?.fieldText("approvalOutcome"))
        put("ledgerStatus", entry?.status?.name)
        put("status", entry?.status?.name ?: completed?.fieldText("status"))
        put("errorCode", completed?.fieldText("errorCode")
            ?: approval?.takeIf { it.fieldText("status") == entry?.status?.name }?.fieldText("errorCode")
            ?: entry?.status?.takeIf { it in failedStates }?.name)
        put("errorSummary", entry?.error?.let {
            when {
                mode == DiagnosticTraceMode.STRICT_SHAREABLE -> DiagnosticRedactor.traceError(it)
                omission != null -> traceOmitted(omission)
                !adbPolicy.allowText -> traceOmitted(TRACE_DISTRIBUTION)
                else -> AdbTraceRedactor.error(it)
            }
        })
        val measured = completed?.takeIf { it.fieldText("status") in measuredStates }
        put("durationMs", measured?.fields?.get("elapsedMs") ?: JsonNull)
    }

    private fun parseArgumentObject(source: String?): JsonObject? =
        boundedStoredJson(source)?.let { runCatching { diagnosticJson.parseToJsonElement(it) as? JsonObject }.getOrNull() }

    private fun traceArguments(source: String?) =
        if (mode == DiagnosticTraceMode.ADB_LOCAL && adbPolicy.allowText) AdbTraceRedactor.arguments(source)
        else parseArgumentObject(source)?.let(DiagnosticRedactor::toolArgumentSummary) ?: JsonNull

    private fun ToolExecutionLedgerEntity.approvalOutcome(): String? = when {
        !requiresApproval -> "NOT_REQUIRED"
        status == ToolLedgerStatus.PENDING_APPROVAL -> "PENDING"
        status == ToolLedgerStatus.REJECTED -> "REJECTED"
        status in approvedStates -> "APPROVED"
        else -> null
    }

    private companion object {
        // 防止巨型持久化 JSON 在单个入参的独立预算生效前阻塞 ADB 工作线程。
        const val MAX_ADB_STORED_JSON_CHARS = 512 * 1024
        val approvedStates = setOf(ToolLedgerStatus.APPROVED, ToolLedgerStatus.RUNNING, ToolLedgerStatus.SUCCEEDED)
        val measuredStates = setOf("SUCCEEDED", "FAILED", "CANCELLED", "TIMED_OUT")
        val failedStates = setOf(ToolLedgerStatus.FAILED, ToolLedgerStatus.REJECTED,
            ToolLedgerStatus.CANCELLED, ToolLedgerStatus.TIMED_OUT)
    }
}

internal data class TracePage(val limit: Int, val beforeMessageId: String? = null)

data class TraceSessionSummary(
    val sessionId: String,
    val title: String,
    val runMode: String?,
    val updatedAt: Long,
    val toolCallCount: Int,
)

internal data class TraceSnapshot(
    val session: SessionEntity, val turns: List<TraceTurn>, val nextBeforeMessageId: String?,
    val spoilerLocked: Boolean = false,
    val storySnapshots: List<JsonObject> = emptyList(),
)

internal data class TraceTurn(
    val message: MessageEntity,
    val ledger: List<ToolExecutionLedgerEntity>,
    val privacy: LegacyTracePrivacy = LegacyTracePrivacy(),
)

private fun traceLine(event: String, fields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): String =
    buildJsonObject {
        put("event", event)
        fields()
    }.toString()

private fun String.traceLineBytes(): Int = toByteArray().size + 1

internal fun UnifiedDiagnosticRecord.fieldText(key: String): String? =
    (fields[key] as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "[omitted]" }

internal fun UnifiedDiagnosticRecord.projectTheaterEvent(): UnifiedDiagnosticRecord = copy(
    fields = DiagnosticRedactor.projectStructuredFields(event, fields, projected = true),
    exception = null,
)

private inline fun <reified T> decodeList(value: String?): List<T> =
    value?.let { runCatching { diagnosticJson.decodeFromString<List<T>>(it) }.getOrNull() }.orEmpty()
