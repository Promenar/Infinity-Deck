package com.promenar.infinity.domain.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 只记录执行身份和当前分段，不保存工作流参数、输入或产物。 */
internal class WorkflowMonitor {
    data class Event(val id: Long, val session: String, val at: Long, val fraction: Float? = null,
        val finished: Boolean = false, val failed: Boolean = false, val cancelled: Boolean = false)
    private val events = MutableStateFlow(emptyList<Event>())
    val rows = events.asStateFlow()
    private var serial = 0L

    @Synchronized fun start(session: String): Long {
        val event = Event(++serial, session, System.currentTimeMillis())
        events.value = listOf(event) + events.value
        return event.id
    }

    @Synchronized fun report(id: Long, fraction: Float?) {
        val latest = fraction?.takeIf { it.isFinite() && it in 0f..1f }
        val current = events.value.firstOrNull { it.id == id && !it.finished } ?: return
        if (latest == current.fraction) return
        events.value = events.value.map { if (it === current) it.copy(fraction = latest) else it }
    }

    @Synchronized fun finish(id: Long, success: Boolean, cancelled: Boolean = false) {
        val old = events.value.firstOrNull { it.id == id && !it.finished } ?: return
        val record = old.copy(fraction = null, finished = true, failed = !success && !cancelled,
            cancelled = cancelled, at = System.currentTimeMillis())
        var ended = 0
        events.value = listOf(record) + events.value.filter { it !== old && (!it.finished || ++ended < 100) }
    }

    companion object { val shared = WorkflowMonitor() }
}
