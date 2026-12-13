package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.model.TurnMemoryState
import com.promenar.infinity.domain.repository.IMessageRepository
import com.promenar.infinity.domain.repository.ISessionRepository
import com.promenar.infinity.domain.ports.ConversationMemoryPort
import com.promenar.infinity.ui.chat.ChatStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

fun MessageManager(
    store: ChatStore,
    messageRepository: IMessageRepository,
    sessionRepository: ISessionRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    hooks: MessageManagerHooks = MessageManagerHooks(),
    memoryLifecycle: com.promenar.infinity.data.rag.ConversationMemoryLifecycle?,
    stateBoardRepository: com.promenar.infinity.data.repository.StateBoardRepository? = null,
    isSessionGenerating: (String) -> Boolean = { id -> store.get().currentGeneratingSessionId == id },
): MessageManager = MessageManager(
    store, messageRepository, sessionRepository, scope, hooks,
    memoryLifecycle?.let { android -> object : ConversationMemoryPort {
        override suspend fun onMessagesRemoved(sessionId: String) = android.onMessagesRemoved(sessionId)
        override suspend fun onMessagesRestored(sessionId: String) = android.onMessagesRestored(sessionId)
        override suspend fun onMessageEdited(sessionId: String, messageId: String): Map<String, TurnMemoryState> = android.onMessageEdited(sessionId, messageId)
        override suspend fun purgeExpired() = android.purgeExpired()
        override suspend fun removeTurn(sessionId: String, assistantMessageId: String): Int = android.removeTurn(sessionId, assistantMessageId)
        override suspend fun rewriteTurn(sessionId: String, assistantMessageId: String): Int = android.rewriteTurn(sessionId, assistantMessageId)
        override suspend fun turnChunkCount(sessionId: String, assistantMessageId: String): Int = android.turnChunkCount(sessionId, assistantMessageId)
    } }, stateBoardRepository, isSessionGenerating,
)
