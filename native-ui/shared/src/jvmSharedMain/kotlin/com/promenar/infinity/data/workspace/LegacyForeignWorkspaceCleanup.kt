package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.domain.isUnboundWorkspacePath
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 启动时撤销无效占位和异平台目录登记，所有引用在同一个事务中解除。 */
internal class LegacyForeignWorkspaceCleanup(
    private val database: InfinityDatabase,
    private val isDesktop: Boolean,
    private val pathMissing: (String) -> Boolean = ::definitelyMissing,
    private val recordDiagnostic: (String, Map<String, Any?>) -> Unit = AppDiagnostics::record,
) {
    suspend fun recover(): Int = withContext(Dispatchers.IO) {
        val count = database.runInDatabaseTransaction {
            val candidates = database.withReadSql(
                "SELECT id, kind, location FROM workspaces",
            ) { rows ->
                buildList {
                    while (rows.step()) {
                        val location = rows.getString(2)
                        if (shouldRemove(rows.getString(1), location)) add(rows.getString(0) to location)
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

    private fun shouldRemove(kind: String, location: String): Boolean {
        if (isUnboundWorkspacePath(location)) return true
        if (isDesktop && kind == WorkspaceEntity.KIND_LINUX_HOME) return true
        if (kind != WorkspaceEntity.KIND_SHARED) return false
        val prefixes = if (isDesktop) androidPrefixes else desktopPrefixes
        val foreignPath = prefixes.any { location.startsWith(it) } || (!isDesktop && windowsDrive.containsMatchIn(location))
        return foreignPath && pathMissing(location)
    }

    private suspend fun unbindAndDelete(id: String, location: String) {
        database.executeBoundSql(
            """UPDATE sessions SET workspace_id = NULL, workspace_path =
                   CASE WHEN workspace_root_uuid IS NULL AND workspace_path = ? THEN NULL ELSE workspace_path END
               WHERE workspace_id = ?""", arrayOf(location, id),
        )
        database.executeBoundSql("UPDATE agents SET default_workspace_id = NULL WHERE default_workspace_id = ?", arrayOf(id))
        database.executeBoundSql(
            """DELETE FROM session_local_workspace_bindings WHERE workspace_id = ?
               OR (workspace_id IS NULL AND local_path = ?)""", arrayOf(id, location),
        )

        val args = arrayOf(id, id)
        val resources = database.withReadSql(
            "SELECT DISTINCT canonical_scheme, canonical_resource_id FROM resource_legacy_refs WHERE $associatedRefs", args,
        ) { rows ->
            buildList {
                while (rows.step()) add(arrayOf(rows.getString(0), rows.getString(1)))
            }
        }
        database.executeBoundSql("DELETE FROM resource_legacy_refs WHERE $associatedRefs", args)
        for (resource in resources) {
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
                         AND r.canonical_scheme = session_resource_bindings.canonical_scheme
                         AND r.canonical_resource_id = session_resource_bindings.canonical_resource_id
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
        val androidPrefixes = listOf("/storage/emulated/", "/sdcard/", "/storage/self/primary/")
        val desktopPrefixes = listOf("/Users/", "/Volumes/", "/home/")
        val windowsDrive = Regex("""^[A-Za-z]:[\\/]""")
        const val associatedRefs = """(legacy_table = 'workspaces' AND legacy_id = ?)
            OR (legacy_table = 'external_mounts' AND legacy_id IN
                (SELECT id FROM external_mounts WHERE source_type = 'workspace' AND source_id = ?))"""

        fun definitelyMissing(location: String): Boolean = try {
            Files.notExists(Path.of(location), NOFOLLOW_LINKS)
        } catch (_: InvalidPathException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
