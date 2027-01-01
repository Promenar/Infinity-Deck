package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.domain.model.SessionRunMode
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

/** 单进程短时基准。租期内不复用任务号，重读或重复提交不会重放写操作。 */
internal class ExecutionBench(
    private val scope: CoroutineScope,
    private val allowed: () -> Boolean,
    private val now: () -> Long,
    private val execute: suspend (SessionRunMode, String) -> JsonObject,
) {
    private val key = Regex("[0-9a-f]{32}")
    private var lease: String? = null
    private var expires = 0L
    private class Run(val id: String, val mode: String, val suite: String) {
        var state = "running"
        var result: JsonObject? = null
        var job: Job? = null
    }
    private val runs = mutableMapOf<String, Run>()
    private var active: Run? = null

    private fun reply(state: String, run: Run? = null, code: String? = null) = buildJsonObject {
        put("event", "diagnostics.bench")
        put("state", state)
        (code ?: when (state) { "failed" -> "execution_failed"; "cancelled" -> "cancelled"; else -> null })?.let { put("code", it) }
        if (run != null) {
            put("id", run.id)
            put("mode", run.mode)
            put("suite", run.suite)
            run.result?.takeIf { state == "done" }?.let { put("result", it) }
        }
    }.toString()

    private fun reject(code: String) = reply("error", code = code)
    @Synchronized fun revoke() {
        lease = null
        active?.job?.cancel()
        runs.clear()
    }

    @Synchronized fun handle(args: List<String>): String {
        if (!allowed()) {
            revoke()
            return reject("disabled")
        }
        if (now() >= expires) revoke()
        val token = args.getOrNull(1)?.takeIf(key::matches) ?: return reject("invalid_arguments")
        val op = args.first()
        if (op == "arm" && args.size == 2) {
            if (lease == token) return reply("armed")
            if (lease != null || active != null) return reject("busy")
            lease = token
            expires = now() + 15 * 60_000
            return reply("armed")
        }
        if (token != lease) return reject("not_armed")
        if (op == "close" && args.size == 2) {
            revoke()
            return reply("closed")
        }
        val id = args.getOrNull(2)?.takeIf { it != token && key.matches(it) } ?: return reject("invalid_arguments")
        if (op == "start" && args.size == 5) {
            val mode = args[3]
            val suite = args[4]
            if (mode !in setOf("linux", "builtin") || suite !in setOf("standard", "git")) return reject("invalid_arguments")
            runs[id]?.let {
                return if (it.mode == mode && it.suite == suite) reply(it.state, it) else reject("conflict")
            }
            if (active != null) return reject("busy")
            if (runs.size >= 32) return reject("limit")
            val run = Run(id, mode, suite)
            runs[id] = run
            active = run
            val job = scope.launch(start = CoroutineStart.LAZY) {
                val output = try {
                    withTimeout(180_000) {
                        coroutineScope {
                            val watcher = launch {
                                while (true) {
                                    delay(500)
                                    if (!allowed() || now() >= expires) {
                                        this@coroutineScope.cancel()
                                        break
                                    }
                                }
                            }
                            try { execute(SessionRunMode.valueOf(mode.uppercase()), suite) }
                            finally { watcher.cancel() }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                synchronized(this@ExecutionBench) { run.result = output }
            }
            run.job = job
            job.invokeOnCompletion { error ->
                synchronized(this) {
                    if (error != null) run.result = null
                    run.state = when (error) {
                        null -> if (run.result == null) "failed" else "done"
                        is TimeoutCancellationException -> "failed"
                        is CancellationException -> "cancelled"
                        else -> "failed"
                    }
                    run.job = null
                    active = null
                }
            }
            job.start()
            return reply(run.state, run)
        }
        if (op !in setOf("cancel", "status") || args.size != 3) return reject("invalid_arguments")
        val run = runs[id] ?: return reject("unknown_id")
        if (op == "cancel") run.job?.cancel()
        return reply(run.state, run)
    }
}
