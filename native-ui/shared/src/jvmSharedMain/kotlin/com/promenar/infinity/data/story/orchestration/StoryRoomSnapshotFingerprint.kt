package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.dao.SINGLE_VECTOR_DOMAIN
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.external.StoryExternalLibrary
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.STORY_WINDOW_QUERY_BATCH_SIZE
import java.nio.ByteBuffer
import java.security.MessageDigest

internal data class StoryRoomWindowAnchors(
    val timeline: List<String> = emptyList(),
    val visible: List<String> = emptyList(),
)

/** 与组装快照共用同一事务。只读取依赖列，按稳定顺序给实际值和空值编码。 */
internal class StoryRoomSnapshotFingerprint(private val db: InfinityDatabase) {
    private val library = StoryExternalLibrary(db)

    suspend fun roomRows(sessionId: String, externalMounts: StoryExternalKnowledgeConfig?): String =
        Digest().apply {
            rows(
                """SELECT id, parent_message_id, role, story_author_kind, story_participant_id, visible_to_json, content, created_at, turn_context
                    FROM messages WHERE session_id = ? ORDER BY id""",
                listOf(sessionId),
            )
            rows("SELECT * FROM session_scene_assets WHERE session_id = ? ORDER BY id", listOf(sessionId))
            rows("SELECT studio_session_id, active_scene_binding_id FROM story_rooms WHERE session_id = ?", listOf(sessionId))
            rows(
                """SELECT s.id, s.title, s.agent_id, s.session_mode FROM sessions s
                    JOIN story_rooms r ON r.studio_session_id = s.id WHERE r.session_id = ?""",
                listOf(sessionId),
            )
            rows("SELECT * FROM session_lorebooks WHERE session_id = ? ORDER BY id", listOf(sessionId))
            rows(
                """SELECT l.id FROM lorebooks l JOIN session_lorebooks b ON b.source_lorebook_id = l.id
                    WHERE b.session_id = ? ORDER BY b.id""",
                listOf(sessionId),
            )
            rows(
                """SELECT anchor_message_id, source, snapshot_json FROM story_state_board_versions
                    WHERE session_id = ? ORDER BY anchor_message_id""",
                listOf(sessionId),
            )
            rows(
                """SELECT id, anchor_message_id, kind, scope_key, item_key, visible_to_json, payload_json, created_at
                    FROM story_artifacts WHERE session_id = ?
                    AND kind IN ('SUMMARY', 'MEMORY', 'SUBJECTIVE_MEMORY', 'STATE', 'GRAPH', 'QUICK_CHOICES', 'PRESENCE_EVENT', 'PRESENCE_SNAPSHOT', 'EXPRESSION_EVENT', 'CHAPTER_BOOKMARK', 'RELATION_SNAPSHOT', 'STAGE_MEDIA', 'MEDIA_SUGGESTION', 'CAST_PROPOSAL', 'CAST_ARCHIVE_EVENT', 'SCENE_CHANGE_EVENT')
                    ORDER BY id""",
                listOf(sessionId),
            )
            rows(
                """SELECT id, anchor_message_id, call_key, actor_kind, participant_id, input_json, result_json, visible_to_json, created_at
                    FROM story_dice_rolls WHERE session_id = ? ORDER BY id""",
                listOf(sessionId),
            )
            // 摘要和图谱会拒绝错误挂接的跨房间来源，因此按所属产物而非来源行的房间过滤。
            rows(
                """SELECT s.artifact_id, s.session_id, s.message_id, s.ordinal
                    FROM story_artifacts a JOIN story_artifact_sources s ON s.artifact_id = a.id
                    WHERE a.session_id = ? AND a.kind IN ('SUMMARY', 'MEMORY', 'SUBJECTIVE_MEMORY', 'STATE', 'GRAPH') ORDER BY s.artifact_id, s.ordinal""",
                listOf(sessionId),
            )
            if (externalMounts != null) addMountDependencies(externalMounts)
        }.finish()

    suspend fun windowRows(sessionId: String, anchors: StoryRoomWindowAnchors): String = Digest().apply {
        anchors.timeline.chunked(STORY_WINDOW_QUERY_BATCH_SIZE).forEach { batch ->
            rows(
                """SELECT id, anchor_message_id, call_key, actor_kind, participant_id, input_json, result_json, visible_to_json, created_at
                    FROM story_dice_rolls WHERE session_id = ? AND anchor_message_id IN (${markers(batch.size)})
                    ORDER BY id""",
                listOf(sessionId) + batch,
            )
        }
        anchors.visible.chunked(STORY_WINDOW_QUERY_BATCH_SIZE).forEach { batch ->
            val args = listOf(sessionId) + batch
            rows(
                """SELECT message_id, speech_model_id, voice_id FROM story_turn_commits
                    WHERE session_id = ? AND message_id IN (${markers(batch.size)}) ORDER BY message_id""",
                args,
            )
            rows(
                """SELECT id, anchor_message_id, visible_to_json, payload_json, created_at FROM story_artifacts
                    WHERE session_id = ? AND kind = ? AND anchor_message_id IN (${markers(batch.size)}) ORDER BY id""",
                listOf(sessionId, StoryArtifactKind.RETRIEVAL_TRACE.name) + batch,
            )
        }
    }.finish()

    private suspend fun Digest.addMountDependencies(config: StoryExternalKnowledgeConfig) {
        // 使用挂载诊断的相同资料范围，涵盖未持久化的篇序成员、回收站、资料库根和章节标题。
        val evidenceDocs = linkedSetOf<String>()
        val collections = library.collections(config.collections.map { it.collectionId }).sortedBy { it.id }
        for (collection in collections) {
            add("合集")
            add(collection.id)
            add(collection.kind)
            add(collection.title)
            for (chapter in library.chapters(collection.id)) {
                add("章节")
                add(chapter.docId)
                evidenceDocs += chapter.docId
                add(chapter.title)
            }
            add(null)
        }
        val documents = (config.documentIds + config.gmOnlyDocumentIds).toSet()
        val folders = (config.folderIds + config.gmOnlyFolderIds).toSet()
        val files = library.files(documents + folders).filter {
            if (it.isDirectory) it.uuid in folders else it.uuid in documents
        }.sortedBy { it.uuid }
        evidenceDocs += documents
        evidenceDocs += library.descendantDocuments(folders)
        for (file in files) {
            add("挂载文件")
            add(file.uuid)
            add(file.name)
            add(file.isDirectory.toString())
        }
        // 只指纹化已挂载资料，避免其它会话的检索写入导致重新组装。
        for (ids in evidenceDocs.sorted().chunked(STORY_WINDOW_QUERY_BATCH_SIZE)) {
            rows(
                """SELECT id, doc_id, file_uuid, version, content, metadata FROM vectors
                    WHERE doc_id IN (${markers(ids.size)}) AND stale = 0 AND $SINGLE_VECTOR_DOMAIN
                    ORDER BY id""",
                ids,
            )
        }
        add(library.evidenceFingerprint(evidenceDocs, emptySet(), config.graphEnabled))
    }

    private fun markers(count: Int) = List(count) { "?" }.joinToString(", ")

    private inner class Digest {
        private val digest = MessageDigest.getInstance("SHA-256")
        private val size = ByteBuffer.allocate(Int.SIZE_BYTES)

        suspend fun rows(sql: String, args: List<String>) {
            add(sql)
            db.withReadSql(sql, args.toTypedArray()) { cursor ->
                while (cursor.step()) {
                    add(cursor.columnCount.toString())
                    repeat(cursor.columnCount) { column -> add(cursor.getNullableString(column)) }
                }
            }
            add(null)
        }

        fun add(value: String?) {
            val bytes = value?.toByteArray(Charsets.UTF_8)
            digest.update(size.putInt(0, bytes?.size ?: -1).array())
            if (bytes != null) digest.update(bytes)
        }

        fun finish(): String = digest.digest().joinToString("") { "%02x".format(it) }
    }
}
