package com.promenar.infinity.desktop.parity

import com.promenar.infinity.background.schedule.DesktopScheduleBackend
import com.promenar.infinity.data.local.db.entity.ScheduledTaskEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopScheduleParityTest {
    @Test
    fun `备份暂停等待在途回调结束且恢复后只触发重排的定时器`() = runTest {
        val entered = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        val fired = mutableListOf<String>()
        DesktopScheduleBackend(backgroundScope, clock = { testScheduler.currentTime }) { id ->
            fired += id
            if (id == "in-flight") {
                entered.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    finished.complete(Unit)
                }
            }
        }.use { backend ->
            backend.schedule(task("in-flight", 10, 1))
            backend.schedule(task("old", 50, 2))
            advanceTimeBy(10)
            runCurrent()
            assertTrue(entered.isCompleted)

            backend.pauseAndDrain()
            assertTrue(finished.isCompleted)
            advanceTimeBy(60)
            runCurrent()
            assertEquals(listOf("in-flight"), fired)

            backend.resumeTimers()
            backend.schedule(task("new", 80, 3))
            advanceTimeBy(10)
            runCurrent()
            assertEquals(listOf("in-flight", "new"), fired)
        }
    }

    private fun task(id: String, due: Long, jobId: Int) = ScheduledTaskEntity(
        id = id,
        sessionId = "schedule-session",
        name = "测试定时器",
        prompt = "测试回合",
        triggerType = "interval",
        triggerValue = "60",
        zoneId = "UTC",
        exactRequested = false,
        exactEffective = false,
        enabled = true,
        nextFireAtMillis = due,
        runCount = 0,
        maxRuns = null,
        expiresAtMillis = null,
        lastFiredAtMillis = null,
        lastResult = null,
        createdAtMillis = 0,
        jobId = jobId,
    )
}
