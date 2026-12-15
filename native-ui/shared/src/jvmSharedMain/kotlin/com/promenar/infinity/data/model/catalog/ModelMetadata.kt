package com.promenar.infinity.data.model.catalog

import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.params.ProviderReasoningMetadata
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

enum class ModelWorkload {
    GENERATIVE_TEXT,
    EMBEDDING,
    RERANK,
    IMAGE_GENERATION,
    SPEECH,
    MUSIC,
    REALTIME,
    VIDEO,
    UNKNOWN,
}

enum class ModelCapability {
    REASONING,
    CHAT_ENDPOINT,
    VISION_INPUT,
    AUDIO_INPUT,
    AUDIO_OUTPUT,
    VIDEO_INPUT,
    TOOL_CALLING,
    STRUCTURED_OUTPUT,
    PROMPT_CACHING,
    COMPUTER_USE,
    WEB_ACCESS,
}

enum class SupportState {
    SUPPORTED,
    UNSUPPORTED,
    UNKNOWN,
}

enum class MetadataSource {
    USER,
    PROVIDER,
    INFINITY_OVERRIDE,
    MODELS_DEV,
    LITELLM,
    OPENROUTER,
    FAMILY,
    FALLBACK,
}

data class ModelMetadataRecord(
    val canonicalModelId: String,
    val exactAliases: Set<String>,
    val displayName: String,
    val familyName: String?,
    val workload: ModelWorkload,
    val capabilities: Map<ModelCapability, SupportState>,
    val contextTokens: Int?,
    val inputTokens: Int?,
    val outputTokens: Int?,
    val knowledgeCutoff: String?,
    val source: MetadataSource,
    val providerScope: String? = null,
    val releaseDate: String? = null,
    val lastUpdated: String? = null,
    val deprecationDate: String? = null,
    val status: String? = null,
    val pricing: ModelPricing? = null,
)

data class ModelMetadataOverride(
    val displayName: String? = null,
    val workload: ModelWorkload? = null,
    val capabilities: Map<ModelCapability, SupportState> = emptyMap(),
    val contextTokens: Int? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val pricing: ModelPricing? = null,
    val reasoningMetadata: ProviderReasoningMetadata? = null,
)

data class ResolvedModelMetadata(
    val remoteModelId: String,
    val canonicalModelId: String?,
    val offeringId: String? = null,
    val displayName: String,
    val familyName: String?,
    val workload: ModelWorkload,
    val capabilities: Map<ModelCapability, SupportState>,
    val contextTokens: Int?,
    val inputTokens: Int?,
    val outputTokens: Int?,
    val knowledgeCutoff: String?,
    val sourceByField: Map<String, MetadataSource>,
    val diagnostics: Set<String> = emptySet(),
    val releaseDate: String? = null,
    val lastUpdated: String? = null,
    val deprecationDate: String? = null,
    val status: String? = null,
    val pricing: ModelPricing? = null,
)

private val modelPricingFields = setOf(
    "inputPerMillion", "outputPerMillion", "cacheReadPerMillion",
    "cacheWritePerMillion", "cacheWriteLongTtlPerMillion",
)

internal fun JsonElement?.parseModelPricing(strictFields: Boolean = false): ModelPricing? {
    if (this == null || this is JsonNull) return null
    val fields = this as? JsonObject ?: throw IllegalArgumentException("pricing 必须是对象")
    require(!strictFields || modelPricingFields.containsAll(fields.keys)) { "pricing 含有未知字段" }
    fun price(name: String): Double? {
        val value = fields[name] ?: return null
        return (value as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
            ?: throw IllegalArgumentException("pricing.$name 必须是数值")
    }
    return ModelPricing(
        inputPerMillion = requireNotNull(price("inputPerMillion")) { "pricing 缺少 inputPerMillion" },
        outputPerMillion = requireNotNull(price("outputPerMillion")) { "pricing 缺少 outputPerMillion" },
        cacheReadPerMillion = price("cacheReadPerMillion"),
        cacheWritePerMillion = price("cacheWritePerMillion"),
        cacheWriteLongTtlPerMillion = price("cacheWriteLongTtlPerMillion"),
    )
}
