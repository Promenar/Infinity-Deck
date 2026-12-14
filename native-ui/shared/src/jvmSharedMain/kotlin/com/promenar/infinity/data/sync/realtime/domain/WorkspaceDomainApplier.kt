package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import java.security.MessageDigest
import kotlinx.serialization.json.*

internal val workspaceTable = SyncTable("workspaces", listOf("id"), fields("id:s kind:s display_name:s location:s created_at:i"))
private val externalWorkspaceKinds = setOf(WorkspaceEntity.KIND_SHARED, WorkspaceEntity.KIND_LINUX_HOME)

internal fun workspacePayload(row: JsonObject): JsonObject = buildJsonObject {
    put("workspaceId", row.getValue("id"))
    put("kind", row.getValue("kind"))
    put("displayName", row.getValue("displayName"))
    put("createdAt", row.getValue("createdAt"))
    put("portableLocation", if (row["kind"].textValue() in externalWorkspaceKinds) JsonNull else row.getValue("location"))
}

internal fun digestHex(bytes: ByteArray): String =
    bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }

private fun unboundWorkspaceLocation(kind: String, id: String): String {
    val placeholder = "/.infinity-unbound-remote/$id"
    if (kind == WorkspaceEntity.KIND_SHARED) return placeholder
    // Linux 工作区需要合法容器根目录和环境代次，零代次永远无法匹配真实环境。
    return "/home$placeholder#nx1:00000000-0000-0000-0000-000000000000|${"0".repeat(64)}"
}

internal fun isUnboundWorkspacePath(path: String) =
    path.startsWith("/.infinity-unbound-remote/") || path.startsWith("/home/.infinity-unbound-remote/")

internal fun workspaceConflictLocation(id: String, attempt: Int): String =
    workspaceConflictPrefix(id) + attempt

internal fun workspaceConflictPrefix(id: String): String =
    "sync-" + digestHex(MessageDigest.getInstance("SHA-256").digest(id.encodeToByteArray())) + "-"

class WorkspaceDomainApplier : DomainApplier {
    override val domain = SyncDomain.WORKSPACE

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        require(safeWorkspaceId(mutation.entityId) && mutation.recordKey == "meta") { "工作区记录键无效" }
        if (mutation.deletedAtMs != null) return
        val row = mutation.json().objectValue()
        row.requireKeys("workspaceId", "kind", "displayName", "createdAt", "portableLocation")
        val kind = row["kind"].requiredText()
        val location = row["portableLocation"].textValue()
        require(row["workspaceId"].requiredText() == mutation.entityId &&
            when (kind) {
                in externalWorkspaceKinds -> location == null
                WorkspaceEntity.KIND_PROJECT, "branch_shared" -> location != null &&
                    WorkspaceEntity.isValidLocation(kind, location) && location != "." && location != ".."
                else -> false
            }) { "工作区位置不符合可移植格式" }
        row["displayName"].requiredText()
        row["createdAt"].integerValue()
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        if (mutation.isCapturedLocalWrite()) return MergeResult.MERGED
        val db = tx.database
        val id = mutation.entityId
        if (mutation.deletedAtMs != null) {
            workspaceTable.delete(db, id)
            return MergeResult.MERGED
        }
        val value = mutation.json().objectValue()
        val kind = value["kind"].requiredText()
        val location = value["portableLocation"].textValue()
        val current = workspaceTable.read(db, id)
        if (current != null && (kind in externalWorkspaceKinds || current["kind"].textValue() in externalWorkspaceKinds)) {
            db.executeBoundSql("UPDATE workspaces SET display_name = ? WHERE id = ?", arrayOf(value["displayName"].requiredText(), id))
        } else {
            val target = if (location != null) chooseLocation(db, id, kind, location)
                else unboundWorkspaceLocation(kind, id)
            workspaceTable.upsert(db, JsonObject(mapOf(
                "id" to JsonPrimitive(id), "kind" to JsonPrimitive(kind), "location" to JsonPrimitive(target),
                "displayName" to value.getValue("displayName"), "createdAt" to value.getValue("createdAt"),
            )))
        }
        return MergeResult.MERGED
    }

    private suspend fun chooseLocation(db: InfinityDatabase, id: String, kind: String, location: String): String {
        val occupied = occupants(db, kind, location, id) ?: return location
        if (occupied < id) return freeLocation(db, id, kind)
        db.executeBoundSql("UPDATE workspaces SET location = ? WHERE id = ?", arrayOf(freeLocation(db, occupied, kind), occupied))
        return location
    }

    private suspend fun freeLocation(db: InfinityDatabase, id: String, kind: String): String {
        var attempt = 0
        while (true) {
            val fallback = workspaceConflictLocation(id, attempt++)
            if (occupants(db, kind, fallback, id) == null) return fallback
        }
    }

    private suspend fun occupants(db: InfinityDatabase, kind: String, location: String, id: String): String? =
        db.withReadSql("SELECT id FROM workspaces WHERE kind = ? AND location = ? AND id <> ?", arrayOf(kind, location, id)) {
            if (it.step()) it.getString(0) else null
        }
}

class LocalWorkspaceBindingStore(private val database: InfinityDatabase) {
    suspend fun read(sessionId: String): SessionLocalWorkspaceBindingEntity? =
        database.realtimeSyncDao().workspaceBinding(sessionId)

    suspend fun put(binding: SessionLocalWorkspaceBindingEntity) {
        require(binding.localPath.isNotBlank() && !isUnboundWorkspacePath(binding.localPath)) { "本机工作区绑定路径无效" }
        database.realtimeSyncDao().putWorkspaceBinding(binding)
    }

    suspend fun remove(sessionId: String) = database.realtimeSyncDao().deleteWorkspaceBinding(sessionId)

    suspend fun initializeExisting() = database.runInDatabaseTransaction {
        database.executeBoundSql(
            """INSERT OR IGNORE INTO session_local_workspace_bindings (session_id, workspace_id, local_path, updated_at_ms)
               SELECT s.id, s.workspace_id, COALESCE(NULLIF(s.workspace_path, ''), w.location), s.updated_at
               FROM sessions s LEFT JOIN workspaces w ON s.workspace_id = w.id AND w.kind IN ('shared', 'linux_home')
               WHERE COALESCE(NULLIF(s.workspace_path, ''), w.location) IS NOT NULL
                 AND COALESCE(NULLIF(s.workspace_path, ''), w.location) NOT LIKE '/.infinity-unbound-remote/%'
                 AND COALESCE(NULLIF(s.workspace_path, ''), w.location) NOT LIKE '/home/.infinity-unbound-remote/%'""",
        )
    }
}
