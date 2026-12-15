package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.desktop.DesktopAppGraph
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopSkillParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `桌面生成工具表发布子代理启动与等待工具`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory)).use { graph ->
            val tools = graph.skillRegistry.getAllSkills().map { it.name }.toSet()
            assertEquals(emptySet<String>(), setOf("agent_task", "agent_wait") - tools)
        }
    }

    @Test
    fun `相同名称的项目技能信任状态随会话的本地工作区切换`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(desktopParityPaths(directory)).use { graph ->
            val first = workspace("first-project", "第一份技能正文")
            val second = workspace("second-project", "第二份技能正文")
            val database = graph.database
            for (workspace in listOf(first, second)) {
                database.workspaceDao().insert(WorkspaceEntity(
                    workspace.key, WorkspaceEntity.KIND_SHARED, workspace.key, workspace.root.path, 1,
                ))
            }
            val sessionId = "skills-session"
            database.sessionDao().insert(SessionEntity(sessionId, "agent", createdAt = 1, updatedAt = 1))
            graph.sessionRepository.updatePartial(sessionId, mapOf("workspaceId" to first.key))
            val discovered = graph.skillCatalog.scan(first).project.single()
            assertEquals(SkillStatus.PENDING_TRUST, discovered.status)
            val catalog = graph.wave2S2.skillCatalog
            assertFalse(catalog.scan(sessionId).single { it.id == discovered.id }.enabled)

            graph.skillCatalog.trust(discovered)
            val trusted = catalog.scan(sessionId).single { it.id == discovered.id }
            assertTrue(trusted.enabled)
            assertEquals("第一份技能正文", trusted.readDocument()?.trim())

            graph.sessionRepository.updatePartial(sessionId, mapOf("workspaceId" to second.key))
            val switched = catalog.scan(sessionId).filter { it.scope == "project" }
            assertEquals(listOf("project:${second.key}:parity-skill"), switched.map { it.id })
            assertEquals(SkillStatus.PENDING_TRUST.name, switched.single().status)
            assertFalse(switched.single().enabled)
        }
    }

    private fun workspace(key: String, body: String): SkillWorkspace {
        val root = directory.resolve(key).canonicalFile
        val skill = root.resolve(".agents/skills/parity-skill/SKILL.md")
        check(skill.parentFile.mkdirs())
        skill.writeText("---\nname: parity-skill\ndescription: 测试项目技能\n---\n$body\n")
        return SkillWorkspace(key, root)
    }
}
