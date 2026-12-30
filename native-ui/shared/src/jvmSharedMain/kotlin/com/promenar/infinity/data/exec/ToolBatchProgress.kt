package com.promenar.infinity.data.exec

import com.promenar.infinity.domain.tool.ToolLiveOutputSink

/** 只接受执行器已确定的工作清单。序号是本次调用内的稳定对象键，不使用模型输出或文件名计数。 */
internal enum class ToolBatchKind { SEARCH, MEDIA, SAVE_IMAGES }
internal enum class BatchItem { PENDING, ACTIVE, DONE, FAILED, SKIPPED }
internal data class BatchSnapshot(val kind: ToolBatchKind, val items: List<BatchItem>)

internal interface ToolBatchChannel {
    fun begin(sessionId: String, owner: String, kind: ToolBatchKind, count: Int): ToolBatchProgress
}

internal fun ToolLiveOutputSink.beginBatch(
    sessionId: String, owner: String?, kind: ToolBatchKind, count: Int,
): ToolBatchProgress? {
    if (owner.isNullOrBlank() || sessionId.isBlank() || count !in 2..100_000) return null
    return (this as? ToolBatchChannel)?.begin(sessionId, owner, kind, count)
}

/** 每次打开都是一个独立批次。终态回执幂等，只有失败项能用更高尝试编号重开。 */
internal class ToolBatchProgress(
    private val sessionId: String,
    private val owner: String,
    private val kind: ToolBatchKind,
    count: Int,
    private val changed: () -> Unit,
) {
    private val states = Array(count) { BatchItem.PENDING }
    private val attempts = IntArray(count)
    private var cached: BatchSnapshot? = null

    @Synchronized
    fun report(index: Int, status: BatchItem, attempt: Int = 0) {
        if (index !in states.indices || status == BatchItem.PENDING || attempt < attempts[index]) return
        val prior = states[index]
        if (prior == BatchItem.DONE || prior == BatchItem.SKIPPED) return
        if (attempt == attempts[index] && (prior == status || prior == BatchItem.FAILED)) return
        states[index] = status
        attempts[index] = attempt
        cached = null
        changed()
    }

    @Synchronized
    fun snapshot(session: String, message: String): BatchSnapshot? {
        if (session != sessionId || message != owner) return null
        return cached ?: BatchSnapshot(kind, states.toList()).also { cached = it }
    }
}
