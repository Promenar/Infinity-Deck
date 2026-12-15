package com.promenar.infinity.ui.hub

import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.repository.AgentRepository
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.ui.chat.ChatStore
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class SessionListViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var store: ChatStore
    private lateinit var sessionRepo: ISessionRepository
    private lateinit var agentRepo: AgentRepository

    @BeforeEach
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        store = ChatStore()
        sessionRepo = mockk(relaxed = true)
        // 创建后回读持久化会话；未持久化时使用创建时的会话。
        coEvery { sessionRepo.getById(any()) } returns null
        agentRepo = mockk(relaxed = true)
    }

    @AfterEach
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadSessions loads sessions into store`() = runTest {
        every { agentRepo.observeById("a1") } returns flowOf(null)
        val sessions = listOf(
            Session(id = "s1", agentId = "a1", title = "Session 1"),
            Session(id = "s2", agentId = "a1", title = "Session 2")
        )
        coEvery { sessionRepo.getAll() } returns sessions

        val vm = SessionListViewModel(store, sessionRepo, agentRepo)
        vm.loadSessions()

        assertThat(store.get().sessions).hasSize(2)
    }

    @Test
    fun `冷启列表使用轻量仓库入口且不水合会话`() = runTest {
        val repository = mockk<SessionRepository>()
        val session = Session("s1", "a1", title = "会话摘要")
        coEvery { repository.getAllSummaries() } returns listOf(session)

        SessionListViewModel(store, repository, agentRepo).loadSessions()

        assertThat(store.get().sessions).containsExactly(session)
        assertThat(store.hydratedSessionIds()).isEmpty()
        coVerify(exactly = 1) { repository.getAllSummaries() }
        coVerify(exactly = 0) { repository.getAll() }
        coVerify(exactly = 0) { repository.getById(any()) }
    }

    @Test
    fun `createSession uses agent modelId from repository`() = runTest {
        val agent = Agent(
            id = "a1", name = "Agent", modelId = "provider::gpt-4",
            temperature = 0.5, topP = 0.8, maxTokens = 2048,
            executionMode = ExecutionMode.WORKSPACE,
            defaultWorkspaceId = "workspace-a",
            skills = listOf("read_file", "calculator"),
            mcpServerIds = listOf("server-a", "server-b"),
        )
        every { agentRepo.observeById("a1") } returns flowOf(agent)
        coEvery { sessionRepo.getAll() } returns emptyList()

        val global = com.promenar.infinity.data.rag.RagConfiguration(enableDocs = false)
        val vm = SessionListViewModel(store, sessionRepo, agentRepo, globalRagConfig = { global })
        var createdSessionId: String? = null
        vm.createSession("a1") { createdSessionId = it }

        assertThat(createdSessionId).isNotNull()
        assertThat(createdSessionId!!).startsWith("session_")
        val session = store.get().sessions.first()
        assertThat(session.modelId).isEqualTo("provider::gpt-4")
        assertThat(session.workspaceId).isEqualTo("workspace-a")
        assertThat(session.ragOptions).isNotNull()
        assertThat(session).isEqualTo(com.promenar.infinity.domain.usecase.newSessionDefaults(
            session.id, "a1", agent, null, global, session.createdAt))
        // 会话不复制助手参数，生成时按 会话 → 助手 → 模型默认 解析。
        assertThat(session.inferenceParams).isNull()
        assertThat(session.executionMode).isEqualTo("workspace")
        // 技能只有全局与工作区两层：智能体的旧技能名单不再带入新会话。
        assertThat(session.activeSkillIds).isEmpty()
        assertThat(session.activeMcpServerIds).containsExactly("server-a", "server-b").inOrder()
    }

    @Test
    fun `createSession with missing agent still creates session`() = runTest {
        every { agentRepo.observeById("missing") } returns flowOf(null)
        coEvery { sessionRepo.getAll() } returns emptyList()

        val vm = SessionListViewModel(store, sessionRepo, agentRepo)
        var createdSessionId: String? = null
        vm.createSession("missing") { createdSessionId = it }

        assertThat(createdSessionId).isNotNull()
        val session = store.get().sessions.first()
        assertThat(session.agentId).isEqualTo("missing")
        assertThat(session.modelId).isNull()
        assertThat(session.executionMode).isEqualTo("workspace")
        assertThat(session.activeSkillIds).isEmpty()
        assertThat(session.activeMcpServerIds).isEmpty()
    }

    @Test
    fun `createSession persistence failure does not navigate or create ghost session`() = runTest {
        every { agentRepo.observeById("a1") } returns flowOf(null)
        coEvery { sessionRepo.create(any()) } throws IllegalStateException("database unavailable")
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)
        var createdSessionId: String? = null

        vm.createSession("a1") { createdSessionId = it }

        assertThat(createdSessionId).isNull()
        assertThat(store.get().sessions).isEmpty()
        assertThat(vm.operationFailed.value).isTrue()
    }

    @Test
    fun `迟到的loadSessions快照不得覆盖并发创建的会话`() = runTest {
        every { agentRepo.observeById("a1") } returns flowOf(null)
        val loadStarted = CompletableDeferred<Unit>()
        val releaseLoad = CompletableDeferred<Unit>()
        coEvery { sessionRepo.getAll() } coAnswers {
            loadStarted.complete(Unit)
            releaseLoad.await()
            emptyList()
        }
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)
        var createdSessionId: String? = null

        vm.loadSessions()
        loadStarted.await()
        vm.createSession("a1") { createdSessionId = it }
        releaseLoad.complete(Unit)

        assertThat(createdSessionId).isNotNull()
        assertThat(store.get().sessions.map { it.id }).containsExactly(createdSessionId)
    }

    @Test
    fun `迟到的loadSessions快照不得复活并发删除的会话`() = runTest {
        val existing = Session(id = "s1", agentId = "a1", title = "Existing")
        store.update { it.copy(sessions = listOf(existing)) }
        every { agentRepo.observeById("a1") } returns flowOf(null)
        val loadStarted = CompletableDeferred<Unit>()
        val releaseLoad = CompletableDeferred<Unit>()
        coEvery { sessionRepo.getAll() } coAnswers {
            loadStarted.complete(Unit)
            releaseLoad.await()
            listOf(existing)
        }
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)

        vm.loadSessions()
        loadStarted.await()
        vm.deleteSession("s1")
        releaseLoad.complete(Unit)

        assertThat(store.get().sessions).isEmpty()
        coVerify(exactly = 1) { sessionRepo.delete("s1") }
    }

    @Test
    fun `loadSessions发现外部owner新建会话后必须重读数据库真相`() = runTest {
        every { agentRepo.observeById("a1") } returns flowOf(null)
        val external = Session(id = "external", agentId = "a1", title = "External")
        val loadStarted = CompletableDeferred<Unit>()
        val releaseFirstLoad = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        coEvery { sessionRepo.getAll() } coAnswers {
            if (calls.getAndIncrement() == 0) {
                loadStarted.complete(Unit)
                releaseFirstLoad.await()
                emptyList()
            } else {
                listOf(external)
            }
        }
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)

        vm.loadSessions()
        loadStarted.await()
        store.update { it.copy(sessions = listOf(external)) }
        releaseFirstLoad.complete(Unit)

        assertThat(calls.get()).isEqualTo(2)
        assertThat(store.get().sessions).containsExactly(external)
    }

    @Test
    fun `loadSessions发现外部owner删除会话后必须重读数据库真相`() = runTest {
        val existing = Session(id = "s1", agentId = "a1", title = "Existing")
        store.update { it.copy(sessions = listOf(existing)) }
        every { agentRepo.observeById("a1") } returns flowOf(null)
        val loadStarted = CompletableDeferred<Unit>()
        val releaseFirstLoad = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        coEvery { sessionRepo.getAll() } coAnswers {
            if (calls.getAndIncrement() == 0) {
                loadStarted.complete(Unit)
                releaseFirstLoad.await()
                listOf(existing)
            } else {
                emptyList()
            }
        }
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)

        vm.loadSessions()
        loadStarted.await()
        store.update { it.copy(sessions = emptyList()) }
        releaseFirstLoad.complete(Unit)

        assertThat(calls.get()).isEqualTo(2)
        assertThat(store.get().sessions).isEmpty()
    }

    @Test
    fun `迟到的同ID数据库快照不得覆盖Store中的较新会话内容`() = runTest {
        val stale = Session(
            id = "s1",
            agentId = "a1",
            title = "Before streaming",
            lastMessage = "old content",
        )
        store.update { it.copy(sessions = listOf(stale)) }
        every { agentRepo.observeById("a1") } returns flowOf(null)
        val loadStarted = CompletableDeferred<Unit>()
        val releaseLoad = CompletableDeferred<Unit>()
        coEvery { sessionRepo.getAll() } coAnswers {
            loadStarted.complete(Unit)
            releaseLoad.await()
            listOf(stale)
        }
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)

        vm.loadSessions()
        loadStarted.await()
        store.updateSession("s1") {
            it.copy(title = "Streaming now", lastMessage = "new content")
        }
        releaseLoad.complete(Unit)

        assertThat(store.get().sessions.single().title).isEqualTo("Streaming now")
        assertThat(store.get().sessions.single().lastMessage).isEqualTo("new content")
    }

    @Test
    fun `loadSessions持续成员冲突时最多重读一次且保留较新Store`() = runTest {
        every { agentRepo.observeById("a1") } returns flowOf(null)
        val calls = AtomicInteger()
        coEvery { sessionRepo.getAll() } coAnswers {
            val call = calls.incrementAndGet()
            if (call > 2) error("refresh must be bounded")
            val external = Session(id = "external-$call", agentId = "a1")
            store.update { it.copy(sessions = it.sessions + external) }
            emptyList()
        }
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)

        vm.loadSessions()

        assertThat(calls.get()).isEqualTo(2)
        assertThat(store.get().sessions.map { it.id })
            .containsExactly("external-1", "external-2")
            .inOrder()
    }

    @Test
    fun `会话目录收录全部助手，置顶在前其余按更新时间倒序`() = runTest {
        val sessions = listOf(
            Session(id = "old", agentId = "a1", updatedAt = 10),
            Session(id = "pinned", agentId = "a2", isPinned = true, updatedAt = 1),
            Session(id = "new", agentId = "a2", updatedAt = 30),
            Session(id = "mid", agentId = "a1", updatedAt = 20),
        )
        coEvery { sessionRepo.getAll() } returns sessions
        val vm = SessionListViewModel(store, sessionRepo, agentRepo)

        vm.loadSessions()

        assertThat(vm.sessions.value.map { it.id })
            .containsExactly("pinned", "new", "mid", "old")
            .inOrder()
    }
}
