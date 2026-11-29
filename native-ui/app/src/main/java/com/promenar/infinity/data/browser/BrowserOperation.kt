package com.promenar.infinity.data.browser

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

internal const val BROWSER_ACTION_TIMEOUT_MS = 50_000L
internal const val BROWSER_CONTROL_TIMEOUT_MS = 8_000L
internal const val BROWSER_HANDOFF_TIMEOUT_MS = 10 * 60_000L

internal suspend fun <T> withBrowserTimeout(
    timeoutMs: Long,
    code: String,
    message: String,
    block: suspend () -> T,
): T = (withTimeoutOrNull(timeoutMs) { BrowserCompletion(block()) }
    ?: throw BrowserActionException(code, message)).value

private data class BrowserCompletion<T>(val value: T)

/** 关闭页面时唤醒导航、脚本回调及人工交接等挂起操作。 */
internal class BrowserOperationLifetime {
    private val ended = CompletableDeferred<BrowserActionException>()

    fun end(code: String, message: String) {
        ended.complete(BrowserActionException(code, message))
    }

    suspend fun <T> run(block: suspend () -> T): T = supervisorScope {
        if (ended.isCompleted) throw ended.await()
        val action = async(start = CoroutineStart.UNDISPATCHED) { block() }
        try {
            select {
                ended.onAwait { throw it }
                action.onAwait { it }
            }
        } finally {
            action.cancel()
        }
    }
}
