package com.promenar.infinity.data.story.interop

import com.promenar.infinity.data.story.catalog.StoryCharacterSoulCodec
import com.promenar.infinity.data.story.catalog.StoryCharacterSoulProfile
import com.promenar.infinity.data.story.lore.*
import kotlinx.serialization.json.*

enum class CardSpecVersion(val wireName: String, val wireVersion: String) {
    V2("chara_card_v2", "2.0"),
    V3("chara_card_v3", "3.0"),
}

data class ImportDiagnostics(val warnings: List<String> = emptyList())

data class ImportedCharacterCard(
    val card: ExportableCharacterCard,
    val specVersion: CardSpecVersion,
    val diagnostics: ImportDiagnostics = ImportDiagnostics(),
)

data class ExportableCharacterCard(
    val name: String,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val firstMessage: String = "",
    val alternateGreetings: List<String> = emptyList(),
    val messageExample: String = "",
    val systemPrompt: String = "",
    val postHistoryInstructions: String = "",
    val tags: List<String> = emptyList(),
    val creator: String = "",
    val characterVersion: String = "",
    val creatorNotes: String = "",
    val nickname: String? = null,
    val characterBook: Lorebook? = null,
    val introduction: String? = null,
    val secretNotes: String? = null,
    val modelOverride: JsonElement? = null,
    val ttsOverride: JsonElement? = null,
    val rawExtensionsJson: JsonObject = EmptyStoryObject,
    val rawSpecJson: JsonObject = EmptyStoryObject,
    val rawEnvelopeJson: JsonObject = EmptyStoryObject,
    val appearance: String? = null,
    val speechStyle: String? = null,
    val mannerisms: String? = null,
    val boundaries: String? = null,
)

object SillyTavernCardCodec {
    fun decode(json: String): ImportedCharacterCard {
        val root = StoryJson.decode(json).storyObject()
            ?: throw IllegalArgumentException("角色卡须为 JSON 对象。")
        val spec = CardSpecVersion.entries.firstOrNull { it.wireName == root["spec"].storyString() }
            ?: throw IllegalArgumentException("角色卡须使用酒馆 V2 或 V3 规格。")
        val wireVersion = (root["spec_version"] as? JsonPrimitive)?.content?.toDoubleOrNull()
        require(wireVersion != null && wireVersion.isFinite() && wireVersion >= spec.wireVersion.toDouble() &&
            wireVersion < spec.wireVersion.toDouble() + 1) { "角色卡 spec_version 与规格不符。" }
        val data = root["data"].storyObject() ?: throw IllegalArgumentException("角色卡缺少 data 对象。")
        val extensions = data.optionalObject("extensions") ?: EmptyStoryObject
        val app = extensions.optionalObject(APP_NAMESPACE) ?: EmptyStoryObject
        val soul = StoryCharacterSoulCodec.read(extensions)
        if (spec == CardSpecVersion.V3) data.optionalStrings("group_only_greetings")

        return ImportedCharacterCard(
            card = ExportableCharacterCard(
                name = data.optionalString("name") ?: throw IllegalArgumentException("角色卡缺少字符串 name。"),
                description = data.optionalString("description").orEmpty(),
                personality = data.optionalString("personality").orEmpty(),
                scenario = data.optionalString("scenario").orEmpty(),
                firstMessage = data.optionalString("first_mes").orEmpty(),
                alternateGreetings = data.optionalStrings("alternate_greetings"),
                messageExample = data.optionalString("mes_example").orEmpty(),
                systemPrompt = data.optionalString("system_prompt").orEmpty(),
                postHistoryInstructions = data.optionalString("post_history_instructions").orEmpty(),
                tags = data.optionalStrings("tags"),
                creator = data.optionalString("creator").orEmpty(),
                characterVersion = data.optionalString("character_version").orEmpty(),
                creatorNotes = data.optionalString("creator_notes").orEmpty(),
                nickname = data.optionalString("nickname"),
                characterBook = (data.optionalObject("character_book") ?: root["character_book"].storyObject())
                    ?.let(LorebookCodec::decodeElement),
                introduction = app.optionalString("introduction"),
                secretNotes = app.optionalString("secret_notes"),
                modelOverride = app["model_override"]?.takeUnless { it == JsonNull },
                ttsOverride = app["tts_override"]?.takeUnless { it == JsonNull },
                rawExtensionsJson = sanitizeAppMirror(extensions),
                appearance = soul.appearance.takeIf(String::isNotEmpty),
                speechStyle = soul.speechStyle.takeIf(String::isNotEmpty),
                mannerisms = soul.mannerisms.takeIf(String::isNotEmpty),
                boundaries = soul.boundaries.takeIf(String::isNotEmpty),
                rawSpecJson = JsonObject((data - DATA_KEYS).filterNot { (key, value) ->
                    key == "group_only_greetings" && value == JsonArray(emptyList())
                }),
                rawEnvelopeJson = safeEnvelopeExtras(root),
            ),
            specVersion = spec,
        )
    }

    fun encode(
        card: ExportableCharacterCard,
        specVersion: CardSpecVersion = CardSpecVersion.V3,
        includeSecrets: Boolean = false,
        includeAppOverrides: Boolean = false,
    ): String = StoryJson.encode(buildJsonObject {
        safeEnvelopeExtras(card.rawEnvelopeJson).forEach { (key, value) -> put(key, value) }
        put("spec", specVersion.wireName)
        put("spec_version", specVersion.wireVersion)
        put("data", buildJsonObject {
            (card.rawSpecJson - DATA_KEYS).forEach { (key, value) -> put(key, value) }
            put("name", card.name)
            put("description", card.description)
            put("personality", card.personality)
            put("scenario", card.scenario)
            put("first_mes", card.firstMessage)
            put("alternate_greetings", card.alternateGreetings.storyJsonArray())
            put("mes_example", card.messageExample)
            put("system_prompt", card.systemPrompt)
            put("post_history_instructions", card.postHistoryInstructions)
            put("tags", card.tags.storyJsonArray())
            put("creator", card.creator)
            put("character_version", card.characterVersion)
            put("creator_notes", card.creatorNotes)
            card.nickname?.let { put("nickname", it) }
            if (specVersion == CardSpecVersion.V3) {
                put("group_only_greetings", card.rawSpecJson.optionalStrings("group_only_greetings").storyJsonArray())
            }
            card.characterBook?.let { book ->
                val exportBook = if (includeSecrets) book else book.copy(entries = book.entries.filter { it.visibleRoles == null })
                put("character_book", LorebookCodec.encodeElement(exportBook, LorebookFormat.CHARACTER_BOOK, specVersion == CardSpecVersion.V3))
            }
            val storedSoul = StoryCharacterSoulCodec.read(card.rawExtensionsJson)
            val soul = StoryCharacterSoulProfile(
                card.appearance ?: storedSoul.appearance, card.speechStyle ?: storedSoul.speechStyle,
                card.mannerisms ?: storedSoul.mannerisms, card.boundaries ?: storedSoul.boundaries,
            )
            val extensions = if (soul == storedSoul) card.rawExtensionsJson
                else StoryCharacterSoulCodec.write(card.rawExtensionsJson, soul)
            put("extensions", buildJsonObject {
                (extensions - APP_NAMESPACE).forEach { (key, value) -> put(key, value) }
                val app = buildJsonObject {
                    (extensions[APP_NAMESPACE].storyObject().orEmpty() - APP_KEYS)
                        .forEach { (key, value) -> put(key, value) }
                    card.introduction?.let { put("introduction", it) }
                    if (includeSecrets) card.secretNotes?.let { put("secret_notes", it) }
                    if (includeAppOverrides) {
                        card.modelOverride?.let { put("model_override", it) }
                        card.ttsOverride?.let { put("tts_override", it) }
                    }
                }
                if (app.isNotEmpty()) put(APP_NAMESPACE, app)
            })
        })
    })

    private fun sanitizeAppMirror(extensions: JsonObject): JsonObject {
        val app = JsonObject(extensions[APP_NAMESPACE].storyObject().orEmpty() - APP_KEYS)
        val remaining = (extensions - APP_NAMESPACE).toMutableMap()
        if (app.isNotEmpty()) remaining[APP_NAMESPACE] = app
        return JsonObject(remaining)
    }

    private fun safeEnvelopeExtras(root: JsonObject): JsonObject {
        val raw = (root - ENVELOPE_KEYS).toMutableMap()
        val extensions = root["extensions"].storyObject()?.let(::sanitizeAppMirror)
        if (!extensions.isNullOrEmpty()) raw["extensions"] = extensions
        return JsonObject(raw)
    }

    private fun JsonObject.optionalObject(key: String): JsonObject? = this[key]?.takeUnless { it == JsonNull }?.let {
        it.storyObject() ?: throw IllegalArgumentException("角色卡字段 $key 须为对象。")
    }

    private fun JsonObject.optionalString(key: String): String? = this[key]?.takeUnless { it == JsonNull }?.let {
        it.storyString() ?: throw IllegalArgumentException("角色卡字段 $key 须为字符串。")
    }

    private fun JsonObject.optionalStrings(key: String): List<String> = this[key]?.takeUnless { it == JsonNull }?.let {
        it.storyStrings() ?: throw IllegalArgumentException("角色卡字段 $key 须为字符串数组。")
    }.orEmpty()

    private const val APP_NAMESPACE = "infinity_deck"
    private val APP_KEYS = setOf("introduction", "secret_notes", "model_override", "tts_override")
    private val DATA_KEYS = setOf(
        "name", "description", "personality", "scenario", "first_mes", "alternate_greetings", "mes_example",
        "system_prompt", "post_history_instructions", "tags", "creator", "character_version", "creator_notes",
        "nickname", "extensions", "character_book",
    )
    // 兼容酒馆 V2 常见的外壳镜像字段。扩展只由 data 中经授权的内容重建。
    private val ENVELOPE_KEYS = setOf("spec", "spec_version", "data", "extensions", "character_book")
}
