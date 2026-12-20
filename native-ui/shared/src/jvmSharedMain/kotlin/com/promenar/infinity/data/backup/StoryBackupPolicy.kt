package com.promenar.infinity.data.backup

import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.story.catalog.StorySceneManifest
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.storage.StoryVisibilityCodec
import com.promenar.infinity.data.story.storage.validateStoryAuthor
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object StoryBackupPolicy {
    const val FIRST_PORTABLE_VERSION = 22

    val studioTables = setOf("story_scene_assets", "session_scene_assets")
    val libraryTables = setOf("character_cards", "player_personas", "lorebooks", "lorebook_entries", "story_scene_assets")
    val roomTables = setOf(
        "session_participants", "story_rooms", "session_lorebooks", "story_lore_embeddings", "story_runs",
        "session_scene_assets", "story_turn_commits", "story_state_board_versions", "story_dice_rolls", "story_artifacts", "story_artifact_sources",
    )
    val tables = libraryTables + roomTables
    val sharedColumns = mapOf(
        "sessions" to setOf("session_mode"),
        "messages" to setOf("story_author_kind", "story_participant_id", "visible_to_json"),
    )

    /** 复制到房间的快照可独立存在。来源被替换时，按 SQLite 的 SET NULL 语义处理。 */
    data class SourceLink(val table: String, val key: String, val column: String, val library: String)
    val sourceLinks = listOf(
        SourceLink("session_participants", "id", "character_card_id", "character_cards"),
        SourceLink("session_participants", "id", "source_agent_id", "agents"),
        SourceLink("story_rooms", "session_id", "source_player_persona_id", "player_personas"),
        SourceLink("session_lorebooks", "id", "source_lorebook_id", "lorebooks"),
        SourceLink("story_scene_assets", "id", "linked_lorebook_id", "lorebooks"),
        SourceLink("session_scene_assets", "id", "source_scene_id", "story_scene_assets"),
        SourceLink("story_rooms", "session_id", "studio_session_id", "sessions"),
    )

    fun upgradeLegacy(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        if (tables.any { payload.rows(it).isNotEmpty() }) {
            throw BackupValidationException("历史便携备份不应包含剧场表记录")
        }
        val upgraded = payload.tables + tables.associateWith { emptyList() } +
            sharedColumns.mapValues { (table, columns) ->
                BackupDatabaseRows.map(payload.tables[table] ?: throw BackupValidationException("数据库 payload 缺少表: $table")) { row ->
                    JsonObject(columns.associateWith { JsonNull } + row)
                }
            }
        return payload.copy(tables = upgraded)
    }

    /** v22 便携格式在场景库引入前不含这两张表及房间引用列。 */
    fun upgradeStudio(payload: DatabaseBackupPayload): DatabaseBackupPayload = payload.copy(
        tables = payload.tables + studioTables.filterNot { it in payload.tables }.associateWith { emptyList() } +
            ("story_rooms" to BackupDatabaseRows.map(payload.rows("story_rooms")) { row ->
                JsonObject(mapOf("studio_session_id" to JsonNull, "active_scene_binding_id" to JsonNull) + row)
            }),
    )

    /** 同步中可能先看到房间再收到场景绑定。便携快照仅保留已经落地的活动引用。 */
    fun snapshotStudioReferences(payload: DatabaseBackupPayload): DatabaseBackupPayload {
        val owners = payload.rows("session_scene_assets").associate { id(it, "id") to id(it, "session_id") }
        val studios = payload.rows("sessions").filter { string(it, "session_mode") != THEATER_SESSION_MODE }
            .mapTo(hashSetOf()) { id(it, "id") }
        return payload.copy(tables = payload.tables + ("story_rooms" to BackupDatabaseRows.map(payload.rows("story_rooms")) { row ->
            val active = string(row, "active_scene_binding_id")
            val studio = string(row, "studio_session_id")
            var result = row
            if (active != null && owners[active] != id(row, "session_id")) result = clear(result, "active_scene_binding_id")
            if (studio != null && studio !in studios) result = clear(result, "studio_session_id")
            result
        }))
    }

    fun interruptImportedRuns(payload: DatabaseBackupPayload): DatabaseBackupPayload =
        payload.copy(tables = payload.tables + ("story_runs" to BackupDatabaseRows.map(payload.rows("story_runs")) { row ->
            if (string(row, "status") in terminalStatuses) clear(row, "active_slot", "owner_token")
            else JsonObject(clear(row, "active_slot", "owner_token") + mapOf(
                "status" to JsonPrimitive("CANCELLED"), "checkpoint_json" to JsonPrimitive("{}"),
            ))
        }))

    fun validate(payload: DatabaseBackupPayload) {
        val theaterSessions = payload.rows("sessions").mapNotNullTo(hashSetOf()) { row ->
            when (string(row, "session_mode")) {
                THEATER_SESSION_MODE -> id(row, "id")
                null, "single" -> null
                else -> throw BackupValidationException("会话模式 session_mode 无效")
            }
        }
        val rooms = payload.ids("story_rooms", "session_id")
        if (rooms != theaterSessions) throw BackupValidationException("剧场会话与房间不匹配")

        val participants = payload.rows("session_participants").groupBy { id(it, "session_id") }
            .mapValues { (_, rows) -> rows.associate { id(it, "id") to id(it, "kind") } }
        if (participants.keys.any { it !in rooms }) throw BackupValidationException("席位所属剧场房间不存在")
        val messages = mutableMapOf<String, String>()
        payload.rows("messages").forEach { row ->
            val session = id(row, "session_id")
            if (session in rooms) {
                val roomParticipants = participants[session].orEmpty()
                messages[id(row, "id")] = session
                validateAuthor(row, "story_author_kind", "story_participant_id", roomParticipants)
                validateVisibility(row, roomParticipants.keys)
            } else if (sharedColumns.getValue("messages").any { string(row, it) != null }) {
                throw BackupValidationException("普通会话包含剧场消息字段")
            }
        }

        val books = payload.ids("lorebooks", "id")
        payload.rows("lorebook_entries").forEach {
            if (id(it, "lorebook_id") !in books) throw BackupValidationException("世界书词条的来源不存在")
        }
        sourceLinks.forEach { link ->
            val sources = payload.ids(link.library, "id")
            payload.rows(link.table).forEach { row ->
                string(row, link.column)?.let {
                    if (it !in sources) throw BackupValidationException("${link.table} 的来源引用不存在")
                }
            }
        }
        for (table in studioTables) {
            payload.rows(table).forEach { row ->
                val manifest = string(row, "manifest_json")
                    ?: throw BackupValidationException("场景缺少图片清单")
                try {
                    storySnapshotJson.decodeFromString<StorySceneManifest>(manifest)
                } catch (error: IllegalArgumentException) {
                    throw BackupValidationException("场景图片清单无效", error)
                }
            }
        }
        val sceneBindings = roomOwners(payload, "session_scene_assets", rooms)
        payload.rows("story_rooms").forEach { row ->
            string(row, "studio_session_id")?.let {
                if (it in theaterSessions) throw BackupValidationException("画室不能绑定剧场会话")
            }
            string(row, "active_scene_binding_id")?.let {
                if (sceneBindings[it] != id(row, "session_id")) throw BackupValidationException("活动场景不存在或跨房间")
            }
            string(row, "active_head_message_id")?.let {
                if (messages[it] != id(row, "session_id")) throw BackupValidationException("剧场活动消息不存在或跨房间")
            }
        }
        val bindings = roomOwners(payload, "session_lorebooks", rooms)
        payload.rows("story_lore_embeddings").forEach {
            if (id(it, "binding_id") !in bindings) throw BackupValidationException("世界书向量的房间绑定不存在")
        }
        val runs = roomOwners(payload, "story_runs", rooms)
        payload.rows("story_turn_commits").forEach { row ->
            val session = requireMessage(row, "message_id", messages)
            string(row, "run_id")?.let {
                if (runs[it] != session) throw BackupValidationException("剧场提交的运行不存在或跨房间")
            }
        }
        payload.rows("story_state_board_versions").forEach { requireMessage(it, "anchor_message_id", messages) }
        payload.rows("story_dice_rolls").forEach { row ->
            val session = requireMessage(row, "anchor_message_id", messages)
            val roomParticipants = participants[session].orEmpty()
            validateAuthor(row, "actor_kind", "participant_id", roomParticipants)
            validateVisibility(row, roomParticipants.keys)
        }
        val artifacts = payload.rows("story_artifacts").associate { row ->
            val session = requireMessage(row, "anchor_message_id", messages)
            validateVisibility(row, participants[session].orEmpty().keys)
            id(row, "id") to session
        }
        payload.rows("story_artifact_sources").forEach { row ->
            val session = requireMessage(row, "message_id", messages)
            if (artifacts[id(row, "artifact_id")] != session) throw BackupValidationException("剧场资料的来源不存在或跨房间")
        }
    }

    private val terminalStatuses = setOf("COMPLETED", "SUCCEEDED", "FAILED", "CANCELLED", "INTERRUPTED", "ABORTED")

    private fun roomOwners(payload: DatabaseBackupPayload, table: String, rooms: Set<String>): Map<String, String> =
        payload.rows(table).associate { row ->
            val room = id(row, "session_id")
            if (room !in rooms) throw BackupValidationException("$table 所属剧场房间不存在")
            id(row, "id") to room
        }

    private fun requireMessage(row: JsonObject, column: String, messages: Map<String, String>): String {
        val room = id(row, "session_id")
        if (messages[id(row, column)] != room) throw BackupValidationException("剧场记录关联的消息不存在或跨房间")
        return room
    }

    private fun validateAuthor(row: JsonObject, kind: String, participant: String, roomParticipants: Map<String, String>) {
        val participantId = string(row, participant)
        try {
            validateStoryAuthor(string(row, kind), participantId, roomParticipants[participantId])
        } catch (error: IllegalArgumentException) {
            throw BackupValidationException("剧场作者的席位或类型无效", error)
        }
    }

    private fun validateVisibility(row: JsonObject, participantIds: Set<String>) {
        try {
            StoryVisibilityCodec.decode(string(row, "visible_to_json"), participantIds)
        } catch (error: IllegalArgumentException) {
            throw BackupValidationException("剧场记录的 visible_to_json 无效", error)
        }
    }

    private fun DatabaseBackupPayload.rows(table: String): List<JsonObject> = tables[table].orEmpty()
    private fun DatabaseBackupPayload.ids(table: String, key: String): Set<String> = rows(table).mapTo(hashSetOf()) { id(it, key) }
    private fun id(row: JsonObject, key: String): String =
        string(row, key)?.takeIf(String::isNotBlank) ?: throw BackupValidationException("剧场记录缺少 $key")
    private fun string(row: JsonObject, key: String) = BackupLayerPolicy.string(row, key)
    private fun clear(row: JsonObject, vararg keys: String) = BackupLayerPolicy.clear(row, *keys)
}
