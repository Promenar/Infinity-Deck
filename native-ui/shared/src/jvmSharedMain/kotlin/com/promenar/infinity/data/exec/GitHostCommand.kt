package com.promenar.infinity.data.exec

import java.io.File

internal fun prepareGitHostCommand(
    executable: String,
    directory: File,
    arguments: List<String>,
    timeoutSeconds: Int,
    environment: Map<String, String>,
    guard: GitRepositoryGuard,
    memoryWatch: (() -> CommandMemoryWatch)? = null,
): BuiltinCommandRequest = BuiltinCommandRequest(
    listOf(executable) + arguments, directory, environment + guard.environment(directory, arguments),
    timeoutSeconds = timeoutSeconds, memoryWatch = memoryWatch,
)
