package com.promenar.infinity.desktop.service

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.dice.StoryDiceEngine
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.orchestration.*
import com.promenar.infinity.data.story.relation.*
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.File
import java.util.UUID

data class DesktopTheaterRoomCreateDraft(val title: String, val characterIds: List<String> = emptyList(),
    val personaId: String? = null, val lorebookIds: List<String> = emptyList(), val opening: String = "",
    val directorMode: Boolean = false, val chatModelId: String? = null, val hostModelId: String? = null)
data class DesktopTheaterRoomSummary(val id: String, val title: String, val isGenerating: Boolean, val isDraft: Boolean,
    val presentCount: Int, val turnCount: Int, val updatedAt: Long)
data class DesktopTheaterCharacterCard(val id: String = "", val name: String, val description: String = "",
    val personality: String = "", val scenario: String = "", val firstMessage: String = "", val systemPrompt: String = "",
    val secretNotes: String = "", val modelId: String? = null, val avatarPath: String? = null)
data class DesktopTheaterPersona(val id: String = "", val name: String, val description: String = "", val secretNotes: String = "", val avatarPath: String? = null)
data class DesktopTheaterLoreEntry(val id: String, val content: String, val keys: List<String> = emptyList())
data class DesktopTheaterLorebook(val id: String = "", val name: String, val entries: List<DesktopTheaterLoreEntry> = emptyList())
data class DesktopTheaterParticipant(val id: String, val name: String, val kind: String, val present: Boolean, val portraitPath: String?,
    val portraitOverrides: Map<String, String> = emptyMap())
data class DesktopTheaterMessage(val id: String, val authorName: String, val participantId: String?, val content: String,
    val emotion: String?, val portraitPath: String?, val branchCount: Int, val branchIds: List<String>, val createdAt: Long)
data class DesktopTheaterStateField(val id: String = "", val key: String, val label: String, val type: String,
    val value: JsonElement, val visibility: String = "PUBLIC", val unit: String? = null)
data class DesktopTheaterStateCard(val id: String, val ownerId: String?, val title: String,
    val fields: List<DesktopTheaterStateField>, val hiddenFieldCount: Int)
data class DesktopTheaterDiceLog(val id: String, val anchorMessageId: String, val expression: String, val reason: String?, val total: Long?, val secret: Boolean, val success: Boolean?)
data class DesktopTheaterBookmark(val id: String, val anchorMessageId: String, val title: String, val note: String?)
data class DesktopTheaterRelation(val fromId: String, val toId: String, val label: String, val attitude: Int, val visibility: String)
data class DesktopTheaterRoomDetail(val id: String, val title: String, val directorMode: Boolean, val timeline: List<DesktopTheaterMessage>,
    val participants: List<DesktopTheaterParticipant>, val quickChoices: List<String>, val stateCards: List<DesktopTheaterStateCard>,
    val rules: List<JsonElement>, val diceLog: List<DesktopTheaterDiceLog>, val hiddenDiceCount: Int,
    val bookmarks: List<DesktopTheaterBookmark>, val relations: List<DesktopTheaterRelation>, val graphSummary: String,
    val hostModelId: String?, val chatModelId: String?, val expandPerspective: String, val expandTargetChars: Int,
    val runningStage: String?, val streamingText: String, val errorMessage: String?,
    val graphNodes: List<String> = emptyList(), val graphEdges: List<String> = emptyList())

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopTheaterService internal constructor(
    private val db: InfinityDatabase, private val catalog: StoryCatalogRepository,
    private val manager: StoryRoomManager, private val access: StoryAccessPolicy,
    private val runs: StoryRunStore, gateway: StoryLlmGateway, private val settings: DesktopSettingsStore,
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val orchestrator = StoryRoomOrchestrator(db, gateway, access = access, applicationScope = scope,
        defaultHostModelId = { settings.state.value.theaterDefaultHostModelId }, roomManager = manager)
    private val snapshots = StoryRoomSnapshotService(db, access = access, liveState = orchestrator.liveState, gateway = gateway, catalog = catalog)
    private val selected = MutableStateFlow<String?>(null)
    private val selectionRevision = MutableStateFlow(0L)
    private val relations = StoryRelationService(db)
    private val dice = StoryDiceEngine()

    val rooms: StateFlow<List<DesktopTheaterRoomSummary>> = snapshots.observeRoomsOverview().map { rows -> rows.map { row ->
        val turns = db.storyRoomDao().getMessages(row.sessionId)
        DesktopTheaterRoomSummary(row.sessionId, row.title, row.isGenerating,
            turns.count { it.storyAuthorKind == "PLAYER" } == 0, row.presentCount,
            turns.count { it.storyAuthorKind == "PLAYER" }, row.updatedAt)
    } }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val characters: StateFlow<List<DesktopTheaterCharacterCard>> = catalog.observeCharacters().map { rows -> rows.map {
        DesktopTheaterCharacterCard(it.id, it.name, it.description, it.personality, it.scenario, it.firstMessage, it.systemPrompt, it.secretNotes, it.modelId, it.avatarPath)
    } }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val personas: StateFlow<List<DesktopTheaterPersona>> = catalog.observePersonas().map { rows -> rows.map {
        DesktopTheaterPersona(it.id, it.name, it.description, it.secretNotes, it.avatarPath)
    } }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val lorebooks: StateFlow<List<DesktopTheaterLorebook>> = db.invalidationTracker.createFlow("lorebooks", "lorebook_entries").map {
        catalog.observeLorebooks().first().map { row ->
            DesktopTheaterLorebook(row.id, row.name, catalog.getLorebook(row.id)?.book?.entries.orEmpty().map { DesktopTheaterLoreEntry(it.id, it.content, it.primaryKeys) })
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val activeRoomDetail: StateFlow<DesktopTheaterRoomDetail?> = combine(selected, selectionRevision) { id, _ -> id }.flatMapLatest { id ->
        if (id == null) flowOf(null) else db.storyRoomDao().observeRoom(id).flatMapLatest { room ->
            if (room == null) flowOf(null) else snapshots.observeRoomSnapshot(id, if (room.perspectiveMode == "DIRECTOR") StoryReader.Director else StoryReader.Player)
                .combine(orchestrator.liveState) { snapshot, live -> snapshot?.let { project(it, live) } }
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun createRoom(draft: DesktopTheaterRoomCreateDraft): String = withContext(Dispatchers.IO) {
        val defaults = settings.state.value
        manager.createRoom(StoryRoomDraft(draft.title, listOf(StoryParticipantDraft.host(draft.hostModelId ?: defaults.theaterDefaultHostModelId)) +
            draft.characterIds.map { catalog.buildCharacterParticipantSnapshot(it) }, playerPersonaId = draft.personaId,
            lorebookIds = draft.lorebookIds, opening = draft.opening,
            perspective = if (draft.directorMode) StoryPerspective.DIRECTOR else StoryPerspective.PLAYER,
            modelId = draft.chatModelId ?: defaults.theaterDefaultChatModelId,
            roomConfig = StoryRoomConfig(hostModelId = draft.hostModelId ?: defaults.theaterDefaultHostModelId,
                playerIntentPov = StoryIntentPov.valueOf(defaults.theaterExpandPerspective), playerIntentWordTarget = defaults.theaterExpandTargetChars))).sessionId
    }
    suspend fun deleteRoom(roomId: String) = withContext(Dispatchers.IO) { manager.deleteRoom(roomId); if (selected.value == roomId) selected.value = null; Unit }
    suspend fun cloneRoomAsDraft(roomId: String, includePortraitOverrides: Boolean = true): String = withContext(Dispatchers.IO) {
        orchestrator.cloneRoomAsDraft(roomId, includePortraitOverrides = includePortraitOverrides, viewerIsDirector = reader(roomId) == StoryReader.Director).sessionId
    }
    suspend fun resetRoomToDraft(roomId: String) { withContext(Dispatchers.IO) { orchestrator.resetRoomToDraft(roomId) } }
    suspend fun upsertCharacter(card: DesktopTheaterCharacterCard): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = card.id.ifBlank { UUID.randomUUID().toString() }
        val old = catalog.getCharacter(id)
        catalog.saveCharacter((old ?: CharacterCardEntity(id, card.name, createdAt = now, updatedAt = now)).copy(name = card.name,
            description = card.description, personality = card.personality, scenario = card.scenario, firstMessage = card.firstMessage,
            systemPrompt = card.systemPrompt, secretNotes = card.secretNotes, modelId = card.modelId, avatarPath = card.avatarPath, updatedAt = now)).id
    }
    suspend fun deleteCharacter(id: String) { withContext(Dispatchers.IO) { catalog.deleteCharacter(id) } }
    suspend fun upsertPersona(persona: DesktopTheaterPersona): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = persona.id.ifBlank { UUID.randomUUID().toString() }
        catalog.savePersona(PlayerPersonaEntity(id, persona.name, persona.avatarPath, persona.description, persona.secretNotes,
            defaultSlot = catalog.getPersona(id)?.defaultSlot, createdAt = catalog.getPersona(id)?.createdAt ?: now, updatedAt = now)).id
    }
    suspend fun deletePersona(id: String) { withContext(Dispatchers.IO) { catalog.deletePersona(id) } }
    suspend fun upsertLorebook(book: DesktopTheaterLorebook): String = withContext(Dispatchers.IO) {
        catalog.saveLorebook(Lorebook(book.entries.map { LorebookEntry(it.id, primaryKeys = it.keys, content = it.content) }, name = book.name), book.id.takeIf { it.isNotBlank() }).id
    }
    suspend fun deleteLorebook(id: String) { withContext(Dispatchers.IO) { catalog.deleteLorebook(id) } }
    suspend fun setRoomPortraitOverride(roomId: String, participantId: String, emotion: String, sourceImageFile: String) = withContext(Dispatchers.IO) {
        val mood = requireNotNull(StoryMood.fromKey(emotion)) { "未知表情" }
        val asset = catalog.importPortraitAssetFromFile(File(sourceImageFile))
        try { orchestrator.setRoomPortraitOverride(roomId, participantId, mood, asset) }
        finally { catalog.discardUnreferencedPortrait(asset) }
    }
    suspend fun clearRoomPortraitOverride(roomId: String, participantId: String, emotion: String) = withContext(Dispatchers.IO) {
        orchestrator.clearRoomPortraitOverride(roomId, participantId, requireNotNull(StoryMood.fromKey(emotion)) { "未知表情" })
    }
    suspend fun selectRoom(roomId: String?) {
        if (roomId != null) withContext(Dispatchers.IO) { requireNotNull(db.storyRoomDao().getRoom(roomId)) { "房间不存在" } }
        selected.value = roomId
    }
    suspend fun setDirectorMode(enabled: Boolean) = withContext(Dispatchers.IO) {
        manager.setPerspective(checkNotNull(selected.value) { "请先选择房间" }, if (enabled) StoryPerspective.DIRECTOR else StoryPerspective.PLAYER)
        selectionRevision.value++
    }
    suspend fun sendPlayerAction(roomId: String, text: String, channel: String = "PUBLIC", privateTargetParticipantId: String? = null, expandIntent: Boolean = false) {
        require(channel in setOf("PUBLIC", "PRIVATE")) { "未知发言频道" }
        val audience = if (channel == "PRIVATE") listOf(requireNotNull(privateTargetParticipantId) { "私聊须指定角色" }) else null
        withContext(Dispatchers.IO) { orchestrator.sendPlayerMessage(roomId, text, audience = audience,
            explicitTargetParticipantId = privateTargetParticipantId, expandIntent = expandIntent) }
    }
    suspend fun triggerSpeaker(roomId: String, participantIdOrNullForNarrator: String?) {
        withContext(Dispatchers.IO) {
            if (participantIdOrNullForNarrator == null) orchestrator.triggerNarratorAdvance(roomId)
            else orchestrator.triggerActorTurn(roomId, participantIdOrNullForNarrator)
        }
    }
    suspend fun switchBranch(roomId: String, messageId: String) { withContext(Dispatchers.IO) { orchestrator.switchToBranch(roomId, messageId) } }
    suspend fun upsertStateField(roomId: String, targetId: String, field: DesktopTheaterStateField) = withContext(Dispatchers.IO) {
        val viewer = requireDirector(roomId)
        val target = target(targetId)
        val current = snapshot(roomId, viewer)
        val existing = fields(current, targetId).firstOrNull { it.id == field.id || it.key == field.key }
        if (existing == null) runs.addManualStateField(roomId, target, StateField(field.key, field.label, field.type, field.value, field.unit),
            StoryStateFieldVisibility.valueOf(field.visibility), viewer)
        else runs.updateManualStateField(roomId, target, existing.id, field.label, field.value, field.unit,
            visibility = StoryStateFieldVisibility.valueOf(field.visibility), viewer = viewer)
        Unit
    }
    suspend fun deleteStateField(roomId: String, targetId: String, fieldId: String) = withContext(Dispatchers.IO) {
        runs.deleteManualStateField(roomId, target(targetId), fieldId, requireDirector(roomId)); Unit
    }
    suspend fun stepInventoryItem(roomId: String, targetId: String, fieldKey: String, itemIndex: Int, delta: Int) = withContext(Dispatchers.IO) {
        val viewer = requireDirector(roomId)
        val field = fields(snapshot(roomId, viewer), targetId).single { it.key == fieldKey }
        require(field.type == "inventory") { "目标字段不是物品栏" }
        val items = field.value.jsonArray.toMutableList()
        require(itemIndex in items.indices) { "物品索引无效" }
        val item = items[itemIndex].jsonObject
        val qty = Math.addExact(item.getValue("qty").jsonPrimitive.int, delta)
        require(qty >= 0) { "物品数量不能为负数" }
        items[itemIndex] = JsonObject(item + ("qty" to JsonPrimitive(qty)))
        runs.updateManualStateField(roomId, target(targetId), field.id, field.label, JsonArray(items), field.unit, viewer = viewer)
        Unit
    }
    suspend fun rollDice(roomId: String, expression: String, reason: String = "", dc: Int? = null, skillValue: Int? = null, secret: Boolean = false): String = withContext(Dispatchers.IO) {
        if (secret) requireDirector(roomId)
        val presentGm = db.storyRoomDao().getParticipants(roomId).firstOrNull { it.kind == "GM" && it.presence == "PRESENT" }
        val rolled = dice.roll(expression, dc = dc?.toLong(), skillValue = skillValue?.toLong(), secret = secret, hasPresentGm = presentGm != null)
        db.runInDatabaseTransaction {
            check(!runs.isRoomBusy(roomId)) { "房间正在生成" }
            val room = requireNotNull(db.storyRoomDao().getRoom(roomId))
            val id = UUID.randomUUID().toString()
            db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity(
                id = id,
                sessionId = roomId,
                anchorMessageId = checkNotNull(room.activeHeadMessageId),
                callKey = id,
                actorKind = if (secret) "GM" else "PLAYER",
                participantId = if (secret) requireNotNull(presentGm).id else null,
                inputJson = buildJsonObject { put("expression", expression); put("reason", reason) }.toString(),
                resultJson = buildJsonObject {
                    put("expression", rolled.expression); put("total", rolled.selected.total); put("mode", rolled.mode.name.lowercase())
                    put("selected_index", rolled.selectedIndex); rolled.dc?.let { put("dc", it) }; rolled.skillValue?.let { put("skill_value", it) }
                    rolled.success?.let { put("success", it) }; rolled.critical?.let { put("critical", it.name) }
                }.toString(),
                visibleToJson = if (secret) "[\"GM\"]" else null,
                createdAt = System.currentTimeMillis(),
            ))
            id
        }
    }
    suspend fun createBookmark(roomId: String, anchorMessageId: String, title: String, note: String? = null): String = withContext(Dispatchers.IO) {
        orchestrator.createChapterBookmark(roomId, anchorMessageId, title, note).id
    }
    suspend fun restoreBookmark(roomId: String, bookmarkId: String) { withContext(Dispatchers.IO) { orchestrator.restoreChapterBookmark(roomId, bookmarkId) } }
    suspend fun deleteBookmark(roomId: String, bookmarkId: String) { withContext(Dispatchers.IO) { orchestrator.deleteChapterBookmark(roomId, bookmarkId) } }
    suspend fun updateRelation(roomId: String, fromId: String, toId: String, label: String, attitude: Int, visibility: String = "PUBLIC") = withContext(Dispatchers.IO) {
        orchestrator.updateRelations(roomId, StoryRelationUpdate(upsert = listOf(StoryRelationEdge(fromId, toId, label, attitude,
            visibility = StoryStateFieldVisibility.valueOf(visibility)))), requireDirector(roomId))
    }
    suspend fun updateRoomConfig(roomId: String, hostModelId: String?, chatModelId: String?, expandPerspective: String, expandTargetChars: Int) = withContext(Dispatchers.IO) {
        check(!runs.isRoomBusy(roomId)) { "房间正在生成" }
        manager.updateRoomModel(roomId, chatModelId)
        manager.updateRoomConfig(roomId, hostModelId = hostModelId, clearHostModel = hostModelId == null,
            isDirectorView = reader(roomId) == StoryReader.Director, playerIntentPov = StoryIntentPov.valueOf(expandPerspective), playerIntentWordTarget = expandTargetChars)
        Unit
    }

    private suspend fun reader(roomId: String): StoryReader = if (requireNotNull(db.storyRoomDao().getRoom(roomId)).perspectiveMode == "DIRECTOR") StoryReader.Director else StoryReader.Player
    private suspend fun requireDirector(roomId: String): StoryReader { require(reader(roomId) == StoryReader.Director) { "此操作需要导演模式" }; return StoryReader.Director }
    private suspend fun snapshot(id: String, viewer: StoryReader) = requireNotNull(snapshots.observeRoomSnapshot(id, viewer).first())
    private fun target(id: String): StoryStateTarget = if (id == "shared") StoryStateTarget.Shared else StoryStateTarget.Card(id)
    private fun fields(snapshot: StoryRoomSnapshot, id: String) =
        if (id == "shared") snapshot.stateBoard.shared.fields else snapshot.stateBoard.cards.firstOrNull { it.id == id }?.partition?.fields.orEmpty()
    private fun visibilityName(ownerId: String?, acl: StoryFieldAcl): String = when {
        acl.visibility == StoryVisibility.PUBLIC -> StoryStateFieldVisibility.PUBLIC.name
        acl.visibleTo == listOf("GM") -> StoryStateFieldVisibility.GM_ONLY.name
        ownerId == STORY_PLAYER_OWNER_ID -> StoryStateFieldVisibility.PLAYER_PRIVATE.name
        acl.visibleTo?.contains("PLAYER") == true -> StoryStateFieldVisibility.ACTOR_PLAYER.name
        else -> StoryStateFieldVisibility.ACTOR_SECRET.name
    }
    private suspend fun project(snapshot: StoryRoomSnapshot, live: StoryOrchestratorLiveState): DesktopTheaterRoomDetail {
        val viewer = if (snapshot.room.perspectiveMode == "DIRECTOR") StoryReader.Director else StoryReader.Player
        val edges = relations.read(access.openScope(snapshot.room.sessionId, viewer, StoryReader.Player))
        fun card(id: String, owner: String?, partition: StoryProjectedPartition) = DesktopTheaterStateCard(id, owner, partition.title,
            partition.fields.map { DesktopTheaterStateField(it.id, it.key, it.label, it.type, it.value, visibility = visibilityName(owner, it.acl), unit = it.unit) },
            partition.hiddenFieldCount)
        val active = live.activeSessionId == snapshot.room.sessionId
        return DesktopTheaterRoomDetail(snapshot.room.sessionId, snapshot.session.title, viewer == StoryReader.Director,
            snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().map { message ->
                val actor = snapshot.participants.firstOrNull { it.id == message.participantId }
                DesktopTheaterMessage(message.messageId, message.authorName, message.participantId, message.content, message.expressionMood,
                    actor?.resolvePortrait(message.expressionMood)?.path, message.branchCount, message.orderedBranchMessageIds, message.createdAt)
            }, snapshot.participants.map { participant ->
                val overrideManifest = participant.effectivePortraitOverrideManifest()
                val overrides = buildMap {
                    overrideManifest?.default?.path?.takeIf { it.isNotBlank() }?.let { put("default", it) }
                    overrideManifest?.expressions?.forEach { (mood, asset) -> if (asset.path.isNotBlank()) put(mood, asset.path) }
                }
                DesktopTheaterParticipant(participant.id, participant.displayName, participant.kind, participant.presence == "PRESENT",
                    participant.resolvePortrait(snapshot.actorMoods[participant.id])?.path, overrides)
            },
            snapshot.quickChoices, listOf(card("shared", null, snapshot.stateBoard.shared)) + snapshot.stateBoard.cards.map { card(it.id, it.ownerId, it.partition) },
            snapshot.stateBoard.rules.map { desktopJson.encodeToJsonElement(it) }, snapshot.diceLog.map { DesktopTheaterDiceLog(it.id, it.anchorMessageId, it.expression, it.reason, it.total, it.isSecret, it.success) },
            snapshot.hiddenDiceCount, snapshot.bookmarks.map { DesktopTheaterBookmark(it.id, it.anchorMessageId, it.title, it.note) },
            edges.map { DesktopTheaterRelation(it.fromId, it.toId, it.label, it.attitude, it.visibility.name) }, "实体 ${snapshot.graph.nodes.size} 个，关系 ${snapshot.graph.edges.size} 条",
            snapshot.roomConfig.hostModelId, snapshot.session.modelId, snapshot.roomConfig.playerIntentPov.name, snapshot.roomConfig.playerIntentWordTarget,
            if (active) live.stage?.name ?: live.phase.name else null,
            if (active && (viewer == StoryReader.Director || live.streamingVisibleToJson == null)) live.streamingText else "",
            if (active) live.lastError else null,
            graphNodes = snapshot.graph.nodes.map { "${it.name} (${it.type})" },
            graphEdges = snapshot.graph.edges.map { "${it.source} —[${it.relation}]→ ${it.target}" })
    }
    internal suspend fun shutdown() { scope.coroutineContext[Job]?.cancelAndJoin() }
    override fun close() { scope.cancel() }
}
