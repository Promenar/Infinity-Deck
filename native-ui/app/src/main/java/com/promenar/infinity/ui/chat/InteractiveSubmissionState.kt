package com.promenar.infinity.ui.chat

import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class InteractiveSubmissionState(
    val toolCallId: String,
    val kind: InteractiveSubmissionKind,
    val summary: String,
    val phase: InteractiveSubmissionPhase,
    val isAsync: Boolean = false,
)

enum class InteractiveSubmissionKind { ASK_USER, SECRET_INPUT, BRANCH_PLAN }
enum class InteractiveSubmissionPhase { SUBMITTING, RESUMING }

/** 异步交互（`wait = "async"`）落盘后的一次性轻提示，交由顶部悬浮胶囊短暂确认，不再挂在列表尾部。 */
data class AsyncInteractiveNotice(
    val sessionId: String,
    val kind: InteractiveSubmissionKind,
    val summary: String,
)

internal class InteractiveSubmissions(private val currentSession: StateFlow<String?>) {
    data class Key(val sessionId: String, val assistantId: String, val toolCallId: String, val kind: InteractiveSubmissionKind)
    class Entry(val key: Key, val summary: String, val isAsync: Boolean, task: GenerationTaskSnapshot?) {
        val acceptedAt = System.nanoTime()
        private val traceId = UUID.randomUUID().toString()
        var previousTaskId = task?.taskId
        var previousAssistantId = task?.assistantMessageId
        var phase = InteractiveSubmissionPhase.SUBMITTING
        var continuationId: String? = null
        var continuationTaskId: String? = null

        fun diagnostic(stage: String) {
            val now = System.nanoTime()
            InfinityLogger.diagnostic("interaction.submission", mapOf(
                "traceId" to traceId,
                "stage" to stage,
                "kind" to key.kind.name,
                "elapsedMs" to (now - acceptedAt) / 1_000_000,
                "monotonicMs" to now / 1_000_000,
            ))
        }
    }

    private val lock = Any()
    private val entries = linkedMapOf<Key, Entry>()
    private val mutableState = MutableStateFlow<InteractiveSubmissionState?>(null)
    val state = mutableState.asStateFlow()

    fun accept(key: Key, summary: String, isAsync: Boolean, task: GenerationTaskSnapshot?): Entry? = synchronized(lock) {
        if (currentSession.value != key.sessionId || key in entries) return@synchronized null
        Entry(key, summary, isAsync, task).also { entry ->
            entries[key] = entry
            entry.diagnostic("accepted")
            publish()
        }
    }

    fun find(key: Key): Entry? = synchronized(lock) {
        entries[key]
    }

    fun persisted(entry: Entry, continuationId: String?, task: GenerationTaskSnapshot?) = synchronized(lock) {
        if (entries[entry.key] !== entry) return@synchronized
        entry.continuationId = continuationId
        if (entry.isAsync) {
            // 提交落盘期间启动的步骤可能尚未读取这一份回执。
            entry.previousTaskId = task?.taskId
            entry.previousAssistantId = task?.assistantMessageId
        }
        entry.phase = InteractiveSubmissionPhase.RESUMING
        entry.diagnostic("persisted")
        publish()
    }

    fun started(entry: Entry, taskId: String) = synchronized(lock) {
        entry.diagnostic("started")
        if (entries[entry.key] === entry) entry.continuationTaskId = taskId
    }

    fun clear(entry: Entry) = synchronized(lock) {
        if (entries[entry.key] === entry) entries.remove(entry.key)
        publish()
    }

    fun clearSession(sessionId: String) = synchronized(lock) {
        entries.keys.removeAll { it.sessionId == sessionId }
        publish()
    }

    fun refresh(tasks: Map<String, GenerationTaskSnapshot>) = synchronized(lock) {
        entries.values.removeAll { entry ->
            val task = tasks[entry.key.sessionId] ?: return@removeAll false
            if (entry.phase != InteractiveSubmissionPhase.RESUMING || task.phase !in SETTLED_PHASES) return@removeAll false
            val next = task.taskId == entry.continuationTaskId || (entry.continuationId?.let { it == task.assistantMessageId }
                ?: (task.taskId != entry.previousTaskId || task.assistantMessageId != entry.previousAssistantId))
            if (next) entry.diagnostic("generation_progress")
            next
        }
        publish()
    }

    private fun publish() {
        val visible = entries.values.lastOrNull { it.key.sessionId == currentSession.value }
        mutableState.value = visible?.let {
            InteractiveSubmissionState(it.key.toolCallId, it.key.kind, it.summary, it.phase, it.isAsync)
        }
    }

    companion object {
        private val SETTLED_PHASES = setOf(GenerationPhase.CONNECTING, GenerationPhase.STREAMING,
            GenerationPhase.COMPLETED, GenerationPhase.FAILED, GenerationPhase.CANCELLED,
            GenerationPhase.PERSISTENCE_FAILED, GenerationPhase.WAITING_INPUT, GenerationPhase.WAITING_APPROVAL)
    }
}
