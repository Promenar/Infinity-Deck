package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.chat.queue.PanelMessageOrigin
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.model.toEntity
import com.promenar.infinity.data.production.ProductionKind
import com.promenar.infinity.data.production.ProductionUserAction
import com.promenar.infinity.data.production.ReviewDispatchResult
import com.promenar.infinity.data.production.ReviewKind
import com.promenar.infinity.data.production.ReviewTarget
import com.promenar.infinity.data.production.queuedReviewRound
import com.promenar.infinity.data.production.unsentReviews
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.ask.AskUserAnswer
import com.promenar.infinity.domain.secret.SecretSlotState
import com.promenar.infinity.ui.chat.manager.AskUserTool
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopGenerationAndToolsParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `制作评审通过聊天队列归档送达并回退撤回的轮次`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory)).use { graph ->
            val sessionId = "production-review"
            graph.database.sessionDao().insert(SessionEntity(sessionId, "agent", createdAt = 1, updatedAt = 1))
            graph.wave2S2.prepareSession(sessionId)
            val repository = graph.productionRepository
            val queue = graph.composerQueueStore
            val created = repository.define(sessionId, "制作评审样本", ProductionKind.FILM)
            val projectId = created.production.id
            val firstNote = "保留开场镜头"
            repository.apply(sessionId, created.revision, ProductionUserAction.Review(
                ReviewTarget.project(), ReviewKind.SUGGEST, firstNote,
            ))

            suspend fun enqueueReview(round: Int, note: String) {
                val result = graph.productionReviewDispatcher.send(sessionId) { message, origin ->
                    queue.enqueue(sessionId, message, origin = origin)
                    ReviewDispatchResult.QUEUED
                }
                assertEquals(ReviewDispatchResult.QUEUED, result.result)
                assertEquals(round, result.round)
                assertEquals(1, result.count)
                val queued = queue.snapshot(sessionId).items.single()
                assertEquals(PanelMessageOrigin(projectId, round), queued.origin)
                assertTrue(queued.text.contains(note))
                assertEquals(round, repository.get(sessionId)?.production?.queuedReviewRound)
            }

            enqueueReview(1, firstNote)
            val sending = requireNotNull(queue.claimNext(sessionId))
            val userMessageId = "review-user"
            queue.bindSending(sessionId, sending.id, userMessageId)
            graph.messageManager.addMessage(sessionId, Message(userMessageId, MessageRole.USER, sending.text))
            queue.acceptForUser(sessionId, userMessageId)
            val sent = withTimeout(5_000) {
                queue.observe(sessionId).first {
                    it.items.isEmpty() && it.sending == null && it.deliveredPanelMessages.isEmpty()
                }
                requireNotNull(repository.get(sessionId))
            }
            assertNull(sent.production.queuedReviewRound)
            assertEquals(2, sent.production.nextReviewRound)
            assertEquals(firstNote, sent.production.reviewRounds.single().entries.single().note)
            assertEquals(sending.text, graph.database.messageDao().getById(userMessageId)?.content)

            val secondNote = "收紧片尾节奏"
            repository.apply(sessionId, sent.revision, ProductionUserAction.Review(
                ReviewTarget.project(), ReviewKind.SUGGEST, secondNote,
            ))
            enqueueReview(2, secondNote)
            queue.remove(sessionId, queue.snapshot(sessionId).items.single().id)
            val withdrawn = withTimeout(5_000) {
                requireNotNull(repository.observe(sessionId).first { it != null && it.production.queuedReviewRound == null })
            }.production
            assertEquals(2, withdrawn.nextReviewRound)
            assertEquals(firstNote, withdrawn.reviewRounds.single().entries.single().note)
            assertEquals(secondNote, withdrawn.unsentReviews().single().note)
            assertTrue(queue.snapshot(sessionId).items.isEmpty())
        }
    }

    @Test
    fun `重启将中断工具登记为失败并只写一条配对结果`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory).also { it.ensureCreated() }
        val sessionId = "tool-session"
        val assistantId = "assistant"
        val call = ToolCall(id = "call", name = "calculator", arguments = """{"expression":"2+2"}""")
        DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            val database = handle.database
            database.sessionDao().insert(SessionEntity(sessionId, "agent", createdAt = 1, updatedAt = 1))
            database.messageDao().insert(
                Message(assistantId, MessageRole.ASSISTANT, "", toolCalls = listOf(call), createdAt = 2).toEntity(sessionId),
            )
            val inserted = database.toolExecutionLedgerDao().insert(ToolExecutionLedgerEntity(
                sessionId = sessionId,
                assistantMessageId = assistantId,
                toolCallId = call.id,
                toolName = call.name,
                runtimeToolId = "builtin:calculator",
                argumentsDigest = "fixture-arguments",
                definitionDigest = "fixture-definition",
                requiresApproval = false,
                status = ToolLedgerStatus.RUNNING,
                createdAt = 2,
                updatedAt = 3,
            ))
            assertTrue(inserted > 0)
        }

        var previousResult: String? = null
        repeat(2) {
            DesktopAppGraph.createEphemeral(paths).use { graph ->
                val database = graph.database
                val entry = requireNotNull(database.toolExecutionLedgerDao().get(sessionId, assistantId, call.id))
                assertEquals(ToolLedgerStatus.FAILED, entry.status)
                val resultId = requireNotNull(entry.resultMessageId)
                val result = database.messageDao().getBySession(sessionId).single { it.toolCallId == call.id }
                assertEquals(resultId, result.id)
                assertEquals("tool", result.role)
                assertEquals(assistantId, result.parentMessageId)
                assertTrue(result.content.contains("进程中断"))
                previousResult?.let { expected -> assertEquals(expected, resultId) }
                previousResult = resultId
            }
        }
    }

    @Test
    fun `冷启动清除没有台账的过期审批并将会话转入暂停`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory).also { it.ensureCreated() }
        val sessionId = "stale-approval"
        DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            val db = handle.database
            db.sessionDao().insert(SessionEntity(
                sessionId, "agent", loopStatus = "waiting_for_approval",
                approvalRequest = """{"assistantMessageId":"missing","toolName":"calculator"}""",
                createdAt = 1, updatedAt = 1,
            ))
            db.messageDao().insert(Message(
                "approval-assistant", MessageRole.ASSISTANT, "", pendingApprovalToolIds = listOf("missing"),
                createdAt = 2,
            ).toEntity(sessionId))
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val db = graph.database
            val session = requireNotNull(db.sessionDao().getById(sessionId))
            assertNull(session.approvalRequest)
            assertEquals("paused", session.loopStatus)
            assertNull(db.messageDao().getById("approval-assistant")?.pendingApprovalToolIds)
        }
    }

    @Test
    fun `重启结算已完成的 AskUser 续跑并保留唯一答复`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory).also { it.ensureCreated() }
        val sessionId = "answered-session"
        val assistantId = "question-assistant"
        val call = ToolCall(
            "question", "ask_user",
            """{"questions":[{"header":"方案","question":"选择哪项？","options":[{"label":"甲"},{"label":"乙"}]}]}""",
        )
        val resultId = DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            val db = handle.database
            db.sessionDao().insert(SessionEntity(sessionId, "agent", createdAt = 1, updatedAt = 1))
            db.messageDao().insert(Message("question-user", MessageRole.USER, "处理任务", createdAt = 1).toEntity(sessionId))
            db.messageDao().insert(Message(
                assistantId, MessageRole.ASSISTANT, "", parentMessageId = "question-user", createdAt = 2,
            ).toEntity(sessionId))
            val ledger = AskUserLedgerRepository(db)
            val pending = requireNotNull(ledger.createBatch(sessionId, assistantId, listOf(call), AskUserTool().toProtocolTool()).pending)
            val reply = requireNotNull(ledger.answer(pending, AskUserAnswer(skipped = true)))
            val continuation = requireNotNull(reply.continuation)
            db.messageDao().updateStatus(continuation.assistant.id, "success")
            requireNotNull(db.toolExecutionLedgerDao().get(sessionId, assistantId, call.id)?.resultMessageId)
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val db = graph.database
            assertEquals("completed", db.sessionDao().getById(sessionId)?.loopStatus)
            val entry = requireNotNull(db.toolExecutionLedgerDao().get(sessionId, assistantId, call.id))
            assertEquals(ToolLedgerStatus.SUCCEEDED, entry.status)
            assertEquals(resultId, entry.resultMessageId)
            assertEquals(resultId, db.messageDao().getBySession(sessionId).single { it.toolCallId == call.id }.id)
        }
    }

    @Test
    fun `重启恢复保密槽位与输出卡的失效状态`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory).also { it.ensureCreated() }
        val sessionId = "secret-session"
        val assistantId = "secret-assistant"
        val request = ToolCall(
            "request", "request_secret",
            """{"purpose":"会话样本","destination":{"type":"session_env","name":"FIXTURE_TOKEN"}}""",
        )
        val show = ToolCall("show", "show_secret", """{"name":"FIXTURE_TOKEN","purpose":"确认测试卡片"}""")
        DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            val db = handle.database
            db.sessionDao().insert(SessionEntity(sessionId, "agent", createdAt = 1, updatedAt = 1))
            db.messageDao().insert(Message(
                assistantId, MessageRole.ASSISTANT, "", toolCalls = listOf(request, show), createdAt = 2,
            ).toEntity(sessionId))
            db.messageDao().insert(Message(
                "saved", MessageRole.TOOL, """{"type":"saved","destination":"session_env"}""",
                toolCallId = request.id, parentMessageId = assistantId, name = request.name, createdAt = 3,
            ).toEntity(sessionId))
            db.messageDao().insert(Message(
                "shown", MessageRole.TOOL, """{"status":"shown","name":"FIXTURE_TOKEN"}""",
                toolCallId = show.id, parentMessageId = assistantId, name = show.name, createdAt = 4,
            ).toEntity(sessionId))
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val vault = graph.wave2S2.vault
            val slot = vault.observeSlots(sessionId).first().single()
            assertEquals("FIXTURE_TOKEN", slot.name)
            assertEquals(SecretSlotState.CLEARED, slot.state)
            assertNull(vault.revealBytes(sessionId, slot.name))
            val card = vault.observeCards(sessionId).first().single()
            assertEquals(show.id, card.toolCallId)
            assertEquals(assistantId, card.assistantMessageId)
            assertEquals(slot, card.slot)
        }
    }
}
