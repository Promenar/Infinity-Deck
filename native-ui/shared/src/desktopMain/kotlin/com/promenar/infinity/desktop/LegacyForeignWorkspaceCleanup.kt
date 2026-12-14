package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 桌面启动时撤销确定来自异平台的目录登记和引用，所有变动在同一个事务中提交。 */
internal class LegacyForeignWorkspaceCleanup(
    private val database: InfinityDatabase,
    private val pathMissing: (String) -> Boolean = ::definitelyMissing,
    private val recordDiagnostic: (String, Map<String, Any?>) -> Unit = AppDiagnostics::record,
) {
    suspend fun recover(): Int = withContext(Dispatchers.IO) {
        val count = database.runInDatabaseTransaction {
            val candidates = database.withReadSql(
                "SELECT id, kind, location FROM workspaces WHERE kind IN ('shared', 'linux_home')",
            ) { rows ->
                buildList {
                    while (rows.step()) {
                        val location = rows.getString(2)
                        if (rows.getString(1) == WorkspaceEntity.KIND_LINUX_HOME ||
                            foreignPrefixes.any { location.startsWith(it) } && pathMissing(location)
                        ) add(rows.getString(0) to location)
                    }
                }
            }
            for ((id, location) in candidates) unbindAndDelete(id, location)
            candidates.size
        }
        if (count > 0) {
            recordDiagnostic("realtime_sync.event", mapOf("action" to "清理跨端遗留外部工作区", "cleanedCount" to count))
        }
        count
    }

    private suspend fun unbindAndDelete(id: String, location: String) {
        database.executeBoundSql(
            """UPDATE sessions SET workspace_id = NULL, workspace_path =
                   CASE WHEN workspace_root_uuid IS NULL AND workspace_path = ? THEN NULL ELSE workspace_path END
               WHERE workspace_id = ?""", arrayOf(location, id),
        )
        database.executeBoundSql("UPDATE agents SET default_workspace_id = NULL WHERE default_workspace_id = ?", arrayOf(id))
        database.executeBoundSql("UPDATE session_local_workspace_bindings SET workspace_id = NULL WHERE workspace_id = ?", arrayOf(id))

        val resource = database.withReadSql(
            """SELECT canonical_scheme, canonical_resource_id FROM resource_legacy_refs
               WHERE legacy_table = 'workspaces' AND legacy_id = ?""", arrayOf(id),
        ) { rows -> if (rows.step()) arrayOf(rows.getString(0), rows.getString(1)) else null }
        database.executeBoundSql(
            """DELETE FROM resource_legacy_refs WHERE (legacy_table = 'workspaces' AND legacy_id = ?)
               OR (legacy_table = 'external_mounts' AND legacy_id IN
                   (SELECT id FROM external_mounts WHERE source_type = 'workspace' AND source_id = ?))""",
            arrayOf(id, id),
        )
        if (resource != null) {
            database.executeBoundSql(
                """DELETE FROM session_resource_bindings WHERE canonical_scheme = ? AND canonical_resource_id = ?
                   AND ((slot = 'primary' AND NOT EXISTS (
                       SELECT 1 FROM sessions s JOIN resource_legacy_refs r
                         ON r.legacy_table = 'workspaces' AND r.legacy_id = s.workspace_id
                       WHERE s.id = session_resource_bindings.session_id AND r.canonical_scheme = session_resource_bindings.canonical_scheme
                         AND r.canonical_resource_id = session_resource_bindings.canonical_resource_id
                   )) OR (slot LIKE 'mount:%' AND NOT EXISTS (
                       SELECT 1 FROM resource_legacy_refs r WHERE r.legacy_table = 'external_mounts'
                         AND r.legacy_id = substr(session_resource_bindings.slot, 7)
                   )))""", resource,
            )
            database.executeBoundSql(
                """DELETE FROM resource_source_claims WHERE canonical_scheme = ? AND canonical_resource_id = ?
                   AND NOT EXISTS (SELECT 1 FROM resource_legacy_refs r
                       WHERE r.canonical_scheme = resource_source_claims.canonical_scheme
                         AND r.canonical_resource_id = resource_source_claims.canonical_resource_id)""", resource,
            )
            database.executeBoundSql(
                """DELETE FROM resources WHERE scheme = ? AND resource_id = ?
                   AND NOT EXISTS (SELECT 1 FROM resource_legacy_refs r
                       WHERE r.canonical_scheme = resources.scheme AND r.canonical_resource_id = resources.resource_id)""", resource,
            )
        }
        database.executeBoundSql("DELETE FROM workspaces WHERE id = ?", arrayOf(id))
    }

    private companion object {
        val foreignPrefixes = listOf("/storage/emulated/", "/sdcard/", "/storage/self/primary/", "/.infinity-unbound-remote/")

        fun definitelyMissing(location: String): Boolean = try {
            Files.notExists(Path.of(location), NOFOLLOW_LINKS)
        } catch (_: InvalidPathException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
