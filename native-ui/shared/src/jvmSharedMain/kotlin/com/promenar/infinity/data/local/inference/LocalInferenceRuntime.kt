package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.inference.InferenceAttempt
import com.promenar.infinity.data.inference.InferenceStatus
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LocalOperationKind { GENERATE, EMBED, RERANK, LOAD, UNLOAD, PREPARE }

/** 每次引擎调用只记录时间和计数。时间使用 Unix 毫秒，不留存输入、输出或模型文件路径。 */
data class LocalInferenceOperation(
    val id: Long,
    val slot: SlotType,
    val kind: LocalOperationKind,
    val queuedAtMs: Long,
    val startedAtMs: Long? = null,
    val firstTokenAtMs: Long? = null,
    val endedAtMs: Long? = null,
    val promptTokens: Int? = null,
    val completionTokens: Int? = null,
    val failed: Boolean = false,
    val cancelled: Boolean = false,
)

data class LocalInferenceRuntime(
    val owner: LocalInferenceOperation? = null,
    val waiting: List<LocalInferenceOperation> = emptyList(),
    val lastGeneration: LocalInferenceOperation? = null,
)

/** 从模型解码循环直接接收累计数，保持与最终用量相同的口径。 */
fun interface LocalTokenObserver {
    fun update(promptTokens: Int, completionTokens: Int)
}

internal class LocalInferenceMonitor {
    private val nextId = AtomicLong()
    private val events = MutableStateFlow(LocalInferenceRuntime())
    val state = events.asStateFlow()

    // 生成期间只有持锁的后端写入。读侧按需取快照，不为每个 Token 分配对象或发送事件。
    internal class Progress(val id: Long) : LocalTokenObserver {
        var attempt: InferenceAttempt? = null
        @Volatile private var input = -1
        @Volatile private var output = -1

        override fun update(promptTokens: Int, completionTokens: Int) {
            attempt?.tokens(promptTokens, completionTokens)
            if (input != promptTokens) input = promptTokens
            output = completionTokens
        }

        fun receipt(promptTokens: Int, completionTokens: Int) {
            attempt?.tokens(promptTokens, completionTokens, measured = false)
            input = promptTokens
            output = completionTokens
        }

        fun sample(operation: LocalInferenceOperation): LocalInferenceOperation {
            val count = output
            return if (count < 0 || operation.id != id) operation
            else operation.copy(promptTokens = input, completionTokens = count)
        }
    }

    @Volatile private var progress: Progress? = null

    fun snapshot(): LocalInferenceRuntime {
        val state = events.value
        val current = state.owner ?: return state
        val meter = progress ?: return state
        return state.copy(owner = meter.sample(current))
    }

    fun operation(slot: SlotType, kind: LocalOperationKind) =
        LocalInferenceOperation(nextId.incrementAndGet(), slot, kind, System.currentTimeMillis())

    fun enqueue(op: LocalInferenceOperation) {
        events.update { it.copy(waiting = it.waiting + op) }
    }

    fun dequeue(op: LocalInferenceOperation) {
        events.update { it.copy(waiting = it.waiting - op) }
    }

    fun acquired(op: LocalInferenceOperation) {
        if (op.kind == LocalOperationKind.GENERATE) progress = Progress(op.id)
        val owner = op.copy(startedAtMs = System.currentTimeMillis())
        events.update { it.copy(owner = owner, waiting = if (it.waiting.isEmpty()) it.waiting else it.waiting - op) }
    }

    fun currentProgress(): Progress = checkNotNull(progress)

    fun firstText() {
        val meter = currentProgress()
        meter.attempt?.first()
        val now = System.currentTimeMillis()
        events.update { it.copy(owner = meter.sample(checkNotNull(it.owner)).copy(firstTokenAtMs = now)) }
    }

    fun released(error: Throwable?) {
        val last = snapshot().owner?.takeIf { it.kind == LocalOperationKind.GENERATE }?.copy(
            endedAtMs = System.currentTimeMillis(),
            cancelled = error is CancellationException,
            failed = error != null && error !is CancellationException,
        )
        events.update { it.copy(owner = null, lastGeneration = last ?: it.lastGeneration) }
        progress?.attempt?.finish(when (error) {
            null -> InferenceStatus.DONE
            is CancellationException -> InferenceStatus.CANCELLED
            else -> InferenceStatus.FAILED
        })
        progress = null
    }
}
