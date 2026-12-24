package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.relation.*
import com.promenar.infinity.data.story.state.StoryFieldNarrowingRecord
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.interop.ImportDiagnostics
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.storage.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

const val STORY_HOST_DISPLAY_NAME = "主持人"

enum class StoryPerspective { DIRECTOR, PLAYER }
@Serializable
enum class StoryParticipationMode { ROLEPLAY, DIRECTOR }

@Serializable
enum class StoryNarrativeStyle { RPG_DIALOGUE, NOVEL_ENSEMBLE }

enum class StoryActorKind { CHARACTER, GM }
enum class StoryScheduling { MANUAL, ROUND_ROBIN, NATURAL, GM_LED }

data class StoryParticipantDraft(
    val name: String,
    val kind: StoryActorKind = StoryActorKind.CHARACTER,
    val characterCardId: String? = null,
    val sourceAgentId: String? = null,
    val avatarPath: String? = null,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val messageExamples: String = "",
    val postHistoryInstructions: String = "",
    val prompt: String = "",
    val secretNotes: String = "",
    val modelId: String? = null,
    val samplingJson: String? = null,
    val speechModelId: String? = null,
    val voiceId: String? = null,
    val avatarIcon: String? = null,
    val avatarColor: String? = null,
    val portraitManifest: StoryPortraitManifest? = null,
    val saveToLibrary: Boolean = false,
    val present: Boolean = true,
    val absenceNote: String = "",
    val appearance: String = "",
    val speechStyle: String = "",
    val mannerisms: String = "",
    val boundaries: String = "",
) {
    companion object {
        fun host(
            modelId: String? = null,
            samplingJson: String? = null,
            speechModelId: String? = null,
            voiceId: String? = null,
        ) = StoryParticipantDraft(
            name = STORY_HOST_DISPLAY_NAME, kind = StoryActorKind.GM, modelId = modelId,
            samplingJson = samplingJson, speechModelId = speechModelId, voiceId = voiceId,
        )
    }
}

data class StoryInlinePlayerDraft(
    val name: String,
    val description: String = "",
    val secretNotes: String = "",
    val avatarPath: String? = null,
    val saveToLibrary: Boolean = false,
)

@Serializable
data class StoryInitialStateCardDraft(
    @SerialName("actor_name") val actorName: String? = null,
    @SerialName("participant_index") val participantIndex: Int? = null,
    val fields: List<StateField> = emptyList(),
    val fieldVisibility: Map<String, StoryStateFieldVisibility> = emptyMap(),
)

@Serializable
data class StoryInitialStateDraft(
    @SerialName("shared_title") val sharedTitle: String? = null,
    @SerialName("shared_fields") val sharedFields: List<StateField> = emptyList(),
    val cards: List<StoryInitialStateCardDraft> = emptyList(),
    @SerialName("player_title") val playerTitle: String? = null,
    @SerialName("player_fields") val playerFields: List<StateField> = emptyList(),
    val playerFieldVisibility: Map<String, StoryStateFieldVisibility> = emptyMap(),
    val rules: List<StoryInitialStateRuleDraft> = emptyList(),
)

@Serializable
enum class StoryContextBudgetPreset { COMPACT, AUTO, DEEP }

@Serializable
enum class StoryIntentPov { AUTO, FIRST_PERSON, SECOND_PERSON, THIRD_PERSON }

@Serializable
enum class StoryPlayerInputMode { INTENT, PROSE }

@Serializable
data class StoryRoomConfig(
    val contextBudgetPreset: StoryContextBudgetPreset = StoryContextBudgetPreset.AUTO,
    val ragEnabled: Boolean = true,
    val graphEnabled: Boolean = false,
    val quickChoicesEnabled: Boolean = true,
    val presenceIsolationEnabled: Boolean = true,
    val externalKnowledge: StoryExternalKnowledgeConfig = StoryExternalKnowledgeConfig(),
    val ragTopK: Int = 8,
    val autoCompactionThreshold: Double = DEFAULT_AUTO_COMPACTION_THRESHOLD,
    val keepRecentMessages: Int = 12,
    val characterWordTarget: Int = 0,
    val narratorWordTarget: Int = 0,
    val narratorModelId: String? = null,
    val hostModelId: String? = null,
    val intentExpanderModelId: String? = null,
    val playerIntentWordTarget: Int = 120,
    val playerIntentPov: StoryIntentPov = StoryIntentPov.AUTO,
    val defaultInputMode: StoryPlayerInputMode = StoryPlayerInputMode.INTENT,
    val studio: StoryRoomStudioConfig = StoryRoomStudioConfig(),
    val participationMode: StoryParticipationMode = StoryParticipationMode.ROLEPLAY,
    val narrativeStyle: StoryNarrativeStyle = StoryNarrativeStyle.RPG_DIALOGUE,
    val sceneCastMap: Map<String, List<String>> = emptyMap(),
    val hostCastProposalsEnabled: Boolean = true,
    val sceneBackdropModeOverride: StorySceneBackdropMode? = null,
    val sceneScrimLevelOverride: StorySceneScrimLevel? = null,
    val opaquePortraitScenePolicyOverride: StoryOpaquePortraitScenePolicy? = null,
) {
    internal fun normalized() = copy(
        ragTopK = ragTopK.coerceIn(0, 20),
        autoCompactionThreshold = if (autoCompactionThreshold.isNaN()) DEFAULT_AUTO_COMPACTION_THRESHOLD
            else autoCompactionThreshold.coerceIn(0.50, 0.95),
        keepRecentMessages = keepRecentMessages.coerceIn(6, 30),
        characterWordTarget = characterWordTarget.coerceIn(0, 2000),
        narratorWordTarget = narratorWordTarget.coerceIn(0, 3000),
        narratorModelId = narratorModelId?.trim()?.takeIf(String::isNotEmpty),
        hostModelId = hostModelId?.trim()?.takeIf(String::isNotEmpty),
        intentExpanderModelId = intentExpanderModelId?.trim()?.takeIf(String::isNotEmpty),
        playerIntentWordTarget = playerIntentWordTarget.coerceIn(0, 1000),
        studio = studio.normalized(),
        sceneCastMap = sceneCastMap.filterKeys(String::isNotBlank)
            .mapValues { (_, ids) -> ids.filter(String::isNotBlank).distinct() }
            .filterValues { it.isNotEmpty() },
    )

    companion object {
        private const val DEFAULT_AUTO_COMPACTION_THRESHOLD = 0.80
    }
}

@Serializable
data class StoryRoomScenario(
    val currentAct: String = "",
    val publicObjective: String = "",
    val premise: String = "",
    val hiddenTruth: String = "",
    val worldTimeline: String = "",
    val privateObjective: String = "",
) {
    internal fun publicView() = copy(hiddenTruth = "", worldTimeline = "", privateObjective = "")
}

data class StoryRoomDraft(
    val title: String,
    val participants: List<StoryParticipantDraft>,
    val playerPersonaId: String? = null,
    val lorebookIds: List<String> = emptyList(),
    val perspective: StoryPerspective = StoryPerspective.PLAYER,
    val spoilerLocked: Boolean = false,
    val scheduling: StoryScheduling = StoryScheduling.MANUAL,
    val maxAutoReplies: Int = 3,
    val allowBackstageActions: Boolean = false,
    val allowSelfStateWrite: Boolean = false,
    val opening: String? = null,
    val modelId: String? = null,
    val inlinePlayerPersona: StoryInlinePlayerDraft? = null,
    val initialState: StoryInitialStateDraft? = null,
    val roomConfig: StoryRoomConfig? = null,
    val scenario: StoryRoomScenario? = null,
    val initialRelations: List<StoryInitialRelationDraft> = emptyList(),
    val sceneAssetIds: List<String> = emptyList(),
    val activeSceneAssetId: String? = null,
) {
    init {
        require(inlinePlayerPersona == null || (playerPersonaId == null && inlinePlayerPersona.name.isNotBlank())) {
            "内联玩家人设必须有名称，且不能同时选择库内人设"
        }
    }
}

data class StoryParticipantPatch(
    val displayName: String? = null,
    val description: String? = null,
    val personality: String? = null,
    val scenario: String? = null,
    val messageExamples: String? = null,
    val postHistoryInstructions: String? = null,
    val systemPrompt: String? = null,
    val secretNotes: String? = null,
    val modelId: String? = null,
    val updateModelId: Boolean = false,
    val speechModelId: String? = null,
    val updateSpeechModelId: Boolean = false,
    val voiceId: String? = null,
    val updateVoiceId: Boolean = false,
    val present: Boolean? = null,
    val absenceNote: String? = null,
    val absenceUpdatedBy: String = "USER",
    val roomPortraitOverride: StoryPortraitAsset? = null,
    val roomPortraitOverrideLabel: String? = null,
    val updateRoomPortraitOverride: Boolean = false,
    val samplingJson: String? = null,
    val updateSamplingJson: Boolean = false,
    val avatarPath: String? = null,
    val updateAvatarPath: Boolean = false,
    val appearance: String? = null,
    val speechStyle: String? = null,
    val mannerisms: String? = null,
    val boundaries: String? = null,
)

data class StoryCharacterImport(
    val character: CharacterCardEntity,
    val lorebookId: String?,
    val diagnostics: ImportDiagnostics,
)

data class CatalogLorebook(val id: String, val book: Lorebook, val entries: List<LorebookEntryEntity>)

@Serializable
internal data class StoryActorSnapshot(
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val messageExamples: String = "",
    val postHistoryInstructions: String = "",
    val systemPrompt: String = "",
    val avatarIcon: String? = null,
    val avatarColor: String? = null,
    val retired: Boolean = false,
    val absenceNote: String = "",
    val absenceUpdatedBy: String? = null,
    val presenceRevision: Long = 0,
    val presenceBaseline: StoryPresenceBaseline? = null,
    val presenceNoteArtifactId: String? = null,
    val portraitManifest: StoryPortraitManifest? = null,
    val roomPortraitOverride: StoryPortraitAsset? = null,
    val roomPortraitOverrideLabel: String? = null,
    val roomPortraitOverrideManifest: StoryPortraitManifest? = null,
    val archived: Boolean = false,
    val archivedReason: String = "",
    val archivedUpdatedBy: String? = null,
    val notYetJoinedOnBranch: Boolean = false,
    val archiveRevision: Long = 0,
    val archiveBaseline: StoryCastArchiveBaseline? = null,
    val archiveArtifactId: String? = null,
    val appearance: String = "",
    val speechStyle: String = "",
    val mannerisms: String = "",
    val boundaries: String = "",
)

@Serializable
internal data class StoryCastArchiveBaseline(
    val archived: Boolean,
    val reason: String = "",
    val updatedBy: String? = null,
    val preArchivePresence: String = "PRESENT",
    val notYetJoined: Boolean = false,
    val inheritedArtifactId: String? = null,
)

@Serializable
internal data class StoryPresenceBaseline(
    val present: Boolean,
    val note: String,
    val updatedBy: String?,
    val inheritedNoteArtifactId: String? = null,
)

@Serializable
internal data class StoryPlayerSnapshot(
    val name: String = "玩家",
    val description: String = "",
    val secretNotes: String = "",
    val portraitDisplayMode: String? = null,
    // 房间级权限随备份保留，分支撤回或删除锚点时仍生效。
    val stateFieldNarrowing: List<StoryFieldNarrowingRecord>? = null,
    val roomConfig: StoryRoomConfig = StoryRoomConfig(),
    val scenario: StoryRoomScenario = StoryRoomScenario(),
)

internal val storySnapshotJson = Json {
    ignoreUnknownKeys = true
    allowSpecialFloatingPointValues = true
}

internal fun StoryParticipantDraft.snapshot() =
    StoryActorSnapshot(description, personality, scenario, messageExamples, postHistoryInstructions, prompt, avatarIcon, avatarColor,
        portraitManifest = portraitManifest, appearance = appearance.trim(), speechStyle = speechStyle.trim(),
        mannerisms = mannerisms.trim(), boundaries = boundaries.trim())

internal fun SessionParticipantEntity.snapshot(): StoryActorSnapshot =
    storySnapshotJson.decodeFromString(characterSnapshotJson)

fun SessionParticipantEntity.isActiveOnBranch(): Boolean = with(snapshot()) {
    !retired && !archived && !notYetJoinedOnBranch
}

fun SessionParticipantEntity.isArchivedOnBranch(): Boolean = with(snapshot()) {
    !retired && archived && !notYetJoinedOnBranch
}

fun SessionParticipantEntity.isRoomOnlyActor(): Boolean =
    kind == "CHARACTER" && characterCardId == null && sourceAgentId == null

internal val SessionParticipantEntity.storyDisplayName: String
    get() = if (kind == "GM") STORY_HOST_DISPLAY_NAME else displayName

internal fun SessionParticipantEntity.withoutHostProfile(): SessionParticipantEntity {
    if (kind != "GM") return this
    return copy(
        displayName = STORY_HOST_DISPLAY_NAME, avatarPath = null, promptOverride = null, secretNotes = "",
        characterCardId = null, sourceAgentId = null,
        characterSnapshotJson = storySnapshotJson.encodeToString(StoryActorSnapshot(retired = snapshot().retired)),
    )
}

internal fun StoryRoomEntity.playerSnapshot(): StoryPlayerSnapshot =
    storySnapshotJson.decodeFromString<StoryPlayerSnapshot>(playerSnapshotJson).let {
        it.copy(roomConfig = it.roomConfig.normalized())
    }

fun StoryRoomEntity.participationMode(): StoryParticipationMode = playerSnapshot().roomConfig.participationMode

fun StoryRoomEntity.isDirectorParticipation(): Boolean = participationMode() == StoryParticipationMode.DIRECTOR

fun StoryRoomEntity.narrativeStyle(): StoryNarrativeStyle = playerSnapshot().roomConfig.narrativeStyle

internal data class StoryParticipantProfile(
    val description: String,
    val personality: String,
    val scenario: String,
    val messageExamples: String,
    val postHistoryInstructions: String,
    val systemPrompt: String,
    val avatarIcon: String?,
    val avatarColor: String?,
    val retired: Boolean,
    val absenceNote: String,
    val absenceUpdatedBy: String?,
    val archived: Boolean = false,
    val archivedReason: String = "",
    val archivedUpdatedBy: String? = null,
    val notYetJoinedOnBranch: Boolean = false,
    val appearance: String = "",
    val speechStyle: String = "",
    val mannerisms: String = "",
    val boundaries: String = "",
)

internal fun SessionParticipantEntity.profile(): StoryParticipantProfile = snapshot().let {
    StoryParticipantProfile(it.description, it.personality, it.scenario, it.messageExamples,
        it.postHistoryInstructions, it.systemPrompt, it.avatarIcon, it.avatarColor, it.retired,
        it.absenceNote, it.absenceUpdatedBy, it.archived, it.archivedReason, it.archivedUpdatedBy, it.notYetJoinedOnBranch,
        it.appearance, it.speechStyle, it.mannerisms, it.boundaries)
}

internal data class StoryPlayerProfile(val name: String, val description: String, val secretNotes: String)

internal fun StoryRoomEntity.playerProfile(): StoryPlayerProfile = playerSnapshot().let {
    StoryPlayerProfile(it.name, it.description, it.secretNotes)
}

internal fun hasStartedStoryTurns(messages: List<MessageEntity>): Boolean =
    messages.any { !it.isManualStateAnchor() &&
        (it.parentMessageId != null || it.storyAuthorKind in setOf("PLAYER", "DIRECTOR", "CHARACTER", "GM")) }

/** 空正文、无定向受众的旁白子节点承载手动状态版本。 */
internal fun MessageEntity.isManualStateAnchor(): Boolean =
    parentMessageId != null && storyAuthorKind == "NARRATOR" && visibleToJson == null && content.isBlank()

internal fun playerName(room: StoryRoomEntity): String = room.playerSnapshot().name

internal fun AgentEntity.storySampling(): String = buildJsonObject {
    temperature?.let { put("temperature", it) }
    top_p?.let { put("topP", it) }
    max_tokens?.let { put("maxTokens", it) }
    topK?.let { put("topK", it) }
    frequencyPenalty?.let { put("frequencyPenalty", it) }
    presencePenalty?.let { put("presencePenalty", it) }
    repetitionPenalty?.let { put("repetitionPenalty", it) }
    reasoningEffort?.let { put("reasoningEffort", it) }
}.toString()

internal fun StoryParticipantDraft.toCharacterCard(now: Long) = CharacterCardEntity(
    id = storyId(), name = name, avatarPath = avatarPath, description = description,
    personality = personality, scenario = scenario, messageExamples = messageExamples,
    systemPrompt = prompt, postHistoryInstructions = postHistoryInstructions, secretNotes = secretNotes,
    modelId = modelId, samplingJson = samplingJson, speechModelId = speechModelId, voiceId = voiceId,
    createdAt = now, updatedAt = now,
).withSoulProfile(StoryCharacterSoulProfile(appearance, speechStyle, mannerisms, boundaries))

/** 建房引用在席位生成后解析，保留规则的声明式参数。 */
@Serializable
data class StoryInitialStateRuleDraft(val definition: JsonObject)

@Serializable
data class StoryInitialRelationDraft(
    val from: JsonElement,
    val to: JsonElement,
    val label: String,
    val attitude: Int = 0,
    val note: String? = null,
    val visibility: StoryStateFieldVisibility = StoryStateFieldVisibility.PUBLIC,
)

/** 规则工具与建房共用同一严格解析器，校验错误不回显参数内容。 */
internal fun parseStoryStateRule(
    value: JsonObject, resolveTarget: (JsonObject) -> StoryStateTarget,
): StoryStateRule {
    fun JsonObject.only(vararg keys: String) = require(this.keys.all { it in keys }) { "规则包含未声明参数" }
    fun JsonObject.text(key: String): String = (get(key) as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
        ?: throw IllegalArgumentException("规则缺少有效的字符串参数")
    fun JsonObject.number(key: String, default: Double? = null): Double =
        get(key)?.let { (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.doubleOrNull?.takeIf(Double::isFinite)
            ?: throw IllegalArgumentException("规则数值须为有限数字") } ?: requireNotNull(default) { "规则缺少数值参数" }
    fun JsonObject.optionalNumber(key: String): Double? = if (key in this && get(key) != JsonNull) number(key) else null
    fun JsonObject.flag(key: String, default: Boolean): Boolean = get(key)?.let {
        (it as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.booleanOrNull
            ?: throw IllegalArgumentException("规则开关须为布尔值") } ?: default
    fun ref(raw: JsonElement?): StoryStateFieldRef {
        val obj = raw as? JsonObject ?: throw IllegalArgumentException("规则字段引用须为对象")
        obj.only("target", "actor_name", "participant_index", "key", "field_id")
        return StoryStateFieldRef(resolveTarget(obj), obj.text("key"), obj["field_id"]?.takeUnless { it == JsonNull }?.let { obj.text("field_id") })
    }
    val kind = StoryStateRuleKind.valueOf(value.text("kind"))
    val common = arrayOf("id", "name", "kind", "target", "enabled")
    val id = value.text("id")
    val name = value.text("name")
    val target = ref(value["target"])
    val enabled = value.flag("enabled", true)
    return when (kind) {
        StoryStateRuleKind.PER_PUBLIC_TURN_DELTA -> {
            value.only(*common, "delta", "only_when_actor_present", "min_value", "max_value")
            StoryStateRule.PerPublicTurnDelta(id, name, target, value.number("delta"),
                value.flag("only_when_actor_present", true), value.optionalNumber("min_value"), value.optionalNumber("max_value"), enabled)
        }
        StoryStateRuleKind.THRESHOLD_LABEL -> {
            value.only(*common, "source", "bands", "fallback_label")
            val bands = (value["bands"] as? JsonArray ?: throw IllegalArgumentException("阈值区间须为数组")).map {
                val band = it as? JsonObject ?: throw IllegalArgumentException("阈值区间须为对象")
                band.only("max_inclusive", "label")
                StoryRuleThresholdBand(band.number("max_inclusive"), band.text("label"))
            }
            StoryStateRule.ThresholdLabel(id, name, target, ref(value["source"]), bands,
                value["fallback_label"]?.takeUnless { it == JsonNull }?.let { value.text("fallback_label") }, enabled)
        }
        StoryStateRuleKind.LINEAR_SUM -> {
            value.only(*common, "terms", "bias", "min_value", "max_value")
            val terms = (value["terms"] as? JsonArray ?: throw IllegalArgumentException("加权项须为数组")).map {
                val term = it as? JsonObject ?: throw IllegalArgumentException("加权项须为对象")
                term.only("source", "weight")
                StoryRuleWeightedTerm(ref(term["source"]), term.number("weight", 1.0))
            }
            StoryStateRule.LinearSum(id, name, target, terms, value.number("bias", 0.0),
                value.optionalNumber("min_value"), value.optionalNumber("max_value"), enabled)
        }
    }
}

internal fun resolveInitialActor(ref: JsonElement, participants: List<SessionParticipantEntity>, allowShared: Boolean = false): String {
    val obj = ref as? JsonObject
    val raw = (ref as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
        ?: (obj?.get("target") as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
    val name = (obj?.get("actor_name") as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
    val index = (obj?.get("participant_index") as? JsonPrimitive)?.takeUnless(JsonPrimitive::isString)?.intOrNull
    require(listOfNotNull(raw, name, index).size == 1) { "目标须指定 target、actor_name 或 participant_index 之一" }
    if (raw == "PLAYER" || (allowShared && raw == "shared")) return raw
    val actor = if (index != null) participants.getOrNull(index) else if (name != null)
        participants.singleOrNull { it.displayName == name } else participants.singleOrNull { it.id == raw }
    require(actor != null && actor.kind == "CHARACTER" && !actor.snapshot().retired) { "目标须匹配唯一有效角色席位" }
    return actor.id
}
