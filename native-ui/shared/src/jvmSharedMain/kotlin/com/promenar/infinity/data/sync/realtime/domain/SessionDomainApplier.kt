package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.isInPlatformDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.repository.ASYNC_PAIR_PREFIX
import com.promenar.infinity.data.repository.InteractiveInputReconciler
import com.promenar.infinity.data.session.RoomSessionDeletionTransaction
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.domain.secret.SecretIoLimits
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

internal val sessionTable = SyncTable("sessions", listOf("id"), fields("""
    id:s agent_id:s created_at:i title:s last_message:s? time:s? unread:i model_id:s?
    custom_prompt:s? is_pinned:i execution_mode:s loop_status:s rag_options:s? inference_params:s?
    active_mcp_server_ids:s? active_skill_ids:s? workspace_id:s? run_mode:s?
    parent_session_id:s? branch_plan_json:s? parent_session_deleted:b session_mode:s? updated_at:i
    pending_intervention:s? approval_request:s? stats:s? options:s?
"""))
internal const val LEGACY_SESSION_ROOT_COLUMN = "workspace_root_uuid"
internal const val LEGACY_SESSION_ROOT_PROPERTY = "workspaceRootUuid"
private val legacySessionRootField = fields("$LEGACY_SESSION_ROOT_COLUMN:s?").single()

internal val sessionMetaColumns = setOf("agentId", "createdAt")
internal val sessionFields = sessionTable.fields.filterNot { it.column == "id" || it.name in sessionMetaColumns }
internal val transientLoopStatuses = setOf("running", "streaming")
internal fun defaultSessionField(field: SyncField, createdAt: JsonElement): JsonElement = when (field.column) {
    "title" -> JsonPrimitive("")
    "unread", "is_pinned" -> JsonPrimitive(0)
    "execution_mode" -> JsonPrimitive("semi")
    "loop_status" -> JsonPrimitive("idle")
    "updated_at" -> createdAt
    "parent_session_deleted" -> JsonPrimitive(false)
    else -> JsonNull
}

internal fun normalizeSessionField(column: String, value: JsonElement): JsonElement =
    if (column == "loop_status" && value.textValue() in transientLoopStatuses) JsonPrimitive("idle") else value

private val localPathField = Regex("(?i)(?:workspace_?path|worktree_?directory|local_?path|absolute_?path)")
private val absolutePath = Regex("^(?:/|\\\\|[A-Za-z]:[/\\\\]|file:)", RegexOption.IGNORE_CASE)

internal fun checkEmbeddedPaths(value: JsonElement) {
    when (value) {
        is JsonObject -> value.forEach { (key, item) ->
            if (localPathField.matches(key) || key in setOf("path", "fromPath", "avatarPath", "avatar_path")) {
                val path = item.textValue()
                require(path == null || !absolutePath.containsMatchIn(path)) { "同步载荷包含本机绝对路径" }
            }
            checkEmbeddedPaths(item)
        }
        is JsonArray -> value.forEach(::checkEmbeddedPaths)
        else -> Unit
    }
}

private val messagePathFields = listOf("files", "legacyAttachments", "userImages", "images", "citations", "executionSteps", "toolResults")
private val portableVirtualRoots = listOf("/home/session/", "/media/", "/session/", "/workspace/", "/mnt/")

/** 同步投影保留工具正文与调用锚点，只转换已知虚拟路径并移除无法携带的本机路径元数据。 */
internal fun projectMessagePaths(row: JsonObject): JsonObject {
    fun project(value: JsonElement, field: String? = null): JsonElement? {
        return when (value) {
            is JsonArray -> JsonArray(value.mapNotNull { item ->
                project(item) ?: if (field == "userImageReferences") JsonNull else null
            })
            is JsonObject -> {
                val result = linkedMapOf<String, JsonElement>()
                for ((key, item) in value) {
                    if (localPathField.matches(key) || key in setOf("path", "fromPath", "avatarPath", "avatar_path")) {
                        val path = (item as? JsonPrimitive)?.takeIf { it.isString }?.content
                        if (item != JsonNull && path == null) {
                            if (key == "path") return null
                            continue
                        }
                        if (path != null && absolutePath.containsMatchIn(path)) {
                            val relative = path.removePrefix("/")
                            if (key in setOf("path", "fromPath") && portableVirtualRoots.any { path.startsWith(it) } &&
                                portablePath(relative) && relative.none(Char::isISOControl)) {
                                result[key] = JsonPrimitive(relative)
                            } else if (key == "path") {
                                // 必填路径无法映射时舍弃该条引用，外层工具步骤/消息仍可复制。
                                return null
                            }
                            continue
                        }
                    }
                    val projected = project(item, key)
                    if (projected != null) {
                        result[key] = projected
                    }
                }
                JsonObject(result)
            }
            else -> value
        }
    }
    return JsonObject(row.mapValues { (key, value) ->
        if (key !in messagePathFields) value else {
            val raw = value.textValue()
            val parsed = raw?.let { runCatching { syncJson.parseToJsonElement(it) }.getOrNull() }
            if (parsed == null) value else {
                val projected = project(parsed)
                when {
                    projected == null -> JsonNull
                    projected == parsed -> value
                    else -> JsonPrimitive(projected.toString())
                }
            }
        }
    })
}

class SessionDomainApplier : DomainApplier {
    override val domain = SyncDomain.SESSION
    private val parentFields = setOf("parent_session_id", "parent_session_deleted")

    private suspend fun InfinityDatabase.isDeletedParent(value: JsonElement?): Boolean =
        value.textValue()?.let { hasSyncTombstone(SyncDomain.SESSION, it, ENTITY_DELETE) } == true

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        if (mutation.deletedAtMs != null) {
            require(mutation.recordKey == ENTITY_DELETE) { "会话删除须使用实体墓碑" }
        } else if (mutation.recordKey == ENTITY_META) {
            val meta = mutation.json().objectValue()
            meta[LEGACY_SESSION_ROOT_PROPERTY]?.let { validateField(legacySessionRootField, it) }
            sessionTable.validate(meta.withoutLegacySessionRoot(), complete = false)
            require(meta["id"].textValue()?.let { it == mutation.entityId } != false) { "会话基础记录标识不一致" }
            meta["agentId"].requiredText()
            meta["createdAt"].integerValue()
            for (field in sessionFields) meta[field.name]?.let { validateField(field, it) }
        } else {
            val compatibleField = if (mutation.recordKey == LEGACY_SESSION_ROOT_COLUMN) legacySessionRootField
                else field(mutation.recordKey)
            validateField(compatibleField, mutation.json())
        }
    }

    private fun validateField(field: SyncField, value: JsonElement) {
        field.bind(value)
        if (field.column in setOf("workspace_id", LEGACY_SESSION_ROOT_COLUMN)) {
            require(value.textValue()?.let { !absolutePath.containsMatchIn(it) } != false) { "会话工作区标识包含本机路径" }
        }
        if (field.column in setOf("branch_plan_json", "approval_request", "options", "pending_intervention")) {
            value.textValue()?.let { runCatching { syncJson.parseToJsonElement(it) }.getOrNull()?.let(::checkEmbeddedPaths) }
        }
    }

    private fun field(key: String) = requireNotNull(sessionFields.firstOrNull { it.column == key }) { "会话字段不允许同步" }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        val db = tx.database
        val id = mutation.entityId
        if (mutation.deletedAtMs != null) {
            db.realtimeSyncDao().deleteWorkspaceBinding(id)
            db.executeBoundSql("DELETE FROM sync_story_commit_nodes WHERE room_id = ?", arrayOf(id))
            db.discardSyncProjection(SyncDomain.STORY_TURN, id)
            if (!mutation.isCapturedLocalWrite()) {
                db.discardSyncProjection(SyncDomain.MESSAGE, id)
                db.discardLedgerProjections(id)
                db.discardRoomProjections(id)
                RoomSessionDeletionTransaction(db).deleteRemoteInTransaction(id)
            }
            db.dropEntityFields(mutation)
            db.retargetDependencies(sessionDependency(id), recordDependency(domain, id, ENTITY_DELETE))
            return MergeResult.MERGED
        }
        if (mutation.recordKey == LEGACY_SESSION_ROOT_COLUMN) return MergeResult.IDEMPOTENT_NOOP
        if (mutation.isCapturedLocalWrite()) return MergeResult.MERGED
        if (db.blockedByEntityDeletion(mutation)) return MergeResult.IDEMPOTENT_NOOP

        if (mutation.recordKey == ENTITY_META) {
            val meta = mutation.json().objectValue()
            if (db.sessionPresent(id)) {
                db.executeBoundSql("UPDATE sessions SET agent_id = ?, created_at = ? WHERE id = ?",
                    arrayOf(meta["agentId"].requiredText(), meta["createdAt"].integerValue(), id))
            } else {
                val columns = sessionFields.associate { field ->
                    val incoming = meta[field.name] ?: defaultSessionField(field, meta.getValue("createdAt"))
                    val projected = if (field.column == "workspace_id") {
                        val kind = incoming.textValue()?.let { db.workspaceKind(it) }
                        if (kind in portableWorkspaceKinds) incoming else JsonNull
                    } else normalizeSessionField(field.column, incoming)
                    field.name to projected
                }
                val staleParent = db.isDeletedParent(columns["parentSessionId"])
                val detached = columns["parentSessionDeleted"] == JsonPrimitive(true) || staleParent
                val values = if (detached) columns + mapOf(
                    "parentSessionId" to JsonNull, "parentSessionDeleted" to JsonPrimitive(true),
                ) else columns
                sessionTable.upsert(db, JsonObject(meta.withoutLegacySessionRoot() + values + ("id" to JsonPrimitive(id))))
            }
        } else {
            if (!db.sessionPresent(id)) return db.awaitDependency(mutation, sessionDependency(id))
            val field = field(mutation.recordKey)
            val incoming = mutation.json()
            if (field.column == "parent_session_id" && db.isDeletedParent(incoming) ||
                field.column == "parent_session_deleted" && incoming == JsonPrimitive(true)) {
                db.executeBoundSql(
                    "UPDATE sessions SET parent_session_id = NULL, parent_session_deleted = 1 WHERE id = ?",
                    arrayOf(id),
                )
                return if (field.column == "parent_session_deleted") MergeResult.MERGED else MergeResult.IDEMPOTENT_NOOP
            }
            if (field.column in parentFields && sessionTable.read(db, id)?.get("parentSessionDeleted") == JsonPrimitive(true)) {
                return MergeResult.IDEMPOTENT_NOOP
            }
            val normalized = if (field.column == "workspace_id") {
                val reference = incoming.textValue()
                val kind = reference?.let { db.workspaceKind(it) }
                if (reference != null && kind == null) {
                    // 新端的项目登记可能晚到，旧端的外部目录 ID 则不会覆盖本机空间。
                    return db.awaitDependency(mutation, recordDependency(SyncDomain.WORKSPACE, reference, "meta"))
                }
                val portable = if (kind in portableWorkspaceKinds) incoming else JsonNull
                val local = db.realtimeSyncDao().workspaceBinding(id)?.workspaceId
                val current = sessionTable.read(db, id)?.get("workspaceId").textValue()
                if (portable == JsonNull && (db.hasLocalExternalWorkspace(local) || db.hasLocalExternalWorkspace(current))) {
                    return MergeResult.MERGED
                }
                if (portable != JsonNull) {
                    db.executeBoundSql(
                        "UPDATE session_local_workspace_bindings SET workspace_id = NULL WHERE session_id = ? AND workspace_id IS NOT NULL",
                        arrayOf(id),
                    )
                }
                portable
            } else normalizeSessionField(field.column, incoming)
            val value = field.bind(normalized)
            db.executeBoundSql("UPDATE sessions SET ${field.column} = ? WHERE id = ?", arrayOf(value, id))
        }
        return MergeResult.MERGED
    }
}

internal fun JsonObject.withoutLegacySessionRoot() =
    if (LEGACY_SESSION_ROOT_PROPERTY in this) JsonObject(this - LEGACY_SESSION_ROOT_PROPERTY) else this

/** 过滤存量账本和旧端载荷，保留其余字段及原始同步版本。 */
internal fun Mutation.withoutLegacySessionRoot(): Mutation? {
    if (domain != SyncDomain.SESSION || lane != SyncLane.DATA) return this
    if (recordKey == LEGACY_SESSION_ROOT_COLUMN) return null
    if (recordKey != ENTITY_META || deletedAtMs != null) return this
    val meta = json().objectValue()
    val portable = meta.withoutLegacySessionRoot()
    return if (portable === meta) this else copy(payload = portable.toString().encodeToByteArray())
}

internal fun sessionDependency(id: String) = recordDependency(SyncDomain.SESSION, id, ENTITY_META)
internal fun messageDependency(session: String, message: String) = recordDependency(SyncDomain.MESSAGE, session, message)
internal suspend fun InfinityDatabase.sessionPresent(id: String) = exists("SELECT 1 FROM sessions WHERE id = ?", id)
internal suspend fun InfinityDatabase.messagePresent(session: String, id: String) =
    exists("SELECT 1 FROM messages WHERE session_id = ? AND id = ?", session, id)

internal suspend fun InfinityDatabase.committedMessagePresent(session: String, id: String): Boolean =
    exists(
        "SELECT 1 FROM messages WHERE session_id = ? AND id = ? AND (status IS NULL OR status NOT IN ('pending', 'streaming', 'generating'))",
        session, id,
    )

internal val messageTable = SyncTable("messages", listOf("id"), fields("""
    id:s session_id:s role:s content:s model_id:s? status:s? reasoning:s? thought_signature:s?
    images:s? tokens:s? citations:s? rag_references:s? kg_paths:s? rag_metadata:s?
    execution_steps:s? tool_calls:s? pending_approval_tool_ids:s? tool_call_id:s?
    parent_message_id:s? name:s? planning_task:s? is_archived:i tool_results:s? files:s?
    legacy_attachments:s? user_images:s? quotes:s? is_error:i error_message:s? created_at:i
    turn_context:s? request_instruction:s? story_author_kind:s? story_participant_id:s? visible_to_json:s?
"""))
internal val unfinishedMessageStatuses = setOf("streaming", "pending", "generating")
private val messageLocalFields = arrayOf("layoutHeight", "vectorizationStatus", "ragProgress", "ragReferencesLoading")
private val messageSourceFields = listOf("content", "role", "name", "quotes", "files", "userImages", "toolCallId", "toolCalls", "createdAt")

internal fun normalizeMessage(obj: JsonObject, sessionId: String, messageId: String): JsonObject {
    require(obj["sessionId"].requiredText() == sessionId && obj["id"].requiredText() == messageId &&
        obj["parentMessageId"].textValue() != messageId && obj["status"].textValue() !in unfinishedMessageStatuses) {
        "消息标识无效或消息尚未提交"
    }
    require(obj["layoutHeight"].let { it == null || it == JsonNull }) { "消息禁止同步本机布局高度" }
    val row = obj.without(*messageLocalFields)
    messageTable.validate(row, complete = false)
    row["role"].requiredText()
    row["content"].requiredText()
    row["createdAt"].integerValue()
    for (key in messagePathFields) {
        row[key].textValue()?.let { runCatching { syncJson.parseToJsonElement(it) }.getOrNull()?.let(::checkEmbeddedPaths) }
    }
    return row
}

internal suspend fun InfinityDatabase.missingMessageDependency(row: JsonObject, storyParent: Boolean = false): String? {
    val sessionId = row["sessionId"].requiredText()
    if (!sessionPresent(sessionId)) return sessionDependency(sessionId)
    val participant = row["storyParticipantId"].textValue()
    if (participant != null && !exists("SELECT 1 FROM session_participants WHERE session_id = ? AND id = ?", sessionId, participant)) {
        require(!exists("SELECT 1 FROM session_participants WHERE id = ?", participant)) { "消息引用其他房间的参与者" }
        return recordDependency(SyncDomain.STORY_CATALOG, "participant:$participant", "body")
    }
    val parent = row["parentMessageId"].textValue()
    if (parent != null && !committedMessagePresent(sessionId, parent)) {
        require(!exists("SELECT 1 FROM messages WHERE id = ?", parent)) { "消息父节点归属不同会话" }
        return recordDependency(if (storyParent) SyncDomain.STORY_TURN else SyncDomain.MESSAGE,
            sessionId, if (storyParent) "commit:$parent" else parent)
    }
    return null
}

internal suspend fun InfinityDatabase.mergeMessage(row: JsonObject): JsonObject {
    val id = row["id"].requiredText()
    val existing = messageTable.read(this, id)
    var merged = row
    if (existing != null) {
        require(existing["sessionId"] == row["sessionId"]) { "消息标识已被其他会话占用" }
        if (existing["status"].textValue() !in unfinishedMessageStatuses) {
            require(existing["parentMessageId"].textValue() == row["parentMessageId"].textValue()) {
                "已提交消息的父节点不可改变"
            }
        }
        val sourceChanged = messageSourceFields.any { field -> field in row && row[field] != existing[field] }
        if (sourceChanged) {
            val sessionId = row["sessionId"].requiredText()
            if (messageDao().invalidateContextSummaryForMessages(sessionId, listOf(id))) {
                merged = row.withValue("isArchived", JsonPrimitive(0))
            }
            vectorDao().deleteConversationVectorsForMessage(sessionId, id)
        }
    }
    messageTable.upsert(this, merged)
    return merged
}

class MessageDomainApplier : DomainApplier {
    override val domain = SyncDomain.MESSAGE

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        if (mutation.deletedAtMs == null) normalizeMessage(mutation.json().objectValue(), mutation.entityId, mutation.recordKey)
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        val db = tx.database
        val deletedAt = mutation.deletedAtMs
        if (deletedAt != null) {
            val descendants = db.withReadSql(
                """WITH RECURSIVE descendants(id) AS (
                   SELECT id FROM messages WHERE session_id = ? AND id = ?
                   UNION SELECT m.id FROM messages m JOIN descendants d ON m.parent_message_id = d.id WHERE m.session_id = ?
                   ) SELECT id FROM descendants""", arrayOf(mutation.entityId, mutation.recordKey, mutation.entityId),
            ) { rows -> buildList { while (rows.step()) add(rows.getString(0)) } }
            db.messageDao().invalidateContextSummaryForMessages(mutation.entityId, descendants)
            val rooms = db.storyRoomDao()
            val room = rooms.getRoom(mutation.entityId)
            if (room != null && room.activeHeadMessageId in descendants) {
                val tip = rooms.getMessage(mutation.entityId, mutation.recordKey)?.parentMessageId?.let { parentId ->
                    checkNotNull(rooms.getMessage(mutation.entityId, parentId))
                }
                StoryRunStore(db, StoryAccessPolicy(db)) { maxOf(room.updatedAt, deletedAt) }
                    .restoreCastAfterHeadRetreat(mutation.entityId, tip)
            }
            for (id in descendants.ifEmpty { listOf(mutation.recordKey) }) {
                if (id != mutation.recordKey) db.discardSyncProjection(SyncDomain.MESSAGE, mutation.entityId, id)
                db.discardSyncProjection(SyncDomain.STORY_TURN, mutation.entityId, "commit:$id")
                db.discardLedgerProjections(mutation.entityId, id)
            }
            db.executeBoundSql(
                """WITH RECURSIVE descendants(id) AS (
                   SELECT id FROM messages WHERE session_id = ? AND id = ?
                   UNION SELECT m.id FROM messages m JOIN descendants d ON m.parent_message_id = d.id WHERE m.session_id = ?
                   ) UPDATE story_rooms SET active_head_message_id = (SELECT parent_message_id FROM messages WHERE session_id = ? AND id = ?),
                   head_revision = head_revision + 1 WHERE session_id = ? AND active_head_message_id IN (SELECT id FROM descendants)""",
                arrayOf(mutation.entityId, mutation.recordKey, mutation.entityId, mutation.entityId, mutation.recordKey, mutation.entityId),
            )
            db.executeBoundSql(
                """DELETE FROM sync_story_commit_nodes WHERE commit_id IN (
                   WITH RECURSIVE descendants(id) AS (
                       SELECT id FROM messages WHERE session_id = ? AND id = ?
                       UNION SELECT m.id FROM messages m JOIN descendants d ON m.parent_message_id = d.id WHERE m.session_id = ?
                   ) SELECT id FROM descendants)""",
                arrayOf(mutation.entityId, mutation.recordKey, mutation.entityId),
            )
            db.executeBoundSql("DELETE FROM sync_story_commit_nodes WHERE room_id = ? AND commit_id = ?",
                arrayOf(mutation.entityId, mutation.recordKey))
            db.executeBoundSql("DELETE FROM messages WHERE session_id = ? AND id = ?", arrayOf(mutation.entityId, mutation.recordKey))
        } else if (!mutation.isCapturedLocalWrite()) {
            val row = normalizeMessage(mutation.json().objectValue(), mutation.entityId, mutation.recordKey)
            if (db.hasSyncTombstone(SyncDomain.SESSION, mutation.entityId, ENTITY_DELETE)) return MergeResult.IDEMPOTENT_NOOP
            val parent = row["parentMessageId"].textValue()
            if (parent != null && db.hasSyncTombstone(domain, mutation.entityId, parent) &&
                !db.messagePresent(mutation.entityId, parent)) return MergeResult.IDEMPOTENT_NOOP
            db.missingMessageDependency(row)?.let { return db.awaitDependency(mutation, it) }
            val merged = db.mergeMessage(row)
            val call = row["toolCallId"].textValue()
            if (row["role"].textValue() == "tool" && !call.isNullOrBlank() &&
                !mutation.recordKey.startsWith(ASYNC_PAIR_PREFIX) && (merged["isArchived"]?.integerValue() ?: 0L) == 0L &&
                db.exists(
                    """SELECT 1 FROM tool_execution_ledger WHERE session_id = ? AND tool_call_id = ?
                       AND status IN ('WAITING_INPUT', 'INPUT_ANSWERED')""",
                    mutation.entityId, call,
                )
            ) {
                val sessionUpdatedAt = db.sessionDao().getById(mutation.entityId)?.updatedAt ?: 0L
                val updatedAt = maxOf(row["createdAt"].integerValue(), sessionUpdatedAt)
                InteractiveInputReconciler(db) { updatedAt }
                    .reconcileInTransaction(setOf(mutation.entityId), preferredResultMessageId = mutation.recordKey)
            }
        }
        if (deletedAt == null) db.applyStoredRoomHead(mutation.entityId, mutation.recordKey)
        db.retargetDependencies(
            recordDependency(SyncDomain.STORY_TURN, mutation.entityId, "commit:${mutation.recordKey}"),
            messageDependency(mutation.entityId, mutation.recordKey),
        )
        return MergeResult.MERGED
    }
}

object ToolLedgerKey {
    fun encode(sessionId: String, assistantMessageId: String, toolCallId: String): String =
        listOf(sessionId, assistantMessageId, toolCallId).joinToString(".") {
            require(it.isNotBlank()) { "账本标识不能为空" }
            Base64.getUrlEncoder().withoutPadding().encodeToString(it.encodeToByteArray())
        }

    fun decode(key: String): Triple<String, String, String> {
        val parts = key.split('.')
        require(parts.size == 3) { "账本记录键无效" }
        val ids = runCatching { parts.map { Base64.getUrlDecoder().decode(it).decodeToString(throwOnInvalidSequence = true) } }
            .getOrElse { throw IllegalArgumentException("账本记录键编码无效") }
        require(encode(ids[0], ids[1], ids[2]) == key) { "账本记录键须使用规范编码" }
        return Triple(ids[0], ids[1], ids[2])
    }
}

internal val ledgerTable = SyncTable("tool_execution_ledger", listOf("session_id", "assistant_message_id", "tool_call_id"), fields("""
    session_id:s assistant_message_id:s tool_call_id:s tool_name:s runtime_tool_id:s arguments_digest:s
    definition_digest:s requires_approval:b status:s result_message_id:s? error:s? created_at:i updated_at:i
"""))
internal val terminalLedgerStatuses = setOf(
    ToolLedgerStatus.SUCCEEDED, ToolLedgerStatus.FAILED, ToolLedgerStatus.REJECTED,
    ToolLedgerStatus.CANCELLED, ToolLedgerStatus.TIMED_OUT,
).map { it.name }.toSet()
internal val interactiveLedgerStatuses = setOf("WAITING_INPUT", "INPUT_ANSWERED", "PENDING_APPROVAL")
internal val reconciledLedgerStatuses = terminalLedgerStatuses + interactiveLedgerStatuses

enum class ToolIntentKind { ANSWER, APPROVE, REJECT }

@Serializable
data class ToolLedgerIntent(
    val intentId: String,
    val requestRevision: Long,
    val actorDeviceId: String,
    val kind: ToolIntentKind,
    val answerPayloadJson: String? = null,
    val createdAt: Long,
)

private fun Mutation.intent(): ToolLedgerIntent = runCatching { syncJson.decodeFromJsonElement<ToolLedgerIntent>(json()) }
    .getOrElse { throw IllegalArgumentException("工具交互意图格式无效") }

internal fun ledgerPayload(row: JsonObject, owner: DeviceId, revision: Long) = JsonObject(row + mapOf(
    "ownerDeviceId" to JsonPrimitive(owner.value), "requestRevision" to JsonPrimitive(revision),
))

internal fun ledgerBody(value: JsonObject) = value.without("ownerDeviceId", "requestRevision")

class ToolLedgerDomainApplier : DomainApplier {
    override val domain = SyncDomain.TOOL_LEDGER

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        val (session, assistant, call) = ToolLedgerKey.decode(mutation.entityId)
        if (mutation.recordKey == "state") {
            if (mutation.deletedAtMs != null) return
            val obj = mutation.json().objectValue()
            require(obj["ownerDeviceId"].requiredText() == mutation.version.writerId.value &&
                obj["requestRevision"].integerValue() in 0 until Long.MAX_VALUE &&
                obj["sessionId"].textValue() == session && obj["assistantMessageId"].textValue() == assistant &&
                obj["toolCallId"].textValue() == call &&
                ToolLedgerStatus.entries.any { it.name == obj["status"].textValue() }) { "账本权威状态无效" }
            ledgerTable.validate(ledgerBody(obj))
        } else {
            require(mutation.recordKey.startsWith("intent:") && mutation.deletedAtMs == null) { "工具账本记录键无效" }
            val intent = mutation.intent()
            require(intent.intentId.isNotBlank() && mutation.recordKey == "intent:${intent.intentId}" &&
                intent.actorDeviceId == mutation.version.writerId.value && intent.requestRevision in 0 until Long.MAX_VALUE &&
                intent.createdAt >= 0 && (intent.kind == ToolIntentKind.ANSWER) == (intent.answerPayloadJson != null)) {
                "工具交互意图的身份、修订号或载荷无效"
            }
            intent.answerPayloadJson?.let { checkEmbeddedPaths(parseSyncJson(it.encodeToByteArray())) }
        }
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        val db = tx.database
        if (mutation.recordKey != "state") {
            val intent = mutation.intent()
            if (intent.kind == ToolIntentKind.ANSWER) {
                val state = db.ledgerState(mutation.entityId) ?: return db.awaitDependency(
                    mutation, recordDependency(domain, mutation.entityId, "state"),
                )
                require(state["toolName"].textValue() != SecretIoLimits.REQUEST_TOOL_NAME) {
                    "保密工具的答复不能经普通同步流写入"
                }
            }
            return MergeResult.MERGED
        }
        val (session, assistant, call) = ToolLedgerKey.decode(mutation.entityId)
        val existing = ledgerTable.read(db, session, assistant, call)
        val previous = db.ledgerState(mutation.entityId)
        val foreignOwner = previous != null && previous["ownerDeviceId"].requiredText() != mutation.version.writerId.value
        if (mutation.deletedAtMs != null) {
            if (foreignOwner) return MergeResult.IDEMPOTENT_NOOP
            ledgerTable.delete(db, session, assistant, call)
            return MergeResult.MERGED
        }
        val obj = mutation.json().objectValue()
        val status = obj["status"].requiredText()
        val oldStatus = previous?.get("status").textValue()
        val revision = obj["requestRevision"].integerValue()
        val oldRevision = previous?.get("requestRevision")?.integerValue() ?: 0L
        if (foreignOwner) {
            val terminalTakeover = oldStatus in interactiveLedgerStatuses && status in terminalLedgerStatuses
            val answeredTakeover = oldStatus == "WAITING_INPUT" && status == "INPUT_ANSWERED" && revision > oldRevision
            if (!terminalTakeover && !answeredTakeover) return MergeResult.IDEMPOTENT_NOOP
        } else if (revision < oldRevision) {
            return MergeResult.IDEMPOTENT_NOOP
        }
        if ((existing?.get("status").textValue() in terminalLedgerStatuses || oldStatus in terminalLedgerStatuses) &&
            status !in terminalLedgerStatuses) return MergeResult.IDEMPOTENT_NOOP
        if (mutation.isCapturedLocalWrite()) return MergeResult.MERGED
        if (db.hasSyncTombstone(SyncDomain.SESSION, session, ENTITY_DELETE) ||
            db.hasSyncTombstone(SyncDomain.MESSAGE, session, assistant) && !db.messagePresent(session, assistant)) {
            return MergeResult.IDEMPOTENT_NOOP
        }
        if (!db.sessionPresent(session)) return db.awaitDependency(mutation, sessionDependency(session))
        if (!db.committedMessagePresent(session, assistant)) return db.awaitDependency(mutation, messageDependency(session, assistant))
        ledgerTable.upsert(db, ledgerBody(obj))
        if (status in reconciledLedgerStatuses) {
            val storedTime = sessionTable.read(db, session)?.get("updatedAt")?.integerValue()
            InteractiveInputReconciler(db) { storedTime ?: obj["updatedAt"].integerValue() }.reconcileInTransaction(setOf(session))
        }
        return MergeResult.MERGED
    }
}

internal suspend fun InfinityDatabase.ledgerState(entity: String): JsonObject? =
    realtimeSyncDao().record(SyncLane.DATA.code, SyncDomain.TOOL_LEDGER.code, entity, "state")
        ?.let { parseSyncJson(it.payload).objectValue() }

data class ClaimedToolLedgerIntent(val intent: ToolLedgerIntent, val stateMutation: Mutation)

object ToolLedgerIntentClaimer {
    /** 调用方在同一个数据库写事务内认领、持久化答复并提交返回的权威状态。 */
    suspend fun claimNextIntentInTx(
        database: InfinityDatabase, localDeviceId: DeviceId, sessionId: String, assistantMessageId: String, toolCallId: String,
    ): ClaimedToolLedgerIntent? {
        check(database.isInPlatformDatabaseTransaction()) { "工具交互意图必须在写事务内认领" }
        val key = ToolLedgerKey.encode(sessionId, assistantMessageId, toolCallId)
        val state = database.ledgerState(key) ?: return null
        if (state["ownerDeviceId"].requiredText() != localDeviceId.value) return null
        val revision = state["requestRevision"].integerValue()
        val row = ledgerTable.read(database, sessionId, assistantMessageId, toolCallId) ?: return null
        val status = row["status"].requiredText()
        if (row["toolName"].textValue() == SecretIoLimits.REQUEST_TOOL_NAME || revision >= Long.MAX_VALUE - 1) return null
        val allowed = when (status) {
            "WAITING_INPUT" -> setOf(ToolIntentKind.ANSWER)
            "PENDING_APPROVAL" -> setOf(ToolIntentKind.APPROVE, ToolIntentKind.REJECT)
            else -> return null
        }
        val intent = database.withReadSql(
            """SELECT payload FROM sync_records WHERE lane = ? AND domain = ? AND entity_id = ?
               AND record_key LIKE 'intent:%' ORDER BY lamport, writer_id, writer_seq, record_key""",
            arrayOf(SyncLane.DATA.code, SyncDomain.TOOL_LEDGER.code, key),
        ) { rows ->
            var matching: ToolLedgerIntent? = null
            while (matching == null && rows.step()) {
                val candidate = syncJson.decodeFromJsonElement<ToolLedgerIntent>(parseSyncJson(rows.getBlob(0)))
                if (candidate.requestRevision == revision && candidate.kind in allowed) matching = candidate
            }
            matching
        } ?: return null
        val newStatus = when (intent.kind) {
            ToolIntentKind.ANSWER -> "INPUT_ANSWERED"
            ToolIntentKind.APPROVE -> "APPROVED"
            ToolIntentKind.REJECT -> "REJECTED"
        }
        val updatedAt = maxOf(row["updatedAt"].integerValue(), intent.createdAt)
        val next = row.withValue("status", JsonPrimitive(newStatus)).withValue("updatedAt", JsonPrimitive(updatedAt))
        ledgerTable.upsert(database, next)
        InteractiveInputReconciler(database) { updatedAt }.reconcileInTransaction(setOf(sessionId))
        return ClaimedToolLedgerIntent(intent, newMutation(
            localDeviceId, SyncDomain.TOOL_LEDGER, key, "state", ledgerPayload(next, localDeviceId, revision + 1),
            messageDependency(sessionId, assistantMessageId),
        ))
    }
}
