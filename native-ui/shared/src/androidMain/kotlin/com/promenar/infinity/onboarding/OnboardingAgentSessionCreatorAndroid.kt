package com.promenar.infinity.onboarding

import com.promenar.infinity.data.model.Session
import com.promenar.infinity.ui.chat.ChatStore

internal suspend fun createOnboardingAgentSession(
    modelId: String,
    createAgent: suspend () -> String,
    newSessionId: () -> String,
    createSession: suspend (Session) -> Unit,
    deleteSession: suspend (String) -> Unit,
    deleteAgent: suspend (String) -> Unit,
    chatStore: ChatStore,
    recordCheckpoint: (String, String) -> Boolean,
    loadSession: suspend (String) -> Session? = { null },
): OnboardingAgentSession = createOnboardingAgentSession(
    modelId = modelId,
    createAgent = createAgent,
    newSessionId = newSessionId,
    createSession = createSession,
    deleteSession = deleteSession,
    deleteAgent = deleteAgent,
    upsertSessionInMemory = { chatStore.upsertSession(it) },
    removeSessionInMemory = { chatStore.removeSession(it) },
    recordCheckpoint = recordCheckpoint,
    loadSession = loadSession,
)
