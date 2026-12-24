package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.story.catalog.StoryOpaquePortraitScenePolicy
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneChangeEventCodec
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.data.story.orchestration.StorySceneHistory
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import kotlinx.serialization.json.*

/** 与平台的房间记录合并，只读取当前分支的事件和席位公开字段是否存在。 */
internal suspend fun InfinityDatabase.projectStorySceneAndSoulTrace(
    sessionId: String, records: List<JsonObject>, deadline: AdbTraceDeadline,
): List<JsonObject> {
    val roomRow = records.firstOrNull { it["event"] == JsonPrimitive("trace.story_room") } ?: return records
    val room = storyRoomDao().getRoom(sessionId) ?: return records
    val activeArgs = arrayOf(sessionId, sessionId, sessionId)
    val parents = withReadSql(
        "$TRACE_ACTIVE_STORY SELECT m.id, m.parent_message_id FROM messages m JOIN active_story a ON a.id = m.id WHERE m.session_id = ?",
        activeArgs,
    ) { cursor ->
        buildMap {
            while (cursor.step()) {
                deadline.check()
                put(cursor.getString(0), cursor.getNullableString(1))
            }
        }
    }
    val chainIds = buildList {
        var id = room.activeHeadMessageId
        val seen = hashSetOf<String>()
        while (id != null && id in parents && seen.add(id)) {
            add(id)
            id = parents[id]
        }
    }.asReversed()
    val changes = withReadSql(
        """$TRACE_ACTIVE_STORY
           SELECT s.id, s.anchor_message_id, s.scope_key, s.item_key, s.created_at,
                CASE WHEN length(CAST(s.payload_json AS BLOB)) <= $ADB_TRACE_SOURCE_BYTES THEN s.payload_json END
           FROM story_artifacts s JOIN active_story a ON a.id = s.anchor_message_id
           JOIN messages m ON m.session_id = s.session_id AND m.id = s.anchor_message_id
           WHERE s.session_id = ? AND s.kind = 'SCENE_CHANGE_EVENT' AND s.visible_to_json IS NULL
               AND m.role != 'tool' AND m.tool_call_id IS NULL AND m.id NOT GLOB 'secret_result_*'
               AND m.tool_calls IS NULL AND m.execution_steps IS NULL
               AND NOT EXISTS (SELECT 1 FROM tool_execution_ledger l
                   WHERE l.session_id = m.session_id AND l.assistant_message_id = m.id)""",
        activeArgs,
    ) { cursor ->
        buildList {
            while (cursor.step()) {
                deadline.check()
                val payload = cursor.getNullableString(5) ?: continue
                if (!AdbTraceRedactor.hasBoundedNesting(payload)) continue
                add(StoryArtifactEntity(cursor.getString(0), sessionId, cursor.getString(1), "SCENE_CHANGE_EVENT",
                    cursor.getString(2), cursor.getString(3), payloadJson = payload, createdAt = cursor.getLong(4)))
            }
        }
    }
    val scenes = storySceneAssetDao().listRoomScenes(sessionId)
    val active = StorySceneHistory(chainIds, changes).resolve(scenes, room.activeSceneBindingId)
    val config = (traceJson(room.playerSnapshotJson, deadline) as? JsonObject)?.get("roomConfig") as? JsonObject
    val projectedRoom = buildJsonObject {
        roomRow.forEach { (key, value) -> put(key, value) }
        put("activeSceneBindingId", active.sceneBindingId?.let(DiagnosticRedactor::correlationId))
        put("activeSceneViewId", active.viewId?.let(AdbTraceRedactor::sceneViewReference))
        put("sceneBackdropMode", config.enumName<StorySceneBackdropMode>("sceneBackdropModeOverride"))
        put("sceneScrimLevel", config.enumName<StorySceneScrimLevel>("sceneScrimLevelOverride"))
        put("opaquePortraitScenePolicy", config.enumName<StoryOpaquePortraitScenePolicy>("opaquePortraitScenePolicyOverride"))
    }
    val position = chainIds.withIndex().associate { (index, id) -> id to index }
    val sceneRecords = changes.sortedByDescending { position[it.anchorMessageId] }.asSequence()
        .mapNotNull { row ->
            val event = StorySceneChangeEventCodec.decode(row.payloadJson) ?: return@mapNotNull null
            val payload = traceJson(StorySceneChangeEventCodec.encode(event), deadline) as? JsonObject ?: return@mapNotNull null
            buildJsonObject {
                put("event", "trace.scene_change_event")
                put("anchorMessageId", DiagnosticRedactor.correlationId(row.anchorMessageId))
                put("createdAt", row.createdAt)
                DiagnosticRedactor.storyArtifactFields("SCENE_CHANGE_EVENT", payload).forEach { (key, value) -> put(key, value) }
            }
        }.take(128).toList()
    val soulRecords = withReadSql(
        """SELECT id, CASE WHEN length(CAST(character_snapshot_json AS BLOB)) <= $ADB_TRACE_SOURCE_BYTES THEN character_snapshot_json END
           FROM session_participants WHERE session_id = ? AND kind = 'CHARACTER' ORDER BY sort_index, id LIMIT 128""",
        arrayOf(sessionId),
    ) { cursor ->
        buildList {
            while (cursor.step()) {
                deadline.check()
                val payload = traceJson(cursor.getNullableString(1), deadline) as? JsonObject ?: continue
                val fields = AdbTraceRedactor.soulFieldNames(payload)
                if (fields.isEmpty()) continue
                add(buildJsonObject {
                    put("event", "trace.actor_soul_profile")
                    put("participantId", DiagnosticRedactor.correlationId(cursor.getString(0)))
                    put("soulFields", JsonArray(fields.map(::JsonPrimitive)))
                })
            }
        }
    }
    return records.map { if (it === roomRow) projectedRoom else it } + sceneRecords + soulRecords
}

private inline fun <reified T : Enum<T>> JsonObject?.enumName(key: String): String? {
    val name = (this?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
    return enumValues<T>().firstOrNull { it.name == name }?.name
}

private const val TRACE_ACTIVE_STORY = """
    WITH RECURSIVE active_story(id) AS (
        SELECT active_head_message_id FROM story_rooms WHERE session_id = ? AND active_head_message_id IS NOT NULL
        UNION
        SELECT m.parent_message_id FROM messages m JOIN active_story a ON a.id = m.id
        WHERE m.session_id = ? AND m.parent_message_id IS NOT NULL
    )
"""
