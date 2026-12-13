package com.promenar.infinity.ui.chat.diff

import com.promenar.infinity.domain.mediagen.ComfyModelSlot
import com.promenar.infinity.domain.mediagen.ComfySlot
import com.promenar.infinity.domain.mediagen.ComfyTemplate
import com.promenar.infinity.domain.mediagen.ComfyUploadTarget
import com.promenar.infinity.domain.mediagen.GenerationMode
import com.promenar.infinity.domain.mediagen.InputKind
import com.promenar.infinity.domain.mediagen.MediaCapabilities
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.domain.mediagen.PromptFormat
import com.promenar.infinity.domain.mediagen.SlotKind
import com.promenar.infinity.domain.mediagen.TemplateOperation
import com.promenar.infinity.domain.mediagen.TemplateParam
import com.promenar.infinity.domain.mediagen.TemplateParamType
import com.promenar.infinity.domain.mediagen.TemplateRole
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

private val desktopTemplateJson = Json { encodeDefaults = true; ignoreUnknownKeys = false }

@Serializable
private data class DesktopUploadRecord(val nodeId: String, val input: String)

@Serializable
private data class DesktopSlotRecord(
    val nodeId: String,
    val input: String,
    val kind: String,
    val capacity: Int = 1,
    val uploadTargets: List<DesktopUploadRecord> = emptyList(),
    val outputKind: String? = null,
    val param: String? = null,
)

@Serializable
private data class DesktopOperationRecord(val label: String)

@Serializable
private data class DesktopParamRecord(
    val key: String,
    val label: String,
    val type: String,
    val default: JsonPrimitive,
    val options: List<String> = emptyList(),
    val min: Double? = null,
    val max: Double? = null,
    val integer: Boolean = false,
)

@Serializable
private data class DesktopModelRecord(val nodeId: String, val input: String)

@Serializable
private data class DesktopCapabilitiesRecord(
    val modes: List<String>,
    val nativeAudio: Boolean = false,
    val resolutions: List<String> = emptyList(),
    val minDurationSeconds: Int? = null,
    val maxDurationSeconds: Int? = null,
    val promptFormat: String = "GENERIC",
    val referenceOrder: List<String> = emptyList(),
)

@Serializable
private data class DesktopTemplateRecord(
    val id: String,
    val workflow: JsonObject,
    val slots: List<DesktopSlotRecord>,
    val frameBase: Int = 1,
    val frameStep: Int = 1,
    val locked: Boolean = false,
    val capabilities: DesktopCapabilitiesRecord,
    val models: List<DesktopModelRecord> = emptyList(),
    val hostId: String,
    val group: String,
    val name: String = id,
    val maxFrames: Int? = null,
    val role: String = "GENERATE",
    val operation: DesktopOperationRecord? = null,
    val params: List<DesktopParamRecord> = emptyList(),
    val fps: Double? = null,
)

internal actual fun decodeComfyTemplateJson(raw: JsonObject): ComfyTemplate {
    val record = try {
        desktopTemplateJson.decodeFromJsonElement<DesktopTemplateRecord>(raw)
    } catch (e: SerializationException) {
        val path = Regex("path: \\$(\\.[A-Za-z0-9_\\[\\].]+)").find(e.message.orEmpty())?.groupValues?.get(1)?.removePrefix(".")
        throw IllegalArgumentException("${path ?: "template 字段"}: 字段缺失、包含未知字段或类型无效")
    }
    return ComfyTemplate(
        id = record.id,
        workflow = record.workflow,
        slots = record.slots.map {
            ComfySlot(
                nodeId = it.nodeId,
                input = it.input,
                kind = SlotKind.valueOf(it.kind),
                capacity = it.capacity,
                uploadTargets = it.uploadTargets.map { target -> ComfyUploadTarget(target.nodeId, target.input) },
                outputKind = it.outputKind?.let(InputKind::valueOf),
                param = it.param,
            )
        },
        frameBase = record.frameBase,
        frameStep = record.frameStep,
        locked = record.locked,
        capabilities = MediaCapabilities(
            modes = record.capabilities.modes.map(GenerationMode::valueOf).toSet(),
            nativeAudio = record.capabilities.nativeAudio,
            resolutions = record.capabilities.resolutions,
            minDurationSeconds = record.capabilities.minDurationSeconds,
            maxDurationSeconds = record.capabilities.maxDurationSeconds,
            promptFormat = PromptFormat.valueOf(record.capabilities.promptFormat),
            referenceOrder = record.capabilities.referenceOrder,
        ),
        models = record.models.map { ComfyModelSlot(it.nodeId, it.input) },
        hostId = record.hostId,
        group = decodeDesktopLegacyMediaGroup(record.group, record.capabilities.modes),
        name = record.name,
        maxFrames = record.maxFrames,
        role = decodeEnumValue<TemplateRole>(record.role, "role"),
        operation = record.operation?.let { TemplateOperation(it.label) },
        params = record.params.mapIndexed { index, param ->
            try {
                TemplateParam(
                    key = param.key,
                    label = param.label,
                    type = decodeEnumValue<TemplateParamType>(param.type, "params[$index].type"),
                    default = param.default,
                    options = param.options,
                    min = param.min,
                    max = param.max,
                    integer = param.integer,
                )
            } catch (e: IllegalArgumentException) {
                val message = e.message.orEmpty()
                val indexed = if (message.startsWith("params.key:")) {
                    "params[$index].key" + message.removePrefix("params.key")
                } else {
                    message.replaceFirst("params.${param.key}.", "params[$index].")
                }
                throw IllegalArgumentException(indexed)
            }
        },
        fps = record.fps,
    ).let { it.copy(capabilities = it.channel().capabilities) }
}

private fun decodeDesktopLegacyMediaGroup(raw: String, modes: List<String>): MediaGroup = when (raw.uppercase()) {
    "AUDIO" -> if ("MUSIC" in modes && "SPEECH" !in modes) MediaGroup.MUSIC else MediaGroup.SPEECH
    else -> MediaGroup.valueOf(raw)
}

private inline fun <reified T : Enum<T>> decodeEnumValue(value: String, field: String): T =
    enumValues<T>().firstOrNull { it.name == value } ?: throw IllegalArgumentException("$field: 枚举值无效")
