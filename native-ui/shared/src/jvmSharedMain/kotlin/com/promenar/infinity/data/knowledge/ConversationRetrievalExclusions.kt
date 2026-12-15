package com.promenar.infinity.data.knowledge

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext

/** 将待替换来源限定在当前会话的检索调用中，跨工具与 IO 调度传递。 */
internal class ConversationRetrievalExclusions(
    val sessionId: String,
    val messageIds: Set<String>,
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ConversationRetrievalExclusions>
}

internal suspend fun retrievalExcludedMessageIds(sessionId: String): Set<String> =
    currentCoroutineContext()[ConversationRetrievalExclusions]
        ?.takeIf { it.sessionId == sessionId }?.messageIds.orEmpty()

internal suspend fun <T> withRetrievalExclusions(
    sessionId: String,
    messageIds: Set<String>,
    block: suspend () -> T,
): T {
    if (messageIds.isEmpty()) return block()
    val exclusions = ConversationRetrievalExclusions(sessionId, retrievalExcludedMessageIds(sessionId) + messageIds)
    return withContext(exclusions) { block() }
}
