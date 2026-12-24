package com.promenar.infinity.data.story.agent

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryDiceUi
import com.promenar.infinity.data.story.access.StoryMessageUi
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.story.access.key
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.external.StoryExternalFileCandidate
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.resolveStoryScene
import com.promenar.infinity.data.story.orchestration.projectStoryStateBoard
import com.promenar.infinity.data.story.orchestration.stateBoardEditRevision
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.story.relation.StoryRelationService
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.orchestration.storyNativeStageTools
import com.promenar.infinity.data.story.orchestration.storyStateUpdateOps
import com.promenar.infinity.domain.tool.ToolExecutionTargets
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StorySceneAssetEntity
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.orchestration.studioSettlementActions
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
            "capabilities" -> theaterCapabilities()
            "list_bookmarks" -> {
                val id = args.required("room_id")
                val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
                results(StoryRunStore(db, access, System::currentTimeMillis).listChapterBookmarks(id, viewer(room)).map { it.toTheaterJson() })
            }
            "export_transcript" -> exportTranscript(args)
            "list_rooms" -> results(rooms.listTheaterSessions().filter { it.title.contains(keyword, true) }
                .take(limit).mapNotNull { session -> rooms.getRoom(session.id)?.let { roomSummary(session, it) } })
            "list_library_files" -> listLibraryFiles(keyword, args.integer("limit")?.coerceIn(1, 200) ?: 50)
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
            "list_scenes" -> results(catalog.listScenes().filter { scene ->
                scene.name.contains(keyword, true) || scene.atmosphere.contains(keyword, true) ||
                    scene.description.contains(keyword, true) || scene.sceneTags().any { it.contains(keyword, true) }
            }.take(limit).map { scene -> sceneSummary(scene, detail = false) })
            "get_scene" -> sceneSummary(catalog.getScene(args.required("scene_id"))
                ?: theaterFailure("场景不存在", TheaterError.NOT_FOUND), detail = true)
            "list_room_scenes" -> listRoomScenes(args.required("room_id"))
            "list_stage_media" -> listStageMedia(args.required("room_id"),
                args.enum("kind", StoryStageMediaKind.entries), limit)
            "list_lorebooks" -> results(db.lorebookDao().getAll().filter { it.name.contains(keyword, true) }
                .take(limit).map { book ->
                    buildJsonObject { put("id", book.id); put("name", book.name); put("description", book.description) }
                })
            "get_lorebook" -> getLorebook(args.required("lorebook_id"), limit)
            "preview_delete" -> previewDelete(args.required("kind"), args.required("id"))
            else -> theaterFailure("不支持的剧场查询")
        }
    }

    private suspend fun listLibraryFiles(keyword: String, limit: Int): JsonObject {
        val files = externalKnowledgeService.listAvailableLibraryFiles()
        val filesById = files.associateBy { it.uuid }
        val rootIds = files.filter { it.isDirectory && it.parentUuid == null }.mapTo(hashSetOf()) { it.uuid }

        fun relativePath(file: StoryExternalFileCandidate): String {
            val segments = mutableListOf<String>()
            val visited = hashSetOf<String>()
            var current: StoryExternalFileCandidate? = file
            while (current != null && current.uuid !in rootIds && visited.add(current.uuid)) {
                segments.add(current.name)
                current = current.parentUuid?.let(filesById::get)
            }
            return segments.asReversed().joinToString("/", prefix = "/")
        }

        return results(files.asSequence()
            .filterNot { it.uuid in rootIds }
            .map { it to relativePath(it) }
            .filter { (file, path) -> file.name.contains(keyword, true) || path.contains(keyword, true) }
            .take(limit)
            .map { (file, path) ->
                buildJsonObject {
                    put("id", file.uuid)
                    put("name", file.name)
                    put("path", path)
                    put("is_directory", file.isDirectory)
                    put("parent_id", file.parentUuid?.takeIf { it.isNotBlank() && it !in rootIds }?.let(::JsonPrimitive) ?: JsonNull)
                    put("mime_type", file.mimeType?.let(::JsonPrimitive) ?: JsonNull)
                    put("vectorized", file.vectorized)
                    put("kg_extracted", file.kgExtracted)
                }
            }.toList())
    }

    private fun StorySceneAssetEntity.sceneTags(): List<String> =
        runCatching { Json.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList())

    private fun StoryPortraitAsset?.imageMetadata() = buildJsonObject {
        put("has_image", this@imageMetadata?.path?.isNotBlank() == true)
        this@imageMetadata?.let {
            put("width", it.width)
            put("height", it.height)
        }
    }

    private fun StorySceneManifest.imageFields() = buildJsonObject {
        put("default_image", default.imageMetadata())
        put("views", JsonArray(views.map { view ->
            buildJsonObject {
                put("id", view.id)
                put("label", view.label)
                view.asset.imageMetadata().forEach { (key, value) -> put(key, value) }
            }
        }))
    }

    private suspend fun sceneSummary(scene: StorySceneAssetEntity, detail: Boolean): JsonObject {
        val manifest = scene.manifest()
        val boundRooms = catalog.countBoundRooms(scene.id)
        return buildJsonObject {
            put("id", scene.id)
            put("name", scene.name)
            put("atmosphere", scene.atmosphere)
            put("tags", JsonArray(scene.sceneTags().map(::JsonPrimitive)))
            put("linked_lorebook_id", scene.linkedLorebookId)
            put("view_count", manifest.views.size)
            put("bound_room_count", boundRooms)
            if (detail) {
                put("description", scene.description)
                put("created_at", scene.createdAt)
                put("updated_at", scene.updatedAt)
                manifest.imageFields().forEach { (key, value) -> put(key, value) }
            }
        }
    }

    private suspend fun listRoomScenes(id: String): JsonObject {
        val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        val scenes = catalog.listRoomScenes(id)
        val castMap = room.playerSnapshot().roomConfig.sceneCastMap
        val scope = access.openScope(id, viewer(room), StoryReader.Player)
        val active = db.resolveStoryScene(scope, scenes)
        return buildJsonObject {
            put("room_id", id)
            put("active_scene_binding_id", active.sceneBindingId)
            put("active_scene_view_id", active.viewId)
            put("items", JsonArray(scenes.map { binding ->
                buildJsonObject {
                    put("id", binding.id)
                    put("source_scene_id", binding.sourceSceneId)
                    put("name", binding.name)
                    put("description", binding.description)
                    put("atmosphere", binding.atmosphere)
                    put("active", binding.id == active.sceneBindingId)
                    put("linked_participant_ids", JsonArray(castMap[binding.id].orEmpty().map(::JsonPrimitive)))
                    binding.manifest().imageFields().forEach { (key, value) -> put(key, value) }
                }
            }))
        }
    }

    private suspend fun listStageMedia(id: String, kind: StoryStageMediaKind?, limit: Int): JsonObject {
        val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        // 防剧透锁定时沿用剧场查询的安全摘要边界。
        if (room.spoilerLocked) return results(emptyList())
        val viewer = viewer(room)
        val scope = access.openScope(id, viewer, StoryReader.Player)
        val visible = db.storyArtifactDao().getArtifacts(id, StoryArtifactKind.STAGE_MEDIA.name).mapNotNull { row ->
            val anchor = scope.messagesById[row.anchorMessageId] ?: return@mapNotNull null
            if (!scope.knows(anchor, viewer) || !scope.access.isVisibleToReader(anchor.visibleToJson, viewer) ||
                !scope.access.isVisibleToReader(row.visibleToJson, viewer)) return@mapNotNull null
            val payload = StoryStageMediaCodec.decode(row.payloadJson) ?: return@mapNotNull null
            if (kind != null && payload.kind != kind) return@mapNotNull null
            row.anchorMessageId to payload
        }.sortedWith(compareByDescending<Pair<String, StoryStageMediaPayload>> { it.second.createdAt }.thenBy { it.second.id })
        return results(visible.take(limit).map { (anchorId, payload) ->
            buildJsonObject {
                put("id", payload.id)
                put("anchor_message_id", anchorId)
                put("kind", payload.kind.name.lowercase())
                put("purpose", payload.purpose.name.lowercase())
                put("replace_active_scene", payload.replaceActiveScene)
                put("target_scene_name", payload.targetSceneName)
                put("status", payload.status.name.lowercase())
                put("prompt", payload.prompt)
                put("aspect_ratio", payload.aspectRatio)
                put("duration_seconds", payload.durationSeconds)
                put("studio_session_id", payload.studioSessionId)
                put("media_path", payload.mediaPath?.let { runCatching { workspaceVirtualPath(it) }.getOrNull() })
                put("selected", payload.selected)
                put("created_at", payload.createdAt)
            }
        })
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
        put("participation_mode", config.participationMode.name)
        put("narrative_style", config.narrativeStyle.name)
        put("scene_cast_map", storySnapshotJson.encodeToJsonElement(config.sceneCastMap))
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
        put("host_cast_proposals_enabled", config.hostCastProposalsEnabled)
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
        val board = runs.boardFor(scope)
        val projected = projectStoryStateBoard(scope, if (room.isDirectorParticipation()) {
            board.copy(cards = board.cards.filterNot { it.isPlayerCard() })
        } else board)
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
        return db.runInDatabaseTransaction { readRoom(id, history, limit) }
    }

    private suspend fun readRoom(id: String, history: Boolean, limit: Int): JsonObject {
        val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        val session = rooms.getSession(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        val viewer = viewer(room)
        val director = viewer == StoryReader.Director
        val participants = manager.getCast(id).filterNot { it.profile().notYetJoinedOnBranch }
            .map { it.withoutHostProfile() }.map { seat ->
            val profile = seat.snapshot()
            buildJsonObject {
                put("id", seat.id)
                put("name", seat.displayName)
                put("kind", seat.kind)
                put("has_avatar", seat.avatarPath != null)
                put("has_portrait", seat.kind != "GM" && seat.resolvePortrait() != null)
                val moods = if (seat.kind == "GM") emptyList()
                else seat.effectiveExpressionMoods().filter { it != StoryMood.NEUTRAL.key && StoryMood.fromKey(it) != null }.sorted()
                put("moods", JsonArray(moods.map(::JsonPrimitive)))
                if (seat.kind != "GM") {
                    val override = seat.effectivePortraitOverrideManifest()
                    put("has_portrait_override", override != null)
                    put("override_moods", JsonArray(override?.expressions?.keys.orEmpty().filter { StoryMood.fromKey(it) != null }.sorted().map(::JsonPrimitive)))
                    put("archived", seat.isArchivedOnBranch())
                    put("room_only", seat.isRoomOnlyActor())
                    if (seat.isArchivedOnBranch() && profile.archivedReason.isNotBlank()) {
                        put("archived_reason", profile.archivedReason)
                    }
                }
                put("present", seat.presence == "PRESENT")
                put("description", profile.description)
                if (seat.kind != "GM") putSoulProfile(
                    StoryCharacterSoulProfile(profile.appearance, profile.speechStyle, profile.mannerisms, profile.boundaries),
                )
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
        val extra = if (room.spoilerLocked) emptyMap() else {
            val runs = StoryRunStore(db, access, System::currentTimeMillis)
            val scope = access.openScope(id, viewer, StoryReader.Player)
            val board = runs.boardFor(scope)
            val projection = projectStoryStateBoard(scope, board)
            mapOf("bookmarks" to JsonArray(runs.listChapterBookmarks(id, viewer).map { it.toTheaterJson() }),
                "relations" to storySnapshotJson.encodeToJsonElement(StoryRelationService(db).read(scope)),
                "rules" to storySnapshotJson.encodeToJsonElement(projection.rules))
        }
        return buildJsonObject {
            extra.forEach { (key, value) -> put(key, value) }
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
                    if (director) {
                        put("gm_only_document_ids", JsonArray(external.gmOnlyDocumentIds.map(::JsonPrimitive)))
                        put("gm_only_folder_ids", JsonArray(external.gmOnlyFolderIds.map(::JsonPrimitive)))
                    }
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

    private suspend fun exportTranscript(args: TheaterArgs): JsonObject {
        val id = args.required("room_id")
        val room = rooms.getRoom(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        val session = rooms.getSession(id) ?: theaterFailure("剧场房间不存在", TheaterError.NOT_FOUND)
        if (room.spoilerLocked) theaterFailure("防剧透锁定房间不能导出实录", TheaterError.ACCESS_DENIED)
        val reader = viewer(room)
        val includeCues = args.flag("include_director_cues") == true && reader == StoryReader.Director
        val includeState = args.flag("include_state_delta") ?: true
        val from = args.text("from_bookmark_id")?.trim()?.takeIf(String::isNotEmpty)
        val to = args.text("to_bookmark_id")?.trim()?.takeIf(String::isNotEmpty)
        val recentLimit = args.integer("recent_limit")?.also {
            if (it !in 1..200) args.invalid("recent_limit", "最近消息数量须为 1～200", JsonPrimitive(30))
        }
        val scope = access.openScope(id, reader, StoryReader.Player)
        val runs = StoryRunStore(db, access, System::currentTimeMillis)
        val bookmarks = if (from != null || to != null) runs.listChapterBookmarks(id, reader) else emptyList()
        fun bookmarkIndex(bookmarkId: String, key: String): Int {
            val bookmark = bookmarks.firstOrNull { it.id == bookmarkId && it.isOnActiveBranch }
                ?: args.invalid(key, "章节存档点不存在、不可见或不在当前活跃分支")
            return scope.chainOrder.getValue(bookmark.anchorMessageId)
        }
        // 按原始消息链确定闭区间，锚点即使在正文过滤时被跳过也仍然有效。
        val start = from?.let { bookmarkIndex(it, "from_bookmark_id") } ?: 0
        val end = to?.let { bookmarkIndex(it, "to_bookmark_id") } ?: scope.activeChain.lastIndex
        if (to != null && end < start) args.invalid("to_bookmark_id", "结束存档点须位于起始存档点之后或与其相同")
        val visible = access.projectMessages(scope).filterIsInstance<StoryMessageUi.Visible>()
            .filter { scope.chainOrder.getValue(it.messageId) in start..end }
        val filteredCues = if (includeCues) 0 else visible.count { it.authorKind == "DIRECTOR" }
        val filtered = if (includeCues) visible else visible.filterNot { it.authorKind == "DIRECTOR" }
        val entries = if (from == null && to == null && recentLimit != null) filtered.takeLast(recentLimit) else filtered
        val config = room.playerSnapshot().roomConfig
        val activeSceneName = db.resolveStoryScene(scope).sceneBindingId?.let { bindingId ->
            db.storySceneAssetDao().getRoomScene(bindingId)?.takeIf { it.sessionId == id }?.name
        }
        val cast = manager.getCast(id).filter { it.kind != "GM" }
        val state = if (includeState) projectStoryStateBoard(scope, runs.boardFor(scope)) else null
        return buildJsonObject {
            put("room_id", id)
            put("title", session.title)
            put("participation_mode", config.participationMode.name)
            put("narrative_style", config.narrativeStyle.name)
            put("active_scene_name", activeSceneName)
            put("filtered_director_cue_count", filteredCues)
            put("entry_count", entries.size)
            putJsonArray("cast") {
                cast.forEach { seat -> add(buildJsonObject {
                    put("id", seat.id)
                    put("name", seat.displayName)
                    put("presence", seat.presence)
                    val description = seat.snapshot().description
                    val length = minOf(200, description.codePointCount(0, description.length))
                    put("description", description.substring(0, description.offsetByCodePoints(0, length)))
                }) }
            }
            putJsonArray("entries") {
                entries.forEach { item -> add(buildJsonObject {
                    put("message_id", item.messageId)
                    put("author_kind", item.authorKind)
                    put("author_name", item.authorDisplayName)
                    put("content", item.content)
                    put("created_at", item.createdAt)
                }) }
            }
            state?.let { projected ->
                putJsonObject("state_summary") {
                    put("shared", projected.shared.transcriptSummary())
                    putJsonArray("cards") {
                        projected.cards.forEach { card -> add(buildJsonObject {
                            put("id", card.id)
                            put("owner_id", card.ownerId)
                            card.partition.transcriptSummary().forEach { (key, value) -> put(key, value) }
                        }) }
                    }
                }
            }
        }
    }

    private fun StoryProjectedPartition.transcriptSummary() = buildJsonObject {
        put("title", title)
        putJsonArray("fields") {
            fields.forEach { field -> add(buildJsonObject {
                put("id", field.id)
                put("key", field.key)
                put("label", field.label)
                put("type", field.type)
                put("value", field.value)
                put("unit", field.unit)
            }) }
        }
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
        putSoulProfile(soulProfile())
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

    private fun JsonObjectBuilder.putSoulProfile(profile: StoryCharacterSoulProfile) {
        put("appearance", profile.appearance)
        put("speech_style", profile.speechStyle)
        put("mannerisms", profile.mannerisms)
        put("boundaries", profile.boundaries)
    }

    private fun results(items: List<JsonObject>) = buildJsonObject { put("items", JsonArray(items)) }
}

internal fun StoryChapterBookmarkItem.toTheaterJson() = buildJsonObject {
    put("id", id); put("anchor_message_id", anchorMessageId); put("title", title); put("note", note)
    put("created_by", createdBy); put("message_preview", messagePreview); put("act_label", actLabel)
    put("created_at", createdAt); put("is_on_active_branch", isOnActiveBranch); put("is_current_head", isCurrentHead)
}

/** 从执行常量构建能力矩阵，不依赖文档副本或模型记忆。 */
internal fun theaterCapabilities(): JsonObject = buildJsonObject {
    fun strings(values: Iterable<String>) = JsonArray(values.map(::JsonPrimitive))
    putJsonObject("state_board") {
        put("types", strings(StateBoardEngine.SUPPORTED_TYPES)); put("ops", strings(storyStateUpdateOps))
        put("clock_statuses", strings(StateBoardEngine.CLOCK_STATUSES))
        put("visibilities", strings(StoryStateFieldVisibility.entries.map { it.name }))
        putJsonObject("partitions") {
            put("shared", strings(listOf("PUBLIC"))); put("PLAYER", strings(listOf("PLAYER_PRIVATE", "GM_ONLY")))
            put("CHARACTER", strings(listOf("PUBLIC", "ACTOR_PLAYER", "ACTOR_SECRET", "GM_ONLY")))
        }
        putJsonObject("limits") {
            put("max_fields", StateBoardEngine.MAX_FIELDS); put("max_operations", StateBoardEngine.MAX_OPERATIONS)
            put("max_title", StateBoardEngine.MAX_TITLE); put("max_label", StateBoardEngine.MAX_LABEL)
            put("max_text", StateBoardEngine.MAX_TEXT); put("max_list_items", StateBoardEngine.MAX_ITEMS)
            put("max_item_text", StateBoardEngine.MAX_ITEM_TEXT); put("max_unit", StateBoardEngine.MAX_UNIT)
            put("max_inventory_items", StateBoardEngine.MAX_INVENTORY_ITEMS); put("max_inventory_name", StateBoardEngine.MAX_INVENTORY_NAME)
            put("max_inventory_note", StateBoardEngine.MAX_INVENTORY_NOTE); put("max_clock_deadline", StateBoardEngine.MAX_CLOCK_DEADLINE)
            put("max_clock_on_trigger", StateBoardEngine.MAX_CLOCK_ON_TRIGGER)
        }
        put("clock_reminders", "clock 达到 max 后标记 TRIGGERED，按可见域提供到期提醒与 on_trigger；CANCELLED 不继续推进")
    }
    putJsonObject("rules") {
        put("templates", strings(StoryStateRuleKind.entries.map { it.name }))
        put("max_rules", StoryStateRuleEngine.MAX_RULES); put("max_linear_sum_terms", StoryStateRuleEngine.MAX_LINEAR_SUM_TERMS)
        put("max_threshold_bands", StoryStateRuleEngine.MAX_THRESHOLD_BANDS)
        put("constraints", "目标受众 ⊆ 所有源受众；无环、无链式级联；manualKeys 手动保护；本回合 GM 显式修改字段跳过；只在常规公开结算执行；非任意脚本")
    }
    putJsonObject("portraits") {
        put("moods", strings(StoryMood.entries.map { it.key }))
        put("resolution", "房间多情绪覆盖包内 mood -> neutral -> default -> first，整套覆盖隔离角色库；单 default 槽不开放 set_expression")
        put("expression_tools", "effectiveExpressionMoods 决定 set_expression 的合法非 neutral 情绪，存在有效差分时补 neutral")
    }
    putJsonObject("dice") {
        put("storage", "story_dice_rolls"); put("max_reason_code_points", 60)
        put("gm_context", "幕后最近 12 条 / 1500 字，包含明暗骰")
        put("public_context", "公开角色和旁白最近 5 条目击明骰；扩写不注入")
    }
    putJsonObject("branching_and_bookmarks") {
        put("bookmark_kind", "CHAPTER_BOOKMARK")
        put("behavior", "分支自动回滚状态板、在场、关系与角色退场归档状态；命名章节存档点无损软回滚，保留原分支并静默还原剧本快照，查询仅元数据")
    }
    putJsonObject("relations_and_graph") {
        put("snapshot_kind", "RELATION_SNAPSHOT"); put("min_attitude", -100); put("max_attitude", 100)
        put("max_relations", 512); put("tool", "relation_update")
        put("visibility", "有向边归属起点，反向边独立，按可见域隔离；关系快照与剧情知识图谱并行")
    }
    putJsonObject("draft_and_rehearsal") {
        put("clone_as_draft", "克隆开场草稿，重新映射席位，可选复制覆盖包；防剧透锁定非导演拒绝")
        put("reset_to_draft", "逐次一次性审批，清理试演，恢复开场；防剧透锁只能由用户在剧场内解除")
    }
    putJsonObject("tools") {
        for ((tool, actions) in theaterActionArguments) putJsonObject(tool) {
            put("risk", when (tool) { "theater_query" -> "SAFE_READ"; "theater_admin" -> "AGENT_CONFIG"; else -> "SESSION_STATE" })
            put("actions", strings(actions.keys))
            put("arguments_by_action", JsonObject(actions.mapValues { strings(it.value.sorted()) }))
        }
        put("theater_admin_once", strings(ToolExecutionTargets.theaterAdminActions))
        put("native_stages", JsonObject(storyNativeStageTools.mapValues { (stage, names) ->
            strings(if (stage == "settlement") names + studioSettlementActions + "propose_cast_change" else names)
        }))
        putJsonObject("conditional_native_tools") {
            put("propose_stage_media", "常规主持结算且开启 HOST_SUGGEST")
            put("set_active_scene", "常规主持结算且房间存在已绑定场景")
            put("propose_cast_change", "常规主持结算且开启主持人角色变动提案（默认开启）")
        }
    }
    put("unsupported_non_goals", strings(listOf("任意脚本引擎", "绕过防剧透锁", "戏外主持人人设、立绘、头像", "角色卡使用 PLAYER_PRIVATE", "旁白席位或私聊旁白")))
}
