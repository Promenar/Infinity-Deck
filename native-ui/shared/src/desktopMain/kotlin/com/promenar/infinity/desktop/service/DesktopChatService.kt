package com.promenar.infinity.desktop.service

import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.agent.filterVisibleAgentsForDirectory
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.domain.session.SessionFileRetentionMode

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.entity.*
import com.promenar.infinity.desktop.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.UUID

data class DesktopChatSessionSummary(val id: String, val title: String, val pinned: Boolean, val updatedAt: Long,
    val agentName: String, val workspacePath: String?, val modelId: String?, val messageCount: Int, val isGenerating: Boolean)
data class DesktopChatMessageItem(val id: String, val role: String, val content: String, val reasoning: String?,
    val status: String?, val createdAt: Long, val modelId: String?, val toolCalls: List<DesktopLlmToolCall>, val errorMessage: String?)
data class DesktopToolCallCard(val id: String, val name: String, val arguments: String, val status: String, val output: String? = null, val elapsedMs: Long = 0)
data class DesktopChatGenerationState(val sessionId: String? = null, val stage: String = "IDLE", val text: String = "",
    val thinking: String = "", val step: Int = 0, val elapsedMs: Long = 0, val tokensPerSecond: Double = 0.0,
    val toolCalls: List<DesktopToolCallCard> = emptyList(), val errorMessage: String? = null)
data class DesktopPendingApproval(val id: String, val sessionId: String, val toolName: String, val arguments: String,
    val workspacePath: String, val tier: MacSeatbeltTier)
data class DesktopWorkspaceEntry(val name: String, val relativePath: String, val isDirectory: Boolean, val sizeBytes: Long, val isSymbolicLink: Boolean)
data class DesktopChatAgent(val id: String, val name: String, val systemPrompt: String, val modelId: String)

class DesktopChatService internal constructor(
    private val database: InfinityDatabase, private val paths: DesktopAppPaths,
    private val settings: DesktopSettingsStore, private val router: DesktopLlmRouter,
    private val executor: MacSeatbeltExecutor,
    private val gate: SessionExecutionGate,
    private val coordinatedDelete: suspend (String, SessionFileRetentionMode, Boolean) -> SessionDeletionResult,
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionDao = database.sessionDao()
    private val messageDao = database.messageDao()
    private val jobs = mutableMapOf<String, Job>()
    private val jobLock = Any()
    private val generating = MutableStateFlow<Map<String, DesktopChatSessionSummary>>(emptyMap())
    private var summarySample: Job? = null
    private val selected = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = selected.asStateFlow()
    private val generation = MutableStateFlow(DesktopChatGenerationState())
    val generationState: StateFlow<DesktopChatGenerationState> = generation.asStateFlow()
    private val approval = MutableStateFlow<DesktopPendingApproval?>(null)
    val pendingApproval: StateFlow<DesktopPendingApproval?> = approval.asStateFlow()
    private val approvalMutex = Mutex()
    private val approvalLock = Any()
    private var decision: CompletableDeferred<Int>? = null
    private val leases = mutableMapOf<String, Long>()
    private val mutations = Mutex()
    private val sessionOrder = compareByDescending<DesktopChatSessionSummary> { it.pinned }.thenByDescending { it.updatedAt }

    private val sessionSummaries = combine(
        database.invalidationTracker.createFlow("sessions", "messages", "agents", "workspaces"), generating,
    ) { _, running ->
        sessionDao.getAll().filter { it.sessionMode != "theater" }.map { row ->
            summarizeSession(row, row.id in running)
        }.sortedWith(sessionOrder)
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sessions: StateFlow<List<DesktopChatSessionSummary>> =
        object : StateFlow<List<DesktopChatSessionSummary>> by sessionSummaries {
            // 恢复流程同步读取 value，生成状态直接取自作业表，避免依赖列表订阅或 SQL 刷新时机。
            override val value: List<DesktopChatSessionSummary>
                get() {
                    requestSummarySample()
                    val running = generating.value
                    val summaries = sessionSummaries.value
                    if (running.isEmpty() && summaries.none { it.isGenerating }) return summaries
                    val updated = summaries.map { row ->
                        val active = row.id in running
                        if (active == row.isGenerating) row else row.copy(isGenerating = active)
                    }
                    val missing = running.values.filter { active -> summaries.none { it.id == active.id } }
                    return if (missing.isEmpty()) updated else (updated + missing).sortedWith(sessionOrder)
                }

            override val replayCache: List<List<DesktopChatSessionSummary>>
                get() = listOf(value)
        }

    // 兼容只读取 value 的调用方。显式读取按需激活共享查询，服务空闲后自动停止。
    private fun requestSummarySample() {
        synchronized(jobLock) {
            if (summarySample?.isActive == true) return
            summarySample = scope.launch {
                withTimeoutOrNull(1_000) { sessionSummaries.collect() }
            }
        }
    }

    private suspend fun summarizeSession(row: SessionEntity, isGenerating: Boolean) =
        DesktopChatSessionSummary(
            row.id, row.title, row.isPinned != 0, row.updatedAt,
            database.agentDao().getById(row.agentId)?.name.orEmpty(), row.workspacePath, row.modelId,
            messageDao.countBySession(row.id), isGenerating,
        )

    val agents: StateFlow<List<DesktopChatAgent>> = combine(
        database.agentDao().observeAll(),
        sessionDao.observeAll(),
    ) { rows, allSessions ->
        filterVisibleAgentsForDirectory(rows, allSessions)
            .filterNot { it.id == "__theater__" }
            .map { DesktopChatAgent(it.id, it.name, it.systemPrompt, it.model) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun selectSession(sessionId: String?) { selected.value = sessionId }
    fun searchSessions(query: String): List<DesktopChatSessionSummary> = sessions.value.filter {
        it.title.contains(query, true) || it.agentName.contains(query, true) || it.workspacePath.orEmpty().contains(query, true)
    }

    suspend fun upsertAgent(agent: DesktopChatAgent): String = withContext(Dispatchers.IO) {
        require(agent.name.isNotBlank()) { "智能体名称不能为空" }
        val id = agent.id.ifBlank { UUID.randomUUID().toString() }
        val previous = database.agentDao().getById(id)
        if (previous == null) {
            database.agentDao().insert(AgentEntity(id, agent.name, systemPrompt = agent.systemPrompt, model = agent.modelId, createdAt = System.currentTimeMillis()))
        } else {
            val lockedName = if (PresetAgents.isTheaterAssistant(id)) previous.name else agent.name
            val lockedTools = PresetAgents.isAgentModeLocked(id) || previous.toolsEnabledByDefault
            database.agentDao().update(previous.copy(name = lockedName, systemPrompt = agent.systemPrompt, model = agent.modelId, toolsEnabledByDefault = lockedTools))
        }
        id
    }
    suspend fun deleteAgent(id: String) = withContext(Dispatchers.IO) {
        require(!PresetAgents.isUndeletable(id)) { "内置智能体不可删除" }
        require(sessionDao.getByAgentId(id).isEmpty()) { "请先删除该智能体的会话" }
        database.agentDao().deleteWithRuleRevisions(id)
    }

    suspend fun createSession(title: String = "新对话", agentName: String = "助手", workspacePath: String? = null): String = withContext(Dispatchers.IO) {
        mutations.withLock {
            val now = System.currentTimeMillis()
            val agent = database.agentDao().getAll().firstOrNull { it.name == agentName }
                ?: AgentEntity(UUID.randomUUID().toString(), agentName, createdAt = now).also { database.agentDao().insert(it) }
            val id = UUID.randomUUID().toString()
            val workspace = workspacePath?.let(::File) ?: paths.workspacesDir.resolve(id).also { Files.createDirectories(it.toPath()) }
            require(workspace.isDirectory) { "工作区目录不存在" }
            val canonical = workspace.canonicalFile
            database.runInDatabaseTransaction {
                val registered = database.workspaceDao().register(WorkspaceEntity(UUID.randomUUID().toString(), WorkspaceEntity.KIND_SHARED, canonical.name, canonical.path, now))
                sessionDao.insert(SessionEntity(id, agent.id, title.ifBlank { "新对话" }, workspacePath = canonical.path,
                    workspaceId = registered.id, modelId = agent.model.takeIf { it.isNotBlank() }, runMode = "host", createdAt = now, updatedAt = now))
            }
            selected.value = id
            id
        }
    }

    suspend fun renameSession(sessionId: String, title: String) = withContext(Dispatchers.IO) {
        require(title.isNotBlank()) { "会话标题不能为空" }; sessionDao.updateTitle(sessionId, title, System.currentTimeMillis())
    }
    suspend fun togglePin(sessionId: String) = withContext(Dispatchers.IO) {
        mutations.withLock { val row = requireSession(sessionId); sessionDao.updatePinned(sessionId, if (row.isPinned == 0) 1 else 0, System.currentTimeMillis()) }
    }
    suspend fun deleteSession(sessionId: String): SessionDeletionResult =
        coordinatedDelete(sessionId, SessionFileRetentionMode.DELETE, false)

    internal fun clearDeletedSelection(sessionId: String) {
        selected.compareAndSet(sessionId, null)
    }

    suspend fun updateSessionWorkspace(sessionId: String, workspacePath: String) = withContext(Dispatchers.IO) {
        mutations.withLock {
            check(sessionId !in generating.value) { "生成中不能切换工作区" }
            val root = File(workspacePath).canonicalFile
            require(root.isDirectory) { "工作区目录不存在" }
            database.runInDatabaseTransaction {
                val workspace = database.workspaceDao().register(WorkspaceEntity(UUID.randomUUID().toString(), WorkspaceEntity.KIND_SHARED, root.name, root.path, System.currentTimeMillis()))
                sessionDao.update(requireSession(sessionId).copy(workspacePath = root.path, workspaceId = workspace.id, updatedAt = System.currentTimeMillis()))
            }
        }
    }
    suspend fun updateSessionModel(sessionId: String, modelId: String?) = withContext(Dispatchers.IO) {
        if (modelId != null) router.resolve(modelId)
        sessionDao.updateModel(sessionId, modelId, requireSession(sessionId).options, System.currentTimeMillis())
    }
    fun observeMessages(sessionId: String): Flow<List<DesktopChatMessageItem>> = messageDao.observeBySession(sessionId).map { rows -> rows.map { row ->
        DesktopChatMessageItem(row.id, row.role, row.content, row.reasoning, row.status, row.createdAt, row.modelId,
            row.toolCalls?.let { desktopJson.decodeFromString<List<DesktopLlmToolCall>>(it) }.orEmpty(), row.errorMessage)
    } }.flowOn(Dispatchers.IO)

    suspend fun sendMessage(sessionId: String, text: String, seatbeltTier: MacSeatbeltTier = settings.state.value.defaultSeatbeltTier) = withContext(Dispatchers.IO) {
        require(text.isNotBlank()) { "消息不能为空" }
        startGeneration(sessionId, seatbeltTier, text)
    }
    suspend fun regenerateLast(sessionId: String) = withContext(Dispatchers.IO) {
        stopGeneration(sessionId)
        startGeneration(sessionId, settings.state.value.defaultSeatbeltTier, null)
    }
    private suspend fun startGeneration(sessionId: String, tier: MacSeatbeltTier, text: String?) =
        gate.withNewSessionAdmission(sessionId) {
            mutations.withLock {
                val session = requireSession(sessionId)
                val modelId = router.resolve(session.modelId).second.id
                synchronized(jobLock) { check(jobs[sessionId]?.isCompleted != false) { "会话正在生成" } }
                if (text != null) messageDao.insert(MessageEntity(UUID.randomUUID().toString(), sessionId, "user", text, status = "completed", createdAt = System.currentTimeMillis()))
                else {
                    val rows = messageDao.getBySession(sessionId)
                    val user = rows.indexOfLast { it.role == "user" }
                    require(user >= 0) { "没有可重试的消息" }
                    rows.drop(user + 1).forEach { messageDao.deleteById(it.id) }
                }
                val runningSummary = sessionSummaries.value.firstOrNull { it.id == sessionId }?.copy(isGenerating = true)
                    ?: summarizeSession(session, isGenerating = true)
                val job = scope.launch(start = CoroutineStart.LAZY) { generate(session, modelId, tier) }
                synchronized(jobLock) {
                    jobs[sessionId] = job
                    generating.value += sessionId to runningSummary
                }
                job.invokeOnCompletion {
                    synchronized(jobLock) {
                        if (jobs[sessionId] === job) {
                            jobs.remove(sessionId)
                            generating.value -= sessionId
                        }
                    }
                }
                job.start()
            }
        }

    suspend fun stopGeneration(sessionId: String) {
        val job = mutations.withLock { synchronized(jobLock) { jobs[sessionId] } }
        job?.cancelAndJoin()
    }

    private suspend fun generate(session: SessionEntity, modelId: String, tier: MacSeatbeltTier) {
        val start = System.nanoTime()
        var text = ""
        var thinking = ""
        var cards = emptyList<DesktopToolCallCard>()
        var outputTokens = 0
        var status = "completed"
        var failure: String? = null
        val history = messageDao.getBySession(session.id).map { DesktopLlmMessage(it.role, it.content, it.reasoning, it.toolCallId,
            it.toolCalls?.let { encoded -> desktopJson.decodeFromString<List<DesktopLlmToolCall>>(encoded) }.orEmpty()) }.toMutableList()
        database.agentDao().getById(session.agentId)?.systemPrompt?.takeIf { it.isNotBlank() }?.let { history.add(0, DesktopLlmMessage("system", it)) }
        val assistantId = UUID.randomUUID().toString()
        fun publish(stage: String, step: Int) {
            val elapsed = (System.nanoTime() - start) / 1_000_000
            generation.value = DesktopChatGenerationState(session.id, stage, text, thinking, step, elapsed,
                if (elapsed > 0) outputTokens * 1000.0 / elapsed else 0.0, cards, failure)
        }
        try {
            messageDao.insert(MessageEntity(assistantId, session.id, "assistant", "", modelId = modelId, status = "generating", createdAt = System.currentTimeMillis()))
            for (step in 1..16) {
                val calls = mutableListOf<DesktopLlmToolCall>()
                val segment = StringBuilder()
                publish("GENERATING", step)
                router.streamCompletion(DesktopCompletionRequest(modelId, history, tools, session.id)).collect { event ->
                    when (event) {
                        is DesktopCompletionEvent.Text -> { text += event.text; segment.append(event.text) }
                        is DesktopCompletionEvent.Thinking -> thinking += event.text
                        is DesktopCompletionEvent.ToolCall -> calls += event.call
                        is DesktopCompletionEvent.Usage -> outputTokens += event.outputTokens
                        else -> Unit
                    }
                    publish("GENERATING", step)
                }
                if (calls.isEmpty()) break
                history += DesktopLlmMessage("assistant", segment.toString(), toolCalls = calls)
                for (call in calls) {
                    cards += DesktopToolCallCard(call.id, call.name, call.arguments, "RUNNING")
                    publish("TOOL", step)
                    val begin = System.nanoTime()
                    val output = executeTool(session.id, session.workspacePath ?: settings.state.value.workspaceRootPath, tier, call)
                    cards = cards.map { if (it.id == call.id) it.copy(status = "COMPLETED", output = output, elapsedMs = (System.nanoTime() - begin) / 1_000_000) else it }
                    history += DesktopLlmMessage("tool", output, toolCallId = call.id)
                    messageDao.insert(MessageEntity(UUID.randomUUID().toString(), session.id, "tool", output, toolCallId = call.id, name = call.name, createdAt = System.currentTimeMillis()))
                }
                if (step == 16) error("工具调用达到轮次上限")
            }
        } catch (cancelled: CancellationException) { status = "stopped"; throw cancelled }
        catch (_: Exception) { status = "error"; failure = "生成失败，请检查模型配置、网络或工具权限" }
        finally {
            withContext(NonCancellable + Dispatchers.IO) {
                messageDao.getById(assistantId)?.let { row -> messageDao.update(row.copy(content = text, reasoning = thinking,
                    status = status, toolCalls = desktopJson.encodeToString(cards.map { DesktopLlmToolCall(it.id, it.name, it.arguments) }),
                    errorMessage = failure, isError = if (failure != null) 1 else 0)) }
                sessionDao.updateLastMessage(session.id, text.take(256), null, System.currentTimeMillis())
                publish(if (status == "error") "ERROR" else "IDLE", 0)
            }
        }
    }

    internal suspend fun executeTool(sessionId: String, rootPath: String, tier: MacSeatbeltTier, call: DesktopLlmToolCall): String = withContext(Dispatchers.IO) {
        val args = desktopJson.parseToJsonElement(call.arguments).jsonObject
        fun arg(key: String) = (args[key] as? JsonPrimitive)?.content ?: error("工具缺少参数：$key")
        val root = File(rootPath).canonicalFile
        when (call.name) {
            "list_files" -> desktopJson.encodeToString(JsonArray(listWorkspaceDirectory(root.path, (args["path"] as? JsonPrimitive)?.content ?: "").map {
                buildJsonObject { put("name", it.name); put("directory", it.isDirectory); put("bytes", it.sizeBytes) }
            }))
            "read_file" -> readWorkspaceFilePreview(root.path, arg("path"))
            "write_file", "shell_exec" -> {
                val readOnly = call.name == "shell_exec" && arg("command").trim() == "pwd"
                if (!readOnly && !awaitApproval(sessionId, root.path, tier, call)) return@withContext "工具执行已被用户拒绝，未执行命令"
                val command = if (call.name == "write_file") {
                    val target = checkedPath(root.path, arg("path"), allowMissing = true)
                    listOf("/bin/sh", "-c", "printf '%s' \"\$1\" > \"\$2\"", "infinity-write", arg("content"), target.path)
                } else listOf(settings.state.value.defaultShell, "-c", arg("command"))
                val temp = paths.cachesDir.resolve("seatbelt").also { Files.createDirectories(it.toPath()) }
                val result = executor.execute(command, root, MacExecutionPolicy.valueOf(if (readOnly) "READ_ONLY" else tier.name), temp,
                    extraDeniedReadPaths = listOf(paths.databaseFile.parentFile, paths.dataDir.resolve("secret-index.json")))
                buildJsonObject { put("exitCode", result.exitCode); put("stdout", result.stdout); put("stderr", result.stderr); put("timedOut", result.timedOut) }.toString()
            }
            else -> error("未知桌面工具")
        }
    }

    private suspend fun awaitApproval(sessionId: String, root: String, tier: MacSeatbeltTier, call: DesktopLlmToolCall): Boolean = approvalMutex.withLock {
        val lease = "$sessionId\u0000$root\u0000${tier.name}\u0000${call.name}\u0000${call.arguments}"
        if ((leases[lease] ?: 0) > System.nanoTime()) return@withLock true
        val deferred = CompletableDeferred<Int>()
        val item = DesktopPendingApproval(UUID.randomUUID().toString(), sessionId, call.name, call.arguments, root, tier)
        synchronized(approvalLock) { decision = deferred; approval.value = item }
        try {
            val answer = deferred.await()
            if (answer == 2) leases[lease] = System.nanoTime() + 600_000_000_000L
            answer > 0
        } finally { synchronized(approvalLock) { if (approval.value?.id == item.id) { approval.value = null; decision = null } } }
    }
    fun approveOnce(id: String) { decide(id, 1) }
    fun approveForTenMinutes(id: String) { decide(id, 2) }
    fun deny(id: String) { decide(id, 0) }
    private fun decide(id: String, answer: Int) { synchronized(approvalLock) { if (approval.value?.id == id) decision?.complete(answer) } }

    suspend fun listWorkspaceDirectory(rootPath: String, relativePath: String = ""): List<DesktopWorkspaceEntry> = withContext(Dispatchers.IO) {
        val root = File(rootPath).canonicalFile
        val directory = checkedPath(root.path, relativePath)
        require(directory.isDirectory) { "目标不是目录" }
        directory.listFiles()?.mapNotNull { file ->
            if (!file.canonicalFile.toPath().startsWith(root.toPath())) null else DesktopWorkspaceEntry(file.name,
                root.toPath().relativize(file.toPath()).toString(), file.isDirectory, if (file.isFile) file.length() else 0, Files.isSymbolicLink(file.toPath()))
        }?.sortedWith(compareByDescending<DesktopWorkspaceEntry> { it.isDirectory }.thenBy { it.name }) ?: error("无法读取工作区目录")
    }
    suspend fun readWorkspaceFilePreview(rootPath: String, relativePath: String, maxBytes: Int = 65_536): String = withContext(Dispatchers.IO) {
        require(maxBytes in 1..1_048_576) { "预览大小无效" }
        val file = checkedPath(rootPath, relativePath)
        require(file.isFile) { "目标不是文件" }
        file.inputStream().use { it.readNBytes(maxBytes).decodeToString() }
    }
    private fun checkedPath(rootPath: String, relativePath: String, allowMissing: Boolean = false): File {
        val root = File(rootPath).canonicalFile
        require(root.isDirectory && !File(relativePath).isAbsolute) { "工作区或相对路径无效" }
        val target = root.resolve(relativePath).canonicalFile
        require(target.toPath().startsWith(root.toPath())) { "路径越过工作区边界" }
        val home = File(System.getProperty("user.home"))
        val denied = listOf(paths.databaseFile.parentFile, paths.dataDir.resolve("secret-index.json"),
            home.resolve(".ssh"), home.resolve(".aws"), home.resolve(".gnupg"), home.resolve("Library/Keychains"))
        require(denied.none { target.toPath().startsWith(it.canonicalFile.toPath()) }) { "禁止读取敏感目录" }
        require(allowMissing || Files.exists(target.toPath(), NOFOLLOW_LINKS)) { "文件不存在" }
        return target
    }
    private suspend fun requireSession(id: String): SessionEntity = checkNotNull(sessionDao.getById(id)) { "会话不存在" }
    internal suspend fun shutdown() { scope.coroutineContext[Job]?.cancelAndJoin() }
    override fun close() { scope.cancel() }

    private companion object {
        val tools = listOf(
            DesktopLlmTool("list_files", "列出当前工作区目录", """{"type":"object","properties":{"path":{"type":"string"}}}"""),
            DesktopLlmTool("read_file", "读取当前工作区文件", """{"type":"object","properties":{"path":{"type":"string"}},"required":["path"]}"""),
            DesktopLlmTool("write_file", "经用户审批后写入工作区文件", """{"type":"object","properties":{"path":{"type":"string"},"content":{"type":"string"}},"required":["path","content"]}"""),
            DesktopLlmTool("shell_exec", "在宿主沙箱执行终端命令", """{"type":"object","properties":{"command":{"type":"string"}},"required":["command"]}"""),
        )
    }
}
