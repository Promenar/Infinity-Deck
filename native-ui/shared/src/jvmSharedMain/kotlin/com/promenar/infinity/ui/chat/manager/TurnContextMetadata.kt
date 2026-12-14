package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.model.InferenceParams
import com.promenar.infinity.data.model.json
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

private const val TURN_CONTEXT_HEADER = "<turn_context>\n<snapshot_metadata>"
private const val SNAPSHOT_METADATA_END = "</snapshot_metadata>"
private val snapshotMetadataEndOfLine = Regex("$SNAPSHOT_METADATA_END(?=\\r?\\n|\\z)")
private val jsonNumber = Regex("""-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")
private val INTERNAL_SNAPSHOT_FIELDS = setOf("configuration", "runtime")

/** 元数据固定放在块头，资料正文中的同形标签不能改变恢复版本与生成身份。 */
@Serializable
internal data class TurnContextMetadata(
    val stateRevision: Long,
    val assistantMessageId: String,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val configuration: TurnConfigurationSnapshot? = null,
    val productionRevision: Long = 0,
    val productionId: String? = null,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val runtime: TurnRuntimeSnapshot? = null,
)

/** 非空对象可冻结原值为 null 的配置；旧轮次没有该对象时沿用当前配置。 */
@Serializable
data class TurnConfigurationSnapshot(
    val agentSystemPrompt: String?,
    val sessionCustomPrompt: String?,
    val modelId: String? = null,
    val inferenceParams: InferenceParams? = null,
    val activeSkillIds: List<String>? = null,
    val activeMcpServerIds: List<String>? = null,
)

internal fun turnContextMetadata(block: String?): TurnContextMetadata? {
    val header = block?.snapshotMetadataJson() ?: return null
    return runCatching {
        json.decodeFromString<TurnContextMetadata>(header)
    }.getOrNull()?.takeIf { it.stateRevision >= 0 }
}

/** 模型历史携带正文和版本元数据，内部配置与设备快照留在持久化记录。 */
internal fun turnContextForModel(block: String?): String? {
    if (block == null || !block.startsWith(TURN_CONTEXT_HEADER)) return block
    val end = snapshotMetadataEndOfLine.find(block, TURN_CONTEXT_HEADER.length) ?: return null
    val header = block.substring(TURN_CONTEXT_HEADER.length, end.range.first)
    // 损坏的 JSON 可伪造结束标签，此时无法可靠区分内部字段与正文。
    val fields = runCatching { json.parseToJsonElement(header) as? JsonObject }.getOrNull()
        ?: return null
    if (!fields.hasValidJsonLiterals()) return null
    if (INTERNAL_SNAPSHOT_FIELDS.none { fields[it]?.let { value -> value != JsonNull } == true }) return block
    val body = block.substring(end.range.last + 1)
    // 先剥离内部字段，兼容同步来源中结构不完整的快照。
    val publicFields = JsonObject(fields - INTERNAL_SNAPSHOT_FIELDS)
    val projected = runCatching { json.encodeToString(json.decodeFromJsonElement<TurnContextMetadata>(publicFields)) }
        .getOrElse { publicFields.toString() }
    return "$TURN_CONTEXT_HEADER$projected$SNAPSHOT_METADATA_END$body"
}

private fun JsonElement.hasValidJsonLiterals(depth: Int = 0): Boolean {
    if (depth > 32) return false
    return when (this) {
        is JsonObject -> values.all { it.hasValidJsonLiterals(depth + 1) }
        is JsonArray -> all { it.hasValidJsonLiterals(depth + 1) }
        is JsonPrimitive -> isString || this == JsonNull || content == "true" || content == "false" || jsonNumber.matches(content)
    }
}

private fun String.snapshotMetadataJson(): String? {
    if (!startsWith(TURN_CONTEXT_HEADER)) return null
    val line = lineSequence().drop(1).firstOrNull() ?: return null
    if (!line.endsWith(SNAPSHOT_METADATA_END)) return null
    return line.removePrefix("<snapshot_metadata>").removeSuffix(SNAPSHOT_METADATA_END)
}
