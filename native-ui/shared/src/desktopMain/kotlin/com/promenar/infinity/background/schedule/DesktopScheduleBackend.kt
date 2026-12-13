package com.promenar.infinity.background.schedule

import com.promenar.infinity.data.local.db.entity.ScheduledTaskEntity
import com.promenar.infinity.data.schedule.ScheduleBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** Room 保存下一触发时刻，进程内计时器只负责唤醒同一控制器。 */
internal class DesktopScheduleBackend(
    parent: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val fire: suspend (String) -> Unit,
) : ScheduleBackend, AutoCloseable {
    private val job = SupervisorJob(parent.coroutineContext[Job])
    private val scope = CoroutineScope(parent.coroutineContext + job)
    private val lock = Any()
    private val pending = mutableMapOf<String, Job>()
    private var paused = false

    override fun canUseExact(): Boolean = true

    override fun schedule(task: ScheduledTaskEntity) {
        val due = task.nextFireAtMillis ?: return
        synchronized(lock) {
            pending.remove(task.id)?.cancel()
            if (paused || !job.isActive || !task.enabled) return
            val timer = scope.launch(start = CoroutineStart.LAZY) {
                while (clock() < due) {
                    delay((due - clock()).coerceIn(1, MAX_DELAY_MILLIS))
                }
                val self = coroutineContext[Job]
                val isCurrent = synchronized(lock) {
                    if (pending[task.id] !== self) false
                    else {
                        pending.remove(task.id)
                        true
                    }
                }
                if (isCurrent) fire(task.id)
            }
            pending[task.id] = timer
            timer.start()
        }
    }

    override fun cancel(task: ScheduledTaskEntity) {
        synchronized(lock) { pending.remove(task.id)?.cancel() }
    }

    suspend fun pauseAndDrain() {
        val running = synchronized(lock) {
            paused = true
            pending.clear()
            job.children.toList().onEach { it.cancel() }
        }
        running.joinAll()
    }

    fun resumeTimers() {
        synchronized(lock) { paused = false }
    }

    override fun close() {
        synchronized(lock) {
            paused = true
            pending.clear()
            job.cancel()
        }
    }

    private companion object {
        const val MAX_DELAY_MILLIS = 60_000L
    }
}
