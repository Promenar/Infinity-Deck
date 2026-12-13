package com.promenar.infinity.data.files

import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.PendingResourceFileOperation
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

/** 持久化跨空间提交点，进程中断后可定位两端并避免盲目重删。 */
internal class ResourceFileOperations(private val database: InfinityDatabase) {
    suspend fun begin(
        type: String, source: FileRef, target: FileRef, sessionId: String? = null,
        payload: String = "{}", projectId: String? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        database.runInDatabaseTransaction {
            if (projectId != null) {
                applyProjectMoveGuards()
                val workspaces = database.workspaceDao()
                val workspace = workspaces.getById(projectId)
                if (workspace?.kind != "project" || workspaces.countSessionReferences(projectId) != 0 ||
                    workspaces.countAgentReferences(projectId) != 0 ||
                    database.externalMountDao().all().any { it.sourceType == "workspace" && it.sourceId == projectId }) {
                    throw com.promenar.infinity.domain.files.FileOpException(
                        com.promenar.infinity.domain.files.FileOpCode.CONFLICT, "项目无法独占，移动已取消",
                    )
                }
                if (database.withReadSql("""SELECT 1 FROM resource_file_ops WHERE op_type = 'move_project'
                    AND payload_json = ? LIMIT 1""", arrayOf(payload)) { it.step() }) {
                    throw com.promenar.infinity.domain.files.FileOpException(
                        com.promenar.infinity.domain.files.FileOpCode.CONFLICT, "此项目还有待恢复的移动操作",
                    )
                }
            }
            database.executeBoundSql("""INSERT INTO resource_file_ops
                (operation_id, op_type, phase, source_uri, target_uri, session_id, payload_json, updated_at)
                VALUES (?, ?, 'prepared', ?, ?, ?, ?, ?)""",
                arrayOf<Any?>(id, type, operationUri(source), operationUri(target), sessionId, payload, System.currentTimeMillis()))
        }
        return id
    }

    suspend fun phase(id: String, phase: String, payload: String? = null) = database.runInDatabaseTransaction {
        database.executeBoundSql("UPDATE resource_file_ops SET phase = ?, payload_json = COALESCE(?, payload_json), updated_at = ? WHERE operation_id = ?",
            arrayOf<Any?>(phase, payload, System.currentTimeMillis(), id))
    }

    suspend fun finish(id: String) = database.runInDatabaseTransaction {
        database.executeBoundSql("DELETE FROM resource_file_ops WHERE operation_id = ?", arrayOf(id))
    }

    suspend fun move(
        source: FileRef, target: FileRef, projectId: String? = null,
        action: suspend (suspend () -> Unit) -> Unit,
    ) {
        val payload = if (projectId == null) "{}" else buildJsonObject {
            put("workspaceIdHex", projectId.encodeToByteArray().joinToString("") { "%02x".format(it) })
        }.toString()
        val id = begin(if (projectId == null) "move" else "move_project", source, target, payload = payload, projectId = projectId)
        var cleanupStarted = false
        try {
            action {
                phase(id, "source_cleanup")
                cleanupStarted = true
            }
            withContext(NonCancellable) { finish(id) }
        } catch (failure: Throwable) {
            withContext(NonCancellable) {
                runCatching {
                    if (cleanupStarted || requiresRecovery(failure)) phase(id, "recovery_required") else finish(id)
                }.exceptionOrNull()?.let(failure::addSuppressed)
            }
            throw failure
        }
    }

    suspend fun isCommitted(id: String): Boolean = database.runInDatabaseTransaction {
        database.withReadSql("SELECT phase FROM resource_file_ops WHERE operation_id = ?", arrayOf(id)) {
            it.step() && it.getString(0) == "committed"
        }
    }

    suspend fun pending(): List<PendingResourceFileOperation> = withContext(kotlinx.coroutines.Dispatchers.IO) {
        database.withReadSql("""SELECT operation_id, op_type, phase, source_uri,
            target_uri, session_id, updated_at FROM resource_file_ops ORDER BY updated_at, operation_id""") { cursor ->
            buildList {
                while (cursor.step()) add(PendingResourceFileOperation(
                    cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                    cursor.getString(4), cursor.getNullableString(5), cursor.getLong(6),
                ))
            }
        }
    }

    private suspend fun applyProjectMoveGuards() {
        // 旧界面与新入口的所有 Room 写入都必须服从同一持久占用。
        for ((table, column) in listOf("sessions" to "workspace_id", "agents" to "default_workspace_id", "external_mounts" to "source_id")) {
            val guard = if (table == "external_mounts") "NEW.source_type = 'workspace' AND " else ""
            val changed = if (table == "external_mounts") "NEW.source_type IS NOT OLD.source_type OR " else ""
            for ((name, event, change) in listOf(
                Triple("insert", "INSERT", ""),
                Triple("update", "UPDATE", "($changed NEW.$column IS NOT OLD.$column) AND "),
            )) {
                database.executeBoundSql("""CREATE TRIGGER IF NOT EXISTS resource_project_move_${table}_$name
                    BEFORE $event ON $table
                    WHEN $guard $change EXISTS (
                        SELECT 1 FROM resource_file_ops WHERE op_type = 'move_project'
                        AND payload_json = '{"workspaceIdHex":"' || lower(hex(NEW.$column)) || '"}'
                    )
                    BEGIN SELECT RAISE(ABORT, '项目正在移动，无法新增引用'); END""")
            }
        }
    }

    private fun requiresRecovery(failure: Throwable): Boolean =
        (failure as? com.promenar.infinity.domain.storage.ExternalFolderException)?.code == "RECOVERY_REQUIRED" ||
            failure.suppressed.any(::requiresRecovery)

    private fun operationUri(ref: FileRef): String {
        val uri = when (val key = parseLocationId(ref.locationId)) {
            LocationKey.Library -> resourceUri(com.promenar.infinity.domain.files.ResourceScheme.KNOWLEDGE, "global", ref.path)
            is LocationKey.Session -> resourceUri(com.promenar.infinity.domain.files.ResourceScheme.SESSION, key.id, ref.path)
            is LocationKey.Workspace -> resourceUri(com.promenar.infinity.domain.files.ResourceScheme.PROJECT, key.id, ref.path)
            is LocationKey.External -> resourceUri(com.promenar.infinity.domain.files.ResourceScheme.PHONE, key.id, ref.path)
            LocationKey.LinuxHome -> linuxResourceUri("/root" + ref.path.takeUnless { it == "/" }.orEmpty())
            LocationKey.LinuxRoot -> linuxResourceUri(ref.path)
            LocationKey.UserSkills -> resourceUri(com.promenar.infinity.domain.files.ResourceScheme.SKILLS, "user", ref.path)
            else -> null
        }
        return uri?.let(com.promenar.infinity.domain.files.DefaultResourceUriCodec::format)
            ?: buildJsonObject { put("locationId", ref.locationId); put("path", ref.path) }.toString()
    }
}
