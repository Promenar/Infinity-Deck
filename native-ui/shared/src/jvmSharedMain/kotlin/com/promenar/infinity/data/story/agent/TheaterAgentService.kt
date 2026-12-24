package com.promenar.infinity.data.story.agent

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.state.inputAt
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.stateBoardEditRevision
import com.promenar.infinity.data.story.orchestration.recordMessageOperation
import com.promenar.infinity.data.story.orchestration.operationFailure
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.*
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.nio.ByteBuffer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

private val theaterProfileArguments = setOf("name", "description", "personality", "scenario", "message_examples",
    "system_prompt", "post_history_instructions", "secret_notes", "model_id", "speech_model_id", "voice_id", "sampling",
    "appearance", "speech_style", "mannerisms", "boundaries")
private val theaterRoomSettingsArguments = setOf("title", "persona_id", "model_id", "perspective", "scheduling", "spoiler_locked",
    "allow_backstage_actions", "allow_self_state_write", "max_auto_replies", "budget_preset", "rag_enabled", "rag_top_k",
    "auto_compaction_threshold", "keep_recent_messages", "character_word_target", "narrator_word_target", "narrator_model_id",
    "host_model_id", "intent_expander_model_id", "player_intent_word_target", "player_intent_pov", "default_input_mode",
    "graph_enabled", "quick_choices_enabled", "presence_isolation_enabled", "external_knowledge", "scenario",
    "participation_mode", "narrative_style", "host_cast_proposals_enabled")

/** 每个动作精确声明有效入参，Schema、查询矩阵与两层执行入口共享。 */
internal val theaterActionArguments: Map<String, Map<String, Set<String>>> = buildMap {
    fun actions(vararg entries: Pair<String, Set<String>>) = entries.associate { it.first to (it.second + "action") }
    fun keys(vararg names: String) = names.toSet()
    put("theater_query", actions(
        "capabilities" to emptySet(), "list_rooms" to keys("keyword", "limit"),
        "get_room" to keys("room_id", "include_history", "limit"), "list_bookmarks" to keys("room_id"),
        "export_transcript" to keys("room_id", "from_bookmark_id", "to_bookmark_id", "recent_limit", "include_director_cues", "include_state_delta"),
        "list_characters" to keys("keyword", "limit"), "get_character" to keys("character_id"),
        "list_personas" to keys("keyword", "limit"), "list_lorebooks" to keys("keyword", "limit"),
        "list_scenes" to keys("keyword", "limit"), "get_scene" to keys("scene_id"),
        "list_room_scenes" to keys("room_id"), "list_stage_media" to keys("room_id", "kind", "limit"),
        "get_lorebook" to keys("lorebook_id", "limit"), "probe_workspace_media" to keys("workspace_path"),
        "preview_delete" to keys("kind", "id"), "list_library_collections" to keys("keyword", "limit"),
        "list_library_files" to keys("keyword", "limit"),
        "list_collection_chapters" to keys("collection_id", "offset", "limit"),
        "list_collection_characters" to keys("collection_id", "cutoff_doc_id", "cutoff_ordinal", "limit")))
    val character = theaterProfileArguments + keys("short_description", "first_message", "tags", "alternate_greetings")
    put("theater_character", actions("create" to character, "update" to (character + "character_id")))
    val persona = keys("name", "description", "secret_notes")
    put("theater_persona", actions("create" to persona, "update" to (persona + "persona_id")))
    put("theater_lorebook", actions("create" to keys("name", "description", "scan_depth", "entries"),
        "update" to keys("lorebook_id", "name", "description", "scan_depth"),
        "upsert_entries" to keys("lorebook_id", "entries"), "remove_entries" to keys("lorebook_id", "entry_ids")))
    put("theater_room", actions(
        "create" to (theaterRoomSettingsArguments + keys("inline_player", "opening", "participants", "lorebook_ids", "initial_state", "initial_relations")),
        "update_draft" to (theaterRoomSettingsArguments + keys("room_id", "opening", "initial_state", "initial_relations", "participants")),
        "add_participant" to keys("room_id", "participant"), "bind_lorebook" to keys("room_id", "lorebook_id"),
        "set_participant_presence" to keys("room_id", "participant_id", "present", "note"),
        "inspect_state_board" to keys("room_id"),
        "migrate_state_fields" to keys("room_id", "dry_run", "expected_revision", "field_ids", "source_target", "dest_target", "visibility"),
        "clone_as_draft" to keys("room_id", "title", "include_portrait_overrides"),
        "create_bookmark" to keys("room_id", "title", "message_id", "note")))
    put("theater_media", actions(
        "bind_avatar" to keys("character_id", "workspace_path", "crop"), "clear_avatar" to keys("character_id"),
        "bind_room_avatar" to keys("room_id", "participant_id", "workspace_path", "crop"), "clear_room_avatar" to keys("room_id", "participant_id"),
        "bind_persona_avatar" to keys("persona_id", "workspace_path", "crop"), "clear_persona_avatar" to keys("persona_id"),
        "bind_portrait" to keys("character_id", "workspace_path", "crop", "mood"), "clear_portrait" to keys("character_id", "mood"),
        "bind_room_portrait_override" to keys("room_id", "participant_id", "workspace_path", "crop", "mood"),
        "clear_room_portrait_override" to keys("room_id", "participant_id", "mood"),
        "bind_scene_image" to keys("scene_id", "workspace_path", "view_label"),
        "bind_room_scene_image" to keys("room_id", "binding_id", "workspace_path", "view_label"),
        "set_active_scene" to keys("room_id", "binding_id", "sync_cast", "view_id"),
        "set_scene_cast" to keys("room_id", "binding_id", "participant_ids")))
    put("theater_admin", actions(
        "delete_room" to keys("room_id"), "delete_character" to keys("character_id"), "delete_persona" to keys("persona_id"),
        "delete_lorebook" to keys("lorebook_id"), "update_started_room" to (theaterRoomSettingsArguments + keys("room_id", "participants")),
        "update_room_participant" to (theaterProfileArguments + keys("room_id", "participant_id")),
        "set_participant_presence" to keys("room_id", "participant_id", "present", "note"),
        "unbind_lorebook" to keys("room_id", "binding_id"), "reset_to_draft" to keys("room_id")))
}
internal val theaterStateBoardArguments = theaterActionArguments.getValue("theater_room")
    .filterKeys { it in setOf("inspect_state_board", "migrate_state_fields") }

internal fun validateTheaterArguments(tool: String, arguments: JsonObject): String {
    val args = TheaterArgs(arguments)
    val action = args.required("action")
    val actions = theaterActionArguments[tool] ?: theaterFailure("未知剧场工具", TheaterError.INVALID_ACTION)
    val allowed = actions[action] ?: throw TheaterToolException("剧场工具操作无效", TheaterError.INVALID_ACTION,
        allowed = "actions" to actions.keys)
    if (arguments.keys.any { it !in allowed }) {
        val reason = when {
            tool == "theater_room" && action == "inspect_state_board" ->
                "inspect_state_board 按房间当前模式读取，不接受 perspective 参数，仅允许 action 和 room_id。$DIRECTOR_MODE_SWITCH"
            tool == "theater_room" && action == "migrate_state_fields" ->
                "migrate_state_fields 按房间当前模式迁移，不接受 perspective 参数或其他未声明参数。$DIRECTOR_MODE_SWITCH"
            else -> "存在当前动作未声明的参数，请仅使用 allowed_arguments 中的字段"
        }
        throw TheaterToolException(reason, TheaterError.UNKNOWN_ARGUMENT,
            listOf(theaterIssue(TheaterError.UNKNOWN_ARGUMENT, "", reason, arguments)), "allowed_arguments" to allowed.toSortedSet())
    }
    return action
}

private const val DIRECTOR_MODE_SWITCH =
    "请先由用户在状态面板开启导演模式，或经 theater_admin(action=\"update_started_room\", perspective=\"DIRECTOR\") 逐次审批切换。"

internal class TheaterAgentService(
    private val db: InfinityDatabase,
    private val catalog: StoryCatalogRepository,
    private val manager: StoryRoomManager,
    access: StoryAccessPolicy,
    private val runs: StoryRunStore,
    private val avatars: StoryAvatarFiles,
    private val workspace: StoryWorkspaceMedia,
    private val clock: () -> Long = System::currentTimeMillis,
    externalKnowledgeService: StoryExternalKnowledgeService = StoryExternalKnowledgeService(db),
) {
    private val rooms = db.storyRoomDao()
    private val queries = TheaterAgentQueries(db, catalog, manager, access, externalKnowledgeService)

    suspend fun execute(tool: String, arguments: JsonObject, sessionId: String): JsonObject = try {
        val args = TheaterArgs(arguments)
        val action = validateTheaterArguments(tool, arguments)
        when (tool) {
            "theater_query" -> when (action) {
                "probe_workspace_media" -> {
                    workspace.stage(sessionId, args.required("workspace_path")) { _, _, probe -> probe.toJson() }
                }
                "get_room", "capabilities" -> queries.execute(action, args)
                else -> db.runInDatabaseTransaction { queries.execute(action, args) }
            }
            "theater_character" -> character(action, args)
            "theater_persona" -> persona(action, args)
            "theater_lorebook" -> lorebook(action, args)
            "theater_room" -> {
                when (action) {
                    "inspect_state_board" -> db.runInDatabaseTransaction { queries.inspectStateBoard(args.required("room_id"), runs) }
                    "migrate_state_fields" -> migrateStateFields(args)
                    else -> room(action, args)
                }
            }
            "theater_media" -> media(action, args, sessionId)
            "theater_admin" -> admin(action, args)
            else -> theaterFailure("未知剧场工具", TheaterError.INVALID_ACTION)
        }
    } catch (rejected: StoryRoomValidationException) {
        val code = if (rejected.phaseConflict) TheaterError.ROOM_PHASE_CONFLICT else TheaterError.INVALID_ARGUMENT
        val path = if (rejected.path == "/participants" && arguments["action"] == JsonPrimitive("set_participant_presence")) {
            "/present"
        } else if (rejected.path == "/participants" && arguments["action"] == JsonPrimitive("add_participant")) {
            "/participant"
        } else rejected.path
        val value = arguments.inputAt(path)
        throw TheaterToolException(rejected.reason, code,
            listOf(theaterIssue(code, path, rejected.reason, value, rejected.example)))
    }

    private suspend fun character(action: String, args: TheaterArgs): JsonObject = db.runInDatabaseTransaction {
        val now = clock()
        val previous = when (action) {
            "create" -> CharacterCardEntity(storyId(), args.required("name"), createdAt = now, updatedAt = now)
            "update" -> requireCharacter(args.required("character_id"))
            else -> theaterFailure("不支持的角色操作")
        }
        if (action == "update" && args.has("secret_notes", "system_prompt", "post_history_instructions")) {
            requireUnlockedReferences(relatedRoomIds("character", previous.id))
        }
        val patch = args.participantPatch()
        val card = previous.copy(
            name = patch.displayName ?: previous.name,
            descriptionShort = args.multiline("short_description") ?: previous.descriptionShort,
            description = patch.description ?: previous.description,
            personality = patch.personality ?: previous.personality,
            scenario = patch.scenario ?: previous.scenario,
            messageExamples = patch.messageExamples ?: previous.messageExamples,
            postHistoryInstructions = patch.postHistoryInstructions ?: previous.postHistoryInstructions,
            systemPrompt = patch.systemPrompt ?: previous.systemPrompt,
            secretNotes = patch.secretNotes ?: previous.secretNotes,
            firstMessage = args.multiline("first_message") ?: previous.firstMessage,
            alternateGreetingsJson = args.multilineList("alternate_greetings")?.toStringJson() ?: previous.alternateGreetingsJson,
            tagsJson = args.strings("tags")?.toStringJson() ?: previous.tagsJson,
            modelId = if (patch.updateModelId) patch.modelId else previous.modelId,
            samplingJson = args.obj("sampling")?.json?.toString() ?: previous.samplingJson,
            speechModelId = if (patch.updateSpeechModelId) patch.speechModelId else previous.speechModelId,
            voiceId = if (patch.updateVoiceId) patch.voiceId else previous.voiceId,
        )
        val updated = if (args.has("appearance", "speech_style", "mannerisms", "boundaries")) {
            card.withSoulProfile(patch.applySoulPatch(previous.soulProfile()))
        } else card
        receipt(action, catalog.saveCharacterRow(updated).id)
    }

    private suspend fun persona(action: String, args: TheaterArgs): JsonObject = catalog.changePortraitReferences {
        val now = clock()
        val previous = when (action) {
            "create" -> PlayerPersonaEntity(storyId(), args.required("name"), createdAt = now, updatedAt = now)
            "update" -> catalog.getPersona(args.required("persona_id")) ?: theaterFailure("玩家人设不存在", TheaterError.NOT_FOUND)
            else -> theaterFailure("不支持的人设操作")
        }
        if (action == "update" && args.has("secret_notes")) requireUnlockedReferences(relatedRoomIds("persona", previous.id))
        val persona = catalog.savePersona(previous.copy(
            name = args.nonBlank("name") ?: previous.name,
            description = args.multiline("description") ?: previous.description,
            secretNotes = args.multiline("secret_notes") ?: previous.secretNotes,
        ))
        receipt(action, persona.id)
    }

    private suspend fun lorebook(action: String, args: TheaterArgs): JsonObject = db.runInDatabaseTransaction {
        val previous = if (action == "create") null else {
            catalog.getLorebook(args.required("lorebook_id")) ?: theaterFailure("世界书不存在", TheaterError.NOT_FOUND)
        }
        val current = previous?.book ?: Lorebook(emptyList(), name = args.required("name"))
        val changed = when (action) {
            "create", "update" -> {
                val entries = if (action == "create") args.loreEntries(required = false) else current.entries
                current.copy(
                    name = args.nonBlank("name") ?: current.name,
                    description = args.multiline("description") ?: current.description,
                    scanDepth = args.integer("scan_depth") ?: current.scanDepth,
                    entries = entries,
                )
            }
            "upsert_entries" -> {
                val entries = args.loreEntries()
                val existing = current.entries.associateBy { it.id }
                val hasPrivate = entries.any { it.visibleRoles != null || existing[it.id]?.visibleRoles != null }
                if (hasPrivate) requireUnlockedReferences(relatedRoomIds("lorebook", requireNotNull(previous).id))
                val protectedEntries = entries.map { entry ->
                    val old = existing[entry.id]
                    if (old?.visibleRoles != null && entry.visibleRoles == null) entry.copy(visibleRoles = old.visibleRoles)
                    else entry
                }
                current.copy(entries = (existing + protectedEntries.associateBy { it.id }).values.toList())
            }
            "remove_entries" -> {
                val ids = args.strings("entry_ids") ?: args.missing("entry_ids", JsonArray(listOf(JsonPrimitive("entry-id"))))
                if (current.entries.any { it.id in ids && it.visibleRoles != null }) {
                    requireUnlockedReferences(relatedRoomIds("lorebook", requireNotNull(previous).id))
                }
                current.copy(entries = current.entries.filterNot { it.id in ids })
            }
            else -> theaterFailure("不支持的世界书操作")
        }
        receipt(action, catalog.saveLorebook(changed, previous?.id).id)
    }

    private suspend fun migrateStateFields(args: TheaterArgs): JsonObject {
        val id = args.required("room_id")
        val dryRun = args.flag("dry_run") ?: true
        val expected = args.long("expected_revision")
        if (!dryRun && expected == null) args.missing("expected_revision", JsonPrimitive(0))
        val ids = args.strings("field_ids")
        if (ids.isNullOrEmpty() || ids.size != ids.distinct().size) {
            args.invalid("field_ids", "请选择明确且不重复的状态字段 ID", JsonArray(listOf(JsonPrimitive("字段 ID"))))
        }
        val source = args.nonBlank("source_target") ?: "shared"
        val destination = args.nonBlank("dest_target") ?: STORY_PLAYER_CARD_ID
        fun target(id: String) = if (id == "shared") StoryStateTarget.Shared else StoryStateTarget.Card(id)
        val from = target(source)
        val to = target(destination)
        val visibility = args.text("visibility")?.trim()?.let { value ->
            StoryStateFieldVisibility.entries.find { it.name == value }
                ?: args.invalid("visibility", to.visibilityOptions(), JsonPrimitive(to.defaultFieldVisibility().name))
        } ?: to.defaultFieldVisibility()
        if (to.fieldAcl(visibility) == null) {
            args.invalid("visibility", to.visibilityOptions(), JsonPrimitive(to.defaultFieldVisibility().name))
        }
        val moveToPlayer = from == StoryStateTarget.Shared && to == StoryStateTarget.Card(STORY_PLAYER_CARD_ID) &&
            visibility == StoryStateFieldVisibility.PLAYER_PRIVATE
        val npcNarrowing = from.isNpcActorPlayerNarrowing(to, visibility)
        val operation = if (moveToPlayer) "MOVE_STATE_TO_PLAYER" else "UPDATE_STATE_VISIBILITY"
        val (result, headRevision) = try {
            db.runInDatabaseTransaction {
                val room = if (dryRun) rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
                    else writableRoom(id)
                if (room.isDirectorParticipation() &&
                    (from == StoryStateTarget.Card(STORY_PLAYER_CARD_ID) || to == StoryStateTarget.Card(STORY_PLAYER_CARD_ID))) {
                    theaterFailure("导演模式没有主角状态卡")
                }
                val viewer = queries.viewer(room)
                if (!moveToPlayer && !npcNarrowing && viewer != StoryReader.Director) {
                    theaterFailure("玩家模式仅允许 shared -> PLAYER (PLAYER_PRIVATE) 或同一角色卡内 PUBLIC -> ACTOR_PLAYER，其余迁移须房间处于未锁定的导演模式。",
                        TheaterError.ACCESS_DENIED)
                }
                if (expected != null && expected != room.stateBoardEditRevision()) {
                    theaterFailure("状态板已变化，请重新检查和预览", TheaterError.ROOM_PHASE_CONFLICT)
                }
                try {
                    runs.migrateStateFields(id, from, ids, to, visibility, viewer, expected, dryRun)
                } catch (conflict: StoryStateFieldConflict) {
                    args.invalid("dest_target", checkNotNull(conflict.message))
                } catch (_: IllegalArgumentException) {
                    args.invalid("field_ids", "字段不可迁移，请核对字段 ID、目标和可见域", JsonArray(emptyList()))
                }
                val latest = if (dryRun) room else runs.room(id)
                buildJsonObject {
                    put("action", "migrate_state_fields")
                    put("room_id", id)
                    put("dry_run", dryRun)
                    put("revision", latest.stateBoardEditRevision())
                    put("field_ids", JsonArray(ids.map(::JsonPrimitive)))
                    put("source_target", source)
                    put("dest_target", destination)
                    put("visibility", visibility.name)
                } to latest.headRevision
            }
        } catch (failure: Exception) {
            if (!dryRun) recordMessageOperation(id, operation, operationFailure(failure), null)
            throw failure
        }
        if (!dryRun) recordMessageOperation(id, operation, "COMPLETED", headRevision)
        return result
    }

    private suspend fun room(action: String, args: TheaterArgs): JsonObject = catalog.changePortraitReferences {
        if (action !in setOf("create", "update_draft") && args.has("external_knowledge")) {
            theaterFailure("只有创建房间或更新草稿时可以指定外部资料")
        }
        if (action == "create") {
            if (args.perspective() == StoryPerspective.DIRECTOR && args.participationMode() != StoryParticipationMode.DIRECTOR) {
                theaterFailure(DIRECTOR_MODE_SWITCH, TheaterError.ACCESS_DENIED)
            }
            val inline = args.obj("inline_player")?.let {
                StoryInlinePlayerDraft(it.required("name"), it.multiline("description").orEmpty(),
                    it.multiline("secret_notes").orEmpty(), saveToLibrary = it.flag("save_to_library") ?: false)
            }
            val room = manager.createRoom(StoryRoomDraft(
                title = args.required("title"),
                participants = args.objects("participants").map { participant(it) },
                playerPersonaId = args.nonBlank("persona_id"),
                lorebookIds = args.strings("lorebook_ids").orEmpty(),
                perspective = StoryPerspective.PLAYER,
                spoilerLocked = args.flag("spoiler_locked") ?: false,
                scheduling = args.scheduling() ?: StoryScheduling.MANUAL,
                maxAutoReplies = args.integer("max_auto_replies") ?: 3,
                allowBackstageActions = args.flag("allow_backstage_actions") ?: false,
                allowSelfStateWrite = args.flag("allow_self_state_write") ?: false,
                opening = args.multiline("opening"),
                modelId = args.nonBlank("model_id"),
                inlinePlayerPersona = inline,
                initialState = args.initialState(),
                initialRelations = args.initialRelations(),
                roomConfig = StoryRoomConfig().let { defaults ->
                    defaults.copy(
                        contextBudgetPreset = args.budgetPreset() ?: defaults.contextBudgetPreset,
                        ragEnabled = args.flag("rag_enabled") ?: defaults.ragEnabled,
                        graphEnabled = args.flag("graph_enabled") ?: defaults.graphEnabled,
                        quickChoicesEnabled = args.flag("quick_choices_enabled") ?: defaults.quickChoicesEnabled,
                        presenceIsolationEnabled = args.flag("presence_isolation_enabled") ?: defaults.presenceIsolationEnabled,
                        hostCastProposalsEnabled = args.flag("host_cast_proposals_enabled") ?: defaults.hostCastProposalsEnabled,
                        externalKnowledge = args.externalKnowledge() ?: defaults.externalKnowledge,
                        ragTopK = args.integer("rag_top_k") ?: defaults.ragTopK,
                        autoCompactionThreshold = args.number("auto_compaction_threshold") ?: defaults.autoCompactionThreshold,
                        keepRecentMessages = args.integer("keep_recent_messages") ?: defaults.keepRecentMessages,
                        characterWordTarget = args.integer("character_word_target") ?: defaults.characterWordTarget,
                        narratorWordTarget = args.integer("narrator_word_target") ?: defaults.narratorWordTarget,
                        narratorModelId = args.text("narrator_model_id"),
                        hostModelId = args.text("host_model_id"),
                        intentExpanderModelId = args.text("intent_expander_model_id"),
                        playerIntentWordTarget = args.integer("player_intent_word_target") ?: defaults.playerIntentWordTarget,
                        playerIntentPov = args.playerIntentPov() ?: defaults.playerIntentPov,
                        defaultInputMode = args.defaultInputMode() ?: defaults.defaultInputMode,
                        participationMode = args.participationMode() ?: defaults.participationMode,
                        narrativeStyle = args.narrativeStyle() ?: defaults.narrativeStyle,
                    )
                },
                scenario = args.roomScenario(),
            ))
            return@changePortraitReferences receipt(action, room.sessionId)
        }
        if (action != "update_draft" && args.has("initial_state")) {
            theaterFailure("初始状态只能在创建或修改草稿时设置")
        }
        val id = args.required("room_id")
        val room = writableRoom(id)
        when (action) {
            "clone_as_draft" -> {
                if (room.spoilerLocked && queries.viewer(room) != StoryReader.Director) theaterFailure("防剧透锁定房间不能克隆", TheaterError.ACCESS_DENIED)
                val cloned = manager.cloneRoomAsDraft(id, args.nonBlank("title"), args.flag("include_portrait_overrides") ?: true,
                    viewerIsDirector = queries.viewer(room) == StoryReader.Director)
                return@changePortraitReferences buildJsonObject { put("action", action); put("id", cloned.sessionId); put("source_room_id", id) }
            }
            "create_bookmark" -> {
                val anchor = args.nonBlank("message_id") ?: room.activeHeadMessageId ?: theaterFailure("房间缺少消息锚点")
                val bookmark = runs.createChapterBookmark(id, anchor, args.required("title"), args.text("note"), createdBy = "AGENT")
                return@changePortraitReferences buildJsonObject {
                    put("action", action); put("id", bookmark.id); put("room_id", id)
                    put("bookmark", bookmark.toTheaterJson())
                }
            }
        }
        manager.requireDraftRoom(room)
        when (action) {
            "update_draft" -> updateRoom(room, args, draft = true)
            "add_participant" -> return@changePortraitReferences receipt(action, manager.addParticipant(id,
                participant(args.requiredObject("participant"))).id)
            "set_participant_presence" -> {
                val issues = TheaterIssues()
                val participantId = issues.read { args.required("participant_id") }
                val present = issues.read { args.requiredFlag("present") }
                val note = issues.read { args.text("note") }
                issues.check()
                manager.setDraftParticipantPresence(id, requireNotNull(participantId), requireNotNull(present), note.orEmpty())
            }
            "bind_lorebook" -> return@changePortraitReferences receipt(action, catalog.bindLorebook(id, args.required("lorebook_id")).id)
            else -> theaterFailure("不支持的房间操作")
        }
        receipt(action, id)
    }

    private suspend fun participant(args: TheaterArgs): StoryParticipantDraft {
        if (args.has("participant_id")) args.invalid("participant_id", "创建席位时由房间生成席位标识")
        val kind = args.enum("kind", StoryActorKind.entries) ?: StoryActorKind.CHARACTER
        if (kind == StoryActorKind.GM) {
            args.validateHostArguments(creating = true)
            return StoryParticipantDraft.host(
                args.nonBlank("model_id"), args.obj("sampling")?.json?.toString(),
                args.nonBlank("speech_model_id"), args.nonBlank("voice_id"),
            )
        }
        val present = args.flag("present") ?: true
        val note = args.text("absence_note").orEmpty()
        val patch = args.participantPatch()
        args.nonBlank("character_id")?.let { id ->
            requireCharacter(id)
            val base = catalog.buildCharacterParticipantSnapshot(id, kind)
            return base.copy(present = present, absenceNote = note,
                appearance = patch.appearance ?: base.appearance, speechStyle = patch.speechStyle ?: base.speechStyle,
                mannerisms = patch.mannerisms ?: base.mannerisms, boundaries = patch.boundaries ?: base.boundaries)
        }
        return StoryParticipantDraft(
            name = args.required("name"), kind = kind, description = patch.description.orEmpty(),
            personality = patch.personality.orEmpty(), scenario = patch.scenario.orEmpty(),
            messageExamples = patch.messageExamples.orEmpty(), postHistoryInstructions = patch.postHistoryInstructions.orEmpty(),
            prompt = patch.systemPrompt.orEmpty(), secretNotes = patch.secretNotes.orEmpty(), modelId = patch.modelId,
            samplingJson = args.obj("sampling")?.json?.toString(), speechModelId = patch.speechModelId, voiceId = patch.voiceId,
            saveToLibrary = args.flag("save_to_library") ?: false,
            present = present, absenceNote = note,
            appearance = patch.appearance.orEmpty(), speechStyle = patch.speechStyle.orEmpty(),
            mannerisms = patch.mannerisms.orEmpty(), boundaries = patch.boundaries.orEmpty(),
        )
    }

    private suspend fun updateRoom(room: StoryRoomEntity, args: TheaterArgs, draft: Boolean) {
        val id = room.sessionId
        val perspective = args.perspective()
        val participationMode = args.participationMode()
        if (draft && perspective == StoryPerspective.DIRECTOR &&
            room.perspectiveMode != perspective.name &&
            participationMode != StoryParticipationMode.DIRECTOR
        ) {
            theaterFailure(DIRECTOR_MODE_SWITCH, TheaterError.ACCESS_DENIED)
        }
        if (args.flag("spoiler_locked") == false && room.spoilerLocked) theaterFailure("剧场工具不能解除防剧透锁", TheaterError.ACCESS_DENIED)
        if (room.spoilerLocked && (perspective == StoryPerspective.DIRECTOR ||
                participationMode == StoryParticipationMode.DIRECTOR || args.has("persona_id", "opening"))) {
            theaterFailure("防剧透锁定时不能修改房间保密设置", TheaterError.ACCESS_DENIED)
        }
        if (!draft && args.has("opening")) theaterFailure("开场白只能在草稿房间修改")
        val previousConfig = room.playerSnapshot().roomConfig.externalKnowledge
        val external = args.externalKnowledge(previousConfig)
        val director = room.perspectiveMode == "DIRECTOR" && room.allowsDirector()
        if (external != null && external != previousConfig && !room.canChangeExternalKnowledge(director)) {
            theaterFailure("防剧透锁定时玩家不能修改外部资料挂载", TheaterError.ACCESS_DENIED)
        }
        args.text("title")?.let { manager.renameRoom(id, it) }
        manager.updateSettings(id, args.scheduling(), args.integer("max_auto_replies"),
            args.flag("allow_backstage_actions"), args.flag("allow_self_state_write"))
        if (args.has("model_id")) manager.updateRoomModel(id, args.nonBlank("model_id"))
        if (args.has("persona_id")) manager.switchRoomPlayerPersona(id, args.nonBlank("persona_id"))
        perspective?.let {
            if (it == StoryPerspective.DIRECTOR && !room.allowsDirector()) {
                theaterFailure("导演模式处于锁定状态", TheaterError.ACCESS_DENIED)
            }
            manager.setPerspective(id, it)
        }
        args.multiline("opening")?.let { manager.updateDraftOpening(id, it) }
        if (draft) args.initialState()?.let { manager.updateDraftInitialState(id, it) }
        if (draft && args.has("initial_relations")) manager.updateDraftInitialRelations(id, args.initialRelations())
        manager.updateRoomConfig(id, args.budgetPreset(), args.flag("rag_enabled"), args.flag("graph_enabled"),
            args.flag("quick_choices_enabled"), args.flag("presence_isolation_enabled"), external, director,
            ragTopK = args.integer("rag_top_k"),
            autoCompactionThreshold = args.number("auto_compaction_threshold"),
            keepRecentMessages = args.integer("keep_recent_messages"),
            characterWordTarget = args.integer("character_word_target"),
            narratorWordTarget = args.integer("narrator_word_target"),
            narratorModelId = args.text("narrator_model_id"),
            clearNarratorModel = args.json["narrator_model_id"] == JsonNull,
            hostModelId = args.text("host_model_id"),
            clearHostModel = args.json["host_model_id"] == JsonNull,
            intentExpanderModelId = args.text("intent_expander_model_id"),
            clearIntentExpanderModel = args.json["intent_expander_model_id"] == JsonNull,
            playerIntentWordTarget = args.integer("player_intent_word_target"),
            playerIntentPov = args.playerIntentPov(),
            defaultInputMode = args.defaultInputMode(),
            participationMode = participationMode,
            narrativeStyle = args.narrativeStyle(),
            hostCastProposalsEnabled = args.flag("host_cast_proposals_enabled"),
        )
        // 更新现有席位使用 participant_id，继承建房与单席位编辑的字段和权限。
        val edited = hashSetOf<String>()
        args.objects("participants", required = false).forEach { participant ->
            val participantId = participant.required("participant_id")
            if (!edited.add(participantId)) participant.invalid("participant_id", "同一席位只能更新一次")
            participant.json.keys.firstOrNull { it != "participant_id" && it !in theaterProfileArguments }?.let {
                participant.invalid(it, "房间演员更新包含未声明字段")
            }
            val seat = rooms.getParticipants(id).firstOrNull { it.id == participantId }
                ?: participant.invalid("participant_id", "席位不存在")
            if (seat.kind == "GM") participant.validateHostArguments(creating = false)
            if (room.spoilerLocked && participant.has("secret_notes", "system_prompt", "post_history_instructions")) {
                theaterFailure("防剧透锁定时不能修改演员保密字段", TheaterError.ACCESS_DENIED)
            }
            manager.updateParticipant(id, participantId, participant.participantPatch())
        }
        if (args.flag("spoiler_locked") == true && !room.spoilerLocked) manager.setSpoilerLock(id, true)
        val previousScenario = room.playerSnapshot().scenario
        args.roomScenario(previousScenario)?.let {
            val proposed = if (director) it else it.copy(
                hiddenTruth = previousScenario.hiddenTruth, worldTimeline = previousScenario.worldTimeline,
                privateObjective = previousScenario.privateObjective,
            )
            manager.updateRoomScenario(id, proposed, director)
        }
    }

    private suspend fun admin(action: String, args: TheaterArgs): JsonObject = run {
        if (action != "update_started_room" && args.has("external_knowledge")) {
            theaterFailure("只有更新已开演房间时可以指定外部资料")
        }
        if (action == "reset_to_draft") {
            val id = args.required("room_id")
            val room = writableRoom(id)
            if (room.spoilerLocked) theaterFailure("防剧透锁只能由用户在剧场内解除", TheaterError.ACCESS_DENIED)
            manager.resetRoomToDraft(id, allowWhenSpoilerLocked = false)
            return@run receipt(action, id)
        }
        if (action == "delete_room") {
            val id = args.required("room_id")
            writableRoom(id)
            return@run receipt(action, id, manager.deleteRoom(id))
        }
        catalog.changePortraitReferences {
            val (id, count) = when (action) {
                "delete_character", "delete_persona", "delete_lorebook" -> {
                    val kind = action.removePrefix("delete_")
                    val id = args.required("${kind}_id")
                    relatedRoomIds(kind, id).forEach { writableRoom(it) }
                    val count = when (kind) {
                        "character" -> catalog.deleteCharacter(id)
                        "persona" -> catalog.deletePersona(id)
                        else -> catalog.deleteLorebook(id)
                    }
                    id to count
                }
                else -> {
                    val id = args.required("room_id")
                    val room = writableRoom(id)
                    val count = when (action) {
                        "update_started_room" -> {
                            updateRoom(room, args, draft = false)
                            1
                        }
                        "update_room_participant" -> {
                            val participantId = args.required("participant_id")
                            if (rooms.getParticipants(id).any { it.id == participantId && it.kind == "GM" }) {
                                args.validateHostArguments(creating = false)
                            }
                            if (room.spoilerLocked && args.has("secret_notes", "system_prompt", "post_history_instructions")) {
                                theaterFailure("防剧透锁定时不能修改演员保密字段", TheaterError.ACCESS_DENIED)
                            }
                            manager.updateParticipant(id, participantId, args.participantPatch())
                            1
                        }
                        "set_participant_presence" -> {
                            if (room.spoilerLocked && args.has("note")) theaterFailure("防剧透锁定时不能修改演员备注", TheaterError.ACCESS_DENIED)
                            manager.setParticipantPresence(id, args.required("participant_id"),
                                args.requiredFlag("present"), args.text("note").orEmpty())
                            1
                        }
                        "unbind_lorebook" -> catalog.unbindLorebook(id, args.required("binding_id"))
                        else -> theaterFailure("不支持的剧场管理操作")
                    }
                    id to count
                }
            }
            receipt(action, id, count)
        }
    }

    private suspend fun media(action: String, args: TheaterArgs, sessionId: String): JsonObject = when (action) {
        "bind_avatar", "clear_avatar", "bind_room_avatar", "clear_room_avatar",
        "bind_persona_avatar", "clear_persona_avatar" -> avatarMedia(action, args, sessionId)
        "bind_scene_image", "bind_room_scene_image" -> bindSceneImage(action, args, sessionId)
        "set_active_scene" -> db.runInDatabaseTransaction {
            val roomId = args.required("room_id")
            val bindingId = args.required("binding_id")
            writableRoom(roomId)
            requireRoomScene(roomId, bindingId)
            catalog.setActiveRoomScene(roomId, bindingId, viewId = args.nonBlank("view_id"), updatedBy = "AGENT",
                syncCast = args.flag("sync_cast") ?: true)
            receipt(action, bindingId)
        }
        "set_scene_cast" -> db.runInDatabaseTransaction {
            val roomId = args.required("room_id")
            val bindingId = args.required("binding_id")
            val participantIds = args.strings("participant_ids") ?: args.missing("participant_ids", JsonArray(emptyList()))
            writableRoom(roomId)
            requireRoomScene(roomId, bindingId)
            val room = manager.updateSceneCast(roomId, bindingId, participantIds)
            val castMap = room.playerSnapshot().roomConfig.sceneCastMap
            buildJsonObject {
                put("action", action)
                put("id", bindingId)
                put("room_id", roomId)
                put("binding_id", bindingId)
                put("participant_ids", JsonArray(castMap[bindingId].orEmpty().map(::JsonPrimitive)))
                put("scene_cast_map", storySnapshotJson.encodeToJsonElement(castMap))
            }
        }
        else -> portraitMedia(action, args, sessionId)
    }

    private suspend fun requireRoomScene(roomId: String, bindingId: String): SessionSceneAssetEntity =
        db.storySceneAssetDao().getRoomScene(bindingId)?.takeIf { it.sessionId == roomId }
            ?: theaterFailure("场景未绑定到当前房间", TheaterError.NOT_FOUND)

    private suspend fun requireScene(sceneId: String): StorySceneAssetEntity =
        catalog.getScene(sceneId) ?: theaterFailure("场景不存在", TheaterError.NOT_FOUND)

    private suspend fun bindSceneImage(action: String, args: TheaterArgs, sessionId: String): JsonObject {
        val roomId = if (action == "bind_room_scene_image") args.required("room_id") else null
        val id = args.required(if (roomId == null) "scene_id" else "binding_id")
        val label = args.nonBlank("view_label")
        val path = workspaceVirtualPath(args.required("workspace_path"))
        if (roomId == null) requireScene(id) else {
            writableRoom(roomId)
            requireRoomScene(roomId, id)
        }
        workspace.stage(sessionId, path) { _, bytes, probe ->
            if (probe.video || probe.animated || (probe.container == "png" && hasPngAnimation(bytes))) {
                theaterFailure("场景图须使用静态图片")
            }
            // 在资料库引用事务内重新读取目标，确保同名槽替换并保留其它槽位。
            catalog.changePortraitReferences { removed ->
                val manifest = if (roomId == null) requireScene(id).manifest() else {
                    writableRoom(roomId)
                    requireRoomScene(roomId, id).manifest()
                }
                val existing = label?.let { name -> manifest.views.filter { it.label == name } }.orEmpty()
                if (existing.size > 1) args.invalid("view_label", "存在多个同名视角，请先核对场景视图名称")
                val viewId = label?.let { existing.singleOrNull()?.id ?: storyId() }
                if (roomId == null) {
                    catalog.importSceneImage(id, bytes, viewId, label.orEmpty())
                } else {
                    val asset = withContext(NonCancellable) {
                        catalog.importPortraitAsset(bytes).also { removed += it.paths() }
                    }
                    val updated = if (viewId == null) manifest.copy(default = asset) else {
                        val slot = StorySceneViewSlot(viewId, checkNotNull(label), asset)
                        manifest.copy(views = if (existing.isEmpty()) manifest.views + slot
                            else manifest.views.map { if (it.id == viewId) slot else it })
                    }
                    catalog.updateRoomScene(roomId, id, StoryRoomScenePatch(manifest = updated))
                }
            }
        }
        return receipt(action, id)
    }

    private suspend fun avatarMedia(action: String, args: TheaterArgs, sessionId: String): JsonObject {
        val roomId = if (action in setOf("bind_room_avatar", "clear_room_avatar")) args.required("room_id") else null
        val personaTarget = action in setOf("bind_persona_avatar", "clear_persona_avatar")
        val personaMissing = "玩家人设不存在"
        val characterMissing = "剧场角色不存在"
        val id = when {
            roomId != null -> args.required("participant_id")
            personaTarget -> args.nonBlank("persona_id") ?: theaterFailure(personaMissing, TheaterError.NOT_FOUND)
            else -> args.nonBlank("character_id") ?: theaterFailure(characterMissing, TheaterError.NOT_FOUND)
        }
        suspend fun checkTarget() {
            when {
                roomId != null -> {
                    writableRoom(roomId)
                    val seat = manager.getCast(roomId).firstOrNull { it.id == id }
                        ?: theaterFailure("席位不存在或已移除", TheaterError.NOT_FOUND)
                    if (seat.kind == "GM") args.invalid("participant_id", "头像仅适用于普通角色席位", JsonNull)
                }
                personaTarget -> catalog.getPersona(id) ?: theaterFailure(personaMissing, TheaterError.NOT_FOUND)
                else -> requireCharacter(id)
            }
        }
        checkTarget()

        suspend fun update(image: ByteArray?) = catalog.changePortraitReferences {
            checkTarget()
            when {
                roomId != null -> {
                    val next = image?.let { bytes ->
                        withContext(NonCancellable) {
                            avatars.saveImage(bytes).also { catalog.discardUnreferencedAvatar(it) }
                        }
                    }
                    manager.updateParticipant(roomId, id, StoryParticipantPatch(avatarPath = next, updateAvatarPath = true))
                }
                personaTarget -> catalog.updatePersonaAvatar(id, image)
                else -> catalog.updateCharacterAvatar(id, image)
            }
        }

        if (action.startsWith("bind_")) {
            val crop = args.crop() ?: NormalizedCropRect.FULL
            workspace.stage(sessionId, args.required("workspace_path")) { _, bytes, probe ->
                if (probe.video || probe.animated || (probe.container == "png" && hasPngAnimation(bytes))) {
                    theaterFailure("头像须使用静态图片")
                }
                update(workspace.cropImage(bytes, crop, 2048))
            }
        } else update(null)
        return receipt(action, id)
    }

    private suspend fun portraitMedia(action: String, args: TheaterArgs, sessionId: String): JsonObject {
        val roomTarget = action in setOf("bind_room_portrait_override", "clear_room_portrait_override")
        val id = args.required(if (roomTarget) "room_id" else "character_id")
        val participant = if (roomTarget) args.required("participant_id") else null
        if (participant != null) {
            writableRoom(id)
            if (rooms.getParticipants(id).any { it.id == participant && it.kind == "GM" }) {
                args.invalid("participant_id", "房间立绘仅适用于普通角色席位（kind = CHARACTER）", JsonNull)
            }
        }
        val mood = args.nonBlank("mood")?.let {
            StoryMood.fromKey(if (it == "shy") StoryMood.NERVOUS.key else it) ?: theaterFailure("未知立绘情绪")
        }

        suspend fun update(asset: StoryPortraitAsset?) = catalog.changePortraitReferences {
            if (participant != null) {
                writableRoom(id)
                if (asset == null) manager.clearRoomPortraitOverride(id, participant, mood)
                else manager.setRoomPortraitOverride(id, participant, mood, asset)
            } else {
                requireCharacter(id)
                if (mood == null) catalog.setCharacterDefaultPortrait(id, asset)
                else catalog.setCharacterExpressionPortrait(id, mood, asset)
            }
        }

        when (action) {
            "clear_portrait", "clear_room_portrait_override" -> update(null)
            "bind_portrait", "bind_room_portrait_override" -> {
                val crop = args.crop()
                workspace.stage(sessionId, args.required("workspace_path")) { file, bytes, probe ->
                    if (probe.video && crop != null) theaterFailure("工作区视频直绑须使用已经裁切的成片")
                    if (probe.video && (probe.durationMs ?: 0L) !in 1L..20_000L) theaterFailure("循环立绘视频须在 20 秒以内")
                    val image = if (probe.video || probe.animated) bytes
                    else workspace.cropImage(bytes, crop ?: NormalizedCropRect.FULL, 2048)
                    withContext(NonCancellable) {
                        val cover = if (probe.animated && crop != null) workspace.cropImage(bytes, crop, 1024) else null
                        val asset = if (probe.video) catalog.importPortraitAssetFromFile(file)
                        else catalog.importPortraitAssetWithCover(image, cover)
                        try {
                            update(asset)
                        } finally {
                            catalog.discardUnreferencedPortrait(asset)
                        }
                    }
                }
            }
            else -> theaterFailure("不支持的剧场媒体操作")
        }
        return receipt(action, participant ?: id)
    }

    private suspend fun writableRoom(id: String): StoryRoomEntity {
        val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        if (runs.isRoomBusy(id)) theaterFailure("请先等待房内回合结束", TheaterError.ROOM_PHASE_CONFLICT)
        return room
    }

    private suspend fun requireCharacter(id: String): CharacterCardEntity =
        catalog.getCharacter(id) ?: theaterFailure("剧场角色不存在", TheaterError.NOT_FOUND)

    private suspend fun requireUnlockedReferences(ids: List<String>) {
        if (ids.any { rooms.getRoom(it)?.spoilerLocked == true }) theaterFailure("防剧透锁定时不能修改保密字段", TheaterError.ACCESS_DENIED)
    }

    private suspend fun relatedRoomIds(kind: String, id: String): List<String> =
        rooms.listTheaterSessions().map { it.id }.filter { roomId ->
            when (kind) {
                "character" -> rooms.getParticipants(roomId).any { it.characterCardId == id }
                "persona" -> rooms.getRoom(roomId)?.sourcePlayerPersonaId == id
                "lorebook" -> rooms.getLorebookBindings(roomId).any { it.sourceLorebookId == id }
                else -> false
            }
        }
}

private fun hasPngAnimation(bytes: ByteArray): Boolean {
    val chunks = ByteBuffer.wrap(bytes, 8, bytes.size - 8)
    while (chunks.remaining() >= 12) {
        val length = chunks.int
        if (length !in 0..chunks.remaining() - 8) return false
        when (chunks.int) {
            0x6163544c -> return true // acTL
            0x49444154 -> return false // IDAT，动画控制块必须在首个图像数据块之前。
        }
        chunks.position(chunks.position() + length + 4)
    }
    return false
}

internal fun receipt(action: String, id: String, count: Int? = null) = buildJsonObject {
    put("action", action)
    put("id", id)
    count?.let { put("affected", it) }
}

private fun List<String>.toStringJson(): String = JsonArray(map(::JsonPrimitive)).toString()

private fun StoryWorkspaceMediaProbe.toJson() = buildJsonObject {
    put("container", container)
    put("width", width)
    put("height", height)
    put("duration_ms", durationMs)
    put("has_alpha", hasAlpha)
    put("size_bytes", sizeBytes)
    put("kind", if (video) "video" else if (animated) "animated_image" else "image")
}
