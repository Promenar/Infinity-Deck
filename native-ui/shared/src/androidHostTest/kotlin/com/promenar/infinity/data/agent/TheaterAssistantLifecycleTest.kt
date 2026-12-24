package com.promenar.infinity.data.agent

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.agent.PresetAgents.THEATER_ASSISTANT_ID
import com.promenar.infinity.data.agent.PresetAgents.THEATER_ASSET_WORKSHOP_SESSION_ID
import com.promenar.infinity.data.agentconfig.AgentConfigCatalog
import com.promenar.infinity.data.agentconfig.AgentConfigService
import com.promenar.infinity.data.agentconfig.AgentsReadTool
import com.promenar.infinity.data.agentconfig.AgentsWriteTool
import com.promenar.infinity.data.local.db.dao.AgentDao
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.mapper.AgentMapper
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.repository.AgentRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.domain.usecase.CreateAgentUseCase
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.hub.AgentEditViewModel
import com.promenar.infinity.ui.hub.AgentHubViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TheaterAssistantLifecycleTest {
    @Test
    fun `剧场助手按需创建且重复调用不重写记录`() = runTest {
        val (dao, stored) = assistantDao()
        val created = ensureTheaterAssistantAgent(dao, now = 1L)

        assertThat(created).isEqualTo(stored.value)
        assertThat(created.id).isEqualTo(THEATER_ASSISTANT_ID)
        assertThat(created.name).isEqualTo("Theater Assistant")
        assertThat(created.description).isEqualTo("Theater studio and asset collaborator")
        assertThat(created.systemPrompt).isNotEmpty()
        assertThat(created.icon).isEqualTo("sym:theaters")
        assertThat(created.color).isEqualTo("#5B8DEF")
        assertThat(created.toolsEnabledByDefault).isTrue()
        assertThat(created.executionMode).isEqualTo("semi")
        assertThat(created.createdAt).isEqualTo(1L)
        assertThat(ensureTheaterAssistantAgent(dao, now = 2L)).isEqualTo(created)
        assertThat(PresetAgents.isPreset(created.id)).isTrue()
        assertThat(PresetAgents.defaults.map { it.id }).doesNotContain(created.id)
        assertThat(PresetAgents.nameResource(created.id)).isNotNull()
        assertThat(PresetAgents.descriptionResource(created.id)).isNotNull()
        val formerlyRenamed = AgentMapper.toDomain(created.copy(nameCustomized = true))
        assertThat(PresetAgentDisplay.nameResource(formerlyRenamed)).isEqualTo(PresetAgents.nameResource(created.id))
        coVerify(exactly = 1) { dao.insert(any()) }
        coVerify(exactly = 0) { dao.update(any()) }
    }

    @Test
    fun `并发激活只插入一次`() = runTest {
        val (dao, stored) = assistantDao()
        val inserting = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        coEvery { dao.insert(any()) } coAnswers {
            inserting.complete(Unit)
            release.await()
            stored.value = firstArg()
        }

        val first = async { ensureTheaterAssistantAgent(dao, now = 1L) }
        inserting.await()
        val second = async { ensureTheaterAssistantAgent(dao, now = 2L) }
        runCurrent()
        release.complete(Unit)

        assertThat(second.await()).isEqualTo(first.await())
        assertThat(stored.value?.createdAt).isEqualTo(1L)
        coVerify(exactly = 1) { dao.insert(any()) }
    }

    @Test
    fun `激活只修正关闭的工具标记并保留清空或自定义的提示词及参数`() = runTest {
        val (dao, stored) = assistantDao()
        val initial = ensureTheaterAssistantAgent(dao, now = 1L)
        for (prompt in listOf("", "我的画室协作规则")) {
            val customized = initial.copy(
                systemPrompt = prompt,
                model = "custom-model",
                reasoningEffort = "high",
                defaultWorkspaceId = "workspace",
                mcpServerIds = """["mcp-a"]""",
                skillIds = """["skill-a"]""",
                temperature = 0.4,
                top_p = 0.8,
                max_tokens = 2048,
                topK = 22,
                frequencyPenalty = 0.2,
                presencePenalty = 0.1,
                repetitionPenalty = 1.2,
                toolsEnabledByDefault = false,
            )
            stored.value = customized
            val expected = customized.copy(toolsEnabledByDefault = true)
            assertThat(ensureTheaterAssistantAgent(dao, now = 2L)).isEqualTo(expected)
            assertThat(ensureTheaterAssistantAgent(dao, now = 3L)).isEqualTo(expected)
            assertThat(stored.value).isEqualTo(expected)
        }
        coVerify(exactly = 2) { dao.update(any()) }
    }

    @Test
    fun `仅助手名下的普通会话驱动目录反复显隐`() {
        val assistant = assistantRow()
        val other = AgentEntity("other", "普通助手", createdAt = 1L)
        val agents = listOf(other, assistant)
        val workshop = sessionRow(THEATER_ASSET_WORKSHOP_SESSION_ID)
        val excluded = listOf(
            sessionRow("room").copy(sessionMode = "theater"),
            sessionRow("system").copy(agentId = "__system__"),
            sessionRow("sa_orphan"),
            sessionRow("branch").copy(parentSessionId = "parent"),
            sessionRow("other-chat").copy(agentId = other.id),
        )

        for (count in listOf(0, 1, 0, 1)) {
            val sessions = if (count == 0) excluded else excluded + workshop
            assertThat(shouldShowAgentInDirectory(other.id, 0)).isTrue()
            assertThat(shouldShowAgentInDirectory(assistant.id, count)).isEqualTo(count > 0)
            val expected = if (count == 0) listOf(other) else agents
            assertThat(filterVisibleAgentsForDirectory(agents, sessions)).containsExactlyElementsIn(expected).inOrder()
        }
    }

    @Test
    fun `目录观察会话显隐并拦截删除`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val (dao, stored) = assistantDao(assistantRow())
        val repo = AgentRepository(dao)
        val sessions = MutableStateFlow<List<SessionEntity>>(emptyList())
        val vm = AgentHubViewModel(repo, CreateAgentUseCase(repo), emptyList(), directorySessions = sessions)
        try {
            vm.agents.test {
                assertThat(awaitItem()).isEmpty()
                val active = listOf(sessionRow(THEATER_ASSET_WORKSHOP_SESSION_ID))
                sessions.value = active
                assertThat(awaitItem().single().id).isEqualTo(THEATER_ASSISTANT_ID)
                sessions.value = emptyList()
                assertThat(awaitItem()).isEmpty()
                sessions.value = active
                assertThat(awaitItem().single().id).isEqualTo(THEATER_ASSISTANT_ID)
                vm.deleteAgent(THEATER_ASSISTANT_ID)
                expectNoEvents()
            }
            assertThat(stored.value?.id).isEqualTo(THEATER_ASSISTANT_ID)
            coVerify(exactly = 0) { dao.deleteWithRuleRevisions(any()) }
        } finally {
            vm.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `先从剧场激活后进入目录仍初始化常规预设`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val repo = mockk<AgentRepository>()
        val savedAssistant = AgentMapper.toDomain(assistantRow())
        every { repo.observeAll() } returns flowOf(listOf(savedAssistant))
        coEvery { repo.create(any()) } returns Unit
        val vm = AgentHubViewModel(repo, CreateAgentUseCase(repo), PresetAgents.defaults)
        try {
            val visible = vm.agents.first { it.isNotEmpty() }
            assertThat(visible.map { it.id }).containsExactlyElementsIn(PresetAgents.IDS)
            PresetAgents.defaults.forEach { agent -> coVerify(exactly = 1) { repo.create(agent) } }
        } finally {
            vm.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `编辑页始终开启工具且拒绝改名删除并允许清空提示词`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val (dao, stored) = assistantDao(assistantRow().copy(
            name = "历史异常名称", nameCustomized = true, toolsEnabledByDefault = false, systemPrompt = "初始提示",
        ))
        val vm = AgentEditViewModel(AgentRepository(dao))
        try {
            vm.loadAgent(THEATER_ASSISTANT_ID, localizedPresetName = "剧场助手")
            assertThat(vm.toolsEnabledByDefault.value).isTrue()
            vm.setToolsEnabledByDefault(false)
            vm.setName("重新命名")
            vm.deleteAgent(THEATER_ASSISTANT_ID) { error("剧场助手不应被删除") }
            runCurrent()

            assertThat(vm.name.value).isEqualTo("剧场助手")
            assertThat(vm.toolsEnabledByDefault.value).isTrue()
            coVerify(exactly = 0) { dao.update(any()) }
            coVerify(exactly = 0) { dao.deleteWithRuleRevisions(any()) }
            assertThat(vm.saveSystemPrompt("").isSuccess).isTrue()
            assertThat(stored.value?.systemPrompt).isEmpty()
        } finally {
            vm.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `配置工具预检和执行拒绝保护字段及删除并保留提示词编辑`() = runTest {
        val (dao, stored) = assistantDao(assistantRow().copy(systemPrompt = "初始提示"))
        val source = Session("chat", THEATER_ASSISTANT_ID)
        val sessions = mockk<SessionRepository>()
        coEvery { sessions.getConfigurationById(source.id) } returns source
        val service = AgentConfigService(AgentRepository(dao), sessions, { AgentConfigCatalog() }, { null })
        val tool = AgentsWriteTool { service }
        val readArgs = Json.parseToJsonElement("""{"target":"agent"}""").jsonObject
        val read = AgentsReadTool { service }.execute(readArgs, context(source, "unused"))
        assertThat(read.status).isEqualTo("success")
        val editable = Json.parseToJsonElement(read.content).jsonObject.getValue("userEditableOnly").jsonObject
        assertThat(editable.keys).doesNotContain("delete")
        val rejected = mapOf(
            """{"op":"update_agent","fields":{"toolsEnabledByDefault":false},"reason":"配置"}""" to "保持开启",
            """{"op":"update_agent","fields":{"name":"改名"},"reason":"配置"}""" to "名称固定",
            """{"op":"delete_agent","id":"theater_assistant","fields":{},"reason":"删除"}""" to "不能删除",
        )
        for ((raw, message) in rejected) {
            val preflight = service.preflight(source, raw)
            assertThat(preflight.target).isNull()
            assertThat(preflight.error).contains(message)
            val result = tool.execute(Json.parseToJsonElement(raw).jsonObject, context(source, "stale-approval"))
            assertThat(result.status).isEqualTo("error")
            assertThat(result.content).contains(message)
        }
        coVerify(exactly = 0) { dao.update(any()) }
        coVerify(exactly = 0) { dao.deleteWithRuleRevisions(any()) }

        val clear = """{"op":"update_agent","fields":{"systemPrompt":""},"reason":"清空提示词"}"""
        val target = requireNotNull(service.preflight(source, clear).target)
        val result = tool.execute(Json.parseToJsonElement(clear).jsonObject, context(source, target))
        assertThat(result.status).isEqualTo("success")
        assertThat(stored.value?.systemPrompt).isEmpty()
        assertThat(stored.value?.toolsEnabledByDefault).isTrue()
    }

    private fun assistantDao(initial: AgentEntity? = null): Pair<AgentDao, MutableStateFlow<AgentEntity?>> {
        val stored = MutableStateFlow(initial)
        val dao = mockk<AgentDao>()
        coEvery { dao.getById(THEATER_ASSISTANT_ID) } answers { stored.value }
        coEvery { dao.insert(any()) } answers { stored.value = firstArg() }
        coEvery { dao.update(any()) } answers { stored.value = firstArg() }
        every { dao.observeAll() } returns stored.map { listOfNotNull(it) }
        return dao to stored
    }

    private fun assistantRow() = AgentEntity(THEATER_ASSISTANT_ID, "Theater Assistant", createdAt = 1L)

    private fun sessionRow(id: String) = SessionEntity(id, THEATER_ASSISTANT_ID, createdAt = 1L, updatedAt = 1L)

    private fun context(source: Session, target: String) = object : SkillExecutionContext {
        override val sessionId = source.id
        override val agentId = source.agentId
        override val workspacePath: String? = null
        override val workspaceRootUuid = "root"
        override val approvedExecutionTarget = target
        override val isApprovalBoundExecution = true
    }
}
