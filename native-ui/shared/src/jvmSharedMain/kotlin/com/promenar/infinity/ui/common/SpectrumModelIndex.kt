package com.promenar.infinity.ui.common

import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState

internal data class SpectrumLabels(
    val types: Map<String, String>,
    val features: Map<ModelCapability, String>,
    val unknownContext: String,
    val unknownFeatures: String,
    val noFeatures: String,
    val separator: String,
)

internal class SpectrumModelEntry(
    val model: ModelSelectionUiModel,
    val provider: String,
    val id: String,
    labels: SpectrumLabels,
) {
    val name = model.displayName.ifBlank { id }
    val context = model.contextTokens?.takeIf { it > 0 }
    val contextLabel = formatModelSelectionContextShort(context) ?: labels.unknownContext
    val typeKey = model.normalizedTypeKey()
    val kind = labels.types.getValue(typeKey)
    val known = labels.features.keys.filter { model.capabilityStates[it] == SupportState.SUPPORTED }
    val description = known.joinToString(labels.separator) { labels.features.getValue(it) }.ifEmpty {
        if (labels.features.keys.all { model.capabilityStates[it] == SupportState.UNSUPPORTED }) {
            labels.noFeatures
        } else {
            labels.unknownFeatures
        }
    }
    val search = listOf(
        name, id, model.providerName, provider, model.providerId, model.selectionId,
        kind, typeKey, if (model.workload == ModelWorkload.GENERATIVE_TEXT) labels.types.getValue("chat") else "",
        contextLabel, context?.toString().orEmpty(), description, model.workload.name, known.joinToString(" ") { it.name },
    ).joinToString(" ").lowercase()
}

private val termSeparator = Regex("\\s+")

/** 对用途允许的完整集合建索引。筛选不改变容量基准、来源标识或同容量行的相对次序。 */
internal class SpectrumModelIndex(
    models: List<ModelSelectionUiModel>,
    labels: SpectrumLabels,
    providerName: (ModelSelectionUiModel) -> String,
) {
    val rows: List<SpectrumModelEntry>
    val providers: List<String>
    val available: List<ModelCapability>
    val upperBound: Int

    init {
        val names = models.map(providerName)
        val origins = models.indices.groupBy({ names[it] }, { models[it].providerId })
            .mapValues { (_, ids) -> ids.distinct().size }
        val sources = models.mapIndexed { i, model ->
            val name = names[i]
            val key = model.providerId
            if (origins.getValue(name) > 1 && key.isNotBlank() && key != name) "$name / $key" else name
        }
        val remotes = models.map { it.remoteModelId.ifBlank { it.selectionId.substringAfter("::") } }
        val duplicates = models.indices.groupingBy { sources[it] to remotes[it] }.eachCount()
        rows = models.mapIndexed { i, model ->
            val remote = remotes[i]
            val duplicate = duplicates.getValue(sources[i] to remote) > 1
            val id = if (duplicate && model.selectionId != remote) "${model.selectionId} / $remote" else remote
            SpectrumModelEntry(model, sources[i], id, labels)
        }.sortedByDescending { it.context }
        providers = sources.distinct()
        available = labels.features.keys.filter { capability -> rows.any { capability in it.known } }
        upperBound = rows.firstOrNull()?.context ?: 0
    }

    fun filter(
        query: String,
        features: Set<ModelCapability> = emptySet(),
        origin: String? = null,
    ): List<SpectrumModelEntry> {
        if (query.isBlank() && features.isEmpty() && origin == null) return rows
        val terms = query.lowercase().trim().split(termSeparator).filter { it.isNotEmpty() }
        return rows.filter { entry ->
            (origin == null || entry.provider == origin) &&
                entry.known.containsAll(features) && terms.all { it in entry.search }
        }
    }
}
