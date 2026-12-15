package com.promenar.infinity.audit

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.repository.MessageRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.sync.realtime.realtimeTestDatabase
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.manager.MessageManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * AUD-01、AUD-02。jvmSharedMain 下的 ui/chat/manager/MessageManager.kt 与
 * data/local/db/dao/MessageDao.kt。清空失败时应保留会话内容，成功时应清除持久化预览。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ClearHistoryConsistencyAuditTest {
    private lateinit var db: InfinityDatabase

    @Before
    fun setUp() {
        db = realtimeTestDatabase()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun rejectedDatabaseDeleteDoesNotClearInMemoryHistory() = runBlocking {
        val messages = MessageRepository(db.messageDao())
        val sessions = SessionRepository(db.sessionDao(), db.messageDao())
        db.sessionDao().insert(sessionRow())
        db.messageDao().insert(messageRow())
        val original = checkNotNull(sessions.getById(SESSION))
        val store = ChatStore().apply { upsertSession(original) }
        db.openHelper.writableDatabase.execSQL(
            """CREATE TRIGGER reject_clear_history BEFORE DELETE ON messages
               WHEN OLD.id = 'history-message'
               BEGIN SELECT RAISE(ABORT, 'audit delete rejected'); END""",
        )

        runCatching { MessageManager(store, messages, sessions, this).clearMessages(SESSION) }

        assertEquals(original.messages, messages.getBySession(SESSION))
        assertEquals(original.messages, store.getSession(SESSION)?.messages)
        assertEquals(PREVIEW, store.getSession(SESSION)?.lastMessage)
    }

    @Test
    fun successfulClearDoesNotRestoreDeletedPreviewWhenCatalogReloads() = runBlocking {
        val messages = MessageRepository(db.messageDao())
        val sessions = SessionRepository(db.sessionDao(), db.messageDao())
        db.sessionDao().insert(sessionRow())
        db.messageDao().insert(messageRow())
        val store = ChatStore().apply { upsertSession(checkNotNull(sessions.getById(SESSION))) }

        MessageManager(store, messages, sessions, this).clearMessages(SESSION)

        assertTrue(messages.getBySession(SESSION).isEmpty())
        assertNull(store.getSession(SESSION)?.lastMessage)
        assertNull(sessions.getAllSummaries().single().lastMessage)
    }

    private fun sessionRow() = SessionEntity(
        id = SESSION, agentId = "agent", createdAt = 1, updatedAt = 2, lastMessage = PREVIEW,
    )

    private fun messageRow() = MessageEntity(
        id = "history-message", sessionId = SESSION, role = "user", content = PREVIEW, createdAt = 2,
    )

    private companion object {
        const val SESSION = "clear-history"
        const val PREVIEW = "已请求清空的会话正文"
    }
}
