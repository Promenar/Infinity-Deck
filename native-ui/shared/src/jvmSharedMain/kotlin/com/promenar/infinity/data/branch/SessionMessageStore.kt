package com.promenar.infinity.data.branch

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.*
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.repository.INTERACTIVE_OUTCOME_ACK_PREFIX
import com.promenar.infinity.data.repository.INTERACTIVE_OUTCOME_NAME
import com.promenar.infinity.data.repository.SESSION_DELIVERY_MESSAGE_NAME
import com.promenar.infinity.data.repository.interactiveOutcomeAck
import com.promenar.infinity.domain.branch.*
import com.promenar.infinity.domain.trigger.*
import com.promenar.infinity.ui.chat.ChatStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class SessionMessageOutbox(val targetSessionId: String, val entry: SessionMessageEntry, val wrapUp: Boolean = false, val sequence: Int = 0, val sourceSubagentId: String? = null, val sourceTitle: String = "")

/** 发送副本就是持久 outbox，回执独立保存；接收端按发送消息 id 去重。 */
class SessionMessageStore(
    private val database: InfinityDatabase,
    private val scope: CoroutineScope,
    private val dispatcher: () -> SystemTurnDispatcher,
    private val store: ChatStore,
    private val messages: BranchMessageBridge,
    private val pausedText: () -> String,
) {
    private val json = Json { encodeDefaults = true }
    private val lane = Mutex()
    private val activeLock = Any()
    private val active = mutableSetOf<String>()
    private var interactionObserver: Job? = null
    suspend fun send(sourceId: String, targetId: String, entry: SessionMessageEntry, wrapUp: Boolean, sourceSubagentId: String? = null, sourceTitle: String? = null) = withContext(Dispatchers.IO) {
        lane.withLock {
            val prepared = database.runInDatabaseTransaction {
                val source = checkNotNull(database.sessionDao().getById(sourceId)) { "未找到该会话或子代理" }
                val target = checkNotNull(database.sessionDao().getById(targetId)) { "未找到该会话或子代理" }
                val previous = database.messageDao().getBySession(sourceId).filter { it.name == SENT_MESSAGE_NAME }
                    .mapNotNull { runCatching { json.decodeFromString<SessionMessageOutbox>(it.content).sequence }.getOrNull() }.maxOrNull() ?: 0
                val sequence = Math.addExact(previous, 1)
                val message = Message(id = "session_mail_${UUID.randomUUID()}", role = MessageRole.SYSTEM,
                    name = SENT_MESSAGE_NAME, content = json.encodeToString(SessionMessageOutbox(targetId, entry, wrapUp, sequence, sourceSubagentId, sourceTitle ?: source.title)))
                database.messageDao().insert(message.toEntity(sourceId))
                Triple(source, target, message)
            }
            if (sourceSubagentId == null && store.getSession(sourceId) != null) messages.mirrorPersistedMessage(sourceId, prepared.third)
            enqueue(prepared.first, prepared.second, prepared.third)
        }
    }
    private fun enqueue(source: SessionEntity, target: SessionEntity, message: Message) {
        if (!synchronized(activeLock) { active.add(message.id) }) return
        // 在发送 lane 内同步入桥，直到第一次等待回执才让出。
        scope.launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
            try {
                if (source.agentId != target.agentId) return@launch
                val request = if (message.name == INTERACTIVE_OUTCOME_NAME) interactiveTurn(source, message)
                    else sessionMessageTurn(source, target, message) ?: return@launch
                var retryMillis = 250L
                while (currentCoroutineContext().isActive) {
                    try {
                        val outcome = dispatcher().request(request)
                        if (outcome is SystemTurnOutcome.Completed || outcome is SystemTurnOutcome.NeedsUser ||
                            outcome is SystemTurnOutcome.Skipped && outcome.reason == SystemTurnSkipReason.SESSION_MISSING) {
                            database.runInDatabaseTransaction {
                                if (database.sessionDao().getById(source.id) != null && database.messageDao().getById(message.id)?.sessionId == source.id) {
                                    val ack = if (message.name == INTERACTIVE_OUTCOME_NAME) interactiveOutcomeAck(message)
                                        else Message(id = "session_ack_${message.id}", role = MessageRole.SYSTEM,
                                            name = DELIVERY_MESSAGE_NAME, content = message.id)
                                    if (database.messageDao().getById(ack.id) == null) database.messageDao().insert(ack.toEntity(source.id))
                                }
                            }
                            return@launch
                        }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) {
                        com.promenar.infinity.utils.InfinityLogger.log("[SessionMessage] 送达或回执持久化失败，将重试：${failure::class.java.simpleName}")
                    }
                    delay(retryMillis)
                    retryMillis = (retryMillis * 2).coerceAtMost(30_000)
                    val currentSource = database.sessionDao().getById(source.id) ?: return@launch
                    val currentTarget = database.sessionDao().getById(target.id) ?: return@launch
                    if (currentSource.agentId != source.agentId || currentTarget.agentId != source.agentId) return@launch
                }
            } finally { synchronized(activeLock) { active.remove(message.id) } }
        }
    }

    private fun sessionMessageTurn(source: SessionEntity, target: SessionEntity, message: Message): SystemTurnRequest? {
        val envelope = runCatching { json.decodeFromString<SessionMessageOutbox>(message.content) }.getOrNull() ?: return null
        val received = envelope.entry.copy(direction = SessionMessageEntry.Direction.RECEIVED,
            peerId = envelope.sourceSubagentId ?: source.id,
            peerTitle = envelope.sourceTitle.ifBlank { source.title },
            peerRelation = when {
                envelope.sourceSubagentId != null -> SessionMessageEntry.PeerRelation.SUBAGENT
                source.parentSessionId == target.id -> SessionMessageEntry.PeerRelation.BRANCH
                else -> SessionMessageEntry.PeerRelation.PARENT
            })
        val body = json.encodeToString(received) + if (envelope.wrapUp) "\n请尽快收尾，交回阶段结论与未完成事项。" else ""
        return SystemTurnRequest(target.id, SystemTurnKind.SESSION_MESSAGE, sourceId = received.peerId,
            title = received.peerTitle, body = body, sequence = envelope.sequence, deliveryIds = listOf(message.id))
    }

    private fun interactiveTurn(session: SessionEntity, message: Message): SystemTurnRequest {
        val sourceId = "${SystemTriggerMessage.INTERACTIVE_SOURCE_PREFIX}${session.id}"
        val title = "用户交互结果"
        return SystemTurnRequest(session.id, SystemTurnKind.SESSION_MESSAGE, sourceId, title,
            body = message.content, deliveryIds = listOf(message.id),
            delivery = object : SystemTurnDelivery {
                override suspend fun claim(): SystemTurnDelivery.Claim? = database.runInDatabaseTransaction {
                    val rows = database.messageDao()
                    if (rows.getById("$INTERACTIVE_OUTCOME_ACK_PREFIX${message.id}") != null ||
                        rows.getById(message.id)?.sessionId != session.id) return@runInDatabaseTransaction null
                    object : SystemTurnDelivery.Claim {
                        override suspend fun confirm() = Unit
                        override fun release() = Unit
                    }
                }
            })
    }

    /** 进入模型安全边界时补齐已落盘记录，避免等待另一协程收到 Room 失效通知。 */
    internal suspend fun stageInteractiveOutcomes(sessionId: String) = withContext(Dispatchers.IO) {
        lane.withLock {
            val outcomes = database.messageDao().getUndeliveredInteractiveOutcomes(sessionId)
            if (outcomes.isEmpty()) return@withLock
            val session = database.sessionDao().getById(sessionId) ?: return@withLock
            outcomes.forEach { enqueue(session, session, it.toDomain()) }
        }
    }

    /** Room 事务写入的是持久邮箱，启动恢复和活跃会话共用同一个送达入口。 */
    private fun observeInteractiveOutcomes() {
        if (interactionObserver?.isActive == true) return
        interactionObserver = scope.launch(Dispatchers.IO) {
            database.messageDao().observeUndeliveredInteractiveOutcomes().collect { outcomes ->
                lane.withLock {
                    for ((sessionId, rows) in outcomes.groupBy { it.sessionId }) {
                        val session = database.sessionDao().getById(sessionId) ?: continue
                        rows.forEach { enqueue(session, session, it.toDomain()) }
                    }
                }
            }
        }
    }

    suspend fun recover() = withContext(Dispatchers.IO) {
        lane.withLock {
            observeInteractiveOutcomes()
            database.sessionDao().getAll().forEach { session ->
                val rows = database.messageDao().getBySession(session.id)
                val confirmed = rows.filter { it.name == DELIVERY_MESSAGE_NAME }.mapTo(hashSetOf()) { it.content }
                rows.filter { it.name == SENT_MESSAGE_NAME && it.id !in confirmed }
                    .sortedBy { runCatching { json.decodeFromString<SessionMessageOutbox>(it.content).sequence }.getOrDefault(Int.MAX_VALUE) }.forEach envelopeLoop@ { row ->
                    val envelope = runCatching { json.decodeFromString<SessionMessageOutbox>(row.content) }.getOrNull() ?: return@envelopeLoop
                    database.sessionDao().getById(envelope.targetSessionId)?.let { enqueue(session, it, row.toDomain()) }
                }
            }
        }
    }
    suspend fun recordSubagentSend(sourceId: String, runId: String, title: String, text: String) = withContext(Dispatchers.IO) {
        val entry = SessionMessageEntry(SessionMessageEntry.Direction.SENT, runId, SessionMessageEntry.PeerRelation.SUBAGENT, title, text, System.currentTimeMillis())
        val message = Message("session_record_${UUID.randomUUID()}", MessageRole.SYSTEM, json.encodeToString(entry), name = RECORD_MESSAGE_NAME)
        database.messageDao().insert(message.toEntity(sourceId))
        if (store.getSession(sourceId) != null) messages.mirrorPersistedMessage(sourceId, message)
    }
    /** 仅空闲时的新消息轮计数，步骤插入不计；同一持久消息的恢复不二次累加。 */
    suspend fun admitWake(sessionId: String, userId: String, kind: SystemTurnKind): Boolean = withContext(Dispatchers.IO) {
        if (kind != SystemTurnKind.SESSION_MESSAGE) return@withContext true
        val sourceId = database.messageDao().getById(userId)?.let { SystemTriggerMessage.parse(it.content)?.sourceId }
        if (sourceId?.startsWith(SystemTriggerMessage.INTERACTIVE_SOURCE_PREFIX) == true) return@withContext true
        var marker: Message? = null
        val allowed = database.runInDatabaseTransaction {
            val session = database.sessionDao().getById(sessionId) ?: return@runInDatabaseTransaction false
            val existing = database.messageDao().getById("session_wake_$userId")
            if (existing != null) return@runInDatabaseTransaction existing.content == "admitted" && !session.sessionAutoProcessingPaused
            val canWake = session.sessionAutoWakeCount < BranchLimits.MAX_AUTO_WAKES && !session.sessionAutoProcessingPaused
            database.sessionDao().updateRow(session.copy(sessionAutoWakeCount = if (canWake) session.sessionAutoWakeCount + 1 else session.sessionAutoWakeCount,
                sessionAutoProcessingPaused = !canWake))
            database.messageDao().insert(Message(id = "session_wake_$userId", role = MessageRole.SYSTEM,
                name = WAKE_MESSAGE_NAME, content = if (canWake) "admitted" else "paused").toEntity(sessionId))
            if (!canWake) {
                marker = Message(id = "session_pause_$userId", role = MessageRole.SYSTEM, name = PAUSED_MESSAGE_NAME, content = pausedText())
                database.messageDao().insert(marker!!.toEntity(sessionId))
            }
            canWake
        }
        marker?.let { if (store.getSession(sessionId) != null) messages.mirrorPersistedMessage(sessionId, it) }
        database.sessionDao().getById(sessionId)?.let { persisted ->
            store.updateSession(sessionId) { it.copy(sessionAutoWakeCount = persisted.sessionAutoWakeCount,
                sessionAutoProcessingPaused = persisted.sessionAutoProcessingPaused) }
        }
        allowed
    }
    suspend fun resetForUserInput(sessionId: String) = withContext(Dispatchers.IO) {
        database.runInDatabaseTransaction {
            val session = database.sessionDao().getById(sessionId) ?: return@runInDatabaseTransaction
            if (session.sessionAutoWakeCount != 0 || session.sessionAutoProcessingPaused)
                database.sessionDao().updateRow(session.copy(sessionAutoWakeCount = 0, sessionAutoProcessingPaused = false))
        }
        store.updateSession(sessionId) { it.copy(sessionAutoWakeCount = 0, sessionAutoProcessingPaused = false) }
    }
    companion object {
        const val SENT_MESSAGE_NAME = "session_message_sent"
        const val RECORD_MESSAGE_NAME = "session_message_record"
        const val DELIVERY_MESSAGE_NAME = SESSION_DELIVERY_MESSAGE_NAME
        const val WAKE_MESSAGE_NAME = "session_message_wake"
        const val PAUSED_MESSAGE_NAME = "session_auto_processing_paused"
        internal val internalMessageNames = listOf(DELIVERY_MESSAGE_NAME, WAKE_MESSAGE_NAME,
            BranchWorktreeAuthorization.MESSAGE_NAME, INTERACTIVE_OUTCOME_NAME, SystemTriggerMessage.INTERACTIVE_DELIVERY_NAME)
        fun isInternal(name: String?) = name in internalMessageNames
        /**
         * 只在会话记录里显示的条目：发送副本、发给子代理的记录与自动处理暂停标记。它们以 SYSTEM 角色写在工具调用与结果之间，
         * 不能作为用户轮次边界，也不进入模型历史（发送内容已在 `session_send` 调用参数中）。
         */
        fun isTimelineRecord(name: String?) = name in setOf(SENT_MESSAGE_NAME, RECORD_MESSAGE_NAME, PAUSED_MESSAGE_NAME)
    }
}
