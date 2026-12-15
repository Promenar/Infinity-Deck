package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.utils.InfinityLogger
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

internal val workspaceTable = SyncTable("workspaces", listOf("id"), fields("id:s kind:s display_name:s location:s created_at:i"))
internal val externalWorkspaceKinds = setOf(WorkspaceEntity.KIND_SHARED, WorkspaceEntity.KIND_LINUX_HOME)
internal val portableWorkspaceKinds = setOf(WorkspaceEntity.KIND_PROJECT, "branch_shared")

/** 识别存量账本中不可跨端移植的本机外部工作区变更（`shared` / `linux_home` 或 `portableLocation` 为空）。 */
internal fun Mutation.isLegacyExternalWorkspace(): Boolean {
    if (domain != SyncDomain.WORKSPACE || lane != SyncLane.DATA || deletedAtMs != null) return false
    val row = runCatching { json().objectValue() }.getOrNull() ?: return false
    val kind = row["kind"].textValue()
    return kind in externalWorkspaceKinds || row["portableLocation"] == JsonNull
}

/** 对外传输与播种前的统一可移植过滤：剥离旧会话私有根及本机外部工作区。 */
internal fun Mutation.toPortableOutbound(): Mutation? =
    if (isLegacyExternalWorkspace()) null else withoutLegacySessionRoot()

internal fun isSyncWorkspaceId(id: String): Boolean =
    safeWorkspaceId(id) || id.startsWith("branch-shared:") && safeWorkspaceId(id.removePrefix("branch-shared:"))

internal fun workspacePayload(row: JsonObject): JsonObject = buildJsonObject {
    put("workspaceId", row.getValue("id"))
    put("kind", row.getValue("kind"))
    put("displayName", row.getValue("displayName"))
    put("createdAt", row.getValue("createdAt"))
    put("portableLocation", if (row["kind"].textValue() in externalWorkspaceKinds) JsonNull else row.getValue("location"))
}

internal fun digestHex(bytes: ByteArray): String =
    bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }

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
        require(isSyncWorkspaceId(mutation.entityId) && mutation.recordKey == "meta") { "工作区记录键无效" }
        if (mutation.deletedAtMs != null) return
        val row = mutation.json().objectValue()
        row.requireKeys("workspaceId", "kind", "displayName", "createdAt", "portableLocation")
        val kind = row["kind"].requiredText()
        val location = row["portableLocation"].textValue()
        require(row["workspaceId"].requiredText() == mutation.entityId &&
            when (kind) {
                in externalWorkspaceKinds -> location == null
                in portableWorkspaceKinds -> location != null &&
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
        val currentKind = db.workspaceKind(id)
        if (currentKind in externalWorkspaceKinds) return MergeResult.IDEMPOTENT_NOOP
        if (mutation.deletedAtMs != null) {
            workspaceTable.delete(db, id)
            return MergeResult.MERGED
        }
        val value = mutation.json().objectValue()
        val kind = value["kind"].requiredText()
        if (kind in externalWorkspaceKinds) return MergeResult.IDEMPOTENT_NOOP
        val portableLocation = value["portableLocation"].textValue() ?: return MergeResult.IDEMPOTENT_NOOP
        // 这里只投影便携登记，缺失的项目目录在本机解析时按需创建。
        val location = chooseLocation(db, id, kind, portableLocation)
        workspaceTable.upsert(db, JsonObject(mapOf(
            "id" to JsonPrimitive(id), "kind" to JsonPrimitive(kind), "location" to JsonPrimitive(location),
            "displayName" to value.getValue("displayName"), "createdAt" to value.getValue("createdAt"),
        )))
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

internal suspend fun InfinityDatabase.workspaceKind(id: String): String? =
    withReadSql("SELECT kind FROM workspaces WHERE id = ?", arrayOf(id)) { row ->
        if (row.step()) row.getString(0) else null
    }

internal suspend fun InfinityDatabase.hasLocalExternalWorkspace(id: String?): Boolean {
    if (id == null) return false
    return withReadSql("SELECT kind, location FROM workspaces WHERE id = ?", arrayOf(id)) { row ->
        row.step() && row.getString(0) in externalWorkspaceKinds &&
            WorkspaceEntity.isValidLocation(row.getString(0), row.getString(1)) && !isUnboundWorkspacePath(row.getString(1))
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

    internal suspend fun create(session: Session, persist: suspend () -> Unit): Boolean =
        database.runInDatabaseTransaction {
            val isNew = database.sessionDao().getById(session.id) == null
            val workspace = session.workspaceId?.let { database.workspaceDao().getById(it) }
            persist()
            writeSelection(session.id, workspace)
            isNew
        }

    internal suspend fun switch(sessionId: String, target: WorkspaceEntity?, persist: suspend () -> Unit) =
        database.runInDatabaseTransaction {
            check(database.sessionDao().getById(sessionId) != null) { "会话不存在" }
            val workspace = target?.let {
                checkNotNull(database.workspaceDao().getById(it.id)) { "工作区登记已删除" }.also { current ->
                    check(current.kind == it.kind && current.location == it.location) { "工作区登记已变化" }
                }
            }
            writeSelection(sessionId, workspace)
            persist()
        }

    private suspend fun writeSelection(sessionId: String, workspace: WorkspaceEntity?) {
        if (workspace != null && workspace.kind in externalWorkspaceKinds) {
            put(SessionLocalWorkspaceBindingEntity(sessionId, workspace.id, workspace.location, System.currentTimeMillis()))
        } else {
            database.executeBoundSql(
                "UPDATE session_local_workspace_bindings SET workspace_id = NULL WHERE session_id = ? AND workspace_id IS NOT NULL",
                arrayOf(sessionId),
            )
        }
    }

    suspend fun initializeExisting() = database.runInDatabaseTransaction {
        database.executeBoundSql(
            """INSERT OR IGNORE INTO session_local_workspace_bindings (session_id, workspace_id, local_path, updated_at_ms)
               SELECT s.id, w.id, COALESCE(w.location, NULLIF(s.workspace_path, '')), s.updated_at
               FROM sessions s LEFT JOIN workspaces w ON s.workspace_id = w.id AND w.kind IN ('shared', 'linux_home')
               WHERE COALESCE(w.location, NULLIF(s.workspace_path, '')) IS NOT NULL
                 AND COALESCE(w.location, NULLIF(s.workspace_path, '')) NOT LIKE '/.infinity-unbound-remote/%'
                 AND COALESCE(w.location, NULLIF(s.workspace_path, '')) NOT LIKE '/home/.infinity-unbound-remote/%'""",
        )
    }
}

/** Android 与桌面以同一事务保存会话选择和本机外部工作区绑定。 */
internal class DeviceBoundSessionRepository(
    private val database: InfinityDatabase,
    private val bindings: LocalWorkspaceBindingStore,
    private val newSessionRunMode: () -> SessionRunMode = { SessionRunMode.BUILTIN },
    private val onSessionCreated: suspend (Session) -> Unit = {},
) : SessionRepository(database.sessionDao(), database.messageDao(), newSessionRunMode = newSessionRunMode, database = database) {
    override suspend fun create(session: Session) {
        val created = session.copy(runMode = session.runMode ?: newSessionRunMode())
        val isNew = bindings.create(created) { super.create(created) }
        // 自动挂载在提交后运行，避免持有数据库写锁等待挂载锁。
        if (isNew) try {
            onSessionCreated(created)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("[SessionRepository] 新会话创建回调失败", failure)
        }
    }

    override suspend fun updatePartial(id: String, updates: Map<String, Any?>) {
        if ("workspaceId" !in updates) return super.updatePartial(id, updates)
        val workspace = (updates["workspaceId"] as? String)?.let {
            checkNotNull(database.workspaceDao().getById(it)) { "工作区登记已删除" }
        }
        bindings.switch(id, workspace) { super.updatePartial(id, updates) }
    }
}
