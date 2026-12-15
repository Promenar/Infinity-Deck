package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.ExternalMountEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import com.promenar.infinity.data.workspace.LegacyForeignWorkspaceCleanup
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull

class LegacyForeignWorkspaceCleanupTest {
    @Test
    fun `桌面清理安卓目录和 Linux 主目录并保留本机目录`() = runBlocking<Unit> {
        verifyCleanup(isDesktop = true)
    }

    @Test
    fun `安卓清理桌面目录并保留本机目录和 Linux 主目录`() = runBlocking<Unit> {
        verifyCleanup(isDesktop = false)
    }

    private suspend fun verifyCleanup(isDesktop: Boolean) {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            val phone = WorkspaceEntity("phone", "shared", "手机目录", "/storage/emulated/0/W1B", 1)
            val mac = WorkspaceEntity("mac", "shared", "桌面目录", "/Users/local/W1B", 1)
            val windows = WorkspaceEntity("windows", "shared", "旧桌面", "C:\\W1B", 1)
            val windowsSlash = WorkspaceEntity("windows-slash", "shared", "旧桌面", "D:/W1B", 1)
            val volumes = WorkspaceEntity("volumes", "shared", "旧外置卷", "/Volumes/Archive/W1B", 1)
            val home = WorkspaceEntity("home", "shared", "旧主目录", "/home/local/W1B", 1)
            val storage = WorkspaceEntity("storage", "shared", "旧共享存储", "/storage/self/primary/W1B", 1)
            val linux = WorkspaceEntity("linux", "linux_home", "旧 Linux", "/root", 1)
            val placeholder = WorkspaceEntity("placeholder", "shared", "占位", "/.infinity-unbound-remote/W1B", 1)
            val homePlaceholder = WorkspaceEntity("home-placeholder", "linux_home", "占位", "/home/.infinity-unbound-remote/W1B", 1)
            val project = WorkspaceEntity("project", "project", "受管项目", "demo", 1)
            val branch = WorkspaceEntity("branch", "branch_shared", "分支", "root", 1)
            val existingForeignPrefix = WorkspaceEntity("keep", "shared", "真实目录",
                if (isDesktop) "/sdcard/W1B" else "/Users/local/keep", 1)
            val desktopRows = listOf(mac, windows, windowsSlash, volumes, home)
            val androidRows = listOf(phone, storage, linux)
            val removable = listOf(placeholder, homePlaceholder) + if (isDesktop) androidRows else desktopRows
            val retained = listOf(project, branch, existingForeignPrefix) + if (isDesktop) desktopRows else androidRows
            val foreign = if (isDesktop) phone else mac
            (removable + retained).forEach { db.workspaceDao().insert(it) }
            db.agentDao().insert(AgentEntity(id = "a", name = "助手", description = "", systemPrompt = "",
                model = "", icon = "", color = "", createdAt = 1, defaultWorkspaceId = foreign.id))
            db.sessionDao().insert(SessionEntity("s", "a", "会话", workspaceId = foreign.id, workspacePath = foreign.location, createdAt = 1, updatedAt = 1))
            db.realtimeSyncDao().putWorkspaceBinding(SessionLocalWorkspaceBindingEntity("s", foreign.id, foreign.location, 1))
            db.executeBoundSql("INSERT INTO resources VALUES ('host', 'foreign', 'shared', ?, '异平台目录', 'unavailable', 0, 1, 1)",
                arrayOf(foreign.location))
            db.externalMountDao().insert(ExternalMountEntity("m", "legacy", "workspace", foreign.id, "s", true, 1))
            db.executeBoundSql("INSERT INTO resource_legacy_refs VALUES ('workspaces', ?, 'host', 'foreign')", arrayOf(foreign.id))
            db.executeBoundSql("INSERT INTO resource_legacy_refs VALUES ('external_mounts', 'm', 'host', 'foreign')")
            db.executeBoundSql("INSERT INTO resource_source_claims VALUES ('host', 'legacy', 'host', 'foreign', 1)")
            db.executeBoundSql("INSERT INTO session_resource_bindings VALUES ('s', 'primary', 'host', 'foreign', 'primary', 'read_write', '项目', 0, 1)")
            db.executeBoundSql("INSERT INTO session_resource_bindings VALUES ('s', 'mount:m', 'host', 'foreign', 'mount', 'read_only', '挂载', 0, 1)")
            val diagnostics = mutableListOf<Map<String, Any?>>()
            val cleanup = LegacyForeignWorkspaceCleanup(db, isDesktop = isDesktop,
                pathMissing = { path -> path !in listOf(placeholder.location, homePlaceholder.location, existingForeignPrefix.location) },
                recordDiagnostic = { _, fields -> diagnostics += fields })
            assertEquals(removable.size, cleanup.recover())
            assertEquals(0, cleanup.recover())
            assertEquals(listOf(mapOf("action" to "清理跨端遗留外部工作区", "cleanedCount" to removable.size)), diagnostics)
            for (row in removable) assertNull(db.workspaceDao().getById(row.id))
            for (row in retained) assertEquals(row, db.workspaceDao().getById(row.id))
            assertNull(db.sessionDao().getById("s")?.workspaceId)
            assertNull(db.sessionDao().getById("s")?.workspacePath)
            assertNull(db.agentDao().getById("a")?.defaultWorkspaceId)
            assertNull(db.realtimeSyncDao().workspaceBinding("s"))
            for (table in listOf("resources", "resource_legacy_refs", "session_resource_bindings", "resource_source_claims")) {
                assertEquals(0, db.withReadSql("SELECT COUNT(*) FROM $table") { rows -> rows.step(); rows.getInt(0) })
            }
        }
    }
}
