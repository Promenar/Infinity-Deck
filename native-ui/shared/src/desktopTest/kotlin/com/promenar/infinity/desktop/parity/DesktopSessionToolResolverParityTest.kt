package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.agent.AgentRetrievalConfig
import com.promenar.infinity.data.agent.AgentRetrievalMode
import com.promenar.infinity.data.agent.AgentSubagentModelPolicy
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.toEntity
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.model.Agent
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopSessionToolResolverParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `主聊天工具检索随检索模式和来源开关变化而不依赖索引`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory)).use { graph ->
            val config = AgentRetrievalConfig(retrievalMode = AgentRetrievalMode.TOOL)
            val agent = Agent("search-agent", "检索助手", retrievalConfig = config)
            graph.agentRepository.create(agent)
            val session = Session("search-session", agent.id, ragOptions = RagOptions(enableMemory = true, enableDocs = false))
            graph.database.sessionDao().insert(session.toEntity())
            val runtime = graph.wave2S2
            val main = runtime.mainChatToolResolver
            val general = runtime.sessionToolResolver

            assertTrue(main.resolveAsync(session).any { it.function.name == "knowledge_search" })
            assertTrue(main.resolveForExecution(session).any { it.function.name == "knowledge_search" })
            assertFalse(general.resolveAsync(session).any { it.function.name == "knowledge_search" })
            val documentsOnly = session.copy(ragOptions = RagOptions(enableMemory = false, enableDocs = true))
            assertTrue(main.resolveAsync(documentsOnly).any { it.function.name == "knowledge_search" })
            val disabled = session.copy(ragOptions = RagOptions(enableMemory = false, enableDocs = false))
            assertFalse(main.resolveAsync(disabled).any { it.function.name == "knowledge_search" })

            graph.database.vectorDao().insert(VectorEntity(
                id = "search-memory",
                sessionId = session.id,
                content = "已索引的对话记忆",
                embedding = ByteArray(12),
                metadata = """{"type":"memory"}""",
                createdAt = 1,
            ))
            assertTrue(general.resolveAsync(session).any { it.function.name == "knowledge_search" })

            graph.agentRepository.update(agent.copy(retrievalConfig = config.copy(retrievalMode = AgentRetrievalMode.AUTO)))
            assertFalse(main.resolveAsync(session).any { it.function.name == "knowledge_search" })
            assertFalse(main.resolveAsync(documentsOnly).any { it.function.name == "knowledge_search" })
            assertFalse(general.resolveAsync(session).any { it.function.name == "knowledge_search" })
        }
    }

    @Test
    fun `会话解析器按主动记忆开关广告读取保存和删除工具`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory)).use { graph ->
            val settings = graph.preferences.open("infinity_settings")
            val agent = Agent("memory-agent", "记忆助手")
            graph.agentRepository.create(agent)
            val session = Session("memory-session", agent.id)
            graph.database.sessionDao().insert(session.toEntity())
            val runtime = graph.wave2S2
            val resolvers = listOf(runtime.mainChatToolResolver, runtime.sessionToolResolver)
            val memoryTools = setOf("memory_read", "memory_save", "memory_forget")
            LongTermMemoryPreferences.setEnabled(settings, true)
            for (resolver in resolvers) {
                assertEquals(memoryTools, resolver.resolveAsync(session).map { it.runtimeToolId }.toSet().intersect(memoryTools))
            }

            LongTermMemoryPreferences.setEnabled(settings, false)
            for (resolver in resolvers) {
                assertTrue(resolver.resolveAsync(session).none { it.runtimeToolId in memoryTools })
            }
        }
    }

    @Test
    fun `子代理工具定义随智能体模型策略更新并显示模型名称`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory)).use { graph ->
            val model = ModelInfo(name = "测试子代理模型", id = "fixture-subagent-model", description = "", enabled = true)
            graph.providerManager.addModel(model)
            val policy = AgentSubagentModelPolicy(allowPerTaskModel = true, selectableModelIds = listOf(model.id))
            val agent = Agent("subagent-owner", "子代理助手", retrievalConfig = AgentRetrievalConfig(subagentModels = policy))
            graph.agentRepository.create(agent)
            val session = Session("subagent-session", agent.id)
            graph.database.sessionDao().insert(session.toEntity())
            val runtime = graph.wave2S2
            val resolvers = listOf(runtime.mainChatToolResolver, runtime.sessionToolResolver)

            for (resolver in resolvers) {
                val tool = resolver.resolveAsync(session).single { it.function.name == "agent_task" }
                assertTrue(modelDescription(tool.function.parameters).contains("${model.id} (${model.name})"))
                assertEquals(tool, resolver.resolveForExecution(session).single { it.function.name == "agent_task" })
            }

            graph.agentRepository.update(agent.copy(retrievalConfig = AgentRetrievalConfig()))
            for (resolver in resolvers) {
                val tool = resolver.resolveAsync(session).single { it.function.name == "agent_task" }
                assertTrue(modelDescription(tool.function.parameters).contains("Do not pass model"))
                assertFalse(modelDescription(tool.function.parameters).contains(model.id))
            }
        }
    }

    private fun modelDescription(parameters: String): String = Json.parseToJsonElement(parameters).jsonObject
        .getValue("properties").jsonObject.getValue("tasks").jsonObject.getValue("items").jsonObject
        .getValue("properties").jsonObject.getValue("model").jsonObject.getValue("description").jsonPrimitive.content
}
