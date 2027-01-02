package com.promenar.infinity.domain.capability

import java.util.Collections
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 协议 1 保留原有的宿主兼容区间，协议 2 仅接受新版声明。 */
internal fun requirePluginProtocol(minProtocol: Int, maxProtocol: Int) {
    require((minProtocol == 1 && maxProtocol >= 1) || (minProtocol == 2 && maxProtocol == 2))
}

/** 目录只接受按整包摘要生成的首块地址，后续地址始终由宿主推导。 */
internal fun pluginObjectUrl(sha256: String, block: Long) =
    "https://infinityware.work/plugins/objects/$sha256/$block.bin"

@kotlinx.serialization.Serializable
data class PluginEntry(
    val id: String,
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    val abis: List<String>,
    val minHostProtocol: Int,
    val maxHostProtocol: Int,
    val certSha256: String,
    val sha256: String,
    val sizeBytes: Long,
    val filename: String,
    val url: String?,
    val title: String? = null,
    val summary: String? = null,
)

/** 均以插件 ID 为键。新增相对于上次目录，可安装和可更新则相对于本机安装快照。 */
data class PluginDirectorySnapshot(
    val plugins: Map<String, PluginEntry> = emptyMap(),
    val added: Set<String> = emptySet(),
    val available: Set<String> = emptySet(),
    val updates: Set<String> = emptySet(),
)

/**
 * 每个渠道独立持有一个实例。目录仅作发现用途，证书摘要由宿主独立提供。
 * 安装前还须核对 APK 实际签名、文件摘要和包身份。读取失败不会替换当前快照。
 */
class PluginDirectory(trustedCertSha256: String, private val lab: Boolean = false) {
    private val certificate = trustedCertSha256.lowercase().also { require(DIGEST.matches(it)) }
    private val channel = if (lab) "lab" else "release"
    private val prefix = if (lab) "com.promenar.infinity.pluginlab." else "com.promenar.infinity.plugin."
    private val fields = if (lab) ENTRY_FIELDS else ENTRY_FIELDS + "url"
    private var highest = emptyMap<String, JsonObject>()
    private var initialized = false

    @Volatile
    var snapshot = PluginDirectorySnapshot()
        private set

    @Synchronized
    fun refresh(json: String, installed: Map<String, Long> = emptyMap()): PluginDirectorySnapshot =
        read(json, installed, restoring = false)

    /** 仅供宿主原子保存至当前渠道的私有存储。撤下的条目保留版本与原始清单，不再展示。 */
    @Synchronized
    fun exportHistory(): String = buildJsonObject {
        put("schemaVersion", 1)
        put("channel", channel)
        put("certSha256", certificate)
        put("plugins", JsonArray(highest.values.toList()))
        put("active", JsonArray(snapshot.plugins.keys.map { JsonPrimitive(it) }))
    }.toString()

    /** 启动时仅恢复一次，防止旧存档覆盖本次运行已接受的版本。 */
    @Synchronized
    fun restoreHistory(json: String, installed: Map<String, Long> = emptyMap()): PluginDirectorySnapshot {
        require(!initialized) { "已加载目录，不能再次恢复历史。" }
        return read(json, installed, restoring = true)
    }

    private fun read(json: String, installed: Map<String, Long>, restoring: Boolean): PluginDirectorySnapshot {
        val fieldCount = countFields(json)
        val root = Json.parseToJsonElement(json) as? JsonObject ?: invalid()
        require(root.keys == if (restoring) HISTORY_FIELDS else DIRECTORY_FIELDS)
        require(root.positive("schemaVersion") == 1L && root.text("channel") == channel)
        if (restoring) require(root.text("certSha256") == certificate)
        val rows = root["plugins"] as? JsonArray ?: invalid()
        require(fieldCount == root.size + rows.sumOf { (it as? JsonObject)?.size ?: invalid() }) { "目录字段缺失或重复。" }
        val next = highest.toMutableMap()
        val parsed = linkedMapOf<String, PluginEntry>()
        for (row in rows) {
            val raw = row as? JsonObject ?: invalid()
            val entry = parse(raw)
            val id = entry.id
            require(parsed.put(id, entry) == null) { "目录包含重复插件。" }
            if (!restoring) {
                require(entry.versionCode >= (installed[id] ?: 0L)) { "目录版本低于本机已安装版本。" }
                val prior = highest[id]
                require(prior == null || entry.versionCode > prior.positive("versionCode") || raw == prior ||
                    (!lab && entry.url == pluginObjectUrl(entry.sha256, 0) &&
                        prior.text("url").startsWith(DOWNLOAD) && raw - "url" == prior - "url")
                ) {
                    "不允许回退或替换同版本插件。"
                }
            }
            next[id] = raw
        }
        val visible = if (restoring) {
            val ids = (root["active"] as? JsonArray ?: invalid()).map { it.stringValue() }
            require(ids.distinct().size == ids.size && ids.all { it in parsed })
            ids.associateWith { parsed.getValue(it) }
        } else parsed
        if (!lab) require(visible.values.map { it.url }.toSet().size == visible.size) { "发布资产地址重复。" }
        val result = PluginDirectorySnapshot(
            plugins = Collections.unmodifiableMap(visible),
            added = if (restoring) emptySet() else Collections.unmodifiableSet(visible.keys - snapshot.plugins.keys),
            available = Collections.unmodifiableSet(visible.keys - installed.keys),
            updates = Collections.unmodifiableSet(visible.filter { (id, entry) ->
                installed[id]?.let { it < entry.versionCode } == true
            }.keys),
        )
        highest = next
        initialized = true
        snapshot = result
        return result
    }

    private fun parse(row: JsonObject): PluginEntry {
        val listing = !lab && row.keys == fields + setOf("title", "summary")
        require(row.keys == fields || listing)
        fun display(key: String, limit: Int): String? = if (!listing) null else row.text(key).also { value ->
            require(value.isNotBlank() && value == value.trim() && value.codePointCount(0, value.length) <= limit)
            require(value.none { it.isISOControl() || it.category in setOf(CharCategory.FORMAT,
                CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR) })
        }
        val id = row.text("id")
        require(ID.matches(id) && row.text("packageName") == prefix + id)
        val code = row.positive("versionCode")
        val version = row.text("versionName")
        require(code <= 2_100_000_000L && VERSION.matches(version))
        val minimum = row.positive("minHostProtocol")
        val maximum = row.positive("maxHostProtocol")
        require(row.positive("minSdk") == 31L && minimum <= Int.MAX_VALUE && maximum <= Int.MAX_VALUE)
        requirePluginProtocol(minimum.toInt(), maximum.toInt())
        if (minimum == 1L) require(row.positive("sizeBytes") <= 4L * 1024 * 1024)
        val sha = row.text("sha256")
        require(row.text("certSha256") == certificate && DIGEST.matches(sha))
        val abis = (row["abis"] as? JsonArray ?: invalid()).map { it.stringValue() }
        require(abis.isEmpty() || abis == listOf("arm64-v8a"))
        require((id != "office" || abis.isEmpty()) && (id != "runtime" || abis.isNotEmpty()))
        val filename = row.text("filename")
        require(FILENAME.matches(filename))
        val url = if (lab) null else row.text("url").also {
            require(!filename.contains("debug", true) && !filename.contains("pluginlab", true))
            if (it != pluginObjectUrl(sha, 0)) {
                val tag = it.removePrefix(DOWNLOAD).substringBefore('/')
                require(TAG.matches(tag) && it == "$DOWNLOAD$tag/$filename")
            }
        }
        return PluginEntry(
            id, prefix + id, code, version, 31, Collections.unmodifiableList(abis), minimum.toInt(), maximum.toInt(),
            certificate, sha, row.positive("sizeBytes"), filename, url, display("title", 32), display("summary", 96),
        )
    }

    private companion object {
        const val DOWNLOAD = "https://github.com/Promenar/Infinity-Deck/releases/download/"
        const val SEGMENT = "[A-Za-z0-9][A-Za-z0-9._-]{0,127}"
        val TAG = Regex(SEGMENT)
        val FILENAME = Regex("$SEGMENT[.]apk")
        val DIGEST = Regex("[0-9a-f]{64}")
        val ID = Regex("[a-z][a-z0-9_]{0,62}")
        val VERSION = Regex("[0-9]+[.][0-9]+[.][0-9]+")
        val DIRECTORY_FIELDS = setOf("schemaVersion", "channel", "plugins")
        val HISTORY_FIELDS = DIRECTORY_FIELDS + setOf("certSha256", "active")
        val ENTRY_FIELDS = setOf(
            "id", "packageName", "versionCode", "versionName", "minSdk", "abis", "minHostProtocol",
            "maxHostProtocol", "certSha256", "sha256", "sizeBytes", "filename",
        )

        fun invalid(): Nothing = throw IllegalArgumentException("插件目录格式错误。")

        fun JsonElement.stringValue(): String = (this as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid()

        fun JsonObject.text(field: String): String = this[field]?.stringValue() ?: invalid()

        fun JsonObject.positive(field: String): Long {
            val value = this[field] as? JsonPrimitive ?: invalid()
            val number = value.content.toLongOrNull() ?: invalid()
            require(!value.isString && number > 0L && number.toString() == value.content)
            return number
        }

        // JSON 树会合并重名字段。按固定结构核对原文中的成员数，同时限制解析前的嵌套深度。
        fun countFields(json: String): Int {
            var count = 0
            var depth = 0
            var quoted = false
            var escaped = false
            for (char in json) {
                when {
                    escaped -> escaped = false
                    quoted && char == '\\' -> escaped = true
                    char == '"' -> quoted = !quoted
                    quoted -> continue
                    char == ':' -> count++
                    char == '{' || char == '[' -> require(++depth <= 4)
                    char == '}' || char == ']' -> require(--depth >= 0)
                }
            }
            require(!quoted && depth == 0)
            return count
        }
    }
}
