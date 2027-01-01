package com.promenar.infinity.data.inference

import com.promenar.infinity.data.remote.protocol.ProtocolUsage
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal val inferenceLedger = InferenceLedger()

/** 仅在模型请求的协程上下文中绑定，由传输层回填实际选路。 */
internal val currentInference = ThreadLocal<InferenceAttempt?>()

internal enum class InferenceStatus { LIVE, DONE, FAILED, TIMEOUT, CANCELLED }

internal data class InferenceCall(
    val id: Long,
    val model: String,
    val local: Boolean,
    val startedAt: Long,
    val status: InferenceStatus = InferenceStatus.LIVE,
    val firstMs: Long? = null,
    val route: String? = null,
    val input: Int? = null,
    val output: Int? = null,
    val cacheRead: Int? = null,
    val cacheWrite: Int? = null,
    val trace: List<Float?> = emptyList(),
    val sampleSum: Long = 0,
    val sampleCount: Long = 0,
) {
    val live get() = status == InferenceStatus.LIVE
    val timeout get() = status == InferenceStatus.TIMEOUT
    val failed get() = timeout || status == InferenceStatus.FAILED
    val validRead get() = cacheRead?.takeIf { !local && input != null && it in 0..input }
    val validWrite get() = cacheWrite?.takeIf { !local && input != null && it in 0..input }
    val hitRate get() = validRead?.let { read -> input?.takeIf { it > 0 }?.let { read.toDouble() / it } }
    val average get() = sampleCount.takeIf { it > 0 }?.let { sampleSum.toDouble() / it }
}

internal data class InferenceSnapshot(
    val active: List<InferenceCall> = emptyList(),
    val history: List<InferenceCall> = emptyList(),
    val truncated: Boolean = false,
) {
    fun selected(id: Long?): InferenceCall? =
        id?.let { key -> active.find { it.id == key } ?: history.find { it.id == key } }
            ?: active.firstOrNull() ?: history.firstOrNull()
}

/** 仅当前进程。请求开始、首字、选路和结束发事件，增量计数不唤醒 UI。 */
internal class InferenceLedger(
    private val capacity: Int = 2048,
    private val wall: () -> Long = System::currentTimeMillis,
    private val monotonic: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private var nextId = 0L
    private val active = linkedMapOf<Long, InferenceAttempt>()
    private val history = ArrayDeque<InferenceCall>()
    private var historyView: List<InferenceCall>? = null
    private var truncated = false
    private var cloud: InferenceCall? = null
    private val events = MutableStateFlow(0L)
    val changes = events.asStateFlow()

    internal fun changed() = events.update { it + 1 }

    fun start(model: String?, local: Boolean): InferenceAttempt {
        val label = model?.substringAfterLast("::")?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.let(DiagnosticRedactor::safeLabel) ?: if (local) "本地模型" else "云端模型"
        val attempt = synchronized(this) {
            val call = InferenceCall(++nextId, label, local, wall())
            InferenceAttempt(this, call, monotonic).also { active[call.id] = it }
        }
        changed()
        return attempt
    }

    internal fun complete(attempt: InferenceAttempt, status: InferenceStatus) {
        synchronized(this) {
            if (active.remove(attempt.id) == null) return
            val call = attempt.read(status)
            if (!call.local && call.id > (cloud?.id ?: 0)) cloud = call
            history.addFirst(call)
            if (history.size > capacity) {
                history.removeLast()
                truncated = true
            }
            historyView = null
        }
        changed()
    }

    @Synchronized
    fun snapshot() = InferenceSnapshot(
        active.values.map { it.read() }.asReversed(),
        historyView ?: history.toList().also { historyView = it },
        truncated,
    )

    @Synchronized
    fun latestCloud(): InferenceCall? {
        val running = active.values.lastOrNull { !it.local && it.id > (cloud?.id ?: 0) }
        return running?.read() ?: cloud
    }
}

/** 依现有输出事件分桶，无采样线程。保留最后 30 个整秒，累计值覆盖更早的有效秒。 */
internal class InferenceAttempt(
    private val ledger: InferenceLedger,
    private val call: InferenceCall,
    private val monotonic: () -> Long,
) {
    val id get() = call.id
    val local get() = call.local
    private val start = monotonic()
    private var firstMs = -1L
    private var path: String? = null
    private var input = -1
    private var output = -1
    private var read: Int? = null
    private var write: Int? = null
    private val samples = LongArray(30) { -1 }
    private var second = 0L
    private var amount = 0L
    private var sum = 0L
    private var count = 0L
    private var streaming = false

    private fun advance() {
        val now = (monotonic() - start) / 1000L
        if (now <= second) return
        if (streaming) {
            count += now - second
            sum += amount
        }
        for (s in maxOf(second, now - 30) until now) {
            samples[(s % 30).toInt()] = when {
                !streaming -> -1L
                s == second -> amount
                else -> 0L
            }
        }
        second = now
        amount = 0
    }

    @Synchronized
    fun characters(delta: Int) {
        if (delta <= 0) return
        advance()
        streaming = true
        amount += delta
    }

    @Synchronized
    fun tokens(prompt: Int, completion: Int, measured: Boolean = true) {
        advance()
        if (measured && completion >= 0) {
            if (output >= 0 && completion < output) {
                streaming = false
                amount = 0
            } else {
                streaming = true
                amount += completion - maxOf(output, 0)
            }
        }
        input = prompt
        output = completion
    }

    @Synchronized
    fun usage(value: ProtocolUsage) {
        if (value.inputReported) {
            input = value.input
            read = value.cacheReadInput
            write = value.cacheWriteInput
        }
        if (value.outputReported) output = value.output
    }

    fun first(elapsedMs: Long = monotonic() - start) {
        synchronized(this) {
            if (firstMs >= 0 || elapsedMs < 0) return
            firstMs = elapsedMs
        }
        ledger.changed()
    }

    fun route(label: String) {
        if (label != "mihomo" && label != "Tailscale" && label != "系统网络") return
        synchronized(this) {
            if (path == label) return
            path = label
        }
        ledger.changed()
    }

    fun finish(status: InferenceStatus = InferenceStatus.DONE) = ledger.complete(this, status)

    @Synchronized
    internal fun read(status: InferenceStatus = InferenceStatus.LIVE): InferenceCall {
        advance()
        val trace = List(minOf(30L, second).toInt()) { i ->
            samples[((maxOf(0L, second - 30) + i) % 30).toInt()].takeIf { it >= 0 }?.toFloat()
        }
        return call.copy(status = status, firstMs = firstMs.takeIf { it >= 0 }, route = path,
            input = input.takeIf { it >= 0 }, output = output.takeIf { it >= 0 },
            cacheRead = read, cacheWrite = write, trace = trace, sampleSum = sum, sampleCount = count)
    }
}
