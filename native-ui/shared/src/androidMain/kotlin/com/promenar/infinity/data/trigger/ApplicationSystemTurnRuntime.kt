package com.promenar.infinity.data.trigger

import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.generation.GenerationInteractionStore
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.session.SessionDeletingException
import com.promenar.infinity.domain.generation.*
import com.promenar.infinity.domain.trigger.*
import com.promenar.infinity.background.generation.GenerationForegroundController
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.MessageManager
import com.promenar.infinity.utils.InfinityLogger
import java.time.OffsetDateTime
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield

/** 与页面共用应用级生成器、消息管理器及会话载入锁。 */
class ApplicationSystemTurnRuntime(
    startup: StateFlow<BackupStartupState>,
    store: ChatStore,
    findSession: suspend (String) -> Session?,
    exists: suspend (String) -> Boolean,
    hasApproval: suspend (String) -> Boolean,
    messages: MessageManager,
    coordinator: GenerationCoordinator,
    foreground: GenerationForegroundController,
    interactions: GenerationInteractionStore,
    executionGate: SessionExecutionGate,
    notify: suspend (SystemTurnRequest, SystemTurnOutcome, String?) -> Unit,
    failureText: (GenerationError?) -> String,
    subagentCompletions: SubagentCompletionSteering? = null,
    admitMessageWake: suspend (String, String, SystemTurnKind) -> Boolean = { _, _, _ -> true },
) : DefaultSystemTurnRuntime(
    startup = startup,
    store = store,
    findSession = findSession,
    exists = exists,
    hasApproval = hasApproval,
    messages = messages,
    coordinator = coordinator,
    trackForeground = { foreground.track(it) },
    interactions = interactions,
    executionGate = executionGate,
    notify = notify,
    failureText = failureText,
    subagentCompletions = subagentCompletions,
    admitMessageWake = admitMessageWake,
)
