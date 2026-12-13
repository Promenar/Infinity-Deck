package com.promenar.infinity.data.trigger

import com.promenar.infinity.data.branch.asBranchMessageBridge
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.MessageManager

internal suspend fun SubagentCompletionSteering.deliver(
    sessionId: String,
    store: ChatStore,
    messages: MessageManager,
    consumerAssistantId: String? = null,
): SubagentCompletionSteering.Delivered? = deliver(sessionId, store, messages.asBranchMessageBridge(), consumerAssistantId)
