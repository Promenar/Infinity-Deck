package com.promenar.infinity.data.files

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.driver.SupportSQLiteConnection
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.storage.ExternalFolderManager
import com.promenar.infinity.domain.files.SessionResourceBinding
import com.promenar.infinity.domain.files.ResourceId
import com.promenar.infinity.domain.files.ResourceIdentity
import com.promenar.infinity.domain.files.ResourceScheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun SupportSQLiteDatabase.backfillResources(projectsRoot: File? = null) {
    ResourceRegistryBackfill.run(SupportSQLiteConnection(this), projectsRoot)
}

class UnifiedResourceRegistry(
    private val database: InfinityDatabase,
    private val projectsRoot: File? = null,
    private val mounts: ExternalFolderManager? = null,
) {
    suspend fun backfill() = transaction { sql -> sql.backfillResources(projectsRoot) }

    suspend fun canonicalIdentity(legacyTable: String, legacyId: String): ResourceIdentity? = transaction { sql ->
        sql.backfillResources(projectsRoot)
        identity(sql, legacyTable, legacyId)
    }

    suspend fun registerWorkspace(workspace: WorkspaceEntity): ResourceIdentity = transaction { sql ->
        val row = database.workspaceDao().register(workspace)
        sql.backfillResources(projectsRoot)
        checkNotNull(identity(sql, "workspaces", row.id)) { "工作区没有统一资源登记" }
    }

    suspend fun bindPrimary(sessionId: String, workspace: WorkspaceEntity): ResourceIdentity = transaction { sql ->
        check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
        val row = database.workspaceDao().register(workspace)
        sql.execSQL("UPDATE sessions SET workspace_id = ? WHERE id = ?", arrayOf(row.id, sessionId))
        sql.backfillResources(projectsRoot)
        checkNotNull(identity(sql, "workspaces", row.id)) { "工作区没有统一资源登记" }
    }

    suspend fun attachWorkspace(sessionId: String, workspaceId: String, alias: String, readOnly: Boolean): ResourceIdentity {
        val mount = checkNotNull(mounts) { "统一登记未配置挂载管理器" }
            .attachRegisteredWorkspace(sessionId, workspaceId, alias, readOnly) { entry ->
                transaction { sql ->
                    check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
                    database.externalMountDao().insert(entry)
                    sql.backfillResources(projectsRoot)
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
        sql.backfillResources(projectsRoot)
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
