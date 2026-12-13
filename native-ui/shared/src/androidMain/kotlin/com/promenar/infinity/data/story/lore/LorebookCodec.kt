package com.promenar.infinity.data.story.lore

import kotlinx.serialization.json.*

enum class SecondaryLogic { AND_ANY, NOT_ALL, NOT_ANY, AND_ALL }
enum class LoreInsertionPosition { BEFORE_CHAR, AFTER_CHAR, BEFORE_HISTORY, AFTER_HISTORY }
enum class LorebookFormat { WORLD_INFO_OBJECT, WORLD_INFO_ARRAY, CHARACTER_BOOK, CHARACTER_BOOK_V3 }

data class LorebookEntry(
    val id: String,
    val name: String? = null,
    val content: String,
    val enabled: Boolean = true,
    val constant: Boolean = false,
    val selective: Boolean = false,
    val secondaryLogic: SecondaryLogic = SecondaryLogic.AND_ANY,
    val primaryKeys: List<String> = emptyList(),
    val secondaryKeys: List<String> = emptyList(),
    val caseSensitive: Boolean = false,
    val matchWholeWords: Boolean = false,
    val scanDepth: Int? = null,
    val priority: Int = 0,
    val insertionOrder: Int = 0,
    val insertionPosition: LoreInsertionPosition = LoreInsertionPosition.BEFORE_CHAR,
    val visibleRoles: List<String>? = null,
    val bindOrder: Int = 0,
    val rawExtensionsJson: JsonObject = EmptyStoryObject,
    val rawSpecJson: JsonObject = EmptyStoryObject,
)

data class Lorebook(
    val entries: List<LorebookEntry>,
    val name: String? = null,
    val description: String? = null,
    val scanDepth: Int? = null,
    val rawExtensionsJson: JsonObject = EmptyStoryObject,
    val rawSpecJson: JsonObject = EmptyStoryObject,
    val rawEnvelopeJson: JsonObject = EmptyStoryObject,
) {
    /** 绑定到房间时，词条级扫描深度优先，其余词条沿用本书设定。 */
    fun entriesForBinding(bindOrder: Int): List<LorebookEntry> =
        entries.map { it.copy(bindOrder = bindOrder, scanDepth = it.scanDepth ?: scanDepth) }
}

object LorebookCodec {
    fun decode(json: String): Lorebook = decodeElement(StoryJson.decode(json))

    fun encode(book: Lorebook, format: LorebookFormat = LorebookFormat.WORLD_INFO_OBJECT): String =
        StoryJson.encode(encodeElement(book, format))

    internal fun decodeElement(json: JsonElement): Lorebook {
        val root = when (json) {
            is JsonArray -> JsonObject(mapOf("entries" to json))
            is JsonObject -> json
            else -> throw IllegalArgumentException("世界书须为 JSON 对象或词条数组。")
        }
        val wrapped = root["spec"].storyString() == "lorebook_v3"
        val data = if (wrapped) root["data"].storyObject()
            ?: throw IllegalArgumentException("V3 世界书缺少 data 对象。") else root
        val source = when (val encoded = data["entries"]) {
            is JsonObject -> encoded.toList()
            is JsonArray -> encoded.mapIndexed { index, entry -> index.toString() to entry }
            else -> throw IllegalArgumentException("世界书缺少有效的 entries 对象或数组。")
        }.map { (fallbackId, value) ->
            val entry = value.storyObject() ?: throw IllegalArgumentException("世界书词条须为 JSON 对象。")
            EntrySource(fallbackId, entry["id"].entryId() ?: entry["uid"].entryId(), entry)
        }
        val explicitIds = source.mapNotNull { it.explicitId }
        val uniqueExplicitIds = explicitIds.toSet()
        require(uniqueExplicitIds.size == explicitIds.size) { "世界书存在重复的显式词条 ID。" }
        val reserved = uniqueExplicitIds.toMutableSet()
        reserved.addAll(source.filter { it.explicitId == null }.map { it.fallbackId })
        val entries = source.map { entry ->
            val id = entry.explicitId ?: if (entry.fallbackId in uniqueExplicitIds) {
                availableId(entry.fallbackId, reserved)
            } else entry.fallbackId
            decodeEntry(entry.data, id)
        }
        return Lorebook(
            entries = entries,
            name = data["name"].storyString(),
            description = data["description"].storyString(),
            scanDepth = (data["scan_depth"].storyInt() ?: data["scanDepth"].storyInt())?.coerceAtLeast(0),
            rawExtensionsJson = data["extensions"].storyObject() ?: EmptyStoryObject,
            rawSpecJson = JsonObject(data - setOf("entries", "name", "description", "scan_depth", "scanDepth", "extensions")),
            rawEnvelopeJson = if (wrapped) JsonObject(root - setOf("spec", "data")) else EmptyStoryObject,
        )
    }

    private data class EntrySource(val fallbackId: String, val explicitId: String?, val data: JsonObject)

    private fun availableId(base: String, reserved: MutableSet<String>): String {
        var suffix = 1
        while (true) {
            val candidate = "$base-${suffix++}"
            if (reserved.add(candidate)) return candidate
        }
    }

    private fun decodeEntry(entry: JsonObject, id: String): LorebookEntry {
        val extensions = entry["extensions"].storyObject() ?: EmptyStoryObject
        val name = entry["name"].storyString() ?: entry["comment"].storyString()
        val position = extensions["position"] ?: entry["position"]
        val raw = (entry - ENTRY_KEYS).toMutableMap()
        if (entry["use_regex"].storyBoolean() == false) raw.remove("use_regex")
        if (entry["comment"].storyString() != name && "comment" in entry) raw["comment"] = entry.getValue("comment")
        if (entry["uid"].entryId() != id && "uid" in entry) raw["uid"] = entry.getValue("uid")
        if (position != null && position.storyInt()?.let { it !in 0..3 } == true) raw["position"] = position
        return LorebookEntry(
            id = id,
            name = name,
            content = entry["content"].storyString() ?: throw IllegalArgumentException("世界书词条缺少字符串 content。"),
            enabled = entry["enabled"].storyBoolean() ?: !(entry["disable"].storyBoolean() ?: false),
            constant = entry["constant"].storyBoolean() ?: false,
            selective = entry["selective"].storyBoolean() ?: false,
            secondaryLogic = decodeLogic(entry["secondaryLogic"] ?: entry["selectiveLogic"]),
            primaryKeys = (entry["primaryKeys"] ?: entry["keys"] ?: entry["key"]).storyStrings().orEmpty(),
            secondaryKeys = (entry["secondaryKeys"] ?: entry["secondary_keys"] ?: entry["keysecondary"]).storyStrings().orEmpty(),
            caseSensitive = (entry["caseSensitive"] ?: entry["case_sensitive"] ?: extensions["case_sensitive"]).storyBoolean() ?: false,
            matchWholeWords = (entry["matchWholeWords"] ?: entry["match_whole_words"] ?: extensions["match_whole_words"]).storyBoolean() ?: false,
            scanDepth = (entry["scanDepth"] ?: entry["scan_depth"] ?: extensions["scan_depth"]).storyInt()?.coerceAtLeast(0),
            priority = entry["priority"].storyInt() ?: 0,
            insertionOrder = (entry["insertionOrder"] ?: entry["insertion_order"] ?: entry["order"]).storyInt() ?: 0,
            insertionPosition = decodePosition(entry["insertionPosition"] ?: position),
            visibleRoles = decodeAudience(entry["visibleRoles"], entry["visible_roles"], extensions["visible_roles"]),
            rawExtensionsJson = JsonObject(extensions - ENTRY_EXTENSION_KEYS),
            rawSpecJson = JsonObject(raw),
        )
    }

    internal fun encodeElement(book: Lorebook, format: LorebookFormat, embeddedV3: Boolean = false): JsonObject {
        val embedded = format == LorebookFormat.CHARACTER_BOOK || format == LorebookFormat.CHARACTER_BOOK_V3
        val entries = book.entries.map { encodeEntry(it, embedded, embeddedV3 || format == LorebookFormat.CHARACTER_BOOK_V3) }
        val encodedEntries = if (format == LorebookFormat.WORLD_INFO_OBJECT) {
            val indexed = linkedMapOf<String, JsonElement>()
            book.entries.forEachIndexed { index, entry ->
                require(indexed.put(entry.id, entries[index]) == null) { "对象格式的世界书存在重复词条 ID。" }
            }
            JsonObject(indexed)
        } else JsonArray(entries)
        val data = buildJsonObject {
            book.rawSpecJson.forEach { (key, value) -> put(key, value) }
            book.name?.let { put("name", it) }
            book.description?.let { put("description", it) }
            book.scanDepth?.let { put("scan_depth", it) }
            put("extensions", book.rawExtensionsJson)
            put("entries", encodedEntries)
        }
        return if (format == LorebookFormat.CHARACTER_BOOK_V3) buildJsonObject {
            book.rawEnvelopeJson.forEach { (key, value) -> put(key, value) }
            put("spec", "lorebook_v3")
            put("data", data)
        } else data
    }

    private fun encodeEntry(entry: LorebookEntry, embedded: Boolean, v3: Boolean): JsonObject = buildJsonObject {
        entry.rawSpecJson.forEach { (key, value) -> put(key, value) }
        val sourcePosition = entry.rawSpecJson["position"]?.takeIf { decodePosition(it) == entry.insertionPosition }
        val numberedPosition = sourcePosition ?: JsonPrimitive(entry.insertionPosition.ordinal)
        val id = entry.id.toLongOrNull()?.takeIf { it.toString() == entry.id }?.let(::JsonPrimitive) ?: JsonPrimitive(entry.id)
        put("id", id)
        put("content", entry.content)
        put("constant", entry.constant)
        put("selective", entry.selective)
        put("priority", entry.priority)
        put("selectiveLogic", entry.secondaryLogic.ordinal)
        entry.name?.let { put("name", it) }
        if (embedded) {
            put("keys", entry.primaryKeys.storyJsonArray())
            put("secondary_keys", entry.secondaryKeys.storyJsonArray())
            put("enabled", entry.enabled)
            put("insertion_order", entry.insertionOrder)
            put("case_sensitive", entry.caseSensitive)
            val before = entry.insertionPosition == LoreInsertionPosition.BEFORE_CHAR ||
                entry.insertionPosition == LoreInsertionPosition.BEFORE_HISTORY
            put("position", if (before) "before_char" else "after_char")
            if (v3) put("use_regex", entry.rawSpecJson["use_regex"].storyBoolean() ?: false)
            put("extensions", buildJsonObject {
                entry.rawExtensionsJson.forEach { (key, value) -> put(key, value) }
                put("position", numberedPosition)
                put("match_whole_words", entry.matchWholeWords)
                entry.scanDepth?.let { put("scan_depth", it) }
                entry.visibleRoles?.let { put("visible_roles", it.storyJsonArray()) }
            })
        } else {
            put("uid", entry.rawSpecJson["uid"] ?: id)
            (entry.rawSpecJson["comment"] ?: entry.name?.let(::JsonPrimitive))?.let { put("comment", it) }
            put("key", entry.primaryKeys.storyJsonArray())
            put("keysecondary", entry.secondaryKeys.storyJsonArray())
            put("disable", !entry.enabled)
            put("order", entry.insertionOrder)
            put("caseSensitive", entry.caseSensitive)
            put("matchWholeWords", entry.matchWholeWords)
            put("position", numberedPosition)
            entry.scanDepth?.let { put("scanDepth", it) }
            entry.visibleRoles?.let { put("visibleRoles", it.storyJsonArray()) }
            put("extensions", entry.rawExtensionsJson)
        }
    }

    private fun decodeAudience(vararg values: JsonElement?): List<String>? {
        val declared = values.filterNotNull().map {
            if (it == JsonNull) null else it.storyStrings()
                ?: throw IllegalArgumentException("世界书的可见角色须为字符串数组或 null。")
        }
        require(declared.map { it?.toSet() }.distinct().size <= 1) { "世界书存在相互冲突的可见角色声明。" }
        return declared.firstOrNull()
    }

    private fun decodeLogic(value: JsonElement?): SecondaryLogic =
        value.storyInt()?.let { SecondaryLogic.entries.getOrNull(it) }
            ?: SecondaryLogic.entries.firstOrNull { it.name.equals(value.storyString(), ignoreCase = true) }
            ?: SecondaryLogic.AND_ANY

    private fun decodePosition(value: JsonElement?): LoreInsertionPosition =
        value.storyInt()?.let {
            when (it) {
                0 -> LoreInsertionPosition.BEFORE_CHAR
                1 -> LoreInsertionPosition.AFTER_CHAR
                2, 4, 5 -> LoreInsertionPosition.BEFORE_HISTORY
                else -> LoreInsertionPosition.AFTER_HISTORY
            }
        } ?: LoreInsertionPosition.entries.firstOrNull { it.name.equals(value.storyString(), ignoreCase = true) }
        ?: LoreInsertionPosition.BEFORE_CHAR

    private fun JsonElement?.entryId(): String? = (this as? JsonPrimitive)
        ?.takeIf { it.isString || it.longOrNull != null }?.content?.takeIf { it.isNotEmpty() }

    private val ENTRY_EXTENSION_KEYS = setOf("position", "case_sensitive", "match_whole_words", "scan_depth", "visible_roles")
    private val ENTRY_KEYS = setOf(
        "id", "uid", "name", "comment", "content", "enabled", "disable", "constant", "selective", "secondaryLogic", "selectiveLogic",
        "primaryKeys", "keys", "key", "secondaryKeys", "secondary_keys", "keysecondary", "caseSensitive", "case_sensitive",
        "matchWholeWords", "match_whole_words", "scanDepth", "scan_depth", "priority", "insertionOrder", "insertion_order", "order",
        "insertionPosition", "position", "visibleRoles", "visible_roles", "extensions",
    )
}
