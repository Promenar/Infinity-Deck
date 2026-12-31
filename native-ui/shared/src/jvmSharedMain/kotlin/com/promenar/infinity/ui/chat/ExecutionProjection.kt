package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.generation.isContextCompactionNotice
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.ssh.shellQuote
import com.promenar.infinity.data.workspace.isWorkspaceSwitchNotice
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.domain.schedule.ScheduleRunResult
import com.promenar.infinity.domain.schedule.ScheduleTrigger
import com.promenar.infinity.domain.schedule.ScheduledTask
import com.promenar.infinity.domain.tool.GitExecArguments
import com.promenar.infinity.domain.trigger.SystemTurnKind
import com.promenar.infinity.startup.diagnostics.AdbTraceRedactor
import com.promenar.infinity.startup.diagnostics.isSecretTraceCapture
import com.promenar.infinity.startup.diagnostics.isSecretTraceTool
import com.promenar.infinity.ui.chat.ExecutionStatus.*
import com.promenar.infinity.ui.chat.manager.ToolFailureSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

private val commandTools = setOf("shell_exec", "python_exec", "ssh_exec", "termux_exec", "git_exec", "python_sandbox")
private val transferTools = setOf("sftp_upload", "sftp_download")
private const val MAX_SOURCE = 64 * 1024
private val plainArgument = Regex("[a-zA-Z0-9_@%+=:,./-]+")
private val credentialFlag = Regex("""(?i)(?:^|\s)(?:sshpass|--(?:user|proxy-user|pass|oauth2-bearer)\b|-u\s*["']?[^:\s]+:)""")
private val titleWhitespace = Regex("""\s+""")

private fun String?.executionJson(): JsonObject? {
    if (this == null || length > MAX_SOURCE || !trimStart().startsWith('{') || !AdbTraceRedactor.hasBoundedNesting(this)) return null
    return runCatching { Json.parseToJsonElement(this) as? JsonObject }.getOrNull()
}

private fun JsonObject?.text(key: String): String? =
    (this?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

/** 只处理允许展示的字段，先清洗完整字符串，避免截断凭据之后无法识别。 */
internal fun executionText(text: String?): String? =
    text?.takeIf { it.length <= MAX_SOURCE && it.isNotBlank() }?.let {
        if (credentialFlag.containsMatchIn(it)) null else AdbTraceRedactor.redactTextSecrets(it)
    }

private fun JsonObject.commandText(toolName: String): String? {
    if (toolName != GitExecArguments.TOOL_NAME) return text("command") ?: text("code")
    val argv = get("args") as? JsonArray ?: return null
    if (argv.size !in 1..GitExecArguments.MAX_ARGS) return null
    return buildString {
        append("git")
        for (value in argv) {
            val argument = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            append(' ').append(if (plainArgument.matches(argument)) argument else shellQuote(argument))
        }
    }
}

private fun privateTool(name: String?) = isSecretTraceTool(name) || name?.substringAfterLast("::").equals("secret_tool", ignoreCase = true)

private fun JsonObject.privateArguments(): Boolean =
    isSecretTraceCapture(this) || keys.any(AdbTraceRedactor::isSecretKey) || text("stdin") != null

internal fun isPrivateExecution(toolName: String?, arguments: String?): Boolean {
    if (privateTool(toolName)) return true
    if (arguments == null) return false
    val args = arguments.executionJson() ?: return true
    if (args.privateArguments()) return true
    val command = toolName?.takeIf { it in commandTools }?.let(args::commandText)
    return command != executionText(command)
}

internal data class ExecutionAnchor(val number: Int, val userMessageId: String, val timed: Boolean)

internal fun Message.isExecutionMessage(): Boolean =
    !SessionMessageStore.isInternal(name) && !isSessionTimelineRecord && !isWorkspaceSwitchNotice && !isContextCompactionNotice

/** 主会话与子代理共用定位规则。显式父消息缺失时不借用相邻问题。 */
internal class ExecutionTurns {
    private var number = 0
    private var current: ExecutionAnchor? = null
    private val anchors = mutableMapOf<String, ExecutionAnchor>()

    fun accept(message: Message, receiptOwner: String? = null): ExecutionAnchor? {
        val anchor = when (message.role) {
            MessageRole.USER -> ExecutionAnchor(++number, message.id, message.systemTrigger?.kind == SystemTurnKind.SCHEDULE)
                .also { current = it }
            MessageRole.ASSISTANT -> if (message.parentMessageId == null) current else anchors[message.parentMessageId]
            MessageRole.TOOL -> (message.parentMessageId ?: receiptOwner)?.let { anchors[it] }
            MessageRole.SYSTEM -> null
        }
        if (anchor != null) anchors[message.id] = anchor
        return anchor
    }

    operator fun get(id: String) = anchors[id]
}

/** 执行投影粒度：总览页仅需计数、状态与最近标题，执行详情页才执行大段 stdout/stderr 全量脱敏。 */
internal enum class ExecutionProjectionMode {
    SUMMARY,
    FULL,
}

/** 计算字符串轻量内容指纹，不保留大段原始文本。 */
internal fun executionContentSignature(value: String?): Long {
    if (value == null) return -1L
    val len = value.length
    val h1 = value.hashCode().toLong() and 0xFFFFFFFFL
    val sample = if (len == 0) {
        0L
    } else {
        ((value[0].code.toLong() and 0xFFL) shl 24) or
            ((value[len ushr 1].code.toLong() and 0xFFL) shl 16) or
            ((value[len - 1].code.toLong() and 0xFFL) shl 8) or
            (len.toLong() and 0xFFL)
    }
    return (h1 shl 32) xor sample xor (len.toLong() shl 17)
}

internal data class ExecutionRowCacheKey(
    val messageId: String,
    val callId: String,
    val stepId: String?,
    val mode: ExecutionProjectionMode,
    val stepContentSignature: Long,
)

/**
 * 线程安全的进程级有界 LRU 缓存（默认 512 条）：按 `(messageId, stepId, stepContentSignature)` 复用
 * 已脱敏的 [ExecutionRecord]，切会话或单条刷新时避免对历史调用重复解析 JSON 与正则脱敏。
 */
internal class ExecutionProjectionCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    internal data class CachedEntry(val record: ExecutionRecord?)

    private val lock = Any()
    private val entries = object : LinkedHashMap<ExecutionRowCacheKey, CachedEntry>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<ExecutionRowCacheKey, CachedEntry>?,
        ): Boolean = size > maxEntries
    }

    fun get(key: ExecutionRowCacheKey): CachedEntry? = synchronized(lock) { entries[key] }

    fun put(key: ExecutionRowCacheKey, record: ExecutionRecord?) {
        synchronized(lock) {
            entries[key] = CachedEntry(record)
        }
    }

    fun clear() = synchronized(lock) { entries.clear() }

    fun size(): Int = synchronized(lock) { entries.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 512
        val shared = ExecutionProjectionCache()
    }
}

private class ExecutionCallSource(val owner: Message, val callId: String, val anchor: ExecutionAnchor?) {
    var call: ToolCall? = null
    var invocation: ToolInvocationPresentation? = null
    var ledger: ToolExecutionLedgerEntity? = null
    var receipt: Message? = null
}

/** 每个调用以助手消息和调用编号共同定位。跨轮延迟回执有父消息时，绝不按最近提问重新归属。 */
internal fun projectExecutions(
    messages: List<Message>,
    jobs: List<BackgroundJob>,
    schedules: List<ScheduledTask>,
    generating: Boolean,
    ledger: List<ToolExecutionLedgerEntity> = emptyList(),
    activeKeys: Set<String> = emptySet(),
    mode: ExecutionProjectionMode = ExecutionProjectionMode.FULL,
    cache: ExecutionProjectionCache = ExecutionProjectionCache.shared,
): List<ExecutionRecord> {
    val sources = linkedMapOf<Pair<String, String>, ExecutionCallSource>()
    val entries = ledger.groupBy { it.assistantMessageId }
    val resultOwners = ledger.mapNotNull { entry -> entry.resultMessageId?.let { it to entry } }.toMap()
    val anchors = ExecutionTurns()
    var assistant: Message? = null
    val owners = mutableMapOf<String, Message>()
    val receipts = mutableListOf<Pair<Message, String>>()
    // 历史日志可以回看，但切换工作区前的相对路径不得解析到当前目录。
    val lastSwitch = messages.indexOfLast { it.isWorkspaceSwitchNotice }
    val previousOwners = if (lastSwitch < 0) emptySet() else
        messages.take(lastSwitch).filter { it.role == MessageRole.ASSISTANT }.mapTo(hashSetOf()) { it.id }
    for (message in messages) {
        if (!message.isExecutionMessage()) continue
        val receiptOwner = if (message.role == MessageRole.TOOL) {
            message.parentMessageId ?: resultOwners[message.id]?.assistantMessageId ?: assistant?.id
        } else null
        val anchor = anchors.accept(message, receiptOwner)
        when (message.role) {
            MessageRole.USER -> assistant = null
            MessageRole.ASSISTANT -> {
                assistant = message
                owners[message.id] = message
                fun source(id: String) = sources.getOrPut(message.id to id) { ExecutionCallSource(message, id, anchor) }
                val calls = message.toolCalls.orEmpty()
                calls.forEach { source(it.id).call = it }
                entries[message.id].orEmpty().forEach { source(it.toolCallId).ledger = it }
                for (group in toolInvocations(message.executionSteps.orEmpty())) {
                    val id = group.steps.firstNotNullOfOrNull { it.toolCallId?.takeIf(String::isNotBlank) }
                        ?: calls.firstOrNull {
                            it.name == group.name && sources[message.id to it.id]?.invocation == null
                        }?.id ?: "step:${group.steps.first().id}"
                    source(id).invocation = group
                }
            }
            MessageRole.TOOL -> if (receiptOwner != null) receipts += message to receiptOwner
            MessageRole.SYSTEM -> Unit
        }
    }
    for ((message, parent) in receipts) {
        val owner = owners[parent] ?: continue
        val callId = message.toolCallId ?: resultOwners[message.id]?.toolCallId ?: continue
        val source = sources.getOrPut(parent to callId) { ExecutionCallSource(owner, callId, anchors[parent]) }
        val expected = source.ledger?.resultMessageId
        if (expected == null || expected == message.id) source.receipt = message
    }

    val remaining = jobs.associateByTo(mutableMapOf()) { it.id }
    val byStep = jobs.groupBy { it.originStepId }
    val hasAnyUnlinkedJob = jobs.any { it.originStepId == null }
    val records = mutableListOf<ExecutionRecord>()
    for (source in sources.values) {
        val row = source.project(
            current = generating && assistant === source.owner,
            activeKeys = activeKeys,
            remaining = remaining,
            jobsByStep = byStep,
            hasAnyUnlinkedJob = hasAnyUnlinkedJob,
            mode = mode,
            cache = cache,
        )
        if (row != null) {
            val info = row.logInfo
            records += if (info?.sourceBase != null && source.owner.id in previousOwners)
                row.copy(logInfo = info.copy(sourceBase = null)) else row
        }
    }
    remaining.values.forEach { records += it.standaloneRecord() }
    schedules.distinctBy { it.id }.forEach { records += it.scheduleRecord() }
    return records.sortedByDescending { it.start }
}

private fun ExecutionCallSource.buildCacheKey(
    mode: ExecutionProjectionMode,
    current: Boolean,
    isLive: Boolean,
    isPendingApproval: Boolean,
): ExecutionRowCacheKey {
    val entry = ledger
    val step = invocation?.call
    val result = invocation?.results?.lastOrNull()
    val message = receipt
    var sig = 1125899906842597L
    fun mix(value: Long) {
        sig = (sig * 31L) xor value
    }
    fun mixStr(value: String?) {
        mix(executionContentSignature(value))
    }
    mix(owner.createdAt)
    mixStr(call?.name)
    mixStr(call?.arguments)
    mixStr(step?.toolName)
    mixStr(step?.toolArgs)
    mix(step?.timestamp ?: -1L)
    mixStr(invocation?.name)
    mix(if (invocation?.failed == true) 1L else 0L)
    mix(if (invocation?.complete == true) 1L else 0L)
    mixStr(result?.id)
    mixStr(result?.toolName)
    mixStr(result?.content)
    mixStr(result?.data)
    mix(result?.timestamp ?: -1L)
    mixStr(message?.id)
    mixStr(message?.name)
    mixStr(message?.content)
    mix(if (message?.isError == true) 1L else 0L)
    mixStr(message?.status)
    mix(message?.createdAt ?: -1L)
    mixStr(entry?.toolName)
    mixStr(entry?.runtimeToolId)
    mix(entry?.status?.ordinal?.toLong() ?: -1L)
    mix(entry?.createdAt ?: -1L)
    mix(entry?.updatedAt ?: -1L)
    mix(anchor?.number?.toLong() ?: -1L)
    mixStr(anchor?.userMessageId)
    mix(if (anchor?.timed == true) 1L else 0L)
    mix((if (current) 1L else 0L) or (if (isLive) 2L else 0L) or (if (isPendingApproval) 4L else 0L))
    return ExecutionRowCacheKey(
        messageId = owner.id,
        callId = callId,
        stepId = step?.id,
        mode = mode,
        stepContentSignature = sig,
    )
}

private fun ExecutionCallSource.project(
    current: Boolean,
    activeKeys: Set<String>,
    remaining: MutableMap<String, BackgroundJob>,
    jobsByStep: Map<String?, List<BackgroundJob>>,
    hasAnyUnlinkedJob: Boolean,
    mode: ExecutionProjectionMode,
    cache: ExecutionProjectionCache,
): ExecutionRecord? {
    val entry = ledger
    val step = invocation?.call
    val result = invocation?.results?.lastOrNull()
    val message = receipt
    val content = message?.content?.takeIf(String::isNotBlank) ?: result?.content
    // 无关联后台作业时优先查进程级 LRU，避免重复解析 64KB JSON 与正则脱敏。
    val mayAttachJob = remaining.isNotEmpty() && (
        (step?.id != null && jobsByStep[step.id]?.singleOrNull() != null) ||
            (hasAnyUnlinkedJob && content?.contains("\"job_id\"") == true)
        )
    val cacheKey = if (!mayAttachJob) {
        buildCacheKey(
            mode = mode,
            current = current,
            isLive = step?.id != null && step.id in activeKeys,
            isPendingApproval = callId in owner.pendingApprovalToolIds.orEmpty(),
        )
    } else null
    if (cacheKey != null) {
        cache.get(cacheKey)?.let { return it.record }
    }
    val names = listOfNotNull(call?.name, step?.toolName, entry?.toolName, message?.name, result?.toolName)
    val name = names.firstOrNull() ?: invocation?.name ?: run {
        if (cacheKey != null) cache.put(cacheKey, null)
        return null
    }
    val command = name in commandTools
    val rawArgs = call?.arguments ?: step?.toolArgs
    val args = rawArgs.executionJson()
    val metadata = if (command || name in transferTools || content?.contains("\"job_id\"") == true)
        content?.removePrefix(ToolFailureSummary.PREFIX).executionJson() else null
    // 查询、等待、停止等回执中的 job_id 是操作对象，不是这条调用创建的作业。
    val jobId = metadata.text("job_id")?.takeIf {
        command || name in transferTools || (metadata.text("runner") == "in_app" && !name.startsWith("job_"))
    }
    val associated = step?.id?.let { jobsByStep[it]?.singleOrNull() }
        ?: jobId?.let { remaining[it] }?.takeIf { it.originStepId == null }
    val job = associated?.let { remaining.remove(it.id) }
    val receiptData = result?.data.executionJson()
    if (names.any(::privateTool) || privateTool(entry?.runtimeToolId) || privateTool(name) ||
        message?.id?.startsWith("secret_result_") == true || privateTool(receiptData.text("kind")) ||
        privateTool(receiptData.text("type"))) {
        if (cacheKey != null) cache.put(cacheKey, null)
        return null
    }

    // 输入含敏感值时，输出也可能回显该值，整组隐藏并断开实时通道。
    val rawCommand = if (command) args?.commandText(name) else null
    val safeCommand = executionText(rawCommand)
    val hidden = safeCommand != rawCommand || (rawArgs != null && (args == null || args.privateArguments())) ||
        (step?.toolArgs != null && step.toolArgs != rawArgs && isPrivateExecution(name, step.toolArgs))
    val toolName = executionText(name) ?: run {
        if (cacheKey != null) cache.put(cacheKey, null)
        return null
    }
    val source = safeCommand?.takeUnless { hidden }
    val title = if (!hidden && command) {
        executionText(args.text("title"))?.replace(titleWhitespace, " ")?.trim()?.take(40)
    } else null
    val live = step?.id?.takeIf { !hidden && it in activeKeys }
    val background = jobId != null || (job != null && args.text("background") == "true")
    val exit = if (command) (metadata?.get("exit_code") as? JsonPrimitive)?.intOrNull else null
    val status = executionStatus(content, metadata, exit, job, command, current, live != null)
    val begin = step?.timestamp?.takeIf { it > 0 } ?: entry?.createdAt ?: owner.createdAt
    val start = job?.startedAtMillis ?: begin
    val end = if (job != null) job.endedAtMillis else result?.timestamp ?: message?.createdAt ?: entry?.updatedAt
    val includeFullDetails = mode == ExecutionProjectionMode.FULL
    val includeOutput = includeFullDetails && command && !hidden
    val stdout = if (includeOutput) executionText(metadata.text("stdout")) else null
    val stderr = if (includeOutput) executionText(metadata.text("stderr")) else null
    val output = when {
        stdout == null -> stderr
        stderr == null -> stdout
        stdout.endsWith('\n') || stdout.endsWith('\r') -> stdout + stderr
        else -> "$stdout\n$stderr"
    }
    val logInfo = output?.let {
        val truncated = listOf("truncated", "stdout_truncated", "stderr_truncated").any { key ->
            (metadata?.get(key) as? JsonPrimitive)?.booleanOrNull == true
        } || stdout?.startsWith("…(已截断，原始 ") == true || stderr?.startsWith("…(已截断，原始 ") == true
        val cwd = args.text("cwd")
        ExecutionLogInfo(
            stderrStart = stderr?.let { output.length - it.length },
            truncated = truncated,
            sourceBase = when {
                name == "ssh_exec" || name == "termux_exec" || args.text("host") != null -> null
                cwd == null || cwd == "." -> ""
                else -> executionText(cwd)?.takeIf { it == cwd }?.removePrefix("./")?.trimEnd('/')
                    ?.takeIf(::isExecutionRelativePath)
            },
        )
    }
    val record = ExecutionRecord(
        id = "call:${owner.id.length}:${owner.id}:$callId",
        title = title ?: source?.lineSequence()?.firstOrNull()?.take(80) ?: toolName,
        command = source ?: toolName,
        status = status, start = start,
        turn = anchor?.number, userMessageId = anchor?.userMessageId,
        duration = end?.minus(start)?.takeIf { it >= 0 && status.terminal },
        output = output, logInfo = logInfo, exitCode = job?.exitCode ?: exit,
        host = if (includeFullDetails && !hidden && (name == "ssh_exec" || name in transferTools)) {
            executionText(args.text("host") ?: job?.remoteHost)
        } else null,
        timed = anchor?.timed == true, tool = !command, background = background,
        job = if (includeFullDetails) job?.takeUnless { hidden }?.forDisplay() else null,
        liveKey = live?.takeIf { status == RUNNING && !background },
    )
    if (cacheKey != null) cache.put(cacheKey, record)
    return record
}

private fun ExecutionCallSource.executionStatus(
    content: String?, metadata: JsonObject?, exit: Int?, job: BackgroundJob?,
    command: Boolean, current: Boolean, live: Boolean,
): ExecutionStatus {
    val state = ledger?.status
    val code = metadata.text("error_code")
    return when {
        state == ToolLedgerStatus.REJECTED || content == "工具执行已拒绝。" || content == "用户未授权" ||
            receipt?.id?.startsWith("tool_shield_") == true || receipt?.id?.startsWith("diagnostic_rejected_") == true ||
            content?.startsWith("ACCESS_DENIED：") == true -> REJECTED
        state == ToolLedgerStatus.CANCELLED || content == "工具执行已取消。" -> CANCELLED
        state == ToolLedgerStatus.TIMED_OUT || content == "工具审批已超时。" -> TIMEOUT
        state == ToolLedgerStatus.PENDING_APPROVAL || state == ToolLedgerStatus.WAITING_INPUT -> WAITING
        state == ToolLedgerStatus.APPROVED -> QUEUED
        job != null -> job.jobStatus()
        command && (metadata?.get("timed_out") as? JsonPrimitive)?.booleanOrNull == true -> TIMEOUT
        code == "EXEC_STOPPED" || code == "SSH_STOPPED" -> STOPPED
        state == ToolLedgerStatus.FAILED || invocation?.failed == true || receipt?.isError == true ||
            receipt?.status == "error" || receipt?.status == "failed" ||
            content?.startsWith(ToolFailureSummary.PREFIX) == true || content == "工具执行失败，请检查工具参数与配置后重试。" ||
            (command && code != null) ||
            (exit != null && exit != 0) -> FAILED
        (command || metadata.text("runner") == "in_app" && call?.name?.startsWith("job_") != true) &&
            metadata.text("state") == "running" -> UNKNOWN
        exit == 0 -> DONE
        state == ToolLedgerStatus.SUCCEEDED || state == ToolLedgerStatus.INPUT_ANSWERED ||
            receipt != null || invocation?.complete == true -> if (command) UNKNOWN else DONE
        live || state == ToolLedgerStatus.RUNNING -> RUNNING
        callId in owner.pendingApprovalToolIds.orEmpty() -> WAITING
        current && invocation?.call != null -> RUNNING
        current -> QUEUED
        else -> INTERRUPTED
    }
}

private fun BackgroundJob.jobStatus(): ExecutionStatus = when (state) {
    BackgroundJobState.RUNNING -> RUNNING
    BackgroundJobState.FAILED -> FAILED
    BackgroundJobState.INTERRUPTED -> INTERRUPTED
    BackgroundJobState.STOPPED -> STOPPED
    BackgroundJobState.TIMED_OUT -> TIMEOUT
    BackgroundJobState.EXITED -> when {
        exitCode != null -> if (exitCode == 0) DONE else FAILED
        runner == BackgroundJobRunner.IN_APP || transfer != null -> DONE
        else -> UNKNOWN
    }
}

private fun BackgroundJob.forDisplay() = copy(
    summary = executionText(summary).orEmpty(), title = executionText(title), remoteHost = executionText(remoteHost),
    transfer = transfer?.copy(localPath = executionText(transfer.localPath).orEmpty(),
        remotePath = executionText(transfer.remotePath).orEmpty()),
)

private fun BackgroundJob.standaloneRecord(): ExecutionRecord {
    val safe = forDisplay()
    return ExecutionRecord(
        id = "job:$id", title = safe.displayLabel(), command = safe.summary, status = jobStatus(),
        start = startedAtMillis, duration = endedAtMillis?.minus(startedAtMillis)?.takeIf { it >= 0 },
        exitCode = exitCode, host = safe.remoteHost, tool = transfer != null || runner == BackgroundJobRunner.IN_APP,
        background = true, job = safe,
    )
}

private fun ScheduledTask.scheduleRecord(): ExecutionRecord {
    val finished = (trigger is ScheduleTrigger.Once && runCount > 0) || (maxRuns != null && runCount >= maxRuns)
    val status = when {
        enabled && lastFiredAtMillis != null && lastResult == null -> RUNNING
        enabled -> SCHEDULED
        !finished -> PAUSED
        else -> when (lastResult) {
            ScheduleRunResult.COMPLETED -> DONE
            ScheduleRunResult.NEEDS_USER -> WAITING
            ScheduleRunResult.FAILED -> FAILED
            ScheduleRunResult.SKIPPED_BUSY, ScheduleRunResult.SKIPPED_OTHER -> SKIPPED
            null -> UNKNOWN
        }
    }
    val label = executionText(name).orEmpty()
    return ExecutionRecord(
        id = "schedule:$id", title = label, command = label, status = status,
        start = nextFireAtMillis ?: lastFiredAtMillis ?: createdAtMillis, timed = true, tool = true,
        schedule = copy(name = label, prompt = ""),
    )
}
