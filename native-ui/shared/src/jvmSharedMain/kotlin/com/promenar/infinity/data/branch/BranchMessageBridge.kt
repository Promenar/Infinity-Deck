package com.promenar.infinity.data.branch

import com.promenar.infinity.data.model.Message

interface BranchMessageBridge {
    suspend fun addMessage(sessionId: String, message: Message)
    fun mirrorPersistedMessage(sessionId: String, message: Message)
    suspend fun mirrorPersistedPendingApprovalState(sessionId: String, messageId: String, toolCallIds: List<String>?)
}
