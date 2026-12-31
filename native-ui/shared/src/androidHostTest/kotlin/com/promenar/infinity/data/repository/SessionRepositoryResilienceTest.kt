package com.promenar.infinity.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import io.mockk.Called
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.PrintStream

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class SessionRepositoryResilienceTest {
    private lateinit var database: InfinityDatabase
    private lateinit var repository: SessionRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = SessionRepository(database.sessionDao(), database.messageDao())
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `首屏只读取最近窗口且同时间消息保持插入顺序`() = runBlocking {
        database.sessionDao().insert(session("window", 1))
        for (index in 0..4) {
            database.messageDao().insert(message("window").copy(id = "m$index", createdAt = 5L, isArchived = 1))
        }
        val windowRepository = SessionRepository(database.sessionDao(), database.messageDao(), database = database)
        val (window, count) = checkNotNull(windowRepository.getByIdWindowed("window", 2))
        assertThat(count).isEqualTo(5)
        assertThat(window.messages.map { it.id }).containsExactly("m3", "m4").inOrder()
        assertThat(window.messages.all { !it.isArchived }).isTrue()
        assertThat(windowRepository.getByIdWindowed("window", 0)?.first?.messages).isEmpty()
        assertThat(windowRepository.getByIdWindowed("absent", 2)).isNull()
        assertThat(repository.getById("window")?.messages).hasSize(5)
    }

    @Test
    fun `读取会话映射入口切换到后台调度器`() = runBlocking {
        val caller = Thread.currentThread()
        val sessions = mockk<com.promenar.infinity.data.local.db.dao.SessionDao>()
        coEvery { sessions.getContextSnapshot("background") } coAnswers {
            assertThat(Thread.currentThread()).isNotSameInstanceAs(caller)
            com.promenar.infinity.data.local.db.dao.SessionContextSnapshot(
                session("background", 1), listOf(message("background")), null,
            )
        }
        coEvery { sessions.getAll() } coAnswers {
            assertThat(Thread.currentThread()).isNotSameInstanceAs(caller)
            listOf(session("background", 1))
        }
        val repository = SessionRepository(sessions, database.messageDao())
        assertThat(repository.getById("background")?.messages).hasSize(1)
        assertThat(repository.getAllSummaries()).hasSize(1)
    }

    @Test
    fun `会话摘要只读取会话行`() = runBlocking {
        val sessions = mockk<com.promenar.infinity.data.local.db.dao.SessionDao>()
        val messages = mockk<com.promenar.infinity.data.local.db.dao.MessageDao>()
        coEvery { sessions.getAll() } returns listOf(session("summary", 1))
        val repository: ISessionRepository = SessionRepository(sessions, messages)

        val summary = repository.getAllSummaries().single()

        assertThat(summary.id).isEqualTo("summary")
        assertThat(summary.messages).isEmpty()
        assertThat(summary.summary).isNull()
        coVerify(exactly = 1) { sessions.getAll() }
        coVerify(exactly = 0) { sessions.getContextSnapshot(any()) }
        verify { messages wasNot Called }
    }

    @Test
    fun `损坏的会话JSON不影响其它会话和消息加载也不删除原行`() = runBlocking {
        seedSessions()
        database.sessionDao().update(session("broken", 2).copy(options = "{broken-json"))

        assertHealthySessions()

        assertThat(database.sessionDao().getById("broken")?.options).isEqualTo("{broken-json")
    }

    @Test
    fun `损坏的消息JSON仅跳过所属会话`() = runBlocking {
        seedSessions()
        database.messageDao().insert(message("broken").copy(toolCalls = "[broken-json"))

        assertHealthySessions()

        assertThat(database.messageDao().getById("message-broken")?.toolCalls).isEqualTo("[broken-json")
    }

    @Test
    fun `损坏行日志只含会话标识和异常类别不含正文或JSON`() = runBlocking {
        seedSessions()
        database.messageDao().insert(message("broken").copy(toolCalls = "[broken-json"))
        val output = ByteArrayOutputStream()
        val previous = System.err
        try {
            System.setErr(PrintStream(output))
            assertHealthySessions()
        } finally {
            System.setErr(previous)
        }

        val log = output.toString(Charsets.UTF_8.name())
        assertThat(log).contains("sessionId=broken")
        assertThat(log).contains("JsonDecodingException")
        assertThat(log).doesNotContain("正文-broken")
        assertThat(log).doesNotContain("[broken-json")
    }

    @Test
    fun `协程取消不作为损坏行跳过`() = runBlocking {
        val sessions = mockk<com.promenar.infinity.data.local.db.dao.SessionDao>()
        val cancelled = CancellationException("取消测试")
        coEvery { sessions.getAll() } returns listOf(session("cancelled", 1))
        coEvery { sessions.getContextSnapshot("cancelled") } throws cancelled
        val result = runCatching { SessionRepository(sessions, database.messageDao()).getAll() }

        assertThat(result.exceptionOrNull()).isSameInstanceAs(cancelled)
    }

    private suspend fun seedSessions() {
        listOf(session("before", 3), session("broken", 2), session("after", 1)).forEach {
            database.sessionDao().insert(it)
            database.messageDao().insert(message(it.id))
        }
    }

    private suspend fun assertHealthySessions() {
        val loaded = repository.getAll()
        assertThat(loaded.map { it.id }).containsExactly("before", "after").inOrder()
        assertThat(loaded.map { it.messages.single().content }).containsExactly("正文-before", "正文-after").inOrder()
    }

    private fun session(id: String, time: Long) = SessionEntity(id = id, agentId = "agent", createdAt = time, updatedAt = time)
    private fun message(sessionId: String) = MessageEntity(
        id = "message-$sessionId", sessionId = sessionId, role = "user", content = "正文-$sessionId", createdAt = 1,
    )
}
