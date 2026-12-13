package com.promenar.infinity.data.branch

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.trigger.SystemTurnDispatcher
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.MessageManager
import kotlinx.coroutines.CoroutineScope

internal fun MessageManager.asBranchMessageBridge(): BranchMessageBridge = object : BranchMessageBridge {
    override suspend fun addMessage(sessionId: String, message: Message) {
        this@asBranchMessageBridge.addMessage(sessionId, message)
    }

    override fun mirrorPersistedMessage(sessionId: String, message: Message) {
        this@asBranchMessageBridge.mirrorPersistedMessage(sessionId, message)
    }

    override suspend fun mirrorPersistedPendingApprovalState(sessionId: String, messageId: String, toolCallIds: List<String>?) {
        this@asBranchMessageBridge.mirrorPersistedPendingApprovalState(sessionId, messageId, toolCallIds)
    }
}

@Suppress("FunctionName")
fun BranchSessionService(
    database: InfinityDatabase,
    plans: BranchPlanLedger,
    questions: AskUserLedgerRepository,
    scope: CoroutineScope,
    coordinator: GenerationCoordinator,
    store: ChatStore,
    messages: MessageManager,
    load: suspend (String) -> Session?,
    ensurePrivateRoot: suspend (String) -> Unit,
    worktrees: BranchWorktreeService,
    mailbox: SessionMessageStore,
    gate: SessionExecutionGate,
    track: (GenerationTaskSnapshot) -> Unit,
    worktreeFailedText: (String) -> String,
    subagentTitle: suspend (String, String) -> String = { _, id -> id },
    reconcileSharedSource: suspend (String, String) -> Unit = { _, _ -> },
): BranchSessionService = BranchSessionService(
    database, plans, questions, scope, coordinator, store, messages.asBranchMessageBridge(), load,
    ensurePrivateRoot, worktrees, mailbox, gate, track, worktreeFailedText, subagentTitle, reconcileSharedSource,
)

@Suppress("FunctionName")
fun SessionMessageStore(
    database: InfinityDatabase,
    scope: CoroutineScope,
    dispatcher: () -> SystemTurnDispatcher,
    store: ChatStore,
    messages: MessageManager,
    pausedText: () -> String,
): SessionMessageStore = SessionMessageStore(database, scope, dispatcher, store, messages.asBranchMessageBridge(), pausedText)
