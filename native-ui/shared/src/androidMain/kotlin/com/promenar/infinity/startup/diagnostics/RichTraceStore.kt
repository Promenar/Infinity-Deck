package com.promenar.infinity.startup.diagnostics

import android.database.Cursor
import android.os.OperationCanceledException
import androidx.sqlite.db.SimpleSQLiteQuery
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.story.context.toDiceLogItem
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** 仅在导出快照事务内调用。SQL 先限制单列大小，避免把巨型字段复制到 CursorWindow。 */
internal class RichTraceStore(
    private val db: InfinityDatabase,
    private val deadline: AdbTraceDeadline,
    private val theaterSessionId: String?,
    private val allowText: Boolean,
) {
    private val messageTable = if (theaterSessionId == null) "messages" else "trace_messages"
    private val resultMessageId = if (theaterSessionId == null) "l.result_message_id" else
        "CASE WHEN l.result_message_id IN (SELECT id FROM trace_messages) THEN l.result_message_id END"
    private val visibleLedgerOwner = if (theaterSessionId == null) "" else
        " AND l.assistant_message_id IN (SELECT id FROM trace_messages)"

    fun messageIds(session: String): List<String> =
        query("SELECT id FROM $messageTable WHERE session_id = ?", session) { getString(0) }

    fun upperBound(session: String): Pair<String, Long>? = query(
        "SELECT id, created_at FROM $messageTable WHERE session_id = ? ORDER BY created_at DESC, rowid DESC LIMIT 1",
        session,
    ) { getString(0) to getLong(1) }.singleOrNull()

    fun page(session: String, before: String?, limit: Int): List<MessageEntity> = read(
        """m.session_id = ? AND (? IS NULL OR (m.created_at, m.rowid) <
            (SELECT created_at, rowid FROM $messageTable WHERE session_id = ? AND id = ?))
            ORDER BY m.created_at DESC, m.rowid DESC LIMIT ?""",
        session, before, session, before, limit,
    )

    fun message(session: String, id: String): MessageEntity? =
        read("m.session_id = ? AND m.id = ?", session, id).singleOrNull()

    // 定向调用按会话原始顺序扫描助手索引，索引既包括消息声明，也包括仅写入账本的尝试。
    fun assistantBatch(session: String, after: String?, limit: Int): List<MessageEntity> = read(
        """m.session_id = ? AND m.role = 'assistant' AND
            (m.tool_calls IS NOT NULL OR m.execution_steps IS NOT NULL OR EXISTS (
                SELECT 1 FROM tool_execution_ledger l WHERE l.session_id = m.session_id AND l.assistant_message_id = m.id
            )) AND (? IS NULL OR (m.created_at, m.rowid) >
            (SELECT created_at, rowid FROM $messageTable WHERE session_id = ? AND id = ?))
            ORDER BY m.created_at, m.rowid LIMIT ?""",
        session, after, session, after, limit,
    )

    fun ledger(session: String, assistant: String): List<ToolExecutionLedgerEntity> = query(
        """SELECT tool_call_id, tool_name, runtime_tool_id, arguments_digest, definition_digest, requires_approval,
            status, $resultMessageId, ${bounded("error", "l")}, created_at, updated_at
            FROM tool_execution_ledger l WHERE session_id = ? AND assistant_message_id = ?$visibleLedgerOwner
            ORDER BY created_at, tool_call_id""",
        session, assistant,
    ) {
        ToolExecutionLedgerEntity(
            sessionId = session, assistantMessageId = assistant, toolCallId = getString(0), toolName = getString(1),
            runtimeToolId = getString(2), argumentsDigest = getString(3), definitionDigest = getString(4),
            requiresApproval = getInt(5) != 0, status = ToolLedgerStatus.valueOf(getString(6)),
            resultMessageId = getString(7), error = getString(8), createdAt = getLong(9), updatedAt = getLong(10),
        )
    }

    fun storyRoomLock(session: String): Boolean? = query(
        """SELECT r.spoiler_locked FROM story_rooms r JOIN sessions s ON s.id = r.session_id
            WHERE r.session_id = ? AND s.session_mode = 'theater' AND s.agent_id = '__theater__'""",
        session,
    ) { getInt(0) != 0 }.singleOrNull()

    fun storySnapshotRecords(session: String): List<JsonObject> {
        // 本地脱敏轨迹遵循既有渠道策略，受发行限制时连私密锚点元数据也不输出。
        if (theaterSessionId == null || !allowText) return emptyList()
        val room = query(
            """SELECT r.studio_session_id, r.active_scene_binding_id,
                (SELECT COUNT(*) FROM session_scene_assets s WHERE s.session_id = r.session_id),
                ${bounded("player_snapshot_json", "r")}
                FROM story_rooms r WHERE r.session_id = ?""", session,
        ) {
            val snapshotObj = traceJson(getString(3), deadline) as? JsonObject
            val roomConfigObj = snapshotObj?.get("roomConfig") as? JsonObject
            val participationMode = (roomConfigObj?.get("participationMode") as? JsonPrimitive)?.content ?: "ROLEPLAY"
            val narrativeStyle = (roomConfigObj?.get("narrativeStyle") as? JsonPrimitive)?.content ?: "RPG_DIALOGUE"
            val sceneCastCount = (roomConfigObj?.get("sceneCastMap") as? JsonObject)?.size ?: 0
            val extObj = roomConfigObj?.get("externalKnowledge") as? JsonObject
            val gmOnlyExternalCount = ((extObj?.get("gmOnlyDocumentIds") as? JsonArray)?.size ?: 0) +
                ((extObj?.get("gmOnlyFolderIds") as? JsonArray)?.size ?: 0)
            val hostCastProposalsEnabled = (roomConfigObj?.get("hostCastProposalsEnabled") as? JsonPrimitive)?.booleanOrNull ?: true
            buildJsonObject {
                put("event", "trace.story_room")
                put("sessionId", DiagnosticRedactor.correlationId(session))
                put("studioSessionId", getString(0)?.let(DiagnosticRedactor::correlationId))
                put("activeSceneBindingId", getString(1)?.let(DiagnosticRedactor::correlationId))
                put("boundSceneCount", getInt(2))
                put("participationMode", participationMode)
                put("narrativeStyle", narrativeStyle)
                put("sceneCastCount", sceneCastCount)
                put("gmOnlyExternalCount", gmOnlyExternalCount)
                put("hostCastProposalsEnabled", hostCastProposalsEnabled)
            }
        }
        val dice = query(
            """SELECT d.id, d.anchor_message_id, d.call_key, d.actor_kind, d.participant_id,
                ${bounded("input_json", "d")}, ${bounded("result_json", "d")}, d.visible_to_json, d.created_at,
                p.display_name FROM story_dice_rolls d JOIN active_story a ON a.id = d.anchor_message_id
                LEFT JOIN session_participants p ON p.id = d.participant_id AND p.session_id = d.session_id
                WHERE d.session_id = ? ORDER BY d.created_at DESC, d.id LIMIT 128""", session,
        ) {
            val roll = StoryDiceRollEntity(getString(0), session, getString(1), getString(2), getString(3), getString(4),
                getString(5), getString(6), getString(7), getLong(8))
            val item = roll.toDiceLogItem(getString(9) ?: if (roll.actorKind == "GM") "主持人" else "玩家")
            buildJsonObject {
                put("event", "trace.story_dice")
                put("id", DiagnosticRedactor.correlationId(item.id))
                put("anchorMessageId", DiagnosticRedactor.correlationId(item.anchorMessageId))
                put("actorName", item.actorName)
                put("isSecret", item.isSecret)
                put("reason", item.reason?.let(::JsonPrimitive) ?: JsonNull)
                put("expression", item.expression)
                put("total", item.total?.let(::JsonPrimitive) ?: JsonNull)
                put("dc", item.dc?.let(::JsonPrimitive) ?: JsonNull)
                put("skillValue", item.skillValue?.let(::JsonPrimitive) ?: JsonNull)
                put("outcome", item.outcome?.let(::JsonPrimitive) ?: JsonNull)
                put("createdAt", item.createdAt)
            }
        }
        val artifacts = query(
            """SELECT s.id, s.anchor_message_id, s.kind, ${bounded("payload_json", "s")}, s.created_at
                FROM story_artifacts s JOIN active_story a ON a.id = s.anchor_message_id
                WHERE s.session_id = ? AND s.kind IN ('CHAPTER_BOOKMARK', 'RELATION_SNAPSHOT', 'STAGE_MEDIA', 'MEDIA_SUGGESTION', 'CAST_PROPOSAL', 'CAST_ARCHIVE_EVENT')
                ORDER BY s.created_at DESC, s.id LIMIT 128""", session,
        ) {
            val kind = getString(2)
            val payload = traceJson(getString(3), deadline) as? JsonObject
            buildJsonObject {
                put("event", when (kind) {
                    "CHAPTER_BOOKMARK" -> "trace.chapter_bookmark"
                    "RELATION_SNAPSHOT" -> "trace.relation_snapshot"
                    "STAGE_MEDIA" -> "trace.stage_media"
                    "CAST_PROPOSAL" -> "trace.cast_proposal"
                    "CAST_ARCHIVE_EVENT" -> "trace.cast_archive_event"
                    else -> "trace.media_suggestion"
                })
                put("id", DiagnosticRedactor.correlationId(getString(0)))
                put("anchorMessageId", DiagnosticRedactor.correlationId(getString(1)))
                put("createdAt", getLong(4))
                if (payload != null) DiagnosticRedactor.storyArtifactFields(kind, payload).forEach { (key, value) -> put(key, value) }
                else put("truncatedReason", "invalid_or_large_payload")
            }
        }
        val safeAnchors = snapshotSafeAnchors(session)
        val anchored = (dice + artifacts).filter { row ->
            (row["anchorMessageId"] as? JsonPrimitive)?.content in safeAnchors
        }.map { row ->
            val cleaned = RichTraceRedaction(AdbRedactionBudget.DETAIL, deadline).structure(row) as JsonObject
            // 明暗标识由后端计算且仅为布尔值，不放宽通用凭据字段清洗。
            if (row["event"] == JsonPrimitive("trace.story_dice")) {
                JsonObject(cleaned + ("isSecret" to JsonPrimitive(row["isSecret"] == JsonPrimitive(true))))
            } else cleaned
        }
        return room + anchored
    }

    private fun snapshotSafeAnchors(session: String): Set<String> = query(
        """SELECT m.id, m.name, m.role, m.tool_call_id, m.tool_calls IS NOT NULL, m.execution_steps IS NOT NULL,
            EXISTS (SELECT 1 FROM tool_execution_ledger l WHERE l.session_id = m.session_id AND l.assistant_message_id = m.id)
            FROM messages m JOIN active_story a ON a.id = m.id WHERE m.session_id = ?""", session,
    ) {
        val id = getString(0)
        val safe = !isSecretTraceTool(getString(1)) && !id.startsWith("secret_result_") && getString(2) != "tool" &&
            getString(3) == null && getInt(4) == 0 && getInt(5) == 0 && getInt(6) == 0
        DiagnosticRedactor.correlationId(id) to safe
    }.filter { it.second }.mapTo(hashSetOf()) { it.first }

    fun explicitReceipt(session: String, owner: String, call: String, id: String): MessageEntity? = read(
        """m.session_id = ? AND m.id = ? AND m.role = 'tool' AND m.tool_call_id = ?
            AND (m.parent_message_id IS NULL OR m.parent_message_id = ?)
            AND (m.created_at, m.rowid) >
                (SELECT created_at, rowid FROM $messageTable WHERE session_id = m.session_id AND id = ?)""",
        session, id, call, owner, owner,
    ).singleOrNull()

    fun hasOtherPossibleOwner(session: String, receipt: String, owner: String, call: String): Boolean = withCursor(
        """SELECT ${bounded("tool_calls")}, ${bounded("execution_steps")}, EXISTS (
                SELECT 1 FROM tool_execution_ledger l WHERE l.session_id = m.session_id
                    AND l.assistant_message_id = m.id AND l.tool_call_id = ?
            ) AS ledger_match
            FROM $messageTable m WHERE m.session_id = ? AND m.role = 'assistant' AND m.id != ?
            AND (m.created_at, m.rowid) < (SELECT created_at, rowid FROM $messageTable WHERE session_id = m.session_id AND id = ?)
            AND (m.tool_calls IS NOT NULL OR m.execution_steps IS NOT NULL OR ledger_match)""",
        arrayOf(call, session, owner, receipt),
    ) { cursor ->
        while (cursor.moveToNext()) {
            deadline.check()
            if (cursor.getInt(2) != 0 || mayDeclare(cursor.getString(0), "id", call) ||
                mayDeclare(cursor.getString(1), "toolCallId", call)
            ) return@withCursor true
        }
        false
    }

    private fun mayDeclare(source: String?, key: String, call: String): Boolean {
        if (source.isNullOrBlank()) return false
        val entries = traceJson(source, deadline) as? JsonArray ?: return true
        return entries.any { element ->
            val row = element as? JsonObject ?: return true
            val id = row[key]
            when {
                id is JsonPrimitive && id.isString -> id.content.isBlank() || id.content == call
                // 步骤可不对应调用。调用声明缺少 ID 时无法证明它与回执无关。
                (id == null || id === JsonNull) && key == "toolCallId" -> false
                else -> true
            }
        }
    }

    // 即使本地轨迹不展示某个认领者，账本中的认领也必须参与歧义判定。
    fun receiptOwners(session: String, receipt: MessageEntity): List<String> = query(
        """SELECT assistant_message_id FROM tool_execution_ledger l
            WHERE session_id = ? AND tool_call_id = ? AND result_message_id = ?
            ${if (allowText) "" else visibleLedgerOwner} LIMIT 2""",
        session, receipt.toolCallId, receipt.id,
    ) { getString(0) }

    fun precedingAssistant(session: String, receipt: String): String? = query(
        """SELECT CASE WHEN role = 'assistant' THEN id END FROM $messageTable WHERE session_id = ? AND role != 'tool' AND
            (created_at, rowid) < (SELECT created_at, rowid FROM $messageTable WHERE session_id = ? AND id = ?)
            ORDER BY created_at DESC, rowid DESC LIMIT 1""",
        session, session, receipt,
    ) { getString(0) }.singleOrNull()

    fun receipts(session: String, owner: String, call: String, parentLinked: Boolean): List<MessageEntity> {
        val relation = if (parentLinked) {
            "m.parent_message_id = ?"
        } else {
            """m.parent_message_id IS NULL AND ? = (SELECT a.id FROM $messageTable a
                WHERE a.session_id = m.session_id AND a.role != 'tool'
                AND (a.created_at, a.rowid) < (m.created_at, m.rowid)
                ORDER BY a.created_at DESC, a.rowid DESC LIMIT 1)"""
        }
        return read(
            """m.session_id = ? AND m.role = 'tool' AND m.tool_call_id = ? AND $relation
                AND (m.created_at, m.rowid) >
                    (SELECT created_at, rowid FROM $messageTable WHERE session_id = m.session_id AND id = ?)
                AND NOT EXISTS (SELECT 1 FROM tool_execution_ledger l WHERE l.session_id = m.session_id
                    AND l.tool_call_id = m.tool_call_id AND l.result_message_id = m.id
                    AND l.assistant_message_id != ?)
                ORDER BY m.created_at, m.rowid LIMIT 2""",
            session, call, owner, owner, owner,
        )
    }

    // 本地回执关联保留实际父节点。若该节点未进入轨迹，关联查询会将回执判为未核实。
    private val parentMessageId = if (theaterSessionId == null || allowText) "m.parent_message_id" else
        "CASE WHEN m.parent_message_id IN (SELECT id FROM trace_messages) THEN m.parent_message_id END"
    private val reasoning = if (theaterSessionId == null || allowText) bounded("reasoning") else "NULL"
    private val theaterTurnContext = if (theaterSessionId == null) "NULL" else bounded("turn_context")
    private val theaterAudience = if (theaterSessionId != null && allowText) bounded("visible_to_json") else "NULL"

    private fun read(where: String, vararg args: Any?): List<MessageEntity> = query(
        """SELECT m.id, m.session_id, m.role, ${bounded("content")}, m.model_id, $reasoning,
            ${bounded("execution_steps")}, ${bounded("tool_calls")}, m.tool_call_id, $parentMessageId,
            m.name, m.is_error, m.created_at, m.story_author_kind, $theaterTurnContext, $theaterAudience,
            CASE WHEN m.role = 'user' THEN ${bounded("files")} END
            FROM $messageTable m WHERE $where""",
        *args,
    ) {
        MessageEntity(
            id = getString(0), sessionId = getString(1), role = getString(2), content = getString(3),
            modelId = getString(4), reasoning = getString(5), executionSteps = getString(6), toolCalls = getString(7),
            toolCallId = getString(8), parentMessageId = getString(9), name = getString(10), isError = getInt(11),
            createdAt = getLong(12), storyAuthorKind = getString(13), turnContext = getString(14), visibleToJson = getString(15),
            files = getString(16),
        )
    }

    private fun <T> query(sql: String, vararg args: Any?, row: Cursor.() -> T): List<T> =
        withCursor(sql, args) { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    deadline.check()
                    add(cursor.row())
                }
            }
        }

    private fun <T> withCursor(sql: String, args: Array<out Any?>, read: (Cursor) -> T): T {
        deadline.check()
        return try {
            val query = if (theaterSessionId == null) SimpleSQLiteQuery(sql, args)
                else SimpleSQLiteQuery(
                    THEATER_MESSAGES + sql, arrayOf(theaterSessionId, theaterSessionId, theaterSessionId, allowText, *args),
                )
            db.query(query, deadline.cancellation).use(read)
        } catch (_: OperationCanceledException) {
            throw AdbTraceTimeout()
        }
    }

    private fun bounded(column: String, table: String = "m"): String =
        "CASE WHEN length(CAST($table.$column AS BLOB)) > $ADB_TRACE_SOURCE_BYTES THEN '$ADB_TRACE_SOURCE_OMITTED' ELSE $table.$column END"
}

// 仅查询活跃分支的非空消息。受发行限制时只返回公开消息，递归仍沿私聊节点查找祖先。
// 状态快照和角色摘要不进入消息查询，相关运维记录由结构化事件提供。
private const val THEATER_MESSAGES = """
    WITH RECURSIVE active_story(id) AS (
        SELECT active_head_message_id FROM story_rooms WHERE session_id = ? AND active_head_message_id IS NOT NULL
        UNION
        SELECT m.parent_message_id FROM messages m JOIN active_story a ON a.id = m.id
        WHERE m.session_id = ? AND m.parent_message_id IS NOT NULL
    ), trace_messages AS (
        SELECT m.rowid AS rowid, m.* FROM messages m JOIN active_story a ON a.id = m.id
        WHERE m.session_id = ? AND (? OR m.visible_to_json IS NULL) AND trim(m.content) != ''
    )
"""
