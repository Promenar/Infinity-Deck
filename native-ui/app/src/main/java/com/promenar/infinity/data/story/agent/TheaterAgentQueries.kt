package com.promenar.infinity.data.story.agent

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryDiceUi
import com.promenar.infinity.data.story.access.StoryMessageUi
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.story.access.key
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.projectStoryStateBoard
import com.promenar.infinity.data.story.orchestration.stateBoardEditRevision
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import kotlinx.serialization.json.*

internal class TheaterAgentQueries(
    private val db: InfinityDatabase,
    private val catalog: StoryCatalogRepository,
    private val manager: StoryRoomManager,
    private val access: StoryAccessPolicy,
    private val externalKnowledgeService: StoryExternalKnowledgeService,
) {
    private val rooms = db.storyRoomDao()

    suspend fun execute(action: String, args: TheaterArgs): JsonObject {
        val keyword = args.text("keyword").orEmpty()
        val limit = args.integer("limit")?.coerceIn(1, 100) ?: 30
        return when (action) {
            "list_rooms" -> results(rooms.listTheaterSessions().filter { it.title.contains(keyword, true) }
                .take(limit).mapNotNull { session -> rooms.getRoom(session.id)?.let { roomSummary(session, it) } })
            "list_library_collections" -> results(externalKnowledgeService.listAvailableCollections()
                .filter { it.title.contains(keyword, true) }.take(limit).map {
                    buildJsonObject {
                        put("id", it.id)
                        put("kind", it.kind)
                        put("title", it.title)
                        put("document_count", it.documentCount)
                        put("vectorized_count", it.vectorizedCount)
                        put("node_count", it.nodeCount)
                        put("edge_count", it.edgeCount)
                    }
                })
            "list_collection_chapters" -> results(externalKnowledgeService.listCollectionChapters(
                args.required("collection_id"), args.integer("offset") ?: 0, args.integer("limit") ?: 500,
            ).map { buildJsonObject { put("doc_id", it.docId); put("title", it.title); put("ordinal", it.ordinal) } })
            "list_collection_characters" -> results(externalKnowledgeService.listCutoffCharacters(
                args.required("collection_id"), args.nonBlank("cutoff_doc_id"), args.integer("limit") ?: 24,
                args.integer("cutoff_ordinal"),
            ).map {
                buildJsonObject {
                    put("node_id", it.nodeId)
                    put("name", it.name)
                    put("type", it.type)
                    put("evidence_count", it.evidenceCount)
                }
            })
            "get_room" -> getRoom(args.required("room_id"), args.flag("include_history") ?: true, limit)
            "list_characters" -> results(db.characterCardDao().getAll()
                .filter { it.name.contains(keyword, true) || it.descriptionShort.contains(keyword, true) }
                .take(limit).map { it.publicSummary() })
            "get_character" -> (catalog.getCharacter(args.required("character_id"))
                ?: theaterFailure("剧场角色不存在", TheaterError.NOT_FOUND)).publicSummary(detail = true)
            "list_personas" -> results(db.playerPersonaDao().getAll().filter { it.name.contains(keyword, true) }
                .take(limit).map { persona ->
                    buildJsonObject {
                        put("id", persona.id)
                        put("name", persona.name)
                        put("description", persona.description)
                        put("is_default", persona.defaultSlot != null)
                        put("has_avatar", persona.avatarPath != null)
                    }
                })
            "list_lorebooks" -> results(db.lorebookDao().getAll().filter { it.name.contains(keyword, true) }
                .take(limit).map { book ->
                    buildJsonObject { put("id", book.id); put("name", book.name); put("description", book.description) }
                })
            "get_lorebook" -> getLorebook(args.required("lorebook_id"), limit)
            "preview_delete" -> previewDelete(args.required("kind"), args.required("id"))
            else -> theaterFailure("不支持的剧场查询")
        }
    }

    private fun roomSummary(session: SessionEntity, room: StoryRoomEntity) = buildJsonObject {
        put("id", room.sessionId)
        put("title", session.title)
        put("perspective", viewer(room).key)
        put("spoiler_locked", room.spoilerLocked)
        put("scheduling", room.schedulingMode)
        put("max_auto_replies", room.maxAutoReplies)
        val snapshot = room.playerSnapshot()
        val config = snapshot.roomConfig
        put("budget_preset", config.contextBudgetPreset.name)
        put("rag_enabled", config.ragEnabled)
        put("rag_top_k", config.ragTopK)
        put("auto_compaction_threshold", config.autoCompactionThreshold)
        put("keep_recent_messages", config.keepRecentMessages)
        put("character_word_target", config.characterWordTarget)
        put("narrator_word_target", config.narratorWordTarget)
        put("narrator_model_id", config.narratorModelId)
        put("host_model_id", config.hostModelId)
        put("intent_expander_model_id", config.intentExpanderModelId)
        put("player_intent_word_target", config.playerIntentWordTarget)
        put("player_intent_pov", config.playerIntentPov.name)
        put("default_input_mode", config.defaultInputMode.name)
        put("graph_enabled", config.graphEnabled)
        put("quick_choices_enabled", config.quickChoicesEnabled)
        put("presence_isolation_enabled", config.presenceIsolationEnabled)
        putJsonObject("scenario") {
            val scenario = snapshot.scenario
            put("current_act", scenario.currentAct)
            put("public_objective", scenario.publicObjective)
            put("premise", scenario.premise)
            if (viewer(room) == StoryReader.Director) {
                put("hidden_truth", scenario.hiddenTruth)
                put("world_timeline", scenario.worldTimeline)
                put("private_objective", scenario.privateObjective)
            }
        }
    }

    fun viewer(room: StoryRoomEntity): StoryReader =
        if (!room.spoilerLocked && room.perspectiveMode == "DIRECTOR" && room.allowsDirector()) StoryReader.Director
        else StoryReader.Player

    suspend fun inspectStateBoard(id: String, runs: StoryRunStore): JsonObject {
        val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        val reader = viewer(room)
        val scope = access.openScope(id, reader, StoryReader.Player)
        val projected = projectStoryStateBoard(scope, runs.boardFor(scope))
        fun fieldVisibility(field: StoryProjectedField, owner: String?): StoryStateFieldVisibility = when {
            field.acl.visibility == StoryVisibility.PUBLIC -> StoryStateFieldVisibility.PUBLIC
            owner == STORY_PLAYER_OWNER_ID -> if (reader == StoryReader.Player || field.acl.visibleTo?.contains("PLAYER") == true)
                StoryStateFieldVisibility.PLAYER_PRIVATE else StoryStateFieldVisibility.GM_ONLY
            owner != null && field.acl.isActorSecret(owner) -> StoryStateFieldVisibility.ACTOR_SECRET
            owner != null && (field.acl.isActorPlayer(owner) || reader == StoryReader.Player) -> StoryStateFieldVisibility.ACTOR_PLAYER
            owner == null && (field.acl.visibleTo?.contains("PLAYER") == true || reader == StoryReader.Player) ->
                StoryStateFieldVisibility.PLAYER_PRIVATE
            else -> StoryStateFieldVisibility.GM_ONLY
        }
        fun directory(target: String, owner: String?, partition: StoryProjectedPartition) = buildJsonObject {
            put("target", target)
            put("title", partition.title)
            putJsonArray("fields") {
                partition.fields.forEach { field -> add(buildJsonObject {
                    put("id", field.id)
                    put("key", field.key)
                    put("label", field.label)
                    put("type", field.type)
                    put("visibility", fieldVisibility(field, owner).name)
                    if (reader == StoryReader.Director) {
                        put("visible_to", field.acl.visibleTo?.let { JsonArray(it.map(::JsonPrimitive)) } ?: JsonNull)
                    }
                }) }
            }
        }
        return buildJsonObject {
            put("room_id", id)
            put("viewer", reader.key)
            put("spoiler_locked", room.spoilerLocked)
            put("revision", room.stateBoardEditRevision())
            put("shared", directory("shared", null, projected.shared))
            put("cards", JsonArray(projected.cards.map { directory(it.id, it.ownerId, it.partition) }))
        }
    }

    private suspend fun getRoom(id: String, history: Boolean, limit: Int): JsonObject {
        catalog.ensureRoomPortraitsBackfilled()
        return db.withTransaction { readRoom(id, history, limit) }
    }

    private suspend fun readRoom(id: String, history: Boolean, limit: Int): JsonObject {
        val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        val session = rooms.getSession(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        val viewer = viewer(room)
        val director = viewer == StoryReader.Director
        val participants = manager.getCast(id).map { it.withoutHostProfile() }.map { seat ->
            val profile = seat.snapshot()
            buildJsonObject {
                put("id", seat.id)
                put("name", seat.displayName)
                put("kind", seat.kind)
                put("has_avatar", seat.avatarPath != null)
                put("has_portrait", seat.kind != "GM" && seat.resolvePortrait() != null)
                val moods = if (seat.kind == "GM") emptyList()
                else seat.effectivePortraitManifest().configuredExpressionMoods().sorted()
                put("moods", JsonArray(moods.map(::JsonPrimitive)))
                put("present", seat.presence == "PRESENT")
                put("description", profile.description)
                if (director) {
                    put("secret_notes", seat.secretNotes)
                    put("system_prompt", profile.systemPrompt)
                    put("post_history_instructions", profile.postHistoryInstructions)
                }
            }
        }
        val bindings = if (room.spoilerLocked) null else rooms.getLorebookBindings(id).map { binding ->
            buildJsonObject { put("binding_id", binding.id); put("lorebook_id", binding.sourceLorebookId) }
        }
        val visibleHistory = if (history && !room.spoilerLocked) projectHistory(id, viewer, limit) else null
        return buildJsonObject {
            roomSummary(session, room).forEach { (key, value) -> put(key, value) }
            val external = room.playerSnapshot().roomConfig.externalKnowledge
            putJsonObject("external_knowledge") {
                put("enabled", external.enabled)
                put("graph_enabled", external.graphEnabled)
                if (!room.spoilerLocked || director) {
                    if (director) put("spoiler_policy", external.spoilerPolicy.name)
                    putJsonArray("collections") {
                        external.collections.forEach { mount ->
                            add(buildJsonObject {
                                put("collection_id", mount.collectionId)
                                put("cutoff_doc_id", mount.cutoffDocId)
                                mount.cutoffOrdinal?.let { put("cutoff_ordinal", it) }
                            })
                        }
                    }
                    put("document_ids", JsonArray(external.documentIds.map(::JsonPrimitive)))
                    put("folder_ids", JsonArray(external.folderIds.map(::JsonPrimitive)))
                }
            }
            putJsonObject("player") {
                val player = room.playerSnapshot()
                put("name", player.name)
                put("description", player.description)
                put("has_avatar", room.playerAvatarPath != null)
                if (director) put("secret_notes", player.secretNotes)
            }
            put("participants", JsonArray(participants))
            bindings?.let { put("lorebooks", JsonArray(it)) }
            visibleHistory?.let { (messages, dice) ->
                put("messages", JsonArray(messages))
                put("dice", JsonArray(dice))
            }
        }
    }

    private suspend fun projectHistory(id: String, viewer: StoryReader, limit: Int): Pair<List<JsonObject>, List<JsonObject>> {
        val scope = access.openScope(id, viewer, StoryReader.Player)
        val visible = access.projectMessages(scope).filterIsInstance<StoryMessageUi.Visible>().takeLast(limit)
        val messages = visible.map { item ->
            buildJsonObject {
                put("id", item.messageId)
                put("author", item.authorDisplayName)
                put("content", item.content)
            }
        }
        val shown = visible.mapTo(hashSetOf()) { it.messageId }
        val dice = db.storyArtifactDao().getAllDiceRolls(id).filter { it.anchorMessageId in shown }.mapNotNull { roll ->
            val item = access.projectDice(scope, roll) as? StoryDiceUi.Visible ?: return@mapNotNull null
            buildJsonObject {
                put("message_id", roll.anchorMessageId)
                put("result", Json.parseToJsonElement(item.roll.resultJson))
            }
        }
        return messages to dice
    }

    private suspend fun getLorebook(id: String, limit: Int): JsonObject {
        val data = catalog.getLorebook(id) ?: theaterFailure("世界书不存在", TheaterError.NOT_FOUND)
        return buildJsonObject {
            put("id", id)
            put("name", data.book.name)
            put("description", data.book.description)
            putJsonArray("entries") {
                data.book.entries.filter { it.visibleRoles == null || "PLAYER" in it.visibleRoles }.take(limit).forEach { entry ->
                    add(buildJsonObject { put("id", entry.id); put("name", entry.name); put("content", entry.content) })
                }
            }
        }
    }

    private suspend fun previewDelete(kind: String, id: String): JsonObject {
        val exists = when (kind) {
            "room" -> rooms.getRoom(id) != null
            "character" -> catalog.getCharacter(id) != null
            "persona" -> catalog.getPersona(id) != null
            "lorebook" -> db.lorebookDao().getById(id) != null
            else -> theaterFailure("删除目标类型无效")
        }
        return buildJsonObject {
            put("id", id)
            put("kind", kind)
            put("exists", exists)
            put("requires_approval", true)
            put("effect", if (kind == "room") "移除房间及房间历史" else "移除库内条目，保留已有房间快照")
        }
    }

    private fun CharacterCardEntity.publicSummary(detail: Boolean = false) = buildJsonObject {
        put("id", id)
        put("name", name)
        put("short_description", descriptionShort)
        if (detail) {
            put("description", description)
            put("personality", personality)
            put("scenario", scenario)
            put("has_avatar", avatarPath != null)
            val manifest = portraitManifest()
            put("has_portrait", manifest.default != null)
            val neutral = StoryMood.NEUTRAL.key.takeIf { it in manifest.expressions }
            val moods = (manifest.configuredExpressionMoods() + listOfNotNull(neutral)).sorted()
            put("moods", JsonArray(moods.map(::JsonPrimitive)))
        }
    }

    private fun results(items: List<JsonObject>) = buildJsonObject { put("items", JsonArray(items)) }
}
