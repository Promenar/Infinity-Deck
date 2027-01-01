package com.promenar.infinity.domain.runtime

import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 只记录执行身份和当前分段，不保存工作流参数、输入或产物。 */
internal class WorkflowMonitor {
    data class Event(val id: Long, val session: String, val at: Long, val fraction: Float? = null,
        val finished: Boolean = false, val failed: Boolean = false, val cancelled: Boolean = false)
    private val events = MutableStateFlow(emptyList<Event>())
    val rows = events.asStateFlow()
    private var serial = 0L
    private val lastReportAtMs = mutableMapOf<Long, Long>()

    @Synchronized fun start(session: String): Long {
        val event = Event(++serial, session, System.currentTimeMillis())
        events.value = listOf(event) + events.value
        return event.id
    }

    @Synchronized fun report(id: Long, fraction: Float?) {
        val latest = fraction?.takeIf { it.isFinite() && it in 0f..1f }
        val current = events.value.firstOrNull { it.id == id && !it.finished } ?: return
        if (latest == current.fraction) return
        val now = System.currentTimeMillis()
        val prevFraction = current.fraction
        val lastAt = lastReportAtMs[id]
        val boundary = latest == null || prevFraction == null || latest <= 0f || latest >= 1f
        val stepEnough = prevFraction != null && latest != null && abs(latest - prevFraction) >= MIN_PROGRESS_STEP
        val intervalElapsed = lastAt == null || now - lastAt >= REPORT_THROTTLE_MS
        if (!boundary && !stepEnough && !intervalElapsed) return
        lastReportAtMs[id] = now
        events.value = events.value.map { if (it === current) it.copy(fraction = latest) else it }
    }

    @Synchronized fun finish(id: Long, success: Boolean, cancelled: Boolean = false) {
        val old = events.value.firstOrNull { it.id == id && !it.finished } ?: return
        lastReportAtMs.remove(id)
        val record = old.copy(fraction = null, finished = true, failed = !success && !cancelled,
            cancelled = cancelled, at = System.currentTimeMillis())
        var ended = 0
        events.value = listOf(record) + events.value.filter { it !== old && (!it.finished || ++ended < 100) }
    }

    companion object {
        private const val MIN_PROGRESS_STEP = 0.01f
        private const val REPORT_THROTTLE_MS = 200L
        val shared = WorkflowMonitor()
    }
}
