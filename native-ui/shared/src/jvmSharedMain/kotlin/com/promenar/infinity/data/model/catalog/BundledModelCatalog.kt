package com.promenar.infinity.data.model.catalog

import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.utils.InfinityLogger
import java.util.Collections
import java.util.concurrent.locks.ReentrantLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

class BundledModelCatalog private constructor(
    records: Collection<ModelMetadataRecord>,
    val localRecommendations: List<LocalModelRecommendation> = emptyList(),
) {
    val records: List<ModelMetadataRecord> = Collections.unmodifiableList(
        records.map(ModelMetadataRecord::immutableCopy),
    )

    private val exactCandidatesById: Map<String, List<ModelMetadataRecord>> = Collections.unmodifiableMap(
        buildMap<String, MutableList<ModelMetadataRecord>> {
            records.forEach { record ->
                addCandidate(record.canonicalModelId, record)
                record.exactAliases.forEach { alias -> addCandidate(alias, record) }
            }
        }.mapValues { (_, candidates) ->
            Collections.unmodifiableList(candidates.distinct().map(ModelMetadataRecord::immutableCopy))
        },
    )

    fun findExact(remoteModelId: String): ModelMetadataRecord? =
        exactCandidatesById[normalizeRemoteModelId(remoteModelId)]
            ?.singleOrNull()
            ?.immutableCopy()

    private fun MutableMap<String, MutableList<ModelMetadataRecord>>.addCandidate(
        alias: String,
        record: ModelMetadataRecord,
    ) {
        getOrPut(normalizeRemoteModelId(alias)) { mutableListOf() }.add(record)
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

        fun load(assets: PlatformAssets): BundledModelCatalog {
            val recommendations = runCatching {
                LocalModelRecommendation.fromJson(assets.readText("model-catalog/local-model-recommendations.json"))
            }.getOrElse { error ->
                InfinityLogger.logError("local_model_catalog_load_failed", error)
                emptyList()
            }
            return runCatching {
                fromJson(assets.readText("model-catalog/models-dev.normalized.json"), recommendations)
            }.getOrElse { error ->
                InfinityLogger.logError("model_catalog_load_failed", error)
                BundledModelCatalog(emptyList(), recommendations)
            }
        }

        internal fun fromJson(
            source: String,
            localRecommendations: List<LocalModelRecommendation> = emptyList(),
        ): BundledModelCatalog = BundledModelCatalog(
            json.decodeFromString<List<BundledCatalogRecord>>(source).map(BundledCatalogRecord::toRecord),
            Collections.unmodifiableList(localRecommendations.toList()),
        )

        internal fun fromRecords(records: Collection<ModelMetadataRecord>): BundledModelCatalog =
            BundledModelCatalog(records)
    }
}

object ModelCatalogRuntime {
    private val initializationLock = Any()
    private val testStateLock = ReentrantLock()

    @Volatile
    private var initialized = false

    @Volatile
    var resolver: ModelMetadataResolver = ModelMetadataResolver()
        private set

    private var bundledRecommendations: List<LocalModelRecommendation> = emptyList()
    private var publishedRecommendations: List<LocalModelRecommendation> = emptyList()
    private val localRecommendationsValue = MutableStateFlow<List<LocalModelRecommendation>>(emptyList())
    val localRecommendationsFlow: StateFlow<List<LocalModelRecommendation>> = localRecommendationsValue.asStateFlow()
    val localRecommendations: List<LocalModelRecommendation> get() = localRecommendationsValue.value

    fun initialize(assets: PlatformAssets) = initialize { BundledModelCatalog.load(assets) }

    internal fun initialize(load: () -> BundledModelCatalog) {
        if (initialized) return
        synchronized(initializationLock) {
            if (initialized) return
            resolver = runCatching {
                val catalog = load()
                val replacement = resolverFor(catalog)
                bundledRecommendations = catalog.localRecommendations
                replacement
            }.getOrElse { error ->
                InfinityLogger.logError("model_catalog_load_failed", error)
                resolverFor(null)
            }
            refreshLocalRecommendations()
            initialized = true
        }
    }

    internal fun resolverFor(catalog: BundledModelCatalog?): ModelMetadataResolver = ModelMetadataResolver(
        catalog?.records.orEmpty() + INFINITY_EXACT_MODEL_OVERRIDES.values,
    )

    internal fun resolverForPublished(catalog: PublishedModelCatalog): ModelMetadataResolver =
        ModelMetadataResolver(catalog.records + INFINITY_EXACT_MODEL_OVERRIDES.values)

    internal fun installPublished(catalog: PublishedModelCatalog) {
        val replacement = resolverForPublished(catalog)
        synchronized(initializationLock) {
            resolver = replacement
            publishedRecommendations = catalog.localRecommendations
            refreshLocalRecommendations()
        }
    }

    private fun refreshLocalRecommendations() {
        localRecommendationsValue.value = mergeLocalRecommendations(
            published = publishedRecommendations,
            bundled = bundledRecommendations,
        )
    }

    /**
     * 合并远端热更新与内置本地推荐目录：
     * - 远端目录为空时回退内置目录；
     * - 远端目录完全缺少 mmproj 时，按主模型文件名补齐内置视觉编码器和 vision 能力；
     * - 远端目录已含桌面专属条目时保留远端条目范围；
     * - 若本机缓存的远端目录仍是桌面端上线前的旧快照（不含桌面专属条目），保留远端通用条目并补齐内置桌面专属高阶条目。
     */
    internal fun mergeLocalRecommendations(
        published: List<LocalModelRecommendation>,
        bundled: List<LocalModelRecommendation>,
    ): List<LocalModelRecommendation> {
        val compatiblePublished = compatibleLocalRecommendations(published)
        val compatibleBundled = compatibleLocalRecommendations(bundled)
        if (compatiblePublished.isEmpty()) return compatibleBundled
        val bundledWithMmproj = compatibleBundled.filter { it.mmproj != null }
        val mergedPublished = if (compatiblePublished.none { it.mmproj != null } && bundledWithMmproj.isNotEmpty()) {
            Collections.unmodifiableList(compatiblePublished.map { recommendation ->
                // 主模型文件名必须一致，避免给已更换文件的同 ID 条目绑定旧视觉编码器。
                val mmproj = findRecommendationByFilename(bundledWithMmproj, recommendation.filename)?.mmproj
                    ?: return@map recommendation
                val defaults = recommendation.defaults
                recommendation.copy(
                    mmproj = mmproj,
                    defaults = if ("vision" in defaults.capabilities) defaults else defaults.copy(
                        capabilities = Collections.unmodifiableList(defaults.capabilities + "vision"),
                    ),
                )
            })
        } else {
            compatiblePublished
        }
        if (mergedPublished.any { it.isDesktopExclusive() }) return mergedPublished
        val publishedIds = mergedPublished.mapTo(mutableSetOf()) { it.id.lowercase() }
        val supplementalDesktop = compatibleBundled.filter {
            it.isDesktopExclusive() && it.id.lowercase() !in publishedIds
        }
        return if (supplementalDesktop.isEmpty()) {
            mergedPublished
        } else {
            mergedPublished + supplementalDesktop
        }
    }

    private fun LocalModelRecommendation.isDesktopExclusive(): Boolean =
        LocalModelPlatform.DESKTOP in platforms && LocalModelPlatform.ANDROID !in platforms

    internal fun <T> withTestResolver(
        replacement: ModelMetadataResolver,
        block: () -> T,
    ): T = withTestState(replacement = replacement, initialized = true, block = block)

    internal fun <T> withUninitializedTestRuntime(block: () -> T): T = withTestState(
        replacement = ModelMetadataResolver(),
        initialized = false,
        block = block,
    )

    private fun <T> withTestState(
        replacement: ModelMetadataResolver,
        initialized: Boolean,
        block: () -> T,
    ): T {
        testStateLock.lock()
        val previous = synchronized(initializationLock) {
            RuntimeState(resolver, this.initialized, bundledRecommendations, publishedRecommendations).also {
                resolver = replacement
                this.initialized = initialized
                bundledRecommendations = emptyList()
                publishedRecommendations = emptyList()
                refreshLocalRecommendations()
            }
        }
        return try {
            block()
        } finally {
            synchronized(initializationLock) {
                resolver = previous.resolver
                this.initialized = previous.initialized
                bundledRecommendations = previous.bundledRecommendations
                publishedRecommendations = previous.publishedRecommendations
                refreshLocalRecommendations()
            }
            testStateLock.unlock()
        }
    }

    private data class RuntimeState(
        val resolver: ModelMetadataResolver,
        val initialized: Boolean,
        val bundledRecommendations: List<LocalModelRecommendation>,
        val publishedRecommendations: List<LocalModelRecommendation>,
    )
}

@Serializable
private data class BundledCatalogRecord(
    val canonicalModelId: String,
    val displayName: String,
    val family: String? = null,
    val reasoning: Boolean? = null,
    val tool_call: Boolean? = null,
    val structured_output: Boolean? = null,
    val prompt_caching: Boolean? = null,
    val web_search: Boolean? = null,
    val computer_use: Boolean? = null,
    val contextTokens: Int? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val knowledge: String? = null,
    val release_date: String? = null,
    val last_updated: String? = null,
    val deprecation_date: String? = null,
    val status: String? = null,
    val modalities: BundledModalities? = null,
    val pricing: JsonElement? = null,
) {
    fun toRecord(): ModelMetadataRecord {
        val shortId = canonicalModelId.substringAfter('/', canonicalModelId)
        val outputModalities = modalities?.output.orEmpty()
        val resolvedWorkload = outputModalities.toWorkload(shortId)
        val hideTextContext = resolvedWorkload in setOf(ModelWorkload.SPEECH, ModelWorkload.MUSIC, ModelWorkload.REALTIME)
        return ModelMetadataRecord(
            canonicalModelId = canonicalModelId,
            exactAliases = setOf(canonicalModelId, shortId),
            displayName = displayName,
            familyName = family,
            workload = resolvedWorkload,
            capabilities = buildMap {
                put(ModelCapability.REASONING, reasoning.toSupportState())
                put(ModelCapability.TOOL_CALLING, tool_call.toSupportState())
                put(ModelCapability.STRUCTURED_OUTPUT, structured_output.toSupportState())
                prompt_caching?.let { put(ModelCapability.PROMPT_CACHING, it.toSupportState()) }
                web_search?.let { put(ModelCapability.WEB_ACCESS, it.toSupportState()) }
                computer_use?.let { put(ModelCapability.COMPUTER_USE, it.toSupportState()) }
                modalities?.input.orEmpty().forEach { modality ->
                    modality.inputCapability()?.let { put(it, SupportState.SUPPORTED) }
                }
                if (resolvedWorkload !in setOf(ModelWorkload.SPEECH, ModelWorkload.MUSIC, ModelWorkload.REALTIME)) {
                    modalities?.output.orEmpty().forEach { modality ->
                        modality.outputCapability()?.let { put(it, SupportState.SUPPORTED) }
                    }
                }
                if (resolvedWorkload in setOf(ModelWorkload.SPEECH, ModelWorkload.MUSIC, ModelWorkload.REALTIME)) {
                    put(ModelCapability.CHAT_ENDPOINT, SupportState.UNSUPPORTED)
                }
            },
            contextTokens = if (hideTextContext) null else contextTokens,
            inputTokens = if (hideTextContext) null else inputTokens,
            outputTokens = if (hideTextContext) null else outputTokens,
            knowledgeCutoff = knowledge,
            source = MetadataSource.MODELS_DEV,
            releaseDate = release_date,
            lastUpdated = last_updated,
            deprecationDate = deprecation_date,
            status = status,
            pricing = pricing.parseModelPricing(),
        )
    }
}

@Serializable
private data class BundledModalities(
    val input: List<String> = emptyList(),
    val output: List<String> = emptyList(),
)

private fun Boolean?.toSupportState(): SupportState = when (this) {
    true -> SupportState.SUPPORTED
    false -> SupportState.UNSUPPORTED
    null -> SupportState.UNKNOWN
}

private fun String.inputCapability(): ModelCapability? = when (lowercase()) {
    "image" -> ModelCapability.VISION_INPUT
    "audio" -> ModelCapability.AUDIO_INPUT
    "video" -> ModelCapability.VIDEO_INPUT
    else -> null
}

private fun String.outputCapability(): ModelCapability? = when (lowercase()) {
    "audio" -> ModelCapability.AUDIO_OUTPUT
    else -> null
}

private fun Collection<String>.toWorkload(modelId: String = ""): ModelWorkload {
    val normalized = map(String::lowercase).toSet()
    val id = modelId.lowercase()
    return when {
        "realtime" in id || "native-audio" in id || Regex("""(?:^|[-_])live(?:$|[-_])""").containsMatchIn(id) -> ModelWorkload.REALTIME
        id.startsWith("lyria") || "music" in id -> ModelWorkload.MUSIC
        id.endsWith("-tts") || "-tts-" in id || id.startsWith("tts-") || id.startsWith("speech-") -> ModelWorkload.SPEECH
        "text" in normalized -> ModelWorkload.GENERATIVE_TEXT
        normalized == setOf("image") -> ModelWorkload.IMAGE_GENERATION
        normalized == setOf("audio") -> ModelWorkload.SPEECH
        normalized == setOf("video") -> ModelWorkload.VIDEO
        else -> ModelWorkload.UNKNOWN
    }
}

private fun ModelMetadataRecord.immutableCopy(): ModelMetadataRecord = copy(
    exactAliases = Collections.unmodifiableSet(exactAliases.toSet()),
    capabilities = Collections.unmodifiableMap(capabilities.toMap()),
)
