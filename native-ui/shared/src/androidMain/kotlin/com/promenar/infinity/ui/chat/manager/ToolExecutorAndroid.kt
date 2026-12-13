package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.linux.LinuxExecutionStatus
import com.promenar.infinity.data.linux.observeLinuxExecution

internal actual suspend fun <T> observePlatformLinuxExecution(
    sessionId: String?, summarize: (T) -> ToolCommandStatus, action: suspend () -> T,
): T = observeLinuxExecution(sessionId, { value ->
    val status = summarize(value)
    LinuxExecutionStatus(status.exitCode, status.timedOut)
}, action)
