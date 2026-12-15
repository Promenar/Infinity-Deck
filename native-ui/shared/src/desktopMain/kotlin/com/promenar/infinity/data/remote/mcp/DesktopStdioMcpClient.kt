package com.promenar.infinity.data.remote.mcp

import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.ports.McpClientPort
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * 桌面端本地 `stdio` MCP 子进程会话池：
 * 按 `(serverId, commandLine)` 复用已完成 `initialize` 握手的常驻子进程，
 * 避免每次调用工具重复重启 `chrome-devtools-mcp` 或丢失已建立的 Chrome 会话；
 * 应用退出或服务器配置变更时统一销毁子进程。
 */
internal class DesktopStdioMcpPool : AutoCloseable {
    private val closed = AtomicBoolean(false)
    private val sessions = ConcurrentHashMap<String, DesktopStdioMcpSession>()

    fun clientFor(
        commandLine: String,
        serverId: String?,
        isCurrent: () -> Boolean,
    ): DesktopStdioMcpClient = DesktopStdioMcpClient(
        pool = this,
        commandLine = commandLine,
        serverId = serverId.orEmpty(),
        isCurrent = isCurrent,
    )

    internal fun acquireSession(serverId: String, commandLine: String): DesktopStdioMcpSession {
        check(!closed.get()) { "MCP_STDIO_POOL_CLOSED" }
        val key = "$serverId\u0000$commandLine"
        // 若同一 serverId 改了命令，立即关闭旧进程。
        if (serverId.isNotBlank()) {
            sessions.entries.filter { it.key.startsWith("$serverId\u0000") && it.key != key }
                .forEach { entry ->
                    if (sessions.remove(entry.key, entry.value)) {
                        entry.value.close()
                    }
                }
        }
        val session = sessions.compute(key) { _, existing ->
            if (existing != null && !existing.isClosed) existing
            else DesktopStdioMcpSession(commandLine)
        }!!
        if (closed.get()) {
            sessions.remove(key, session)
            session.close()
            error("MCP_STDIO_POOL_CLOSED")
        }
        return session
    }

    internal fun invalidateServer(serverId: String) {
        if (serverId.isBlank()) return
        sessions.entries.filter { it.key.startsWith("$serverId\u0000") }.forEach { entry ->
            if (sessions.remove(entry.key, entry.value)) {
                entry.value.close()
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        val snapshot = sessions.values.toList()
        sessions.clear()
        snapshot.forEach { runCatching { it.close() } }
    }
}

internal class DesktopStdioMcpSession(
    private val commandLine: String,
    private val requestTimeoutMs: Long = DEFAULT_TIMEOUT_MS,
) : AutoCloseable {
    private val lock = Mutex()
    private val requestIds = AtomicLong(1L)
    private val closedFlag = AtomicBoolean(false)
    private val connection = AtomicReference<StdioProcess?>(null)

    val isClosed: Boolean get() = closedFlag.get()

    suspend fun request(method: String, params: JsonObject): JsonElement = withContext(Dispatchers.IO) {
        lock.withLock {
            if (isClosed) throw McpProtocolException("MCP_STDIO_CLOSED")
            try {
                sendRequest(ensureInitializedLocked(), method, params)
            } catch (cancelled: CancellationException) {
                resetProcess()
                throw cancelled
            } catch (protocol: McpProtocolException) {
                if (connection.get()?.isUsable == false) resetProcess()
                throw protocol
            } catch (failure: Exception) {
                resetProcess()
                throw McpProtocolException("MCP_STDIO_TRANSPORT_FAILED", failure)
            }
        }
    }

    private suspend fun ensureInitializedLocked(): StdioProcess {
        connection.get()?.takeIf { it.initialized && it.isUsable }?.let { return it }
        resetProcess()
        val rawTokens = McpEndpointPolicy.parseStdioCommandLine(commandLine)
        if (rawTokens.isEmpty()) throw McpProtocolException("MCP_ENDPOINT_INVALID")
        val resolved = DesktopChromeMcpPreset.resolveCommand(rawTokens)
        val builder = ProcessBuilder(resolved)
        val env = builder.environment()
        env["PATH"] = DesktopChromeMcpPreset.augmentedMacPath(env["PATH"])
        env.putIfAbsent("CHROME_DEVTOOLS_MCP_NO_USAGE_STATISTICS", "1")
        val started = StdioProcess(builder.start())
        connection.set(started)
        if (isClosed) {
            resetProcess()
            throw McpProtocolException("MCP_STDIO_CLOSED")
        }

        val initParams = buildJsonObject {
            put("protocolVersion", PROTOCOL_VERSION)
            put("capabilities", JsonObject(emptyMap()))
            put(
                "clientInfo",
                buildJsonObject {
                    put("name", CLIENT_NAME)
                    put("version", AppBuildInfo.versionName)
                },
            )
        }
        try {
            sendRequest(started, "initialize", initParams)
            started.send(buildJsonObject {
                put("jsonrpc", "2.0")
                put("method", "notifications/initialized")
                put("params", JsonObject(emptyMap()))
            })
            started.initialized = true
            return started
        } catch (failure: Exception) {
            resetProcess()
            throw failure
        }
    }

    private suspend fun sendRequest(transport: StdioProcess, method: String, params: JsonObject): JsonElement {
        val id = requestIds.getAndIncrement()
        val payload = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id)
            put("method", method)
            put("params", params)
        }
        val response = withTimeout(requestTimeoutMs) { transport.exchange(id, payload) }
        val error = response["error"] as? JsonObject
        if (error != null) {
            val message = (error["message"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            throw McpProtocolException(
                if (message.isNotBlank()) "MCP_STDIO_RPC_ERROR: $message" else "MCP_STDIO_RPC_ERROR",
            )
        }
        return response["result"] ?: JsonObject(emptyMap())
    }

    private fun resetProcess() {
        connection.getAndSet(null)?.close()
    }

    override fun close() {
        closedFlag.set(true)
        resetProcess()
    }

    private class StdioProcess(private val process: Process) {
        private val failure = AtomicReference<McpProtocolException?>(null)
        private val pending = ConcurrentHashMap<Long, CompletableDeferred<JsonObject>>()
        private val writer = process.outputStream.bufferedWriter(Charsets.UTF_8)
        private val writes = Executors.newSingleThreadExecutor { task ->
            Thread(task, "infinity-mcp-stdio-writer").apply { isDaemon = true }
        }
        private val stdout = Thread(::readResponses, "infinity-mcp-stdio-reader").apply { isDaemon = true }
        private val stderr = Thread({
            // 持续排空日志流，避免子进程因管道缓冲区满而阻塞。
            runCatching { process.errorStream.use { it.transferTo(OutputStream.nullOutputStream()) } }
        }, "infinity-mcp-stdio-stderr").apply { isDaemon = true }

        var initialized = false
        val isUsable: Boolean get() = failure.get() == null && process.isAlive

        init {
            stderr.start()
            stdout.start()
        }

        suspend fun exchange(id: Long, payload: JsonObject): JsonObject {
            val response = CompletableDeferred<JsonObject>()
            pending[id] = response
            try {
                send(payload)
                return response.await()
            } finally {
                pending.remove(id, response)
            }
        }

        fun send(payload: JsonObject) {
            failure.get()?.let { throw it }
            val line = payload.toString()
            try {
                writes.execute {
                    try {
                        writer.write(line)
                        writer.newLine()
                        writer.flush()
                    } catch (error: Exception) {
                        close(McpProtocolException("MCP_STDIO_TRANSPORT_FAILED", error))
                    }
                }
            } catch (rejected: RejectedExecutionException) {
                throw failure.get() ?: McpProtocolException("MCP_STDIO_TRANSPORT_FAILED", rejected)
            }
        }

        private fun readResponses() {
            val reader = process.inputStream.bufferedReader(Charsets.UTF_8)
            try {
                var skippedLines = 0
                while (failure.get() == null) {
                    val line = reader.readLine()?.trim() ?: break
                    if (line.isEmpty()) continue
                    val frame = runCatching { Json.parseToJsonElement(line) as? JsonObject }.getOrNull()
                    if (frame == null) {
                        if (pending.isNotEmpty() && ++skippedLines > MAX_NON_JSON_LINES) {
                            close(McpProtocolException("MCP_STDIO_INVALID_RESPONSE"))
                            return
                        }
                        continue
                    }
                    // 通知及其他请求的回包不会唤醒当前等待者。
                    if ("method" in frame) continue
                    val id = (frame["id"] as? JsonPrimitive)?.longOrNull ?: continue
                    if (pending[id]?.complete(frame) == true) skippedLines = 0
                }
                close(McpProtocolException("MCP_STDIO_PROCESS_EXITED"))
            } catch (error: Exception) {
                close(McpProtocolException("MCP_STDIO_TRANSPORT_FAILED", error))
            } finally {
                runCatching { reader.close() }
            }
        }

        fun close(reason: McpProtocolException = McpProtocolException("MCP_STDIO_CLOSED")) {
            if (!failure.compareAndSet(null, reason)) return
            // 先通过进程句柄终止子进程，避免 Process 的流关闭行为等待管道锁。
            runCatching { process.toHandle().destroyForcibly() }
            pending.values.forEach { it.completeExceptionally(reason) }
            writes.shutdownNow()
            Thread({
                // 流关闭和线程回收在后台完成，请求超时与会话关闭均可立即返回。
                runCatching { process.outputStream.close() }
                runCatching { stdout.join(CLEANUP_WAIT_MS) }
                runCatching { stderr.join(CLEANUP_WAIT_MS) }
                runCatching { writes.awaitTermination(CLEANUP_WAIT_MS, TimeUnit.MILLISECONDS) }
            }, "infinity-mcp-stdio-cleanup").apply {
                isDaemon = true
                start()
            }
        }
    }

    companion object {
        private const val PROTOCOL_VERSION = "2025-03-26"
        private const val CLIENT_NAME = "Infinity Deck"
        private const val DEFAULT_TIMEOUT_MS = 60_000L
        private const val MAX_NON_JSON_LINES = 64
        private const val CLEANUP_WAIT_MS = 500L
    }
}

/** 面向桌面端本地 `stdio` MCP 服务器的 [McpClientPort] 实现。 */
internal class DesktopStdioMcpClient(
    private val pool: DesktopStdioMcpPool,
    private val commandLine: String,
    private val serverId: String,
    private val isCurrent: () -> Boolean,
) : McpClientPort {
    init {
        require(McpEndpointPolicy.isValidStdioCommand(commandLine)) { "MCP_ENDPOINT_INVALID" }
    }

    override suspend fun listTools(): List<McpTool> {
        ensureCurrent()
        val session = pool.acquireSession(serverId, commandLine)
        val tools = mutableListOf<McpTool>()
        val names = mutableSetOf<String>()
        val cursors = mutableSetOf<String>()
        var cursor: String? = null
        do {
            ensureCurrent()
            val params = buildJsonObject { cursor?.let { put("cursor", it) } }
            val result = session.request("tools/list", params)
            val root = result as? JsonObject ?: throw McpProtocolException("MCP_TOOLS_LIST_RESULT_NOT_OBJECT")
            val page = root["tools"]?.let { runCatching { it.jsonArray }.getOrNull() }
                ?: throw McpProtocolException("MCP_TOOLS_LIST_TOOLS_NOT_ARRAY")
            page.forEach { element ->
                val obj = element as? JsonObject ?: throw McpProtocolException("MCP_TOOL_DEFINITION_NOT_OBJECT")
                val name = (obj["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    ?: throw McpProtocolException("MCP_TOOL_NAME_MISSING")
                if (!TOOL_NAME.matches(name)) throw McpProtocolException("MCP_TOOL_NAME_INVALID")
                if (!names.add(name)) throw McpProtocolException("MCP_TOOL_NAME_DUPLICATE")
                val rawSchema = obj["inputSchema"] as? JsonObject
                    ?: JsonObject(mapOf("type" to JsonPrimitive("object"), "properties" to JsonObject(emptyMap())))
                val sanitizedSchema = sanitizeStdioToolSchema(rawSchema)
                val normalized = McpInputSchemaPolicy.parse(sanitizedSchema)
                tools += McpTool(
                    name = name,
                    description = (obj["description"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty(),
                    inputSchema = sanitizedSchema.toString(),
                    advertisedInputSchema = normalized.schema.toString(),
                    headerParameters = normalized.headerParameters,
                )
            }
            cursor = root["nextCursor"]?.let { next ->
                if (next is JsonNull) null
                else (next as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotEmpty)
                    ?: throw McpProtocolException("MCP_NEXT_CURSOR_INVALID")
            }
            if (cursor != null && !cursors.add(cursor!!)) throw McpProtocolException("MCP_CURSOR_LOOP")
            if (cursors.size > MAX_PAGES) throw McpProtocolException("MCP_PAGE_LIMIT_EXCEEDED")
        } while (cursor != null)
        return tools
    }

    override suspend fun callTool(
        name: String,
        arguments: JsonElement,
        headerParameters: Set<String>,
    ): JsonElement {
        ensureCurrent()
        if (!TOOL_NAME.matches(name)) throw McpProtocolException("MCP_TOOL_NAME_INVALID")
        val argumentObject = arguments as? JsonObject
            ?: throw McpProtocolException("MCP_TOOL_ARGUMENTS_NOT_OBJECT")
        val session = pool.acquireSession(serverId, commandLine)
        val params = buildJsonObject {
            put("name", name)
            put("arguments", argumentObject)
        }
        val result = session.request("tools/call", params)
        val resultObject = result as? JsonObject
            ?: throw McpProtocolException("MCP_TOOL_RESULT_NOT_OBJECT")
        if (resultObject["isError"]?.jsonPrimitive?.booleanOrNull == true) {
            throw McpRemoteToolException("MCP_REMOTE_TOOL_ERROR")
        }
        return resultObject
    }

    private fun ensureCurrent() {
        if (!isCurrent()) {
            pool.invalidateServer(serverId)
            throw McpProtocolException("MCP_SERVER_CHANGED")
        }
    }

    companion object {
        private const val MAX_PAGES = 1_000
        private val TOOL_NAME = Regex("[A-Za-z0-9_.:/-]{1,128}")
        private val SUPPORTED_KEYWORDS = setOf(
            "type",
            "properties",
            "required",
            "items",
            "enum",
            "additionalProperties",
            "description",
            "title",
            "default",
            "\$schema",
        )

        /**
         * 清理现实世界中 `chrome-devtools-mcp` 等标准 JSON Schema 2020-12 附带的数值/长度/组合约束关键字
         * （如 `exclusiveMinimum`、`minimum`、`maximum`、`minItems`、`minLength`、`anyOf`/`oneOf`），
         * 确保产出 100% 通过共享 `ToolSchemaValidator` 校验且不丢失字段名、类型、枚举与说明。
         */
        internal fun sanitizeStdioToolSchema(schema: JsonObject, root: Boolean = true): JsonObject {
            val flattened = flattenCompositeBranches(schema)
            val result = linkedMapOf<String, JsonElement>()
            for ((key, value) in flattened) {
                if (key !in SUPPORTED_KEYWORDS) continue
                when (key) {
                    "properties" -> {
                        val props = value as? JsonObject ?: continue
                        val cleaned = linkedMapOf<String, JsonElement>()
                        for ((propName, propVal) in props) {
                            val propObj = propVal as? JsonObject ?: continue
                            cleaned[propName] = sanitizeStdioToolSchema(propObj, root = false)
                        }
                        result["properties"] = JsonObject(cleaned)
                    }
                    "items" -> {
                        val itemObj = value as? JsonObject ?: continue
                        result["items"] = sanitizeStdioToolSchema(itemObj, root = false)
                    }
                    "additionalProperties" -> when (value) {
                        is JsonPrimitive -> if (value.booleanOrNull != null) result[key] = value
                        is JsonObject -> result[key] = sanitizeStdioToolSchema(value, root = false)
                        else -> Unit
                    }
                    "enum" -> {
                        val arr = value as? JsonArray ?: continue
                        val distinct = arr.distinct()
                        if (distinct.isNotEmpty()) result[key] = JsonArray(distinct)
                    }
                    else -> result[key] = value
                }
            }
            if (root && "type" !in result) {
                result["type"] = JsonPrimitive("object")
            }
            val propsObj = result["properties"] as? JsonObject
            val reqArr = result["required"] as? JsonArray
            if (reqArr != null) {
                val validReq = reqArr.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                    .distinct()
                    .filter { propsObj != null && it in propsObj }
                if (validReq.isEmpty()) result.remove("required")
                else result["required"] = JsonArray(validReq.map(::JsonPrimitive))
            }
            return JsonObject(result)
        }

        private fun flattenCompositeBranches(schema: JsonObject): JsonObject {
            val branches = (schema["anyOf"] as? JsonArray) ?: (schema["oneOf"] as? JsonArray) ?: return schema
            val primary = branches.mapNotNull { it as? JsonObject }
                .firstOrNull { (it["type"] as? JsonPrimitive)?.contentOrNull != "null" }
                ?: return schema
            val merged = linkedMapOf<String, JsonElement>()
            merged.putAll(primary)
            for ((k, v) in schema) {
                if (k != "anyOf" && k != "oneOf" && k !in merged) {
                    merged[k] = v
                }
            }
            return JsonObject(merged)
        }
    }
}
