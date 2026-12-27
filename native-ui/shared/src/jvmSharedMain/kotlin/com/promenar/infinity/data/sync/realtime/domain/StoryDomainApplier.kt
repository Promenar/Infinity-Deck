package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.story.catalog.STORY_PORTRAIT_EXTENSION
import com.promenar.infinity.data.story.catalog.StoryCastArchiveEventCodec
import com.promenar.infinity.data.story.catalog.StoryCastProposalCodec
import com.promenar.infinity.data.story.catalog.StoryStageMediaCodec
import com.promenar.infinity.data.story.catalog.StorySceneManifest
import com.promenar.infinity.data.story.catalog.StorySceneChangeEventCodec
import com.promenar.infinity.data.story.orchestration.STORY_SCENE_CHANGE_SCOPE
import com.promenar.infinity.data.story.orchestration.STORY_SCENE_CHANGE_ITEM
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionCodec
import com.promenar.infinity.data.story.orchestration.castArchiveItemKey
import com.promenar.infinity.data.story.agent.workspaceVirtualPath
import com.promenar.infinity.data.story.retrieval.ArtifactEnvelope
import com.promenar.infinity.data.story.storage.validateStoryAuthor
import com.promenar.infinity.data.sync.realtime.*
import com.promenar.infinity.data.sync.realtime.store.SyncStoryCommitNodeEntity
import kotlinx.serialization.json.*

internal data class StoryCatalogTable(val prefix: String, val table: SyncTable)

private fun catalog(prefix: String, name: String, spec: String, key: String = "id") =
    StoryCatalogTable(prefix, SyncTable(name, listOf(key), fields(spec)))

internal val storyCatalogTables = listOf(
    catalog("character", "character_cards", """
        id:s name:s description_short:s avatar_path:s? description:s personality:s scenario:s first_message:s
        alternate_greetings_json:s message_examples:s system_prompt:s post_history_instructions:s secret_notes:s
        tags_json:s model_id:s? sampling_json:s? speech_model_id:s? voice_id:s? raw_extensions_json:s raw_spec_json:s
        created_at:i updated_at:i
    """),
    catalog("persona", "player_personas", "id:s name:s avatar_path:s? description:s secret_notes:s default_slot:i? created_at:i updated_at:i"),
    catalog("lorebook", "lorebooks", """
        id:s name:s description:s scan_depth:i semantic_enabled:b semantic_token_budget:i
        raw_extensions_json:s raw_spec_json:s created_at:i updated_at:i
    """),
    catalog("lore_entry", "lorebook_entries", """
        id:s lorebook_id:s name:s content:s enabled:b constant:b selective:b secondary_logic:s primary_keys_json:s
        secondary_keys_json:s match_options_json:s scan_depth:i? priority:i insertion_order:i insertion_position:s
        visible_roles_json:s? raw_extensions_json:s raw_spec_json:s
    """),
    catalog("scene", "story_scene_assets", """
        id:s name:s description:s atmosphere:s tags_json:s linked_lorebook_id:s? manifest_json:s created_at:i updated_at:i
    """),
    catalog("room", "story_rooms", """
        session_id:s source_player_persona_id:s? player_avatar_path:s? player_snapshot_json:s perspective_mode:s
        spoiler_locked:b concluded_at:i? unlocked_at:i? scheduling_mode:s max_auto_replies:i allow_backstage_actions:b
        allow_self_state_write:b active_head_message_id:s? head_revision:i policy_revision:i created_at:i updated_at:i
        studio_session_id:s? active_scene_binding_id:s?
    """, "session_id"),
    catalog("participant", "session_participants", """
        id:s session_id:s kind:s character_card_id:s? source_agent_id:s? display_name:s avatar_path:s?
        character_snapshot_json:s secret_notes:s prompt_override:s? model_id:s? sampling_json:s? speech_model_id:s?
        voice_id:s? presence:s sort_index:i created_at:i updated_at:i
    """),
    catalog("session_scene", "session_scene_assets", """
        id:s session_id:s source_scene_id:s? name:s description:s atmosphere:s manifest_json:s sort_index:i created_at:i updated_at:i
    """),
    catalog("session_lorebook", "session_lorebooks", """
        id:s session_id:s source_lorebook_id:s? sort_index:i binding_revision:i book_snapshot_json:s
        entry_acl_map_json:s created_at:i updated_at:i
    """),
)

internal fun roomDependency(room: String) = recordDependency(SyncDomain.STORY_CATALOG, "room:$room", "body")

internal suspend fun InfinityDatabase.discardRoomProjections(room: String, includeParticipants: Boolean = true) {
    if (includeParticipants) {
        discardSyncProjection(SyncDomain.STORY_CATALOG, "room:$room")
        discardCatalogChildren("session_participants", "session_id", room, "participant")
    }
    discardCatalogChildren("session_lorebooks", "session_id", room, "session_lorebook")
    discardCatalogChildren("session_scene_assets", "session_id", room, "session_scene")
}

private suspend fun InfinityDatabase.discardCatalogChildren(table: String, column: String, id: String, prefix: String) {
    val ids = withReadSql("SELECT id FROM $table WHERE $column = ?", arrayOf(id)) { rows ->
        buildList { while (rows.step()) add(rows.getString(0)) }
    }
    for (child in ids) discardSyncProjection(SyncDomain.STORY_CATALOG, "$prefix:$child")
}

private data class CatalogRef(val table: String, val domain: SyncDomain, val prefix: String, val key: String)
private val optionalCatalogReferences = mapOf(
    "sourcePlayerPersonaId" to CatalogRef("player_personas", SyncDomain.STORY_CATALOG, "persona", "body"),
    "characterCardId" to CatalogRef("character_cards", SyncDomain.STORY_CATALOG, "character", "body"),
    "sourceAgentId" to CatalogRef("agents", SyncDomain.CONFIGURATION, "agent", "name"),
    "sourceLorebookId" to CatalogRef("lorebooks", SyncDomain.STORY_CATALOG, "lorebook", "body"),
    "linkedLorebookId" to CatalogRef("lorebooks", SyncDomain.STORY_CATALOG, "lorebook", "body"),
    "sourceSceneId" to CatalogRef("story_scene_assets", SyncDomain.STORY_CATALOG, "scene", "body"),
    "studioSessionId" to CatalogRef("sessions", SyncDomain.SESSION, "", ENTITY_META),
)

internal suspend fun InfinityDatabase.missingCatalogReference(field: String, ref: String): Boolean {
    val table = optionalCatalogReferences.getValue(field).table
    return !exists("SELECT 1 FROM $table WHERE id = ?", ref)
}

internal fun sanitizeCatalogPaths(row: JsonObject): JsonObject = JsonObject(row.mapValues { (key, value) ->
    when (key) {
        "avatarPath", "playerAvatarPath" -> if (value.textValue()?.let(::portablePath) == false) JsonNull else value
        "manifestJson" -> sanitizeEmbeddedPaths(value, sceneManifest = true)
        "playerSnapshotJson", "characterSnapshotJson", "rawSpecJson", "rawExtensionsJson" -> sanitizeEmbeddedPaths(value)
        else -> value
    }
})

private fun sanitizeEmbeddedPaths(value: JsonElement, sceneManifest: Boolean = false): JsonElement {
    fun asset(node: JsonElement): JsonElement? {
        val obj = node as? JsonObject ?: return node
        val path = obj["path"] as? JsonPrimitive
        if (path == null || !path.isString || !portablePath(path.content)) return null
        val poster = obj["posterPath"] as? JsonPrimitive
        return if (poster?.isString == true && !portablePath(poster.content)) obj.withValue("posterPath", JsonNull) else obj
    }

    fun manifest(node: JsonElement): JsonElement {
        val obj = node as? JsonObject ?: return node
        val originalDefault = obj["default"]
        val expressions = obj["expressions"] as? JsonObject
        val cleanDefault = originalDefault?.let(::asset) ?: JsonNull
        val cleanExpressions = expressions?.let { source ->
            JsonObject(source.mapNotNull { (key, item) -> asset(item)?.let { key to it } }.toMap())
        }
        val views = (obj["views"] as? JsonArray)?.let { entries ->
            JsonArray(entries.mapNotNull { item ->
                val slot = item as? JsonObject ?: return@mapNotNull null
                val source = slot["asset"] as? JsonObject ?: return@mapNotNull null
                asset(source)?.let { slot.withValue("asset", it) }
            })
        }
        return JsonObject(obj.toMutableMap().apply {
            if (views != null) put("views", views)
            if (originalDefault != null) put("default", cleanDefault)
            if (cleanExpressions != null) put("expressions", cleanExpressions)
        })
    }

    fun walk(node: JsonElement): JsonElement = when (node) {
        is JsonObject -> JsonObject(node.mapValues { (key, item) ->
            when {
                key == "portraitManifest" || key == STORY_PORTRAIT_EXTENSION -> manifest(item)
                key in setOf("avatarPath", "avatar_path", "playerAvatarPath", "portraitPath") &&
                    item is JsonPrimitive && item.isString && !portablePath(item.content) -> JsonNull
                else -> walk(item)
            }
        })
        is JsonArray -> JsonArray(node.map(::walk))
        else -> node
    }
    val raw = value.textValue() ?: return value
    val parsed = runCatching { syncJson.parseToJsonElement(raw) }.getOrNull()
        ?: return if (sceneManifest) JsonPrimitive("{}") else value
    if (sceneManifest && parsed !is JsonObject) return JsonPrimitive("{}")
    val sanitized = if (sceneManifest) manifest(parsed) else walk(parsed)
    return if (sanitized == parsed) value else JsonPrimitive(sanitized.toString())
}

class StoryCatalogDomainApplier : DomainApplier {
    override val domain = SyncDomain.STORY_CATALOG

    private fun spec(mutation: Mutation): StoryCatalogTable =
        requireNotNull(storyCatalogTables.firstOrNull { it.prefix == mutation.entityId.substringBefore(':') }) {
            "未知的剧场目录实体"
        }

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        val spec = spec(mutation)
        val id = mutation.entityId.substringAfter(':', "")
        require(id.isNotBlank()) { "剧场目录标识缺失" }
        if (mutation.deletedAtMs != null) {
            require(mutation.recordKey == ENTITY_DELETE) { "剧场目录删除须使用实体墓碑" }
            return
        }
        require(mutation.recordKey == "body") { "剧场目录记录键无效" }
        val row = mutation.json().objectValue()
        spec.table.validate(row, complete = false)
        require(row[if (spec.prefix == "room") "sessionId" else "id"].requiredText() == id) { "剧场目录标识不一致" }
        for (column in listOf("avatarPath", "playerAvatarPath")) requirePortablePath(row[column].textValue())
        require(sanitizeCatalogPaths(row) == row) { "剧场目录包含不可移植的媒体路径" }
        if (spec.prefix in setOf("scene", "session_scene")) {
            require(runCatching {
                storySnapshotJson.decodeFromString<StorySceneManifest>(row["manifestJson"].requiredText())
            }.isSuccess) { "场景图片清单无效" }
        }
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        val db = tx.database
        val spec = spec(mutation)
        val id = mutation.entityId.substringAfter(':')
        if (mutation.deletedAtMs != null) {
            if (spec.prefix == "room") {
                db.discardRoomProjections(id, includeParticipants = false)
                db.discardSyncProjection(SyncDomain.STORY_TURN, id)
            }
            if (spec.prefix == "session_scene") {
                db.executeBoundSql("UPDATE story_rooms SET active_scene_binding_id = NULL WHERE active_scene_binding_id = ?", arrayOf(id))
            }
            if (spec.prefix == "lorebook") db.discardCatalogChildren("lorebook_entries", "lorebook_id", id, "lore_entry")
            if (spec.prefix == "participant" && db.exists("SELECT 1 FROM messages WHERE story_participant_id = ?", id)) {
                // 历史作者依赖席位行。逻辑删除保留作者锚点并退席。
                val actor = spec.table.read(db, id)
                if (actor != null) {
                    val profile = parseSyncJson(actor["characterSnapshotJson"].requiredText().encodeToByteArray()).objectValue()
                        .withValue("retired", JsonPrimitive(true))
                    db.executeBoundSql(
                        "UPDATE session_participants SET presence = 'ABSENT', character_snapshot_json = ? WHERE id = ?",
                        arrayOf(profile.toString(), id),
                    )
                }
            } else if (!mutation.isCapturedLocalWrite()) {
                spec.table.delete(db, id)
            }
            if (spec.prefix == "room") db.executeBoundSql("DELETE FROM sync_story_commit_nodes WHERE room_id = ?", arrayOf(id))
            db.dropEntityFields(mutation)
            db.retargetDependencies(
                recordDependency(domain, mutation.entityId, "body"), recordDependency(domain, mutation.entityId, ENTITY_DELETE),
            )
            return MergeResult.MERGED
        }
        if (mutation.isCapturedLocalWrite()) return MergeResult.MERGED
        if (db.blockedByEntityDeletion(mutation)) return MergeResult.IDEMPOTENT_NOOP

        var row = mutation.json().objectValue()
        val session = row["sessionId"].textValue()
        when (spec.prefix) {
            "lore_entry" -> {
                val parent = row["lorebookId"].requiredText()
                if (db.hasSyncTombstone(domain, "lorebook:$parent", ENTITY_DELETE)) return MergeResult.IDEMPOTENT_NOOP
                if (!db.exists("SELECT 1 FROM lorebooks WHERE id = ?", parent)) {
                    return db.awaitDependency(mutation, recordDependency(domain, "lorebook:$parent", "body"))
                }
            }
            "room", "participant" -> {
                requireNotNull(session) { "剧场目录缺少会话标识" }
                if (db.hasSyncTombstone(SyncDomain.SESSION, session, ENTITY_DELETE)) return MergeResult.IDEMPOTENT_NOOP
                if (!db.sessionPresent(session)) return db.awaitDependency(mutation, sessionDependency(session))
            }
            "session_lorebook", "session_scene" -> {
                requireNotNull(session) { "房间绑定缺少房间标识" }
                if (db.hasSyncTombstone(domain, "room:$session", ENTITY_DELETE)) return MergeResult.IDEMPOTENT_NOOP
                if (!db.roomPresent(session)) return db.awaitDependency(mutation, roomDependency(session))
            }
        }
        // 可选外键可以缺席于已删除的来源。快照数据仍能独立使用。
        for ((field, target) in optionalCatalogReferences) {
            val ref = row[field].textValue() ?: continue
            if (db.missingCatalogReference(field, ref)) {
                val entity = if (target.prefix.isEmpty()) ref else "${target.prefix}:$ref"
                if (!db.hasSyncTombstone(target.domain, entity, ENTITY_DELETE)) {
                    return db.awaitDependency(mutation, recordDependency(target.domain, entity, target.key))
                }
                row = row.withValue(field, JsonNull)
            }
        }
        if (spec.prefix == "room") {
            val activeScene = row["activeSceneBindingId"].textValue()
            if (activeScene != null && (
                    db.hasSyncTombstone(domain, "session_scene:$activeScene", ENTITY_DELETE) ||
                        db.exists("SELECT 1 FROM session_scene_assets WHERE id = ? AND session_id != ?", activeScene, id)
                    )) {
                row = row.withValue("activeSceneBindingId", JsonNull)
            }
            val studioId = row["studioSessionId"].textValue()
            if (studioId != null && db.exists("SELECT 1 FROM sessions WHERE id = ? AND session_mode = 'theater'", studioId)) {
                row = row.withValue("studioSessionId", JsonNull)
            }
            val existing = spec.table.read(db, id)
            val candidate = row["activeHeadMessageId"].textValue()
            val acceptHead = roomHeadAtLeastAsNew(row, existing) &&
                (candidate == null || db.committedMessagePresent(id, candidate))
            if (!acceptHead) {
                row = row.withValue("activeHeadMessageId", existing?.get("activeHeadMessageId") ?: JsonNull)
                    .withValue("headRevision", existing?.get("headRevision") ?: JsonPrimitive(0))
            }
            // 保留较新的本机时间戳，避免晚到的旧目录影响同修订号的头指针选择。
            if (existing != null && existing["updatedAt"].integerValue() > row["updatedAt"].integerValue()) {
                row = row.withValue("updatedAt", existing.getValue("updatedAt"))
            }
        }
        spec.table.upsert(db, row)
        if (spec.prefix == "session_scene" && session != null) {
            // 活动引用可能先于绑定抵达。绑定到达后清除不属于该房间的引用。
            db.executeBoundSql(
                "UPDATE story_rooms SET active_scene_binding_id = NULL WHERE active_scene_binding_id = ? AND session_id != ?",
                arrayOf(id, session),
            )
        }
        return MergeResult.MERGED
    }

}

internal fun roomHeadAtLeastAsNew(candidate: JsonObject, current: JsonObject?): Boolean {
    val revision = candidate["headRevision"]?.integerValue() ?: 0L
    val currentRevision = current?.get("headRevision")?.integerValue() ?: 0L
    return revision > currentRevision || revision == currentRevision &&
        candidate["updatedAt"].integerValue() >= (current?.get("updatedAt")?.integerValue() ?: 0L)
}

private suspend fun InfinityDatabase.storedRoomHead(room: String) =
    realtimeSyncDao().record(SyncLane.DATA.code, SyncDomain.STORY_CATALOG.code, "room:$room", "body")

/** 房间记录可先于其活动消息到达。同步记录保留完整权威头，消息落地后补齐业务投影。 */
internal suspend fun InfinityDatabase.applyStoredRoomHead(room: String, arrivedMessage: String) {
    val record = storedRoomHead(room) ?: return
    val target = parseSyncJson(record.payload).objectValue()
    if (target["activeHeadMessageId"].textValue() != arrivedMessage ||
        !committedMessagePresent(room, arrivedMessage)) return
    val current = storyRoomDao().getRoom(room) ?: return
    val revision = target["headRevision"]?.integerValue() ?: 0L
    val updatedAt = target["updatedAt"].integerValue()
    if (revision < current.headRevision || revision == current.headRevision && updatedAt < current.updatedAt) return
    if (current.activeHeadMessageId == arrivedMessage && current.headRevision == revision) return
    executeBoundSql(
        "UPDATE story_rooms SET active_head_message_id = ?, head_revision = ?, updated_at = MAX(updated_at, ?) WHERE session_id = ?",
        arrayOf(arrivedMessage, revision, updatedAt, room),
    )
}

internal suspend fun InfinityDatabase.roomPresent(room: String) = exists("SELECT 1 FROM story_rooms WHERE session_id = ?", room)

internal val turnTable = SyncTable("story_turn_commits", listOf("message_id"), fields(
    "message_id:s session_id:s step_index:i? speech_model_id:s? voice_id:s? created_at:i",
))
internal val boardTable = SyncTable("story_state_board_versions", listOf("id"), fields(
    "id:s session_id:s anchor_message_id:s source:s snapshot_json:s created_at:i",
))
internal val diceTable = SyncTable("story_dice_rolls", listOf("id"), fields(
    "id:s session_id:s anchor_message_id:s call_key:s actor_kind:s participant_id:s? input_json:s result_json:s visible_to_json:s? created_at:i",
))
internal val artifactTable = SyncTable("story_artifacts", listOf("id"), fields(
    "id:s session_id:s anchor_message_id:s kind:s scope_key:s item_key:s visible_to_json:s? payload_json:s created_at:i",
))

private data class StoryTurn(
    val id: String,
    val room: String,
    val logicalTurn: String,
    val parent: String?,
    val message: JsonObject,
    val turn: JsonObject?,
    val board: JsonObject?,
    val dice: List<JsonObject>,
    val artifacts: List<JsonObject>,
)

private fun Mutation.storyTurn(): StoryTurn {
    val body = json().objectValue()
    body.requireKeys("commitId", "roomId", "logicalTurnId", "parentCommitId", "message", "turnCommit", "stateBoardVersion", "diceRolls", "artifacts")
    val commit = body["commitId"].requiredText()
    val room = body["roomId"].requiredText()
    val logical = body["logicalTurnId"].requiredText()
    val parent = body["parentCommitId"].textValue()
    require(room == entityId && recordKey == "commit:$commit" && commit.isNotBlank() && logical.isNotBlank()) { "回合提交标识无效" }

    fun anchor(row: JsonObject, key: String): JsonObject = row.also {
        require(it["sessionId"].requiredText() == room && it[key].requiredText() == commit) { "回合附属记录锚点不匹配" }
    }

    fun rows(key: String): List<JsonObject> = (body[key] as? JsonArray)
        ?.map { anchor(it.objectValue(), "anchorMessageId") } ?: throw IllegalArgumentException("回合附属记录须为数组")

    val message = normalizeMessage(body.getValue("message").objectValue(), room, commit)
    require(message["parentMessageId"].textValue() == parent) { "回合提交的父节点不一致" }
    val turn = body["turnCommit"]?.takeUnless { it == JsonNull }?.let {
        anchor(it.objectValue(), "messageId").without("runId").also { turnTable.validate(it, complete = false) }
    }
    val board = body["stateBoardVersion"]?.takeUnless { it == JsonNull }?.let {
        anchor(it.objectValue(), "anchorMessageId").also { boardTable.validate(it, complete = false) }
    }
    val dice = rows("diceRolls").onEach { diceTable.validate(it, complete = false) }
    val artifacts = rows("artifacts").map { it.without("embedding", "embeddingModelKey") }
        .onEach { row ->
            artifactTable.validate(row, complete = false)
            when (row["kind"].textValue()) {
                "STAGE_MEDIA" -> {
                    val payload = requireNotNull(StoryStageMediaCodec.decode(row["payloadJson"].requiredText())) { "舞台媒体载荷无效" }
                    require(payload.id == row["itemKey"].textValue()) { "舞台媒体标识不一致" }
                    payload.mediaPath?.let(::workspaceVirtualPath)
                    payload.posterPath?.let(::workspaceVirtualPath)
                }
                "MEDIA_SUGGESTION" -> {
                    val payload = requireNotNull(StoryMediaSuggestionCodec.decode(row["payloadJson"].requiredText())) { "主持人建议载荷无效" }
                    require(payload.id == row["itemKey"].textValue()) { "主持人建议标识不一致" }
                }
                "CAST_PROPOSAL" -> {
                    val payload = requireNotNull(StoryCastProposalCodec.decode(row["payloadJson"].requiredText())) { "角色变动提案载荷无效" }
                    require(payload.id == row["itemKey"].textValue()) { "角色变动提案标识不一致" }
                }
                "SCENE_CHANGE_EVENT" -> {
                    requireNotNull(StorySceneChangeEventCodec.decode(row["payloadJson"].requiredText())) { "换景事件载荷无效" }
                    require(row["scopeKey"].textValue() == STORY_SCENE_CHANGE_SCOPE &&
                        row["itemKey"].textValue() == STORY_SCENE_CHANGE_ITEM && row["visibleToJson"].textValue() == null) {
                        "换景事件锚点类型或可见性不一致"
                    }
                }
                "CAST_ARCHIVE_EVENT" -> {
                    val payload = requireNotNull(StoryCastArchiveEventCodec.decode(row["payloadJson"].requiredText())) { "角色退场归档载荷无效" }
                    require(castArchiveItemKey(payload.participantId) == row["itemKey"].textValue()) { "角色退场归档标识不一致" }
                }
            }
        }
    require(dice.map { it["callKey"].requiredText() }.distinct().size == dice.size &&
        artifacts.map { Triple(it["kind"], it["scopeKey"], it["itemKey"]) }.distinct().size == artifacts.size) {
        "回合包包含重复的附属记录"
    }
    return StoryTurn(commit, room, logical, parent, message, turn, board, dice, artifacts)
}

class StoryTurnDomainApplier : DomainApplier {
    override val domain = SyncDomain.STORY_TURN

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        require(mutation.deletedAtMs == null) { "回合提交为不可变记录，删除请使用消息墓碑" }
        mutation.storyTurn()
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        val db = tx.database
        val value = mutation.storyTurn()
        val commitKey = recordDependency(domain, value.room, mutation.recordKey)
        val messageKey = messageDependency(value.room, value.id)
        if (mutation.isCapturedLocalWrite()) {
            indexStoryCommit(db, mutation)
            db.retargetDependencies(messageKey, commitKey)
            return MergeResult.MERGED
        }
        if (db.hasSyncTombstone(SyncDomain.MESSAGE, value.room, value.id) ||
            db.hasSyncTombstone(SyncDomain.STORY_CATALOG, "room:${value.room}", ENTITY_DELETE) ||
            db.hasSyncTombstone(SyncDomain.SESSION, value.room, ENTITY_DELETE) ||
            value.parent?.let { db.hasSyncTombstone(SyncDomain.MESSAGE, value.room, it) && !db.messagePresent(value.room, it) } == true
        ) return MergeResult.IDEMPOTENT_NOOP
        if (!db.roomPresent(value.room)) return db.awaitDependency(mutation, roomDependency(value.room))
        db.missingMessageDependency(value.message, storyParent = true)?.let { return db.awaitDependency(mutation, it) }
        val participant = value.message["storyParticipantId"].textValue()
        val kind = participant?.let { id -> storyCatalogTables.first { it.prefix == "participant" }.table.read(db, id)?.get("kind").textValue() }
        validateStoryAuthor(value.message["storyAuthorKind"].textValue(), participant, kind)
        val dao = db.realtimeSyncDao()
        val node = SyncStoryCommitNodeEntity(value.id, value.room, value.logicalTurn, value.parent)
        val previous = dao.storyCommit(value.id)
        require(previous == null || previous == node) { "不可变回合提交的标识已被占用" }
        val existingMessage = messageTable.read(db, value.id)
        if (existingMessage == null || existingMessage["status"].textValue() in unfinishedMessageStatuses) {
            db.mergeMessage(value.message)
        } else {
            require(existingMessage["sessionId"].textValue() == value.room &&
                existingMessage["parentMessageId"].textValue() == value.parent) { "回合提交与既有消息锚点不一致" }
        }
        db.retargetDependencies(messageKey, commitKey)
        dao.putStoryCommit(node)
        value.turn?.let { turnTable.upsert(db, it, immutable = true) }
        value.board?.let { boardTable.upsert(db, it, immutable = true) }
        value.dice.forEach { diceTable.upsert(db, it, immutable = true) }
        val mutableKinds = setOf("STAGE_MEDIA", "MEDIA_SUGGESTION", "CAST_PROPOSAL", "CAST_ARCHIVE_EVENT", "SCENE_CHANGE_EVENT")
        val receivedStudioIds = value.artifacts.filter { it["kind"].textValue() in mutableKinds }
            .mapTo(hashSetOf()) { it["id"].requiredText() }
        val localStudioRows = artifactTable.related(db, "anchor_message_id", value.id)
            .filter { it["sessionId"].textValue() == value.room && it["kind"].textValue() in mutableKinds }
        for (local in localStudioRows) {
            val id = local["id"].requiredText()
            if (id !in receivedStudioIds) artifactTable.delete(db, id)
        }
        for (artifact in value.artifacts) {
            val mutable = artifact["kind"].textValue() in mutableKinds
            if (mutable) {
                val existing = artifactTable.read(db, artifact["id"].requiredText())
                require(existing == null || existing["sessionId"] == artifact["sessionId"] &&
                    existing["anchorMessageId"] == artifact["anchorMessageId"] && existing["kind"] == artifact["kind"]) {
                    "舞台产物标识已被其他消息占用"
                }
            }
            artifactTable.upsert(db, artifact, immutable = !mutable)
            db.restoreArtifactSources(artifact, value.room, value.id)
        }
        db.applyStoredRoomHead(value.room, value.id)
        if (previous == null) {
            val roomRecord = db.storedRoomHead(value.room)
            val authority = roomRecord?.let { parseSyncJson(it.payload).objectValue() }
            val authoritativeHead = authority?.get("activeHeadMessageId").textValue()
            val hasAuthority = authoritativeHead != null || (authority?.get("headRevision")?.integerValue() ?: 0L) > 0L
            val current = checkNotNull(db.storyRoomDao().getRoom(value.room))
            val awaitingHead = authoritativeHead != null &&
                (authority?.get("headRevision")?.integerValue() ?: 0L) >= current.headRevision &&
                !db.committedMessagePresent(value.room, authoritativeHead) &&
                !db.hasSyncTombstone(SyncDomain.MESSAGE, value.room, authoritativeHead)
            // 旧端可只发回合包。显式回溯后，仅推进新鲜且承接当前头的提交，旧支历史仍完整入库。
            val followsAuthority = !hasAuthority || roomRecord != null &&
                mutation.version > roomRecord.mutation(SyncDomain.STORY_CATALOG, SyncLane.DATA).version &&
                value.message["createdAt"].integerValue() >= current.updatedAt
            if (!awaitingHead && followsAuthority) {
                db.executeBoundSql(
                    """UPDATE story_rooms SET active_head_message_id = ?, head_revision = head_revision + 1
                       WHERE session_id = ? AND ((active_head_message_id IS NULL AND ? IS NULL)
                           OR active_head_message_id = ?)""",
                    arrayOf(value.id, value.room, value.parent, value.parent),
                )
            }
        }
        return MergeResult.MERGED
    }
}

private suspend fun InfinityDatabase.restoreArtifactSources(artifact: JsonObject, room: String, anchor: String) {
    val ids = if (artifact["kind"].textValue() == "SCENE_CHANGE_EVENT") listOf(anchor) else {
        val envelope = runCatching { syncJson.decodeFromString<ArtifactEnvelope<JsonElement>>(artifact["payloadJson"].requiredText()) }
            .getOrNull() ?: return
        envelope.sources.map { it.id }
    }
    if (ids.lastOrNull() != anchor || ids.distinct().size != ids.size) return
    val artifactId = artifact["id"].requiredText()
    if (!exists("SELECT 1 FROM story_artifacts WHERE id = ? AND session_id = ? AND anchor_message_id = ?", artifactId, room, anchor)) return
    val chain = withReadSql(
        """WITH RECURSIVE history(id, parent_message_id) AS (
           SELECT id, parent_message_id FROM messages WHERE session_id = ? AND id = ?
           UNION SELECT m.id, m.parent_message_id FROM messages m JOIN history h ON m.id = h.parent_message_id WHERE m.session_id = ?
           ) SELECT id FROM history""", arrayOf(room, anchor, room),
    ) { rows -> buildSet { while (rows.step()) add(rows.getString(0)) } }
    if (!chain.containsAll(ids)) return
    for ((ordinal, id) in ids.withIndex()) executeBoundSql(
        "INSERT OR IGNORE INTO story_artifact_sources (artifact_id, session_id, message_id, ordinal) VALUES (?, ?, ?, ?)",
        arrayOf(artifactId, room, id, ordinal),
    )
}
