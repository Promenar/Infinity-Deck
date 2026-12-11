package com.promenar.infinity.data.backup

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 知识库使用 __system__ 所属会话；workspaces.kind 描述用户选择目录的后端。 */
internal object BackupLayerPolicy {
    const val KNOWLEDGE_AGENT = "__system__"
    val CORE_TABLES = setOf("workspaces", "agents", "agent_rule_revisions", "long_term_memories", "parameter_schemes", "mcp_servers", "custom_skills", "workspace_seq", "ssh_hosts", "keychain_entries", "keychain_usage", "productions", "media_generation_tasks", "media_generation_usage", SftpMountBackupPolicy.TABLE) + StoryBackupPolicy.libraryTables
    val SESSION_TABLES = setOf("sessions", "messages", "attachments", "artifacts", "context_summaries", "task_nodes", "state_board_versions", "session_productions") + StoryBackupPolicy.roomTables
    fun tableLayer(table: String, declared: BackupLayer? = null): BackupLayer? = when (table) {
        "long_term_memories" -> declared?.takeIf { it in setOf(BackupLayer.CORE, BackupLayer.KNOWLEDGE, BackupLayer.SESSIONS) }
        in CORE_TABLES -> BackupLayer.CORE
        "tags", "document_tags" -> BackupLayer.KNOWLEDGE
        "workspace_files", "kg_folder_settings" -> declared?.takeIf { it == BackupLayer.KNOWLEDGE || it == BackupLayer.WORKSPACE_FILES }
        "kg_collections", "kg_collection_members", "kg_nodes", "kg_edges", "kg_evidence", "kg_edge_mentions", "kg_edge_validity", "kg_entity_links", "vectors" ->
            declared?.takeIf { it == BackupLayer.KNOWLEDGE || it == BackupLayer.WORKSPACE_FILES || it == BackupLayer.SESSIONS }
        "knowledge_citations" -> declared?.takeIf { it == BackupLayer.KNOWLEDGE || it == BackupLayer.WORKSPACE_FILES || it == BackupLayer.SESSIONS }
        in SESSION_TABLES -> declared?.takeIf { it == BackupLayer.KNOWLEDGE || it == BackupLayer.SESSIONS }
        else -> null
    }
    fun string(row: JsonObject, column: String): String? = (row[column] as? JsonPrimitive)?.contentOrNull
    fun knowledgeRoots(tables: Map<String, List<JsonObject>>): Set<String> = tables["sessions"].orEmpty()
        .filter { string(it, "agent_id") == KNOWLEDGE_AGENT }.mapNotNull { string(it, "workspace_root_uuid") }.toSet()
    class Index(tables: Map<String, List<JsonObject>> = emptyMap()) {
        private val owners = hashSetOf<String>()
        private val roots = hashSetOf<String>()
        private val messages = hashSetOf<String>()
        private val fileRoots = hashMapOf<String?, String?>()
        private val collectionLayers = hashMapOf<String?, BackupLayer>()
        private val storyLorebookRooms = hashMapOf<String?, String?>()
        private val edgeCollections = hashMapOf<String?, String?>()

        init {
            // 装入用于判层的索引时，先读取拥有者，再读取依赖表。
            listOf("sessions", "messages", "workspace_files", "kg_collections", "session_lorebooks", "kg_edges").forEach { table ->
                if (table != "messages" || owners.isNotEmpty()) tables[table].orEmpty().forEach { observe(table, it) }
            }
        }

        fun observe(table: String, row: JsonObject) {
            when (table) {
                "sessions" -> if (string(row, "agent_id") == KNOWLEDGE_AGENT) {
                    string(row, "id")?.let(owners::add)
                    string(row, "workspace_root_uuid")?.let(roots::add)
                }
                "messages" -> if (string(row, "session_id") in owners) string(row, "id")?.let(messages::add)
                "workspace_files" -> fileRoots[string(row, "uuid")] = string(row, "workspace_root_uuid")
                "kg_collections" -> {
                    val id = string(row, "id")
                    collectionLayers[id] = when (string(row, "kind")) {
                        "shared" -> BackupLayer.KNOWLEDGE
                        "session" -> sessionLayer(id?.removePrefix("session:"))
                        else -> fileLayer(string(row, "root_ref"))
                    }
                }
                "session_lorebooks" -> storyLorebookRooms[string(row, "id")] = string(row, "session_id")
                "kg_edges" -> edgeCollections[string(row, "id")] = string(row, "collection_id")
            }
        }

        private fun fileLayer(id: String?): BackupLayer = if (fileRoots[id] in roots) BackupLayer.KNOWLEDGE else BackupLayer.WORKSPACE_FILES
        private fun sessionLayer(id: String?): BackupLayer = if (id in owners) BackupLayer.KNOWLEDGE else BackupLayer.SESSIONS

        fun layer(table: String, row: JsonObject): BackupLayer {
            if (table == "long_term_memories") return string(row, "owner_session_id")?.let(::sessionLayer) ?: BackupLayer.CORE
            if (table == "kg_folder_settings") return if (fileRoots[string(row, "folder_id")] in roots) BackupLayer.KNOWLEDGE else BackupLayer.WORKSPACE_FILES
            if (table == "workspace_files") return if (string(row, "workspace_root_uuid") in roots) BackupLayer.KNOWLEDGE else BackupLayer.WORKSPACE_FILES
            if (table == "kg_collections") return collectionLayers[string(row, "id")] ?: BackupLayer.WORKSPACE_FILES
            if (table in setOf("kg_collection_members", "kg_nodes", "kg_edges", "kg_edge_validity", "kg_entity_links")) return collectionLayers[string(row, "collection_id")] ?: BackupLayer.WORKSPACE_FILES
            if (table == "kg_edge_mentions") return collectionLayers[edgeCollections[string(row, "edge_id")]] ?: BackupLayer.WORKSPACE_FILES
            if (table == "kg_evidence") {
                val session = string(row, "session_id")
                val doc = string(row, "doc_id")
                return when {
                    session != null && string(row, "source_type") in setOf("session", "jit") -> sessionLayer(session)
                    doc != null -> fileLayer(doc)
                    session != null -> sessionLayer(session)
                    else -> BackupLayer.KNOWLEDGE
                }
            }
            if (table == "vectors") {
                val doc = string(row, "file_uuid") ?: string(row, "doc_id")
                return if (doc != null) fileLayer(doc) else sessionLayer(string(row, "session_id"))
            }
            if (table == "knowledge_citations") {
                if (string(row, "source_kind") == "CHAT") {
                    return if (string(row, "session_id") in owners) BackupLayer.KNOWLEDGE else BackupLayer.SESSIONS
                }
                return if (fileRoots[string(row, "document_id")] in roots) BackupLayer.KNOWLEDGE else BackupLayer.WORKSPACE_FILES
            }
            if (table in CORE_TABLES) return BackupLayer.CORE
            if (table == "tags" || table == "document_tags") return BackupLayer.KNOWLEDGE
            val knowledge = when (table) {
                "sessions" -> string(row, "id") in owners
                "attachments" -> string(row, "message_id") in messages
                "story_lore_embeddings" -> storyLorebookRooms[string(row, "binding_id")] in owners
                else -> string(row, "session_id") in owners
            }
            return if (knowledge) BackupLayer.KNOWLEDGE else BackupLayer.SESSIONS
        }
    }
    fun clear(row: JsonObject, vararg columns: String): JsonObject = JsonObject(row + columns.associateWith { JsonNull })
}
