package com.promenar.infinity.data.files

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.storage.ExternalFolderManager
import com.promenar.infinity.domain.files.SessionResourceBinding
import com.promenar.infinity.domain.files.ResourceId
import com.promenar.infinity.domain.files.ResourceIdentity
import com.promenar.infinity.domain.files.ResourceScheme
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 旧登记是备份兼容投影。调用方须在迁移或 Room 写事务内刷新派生表。 */
internal object ResourceRegistryBackfill {
    private data class Source(
        val table: String, val id: String, val type: String, val locator: String,
        val name: String, val created: Long, val unavailable: Boolean,
    )

    fun run(sql: SupportSQLiteDatabase, projectsRoot: File? = null) {
        val sources = buildList {
            sql.query("""SELECT id, kind, location, display_name, created_at FROM workspaces
                WHERE kind IN ('shared', 'project', 'linux_home') ORDER BY created_at, id""").use {
                while (it.moveToNext()) add(Source("workspaces", it.getString(0), it.getString(1),
                    it.getString(2), it.getString(3), it.getLong(4), false))
            }
            sql.query("""SELECT id, source_type, source_id, alias, created_at, unavailable_reason FROM external_mounts
                WHERE source_type IN ('real_path', 'saf_tree', 'sftp_remote') ORDER BY created_at, id""").use {
                while (it.moveToNext()) add(Source("external_mounts", it.getString(0), it.getString(1),
                    it.getString(2), it.getString(3), it.getLong(4), !it.isNull(5)))
            }
        }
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
            sql.execSQL("""INSERT OR IGNORE INTO resources
                (scheme, resource_id, source_type, locator, display_name, availability_state, generation, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?)""",
                arrayOf<Any?>(scheme, id, preferred.namespace, preferred.locator, source.name, state, source.created, source.created))
            if (source.type != "project" || projectsRoot != null) {
                sql.execSQL("""UPDATE resources SET display_name = ?, availability_state = ?, locator = ?,
                    generation = generation + 1, updated_at = ? WHERE scheme = ? AND resource_id = ?
                    AND (display_name != ? OR availability_state != ? OR locator != ?)""",
                    arrayOf<Any?>(source.name, state, preferred.locator, System.currentTimeMillis(),
                        scheme, id, source.name, state, preferred.locator))
            }
            // 远端配置和 SAF 授权的存在不代表已验证对象，也不授予额外权限。
            if (available?.key != null) {
                sql.execSQL("""INSERT OR IGNORE INTO resource_source_claims
                    (provider_namespace, verified_key, canonical_scheme, canonical_resource_id, verified_at)
                    VALUES (?, ?, ?, ?, ?)""", arrayOf<Any?>(available.namespace, available.key, scheme, id, System.currentTimeMillis()))
            }
            for (row in sameSource) {
                sql.execSQL("""INSERT INTO resource_legacy_refs
                    (legacy_table, legacy_id, canonical_scheme, canonical_resource_id) VALUES (?, ?, ?, ?)
                    $updateRef""", arrayOf(row.source.table, row.source.id, scheme, id))
            }
        }
        sql.execSQL("""INSERT INTO resource_legacy_refs
            (legacy_table, legacy_id, canonical_scheme, canonical_resource_id)
            SELECT 'external_mounts', m.id, r.canonical_scheme, r.canonical_resource_id
            FROM external_mounts m JOIN resource_legacy_refs r ON r.legacy_table = 'workspaces' AND r.legacy_id = m.source_id
            WHERE m.source_type = 'workspace' $updateRef""")
        sql.execSQL("""DELETE FROM resource_legacy_refs WHERE
            (legacy_table = 'workspaces' AND legacy_id NOT IN (SELECT id FROM workspaces WHERE kind IN ('shared','project','linux_home')))
            OR (legacy_table = 'external_mounts' AND legacy_id NOT IN
                (SELECT id FROM external_mounts WHERE source_type IN ('real_path','saf_tree','sftp_remote','workspace')))""")
        sql.execSQL("""DELETE FROM resource_legacy_refs WHERE legacy_table = 'external_mounts'
            AND legacy_id IN (SELECT m.id FROM external_mounts m WHERE m.source_type = 'workspace'
                AND NOT EXISTS (SELECT 1 FROM resource_legacy_refs r WHERE r.legacy_table = 'workspaces' AND r.legacy_id = m.source_id))""")
        sql.execSQL("""DELETE FROM session_resource_bindings WHERE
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
        sql.execSQL("""DELETE FROM resource_source_claims WHERE NOT EXISTS
            (SELECT 1 FROM resource_legacy_refs r WHERE r.canonical_scheme = resource_source_claims.canonical_scheme AND r.canonical_resource_id = resource_source_claims.canonical_resource_id)""")
        sql.execSQL("""DELETE FROM resources WHERE NOT EXISTS
            (SELECT 1 FROM resource_legacy_refs r WHERE r.canonical_scheme = resources.scheme AND r.canonical_resource_id = resources.resource_id)""")
    }

    private const val updateRef = """ON CONFLICT (legacy_table, legacy_id) DO UPDATE SET
        canonical_scheme = excluded.canonical_scheme, canonical_resource_id = excluded.canonical_resource_id
        WHERE resource_legacy_refs.canonical_scheme != excluded.canonical_scheme
            OR resource_legacy_refs.canonical_resource_id != excluded.canonical_resource_id"""

    private fun syncBindings(sql: SupportSQLiteDatabase, select: String) {
        sql.execSQL("""INSERT INTO session_resource_bindings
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

class UnifiedResourceRegistry(
    private val database: InfinityDatabase,
    private val projectsRoot: File? = null,
    private val mounts: ExternalFolderManager? = null,
) {
    suspend fun backfill() = transaction { sql -> ResourceRegistryBackfill.run(sql, projectsRoot) }

    suspend fun canonicalIdentity(legacyTable: String, legacyId: String): ResourceIdentity? = transaction { sql ->
        ResourceRegistryBackfill.run(sql, projectsRoot)
        identity(sql, legacyTable, legacyId)
    }

    suspend fun registerWorkspace(workspace: WorkspaceEntity): ResourceIdentity = transaction { sql ->
        val row = database.workspaceDao().register(workspace)
        ResourceRegistryBackfill.run(sql, projectsRoot)
        checkNotNull(identity(sql, "workspaces", row.id)) { "工作区没有统一资源登记" }
    }

    suspend fun bindPrimary(sessionId: String, workspace: WorkspaceEntity): ResourceIdentity = transaction { sql ->
        check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
        val row = database.workspaceDao().register(workspace)
        sql.execSQL("UPDATE sessions SET workspace_id = ? WHERE id = ?", arrayOf(row.id, sessionId))
        ResourceRegistryBackfill.run(sql, projectsRoot)
        checkNotNull(identity(sql, "workspaces", row.id)) { "工作区没有统一资源登记" }
    }

    suspend fun attachWorkspace(sessionId: String, workspaceId: String, alias: String, readOnly: Boolean): ResourceIdentity {
        val mount = checkNotNull(mounts) { "统一登记未配置挂载管理器" }
            .attachRegisteredWorkspace(sessionId, workspaceId, alias, readOnly) { entry ->
                transaction { sql ->
                    check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
                    database.externalMountDao().insert(entry)
                    ResourceRegistryBackfill.run(sql, projectsRoot)
                }
            }
        return checkNotNull(canonicalIdentity("external_mounts", mount.id)) { "挂载没有统一资源登记" }
    }

    suspend fun attachLibraryMount(sessionId: String, mountId: String, alias: String? = null): ResourceIdentity {
        check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
        val mount = checkNotNull(mounts) { "统一登记未配置挂载管理器" }.attachLibraryMount(sessionId, mountId, alias)
        return checkNotNull(canonicalIdentity("external_mounts", mount.id)) { "挂载没有统一资源登记" }
    }

    suspend fun bindings(sessionId: String): List<SessionResourceBinding> = transaction { sql ->
        ResourceRegistryBackfill.run(sql, projectsRoot)
        sql.query("""SELECT slot, canonical_scheme, canonical_resource_id, role, access_mode, alias, grant_epoch
            FROM session_resource_bindings WHERE session_id = ? ORDER BY slot""", arrayOf(sessionId)).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(SessionResourceBinding(cursor.getString(0),
                        ResourceIdentity(ResourceScheme.entries.first { it.authority == cursor.getString(1) }, ResourceId(cursor.getString(2))),
                        cursor.getString(3), cursor.getString(4) == "read_only", cursor.getString(5), cursor.getLong(6)))
                }
            }
        }
    }

    internal suspend fun <T> transaction(block: suspend (SupportSQLiteDatabase) -> T): T =
        withContext(Dispatchers.IO) { database.withTransaction { block(database.openHelper.writableDatabase) } }

    private fun identity(sql: SupportSQLiteDatabase, table: String, id: String): ResourceIdentity? =
        sql.query("SELECT canonical_scheme, canonical_resource_id FROM resource_legacy_refs WHERE legacy_table = ? AND legacy_id = ?",
            arrayOf(table, id)).use { cursor ->
            if (!cursor.moveToFirst()) null else
                ResourceIdentity(ResourceScheme.entries.first { it.authority == cursor.getString(0) }, ResourceId(cursor.getString(1)))
        }
}
