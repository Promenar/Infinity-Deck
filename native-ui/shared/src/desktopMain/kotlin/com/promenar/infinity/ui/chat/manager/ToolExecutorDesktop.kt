package com.promenar.infinity.ui.chat.manager

internal actual suspend fun <T> observePlatformLinuxExecution(
    sessionId: String?, summarize: (T) -> ToolCommandStatus, action: suspend () -> T,
): T = action()
