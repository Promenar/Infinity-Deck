package com.promenar.infinity.desktop

import com.promenar.infinity.data.agent.AgentRagConfig
import com.promenar.infinity.data.agent.AgentRetrievalConfig
import com.promenar.infinity.data.agent.PresetAgentDisplay
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.mapper.AgentMapper
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.params.SamplingValues
import com.promenar.infinity.data.repository.DesktopWorkspaceContentFileOps
import com.promenar.infinity.data.session.BranchSessionResult
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateOperation
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.security.MessageDigest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWave2S0S1Test {
    @TempDir
    lateinit var directory: File

    @Test
    fun `真实智能体仓储往返全列并保留预设资源与用户定制`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(directory)
        val entity = AgentEntity(
            id = "desktop-agent",
            name = "桌面助手",
            description = "审阅资料",
            nameCustomized = true,
            descriptionCustomized = true,
            systemPrompt = "使用中文作答",
            model = "provider::model",
            icon = "sym:terminal",
            color = "#3B82F6",
            avatarPath = "avatars/desktop.webp",
            isPinned = 1,
            createdAt = 7,
            temperature = 0.4,
            top_p = 0.8,
            max_tokens = 2048,
            topK = 40,
            frequencyPenalty = 0.2,
            presencePenalty = 0.3,
            repetitionPenalty = 1.1,
            reasoningEffort = "high",
            ragConfig = AgentRagConfig(),
            retrievalConfig = AgentRetrievalConfig(),
            useInheritedConfig = false,
            executionMode = "full_access",
            skillIds = """["reader","writer"]""",
            mcpServerIds = """["catalog"]""",
            defaultWorkspaceId = "desktop-workspace",
            userRules = "保留原文",
            toolsEnabledByDefault = false,
        )
        val updated = entity.copy(name = "重命名的助手", topK = 25, isPinned = 0)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val repository = graph.agentRepository
            repository.create(AgentMapper.toDomain(entity))
            assertEquals(entity, graph.database.agentDao().getById(entity.id))
            assertEquals(AgentMapper.toDomain(entity), repository.getById(entity.id))
            repository.update(AgentMapper.toDomain(updated))
            graph.presetAgents.forEach { repository.create(it) }
            assertEquals(PresetAgents.IDS + entity.id, repository.observeAll().first().map { it.id }.toSet())
            val coder = requireNotNull(repository.getById("coder"))
            assertEquals(PresetAgents.fallbackName("coder"), coder.name)
            assertTrue(coder.systemPrompt.isNotBlank())
            assertNotNull(PresetAgentDisplay.nameResource(coder))
            assertNotNull(PresetAgentDisplay.descriptionResource(coder))
            repository.update(coder.copy(name = "自定义名称", nameCustomized = true))
        }
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            assertEquals(updated, graph.database.agentDao().getById(entity.id))
            val coder = requireNotNull(graph.agentRepository.getById("coder"))
            assertEquals("自定义名称", coder.name)
            assertNull(PresetAgentDisplay.nameResource(coder))
            assertNotNull(PresetAgentDisplay.descriptionResource(coder))
            graph.agentRepository.delete(entity.id)
            assertNull(graph.agentRepository.getById(entity.id))
        }
    }

    @Test
    fun `真实会话消息仓储分叉历史并切换到复制后的会话与状态板`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(directory)
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val agent = graph.presetAgents.first()
            graph.agentRepository.create(agent)
            val session = Session("source", agent.id, title = "原会话", createdAt = 1, updatedAt = 1)
            graph.sessionRepository.create(session)
            val user = Message("u1", MessageRole.USER, "你好", createdAt = 2)
            val answer = Message("a1", MessageRole.ASSISTANT, "初始状态", parentMessageId = user.id, status = "success", createdAt = 3)
            graph.messageRepository.insert(user, session.id)
            graph.messageRepository.insert(answer, session.id)
            val score = StateField("score", "得分", "number", JsonPrimitive(2))
            graph.stateBoardRepository.define(session.id, answer.id, "状态", listOf(score))
            val laterUser = Message("u2", MessageRole.USER, "继续", createdAt = 4)
            val laterAnswer = Message("a2", MessageRole.ASSISTANT, "已更新", parentMessageId = laterUser.id, status = "success", createdAt = 5)
            graph.messageRepository.insert(laterUser, session.id)
            graph.messageRepository.insert(laterAnswer, session.id)
            graph.stateBoardRepository.update(session.id, laterAnswer.id, listOf(StateOperation("score", "set", JsonPrimitive(9))))
            assertEquals(JsonPrimitive(9), graph.stateBoardRepository.get(session.id)?.board?.fields?.single()?.value)

            val service = graph.branchSessionService
            assertEquals(session.id, service.switchTo(session.id)?.id)
            val fork = service.forkHistory(session.id, answer.id) as BranchSessionResult.Success
            assertEquals(session.id, graph.chatService.activeSessionId.value)
            assertEquals(fork.sessionId, service.switchTo(fork.sessionId)?.id)
            assertEquals(fork.sessionId, graph.chatService.activeSessionId.value)
            assertNull(service.switchTo("missing"))
            assertEquals(fork.sessionId, graph.chatService.activeSessionId.value)

            val copy = graph.messageRepository.getBySession(fork.sessionId)
            assertEquals(listOf(user.content, answer.content), copy.map { it.content })
            assertNotEquals(user.id, copy[0].id)
            assertEquals(copy[0].id, copy[1].parentMessageId)
            assertEquals(JsonPrimitive(2), graph.stateBoardRepository.get(fork.sessionId)?.board?.fields?.single()?.value)
            assertEquals(4, graph.messageRepository.getBySession(session.id).size)
            graph.sessionRepository.updateTitle(fork.sessionId, "分支")
            assertEquals("分支", graph.sessionRepository.getById(fork.sessionId)?.title)
            val deleted = graph.messageRepository.deleteInSession(fork.sessionId, copy[1].id)
            assertTrue(deleted)
            assertNull(graph.messageRepository.getById(copy[1].id))
            assertNull(graph.stateBoardRepository.get(fork.sessionId))
        }
    }

    @Test
    fun `队列和参数方案在图重开后继续使用原持久化记录`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(directory)
        val (item, scheme) = DesktopAppGraph.createEphemeral(paths).use { graph ->
            val queue = graph.composerQueueStore
            val item = queue.enqueue("queue-session", "下一条消息")
            assertEquals(item, queue.claimNext("queue-session"))
            queue.bindSending("queue-session", item.id, "persisted-later")
            val scheme = graph.parameterSchemeRepository.create("model", "精确输出", SamplingValues(temperature = 0.2))
            item to scheme
        }
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val queue = graph.composerQueueStore
            val recovered = queue.snapshot("queue-session")
            assertEquals(listOf(item), recovered.items)
            assertNull(recovered.sending)
            queue.pause("queue-session", null)
            assertEquals(item, queue.claimNext("queue-session"))
            queue.accept("queue-session", item.id)
            assertTrue(queue.snapshot("queue-session").items.isEmpty())

            val schemes = graph.parameterSchemeRepository
            assertEquals(scheme, schemes.observeForModel("model").first().single())
            assertTrue(schemes.overwrite(scheme.id, SamplingValues(topK = 10)))
            assertEquals(10, schemes.observeForModel("model").first().single().values.topK)
            schemes.delete(scheme.id)
            assertFalse(schemes.overwrite(scheme.id, SamplingValues()))
        }
    }

    @Test
    fun `桌面文件端口恢复未提交替换并拒绝经过链接的读取`() {
        val root = directory.canonicalFile.toPath()
        val files = DesktopWorkspaceContentFileOps()
        val file = listOf("document.txt")
        files.createFile(root, file, "原文".toByteArray())
        val hash = MessageDigest.getInstance("SHA-256").digest("原文".toByteArray()).joinToString("") { "%02x".format(it) }
        files.replaceFile(root, file, "待提交".toByteArray())
        files.reconcileFile(root, file, hash)
        assertEquals("原文", files.readLimited(root, file, 64).decodeToString())
        val write = files.replaceFile(root, file, "更新".toByteArray())
        write.commit()
        assertEquals("更新", files.readLimited(root, file, 64).decodeToString())
        val link = Files.createSymbolicLink(root.resolve("alias"), root.resolve("document.txt"))
        assertThrows(SecurityException::class.java) { files.readLimited(root, listOf(link.fileName.toString()), 64) }
        assertTrue(Files.exists(link, NOFOLLOW_LINKS))
    }
}
