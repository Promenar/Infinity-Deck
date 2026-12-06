package com.promenar.infinity.data.story.agent

import com.promenar.infinity.data.story.catalog.StoryCanonSpoilerPolicy
import com.promenar.infinity.data.story.catalog.StoryExternalCollectionMount
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryInitialStateDraft
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.lore.LorebookCodec
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import kotlinx.serialization.json.*

internal class TheaterArgs(val json: JsonObject) {
    fun has(vararg keys: String): Boolean = keys.any { it in json }

    fun text(key: String): String? = read(key) {
        (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
    }

    fun multiline(key: String): String? = text(key)?.let(::normalizeMultiline)

    fun multilineList(key: String): List<String>? = strings(key)?.map(::normalizeMultiline)

    fun initialState(): StoryInitialStateDraft? = obj("initial_state")?.let {
        Json.decodeFromJsonElement<StoryInitialStateDraft>(it.json)
    }

    fun nonBlank(key: String): String? = text(key)?.trim()?.also {
        if (it.isEmpty()) theaterFailure("参数 $key 不能为空")
    }

    fun required(key: String): String = nonBlank(key) ?: theaterFailure("缺少参数 $key")

    fun flag(key: String): Boolean? = read(key) { (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.booleanOrNull }

    fun integer(key: String): Int? = read(key) { (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.intOrNull }

    fun obj(key: String): TheaterArgs? = read(key) { (it as? JsonObject)?.let(::TheaterArgs) }

    fun strings(key: String): List<String>? = read(key) { value ->
        (value as? JsonArray)?.map {
            (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content ?: theaterFailure("参数 $key 须为字符串数组")
        }
    }

    fun objects(key: String): List<TheaterArgs> = read(key) { value ->
        (value as? JsonArray)?.map {
            (it as? JsonObject)?.let(::TheaterArgs) ?: theaterFailure("参数 $key 须为对象数组")
        }
    } ?: theaterFailure("缺少参数 $key")

    fun <T : Enum<T>> enum(key: String, values: List<T>): T? = nonBlank(key)?.let { name ->
        values.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: theaterFailure("参数 $key 的选项无效")
    }

    fun externalKnowledge(previous: StoryExternalKnowledgeConfig = StoryExternalKnowledgeConfig()): StoryExternalKnowledgeConfig? =
        obj("external_knowledge")?.let { args ->
            if (args.json.keys.any { it !in setOf("enabled", "graph_enabled", "spoiler_policy", "collections", "document_ids", "folder_ids") }) {
                theaterFailure("外部资料参数包含未知字段")
            }
            val mounts = if (args.has("collections")) args.objects("collections").map { mount ->
                if (mount.json.keys.any { it !in setOf("collection_id", "cutoff_doc_id", "cutoff_ordinal") }) {
                    theaterFailure("合集挂载参数包含未知字段")
                }
                StoryExternalCollectionMount(mount.required("collection_id"), mount.nonBlank("cutoff_doc_id"),
                    mount.integer("cutoff_ordinal"))
            } else previous.collections
            previous.copy(
                enabled = args.flag("enabled") ?: previous.enabled,
                graphEnabled = args.flag("graph_enabled") ?: previous.graphEnabled,
                collections = mounts,
                documentIds = args.strings("document_ids") ?: previous.documentIds,
                folderIds = args.strings("folder_ids") ?: previous.folderIds,
                spoilerPolicy = args.enum("spoiler_policy", StoryCanonSpoilerPolicy.entries) ?: previous.spoilerPolicy,
            )
        }

    fun budgetPreset(): StoryContextBudgetPreset? = enum("budget_preset", StoryContextBudgetPreset.entries)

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
        fun edge(key: String) = crop.read(key) { (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.floatOrNull }
            ?: theaterFailure("裁切框缺少坐标")
        NormalizedCropRect(edge("left"), edge("top"), edge("right"), edge("bottom"))
    }

    fun loreEntries(required: Boolean = true): List<LorebookEntry> {
        val entries = json["entries"]
        if (!required && entries == null) return emptyList()
        if (entries !is JsonArray || entries.isEmpty() && required) theaterFailure("需要世界书词条数组")
        return LorebookCodec.decodeElement(entries).entries.map { it.copy(content = normalizeMultiline(it.content)) }
    }

    fun participantPatch() = StoryParticipantPatch(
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
    )

    private fun <T> read(key: String, parse: (JsonElement) -> T?): T? {
        val value = json[key]?.takeUnless { it == JsonNull } ?: return null
        return parse(value) ?: theaterFailure("参数 $key 的类型无效")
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
