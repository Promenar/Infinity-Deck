package com.promenar.infinity.audit

import com.promenar.infinity.data.branch.BranchPlanLedger
import com.promenar.infinity.data.branch.BranchSessionAddressHandler
import com.promenar.infinity.data.branch.BranchSessionService
import com.promenar.infinity.data.knowledge.withRetrievalExclusions
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.sync.realtime.realtimeTestDatabase
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.skills.SessionSubagentSkill
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionRetrievalReplacementAuditTest {
    @Test
    fun historyToolsExcludePendingReplacementBeforePaginationAndCounting() = runBlocking {
        val db = realtimeTestDatabase()
        try {
            val gate = SessionExecutionGate()
            val service = BranchSessionService(
                database = db,
                plans = BranchPlanLedger(db, gate),
                questions = AskUserLedgerRepository(db, gate),
                scope = this,
                coordinator = null,
                store = ChatStore(),
                messages = null,
                load = { null },
                ensurePrivateRoot = {},
                worktrees = null,
                mailbox = null,
                gate = gate,
                track = {},
                worktreeFailedText = { it },
            )
            val context = object : SkillExecutionContext {
                override val sessionId = "session"
                override val agentId = "agent"
                override val workspaceRootUuid = "root"
                override val workspacePath: String? = null
            }
            db.sessionDao().insert(SessionEntity(id = context.sessionId, agentId = context.agentId, createdAt = 1, updatedAt = 1))
            db.messageDao().insert(MessageEntity("keep", context.sessionId, "user", "保留证据", createdAt = 2))
            db.messageDao().insert(MessageEntity("old", context.sessionId, "assistant", "旧版证据", createdAt = 3))
            val page = buildJsonObject { put("limit", 1) }
            val exact = buildJsonObject { put("message_id", "old") }
            val query = buildJsonObject { put("query", "证据"); put("limit", 1) }
            val handlers = listOf(BranchSessionAddressHandler { service })
            val read = SessionSubagentSkill("session_read", handlers)
            val search = SessionSubagentSkill("session_search", handlers)

            withRetrievalExclusions(context.sessionId, setOf("old")) {
                val historyResult = read.execute(page, context)
                assertEquals("success", historyResult.status)
                val history = Json.parseToJsonElement(historyResult.content).jsonObject
                assertEquals("keep", history.getValue("messages").jsonArray.single().jsonObject.getValue("id").jsonPrimitive.content)
                assertEquals("false", history.getValue("has_more_after").jsonPrimitive.content)
                val exactResult = read.execute(exact, context)
                assertEquals("error", exactResult.status)
                assertFalse(exactResult.content.contains("旧版证据"))

                val searchResult = search.execute(query, context)
                assertEquals("success", searchResult.status)
                val matches = Json.parseToJsonElement(searchResult.content).jsonObject
                assertEquals(1, matches.getValue("total_matches").jsonPrimitive.int)
                assertEquals("keep", matches.getValue("messages").jsonArray.single().jsonObject.getValue("message_id").jsonPrimitive.content)
                assertFalse(searchResult.content.contains("旧版证据"))
            }

            val visibleAgain = read.execute(exact, context)
            assertEquals("success", visibleAgain.status)
            assertTrue(visibleAgain.content.contains("旧版证据"))
        } finally {
            db.close()
        }
    }
}
