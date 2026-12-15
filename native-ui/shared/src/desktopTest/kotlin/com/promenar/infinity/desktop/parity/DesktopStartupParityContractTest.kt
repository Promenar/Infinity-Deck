package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.generation.FileHeadlessInteractionPersistence
import com.promenar.infinity.data.generation.GenerationInteraction
import com.promenar.infinity.data.generation.GenerationInteractionKind
import com.promenar.infinity.data.generation.HeadlessInteractionRequired
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.generation.GenerationInteractionMode
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopStartupParityContractTest {
    @TempDir lateinit var directory: File
    private val paths by lazy { desktopParityPaths(directory) }

    @Test
    fun `首次打开应用图升级旧出厂头像并保留用户修改`() = runBlocking<Unit> {
        paths.ensureCreated()
        DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            val agents = handle.database.agentDao()
            agents.insert(AgentEntity("default", "自定义名称", icon = "✨", color = "#C0C1FF", createdAt = 1))
            agents.insert(AgentEntity("coder", "定制助手", icon = "💻", color = "#112233", createdAt = 1))
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val agents = graph.database.agentDao()
            val upgraded = requireNotNull(agents.getById("default"))
            assertEquals("sym:all_inclusive", upgraded.icon)
            assertEquals("#6366F1", upgraded.color)
            assertEquals("自定义名称", upgraded.name)
            val customized = requireNotNull(agents.getById("coder"))
            assertEquals("💻", customized.icon)
            assertEquals("#112233", customized.color)
        }
    }

    @Test
    fun `重启恢复存量无界面确认并移除已删除会话的确认`() = runBlocking<Unit> {
        paths.ensureCreated()
        DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            handle.database.sessionDao().insert(SessionEntity("present", "agent", createdAt = 1, updatedAt = 1))
        }
        val pending = GenerationInteraction("prompt-live", "present", GenerationInteractionKind.REPEATED_TOOL)
        val orphan = GenerationInteraction("prompt-orphan", "absent", GenerationInteractionKind.UNLIMITED_AUTO)
        val persistence = FileHeadlessInteractionPersistence(paths.dataDir.resolve("headless-generation.json"))
        persistence.writeAll(listOf(pending, orphan))

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val interactions = graph.wave2S2.interactions
            interactions.selectSession("present")
            assertEquals(pending, interactions.pending.value)
            assertEquals(mapOf("present" to pending), interactions.pendingBySession.value)
            assertEquals(listOf(pending), persistence.readAll())
        }
    }

    @Test
    fun `桌面运行时接受对后台确认点的用户决定`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val sessionId = "system-turn"
            graph.database.sessionDao().insert(SessionEntity(sessionId, "agent", createdAt = 1, updatedAt = 1))
            val interactions = graph.wave2S2.interactions
            val paused = runCatching {
                interactions.awaitDecision(sessionId, GenerationInteractionKind.REPEATED_TOOL, GenerationInteractionMode.HEADLESS)
            }.exceptionOrNull() as HeadlessInteractionRequired
            assertEquals(paused.interaction, interactions.pendingBySession.value[sessionId])
            assertTrue(interactions.respond(paused.interaction.id, allowed = false))
        }
    }
}
