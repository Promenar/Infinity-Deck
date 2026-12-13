package com.promenar.infinity.desktop

/** 尽力关闭全部依赖，保留首个异常与后续异常。 */
internal suspend fun closeDesktopResources(vararg actions: suspend () -> Unit) {
    val failures = DesktopShutdownFailures()
    actions.forEach { action -> failures.capture { action() } }
    failures.rethrow()
}

internal fun closeDesktopResourcesImmediately(vararg actions: () -> Unit) {
    val failures = DesktopShutdownFailures()
    actions.forEach { action -> failures.capture(action) }
    failures.rethrow()
}

private class DesktopShutdownFailures {
    private var first: Throwable? = null

    inline fun capture(action: () -> Unit) {
        try {
            action()
        } catch (error: Throwable) {
            val previous = first
            if (previous == null) first = error
            else if (previous !== error) previous.addSuppressed(error)
        }
    }

    fun rethrow() {
        first?.let { throw it }
    }
}
