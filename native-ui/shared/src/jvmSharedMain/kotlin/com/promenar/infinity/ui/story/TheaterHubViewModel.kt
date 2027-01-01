package com.promenar.infinity.ui.story

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.data.story.catalog.StoryDefaultModels
import com.promenar.infinity.data.story.catalog.StoryOpaquePortraitScenePolicy
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.data.story.interop.CardSpecVersion
import com.promenar.infinity.data.story.interop.ImportedCharacterCard
import com.promenar.infinity.data.story.interop.SillyTavernCardCodec
import com.promenar.infinity.data.story.interop.SillyTavernPngCodec
import com.promenar.infinity.data.story.lore.LorebookFormat
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomOverviewItem
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.LorebookEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StorySceneAssetEntity
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

internal enum class TheaterHubSubTab { ROOMS, CHARACTERS, SCENES, SETTINGS }

internal data class PendingCharacterImport(
    val sourceBytes: ByteArray?,
    val sourceJson: String?,
    val isPng: Boolean,
    val decoded: ImportedCharacterCard,
    val importEmbeddedLorebook: Boolean = true,
)

internal data class TheaterLorebookFilterOption(
    val key: String,
    val title: String,
)

internal data class TheaterHubUiState(
    val subTab: TheaterHubSubTab = TheaterHubSubTab.ROOMS,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val selectedLorebookKey: String? = null,
    val roomLorebookFilters: List<TheaterLorebookFilterOption> = emptyList(),
    val rooms: List<StoryRoomOverviewItem> = emptyList(),
    val totalRoomCount: Int = 0,
    val characters: List<CharacterCardEntity> = emptyList(),
    val allCharacterTags: List<String> = emptyList(),
    val scenes: List<StorySceneAssetEntity> = emptyList(),
    val totalSceneCount: Int = 0,
    val selectedSceneLorebookId: String? = null,
    val sceneRoomCounts: Map<String, Int> = emptyMap(),
    val personas: List<PlayerPersonaEntity> = emptyList(),
    val lorebooks: List<LorebookEntity> = emptyList(),
    val lorebookRoomCounts: Map<String, Int> = emptyMap(),
    val defaultModels: StoryDefaultModels = StoryDefaultModels(),
    val dailyAgents: List<AgentEntity> = emptyList(),
    val pendingImport: PendingCharacterImport? = null,
    val busy: Boolean = false,
    val isLoading: Boolean = true,
)

internal class TheaterHubViewModel(
    private val catalog: StoryCatalogRepository,
    private val roomManager: StoryRoomManager,
    private val snapshotService: StoryRoomSnapshotService,
    private val defaultModelStore: StoryDefaultModelStore,
    private val loadAgents: suspend () -> List<AgentEntity>,
    private val orchestrator: StoryRoomOrchestrator? = null,
) : ViewModel() {

    private val subTab = MutableStateFlow(TheaterHubSubTab.ROOMS)
    private val searchQuery = MutableStateFlow("")
    private val selectedTag = MutableStateFlow<String?>(null)
    private val selectedLorebookKey = MutableStateFlow<String?>(null)
    private val selectedSceneLorebookId = MutableStateFlow<String?>(null)
    private val sceneRoomCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val dailyAgents = MutableStateFlow<List<AgentEntity>>(emptyList())
    private val pendingImport = MutableStateFlow<PendingCharacterImport?>(null)
    private val busy = MutableStateFlow(false)
    private val deletingRooms = mutableSetOf<String>()

    private val roomsOverview = snapshotService.observeRoomsOverview()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)
    private val scenesFlow = catalog.observeScenes()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val baseData = combine(
        roomsOverview,
        catalog.observeCharacters().onStart { emit(emptyList()) },
        scenesFlow.onStart { emit(emptyList()) },
        catalog.observePersonas().onStart { emit(emptyList()) },
        catalog.observeLorebooks().onStart { emit(emptyList()) },
    ) { rooms, characters, scenes, personas, lorebooks ->
        HubRawData(rooms, characters, scenes, personas, lorebooks, emptyList())
    }.combine(dailyAgents) { raw, agents ->
        raw.copy(agents = agents)
    }

    private val uiFilters = combine(
        subTab,
        searchQuery,
        selectedTag,
        selectedLorebookKey,
        selectedSceneLorebookId,
    ) { tab, query, tag, loreKey, sceneLoreId ->
        HubUiFilterState(tab, query, tag, loreKey, sceneLoreId, null)
    }.combine(pendingImport) { filter, pending ->
        filter.copy(pending = pending)
    }

    val uiState: StateFlow<TheaterHubUiState> = combine(
        baseData,
        uiFilters,
        defaultModelStore.state,
        busy,
        sceneRoomCounts,
    ) { raw, filters, defaultModels, isBusy, boundSceneCounts ->
        val q = filters.query.trim()
        val lorebookFilters = buildList {
            val seen = linkedSetOf<String>()
            raw.rooms.forEach { room ->
                room.lorebooks.forEach { info ->
                    val key = info.sourceLorebookId ?: "title:${info.title}"
                    if (seen.add(key)) add(TheaterLorebookFilterOption(key, info.title))
                }
            }
        }
        val activeLoreKey = filters.loreKey?.takeIf { key -> lorebookFilters.any { it.key == key } }
        val filteredRooms = raw.rooms.filter { room ->
            val loreOk = activeLoreKey == null || room.lorebooks.any { info ->
                (info.sourceLorebookId ?: "title:${info.title}") == activeLoreKey
            }
            val queryOk = q.isEmpty() ||
                room.title.contains(q, ignoreCase = true) ||
                room.messagePreview.orEmpty().contains(q, ignoreCase = true) ||
                room.participants.any { it.name.contains(q, ignoreCase = true) } ||
                room.lorebooks.any { it.title.contains(q, ignoreCase = true) }
            loreOk && queryOk
        }
        val lorebookRoomCounts = buildMap<String, Int> {
            raw.rooms.forEach { room ->
                room.lorebooks.mapNotNull { it.sourceLorebookId }.distinct().forEach { id ->
                    put(id, (get(id) ?: 0) + 1)
                }
            }
        }
        val parsedTagsById = raw.characters.associate { it.id to parseCardTags(it.tagsJson) }
        val allTags = parsedTagsById.values
            .asSequence()
            .flatten()
            .distinct()
            .sorted()
            .take(12)
            .toList()
        val filteredCharacters = raw.characters.filter { card ->
            val tags = parsedTagsById[card.id].orEmpty()
            val tagOk = filters.tag == null || tags.any { it.equals(filters.tag, ignoreCase = true) }
            val queryOk = q.isEmpty() ||
                card.name.contains(q, ignoreCase = true) ||
                card.descriptionShort.contains(q, ignoreCase = true) ||
                card.description.contains(q, ignoreCase = true) ||
                tags.any { it.contains(q, ignoreCase = true) }
            tagOk && queryOk
        }
        val filteredScenes = raw.scenes.filter { scene ->
            val loreOk = filters.sceneLorebookId == null || scene.linkedLorebookId == filters.sceneLorebookId
            val queryOk = q.isEmpty() ||
                scene.name.contains(q, ignoreCase = true) ||
                scene.atmosphere.contains(q, ignoreCase = true) ||
                scene.description.contains(q, ignoreCase = true)
            loreOk && queryOk
        }
        val filteredPersonas = if (q.isEmpty()) raw.personas else raw.personas.filter {
            it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
        val filteredLorebooks = if (q.isEmpty()) raw.lorebooks else raw.lorebooks.filter {
            it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
        TheaterHubUiState(
            subTab = filters.tab,
            searchQuery = filters.query,
            selectedTag = filters.tag,
            selectedLorebookKey = activeLoreKey,
            roomLorebookFilters = lorebookFilters,
            rooms = filteredRooms,
            totalRoomCount = raw.rooms.size,
            characters = filteredCharacters,
            allCharacterTags = allTags,
            scenes = filteredScenes,
            totalSceneCount = raw.scenes.size,
            selectedSceneLorebookId = filters.sceneLorebookId,
            sceneRoomCounts = boundSceneCounts,
            personas = filteredPersonas,
            lorebooks = filteredLorebooks,
            lorebookRoomCounts = lorebookRoomCounts,
            defaultModels = defaultModels,
            dailyAgents = raw.agents,
            pendingImport = filters.pending,
            busy = isBusy,
            isLoading = false,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TheaterHubUiState())

    init {
        refreshDailyAgents()
        viewModelScope.launch {
            combine(
                scenesFlow,
                roomsOverview,
            ) { scenes, _ -> scenes.map { it.id } }.collectLatest { sceneIds ->
                sceneRoomCounts.value = if (sceneIds.isEmpty()) {
                    emptyMap()
                } else {
                    withContext(Dispatchers.IO) {
                        runCatching { catalog.countBoundRoomsBySceneIds(sceneIds) }.getOrDefault(emptyMap())
                    }
                }
            }
        }
    }

    fun selectSubTab(tab: TheaterHubSubTab) {
        subTab.value = tab
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectTag(tag: String?) {
        selectedTag.value = if (selectedTag.value == tag) null else tag
    }

    fun selectLorebookFilter(key: String?) {
        selectedLorebookKey.value = if (key == null || selectedLorebookKey.value == key) null else key
    }

    fun selectSceneLorebookFilter(lorebookId: String?) {
        selectedSceneLorebookId.value = if (lorebookId == null || selectedSceneLorebookId.value == lorebookId) null else lorebookId
    }

    fun setDefaultChatModel(modelId: String?) {
        defaultModelStore.setChatModelId(modelId)
    }

    fun setDefaultHostModel(modelId: String?) {
        defaultModelStore.setHostModelId(modelId)
    }

    fun setDefaultSpeechModel(modelId: String?) {
        defaultModelStore.setSpeechModelId(modelId)
    }

    fun setDefaultPortraitDisplayMode(mode: StoryPortraitDisplayMode) {
        defaultModelStore.setPortraitDisplayMode(mode)
    }

    fun setDefaultSceneBackdropMode(mode: StorySceneBackdropMode) {
        defaultModelStore.setSceneBackdropMode(mode)
    }

    fun setDefaultSceneScrimLevel(level: StorySceneScrimLevel) {
        defaultModelStore.setSceneScrimLevel(level)
    }

    fun setDefaultOpaquePortraitScenePolicy(policy: StoryOpaquePortraitScenePolicy) {
        defaultModelStore.setOpaquePortraitScenePolicy(policy)
    }

    fun refreshDailyAgents() {
        viewModelScope.launch {
            dailyAgents.value = withContext(Dispatchers.IO) { runCatching { loadAgents() }.getOrDefault(emptyList()) }
        }
    }

    fun previewImportBytes(bytes: ByteArray, isPng: Boolean, onError: (String) -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                val decoded = withContext(Dispatchers.IO) {
                    if (isPng) SillyTavernPngCodec.readCardFromPng(bytes)
                    else SillyTavernCardCodec.decode(bytes.toString(Charsets.UTF_8))
                }
                pendingImport.value = PendingCharacterImport(
                    sourceBytes = if (isPng) bytes else null,
                    sourceJson = if (isPng) null else bytes.toString(Charsets.UTF_8),
                    isPng = isPng,
                    decoded = decoded,
                    importEmbeddedLorebook = decoded.card.characterBook != null,
                )
            } catch (e: Exception) {
                onError(e.message ?: e.javaClass.simpleName)
            } finally {
                busy.value = false
            }
        }
    }

    fun setImportEmbeddedLorebook(enabled: Boolean) {
        pendingImport.value = pendingImport.value?.copy(importEmbeddedLorebook = enabled)
    }

    fun dismissImportPreview() {
        pendingImport.value = null
    }

    fun confirmPendingImport(onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val pending = pendingImport.value ?: return
        viewModelScope.launch {
            busy.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    if (pending.isPng && pending.sourceBytes != null) {
                        catalog.importCharacterPng(pending.sourceBytes, pending.importEmbeddedLorebook)
                    } else {
                        catalog.importCharacterJson(pending.sourceJson.orEmpty(), pending.importEmbeddedLorebook)
                    }
                }
                pendingImport.value = null
                onSuccess(result.character.name)
            } catch (e: Exception) {
                onError(e.message ?: e.javaClass.simpleName)
            } finally {
                busy.value = false
            }
        }
    }

    fun importCharacterFromAgent(agent: AgentEntity, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                val created = withContext(Dispatchers.IO) { catalog.importCharacterFromAgent(agent) }
                onSuccess(created.name)
            } catch (e: Exception) {
                onError(e.message ?: e.javaClass.simpleName)
            } finally {
                busy.value = false
            }
        }
    }

    fun duplicateCharacter(id: String) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { catalog.copyCharacter(id) } }
    }

    fun deleteCharacter(id: String) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { catalog.deleteCharacter(id) } }
    }

    fun exportCharacterBytes(
        id: String,
        asPng: Boolean,
        onReady: (ByteArray) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    if (asPng) catalog.exportCharacterPng(id, includeSecrets = false)
                    else catalog.exportCharacterJson(id, CardSpecVersion.V3, includeSecrets = false).toByteArray(Charsets.UTF_8)
                }
                onReady(bytes)
            } catch (e: Exception) {
                onError(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun setDefaultPersona(id: String?) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { catalog.setDefaultPersona(id) } }
    }

    fun deletePersona(id: String) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { catalog.deletePersona(id) } }
    }

    fun importLorebookJson(json: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                val imported = withContext(Dispatchers.IO) { catalog.importLorebook(json) }
                onSuccess(imported.book.name ?: "世界书")
            } catch (e: Exception) {
                onError(e.message ?: e.javaClass.simpleName)
            } finally {
                busy.value = false
            }
        }
    }

    fun exportLorebookJson(id: String, onReady: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) { catalog.exportLorebook(id, LorebookFormat.WORLD_INFO_OBJECT) }
                onReady(json)
            } catch (e: Exception) {
                onError(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun deleteLorebook(id: String) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { catalog.deleteLorebook(id) } }
    }

    suspend fun canDeleteBoundStudioSession(sessionId: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { roomManager.canDeleteBoundStudioSession(sessionId) }.getOrDefault(false)
    }

    fun deleteRoom(
        sessionId: String, deleteStudioSession: Boolean = false, onError: (String) -> Unit, onDeleted: () -> Unit = {},
    ) {
        if (!deletingRooms.add(sessionId)) return
        viewModelScope.launch {
            val failure = try {
                withContext(Dispatchers.IO) { roomManager.deleteRoom(sessionId, deleteStudioSession = deleteStudioSession) }
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                InfinityLogger.logError("theater:$sessionId:deleteStudioSession=$deleteStudioSession", failure)
                InfinityLogger.diagnostic("write_failed", mapOf(
                    "sessionId" to sessionId,
                    "reason" to "theater.deleteStudioSession.$deleteStudioSession",
                    "cause" to failure.javaClass.simpleName,
                ))
                failure
            } finally {
                deletingRooms.remove(sessionId)
            }
            if (failure == null) onDeleted() else onError("删除房间失败，请重试")
        }
    }

    fun cloneRoomAsDraft(
        sourceSessionId: String,
        newTitle: String,
        includePortraitOverrides: Boolean,
        viewerIsDirector: Boolean,
        onSuccess: (StoryRoomEntity) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            busy.value = true
            try {
                val created = if (orchestrator != null) {
                    orchestrator.cloneRoomAsDraft(
                        sourceSessionId = sourceSessionId,
                        newTitle = newTitle,
                        includePortraitOverrides = includePortraitOverrides,
                        viewerIsDirector = viewerIsDirector,
                    )
                } else {
                    withContext(Dispatchers.IO) {
                        roomManager.cloneRoomAsDraft(
                            sourceSessionId = sourceSessionId,
                            newTitle = newTitle,
                            includePortraitOverrides = includePortraitOverrides,
                            viewerIsDirector = viewerIsDirector,
                        )
                    }
                }
                onSuccess(created)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onError(e.message ?: e.javaClass.simpleName)
            } finally {
                busy.value = false
            }
        }
    }

    private data class HubRawData(
        val rooms: List<StoryRoomOverviewItem>,
        val characters: List<CharacterCardEntity>,
        val scenes: List<StorySceneAssetEntity>,
        val personas: List<PlayerPersonaEntity>,
        val lorebooks: List<LorebookEntity>,
        val agents: List<AgentEntity>,
    )

    private data class HubUiFilterState(
        val tab: TheaterHubSubTab,
        val query: String,
        val tag: String?,
        val loreKey: String?,
        val sceneLorebookId: String?,
        val pending: PendingCharacterImport?,
    )

    companion object {
        fun factory(application: LegacyApplication): ViewModelProvider.Factory =
            platformTheaterHubViewModelFactory(application)

        fun factory(host: TheaterHostDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TheaterHubViewModel(
                    catalog = host.catalog,
                    roomManager = host.roomManager,
                    snapshotService = host.snapshotService,
                    defaultModelStore = host.defaultModelStore,
                    loadAgents = host.loadAgents,
                    orchestrator = host.orchestrator,
                )
            }
        }
    }
}

internal expect fun platformTheaterHubViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory

internal fun parseCardTags(tagsJson: String): List<String> = runCatching {
    Json.parseToJsonElement(tagsJson).jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf(String::isNotBlank) }
}.getOrDefault(emptyList())
