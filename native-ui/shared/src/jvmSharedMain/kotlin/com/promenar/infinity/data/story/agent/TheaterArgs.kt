package com.promenar.infinity.data.story.agent

import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateInputException
import com.promenar.infinity.data.state.StateValueNormalizer
import com.promenar.infinity.data.story.catalog.StoryInitialStateRuleDraft
import com.promenar.infinity.data.story.catalog.StoryInitialRelationDraft
import com.promenar.infinity.data.story.catalog.StoryInitialStateCardDraft
import com.promenar.infinity.data.story.catalog.StoryCanonSpoilerPolicy
import com.promenar.infinity.data.story.catalog.StoryExternalCollectionMount
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryInitialStateDraft
import com.promenar.infinity.data.story.catalog.STORY_HOST_DISPLAY_NAME
import com.promenar.infinity.data.story.catalog.STORY_HOST_PROFILE_ERROR
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import com.promenar.infinity.data.story.catalog.StoryIntentPov
import com.promenar.infinity.data.story.catalog.StoryPlayerInputMode
import com.promenar.infinity.data.story.catalog.StoryParticipationMode
import com.promenar.infinity.data.story.catalog.StoryNarrativeStyle
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.lore.LorebookCodec
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import kotlinx.serialization.json.*

internal class TheaterArgs(val json: JsonObject, private val path: String = "") {
    fun has(vararg keys: String): Boolean = keys.any { it in json }

    fun text(key: String): String? = read(key) {
        (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
    }

    fun multiline(key: String): String? = text(key)?.let(::normalizeMultiline)

    fun multilineList(key: String): List<String>? = strings(key)?.map(::normalizeMultiline)

    fun initialState(): StoryInitialStateDraft? = obj("initial_state")?.let { initial ->
        val issues = TheaterIssues()
        issues.read { initial.allowOnly("shared_title", "shared_fields", "player_title", "player_fields", "cards", "rules") }
        val title = issues.read { initial.text("shared_title")?.also {
            if (it.isBlank() || it.length > StateBoardEngine.MAX_TITLE) {
                initial.invalid("shared_title", "公共状态板标题须为 1～80 字", JsonPrimitive("公共状态"))
            }
        } }
        val shared = initial.stateFields("shared_fields", issues)
        val playerTitle = issues.read { initial.text("player_title")?.also {
            if (it.isBlank() || it.length > StateBoardEngine.MAX_TITLE) {
                initial.invalid("player_title", "主角状态板标题须为 1～80 字", JsonPrimitive("主角状态"))
            }
        } }
        val playerVisibility = mutableMapOf<String, StoryStateFieldVisibility>()
        val playerFields = initial.stateFields("player_fields", issues, playerVisibility,
            setOf(StoryStateFieldVisibility.PLAYER_PRIVATE, StoryStateFieldVisibility.GM_ONLY))
        val cards = issues.read { initial.objects("cards", required = false, issues = issues) }.orEmpty().map { card ->
            issues.read { card.allowOnly("actor_name", "participant_index", "fields") }
            val name = issues.read { card.text("actor_name")?.also {
                if (it.isBlank()) card.invalid("actor_name", "演员名称不能为空白", JsonPrimitive("演员名称"))
            } }
            val index = issues.read { card.integer("participant_index") }
            if (name == null && index == null || name != null && index != null) {
                issues.add(card.issue("participant_index", "演员名称与席位索引须提供其中一项", JsonPrimitive(0)))
            }
            val visibility = mutableMapOf<String, StoryStateFieldVisibility>()
            val fields = card.stateFields("fields", issues, visibility,
                setOf(StoryStateFieldVisibility.ACTOR_PLAYER, StoryStateFieldVisibility.ACTOR_SECRET,
                    StoryStateFieldVisibility.PUBLIC, StoryStateFieldVisibility.GM_ONLY))
            StoryInitialStateCardDraft(name, index, fields, visibility)
        }
        issues.check()
        StoryInitialStateDraft(title, shared, cards, playerTitle, playerFields, playerVisibility,
            initial.objects("rules", required = false).map { StoryInitialStateRuleDraft(it.json) })
    }

    fun initialRelations(): List<StoryInitialRelationDraft> = objects("initial_relations", required = false).map { item ->
        item.allowOnly("from", "to", "label", "attitude", "note", "visibility")
        fun reference(key: String): JsonElement {
            val ref = item.json[key] ?: item.missing(key)
            if (ref is JsonObject) {
                val nested = item.requiredObject(key)
                nested.allowOnly("target", "actor_name", "participant_index")
                nested.text("target"); nested.text("actor_name"); nested.integer("participant_index")
            } else if (ref !is JsonPrimitive || !ref.isString || ref.content.isBlank()) item.invalid(key, "关系目标须为字符串或席位引用对象")
            return ref
        }
        StoryInitialRelationDraft(reference("from"), reference("to"), item.required("label"),
            item.integer("attitude") ?: 0, item.text("note"),
            item.enum("visibility", StoryStateFieldVisibility.entries) ?: StoryStateFieldVisibility.PUBLIC)
    }

    private fun stateFields(
        key: String, issues: TheaterIssues, visibility: MutableMap<String, StoryStateFieldVisibility>? = null,
        allowedVisibility: Set<StoryStateFieldVisibility> = emptySet(),
    ): List<StateField> {
        val fields = issues.read { objects(key, required = false, issues = issues) }.orEmpty()
        if (fields.size > StateBoardEngine.MAX_FIELDS) {
            issues.add(issue(key, "状态字段最多 20 项", JsonArray(emptyList())))
        }
        val keys = mutableSetOf<String>()
        return fields.mapNotNull { field ->
            val allowed = listOf("key", "label", "type", "value", "unit") +
                listOfNotNull("visibility".takeIf { visibility != null })
            issues.read { field.allowOnly(*allowed.toTypedArray()) }
            val name = issues.read { field.required("key").also {
                if (!StateBoardEngine.keyPattern.matches(it) || it != field.text("key")) {
                    field.invalid("key", "须以字母开头，使用字母、数字、下划线或短横线，最多 40 字", JsonPrimitive("progress"))
                }
                if (!keys.add(it)) field.invalid("key", "同一状态板的字段 key 须唯一", JsonPrimitive("progress_2"))
            } }
            if (visibility != null && name != null) issues.read {
                field.text("visibility")?.let { raw ->
                    val selected = allowedVisibility.find { it.name == raw }
                        ?: field.invalid("visibility", "目标状态板不支持该字段可见域", JsonPrimitive(allowedVisibility.first().name))
                    visibility[name] = selected
                }
            }
            val label = issues.read {
                val text = field.text("label") ?: field.missing("label", JsonPrimitive("进度"))
                if (text.isBlank() || text.length > StateBoardEngine.MAX_LABEL) {
                    field.invalid("label", "字段标签须为 1～40 字", JsonPrimitive("进度"))
                }
                text
            }
            val type = issues.read { field.required("type").also {
                if (it !in StateBoardEngine.SUPPORTED_TYPES || it != field.text("type")) {
                    field.invalid("type", "字段类型须为 ${StateBoardEngine.SUPPORTED_TYPES.joinToString("、")}", JsonPrimitive("meter"))
                }
            } }
            val unit = issues.read { field.text("unit")?.takeUnless(String::isBlank)?.also {
                if (it.length > 16 || type != null && type !in setOf("number", "meter")) {
                    field.invalid("unit", "单位仅适用于 number 和 meter，最多 16 字", JsonNull)
                }
            } }
            if (type == null) return@mapNotNull null
            try {
                val normalized = StateValueNormalizer.definition(
                    StateField(name.orEmpty(), label.orEmpty(), type,
                        field.json["value"] ?: JsonNull, unit),
                )
                normalized
            } catch (rejected: StateInputException) {
                issues.add(rejected.theaterIssue(field.pointer("value")))
                null
            }
        }
    }

    fun nonBlank(key: String): String? = text(key)?.trim()?.also {
        if (it.isEmpty()) invalid(key, "参数 $key 不能为空", JsonPrimitive("名称"))
    }

    fun required(key: String): String = nonBlank(key) ?: missing(key)

    fun flag(key: String): Boolean? = read(key, JsonPrimitive(true)) {
        (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.booleanOrNull
    }

    fun requiredFlag(key: String): Boolean = flag(key) ?: missing(key, JsonPrimitive(true))

    fun integer(key: String): Int? = read(key, JsonPrimitive(0)) {
        (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.intOrNull
    }

    fun long(key: String): Long? = read(key, JsonPrimitive(0)) {
        (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.longOrNull
    }

    fun number(key: String): Double? = read(key, JsonPrimitive(0.8)) {
        (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.doubleOrNull?.takeIf(Double::isFinite)
    }

    fun obj(key: String): TheaterArgs? = read(key, JsonObject(emptyMap())) {
        (it as? JsonObject)?.let { TheaterArgs(it, pointer(key)) }
    }

    fun requiredObject(key: String): TheaterArgs = obj(key) ?: missing(key, JsonObject(emptyMap()))

    fun strings(key: String): List<String>? = read(key, JsonArray(listOf(JsonPrimitive("示例")))) { value ->
        (value as? JsonArray)?.mapIndexed { index, item ->
            (item as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
                ?: fail(theaterIssue(TheaterError.INVALID_ARGUMENT, "${pointer(key)}/$index", "须为字符串", item, JsonPrimitive("示例")))
        }
    }

    fun objects(key: String, required: Boolean = true, issues: TheaterIssues? = null): List<TheaterArgs> {
        val array = read(key, JsonArray(listOf(JsonObject(emptyMap())))) { it as? JsonArray }
            ?: return if (required) missing(key, JsonArray(emptyList())) else emptyList()
        return array.mapIndexedNotNull { index, element ->
            val itemPath = "${pointer(key)}/$index"
            if (element is JsonObject) TheaterArgs(element, itemPath)
            else {
                val issue = theaterIssue(TheaterError.INVALID_ARGUMENT, itemPath, "须为对象", element, JsonObject(emptyMap()))
                if (issues == null) fail(issue)
                issues.add(issue)
                null
            }
        }
    }

    fun <T : Enum<T>> enum(key: String, values: List<T>): T? = nonBlank(key)?.let { name ->
        values.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: invalid(key, "参数 $key 的选项无效", JsonPrimitive(values.first().name))
    }

    fun externalKnowledge(previous: StoryExternalKnowledgeConfig = StoryExternalKnowledgeConfig()): StoryExternalKnowledgeConfig? =
        obj("external_knowledge")?.let { args ->
            args.allowOnly("enabled", "graph_enabled", "spoiler_policy", "collections", "document_ids", "folder_ids",
                "gm_only_document_ids", "gm_only_folder_ids")
            val mounts = if (args.has("collections")) args.objects("collections").map { mount ->
                mount.allowOnly("collection_id", "cutoff_doc_id", "cutoff_ordinal")
                StoryExternalCollectionMount(mount.required("collection_id"), mount.nonBlank("cutoff_doc_id"),
                    mount.integer("cutoff_ordinal"))
            } else previous.collections
            previous.copy(
                enabled = args.flag("enabled") ?: previous.enabled,
                graphEnabled = args.flag("graph_enabled") ?: previous.graphEnabled,
                collections = mounts,
                documentIds = args.strings("document_ids") ?: previous.documentIds,
                folderIds = args.strings("folder_ids") ?: previous.folderIds,
                gmOnlyDocumentIds = args.strings("gm_only_document_ids") ?: previous.gmOnlyDocumentIds,
                gmOnlyFolderIds = args.strings("gm_only_folder_ids") ?: previous.gmOnlyFolderIds,
                spoilerPolicy = args.enum("spoiler_policy", StoryCanonSpoilerPolicy.entries) ?: previous.spoilerPolicy,
            )
        }

    fun budgetPreset(): StoryContextBudgetPreset? = enum("budget_preset", StoryContextBudgetPreset.entries)

    fun playerIntentPov(): StoryIntentPov? = enum("player_intent_pov", StoryIntentPov.entries)
    fun defaultInputMode(): StoryPlayerInputMode? = enum("default_input_mode", StoryPlayerInputMode.entries)
    fun participationMode(): StoryParticipationMode? = enum("participation_mode", StoryParticipationMode.entries)
    fun narrativeStyle(): StoryNarrativeStyle? = enum("narrative_style", StoryNarrativeStyle.entries)

    fun roomScenario(previous: StoryRoomScenario = StoryRoomScenario()): StoryRoomScenario? = obj("scenario")?.let {
        previous.copy(
            currentAct = it.multiline("current_act") ?: previous.currentAct,
            publicObjective = it.multiline("public_objective") ?: previous.publicObjective,
            premise = it.multiline("premise") ?: previous.premise,
            hiddenTruth = it.multiline("hidden_truth") ?: previous.hiddenTruth,
            worldTimeline = it.multiline("world_timeline") ?: previous.worldTimeline,
            privateObjective = it.multiline("private_objective") ?: previous.privateObjective,
        )
    }

    fun perspective(): StoryPerspective? = enum("perspective", StoryPerspective.entries)
    fun scheduling(): StoryScheduling? = enum("scheduling", StoryScheduling.entries)

    fun crop(): NormalizedCropRect? = obj("crop")?.let { crop ->
        fun edge(key: String) = crop.read(key, JsonPrimitive(0)) { (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.floatOrNull }
            ?: crop.missing(key, JsonPrimitive(0))
        NormalizedCropRect(edge("left"), edge("top"), edge("right"), edge("bottom"))
    }

    fun loreEntries(required: Boolean = true): List<LorebookEntry> {
        if (!required && "entries" !in json) return emptyList()
        val issues = TheaterIssues()
        val entries = objects("entries", required = true, issues = issues)
        val ids = mutableSetOf<String>()
        for (entry in entries) {
            issues.read {
                if (entry.text("content") == null) entry.missing("content", JsonPrimitive("词条内容"))
            }
            issues.read {
                val id = entry.text("id")
                if (!id.isNullOrEmpty() && !ids.add(id)) entry.invalid("id", "显式词条 ID 须唯一，新增可省略")
            }
            issues.read { entry.strings("visible_roles") }
        }
        issues.check()
        if (required && entries.isEmpty()) invalid("entries", "至少需要一个世界书词条")
        return try {
            LorebookCodec.decodeElement(json.getValue("entries")).entries.map {
                it.copy(content = normalizeMultiline(it.content))
            }
        } catch (_: IllegalArgumentException) {
            invalid("entries", "核对词条 ID、正文与可见角色声明",
                buildJsonArray { add(buildJsonObject { put("content", "词条内容") }) })
        }
    }

    fun validateHostArguments(creating: Boolean) {
        val allowed = setOf("model_id", "sampling", "speech_model_id", "voice_id") +
            if (creating) setOf("kind", "name", "present", "save_to_library")
            else setOf("action", "room_id", "participant_id")
        val reason = "$STORY_HOST_PROFILE_ERROR（kind = CHARACTER）"
        if (creating) {
            if (text("name")?.trim()?.let { it.isNotEmpty() && it != STORY_HOST_DISPLAY_NAME } == true) {
                invalid("name", reason, JsonPrimitive(STORY_HOST_DISPLAY_NAME))
            }
            if (flag("save_to_library") == true) invalid("save_to_library", reason, JsonPrimitive(false))
            if (flag("present") == false) invalid("present", "主持人席位必须在场", JsonPrimitive(true))
        }
        json.keys.firstOrNull { it !in allowed }?.let { invalid(it, reason, JsonNull) }
    }

    fun participantPatch() = StoryParticipantPatch(
        appearance = multiline("appearance"),
        speechStyle = multiline("speech_style"),
        mannerisms = multiline("mannerisms"),
        boundaries = multiline("boundaries"),
        displayName = nonBlank("name"),
        description = multiline("description"),
        personality = multiline("personality"),
        scenario = multiline("scenario"),
        messageExamples = multiline("message_examples"),
        postHistoryInstructions = multiline("post_history_instructions"),
        systemPrompt = multiline("system_prompt"),
        secretNotes = multiline("secret_notes"),
        modelId = nonBlank("model_id"), updateModelId = has("model_id"),
        speechModelId = nonBlank("speech_model_id"), updateSpeechModelId = has("speech_model_id"),
        voiceId = nonBlank("voice_id"), updateVoiceId = has("voice_id"),
        samplingJson = obj("sampling")?.json?.toString(), updateSamplingJson = has("sampling"),
    )

    internal fun pointer(key: String): String = "$path/${key.replace("~", "~0").replace("/", "~1")}"

    fun invalid(key: String, reason: String, example: JsonElement? = null): Nothing = fail(issue(key, reason, example))

    fun missing(key: String, example: JsonElement = JsonPrimitive("示例")): Nothing =
        fail(theaterIssue(TheaterError.MISSING_REQUIRED_ARGUMENT, pointer(key), "缺少参数 $key", json[key], example))

    private fun issue(key: String, reason: String, example: JsonElement? = null) =
        theaterIssue(TheaterError.INVALID_ARGUMENT, pointer(key), reason, json[key], example)

    private fun allowOnly(vararg keys: String) {
        if (json.keys.any { it !in keys }) {
            val example = JsonArray(keys.map(::JsonPrimitive))
            // 未声明的键也可能携带敏感内容，路径指向其所在对象。
            fail(theaterIssue(TheaterError.UNKNOWN_ARGUMENT, path, "对象包含未声明的字段", json, example))
        }
    }

    private fun fail(issue: TheaterToolIssue): Nothing =
        throw TheaterToolException(issue.reason, issue.code, listOf(issue))

    private fun <T> read(key: String, example: JsonElement = JsonPrimitive("示例"), parse: (JsonElement) -> T?): T? {
        val value = json[key]?.takeUnless { it == JsonNull } ?: return null
        return parse(value) ?: invalid(key, "参数 $key 的类型无效", example)
    }
}

private fun normalizeMultiline(text: String): String {
    // 已排版的文本可能包含代码和字面转义，保留原样。
    if ('\n' in text || '\r' in text) return text
    return escapedNarrativeBreak.replace(text) { match ->
        if (match.groups["break"] == null) match.value else "\n"
    }
}

private val escapedNarrativeBreak = Regex(
    """(?<!`)(`+)(?!`).*?\1(?!`)|(?<break>(?<!\\)\\(?:r\\)?n)""",
)
