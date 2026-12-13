package com.promenar.infinity.background.schedule

import com.promenar.infinity.data.schedule.DefaultScheduledTaskController

/** 系统回调先经过宿主的恢复闸门，再将到期领取与重新排期交给共享控制器。 */
internal class ScheduledTaskCallbacks(
    private val controller: () -> DefaultScheduledTaskController,
    private val awaitRestoreReady: suspend () -> Unit = {},
    private val isRestoreBlocking: () -> Boolean = { false },
) {
    suspend fun fire(
        id: String,
        reschedule: Boolean = true,
        executionToken: String? = null,
        background: Boolean = true,
    ) {
        awaitRestoreReady()
        if (!isRestoreBlocking()) controller().fire(id, reschedule, executionToken, background)
    }

    suspend fun reconcile(preservePeriodicTaskId: String? = null) {
        awaitRestoreReady()
        if (!isRestoreBlocking()) controller().reconcile(preservePeriodicTaskId)
    }

    suspend fun stopped(id: String, stopReason: Int, executionToken: String? = null): Boolean {
        awaitRestoreReady()
        return !isRestoreBlocking() && controller().stopped(id, stopReason, executionToken)
    }
}
