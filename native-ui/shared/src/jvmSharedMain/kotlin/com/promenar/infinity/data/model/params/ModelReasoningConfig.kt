package com.promenar.infinity.data.model.params

import com.promenar.infinity.data.remote.protocol.ProtocolType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class ModelReasoningControlMode { AUTO, NONE, TOGGLE, LEVELS }

@Serializable
enum class ModelReasoningWireMode {
    AUTO, REASONING_EFFORT, THINKING_TYPE, ENABLE_THINKING, CHAT_TEMPLATE_ENABLE_THINKING, OLLAMA_THINK, LOCAL_TEMPLATE,
}

@Serializable
data class ModelReasoningConfig(
    val mode: ModelReasoningControlMode = ModelReasoningControlMode.AUTO,
    val wireMode: ModelReasoningWireMode = ModelReasoningWireMode.AUTO,
    val levels: List<String> = emptyList(),
    val canDisable: Boolean = true,
    val defaultEnabled: Boolean = true,
) {
    fun normalizedLevels(): List<ReasoningEffort> = normalizeReasoningLevels(levels)

    fun isEffectiveOverride(): Boolean = mode != ModelReasoningControlMode.AUTO
}

@Serializable
data class ProviderReasoningMetadata(
    val supported: Boolean? = null,
    val mandatory: Boolean? = null,
    val defaultEnabled: Boolean? = null,
    val defaultEffort: String? = null,
    val supportedEfforts: List<String> = emptyList(),
    val acceptsReasoningParam: Boolean = false,
)

private val reasoningJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal fun normalizeReasoningLevels(levels: List<String>): List<ReasoningEffort> =
    levels.mapNotNull { ReasoningEffort.fromWireName(it.trim().lowercase()) }
        .filter { it != ReasoningEffort.NONE }
        .distinct()
        .sorted()

fun encodeModelReasoningConfig(config: ModelReasoningConfig): String = reasoningJson.encodeToString(config)

fun decodeModelReasoningConfig(raw: String?): ModelReasoningConfig? =
    raw?.let { runCatching { reasoningJson.decodeFromString<ModelReasoningConfig>(it) }.getOrNull() }

fun encodeProviderReasoningMetadata(metadata: ProviderReasoningMetadata): String = reasoningJson.encodeToString(metadata)

fun decodeProviderReasoningMetadata(raw: String?): ProviderReasoningMetadata? =
    raw?.let { runCatching { reasoningJson.decodeFromString<ProviderReasoningMetadata>(it) }.getOrNull() }

enum class LocalReasoningTemplateKind { NONE, THINK_TAG, GEMMA4_CHANNEL }

data class LocalReasoningProfile(
    val support: ReasoningSupport?,
    val thinksByDefault: Boolean,
    val templateKind: LocalReasoningTemplateKind = LocalReasoningTemplateKind.NONE,
)

enum class AutoReasoningSummaryKind { TOGGLE_ON, TOGGLE_OFF, LEVELS, FIXED_ON, UNKNOWN_REASONING_MODEL, UNSUPPORTED }

data class AutoReasoningSummary(
    val kind: AutoReasoningSummaryKind,
    val levelCount: Int = 0,
    val defaultEffort: ReasoningEffort? = null,
    val canDisable: Boolean = false,
    val resolvedDialect: ReasoningDialect? = null,
)

fun describeAutoReasoning(
    protocolType: ProtocolType,
    remoteModelId: String,
    baseUrl: String? = null,
    isMarkedReasoningModel: Boolean = false,
    providerReasoning: ProviderReasoningMetadata? = null,
    localReasoning: LocalReasoningProfile? = null,
): AutoReasoningSummary {
    val profile = resolveModelParameterProfile(
        protocolType, remoteModelId, baseUrl, providerReasoning = providerReasoning, localReasoning = localReasoning,
    )
    val support = profile.reasoning
    val kind = when {
        support != null && !support.isToggleOnly -> AutoReasoningSummaryKind.LEVELS
        support != null && !support.canDisable && profile.thinksByDefault -> AutoReasoningSummaryKind.FIXED_ON
        support != null && profile.thinksByDefault -> AutoReasoningSummaryKind.TOGGLE_ON
        support != null -> AutoReasoningSummaryKind.TOGGLE_OFF
        profile.thinksByDefault -> AutoReasoningSummaryKind.FIXED_ON
        protocolType == ProtocolType.Local && localReasoning != null -> AutoReasoningSummaryKind.UNSUPPORTED
        protocolType != ProtocolType.Local && providerReasoning?.supported == false -> AutoReasoningSummaryKind.UNSUPPORTED
        isMarkedReasoningModel -> AutoReasoningSummaryKind.UNKNOWN_REASONING_MODEL
        else -> AutoReasoningSummaryKind.UNSUPPORTED
    }
    return AutoReasoningSummary(kind, support?.levels?.size ?: 0, support?.defaultEffort,
        support?.canDisable ?: false, support?.dialect)
}
