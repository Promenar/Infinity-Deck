package com.promenar.infinity.audit

import com.promenar.infinity.data.local.db.entity.ContextSummaryEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.sync.realtime.DomainFixture
import com.promenar.infinity.data.sync.realtime.domain.syncJson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * AUD-03、AUD-04。jvmSharedMain 下的 data/sync/realtime/domain/SessionDomainApplier.kt
 * 接收远端正文变更和消息墓碑时，应使受影响的本机摘要失效，并停止检索编辑前的对话记忆。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RealtimeMessageConsistencyAuditTest {
    @Test
    fun remoteDeletionOfArchivedMiddleMessageInvalidatesSummary() = runBlocking {
        DomainFixture().use { fixture ->
            fixture.seedCompactedHistory()

            fixture.receive(fixture.deleted(fixture.message(SESSION, MIDDLE), version = 30))

            assertNull(fixture.database.messageDao().getById(MIDDLE))
            fixture.assertHistoryRestored(listOf(START, END))
        }
    }

    @Test
    fun remoteEditOfArchivedMiddleMessageInvalidatesSummary() = runBlocking {
        DomainFixture().use { fixture ->
            fixture.seedCompactedHistory()

            fixture.receive(fixture.editedMessage(MIDDLE))

            assertEquals(NEW_CONTENT, fixture.database.messageDao().getById(MIDDLE)?.content)
            fixture.assertHistoryRestored(listOf(START, MIDDLE, END))
        }
    }

    @Test
    fun remoteEditOfUserMessageMakesOldTurnVectorUnsearchable() = runBlocking {
        DomainFixture().use { fixture ->
            fixture.ready()
            fixture.receive(fixture.meta(SESSION))
            fixture.receive(fixture.message(SESSION, START, clock = 2))
            fixture.receive(fixture.message(SESSION, END, clock = 3))
            val messages = fixture.database.messageDao()
            messages.update(checkNotNull(messages.getById(END)).copy(role = "assistant", status = "success"))
            val vectors = fixture.database.vectorDao()
            vectors.insert(VectorEntity(
                id = "old-turn", sessionId = SESSION, content = "编辑前的问答证据",
                embedding = byteArrayOf(0, 0, -128, 63), metadata = """{"type":"memory"}""",
                startMessageId = START, endMessageId = END, createdAt = 3,
            ))
            assertEquals(listOf("old-turn"), vectors.getConversationBySession("memory", SESSION).map { it.id })

            fixture.receive(fixture.editedMessage(START))

            assertEquals(NEW_CONTENT, messages.getById(START)?.content)
            assertEquals("assistant", messages.getById(END)?.role)
            assertFalse(vectors.getConversationBySession("memory", SESSION).any { it.id == "old-turn" })
        }
    }

    private suspend fun DomainFixture.seedCompactedHistory() {
        ready()
        receive(meta(SESSION))
        listOf(START, MIDDLE, END).forEachIndexed { index, id ->
            receive(message(SESSION, id, clock = index + 2L))
        }
        database.sessionDao().archiveContextMessages(SESSION, listOf(START, MIDDLE, END))
        database.contextSummaryDao().insert(ContextSummaryEntity(
            id = "local-summary", sessionId = SESSION, startMessageId = START, endMessageId = END,
            summaryContent = "包含中间消息的本机摘要", createdAt = 20,
        ))
        assertEquals(3, database.messageDao().countArchivedBySession(SESSION))
        assertEquals("local-summary", database.sessionDao().getCurrentContextSummary(SESSION)?.id)
    }

    private suspend fun DomainFixture.editedMessage(messageId: String) =
        message(SESSION, messageId, clock = 30).copy(
            payload = syncJson.encodeToString(
                checkNotNull(database.messageDao().getById(messageId)).copy(
                    content = NEW_CONTENT, isArchived = 0,
                ),
            ).encodeToByteArray(),
        )

    private suspend fun DomainFixture.assertHistoryRestored(expectedIds: List<String>) {
        val session = checkNotNull(SessionRepository(database.sessionDao(), database.messageDao()).getById(SESSION))
        assertEquals(expectedIds, session.messages.map { it.id })
        assertNull(session.summary)
        assertTrue(session.messages.none { it.isArchived })
        assertTrue(database.contextSummaryDao().getBySessionId(SESSION).isEmpty())
    }

    private companion object {
        const val SESSION = "audit-session"
        const val START = "archived-start"
        const val MIDDLE = "archived-middle"
        const val END = "archived-end"
        const val NEW_CONTENT = "远端修正后的正文"
    }
}
