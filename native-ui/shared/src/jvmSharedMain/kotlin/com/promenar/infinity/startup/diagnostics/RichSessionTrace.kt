package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.files.isSystemSession
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.model.MessageDocumentEnvelope
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.domain.model.SessionRunMode
import java.time.Instant
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.coroutines.coroutineContext

internal class RichSessionTrace(
    private val db: InfinityDatabase,
    private val policy: AdbTracePolicy,
    private val records: (AdbTraceDeadline, String?, Boolean) -> RichTraceRecords,
) : SessionTraceDetails {
    override suspend fun legacyPrivacy(
        session: SessionEntity, row: MessageEntity, entries: List<ToolExecutionLedgerEntity>, deadline: AdbTraceDeadline,
    ): LegacyTracePrivacy = Snapshot(session, deadline, emptyMap()).legacyPrivacy(row, entries)

    override fun activeTheaterRows(
        sessionId: String, page: TracePage?, deadline: AdbTraceDeadline,
    ): List<MessageEntity>? {
        val store = records(deadline, sessionId, policy.allowText)
        val cursor = page?.beforeMessageId
        val before = cursor?.let { refOrId ->
            if (DiagnosticRedactor.isReference(refOrId)) store.messageIds(sessionId).find { ref(it) == refOrId }
            else store.message(sessionId, refOrId)?.id
        }
        if (cursor != null && before == null) return null
        val rows = store.page(sessionId, before, page?.let { it.limit + 1 } ?: Int.MAX_VALUE)
        return if (page == null) rows.asReversed() else rows
    }

    override suspend fun activeTheaterSnapshots(sessionId: String, deadline: AdbTraceDeadline): List<JsonObject> =
        activeTheaterSnapshots(sessionId, deadline, records(deadline, sessionId, policy.allowText))

    private suspend fun activeTheaterSnapshots(
        sessionId: String, deadline: AdbTraceDeadline, records: RichTraceRecords,
    ): List<JsonObject> {
        if (!policy.allowText) return emptyList()
        return db.projectStorySceneAndSoulTrace(sessionId, records.storySnapshotRecords(sessionId), deadline)
    }

    override suspend fun export(
        requestedSession: String,
        target: RichTraceTarget,
        format: RichTraceFormat,
        deadline: AdbTraceDeadline,
        resolve: suspend (String) -> SessionEntity?,
        events: suspend (String) -> List<UnifiedDiagnosticRecord>,
    ): List<String> {
        val output = TraceResponse(format, (target as? RichTraceTarget.Timeline)?.page?.beforeMessageId)
        try {
            db.runInDatabaseTransaction {
                deadline.check()
                val session = resolveRichSession(requestedSession, resolve) ?: run {
                    output.failure = "session_or_cursor_not_found"
                    return@runInDatabaseTransaction
                }
                val safeId = ref(session.id)
                // 事件记录补充耗时和错误码。它的 IO 有独立时限，不能耗尽消息快照预算。
                val recorded = withTimeoutOrNull(120) { events(session.id) }.orEmpty()
                val toolEvents = recorded.asSequence().filter { event ->
                    event.fieldText("sessionId") == safeId && (event.event == "tool.end" || event.event == "tool.approval")
                }.groupBy { it.fieldText("messageId") to it.fieldText("callId") }
                val theaterEvents = if (session.isTheaterTrace() && target is RichTraceTarget.Timeline &&
                    target.page.beforeMessageId == null
                ) recorded.filter { it.fieldText("sessionId") == safeId && DiagnosticRedactor.isTheaterEvent(it.event) }
                else emptyList()
                Snapshot(session, deadline, toolEvents).read(target, output, theaterEvents)
            }
        } catch (_: AdbTraceTimeout) {
            if (!output.hasRecords) return output.error("timeout")
            output.truncated = "deadline"
        }
        return output.lines()
    }

    private suspend fun resolveRichSession(
        requested: String, resolve: suspend (String) -> SessionEntity?,
    ): SessionEntity? {
        val regular = resolve(requested)
        val room = when {
            requested == "latest" -> db.sessionDao().getTheaterSessions().firstOrNull()
            regular != null -> null
            DiagnosticRedactor.isReference(requested) -> db.sessionDao().getTheaterSessions().firstOrNull { ref(it.id) == requested }
            else -> db.storyRoomDao().getSession(requested)
        }?.takeUnless(::isSystemSession)
        return if (room != null && (regular == null || room.updatedAt > regular.updatedAt)) room else regular
    }

    private inner class Snapshot(
        private val session: SessionEntity,
        private val deadline: AdbTraceDeadline,
        private val events: Map<Pair<String?, String?>, List<UnifiedDiagnosticRecord>>,
    ) {
        private val store = records(deadline, session.id.takeIf { session.isTheaterTrace() }, policy.allowText)
        private val sessionId = session.id
        private var sessionLocked = false

        suspend fun legacyPrivacy(row: MessageEntity, entries: List<ToolExecutionLedgerEntity>): LegacyTracePrivacy {
            val owner = owner(row, entries)
            val calls = owner.calls.values
            val secretIds = calls.filter { it.secret || (policy.allowText && hasSecretReceipt(row, it)) }
                .mapTo(mutableSetOf()) { it.id }
            val receiptOmission = when {
                isSecretReceipt(row) -> TRACE_SECRET_TOOL
                policy.allowText && row.isError != 0 && (secretIds.isNotEmpty() || hasUnassignedSecretStep(owner)) ->
                    TRACE_SECRET_TOOL
                calls.any { it.theaterState } -> TRACE_THEATER_STATE
                row.role == "function" -> "unverified_receipt"
                row.role == "tool" && row.isError != 0 && policy.allowText -> {
                    val link = identifyReceipt(row)
                    if (link == null) "unverified_receipt" else payloadPolicy(link.second)
                }
                else -> null
            }
            return LegacyTracePrivacy(
                spoilerLocked = calls.any { it.spoiler },
                secretIds = secretIds,
                theaterStateIds = calls.filter { it.theaterState }.mapTo(mutableSetOf()) { it.id },
                unverifiedIds = calls.filter { it.sourceUncertain }.mapTo(mutableSetOf()) { it.id },
                receiptOmission = receiptOmission,
            )
        }

        suspend fun read(target: RichTraceTarget, output: TraceResponse, theaterEvents: List<UnifiedDiagnosticRecord>) {
            sessionLocked = policy.spoilerLocked(session, deadline::check)
            val upper = store.upperBound(sessionId)
            output.header = traceRecord("trace.header") {
                diagnosticBuildFields().forEach { (key, value) -> put(key, value) }
                put("formatVersion", 2)
                put("sessionId", ref(sessionId))
                put("title", textPolicy()?.let(::traceOmitted) ?: AdbTraceRedactor.title(session.title))
                put("runMode", SessionRunMode.fromStored(session.runMode)?.name)
                put("snapshotUpperMessageId", upper?.first?.let(::ref))
                put("snapshotUpperCreatedAt", upper?.second?.let(::JsonPrimitive) ?: JsonNull)
                put("beforeMessageId", output.cursor)
            }
            when (target) {
                is RichTraceTarget.Timeline -> {
                    if (theaterEvents.isNotEmpty()) output.append(theaterEvents.map { event ->
                        traceRecord(event.event) {
                            put("timestampMs", event.timestampMs)
                            put("seq", event.seq)
                            event.projectTheaterEvent().fields.forEach { (key, value) -> put(key, value) }
                        }
                    })
                    if (session.isTheaterTrace() && target.page.beforeMessageId == null) {
                        activeTheaterSnapshots(sessionId, deadline, store).forEach { row -> output.append(listOf(row)) }
                    }
                    readTimeline(target, output)
                }
                is RichTraceTarget.Call -> readCall(target, output)
                is RichTraceTarget.Message -> {
                    val row = findMessage(target.id)
                    if (row == null) output.failure = "message_not_found"
                    else output.append(renderTurn(row, TraceInclude.entries.toSet(), AdbRedactionBudget.DETAIL))
                }
            }
        }

        private suspend fun readTimeline(target: RichTraceTarget.Timeline, output: TraceResponse) {
            var before = target.page.beforeMessageId?.let {
                findMessage(it)?.id ?: run { output.failure = "session_or_cursor_not_found"; return }
            }
            // 从最新向旧处理，超预算时游标始终指向最后一组已完整准备的消息。
            var remaining = target.page.limit
            while (remaining > 0) {
                check()
                val batchSize = minOf(remaining, 8)
                val batch = store.page(sessionId, before, batchSize + 1)
                for (row in batch.take(batchSize)) {
                    check()
                    if (!output.append(renderTurn(row, target.include, AdbRedactionBudget.TIMELINE))) return
                    before = row.id
                    output.cursor = ref(row.id)
                    remaining--
                }
                if (batch.size <= batchSize) {
                    output.cursor = null
                    return
                }
            }
        }

        private suspend fun readCall(target: RichTraceTarget.Call, output: TraceResponse) {
            val candidates = mutableListOf<Triple<MessageEntity, TraceCall, Int>>()
            var count = 0
            var after: String? = null
            try {
                while (true) {
                    check()
                    val batch = store.assistantBatch(sessionId, after, 16)
                    if (batch.isEmpty()) break
                    for (row in batch) {
                        val owner = owner(row)
                        if (owner.indexIncomplete) {
                            // 无法确认更早的损坏记录是否含同 ID 的尝试。
                            output.truncated = "incomplete_call_index"
                            break
                        }
                        val call = owner.calls.values.firstOrNull { it.id == target.id || ref(it.id) == target.id } ?: continue
                        count++
                        if (target.attempt == count) {
                            output.append(listOf(renderCall(row, call, TraceInclude.entries.toSet(), AdbRedactionBudget.DETAIL, count)))
                            return
                        }
                        if (target.attempt == null) candidates += Triple(row, call, count)
                        if (candidates.size >= MAX_CANDIDATES) {
                            output.truncated = "candidate_limit"
                            break
                        }
                    }
                    if (output.truncated != null) break
                    after = batch.last().id
                }
                if (target.attempt == null && candidates.size == 1 && output.truncated == null) {
                    val (row, call, index) = candidates.single()
                    output.append(listOf(renderCall(row, call, TraceInclude.entries.toSet(), AdbRedactionBudget.DETAIL, index)))
                    return
                }
            } catch (timeout: AdbTraceTimeout) {
                if (candidates.isEmpty()) throw timeout
                output.truncated = "deadline"
            }
            if (output.truncated == null && candidates.isEmpty()) {
                output.failure = if (target.attempt == null) "call_not_found" else "attempt_not_found"
            }
            for ((row, call, index) in candidates) {
                if (!output.append(listOf(traceRecord("trace.call_candidate") { callMetadata(row, call, index) }))) break
            }
        }

        private suspend fun findMessage(id: String): MessageEntity? {
            val raw = if (DiagnosticRedactor.isReference(id)) {
                store.messageIds(sessionId).firstOrNull { check(); ref(it) == id } ?: return null
            } else id
            return store.message(sessionId, raw)
        }

        private suspend fun owner(
            message: MessageEntity, loadedEntries: List<ToolExecutionLedgerEntity>? = null,
        ): TraceOwner {
            check()
            if (message.role != "assistant") return TraceOwner(emptyMap(), emptyList(), false)
            val storedSteps = traceJson(message.executionSteps, deadline) as? JsonArray
            val steps = storedSteps.orEmpty().filterIsInstance<JsonObject>()
            val definitions = traceJson(message.toolCalls, deadline) as? JsonArray
            val stored = definitions.orEmpty().filterIsInstance<JsonObject>()
            val sourceUncertain = !message.toolCalls.isNullOrBlank() && definitions == null
            val indexIncomplete = sourceUncertain || stored.any { it.text("id").isNullOrBlank() } ||
                (definitions != null && definitions.size != stored.size) ||
                (storedSteps == null && !message.executionSteps.isNullOrBlank()) ||
                (storedSteps != null && storedSteps.size != steps.size)
            val calls = linkedMapOf<String, TraceCall>()
            fun call(id: String) = calls.getOrPut(id) { TraceCall(id) }
            for (definition in stored) {
                val id = definition.text("id")?.takeIf { it.isNotBlank() } ?: continue
                val name = definition.text("name")
                val arguments = definition.text("arguments")
                val item = call(id)
                if (name != null && arguments != null) item.definitions += ToolCall(id, name, arguments)
                else item.sourceUncertain = true
                if (name != null) item.names.add(name)
            }
            for (step in steps) {
                step.text("toolCallId")?.let { id ->
                    val item = call(id)
                    item.steps += step
                    step.text("toolName")?.let(item.names::add)
                }
            }
            for (entry in loadedEntries ?: store.ledger(sessionId, message.id)) {
                check()
                val item = call(entry.toolCallId)
                item.entry = entry
                item.names.add(entry.toolName)
            }
            for (call in calls.values) {
                check()
                val sources = (call.definitions.map(ToolCall::arguments) + call.steps.mapNotNull { it.text("toolArgs") }).distinct()
                call.arguments = sources.firstOrNull()
                val parsed = sources.map { traceJson(it, deadline) }
                call.parsedArguments = parsed.firstOrNull()
                call.secret = call.names.any(::isSecretTraceTool) || call.steps.any(::isSecretStep) ||
                    parsed.any { isSecretTraceCapture(it as? JsonObject) }
                call.sourceUncertain = call.sourceUncertain || indexIncomplete || sources.any {
                    it.length > ADB_TRACE_SOURCE_BYTES || it.toByteArray().size > ADB_TRACE_SOURCE_BYTES
                }
                val targets = parsed.ifEmpty { listOf(null) }
                call.theaterState = targets.any { policy.omitsTheaterState(call.names, it as? JsonObject) }
                call.spoiler = sessionLocked || targets.any { policy.targetsLockedRoom(call.names, it as? JsonObject, store::storyRoomLock) }
            }
            return TraceOwner(calls, steps, indexIncomplete)
        }

        private suspend fun renderTurn(
            row: MessageEntity,
            include: Set<TraceInclude>,
            budget: AdbRedactionBudget,
        ): List<JsonObject> {
            val owner = owner(row)
            val receiptRole = row.role == "tool" || row.role == "function"
            val receiptCall = if (row.role == "tool" && TraceInclude.RESULTS in include) {
                identifyReceipt(row)
            } else null
            val redaction = RichTraceRedaction(budget, deadline)
            val omission = when {
                sessionLocked || owner.calls.values.any { it.spoiler } -> TRACE_SPOILER_LOCKED
                !policy.allowText -> TRACE_DISTRIBUTION
                isSecretReceipt(row) || hasSecretSource(row, owner) -> TRACE_SECRET_TOOL
                owner.calls.values.any { it.theaterState } -> TRACE_THEATER_STATE
                receiptRole -> if (receiptCall == null) "unverified_receipt" else payloadPolicy(receiptCall.second)
                else -> null
            }
            val turn = traceRecord("trace.turn") {
                put("messageId", ref(row.id))
                put("role", row.role.takeIf { it in ROLES })
                if (row.role == "user") {
                    val envelope = traceJson(row.files, deadline) as? JsonObject
                    if (envelope != null && envelope.text("schema") == MessageDocumentEnvelope.SCHEMA) {
                        (envelope["documents"] as? JsonArray)?.let { documents ->
                            put("documentCount", documents.size)
                            put("workspaceOnlyDocumentCount", documents.count { document ->
                                document is JsonObject && document["content"] == JsonPrimitive("") &&
                                    document["workspaceReference"] is JsonObject
                            })
                        }
                    }
                }
                if (session.isTheaterTrace()) {
                    row.traceStoryAuthorKind()?.let { put("storyAuthorKind", it) }
                    if (row.visibleToJson != null) put("isPrivate", true)
                }
                put("createdAt", row.createdAt)
                put("modelId", row.modelId?.let(DiagnosticRedactor::safeLabel))
                put("isError", row.isError != 0)
                if (row.isError != 0 && omission == null) {
                    AdbTraceRedactor.contextFailure(row.errorMessage)?.let { put("contextFailure", it) }
                }
                row.toolCallId?.let { put("callId", ref(it)) }
                if (receiptRole && TraceInclude.RESULTS in include) {
                    put("resultAssociation", if (receiptCall == null) "unverified" else "matched")
                }
                val bodyField = if (receiptRole) TraceInclude.RESULTS else TraceInclude.CONTENT
                if (bodyField in include) {
                    put("content", projectText(row.content, omission, redaction))
                    if (omission == null && session.isTheaterTrace()) {
                        row.traceSourceIntent()?.let { put("sourceIntent", redaction.payload(it)) }
                    }
                }
                if (TraceInclude.REASONING in include && row.reasoning != null) {
                    put("reasoning", projectText(row.reasoning, omission, redaction))
                }
                if (TraceInclude.STEPS in include && row.executionSteps != null) {
                    val unassigned = owner.steps.filter { it.text("toolCallId") == null }
                    val part = when {
                        omission != null -> JsonPrimitive(traceOmitted(omission))
                        row.executionSteps == ADB_TRACE_SOURCE_OMITTED -> redaction.omit("source_limit")
                        traceJson(row.executionSteps, deadline) == null -> redaction.omit("invalid_or_deep_json")
                        else -> redaction.structure(JsonArray(unassigned.map { stepRecord(it, redaction) }))
                    }
                    put("steps", part)
                }
                redaction.addReasons(this)
            }
            // 一个助手消息及其工具记录共同占用页预算，保留消息锚点供定向继续查看。
            return buildList {
                add(redaction.finish(turn))
                var size = 0
                for (call in owner.calls.values) {
                    check()
                    val record = renderCall(row, call, include, budget)
                    size += record.toString().toByteArray().size
                    if (size > ADB_TRACE_TURN_TOOLS_BYTES) {
                        val marker = listOfNotNull(turn.text("truncatedReason"), "turn_tool_output_limit").joinToString(",")
                        this[0] = JsonObject(first() + ("truncatedReason" to JsonPrimitive(marker)))
                        break
                    }
                    add(record)
                }
                if (budget == AdbRedactionBudget.DETAIL && receiptCall != null) {
                    add(renderCall(receiptCall.first, receiptCall.second, include, budget))
                }
            }
        }

        private suspend fun identifyReceipt(row: MessageEntity): Pair<MessageEntity, TraceCall>? {
            val id = row.toolCallId ?: return null
            val ledgerOwners = store.receiptOwners(sessionId, row)
            if (ledgerOwners.size > 1) return null
            val ownerId = ledgerOwners.singleOrNull() ?: row.parentMessageId ?: store.precedingAssistant(sessionId, row.id)
                ?: return null
            val assistant = store.message(sessionId, ownerId) ?: return null
            val call = owner(assistant).calls[id] ?: return null
            val association = associate(assistant, call)
            return if (association.message?.id == row.id) assistant to call else null
        }

        private fun associate(row: MessageEntity, call: TraceCall): TraceAssociation =
            call.association ?: resolveAssociation(row, call).also { call.association = it }

        private fun resolveAssociation(row: MessageEntity, call: TraceCall): TraceAssociation {
            if (call.definitions.size > 1) return TraceAssociation("ambiguous")
            val explicit = call.entry?.resultMessageId
            if (explicit != null) {
                val receipt = store.explicitReceipt(sessionId, row.id, call.id, explicit)
                    ?: return TraceAssociation("invalid_reference")
                val owners = store.receiptOwners(sessionId, receipt)
                return if (owners.singleOrNull() == row.id) TraceAssociation("matched", receipt)
                else TraceAssociation("ambiguous")
            }
            val linked = store.receipts(sessionId, row.id, call.id, parentLinked = true)
            if (linked.isNotEmpty()) return uniqueReceipt(linked)
            val legacy = uniqueReceipt(store.receipts(sessionId, row.id, call.id, parentLinked = false))
            val receipt = legacy.message ?: return legacy
            return if (store.hasOtherPossibleOwner(sessionId, receipt.id, row.id, call.id)) TraceAssociation("ambiguous")
            else legacy
        }

        private fun uniqueReceipt(candidates: List<MessageEntity>): TraceAssociation = when (candidates.size) {
            0 -> TraceAssociation("not_found")
            1 -> TraceAssociation("matched", candidates.single())
            else -> TraceAssociation("ambiguous")
        }

        private fun renderCall(
            row: MessageEntity,
            call: TraceCall,
            include: Set<TraceInclude>,
            budget: AdbRedactionBudget,
            attempt: Int? = null,
        ): JsonObject {
            val redaction = RichTraceRedaction(budget, deadline)
            val textOmission = payloadPolicy(call)
            val association = associate(row, call)
            val receipt = association.message
            val resultPolicy = if (textOmission == null && receipt != null && isSecretReceipt(receipt)) TRACE_SECRET_TOOL
                else textOmission
            val record = traceRecord("trace.tool_call") {
                callMetadata(row, call, attempt, receipt?.isError == 1)
                if (TraceInclude.ARGUMENTS in include) {
                    put("arguments", when {
                        resultPolicy == TRACE_SPOILER_LOCKED || resultPolicy == TRACE_SECRET_TOOL ->
                            JsonPrimitive(traceOmitted(resultPolicy))
                        resultPolicy == TRACE_DISTRIBUTION -> (call.parsedArguments as? JsonObject)
                            ?.takeUnless { call.sourceUncertain || call.definitions.size > 1 }
                            ?.let(DiagnosticRedactor::toolArgumentSummary) ?: JsonPrimitive(traceOmitted(TRACE_DISTRIBUTION))
                        resultPolicy != null -> JsonPrimitive(traceOmitted(resultPolicy))
                        call.parsedArguments != null -> redaction.structure(checkNotNull(call.parsedArguments))
                        else -> redaction.payload(call.arguments, structured = true)
                    })
                }
                if (TraceInclude.RESULTS in include) {
                    put("resultAssociation", if (resultPolicy != null) "omitted" else association.status)
                    put("resultMessageId", receipt?.id?.takeIf { resultPolicy == null }?.let(::ref))
                    put("result", projectText(receipt?.content, resultPolicy, redaction))
                    put("errorSummary", projectText(call.entry?.error, resultPolicy, redaction))
                }
                if (TraceInclude.STEPS in include) {
                    put("steps", if (resultPolicy != null) JsonPrimitive(traceOmitted(resultPolicy))
                        else redaction.structure(JsonArray(call.steps.map { stepRecord(it, redaction) })))
                }
                redaction.addReasons(this)
            }
            return redaction.finish(record)
        }

        private fun JsonObjectBuilder.callMetadata(
            row: MessageEntity, call: TraceCall, attempt: Int?, failedReceipt: Boolean = false,
        ) {
            val related = events[ref(row.id) to ref(call.id)].orEmpty()
            val entry = call.entry
            val statusEvent = related.lastOrNull {
                it.event == "tool.end" && it.fieldText("status") != "SKIPPED" &&
                    (entry == null || it.fieldText("status") == entry.status.name)
            }
            val approval = related.lastOrNull { it.event == "tool.approval" }
            put("messageId", ref(row.id))
            put("callId", ref(call.id))
            put("createdAt", entry?.createdAt ?: row.createdAt)
            put("toolName", (entry?.toolName ?: call.names.firstOrNull())?.let(DiagnosticRedactor::safeLabel))
            put("ledgerStatus", entry?.status?.name)
            put("requiresApproval", entry?.let { JsonPrimitive(it.requiresApproval) } ?: JsonNull)
            put("approvalOutcome", approval?.fieldText("approvalOutcome")?.let(DiagnosticRedactor::safeLabel))
            put("status", entry?.status?.name ?: statusEvent?.fieldText("status")?.let(DiagnosticRedactor::safeLabel)
                ?: "FAILED".takeIf { failedReceipt })
            put("errorCode", statusEvent?.fieldText("errorCode")?.let(DiagnosticRedactor::safeLabel))
            // 账本的时间差可能含审批等待，只有已记录的执行耗时视为实测值。
            val elapsed = (statusEvent?.fields?.get("elapsedMs") as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 }
            put("durationMs", elapsed?.let(::JsonPrimitive) ?: JsonNull)
            if (attempt != null) put("attempt", attempt)
        }

        private fun stepRecord(step: JsonObject, redaction: RichTraceRedaction): JsonObject = buildJsonObject {
            val name = step.text("toolName")
            val type = step.text("type")
            val omission = when {
                isSecretStep(step) -> TRACE_SECRET_TOOL
                step.text("toolCallId") == null && (name != null || type?.startsWith("tool") == true) ->
                    "unverified_step"
                else -> null
            }
            put("type", type?.let(DiagnosticRedactor::safeLabel))
            put("toolName", name?.let(DiagnosticRedactor::safeLabel))
            put("callId", step.text("toolCallId")?.let(::ref))
            put("timestamp", (step["timestamp"] as? JsonPrimitive)?.longOrNull?.let(::JsonPrimitive) ?: JsonNull)
            put("content", projectText(step.text("content"), omission, redaction))
            put("data", projectText(step.text("data"), omission, redaction))
        }

        private fun isSecretStep(step: JsonObject): Boolean {
            if (isSecretTraceTool(step.text("toolName")) || isSecretTraceTool(step.text("type"))) return true
            val arguments = traceJson(step.text("toolArgs"), deadline) as? JsonObject
            val receiptData = traceJson(step.text("data"), deadline) as? JsonObject
            return isSecretTraceCapture(arguments) || isSecretTraceTool(receiptData?.text("type")) ||
                isSecretTraceTool(receiptData?.text("kind"))
        }

        private fun hasSecretSource(row: MessageEntity, owner: TraceOwner): Boolean =
            owner.calls.values.any { it.secret } ||
                hasUnassignedSecretStep(owner) ||
                owner.calls.values.any { hasSecretReceipt(row, it) }

        private fun hasUnassignedSecretStep(owner: TraceOwner): Boolean =
            owner.steps.any { it.text("toolCallId") == null && isSecretStep(it) }

        private fun hasSecretReceipt(row: MessageEntity, call: TraceCall): Boolean =
            associate(row, call).message?.let(::isSecretReceipt) == true

        private fun payloadPolicy(call: TraceCall): String? = when {
            call.spoiler -> TRACE_SPOILER_LOCKED
            call.secret -> TRACE_SECRET_TOOL
            call.theaterState -> TRACE_THEATER_STATE
            !policy.allowText -> TRACE_DISTRIBUTION
            call.definitions.size > 1 -> "ambiguous_call"
            call.names.isEmpty() || call.sourceUncertain -> "unverified_source"
            else -> null
        }

        private fun textPolicy() = when {
            sessionLocked -> TRACE_SPOILER_LOCKED
            !policy.allowText -> TRACE_DISTRIBUTION
            else -> null
        }

        private suspend fun check() {
            coroutineContext.ensureActive()
            deadline.check()
        }
    }

    private companion object {
        const val MAX_CANDIDATES = 100
        val ROLES = setOf("user", "assistant", "tool", "system", "function", "developer")
    }
}

private class TraceCall(val id: String) {
    val definitions = mutableListOf<ToolCall>()
    val steps = mutableListOf<JsonObject>()
    var entry: ToolExecutionLedgerEntity? = null
    var arguments: String? = null
    var parsedArguments: JsonElement? = null
    var association: TraceAssociation? = null
    var spoiler: Boolean = false
    var sourceUncertain: Boolean = false
    val names = linkedSetOf<String>()
    var secret: Boolean = false
    var theaterState: Boolean = false
}

private data class TraceOwner(
    val calls: Map<String, TraceCall>,
    val steps: List<JsonObject>,
    val indexIncomplete: Boolean,
)

private data class TraceAssociation(val status: String, val message: MessageEntity? = null)

private fun projectText(source: String?, omission: String?, redaction: RichTraceRedaction): JsonElement =
    if (omission != null) JsonPrimitive(traceOmitted(omission)) else redaction.payload(source)

private fun RichTraceRedaction.addReasons(builder: JsonObjectBuilder) {
    if (reasons.isNotEmpty()) builder.put("truncatedReason", reasons.joinToString(","))
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
private fun ref(value: String): String = DiagnosticRedactor.correlationId(value)
private fun traceRecord(event: String, fields: JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject {
    put("event", event)
    fields()
}

private class TraceResponse(private val format: RichTraceFormat, var cursor: String?) {
    var header: JsonObject? = null
    var truncated: String? = null
    var failure: String? = null
    private var bytes = 0
    private var turns = 0
    private val groups = mutableListOf<List<String>>()
    val hasRecords get() = groups.isNotEmpty()

    fun append(group: List<JsonObject>): Boolean {
        val lines = group.map(::render)
        val size = lines.sumOf { it.toByteArray().size + 1 }
        if (bytes + size > ADB_TRACE_PAGE_BYTES) {
            truncated = "page_output_limit"
            return false
        }
        bytes += size
        turns += group.count { it.text("event") == "trace.turn" }
        groups += lines
        return true
    }

    fun lines(): List<String> {
        failure?.let { return error(it) }
        val start = header ?: return error("unavailable")
        return buildList {
            add(render(start))
            // 时间线从新到旧生成，详情与候选列表按自身自然顺序输出。
            val ordered = if (turns > 0) groups.asReversed() else groups
            ordered.forEach { addAll(it) }
            add(render(traceRecord("trace.end") {
                put("turnCount", turns)
                put("nextBeforeMessageId", cursor)
                truncated?.let { put("truncatedReason", it) }
            }))
        }
    }

    fun error(reason: String) = listOf(dumpStatus("diagnostics.error", reason))

    private fun render(row: JsonObject): String {
        if (format == RichTraceFormat.JSONL) return row.toString()
        return buildString {
            val timestamp = (row["createdAt"] as? JsonPrimitive)?.longOrNull?.let { Instant.ofEpochMilli(it).toString() }
            when (row.text("event")) {
                "trace.header" -> append("会话 ${row.text("sessionId")} · ${row.text("title").orEmpty()}")
                "trace.turn" -> {
                    val authorLabel = when (val kind = row.text("storyAuthorKind")) {
                        "DIRECTOR" -> "导演指令"
                        null -> row.text("role")
                        else -> kind
                    }
                    append("[$timestamp] $authorLabel")
                    if (row["isPrivate"] == JsonPrimitive(true) && row.text("storyAuthorKind") != "DIRECTOR") append(" · 私聊")
                    append(" · ${row.text("messageId")}")
                }
                "trace.tool_call", "trace.call_candidate" -> {
                    val toolName = row.text("toolName")
                    val callId = row.text("callId")
                    append("[$timestamp] 工具 ${toolName ?: callId}")
                    if (toolName != null && callId != null) append(" · $callId")
                    append(" · ${row.text("status") ?: "未知"}")
                    (row["durationMs"] as? JsonPrimitive)?.longOrNull?.let { append(" · $it ms") }
                    (row["attempt"] as? JsonPrimitive)?.longOrNull?.let { append(" · 尝试 $it") }
                }
                "trace.story_dice" -> append("判定日志 [${if (row["isSecret"] == JsonPrimitive(true)) "暗骰" else "公开"}] ${row.text("expression")} = ${row["total"]}")
                "trace.chapter_bookmark" -> append("章节存档点 · ${row.text("title").orEmpty()}")
                "trace.relation_snapshot" -> append("双向关系快照 · ${row["relations"] ?: JsonNull}")
                "trace.story_room" -> {
                    append("剧场房间 · 模式 ${row.text("participationMode") ?: "ROLEPLAY"} · 文体 ${row.text("narrativeStyle") ?: "RPG_DIALOGUE"}")
                    append(" · 画室 ${row.text("studioSessionId") ?: "无"} · 活跃场景 ${row.text("activeSceneBindingId") ?: "无"}")
                    append(" · 视角 ${row.text("activeSceneViewId") ?: "默认"} · 场景呈现 ${row.text("sceneBackdropMode") ?: "跟随全局"}")
                    append(" · 遮罩 ${row.text("sceneScrimLevel") ?: "跟随全局"} · 立绘策略 ${row.text("opaquePortraitScenePolicy") ?: "跟随全局"}")
                    append(" · 已绑场景 ${row["boundSceneCount"]} · 场景演员组 ${row["sceneCastCount"] ?: 0} · 仅主持资料 ${row["gmOnlyExternalCount"] ?: 0}")
                }
                "trace.stage_media" -> append("舞台媒体 · ${row.text("id")} · ${row.text("kind")} · ${row.text("status")} · 锚点 ${row.text("anchorMessageId")} · 已选 ${row["selected"]} · 用途 ${row.text("purpose")} · ${row.text("mediaPath") ?: "无路径"}")
                "trace.media_suggestion" -> append("舞台媒体建议 · ${row.text("id")} · ${row.text("kind")} · ${row.text("title")} · 已忽略 ${row["dismissed"]} · 用途 ${row.text("purpose")}")
                "trace.scene_change_event" -> append("分支切景 · ${row.text("anchorMessageId")} · 场景 ${row.text("sceneBindingId") ?: "无"} · 视角 ${row.text("viewId") ?: "默认"}")
                "trace.actor_soul_profile" -> append("角色灵魂档案 · ${row.text("participantId")} · ${row["soulFields"]}")
                "trace.end" -> append("消息 ${row["turnCount"]} 条 · 游标 ${row.text("nextBeforeMessageId") ?: "无"}")
                else -> if (row.text("event")?.let(DiagnosticRedactor::isTheaterEvent) == true) {
                    append(row.entries.joinToString(" · ") { (key, value) -> "$key=${value.toString()}" })
                }
            }
            for ((field, label) in TEXT_FIELDS) {
                val value = row[field]?.takeUnless { it === JsonNull } ?: continue
                append("\n  ").append(label).append("  ").append(row.text(field) ?: value.toString())
            }
        }
    }

    private companion object {
        val TEXT_FIELDS = mapOf(
            "content" to "正文", "sourceIntent" to "原始指令", "reasoning" to "思考", "arguments" to "入参", "result" to "回执",
            "steps" to "步骤", "errorSummary" to "错误", "errorCode" to "错误码",
            "contextFailure" to "上下文超限",
            "resultAssociation" to "回执关联", "truncatedReason" to "截断原因",
            "reason" to "事由", "outcome" to "结论", "note" to "备注",
        )
    }
}

/** 富轨迹投影所需的限量查询，由平台存储适配。 */
internal interface RichTraceRecords {
    fun messageIds(session: String): List<String>
    fun upperBound(session: String): Pair<String, Long>?
    fun page(session: String, before: String?, limit: Int): List<MessageEntity>
    fun message(session: String, id: String): MessageEntity?
    fun assistantBatch(session: String, after: String?, limit: Int): List<MessageEntity>
    fun ledger(session: String, assistant: String): List<ToolExecutionLedgerEntity>
    fun storyRoomLock(session: String): Boolean?
    fun storySnapshotRecords(session: String): List<JsonObject>
    fun explicitReceipt(session: String, owner: String, call: String, id: String): MessageEntity?
    fun hasOtherPossibleOwner(session: String, receipt: String, owner: String, call: String): Boolean
    fun receiptOwners(session: String, receipt: MessageEntity): List<String>
    fun precedingAssistant(session: String, receipt: String): String?
    fun receipts(session: String, owner: String, call: String, parentLinked: Boolean): List<MessageEntity>
}

internal fun dumpStatus(event: String, reason: String): String = buildJsonObject {
    put("event", event)
    put("reason", reason)
}.toString()
