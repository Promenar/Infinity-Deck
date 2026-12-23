package com.promenar.infinity.data.secret

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.*
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.repository.InteractiveInputLedger
import com.promenar.infinity.data.repository.INTERACTIVE_OUTCOME_NAME
import com.promenar.infinity.data.repository.isAsyncInteraction
import com.promenar.infinity.data.repository.ToolInvocationIdentityFactory
import com.promenar.infinity.data.repository.ToolInvocationIdentityResolution
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.domain.secret.*
import com.promenar.infinity.domain.tool.hasAsyncInteractiveWait
import com.promenar.infinity.domain.trigger.SystemTriggerMessage
import com.promenar.infinity.domain.trigger.usesSteeringDelivery
import com.promenar.infinity.startup.StartupSubsystem
import com.promenar.infinity.startup.StartupWriteBarrier
import com.promenar.infinity.ui.chat.manager.skills.SecretRequestProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.nio.CharBuffer
import java.security.MessageDigest
import java.util.UUID

data class SecretInputBatchResult(val pending: PendingSecretInput?, val messages: List<Message>)

/** 账本只保存请求与状态；续跑锚点复用现有提问恢复观察器。 */
class SecretInputLedgerRepository(
    private val database: InfinityDatabase,
    private val destinations: SecretDestinationWriter,
    private val executionGate: SessionExecutionGate? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) : SecretInputCoordinator {
    private val ledger = database.toolExecutionLedgerDao()
    private val messages = database.messageDao()
    private val sessions = database.sessionDao()
    private val interactions = InteractiveInputLedger(database)
    private val localGate = Mutex()

    private suspend fun <T> writable(sessionId: String, block: suspend () -> T): T = withContext(Dispatchers.IO) {
        StartupWriteBarrier.requireWritable(sessionId = sessionId, subsystem = StartupSubsystem.TOOL_LEDGER)
        if (executionGate != null) executionGate.withSessionMutation(sessionId, block) else localGate.withLock { block() }
    }

    override fun observePending(sessionId: String): Flow<PendingSecretInput?> =
        ledger.observeInputForSession(sessionId).map { pending(sessionId) }

    /** 只解析会话记录里的请求参数与结果；记录变化频繁，去重后才查询去向描述。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeHistory(sessionId: String): Flow<List<SecretInputRecord>> = messages.observeBySession(sessionId)
        .map(::finishedSecretRequests)
        .distinctUntilChanged()
        .mapLatest { finished ->
            finished.map { item ->
                val label = try { destinations.describeHistory(sessionId, item.request.destination).label }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { fallbackDestinationLabel(item.request.destination) }
                SecretInputRecord(sessionId, item.assistantMessageId, item.toolCallId, item.outcome, label,
                    (item.request.destination as? SecretDestination.GitCredential)?.username)
            }
        }
        .flowOn(Dispatchers.IO)

    suspend fun pending(sessionId: String): PendingSecretInput? = withContext(Dispatchers.IO) {
        database.runInDatabaseTransaction { pendingInTransaction(sessionId) }
    }

    private suspend fun pendingInTransaction(sessionId: String): PendingSecretInput? {
        val session = sessions.getById(sessionId) ?: return null
        val entry = interactions.pending(session, SecretIoLimits.REQUEST_TOOL_NAME) ?: return null
        if (entry.toolName != SecretIoLimits.REQUEST_TOOL_NAME || entry.runtimeToolId != SecretIoLimits.REQUEST_TOOL_NAME || entry.requiresApproval) return null
        val assistant = messages.getById(entry.assistantMessageId)?.takeIf { it.sessionId == sessionId && it.role == "assistant" } ?: return null
        val calls = assistant.toolCalls?.let { runCatching { Json.decodeFromString<List<ToolCall>>(it) }.getOrNull() } ?: return null
        val call = calls.singleOrNull { it.id == entry.toolCallId && it.name == SecretIoLimits.REQUEST_TOOL_NAME } ?: return null
        val arguments = com.promenar.infinity.domain.tool.ToolArgumentsValidator().validate(call.arguments)
            as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid ?: return null
        if (arguments.sha256 != entry.argumentsDigest) return null
        val request = runCatching { SecretRequestProtocol.decode(call.arguments) }.getOrNull() ?: return null
        // 已删除去向仍保留卡片以便取消；提交时重新严格校验。
        val info = try { destinations.describe(sessionId, request.destination) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { SecretDestinationInfo("去向已不可用") }
        return PendingSecretInput(sessionId, assistant.id, call.id, request, info.label,
            if (request.destination is SecretDestination.SessionEnv) SecretExposure.COMMAND_READABLE else SecretExposure.APP_ONLY,
            info.needsUsername, info.offersGitHubBrowserLogin, entry.createdAt + SecretIoLimits.INPUT_TIMEOUT_MILLIS, entry.isAsyncInteraction)
    }

    /** 与 ask_user 同样独占整个批次，普通工具不会在待输入批次内执行。 */
    suspend fun createBatch(sessionId: String, assistantMessageId: String, calls: List<ToolCall>, availableTool: ProtocolTool?): SecretInputBatchResult = writable(sessionId) {
        database.runInDatabaseTransaction {
            val assistant = messages.getById(assistantMessageId)?.takeIf { it.sessionId == sessionId && it.role == "assistant" }
                ?: error("保密输入所属助手消息不存在")
            val session = sessions.getById(sessionId) ?: error("保密输入所属会话不存在")
            val distinct = calls.distinctBy { it.id }
            val requests = distinct.filter { it.name == SecretIoLimits.REQUEST_TOOL_NAME }
            val first = requests.firstOrNull { !hasAsyncInteractiveWait(it.arguments) } ?: requests.first()
            val async = distinct.size == 1 && hasAsyncInteractiveWait(first.arguments)
            val existing = ledger.getInputForSession(sessionId)
            val persisted = ledger.get(sessionId, assistantMessageId, first.id)
            if (persisted?.status == ToolLedgerStatus.WAITING_INPUT) return@runInDatabaseTransaction SecretInputBatchResult(pendingInTransaction(sessionId), emptyList())
            val cancelledInTurn = hasCancelledSecretInputInTurn(messages.getBySession(sessionId), assistantMessageId)
            val decoded = runCatching { SecretRequestProtocol.decode(first.arguments) }
            val identity = availableTool?.takeIf { !cancelledInTurn && it.function.name == SecretIoLimits.REQUEST_TOOL_NAME && it.runtimeToolId == SecretIoLimits.REQUEST_TOOL_NAME && it.sourceId == "builtin" }
                ?.let { ToolInvocationIdentityFactory.fromPreparedToolCall(first, it, requiresApproval = false) } as? ToolInvocationIdentityResolution.Valid
            val sameToolWaiting = interactions.hasPendingAsyncConflict(sessionId, first.name)
            val conflict = sameToolWaiting || !async && (session.approvalRequest != null ||
                ledger.getAwaitingApprovalForSession(sessionId).isNotEmpty() || existing.isNotEmpty())
            val destinationFailure = if (!cancelledInTurn && decoded.isSuccess && !conflict && availableTool != null) {
                try { destinations.describe(sessionId, decoded.getOrThrow().destination); null }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: SecretIoFailure) { failure.code }
                catch (_: Exception) { "SECRET_DESTINATION_UNAVAILABLE" }
            } else null
            interactions.persistCalls(assistant, distinct, preserveExisting = cancelledInTurn || async || conflict || existing.isNotEmpty())
            val results = mutableListOf<Message>()
            distinct.forEach { call ->
                if (ledger.get(sessionId, assistantMessageId, call.id) != null) return@forEach
                val failure = when {
                    call.name != SecretIoLimits.REQUEST_TOOL_NAME -> "SECRET_INPUT_BATCH_NOT_EXECUTED"
                    cancelledInTurn -> "SECRET_CANCELLED_IN_TURN"
                    call.id != first.id -> "SECRET_INPUT_MULTIPLE_CALLS"
                    availableTool == null -> "SECRET_INPUT_UNAVAILABLE"
                    decoded.isFailure -> (decoded.exceptionOrNull() as? SecretIoFailure)?.code ?: "SECRET_INVALID_ARGUMENTS"
                    identity == null -> "SECRET_INVALID_ARGUMENTS"
                    conflict -> "SECRET_INPUT_CONFLICT"
                    destinationFailure != null -> destinationFailure
                    else -> null
                }
                val now = clock()
                val result = failure?.let { Message(id = "secret_result_${UUID.randomUUID()}", role = MessageRole.TOOL,
                    content = SecretRequestProtocol.failure(it), toolCallId = call.id, name = call.name,
                    parentMessageId = assistantMessageId, thoughtSignature = assistant.thoughtSignature, createdAt = now) }
                    ?: if (async) interactions.pendingResult(assistant, call, now) else null
                val validIdentity = identity?.identity?.takeIf { call.id == first.id }
                check(ledger.insert(ToolExecutionLedgerEntity(sessionId = sessionId, assistantMessageId = assistantMessageId,
                    toolCallId = call.id, toolName = call.name, runtimeToolId = validIdentity?.runtimeToolId ?: "secret_input_rejected",
                    argumentsDigest = validIdentity?.argumentsDigest ?: digest(call.name + "\u0000" + call.arguments),
                    definitionDigest = validIdentity?.definitionDigest ?: digest("secret_input_rejected"), requiresApproval = false,
                    status = if (failure == null) ToolLedgerStatus.WAITING_INPUT else ToolLedgerStatus.FAILED,
                    resultMessageId = result?.id, error = failure, createdAt = now, updatedAt = now)) != -1L)
                if (result != null) { messages.insert(result.toEntity(sessionId)); results += result }
            }
            if (!async && ledger.get(sessionId, assistantMessageId, first.id)?.status == ToolLedgerStatus.WAITING_INPUT) {
                check(sessions.updateToolApprovalState(sessionId, null, LoopStatus.WAITING_FOR_INPUT.toSerializedName(), clock()) == 1)
            }
            SecretInputBatchResult(pendingInTransaction(sessionId)?.takeIf { it.assistantMessageId == assistantMessageId && it.toolCallId == first.id }, results)
        }
    }

    override suspend fun submit(expected: PendingSecretInput, value: CharArray, username: String?): SecretInputOutcome? {
        var bytes: ByteArray? = null
        return try {
            writable(expected.sessionId) {
                val current = database.runInDatabaseTransaction { pendingInTransaction(expected.sessionId) } ?: return@writable null
                if (!sameRequest(current, expected)) return@writable null
                if (clock() >= current.expiresAtMillis) return@writable database.runInDatabaseTransaction { finish(current, SecretInputOutcome.Expired) }
                val encoded = Charsets.UTF_8.encode(CharBuffer.wrap(value))
                bytes = ByteArray(encoded.remaining()).also(encoded::get)
                if (encoded.hasArray()) encoded.array().fill(0)
                if (bytes!!.isEmpty() || bytes!!.size > SecretIoLimits.MAX_SECRET_BYTES) return@writable failed("SECRET_INVALID_VALUE")
                try {
                    destinations.describe(expected.sessionId, current.request.destination)
                    // 会话修改门禁覆盖落地与结果提交；外部凭据仓库和终端 IO 不占用 Room 事务。
                    withContext(NonCancellable) {
                        destinations.write(expected.sessionId, current.request.destination, bytes!!, username)
                        database.runInDatabaseTransaction { finish(current, SecretInputOutcome.Saved(destinationType(current.request.destination))) }
                    }
                } catch (cancelled: CancellationException) { throw cancelled
                } catch (failure: SecretIoFailure) { failed(failure.code)
                } catch (_: Exception) { failed("SECRET_WRITE_FAILED") }
            }
        } finally { value.fill('\u0000'); bytes?.fill(0) }
    }

    suspend fun cancelForSession(
        sessionId: String,
        assistantMessageId: String? = null,
        toolCallId: String? = null,
    ): List<Message> = writable(sessionId) {
        database.runInDatabaseTransaction {
            interactions.cancel(sessionId, clock(), toolName = SecretIoLimits.REQUEST_TOOL_NAME,
                assistantMessageId = assistantMessageId, toolCallId = toolCallId)
        }
    }

    override suspend fun cancel(expected: PendingSecretInput): SecretInputOutcome? = writable(expected.sessionId) {
        database.runInDatabaseTransaction {
            val current = pendingInTransaction(expected.sessionId) ?: return@runInDatabaseTransaction null
            if (!sameRequest(current, expected)) return@runInDatabaseTransaction null
            finish(current, if (clock() >= current.expiresAtMillis) SecretInputOutcome.Expired else SecretInputOutcome.Cancelled)
        }
    }

    override suspend fun completeWithGitHubLogin(expected: PendingSecretInput): SecretInputOutcome? = writable(expected.sessionId) {
        val current = database.runInDatabaseTransaction { pendingInTransaction(expected.sessionId) } ?: return@writable null
        if (!sameRequest(current, expected) || !destinations.satisfiedByGitHubLogin(current.request.destination)) return@writable null
        database.runInDatabaseTransaction {
            if (clock() >= current.expiresAtMillis) finish(current, SecretInputOutcome.Expired)
            else finish(current, SecretInputOutcome.Saved(destinationType(current.request.destination)))
        }
    }

    suspend fun expirePending() = withContext(Dispatchers.IO) {
        ledger.getAllInput().filter { it.toolName == SecretIoLimits.REQUEST_TOOL_NAME && it.status == ToolLedgerStatus.WAITING_INPUT &&
            clock() >= it.createdAt + SecretIoLimits.INPUT_TIMEOUT_MILLIS }.forEach { entry ->
            writable(entry.sessionId) {
                database.runInDatabaseTransaction {
                    pendingInTransaction(entry.sessionId)?.takeIf {
                        it.assistantMessageId == entry.assistantMessageId && it.toolCallId == entry.toolCallId && clock() >= it.expiresAtMillis
                    }?.let { finish(it, SecretInputOutcome.Expired) }
                }
            }
        }
    }

    /** 调用方已经持有会话事务；这里不接收任何保密值。 */
    private suspend fun finish(expected: PendingSecretInput, outcome: SecretInputOutcome): SecretInputOutcome? {
        val now = clock()
        val content = Json.encodeToString<SecretInputOutcome>(outcome)
        if (expected.isAsync) {
            val entry = ledger.get(expected.sessionId, expected.assistantMessageId, expected.toolCallId) ?: return null
            interactions.finishAsync(entry, content, now) ?: return null
            return outcome
        }
        val assistant = messages.getById(expected.assistantMessageId) ?: return null
        val user = assistant.parentMessageId?.let { messages.getById(it) }?.takeIf { it.sessionId == expected.sessionId && it.role == "user" }
            ?: messages.getBySession(expected.sessionId).takeWhile { it.id != assistant.id }.lastOrNull { it.role == "user" }
            ?: error("保密输入缺少所属用户消息")
        val result = Message(id = "secret_result_${UUID.randomUUID()}", role = MessageRole.TOOL,
            content = content, toolCallId = expected.toolCallId, name = SecretIoLimits.REQUEST_TOOL_NAME,
            parentMessageId = assistant.id, thoughtSignature = assistant.thoughtSignature, createdAt = now)
        if (ledger.decideTerminal(expected.sessionId, assistant.id, expected.toolCallId, setOf(ToolLedgerStatus.WAITING_INPUT),
                ToolLedgerStatus.INPUT_ANSWERED, result.id, null, now) != 1) return null
        val session = sessions.getById(expected.sessionId) ?: error("保密输入所属会话不存在")
        sessions.updateRow(session.copy(sessionAutoWakeCount = 0, sessionAutoProcessingPaused = false))
        messages.insert(result.toEntity(expected.sessionId))
        // ask_user 的观察器、首回合消费及启动恢复均以此锚点恢复，不需要界面包重复维护生成入口。
        messages.insert(Message(id = "ask_resume_${result.id}", role = MessageRole.ASSISTANT, content = "",
            parentMessageId = user.id, modelId = assistant.modelId, createdAt = now + 1).toEntity(expected.sessionId))
        check(sessions.updateToolApprovalState(expected.sessionId, null, LoopStatus.INPUT_ANSWERED.toSerializedName(), now) == 1)
        return outcome
    }

    private fun sameRequest(a: PendingSecretInput, b: PendingSecretInput) = a.sessionId == b.sessionId &&
        a.assistantMessageId == b.assistantMessageId && a.toolCallId == b.toolCallId && a.request == b.request && a.expiresAtMillis == b.expiresAtMillis && a.isAsync == b.isAsync
    private fun failed(code: String) = SecretInputOutcome.Failed(code, "保密信息未保存，请检查去向后重试。")
    private fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}

private fun isCancelledSecretEnvelope(content: String): Boolean = runCatching {
    val envelope = Json.parseToJsonElement(content) as? JsonObject ?: return@runCatching false
    if ((envelope["tool"] as? JsonPrimitive)?.content != SecretIoLimits.REQUEST_TOOL_NAME) return@runCatching false
    Json.decodeFromJsonElement<SecretInputOutcome>(envelope.getValue("result")) == SecretInputOutcome.Cancelled
}.getOrDefault(false)

private fun isCancelledSecretInput(role: String, name: String?, content: String): Boolean =
    when {
        role == "tool" && name == SecretIoLimits.REQUEST_TOOL_NAME ->
            runCatching { Json.decodeFromString<SecretInputOutcome>(content) == SecretInputOutcome.Cancelled }.getOrDefault(false)
        role == "system" && name == INTERACTIVE_OUTCOME_NAME -> isCancelledSecretEnvelope(content)
        // 活跃续跑可能先收到内部投递消息，原始异步回执尚未进入内存。
        role == "user" && name == SystemTriggerMessage.INTERACTIVE_DELIVERY_NAME ->
            SystemTriggerMessage.parse(content)?.takeIf { it.sourceId.startsWith(SystemTriggerMessage.INTERACTIVE_SOURCE_PREFIX) }
                ?.body?.lineSequence()?.any(::isCancelledSecretEnvelope) == true
        else -> false
    }

/** 步骤间的系统投递与异步交互续跑均属于原来的用户轮次。 */
private fun isSecretUserTurnBoundary(role: String, name: String?, content: String): Boolean {
    if (role != "user") return false
    if (!SystemTriggerMessage.isDeliveryMessage(name)) return true
    val delivery = SystemTriggerMessage.parse(content) ?: return true
    return !delivery.kind.usesSteeringDelivery ||
        (name != SystemTriggerMessage.INTERACTIVE_DELIVERY_NAME && delivery.consumerAssistantId == null)
}

internal fun hasCancelledSecretInputInCurrentTurn(messages: List<Message>): Boolean =
    messages.asReversed().asSequence().takeWhile { !isSecretUserTurnBoundary(it.role.toSerializedName(), it.name, it.content) }
        .any { isCancelledSecretInput(it.role.toSerializedName(), it.name, it.content) }

/** 账本按助手消息所属的用户轮次判定，避免历史轮次与后续轮次相互影响。 */
internal fun hasCancelledSecretInputInTurn(messages: List<MessageEntity>, assistantMessageId: String): Boolean {
    val assistantIndex = messages.indexOfFirst { it.id == assistantMessageId && it.role == "assistant" }
    if (assistantIndex < 0) return false
    val assistant = messages[assistantIndex]
    val preceding = messages.subList(0, assistantIndex)
    val userIndex = preceding.indexOfLast {
        it.id == assistant.parentMessageId && isSecretUserTurnBoundary(it.role, it.name, it.content)
    }.takeIf { it >= 0 } ?: preceding.indexOfLast { isSecretUserTurnBoundary(it.role, it.name, it.content) }
    return messages.asSequence().drop(userIndex + 1).takeWhile { !isSecretUserTurnBoundary(it.role, it.name, it.content) }
        .any { isCancelledSecretInput(it.role, it.name, it.content) }
}

internal data class FinishedSecretRequest(
    val assistantMessageId: String,
    val toolCallId: String,
    val request: SecretInputRequest,
    val outcome: SecretInputOutcome,
)

/** 会话记录里已保存、已取消或已过期的请求，按结果写入顺序；参数被拒绝的失败结果仍以工具行展示。 */
internal fun finishedSecretRequests(entities: List<MessageEntity>): List<FinishedSecretRequest> {
    val results = entities.filter {
        it.role == "tool" && it.name == SecretIoLimits.REQUEST_TOOL_NAME || it.role == "system" && it.name == INTERACTIVE_OUTCOME_NAME
    }
    if (results.isEmpty()) return emptyList()
    val assistants = entities.filter { it.role == "assistant" }.associateBy { it.id }
    return results.mapNotNull { result ->
        val envelope = if (result.name == INTERACTIVE_OUTCOME_NAME) {
            val parsed = runCatching { Json.parseToJsonElement(result.content) as? JsonObject }.getOrNull() ?: return@mapNotNull null
            if ((parsed["tool"] as? JsonPrimitive)?.content != SecretIoLimits.REQUEST_TOOL_NAME) return@mapNotNull null
            parsed
        } else null
        val toolCallId = (envelope?.get("tool_call_id") as? JsonPrimitive)?.content ?: result.toolCallId
        val outcome = runCatching {
            if (envelope == null) Json.decodeFromString<SecretInputOutcome>(result.content)
            else Json.decodeFromJsonElement<SecretInputOutcome>(envelope.getValue("result"))
        }.getOrNull()?.takeUnless { it is SecretInputOutcome.Failed } ?: return@mapNotNull null
        val call = assistants[result.parentMessageId]?.toolCalls
            ?.let { runCatching { Json.decodeFromString<List<ToolCall>>(it) }.getOrNull() }
            ?.firstOrNull { it.id == toolCallId && it.name == SecretIoLimits.REQUEST_TOOL_NAME } ?: return@mapNotNull null
        val request = runCatching { SecretRequestProtocol.decode(call.arguments) }.getOrNull() ?: return@mapNotNull null
        FinishedSecretRequest(result.parentMessageId!!, call.id, request, outcome)
    }.distinctBy { it.assistantMessageId to it.toolCallId }
}

/** 去向不可用时，回执退回到只取自请求参数的描述。 */
internal fun fallbackDestinationLabel(destination: SecretDestination): String = when (destination) {
    is SecretDestination.GitCredential -> "Git 凭据 · ${destination.host}"
    is SecretDestination.SshHost -> "SSH 主机 · " + if (destination.field == SshSecretField.PASSWORD) "登录密码" else "私钥口令"
    is SecretDestination.ProviderApiKey -> "模型服务商 · API Key"
    is SecretDestination.JobInput -> secretJobInputLabel(destination.jobId, null, null)
    is SecretDestination.SessionEnv -> "本会话环境变量 $${destination.name}"
}

internal fun destinationType(destination: SecretDestination): String = when (destination) {
    is SecretDestination.GitCredential -> "git_credential"
    is SecretDestination.SshHost -> "ssh_host"
    is SecretDestination.ProviderApiKey -> "provider_api_key"
    is SecretDestination.JobInput -> "job_input"
    is SecretDestination.SessionEnv -> "session_env"
}
