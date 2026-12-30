package com.promenar.infinity.data.sync.realtime.domain

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.data.sync.realtime.*
import java.net.URI
import java.util.Base64
import kotlinx.serialization.json.*

internal data class ConfigurationTable(
    val prefix: String,
    val table: SyncTable,
    val groups: Map<String, Set<String>>,
    val defaults: (String) -> Map<String, JsonElement> = { emptyMap() },
) {
    fun entries(row: JsonObject): Map<String, JsonElement> =
        groups.mapValues { (key, names) ->
            if (prefix == "agent" && names.size == 1) row.getValue(names.single())
            else JsonObject(row.filterKeys { it in names })
        }

    fun values(id: String, key: String, json: JsonElement): JsonObject {
        val names = requireNotNull(groups[key]) { "未知的配置记录键" }
        val fields = if (prefix == "agent" && names.size == 1) JsonObject(mapOf(names.single() to json))
            else json.objectValue().also {
                // 旧设备没有停用列。合并旧补丁时沿用本机状态，新建行使用数据库默认值。
                val legacyMemory = prefix == "memory" && it.keys == names - "paused"
                require(it.keys == names || legacyMemory) { "配置组字段缺失或包含本机字段" }
            }
        return fields.withValue("id", JsonPrimitive(id)).also { table.validate(it, complete = false) }
    }
}

private fun configuration(
    prefix: String, table: String, spec: String, group: String,
): ConfigurationTable {
    val columns = fields("id:s $spec")
    return ConfigurationTable(prefix, SyncTable(table, listOf("id"), columns), mapOf(group to columns.drop(1).map { it.name }.toSet()))
}

internal val configurationTables = listOf(
    fields("""
        id:s name:s description:s name_customized:b description_customized:b system_prompt:s model:s
        icon:s color:s avatar_path:s? is_pinned:i created_at:i temperature:r? top_p:r? max_tokens:i? top_k:i?
        frequency_penalty:r? presence_penalty:r? repetition_penalty:r? reasoning_effort:s? rag_config:s?
        retrieval_config:s? use_inherited_config:b execution_mode:s skill_ids:s mcp_server_ids:s
        default_workspace_id:s? tools_enabled_default:b
    """).let { columns ->
        ConfigurationTable("agent", SyncTable("agents", listOf("id"), columns),
            columns.drop(1).associate { it.column to setOf(it.name) }) { id ->
            mapOf(
                "id" to JsonPrimitive(id), "name" to JsonPrimitive(""), "description" to JsonPrimitive(""),
                "nameCustomized" to JsonPrimitive(false), "descriptionCustomized" to JsonPrimitive(false),
                "systemPrompt" to JsonPrimitive(""), "model" to JsonPrimitive(""),
                "icon" to JsonPrimitive(com.promenar.infinity.domain.avatar.AgentAvatarCodec.NEW_AGENT_DEFAULT),
                "color" to JsonPrimitive(com.promenar.infinity.domain.avatar.AgentAvatarPalette.forSeed(id).hex),
                "isPinned" to JsonPrimitive(0), "createdAt" to JsonPrimitive(0),
                "useInheritedConfig" to JsonPrimitive(true),
            )
        }
    },
    fields("id:s name:s description:s parametersSchema:s code:s type:s enabled:b createdAt:i").let { columns ->
        ConfigurationTable("skill", SyncTable("custom_skills", listOf("id"), columns), mapOf(
            "meta" to setOf("name", "description", "enabled", "createdAt"),
            "body" to setOf("parametersSchema", "code", "type"),
        )) { id ->
            mapOf("id" to JsonPrimitive(id), "name" to JsonPrimitive(""), "description" to JsonPrimitive(""),
                "parametersSchema" to JsonPrimitive("{}"), "code" to JsonPrimitive(""), "type" to JsonPrimitive(""),
                "enabled" to JsonPrimitive(false), "createdAt" to JsonPrimitive(0))
        }
    },
    configuration("mcp", "mcp_servers", "name:s url:s type:s enabled:b callIntervalMs:i isDefault:b createdAt:i", "config"),
    configuration("scheme", "parameter_schemes", "model_key:s name:s params:s created_at:i updated_at:i", "body"),
    configuration("ssh", "ssh_hosts",
        """alias:s hostname:s port:i username:s auth_type:s jump_alias:s? keep_terminal:b
            local_forward_port:i? forward_host:s forward_port:i? key_entry_id:s?""", "config"),
    configuration("keychain", "keychain_entries",
        """category:s name:s url:s? username:s? note:s? created_at:i updated_at:i origin:s added_by_session_id:s?
            key_type:s? fingerprint_sha256:s? public_key:s? has_passphrase:b agent_enabled:b""", "meta"),
    configuration("memory", "long_term_memories",
        "kind:s title:s content:s source_agent_id:s? source_session_id:s? source_message_id:s? created_at:i updated_at:i owner_session_id:s? paused:b", "body"),
)

private val sensitiveOption = Regex("(?i)(?:api[-_]?key|password|passwd|authorization|bearer|token|secret|credential)")
private val privateKeyMarker = Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----")

internal fun portableMcp(row: JsonObject): Boolean {
    val endpoint = row["url"].requiredText()
    return when (row["type"].requiredText().lowercase()) {
        "http" -> McpEndpointPolicy.kind(endpoint) != null &&
            URI(endpoint).query.orEmpty().split('&').none { sensitiveOption.containsMatchIn(it.substringBefore('=')) }
        "stdio" -> McpEndpointPolicy.isValidStdioCommand(endpoint) &&
            McpEndpointPolicy.parseStdioCommandLine(endpoint).drop(1).none(sensitiveOption::containsMatchIn)
        else -> false
    }
}

internal fun sshConflictAlias(requested: String, id: String): String =
    "$requested~sync~" + Base64.getUrlEncoder().withoutPadding().encodeToString(id.encodeToByteArray())

class ConfigurationDomainApplier : DomainApplier {
    override val domain = SyncDomain.CONFIGURATION

    private fun table(mutation: Mutation): ConfigurationTable {
        val prefix = mutation.entityId.substringBefore(':')
        require(mutation.entityId.substringAfter(':', "").isNotBlank()) { "配置标识缺失" }
        return requireNotNull(configurationTables.firstOrNull { it.prefix == prefix }) { "未知的配置实体" }
    }

    override fun validate(mutation: Mutation) {
        mutation.requireDomain(domain)
        val table = table(mutation)
        if (mutation.deletedAtMs != null) {
            require(mutation.recordKey == ENTITY_DELETE) { "配置删除须使用实体墓碑" }
            return
        }
        val values = table.values(mutation.entityId.substringAfter(':'), mutation.recordKey, mutation.json())
        requirePortablePath(values["avatarPath"].textValue())
        if (table.prefix == "agent") {
            require(values["defaultWorkspaceId"].textValue()?.let(::isSyncWorkspaceId) != false) { "默认工作区标识无效" }
        }
        if (table.prefix == "mcp") require(portableMcp(values)) { "MCP 配置包含不可同步的连接参数" }
        if (table.prefix == "ssh") require(values["alias"].requiredText().isNotBlank()) { "SSH 别名为空" }
        if (table.prefix == "keychain") {
            require(values.values.none { it is JsonPrimitive && it.isString && privateKeyMarker.containsMatchIn(it.content) }) {
                "钥匙串公开元数据包含私钥"
            }
        }
    }

    override suspend fun merge(tx: SyncWriteTx, mutation: Mutation): MergeResult {
        validate(mutation)
        val spec = table(mutation)
        val db = tx.database
        val id = mutation.entityId.substringAfter(':')
        if (mutation.deletedAtMs != null) {
            if (!mutation.isCapturedLocalWrite()) spec.table.delete(db, id)
            db.dropEntityFields(mutation)
            for (key in spec.groups.keys) db.retargetDependencies(
                recordDependency(domain, mutation.entityId, key), recordDependency(domain, mutation.entityId, ENTITY_DELETE),
            )
            return MergeResult.MERGED
        }
        if (mutation.isCapturedLocalWrite()) return MergeResult.MERGED
        if (db.blockedByEntityDeletion(mutation)) return MergeResult.IDEMPOTENT_NOOP

        var patch = spec.values(id, mutation.recordKey, mutation.json())
        val previous = spec.table.read(db, id)
        if (spec.prefix == "agent" && mutation.recordKey == "default_workspace_id") {
            val incoming = patch.getValue("defaultWorkspaceId")
            val reference = incoming.textValue()
            val kind = reference?.let { db.workspaceKind(it) }
            if (reference != null && kind == null) {
                return db.awaitDependency(mutation, recordDependency(SyncDomain.WORKSPACE, reference, "meta"))
            }
            val portable = if (kind in portableWorkspaceKinds) incoming else JsonNull
            if (portable == JsonNull && db.hasLocalExternalWorkspace(previous?.get("defaultWorkspaceId").textValue())) {
                return MergeResult.MERGED
            }
            patch = patch.withValue("defaultWorkspaceId", portable)
        }
        if (spec.prefix == "ssh") {
            val alias = chooseSshAlias(db, id, patch["alias"].requiredText())
            spec.table.upsert(db, patch.withValue("alias", JsonPrimitive(alias)))
        } else {
            val base = previous ?: JsonObject(spec.defaults(id))
            spec.table.upsert(db, JsonObject(base + patch))
        }
        return MergeResult.MERGED
    }

    private suspend fun chooseSshAlias(db: InfinityDatabase, id: String, alias: String): String {
        val existing = db.withReadSqlAlias(id, alias) ?: return alias
        if (existing < id) return availableSshAlias(db, id, alias)
        val displaced = availableSshAlias(db, existing, alias)
        db.executeBoundSql("UPDATE ssh_hosts SET alias = ? WHERE id = ?", arrayOf(displaced, existing))
        return alias
    }

    private suspend fun availableSshAlias(db: InfinityDatabase, id: String, alias: String): String {
        var candidate = sshConflictAlias(alias, id)
        while (db.withReadSqlAlias(id, candidate) != null) candidate += "~"
        return candidate
    }
}

private suspend fun InfinityDatabase.withReadSqlAlias(id: String, alias: String): String? =
    withReadSql("SELECT id FROM ssh_hosts WHERE alias = ? AND id <> ?", arrayOf(alias, id)) {
        if (it.step()) it.getString(0) else null
    }
