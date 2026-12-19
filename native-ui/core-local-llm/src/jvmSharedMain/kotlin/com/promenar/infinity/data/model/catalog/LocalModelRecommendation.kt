package com.promenar.infinity.data.model.catalog

import java.net.URI
import java.time.LocalDate
import java.util.Collections
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

const val LOCAL_LLAMA_ENGINE_BUILD = 12076

enum class LocalModelPurpose { RECORDING_ORGANIZE, CHAT, EMBEDDING, RERANK }

enum class LocalModelTier { BALANCED, LIGHT }

enum class LocalModelPlatform { ANDROID, DESKTOP }

enum class LocalModelBadge { RECOMMENDED, LIGHT, MOE, FLAGSHIP, UNCENSORED }

data class LocalModelDefaults(
    val workload: ModelWorkload,
    val type: String,
    val contextTokens: Int,
    val outputTokens: Int,
    val capabilities: List<String>,
    val recordingBatchCharBudget: Int? = null,
    val recordingOverviewCharBudget: Int? = null,
    val recordingMaxOutputTokens: Int? = null,
)

data class LocalModelProjectorSpec(
    val filename: String,
    val quantization: String,
    val bytes: Long,
    val sha256: String,
    val url: String,
    val fallbackUrls: List<String>,
)

data class LocalModelRecommendation(
    val id: String,
    val displayName: String,
    val family: String?,
    val purposes: List<LocalModelPurpose>,
    val tier: LocalModelTier,
    val minRamGb: Int,
    val minEngineBuild: Int,
    val quantization: String,
    val format: String,
    val filename: String,
    val revision: String,
    val bytes: Long,
    val sha256: String,
    val license: String,
    val url: String,
    val fallbackUrls: List<String>,
    val defaults: LocalModelDefaults,
    val platforms: Set<LocalModelPlatform> = setOf(LocalModelPlatform.ANDROID, LocalModelPlatform.DESKTOP),
    val badge: LocalModelBadge? = null,
    val mmproj: LocalModelProjectorSpec? = null,
) {
    val totalPackageBytes: Long get() = bytes + (mmproj?.bytes ?: 0L)

    companion object {
        private val filenamePattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]*\\.gguf", RegexOption.IGNORE_CASE)
        private val projectorFilenamePattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]*\\.gguf")
        private val digestPattern = Regex("[0-9a-f]{64}")

        /** 独立资产使用 schema v1，已发布目录使用可选的 localRecommendations 字段。 */
        fun fromJson(source: String): List<LocalModelRecommendation> {
            val root = Json.parseToJsonElement(source).requireObject("本地推荐模型目录")
            return when (root.integer("schemaVersion")) {
                1 -> {
                    val updatedAt = root.text("updatedAt")
                    require(runCatching { LocalDate.parse(updatedAt) }.isSuccess) { "本地推荐模型 updatedAt 必须为有效日期" }
                    parseRecommendations(root.array("recommendations"))
                }
                3 -> fromPublished(root)
                else -> throw IllegalArgumentException("本地推荐模型目录 schemaVersion 不受支持")
            }
        }

        fun fromPublished(root: JsonObject): List<LocalModelRecommendation> {
            if ("localRecommendations" !in root) return emptyList()
            return parseRecommendations(root.array("localRecommendations"))
        }

        private fun parseRecommendations(array: JsonArray): List<LocalModelRecommendation> {
            val recommendations = array.map { parseRecord(it.requireObject("本地推荐模型记录")) }
            require(recommendations.distinctBy { it.id.lowercase() }.size == recommendations.size) {
                "本地推荐模型 id 重复"
            }
            require(recommendations.distinctBy { it.filename.lowercase() }.size == recommendations.size) {
                "本地推荐模型 filename 重复"
            }
            val mainFilenames = recommendations.map { it.filename.lowercase() }.toSet()
            val projectors = mutableMapOf<String, LocalModelProjectorSpec>()
            val normalized = recommendations.map { recommendation ->
                val projector = recommendation.mmproj ?: return@map recommendation
                val key = projector.filename.lowercase()
                require(key !in mainFilenames) { "mmproj.filename 与主模型 filename 冲突" }
                val first = projectors.getOrPut(key) { projector }
                require(first.sha256 == projector.sha256 && first.bytes == projector.bytes) {
                    "mmproj.filename 对应的 sha256 或 bytes 不一致"
                }
                // 共享文件统一使用首次出现的拼写，兼容区分大小写的文件系统。
                recommendation.copy(mmproj = projector.copy(filename = first.filename))
            }
            return Collections.unmodifiableList(normalized)
        }

        private fun parseRecord(record: JsonObject): LocalModelRecommendation {
            val filename = record.text("filename")
            require(filenamePattern.matches(filename)) { "本地推荐模型 filename 非法" }
            val digest = record.text("sha256")
            require(digestPattern.matches(digest)) { "本地推荐模型 sha256 非法" }
            val format = record.text("format")
            require(format == "GGUF") { "本地推荐模型 format 必须为 GGUF" }
            val bytes = (record["bytes"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
            require(bytes != null && bytes > 0) { "本地推荐模型 bytes 必须为正整数" }
            val purposes = record.strings("purposes").map { purpose ->
                LocalModelPurpose.entries.firstOrNull { it.name.lowercase() == purpose }
                    ?: throw IllegalArgumentException("本地推荐模型 purposes 非法")
            }
            require(purposes.isNotEmpty() && purposes.distinct().size == purposes.size) { "本地推荐模型 purposes 非法" }
            val url = record.text("url").requireHttps()
            val fallbackUrls = record.strings("fallbackUrls").map { it.requireHttps() }
            require(url !in fallbackUrls) { "本地推荐模型 fallbackUrls 与主 URL 重复" }
            val platforms = if ("platforms" in record && record["platforms"] !is JsonNull) {
                val parsed = record.strings("platforms").map { raw ->
                    LocalModelPlatform.entries.firstOrNull { it.name.lowercase() == raw }
                        ?: throw IllegalArgumentException("本地推荐模型 platforms 非法")
                }
                require(parsed.isNotEmpty()) { "本地推荐模型 platforms 不能为空" }
                Collections.unmodifiableSet(parsed.toSet())
            } else {
                Collections.unmodifiableSet(setOf(LocalModelPlatform.ANDROID, LocalModelPlatform.DESKTOP))
            }
            val badge = record["badge"]
                ?.takeUnless { it is JsonNull }
                ?.let { raw ->
                    val name = (raw as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
                    // 未知 badge 值向前兼容忽略，不阻断整个热更新目录加载。
                    LocalModelBadge.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                }
            return LocalModelRecommendation(
                id = record.text("id"),
                displayName = record.text("displayName"),
                family = record["family"]?.takeUnless { it is JsonNull }?.let { record.text("family") },
                purposes = Collections.unmodifiableList(purposes),
                tier = LocalModelTier.entries.firstOrNull { it.name.lowercase() == record.text("tier") }
                    ?: throw IllegalArgumentException("本地推荐模型 tier 非法"),
                minRamGb = record.integer("minRamGb"),
                minEngineBuild = record.integer("minEngineBuild"),
                quantization = record.text("quantization"),
                format = format,
                filename = filename,
                revision = record.text("revision"),
                bytes = bytes,
                sha256 = digest,
                license = record.text("license"),
                url = url,
                fallbackUrls = Collections.unmodifiableList(fallbackUrls),
                defaults = parseDefaults(record["defaults"].requireObject("defaults")),
                platforms = platforms,
                badge = badge,
                mmproj = record["mmproj"]?.takeUnless { it is JsonNull }?.let {
                    parseProjector(it.requireObject("mmproj"), bytes)
                },
            )
        }

        private fun parseProjector(projector: JsonObject, mainBytes: Long): LocalModelProjectorSpec {
            val filename = projector.text("filename")
            require(projectorFilenamePattern.matches(filename)) { "mmproj.filename 非法" }
            val digest = projector.text("sha256")
            require(digestPattern.matches(digest)) { "mmproj.sha256 非法" }
            val bytes = (projector["bytes"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
            require(bytes != null && bytes > 0 && bytes <= Long.MAX_VALUE - mainBytes) {
                "mmproj.bytes 必须为正整数且安装包总大小不能溢出"
            }
            val quantization = projector.text("quantization")
            val url = projector.text("url").requireProjectorHttps()
            val fallbackUrls = projector.strings("fallbackUrls").map { it.requireProjectorHttps() }
            require(url !in fallbackUrls) { "mmproj.fallbackUrls 与主 URL 重复" }
            require((listOf(filename, quantization, url) + fallbackUrls).all { it.codePointCount(0, it.length) <= 512 }) {
                "mmproj 字符串长度超出目录限制"
            }
            return LocalModelProjectorSpec(
                filename, quantization, bytes, digest, url, Collections.unmodifiableList(fallbackUrls),
            )
        }

        private fun parseDefaults(defaults: JsonObject): LocalModelDefaults {
            val workload = setOf(ModelWorkload.GENERATIVE_TEXT, ModelWorkload.EMBEDDING, ModelWorkload.RERANK)
                .firstOrNull { it.name == defaults.text("workload") }
                ?: throw IllegalArgumentException("本地推荐模型 workload 非法")
            return LocalModelDefaults(
                workload = workload,
                type = defaults.text("type"),
                contextTokens = defaults.integer("contextTokens"),
                outputTokens = defaults.integer("outputTokens", minimum = 0),
                capabilities = Collections.unmodifiableList(defaults.strings("capabilities")),
                recordingBatchCharBudget = defaults.optionalPositiveInt("recordingBatchCharBudget"),
                recordingOverviewCharBudget = defaults.optionalPositiveInt("recordingOverviewCharBudget"),
                recordingMaxOutputTokens = defaults.optionalPositiveInt("recordingMaxOutputTokens"),
            )
        }

        private fun JsonElement?.requireObject(name: String): JsonObject =
            this as? JsonObject ?: throw IllegalArgumentException("$name 必须是对象")

        private fun JsonObject.text(name: String): String =
            (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("$name 必须是非空字符串")

        private fun JsonObject.integer(name: String, minimum: Int = 1): Int =
            (this[name] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it >= minimum }
                ?: throw IllegalArgumentException("$name 必须是大于等于 $minimum 的整数")

        private fun JsonObject.optionalPositiveInt(name: String): Int? =
            if (name in this) integer(name) else null

        private fun JsonObject.array(name: String): JsonArray =
            this[name] as? JsonArray ?: throw IllegalArgumentException("$name 必须是数组")

        private fun JsonObject.strings(name: String): List<String> {
            val items = array(name).map {
                (it as? JsonPrimitive)?.takeIf { item -> item.isString }?.content?.takeIf(String::isNotBlank)
                    ?: throw IllegalArgumentException("$name 必须是非空字符串数组")
            }
            require(items.distinct().size == items.size) { "$name 存在重复项" }
            return items
        }

        private fun String.requireHttps(): String {
            val uri = runCatching { URI(this) }.getOrNull()
            require(uri != null && uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() && uri.rawUserInfo == null && uri.port in -1..65535) {
                "本地推荐模型下载地址必须使用有效 HTTPS URL"
            }
            return this
        }

        private fun String.requireProjectorHttps(): String {
            requireHttps()
            val uri = URI(this)
            require(none { it.isWhitespace() || it.isISOControl() } &&
                (!uri.host.startsWith("[") || Regex("\\[[0-9A-Fa-f:.]+\\](?::[0-9]*)?").matches(uri.rawAuthority))) {
                "mmproj 下载地址必须使用有效 HTTPS URL"
            }
            return this
        }
    }
}

fun compatibleLocalRecommendations(
    recommendations: List<LocalModelRecommendation>,
    platform: LocalModelPlatform? = null,
): List<LocalModelRecommendation> =
    Collections.unmodifiableList(
        recommendations.filter { rec ->
            rec.minEngineBuild <= LOCAL_LLAMA_ENGINE_BUILD &&
                (platform == null || platform in rec.platforms)
        },
    )

/** 按用途、目标平台与当前本地推理引擎构建号过滤推荐模型清单。 */
fun filterRecommendationsByPurpose(
    recommendations: List<LocalModelRecommendation>,
    purpose: LocalModelPurpose,
    platform: LocalModelPlatform? = null,
): List<LocalModelRecommendation> =
    Collections.unmodifiableList(
        compatibleLocalRecommendations(recommendations, platform).filter { purpose in it.purposes },
    )

/** 按目标平台过滤并排序推荐清单：桌面端优先呈现桌面高阶推荐，移动端保持目录原序。 */
fun orderedRecommendationsForPlatform(
    recommendations: List<LocalModelRecommendation>,
    platform: LocalModelPlatform,
): List<LocalModelRecommendation> {
    val compatible = compatibleLocalRecommendations(recommendations, platform)
    if (platform != LocalModelPlatform.DESKTOP) return compatible
    val (desktopFirst, general) = compatible.partition {
        LocalModelPlatform.DESKTOP in it.platforms && LocalModelPlatform.ANDROID !in it.platforms
    }
    return Collections.unmodifiableList(desktopFirst + general)
}

/** 优先按平台、录音用途、引擎兼容性和设备内存档位选择，缺少目标档位时优先占用内存较小的模型。 */
fun selectPreferredRecordingRecommendation(
    recommendations: List<LocalModelRecommendation>,
    totalRamBytes: Long,
    platform: LocalModelPlatform = LocalModelPlatform.ANDROID,
): LocalModelRecommendation? {
    val recording = filterRecommendationsByPurpose(recommendations, LocalModelPurpose.RECORDING_ORGANIZE, platform)
    if (recording.isEmpty()) return null
    if (platform == LocalModelPlatform.DESKTOP) {
        val ramGb = (totalRamBytes / 1_000_000_000L).toInt()
        val desktopPreferred = recording.firstOrNull {
            LocalModelPlatform.ANDROID !in it.platforms && it.minRamGb <= ramGb
        }
        if (desktopPreferred != null) return desktopPreferred
    }
    val preferredTier = if (totalRamBytes >= 7_000_000_000L) LocalModelTier.BALANCED else LocalModelTier.LIGHT
    return recording.firstOrNull { it.tier == preferredTier }
        ?: recording.minByOrNull { it.minRamGb }
}

fun findRecommendationByFilename(
    recommendations: List<LocalModelRecommendation>,
    filename: String,
): LocalModelRecommendation? = recommendations.firstOrNull { it.filename.equals(filename, ignoreCase = true) }

/**
 * 合并远端热更新与内置本地推荐目录：
 * - 远端目录为空时回退内置目录；
 * - 远端目录完全缺少 mmproj 时，按主模型文件名补齐内置视觉编码器和 vision 能力；
 * - 远端目录已含桌面专属条目时保留远端条目范围；
 * - 若本机缓存的远端目录仍是桌面端上线前的旧快照（不含桌面专属条目），保留远端通用条目并补齐内置桌面专属高阶条目。
 */
fun mergeLocalRecommendations(
    published: List<LocalModelRecommendation>,
    bundled: List<LocalModelRecommendation>,
): List<LocalModelRecommendation> {
    val compatiblePublished = compatibleLocalRecommendations(published)
    val compatibleBundled = compatibleLocalRecommendations(bundled)
    if (compatiblePublished.isEmpty()) return compatibleBundled
    val bundledWithMmproj = compatibleBundled.filter { it.mmproj != null }
    val mergedPublished = if (compatiblePublished.none { it.mmproj != null } && bundledWithMmproj.isNotEmpty()) {
        Collections.unmodifiableList(
            compatiblePublished.map { recommendation ->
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
            },
        )
    } else {
        compatiblePublished
    }
    if (mergedPublished.any { it.isDesktopExclusiveRecommendation() }) return mergedPublished
    val publishedIds = mergedPublished.mapTo(mutableSetOf()) { it.id.lowercase() }
    val supplementalDesktop = compatibleBundled.filter {
        it.isDesktopExclusiveRecommendation() && it.id.lowercase() !in publishedIds
    }
    return if (supplementalDesktop.isEmpty()) {
        mergedPublished
    } else {
        Collections.unmodifiableList(mergedPublished + supplementalDesktop)
    }
}

private fun LocalModelRecommendation.isDesktopExclusiveRecommendation(): Boolean =
    LocalModelPlatform.DESKTOP in platforms && LocalModelPlatform.ANDROID !in platforms
