package com.promenar.infinity.data.repository

enum class WorkspaceLifecycleErrorCode {
    CREATION_ROLLBACK_NOT_AUTHORIZED,
    TARGET_COLLISION,
}

class WorkspaceLifecycleException(
    val code: WorkspaceLifecycleErrorCode,
    val safeMessage: String,
) : IllegalStateException(safeMessage)
