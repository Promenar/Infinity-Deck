package com.promenar.infinity.data.local.db

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

private fun legacyObject(raw: String?): JsonObject =
    if (raw.isNullOrBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw).jsonObject

internal fun legacyPrivateAgent(raw: String?): Boolean {
    val policy = legacyObject(raw)["memoryPolicy"] as? JsonObject ?: return false
    return (policy["shareWithOtherAgents"] as? JsonPrimitive)?.booleanOrNull == false
}

internal fun migrateLegacyRetrievalConfig(raw: String?): String {
    val config = legacyObject(raw)
    val policy = config["memoryPolicy"] as? JsonObject ?: JsonObject(emptyMap())
    val isPrivate = legacyPrivateAgent(raw)
    val documentDefault = (policy["documentDefault"] as? JsonPrimitive)?.contentOrNull
    val migrated = JsonObject(policy + mapOf(
        "globalMemory" to JsonPrimitive(if (isPrivate) "FORBID" else "ALLOW_DEFAULT_OFF"),
        "activeMemoryDefault" to JsonPrimitive(if (isPrivate) "ISOLATED" else "SHARED"),
        "defaultCollectionIds" to if (documentDefault == "WORKSPACE") JsonArray(emptyList()) else kotlinx.serialization.json.JsonNull,
        "allowedCollectionIds" to kotlinx.serialization.json.JsonNull,
    ))
    return JsonObject(config + ("memoryPolicy" to migrated)).toString()
}

internal fun migrateLegacyRagOptions(raw: String?, isPrivate: Boolean): String {
    val options = legacyObject(raw)
    val workspaceOnly = (options["documentScope"] as? JsonPrimitive)?.contentOrNull == "WORKSPACE"
    return JsonObject(options + mapOf(
        "memoryScope" to JsonPrimitive("SESSION"),
        "isGlobal" to JsonPrimitive(false),
        "globalMemoryEnabled" to JsonPrimitive(false),
        "globalMemoryScope" to JsonPrimitive("AGENT"),
        "activeMemoryMode" to JsonPrimitive(if (isPrivate) "ISOLATED" else "SHARED"),
        "selectedCollectionIds" to if (workspaceOnly) JsonArray(emptyList()) else kotlinx.serialization.json.JsonNull,
    )).toString()
}

val MIGRATION_34_35 = sqlMigration(34, 35) { db ->
    db.execSql("ALTER TABLE long_term_memories ADD COLUMN owner_session_id TEXT")
    val privateAgents = mutableSetOf<String>()
    val agents = mutableListOf<Pair<String, String>>()
    db.forEachSqlRow("SELECT id,retrieval_config FROM agents") { cursor ->
        val id = cursor.getText(0)
        val raw = if (cursor.isNull(1)) null else cursor.getText(1)
        if (legacyPrivateAgent(raw)) privateAgents += id
        agents += id to migrateLegacyRetrievalConfig(raw)
    }
    agents.forEach { (id, config) -> db.execSql("UPDATE agents SET retrieval_config=? WHERE id=?", config, id) }
    val sessions = mutableListOf<Pair<String, String>>()
    db.forEachSqlRow("SELECT id,agent_id,rag_options FROM sessions") { cursor ->
        val raw = if (cursor.isNull(2)) null else cursor.getText(2)
        sessions += cursor.getText(0) to migrateLegacyRagOptions(raw, cursor.getText(1) in privateAgents)
    }
    sessions.forEach { (id, options) -> db.execSql("UPDATE sessions SET rag_options=? WHERE id=?", options, id) }
}
