package com.promenar.infinity.data.files

import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.entity.ExternalMountEntity
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.domain.files.SessionResourceBinding
import com.promenar.infinity.domain.files.ResourceId
import com.promenar.infinity.domain.files.ResourceIdentity
import com.promenar.infinity.domain.files.ResourceScheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface ResourceRegistryMounts {
    suspend fun attachRegisteredWorkspace(
        sessionId: String, workspaceId: String, alias: String, readOnly: Boolean,
        persist: suspend (ExternalMountEntity) -> Unit,
    ): ExternalMount
    suspend fun attachLibraryMount(sessionId: String, libraryMountId: String, alias: String?): ExternalMount
}

class UnifiedResourceRegistry(
    private val database: InfinityDatabase,
    private val projectsRoot: File? = null,
    private val mounts: ResourceRegistryMounts? = null,
) {
    suspend fun backfill() = transaction { ResourceRegistryBackfill.run(database, projectsRoot) }

    suspend fun canonicalIdentity(legacyTable: String, legacyId: String): ResourceIdentity? = transaction {
        ResourceRegistryBackfill.run(database, projectsRoot)
        identity(legacyTable, legacyId)
    }

    suspend fun registerWorkspace(workspace: WorkspaceEntity): ResourceIdentity = transaction {
        val row = database.workspaceDao().register(workspace)
        ResourceRegistryBackfill.run(database, projectsRoot)
        checkNotNull(identity("workspaces", row.id)) { "工作区没有统一资源登记" }
    }

    suspend fun bindPrimary(sessionId: String, workspace: WorkspaceEntity): ResourceIdentity = transaction {
        check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
        val row = database.workspaceDao().register(workspace)
        database.executeBoundSql("UPDATE sessions SET workspace_id = ? WHERE id = ?", arrayOf(row.id, sessionId))
        ResourceRegistryBackfill.run(database, projectsRoot)
        checkNotNull(identity("workspaces", row.id)) { "工作区没有统一资源登记" }
    }

    suspend fun attachWorkspace(sessionId: String, workspaceId: String, alias: String, readOnly: Boolean): ResourceIdentity {
        val mount = checkNotNull(mounts) { "统一登记未配置挂载管理器" }
            .attachRegisteredWorkspace(sessionId, workspaceId, alias, readOnly) { entry ->
                transaction {
                    check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
                    database.externalMountDao().insert(entry)
                    ResourceRegistryBackfill.run(database, projectsRoot)
                }
            }
        return checkNotNull(canonicalIdentity("external_mounts", mount.id)) { "挂载没有统一资源登记" }
    }

    suspend fun attachLibraryMount(sessionId: String, mountId: String, alias: String? = null): ResourceIdentity {
        check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
        val mount = checkNotNull(mounts) { "统一登记未配置挂载管理器" }.attachLibraryMount(sessionId, mountId, alias)
        return checkNotNull(canonicalIdentity("external_mounts", mount.id)) { "挂载没有统一资源登记" }
    }

    suspend fun bindings(sessionId: String): List<SessionResourceBinding> = transaction {
        ResourceRegistryBackfill.run(database, projectsRoot)
        database.withReadSql("""SELECT slot, canonical_scheme, canonical_resource_id, role, access_mode, alias, grant_epoch
            FROM session_resource_bindings WHERE session_id = ? ORDER BY slot""", arrayOf(sessionId)) { cursor ->
            buildList {
                while (cursor.step()) {
                    add(SessionResourceBinding(cursor.getString(0),
                        ResourceIdentity(ResourceScheme.entries.first { it.authority == cursor.getString(1) }, ResourceId(cursor.getString(2))),
                        cursor.getString(3), cursor.getString(4) == "read_only", cursor.getString(5), cursor.getLong(6)))
                }
            }
        }
    }

    private suspend fun <T> transaction(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { database.runInDatabaseTransaction(block) }

    private suspend fun identity(table: String, id: String): ResourceIdentity? =
        database.withReadSql("SELECT canonical_scheme, canonical_resource_id FROM resource_legacy_refs WHERE legacy_table = ? AND legacy_id = ?",
            arrayOf(table, id)) { cursor ->
            if (!cursor.step()) null else
                ResourceIdentity(ResourceScheme.entries.first { it.authority == cursor.getString(0) }, ResourceId(cursor.getString(1)))
        }
}
