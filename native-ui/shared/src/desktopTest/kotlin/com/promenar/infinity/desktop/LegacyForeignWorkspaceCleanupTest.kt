package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull

class LegacyForeignWorkspaceCleanupTest {
    @TempDir lateinit var temporary: File

    @Test
    fun `清理异平台引用并保留本机目录和受管工作区`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            val foreign = WorkspaceEntity("foreign", "shared", "旧手机", "/storage/emulated/0/W1B-missing", 1)
            val linux = WorkspaceEntity("linux", "linux_home", "旧 Linux", "/root", 1)
            val placeholder = WorkspaceEntity("placeholder", "shared", "占位", "/.infinity-unbound-remote/W1B", 1)
            val local = WorkspaceEntity("local", "shared", "本地", temporary.canonicalPath, 1)
            val project = WorkspaceEntity("project", "project", "受管项目", "demo", 1)
            val branch = WorkspaceEntity("branch", "branch_shared", "分支", "root", 1)
            val existingForeignPrefix = WorkspaceEntity("keep", "shared", "真实目录", "/sdcard/W1B", 1)
            val removable = listOf(foreign, linux, placeholder)
            val retained = listOf(local, project, branch, existingForeignPrefix)
            (removable + retained).forEach { db.workspaceDao().insert(it) }
            db.agentDao().insert(AgentEntity(id = "a", name = "助手", description = "", systemPrompt = "",
                model = "", icon = "", color = "", createdAt = 1, defaultWorkspaceId = foreign.id))
            db.sessionDao().insert(SessionEntity("s", "a", "会话", workspaceId = foreign.id, workspacePath = foreign.location, createdAt = 1, updatedAt = 1))
            db.realtimeSyncDao().putWorkspaceBinding(SessionLocalWorkspaceBindingEntity("s", foreign.id, foreign.location, 1))
            db.executeBoundSql("INSERT INTO resources VALUES ('host', 'foreign', 'shared', ?, '旧手机', 'unavailable', 0, 1, 1)",
                arrayOf(foreign.location))
            db.executeBoundSql("INSERT INTO resource_legacy_refs VALUES ('workspaces', 'foreign', 'host', 'foreign')")
            val diagnostics = mutableListOf<Map<String, Any?>>()
            val cleanup = LegacyForeignWorkspaceCleanup(db,
                pathMissing = { it != existingForeignPrefix.location }, recordDiagnostic = { _, fields -> diagnostics += fields })
            assertEquals(3, cleanup.recover())
            assertEquals(0, cleanup.recover())
            assertEquals(listOf(mapOf("action" to "清理跨端遗留外部工作区", "cleanedCount" to 3)), diagnostics)
            for (row in removable) assertNull(db.workspaceDao().getById(row.id))
            for (row in retained) assertEquals(row, db.workspaceDao().getById(row.id))
            assertNull(db.sessionDao().getById("s")?.workspaceId)
            assertNull(db.sessionDao().getById("s")?.workspacePath)
            assertNull(db.agentDao().getById("a")?.defaultWorkspaceId)
            assertNull(db.realtimeSyncDao().workspaceBinding("s")?.workspaceId)
            for (table in listOf("resources", "resource_legacy_refs")) {
                assertEquals(0, db.withReadSql("SELECT COUNT(*) FROM $table") { rows -> rows.step(); rows.getInt(0) })
            }
        }
    }
}
