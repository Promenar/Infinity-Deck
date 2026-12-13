package com.promenar.infinity.data.files

import androidx.sqlite.SQLiteStatement
import com.promenar.infinity.data.local.db.InfinityDatabase
import kotlinx.coroutines.runBlocking
import androidx.sqlite.SQLiteConnection
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.execSql
import com.promenar.infinity.data.local.db.queryList
import com.promenar.infinity.domain.files.ResourceScheme
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.File

/** 旧登记是备份兼容投影。调用方须在迁移或 Room 写事务内刷新派生表。 */
internal object ResourceRegistryBackfill {
    private data class Source(
        val table: String, val id: String, val type: String, val locator: String,
        val name: String, val created: Long, val unavailable: Boolean,
    )

    fun run(sql: SQLiteConnection, projectsRoot: File? = null) = runBlocking {
        run(object : ResourceRegistrySql {
            override suspend fun execSql(sqlText: String, vararg args: Any?) = sql.execSql(sqlText, *args)
            override suspend fun <T> queryList(sqlText: String, row: (SQLiteStatement) -> T) =
                sql.queryList(sqlText, mapper = row)
        }, projectsRoot)
    }

    suspend fun run(database: InfinityDatabase, projectsRoot: File?) =
        run(platformResourceRegistrySql(database), projectsRoot)

    private suspend fun run(sql: ResourceRegistrySql, projectsRoot: File? = null) {
        val workspaces = sql.queryList("""SELECT id, kind, location, display_name, created_at FROM workspaces
                WHERE kind IN ('shared', 'project', 'linux_home') ORDER BY created_at, id""") { row ->
            Source("workspaces", row.getText(0), row.getText(1), row.getText(2), row.getText(3), row.getLong(4), false)
        }
        val mounts = sql.queryList("""SELECT id, source_type, source_id, alias, created_at, unavailable_reason FROM external_mounts
                WHERE source_type IN ('real_path', 'saf_tree', 'sftp_remote') ORDER BY created_at, id""") { row ->
            Source("external_mounts", row.getText(0), row.getText(1), row.getText(2), row.getText(3), row.getLong(4), !row.isNull(5))
        }
        val sources = workspaces + mounts
        data class Resolved(val source: Source, val scheme: String, val id: String, val namespace: String,
            val locator: String, val key: String?, val state: String)
        val resolved = sources.map { source ->
            val physicalPath = when (source.type) {
                "shared", "real_path" -> File(source.locator)
                "project" -> projectsRoot?.takeIf { WorkspaceEntity.isValidLocation("project", source.locator) }
                    ?.resolve(source.locator)
                else -> null
            }
            val canonicalPath = physicalPath?.takeIf(File::isAbsolute)
                ?.let { runCatching { it.canonicalPath }.getOrNull() }
            val sftp = if (source.type == "sftp_remote") SftpRemoteMountSpec.decode(source.locator) else null
            val namespace = when (source.type) {
                "shared", "real_path" -> "local-directory"
                else -> source.type
            }
            val key = when (source.type) {
                "project" -> source.locator
                "shared", "real_path" -> canonicalPath
                "sftp_remote" -> sftp?.let { "${it.hostAlias}:\u0000${it.rootPath}" }
                else -> source.locator
            }
            val scheme = when (source.type) {
                "project" -> ResourceScheme.PROJECT
                "linux_home" -> ResourceScheme.LINUX
                "sftp_remote" -> ResourceScheme.SFTP
                else -> ResourceScheme.PHONE
            }.authority
            val id = Sha256Utils.hash("$namespace\u0000${key ?: source.id}")
            val state = when {
                source.unavailable || physicalPath != null && !physicalPath.isDirectory -> "unavailable"
                physicalPath != null -> "available"
                else -> "unverified"
            }
            Resolved(source, scheme, id, namespace, canonicalPath ?: source.locator, key, state)
        }
        for ((identity, sameSource) in resolved.groupBy { it.scheme to it.id }) {
            val (scheme, id) = identity
            val preferred = sameSource.first()
            val available = sameSource.firstOrNull { it.state == "available" }
            val state = available?.state ?: if (sameSource.any { it.state == "unverified" }) "unverified" else "unavailable"
            val source = preferred.source
            sql.execSql("""INSERT OR IGNORE INTO resources
                (scheme, resource_id, source_type, locator, display_name, availability_state, generation, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?)""",
                scheme, id, preferred.namespace, preferred.locator, source.name, state, source.created, source.created)
            if (source.type != "project" || projectsRoot != null) {
                sql.execSql("""UPDATE resources SET display_name = ?, availability_state = ?, locator = ?,
                    generation = generation + 1, updated_at = ? WHERE scheme = ? AND resource_id = ?
                    AND (display_name != ? OR availability_state != ? OR locator != ?)""",
                    source.name, state, preferred.locator, System.currentTimeMillis(),
                    scheme, id, source.name, state, preferred.locator)
            }
            // 远端配置和 SAF 授权的存在不代表已验证对象，也不授予额外权限。
            if (available?.key != null) {
                sql.execSql("""INSERT OR IGNORE INTO resource_source_claims
                    (provider_namespace, verified_key, canonical_scheme, canonical_resource_id, verified_at)
                    VALUES (?, ?, ?, ?, ?)""", available.namespace, available.key, scheme, id, System.currentTimeMillis())
            }
            for (row in sameSource) {
                sql.execSql("""INSERT INTO resource_legacy_refs
                    (legacy_table, legacy_id, canonical_scheme, canonical_resource_id) VALUES (?, ?, ?, ?)
                    $updateRef""", row.source.table, row.source.id, scheme, id)
            }
        }
        sql.execSql("""INSERT INTO resource_legacy_refs
            (legacy_table, legacy_id, canonical_scheme, canonical_resource_id)
            SELECT 'external_mounts', m.id, r.canonical_scheme, r.canonical_resource_id
            FROM external_mounts m JOIN resource_legacy_refs r ON r.legacy_table = 'workspaces' AND r.legacy_id = m.source_id
            WHERE m.source_type = 'workspace' $updateRef""")
        sql.execSql("""DELETE FROM resource_legacy_refs WHERE
            (legacy_table = 'workspaces' AND legacy_id NOT IN (SELECT id FROM workspaces WHERE kind IN ('shared','project','linux_home')))
            OR (legacy_table = 'external_mounts' AND legacy_id NOT IN
                (SELECT id FROM external_mounts WHERE source_type IN ('real_path','saf_tree','sftp_remote','workspace')))""")
        sql.execSql("""DELETE FROM resource_legacy_refs WHERE legacy_table = 'external_mounts'
            AND legacy_id IN (SELECT m.id FROM external_mounts m WHERE m.source_type = 'workspace'
                AND NOT EXISTS (SELECT 1 FROM resource_legacy_refs r WHERE r.legacy_table = 'workspaces' AND r.legacy_id = m.source_id))""")
        sql.execSql("""DELETE FROM session_resource_bindings WHERE
            (slot = 'primary' AND NOT EXISTS (SELECT 1 FROM sessions s JOIN resource_legacy_refs r
                ON r.legacy_table = 'workspaces' AND r.legacy_id = s.workspace_id WHERE s.id = session_resource_bindings.session_id))
            OR (slot LIKE 'mount:%' AND NOT EXISTS (SELECT 1 FROM external_mounts m JOIN sessions s ON s.id = m.scope_key
                JOIN resource_legacy_refs r ON r.legacy_table = 'external_mounts' AND r.legacy_id = m.id
                WHERE s.id = session_resource_bindings.session_id AND session_resource_bindings.slot = 'mount:' || m.id))""")
        syncBindings(sql, """SELECT s.id, 'primary', r.canonical_scheme, r.canonical_resource_id, 'primary',
                'read_write', w.display_name, w.created_at FROM sessions s JOIN workspaces w ON w.id = s.workspace_id
                JOIN resource_legacy_refs r ON r.legacy_table = 'workspaces' AND r.legacy_id = w.id""")
        syncBindings(sql, """SELECT s.id, 'mount:' || m.id, r.canonical_scheme, r.canonical_resource_id, 'attachment',
                CASE WHEN m.read_only THEN 'read_only' ELSE 'read_write' END, m.alias, m.created_at
                FROM external_mounts m JOIN sessions s ON s.id = m.scope_key
                JOIN resource_legacy_refs r ON r.legacy_table = 'external_mounts' AND r.legacy_id = m.id""")
        sql.execSql("""DELETE FROM resource_source_claims WHERE NOT EXISTS
            (SELECT 1 FROM resource_legacy_refs r WHERE r.canonical_scheme = resource_source_claims.canonical_scheme AND r.canonical_resource_id = resource_source_claims.canonical_resource_id)""")
        sql.execSql("""DELETE FROM resources WHERE NOT EXISTS
            (SELECT 1 FROM resource_legacy_refs r WHERE r.canonical_scheme = resources.scheme AND r.canonical_resource_id = resources.resource_id)""")
    }

    private const val updateRef = """ON CONFLICT (legacy_table, legacy_id) DO UPDATE SET
        canonical_scheme = excluded.canonical_scheme, canonical_resource_id = excluded.canonical_resource_id
        WHERE resource_legacy_refs.canonical_scheme != excluded.canonical_scheme
            OR resource_legacy_refs.canonical_resource_id != excluded.canonical_resource_id"""

    private suspend fun syncBindings(sql: ResourceRegistrySql, select: String) {
        sql.execSql("""INSERT INTO session_resource_bindings
            (session_id, slot, canonical_scheme, canonical_resource_id, role, access_mode, alias, created_at, grant_epoch)
            SELECT projected.*, 0 FROM ($select) projected WHERE 1
            ON CONFLICT(session_id, slot) DO UPDATE SET
            canonical_scheme = excluded.canonical_scheme, canonical_resource_id = excluded.canonical_resource_id,
            access_mode = excluded.access_mode, alias = excluded.alias,
            grant_epoch = session_resource_bindings.grant_epoch + 1
            WHERE session_resource_bindings.canonical_scheme != excluded.canonical_scheme
                OR session_resource_bindings.canonical_resource_id != excluded.canonical_resource_id
                OR session_resource_bindings.access_mode != excluded.access_mode
                OR session_resource_bindings.alias != excluded.alias""")
    }
}
